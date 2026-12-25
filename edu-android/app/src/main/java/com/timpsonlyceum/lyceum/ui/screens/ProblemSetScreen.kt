package com.timpsonlyceum.lyceum.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.graphics.vector.path
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.timpsonlyceum.lyceum.model.*
import com.timpsonlyceum.lyceum.net.Repository
import com.timpsonlyceum.lyceum.ui.Routes
import com.timpsonlyceum.lyceum.ui.components.*
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.lyceumCard
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * A problem set — iOS `ProblemSetView`: problems with their worked solutions
 * attached, matching the web page; each answer sits under the problem it answers,
 * collapsed until asked for. An enrolled student sees a Homework banner per class
 * that assigned it.
 *
 * The server does the pairing, so the split rules live in one place: "paired"
 * carries per-problem parts; otherwise the two halves didn't line up and arrive
 * as whole documents.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProblemSetScreen(
    courseId: String,
    problemSetId: String,
    /** Whose Homework banners to show; a change reloads the set. */
    userId: String? = null,
    /** The set's title as the row that opened it knew it — the bar shows it before load (iOS `route.title`). */
    routeTitle: String? = null,
    nav: NavHostController? = null,
    /** Opens a homework assignment; the account area owns that screen and its payload. */
    onHomework: ((ProblemSetHomework, ProblemSetDetail) -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val uri = LocalUriHandler.current

    var detail by remember(problemSetId) { mutableStateOf<ProblemSetDetail?>(null) }
    var failed by remember(problemSetId) { mutableStateOf(false) }
    var refreshing by remember(problemSetId) { mutableStateOf(false) }
    var tick by remember(problemSetId) { mutableIntStateOf(0) }
    var revealAll by remember(problemSetId) { mutableStateOf(false) }
    var showBlockSolutions by remember(problemSetId) { mutableStateOf(false) }
    var generatingPDF by remember(problemSetId) { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val webHost = rememberWebScrollHost(scroll)
    val pull = rememberPullToRefreshState()
    val chromeInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + ChromeBarHeight

    suspend fun load() {
        runCatching { Repository.problemSet(courseId, problemSetId) }
            .onSuccess { detail = it.problemSet; failed = false }
            .onFailure { if (detail == null) failed = true }
    }
    // Reloads when the account changes, as iOS's `.task(id: auth.user?.id)`: the
    // Homework banners are per student.
    LaunchedEffect(problemSetId, userId, tick) { load() }

    val d = detail
    ChromeScreen(
        // Before load the bar carries the title the row knew, then the set's own —
        // always shown, as iOS's `.leatherBar(detail?.title ?? route.title)`.
        title = d?.title ?: routeTitle.orEmpty(),
        onBack = nav?.let { { it.popBackStack(); Unit } },
        masthead = false,
        actions = if (d != null) listOf(
            // While the PDF is made the button spins and does nothing, as iOS's disabled ProgressView.
            if (generatingPDF) ChromeAction(spinnerGlyph(), "Preparing PDF") {}
            else ChromeAction(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.squareAndArrowUp, "Share problem set as PDF") {
                run {
                    generatingPDF = true
                    NotesPrint.export(context, printableMarkdown(d), d.title) { generatingPDF = false }
                }
            },
        ) else emptyList(),
    ) {
        when {
            d != null -> PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { scope.launch { refreshing = true; load(); refreshing = false } },
                state = pull,
                // Below the chrome bar, as on the catalog, so the bar doesn't hide it.
                indicator = {
                    PullToRefreshDefaults.Indicator(
                        state = pull, isRefreshing = refreshing,
                        containerColor = Theme.card, color = Theme.link,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = chromeInset),
                    )
                },
                modifier = Modifier.fillMaxSize().background(Theme.page),
            ) {
                CompositionLocalProvider(LocalWebScrollHost provides webHost) { Column(
                    Modifier
                        .fillMaxSize()
                        .webScrollViewport(webHost)
                        .verticalScroll(scroll)
                        .chromeTopPadding()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Header
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                d.title,
                                style = serif(24, FontWeight.Bold).copy(color = Theme.ink, lineHeight = 30.sp),
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (d.isTest == true) Pill("Test")
                        }
                        if (d.points > 0 || d.extraCreditPoints > 0) {
                            var s = "${d.points} points"
                            if (d.extraCreditPoints > 0) s += " · ${d.extraCreditPoints} extra credit"
                            Text(s, style = ui(14).copy(color = Theme.inkSoft))
                        }
                        // A set follows a chapter, so it usually covers several lectures.
                        val lectures = d.lectures.orEmpty()
                        if (lectures.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Eyebrow("Covers", modifier = Modifier.padding(top = 7.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    lectures.forEach { lecture ->
                                        Text(
                                            lecture.label ?: lecture.title,
                                            style = ui(13, FontWeight.Medium).copy(color = Theme.ink),
                                            modifier = Modifier
                                                .lyceumPress(50.dp) { nav?.navigate(Routes.lecture(courseId, lecture.id)) }
                                                .clip(CircleShape)
                                                .background(Theme.field)
                                                .border(0.5.dp, Theme.line, CircleShape)   // iOS strokes 1 then clips
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                                .semantics { contentDescription = lecture.title },
                                        )
                                    }
                                }
                            }
                        }
                        d.attachmentUrl?.let { url ->
                            Row(
                                Modifier.lyceumPress(8.dp) { runCatching { uri.openUri(url) } },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                com.timpsonlyceum.lyceum.ui.components.SfIcon(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.paperclip, 15f, Theme.link)
                                Text("Open attachment", style = ui(15, FontWeight.SemiBold).copy(color = Theme.link))
                            }
                        }
                    }

                    d.homework.orEmpty().forEach { hw ->
                        HomeworkBanner(hw) { onHomework?.invoke(hw, d) }
                    }

                    val parts = d.content.parts
                    if (d.content.isPaired && parts != null) {
                        if (d.solutionsAvailable && parts.any { it.solution != null }) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    if (revealAll) "▾ Hide all solutions" else "▸ Reveal all solutions",
                                    style = ui(15, FontWeight.SemiBold).copy(color = Theme.link),
                                    modifier = Modifier.lyceumPress(6.dp) { revealAll = !revealAll },
                                )
                                // A fixed measure, so the caption breaks after "for" in both
                                // states and on every phone width (iOS sets the same 150).
                                Text(
                                    "Worked solutions for every problem.",
                                    style = ui(13).copy(color = Theme.inkSoft),
                                    modifier = Modifier.widthIn(max = 150.dp),
                                )
                            }
                        }
                        ProblemSetWebView(parts, d.content.problemsPreamble, revealAll)
                    } else {
                        // The two halves didn't line up server-side, so problems and
                        // solutions arrive as whole documents.
                        val body = d.content.body
                        if (!body.isNullOrEmpty()) {
                            MathWebView(body, Modifier.lyceumCard())
                        } else {
                            EmptyNote("See the attachment above for the problems.")
                        }
                        d.content.solution?.let { solution ->
                            Text(
                                if (showBlockSolutions) "▾ Hide solutions" else "▸ Show solutions",
                                style = ui(15, FontWeight.SemiBold).copy(color = Theme.link),
                                modifier = Modifier.lyceumPress(6.dp) { showBlockSolutions = !showBlockSolutions },
                            )
                            if (showBlockSolutions) {
                                val gold = Theme.ornament
                                MathWebView(
                                    solution,
                                    Modifier
                                        .drawBehind { drawRect(gold, size = Size(3.dp.toPx(), size.height)) }
                                        .padding(start = 14.dp),
                                )
                            }
                        }
                    }
                } }
            }

            failed -> LoadFailed(
                title = "Couldn't load this problem set",
                modifier = Modifier.chromeTopPadding(),
                onRetry = { failed = false; tick++ },
            )

            else -> LoadingScreen()
        }
    }
}

/**
 * A spinning arc for a bar button — the bar's actions take a glyph, so the
 * progress indicator is drawn as one, re-rotated each step.
 */
@Composable
private fun spinnerGlyph(): ImageVector {
    val t = rememberInfiniteTransition(label = "spinner")
    val turn by t.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "turn")
    val step = (turn / 12f).toInt() * 12f
    return remember(step) {
        ImageVector.Builder("spinner", 24.dp, 24.dp, 24f, 24f).apply {
            group(rotate = step, pivotX = 12f, pivotY = 12f) {
                addPath(
                    pathData = PathParser().parsePathString("M12,3 A9,9 0 1,1 3,12").toNodes(),
                    stroke = SolidColor(Color.Black), strokeLineWidth = 2.5f, strokeLineCap = StrokeCap.Round,
                )
            }
        }.build()
    }
}

/** Flatten the set back to one Markdown document for the printable page. */
private fun printableMarkdown(d: ProblemSetDetail): String {
    val parts = d.content.parts
    return if (d.content.isPaired && parts != null) buildString {
        d.content.problemsPreamble?.takeIf { it.isNotEmpty() }?.let { append(it).append("\n\n") }
        parts.forEach { part ->
            append(part.problem).append("\n\n")
            part.solution?.let { append("**Solution.** ").append(it).append("\n\n") }
        }
    } else buildString {
        append(d.content.body.orEmpty())
        d.content.solution?.let { append("\n\n## Solutions\n\n").append(it) }
    }
}

/**
 * "Homework" banner for an enrolled student: which class assigned it, when it's
 * due, where they stand, and the way to turn it in.
 */
@Composable
private fun HomeworkBanner(homework: ProblemSetHomework, onClick: () -> Unit) {
    val (statusText, statusColor) = homeworkStatus(homework)
    val gold = Theme.ornament
    Row(
        Modifier
            .fillMaxWidth()
            .lyceumPress(12.dp, onClick = onClick)
            .drawWithContent {
                drawContent()
                // The gold edge on the card's leading side, drawn over the card and not clipped
                // by its rounded corners — iOS overlays a 4 pt UnevenRoundedRectangle (leading
                // radii 12, which SwiftUI clamps to half the strip's width) the card's full height.
                val w = 4.dp.toPx(); val r = w / 2
                drawPath(
                    androidx.compose.ui.graphics.Path().apply {
                        addRoundRect(
                            androidx.compose.ui.geometry.RoundRect(
                                0f, 0f, w, size.height,
                                topLeftCornerRadius = CornerRadius(r), bottomLeftCornerRadius = CornerRadius(r),
                            ),
                        )
                    },
                    gold,
                )
            }
            .lyceumCard(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Eyebrow("Homework", color = Theme.accentText)
            var sub = "Assigned in ${homework.sectionName}"
            // A no-break space keeps "· due" together, so a wrap always falls before the dot (as on iOS).
            homework.dueAt?.let { sub += " ·\u00A0due ${formatDueDate(it)}" }
            Text(sub, style = ui(14).copy(color = Theme.inkSoft))
            Text(statusText, style = ui(14, FontWeight.SemiBold).copy(color = statusColor))
        }
        Text(if (homework.submission == null) "Turn it in" else "View", style = ui(15, FontWeight.SemiBold).copy(color = Theme.link))
        com.timpsonlyceum.lyceum.ui.components.SfIcon(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.chevronRight, 13f, Theme.link, Modifier.size(18.dp).wrapContentSize())
    }
}

@Composable
private fun homeworkStatus(hw: ProblemSetHomework): Pair<String, Color> {
    val sub = hw.submission
    if (sub != null) {
        sub.score?.let { return "Graded: $it/${hw.points}" to Theme.ink }
        return "Submitted, awaiting a grade" to Theme.success
    }
    val due = hw.dueAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
    if (due != null && due.isBefore(Instant.now())) return "Past due, not submitted" to Theme.danger
    return "Not submitted yet" to Theme.inkSoft
}

/** "Dec 12, 2026 at 3:00 PM" — iOS `formatDate(_, time: true)` (abbreviated date, short time). */
private fun formatDueDate(iso: String): String = runCatching {
    DateTimeFormatter.ofPattern("MMM d, yyyy 'at' h:mm a", java.util.Locale.US)
        .format(Instant.parse(iso).atZone(ZoneId.systemDefault()))
}.getOrDefault("")
