package com.timpsonlyceum.lyceum.ui.screens

import com.timpsonlyceum.lyceum.ui.theme.iosShadow
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.lyceum.model.Badge
import com.timpsonlyceum.lyceum.net.Repository
import com.timpsonlyceum.lyceum.ui.components.*
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.unscaled
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui

/**
 * The full badge catalog — iOS `AchievementsView`: medallions grouped by category,
 * with an Omniscient capstone. Shows everything (earned + locked) by default; a
 * toggle narrows to earned. Opens on the badges Progress last loaded and refreshes.
 */
@Composable
fun AchievementsScreen(shown: List<Badge>? = null, onBack: () -> Unit) {
    // Given badges (a scholar's, from their profile) are shown as they are; the
    // reader's own are loaded and refreshed — iOS `AchievementsView(badges:)`.
    var badges by remember { mutableStateOf(shown ?: AccountCache.badges) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }   // bumped by Try again
    LaunchedEffect(attempt) {
        if (shown != null) return@LaunchedEffect
        failed = false
        runCatching { Repository.badges().badges }
            .onSuccess { badges = it; AccountCache.badges = it; failed = false }
            .onFailure { if (badges.isEmpty()) failed = true }
    }
    var showAll by remember { mutableStateOf(true) }
    var detail by remember { mutableStateOf<Badge?>(null) }

    val rest = badges.filter { it.tier != "omniscient" }
    val omniscient = badges.firstOrNull { it.tier == "omniscient" }
    val earnedCount = rest.count { it.unlocked }
    fun rank(b: Badge) = BadgeMeta.tierRank[b.tier] ?: 0

    ChromeScreen("Achievements", onBack = onBack, masthead = false) {
        when {
            badges.isEmpty() && failed -> Box(Modifier.chromeTopPadding()) {
                LoadFailed(title = "Couldn't load your achievements", onRetry = { attempt++ })
            }
            badges.isEmpty() -> Box(Modifier.chromeTopPadding()) { LoadingScreen() }
            else -> Column(
                Modifier
                    .fillMaxSize()
                    .background(Theme.page)
                    .verticalScroll(rememberScrollState())
                    .chromeTopPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "$earnedCount / ${rest.size} earned",
                        style = ui(16, FontWeight.SemiBold).copy(fontFeatureSettings = "tnum"),
                        modifier = Modifier.weight(1f),
                    )
                    SegmentedPicker(listOf("All", "Earned"), if (showAll) 0 else 1, Modifier.width(160.dp)) { showAll = it == 0 }
                }
                omniscient?.let { OmniscientCard(it) }
                BadgeMeta.categoryOrder.forEach { cat ->
                    val list = rest.filter { it.category == cat }.sortedBy { rank(it) }
                    val visible = if (showAll) list else list.filter { it.unlocked }
                    if (visible.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionTitle(BadgeMeta.categoryLabel(cat)) {
                                Text(
                                    "${list.count { it.unlocked }} / ${list.size}",
                                    style = ui(13, FontWeight.Medium).copy(color = Theme.inkSoft, fontFeatureSettings = "tnum"),
                                )
                            }
                            BadgeGrid(visible) { detail = it }
                        }
                    }
                }
            }
        }
    }

    detail?.let { BadgeDetailSheet(it) { detail = null } }
}

/** An adaptive grid (columns at least 104dp wide), like iOS `GridItem(.adaptive(minimum: 104))`. */
@Composable
private fun BadgeGrid(badges: List<Badge>, onTap: (Badge) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val spacing = 12.dp
        val cols = maxOf(1, ((maxWidth + spacing) / (104.dp + spacing)).toInt())
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            badges.chunked(cols).forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                    line.forEach { badge ->
                        Column(
                            Modifier
                                .weight(1f)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onTap(badge) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            BadgeMedallion(badge, size = 66.dp)
                            Text(
                                badge.name,
                                style = ui(12, FontWeight.SemiBold).copy(
                                    color = if (badge.unlocked) Theme.ink else Theme.inkSoft,
                                    textAlign = TextAlign.Center,
                                ),
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                BadgeMeta.tierLabel(badge.tier),
                                style = ui(9, FontWeight.SemiBold).copy(color = Theme.inkSoft, letterSpacing = 0.5.sp),
                            )
                        }
                    }
                    repeat(cols - line.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun OmniscientCard(badge: Badge) {
    val shape = RoundedCornerShape(16.dp)
    val glow = Color(0xFFDDB954).copy(alpha = if (badge.unlocked) 0.35f else 0.12f)
    Row(
        Modifier
            .fillMaxWidth()
            .iosShadow(glow, blur = 16.dp, y = 0.dp, radius = 16.dp, fill = Theme.crimson900)
            .clip(shape)
            .background(Theme.crimson900)
            .border(
                1.5.dp,
                Brush.sweepGradient(listOf(Color(0xFFF8ECB8), Color(0xFFB8860B), Color(0xFFF8ECB8))),
                shape,
            )
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BadgeMedallion(badge, size = 64.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(badge.name, style = serif(20, FontWeight.Bold))
            Pill(
                if (badge.unlocked) "Attained · 10,000 pts" else "Unclaimed · 10,000 pts",
                if (badge.unlocked) PillTone.Accent else PillTone.Quiet,
            )
            // A set measure (iOS's 254.5 pt), so the blurb breaks at the
            // same words on both rather than wherever a phone's width happens to fall.
            Text(badge.blurb, style = serif(15).copy(color = Theme.inkSoft), modifier = Modifier.widthIn(max = 254.5.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BadgeDetailSheet(badge: Badge, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Theme.page,
        scrimColor = com.timpsonlyceum.lyceum.ui.theme.sheetScrim,
        // iOS: a .medium detent (half the screen, past the home indicator) with no grabber.
        dragHandle = null,
    ) {
        val half = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp / 2 + 24
        Column(
            Modifier.fillMaxWidth().height(half.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            BadgeMedallion(badge, size = 120.dp, modifier = Modifier.padding(top = 28.dp))
            Text(badge.name, style = serif(24, FontWeight.Bold).copy(textAlign = TextAlign.Center))
            Text(
                BadgeMeta.tierLabel(badge.tier).uppercase(),
                style = ui(13).copy(color = Theme.gold400, letterSpacing = 1.5.sp),
            )
            Text(
                badge.blurb,
                style = serif(17).copy(color = Theme.inkSoft, textAlign = TextAlign.Center),
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Text(
                if (badge.unlocked) "✓ Earned" else "Locked",
                style = ui(15, FontWeight.SemiBold).copy(color = if (badge.unlocked) Theme.gold300 else Theme.inkSoft),
            )
        }
    }
}

/** A two-or-three-way segmented control in the app's materials — iOS `.pickerStyle(.segmented)`. */
@Composable
internal fun SegmentedPicker(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier.clip(shape).background(Theme.segmentTrack).padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            // The app-wide segmented look (iOS LyceumApp: UISegmentedControl.appearance()).
            val selectedFill = if (com.timpsonlyceum.lyceum.ui.theme.ThemeState.dark) Color(0xFF4A1A1A) else Color(0xFF8E2424)
            val fill by animateColorAsState(if (on) selectedFill else Color.Transparent, label = "seg")
            Box(
                Modifier
                    .weight(1f)
                    .then(if (on) Modifier.shadow(1.dp, RoundedCornerShape(50)) else Modifier)
                    .clip(RoundedCornerShape(50))
                    .background(fill)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(i) }
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = ui(14, FontWeight.Medium).copy(
                        color = if (!on) Theme.inkSoft
                        else if (com.timpsonlyceum.lyceum.ui.theme.ThemeState.dark) Color(0xFFDDB954) else Color(0xFFF7EEDB),
                    ).unscaled(14f),
                )
            }
        }
    }
}
