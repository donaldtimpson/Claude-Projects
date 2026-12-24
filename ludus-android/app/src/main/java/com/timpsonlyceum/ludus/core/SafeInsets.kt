package com.timpsonlyceum.ludus.core

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

/** The least safe area the screens under it lay out against (see [ArcadeSafeArea]); null = none. */
val LocalSafeFloor = compositionLocalOf<WindowInsets?> { null }

/** The safe area, as iOS keeps it: a hidden status bar still keeps its room at the top (games,
 *  the album and the villa hide it), so the top bar sits at the same height on every screen and
 *  never hugs the screen's top edge, whether or not the status bar has finished sliding away.
 *  Inside a game on a phone it is at least the iPhone's safe area ([ArcadeSafeArea]). */
@OptIn(ExperimentalLayoutApi::class)
val ludusSafeInsets: WindowInsets
    @Composable get() {
        val base = WindowInsets.safeDrawing.union(WindowInsets.statusBarsIgnoringVisibility)
        return LocalSafeFloor.current?.let { base.union(it) } ?: base
    }

/**
 * A game on a phone lays out on the same play area as on an iPhone: the iPhone's safe area (62 pt
 * under the Dynamic Island, 34 pt over the home indicator) is the least room kept at the top and
 * the bottom. An Android phone's status and gesture bars are shorter, so without it the play area
 * came out taller and every scene a little larger and placed differently than on the iPhone.
 * Phones only (a tablet keeps its own bars' room, as an iPad does).
 */
object ArcadeSafeArea {
    const val TOP = 62f
    const val BOTTOM = 34f
}
