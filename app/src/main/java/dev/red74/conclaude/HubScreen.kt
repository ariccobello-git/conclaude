package dev.red74.conclaude

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import kotlinx.coroutines.delay

@Composable
fun HubScreen(
    lastUsed: String?,
    onPlay: (CloudService) -> Unit,
    onOpenInBrowser: (CloudService) -> Unit,
    onSignOutAll: () -> Unit,
    askExit: Boolean,
    onExitAnswer: (Boolean) -> Unit,
) {
    var focusedColor by remember { mutableStateOf(Color((lastUsed?.let(Services::byId) ?: Services.all.first()).color)) }
    val firstCard = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { firstCard.requestFocus() } }

    val context = LocalContext.current
    // Looked up again each time the hub comes back on screen, for instance after installing one.
    var installed by remember { mutableStateOf(emptySet<String>()) }
    LifecycleResumeEffect(Unit) {
        installed = Services.all.filter { it.player.launchIntent(context) != null }.map { it.id }.toSet()
        onPauseOrDispose {}
    }
    var toInstall by remember { mutableStateOf<CloudService?>(null) }
    // Opening the store: one way after another while the hub is still what the TV shows, then plain instructions.
    var opening by remember { mutableStateOf<CloudService?>(null) }
    var byHand by remember { mutableStateOf<CloudService?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(opening) {
        val service = opening ?: return@LaunchedEffect
        for (intent in service.player.storeIntents()) {
            if (runCatching { context.startActivity(intent) }.isFailure) continue
            delay(2500)
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) { opening = null; return@LaunchedEffect }
        }
        opening = null
        byHand = service
    }
    var askSignOut by remember { mutableStateOf(false) }

    // Sized for the 960 x 540 dp of an Android TV screen: HubLayoutTest checks that everything fits.
    Box(Modifier.fillMaxSize().background(Palette.Night)) {
        Aura(accent = focusedColor)
        Column(Modifier.fillMaxSize().padding(horizontal = 56.dp, vertical = 32.dp)) {
            Logo()
            Spacer(Modifier.height(24.dp))
            Text(stringResource(R.string.hub_title), color = Palette.Cloud, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.hub_subtitle), color = Palette.Mist, fontSize = 16.sp)
            Spacer(Modifier.height(24.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Services.all.forEach { s ->
                    ServiceCard(
                        service = s,
                        ready = s.id in installed,
                        modifier = Modifier.weight(1f)
                            .then(if (s.id == (lastUsed ?: Services.all.first().id)) Modifier.focusRequester(firstCard) else Modifier)
                            .onFocusChanged { if (it.isFocused) focusedColor = Color(s.color) },
                        onClick = {
                            val intent = s.player.launchIntent(context)
                            if (intent == null) toInstall = s else { onPlay(s); context.startActivity(intent) }
                        },
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                PillButton(stringResource(R.string.sign_out_all)) { askSignOut = true }
                Spacer(Modifier.width(24.dp))
                if (opening != null) Text(stringResource(R.string.install_opening), Modifier.weight(1f), color = Palette.Bolt, fontSize = 14.sp)
                else OldEngineWarning(Modifier.weight(1f))
                Text(BuildConfig.BUILD_LABEL, color = Palette.Fog, fontSize = 12.sp)
            }
        }
    }
    if (askExit) {
        ConfirmDialog(
            title = stringResource(R.string.exit_title),
            keep = stringResource(R.string.exit_no),
            confirm = stringResource(R.string.exit_yes),
            onAnswer = onExitAnswer,
        )
    }
    toInstall?.let { s ->
        ConfirmDialog(
            title = stringResource(R.string.install_title, s.name),
            detail = s.player.downloadAddress?.let { stringResource(R.string.install_downloader, it) }
                ?: stringResource(R.string.install_store),
            keep = stringResource(if (s.player.storeUri != null) R.string.install_go else R.string.install_ok),
            confirm = stringResource(R.string.install_browser),
            onAnswer = { browser -> toInstall = null; if (browser) onOpenInBrowser(s) else if (s.player.storeUri != null) opening = s },
            onBack = { toInstall = null },
        )
    }
    byHand?.let { s ->
        ConfirmDialog(
            title = stringResource(R.string.install_title, s.name),
            detail = stringResource(R.string.install_by_hand, s.player.searchName),
            keep = stringResource(R.string.install_ok),
            confirm = null,
            onAnswer = { byHand = null },
        )
    }
    if (askSignOut) {
        ConfirmDialog(
            title = stringResource(R.string.sign_out_title),
            detail = stringResource(R.string.sign_out_detail),
            keep = stringResource(R.string.sign_out_no),
            confirm = stringResource(R.string.sign_out_yes),
            onAnswer = { yes -> askSignOut = false; if (yes) onSignOutAll() },
        )
    }
}

@Composable
private fun Logo() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(32.dp)) {
            val w = size.width
            drawCircle(Palette.Cloud, radius = w * 0.22f, center = Offset(w * 0.32f, w * 0.6f))
            drawCircle(Palette.Cloud, radius = w * 0.28f, center = Offset(w * 0.55f, w * 0.48f))
            drawCircle(Palette.Cloud, radius = w * 0.2f, center = Offset(w * 0.75f, w * 0.62f))
            drawLine(Palette.Bolt, Offset(w * 0.56f, w * 0.62f), Offset(w * 0.48f, w * 0.95f), strokeWidth = w * 0.09f)
        }
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.app_name), color = Palette.Cloud, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun ServiceCard(service: CloudService, ready: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val tint = Color(service.color)
    Surface(
        onClick = onClick,
        modifier = modifier.height(216.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(22.dp)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Palette.Cloud.copy(alpha = 0.07f),
            focusedContainerColor = Palette.Cloud.copy(alpha = 0.16f),
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, Palette.Cloud.copy(alpha = 0.14f))),
            focusedBorder = Border(BorderStroke(3.dp, Palette.Cloud)),
        ),
    ) {
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            Box(
                Modifier.size(44.dp).background(tint, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) { Text(service.mono, color = Palette.Night, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) }
            Spacer(Modifier.height(18.dp))
            Text(service.name, color = Palette.Cloud, fontSize = 21.sp, fontWeight = FontWeight.Bold, lineHeight = 25.sp)
            Spacer(Modifier.weight(1f))
            Text(service.note, color = Palette.Mist, fontSize = 14.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(if (ready) R.string.player_ready else R.string.player_missing),
                color = if (ready) Palette.Ok else Palette.Bolt, fontSize = 14.sp, fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun PillButton(label: String, modifier: Modifier = Modifier, primary: Boolean = false, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(16.dp)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (primary) Palette.Cloud else Palette.Cloud.copy(alpha = 0.10f),
            contentColor = if (primary) Palette.Night else Palette.Cloud,
            focusedContainerColor = Palette.Cloud,
            focusedContentColor = Palette.Night,
        ),
        border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(3.dp, Palette.Bolt))),
    ) {
        Text(label, fontSize = 16.sp, maxLines = 1, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp, vertical = 13.dp))
    }
}

/** A question in its own window: the remote stays inside it, and Back means "keep things as they are". */
@Composable
private fun ConfirmDialog(title: String, keep: String, confirm: String?, detail: String? = null, onBack: (() -> Unit)? = null, onAnswer: (Boolean) -> Unit) {
    Dialog(onDismissRequest = { onBack?.invoke() ?: onAnswer(false) }) {
        val safe = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { safe.requestFocus() } }
        Column(
            Modifier.background(Palette.Slate, RoundedCornerShape(28.dp)).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, color = Palette.Cloud, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            detail?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, color = Palette.Mist, fontSize = 16.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                PillButton(keep, Modifier.focusRequester(safe)) { onAnswer(false) }
                confirm?.let { PillButton(it) { onAnswer(true) } }
            }
        }
    }
}

/**
 * Coloured glows behind the hub, tinted by the focused service, as on the Xbox dashboard.
 * Drawn once and cached: nothing is redrawn while the remote moves, only a short colour fade when the
 * focused service changes, so the weak GPU of the TV stick has no work at rest.
 */
@Composable
private fun Aura(accent: Color) {
    val tint by animateColorAsState(accent, animationSpec = tween(350), label = "aura")
    Box(
        Modifier.fillMaxSize().drawWithCache {
            val w = size.width
            val h = size.height
            fun glow(color: Color, cx: Float, cy: Float, r: Float) =
                Brush.radialGradient(listOf(color, Color.Transparent), center = Offset(cx, cy), radius = r)
            val sky = glow(Palette.Sky.copy(alpha = 0.22f), w * 0.85f, h * 0.1f, w * 0.42f)
            val bolt = glow(Palette.Bolt.copy(alpha = 0.10f), w * 0.55f, h * 0.95f, w * 0.35f)
            val main = glow(tint.copy(alpha = 0.32f), w * 0.12f, h * 0.85f, w * 0.45f)
            onDrawBehind {
                drawRect(sky)
                drawRect(bolt)
                drawRect(main)
            }
        },
    )
}

/** Shown only when the TV's web engine is old, because that alone makes every service slow. */
@Composable
private fun OldEngineWarning(modifier: Modifier) {
    val context = LocalContext.current
    val info = remember { WebEngine.status(context) }
    Text(
        if (info.old) stringResource(R.string.webview_old, info.version) else "",
        modifier = modifier, color = Palette.Bolt, fontSize = 14.sp,
    )
}
