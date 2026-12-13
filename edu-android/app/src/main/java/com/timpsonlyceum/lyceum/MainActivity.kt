package com.timpsonlyceum.lyceum

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.timpsonlyceum.lyceum.net.TokenStore
import com.timpsonlyceum.lyceum.ui.theme.LyceumTheme
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.display

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Phones stay portrait, as on iOS (Views/Orientation.swift): only the
        // tap-to-locate map turns to landscape, and puts this back when it closes.
        // Tablets turn freely everywhere, as iPadOS does for a multitasking app.
        if (!isTablet()) requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        // Debug builds only: a local API base and the discussion switch (no-op in release).
        com.timpsonlyceum.lyceum.net.DebugOverrides.apply(applicationContext, intent)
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
            LyceumTheme { com.timpsonlyceum.lyceum.ui.LyceumApp() }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        intent.data?.let { com.timpsonlyceum.lyceum.ui.DeepLinks.open(it) }
    }
}

/** A tablet-class screen (smallest width 600dp or more), where iPadOS-style free rotation applies. */
fun android.content.Context.isTablet(): Boolean = resources.configuration.smallestScreenWidthDp >= 600
