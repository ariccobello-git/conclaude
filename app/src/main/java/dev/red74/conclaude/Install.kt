package dev.red74.conclaude

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Text
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/** What the hub is asking about: a missing player, one to update, or a store that did not open. */
data class InstallAsk(val service: CloudService, val update: Boolean = false, val storeFailed: Boolean = false)

@Composable
fun InstallDialog(ask: InstallAsk, onStore: () -> Unit, onBrowser: () -> Unit, onPlay: () -> Unit, onClose: () -> Unit) {
    val player = ask.service.player
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val first = remember { FocusRequester() }
        LaunchedEffect(ask) { first.requestVisibly() }
        Row(
            Modifier.width(760.dp).background(Palette.Slate, RoundedCornerShape(20.dp)).padding(36.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            player.storePage?.let {
                QrCode(it, Modifier.background(Palette.Cloud, RoundedCornerShape(12.dp)).padding(14.dp).size(168.dp))
                Spacer(Modifier.width(36.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    if (ask.update) stringResource(R.string.tile_update) else stringResource(R.string.install_title, ask.service.name),
                    color = Palette.Cloud, fontFamily = DisplayFont, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(12.dp))
                if (player.downloadAddress != null) {
                    Paragraph(stringResource(R.string.install_downloader))
                    Text(player.downloadAddress, color = Palette.Bolt, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold)
                    if (ask.update) { Spacer(Modifier.height(8.dp)); Paragraph(stringResource(R.string.install_update)) }
                } else {
                    Paragraph(
                        if (ask.storeFailed) stringResource(R.string.install_failed, player.searchName)
                        else stringResource(R.string.install_here),
                    )
                    Spacer(Modifier.height(8.dp))
                    Paragraph(stringResource(R.string.install_phone))
                }
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val lead = Modifier.focusRequester(first)
                    when {
                        ask.update -> PillButton(stringResource(R.string.install_anyway), lead, onClick = onPlay)
                        player.storePage != null && !ask.storeFailed -> PillButton(stringResource(R.string.install_store), lead, onClick = onStore)
                        else -> PillButton(stringResource(R.string.install_close), lead, onClick = onClose)
                    }
                    if (!ask.update) PillButton(stringResource(R.string.install_browser), onClick = onBrowser)
                }
            }
        }
    }
}

@Composable
private fun Paragraph(text: String) = Text(text, color = Palette.Mist, fontSize = 16.sp, lineHeight = 22.sp)

@Composable
private fun QrCode(text: String, modifier: Modifier) {
    val code = remember(text) { QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 0)) }
    Canvas(modifier) {
        val cell = size.width / code.width
        for (y in 0 until code.height) for (x in 0 until code.width) {
            // Slightly larger than a cell, so no thin lines show between them.
            if (code[x, y]) drawRect(Palette.Night, Offset(x * cell, y * cell), Size(cell + 0.6f, cell + 0.6f))
        }
    }
}
