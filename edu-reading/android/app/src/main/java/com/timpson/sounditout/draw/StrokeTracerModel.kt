package com.timpson.sounditout.draw

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.timpson.sounditout.core.Main
import com.timpson.sounditout.core.Pt
import kotlin.math.max
import kotlin.math.min

// The judging half of Views/TraceView.swift's StrokeTracer, without the UI, so it can
// be tested on the JVM. Everything here is in VIEW pixels, as on iOS (points there).
//
// Writing, taught as FORMATION. Each letter is drawn stroke by stroke, in order,
// from a green start dot in the direction of its arrow. It stays forgiving: the band
// around each stroke is wide, the finger can lift and carry on from where it stopped,
// and wandering off simply doesn't advance — there is no wrong and no scolding.

/** Unit coordinates (the stroke language) to view coordinates for one item.
 *  `dp` is the density, so the Swift point constants keep their size. */
class TraceMapper(strokes: List<Strokes.Stroke>, ruled: Boolean, width: Float, height: Float, dp: Float) {
    val scale: Float
    val originX: Float
    val originY: Float
    val band: Float
    val ink: Float

    init {
        val xs = strokes.flatMap { s -> s.points.map { it.x } }
        val minX = xs.minOrNull() ?: 0f
        val maxX = xs.maxOrNull() ?: 1f
        if (ruled) {
            // Paper spans y 0…1.5 (descenders) with a margin; letters centred across.
            val s = min(height / 1.7f, (width - 60 * dp) / max(maxX - minX + 0.2f, 0.6f))
            scale = s
            originX = width / 2 - (minX + maxX) / 2 * s
            originY = height * 0.5f - 0.72f * s
        } else {
            val s = min(width, height) * 0.86f
            scale = s
            originX = (width - s) / 2
            originY = (height - s) / 2
        }
        val short = min(width, height)
        band = max(26 * dp, short * 0.085f)
        ink = max(10 * dp, short * 0.04f)
    }

    fun view(p: Pt) = Pt(originX + p.x * scale, originY + p.y * scale)
}

class StrokeTracerModel(
    val strokes: List<Strokes.Stroke>,
    var schedule: (Double, () -> Unit) -> Unit = { s, b -> Main.after(s, b) },
) {
    var onStroke: () -> Unit = {}
    var onDone: () -> Unit = {}

    var strokeIndex by mutableIntStateOf(0)
    var progress by mutableIntStateOf(0)            // points of the current stroke traced
    var live by mutableStateOf(listOf<Pt>())        // the finger, in view space
    var started = false                             // this touch began at the right place
    var done by mutableStateOf(false)
    /** The pen-tip demo: which stroke, and how far along it (0–1). */
    var demo by mutableStateOf<Pair<Int, Float>?>(null)
    var nudge by mutableStateOf(false)
    private var idleToken = 0
    private var disposed = false

    private fun later(s: Double, b: () -> Unit) = schedule(s) { if (!disposed) b() }

    fun touchMove(loc: Pt, m: TraceMapper) {
        if (done || strokeIndex >= strokes.size) return
        if (demo != null) stopDemo()
        armIdle()
        val s = strokes[strokeIndex]
        val target = m.view(s.points[min(progress, s.points.size - 1)])
        if (live.isEmpty()) {
            // A touch counts only if it starts on the green dot (or where the
            // finger last left off). Anywhere else, the dot pulses: start here.
            started = dist(loc, target) < m.band * 2.4f
            if (!started) pulse()
        }
        live = live + loc
        if (!started) return
        if (s.isDot) { completeStroke(); return }
        // Advance along the stroke only, never back: the nearest of the next
        // few points within the band. Off the band, nothing happens.
        var j: Int? = null
        for (k in progress + 1 until min(progress + 14, s.points.size)) {
            if (dist(loc, m.view(s.points[k])) < m.band) j = k
        }
        if (j != null) progress = j
        if (progress >= s.points.size - 2) completeStroke()
    }

    fun touchEnd() { live = emptyList(); started = false }

    private fun completeStroke() {
        started = false
        live = emptyList()
        progress = 0
        strokeIndex += 1
        onStroke()
        if (strokeIndex >= strokes.size) {
            done = true
            onDone()
        }
    }

    private fun pulse() {
        nudge = true
        later(0.3) { nudge = false }
    }

    // MARK: demo

    /** A pen tip runs through every stroke in order — watch, then do. */
    fun runDemo() {
        stopDemo()
        if (done || strokeIndex >= strokes.size) return
        demo = strokeIndex to 0f
    }

    /** One 1/60 s tick of the demo timer. */
    fun tickDemo() {
        val d = demo ?: return
        val pts = strokes[d.first].points
        val len = arcLengths(pts).last()
        // About a second and a half per stroke: slow enough to follow with the eye.
        val dt = if (strokes[d.first].isDot) 0.04f else (1.0 / (60 * max(1.0, len * 1.7))).toFloat()
        var t = d.second + dt
        var s = d.first
        if (t >= 1) { s += 1; t = 0f }
        if (s >= strokes.size) { stopDemo(); armIdle(); return }
        demo = s to t
    }

    fun stopDemo() { demo = null }

    /** A pause of five seconds shows the way again. */
    private fun armIdle() {
        idleToken += 1
        val token = idleToken
        later(5.0) { if (token == idleToken && !done && live.isEmpty()) runDemo() }
    }

    fun dispose() { disposed = true; idleToken += 1; demo = null }
}
