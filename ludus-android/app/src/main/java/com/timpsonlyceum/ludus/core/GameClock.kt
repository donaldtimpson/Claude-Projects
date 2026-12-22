package com.timpsonlyceum.ludus.core

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as GCanvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.text.drawText
import com.timpsonlyceum.ludus.kit.ArcadeModel
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

// MARK: - Frame budget: GameClock (per-frame play) and AmbientLayer (scenery that moves on its own)
//
// The rules (README "Frame budget"), in Compose terms:
//   • No static scenery in a per-frame Canvas: draw it once (a separate Canvas whose lambda reads no
//     ticking state, or `drawWithCache`), and keep the moving part in its own small Canvas.
//   • Ambience (drifting clouds, a flickering beacon, embers, smoke, glints) is an `AmbientLayer`:
//     sprites drawn ONCE to bitmaps and moved at 15/20/24 fps on a shared grid. Only that layer's
//     draw re-runs (it reads the clock in the draw phase, inside its own graphicsLayer): no
//     recomposition, no layout. Still under Reduce Motion; `paused` freezes it.
//   • Per-frame play reads `rememberGameTime(model.phase, moving)` INSIDE a Canvas / graphicsLayer
//     lambda (draw-phase only), or wraps a small subtree in `GameClock { now -> }` (recomposes only
//     that lambda). ≤30 Hz, stopped off `.playing` and whenever nothing moves. 60 Hz only for rhythm.
//   • Never animate a shadow's blur forever — pulse the alpha/scale of a pre-drawn glow instead.
//   • No per-frame writes to an ArcadeModel's state: every observed change recomposes its readers.
//
// Units: `PtCanvas` / `AmbientArt` hand their draw lambdas a DrawScope scaled to POINTS (dp), so a
// Swift Canvas ports number for number (`ctx.fill(Path(ellipseIn: CGRect(x: 4, …)))` → the same 4).

/**
 * The play clock: seconds on the monotonic clock ([Main.now]), refreshed at most [fps] times a
 * second (60 with [rhythm]) and frozen while [paused]. Read `.value` in a draw lambda.
 */
@Composable
fun rememberGameTime(paused: Boolean, fps: Double = 30.0, rhythm: Boolean = false): State<Double> {
    val t = remember { mutableDoubleStateOf(Main.now()) }
    val hz = if (rhythm) 60.0 else max(1.0, minOf(30.0, fps))
    LaunchedEffect(paused, hz) {
        if (paused) return@LaunchedEffect
        val minGap = (1e9 / hz * 0.92).toLong()
        var last = 0L
        t.doubleValue = Main.now()
        while (true) {
            withFrameNanos { n ->
                if (n - last >= minGap) {
                    last = n
                    t.doubleValue = Main.now()
                }
            }
        }
    }
    return t
}

/** Ticks only while `phase == .playing` and the caller says something is `moving`. */
@Composable
fun rememberGameTime(phase: ArcadeModel.Phase, moving: Boolean = true, rhythm: Boolean = false, fps: Double = 30.0): State<Double> =
    rememberGameTime(paused = phase != ArcadeModel.Phase.playing || !moving, fps = fps, rhythm = rhythm)

/**
 * `GameClock(paused:) { now in … }`: recomposes [content] (only it) on every tick. Prefer reading
 * [rememberGameTime] inside a Canvas when the moving part is drawn.
 */
@Composable
fun GameClock(paused: Boolean, rhythm: Boolean = false, fps: Double = 30.0, content: @Composable (now: Double) -> Unit) {
    val t by rememberGameTime(paused, fps, rhythm)
    content(t)
}

@Composable
fun GameClock(phase: ArcadeModel.Phase, moving: Boolean = true, rhythm: Boolean = false, fps: Double = 30.0, content: @Composable (now: Double) -> Unit) =
    GameClock(paused = phase != ArcadeModel.Phase.playing || !moving, rhythm = rhythm, fps = fps, content = content)

/**
 * A Canvas in POINTS: the DrawScope is scaled by the density, so every number is a SwiftUI point
 * (strokes too). `size` is the canvas size in points. For text use `drawTextPt`.
 */
@Composable
fun PtCanvas(modifier: Modifier, onDraw: DrawScope.(size: Size) -> Unit) {
    Canvas(modifier.graphicsLayer()) {
        val k = density
        val sz = Size(size.width / k, size.height / k)
        scale(k, k, pivot = Offset.Zero) { onDraw(sz) }
    }
}

/**
 * Text in a points scope (`PtCanvas`, `AmbientArt`): measured at 1 px per point so the scope's
 * scale makes it the right size. Swift `ctx.draw(ctx.resolve(Text(s).font(f)), at: p)` (centred)
 * → `drawTextPt(measurer, s, style, p)`. Returns the text's size in points.
 */
fun DrawScope.drawTextPt(
    measurer: androidx.compose.ui.text.TextMeasurer,
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    at: Offset,
    anchor: Offset = Offset(0.5f, 0.5f),
    alpha: Float = 1f,
): Size {
    val r = measurer.measure(iosGlyphs(text, style), style, density = Density(1f, 1f))
    val w = r.size.width.toFloat()
    val h = r.size.height.toFloat()
    val tl = Offset(at.x - w * anchor.x, at.y - h * anchor.y)
    if (alpha >= 0.999f) { drawText(r, topLeft = tl); return Size(w, h) }
    if (alpha <= 0.001f) return Size(w, h)
    // Colour emoji ignore a text alpha, and a fade layer (saveLayer) is clipped to the canvas, so a
    // faded label hanging outside it vanished. Instead: the text rendered once into a bitmap (at the
    // screen's resolution) and drawn with the alpha, which draws wherever it lands.
    val k = density.coerceAtLeast(1f)
    val img = fadedTextBitmap(measurer, text, style, k)
    translate(tl.x, tl.y) {
        scale(1 / k, 1 / k, pivot = Offset.Zero) { drawImage(img, Offset.Zero, alpha = alpha) }
    }
    return Size(w, h)
}

private val fadedText = object : LinkedHashMap<Any, ImageBitmap>(32, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Any, ImageBitmap>?): Boolean = size > 48
}

/** The text drawn into a bitmap at k pixels a point (cached: a fading label redraws only its alpha). */
private fun fadedTextBitmap(measurer: androidx.compose.ui.text.TextMeasurer, text: String,
                            style: androidx.compose.ui.text.TextStyle, k: Float): ImageBitmap {
    val key = Triple(text, style, k)
    fadedText[key]?.let { return it }
    val r = measurer.measure(iosGlyphs(text, style), style, density = Density(k, 1f))
    val bmp = ImageBitmap(maxOf(1, r.size.width), maxOf(1, r.size.height))
    CanvasDrawScope().draw(Density(k, 1f), androidx.compose.ui.unit.LayoutDirection.Ltr, GCanvas(bmp),
        Size(r.size.width.toFloat(), r.size.height.toFloat())) { drawText(r) }
    fadedText[key] = bmp
    return bmp
}

/** Measures text in points (see [drawTextPt]). */
fun measureTextPt(measurer: androidx.compose.ui.text.TextMeasurer, text: String, style: androidx.compose.ui.text.TextStyle): Size {
    val r = measurer.measure(iosGlyphs(text, style), style, density = Density(1f, 1f))
    return Size(r.size.width.toFloat(), r.size.height.toFloat())
}

// MARK: - AmbientLayer

/**
 * A picture drawn once ([draw] in points, `size` in points) and shared by any number of sprites.
 * The bitmap is made at the screen's pixel density on first use.
 */
class AmbientArt(val size: Size, val draw: DrawScope.(Size) -> Unit) {
    private var cache: Pair<Float, ImageBitmap>? = null

    fun image(density: Float): ImageBitmap {
        cache?.let { if (it.first == density) return it.second }
        val w = max(1, (size.width * density).roundToInt())
        val h = max(1, (size.height * density).roundToInt())
        val bmp = ImageBitmap(w, h)
        CanvasDrawScope().draw(Density(density), LayoutDirection.Ltr, GCanvas(bmp), Size(w.toFloat(), h.toFloat())) {
            scale(density, density, pivot = Offset.Zero) { draw(this@AmbientArt.size) }
        }
        cache = density to bmp
        return bmp
    }
}

/** One animated property of a sprite: `value(t)` for t in 0 until period seconds, looped forever.
 *  Key paths (as Core Animation's): "position.x", "position.y", "transform.translation.x/y",
 *  "transform.scale", "transform.scale.x/y", "transform.rotation.z" (radians), "opacity". */
class AmbientTrack(val keyPath: String, val period: Double, val value: (Double) -> Double)

class AmbientSprite(
    var art: AmbientArt,
    var center: Offset,                  // points
    var opacity: Double = 1.0,
    var tracks: List<AmbientTrack> = emptyList(),
)

/** A breathing pulse: 0 → 1 → 0 over `period`, easing each way (SwiftUI's
 *  `.easeInOut(duration: period / 2).repeatForever(autoreverses: true)`). */
fun ambientBreath(t: Double, period: Double): Double {
    val u = t / (period / 2)
    val x = if (u <= 1) u else 2 - u
    return x * x * (3 - 2 * x)
}

/**
 * The ambience clock for a layer at [fps]: whole steps of a grid shared by every layer (the same
 * fps steps on the same frames), frozen while [paused] (and resumed where it stopped), still under
 * Reduce Motion. Read `.value` in the draw phase only.
 */
@Composable
fun rememberAmbientTime(fps: Double, paused: Boolean): State<Double> {
    val t = remember { mutableDoubleStateOf(0.0) }
    val offset = remember { doubleArrayOf(0.0, -1.0) }   // [time lost to pauses, paused-at]
    val still = LudusMotion.reduced
    LaunchedEffect(paused, fps, still) {
        if (still) return@LaunchedEffect
        val now = Main.now()
        if (paused) {
            if (offset[1] < 0) offset[1] = now
            return@LaunchedEffect
        }
        if (offset[1] >= 0) { offset[0] += now - offset[1]; offset[1] = -1.0 }
        while (true) {
            withFrameNanos {
                val s = floor((Main.now() - offset[0]) * fps) / fps
                if (s != t.doubleValue) t.doubleValue = s
            }
        }
    }
    return t
}

/**
 * Sprites moved at [fps] on the shared grid. [build] lays them out for the layer's size (points);
 * it runs again only when the size changes. [paused] freezes them in place (pass
 * `phase != .playing`). Under Reduce Motion they hold still. Draws nothing under hit testing.
 */
@Composable
fun AmbientLayer(modifier: Modifier = Modifier, fps: Double = 24.0, paused: Boolean = false, build: (Size) -> List<AmbientSprite>) {
    val time = rememberAmbientTime(fps, paused)
    val still = LudusMotion.reduced
    val dens = LocalDensity.current.density
    Spacer(
        modifier
            .fillMaxSize()
            .graphicsLayer()
            .drawWithCache {
                val k = dens
                val sprites = build(Size(size.width / k, size.height / k))
                val images = sprites.map { it.art.image(k) }
                onDrawBehind {
                    val t = if (still) 0.0 else time.value
                    for ((i, s) in sprites.withIndex()) drawSprite(s, images[i], t, fps, k, still)
                }
            },
    )
}

private fun DrawScope.drawSprite(s: AmbientSprite, img: ImageBitmap, now: Double, fps: Double, k: Float, still: Boolean) {
    var cx = s.center.x.toDouble()
    var cy = s.center.y.toDouble()
    var tx = 0.0
    var ty = 0.0
    var sx = 1.0
    var sy = 1.0
    var rot = 0.0
    var alpha = s.opacity
    if (!still) for (tr in s.tracks) {
        // Core Animation's stepped keyframes: n = round(period·fps) steps, phase = the shared clock.
        val n = max(2, (tr.period * fps).roundToInt())
        val p = n / fps
        val idx = floor(((now % p + p) % p) * fps).coerceIn(0.0, (n - 1).toDouble())
        val v = tr.value(idx * p / n)
        when (tr.keyPath) {
            "position.x" -> cx = v
            "position.y" -> cy = v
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
    val px = ((cx + tx) * k).toFloat()
    val py = ((cy + ty) * k).toFloat()
    withTransform({
        translate(px, py)
        if (rot != 0.0) rotate((rot * 180 / PI).toFloat(), pivot = Offset.Zero)
        if (sx != 1.0 || sy != 1.0) scale(sx.toFloat(), sy.toFloat(), pivot = Offset.Zero)
    }) {
        drawImage(img, topLeft = Offset(-img.width / 2f, -img.height / 2f), alpha = alpha.toFloat().coerceIn(0f, 1f))
    }
}

/**
 * A picture that bobs up and down forever (a pointing hand, a hint): ±[amplitude] points, easing
 * each way over [period], stepped at 15 fps — moved in the graphics layer only (no recomposition).
 */
@Composable
fun AmbientBob(modifier: Modifier = Modifier, amplitude: Float = 6f, period: Double = 1.2, paused: Boolean = false, content: @Composable () -> Unit) {
    val time = rememberAmbientTime(15.0, paused)
    val still = LudusMotion.reduced
    Box(modifier.graphicsLayer {
        if (!still) {
            val t = time.value % period
            translationY = ((-amplitude + 2 * amplitude * ambientBreath(t, period)) * density).toFloat()
        }
    }) { content() }
}

