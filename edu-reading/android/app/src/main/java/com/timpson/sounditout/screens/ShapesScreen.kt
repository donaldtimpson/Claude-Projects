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
import androidx.compose.foundation.layout.size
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
import com.timpson.sounditout.ui.theme.Phonics
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.hex

// Port of ShapesView (Views/IdeaDecks.swift). One shape, four colours — the mirror
// of a colour card.
@Composable
fun ShapesScreen() {
    val progress = LocalProgress.current
    val c = ReadingContent.shared
    val accent = hex(0x6FA368)
    val palette = listOf(hex(0xD93A32), hex(0x2F6FD0), hex(0xF0B429), hex(0x7A4FA3))
    val pool = remember { c.shapes.indices.toList().dealt("shapes") }
    val index = remember { mutableStateOf(0) }
    var advanceReq by remember { mutableIntStateOf(0) }

    DeckScreen(
        title = "Shapes", count = pool.size, index = index, accent = accent, advance = advanceReq,
        onTap = { i ->
            val w = c.shapes[pool[minOf(i, pool.size - 1)]].word
            Voice.say(w); progress.namedShape(w)
        },
    ) { i ->
        val idx = pool[minOf(i, maxOf(pool.size - 1, 0))]
        val name = c.shapes[idx].word
        val shape = remember(name) { AnyShapeProxy(name) }
        ListenToSay(
            name, Modifier.fillMaxSize(), accent = accent, inFront = true,
            onMatch = { progress.namedShape(name); advanceReq += 1 },
        ) {
            Box(Modifier.fillMaxSize()) {
                AdaptiveCard(
                    Modifier.fillMaxSize(),
                    art = {
                        BoxWithConstraints(Modifier.fillMaxSize().background(Skin.live.card), contentAlignment = Alignment.Center) {
                            val s = minOf(maxWidth, maxHeight)
                            Column(verticalArrangement = Arrangement.spacedBy(s * 0.06f)) {
                                for (row in 0 until 2) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(s * 0.06f)) {
                                        for (col in 0 until 2) {
                                            Box(Modifier.size(s * 0.3f).background(palette[row * 2 + col], shape))
                                        }
                                    }
                                }
                            }
                        }
                    },
                    caption = { Phonics(name, 40f) },
                )
                CardTag(CardIds.shapes + idx + 1, Modifier.align(Alignment.BottomEnd).padding(14.dp))
            }
        }
    }
}
