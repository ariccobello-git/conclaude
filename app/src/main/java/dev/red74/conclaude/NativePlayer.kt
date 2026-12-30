package dev.red74.conclaude

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * The TV app that plays a service with the stick's own video decoder, without a browser in between.
 * It is found among the installed TV apps by its maker's package prefix and its name.
 */
data class NativePlayer(
    val packagePrefix: String,
    val nameContains: String,
    /** Its page in the Play Store, or a search when the store may not list it for this TV. */
    val storeUri: String?,
    /** For ConClaude's own Xbox player, which is not in the store: the address to type in Downloader. */
    val downloadAddress: String? = null,
) {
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

    fun openStore(context: Context): Boolean = storeUri != null && runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(storeUri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
}
