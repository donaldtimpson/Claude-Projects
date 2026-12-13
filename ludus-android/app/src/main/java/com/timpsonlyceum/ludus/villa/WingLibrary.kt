package com.timpsonlyceum.ludus.villa

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// MARK: - Wing: Library (WingLibrary.swift) — placeholder room until the drawings land

val libraryItems: List<VillaItem> = listOf(
    VillaItem("lib_tablet", "Wax Tablet", VillaCategory.garden, VillaPrice.denarii(45), "Write with a stylus, smooth the wax, write again.", "library"),
    VillaItem("lib_lamp", "Oil Lamp", VillaCategory.garden, VillaPrice.denarii(50), "Romans read at night by olive-oil lamps.", "library"),
    VillaItem("lib_shelf", "Scroll Shelf", VillaCategory.garden, VillaPrice.denarii(60), "Roman books were scrolls, kept in pigeonholes.", "library"),
    VillaItem("lib_capsa", "Scroll Bucket", VillaCategory.garden, VillaPrice.denarii(70), "A capsa: a round box for carrying scrolls.", "library"),
    VillaItem("lib_desk", "Writing Desk", VillaCategory.garden, VillaPrice.denarii(80), "Soot ink, a reed pen and a sheet of papyrus.", "library"),
    VillaItem("lib_couch", "Reading Couch", VillaCategory.garden, VillaPrice.denarii(120), "Romans often read lying down on a couch.", "library"),
    VillaItem("lib_homer", "Bust of Homer", VillaCategory.garden, VillaPrice.denarii(180), "The Greek poet who told of Odysseus and the Cyclops.", "library"),
    VillaItem("lib_virgil", "Virgil's Aeneid", VillaCategory.garden, VillaPrice.denarii(225), "Rome's great poem: Aeneas sails from Troy to Italy.", "library"),
)

@Composable
internal fun LibraryRoom(s: WingState) {
    WingRoom { _, _ -> }
}

@Composable
fun LibraryThumb(id: String, modifier: Modifier = Modifier) {
    Box(modifier)
}
