package com.timpson.sounditout.screens

import com.timpson.sounditout.ui.safeArea
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.Buzz
import com.timpson.sounditout.core.LocalSession
import com.timpson.sounditout.core.Main
import com.timpson.sounditout.core.Progress
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.SessionStep
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.ui.BackChevron
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.DeckGround
import com.timpson.sounditout.ui.theme.Phonics
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.hex
import com.timpson.sounditout.ui.theme.softShadow

// Port of Views/LetterSoundView.swift.
//
// Letter Sounds: the app says a sound, the child taps the letter that makes it.
// Sound → symbol is the exact skill a letter step is about, and unlike First Sound
// it needs no picture bank, so it works for every letter — the vowels, x and qu
// included (First Sound's pictured words never start with a vowel, which used to
// leave the very first Play step impossible to finish).
//
// Same manners as every game: a wrong tap is said aloud and set aside, never scolded.

private class LetterSoundModel(val only: List<String>?, val known: List<String>) {
    lateinit var progress: Progress
    var session: SessionStep? = null
    private val c get() = ReadingContent.shared

    var round by mutableStateOf<Deal.LetterRound?>(null)
    var right by mutableStateOf<String?>(null)
    var flash by mutableStateOf<String?>(null)
    var ruledOut by mutableStateOf(setOf<String>())
    var armed by mutableStateOf(false)
    var lit by mutableStateOf(false)
    var generation by mutableIntStateOf(0)
    var lastAnswer: String? = null
    var narrated = false
    var alive = true

    private fun later(s: Double, block: () -> Unit) = Main.after(s) { if (alive) block() }

    fun pick(l: ReadingContent.Letter) {
        val r = round ?: return
        if (!armed || right != null || l.lower in ruledOut) return
        if (l == r.answer) {
            armed = false
            right = l.lower
            Buzz.yes()
            Voice.chime()
            progress.heardFirstSound(c.phoneme(l))
            progress.answeredQuiz()
            session?.scored()
            later(0.35) { Voice.phoneme(c.phoneme(l)) }
            // After the step's last right answer the session moves on: no next question.
            later(1.6) { if (session?.finished != true) { right = null; deal() } }
        } else {
            // Say what the tapped letter DOES say, so the miss still teaches.
            Voice.phoneme(c.phoneme(l))
            Buzz.no()
            flash = l.lower
            later(0.45) { flash = null; ruledOut = ruledOut + l.lower }
        }
    }

    fun deal() {
        val r = Deal.letterRound(only, known, lastAnswer, progress.soundHits) ?: return
        lastAnswer = r.answer.lower
        round = r
        ruledOut = emptySet(); armed = false; flash = null
        generation += 1
        val gen = generation
        val narrate = !narrated
        narrated = true
        later(0.4) { play(r, gen, narrate) }
    }

    /** The first round asks in words; after that, just the sound, twice. */
    fun play(r: Deal.LetterRound, gen: Int, narrate: Boolean) {
        armed = false
        val id = c.phoneme(r.answer)
        fun sound(times: Int) {
            if (gen != generation || !alive) return
            if (times <= 0) { lit = false; armed = true; return }
            lit = true
            Voice.phoneme(id) {
                lit = false
                Main.after(0.55) { sound(times - 1) }
            }
        }
        if (narrate) Voice.say("Which letter says") { Main.after(0.15) { sound(2) } }
        else sound(2)
    }
}

@Composable
fun LetterSoundScreen(only: List<String>? = null, known: List<String> = emptyList()) {
    val m = remember { LetterSoundModel(only, known) }
    m.progress = LocalProgress.current
    m.session = LocalSession.current
    val compact = isCompactHeight()
    val accent = hex(0xE0A038)

    LaunchedEffect(Unit) { if (m.round == null) m.deal() }
    StopWhenExiting { m.alive = false; m.generation += 1 }
    DisposableEffect(Unit) {
        onDispose { m.alive = false; m.generation += 1; Voice.cancelSoundOut() }
    }

    Box(Modifier.fillMaxSize()) {
        DeckGround(accent)
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeArea)) {
            val wide = maxWidth > 600.dp
            val geoW = maxWidth.value
            val geoH = maxHeight.value
            val round = m.round
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (round != null) {
                    Spacer(Modifier.height(if (compact) 6.dp else if (wide) 90.dp else 64.dp))
                    HearAgainButton(
                        com.timpson.sounditout.ui.Glyphs.waveform, accent, m.lit,
                        diameter = if (compact) 96.dp else 140.dp,
                        pointSize = if (compact) 40f else 60f,
                        label = "Hear the sound again",
                    ) { if (m.armed) m.play(round, m.generation, narrate = false) }
                    Spacer(Modifier.weight(1f))
                    val n = round.choices.size
                    val side = minOf(
                        (geoW - 60) / n - 14,
                        if (compact) 150f else if (wide) 220f else 150f,
                        geoH * 0.42f,
                    )
                    Row(
                        Modifier.padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(if (wide) 28.dp else 14.dp),
                    ) {
                        for (l in round.choices) LetterChoice(m, l, side.dp)
                    }
                    Spacer(Modifier.weight(1f))
                }
            }
        }
        BackChevron(Modifier.windowInsetsPadding(WindowInsets.safeArea).padding(start = 10.dp, top = 6.dp))
    }
}

@Composable
private fun LetterChoice(m: LetterSoundModel, l: ReadingContent.Letter, side: Dp) {
    val isRight = m.right == l.lower
    val isWrong = m.flash == l.lower
    val out = l.lower in m.ruledOut
    val scale by animateFloatAsState(if (isRight) 1.08f else 1f, swiftSpring(0.3f, 0.6f), label = "scale")
    val alpha by animateFloatAsState(
        // …times SwiftUI's own dimming of the `.disabled(!armed || out || right != nil)` button.
        // The right answer keeps full strength, as on iOS.
        (if (out && !isWrong) 0.3f else (if (m.armed || isRight) 1f else 0.6f)) *
            (if ((!m.armed || out || m.right != null) && !isRight) DISABLED_ALPHA else 1f),
        swiftSpring(0.3f, 0.7f), label = "alpha",
    )
    val shake = wrongShake(isWrong)
    val shape = RoundedCornerShape(26.dp)
    Box(
        Modifier
            .graphicsLayer { translationX = shake * density; scaleX = scale; scaleY = scale; this.alpha = alpha }
            .softShadow(Color.Black.copy(alpha = 0.06f), 5.dp, 3.dp, cornerRadius = 26.dp)
            .plainButton("Letter ${l.lower}") { if (m.armed && !out && m.right == null) m.pick(l) }
            .size(side, side * 1.1f)
            .clip(shape)
            .background(
                when {
                    isRight -> RightGreen.copy(alpha = 0.22f)
                    isWrong -> WrongRed.copy(alpha = 0.20f)
                    else -> Skin.live.card
                }
            )
            .border(
                if (isRight || isWrong) 4.dp else 1.dp,
                if (isRight) RightGreen else if (isWrong) WrongRed else Skin.live.cardInk.copy(alpha = 0.12f),
                shape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Phonics(l.lower, side.value * 0.55f)
    }
}
