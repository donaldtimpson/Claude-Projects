package com.timpsonlyceum.ludus.core

import androidx.compose.runtime.snapshots.Snapshot

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.graphics.isSpecified
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * SwiftUI `Text` with its modifiers in one call:
 *
 *     Text(s).font(luFont(19)).foregroundStyle(Color(hex: Lu.ink))
 *         .lineLimit(1).minimumScaleFactor(0.6).multilineTextAlignment(.center)
 *   → LuText(s, luFont(19f), colorHex(Lu.ink), maxLines = 1, minimumScaleFactor = 0.6f, align = TextAlign.Center)
 *
 * With `minimumScaleFactor < 1` the text shrinks (in 4 % steps, down to that factor) until it fits
 * its width and `maxLines`, as SwiftUI does — measured in one layout pass, never a re-composition.
 * `.fixedSize()` text = the default here (a single line takes its natural width when unconstrained).
 *
 * Wrapping text breaks as iOS does: Android wraps greedily, iOS won't leave a lone word on the last
 * line of a paragraph — it carries the line before's last word down with it (when that doesn't add
 * a line). [luLayoutText] does the same.
 */
@Composable
fun LuText(
    text: String,
    style: TextStyle,
    color: Color = Color.Unspecified,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    minimumScaleFactor: Float = 1f,
    align: TextAlign = TextAlign.Start,
) {
    val st = style.copy(color = if (color.isSpecified) color else style.color, textAlign = align)
    if (minimumScaleFactor >= 1f && maxLines <= 1) {
        BasicText(text = text, modifier = modifier, style = st, maxLines = maxLines, overflow = TextOverflow.Clip, softWrap = false)
        return
    }
    val measurer = rememberTextMeasurer(cacheSize = 8)
    // Written in measure, read in draw: a new layout (new text, same size) must redraw.
    // [0] = the layout, [1] = its x offset in the node (px), as a Float.
    val holder = remember { androidx.compose.runtime.mutableStateOf<Pair<TextLayoutResult, Float>?>(null, androidx.compose.runtime.structuralEqualityPolicy()) }
    Layout(
        content = {},
        modifier = modifier
            .semantics { this.text = AnnotatedString(text) }
            .drawWithContent {
                holder.value?.let { (r, dx) ->
                    if (dx != 0f) {
                        drawContext.transform.translate(dx, 0f)
                        drawText(r)
                        drawContext.transform.translate(-dx, 0f)
                    } else drawText(r)
                }
            },
    ) { _, c ->
        fun measure(k: Float, cons: Constraints = Constraints(maxWidth = c.maxWidth, maxHeight = c.maxHeight)): TextLayoutResult {
            val s = if (k == 1f) st else st.copy(
                fontSize = st.fontSize * k,
                letterSpacing = if (st.letterSpacing.isSpecified) st.letterSpacing * k else st.letterSpacing,
            )
            return measurer.measure(AnnotatedString(text), s, overflow = TextOverflow.Clip, softWrap = maxLines > 1,
                maxLines = maxLines, constraints = cons)
        }
        var k = 1f
        var r = measure(k)
        while (minimumScaleFactor < 1f && (r.didOverflowWidth || r.didOverflowHeight || r.hasVisualOverflow) && k > minimumScaleFactor) {
            k = maxOf(minimumScaleFactor, k - 0.04f)
            r = measure(k)
        }
        val w = ceil(r.size.width.toFloat()).toInt().coerceIn(c.minWidth, c.maxWidth)
        val h = ceil(r.size.height.toFloat()).toInt().coerceIn(c.minHeight, c.maxHeight)
        var dx = 0f
        if (maxLines > 1) {
            val narrow = noOrphanWidth(text, r)
            if (narrow != null) {
                val r2 = measure(k, Constraints(maxWidth = narrow, maxHeight = c.maxHeight))
                if (r2.lineCount == r.lineCount && !r2.didOverflowHeight && !r2.didOverflowWidth) {
                    r = r2
                    dx = (w - r2.size.width) * alignFactor(align)
                }
            }
        }
        val v = r to dx
        if (Snapshot.withoutReadObservation { holder.value } != v) holder.value = v
        // Report the baselines, as BasicText does, so `Modifier.alignByBaseline()` works on wrapping/shrinking text.
        layout(w, h, mapOf(FirstBaseline to r.firstBaseline.roundToInt(), LastBaseline to r.lastBaseline.roundToInt())) {}
    }
}

private fun alignFactor(a: TextAlign): Float = when (a) {
    TextAlign.Center -> 0.5f
    TextAlign.End, TextAlign.Right -> 1f
    else -> 0f
}

/**
 * iOS's "no lone last word": when the last line of a wrapped paragraph is one word, the width (px)
 * that carries the line before's last word down to it — or null when there's nothing to do.
 */
fun noOrphanWidth(text: String, r: TextLayoutResult): Int? {
    val n = r.lineCount
    if (n < 2) return null
    val lastStart = r.getLineStart(n - 1)
    val lastEnd = r.getLineEnd(n - 1)
    if (lastStart >= text.length) return null
    val last = text.substring(lastStart, minOf(lastEnd, text.length)).trim()
    if (last.isEmpty() || last.any { it.isWhitespace() }) return null
    // a hard line break before it: the last line is its own paragraph's only line
    if (lastStart > 0 && text[lastStart - 1] == '\n') return null
    val prevStart = r.getLineStart(n - 2)
    val prev = text.substring(prevStart, minOf(r.getLineEnd(n - 2), text.length)).trimEnd()
    if (!prev.any { it.isWhitespace() }) return null       // a one-word line before it: leave it
    val prevWidth = r.getLineRight(n - 2) - r.getLineLeft(n - 2)
    // Narrower than that line by half its last word: "width − 1 px" sat on a rounding edge (the
    // breaker still fitted the word: "You won Echo's / Cave!" where iOS has "You won / Echo's Cave!").
    val wordStart = prevStart + prev.lastIndexOfAny(charArrayOf(' ', '\t')) + 1
    val lastChar = (prevStart + prev.length - 1).coerceIn(wordStart, text.length - 1)
    val wordW = abs(r.getBoundingBox(lastChar).right - r.getBoundingBox(wordStart).left)
    return (prevWidth - maxOf(2f, wordW / 2)).toInt().coerceAtLeast(1)
}

/** [TextMeasurer.measure] with iOS's line breaking (see [noOrphanWidth]) — for text drawn in a canvas. */
fun TextMeasurer.luLayoutText(text: String, style: TextStyle, constraints: Constraints, maxLines: Int = Int.MAX_VALUE,
                              density: androidx.compose.ui.unit.Density? = null): TextLayoutResult {
    fun m(c: Constraints) = if (density != null)
        measure(AnnotatedString(text), style, maxLines = maxLines, constraints = c, density = density)
    else measure(AnnotatedString(text), style, maxLines = maxLines, constraints = c)
    val r = m(constraints)
    val narrow = noOrphanWidth(text, r) ?: return r
    val r2 = m(Constraints(maxWidth = narrow, maxHeight = constraints.maxHeight))
    return if (r2.lineCount == r.lineCount && !r2.didOverflowHeight) r2 else r
}
