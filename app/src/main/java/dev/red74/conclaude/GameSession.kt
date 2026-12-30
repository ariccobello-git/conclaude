package dev.red74.conclaude

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

private const val PREFS = "conclaude"

/**
 * One service's official web player. It outlives the trip back to the hub: the page stays loaded, asleep, so
 * the same service opens again at once.
 */
class GameSession(
    private val activity: Activity,
    val service: CloudService,
    private val onGone: () -> Unit,
) {
    var menuOpen by mutableStateOf(false)
    var failed by mutableStateOf(false)
        private set
    /** A live game picture is on screen. */
    var streaming by mutableStateOf(false)
        private set
    var pointer by mutableStateOf<Offset?>(null)
        private set
    var fullscreenView by mutableStateOf<View?>(null)
        private set
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null
    private val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    var sharp by mutableStateOf(prefs.getBoolean("detail_${service.id}", false))
        private set
    var steadySound by mutableStateOf(prefs.getBoolean("steady_${service.id}", false))
        private set
    var figures by mutableStateOf("")
        private set
    private var url = service.startUrl
    val startedAt = SystemClock.elapsedRealtime()
    val lowLatency = LowLatency(activity)
    val webView: WebView = createWebView()
    private var backHeld = false
    private var chord = 0

    init { webView.loadUrl(service.startUrl) }

    fun wake() {
        webView.onResume()
        webView.resumeTimers()
        lowLatency.start(webView)
    }

    fun sleep() {
        webView.onPause()
        webView.pauseTimers()
        lowLatency.stop()
        CookieManager.getInstance().flush()
    }

    fun destroy() {
        lowLatency.stop()
        CookieManager.getInstance().flush()
        // Timers are shared by every page of the app: the next service must not start with them stopped.
        webView.resumeTimers()
        webView.stopLoading()
        webView.destroy()
    }

    /** What shows the page now: in full screen the web engine draws in, and takes keys from, its own view. */
    private val screen: View get() = fullscreenView ?: webView

    fun focusPage() { screen.requestFocus() }

    fun closeMenu() {
        menuOpen = false
        focusPage()
    }

    fun reload() {
        closeMenu()
        webView.reload()
    }

    fun toggleSharp() {
        sharp = !sharp
        prefs.edit().putBoolean("detail_${service.id}", sharp).apply()
        applyUserAgent(webView)
        reload()
    }

    fun togglePointer() {
        pointer = if (pointer == null) Offset(webView.width / 2f, webView.height / 2f) else null
        closeMenu()
    }

    // ---- Remote and gamepad ----

    /**
     * The service's own pages read the gamepad by themselves, in menus and in games: there it always goes straight
     * to them. Only sign-in pages, the pointer and ConClaude's menu need it turned into the remote's keys.
     */
    private val gamepadToPage: Boolean
        get() = !menuOpen && pointer == null && Uri.parse(url).host in service.playerHosts

    /** In a game, by its live picture or by the page's address. */
    private val inGame: Boolean get() = streaming || GAME_PATH.containsMatchIn(Uri.parse(url).path.orEmpty())

    /** True when the key was used here; false lets it go on to the page (or to the menu when that is open). */
    fun onKey(event: KeyEvent, toPage: (KeyEvent) -> Boolean): Boolean {
        val pad = Controls.fromGamepad(event.source)
        if (pad && opensMenu(event)) return true
        // What the page leaves unused, Android turns into the remote's key and sends again.
        if (pad && gamepadToPage && event.keyCode != KeyEvent.KEYCODE_BACK) return toPage(event)
        if (pad && gamepadToPage && inGame) return true
        val key = if (pad) Controls.remoteKey(event.keyCode) ?: return true else event.keyCode
        val down = event.action == KeyEvent.ACTION_DOWN
        when (key) {
            KeyEvent.KEYCODE_BACK -> onBack(event, down)
            KeyEvent.KEYCODE_MENU -> if (!down) { if (menuOpen) closeMenu() else menuOpen = true }
            else -> {
                if (!menuOpen && pointer != null && movePointer(key, event, down)) return true
                return toPage(if (pad) Controls.asRemote(event, key) else event)
            }
        }
        return true
    }

    /** Start + Select together: the gamepad's way to the menu, from anywhere. */
    private fun opensMenu(event: KeyEvent): Boolean {
        val bit = when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_START -> 1
            KeyEvent.KEYCODE_BUTTON_SELECT -> 2
            else -> return false
        }
        chord = if (event.action == KeyEvent.ACTION_DOWN) chord or bit else chord and bit.inv()
        if (chord != 3 || menuOpen) return false
        chord = 0
        menuOpen = true
        return true
    }

    /** Short press: one step back. Held: the menu, from anywhere. */
    private fun onBack(event: KeyEvent, down: Boolean) {
        if (down) {
            if (event.repeatCount == 0) backHeld = false
            if (!backHeld && !menuOpen && event.eventTime - event.downTime >= HOLD_MS) {
                backHeld = true
                menuOpen = true
            }
            return
        }
        if (backHeld) { backHeld = false; return }
        when {
            menuOpen -> closeMenu()
            inGame -> menuOpen = true
            fullscreenView != null -> leaveFullscreen()
            pointer != null -> pointer = null
            else -> webView.evaluateJavascript("!!(window.__cc&&__cc.back())") { closed ->
                if (closed != "true") { if (webView.canGoBack()) webView.goBack() else menuOpen = true }
            }
        }
    }

    /** Sticks and gamepad arrows. False makes Android turn them into arrow keys, also for the on-screen keyboard. */
    fun onMotion(event: MotionEvent, toPage: (MotionEvent) -> Boolean): Boolean {
        if (!Controls.fromGamepad(event.source)) return toPage(event)
        return if (gamepadToPage) toPage(event) else false
    }

    private fun movePointer(key: Int, event: KeyEvent, down: Boolean): Boolean {
        val at = pointer ?: return false
        val step = Controls.pointerStep(event.repeatCount) * webView.resources.displayMetrics.density
        val (dx, dy) = when (key) {
            KeyEvent.KEYCODE_DPAD_LEFT -> -step to 0f
            KeyEvent.KEYCODE_DPAD_RIGHT -> step to 0f
            KeyEvent.KEYCODE_DPAD_UP -> 0f to -step
            KeyEvent.KEYCODE_DPAD_DOWN -> 0f to step
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> { tap(at, event, down); return true }
            else -> return false
        }
        if (!down) return true
        val next = Offset((at.x + dx).coerceIn(0f, webView.width - 1f), (at.y + dy).coerceIn(0f, webView.height - 1f))
        // Against the top or bottom edge the page scrolls instead.
        if (dy != 0f && next.y == at.y) scroll(at, if (dy > 0) -1f else 1f)
        pointer = next
        return true
    }

    private fun tap(at: Offset, event: KeyEvent, down: Boolean) {
        if (event.repeatCount > 0) return
        val action = if (down) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_UP
        val touch = MotionEvent.obtain(event.downTime, event.eventTime, action, at.x, at.y, 0)
        touch.source = InputDevice.SOURCE_TOUCHSCREEN
        screen.dispatchTouchEvent(touch)
        touch.recycle()
    }

    private fun scroll(at: Offset, amount: Float) {
        val now = SystemClock.uptimeMillis()
        val properties = arrayOf(MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_MOUSE })
        val coords = arrayOf(MotionEvent.PointerCoords().apply { x = at.x; y = at.y; setAxisValue(MotionEvent.AXIS_VSCROLL, amount) })
        val wheel = MotionEvent.obtain(now, now, MotionEvent.ACTION_SCROLL, 1, properties, coords, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0)
        screen.dispatchGenericMotionEvent(wheel)
        wheel.recycle()
    }

    // ---- Figures and sound ----

    fun readFigures() = webView.evaluateJavascript("window.__cc&&__cc.stats()", null)

    fun toggleSteadySound() {
        steadySound = !steadySound
        prefs.edit().putBoolean("steady_${service.id}", steadySound).apply()
        applySound()
    }

    private fun applySound() = webView.evaluateJavascript("window.__cc&&__cc.sound($steadySound)", null)

    // ---- The page ----

    private fun leaveFullscreen() {
        fullscreenCallback?.onCustomViewHidden()
        fullscreenView = null
        focusPage()
    }

    private fun applyUserAgent(view: WebView) {
        val base = WebSettings.getDefaultUserAgent(activity)
        view.settings.userAgentString = if (sharp) Services.desktopUserAgent(base) else Services.lightUserAgent(base)
        // The browser details sent beside the user agent must tell the same story.
        if (WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) {
            val metadata = UserAgentMetadata.Builder(WebSettingsCompat.getUserAgentMetadata(view.settings))
                .setMobile(!sharp)
                .setPlatform(if (sharp) "Linux" else "Android")
                .build()
            WebSettingsCompat.setUserAgentMetadata(view.settings, metadata)
        }
    }

    private fun refuse(url: String) {
        val host = Uri.parse(url).host ?: url.take(60)
        Toast.makeText(activity, activity.getString(R.string.blocked_page, host), Toast.LENGTH_LONG).show()
    }

    /** Page adapter (assets/page.js) and its one-way line to the app, only for the service's own https pages. */
    private fun installAdapter(view: WebView) {
        val origins = service.allowedHosts.flatMap { listOf("https://$it", "https://*.$it") }.toSet()
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            WebViewCompat.addWebMessageListener(view, "ConClaude", origins) { _, message, _, _, _ ->
                val text = message.data.orEmpty()
                if (text.startsWith("stats:")) figures = text.removePrefix("stats:")
                when (text) {
                    "stream:1" -> if (!streaming) {
                        streaming = true
                        pointer = null
                        Toast.makeText(activity, R.string.hint_game, Toast.LENGTH_LONG).show()
                    }
                    "stream:0" -> streaming = false
                }
            }
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            val script = activity.assets.open("page.js").bufferedReader().use { it.readText() }
            WebViewCompat.addDocumentStartJavaScript(view, script, origins)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(): WebView = WebView(activity).apply {
        keepScreenOn = true
        // The game's page keeps top priority. No extra hardware layer: for video it only adds a copy per frame.
        setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true)
        isFocusable = true
        isFocusableInTouchMode = true
        // Credentials typed on the services' sign-in pages are never offered to Android's autofill store.
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        setBackgroundColor(0xFF121836.toInt())
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(false)
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            safeBrowsingEnabled = true
            // The whole 1280-point page (see page.js) is fitted to the screen, with the size its text was drawn for.
            useWideViewPort = true
            loadWithOverviewMode = true
            textZoom = 100
        }
        applyUserAgent(this)
        installAdapter(this)
        // Sign-in pages of NVIDIA and Microsoft need third-party cookies; they stay on the TV stick only.
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url.toString()
                // Parts inside a page (players, adverts) may come from other sites, always over https.
                if (!request.isForMainFrame) return request.url.scheme !in listOf("https", "about", "blob", "data")
                if (Services.isAllowed(url, service.allowedHosts)) return false
                refuse(url)
                return true
            }

            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                this@GameSession.url = url
                streaming = false
                failed = false
                // A redirect to a page outside the service is stopped too, not only links.
                if (!Services.isAllowed(url, service.allowedHosts)) {
                    view.stopLoading()
                    refuse(url)
                    if (view.canGoBack()) view.goBack() else view.loadUrl(service.startUrl)
                }
            }

            override fun onPageFinished(view: WebView, url: String) = applySound()

            override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                this@GameSession.url = url
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) failed = true
            }

            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                onGone()
                return true
            }
        }

        webChromeClient = object : WebChromeClient() {
            // Only DRM-protected video may be asked for, and only by the service's own pages:
            // microphone and camera are always refused.
            override fun onPermissionRequest(request: PermissionRequest) {
                val ok = Services.isAllowed(request.origin.toString(), service.allowedHosts)
                val wanted = request.resources.filter { it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID }
                if (ok && wanted.isNotEmpty()) request.grant(wanted.toTypedArray()) else request.deny()
            }

            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                fullscreenView = view
                fullscreenCallback = callback
            }

            override fun onHideCustomView() {
                fullscreenView = null
                fullscreenCallback = null
                if (!menuOpen) focusPage()
            }
        }
    }

    companion object {
        private const val HOLD_MS = 600L
        private val GAME_PATH = Regex("/(play|launch|stream)(/|$)")

        /** True while the on-screen keyboard is open: then every key and stick belongs to it. */
        fun keyboardOpen(activity: Activity): Boolean =
            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R &&
                activity.window.decorView.rootWindowInsets?.isVisible(WindowInsets.Type.ime()) == true
    }
}
