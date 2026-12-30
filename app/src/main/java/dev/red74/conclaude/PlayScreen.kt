package dev.red74.conclaude

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.tv.material3.Text
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val PREFS = "conclaude"

private fun desktopMode(context: Context, service: CloudService) =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("sharp_${service.id}", service.desktopByDefault)

private fun setDesktopMode(context: Context, id: String, on: Boolean) =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("sharp_$id", on).apply()

/**
 * The service's official web player, full screen inside ConClaude. Back opens ConClaude's own menu
 * (resume, reload, smooth/sharp mode, back to the hub) over the game.
 */
@Composable
fun PlayScreen(service: CloudService, onLeave: () -> Unit) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var desktop by remember { mutableStateOf(desktopMode(context, service)) }
    val startedAt = remember { android.os.SystemClock.elapsedRealtime() }
    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    val blocked = stringResource(R.string.blocked_page)
    val loadError = stringResource(R.string.load_error)
    val warning = stringResource(R.string.free_hour_warning)

    val webView = remember {
        createWebView(
            context = context,
            service = service,
            desktop = desktop,
            onBlocked = { host -> Toast.makeText(context, blocked.format(host), Toast.LENGTH_LONG).show() },
            onError = { error = loadError },
            onLoaded = { error = null },
            onCrash = onLeave,
            onFullscreen = { view, callback -> fullscreenView = view; fullscreenCallback = callback },
        )
    }

    val activity = context as ComponentActivity
    val lowLatency = remember { LowLatency(activity) }
    DisposableEffect(Unit) {
        webView.loadUrl(service.startUrl)
        // Leaving with the Home button stops the page and frees the Wi-Fi; coming back resumes both.
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> { webView.onResume(); lowLatency.start(webView) }
                Lifecycle.Event.ON_STOP -> { webView.onPause(); lowLatency.stop() }
                else -> Unit
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose {
            activity.lifecycle.removeObserver(observer)
            lowLatency.stop()
            CookieManager.getInstance().flush()
            webView.stopLoading()
            webView.destroy()
        }
    }

    LaunchedEffect(Unit) {
        Toast.makeText(context, R.string.hint_menu, Toast.LENGTH_LONG).show()
        // One wake-up only, five minutes before a free session ends: nothing runs every second during a game.
        if (service.freeSessionMinutes > 5) {
            delay((service.freeSessionMinutes - 5) * 60_000L)
            Toast.makeText(context, warning, Toast.LENGTH_LONG).show()
        }
    }

    BackHandler {
        if (fullscreenView != null) {
            fullscreenCallback?.onCustomViewHidden()
            fullscreenView = null
        } else {
            menuOpen = !menuOpen
            if (!menuOpen) webView.requestFocus()
        }
    }

    Box(Modifier.fillMaxSize().background(Palette.Night)) {
        AndroidView(factory = { webView }, modifier = Modifier.fillMaxSize())
        fullscreenView?.let { v ->
            AndroidView(
                factory = { FrameLayout(it).apply { addView(v, FrameLayout.LayoutParams(-1, -1)) } },
                modifier = Modifier.fillMaxSize(),
            )
        }
        error?.let { msg ->
            Text(
                msg, color = Palette.Cloud, fontSize = 18.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(32.dp)
                    .background(Palette.Slate, RoundedCornerShape(14.dp)).padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
        if (menuOpen) {
            GameMenu(
                service = service,
                elapsed = Services.formatElapsed((android.os.SystemClock.elapsedRealtime() - startedAt) / 1000),
                desktop = desktop,
                lowLatency = lowLatency,
                onResume = { menuOpen = false; webView.requestFocus() },
                onReload = { menuOpen = false; webView.reload(); webView.requestFocus() },
                onToggleMode = {
                    desktop = !desktop
                    setDesktopMode(context, service.id, desktop)
                    applyUserAgent(webView, service, desktop)
                    menuOpen = false
                    webView.reload()
                    webView.requestFocus()
                },
                onLeave = onLeave,
            )
        }
    }
}

@Composable
private fun GameMenu(
    service: CloudService,
    elapsed: String,
    desktop: Boolean,
    lowLatency: LowLatency,
    onResume: () -> Unit,
    onReload: () -> Unit,
    onToggleMode: () -> Unit,
    onLeave: () -> Unit,
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    Box(Modifier.fillMaxSize().background(Palette.Night.copy(alpha = 0.55f))) {
        Column(
            Modifier.fillMaxHeight().width(380.dp).background(Palette.Slate.copy(alpha = 0.96f)).padding(36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(service.name, color = Palette.Cloud, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            Text(stringResource(R.string.session_time, elapsed), color = Palette.Mist, fontSize = 16.sp)
            ConnectionInfo(service, lowLatency)
            Spacer(Modifier.height(4.dp))
            PillButton(stringResource(R.string.menu_resume), Modifier.focusRequester(first), primary = true, onClick = onResume)
            PillButton(stringResource(R.string.menu_reload), onClick = onReload)
            PillButton(stringResource(if (desktop) R.string.menu_mode_desktop else R.string.menu_mode_tv), onClick = onToggleMode)
            PillButton(stringResource(R.string.menu_hub), onClick = onLeave)
        }
    }
}

/** The figures that explain a delay: Wi-Fi band, response time and web engine. Measured only here. */
@Composable
private fun ConnectionInfo(service: CloudService, lowLatency: LowLatency) {
    val context = LocalContext.current
    val wifi = remember { lowLatency.wifiSummary() }
    val engine = remember { WebEngine.status(context).version }
    val response by produceState<Long?>(null) {
        value = withContext(Dispatchers.IO) { Uri.parse(service.startUrl).host?.let(LowLatency::responseTime) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        wifi?.let { Text(it, color = Palette.Mist, fontSize = 14.sp) }
        Text(
            stringResource(R.string.response_time, response?.toString() ?: "…"),
            color = Palette.Mist, fontSize = 14.sp,
        )
        Text(stringResource(R.string.webview_ok, engine), color = Palette.Mist, fontSize = 14.sp)
    }
}

private fun applyUserAgent(webView: WebView, service: CloudService, desktop: Boolean) {
    val base = WebSettings.getDefaultUserAgent(webView.context)
    webView.settings.userAgentString =
        if (desktop) Services.desktopUserAgent(base) else Services.lightUserAgent(base, service.hasTvPage)
    // The browser details sent beside the user agent must tell the same story.
    if (WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) {
        val metadata = UserAgentMetadata.Builder(WebSettingsCompat.getUserAgentMetadata(webView.settings))
            .setMobile(!desktop)
            .setPlatform(if (desktop) "Linux" else "Android")
            .build()
        WebSettingsCompat.setUserAgentMetadata(webView.settings, metadata)
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createWebView(
    context: Context,
    service: CloudService,
    desktop: Boolean,
    onBlocked: (String) -> Unit,
    onError: () -> Unit,
    onLoaded: () -> Unit,
    onCrash: () -> Unit,
    onFullscreen: (View?, WebChromeClient.CustomViewCallback?) -> Unit,
): WebView = WebView(context).apply {
    keepScreenOn = true
    // The game's page keeps top priority. No extra hardware layer: for video it only adds a copy per frame.
    setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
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
        loadWithOverviewMode = true
        useWideViewPort = true
        offscreenPreRaster = false
        cacheMode = WebSettings.LOAD_DEFAULT
    }
    applyUserAgent(this, service, desktop)
    // Sign-in pages of NVIDIA and Microsoft need third-party cookies; they stay on the TV stick only.
    CookieManager.getInstance().setAcceptCookie(true)
    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

    webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val url = request.url.toString()
            if (Services.isAllowed(url, service.allowedHosts)) return false
            onBlocked(Uri.parse(url).host ?: url.take(60))
            return true
        }

        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            // A redirect to a page outside the service is stopped too, not only links.
            if (!Services.isAllowed(url, service.allowedHosts)) {
                view.stopLoading()
                onBlocked(Uri.parse(url).host ?: url.take(60))
                if (view.canGoBack()) view.goBack() else view.loadUrl(service.startUrl)
            }
        }

        override fun onPageFinished(view: WebView, url: String) = onLoaded()

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (request.isForMainFrame) onError()
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            onCrash()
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

        override fun onShowCustomView(view: View, callback: CustomViewCallback) = onFullscreen(view, callback)

        override fun onHideCustomView() = onFullscreen(null, null)
    }
}
