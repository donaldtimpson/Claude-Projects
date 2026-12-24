package com.timpson.sounditout.screens

import com.timpson.sounditout.ui.safeArea
import com.timpson.sounditout.core.Dice
import com.timpson.sounditout.core.dealt
import com.timpson.sounditout.core.dealtElement

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QuestionMark
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.Buzz
import com.timpson.sounditout.core.Main
import com.timpson.sounditout.core.Progress
import com.timpson.sounditout.core.Settings
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.ui.BackChevron
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.LocalSettings
import com.timpson.sounditout.ui.Pictures
import com.timpson.sounditout.ui.WordPicture
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.AppGround
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.hex
import com.timpson.sounditout.ui.theme.mixed
import java.util.UUID
import kotlin.math.ceil

// Port of Views/MatchView.swift (Match Up).
//
// A memory game. For a pre-reader every pair is two of the same PICTURE — memory and
// naming, which a three-year-old can actually do. Once Find It is set to reading
// (the grown-ups' "Read" switch), pairs become a picture and its WORD, so matching
// them is reading practice wearing a game's clothes. Turn two cards; a pair stays up
// and the word is spoken, a mismatch turns back. Clear the board to win. No timer, no
// score — just the quiet satisfaction of the board emptying.

private class MatchModel {
    lateinit var progress: Progress
    lateinit var settings: Settings

    data class Card(val id: String = UUID.randomUUID().toString(), val word: String, val picture: Boolean)

    var cards by mutableStateOf<List<Card>>(emptyList())
    var up by mutableStateOf(setOf<String>())
    var matched by mutableStateOf(setOf<String>())
    var busy = false
    var won by mutableStateOf(false)
    var alive = true
    private var board = 0

    fun tap(card: Card) {
        if (busy || card.id in matched || card.id in up) return
        up = up + card.id
        if (up.size != 2) return
        val ids = up.toList()
        val a = cards.firstOrNull { it.id == ids[0] }
        val b = cards.firstOrNull { it.id == ids[1] }
        if (a == null || b == null) { up = emptySet(); return }
        if (a.word == b.word) {
            Buzz.yes()
            Voice.say(a.word)
            matched = matched + up; up = emptySet()
            if (matched.size == cards.size) win()
        } else {
            busy = true
            val b0 = board
            Main.after(0.9) { if (b0 == board) { up = emptySet(); busy = false } }
        }
    }

    private fun win() {
        won = true
        Voice.celebrate()
        progress.matchWon()
        val b0 = board
        Main.after(1.7) { if (alive && b0 == board) setup() }
    }

    fun setup() {
        board += 1
        up = emptySet(); matched = emptySet(); busy = false; won = false
        // Distinct words only — pairs are matched by word, so a word appearing twice
        // (e.g. the same noun in two picture categories) would let cards match across
        // pairs and the board could never be cleared.
        val seen = mutableSetOf<String>()
        // One kind of picture on the board: photographs when the grown-ups chose
        // Photos, otherwise the drawings (a board of some photos and some emoji
        // was two kinds of thing to match, not one).
        val words = Pictures.gameWords(if (settings.pictureStyle == Settings.PictureStyle.PHOTOS) Settings.PictureStyle.PHOTOS else Settings.PictureStyle.DRAWINGS)
            .map { it.word }.dealt("match.words").filter { seen.add(it) }.take(settings.matchPairs)
        val reads = settings.quizReads
        cards = words.flatMap { listOf(Card(word = it, picture = true), Card(word = it, picture = !reads)) }.dealt("match.cards")
    }
}

@Composable
fun MatchScreen() {
    val m = remember { MatchModel() }
    m.progress = LocalProgress.current
    m.settings = LocalSettings.current
    val accent = hex(0x3E8FA8)
    val pairs = m.settings.matchPairs

    LaunchedEffect(Unit) { if (m.cards.isEmpty()) { m.setup(); Voice.say("Find the pairs!") } }
    // .onChange(of: settings.matchPairs) { setup() }
    var seenPairs by remember { mutableStateOf(pairs) }
    LaunchedEffect(pairs) { if (pairs != seenPairs) { seenPairs = pairs; m.setup() } }
    DisposableEffect(Unit) { onDispose { m.alive = false } }

    Box(Modifier.fillMaxSize()) {
        AppGround()
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeArea)) {
            // Size the cards to fill the space, so the board grows on a tablet instead
            // of being a short line of small cards up top.
            val count = maxOf(m.cards.size, 2)
            val cols = if (count <= 6) 3 else 4
            val rows = ceil(count.toDouble() / cols).toInt()
            val spacing = 14f
            val availW = maxWidth.value - 40
            // 60 above and below: the back button sits in the top corner, and on a
            // phone on its side a board sized to 20 dp margins ran up under it.
            val availH = maxHeight.value - 120
            val side = maxOf(
                60f,
                minOf((availW - (cols - 1) * spacing) / cols, (availH - (rows - 1) * spacing) / rows),
            )
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(spacing.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                for (row in m.cards.chunked(cols)) {
                    // LazyVGrid with fixed columns: a short last row starts at the left.
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.dp)) {
                        for (card in row) CardView(m, card, side.dp, accent)
                        repeat(cols - row.size) { Box(Modifier.size(side.dp)) }
                    }
                }
            }
        }
        if (m.won) GameCelebration(accent)
        BackChevron(Modifier.windowInsetsPadding(WindowInsets.safeArea).padding(start = 10.dp, top = 6.dp))
    }
}

/** Room around a card for the outer half of its outline (the 3 dp ring sits 1.5 dp out). */
private val RING_ROOM = 2.dp

@Composable
private fun CardView(m: MatchModel, card: MatchModel.Card, side: Dp, accent: androidx.compose.ui.graphics.Color) {
    val isMatched = card.id in m.matched
    val isUp = isMatched || card.id in m.up
    val spring = swiftSpring<Float>(0.3f, 0.7f)
    val face by animateFloatAsState(if (isUp) 1f else 0f, spring, label = "face")
    val dim by animateFloatAsState(if (isMatched) 0.5f else 1f, spring, label = "dim")
    val scale by animateFloatAsState(if (isMatched) 0.96f else 1f, spring, label = "scale")
    val shape = RoundedCornerShape(16.dp)
    // No disabled state: a disabled look made face-up cards seem faded. tap()
    // already ignores taps on busy / face-up / matched cards.
    Box(
        Modifier
            // A faded (matched) card is drawn through an offscreen layer, which is cut
            // to the layer's bounds: give the layer a little room around the card for
            // the outer half of the ring, without changing the card's laid-out size.
            .layout { mm, c ->
                val pad = RING_ROOM.roundToPx()
                val p = mm.measure(c.offset(2 * pad, 2 * pad))
                layout(p.width - 2 * pad, p.height - 2 * pad) { p.placeRelative(-pad, -pad) }
            }
            .graphicsLayer { alpha = dim; scaleX = scale; scaleY = scale }
            .padding(RING_ROOM)
            .plainButton(if (isUp) card.word else "Card") { m.tap(card) }
            .size(side)
            // SwiftUI's `.stroke` on the card's outline: centred on the edge, half
            // of it outside the card. Modifier.border draws wholly inside, which
            // laid a darker line along the inside of every face-down card.
            .drawWithContent {
                drawContent()
                val w = (if (isMatched) 3.dp else 1.dp).toPx()
                drawRoundRect(
                    if (isMatched) RightGreen else Skin.live.cardInk.copy(alpha = 0.12f),
                    cornerRadius = CornerRadius(16.dp.toPx()), style = Stroke(w),
                )
            },
    ) {
        // The back.
        Box(
            Modifier.matchParentSize().graphicsLayer { alpha = 1f - face }
                .clip(shape).background(accent.mixed(Skin.live.card, 0.18)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.QuestionMark, null, tint = accent.copy(alpha = 0.7f),
                modifier = Modifier.size(side * 0.36f),
            )
        }
        // The face.
        Box(
            Modifier.matchParentSize().graphicsLayer { alpha = face }
                .clip(shape).background(Skin.live.card),
            contentAlignment = Alignment.Center,
        ) {
            if (card.picture) WordPicture(card.word, Modifier.matchParentSize().padding(side * 0.1f),
                preferPhoto = m.settings.pictureStyle == Settings.PictureStyle.PHOTOS)
            else FitPhonics(card.word, side.value * 0.28f, Modifier.matchParentSize().padding(4.dp))
        }
    }
}
