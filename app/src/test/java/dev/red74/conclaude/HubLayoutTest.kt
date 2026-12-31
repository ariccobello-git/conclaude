package dev.red74.conclaude

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.View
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File

/** Draws the real hub at the size of an Android TV screen (960 x 540 dp, 1080p) and checks nothing is squashed. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class HubLayoutTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun picture(name: String) = rule.runOnIdle { save(name, rule.activity.window.decorView) }

    private fun save(name: String, v: View) {
        val bitmap = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bitmap))
        File("build/screens").apply { mkdirs() }.resolve("$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun button(label: Int) = rule.onNode(hasText(rule.activity.getString(label)) and hasClickAction())

    @Test fun everythingFitsOnTheTv() {
        picture("hub-start")
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        picture("hub")
        button(R.string.sign_out_all).assertIsDisplayed().assertHeightIsAtLeast(44.dp)
        rule.onNodeWithText(BuildConfig.BUILD_LABEL).assertIsDisplayed()
        Services.all.forEach { rule.onNode(hasText(it.name) and hasClickAction()).assertIsDisplayed().assertHeightIsAtLeast(130.dp) }
    }

    private fun press(key: Int, source: Int = InputDevice.SOURCE_GAMEPAD, heldMs: Long = 0) {
        rule.waitForIdle()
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
        press(KeyEvent.KEYCODE_BUTTON_A) // Xbox, the second card: its player is missing here
        button(R.string.install_go).assertIsFocused()
        button(R.string.install_browser).performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        press(KeyEvent.KEYCODE_BACK, InputDevice.SOURCE_KEYBOARD, heldMs = 700) // held: the menu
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

    private fun playStore(enabled: Boolean) {
        val info = android.content.pm.PackageInfo().apply {
            packageName = PlayStore.PACKAGE
            applicationInfo = android.content.pm.ApplicationInfo().also { it.packageName = PlayStore.PACKAGE; it.enabled = enabled }
        }
        org.robolectric.Shadows.shadowOf(rule.activity.packageManager).installPackage(info)
    }

    @Test fun withoutPlayStoreTheHubDownloadsAndWhenOffOffersToTurnItOn() {
        press(KeyEvent.KEYCODE_BUTTON_A)
        button(R.string.install_go).assertIsFocused()
        button(R.string.install_store).assertDoesNotExist()
        rule.runOnUiThread { ShadowDialog.getLatestDialog().onBackPressed() }
        rule.waitForIdle()
        playStore(enabled = false)
        press(KeyEvent.KEYCODE_BUTTON_A)
        button(R.string.install_store_on).assertIsFocused()
        rule.runOnIdle { save("store-off", ShadowDialog.getLatestDialog().window!!.decorView) }
    }

    @Test fun missingPlayerIsInstalledFromHere() {
        playStore(enabled = true)
        press(KeyEvent.KEYCODE_BUTTON_A) // GeForce NOW, the first tile
        button(R.string.install_store).assertIsFocused().assertHeightIsAtLeast(44.dp)
        listOf(R.string.install_go, R.string.install_browser).forEach { button(it).assertIsDisplayed() }
        rule.runOnIdle { save("install", ShadowDialog.getLatestDialog().window!!.decorView) }
    }

    @Test fun storeButtonOpensOnlyThePlayStore() {
        for (id in listOf("gfn", "boosteroid")) {
            val intent = Services.byId(id)!!.player.storeIntent()!!
            assertEquals("com.android.vending", intent.`package`)
            assertEquals("market", intent.data!!.scheme)
        }
        assertEquals(null, Services.byId("xbox")!!.player.storeIntent())
        assertEquals(null, Services.byId("luna")!!.player.download)
    }

    @Test fun installsOnlyThePartsForThisProcessor() {
        val names = listOf("icon.png", "manifest.json", "config.it.apk", "config.armeabi_v7a.apk", "config.arm64_v8a.apk", "a.b.apk", "x/evil.apk")
        assertEquals(listOf("a.b.apk", "config.it.apk", "config.armeabi_v7a.apk"), AppInstaller.choose(names, "a.b", listOf("armeabi-v7a", "armeabi")))
        assertEquals(listOf("a.b.apk", "config.it.apk", "config.arm64_v8a.apk"), AppInstaller.choose(names, "a.b", listOf("arm64-v8a", "armeabi-v7a")))
        assertEquals(InstallError.Failed, runCatching { AppInstaller.choose(names, "a.b", listOf("x86")) }.exceptionOrNull().let { (it as InstallException).error })
        assertEquals(InstallError.Untrusted, runCatching { AppInstaller.choose(names, "other", listOf("x86")) }.exceptionOrNull().let { (it as InstallException).error })
    }

    /** Answers each connection with the next piece of behaviour, then closes it. */
    private fun download(vararg answers: (range: Int) -> Pair<String, ByteArray>): Pair<File, Throwable?> {
        val server = java.net.ServerSocket(0)
        val thread = kotlin.concurrent.thread {
            runCatching {
                answers.forEach { answer ->
                    server.accept().use { s ->
                        val head = generateSequence(s.getInputStream().bufferedReader()::readLine).takeWhile { it.isNotEmpty() }.toList()
                        val from = head.firstOrNull { it.startsWith("Range:") }?.substringAfter("bytes=")?.substringBefore("-")?.toInt() ?: 0
                        val (top, body) = answer(from)
                        s.getOutputStream().apply { write("HTTP/1.1 $top\r\nConnection: close\r\n\r\n".toByteArray()); write(body); flush() }
                    }
                }
            }
        }
        val file = File.createTempFile("download", null)
        val failure = runCatching {
            kotlinx.coroutines.runBlocking { AppInstaller(rule.activity).download("http://127.0.0.1:${server.localPort}/", file, 1) {} }
        }.exceptionOrNull()
        server.close()
        thread.join()
        return file to failure
    }

    @Test fun downloadPicksUpAfterTheConnectionDrops() {
        val data = ByteArray(300_000) { (it % 251).toByte() }
        val (file, failure) = download(
            { "200 OK\r\nContent-Length: ${data.size}" to data.copyOf(120_000) },
            { "503 Busy\r\nContent-Length: 0" to ByteArray(0) },
            { from -> "206 Partial\r\nContent-Length: ${data.size - from}\r\nContent-Range: bytes $from-${data.size - 1}/${data.size}" to data.copyOfRange(from, data.size) },
        )
        assertEquals(null, failure)
        assertTrue(data.contentEquals(file.readBytes()))
    }

    @Test fun refusedDownloadSaysWhy() {
        assertEquals("HTTP 403 127.0.0.1", (download({ "403 No\r\nContent-Length: 0" to ByteArray(0) }).second as InstallException).detail)
        val busy = { _: Int -> "503 Busy\r\nContent-Length: 0" to ByteArray(0) }
        assertEquals("HTTP 503 127.0.0.1", (download(busy, busy, busy).second as InstallException).detail)
    }

    @Test fun findsOnlyTheRealPlayers() {
        val luna = Services.byId("luna")!!.player
        assertTrue(luna.matches("com.amazon.something", "Amazon Luna"))
        assertFalse(luna.matches("net.fake.luna", "Amazon Luna"))
        assertFalse(luna.matches("com.amazon.avod", "Prime Video"))
        assertTrue(Services.byId("gfn")!!.player.matches("com.nvidia.geforcenow", "NVIDIA GeForce NOW"))
    }

    @Test fun gamepadReachesTheServiceUntouched() {
        val got = mutableListOf<Int>()
        val session = rule.runOnUiThread { GameSession(rule.activity, Services.byId("xbox")!!) {} }
        rule.runOnUiThread {
            val keys = listOf(KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_BUTTON_START)
            for (k in keys) for (a in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
                session.onKey(KeyEvent(0, 0, a, k, 0, 0, 5, 0, 0, InputDevice.SOURCE_GAMEPAD)) { e -> got += e.keyCode; assertEquals(5, e.deviceId); true }
            }
            assertEquals(keys.flatMap { listOf(it, it) }, got)
            assertFalse(session.menuOpen)
            for (k in listOf(KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_SELECT)) {
                session.onKey(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, k, 0, 0, 5, 0, 0, InputDevice.SOURCE_GAMEPAD)) { true }
            }
            assertTrue(session.menuOpen)
            session.destroy()
        }
    }

    @Test fun signOutAsksFirstAndStaysSafeByDefault() {
        button(R.string.sign_out_all).performSemanticsAction(SemanticsActions.OnClick)
        button(R.string.sign_out_yes).assertIsDisplayed()
        button(R.string.sign_out_no).assertIsFocused().performSemanticsAction(SemanticsActions.OnClick)
        rule.onNodeWithText(rule.activity.getString(R.string.sign_out_title)).assertDoesNotExist()
    }
}
