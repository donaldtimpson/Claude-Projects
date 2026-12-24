package com.timpson.sounditout.ui.theme

import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.timpson.sounditout.R
import com.timpson.sounditout.core.Sound

// Port of Theme.swift.

/** Color(hex: 0xRRGGBB). Colours are Longs throughout, as UInt on iOS. */
fun hex(h: Long): Color = Color(0xFF000000L or (h and 0xFFFFFFL))

/** Mixes toward another colour and stays OPAQUE. A translucent tint composites
 *  over whatever is behind it, so in dark mode an accent wash turned near-black
 *  and swallowed anything dark drawn on top of it. Every tinted surface in the
 *  app is built with this instead. */
fun Color.mixed(with: Color, amount: Double): Color {
    val t = amount.toFloat()
    return Color(
        red = red + (with.red - red) * t,
        green = green + (with.green - green) * t,
        blue = blue + (with.blue - blue) * t,
        alpha = 1f,
    )
}

// A bright, calm classroom palette — this app is used in a lit room by a child
// and an adult sharing one screen, so it stays light and high-contrast. Vowels are
// red everywhere: that is a real phonics convention, and holding it consistently
// across all the decks is the single strongest visual cue in the app.
object Theme {
    val ground = hex(0xE8EDEB)
    val paper = hex(0xFFFFFF)
    val paperDim = hex(0xF4F7F6)
    val line = hex(0xD3DCD9)
    val ink = hex(0x1B2A33)
    val inkSoft = hex(0x63777F)
    val vowel = hex(0xC8433A)
    val go = hex(0x2E7D6E)
    val heart = hex(0xE0A038)
    val heartSoft = hex(0xFAEBCE)
}

// Andika (SIL, OFL) is the point of this app's typography: single-story `a` and
// `g` matching how children are taught to write, and disambiguated I / l / 1.
// Bundled from ios/Resources/Fonts at build time (res/font/andika_*.ttf).
val Andika = FontFamily(
    Font(R.font.andika_regular, FontWeight.Normal),
    Font(R.font.andika_bold, FontWeight.Bold),
)

/** Font.andika(size, bold:) — SwiftUI points map 1:1 to sp. */
fun andika(size: Float, bold: Boolean = false): TextStyle =
    TextStyle(
        fontFamily = Andika, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, fontSize = size.sp,
        lineBreak = androidx.compose.ui.text.style.LineBreak.Paragraph,
    )

fun andika(size: Int, bold: Boolean = false): TextStyle = andika(size.toFloat(), bold)

/** System-font text at a point size — Font.system(size:) (emoji, mostly). */
/** Noto Color Emoji glyph size relative to Apple Color Emoji at the same font size. */
const val EMOJI_SCALE = 0.9f

fun systemSize(size: Float): TextStyle = TextStyle(
    // Noto's emoji are drawn ~11% larger than Apple's at the same point size (and
    // advance 1.25em against ~1.07em), so every picture came out a size up. Scale the
    // glyph to Apple's, and give the line Apple's 1.21em height so the layout around
    // it is unchanged.
    fontSize = (size * EMOJI_SCALE).sp,
    lineHeight = (size * 1.21f).sp,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

val VOWELS: Set<Char> = "aeiouAEIOU".toSet()

// Andika's ascenders overshoot its cap height, so a lowercase b, d, f, h, k or l —
// and the dots on i and j — render TALLER than the matching capital. Eight of the
// twenty-six pairs are affected.
//
// That reads as a mistake, and it quietly contradicts what a child is taught:
// capitals are the big letters. The fix is not to shrink the lowercase arbitrarily,
// because on handwriting paper a tall lowercase letter reaches exactly the same top
// line as a capital. They should finish LEVEL. So: measure both glyphs and scale the
// lowercase down only when it overshoots.
object LetterFit {
    private val cache = mutableMapOf<String, Float>()
    private var paint: Paint? = null

    /** Built from the bundled file (never a fallback font, whose metrics would give a
     *  plausible-looking but wrong scale). Called from SoundItOutApp. */
    fun init(context: Context) {
        val tf: Typeface = ResourcesCompat.getFont(context, R.font.andika_bold) ?: return
        paint = Paint().apply { typeface = tf; textSize = 100f }
    }

    private fun top(ch: String, p: Paint): Float {
        val r = Rect()
        p.getTextBounds(ch, 0, ch.length, r)
        return -r.top.toFloat()   // height above the baseline
    }

    /** 1.0 when the lowercase already sits at or below the capital's height;
     *  otherwise the factor that brings its top down level. */
    fun lowerScale(upper: String, lower: String): Float {
        val key = upper + lower
        cache[key]?.let { return it }
        val p = paint ?: return 1f
        if (upper.isEmpty() || lower.isEmpty()) return 1f
        val tu = top(upper.take(1), p)
        val tl = top(lower.take(1), p)
        val scale = if (tl > tu && tu > 0) tu / tl else 1f
        cache[key] = scale
        return scale
    }
}

/** A coloured underline under a character range (SwiftUI `.underline(true, color:)`,
 *  which Compose's TextDecoration can't colour separately from the text). */
data class Underline(val start: Int, val end: Int, val color: Color)

/** Text that can carry coloured underlines. Every phonics view goes through this. */
@Composable
fun InkText(
    text: AnnotatedString,
    style: TextStyle,
    modifier: Modifier = Modifier,
    underlines: List<Underline> = emptyList(),
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    // iOS never leaves one word alone on the last line of a wrapped sentence: it
    // takes the previous line's last word down with it ("Get the / red pen.", not
    // "Get the red / pen."). Same here: after a layout that ends in an orphan, the
    // space before the previous line's last word becomes a line break. A space and
    // a newline are one character each, so the underline offsets still hold.
    var unbroken by remember(text, style) { mutableStateOf(-1 to -1) }   // (break index, width it was for)
    val shown = if (unbroken.first >= 0) AnnotatedString.Builder().apply {
        append(text.subSequence(0, unbroken.first)); append("\n"); append(text.subSequence(unbroken.first + 1, text.length))
    }.toAnnotatedString() else text
    val m = if (underlines.isEmpty()) modifier else modifier.drawBehind {
        val l = layout ?: return@drawBehind
        // Where and how thick SwiftUI draws Andika's underline (the font's own
        // metrics), measured on the simulator: about 3% of the type size thick, its
        // centre about 5.4% of the type size below the baseline — just under the letters.
        val fs = style.fontSize.toPx()
        val thickness = maxOf(fs * 0.031f, 1f * density)
        for (u in underlines) {
            if (u.end <= u.start || u.end > l.layoutInput.text.length) continue
            for (line in l.getLineForOffset(u.start)..l.getLineForOffset(u.end - 1)) {
                val s = maxOf(u.start, l.getLineStart(line))
                val e = minOf(u.end, l.getLineEnd(line, visibleEnd = true))
                if (e <= s) continue
                val x0 = l.getBoundingBox(s).left
                val x1 = l.getBoundingBox(e - 1).right
                val y = l.getLineBaseline(line) + fs * 0.054f
                drawLine(u.color, Offset(x0, y), Offset(x1, y), strokeWidth = thickness)
            }
        }
    }
    Text(shown, style = style, modifier = m, onTextLayout = { l ->
        layout = l
        val width = l.layoutInput.constraints.maxWidth
        if (unbroken.first >= 0 && unbroken.second != width) { unbroken = -1 to -1; return@Text }
        if (unbroken.first < 0 && maxLines == Int.MAX_VALUE) orphanBreak(l)?.let { unbroken = it to width }
    }, textAlign = textAlign, maxLines = maxLines)
}

/** Where to break so the last line isn't a single word, or null when it isn't. */
private fun orphanBreak(l: TextLayoutResult): Int? {
    val n = l.lineCount
    if (n < 2) return null
    val t = l.layoutInput.text.text
    val last = t.substring(l.getLineStart(n - 1), l.getLineEnd(n - 1)).trim()
    if (last.isEmpty() || last.contains(' ') || '\n' in t) return null
    val prevStart = l.getLineStart(n - 2)
    val prev = t.substring(prevStart, l.getLineEnd(n - 2)).trimEnd()
    val i = prev.lastIndexOf(' ')
    return if (i > 0) prevStart + i else null
}

/** Builds a word with its vowels in red. Used by every deck. */
fun phonicsString(s: String): AnnotatedString {
    val ink = Skin.live.cardInk
    val vowel = Skin.live.vowel
    return buildAnnotatedString {
        for (ch in s) withStyle(SpanStyle(color = if (ch in VOWELS) vowel else ink)) { append(ch) }
    }
}

@Composable
fun Phonics(s: String, size: Float, modifier: Modifier = Modifier, bold: Boolean = true, textAlign: TextAlign? = null) {
    InkText(phonicsString(s), andika(size, bold), modifier, textAlign = textAlign)
}

/** A word drawn grapheme by grapheme, for sounding out: vowels red, a silent letter
 *  faded, and the grapheme being sounded right now underlined in the go colour —
 *  so "sh" lights up as ONE sound, which is the point of teaching it as one. */
fun phonicsParts(sounds: List<Sound>, active: Int?): Pair<AnnotatedString, List<Underline>> {
    val ink = Skin.live.cardInk
    val vowel = Skin.live.vowel
    val lines = mutableListOf<Underline>()
    val text = buildAnnotatedString {
        sounds.forEachIndexed { i, s ->
            val silent = s.phoneme == "_"
            val start = length
            for (ch in s.grapheme) {
                val c = if (ch in VOWELS) vowel else ink
                withStyle(SpanStyle(color = c.copy(alpha = if (silent) 0.45f else 1f))) { append(ch) }
            }
            if (i == active) lines += Underline(start, length, Theme.go)
        }
    }
    return text to lines
}

@Composable
fun PhonicsParts(sounds: List<Sound>, active: Int?, size: Float, modifier: Modifier = Modifier) {
    val (text, lines) = phonicsParts(sounds, active)
    InkText(text, andika(size, bold = true), modifier, lines)
}

/** Builds a sentence: vowels red, and any sight word underlined in amber so the
 *  child can see at a glance which words are learned rather than sounded out. */
fun phonicsSentence(s: String, sight: Set<String>): Pair<AnnotatedString, List<Underline>> {
    val ink = Skin.live.cardInk
    val vowel = Skin.live.vowel
    val lines = mutableListOf<Underline>()
    val text = buildAnnotatedString {
        s.split(" ").forEachIndexed { i, token ->
            if (i > 0) append(" ")
            val bare = token.lowercase().trim { it in ".!?," }
            val start = length
            for (ch in token) withStyle(SpanStyle(color = if (ch in VOWELS) vowel else ink)) { append(ch) }
            if (bare in sight) lines += Underline(start, length, Theme.heart)
        }
    }
    return text to lines
}

@Composable
fun PhonicsSentence(s: String, size: Float, sight: Set<String>, modifier: Modifier = Modifier, textAlign: TextAlign? = null) {
    val (text, lines) = phonicsSentence(s, sight)
    InkText(text, andika(size), modifier, lines, textAlign = textAlign)
}

/** The plain card (Theme.swift CardSurface): fills the space, paperDim, radius 22, hairline. */
fun Modifier.cardSurface(tint: Color = Theme.line): Modifier =
    this.fillMaxSize()
        .clip(RoundedCornerShape(22.dp))
        .background(Theme.paperDim)
        .border(1.5.dp, tint, RoundedCornerShape(22.dp))

/**
 * SwiftUI `.shadow(color:radius:y:)` for a rounded rectangle: a blurred copy of the
 * shape drawn behind the content. Apply BEFORE the background so the opaque surface
 * covers all but the soft edge. `cornerRadius` = the surface's corner radius
 * (use a large value for circles/capsules).
 */
fun Modifier.softShadow(color: Color, radius: Dp, y: Dp = 0.dp, cornerRadius: Dp = 0.dp, x: Dp = 0.dp): Modifier =
    this.drawBehind {
        val r = radius.toPx()
        val paint = Paint().apply {
            isAntiAlias = true
            this.color = color.toArgb()
            if (r > 0f) maskFilter = BlurMaskFilter(r, BlurMaskFilter.Blur.NORMAL)
        }
        val cr = minOf(cornerRadius.toPx(), size.minDimension / 2)
        drawIntoCanvas { c ->
            c.nativeCanvas.drawRoundRect(
                x.toPx(), y.toPx(), size.width + x.toPx(), size.height + y.toPx(), cr, cr, paint,
            )
        }
    }

/** kerning on Text (SwiftUI `.kerning(1.4)`). */
fun TextStyle.kerning(k: Float): TextStyle = copy(letterSpacing = k.sp)

