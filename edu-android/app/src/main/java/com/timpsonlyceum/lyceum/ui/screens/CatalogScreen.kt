package com.timpsonlyceum.lyceum.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Route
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.model.*
import com.timpsonlyceum.lyceum.net.Repository
import com.timpsonlyceum.lyceum.ui.Routes
import com.timpsonlyceum.lyceum.ui.components.*
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.abs

/**
 * The Courses tab — the app's front door, signed in or not (a port of iOS
 * LearnView). Announcements, then (signed in) the Up next carousel, Currently
 * Teaching, Browse by Category, and All Courses.
 *
 * Search is hybrid, as on iOS: course and category titles filter instantly from
 * what is already loaded, while the lecture search needs the server (it reads
 * notes and transcripts) and fills in underneath after a debounce.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(auth: AuthViewModel, nav: NavHostController) {
    val user by auth.user.collectAsState()
    val scope = rememberCoroutineScope()

    // Seeded from the last load, so coming back from a course lands on the same
    // page at the same scroll position instead of a spinner.
    var courses by remember { mutableStateOf(CatalogCache.courses) }
    var categories by remember { mutableStateOf(CatalogCache.categories) }
    var announcements by remember { mutableStateOf(CatalogCache.announcements) }
    var continueWatching by remember { mutableStateOf(CatalogCache.continueWatching) }
    var loading by remember { mutableStateOf(courses.isEmpty()) }
    var failed by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }

    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<SearchResults?>(null) }
    var searching by remember { mutableStateOf(false) }
    var searchFocused by remember { mutableStateOf(false) }
    // The field is in use: the masthead keeps just the field.
    val searchMode = searchFocused || query.isNotEmpty()

    suspend fun loadCatalog() = coroutineScope {
        loading = courses.isEmpty()
        val c = async { runCatching { Repository.courses() }.getOrNull() }
        val cats = async { runCatching { Repository.categories() }.getOrNull() }
        val ann = async { runCatching { Repository.announcements() }.getOrNull() }
        c.await()?.let { courses = it.courses; failed = false } ?: run { if (courses.isEmpty()) failed = true }
        cats.await()?.let { categories = it.categories }
        ann.await()?.let { announcements = it.announcements }
        loading = false
        CatalogCache.courses = courses
        CatalogCache.categories = categories
        CatalogCache.announcements = announcements
    }

    suspend fun loadContinueWatching() {
        if (auth.user.value == null) {
            continueWatching = emptyList()
        } else {
            runCatching { Repository.progress() }.getOrNull()?.let { p ->
                continueWatching = p.inProgress.filter { it.nextLecture != null }.take(6)
            }
        }
        CatalogCache.continueWatching = continueWatching
    }

    LaunchedEffect(Unit) { loadCatalog() }
    LaunchedEffect(user?.id) { loadContinueWatching() }

    // Debounced server search. Re-running on every keystroke cancels the previous
    // effect, which is the debounce.
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.isEmpty()) {
            results = null
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(300)
        // Only the current query may write. runCatching would also swallow the
        // CancellationException of a superseded keystroke, so a slow earlier request
        // ("ve") could land after "vector" and replace its hits with nothing.
        val found = try {
            Repository.search(q)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            SearchResults()
        }
        kotlinx.coroutines.yield()   // throws if this query was superseded meanwhile
        results = found
        searching = false
    }

    val focusManager = LocalFocusManager.current
    // iOS .scrollDismissesKeyboard(.immediately): a drag puts the keyboard away.
    val dismissOnDrag = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && abs(available.y) > 2f) focusManager.clearFocus()
                return Offset.Zero
            }
        }
    }

    val currentCourses = courses.filter { it.isCurrent }

    // The map and the board are public and live in the web's nav drawer; here they
    // hang off the home tab, reachable signed out.
    ChromeScreen(
        title = "Courses",
        actions = listOf(
            ChromeAction(Icons.Outlined.Route, "Course Map") { nav.navigate(Routes.MAP) },
            ChromeAction(Icons.Outlined.EmojiEvents, "Hall of Scholars") { nav.navigate(Routes.SCHOLARS) },
        ),
    ) {
        val pull = rememberPullToRefreshState()
        val inset = LocalChromeInset.current
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = {
                scope.launch {
                    refreshing = true
                    loadCatalog()
                    loadContinueWatching()
                    refreshing = false
                }
            },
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
            Column(
                Modifier
                    .fillMaxSize()
                    .background(Theme.page)
                    .nestedScroll(dismissOnDrag)
                    .verticalScroll(rememberScrollState()),
            ) {
                Masthead(overlap = if (!searchMode && !loading && continueWatching.isNotEmpty()) 40.dp else 0.dp) {
                    AnimatedVisibility(
                        visible = !searchMode,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            GiltEyebrow("The Timpson Lyceum")
                            Text(
                                greeting(user),
                                style = serif(30, FontWeight.Bold).copy(color = Leather.onLeather, lineHeight = 34.sp),
                            )
                            Text(
                                when {
                                    user == null -> "Lectures, notes, quizzes, and drills from a real classroom, free."
                                    currentCourses.isEmpty() -> "Pick up where you left off, or start something new."
                                    else -> "${currentCourses.size} course${if (currentCourses.size == 1) "" else "s"} in session this term."
                                },
                                style = serif(16).copy(color = Leather.onLeatherSoft, fontStyle = FontStyle.Italic),
                                modifier = Modifier.padding(bottom = 16.dp),
                            )
                        }
                    }
                    LeatherSearchField(
                        prompt = "Search courses & lectures",
                        text = query,
                        onTextChange = { query = it },
                        focused = searchFocused,
                        onFocusChange = { searchFocused = it },
                    )
                }
                when {
                    query.isNotEmpty() -> SearchResultsBody(
                        query = query,
                        courses = courses,
                        categories = categories,
                        lectureHits = results?.lectures.orEmpty(),
                        searching = searching,
                        nav = nav,
                    )
                    loading -> Box(Modifier.fillMaxWidth().padding(top = 60.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Theme.link)
                    }
                    failed -> LoadFailed(
                        title = "Couldn't load courses",
                        onRetry = { scope.launch { loadCatalog() } },
                        modifier = Modifier.padding(top = 24.dp),
                    )
                    else -> Column(Modifier.padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (continueWatching.isNotEmpty()) {
                            ContinueCarousel(
                                continueWatching,
                                Modifier.then(if (searchMode) Modifier.padding(top = 12.dp) else Modifier.pullUp(40.dp)),
                            ) { item, next -> nav.navigate(Routes.lecture(item.id, next.id)) }
                        }
                        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (announcements.isNotEmpty()) {
                                SectionTitle("Announcements")
                                announcements.forEach { AnnouncementCard(it) }
                            }
                            if (currentCourses.isNotEmpty()) {
                                SectionTitle("Currently Teaching")
                                CodexList(currentCourses, dividerInset = 122.dp) { c ->
                                    CourseRow(c) { nav.navigate(Routes.course(c.id)) }
                                }
                            }
                            if (categories.isNotEmpty()) {
                                SectionTitle("Browse by Category")
                                CodexList(categories, dividerInset = 122.dp) { cat ->
                                    CategoryRow(cat) { nav.navigate(Routes.category(cat.slug, cat.name)) }
                                }
                            }
                            SectionTitle("All Courses")
                            CodexList(courses, dividerInset = 122.dp) { c ->
                                CourseRow(c) { nav.navigate(Routes.course(c.id)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The last catalog load, for the session (iOS keeps the tab's view alive instead). */
private object CatalogCache {
    var courses: List<CourseListItem> = emptyList()
    var categories: List<CategoryItem> = emptyList()
    var announcements: List<Announcement> = emptyList()
    var continueWatching: List<CourseProgressItem> = emptyList()
}

private fun greeting(user: AuthUser?): String {
    val name = user?.name?.trim()?.split(" ")?.firstOrNull()?.takeIf { it.isNotEmpty() }
        ?: return "Welcome to the Lyceum."
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val part = if (hour < 12) "Good morning" else if (hour < 17) "Good afternoon" else "Good evening"
    return "$part, $name."
}

// MARK: Up next

@Composable
private fun ContinueCarousel(
    items: List<CourseProgressItem>,
    modifier: Modifier = Modifier,
    onOpen: (CourseProgressItem, NextLecture) -> Unit,
) {
    val state = rememberLazyListState()
    LazyRow(
        // The bottom padding is room for the cards' shadow, not space in the layout.
        modifier.fillMaxWidth().layout { m, c ->
            val p = m.measure(c)
            layout(p.width, p.height - 12.dp.roundToPx()) { p.place(0, 0) }
        },
        state = state,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        // Cards come to rest against the leading edge, as iOS .viewAligned does (Compose snaps to the centre by default).
        flingBehavior = rememberSnapFlingBehavior(state, androidx.compose.foundation.gestures.snapping.SnapPosition.Start),
    ) {
        itemsIndexed(items.filter { it.nextLecture != null }, key = { _, it -> it.id }) { index, item ->
            // iOS .scrollTransition: cards easing off the edge shrink and fade a touch.
            val phase by remember {
                derivedStateOf {
                    val info = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
                        ?: return@derivedStateOf 0f
                    val start = state.layoutInfo.viewportStartOffset + state.layoutInfo.beforeContentPadding
                    val end = state.layoutInfo.viewportEndOffset - state.layoutInfo.afterContentPadding
                    val over = maxOf(start - info.offset, info.offset + info.size - end, 0)
                    (over.toFloat() / info.size).coerceIn(0f, 1f)
                }
            }
            ContinueCard(
                item, item.nextLecture!!,
                Modifier.graphicsLayer {
                    val s = 1f - 0.06f * phase
                    scaleX = s; scaleY = s
                    alpha = 1f - 0.2f * phase
                },
            ) { onOpen(item, item.nextLecture) }
        }
    }
}

/**
 * Continue Watching: the next unwatched lecture of a course in progress, as a
 * poster: the lecture's frame with a play button, then the course and how far along.
 */
@Composable
private fun ContinueCard(item: CourseProgressItem, next: NextLecture, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .width(300.dp)
            .lyceumPress(16.dp, onClick = onClick)
            .shadow(14.dp, shape, ambientColor = Color(0x2E2A0A0A), spotColor = Color(0x2E2A0A0A))
            .clip(shape)
            .background(Theme.card)
            .border(0.75.dp, Theme.line, shape),
    ) {
        Box(Modifier.size(width = 300.dp, height = (300 * 9 / 16).dp).background(Theme.tint)) {
            AsyncImage(
                model = next.thumbnailUrl, contentDescription = null,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            )
            Row(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .clip(CircleShape)
                    .background(Color(0xCC2A2522))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                Text("Up next", style = ui(12, FontWeight.SemiBold).copy(color = Color.White))
            }
        }
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                item.title.uppercase(),
                style = ui(11, FontWeight.SemiBold).copy(color = Theme.accentText, letterSpacing = 0.9.sp),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                displayTitle(next.title),
                style = serif(16.5f, FontWeight.SemiBold).copy(color = Theme.ink),
                minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GiltBar(item.fraction, Modifier.weight(1f), height = 6.dp)
                Text(
                    "${item.watchedCount} of ${item.totalCount}",
                    style = ui(12, FontWeight.Medium).copy(color = Theme.inkSoft, fontFeatureSettings = "tnum"),
                )
            }
        }
    }
}

// MARK: Search (instant local filter + server-backed lecture search)

@Composable
private fun SearchResultsBody(
    query: String,
    courses: List<CourseListItem>,
    categories: List<CategoryItem>,
    lectureHits: List<LectureHit>,
    searching: Boolean,
    nav: NavHostController,
) {
    val q = query.trim().lowercase()
    val courseHits = if (q.isEmpty()) emptyList() else courses.filter { it.title.lowercase().contains(q) }
    val categoryHits = if (q.isEmpty()) emptyList() else categories.filter { it.name.lowercase().contains(q) }

    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (courseHits.isNotEmpty()) {
            SectionTitle("Courses")
            CodexList(courseHits, dividerInset = 122.dp) { c ->
                CourseRow(c, highlight = query) { nav.navigate(Routes.course(c.id)) }
            }
        }
        if (categoryHits.isNotEmpty()) {
            SectionTitle("Categories")
            CodexList(categoryHits, dividerInset = 122.dp) { cat ->
                CategoryRow(cat, highlight = query) { nav.navigate(Routes.category(cat.slug, cat.name)) }
            }
        }
        // Deep search across lecture notes/transcripts — needs the server, so it
        // fills in after the instant local results above.
        if (searching || lectureHits.isNotEmpty()) {
            SectionTitle("In Lectures")
            if (searching) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = Theme.inkSoft, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Searching lectures…", style = ui(14).copy(color = Theme.inkSoft))
                }
            } else {
                CodexList(lectureHits) { hit ->
                    LectureHitRow(hit) { nav.navigate(Routes.lecture(hit.courseId, hit.videoId, hit.startSeconds)) }
                }
            }
        }
        if (courseHits.isEmpty() && categoryHits.isEmpty() && lectureHits.isEmpty() && !searching) {
            Text(
                "No results for “$query”.",
                style = serif(16).copy(color = Theme.inkSoft, textAlign = TextAlign.Center),
                modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
            )
        }
    }
}

@Composable
private fun LectureHitRow(hit: LectureHit, onClick: () -> Unit) {
    Column(Modifier.lyceumRow(onClick = onClick).codexRow(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            displayTitle(hit.title),
            style = serif(17, FontWeight.SemiBold).copy(color = Theme.ink),
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        // The course title gives way; the jump time always shows (iOS LearnView's HStack).
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                hit.courseTitle,
                style = ui(13).copy(color = Theme.inkSoft),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            hit.startSeconds?.let { t ->
                Text("· jump to ${formatDuration(t)}", style = ui(13).copy(color = Theme.link), maxLines = 1, softWrap = false)
            }
        }
        val snippet = hit.snippet
        if (!snippet.isNullOrEmpty()) {
            Column(Modifier.padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Eyebrow("From transcript")
                Text(
                    highlightedSnippet(snippet),
                    style = serif(15).copy(color = Theme.inkSoft),
                    maxLines = 3, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The server marks matches with [[hl]]…[[/hl]]; show them in ink, semibold. */
private fun highlightedSnippet(s: String) = buildAnnotatedString {
    var rest = s
    while (true) {
        val open = rest.indexOf("[[hl]]")
        if (open < 0) break
        append(rest.substring(0, open))
        rest = rest.substring(open + 6)
        val close = rest.indexOf("[[/hl]]")
        withStyle(SpanStyle(color = Theme.ink, fontWeight = FontWeight.SemiBold)) {
            append(if (close >= 0) rest.substring(0, close) else rest)
        }
        rest = if (close >= 0) rest.substring(close + 7) else ""
    }
    append(rest)
}
