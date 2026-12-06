package com.timpson.sounditout.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.core.shuffledWithin
import com.timpson.sounditout.ui.CardIds
import com.timpson.sounditout.ui.CardTag
import com.timpson.sounditout.ui.DeckScreen
import com.timpson.sounditout.ui.LocalDeckScale
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.SayCard
import com.timpson.sounditout.ui.markRead
import com.timpson.sounditout.ui.swiftUISpring
import com.timpson.sounditout.ui.theme.Phonics
import com.timpson.sounditout.ui.theme.hex
import com.timpson.sounditout.ui.theme.systemSize
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Port of Views/WordsView.swift.
//
// The levels run CVC -> digraphs -> blends -> silent e in one continuous deck. A
// child does not choose a phonics level, so there is no picker; the deck simply
// gets harder as it goes.
//
// Tap flips the card. On the ~4 words in 5 that can be drawn, the picture confirms.
// On sat, chat, mud it speaks instead — a recording works for every word, a picture
// does not, and that is the honest limit of picture-based self-check.

/** In a Play session: one level, optionally only words made of these graphemes,
 *  and a short deck. */
@Composable
fun WordsScreen(level: String? = null, allowed: List<String>? = null) {
    val progress = LocalProgress.current
    val c = ReadingContent.shared
    val accent = hex(0x3B7EA1)
    val scope = rememberCoroutineScope()
    val index = remember { mutableStateOf(0) }
    var flipped by remember { mutableStateOf(false) }
    // Bumped to move the deck on by itself after a read word's picture has shown.
    var advanceReq by remember { mutableIntStateOf(0) }
    val pictureHold = remember { arrayOfNulls<Job>(1) }
    /** The grapheme being sounded out right now, for the underline. */
    var active by remember { mutableStateOf<Int?>(null) }

    // Levels keep their order — a child who has done "cat" is not ready for
    // "strength" — but the words inside a level are shuffled on every open.
    val pool = remember {
        val order = c.wordLevels
        if (level != null) {
            val ok = (allowed ?: emptyList()).toSet()
            c.words.filter { w ->
                w.level == level && (allowed == null || c.sounds(of = w).all { it.grapheme.lowercase() in ok })
            }.shuffled().take(8)
        } else {
            shuffledWithin(c.words) { w -> order.indexOf(w.level).let { if (it < 0) 9 else it } }
        }
    }

    fun wordId(w: ReadingContent.Word) = c.words.indexOf(w) + 1

    DeckScreen(
        title = "Words", count = pool.size, index = index, accent = accent,
        advance = advanceReq,
        onTap = { i ->
            // First tap reveals and speaks; CardStack turns the card on the second.
            if (i < pool.size) {
                val w = pool[i]
                val reveal = { flipped = true }
                if (Voice.hasAnyLetterAudio) {
                    // Sound it out — each grapheme lit as it's heard — THEN the word,
                    // then the picture. The child blends along instead of being told.
                    Voice.soundOut(c.sounds(of = w), w.word, onStep = { s -> active = s }, then = reveal)
                } else {
                    Voice.say(w.word)
                    reveal()
                }
            }
        },
        onAdvance = {
            pictureHold[0]?.cancel()
            Voice.cancelSoundOut()
            active = null
            flipped = false
        },
        onHold = { i -> if (i < pool.size) markRead(pool[i].word, progress) },
    ) { i ->
        val w = pool[minOf(i, pool.size - 1)]
        val k = LocalDeckScale.current
        Box(Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = flipped,
                transitionSpec = {
                    if (targetState) {
                        (scaleIn(swiftUISpring(0.4, 0.7)) + fadeIn(swiftUISpring(0.4, 0.7))) togetherWith
                            fadeOut(swiftUISpring(0.4, 0.7))
                    } else {
                        EnterTransition.None togetherWith ExitTransition.None
                    }
                },
                label = "flip",
            ) { isFlipped ->
                if (isFlipped) {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Spacer(Modifier.weight(1f))
                        val img = w.image
                        if (img != null) {
                            Text(img, style = systemSize(160f * k))
                        } else {
                            // speaker.wave.2.circle.fill
                            Box(
                                Modifier.size((96 * k).dp).background(accent, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null,
                                    tint = Color.White, modifier = Modifier.size((52 * k).dp),
                                )
                            }
                        }
                        Phonics(w.word, 52f * k)
                        Spacer(Modifier.weight(1f))
                    }
                } else {
                    SayCard(w.word, size = 118f, accent = accent, sounds = c.sounds(of = w), active = active) {
                        progress.readWord(w.word)
                        flipped = true
                        // Show the picture of what they read — the word/image link is
                        // the point — but don't strand them on it: move on after a
                        // beat, unless they swipe first (onAdvance cancels this).
                        pictureHold[0] = scope.launch { delay(1600); advanceReq += 1 }
                    }
                }
            }
            CardTag(CardIds.words + wordId(w), Modifier.align(Alignment.BottomEnd).padding(14.dp))
        }
    }
}
