package com.timpsonlyceum.ludus

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.key
import com.timpsonlyceum.ludus.core.LibraryVoice
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusProfiles
import com.timpsonlyceum.ludus.core.LudusProgress
import com.timpsonlyceum.ludus.core.LudusStore
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.ToneSynth
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadePraise
import com.timpsonlyceum.ludus.nav.LudusNav
import com.timpsonlyceum.ludus.nav.LudusRoot
import com.timpsonlyceum.ludus.nav.installAlbum
import com.timpsonlyceum.ludus.nav.installHome

/**
 * Ludus — the kids' arcade (LudusApp.swift). One activity; every screen is a route (nav/LudusNav.kt).
 * Phones are held portrait; tablets (smallest width ≥ 600 dp) turn every way.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LudusDebug.load(intent)
        holdOrientation(resources.configuration)
        enableEdgeToEdge()
        LudusProfiles.start()          // picks the player's save before any screen reads it
        installHome()
        installAlbum()                 // (the album's migration runs before the LUDUS_BEST hook, as on iOS)
        // DEBUG LUDUS_BEST=n: LUDUS_GAME's best level is n (its laurels up to n already won).
        val bestGame = LudusDebug.env("LUDUS_GAME")
        val best = LudusDebug.int("LUDUS_BEST")
        if (bestGame != null && best != null) LudusStore.defaults.set(LudusProgress.levelKey(bestGame), best)
        // LUDUS_PLAYS=n: LUDUS_GAME has been started n times (2+ skips the spoken how-to);
        // (LUDUS_STREAK=n, read in ArcadeModel.lastStreak: the "Beat ×n" dare on every 3-2-1.)
        LudusDebug.int("LUDUS_PLAYS")?.let { n -> if (bestGame != null) LudusStore.defaults.set(com.timpsonlyceum.ludus.core.LudusPlays.key(bestGame), n) }
        LibraryVoice.warm()            // the speech engine takes a moment to wake
        if (LudusDebug.has("LUDUS_SELFCHECK")) { Sfx.selfCheck(); ArcadePraise.selfCheck() }
        if (LudusDebug.has("LUDUS_SYNTH_TEST")) ToneSynth.shared.selfTest()
        if (savedInstanceState == null) LudusNav.startFromDebug()
        setContent {
            // A new player = a fresh tree, so every screen re-reads that player's save.
            key(LudusProfiles.currentID, LudusProfiles.session) { LudusRoot() }
            if (LudusDebug.has("LUDUS_FONTPROBE")) com.timpsonlyceum.ludus.core.FontProbe()
            if (LudusDebug.has("LUDUS_GLYPHPROBE")) com.timpsonlyceum.ludus.core.GlyphProbe()
        }
    }

    /**
     * Phones are held portrait; anything 600 dp or wider (tablets, an unfolded foldable) turns every
     * way. Re-checked on every configuration change, because the activity is never recreated:
     * folding a foldable onto its outer (phone) screen locks portrait again, unfolding frees it.
     *
     * Android 16 (target 36) ignores orientation requests on displays 600 dp and wider anyway, so a
     * large screen always gets the free rotation it would have had here. Every screen picks its
     * phone or sideways layout from the window's size (kit/LudusStage.kt), never from the device
     * kind, so any window shape lays out.
     */
    private fun holdOrientation(config: Configuration) {
        val want = if (config.smallestScreenWidthDp >= 600)
            ActivityInfo.SCREEN_ORIENTATION_FULL_USER else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        if (requestedOrientation != want) requestedOrientation = want
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        holdOrientation(newConfig)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        LudusDebug.load(intent)
    }

    override fun onStart() {
        super.onStart()
        LudusProfiles.sceneChanged(true) { ArcadeModel.live?.finish("Time for a new player") }
    }

    override fun onStop() {
        super.onStop()
        LudusProfiles.sceneChanged(false) {}
    }
}
