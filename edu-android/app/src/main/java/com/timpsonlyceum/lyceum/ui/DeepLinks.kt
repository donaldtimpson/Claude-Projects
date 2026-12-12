package com.timpsonlyceum.lyceum.ui

import android.net.Uri
import androidx.navigation.NavHostController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Links into the app, mirroring iOS `Router.open` and the web's paths:
 *   /courses/{id}, /courses/{id}/{videoId}, /courses/{id}/problems/{psId},
 *   /courses/{id}/test, /courses/{id}/review, /dashboard, /dashboard/class/{id},
 *   /review, /drills, /leaderboard, /leaderboard/{handle}, /map, /settings
 * Accepts lyceum://courses/… (host = first segment) and https://…/courses/….
 */
object DeepLinks {
    private val _pending = MutableStateFlow<Uri?>(null)
    val pending: StateFlow<Uri?> = _pending.asStateFlow()

    fun open(uri: Uri) { _pending.value = uri }
    fun consumed() { _pending.value = null }

    /** The tab to select and the routes to push on it, or null for an unknown link. */
    fun plan(uri: Uri): Pair<String, List<String>>? {
        val parts = buildList {
            if (uri.scheme == "lyceum") uri.host?.takeIf { it.isNotEmpty() }?.let { add(it) }
            addAll(uri.pathSegments.filter { it.isNotEmpty() })
        }
        val head = parts.firstOrNull() ?: return null
        return when (head) {
            "courses" -> {
                if (parts.size < 2) return Routes.COURSES to emptyList()
                val id = parts[1]
                val pushes = mutableListOf(Routes.course(id))
                when {
                    parts.size >= 4 && parts[2] == "problems" -> pushes += Routes.problemSet(id, parts[3])
                    parts.size >= 3 && parts[2] == "test" -> pushes += Routes.courseTest(id, "Course Test")
                    parts.size >= 3 && parts[2] == "review" -> pushes += Routes.courseReview(id, "Course Review")
                    parts.size >= 3 -> {
                        val t = uri.getQueryParameter("t")?.toIntOrNull()
                        pushes += Routes.lecture(id, parts[2], t)
                    }
                }
                Routes.COURSES to pushes
            }
            "dashboard" -> Routes.PROGRESS to
                if (parts.size >= 3 && parts[1] == "class") listOf(Routes.classHub(parts[2], "Class", "")) else emptyList()
            "review" -> Routes.REVIEW to emptyList()
            "drills" -> Routes.DRILLS to emptyList()
            "leaderboard" -> Routes.COURSES to buildList {
                add(Routes.SCHOLARS)
                if (parts.size >= 2) add(Routes.scholar(parts[1]))
            }
            "map" -> Routes.COURSES to listOf(Routes.MAP)
            "settings" -> Routes.PROGRESS to listOf(Routes.SETTINGS)
            else -> null
        }
    }

    /** Opens [uri]: selects its tab, resets that tab's stack, and pushes its screens. */
    fun follow(nav: NavHostController, uri: Uri) {
        val (tab, pushes) = plan(uri) ?: return
        nav.selectTab(tab)
        nav.popBackStack(tab, inclusive = false)
        pushes.forEach { nav.navigate(it) }
    }
}
