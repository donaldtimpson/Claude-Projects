package com.timpsonlyceum.lyceum.ui.screens

import com.timpsonlyceum.lyceum.ui.theme.captionScaled
import androidx.compose.runtime.LaunchedEffect
import com.timpsonlyceum.lyceum.content.ContentStore
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.layout.layout
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.drills.DrillEngine
import com.timpsonlyceum.lyceum.drills.DrillStore
import com.timpsonlyceum.lyceum.model.*
import com.timpsonlyceum.lyceum.net.Repository
import com.timpsonlyceum.lyceum.ui.Routes
import com.timpsonlyceum.lyceum.ui.components.*
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.lyceumCard
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui
import kotlinx.coroutines.launch

private enum class QuizPhase { Idle, Running, Done }

/**
 * A lecture — iOS `LectureView`: the film edge to edge, the title and the watched
 * mark, previous / next (or the course test after the last lecture), practice,
 * then Notes and the Quiz.
 *
 * Everything here works signed out. An account only changes what is *kept* — the
 * watched mark and the quiz score — which is why the sign-in prompt lives on the
 * result card rather than in front of the screen.
 *
 * Lecture discussion is off in release, as on iOS: comments are user-generated
 * content and Guideline 1.2 wants a content filter and agreed terms first. The
 * tab, compose, delete, Report and Block are all here (Discussion.kt); a debug
 * build switches it on with [DebugOverrides] for a look.
 */
@Composable
fun LectureScreen(
    courseId: String,
    videoId: String,
    auth: AuthViewModel,
    nav: NavHostController,
    startSeconds: Int? = null,
) {
    val scope = rememberCoroutineScope()
    val user by auth.user.collectAsState()
    val signedIn = user != null
    val context = LocalContext.current
    val view = LocalView.current

    var detail by remember(videoId) { mutableStateOf<VideoDetailResponse?>(null) }
    var failed by remember(videoId) { mutableStateOf(false) }
    var reloadTick by remember(videoId) { mutableIntStateOf(0) }
    var videoError by remember(videoId) { mutableStateOf<Int?>(null) }
    var tab by rememberSaveable(videoId) { mutableIntStateOf(0) }
    var quizPhase by remember(videoId) { mutableStateOf(QuizPhase.Idle) }
    var quizScore by remember(videoId) { mutableStateOf<Pair<Int, Int>?>(null) }
    var aces by remember(videoId) { mutableStateOf<List<QuizAce>>(emptyList()) }
    var watched by remember(videoId) { mutableStateOf(false) }
    var markingWatched by remember(videoId) { mutableStateOf(false) }
    var generatingPDF by remember(videoId) { mutableStateOf(false) }
    var activeDrill by remember(videoId) { mutableStateOf<String?>(null) }
    val commentsEnabled = com.timpsonlyceum.lyceum.net.DebugOverrides.commentsEnabled
    var comments by remember(videoId) { mutableStateOf<List<CommentItem>>(emptyList()) }
    var showCompose by remember(videoId) { mutableStateOf(false) }
    var composeReplyTo by remember(videoId) { mutableStateOf<CommentItem?>(null) }
    var moderationNotice by remember(videoId) { mutableStateOf<String?>(null) }
    suspend fun reloadComments() {
        val id = detail?.video?.id ?: return
        runCatching { Repository.comments(id) }.onSuccess { comments = it.comments }
    }

    // Reloads when the account changes, as iOS's `.task(id: auth.user?.id)`: the
    // watched mark is per student.
    LaunchedEffect(courseId, videoId, user?.id, reloadTick) {
        runCatching { Repository.video(courseId, videoId) }
            .onSuccess {
                detail = it
                aces = it.aces.orEmpty()
                watched = it.watched ?: false
                failed = false
                if (commentsEnabled) reloadComments()
            }
            .onFailure { if (detail == null) failed = true }
    }

    val d = detail
    val scroll = rememberScrollState()
    val webHost = rememberWebScrollHost(scroll)
    ChromeScreen(
        title = d?.video?.label ?: "Lecture",
        onBack = { nav.popBackStack() },
        masthead = false,
    ) {
        when {
            d != null -> CompositionLocalProvider(LocalWebScrollHost provides webHost) { Column(
                Modifier
                    .fillMaxSize()
                    .background(Theme.page)
                    .webScrollViewport(webHost)
                    .verticalScroll(scroll)
                    .chromeTopPadding()
                    .padding(16.dp)
                    .testTag("lectureScreen"),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // The film runs edge to edge, on black, like a player should.
                YouTubePlayer(
                    videoId = d.video.youtubeVideoId,
                    start = startSeconds,
                    modifier = Modifier
                        .layout { measurable, constraints ->
                            // Bleed past the page's 16dp gutter on both sides.
                            val bleed = 16.dp.roundToPx()
                            val w = constraints.maxWidth + bleed * 2
                            val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
                            layout(constraints.maxWidth, placeable.height) { placeable.place(-bleed, 0) }
                        }
                        .aspectRatio(16f / 9f)
                        .background(Color.Black),
                    onError = { videoError = it },
                )

                videoError?.let {
                    Text(youtubeErrorMessage(it), style = ui(14).copy(color = Theme.inkSoft), modifier = Modifier.fillMaxWidth())
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(displayTitle(d.video.title), style = serif(23, FontWeight.Bold).copy(color = Theme.ink, lineHeight = 30.sp))
                    if (signedIn) {
                        WatchedButton(
                            watched = watched,
                            marking = markingWatched,
                            modifier = Modifier.padding(top = 4.dp),
                        ) {
                            if (watched || markingWatched) return@WatchedButton
                            markingWatched = true
                            scope.launch {
                                runCatching { Repository.recordVideoWatched(VideoWatchedBody(d.video.id, makeClientId())) }
                                // Queued offline writes replay later; show it as watched either way.
                                watched = true
                                markingWatched = false
                                Haptics.success(view)
                            }
                        }
                    }
                }

                LectureNav(d, courseId, nav)

                // Practice sits above the tabs: it's navigation to another screen,
                // not another tab of this lecture's content.
                PracticeSection(d, courseId, nav, userId = user?.id ?: "guest") { activeDrill = it }

                LectureSegmented(
                    options = listOf("Notes", "Quiz (${d.quiz.size})") +
                        (if (commentsEnabled) listOf("Discussion (${liveCommentCount(comments)})") else emptyList()),
                    selected = tab,
                    onSelect = { tab = it },
                )

                if (tab == 2 && commentsEnabled) {
                    DiscussionSection(
                        comments = comments,
                        signedIn = signedIn,
                        currentUserId = user?.id,
                        onSignIn = { nav.navigate(Routes.signIn("Join the discussion on this lecture.")) },
                        onAdd = { composeReplyTo = null; showCompose = true },
                        onReply = { composeReplyTo = it; showCompose = true },
                        onDelete = { target ->
                            scope.launch {
                                // A failed delete just leaves the comment in place.
                                runCatching { Repository.deleteComment(target.id) }
                                reloadComments()
                            }
                        },
                        onReport = { target, reason ->
                            scope.launch {
                                moderationNotice = runCatching { Repository.reportComment(target.id, reason) }
                                    .fold({ "Reported. Thank you — we'll review it." }, { "Couldn't send the report. Please try again." })
                            }
                        },
                        onBlock = { target ->
                            scope.launch {
                                runCatching { Repository.blockUser(target.user.id) }
                                    .onSuccess {
                                        // The listing also drops them server-side; pruning here makes it immediate.
                                        val blocked = target.user.id
                                        comments = comments.mapNotNull { top ->
                                            if (!top.deleted && top.user.id == blocked) null
                                            else top.copy(replies = top.replies.filter { it.deleted || it.user.id != blocked })
                                        }
                                    }
                                    .onFailure { moderationNotice = "Couldn't block this user. Please try again." }
                            }
                        },
                    )
                } else if (tab == 1) {
                    QuizSection(
                        d = d,
                        phase = quizPhase,
                        score = quizScore,
                        aces = aces,
                        signedIn = signedIn,
                        myUserId = user?.id,
                        onStart = { quizPhase = QuizPhase.Running },
                        onSignIn = { nav.navigate(Routes.signIn("Save this quiz score and review what you missed.")) },
                    ) { s, total, answers ->
                        quizScore = s to total
                        quizPhase = QuizPhase.Done
                        if (signedIn) {
                            scope.launch {
                                runCatching {
                                    Repository.recordQuizAttempt(
                                        QuizAttemptBody(
                                            videoId = d.video.id,
                                            courseId = null,
                                            score = s,
                                            total = total,
                                            answers = answers,
                                            clientId = makeClientId(),
                                        )
                                    )
                                }
                                // A perfect score joins the Hall of Aces — refresh it.
                                if (s == total) {
                                    runCatching { Repository.video(courseId, videoId, auth = false) }
                                        .onSuccess { aces = it.aces.orEmpty() }
                                }
                            }
                        }
                    }
                } else {
                    val note = d.note
                    if (note != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                ShareAsPdf(generatingPDF) {
                                    generatingPDF = true
                                    NotesPrint.export(context, note.content, "${d.video.title} — Notes") { generatingPDF = false }
                                }
                            }
                            // Chrome sets this serif a hair narrower than WebKit, so a line iOS
                            // breaks could still fit here; 2 px off the measure keeps the notes
                            // breaking at the same words as on iPhone.
                            MathWebView(note.content, Modifier.lyceumCard(), extraCss = "body{padding-right:4px}")
                        }
                    } else {
                        EmptyNote("No study notes for this lecture yet.")
                    }
                }
            } }

            failed -> LoadFailed(
                title = "Couldn't load this lecture",
                modifier = Modifier.chromeTopPadding(),
                onRetry = { failed = false; reloadTick++ },
            )

            else -> LoadingScreen()
        }
    }

    if (showCompose) {
        CommentComposeSheet(replyingTo = composeReplyTo, onDismiss = { showCompose = false }) { text ->
            val vid = detail?.video?.id ?: return@CommentComposeSheet false
            runCatching { Repository.addComment(NewCommentBody(vid, text, composeReplyTo?.id)) }
                .onSuccess { reloadComments() }
                .isSuccess
        }
    }
    moderationNotice?.let { NoticeAlert("Moderation", it) { moderationNotice = null } }

    // A lesson drill opened from the lecture covers it, as iOS's full-screen cover
    // does, so it behaves exactly like one opened from Practice Drills.
    activeDrill?.let { slug ->
        DrillCover(slug, auth, onDismiss = { activeDrill = null }, onSignIn = { activeDrill = null; nav.navigate(Routes.signIn("Save your drill progress, streak, and badges.")) })
    }
}

/** Mark as watched, as on the web: an explicit choice, since watching is what counts toward attendance. */
@Composable
private fun WatchedButton(watched: Boolean, marking: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val fg = if (watched) Theme.success else Theme.ink
    Row(
        modifier
            .lyceumPress(50.dp, enabled = !marking, onClick = onClick)
            .clip(CircleShape)
            .background(if (watched) Theme.successFill else Theme.button)
            .border(0.5.dp, if (watched) Theme.successLine else Theme.line, CircleShape)   // iOS strokes 1 then clips: 0.5 shows
            .padding(horizontal = 14.dp, vertical = 9.dp)
            .semantics { if (!watched) contentDescription = "Mark as watched. Counts toward attendance in your class." },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (marking) {
            CircularProgressIndicator(color = Theme.inkSoft, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
        } else {
            Icon(
                if (watched) com.timpsonlyceum.lyceum.ui.components.SfGlyphs.checkCircleFill else com.timpsonlyceum.lyceum.ui.components.SfGlyphs.circle,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.sized(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.circle, 15f)),
            )
        }
        Text(if (watched) "Watched" else "Mark as watched", style = ui(15, FontWeight.SemiBold).copy(color = fg))
    }
}

/**
 * Previous / next lecture as one bound pair of rows; after the last lecture, the
 * course test if there is one.
 */
@Composable
private fun LectureNav(d: VideoDetailResponse, courseId: String, nav: NavHostController) {
    val testCount = d.courseTestQuestionCount ?: 0
    if (d.prev == null && d.next == null && testCount <= 0) return
    Codex(dividerInset = 50.dp) {
        d.prev?.let { prev ->
            row {
                TurnRow(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.chevronLeft, "Previous · ${prev.label}", displayTitle(prev.title)) {
                    nav.navigate(Routes.lecture(courseId, prev.id))
                }
            }
        }
        val next = d.next
        if (next != null) {
            row {
                TurnRow(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.chevronRight, "Next · ${next.label}", displayTitle(next.title)) {
                    nav.navigate(Routes.lecture(courseId, next.id))
                }
            }
        } else if (testCount > 0) {
            row {
                TurnRow(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.checkmarkSeal, "That's the last lecture", "Take the course test") {
                    nav.navigate(Routes.courseTest(courseId, "Course Test"))
                }
            }
        }
    }
}

@Composable
private fun TurnRow(icon: ImageVector, eyebrow: String, title: String, onClick: () -> Unit) {
    Row(
        Modifier.lyceumRow(onClick = onClick).codexRow(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.width(24.dp), contentAlignment = Alignment.Center) {
            // iOS: the symbol at 14 pt bold, in a 22 pt column.
            Box(Modifier.width(22.dp), contentAlignment = Alignment.Center) { com.timpsonlyceum.lyceum.ui.components.SfIcon(icon, 14f, Theme.link) }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                eyebrow.uppercase(),
                style = ui(10.5f, FontWeight.SemiBold).copy(color = Theme.inkSoft, letterSpacing = 0.8.sp).captionScaled(10.5f, caption2 = true),
            )
            Text(
                title,
                style = serif(16, FontWeight.SemiBold).copy(color = Theme.ink),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // iOS's Spacer(minLength: 0) still takes the HStack's 12 pt spacing, so the
        // title stops 12 short of the edge there; this zero-width spacer does the same.
        Spacer(Modifier.width(0.dp))
    }
}

/**
 * Problem sets and lesson drills for this lecture. From a student's side
 * "practice this lecture" is one idea, whatever form it takes. A drill slug the app
 * doesn't have yet is dropped — better no row than a row that can't open.
 */
@Composable
private fun PracticeSection(
    d: VideoDetailResponse,
    courseId: String,
    nav: NavHostController,
    userId: String,
    onDrill: (String) -> Unit,
) {
    @Suppress("UNUSED_VARIABLE") val contentRevision = ContentStore.revision   // recompose when content lands
    val sets = d.problemSets.orEmpty()
    val drills = d.lessonSlugs.orEmpty().mapNotNull { DrillEngine.drill(it) }
    // A linked lesson this device doesn't have yet: check for new content now (once).
    val missing = d.lessonSlugs.orEmpty().size > drills.size
    val appContext = LocalContext.current.applicationContext
    LaunchedEffect(missing) { if (missing) ContentStore.refreshInBackground(appContext, force = true) }
    if (sets.isEmpty() && drills.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle("Practice")
        Codex {
            sets.forEach { ps ->
                row {
                    Box(Modifier.lyceumRow { nav.navigate(Routes.problemSet(courseId, ps.id, ps.title)) }) {
                        // The lecture is already the context here, so no lecture span —
                        // iOS rebuilds the item without it.
                        LectureProblemSetRow(ps.copy(lecturePositions = null, serverLectureSpan = null))
                    }
                }
            }
            drills.forEach { def ->
                row {
                    Row(
                        Modifier.lyceumRow { onDrill(def.slug) }.codexRow(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(def.title, style = serif(17, FontWeight.SemiBold).copy(color = Theme.ink), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(def.blurb, style = ui(13).copy(color = Theme.inkSoft), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        if (DrillStore.isAced(userId, def.slug)) {
                            Text("✦ Aced", style = ui(13, FontWeight.SemiBold).copy(color = Theme.accentText))
                        }
                        LectureChevron()
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareAsPdf(generating: Boolean, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 24.dp), contentAlignment = Alignment.CenterEnd) {
        if (generating) {
            CircularProgressIndicator(color = Theme.link, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
        } else {
            Row(
                Modifier
                    .lyceumPress(8.dp, onClick = onClick)
                    .semantics { contentDescription = "Share notes as PDF" },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                com.timpsonlyceum.lyceum.ui.components.SfIcon(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.squareAndArrowUp, 14f, Theme.link)
                Text("Share as PDF", style = ui(14, FontWeight.SemiBold).copy(color = Theme.link))
            }
        }
    }
}

@Composable
private fun QuizSection(
    d: VideoDetailResponse,
    phase: QuizPhase,
    score: Pair<Int, Int>?,
    aces: List<QuizAce>,
    signedIn: Boolean,
    myUserId: String?,
    onStart: () -> Unit,
    onSignIn: () -> Unit,
    onFinish: (score: Int, total: Int, answers: List<Int?>) -> Unit,
) {
    if (d.quiz.isEmpty()) {
        EmptyNote("No quiz for this lecture yet.")
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (phase) {
            QuizPhase.Idle -> LyceumCard {
                Text("${d.quiz.size} questions on this lecture", style = serif(18, FontWeight.SemiBold).copy(color = Theme.ink))
                Spacer(Modifier.height(12.dp))
                Text("Your best attempt counts, so retaking only helps.", style = serif(16).copy(color = Theme.inkSoft))
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Start quiz", onClick = onStart)
            }

            QuizPhase.Running -> QuizRunner(
                items = d.quiz.map { QuizItem(it.id, it.prompt, it.options, it.correctIndex, it.explanation) },
            ) { s, answers -> onFinish(s, d.quiz.size, answers) }

            QuizPhase.Done -> score?.let { (s, total) ->
                QuizResultCard(s, total, signedIn, onSignIn, onRetake = onStart)
            }
        }
        QuizAces(aces, myUserId)
    }
}

/** The lecture quiz's result: the score framed in laurels when perfect, a line that fits it, and Retake. */
@Composable
private fun QuizResultCard(score: Int, total: Int, signedIn: Boolean, onSignIn: () -> Unit, onRetake: () -> Unit) {
    val pct = if (total > 0) score * 100.0 / total else 0.0
    LyceumCard {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (pct >= 100) Laurel(leading = true)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$score / $total", style = ui(40, FontWeight.Bold).copy(color = Theme.ink, fontFeatureSettings = "tnum"))
                    Text("${Math.round(pct)}%", style = ui(17, FontWeight.SemiBold).copy(color = Theme.grade(pct)))
                }
                if (pct >= 100) Laurel(leading = false)
            }
            Text(
                when {
                    pct >= 100 -> "✦ Perfect. You aced this lecture."
                    pct >= 70 -> "Good work. Retake it any time to raise your best."
                    else -> "Keep studying: the notes above cover every question."
                },
                style = serif(17).copy(color = if (pct >= 100) Theme.accentText else Theme.inkSoft, textAlign = TextAlign.Center),
            )
            if (!signedIn) {
                SignInLink(
                    message = "This score isn't saved. An account keeps your scores and feeds them into daily review.",
                    onSignIn = onSignIn,
                )
            }
            SecondaryButton("Retake quiz", onClick = onRetake)
        }
    }
}
