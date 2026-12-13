package com.timpsonlyceum.ludus.villa

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// MARK: - Wing: Odeum (WingOdeum.swift) — placeholder room until the drawings land

val odeumItems: List<VillaItem> = listOf(
    VillaItem("ode_cymbals", "Cymbals", VillaCategory.garden, VillaPrice.denarii(45), "Little bronze cymbals clashed in parades.", "odeum"),
    VillaItem("ode_pipes", "Pan Pipes", VillaCategory.garden, VillaPrice.denarii(50), "Reeds of different lengths: short ones sing high.", "odeum"),
    VillaItem("ode_drum", "Tympanum", VillaCategory.garden, VillaPrice.denarii(60), "A Roman hand drum, beaten with the palm.", "odeum"),
    VillaItem("ode_aulos", "Double Pipes", VillaCategory.garden, VillaPrice.denarii(75), "Romans called them the tibia: two pipes played at once.", "odeum"),
    VillaItem("ode_lyre", "Lyre", VillaCategory.garden, VillaPrice.denarii(90), "Strings over a tortoise-shell sound box.", "odeum"),
    VillaItem("ode_masks", "Theatre Masks", VillaCategory.garden, VillaPrice.denarii(105), "Actors wore masks: smiling for comedy, sad for tragedy.", "odeum"),
    VillaItem("ode_cornu", "Cornu", VillaCategory.garden, VillaPrice.denarii(135), "A great G-shaped bronze horn that signalled the legions.", "odeum"),
    VillaItem("ode_organ", "Water Organ", VillaCategory.garden, VillaPrice.denarii(300), "The hydraulis: water in its tank kept the air pressure steady for the pipes.", "odeum"),
)

@Composable
internal fun OdeumRoom(s: WingState) {
    WingRoom { _, _ -> }
}

@Composable
fun OdeumThumb(id: String, modifier: Modifier = Modifier) {
    Box(modifier)
}
