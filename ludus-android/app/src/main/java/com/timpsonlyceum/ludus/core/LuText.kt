package com.timpsonlyceum.ludus.core

import androidx.compose.runtime.snapshots.Snapshot

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentSize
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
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
    val st = style.copy(color = if (color.isSpecified) color else style.color, textAlign = align).iosLineBreak()
    val text = iosBreaks(text)
    val iosBox = LocalIosLineBox.current
    if (minimumScaleFactor >= 1f && maxLines <= 1) {
        // SwiftUI truncates the tail ("…") when a line doesn't fit; it never clips mid-glyph. A lone
        // emoji or symbol it never truncates: it overflows its box, centred (a 🌀 over a smaller item).
        val lone = text.isNotEmpty() && !text.contains(' ') && java.text.BreakIterator.getCharacterInstance().let {
            it.setText(text); it.first(); it.next() == text.length
        }
        val m = if (lone) modifier.wrapContentSize(unbounded = true) else modifier
        BasicText(text = iosGlyphs(text, st), modifier = if (iosBox) m.iosLineBox(st) else m, style = st,
            maxLines = maxLines, overflow = TextOverflow.Ellipsis, softWrap = false)
        return
    }
    val measurer = rememberTextMeasurer(cacheSize = 8)
    // Written in measure, read in draw: a new layout (new text, same size) must redraw.
    // [0] = the layout, [1] = its offset in the node (px).
    val holder = remember { androidx.compose.runtime.mutableStateOf<Pair<TextLayoutResult, Offset>?>(null, androidx.compose.runtime.structuralEqualityPolicy()) }
    Layout(
        content = {},
        modifier = modifier
            .semantics { this.text = AnnotatedString(text.replace("\u200B", "").replace('\u00A0', ' ')) }
            .drawWithContent {
                holder.value?.let { (r, o) ->
                    if (o != Offset.Zero) {
                        drawContext.transform.translate(o.x, o.y)
                        drawText(r)
                        drawContext.transform.translate(-o.x, -o.y)
                    } else drawText(r)
                }
            },
    ) { _, c ->
        // iOS's fonts set this text wider or narrower than its Android stand-in (SF Rounded's tracking
        // grows with small sizes, Nunito is wider at large ones): break lines and decide shrinking on
        // the width iOS would have — a box `ratio` narrower — then draw those lines in the real box.
        val ratio = if (c.hasBoundedWidth && c.maxWidth > 0) iosWidthRatio(st) else 1f   // a 0-wide box (mid-animation) made comp 0 and the line height NaN: a crash
        val modelW = if (ratio == 1f) c.maxWidth else (c.maxWidth / ratio).toInt().coerceAtLeast(1)
        // `lk`: the scale iOS itself would set (minimumScaleFactor). SwiftUI shrinks the whole text, its
        // line box included — so a title squeezed by the height it's given (a NO stall) fits at the
        // same scale as iOS. The extra "Android's font runs wider" shrink keeps iOS's line spacing.
        fun scaled(k: Float, lk: Float = k) = if (k == 1f && lk == 1f) st else st.copy(
            fontSize = st.fontSize * k,
            lineHeight = when {
                st.lineHeight.isSp -> st.lineHeight * lk
                // em follows the drawn size: pin it to iOS's scale instead
                st.lineHeight.isEm && st.fontSize.isSp && k != lk -> (st.lineHeight.value * st.fontSize.value * lk).sp
                else -> st.lineHeight
            },
            letterSpacing = if (st.letterSpacing.isSpecified) st.letterSpacing * k else st.letterSpacing,
        )
        // iOS's line box trims the block below (iosBox): a parent that measures us again under our own
        // (trimmed) height must not read the untrimmed lines as overflowing — that shrank "What is the /
        // block's density?" onto one line. The slack is the trim of one line in this style.
        val maxH = if (iosBox && c.hasBoundedHeight) {
            val lh = lineHeightPx(st, this)
            val one = measurer.measure("A", st, softWrap = false, maxLines = 1).size.height
            c.maxHeight + (if (lh > 0f) ceil(maxOf(0f, one - lh)).toInt() else 0)
        } else c.maxHeight
        fun measure(k: Float, overflow: TextOverflow = TextOverflow.Clip, t: String = text,
                    cons: Constraints = Constraints(maxWidth = modelW, maxHeight = maxH), lk: Float = k): TextLayoutResult =
            measurer.measure(iosGlyphs(t, st), scaled(k, lk), overflow = overflow, softWrap = maxLines > 1,
                maxLines = maxLines, constraints = cons)
        fun overflows(r: TextLayoutResult) = r.didOverflowWidth || r.didOverflowHeight || r.hasVisualOverflow
        // First choice: iOS's own lines, from the iOS fonts' glyph widths (IosLines). Shrinking (for
        // minimumScaleFactor) is decided on iOS's widths too; the lines are then drawn in the real box,
        // a hair smaller if the Android font runs wider than the box.
        var exact: TextLayoutResult? = null
        var kx = 1f
        var lkx = 1f
        if (c.hasBoundedWidth && IosLines.widthFn(st) != null) {
            val wPt = c.maxWidth / density
            // The lines must fit the height too: SwiftUI shrinks a text whose box is too short for its
            // lines (Vulcan's Forge's two-line lesson under a laurel card) instead of truncating it.
            fun linesAt(k: Float): List<String>? = IosLines.lines(text, wPt, IosLines.widthFn(st, k)!!)
                ?.takeIf { it.size <= maxLines }
                ?.takeIf { ls -> !c.hasBoundedHeight || ls.size < 2 ||
                    measurer.measure(iosGlyphs(IosLines.join(ls), st), scaled(k), softWrap = false).size.height <= maxH }
            // SwiftUI shrinks to the largest scale (down to minimumScaleFactor) at which the text fits
            // its lines — a continuous search, not steps: "You won / Archimedes' Seesaw!" fits at 0.92.
            var kk = 1f
            if (textLog && linesAt(1f) == null) LudusDebug.log("[LuText] at 1: w=$wPt \"$text\" -> ${IosLines.lines(text, wPt, IosLines.widthFn(st, 1f)!!)} maxH=${c.maxHeight}")
            if (linesAt(1f) == null && minimumScaleFactor < 1f) {
                var lo = minimumScaleFactor
                var hi = 1f
                if (linesAt(lo) != null) {
                    repeat(14) { val mid = (lo + hi) / 2; if (linesAt(mid) != null) lo = mid else hi = mid }
                }
                kk = lo
            }
            run {
                val ls = linesAt(kk)
                if (textLog) LudusDebug.log("[LuText] w=$wPt k=$kk \"$text\" -> $ls")
                if (ls != null) {
                    val forced = IosLines.join(ls)
                    val natural = measurer.measure(iosGlyphs(forced, st), scaled(kk), softWrap = false)
                    var widest = 0f
                    for (i in 0 until natural.lineCount) widest = maxOf(widest, natural.getLineRight(i) - natural.getLineLeft(i))
                    var kd = if (widest > c.maxWidth) kk * c.maxWidth / widest * 0.995f else kk
                    var rr = measure(kd, t = forced, cons = Constraints(maxWidth = c.maxWidth, maxHeight = maxH), lk = kk)
                    // Glyph widths don't scale exactly with the size (hinting): never let a line re-wrap.
                    var tries = 0
                    // (A line that re-wraps at maxLines shows as truncated — didOverflowHeight — not as
                    // an extra line: "…Which / is the BEST DEAL?" lost iOS's lines that way.)
                    // A single line a hair too wide would be ellipsized below ("…in the NOR…" where iOS
                    // shrinks the whole line): shrink a step more instead.
                    while ((rr.lineCount > ls.size || (rr.didOverflowHeight && ls.size >= maxLines) || rr.didOverflowWidth) && tries < 6) {
                        kd *= 0.985f; tries++
                        rr = measure(kd, t = forced, cons = Constraints(maxWidth = c.maxWidth, maxHeight = maxH), lk = kk)
                    }
                    if (textLog) LudusDebug.log("[LuText]   widest=$widest max=${c.maxWidth} maxH=${c.maxHeight} kd=$kd lines=${rr.lineCount} ovH=${rr.didOverflowHeight} ovW=${rr.didOverflowWidth} vis=${rr.hasVisualOverflow} w=${rr.size.width}")
                    if (!rr.didOverflowHeight || kk <= minimumScaleFactor) { exact = rr; kx = kd; lkx = kk }
                }
            }
        }
        var k = 1f
        var r = exact ?: measure(k)
        if (exact != null) k = kx
        var comp = if (exact != null && lkx > 0f) kx / lkx else 1f   // Android-wider shrink on top of iOS's scale
        // SwiftUI shrinks to the LARGEST scale (down to minimumScaleFactor) at which the text fits — a
        // continuous search, as for iOS's lines above. 4 % steps went a size too small, and the lines
        // broke elsewhere: Flag Festival's premise (EB Garamond, the same font file on both) set
        // "…the herald calls / — then…" where iOS's 0.9x keeps "…the herald / calls — then…".
        var shown = text
        if (exact == null && minimumScaleFactor < 1f && overflows(r)) {
            // Fits at scale kk — counting CoreText's break before a spaced dash (see dashBreak): iOS set
            // Zookeeper's premise at full size as "…really eats" / "— then follow…", where the dash glued
            // to "eats" made a third line here and the text shrank.
            fun fitAt(kk: Float): Pair<TextLayoutResult, String>? {
                val m = measure(kk)
                if (!overflows(m)) return m to text
                if (maxLines > 1 && c.hasBoundedWidth) {
                    val fixed = dashBreak(text, m) { s -> measurer.measure(iosGlyphs(s, st), scaled(kk), softWrap = false, maxLines = 1).size.width <= modelW }
                    if (fixed != null) { val m2 = measure(kk, t = fixed); if (!overflows(m2)) return m2 to fixed }
                }
                return null
            }
            val at1 = fitAt(1f)
            if (at1 != null) { r = at1.first; shown = at1.second }
            else {
                val atMin = fitAt(minimumScaleFactor)
                if (atMin == null) { k = minimumScaleFactor; r = measure(k) }
                else {
                    var lo = minimumScaleFactor
                    var hi = 1f
                    var best: Pair<TextLayoutResult, String> = atMin
                    repeat(12) {
                        val mid = (lo + hi) / 2
                        val m = fitAt(mid)
                        if (m == null) hi = mid else { lo = mid; best = m }
                    }
                    k = lo; r = best.first; shown = best.second
                }
            }
            if (textLog) LudusDebug.log("[LuText] shrink w=${modelW / density} k=$k \"$text\" -> ${(0 until r.lineCount).map { shown.substring(r.getLineStart(it), minOf(r.getLineEnd(it), shown.length)) }}")
        }
        if (exact == null && maxLines > 1 && c.hasBoundedWidth) {
            // A spaced dash stays with the word before it — unless that word fits on the line above
            // and the dash doesn't: then CoreText starts the next line with the dash ("…keep time" /
            // "— and race…"), as IosLines does for the system fonts.
            val fixed = dashBreak(shown, r) { s -> measurer.measure(iosGlyphs(s, st), scaled(k), softWrap = false, maxLines = 1).size.width <= modelW }
            if (fixed != null) { val r2 = measure(k, t = fixed); if (r2.lineCount <= r.lineCount && !overflows(r2)) { r = r2; shown = fixed } }
        }
        if (exact == null && maxLines > 1 && c.hasBoundedWidth) {
            val pushed = noOrphanText(shown, r)
            if (pushed != null) {
                val r2 = measure(k, t = pushed)
                if (pushOutFits(r, r2, modelW)) { r = r2; shown = pushed }
            }
        }
        if (exact != null) {
            // done: iOS's lines
        } else if (ratio != 1f && !overflows(r)) {
            // iOS's lines, in the real box: break where the model broke; if a line is wider here than
            // the box (Android's font runs wider at this size), set the whole text that much smaller.
            val forced = if (maxLines > 1) forcedBreaks(shown, r) else shown
            val natural = measurer.measure(iosGlyphs(forced, st), scaled(k), softWrap = false)
            var widest = 0f
            for (i in 0 until natural.lineCount) widest = maxOf(widest, natural.getLineRight(i) - natural.getLineLeft(i))
            if (widest > c.maxWidth && c.maxWidth > 0) { comp = c.maxWidth / widest * 0.998f; k *= comp }
            r = measure(k, t = forced, cons = Constraints(maxWidth = c.maxWidth, maxHeight = maxH), lk = k / comp)
        } else if (ratio != 1f) {
            r = measure(k, cons = Constraints(maxWidth = c.maxWidth, maxHeight = maxH))
        }
        // A single line still a hair too wide in the real box (an emoji runs wider here than on iOS,
        // "⬅️ Tap the LOWEST key"): SwiftUI would shrink it, so shrink a step more before any "…".
        var guard = 0
        while (overflows(r) && maxLines == 1 && minimumScaleFactor < 1f && k * 0.985f >= minimumScaleFactor && guard < 24) {
            k *= 0.985f; comp *= 0.985f; guard++
            r = measure(k, cons = Constraints(maxWidth = c.maxWidth, maxHeight = maxH), lk = k / comp)
        }
        // Still too big at the smallest scale: SwiftUI truncates the tail with "…" (never a clip).
        if (overflows(r)) r = measure(k, TextOverflow.Ellipsis, cons = Constraints(maxWidth = c.maxWidth, maxHeight = maxH), lk = k / comp)
        var w = ceil(r.size.width.toFloat()).toInt().coerceIn(c.minWidth, c.maxWidth)
        var h = ceil(r.size.height.toFloat()).toInt().coerceIn(c.minHeight, c.maxHeight)
        // iOS's line box (see [LocalIosLineBox]): the first line's top and the last line's bottom
        // keep the font's own ascent / descent here — trim them to the style's line height.
        var dy = 0f
        if (iosBox) {
            val lh = lineHeightPx(r.layoutInput.style, this)
            val excess = if (lh > 0f) r.size.height - r.lineCount * lh else 0f
            if (excess > 0.5f) { dy = -excess / 2f; h = ceil(r.size.height - excess).toInt().coerceIn(c.minHeight, c.maxHeight) }
        }
        var dx = 0f
        if (maxLines > 1 && c.hasBoundedWidth) {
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
        // One line (no wrapping) is measured only as wide as itself: in a wider box (a fixed-width
        // label) place it by its alignment, as SwiftUI does — "duck" sat at the left of its web tile.
        if (r.lineCount == 1 && w > r.size.width) dx += (w - r.size.width) * alignFactor(align)
        // An emoji on its own (a game's emblem, a row's icon) takes Apple Color Emoji's room on iOS:
        // its advance is ~1.13 em — 41 pt at 36 pt — where Noto's at 0.86× takes ~5 pt less, and the
        // text beside it got that much more width. Keep iOS's box, the glyph centred in it.
        if (st.fontFamily == null && r.lineCount == 1) {
            val n = emojiCount(text)
            if (n > 0) {
                val iosW = kotlin.math.round(st.fontSize.value / emojiScale * 1.13f) * n * density
                val want = ceil(iosW).toInt().coerceIn(c.minWidth, c.maxWidth)
                if (want > w) { dx += (want - w) / 2f; w = want }
            }
        }
        val v = r to Offset(dx, dy)
        if (Snapshot.withoutReadObservation { holder.value } != v) holder.value = v
        // Report the baselines, as BasicText does, so `Modifier.alignByBaseline()` works on wrapping/shrinking text.
        layout(w, h, mapOf(FirstBaseline to (r.firstBaseline + dy).roundToInt(), LastBaseline to (r.lastBaseline + dy).roundToInt())) {}
    }
}

/**
 * SwiftUI sets a line of text in its font's line box (SF / New York ≈ 1.2 em) — the style's
 * `lineHeight` here. Compose (API 35 measured) honours a line height smaller than the font's own
 * only BETWEEN lines: the first line's top and the last line's bottom keep the font's ascent and
 * descent, so a text block stands ~0.17 em taller than on iOS (Nunito 1.36 em, Source Serif 1.37).
 * LuText trims that excess (half above, half below, as the centred line box does) so the block is
 * lines × lineHeight tall, as on iOS — everywhere, by default. Measured, not assumed: where the
 * platform already honours the line height, nothing changes. Provide `false` to keep Compose's box.
 */
val LocalIosLineBox = androidx.compose.runtime.staticCompositionLocalOf { true }

private fun lineHeightPx(st: TextStyle, d: androidx.compose.ui.unit.Density): Float = with(d) {
    when {
        st.lineHeight.isSp -> st.lineHeight.toPx()
        st.lineHeight.isEm && st.fontSize.isSp -> st.lineHeight.value * st.fontSize.toPx()
        else -> 0f
    }
}

/** A BasicText on iOS's line box (see [LocalIosLineBox]): for text set outside [LuText] (rich text).
 *  The excess is the same for any number of lines (it is only the first line's top and the last's
 *  bottom), and smaller than a line, so the line count is the whole lines that fit. */
fun Modifier.iosLineBox(st: TextStyle): Modifier = this.layout { m, c ->
    val p = m.measure(c.copy(minHeight = 0))
    val lh = lineHeightPx(st, this)
    val lines = if (lh > 0f) kotlin.math.floor(p.height / lh).toInt().coerceAtLeast(1) else 1
    val excess = if (lh > 0f) p.height - lines * lh else 0f
    if (excess <= 0.5f) layout(p.width, p.height) { p.place(0, 0) }
    else {
        val h = ceil(p.height - excess).toInt().coerceIn(c.minHeight, c.maxHeight)
        layout(p.width, h) { p.place(0, -(excess / 2f).roundToInt()) }
    }
}

/**
 * iOS fills each line greedily (then the push-out below). Compose's default paragraph breaker weighs
 * the whole paragraph and won't break after a hyphen: "Follow the / food-web arrows" where iOS
 * writes "Follow the food- / web arrows". [LineBreak.Simple] is the greedy breaker.
 */
fun TextStyle.iosLineBreak(): TextStyle =
    if (lineBreak == androidx.compose.ui.text.style.LineBreak.Unspecified) copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Simple) else this

/**
 * Break opportunities iOS doesn't take: CoreText never starts a line with a spaced dash ("alone — then"
 * wraps as "alone —" / "then", where ICU would put "— then" on the new line). The space before a dash
 * becomes a no-break space (same width), so the dash stays with the word before it.
 */
fun iosBreaks(s: String): String {
    var t = if (s.indexOf(" —") < 0 && s.indexOf(" –") < 0) s else s.replace(" —", "\u00A0—").replace(" –", "\u00A0–")
    // …and one it does take: after the hyphen of a hyphenated word ("food- / web"). Android's breaker
    // won't break there, so the hyphen gets a zero-width break opportunity after it.
    if (t.indexOf('-') >= 0) t = hyphenInWord.replace(t, "-\u200B")
    return t
}

private val hyphenInWord = Regex("(?<=[\\p{L}\\p{N}])-(?=\\p{L})")   // "food- / web", "4- / digit"

/**
 * Glyphs the stand-in font draws unlike iOS: New York has no "→", so iOS draws a long hairline arrow
 * from its fallback; Source Serif's own is short and heavy (Caesar's Wheel's "A→D"). The arrow is
 * set in the system sans, light, as iOS's fallback looks.
 */
fun iosGlyphs(text: String, style: TextStyle): AnnotatedString {
    if (style.fontFamily === NunitoFamily || style.fontFamily == null || style.fontFamily == androidx.compose.ui.text.font.FontFamily.Default) {
        // (Only for SF Rounded's and SF's stand-ins: the bundled Garamond and Cinzel are the same files
        // on both platforms and draw their own.)
        // SF Rounded / SF set these symbols in the text's own heavy weight; Nunito and Roboto have none
        // of them, so Android fell back to thin Noto Symbols (hairline arrows, a calligraphic ✗, tiny
        // ♭ ♯). Ludus Symbols has them heavy: arrows, ✗ ✓ from Inter Black, drawn ♭ ♯ ♪ ♫.
        if (text.none { it in heavySymbols }) return AnnotatedString(text)
        return androidx.compose.ui.text.buildAnnotatedString {
            for (ch in text) {
                if (ch in heavySymbols) withStyle(symbolSpan) { append(ch) } else append(ch)
            }
        }
    }
    if (style.fontFamily !== SerifFamily || text.indexOf('→') < 0) return AnnotatedString(text)
    return androidx.compose.ui.text.buildAnnotatedString {
        for (ch in text) {
            if (ch == '→') withStyle(arrowSpan) { append('\u27F6') }
            else append(ch)
        }
    }
}

private const val heavySymbols = "→←↑↓✗✓♭♯♪♫"
private val symbolSpan by lazy {
    androidx.compose.ui.text.SpanStyle(fontFamily = androidx.compose.ui.text.font.FontFamily(
        androidx.compose.ui.text.font.Font(com.timpsonlyceum.ludus.R.font.ludus_symbols)))
}

// Measured against iOS's "A→D" (New York black 20): a hairline shaft ~0.9 em long, a small open head,
// centred ~0.25 em above the baseline.
private val arrowSpan = androidx.compose.ui.text.SpanStyle(
    fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
    fontWeight = androidx.compose.ui.text.font.FontWeight(400),
)

/**
 * [iosBreaks] glues a spaced dash to the word before it. When that pair was carried to a new line
 * but the word alone fits at the end of the line above, iOS breaks before the dash instead: the text
 * with a line break there (the glue dropped), or null when no line starts that way.
 */
internal fun dashBreak(text: String, r: TextLayoutResult, fits: (String) -> Boolean): String? {
    for (i in 1 until r.lineCount) {
        val start = r.getLineStart(i)
        if (start <= 0 || start >= text.length) continue
        val m = dashLead.find(text.substring(start)) ?: continue
        val head = m.groupValues[1]
        if (text[start - 1] == '\n') continue
        // A dash glued to its word with a no-break space (the premises, "…really eats — then…") never
        // starts a line on iOS: the word and dash move down together, or the text shrinks.
        if (text.getOrNull(start + head.length) == ' ') continue
        val prev = text.substring(r.getLineStart(i - 1), start).trimEnd(' ', '​')
        if (prev.isEmpty() || !fits("$prev $head")) continue
        return text.substring(0, start) + head + "\n" + text.substring(start + head.length + 1)
    }
    return null
}

private val dashLead = Regex("^(\\S+) [—–]")

/** [text] with a hard line break at each of [r]'s soft ones (the space or U+200B there becomes it). */
fun forcedBreaks(text: String, r: TextLayoutResult): String {
    if (r.lineCount < 2) return text
    val sb = StringBuilder(text)
    for (i in r.lineCount - 2 downTo 0) {
        val end = minOf(r.getLineEnd(i), text.length)
        if (end <= 0 || end >= text.length) continue
        val ch = text[end - 1]
        when {
            ch == '\n' -> {}
            ch == ' ' || ch == '​' -> sb.setCharAt(end - 1, '\n')
            else -> sb.insert(end, '\n')
        }
    }
    return sb.toString()
}

/**
 * How much wider iOS sets text in this style than Android does: SF Rounded over Nunito ([luFont]) or
 * New York over Source Serif 4 ([luSerif]), at the style's weight and (iOS) point size; 1 for the
 * bundled fonts, which are the same files on both. Built from `LUDUS_FONTPROBE` (Android) against
 * CoreText widths of the same corpus in the system fonts on a Mac (= iOS's): e.g. SF Rounded heavy
 * 14 runs 0.8 % wider than Nunito (its small-size tracking), bold 17 3 % narrower.
 */
fun iosWidthRatio(st: TextStyle): Float {
    val fam = st.fontFamily
    val rounded = fam === NunitoFamily
    if (!rounded && fam !== SerifFamily) return 1f
    if (!st.fontSize.isSp) return 1f
    val wt = (st.fontWeight ?: androidx.compose.ui.text.font.FontWeight.Normal).weight
    val pt = st.fontSize.value / (if (rounded) ROUNDED_SCALE else if (wt >= 900) 1f else SERIF_SCALE)
    val table = if (rounded) roundedRatio else serifRatio
    fun row(i: Int): Float {
        val a = table[i]
        if (pt <= ratioSizes[0]) return a[0]
        for (j in 1 until ratioSizes.size) if (pt <= ratioSizes[j]) {
            val f = (pt - ratioSizes[j - 1]) / (ratioSizes[j] - ratioSizes[j - 1])
            return a[j - 1] + (a[j] - a[j - 1]) * f
        }
        return a.last()
    }
    val wi = ((wt.coerceIn(400, 900) - 400) / 100f)
    val lo = wi.toInt().coerceAtMost(4)
    return row(lo) + (row(lo + 1) - row(lo)) * (wi - lo)
}

private val ratioSizes = floatArrayOf(8f, 10f, 11f, 12f, 13f, 14f, 15f, 16f, 17f, 18f, 19f, 20f, 22f, 24f, 26f, 28f, 30f, 32f, 36f, 42f, 48f, 56f, 64f)
// iOS width / Android width over the corpus, per weight 400…900 (rows) and size (columns).
private val roundedRatio: Array<FloatArray> = arrayOf(
    floatArrayOf(1.0388f, 1.0158f, 1.0003f, 0.9868f, 0.9756f, 0.9624f, 0.9532f, 0.9473f, 0.9360f, 0.9351f, 0.9317f, 0.9320f, 0.9247f, 0.9208f, 0.9207f, 0.9172f, 0.9150f, 0.9156f, 0.9139f, 0.9091f, 0.9056f, 0.9010f, 0.8960f),   // 400
    floatArrayOf(1.0560f, 1.0340f, 1.0123f, 1.0056f, 0.9981f, 0.9799f, 0.9699f, 0.9663f, 0.9544f, 0.9533f, 0.9508f, 0.9506f, 0.9444f, 0.9410f, 0.9399f, 0.9364f, 0.9341f, 0.9348f, 0.9331f, 0.9284f, 0.9249f, 0.9204f, 0.9154f),   // 500
    floatArrayOf(1.0608f, 1.0424f, 1.0221f, 1.0130f, 1.0013f, 0.9857f, 0.9789f, 0.9711f, 0.9597f, 0.9597f, 0.9580f, 0.9574f, 0.9493f, 0.9469f, 0.9464f, 0.9429f, 0.9406f, 0.9413f, 0.9397f, 0.9350f, 0.9315f, 0.9271f, 0.9222f),   // 600
    floatArrayOf(1.0671f, 1.0464f, 1.0268f, 1.0165f, 1.0045f, 0.9912f, 0.9845f, 0.9784f, 0.9678f, 0.9663f, 0.9649f, 0.9636f, 0.9571f, 0.9526f, 0.9534f, 0.9499f, 0.9476f, 0.9484f, 0.9468f, 0.9422f, 0.9388f, 0.9345f, 0.9296f),   // 700
    floatArrayOf(1.0838f, 1.0621f, 1.0433f, 1.0347f, 1.0226f, 1.0082f, 1.0004f, 0.9953f, 0.9836f, 0.9847f, 0.9821f, 0.9822f, 0.9749f, 0.9707f, 0.9709f, 0.9674f, 0.9652f, 0.9659f, 0.9644f, 0.9599f, 0.9565f, 0.9523f, 0.9475f),   // 800
    floatArrayOf(1.0918f, 1.0682f, 1.0521f, 1.0436f, 1.0344f, 1.0191f, 1.0117f, 1.0052f, 0.9958f, 0.9947f, 0.9928f, 0.9917f, 0.9846f, 0.9821f, 0.9821f, 0.9787f, 0.9764f, 0.9773f, 0.9758f, 0.9713f, 0.9680f, 0.9639f, 0.9592f),   // 900
)
private val serifRatio: Array<FloatArray> = arrayOf(
    floatArrayOf(0.9480f, 0.9271f, 0.9223f, 0.9150f, 0.9074f, 0.9029f, 0.8968f, 0.8923f, 0.8902f, 0.8822f, 0.8783f, 0.8707f, 0.8712f, 0.8673f, 0.8631f, 0.8593f, 0.8556f, 0.8546f, 0.8472f, 0.8420f, 0.8340f, 0.8265f, 0.8179f),   // 400
    floatArrayOf(0.9664f, 0.9466f, 0.9422f, 0.9374f, 0.9253f, 0.9255f, 0.9156f, 0.9137f, 0.9095f, 0.9019f, 0.9000f, 0.8920f, 0.8916f, 0.8876f, 0.8839f, 0.8803f, 0.8766f, 0.8758f, 0.8687f, 0.8638f, 0.8562f, 0.8490f, 0.8409f),   // 500
    floatArrayOf(0.9794f, 0.9597f, 0.9555f, 0.9484f, 0.9413f, 0.9369f, 0.9288f, 0.9250f, 0.9228f, 0.9159f, 0.9118f, 0.9055f, 0.9048f, 0.9011f, 0.8976f, 0.8940f, 0.8906f, 0.8899f, 0.8829f, 0.8783f, 0.8709f, 0.8641f, 0.8564f),   // 600
    floatArrayOf(0.9882f, 0.9727f, 0.9685f, 0.9609f, 0.9537f, 0.9507f, 0.9425f, 0.9397f, 0.9378f, 0.9288f, 0.9264f, 0.9193f, 0.9194f, 0.9150f, 0.9122f, 0.9088f, 0.9055f, 0.9049f, 0.8983f, 0.8941f, 0.8871f, 0.8809f, 0.8737f),   // 700
    floatArrayOf(1.0223f, 1.0026f, 0.9963f, 0.9935f, 0.9830f, 0.9797f, 0.9732f, 0.9695f, 0.9679f, 0.9600f, 0.9587f, 0.9495f, 0.9520f, 0.9476f, 0.9440f, 0.9407f, 0.9375f, 0.9372f, 0.9308f, 0.9271f, 0.9205f, 0.9148f, 0.9082f),   // 800
    floatArrayOf(1.0892f, 1.0701f, 1.0608f, 1.0539f, 1.0482f, 1.0446f, 1.0392f, 1.0342f, 1.0291f, 1.0261f, 1.0210f, 1.0173f, 1.0136f, 1.0118f, 1.0092f, 1.0067f, 1.0043f, 1.0018f, 0.9968f, 0.9926f, 0.9874f, 0.9818f, 0.9752f),   // 900
)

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
    if (n != 2) return null                                 // iOS pushes out only a two-line paragraph (see IosLines)
    val lastStart = r.getLineStart(n - 1)
    val lastEnd = r.getLineEnd(n - 1)
    if (lastStart >= text.length) return null
    val last = text.substring(lastStart, minOf(lastEnd, text.length)).trim()
    // One WORD, as iOS counts words: letters (an apostrophe inside), then any closing punctuation.
    // "1-2-3-4" or "food-web" are several words to iOS, which leaves "The captain counts / 1-2-3-4".
    if (last.isEmpty() || !loneWord.matches(last)) return null
    // a hard line break before it: the last line is its own paragraph's only line
    if (lastStart > 0 && text[lastStart - 1] == '\n') return null
    val prevStart = r.getLineStart(n - 2)
    val prev = text.substring(prevStart, minOf(r.getLineEnd(n - 2), text.length)).trimEnd()
    // The last WORD moves down, and to iOS a hyphenated word is two: "Follow the food-web / arrows"
    // becomes "Follow the food- / web arrows" (the break after the hyphen is iosBreaks' U+200B).
    val space = prev.lastIndexOfAny(charArrayOf(' ', '\t', '\u200B'))
    if (space < 0) return null                              // a one-word line before it: leave it
    val at = prevStart + space
    return text.substring(0, at) + "\n" + text.substring(at + 1)
}

private val loneWord = Regex("^[\\p{L}\\p{M}][\\p{L}\\p{M}'’]*[\\p{Pe}\\p{Pf}\\p{Po}]*$")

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
fun TextMeasurer.luLayoutText(text0: String, style0: TextStyle, constraints: Constraints, maxLines: Int = Int.MAX_VALUE,
                              density: androidx.compose.ui.unit.Density? = null): TextLayoutResult {
    val text = iosBreaks(text0)
    val style = style0.iosLineBreak()
    fun m(t: String) = if (density != null)
        measure(iosGlyphs(t, style), style, maxLines = maxLines, constraints = constraints, density = density)
    else measure(iosGlyphs(t, style), style, maxLines = maxLines, constraints = constraints)
    val r = m(text)
    if (!constraints.hasBoundedWidth) return r
    val pushed = noOrphanText(text, r) ?: return r
    val r2 = m(pushed)
    return if (pushOutFits(r, r2, constraints.maxWidth)) r2 else r
}

/** DEBUG `LUDUS_FONTPROBE`: logs the stand-in fonts' widths over a corpus of the app's strings, per
 *  weight and size ("FONTPROBE rounded|serif <weight> <width at each size>"), the Android half of
 *  [iosWidthRatio]'s tables (the iOS half: SF Rounded / New York measured with CoreText on a Mac). */
@Composable
fun FontProbe() {
    val m = rememberTextMeasurer()
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val d = androidx.compose.ui.unit.Density(10f, 1f)   // widths are whole pixels: measure at 10 px a point
        for (fam in listOf("rounded", "serif")) for (w in listOf(400, 500, 600, 700, 800, 900)) {
            val line = StringBuilder("FONTPROBE $fam $w")
            for (s in probeSizes) {
                val st = if (fam == "rounded") luFont(s, androidx.compose.ui.text.font.FontWeight(w))
                         else luSerif(s, androidx.compose.ui.text.font.FontWeight(w))
                var total = 0f
                for (t in probeCorpus) total += m.measure(AnnotatedString(t), st, softWrap = false, maxLines = 1, density = d).size.width.toFloat()
                line.append(" %.2f".format(total / 10f))
            }
            LudusDebug.log(line.toString())
        }
    }
}

private val probeSizes = listOf(8f, 10f, 11f, 12f, 13f, 14f, 15f, 16f, 17f, 18f, 19f, 20f, 22f, 24f, 26f, 28f, 30f, 32f, 36f, 42f, 48f, 56f, 64f)
private val probeCorpus = listOf(
    "New: cages! The numbers in a dashed cage add up to its number, with no repeats inside.",
    "The captain counts 1-2-3-4", "Tap the drum on every beat", "Drum his rhythms back — beat the rival to port!",
    "Follow the food-web arrows", "Drag it the food it really eats", "An animal is hungry",
    "Reach 3 to win!", "Keep playing", "Leave", "no repeats", "boxes", "cages", "sightlines",
    "Listen to Echo sing", "Big crystal LOW, small one HIGH", "Tap her tune back — name that song!",
    "Read the recipe", "Tap a cup to scoop it in", "Fill every step — then bake!",
    "Where's Leo? Tap his helmet!", "Silver laurel!", "Times Table Ninja", "Galley Drum", "The Clock Tower",
    "Ursa's Measuring Cups", "Zookeeper's Breakfast", "You won Minerva's Owl!", "Stay up 15 minutes later",
    "Each player gets their own laurels and album.", "PRACTICE", "Level 4!", "On fire! ×5",
)

private val textLog: Boolean by lazy { LudusDebug.has("LUDUS_TEXTLOG") }

/** How many emoji [s] is, when it is nothing but emoji (pictographs with their joiners and
 *  variation selectors); 0 for any text with a letter, digit or ordinary symbol in it. */
internal fun emojiCount(s: String): Int {
    if (s.isEmpty()) return 0
    val it = java.text.BreakIterator.getCharacterInstance()
    it.setText(s)
    var n = 0
    var start = it.first()
    var end = it.next()
    while (end != java.text.BreakIterator.DONE) {
        val cp = s.codePointAt(start)
        val pict = cp >= 0x1F000 || cp in 0x2600..0x27BF || cp in 0x2B00..0x2BFF ||
            (cp in 0x2190..0x21FF && s.substring(start, end).contains('️')) || cp == 0x231A || cp == 0x231B || cp in 0x23E9..0x23FA
        // ♪ ♫ ♭ ♯ ✗ ✓ are set as text (SF / Ludus Symbols), not as emoji: no emoji box for them
        // (the box spread Comedy & Tragedy's "♪ ♫ Listen…" wide apart).
        val textSymbol = s[start] in heavySymbols && !s.substring(start, end).contains('️')
        if (!pict || textSymbol) return 0
        n++
        start = end; end = it.next()
    }
    return n
}
