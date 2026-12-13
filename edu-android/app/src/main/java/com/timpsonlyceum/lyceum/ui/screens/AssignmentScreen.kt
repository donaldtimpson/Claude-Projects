package com.timpsonlyceum.lyceum.ui.screens

import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.LaunchedEffect
import com.timpsonlyceum.lyceum.content.ContentStore
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.drills.DrillEngine
import com.timpsonlyceum.lyceum.drills.DrillStore
import com.timpsonlyceum.lyceum.model.AssignmentItem
import com.timpsonlyceum.lyceum.net.Repository
import com.timpsonlyceum.lyceum.ui.Routes
import com.timpsonlyceum.lyceum.ui.components.*
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.lyceumCard
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui
import kotlinx.coroutines.launch

/**
 * What [Routes.assignment] carries: the whole assignment, so the screen renders at
 * once, plus its course — iOS `AssignmentRoute`.
 */
data class AssignmentPayload(
    val assignment: AssignmentItem,
    val courseId: String,
    val courseTitle: String,
)

/**
 * One assignment in full — iOS `AssignmentDetailView`: what it is, a link through to
 * the problem set (or the lesson drill), and for a problem set a URL submit form with
 * validation, a submit action, loading/error states, and the returned score +
 * feedback once the instructor grades it.
 */
@Composable
fun AssignmentScreen(
    payload: AssignmentPayload,
    auth: AuthViewModel,
    onBack: () -> Unit,
    navigate: (String) -> Unit,
) {
    // Recompose when new drill content lands (ContentStore).
    @Suppress("UNUSED_VARIABLE") val contentRevision = ContentStore.revision
    var assignment by remember { mutableStateOf(payload.assignment) }
    var activeDrill by remember { mutableStateOf<String?>(null) }
    val scroll = rememberScrollState()
    var headerBottom by remember { mutableIntStateOf(Int.MAX_VALUE) }

    // A lesson-drill homework runs full screen, as it does from the drills hub.
    activeDrill?.let { slug ->
        DrillCover(slug, auth, onDismiss = { activeDrill = null })
    }

    // The title moves into the bar once the header has scrolled under it.
    ChromeScreen(if (scroll.value > headerBottom) assignment.title else "", onBack = onBack, masthead = false) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Theme.page)
                .verticalScroll(scroll)
                .chromeTopPadding()
                .imePadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                Modifier.onGloballyPositioned { headerBottom = it.size.height },
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(assignment.title, style = serif(24, FontWeight.Bold))
                Text(payload.courseTitle, style = ui(14).copy(color = Theme.inkSoft))
                Text(metaLine(assignment), style = ui(14).copy(color = Theme.inkSoft))
            }
            if (assignment.isLesson) {
                LessonBody(assignment, auth) { activeDrill = it }
            } else {
                ProblemSetBody(assignment, navigate) { assignment = it }
            }
        }
    }
}

private fun metaLine(a: AssignmentItem): String = buildList {
    when {
        a.isLesson -> add("Grammar lesson")
        a.dueAt?.let(::dueDisplay) != null -> add("Due ${dueDisplay(a.dueAt!!)}")
        else -> add("No due date")
    }
    add("${a.points} points")
}.joinToString(" · ")

// MARK: - Lesson-drill assignment (auto-graded, no URL submission)

@Composable
private fun LessonBody(assignment: AssignmentItem, auth: AuthViewModel, onStart: (String) -> Unit) {
    val user by auth.user.collectAsState()
    val aced = assignment.lessonSlug?.let { DrillStore.isAced(user?.id ?: "guest", it) } == true
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Pass the 30-question homework run without a miss to earn full credit. The ✦ is your record.",
            style = serif(17),
        )
        Row(Modifier.fillMaxWidth().lyceumCard(), verticalAlignment = Alignment.CenterVertically) {
            Eyebrow("Status")
            Spacer(Modifier.weight(1f))
            if (aced) {
                Text(
                    "✦ Aced · ${assignment.points}/${assignment.points}",
                    style = ui(15, FontWeight.SemiBold).copy(color = Theme.accentText),
                )
            } else {
                Text("Not yet aced", style = ui(15).copy(color = Theme.inkSoft))
            }
        }
        val slug = assignment.lessonSlug
        if (slug != null && DrillEngine.drill(slug) != null) {
            PrimaryButton(if (aced) "Practice again" else "Do the homework drill") { onStart(slug) }
        } else {
            // The lesson may simply be newer than this device's content: check now (once).
            val appContext = LocalContext.current.applicationContext
            LaunchedEffect(slug) { ContentStore.refreshInBackground(appContext, force = true) }
            Text(
                "This lesson hasn't downloaded yet. Connect to the internet and reopen the app.",
                style = serif(16).copy(color = Theme.inkSoft),
            )
        }
    }
}

// MARK: - Problem-set assignment (URL submission, instructor-scored)

@Composable
private fun ProblemSetBody(
    assignment: AssignmentItem,
    navigate: (String) -> Unit,
    onUpdated: (AssignmentItem) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Link through to the problems (and their worked solutions, when public).
        val courseId = assignment.courseId
        val psId = assignment.problemSetId
        if (courseId != null && psId != null) {
            Codex {
                row {
                    Box(Modifier.lyceumRow { navigate(Routes.problemSet(courseId, psId)) }) {
                        AccountLinkRow(
                            Icons.Filled.Description, "View the problem set",
                            subtitle = if (assignment.solutionsAvailable == true) "Problems with worked solutions" else "Problems",
                        )
                    }
                }
            }
        }
        GradeSection(assignment)
        SubmitSection(assignment, onUpdated)
    }
}

/** The instructor's score + feedback once graded. Absent until then. */
@Composable
private fun GradeSection(assignment: AssignmentItem) {
    val sub = assignment.submission
    if (assignment.status != AssignmentItem.Status.Graded || sub == null) return
    Column(Modifier.fillMaxWidth().lyceumCard(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Eyebrow("Your grade")
            Spacer(Modifier.weight(1f))
            Text(
                "${sub.score ?: 0}/${assignment.points}",
                style = ui(24, FontWeight.Bold).copy(fontFeatureSettings = "tnum"),
            )
        }
        val feedback = sub.feedback
        if (!feedback.isNullOrEmpty()) {
            Text(
                feedback,
                style = serif(16),
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind { drawRect(Theme.ornament, size = Size(3.dp.toPx(), size.height)) }
                    .padding(start = 12.dp),
            )
        }
    }
}

@Composable
private fun SubmitSection(assignment: AssignmentItem, onUpdated: (AssignmentItem) -> Unit) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    var urlText by remember { mutableStateOf(assignment.submission?.url ?: "") }
    var submitting by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }
    var justSubmitted by remember { mutableStateOf(false) }
    // Matches the server's guard: a link starting with http(s)://.
    val isValidUrl = Regex("^https?://", RegexOption.IGNORE_CASE).containsMatchIn(urlText.trim())

    Column(Modifier.fillMaxWidth().lyceumCard(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Eyebrow(if (assignment.submission == null) "Turn in your work" else "Update your submission")
        Text(
            "Paste a link to your solution (a Google Doc, a PDF, a photo album).",
            style = serif(16).copy(color = Theme.inkSoft),
        )
        AcctTextField(
            value = urlText,
            onValueChange = { urlText = it },
            placeholder = "https://…",
            fill = Theme.field,
            radius = 10.dp,
            borderWidth = 1.dp,
            textStyle = ui(16),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                autoCorrectEnabled = false,
                capitalization = KeyboardCapitalization.None,
            ),
            contentDescription = "Link to your solution",
        )
        submitError?.let { Text(it, style = ui(14).copy(color = Theme.danger)) }
        if (justSubmitted) {
            Text("Submitted. Your teacher can see your link now.", style = ui(14).copy(color = Theme.success))
        }
        PrimaryButton(
            if (assignment.submission == null) "Submit" else "Resubmit",
            enabled = isValidUrl,
            loading = submitting,
        ) {
            val trimmed = urlText.trim()
            if (!isValidUrl) {
                submitError = "Paste a link starting with http:// or https:// to your solution."
                return@PrimaryButton
            }
            submitting = true
            submitError = null
            justSubmitted = false
            scope.launch {
                runCatching { Repository.submitAssignment(assignment.id, trimmed) }
                    .onSuccess { res ->
                        onUpdated(assignment.copy(submission = res.submission))
                        urlText = res.submission.url ?: trimmed
                        justSubmitted = true
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    .onFailure { submitError = it.message ?: "Couldn't submit. Try again." }
                submitting = false
            }
        }
        val at = assignment.submission?.submittedAt?.let(::dueDisplay)
        if (at != null) {
            Text("Last submitted $at.", style = ui(13).copy(color = Theme.inkSoft))
        }
    }
}
