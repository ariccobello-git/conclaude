package dev.red74.conclaude

import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WebView.setWebContentsDebuggingEnabled(false)
        WebEngine.prewarm(this)
        setContent {
            var playing by rememberSaveable { mutableStateOf<String?>(null) }
            var askExit by rememberSaveable { mutableStateOf(false) }
            val service = playing?.let { Services.byId(it) }

            if (service == null) {
                BackHandler(enabled = !askExit) { askExit = true }
                HubScreen(
                    onOpen = { playing = it.id },
                    onSignOutAll = ::signOutAll,
                    askExit = askExit,
                    onExitAnswer = { close -> askExit = false; if (close) finish() },
                )
            } else {
                PlayScreen(service = service, onLeave = { playing = null })
            }
        }
    }

    /** Removes every sign-in, cookie and stored page data of all services from this TV stick. */
    private fun signOutAll() {
        CookieManager.getInstance().removeAllCookies { CookieManager.getInstance().flush() }
        WebStorage.getInstance().deleteAllData()
        WebView(this).apply { clearCache(true); clearHistory(); destroy() }
        Toast.makeText(this, R.string.signed_out, Toast.LENGTH_LONG).show()
    }
}
