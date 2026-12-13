package com.timpsonlyceum.ludus.villa

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.ludus.core.AmbientTrack
import com.timpsonlyceum.ludus.core.luCinzel
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// MARK: - Exercise Yard art (WingPalaestraArt.swift)
//
// An open courtyard: a shady colonnade (portico) along the back under a tiled roof, a herm of Hermes —
// the god of athletes — at the steps, and raked sand. Items are drawn in unit coordinates of their own
// boxes (hbP / hbPoly / hbR in WingHarborArt.kt).

internal object PalC {
    val sand = hex(0xe3c58f)
    val sandDeep = hex(0xcfac70)
    val sandFine = hex(0xf1ddb0)
    val portico = hex(0x7a2c20)
    val porticoDeep = hex(0x4e1c14)
    val wood = hex(0x9a6a3e)
    val woodDeep = hex(0x65411f)
    val bronze = hex(0xc99a52)
    val bronzeDeep = hex(0x86592a)
    val stone = hex(0x9b958a)
    val stoneDeep = hex(0x6f6a61)
    val bone = hex(0xf3ead2)
    val boneShade = hex(0xc9b98f)
    val ink = hex(0x2b2420)
}

// MARK: The backdrop

internal object PalaestraBackdrop {
    const val floorLine = 0.54f
}

internal fun WD.palaestraBackdrop(w: Float, h: Float) {
    val roofTop = 0.1f
    val eave = 0.17f
    val beam = 0.235f
    val step = 0.5f
    val wide = w * 3
    val cx = w / 2
    // sky: clouds, and cypresses showing over the roof
    for (i in 0 until 2) {
        // drifting across, once every four minutes
        val drift = { t: Double -> (t * 0.006 + i * 0.55) % 1.4 - 0.2 }
        val cr = ctr(drift(0.0).toFloat() * w * 1.2f, h * (0.035f + i * 0.03f), w * (0.22f - i * 0.04f), w * 0.07f)
        motion(cr, tracks = {
            listOf(AmbientTrack("transform.translation.x", 1.4 / 0.006) { w * 1.2 * (drift(it) - drift(0.0)) })
        }) { fill(hbCloud(cr), Color.White.copy(alpha = 0.78f)) }
    }
    for (x in listOf(0.07f, 0.17f, 0.83f, 0.94f)) {
        val r = ctr(w * x, h * (roofTop + 0.01f), w * 0.07f, h * (if (x == 0.17f || x == 0.83f) 0.16f else 0.2f))
        fill(ellipseP(r), hlg(Fr.leaf, Fr.leafDark), r)
    }
    // the back wall of the portico, in shade, with painted panels
    val wall = ctr(cx, h * (beam + step) / 2, wide, h * (step - beam))
    fill(rectP(wall), lg(PalC.porticoDeep, PalC.portico), wall)
    for (i in -8 until 16) {
        stroke(rrectP(ctr(w * (0.0625f + i * 0.125f), h * 0.36f, w * 0.06f, h * 0.13f), 1f), Fr.ochre.copy(alpha = 0.55f), max(0.8f, w * 0.003f))
    }
    // wreaths painted in the panels either side of the middle
    for (x in listOf(0.3125f, 0.6875f)) {
        stroke(circleP(ctr(w * x, h * 0.355f, w * 0.035f, w * 0.035f)), Fr.leaf.copy(alpha = 0.9f), w * 0.008f,
            dash = floatArrayOf(w * 0.008f, w * 0.004f))
    }
    // dado band along the foot of the wall
    fill(rectP(ctr(cx, h * (step - 0.025f), wide, h * 0.05f)), Color.Black.copy(alpha = 0.2f))
    // columns
    for (i in -8 until 17) {
        val c = ctr(w * i * 0.125f, h * (beam + step) / 2, w * 0.05f, h * (step - beam + 0.005f))
        moved(c.left, c.top) { plColumn(c.width, c.height) }
    }
    // entablature with the yard's name carved in it
    val ent = ctr(cx, h * (eave + beam) / 2, wide, h * (beam - eave))
    fill(rectP(ent), lg(Fr.stucco, Fr.stuccoShade), ent)
    fill(rectP(ctr(cx, h * (eave + 0.022f), wide, max(1f, h * 0.006f))), Fr.stuccoShade)
    fill(rectP(ctr(cx, h * beam, wide, max(1f, h * 0.004f))), Color.Black.copy(alpha = 0.18f))
    text("LVDVS", ctr(w * 0.5f, h * (eave + beam + 0.02f) / 2 + h * 0.008f, w, h * 0.1f),
        luCinzel(w * 0.042f, bold = true).copy(letterSpacing = (w * 0.012f).sp), Fr.trunk.copy(alpha = 0.8f))
    // tiled roof with antefixes along the eave
    val roof = ctr(cx, h * (roofTop + eave) / 2, wide, h * (eave - roofTop))
    moved(roof.left, roof.top) { plRoof(roof.width, roof.height, w) }
    // the steps (stylobate)
    fill(rectP(ctr(cx, h * (step + 0.009f), wide, h * 0.018f)), Fr.stucco)
    fill(rectP(ctr(cx, h * (step + 0.029f), wide, h * 0.022f)), Fr.stuccoShade)
    // the sand: the portico's shadow, raking marks and a few pebbles
    val sh = ctr(cx, h * (PalaestraBackdrop.floorLine + 0.02f), wide, h * 0.04f)
    fill(rectP(sh), lg(Color.Black.copy(alpha = 0.12f), Color.Transparent), sh)
    stroke(plRakeMarks(w, h), PalC.sandDeep.copy(alpha = 0.6f), max(0.6f, w * 0.0025f), cap = StrokeCap.Round)
    for (i in 0 until 12) {
        val u = ((i * 37) % 100) / 100f
        val v = 0.6f + ((i * 53) % 40) / 100f
        fill(ellipseP(ctr(w * u, h * v, w * 0.012f, w * 0.007f)), PalC.stone.copy(alpha = 0.5f))
    }
    // a herm of Hermes, guardian of the palaestra, at the foot of the steps
    val hr = ctr(w * 0.5f, h * 0.54f - w * 0.1f, w * 0.08f, w * 0.2f)
    moved(hr.left, hr.top) { plHerm(hr.width, hr.height) }
}

private fun WD.plColumn(W: Float, H: Float) {
    val shaft = hbR(W, H, 0.5f, 0.5f, 0.62f, 0.92f)
    fill(rectP(shaft), hlg(Fr.marble, Fr.marbleShade), shaft)
    stroke(hbP(W, H) { P -> for (x in listOf(0.35f, 0.5f, 0.65f)) { moveTo(P(x, 0.06f)); lineTo(P(x, 0.94f)) } },
        Fr.marbleShade.copy(alpha = 0.8f), max(0.5f, W * 0.03f))
    fill(rectP(hbR(W, H, 0.5f, 0.03f, 1f, 0.06f)), Fr.marble)
    fill(rectP(hbR(W, H, 0.5f, 0.07f, 0.8f, 0.025f)), Fr.marbleShade)
    fill(rectP(hbR(W, H, 0.5f, 0.965f, 0.9f, 0.07f)), Fr.marble)
}

private fun WD.plRoof(W: Float, H: Float, w: Float) {
    val all = hbAll(W, H)
    fill(rectP(all), lg(Fr.tileDeep, Fr.tile), all)
    stroke(hbP(W, H) { P ->
        val n = (W / max(1f, w * 0.03f)).toInt()
        for (i in 0..n) { val x = i.toFloat() / max(1, n); moveTo(P(x, 0f)); lineTo(P(x, 1f)) }
    }, Fr.tileDeep.copy(alpha = 0.7f), max(0.8f, w * 0.006f))
    // antefixes: little palmette-topped tiles along the eave
    fill(hbP(W, H) { P ->
        val n = (W / max(1f, w * 0.06f)).toInt()
        for (i in 0..n) {
            val x = i.toFloat() / max(1, n)
            val o = P(x - 0.004f, 0.72f)
            addEllipse(xywh(o.x, o.y, w * 0.024f, H * 0.34f))
        }
    }, Fr.tileDeep)
}

/** Raking marks across the sand: shallow arcs, wider apart toward us. */
private fun plRakeMarks(w: Float, h: Float): Path {
    val p = Path()
    for ((i, v) in listOf(0.58f, 0.63f, 0.7f, 0.79f, 0.9f).withIndex()) {
        val y = h * v
        for (j in 0 until 4) {
            val x0 = w * (j * 0.27f - 0.06f + (if (i % 2 == 0) 0f else 0.12f))
            p.moveTo(x0, y)
            p.quadTo(Offset(x0 + w * 0.16f, y), Offset(x0 + w * 0.08f, y - h * 0.008f * (i + 1)))
        }
    }
    return p
}

/** A herm: a square marble pillar topped with the bearded head of Hermes. */
private fun WD.plHerm(W: Float, H: Float) {
    val stone = hlg(Fr.marble, Fr.marbleShade)
    val all = hbAll(W, H)
    fill(rectP(hbR(W, H, 0.5f, 0.96f, 0.9f, 0.08f)), Fr.marbleShade)
    fill(hbPoly(W, H, 0.3f to 0.3f, 0.7f to 0.3f, 0.74f to 0.92f, 0.26f to 0.92f), stone, all)
    fill(rectP(hbR(W, H, 0.5f, 0.32f, 0.7f, 0.04f)), Fr.marbleShade)   // shoulders
    // the bearded head: hair, face, eyes and a long pointed beard
    fill(ellipseP(hbR(W, H, 0.5f, 0.12f, 0.62f, 0.15f)), Fr.marbleShade)
    val face = hbR(W, H, 0.5f, 0.155f, 0.46f, 0.16f)
    fill(ellipseP(face), stone, face)
    fill(hbPoly(W, H, 0.27f to 0.16f, 0.73f to 0.16f, 0.68f to 0.25f, 0.5f to 0.34f, 0.32f to 0.25f), Fr.marbleShade)
    stroke(hbP(W, H) { P -> for (x in listOf(0.42f, 0.5f, 0.58f)) { moveTo(P(x, 0.2f)); lineTo(P(x + (0.5f - x) * 0.4f, 0.3f)) } },
        hex(0xa99f88), max(0.5f, W * 0.025f))
    fill(circleP(hbR(W, H, 0.41f, 0.15f, 0.07f, 0.025f)), Fr.ink.copy(alpha = 0.7f))
    fill(circleP(hbR(W, H, 0.59f, 0.15f, 0.07f, 0.025f)), Fr.ink.copy(alpha = 0.7f))
    fill(capsuleP(hbR(W, H, 0.5f, 0.205f, 0.2f, 0.02f)), Fr.marble)
    // a victor's ribbon tied on the pillar
    fill(capsuleP(hbR(W, H, 0.5f, 0.45f, 0.48f, 0.03f)), Fr.frame)
    fill(hbPoly(W, H, 0.5f to 0.45f, 0.62f to 0.6f, 0.56f to 0.61f), Fr.frame)
}

// MARK: Items

/** Which drawing a Game Court item is, in its box W × H. */
internal fun WD.palaestraArt(id: String, W: Float, H: Float) {
    when (id) {
        "pal_tali" -> plTali(W, H)
        "pal_sand" -> plSandPit(W, H)
        "pal_discus" -> plDiscus(W, H)
        "pal_dummy" -> plPost(W, H)
        "pal_weights" -> plWeights(W, H)
        "pal_board" -> plBoard(W, H)
        "pal_maze" -> plMaze(W, H)
        "pal_horse" -> plHorse(W, H)
    }
}

/** The labyrinth mosaic, laid flat in the sand: `tilt` is how far it is tipped back (degrees). */
internal fun WD.plMaze(W: Float, H: Float, tilt: Float = 64f) {
    val face = Rect(0f, H - W, W, H)
    hbTilt(face, tilt, UP.bottom, 0.45f) { moved(0f, H - W) { plMazeFace(W, W) } }
}

private fun WD.plMazeFace(W: Float, H: Float) {
    val wall = max(1f, W * 0.026f)
    fill(rectP(hbAll(W, H)), hex(0x8e3526))
    fill(rectP(hbR(W, H, 0.5f, 0.5f, 0.92f, 0.92f)), Fr.ochre)
    fill(rectP(hbR(W, H, 0.5f, 0.5f, 0.88f, 0.88f)), hex(0xf3e9d0))
    // a running wave pattern in the border
    stroke(hbP(W, H) { P ->
        val n = 12
        for (i in 0 until n) {
            val a = i.toFloat() / n
            val b = (i + 1).toFloat() / n
            moveTo(P(0.02f + a * 0.96f, 0.035f)); quadTo(P(0.02f + b * 0.96f, 0.035f), P(0.02f + (a + b) / 2 * 0.96f, 0.0f))
            moveTo(P(0.02f + a * 0.96f, 0.975f)); quadTo(P(0.02f + b * 0.96f, 0.975f), P(0.02f + (a + b) / 2 * 0.96f, 1.0f))
        }
    }, Fr.marble.copy(alpha = 0.8f), max(0.5f, W * 0.008f))
    // the maze walls: nested squares, each with a doorway, and cross walls to make you turn
    stroke(plMazeWalls(hbAll(W, H)), PalC.ink, wall, cap = StrokeCap.Square)
    // the middle: where the Minotaur waited
    fill(rectP(hbR(W, H, 0.5f, 0.5f, 0.1f, 0.1f)), hex(0x8e3526))
    fill(rectP(hbR(W, H, 0.5f, 0.5f, 0.045f, 0.045f)), Fr.gold)
}

private fun plMazeWalls(r: Rect): Path {
    val p = Path()
    fun P(x: Float, y: Float) = Offset(r.left + x * r.width, r.top + y * r.height)
    val radii = listOf(0.4f, 0.32f, 0.24f, 0.16f, 0.09f)
    val g = 0.05f
    for ((k, rr) in radii.withIndex()) {
        val a = 0.5f - rr
        val b = 0.5f + rr
        // doorway: bottom for even rings, top for odd, shifted left/right so the way winds
        val shift = if (k % 2 == 0) -0.12f else 0.12f
        val doorY = if (k % 2 == 0) b else a
        val d0 = 0.5f + shift - g / 2
        val d1 = 0.5f + shift + g / 2
        if (k == 0) {
            // the entrance in the middle of the bottom
            p.moveTo(P(0.5f + g / 2, b)); p.lineTo(P(b, b)); p.lineTo(P(b, a)); p.lineTo(P(a, a))
            p.lineTo(P(a, b)); p.lineTo(P(0.5f - g / 2, b))
            continue
        }
        if (doorY == b) {
            p.moveTo(P(d1, b)); p.lineTo(P(b, b)); p.lineTo(P(b, a)); p.lineTo(P(a, a)); p.lineTo(P(a, b)); p.lineTo(P(d0, b))
        } else {
            p.moveTo(P(d1, a)); p.lineTo(P(b, a)); p.lineTo(P(b, b)); p.lineTo(P(a, b)); p.lineTo(P(a, a)); p.lineTo(P(d0, a))
        }
    }
    // cross walls between rings, so each corridor is a dead end one way
    val cross = listOf(
        floatArrayOf(0.5f, 0.9f, 0.5f, 0.82f), floatArrayOf(0.1f, 0.5f, 0.18f, 0.5f), floatArrayOf(0.9f, 0.42f, 0.82f, 0.42f),
        floatArrayOf(0.5f, 0.18f, 0.5f, 0.26f), floatArrayOf(0.26f, 0.6f, 0.34f, 0.6f), floatArrayOf(0.74f, 0.5f, 0.66f, 0.5f),
        floatArrayOf(0.6f, 0.66f, 0.6f, 0.74f), floatArrayOf(0.42f, 0.34f, 0.42f, 0.41f),
    )
    for (c in cross) { p.moveTo(P(c[0], c[1])); p.lineTo(P(c[2], c[3])) }
    return p
}

/** The wrestling pit: a wooden-edged bed of fine, dug-over sand with a rake laid across it. */
internal fun WD.plSandPit(W: Float, H: Float) {
    val all = hbAll(W, H)
    fill(hbPoly(W, H, 0.12f to 0.5f, 0.88f to 0.5f, 1f to 0.97f, 0f to 0.97f), PalC.woodDeep)
    fill(hbPoly(W, H, 0.15f to 0.53f, 0.85f to 0.53f, 0.95f to 0.93f, 0.05f to 0.93f), lg(PalC.sandFine, hex(0xe9cf9a)), all)
    stroke(hbP(W, H) { P ->
        for (i in 1 until 6) {
            val y = 0.53f + i * 0.066f
            val inset = 0.15f - 0.1f * (y - 0.53f) / 0.4f
            moveTo(P(inset + 0.04f, y)); lineTo(P(1 - inset - 0.04f, y))
        }
    }, PalC.sandDeep.copy(alpha = 0.55f), max(0.5f, W * 0.006f), cap = StrokeCap.Round, dash = floatArrayOf(W * 0.05f, W * 0.025f))
    // footprints of the last bout
    for (i in 0 until 4) {
        val f = ctr(W * (0.3f + i * 0.08f), H * (0.8f - (i % 2) * 0.05f - i * 0.03f), W * 0.035f, H * 0.05f)
        rotated(if (i % 2 == 0) -15f else 15f, f.center) { fill(ellipseP(f), PalC.sandDeep.copy(alpha = 0.55f)) }
    }
    // the near rim plank
    val plank = hbR(W, H, 0.5f, 0.955f, 1f, 0.05f)
    fill(rectP(plank), lg(PalC.wood, PalC.woodDeep), plank)
    // a rake laid across the corner
    stroke(hbP(W, H) { P -> moveTo(P(0.56f, 0.62f)); lineTo(P(0.96f, 0.9f)) }, PalC.wood, max(1f, W * 0.022f), cap = StrokeCap.Round)
    stroke(hbP(W, H) { P ->
        moveTo(P(0.48f, 0.66f)); lineTo(P(0.62f, 0.55f))
        for (i in 0 until 6) {
            val u = i / 5f
            val x = 0.48f + 0.14f * u
            val y = 0.66f - 0.11f * u
            moveTo(P(x, y)); lineTo(P(x - 0.015f, y + 0.04f))
        }
    }, PalC.woodDeep, max(1f, W * 0.016f), cap = StrokeCap.Round)
}

/** Two bronze discuses: one leaning on a stone block, one lying in the sand. */
private fun WD.plDiscus(W: Float, H: Float) {
    val bronze = rg(hex(0xf0cf86), PalC.bronze, PalC.bronzeDeep, center = Offset(0.38f, 0.35f), endRadius = W * 0.4f)
    // stone block
    val block = hbR(W, H, 0.68f, 0.7f, 0.5f, 0.42f)
    fill(rectP(block), lg(PalC.stone, PalC.stoneDeep), block)
    fill(rectP(hbR(W, H, 0.68f, 0.48f, 0.5f, 0.06f)), hex(0xb3ada2))
    // leaning disc
    val d = ctr(W * 0.4f, H * 0.6f, W * 0.56f, W * 0.62f)
    rotated(12f, d.center) {
        fill(ellipseP(d), bronze, d)
        stroke(ellipseP(d), PalC.bronzeDeep, max(0.8f, W * 0.02f))
        stroke(ellipseP(d.deflate(W * 0.12f)), PalC.bronzeDeep.copy(alpha = 0.6f), max(0.5f, W * 0.01f))
    }
    // lying disc
    fill(ellipseP(hbR(W, H, 0.62f, 0.93f, 0.62f, 0.15f)), PalC.bronzeDeep)
    val ly = hbR(W, H, 0.62f, 0.91f, 0.62f, 0.14f)
    fill(ellipseP(ly), bronze, ly)
    stroke(ellipseP(hbR(W, H, 0.62f, 0.91f, 0.36f, 0.07f)), PalC.bronzeDeep.copy(alpha = 0.6f), max(0.5f, W * 0.01f))
}

/** A rectangle with rounded top corners only (PlTopRound). */
private fun plTopRound(rect: Rect, rad: Float): Path = Path().apply {
    val r = min(rad, min(rect.width / 2, rect.height / 2))
    moveTo(rect.left, rect.bottom)
    lineTo(rect.left, rect.top + r)
    quadTo(Offset(rect.left + r, rect.top), Offset(rect.left, rect.top))
    lineTo(rect.right - r, rect.top)
    quadTo(Offset(rect.right, rect.top + r), Offset(rect.right, rect.top))
    lineTo(rect.right, rect.bottom)
    close()
}

/** The palus: a training post with a wooden sword and a wicker shield leaning on it. */
private fun WD.plPost(W: Float, H: Float) {
    fill(ellipseP(hbR(W, H, 0.5f, 0.93f, 0.62f, 0.1f)), PalC.sandDeep)
    // post
    val post = hbR(W, H, 0.5f, 0.52f, 0.22f, 0.82f)
    fill(plTopRound(post, W * 0.09f), hlg(hex(0xa87648), PalC.woodDeep), post)
    // grain and nicks
    stroke(hbP(W, H) { P ->
        moveTo(P(0.44f, 0.18f)); lineTo(P(0.45f, 0.9f))
        moveTo(P(0.55f, 0.15f)); lineTo(P(0.54f, 0.9f))
    }, Color.Black.copy(alpha = 0.18f), max(0.5f, W * 0.008f))
    stroke(hbP(W, H) { P ->
        for ((x, y) in listOf(0.42f to 0.3f, 0.5f to 0.36f, 0.44f to 0.44f, 0.54f to 0.27f, 0.48f to 0.52f)) {
            moveTo(P(x, y)); lineTo(P(x + 0.07f, y - 0.025f))
        }
    }, hex(0xe8c99a), max(0.8f, W * 0.012f), cap = StrokeCap.Round)
    // iron bands
    fill(rectP(hbR(W, H, 0.5f, 0.2f, 0.23f, 0.03f)), HarC.iron)
    fill(rectP(hbR(W, H, 0.5f, 0.66f, 0.23f, 0.03f)), HarC.iron)
    // wicker shield leaning on the left
    val sh = ctr(W * 0.26f, H * 0.72f, W * 0.38f, W * 0.46f)
    rotated(-10f, sh.center) {
        fill(ellipseP(sh), hex(0xc9a062))
        for (i in 1 until 4) stroke(ellipseP(sh.deflate(W * 0.035f * i)), hex(0x8e6a32), max(0.6f, W * 0.012f))
        fill(circleP(ctr(sh.center.x, sh.center.y, W * 0.08f, W * 0.08f)), PalC.woodDeep)
    }
    // wooden sword leaning on the right (children hung from the top of its frame)
    val sw = ctr(W * 0.74f, H * 0.66f, W * 0.2f, H * 0.55f)
    rotated(14f, sw.center) {
        val x = sw.center.x
        val blade = xywh(x - W * 0.035f, sw.top + H * 0.1f, W * 0.07f, H * 0.42f)
        fill(capsuleP(blade), hlg(hex(0xd2a876), hex(0xa87a48)), blade)
        fill(capsuleP(xywh(x - W * 0.1f, sw.top + H * 0.09f, W * 0.2f, H * 0.03f)), PalC.woodDeep)
        fill(capsuleP(xywh(x - W * 0.0225f, sw.top, W * 0.045f, H * 0.1f)), PalC.woodDeep)
    }
}

/** One halter: a heavy stone jumping weight with a hand-hole cut through the top. */
private fun plHalter(r: Rect): Path {
    val p = Path()
    fun P(x: Float, y: Float) = Offset(r.left + x * r.width, r.top + y * r.height)
    p.moveTo(P(0.3f, 0.04f))
    p.lineTo(P(0.7f, 0.04f))
    p.quadTo(P(0.84f, 0.3f), P(0.86f, 0.06f))
    p.quadTo(P(0.5f, 1f), P(1.08f, 0.94f))
    p.quadTo(P(0.16f, 0.3f), P(-0.08f, 0.94f))
    p.quadTo(P(0.3f, 0.04f), P(0.14f, 0.06f))
    p.close()
    // the grip
    val o = P(0.3f, 0.16f)
    p.addRoundRect(androidx.compose.ui.geometry.RoundRect(xywh(o.x, o.y, r.width * 0.4f, r.height * 0.2f), r.width * 0.12f, r.height * 0.1f))
    return p
}

/** A pair of halteres, the jumping weights. */
private fun WD.plWeights(W: Float, H: Float) {
    val stone = lg(hex(0xb4aea2), PalC.stoneDeep)
    fill(ellipseP(hbR(W, H, 0.5f, 0.93f, 0.95f, 0.1f)), Color.Black.copy(alpha = 0.14f))
    for ((pos, ang) in listOf(Triple(0.32f, 0.62f, -10f), Triple(0.68f, 0.66f, 8f)).map { Pair(it.first to it.second, it.third) }) {
        val r = ctr(W * pos.first, H * pos.second, W * 0.48f, H * 0.56f)
        rotated(ang, r.center) {
            val p = plHalter(r).apply { fillType = PathFillType.EvenOdd }
            fill(p, stone, r)
            stroke(plHalter(r), PalC.stoneDeep, max(0.6f, W * 0.014f))
        }
    }
}

/** A latrunculi board scratched on a stone table, with black and white pieces mid-game. */
private fun WD.plBoard(W: Float, H: Float) {
    fill(ellipseP(hbR(W, H, 0.5f, 0.95f, 0.9f, 0.08f)), Color.Black.copy(alpha = 0.14f))
    // stone block: front face, then top
    val front = hbR(W, H, 0.5f, 0.78f, 0.76f, 0.34f)
    fill(rectP(front), lg(hex(0xd9cdb3), hex(0xa99d84)), front)
    fill(hbPoly(W, H, 0.17f to 0.33f, 0.83f to 0.33f, 0.95f to 0.6f, 0.05f to 0.6f), Fr.marble)
    fill(rectP(hbR(W, H, 0.5f, 0.615f, 0.92f, 0.04f)), Fr.marbleShade)
    val g = ctr(W * 0.5f, H * 0.465f, W * 0.66f, W * 0.66f)
    hbTilt(g, 58f, UP.center, 0.6f) { moved(g.left, g.top) { plGrid(g.width, g.height) } }
}

private fun WD.plGrid(W: Float, H: Float) {
    val n = 8
    fill(rectP(hbAll(W, H)), hex(0xb07a46))
    stroke(hbP(W, H) { P ->
        for (i in 0..n) {
            val f = i.toFloat() / n
            moveTo(P(f, 0f)); lineTo(P(f, 1f)); moveTo(P(0f, f)); lineTo(P(1f, f))
        }
    }, hex(0x5a3a1c), max(0.6f, W * 0.012f))
    for (i in 0 until 14) {
        val cx = (i * 3 + (i / 4)) % n
        val cy = if (i < 7) (i * 5) % 3 else n - 1 - (i * 5) % 3
        val r = hbR(W, H, (cx + 0.5f) / n, (cy + 0.5f) / n, 0.09f, 0.09f)
        fill(circleP(r), if (i < 7) PalC.ink else Fr.marble)
        stroke(circleP(r), if (i < 7) Color.Black else Fr.marbleShade, max(0.5f, W * 0.01f))
    }
}

/** Tali: knucklebones on a little red cloth, ready to toss. */
internal fun WD.plTali(W: Float, H: Float) {
    fill(ellipseP(hbR(W, H, 0.5f, 0.8f, 1f, 0.36f)), Fr.frame)
    stroke(ellipseP(hbR(W, H, 0.5f, 0.8f, 0.88f, 0.28f)), Fr.gold.copy(alpha = 0.8f), max(0.6f, W * 0.015f))
    val ang = listOf(-20f, 15f, 70f, -5f)
    val xs = listOf(0.28f, 0.6f, 0.78f, 0.45f)
    val ys = listOf(0.74f, 0.7f, 0.82f, 0.88f)
    for (i in 0 until 4) {
        val r = ctr(W * xs[i], H * ys[i], W * 0.3f, W * 0.2f)
        rotated(ang[i], r.center) {
            fill(plTalus(r), lg(PalC.bone, PalC.boneShade), r)
            stroke(plTalus(r), hex(0xa8966a), max(0.5f, W * 0.012f))
        }
    }
}

/** One knucklebone: a squarish bone pinched in at the middle. */
private fun plTalus(r: Rect): Path {
    val p = Path()
    fun P(x: Float, y: Float) = Offset(r.left + x * r.width, r.top + y * r.height)
    p.moveTo(P(0.15f, 0.1f))
    p.quadTo(P(0.85f, 0.1f), P(0.5f, 0.35f))
    p.quadTo(P(0.85f, 0.9f), P(1.05f, 0.5f))
    p.quadTo(P(0.15f, 0.9f), P(0.5f, 0.65f))
    p.quadTo(P(0.15f, 0.1f), P(-0.05f, 0.5f))
    p.close()
    return p
}

/** The racehorse at its hitching rail, with the victor's wreath and palm branch hung on the posts. */
private fun WD.plHorse(W: Float, H: Float) {
    fill(ellipseP(hbR(W, H, 0.5f, 0.95f, 0.9f, 0.07f)), Color.Black.copy(alpha = 0.14f))
    // rail
    fill(rectP(hbR(W, H, 0.1f, 0.68f, 0.05f, 0.56f)), PalC.woodDeep)
    fill(rectP(hbR(W, H, 0.9f, 0.68f, 0.05f, 0.56f)), PalC.woodDeep)
    val rail = hbR(W, H, 0.5f, 0.5f, 0.92f, 0.045f)
    fill(rectP(rail), lg(PalC.wood, PalC.woodDeep), rail)
    // a palm branch, the winner's prize, tied to the right post behind the horse
    val pr = ctr(W * 0.92f, H * 0.38f, W * 0.16f, H * 0.32f)
    motion(pr, anchor = UP.bottom, pad = 0.3f, tracks = {
        listOf(AmbientTrack("transform.rotation.z", 2 * PI / 1.3) { 3 * PI / 180 * sin(it * 1.3) })
    }) {
        rotated(10f, Offset(pr.center.x, pr.bottom)) { moved(pr.left, pr.top) { plPalm(pr.width, pr.height) } }
    }
    val hr = hbR(W, H, 0.57f, 0.6f, 0.84f, 0.7f)
    moved(hr.left, hr.top) { plStandingHorse(hr.width, hr.height) }
    // the victor's laurel wreath, hung on the left post
    stroke(circleP(hbR(W, H, 0.09f, 0.39f, 0.14f, 0.14f)), Fr.leaf, max(1f, W * 0.035f), dash = floatArrayOf(W * 0.03f, W * 0.012f))
    fill(capsuleP(hbR(W, H, 0.09f, 0.485f, 0.03f, 0.07f)), Fr.frame)
    // the reins, tied to the left post
    stroke(hbP(W, H) { P -> moveTo(P(0.2f, 0.46f)); quadTo(P(0.11f, 0.51f), P(0.14f, 0.53f)) },
        Fr.gold, max(0.8f, W * 0.01f), cap = StrokeCap.Round)
}

/** A groomed chestnut racehorse in profile (facing left), in the colours of the Greens. */
private fun WD.plStandingHorse(W: Float, H: Float) {
    val all = hbAll(W, H)
    val coat = lg(hex(0xa85e30), hex(0x7a3f1d))
    val far = hex(0x5a2e15)
    val hair = hex(0x2e1a10)
    val green = hex(0x2f8a3c)
    // far legs (darker, behind)
    fill(hbPoly(W, H, 0.38f to 0.5f, 0.44f to 0.5f, 0.43f to 0.92f, 0.4f to 0.92f), far)
    fill(hbPoly(W, H, 0.68f to 0.48f, 0.76f to 0.5f, 0.73f to 0.7f, 0.72f to 0.92f, 0.69f to 0.92f, 0.69f to 0.7f), far)
    fill(rectP(hbR(W, H, 0.415f, 0.94f, 0.045f, 0.04f)), hair)
    fill(rectP(hbR(W, H, 0.705f, 0.94f, 0.045f, 0.04f)), hair)
    // tail, with a green ribbon bound round its top; it swishes
    motion(all, anchor = Offset(0.87f, 0.36f), art = Rect(W * 0.8f, H * 0.3f, W * 1.0f, H * 0.86f), tracks = { s ->
        // the tip swings ±0.02 of the width, 0.44 of the height below the root
        val a = atan(0.02 * s.width / max(1.0, 0.44 * s.height))
        listOf(AmbientTrack("transform.rotation.z", 2 * PI / 1.6) { -a * sin(it * 1.6) })
    }) {
        fill(hbP(W, H) { P ->
            moveTo(P(0.87f, 0.36f))
            quadTo(P(0.93f, 0.8f), P(0.97f, 0.5f))
            quadTo(P(0.86f, 0.5f), P(0.86f, 0.7f))
            close()
        }, hair)
    }
    val rib = ctr(W * 0.895f, H * 0.42f, W * 0.06f, H * 0.035f)
    rotated(50f, rib.center) { fill(capsuleP(rib), green) }
    // body: shoulder, barrel and quarters
    for (r in listOf(hbR(W, H, 0.56f, 0.47f, 0.5f, 0.28f), hbR(W, H, 0.35f, 0.46f, 0.21f, 0.29f), hbR(W, H, 0.77f, 0.44f, 0.23f, 0.29f))) {
        fill(ellipseP(r), coat, r)
    }
    fill(ellipseP(hbR(W, H, 0.6f, 0.39f, 0.36f, 0.07f)), Color.White.copy(alpha = 0.12f))
    // near legs
    fill(hbPoly(W, H, 0.29f to 0.52f, 0.39f to 0.52f, 0.36f to 0.92f, 0.31f to 0.92f), hex(0x8a4a24))
    fill(hbPoly(W, H, 0.73f to 0.48f, 0.87f to 0.5f, 0.82f to 0.7f, 0.81f to 0.92f, 0.76f to 0.92f, 0.76f to 0.7f), hex(0x8a4a24))
    // a white sock and the hooves
    fill(rectP(hbR(W, H, 0.333f, 0.895f, 0.04f, 0.05f)), Fr.marble)
    fill(rectP(hbR(W, H, 0.333f, 0.94f, 0.05f, 0.04f)), hair)
    fill(rectP(hbR(W, H, 0.783f, 0.94f, 0.05f, 0.04f)), hair)
    // neck, arched
    fill(hbP(W, H) { P ->
        moveTo(P(0.26f, 0.5f))
        quadTo(P(0.15f, 0.15f), P(0.16f, 0.34f))
        lineTo(P(0.25f, 0.08f))
        quadTo(P(0.43f, 0.4f), P(0.35f, 0.14f))
        close()
    }, coat, all)
    // head: broad at the jaw, tapering to a soft muzzle, nose down a little
    fill(hbP(W, H) { P ->
        moveTo(P(0.15f, 0.06f))
        lineTo(P(0.27f, 0.1f))
        quadTo(P(0.13f, 0.33f), P(0.24f, 0.26f))
        quadTo(P(0.03f, 0.29f), P(0.05f, 0.37f))
        quadTo(P(0.15f, 0.06f), P(0.06f, 0.15f))
        close()
    }, hex(0x9a5329))
    fill(hbPoly(W, H, 0.18f to 0.07f, 0.2f to -0.02f, 0.23f to 0.08f), hex(0x7a3f1d))     // ear
    fill(hbPoly(W, H, 0.12f to 0.11f, 0.155f to 0.1f, 0.065f to 0.27f, 0.045f to 0.26f), Fr.marble.copy(alpha = 0.85f))  // blaze
    fill(circleP(hbR(W, H, 0.18f, 0.14f, 0.028f, 0.034f)), hair)                         // eye
    fill(circleP(hbR(W, H, 0.05f, 0.285f, 0.02f, 0.024f)), hair.copy(alpha = 0.7f))      // nostril
    // mane, with green ribbons plaited in
    stroke(hbP(W, H) { P -> moveTo(P(0.22f, 0.08f)); quadTo(P(0.41f, 0.36f), P(0.35f, 0.12f)) }, hair, max(1f, W * 0.035f), cap = StrokeCap.Round)
    for (i in 0 until 4) {
        val u = i / 3f
        fill(circleP(hbR(W, H, 0.25f + 0.14f * u + 0.02f * u * u, 0.1f + 0.07f * u + 0.18f * u * u, 0.03f, 0.04f)), green)
    }
    // bridle in gold
    stroke(hbP(W, H) { P ->
        moveTo(P(0.22f, 0.09f)); lineTo(P(0.1f, 0.29f))
        moveTo(P(0.055f, 0.23f)); lineTo(P(0.15f, 0.27f))
        moveTo(P(0.15f, 0.1f)); lineTo(P(0.25f, 0.115f))
    }, Fr.gold, max(0.8f, W * 0.012f), cap = StrokeCap.Round)
    // the green plume of the faction, standing up from the poll
    for (i in 0 until 3) {
        val c = ctr(W * 0.205f, H * 0.02f, W * 0.03f, H * 0.13f)
        val foot = Offset(c.center.x, c.bottom)
        motion(c, anchor = UP.bottom, pad = 1f, tracks = {
            listOf(AmbientTrack("transform.rotation.z", PI) { 6 * PI / 180 * sin(it * 2 + i) })
        }) { rotated((i - 1) * 22f, foot) { fill(capsuleP(c), if (i == 1) hex(0x3fa64e) else green) } }
    }
    fill(circleP(hbR(W, H, 0.205f, 0.085f, 0.03f, 0.035f)), Fr.gold)
    // green breastband with gold discs (phalerae)
    stroke(hbP(W, H) { P -> moveTo(P(0.25f, 0.42f)); quadTo(P(0.43f, 0.46f), P(0.32f, 0.52f)) }, green, max(1f, W * 0.03f), cap = StrokeCap.Round)
    for (i in 0 until 3) {
        val r = hbR(W, H, 0.28f + i * 0.055f, 0.455f + (if (i == 1) 0.015f else 0f), 0.035f, 0.045f)
        fill(circleP(r), Fr.gold); stroke(circleP(r), hex(0xa87a1f), 0.6f)
    }
}

private fun WD.plPalm(W: Float, H: Float) {
    stroke(hbP(W, H) { P -> moveTo(P(0.5f, 1f)); quadTo(P(0.45f, 0.02f), P(0.6f, 0.5f)) }, Fr.leafDark, max(1f, W * 0.06f))
    stroke(hbP(W, H) { P ->
        for (i in 0 until 9) {
            val y = 0.1f + i * 0.09f
            val x = 0.5f + 0.05f * (1 - y)
            moveTo(P(x, y)); quadTo(P(0.05f, y + 0.12f), P(0.2f, y - 0.02f))
            moveTo(P(x, y)); quadTo(P(0.95f, y + 0.12f), P(0.8f, y - 0.02f))
        }
    }, Fr.leaf, max(1f, W * 0.045f), cap = StrokeCap.Round)
}
