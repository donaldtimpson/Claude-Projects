package com.timpsonlyceum.lyceum.ui

import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.ui.graphs.accountRoutes
import com.timpsonlyceum.lyceum.ui.graphs.coursesRoutes
import com.timpsonlyceum.lyceum.ui.graphs.drillsRoutes
import com.timpsonlyceum.lyceum.ui.graphs.lectureRoutes
import com.timpsonlyceum.lyceum.ui.screens.CelebrationToast
import com.timpsonlyceum.lyceum.ui.screens.SplashScreen
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.ui

// One place for navigation, like iOS Sources/Views/Navigation.swift: the tabs and
// every route the app pushes. Each area registers its own destinations in
// ui/graphs/*Routes.kt; any screen can push any route by its string (a course page
// linking to a lecture, a problem set to its homework).

/**
 * Route names. Plain strings, because several carry ids. Anything that isn't a
 * string id (an assignment, a syllabus's Markdown) travels through [NavPayloads].
 */
object Routes {
    // Tab roots
    const val COURSES = "courses"
    const val REVIEW = "review"
    const val DRILLS = "drills"
    const val PROGRESS = "progress"
    val tabRoots = setOf(COURSES, REVIEW, DRILLS, PROGRESS)

    // Courses
    const val CATEGORY = "category/{slug}/{name}"
    fun category(slug: String, name: String) = "category/$slug/${name.encodeArg()}"

    const val COURSE = "course/{courseId}"
    fun course(id: String) = "course/$id"

    const val SYLLABUS = "syllabus/{key}"
    fun syllabus(title: String, markdown: String) = "syllabus/${NavPayloads.put(title to markdown)}"

    const val MAP = "map"
    const val SCHOLARS = "scholars"
    const val SCHOLAR = "scholar/{handle}"
    fun scholar(handle: String) = "scholar/${handle.encodeArg()}"

    // Lecture and its work
    const val LECTURE = "lecture/{courseId}/{videoId}?start={start}"
    fun lecture(courseId: String, videoId: String, startSeconds: Int? = null) =
        "lecture/$courseId/$videoId" + (startSeconds?.let { "?start=$it" } ?: "")

    const val COURSE_TEST = "coursetest/{courseId}/{title}"
    fun courseTest(courseId: String, title: String) = "coursetest/$courseId/${title.encodeArg()}"

    const val COURSE_REVIEW = "coursereview/{courseId}/{title}"
    fun courseReview(courseId: String, title: String) = "coursereview/$courseId/${title.encodeArg()}"

    const val PROBLEM_SET = "problemset/{courseId}/{problemSetId}?title={title}"
    /** [title] shows in the bar before the set loads, as iOS's ProblemSetRoute carries it. */
    fun problemSet(courseId: String, id: String, title: String? = null) =
        "problemset/$courseId/$id" + (title?.let { "?title=${it.encodeArg()}" } ?: "")

    // Account
    /** Navigate here for the generic sign-in; [signIn] says why (iOS `AuthSheet(reason:)`). */
    const val SIGN_IN = "signin"
    const val SIGN_IN_PATTERN = "signin?reason={reason}"
    fun signIn(reason: String?) = SIGN_IN + (reason?.let { "?reason=${it.encodeArg()}" } ?: "")
    const val SETTINGS = "settings"
    const val ACHIEVEMENTS = "achievements"
    const val CLASS = "class/{sectionId}/{sectionName}/{courseTitle}"
    fun classHub(sectionId: String, sectionName: String, courseTitle: String) =
        "class/$sectionId/${sectionName.encodeArg()}/${courseTitle.ifEmpty { "-" }.encodeArg()}"

    const val ASSIGNMENT = "assignment/{key}"
    /** [payload] is an `AssignmentPayload` (the assignment plus its course). */
    fun assignment(payload: Any) = "assignment/${NavPayloads.put(payload)}"
}

/**
 * Objects passed to a route that a string can't carry. Kept in memory for the
 * session — the same lifetime as a pushed iOS route value.
 */
object NavPayloads {
    private val map = HashMap<String, Any>()
    private var next = 0
    @Synchronized fun put(value: Any): String = "p${next++}".also { map[it] = value }
    @Synchronized fun get(key: String?): Any? = key?.let { map[it] }
}

/** Percent-encodes text for a route. Navigation decodes arguments itself. */
fun String.encodeArg(): String = android.net.Uri.encode(this)
/** A route argument as Navigation hands it over — already decoded, so not decoded again
 *  (a second decode crashed on a literal "%" and turned "+" into a space). */
fun decodeArg(raw: String?): String = raw.orEmpty()

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val Tabs = listOf(
    // "Courses" and "Progress" match the web nav's names. iOS tab bars draw each symbol's
    // .fill variant at ~24 pt, selected or not; these are drawn to match.
    Tab(Routes.COURSES, "Courses", com.timpsonlyceum.lyceum.ui.components.SfGlyphs.booksVertical),
    Tab(Routes.REVIEW, "Review", com.timpsonlyceum.lyceum.ui.components.SfGlyphs.stack3dUpFill),
    Tab(Routes.DRILLS, "Drills", com.timpsonlyceum.lyceum.ui.components.SfGlyphs.strengthTraining),
    Tab(Routes.PROGRESS, "Progress", com.timpsonlyceum.lyceum.ui.components.SfGlyphs.chartUptrendAxes),
)

@Composable
fun LyceumApp() {
    val auth: AuthViewModel = viewModel()
    val loading by auth.loading.collectAsStateCompat()
    val nav = rememberNavController()

    // Replay any writes stranded from a previous offline session, once on launch.
    LaunchedEffect(Unit) { com.timpsonlyceum.lyceum.offline.WriteQueue.flush() }

    val link by DeepLinks.pending.collectAsStateCompat()

    if (loading) {
        SplashScreen()
        return
    }
    // Screens draw under the status bar (their leather runs up behind it), so the
    // scaffold only reserves the bottom bar.
    Scaffold(
        containerColor = Theme.page,
        contentWindowInsets = WindowInsets(0),
        // A running review hides the tab bar, as iOS does (TabBarVisibility).
        bottomBar = { if (!com.timpsonlyceum.lyceum.ui.components.TabBarVisibility.hidden) LyceumBottomBar(nav) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            NavHost(navController = nav, startDestination = Routes.COURSES) {
                coursesRoutes(nav, auth)
                lectureRoutes(nav, auth)
                accountRoutes(nav, auth)
                drillsRoutes(nav, auth)
            }
            CelebrationToast()
        }
        LaunchedEffect(link) {
            link?.let {
                DeepLinks.follow(nav, it)
                DeepLinks.consumed()
            }
        }
    }
}

@Composable
private fun <T> kotlinx.coroutines.flow.StateFlow<T>.collectAsStateCompat() = collectAsState()

/** Switch to a tab, keeping each tab's own stack (iOS keeps a NavigationPath per tab). */
fun NavHostController.selectTab(route: String) {
    navigate(route) {
        popUpTo(graph.startDestinationId) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun LyceumBottomBar(nav: NavHostController) {
    val entry by nav.currentBackStackEntryAsState()
    // The tab a pushed screen belongs to is whichever root sits at the bottom of the
    // current stack segment; we track it as the last tab root on the back stack.
    val stack by nav.currentBackStack.collectAsStateCompat()
    val currentTab = stack.lastOrNull { it.destination.route in Routes.tabRoots }?.destination?.route
        ?: entry?.destination?.hierarchy?.firstOrNull()?.route
    // While a confirmation or alert is up, iOS greys its tint: the selected tab loses its
    // colour (sampled from the simulator). The same here, so both read alike.
    val dimmed = com.timpsonlyceum.lyceum.ui.components.SystemDim.count > 0
    val dark = com.timpsonlyceum.lyceum.ui.theme.ThemeState.dark
    val selectedInk = if (!dimmed) Theme.link else androidx.compose.ui.graphics.Color(if (dark) 0xFF877C7B else 0xFF7A7977)
    val pill = if (!dimmed) Theme.tint else androidx.compose.ui.graphics.Color(if (dark) 0xFF311716 else 0xFFE8E5E0)
    NavigationBar(containerColor = Theme.card, contentColor = Theme.ink, tonalElevation = 0.dp) {
        Tabs.forEach { tab ->
            val selected = currentTab == tab.route
            NavigationBarItem(
                selected = selected,
                onClick = {
                    if (selected) {
                        // Tapping the current tab pops to its root, as on iOS.
                        nav.popBackStack(tab.route, inclusive = false)
                    } else {
                        nav.selectTab(tab.route)
                    }
                },
                // Each glyph keeps its own iOS box, centred on one line, so the labels under
                // the taller and shorter glyphs still line up.
                icon = {
                    androidx.compose.foundation.layout.Box(Modifier.height(24.dp), contentAlignment = Alignment.Center) {
                        Icon(tab.icon, contentDescription = null, modifier = Modifier.wrapContentSize(unbounded = true))
                    }
                },
                // iOS's tab bar: the selected tab in the link ink, the others in plain ink, one weight.
                label = { Text(tab.label, style = ui(12, FontWeight.Medium).copy(color = if (selected) selectedInk else Theme.ink)) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = selectedInk,
                    selectedTextColor = selectedInk,
                    unselectedIconColor = Theme.ink,
                    unselectedTextColor = Theme.ink,
                    indicatorColor = pill,
                ),
            )
        }
    }
}

