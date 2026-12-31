package dev.red74.conclaude

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipFile
import kotlin.coroutines.coroutineContext

/** Where a player is downloaded from, and the fingerprint of its maker's signature: anything else is refused. */
data class Download(val url: String, val packageName: String, val signer: String)

enum class InstallError { Network, Space, Untrusted, Refused, Failed }

class InstallException(val error: InstallError, cause: Throwable? = null) : Exception(error.name, cause)

/**
 * Downloads a player and hands it to Android's installer, which always asks the person to confirm.
 * A download is either one APK or a zip of APKs (a base and its parts for processor, screen and languages).
 */
class AppInstaller(private val context: Context) {
    private val folder = File(context.cacheDir, "install")

    suspend fun install(source: Download, onProgress: (Int) -> Unit) = withContext(Dispatchers.IO) {
        folder.deleteRecursively()
        folder.mkdirs()
        try {
            val file = File(folder, "download")
            download(source.url, file, onProgress)
            val parts = unpack(file, source.packageName)
            if (signerOf(parts.first(), source.packageName) != source.signer) throw InstallException(InstallError.Untrusted)
            commit(source.packageName, parts)
        } finally {
            folder.deleteRecursively()
        }
    }

    private suspend fun download(url: String, file: File, onProgress: (Int) -> Unit) {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 20_000
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android ${Build.VERSION.RELEASE}; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw InstallException(InstallError.Network)
            val total = connection.contentLengthLong
            // The download, its unpacked parts and the installer's own copy.
            if (total > 0 && folder.usableSpace < total * 3) throw InstallException(InstallError.Space)
            var done = 0L
            var shown = -1
            connection.inputStream.use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        done += n
                        val percent = if (total > 0) (done * 100 / total).toInt() else 0
                        if (percent != shown) { shown = percent; onProgress(percent) }
                    }
                }
            }
            if (total > 0 && done != total) throw InstallException(InstallError.Network)
        } catch (e: IOException) {
            throw InstallException(InstallError.Network, e)
        } finally {
            connection.disconnect()
        }
    }

    /** The APKs to install, the base first. */
    private fun unpack(file: File, packageName: String): List<File> = try {
        ZipFile(file).use { zip ->
            if (zip.getEntry("AndroidManifest.xml") != null) return listOf(file)
            choose(zip.entries().asSequence().map { it.name }.toList(), packageName, Build.SUPPORTED_ABIS.toList())
                .mapIndexed { i, name ->
                    File(folder, "part$i.apk").also { out ->
                        zip.getInputStream(zip.getEntry(name)).use { input -> out.outputStream().use(input::copyTo) }
                    }
                }
        }
    } catch (e: IOException) {
        throw InstallException(InstallError.Network, e)
    }

    @Suppress("DEPRECATION", "PackageManagerGetSignatures")
    private fun signerOf(apk: File, packageName: String): String? {
        // Android 11 leaves the newer field empty for a file that is not installed yet: the older one is always filled.
        val info = context.packageManager.getPackageArchiveInfo(apk.path, PackageManager.GET_SIGNATURES) ?: return null
        val signature = info.signatures?.singleOrNull() ?: return null
        if (info.packageName != packageName) return null
        return MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).joinToString("") { "%02x".format(it) }
    }

    private suspend fun commit(packageName: String, parts: List<File>) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(packageName)
        params.setSize(parts.sumOf { it.length() })
        val id = installer.createSession(params)
        val result = CompletableDeferred<Int>()
        val action = "${context.packageName}.INSTALL.$id"
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
                if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                    val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                    if (confirm == null || runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isFailure) {
                        result.complete(PackageInstaller.STATUS_FAILURE)
                    }
                } else {
                    result.complete(status)
                }
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)
        try {
            installer.openSession(id).use { session ->
                parts.forEachIndexed { i, part ->
                    session.openWrite("part$i.apk", 0, part.length()).use { out ->
                        part.inputStream().use { it.copyTo(out) }
                        session.fsync(out)
                    }
                }
                val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val reply = PendingIntent.getBroadcast(
                    context, id, Intent(action).setPackage(context.packageName), PendingIntent.FLAG_UPDATE_CURRENT or mutable,
                )
                session.commit(reply.intentSender)
            }
            when (result.await()) {
                PackageInstaller.STATUS_SUCCESS -> Unit
                PackageInstaller.STATUS_FAILURE_ABORTED -> throw InstallException(InstallError.Refused)
                PackageInstaller.STATUS_FAILURE_STORAGE -> throw InstallException(InstallError.Space)
                else -> throw InstallException(InstallError.Failed)
            }
        } catch (e: CancellationException) {
            runCatching { installer.abandonSession(id) }
            throw e
        } catch (e: IOException) {
            runCatching { installer.abandonSession(id) }
            throw InstallException(InstallError.Failed, e)
        } finally {
            context.unregisterReceiver(receiver)
        }
    }

    companion object {
        private val abis = setOf("arm64_v8a", "armeabi_v7a", "armeabi", "x86", "x86_64")

        /**
         * Which APKs of a zip to install: the base first, then its parts, leaving out those made for a processor this
         * device does not have. Fails when the zip has parts for processors but none for this one.
         */
        fun choose(names: List<String>, packageName: String, deviceAbis: List<String>): List<String> {
            val apks = names.filter { it.endsWith(".apk") && !it.contains("/") }
            val base = apks.firstOrNull { it == "$packageName.apk" || it == "base.apk" } ?: throw InstallException(InstallError.Untrusted)
            val byAbi = apks.filter { it.removePrefix("config.").removeSuffix(".apk") in abis }
            val wanted = deviceAbis.map { "config.${it.replace('-', '_')}.apk" }.firstOrNull { it in byAbi }
            if (byAbi.isNotEmpty() && wanted == null) throw InstallException(InstallError.Failed)
            return listOf(base) + apks.filter { it != base && (it !in byAbi || it == wanted) }
        }
    }
}
