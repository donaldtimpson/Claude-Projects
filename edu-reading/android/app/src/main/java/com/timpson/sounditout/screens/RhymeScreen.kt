package com.timpson.sounditout.screens

import com.timpson.sounditout.ui.safeArea
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.Buzz
import com.timpson.sounditout.core.LocalSession
import com.timpson.sounditout.core.Main
import com.timpson.sounditout.core.Progress
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.SessionStep
import com.timpson.sounditout.core.Settings
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.ui.BackChevron
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.LocalSettings
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.DeckGround
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.hex
import com.timpson.sounditout.ui.theme.softShadow

// Port of Views/RhymeView.swift (Rhyme Time).
//
// Hearing that two words end the same is an EAR skill, and it comes before reading —
// so nothing here is printed. The first version showed written choices, which the
// child who needs this game can't read and the child who can read doesn't need.
//
// A round: a picture is named ("cat"), then each choice is named in turn as it
// lights up, so a picture that could be called two things is pinned to one word.
// Then the child taps the one that rhymes. Like Find It, a wrong tap is only ruled
// out — the game never scolds.

private class RhymeModel {
    lateinit var progress: Progress
    lateinit var settings: Settings
    var session: SessionStep? = null

    var round by mutableStateOf<Deal.RhymeRound?>(null)
    var right by mutableStateOf<String?>(null)
    var flash by mutableStateOf<String?>(null)
    var ruledOut by mutableStateOf(setOf<String>())
    var armed by mutableStateOf(false)
    var naming by mutableStateOf<String?>(null)     // the choice being named right now
    var generation by mutableIntStateOf(0)          // so a stale naming chain stops
    var asked = false                                // the first round asks in words
    var alive = true

    private fun later(s: Double, block: () -> Unit) = Main.after(s) { if (alive) block() }

    fun pick(p: ReadingContent.Pic) {
        val r = round ?: return
        if (!armed || right != null || p.word in ruledOut) return
        if (p == r.answer) {
            armed = false
            right = p.word
            Buzz.yes()
            Voice.chime()
            progress.rhymeGot()
            session?.scored()
            // Say the pair together — "cat, bat" — so the rhyme itself is the reward.
            later(0.35) { Voice.say("${r.target.word}, ${p.word}") }
            // After the step's last right answer the session moves on: no next question.
            later(2.2) { if (session?.finished != true) { right = null; deal() } }
        } else {
            Voice.say(p.word)
            Buzz.no()
            flash = p.word
            later(0.45) { flash = null; ruledOut = ruledOut + p.word }
        }
    }

    fun deal() {
        val r = Deal.rhymeRound(settings.rhymeChoices) ?: return
        round = r
        ruledOut = emptySet(); armed = false; flash = null; naming = null
        generation += 1
        val gen = generation
        val ask = !asked
        asked = true
        later(0.35) {
            Voice.say(if (ask) "What rhymes with ${r.target.word}?" else r.target.word) { name(r.choices, 0, gen) }
        }
    }

    /** Name each choice in turn as it lights up, then hand over to the child. */
    fun name(choices: List<ReadingContent.Pic>, i: Int, gen: Int) {
        if (gen != generation || !alive) return
        if (i >= choices.size) { naming = null; armed = true; return }
        Main.after(if (i == 0) 0.5 else 0.25) {
            if (gen != generation || !alive) return@after
            naming = choices[i].word
            Voice.say(choices[i].word) { name(choices, i + 1, gen) }
        }
    }
}

@Composable
fun RhymeScreen() {
    val m = remember { RhymeModel() }
    m.progress = LocalProgress.current
    m.settings = LocalSettings.current
    m.session = LocalSession.current
    val compact = isCompactHeight()
    val accent = hex(0x7A5EA8)

    LaunchedEffect(Unit) { if (m.round == null) m.deal() }
    StopWhenExiting { m.alive = false; m.generation += 1 }
    DisposableEffect(Unit) { onDispose { m.alive = false; m.generation += 1 } }

    Box(Modifier.fillMaxSize()) {
        DeckGround(accent)
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeArea)) {
            val round = m.round
            // Choice pictures sized from the screen: big on a tablet, never lost in space.
            // Three in a row; two or four as one or two rows of two.
            val cols = if ((round?.choices?.size ?: 2) == 3) 3 else 2
            val tile = minOf((maxWidth.value - 36 - 12 * (cols - 1)) / cols, if (compact) 130f else 260f)
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (round != null) {
                    Spacer(Modifier.height(if (compact) 6.dp else 54.dp))
                    // The target picture: tap to hear its word again.
                    Column(
                        Modifier
                            .plainButton("Hear ${round.target.word} again") { if (m.armed) Voice.say(round.target.word) }
                            .softShadow(Color.Black.copy(alpha = 0.08f), 6.dp, 3.dp, cornerRadius = 28.dp)
                            .background(Skin.live.card, RoundedCornerShape(28.dp))
                            .padding(horizontal = 34.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(round.target.image, style = emoji(if (compact) 62f else 110f))
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = accent, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Column(
                        Modifier.widthIn(max = 900.dp).fillMaxWidth().padding(horizontal = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) { for (line in round.choices.chunked(cols)) Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        for (p in line) {
                            val out = p.word in m.ruledOut
                            EmojiChoice(
                                image = p.image, label = p.word, size = tile * 0.58f,
                                isRight = m.right == p.word, isWrong = m.flash == p.word, out = out,
                                armed = m.armed, enabled = m.armed && !out && m.right == null,
                                onTap = { m.pick(p) }, modifier = Modifier.weight(1f),
                                lit = m.naming == p.word, accent = accent, shadow = true,
                            )
                        }
                        repeat(cols - line.size) { Spacer(Modifier.weight(1f)) }
                    } }
                    Spacer(Modifier.weight(2f))
                }
            }
        }
        BackChevron(Modifier.windowInsetsPadding(WindowInsets.safeArea).padding(start = 10.dp, top = 6.dp))
    }
}
