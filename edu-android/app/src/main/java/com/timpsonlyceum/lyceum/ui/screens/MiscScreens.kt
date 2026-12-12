package com.timpsonlyceum.lyceum.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.model.*
import com.timpsonlyceum.lyceum.net.Repository
import com.timpsonlyceum.lyceum.ui.components.*
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.display
import com.timpsonlyceum.lyceum.ui.theme.serif
import kotlinx.coroutines.launch

/**
 * The Hall of Scholars.
 *
 * The board itself is public and stays readable signed out; only "your standing"
 * needs an account, and it says what signing in buys rather than hiding the
 * rankings behind a wall.
 */
@Composable
fun ScholarsScreen(auth: AuthViewModel, onSignIn: () -> Unit) {
    val user by auth.user.collectAsState()
    var board by remember { mutableStateOf<LeaderboardResponse?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        loading = true
        runCatching { Repository.leaderboard() }
            .onSuccess { board = it; error = null }
            .onFailure { error = it.message ?: "Couldn't reach the server." }
        loading = false
    }

    val entries = board?.scholars.orEmpty()
    val myIndex = entries.indexOfFirst { it.scholar.userId != null && it.scholar.userId == user?.id }

    when {
        loading -> LoadingScreen()
        entries.isEmpty() -> ErrorScreen("Couldn't load the Hall", error)
        else -> LazyColumn(
            Modifier.fillMaxSize().background(Theme.parchment),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Text("Hall of Scholars", style = display(22).copy(color = Theme.crimson)) }

            item { SectionHeader("Your Standing") }
            item {
                when {
                    myIndex >= 0 -> ScholarRow(entries[myIndex], myIndex + 1, isMe = true)
                    user != null -> LyceumCard {
                        Text(
                            "You're not on the board yet. Watch a lecture or take a quiz and you'll claim your place in the Hall.",
                            style = serif(15).copy(color = Theme.inkSoft),
                        )
                    }
                    else -> LyceumCard {
                        SignInPrompt(
                            message = "Sign in to earn a place in the Hall of Scholars.",
                            onSignIn = onSignIn,
                        )
                    }
                }
            }

            item { SectionHeader("The Board") }
            items(entries.size) { i -> ScholarRow(entries[i], i + 1, isMe = i == myIndex) }
        }
    }
}

@Composable
private fun ScholarRow(entry: ScholarEntry, rank: Int, isMe: Boolean) {
    LyceumCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$rank", style = display(16).copy(color = Theme.gold400), modifier = Modifier.width(34.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    entry.scholar.handle + if (isMe) " · you" else "",
                    style = display(15).copy(color = if (isMe) Theme.gold300 else Theme.ink),
                )
                entry.blurb?.let {
                    Spacer(Modifier.height(2.dp))
                    Text(it, style = serif(13).copy(color = Theme.inkSoft))
                }
            }
            Text("${entry.scholar.standing}", style = display(16).copy(color = Theme.gold300))
        }
    }
}

/**
 * The course map — which courses lead into which.
 *
 * The iOS app draws this as a pannable graph; here it is grouped by course with
 * its prerequisites listed underneath, which carries the same information a
 * student actually acts on ("what should I take before this?") without a custom
 * canvas. A graph rendering is the obvious next step.
 */
@Composable
fun CourseMapScreen(onOpenCourse: (String) -> Unit) {
    var map by remember { mutableStateOf<CourseMapResponse?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        loading = true
        runCatching { Repository.courseMap() }
            .onSuccess { map = it; error = null }
            .onFailure { error = it.message ?: "Couldn't reach the server." }
        loading = false
    }

    val courses = map?.courses.orEmpty()
    val links = map?.links.orEmpty()
    val byId = courses.associateBy { it.id }

    when {
        loading -> LoadingScreen()
        courses.isEmpty() -> ErrorScreen("Couldn't load the map", error)
        else -> LazyColumn(
            Modifier.fillMaxSize().background(Theme.parchment),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Text("Course Map", style = display(22).copy(color = Theme.crimson)) }
            item {
                Text(
                    "What leads into what. These are logical dependencies, not college prerequisites.",
                    style = serif(15).copy(color = Theme.inkSoft),
                )
            }
            items(courses, key = { it.id }) { course ->
                val leadsIn = links.filter { it.toCourseId == course.id }
                    .mapNotNull { byId[it.fromCourseId]?.nodeLabel }
                LyceumCard(onClick = { onOpenCourse(course.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(course.nodeLabel, style = display(16).copy(color = Theme.ink), modifier = Modifier.weight(1f))
                        if (course.isCurrent == true) LivePill()
                    }
                    if (leadsIn.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "After: " + leadsIn.joinToString(", "),
                            style = serif(14).copy(color = Theme.inkSoft),
                        )
                    }
                }
            }
        }
    }
}
