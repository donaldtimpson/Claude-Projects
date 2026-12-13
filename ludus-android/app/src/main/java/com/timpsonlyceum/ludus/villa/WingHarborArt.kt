package com.timpsonlyceum.ludus.villa

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.timpsonlyceum.ludus.core.AmbientTrack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

// MARK: - Harbor art (WingHarborArt.swift) — and the small drawing kit the Game Court shares
//
// Every piece is drawn in UNIT coordinates of its own box (0…1 across, 0…1 down), so the same drawing
// serves the room (sized by WingSpot) and the card's picture.

/** `HPPath { p, P in … }` filling the box W × H. */
internal fun hbP(W: Float, H: Float, build: Path.((Float, Float) -> Offset) -> Unit): Path = unitPath(Rect(0f, 0f, W, H), build)

/** `HPPoly(pts:)` filling the box W × H (closed). */
internal fun hbPoly(W: Float, H: Float, vararg pts: Pair<Float, Float>): Path = polyP(Rect(0f, 0f, W, H), *pts)

/** `.hp(W, H, x:, y:, w:, h:)`: a frame (uw, uh) in units of the box, centred at unit point (ux, uy). */
internal fun hbR(W: Float, H: Float, x: Float, y: Float, w: Float, h: Float): Rect = ctr(W * x, H * y, max(0.1f, W * w), max(0.1f, H * h))

/** The whole box. */
internal fun hbAll(W: Float, H: Float): Rect = Rect(0f, 0f, W, H)

/** A stroke with a dash phase (`StrokeStyle(dash:, dashPhase:)`) — the kit's `stroke` has no phase. */
internal fun WD.hbDashStroke(p: Path, c: Color, width: Float, dash: FloatArray, phase: Float, cap: StrokeCap = StrokeCap.Butt) {
    if (collect) return
    drawPath(p, c, style = Stroke(width, cap = cap, pathEffect = PathEffect.dashPathEffect(dash, phase)))
}

/**
 * `.rotation3DEffect(.degrees(deg), axis: (x: 1, y: 0, z: 0), anchor:, perspective:)` on the view framed
 * by [face] (current coordinates): turns it about the horizontal line through `anchor` (positive tips the
 * top away) and projects it with SwiftUI's vanishing distance `max(w, h) / perspective`. The plane maps
 * by a projective matrix fixed by its four corners. (Kit gap: no 3-D transform; not tracked, so nothing
 * inside may move or clip.)
 */
internal fun WD.hbTilt(face: Rect, deg: Float, anchor: Offset, perspective: Float, block: WD.() -> Unit) {
    val ax = face.left + anchor.x * face.width
    val ay = face.top + anchor.y * face.height
    val d = max(face.width, face.height) / perspective
    val th = deg * PI.toFloat() / 180f
    val c = cos(th)
    val s = sin(th)
    fun proj(x: Float, y: Float): Pair<Float, Float> {
        val dy = y - ay
        val z = dy * s                      // toward the viewer
        val k = d / (d - z)
        return Pair(ax + (x - ax) * k, ay + dy * c * k)
    }
    val src = floatArrayOf(face.left, face.top, face.right, face.top, face.right, face.bottom, face.left, face.bottom)
    val dst = FloatArray(8)
    for (i in 0 until 4) {
        val q = proj(src[2 * i], src[2 * i + 1])
        dst[2 * i] = q.first; dst[2 * i + 1] = q.second
    }
    val m = android.graphics.Matrix()
    m.setPolyToPoly(src, 0, dst, 0, 4)
    drawIntoCanvas { it.nativeCanvas.save(); it.nativeCanvas.concat(m) }
    block()
    drawIntoCanvas { it.nativeCanvas.restore() }
}

/** A soft fresco cloud (HPCloud). */
internal fun hbCloud(r: Rect): Path = Path().apply {
    addEllipse(xywh(r.left, r.center.y - r.height * 0.1f, r.width * 0.5f, r.height * 0.6f))
    addEllipse(xywh(r.left + r.width * 0.25f, r.top, r.width * 0.45f, r.height * 0.9f))
    addEllipse(xywh(r.left + r.width * 0.5f, r.center.y - r.height * 0.15f, r.width * 0.5f, r.height * 0.65f))
}

internal object HarC {
    val seaFar = hex(0x8cc0cc)
    val sea = hex(0x5f9fba)
    val seaNear = hex(0x3f7f9e)
    val foam = Color.White.copy(alpha = 0.85f)
    val hull = hex(0x5a3a22)
    val hullDeep = hex(0x3a2414)
    val quay = hex(0xcfb98f)
    val quayCap = hex(0xe3d2ac)
    val quayJoint = hex(0x9c8661)
    val rope = hex(0xb89a62)
    val iron = hex(0x56524b)
    val lead = hex(0x7c7f84)
    val terracotta = hex(0xc0663a)
    val terracottaDeep = hex(0x8e4220)
    val sail = hex(0xf3e6c6)
    val sailShade = hex(0xd9c49a)
}

// MARK: The backdrop: sky, a headland, the sea, a stone mole and the quay

internal object HarborBackdrop {
    const val horizon = 0.36f
    const val quayEdge = 0.66f
}

/** A sine band of the sea's surface broken into short wave strokes (HbRipples), in r. */
private fun hbRipples(r: Rect, y: Float, amp: Float, wave: Float): Path = Path().apply {
    var x = r.left
    moveTo(x, y)
    while (x <= r.right) {
        x += 3f
        lineTo(x, y + amp * sin(x / wave * PI.toFloat() * 2))
    }
}

/** Distant hills on the horizon (HbHeadland), in r. */
private fun hbHeadland(r: Rect, ox: Float, w: Float, base: Float, height: Float): Path = Path().apply {
    moveTo(r.left, base)
    var x = r.left
    while (x <= r.right + 4) {
        val u = ((x - ox) / w).toDouble()
        val hill = 0.75 * exp(-((u - 0.08) / 0.2).pow(2)) + 0.18 + 0.1 * sin(u * 11) + 0.25 * exp(-((u - 1.1) / 0.25).pow(2))
        lineTo(x, base - height * max(0.0, hill).toFloat())
        x += 4f
    }
    lineTo(r.right + 4, base)
    close()
}

internal fun WD.harborBackdrop(w: Float, h: Float) {
    val hz = h * HarborBackdrop.horizon
    val qe = h * HarborBackdrop.quayEdge
    val wide = w * 3
    val cx = w / 2
    // sun and drifting clouds
    val sun = ctr(w * 0.8f, h * 0.1f, w * 0.26f, w * 0.26f)
    fill(circleP(sun), rg(hex(0xfff4cf), hex(0xf6d27a).copy(alpha = 0f), startRadius = w * 0.03f, endRadius = w * 0.13f), sun)
    fill(circleP(ctr(w * 0.8f, h * 0.1f, w * 0.075f, w * 0.075f)), hex(0xfff1c4))
    for (i in 0 until 3) {
        val drift = { t: Double -> (t * 0.006 + i * 0.37) % 1.4 - 0.2 }
        val cr = ctr(drift(0.0).toFloat() * w * 1.2f, h * (0.07f + (i % 2) * 0.07f), w * (0.24f - i * 0.04f), w * 0.075f)
        motion(cr, tracks = {
            listOf(AmbientTrack("transform.translation.x", 1.4 / 0.006) { w * 1.2 * (drift(it) - drift(0.0)) })
        }) { fill(hbCloud(cr), Color.White.copy(alpha = 0.78f)) }
    }
    // gulls
    for (i in 0 until 2) {
        val gx = { t: Double -> (t * 0.018 + i * 0.45) % 1.3 - 0.15 }
        val gr = ctr(gx(0.0).toFloat() * w, h * (0.2f + i * 0.05f) + sin(i.toFloat()) * h * 0.01f, w * 0.045f, w * 0.02f)
        motion(gr, anchor = Offset(0.5f, 0.25f), pad = 0.5f, tracks = {
            listOf(
                AmbientTrack("transform.translation.x", 1.3 / 0.018) { w * (gx(it) - gx(0.0)) },
                AmbientTrack("transform.translation.y", 2 * PI / 0.7) { h * 0.01 * (sin(it * 0.7 + i) - sin(i.toDouble())) },
                // the wings beat
                AmbientTrack("transform.scale.y", 2 * PI / 5) { 1 + 0.5 * sin(it * 5 + i * 2) },
            )
        }) {
            val gp = unitPath(gr) { P ->
                moveTo(P(0f, 0.5f)); quadTo(P(0.5f, 0.55f), P(0.25f, 0f))
                quadTo(P(1f, 0.5f), P(0.75f, 0f))
            }
            stroke(gp, Fr.ink.copy(alpha = 0.55f), max(1f, w * 0.005f), cap = StrokeCap.Round)
        }
    }
    // a far headland with a little white temple
    moved(cx - wide / 2, 0f) {
        val r = Rect(0f, 0f, wide, hz + 2)
        fill(hbHeadland(r, w, w, hz + 1, h * 0.07f), lg(hex(0xa7b696), hex(0x8fa486)), r)
    }
    val tr = ctr(w * 0.075f, hz - h * 0.058f, w * 0.06f, w * 0.04f)
    moved(tr.left, tr.top) { hbTemple(tr.width, tr.height) }
    // the sea, deepening toward the quay
    val sea = ctr(cx, (hz + qe) / 2, wide, qe - hz + 2)
    fill(rectP(sea), lg(HarC.seaFar, HarC.sea, HarC.seaNear), sea)
    fill(rectP(ctr(cx, hz + 0.5f, wide, 1f)), Color.White.copy(alpha = 0.5f))
    // a far sail on the horizon
    val fs = ctr(w * 0.6f, hz - w * 0.01f, w * 0.025f, w * 0.03f)
    motion(fs, tracks = {
        listOf(AmbientTrack("transform.translation.x", 2 * PI / 0.05) { w * 0.02 * sin(it * 0.05) })
    }) {
        fill(polyP(fs, 0.5f to 0f, 0.95f to 0.75f, 0.1f to 0.75f), HarC.sail.copy(alpha = 0.9f))
        fill(rectP(Rect(fs.left, fs.bottom - w * 0.006f, fs.right, fs.bottom)), HarC.hullDeep.copy(alpha = 0.7f))
    }
    // the swell: rows of ripples, larger and slower toward us
    for (i in 0 until 6) {
        val f = i / 5f
        val y = hz + (qe - hz) * (0.1f + 0.82f * f * f * 0.6f + 0.3f * f)
        val amp = h * (0.002f + 0.004f * f)
        val lw = max(0.7f, w * (0.002f + 0.003f * f))
        val band = 2 * amp + 4 * lw
        val br = ctr(cx, y, wide, band)
        // each row of ripples rocks to and fro with the swell, the near ones further and slower
        motion(br, tracks = {
            val period = 5 + 3 * f.toDouble()
            listOf(AmbientTrack("transform.translation.x", period) {
                w * (0.02 + 0.03 * f) * sin(2 * PI * (it / period + i * 0.29))
            })
        }) {
            moved(br.left, br.top) {
                hbDashStroke(hbRipples(Rect(0f, 0f, wide, band), band / 2, amp, w * (0.05f + 0.06f * f)),
                    Color.White.copy(alpha = 0.32f + 0.2f * f), lw,
                    floatArrayOf(w * (0.03f + 0.05f * f), w * (0.05f + 0.07f * f)), (i * 17).toFloat(), StrokeCap.Round)
            }
        }
    }
    // sun glints on the water
    for (i in 0 until 5) {
        val a0 = 0.5 + 0.5 * sin(i * 1.9)
        val gr = ctr(w * (0.7f + 0.05f * (i % 3) - 0.04f * (i / 3)), h * (0.4f + 0.035f * i), w * 0.03f, max(1f, w * 0.004f))
        motion(gr, pad = 0.5f, tracks = {
            listOf(AmbientTrack("opacity", 2 * PI / 1.7) { (0.5 + 0.5 * sin(it * 1.7 + i * 1.9)) / max(0.05, a0) })
        }) { fill(capsuleP(gr), Color.White.copy(alpha = (0.75 * a0).toFloat())) }
    }
    // the stone mole running out to the lighthouse's spot
    val mr = ctr(w * 0.96f, h * 0.505f, w * 0.5f, h * 0.07f)
    moved(mr.left, mr.top) { hbMole(mr.width, mr.height) }
    // the quay: capstones along the edge, then the paving
    moved(cx - wide / 2, 0f) {
        stroke(hbPaving(Rect(0f, 0f, wide, h * 1.6f), w, w, qe, h), HarC.quayJoint.copy(alpha = 0.55f), max(0.6f, w * 0.0025f))
        // (SwiftUI: the capstones' ZStack is only 3w × depth tall, and `.frame(width: wide, height: h)`
        // centres it — so the whole strip sits (h − depth) / 2 lower, below the canvas, as on iOS)
        val depth = h * 0.032f
        moved(0f, (h - depth) / 2) { hbCapstones(w, qe, depth) }
    }
    fill(rectP(ctr(cx, qe - h * 0.003f, wide, max(1f, h * 0.006f))), HarC.seaNear.copy(alpha = 0.9f))
    // mooring bollards and a coil of rope
    for (bx in listOf(0.72f, 0.5f)) {
        val b = ctr(w * bx, qe + h * 0.03f, w * 0.05f, w * 0.06f)
        moved(b.left, b.top) { hbBollard(b.width, b.height) }
    }
    val rc = ctr(w * 0.6f, qe + h * 0.07f, w * 0.08f, w * 0.04f)
    moved(rc.left, rc.top) { hbRopeCoil(rc.width, rc.height) }
}

private fun WD.hbTemple(W: Float, H: Float) {
    fill(hbPoly(W, H, 0.05f to 0.38f, 0.5f to 0f, 0.95f to 0.38f), Fr.marble)
    for (i in 0 until 4) fill(rectP(hbR(W, H, 0.15f + i * 0.233f, 0.68f, 0.1f, 0.5f)), Fr.marble)
    fill(rectP(hbR(W, H, 0.5f, 0.96f, 1f, 0.08f)), Fr.marbleShade)
}

private fun WD.hbMole(W: Float, H: Float) {
    // top surface and the sea-facing side
    fill(hbPoly(W, H, 0.04f to 0.2f, 1f to 0.2f, 1f to 0.55f, 0f to 0.55f), HarC.quayCap)
    fill(hbPoly(W, H, 0f to 0.55f, 1f to 0.55f, 1f to 1f, 0.02f to 1f), hex(0xa9946c))
    val joints = hbP(W, H) { P ->
        for (i in 0 until 9) { val x = 0.03f + i * 0.12f; moveTo(P(x, 0.55f)); lineTo(P(x + 0.01f, 1f)) }
        for (i in 0 until 9) { val x = 0.09f + i * 0.12f; moveTo(P(x, 0.2f)); lineTo(P(x, 0.55f)) }
        moveTo(P(0f, 0.55f)); lineTo(P(1f, 0.55f))
    }
    stroke(joints, HarC.quayJoint.copy(alpha = 0.8f), max(0.5f, W * 0.005f))
    fill(rectP(hbR(W, H, 0.5f, 1f, 1f, 0.06f)), Color.White.copy(alpha = 0.6f))
}

/** The quay paving: courses getting deeper toward us, joints running back to a vanishing point. */
private fun hbPaving(r: Rect, ox: Float, w: Float, top: Float, h: Float): Path {
    val p = Path()
    val rows = listOf(0.035f, 0.1f, 0.19f, 0.3f, 0.45f, 0.65f)
    val vx = ox + w * 0.5f
    val vy = top - h * 0.5f
    var prev = top + h * 0.032f
    for ((k, d) in rows.withIndex()) {
        val y = top + h * d
        p.moveTo(r.left, y); p.lineTo(r.right, y)
        // staggered joints between prev and y, aimed at the vanishing point
        val n = 26
        for (i in 0 until n) {
            val u = (i + (if (k % 2 == 0) 0f else 0.5f)) / n * 3 - 1
            val xb = ox + u * w
            val t0 = (prev - vy) / (y - vy)
            p.moveTo(vx + (xb - vx) * t0, prev); p.lineTo(xb, y)
        }
        prev = y
    }
    return p
}

/** The capstones along the quay's edge (drawn in the 3w-wide strip's own coordinates). */
private fun WD.hbCapstones(w: Float, top: Float, depth: Float) {
    val band = xywh(0f, top, w * 3, depth)
    fill(rectP(band), lg(HarC.quayCap, hex(0xd6c39c)), band)
    for (i in 0 until 30) {
        fill(rectP(xywh(i * w * 0.1f + w * 0.03f, top, max(0.6f, w * 0.003f), depth)), HarC.quayJoint.copy(alpha = 0.7f))
    }
    fill(rectP(xywh(0f, top + depth, w * 3, max(0.6f, w * 0.003f))), HarC.quayJoint.copy(alpha = 0.6f))
}

private fun WD.hbBollard(W: Float, H: Float) {
    fill(ellipseP(hbR(W, H, 0.55f, 0.92f, 1f, 0.18f)), Color.Black.copy(alpha = 0.15f))
    val body = hbR(W, H, 0.5f, 0.55f, 0.55f, 0.8f)
    fill(capsuleP(body), hlg(hex(0x8a7b62), hex(0x5d5140)), body)
    fill(ellipseP(hbR(W, H, 0.5f, 0.2f, 0.7f, 0.22f)), hex(0xa3937a))
    fill(rectP(hbR(W, H, 0.5f, 0.55f, 0.6f, 0.1f)), HarC.rope)
}

private fun WD.hbRopeCoil(W: Float, H: Float) {
    for (i in 0 until 3) {
        stroke(ellipseP(hbR(W, H, 0.5f, 0.6f - i * 0.12f, 0.9f - i * 0.2f, 0.6f - i * 0.1f)),
            if (i % 2 == 0) HarC.rope else hex(0x9c7f4c), max(1f, W * 0.09f))
    }
}

/**
 * Where a floating thing meets the sea (HbAfloat): its drawing is cut off at the waterline and a foam
 * lip with a little translucent swell sits over the cut.
 */
private fun WD.hbAfloat(W: Float, H: Float, t: Double, top: Float, art: WD.() -> Unit) {
    clipped(Rect(0f, 0f, W, H * (top + 0.012f))) { art() }
    val swell = hbP(W, H) { P ->
        moveTo(P(0.02f, top + 0.012f))
        var x = 0.02
        while (x <= 0.98) { lineTo(P(x.toFloat(), top + 0.012f * sin(x * 18 + t * 2).toFloat())); x += 0.02 }
        lineTo(P(0.98f, top + 0.04f)); quadTo(P(0.02f, top + 0.04f), P(0.5f, top + 0.06f))
        close()
    }
    fill(swell, lg(HarC.sea.copy(alpha = 0.8f), HarC.sea.copy(alpha = 0f)), hbAll(W, H))
    val foam = hbP(W, H) { P ->
        moveTo(P(0.06f, top))
        var x = 0.06
        while (x <= 0.94) { lineTo(P(x.toFloat(), top + 0.012f * sin(x * 18 + t * 2).toFloat())); x += 0.02 }
    }
    stroke(foam, HarC.foam, max(1f, W * 0.012f), cap = StrokeCap.Round)
}

// MARK: Items

/** Which drawing a harbor item is, in its box W × H. */
internal fun WD.harborArt(id: String, W: Float, H: Float) {
    when (id) {
        "har_nets" -> hbNets(W, H)
        "har_anchor" -> hbAnchor(W, H)
        "har_amphora" -> hbAmphorae(W, H)
        "har_boat" -> hbBoat(W, H)
        "har_dolphin" -> hbDolphins(W, H)
        "har_map" -> hbMapTable(W, H)
        "har_lighthouse" -> hbLighthouse(W, H)
        "har_ship" -> hbShip(W, H)
    }
}

/** A Roman merchant ship (corbita). */
private fun WD.hbShip(W: Float, H: Float) = hbAfloat(W, H, 0.0, 0.9f) { hbHull(W, H) }

private fun WD.hbHull(W: Float, H: Float) {
    val all = hbAll(W, H)
    // stays
    stroke(hbP(W, H) { P ->
        moveTo(P(0.52f, 0.07f)); lineTo(P(0.95f, 0.47f))
        moveTo(P(0.52f, 0.07f)); lineTo(P(0.12f, 0.5f))
        moveTo(P(0.52f, 0.1f)); lineTo(P(0.3f, 0.66f))
        moveTo(P(0.52f, 0.1f)); lineTo(P(0.74f, 0.66f))
    }, Fr.ink.copy(alpha = 0.45f), max(0.5f, W * 0.004f))
    // mast and pennant
    fill(rectP(hbR(W, H, 0.52f, 0.39f, 0.022f, 0.64f)), HarC.hullDeep)
    fill(polyP(hbR(W, H, 0.56f, 0.06f, 0.08f, 0.035f), 0f to 0f, 1f to 0.5f, 0f to 1f), Fr.frame)
    // the main sail
    val sail = hbP(W, H) { P ->
        moveTo(P(0.25f, 0.13f))
        quadTo(P(0.79f, 0.13f), P(0.52f, 0.10f))
        quadTo(P(0.76f, 0.56f), P(0.84f, 0.34f))
        quadTo(P(0.28f, 0.56f), P(0.52f, 0.62f))
        quadTo(P(0.25f, 0.13f), P(0.2f, 0.34f))
        close()
    }
    fill(sail, hlg(HarC.sail, HarC.sailShade), all)
    // brail lines and a red band
    stroke(hbP(W, H) { P ->
        for (i in 1 until 6) { val x = 0.25f + i * 0.09f; moveTo(P(x, 0.13f)); quadTo(P(x + 0.005f, 0.57f), P(x + 0.015f, 0.36f)) }
    }, Fr.ochre.copy(alpha = 0.6f), max(0.5f, W * 0.004f))
    stroke(hbP(W, H) { P -> moveTo(P(0.265f, 0.47f)); quadTo(P(0.775f, 0.47f), P(0.52f, 0.52f)) },
        Fr.frame.copy(alpha = 0.85f), max(1f, W * 0.025f))
    // yard
    stroke(hbP(W, H) { P -> moveTo(P(0.22f, 0.135f)); quadTo(P(0.82f, 0.135f), P(0.52f, 0.1f)) },
        HarC.hullDeep, max(1f, W * 0.016f), cap = StrokeCap.Round)
    // artemon: the foremast leaning over the bow, with its small sail
    stroke(hbP(W, H) { P -> moveTo(P(0.84f, 0.7f)); lineTo(P(0.97f, 0.42f)) }, HarC.hullDeep, max(1f, W * 0.014f), cap = StrokeCap.Round)
    val fore = hbPoly(W, H, 0.86f to 0.46f, 0.99f to 0.43f, 0.97f to 0.58f, 0.86f to 0.6f)
    fill(fore, HarC.sail); stroke(fore, HarC.sailShade, 0.8f)
    // stern cabin with a tiled roof
    fill(rectP(hbR(W, H, 0.24f, 0.665f, 0.15f, 0.07f)), Fr.stucco)
    fill(hbPoly(W, H, 0.15f to 0.635f, 0.33f to 0.635f, 0.31f to 0.6f, 0.17f to 0.6f), Fr.tile)
    // hull
    val hull = hbP(W, H) { P ->
        moveTo(P(0.12f, 0.69f))
        quadTo(P(0.9f, 0.67f), P(0.5f, 0.77f))
        quadTo(P(0.88f, 0.86f), P(0.84f, 0.76f))
        lineTo(P(0.95f, 0.89f))
        lineTo(P(0.82f, 0.93f))
        quadTo(P(0.2f, 0.93f), P(0.5f, 1.0f))
        quadTo(P(0.12f, 0.69f), P(0.07f, 0.86f))
        close()
    }
    fill(hull, lg(HarC.hull, HarC.hullDeep), all)
    // planking and the painted wale
    stroke(hbP(W, H) { P ->
        moveTo(P(0.15f, 0.8f)); quadTo(P(0.86f, 0.79f), P(0.5f, 0.88f))
        moveTo(P(0.18f, 0.87f)); quadTo(P(0.86f, 0.87f), P(0.5f, 0.94f))
    }, Color.Black.copy(alpha = 0.25f), max(0.5f, W * 0.004f))
    stroke(hbP(W, H) { P -> moveTo(P(0.13f, 0.725f)); quadTo(P(0.88f, 0.705f), P(0.5f, 0.81f)) }, Fr.ochre, max(1f, W * 0.02f))
    stroke(hbP(W, H) { P -> moveTo(P(0.14f, 0.755f)); quadTo(P(0.87f, 0.74f), P(0.5f, 0.84f)) }, Fr.frame, max(1f, W * 0.012f))
    // the eye on the bow
    fill(ellipseP(hbR(W, H, 0.835f, 0.785f, 0.05f, 0.03f)), Color.White)
    fill(circleP(hbR(W, H, 0.84f, 0.785f, 0.022f, 0.022f)), Fr.ink)
    // swan-neck sternpost
    stroke(hbP(W, H) { P ->
        moveTo(P(0.14f, 0.72f)); quadTo(P(0.06f, 0.53f), P(0.04f, 0.68f))
        quadTo(P(0.15f, 0.47f), P(0.07f, 0.42f))
    }, Fr.ochre, max(1f, W * 0.028f), cap = StrokeCap.Round)
    fill(circleP(hbR(W, H, 0.155f, 0.475f, 0.04f, 0.04f)), Fr.ochre)
    fill(hbPoly(W, H, 0.168f to 0.462f, 0.21f to 0.478f, 0.168f to 0.49f), Fr.gold)
    fill(circleP(hbR(W, H, 0.158f, 0.47f, 0.012f, 0.012f)), Fr.ink)
    // steering oar
    stroke(hbP(W, H) { P -> moveTo(P(0.23f, 0.72f)); lineTo(P(0.15f, 0.93f)) }, Fr.trunk, max(1f, W * 0.014f), cap = StrokeCap.Round)
    val blade = ctr(W * 0.145f, H * 0.92f, W * 0.035f, H * 0.09f)
    rotated(12f, blade.center) { fill(capsuleP(blade), Fr.trunk) }
}

/** A small rowing boat with its oars shipped, moored at the quay. */
private fun WD.hbBoat(W: Float, H: Float) = hbAfloat(W, H, 1.0, 0.8f) { hbBoatBody(W, H) }

private fun WD.hbBoatBody(W: Float, H: Float) {
    val oar = hex(0xb08850)
    // oars resting across the boat
    stroke(hbP(W, H) { P ->
        moveTo(P(0.22f, 0.42f)); lineTo(P(0.72f, 0.66f))
        moveTo(P(0.8f, 0.44f)); lineTo(P(0.3f, 0.66f))
    }, oar, max(1f, W * 0.025f), cap = StrokeCap.Round)
    val b1 = ctr(W * 0.21f, H * 0.42f, W * 0.12f, H * 0.05f)
    rotated(26f, b1.center) { fill(capsuleP(b1), oar) }
    val b2 = ctr(W * 0.81f, H * 0.43f, W * 0.12f, H * 0.05f)
    rotated(-26f, b2.center) { fill(capsuleP(b2), oar) }
    // hull, rising at both ends
    val hull = hbP(W, H) { P ->
        moveTo(P(0.04f, 0.52f))
        quadTo(P(0.96f, 0.5f), P(0.5f, 0.7f))
        quadTo(P(0.8f, 0.84f), P(0.92f, 0.76f))
        quadTo(P(0.2f, 0.84f), P(0.5f, 0.9f))
        quadTo(P(0.04f, 0.52f), P(0.08f, 0.76f))
        close()
    }
    fill(hull, lg(hex(0x4d8590), hex(0x2f5c66)), hbAll(W, H))
    stroke(hbP(W, H) { P -> moveTo(P(0.05f, 0.54f)); quadTo(P(0.95f, 0.52f), P(0.5f, 0.72f)) }, Fr.ochre, max(1f, W * 0.03f))
    stroke(hbP(W, H) { P -> moveTo(P(0.12f, 0.7f)); quadTo(P(0.88f, 0.69f), P(0.5f, 0.82f)) }, Color.Black.copy(alpha = 0.22f), max(0.5f, W * 0.008f))
    // an eye at the bow, as on the big ships
    fill(circleP(hbR(W, H, 0.86f, 0.6f, 0.05f, 0.05f)), Color.White)
    fill(circleP(hbR(W, H, 0.865f, 0.6f, 0.025f, 0.025f)), Fr.ink)
}

/** Two dolphins taking turns to leap out of the swell. */
private fun WD.hbDolphins(W: Float, H: Float) = hbAfloat(W, H, 2.0, 0.84f) { hbPod(W, H) }

/** At rest the pair hang mid-leap; in a room they take turns to leap. */
private fun WD.hbPod(W: Float, H: Float) {
    for (i in 0 until 2) {
        val x0 = if (i == 0) 0.12 else 0.42
        val rx = if (i == 0) 0.3 else 0.7
        val ry = if (i == 0) 0.5 else 0.6
        val tilt = if (i == 0) -20.0 else 25.0
        val ph = { t: Double -> (t * 0.22 + i * 0.5) % 1.0 }
        val q = { t: Double -> min(1.0, ph(t) / 0.42) }      // the leap takes the first 42% of the cycle
        val r = ctr(W * rx.toFloat(), H * ry.toFloat(), W * 0.4f, W * 0.24f)
        motion(r, pad = 0.25f, art = r.inflate(W * 0.12f), tracks = {
            listOf(
                AmbientTrack("transform.translation.x", 1 / 0.22) { W * (x0 + 0.42 * q(it) - rx) },
                AmbientTrack("transform.translation.y", 1 / 0.22) { H * (0.82 - 0.55 * sin(PI * q(it)) - ry) },
                AmbientTrack("transform.rotation.z", 1 / 0.22) { (-35 + 70 * q(it) - tilt) * PI / 180 },
                AmbientTrack("opacity", 1 / 0.22) { if (ph(it) < 0.42) 1.0 else 0.0 },
            )
        }) { rotated(tilt.toFloat(), r.center) { hbDolphin(r) } }
        // splash rings where it dives in
        val sr = ctr(W * (x0 + 0.42).toFloat(), H * 0.86f, W * 0.35f, H * 0.08f)
        val lw = max(0.8f, W * 0.012f)
        motion(sr, showsAtRest = false, art = sr.inflate(lw), tracks = {
            val rr = { t: Double -> max(0.0, (ph(t) - 0.42) / 0.58) }
            listOf(
                AmbientTrack("transform.scale.x", 1 / 0.22) { (0.1 + 0.25 * rr(it)) / 0.35 },
                AmbientTrack("transform.scale.y", 1 / 0.22) { (0.03 + 0.05 * rr(it)) / 0.08 },
                AmbientTrack("opacity", 1 / 0.22) { if (ph(it) < 0.42) 0.0 else 1 - rr(it) },
            )
        }) { stroke(ellipseP(sr), Color.White.copy(alpha = 0.8f), lw) }
    }
}

/** One dolphin in the fresco style, facing right, in r. */
private fun WD.hbDolphin(r: Rect) {
    val back = hex(0x3f5f78)
    val backLt = hex(0x6f93ab)
    val belly = hex(0xe4ece8)
    val skin = LinearInk(listOf(back, backLt, belly, belly), UP.top, UP.bottom, listOf(0.15f, 0.5f, 0.6f, 1f))
    fill(hbDolphinPart("dorsal", r), back)
    fill(hbDolphinPart("flukes", r), back)
    fill(hbDolphinPart("body", r), skin, r)
    stroke(hbDolphinPart("body", r), hex(0x2a3f50).copy(alpha = 0.55f), 0.7f)
    fill(hbDolphinPart("flipper", r), hex(0x4d6e86))
    stroke(hbDolphinPart("shine", r), Color.White.copy(alpha = 0.45f), 1.2f, cap = StrokeCap.Round)
    stroke(hbDolphinPart("mouth", r), hex(0x2a3f50).copy(alpha = 0.7f), 0.8f, cap = StrokeCap.Round)
    fill(hbDolphinPart("eye", r), hex(0x1d2a33))
}

private fun hbDolphinPart(kind: String, r: Rect): Path {
    fun u(x: Float, y: Float) = Offset(r.left + x * r.width, r.top + y * r.height)
    val p = Path()
    when (kind) {
        "body" -> {
            p.moveTo(u(0.1f, 0.5f))
            p.curveTo(u(0.76f, 0.34f), u(0.3f, 0.24f), u(0.58f, 0.16f))
            p.quadTo(u(0.86f, 0.47f), u(0.84f, 0.38f))
            p.quadTo(u(0.99f, 0.52f), u(0.93f, 0.48f))
            p.quadTo(u(0.86f, 0.6f), u(0.96f, 0.6f))
            p.curveTo(u(0.1f, 0.58f), u(0.6f, 0.82f), u(0.3f, 0.74f))
            p.close()
        }
        "dorsal" -> {
            p.moveTo(u(0.54f, 0.26f))
            p.quadTo(u(0.37f, 0.03f), u(0.47f, 0.08f))
            p.quadTo(u(0.36f, 0.32f), u(0.41f, 0.18f))
            p.close()
        }
        "flukes" -> {
            p.moveTo(u(0.14f, 0.5f))
            p.quadTo(u(0.0f, 0.3f), u(0.08f, 0.36f))
            p.quadTo(u(0.07f, 0.54f), u(0.08f, 0.46f))
            p.quadTo(u(0.0f, 0.78f), u(0.08f, 0.64f))
            p.quadTo(u(0.14f, 0.58f), u(0.08f, 0.72f))
            p.close()
        }
        "flipper" -> {
            p.moveTo(u(0.64f, 0.64f))
            p.quadTo(u(0.5f, 0.86f), u(0.62f, 0.78f))
            p.quadTo(u(0.54f, 0.65f), u(0.5f, 0.72f))
            p.close()
        }
        "shine" -> { p.moveTo(u(0.3f, 0.36f)); p.quadTo(u(0.66f, 0.27f), u(0.48f, 0.26f)) }
        "mouth" -> { p.moveTo(u(0.88f, 0.555f)); p.quadTo(u(0.98f, 0.53f), u(0.93f, 0.56f)) }
        "eye" -> p.addEllipse(xywh(r.left + 0.79f * r.width - r.height * 0.035f, r.top + 0.46f * r.height - r.height * 0.035f,
            r.height * 0.07f, r.height * 0.07f))
    }
    return p
}

/** A little Pharos: square tower, octagonal storey, round lantern and the fire on top. */
private fun hbFlick(t: Double): Double = sin(t * 11) * 0.5 + sin(t * 17) * 0.5

private fun WD.hbLighthouse(W: Float, H: Float) {
    val stone = hlg(Fr.marble, Fr.marbleShade)
    val all = hbAll(W, H)
    // glow
    val g = ctr(W * 0.5f, H * 0.08f, W * 0.5f, H * 0.5f)
    motion(g, tracks = { listOf(AmbientTrack("transform.scale", 2 * PI) { 1 + 0.1 * hbFlick(it) }) }) {
        fill(circleP(g), rg(hex(0xffd27a).copy(alpha = 0.75f), hex(0xffb347).copy(alpha = 0f), endRadius = W * 0.2f), g)
    }
    // plinth and the square tower
    fill(rectP(hbR(W, H, 0.5f, 0.955f, 0.78f, 0.09f)), Fr.marbleShade)
    val base = hbR(W, H, 0.5f, 0.89f, 0.66f, 0.05f)
    fill(rectP(base), stone, base)
    fill(hbPoly(W, H, 0.27f to 0.87f, 0.73f to 0.87f, 0.67f to 0.45f, 0.33f to 0.45f), stone, all)
    for (r in 0 until 3) for (c in 0 until 2) {
        fill(rrectP(hbR(W, H, 0.43f + c * 0.14f, 0.53f + r * 0.12f, 0.05f, 0.06f), W * 0.01f), Fr.ink.copy(alpha = 0.7f))
    }
    fill(rectP(hbR(W, H, 0.5f, 0.445f, 0.42f, 0.025f)), Fr.ochre)
    // octagonal storey (three faces show)
    fill(hbPoly(W, H, 0.37f to 0.43f, 0.63f to 0.43f, 0.61f to 0.26f, 0.39f to 0.26f), stone, all)
    stroke(hbP(W, H) { P -> moveTo(P(0.45f, 0.26f)); lineTo(P(0.445f, 0.43f)); moveTo(P(0.55f, 0.26f)); lineTo(P(0.555f, 0.43f)) },
        Fr.marbleShade, max(0.5f, W * 0.008f))
    fill(rrectP(hbR(W, H, 0.5f, 0.34f, 0.04f, 0.06f), W * 0.01f), Fr.ink.copy(alpha = 0.7f))
    fill(rectP(hbR(W, H, 0.5f, 0.255f, 0.3f, 0.02f)), Fr.ochre)
    // round lantern on little columns
    fill(rectP(hbR(W, H, 0.5f, 0.2f, 0.18f, 0.1f)), Fr.marbleShade)
    for (i in 0 until 3) fill(rectP(hbR(W, H, 0.43f + i * 0.07f, 0.2f, 0.025f, 0.1f)), Fr.marble)
    fill(rectP(hbR(W, H, 0.5f, 0.145f, 0.22f, 0.018f)), Fr.ochre)
    // the fire
    val fire = hbR(W, H, 0.5f, 0.1f, 0.14f, 0.1f)
    motion(all, anchor = Offset(0.5f, 0.15f), art = fire.inflate(W * 0.04f), tracks = {
        listOf(
            AmbientTrack("transform.scale.x", 2 * PI) { 1 + 0.07 * hbFlick(it) },
            AmbientTrack("transform.scale.y", 2 * PI) { 1 + 0.15 * hbFlick(it) },
        )
    }) {
        fill(ellipseP(fire), hex(0xe8562a))
        fill(ellipseP(hbR(W, H, 0.5f, 0.11f, 0.08f, 0.07f)), hex(0xffc94a))
        fill(ellipseP(hbR(W, H, 0.5f, 0.12f, 0.035f, 0.035f)), hex(0xfff3c0))
    }
}

/** A map table: a parchment map of Mare Nostrum on a wooden table, with a scroll. */
private fun WD.hbMapTable(W: Float, H: Float) {
    val wood = lg(hex(0x8a5a34), hex(0x5e3a1f))
    val all = hbAll(W, H)
    fill(ellipseP(hbR(W, H, 0.5f, 0.97f, 0.9f, 0.07f)), Color.Black.copy(alpha = 0.14f))
    // legs (back pair, then front)
    fill(rectP(hbR(W, H, 0.2f, 0.76f, 0.04f, 0.3f)), hex(0x4e3019))
    fill(rectP(hbR(W, H, 0.8f, 0.76f, 0.04f, 0.3f)), hex(0x4e3019))
    fill(hbPoly(W, H, 0.09f to 0.62f, 0.16f to 0.62f, 0.14f to 0.97f, 0.1f to 0.97f), wood, all)
    fill(hbPoly(W, H, 0.84f to 0.62f, 0.91f to 0.62f, 0.9f to 0.97f, 0.86f to 0.97f), wood, all)
    // table top: surface and front edge
    fill(hbPoly(W, H, 0.12f to 0.34f, 0.88f to 0.34f, 0.98f to 0.58f, 0.02f to 0.58f), hex(0x9a6a3e))
    val edge = hbR(W, H, 0.5f, 0.61f, 0.96f, 0.06f)
    fill(rectP(edge), wood, edge)
    // the map, lying on the table
    val mr = ctr(W * 0.5f, H * 0.46f, W * 0.8f, H * 0.34f)
    hbTilt(mr, 32f, UP.center, 0.7f) { moved(mr.left, mr.top) { hbMedMap(mr.width, mr.height) } }
    // a rolled scroll
    val sc = ctr(W * 0.24f, H * 0.59f, W * 0.3f, H * 0.045f)
    rotated(-4f, sc.center) { fill(capsuleP(sc), Fr.parchment); stroke(capsuleP(sc), Fr.stuccoShade, 0.8f) }
    fill(circleP(ctr(W * 0.385f, H * 0.58f, H * 0.045f, H * 0.045f)), Fr.stuccoShade)
}

/** The map itself: Mare Nostrum, with Italy's boot in the middle and Rome marked in red. */
private fun WD.hbMedMap(W: Float, H: Float) {
    val land = hex(0xdcc58e)
    val all = hbAll(W, H)
    fill(rectP(all), Fr.parchment)
    fill(rectP(all), hex(0x76aec4))
    fill(hbPoly(W, H, 0f to 0f, 1f to 0f, 1f to 0.24f, 0.88f to 0.3f, 0.82f to 0.255f, 0.77f to 0.27f, 0.74f to 0.405f, 0.7f to 0.33f,
        0.68f to 0.27f, 0.64f to 0.195f, 0.58f to 0.105f, 0.56f to 0.135f, 0.6f to 0.225f, 0.65f to 0.285f, 0.63f to 0.323f,
        0.6f to 0.292f, 0.585f to 0.367f, 0.555f to 0.352f, 0.55f to 0.285f, 0.48f to 0.203f, 0.44f to 0.143f, 0.38f to 0.143f,
        0.32f to 0.188f, 0.24f to 0.203f, 0.2f to 0.277f, 0.16f to 0.338f, 0.08f to 0.367f, 0f to 0.352f), land)
    fill(hbPoly(W, H, 0f to 0.656f, 0.08f to 0.624f, 0.2f to 0.656f, 0.4f to 0.672f, 0.5f to 0.632f, 0.52f to 0.688f, 0.58f to 0.736f,
        0.66f to 0.808f, 0.72f to 0.752f, 0.82f to 0.768f, 0.9f to 0.784f, 0.95f to 0.744f, 1f to 0.64f, 1f to 1f, 0f to 1f), land)
    fill(hbPoly(W, H, 0.545f to 0.41f, 0.6f to 0.39f, 0.585f to 0.45f), land)                // Sicily
    fill(ellipseP(hbR(W, H, 0.455f, 0.26f, 0.03f, 0.14f)), land)                                // Corsica & Sardinia
    fill(capsuleP(hbR(W, H, 0.78f, 0.53f, 0.07f, 0.035f)), land)                                // Crete
    stroke(rectP(all), Fr.ink.copy(alpha = 0.7f), max(0.8f, W * 0.012f))
    fill(circleP(hbR(W, H, 0.5f, 0.22f, 0.04f, 0.1f)), Fr.frame)                               // Rome
    // a tiny ship on the sea lane
    fill(hbPoly(W, H, 0.3f to 0.5f, 0.37f to 0.5f, 0.355f to 0.55f, 0.315f to 0.55f), HarC.hullDeep)
    fill(hbPoly(W, H, 0.32f to 0.39f, 0.35f to 0.39f, 0.35f to 0.49f, 0.32f to 0.49f), Color.White)
}

/** Fishing nets hung to dry between two poles, cork floats along the top, and a basket of the catch. */
private fun WD.hbNets(W: Float, H: Float) {
    val net = hbP(W, H) { P ->
        moveTo(P(0.12f, 0.16f))
        quadTo(P(0.88f, 0.16f), P(0.5f, 0.34f))
        lineTo(P(0.84f, 0.66f))
        quadTo(P(0.62f, 0.7f), P(0.74f, 0.62f))
        quadTo(P(0.38f, 0.72f), P(0.5f, 0.8f))
        quadTo(P(0.16f, 0.68f), P(0.26f, 0.64f))
        close()
    }
    // poles
    fill(rectP(hbR(W, H, 0.1f, 0.55f, 0.04f, 0.88f)), Fr.trunk)
    fill(rectP(hbR(W, H, 0.9f, 0.55f, 0.04f, 0.88f)), Fr.trunk)
    // the net: a mesh of crossing cords
    fill(net, HarC.rope.copy(alpha = 0.18f))
    val mesh = hbP(W, H) { P ->
        for (i in -8 until 14) { val x = i * 0.07f; moveTo(P(x, 0.1f)); lineTo(P(x + 0.6f, 0.8f)) }
        for (i in -8 until 20) { val x = i * 0.07f; moveTo(P(x, 0.1f)); lineTo(P(x - 0.6f, 0.8f)) }
    }
    clipped(net) { stroke(mesh, HarC.rope, max(0.6f, W * 0.008f)) }
    stroke(net, hex(0x8a6d3f), max(0.8f, W * 0.012f))
    // cork floats along the head rope, lead sinkers along the foot
    for (i in 0 until 6) {
        val u = 0.2f + i * 0.12f
        val y = 0.16f + 0.18f * 4 * u * (1 - u) * 0.5f
        val e = hbR(W, H, u, y + 0.005f, 0.07f, 0.045f)
        fill(ellipseP(e), Fr.ochre); stroke(ellipseP(e), Fr.trunk, 0.6f)
    }
    for (i in 0 until 4) {
        fill(circleP(hbR(W, H, 0.24f + i * 0.17f, 0.7f + (if (i == 1 || i == 2) 0.035f else 0f), 0.035f, 0.035f)), HarC.lead)
    }
    // a basket of fish
    val b = hbR(W, H, 0.68f, 0.85f, 0.42f, 0.3f)
    moved(b.left, b.top) { hbFishBasket(b.width, b.height) }
}

private fun WD.hbFishBasket(W: Float, H: Float) {
    // fish heads and tails poking out
    for (i in 0 until 3) {
        val x = 0.3f + i * 0.2f
        val f = ctr(W * x, H * 0.26f, W * 0.34f, H * 0.16f)
        rotated((i - 1) * -28f, f.center) { fill(ellipseP(f), lg(hex(0xdfe6ea), hex(0x8fa4b0)), f) }
    }
    fill(circleP(hbR(W, H, 0.18f, 0.24f, 0.03f, 0.04f)), Fr.ink)
    fill(hbPoly(W, H, 0.86f to 0.06f, 0.96f to 0.0f, 0.93f to 0.14f), hex(0x8fa4b0))
    // basket
    fill(hbPoly(W, H, 0.06f to 0.3f, 0.94f to 0.3f, 0.82f to 0.98f, 0.18f to 0.98f), lg(hex(0xc9a062), hex(0x9a7038)), hbAll(W, H))
    stroke(hbP(W, H) { P ->
        for (i in 1 until 4) {
            val y = 0.3f + i * 0.17f
            moveTo(P(0.06f + 0.12f * (y - 0.3f) / 0.68f * 1.0f, y)); lineTo(P(0.94f - 0.12f * (y - 0.3f) / 0.68f, y))
        }
        for (i in 1 until 7) { val x = 0.06f + i * 0.126f; moveTo(P(x, 0.3f)); lineTo(P(0.18f + (x - 0.06f) * 0.64f / 0.88f, 0.98f)) }
    }, hex(0x7a5426).copy(alpha = 0.7f), max(0.5f, W * 0.012f))
    fill(capsuleP(hbR(W, H, 0.5f, 0.3f, 0.94f, 0.08f)), hex(0xb08850))
}

/** A Roman anchor: an iron shank and curved arms, with the heavy lead stock across the top. */
private fun WD.hbAnchor(W: Float, H: Float) {
    val iron = hlg(hex(0x77736a), HarC.iron)
    fill(ellipseP(hbR(W, H, 0.5f, 0.95f, 0.8f, 0.08f)), Color.Black.copy(alpha = 0.15f))
    rotated(-8f, Offset(W / 2, H)) {
        // ring
        stroke(circleP(hbR(W, H, 0.5f, 0.1f, 0.14f, 0.14f)), HarC.iron, max(1f, W * 0.04f))
        // shank
        val shank = hbR(W, H, 0.5f, 0.5f, 0.08f, 0.76f)
        fill(rectP(shank), iron, shank)
        // arms
        stroke(hbP(W, H) { P -> moveTo(P(0.14f, 0.58f)); quadTo(P(0.86f, 0.58f), P(0.5f, 1.12f)) },
            HarC.iron, max(1f, W * 0.075f), cap = StrokeCap.Round)
        // flukes
        fill(hbPoly(W, H, 0.06f to 0.5f, 0.24f to 0.6f, 0.1f to 0.68f), HarC.iron)
        fill(hbPoly(W, H, 0.94f to 0.5f, 0.76f to 0.6f, 0.9f to 0.68f), HarC.iron)
        // lead stock
        val stock = hbR(W, H, 0.5f, 0.24f, 0.84f, 0.08f)
        fill(rrectP(stock, W * 0.02f), lg(hex(0x9a9ea3), HarC.lead), stock)
        // rope through the ring
        stroke(hbP(W, H) { P ->
            moveTo(P(0.5f, 0.05f)); quadTo(P(0.2f, 0.3f), P(0.2f, 0.0f))
            quadTo(P(0.3f, 0.92f), P(0.0f, 0.7f))
        }, HarC.rope, max(1f, W * 0.035f), cap = StrokeCap.Round)
    }
}

/** One amphora: a narrow neck, two handles and a pointed toe. */
private fun WD.hbAmphora(W: Float, H: Float, tint: Color = HarC.terracotta) {
    stroke(hbP(W, H) { P ->
        moveTo(P(0.42f, 0.18f)); quadTo(P(0.22f, 0.3f), P(0.18f, 0.12f))
        moveTo(P(0.58f, 0.18f)); quadTo(P(0.78f, 0.3f), P(0.82f, 0.12f))
    }, HarC.terracottaDeep, max(1f, W * 0.07f), cap = StrokeCap.Round)
    val body = hbP(W, H) { P ->
        moveTo(P(0.4f, 0.04f)); lineTo(P(0.6f, 0.04f))
        lineTo(P(0.58f, 0.24f))
        quadTo(P(0.82f, 0.38f), P(0.82f, 0.26f))
        quadTo(P(0.54f, 0.9f), P(0.8f, 0.7f))
        lineTo(P(0.5f, 1f)); lineTo(P(0.46f, 0.9f))
        quadTo(P(0.18f, 0.38f), P(0.2f, 0.7f))
        quadTo(P(0.42f, 0.24f), P(0.18f, 0.26f))
        close()
    }
    fill(body, hlg(tint.copy(alpha = tint.alpha * 0.85f), tint, HarC.terracottaDeep), hbAll(W, H))
    fill(capsuleP(hbR(W, H, 0.5f, 0.04f, 0.28f, 0.05f)), HarC.terracottaDeep)
    fill(capsuleP(hbR(W, H, 0.36f, 0.48f, 0.06f, 0.3f)), Color.White.copy(alpha = 0.25f))
}

/** Cargo jars: two amphorae in a wooden rack, one lying in front. */
private fun WD.hbAmphorae(W: Float, H: Float) {
    fill(ellipseP(hbR(W, H, 0.5f, 0.95f, 0.95f, 0.09f)), Color.Black.copy(alpha = 0.14f))
    // rack posts
    fill(rectP(hbR(W, H, 0.1f, 0.6f, 0.05f, 0.72f)), Fr.trunk)
    fill(rectP(hbR(W, H, 0.9f, 0.6f, 0.05f, 0.72f)), Fr.trunk)
    val a1 = hbR(W, H, 0.32f, 0.47f, 0.4f, 0.74f)
    moved(a1.left, a1.top) { hbAmphora(a1.width, a1.height) }
    val a2 = hbR(W, H, 0.66f, 0.43f, 0.4f, 0.74f)
    moved(a2.left, a2.top) { hbAmphora(a2.width, a2.height, hex(0xcf7c4a)) }
    // rack rail in front of them
    val rail = hbR(W, H, 0.5f, 0.5f, 0.9f, 0.05f)
    fill(rectP(rail), lg(hex(0x8a5a34), Fr.trunk), rail)
    // one lying on its side
    val ly = ctr(W * 0.5f, H * 0.85f, W * 0.26f, W * 0.6f)
    rotated(-80f, ly.center) { moved(ly.left, ly.top) { hbAmphora(ly.width, ly.height, hex(0xb85f36)) } }
}
