package dev.red74.conclaude

import android.content.Context
import androidx.webkit.WebViewCompat

/** The TV's web engine (Android System WebView): its version. It is loaded only when a service opens in it, to leave the memory to the players. */
object WebEngine {
    /** Below this Chrome version the cloud players are known to be much slower or to miss codecs. */
    private const val MIN_GOOD_MAJOR = 120

    data class Status(val version: String, val old: Boolean)

    fun status(context: Context): Status {
        val version = runCatching { WebViewCompat.getCurrentWebViewPackage(context)?.versionName }.getOrNull() ?: "?"
        return Status(version, isOld(version))
    }

    fun isOld(version: String): Boolean {
        val major = version.substringBefore('.').toIntOrNull() ?: return true
        return major < MIN_GOOD_MAJOR
    }
}
