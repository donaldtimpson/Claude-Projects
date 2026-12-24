package com.timpsonlyceum.ludus.nav

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.compose.runtime.Composable
import com.timpsonlyceum.ludus.album.Album
import com.timpsonlyceum.ludus.album.AlbumCheck
import com.timpsonlyceum.ludus.album.AlbumView
import com.timpsonlyceum.ludus.album.AlbumWelcomeCard
import com.timpsonlyceum.ludus.album.homeBadge
import com.timpsonlyceum.ludus.home.HomeAlbum
import com.timpsonlyceum.ludus.album.EconomyGoalView
import com.timpsonlyceum.ludus.album.GrownUpPIN
import com.timpsonlyceum.ludus.core.Ludus
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.kit.ArcadeHooks

// MARK: - The Album port's entry points (Album + Prizes; the code lives in album/).

private var installed = false
private var seeded = false

/**
 * Called once at launch (MainActivity), after the player's save is chosen: the Album's start-up
 * work (LudusApp.swift's init) — the prizes-PIN reset, the DEBUG old-villa demo, `Album.migrateAll()`,
 * `ArcadeHooks.goalView = { EconomyGoalView() }` (the game-over card's saving goal), the Album
 * self-check, and the DEBUG album seeds (LUDUS_ALBUM, LUDUS_GIFT).
 */
fun installAlbum() {
    if (!installed) GrownUpPIN.debugSeed()   // DEBUG LUDUS_PIN / LUDUS_PIN_RESET (captures)
    GrownUpPIN.honourSettingsReset()   // Settings → Apps → Ludus → Additional settings → "Reset prizes PIN"
    if (!installed) {
        installed = true
        // …and on every return to the app (iOS: scenePhase .active)
        (Ludus.context as? Application)?.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) = GrownUpPIN.honourSettingsReset()
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }
    if (LudusDebug.has("LUDUS_MIGRATE_DEMO")) AlbumCheck.seedOldVilla()
    Album.migrateAll()                  // once per player: the Villa becomes the Album (economy v2)
    // The home bar's gold dot and the one-time "Your villa became an album" card (home/AlbumLink.kt).
    HomeAlbum.homeBadge = { Album.homeBadge }
    HomeAlbum.welcomeDue = { Album.load().welcome == true }
    HomeAlbum.clearWelcome = { Album.store(Album.load().copy(welcome = null)) }
    HomeAlbum.welcomeCard = { onOpen, onClose -> AlbumWelcomeCard(onOpen, onClose) }
    // The game-over card's goal: what the child is saving for, as a picture and a fill bar.
    ArcadeHooks.goalView = { _ -> EconomyGoalView() }
    if (LudusDebug.has("LUDUS_SELFCHECK")) AlbumCheck.run()
    // LUDUS_ALBUM=empty|starter|half|full|tarnish sets the album (once per launch)
    val m = LudusDebug.env("LUDUS_ALBUM")
    if (m != null && !seeded) { seeded = true; AlbumCheck.seed(m) }
    // Android-only DEBUG hook, for side-by-side captures: LUDUS_STALL=id,id,id stocks the stall with
    // exactly these cards (the iOS stall is random; read it from the simulator's save and pass it here).
    LudusDebug.env("LUDUS_STALL")?.let { ids ->
        val s = Album.load()
        Album.store(s.copy(stall = ids.split(",").map { it.trim() }.filter { it.isNotEmpty() }, stallRun = Album.runs))
    }
    // …and LUDUS_GOAL=<card id | prize:id> sets the saving goal.
    LudusDebug.env("LUDUS_GOAL")?.let { g -> Album.store(Album.load().copy(goal = g)) }
    // …and LUDUS_TARNISH_ONLY=id,id: every other tarnished card is bright again (a small polishing round).
    LudusDebug.env("LUDUS_TARNISH_ONLY")?.let { ids ->
        val keep = ids.split(",").map { it.trim() }.toSet()
        val s = Album.load()
        val now = Main.wallMillis() / 1000.0
        Album.store(s.copy(cards = s.cards.mapValues { (id, st) ->
            if (id !in keep && st.gilded != null && Album.look(st) == com.timpsonlyceum.ludus.album.CardLook.tarnished) st.copy(gilded = now) else st
        }))
    }
}

@Composable
fun AlbumScreen(onClose: () -> Unit) = AlbumView(onClose)
