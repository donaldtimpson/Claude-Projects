package com.timpsonlyceum.ludus.core

import androidx.compose.runtime.snapshots.Snapshot

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.graphics.isSpecified
import kotlin.math.ceil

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
    if (minimumScaleFactor >= 1f) {
        BasicText(text = text, modifier = modifier, style = st, maxLines = maxLines, overflow = TextOverflow.Clip, softWrap = maxLines > 1)
        return
    }
    val measurer = rememberTextMeasurer(cacheSize = 8)
    // Written in measure, read in draw: a new layout (new text, same size) must redraw.
    val holder = remember { androidx.compose.runtime.mutableStateOf<TextLayoutResult?>(null, androidx.compose.runtime.referentialEqualityPolicy()) }
    Layout(
        content = {},
        modifier = modifier
            .semantics { this.text = AnnotatedString(text) }
            .drawWithContent { holder.value?.let { drawText(it) } },
    ) { _, c ->
        fun measure(k: Float): TextLayoutResult {
            val s = if (k == 1f) st else st.copy(
                fontSize = st.fontSize * k,
                letterSpacing = if (st.letterSpacing.isSpecified) st.letterSpacing * k else st.letterSpacing,
            )
            return measurer.measure(
                AnnotatedString(text), s, overflow = TextOverflow.Clip, softWrap = maxLines > 1, maxLines = maxLines,
                constraints = Constraints(maxWidth = c.maxWidth, maxHeight = c.maxHeight),
            )
        }
        var k = 1f
        var r = measure(k)
        while ((r.didOverflowWidth || r.didOverflowHeight || r.hasVisualOverflow) && k > minimumScaleFactor) {
            k = maxOf(minimumScaleFactor, k - 0.04f)
            r = measure(k)
        }
        if (Snapshot.withoutReadObservation { holder.value } !== r) holder.value = r
        val w = ceil(r.size.width.toFloat()).toInt().coerceIn(c.minWidth, c.maxWidth)
        val h = ceil(r.size.height.toFloat()).toInt().coerceIn(c.minHeight, c.maxHeight)
        layout(w, h) {}
    }
}
