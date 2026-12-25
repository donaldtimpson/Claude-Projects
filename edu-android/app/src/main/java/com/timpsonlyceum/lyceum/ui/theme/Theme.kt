package com.timpsonlyceum.lyceum.ui.theme

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.lyceum.R

// The design system, mirroring edu-ios Sources/Theme.swift and edu-web's
// app/globals.css. Colors are roles, not hues, and every role has a light and a
// dark value:
//
//   dark  = near-black crimson page, crimson cards, gold accents, parchment text
//   light = warm paper page, white cards, crimson accents, gold only as ornament
//
// "Accent" (and the older names gold/gold300/…) is the ACCENT role: gold in dark
// mode, crimson in light, because gold text on a light surface is unreadable.
// `ornament` is the decorative gold that stays gold in both.
//
// The values read [ThemeState.dark], which is snapshot state: any composable or
// draw block that reads a color recomposes/redraws when the appearance changes, so
// call sites stay plain `Theme.ink` exactly as on iOS.

/** The reader's appearance choice, persisted. Same three options as iOS. */
enum class Appearance(val label: String) {
    System("System"), Light("Light"), Dark("Dark");

    companion object {
        const val KEY = "appearance"
        fun from(raw: String?): Appearance = entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: System
    }
}

object ThemeState {
    /** True while the app is drawn dark. Set by [LyceumTheme]. */
    var dark by mutableStateOf(true)
        internal set

    /** The stored choice; [LyceumTheme] resolves System against the device. */
    var appearance by mutableStateOf(Appearance.System)
        private set

    private var prefs: android.content.SharedPreferences? = null

    fun init(context: Context) {
        prefs = context.getSharedPreferences("lyceum.settings", Context.MODE_PRIVATE)
        appearance = Appearance.from(prefs?.getString(Appearance.KEY, null))
    }

    fun choose(choice: Appearance) {
        appearance = choice
        prefs?.edit()?.putString(Appearance.KEY, choice.name)?.apply()
    }
}

private fun c(light: Long, dark: Long): Color = Color(if (ThemeState.dark) dark else light)

object Theme {
    // Surfaces
    val page get() = c(0xFFF6F2EC, 0xFF0F0404)
    val card get() = c(0xFFFFFDF9, 0xFF1A0909)
    val tint get() = c(0xFFF0EAE1, 0xFF2D1212)       // tracks, table heads, quiet fills
    /** A segmented control's track: iOS draws its tint under the system material, so it
     *  comes out greyer than [tint] — measured from the simulator (#E6E3DE / #271F22). */
    val segmentTrack get() = c(0xFFE6E3DE, 0xFF271F22)
    val line get() = c(0xFFE2D7C6, 0xFF4A1A1A)       // borders, dividers
    val strongLine get() = c(0xFFC2B29D, 0xFF6E2020)
    val field get() = c(0xFFFFFFFF, 0xFF2D1212)      // text fields, unanswered choices
    val button get() = c(0xFFFFFFFF, 0xFF4A1A1A)     // secondary button fill

    // Text
    val ink get() = c(0xFF1D1814, 0xFFF5ECD8)
    val inkSoft get() = c(0xFF5A4F46, 0xFFC9B596)
    /** A text field's placeholder: iOS's system placeholderText (#3C3C43 / #EBEBF5 at 30%). */
    val placeholder get() = c(0x4D3C3C43, 0x4DEBEBF5)

    // Accent (gold in dark, crimson in light)
    val accent get() = c(0xFF7C1D1D, 0xFFB8860B)        // primary fill
    val accentPressed get() = c(0xFF5E1414, 0xFFCFA135)
    val link get() = c(0xFF8F2222, 0xFFCFA135)          // links, chevrons, icons
    val accentText get() = c(0xFF8A1F1F, 0xFFDDB954)    // emphasised accent text
    val onAccent get() = c(0xFFF6F2EC, 0xFF0F0404)      // text on an accent fill
    val ornament get() = c(0xFFB8860B, 0xFFCFA135)      // decorative gold, both themes

    // Status (brand-tuned, both themes)
    val success get() = c(0xFF1B7A43, 0xFF86C595)
    val successLine get() = c(0xFF2F8F55, 0xFF5FA872)
    val successFill get() = c(0xFFE3F4E8, 0xFF16301E)
    val warning get() = c(0xFF8A4B00, 0xFFEDA25A)       // mid-tier grades; orange-amber, clear of the gold accent
    val warningFill get() = c(0xFFFDF3E1, 0xFF3A2A0C)
    val danger get() = c(0xFFB42318, 0xFFE58A8A)
    val dangerLine get() = c(0xFFC8341F, 0xFFD06464)
    val dangerFill get() = c(0xFFFDEBE8, 0xFF3A1414)

    // Fixed brand colors for artwork (medals, swatches) that must not flip.
    val brandCrimson950 = Color(0xFF0F0404)
    val brandCrimson900 = Color(0xFF1A0909)
    val brandCrimson800 = Color(0xFF2D1212)
    val brandGold = Color(0xFFDDB954)

    // Older names, kept so every screen reads the same roles as on iOS.
    val parchment get() = page
    val parchmentDeep get() = tint
    val gold get() = accent
    val gold500 get() = accent
    val gold400 get() = link
    val gold300 get() = accentText
    val crimson get() = accentText
    val crimson950 get() = page
    val crimson900 get() = card
    val crimson800 get() = tint
    val crimson700 get() = line
    val white = Color.White

    /** Grade tiers, same as the web: green ≥ 90, amber 70–89, red below, soft when there's no score. */
    fun grade(pct: Double?): Color = when {
        pct == null -> inkSoft
        pct >= 90 -> success
        pct >= 70 -> warning
        else -> danger
    }
}

// Type, mirroring the web and iOS:
//   serif   = Source Serif 4, reading text and titles
//   ui      = Inter, labels, metadata, buttons, chips, numbers
//   display = Cinzel, section titles and the wordmark only (never small, never on buttons)
// iOS bundles the variable fonts; here each weight is a static instance cut from
// the same files (res/font/*_400…700.ttf). Variable-font weights through
// FontVariation.Settings came out Regular after a cold start on API 35.

val SourceSerif = FontFamily(
    Font(R.font.source_serif4_400, FontWeight.Normal),
    Font(R.font.source_serif4_500, FontWeight.Medium),
    Font(R.font.source_serif4_600, FontWeight.SemiBold),
    Font(R.font.source_serif4_700, FontWeight.Bold),
    Font(R.font.source_serif4_italic_400, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.source_serif4_italic_500, FontWeight.Medium, FontStyle.Italic),
    Font(R.font.source_serif4_italic_600, FontWeight.SemiBold, FontStyle.Italic),
    Font(R.font.source_serif4_italic_700, FontWeight.Bold, FontStyle.Italic),
)
val Inter = FontFamily(
    Font(R.font.inter_400, FontWeight.Normal),
    Font(R.font.inter_500, FontWeight.Medium),
    Font(R.font.inter_600, FontWeight.SemiBold),
    Font(R.font.inter_700, FontWeight.Bold),
)
val Cinzel = FontFamily(
    Font(R.font.cinzel_400, FontWeight.Normal),
    Font(R.font.cinzel_500, FontWeight.Medium),
    Font(R.font.cinzel_600, FontWeight.SemiBold),
    Font(R.font.cinzel_700, FontWeight.Bold),
)

/** Kept for the notes WebView and anything that still names it. */
val EBGaramond = SourceSerif

// Optical size. Inter and Source Serif 4 carry an `opsz` axis (kept in the static
// cuts), and iOS's Core Text sets it to the point size automatically: a 28 pt Inter
// title is drawn from the tighter display design, a 13 pt serif caption from the
// looser text design. Android draws every size at the axis default (Inter 14, Source
// Serif 20), which set large labels about 5% wider than iOS and changed where lines
// wrapped. So serif() and ui() pick a family pinned to their size's optical size,
// clamped to the axis range. Only `opsz` varies here — weight is baked into each file.
private data class Face(val res: Int, val weight: FontWeight, val style: FontStyle = FontStyle.Normal)

private val serifFaces = listOf(
    Face(R.font.source_serif4_400, FontWeight.Normal), Face(R.font.source_serif4_500, FontWeight.Medium),
    Face(R.font.source_serif4_600, FontWeight.SemiBold), Face(R.font.source_serif4_700, FontWeight.Bold),
    Face(R.font.source_serif4_italic_400, FontWeight.Normal, FontStyle.Italic),
    Face(R.font.source_serif4_italic_500, FontWeight.Medium, FontStyle.Italic),
    Face(R.font.source_serif4_italic_600, FontWeight.SemiBold, FontStyle.Italic),
    Face(R.font.source_serif4_italic_700, FontWeight.Bold, FontStyle.Italic),
)
private val interFaces = listOf(
    Face(R.font.inter_400, FontWeight.Normal), Face(R.font.inter_500, FontWeight.Medium),
    Face(R.font.inter_600, FontWeight.SemiBold), Face(R.font.inter_700, FontWeight.Bold),
)
private val opticalFamilies = HashMap<String, FontFamily>()

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun optical(name: String, faces: List<Face>, opsz: Float): FontFamily = synchronized(opticalFamilies) {
    opticalFamilies.getOrPut("$name@$opsz") {
        FontFamily(faces.map { f ->
            if (android.os.Build.VERSION.SDK_INT >= 29) OpticalFont(f.res, f.weight, f.style, opsz)
            else Font(f.res, f.weight, f.style, variationSettings = FontVariation.Settings(FontVariation.Setting("opsz", opsz)))
        })
    }
}

/**
 * One face at one optical size, built by the platform (API 29+). Compose's own
 * FontVariation.Settings left most faces at the axis default — measured: a 16 pt
 * explanation set like 20 pt, about 4% narrower than iOS, so it wrapped differently —
 * so each face is built here with android.graphics.fonts.Font and its `opsz` set
 * directly. Weight and style stay on the Font, so Compose still picks the right file.
 */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private class OpticalFont(val res: Int, override val weight: FontWeight, override val style: FontStyle, val opsz: Float) :
    androidx.compose.ui.text.font.AndroidFont(
        androidx.compose.ui.text.font.FontLoadingStrategy.Blocking, Loader, FontVariation.Settings(),
    ) {
    private object Loader : androidx.compose.ui.text.font.AndroidFont.TypefaceLoader {
        @androidx.annotation.RequiresApi(29)
        override fun loadBlocking(context: Context, font: androidx.compose.ui.text.font.AndroidFont): android.graphics.Typeface? {
            val f = font as OpticalFont
            val slant = if (f.style == FontStyle.Italic) android.graphics.fonts.FontStyle.FONT_SLANT_ITALIC
            else android.graphics.fonts.FontStyle.FONT_SLANT_UPRIGHT
            val face = android.graphics.fonts.Font.Builder(context.resources, f.res)
                .setFontVariationSettings("'opsz' ${f.opsz}")
                .setWeight(f.weight.weight)
                .setSlant(slant)
                .build()
            return android.graphics.Typeface.CustomFallbackBuilder(android.graphics.fonts.FontFamily.Builder(face).build())
                .setStyle(android.graphics.fonts.FontStyle(f.weight.weight, slant))
                .build()
        }

        override suspend fun awaitLoad(context: Context, font: androidx.compose.ui.text.font.AndroidFont) =
            if (android.os.Build.VERSION.SDK_INT >= 29) loadBlocking(context, font) else null
    }

    override fun equals(other: Any?) =
        other is OpticalFont && other.res == res && other.weight == weight && other.style == style && other.opsz == opsz
    override fun hashCode() = ((res * 31 + weight.hashCode()) * 31 + style.hashCode()) * 31 + opsz.hashCode()
}

/** Source Serif 4 at the optical size iOS uses for [size] (axis 8…60). */
fun serifFamily(size: Float): FontFamily = optical("serif", serifFaces, size.coerceIn(8f, 60f))

/** Inter at the optical size iOS uses for [size] (axis 14…32). */
fun interFamily(size: Float): FontFamily = optical("inter", interFaces, size.coerceIn(14f, 32f))

/**
 * The point size iOS actually sets for a `.custom(_:size:relativeTo:)` font: a half-point
 * size comes out at the next whole point (16.5 is set as 17, 10.5 as 11 — measured from
 * glyph widths and line pitch on the simulator), so the same fractional sizes here would
 * run about 3–5% narrower and shorter than iOS. Only whole and half points are
 * rounded: a size a screen shrinks step by step to fit is left as it is.
 */
fun iosPointSize(size: Float): Float =
    if (kotlin.math.abs(size * 2 - kotlin.math.round(size * 2)) < 0.001f) kotlin.math.floor(size + 0.5f) else size

/**
 * Line pitch as iOS sets it: each font's ascender + descender, unrounded — Source Serif 4
 * (1036 + 335) / 1000, Inter (1984 + 494) / 2048. Android's own line box rounds both to
 * whole pixels, a quarter point short a line, so lists crept up against iOS row by row.
 */
const val SERIF_LINE = 1.371f
const val UI_LINE = 1.2109f
val IosLines = LineHeightStyle(alignment = LineHeightStyle.Alignment.Proportional, trim = LineHeightStyle.Trim.None)

/**
 * Dynamic Type as iOS does it. Android scales every text size by one factor; iOS grows each
 * text style by its own steps (a body-relative serif less than a caption). [scale] is the
 * system font scale, set by [LyceumTheme]; the styles below correct Android's single factor
 * to iOS's step for their text style. At the default size nothing changes.
 */
object DynType {
    var scale: Float = 1f

    /**
     * The window's density, for its font-scale converter: since Android 14 a font scale is
     * applied less to large text than to small (non-linear), so a size is set by asking the
     * converter which sp gives the wanted dp, not by dividing by [scale].
     */
    var density: androidx.compose.ui.unit.Density? = null

    /** The sp that Android draws at [dp] dp, whatever its (possibly non-linear) font scaling. */
    fun spFor(dp: Float): androidx.compose.ui.unit.TextUnit {
        val d = density
        return if (d == null || scale <= 1.001f) dp.sp else with(d) { dp.dp.toSp() }
    }

    /**
     * Line pitch for text set at [dp] dp: [ratio] × the size, as iOS sets it. Under a scaled
     * (non-linear) font size Compose keeps a line height's ratio to its font size in sp, so an
     * sp line height taken through [spFor] came out ~8% taller than iOS's; there it's given
     * in em. At the default size it stays in sp, exactly as before.
     */
    fun lineHeight(dp: Float, ratio: Float): androidx.compose.ui.unit.TextUnit =
        if (density == null || scale <= 1.001f) (dp * ratio).sp else ratio.em

    /** The dp Android draws an sp size at. */
    fun dpOf(sp: androidx.compose.ui.unit.TextUnit): Float {
        val d = density
        return if (d == null || scale <= 1.001f || !sp.isSp) sp.value else with(d) { sp.toDp().value }
    }

    // (Android font scale, iOS growth) at Large, Extra Large, XXL, XXXL.
    val BODY = listOf(1f to 1f, 1.15f to 19f / 17f, 1.3f to 21f / 17f, 1.5f to 23f / 17f)
    val SUBHEADLINE = listOf(1f to 1f, 1.15f to 17f / 15f, 1.3f to 19f / 15f, 1.5f to 21f / 15f)
    val CAPTION = listOf(1f to 1f, 1.15f to 14f / 12f, 1.3f to 16f / 12f, 1.5f to 18f / 12f)
    val CAPTION2 = listOf(1f to 1f, 1.15f to 13f / 11f, 1.3f to 15f / 11f, 1.5f to 17f / 11f)
    val TITLE2 = listOf(1f to 1f, 1.15f to 24f / 22f, 1.3f to 26f / 22f, 1.5f to 28f / 22f)
    val TITLE1 = listOf(1f to 1f, 1.15f to 30f / 28f, 1.3f to 32f / 28f, 1.5f to 34f / 28f)
    val LARGE_TITLE = listOf(1f to 1f, 1.15f to 36f / 34f, 1.3f to 38f / 34f, 1.5f to 40f / 34f)

    /**
     * The text style a serif size stands for. iOS sets its bold page titles relative to
     * .title2 (23), .title (24–28) or .largeTitle (30+), which Dynamic Type grows less than
     * body; everything else is body-relative.
     */
    fun serifSteps(pt: Float, weight: FontWeight): List<Pair<Float, Float>> = when {
        weight < FontWeight.Bold || pt < 23f -> BODY
        pt < 24f -> TITLE2
        pt < 30f -> TITLE1
        else -> LARGE_TITLE
    }

    /** iOS's growth for a style at the current scale. */
    fun growth(steps: List<Pair<Float, Float>>): Float {
        val s = scale
        if (s <= 1.001f) return 1f
        val (a, b) = steps.zipWithNext().firstOrNull { s <= it.second.first } ?: steps.zipWithNext().last()
        val t = ((s - a.first) / (b.first - a.first)).coerceIn(0f, 1f)
        return a.second + (b.second - a.second) * t
    }

    /** The factor that turns Android's scaling into iOS's for a style. */
    fun correction(steps: List<Pair<Float, Float>>): Float = if (scale <= 1.001f) 1f else growth(steps) / scale

    /**
     * The point size iOS sets at Extra Large (Android 115%) for a `.custom(_:size:relativeTo:)`
     * font of each base size 9, 9.5 … 36 pt, measured on the iOS simulator. iOS doesn't scale a
     * custom font by one factor per style: it sets whole points, rounding down (15 pt body →
     * 16, 16 → 17, but 17 → 19), and caption2 grows far more than the published table says
     * (10.5 pt → 15). Scaling by the style's ratio instead set Android's large text up to 6%
     * bigger, so lines wrapped differently.
     */
    private val XL: Map<List<Pair<Float, Float>>, IntArray> = mapOf(
        BODY to intArrayOf(10, 10, 11, 11, 12, 13, 13, 14, 14, 15, 15, 16, 16, 17, 17, 18, 19, 19, 20, 20, 21, 21, 22, 22, 23, 23, 24, 25, 25, 26, 26, 27, 27, 28, 28, 29, 29, 30, 31, 31, 32, 32, 33, 33, 34, 34, 35, 35, 36, 37, 37, 38, 38, 39, 39),
        SUBHEADLINE to intArrayOf(10, 10, 11, 12, 12, 13, 13, 14, 14, 15, 15, 16, 17, 17, 18, 18, 19, 19, 20, 20, 21, 21, 22, 23, 23, 24, 24, 25, 25, 26, 26, 27, 28, 28, 29, 29, 30, 30, 31, 31, 32, 32, 33, 34, 34, 35, 35, 36, 36, 37, 37, 38, 39, 39, 40),
        CAPTION to intArrayOf(11, 11, 12, 12, 13, 14, 14, 15, 15, 16, 17, 17, 18, 18, 19, 20, 20, 21, 21, 22, 23, 23, 24, 24, 25, 26, 26, 27, 27, 28, 29, 29, 30, 30, 31, 31, 32, 33, 33, 34, 34, 35, 36, 36, 37, 37, 38, 39, 39, 40, 40, 41, 42, 42, 43),
        CAPTION2 to intArrayOf(12, 13, 14, 15, 15, 16, 17, 17, 18, 19, 19, 20, 21, 21, 22, 23, 24, 24, 25, 26, 26, 27, 28, 28, 29, 30, 30, 31, 32, 33, 33, 34, 35, 35, 36, 37, 37, 38, 39, 39, 40, 41, 42, 42, 43, 44, 44, 45, 46, 46, 47, 48, 48, 49, 50),
        TITLE2 to intArrayOf(10, 10, 11, 11, 12, 12, 13, 13, 14, 14, 15, 16, 16, 17, 17, 18, 18, 19, 19, 20, 20, 21, 21, 22, 23, 23, 24, 24, 25, 25, 26, 26, 27, 27, 28, 28, 29, 29, 30, 31, 31, 32, 32, 33, 33, 34, 34, 35, 35, 36, 36, 37, 38, 38, 39),
        TITLE1 to intArrayOf(10, 10, 11, 11, 12, 12, 13, 13, 14, 14, 15, 15, 16, 16, 17, 17, 18, 19, 19, 20, 20, 21, 21, 22, 22, 23, 23, 24, 24, 25, 25, 26, 26, 27, 28, 28, 29, 29, 30, 30, 31, 31, 32, 32, 33, 33, 34, 34, 35, 35, 36, 37, 37, 38, 38),
        LARGE_TITLE to intArrayOf(9, 10, 10, 11, 12, 12, 13, 13, 14, 14, 15, 15, 16, 16, 17, 17, 18, 18, 19, 19, 20, 20, 21, 22, 22, 23, 23, 24, 24, 25, 25, 26, 26, 27, 27, 28, 28, 29, 29, 30, 30, 31, 31, 32, 33, 33, 34, 34, 35, 35, 36, 36, 37, 37, 38),
    )

    /**
     * The size, in points, that iOS sets a font of [size] pt (as the code asks for it, before
     * any rounding) relative to [steps]' text style, at the current scale.
     */
    fun size(steps: List<Pair<Float, Float>>, size: Float): Float {
        val pt = iosPointSize(size)
        if (scale <= 1.001f) return pt
        val i = size * 2 - 18
        val table = XL[steps]
        if (table != null && kotlin.math.abs(scale - 1.15f) < 0.01f && i >= 0 && i <= table.size - 1 &&
            kotlin.math.abs(i - kotlin.math.round(i)) < 0.001f
        ) return table[kotlin.math.round(i).toInt()].toFloat()
        return pt * growth(steps)
    }
}

/** Reading text and titles — iOS `.serif(_:_:)` (Dynamic Type relative to body). */
fun serif(size: Number, weight: FontWeight = FontWeight.Normal) =
    DynType.size(DynType.serifSteps(iosPointSize(size.toFloat()), weight), size.toFloat()).let { px ->
        // The optical size follows the size the text is set at, as iOS's does: at a large text
        // size iOS draws a 15 pt body line at 16 pt with the 16 pt cut, so taking the cut from
        // the unscaled size set Android's large text wider than iOS.
        TextStyle(fontFamily = serifFamily(px), fontSize = DynType.spFor(px), fontWeight = weight, color = Theme.ink, textMotion = TextMotion.Animated, lineHeight = DynType.lineHeight(px, SERIF_LINE), lineHeightStyle = IosLines)
    }

/** Labels, metadata, buttons, chips, numbers — iOS `.ui(_:_:)` (relative to subheadline). */
fun ui(size: Number, weight: FontWeight = FontWeight.Normal) =
    uiStyle(size.toFloat(), weight, DynType.SUBHEADLINE)

/** A ui() label relative to another text style (iOS `.ui(_:_:relativeTo:)`). */
fun uiStyle(size: Float, weight: FontWeight, steps: List<Pair<Float, Float>>) =
    DynType.size(steps, size).let { px ->
        TextStyle(fontFamily = interFamily(px), fontSize = DynType.spFor(px), fontWeight = weight, color = Theme.ink, textMotion = TextMotion.Animated, lineHeight = DynType.lineHeight(px, UI_LINE), lineHeightStyle = IosLines)
    }

/** Section titles and the wordmark only — iOS `.display(_:)` (always bold). */
fun display(size: Number) =
    // Relative to headline on iOS, which grows like body.
    TextStyle(fontFamily = Cinzel, fontSize = DynType.spFor(DynType.size(DynType.BODY, size.toFloat()).let { if (DynType.scale <= 1.001f) size.toFloat() else it }), fontWeight = FontWeight.Bold, color = Theme.ink, textMotion = TextMotion.Animated)

@Composable
fun LyceumTheme(content: @Composable () -> Unit) {
    val system = isSystemInDarkTheme()
    val dark = when (ThemeState.appearance) {
        Appearance.System -> system
        Appearance.Light -> false
        Appearance.Dark -> true
    }
    // Set during composition (not in an effect) so the very first frame is right.
    if (ThemeState.dark != dark) ThemeState.dark = dark
    val density = androidx.compose.ui.platform.LocalDensity.current
    if (DynType.scale != density.fontScale) DynType.scale = density.fontScale
    if (DynType.density != density) DynType.density = density

    val colors = if (dark) darkColorScheme(
        primary = Theme.accent, onPrimary = Theme.onAccent, secondary = Theme.link,
        background = Theme.page, onBackground = Theme.ink, surface = Theme.card, onSurface = Theme.ink,
        surfaceVariant = Theme.tint, onSurfaceVariant = Theme.inkSoft, outline = Theme.line, error = Theme.danger,
    ) else lightColorScheme(
        primary = Theme.accent, onPrimary = Theme.onAccent, secondary = Theme.link,
        background = Theme.page, onBackground = Theme.ink, surface = Theme.card, onSurface = Theme.ink,
        surfaceVariant = Theme.tint, onSurfaceVariant = Theme.inkSoft, outline = Theme.line, error = Theme.danger,
    )
    MaterialTheme(
        colorScheme = colors,
        typography = Typography(
            bodyLarge = serif(16),
            bodyMedium = serif(15),
            titleLarge = serif(22, FontWeight.Bold),
            titleMedium = serif(17, FontWeight.SemiBold),
            labelLarge = ui(14, FontWeight.SemiBold),
        ),
        content = content,
    )
}

/**
 * Standard card surface: card fill, hairline border, and in light mode a soft
 * lift — iOS `lyceumCard(padding:)` (`.shadow(#4a2c14 @ 7%, radius 10, y 3)`, light only).
 */
fun Modifier.lyceumCard(padding: Dp = 16.dp, radius: Dp = 14.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .then(if (!ThemeState.dark) Modifier.iosShadow(CARD_LIFT, blur = 10.dp, y = 3.dp, radius = radius) else Modifier)
        .clip(shape)
        .background(Theme.card)
        .border(0.75.dp, Theme.line, shape)
        .padding(padding)
}

/** iOS's light-mode card lift colour: #4a2c14 at 7%. */
val CARD_LIFT = Color(0x124A2C14)

/** iOS's raised-card drop shadow colour: #2a0a0a at 14% (Today, class, course, review, sign-in cards). */
val RAISED_SHADOW = Color(0x242A0A0A)

/**
 * SwiftUI's `.shadow(color:radius:x:y:)` behind a rounded card: a soft Gaussian drop shadow.
 * Compose's elevation shadow is a faint material one (and the system scales its alpha down),
 * so iOS's shadows are drawn directly with a blurred shadow layer instead.
 * [blur] is the SwiftUI radius, [radius] the card's corner radius ([circle] for a disc).
 * Put it before the card's own background in the chain. The shadow's caster is filled with
 * [fill] (the card colour by default) and is hidden under the card; for a see-through card
 * pass [cutout] so only the shadow outside the card is drawn.
 */
fun Modifier.iosShadow(
    color: Color, blur: Dp, y: Dp, radius: Dp = 14.dp, x: Dp = 0.dp,
    circle: Boolean = false, fill: Color? = null, cutout: Boolean = false,
): Modifier = drawBehind {
    val r = if (circle) minOf(size.width, size.height) / 2f else radius.toPx()
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        this.color = (fill ?: Theme.card).copy(alpha = 1f).toArgb()
        setShadowLayer(blur.toPx() * IOS_SHADOW_SCALE, x.toPx(), y.toPx(), color.toArgb())
    }
    drawIntoCanvas {
        val c = it.nativeCanvas
        if (cutout) {
            c.save()
            val path = android.graphics.Path().apply {
                addRoundRect(0f, 0f, size.width, size.height, r, r, android.graphics.Path.Direction.CW)
            }
            c.clipOutPath(path)
        }
        c.drawRoundRect(0f, 0f, size.width, size.height, r, r, paint)
        if (cutout) c.restore()
    }
}

/** Android's shadow-layer radius for one SwiftUI shadow radius (matched on screenshots). */
private const val IOS_SHADOW_SCALE = 1.6f

/** Older signature (radius in Int dp). */
fun Modifier.lyceumCard(radius: Int): Modifier = lyceumCard(radius = radius.dp)

/**
 * The dimming behind a modal sheet, measured off iOS's sheet presentation: the
 * page under it falls to about half its brightness in dark mode and four fifths
 * in light (Material's flat 32% all but vanishes on the dark page).
 */
val sheetScrim: androidx.compose.ui.graphics.Color
    get() = androidx.compose.ui.graphics.Color.Black.copy(alpha = if (ThemeState.dark) 0.48f else 0.20f)

/**
 * A label that keeps its size whatever the system font scale, like iOS's segmented
 * controls (UISegmentedControl ignores Dynamic Type). At a large font scale the
 * segments' text otherwise outgrew them and clipped ("Discussion (5)" lost its count).
 */
@Composable
fun TextStyle.unscaled(size: Float): TextStyle {
    // [size]: the ui() size this label was made with; it's set at that size whatever the scale.
    if (DynType.scale <= 1.001f) return this
    val pt = iosPointSize(size)
    return copy(fontFamily = interFamily(pt), fontSize = DynType.spFor(pt), lineHeight = DynType.lineHeight(pt, UI_LINE))
}

/**
 * A `.caption`-relative label (iOS `relativeTo: .caption`), which Dynamic Type grows a
 * little faster than body text: at Extra Large a 12 pt caption is set at 14 pt (×1.17)
 * while Android's matching font scale is ×1.15. Scales by iOS's caption steps instead.
 */
@Composable
fun TextStyle.captionScaled(size: Float, caption2: Boolean = false): TextStyle {
    // [size]: the ui() size this label was made with; it's set at that size as the caption
    // style grows it (iOS's own measured sizes at Extra Large, see DynType.size).
    if (DynType.scale <= 1.001f) return this
    val px = DynType.size(if (caption2) DynType.CAPTION2 else DynType.CAPTION, size)
    return copy(fontFamily = interFamily(px), fontSize = DynType.spFor(px), lineHeight = DynType.lineHeight(px, UI_LINE))
}
