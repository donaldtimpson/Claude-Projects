package com.timpson.sounditout.screens

import com.timpson.sounditout.ui.safeArea
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.timpson.sounditout.ui.Dots
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.Buzz
import com.timpson.sounditout.core.LocalSession
import com.timpson.sounditout.core.Main
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.ui.BackChevron
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.noBackSwipe
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.DeckGround
import com.timpson.sounditout.ui.theme.InkText
import com.timpson.sounditout.ui.theme.PhonicsParts
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.Theme
import com.timpson.sounditout.ui.theme.Underline
import com.timpson.sounditout.ui.theme.andika
import com.timpson.sounditout.ui.theme.mixed
import com.timpson.sounditout.ui.theme.phonicsSentence
import com.timpson.sounditout.ui.theme.softShadow
import kotlinx.coroutines.launch

// Port of Views/BooksView.swift: BookReader (+ WrapWords / FlowLayout, and the
// book's position Dots from CardStack.swift).

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BookReaderScreen(book: ReadingContent.Book) {
    val progress = LocalProgress.current
    val session = LocalSession.current
    val c = ReadingContent.shared
    val tint = bookTint(book)
    val last = book.pages.size + 1          // cover, pages…, question
    val pager = rememberPagerState { last + 1 }
    val scope = rememberCoroutineScope()

    var picked by remember { mutableStateOf<String?>(null) }
    var ruledOut by remember { mutableStateOf(setOf<String>()) }
    var tapped by remember { mutableStateOf<String?>(null) }   // word being helped with, for a highlight
    var active by remember { mutableStateOf<Int?>(null) }

    fun help(token: String) {
        val bare = bare(token)
        tapped = bare
        val w = c.words.firstOrNull { it.word == bare }
        if (Voice.hasAnyLetterAudio && bare !in c.sightSet && w != null) {
            Voice.soundOut(c.sounds(w), w.word, onStep = { i -> active = i }, then = { tapped = null })
        } else {
            Voice.say(bare) { tapped = null }
        }
    }

    fun choose(e: String) {
        if (e == book.question.answer) {
            picked = e
            Buzz.yes()
            Voice.celebrate()
            progress.finishedBook(book.title)
            Main.after(1.6) { session?.finish() }
            for (p in book.pages) progress.readSentence(p.text)
        } else {
            Buzz.no()
            ruledOut = ruledOut + e
        }
    }

    // Dots scrub a plain index; keep it and the pager in step both ways.
    val dotIndex = remember { mutableStateOf(0) }
    LaunchedEffect(pager.currentPage) { dotIndex.value = pager.currentPage }
    LaunchedEffect(Unit) {
        snapshotFlow { dotIndex.value }.collect { if (it != pager.currentPage) pager.scrollToPage(it) }
    }

    // .onChange(of: page): stop any help in progress. And the question asks itself
    // when it comes into view.
    LaunchedEffect(pager.currentPage) {
        Voice.cancelSoundOut(); tapped = null; active = null
        if (pager.currentPage == last && picked == null) Voice.say(book.question.prompt)
    }

    Box(Modifier.fillMaxSize()) {
        DeckGround(tint)
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeArea)) {
            // Pages scale with the screen: a phone is the baseline, a tablet up to 1.6×.
            val k = minOf(maxOf(minOf(maxWidth.value / 393f, maxHeight.value / 760f), 1f), 1.6f)
            Column(Modifier.fillMaxSize()) {
                HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth().noBackSwipe()) { i ->
                    when {
                        i == 0 -> PageCard {
                            Column(
                                Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy((22 * k).dp),
                            ) {
                                Spacer(Modifier.weight(1f))
                                Text(book.cover, style = emoji(150 * k))
                                val (text, lines) = phonicsSentence(book.title, c.sightSet)
                                InkText(text, andika(40 * k), Modifier.padding(horizontal = 24.dp), lines, textAlign = TextAlign.Center)
                                Spacer(Modifier.weight(1f)); Spacer(Modifier.weight(1f))
                            }
                        }
                        i == last -> QuestionPage(
                            book, k, tint, picked, ruledOut, ::choose,
                        )
                        else -> {
                            val p = book.pages[i - 1]
                            PageCard {
                                Column(
                                    Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy((26 * k).dp),
                                ) {
                                    Spacer(Modifier.weight(1f))
                                    FitEmoji(p.picture, (if (graphemeCount(p.picture) > 2) 90f else 130f) * k)
                                    // Each word is its own button: tap for help sounding it out.
                                    WrapWords(p.text.split(" "), Modifier.padding(horizontal = 22.dp)) { token ->
                                        Box(Modifier.plainButton(token) { help(token) }) {
                                            BookWord(token, k, tapped, active)
                                        }
                                    }
                                    Spacer(Modifier.weight(1f)); Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                Dots(last + 1, dotIndex, tint, Modifier.padding(bottom = 10.dp))
            }
        }
        BackChevron(Modifier.windowInsetsPadding(WindowInsets.safeArea).padding(start = 10.dp, top = 6.dp))
        if (pager.currentPage < last) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.safeArea)
                    // In a Play session it sits above the session's skip button, which it overlapped.
                    .padding(end = 20.dp, bottom = if (session == null) 34.dp else 62.dp)
                    .plainButton("Next page") { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }
                    .size(54.dp)
                    .softShadow(Color.Black.copy(alpha = 0.15f), 4.dp, 2.dp, cornerRadius = 27.dp)
                    .background(tint, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
        }
    }
}

private fun bare(t: String): String = t.lowercase().trim { !it.isLetter() }

/** One page: the book's card, filling the space inside the margins. */
@Composable
private fun PageCard(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        Modifier
            .fillMaxSize()
            .padding(start = 20.dp, end = 20.dp, top = 56.dp, bottom = 12.dp)
            .softShadow(Color.Black.copy(alpha = 0.08f), 8.dp, 4.dp, cornerRadius = 26.dp)
            .clip(shape)
            .background(Skin.live.card),
    ) { FitPage(content) }
}

/**
 * The page at its natural height, a third of the spare room above it (what the
 * pages' Spacer weights 1 : 2 do). If it's taller than the card, it shrinks to fit
 * rather than being clipped, as iOS's FitPage does.
 *
 * Every page is three weighted Spacers around its content. SwiftUI measures a
 * page's natural height with each Spacer at its minimum length (8 pt), while a
 * Compose Spacer's is 0, so the natural height here adds those 3 x 8 dp and the
 * page is laid out at that height before it shrinks. Without them a page that
 * just fits on Android (the landscape question) stayed full width while the
 * iPhone's shrank, and its answer tiles reached almost to the card's edges.
 */
@Composable
private fun FitPage(content: @Composable () -> Unit) {
    SubcomposeLayout(Modifier.fillMaxSize()) { c ->
        val loose = c.copy(minHeight = 0, maxHeight = Constraints.Infinity)
        val bare = subcompose("natural", content).maxOfOrNull { it.measure(loose).height } ?: 0
        val natural = bare + 3 * PAGE_SPACER_MIN.roundToPx()
        val s = if (natural > c.maxHeight && natural > 0) c.maxHeight.toFloat() / natural else 1f
        val h = if (s < 1f) natural else c.maxHeight
        val placeables = subcompose("page", content).map { it.measure(c.copy(minHeight = h, maxHeight = h)) }
        layout(c.maxWidth, c.maxHeight) {
            placeables.forEach { p ->
                val x = (c.maxWidth - p.width) / 2
                if (s < 1f) {
                    p.placeWithLayer(x, 0) { scaleX = s; scaleY = s; transformOrigin = TransformOrigin(0.5f, 0f) }
                } else {
                    p.place(x, 0)
                }
            }
        }
    }
}

/** SwiftUI's default Spacer minimum length. */
private val PAGE_SPACER_MIN = 8.dp

@Composable
private fun BookWord(token: String, k: Float, tapped: String?, active: Int?) {
    val c = ReadingContent.shared
    val bare = bare(token)
    val w = if (tapped == bare) c.words.firstOrNull { it.word == bare } else null
    if (w != null) {
        // Mid-help on a listed word: draw it grapheme by grapheme, lit as heard.
        val punct = token.dropWhile { it.isLetter() }
        Row {
            PhonicsParts(c.sounds(w), active, 40 * k, Modifier.alignByBaseline())
            if (punct.isNotEmpty()) Text(punct, style = andika(40 * k), color = Skin.live.cardInk, modifier = Modifier.alignByBaseline())
        }
    } else {
        val (text, lines) = phonicsSentence(token, c.sightSet)
        // `.underline(tapped == bare, color: Theme.go)` on the whole Text: a sight word's
        // own amber underline is set on its piece, so it wins; any other word goes green.
        val all = if (tapped == bare && lines.isEmpty()) listOf(Underline(0, text.length, Theme.go)) else lines
        InkText(text, andika(40 * k), underlines = all)
    }
}

@Composable
private fun QuestionPage(
    book: ReadingContent.Book, k: Float, tint: Color,
    picked: String?, ruledOut: Set<String>, choose: (String) -> Unit,
) {
    val q = book.question
    Box(Modifier.fillMaxSize()) {
        PageCard {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy((26 * k).dp),
            ) {
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.padding(horizontal = 20.dp).plainButton("Hear the question") { Voice.say(q.prompt) },
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    com.timpson.sounditout.ui.GlyphIcon(com.timpson.sounditout.ui.Glyphs.speakerWave2, tint, 17f * k)
                    // One line, shrunk a little if it must be, as on iOS.
                    com.timpson.sounditout.ui.FitText(
                        androidx.compose.ui.text.AnnotatedString(q.prompt),
                        andika(24 * k, bold = true).copy(color = Skin.live.cardInk),
                        modifier = Modifier.weight(1f, fill = false), minScale = 0.7f,
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    for (e in q.choices) {
                        val right = picked == e
                        val out = e in ruledOut
                        // `.disabled(out || picked != nil)` dims the button on top of its own opacity.
                        val alpha by animateFloatAsState(
                            (if (out) 0.35f else 1f) * (if ((out || picked != null) && !right) DISABLED_ALPHA else 1f), label = "out",
                        )
                        val shape = RoundedCornerShape(20.dp)
                        Box(
                            Modifier
                                .weight(1f)
                                .graphicsLayer { this.alpha = alpha }
                                .grayscale(if (out) 0.9f else 0f)
                                .plainButton(e) { if (!out && picked == null) choose(e) }
                                .clip(shape)
                                .background(if (right) RightGreen.copy(alpha = 0.22f) else Skin.live.card)
                                .border(if (right) 4.dp else 1.dp, if (right) RightGreen else Skin.live.cardInk.copy(alpha = 0.12f), shape)
                                .padding(vertical = (18 * k).dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(e, style = emoji(58 * k))
                        }
                    }
                }
                // `if picked != nil`: no child (and so no gap) until the answer is in.
                if (picked != null) {
                    AnimatedVisibility(
                        visibleState = remember { MutableTransitionState(false).apply { targetState = true } },
                        enter = scaleIn() + fadeIn(),
                    ) {
                        Text("The End", style = andika(30 * k, bold = true), color = tint)
                    }
                }
                Spacer(Modifier.weight(1f)); Spacer(Modifier.weight(1f))
            }
        }
        if (picked != null) GameCelebration(tint)
    }
}

/** WrapWords + FlowLayout: words left to right, wrapping, each line centred and the
 *  words in a line sitting on its bottom edge. No lone last word ("The fox hid in a
 *  / box."): the line before gives up its last word when that still fits, as the
 *  iOS FlowLayout does. */
@Composable
private fun WrapWords(words: List<String>, modifier: Modifier = Modifier, item: @Composable (String) -> Unit) {
    androidx.compose.ui.layout.Layout(content = { for (w in words) item(w) }, modifier = modifier) { ms, c ->
        val ps = ms.map { it.measure(androidx.compose.ui.unit.Constraints()) }
        val sp = 12.dp.roundToPx()
        val ls = 8.dp.roundToPx()
        val maxW = if (c.hasBoundedWidth) c.maxWidth else Int.MAX_VALUE
        val rows = mutableListOf(mutableListOf<Int>())
        var w = 0
        ps.forEachIndexed { i, p ->
            val extra = if (rows.last().isEmpty()) p.width else p.width + sp
            if (w + extra > maxW && rows.last().isNotEmpty()) { rows.add(mutableListOf()); w = 0 }
            w += if (rows.last().isEmpty()) p.width else p.width + sp
            rows.last().add(i)
        }
        if (rows.size >= 2 && rows.last().size == 1 && rows[rows.size - 2].size >= 2) {
            val moved = rows[rows.size - 2].last()
            if (ps[moved].width + sp + ps[rows.last()[0]].width <= maxW) {
                rows[rows.size - 2].removeAt(rows[rows.size - 2].size - 1)
                rows.last().add(0, moved)
            }
        }
        fun rowW(r: List<Int>) = r.sumOf { ps[it].width } + sp * maxOf(r.size - 1, 0)
        fun rowH(r: List<Int>) = r.maxOfOrNull { ps[it].height } ?: 0
        val width = if (c.hasBoundedWidth) c.maxWidth else rows.maxOf { rowW(it) }
        val height = rows.sumOf { rowH(it) } + ls * maxOf(rows.size - 1, 0)
        layout(width, height) {
            var y = 0
            for (r in rows) {
                val h = rowH(r)
                var x = (width - rowW(r)) / 2
                for (i in r) { ps[i].place(x, y + h - ps[i].height); x += ps[i].width + sp }
                y += h + ls
            }
        }
    }
}

/** `Text(emoji).lineLimit(1).minimumScaleFactor(0.5)`. */
@Composable
private fun FitEmoji(s: String, size: Float) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
        val style: TextStyle = emoji(size)
        val w = measurer.measure(s, style).size.width.toFloat()
        val avail = constraints.maxWidth.toFloat()
        val scale = if (w > avail && avail > 0) maxOf(0.5f, avail / w) else 1f
        Text(s, style = emoji(size * scale), maxLines = 1)
    }
}
