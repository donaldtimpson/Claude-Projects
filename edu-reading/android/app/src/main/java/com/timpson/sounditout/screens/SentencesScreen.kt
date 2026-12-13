package com.timpson.sounditout.screens

import com.timpson.sounditout.core.Dice
import com.timpson.sounditout.core.dealt
import com.timpson.sounditout.core.dealtElement

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.Progress
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.core.shuffledWithin
import com.timpson.sounditout.ui.CardIds
import com.timpson.sounditout.ui.CardTag
import com.timpson.sounditout.ui.DeckScreen
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.SayCard
import com.timpson.sounditout.ui.celebrateMark
import com.timpson.sounditout.ui.theme.hex

// Port of Views/SentencesView.swift.
//
// The rung most reading apps skip: words, then straight to a real book. "the" and
// "a" appear here rather than waiting for the sight-word deck, because without them
// a decodable sentence can only ever be "Sam sat."

/** `level`: in a Play session, four sentences from this level. */
@Composable
fun SentencesScreen(level: Int? = null) {
    val progress = LocalProgress.current
    val c = ReadingContent.shared
    val accent = hex(0x7A5EA8)
    // Ramp like Words: shuffle within a level, never across it, so the deck gets
    // harder as it goes. Unleveled sentences sort to the end.
    val pool = remember {
        if (level != null) c.sentences.filter { it.level == level }.dealt("sentences.level").take(4)
        else shuffledWithin(c.sentences, "sentences") { it.level ?: 99 }
    }
    val index = remember { mutableStateOf(0) }

    DeckScreen(
        title = "Sentences", count = pool.size, index = index, accent = accent,
        // Hearing it read aloud is help, not reading — no credit for a tap.
        onTap = { i -> Voice.say(pool[minOf(i, pool.size - 1)].text) },
        onHold = { i -> collect(c, progress, pool[minOf(i, pool.size - 1)]); celebrateMark() },
    ) { i ->
        val s = pool[minOf(i, pool.size - 1)]
        Box(Modifier.fillMaxSize()) {
            SayCard(s.text, size = 44f, sentence = true, accent = accent) { collect(c, progress, s) }
            CardTag(CardIds.sentences + c.sentences.indexOf(s) + 1, Modifier.align(Alignment.BottomEnd).padding(18.dp))
        }
    }
}

private fun collect(c: ReadingContent, progress: Progress, s: ReadingContent.Sentence) {
    progress.readSentence(s.text)
    // Reading a sentence collects every decodable word in it, so the world fills
    // fastest exactly when things get exciting.
    for (t in s.text.split(" ").filter { it.isNotEmpty() }) {
        val bare = t.lowercase().trim { it in ".!?," }
        if (bare.isNotEmpty() && bare !in c.sightSet) progress.readWord(bare)
    }
}
