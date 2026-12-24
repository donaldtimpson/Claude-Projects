package com.timpson.sounditout.draw

import android.graphics.Paint
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawTransform
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import com.timpson.sounditout.core.Pt
import com.timpson.sounditout.core.SavedDrawing
import com.timpson.sounditout.ui.theme.Theme
import com.timpson.sounditout.ui.theme.hex
import com.timpson.sounditout.ui.theme.mixed
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

// Port of DrawStudio.swift's DrawArt (and DrawLibrary.example).
//
// What v1 got wrong, and what this does instead:
//  • Ink only appeared on the path; anywhere else the finger left nothing, which
//    reads as "broken" to a three-year-old. Here the finger ALWAYS leaves crayon.
//  • The finished picture was covered by an emoji. Here the child's own wobbly
//    line IS the picture, and it is the thing that moves.

object DrawArtStyle {
    const val inkWidth: Float = 0.034f
    val paleInk = hex(0xA9B4BF)
}

/** The finished example: ideal lines in each part's ink, closed parts in their
 *  colour, stickers in place. Shown small, as the goal, and on the hub. */
fun DrawLibrary.example(p: DrawPicture): SavedDrawing {
    val strokes = p.strokes
    val fills = LinkedHashMap<Int, Long>()
    val lines = ArrayList<SavedDrawing.Line>()
    for (i in p.parts.indices) {
        val part = p.parts[i]
        if (part.kind == DrawPart.Kind.GIVEN) continue
        val f = part.fill
        if (f != null && part.closed) fills[i] = f
        lines.add(SavedDrawing.Line(colour = part.ink ?: Crayon.ink, width = DrawArtStyle.inkWidth,
            points = strokes[i].firstOrNull()?.points ?: emptyList(), part = i))
    }
    val stickers = p.stickers.mapNotNull { s -> s.at?.let { SavedDrawing.Placed(s.emoji, it, s.size) } }
    return SavedDrawing(picture = p.name, lines = lines, fills = fills, stickers = stickers)
}

/** Reduce Motion: the system "Remove animations" setting. */
@Composable
internal fun reduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * Draws a SavedDrawing (and its picture's given parts and colour regions) into a
 * square. `alive` runs the picture's motion, wiggles and particles.
 *
 * @param guides faint guides for parts still to draw (the tracing view uses this).
 * @param current the part being traced right now, drawn as a dotted line over its guide.
 * @param pour a fill that has just been poured: it spreads out from the finger.
 * @param scenery paint the picture's scene (sky and ground) behind it — finished pictures only.
 */
@Composable
fun DrawArt(
    drawing: SavedDrawing,
    modifier: Modifier = Modifier,
    alive: Boolean = false,
    scenery: Boolean = false,
    guides: List<Int> = emptyList(),
    current: Int? = null,
    liveInk: List<List<Pt>> = emptyList(),
    liveColour: Long = Crayon.ink,
    liveFaint: List<Pt> = emptyList(),
    pour: Pour? = null,
) {
    // Reduce Motion: the finished picture holds still (no bobbing, no falling snow).
    val moving = alive && !reduceMotion()
    val pouring = pour?.let { DrawClock.now() - it.start < 0.6 } ?: false
    val frozen = DrawArtDebug.frozenT
    val time by produceState(DrawClock.now(), moving, pouring, pour) {
        if ((!moving || frozen != null) && !pouring) return@produceState
        while (true) {
            withFrameNanos { }
            val n = DrawClock.now()
            // ~30fps: skip every other 60Hz frame (a little slack for jitter).
            if (n - value >= 1.0 / 30.0 - 0.004) value = n
            if (!moving && (pour == null || n - pour.start >= 0.6)) { value = n; break }
        }
    }
    val picture = remember(drawing.picture) { drawing.picture?.let { DrawLibrary.find(it) } }
    Canvas(modifier.aspectRatio(1f)) {
        renderDrawing(this, drawing, picture, moving, scenery, guides, current, liveInk, liveColour, liveFaint, pour,
            if (moving && frozen != null) frozen else time)
    }
}

/** DEBUG `--es drawtime <t>` (iOS `-drawtime t`): every living picture holds still at
 *  that moment, so both apps can be photographed with the fish in the same place. */
object DrawArtDebug {
    @Volatile var frozenT: Double? = null
}

private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
private val glyphMetrics = Paint.FontMetrics()

/** SwiftUI `ctx.draw(Text(s).font(.system(size:)), at:)`: a glyph centred on a point. */
internal fun DrawScope.glyph(s: String, size: Float, at: Offset, opacity: Float = 1f) {
    if (opacity <= 0f) return
    val c = drawContext.canvas.nativeCanvas
    glyphPaint.textSize = size * com.timpson.sounditout.ui.theme.EMOJI_SCALE  // Noto draws a size up
    glyphPaint.alpha = (opacity.coerceIn(0f, 1f) * 255).toInt()
    glyphPaint.getFontMetrics(glyphMetrics)
    c.drawText(s, at.x, at.y - (glyphMetrics.ascent + glyphMetrics.descent) / 2f, glyphPaint)
}

internal fun renderDrawing(
    scope: DrawScope, drawing: SavedDrawing, picture: DrawPicture?, alive: Boolean, scenery: Boolean,
    guides: List<Int>, current: Int?, liveInk: List<List<Pt>>, liveColour: Long, liveFaint: List<Pt>,
    pour: Pour?, t: Double,
) = with(scope) {
    val side = min(size.width, size.height)
    val ox = (size.width - side) / 2
    val oy = (size.height - side) / 2
    val dp = density
    fun v(p: Pt) = Offset(ox + p.x * side, oy + p.y * side)
    fun path(pts: List<Pt>, closed: Boolean = false): Path {
        val p = Path()
        val f = pts.firstOrNull() ?: return p
        p.moveTo(v(f).x, v(f).y)
        for (k in 1 until pts.size) { val q = v(pts[k]); p.lineTo(q.x, q.y) }
        if (closed) p.close()
        return p
    }
    val strokes = picture?.strokes(drawing.choices ?: emptyMap()) ?: emptyList()

    if (scenery && picture != null) {
        val look = picture.scene
        val box = Rect(ox, oy, ox + side, oy + side)
        val clip = Path().apply { addRoundRect(RoundRect(box, CornerRadius(side * 0.04f))) }
        clipPath(clip) {
            drawRect(Brush.verticalGradient(listOf(hex(look.top), hex(look.bottom)), startY = box.top, endY = box.bottom),
                topLeft = box.topLeft, size = box.size)
            look.ground?.let { g ->
                val gy = box.bottom - side * look.groundHeight
                val hill = Path().apply {
                    moveTo(box.left, gy + side * 0.02f)
                    quadraticTo(box.center.x, gy - side * 0.05f, box.right, gy)
                    lineTo(box.right, box.bottom); lineTo(box.left, box.bottom)
                    close()
                }
                drawPath(hill, hex(g))
            }
        }
    }

    val center = Offset(size.width / 2, size.height / 2)
    withTransform({
        // A blank-page drawing has no motion of its own; it gently bobs.
        if (alive) motion(picture?.motion ?: DrawMotion.BOB, t, side, center)
    }) {
        /** Fill a closed part — spreading from the finger if it was just poured. */
        fun fillPart(i: Int, colour: Long, own: List<SavedDrawing.Line>) {
            // Colour fills the shape the CHILD drew (wobbles and all), so it
            // neither spills past their line nor leaves white gaps inside it.
            val mine = own.flatMap { it.points }
            val shape = path(if (mine.size >= 12) mine else (strokes[i].firstOrNull()?.points ?: emptyList()), closed = true)
            val c = hex(colour).copy(alpha = 0.92f)
            if (pour != null && pour.part == i) {
                val e = min((t - pour.start) / 0.45, 1.0).coerceAtLeast(0.0)
                if (e < 1) {
                    val r = (side * 1.3 * (e * (2 - e))).toFloat()
                    val q = v(pour.at)
                    clipPath(Path().apply { addOval(Rect(q, r)) }) { drawPath(shape, c) }
                    return
                }
            }
            drawPath(shape, c)
        }

        // 2. Guides for the parts still to draw: wide and faint — where the ink goes.
        for (i in guides) {
            if (i >= strokes.size) continue
            val area = picture?.parts?.get(i)?.area
            if (area != null) {
                val tl = Offset(ox + area.minX * side, oy + area.minY * side)
                val sz = Size(area.width * side, area.height * side)
                drawRoundRect(
                    (if (i == current) Theme.go else DrawArtStyle.paleInk).copy(alpha = if (i == current) 0.8f else 0.4f),
                    topLeft = tl, size = sz, cornerRadius = CornerRadius(side * 0.03f),
                    style = Stroke(2.5f * dp, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f * dp, 6f * dp))),
                )
                if (i == current) glyph("✨", side * 0.06f, Offset(tl.x + sz.width / 2, tl.y + sz.height / 2))
                continue
            }
            val pts = strokes[i].firstOrNull()?.points ?: emptyList()
            if (strokes[i].firstOrNull()?.isDot == true && pts.isNotEmpty()) {
                drawCircle(DrawArtStyle.paleInk.copy(alpha = 0.45f), radius = side * 0.03f, center = v(pts[0]))
            } else {
                drawPath(path(pts), DrawArtStyle.paleInk.copy(alpha = if (i == current) 0.4f else 0.2f),
                    style = Stroke(side * (if (i == current) 0.075f else 0.05f), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        if (current != null && current < strokes.size && strokes[current].firstOrNull()?.isDot == false &&
            picture?.parts?.get(current)?.area == null) {
            drawPath(path(strokes[current].firstOrNull()?.points ?: emptyList()), Theme.go.copy(alpha = 0.7f),
                style = Stroke(2.5f * dp, cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f * dp, 9f * dp))))
        }

        // 3. Scribbles drawn outside every shape sit underneath it all.
        val partCount = picture?.parts?.size ?: 0
        for (line in drawing.lines) if (line.part == null && line.inside == null) crayon(line, side, ::v)
        // Then each part in drawing order — its fill, the scribbles inside it,
        // its outline — so a later part (the frog's eyes) sits cleanly over an
        // earlier one (his body). A wiggling part moves as one piece.
        for (i in 0 until partCount) {
            val part = picture!!.parts[i]
            val w = part.wiggle
            withTransform({
                if (alive && w != null) {
                    val a = v(w.anchor)
                    if (w.degrees == 0.0) {
                        // A flap: squash towards the anchor and back (wings).
                        scale((0.55 + 0.45 * abs(cos(t * w.speed))).toFloat(), 1f, a)
                    } else {
                        rotate((w.degrees * sin(t * w.speed)).toFloat(), a)
                    }
                }
            }) {
                val own = drawing.lines.filter { it.part == i }
                if (part.kind == DrawPart.Kind.GIVEN) {
                    val pts = strokes[i].firstOrNull()?.points ?: emptyList()
                    val f = drawing.fills[i] ?: part.fill
                    if (part.closed && f != null) {
                        if (drawing.fills[i] != null) fillPart(i, f, emptyList())
                        else drawPath(path(pts, closed = true), hex(f))
                    }
                    drawPath(path(pts, closed = part.closed), part.ink?.let { hex(it) } ?: DrawArtStyle.paleInk,
                        style = Stroke(side * 0.022f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                } else {
                    val f = drawing.fills[i]
                    if (f != null && i < strokes.size) fillPart(i, f, own)
                }
                for (line in drawing.lines) if (line.part == null && line.inside == i) crayon(line, side, ::v)
                for (line in own) crayon(line, side, ::v)
            }
        }

        // 4. The finger, right now: crayon where it counts, faint where it wanders.
        if (liveFaint.size > 1) {
            drawPath(path(liveFaint), hex(liveColour).copy(alpha = 0.25f),
                style = Stroke(side * DrawArtStyle.inkWidth * 0.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        for (seg in liveInk) if (seg.size > 1) {
            crayon(SavedDrawing.Line(colour = liveColour, width = DrawArtStyle.inkWidth, points = seg), side, ::v)
        }

        // 5. Stickers.
        for (s in drawing.stickers) {
            val fs = s.size * side
            val k = abs(s.emoji.hashCode() % 7).toDouble()
            val dy = if (alive) (sin(t * 2 + k) * side * 0.006).toFloat() else 0f
            glyph(s.emoji, fs, v(s.at).let { Offset(it.x, it.y + dy) })
        }
    }

    // 6. Particles (not moved by the picture's own motion).
    // Kept inside the picture, as SwiftUI's Canvas keeps them: a Compose Canvas
    // draws past its edge, and rain fell across the card's white frame.
    if (alive && picture != null) clipRect(ox, oy, ox + side, oy + side) { particles(picture.particles, t, side, ox, oy) }
}

/** A waxy crayon line: the colour, a slightly darker edge, a light sheen. */
internal fun DrawScope.crayon(l: SavedDrawing.Line, side: Float, v: (Pt) -> Offset) {
    val w = l.width * side
    val c = hex(l.colour)
    if (l.points.size == 1) {
        drawCircle(c, radius = w * 0.75f, center = v(l.points[0]))
        return
    }
    if (l.points.isEmpty()) return
    val dp = density
    val p = Path()
    v(l.points[0]).let { p.moveTo(it.x, it.y) }
    for (k in 1 until l.points.size) v(l.points[k]).let { p.lineTo(it.x, it.y) }
    drawPath(p, c.mixed(Color.Black, 0.12), style = Stroke(w * 1.08f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(p, c, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
    // Wax grain: broken light flecks along the stroke, like a crayon on paper.
    drawPath(p, Color.White.copy(alpha = 0.16f), style = Stroke(w * 0.55f, cap = StrokeCap.Butt, join = StrokeJoin.Round,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.5f * dp, 3.5f * dp))))
    translate(w * 0.18f, w * 0.12f) {
        drawPath(p, Color.White.copy(alpha = 0.1f), style = Stroke(w * 0.25f, cap = StrokeCap.Butt, join = StrokeJoin.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.8f * dp, 5f * dp))))
    }
}

internal fun DrawTransform.motion(m: DrawMotion, t: Double, side: Float, center: Offset) {
    fun rotateAbout(deg: Double, p: Offset) = rotate(deg.toFloat(), p)
    when (m) {
        DrawMotion.BOB -> translate(0f, (sin(t * 2.2) * side * 0.02).toFloat())
        DrawMotion.BOUNCE -> translate(0f, (-abs(sin(t * 3.2)) * side * 0.12 + side * 0.04).toFloat())
        DrawMotion.FLOAT -> {
            translate((sin(t * 0.9) * side * 0.03).toFloat(), (sin(t * 1.4) * side * 0.03).toFloat())
            rotateAbout(sin(t * 1.1) * 4, center)
        }
        DrawMotion.SWAY -> rotateAbout(sin(t * 1.6) * 4, Offset(center.x, center.y + side * 0.45f))
        DrawMotion.DRIVE -> translate((sin(t * 1.2) * side * 0.08).toFloat(), (abs(sin(t * 9)) * -side * 0.006).toFloat())
        DrawMotion.SWIM -> translate((sin(t * 1.3) * side * 0.08).toFloat(), (sin(t * 2.6) * side * 0.015).toFloat())
        DrawMotion.ROCK -> rotateAbout(sin(t * 2.0) * 5, Offset(center.x, center.y + side * 0.3f))
        DrawMotion.PULSE -> {
            val s = (1 + 0.04 * sin(t * 3)).toFloat()
            scale(s, s, center)
        }
        DrawMotion.CRAWL -> translate((sin(t * 0.6) * -side * 0.06).toFloat(), 0f)
        // A rumble, rising and settling smoothly — never a snap back.
        DrawMotion.LAUNCH -> translate((sin(t * 40) * side * 0.004).toFloat(), (-(0.5 - 0.5 * cos(t * 1.1)) * side * 0.07).toFloat())
        DrawMotion.STILL -> {}
    }
}

internal fun DrawScope.particles(kind: DrawParticles, t: Double, side: Float, ox: Float, oy: Float) {
    fun v(x: Double, y: Double) = Offset(ox + x.toFloat() * side, oy + y.toFloat() * side)
    fun seeded(i: Int): Double { val x = sin(i * 12.9898) * 43758.5453; return x - floor(x) }
    fun rem1(x: Double): Double = x % 1.0   // truncatingRemainder(dividingBy: 1)
    when (kind) {
        DrawParticles.None -> {}
        DrawParticles.Rain -> for (i in 0 until 14) {
            val x = 0.08 + seeded(i) * 0.84; val speed = 0.5 + seeded(i + 40) * 0.3
            val y = rem1(t * speed + seeded(i + 80)) * 0.5 + 0.48
            drawLine(hex(0x3B8ED0).copy(alpha = 0.55f), v(x, y), v(x - 0.01, y + 0.05), strokeWidth = 3f * density, cap = StrokeCap.Round)
        }
        DrawParticles.Snow -> for (i in 0 until 22) {
            val x = seeded(i) + sin(t * 0.8 + i) * 0.03
            val y = rem1(t * (0.06 + seeded(i + 9) * 0.05) + seeded(i + 30))
            val r = side * (0.008 + seeded(i + 60) * 0.008).toFloat()
            drawCircle(hex(0x9FC6E8).copy(alpha = 0.85f), r, v(rem1(x), y))
        }
        DrawParticles.Bubbles -> for (i in 0 until 9) {
            val y = 1 - rem1(t * (0.08 + seeded(i) * 0.06) + seeded(i + 20))
            val x = 0.1 + seeded(i + 40) * 0.8 + sin(t * 2 + i) * 0.02
            val r = side * (0.015 + seeded(i + 70) * 0.02).toFloat()
            drawCircle(hex(0x3B8ED0).copy(alpha = 0.45f), r, v(x, y), style = Stroke(2f * density))
        }
        DrawParticles.Sparkles, DrawParticles.Stars -> for (i in 0 until 10) {
            val phase = rem1(t * 0.7 + seeded(i))
            val a = sin(phase * Math.PI)
            glyph(if (kind == DrawParticles.Stars) "⭐️" else "✨", side * 0.05f * (0.6 + a * 0.5).toFloat(),
                v(0.06 + seeded(i + 5) * 0.88, 0.06 + seeded(i + 15) * 0.88), a.toFloat())
        }
        DrawParticles.Hearts -> for (i in 0 until 6) {
            val f = rem1(t * 0.18 + seeded(i))
            glyph("❤️", side * 0.05f, v(0.15 + seeded(i + 3) * 0.7 + sin(t + i) * 0.03, 0.95 - f * 0.9), (1 - f).toFloat())
        }
        DrawParticles.Leaves -> for (i in 0 until 6) {
            val f = rem1(t * 0.12 + seeded(i))
            val p = v(0.1 + seeded(i + 7) * 0.8 + sin(t * 1.5 + i) * 0.05, f)
            withTransform({ rotate((sin(t * 2 + i) * 40).toFloat(), p) }) {
                glyph("🍃", side * 0.05f, p, sin(f * Math.PI).toFloat())
            }
        }
        is DrawParticles.Smoke -> for (i in 0 until 5) {
            val f = rem1(t * 0.25 + i / 5.0)
            val r = side * (0.02 + f * 0.05).toFloat()
            val p = v(kind.from.x + f * 0.08 + sin(t + i) * 0.015, kind.from.y - f * 0.22)
            drawCircle(hex(0xB8C2CC).copy(alpha = (0.6 * (1 - f)).toFloat()), r, p)
        }
    }
}
