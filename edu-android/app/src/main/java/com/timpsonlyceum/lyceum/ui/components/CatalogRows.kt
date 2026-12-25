package com.timpsonlyceum.lyceum.ui.components

import com.timpsonlyceum.lyceum.ui.theme.captionScaled
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.timpsonlyceum.lyceum.model.CategoryItem
import com.timpsonlyceum.lyceum.model.CourseListItem
import com.timpsonlyceum.lyceum.model.VideoListItem
import com.timpsonlyceum.lyceum.net.AppConfig
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.display
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui

// Catalog rows — a port of edu-ios CatalogComponents.swift. These are codex rows:
// they draw no card of their own and belong inside a [Codex] (divider inset 122dp,
// which lines the hairline up with the text past the 96dp artwork).

private val ThumbShape = RoundedCornerShape(8.dp)

@Composable
fun Thumb(url: String, modifier: Modifier = Modifier) {
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(width = 96.dp, height = 60.dp)
            .clip(ThumbShape)
            .background(Theme.tint)
            .border(0.5.dp, Color.Black.copy(alpha = 0.08f), ThumbShape),
    )
}

/**
 * Compact "Coming Soon" thumbnail for a course with no lectures yet — crimson
 * gradient and a gold frame, so an empty course never shows YouTube's grey
 * empty-playlist image.
 */
@Composable
fun ComingSoonThumb() {
    Box(
        modifier = Modifier
            .size(width = 96.dp, height = 60.dp)
            .clip(ThumbShape)
            .background(
                Brush.linearGradient(listOf(Theme.brandCrimson800, Theme.brandCrimson900, Theme.brandCrimson950)),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.matchParentSize().padding(4.dp)
                .border(1.dp, Theme.brandGold.copy(alpha = 0.4f), RoundedCornerShape(6.dp)),
        )
        Text(
            "COMING\nSOON",
            style = display(10).copy(
                color = Theme.brandGold,
                letterSpacing = 2.sp,
                textAlign = TextAlign.Center,
                lineHeight = 12.sp,
            ),
        )
    }
}

/** "Live": a course being taught now. A soft pulse, like a live broadcast. */
@Composable
fun LiveBadge(modifier: Modifier = Modifier) {
    val pulse by rememberInfiniteTransition(label = "live").animateFloat(
        initialValue = 1f, targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "dot",
    )
    Row(
        modifier
            .clip(CircleShape)
            .background(Theme.dangerFill)
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .semantics(mergeDescendants = true) { contentDescription = "Live" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.size(6.dp).alpha(if (com.timpsonlyceum.lyceum.net.DebugOverrides.still) 1f else pulse).clip(CircleShape).background(Theme.danger))
        Text("LIVE", style = ui(11, FontWeight.Bold).copy(color = Theme.danger, letterSpacing = 1.sp).captionScaled(11f))
    }
}

@Composable
private fun RowChevron() {
    Icon(
        SfGlyphs.chevronRight,
        contentDescription = null,
        tint = Theme.inkSoft.copy(alpha = 0.6f),
        modifier = Modifier.size(20.dp).wrapContentSize().size(SfGlyphs.sized(SfGlyphs.chevronRight, 13f)),
    )
}

@Composable
fun CourseRow(course: CourseListItem, highlight: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.lyceumRow(onClick = onClick).codexRow().testTag("courseRow"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (course.videoCount == 0) ComingSoonThumb() else Thumb(course.thumbnailUrl)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                searchHighlighted(course.title, highlight),
                style = serif(17, FontWeight.SemiBold).copy(color = Theme.ink),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (course.videoCount == 0) "Coming soon" else "${course.videoCount} lectures",
                    style = ui(13).copy(color = Theme.inkSoft),
                    modifier = Modifier.weight(1f),
                )
                if (course.isCurrent) LiveBadge()
            }
        }
    }
}

/** Category row: same shape as [CourseRow] (artwork left, name + count right). */
@Composable
fun CategoryRow(category: CategoryItem, highlight: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.lyceumRow(onClick = onClick).codexRow(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AsyncImage(
            model = AppConfig.categoryImage(category.slug),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(width = 96.dp, height = 60.dp).clip(ThumbShape).background(Theme.tint),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                searchHighlighted(category.name, highlight),
                style = serif(18, FontWeight.SemiBold).copy(color = Theme.ink),
            )
            category.courseCount?.let { count ->
                Text(
                    "$count course" + if (count == 1) "" else "s",
                    style = ui(14).copy(color = Theme.inkSoft),
                )
            }
        }
        RowChevron()
    }
}

/**
 * Lecture row: thumbnail, the lecture's label ("Lesson 3", from the server), title
 * and duration, and a green check on the artwork once watched.
 */
@Composable
fun LectureRow(
    video: VideoListItem,
    highlight: String? = null,
    watched: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        Modifier.lyceumRow(onClick = onClick).codexRow().testTag("lectureRow"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box {
            Thumb(video.thumbnailUrl, Modifier.alpha(if (watched) 0.72f else 1f))
            if (watched) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 5.dp, y = 5.dp)
                        .size(19.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .semantics { contentDescription = "Watched" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(SfGlyphs.checkCircleFill, contentDescription = null, tint = Theme.successLine, modifier = Modifier.size(SfGlyphs.sized(SfGlyphs.checkCircleFill, 17f)))
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            video.label?.let {
                Text(
                    it.uppercase(),
                    style = ui(11, FontWeight.SemiBold).copy(color = Theme.accentText, letterSpacing = 0.9.sp).captionScaled(11f),
                )
            }
            Text(
                searchHighlighted(displayTitle(video.title), highlight),
                style = serif(16.5f, FontWeight.SemiBold).copy(color = Theme.ink),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (video.durationSeconds > 0) {
                Text(
                    formatDuration(video.durationSeconds),
                    style = ui(12.5f).copy(color = Theme.inkSoft, fontFeatureSettings = "tnum"),
                )
            }
        }
    }
}
