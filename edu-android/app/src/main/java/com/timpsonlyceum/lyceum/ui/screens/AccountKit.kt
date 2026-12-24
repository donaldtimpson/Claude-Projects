package com.timpsonlyceum.lyceum.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.lyceum.ui.components.ChromeDisc
import com.timpsonlyceum.lyceum.ui.components.ChromeGlyphs
import com.timpsonlyceum.lyceum.ui.components.Gilt
import com.timpsonlyceum.lyceum.ui.components.Leather
import com.timpsonlyceum.lyceum.ui.components.Medallion
import com.timpsonlyceum.lyceum.ui.components.accentFill
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.timpsonlyceum.lyceum.ui.components.codexRow
import com.timpsonlyceum.lyceum.ui.components.leather
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// Small pieces the account screens share (Review, Progress, Settings, a class, an
// assignment). Kept in the account area rather than in components/ — named with an
// `Account`/`acct` prefix so they never collide with another area's helpers.

/** A percentage for a grade; null reads "—" (pending, not failed) — iOS `ProfileView.pct`. */
internal fun acctPct(v: Double?): String = v?.let { "${Math.round(it)}%" } ?: "—"

/** ISO-8601 → short local "Sep 20, 5:00 PM" — iOS `dueDisplay`. */
internal fun dueDisplay(iso: String): String? = runCatching {
    val date = OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault())
    DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.US).format(date)
}.getOrNull()

/** True when an ISO date is in the past. */
internal fun isPast(iso: String): Boolean =
    runCatching { OffsetDateTime.parse(iso).toInstant().isBefore(java.time.Instant.now()) }.getOrDefault(false)

/**
 * A row that opens something, marked with the leather medallion — iOS `LinkRow`.
 * [external] swaps the chevron for an outward arrow.
 */
@Composable
internal fun AccountLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    external: Boolean = false,
) {
    Row(Modifier.codexRow(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Medallion(icon, size = 34.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = serif(17, FontWeight.SemiBold))
            if (subtitle != null) Text(subtitle, style = ui(13).copy(color = Theme.inkSoft))
        }
        Icon(
            if (external) Icons.Filled.NorthEast else Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = Theme.inkSoft.copy(alpha = 0.6f),
            modifier = Modifier.size(if (external) 15.dp else 20.dp),
        )
    }
}

/** A row's trailing chevron, as the iOS rows draw it. */
@Composable
internal fun AcctChevron(size: Dp = 18.dp) {
    Icon(
        Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null,
        tint = Theme.inkSoft.copy(alpha = 0.6f), modifier = Modifier.size(size),
    )
}

/**
 * The two-up action label of the Today card — iOS `ButtonLabel`: accent fill for
 * the primary, a quiet bordered fill for the other.
 */
@Composable
internal fun AcctButtonLabel(title: String, primary: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .then(
                if (primary) Modifier.accentFill()
                else Modifier.clip(shape).background(Theme.button).border(1.dp, Theme.strongLine.copy(alpha = 0.7f), shape),
            )
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(title, style = ui(16, FontWeight.SemiBold).copy(color = if (primary) Theme.onAccent else Theme.ink), maxLines = 1)
    }
}

/** A category's score as a gold-leaf bar — iOS `ScoreBar`. */
@Composable
internal fun ScoreBar(pct: Double?, modifier: Modifier = Modifier) {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(pct) {
        kotlinx.coroutines.delay(150)
        shown.animateTo(((pct ?: 0.0) / 100).coerceIn(0.0, 1.0).toFloat(), spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessLow))
    }
    Canvas(modifier.fillMaxWidth().height(6.dp)) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(Theme.tint, cornerRadius = r)
        if (pct != null && shown.value > 0f) {
            drawRoundRect(Gilt.bar, size = Size(maxOf(6.dp.toPx(), size.width * shown.value), size.height), cornerRadius = r)
        }
    }
}

/**
 * A laurel branch in gold leaf — the SF Symbols `laurel.leading` / `laurel.trailing`
 * that frame a score. Drawn: a curved stem with paired leaves.
 */
@Composable
internal fun Laurel(trailing: Boolean, modifier: Modifier = Modifier, height: Dp = 64.dp) {
    Canvas(modifier.size(width = height * 0.5f, height = height)) {
        val w = size.width
        val h = size.height
        withTransform({ if (trailing) scale(-1f, 1f, pivot = Offset(w / 2, h / 2)) }) {
            // The stem: an arc bowing out to the left, from bottom-centre to top-right.
            val stem = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * 0.72f, h * 0.98f)
                quadraticTo(w * -0.05f, h * 0.55f, w * 0.62f, h * 0.04f)
            }
            drawPath(stem, Gilt.diagonal, style = androidx.compose.ui.graphics.drawscope.Stroke(w * 0.07f))
            // Leaves along the stem, alternating sides, shrinking toward the tip.
            val n = 6
            for (i in 0 until n) {
                val t = 0.12f + i * 0.145f
                // Point on the quadratic.
                val p0 = Offset(w * 0.72f, h * 0.98f)
                val c = Offset(w * -0.05f, h * 0.55f)
                val p1 = Offset(w * 0.62f, h * 0.04f)
                val u = 1 - t
                val pt = Offset(u * u * p0.x + 2 * u * t * c.x + t * t * p1.x, u * u * p0.y + 2 * u * t * c.y + t * t * p1.y)
                val tangent = Offset(2 * u * (c.x - p0.x) + 2 * t * (p1.x - c.x), 2 * u * (c.y - p0.y) + 2 * t * (p1.y - c.y))
                val angle = Math.toDegrees(kotlin.math.atan2(tangent.y.toDouble(), tangent.x.toDouble())).toFloat()
                val leafL = h * (0.2f - i * 0.016f)
                val leafW = leafL * 0.4f
                for (side in listOf(-1f, 1f)) {
                    rotate(angle + 90f + side * 38f, pivot = pt) {
                        drawOval(
                            Gilt.diagonal,
                            topLeft = Offset(pt.x - leafW / 2, pt.y - leafL),
                            size = Size(leafW, leafL),
                        )
                    }
                }
            }
        }
    }
}

/**
 * A sheet in the app's chrome — iOS's `.sheet { NavigationStack { … .leatherBar(title,
 * leading: ✕) } }`: a full-height bottom sheet topped with a slim leather bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LyceumSheet(
    title: String,
    onDismiss: () -> Unit,
    closeLabel: String = "Cancel",
    content: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        scope.launch { state.hide() }.invokeOnCompletion { if (!state.isVisible) onDismiss() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = Theme.page,
        scrimColor = com.timpsonlyceum.lyceum.ui.theme.sheetScrim,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.94f)) {
            Row(
                Modifier.fillMaxWidth().leather().height(56.dp).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(38.dp)) { ChromeDisc(ChromeGlyphs.xmark, closeLabel, close) }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        title,
                        style = serif(17, FontWeight.SemiBold).copy(color = Leather.onLeather),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(38.dp))
            }
            content(close)
        }
    }
}

/** A plain text field in the sheets' style (card fill, hairline, 8dp corners). */
@Composable
internal fun AcctTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
    keyboardActions: androidx.compose.foundation.text.KeyboardActions = androidx.compose.foundation.text.KeyboardActions.Default,
    fill: Color = Theme.card,
    radius: Dp = 8.dp,
    borderWidth: Dp = 0.75.dp,   // iOS strokes 1.5 then clips: 0.75 shows
    textStyle: androidx.compose.ui.text.TextStyle = ui(17),
    visual: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None,
    contentDescription: String = placeholder,
    // iOS's plain `.padding()` TextField (handle, DELETE): 16 all round around a 22 pt
    // system-font line, 54 tall.
    roomy: Boolean = false,
) {
    val shape = RoundedCornerShape(radius)
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = if (roomy) 54.dp else 0.dp)
            .clip(shape)
            .background(fill)
            .border(borderWidth, Theme.line, shape)
            .padding(horizontal = if (roomy) 16.dp else 14.dp, vertical = 14.dp),
        contentAlignment = androidx.compose.ui.Alignment.CenterStart,
    ) {
        if (value.isEmpty()) Text(placeholder, style = textStyle.copy(color = Theme.inkSoft.copy(alpha = 0.7f)), maxLines = 1)
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = textStyle.copy(color = Theme.ink),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(Theme.link),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visual,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { this.contentDescription = contentDescription },
        )
    }
}

/**
 * What the account screens last loaded for the signed-in student, kept for the
 * process: the Progress tab and a class hub reopen on their last data at once
 * (iOS keeps them alive in its navigation stack) and refresh quietly, and
 * Achievements opens on the badges Progress loaded. Per-user: cleared on sign-out
 * and account deletion, and whenever a different student is seen ([forUser]).
 */
internal object AccountCache {
    private var userId: String? = null
    var badges by mutableStateOf<List<com.timpsonlyceum.lyceum.model.Badge>>(emptyList())
    var me: com.timpsonlyceum.lyceum.model.MeResponse? = null
    var progress: com.timpsonlyceum.lyceum.model.ProgressResponse? = null
    val classHubs = mutableMapOf<String, com.timpsonlyceum.lyceum.model.ClassHub>()

    /** Drops another student's cached data before [id]'s screens read it. */
    fun forUser(id: String?): AccountCache {
        if (id != userId) {
            clear()
            userId = id
        }
        return this
    }

    fun clear() {
        userId = null
        badges = emptyList()
        me = null
        progress = null
        classHubs.clear()
    }
}


