package com.timpsonlyceum.ludus.villa

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// MARK: - Wing: Tablinum (WingTablinum.swift) — placeholder room until the drawings land

val tablinumItems: List<VillaItem> = listOf(
    VillaItem("coin_janus", "Janus As", VillaCategory.garden, VillaPrice.denarii(40), "A bronze coin with two-faced Janus, god of doorways.", "tablinum"),
    VillaItem("coin_wolf", "She-Wolf Coin", VillaCategory.garden, VillaPrice.denarii(45), "Silver: the wolf that fed the twins Romulus and Remus.", "tablinum"),
    VillaItem("coin_nero", "Nero Sestertius", VillaCategory.garden, VillaPrice.denarii(75), "A big brass coin of the emperor Nero.", "tablinum"),
    VillaItem("coin_caesar", "Caesar Denarius", VillaCategory.garden, VillaPrice.denarii(90), "Julius Caesar: the first living Roman on a coin, 44 BC.", "tablinum"),
    VillaItem("coin_trajan", "Trajan Denarius", VillaCategory.garden, VillaPrice.denarii(90), "Under Trajan the empire was at its largest.", "tablinum"),
    VillaItem("coin_augustus", "Augustus Aureus", VillaCategory.garden, VillaPrice.denarii(120), "Rome's first emperor, in gold.", "tablinum"),
    VillaItem("coin_hadrian", "Hadrian Aureus", VillaCategory.garden, VillaPrice.denarii(135), "The emperor who built a wall across Britain.", "tablinum"),
    VillaItem("coin_constantine", "Constantine Solidus", VillaCategory.garden, VillaPrice.denarii(180), "A gold coin that stayed in use for over 700 years.", "tablinum"),
    VillaItem("tab_masks", "Ancestor Masks", VillaCategory.garden, VillaPrice.denarii(150), "Roman families kept wax masks of their ancestors.", "tablinum"),
)

@Composable
internal fun TablinumRoom(s: WingState) {
    WingRoom { _, _ -> }
}

@Composable
fun TablinumThumb(id: String, modifier: Modifier = Modifier) {
    Box(modifier)
}
