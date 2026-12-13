package com.timpsonlyceum.ludus.core

import androidx.compose.runtime.snapshots.Snapshot

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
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
    // A gradient (brush) text with a shadow: Android paints the shadow with the text's shader — the
    // gradient's colours — where iOS paints it in the shadow's colour (the 3-2-1's digits got a gold
    // shadow instead of a dark one). Draw the shadow as its own pass: the same text in the shadow's
    // colour, offset (and blurred), under the gradient text drawn without one.
    val sh = style.shadow
    if (style.brush != null && sh != null && sh.color.isSpecified && sh.color.alpha > 0f) {
        Box(modifier) {
            LuText(text, style.copy(color = sh.color, shadow = if (sh.blurRadius > 0f) Shadow(sh.color, Offset.Zero, sh.blurRadius) else null),
                Color.Unspecified, Modifier.clearAndSetSemantics {}.offset { IntOffset(sh.offset.x.roundToInt(), sh.offset.y.roundToInt()) },
                maxLines, minimumScaleFactor, align)
            LuText(text, style.copy(shadow = null), color, Modifier, maxLines, minimumScaleFactor, align)
        }
        return
    }
    val st = style.copy(color = if (color.isSpecified) color else style.color, textAlign = align)
    val text = iosBreaks(text)
    if (minimumScaleFactor >= 1f && maxLines <= 1) {
        // SwiftUI truncates the tail ("…") when a line doesn't fit; it never clips mid-glyph.
        BasicText(text = text, modifier = modifier, style = st, maxLines = maxLines, overflow = TextOverflow.Ellipsis, softWrap = false)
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
        fun measure(k: Float, overflow: TextOverflow = TextOverflow.Clip,
                    cons: Constraints = Constraints(maxWidth = c.maxWidth, maxHeight = c.maxHeight)): TextLayoutResult {
            val s = if (k == 1f) st else st.copy(
                fontSize = st.fontSize * k,
                letterSpacing = if (st.letterSpacing.isSpecified) st.letterSpacing * k else st.letterSpacing,
            )
            return measurer.measure(AnnotatedString(text), s, overflow = overflow, softWrap = maxLines > 1,
                maxLines = maxLines, constraints = cons)
        }
        fun overflows(r: TextLayoutResult) = r.didOverflowWidth || r.didOverflowHeight || r.hasVisualOverflow
        var k = 1f
        var r = measure(k)
        while (minimumScaleFactor < 1f && overflows(r) && k > minimumScaleFactor) {
            k = maxOf(minimumScaleFactor, k - 0.04f)
            r = measure(k)
        }
        // Still too big at the smallest scale: SwiftUI truncates the tail with "…" (never a clip).
        if (overflows(r)) r = measure(k, TextOverflow.Ellipsis)
        var w = ceil(r.size.width.toFloat()).toInt().coerceIn(c.minWidth, c.maxWidth)
        val h = ceil(r.size.height.toFloat()).toInt().coerceIn(c.minHeight, c.maxHeight)
        var dx = 0f
        if (maxLines > 1 && c.hasBoundedWidth) {
            val pushed = noOrphanText(text, r)
            if (pushed != null) {
                val s2 = if (k == 1f) st else st.copy(fontSize = st.fontSize * k,
                    letterSpacing = if (st.letterSpacing.isSpecified) st.letterSpacing * k else st.letterSpacing)
                val r2 = measurer.measure(AnnotatedString(pushed), s2, overflow = TextOverflow.Clip, softWrap = true,
                    maxLines = maxLines, constraints = Constraints(maxWidth = c.maxWidth, maxHeight = c.maxHeight))
                if (pushOutFits(r, r2, c.maxWidth)) r = r2
            }
            // A wrapped SwiftUI Text is as wide as its longest line (Compose's paragraph is the full
            // width): report the lines' own width, so a card that hugs its text hugs it as on iOS.
            if (r.lineCount > 1) {
                var l = Float.MAX_VALUE
                var rt = -Float.MAX_VALUE
                for (i in 0 until r.lineCount) { l = minOf(l, r.getLineLeft(i)); rt = maxOf(rt, r.getLineRight(i)) }
                if (rt > l) {
                    val tight = rt - l
                    w = ceil(tight).toInt().coerceIn(c.minWidth, c.maxWidth)
                    dx = -l + (w - tight) * alignFactor(align)
                }
            }
        }
        val v = r to dx
        if (Snapshot.withoutReadObservation { holder.value } != v) holder.value = v
        // Report the baselines, as BasicText does, so `Modifier.alignByBaseline()` works on wrapping/shrinking text.
        layout(w, h, mapOf(FirstBaseline to r.firstBaseline.roundToInt(), LastBaseline to r.lastBaseline.roundToInt())) {}
    }
}

/**
 * Break opportunities iOS doesn't take: CoreText never starts a line with a spaced dash ("alone — then"
 * wraps as "alone —" / "then", where ICU would put "— then" on the new line). The space before a dash
 * becomes a no-break space (same width), so the dash stays with the word before it.
 */
fun iosBreaks(s: String): String =
    if (s.indexOf(" —") < 0 && s.indexOf(" –") < 0) s else s.replace(" —", "\u00A0—").replace(" –", "\u00A0–")

private fun alignFactor(a: TextAlign): Float = when (a) {
    TextAlign.Center -> 0.5f
    TextAlign.End, TextAlign.Right -> 1f
    else -> 0f
}

/**
 * iOS's "no lone last word" (TextKit's push-out): when the last line of a wrapped paragraph is one
 * word, the line before's last word moves down to join it — the text with a line break there, or
 * null when there's nothing to do. [pushOutFits] says whether iOS keeps it.
 */
fun noOrphanText(text: String, r: TextLayoutResult): String? {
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
    val space = prev.lastIndexOfAny(charArrayOf(' ', '\t'))
    if (space < 0) return null                              // a one-word line before it: leave it
    val at = prevStart + space
    return text.substring(0, at) + "\n" + text.substring(at + 1)
}

/**
 * iOS keeps a push-out when nothing else moves (same line count, nothing clipped) and the new last
 * line is at most 1.72 × the line it left. Measured on iOS (New York black): pushed "You won /
 * Echo's Cave!" (1.45) and "You won / Rana's Editor!" (1.68); kept "You won Minerva's / Owl!" (1.77),
 * "You won Synonym / Snake!" (1.96) and the pause card's "Times Table / Ninja" (2.3).
 * The cut sits between Rana (1.68) and Minerva (1.77) at 1.69, not at the top of that gap: the
 * same ratios are smaller in the Android serif (Source Serif 4 Black, opsz 8: Rana 1.61, Minerva 1.71),
 * and at 1.72 Android pushed "Minerva's Owl!" down where iOS doesn't.
 */
fun pushOutFits(r: TextLayoutResult, pushed: TextLayoutResult, @Suppress("UNUSED_PARAMETER") width: Int): Boolean {
    if (pushed.lineCount != r.lineCount || pushed.didOverflowHeight || pushed.didOverflowWidth) return false
    val n = pushed.lineCount
    val lastW = pushed.getLineRight(n - 1) - pushed.getLineLeft(n - 1)
    val prevW = pushed.getLineRight(n - 2) - pushed.getLineLeft(n - 2)
    return lastW <= 1.69f * prevW
}

/** The width that carried a lone last word down (kept for older callers; LuText uses [noOrphanText]). */
fun noOrphanWidth(text: String, r: TextLayoutResult): Int? {
    if (noOrphanText(text, r) == null) return null
    val n = r.lineCount
    val prevWidth = r.getLineRight(n - 2) - r.getLineLeft(n - 2)
    return (prevWidth - 1f).toInt().coerceAtLeast(1)
}

/** [TextMeasurer.measure] with iOS's line breaking (see [noOrphanText]) — for text drawn in a canvas. */
fun TextMeasurer.luLayoutText(text0: String, style: TextStyle, constraints: Constraints, maxLines: Int = Int.MAX_VALUE,
                              density: androidx.compose.ui.unit.Density? = null): TextLayoutResult {
    val text = iosBreaks(text0)
    fun m(t: String) = if (density != null)
        measure(AnnotatedString(t), style, maxLines = maxLines, constraints = constraints, density = density)
    else measure(AnnotatedString(t), style, maxLines = maxLines, constraints = constraints)
    val r = m(text)
    if (!constraints.hasBoundedWidth) return r
    val pushed = noOrphanText(text, r) ?: return r
    val r2 = m(pushed)
    return if (pushOutFits(r, r2, constraints.maxWidth)) r2 else r
}
