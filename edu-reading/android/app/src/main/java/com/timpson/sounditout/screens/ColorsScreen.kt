package com.timpson.sounditout.screens

import com.timpson.sounditout.core.Dice
import com.timpson.sounditout.core.dealt
import com.timpson.sounditout.core.dealtElement

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.ui.AdaptiveCard
import com.timpson.sounditout.ui.AnyShapeProxy
import com.timpson.sounditout.ui.CardIds
import com.timpson.sounditout.ui.CardTag
import com.timpson.sounditout.ui.DeckScreen
import com.timpson.sounditout.ui.ListenToSay
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.Swatch
import com.timpson.sounditout.ui.hexString
import com.timpson.sounditout.ui.theme.Phonics
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.hex

// Port of ColorsView (Views/IdeaDecks.swift).
//
// Colours, shapes and numbers are DRAWN, not sourced — no photographs to hunt,
// nothing to audit, no licences, and every card correct by construction.
//
// Each teaches a PROPERTY rather than a thing, so each needs the app's rule applied
// twice over: vary everything except what is being taught. ONE card per item.
@Composable
fun ColorsScreen() {
    val progress = LocalProgress.current
    val c = ReadingContent.shared
    val accent = hex(0x4E8FBF)
    val pool = remember { c.colors.indices.toList().dealt("colors") }
    val index = remember { mutableStateOf(0) }
    var advanceReq by remember { mutableIntStateOf(0) }

    DeckScreen(
        title = "Colors", count = pool.size, index = index, accent = accent, advance = advanceReq,
        onTap = { i ->
            val w = c.colors[pool[minOf(i, pool.size - 1)]].word
            Voice.say(w); progress.namedColour(w)
        },
    ) { i ->
        val idx = pool[minOf(i, maxOf(pool.size - 1, 0))]
        val swatch = c.colors[idx]
        val tint = hexString(swatch.hex)
        // Say the colour and the deck moves on, exactly like reading a word.
        ListenToSay(
            swatch.word, Modifier.fillMaxSize(), accent = accent, inFront = true,
            onMatch = { progress.namedColour(swatch.word); advanceReq += 1 },
        ) {
            Box(Modifier.fillMaxSize()) {
                AdaptiveCard(
                    Modifier.fillMaxSize(),
                    art = {
                        BoxWithConstraints(Modifier.fillMaxSize().background(Skin.live.card), contentAlignment = Alignment.Center) {
                            // Four unlike shapes, one colour: the colour is all they share.
                            val s = minOf(maxWidth, maxHeight)
                            Column(verticalArrangement = Arrangement.spacedBy(s * 0.06f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(s * 0.06f)) {
                                    Swatch(AnyShapeProxy("circle"), tint, s * 0.3f)
                                    Swatch(AnyShapeProxy("square"), tint, s * 0.3f)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(s * 0.06f)) {
                                    Swatch(AnyShapeProxy("triangle"), tint, s * 0.3f)
                                    Swatch(AnyShapeProxy("star"), tint, s * 0.3f)
                                }
                            }
                        }
                    },
                    caption = { Phonics(swatch.word, 40f) },
                )
                CardTag(CardIds.colors + idx + 1, Modifier.align(Alignment.BottomEnd).padding(14.dp))
            }
        }
    }
}
