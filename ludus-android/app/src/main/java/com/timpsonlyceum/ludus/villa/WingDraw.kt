package com.timpsonlyceum.ludus.villa

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as GCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.ludus.core.AmbientTrack
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.rememberAmbientTime
import com.timpsonlyceum.ludus.core.rememberGameTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// MARK: - The wing drawing kit (Android side of the SwiftUI shapes the rooms are drawn with)
//
// On iOS every room and thing is a tree of SwiftUI Shapes (`Rectangle().fill(…).frame(…).position(…)`).
// Here each is drawn straight into a DrawScope IN POINTS, through `WD` — a DrawScope that also knows:
//   • the SwiftUI shapes as paths in a rect: `rectP`, `rrectP`, `capsuleP`, `circleP` (the circle
//     inscribed in the rect, centred, as SwiftUI's Circle), `ellipseP`;
//   • SwiftUI gradients resolved against the shape's frame (`Ink`: `lg(…)`, `rg(…)`), so
//     `.fill(LinearGradient(colors:, startPoint: .top, endPoint: .bottom))` ports as `fill(p, lg(a, b), frame)`;
//   • transforms that are tracked (`moved`, `rotated`, `scaled` — never the stock translate/rotate/
//     scale), so a moving part knows where it sits;
//   • the moving parts (`motion { }` = `.wingMotion`, `sprites { }` = `WingSprites`): drawn in place
//     at rest (a card, a grid cover, Reduce Motion), or lifted out into the piece's ambient overlay —
//     pre-drawn once to a bitmap and moved there at 15 fps, so the piece itself is recorded once.
//
// `WingCanvas` is a piece: its still drawing (one recorded layer) plus, in a live room, the overlay
// of its moving parts. `t` (`wd.t`) is the WingTick time: `wingStillTime` unless the piece is being
// played with (`moving`), when it runs a 30 Hz clock.

/** SwiftUI's UnitPoints. */
object UP {
    val topLeading = Offset(0f, 0f)
    val top = Offset(0.5f, 0f)
    val topTrailing = Offset(1f, 0f)
    val leading = Offset(0f, 0.5f)
    val center = Offset(0.5f, 0.5f)
    val trailing = Offset(1f, 0.5f)
    val bottomLeading = Offset(0f, 1f)
    val bottom = Offset(0.5f, 1f)
    val bottomTrailing = Offset(1f, 1f)
}

/** A fill/stroke style resolved against a shape's frame (SwiftUI ShapeStyle). */
sealed interface Ink {
    fun brush(frame: Rect): Brush
}

class SolidInk(val color: Color) : Ink {
    override fun brush(frame: Rect): Brush = androidx.compose.ui.graphics.SolidColor(color)
}

/** `LinearGradient(colors:, startPoint:, endPoint:)` (stops: `Gradient.Stop` locations, else even). */
class LinearInk(val colors: List<Color>, val start: Offset, val end: Offset, val stops: List<Float>? = null) : Ink {
    override fun brush(frame: Rect): Brush {
        val a = Offset(frame.left + start.x * frame.width, frame.top + start.y * frame.height)
        val b = Offset(frame.left + end.x * frame.width, frame.top + end.y * frame.height)
        // a zero-length gradient (a 0-high frame) would throw: fall back to the first colour
        if ((a - b).getDistanceSquared() < 1e-8f) return androidx.compose.ui.graphics.SolidColor(colors.first())
        return if (stops != null) Brush.linearGradient(*stops.zip(colors).toTypedArray(), start = a, end = b)
        else Brush.linearGradient(colors, start = a, end = b)
    }
}

/** `RadialGradient(colors:, center:, startRadius:, endRadius:)` — radii in points. */
class RadialInk(val colors: List<Color>, val center: Offset, val startRadius: Float, val endRadius: Float, val stops: List<Float>? = null) : Ink {
    override fun brush(frame: Rect): Brush {
        val c = Offset(frame.left + center.x * frame.width, frame.top + center.y * frame.height)
        val r = max(0.001f, endRadius)
        val a = (startRadius / r).coerceIn(0f, 1f)
        val n = colors.size
        val locs = stops ?: List(n) { i -> if (n == 1) 0f else i / (n - 1f) }
        val pairs = locs.zip(colors).map { (l, col) -> (a + (1 - a) * l) to col }.toMutableList()
        if (a > 0f) pairs.add(0, 0f to colors.first())
        return Brush.radialGradient(*pairs.toTypedArray(), center = c, radius = r, tileMode = TileMode.Clamp)
    }
}

/** `LinearGradient(colors: [..], startPoint: start, endPoint: end)` — defaults top → bottom. */
fun lg(colors: List<Color>, start: Offset = UP.top, end: Offset = UP.bottom): LinearInk = LinearInk(colors, start, end)
fun lg(a: Color, b: Color, start: Offset = UP.top, end: Offset = UP.bottom): LinearInk = LinearInk(listOf(a, b), start, end)
fun lg(a: Color, b: Color, c: Color, start: Offset = UP.top, end: Offset = UP.bottom): LinearInk = LinearInk(listOf(a, b, c), start, end)
fun lg(a: Color, b: Color, c: Color, d: Color, start: Offset = UP.top, end: Offset = UP.bottom): LinearInk = LinearInk(listOf(a, b, c, d), start, end)
/** Leading → trailing. */
fun hlg(a: Color, b: Color): LinearInk = LinearInk(listOf(a, b), UP.leading, UP.trailing)
fun hlg(a: Color, b: Color, c: Color): LinearInk = LinearInk(listOf(a, b, c), UP.leading, UP.trailing)
/** `RadialGradient(colors:, center:, startRadius:, endRadius:)`. */
fun rg(colors: List<Color>, center: Offset = UP.center, startRadius: Float = 0f, endRadius: Float): RadialInk =
    RadialInk(colors, center, startRadius, endRadius)
fun rg(a: Color, b: Color, center: Offset = UP.center, startRadius: Float = 0f, endRadius: Float): RadialInk =
    RadialInk(listOf(a, b), center, startRadius, endRadius)
fun rg(a: Color, b: Color, c: Color, center: Offset = UP.center, startRadius: Float = 0f, endRadius: Float): RadialInk =
    RadialInk(listOf(a, b, c), center, startRadius, endRadius)

/** `Color(hex: 0xRRGGBB)`. */
fun hex(rgb: Int, alpha: Float = 1f): Color = Color(0xFF000000.toInt() or rgb).copy(alpha = alpha)

/** SwiftUI `.brightness(x)`: x added to each channel. */
fun Color.brightness(x: Float): Color = Color((red + x).coerceIn(0f, 1f), (green + x).coerceIn(0f, 1f), (blue + x).coerceIn(0f, 1f), alpha)

// MARK: Shapes as paths (SwiftUI's built-in Shapes in a rect)

fun rectP(r: Rect): Path = Path().apply { addRect(r) }
fun rrectP(r: Rect, radius: Float): Path = Path().apply {
    val k = min(radius, min(r.width, r.height) / 2).coerceAtLeast(0f)
    addRoundRect(androidx.compose.ui.geometry.RoundRect(r, k, k))
}
fun capsuleP(r: Rect): Path = rrectP(r, min(r.width, r.height) / 2)
/** SwiftUI `Circle()` in a frame: the largest circle centred in it. */
fun circleP(r: Rect): Path = Path().apply {
    val d = min(r.width, r.height)
    addSwiftOval(Rect(r.center.x - d / 2, r.center.y - d / 2, r.center.x + d / 2, r.center.y + d / 2))
}
fun ellipseP(r: Rect): Path = Path().apply { addSwiftOval(r) }

/** An oval as SwiftUI/Core Graphics draws it: starting at the right-hand point and running
 *  clockwise on screen (so `.trim(from: 0.5, to: 1)` is the TOP half, as on iOS). */
fun Path.addSwiftOval(r: Rect) {
    arcTo(r, 0f, 180f, true)
    arcTo(r, 180f, 180f, false)
    close()
}
/** A closed polygon of unit points in `r` (each `(x, y)` a fraction of the rect). */
fun polyP(r: Rect, vararg pts: Pair<Float, Float>): Path = Path().apply {
    pts.forEachIndexed { i, q ->
        val x = r.left + q.first * r.width
        val y = r.top + q.second * r.height
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}
fun polyP(r: Rect, pts: List<Pair<Float, Float>>): Path = polyP(r, *pts.toTypedArray())

/** A rect of size (w, h) centred at (cx, cy) — `.frame(width: w, height: h).position(x: cx, y: cy)`. */
fun ctr(cx: Float, cy: Float, w: Float, h: Float): Rect = Rect(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2)
/** `CGRect(x:y:width:height:)`. */
fun xywh(x: Float, y: Float, w: Float, h: Float): Rect = Rect(x, y, x + w, y + h)

/** A path in unit space (`u(x, y)` maps 0…1 onto `r`) — the wings' `Pth { p, u in … }`. */
inline fun unitPath(r: Rect, build: Path.(u: (Float, Float) -> Offset) -> Unit): Path {
    val p = Path()
    p.build { x, y -> Offset(r.left + x * r.width, r.top + y * r.height) }
    return p
}

fun Path.moveTo(p: Offset) = moveTo(p.x, p.y)
fun Path.lineTo(p: Offset) = lineTo(p.x, p.y)
/** `addQuadCurve(to: p, control: c)` — note the order: TO first, as Swift. */
fun Path.quadTo(to: Offset, control: Offset) = quadraticTo(control.x, control.y, to.x, to.y)
/** `addCurve(to:control1:control2:)` — TO first, as Swift. */
fun Path.curveTo(to: Offset, c1: Offset, c2: Offset) = cubicTo(c1.x, c1.y, c2.x, c2.y, to.x, to.y)
fun Path.addEllipse(r: Rect) = addOval(r)
fun Path.addLines(pts: List<Offset>) { pts.forEachIndexed { i, q -> if (i == 0) moveTo(q) else lineTo(q) } }

/**
 * SwiftUI `addArc(center:radius:startAngle:endAngle:clockwise:)` in SCREEN terms: Swift's
 * `clockwise: false` sweeps with increasing angle (clockwise on the y-down screen). Joins from the
 * current point with a line, as SwiftUI does.
 */
fun Path.arc(center: Offset, radius: Float, startDeg: Float, endDeg: Float, clockwise: Boolean) {
    var sweep = endDeg - startDeg
    if (!clockwise) { while (sweep < 0) sweep += 360f } else { while (sweep > 0) sweep -= 360f }
    arcTo(Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius), startDeg, sweep, false)
}

/** `Path.applying(CGAffineTransform(rotationAngle:))` then translation. */
fun Path.transformed(m: Matrix): Path = Path().also { it.addPath(this); it.transform(m) }

/** The outline of a stroke (`strokedPath(StrokeStyle(…))`), as a fillable path. */
fun strokedPath(p: Path, width: Float, cap: StrokeCap = StrokeCap.Butt, join: StrokeJoin = StrokeJoin.Miter): Path {
    val paint = android.graphics.Paint().apply {
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = width
        strokeCap = when (cap) { StrokeCap.Round -> android.graphics.Paint.Cap.ROUND; StrokeCap.Square -> android.graphics.Paint.Cap.SQUARE; else -> android.graphics.Paint.Cap.BUTT }
        strokeJoin = when (join) { StrokeJoin.Round -> android.graphics.Paint.Join.ROUND; StrokeJoin.Bevel -> android.graphics.Paint.Join.BEVEL; else -> android.graphics.Paint.Join.MITER }
    }
    val dst = android.graphics.Path()
    @Suppress("DEPRECATION")
    paint.getFillPath(p.asAndroidPath(), dst)
    return dst.asComposePath()
}

/** SwiftUI `.trim(from:to:)` over the whole path (every contour, in order). */
fun trimmed(p: Path, from: Float, to: Float): Path {
    val pm = android.graphics.PathMeasure(p.asAndroidPath(), false)
    val lens = ArrayList<Float>()
    do { lens.add(pm.length) } while (pm.nextContour())
    val total = lens.sum()
    val a = total * from.coerceIn(0f, 1f)
    val b = total * to.coerceIn(0f, 1f)
    val out = android.graphics.Path()
    val pm2 = android.graphics.PathMeasure(p.asAndroidPath(), false)
    var acc = 0f
    var i = 0
    do {
        val l = lens[i]
        val s = max(a, acc) - acc
        val e = min(b, acc + l) - acc
        if (e > s) pm2.getSegment(s, e, out, true)
        acc += l; i++
    } while (pm2.nextContour())
    return out.asComposePath()
}

// MARK: Moving parts

/** One moving part of a piece, lifted out of its still drawing. */
internal class WingPart(
    val matrix: Matrix,           // where the part's coordinates sit in the piece (points)
    val art: Rect,                // the region pre-drawn to a bitmap (part coordinates)
    val draw: WD.() -> Unit,      // draws the picture (part coordinates)
    val fps: Double,
    val frame: Rect,              // the moving view's frame (part coordinates)
    val anchor: Offset,           // where it turns/scales about (part coordinates)
    val tracks: List<AmbientTrack> = emptyList(),
    // sprites: n copies of `art` posed about `frame`
    val count: Int = 0,
    val period: Double = 1.0,
    val pose: ((Int, Double) -> WingPose)? = null,
    val clip: Path? = null,
) {
    private var cache: Pair<Float, ImageBitmap>? = null
    fun image(density: Float, tm: TextMeasurer): ImageBitmap {
        cache?.let { if (it.first == density) return it.second }
        val w = max(1, (art.width * density).roundToInt())
        val h = max(1, (art.height * density).roundToInt())
        val bmp = ImageBitmap(w, h)
        CanvasDrawScope().draw(Density(density), LayoutDirection.Ltr, GCanvas(bmp), Size(w.toFloat(), h.toFloat())) {
            withTransform({ scale(density, density, Offset.Zero); translate(-art.left, -art.top) }) {
                WD(this, tm, live = false, collect = false, parts = null, t = wingStillTime).draw()
            }
        }
        cache = density to bmp
        return bmp
    }
}

/**
 * A DrawScope in points with the SwiftUI shape kit. `live`: in an open room (moving parts are lifted
 * out); `collect`: a dry run that only gathers the moving parts (draws nothing).
 */
class WD internal constructor(
    private val ds: DrawScope,
    val tm: TextMeasurer,
    val live: Boolean,
    @PublishedApi internal val collect: Boolean,
    internal val parts: MutableList<WingPart>?,
    /** The WingTick time (`wingStillTime` at rest). */
    val t: Double,
) : DrawScope by ds {
    /** The tracked transform (piece coordinates ← current coordinates). */
    @PublishedApi internal val m = Matrix()

    /** The tracked clip, in piece coordinates (so a lifted-out moving part stays clipped). */
    @PublishedApi internal var clipNow: Path? = null

    @PublishedApi internal fun pushClip(p: Path): Path? {
        val old = clipNow
        val pc = p.transformed(m)
        clipNow = if (old == null) pc else Path.combine(androidx.compose.ui.graphics.PathOperation.Intersect, old, pc)
        return old
    }

    // ---- fills and strokes ----

    fun fill(p: Path, c: Color, alpha: Float = 1f) {
        if (collect) return
        drawPath(p, c, alpha = alpha.coerceIn(0f, 1f))
    }

    fun fill(p: Path, ink: Ink, frame: Rect = p.getBounds(), alpha: Float = 1f) {
        if (collect) return
        if (ink is SolidInk) { drawPath(p, ink.color, alpha = alpha.coerceIn(0f, 1f)); return }
        drawPath(p, ink.brush(frame), alpha = alpha.coerceIn(0f, 1f))
    }

    fun stroke(p: Path, c: Color, width: Float, cap: StrokeCap = StrokeCap.Butt, join: StrokeJoin = StrokeJoin.Miter,
               dash: FloatArray? = null, alpha: Float = 1f) {
        if (collect) return
        drawPath(p, c, alpha = alpha.coerceIn(0f, 1f), style = Stroke(width, cap = cap, join = join, pathEffect = dash?.let { PathEffect.dashPathEffect(it) }))
    }

    fun stroke(p: Path, ink: Ink, width: Float, frame: Rect = p.getBounds(), cap: StrokeCap = StrokeCap.Butt,
               join: StrokeJoin = StrokeJoin.Miter, dash: FloatArray? = null, alpha: Float = 1f) {
        if (collect) return
        drawPath(p, ink.brush(frame), alpha = alpha.coerceIn(0f, 1f), style = Stroke(width, cap = cap, join = join, pathEffect = dash?.let { PathEffect.dashPathEffect(it) }))
    }

    /** `shape.fill(c).blur(radius:)` — a soft-edged fill. */
    fun blurFill(p: Path, c: Color, radius: Float, alpha: Float = 1f) {
        if (collect) return
        if (radius <= 0f) { fill(p, c, alpha); return }
        drawIntoCanvas { cv ->
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = c.copy(alpha = c.alpha * alpha).toArgb()
                maskFilter = android.graphics.BlurMaskFilter(radius * 1.5f, android.graphics.BlurMaskFilter.Blur.NORMAL)
            }
            cv.nativeCanvas.drawPath(p.asAndroidPath(), paint)
        }
    }

    /** `shape.fill(ink).blur(radius:)` with a gradient. */
    fun blurFill(p: Path, ink: Ink, frame: Rect, radius: Float, alpha: Float = 1f) {
        if (collect) return
        drawIntoCanvas { cv ->
            val cp = androidx.compose.ui.graphics.Paint()
            ink.brush(frame).applyTo(Size(frame.width, frame.height), cp, alpha.coerceIn(0f, 1f))
            val fp = cp.asFrameworkPaint()
            fp.isAntiAlias = true
            if (radius > 0f) fp.maskFilter = android.graphics.BlurMaskFilter(radius * 1.5f, android.graphics.BlurMaskFilter.Blur.NORMAL)
            cv.nativeCanvas.drawPath(p.asAndroidPath(), fp)
        }
    }

    // ---- text ----

    /**
     * `Text(s).font(style).foregroundStyle(c).lineLimit(1).minimumScaleFactor(minScale)` framed in
     * `r` (centred in it), shrunk to fit its width (down to minScale).
     */
    fun text(s: String, r: Rect, style: TextStyle, c: Color, minScale: Float = 1f, alpha: Float = 1f) {
        if (collect) return
        // SwiftUI shrinks a one-line Text (down to minimumScaleFactor) until it fits its frame both
        // ways, measuring the font's natural line (ascent + descent), not a set line height.
        var st = style.copy(color = c, lineHeight = androidx.compose.ui.unit.TextUnit.Unspecified)
        var res = tm.measure(s, st, maxLines = 1, softWrap = false, density = Density(1f, 1f))
        val w = res.size.width.toFloat()
        val h = res.size.height.toFloat()
        var k = 1f
        if (w > r.width && r.width > 0f) k = min(k, r.width / w)
        if (h > r.height && r.height > 0f) k = min(k, r.height / h)
        if (k < 1f) {
            k = max(minScale, k)
            st = st.copy(fontSize = (st.fontSize.value * k).sp, letterSpacing = if (st.letterSpacing.isSp) (st.letterSpacing.value * k).sp else st.letterSpacing)
            res = tm.measure(s, st, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, density = Density(1f, 1f))
        }
        val tw = res.size.width.toFloat()
        val th = res.size.height.toFloat()
        drawText(res, topLeft = Offset(r.center.x - tw / 2, r.center.y - th / 2), alpha = alpha)
    }

    /** A one-line Text's natural size in points (ascent + descent high), as SwiftUI lays it out. */
    fun textSize(s: String, style: TextStyle): Size {
        val res = tm.measure(s, style.copy(lineHeight = androidx.compose.ui.unit.TextUnit.Unspecified), maxLines = 1, softWrap = false, density = Density(1f, 1f))
        return Size(res.size.width.toFloat(), res.size.height.toFloat())
    }

    // ---- tracked transforms ----

    inline fun moved(dx: Float, dy: Float, block: WD.() -> Unit) {
        if (dx == 0f && dy == 0f) { block(); return }
        val saved = m.values.copyOf()
        m.translate(dx, dy)
        withTransform({ translate(dx, dy) }) { this@WD.block() }
        saved.copyInto(m.values)
    }

    /** `.rotationEffect(.degrees(deg))` about `pivot` (a view's centre, unless an anchor is given). */
    inline fun rotated(deg: Float, pivot: Offset, block: WD.() -> Unit) {
        if (deg == 0f) { block(); return }
        val saved = m.values.copyOf()
        m.translate(pivot.x, pivot.y); m.rotateZ(deg); m.translate(-pivot.x, -pivot.y)
        withTransform({ rotate(deg, pivot) }) { this@WD.block() }
        saved.copyInto(m.values)
    }

    /** `.scaleEffect(x: sx, y: sy, anchor:)` about `pivot`. */
    inline fun scaled(sx: Float, sy: Float, pivot: Offset, block: WD.() -> Unit) {
        if (sx == 1f && sy == 1f) { block(); return }
        val saved = m.values.copyOf()
        m.translate(pivot.x, pivot.y); m.scale(sx, sy); m.translate(-pivot.x, -pivot.y)
        withTransform({ scale(sx, sy, pivot) }) { this@WD.block() }
        saved.copyInto(m.values)
    }

    /** `.clipShape(path)` / `.mask(shape)` / `.clipped()`. */
    inline fun clipped(p: Path, block: WD.() -> Unit) {
        val old = pushClip(p)
        if (collect) block() else clipPath(p) { this@WD.block() }
        clipNow = old
    }

    inline fun clipped(r: Rect, block: WD.() -> Unit) {
        val old = pushClip(rectP(r))
        if (collect) block() else clipRect(r.left, r.top, r.right, r.bottom, ClipOp.Intersect) { this@WD.block() }
        clipNow = old
    }

    /** A group drawn at `alpha` as one (`ZStack { … }.opacity(a)`). */
    inline fun group(alpha: Float, block: WD.() -> Unit) {
        if (collect || alpha >= 0.999f) { block(); return }
        if (alpha <= 0.001f) return
        drawIntoCanvas { cv ->
            cv.saveLayer(Rect(-1e5f, -1e5f, 1e5f, 1e5f), androidx.compose.ui.graphics.Paint().also { it.alpha = alpha })
            this@WD.block()
            cv.restore()
        }
    }

    // ---- moving parts ----

    /**
     * `.wingMotion(anchor:pad:fps:showsAtRest:) { size in tracks }` on the view whose frame is
     * `frame` (current coordinates; after `.position(…)` that is the PARENT's whole frame).
     * `anchor` is a unit point of the frame; `pad` (a fraction of its size) keeps what draws outside
     * it. `art` (optional) narrows the pre-drawn region to the picture's bounds. At rest (not live)
     * the picture is drawn in place (or not at all if `!showsAtRest`).
     */
    fun motion(frame: Rect, anchor: Offset = UP.center, pad: Float = 0f, fps: Double = 15.0, showsAtRest: Boolean = true,
               art: Rect? = null, tracks: (Size) -> List<AmbientTrack>, draw: WD.() -> Unit) {
        if (!live) {
            if (showsAtRest && !collect) draw()
            return
        }
        if (!collect) return       // drawn by the overlay
        val ax = frame.left + anchor.x * frame.width
        val ay = frame.top + anchor.y * frame.height
        val px = pad * frame.width
        val py = pad * frame.height
        val bw = max(1f, 2 * (max(ax - frame.left, frame.right - ax) + px))
        val bh = max(1f, 2 * (max(ay - frame.top, frame.bottom - ay) + py))
        val region = art ?: Rect(ax - bw / 2, ay - bh / 2, ax + bw / 2, ay + bh / 2)
        parts?.add(WingPart(Matrix(m.values.copyOf()), region, draw, fps, frame, Offset(ax, ay), tracks(frame.size), clip = clipNow))
    }

    /**
     * `WingSprites(count:period:size:fps:pose:) { picture }` filling `frame`: `size` is the
     * picture's frame in fractions of `frame`; `picture` draws in its own box (0, 0, pw, ph).
     */
    fun sprites(frame: Rect, count: Int = 1, period: Double, size: Size, fps: Double = 15.0,
                pose: (Int, Double) -> WingPose, picture: WD.(Size) -> Unit) {
        val pw = max(0.5f, size.width * frame.width)
        val ph = max(0.5f, size.height * frame.height)
        val psz = Size(pw, ph)
        if (!live) {
            if (collect) return
            for (i in 0 until count) {
                val p = pose(i, 0.0)
                val cx = frame.left + frame.width * p.x.toFloat()
                val cy = frame.top + frame.height * p.y.toFloat()
                group(p.opacity.toFloat()) {
                    rotated(p.angle.toFloat(), Offset(cx, cy)) {
                        scaled(p.sx.toFloat(), p.sy.toFloat(), Offset(cx, cy)) {
                            moved(cx - pw / 2, cy - ph / 2) { picture(psz) }
                        }
                    }
                }
            }
            return
        }
        if (!collect) return
        parts?.add(WingPart(Matrix(m.values.copyOf()), Rect(0f, 0f, pw, ph), { picture(psz) }, fps, frame, Offset.Zero,
            count = count, period = period, pose = pose, clip = clipNow))
    }
}

/** Draws [draw] as a still piece (no moving parts lifted out): for bitmaps and cards. */
fun DrawScope.wingStill(tm: TextMeasurer, draw: WD.() -> Unit) {
    WD(this, tm, live = false, collect = false, parts = null, t = wingStillTime).draw()
}

private val dryBitmap by lazy { ImageBitmap(1, 1) }

/** The moving parts [draw] would lift out at [size] (a dry run that draws nothing). */
internal fun collectParts(tm: TextMeasurer, size: Size, t: Double, draw: WD.(Size) -> Unit): List<WingPart> {
    val out = ArrayList<WingPart>()
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, GCanvas(dryBitmap), Size(1f, 1f)) {
        WD(this, tm, live = true, collect = true, parts = out, t = t).draw(size)
    }
    return out
}

/** Is this piece live (its parts move): inside a room, not a grid cover, not Reduce Motion. */
@Composable
fun wingIsLive(): Boolean = LocalWingLive.current && !LocalCoverStill.current && !LudusMotion.reduced

/**
 * A piece drawn with the wing kit, filling its frame. Drawn once (its own layer); in a live room
 * its moving parts go to an overlay moved at their fps. [moving] = being played with (`WingTick`):
 * the drawing itself then redraws at 30 Hz with `t`.
 */
@Composable
fun WingCanvas(modifier: Modifier = Modifier, moving: Boolean = false, draw: WD.(Size) -> Unit) {
    val tm = rememberTextMeasurer()
    val live = wingIsLive()
    val ticking = moving && live
    val clock = if (ticking) rememberGameTime(paused = false) else null
    val hasParts = live && collectParts(tm, Size(100f, 100f), wingStillTime, draw).isNotEmpty()
    Box(modifier) {
        Spacer(
            Modifier
                .matchParentSize()
                .graphicsLayer()
                .drawBehind {
                    val k = density
                    val sz = Size(size.width / k, size.height / k)
                    val t = clock?.value ?: wingStillTime
                    withTransform({ scale(k, k, Offset.Zero) }) {
                        WD(this, tm, live = live, collect = false, parts = null, t = t).draw(sz)
                    }
                },
        )
        if (hasParts) WingPartsOverlay(Modifier.matchParentSize(), tm, draw)
    }
}

@Composable
private fun WingPartsOverlay(modifier: Modifier, tm: TextMeasurer, draw: WD.(Size) -> Unit) {
    val dens = LocalDensity.current.density
    val holder = remember { arrayOfNulls<List<WingPart>>(1) }
    val fps = 15.0
    val time = rememberAmbientTime(fps, paused = false)
    Spacer(
        modifier
            .graphicsLayer()
            .drawWithCache {
                val k = dens
                val sz = Size(size.width / k, size.height / k)
                val parts = collectParts(tm, sz, wingStillTime, draw)
                holder[0] = parts
                val images = parts.map { it.image(k, tm) }
                onDrawBehind {
                    val now = time.value
                    withTransform({ scale(k, k, Offset.Zero) }) {
                        parts.forEachIndexed { i, p -> drawPart(p, images[i], now, k) }
                    }
                }
            },
    )
}

/** Core Animation's stepped keyframes: the sample time of a track of `period` at `fps`. */
private fun stepTime(now: Double, period: Double, fps: Double): Double {
    val n = max(2, (period * fps).roundToInt())
    val p = n / fps
    val idx = floor(((now % p + p) % p) * fps).coerceIn(0.0, (n - 1).toDouble())
    return idx * p / n
}

private fun DrawScope.drawPart(p: WingPart, img: ImageBitmap, now: Double, k: Float) {
    val c = p.clip
    if (c != null) clipPath(c) { drawPartIn(p, img, now, k) } else drawPartIn(p, img, now, k)
}

private fun DrawScope.drawPartIn(p: WingPart, img: ImageBitmap, now: Double, k: Float) {
    val pose = p.pose
    if (pose != null) {
        val ts = stepTime(now, p.period, p.fps)
        val pw = p.art.width
        val ph = p.art.height
        withTransform({ transform(p.matrix) }) {
            for (i in 0 until p.count) {
                val q = pose(i, ts)
                if (q.opacity <= 0.001) continue
                val cx = p.frame.left + p.frame.width * q.x.toFloat()
                val cy = p.frame.top + p.frame.height * q.y.toFloat()
                withTransform({
                    translate(cx, cy)
                    if (q.angle != 0.0) rotate(q.angle.toFloat(), Offset.Zero)
                    if (q.sx != 1.0 || q.sy != 1.0) scale(q.sx.toFloat(), q.sy.toFloat(), Offset.Zero)
                    scale(1f / k, 1f / k, Offset.Zero)
                }) {
                    drawImage(img, topLeft = Offset(-pw * k / 2, -ph * k / 2), alpha = q.opacity.toFloat().coerceIn(0f, 1f))
                }
            }
        }
        return
    }
    var cx = p.anchor.x.toDouble()
    var cy = p.anchor.y.toDouble()
    var tx = 0.0; var ty = 0.0; var sx = 1.0; var sy = 1.0; var rot = 0.0; var alpha = 1.0
    for (tr in p.tracks) {
        val v = tr.value(stepTime(now, tr.period, p.fps))
        when (tr.keyPath) {
            "position.x" -> cx = p.frame.left + v
            "position.y" -> cy = p.frame.top + v
            "transform.translation.x" -> tx = v
            "transform.translation.y" -> ty = v
            "transform.scale" -> { sx = v; sy = v }
            "transform.scale.x" -> sx = v
            "transform.scale.y" -> sy = v
            "transform.rotation.z", "transform.rotation" -> rot = v
            "opacity" -> alpha = v
        }
    }
    if (alpha <= 0.001) return
    withTransform({
        transform(p.matrix)
        translate((cx + tx).toFloat(), (cy + ty).toFloat())
        if (rot != 0.0) rotate((rot * 180 / PI).toFloat(), Offset.Zero)
        if (sx != 1.0 || sy != 1.0) scale(sx.toFloat(), sy.toFloat(), Offset.Zero)
        translate(-p.anchor.x, -p.anchor.y)
        scale(1f / k, 1f / k, Offset(p.art.left, p.art.top))
    }) {
        drawImage(img, topLeft = Offset(p.art.left, p.art.top), alpha = alpha.toFloat().coerceIn(0f, 1f))
    }
}

@Suppress("unused")
private fun unusedAbs(x: Float) = abs(x)
