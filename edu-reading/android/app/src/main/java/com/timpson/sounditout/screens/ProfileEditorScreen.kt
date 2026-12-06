package com.timpson.sounditout.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.Buzz
import com.timpson.sounditout.core.Profile
import com.timpson.sounditout.core.Profiles
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.ui.LocalNav
import com.timpson.sounditout.ui.LocalProfiles
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.Theme
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.andika
import com.timpson.sounditout.ui.theme.hex
import com.timpson.sounditout.ui.theme.kerning
import com.timpson.sounditout.ui.theme.softShadow
import com.timpson.sounditout.ui.theme.systemSize

// Port of ProfileEditor (Views/WorldView.swift).
// Making a card, or changing one. The same screen does both: a live preview at the
// top shows the child exactly what they are building as they pick a face and a
// colour. No reading required to use it — the name is the one optional, adult part.
// A sheet on iOS (Cancel / Done in its toolbar); a pushed route here.
@Composable
fun ProfileEditorScreen(editing: Profile? = null) {
    val profiles = LocalProfiles.current
    val progress = LocalProgress.current
    val nav = LocalNav.current
    // Held for the life of the screen, so removing the card doesn't blank it mid-exit.
    val card = remember { editing }

    var name by rememberSaveable { mutableStateOf(card?.name ?: "") }
    var face by rememberSaveable { mutableStateOf(card?.face ?: Profiles.faces.random()) }
    var colour by rememberSaveable { mutableLongStateOf(card?.colour ?: Profiles.colours.random()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var answer by remember { mutableStateOf("") }

    fun done() {
        val finalName = name.trim().ifEmpty { "Me" }
        if (card != null) {
            profiles.update(card, finalName, face, colour)
        } else {
            val p = profiles.add(finalName, face, colour)
            progress.load(p.id)
        }
        Voice.chime()
        nav.back()
    }

    TitledPage(
        title = if (card == null) "Make a card" else "Your card",
        ground = { Box(Modifier.fillMaxSize().background(Theme.ground)) },
        titleColor = Skin.live.onSky,   // NavInk: every bar title is the world's onSky ink
        leading = { Box(Modifier.padding(start = 6.dp)) { BarButton("Cancel") { nav.back() } } },
        trailing = { BarButton("Done", bold = true) { done() } },
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            // The card as it will appear in the picker, updating under the child's finger.
            val c = hex(colour)
            Column(
                Modifier.fillMaxWidth()
                    .background(c.copy(alpha = 0.16f), RoundedCornerShape(22.dp))
                    .border(3.dp, c, RoundedCornerShape(22.dp))
                    .padding(vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(face, style = systemSize(76f))
                Text(name.trim().ifEmpty { "Me" }, style = andika(22, bold = true), color = Theme.ink)
            }

            EditorSection("FACE") {
                AdaptiveCells(Profiles.faces, min = 52.dp, spacing = 8.dp, rowSpacing = 8.dp) { f ->
                    val on = face == f
                    Box(
                        Modifier.size(52.dp)
                            .plainButton(f) { face = f; Buzz.pick() }
                            .background(if (on) c.copy(alpha = 0.22f) else Color.Transparent, CircleShape)
                            .border(2.dp, if (on) c else Color.Transparent, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Text(f, style = systemSize(30f)) }
                }
            }

            EditorSection("COLOUR") {
                AdaptiveCells(Profiles.colours, min = 46.dp, spacing = 10.dp, rowSpacing = 10.dp) { k ->
                    val on = colour == k
                    val kc = hex(k)
                    Box(
                        Modifier.size(46.dp).plainButton("color") { colour = k; Buzz.pick() },
                        contentAlignment = Alignment.Center,
                    ) {
                        // The outer ring sits 3pt outside the 40pt swatch, as .padding(-3).
                        if (on) Box(Modifier.size(46.dp).border(2.dp, kc, CircleShape))
                        Box(
                            Modifier.size(40.dp)
                                .softShadow(Color.Black.copy(alpha = 0.12f), 2.dp, 1.dp, 20.dp)
                                .background(kc, CircleShape)
                                .then(if (on) Modifier.border(3.dp, Color.White, CircleShape) else Modifier)
                        )
                    }
                }
            }

            EditorSection("NAME") {
                BasicTextField(
                    value = name, onValueChange = { name = it },
                    singleLine = true,
                    textStyle = andika(20, bold = true).copy(color = Theme.ink),
                    cursorBrush = SolidColor(barTint),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        Box(
                            Modifier.fillMaxWidth()
                                .background(Theme.paper, RoundedCornerShape(12.dp))
                                .border(1.5.dp, Theme.line, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                        ) {
                            if (name.isEmpty()) Text("Me", style = andika(20, bold = true), color = Theme.inkSoft.copy(alpha = 0.5f))
                            inner()
                        }
                    },
                )
            }

            // Removing a child's card wipes their progress and drawings, so it asks a
            // grown-up question first — a sibling can't do it with two taps.
            if (card != null && profiles.all.size > 1) {
                Text(
                    "Remove this card", style = andika(16, bold = true), color = Theme.vowel,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                        .plainButton { answer = ""; confirmDelete = true }
                        .background(Theme.paper, RoundedCornerShape(12.dp))
                        .border(1.5.dp, Theme.vowel, RoundedCornerShape(12.dp))
                        .padding(vertical = 12.dp),
                )
            }
        }
    }

    if (confirmDelete && card != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("For grown-ups: what is six times seven?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("This removes the card, its progress and its drawings.")
                    OutlinedTextField(
                        value = answer, onValueChange = { answer = it },
                        placeholder = { Text("Answer") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    if (answer.trim() != "42") return@TextButton
                    val wasCurrent = card.id == profiles.currentID
                    profiles.remove(card)
                    if (wasCurrent) progress.load(profiles.currentID)
                    nav.back()
                }) { Text("Remove", color = Color(0xFFFF3B30)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Keep it", color = barTint, fontWeight = FontWeight.SemiBold)
                }
            },
        )
    }
}

@Composable
private fun EditorSection(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = andika(12, bold = true).kerning(1.3f), color = Theme.inkSoft)
        content()
    }
}
