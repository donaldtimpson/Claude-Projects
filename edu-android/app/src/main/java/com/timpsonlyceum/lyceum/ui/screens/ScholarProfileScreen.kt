package com.timpsonlyceum.lyceum.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WorkspacePremium
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.model.Badge
import com.timpsonlyceum.lyceum.model.ScholarProfileEntry
import com.timpsonlyceum.lyceum.net.Repository
import com.timpsonlyceum.lyceum.ui.components.*
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.display
import com.timpsonlyceum.lyceum.ui.theme.lyceumCard
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui
import kotlinx.coroutines.launch

/** One scholar's page: the web /leaderboard/[handle] (iOS ScholarProfileView). */
@Composable
fun ScholarProfileScreen(
    handle: String,
    auth: AuthViewModel,
    onBack: () -> Unit,
    onOpenAchievements: (List<Badge>) -> Unit,
) {
    val user by auth.user.collectAsState()
    val scope = rememberCoroutineScope()
    var entry by remember(handle) { mutableStateOf<ScholarProfileEntry?>(null) }
    var failed by remember(handle) { mutableStateOf(false) }

    suspend fun load() {
        runCatching { Repository.scholar(handle) }
            .onSuccess { entry = it.scholar; failed = false }
            .onFailure { failed = true }
    }
    LaunchedEffect(handle) { load() }

    ChromeScreen(title = handle, onBack = onBack) {
        val e = entry
        when {
            e != null -> {
                val isMe = e.scholar.userId != null && e.scholar.userId == user?.id
                val isHouse = e.isHouse
                Column(Modifier.fillMaxSize().background(Theme.page).verticalScroll(rememberScrollState())) {
                    Masthead(overlap = 0.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            if (e.rank <= 3) {
                                RankMedal(e.rank, 56.dp)
                            } else {
                                Box(
                                    Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.1f))
                                        .border(1.2.dp, Gilt.diagonal, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(e.scholar.handle.take(1), style = display(26).copy(color = Leather.onLeather))
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                GiltEyebrow(if (isMe) "That's you" else "Scholar")
                                Text(
                                    e.scholar.handle,
                                    style = serif(26, FontWeight.Bold).copy(color = Leather.onLeather),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                                Text("Rank #${e.rank} of ${e.total} in the Hall", style = ui(14).copy(color = Leather.onLeatherSoft))
                            }
                        }
                    }
                    Column(
                        Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (isHouse) {
                            Column(Modifier.fillMaxWidth().lyceumCard(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("✦ House Scholar, not a real student", style = ui(14, FontWeight.SemiBold).copy(color = Theme.accentText))
                                e.blurb?.let { Text(it, style = serif(15).copy(color = Theme.inkSoft)) }
                            }
                        }
                        SectionTitle("Standing")
                        StandingCard(e.scholar, e.rank, e.total, highlighted = isMe || isHouse, showHandle = false)
                        val badges = e.badges.orEmpty()
                        if (badges.isNotEmpty()) {
                            SectionTitle("Achievements")
                            val counted = badges.filter { it.tier != "omniscient" }
                            val earned = counted.count { it.unlocked }
                            Codex {
                                row {
                                    CourseLinkRow(
                                        Icons.Outlined.WorkspacePremium,
                                        "$earned of ${counted.size} earned",
                                        "See every achievement",
                                    ) { onOpenAchievements(badges) }
                                }
                            }
                        }
                    }
                }
            }
            failed -> LoadFailed(
                title = "Couldn't load this scholar",
                onRetry = { scope.launch { load() } },
                modifier = Modifier.chromeTopPadding(),
            )
            else -> LoadingLeather()
        }
    }
}
