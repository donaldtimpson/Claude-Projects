package com.timpson.sounditout.screens

import com.timpson.sounditout.ui.safeArea
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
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
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.LocalSession
import com.timpson.sounditout.core.Main
import com.timpson.sounditout.core.Progress
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.SessionStep
import com.timpson.sounditout.core.Settings
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.core.Buzz
import com.timpson.sounditout.ui.BackChevron
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.LocalSettings
import com.timpson.sounditout.ui.theme.DeckGround
import com.timpson.sounditout.ui.theme.hex

// Port of Views/SoundGameView.swift.
//
// The ear before the eye. Hearing the separate sounds inside a spoken word is the
// skill that predicts reading best of all, and it comes BEFORE letters — so nothing
// here is printed. Two games on one engine:
//
//   • Sound Hunt: the app says a word one sound at a time — /d/ … /o/ … /g/ — and
//     the child taps the dog. That is oral blending, the exact move reading needs,
//     with the letters taken away.
//   • First Sound: "/m/ … which one starts with /m/?" — the child taps the moon.
//
// Like Find It, a wrong tap is only ruled out, never scolded. Both need the phoneme
// clips, so home only offers them once the clips are bundled.

private class SoundGameModel(val mode: SoundGameMode, val only: List<String>?) {
    lateinit var progress: Progress
    lateinit var settings: Settings
    var session: SessionStep? = null

    var round by mutableStateOf<Deal.SoundRound?>(null)
    var right by mutableStateOf<String?>(null)
    var flash by mutableStateOf<String?>(null)
    var ruledOut by mutableStateOf(setOf<String>())
    var armed by mutableStateOf(false)
    var lit by mutableStateOf(false)
    var generation by mutableIntStateOf(0)
    var asked = false
    /** Off once the screen has gone, so a pending deal can't speak over what's next. */
    var alive = true

    private fun later(s: Double, block: () -> Unit) = Main.after(s) { if (alive) block() }

    fun pick(w: ReadingContent.Word) {
        val r = round ?: return
        if (!armed || right != null || w.word in ruledOut) return
        if (w == r.answer) {
            armed = false
            right = w.word
            Buzz.yes()
            Voice.chime()
            progress.knewWord(w.word)
            progress.answeredQuiz()
            if (mode == SoundGameMode.FIRST) progress.heardFirstSound(Deal.firstSound(w)) else progress.blended()
            session?.scored()
            later(0.3) { Voice.say(w.word) }
            // After the step's last right answer the session moves on: no next question.
            later(1.8) { if (session?.finished != true) { right = null; deal() } }
        } else {
            Voice.say(w.word)
            Buzz.no()
            flash = w.word
            later(0.45) { flash = null; ruledOut = ruledOut + w.word }
        }
    }

    fun deal() {
        val r = Deal.soundRound(mode, only, settings.quizChoices) ?: return
        round = r
        ruledOut = emptySet(); armed = false; flash = null
        generation += 1
        val gen = generation
        later(0.4) { play(r, gen) }
    }

    /** The prompt: each sound with a clear gap (blend), or the first sound twice. */
    fun play(r: Deal.SoundRound, gen: Int) {
        armed = false
        val c = ReadingContent.shared
        val ids: List<String> = if (mode == SoundGameMode.BLEND)
            c.sounds(r.answer).map { it.phoneme }.filter { it != "_" }
        else listOf(Deal.firstSound(r.answer), Deal.firstSound(r.answer))
        fun step(i: Int) {
            if (gen != generation || !alive) return
            if (i >= ids.size) { lit = false; armed = true; return }
            lit = true
            Voice.phoneme(ids[i]) {
                lit = false
                Main.after(if (mode == SoundGameMode.BLEND) 0.45 else 0.6) { step(i + 1) }
            }
        }
        if (!asked) {
            asked = true
            Voice.say(if (mode == SoundGameMode.BLEND) "Listen to the sounds. Which one is it?" else "Which one starts with") {
                Main.after(0.2) { step(0) }
            }
        } else {
            step(0)
        }
    }
}

@Composable
fun SoundGameScreen(mode: SoundGameMode, only: List<String>? = null) {
    val m = remember { SoundGameModel(mode, only) }
    m.progress = LocalProgress.current
    m.settings = LocalSettings.current
    m.session = LocalSession.current
    val compact = isCompactHeight()
    val accent = if (mode == SoundGameMode.BLEND) hex(0x2E7D6E) else hex(0xC8433A)

    LaunchedEffect(Unit) { if (m.round == null) m.deal() }
    StopWhenExiting { m.alive = false; m.generation += 1 }
    DisposableEffect(Unit) {
        onDispose { m.alive = false; m.generation += 1; Voice.cancelSoundOut() }
    }

    Box(Modifier.fillMaxSize()) {
        DeckGround(accent)
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeArea)) {
            val round = m.round
            // Choice pictures sized from the screen: big on a tablet, never lost in space.
            val cols = if (maxOf(round?.choices?.size ?: 2, 2) > 2) 3 else 2
            val tile = minOf((maxWidth.value - 36 - 12 * (cols - 1)) / cols, if (compact) 130f else 260f)
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (round != null) {
                    Spacer(Modifier.height(if (compact) 6.dp else 60.dp))
                    HearAgainButton(
                        if (mode == SoundGameMode.BLEND) Icons.Rounded.Hearing else Icons.Rounded.GraphicEq,
                        accent, m.lit,
                        diameter = if (compact) 96.dp else 150.dp,
                        iconSize = if (compact) 51.dp else 81.dp,  // SF ear.fill / waveform at 64pt semibold stand ~68pt tall
                        label = "Hear it again",
                    ) { if (m.armed) m.play(round, m.generation) }
                    Spacer(Modifier.weight(1f))
                    Row(
                        Modifier.widthIn(max = 900.dp).fillMaxWidth().padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        for (w in round.choices) {
                            val out = w.word in m.ruledOut
                            EmojiChoice(
                                image = w.image ?: "", label = w.word, size = tile * 0.58f,
                                isRight = m.right == w.word, isWrong = m.flash == w.word, out = out,
                                armed = m.armed, enabled = m.armed && !out && m.right == null,
                                onTap = { m.pick(w) }, modifier = Modifier.weight(1f),
                            )
                        }
                        // An unfilled column, as LazyVGrid leaves when there are fewer choices.
                        repeat(cols - round.choices.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Spacer(Modifier.weight(2f))
                }
            }
        }
        BackChevron(Modifier.windowInsetsPadding(WindowInsets.safeArea).padding(start = 10.dp, top = 6.dp))
    }
}
