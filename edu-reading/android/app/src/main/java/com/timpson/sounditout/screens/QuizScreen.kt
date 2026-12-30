package com.timpson.sounditout.screens

import com.timpson.sounditout.ui.safeArea
import com.timpson.sounditout.core.Dice
import com.timpson.sounditout.core.dealt
import com.timpson.sounditout.core.dealtElement

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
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
import com.timpson.sounditout.core.SessionStep
import com.timpson.sounditout.core.Settings
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.ui.BackChevron
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.LocalSettings
import com.timpson.sounditout.ui.Pictures
import com.timpson.sounditout.ui.WordPicture
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.DeckGround
import com.timpson.sounditout.ui.theme.Phonics
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.hex
import com.timpson.sounditout.ui.theme.softShadow
import kotlin.math.ceil

// Port of Views/QuizView.swift (Find It).
//
// The only place in the app that gets an UNAMBIGUOUS answer out of a child.
// Everything else is self-assessed: a card is tapped, a word is said, a grown-up
// decides. Tapping the right picture out of several is a real signal, and it is
// the one input a pre-literate child can give cleanly.
//
// Two modes, one engine, and the easier one needs no reading at all:
//   • Listen — the app says a word, the child finds the picture. Works from about
//     two, and tests vocabulary rather than decoding.
//   • Read   — the word is printed, the child finds the picture. The same screen
//     with the prompt swapped, available the moment they can decode.
//
// Nothing here punishes. A wrong tap shakes gently and stays put; there is no red
// cross, no buzzer, no score to lose. The child simply has not finished yet.

private class QuizModel {
    lateinit var progress: Progress
    lateinit var settings: Settings
    var session: SessionStep? = null

    data class Round(val answer: String, val choices: List<String>)

    var round by mutableStateOf<Round?>(null)
    var right by mutableStateOf<String?>(null)
    /** Choices already ruled out this round. A wrong pick is not punished — it is
     *  taken off the table, which is definite feedback AND narrows the question. */
    var ruledOut by mutableStateOf(setOf<String>())
    var flash by mutableStateOf<String?>(null)
    /** Taps are ignored until the word has finished being spoken. A child who is
     *  enjoying it taps fast, and without this the next question arrives under a
     *  finger already on its way down and is answered by accident. */
    var armed by mutableStateOf(false)
    var asked = 0
    var prompted = false
    var dealt by mutableIntStateOf(0)
    var alive = true

    val reads: Boolean get() = settings.quizReads

    private fun later(s: Double, block: () -> Unit) = Main.after(s) { if (alive) block() }

    fun pick(w: String) {
        val r = round ?: return
        if (!armed || right != null || w in ruledOut) return
        if (w == r.answer) {
            armed = false
            right = w
            Buzz.yes()
            Voice.chime()
            // Read mode is decoding; Listen mode is vocabulary. Both count, apart.
            if (reads) progress.readWord(w) else progress.knewWord(w)
            progress.answeredQuiz()
            session?.scored()
            asked += 1
            // Long enough to see the green and the tick before the next question.
            // After the step's last right answer the session moves on: no next question.
            later(1.3) { if (session?.finished != true) { right = null; deal() } }
        } else {
            Buzz.no()
            flash = w
            later(0.45) { flash = null; ruledOut = ruledOut + w }
        }
    }

    fun deal() {
        val pool = Pictures.gameWords(settings.pictureStyle)
        val k = settings.quizChoices
        if (pool.size <= k) return
        val answer = pool.dealtElement("find.answer")!!
        // Distractors come from the SAME deck where possible: a child choosing
        // between a dog and a rocket has learned nothing, and choosing between a
        // dog and a fox has.
        // …and of the same KIND: a lone photo among drawings (or the reverse) is a
        // giveaway that has nothing to do with the word.
        // (With Photos or Drawings chosen, every word in the pool is already that kind.)
        // Asks whether the photo exists, never decodes it. (UIImage(named:) is lazy on
        // iOS; Pictures.photo decodes the JPEG, and doing that for the whole pool on
        // every deal stalled the main thread long enough for an ANR under monkey.)
        val isPhoto = { w: String -> if (settings.pictureStyle == Settings.PictureStyle.BOTH) Pictures.exists(w) else true }
        val photo = isPhoto(answer.word)
        val sameKind = pool.filter { it.word != answer.word && isPhoto(it.word) == photo }
        val others = sameKind.filter { it.category == answer.category }.toMutableList()
        if (others.size < k - 1) others += sameKind.filter { it !in others }
        if (others.size < k - 1) others += pool.filter { it.word != answer.word && it !in others }
        val picks = others.dealt("find.decoys").take(k - 1).map { it.word }
        round = Round(answer.word, (picks + answer.word).dealt("find.choices"))
        ruledOut = emptySet()
        armed = false
        dealt += 1
        val deal = dealt
        if (reads) {
            // Nothing to wait for, but still a beat so a fast tapper cannot answer
            // the next question with the tap that answered the last one.
            if (!prompted) { prompted = true; Voice.say("Which picture is this word?") }
            later(0.45) { armed = true }
        } else {
            val ask = !prompted
            prompted = true
            later(0.3) {
                Voice.say(if (ask) "Find the ${answer.word}!" else answer.word) { if (deal == dealt) armed = true }
            }
            // Belt and braces: if the utterance never reports back, do not leave
            // the child tapping a dead screen.
            later(3.0) { if (!armed && deal == dealt) armed = true }
        }
    }
}

@Composable
fun QuizScreen() {
    val m = remember { QuizModel() }
    m.progress = LocalProgress.current
    m.settings = LocalSettings.current
    m.session = LocalSession.current
    val accent = hex(0x3E8FA8)

    LaunchedEffect(Unit) { if (m.round == null) m.deal() }
    StopWhenExiting { m.alive = false }
    DisposableEffect(Unit) { onDispose { m.alive = false } }

    Box(Modifier.fillMaxSize()) {
        DeckGround(accent)
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeArea)) {
            val round = m.round
            // prompt
            Box(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 14.dp), contentAlignment = Alignment.Center) {
                if (round != null) {
                    if (m.reads) {
                        // The printed word: this is the reading test.
                        Phonics(round.answer, 48f)
                    } else {
                        // No text at all, so a child who cannot read can still play.
                        Box(
                            Modifier
                                .plainButton("Hear the word") { Voice.say(round.answer) }
                                .size(96.dp)
                                .softShadow(Color.Black.copy(alpha = 0.10f), 6.dp, 3.dp, cornerRadius = 48.dp)
                                .clip(CircleShape)
                                .background(Skin.live.card),
                            contentAlignment = Alignment.Center,
                        ) {
                            // SF speaker.wave.3.fill at 40pt: three waves (VolumeUp has two).
                            com.timpson.sounditout.ui.SpeakerWave3(accent, Modifier.size(66.dp, 56.dp), scale = 1.12f)
                        }
                    }
                }
            }
            if (round != null) {
                // The pictures should own the screen. Two choices go one above the
                // other so each is as large as possible — a bigger picture is an
                // easier question, which is the point at this age. Three or four
                // fall back to a grid.
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                    val two = round.choices.size <= 2
                    val cols = if (two) 1 else 2
                    val rows = if (two) 2 else ceil(round.choices.size / 2.0).toInt()
                    val h = (maxHeight.value - (rows + 1) * 12) / rows
                    val cw = (maxWidth.value - (cols - 1) * 12) / cols
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Rows of `cols`, each centred, so a lone last picture (three
                        // choices) sits in the middle rather than against the left edge.
                        for (row in round.choices.chunked(cols)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                            ) {
                                for (w in row) QuizChoice(m, w, h.dp, Modifier.width(cw.dp))
                            }
                        }
                    }
                }
            }
        }
        BackChevron(Modifier.windowInsetsPadding(WindowInsets.safeArea).padding(start = 10.dp, top = 6.dp))
    }
}

@Composable
private fun QuizChoice(m: QuizModel, w: String, height: Dp, modifier: Modifier) {
    val isRight = m.right == w
    val isWrong = m.flash == w
    val out = w in m.ruledOut
    val scale by animateFloatAsState(
        if (isRight) 1.05f else if (out) 0.94f else 1f, swiftSpring(0.3f, 0.6f), label = "scale",
    )
    val alpha by animateFloatAsState(
        // …times SwiftUI's own dimming of the `.disabled(!armed || out || right != nil)` button.
        // The right answer keeps full strength, as on iOS.
        (if (out && !isWrong) 0.35f else (if (m.armed || isRight) 1f else 0.55f)) *
            (if ((!m.armed || out || m.right != null) && !isRight) DISABLED_ALPHA else 1f),
        swiftSpring(0.3f, 0.7f), label = "alpha",
    )
    val shake = wrongShake(isWrong)
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier
            .graphicsLayer { translationX = shake * density; scaleX = scale; scaleY = scale; this.alpha = alpha }
            .grayscale(if (out && !isWrong) 0.9f else 0f)
            .softShadow(Color.Black.copy(alpha = 0.07f), 5.dp, 3.dp, cornerRadius = 18.dp)
            .plainButton(w) { if (m.armed && !out && m.right == null) m.pick(w) }
            .clip(shape)
            // The whole card turns green or red for a moment. A child needs the
            // answer to be unmissable, and colour carries further than a border.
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
            )
            .padding(10.dp),
    ) {
        WordPicture(w, Modifier.fillMaxWidth().height(maxOf(height - 20.dp, 80.dp)),
            preferPhoto = m.settings.pictureStyle != Settings.PictureStyle.DRAWINGS)
        AnimatedVisibility(
            isRight, Modifier.align(Alignment.TopEnd),
            enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut(),
        ) {
            // checkmark.circle.fill with .foregroundStyle(green, .white): the palette's
            // first colour is the CHECK, the second the disc — a green tick on white.
            Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(33.dp).background(Color.White, CircleShape))
                Icon(Icons.Rounded.Check, null, tint = RightGreen, modifier = Modifier.size(22.dp))
            }
        }
    }
}
