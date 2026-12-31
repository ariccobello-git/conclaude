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
    /** Where ConClaude gets it; null when no such app exists for this TV and the service opens in the browser. */
    val download: Download? = null,
    val inPlayStore: Boolean = false,
    /** Older builds of ConClaude's own player are offered the new one. */
    val currentVersion: Long = 0,
) {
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

    /** Its page in the Play Store and nowhere else: a TV may answer a general search with videos. */
    fun storeIntent(): Intent? = download?.takeIf { inPlayStore }?.let {
        Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${it.packageName}"))
            .setPackage("com.android.vending").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
