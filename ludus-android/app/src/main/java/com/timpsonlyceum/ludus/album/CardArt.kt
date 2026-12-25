package com.timpsonlyceum.ludus.album

import android.graphics.BlurMaskFilter
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.GeoAtlas
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusImages
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.SerifFamily
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.luCinzel
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.rememberAmbientTime
import com.timpsonlyceum.ludus.core.shadow
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.villa.Fr
import com.timpsonlyceum.ludus.villa.wingThumb
import java.text.BreakIterator
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin

// MARK: - Card pictures and the card itself (CardArt.swift)
//
// A card's picture is an ART SPEC from cards.json:
//   e:🦉   an emoji (flags are emoji too)          n:XII  big lettering (numerals, symbols)
//   m:f    a music marking / letters (lower-case italic)
//   s:name an SF Symbol shape                       i:Img  an asset image (the coin art)
//   t:id   a wing's own drawing (villa/: the old villa furniture, drawn in code)
//   w:id   a Wonder silhouette (WonderShape below)
// Drawn for answer choices (so every choice can be a picture):
//   g:c:<continent> g:o:<ocean> g:eq g:np g:sp g:x:<country>  a little world map with one part lit
//   b:R-2 b:R+2 b:L-2 b:0   a balance scale: which pan, and what's done to it
//   k:h|m|s  a clock with one hand lit     y:<year>  a BC/AD time line     p:s|l|=  pan-pipes
//
// The card: a metal frame (SILVER while grey, GOLD once gilded, a dull bronze patina when tarnished)
// with an enamel rim in its RARITY's colour (common plain, uncommon blue, rare ruby, legendary
// violet), a page-coloured picture window, a name plate and tier gems. Every gilded card has a foil
// glint; rare and legendary gilded cards are holographic.

/** Characters as a reader counts them (Swift `String.count`: a flag is one). */
internal fun graphemes(s: String): Int {
    val it = BreakIterator.getCharacterInstance()
    it.setText(s)
    var n = 0
    while (it.next() != BreakIterator.DONE) n++
    return n
}

// MARK: Colour effects (SwiftUI .colorMultiply / .saturation on a view)

/** `.colorMultiply(c)`: every pixel's colour × c (alpha kept). */
internal fun Modifier.colorMultiply(c: Color): Modifier =
    if (c == Color.White) this else graphicsLayer {
        val m = android.graphics.ColorMatrix()
        m.setScale(c.red, c.green, c.blue, 1f)
        renderEffect = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(m)).asComposeRenderEffect()
    }

/** `.saturation(s)`. */
internal fun Modifier.saturation(s: Float): Modifier =
    if (s >= 1f) this else graphicsLayer {
        val m = android.graphics.ColorMatrix()
        m.setSaturation(s)
        renderEffect = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(m)).asComposeRenderEffect()
    }

/** A view's soft shadow / glow (`.shadow(color:radius:x:y:)` on a picture): a blurred, tinted copy
 *  of [content] behind it. */
@Composable
internal fun Shadowed(color: Color, radius: Float, x: Float = 0f, y: Float = 0f, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier, contentAlignment = Alignment.Center) {
        if (color.alpha > 0f) Box(
            Modifier.offset(x.dp, y.dp).graphicsLayer {
                val m = android.graphics.ColorMatrix(floatArrayOf(
                    0f, 0f, 0f, 0f, color.red * 255, 0f, 0f, 0f, 0f, color.green * 255,
                    0f, 0f, 0f, 0f, color.blue * 255, 0f, 0f, 0f, color.alpha, 0f,
                ))
                val tint = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(m))
                val r = radius * density
                renderEffect = (if (r > 0.5f) RenderEffect.createBlurEffect(r * 0.6f, r * 0.6f, tint, android.graphics.Shader.TileMode.DECAL) else tint)
                    .asComposeRenderEffect()
            },
            contentAlignment = Alignment.Center,
        ) { content() }
        content()
    }
}

/** A path drawn soft (`BlurMaskFilter`) — a shadow or a blurred blob inside a canvas. */
internal fun DrawScope.drawSoftPath(path: Path, color: Color, blur: Float, dx: Float = 0f, dy: Float = 0f) {
    drawIntoCanvas { c ->
        val p = Paint().asFrameworkPaint()
        p.isAntiAlias = true
        p.color = color.toArgb()
        if (blur > 0.3f) p.maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
        c.nativeCanvas.save()
        c.nativeCanvas.translate(dx, dy)
        c.nativeCanvas.drawPath(path.asAndroidPath(), p)
        c.nativeCanvas.restore()
    }
}

/** An SF Symbol filled with a gradient (`.foregroundStyle(LinearGradient(…))`). */
@Composable
internal fun GradientSymbol(name: String, size: Float, brush: Brush, weight: FontWeight = FontWeight.Normal, modifier: Modifier = Modifier) {
    Box(modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        drawRect(brush, blendMode = BlendMode.SrcIn)
    }) { Symbol(name, size, Color.White, weight = weight) }
}

// MARK: - CardArt

@Composable
fun CardArt(spec: String, modifier: Modifier = Modifier, tint: Color = Color.White, onLight: Boolean = false) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val gw = maxWidth.value
        val gh = maxHeight.value
        val s = min(gw, gh)
        val density = androidx.compose.ui.platform.LocalDensity.current.density
        val kind = spec.take(2)
        val v = spec.drop(2)
        val grad = Brush.verticalGradient(listOf(Color.White, tint))
        when (kind) {
            "e:" -> {
                val k = if (graphemes(v) > 1) 0.42f else 0.66f
                LuText(v, sysFont(s * k).shadow(Color.Black.opacity(0.25f), s * 0.02f, 0f, s * 0.02f, density),
                    maxLines = 1, minimumScaleFactor = 0.3f, align = TextAlign.Center)
            }
            "n:" -> {
                val n = graphemes(v)
                // Cinzel has no chess pieces: both systems fall back to a symbol font, and Android's
                // draws ♞ ♚ about a third bigger than iOS's at the same size. Scale them to iOS's.
                val chess = v.any { it in '♔'..'♟' }
                val k = (if (n <= 2) 0.58f else (if (n <= 4) 0.36f else 0.26f)) * (if (chess) 0.74f else 1f)
                LuText(v, luCinzel(s * k, bold = true).copy(brush = grad).shadow(Color.Black.opacity(0.35f), 0f, 0f, max(1f, s * 0.02f), density),
                    modifier = Modifier.padding(horizontal = (s * 0.06f).dp), maxLines = 1, minimumScaleFactor = 0.3f, align = TextAlign.Center)
            }
            "m:" -> {   // a music marking / letters: lower-case bold italic serif (Cinzel has no lower case)
                val k = if (graphemes(v) <= 1) 0.62f else 0.5f
                LuText(v, luSerif(s * k, FontWeight.Black).copy(fontStyle = FontStyle.Italic, brush = grad)
                    .shadow(Color.Black.opacity(0.35f), 0f, 0f, max(1f, s * 0.02f), density), maxLines = 1, align = TextAlign.Center)
            }
            "s:" -> {
                val n = ShapeArt.sides[v]
                if (n != null) ShapeArt(n, Modifier.size((s * 0.66f).dp))
                else Shadowed(Color.Black.opacity(0.3f), 0f, y = max(1f, s * 0.02f)) {
                    AlbumSymbol(v, Modifier.size((s * 0.58f).dp), grad)
                }
            }
            "i:" -> Shadowed(Color.Black.opacity(0.3f), s * 0.03f, y = s * 0.02f) {
                val bmp = LudusImages.bitmap(v)
                val ar = if (bmp != null && bmp.height > 0) bmp.width.toFloat() / bmp.height else 1f
                val bw = if (ar >= 1) s * 0.7f else s * 0.7f * ar
                val bh = if (ar >= 1) s * 0.7f / ar else s * 0.7f
                com.timpsonlyceum.ludus.core.LudusImage(v, Modifier.size(bw.dp, bh.dp))
            }
            "t:" -> wingThumb(v, Modifier.size((s * 0.94f).dp))
            "w:" -> WonderArt(v, Modifier.size((s * 0.84f).dp))
            "g:" -> MiniWorld(v, Modifier.size((gw * 0.96f).dp, (gh * 0.9f).dp))
            "b:" -> BalanceArt(v, onLight, Modifier.size((s * 0.96f).dp, (s * 0.9f).dp))
            "k:" -> ClockArt(v, Modifier.size((s * 0.86f).dp))
            "y:" -> TimelineArt(v.toIntOrNull() ?: 0, onLight, Modifier.size((gw * 0.96f).dp, (s * 0.8f).dp))
            "p:" -> PipesArt(v, onLight, Modifier.size((s * 0.86f).dp))
            else -> LuText(v, TextStyle.Default, Color.White)
        }
    }
}

object CardArtSpec {
    /** Specs the art can draw (the self-check validates every card and choice against this). */
    fun drawable(s: String): Boolean? {
        val v = s.drop(2)
        return when (s.take(2)) {
            "g:" -> MiniWorld.valid(v)
            "b:" -> v in listOf("R-2", "R+2", "L-2", "L+2", "0")
            "k:" -> v in listOf("h", "m", "s")
            "y:" -> v.toIntOrNull()?.let { it != 0 } ?: false
            "p:" -> v in listOf("s", "l", "=")
            else -> null
        }
    }
}

// MARK: - The SF Symbols the cards use (drawn here; core/Symbols.kt has no drawing for them)

internal val albumSymbols = setOf("square.grid.3x3.fill", "scalemass.fill", "square.on.square", "microwave.fill", "flame.circle.fill", "cube.fill")

/** One of the cards' symbols, scaled to fit [modifier]'s box (`.resizable().scaledToFit()`), filled with [brush]. */
@Composable
internal fun AlbumSymbol(name: String, modifier: Modifier, brush: Brush) {
    Canvas(modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        // each drawing's own aspect (SF's glyph box), fitted and centred
        val aspect = when (name) {
            "scalemass.fill" -> 1.0f
            "microwave.fill" -> 1.45f
            "square.on.square" -> 1.0f
            "cube.fill" -> 0.92f
            else -> 1f
        }
        val bw: Float
        val bh: Float
        if (size.width / size.height > aspect) { bh = size.height; bw = bh * aspect } else { bw = size.width; bh = bw / aspect }
        translate((size.width - bw) / 2, (size.height - bh) / 2) {
            val w = bw
            val h = bh
            val ink = Color.Black
            when (name) {
                "square.grid.3x3.fill" -> {
                    val g = w * 0.06f
                    val c = (w - 2 * g) / 3
                    for (i in 0 until 3) for (j in 0 until 3)
                        drawRoundRect(ink, Offset(i * (c + g), j * (c + g)), Size(c, c), CornerRadius(c * 0.18f))
                }
                "scalemass.fill" -> {
                    // a kettlebell-like weight: a trapezoid body with a ring handle
                    val body = Path().apply {
                        moveTo(w * 0.2f, h * 0.34f); lineTo(w * 0.8f, h * 0.34f)
                        lineTo(w * 0.97f, h * 0.92f)
                        quadraticTo(w * 0.98f, h * 1.0f, w * 0.9f, h * 1.0f)
                        lineTo(w * 0.1f, h * 1.0f)
                        quadraticTo(w * 0.02f, h * 1.0f, w * 0.03f, h * 0.92f)
                        close()
                    }
                    drawPath(body, ink)
                    drawCircle(ink, w * 0.17f, Offset(w * 0.5f, h * 0.2f), style = Stroke(w * 0.08f))
                }
                "square.on.square" -> {
                    val sw = w * 0.075f
                    drawRoundRect(ink, Offset(w * 0.3f, sw / 2), Size(w * 0.66f, w * 0.66f), CornerRadius(w * 0.1f), style = Stroke(sw))
                    drawRoundRect(ink, Offset(sw / 2, w * 0.3f), Size(w * 0.66f, w * 0.66f), CornerRadius(w * 0.1f), style = Stroke(sw))
                }
                "microwave.fill" -> {
                    drawRoundRect(ink, Offset.Zero, Size(w, h), CornerRadius(h * 0.12f))
                    // the window and the dial panel cut out
                    drawRoundRect(Color.Black, Offset(w * 0.08f, h * 0.16f), Size(w * 0.58f, h * 0.68f), CornerRadius(h * 0.06f), blendMode = BlendMode.DstOut)
                    drawLine(Color.Black, Offset(w * 0.73f, 0f), Offset(w * 0.73f, h), w * 0.035f, blendMode = BlendMode.DstOut)
                    for (k in 0 until 3) drawCircle(Color.Black, h * 0.07f, Offset(w * 0.865f, h * (0.27f + 0.23f * k)), blendMode = BlendMode.DstOut)
                }
                "flame.circle.fill" -> {
                    drawCircle(ink, w / 2, Offset(w / 2, h / 2))
                    val f = Path().apply {
                        moveTo(w * 0.5f, h * 0.2f)
                        cubicTo(w * 0.56f, h * 0.36f, w * 0.72f, h * 0.44f, w * 0.71f, h * 0.6f)
                        cubicTo(w * 0.7f, h * 0.73f, w * 0.6f, h * 0.81f, w * 0.5f, h * 0.81f)
                        cubicTo(w * 0.38f, h * 0.81f, w * 0.29f, h * 0.72f, w * 0.29f, h * 0.6f)
                        cubicTo(w * 0.29f, h * 0.49f, w * 0.36f, h * 0.43f, w * 0.39f, h * 0.36f)
                        cubicTo(w * 0.42f, h * 0.44f, w * 0.44f, h * 0.48f, w * 0.47f, h * 0.5f)
                        cubicTo(w * 0.5f, h * 0.4f, w * 0.52f, h * 0.3f, w * 0.5f, h * 0.2f)
                        close()
                    }
                    drawPath(f, Color.Black, blendMode = BlendMode.DstOut)
                }
                "cube.fill" -> {
                    val top = Path().apply { moveTo(w * 0.5f, 0f); lineTo(w, h * 0.25f); lineTo(w * 0.5f, h * 0.5f); lineTo(0f, h * 0.25f); close() }
                    val left = Path().apply { moveTo(0f, h * 0.29f); lineTo(w * 0.47f, h * 0.54f); lineTo(w * 0.47f, h); lineTo(0f, h * 0.75f); close() }
                    val right = Path().apply { moveTo(w, h * 0.29f); lineTo(w * 0.53f, h * 0.54f); lineTo(w * 0.53f, h); lineTo(w, h * 0.75f); close() }
                    drawPath(top, ink); drawPath(left, ink); drawPath(right, ink)
                }
            }
        }
        drawRect(brush, blendMode = BlendMode.SrcIn)
    }
}

// MARK: - Drawn choice pictures

object ShapeArt {
    val sides: Map<String, Int> = mapOf("circle.fill" to 0, "triangle.fill" to 3, "square.fill" to 4, "pentagon.fill" to 5,
        "hexagon.fill" to 6, "octagon.fill" to 8)
}

/** A flat shape with its corners dotted (a card for a shape counts its sides). */
@Composable
fun ShapeArt(sides: Int, modifier: Modifier = Modifier) {
    PtCanvas(modifier) { sz ->
        val r = min(sz.width, sz.height) / 2
        val c = Offset(sz.width / 2, sz.height / 2)
        val pts: List<Offset> = if (sides == 0) emptyList() else (0 until sides).map { i ->
            val a = -PI / 2 + i * 2 * PI / sides + (if (sides == 4) PI / 4 else 0.0)
            Offset(c.x + cos(a).toFloat() * r, c.y + sin(a).toFloat() * r + (if (sides == 3) r * 0.12f else 0f))
        }
        val shape = Path().apply {
            if (sides == 0) addOval(Rect(c.x - r, c.y - r, c.x + r, c.y + r))
            else { moveTo(pts[0].x, pts[0].y); for (p in pts.drop(1)) lineTo(p.x, p.y); close() }
        }
        val dy = max(1f, r * 0.04f)
        fun all(shadow: Boolean) {
            val sh = Color.Black.opacity(0.3f)
            if (shadow) drawPath(shape, sh) else drawPath(shape, Brush.verticalGradient(listOf(colorHex(0xfff6d8), colorHex(0xf1c24c), colorHex(0xc98a2c)),
                startY = c.y - r, endY = c.y + r))
            drawPath(shape, if (shadow) sh else colorHex(0x7a4a10), style = Stroke(max(1.5f, r * 0.07f), join = StrokeJoin.Round))
            for (p in pts) {
                drawCircle(if (shadow) sh else colorHex(0xc0392b), r * 0.1f, p)
                drawCircle(if (shadow) sh else Color.White, r * 0.1f, p, style = Stroke(max(1f, r * 0.04f)))
            }
        }
        translate(0f, dy) { all(true) }
        all(false)
    }
}

/** The world map, small, with one continent, ocean, country, line or pole lit up.
 *  Map space is world-countries.json's (x 0…1000, y ≈ 49…692, Mercator-like; the equator at y ≈ 500). */
@Composable
fun MiniWorld(spec: String, modifier: Modifier = Modifier) {
    PtCanvas(modifier) { size ->
        val box = Rect(-6f, 40f, -6f + 1012f, 40f + 700f)        // the map plus Antarctica's strip
        val k = min(size.width / box.width, size.height / box.height)
        val ox = (size.width - box.width * k) / 2
        val oy = (size.height - box.height * k) / 2
        val frame = RoundRect(ox, oy, ox + box.width * k, oy + box.height * k, CornerRadius(6 * k * 10))
        val framePath = Path().apply { addRoundRect(frame) }
        drawSoftPath(framePath, Color.Black.opacity(0.25f), 1.5f, dy = 1f)
        drawPath(framePath, colorHex(0x2f6f9e))
        clipPath(framePath) {
            withTransform({ translate(ox - box.left * k, oy - box.top * k); scale(k, k, Offset.Zero) }) {
                val lit = colorHex(0xf3b43a)
                val land = colorHex(0xe8dcbc)
                val edge = colorHex(0x7a5a2a)
                val sub = spec.drop(2)
                for (l in GeoAtlas.countries) {
                    val on = (spec.startsWith("c:") && l.continent == sub) || (spec.startsWith("x:") && l.name == sub)
                    drawPath(l.path, if (on) lit else land)
                    if (on) drawPath(l.path, edge, style = Stroke(1.5f / k * 0.5f))
                    if (on && spec.startsWith("x:")) {
                        // one small country: ring it so it can be seen at a glance
                        val b = l.box
                        val d = max(b.width, b.height) + 70
                        drawOval(colorHex(0xd8323a), Offset(b.center.x - d / 2, b.center.y - d / 2), Size(d, d), style = Stroke(max(2.5f, 3 / k) * 2))
                    }
                }
                // Antarctica: a white strip along the bottom
                val ant = Path().apply {
                    moveTo(-6f, 740f)
                    for (i in 0..20) lineTo(-6f + i * 50.6f, 712f + 6f * sin(i * 1.7).toFloat())
                    lineTo(1006f, 740f); close()
                }
                drawPath(ant, if (spec == "c:Antarctica") lit else colorHex(0xf4f7fb))
                val line = max(2.5f, 3 / k)
                if (spec.startsWith("o:")) MiniWorld.oceans[sub]?.forEach { e ->
                    drawOval(lit.opacity(0.85f), e.topLeft, e.size)
                    drawOval(colorHex(0xfff2b8), e.topLeft, e.size, style = Stroke(line * 1.6f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(line * 3, line * 2))))
                }
                if (spec == "eq") drawLine(colorHex(0xd8323a), Offset(-6f, 500f), Offset(1006f, 500f), line * 2.2f)
                if (spec == "np" || spec == "sp") {
                    val y = if (spec == "np") 95f else 700f
                    drawOval(colorHex(0xd8323a), Offset(500f - 60, y - 60), Size(120f, 120f))
                    drawOval(Color.White, Offset(500f - 60, y - 60), Size(120f, 120f), style = Stroke(line * 1.6f))
                }
            }
        }
    }
}

object MiniWorld {
    /** Oceans as ellipses (x, y, width, height) in map space, checked against the outlines. */
    val oceans: Map<String, List<Rect>> = mapOf(
        "Pacific" to listOf(Rect(10f, 340f, 180f, 600f), Rect(945f, 360f, 1005f, 590f)),
        "Atlantic" to listOf(Rect(350f, 295f, 460f, 485f), Rect(405f, 535f, 505f, 645f)),
        "Indian" to listOf(Rect(650f, 510f, 800f, 620f)),
        "Arctic" to listOf(Rect(380f, 40f, 980f, 120f)),
    )
    val continents = listOf("Africa", "Asia", "Europe", "North America", "South America", "Oceania", "Antarctica")
    fun valid(v: String): Boolean {
        if (v in listOf("eq", "np", "sp")) return true
        if (v.startsWith("c:")) return v.drop(2) in continents
        if (v.startsWith("o:")) return oceans[v.drop(2)] != null
        if (v.startsWith("x:")) { val n = v.drop(2); return GeoAtlas.countries.any { it.name == n } }
        return false
    }
}

/** A balance scale. "R-2": two weights lifted off the right pan; "R+2": two added; "0": left alone. */
@Composable
fun BalanceArt(spec: String, onLight: Boolean = false, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    PtCanvas(modifier) { size ->
        val w = size.width
        val h = size.height
        val wood = colorHex(0x8a5a2a)
        val brass = colorHex(0xd9a944)
        val ink = if (onLight) colorHex(0x3a2412) else Color.White
        // post and beam
        drawRect(wood, Offset(w * 0.485f, h * 0.22f), Size(w * 0.03f, h * 0.62f))
        drawRect(wood, Offset(w * 0.36f, h * 0.84f), Size(w * 0.28f, h * 0.06f))
        drawRoundRect(brass, Offset(w * 0.08f, h * 0.2f), Size(w * 0.84f, h * 0.04f), CornerRadius(2f))
        val side = spec.firstOrNull()
        val n = spec.drop(1).toIntOrNull() ?: 0
        for ((i, cx) in listOf(w * 0.22f, w * 0.78f).withIndex()) {
            // strings and pan
            val s = Path().apply {
                moveTo(cx, h * 0.24f); lineTo(cx - w * 0.12f, h * 0.62f)
                moveTo(cx, h * 0.24f); lineTo(cx + w * 0.12f, h * 0.62f)
            }
            drawPath(s, wood.opacity(0.8f), style = Stroke(1.2f))
            val pan = Path().apply {
                moveTo(cx - w * 0.15f, h * 0.62f)
                quadraticTo(cx, h * 0.74f, cx + w * 0.15f, h * 0.62f)
                close()
            }
            drawPath(pan, brass)
            // three weights on each pan
            val mine = (side == 'L' && i == 0) || (side == 'R' && i == 1)
            val bw = w * 0.07f
            val by = h * 0.62f - bw
            for (j in 0 until 3) {
                val x = cx - bw * 1.6f + j * bw * 1.1f
                val gone = mine && n < 0 && j >= 3 + n
                if (gone) drawRoundRect(colorHex(0xd8323a), Offset(x, by), Size(bw, bw), CornerRadius(2f),
                    style = Stroke(1.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 2f))))
                else drawRoundRect(colorHex(0x5a5f68), Offset(x, by), Size(bw, bw), CornerRadius(2f))
            }
            if (mine && n > 0) for (j in 0 until n) {
                drawRoundRect(colorHex(0x3f9a4a), Offset(cx - bw * 1.6f + j * bw * 1.1f + bw * 0.5f, by - bw * 1.05f), Size(bw, bw), CornerRadius(2f))
            }
            if (mine && n != 0) {
                drawTextPt(measurer, if (n > 0) "+$n" else "−${-n}", luFont(h * 0.2f).copy(color = if (n > 0) colorHex(0x2f8a3a) else colorHex(0xd8323a)),
                    Offset(cx, h * 0.09f))
            }
        }
        if (n == 0) drawTextPt(measurer, "=", luFont(h * 0.22f).copy(color = ink), Offset(w * 0.5f, h * 0.09f))
    }
}

/** A clock face with one hand lit: "h" the short hour hand, "m" the long minute hand, "s" the thin second hand. */
@Composable
fun ClockArt(hand: String, modifier: Modifier = Modifier) {
    PtCanvas(modifier) { size ->
        val r = min(size.width, size.height) / 2
        val c = Offset(size.width / 2, size.height / 2)
        drawCircle(colorHex(0xfffaf0), r, c)
        drawCircle(colorHex(0x6b4a2a), r - r * 0.04f, c, style = Stroke(r * 0.08f))
        for (i in 0 until 12) {
            val a = i / 12.0 * 2 * PI
            drawLine(colorHex(0x6b4a2a),
                Offset(c.x + sin(a).toFloat() * r * 0.74f, c.y - cos(a).toFloat() * r * 0.74f),
                Offset(c.x + sin(a).toFloat() * r * 0.84f, c.y - cos(a).toFloat() * r * 0.84f),
                if (i % 3 == 0) r * 0.07f else r * 0.035f)
        }
        fun draw(id: String, angle: Double, len: Float, width: Float) {
            val on = id == hand
            drawLine(if (on) colorHex(0xd8323a) else colorHex(0x9a9088), c,
                Offset(c.x + sin(angle).toFloat() * r * len, c.y - cos(angle).toFloat() * r * len),
                if (on) width * 1.5f else width * 0.8f, cap = StrokeCap.Round)
        }
        draw("h", 10.0 / 12 * 2 * PI, 0.45f, r * 0.12f)
        draw("m", 2.0 / 12 * 2 * PI, 0.74f, r * 0.07f)
        draw("s", 7.0 / 12 * 2 * PI, 0.8f, r * 0.025f)
        drawCircle(colorHex(0x3a2412), r * 0.07f, c)
    }
}

/** A time line with the years BC to the left of the dividing point and AD to the right, one year marked. */
@Composable
fun TimelineArt(year: Int, onLight: Boolean = false, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    PtCanvas(modifier) { size ->
        val w = size.width
        val h = size.height
        val y = h * 0.5f
        val ink = if (onLight) colorHex(0x3a2412) else Color.White
        drawLine(ink, Offset(w * 0.06f, y), Offset(w * 0.94f, y), 2.5f)
        // arrow heads: time runs left to right
        drawLine(ink, Offset(w * 0.94f, y), Offset(w * 0.89f, y - h * 0.07f), 2.5f)
        drawLine(ink, Offset(w * 0.94f, y), Offset(w * 0.89f, y + h * 0.07f), 2.5f)
        drawLine(ink, Offset(w * 0.5f, y - h * 0.12f), Offset(w * 0.5f, y + h * 0.12f), 2f)
        val f = luSerif(h * 0.16f, Heavy).copy(color = ink.opacity(0.7f))
        drawTextPt(measurer, "BC", f, Offset(w * 0.27f, y + h * 0.22f))
        drawTextPt(measurer, "AD", f, Offset(w * 0.73f, y + h * 0.22f))
        val x = w * 0.5f + year.sign * w * 0.24f
        drawOval(colorHex(0xd8323a), Offset(x - h * 0.08f, y - h * 0.08f), Size(h * 0.16f, h * 0.16f))
        val label = if (year < 0) "${-year} BC" else "AD $year"
        drawTextPt(measurer, label, luSerif(h * 0.17f, FontWeight.Black).copy(color = colorHex(0xd8323a)), Offset(x, y - h * 0.24f))
    }
}

/** Pan-pipes: three pipes, the shortest ("s") or the longest ("l") lit, or three the same length ("="). */
@Composable
fun PipesArt(which: String, onLight: Boolean = false, modifier: Modifier = Modifier) {
    PtCanvas(modifier) { size ->
        val w = size.width
        val h = size.height
        val lens = if (which == "=") listOf(0.62f, 0.62f, 0.62f) else listOf(0.86f, 0.66f, 0.46f)
        for ((i, len) in lens.withIndex()) {
            val r = Rect(Offset(w * (0.18f + i * 0.23f), h * 0.07f), Size(w * 0.18f, h * len))
            val on = (which == "s" && i == 2) || (which == "l" && i == 0) || which == "="
            val cr = CornerRadius(w * 0.05f)
            drawRoundRect(Brush.horizontalGradient(if (on) listOf(colorHex(0xfff0b0), colorHex(0xe6a83a)) else listOf(colorHex(0xd8c9a8), colorHex(0xa8957a)),
                startX = r.left, endX = r.right), r.topLeft, r.size, cr)
            val lw = if (on) 3f else 1.2f
            drawRoundRect(if (on) colorHex(0xd8323a) else colorHex(0x6b5a40), r.topLeft, r.size, cr, style = Stroke(lw))
            drawOval(colorHex(0x3a2412).opacity(0.7f), Offset(r.center.x - w * 0.05f, r.top + w * 0.02f), Size(w * 0.1f, w * 0.05f))
        }
        // the binding band
        drawRect(colorHex(0x8a5a2a), Offset(w * 0.14f, h * 0.3f), Size(w * 0.72f, h * 0.06f))
    }
}

// MARK: - Page colours

object PageTint {
    fun colors(page: String): Pair<Color, Color> = when (page) {
        "counting" -> colorHex(0x3f78a8) to colorHex(0x1f3d63)
        "harbor" -> colorHex(0x3aa0b8) to colorHex(0x1a5470)
        "library" -> colorHex(0xc0873e) to colorHex(0x6e4218)
        "palaestra" -> colorHex(0xc4693c) to colorHex(0x6e2c16)
        "workshop" -> colorHex(0xb8452c) to colorHex(0x5a1a10)
        "tablinum" -> colorHex(0x8a4a92) to colorHex(0x3e1c48)
        "kitchen" -> colorHex(0x6f9a48) to colorHex(0x324d1e)
        "odeum" -> colorHex(0xb83a62) to colorHex(0x56152e)
        else -> colorHex(0x3b2f78) to colorHex(0x120c2e)
    }
}

// MARK: - Rarity

object CardRarity {
    /** The enamel rim inside the metal frame. */
    fun enamel(t: CardTier): List<Color> = when (t) {
        CardTier.c -> listOf(colorHex(0xf3ead2), colorHex(0xcbbf9f))
        CardTier.u -> listOf(colorHex(0x5fb4e6), colorHex(0x1f5f9a))
        CardTier.r -> listOf(colorHex(0xf06a7a), colorHex(0x9a1830))
        CardTier.l -> listOf(colorHex(0xb58aff), colorHex(0x4a2490))
    }
    /** Text colour for the tier's name on a dark ground. */
    fun ink(t: CardTier): Color = when (t) {
        CardTier.c -> colorHex(0xf3ead2)
        CardTier.u -> colorHex(0x8fd0f5)
        CardTier.r -> colorHex(0xff9aa6)
        CardTier.l -> colorHex(0xd6bcff)
    }
}

/** One enamel gem (a radial highlight, a dark hairline) — drawn in any canvas, px. */
internal fun DrawScope.drawGem(tier: CardTier, center: Offset, d: Float, hair: Float) {
    val e = CardRarity.enamel(tier)
    drawCircle(Brush.radialGradient(listOf(Color.White, e[0], e[1]), center = Offset(center.x - d * 0.15f, center.y - d * 0.2f),
        radius = max(0.01f, d * 0.7f)), d / 2, center)
    drawCircle(Color.Black.opacity(0.4f), d / 2, center, style = Stroke(hair))
}

/** The tier's gems: one pearl (common), two sapphires (uncommon), three rubies (rare), a laurel (legendary). */
@Composable
fun RarityGems(tier: CardTier, size: Float = 8f, modifier: Modifier = Modifier) {
    if (tier == CardTier.l) {
        Symbol("laurel.leading", size * 1.6f, colorHex(0xfff2b8), modifier, weight = FontWeight.Bold)
    } else {
        val n = if (tier == CardTier.c) 1 else if (tier == CardTier.u) 2 else 3
        Row(modifier, horizontalArrangement = Arrangement.spacedBy((size * 0.3f).dp)) {
            repeat(n) {
                Canvas(Modifier.size(size.dp)) { drawGem(tier, center, this.size.width, 0.6.dp.toPx()) }
            }
        }
    }
}

// MARK: - The card

private val goldFrame = listOf(0xfff0b0, 0xe6b43c, 0xb07a1c, 0xf4d27a, 0x9a6814)
private val dullFrame = listOf(0xc9b27a, 0x9a7d3e, 0x6e5a2e, 0xa89058)
private val silverFrame = listOf(0xf4f5f7, 0xb9bec6, 0x8a9099, 0xdfe2e7, 0x7b818a)

/** The cards' rounded-rect inset stroke (`strokeBorder`). */
internal fun DrawScope.strokeBorder(brush: Brush, inset: Float, radius: Float, lw: Float, pathEffect: PathEffect? = null) {
    drawRoundRect(brush, Offset(inset + lw / 2, inset + lw / 2), Size(size.width - 2 * inset - lw, size.height - 2 * inset - lw),
        CornerRadius(max(0f, radius - lw / 2)), style = Stroke(lw, pathEffect = pathEffect))
}
internal fun DrawScope.strokeBorder(color: Color, inset: Float, radius: Float, lw: Float, pathEffect: PathEffect? = null) =
    strokeBorder(androidx.compose.ui.graphics.SolidColor(color), inset, radius, lw, pathEffect)

@Composable
fun AlbumCardView(
    card: AlbumCard,
    look: CardLook,
    modifier: Modifier = Modifier,
    width: Float = 100f,
    saving: Boolean = false,        // the saving goal: a gold ribbon
    sold: Boolean = false,          // bought from the stall this round
) {
    val h = width * 1.4f
    val r = width * 0.09f
    /** Small thumbnails (a goal chip, a fan of waiting cards) show only the picture. */
    val showsName = width >= 64
    /** Names are never set smaller than 12 pt. */
    val nameSize = max(12f, width * 0.115f)
    val rim = max(2f, width * 0.028f)
    val lookWord = when (look) {
        CardLook.empty -> "not yet yours"; CardLook.grey -> "gray — answer to make it gold"
        CardLook.gold -> "gold"; CardLook.tarnished -> "needs a polish"; CardLook.fresh -> "for sale"
    }
    val legendGlow = card.tier == CardTier.l && look == CardLook.gold
    Box(
        modifier
            .size(width.dp, h.dp)
            .semantics { contentDescription = "${card.name}, ${card.tier.title} card, $lookWord" }
            // (A legendary card's violet glow: SwiftUI's shadow of the whole card spreads wider and brighter than
            // a shadow layer of the same radius here, so it is drawn larger to show the same halo.)
            .dropShadow(RoundedCornerShape(r.dp), if (legendGlow) colorHex(0xb58aff).opacity(0.85f) else Color.Black.opacity(0.35f),
                ((if (legendGlow) 0.08f else 0.04f) * width).dp, y = (width * 0.03f).dp),
    ) {
        // the metal frame + the rarity's enamel rim
        Box(Modifier.fillMaxSize().drawBehind {
            val k = density
            val rr = r * k
            val cols = (when (look) { CardLook.gold -> goldFrame; CardLook.tarnished -> dullFrame; else -> silverFrame }).map { colorHex(it) }
            drawRoundRect(Brush.linearGradient(cols, Offset.Zero, Offset(size.width, size.height)), cornerRadius = CornerRadius(rr))
            strokeBorder(Color.Black.opacity(0.35f), 0f, rr, max(0.6f, width * 0.008f) * k)
            val rc = CardRarity.enamel(card.tier).map { if (look == CardLook.grey) it.opacity(0.55f) else it }
            strokeBorder(Brush.verticalGradient(rc), width * 0.03f * k, rr * 0.75f, rim * k)
        })
        Column(
            Modifier.fillMaxSize().padding((width * 0.03f + rim + width * 0.012f).dp),
            verticalArrangement = Arrangement.spacedBy((width * 0.03f).dp),
        ) {
            CardWindow(card, look, width, r, Modifier.fillMaxWidth().weight(1f))
            if (showsName) NamePlate(card, look, width, r, nameSize)
        }
        if (look == CardLook.gold) Foil(r, card.tier == CardTier.r || card.tier == CardTier.l)
        if (look == CardLook.tarnished) Patina(width, r)
        if (card.tier == CardTier.r || card.tier == CardTier.l) {
            // a gem in each corner of a rare or legendary card
            val g = max(4f, width * 0.055f)
            val inset = width * 0.03f + rim / 2 - g / 2 + width * 0.005f + r * 0.2f
            Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = if (look == CardLook.grey) 0.6f else 1f }) {
                val k = density
                val gd = g * k
                val i = inset * k
                for (p in listOf(Offset(i + gd / 2, i + gd / 2), Offset(size.width - i - gd / 2, i + gd / 2),
                    Offset(i + gd / 2, size.height - i - gd / 2), Offset(size.width - i - gd / 2, size.height - i - gd / 2)))
                    drawGem(card.tier, p, gd, 0.5f * k)
            }
        }
        if (look != CardLook.empty && showsName) {
            val gs = max(5f, width * 0.06f)
            Box(Modifier.align(Alignment.TopCenter).offset(y = (width * 0.035f).dp)
                .drawBehind { drawRoundRect(Color.Black.opacity(0.45f), cornerRadius = CornerRadius(size.height / 2)) }
                .padding(horizontal = (width * 0.04f).dp, vertical = (width * 0.012f).dp)) {
                RarityGems(card.tier, gs)
            }
        }
        if (saving) {
            Box(Modifier.align(Alignment.TopCenter).offset(y = (-width * 0.06f).dp)
                .drawBehind {
                    drawRoundRect(Fr.gold, cornerRadius = CornerRadius(size.height / 2))
                    drawRoundRect(Color.White.opacity(0.7f), Offset(0.5f * density, 0.5f * density),
                        Size(size.width - density, size.height - density), CornerRadius(size.height / 2), style = Stroke(density))
                }
                .padding(horizontal = (width * 0.07f).dp, vertical = (width * 0.02f).dp)) {
                LuText("SAVING", luCinzel(max(8f, width * 0.085f), bold = true).tracking(0.6f), Fr.frameDeep, maxLines = 1)
            }
        }
        if (sold) {
            Box(Modifier.fillMaxSize().drawBehind { drawRoundRect(Color.Black.opacity(0.45f), cornerRadius = CornerRadius(r * density)) },
                contentAlignment = Alignment.Center) {
                Box(Modifier.graphicsLayer { rotationZ = -14f }
                    .drawBehind { strokeBorder(Fr.parchment, 0f, 4 * density, 2 * density) }
                    .padding(horizontal = (width * 0.08f).dp, vertical = (width * 0.02f).dp)) {
                    LuText("SOLD", luCinzel(width * 0.17f, bold = true).tracking(1f), Fr.parchment, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun CardWindow(card: AlbumCard, look: CardLook, width: Float, r: Float, modifier: Modifier) {
    val (a, b) = PageTint.colors(card.page)
    val medal = card.art.startsWith("e:") || card.art.startsWith("s:")
    val grey = look == CardLook.grey
    val shape = RoundedCornerShape((r * 0.6f).dp)
    Box(
        modifier
            .saturation(if (grey) 0.15f else 1f)
            .clip(shape)
            .drawBehind {
                drawRect(Brush.verticalGradient(listOf(a, b)))
                // a faint pattern on the ground (the page's own fresco), so no window is a flat square
                drawWindowPattern(card.page, Color.White.opacity(0.16f))
                drawRect(Brush.radialGradient(listOf(Color.White.opacity(0.35f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.4f), radius = width * 0.5f * density))
            }
            .drawWithContent {
                drawContent()
                if (grey) {
                    // pencil hatching
                    var x = -size.height
                    val step = 7 * density
                    while (x < size.width) {
                        drawLine(Color.White.opacity(0.12f), Offset(x, size.height), Offset(x + size.height, 0f), density)
                        x += step
                    }
                }
                strokeBorder(Color.Black.opacity(0.4f), 0f, r * 0.6f * density, max(0.6f, width * 0.01f) * density)
            },
        contentAlignment = Alignment.Center,
    ) {
        if (medal && !grey) Medallion(Modifier.fillMaxSize().padding((width * 0.07f).dp))
        // grey: the picture waits as a shadow (a "who's that?") until its question is answered
        CardArt(card.art, Modifier.fillMaxSize().padding((width * (if (medal) 0.11f else 0.05f)).dp)
            .colorMultiply(if (grey) colorHex(0x1c2230) else Color.White)
            .graphicsLayer { alpha = if (grey) 0.8f else 1f }, tint = colorHex(0xf7dc8a))
    }
}

@Composable
private fun NamePlate(card: AlbumCard, look: CardLook, width: Float, r: Float, nameSize: Float) {
    val grey = look == CardLook.grey
    val oneWord = !card.name.contains(' ')
    Box(
        Modifier.fillMaxWidth().height(max(width * 0.26f, nameSize * 2.8f).dp)
            .drawBehind { drawRoundRect(if (grey) colorHex(0xe9ebee) else Fr.parchment, cornerRadius = CornerRadius(r * 0.5f * density)) }
            .padding(horizontal = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        LuText(card.name, luCinzel(nameSize, bold = true), if (grey) colorHex(0x3a3f47) else Fr.ink,
            // A one-word name ("Knucklebones") stays one word: one line, shrunk to fit, rather than
            // broken mid-word over two lines (iOS: the same rule). Longer names wrap at their spaces.
            maxLines = if (oneWord) 1 else 2, minimumScaleFactor = if (oneWord) 0.5f else 12f / nameSize, align = TextAlign.Center)
    }
}

/** A laurel-ringed disc behind an emoji or symbol picture, so a single glyph sits like a coin's device. */
@Composable
private fun Medallion(modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val d = min(maxWidth.value, maxHeight.value)
        Box(Modifier.size(d.dp).drawBehind {
            val k = density
            val rad = size.minDimension / 2
            drawCircle(Brush.radialGradient(listOf(Color.White.opacity(0.32f), Color.White.opacity(0.08f)), center, rad), rad)
            val l1 = max(1f, d * 0.02f) * k
            drawCircle(colorHex(0xfff0b0).opacity(0.55f), rad - l1 / 2, style = Stroke(l1))
            val l2 = max(1f, d * 0.012f) * k
            drawCircle(colorHex(0xfff0b0).opacity(0.3f), rad - d * 0.05f * k - l2 / 2,
                style = Stroke(l2, pathEffect = PathEffect.dashPathEffect(floatArrayOf(d * 0.03f * k, d * 0.03f * k))))
        }, contentAlignment = Alignment.Center) {
            Row(Modifier.offset(y = (d * 0.08f).dp),
                horizontalArrangement = Arrangement.spacedBy((d * 0.36f).dp), verticalAlignment = Alignment.CenterVertically) {
                val c = colorHex(0xfff0b0).opacity(0.45f)
                Symbol("laurel.leading", d * 0.42f, c, weight = FontWeight.Bold)
                Symbol("laurel.trailing", d * 0.42f, c, weight = FontWeight.Bold)
            }
        }
    }
}

/** The page's motif, repeated faintly across a picture window (px). */
private fun DrawScope.drawWindowPattern(page: String, color: Color) {
    val k = density
    val sw = size.width / k
    val sh = size.height / k
    val step = max(10f, sw / 6)
    val p = Path()
    for (i in -1..((sw / step).toInt() + 1)) {
        for (j in -1..((sh / step).toInt() + 1)) {
            val cx = (i * step + (if (j % 2 == 0) 0f else step / 2)) * k
            val cy = (j * step * 0.8f) * k
            val s = step * 0.18f * k
            when (page) {
                "harbor" -> { p.moveTo(cx - s * 1.5f, cy); p.quadraticTo(cx, cy - s * 1.4f, cx + s * 1.5f, cy) }
                "odeum", "library" -> p.addOval(Rect(cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2))
                else -> { p.moveTo(cx, cy - s); p.lineTo(cx + s, cy); p.lineTo(cx, cy + s); p.lineTo(cx - s, cy); p.close() }
            }
        }
    }
    drawPath(p, color, style = Stroke(k))
}

/** The back of a card: Pompeian red, a gold border and a laurel round a big question mark. */
@Composable
fun CardBack(width: Float = 100f, modifier: Modifier = Modifier) {
    val r = width * 0.09f
    Box(
        modifier.size(width.dp, (width * 1.4f).dp)
            .dropShadow(RoundedCornerShape(r.dp), Color.Black.opacity(0.4f), (width * 0.05f).dp, y = (width * 0.03f).dp)
            .drawBehind {
                val k = density
                drawRoundRect(Brush.linearGradient(listOf(colorHex(0xfff0b0), colorHex(0xe6b43c), colorHex(0x9a6814)), Offset.Zero, Offset(size.width, size.height)),
                    cornerRadius = CornerRadius(r * k))
                val p = width * 0.05f * k
                drawRoundRect(Brush.radialGradient(listOf(colorHex(0xa8392a), colorHex(0x6b1d14)), center, width * 0.8f * k),
                    Offset(p, p), Size(size.width - 2 * p, size.height - 2 * p), CornerRadius(r * 0.7f * k))
                strokeBorder(colorHex(0xe6b43c).opacity(0.7f), width * 0.1f * k, r * 0.5f * k, max(1f, width * 0.012f) * k)
                // a lozenge pattern
                val q = width * 0.13f * k
                val inner = RoundRect(q, q, size.width - q, size.height - q, CornerRadius(r * 0.4f * k))
                clipPath(Path().apply { addRoundRect(inner) }) {
                    val step = (size.width - 2 * q) / 6
                    for (i in -2 until 10) for (j in -2 until 14) {
                        val cx = q + i * step + (if (j % 2 == 0) 0f else step / 2)
                        val cy = q + j * step * 0.6f
                        val d = 3 * k
                        drawPath(Path().apply { moveTo(cx, cy - d); lineTo(cx + d, cy); lineTo(cx, cy + d); lineTo(cx - d, cy); close() },
                            colorHex(0xe6b43c).opacity(0.18f))
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val lb = Brush.verticalGradient(listOf(colorHex(0xfff0b0), colorHex(0xd9a944)))
        Row(horizontalArrangement = Arrangement.spacedBy((-width * 0.1f).dp), verticalAlignment = Alignment.CenterVertically) {
            GradientSymbol("laurel.leading", width * 0.5f, lb, FontWeight.Bold)
            GradientSymbol("laurel.trailing", width * 0.5f, lb, FontWeight.Bold)
        }
        LuText("?", luCinzel(width * 0.34f, bold = true).shadow(Color.Black.opacity(0.4f), 0f, 0f, 2f, androidx.compose.ui.platform.LocalDensity.current.density),
            colorHex(0xfff0b0))
    }
}

/** An empty slot on a page: a dented outline in its tier's colour with the card's picture as a dark
 *  silhouette — so the child can see what's still to find. */
@Composable
fun EmptySlotView(card: AlbumCard, width: Float = 84f, showArt: Boolean = true, modifier: Modifier = Modifier) {
    val r = width * 0.09f
    Box(
        modifier.size(width.dp, (width * 1.4f).dp)
            .semantics { contentDescription = "Empty space for a ${card.tier.title.lowercase()} card" }
            .drawBehind {
                val k = density
                drawRoundRect(Color.Black.opacity(0.24f), cornerRadius = CornerRadius(r * k))
                strokeBorder(CardRarity.enamel(card.tier)[0].opacity(if (card.tier == CardTier.c) 0.35f else 0.55f), 0f, r * k, 1.5f * k,
                    PathEffect.dashPathEffect(floatArrayOf(5 * k, 4 * k)))
            },
    ) {
        if (showArt) {
            val pad = Modifier.fillMaxSize().padding(start = (width * 0.16f).dp, end = (width * 0.16f).dp, top = (width * 0.16f).dp,
                bottom = (width * 0.36f).dp)
            // A wonder's amber glow survives iOS's colorMultiply (the shadow is outside it): a silhouette that glows.
            if (card.art.startsWith("w:")) BoxWithConstraints(pad, contentAlignment = Alignment.Center) {
                WonderArt(card.art.drop(2), Modifier.size((min(maxWidth.value, maxHeight.value) * 0.84f).dp), glowOnly = true)
            }
            CardArt(card.art, pad.colorMultiply(Color.Black).graphicsLayer { alpha = 0.5f })
        }
        RarityGems(card.tier, max(5f, width * 0.06f), Modifier.align(Alignment.BottomCenter).padding(bottom = (width * 0.09f).dp)
            .graphicsLayer { alpha = 0.5f })
    }
}

/**
 * Foil: a slow diagonal glint across every gilded card; rare and legendary ones are holographic too
 * (a rainbow sheen that drifts). Drawn in its own layer on one clock shared by every card (24 fps
 * steps), so a page's glints sweep together and nothing else redraws. Still under Reduce Motion.
 */
@Composable
private fun Foil(radius: Float, holo: Boolean) {
    val time = rememberAmbientTime(24.0, paused = false)
    val still = LudusMotion.reduced
    Box(Modifier.fillMaxSize().graphicsLayer().drawBehind {
        val t = if (still) 0.0 else time.value
        val w = size.width
        val h = size.height
        val clip = Path().apply { addRoundRect(RoundRect(0f, 0f, w, h, CornerRadius(radius * density))) }
        clipPath(clip) {
            if (holo) {
                val period = 20 * PI
                val tt = t % period
                val c = Offset((0.5 + 0.3 * cos(tt * 0.5)).toFloat() * w, (0.5 + 0.3 * sin(tt * 0.4)).toFloat() * h)
                val cols = listOf(0xff3b30, 0xffcc00, 0x34c759, 0x32ade6, 0x007aff, 0xaf52de, 0xff3b30).map { colorHex(it, 0.22f) }
                // (iOS asks Core Animation for an overlay blend, but inside SwiftUI the layer has nothing
                // beneath it to blend with, so what a child sees is a plain 22% rainbow wash: drawn so here.)
                drawRect(Brush.sweepGradient(cols, c))
            }
            // the glint: a 0.35w × 1.6h band tilted 20°, centred 0.2h down the card, a sweep every 6 s
            val ph = ((t * 0.3) % 1.8).toFloat() - 0.3f
            val gx = w * ph * 1.3f + w * 0.3f
            val a = if (holo) 0.7f else 0.55f
            rotate(20f, pivot = Offset(gx, h * 0.2f)) {
                val bw = w * 0.35f
                drawRect(Brush.horizontalGradient(listOf(Color.White.opacity(0f), Color.White.opacity(a), Color.White.opacity(0f)),
                    startX = gx - bw / 2, endX = gx + bw / 2), Offset(gx - bw / 2, h * 0.2f - h * 0.8f), Size(bw, h * 1.6f))
            }
        }
    })
}

/** Tarnish: a soft green-brown bloom over the gold (cleared by one right answer). */
@Composable
private fun Patina(width: Float, radius: Float) {
    Box(Modifier.fillMaxSize().drawBehind {
        val k = density
        val w = size.width
        val h = size.height
        val clip = Path().apply { addRoundRect(RoundRect(0f, 0f, w, h, CornerRadius(radius * k))) }
        clipPath(clip) {
            val xs = listOf(0.15f, 0.82f, 0.3f, 0.75f, 0.5f)
            val ys = listOf(0.12f, 0.2f, 0.9f, 0.78f, 0.5f)
            for (i in 0 until 5) {
                val ew = w * 0.5f
                val eh = w * 0.36f
                val p = Path().apply { addOval(Rect(w * xs[i] - ew / 2, h * ys[i] - eh / 2, w * xs[i] + ew / 2, h * ys[i] + eh / 2)) }
                drawSoftPath(p, colorHex(0x5f7a52).opacity(0.28f), w * 0.05f * 1.2f)
            }
            drawRect(colorHex(0x3a3020).opacity(0.12f))
        }
    }) {
        val s = width * 0.14f
        Box(Modifier.offset(x = (width * 0.84f).dp, y = (width * 0.14f).dp).requiredSize(0.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.requiredSize((s * 1.2f + 10).dp)
                .drawBehind { drawCircle(colorHex(0x6a5a30).opacity(0.85f)) }, contentAlignment = Alignment.Center) {
                Symbol("sparkles", s, Color.White.opacity(0.9f), weight = FontWeight.Bold)
            }
        }
    }
}

// MARK: - Wonders: twelve silhouettes, drawn as solid parts with cut-out holes (unit square)

@Composable
fun WonderArt(kind: String, modifier: Modifier = Modifier, dark: Boolean = false,   // dark: a silhouette still to win
              glowOnly: Boolean = false) {   // just the amber glow (an empty slot's: SwiftUI's colorMultiply leaves the shadow be)
    // glowOnly: the halo with the silhouette itself cut out, so the dark silhouette drawn over it stays dark
    Box(if (glowOnly) modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen } else modifier) {
        if (!dark) Canvas(Modifier.fillMaxSize().graphicsLayer {
            val r = 6 * density
            renderEffect = RenderEffect.createBlurEffect(r * 0.6f, r * 0.6f, android.graphics.Shader.TileMode.DECAL).asComposeRenderEffect()
            compositingStrategy = CompositingStrategy.Offscreen
        }) { drawWonder(kind, null, colorHex(0xffd76a).opacity(0.5f)) }
        if (glowOnly) Canvas(Modifier.fillMaxSize()) {
            val (solids, _) = wonderParts(kind, Rect(Offset.Zero, size))
            for (p in solids) drawPath(p, Color.Black, blendMode = BlendMode.DstOut)
        }
        if (!glowOnly) Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            if (dark) drawWonder(kind, null, colorHex(0x0c0820).opacity(0.75f))
            else drawWonder(kind, Brush.verticalGradient(listOf(colorHex(0xfff2b8), colorHex(0xf1c24c), colorHex(0xa8741c)), 0f, size.height), null)
        }
    }
}

private fun DrawScope.drawWonder(kind: String, brush: Brush?, color: Color?) {
    val (solids, holes) = wonderParts(kind, Rect(Offset.Zero, size))
    for (s in solids) if (brush != null) drawPath(s, brush) else drawPath(s, color!!)
    for (h in holes) drawPath(h, Color.Black, blendMode = BlendMode.DstOut)
}

fun wonderParts(kind: String, r: Rect): Pair<List<Path>, List<Path>> {
    val solids = ArrayList<Path>()
    val holes = ArrayList<Path>()
    fun pt(x: Double, y: Double) = Offset(r.left + (x * r.width).toFloat(), r.top + (y * r.height).toFloat())
    fun poly(pts: List<Pair<Double, Double>>, hole: Boolean = false) {
        val p = Path()
        pts.forEachIndexed { i, q -> val o = pt(q.first, q.second); if (i == 0) p.moveTo(o.x, o.y) else p.lineTo(o.x, o.y) }
        p.close()
        if (hole) holes.add(p) else solids.add(p)
    }
    fun box(x: Double, y: Double, w: Double, h: Double, hole: Boolean = false) {
        val o = pt(x, y)
        val p = Path().apply { addRect(Rect(o, Size((w * r.width).toFloat(), (h * r.height).toFloat()))) }
        if (hole) holes.add(p) else solids.add(p)
    }
    fun oval(x: Double, y: Double, w: Double, h: Double, hole: Boolean = false) {
        val o = pt(x, y)
        val p = Path().apply { addOval(Rect(o, Size((w * r.width).toFloat(), (h * r.height).toFloat()))) }
        if (hole) holes.add(p) else solids.add(p)
    }
    fun columns(x0: Double, x1: Double, y: Double, h: Double, n: Int, cw: Double) {
        for (i in 0 until n) box(x0 + (x1 - x0) * i / max(1, n - 1) - cw / 2, y, cw, h)
    }
    fun ground() = box(0.04, 0.9, 0.92, 0.035)
    when (kind) {
        "pyramid" -> {
            poly(listOf(0.04 to 0.88, 0.4 to 0.14, 0.76 to 0.88))
            poly(listOf(0.4 to 0.14, 0.76 to 0.88, 0.52 to 0.88), hole = false)
            poly(listOf(0.4 to 0.17, 0.52 to 0.88, 0.5 to 0.88), hole = true)          // the sunlit edge
            poly(listOf(0.72 to 0.88, 0.85 to 0.62, 0.98 to 0.88))
            ground()
        }
        "gardens" -> {
            box(0.12, 0.72, 0.76, 0.16); box(0.22, 0.54, 0.56, 0.18); box(0.32, 0.36, 0.36, 0.18)
            for ((x, y, s) in listOf(Triple(0.18, 0.66, 0.1), Triple(0.82, 0.66, 0.1), Triple(0.28, 0.48, 0.09), Triple(0.72, 0.48, 0.09),
                Triple(0.38, 0.3, 0.08), Triple(0.62, 0.3, 0.08), Triple(0.5, 0.22, 0.1))) {
                oval(x - s / 2, y - s / 2, s, s * 1.15)
            }
            var i = 0
            while (0.18 + i * 0.12 <= 0.78) { oval(0.18 + i * 0.12, 0.76, 0.06, 0.16, hole = true); i++ }
            i = 0
            while (0.28 + i * 0.12 <= 0.66) { oval(0.28 + i * 0.12, 0.58, 0.05, 0.14, hole = true); i++ }
            ground()
        }
        "zeus" -> {
            poly(listOf(0.1 to 0.3, 0.5 to 0.1, 0.9 to 0.3))
            box(0.1, 0.3, 0.8, 0.05)
            columns(0.15, 0.85, 0.35, 0.53, 2, 0.07)
            box(0.33, 0.52, 0.34, 0.36)                                      // throne
            oval(0.44, 0.36, 0.12, 0.12)                                     // head
            poly(listOf(0.4 to 0.49, 0.6 to 0.49, 0.64 to 0.74, 0.36 to 0.74))     // seated figure
            box(0.67, 0.33, 0.025, 0.55)                                     // sceptre
            poly(listOf(0.4 to 0.17, 0.5 to 0.13, 0.6 to 0.17), hole = true)
            ground()
        }
        "temple" -> {
            poly(listOf(0.06 to 0.3, 0.5 to 0.12, 0.94 to 0.3))
            poly(listOf(0.22 to 0.27, 0.5 to 0.16, 0.78 to 0.27), hole = true)
            box(0.06, 0.3, 0.88, 0.05)
            columns(0.12, 0.88, 0.37, 0.45, 8, 0.05)
            box(0.05, 0.82, 0.9, 0.04); box(0.02, 0.86, 0.96, 0.04)
        }
        "mausoleum" -> {
            box(0.18, 0.58, 0.64, 0.3)
            columns(0.22, 0.78, 0.38, 0.21, 6, 0.045)
            box(0.18, 0.34, 0.64, 0.045)
            poly(listOf(0.18 to 0.34, 0.32 to 0.24, 0.68 to 0.24, 0.82 to 0.34))
            poly(listOf(0.32 to 0.24, 0.42 to 0.15, 0.58 to 0.15, 0.68 to 0.24))
            box(0.44, 0.08, 0.12, 0.07)                                       // the chariot on top
            oval(0.43, 0.13, 0.05, 0.05); oval(0.52, 0.13, 0.05, 0.05)
            box(0.24, 0.64, 0.52, 0.02, hole = true)
            ground()
        }
        "colossus" -> {
            oval(0.43, 0.15, 0.14, 0.13)
            for (i in 0 until 7) {
                val a = PI * (1.08 + i * 0.14)
                poly(listOf(0.5 + cos(a - 0.05) * 0.07 to 0.215 + sin(a - 0.05) * 0.07, 0.5 + cos(a) * 0.15 to 0.215 + sin(a) * 0.14,
                    0.5 + cos(a + 0.05) * 0.07 to 0.215 + sin(a + 0.05) * 0.07))
            }
            poly(listOf(0.39 to 0.3, 0.61 to 0.3, 0.63 to 0.58, 0.37 to 0.58))
            poly(listOf(0.58 to 0.32, 0.64 to 0.29, 0.75 to 0.1, 0.7 to 0.08))
            box(0.69, 0.04, 0.07, 0.04)
            poly(listOf(0.69 to 0.04, 0.725 to -0.04, 0.76 to 0.04))
            poly(listOf(0.39 to 0.58, 0.48 to 0.58, 0.46 to 0.84, 0.38 to 0.84))
            poly(listOf(0.52 to 0.58, 0.61 to 0.58, 0.62 to 0.84, 0.54 to 0.84))
            box(0.28, 0.84, 0.44, 0.06)
            ground()
        }
        "lighthouse" -> {
            poly(listOf(0.3 to 0.88, 0.35 to 0.47, 0.65 to 0.47, 0.7 to 0.88))
            box(0.32, 0.43, 0.36, 0.045)
            poly(listOf(0.38 to 0.43, 0.4 to 0.24, 0.6 to 0.24, 0.62 to 0.43))
            box(0.39, 0.205, 0.22, 0.035)
            box(0.43, 0.1, 0.14, 0.11)
            poly(listOf(0.43 to 0.1, 0.5 to -0.01, 0.57 to 0.1))
            for (y in listOf(0.55, 0.67, 0.79)) box(0.47, y, 0.06, 0.06, hole = true)
            box(0.47, 0.3, 0.06, 0.06, hole = true)
            ground()
        }
        "pantheon" -> {
            val c = pt(0.6, 0.44)
            val rad = (0.27 * r.width).toFloat()
            val dome = Path().apply {
                moveTo(c.x - rad, c.y)
                arcTo(Rect(c.x - rad, c.y - rad, c.x + rad, c.y + rad), 180f, 180f, false)
                close()
            }
            solids.add(dome)
            box(0.33, 0.43, 0.54, 0.45)
            box(0.575, 0.16, 0.05, 0.035, hole = true)                         // the oculus
            poly(listOf(0.04 to 0.5, 0.29 to 0.35, 0.54 to 0.5))
            box(0.04, 0.5, 0.5, 0.045)
            columns(0.08, 0.5, 0.545, 0.335, 5, 0.045)
            ground()
        }
        "wall" -> {
            poly(listOf(0.02 to 0.96, 0.25 to 0.74, 0.5 to 0.84, 0.76 to 0.7, 0.98 to 0.96))
            val top = (0..10).map { i -> val x = 0.02 + i * 0.096; x to (0.62 - 0.15 * sin(i * 0.7)) }
            poly(top + top.reversed().map { it.first to it.second + 0.13 })
            for ((k, q) in top.withIndex()) if (k % 2 == 0) box(q.first - 0.018, q.second - 0.05, 0.036, 0.055)
            box(0.55, 0.3, 0.14, 0.3)
            poly(listOf(0.53 to 0.3, 0.62 to 0.2, 0.71 to 0.3))
            box(0.6, 0.4, 0.04, 0.07, hole = true)
        }
        "stonehenge" -> {
            for ((x, s) in listOf(0.06 to 0.88, 0.37 to 1.0, 0.68 to 0.9)) {
                box(x, 0.88 - 0.46 * s, 0.075, 0.46 * s); box(x + 0.165, 0.88 - 0.46 * s, 0.075, 0.46 * s)
                box(x - 0.01, 0.88 - 0.46 * s - 0.07, 0.26, 0.075)
            }
            box(0.3, 0.73, 0.055, 0.15); box(0.61, 0.69, 0.05, 0.19)
            ground()
        }
        "machu" -> {
            poly(listOf(0.46 to 0.88, 0.7 to 0.1, 0.79 to 0.15, 0.97 to 0.88))
            for ((i, y) in listOf(0.62, 0.7, 0.78).withIndex()) box(0.03 + i * 0.03, y, 0.5, 0.05)
            box(0.1, 0.5, 0.1, 0.12); poly(listOf(0.08 to 0.5, 0.15 to 0.42, 0.22 to 0.5))
            box(0.28, 0.52, 0.12, 0.1); poly(listOf(0.26 to 0.52, 0.34 to 0.44, 0.42 to 0.52))
            box(0.135, 0.55, 0.03, 0.05, hole = true); box(0.325, 0.56, 0.03, 0.05, hole = true)
            ground()
        }
        "petra" -> {
            poly(listOf(0.04 to 0.92, 0.06 to 0.2, 0.2 to 0.04, 0.8 to 0.04, 0.94 to 0.2, 0.96 to 0.92))
            for (i in 0 until 5) box(0.21 + i * 0.13, 0.6, 0.05, 0.28, hole = true)
            poly(listOf(0.17 to 0.57, 0.5 to 0.47, 0.83 to 0.57), hole = true)
            box(0.29, 0.2, 0.06, 0.22, hole = true); box(0.65, 0.2, 0.06, 0.22, hole = true)
            oval(0.42, 0.14, 0.16, 0.28, hole = true)
        }
        else -> oval(0.2, 0.2, 0.6, 0.6)
    }
    return solids to holes
}

internal fun Float.absf() = abs(this)
