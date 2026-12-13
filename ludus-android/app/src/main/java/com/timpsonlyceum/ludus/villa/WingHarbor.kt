package com.timpsonlyceum.ludus.villa

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// MARK: - Wing: Harbor (WingHarbor.swift) — placeholder room until the drawings land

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

@Composable
internal fun HarborRoom(s: WingState) {
    WingRoom { _, _ -> }
}

@Composable
fun HarborThumb(id: String, modifier: Modifier = Modifier) {
    Box(modifier)
}
