package com.timpsonlyceum.ludus.nav

import androidx.compose.runtime.Composable

// MARK: - PLACEHOLDERS owned by the Album port (Album + Prizes). Replace the bodies with the real
// port; keep the signatures (LudusNav and MainActivity call them).

/**
 * Called once at launch (MainActivity), after the player's save is chosen: the Album's start-up
 * work — `Album.migrateAll()`, the prizes-PIN reset, the DEBUG album seeds (LUDUS_ALBUM, …) and
 * `ArcadeHooks.goalView = { result -> EconomyGoalView() }` (the game-over card's saving goal).
 */
fun installAlbum() {}

@Composable
fun AlbumScreen(onClose: () -> Unit) = PlaceholderScreen("Album", onClose)
