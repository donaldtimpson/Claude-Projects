package com.timpson.sounditout.draw

import com.timpson.sounditout.core.Pt
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Virtual time for the studio's timers, and DrawClock pointed at it. */
class FakeTime {
    var t = 1_000.0
    private val queue = mutableListOf<Pair<Double, () -> Unit>>()
    init { DrawClock.now = { t } }
    fun schedule(s: Double, b: () -> Unit) { queue.add(t + s to b) }
    fun advance(dt: Double) {
        val end = t + dt
        while (true) {
            val next = queue.filter { it.first <= end }.minByOrNull { it.first } ?: break
            queue.remove(next)
            t = next.first
            next.second()
        }
        t = end
    }
}

class RecordingFx : DrawFx {
    val said = mutableListOf<String>()
    var chimes = 0
    override fun say(text: String) { said.add(text) }
    override fun chime() { chimes += 1 }
}

/** A finger on the guided canvas (unit space, a 360dp canvas like a phone's). */
class Finger(val m: GuidedDrawModel, val time: FakeTime, val sideDp: Float = 360f) {
    /** One touch: down at the first point, moving through the rest about every 0.012, then up. */
    fun drag(vararg pts: Pair<Double, Double>) = drag(pts.map { Pt(it.first.toFloat(), it.second.toFloat()) })

    fun drag(pts: List<Pt>) {
        m.touchMove(pts[0], sideDp); time.advance(0.016)
        for (k in 1 until pts.size) {
            val a = pts[k - 1]; val b = pts[k]
            val n = ceil(hypot(b.x - a.x, b.y - a.y) / 0.012f).toInt().coerceAtLeast(1)
            for (i in 1..n) {
                val f = i.toFloat() / n
                m.touchMove(Pt(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f), sideDp)
                time.advance(0.016)
            }
        }
        m.touchEnd(); time.advance(0.05)
    }

    fun tap(x: Double, y: Double) = drag(listOf(Pt(x.toFloat(), y.toFloat())))

    /** A circle as short chained drags (the finger may lift and carry on), as the iOS UI test does. */
    fun chainedCircle(cx: Double, cy: Double, r: Double, fromDeg: Double, stepDeg: Double, steps: Int = 18,
                      overshootTo: Pair<Double, Double>? = null) {
        var a = fromDeg
        for (k in 0 until steps) {
            val b = a + stepDeg
            val p = cx + r * cos(a * PI / 180) to cy + r * sin(a * PI / 180)
            val q = cx + r * cos(b * PI / 180) to cy + r * sin(b * PI / 180)
            drag(p, if (k == steps - 1 && overshootTo != null) overshootTo else q)
            a = b
        }
    }
}
