package com.timpsonlyceum.ludus.villa

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import com.timpsonlyceum.ludus.core.AmbientTrack
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

// MARK: - Wing: Harbor (WingHarbor.swift; see VillaEstate.kt)
//
// Open air: sky and a far headland, the sea with a gentle swell, a stone mole and the paved quay
// (harborBackdrop). Every item is drawn in WingHarborArt.kt.

val harborItems: List<VillaItem> = listOf(
    VillaItem("har_nets", "Fishing Nets", VillaCategory.garden, VillaPrice.denarii(45), "Fish was a favorite Roman dinner.", "harbor"),
    VillaItem("har_anchor", "Anchor", VillaCategory.garden, VillaPrice.denarii(60), "Roman anchors were made of wood and lead.", "harbor"),
    VillaItem("har_amphora", "Cargo Jars", VillaCategory.garden, VillaPrice.denarii(70), "Amphorae of oil and wine sailed across the sea.", "harbor"),
    VillaItem("har_boat", "Rowing Boat", VillaCategory.garden, VillaPrice.denarii(75), "Row out into the bay to fish.", "harbor"),
    VillaItem("har_dolphin", "Leaping Dolphin", VillaCategory.garden, VillaPrice.denarii(90), "Sailors thought dolphins brought good luck.", "harbor"),
    VillaItem("har_map", "Map Table", VillaCategory.garden, VillaPrice.denarii(120), "Romans called the Mediterranean Mare Nostrum: our sea.", "harbor"),
    VillaItem("har_lighthouse", "Little Lighthouse", VillaCategory.garden, VillaPrice.denarii(180), "Like the Pharos of Alexandria, a wonder of the world.", "harbor"),
    VillaItem("har_ship", "Merchant Ship", VillaCategory.garden, VillaPrice.denarii(270), "A big-bellied cargo ship with a square sail.", "harbor"),
)

private class HarSpot(val x: Float, val y: Float, val size: Float)

/** Where each thing stands (its feet, in canvas fractions) and how big its box is (canvas widths). */
private val harborSpots: Map<String, HarSpot> = mapOf(
    "har_lighthouse" to HarSpot(0.87f, 0.507f, 0.28f),     // at the end of the stone mole
    "har_ship" to HarSpot(0.4f, 0.578f, 0.44f),            // riding at anchor in the bay
    "har_dolphin" to HarSpot(0.68f, 0.64f, 0.25f),
    "har_boat" to HarSpot(0.22f, 0.662f, 0.22f),           // moored against the quay
    "har_anchor" to HarSpot(0.36f, 0.8f, 0.15f),
    "har_nets" to HarSpot(0.14f, 0.87f, 0.26f),
    "har_amphora" to HarSpot(0.86f, 0.9f, 0.22f),
    "har_map" to HarSpot(0.58f, 0.975f, 0.3f),
)

@Composable
internal fun HarborRoom(s: WingState) {
    WingRoom(floor = HarC.quay, floorLine = HarborBackdrop.quayEdge, outdoor = true) { w, h ->
        val things = harborItems.filter { s.has(it.id) }.mapNotNull { item ->
            harborSpots[item.id]?.let { p ->
                // things on the water ride the swell
                val afloat = item.id == "har_ship" || item.id == "har_boat"
                WingPlaced(item.id, p.x, p.y, p.size, z = p.y, wholeBox = afloat) { sz ->
                    if (afloat) {
                        motion(Rect(0f, 0f, sz.width, sz.height), anchor = UP.bottom, pad = 0.05f, tracks = {
                            listOf(
                                AmbientTrack("transform.rotation.z", 2 * PI / 0.9) { sin(it * 0.9 + p.x * 3.0) * 1.2 * PI / 180 },
                                AmbientTrack("transform.translation.y", 2 * PI / 1.1) { sin(it * 1.1 + p.x * 5.0) * h * 0.004 },
                            )
                        }) { harborArt(item.id, sz.width, sz.height) }
                    } else {
                        harborArt(item.id, sz.width, sz.height)
                    }
                }
            }
        }
        WingStage(s, w, h, things) {
            WingCanvas(Modifier.fillMaxSize()) { harborBackdrop(w, h) }
        }
    }
}

@Composable
fun HarborThumb(id: String, modifier: Modifier = Modifier) {
    WingCanvas(modifier) { sz ->
        val w = sz.width
        val h = sz.height
        val afloat = id == "har_ship" || id == "har_boat" || id == "har_dolphin"
        if (afloat) {
            val sea = Rect(0f, h - h * 0.3f, w, h)
            fill(rrectP(sea, 7f), lg(HarC.seaFar, HarC.sea), sea)
        }
        // the art (min(w, h) * 0.98 square) sits on the bottom, lifted by its bottom padding
        val s = min(w, h) * 0.98f
        val pad = if (afloat) h * 0.02f else h * 0.03f
        moved((w - s) / 2, h - pad - s) { harborArt(id, s, s) }
    }
}
