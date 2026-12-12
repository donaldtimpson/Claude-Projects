package com.timpsonlyceum.lyceum.ui.graphs

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.model.AssignmentItem
import com.timpsonlyceum.lyceum.ui.Routes
import com.timpsonlyceum.lyceum.ui.decodeArg
import com.timpsonlyceum.lyceum.ui.screens.*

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
            // A transcript search hit opens the film at its moment.
            startSeconds = e.arguments?.getString("start")?.toIntOrNull(),
        )
    }
    composable(Routes.COURSE_TEST) { e ->
        CourseTestScreen(
            courseId = e.arguments?.getString("courseId").orEmpty(),
            title = decodeArg(e.arguments?.getString("title")),
            auth = auth,
            onSignIn = { nav.navigate(Routes.signIn("Save your course test result.")) },
            onBack = { nav.popBackStack() },
        )
    }
    composable(Routes.COURSE_REVIEW) { e ->
        CourseReviewScreen(
            courseId = e.arguments?.getString("courseId").orEmpty(),
            title = decodeArg(e.arguments?.getString("title")),
            auth = auth,
            onSignIn = { nav.navigate(Routes.signIn("Save your course review.")) },
            onBack = { nav.popBackStack() },
        )
    }
    composable(
        Routes.PROBLEM_SET,
        arguments = listOf(navArgument("title") { type = NavType.StringType; nullable = true; defaultValue = null }),
    ) { e ->
        val courseId = e.arguments?.getString("courseId").orEmpty()
        val user by auth.user.collectAsState()
        ProblemSetScreen(
            courseId = courseId,
            userId = user?.id,
            problemSetId = e.arguments?.getString("problemSetId").orEmpty(),
            routeTitle = e.arguments?.getString("title"),
            nav = nav,
            onHomework = { hw, detail ->
                // The assignment as iOS's AssignmentRoute carries it (ProblemSetView
                // passes the section name as the course title).
                val assignment = AssignmentItem(
                    id = hw.id, kind = "problemSet", title = hw.title, points = hw.points,
                    dueAt = hw.dueAt, courseId = courseId, problemSetId = detail.id,
                    solutionsAvailable = detail.solutionsAvailable, lessonSlug = null,
                    submission = hw.submission,
                )
                nav.navigate(Routes.assignment(AssignmentPayload(assignment, courseId, hw.sectionName)))
            },
        )
    }
}
