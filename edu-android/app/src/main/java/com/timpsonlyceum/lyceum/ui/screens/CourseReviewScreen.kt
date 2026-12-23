package com.timpsonlyceum.lyceum.ui.screens

import com.timpsonlyceum.lyceum.drills.drillShuffled
import com.timpsonlyceum.lyceum.drills.DrillRandom
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.SportsScore
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material3.Icon
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.model.ReviewQuestion
import com.timpsonlyceum.lyceum.net.Repository
import com.timpsonlyceum.lyceum.ui.Celebrations
import com.timpsonlyceum.lyceum.ui.components.*
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui
import kotlinx.coroutines.launch

private enum class CourseReviewPhase { Intro, Playing, Cleared }

/** A miss comes back this many questions later. */
private const val REINSERT = 3

/**
 * Course review — iOS `CourseReviewView`, the web /courses/[id]/review. Every
 * published question in the course (each lecture's quiz, then the test),
 * shuffled. A miss comes back three questions later until it's answered right;
 * the round is cleared when every question is mastered. Endless mode keeps
 * cycling.
 */
@Composable
fun CourseReviewScreen(
    courseId: String,
    title: String,
    auth: AuthViewModel,
    onSignIn: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val user by auth.user.collectAsState()
    val signedIn = user != null

    var pool by remember(courseId) { mutableStateOf<List<ReviewQuestion>>(emptyList()) }
    var loading by remember(courseId) { mutableStateOf(true) }
    var failed by remember(courseId) { mutableStateOf(false) }
    var tick by remember(courseId) { mutableIntStateOf(0) }

    var phase by remember(courseId) { mutableStateOf(CourseReviewPhase.Intro) }
    var endless by remember(courseId) { mutableStateOf(false) }
    var queue by remember(courseId) { mutableStateOf<List<Int>>(emptyList()) }
    var mastered by remember(courseId) { mutableStateOf<Set<Int>>(emptySet()) }
    var answers by remember(courseId) { mutableIntStateOf(0) }
    var stumbles by remember(courseId) { mutableIntStateOf(0) }
    var streak by remember(courseId) { mutableIntStateOf(0) }
    var reported by remember(courseId) { mutableStateOf(false) }
    var cardId by remember(courseId) { mutableIntStateOf(0) }

    LaunchedEffect(courseId, tick) {
        loading = true
        runCatching { Repository.courseReviewPool(courseId) }
            .onSuccess { pool = it.questions; failed = false }
            .onFailure { failed = true }
        loading = false
    }

    fun start(isEndless: Boolean) {
        endless = isEndless
        DrillRandom.beginSession()
        queue = pool.indices.drillShuffled()
        mastered = emptySet()
        answers = 0
        stumbles = 0
        streak = 0
        cardId++
        phase = CourseReviewPhase.Playing
    }

    fun reportCleared() {
        if (!signedIn || reported) return
        reported = true
        val perfect = stumbles == 0
        scope.launch {
            runCatching { Repository.reviewCleared(courseId, perfect) }
                .onSuccess { Celebrations.celebrate(it.badges) }
        }
    }

    fun advance(correct: Boolean) {
        val i = queue.firstOrNull() ?: return
        answers++
        val rest = queue.drop(1).toMutableList()
        if (correct) {
            streak++
            mastered = mastered + i
        } else {
            streak = 0
            stumbles++
            mastered = mastered - i
            rest.add(minOf(REINSERT, rest.size), i)
        }
        if (rest.isEmpty()) {
            if (endless) {
                rest.addAll(pool.indices.drillShuffled())
            } else {
                reportCleared()
                phase = CourseReviewPhase.Cleared
            }
        }
        queue = rest
        cardId++
    }

    ChromeScreen(
        title = "Course Review",
        onBack = onBack,
        masthead = false,
        actions = if (phase == CourseReviewPhase.Playing && pool.isNotEmpty()) {
            listOf(ChromeAction(Icons.Filled.SportsScore, "End") { phase = CourseReviewPhase.Intro })
        } else emptyList(),
    ) {
        when {
            loading -> LoadingScreen()
            failed -> LoadFailed(
                title = "Couldn't load the review",
                modifier = Modifier.chromeTopPadding(),
                onRetry = { tick++ },
            )
            pool.isEmpty() -> Column(
                Modifier.fillMaxSize().background(Theme.page).chromeTopPadding().padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Outlined.Layers, contentDescription = null, tint = Theme.inkSoft, modifier = Modifier.size(40.dp))
                Spacer(Modifier.height(12.dp))
                Text("Nothing to review yet", style = serif(20, FontWeight.SemiBold).copy(color = Theme.ink, textAlign = TextAlign.Center))
                Spacer(Modifier.height(6.dp))
                Text(
                    "This course has no published questions yet.",
                    style = serif(16).copy(color = Theme.inkSoft, textAlign = TextAlign.Center),
                )
            }
            else -> Column(
                Modifier
                    .fillMaxSize()
                    .background(Theme.page)
                    .verticalScroll(rememberScrollState())
                    .chromeTopPadding()
                    .padding(16.dp),
            ) {
                when (phase) {
                    CourseReviewPhase.Intro -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(title, style = serif(24, FontWeight.Bold).copy(color = Theme.ink, lineHeight = 30.sp))
                        val plusTest = if (pool.any { it.source == "Course Test" }) " plus the course test" else ""
                        Text(
                            "All ${pool.size} questions from this course (every lecture quiz$plusTest) in a shuffled deck. Miss one and it comes back a few questions later until you get it right. Clear the deck when you've mastered them all.",
                            style = serif(17).copy(color = Theme.inkSoft),
                        )
                        PrimaryButton("Start review") { start(false) }
                        SecondaryButton("Endless mode", icon = Icons.Filled.AllInclusive) { start(true) }
                    }

                    CourseReviewPhase.Playing -> queue.firstOrNull()?.let { i ->
                        val q = pool[i]
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                if (endless) "∞ Endless · streak $streak"
                                else "${mastered.size} / ${pool.size} mastered · ${pool.size - mastered.size} to review",
                                style = ui(14, FontWeight.Medium).copy(color = Theme.inkSoft, fontFeatureSettings = "tnum"),
                            )
                            Text(q.source, style = ui(13).copy(color = Theme.inkSoft), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            key(cardId) {
                                MCQCard(
                                    prompt = q.prompt,
                                    options = q.options,
                                    correctIndex = q.correctIndex,
                                    explanation = q.explanation,
                                    progress = "",
                                    progressFraction = if (endless) null else mastered.size.toFloat() / pool.size,
                                ) { _, correct -> advance(correct) }
                            }
                        }
                    }

                    CourseReviewPhase.Cleared -> Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text("Deck cleared", style = serif(26, FontWeight.Bold).copy(color = Theme.ink))
                        Text("$answers answers", style = ui(16).copy(color = Theme.inkSoft))
                        Text(
                            if (stumbles == 0) "✦ Flawless. Every question right the first time."
                            else "$stumbles stumble${if (stumbles == 1) "" else "s"} along the way, and every one mastered.",
                            style = serif(18).copy(
                                color = if (stumbles == 0) Theme.accentText else Theme.ink,
                                textAlign = TextAlign.Center,
                            ),
                        )
                        if (!signedIn) {
                            SignInLink(
                                message = "Sign in and clearing a course review counts toward your achievements.",
                                onSignIn = onSignIn,
                            )
                        }
                        PrimaryButton("Review again") { start(false) }
                        SecondaryButton("Endless mode", icon = Icons.Filled.AllInclusive) {
                            endless = true
                            DrillRandom.beginSession()
                            queue = pool.indices.drillShuffled()
                            cardId++
                            phase = CourseReviewPhase.Playing
                        }
                    }
                }
            }
        }
    }
}
