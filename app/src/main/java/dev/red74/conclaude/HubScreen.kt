package dev.red74.conclaude

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Surface
import androidx.tv.material3.Text

@Composable
fun HubScreen(
    onOpen: (CloudService) -> Unit,
    onSignOutAll: () -> Unit,
    askExit: Boolean,
    onExitAnswer: (Boolean) -> Unit,
) {
    var focusedColor by remember { mutableStateOf(Color(Services.all.first().color)) }
    val firstCard = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { firstCard.requestFocus() } }

    Box(Modifier.fillMaxSize().background(Palette.Night)) {
        Aura(accent = focusedColor)
        Column(Modifier.fillMaxSize().padding(horizontal = 64.dp, vertical = 40.dp)) {
            Logo()
            Spacer(Modifier.height(40.dp))
            Text(stringResource(R.string.hub_title), color = Palette.Cloud, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.hub_subtitle), color = Palette.Mist, fontSize = 18.sp, modifier = Modifier.width(720.dp))
            Spacer(Modifier.height(36.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Services.all.forEachIndexed { i, s ->
                    ServiceCard(
                        service = s,
                        modifier = (if (i == 0) Modifier.focusRequester(firstCard) else Modifier)
                            .onFocusChanged { if (it.isFocused) focusedColor = Color(s.color) },
                        onClick = { onOpen(s) },
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                PillButton(stringResource(R.string.sign_out_all), onClick = onSignOutAll)
                Spacer(Modifier.weight(1f))
                Text("v0.1.0 · ${BuildConfig.BUILD_LABEL}", color = Palette.Fog, fontSize = 12.sp)
            }
        }
        if (askExit) ExitDialog(onExitAnswer)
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
private fun ServiceCard(service: CloudService, modifier: Modifier, onClick: () -> Unit) {
    val tint = Color(service.color)
    Surface(
        onClick = onClick,
        modifier = modifier.width(196.dp).height(240.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(22.dp)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Palette.Cloud.copy(alpha = 0.07f),
            focusedContainerColor = Palette.Cloud.copy(alpha = 0.16f),
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, Palette.Cloud.copy(alpha = 0.14f))),
            focusedBorder = Border(BorderStroke(3.dp, Palette.Cloud)),
        ),
        glow = ClickableSurfaceDefaults.glow(focusedGlow = Glow(elevationColor = tint.copy(alpha = 0.6f), elevation = 24.dp)),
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
        Text(label, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp))
    }
}

@Composable
private fun ExitDialog(onAnswer: (Boolean) -> Unit) {
    val stay = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { stay.requestFocus() } }
    Box(Modifier.fillMaxSize().background(Palette.Night.copy(alpha = 0.82f)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.background(Palette.Slate, RoundedCornerShape(28.dp)).padding(36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.exit_title), color = Palette.Cloud, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(28.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                PillButton(stringResource(R.string.exit_no), Modifier.focusRequester(stay)) { onAnswer(false) }
                PillButton(stringResource(R.string.exit_yes)) { onAnswer(true) }
            }
        }
    }
}

/** Slow coloured glows behind the hub, tinted by the focused service, as on the Xbox dashboard. */
@Composable
private fun Aura(accent: Color) {
    val context = LocalContext.current
    val still = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val t = if (still) 0.5f else {
        val transition = rememberInfiniteTransition(label = "aura")
        transition.animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing), RepeatMode.Reverse),
            label = "drift",
        ).value
    }
    Canvas(Modifier.fillMaxSize()) {
        fun glow(color: Color, cx: Float, cy: Float, r: Float) = drawCircle(
            Brush.radialGradient(listOf(color, Color.Transparent), center = Offset(cx, cy), radius = r),
            radius = r, center = Offset(cx, cy),
        )
        val w = size.width
        val h = size.height
        glow(accent.copy(alpha = 0.32f), w * (0.1f + 0.06f * t), h * (0.85f - 0.05f * t), w * 0.45f)
        glow(Palette.Sky.copy(alpha = 0.22f), w * (0.85f - 0.05f * t), h * (0.1f + 0.06f * t), w * 0.42f)
        glow(Palette.Bolt.copy(alpha = 0.10f), w * (0.55f + 0.04f * t), h * 0.95f, w * 0.35f)
    }
}
