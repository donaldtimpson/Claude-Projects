package com.timpson.sounditout.screens

import com.timpson.sounditout.core.Dice
import com.timpson.sounditout.core.dealt
import com.timpson.sounditout.core.dealtElement

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.Main
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.ui.DeckOnChange
import com.timpson.sounditout.ui.DeckScreen
import com.timpson.sounditout.ui.SwiftEaseOut
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.Theme
import com.timpson.sounditout.ui.theme.andika
import com.timpson.sounditout.ui.theme.hex

// Port of Views/BlendingView.swift: BlendingView, SyllableCard, BlendArrow (here) and
// WordBlendingView (WordBlendingScreen.kt).
//
// Two decks, one teaching step apart.
//   • BLENDING (step 2) glues a single consonant to a single vowel — ba, be, bi, bo,
//     bu — for every consonant. Nonsense syllables on purpose: the child practises
//     the MECHANICS of pushing two sounds together before any of them has to add up
//     to a real word. A sound-dot under each unit and a sweep arrow beneath, the way
//     the paper drill does.
//   • WORD BLENDING (step 3): a rime hands over a whole family of real words.

private data class Syllable(val consonant: String, val vowel: String)

@Composable
fun BlendingScreen() {
    val c = ReadingContent.shared
    val accent = hex(0x2E7D6E)
    val index = remember { mutableStateOf(0) }
    // Ordered: consonant by consonant, vowels a-e-i-o-u — a lesson. Shuffled: practice.
    val ordered = remember { mutableStateOf(true) }
    fun makePool(): List<Syllable> {
        val pairs = c.syllableConsonants.flatMap { con -> c.blendVowels.map { Syllable(con, it) } }
        return if (ordered.value) pairs else pairs.dealt("blending")
    }
    var cards by remember { mutableStateOf(makePool()) }
    /** Which sound-dot is lit while the syllable plays: 0, 1, or 2 for "both". */
    var active by remember { mutableStateOf<Int?>(null) }
    /** The blend playing now (a Voice sequence id); 0 stops it. */
    var blendRun by remember { mutableStateOf(0) }
    DisposableEffect(Unit) { onDispose { Voice.endSequence(blendRun); blendRun = 0 } }
    DeckOnChange(ordered.value) { index.value = 0; cards = makePool() }

    // Text-to-speech reads a syllable as a whole word ("do" → "doo"), the opposite of
    // the d-/o/ blend we want, so this deck plays recorded phoneme clips: the
    // consonant, the vowel, then the two pushed together. With no clips bundled it
    // stays silent and a tap simply turns the card.
    DeckScreen(
        title = "Blending", count = cards.size, index = index, accent = accent,
        ordered = ordered, speaks = Voice.hasAnyLetterAudio,
        onTap = { i ->
            if (i < cards.size) {
                val card = cards[i]
                val con = if (card.consonant == "qu") "kw" else (c.phonemeDefaults?.get(card.consonant) ?: card.consonant)
                val vow = card.vowel
                active = 0
                // One sequence, so the deck stays deaf to a second tap until the blend
                // has been heard; and a turned card stops it (iOS plays on over the
                // next card).
                val seq = Voice.beginSequence()
                blendRun = seq
                fun live() = blendRun == seq
                Voice.phoneme(con) {
                    Main.after(0.25) {
                        if (!live()) return@after
                        active = 1
                        Voice.phoneme(vow) {
                            Main.after(0.45) {
                                if (!live()) return@after
                                active = 2
                                Voice.phoneme(con) {
                                    if (live()) Voice.phoneme(vow) { if (live()) active = null }
                                    Voice.endSequence(seq)
                                }
                            }
                        }
                    }
                }
            }
        },
        onAdvance = { Voice.endSequence(blendRun); blendRun = 0; active = null },
    ) { i ->
        val card = cards[minOf(i, cards.size - 1)]
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            SyllableCard(card.consonant, card.vowel, active)
        }
    }
}

/**
 * One blending card: consonant in ink, vowel in red (the app's phonics convention),
 * a sound-dot centred under each unit — a SINGLE dot under "qu", since two letters
 * make one sound — and a left-to-right sweep arrow beneath, the "push them together"
 * gesture. `active`: the lit sound-dot, 0 consonant, 1 vowel, 2 both.
 */
@Composable
fun SyllableCard(consonant: String, vowel: String, active: Int? = null, size: Float = 132f, modifier: Modifier = Modifier) {
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy((size * 0.09f).dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy((size * 0.04f).dp), verticalAlignment = Alignment.CenterVertically) {
            SyllableColumn(consonant, Skin.live.cardInk, active == 0 || active == 2, size)
            SyllableColumn(vowel, Skin.live.vowel, active == 1 || active == 2, size)
        }
        BlendArrow(Skin.live.cardInkSoft, Modifier.size((size * 1.25f).dp, (size * 0.15f).dp))
    }
}

@Composable
private fun SyllableColumn(s: String, colour: Color, lit: Boolean, size: Float) {
    val scale by animateFloatAsState(if (lit) 1.5f else 1f, tween(120, easing = SwiftEaseOut), label = "dot")
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy((size * 0.06f).dp)) {
        Text(s, style = andika(size, bold = true), color = colour)
        Box(
            Modifier
                .size((size * 0.11f).dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .background(if (lit) Theme.go else Skin.live.cardInkSoft, CircleShape)
        )
    }
}

/** A horizontal line with a right-pointing head — the blend sweep read left to right. */
@Composable
fun BlendArrow(colour: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val y = size.height / 2
        val head = size.height * 0.5f
        val p = Path().apply {
            moveTo(0f, y); lineTo(size.width, y)
            moveTo(size.width - head, y - head)
            lineTo(size.width, y)
            lineTo(size.width - head, y + head)
        }
        drawPath(p, colour, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

