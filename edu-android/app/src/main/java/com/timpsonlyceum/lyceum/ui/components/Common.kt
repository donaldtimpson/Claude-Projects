package com.timpsonlyceum.lyceum.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.captionScaled
import com.timpsonlyceum.lyceum.ui.theme.display
import com.timpsonlyceum.lyceum.ui.theme.lyceumCard
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui

// Shared components — a port of edu-ios Sources/Views/Components.swift. Buttons
// follow the web's one button system: Inter semibold, sentence case. Primary =
// accent fill (leather by day, gold leaf by night); secondary = quiet bordered fill.

/**
 * A card surface, optionally tappable with the iOS card press (wash + press-in).
 */
@Composable
fun LyceumCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    radius: Int = 14,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val m = if (onClick != null) modifier.fillMaxWidth().lyceumPress(radius.dp, onClick = onClick) else modifier.fillMaxWidth()
    Column(m.lyceumCard(padding = padding, radius = radius.dp)) { content() }
}

/**
 * Section heading: a gilt diamond, Cinzel caps, and a gold rule that fades out
 * toward the trailing edge (or into the trailing control) — iOS `SectionTitle`.
 */
@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        GiltDiamond(5.5.dp)
        Text(
            title.uppercase(),
            style = display(14).copy(color = Theme.ink, letterSpacing = 1.6.sp),
            maxLines = 1,
            modifier = Modifier.semantics { heading() },
        )
        Box(
            Modifier
                .weight(1f)
                .widthIn(min = 12.dp)
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(Theme.ornament.copy(alpha = 0.55f), Theme.ornament.copy(alpha = 0f)))),
        )
        trailing?.invoke()
    }
}

/** The older name. */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier) = SectionTitle(title, modifier)

/** Small uppercase label (the web's `.eyebrow`). */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = Theme.inkSoft) {
    Text(
        text.uppercase(),
        style = ui(12, FontWeight.SemiBold).copy(color = color, letterSpacing = 0.8.sp).captionScaled(12f),
        modifier = modifier,
    )
}

enum class PillTone { Accent, Quiet, Success, Warning, Danger }

/** A compact status chip: "Live", "Test", "Draft", "You". */
@Composable
fun Pill(text: String, tone: PillTone = PillTone.Quiet, modifier: Modifier = Modifier) {
    val (fg, bg) = when (tone) {
        PillTone.Accent -> Theme.onAccent to Theme.accent
        PillTone.Quiet -> Theme.inkSoft to Theme.tint
        PillTone.Success -> Theme.success to Theme.successFill
        PillTone.Warning -> Theme.warning to Theme.warningFill
        PillTone.Danger -> Theme.danger to Theme.dangerFill
    }
    Text(
        text,
        style = ui(12, FontWeight.SemiBold).copy(color = fg).captionScaled(12f),
        modifier = modifier.clip(CircleShape).background(bg).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** The pill on a currently-taught course. */
@Composable
fun LivePill() = Pill("Live", PillTone.Accent)

/** Tints every case-insensitive occurrence of [query] within [text] (bold, in the accent). */
fun searchHighlighted(text: String, query: String?, color: Color = Theme.accentText): AnnotatedString {
    val q = query?.trim().orEmpty()
    if (q.isEmpty()) return AnnotatedString(text)
    // Titles carry non-breaking spaces around their math (keepMathTogether); a
    // typed query has plain ones. Same length, so match on a plain copy.
    val plain = text.replace('\u00A0', ' ')
    return buildAnnotatedString {
        var idx = 0
        while (true) {
            val found = plain.indexOf(q, idx, ignoreCase = true)
            if (found < 0) break
            append(text.substring(idx, found))
            withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) { append(text.substring(found, found + q.length)) }
            idx = found + q.length
        }
        append(text.substring(idx))
    }
}

/** "2:05:16", or "5:42" under an hour. */
fun formatDuration(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%d:%02d", m, s)
}

/**
 * A lecture title without the "– Lecture 3 (Linear Algebra)" tail the playlist
 * adds, which the screen already says in its own label.
 */
fun displayTitle(title: String): String {
    val stripped = title.replace(Regex("""\s*[–—-]\s*(Lecture|Lesson)\s+\d+[A-Za-z]?\s*(\([^)]*\))?\s*$"""), "")
    // "Ax = b" never splits at its = (a search result broke before "= b").
    return keepMathTogether(stripped.ifEmpty { title })
}

/** The course named in a review card's source, "… (University Physics II)". */
fun courseName(fromSource: String): String =
    Regex("""\(([^)]*)\)\s*$""").find(fromSource)?.groupValues?.get(1)?.trim() ?: fromSource

/** Non-breaking spaces around = and the like, so "Ax = 0" never splits across lines. */
fun keepMathTogether(s: String): String {
    var out = s
    for (op in listOf("=", "≠", "≤", "≥", "<", ">", "+", "−", "×", "→")) {
        out = out.replace(" $op ", " $op ")
    }
    return out
}

/** Full-screen spinner on the page, so a load never flashes. */
@Composable
fun LoadingScreen() {
    Box(Modifier.fillMaxSize().background(Theme.page), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = Theme.link)
    }
}

/**
 * A load failure with a way out: what went wrong and a Try again button — iOS
 * `LoadFailedView` (ContentUnavailableView).
 */
@Composable
fun LoadFailed(
    title: String = "Couldn't load this",
    message: String = "Check your connection and try again.",
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        // ContentUnavailableView's margins: 32 at the sides, 14 above and below its content.
        modifier.fillMaxSize().background(Theme.page).padding(horizontal = 32.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // iOS's ContentUnavailableView draws the symbol in the label's ink at half strength,
        // and spaces symbol, title, message and button as below (measured on the simulator).
        Icon(SfGlyphs.wifiSlash, contentDescription = null, tint = Theme.ink.copy(alpha = 0.5f))
        Spacer(Modifier.height(21.dp))
        // iOS's ContentUnavailableView sets its label bold over the semibold we ask for.
        Text(title, style = serif(20, FontWeight.Bold).copy(textAlign = TextAlign.Center))
        Spacer(Modifier.height(2.5.dp))
        Text(message, style = serif(16).copy(color = Theme.inkSoft, textAlign = TextAlign.Center))
        if (onRetry != null) {
            Spacer(Modifier.height(30.dp))
            Text(
                "Try again",
                style = ui(16, FontWeight.SemiBold).copy(color = Theme.link),
                // iOS .bordered tinted with the link ink: a capsule of the link colour, faint.
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (com.timpsonlyceum.lyceum.ui.theme.ThemeState.dark) Color(0xFF3F2B10) else Color(0xFFE3CDC8))
                    .clickable(onClick = onRetry)
                    .padding(horizontal = 10.5.dp, vertical = 5.dp),
            )
        }
    }
}

/** The older name: a title and the reason under it. */
@Composable
fun ErrorScreen(title: String, detail: String?, onRetry: (() -> Unit)? = null) =
    LoadFailed(title = title, message = detail?.takeIf { it.isNotBlank() } ?: "Check your connection and try again.", onRetry = onRetry)

/** A quiet empty state inside a section. */
@Composable
fun EmptyNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = serif(16).copy(color = Theme.inkSoft),
        modifier = modifier.fillMaxWidth().lyceumCard(),
    )
}

@Composable
fun PrimaryButton(
    title: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(12.dp)
    val surface = when {
        !enabled -> Modifier.clip(shape).background(Theme.tint)
        destructive -> Modifier.clip(shape).background(Theme.dangerLine)
        else -> Modifier.accentFill()
    }
    Box(
        modifier
            .fillMaxWidth()
            .lyceumPress(12.dp, enabled = enabled && !loading) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .then(surface)
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(color = Theme.onAccent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
        } else {
            Text(
                title,
                style = ui(16, FontWeight.SemiBold).copy(
                    color = if (enabled) Theme.onAccent else Theme.inkSoft.copy(alpha = 0.76f), // iOS letters every enabled kind in onAccent; disabled reads a shade lighter than its 0.8 (measured)
                ),
            )
        }
    }
}

/**
 * The quieter action beside a primary one: lettered and edged in the accent, so it
 * reads as a button (not a field) on the light page.
 */
@Composable
fun SecondaryButton(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier
            .fillMaxWidth()
            .lyceumPress(12.dp, onClick = onClick)
            .clip(shape)
            .background(Theme.button)
            .border(1.dp, Theme.accent.copy(alpha = 0.55f), shape)
            .padding(vertical = 15.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            // A drawn SF glyph takes the box iOS gives it at the 16 pt label size; Material icons stay 18 dp.
            Icon(icon, contentDescription = null, tint = Theme.accentText, modifier = if (!icon.name.startsWith("sf_")) Modifier.size(18.dp) else Modifier.size(SfGlyphs.sized(icon, 16f)))
            Spacer(Modifier.width(8.dp))
        }
        Text(title, style = ui(16, FontWeight.SemiBold).copy(color = Theme.accentText))
    }
}

/**
 * The prompt shown where an account genuinely buys something — a saved score, a
 * place on the board: a quiet line saying what signing in is for, and a link that
 * does it — iOS `SignInPrompt`. "…save it" fits a result screen with a score on
 * it; elsewhere pass an [actionTitle] such as "Sign in".
 */
@Composable
fun SignInPrompt(
    message: String,
    actionTitle: String = "Sign in to save it",
    /** Hug its text (iOS's VStack sizing) so a leading parent sets it at the start. */
    hug: Boolean = false,
    onSignIn: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = if (hug) Modifier else Modifier.fillMaxWidth(),
    ) {
        Text(message, style = ui(14).copy(color = Theme.inkSoft, textAlign = TextAlign.Center))
        Text(
            actionTitle,
            style = ui(15, FontWeight.SemiBold).copy(color = Theme.link),
            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onSignIn).padding(horizontal = 6.dp),
        )
    }
}

/** One-line label + value row used through the progress and grade screens. */
@Composable
fun StatRow(label: String, value: String, valueColor: Color = Theme.ink) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = serif(15).copy(color = Theme.inkSoft), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = ui(15, FontWeight.SemiBold).copy(color = valueColor, fontFeatureSettings = "tnum"))
    }
}

/**
 * App Store–style expandable body text: truncated to [lineLimit], with an inline
 * "More" that expands it in place. The toggle only appears when the text overflows.
 */
@Composable
fun ExpandableText(text: String, modifier: Modifier = Modifier, lineLimit: Int = 3) {
    var expanded by remember(text) { mutableStateOf(false) }
    var truncated by remember(text) { mutableStateOf(false) }
    Column(modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text,
            style = serif(16),
            maxLines = if (expanded) Int.MAX_VALUE else lineLimit,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { r: TextLayoutResult -> if (!expanded) truncated = r.hasVisualOverflow },
        )
        if (truncated || expanded) {
            Text(
                if (expanded) "Show less" else "More",
                style = ui(15, FontWeight.SemiBold).copy(color = Theme.link),
                modifier = Modifier.clickable { expanded = !expanded },
            )
        }
    }
}

/**
 * The close control on a running drill. A drill is a full-screen task, so without
 * this there is no way out but the system back gesture; iOS puts an ✕ in the bar.
 */
@Composable
fun DrillCloseButton(onClose: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier) { ChromeDisc(ChromeGlyphs.xmark, "Close drill", onClose) }
}

/**
 * Like `Arrangement.spacedBy(space, Alignment.CenterVertically)`, but the block sits a little
 * above the middle (at [bias] of the free space): a drill's result screen, where iOS centres it
 * in a shorter area (its taller status bar and home indicator), so it reads that much higher.
 */
fun spacedAboveCenter(space: androidx.compose.ui.unit.Dp, bias: Float = 0.43f) = object : Arrangement.Vertical {
    override val spacing = space
    override fun androidx.compose.ui.unit.Density.arrange(totalSize: Int, sizes: IntArray, outPositions: IntArray) {
        val gap = space.roundToPx()
        val used = sizes.sum() + gap * (sizes.size - 1).coerceAtLeast(0)
        var y = Math.round((totalSize - used).coerceAtLeast(0) * bias)
        sizes.forEachIndexed { i, s -> outPositions[i] = y; y += s + gap }
    }
}
