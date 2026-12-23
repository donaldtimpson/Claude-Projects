package com.timpsonlyceum.lyceum.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
 * page's quiet track.
 */
@Composable
internal fun LectureSegmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val thumb = if (ThemeState.dark) Color(0xFF4A1A1A) else Color(0xFF8E2424)
    val onThumb = if (ThemeState.dark) Color(0xFFDDB954) else Color(0xFFF7EEDB)
    Row(
        modifier
            .fillMaxWidth()
            .height(32.dp)
            .clip(RoundedCornerShape(10.dp))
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
                    .clip(RoundedCornerShape(8.dp))
                    .background(bg)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(i) }
                    .semantics { role = Role.Tab; this.selected = on },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = ui(14, if (on) FontWeight.SemiBold else FontWeight.Medium).copy(color = if (on) onThumb else Theme.inkSoft).unscaled(),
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
    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
}

/**
 * A laurel branch in gold leaf — the SF Symbols `laurel.leading` / `laurel.trailing`
 * that frame a perfect score on iOS. [leading] curls up from the bottom on the
 * left; the trailing branch is its mirror.
 */
@Composable
internal fun Laurel(leading: Boolean, height: Dp = 54.dp) {
    Canvas(Modifier.size(width = height * 0.5f, height = height)) {
        val w = size.width
        val h = size.height
        scale(if (leading) 1f else -1f, 1f, pivot = Offset(w / 2, h / 2)) {
            // The stem: a gentle arc bowing outward.
            val stem = Path().apply {
                moveTo(w * 0.78f, h * 0.96f)
                quadraticBezierTo(w * 0.05f, h * 0.62f, w * 0.48f, h * 0.06f)
            }
            drawPath(stem, Gilt.diagonal, style = Stroke(width = h * 0.035f))
            // Leaves along it, pointing out and up.
            val leaves = 6
            for (k in 0 until leaves) {
                val t = 0.12f + k * (0.8f / leaves)
                // Point on the quadratic.
                val x = (1 - t) * (1 - t) * (w * 0.78f) + 2 * (1 - t) * t * (w * 0.05f) + t * t * (w * 0.48f)
                val y = (1 - t) * (1 - t) * (h * 0.96f) + 2 * (1 - t) * t * (h * 0.62f) + t * t * (h * 0.06f)
                val lw = h * 0.2f
                val lh = h * 0.085f
                rotate(-120f + k * 9f, pivot = Offset(x, y)) {
                    drawOval(Gilt.diagonal, topLeft = Offset(x, y - lh / 2), size = Size(lw, lh))
                }
                rotate(-30f + k * 5f, pivot = Offset(x, y)) {
                    drawOval(Gilt.diagonal, topLeft = Offset(x, y - lh / 2), size = Size(lw * 0.85f, lh * 0.9f))
                }
            }
        }
    }
}
