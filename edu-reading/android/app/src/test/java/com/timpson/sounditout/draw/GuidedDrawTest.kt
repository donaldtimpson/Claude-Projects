package com.timpson.sounditout.draw

import com.timpson.sounditout.core.Pt
import com.timpson.sounditout.core.SavedDrawing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The iOS UI tests (ios/UITests/DrawStudioTests.swift), run against the same rules. */
class GuidedDrawTest {
    /** One continuous touch round a circle, `stepDeg` at a time (negative = the guide's way). */
    private fun circle(cx: Double, cy: Double, r: Double, from: Double, stepDeg: Double): List<Pt> =
        (0..(360 / kotlin.math.abs(stepDeg)).toInt()).map { k ->
            val a = (from + k * stepDeg) * PI / 180
            Pt((cx + r * cos(a)).toFloat(), (cy + r * sin(a)).toFloat())
        }

    private val time = FakeTime()
    private val fx = RecordingFx()

    private fun model(name: String, drawState: String? = null): Pair<GuidedDrawModel, Finger> {
        val m = GuidedDrawModel(DrawLibrary.find(name)!!, chain = false, fx = fx, schedule = time::schedule)
        m.begin(drawState)
        return m to Finger(m, time)
    }

    @Test fun beginsBySayingThePicture() {
        model("owl")
        assertEquals("Let's draw an owl!", fx.said.first())
    }

    /** Each rain line started slightly off its dot — which v1 refused. */
    @Test fun drawRainWithAFinger() {
        val (m, f) = model("rain")
        val lines = listOf(Triple(0.28, 0.5, 0.66), Triple(0.44, 0.5, 0.72), Triple(0.6, 0.5, 0.66), Triple(0.76, 0.5, 0.72))
        for ((i, l) in lines.withIndex()) {
            f.drag(l.first + 0.03 to l.second - 0.02, l.first to l.third + 0.01)
            if (i < 3) assertEquals("trace ${i + 1}", m.stateLabel)
        }
        assertEquals("colour", m.stateLabel)
        assertEquals(4, m.drawing.lines.count { it.part != null })
        time.advance(0.5)
        assertTrue("Now color it in!" in fx.said)
        // The child's own line is kept, not the guide.
        assertTrue(m.drawing.lines[0].points.first().x > 0.29f)
    }

    /** One touch finishes one part: a finger that keeps going after the head must
     *  not also place the eyes (the v2.0 review found it placed all three buttons). */
    @Test fun snowmanOneTouchOnePart() {
        val (m, f) = model("snowman")
        f.chainedCircle(0.5, 0.68, 0.24, 90.0, -20.0)
        assertEquals("the body should be done", "trace 1", m.stateLabel)
        f.chainedCircle(0.5, 0.3, 0.15, -90.0, -20.0, overshootTo = 0.55 to 0.27)
        assertEquals("the head only — the eyes need their own taps", "trace 2", m.stateLabel)
        f.tap(0.45, 0.27); f.tap(0.55, 0.27)
        assertEquals("one tap, one eye", "trace 4", m.stateLabel)
    }

    /** A single touch sweeping over all three buttons places only the first. */
    @Test fun oneSweepOverTheButtonsPlacesOne() {
        val (m, f) = model("snowman", drawState = null)
        f.chainedCircle(0.5, 0.68, 0.24, 90.0, -20.0)
        f.drag(circle(0.5, 0.3, 0.15, -90.0, -1.0))
        f.tap(0.45, 0.27); f.tap(0.55, 0.27)
        assertEquals("trace 4", m.stateLabel)
        f.drag(0.5 to 0.6, 0.5 to 0.8)
        assertEquals("trace 5", m.stateLabel)
    }

    /** A tap nearer a later dot is for that one, not the current. */
    @Test fun tapNearerALaterDotIsNotTheCurrent() {
        val (m, f) = model("snowman")
        f.chainedCircle(0.5, 0.68, 0.24, 90.0, -20.0)
        f.drag(circle(0.5, 0.3, 0.15, -90.0, -1.0))
        assertEquals("trace 2", m.stateLabel)
        f.tap(0.56, 0.27)      // the right eye's spot, while the left eye is current
        assertEquals("trace 2", m.stateLabel)
        f.tap(0.46, 0.28)
        assertEquals("trace 3", m.stateLabel)
    }

    /** The tree ends with grass the child draws any way they like. */
    @Test fun treeWithFreeGrass() {
        val (m, f) = model("tree")
        val crown = (0..18).map { k ->
            val a = (-90 - k * 20.0) * PI / 180
            Pt((0.5 + 0.26 * cos(a)).toFloat(), (0.33 + 0.26 * sin(a)).toFloat())
        }
        for (k in 1 until crown.size) f.drag(listOf(crown[k - 1], crown[k]))
        val trunk = listOf(0.44 to 0.57, 0.44 to 0.76, 0.44 to 0.95, 0.56 to 0.95, 0.56 to 0.76, 0.56 to 0.57)
        for (k in 1 until trunk.size) f.drag(trunk[k - 1], trunk[k])
        f.tap(0.38, 0.3); f.tap(0.6, 0.24); f.tap(0.55, 0.43)
        time.advance(2.0)
        assertEquals("crown, trunk and three apples", "trace 5", m.stateLabel)
        assertTrue("Now draw some grass!" in fx.said)
        f.drag(0.1 to 0.95, 0.9 to 0.9)
        assertEquals("still open right after the stroke", "trace 5", m.stateLabel)
        time.advance(2.0)
        assertEquals("the grass finishes the drawing", "colour", m.stateLabel)
    }

    /** A swipe straight through a small circle is not drawing it; going round it
     *  — either way — is. */
    @Test fun smallCircleNeedsTheWayRoundEitherWay() {
        val (m, f) = model("flower")
        f.drag(0.5 to 0.04, 0.5 to 0.25)
        assertEquals("a swipe through the petal must not finish it", "trace 0", m.stateLabel)
        // Round it CLOCKWISE (the guide runs anticlockwise).
        f.chainedCircle(0.5, 0.14, 0.1, -90.0, 20.0)
        assertEquals("the other way round still counts", "trace 1", m.stateLabel)
    }

    @Test fun smallCircleTheGuideWayInOneTouch() {
        val (m, f) = model("flower")
        f.drag(circle(0.5, 0.14, 0.1, -90.0, -1.0))
        assertEquals("trace 1", m.stateLabel)
    }

    /** Starting far from the dot doesn't draw — the marker pulses instead. */
    @Test fun startingAwayFromTheDotPulses() {
        val (m, f) = model("rain")
        f.drag(0.9 to 0.9, 0.9 to 0.95)
        assertEquals("trace 0", m.stateLabel)
        assertTrue(m.drawing.lines.isEmpty())
    }

    /** Grass is many blades: the free part stays open while the child keeps drawing. */
    @Test fun freeGrassTakesManyBlades() {
        val (m, f) = model("tree", drawState = "freegrass")
        assertEquals("trace 5", m.stateLabel)
        var x = 0.12
        while (x <= 0.84 + 1e-9) {
            f.drag(x to 0.97, x + 0.03 to 0.87)
            assertEquals("still drawing grass", "trace 5", m.stateLabel)
            x += 0.12
        }
        time.advance(3.0)
        assertEquals("colour", m.stateLabel)
        // Every blade is its own line — never bridged.
        assertEquals(7, m.drawing.lines.count { it.part == 5 })
    }

    /** Choose-your-own: after the cat's head, the child picks the ears' shape. */
    @Test fun catOffersEarChoices() {
        val (m, f) = model("cat")
        f.chainedCircle(0.5, 0.58, 0.3, -90.0, -20.0)
        assertEquals("trace 1", m.stateLabel)
        assertTrue("the ear choices should appear", m.choosing)
        time.advance(0.5)
        assertTrue("Pointy ears, or round ears?" in fx.said)
        // Touches are ignored while choosing.
        f.drag(0.26 to 0.42, 0.25 to 0.12)
        assertEquals("trace 1", m.stateLabel)
        m.choose(1)
        assertFalse("choosing moves on to drawing it", m.choosing)
        assertEquals(mapOf(1 to 1), m.drawing.choices)
        // The round ear is now the guide: M .24 .42 A .3 .3 .13 160 → 380.
        val start = m.strokes[1][0].points.first()
        assertEquals(Pt(0.24f, 0.42f), start)
        assertTrue(m.strokes[1][0].points.size > 20)
    }

    @Test fun colouringPoursAndScribbles() {
        val (m, _) = model("ball", drawState = "colour")
        assertEquals("colour", m.stateLabel)
        val s = m.colourState
        val get = { m.drawing }; val set = { d: SavedDrawing -> m.drawing = d }
        // A tap inside the ball pours red into it.
        ColourTools.move(true, s, Pt(0.5f, 0.5f), 0f, get, set)
        ColourTools.end(true, s, Pt(0.5f, 0.5f), m.picture, get, set, fx)
        assertEquals(Crayon.colours[0], m.drawing.fills[0])
        assertNotNull(s.pour)
        // A drag is a scribble, remembered as inside the ball.
        s.colour = Crayon.colours[4]
        for (k in 0..10) ColourTools.move(true, s, Pt(0.4f + k * 0.02f, 0.5f), k * 8f, get, set)
        ColourTools.end(true, s, Pt(0.6f, 0.5f), m.picture, get, set, fx)
        val scribble = m.drawing.lines.last()
        assertNull(scribble.part); assertEquals(0, scribble.inside)
        assertEquals(2, s.history.size)
        ColourTools.undo(s, set)
        assertEquals(1, s.history.size)
        assertTrue(m.drawing.lines.none { it.part == null })
    }

    @Test fun stickersDragOffThePageToRemove() {
        val (m, _) = model("snowman", drawState = "colour")
        val s = m.colourState
        val get = { m.drawing }; val set = { d: SavedDrawing -> m.drawing = d }
        val hat = m.picture.stickers.first()
        ColourTools.add(hat, s, get, set, fx)
        assertEquals(Pt(0.5f, 0.12f), m.drawing.stickers.single().at)
        // Tapping an anchored sticker again takes it off.
        ColourTools.add(hat, s, get, set, fx)
        assertTrue(m.drawing.stickers.isEmpty())
        ColourTools.add(DrawSticker("⭐️"), s, get, set, fx)
        val at = m.drawing.stickers.single().at
        // Pick it up and drag it off the edge.
        ColourTools.move(true, s, at, 0f, get, set)
        ColourTools.move(true, s, Pt(1.3f, at.y), 200f, get, set)
        assertEquals(1.15f, m.drawing.stickers.single().at.x)
        ColourTools.end(true, s, Pt(1.3f, at.y), m.picture, get, set, fx)
        assertTrue(m.drawing.stickers.isEmpty())
    }

    @Test fun lastStrokeTailIsNotColour() {
        val (m, f) = model("rain")
        val lines = listOf(0.28 to 0.66, 0.44 to 0.72, 0.6 to 0.66)
        for (l in lines) f.drag(l.first to 0.5, l.first to l.second)
        // The last line, and the finger carries on across the page in the same touch.
        m.touchMove(Pt(0.76f, 0.5f), 360f)
        for (k in 1..30) m.touchMove(Pt(0.76f, 0.5f + k * 0.01f), 360f)
        assertEquals("colour", m.stateLabel)
        assertTrue(m.needsLift)
        val enabled = m.phase == GuidedDrawModel.Phase.COLOUR && !m.needsLift && m.colourReady
        assertFalse(enabled)
        m.touchEnd()
        assertFalse(m.needsLift)
        assertFalse("0.6 s grace", m.colourReady)
        time.advance(0.7)
        assertTrue(m.colourReady)
    }

    @Test fun idleShowsTheHandAgainAndColourHintPoints() {
        val (m, _) = model("ball")
        time.advance(1.7)
        assertNotNull("the hand demo starts after 1.6 s", m.demoStart)
        // One pass takes length / 0.32 s, holds a moment, then five quiet seconds bring it back.
        var gaps = 0; var shown = true
        repeat(400) {
            time.advance(0.1)
            val now = m.demoStart != null
            if (shown && !now) gaps += 1
            shown = now
        }
        assertTrue("and runs again whenever the child pauses", gaps >= 2 && shown || gaps >= 3)
        val (r, f) = model("rain")
        for (l in listOf(0.28 to 0.66, 0.44 to 0.72, 0.6 to 0.66, 0.76 to 0.72)) f.drag(l.first to 0.5, l.first to l.second)
        assertEquals("colour", r.stateLabel)
        time.advance(9.1)
        // The cloud is GIVEN, so there is no shape for the child to colour: say the check.
        assertTrue("Tap the check when it's finished." in fx.said)
        assertNull(r.hintAt)
    }

    @Test fun colourHintFindsAnOpenSpot() {
        val house = DrawLibrary.find("house")!!
        val st = house.strokes
        val at = DrawShapes.openPoint(0, house, st)!!
        // Inside the wall but not in the door or a window.
        assertTrue(polygonContains(st[0][0].points, at))
        assertFalse(polygonContains(st[2][0].points, at))
        assertFalse(polygonContains(st[4][0].points, at))
        assertEquals(0, DrawShapes.shapeAt(at, house))
        assertEquals(2, DrawShapes.shapeAt(Pt(0.5f, 0.8f), house))   // the door is on top of the wall
        assertEquals(4, DrawShapes.shapeAt(Pt(0.3f, 0.6f), house))   // a given window
    }

    @Test fun finishKeepsAndComesAlive() {
        val (m, _) = model("ball", drawState = "colour")
        var kept: SavedDrawing? = null
        var said = false
        m.onKeep = { kept = it }
        m.sayWordFn = { said = true }
        m.finish()
        assertEquals("alive", m.stateLabel)
        assertEquals("ball", kept?.picture)
        time.advance(1.1)
        assertTrue(said)
        m.again()
        assertEquals("trace 0", m.stateLabel)
        assertTrue(m.drawing.lines.isEmpty())
    }
}
