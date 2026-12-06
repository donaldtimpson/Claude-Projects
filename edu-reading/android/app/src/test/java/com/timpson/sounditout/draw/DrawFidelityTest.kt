package com.timpson.sounditout.draw

import com.timpson.sounditout.core.MemoryStore
import com.timpson.sounditout.core.Progress
import com.timpson.sounditout.core.TestContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Field-by-field fidelity against the iOS Swift. `draw-fidelity.tsv` is generated from
 * Strokes.swift + DrawLibrary.swift (not from the Kotlin) by a script that parses the
 * Swift literals and samples every path with the Swift Strokes.parse arithmetic. If the
 * Swift data changes, regenerate it; if this test fails, the Kotlin has drifted.
 */
class DrawFidelityTest {
    private val rows: List<List<String>> by lazy {
        val text = javaClass.classLoader!!.getResource("draw-fidelity.tsv")!!.readText()
        text.lines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split("\t") }
    }
    private fun of(kind: String) = rows.filter { it[0] == kind }
    private fun hex(s: String): Long? = if (s == "-") null else s.toLong(16)
    private fun d(s: String) = s.toDouble()

    @Test fun glyphTablesMatch() {
        val sets = mapOf("lower" to Strokes.lower, "upper" to Strokes.upper, "digits" to Strokes.digits)
        val g = of("GLYPHSET")
        assertEquals(3, g.size)
        for (r in g) assertEquals(r[1], r.drop(2).toSet(), sets.getValue(r[1]).keys)
        for (r in of("STROKES").filter { it[1].startsWith("glyph:") }) {
            val k = r[1].removePrefix("glyph:")
            val src = Strokes.lower[k] ?: Strokes.upper[k] ?: Strokes.digits[k]
            assertEquals(k, r[2], src)
            assertStrokes(r[1], r[3], Strokes.strokes(k)!!)
        }
    }

    @Test fun scenesAndCrayonsMatch() {
        val looks = of("LOOK")
        assertEquals(looks.map { it[1].uppercase() }, DrawScene.entries.map { it.name })
        for (r in looks) {
            val s = DrawScene.valueOf(r[1].uppercase())
            assertEquals(r[1], hex(r[2]), s.top); assertEquals(r[1], hex(r[3]), s.bottom)
            assertEquals(r[1], hex(r[4]), s.ground); assertEquals(r[1], d(r[5]).toFloat(), s.groundHeight, 0f)
        }
        val c = of("CRAYON").single().drop(1).map { hex(it)!! }
        assertEquals(c.dropLast(1), Crayon.colours)
        assertEquals(c.last(), Crayon.ink)
    }

    @Test fun picturesMatchFieldByField() {
        val pics = of("PIC")
        assertEquals(pics.map { it[1] }, DrawLibrary.all.map { it.name })
        for (r in pics) {
            val p = DrawLibrary.find(r[1])
            assertNotNull(r[1], p); p!!
            assertEquals(r[1], r[2], p.motion.name.lowercase())
            val parts = p.particles
            val pt = if (parts is DrawParticles.Smoke) "smoke@${parts.from.x.toDouble()},${parts.from.y.toDouble()}"
            else parts::class.simpleName!!.lowercase()
            if (r[3].startsWith("smoke@")) {
                val (x, y) = r[3].removePrefix("smoke@").split(",").map { it.toFloat() }
                assertEquals(r[1], DrawParticles.Smoke(com.timpson.sounditout.core.Pt(x, y)), parts)
            } else assertEquals(r[1], r[3], pt)
            assertEquals(r[1], r[4], p.scene.name.lowercase())
            assertEquals(r[1], r[5].takeIf { it != "-" }, DrawLibrary.after(p)?.name)
            assertEquals(r[1], r[6], DrawLibrary.withArticle(p.name))
            assertEquals(r[1], r[7].toInt(), p.parts.size)
            assertEquals(r[1], r[8].toInt(), p.stickers.size)
        }
        for (r in of("STICKER")) {
            val s = DrawLibrary.find(r[1])!!.stickers[r[2].toInt()]
            val tag = "${r[1]} sticker ${r[2]}"
            assertEquals(tag, r[3], s.emoji)
            if (r[4] == "-") assertEquals(tag, null, s.at) else {
                val (x, y) = r[4].split(",").map { it.toFloat() }
                assertEquals(tag, x, s.at!!.x, 0f); assertEquals(tag, y, s.at.y, 0f)
            }
            assertEquals(tag, d(r[5]).toFloat(), s.size, 0f)
        }
        for (r in of("PART")) {
            val part = DrawLibrary.find(r[1])!!.parts[r[2].toInt()]
            val tag = "${r[1]} part ${r[2]}"
            assertEquals(tag, r[3], part.kind.name.lowercase())
            assertEquals(tag, r[4], part.path)
            assertEquals(tag, r[5].toBoolean(), part.closed)
            assertEquals(tag, hex(r[6]), part.fill)
            assertEquals(tag, hex(r[7]), part.ink)
            if (r[8] == "-") assertEquals(tag, null, part.wiggle) else {
                val w = r[8].split(",").map { d(it) }
                val pw = part.wiggle!!
                assertEquals(tag, w[0].toFloat(), pw.anchor.x, 0f); assertEquals(tag, w[1].toFloat(), pw.anchor.y, 0f)
                assertEquals(tag, w[2], pw.degrees, 0.0); assertEquals(tag, w[3], pw.speed, 0.0)
            }
            if (r[9] == "-") assertEquals(tag, null, part.area) else {
                val a = r[9].split(",").map { d(it).toFloat() }
                assertEquals(tag, URect(a[0], a[1], a[2], a[3]), part.area)
            }
            assertEquals(tag, r[10].takeIf { it != "-" }, part.say)
            assertEquals(tag, r[11].takeIf { it != "-" }?.split("¦"), part.options)
        }
    }

    /** Every picture part and every option, sampled, against the Swift math. */
    @Test fun sampledPointsMatchSwift() {
        var n = 0
        for (r in of("STROKES").filter { it[1].startsWith("pic:") }) {
            val key = r[1].split(":")
            val p = DrawLibrary.find(key[1])!!
            val i = key[2].toInt()
            if (key.size == 3) {
                assertEquals(r[1], r[2], p.parts[i].path)
                assertStrokes(r[1], r[3], p.strokes[i])
            } else {
                val j = key[3].removePrefix("opt").toInt()
                assertEquals(r[1], r[2], p.parts[i].options!![j])
                assertStrokes(r[1], r[3], p.strokes(mapOf(i to j))[i])
            }
            n++
        }
        assertTrue(n > 180)
    }

    @Test fun strokeCacheIsPerNameAndChoices() {
        val cat = DrawLibrary.find("cat")!!
        assertSame(cat.strokes, cat.strokes(emptyMap()))
        // Swift keys by sorted choices: insertion order doesn't matter.
        assertSame(cat.strokes(linkedMapOf(1 to 1, 2 to 1)), cat.strokes(linkedMapOf(2 to 1, 1 to 1)))
        // An out-of-range pick falls back to the part's own path, as on iOS.
        assertEquals(cat.strokes[1], cat.strokes(mapOf(1 to 9))[1])
        // A pick on a part without options is ignored.
        assertEquals(cat.strokes[0], cat.strokes(mapOf(0 to 1))[0])
    }

    @Test fun nextIsFirstUndrawnInOrder() {
        TestContent.install()
        val progress = Progress(MemoryStore()).apply { load("KID") }
        assertEquals("rain", DrawLibrary.next(progress).name)
        progress.drewPicture("rain"); progress.drewPicture("ball")
        assertEquals("fence", DrawLibrary.next(progress).name)
        DrawLibrary.all.forEach { progress.drewPicture(it.name) }
        assertTrue(DrawLibrary.next(progress) in DrawLibrary.all)   // all drawn: any one at random
    }

    /** Swift's split(separator: "|") omits empty pieces; so must the port. */
    @Test fun emptyPiecesAreDropped() {
        assertEquals(2, Strokes.parse("M 0 0 L 1 0||M 0 1 L 1 1|").size)
        assertEquals(1, Strokes.parse("|D .5 .5").size)
    }

    private fun assertStrokes(tag: String, enc: String, got: List<Strokes.Stroke>) {
        val want = enc.split("|")
        assertEquals("$tag stroke count", want.size, got.size)
        for ((s, w) in want.withIndex()) {
            val (flag, pts) = w.split(":", limit = 2)
            val wp = pts.split(" ").map { xy -> xy.split(",").let { it[0].toDouble() to it[1].toDouble() } }
            assertEquals("$tag[$s] isDot", flag == "D", got[s].isDot)
            assertEquals("$tag[$s] point count", wp.size, got[s].points.size)
            for ((k, q) in wp.withIndex()) {
                val g = got[s].points[k]
                assertTrue("$tag[$s][$k] want $q got $g", abs(g.x - q.first) < 2e-6 && abs(g.y - q.second) < 2e-6)
            }
        }
    }
}
