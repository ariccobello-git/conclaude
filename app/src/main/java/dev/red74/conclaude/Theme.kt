package dev.red74.conclaude

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/** ConClaude palette, the same as the design canvas. */
object Palette {
    val Night = Color(0xFF0E1430)
    val Slate = Color(0xFF1E2650)
    val Dusk = Color(0xFF2B3A86)
    val Cloud = Color(0xFFEEF1FA)
    val Mist = Color(0xFFC9D0EC)
    val Fog = Color(0xFFA9B2D6)
    val Bolt = Color(0xFFFFD34E)
    val Sky = Color(0xFF6FA8FF)
    val Ok = Color(0xFF5BD69A)
    val Error = Color(0xFFFF7A7A)
}

/** The same two typefaces as the Xbox player, so moving between the two feels like one app. */
val DisplayFont = FontFamily(Font(R.font.bricolage_bold, FontWeight.Bold))
val TextFont = FontFamily(Font(R.font.figtree_regular, FontWeight.Normal), Font(R.font.figtree_semibold, FontWeight.Bold))
