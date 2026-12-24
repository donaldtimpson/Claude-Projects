package com.timpsonlyceum.lyceum.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.expandVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui

// Shared building blocks for the quizzing/practice UI — the lecture quiz, the
// course test and review, the daily review, and the drills all draw from here so
// they read as one interface — a port of iOS QuizKit.swift and MCQCard.

/** iOS `Haptics`: success / error notifications and a light tap. */
object Haptics {
    fun success(view: View) {
        view.performHapticFeedback(
            if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY,
        )
    }

    fun error(view: View) {
        view.performHapticFeedback(
            if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS,
        )
    }

    fun tap(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }
}

/** A slim gold progress bar, 0..1 — a sliver even at zero, so it reads as a progress bar. */
@Composable
fun QuizProgressBar(fraction: Float, modifier: Modifier = Modifier) {
    val f by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(250),
        label = "quiz-progress",
    )
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape)
            .background(Theme.tint)
    ) {
        val w = maxOf(6.dp, maxWidth * f)
        Box(
            Modifier
                .fillMaxHeight()
                .width(w)
                .clip(CircleShape)
                .background(Gilt.bar)
        ) {
            // The leaf's top highlight.
            Box(
                Modifier
                    .padding(horizontal = 3.dp)
                    .padding(top = 1.dp)
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.45f))
            )
        }
    }
}

/** A live streak pill (🔥 N), dimmed at zero. */
@Composable
fun StreakPill(streak: Int) {
    Row(
        Modifier
            .alpha(if (streak > 0) 1f else 0.4f)
            .clip(CircleShape)
            .background(Theme.tint)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("🔥", fontSize = 12.sp)
        Text("$streak", style = ui(15, FontWeight.Bold).copy(color = Theme.ink, fontFeatureSettings = "tnum"))
    }
}

/**
 * Android's emoji font (Noto) draws a flag about 1.3× the size Apple's does at the same
 * point size (34×25 dp against 26×18 pt at 30), so every flag here is set at this
 * fraction of the size iOS uses for it, and the two read the same.
 */
const val FLAG_EMOJI_SCALE = 0.77f

/** [text] with each flag (a regional-indicator pair) at [FLAG_EMOJI_SCALE] of the run's size. */
fun flagsScaled(text: String): androidx.compose.ui.text.AnnotatedString =
    androidx.compose.ui.text.buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val n = Character.charCount(cp)
            if (cp in 0x1F1E6..0x1F1FF) {
                var end = i + n
                if (end < text.length && text.codePointAt(end) in 0x1F1E6..0x1F1FF) end += Character.charCount(text.codePointAt(end))
                withStyle(androidx.compose.ui.text.SpanStyle(fontSize = androidx.compose.ui.unit.TextUnit(FLAG_EMOJI_SCALE, androidx.compose.ui.unit.TextUnitType.Em))) {
                    append(text.substring(i, end))
                }
                i = end
            } else {
                append(text.substring(i, i + n))
                i += n
            }
        }
    }

/**
 * Splits a leading flag emoji off the front of an option label.
 *
 * A regional-indicator pair has to be drawn by the system emoji font; left inside
 * a run styled with our serif face it can fail to compose into a flag and shows
 * as two boxed letters instead. So the flag becomes its own text run.
 */
private fun flagSplit(s: String): Pair<String?, String> {
    if (s.isEmpty()) return null to s
    val cp = s.codePointAt(0)
    if (cp in 0x1F1E6..0x1F1FF) {
        // A flag is two regional indicators.
        var end = Character.charCount(cp)
        if (end < s.length) {
            val cp2 = s.codePointAt(end)
            if (cp2 in 0x1F1E6..0x1F1FF) end += Character.charCount(cp2)
        }
        return s.substring(0, end) to s.substring(end).trimStart()
    }
    return null to s
}

/**
 * The shared multiple-choice option list with reveal colouring. The parent owns
 * the selection and reveal state.
 *
 * Same answer states as the web: the right answer green with ✓, a wrong pick red
 * with ✗, everything else dimmed. [grid] lays the options out as 2×2 tiles for
 * short answers (the drills); the default list suits prose options.
 */
@Composable
fun OptionButtons(
    options: List<String>,
    correctIndex: Int,
    selected: Int?,
    revealed: Boolean,
    grid: Boolean = false,
    onSelect: (Int) -> Unit,
) {
    val view = LocalView.current

    fun tap(i: Int) {
        if (!revealed) {
            Haptics.tap(view)
            onSelect(i)
        }
    }

    fun fill(i: Int): Color = when {
        !revealed -> if (i == selected) Theme.tint else Theme.field
        i == correctIndex -> Theme.successFill
        i == selected -> Theme.dangerFill
        else -> Theme.field
    }

    fun border(i: Int): Color = when {
        !revealed -> if (i == selected) Theme.accentText else Theme.line
        i == correctIndex -> Theme.successLine
        i == selected -> Theme.dangerLine
        else -> Theme.line
    }

    fun ink(i: Int): Color = when {
        !revealed -> Theme.ink
        i == correctIndex || i == selected -> Theme.ink
        else -> Theme.inkSoft.copy(alpha = 0.8f)
    }

    if (grid) {
        // A fixed two-column layout rather than a lazy grid: option counts are
        // tiny and nesting a lazy grid inside a scrolling parent needs a height
        // it cannot work out for itself.
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            options.indices.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
                    pair.forEach { i ->
                        OptionTile(
                            label = options[i],
                            fill = fill(i),
                            border = border(i),
                            ink = ink(i),
                            enabled = !revealed,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        ) { tap(i) }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.indices.forEach { i ->
                OptionRow(
                    label = options[i],
                    fill = fill(i),
                    border = border(i),
                    ink = ink(i),
                    bold = revealed && i == correctIndex,
                    enabled = !revealed,
                    trailing = when {
                        revealed && i == correctIndex -> Triple(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.checkCircleFill, Theme.successLine, "Correct answer")
                        revealed && i == selected -> Triple(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.xmarkCircleFill, Theme.dangerLine, "Your answer")
                        else -> null
                    },
                ) { tap(i) }
            }
        }
    }
}

@Composable
private fun OptionRow(
    label: String,
    fill: Color,
    border: Color,
    ink: Color,
    bold: Boolean,
    enabled: Boolean,
    trailing: Triple<androidx.compose.ui.graphics.vector.ImageVector, Color, String>?,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    val (flag, rest) = flagSplit(label)
    Row(
        Modifier
            .fillMaxWidth()
            .testTag("answerOption")
            .clip(shape)
            .background(fill)
            .border(0.75.dp, border, shape)   // iOS strokes 1.5 on the edge, then clips: 0.75 shows
            // Once revealed the option takes no touches at all (iOS allowsHitTesting(false)),
            // so a tap on it falls through to the card's tap-to-continue.
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (flag != null) Text(flag, fontSize = (20 * FLAG_EMOJI_SCALE).sp)
        Text(
            keepMathTogether(rest),
            style = serif(17, if (bold) FontWeight.SemiBold else FontWeight.Normal).copy(color = ink),
            modifier = Modifier.weight(1f),
        )
        trailing?.let { (icon, tint, label) ->
            // iOS: the symbol at the 17 pt body size.
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(SfGlyphs.sized(icon, 17f)))
        }
    }
}

/** Big centred tile — a larger target, harder to mis-tap. */
@Composable
private fun OptionTile(
    label: String,
    fill: Color,
    border: Color,
    ink: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val (flag, rest) = flagSplit(label)
    Column(
        modifier
            // iOS's minHeight is the label's, inside its 8pt padding: 76 + 16 overall.
            .heightIn(min = if (flag == null) 92.dp else 108.dp)
            .clip(shape)
            .background(fill)
            .border(1.dp, border, shape)   // iOS strokes 2 on the edge, then clips: 1 shows
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (flag != null) {
            Text(flag, fontSize = (30 * FLAG_EMOJI_SCALE).sp)
            Spacer(Modifier.height(5.dp))
        }
        Text(
            rest,
            style = ui(if (flag != null) 18 else 24, FontWeight.SemiBold).copy(color = ink, textAlign = TextAlign.Center),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * A custom on-screen number pad — big targets, always visible, no system
 * keyboard. Non-negative integers, which is what the arithmetic drill needs.
 */
@Composable
fun NumericKeypad(
    entry: String,
    unit: String? = null,
    enabled: Boolean = true,
    onEntryChange: (String) -> Unit,
) {
    val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "C", "0", "⌫")
    val view = LocalView.current

    fun tap(key: String) {
        if (!enabled) return
        Haptics.tap(view)
        when (key) {
            "C" -> onEntryChange("")
            "⌫" -> onEntryChange(entry.dropLast(1))
            else -> if (entry.length < 7) onEntryChange(entry + key)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.alpha(if (enabled) 1f else 0.55f)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Theme.tint)
                .padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.Bottom,
        ) {
            // An empty well shows a quiet "?" rather than a "0" that reads as typed.
            Text(
                entry.ifEmpty { "?" },
                style = ui(40, FontWeight.SemiBold).copy(
                    color = if (entry.isEmpty()) Theme.inkSoft else Theme.ink,
                    fontFeatureSettings = "tnum",
                ),
            )
            unit?.let {
                Spacer(Modifier.width(6.dp))
                Text(it, style = ui(20).copy(color = Theme.inkSoft), modifier = Modifier.padding(bottom = 6.dp))
            }
        }
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { key ->
                    Box(
                        Modifier
                            .weight(1f)
                            // A disabled SwiftUI plain button dims its label again on
                            // top of the pad's 0.55, so the keys fade well past the well.
                            .alpha(if (enabled) 1f else 0.5f)
                            .heightIn(min = 54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Theme.field)
                            .border(0.5.dp, Theme.line, RoundedCornerShape(12.dp))   // iOS: stroke 1, clipped to 0.5
                            .clickable(enabled = enabled) { tap(key) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            key,
                            style = ui(26, FontWeight.Medium).copy(color = if (key == "C") Theme.danger else Theme.ink),
                        )
                    }
                }
            }
        }
    }
}

/**
 * One multiple-choice question: tap an option to answer — it grades and reveals
 * at once (no Check) — read the explanation, then tap anywhere to continue (no
 * Continue button). iOS `MCQCard`; give it a fresh `key` per question to reset.
 * A prompt with `$` math renders through KaTeX.
 */
@Composable
fun MCQCard(
    prompt: String,
    options: List<String>,
    correctIndex: Int,
    explanation: String,
    progress: String,
    modifier: Modifier = Modifier,
    progressFraction: Float? = null,
    onContinue: (chosen: Int, correct: Boolean) -> Unit,
) {
    var selected by remember { mutableStateOf<Int?>(null) }
    var revealed by remember { mutableStateOf(false) }
    val view = LocalView.current

    Column(
        modifier
            .fillMaxWidth()
            .clickable(
                enabled = revealed,
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
            ) { onContinue(selected ?: 0, selected == correctIndex) },
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        progressFraction?.let { QuizProgressBar(it) }

        if (progress.isNotEmpty()) {
            Text(
                progress,
                style = ui(14, FontWeight.Medium).copy(color = Theme.inkSoft, fontFeatureSettings = "tnum", textAlign = TextAlign.Center),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (prompt.contains("$")) {
            MathWebView(prompt)
        } else {
            Text(keepMathTogether(prompt), style = serif(20, FontWeight.Medium).copy(color = Theme.ink))
        }

        OptionButtons(options, correctIndex, selected, revealed) { i ->
            if (!revealed) {
                selected = i
                revealed = true
                if (i == correctIndex) Haptics.success(view) else Haptics.error(view)
            }
        }

        AnimatedVisibility(revealed, enter = fadeIn(tween(200)) + expandVertically(tween(200))) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (explanation.isNotEmpty()) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Theme.tint)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Eyebrow("Explanation")
                        Text(explanation, style = serif(16).copy(color = Theme.ink))
                    }
                }
                Text(
                    "Tap to continue",
                    style = ui(14).copy(color = Theme.inkSoft, textAlign = TextAlign.Center),
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp).semantics { contentDescription = "Tap to continue" },
                )
            }
        }
    }
}
