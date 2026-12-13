package com.timpsonlyceum.ludus.villa

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// MARK: - Wing: Kitchen (WingKitchen.swift) — placeholder room until the drawings land

val kitchenItems: List<VillaItem> = listOf(
    VillaItem("kit_figs", "Fig Basket", VillaCategory.garden, VillaPrice.denarii(40), "Fresh figs from the villa's own trees.", "kitchen"),
    VillaItem("kit_honey", "Honey Pots", VillaCategory.garden, VillaPrice.denarii(45), "Romans sweetened food with honey; sugar was a rare medicine from India.", "kitchen"),
    VillaItem("kit_garum", "Garum Jar", VillaCategory.garden, VillaPrice.denarii(50), "A salty fish sauce Romans put on almost everything.", "kitchen"),
    VillaItem("kit_amphorae", "Olive Oil Jars", VillaCategory.garden, VillaPrice.denarii(60), "Olive oil for cooking, for lamps, and for washing: Romans oiled their skin and scraped it clean.", "kitchen"),
    VillaItem("kit_hearth", "Cooking Hearth", VillaCategory.garden, VillaPrice.denarii(80), "Pots bubbled on a raised stone hearth.", "kitchen"),
    VillaItem("kit_quern", "Grain Mill", VillaCategory.garden, VillaPrice.denarii(90), "Two stones grind wheat into flour.", "kitchen"),
    VillaItem("kit_oven", "Bread Oven", VillaCategory.garden, VillaPrice.denarii(105), "Round loaves were marked in eight slices before baking.", "kitchen"),
    VillaItem("kit_table", "Market Table", VillaCategory.garden, VillaPrice.denarii(120), "Fruit, cheese and eggs, ready to sell.", "kitchen"),
)

@Composable
internal fun KitchenRoom(s: WingState) {
    WingRoom { _, _ -> }
}

@Composable
fun KitchenThumb(id: String, modifier: Modifier = Modifier) {
    Box(modifier)
}
