package com.timpsonlyceum.ludus.villa

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// MARK: - A furnishing's drawing as a card's picture (CardArt.swift `wingThumb(id:)`)

/** The drawing of a room's thing (by its id) framed for a card: fills [modifier]'s frame. */
@Composable
fun wingThumb(id: String, modifier: Modifier = Modifier) {
    when (id.take(4)) {
        "lib_" -> LibraryThumb(id, modifier)
        "cnt_" -> CountingThumb(id, modifier)
        "ode_" -> OdeumThumb(id, modifier)
        "har_" -> HarborThumb(id, modifier)
        "wrk_" -> WorkshopThumb(id, modifier)
        "coin", "tab_" -> TablinumThumb(id, modifier)
        "kit_" -> KitchenThumb(id, modifier)
        "pal_" -> PalaestraThumb(id, modifier)
        else -> Box(modifier)
    }
}
