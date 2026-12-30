package dev.red74.conclaude

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.pm.PackageInfoCompat

/**
 * The TV app that plays a service with the stick's own video decoder, without a browser in between.
 * It is found among the installed TV apps by its maker's package prefix and its name.
 */
data class NativePlayer(
    val packagePrefix: String,
    val nameContains: String,
    /** Its page in the Play Store. */
    val storeUri: String?,
    /** For ConClaude's own Xbox player, which is not in the store: the address to type in Downloader. */
    val downloadAddress: String? = null,
    val searchName: String = nameContains,
    /** Older builds of ConClaude's own player are offered the new one. */
    val currentVersion: Long = 0,
) {
    /** Nothing to install on this TV: the service opens in the browser. */
    val browserOnly get() = storeUri == null && downloadAddress == null

    /** Its public store page, to install from a phone signed in with the TV's Google account. */
    val storePage: String?
        get() = storeUri?.substringAfter("details?id=", "")?.takeIf { it.isNotEmpty() }?.let { "https://play.google.com/store/apps/details?id=$it" }

    fun isOutdated(context: Context): Boolean {
        val name = launchIntent(context)?.component?.packageName ?: return false
        val info = runCatching { context.packageManager.getPackageInfo(name, 0) }.getOrNull() ?: return false
        return PackageInfoCompat.getLongVersionCode(info) < currentVersion
    }

    fun matches(packageName: String, label: String) =
        packageName.startsWith(packagePrefix) && label.contains(nameContains, ignoreCase = true)

    fun launchIntent(context: Context): Intent? {
        val pm = context.packageManager
        for (category in listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)) {
            val found = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(category), 0)
                .firstOrNull { matches(it.activityInfo.packageName, it.loadLabel(pm).toString()) } ?: continue
            return Intent(Intent.ACTION_MAIN).addCategory(category)
                .setClassName(found.activityInfo.packageName, found.activityInfo.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return null
    }

    /**
     * The ways to reach its store page, best first. A TV may accept the first one and still show nothing, so the
     * hub tries the next when it finds itself still on screen (see HubScreen).
     */
    fun storeIntents(): List<Intent> {
        val uri = storeUri ?: return emptyList()
        val view = { address: String -> Intent(Intent.ACTION_VIEW, Uri.parse(address)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        return listOfNotNull(
            view(uri).setPackage(PLAY_STORE),
            storePage?.let { view(it).setPackage(PLAY_STORE) },
            Intent("android.search.action.GLOBAL_SEARCH").putExtra("query", searchName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    private companion object { const val PLAY_STORE = "com.android.vending" }
}
