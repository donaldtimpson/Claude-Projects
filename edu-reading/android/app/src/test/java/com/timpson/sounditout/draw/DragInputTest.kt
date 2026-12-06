package com.timpson.sounditout.draw

import androidx.compose.ui.geometry.Offset
import com.timpson.sounditout.core.Pt
import com.timpson.sounditout.core.SavedDrawing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Android touch plumbing (dragEvents' OneFingerDrag) that iOS's DragGesture gives for free. */
class DragInputTest {
    private class Log {
        val moves = mutableListOf<Pair<Offset, Float>>()
        val ends = mutableListOf<Pair<Offset, Float>>()
        val cancels = mutableListOf<Pair<Offset, Float>>()
        fun drag(start: Offset) = OneFingerDrag(start, { p, t -> moves.add(p to t) }, { p, t -> ends.add(p to t) },
            { p, t -> cancels.add(p to t) })
    }

    /** No touch slop: the down itself is a move, so a dot tap registers before any movement. */
    @Test fun theDownIsAMove() {
        val log = Log()
        val d = log.drag(Offset(10f, 20f))
        assertEquals(listOf(Offset(10f, 20f) to 0f), log.moves)
        d.event(emptyList(), Offset(10f, 20f), pressed = false)
        assertEquals(1, log.moves.size)
        assertEquals(listOf(Offset(10f, 20f) to 0f), log.ends)
        assertTrue(d.over)
    }

    /** Batched (historical) samples are all delivered, in order, before the current one. */
    @Test fun everySampleIsDelivered() {
        val log = Log()
        val d = log.drag(Offset(0f, 0f))
        d.event(listOf(Offset(3f, 4f), Offset(6f, 8f)), Offset(9f, 12f), pressed = true)
        assertEquals(listOf(Offset(0f, 0f), Offset(3f, 4f), Offset(6f, 8f), Offset(9f, 12f)), log.moves.map { it.first })
        assertEquals(listOf(0f, 5f, 10f, 15f), log.moves.map { it.second })
        // Samples batched into the lift still count as moves, then it ends where it lifted.
        d.event(listOf(Offset(12f, 16f)), Offset(12f, 16f), pressed = false)
        assertEquals(Offset(12f, 16f), log.moves.last().first)
        assertEquals(Offset(12f, 16f) to 20f, log.ends.single())
    }

    @Test fun aTouchTakenBackIsCancelledNotEnded() {
        val log = Log()
        val d = log.drag(Offset(0f, 0f))
        d.event(emptyList(), Offset(30f, 40f), pressed = true)
        d.event(emptyList(), Offset(30f, 40f), pressed = false, cancelled = true)
        assertTrue(log.ends.isEmpty())
        assertEquals(Offset(30f, 40f) to 50f, log.cancels.single())
        // Nothing after it is delivered.
        d.event(emptyList(), Offset(99f, 99f), pressed = true)
        d.lost()
        assertEquals(2, log.moves.size); assertEquals(1, log.cancels.size)
    }

    @Test fun aFingerLostFromTheStreamIsCancelled() {
        val log = Log()
        val d = log.drag(Offset(5f, 5f))
        d.lost()
        assertTrue(log.ends.isEmpty())
        assertEquals(1, log.cancels.size)
    }

    /**
     * A quick stroke: Android delivers one event per frame with the in-between samples
     * batched. The tracing only reaches 0.12 along the line per move (so a swipe can't
     * skip round a small circle); fed only the frame position, a flick along the fence rail
     * does not finish, fed every sample it does.
     */
    @Test fun aQuickStrokeFinishesWhenEverySampleIsFed() {
        fun run(useHistory: Boolean): String {
            val time = FakeTime()
            val m = GuidedDrawModel(DrawLibrary.find("fence")!!, chain = false, fx = RecordingFx(), schedule = time::schedule)
            m.begin()
            val side = 360f
            val line = m.strokes[m.order[0]][0].points
            val cum = arcLengths(line)
            /** The point a fraction `f` of the way along the guide. */
            fun at(f: Float): Offset {
                val d = f * cum.last()
                val k = (1 until line.size).firstOrNull { cum[it] >= d } ?: (line.size - 1)
                val t = if (cum[k] > cum[k - 1]) (d - cum[k - 1]) / (cum[k] - cum[k - 1]) else 1f
                val a = line[k - 1]; val b = line[k]
                return Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
            }
            val drag = OneFingerDrag(at(0f), { p, _ -> m.touchMove(Pt(p.x, p.y), side) }, { _, _ -> m.touchEnd() },
                { _, _ -> m.touchEnd() })
            // The whole rail (0.56 long) in three frames, eight samples batched into each.
            val frames = 3; val per = 8
            for (fr in 0 until frames) {
                val hist = (1 until per).map { k -> at((fr * per + k) / (frames * per).toFloat()) }
                drag.event(if (useHistory) hist else emptyList(), at((fr + 1) * per / (frames * per).toFloat()), pressed = true)
            }
            drag.event(emptyList(), at(1f), pressed = false)
            return m.stateLabel
        }
        assertEquals("trace 1", run(useHistory = true))
        assertEquals("trace 0", run(useHistory = false))
    }

    /** A cancelled colouring touch leaves nothing: no pour, no scribble, ready for the next. */
    @Test fun cancelledColouringLandsNothing() {
        val time = FakeTime()
        val fx = RecordingFx()
        val m = GuidedDrawModel(DrawLibrary.find("ball")!!, chain = false, fx = fx, schedule = time::schedule)
        m.begin("colour")
        val s = m.colourState
        val get = { m.drawing }; val set = { d: SavedDrawing -> m.drawing = d }
        for (k in 0..10) ColourTools.move(true, s, Pt(0.4f + k * 0.02f, 0.5f), k * 8f, get, set)
        ColourTools.cancel(s)
        assertTrue(m.drawing.lines.none { it.part == null })
        assertTrue(m.drawing.fills.isEmpty())
        assertTrue(s.history.isEmpty())
        assertTrue(s.scribble.isEmpty()); assertFalse(s.began)
        // The next touch is a fresh one: a tap pours.
        ColourTools.move(true, s, Pt(0.5f, 0.5f), 0f, get, set)
        ColourTools.end(true, s, Pt(0.5f, 0.5f), m.picture, get, set, fx)
        assertEquals(1, m.drawing.fills.size)
    }
}
