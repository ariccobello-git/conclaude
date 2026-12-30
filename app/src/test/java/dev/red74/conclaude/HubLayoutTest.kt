package dev.red74.conclaude

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Draws the real hub at the size of an Android TV screen (960 x 540 dp, 1080p) and checks nothing is squashed. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class HubLayoutTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun picture(name: String) = rule.runOnIdle {
        val v = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bitmap))
        File("build/screens").apply { mkdirs() }.resolve("$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun button(label: Int) = rule.onNode(hasText(rule.activity.getString(label)) and hasClickAction())

    @Test fun everythingFitsOnTheTv() {
        picture("hub")
        button(R.string.sign_out_all).assertIsDisplayed().assertHeightIsAtLeast(44.dp)
        rule.onNodeWithText(BuildConfig.BUILD_LABEL).assertIsDisplayed()
        Services.all.forEach { rule.onNodeWithText(it.name).assertIsDisplayed().assertHeightIsAtLeast(216.dp) }
    }

    @Test fun signOutAsksFirstAndStaysSafeByDefault() {
        button(R.string.sign_out_all).performSemanticsAction(SemanticsActions.OnClick)
        button(R.string.sign_out_yes).assertIsDisplayed()
        button(R.string.sign_out_no).assertIsFocused().performSemanticsAction(SemanticsActions.OnClick)
        rule.onNodeWithText(rule.activity.getString(R.string.sign_out_title)).assertDoesNotExist()
    }
}
