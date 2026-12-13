package com.timpsonlyceum.ludus.villa

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// MARK: - Wing: Palaestra (WingPalaestra.swift) — placeholder room until the drawings land

val palaestraItems: List<VillaItem> = listOf(
    VillaItem("pal_tali", "Knucklebones", VillaCategory.garden, VillaPrice.denarii(40), "Tali: toss them and see how they land.", "palaestra"),
    VillaItem("pal_sand", "Wrestling Sand", VillaCategory.garden, VillaPrice.denarii(45), "Wrestlers trained on soft sand.", "palaestra"),
    VillaItem("pal_discus", "Discus", VillaCategory.garden, VillaPrice.denarii(50), "Throw it far: a Greek and Roman sport.", "palaestra"),
    VillaItem("pal_dummy", "Training Post", VillaCategory.garden, VillaPrice.denarii(60), "Gladiators practised on a wooden post, the palus.", "palaestra"),
    VillaItem("pal_weights", "Jumping Weights", VillaCategory.garden, VillaPrice.denarii(70), "Halteres: athletes swung them to jump farther.", "palaestra"),
    VillaItem("pal_board", "Latrunculi Board", VillaCategory.garden, VillaPrice.denarii(75), "A Roman game of strategy, a little like chess.", "palaestra"),
    VillaItem("pal_maze", "Labyrinth Mosaic", VillaCategory.garden, VillaPrice.denarii(135), "A maze in tiles, like the one Theseus solved.", "palaestra"),
    VillaItem("pal_horse", "Racehorse", VillaCategory.garden, VillaPrice.denarii(225), "A champion of the Circus Maximus.", "palaestra"),
)

@Composable
internal fun PalaestraRoom(s: WingState) {
    WingRoom { _, _ -> }
}

@Composable
fun PalaestraThumb(id: String, modifier: Modifier = Modifier) {
    Box(modifier)
}
