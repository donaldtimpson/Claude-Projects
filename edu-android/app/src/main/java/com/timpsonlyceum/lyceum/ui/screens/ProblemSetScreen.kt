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
 * A problem set: the problems, and the worked solutions where they are released.
 *
 * The server does the pairing, so the split rules live in one place; "paired"
 * carries per-problem parts, "blocks" means the two halves didn't line up and
 * the solutions arrive as one appended lump.
 */
@Composable
fun ProblemSetScreen(courseId: String, problemSetId: String) {
    var detail by remember(problemSetId) { mutableStateOf<ProblemSetDetail?>(null) }
    var loading by remember(problemSetId) { mutableStateOf(true) }
    var error by remember(problemSetId) { mutableStateOf<String?>(null) }
    var showSolutions by remember(problemSetId) { mutableStateOf(false) }

    LaunchedEffect(problemSetId) {
        loading = true
        runCatching { Repository.problemSet(courseId, problemSetId) }
            .onSuccess { detail = it.problemSet; error = null }
            .onFailure { error = it.message ?: "Couldn't reach the server." }
        loading = false
    }

    val d = detail
    when {
        loading -> LoadingScreen()
        d == null -> ErrorScreen("Couldn't load", error)
        else -> LazyColumn(
            Modifier.fillMaxSize().background(Theme.parchment),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column {
                    Text(d.title, style = display(20).copy(color = Theme.ink))
                    Spacer(Modifier.height(4.dp))
                    val bits = buildList {
                        add("${d.points} points")
                        if (d.extraCreditPoints > 0) add("${d.extraCreditPoints} extra credit")
                    }
                    Text(bits.joinToString(" · "), style = serif(14).copy(color = Theme.inkSoft))
                }
            }

            if (d.solutionsAvailable) {
                item {
                    SecondaryButton(
                        if (showSolutions) "Hide solutions" else "Show solutions",
                        Modifier.fillMaxWidth(),
                    ) { showSolutions = !showSolutions }
                }
            }

            d.content.problemsPreamble?.takeIf { it.isNotBlank() }?.let {
                item { MathWebView(it) }
            }

            if (d.content.isPaired) {
                val parts = d.content.parts.orEmpty()
                items(parts, key = { it.key }) { part ->
                    LyceumCard {
                        Text(part.label, style = display(15).copy(color = Theme.gold400))
                        Spacer(Modifier.height(6.dp))
                        MathWebView(part.problem)
                        if (showSolutions) {
                            part.solution?.takeIf { it.isNotBlank() }?.let { sol ->
                                Spacer(Modifier.height(10.dp))
                                Text("Solution", style = display(14).copy(color = Theme.success))
                                MathWebView(sol)
                            }
                        }
                    }
                }
            } else {
                d.content.body?.takeIf { it.isNotBlank() }?.let { item { MathWebView(it) } }
                if (showSolutions) {
                    d.content.solution?.takeIf { it.isNotBlank() }?.let {
                        item { SectionHeader("Solutions") }
                        item { MathWebView(it) }
                    }
                }
            }
        }
    }
}
