package com.timpson.sounditout.draw

import com.timpson.sounditout.core.Pt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StrokeTracerTest {
    private val time = FakeTime()
    private val dp = 2.625f
    private val w = 376 * dp
    private val h = 520 * dp

    private fun tracer(glyph: String): Pair<StrokeTracerModel, TraceMapper> {
        val s = Strokes.strokes(glyph)!!
        return StrokeTracerModel(s, time::schedule) to TraceMapper(s, true, w, h, dp)
    }

    private fun StrokeTracerModel.trace(map: TraceMapper, unit: List<Pt>, offset: Float = 0f) {
        for (p in unit) { touchMove(map.view(p).let { Pt(it.x + offset, it.y) }, map); time.advance(0.016) }
        touchEnd()
    }

    @Test fun tracingAnLFinishes() {
        val (m, map) = tracer("l")
        var done = false
        m.onDone = { done = true }
        m.trace(map, m.strokes[0].points)
        assertTrue(done)
    }

    @Test fun startTolerance() {
        val (m, map) = tracer("l")
        val start = map.view(m.strokes[0].points[0])
        // Just inside 2.4 bands from the dot counts; just outside doesn't.
        m.touchMove(Pt(start.x + map.band * 2.3f, start.y), map)
        assertTrue(m.started); m.touchEnd()
        m.touchMove(Pt(start.x + map.band * 2.5f, start.y), map)
        assertFalse(m.started)
        assertTrue("the dot pulses", m.nudge)
        m.touchEnd()
    }

    @Test fun backwardsDoesNotCount() {
        val (m, map) = tracer("l")
        m.trace(map, m.strokes[0].points.reversed())
        assertEquals(0, m.strokeIndex)
        assertFalse(m.done)
    }

    @Test fun liftAndCarryOnFromWhereItStopped() {
        val (m, map) = tracer("l")
        val pts = m.strokes[0].points
        m.trace(map, pts.take(pts.size / 2))
        val p = m.progress
        assertTrue(p > 10)
        m.trace(map, pts.drop(pts.size / 2 - 1))
        assertTrue(m.done)
    }

    @Test fun iIsALineThenADot() {
        val (m, map) = tracer("i")
        var strokes = 0
        m.onStroke = { strokes += 1 }
        m.trace(map, m.strokes[0].points)
        assertEquals(1, m.strokeIndex)
        m.trace(map, m.strokes[1].points)
        assertTrue(m.done); assertEquals(2, strokes)
    }

    @Test fun demoRunsThroughEveryStrokeThenIdles() {
        val (m, _) = tracer("t")
        m.runDemo()
        var ticks = 0
        while (m.demo != null && ticks < 10_000) { m.tickDemo(); ticks++ }
        assertTrue(ticks in 60..400)
        time.advance(5.1)
        assertTrue("five quiet seconds show the way again", m.demo != null)
    }
}
