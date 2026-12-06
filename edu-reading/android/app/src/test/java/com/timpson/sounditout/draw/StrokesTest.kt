package com.timpson.sounditout.draw

import com.timpson.sounditout.core.Pt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

class StrokesTest {
    private fun near(a: Pt, x: Double, y: Double, tol: Double = 1e-4) =
        abs(a.x - x) < tol && abs(a.y - y) < tol

    @Test fun lineIsEvenlySpaced() {
        val s = Strokes.parse("M 0 0 L 1 0").single()
        assertFalse(s.isDot)
        assertEquals(51, s.points.size)            // ceil(1 / 0.02) = 50 steps, plus the start
        assertTrue(near(s.points.first(), 0.0, 0.0)); assertTrue(near(s.points.last(), 1.0, 0.0))
        for (k in 1 until s.points.size) assertTrue(hypot(s.points[k].x - s.points[k - 1].x, 0f) <= 0.0201f)
    }

    @Test fun strokesSplitOnBar() {
        val s = Strokes.parse("M 0 0 L 0 1 | M .5 0 L .5 1 | D .1 .3")
        assertEquals(3, s.size)
        assertTrue(s[2].isDot)
        assertEquals(1, s[2].points.size)
        assertTrue(near(s[2].points[0], 0.1, 0.3))
    }

    /** Angles: 0 = right, 90 = DOWN; decreasing = anticlockwise on screen (y down). */
    @Test fun arcDirection() {
        val s = Strokes.parse("A .5 .5 .5 0 -90").single()
        assertTrue(near(s.points.first(), 1.0, 0.5))
        assertTrue(near(s.points.last(), 0.5, 0.0))    // went UP, i.e. anticlockwise
        val cw = Strokes.parse("A .5 .5 .5 0 90").single()
        assertTrue(near(cw.points.last(), 0.5, 1.0))   // went DOWN, clockwise
        // ~0.02 apart: |sweep| * r / 0.02 = (π/2 * .5) / .02 → 40 segments.
        assertEquals(41, s.points.size)
    }

    @Test fun arcAfterAPointJoinsWithALine() {
        val s = Strokes.parse("M 0 .75 L .5 .75 A .25 .75 .25 0 -310").single()
        // The arc starts exactly where the line ended, so no extra joining segment.
        for (k in 1 until s.points.size) {
            assertTrue(hypot(s.points[k].x - s.points[k - 1].x, s.points[k].y - s.points[k - 1].y) < 0.03f)
        }
    }

    @Test fun ellipseWaveSpiral() {
        val e = Strokes.parse("E .5 .5 .4 .2 0 360").single()
        assertTrue(e.points.all { abs(it.y - 0.5f) <= 0.2001f })
        val w = Strokes.parse("W .1 .5 .9 .05 2").single()
        assertTrue(near(w.points.first(), 0.1, 0.5)); assertTrue(near(w.points.last(), 0.9, 0.5, 1e-3))
        assertTrue(w.points.minOf { it.y } < 0.46f)
        val sp = Strokes.parse("S .5 .5 .2 1").single()
        assertTrue(near(sp.points.first(), 0.5, 0.3))   // starts at the top
        val end = sp.points.last()
        assertTrue(hypot(end.x - 0.5f, end.y - 0.5f) < 0.02f) // spirals inward to 8% of r
    }

    @Test fun everyGlyphParses() {
        for (src in listOf(Strokes.lower, Strokes.upper, Strokes.digits)) for ((k, v) in src) {
            val s = Strokes.strokes(k)
            assertTrue(k, s != null && s.isNotEmpty() && s.all { it.points.isNotEmpty() })
            assertEquals(k, v.split("|").size, s!!.size)
        }
        assertEquals(26, Strokes.lower.size); assertEquals(26, Strokes.upper.size); assertEquals(10, Strokes.digits.size)
    }

    @Test fun libraryIsComplete() {
        assertEquals(31, DrawLibrary.all.size)
        assertEquals("rain", DrawLibrary.all.first().name)
        assertEquals("star", DrawLibrary.all.last().name)
        for (p in DrawLibrary.all) {
            val st = p.strokes
            assertEquals(p.parts.size, st.size)
            for ((i, part) in p.parts.withIndex()) {
                assertTrue("${p.name} $i", st[i].isNotEmpty() && st[i][0].points.isNotEmpty())
                assertEquals(part.kind == DrawPart.Kind.DOT, st[i][0].isDot)
                part.options?.forEach { o -> assertTrue(Strokes.parse(o).first().points.isNotEmpty()) }
            }
        }
        assertEquals("the rain", DrawLibrary.withArticle("rain"))
        assertEquals("an owl", DrawLibrary.withArticle("owl"))
        assertEquals("a cat", DrawLibrary.withArticle("cat"))
        assertEquals("fence", DrawLibrary.after(DrawLibrary.find("rain")!!)?.name)
        assertEquals(null, DrawLibrary.after(DrawLibrary.find("star")!!))
    }

    @Test fun choicesChangeTheStrokes() {
        val cat = DrawLibrary.find("cat")!!
        val pointy = cat.strokes(emptyMap())[1][0].points
        val round = cat.strokes(mapOf(1 to 1))[1][0].points
        assertTrue(pointy.size != round.size || pointy != round)
        assertTrue(cat.strokes(mapOf(1 to 1)) === cat.strokes(mapOf(1 to 1)))   // cached
    }

    @Test fun exampleHasLinesFillsAndAnchoredStickers() {
        val snowman = DrawLibrary.find("snowman")!!
        val ex = DrawLibrary.example(snowman)
        assertEquals(snowman.traceable.size, ex.lines.size)
        assertEquals(setOf(0, 1), ex.fills.keys)
        assertEquals(3, ex.stickers.size)
        val rain = DrawLibrary.example(DrawLibrary.find("rain")!!)
        assertEquals(4, rain.lines.size)          // the given cloud is not a line
        assertTrue(rain.stickers.isEmpty())       // none of rain's stickers has a place
    }
}
