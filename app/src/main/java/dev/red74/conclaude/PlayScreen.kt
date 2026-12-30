package dev.red74.conclaude

import android.net.Uri
import android.os.SystemClock
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.tv.material3.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** A service full screen inside ConClaude, with ConClaude's own menu over it. */
@Composable
fun PlayScreen(session: GameSession, onLeave: () -> Unit) {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val service = session.service

    DisposableEffect(session) {
        // Leaving with the Home button stops the page and frees the Wi-Fi; coming back resumes both.
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> session.wake()
                Lifecycle.Event.ON_STOP -> session.sleep()
                else -> Unit
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(session) {
        session.focusPage()
        Toast.makeText(context, R.string.hint_menu, Toast.LENGTH_LONG).show()
        // One wake-up only, five minutes before a free session ends: nothing runs every second during a game.
        val left = (service.freeSessionMinutes - 5) * 60_000L - (SystemClock.elapsedRealtime() - session.startedAt)
        if (service.freeSessionMinutes > 5 && left > 0) {
            delay(left)
            Toast.makeText(context, R.string.free_hour_warning, Toast.LENGTH_LONG).show()
        }
    }

    Box(Modifier.fillMaxSize().background(Palette.Night)) {
        AndroidView(
            factory = { session.webView.also { (it.parent as? ViewGroup)?.removeView(it) } },
            modifier = Modifier.fillMaxSize(),
        )
        session.fullscreenView?.let { v ->
            key(v) {
                AndroidView(
                    factory = {
                        (v.parent as? ViewGroup)?.removeView(v)
                        FrameLayout(it).apply { addView(v, FrameLayout.LayoutParams(-1, -1)) }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                LaunchedEffect(v) { if (!session.menuOpen) session.focusPage() }
            }
        }
        session.pointer?.let { at ->
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(Palette.Night, radius = 13.dp.toPx(), center = at, style = Stroke(5.dp.toPx()))
                drawCircle(Palette.Bolt, radius = 13.dp.toPx(), center = at, style = Stroke(3.dp.toPx()))
                drawCircle(Palette.Bolt, radius = 3.dp.toPx(), center = at)
            }
        }
        if (session.failed) {
            Text(
                stringResource(R.string.load_error), color = Palette.Cloud, fontSize = 18.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(32.dp)
                    .background(Palette.Slate, RoundedCornerShape(14.dp)).padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
        if (session.menuOpen) GameMenu(session, onLeave)
    }
}

@Composable
private fun GameMenu(session: GameSession, onLeave: () -> Unit) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    val elapsed = remember { Services.formatElapsed((SystemClock.elapsedRealtime() - session.startedAt) / 1000) }
    Box(Modifier.fillMaxSize().background(Palette.Night.copy(alpha = 0.55f))) {
        Column(
            Modifier.fillMaxHeight().width(420.dp).background(Palette.Slate).padding(horizontal = 32.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Text(session.service.name, color = Palette.Cloud, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.session_time, elapsed), color = Palette.Mist, fontSize = 14.sp)
                ConnectionInfo(session)
            }
            PillButton(stringResource(R.string.menu_resume), Modifier.focusRequester(first), primary = true, onClick = session::closeMenu)
            if (!session.streaming) {
                PillButton(
                    stringResource(if (session.pointer == null) R.string.menu_arrows else R.string.menu_pointer),
                    onClick = session::togglePointer,
                )
            }
            if (session.streaming || session.figures.isNotEmpty()) {
                PillButton(
                    stringResource(if (session.steadySound) R.string.menu_sound_steady else R.string.menu_sound_normal),
                    onClick = session::toggleSteadySound,
                )
            }
            PillButton(stringResource(R.string.menu_reload), onClick = session::reload)
            PillButton(stringResource(if (session.sharp) R.string.menu_mode_sharp else R.string.menu_mode_light), onClick = session::toggleSharp)
            PillButton(stringResource(R.string.menu_hub), onClick = onLeave)
            Spacer(Modifier.weight(1f))
            Text(stringResource(R.string.menu_help), color = Palette.Mist, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}

/** The figures that explain a delay: Wi-Fi band and response time. Measured only while the menu is open. */
@Composable
private fun ConnectionInfo(session: GameSession) {
    val wifi = remember { session.lowLatency.wifiSummary() }
    val response by produceState<Long?>(null) {
        value = withContext(Dispatchers.IO) { Uri.parse(session.service.startUrl).host?.let(LowLatency::responseTime) }
    }
    LaunchedEffect(session) {
        while (true) { session.readFigures(); delay(2000) }
    }
    wifi?.let { Text(it, color = Palette.Mist, fontSize = 14.sp) }
    Text(stringResource(R.string.response_time, response?.toString() ?: "…"), color = Palette.Mist, fontSize = 14.sp)
    if (session.figures.isNotEmpty()) Text(session.figures, color = Palette.Mist, fontSize = 14.sp)
}
