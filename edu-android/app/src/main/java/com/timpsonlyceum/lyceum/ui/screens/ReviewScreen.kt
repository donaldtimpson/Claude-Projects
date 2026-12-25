package com.timpsonlyceum.lyceum.ui.screens

import com.timpsonlyceum.lyceum.ui.theme.iosShadow
import com.timpsonlyceum.lyceum.ui.theme.RAISED_SHADOW
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.model.DueCard
import com.timpsonlyceum.lyceum.model.ReviewDeckResponse
import com.timpsonlyceum.lyceum.model.ReviewGradeBody
import com.timpsonlyceum.lyceum.model.makeClientId
import com.timpsonlyceum.lyceum.net.Repository
import com.timpsonlyceum.lyceum.ui.components.*
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.display
import com.timpsonlyceum.lyceum.ui.theme.lyceumCard
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel

internal enum class ReviewPhase { Idle, Running, Done }

/**
 * The review tab's state, held on its navigation entry rather than in composition,
 * so a session survives leaving the tab and coming back (the entry's ViewModel is
 * kept while another tab is showing). iOS keeps the running view alive and hides
 * the tab bar; this does both (see [TabBarVisibility]).
 */
internal class ReviewViewModel : ViewModel() {
    private var userId: String? = null
    var deck by mutableStateOf<ReviewDeckResponse?>(null); private set
    var error by mutableStateOf<String?>(null); private set
    var loading by mutableStateOf(true); private set
    var phase by mutableStateOf(ReviewPhase.Idle); private set
    /** The cards of the running (or just finished) session, fixed when it starts. */
    var session by mutableStateOf<List<DueCard>>(emptyList()); private set
    /** The card the running session is on. */
    var index by mutableIntStateOf(0); private set
    var correct by mutableIntStateOf(0); private set

    /** The tab came on screen for [id]: a new student starts afresh; otherwise refresh quietly when idle. */
    fun appear(id: String) {
        if (id != userId) {
            userId = id
            deck = null; error = null; phase = ReviewPhase.Idle
            session = emptyList(); index = 0; correct = 0
            load()
        } else if (phase == ReviewPhase.Idle) {
            load()
        }
    }

    fun load() {
        viewModelScope.launch {
            loading = true
            runCatching { Repository.reviewDeck() }
                .onSuccess { deck = it; error = null }
                .onFailure { error = it.message ?: "Couldn't reach the server." }
            loading = false
        }
    }

    fun start() {
        session = deck?.cards.orEmpty()
        index = 0
        correct = 0
        phase = ReviewPhase.Running
    }

    /**
     * Each grade is posted as it happens (through the write queue), so a deck
     * abandoned halfway still counts what was done.
     */
    fun grade(i: Int, wasCorrect: Boolean) {
        val card = session.getOrNull(i) ?: return
        if (wasCorrect) correct++
        index = i + 1
        lastGrade = viewModelScope.launch { runCatching { Repository.gradeReview(ReviewGradeBody(card.id, wasCorrect, makeClientId())) } }
    }

    /** The last grade in flight: /review/finish waits for it, or a quick Continue could miss Clean Slate. */
    private var lastGrade: Job? = null

    fun finish(auth: AuthViewModel) {
        viewModelScope.launch {
            lastGrade?.join()
            runCatching { Repository.finishReview() } // celebrates any badge it unlocked
            auth.refresh()
        }
        phase = ReviewPhase.Done
    }

    /** ✕ End review, or Done: back to the deck, reloaded. */
    fun backToIdle() {
        phase = ReviewPhase.Idle
        load()
    }
}

/**
 * The daily spaced-repetition deck — iOS `ReviewView`.
 *
 * The one tab that can't be anonymous: the deck IS the student's own history of
 * missed questions, scheduled per person. Signed out it explains that rather than
 * just refusing, and offers the sign-in form.
 */
@Composable
fun ReviewScreen(auth: AuthViewModel, onSignIn: () -> Unit = {}) {
    val user by auth.user.collectAsState()
    val u = user
    if (u == null) {
        SignInGate(
            icon = com.timpsonlyceum.lyceum.ui.components.SfGlyphs.stack3dUp,
            title = "Daily Review",
            message = "Review builds a deck from the questions you've missed and brings each one back just before you'd forget it. That needs an account to remember what you've seen.",
            onSignIn = onSignIn,
            reason = "Review remembers what you've missed and schedules it for you.",
            auth = auth,
        )
        return
    }

    val vm: ReviewViewModel = viewModel()
    LaunchedEffect(u.id) { vm.appear(u.id) }
    // A session: the tabs out of the way, as iOS does.
    TabBarVisibility.HideWhile(vm.phase == ReviewPhase.Running)

    when (vm.phase) {
        ReviewPhase.Idle -> ReviewIdle(vm.deck, vm.deck?.cards.orEmpty(), vm.loading, vm.error, onReload = vm::load, onStart = vm::start)
        ReviewPhase.Running -> ReviewRunning(
            vm.session,
            startIndex = vm.index,
            onEnd = vm::backToIdle,
            onGrade = vm::grade,
            onFinished = { vm.finish(auth) },
        )
        ReviewPhase.Done -> ReviewDone(vm.correct, vm.session.size, vm::backToIdle)
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ReviewIdle(
    deck: ReviewDeckResponse?,
    cards: List<DueCard>,
    loading: Boolean,
    error: String?,
    onReload: () -> Unit,
    onStart: () -> Unit,
) {
    val due = deck?.dueCount ?: 0
    ChromeScreen("Daily Review", crest = true) {
        PullToRefreshBox(isRefreshing = loading && deck != null, onRefresh = onReload) {
            Column(Modifier.fillMaxSize().background(Theme.page).verticalScroll(rememberScrollState())) {
                Masthead(overlap = 40.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            GiltEyebrow("Daily Review")
                            when {
                                loading && deck == null -> CircularProgressIndicator(
                                    color = Leather.onLeather, strokeWidth = 2.dp,
                                    modifier = Modifier.padding(vertical = 22.dp).size(22.dp),
                                )
                                // The deck didn't load (offline): claim nothing about it;
                                // the card below says what happened.
                                deck == null -> Text(
                                    "Your deck",
                                    style = serif(22, FontWeight.SemiBold).copy(color = Leather.onLeather),
                                    modifier = Modifier.padding(vertical = 6.dp),
                                )
                                due > 0 -> {
                                    Text(
                                        "$due",
                                        style = ui(58, FontWeight.Bold).copy(brush = Gilt.diagonal, fontFeatureSettings = "tnum"),
                                    )
                                    Text(
                                        "card${if (due == 1) "" else "s"} due today",
                                        style = serif(19, FontWeight.SemiBold).copy(color = Leather.onLeather),
                                    )
                                }
                                else -> {
                                    com.timpsonlyceum.lyceum.ui.components.SfGlyphs.checkmarkSealFill.let {
                                        com.timpsonlyceum.lyceum.ui.components.GiltGlyph(it, com.timpsonlyceum.lyceum.ui.components.SfGlyphs.sized(it, 44f), Modifier.padding(vertical = 6.dp))
                                    }
                                    Text("All caught up", style = serif(22, FontWeight.SemiBold).copy(color = Leather.onLeather))
                                }
                            }
                        }
                        DeckArt()
                    }
                }

                Column(
                    Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (error != null && deck == null) {
                        Box(Modifier.pullUp(40.dp).padding(top = 40.dp).heightIn(min = 360.dp)) {
                            LoadFailed(title = "Couldn't load your review", onRetry = onReload)
                        }
                    } else if (!(loading && deck == null)) {
                        Column(
                            Modifier
                                .pullUp(40.dp)
                                .iosShadow(RAISED_SHADOW, blur = 14.dp, y = 6.dp)
                                .fillMaxWidth()
                                .lyceumCard(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (due > 0) {
                                Text(
                                    "Questions you've missed come back just before you'd forget them. Get one right and it waits longer; miss it and it starts over.",
                                    style = serif(16.5f).copy(color = Theme.inkSoft),
                                )
                                PrimaryButton("Start review", onClick = onStart)
                            } else {
                                Text(
                                    "No cards are due right now. Take a lecture quiz, and anything you miss will join your deck.",
                                    style = serif(16.5f).copy(color = Theme.inkSoft),
                                )
                            }
                        }
                        if (cards.isNotEmpty()) DeckContents(cards, due)
                    }
                }
            }
        }
    }
}

/** What's in today's deck, course by course: how many cards, from how many lectures. */
@Composable
private fun DeckContents(cards: List<DueCard>, due: Int) {
    val groups = cards.groupBy { courseName(it.source) }.toList().sortedByDescending { it.second.size }
    SectionTitle("In Today's Deck")
    Codex {
        groups.forEach { (course, list) ->
            row {
                val lectures = list.map { it.source }.toSet().size
                Column(Modifier.codexRow(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(course, style = serif(17, FontWeight.SemiBold), modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        Text("${list.size}", style = ui(16, FontWeight.SemiBold).copy(fontFeatureSettings = "tnum"))
                    }
                    GiltBar(list.size.toDouble() / maxOf(1, cards.size), height = 5.dp)
                    Text("From $lectures lecture${if (lectures == 1) "" else "s"}", style = ui(12.5f).copy(color = Theme.inkSoft))
                }
            }
        }
    }
    if (due > cards.size) {
        Text(
            "Today's session takes the first ${cards.size}. The rest come round next time.",
            style = ui(12.5f).copy(color = Theme.inkSoft),
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

/** Three index cards fanned on the masthead, a crimson "?" on the top one. */
@Composable
private fun DeckArt() {
    val rot = listOf(-11f, 5f, -2f)
    val dx = listOf(-14, 12, 0)
    val dy = listOf(4, 2, -2)
    Box(Modifier.size(width = 100.dp, height = 104.dp).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        for (i in 0 until 3) {
            val shape = RoundedCornerShape(9.dp)
            Box(
                Modifier
                    .offset(dx[i].dp, dy[i].dp)
                    .rotate(rot[i])
                    .size(width = 64.dp, height = 86.dp)
                    .iosShadow(Color(0x4D000000), blur = 4.dp, y = 2.dp, radius = 9.dp, fill = Color(0xFFFBF5E6))
                    .background(Color(0xFFFBF5E6), shape)
                    .padding(4.dp)
                    .border(0.75.dp, Color(0xFFB8860B).copy(alpha = 0.55f), RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (i == 2) Text("?", style = display(30).copy(color = Color(0xFF8A1F1F)))
            }
        }
    }
}

/**
 * A session: its own way out (✕ End review) and, as on iOS, no tab bar — each card
 * under its source, counted "1 of N" (ReviewView's runningView).
 */
@Composable
private fun ReviewRunning(
    cards: List<DueCard>,
    startIndex: Int,
    onEnd: () -> Unit,
    onGrade: (index: Int, correct: Boolean) -> Unit,
    onFinished: () -> Unit,
) {
    val items = remember(cards) { cards.map { QuizItem(it.id, it.prompt, it.options, it.correctIndex, it.explanation) } }
    ChromeScreen("Daily Review", leading = ChromeAction(ChromeGlyphs.xmark, "End review", onEnd), masthead = false) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Theme.page)
                .verticalScroll(rememberScrollState())
                .chromeTopPadding()
                .padding(16.dp),
        ) {
            QuizRunner(
                items = items,
                startIndex = startIndex,
                progressLabel = { i, n -> "${i + 1} of $n" },
                header = { i ->
                    Text(
                        cards[i].source,
                        style = ui(13).copy(color = Theme.inkSoft),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                onAnswered = { i, _, right -> onGrade(i, right) },
                onFinished = { _, _ -> onFinished() },
            )
        }
    }
}

@Composable
private fun ReviewDone(correct: Int, total: Int, onDone: () -> Unit) {
    val missed = total - correct
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(Unit) { haptics.performHapticFeedback(HapticFeedbackType.LongPress) }
    ChromeScreen("Daily Review", masthead = false) {
        Box(Modifier.fillMaxSize().background(Theme.page).chromeTopPadding(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.widthIn(max = 520.dp).padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Laurel(trailing = false, height = 69.dp)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$correct", style = ui(54, FontWeight.Bold).copy(brush = Gilt.diagonal, fontFeatureSettings = "tnum"))
                        Text("of $total", style = ui(15, FontWeight.SemiBold).copy(color = Theme.inkSoft))
                    }
                    Laurel(trailing = true, height = 69.dp)
                }
                Text("Review complete", style = serif(26, FontWeight.Bold))
                Text(
                    if (missed == 0) "Spotless. Every card cleared; they'll come back on a longer schedule."
                    else "$missed card${if (missed == 1) "" else "s"} reset to the start. You'll see ${if (missed == 1) "it" else "them"} again soon.",
                    style = serif(17).copy(color = Theme.inkSoft, textAlign = TextAlign.Center),
                )
                PrimaryButton("Done", Modifier.padding(top = 6.dp), onClick = onDone)
            }
        }
    }
}
