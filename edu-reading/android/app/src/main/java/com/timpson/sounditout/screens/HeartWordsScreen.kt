package com.timpson.sounditout.screens

import com.timpson.sounditout.core.Dice
import com.timpson.sounditout.core.dealt
import com.timpson.sounditout.core.dealtElement

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.ui.DeckScreen
import com.timpson.sounditout.ui.LocalDeckScale
import com.timpson.sounditout.ui.theme.Phonics
import com.timpson.sounditout.ui.theme.PhonicsSentence
import com.timpson.sounditout.ui.theme.Theme
import com.timpson.sounditout.ui.theme.andika
import com.timpson.sounditout.ui.theme.hex
import com.timpson.sounditout.ui.theme.systemSize

// Port of Views/HeartWordsView.swift.
//
// Heart words, not sight words. The old approach memorises the whole shape; this
// teaches the part that DOES follow the rules and flags only the rogue grapheme —
// in "said", the s and d are regular and only the "ai" misbehaves. One thing to
// remember instead of four, and decoding stays the default habit.
@Composable
fun HeartWordsScreen() {
    val c = ReadingContent.shared
    val accent = hex(0xE0A038)
    // No teaching order to protect here, so it is a straight reshuffle each open.
    val pool = remember { c.heartWords.dealt("heart") }
    val index = remember { mutableStateOf(0) }

    DeckScreen(
        title = "By Heart", count = pool.size, index = index, accent = accent,
        onTap = { i -> Voice.say(pool[minOf(i, pool.size - 1)].word) },
    ) { i ->
        val h = pool[minOf(i, pool.size - 1)]
        val k = LocalDeckScale.current
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (p in h.parts) {
                    if (p.regular) {
                        Phonics(p.grapheme, 62f * k, Modifier.alignBy(LastBaseline))
                    } else {
                        Text(
                            p.grapheme,
                            style = andika(62f * k, bold = true),
                            color = accent,
                            modifier = Modifier
                                .alignBy(LastBaseline)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Theme.heartSoft)
                                .padding(horizontal = 5.dp),
                        )
                    }
                }
            }
            // U+FE0E asks for the text glyph, so it takes the accent colour like iOS.
            Text("♥\uFE0E", style = androidx.compose.ui.text.TextStyle(fontSize = (22f * k).sp), color = accent)  // text, not emoji: unscaled
            PhonicsSentence(h.sentence, 26f * k, c.sightSet, textAlign = TextAlign.Center)
            Spacer(Modifier.weight(1f))
        }
    }
}
