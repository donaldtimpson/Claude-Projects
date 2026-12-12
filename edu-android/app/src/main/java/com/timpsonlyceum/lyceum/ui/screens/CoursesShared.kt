package com.timpsonlyceum.lyceum.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.lyceum.model.Announcement
import com.timpsonlyceum.lyceum.ui.components.*
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.lyceumCard
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

// Pieces the Courses screens share (iOS keeps them in LearnView.swift and
// CourseDetailView.swift). Names carry a "Course" prefix where another area may
// port the same iOS component, so parallel ports can't collide.

/**
 * Pulls a block up by [by], into the bottom of the block above it, and gives the
 * space back — the iOS `.padding(.top, -40)` that lets a card overlap a masthead.
 */
fun Modifier.pullUp(by: Dp): Modifier = layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    val dy = by.roundToPx()
    layout(p.width, (p.height - dy).coerceAtLeast(0)) { p.place(0, -dy) }
}

/** "Nov 14, 2026" from an ISO-8601 timestamp. */
fun formatIsoDate(iso: String): String = runCatching {
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
        .format(Instant.parse(iso).atZone(ZoneId.systemDefault()))
}.getOrDefault("")

/** One announcement. Pinned ones get a gold edge and a pin. */
@Composable
fun AnnouncementCard(announcement: Announcement) {
    Box(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().lyceumCard(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    announcement.title,
                    style = serif(18, FontWeight.SemiBold).copy(color = Theme.ink),
                    modifier = Modifier.weight(1f),
                )
                if (announcement.pinned) Pill("Pinned", PillTone.Accent)
            }
            Text(formatIsoDate(announcement.createdAt), style = ui(13).copy(color = Theme.inkSoft))
            ExpandableText(announcement.body, lineLimit = 4)
        }
        if (announcement.pinned) {
            Box(
                Modifier
                    .matchParentSize()
                    .wrapContentWidth(Alignment.Start)
                    .width(4.dp)
                    .clip(RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp))
                    .background(Theme.ornament),
            )
        }
    }
}

/**
 * A row that opens something, marked with the app's leather medallion like every
 * other row icon — iOS `LinkRow`. [external] swaps the chevron for an arrow.
 */
@Composable
fun CourseLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    external: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        Modifier.lyceumRow(onClick = onClick).codexRow(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Medallion(icon, size = 34.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = serif(17, FontWeight.SemiBold).copy(color = Theme.ink))
            if (subtitle != null) Text(subtitle, style = ui(13).copy(color = Theme.inkSoft))
        }
        Icon(
            if (external) Icons.Filled.NorthEast else Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = if (external) "Opens in browser" else null,
            tint = Theme.inkSoft.copy(alpha = 0.6f),
            modifier = Modifier.size(if (external) 16.dp else 20.dp),
        )
    }
}

/** A button-shaped label (primary leather/gilt, or the quiet secondary) — iOS `ButtonLabel`. */
@Composable
fun CourseButtonLabel(title: String, primary: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .lyceumPress(12.dp, onClick = onClick)
            .then(
                if (primary) Modifier.accentFill()
                else Modifier.clip(shape).background(Theme.button).border(1.dp, Theme.strongLine.copy(alpha = 0.7f), shape),
            )
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(title, style = ui(16, FontWeight.SemiBold).copy(color = if (primary) Theme.onAccent else Theme.ink))
    }
}

/** Wrapping row of course chips — iOS `ChipFlow`. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> CourseChipFlow(items: List<Pair<String, T>>, onClick: (T) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEach { (label, value) ->
            Text(
                label,
                style = ui(14, FontWeight.Medium).copy(color = Theme.ink),
                modifier = Modifier
                    .lyceumPress(20.dp) { onClick(value) }
                    .clip(CircleShape)
                    .background(Theme.field)
                    .border(1.dp, Theme.line, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            )
        }
    }
}
