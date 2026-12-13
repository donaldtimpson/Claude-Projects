package com.timpson.sounditout.screens

import com.timpson.sounditout.core.Dice
import com.timpson.sounditout.core.dealt
import com.timpson.sounditout.core.dealtElement

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.BuildConfig
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.ui.CardIds
import com.timpson.sounditout.ui.CardTag
import com.timpson.sounditout.ui.DeckOnChange
import com.timpson.sounditout.ui.DeckScreen
import com.timpson.sounditout.ui.LocalDeckScale
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.theme.LetterFit
import com.timpson.sounditout.ui.theme.Phonics
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.andika
import com.timpson.sounditout.ui.theme.hex

// Port of Views/LettersView.swift.
//
// No pictures on purpose: "A is for Apple" builds a letter -> picture -> NAME link
// and trains guessing from images. This teaches the sound.
//
// A to Z in order, or shuffled — chosen with the toggle.

/** `only`: in a Play session, just these letters, in this order. */
@Composable
fun LettersScreen(start: Int = 0, only: List<String>? = null) {
    val progress = LocalProgress.current
    val c = ReadingContent.shared
    val accent = hex(0xF0A93B)
    val ordered = remember { mutableStateOf(true) }

    /** In order means A to Z — a parent presses "in order" and expects the alphabet.
     *  Shuffle is there for when they want something else. */
    fun makePool(): List<ReadingContent.Letter> {
        if (only != null) return only.mapNotNull { l -> c.letters.firstOrNull { it.lower == l } }
        val alphabetical = c.letters.sortedBy { it.upper }
        if (BuildConfig.DEBUG && start > 0) return alphabetical
        return if (ordered.value) alphabetical else c.letters.dealt("letters")
    }

    // Rebuilt on every open, and whenever the toggle changes.
    var pool by remember { mutableStateOf(makePool()) }
    val index = remember { mutableStateOf(start) }
    DeckOnChange(ordered.value) { index.value = 0; pool = makePool() }

    /** Content order, so the number is stable however the deck is shuffled. */
    fun letterId(l: ReadingContent.Letter) = c.letters.indexOf(l) + 1

    // Nothing to play until the sounds are recorded, so a single tap moves on
    // rather than leaving a dead first tap.
    DeckScreen(
        title = "Letters", count = pool.size, index = index, accent = accent,
        ordered = ordered, speaks = Voice.hasAnyLetterAudio,
        onTap = { i ->
            if (i < pool.size) {
                // The SOUND, from a recorded clip — never the letter name, never "kuh".
                Voice.phoneme(c.phoneme(of = pool[i]))
                progress.metLetter(pool[i].lower)
            }
        },
    ) { i ->
        val l = pool[minOf(i, pool.size - 1)]
        val k = LocalDeckScale.current
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Spacer(Modifier.weight(1f))
                // Both letters at one nominal size, on a shared baseline. The lowercase
                // is trimmed only when its ascender would overshoot the capital.
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Phonics(l.upper, 132f * k, Modifier.alignBy(LastBaseline))
                        Phonics(l.lower, 132f * k * LetterFit.lowerScale(l.upper, l.lower), Modifier.alignBy(LastBaseline))
                    }
                    Text("${l.sound}  as in ${l.asIn}", style = andika(20f * k, bold = true), color = accent)
                }
                Spacer(Modifier.weight(1f))
                // Aimed at the adult holding the phone: "buh-a-tuh" never blends into
                // "bat", and that one habit stalls more readers than anything.
                Text("say ${l.sound}, not “${l.avoid}”", style = andika(13), color = Skin.live.cardInkSoft)
            }
            CardTag(CardIds.letters + letterId(l), Modifier.align(Alignment.BottomEnd).padding(14.dp))
        }
    }
}
