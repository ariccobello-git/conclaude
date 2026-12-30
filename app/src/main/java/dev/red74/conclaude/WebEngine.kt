package dev.red74.conclaude

import android.content.Context
import android.os.Looper
import android.webkit.WebSettings
import androidx.webkit.WebViewCompat

/** The TV's web engine (Android System WebView): its version, and a warm start before the first game. */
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

    /**
     * Loads the web engine once the hub is on screen and the app is idle, so opening a service does not
     * pay the engine's cold start (one or two seconds on the stick).
     */
    fun prewarm(context: Context) {
        Looper.myQueue().addIdleHandler {
            runCatching { WebSettings.getDefaultUserAgent(context.applicationContext) }
            false
        }
    }
}
