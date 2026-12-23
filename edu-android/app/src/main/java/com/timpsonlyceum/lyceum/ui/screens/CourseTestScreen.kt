package com.timpsonlyceum.lyceum.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.model.*
import com.timpsonlyceum.lyceum.net.Repository
import com.timpsonlyceum.lyceum.ui.components.*
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui
import kotlinx.coroutines.launch

/**
 * The course test — iOS `CourseTestView`: the whole-course exam the web offers at
 * /courses/[id]/test. Deliberately the same runner as a lecture quiz, so a test
 * question behaves exactly like a quiz question; the only differences are the
 * question set and that the attempt is recorded against the course.
 */
@Composable
fun CourseTestScreen(
    courseId: String,
    title: String,
    auth: AuthViewModel,
    onSignIn: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val user by auth.user.collectAsState()
    val signedIn = user != null

    var questions by remember(courseId) { mutableStateOf<List<QuizQuestion>>(emptyList()) }
    var loading by remember(courseId) { mutableStateOf(true) }
    var error by remember(courseId) { mutableStateOf<String?>(null) }
    var running by remember(courseId) { mutableStateOf(false) }
    var score by remember(courseId) { mutableStateOf<Pair<Int, Int>?>(null) }
    var tick by remember(courseId) { mutableIntStateOf(0) }

    LaunchedEffect(courseId, tick) {
        loading = true
        runCatching { Repository.courseTest(courseId) }
            .onSuccess { questions = it.questions; error = null }
            .onFailure { error = it.message ?: "Couldn't reach the server." }
        loading = false
    }

    ChromeScreen(title = "Course Test", onBack = onBack, masthead = false) {
        when {
            loading -> LoadingScreen()
            error != null -> LoadFailed(
                title = "Couldn't load",
                message = error ?: "",
                modifier = Modifier.chromeTopPadding(),
                onRetry = { tick++ },
            )
            else -> Column(
                Modifier
                    .fillMaxSize()
                    .background(Theme.page)
                    .verticalScroll(rememberScrollState())
                    .chromeTopPadding()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (running) {
                    QuizRunner(
                        items = questions.map { QuizItem(it.id, it.prompt, it.options, it.correctIndex, it.explanation) },
                    ) { s, answers ->
                        score = s to questions.size
                        running = false
                        // Signed out the test still runs; there's just nothing to attribute it to.
                        if (signedIn) {
                            scope.launch {
                                runCatching {
                                    Repository.recordQuizAttempt(
                                        QuizAttemptBody(
                                            videoId = null,
                                            courseId = courseId,
                                            score = s,
                                            total = questions.size,
                                            answers = answers,
                                            clientId = makeClientId(),
                                        )
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        title,
                        style = serif(24, FontWeight.Bold).copy(color = Theme.ink, textAlign = TextAlign.Center, lineHeight = 30.sp),
                    )
                    val sc = score
                    if (sc != null) {
                        val (s, t) = sc
                        Text("$s / $t", style = ui(40, FontWeight.Bold).copy(color = Theme.ink, fontFeatureSettings = "tnum"))
                        val pct = if (t > 0) Math.round(s * 100.0 / t).toInt() else 0
                        // 70% is the pass mark the standing engine uses to count a course as passed.
                        Text(
                            if (pct >= 70) "$pct% — passed" else "$pct%",
                            style = serif(16).copy(color = if (pct >= 70) Theme.success else Theme.inkSoft),
                        )
                        if (!signedIn) {
                            SignInLink(
                                message = "This result isn't saved. An account keeps your best attempt and counts it toward your standing.",
                                onSignIn = onSignIn,
                            )
                        }
                        SecondaryButton("Retake the test") { running = true }
                    } else {
                        Text(
                            "${questions.size} questions covering the whole course. Your best attempt is the one that counts, so there's no penalty for trying it early.",
                            style = serif(15).copy(color = Theme.inkSoft, textAlign = TextAlign.Center),
                        )
                        PrimaryButton("Start the test") { running = true }
                    }
                }
            }
        }
    }
}
