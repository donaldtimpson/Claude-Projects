package com.timpsonlyceum.lyceum.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.HistoryEdu
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.OndemandVideo
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.model.Announcement
import com.timpsonlyceum.lyceum.model.CourseDetail
import com.timpsonlyceum.lyceum.model.CourseListItem
import com.timpsonlyceum.lyceum.model.CourseRef
import com.timpsonlyceum.lyceum.model.CourseResourceItem
import com.timpsonlyceum.lyceum.model.ProblemSetItem
import com.timpsonlyceum.lyceum.net.ApiException
import com.timpsonlyceum.lyceum.net.AppConfig
import com.timpsonlyceum.lyceum.net.Repository
import com.timpsonlyceum.lyceum.ui.Routes
import com.timpsonlyceum.lyceum.ui.components.*
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.lyceumCard
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui
import kotlinx.coroutines.launch

/**
 * A course: the web course page (iOS CourseDetailView). Header with the test and
 * review actions, your class (or registration), materials, lectures with watched
 * marks, problem sets, other offerings, connections, and course announcements.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseScreen(courseId: String, nav: NavHostController, auth: AuthViewModel? = null) {
    val user = auth?.user?.collectAsState()?.value
    val scope = rememberCoroutineScope()
    var course by remember(courseId) { mutableStateOf<CourseDetail?>(null) }
    var announcements by remember(courseId) { mutableStateOf<List<Announcement>>(emptyList()) }
    var failed by remember(courseId) { mutableStateOf(false) }
    var loading by remember(courseId) { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var query by remember(courseId) { mutableStateOf("") }

    suspend fun load() {
        runCatching { Repository.course(courseId) }
            .onSuccess { course = it.course; failed = false }
            .onFailure { if (course == null) failed = true }
        loading = false
        runCatching { Repository.announcements(courseId) }.getOrNull()?.let { res ->
            // Site-wide announcements are on the home tab; here, just this course's.
            announcements = res.announcements.filter { it.courseId == courseId }
        }
    }

    LaunchedEffect(courseId, user?.id) { load() }

    val c = course
    ChromeScreen(
        title = c?.shortTitle ?: c?.title ?: "Course",
        onBack = { nav.popBackStack() },
    ) {
        when {
            loading && c == null -> LoadingLeather()
            c != null -> {
                val pull = rememberPullToRefreshState()
                val inset = LocalChromeInset.current
                PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = { scope.launch { refreshing = true; load(); refreshing = false } },
                    state = pull,
                    indicator = {
                        PullToRefreshDefaults.Indicator(
                            state = pull, isRefreshing = refreshing,
                            containerColor = Theme.card, color = Theme.link,
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = inset),
                        )
                    },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    CourseBody(
                        c, announcements, query, { query = it }, nav, signedIn = user != null,
                        onRegistered = { load() },
                    )
                }
            }
            failed -> LoadFailed(
                title = "Couldn't load this course",
                onRetry = { scope.launch { load() } },
                modifier = Modifier.chromeTopPadding(),
            )
        }
    }
}

private fun hasLead(course: CourseDetail) =
    course.description.isNotEmpty() || (course.testQuestionCount ?: 0) > 0 || (course.reviewQuestionCount ?: 0) > 0

@Composable
private fun CourseBody(
    course: CourseDetail,
    announcements: List<Announcement>,
    query: String,
    onQuery: (String) -> Unit,
    nav: NavHostController,
    signedIn: Boolean,
    onRegistered: suspend () -> Unit,
) {
    val uri = LocalUriHandler.current
    val watched = course.viewer?.watchedVideoIds.orEmpty().toSet()
    val lead = hasLead(course)
    Column(Modifier.fillMaxSize().background(Theme.page).verticalScroll(rememberScrollState())) {
        CoverHero(imageUrl = if (course.videos.isEmpty()) null else course.thumbnailUrl, overlap = if (lead) 40.dp else 0.dp) {
            HeroText(course, watched.size)
        }
        Column(
            Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (lead) LeadCard(course, nav, Modifier.pullUp(40.dp))
            ClassStatus(course, nav, signedIn, onRegistered)

            val syllabus = course.syllabus
            if (!syllabus.isNullOrEmpty() || course.resources.isNotEmpty()) {
                SectionTitle("Materials")
                Codex(dividerInset = 62.dp) {
                    if (!syllabus.isNullOrEmpty()) row {
                        CourseLinkRow(Icons.Outlined.HistoryEdu, "Course syllabus", "Grading, policies, and the full schedule") {
                            nav.navigate(Routes.syllabus("Syllabus", syllabus))
                        }
                    }
                    course.resources.forEach { r -> row { ResourceRow(r) { runCatching { uri.openUri(r.url) } } } }
                }
            }

            Lectures(course, watched, query, onQuery, nav)

            if (course.problemSets.isNotEmpty()) {
                SectionTitle("Problem Sets")
                CodexList(course.problemSets) { ps ->
                    ProblemSetRow(ps) { nav.navigate(Routes.problemSet(course.id, ps.id, ps.title)) }
                }
            }
            val offerings = course.offerings.orEmpty()
            if (offerings.isNotEmpty()) {
                SectionTitle("Other Offerings")
                CourseChipFlow(
                    offerings.map { o ->
                        // The year only when the title doesn't already include it.
                        val label = o.year?.let { y -> if (o.title.contains("$y")) o.title else "${o.title} ($y)" } ?: o.title
                        label to o.id
                    },
                ) { nav.navigate(Routes.course(it)) }
            }
            course.connections?.takeIf { !it.isEmpty }?.let { cx ->
                ConnectionGroup("Builds on", cx.buildsOn, nav)
                ConnectionGroup("Leads to", cx.leadsTo, nav)
                ConnectionGroup("Related Courses", cx.related, nav)
            }
            if (announcements.isNotEmpty()) {
                SectionTitle("Announcements")
                announcements.forEach { AnnouncementCard(it) }
            }
        }
    }
}

@Composable
private fun HeroText(course: CourseDetail, watchedCount: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (course.isCurrent) GiltEyebrow("In session")
        Text(course.title, style = serif(28, FontWeight.Bold).copy(color = Leather.onLeather, lineHeight = 32.sp))
        val n = course.videos.size
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                when {
                    n == 0 -> "Coming soon"
                    watchedCount > 0 -> "$watchedCount of $n lectures watched"
                    else -> "$n lecture${if (n == 1) "" else "s"}"
                },
                style = ui(14, FontWeight.Medium).copy(color = Leather.onLeatherSoft),
                maxLines = 1,
            )
            if (watchedCount > 0 && n > 0) {
                GiltBar(watchedCount.toDouble() / n, Modifier.weight(1f), height = 6.dp, onLeather = true)
            }
        }
    }
}

/** The card that overlaps the hero: what the course is, and its whole-course actions. */
@Composable
private fun LeadCard(course: CourseDetail, nav: NavHostController, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .shadow(14.dp, RoundedCornerShape(14.dp), ambientColor = Color(0x242A0A0A), spotColor = Color(0x242A0A0A))
            .lyceumCard(padding = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (course.description.isNotEmpty()) ExpandableText(course.description)
        val test = course.testQuestionCount ?: 0
        val review = course.reviewQuestionCount ?: 0
        if (test > 0 || review > 0) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (test > 0) {
                    CourseButtonLabel("Take the course test · $test questions", primary = true) {
                        nav.navigate(Routes.courseTest(course.id, course.title))
                    }
                }
                if (review > 0) {
                    CourseButtonLabel("Review the course · $review questions", primary = test == 0) {
                        nav.navigate(Routes.courseReview(course.id, course.title))
                    }
                }
            }
        }
    }
}

@Composable
private fun Lectures(
    course: CourseDetail,
    watched: Set<String>,
    query: String,
    onQuery: (String) -> Unit,
    nav: NavHostController,
) {
    val q = query.trim().lowercase()
    val videos = if (q.isEmpty()) course.videos else course.videos.filter { it.title.lowercase().contains(q) }
    SectionTitle("Lectures")
    if (course.videos.isEmpty()) {
        EmptyNote("No lectures yet. Check back soon.")
        return
    }
    if (course.videos.size > 6) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(Theme.tint)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = Theme.inkSoft, modifier = Modifier.size(20.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Filter lectures", style = ui(16).copy(color = Theme.inkSoft.copy(alpha = 0.7f)))
                BasicTextField(
                    value = query,
                    onValueChange = onQuery,
                    singleLine = true,
                    textStyle = ui(16).copy(color = Theme.ink),
                    cursorBrush = SolidColor(Theme.link),
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, capitalization = KeyboardCapitalization.None),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    Icons.Filled.Cancel, contentDescription = "Clear filter", tint = Theme.inkSoft,
                    modifier = Modifier.size(18.dp).clickable { onQuery("") },
                )
            }
        }
    }
    if (videos.isEmpty()) {
        Text("No lectures match “$query”.", style = serif(16).copy(color = Theme.inkSoft), modifier = Modifier.padding(top = 4.dp))
    } else {
        CodexList(videos, dividerInset = 122.dp) { v ->
            LectureRow(v, highlight = query, watched = v.id in watched) { nav.navigate(Routes.lecture(course.id, v.id)) }
        }
    }
}

@Composable
private fun ClassStatus(course: CourseDetail, nav: NavHostController, signedIn: Boolean, onRegistered: suspend () -> Unit) {
    val enr = course.viewer?.enrollment
    if (enr != null) {
        Codex {
            row {
                CourseLinkRow(Icons.Filled.Verified, "You're in this class", "${enr.sectionName}: your grade and homework") {
                    nav.navigate(Routes.classHub(enr.sectionId, enr.sectionName, course.title))
                }
            }
        }
    } else if (course.registrationOpen == true) {
        RegisterCard(signedIn, onSignIn = { nav.navigate(Routes.signIn("Sign in to register for ${course.title}.")) }, onRegistered = onRegistered)
    }
}

@Composable
private fun ConnectionGroup(title: String, courses: List<CourseRef>, nav: NavHostController) {
    if (courses.isEmpty()) return
    SectionTitle(title)
    CourseChipFlow(courses.map { it.title to it.id }) { nav.navigate(Routes.course(it)) }
}

@Composable
private fun ResourceRow(resource: CourseResourceItem, onClick: () -> Unit) {
    val (label, icon) = resourceKind(resource.kind)
    CourseLinkRow(icon, resource.title, label, external = true, onClick = onClick)
}

private fun resourceKind(kind: String): Pair<String, ImageVector> = when (kind) {
    "TEXTBOOK" -> "Textbook" to Icons.AutoMirrored.Outlined.MenuBook
    "SLIDES" -> "Slides" to Icons.Outlined.FilterNone
    "PROBLEM_SET" -> "Problem set" to Icons.AutoMirrored.Outlined.Assignment
    "TOOL" -> "Tool / applet" to Icons.Outlined.Functions
    "VIDEO" -> "Video" to Icons.Outlined.OndemandVideo
    "DOCUMENT" -> "Document" to Icons.Outlined.Description
    else -> "Link" to Icons.Outlined.Link
}

/**
 * A problem set as a codex row: title (with a Test pill), and the web card's
 * subtitle — lecture span · solutions · points. Belongs inside a [Codex].
 */
@Composable
fun ProblemSetRow(set: ProblemSetItem, onClick: () -> Unit) {
    Row(
        Modifier.lyceumRow(onClick = onClick).codexRow(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(set.title, style = serif(17, FontWeight.SemiBold).copy(color = Theme.ink), modifier = Modifier.weight(1f, fill = false))
                if (set.isTest == true) Pill("Test")
            }
            val bits = listOfNotNull(
                set.lectureSpan,
                if (set.hasSolutions == true) "worked solutions" else null,
                if (set.points > 0) "${set.points} pts" else null,
            )
            if (bits.isNotEmpty()) Text(bits.joinToString(" · "), style = ui(13).copy(color = Theme.inkSoft))
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null,
            tint = Theme.inkSoft.copy(alpha = 0.6f), modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * "Taking this class for a grade?" Register with the class code; signed out, it
 * offers sign-in first. Registration never gates the materials.
 */
@Composable
private fun RegisterCard(signedIn: Boolean, onSignIn: () -> Unit, onRegistered: suspend () -> Unit) {
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var success by remember { mutableStateOf(false) }

    fun register() {
        scope.launch {
            busy = true
            try {
                val res = Repository.registerForClass(code.trim())
                success = true
                message = "You're registered for ${res.sectionName}."
                onRegistered()
            } catch (e: ApiException) {
                success = false
                message = e.message
            } catch (e: Exception) {
                success = false
                message = "Couldn't reach the server. Try again."
            } finally {
                busy = false
            }
        }
    }

    Column(Modifier.fillMaxWidth().lyceumCard(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Taking this class for a grade?", style = serif(17, FontWeight.SemiBold).copy(color = Theme.ink))
        Text(
            "Register with the class code from your teacher to see your grade and turn in homework.",
            style = serif(15).copy(color = Theme.inkSoft),
        )
        if (!signedIn) {
            Text(
                "Sign in to register",
                style = ui(15, FontWeight.SemiBold).copy(color = Theme.link),
                modifier = Modifier.clickable(onClick = onSignIn),
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val fieldShape = RoundedCornerShape(10.dp)
                Box(
                    Modifier
                        .weight(1f)
                        .clip(fieldShape)
                        .background(Theme.field)
                        .border(0.5.dp, Theme.line, fieldShape)   // iOS strokes 1 then clips: 0.5 shows
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    if (code.isEmpty()) Text("Class code", style = ui(17, FontWeight.SemiBold).copy(color = Theme.inkSoft.copy(alpha = 0.5f)))
                    BasicTextField(
                        value = code,
                        onValueChange = { code = it },
                        singleLine = true,
                        textStyle = ui(17, FontWeight.SemiBold).copy(color = Theme.ink),
                        cursorBrush = SolidColor(Theme.link),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                val ready = code.isNotBlank()
                Box(
                    Modifier
                        .lyceumPress(10.dp, enabled = ready && !busy) { register() }
                        .then(if (ready) Modifier.accentFill(10.dp) else Modifier.clip(RoundedCornerShape(10.dp)).background(Theme.tint))
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (busy) {
                        CircularProgressIndicator(color = Theme.onAccent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Text(
                            "Register",
                            style = ui(16, FontWeight.SemiBold).copy(color = if (ready) Theme.onAccent else Theme.inkSoft.copy(alpha = 0.8f)),
                        )
                    }
                }
            }
        }
        message?.let {
            Text(it, style = ui(14).copy(color = if (success) Theme.success else Theme.danger))
        }
    }
}

/** A category's courses, under its artwork (iOS CategoryView). */
@Composable
fun CategoryScreen(slug: String, name: String, onOpenCourse: (String) -> Unit, onBack: (() -> Unit)? = null) {
    var courses by remember(slug) { mutableStateOf<List<CourseListItem>>(emptyList()) }
    var loading by remember(slug) { mutableStateOf(true) }
    var error by remember(slug) { mutableStateOf<String?>(null) }

    LaunchedEffect(slug) {
        runCatching { Repository.category(slug) }
            .onSuccess { courses = it.courses; error = null }
            .onFailure { error = it.message ?: "Couldn't reach the server." }
        loading = false
    }

    ChromeScreen(title = name, onBack = onBack) {
        when {
            loading -> LoadingLeather()
            error != null -> LoadFailed(title = "Couldn't load", message = error!!, modifier = Modifier.chromeTopPadding())
            courses.isEmpty() -> Box(
                Modifier.fillMaxSize().background(Theme.page),
                contentAlignment = Alignment.Center,
            ) {
                Text("No courses in this category yet.", style = serif(16).copy(color = Theme.inkSoft))
            }
            else -> Column(Modifier.fillMaxSize().background(Theme.page).verticalScroll(rememberScrollState())) {
                CoverHero(imageUrl = AppConfig.categoryImage(slug), overlap = 0.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        GiltEyebrow("Category")
                        Text(name, style = serif(30, FontWeight.Bold).copy(color = Leather.onLeather, lineHeight = 34.sp))
                        Text(
                            "${courses.size} course${if (courses.size == 1) "" else "s"}",
                            style = ui(14, FontWeight.Medium).copy(color = Leather.onLeatherSoft),
                        )
                    }
                }
                CodexList(courses, Modifier.padding(16.dp), dividerInset = 122.dp) { c ->
                    CourseRow(c) { onOpenCourse(c.id) }
                }
            }
        }
    }
}
