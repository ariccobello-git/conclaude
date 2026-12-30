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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/** Waits for the first frame: asked earlier, the button has the focus but is not drawn as chosen. */
suspend fun FocusRequester.requestVisibly() {
    repeat(2) { withFrameNanos {} }
    runCatching { requestFocus() }
}

private enum class Status { Ready, Update, Missing, Browser }

@Composable
fun HubScreen(
    lastUsed: String?,
    onPlay: (CloudService) -> Unit,
    onOpenInBrowser: (CloudService) -> Unit,
    onSignOutAll: () -> Unit,
    askExit: Boolean,
    onExitAnswer: (Boolean) -> Unit,
) {
    var shown by remember { mutableStateOf(lastUsed?.let(Services::byId) ?: Services.all.first()) }
    val firstTile = remember { FocusRequester() }
    LaunchedEffect(Unit) { firstTile.requestVisibly() }

    val context = LocalContext.current
    // Looked up again each time the hub comes back on screen, for instance after installing one.
    var status by remember { mutableStateOf(emptyMap<String, Status>()) }
    LifecycleResumeEffect(Unit) {
        status = Services.all.associate { s ->
            s.id to when {
                s.player.isOutdated(context) -> Status.Update
                s.player.launchIntent(context) != null -> Status.Ready
                s.player.browserOnly -> Status.Browser
                else -> Status.Missing
            }
        }
        onPauseOrDispose {}
    }
    var install by remember { mutableStateOf<InstallAsk?>(null) }
    // Opening the store: one way after another while the hub is still what the TV shows, then the phone.
    var opening by remember { mutableStateOf<CloudService?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(opening) {
        val service = opening ?: return@LaunchedEffect
        for (intent in service.player.storeIntents()) {
            if (runCatching { context.startActivity(intent) }.isFailure) continue
            delay(2500)
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) { opening = null; return@LaunchedEffect }
        }
        opening = null
        install = InstallAsk(service, storeFailed = true)
    }
    var askSignOut by remember { mutableStateOf(false) }
    val play = { s: CloudService -> s.player.launchIntent(context)?.let { onPlay(s); context.startActivity(it) } }

    // Sized for the 960 x 540 dp of an Android TV screen: HubLayoutTest checks that everything fits.
    Box(Modifier.fillMaxSize().background(Palette.Night)) {
        CloudScene(accent = Color(shown.color))
        Column(Modifier.fillMaxSize().padding(horizontal = 48.dp).padding(top = 24.dp, bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Mark(Modifier.size(38.dp, 28.dp))
                Spacer(Modifier.width(11.dp))
                Text(stringResource(R.string.app_name), color = Palette.Cloud, fontFamily = DisplayFont, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Clock()
            }
            Spacer(Modifier.height(44.dp))
            Column(Modifier.height(158.dp).width(540.dp)) {
                // Not read out twice: the focused tile already says the name.
                Text(
                    shown.name, Modifier.clearAndSetSemantics {}, color = Palette.Cloud, fontFamily = DisplayFont,
                    fontSize = 44.sp, lineHeight = 50.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                )
                Spacer(Modifier.height(8.dp))
                Text(shown.note, color = Palette.Mist, fontSize = 17.sp, lineHeight = 24.sp)
                Spacer(Modifier.height(10.dp))
                val now = status[shown.id]
                Text(
                    when {
                        opening != null -> stringResource(R.string.install_opening)
                        now == Status.Ready -> stringResource(R.string.status_ready)
                        now == Status.Update -> stringResource(R.string.status_update)
                        now == Status.Missing -> stringResource(R.string.status_missing)
                        now == Status.Browser -> stringResource(R.string.status_browser)
                        else -> ""
                    },
                    color = if (now == Status.Ready) Palette.Ok else Palette.Bolt, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                )
            }
            Text(stringResource(R.string.hub_services), color = Palette.Cloud, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Services.all.forEach { s ->
                    ServiceTile(
                        service = s,
                        status = status[s.id],
                        modifier = Modifier.weight(1f)
                            .then(if (s.id == (lastUsed ?: Services.all.first().id)) Modifier.focusRequester(firstTile) else Modifier)
                            .onFocusChanged { if (it.isFocused) shown = s },
                        onClick = {
                            when (status[s.id]) {
                                Status.Ready -> play(s)
                                Status.Update -> install = InstallAsk(s, update = true)
                                Status.Browser -> onOpenInBrowser(s)
                                else -> install = InstallAsk(s)
                            }
                        },
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                PillButton(stringResource(R.string.sign_out_all)) { askSignOut = true }
                Spacer(Modifier.width(20.dp))
                Text(BuildConfig.BUILD_LABEL, color = Palette.Fog, fontSize = 13.sp)
                if (status[shown.id] == Status.Browser) OldEngineWarning(Modifier.weight(1f).padding(start = 20.dp)) else Spacer(Modifier.weight(1f))
                Hint("A", 0xFF7FD98B, stringResource(R.string.hint_open))
                Hint("B", 0xFFFF8E8E, stringResource(R.string.hint_exit))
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
    install?.let { ask ->
        InstallDialog(
            ask,
            onStore = { install = null; opening = ask.service },
            onBrowser = { install = null; onOpenInBrowser(ask.service) },
            onPlay = { install = null; play(ask.service) },
            onClose = { install = null },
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
private fun Clock() {
    val format = remember { SimpleDateFormat("HH:mm", Locale.ROOT) }
    val time by produceState(format.format(Date())) { while (true) { delay(15_000); value = format.format(Date()) } }
    Text(time, color = Palette.Cloud, fontSize = 18.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun Hint(key: String, color: Long, label: String) {
    Spacer(Modifier.width(20.dp))
    Box(Modifier.size(22.dp).background(Color(0xFF0B1026), CircleShape), contentAlignment = Alignment.Center) {
        Text(key, color = Color(color), fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold)
    }
    Spacer(Modifier.width(7.dp))
    Text(label, color = Palette.Cloud, fontSize = 14.sp)
}

/** The cloud and bolt of the app's icon, on its 108 x 108 grid. */
private val cloudPath = PathParser().parsePathString("M34,70 C22,70 22,52 34,52 C34,36 60,32 64,48 C77,44 85,59 75,66 C73,69 70,70 66,70 Z").toPath()
private val boltPath = PathParser().parsePathString("M54,56 L48,66 L57,66 L51,78").toPath()

@Composable
private fun Mark(modifier: Modifier) = Canvas(modifier) {
    val k = size.width / 56f
    scale(k, k, Offset.Zero) {
        translate(-25f, -38f) {
            drawPath(cloudPath, Palette.Cloud)
            drawPath(boltPath, Palette.Bolt, style = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
private fun ServiceTile(service: CloudService, status: Status?, modifier: Modifier, onClick: () -> Unit) {
    val tint = Color(service.color)
    Surface(
        onClick = onClick,
        modifier = modifier.height(132.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
        colors = ClickableSurfaceDefaults.colors(containerColor = Palette.Slate, focusedContainerColor = Palette.Slate),
        border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(3.dp, Palette.Bolt), inset = 5.dp, shape = RoundedCornerShape(13.dp))),
    ) {
        Box(
            Modifier.fillMaxSize().drawWithCache {
                val fill = Brush.linearGradient(listOf(lerp(tint, Palette.Night, 0.35f), lerp(tint, Palette.Night, 0.82f)), Offset.Zero, Offset(size.width, size.height))
                onDrawBehind {
                    drawRect(fill)
                    val k = size.height / 44f
                    scale(k, k, Offset.Zero) { translate(8f, -40f) { drawPath(cloudPath, Palette.Cloud.copy(alpha = 0.10f)) } }
                }
            }.padding(16.dp),
        ) {
            Text(service.name, Modifier.align(Alignment.BottomStart), color = Palette.Cloud, fontFamily = DisplayFont, fontSize = 21.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold)
            val label = when (status) {
                Status.Ready -> R.string.tile_ready
                Status.Update -> R.string.tile_update
                Status.Missing -> R.string.tile_missing
                Status.Browser -> R.string.tile_browser
                null -> null
            }
            label?.let {
                Text(
                    stringResource(it),
                    Modifier.background(Palette.Night.copy(alpha = 0.72f), RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
                    color = if (status == Status.Ready) Palette.Ok else Palette.Bolt, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
fun PillButton(label: String, modifier: Modifier = Modifier, primary: Boolean = false, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(23.dp)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (primary) Palette.Cloud else Palette.Dusk.copy(alpha = 0.72f),
            contentColor = if (primary) Palette.Night else Palette.Cloud,
            focusedContainerColor = Palette.Bolt,
            focusedContentColor = Palette.Night,
        ),
    ) {
        Text(label, fontSize = 16.sp, maxLines = 1, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp, vertical = 13.dp))
    }
}

/** A question in its own window: the remote stays inside it, and Back means "keep things as they are". */
@Composable
private fun ConfirmDialog(title: String, keep: String, confirm: String, detail: String? = null, onAnswer: (Boolean) -> Unit) {
    Dialog(onDismissRequest = { onAnswer(false) }) {
        val safe = remember { FocusRequester() }
        LaunchedEffect(Unit) { safe.requestVisibly() }
        Column(
            Modifier.background(Palette.Slate, RoundedCornerShape(20.dp)).padding(36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, color = Palette.Cloud, fontFamily = DisplayFont, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            detail?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, color = Palette.Mist, fontSize = 16.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                PillButton(keep, Modifier.focusRequester(safe)) { onAnswer(false) }
                PillButton(confirm) { onAnswer(true) }
            }
        }
    }
}

/**
 * The app's cloud, large and in the colour of the chosen service, where the Xbox player shows the game's art.
 * Drawn once per colour: only a short fade when the choice changes, nothing at rest.
 */
@Composable
private fun CloudScene(accent: Color) {
    val tint by animateColorAsState(accent, animationSpec = tween(350), label = "scene")
    Box(
        Modifier.fillMaxSize().drawWithCache {
            val w = size.width
            val h = size.height
            val sky = Brush.radialGradient(listOf(Palette.Dusk, Color.Transparent), Offset(w * 0.8f, h * 0.2f), w * 0.55f)
            val k = w / 118f
            val body = Brush.linearGradient(listOf(lerp(tint, Palette.Cloud, 0.25f), lerp(tint, Palette.Night, 0.7f)), Offset(50f, 36f), Offset(62f, 72f))
            val fade = Brush.verticalGradient(0.30f to Color.Transparent, 0.62f to Palette.Night)
            val side = Brush.horizontalGradient(0.42f to Palette.Night, 0.72f to Color.Transparent)
            onDrawBehind {
                drawRect(sky)
                scale(k, k, Offset.Zero) {
                    translate(38f, -30f) {
                        drawPath(cloudPath, body)
                    }
                }
                drawRect(fade)
                drawRect(side)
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
