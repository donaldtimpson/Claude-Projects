package com.timpsonlyceum.ludus.villa

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlin.math.min

// MARK: - Wing: Palaestra (WingPalaestra.swift; see VillaEstate.kt)
//
// Open air: a shady colonnade along the back, a herm of Hermes and raked sand (palaestraBackdrop).
// Every item is drawn in WingPalaestraArt.kt.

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

private class PalSpot(val x: Float, val y: Float, val size: Float)

/** Where each thing stands (its feet, in canvas fractions) and how big its box is (canvas widths). */
private val palaestraSpots: Map<String, PalSpot> = mapOf(
    "pal_horse" to PalSpot(0.17f, 0.665f, 0.32f),          // at its rail by the colonnade
    "pal_dummy" to PalSpot(0.85f, 0.675f, 0.24f),
    "pal_maze" to PalSpot(0.5f, 0.815f, 0.46f),            // laid flat in the middle of the yard
    "pal_board" to PalSpot(0.82f, 0.865f, 0.22f),
    "pal_sand" to PalSpot(0.205f, 0.955f, 0.3f),
    "pal_tali" to PalSpot(0.44f, 0.96f, 0.13f),
    "pal_weights" to PalSpot(0.6f, 0.975f, 0.15f),
    "pal_discus" to PalSpot(0.86f, 0.985f, 0.13f),
)

@Composable
internal fun PalaestraRoom(s: WingState) {
    WingRoom(floor = PalC.sand, floorLine = PalaestraBackdrop.floorLine, outdoor = true) { w, h ->
        val things = palaestraItems.filter { s.has(it.id) }.mapNotNull { item ->
            palaestraSpots[item.id]?.let { p ->
                // the mosaic lies flat on the ground: always under whatever stands near it
                WingPlaced(item.id, p.x, p.y, p.size, z = if (item.id == "pal_maze") 0f else p.y) { sz ->
                    palaestraArt(item.id, sz.width, sz.height)
                }
            }
        }
        WingStage(s, w, h, things) {
            WingCanvas(Modifier.fillMaxSize()) { palaestraBackdrop(w, h) }
        }
    }
}

@Composable
fun PalaestraThumb(id: String, modifier: Modifier = Modifier) {
    WingCanvas(modifier) { sz ->
        val w = sz.width
        val h = sz.height
        val side = min(w, h)
        // the picture stands on the bottom of the card (the Swift bottom padding falls outside the
        // GeometryReader's frame, so it does not lift it)
        fun at(s: Float, dy: Float, draw: WD.() -> Unit) = moved((w - s) / 2, h - s + dy) { draw() }
        when (id) {
            // flat things: show them tipped up toward the viewer so the pattern reads
            "pal_maze" -> { val s = side * 0.9f; at(s, 0f) { plMaze(s, s, 38f) } }
            "pal_tali" -> { val s = side * 0.95f; at(s, side * 0.04f) { plTali(s, s) } }
            "pal_sand" -> { val s = side * 1.12f; at(s, side * 0.03f) { plSandPit(s, s) } }
            else -> { val s = side * 0.98f; at(s, 0f) { palaestraArt(id, s, s) } }
        }
    }
}
