package com.timpsonlyceum.ludus.villa

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// MARK: - Wing: Workshop (WingWorkshop.swift) — placeholder room until the drawings land

val workshopItems: List<VillaItem> = listOf(
    VillaItem("wrk_herbs", "Herb Garden", VillaCategory.garden, VillaPrice.denarii(50), "Mint, rosemary and thyme, for cooking and medicine.", "workshop"),
    VillaItem("wrk_anvil", "Anvil and Hammer", VillaCategory.garden, VillaPrice.denarii(60), "Beat hot iron into shape.", "workshop"),
    VillaItem("wrk_wheel", "Potter's Wheel", VillaCategory.garden, VillaPrice.denarii(80), "Spin wet clay into pots.", "workshop"),
    VillaItem("wrk_forge", "Forge", VillaCategory.garden, VillaPrice.denarii(105), "Hot enough to soften iron for the smith.", "workshop"),
    VillaItem("wrk_glass", "Glass Furnace", VillaCategory.garden, VillaPrice.denarii(120), "Romans blew glass into cups and bottles.", "workshop"),
    VillaItem("wrk_clock", "Water Clock", VillaCategory.garden, VillaPrice.denarii(135), "A clepsydra: dripping water tells the time.", "workshop"),
    VillaItem("wrk_screw", "Archimedes' Screw", VillaCategory.garden, VillaPrice.denarii(165), "Turn the handle and water climbs uphill.", "workshop"),
    VillaItem("wrk_steam", "Steam Ball", VillaCategory.garden, VillaPrice.denarii(240), "Hero of Alexandria's aeolipile, spun by steam.", "workshop"),
)

@Composable
internal fun WorkshopRoom(s: WingState) {
    WingRoom { _, _ -> }
}

@Composable
fun WorkshopThumb(id: String, modifier: Modifier = Modifier) {
    Box(modifier)
}
