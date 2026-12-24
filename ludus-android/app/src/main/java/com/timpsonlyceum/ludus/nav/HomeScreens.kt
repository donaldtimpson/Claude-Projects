package com.timpsonlyceum.ludus.nav

import com.timpsonlyceum.ludus.core.ludusSafeInsets
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import android.app.Activity
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusBackground
import com.timpsonlyceum.ludus.core.LudusCloseButton
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.AndroidUiDispatcher
import com.timpsonlyceum.ludus.core.LudusProfiles
import com.timpsonlyceum.ludus.core.LudusWorld
import com.timpsonlyceum.ludus.home.DuelView
import com.timpsonlyceum.ludus.home.HomeView
import com.timpsonlyceum.ludus.home.Onboarding
import com.timpsonlyceum.ludus.home.OnboardingRoute
import com.timpsonlyceum.ludus.home.ProfilePickerView
import com.timpsonlyceum.ludus.home.TabulariumView
import com.timpsonlyceum.ludus.home.WorldView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

// MARK: - The Home port's screens (HomeView, WorldView, Onboarding, ProfilePickerView, TabulariumView,
// DuelView — all in the `home` package). LudusNav calls these by route.

private var homeInstalled = false

/** Called once at launch (MainActivity), after the player's save is chosen: the Home port's
 *  start-up work. iOS runs `Onboarding.start()` when the root appears (once per player tree) and
 *  again whenever "Who's playing?" closes. */
fun installHome() {
    if (homeInstalled) return
    homeInstalled = true
    Onboarding.start()
    CoroutineScope(AndroidUiDispatcher.Main + SupervisorJob()).launch {
        // A new player (or a new session) = a fresh tree on iOS, which re-decides the tour; so does
        // the picker going away.
        snapshotFlow { Triple(LudusProfiles.currentID, LudusProfiles.session, LudusProfiles.showPicker) }
            .drop(1)
            .collect { (_, _, picker) -> if (!picker) Onboarding.start() }
    }
}

@Composable
fun HomeScreen() { DarkSchemeBars(); HomeView() }

@Composable
fun WorldScreen(world: LudusWorld, onBack: () -> Unit) { DarkSchemeBars(); WorldView(world, onBack) }

@Composable
fun OnboardingScreen(onDone: () -> Unit) { DarkSchemeBars(); OnboardingRoute(onDone) }

/** "Who's playing?" (also shown over everything when `LudusProfiles.showPicker`). */
@Composable
fun PlayersScreen(onClose: () -> Unit) { DarkSchemeBars(); ProfilePickerView(onClose) }

@Composable
fun TabulariumScreen(onClose: () -> Unit) { DarkSchemeBars(); TabulariumView(onClose) }

@Composable
fun DuelScreen(onClose: () -> Unit) { DarkSchemeBars(); DuelView(onClose) }

/**
 * iOS runs the whole app in `.preferredColorScheme(.dark)`: the status bar's clock and icons are
 * always light, over the map's red wash, the vistas' dark top and the red pages alike. MainActivity's
 * `enableEdgeToEdge()` follows the system theme (dark icons on a light-mode phone), so every Home
 * screen asks for light system-bar icons itself.
 */
@Composable
private fun DarkSchemeBars() {
    val view = LocalView.current
    DisposableEffect(Unit) {
        (view.context as? Activity)?.window?.let { w ->
            WindowCompat.getInsetsController(w, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
        onDispose { }
    }
}

/** A plain "not ported yet" page (the Album's placeholder still uses it until its port lands). */
@Composable
internal fun PlaceholderScreen(title: String, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        LudusBackground()
        Column(Modifier.fillMaxSize().windowInsetsPadding(ludusSafeInsets).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            LudusCloseButton(onClick = onClose)
            LuText(title, luSerif(30f, FontWeight.Black), colorHex(Lu.ink))
            LuText("Not ported to Android yet", luFont(17f, Heavy), colorHex(Lu.inkDim))
        }
    }
}
