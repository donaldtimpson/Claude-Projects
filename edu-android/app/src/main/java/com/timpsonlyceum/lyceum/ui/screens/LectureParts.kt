package com.timpsonlyceum.lyceum.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.lyceum.model.ProblemSetItem
import com.timpsonlyceum.lyceum.ui.components.Gilt
import com.timpsonlyceum.lyceum.ui.components.Pill
import com.timpsonlyceum.lyceum.ui.components.codexRow
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.unscaled
import com.timpsonlyceum.lyceum.ui.theme.ThemeState
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui

// Small pieces shared by the lecture area's screens.

/**
 * The iOS segmented control as the app styles it (LyceumApp.swift): a leather
 * thumb — crimson by day, oxblood by night — lettered in cream or gold, on the
 * page's quiet track. Track and thumb are full capsules, as iOS 26 draws them.
 */
@Composable
internal fun LectureSegmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val thumb = if (ThemeState.dark) Color(0xFF4A1A1A) else Color(0xFF8E2424)
    val onThumb = if (ThemeState.dark) Color(0xFFDDB954) else Color(0xFFF7EEDB)
    Row(
        modifier
            .fillMaxWidth()
            .height(32.dp)
            .clip(CircleShape)
            .background(Theme.segmentTrack)
            .padding(2.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            val bg by animateColorAsState(if (on) thumb else Color.Transparent, label = "seg")
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(bg)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(i) }
                    .semantics { role = Role.Tab; this.selected = on },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = ui(14, FontWeight.Medium).copy(color = if (on) onThumb else Theme.inkSoft).unscaled(14f),
                    maxLines = 1,
                )
            }
        }
    }
}

/** A problem set as a Codex row — iOS `ProblemSetRow` (title, Test pill, span · solutions · points). */
@Composable
internal fun LectureProblemSetRow(ps: ProblemSetItem) {
    Row(Modifier.codexRow(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(ps.title, style = serif(17, FontWeight.SemiBold).copy(color = Theme.ink), modifier = Modifier.weight(1f, fill = false))
                if (ps.isTest == true) Pill("Test")
            }
            val bits = listOfNotNull(
                ps.lectureSpan,
                if (ps.hasSolutions == true) "worked solutions" else null,
                if (ps.points > 0) "${ps.points} pts" else null,
            )
            if (bits.isNotEmpty()) {
                Text(bits.joinToString(" · "), style = ui(13).copy(color = Theme.inkSoft))
            }
        }
        LectureChevron()
    }
}

@Composable
internal fun LectureChevron(tint: Color = Theme.inkSoft.copy(alpha = 0.6f)) {
    com.timpsonlyceum.lyceum.ui.components.SfIcon(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.chevronRight, 13f, tint, Modifier.size(20.dp).wrapContentSize())
}

/**
 * A laurel branch in gold leaf — the SF Symbols `laurel.leading` / `laurel.trailing`
 * that frame a perfect score on iOS. [leading] curls up from the bottom on the
 * left; the trailing branch is its mirror.
 */
@Composable
internal fun Laurel(leading: Boolean, height: Dp = 62.dp) {
    // iOS: laurel.leading / .trailing at 50 pt light — a 62 pt-tall frame.
    val glyph = if (leading) com.timpsonlyceum.lyceum.ui.components.SfGlyphs.laurelLeading
    else com.timpsonlyceum.lyceum.ui.components.SfGlyphs.laurelTrailing
    com.timpsonlyceum.lyceum.ui.components.GiltGlyph(
        glyph,
        androidx.compose.ui.unit.DpSize(height * (glyph.viewportWidth / glyph.viewportHeight), height),
    )
}
