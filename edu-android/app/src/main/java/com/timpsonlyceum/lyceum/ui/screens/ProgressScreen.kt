package com.timpsonlyceum.lyceum.ui.screens

import com.timpsonlyceum.lyceum.ui.theme.iosShadow
import com.timpsonlyceum.lyceum.ui.theme.RAISED_SHADOW
import com.timpsonlyceum.lyceum.ui.theme.captionScaled
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.model.*
import com.timpsonlyceum.lyceum.net.Repository
import com.timpsonlyceum.lyceum.ui.Routes
import com.timpsonlyceum.lyceum.ui.components.*
import com.timpsonlyceum.lyceum.ui.selectTab
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.lyceumCard
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * My Progress — the web /dashboard, and the account — iOS `ProfileView`. Streak and
 * review, your classes, courses in progress and completed, achievements, and your
 * place in the Hall. Signed out this tab is the sign-in form. Settings (appearance,
 * privacy, support, account) sit behind the gear in both states.
 */
@Composable
fun ProgressScreen(auth: AuthViewModel, nav: NavHostController) {
    val user by auth.user.collectAsState()
    val signedIn = user != null
    ChromeScreen(
        if (signedIn) "My Progress" else "Account",
        crest = true,
        actions = listOf(ChromeAction(ChromeGlyphs.gear, "Settings") { nav.navigate(Routes.SETTINGS) }),
    ) {
        if (signedIn) {
            ProgressSignedIn(auth, nav)
        } else {
            AuthView(auth, reason = "Keep your progress, quiz scores, streak, and badges across your devices.")
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ProgressSignedIn(auth: AuthViewModel, nav: NavHostController) {
    val user by auth.user.collectAsState()
    val scope = rememberCoroutineScope()
    // Opens on what this tab last loaded (AccountCache), so coming back from a pushed
    // screen shows the last data at once — and keeps its scroll — while it refreshes.
    val cache = AccountCache.forUser(user?.id)
    var me by remember { mutableStateOf(cache.me) }
    var badges by remember { mutableStateOf(cache.badges) }
    var progress by remember { mutableStateOf(cache.progress) }
    var failed by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var showHandleEditor by remember { mutableStateOf(false) }

    suspend fun load() = coroutineScope {
        val m = async { runCatching { Repository.me() }.getOrNull() }
        val b = async { runCatching { Repository.badges() }.getOrNull() }
        val p = async { runCatching { Repository.progress() }.getOrNull() }
        val (mr, br, pr) = Triple(m.await(), b.await(), p.await())
        // Adopt the server's user too: a handle chosen on another device (or the web)
        // shows here on the next load instead of after the next sign-in.
        if (mr != null) { me = mr; AccountCache.me = mr; auth.updateUser(mr.user) }
        if (br != null) { badges = br.badges; AccountCache.badges = br.badges }
        if (pr != null) { progress = pr; AccountCache.progress = pr }
        failed = mr == null && pr == null
    }
    LaunchedEffect(user?.id) { load() }

    val earned = badges.filter { it.unlocked && it.tier != "omniscient" }
    // The public name: the chosen handle, or the server's placeholder until one is
    // picked (remembered from the last load, so it still shows offline).
    val assignedHandle = me?.handlePlaceholder ?: user?.id?.let { com.timpsonlyceum.lyceum.net.TokenStore.handlePlaceholder(it) }
    val publicHandle = user?.handle ?: assignedHandle ?: "Scholar"

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { scope.launch { refreshing = true; load(); refreshing = false } },
    ) {
        Column(Modifier.fillMaxSize().background(Theme.page).verticalScroll(rememberScrollState())) {
            Masthead(overlap = 40.dp) {
                ProgressHeader(
                    name = user?.name ?: "Scholar",
                    handle = publicHandle,
                    assigned = user?.handle == null && assignedHandle != null,
                    // Until the progress loads (or offline) the figures read "–", not a
                    // 0 that looks like a lost streak.
                    streak = me?.streak?.count,
                    activeToday = me?.streak?.activeToday == true,
                    due = me?.dueCount,
                    badges = if (me == null) null else earned.size,
                    onEditHandle = { showHandleEditor = true },
                )
            }
            Column(
                Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (failed && me == null) {
                    Box(Modifier.heightIn(min = 360.dp)) {
                        LoadFailed(title = "Couldn't load your progress", onRetry = { scope.launch { load() } })
                    }
                } else {
                    TodayCard(
                        me,
                        Modifier.pullUp(40.dp),
                        onReview = { nav.selectTab(Routes.REVIEW) },
                        onDrills = { nav.selectTab(Routes.DRILLS) },
                    )

                    val p = progress
                    if (p != null && p.classes.isNotEmpty()) {
                        SectionTitle("My Classes")
                        p.classes.forEach { c ->
                            ClassCard(c) { nav.navigate(Routes.classHub(c.sectionId, c.sectionName, c.courseTitle)) }
                        }
                    }

                    if (p != null) {
                        SectionTitle("In Progress")
                        if (p.inProgress.isEmpty()) {
                            EmptyNote("No courses in progress yet. Watch a lecture to start one.")
                        } else {
                            Codex(dividerInset = 86.dp) {
                                p.inProgress.forEach { c -> row { CourseRow(c, done = false) { nav.navigate(Routes.course(c.id)) } } }
                            }
                        }
                        if (p.completed.isNotEmpty()) {
                            SectionTitle("Completed")
                            Codex(dividerInset = 86.dp) {
                                p.completed.forEach { c -> row { CourseRow(c, done = true) { nav.navigate(Routes.course(c.id)) } } }
                            }
                        }
                    }

                    SectionTitle("Your Achievements", trailing = if (badges.isNotEmpty()) {
                        {
                            Text(
                                "See all",
                                style = ui(14, FontWeight.SemiBold).copy(color = Theme.link),
                                modifier = Modifier.clickable { nav.navigate(Routes.ACHIEVEMENTS) },
                            )
                        }
                    } else null)
                    AchievementsStrip(earned)

                    SectionTitle("Hall of Scholars")
                    Codex {
                        row {
                            Box(Modifier.lyceumRow { nav.navigate(Routes.SCHOLARS) }) {
                                AccountLinkRow(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.trophyFill, "See where you stand", "You appear as @$publicHandle")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showHandleEditor) {
        HandleEditorSheet(
            auth = auth,
            current = user?.handle,
            assigned = me?.handlePlaceholder,
            onDismiss = { showHandleEditor = false },
        )
    }
}

/** The masthead: who you are, then three gilt figures — streak, cards due, badges. */
@Composable
private fun ProgressHeader(
    name: String,
    handle: String,
    assigned: Boolean,
    streak: Int?,
    activeToday: Boolean,
    due: Int?,
    badges: Int?,
    onEditHandle: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            GiltEyebrow("My Progress")
            Text(name, style = serif(30, FontWeight.Bold).copy(color = Leather.onLeather))
            // The handle is the only name shown in the Hall, so it's editable here.
            Column(
                Modifier
                    .clickable(onClick = onEditHandle)
                    .semantics(mergeDescendants = true) { contentDescription = "Edit your public handle, @$handle" },
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("@$handle", style = ui(15, FontWeight.Medium).copy(color = Leather.onLeatherSoft))
                    com.timpsonlyceum.lyceum.ui.components.SfIcon(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.pencil, 12f, Leather.giltText)
                }
                if (assigned) {
                    Text("Assigned for you. Tap to choose your own.", style = ui(13).copy(color = Leather.giltText))
                }
            }
        }
        val shape = RoundedCornerShape(14.dp)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Color.Black.copy(alpha = 0.18f))
                .border(0.75.dp, Leather.giltText.copy(alpha = 0.28f), shape)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Figure(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.flameFill, streak, "day streak")
            GiltDivider()
            Figure(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.stack3dUpFill, due, "cards due")
            GiltDivider()
            Figure(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.rosette, badges, if (badges == 1) "badge" else "badges")
        }
    }
}

@Composable
private fun RowScope.Figure(icon: ImageVector, value: Int?, label: String) {
    Column(
        Modifier.weight(1f).clearAndSetSemantics { contentDescription = if (value != null) "$value $label" else label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // iOS: the symbol at 17 pt semibold, in its own box.
        com.timpsonlyceum.lyceum.ui.components.GiltGlyph(icon, com.timpsonlyceum.lyceum.ui.components.SfGlyphs.sized(icon, 17f))
        Text(value?.toString() ?: "–", style = ui(24, FontWeight.Bold).copy(color = Leather.onLeather, fontFeatureSettings = "tnum"))
        Text(
            label.uppercase(),
            style = ui(10.5f, FontWeight.SemiBold).copy(color = Leather.onLeatherSoft, letterSpacing = 0.8.sp).captionScaled(10.5f, caption2 = true),
        )
    }
}

@Composable
private fun GiltDivider() {
    Box(Modifier.width(0.75.dp).height(44.dp).background(Leather.giltText.copy(alpha = 0.3f)))
}

/** Today: what to do next, with the two ways to keep the streak going. */
@Composable
private fun TodayCard(me: MeResponse?, modifier: Modifier, onReview: () -> Unit, onDrills: () -> Unit) {
    val streak = me?.streak?.count ?: 0
    val due = me?.dueCount ?: 0
    val doneToday = me?.streak?.activeToday == true
    Column(
        modifier
            .iosShadow(RAISED_SHADOW, blur = 14.dp, y = 6.dp)
            .fillMaxWidth()
            .lyceumCard(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Eyebrow("Today", color = Theme.accentText)
            Spacer(Modifier.weight(1f))
            if (doneToday) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.checkmarkSealFill, contentDescription = null, tint = Theme.success, modifier = Modifier.size(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.sized(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.checkmarkSealFill, 12f)))
                    Text("Streak kept", style = ui(12, FontWeight.SemiBold).copy(color = Theme.success))
                }
            }
        }
        Text(
            when {
                due > 0 -> "$due card${if (due == 1) "" else "s"} waiting for review"
                doneToday -> "All caught up. See you tomorrow."
                streak > 0 -> "Keep your $streak-day streak alive"
                else -> "Start a streak today"
            },
            style = serif(21, FontWeight.Bold),
        )
        Text(
            when {
                due > 0 -> "Questions you've missed come back just before you'd forget them."
                doneToday -> "Today already counts toward your streak. Come back tomorrow to keep it going."
                else -> "Study anything today (a lecture, a quiz, a review, a drill) to keep it going."
            },
            style = serif(15.5f).copy(color = Theme.inkSoft),
        )
        Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AcctButtonLabel(
                if (due > 0) "Start review" else "Open review", primary = true,
                modifier = Modifier.weight(1f).lyceumPress(12.dp, onClick = onReview),
            )
            AcctButtonLabel(
                "Practice drills", primary = false,
                modifier = Modifier.weight(1f).lyceumPress(12.dp, onClick = onDrills),
            )
        }
    }
}

@Composable
private fun AchievementsStrip(earned: List<Badge>) {
    if (earned.isEmpty()) {
        EmptyNote("No achievements yet. Take a quiz or run a drill to start earning.")
    } else {
        Row(
            Modifier
                .padding(horizontal = 0.dp)
                .layoutBleed(16.dp)
                .horizontalScroll(rememberScrollState())
                // Room for the medallions' glow on every side.
                .padding(vertical = 10.dp, horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            earned.take(12).forEach { badge ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BadgeMedallion(badge, size = 60.dp)
                    Text(
                        badge.name,
                        style = ui(12).copy(color = Theme.inkSoft, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(74.dp),
                    )
                }
            }
        }
    }
}

/** Widens a view past its parent's horizontal padding (SwiftUI's `.padding(.horizontal, -n)`). */
private fun Modifier.layoutBleed(by: androidx.compose.ui.unit.Dp): Modifier = this.then(
    Modifier.layout { measurable, constraints ->
        val extra = by.roundToPx() * 2
        val p = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + extra, minWidth = constraints.minWidth + extra))
        layout(constraints.maxWidth, p.height) { p.place(-extra / 2, 0) }
    },
)

@Composable
private fun CourseRow(c: CourseProgressItem, done: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.lyceumRow(onClick = onClick).codexRow(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(60.dp).clip(RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            val thumb = c.nextLecture?.thumbnailUrl
            if (thumb != null) {
                Box(Modifier.fillMaxSize().background(Theme.tint))
                AsyncImage(thumb, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                LeatherBackground(Modifier.fillMaxSize())
                if (done) Laurel(trailing = false, height = 25.dp) else com.timpsonlyceum.lyceum.ui.components.SfGlyphs.bookClosedFill.let { com.timpsonlyceum.lyceum.ui.components.GiltGlyph(it, com.timpsonlyceum.lyceum.ui.components.SfGlyphs.sized(it, 20f)) }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(c.title, style = serif(16.5f, FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GiltBar(c.fraction, Modifier.weight(1f), height = 6.dp)
                Text(
                    if (done) "Complete" else "${c.watchedCount} of ${c.totalCount}",
                    style = ui(12, FontWeight.Medium).copy(color = if (done) Theme.success else Theme.inkSoft, fontFeatureSettings = "tnum"),
                )
            }
        }
        Icon(
            com.timpsonlyceum.lyceum.ui.components.SfGlyphs.chevronRight, contentDescription = null,
            tint = Theme.inkSoft.copy(alpha = 0.6f), modifier = Modifier.size(18.dp).wrapContentSize().size(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.sized(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.chevronRight, 13f)),
        )
    }
}

/**
 * An enrolled class on My Progress: course and section beside the grade ring, then
 * each category that counts, opening the full class page — iOS `ClassCard`.
 */
@Composable
private fun ClassCard(grade: ClassGrade, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().lyceumPress(onClick = onClick).lyceumCard(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Eyebrow(grade.sectionName, color = Theme.accentText)
                Text(grade.courseTitle, style = serif(18, FontWeight.SemiBold), maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            GradeRing(grade.currentGrade, size = 68.dp, lineWidth = 6.dp)
        }
        val rows = grade.breakdown
        if (rows.isNotEmpty()) {
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(Theme.line))
            // iOS's LazyVGrid: 10 pt between its rows (the card's 14 is between sections).
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { rows.chunked(3).forEach { line ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    line.forEach { row ->
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(row.label, style = ui(12).copy(color = Theme.inkSoft), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                acctPct(row.pct),
                                style = ui(16, FontWeight.SemiBold).copy(color = Theme.grade(row.pct), fontFeatureSettings = "tnum"),
                            )
                        }
                    }
                    repeat(3 - line.size) { Spacer(Modifier.weight(1f)) }
                }
            } }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Grade, homework & quizzes", style = ui(14, FontWeight.SemiBold).copy(color = Theme.link))
            Icon(
                com.timpsonlyceum.lyceum.ui.components.SfGlyphs.chevronRight, contentDescription = null,
                tint = Theme.link, modifier = Modifier.size(16.dp).wrapContentSize().size(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.sized(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.chevronRight, 12f)),
            )
        }
    }
}
