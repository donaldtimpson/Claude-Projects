package com.timpsonlyceum.ludus.core

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.ludus.R
import kotlin.math.max
import kotlin.math.min

// MARK: - Ludus design system (LudusTheme.swift)
//
// Imperial-mosaic palette: a Tyrian-purple night, aureate gold, terracotta, laurel green, marble
// ivory. Colours are packed 0xRRGGBB Ints like the Swift `UInt`s:
//   Color(hex: Lu.ink)                 → colorHex(Lu.ink)
//   Color(hex: Lu.ink).opacity(0.5)    → colorHex(Lu.ink).opacity(0.5f)   (or colorHex(Lu.ink, 0.5f))
//   Color.white.opacity(0.22)          → Color.White.opacity(0.22f)
//
// Type: every size is in points = dp. Inside `LudusStage` the font scale is pinned to 1 (iOS uses
// fixed sizes, never Dynamic Type), so `luFont(19f)` is 19 dp tall exactly as `luFont(19)` is 19 pt.
//   .font(luFont(19))                  → style = luFont(19f)
//   .font(luFont(15, .heavy))          → style = luFont(15f, FontWeight.ExtraBold)    (heavy = 800)
//   .font(luSerif(30, .black))         → style = luSerif(30f, FontWeight.Black)
//   .monospacedDigit()                 → luFont(19f).mono()
//   .tracking(2)                       → luFont(13f, …).tracking(2f)
//   .textCase(.uppercase)              → "text".uppercase()
// SwiftUI weights: .regular 400, .medium 500, .semibold 600, .bold 700, .heavy 800, .black 900.
//
// The faces: SF Pro Rounded (luFont) → Nunito (OFL, bundled; the closest open rounded sans);
// New York (luSerif) → Source Serif 4 (OFL, from edu-ios); Cinzel and EB Garamond as on iOS.

object Lu {
    // Grounds & chrome
    const val ground = 0x1a1038
    const val ground2 = 0x241246
    const val panel = 0x2c1c52
    const val panel2 = 0x372560
    const val line = 0x4a3576
    const val goldLine = 0x9c7b33   // aged-gold border for imperial framing
    // Text
    const val ink = 0xf6ecd4        // marble ivory
    const val inkDim = 0xccbd9a     // warm parchment-dim
    const val inkDark = 0x241533    // dark text on bright tiles
    // Accents (Roman-flavoured)
    const val coral = 0xe0684f      // terracotta
    const val tangerine = 0xe8973a  // amber
    const val mint = 0x63b96b       // laurel green
    const val sky = 0x4fa6cf        // mosaic blue
    const val grape = 0xa96fd6      // Tyrian violet
    const val gold = 0xf5c542       // aureate
    const val silver = 0xd7d2c0     // pewter

    val bubbleHexes = listOf(0xf5c542, 0xe0684f, 0x63b96b, 0x4fa6cf, 0xa96fd6)
}

/** `Color(hex:)` — an opaque sRGB colour from 0xRRGGBB. */
fun colorHex(hex: Int, alpha: Float = 1f): Color =
    Color(red = ((hex shr 16) and 0xff) / 255f, green = ((hex shr 8) and 0xff) / 255f, blue = (hex and 0xff) / 255f, alpha = alpha)

/** `.opacity(x)` on a colour (multiplies the alpha it already has). */
fun Color.opacity(a: Float): Color = copy(alpha = alpha * a)
fun Color.opacity(a: Double): Color = copy(alpha = (alpha * a).toFloat())

/** Lighten/darken a packed-hex colour by an amount per channel (`luShade`). */
fun luShade(hex: Int, amt: Int): Color {
    fun ch(shift: Int) = (((hex shr shift) and 0xff) + amt).coerceIn(0, 255) / 255f
    return Color(ch(16), ch(8), ch(0))
}

// MARK: Fonts

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, weights: List<Int>, bump: Int, vararg extra: FontVariation.Setting): FontFamily = FontFamily(
    weights.map { w ->
        Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(minOf(1000, w + bump)), *extra))
    }
)

// Matched against iOS screenshots: SF Rounded sets a little bigger and heavier than Nunito at the
// same size and weight (taller x-height), New York wider than Source Serif. The stand-ins are
// tuned to take the same room and colour on the page.
internal const val ROUNDED_SCALE = 1.03f
private const val roundedScale = ROUNDED_SCALE
internal const val SERIF_SCALE = 1.04f
private const val serifScale = SERIF_SCALE
// …except at Black (900), where New York and Source Serif already take the same room: measured on
// iOS captures, "Where's Leo? Tap his helmet!" (22) is 335 pt wide on iOS and 334.8 in Source
// Serif Black at 1.00; "Silver laurel!" (32) 215 × 24.7 pt on iOS vs 221 × 25.5 at 1.04. At 1.04 the
// Black lines ran ~3 % wide, and tight ones wrapped where iOS doesn't ("You won Minerva's / Owl!").
private const val serifBlackScale = 1.0f

/** SF Pro Rounded's stand-in (Nunito, weights nudged +60 on its 200–1000 axis). */
val NunitoFamily: FontFamily by lazy { variable(R.font.nunito, listOf(400, 500, 600, 700, 800, 900), 60) }
/** New York's stand-in (Source Serif 4 at its small optical size: wider, sturdier letters). */
@OptIn(ExperimentalTextApi::class)
val SerifFamily: FontFamily by lazy { variable(R.font.source_serif4, listOf(400, 500, 600, 700, 800, 900), 0, FontVariation.Setting("opsz", 8f)) }
val CinzelBlack: FontFamily by lazy { FontFamily(Font(R.font.cinzel_black, FontWeight.Black)) }
val CinzelBold: FontFamily by lazy { FontFamily(Font(R.font.cinzel_bold, FontWeight.Bold)) }
val GaramondMedium: FontFamily by lazy { FontFamily(Font(R.font.ebgaramond_medium, FontWeight.Medium)) }
val GaramondSemiBold: FontFamily by lazy { FontFamily(Font(R.font.ebgaramond_semibold, FontWeight.SemiBold)) }

/** SwiftUI's `.heavy` (800). */
val Heavy: FontWeight = FontWeight.ExtraBold

/** Line box ≈ SF's (1.2 em, centred, untrimmed), so text takes the same room as on iOS. */
private val luLine = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

/** A rounded, heavy display font — the playful in-game voice (scores, buttons, tiles). */
fun luFont(size: Float, weight: FontWeight = FontWeight.Black): TextStyle =
    TextStyle(fontFamily = NunitoFamily, fontWeight = weight, fontSize = (size * roundedScale).sp,
        lineHeight = (size * 1.2f).sp, lineHeightStyle = luLine)

/** Chiseled serif — the imperial branding voice (titles, banners). */
fun luSerif(size: Float, weight: FontWeight = Heavy): TextStyle =
    TextStyle(fontFamily = SerifFamily, fontWeight = weight,
        fontSize = (size * (if (weight >= FontWeight.Black) serifBlackScale else serifScale)).sp,
        lineHeight = (size * 1.2f).sp, lineHeightStyle = luLine)

/** The home map's inscription voice: bundled Cinzel at a fixed size. */
/** CoreText lays the bundled fonts out with unhinted, fractional advances; Android hints them to
 *  whole pixels, which can make a line a hair wider and wrap a word early ("…stay theirs. Next" fits
 *  on iOS). Linear (animated-mode) text measures and draws them the iOS way. */
val iosGlyphMotion = androidx.compose.ui.text.style.TextMotion.Animated

// The two bundled faces keep iOS's line box: CoreText sets a line at the font's own ascent + descent
// (Cinzel 976 + 372, EB Garamond 1007 + 298 per 1000), not the 1.2 the system faces use.
fun luCinzel(size: Float, bold: Boolean = false): TextStyle =
    TextStyle(fontFamily = if (bold) CinzelBold else CinzelBlack, fontSize = size.sp, lineHeight = 1.348.em, lineHeightStyle = luLine, textMotion = iosGlyphMotion)

/** Bundled EB Garamond (Medium / SemiBold) for the scrolls' small print. */
fun luGaramond(size: Float, semibold: Boolean = false): TextStyle =
    TextStyle(fontFamily = if (semibold) GaramondSemiBold else GaramondMedium, fontSize = size.sp, lineHeight = 1.305.em, lineHeightStyle = luLine, textMotion = iosGlyphMotion)

/** A system emoji / glyph at `size` (`.font(.system(size:))` on an emoji `Text`). Noto Color Emoji
 *  draws ~16 % bigger than Apple's at the same size, so emoji are set at 0.86× (same box). */
fun sysFont(size: Float, weight: FontWeight = FontWeight.Normal): TextStyle =
    TextStyle(fontSize = (size * emojiScale).sp, fontWeight = weight, lineHeight = (size * 1.2f).sp, lineHeightStyle = luLine)

const val emojiScale = 0.86f

/** `.monospacedDigit()` */
fun TextStyle.mono(): TextStyle = copy(fontFeatureSettings = "tnum")

/** `.tracking(x)` (points). */
fun TextStyle.tracking(points: Float): TextStyle = copy(letterSpacing = points.sp)

/** `.shadow(color:radius:x:y:)` on a Text. */
fun TextStyle.shadow(color: Color, radius: Float = 0f, x: Float = 0f, y: Float = 0f, density: Float = 1f): TextStyle =
    copy(shadow = Shadow(color, Offset(x * density, y * density), blurRadius = radius * density))

// MARK: Surfaces

/**
 * Smoked glass — the in-game HUD surface (`luGlass(r)`), neutral so it sits on any scene.
 * iOS draws `.ultraThinMaterial` (a live blur) under a black 22 % wash and a white 22 % hairline;
 * Android has no backdrop blur, so the material is a translucent dark grey of the same weight.
 *
 *   .background(luGlass(14))   →   Modifier.luGlass(14.dp)   (before the padding it backs, as SwiftUI's
 *                                  `.padding(…).background(…)` = Compose `.luGlass(…).padding(…)`)
 */
@androidx.compose.runtime.Composable
fun Modifier.luGlass(radius: Dp): Modifier = backdropBlur(radius).drawBehind {
    val r = CornerRadius(radius.toPx())
    drawRoundRect(GlassMaterial, cornerRadius = r)
    drawRoundRect(Color.Black.opacity(0.22f), cornerRadius = r)
    val w = 1.dp.toPx()
    drawRoundRect(Color.White.opacity(0.22f), topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w),
        cornerRadius = CornerRadius(max(0f, r.x - w / 2)), style = Stroke(w))
}

/** The dark `.ultraThinMaterial` stand-in (a scene seen through it keeps about half its light). */
val GlassMaterial: Color = Color(0xFF5A5A54).opacity(0.70f)

/** A rounded panel fill + border — the standard Ludus surface (`luPanelShape`). */
fun Modifier.luPanel(radius: Dp): Modifier = drawBehind {
    val r = CornerRadius(radius.toPx())
    drawRoundRect(Brush.verticalGradient(listOf(colorHex(Lu.panel2), colorHex(Lu.panel))), cornerRadius = r)
    val w = 2.dp.toPx()
    drawRoundRect(colorHex(Lu.line), topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w),
        cornerRadius = CornerRadius(max(0f, r.x - w / 2)), style = Stroke(w))
}

/**
 * `.shadow(color:radius:x:y:)` on a shape: a blurred copy of [shape] drawn behind (API 28+ blurs;
 * 26–27 draw it sharp at half strength). Put it BEFORE the background it shadows.
 */
fun Modifier.dropShadow(shape: Shape, color: Color, radius: Dp, x: Dp = 0.dp, y: Dp = 0.dp): Modifier = composed {
    // The parameters as state read in the draw: a colour or radius that changes by recomposition alone
    // (Mosaic's tile turning gold under its graphics layer) must redraw the shadow.
    val sColor = androidx.compose.runtime.rememberUpdatedState(color)
    val sRadius = androidx.compose.runtime.rememberUpdatedState(radius)
    val sShape = androidx.compose.runtime.rememberUpdatedState(shape)
    drawBehind { drawDropShadow(sShape.value, sColor.value, sRadius.value, x, y) }
}

private fun DrawScope.drawDropShadow(shape: Shape, color: Color, radius: Dp, x: Dp, y: Dp) {
    val outline = shape.createOutline(size, layoutDirection, this)
    val dx = x.toPx()
    val dy = y.toPx()
    val blur = radius.toPx()
    drawIntoCanvas { canvas ->
        val paint = Paint()
        val fp = paint.asFrameworkPaint()
        fp.isAntiAlias = true
        if (android.os.Build.VERSION.SDK_INT >= 28 && blur > 0f) {
            fp.color = android.graphics.Color.TRANSPARENT
            // (A translucent shadow colour keeps its own alpha; an opaque one would take the paint's.)
            fp.setShadowLayer(blur, dx, dy, color.copy(alpha = min(color.alpha, 0.996f)).toArgb())
            // The shape itself is transparent: only its shadow shows.
            fp.color = color.copy(alpha = 0.004f).toArgb()
        } else {
            fp.color = color.opacity(0.5f).toArgb()
            canvas.save(); canvas.translate(dx, dy)
        }
        when (outline) {
            is Outline.Rectangle -> canvas.drawRect(outline.rect, paint)
            is Outline.Rounded -> {
                val p = Path().apply { addRoundRect(outline.roundRect) }
                canvas.drawPath(p, paint)
            }
            is Outline.Generic -> canvas.drawPath(outline.path, paint)
        }
        if (!(android.os.Build.VERSION.SDK_INT >= 28 && blur > 0f)) canvas.restore()
    }
}

/** A Box of `size` with `content` centred — `.frame(width: s, height: s)` around a child. */
@Composable
fun Centered(size: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.size(size), contentAlignment = androidx.compose.ui.Alignment.Center) { content() }
}

/** Remembers a value computed once per key (a Canvas's pre-built path, a sprite). */
@Composable
inline fun <T> once(vararg keys: Any?, crossinline make: () -> T): T = remember(*keys) { make() }

internal fun clamp01(x: Float) = min(1f, max(0f, x))
