package com.timpsonlyceum.ludus.villa

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// MARK: - Wing: Counting (WingCounting.swift) — placeholder room until the drawings land

val countingItems: List<VillaItem> = listOf(
    VillaItem("cnt_pebbles", "Counting Pebbles", VillaCategory.garden, VillaPrice.denarii(40), "Calculi: our word \"calculate\" comes from them.", "counting"),
    VillaItem("cnt_rods", "Measuring Rods", VillaCategory.garden, VillaPrice.denarii(60), "A Roman foot was a little shorter than ours.", "counting"),
    VillaItem("cnt_abacus", "Abacus", VillaCategory.garden, VillaPrice.denarii(70), "Romans counted with beads that slid in grooves.", "counting"),
    VillaItem("cnt_scale", "Steelyard Scale", VillaCategory.garden, VillaPrice.denarii(90), "Slide the weight along the arm until it balances.", "counting"),
    VillaItem("cnt_chest", "Strongbox", VillaCategory.garden, VillaPrice.denarii(105), "An iron-bound chest for the family's coins.", "counting"),
    VillaItem("cnt_groma", "Groma", VillaCategory.garden, VillaPrice.denarii(135), "A surveyor's cross for laying out straight roads.", "counting"),
    VillaItem("cnt_mosaic", "Numeral Mosaic", VillaCategory.garden, VillaPrice.denarii(150), "I, V, X, L, C, D and M in tiny tiles.", "counting"),
    VillaItem("cnt_archimedes", "Bust of Archimedes", VillaCategory.garden, VillaPrice.denarii(180), "The genius of Syracuse: levers, circles, \"Eureka!\"", "counting"),
)

@Composable
internal fun CountingRoom(s: WingState) {
    WingRoom { _, _ -> }
}

@Composable
fun CountingThumb(id: String, modifier: Modifier = Modifier) {
    Box(modifier)
}
