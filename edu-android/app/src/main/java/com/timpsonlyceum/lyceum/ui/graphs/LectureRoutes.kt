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

// A lecture and the work around it: the lecture (video, notes, quiz), the course
// test, the course review, and a problem set.
fun NavGraphBuilder.lectureRoutes(nav: NavHostController, auth: AuthViewModel) {
    composable(
        Routes.LECTURE,
        arguments = listOf(navArgument("start") { type = NavType.StringType; nullable = true; defaultValue = null }),
    ) { e ->
        LectureScreen(
            courseId = e.arguments?.getString("courseId").orEmpty(),
            videoId = e.arguments?.getString("videoId").orEmpty(),
            auth = auth,
            nav = nav,
        )
    }
    composable(Routes.COURSE_TEST) { e ->
        CourseTestScreen(
            courseId = e.arguments?.getString("courseId").orEmpty(),
            title = decodeArg(e.arguments?.getString("title")),
            auth = auth,
            onSignIn = { nav.navigate(Routes.SIGN_IN) },
        )
    }
    composable(Routes.COURSE_REVIEW) { e ->
        Text(decodeArg(e.arguments?.getString("title"))) // TODO(lecture agent): CourseReviewScreen
    }
    composable(Routes.PROBLEM_SET) { e ->
        ProblemSetScreen(
            courseId = e.arguments?.getString("courseId").orEmpty(),
            problemSetId = e.arguments?.getString("problemSetId").orEmpty(),
        )
    }
}
