package com.timpsonlyceum.lyceum.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.model.*
import com.timpsonlyceum.lyceum.net.Repository
import com.timpsonlyceum.lyceum.ui.components.*
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.display
import com.timpsonlyceum.lyceum.ui.theme.serif
import kotlinx.coroutines.launch

/** The course test: the whole course's published questions in one run. */
@Composable
fun CourseTestScreen(
    courseId: String,
    title: String,
    auth: AuthViewModel,
    onSignIn: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val user by auth.user.collectAsState()
    val signedIn = user != null

    var questions by remember(courseId) { mutableStateOf<List<QuizQuestion>>(emptyList()) }
    var loading by remember(courseId) { mutableStateOf(true) }
    var error by remember(courseId) { mutableStateOf<String?>(null) }
    var running by remember(courseId) { mutableStateOf(false) }
    var score by remember(courseId) { mutableStateOf<Pair<Int, Int>?>(null) }

    LaunchedEffect(courseId) {
        loading = true
        runCatching { Repository.courseTest(courseId) }
            .onSuccess { questions = it.questions; error = null }
            .onFailure { error = it.message ?: "Couldn't reach the server." }
        loading = false
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Theme.parchment)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Course Test", style = display(22).copy(color = Theme.crimson))
        Text(title, style = serif(15).copy(color = Theme.inkSoft))

        when {
            loading -> LoadingScreen()
            questions.isEmpty() -> ErrorScreen("No test yet", error ?: "This course has no published test.")

            score != null -> ScoreCard(
                score = score!!.first,
                total = score!!.second,
                signedIn = signedIn,
                savedMessage = "Saved. Your best attempt counts toward your standing.",
                signedOutMessage = "This result isn't saved. An account keeps your best attempt and counts it toward your standing.",
                onRetake = { score = null; running = true },
                onSignIn = onSignIn,
            )

            running -> QuizRunner(
                items = questions.map { QuizItem(it.id, it.prompt, it.options, it.correctIndex, it.explanation) },
            ) { s, answers ->
                score = s to questions.size
                running = false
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
                        auth.refresh()
                    }
                }
            }

            else -> LyceumCard {
                Text(
                    "${questions.size} questions covering the whole course. " +
                        "70% is the pass mark the standing engine uses.",
                    style = serif(15).copy(color = Theme.ink),
                )
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Start the test", Modifier.fillMaxWidth()) { running = true }
            }
        }
    }
}
