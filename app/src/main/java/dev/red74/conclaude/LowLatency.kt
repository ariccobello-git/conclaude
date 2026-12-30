package dev.red74.conclaude

import android.app.Activity
import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import android.view.InputDevice
import android.view.View
import java.net.InetSocketAddress
import java.net.Socket

/** What Android offers to cut the delay between gamepad and picture; held only while a game is on screen. */
class LowLatency(private val activity: Activity) {
    private val wifi = activity.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val lock = wifi.createWifiLock(lockMode(), "conclaude:game").apply { setReferenceCounted(false) }

    fun start(gameView: View) {
        // The Wi-Fi chip stops dozing between packets.
        runCatching { lock.acquire() }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Asks the TV for its game mode over HDMI (ALLM): less picture processing, less delay.
            activity.window.setPreferMinimalPostProcessing(true)
            // Stick moves reach the page at once instead of waiting for the next screen refresh.
            gameView.requestUnbufferedDispatch(InputDevice.SOURCE_CLASS_JOYSTICK)
        }
    }

    fun stop() {
        runCatching { if (lock.isHeld) lock.release() }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) activity.window.setPreferMinimalPostProcessing(false)
    }

    /** Band and link speed of the Wi-Fi, or null on cable or when unknown. */
    @Suppress("DEPRECATION")
    fun wifiSummary(): String? {
        val info = runCatching { wifi.connectionInfo }.getOrNull() ?: return null
        if (info.frequency <= 0 || info.linkSpeed <= 0) return null
        return "Wi-Fi ${band(info.frequency)}, ${info.linkSpeed} Mbps"
    }

    companion object {
        private const val ATTEMPTS = 5

        @Suppress("DEPRECATION")
        private fun lockMode() =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            else WifiManager.WIFI_MODE_FULL_HIGH_PERF

        fun band(mhz: Int): String = when {
            mhz < 3000 -> "2.4 GHz"
            mhz < 5925 -> "5 GHz"
            else -> "6 GHz"
        }

        /** Median time in ms to open a connection to [host], or null when it can't be reached. Blocking. */
        fun responseTime(host: String): Long? {
            val address = runCatching { InetSocketAddress(host, 443) }.getOrNull()?.takeUnless { it.isUnresolved }
                ?: return null
            return median(
                (1..ATTEMPTS).mapNotNull {
                    runCatching {
                        val t = System.nanoTime()
                        Socket().use { s -> s.connect(address, 2000) }
                        (System.nanoTime() - t) / 1_000_000
                    }.getOrNull()
                },
            )
        }

        fun median(values: List<Long>): Long? = values.sorted().getOrNull(values.size / 2)
    }
}
