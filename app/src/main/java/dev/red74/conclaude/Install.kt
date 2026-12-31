package dev.red74.conclaude

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.tv.material3.Text
import kotlinx.coroutines.delay

private sealed interface Step {
    data object Ask : Step
    data class Downloading(val percent: Int) : Step
    data object Confirming : Step
    data class Failed(val message: Int, val detail: String = "") : Step
}

private fun messageFor(error: InstallError) = when (error) {
    InstallError.Network -> R.string.install_error_network
    InstallError.Space -> R.string.install_error_space
    InstallError.Untrusted -> R.string.install_error_untrusted
    InstallError.Refused -> R.string.install_error_refused
    InstallError.Failed -> R.string.install_error_failed
}

/** Downloads and installs a service's player, or offers the Play Store and the browser. */
@Composable
fun InstallDialog(
    service: CloudService,
    update: Boolean,
    onInstalled: () -> Unit,
    onBrowser: () -> Unit,
    onPlayAnyway: () -> Unit,
    onClose: () -> Unit,
    install: suspend (Context, Download, (Int) -> Unit) -> Unit = { c, d, p -> AppInstaller(c).install(d, p) },
) {
    val context = LocalContext.current
    val player = service.player
    // Looked up again on coming back from the TV settings.
    var storeState by remember { mutableStateOf(PlayStore.state(context)) }
    LifecycleResumeEffect(Unit) {
        storeState = PlayStore.state(context)
        onPauseOrDispose {}
    }
    val store = player.storeIntent()?.takeIf { storeState != PlayStore.State.Missing }
    var step by remember { mutableStateOf<Step>(Step.Ask) }
    var run by remember { mutableStateOf(false) }
    LaunchedEffect(run) {
        val source = player.download
        if (!run || source == null) return@LaunchedEffect
        step = Step.Downloading(0)
        try {
            install(context.applicationContext, source) { percent ->
                step = if (percent < 100) Step.Downloading(percent) else Step.Confirming
            }
            onInstalled()
        } catch (e: InstallException) {
            step = Step.Failed(messageFor(e.error), e.detail)
            run = false
        }
    }
    val asking = step is Step.Ask || step is Step.Failed
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val first = remember { FocusRequester() }
        LaunchedEffect(asking) {
            first.requestVisibly()
            // Once more: replacing the buttons takes the focus away a moment later on a slow TV.
            delay(250)
            runCatching { first.requestFocus() }
        }
        Column(Modifier.width(680.dp).background(Palette.Slate, RoundedCornerShape(20.dp)).padding(36.dp)) {
            Text(
                stringResource(if (update) R.string.install_title_update else R.string.install_title, service.name),
                color = Palette.Cloud, fontFamily = DisplayFont, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(12.dp))
            when (val now = step) {
                Step.Ask -> Paragraph(stringResource(if (update) R.string.install_update else if (store == null) R.string.install_explain else if (storeState == PlayStore.State.Off) R.string.install_explain_store_off else R.string.install_explain_store))
                is Step.Failed -> {
                    Paragraph(stringResource(now.message))
                    if (now.detail.isNotEmpty()) Text(stringResource(R.string.install_code, now.detail), color = Palette.Fog, fontSize = 13.sp)
                }
                is Step.Downloading -> {
                    Paragraph(stringResource(R.string.install_downloading, now.percent))
                    Spacer(Modifier.height(14.dp))
                    Box(Modifier.fillMaxWidth().height(8.dp).background(Palette.Dusk, CircleShape)) {
                        Box(Modifier.fillMaxWidth(now.percent / 100f).fillMaxHeight().background(Palette.Bolt, CircleShape))
                    }
                }
                Step.Confirming -> Paragraph(stringResource(R.string.install_confirming))
            }
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val lead = Modifier.focusRequester(first)
                // Nothing to press while the TV prepares its question: a hurried A would cancel everything. Back still closes.
                if (step is Step.Downloading) {
                    PillButton(stringResource(R.string.install_cancel), lead, onClick = onClose)
                } else if (asking) {
                    // The Play Store first where the app is there: it is the maker's own copy and updates itself.
                    store?.let {
                        PillButton(stringResource(if (storeState == PlayStore.State.Off) R.string.install_store_on else R.string.install_store), lead) {
                            val opened = runCatching {
                                if (storeState == PlayStore.State.Off) PlayStore.openSettings(context) else PlayStore.open(context, it)
                            }
                            opened.exceptionOrNull()?.let { e -> step = Step.Failed(R.string.install_error_store, e.javaClass.simpleName) }
                                ?: if (storeState == PlayStore.State.Ready) onClose() else Unit
                        }
                    }
                    PillButton(
                        stringResource(if (step is Step.Failed) R.string.install_retry else R.string.install_go),
                        if (store == null) lead else Modifier,
                    ) { run = true }
                    if (update) PillButton(stringResource(R.string.install_anyway), onClick = onPlayAnyway)
                    else PillButton(stringResource(R.string.install_browser), onClick = onBrowser)
                }
            }
        }
    }
}

@Composable
private fun Paragraph(text: String) = Text(text, color = Palette.Mist, fontSize = 17.sp, lineHeight = 24.sp)
