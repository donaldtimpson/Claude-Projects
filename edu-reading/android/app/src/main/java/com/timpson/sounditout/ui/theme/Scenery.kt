package com.timpson.sounditout.ui.theme

import android.graphics.Paint
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.timpson.sounditout.core.World
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// Port of Scenery.swift.
//
// A theme was only ever a palette, which is why "beach" had nothing beach-like
// about it. A BACKDROP fixes that: a living scene (snow that falls, stars that
// twinkle, a sea that moves), drawn rather than sourced (no assets, no licences,
// correct at every size). It stays behind the card, which keeps its own fill and
// shadow, so a photograph of a dog is still the loudest thing on screen.
//
// Classroom has none of this beyond a plain rule; being the plainest is its job.

// MARK: - backdrop (a living scene)

/** Behind everything. Each unlocked world runs its own particle scene in a single
 *  Canvas redrawn at ~30fps from a time value. Cheap on purpose (one Canvas, counts
 *  kept low) and honest about motion: with animations switched off system-wide the
 *  scene freezes into a still. Not hit-testable: no pointer input is attached. */
@Composable
fun Backdrop(modifier: Modifier = Modifier, world: World = Skin.live.world) {
    val context = LocalContext.current
    // The status bar's height, so a tall phone's scene can sit where the iPhone's does.
    val density = LocalDensity.current
    val top = WindowInsets.statusBars.getTop(density) / density.density
    // And the gesture bar's, so a ground that belongs to the bottom of the screen (the
    // Space planet's horizon) keeps its distance from the cards' bottom edge.
    val bottom = WindowInsets.navigationBars.getBottom(density) / density.density
    val reduceMotion = remember(context) {
        Settings.Global.getFloat(
            context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
        ) == 0f
    }
    // A still world (classroom) has nothing to animate, so driving a 30fps clock over
    // it just repaints an unchanging picture. Draw it once instead. Reduced motion
    // makes every world still, so it takes the same quiet path.
    if (reduceMotion || !LivingScene.isAnimated(world)) {
        Canvas(modifier.fillMaxSize()) { LivingScene.draw(world, 0.0, size, this, top, bottom) }
    } else if (SceneDebug.frozenT != null) {
        val t = SceneDebug.frozenT!!
        Canvas(modifier.fillMaxSize()) { LivingScene.draw(world, t, size, this, top, bottom) }
    } else {
        val t by produceState(sceneNow()) {
            while (true) {
                withFrameNanos { }
                val n = sceneNow()
                // ~30fps: skip every other 60Hz frame (a little slack for jitter).
                if (n - value >= 1.0 / 30.0 - 0.004) value = n
            }
        }
        // `t` is read only inside the draw lambda, so ticks invalidate drawing, not
        // composition.
        Canvas(modifier.fillMaxSize()) { LivingScene.draw(world, t, size, this, top, bottom) }
    }
}

/** DEBUG `--es scenetime <t>` (iOS `-scenetime t`): every place's scene holds still
 *  at moment `t`, so both apps can be photographed with the scene in the same place. */
object SceneDebug {
    @Volatile var frozenT: Double? = null
}

/** Seconds since Swift's reference date (2001-01-01), matching iOS's
 *  `timeIntervalSinceReferenceDate`, so both apps compute the same scene. */
private fun sceneNow(): Double = System.currentTimeMillis() / 1000.0 - 978_307_200.0

/** The per-world scenes. All time-driven and stateless: every particle's position
 *  is a pure function of the time value and a seeded base, so nothing is stored
 *  between frames and the whole thing survives being rebuilt at any moment.
 *
 *  All lengths are in dp (Swift points): `draw` scales the canvas by density once,
 *  so every number below is the Swift number. */
object LivingScene {
    /** Classroom is deliberately still, so it needs no clock. Every other world
     *  moves. Keep this in step with `draw`. */
    fun isAnimated(w: World): Boolean = w.id != "classroom"

    fun draw(w: World, t: Double, size: Size, scope: DrawScope, statusBar: Float = 0f, navBar: Float = 0f) {
        val dn = scope.density
        val W = size.width / dn.toDouble()
        val screenH = size.height / dn.toDouble()
        // The scenes were composed on an iPhone (874 pt tall, content starting under a
        // 62 pt status area). The cards are laid out from the top in the same points on
        // both phones, so on a taller phone a scene stretched to the full height would
        // put its fish, snowman or planet somewhere else behind the cards than on the
        // iPhone. Instead the scene keeps the iPhone's height, hangs from the status
        // bar the way the cards do, and its ground simply runs on to the bottom edge.
        val tall = W < 600 && screenH > W && screenH - statusBar > 812
        val oy = if (tall) statusBar - 62.0 else 0.0
        val H = if (tall) 874.0 else screenH
        floorY = screenH - oy
        // The Space horizon sits just below the deck card's bottom edge on the iPhone
        // (88 pt above the home indicator's safe area). The card is laid out from the
        // bottom too, so on a taller phone the horizon keeps that distance from the
        // bottom rather than hanging from the top, or the card would run over it.
        horizonFromFloor = if (tall) navBar + 874.0 * 0.14 - 34.0 else null
        scope.withTransform({
            translate(0f, (oy * dn).toFloat())
            scale(dn, dn, Offset.Zero)
        }) {
            when (w.id) {
                "snow" -> snow(t, W, H, this)
                "space" -> space(t, W, H, this)
                "meadow" -> meadow(t, W, H, this)
                "beach" -> beach(t, W, H, this)
                "reef" -> reef(t, W, H, this)
                else -> classroom(w, W, H, this)
            }
        }
    }

    // MARK: shared

    private val white = Color.White

    /** Where the screen's bottom edge falls in scene coordinates: grounds (snow, sand,
     *  hills, sea) close their shapes here so they always reach the edge. */
    private var floorY = 0.0

    /** On a tall phone, how far above the screen's bottom edge the Space horizon sits. */
    private var horizonFromFloor: Double? = null

    /** SwiftUI's `.opacity(x)`: multiplies the colour's alpha (clamped, since
     *  Compose rejects out-of-range alpha). */
    private fun Color.op(o: Double): Color =
        copy(alpha = (alpha * o).toFloat().coerceIn(0f, 1f))

    private fun pt(x: Double, y: Double) = Offset(x.toFloat(), y.toFloat())

    private val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val emojiMetrics = Paint.FontMetrics()

    /** Draw an emoji centred on a point, with opacity and an optional turn about
     *  its centre (degrees, clockwise as in SwiftUI). */
    private fun emoji(
        d: DrawScope, glyph: String, x: Double, y: Double,
        size: Double, opacity: Double, rotation: Double = 0.0,
    ) {
        val c = d.drawContext.canvas.nativeCanvas
        emojiPaint.textSize = size.toFloat() * EMOJI_SCALE // canvas is already density-scaled; Noto draws a size up
        emojiPaint.alpha = (opacity.coerceIn(0.0, 1.0) * 255).roundToInt()
        emojiPaint.getFontMetrics(emojiMetrics)
        c.save()
        c.translate(x.toFloat(), y.toFloat())
        if (rotation != 0.0) c.rotate(rotation.toFloat())
        c.drawText(glyph, 0f, -(emojiMetrics.ascent + emojiMetrics.descent) / 2f, emojiPaint)
        c.restore()
    }

    private fun dot(d: DrawScope, x: Double, y: Double, r: Double, color: Color) {
        d.drawCircle(color, radius = r.toFloat(), center = pt(x, y))
    }

    /** A bright star with a four-point glint, for the few that should sparkle. */
    private fun starFlare(d: DrawScope, x: Double, y: Double, r: Double, color: Color) {
        dot(d, x, y, r, color)
        val p = Path()
        p.moveTo((x - r * 3.4).toFloat(), y.toFloat()); p.lineTo((x + r * 3.4).toFloat(), y.toFloat())
        p.moveTo(x.toFloat(), (y - r * 3.4).toFloat()); p.lineTo(x.toFloat(), (y + r * 3.4).toFloat())
        d.drawPath(p, color.op(0.7), style = Stroke(width = 0.8f))
    }

    /** Radial fill of a circle of `fillR`, fading colour -> clear over `gradR`.
     *  The clear end is the colour at zero alpha (not transparent black), which is
     *  how SwiftUI's premultiplied `.clear` stop looks; no grey fringe. */
    private fun radial(d: DrawScope, x: Double, y: Double, fillR: Double, gradR: Double, inner: Color) {
        val c = pt(x, y)
        d.drawCircle(
            brush = Brush.radialGradient(listOf(inner, inner.copy(alpha = 0f)), center = c, radius = gradR.toFloat()),
            radius = fillR.toFloat(), center = c,
        )
    }

    /** A soft radial glow: a sun, a nebula bloom, a moon halo. */
    private fun glow(d: DrawScope, x: Double, y: Double, radius: Double, color: Color, opacity: Double) {
        radial(d, x, y, radius, radius, color.op(opacity))
    }

    private fun vGradient(colors: List<Color>, x: Double, y0: Double, y1: Double) =
        Brush.linearGradient(colors, start = pt(x, y0), end = pt(x, y1))

    /** A rolling hill with a wavy top, filling to the bottom of the screen. Gives
     *  the daytime scenes a foreground and a horizon, the way snow has its hills. */
    private fun hill(
        d: DrawScope, W: Double, H: Double, baseFrac: Double,
        amp: Double, wavelength: Double, phase: Double, color: Color,
    ) {
        val y0 = H * baseFrac
        val p = Path()
        p.moveTo(0f, floorY.toFloat())
        p.lineTo(0f, y0.toFloat())
        var x = 0.0
        while (x <= W) {
            p.lineTo(x.toFloat(), (y0 + amp * sin((x / W) * wavelength + phase)).toFloat())
            x += 12
        }
        p.lineTo(W.toFloat(), floorY.toFloat()); p.close()
        d.drawPath(p, color)
    }

    // MARK: snow

    private class Band(val hex: Long, val frac: Double, val speed: Double, val phase: Double)
    private class Layer(
        val n: Int, val rMin: Double, val rMax: Double,
        val speed: Double, val sway: Double, val op: Double, val soft: Boolean,
    )

    private val snowBands = listOf(Band(0x5FE0C0, 0.16, 0.5, 0.0), Band(0x86D46B, 0.25, 0.35, 1.4))
    private val snowLayers = listOf(
        Layer(n = 46, rMin = 1.0, rMax = 2.0, speed = 14.0, sway = 10.0, op = 0.75, soft = false),
        Layer(n = 28, rMin = 2.0, rMax = 3.5, speed = 26.0, sway = 16.0, op = 0.95, soft = false),
        Layer(n = 11, rMin = 5.0, rMax = 9.0, speed = 46.0, sway = 26.0, op = 0.6, soft = true),
    )

    private fun snow(t: Double, W: Double, H: Double, d: DrawScope) {
        // Aurora ribbons, undulating high in the night.
        for (b in snowBands) {
            val cy = b.frac * H
            val amp = 26.0
            val thick = 64.0
            val band = Path()
            band.moveTo(0f, cy.toFloat())
            var x = 0.0
            while (x <= W) {
                band.lineTo(x.toFloat(), (cy + amp * sin((x / W) * 4 + t * b.speed + b.phase)).toFloat())
                x += 10
            }
            x = W
            while (x >= 0) {
                band.lineTo(x.toFloat(), (cy + thick + amp * sin((x / W) * 4 + t * b.speed + b.phase)).toFloat())
                x -= 10
            }
            band.close()
            val c = hex(b.hex)
            d.drawPath(band, vGradient(listOf(c.op(0.18), c.op(0.0)), W / 2, cy - amp, cy + thick + amp))
        }

        // The moon and its halo.
        val mx = W * 0.8
        val my = H * 0.12
        radial(d, mx, my, 90.0, 95.0, white.op(0.32))
        dot(d, mx, my, 27.0, white.op(0.95))

        // A scatter of faint stars across the upper sky.
        val sky = SeededRandom2(3uL)
        repeat(46) {
            val x = sky.next() * W
            val y = sky.next() * H * 0.62
            val ph = sky.next() * 6.28
            val sp = 1 + sky.next() * 2
            dot(d, x, y, 0.8 + sky.next() * 1.2, white.op(0.2 + 0.3 * (0.5 + 0.5 * sin(t * sp + ph))))
        }

        // Three parallax layers of falling snow, bright against the dark.
        var seed: ULong = 20uL
        for (layer in snowLayers) {
            val rng = SeededRandom2(seed); seed += 7uL
            repeat(layer.n) {
                val baseX = rng.next() * W
                val r = layer.rMin + rng.next() * (layer.rMax - layer.rMin)
                val phase = rng.next() * 6.28
                val sf = 0.4 + rng.next() * 0.8
                val y0 = rng.next() * (H + 40)
                val y = (y0 + t * layer.speed) % (H + 40) - 20
                val x = baseX + layer.sway * sin(t * sf + phase)
                if (layer.soft) {
                    val R = r * 2
                    radial(d, x, y, R, R, white.op(layer.op))
                } else {
                    dot(d, x, y, r, white.op(layer.op))
                }
            }
        }

        // A handful of crisp, tumbling flakes for character.
        val rng = SeededRandom2(99uL)
        repeat(8) {
            val baseX = rng.next() * W
            val sz = 12 + rng.next() * 10
            val phase = rng.next() * 6.28
            val y0 = rng.next() * (H + 40)
            val y = (y0 + t * 20) % (H + 40) - 20
            val x = baseX + 22 * sin(t * 0.5 + phase)
            emoji(d, "❄️", x, y, sz, 0.85, rotation = t * 30 + phase * 20)
        }

        // Moonlit snow on the ground, with a small winter landscape on it.
        val gy = H * 0.9
        val ground = Path()
        ground.moveTo(0f, floorY.toFloat())
        ground.lineTo(0f, gy.toFloat())
        ground.quadraticBezierTo((W * 0.5).toFloat(), (gy - 34).toFloat(), W.toFloat(), (gy - 12).toFloat())
        ground.lineTo(W.toFloat(), floorY.toFloat())
        ground.close()
        d.drawPath(ground, vGradient(listOf(white.op(0.9), hex(0xBFD6EE).op(0.75)), W / 2, gy - 30, H))
        val m = min(W, H)
        emoji(d, "🌲", W * 0.87, H * 0.86, m * 0.26, 0.92)
        emoji(d, "🌲", W * 0.72, H * 0.9, m * 0.17, 0.8)
        emoji(d, "⛄", W * 0.15, H * 0.87, m * 0.22, 0.95)
    }

    // MARK: space

    private class Bloom(val fx: Double, val fy: Double, val hex: Long, val scale: Double)

    private val nebula = listOf(
        Bloom(0.22, 0.34, 0x7A3CD0, 1.0),
        Bloom(0.82, 0.48, 0x3C6ABC, 1.2),
        Bloom(0.58, 0.20, 0xC23C8E, 0.8),
        Bloom(0.40, 0.60, 0x2E8C9E, 0.7),
    )
    private val starTints = listOf(Color.White, hex(0xBFD3FF), hex(0xFFE6C2))

    private fun space(t: Double, W: Double, H: Double, d: DrawScope) {
        val m = min(W, H)

        // Nebula: layered colour blooms with slow drift and breathing.
        for ((i, n) in nebula.withIndex()) {
            val pulse = 0.10 + 0.05 * sin(t * 0.3 + i)
            val cx = n.fx * W + 20 * sin(t * 0.05 + i)
            val cy = n.fy * H + 16 * cos(t * 0.04 + i)
            glow(d, cx, cy, m * 0.6 * n.scale, hex(n.hex), pulse)
        }

        // The Milky Way: a river of dense stars arcing lower-left to upper-right,
        // brightest along its spine. This is what turns a dot-field into a galaxy.
        val ax = -0.1 * W
        val ay = 0.92 * H
        val bx = 1.15 * W
        val by = 0.06 * H
        val dx = bx - ax
        val dy = by - ay
        val px = -dy / hypot(dx, dy)  // unit perpendicular
        val py = dx / hypot(dx, dy)
        val spread = m * 0.28
        val mw = SeededRandom2(71uL)
        repeat(240) {
            val along = mw.next()
            val g1 = mw.next()
            val g2 = mw.next()
            val g3 = mw.next()
            val perp = ((g1 + g2 + g3) / 3 - 0.5) * 2 * spread  // clustered near the spine
            val x = ax + dx * along + px * perp
            val y = ay + dy * along + py * perp
            val bright = max(0.0, 1 - abs(perp) / spread)
            val ph = g1 * 6.28
            val tw = 0.6 + 0.4 * sin(t * 1.5 + ph)
            dot(d, x, y, 0.5 + g2 * 1.2, white.op((0.06 + 0.5 * bright) * tw))
        }

        // Scattered stars across the whole sky, a few bright enough to flare.
        val rng = SeededRandom2(5uL)
        for (i in 0 until 90) {
            val x = rng.next() * W
            val y = (rng.next() * H + t * 2) % H
            val r = 0.5 + rng.next() * 1.8
            val ph = rng.next() * 6.28
            val sp = 1.0 + rng.next() * 2.5
            val tw = 0.3 + 0.5 * (0.5 + 0.5 * sin(t * sp + ph))
            val c = starTints[i % starTints.size].op(tw)
            if (r > 1.7 && i % 7 == 0) starFlare(d, x, y, r, c)
            else dot(d, x, y, r, c)
        }

        // Two shooting stars on different clocks, so the sky is never quite still.
        for ((k, period) in listOf(4.3, 6.7).withIndex()) {
            val cycle = floor(t / period)
            val p = t / period - cycle
            if (p >= 0.14) continue
            val r2 = SeededRandom2((cycle.toLong() * 97 + k).toULong() * 2654435761uL + 1uL)
            val sx = r2.next() * W * 0.7
            val sy = r2.next() * H * 0.35
            val prog = p / 0.14
            val hx = sx + prog * (W * 0.55)
            val hy = sy + prog * (H * 0.4)
            val line = Path()
            line.moveTo((hx - 110).toFloat(), (hy - 80).toFloat()); line.lineTo(hx.toFloat(), hy.toFloat())
            val fade = 1 - prog
            d.drawPath(
                line,
                Brush.linearGradient(
                    listOf(white.op(0.0), white.op(0.95 * fade)),
                    start = pt(hx - 110, hy - 80), end = pt(hx, hy),
                ),
                style = Stroke(width = 2f),
            )
            dot(d, hx, hy, 2.2, white.op(fade))
        }

        // A small distant moon, high and pale.
        val mox = W * 0.2
        val moy = H * 0.14
        glow(d, mox, moy, 46.0, white, 0.18)
        dot(d, mox, moy, 15.0, hex(0xE8ECF6).op(0.9))

        // The planet you're standing on: a great curved horizon across the bottom,
        // rimmed with a glowing atmosphere. The scene's foreground and its anchor.
        val horizonY = horizonFromFloor?.let { floorY - it } ?: (H * 0.86)
        val pr = W * 2.6
        val pc = pt(W * 0.5, horizonY + pr)
        glow(d, W * 0.5, horizonY, W * 0.7, hex(0x6FA8FF), 0.16)
        d.drawCircle(
            brush = vGradient(listOf(hex(0x1B2450), hex(0x090C1A)), W / 2, horizonY, horizonY + H * 0.14),
            radius = pr.toFloat(), center = pc,
        )
        d.drawCircle(hex(0x8FC0FF).op(0.55), radius = pr.toFloat(), center = pc, style = Stroke(width = 2.5f))

        // A planet, simply placed. It drifts a little but does not spin: an emoji
        // rotating in-plane can't turn about its own tilted axis, and read as wrong.
        emoji(d, "🪐", W * 0.8, H * 0.19 + 8 * sin(t * 0.4), m * 0.26, 0.95)
    }

    // MARK: meadow

    private val meadowFlowers = listOf("🌷", "🌼", "🌻", "🌷", "🌸", "🌼")

    private fun meadow(t: Double, W: Double, H: Double, d: DrawScope) {
        val m = min(W, H)
        val sunX = W * 0.84
        val sunY = H * 0.08

        // The sun and its god-rays, fanning down into the field.
        val rayColor = hex(0xFFF0A8).op(0.06)
        for (k in 0 until 6) {
            val baseAng = 1.95 + k * 0.17 + 0.03 * sin(t * 0.2 + k)
            val a1 = baseAng - 0.02
            val a2 = baseAng + 0.02
            val p = Path()
            p.moveTo(sunX.toFloat(), sunY.toFloat())
            p.lineTo((sunX + cos(a1) * H).toFloat(), (sunY + sin(a1) * H).toFloat())
            p.lineTo((sunX + cos(a2) * H).toFloat(), (sunY + sin(a2) * H).toFloat())
            p.close()
            d.drawPath(p, rayColor)
        }
        glow(d, sunX, sunY, m * 0.5, hex(0xFFE79A), 0.5)
        dot(d, sunX, sunY, m * 0.09, hex(0xFFE38A).op(0.9))

        // Clouds drifting, bright against the blue.
        val clouds = arrayOf(doubleArrayOf(0.20, 0.16, 0.24), doubleArrayOf(0.70, 0.10, 0.18), doubleArrayOf(0.45, 0.26, 0.14))
        for ((i, cl) in clouds.withIndex()) {
            val x = (cl[0] * W + t * (6 + i * 3)) % (W + 160) - 80
            emoji(d, "☁️", x, cl[1] * H, m * cl[2], 0.85)
        }

        // Pollen drifting up on the breeze.
        val pollen = hex(0xFCEFA0).op(0.6)
        val rng = SeededRandom2(33uL)
        repeat(30) {
            val bx = rng.next() * W
            val y0 = rng.next() * H
            val y = H - (y0 + t * 10) % H
            val ph = rng.next() * 6.28
            val x = bx + 18 * sin(t * 0.6 + ph)
            dot(d, x, y, 1 + rng.next() * 2, pollen)
        }

        // Blossom petals falling.
        val rp = SeededRandom2(77uL)
        repeat(12) {
            val bx = rp.next() * W
            val y0 = rp.next() * (H + 40)
            val y = (y0 + t * 24) % (H + 40) - 20
            val ph = rp.next() * 6.28
            val x = bx + 30 * sin(t * 0.7 + ph)
            emoji(d, "🌸", x, y, 14 + rp.next() * 8, 0.7, rotation = t * 40 + ph * 20)
        }

        // Rolling hills: the horizon and foreground, the way snow has its hills.
        hill(d, W, H, baseFrac = 0.78, amp = 20.0, wavelength = 3.0, phase = 0.6, color = hex(0x9FC97F))
        hill(d, W, H, baseFrac = 0.87, amp = 26.0, wavelength = 2.2, phase = 2.2, color = hex(0x6DAB50))

        // A tree and a run of flowers along the near hill.
        emoji(d, "🌳", W * 0.12, H * 0.80, m * 0.26, 0.95)
        for ((i, f) in meadowFlowers.withIndex()) {
            emoji(d, f, W * (0.30 + i * 0.12), H * (0.86 + 0.01 * (i % 2)), m * 0.085, 0.9)
        }

        // A butterfly and a bee over the field.
        emoji(
            d, "🦋", W * 0.5 + W * 0.34 * sin(t * 0.5), H * 0.42 + H * 0.16 * sin(t * 0.8 + 1),
            m * 0.1, 0.85, rotation = 10 * sin(t * 3),
        )
        emoji(
            d, "🐝", W * 0.4 + W * 0.30 * sin(t * 0.4 + 2), H * 0.58 + H * 0.12 * cos(t * 0.7),
            m * 0.07, 0.8, rotation = 6 * sin(t * 4),
        )
    }

    // MARK: beach

    private class Wave(val hex: Long, val op: Double, val amp: Double, val freq: Double, val phase: Double)

    private val beachWaves = listOf(
        Wave(0x8FD3E8, 0.50, 10.0, 0.9, 0.0),
        Wave(0x5FB6D6, 0.55, 14.0, 1.3, 1.0),
        Wave(0x3E93BE, 0.60, 9.0, 1.8, 2.0),
    )

    private fun beach(t: Double, W: Double, H: Double, d: DrawScope) {
        val m = min(W, H)

        // Sun with a slow, warm pulse.
        val pulse = 0.30 + 0.06 * sin(t * 0.8)
        radial(d, W * 0.82, H * 0.12, W * 0.4, W * 0.42, hex(0xFFD27A).op(pulse))
        emoji(d, "☀️", W * 0.82, H * 0.12, m * 0.2, 0.5)

        // Clouds.
        val clouds = arrayOf(doubleArrayOf(0.15, 0.14, 0.18), doubleArrayOf(0.60, 0.09, 0.14))
        for ((i, cl) in clouds.withIndex()) {
            val x = (cl[0] * W + t * (7 + i * 4)) % (W + 160) - 80
            emoji(d, "☁️", x, cl[1] * H, m * cl[2], 0.4)
        }

        // The sea: layered sine waves that roll along the bottom.
        val base = H * 0.80
        for ((idx, wv) in beachWaves.withIndex()) {
            val y0 = base + idx * H * 0.06
            val path = Path()
            path.moveTo(0f, floorY.toFloat())
            path.lineTo(0f, y0.toFloat())
            var x = 0.0
            while (x <= W) {
                val y = y0 + wv.amp * sin(wv.freq * (x / W) * 6.28 + t * 1.2 + wv.phase)
                path.lineTo(x.toFloat(), y.toFloat())
                x += 8
            }
            path.lineTo(W.toFloat(), floorY.toFloat()); path.close()
            d.drawPath(path, hex(wv.hex).op(wv.op))
        }

        // A sailboat crossing, riding the swell.
        val sbx = (t * 20) % (W + 120) - 60
        val sby = base - 6 + 5 * sin(t * 1.2)
        emoji(d, "⛵️", sbx, sby, m * 0.12, 0.85, rotation = 3 * sin(t * 1.2))

        // Glints on the water.
        val rng = SeededRandom2(61uL)
        repeat(24) {
            val x = rng.next() * W
            val y = base + rng.next() * (H * 0.2)
            val ph = rng.next() * 6.28
            val tw = max(0.0, sin(t * 3 + ph))
            dot(d, x, y, 1.2, white.op(0.5 * tw))
        }

        // A sandy island in the near corner: a mound whose crest rises right under
        // the palm, so the trunk plunges into sand rather than hanging in air. Sea
        // shows ABOVE it, which reads as distance.
        val crestX = W * 0.17
        val crestY = H * 0.89  // a low, half-height mound
        val edgeY = H * 0.94
        val toeX = W * 0.55
        fun islandY(x: Double): Double =
            if (x <= crestX) {
                val u = x / crestX  // edge -> crest
                edgeY + (crestY - edgeY) * (2 * u - u * u)
            } else {
                val u = (x - crestX) / (toeX - crestX)  // crest -> H
                crestY + (H - crestY) * (u * u)
            }
        val island = Path()
        island.moveTo(0f, floorY.toFloat())
        island.lineTo(0f, edgeY.toFloat())
        var ix = 0.0
        while (ix <= toeX) { island.lineTo(ix.toFloat(), islandY(ix).toFloat()); ix += 8 }
        island.lineTo(toeX.toFloat(), H.toFloat())
        island.lineTo(toeX.toFloat(), floorY.toFloat())
        island.close()
        d.drawPath(island, vGradient(listOf(hex(0xF2DEAC), hex(0xD8B877)), W * 0.2, crestY, H))
        // A pale line of foam where the sand meets the sea.
        val foam = Path()
        foam.moveTo(0f, edgeY.toFloat())
        ix = 0.0
        while (ix <= toeX) { foam.lineTo(ix.toFloat(), islandY(ix).toFloat()); ix += 8 }
        d.drawPath(foam, white.op(0.5), style = Stroke(width = 2f))

        // The palm, resting on the mound: its base just meets the sand line.
        emoji(d, "🌴", crestX, crestY - H * 0.03, m * 0.3, 0.95)
    }

    // MARK: reef

    private class Fish(val glyph: String, val yFrac: Double, val speed: Double, val phase: Double)

    private val reefFish = listOf(
        Fish("🐠", 0.30, 0.10, 0.0), Fish("🐟", 0.55, 0.07, 2.0),
        Fish("🐡", 0.70, 0.05, 4.0), Fish("🐠", 0.44, 0.08, 1.0),
    )
    private val seaweedX = listOf(0.08, 0.2, 0.9, 0.78)

    private fun reef(t: Double, W: Double, H: Double, d: DrawScope) {
        val m = min(W, H)

        // Sunlight shafts slanting down from the surface, swaying slowly.
        for (k in 0 until 5) {
            val baseX = W * (0.1 + 0.2 * k) + 24 * sin(t * 0.15 + k)
            val topW = m * 0.06
            val botW = m * 0.14
            val p = Path()
            p.moveTo((baseX - topW).toFloat(), 0f)
            p.lineTo((baseX + topW).toFloat(), 0f)
            p.lineTo((baseX + botW + 40).toFloat(), H.toFloat())
            p.lineTo((baseX - botW + 40).toFloat(), H.toFloat())
            p.close()
            d.drawPath(p, vGradient(listOf(white.op(0.10), white.op(0.0)), baseX, 0.0, H * 0.9))
        }

        // The sandy floor, with a soft crest.
        val fy = H * 0.9
        val floor = Path()
        floor.moveTo(0f, floorY.toFloat())
        floor.lineTo(0f, fy.toFloat())
        floor.quadraticBezierTo((W * 0.5).toFloat(), (fy - 40).toFloat(), W.toFloat(), (fy - 10).toFloat())
        floor.lineTo(W.toFloat(), floorY.toFloat())
        floor.close()
        d.drawPath(floor, vGradient(listOf(hex(0xE9D9A6), hex(0xCDB679)), W / 2, fy - 30, H))

        // Seaweed swaying up from the floor.
        val weed = hex(0x2E8B6E).op(0.8)
        for ((i, bx) in seaweedX.withIndex()) {
            val x = W * bx
            val blade = Path()
            blade.moveTo(x.toFloat(), H.toFloat())
            val hgt = m * (0.24 + 0.06 * (i % 2))
            for (n in 0..10) {  // stride(from: 0, through: 1, by: 0.1)
                val seg = n * 0.1
                val yy = H - seg * hgt
                val sway = 18 * sin(t * 0.8 + seg * 3 + i)
                blade.lineTo((x + sway * seg).toFloat(), yy.toFloat())
            }
            d.drawPath(blade, weed, style = Stroke(width = (m * 0.03).toFloat(), cap = StrokeCap.Round))
        }

        // Coral clumps on the floor.
        emoji(d, "🪸", W * 0.3, H * 0.9, m * 0.16, 0.95)
        emoji(d, "🪸", W * 0.62, H * 0.92, m * 0.12, 0.85)

        // Fish drifting across on their own clocks. The fish emoji all face LEFT, so
        // they swim right->left; going the other way reads as swimming backwards.
        for (f in reefFish) {
            val span = W + m * 0.5
            val x = (W + m * 0.25) - ((t * f.speed + f.phase) % 1) * span
            val y = H * f.yFrac + m * 0.05 * sin(t * 0.9 + f.phase)
            emoji(d, f.glyph, x, y, m * 0.11, 0.95)
        }

        // Bubbles rising and wobbling toward the surface.
        val bubble = white.op(0.35)
        val bubbleStroke = Stroke(width = 1f)
        val rng = SeededRandom2(42uL)
        repeat(26) {
            val bx = rng.next() * W
            val r = 2 + rng.next() * 5
            val ph = rng.next() * 6.28
            val sp = 24 + rng.next() * 30
            val y = H - (t * sp) % (H + 40)
            val x = bx + 10 * sin(t * 1.2 + ph)
            d.drawCircle(bubble, radius = r.toFloat(), center = pt(x, y), style = bubbleStroke)
        }
    }

    // MARK: classroom

    /** Deliberately still. A plain dotted rule and nothing else: being the calm
     *  baseline is what makes the earned worlds feel like a step up. */
    private fun classroom(w: World, W: Double, H: Double, d: DrawScope) {
        val tint = hex(w.accent).op(0.18)
        val step = 26.0
        var i = 0
        var y = step / 2
        while (y < H) {
            var x = if (i % 2 == 0) step / 2 else step
            while (x < W) {
                dot(d, x, y, 1.2, tint)
                x += step
            }
            y += step; i += 1
        }
    }
}

/** Same LCG as Swift's SeededRandom2 (UInt64 wrapping maths), so both apps lay
 *  out identical scenes. Returns [0, 1) in steps of 1/10000. */
class SeededRandom2(seed: ULong) {
    private var state: ULong = seed * 6364136223846793005uL + 1442695040888963407uL

    fun next(): Double {
        state = state * 6364136223846793005uL + 1442695040888963407uL
        return ((state shr 33) % 10_000uL).toDouble() / 10_000
    }
}
