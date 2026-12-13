package com.timpsonlyceum.ludus.games.library

import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

// MARK: - The Library's private helpers (no Swift counterpart: SwiftUI gives these for free)
//
// `LibRich` is SwiftUI's concatenated `Text` (`Text(a).font(x) + Text(b).font(y)`) with
// `.lineLimit(n).minimumScaleFactor(k)`: an AnnotatedString whose spans carry their own fonts,
// shrunk as one picture until it fits (SwiftUI scales every run by the same factor).

/** A span in a TextStyle's font (size, weight, family, tracking) and an optional colour. */
internal fun TextStyle.span(color: Color = Color.Unspecified): SpanStyle =
    toSpanStyle().let { if (color.isSpecified) it.copy(color = color) else it }

/** `Text(a) + Text(b) …` builder. */
internal fun rich(build: AnnotatedString.Builder.() -> Unit): AnnotatedString = buildAnnotatedString(build)

internal fun AnnotatedString.Builder.run(text: String, style: TextStyle, color: Color = Color.Unspecified) {
    withStyle(style.span(color)) { append(text) }
}

/**
 * Rich text, shrunk uniformly (down to [minimumScaleFactor]) until it fits its width and [maxLines].
 * [style] is the base style (alignment, default font/colour); spans override it.
 */
@Composable
internal fun LibRich(
    text: AnnotatedString,
    style: TextStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    minimumScaleFactor: Float = 1f,
    align: TextAlign = TextAlign.Start,
) {
    val st = style.copy(textAlign = align)
    val measurer = rememberTextMeasurer(cacheSize = 8)
    val holder = remember { mutableStateOf<Pair<TextLayoutResult, Float>?>(null, referentialEqualityPolicy()) }
    Layout(
        content = {},
        modifier = modifier
            .semantics { this.text = text }
            .drawWithContent {
                val (r, k) = holder.value ?: return@drawWithContent
                // Centre / right alignment of a shrunk single block: SwiftUI keeps it in its frame.
                val w = r.size.width * k
                val dx = when (align) {
                    TextAlign.Center -> (size.width - w) / 2
                    TextAlign.End, TextAlign.Right -> size.width - w
                    else -> 0f
                }
                translate(max(0f, dx), 0f) { scale(k, k, pivot = androidx.compose.ui.geometry.Offset.Zero) { drawText(r) } }
            },
    ) { _, c ->
        val wide = if (c.hasBoundedWidth) c.maxWidth else Constraints.Infinity
        fun measure(maxW: Int): TextLayoutResult = measurer.measure(
            text, st, overflow = TextOverflow.Clip, softWrap = maxLines > 1, maxLines = maxLines,
            constraints = Constraints(maxWidth = maxW),
        )
        var k = 1f
        var r = measure(wide)
        if (maxLines == 1) {
            // One line: shrink the natural width into the box.
            val natural = measurer.measure(text, st, softWrap = false, maxLines = 1)
            if (c.hasBoundedWidth && natural.size.width > c.maxWidth) {
                k = max(minimumScaleFactor, c.maxWidth.toFloat() / natural.size.width)
            }
            r = natural
        } else {
            // Several lines: lay out at a wider measure (width / k) until it fits the line count.
            while ((r.didOverflowHeight || r.hasVisualOverflow || r.lineCount > maxLines || (r.didOverflowWidth)) && k > minimumScaleFactor && c.hasBoundedWidth) {
                k = max(minimumScaleFactor, k - 0.04f)
                r = measure((c.maxWidth / k).toInt())
            }
        }
        holder.value = r to k
        val w = if (align == TextAlign.Start || !c.hasBoundedWidth) ceil(r.size.width * k).toInt() else c.maxWidth
        val h = ceil(r.size.height * k).toInt()
        layout(min(max(w, c.minWidth), c.maxWidth), min(max(h, c.minHeight), c.maxHeight)) {}
    }
}

/** `libMarked` laid out as one text per part in a row. (Source Serif 4, the variable serif, loses
 *  the last glyph of a run that follows a differently styled run — "*c*up" drew "cu" — so the serif
 *  lesson word is built from separate texts, which draws the same picture.) */
@Composable
internal fun MarkedRow(s: String, base: Int, mark: Int, style: TextStyle) {
    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.Bottom) {
        s.split("*").forEachIndexed { i, p ->
            if (p.isEmpty()) return@forEachIndexed
            val marked = i % 2 == 1
            androidx.compose.foundation.text.BasicText(p, style = style.copy(color = com.timpsonlyceum.ludus.core.colorHex(if (marked) mark else base),
                textDecoration = if (marked) androidx.compose.ui.text.style.TextDecoration.Underline else null), maxLines = 1, softWrap = false)
        }
    }
}

/** An ellipse filling its box (SwiftUI `Ellipse()` as a clip / shadow shape). */
internal val OvalShape: Shape = GenericShape { s, _ -> addOval(Rect(0f, 0f, s.width, s.height)) }
