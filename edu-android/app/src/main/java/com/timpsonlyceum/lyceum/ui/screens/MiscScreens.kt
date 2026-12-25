package com.timpsonlyceum.lyceum.ui.screens

import com.timpsonlyceum.lyceum.ui.theme.iosShadow
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.model.*
import com.timpsonlyceum.lyceum.net.Repository
import com.timpsonlyceum.lyceum.ui.components.*
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.ThemeState
import com.timpsonlyceum.lyceum.ui.theme.display
import com.timpsonlyceum.lyceum.ui.theme.lyceumCard
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui
import kotlinx.coroutines.launch

/** "25,850" — iOS `Int.formatted()`. */
internal fun Int.grouped(): String = String.format("%,d", this)

// MARK: - Hall of Scholars

/**
 * The Hall of Scholars: the web /leaderboard (iOS ScholarsView). Your standing,
 * the board with metal rank discs, and how standing is earned. Every row opens
 * that scholar's profile. The board is public; only claiming a place needs an account.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScholarsScreen(
    auth: AuthViewModel,
    onBack: (() -> Unit)? = null,
    onOpenScholar: (String) -> Unit = {},
    onSignIn: () -> Unit,
) {
    val user by auth.user.collectAsState()
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf(ScholarsCache.entries) }
    var scoring by remember { mutableStateOf(ScholarsCache.scoring) }
    var loading by remember { mutableStateOf(entries.isEmpty()) }
    var failed by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }

    suspend fun load() {
        runCatching { Repository.leaderboard() }
            .onSuccess {
                entries = it.scholars; scoring = it.scoring; failed = false
                ScholarsCache.entries = it.scholars; ScholarsCache.scoring = it.scoring
            }
            .onFailure { failed = true }
        loading = false
    }
    LaunchedEffect(Unit) { load() }

    val myIndex = user?.id?.let { id -> entries.indexOfFirst { it.scholar.userId == id } }?.takeIf { it >= 0 }

    ChromeScreen(title = "Hall of Scholars", onBack = onBack) {
        when {
            loading && entries.isEmpty() -> LoadingLeather()
            failed && entries.isEmpty() -> LoadFailed(
                title = "Couldn't load the Hall",
                onRetry = { scope.launch { load() } },
                modifier = Modifier.chromeTopPadding(),
            )
            else -> {
                val pull = rememberPullToRefreshState()
                val inset = LocalChromeInset.current
                PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = { scope.launch { refreshing = true; load(); refreshing = false } },
                    state = pull,
                    indicator = {
                        PullToRefreshDefaults.Indicator(
                            state = pull, isRefreshing = refreshing, containerColor = Theme.card, color = Theme.link,
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = inset),
                        )
                    },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Column(Modifier.fillMaxSize().background(Theme.page).verticalScroll(rememberScrollState())) {
                        Masthead(overlap = 0.dp) { Podium(entries, onOpenScholar) }
                        Column(
                            Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SectionTitle("Your Standing")
                            when {
                                myIndex != null -> StandingCard(entries[myIndex].scholar, myIndex + 1, entries.size, highlighted = true)
                                user != null -> EmptyNote("You're not on the board yet. Watch a lecture or take a quiz and you'll claim your place in the Hall.")
                                // The ranking is public; only claiming a place needs an account.
                                else -> Box(Modifier.fillMaxWidth().lyceumCard()) {
                                    SignInPrompt(
                                        message = "Sign in to earn a place in the Hall of Scholars.",
                                        actionTitle = "Sign in",
                                        onSignIn = onSignIn,
                                    )
                                }
                            }
                            if (entries.size > 3) {
                                SectionTitle("The Hall")
                                Codex(dividerInset = 56.dp) {
                                    entries.forEachIndexed { i, entry ->
                                        if (i >= 3) row {
                                            ScholarRow(entry, i + 1, isMe = i == myIndex) { onOpenScholar(entry.scholar.handle) }
                                        }
                                    }
                                }
                            }
                            if (entries.any { it.isHouse }) {
                                Row(Modifier.padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(
                                        com.timpsonlyceum.lyceum.ui.components.SfGlyphs.buildingColumns, contentDescription = null, tint = Theme.inkSoft,
                                        modifier = Modifier.padding(top = 2.dp).size(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.sized(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.buildingColumns, 12.5f)),
                                    )
                                    Text(
                                        "House scholars are great minds of the past who set the pace. They aren't real students.",
                                        style = ui(12.5f).copy(color = Theme.inkSoft),
                                    )
                                }
                            }
                            ScoringSection(scoring)
                        }
                    }
                }
            }
        }
    }
}

private object ScholarsCache {
    var entries: List<ScholarEntry> = emptyList()
    var scoring: ScoringRules? = null
}

/** The top three on a podium, first place raised in the middle. */
@Composable
private fun Podium(entries: List<ScholarEntry>, onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            GiltEyebrow("Hall of Scholars")
            Text(
                "Ranked by standing, shown only by chosen handle.",
                style = serif(15).copy(color = Leather.onLeatherSoft, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center),
            )
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (i in listOf(1, 0, 2)) {
                if (i < entries.size) {
                    PodiumPlace(entries[i], i + 1, Modifier.weight(1f).clickable { onOpen(entries[i].scholar.handle) })
                }
            }
        }
    }
}

@Composable
private fun PodiumPlace(entry: ScholarEntry, rank: Int, modifier: Modifier) {
    val height = when (rank) { 1 -> 74.dp; 2 -> 52.dp; else -> 38.dp }
    Column(
        modifier.semantics(mergeDescendants = true) {
            contentDescription = "Rank $rank, ${entry.scholar.handle}, ${entry.scholar.standing} standing"
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        RankMedal(rank, if (rank == 1) 50.dp else 42.dp)
        Text(
            entry.scholar.handle, style = serif(14.5f, FontWeight.SemiBold).copy(color = Leather.onLeather),
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(
            entry.scholar.standing.grouped(),
            style = ui(13, FontWeight.SemiBold).copy(color = Leather.giltText, fontFeatureSettings = "tnum"),
        )
        // The step itself.
        Box(Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.04f)))),
            )
            // iOS lays the gilt rim over the step unclipped: a straight line across its full width.
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(1.dp).alpha(0.7f).background(Gilt.bar))
            Text("$rank", style = display(20).copy(color = Leather.onLeather.copy(alpha = 0.35f)))
        }
    }
}

@Composable
private fun ScoringSection(s: ScoringRules?) {
    SectionTitle("How Standing Is Earned")
    Column(Modifier.fillMaxWidth().lyceumCard(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Values come from the server with the board, so they match the totals.
        Rule("+${s?.lecture ?: 10}", "for every lecture you watch")
        Rule("+${s?.quizPerCorrect ?: 1}", "per correct quiz answer (your best attempt counts, so retrying only helps)")
        Rule("+${s?.testPerCorrect ?: 2}", "per correct answer on a course test (best attempt)")
        Rule("+${s?.completion ?: 250}", "for finishing a course: every lecture watched, quizzes and test passed")
        Rule("+${s?.badgeMin ?: 25}–${s?.badgeMax ?: 500}", "for each achievement, by tier (Bronze to Platinum)")
        Text(
            "Because quizzes count your best attempt, there's nothing to gain from looking up answers. Standing rewards mastering the material.",
            style = serif(15).copy(color = Theme.inkSoft),
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
private fun Rule(points: String, label: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            points, style = ui(15, FontWeight.Bold).copy(color = Theme.ink, fontFeatureSettings = "tnum"),
            modifier = Modifier.width(78.dp).padding(top = 1.dp),
        )
        Text(label, style = serif(16).copy(color = Theme.inkSoft), modifier = Modifier.weight(1f))
    }
}

/** One scholar on the board: rank disc, handle, standing. */
@Composable
private fun ScholarRow(entry: ScholarEntry, rank: Int, isMe: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .lyceumRow(onClick = onClick)
            .background(if (isMe) Theme.accentText.copy(alpha = 0.07f) else Color.Transparent)
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RankDisc(rank)
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                entry.scholar.handle,
                style = serif(17, if (isMe) FontWeight.Bold else FontWeight.Medium).copy(color = Theme.ink),
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
            )
            if (isMe) Pill("You", PillTone.Accent)
            if (entry.isHouse) {
                com.timpsonlyceum.lyceum.ui.components.SfIcon(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.buildingColumns, 12f, Theme.inkSoft, contentDescription = "House scholar")
            }
        }
        Text(
            entry.scholar.standing.grouped(),
            style = ui(16, FontWeight.SemiBold).copy(
                color = if (entry.scholar.standing > 0) Theme.ink else Theme.inkSoft,
                fontFeatureSettings = "tnum",
            ),
        )
        Icon(
            com.timpsonlyceum.lyceum.ui.components.SfGlyphs.chevronRight, contentDescription = null,
            tint = Theme.inkSoft.copy(alpha = 0.6f), modifier = Modifier.size(18.dp).wrapContentSize().size(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.sized(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.chevronRight, 12f)),
        )
    }
}

/** A struck medal for the podium: metal face, darker rim, the rank in Cinzel. */
@Composable
fun RankMedal(rank: Int, size: Dp = 44.dp) {
    val (light, dark) = when (rank) {
        1 -> Color(0xFFF6E39C) to Color(0xFFA8801F)
        2 -> Color(0xFFF1F2F4) to Color(0xFF8E9196)
        else -> Color(0xFFF0C08E) to Color(0xFF8C5528)
    }
    Box(
        Modifier
            .size(size)
            .iosShadow(Color.Black.copy(alpha = 0.35f), blur = 4.dp, y = 2.dp, circle = true)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(light, dark))),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .padding(size * 0.1f)
                .fillMaxSize()
                .border(1.2.dp, Brush.linearGradient(listOf(dark, light)), CircleShape),
        )
        Text("$rank", style = display(size.value * 0.38f).copy(color = Color(0xFF3A2508).copy(alpha = 0.85f)))
    }
}

/**
 * Gold, silver and bronze discs for the top three (same metals in both themes);
 * a plain numeral for everyone else.
 */
@Composable
private fun RankDisc(rank: Int) {
    val metal = when (rank) {
        1 -> Color(0xFFD4A72C)
        2 -> Color(0xFFB5B7BB)
        3 -> Color(0xFFB9773F)
        else -> null
    }
    if (metal != null) {
        Box(
            Modifier.size(30.dp).clip(CircleShape).background(metal).border(1.dp, Color.Black.copy(alpha = 0.15f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("$rank", style = ui(14, FontWeight.Bold).copy(color = Color(0xFF2A1A08)))
        }
    } else {
        Text(
            "$rank",
            style = ui(15, FontWeight.Medium).copy(color = Theme.inkSoft, fontFeatureSettings = "tnum", textAlign = TextAlign.Center),
            modifier = Modifier.width(30.dp),
        )
    }
}

/**
 * A scholar's standing: total, rank, and a bar split into where it came from
 * (lectures, quizzes, completion, badges), with the app's metals and inks.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StandingCard(
    scholar: Scholar,
    rank: Int,
    total: Int,
    highlighted: Boolean = false,
    /** Off on a profile, whose page title is already the handle. */
    showHandle: Boolean = true,
) {
    val dark = ThemeState.dark
    fun c(l: Long, d: Long) = Color(if (dark) d else l)
    val segments = listOf(
        Triple("Lectures", scholar.lectures, c(0xFF9A2828, 0xFFC4554E)),
        Triple("Quizzes", scholar.quizPts, c(0xFFC9962A, 0xFFD9AD45)),
        Triple("Completion", scholar.completions, c(0xFF8C5528, 0xFFB97B48)),
        Triple("Badges", scholar.badgePts, c(0xFF5A4F46, 0xFFA8977E)),
    )
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (highlighted) Modifier.border(1.5.dp, Theme.ornament, shape) else Modifier)
            .lyceumCard(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (showHandle) Text(scholar.handle, style = serif(20, FontWeight.Bold).copy(color = Theme.ink))
                Text(
                    "Rank #$rank of $total",
                    style = if (showHandle) ui(13).copy(color = Theme.inkSoft) else ui(15, FontWeight.SemiBold).copy(color = Theme.ink),
                    modifier = Modifier.padding(top = if (showHandle) 0.dp else 8.dp),
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(scholar.standing.grouped(), style = ui(26, FontWeight.Bold).copy(color = Theme.ink, fontFeatureSettings = "tnum"))
                Eyebrow("Standing")
            }
        }
        val sum = maxOf(1, segments.sumOf { it.second })
        BoxWithConstraints(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Theme.tint)) {
            val full = maxWidth
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                segments.filter { it.second > 0 }.forEach { (_, v, color) ->
                    Box(Modifier.fillMaxHeight().width(maxOf(3.dp, full * (v.toFloat() / sum))).background(color))
                }
            }
        }
        FlowRow(maxItemsInEachRow = 2, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            segments.forEach { (label, v, color) ->
                Row(
                    Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(color))
                    Text(label, style = ui(13).copy(color = Theme.inkSoft))
                    Text(v.grouped(), style = ui(13, FontWeight.SemiBold).copy(color = Theme.ink, fontFeatureSettings = "tnum"))
                }
            }
        }
    }
}

// MARK: - Course map

/**
 * The course map, as a phone should do it (iOS CourseMapView). Not a wall chart
 * of every course and edge — a lens: one course in focus, what feeds into it
 * above, what it opens up below, and a tap to walk to any neighbour. The
 * breadcrumb across the top carries the chain of courses that leads here.
 */
@Composable
fun CourseMapScreen(onBack: (() -> Unit)? = null, onOpenCourse: (String) -> Unit) {
    var courses by remember { mutableStateOf(MapCache.courses) }
    var links by remember { mutableStateOf(MapCache.links) }
    var loading by remember { mutableStateOf(courses.isEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    // Survives opening a course and coming back: the walk is the state worth keeping.
    var focusId by rememberSaveable { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }

    val byId = remember(courses) { courses.associateBy { it.id } }
    val charted = remember(courses, links) {
        links.flatMap { listOf(it.fromCourseId, it.toCourseId) }.toSet()
            .mapNotNull { byId[it] }.sortedBy { it.nodeLabel }
    }

    LaunchedEffect(Unit) {
        if (courses.isEmpty()) {
            runCatching { Repository.courseMap() }
                .onSuccess { res ->
                    courses = res.courses; links = res.links
                    MapCache.courses = res.courses; MapCache.links = res.links
                    error = null
                }
                .onFailure { error = it.message ?: "Couldn't reach the server." }
            loading = false
        }
        if (focusId == null && courses.isNotEmpty()) {
            // Open on what's being taught now — the student's own "you are here" —
            // preferring one that leads somewhere; else the best-connected course.
            val chartedIds = links.flatMap { listOf(it.fromCourseId, it.toCourseId) }.toSet()
            fun outDegree(id: String) = links.count { it.isRecommended && it.fromCourseId == id }
            val live = courses.filter { it.isCurrent == true && it.id in chartedIds }.maxByOrNull { outDegree(it.id) }
            focusId = live?.id ?: chartedIds.maxByOrNull { outDegree(it) }
        }
    }

    val graph = MapGraph(links, byId)
    val actions = if (charted.isEmpty()) emptyList() else listOf(
        ChromeAction(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.listBullet, "Jump to a course") { menuOpen = true },
    )

    ChromeScreen(title = "Course Map", onBack = onBack, actions = actions, masthead = false) {
        val focused = focusId?.let { byId[it] }
        Box(Modifier.fillMaxSize().background(Theme.page)) {
            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Theme.accentText)
                }
                error != null -> MapUnavailable(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.wifiSlash, "Couldn't load", error!!)
                focused != null -> AnimatedContent(
                    targetState = focused,
                    transitionSpec = {
                        (fadeIn(tween(280)) + scaleIn(tween(280), initialScale = 0.97f)) togetherWith fadeOut(tween(180))
                    },
                    label = "lens",
                ) { course ->
                    Lens(course, graph, focusId, onFocus = { focusId = it }, onOpenCourse = onOpenCourse)
                }
                else -> MapUnavailable(
                    com.timpsonlyceum.lyceum.ui.components.SfGlyphs.arrowTriangleBranch,
                    "No connections yet",
                    "Once courses are linked to one another, the map will show what leads where.",
                )
            }
            // The jump menu hangs from the bar's list button.
            Box(Modifier.align(Alignment.TopEnd).chromeTopPadding().padding(end = 12.dp)) {
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    modifier = Modifier.background(Theme.card),
                ) {
                    charted.forEach { c ->
                        DropdownMenuItem(
                            text = { Text(c.nodeLabel, style = ui(16).copy(color = Theme.ink)) },
                            leadingIcon = {
                                if (c.id == focusId) com.timpsonlyceum.lyceum.ui.components.SfIcon(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.checkmark, 17f, Theme.link)
                                else Spacer(Modifier.size(24.dp))
                            },
                            onClick = { menuOpen = false; focusId = c.id },
                        )
                    }
                }
            }
        }
    }
}

private object MapCache {
    var courses: List<MapCourse> = emptyList()
    var links: List<MapLink> = emptyList()
}

private enum class Direction { Parents, Children, Related }

private class MapGraph(val links: List<MapLink>, val byId: Map<String, MapCourse>) {
    fun neighbours(id: String, dir: Direction): List<MapCourse> {
        val ids = when (dir) {
            Direction.Parents -> links.filter { it.isRecommended && it.toCourseId == id }.map { it.fromCourseId }
            Direction.Children -> links.filter { it.isRecommended && it.fromCourseId == id }.map { it.toCourseId }
            Direction.Related -> links.filter { !it.isRecommended && (it.fromCourseId == id || it.toCourseId == id) }
                .map { if (it.fromCourseId == id) it.toCourseId else it.fromCourseId }
        }
        return ids.mapNotNull { byId[it] }.sortedBy { it.nodeLabel }
    }

    /**
     * Longest chain of prerequisites ending at [id]. Depth-first with a visited set,
     * which can't loop even if a cycle slipped in.
     */
    fun trail(id: String, seen: Set<String> = emptySet()): List<MapCourse>? {
        val course = byId[id] ?: return null
        if (id in seen) return null
        var best: List<MapCourse> = emptyList()
        for (parent in neighbours(id, Direction.Parents)) {
            val chain = trail(parent.id, seen + id)
            if (chain != null && chain.size > best.size) best = chain
        }
        return best + course
    }
}

@Composable
private fun Lens(
    course: MapCourse,
    graph: MapGraph,
    focusId: String?,
    onFocus: (String) -> Unit,
    onOpenCourse: (String) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .chromeTopPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        graph.trail(course.id)?.takeIf { it.size > 1 }?.let { Breadcrumb(it, focusId, onFocus) }

        val parents = graph.neighbours(course.id, Direction.Parents)
        val children = graph.neighbours(course.id, Direction.Children)
        val related = graph.neighbours(course.id, Direction.Related)

        LensGroup(
            if (parents.isEmpty()) "START HERE" else "BUILDS ON",
            "Nothing comes before this — it's a place to start.",
            parents, graph, glyph = true, onFocus = onFocus,
        )
        LensHero(course, onOpenCourse)
        LensGroup(
            "LEADS TO",
            "Nothing follows this one yet — it's the furthest step on this path so far.",
            children, graph, glyph = false, onFocus = onFocus,
        )
        if (related.isNotEmpty()) LensGroup("RELATED", "", related, graph, glyph = false, onFocus = onFocus)
    }
}

@Composable
private fun LensHero(course: MapCourse, onOpenCourse: (String) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .border(1.5.dp, Theme.ornament, RoundedCornerShape(14.dp))
            .lyceumCard(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(course.nodeLabel, style = serif(24, FontWeight.Bold).copy(color = Theme.ink))
                // Only when the full title says something the label doesn't.
                if (!course.title.startsWith(course.nodeLabel)) {
                    Text(course.title, style = ui(13).copy(color = Theme.inkSoft), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            // iOS's Spacer(minLength: 0) keeps the HStack's 8 pt spacing.
            Spacer(Modifier.width(0.dp))
            if (course.isCurrent == true) Pill("Live", PillTone.Accent)
        }
        Row(
            Modifier.clickable { onOpenCourse(course.id) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("Open this course", style = ui(15, FontWeight.SemiBold).copy(color = Theme.link))
            com.timpsonlyceum.lyceum.ui.components.SfIcon(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.arrowRight, 15f, Theme.link)
        }
    }
}

@Composable
private fun LensGroup(
    title: String,
    empty: String,
    list: List<MapCourse>,
    graph: MapGraph,
    glyph: Boolean,
    onFocus: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(title)
        if (list.isEmpty()) {
            if (empty.isNotEmpty()) Text(empty, style = serif(16).copy(color = Theme.inkSoft))
        } else {
            list.forEach { c -> NeighbourRow(c, graph.neighbours(c.id, Direction.Children).size) { onFocus(c.id) } }
            if (glyph) {
                Icon(
                    com.timpsonlyceum.lyceum.ui.components.SfGlyphs.arrowDown, contentDescription = null,
                    tint = Theme.ornament.copy(alpha = 0.8f),
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp).size(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.sized(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.arrowDown, 13f)),
                )
            }
        }
    }
}

@Composable
private fun NeighbourRow(c: MapCourse, opens: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().lyceumPress(onClick = onClick).lyceumCard(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(c.nodeLabel, style = serif(17, FontWeight.SemiBold).copy(color = Theme.ink))
            if (opens > 0) Text("opens $opens more", style = ui(13).copy(color = Theme.inkSoft))
        }
        if (c.isCurrent == true) Pill("Live", PillTone.Accent)
        com.timpsonlyceum.lyceum.ui.components.SfIcon(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.chevronRight, 13f, Theme.inkSoft, Modifier.size(20.dp).wrapContentSize())
    }
}

/** The chain of courses that leads to the focus; every step is tappable. */
@Composable
private fun Breadcrumb(trail: List<MapCourse>, focusId: String?, onFocus: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("THE WAY HERE", style = ui(12, FontWeight.SemiBold).copy(color = Theme.inkSoft, letterSpacing = 0.8.sp))
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            trail.forEachIndexed { i, c ->
                if (i > 0) {
                    com.timpsonlyceum.lyceum.ui.components.SfIcon(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.chevronRight, 12f, Theme.inkSoft, Modifier.size(14.dp).wrapContentSize())
                }
                val on = c.id == focusId
                Text(
                    c.nodeLabel,
                    style = ui(13).copy(color = if (on) Theme.onAccent else Theme.inkSoft),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (on) Theme.accent else Theme.card)
                        .then(if (on) Modifier else Modifier.border(1.dp, Theme.line, CircleShape))
                        .clickable { onFocus(c.id) }
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                )
            }
        }
    }
}

@Composable
private fun MapUnavailable(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, message: String) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = Theme.inkSoft, modifier = Modifier.size(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.sized(icon, 40f)))
        Spacer(Modifier.height(12.dp))
        Text(title, style = serif(20, FontWeight.SemiBold).copy(color = Theme.ink, textAlign = TextAlign.Center))
        Spacer(Modifier.height(6.dp))
        Text(message, style = serif(16).copy(color = Theme.inkSoft, textAlign = TextAlign.Center))
    }
}
