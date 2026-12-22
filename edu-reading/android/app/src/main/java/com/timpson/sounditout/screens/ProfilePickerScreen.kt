package com.timpson.sounditout.screens

import com.timpson.sounditout.ui.safeArea
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.Profile
import com.timpson.sounditout.core.World
import com.timpson.sounditout.nav.Route
import com.timpson.sounditout.ui.BackChevron
import com.timpson.sounditout.ui.LocalNav
import com.timpson.sounditout.ui.LocalProfiles
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.WorldGround
import com.timpson.sounditout.ui.theme.andika
import com.timpson.sounditout.ui.theme.hex
import com.timpson.sounditout.ui.theme.systemSize

// Port of ProfilePicker (Views/WorldView.swift).
// Signing in, for someone who cannot read: a wall of faces, and you point at your
// own. Each card can also be opened and made your own — picking a face and a colour
// is a small game a child enjoys, so the pencil is right there on the card rather
// than hidden behind the grown-up gate.
//
// iOS presents the editor as a sheet; here it is pushed (Route.ProfileEditor).
@Composable
fun ProfilePickerScreen() {
    val profiles = LocalProfiles.current
    val progress = LocalProgress.current
    val nav = LocalNav.current

    fun play(p: Profile) {
        profiles.select(p)
        progress.load(p.id)
        // Their world returns with them — but only if they have actually opened it
        // (a card from another device, or a locked pick, falls back to classroom).
        p.world?.let { wid ->
            val w = World.find(wid)
            if (progress.opened(w)) Skin.live.set(w)
        }
        nav.back()
    }

    Box(Modifier.fillMaxSize()) {
        WorldGround()
        Column(
            Modifier.fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeArea)
                .verticalScroll(rememberScrollState())
                .padding(top = 44.dp)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text("Who's playing?", style = andika(26, bold = true), color = Skin.live.onSky)
            AdaptiveCells(profiles.all + listOf<Profile?>(null), min = 104.dp, spacing = 12.dp, rowSpacing = 12.dp) { p ->
                if (p != null) ProfileCard(p, mine = p.id == profiles.currentID, onPlay = { play(p) }) {
                    nav.go(Route.ProfileEditor(p.id))
                } else AddTile { nav.go(Route.ProfileEditor(null)) }
            }
        }
        BackChevron(Modifier.windowInsetsPadding(WindowInsets.safeArea).padding(start = 10.dp, top = 6.dp))
    }
}

/** A child's card: their face on their own colour, big enough to point at. Tap to
 *  play as them; the small pencil opens the card for editing. */
@Composable
private fun ProfileCard(p: Profile, mine: Boolean, onPlay: () -> Unit, onEdit: () -> Unit) {
    val colour = hex(p.colour)
    val shape = RoundedCornerShape(18.dp)
    Box(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth()
                .plainButton(p.name, onPlay)
                .clip(shape)
                .background(Skin.live.card)
                .background(colour.copy(alpha = 0.14f))
                .border(if (mine) 3.dp else 1.5.dp, colour, shape)
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(p.face, style = systemSize(44f))
            Text(p.name, style = andika(15, bold = true), color = Skin.live.cardInk)
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(6.dp)
                .plainButton("Edit ${p.name}", onEdit)
                .background(Skin.live.card, CircleShape)
                .border(1.dp, colour.copy(alpha = 0.4f), CircleShape)
                .padding(7.dp),
        ) {
            Icon(Icons.Rounded.Edit, null, tint = colour, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun AddTile(onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .plainButton("New card", onClick)
            .roundStroke(Skin.live.onSkySoft.copy(alpha = Skin.live.onSkySoft.alpha * 0.45f), 2.dp, 18.dp, dash = listOf(6f, 4f))
            .padding(vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Rounded.Add, null, tint = Skin.live.onSkySoft, modifier = Modifier.size(32.dp))
        Text("New card", style = andika(15), color = Skin.live.onSkySoft)
    }
}
