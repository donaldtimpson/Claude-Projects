package com.timpson.sounditout

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import com.timpson.sounditout.core.KeyValueStore
import com.timpson.sounditout.core.MemoryStore
import com.timpson.sounditout.core.Progress
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.World
import com.timpson.sounditout.core.DrawingStore
import com.timpson.sounditout.draw.DrawLibrary
import com.timpson.sounditout.draw.example
import com.timpson.sounditout.nav.AppNavHost
import com.timpson.sounditout.nav.Route
import com.timpson.sounditout.ui.AwardToastHost
import com.timpson.sounditout.ui.LocalProfiles
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.LocalSettings
import com.timpson.sounditout.ui.SystemBarsInk
import com.timpson.sounditout.ui.WorldCrossfade
import com.timpson.sounditout.ui.theme.Skin

// Port of SoundItOutApp.swift's RootView + onAppear.
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as SoundItOutApp
        val progress = app.progress
        val profiles = app.profiles

        // DEBUG launch extras — the iOS `-screen`, `-world`, `-seed` arguments.
        val debug = BuildConfig.DEBUG
        val screen = if (debug) intent.getStringExtra("screen") else null
        val arg = if (debug) intent.getStringExtra("arg") else null
        val forcedWorld = if (debug) intent.getStringExtra("world") else null
        // `-fixeddeal`: every shuffle seeded as on iOS, so the two deal the same cards.
        if (debug && intent.getBooleanExtra("fixeddeal", false)) com.timpson.sounditout.core.Dice.fixed = true
        // `-realunlocks`: places open only when earned, as in release, so locked ones can be photographed.
        if (debug && intent.getBooleanExtra("realunlocks", false)) progress.debugUnlocksAllWorlds = false
        // `-soundhold n`: a sounding-out stops on its n-th sound, so both can be photographed lit.
        // `-drawtime t`: living pictures hold still at that moment, for photographs.
        if (debug) com.timpson.sounditout.draw.DrawArtDebug.frozenT = intent.getStringExtra("drawtime")?.toDoubleOrNull()
        // `-scenetime t`: every place's scene holds still at that moment, for photographs.
        if (debug) com.timpson.sounditout.ui.theme.SceneDebug.frozenT = intent.getStringExtra("scenetime")?.toDoubleOrNull()
        // `-bursttime g`: the read-it burst holds still at that point of its run, for photographs.
        if (debug) com.timpson.sounditout.ui.CelebrationDebug.frozenG = intent.getStringExtra("bursttime")?.toFloatOrNull()
        if (debug) intent.getIntExtra("soundhold", -1).takeIf { it >= 0 }?.let { com.timpson.sounditout.core.Voice.soundHold = it }

        // RootView.onAppear. Also after process death: Android then restores the
        // activity (savedInstanceState != null) into a fresh process whose Progress
        // was never loaded, so without this every earning would save to "solo".
        if (savedInstanceState == null || !app.appeared) {
            app.appeared = true
            progress.load(profiles.currentID)
            progress.openedToday()
            // Open into the current child's own world, if they have earned it.
            // Skipped when `world` forces a theme for screenshots.
            if (forcedWorld != null) {
                Skin.live.load(NoSave, forced = forcedWorld)
            } else {
                profiles.current?.world?.let { wid ->
                    val w = World.find(wid)
                    if (progress.opened(w)) Skin.live.set(w)
                }
            }
            if (debug && savedInstanceState == null) Seed.applyIfAsked(progress, intent.getIntExtra("seed", -1), intent.getBooleanExtra("seeddrawings", false), intent.getBooleanExtra("seedwriting", false))
            // `-pathfloor n`: what "Start them at" does, for a session further along the path.
            if (debug && savedInstanceState == null) intent.getIntExtra("pathfloor", -1).takeIf { it >= 0 }?.let { progress.setPathFloor(it) }
        }

        val start: Any = screen?.let { Route.forDebugScreen(it, arg) } ?: Route.Home

        setContent {
            // Type is fixed, whatever the system font size, as on iOS (which pins
            // Dynamic Type to its default): every word is sized to the card, tile
            // or game it sits in, and the reader is a small child. A larger setting
            // only pushed words out of their cards.
            val sys = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(sys.density, 1f),
                LocalProgress provides progress,
                LocalSettings provides app.settings,
                LocalProfiles provides profiles,
            ) {
                SystemBarsInk()
                // Anything earned surfaces here, over whatever the child is doing, so
                // the moment is attached to the action that caused it.
                // A world switch crossfades the whole app, as iOS animates Skin.live.set.
                WorldCrossfade {
                    AwardToastHost {
                        AppNavHost(start = start, onExit = { finish() })
                    }
                }
            }
        }
    }

    /** A forced (screenshot) world is shown but never saved. */
    private object NoSave : KeyValueStore by MemoryStore()
}

/** DEBUG: puts the app in a state worth photographing. `--ei seed 30` reads thirty
 *  words and grants whatever that earns, so the badge shelf and the worlds are
 *  populated; `--ez seeddrawings true` adds a fridge of finished pictures, and
 *  `--ez seedwriting true` every letter traced. */
object Seed {
    fun applyIfAsked(p: Progress, n: Int, drawings: Boolean, writing: Boolean = false) {
        if (n < 0) return
        p.reset()
        val c = ReadingContent.shared
        for (w in c.pictureWords.take(n)) p.readWord(w.word)
        for (l in c.letters.take(minOf(n, 26))) p.metLetter(l.lower)
        // A child this far along has heard the first sounds right in First Sound,
        // so the grown-ups' letter grid reads like a real child's, not a blank one.
        // It has also done the ear work (rhymes, Sound Hunt), so the path has moved on
        // to the first letters, not back at Hearing sounds.
        if (n >= 20 && drawings) {
            repeat(8) { p.rhymeGot(); p.blended() }
            for (l in c.letters.filter { it.lower in "satpin" }) {
                p.heardFirstSound(c.phoneme(l)); p.heardFirstSound(c.phoneme(l))
            }
        }
        // Every letter traced as well, so a child seeded with 100 words has honestly
        // earned every place (Fifty Words: Snow, One Hundred: Space, Every Letter
        // Written: Reef) for the places' screenshots. As iOS `-seedwriting`.
        if (writing) for (l in c.letters) p.wroteLetter(l.lower)
        p.pending.clear()          // seeding should not fire a stack of toasts
        if (drawings) {
            val store = DrawingStore.shared
            store.load(p.profileID)
            for (name in listOf("fish", "rocket", "house", "cat", "snowman")) {
                val pic = DrawLibrary.find(name) ?: continue
                store.keep(DrawLibrary.example(pic))
                p.drewPicture(name)
            }
            for (s in listOf("🦄", "🚀", "🐬", "🌈", "🦖")) p.keptSticker(s)
            p.pending.clear()
        }
    }
}
