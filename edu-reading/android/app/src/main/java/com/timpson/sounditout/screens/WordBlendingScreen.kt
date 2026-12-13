package com.timpson.sounditout.screens

import com.timpson.sounditout.core.Dice
import com.timpson.sounditout.core.dealt
import com.timpson.sounditout.core.dealtElement

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.ui.DeckOnChange
import com.timpson.sounditout.ui.DeckScreen
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.SayCard
import com.timpson.sounditout.ui.markRead
import com.timpson.sounditout.ui.theme.Phonics
import com.timpson.sounditout.ui.theme.hex

// Port of WordBlendingView (Views/BlendingView.swift) — step 3, rime → word family.
// A rime, a unit English keeps stable, hands over a whole family of real words from
// one card (at → cat, hat, sat).

private data class RimeCard(val onset: String, val rime: String, val word: String)

@Composable
fun WordBlendingScreen() {
    val progress = LocalProgress.current
    val c = ReadingContent.shared
    val accent = hex(0x3E9077)
    val index = remember { mutableStateOf(0) }
    // Families build: the bare rime, then the words made from it. In order it reads
    // as a lesson; shuffled it is practice.
    val ordered = remember { mutableStateOf(true) }
    fun makePool(): List<RimeCard> {
        val fams = if (ordered.value) c.rimes else c.rimes.dealt("families")
        return fams.flatMap { fam ->
            val ws = if (ordered.value) fam.words else fam.words.dealt("families.words")
            // The bare rime always leads its own family — it is what the family is
            // built from — so only the words after it are ever shuffled.
            listOf(RimeCard("", fam.rime, fam.rime)) +
                ws.map { RimeCard(it.dropLast(fam.rime.length), fam.rime, it) }
        }
    }
    var rimeCards by remember { mutableStateOf(makePool()) }
    DeckOnChange(ordered.value) { index.value = 0; rimeCards = makePool() }

    DeckScreen(
        title = "Word Blending", count = rimeCards.size, index = index, accent = accent,
        ordered = ordered,
        onTap = { i -> if (i < rimeCards.size) Voice.say(rimeCards[i].word) },
        onHold = { i -> if (i < rimeCards.size) markRead(rimeCards[i].word, progress) },
    ) { i ->
        val card = rimeCards[minOf(i, rimeCards.size - 1)]
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (card.onset.isNotEmpty()) Phonics(card.onset, 44f, Modifier.alignBy(LastBaseline).alpha(0.6f))
                Phonics(card.rime, 44f, Modifier.alignBy(LastBaseline).alpha(0.6f))
            }
            SayCard(card.word, Modifier.heightIn(max = 250.dp), size = 106f, accent = accent) {
                progress.readWord(card.word)
            }
            Spacer(Modifier.weight(1f))
        }
    }
}
