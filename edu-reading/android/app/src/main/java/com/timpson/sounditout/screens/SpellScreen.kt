package com.timpson.sounditout.screens

import com.timpson.sounditout.ui.safeArea
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.Buzz
import com.timpson.sounditout.core.LocalSession
import com.timpson.sounditout.core.Main
import com.timpson.sounditout.core.Progress
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.SessionStep
import com.timpson.sounditout.core.Settings
import com.timpson.sounditout.core.Sound
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.ui.BackChevron
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.LocalSettings
import com.timpson.sounditout.ui.glassCircle
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.AppGround
import com.timpson.sounditout.ui.theme.Phonics
import com.timpson.sounditout.ui.theme.PhonicsParts
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.Theme
import com.timpson.sounditout.ui.theme.hex
import com.timpson.sounditout.ui.theme.softShadow
import java.util.UUID
import kotlin.math.PI
import kotlin.math.sin

// Port of Views/SpellView.swift (Build a Word, + Shake).
//
// Building a word, the mirror of reading it — and the bridge to writing. A picture
// (or, for a word with no picture, just its sound), one slot per GRAPHEME, and a
// tray of grapheme tiles: "sh" and "ck" are one tile each, because they are one
// sound each. Every tile says its sound when touched, so the child spells by ear
// rather than from memorised letter strings. Only the right tile for the next slot
// locks in; a wrong one says its sound and stays in the tray. Tapping the glowing
// slot plays the sound it wants — help, never a telling-off.
//
// Words come only from the decodable list, in level order (cat before ship before
// cake), so a beginner never meets "knife".

private class SpellModel(val level: String?) {
    lateinit var progress: Progress
    lateinit var settings: Settings
    var session: SessionStep? = null
    private val c get() = ReadingContent.shared

    data class Tile(val id: String = UUID.randomUUID().toString(), val grapheme: String, val phoneme: String)

    var pool by mutableStateOf<List<ReadingContent.Word>>(emptyList())
    var index by mutableIntStateOf(0)
    var placed by mutableIntStateOf(0)
    var tray by mutableStateOf<List<Tile>>(emptyList())
    var done by mutableStateOf(false)
    var wrongTile by mutableStateOf<String?>(null)
    var wrongTap by mutableIntStateOf(0)
    var active by mutableStateOf<Int?>(null)
    var alive = true
    /** Bumped per word, so a finished word's late "next word" can't skip the one after. */
    private var roundToken = 0
    /** A built word not yet counted toward the session: it counts once its read-back
     *  has finished (or the child skips on), so the step never ends — and "up next"
     *  never starts — while the word is still being sounded out. */
    private var unscored = false

    val round: ReadingContent.Word? get() = if (pool.isEmpty()) null else pool[index % pool.size]
    val sounds: List<Sound> get() = round?.let { c.sounds(it) } ?: emptyList()

    fun tap(tile: Tile) {
        val want = sounds.getOrNull(placed) ?: return
        if (done) return
        // A silent letter has no sound of its own; its tile says nothing.
        if (tile.phoneme != "_") Voice.phoneme(tile.phoneme)
        if (tile.grapheme.lowercase() == want.grapheme.lowercase()) {
            placed += 1
            tray = tray.filter { it.id != tile.id }
            Buzz.pick()
            if (placed == sounds.size) finish()
        } else {
            Buzz.no()
            wrongTile = tile.id
            wrongTap += 1
            // As on iOS, unguarded: a second miss inside 0.5 s is cut short by the first's clear.
            Main.after(0.5) { wrongTile = null }
        }
    }

    private fun finish() {
        done = true
        val w = round ?: return
        progress.spelledWord(w.word)
        unscored = true
        val token = roundToken
        val s = sounds
        // Read back what was built — each sound lit in its slot, then the word.
        Main.after(0.4) {
            if (!alive || token != roundToken) return@after
            val cheer = {
                scoreBuilt()
                Buzz.yes()
                Voice.celebrate()
                Main.after(1.3) { if (alive && token == roundToken && session?.finished != true) { index += 1; setupRound() } }
            }
            if (Voice.hasAnyLetterAudio) {
                Voice.soundOut(s, w.word, onStep = { i -> active = i }, then = cheer)
            } else {
                Voice.say(w.word); cheer()
            }
        }
    }

    private fun scoreBuilt() {
        if (!unscored) return
        unscored = false
        session?.scored()
    }

    fun skip() { Voice.cancelSoundOut(); scoreBuilt(); index += 1; setupRound() }
    fun say() { round?.word?.let { Voice.say(it) } }

    fun makePool() {
        pool = Deal.spellPool(level)
        setupRound()
    }

    fun setupRound() {
        roundToken += 1
        placed = 0; done = false; wrongTile = null; active = null
        val round = round ?: return
        tray = Deal.spellTray(round, settings.spellDecoys).map { Tile(grapheme = it.grapheme, phoneme = it.phoneme) }
        say()
    }
}

@Composable
fun SpellScreen(level: String? = null) {
    val m = remember { SpellModel(level) }
    m.progress = LocalProgress.current
    m.settings = LocalSettings.current
    m.session = LocalSession.current
    val accent = hex(0xC98A3E)

    LaunchedEffect(Unit) { if (m.pool.isEmpty()) m.makePool() }
    StopWhenExiting { m.alive = false }
    DisposableEffect(Unit) { onDispose { m.alive = false; Voice.cancelSoundOut() } }

    Box(Modifier.fillMaxSize()) {
        AppGround()
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeArea)) {
            // Everything scales with the screen: a phone is the baseline, a tablet up to 1.7×.
            val k = minOf(maxOf(maxWidth.value / 393f, 1f), 1.7f)
            val short = maxHeight < 520.dp          // phone landscape: squeeze vertically
            val round = m.round
            val trayWidth = maxWidth.value - 40
            if (round != null) {
                // In a Play session, clear of its skip button and dots along the bottom
                // edge (skip covered the last letter tile).
                Box(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = if (m.session == null) 20.dp else 44.dp)) {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (short) 10.dp else 26.dp),
                    ) {
                        Spacer(Modifier.weight(1f))
                        Box(Modifier.plainButton("Hear the word") { m.say() }) {
                            val img = round.image
                            if (img != null) {
                                Text(img, style = emoji(if (short) 64f else 116f * k))
                            } else {
                                // speaker.wave.2.circle.fill
                                com.timpson.sounditout.ui.SpeakerCircleFill(96.dp, accent)
                            }
                        }
                        Slots(m, k, accent)
                        Spacer(Modifier.weight(1f))
                        Tray(m, k, trayWidth, short, accent)
                    }
                    if (m.done) GameCelebration(accent)
                }
            }
        }
        BackChevron(Modifier.windowInsetsPadding(WindowInsets.safeArea).padding(start = 10.dp, top = 6.dp))
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.safeArea)
                .padding(end = 10.dp, top = 6.dp)
                .size(42.dp)
                .glassCircle()
                .plainButton("Next word") { m.skip() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = Skin.live.cardInk, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun Slots(m: SpellModel, k: Float, accent: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy((8 * k).dp)) {
        m.sounds.forEachIndexed { i, s ->
            val next = i == m.placed && !m.done
            val wide = s.grapheme.length > 1
            val isActive = i == m.active
            val shape = RoundedCornerShape(12.dp)
            Box(
                Modifier
                    .plainButton(if (next) "Hear the next sound" else null) { if (next) Voice.phoneme(s.phoneme) }
                    // Only the empty slots waiting their turn are dimmed: a placed letter
                    // (and the finished word as it is sounded out) stays at full strength.
                    .alpha(if (next || i < m.placed) 1f else DISABLED_ALPHA)
                    .size(((if (wide) 78 else 56) * k).dp, (64 * k).dp)
                    .background(if (isActive) Theme.go.copy(alpha = 0.18f) else Skin.live.card, shape)
                    .border(
                        if (next || isActive) 2.5.dp else 1.5.dp,
                        if (next) accent else if (isActive) Theme.go else Skin.live.cardEdge,
                        shape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (i < m.placed) PhonicsParts(listOf(s), null, 34 * k)
            }
        }
    }
}

@Composable
private fun Tray(m: SpellModel, k: Float, width: Float, short: Boolean, accent: Color) {
    // A fixed number of columns, so a short tray sits centred, not hugging the left —
    // and tiles that shrink to fit, so the last one is never cut off. In landscape
    // the whole tray goes on one row.
    val tray = m.tray
    val cols = maxOf(1, minOf(tray.size, if (short) 8 else 5))
    val gap = 12 * k
    val tw = minOf(72 * k, (width - gap * (cols - 1)) / cols)
    Column(
        // requiredWidth, not width: the row is exactly the space available, and with
        // the 6dp padding a plain width() was squeezed — the last tile came out narrower
        // than the rest. SwiftUI lets the padded grid overflow evenly; so does this.
        Modifier.padding(horizontal = 6.dp).requiredWidth((tw * cols + gap * (cols - 1)).dp),
        verticalArrangement = Arrangement.spacedBy(gap.dp),
        // Each row centred, so a short last row (seven letters: five and two) sits in
        // the middle like every other tray.
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        for (row in tray.chunked(cols)) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap.dp)) {
                for (tile in row) TrayTile(m, tile, tw, accent)
            }
        }
    }
}

@Composable
private fun TrayTile(m: SpellModel, tile: SpellModel.Tile, tw: Float, accent: Color) {
    // Shake: a short side-to-side shake, for a tile tapped out of turn —
    // travel 8 × sin(t·π·3) over 0.45 s.
    val shake = remember(tile.id) { Animatable(0f) }
    val wrong = m.wrongTile == tile.id
    val tap = m.wrongTap
    LaunchedEffect(wrong, tap) {
        if (wrong) { shake.snapTo(0f); shake.animateTo(1f, tween(450, easing = LinearEasing)) } else shake.snapTo(0f)
    }
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier
            .graphicsLayer { translationX = 8f * sin(shake.value * PI.toFloat() * 3f) * density }
            .plainButton(tile.grapheme) { m.tap(tile) }
            .softShadow(Color.Black.copy(alpha = 0.06f), 4.dp, 2.dp, cornerRadius = 14.dp)
            .size(tw.dp, (tw * 0.92f).dp)
            .background(Skin.live.card, shape)
            .border(1.5.dp, accent.copy(alpha = 0.45f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Phonics(tile.grapheme, 32 * tw / 72)
    }
}
