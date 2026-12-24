package com.timpson.sounditout.screens

import com.timpson.sounditout.core.pickedElement
import com.timpson.sounditout.core.Dice
import com.timpson.sounditout.core.dealt
import com.timpson.sounditout.core.dealtElement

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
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
// A sheet over the player list, as on iOS (Cancel / Done in its toolbar); the
// `profileeditor` debug route still pushes it on its own.
@Composable
fun ProfileEditorScreen(editing: Profile? = null, sheet: Boolean = false, onClose: (() -> Unit)? = null) {
    val profiles = LocalProfiles.current
    val progress = LocalProgress.current
    val nav = LocalNav.current
    // Held for the life of the screen, so removing the card doesn't blank it mid-exit.
    val card = remember { editing }
    fun close() { if (onClose != null) onClose() else nav.back() }
    // The name a card gets if no one types one: a new card is the next player, so it
    // never arrives with the same name as the child already playing ("Me").
    val fallbackName = remember { if (card == null) "Player ${profiles.all.size + 1}" else "Me" }

    var name by rememberSaveable { mutableStateOf(card?.name ?: "") }
    var face by rememberSaveable { mutableStateOf(card?.face ?: Profiles.faces.pickedElement("profile.face.new")!!) }
    var colour by rememberSaveable { mutableLongStateOf(card?.colour ?: Profiles.colours.pickedElement("profile.colour.new")!!) }
    var confirmDelete by remember { mutableStateOf(false) }
    var answer by remember { mutableStateOf("") }
    // The same kind of question as the main parental gate, asked afresh each time.
    var gateA by remember { mutableIntStateOf(6) }
    var gateB by remember { mutableIntStateOf(7) }

    fun done() {
        val finalName = name.trim().ifEmpty { fallbackName }
        if (card != null) {
            profiles.update(card, finalName, face, colour)
        } else {
            val p = profiles.add(finalName, face, colour)
            progress.load(p.id)
        }
        Voice.chime()
        close()
    }

    TitledPage(
        title = if (card == null) "Make a card" else "Your card",
        ground = { Box(Modifier.fillMaxSize().background(Theme.ground)) },
        titleColor = Skin.live.onSky,   // NavInk: every bar title is the world's onSky ink
        leading = { BarButton("Cancel") { close() } },
        trailing = { BarButton("Done") { done() } },
        sheet = sheet,
    ) {
        Column(
            Modifier.fillMaxSize().barScroll().padding(20.dp),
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
                Text(name.trim().ifEmpty { fallbackName }, style = andika(22, bold = true), color = Theme.ink)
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

            EditorSection("COLOR") {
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
                            if (name.isEmpty()) Text(fallbackName, style = andika(20, bold = true), color = Theme.inkSoft.copy(alpha = 0.5f))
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
                        .plainButton {
                            answer = ""
                            gateA = Dice.int(3..9, "remove-gate.a"); gateB = Dice.int(4..9, "remove-gate.b")
                            confirmDelete = true
                        }
                        .background(Theme.paper, RoundedCornerShape(12.dp))
                        .border(1.5.dp, Theme.vowel, RoundedCornerShape(12.dp))
                        .padding(vertical = 12.dp),
                )
            }
        }
    }

    if (confirmDelete && card != null) {
        AppAlert(
            title = "For grown-ups: what is ${spelledDigit(gateA)} times ${spelledDigit(gateB)}?",
            message = "This removes the card, its progress and its drawings.",
            field = answer to { v: String -> answer = v },
            fieldHint = "Answer",
            cancel = AlertButton("Keep it") { confirmDelete = false },
            confirm = AlertButton("Remove", destructive = true) {
                confirmDelete = false
                if (answer.trim().toIntOrNull() == gateA * gateB) {
                    val wasCurrent = card.id == profiles.currentID
                    profiles.remove(card)
                    if (wasCurrent) progress.load(profiles.currentID)
                    close()
                }
            },
            onDismiss = { confirmDelete = false },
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
