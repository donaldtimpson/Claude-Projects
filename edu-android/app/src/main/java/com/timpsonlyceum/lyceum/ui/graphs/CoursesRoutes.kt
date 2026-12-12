package com.timpsonlyceum.lyceum.ui.graphs

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.ui.NavPayloads
import com.timpsonlyceum.lyceum.ui.Routes
import com.timpsonlyceum.lyceum.ui.decodeArg
import com.timpsonlyceum.lyceum.ui.screens.*
import com.timpsonlyceum.lyceum.ui.components.LoadFailed

// The Courses tab: catalog, categories, a course, its syllabus, the course map,
// the Hall of Scholars and a scholar's page.
fun NavGraphBuilder.coursesRoutes(nav: NavHostController, auth: AuthViewModel) {
    composable(Routes.COURSES) {
        CatalogScreen(
            onOpenCourse = { nav.navigate(Routes.course(it)) },
            onOpenCategory = { nav.navigate(Routes.category(it.slug, it.name)) },
            onOpenLecture = { c, v -> nav.navigate(Routes.lecture(c, v)) },
            onOpenMap = { nav.navigate(Routes.MAP) },
            onOpenScholars = { nav.navigate(Routes.SCHOLARS) },
        )
    }
    composable(Routes.CATEGORY) { e ->
        CategoryScreen(
            slug = e.arguments?.getString("slug").orEmpty(),
            name = decodeArg(e.arguments?.getString("name")),
            onOpenCourse = { nav.navigate(Routes.course(it)) },
        )
    }
    composable(Routes.COURSE) { e ->
        CourseScreen(courseId = e.arguments?.getString("courseId").orEmpty(), nav = nav)
    }
    composable(Routes.SYLLABUS) { e ->
        @Suppress("UNCHECKED_CAST")
        val payload = NavPayloads.get(e.arguments?.getString("key")) as? Pair<String, String>
        Text(payload?.second ?: "") // TODO(courses agent): SyllabusScreen
    }
    composable(Routes.MAP) { CourseMapScreen { id -> nav.navigate(Routes.course(id)) } }
    composable(Routes.SCHOLARS) { ScholarsScreen(auth) { nav.navigate(Routes.SIGN_IN) } }
    composable(Routes.SCHOLAR) { e ->
        Text(decodeArg(e.arguments?.getString("handle"))) // TODO(courses agent): ScholarProfileScreen
    }
}
