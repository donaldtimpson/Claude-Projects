package com.timpsonlyceum.lyceum.ui.graphs

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.model.Badge
import com.timpsonlyceum.lyceum.ui.NavPayloads
import com.timpsonlyceum.lyceum.ui.Routes
import com.timpsonlyceum.lyceum.ui.decodeArg
import com.timpsonlyceum.lyceum.ui.screens.*

/** A scholar's achievements (iOS pushes AchievementsView(badges:) from the profile). */
private const val SCHOLAR_BADGES = "scholarbadges/{key}"
private fun scholarBadges(badges: List<Badge>) = "scholarbadges/${NavPayloads.put(badges)}"

// The Courses tab: catalog, categories, a course, its syllabus, the course map,
// the Hall of Scholars and a scholar's page.
fun NavGraphBuilder.coursesRoutes(nav: NavHostController, auth: AuthViewModel) {
    composable(Routes.COURSES) { CatalogScreen(auth, nav) }
    composable(Routes.CATEGORY) { e ->
        CategoryScreen(
            slug = e.arguments?.getString("slug").orEmpty(),
            name = decodeArg(e.arguments?.getString("name")),
            onOpenCourse = { nav.navigate(Routes.course(it)) },
            onBack = { nav.popBackStack() },
        )
    }
    composable(Routes.COURSE) { e ->
        CourseScreen(courseId = e.arguments?.getString("courseId").orEmpty(), nav = nav, auth = auth)
    }
    composable(Routes.SYLLABUS) { e ->
        @Suppress("UNCHECKED_CAST")
        val payload = NavPayloads.get(e.arguments?.getString("key")) as? Pair<String, String>
        SyllabusScreen(payload?.first ?: "Syllabus", payload?.second.orEmpty()) { nav.popBackStack() }
    }
    composable(Routes.MAP) {
        CourseMapScreen(onBack = { nav.popBackStack() }) { id -> nav.navigate(Routes.course(id)) }
    }
    composable(Routes.SCHOLARS) {
        ScholarsScreen(
            auth,
            onBack = { nav.popBackStack() },
            onOpenScholar = { nav.navigate(Routes.scholar(it)) },
            onSignIn = { nav.navigate(Routes.signIn("Claim your place in the Hall of Scholars.")) },
        )
    }
    composable(Routes.SCHOLAR) { e ->
        ScholarProfileScreen(
            handle = decodeArg(e.arguments?.getString("handle")),
            auth = auth,
            onBack = { nav.popBackStack() },
            onOpenAchievements = { nav.navigate(scholarBadges(it)) },
        )
    }
    composable(SCHOLAR_BADGES) { e ->
        @Suppress("UNCHECKED_CAST")
        val badges = NavPayloads.get(e.arguments?.getString("key")) as? List<Badge> ?: emptyList()
        AchievementsScreen(badges) { nav.popBackStack() }
    }
}
