package dev.red74.conclaude

import java.util.Locale

/** A cloud gaming service whose official web player ConClaude opens inside the app. */
data class CloudService(
    val id: String,
    val name: String,
    val color: Long,
    val startUrl: String,
    val note: String,
    /** Free sessions end after this many minutes (0 = no limit to warn about). */
    val freeSessionMinutes: Int,
    /** Top-level pages the in-app player may open: the service itself and its official sign-in pages. */
    val allowedHosts: List<String>,
    val player: NativePlayer,
) {
    /** Hosts of the player itself: its pages and games read the gamepad directly. */
    val playerHosts: List<String> = listOfNotNull(java.net.URI(startUrl).host, "luna.amazon.com".takeIf { id == "luna" })
}

object Services {
    // SHA-256 of the certificates the makers sign their Play Store apps with (and ConClaude its own player).
    private const val NVIDIA = "1473f8f59ab9385e5d607ea51c8f122e2c44251bf5a2f5232c456405fcf9481d"
    private const val BOOSTEROID = "7359fc3bdb61ac4ca836bb83fd1f2151327d6d511bf80c37a160cd1cf9a2f302"
    private const val CONCLAUDE = "18b080ae7e720da4353a131798a84bd484000cf4f9df5a33f849056b3cb13fe0"

    /**
     * NVIDIA and Boosteroid publish these apps only in the Play Store. This is a public copy of the same files, at the
     * version that has the parts for 32-bit devices with Android 11; the signature proves it was not altered.
     */
    private fun mirror(packageName: String, versionCode: Int, signer: String) =
        Download("https://d.apkpure.com/b/XAPK/$packageName?versionCode=$versionCode", packageName, signer)

    private val microsoftLogin = listOf("live.com", "microsoft.com", "microsoftonline.com", "xboxlive.com", "msauth.net", "msftauth.net")
    private val socialLogin = listOf("accounts.google.com", "appleid.apple.com", "discord.com")

    val all = listOf(
        CloudService(
            id = "gfn", name = "GeForce NOW", color = 0xFF76B900,
            startUrl = "https://play.geforcenow.com/",
            note = "I giochi che hai già su Steam, Epic e altri negozi. Gratis in sessioni da un’ora con pubblicità.",
            freeSessionMinutes = 60,
            allowedHosts = listOf("geforcenow.com", "nvidia.com", "nvgs.nvidia.cn") + socialLogin + microsoftLogin,
            player = NativePlayer("com.nvidia.", "geforce now", mirror("com.nvidia.geforcenow", 563849493, NVIDIA), inPlayStore = true),
        ),
        CloudService(
            id = "xbox", name = "Xbox Cloud Gaming", color = 0xFF9BE27A,
            startUrl = "https://play.xbox.com/",
            note = "I giochi di Game Pass e quelli gratuiti, con il tuo account Microsoft.",
            freeSessionMinutes = 0,
            allowedHosts = listOf("xbox.com") + microsoftLogin,
            player = NativePlayer(
                "dev.red74.conclaude.xbox", "xbox",
                Download("https://github.com/ariccobello-git/conclaude/releases/download/xbox-test3/xbox.apk", "dev.red74.conclaude.xbox", CONCLAUDE),
                currentVersion = 5,
            ),
        ),
        CloudService(
            id = "boosteroid", name = "Boosteroid", color = 0xFF6FA8FF,
            startUrl = "https://cloud.boosteroid.com/",
            note = "I giochi che hai già su Steam ed Epic. Serve un abbonamento.",
            freeSessionMinutes = 0,
            allowedHosts = listOf("boosteroid.com") + socialLogin,
            player = NativePlayer("com.boosteroid", "boosteroid", mirror("com.boosteroidtv.streaming", 20411, BOOSTEROID), inPlayStore = true),
        ),
        CloudService(
            id = "luna", name = "Amazon Luna", color = 0xFFC9A3FF,
            startUrl = "https://luna.amazon.it/",
            note = "Una scelta di giochi inclusa con Amazon Prime.",
            freeSessionMinutes = 0,
            allowedHosts = listOf("luna.amazon.it", "luna.amazon.com", "amazon.it", "amazon.com", "amazon.eu", "media-amazon.com"),
            player = NativePlayer("com.amazon.", "luna"),
        ),
    )

    fun byId(id: String): CloudService? = all.firstOrNull { it.id == id }

    /**
     * True when [url] is an https page on one of [allowedHosts] (the host itself or a subdomain of it).
     * Anything else (plain http, other schemes, look-alike hosts such as xbox.com.evil.net) is refused.
     */
    fun isAllowed(url: String, allowedHosts: List<String>): Boolean {
        val uri = runCatching { java.net.URI(url) }.getOrNull() ?: return false
        if (uri.scheme?.lowercase(Locale.ROOT) != "https") return false
        val host = uri.host?.lowercase(Locale.ROOT)?.trimEnd('.') ?: return false
        return allowedHosts.any { allowed -> host == allowed || host.endsWith(".$allowed") }
    }

    /**
     * A desktop Chrome user agent carrying the same Chrome version as the WebView, for services that only
     * accept desktop browsers. The version must stay real: a made-up one breaks feature checks.
     */
    fun desktopUserAgent(webViewUserAgent: String): String {
        val chrome = Regex("Chrome/([0-9.]+)").find(webViewUserAgent)?.groupValues?.get(1) ?: "131.0.0.0"
        return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chrome Safari/537.36"
    }

    /**
     * The TV's own Chrome user agent without the marks of an embedded page, saying it is a television:
     * services answer with their lightest page and stream, made for the remote.
     */
    fun lightUserAgent(webViewUserAgent: String): String =
        webViewUserAgent.replace("; wv)", ")").replace(Regex("Version/[0-9.]+ "), "") + " SmartTV"

    /** "mm:ss" or "h:mm:ss" for the session clock. */
    fun formatElapsed(seconds: Long): String {
        val s = seconds.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, sec)
        else String.format(Locale.ROOT, "%02d:%02d", m, sec)
    }
}
