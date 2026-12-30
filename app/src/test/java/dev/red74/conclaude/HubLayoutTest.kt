package dev.red74.conclaude

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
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

    private fun press(key: Int, source: Int = InputDevice.SOURCE_GAMEPAD, heldMs: Long = 0) {
        rule.runOnUiThread { sendPress(key, source, heldMs) }
        rule.waitForIdle()
    }

    private fun sendPress(key: Int, source: Int, heldMs: Long) {
        val t = SystemClock.uptimeMillis()
        fun send(action: Int, at: Long, repeat: Int) =
            rule.activity.dispatchKeyEvent(KeyEvent(t, at, action, key, repeat, 0, 5, 0, 0, source))
        send(KeyEvent.ACTION_DOWN, t, 0)
        if (heldMs > 0) send(KeyEvent.ACTION_DOWN, t + heldMs, 1)
        send(KeyEvent.ACTION_UP, t + heldMs, 0)
    }

    @Test fun gamepadAloneDrivesHubAndMenu() {
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_BUTTON_A) // opens Xbox, the second card
        press(KeyEvent.KEYCODE_BUTTON_B, heldMs = 700) // held: the menu
        button(R.string.menu_resume).assertIsFocused()
        picture("menu")
        listOf(R.string.menu_arrows, R.string.menu_reload, R.string.menu_mode_light, R.string.menu_hub)
            .forEach { button(it).assertIsDisplayed().assertHeightIsAtLeast(44.dp) }
        rule.onNodeWithText(rule.activity.getString(R.string.menu_help)).assertIsDisplayed().assertHeightIsAtLeast(32.dp)
        rule.onNodeWithText("Xbox Cloud Gaming").assertIsDisplayed()
        press(KeyEvent.KEYCODE_BUTTON_B) // short: closes it
        rule.onNodeWithText(rule.activity.getString(R.string.menu_help)).assertDoesNotExist()
        press(KeyEvent.KEYCODE_MENU, InputDevice.SOURCE_KEYBOARD) // the remote reaches the same menu
        repeat(4) { press(KeyEvent.KEYCODE_DPAD_DOWN, InputDevice.SOURCE_KEYBOARD) }
        button(R.string.menu_hub).assertIsFocused()
        press(KeyEvent.KEYCODE_BUTTON_A)
        button(R.string.sign_out_all).assertIsDisplayed()
        press(KeyEvent.KEYCODE_BUTTON_B)
        button(R.string.exit_no).assertIsDisplayed()
    }

    @Test fun signOutAsksFirstAndStaysSafeByDefault() {
        button(R.string.sign_out_all).performSemanticsAction(SemanticsActions.OnClick)
        button(R.string.sign_out_yes).assertIsDisplayed()
        button(R.string.sign_out_no).assertIsFocused().performSemanticsAction(SemanticsActions.OnClick)
        rule.onNodeWithText(rule.activity.getString(R.string.sign_out_title)).assertDoesNotExist()
    }
}
