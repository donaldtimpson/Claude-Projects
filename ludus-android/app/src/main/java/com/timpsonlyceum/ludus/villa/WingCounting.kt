package com.timpsonlyceum.ludus.villa

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Density
import com.timpsonlyceum.ludus.core.AmbientTrack
import com.timpsonlyceum.ludus.core.luCinzel
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

// MARK: - Wing: the Counting Room (WingCounting.swift; see VillaEstate.kt)
//
// A steward's office: Pompeian-yellow panels painted with Euclid's figures, a terracotta floor set
// with white tesserae (opus signinum) and a bronze lamp hanging on its chain. The child fills it with
// the tools Romans counted, weighed and measured with. Drawings use the unit-square kit in
// WingCountingArt.kt.

val countingItems: List<VillaItem> = listOf(
    VillaItem("cnt_pebbles", "Counting Pebbles", VillaCategory.garden, VillaPrice.denarii(40), "Calculi: our word \"calculate\" comes from them.", "counting"),
    VillaItem("cnt_rods", "Measuring Rods", VillaCategory.garden, VillaPrice.denarii(60), "A Roman foot was a little shorter than ours.", "counting"),
    VillaItem("cnt_abacus", "Abacus", VillaCategory.garden, VillaPrice.denarii(70), "Romans counted with beads that slid in grooves.", "counting"),
    VillaItem("cnt_scale", "Steelyard Scale", VillaCategory.garden, VillaPrice.denarii(90), "Slide the weight along the arm until it balances.", "counting"),
    VillaItem("cnt_chest", "Strongbox", VillaCategory.garden, VillaPrice.denarii(105), "An iron-bound chest for the family's coins.", "counting"),
    VillaItem("cnt_groma", "Groma", VillaCategory.garden, VillaPrice.denarii(135), "A surveyor's cross for laying out straight roads.", "counting"),
    VillaItem("cnt_mosaic", "Numeral Mosaic", VillaCategory.garden, VillaPrice.denarii(150), "I, V, X, L, C, D and M in tiny tiles.", "counting"),
    VillaItem("cnt_archimedes", "Bust of Archimedes", VillaCategory.garden, VillaPrice.denarii(180), "The genius of Syracuse: levers, circles, \"Eureka!\"", "counting"),
)

private class CntSpot(val x: Float, val y: Float, val size: Float)

/** Where each thing stands: feet at canvas fractions, box `size` canvas-widths square. */
private val countingSpots: Map<String, CntSpot> = mapOf(
    "cnt_groma" to CntSpot(0.09f, 0.74f, 0.37f),
    "cnt_rods" to CntSpot(0.36f, 0.665f, 0.35f),
    "cnt_archimedes" to CntSpot(0.59f, 0.675f, 0.31f),
    "cnt_scale" to CntSpot(0.83f, 0.71f, 0.35f),
    "cnt_abacus" to CntSpot(0.23f, 0.885f, 0.33f),
    "cnt_chest" to CntSpot(0.79f, 0.935f, 0.27f),
    "cnt_pebbles" to CntSpot(0.1f, 0.98f, 0.23f),
    "cnt_mosaic" to CntSpot(0.5f, 0.99f, 0.48f),
)

/** Unit-space bounds of each drawing, for framing its card. */
private val countingThumbBox: Map<String, Rect> = mapOf(
    "cnt_pebbles" to xywh(0.0f, 0.56f, 1.0f, 0.42f),
    "cnt_rods" to xywh(0.22f, 0.0f, 0.76f, 1.0f),
    "cnt_abacus" to xywh(0.03f, 0.08f, 0.94f, 0.92f),
    "cnt_scale" to xywh(0.0f, 0.06f, 1.0f, 0.94f),
    "cnt_chest" to xywh(0.02f, 0.26f, 0.98f, 0.72f),
    "cnt_groma" to xywh(0.2f, 0.06f, 0.78f, 0.94f),
    "cnt_mosaic" to xywh(0.0f, 0.42f, 1.0f, 0.58f),
    "cnt_archimedes" to xywh(0.2f, 0.08f, 0.6f, 0.92f),
)

// MARK: The room

/**
 * The mosaic lies flat in the floor (Swift `.zIndex(-1)`): it is a `WingPlaced` at z = -1, a sibling
 * of the backdrop canvas (z = 0) in the stage's Box, so Compose draws it BENEATH the backdrop's
 * floor tesserae, wall figures and lamp, while every other thing (z = its feet's y > 0) stands above.
 */
@Composable
internal fun CountingRoom(s: WingState) {
    WingRoom(panel = hex(0xd2a04a), floor = hex(0xbf7650)) { w, h ->
        val order = countingItems.filter { s.has(it.id) }.sortedBy { countingSpots[it.id]?.y ?: 0f }
        val things = order.mapNotNull { item ->
            countingSpots[item.id]?.let { p ->
                WingPlaced(item.id, p.x, p.y, p.size, z = if (item.id == "cnt_mosaic") -1f else p.y) { sz ->
                    countingArt(item.id, Rect(0f, 0f, sz.width, sz.height))
                }
            }
        }
        WingStage(s, w, h, things) {
            WingCanvas(Modifier.fillMaxSize()) { countingBackdrop(w, h) }
        }
    }
}

@Composable
fun CountingThumb(id: String, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.clipToBounds()) {
        WingCanvas(Modifier.fillMaxSize()) { sz ->
            coThumb(countingThumbBox[id] ?: Rect(0f, 0f, 1f, 1f), sz.width, sz.height) { s ->
                val r = Rect(0f, 0f, s, s)
                if (id == "cnt_mosaic") cntMosaic(r, tilt = 38f) else countingArt(id, r)
            }
        }
    }
}

private fun WD.countingArt(id: String, r: Rect) {
    when (id) {
        "cnt_pebbles" -> cntPebbles(r)
        "cnt_rods" -> cntRods(r)
        "cnt_abacus" -> cntAbacus(r)
        "cnt_scale" -> cntSteelyard(r)
        "cnt_chest" -> cntStrongbox(r)
        "cnt_groma" -> cntGroma(r)
        "cnt_mosaic" -> cntMosaic(r)
        "cnt_archimedes" -> cntArchimedes(r)
    }
}

private fun WD.countingBackdrop(w: Float, h: Float) {
    fill(countingFloor(w, h), Fr.stucco.copy(alpha = 0.55f))
    stroke(countingWallFigures(w, h), Fr.frameDeep.copy(alpha = 0.6f), max(1f, w * 0.004f), join = StrokeJoin.Round)
    // the hanging lamp, on a chain from the ceiling
    fill(rectP(ctr(w * 0.57f, h * 0.17f - h / 2, max(1f, w * 0.004f), h)), COC.iron)
    countingLamp(ctr(w * 0.57f, h * 0.17f + w * 0.075f, w * 0.15f, w * 0.15f))
}

/** White tesserae set in a terracotta floor, rows spreading as they come nearer. */
private fun countingFloor(w: Float, h: Float): Path {
    val p = Path()
    var y = 0.645f
    var row = 0
    while (y < 1.6f) {
        val near = (y - 0.62f) / 0.38f
        val dx = w * 0.055f * (1 + near * 0.55f)
        val d = w * 0.0055f * (1 + near * 0.8f)
        var x = -w + (if (row % 2 == 0) 0f else dx / 2)
        while (x < 2 * w) {
            val cy = y * h
            p.moveTo(x, cy - d * 0.7f)
            p.lineTo(x + d, cy)
            p.lineTo(x, cy + d * 0.7f)
            p.lineTo(x - d, cy)
            p.close()
            x += dx
        }
        y += 0.034f * (1 + near * 0.7f)
        row += 1
    }
    return p
}

/** Euclid's figures painted in the middle of each yellow panel. */
private fun countingWallFigures(w: Float, h: Float): Path {
    val p = Path()
    val cy = h * 0.62f * 0.44f
    val rad = w * 0.052f
    fun poly(cx: Float, n: Int, rot: Double) {
        val pts = (0 until n).map { i ->
            val a = rot + i.toDouble() / n * PI * 2
            Offset(cx + rad * cos(a).toFloat(), cy + rad * sin(a).toFloat())
        }
        p.addLines(pts); p.close()
    }
    listOf(-0.08f, 0.18f, 0.44f, 0.70f, 0.96f, 1.22f).forEachIndexed { i, f ->
        val cx = w * f
        when (i % 6) {
            0 -> poly(cx, 6, 0.0)                                   // hexagon
            1 -> {                                                  // triangle
                poly(cx, 3, -PI / 2)
                p.moveTo(cx, cy - rad); p.lineTo(cx, cy + rad * 0.5f)
            }
            2 -> {                                                  // circle with its radius
                p.addOval(xywh(cx - rad, cy - rad, rad * 2, rad * 2))
                p.moveTo(cx, cy); p.lineTo(cx + rad, cy)
                p.addOval(xywh(cx - 1.5f, cy - 1.5f, 3f, 3f))
            }
            3 -> {                                                  // square and its diagonal
                val a = rad * 0.82f
                p.addRect(xywh(cx - a, cy - a, a * 2, a * 2))
                p.moveTo(cx - a, cy + a); p.lineTo(cx + a, cy - a)
            }
            4 -> poly(cx, 5, -PI / 2)                               // pentagon
            else -> poly(cx, 4, 0.0)                                // rhombus
        }
        // a little ruled line under each figure, like a label
        p.moveTo(cx - rad * 0.7f, cy + rad * 1.45f); p.lineTo(cx + rad * 0.7f, cy + rad * 1.45f)
    }
    return p
}

/** A bronze oil lamp with a flickering flame (`r`: the lamp's square frame). */
private fun WD.countingLamp(r: Rect) {
    // the glow and the flame flicker (scaled about the wick)
    motion(r, anchor = Offset(0.92f, 0.5f), tracks = { listOf(AmbientTrack("transform.scale", 2 * PI) { wingFlicker(it) }) }) {
        co(r, hex(0xffd77a).copy(alpha = 0.08f)) { coDot(0.92f, 0.5f, 0.3f) }
        co(r, hex(0xffd77a).copy(alpha = 0.14f)) { coDot(0.92f, 0.5f, 0.16f) }
    }
    lampBody(r)
    motion(r, anchor = Offset(0.92f, 0.6f), art = coRect(r, 0.8f, 0.28f, 1.05f, 0.7f),
        tracks = { listOf(AmbientTrack("transform.scale.y", 2 * PI) { wingFlicker(it) }) }) {
        co(r, lg(hex(0xfff2b0), hex(0xf39a2b))) {
            val hgt = 0.26f
            move(coPt(0.92f, 0.6f - hgt))
            quad(coPt(0.96f, 0.6f), coPt(1.0f, 0.6f - hgt * 0.4f))
            quad(coPt(0.88f, 0.6f), coPt(0.92f, 0.64f))
            quad(coPt(0.92f, 0.6f - hgt), coPt(0.86f, 0.6f - hgt * 0.45f))
        }
    }
}

private fun WD.lampBody(r: Rect) {
    co(r, COC.iron) {      // three chains to the ring
        coLine(listOf(coPt(0.5f, 0.02f), coPt(0.24f, 0.56f)), 0.018f)
        coLine(listOf(coPt(0.5f, 0.02f), coPt(0.5f, 0.52f)), 0.018f)
        coLine(listOf(coPt(0.5f, 0.02f), coPt(0.76f, 0.56f)), 0.018f)
        coRing(0.5f, 0.04f, 0.035f, 0.035f, 0.02f)
    }
    co(r, COC.bronzeFill(UP.top, UP.bottom)) {      // body, nozzle and ring handle
        coOval(0.14f, 0.52f, 0.64f, 0.2f)
        coPoly(listOf(coPt(0.66f, 0.56f), coPt(0.95f, 0.6f), coPt(0.95f, 0.65f), coPt(0.66f, 0.7f)))
        coRing(0.1f, 0.6f, 0.06f, 0.05f, 0.035f)
    }
    co(r, COC.bronzeDk) {
        coDot(0.46f, 0.565f, 0.1f, 0.03f)       // filling hole
        coDot(0.93f, 0.62f, 0.025f, 0.02f)      // wick hole
    }
    co(r, COC.bronzeDk.copy(alpha = 0.6f)) { coLine(listOf(coPt(0.24f, 0.66f), coPt(0.66f, 0.66f)), 0.015f) }
}

// MARK: The things

// pebble centres: a heap in the bowl, and ten laid out as a triangle (1 + 2 + 3 + 4)
private val pebHeap = listOf(coPt(0.12f, 0.7f), coPt(0.21f, 0.68f), coPt(0.3f, 0.685f), coPt(0.39f, 0.705f),
    coPt(0.17f, 0.635f), coPt(0.26f, 0.625f), coPt(0.35f, 0.645f), coPt(0.22f, 0.585f))
private val pebTri = listOf(coPt(0.6f, 0.93f), coPt(0.69f, 0.93f), coPt(0.78f, 0.93f), coPt(0.87f, 0.93f),
    coPt(0.645f, 0.86f), coPt(0.735f, 0.86f), coPt(0.825f, 0.86f),
    coPt(0.69f, 0.79f), coPt(0.78f, 0.79f),
    coPt(0.735f, 0.72f))
private val pebColors = listOf(Fr.marble, hex(0x3b3431), Fr.tile, hex(0xd9bf86))

private fun WD.cntPebbles(r: Rect) {
    val all = pebHeap + pebTri
    co(r, COC.shadow) { coOval(0.0f, 0.86f, 1.0f, 0.13f) }
    // the bowl
    co(r, lg(hex(0xc8683d), hex(0x8a3b1f))) {
        move(coPt(0.02f, 0.72f)); quad(coPt(0.5f, 0.72f), coPt(0.26f, 1.05f)); close()
    }
    co(r, hex(0x6e2e17)) { coOval(0.02f, 0.675f, 0.48f, 0.09f) }
    for (c in 0 until 4) {
        co(r, pebColors[c]) { all.forEachIndexed { i, q -> if (i % 4 == c) coDot(q.x, q.y, 0.045f, 0.034f) } }
    }
    co(r, Color.White.copy(alpha = 0.45f)) { for (q in all) coDot(q.x - 0.012f, q.y - 0.012f, 0.016f, 0.009f) }
    co(r, Color.Black.copy(alpha = 0.25f)) { for (q in all) coRing(q.x, q.y, 0.045f, 0.034f, 0.006f) }
    // bowl rim in front of the heap
    co(r, hex(0xd98a5c)) { coQuad(coPt(0.02f, 0.72f), coPt(0.26f, 0.775f), coPt(0.5f, 0.72f), 0.02f) }
}

private class Rod(val a: Offset, val b: Offset, val wd: Float, val n: Int)

private val rods = listOf(
    Rod(coPt(0.3f, 0.985f), coPt(0.42f, 0.03f), 0.06f, 10),
    Rod(coPt(0.47f, 0.985f), coPt(0.53f, 0.1f), 0.055f, 10),
    Rod(coPt(0.64f, 0.985f), coPt(0.6f, 0.3f), 0.05f, 6),
)

private fun rodSeg(r: Rod, f0: Float, f1: Float): List<Offset> = listOf(
    coPt(r.a.x + (r.b.x - r.a.x) * f0, r.a.y + (r.b.y - r.a.y) * f0),
    coPt(r.a.x + (r.b.x - r.a.x) * f1, r.a.y + (r.b.y - r.a.y) * f1),
)

private fun WD.cntRods(r: Rect) {
    co(r, COC.shadow) { coOval(0.2f, 0.94f, 0.62f, 0.08f) }
    co(r, hex(0xf0e2bf)) { for (d in rods) coLine(listOf(d.a, d.b), d.wd, cap = StrokeCap.Butt) }
    co(r, Fr.frame) {
        for (d in rods) {
            var i = 1
            while (i < d.n) {
                coLine(rodSeg(d, i.toFloat() / d.n, (i + 1).toFloat() / d.n), d.wd, cap = StrokeCap.Butt)
                i += 2
            }
        }
    }
    co(r, COC.bronzeFill(UP.leading, UP.trailing)) {
        for (d in rods) {
            coLine(rodSeg(d, 0f, 0.035f), d.wd * 1.15f, cap = StrokeCap.Butt)
            coLine(rodSeg(d, 0.965f, 1f), d.wd * 1.15f, cap = StrokeCap.Butt)
        }
    }
    // shading down the right side of each rod
    co(r, Color.Black.copy(alpha = 0.13f)) {
        for (d in rods) {
            val o = d.wd * 0.3f
            coLine(listOf(coPt(d.a.x + o, d.a.y), coPt(d.b.x + o, d.b.y)), d.wd * 0.35f, cap = StrokeCap.Butt)
        }
    }
    // a bronze folding foot-rule, open on the floor
    co(r, COC.bronzeLt) {
        coLine(listOf(coPt(0.66f, 0.965f), coPt(0.97f, 0.985f)), 0.035f, cap = StrokeCap.Butt)
        coLine(listOf(coPt(0.66f, 0.965f), coPt(0.93f, 0.87f)), 0.035f, cap = StrokeCap.Butt)
    }
    co(r, COC.bronzeDk) {
        for (i in 1 until 6) {
            val f = i / 6f
            coLine(listOf(coPt(0.66f + 0.31f * f, 0.958f + 0.02f * f), coPt(0.66f + 0.31f * f, 0.972f + 0.02f * f)), 0.006f)
            coLine(listOf(coPt(0.66f + 0.27f * f, 0.958f - 0.095f * f), coPt(0.663f + 0.27f * f, 0.972f - 0.095f * f)), 0.006f)
        }
        coDot(0.66f, 0.965f, 0.018f)
    }
}

private val abacusDigits = listOf(3, 1, 4, 1, 5, 9, 2)          // a little easter egg: π

private fun WD.cntAbacus(r: Rect) {
    co(r, COC.shadow) { coOval(0.04f, 0.92f, 0.92f, 0.1f) }
    // turned legs and a stretcher
    co(r, COC.woodDk) {
        for (x in listOf(0.17f, 0.83f)) {
            coLine(listOf(coPt(x, 0.64f), coPt(x, 0.985f)), 0.045f)
            coDot(x, 0.72f, 0.04f, 0.02f); coDot(x, 0.9f, 0.035f, 0.018f)
        }
        coLine(listOf(coPt(0.17f, 0.85f), coPt(0.83f, 0.85f)), 0.025f)
    }
    co(r, COC.woodLt) { coBox(0.05f, 0.58f, 0.9f, 0.045f, r = 0.01f) }
    co(r, COC.wood) { coBox(0.05f, 0.615f, 0.9f, 0.035f, r = 0.008f) }
    // the bronze hand-abacus standing on the table
    co(r, COC.bronzeDk) { coBox(0.25f, 0.55f, 0.09f, 0.04f, r = 0.01f); coBox(0.66f, 0.55f, 0.09f, 0.04f, r = 0.01f) }
    co(r, COC.bronzeFill()) { coBox(0.2f, 0.1f, 0.6f, 0.46f, r = 0.035f) }
    co(r, hex(0x4a2f15)) {
        stroked(0.012f) { addRoundedRect(xywh(0.225f, 0.125f, 0.55f, 0.41f), 0.025f) }
        coLine(listOf(coPt(0.23f, 0.31f), coPt(0.77f, 0.31f)), 0.012f)
        for (i in 0 until 7) {
            val x = 0.26f + i * 0.08f
            coLine(listOf(coPt(x, 0.155f), coPt(x, 0.285f)), 0.024f)
            coLine(listOf(coPt(x, 0.335f), coPt(x, 0.515f)), 0.024f)
        }
    }
    co(r, COC.ivory) {
        abacusDigits.forEachIndexed { i, d ->
            val x = 0.26f + i * 0.08f
            coDot(x, if (d >= 5) 0.262f else 0.178f, 0.024f)
            val k = d % 5
            for (j in 0 until 4) {
                val y = if (j < k) 0.36f + j * 0.042f else 0.49f - (3 - j) * 0.042f
                coDot(x, y, 0.024f)
            }
        }
    }
    co(r, hex(0x6b4a22)) {
        abacusDigits.forEachIndexed { i, d ->
            val x = 0.26f + i * 0.08f
            coRing(x, if (d >= 5) 0.262f else 0.178f, 0.024f, 0.024f, 0.006f)
            val k = d % 5
            for (j in 0 until 4) {
                val y = if (j < k) 0.36f + j * 0.042f else 0.49f - (3 - j) * 0.042f
                coRing(x, y, 0.024f, 0.024f, 0.006f)
            }
        }
    }
}

private fun WD.cntSteelyard(r: Rect) {
    steelyardStand(r)
    // the beam rocks gently on its hook
    motion(r, anchor = Offset(0.58f, 0.2f), tracks = {
        listOf(AmbientTrack("transform.rotation.z", 2 * PI / 0.9) { 1.6 * PI / 180 * sin(it * 0.9) })
    }) { steelyardBeam(r) }
}

private fun WD.steelyardStand(r: Rect) {
    co(r, COC.shadow) { coOval(0.0f, 0.93f, 1.0f, 0.07f) }
    co(r, hlg(COC.woodLt, COC.wood)) {
        coBox(0.09f, 0.08f, 0.055f, 0.87f)
        coBox(0.09f, 0.075f, 0.53f, 0.045f, r = 0.01f)
        coLine(listOf(coPt(0.12f, 0.33f), coPt(0.33f, 0.11f)), 0.032f)
    }
    co(r, COC.woodDk) { coBox(0.02f, 0.93f, 0.2f, 0.06f, r = 0.01f) }
    co(r, COC.iron) {
        coLine(listOf(coPt(0.58f, 0.115f), coPt(0.58f, 0.17f)), 0.016f)
        coRing(0.58f, 0.185f, 0.018f, 0.018f, 0.012f)
    }
}

private fun WD.steelyardBeam(r: Rect) {
    // chains and the pan, with three apples on it
    co(r, COC.iron) {
        coLine(listOf(coPt(0.8f, 0.215f), coPt(0.66f, 0.6f)), 0.009f)
        coLine(listOf(coPt(0.8f, 0.215f), coPt(0.94f, 0.6f)), 0.009f)
        coLine(listOf(coPt(0.8f, 0.215f), coPt(0.8f, 0.57f)), 0.009f)
    }
    co(r, lg(hex(0xd9473a), hex(0x92231c), start = UP.topLeading, end = UP.bottomTrailing)) {
        coDot(0.72f, 0.555f, 0.05f); coDot(0.8f, 0.545f, 0.05f); coDot(0.88f, 0.56f, 0.048f)
    }
    co(r, COC.woodDk) {
        coLine(listOf(coPt(0.72f, 0.51f), coPt(0.725f, 0.49f)), 0.008f); coLine(listOf(coPt(0.8f, 0.5f), coPt(0.805f, 0.48f)), 0.008f)
        coLine(listOf(coPt(0.88f, 0.515f), coPt(0.885f, 0.495f)), 0.008f)
    }
    co(r, COC.bronzeFill(UP.top, UP.bottom)) {
        move(coPt(0.63f, 0.59f)); quad(coPt(0.97f, 0.59f), coPt(0.8f, 0.7f)); close()
    }
    co(r, COC.bronzeLt) { coLine(listOf(coPt(0.63f, 0.59f), coPt(0.97f, 0.59f)), 0.018f) }
    // the beam, its scale of marks, and the sliding weight
    co(r, COC.bronzeDk) {
        coLine(listOf(coPt(0.17f, 0.2f), coPt(0.84f, 0.2f)), 0.03f)
        coDot(0.17f, 0.2f, 0.024f)
        coRing(0.58f, 0.2f, 0.022f, 0.022f, 0.01f)
    }
    co(r, COC.ivory) {
        for (i in 0 until 9) { val x = 0.22f + i * 0.038f; coLine(listOf(coPt(x, 0.19f), coPt(x, 0.21f)), 0.006f) }
    }
    co(r, COC.iron) {
        coRing(0.32f, 0.235f, 0.016f, 0.022f, 0.009f)
        coLine(listOf(coPt(0.32f, 0.255f), coPt(0.32f, 0.28f)), 0.01f)
    }
    co(r, COC.bronzeFill()) {      // an acorn-shaped weight
        move(coPt(0.32f, 0.28f))
        curve(coPt(0.32f, 0.43f), coPt(0.25f, 0.3f), coPt(0.27f, 0.4f))
        curve(coPt(0.32f, 0.28f), coPt(0.37f, 0.4f), coPt(0.39f, 0.3f))
    }
    co(r, COC.bronzeDk) { coBox(0.285f, 0.275f, 0.07f, 0.03f, r = 0.01f) }
}

private fun lidTop(x: Float): Float = 0.36f - 0.06f * (1 - ((x - 0.41f) / 0.37f).pow(2))
private val straps = listOf(0.15f, 0.41f, 0.67f)

private fun WD.cntStrongbox(r: Rect) {
    co(r, COC.shadow) { coOval(0.0f, 0.89f, 1.0f, 0.1f) }
    co(r, COC.iron) { coBox(0.09f, 0.88f, 0.09f, 0.06f, r = 0.01f); coBox(0.64f, 0.88f, 0.09f, 0.06f, r = 0.01f) }
    co(r, lg(hex(0x8a4526), hex(0x5c2a16))) { coBox(0.06f, 0.44f, 0.7f, 0.46f, r = 0.01f) }
    co(r, lg(hex(0xa1562f), hex(0x74361c))) {
        move(coPt(0.04f, 0.46f)); line(coPt(0.04f, 0.36f))
        quad(coPt(0.78f, 0.36f), coPt(0.41f, 0.24f))
        line(coPt(0.78f, 0.46f)); close()
    }
    // planks
    co(r, Color.Black.copy(alpha = 0.22f)) {
        coLine(listOf(coPt(0.07f, 0.6f), coPt(0.75f, 0.6f)), 0.006f); coLine(listOf(coPt(0.07f, 0.75f), coPt(0.75f, 0.75f)), 0.006f)
    }
    // iron bands and straps
    co(r, lg(COC.ironLt, COC.iron)) {
        coBox(0.03f, 0.44f, 0.76f, 0.035f)
        coBox(0.06f, 0.85f, 0.7f, 0.03f)
        for (x in straps) coLine(listOf(coPt(x, lidTop(x) + 0.008f), coPt(x, 0.9f)), 0.05f, cap = StrokeCap.Butt)
    }
    co(r, hex(0x9a8f84)) {
        for (x in straps) for (j in 0 until 4) {
            val y = 0.5f + j * 0.09f            // stride(from: 0.5, to: 0.86, by: 0.09)
            if (abs(x - 0.41f) > 0.01f || y > 0.62f) coDot(x, y, 0.011f)
        }
        for (j in 0 until 9) coDot(0.08f + j * 0.08f, 0.4575f, 0.008f)     // stride(from: 0.08, to: 0.76, by: 0.08)
    }
    // bronze lock plate
    co(r, COC.bronzeFill()) { coBox(0.345f, 0.48f, 0.13f, 0.13f, r = 0.022f) }
    co(r, hex(0x2a1a10)) {
        coDot(0.41f, 0.525f, 0.017f)
        coPoly(listOf(coPt(0.4f, 0.53f), coPt(0.42f, 0.53f), coPt(0.428f, 0.585f), coPt(0.392f, 0.585f)))
    }
    // a stack of gold coins beside it
    co(r, Fr.gold) { for (i in 0 until 6) coOval(0.78f, 0.9f - i * 0.03f, 0.2f, 0.055f); coOval(0.64f, 0.935f, 0.16f, 0.045f) }
    co(r, COC.bronzeDk) {
        for (i in 0 until 6) coRing(0.88f, 0.9275f - i * 0.03f, 0.1f, 0.0275f, 0.007f)
        coRing(0.72f, 0.9575f, 0.08f, 0.0225f, 0.007f)
    }
    co(r, hex(0xf7dc8a)) { coDot(0.88f, 0.7775f, 0.045f, 0.012f) }
}

private val gromaEnds: List<Pair<Offset, Float>> = listOf(
    coPt(0.27f, 0.145f) to 0.5f, coPt(0.93f, 0.145f) to 0.52f, coPt(0.53f, 0.095f) to 0.45f, coPt(0.67f, 0.195f) to 0.57f)

private fun WD.cntGroma(r: Rect) {
    gromaFrame(r)
    // four plumb lines, each swinging on its own from the end of an arm
    for (i in 0 until 4) {
        val (e, len) = gromaEnds[i]
        motion(r, anchor = Offset(e.x, e.y), art = coRect(r, e.x - 0.04f, e.y - 0.01f, e.x + 0.04f, len + 0.065f), tracks = {
            // the bob drifts ±0.008 sideways: that much of a swing about the arm's end
            val swing = atan(0.008 / (len - e.y)).toDouble()
            listOf(AmbientTrack("transform.rotation.z", 2 * PI / 1.1) { -swing * sin(it * 1.1 + i * 1.7) })
        }) {
            co(r, hex(0x3a2a1a)) { coLine(listOf(e, coPt(e.x, len)), 0.006f) }
            co(r, lg(hex(0x8a8d92), hex(0x4d5054))) {
                val c = coPt(e.x, len + 0.03f)
                coDot(c.x, c.y, 0.022f)
                coPoly(listOf(coPt(c.x - 0.019f, c.y - 0.01f), coPt(c.x, c.y - 0.045f), coPt(c.x + 0.019f, c.y - 0.01f)))
            }
        }
    }
}

private fun WD.gromaFrame(r: Rect) {
    co(r, COC.shadow) { coOval(0.24f, 0.95f, 0.36f, 0.05f) }
    co(r, COC.wood) { coBox(0.402f, 0.13f, 0.036f, 0.825f) }
    co(r, COC.woodLt) { coBox(0.406f, 0.13f, 0.01f, 0.825f) }
    co(r, COC.iron) {
        coPoly(listOf(coPt(0.402f, 0.95f), coPt(0.438f, 0.95f), coPt(0.42f, 0.995f)))
        coLine(listOf(coPt(0.42f, 0.155f), coPt(0.6f, 0.155f)), 0.028f, cap = StrokeCap.Butt)
    }
    co(r, COC.bronze) {
        coBox(0.4f, 0.5f, 0.04f, 0.025f); coBox(0.4f, 0.22f, 0.04f, 0.025f)
        coDot(0.6f, 0.15f, 0.022f)
    }
    // the cross: one arm across, one coming toward us
    co(r, COC.woodDk) { coLine(listOf(coPt(0.53f, 0.095f), coPt(0.67f, 0.195f)), 0.026f) }
    co(r, COC.wood) { coBox(0.26f, 0.131f, 0.68f, 0.028f, r = 0.01f) }
    co(r, COC.woodLt) { coBox(0.27f, 0.133f, 0.66f, 0.008f) }
    co(r, COC.bronzeFill()) {
        for (e in listOf(coPt(0.27f, 0.145f), coPt(0.93f, 0.145f), coPt(0.53f, 0.095f), coPt(0.67f, 0.195f))) coDot(e.x, e.y, 0.017f)
        coDot(0.6f, 0.145f, 0.02f)
    }
}

// MARK: The numeral mosaic, laid in the floor

/**
 * The panel (`min(w, h)` wide, 0.62 of that high, standing on the frame's bottom edge) tipped back
 * by `tilt` degrees about its bottom edge, in perspective — SwiftUI's
 * `.rotation3DEffect(.degrees(tilt), axis: (1, 0, 0), anchor: .bottom, perspective: 0.45)`:
 * the camera sits `max(width, height) / perspective` in front of the panel.
 */
private fun WD.cntMosaic(r: Rect, tilt: Float = 58f) {
    val W = min(r.width, r.height)
    val H = W * 0.62f
    val panel = xywh(r.center.x - W / 2, r.bottom - H, W, H)
    val ax = panel.center.x
    val ay = panel.bottom
    val th = tilt * PI.toFloat() / 180
    val d = max(W, H) / 0.45f
    fun proj(x: Float, y: Float): Offset {
        val dx = x - ax
        val dy = y - ay
        val k = 1 - dy * sin(th) / d          // the far (upper) edge recedes
        return Offset(ax + dx / k, ay + dy * cos(th) / k)
    }
    val dst = listOf(proj(panel.left, panel.top), proj(panel.right, panel.top), proj(panel.right, panel.bottom), proj(panel.left, panel.bottom))
    perspective(panel, dst) { moved(panel.left, panel.top) { mosaicPanel(W, H) } }
}

/** Draws [block] mapped by the projective transform taking `src`'s corners (TL, TR, BR, BL) to `dst`. */
private inline fun WD.perspective(src: Rect, dst: List<Offset>, crossinline block: WD.() -> Unit) {
    if (collect) return           // nothing in it moves
    val m = android.graphics.Matrix()
    val s = floatArrayOf(src.left, src.top, src.right, src.top, src.right, src.bottom, src.left, src.bottom)
    val t = FloatArray(8).also { a -> dst.forEachIndexed { i, q -> a[2 * i] = q.x; a[2 * i + 1] = q.y } }
    m.setPolyToPoly(s, 0, t, 0, 4)
    drawIntoCanvas { cv ->
        cv.nativeCanvas.save()
        cv.nativeCanvas.concat(m)
        block()
        cv.nativeCanvas.restore()
    }
}

private fun WD.mosaicPanel(W: Float, H: Float) {
    val ink = hex(0x2b2421)
    val all = Rect(0f, 0f, W, H)
    fun pad(p: Float) = Rect(p, p, W - p, H - p)
    fill(rectP(all), ink)
    fill(rectP(pad(W * 0.035f)), Fr.marble)
    fill(mosaicTeeth(pad(W * 0.035f)), Fr.frame)
    fill(rectP(pad(W * 0.085f)), ink)
    fill(rectP(pad(W * 0.1f)), hex(0xf3e8cf))
    // corner rosettes
    for (i in 0 until 4) {
        val c = Offset(if (i % 2 == 0) W * 0.16f else W * 0.84f, if (i < 2) H * 0.24f else H * 0.76f)
        rotated(45f, c) { fill(rectP(ctr(c.x, c.y, W * 0.045f, W * 0.045f)), Fr.ochre) }
    }
    // VStack(spacing: 0) { HStack(spacing: W * 0.075) { I V X L }; HStack { C D M } }, centred
    val st = luCinzel(W * 0.15f, bold = true).copy(lineHeight = TextUnit.Unspecified)
    val rows = listOf(listOf("I", "V", "X", "L"), listOf("C", "D", "M"))
    val sizes = rows.map { row -> row.map { c -> tm.measure(c, st, maxLines = 1, softWrap = false, density = Density(1f, 1f)).size } }
    val rowH = sizes.map { row -> row.maxOf { it.height }.toFloat() }
    var y = H / 2 - rowH.sum() / 2
    rows.forEachIndexed { ri, row ->
        val sp = W * 0.075f
        val total = sizes[ri].sumOf { it.width }.toFloat() + sp * (row.size - 1)
        var x = W / 2 - total / 2
        row.forEachIndexed { i, c ->
            val sz = sizes[ri][i]
            text(c, xywh(x - 1f, y, sz.width + 2f, rowH[ri] + 1f), st, if (i % 2 == 0) hex(0x2b2421) else Fr.frame)
            x += sz.width + sp
        }
        y += rowH[ri]
    }
    stroke(mosaicGrid(all), Color.Black.copy(alpha = 0.16f), max(0.4f, W * 0.003f))
}

/** A band of little red squares (a "running tooth" border). */
private fun mosaicTeeth(r: Rect): Path {
    val p = Path()
    val band = r.width * 0.05f
    val s = band * 0.5f
    var x = r.left + s * 0.5f
    while (x < r.right - s) {
        p.addRect(xywh(x, r.top + s * 0.5f, s, s))
        p.addRect(xywh(x, r.bottom - s * 1.5f, s, s))
        x += s * 2
    }
    var y = r.top + s * 2.5f
    while (y < r.bottom - s * 2) {
        p.addRect(xywh(r.left + s * 0.5f, y, s, s))
        p.addRect(xywh(r.right - s * 1.5f, y, s, s))
        y += s * 2
    }
    return p
}

/** The tesserae: a fine grid over the whole panel. */
private fun mosaicGrid(r: Rect): Path {
    val p = Path()
    val n = 46
    val step = r.width / n
    for (i in 1 until n) { val x = r.left + i * step; p.moveTo(x, r.top); p.lineTo(x, r.bottom) }
    var y = r.top + step
    while (y < r.bottom) { p.moveTo(r.left, y); p.lineTo(r.right, y); y += step }
    return p
}

// MARK: Bust of Archimedes

private fun WD.cntArchimedes(r: Rect) {
    val shade = hex(0xa59c88)
    val curl = hex(0xddd4c0)
    co(r, COC.shadow) { coOval(0.2f, 0.95f, 0.6f, 0.05f) }
    // the pedestal, carved with a sphere in a cylinder (the figure on his tomb)
    co(r, Fr.marbleShade) { coBox(0.27f, 0.92f, 0.46f, 0.07f, r = 0.008f); coBox(0.29f, 0.56f, 0.42f, 0.04f, r = 0.008f) }
    co(r, COC.marbleFill) { coBox(0.33f, 0.6f, 0.34f, 0.32f) }
    co(r, shade) {
        stroked(0.008f) {
            addRect(xywh(0.43f, 0.68f, 0.14f, 0.15f))
            addEllipse(xywh(0.43f, 0.685f, 0.14f, 0.14f))
            addEllipse(xywh(0.43f, 0.67f, 0.14f, 0.025f))
        }
    }
    // shoulders and draped cloak
    co(r, COC.marbleFill) {
        move(coPt(0.24f, 0.565f))
        quad(coPt(0.43f, 0.395f), coPt(0.25f, 0.41f))
        line(coPt(0.57f, 0.395f))
        quad(coPt(0.76f, 0.565f), coPt(0.75f, 0.41f))
        close()
    }
    co(r, shade.copy(alpha = 0.8f)) {
        coQuad(coPt(0.62f, 0.41f), coPt(0.5f, 0.47f), coPt(0.38f, 0.56f), 0.01f)
        coQuad(coPt(0.66f, 0.44f), coPt(0.58f, 0.5f), coPt(0.5f, 0.56f), 0.008f)
        coQuad(coPt(0.31f, 0.47f), coPt(0.33f, 0.52f), coPt(0.32f, 0.56f), 0.008f)
    }
    co(r, Fr.marbleShade) { coBox(0.455f, 0.33f, 0.09f, 0.08f) }
    // head
    co(r, COC.marbleFill) { coOval(0.385f, 0.115f, 0.23f, 0.25f) }
    co(r, curl) {
        for (c in listOf(coPt(0.405f, 0.15f), coPt(0.44f, 0.122f), coPt(0.48f, 0.108f), coPt(0.52f, 0.108f), coPt(0.56f, 0.122f), coPt(0.595f, 0.15f),
            coPt(0.39f, 0.195f), coPt(0.61f, 0.195f))) coDot(c.x, c.y, 0.032f)
    }
    co(r, curl) {
        move(coPt(0.392f, 0.25f))
        quad(coPt(0.5f, 0.425f), coPt(0.39f, 0.41f))
        quad(coPt(0.608f, 0.25f), coPt(0.61f, 0.41f))
        quad(coPt(0.392f, 0.25f), coPt(0.5f, 0.34f))
    }
    co(r, shade) {
        // curls in the beard, eyes, brows, nose and mouth
        coQuad(coPt(0.43f, 0.33f), coPt(0.45f, 0.37f), coPt(0.44f, 0.39f), 0.007f)
        coQuad(coPt(0.5f, 0.35f), coPt(0.51f, 0.39f), coPt(0.5f, 0.41f), 0.007f)
        coQuad(coPt(0.57f, 0.33f), coPt(0.55f, 0.37f), coPt(0.56f, 0.39f), 0.007f)
        coLine(listOf(coPt(0.44f, 0.215f), coPt(0.475f, 0.21f)), 0.008f)
        coLine(listOf(coPt(0.525f, 0.21f), coPt(0.56f, 0.215f)), 0.008f)
        coLine(listOf(coPt(0.44f, 0.235f), coPt(0.47f, 0.235f)), 0.009f)
        coLine(listOf(coPt(0.53f, 0.235f), coPt(0.56f, 0.235f)), 0.009f)
        coLine(listOf(coPt(0.5f, 0.235f), coPt(0.492f, 0.28f), coPt(0.505f, 0.285f)), 0.008f)
        coQuad(coPt(0.47f, 0.31f), coPt(0.5f, 0.295f), coPt(0.53f, 0.31f), 0.008f)
    }
}
