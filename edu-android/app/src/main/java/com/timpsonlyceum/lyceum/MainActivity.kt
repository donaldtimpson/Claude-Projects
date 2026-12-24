package com.timpsonlyceum.lyceum

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.timpsonlyceum.lyceum.net.TokenStore
import com.timpsonlyceum.lyceum.ui.theme.LyceumTheme
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.display
import com.timpsonlyceum.lyceum.net.AppConfig

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Phones stay portrait, as on iOS (Views/Orientation.swift): only the
        // tap-to-locate map turns to landscape, and puts this back when it closes.
        // Tablets turn freely everywhere, as iPadOS does for a multitasking app.
        if (!isTablet()) requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        // Debug builds only: a local API base and the discussion switch (no-op in release).
        com.timpsonlyceum.lyceum.net.DebugOverrides.apply(applicationContext, intent)
        // Debug builds only: `adb shell am start … --es api_base_url http://10.0.2.2:3000`
        // points the app at another server (e.g. `npm run dev` on the host), like iOS's
        // API_BASE_URL launch environment. Release builds ignore it.
        if (com.timpsonlyceum.lyceum.BuildConfig.DEBUG) intent?.getStringExtra("api_base_url")?.let { AppConfig.override = it }
        TokenStore.init(applicationContext)
        com.timpsonlyceum.lyceum.net.ApiClient.init(applicationContext)
        // Debug builds expose their WebViews (player, notes) to chrome://inspect.
        if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            android.webkit.WebView.setWebContentsDebuggingEnabled(true)
        }
        com.timpsonlyceum.lyceum.ui.theme.ThemeState.init(applicationContext)
        // The offline write queue registers a reconnect flush here and replays any
        // writes stranded from a previous offline session on app start (below).
        com.timpsonlyceum.lyceum.offline.WriteQueue.init(applicationContext)
        com.timpsonlyceum.lyceum.drills.DrillStore.init(applicationContext)
        // Drill content: the downloaded copy if the app has one, else the bundled assets;
        // onStart checks the server for newer content (ContentStore).
        com.timpsonlyceum.lyceum.content.ContentStore.init(applicationContext)
        com.timpsonlyceum.lyceum.drills.GrammarDrills.load(applicationContext)
        com.timpsonlyceum.lyceum.drills.GeoAtlas.load(applicationContext)
        com.timpsonlyceum.lyceum.drills.GeoCapitals.load(applicationContext)
        // Every screen opens on leather (a masthead or the leather bar), in either
        // theme, so the status bar's icons are always light. The navigation bar
        // follows the page.
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        intent?.data?.let { com.timpsonlyceum.lyceum.ui.DeepLinks.open(it) }
        setContent {
            LyceumTheme {
                ReleaseFocusWithKeyboard()
                com.timpsonlyceum.lyceum.ui.LyceumApp()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // On launch and on each return to the foreground (throttled inside), fetch any
        // changed drill content. Never blocks the UI; offline simply waits for next time.
        com.timpsonlyceum.lyceum.content.ContentStore.refreshInBackground(applicationContext)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        intent.data?.let { com.timpsonlyceum.lyceum.ui.DeepLinks.open(it) }
    }
}

/** A tablet-class screen (smallest width 600dp or more), where iPadOS-style free rotation applies. */
fun android.content.Context.isTablet(): Boolean = resources.configuration.smallestScreenWidthDp >= 600

/**
 * When the keyboard goes away (Back, or the IME's own hide key), the text field lets
 * go of focus too, as on iOS, so no caret is left blinking in a field nobody is typing in.
 */
@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun ReleaseFocusWithKeyboard() {
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val imeVisible = androidx.compose.foundation.layout.WindowInsets.isImeVisible
    var wasVisible by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(imeVisible) {
        if (wasVisible && !imeVisible) focus.clearFocus()
        wasVisible = imeVisible
    }
}
