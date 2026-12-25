package com.timpsonlyceum.lyceum.ui.screens

import com.timpsonlyceum.lyceum.ui.theme.iosShadow
import com.timpsonlyceum.lyceum.ui.theme.RAISED_SHADOW
import com.timpsonlyceum.lyceum.ui.theme.captionScaled
import com.timpsonlyceum.lyceum.content.ContentStore
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.drills.DrillStore
import com.timpsonlyceum.lyceum.model.AssignmentItem
import com.timpsonlyceum.lyceum.model.ClassHub
import com.timpsonlyceum.lyceum.net.Repository
import com.timpsonlyceum.lyceum.ui.Routes
import com.timpsonlyceum.lyceum.ui.components.*
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.lyceumCard
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui
import kotlinx.coroutines.launch

/**
 * One class, as the web class hub shows it — iOS `ClassHubView`: the current grade
 * and how it's calculated, each instructor-defined category (e.g. Tests), homework
 * with open work first, and quiz/test bests. Everything comes from
 * GET me/classes/{id}, built from the same gradebook as the web page.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ClassHubScreen(
    sectionId: String,
    sectionName: String,
    auth: AuthViewModel,
    onBack: () -> Unit,
    navigate: (String) -> Unit,
) {
    // Recompose when new drill content lands (ContentStore).
    @Suppress("UNUSED_VARIABLE") val contentRevision = ContentStore.revision
    val user by auth.user.collectAsState()
    val scope = rememberCoroutineScope()
    // Opens on the last copy of this class (AccountCache), so returning from an
    // assignment shows it at once, at the same scroll, and refreshes quietly.
    var hub by remember { mutableStateOf(AccountCache.forUser(user?.id).classHubs[sectionId]) }
    var failed by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    // Hoisted above the loading branch so its saved position survives the push/pop.
    val scroll = rememberScrollState()

    suspend fun load() {
        runCatching { Repository.classHub(sectionId) }
            .onSuccess { hub = it; failed = false; AccountCache.classHubs[sectionId] = it }
            .onFailure { if (hub == null) failed = true }
    }
    LaunchedEffect(sectionId) { load() }

    ChromeScreen(hub?.sectionName ?: sectionName, onBack = onBack) {
        val h = hub
        when {
            h != null -> PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { scope.launch { refreshing = true; load(); refreshing = false } },
            ) {
                Column(Modifier.fillMaxSize().background(Theme.page).verticalScroll(scroll)) {
                    Masthead(overlap = 40.dp) { HubHeader(h) { navigate(Routes.course(h.courseId)) } }
                    Column(
                        Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Breakdown(h, Modifier.pullUp(40.dp))
                        h.customCategories.forEach { cat ->
                            SectionTitle(cat.name)
                            Codex {
                                cat.items.forEach { item ->
                                    row {
                                        Row(Modifier.codexRow(), verticalAlignment = Alignment.CenterVertically) {
                                            Text(item.name, style = serif(17), modifier = Modifier.weight(1f))
                                            Spacer(Modifier.width(8.dp))
                                            val score = item.score
                                            if (score != null) {
                                                Text(
                                                    "${fmt(score)}/${fmt(item.maxPoints)}",
                                                    style = ui(15, FontWeight.SemiBold).copy(
                                                        color = Theme.grade(if (item.maxPoints > 0) score / item.maxPoints * 100 else null),
                                                        fontFeatureSettings = "tnum",
                                                    ),
                                                )
                                            } else {
                                                Text("Not graded yet", style = ui(13).copy(color = Theme.inkSoft))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Homework(h, user?.id ?: "guest") { a ->
                            navigate(Routes.assignment(AssignmentPayload(a, h.courseId, h.courseTitle)))
                        }
                        Quizzes(h, navigate)
                    }
                }
            }
            failed -> Box(Modifier.chromeTopPadding()) {
                LoadFailed(title = "Couldn't load this class", onRetry = { scope.launch { load() } })
            }
            else -> LoadingLeather()
        }
    }
}

@Composable
private fun HubHeader(hub: ClassHub, onCourse: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            GiltEyebrow("Your class")
            Text(
                hub.sectionName,
                style = serif(25, FontWeight.Bold).copy(color = Leather.onLeather),
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Row(
                Modifier.clickable(onClick = onCourse),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(hub.courseTitle, style = ui(14, FontWeight.Medium).copy(color = Leather.giltText))
                Icon(
                    com.timpsonlyceum.lyceum.ui.components.SfGlyphs.chevronRight, contentDescription = null,
                    tint = Leather.giltText, modifier = Modifier.size(16.dp).wrapContentSize().size(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.sized(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.chevronRight, 11f)),
                )
            }
        }
        // iOS: Spacer(minLength: 8) with the HStack's 14 on each side of it.
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            GradeRing(hub.currentGrade, size = 82.dp, lineWidth = 7.dp, onLeather = true)
            Text(
                "CURRENT GRADE",
                style = ui(9.5f, FontWeight.SemiBold).copy(color = Leather.onLeatherSoft, letterSpacing = 0.8.sp).captionScaled(9.5f, caption2 = true),
            )
        }
    }
}

/** How the grade is made: each category's score as a bar, with its weight. */
@Composable
private fun Breakdown(hub: ClassHub, modifier: Modifier) {
    Column(
        modifier
            .iosShadow(RAISED_SHADOW, blur = 14.dp, y = 6.dp)
            .fillMaxWidth()
            .lyceumCard(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Eyebrow("How your grade is calculated", color = Theme.accentText)
        hub.breakdown.forEach { row ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(row.label, style = serif(17, FontWeight.SemiBold))
                    Text(
                        "${row.weight}%",
                        style = ui(12, FontWeight.Medium).copy(color = Theme.inkSoft, fontFeatureSettings = "tnum"),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Theme.tint)
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                            .semantics { contentDescription = "weight ${row.weight} percent" },
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (row.pct == null) "pending" else acctPct(row.pct),
                        style = ui(if (row.pct == null) 13 else 16, FontWeight.SemiBold).copy(
                            color = Theme.grade(row.pct), fontFeatureSettings = "tnum",
                        ),
                    )
                }
                ScoreBar(row.pct)
                Text(row.detail, style = ui(12).copy(color = Theme.inkSoft))
            }
        }
        Text(
            "Your grade is the weighted average of the categories with data so far. Pending categories don't count against you yet.",
            style = ui(12.5f).copy(color = Theme.inkSoft),
        )
    }
}

@Composable
private fun Homework(hub: ClassHub, userId: String, onOpen: (AssignmentItem) -> Unit) {
    SectionTitle("Homework")
    if (hub.assignments.isEmpty()) {
        EmptyNote("No homework assigned yet.")
        return
    }
    val isGraded: (AssignmentItem) -> Boolean = { !it.isLesson && it.status == AssignmentItem.Status.Graded }
    val split = hub.assignments.indexOfFirst(isGraded).let { if (it < 0) hub.assignments.size else it }
    val open = hub.assignments.subList(0, split)
    val graded = hub.assignments.subList(split, hub.assignments.size)
    if (open.isNotEmpty()) {
        Codex { open.forEach { a -> row { AssignmentRow(a, userId, compact = false) { onOpen(a) } } } }
    }
    if (graded.isNotEmpty()) {
        if (open.isNotEmpty()) Eyebrow("Graded", Modifier.padding(top = 6.dp))
        Codex { graded.forEach { a -> row { AssignmentRow(a, userId, compact = true) { onOpen(a) } } } }
    }
}

@Composable
private fun Quizzes(hub: ClassHub, navigate: (String) -> Unit) {
    if (hub.quizzes.isEmpty() && hub.courseTest == null) return
    SectionTitle(if (hub.courseTest != null) "Quizzes & Test" else "Quizzes")
    Text("Your best attempt counts. Retake any quiz to raise it.", style = ui(13).copy(color = Theme.inkSoft))
    Codex {
        hub.quizzes.forEach { q ->
            row { QuizRow(q.title, q.bestPct) { navigate(Routes.lecture(hub.courseId, q.videoId)) } }
        }
        hub.courseTest?.let { test ->
            row { QuizRow("Course Test", test.bestPct) { navigate(Routes.courseTest(hub.courseId, hub.courseTitle)) } }
        }
    }
}

@Composable
private fun QuizRow(title: String, pct: Double?, onClick: () -> Unit) {
    Row(Modifier.lyceumRow(onClick = onClick).codexRow(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = serif(16), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        if (pct != null) {
            Text(acctPct(pct), style = ui(15, FontWeight.SemiBold).copy(color = Theme.grade(pct), fontFeatureSettings = "tnum"))
        } else {
            Text("Not taken", style = ui(13).copy(color = Theme.inkSoft))
        }
        AcctChevron(16.dp)
    }
}

/**
 * One homework row: title, due date and points, and where it stands — iOS
 * `AssignmentRow`. Graded problem sets collapse to a compact row with the score.
 */
@Composable
internal fun AssignmentRow(assignment: AssignmentItem, userId: String, compact: Boolean, onClick: () -> Unit) {
    val aced = assignment.isLesson && assignment.lessonSlug?.let { DrillStore.isAced(userId, it) } == true
    val overdue = !assignment.isLesson && assignment.submission == null && assignment.dueAt?.let(::isPast) == true
    val detailLine = buildList {
        when {
            assignment.isLesson -> add("Grammar lesson · pass the 30-question run")
            assignment.dueAt?.let(::dueDisplay) != null -> {
                val due = dueDisplay(assignment.dueAt!!)
                add(if (overdue) "Was due $due" else "Due $due")
            }
            else -> add("No due date")
        }
        add("${assignment.points} pts")
    }.joinToString(" · ")

    Row(
        Modifier.lyceumRow(onClick = onClick).codexRow(),
        verticalAlignment = if (compact) Alignment.CenterVertically else Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                assignment.title,
                style = serif(17, if (compact) FontWeight.Normal else FontWeight.SemiBold),
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (!compact) {
                Text(detailLine, style = ui(13).copy(color = if (overdue) Theme.danger else Theme.inkSoft))
                val (status, color) = when {
                    assignment.isLesson ->
                        (if (aced) "✦ Aced · ${assignment.points}/${assignment.points}" else "Not yet aced") to
                            (if (aced) Theme.accentText else Theme.inkSoft)
                    assignment.status == AssignmentItem.Status.Graded -> "Graded" to Theme.ink
                    assignment.status == AssignmentItem.Status.Submitted -> "Submitted, awaiting a grade" to Theme.success
                    else -> (if (overdue) "Past due, not submitted" else "Not submitted") to (if (overdue) Theme.danger else Theme.inkSoft)
                }
                Text(status, style = ui(13, FontWeight.SemiBold).copy(color = color))
            }
        }
        val score = assignment.submission?.score
        if (compact && score != null) {
            Text("$score/${assignment.points}", style = ui(15, FontWeight.SemiBold).copy(fontFeatureSettings = "tnum"))
        }
        AcctChevron(16.dp)
    }
}

private fun fmt(v: Double): String = if (v == Math.rint(v)) v.toLong().toString() else String.format("%.1f", v)
