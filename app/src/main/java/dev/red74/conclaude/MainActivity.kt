package dev.red74.conclaude

import android.annotation.SuppressLint
import android.content.ComponentCallbacks2
import android.content.Context
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.tv.material3.LocalTextStyle

class MainActivity : ComponentActivity() {
    /** The last opened service: on screen when [playing], otherwise asleep and ready to come back. */
    private var session: GameSession? = null
    private var playing by mutableStateOf(false)
    private val prefs by lazy { getSharedPreferences("conclaude", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            // Fixed text size: the screens are drawn for a TV, and a larger system font would push texts off them.
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 1f),
                LocalTextStyle provides TextStyle(fontFamily = TextFont),
            ) {
                var askExit by rememberSaveable { mutableStateOf(false) }
                val current = session
                if (playing && current != null) {
                    PlayScreen(current, onLeave = ::leave)
                } else {
                    BackHandler(enabled = !askExit) { askExit = true }
                    HubScreen(
                        lastUsed = remember { prefs.getString("last", null) },
                        onPlay = { service -> prefs.edit().putString("last", service.id).apply(); dropSession() },
                        onOpenInBrowser = ::open,
                        onSignOutAll = ::signOutAll,
                        askExit = askExit,
                        onExitAnswer = { close -> askExit = false; if (close) finish() },
                    )
                }
            }
        }
    }

    private fun open(service: CloudService) {
        prefs.edit().putString("last", service.id).apply()
        if (session?.service?.id != service.id) {
            dropSession()
            session = GameSession(this, service, onGone = {
                dropSession()
                Toast.makeText(this, R.string.engine_stopped, Toast.LENGTH_LONG).show()
            })
        }
        session?.menuOpen = false
        playing = true
    }

    private fun leave() {
        val s = session ?: return
        playing = false
        // A running game is really closed; a menu page stays loaded for next time.
        if (s.streaming) dropSession() else s.sleep()
    }

    private fun dropSession() {
        playing = false
        session?.destroy()
        session = null
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // The TV needs memory: the page kept for later is the first thing to give back.
        if (!playing && level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) dropSession()
    }

    override fun onDestroy() {
        dropSession()
        super.onDestroy()
    }

    @SuppressLint("RestrictedApi") // Activity.dispatchKeyEvent is public; androidx only marks its own override.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (GameSession.keyboardOpen(this)) return super.dispatchKeyEvent(event)
        session?.takeIf { playing }?.let { s -> return s.onKey(event) { super.dispatchKeyEvent(it) } }
        if (!Controls.fromGamepad(event.source)) return super.dispatchKeyEvent(event)
        val key = Controls.remoteKey(event.keyCode) ?: return true
        return super.dispatchKeyEvent(Controls.asRemote(event, key))
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (Controls.fromGamepad(event.source) && GameSession.keyboardOpen(this)) return false
        session?.takeIf { playing }?.let { s -> return s.onMotion(event) { super.dispatchGenericMotionEvent(it) } }
        return super.dispatchGenericMotionEvent(event)
    }

    /** Removes every sign-in, cookie and stored page data of all services from this TV stick. */
    private fun signOutAll() {
        dropSession()
        CookieManager.getInstance().removeAllCookies { CookieManager.getInstance().flush() }
        WebStorage.getInstance().deleteAllData()
        WebView(this).apply { clearCache(true); clearHistory(); destroy() }
        Toast.makeText(this, R.string.signed_out, Toast.LENGTH_LONG).show()
    }
}
