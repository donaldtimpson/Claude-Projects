package com.timpson.sounditout.screens

import com.timpson.sounditout.core.Dice
import com.timpson.sounditout.core.dealt
import com.timpson.sounditout.core.dealtElement

import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.BuildConfig
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.ui.AdaptiveCard
import com.timpson.sounditout.ui.CardIds
import com.timpson.sounditout.ui.CardTag
import com.timpson.sounditout.ui.DeckOnChange
import com.timpson.sounditout.ui.DeckScreen
import com.timpson.sounditout.ui.FitText
import com.timpson.sounditout.ui.ListenToSay
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.LocalSettings
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.andika
import com.timpson.sounditout.ui.theme.hex
import com.timpson.sounditout.ui.theme.phonicsString
import com.timpson.sounditout.ui.theme.systemSize
import kotlin.math.ceil

// Port of NumbersView (Views/IdeaDecks.swift).

private val tokens = listOf("🔵", "🟠", "🟣", "🟢", "🔴", "🟡", "⭐️", "🍎", "🐟", "🌸")

/** `start`: screenshot router only — open at a given card. */
@Composable
fun NumbersScreen(start: Int = 0) {
    val progress = LocalProgress.current
    val settings = LocalSettings.current
    val context = LocalContext.current
    val c = ReadingContent.shared
    val accent = hex(0xC98A3E)
    val ordered = remember { mutableStateOf(true) }
    var advanceReq by remember { mutableIntStateOf(0) }
    // DEBUG `--es level <n>` (iOS `-level n`).
    val override = remember {
        if (!BuildConfig.DEBUG) null else {
            var x: android.content.Context? = context
            while (x is ContextWrapper && x !is Activity) x = x.baseContext
            (x as? Activity)?.intent?.getStringExtra("level")?.toIntOrNull()
        }
    }
    fun rebuild(): List<Int> {
        val top = maxOf(override ?: settings.numberLevel, 1)
        val cards = (1..top).toList()
        return if (ordered.value) cards else cards.dealt("numbers")
    }
    var pool by remember { mutableStateOf(rebuild()) }
    val index = remember { mutableStateOf(start) }
    DeckOnChange(settings.numberLevel) { index.value = 0; pool = rebuild() }
    DeckOnChange(ordered.value) { index.value = 0; pool = rebuild() }

    DeckScreen(
        title = "Numbers", count = pool.size, index = index, accent = accent,
        ordered = ordered, advance = advanceReq,
        onTap = { i ->
            val n = pool[minOf(i, pool.size - 1)]
            Voice.say(c.numbers.words[n - 1]); progress.counted(n)
        },
    ) { i ->
        val n = pool[minOf(i, maxOf(pool.size - 1, 0))]
        val word = c.numbers.words[n - 1]
        // Say the number — "seven" — and the deck counts on to the next.
        ListenToSay(
            word, Modifier.fillMaxSize(), accent = accent, inFront = true,
            onMatch = { progress.counted(n); advanceReq += 1 },
        ) {
            Box(Modifier.fillMaxSize()) {
                AdaptiveCard(
                    Modifier.fillMaxSize(),
                    art = {
                        // Listening puts a pill at the top of the card; keep the
                        // counters (a full hundred-square reaches the top) clear of it.
                        BoxWithConstraints(
                            Modifier.fillMaxSize().background(Skin.live.card)
                                .padding(top = if (LocalSettings.current.listenForVoice) 40.dp else 0.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            val w = maxWidth
                            val h = maxHeight
                            val density = LocalDensity.current
                            // The numeral means nothing to a pre-reader, so the count
                            // leads and the numeral supports it.
                            // From the top with a small fixed margin, as on iOS.
                            // Rows of ten (past twenty) fill the card's width and reach its top: give
                            // them a margin, so the corner buttons never sit on the first row's counters.
                            // (Listening already moves them down, under its pill.)
                            val roomy = n > 20 && !LocalSettings.current.listenForVoice
                            // The side margin stays whether or not listening is on, so the
                            // hundred-square keeps its size and only moves down under the pill.
                            val narrow = n > 20
                            Column(
                                Modifier.align(Alignment.TopCenter).padding(top = if (roomy) 28.dp else 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(h * 0.05f),
                            ) {
                                Box(Modifier.height(h * 0.62f), contentAlignment = Alignment.Center) {
                                    Grouped(n, tokens[n % tokens.size], if (narrow) w * 0.88f else w, h * 0.62f)
                                }
                                val numeral = with(density) { minOf(h * 0.26f, 84.dp).toSp() }
                                Text("$n", style = andika(numeral.value, bold = true), color = accent)
                            }
                        }
                    },
                    caption = {
                        FitText(phonicsString(word), andika(40f, bold = true), modifier = Modifier.padding(horizontal = 16.dp))
                    },
                )
                CardTag(CardIds.numbers + n, Modifier.align(Alignment.BottomEnd).padding(14.dp))
            }
        }
    }
}

/** Rows of five up to twenty, because a row of seventeen cannot be counted by eye.
 *  Past twenty it switches to rows of TEN, which is the hundred-square a child meets
 *  later — and the only arrangement in which forty-two is legible. */
@Composable
private fun Grouped(n: Int, token: String, w: Dp, h: Dp) {
    val cols = if (n <= 5) n else if (n <= 20) 5 else 10
    val rows = ceil(n.toDouble() / cols).toInt()
    // Sized to fit the box it is given (h): each row is 0.9 of a cell with 0.16
    // between, so ten rows of the hundred-square stay inside it.
    val cell = minOf(w / (cols + 1), h / (rows * 1.06f + 0.2f))
    val sp = with(LocalDensity.current) { (cell * 0.78f).toSp() }
    Column(verticalArrangement = Arrangement.spacedBy(cell * 0.16f), horizontalAlignment = Alignment.CenterHorizontally) {
        for (r in 0 until rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(cell * 0.16f), verticalAlignment = Alignment.CenterVertically) {
                for (k in 0 until minOf(cols, n - r * cols)) Box(Modifier.height(cell * 0.9f), contentAlignment = Alignment.Center) {
                    Text(token, style = systemSize(sp.value))
                }
            }
        }
    }
}
