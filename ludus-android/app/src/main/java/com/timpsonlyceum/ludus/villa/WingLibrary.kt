package com.timpsonlyceum.ludus.villa

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.ludus.core.AmbientTrack
import com.timpsonlyceum.ludus.core.SerifFamily
import com.timpsonlyceum.ludus.core.luCinzel
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

// MARK: - Wing: Library — the Bibliotheca (WingLibrary.swift; see VillaEstate.kt)
//
// A yellow-walled Pompeian library with a window onto the hills (Vitruvius wanted libraries to face
// the morning light) and a black-and-white mosaic floor. Along the back wall: the bust of Homer on his
// herm, the scroll cupboard with its pigeonholes, a wax tablet hung on a peg and a tall bronze
// lampstand with a flickering lamp. In front: the deluxe Aeneid on its stand, the scroll bucket, the
// reading couch and the writing desk. Everything is drawn in the garden's flat fresco style.

val libraryItems: List<VillaItem> = listOf(
    VillaItem("lib_tablet", "Wax Tablet", VillaCategory.garden, VillaPrice.denarii(45), "Write with a stylus, smooth the wax, write again.", "library"),
    VillaItem("lib_lamp", "Oil Lamp", VillaCategory.garden, VillaPrice.denarii(50), "Romans read at night by olive-oil lamps.", "library"),
    VillaItem("lib_shelf", "Scroll Shelf", VillaCategory.garden, VillaPrice.denarii(60), "Roman books were scrolls, kept in pigeonholes.", "library"),
    VillaItem("lib_capsa", "Scroll Bucket", VillaCategory.garden, VillaPrice.denarii(70), "A capsa: a round box for carrying scrolls.", "library"),
    VillaItem("lib_desk", "Writing Desk", VillaCategory.garden, VillaPrice.denarii(80), "Soot ink, a reed pen and a sheet of papyrus.", "library"),
    VillaItem("lib_couch", "Reading Couch", VillaCategory.garden, VillaPrice.denarii(120), "Romans often read lying down on a couch.", "library"),
    VillaItem("lib_homer", "Bust of Homer", VillaCategory.garden, VillaPrice.denarii(180), "The Greek poet who told of Odysseus and the Cyclops.", "library"),
    VillaItem("lib_virgil", "Virgil's Aeneid", VillaCategory.garden, VillaPrice.denarii(225), "Rome's great poem: Aeneas sails from Troy to Italy.", "library"),
)

/** Feet (canvas fractions) and box size of each thing; drawn back to front by `y`. */
private class LibSpot(val x: Float, val y: Float, val size: Float)

private val librarySpots: Map<String, LibSpot> = mapOf(
    "lib_tablet" to LibSpot(0.515f, 0.44f, 0.125f),
    "lib_shelf" to LibSpot(0.29f, 0.665f, 0.40f),
    "lib_homer" to LibSpot(0.095f, 0.695f, 0.27f),
    "lib_lamp" to LibSpot(0.90f, 0.72f, 0.40f),
    "lib_virgil" to LibSpot(0.68f, 0.80f, 0.28f),
    "lib_capsa" to LibSpot(0.10f, 0.945f, 0.20f),
    "lib_couch" to LibSpot(0.39f, 0.965f, 0.46f),
    "lib_desk" to LibSpot(0.825f, 0.995f, 0.35f),
)

// MARK: Palette and a small layout helper

private object LibC {
    val wood = lg(hex(0x9a5f2e), hex(0x683a18))
    val woodSide = hlg(hex(0xa86a36), hex(0x6e3f1c))
    val woodDark = hex(0x3f220e)
    val woodMid = hex(0x7a4a22)
    val bronze = hlg(hex(0xd9a95a), hex(0x8a5a22))
    val bronzeDark = hex(0x5e3c14)
    val marble = hlg(Fr.marble, Fr.marbleShade)
    val papyrus = hex(0xf1dfae)
    val papyrusEdge = hex(0xc9ad6e)
    val scrollEnd = hex(0xe9d29c)
}

/** Frames a piece `bw × bh` (fractions of the box `w × h`) centred at (cx, cy). */
private fun lib(cx: Float, cy: Float, bw: Float, bh: Float, w: Float, h: Float): Rect = ctr(w * cx, h * cy, w * bw, h * bh)

private fun libPoly(r: Rect, vararg pts: Pair<Float, Float>): Path = polyP(r, *pts)

private fun Float.f() = this
private val Double.f get() = this.toFloat()

// MARK: The room

@Composable
internal fun LibraryRoom(s: WingState) {
    WingRoom(wall = hex(0xc98d36), panel = hex(0xe7c372), floor = hex(0xece0c4)) { w, h ->
        val order = libraryItems.filter { s.has(it.id) }.sortedBy { librarySpots[it.id]?.y ?: 0f }
        val things = order.mapNotNull { item ->
            librarySpots[item.id]?.let { p -> WingPlaced(item.id, p.x, p.y, p.size) { sz -> libThing(item.id, true, sz.width, sz.height) } }
        }
        WingStage(s, w, h, things) {
            WingCanvas(Modifier.fillMaxSize()) {
                libFloor(w, h)
                libGarlands(w, h)
                libWindow(w, h)
            }
        }
    }
}

/** Which drawing an item is. `room` adds the floor shadow and the lamp's glow on the wall. */
private fun WD.libThing(id: String, room: Boolean, w: Float, h: Float) {
    when (id) {
        "lib_tablet" -> libTablet(w, h)
        "lib_lamp" -> libLampstand(w, h, glow = room)
        "lib_shelf" -> libShelf(w, h, shadow = room)
        "lib_capsa" -> libCapsa(w, h, shadow = room)
        "lib_desk" -> libDesk(w, h, shadow = room)
        "lib_couch" -> libCouch(w, h, shadow = room)
        "lib_homer" -> libHomer(w, h, shadow = room)
        "lib_virgil" -> libAeneid(w, h, shadow = room)
    }
}

private fun WD.libShadow(w: Float, h: Float, width: Float) {
    fill(ellipseP(ctr(w * 0.5f, h * 0.985f, w * width, h * 0.07f)), Color.Black.copy(alpha = 0.22f))
}

/** The black-and-white mosaic floor: a wave border along the wall and a field of black crosslets. */
private fun WD.libFloor(w: Float, h: Float) {
    val y0 = h * 0.62f
    val H = h * 1.0f
    val black = hex(0x2b2622)
    moved(-w, y0) {
        val W = w * 3
        fill(libCrosslets(Rect(0f, 0f, W, H)), black.copy(alpha = 0.75f))
        // the border: two black bands with a running-wave between them
        fill(rectP(xywh(0f, h * 0.022f, W, h * 0.008f)), black)
        fill(libWave(xywh(0f, h * 0.032f, W, h * 0.03f)), black)
        fill(rectP(xywh(0f, h * 0.066f, W, h * 0.008f)), black)
        val g = xywh(0f, 0f, W, h * 0.05f)
        fill(rectP(g), lg(Color.Black.copy(alpha = 0.2f), Color.Transparent), g)
    }
}

/** A "running dog" wave, the classic mosaic border. */
private fun libWave(r: Rect): Path {
    val p = Path()
    val s = r.height
    var x = r.left
    p.moveTo(x, r.bottom)
    while (x < r.right) {
        p.lineTo(x, r.bottom)
        p.quadTo(Offset(x + s * 0.9f, r.top + s * 0.15f), Offset(x + s * 0.1f, r.top - s * 0.2f))
        p.quadTo(Offset(x + s * 0.7f, r.center.y + s * 0.1f), Offset(x + s * 1.1f, r.center.y + s * 0.2f))
        p.quadTo(Offset(x + s * 1.4f, r.bottom), Offset(x + s * 0.8f, r.bottom))
        x += s * 1.4f
    }
    p.lineTo(r.right, r.bottom)
    p.close()
    return p
}

/** Small black crosses set in rows that shrink toward the wall (perspective). */
private fun libCrosslets(r: Rect): Path {
    val p = Path()
    val vx = r.center.x
    val vy = r.top - r.height * 1.4f
    val rows = 9
    val cols = 40
    for (i in 0 until rows) {
        val v = (i + 0.5f) / rows
        val y = r.top + r.height * (0.12f + 0.88f * v.pow(1.3f))
        val s = (y - vy) / (r.bottom - vy)
        val k = r.width / cols * 0.14f * s
        for (j in 0 until cols) {
            val u = (j + (if (i % 2 == 0) 0.5f else 0f)) / cols
            val x = vx + (r.left + r.width * u - vx) * s
            p.addRect(xywh(x - k, y - k * 0.3f, 2 * k, k * 0.6f))
            p.addRect(xywh(x - k * 0.3f, y - k * 0.75f, k * 0.6f, k * 1.5f))
        }
    }
    return p
}

/** Painted laurel festoons swagged along the top of the wall, each hung from a gilded boss and
 *  tied with long cream ribbons that flutter down, as on Pompeian walls. */
private fun WD.libGarlands(w: Float, h: Float) {
    val span = w * 0.26f
    val y = h * 0.075f
    val leafDk = hex(0x56633a)
    val leafLt = hex(0x8c9a5c)
    val ribbon = hex(0xf3e6c4)
    val ribbonDk = hex(0xc9a75e)
    for (i in -6 until 10) {
        val x0 = w * 0.07f + i * span - w * 0.01f
        val fr = ctr(x0 + span / 2, y + h * 0.025f, span, h * 0.05f)
        fill(libLaurel(fr, 1f), leafDk)
        fill(libLaurel(fr, -1f), leafLt)
        // fluttering ribbon ends under the boss
        for (s in listOf(-1f, 1f)) {
            val rr = ctr(x0 + s * h * 0.013f, y + h * 0.034f, h * 0.03f, h * 0.06f)
            fill(libRibbon(rr, s), ribbon)
            stroke(libRibbon(rr, s), ribbonDk, 0.6f)
        }
        // Swift `.frame(width: h * 0.016)` only: the Circle's frame keeps the room's full height `h`,
        // so its diagonal gradient spans that tall thin frame (the boss shows its middle tone).
        val boss = ctr(x0, y, h * 0.016f, h * 0.016f)
        fill(circleP(boss), lg(hex(0xf1cf74), hex(0xb58a37), start = UP.topLeading, end = UP.bottomTrailing), ctr(x0, y, h * 0.016f, h))
    }
}

/** One festoon: pairs of laurel leaves set along a hanging curve (`side` picks the outer or inner row). */
private fun libLaurel(r: Rect, side: Float): Path {
    val p = Path()
    val a = Offset(r.left, r.top)
    val b = Offset(r.right, r.top)
    val c = Offset(r.center.x, r.top + r.height * 1.6f)
    val n = 18
    val L = r.height * 0.42f
    val W = r.height * 0.17f
    for (i in 0..n) {
        val t = i.toFloat() / n
        val u = 1 - t
        val pt = Offset(u * u * a.x + 2 * u * t * c.x + t * t * b.x, u * u * a.y + 2 * u * t * c.y + t * t * b.y)
        val tx = 2 * u * (c.x - a.x) + 2 * t * (b.x - c.x)
        val ty = 2 * u * (c.y - a.y) + 2 * t * (b.y - c.y)
        // leaves point toward the middle of the swag, splayed to either side
        val dirAng = atan2(ty, tx) + (if (t < 0.5f) 0f else PI.toFloat())
        val k = 1 - 0.35f * abs(t - 0.5f) * 2          // fuller in the middle
        val ang = dirAng + side * 0.6f * (if (t < 0.5f) 1f else -1f)
        val leaf = ellipseP(xywh(0f, -W * k / 2, L * k, W * k))
        val m = Matrix()
        m.translate(pt.x, pt.y)
        m.rotateZ((ang * 180 / PI).toFloat())
        p.addPath(leaf.transformed(m))
    }
    return p
}

/** A short ribbon end, waving as it hangs. */
private fun libRibbon(r: Rect, dir: Float): Path {
    fun q(x: Float, y: Float) = Offset(r.center.x + dir * (x - 0.5f) * r.width, r.top + y * r.height)
    val p = Path()
    p.moveTo(q(0.35f, 0f))
    p.curveTo(q(0.75f, 1.0f), q(0.9f, 0.3f), q(0.2f, 0.65f))
    p.lineTo(q(0.95f, 0.9f))
    p.lineTo(q(1.0f, 1.0f))
    p.curveTo(q(0.65f, 0f), q(0.5f, 0.65f), q(1.15f, 0.3f))
    p.close()
    return p
}

/** An arched window in the back wall: open shutters, the hills and a drifting cloud. */
private fun WD.libWindow(w: Float, h: Float) {
    val cx = w * 0.74f
    val top = h * 0.11f
    val ww = w * 0.19f
    val wh = h * 0.36f
    // shutters folded back against the wall
    for (s in listOf(-1f, 1f)) {
        val r = ctr(cx + s * (ww * 0.5f + ww * 0.2f), top + wh * 0.56f, ww * 0.36f, wh * 0.82f)
        scaled(-s, 1f, r.center) {
            fill(libShutter(r), LibC.wood, r)
            stroke(libShutter(r), LibC.woodDark, 1f)
        }
    }
    // marble surround
    val sur = ctr(cx, top + wh * 0.5f, ww * 1.16f, wh * 1.06f)
    fill(libArch(sur), LibC.marble, sur)
    // the view
    moved(cx - ww / 2, top) {
        val v = Rect(0f, 0f, ww, wh)
        clipped(libArch(v)) {
            fill(rectP(v), lg(hex(0x8fbfd4), hex(0xf5e2b6)), v)
            val cloud = xywh((ww - ww * 0.45f) / 2, wh * 0.38f - wh * 0.12f, ww * 0.45f, wh * 0.12f)
            motion(cloud, tracks = {
                listOf(AmbientTrack("transform.translation.x", 1 / 0.015) { ww * (((it * 0.015) % 1.0) * 1.6 - 0.8) })
            }) { fill(libCloud(cloud), Color.White.copy(alpha = 0.9f)) }
            fill(libHills(xywh(0f, wh - wh * 0.42f, ww, wh * 0.42f), true), Fr.hillBack)
            fill(libHills(xywh(0f, wh - wh * 0.3f, ww, wh * 0.3f), false), Fr.hillFront)
            for (fx in listOf(0.22f, 0.32f, 0.74f)) {
                fill(ellipseP(xywh(ww * fx - ww * 0.035f, wh * 0.8f - wh * 0.24f, ww * 0.07f, wh * 0.24f)), Fr.leafDark)
            }
        }
    }
    // mullion and transom, and a deep sill
    fill(rectP(ctr(cx, top + wh * 0.51f, ww * 0.03f, wh * 0.98f)), LibC.woodMid)
    fill(rectP(ctr(cx, top + wh * 0.42f, ww, wh * 0.02f)), LibC.woodMid)
    fill(rectP(ctr(cx, top + wh + h * 0.006f, ww * 1.34f, h * 0.018f)), Fr.marbleShade)
    fill(rectP(ctr(cx, top + wh + h * 0.018f, ww * 1.3f, h * 0.006f)), Color.Black.copy(alpha = 0.18f))
}

private fun libArch(r: Rect): Path {
    val p = Path()
    val rad = r.width / 2
    p.moveTo(r.left, r.bottom)
    p.lineTo(r.left, r.top + rad)
    p.arc(Offset(r.center.x, r.top + rad), rad, 180f, 0f, clockwise = false)
    p.lineTo(r.right, r.bottom)
    p.close()
    return p
}

/** A shutter hinged on its right edge and folded back (drawn for the left side). */
private fun libShutter(r: Rect): Path {
    val p = Path()
    p.moveTo(r.left, r.top + r.height * 0.05f); p.lineTo(r.right, r.top)
    p.lineTo(r.right, r.bottom); p.lineTo(r.left, r.bottom - r.height * 0.05f); p.close()
    for (f in listOf(0.33f, 0.66f)) {
        val y = r.top + r.height * f
        p.moveTo(r.left, y); p.lineTo(r.right, y)
    }
    return p
}

/** (Hills drawn in their own frame: `r.width * …` is measured from the window's left edge, as Swift.) */
private fun libHills(r: Rect, back: Boolean): Path {
    val p = Path()
    p.moveTo(r.left, r.bottom)
    p.lineTo(r.left, r.top + r.height * (if (back) 0.4f else 0.5f))
    p.quadTo(Offset(r.center.x, r.top + r.height * (if (back) 0.2f else 0.6f)), Offset(r.width * (if (back) 0.25f else 0.2f), r.top - r.height * 0.1f))
    p.quadTo(Offset(r.right, r.top + r.height * (if (back) 0.05f else 0.3f)), Offset(r.width * 0.8f, r.top + r.height * 0.5f))
    p.lineTo(r.right, r.bottom)
    p.close()
    return p
}

private fun libCloud(r: Rect): Path {
    val p = Path()
    p.addEllipse(xywh(r.left, r.center.y - r.height * 0.1f, r.width * 0.5f, r.height * 0.6f))
    p.addEllipse(xywh(r.left + r.width * 0.25f, r.top, r.width * 0.45f, r.height * 0.9f))
    p.addEllipse(xywh(r.left + r.width * 0.5f, r.center.y - r.height * 0.15f, r.width * 0.5f, r.height * 0.65f))
    return p
}

// MARK: The scroll shelf (armarium)

private fun WD.libScrollEnd(r: Rect, tag: Color?) {
    val d = min(r.width, r.height)
    fill(circleP(r), rg(LibC.scrollEnd, LibC.papyrusEdge, endRadius = d * 0.5f), r)
    val inner = Rect(r.left + d * 0.2f, r.top + d * 0.2f, r.right - d * 0.2f, r.bottom - d * 0.2f)
    stroke(circleP(inner), hex(0x9a7a3e).copy(alpha = 0.7f), max(0.5f, d * 0.06f))
    fill(circleP(ctr(r.center.x, r.center.y, d * 0.22f, d * 0.22f)), hex(0x5e3c14))
    if (tag != null) fill(rectP(ctr(r.center.x + d * 0.15f, r.center.y + d * 0.5f, d * 0.28f, d * 0.55f)), tag)
}

private fun WD.libShelf(w: Float, h: Float, shadow: Boolean = true) {
    val tags: List<Color?> = listOf(hex(0xb8322a), null, null, hex(0x3d6b8f), null, Fr.gold, null, null, hex(0xb8322a), null)
    if (shadow) libShadow(w, h, 0.95f)
    // pediment and cornice
    val ped = lib(0.5f, 0.06f, 0.86f, 0.1f, w, h)
    fill(libPoly(ped, 0f to 1f, 0.5f to 0f, 1f to 1f), LibC.wood, ped)
    stroke(libPoly(ped, 0f to 1f, 0.5f to 0f, 1f to 1f), LibC.woodDark, 1f)
    fill(circleP(lib(0.5f, 0.075f, 0.05f, 0.04f, w, h)), Fr.gold)
    val cor = lib(0.5f, 0.125f, 0.92f, 0.035f, w, h)
    fill(rectP(cor), LibC.woodSide, cor); stroke(rectP(cor), LibC.woodDark, 1f)
    // carcass
    val car = lib(0.5f, 0.54f, 0.82f, 0.8f, w, h)
    fill(rectP(car), LibC.wood, car); stroke(rectP(car), LibC.woodDark, 1f)
    // pigeonholes: 3 across, 4 down, each full of scroll ends
    for (i in 0 until 12) {
        val c = i % 3
        val rr = i / 3
        val cx = 0.5f + (c - 1) * 0.25f
        val cy = 0.24f + rr * 0.155f
        val hole = lib(cx, cy, 0.22f, 0.135f, w, h)
        fill(rectP(hole), lg(hex(0x2a160a), hex(0x4a2a14)), hole)
        // a pile of three, a fourth on top
        for (k in 0 until 4) {
            val dx = if (k == 3) 0f else (k - 1) * 0.068f
            val dy = if (k == 3) -0.03f else 0.03f
            libScrollEnd(lib(cx + dx + (if (k == 3) 0.034f * (if (i % 2 == 0) 1 else -1) else 0f), cy + dy, 0.07f, 0.07f, w, h),
                if (k == (i % 4)) tags[(i + k) % tags.size] else null)
        }
    }
    // a brass name plate and the plinth
    val plate = lib(0.5f, 0.88f, 0.88f, 0.05f, w, h)
    fill(rectP(plate), LibC.woodSide, plate); stroke(rectP(plate), LibC.woodDark, 1f)
    fill(rectP(lib(0.5f, 0.94f, 0.9f, 0.07f, w, h)), LibC.woodDark)
    for (fx in listOf(0.12f, 0.88f)) fill(rectP(lib(fx, 0.975f, 0.08f, 0.04f, w, h)), LibC.woodMid)
}

// MARK: Bust of Homer on a herm

private fun WD.libHomer(w: Float, h: Float, shadow: Boolean = true) {
    val stone = LibC.marble
    val line = hex(0x8f8778)
    if (shadow) libShadow(w, h, 0.62f)
    // the herm: a tapering pillar on a step
    fill(rectP(lib(0.5f, 0.965f, 0.6f, 0.05f, w, h)), Fr.marbleShade)
    val herm = lib(0.5f, 0.71f, 0.4f, 0.46f, w, h)
    fill(libPoly(herm, 0.08f to 0f, 0.92f to 0f, 1f to 1f, 0f to 1f), stone, herm)
    text("ΟΜΗΡΟΣ", lib(0.5f, 0.6f, 0.36f, 0.08f, w, h),
        TextStyle(fontFamily = SerifFamily, fontWeight = FontWeight.SemiBold, fontSize = (w * 0.075f).sp), hex(0x6f6758), minScale = 0.5f)
    // shoulders and drapery
    val bust = lib(0.5f, 0.47f, 0.6f, 0.2f, w, h)
    fill(libBust(bust), stone, bust); stroke(libBust(bust), line.copy(alpha = 0.6f), 0.6f)
    val drape = Path().apply {
        moveTo(w * 0.3f, h * 0.45f); quadTo(Offset(w * 0.62f, h * 0.55f), Offset(w * 0.42f, h * 0.54f))
        moveTo(w * 0.36f, h * 0.43f); quadTo(Offset(w * 0.7f, h * 0.5f), Offset(w * 0.5f, h * 0.5f))
    }
    stroke(drape, line, max(0.6f, w * 0.012f))
    // head: the long beard first, then the face, a cap of curls and the fillet
    val beard = lib(0.5f, 0.33f, 0.36f, 0.26f, w, h)
    fill(libBeard(beard), LibC.marble, beard); stroke(libBeard(beard), line, 0.6f)
    stroke(libBeardStrands(beard), line, max(0.5f, w * 0.008f), cap = StrokeCap.Round)
    val face = lib(0.5f, 0.24f, 0.3f, 0.25f, w, h)
    fill(ellipseP(face), hlg(Fr.marble, hex(0xe4ddcc)), face)
    for (i in 0 until 9) {
        val a = (195 + i * 18.75) * PI / 180
        val r = lib(0.5f + cos(a).toFloat() * 0.135f, 0.245f + sin(a).toFloat() * 0.105f, 0.075f, 0.065f, w, h)
        fill(circleP(r), Fr.marble); stroke(circleP(r), line, 0.6f)
    }
    val fillet = lib(0.5f, 0.185f, 0.29f, 0.022f, w, h)
    fill(capsuleP(fillet), Fr.marbleShade); stroke(capsuleP(fillet), line, 0.6f)
    // features: calm, relaxed brows over closed (blind) eyes, a straight nose, a soft
    // moustache parting over a faint, peaceful smile
    val f = Path().apply {
        for (s in listOf(-1f, 1f)) {
            moveTo(w * (0.5f + s * 0.03f), h * 0.214f); quadTo(Offset(w * (0.5f + s * 0.115f), h * 0.216f), Offset(w * (0.5f + s * 0.072f), h * 0.201f))
            moveTo(w * (0.5f + s * 0.042f), h * 0.241f); quadTo(Offset(w * (0.5f + s * 0.104f), h * 0.241f), Offset(w * (0.5f + s * 0.073f), h * 0.253f))
            moveTo(w * 0.5f, h * 0.303f); quadTo(Offset(w * (0.5f + s * 0.085f), h * 0.316f), Offset(w * (0.5f + s * 0.05f), h * 0.318f))
        }
        moveTo(w * 0.5f, h * 0.23f); lineTo(w * 0.49f, h * 0.283f); quadTo(Offset(w * 0.515f, h * 0.287f), Offset(w * 0.5f, h * 0.292f))
        moveTo(w * 0.474f, h * 0.33f); quadTo(Offset(w * 0.526f, h * 0.33f), Offset(w * 0.5f, h * 0.341f))
    }
    stroke(f, line.copy(alpha = 0.85f), max(0.6f, w * 0.011f), cap = StrokeCap.Round)
}

/** The bust's shoulders and chest, rounded on top and cut straight below. */
private fun libBust(r: Rect): Path {
    fun p(x: Float, y: Float) = Offset(r.left + x * r.width, r.top + y * r.height)
    return Path().apply {
        moveTo(p(0.12f, 1.0f))
        quadTo(p(0.0f, 0.62f), p(0.0f, 0.85f))
        quadTo(p(0.35f, 0.05f), p(0.02f, 0.15f))
        lineTo(p(0.65f, 0.05f))
        quadTo(p(1.0f, 0.62f), p(0.98f, 0.15f))
        quadTo(p(0.88f, 1.0f), p(1.0f, 0.85f))
        close()
    }
}

/** Homer's long beard, hanging from the cheeks to a rounded point. */
private fun libBeard(r: Rect): Path {
    fun p(x: Float, y: Float) = Offset(r.left + x * r.width, r.top + y * r.height)
    return Path().apply {
        moveTo(p(0.08f, 0.05f))
        quadTo(p(0.5f, 1.0f), p(0.0f, 0.85f))
        quadTo(p(0.92f, 0.05f), p(1.0f, 0.85f))
        quadTo(p(0.08f, 0.05f), p(0.5f, 0.35f))
        close()
    }
}

private fun libBeardStrands(r: Rect): Path {
    fun p(x: Float, y: Float) = Offset(r.left + x * r.width, r.top + y * r.height)
    return Path().apply {
        for (x in listOf(0.25f, 0.4f, 0.55f, 0.7f)) {
            moveTo(p(x, 0.35f)); quadTo(p(x + (0.5f - x) * 0.4f, 0.85f), p(x + 0.06f, 0.6f))
        }
    }
}

// MARK: Bronze lampstand with an oil lamp

/** The flame flickers (seamless over 2π s). */
private fun libFlicker(t: Double): Double = wingFlicker(t, 13.0, 7.0, phase = 1.0)

private fun WD.libLampstand(w: Float, h: Float, glow: Boolean = true) {
    val all = Rect(0f, 0f, w, h)
    if (glow) {
        val g = ctr(w * 0.7f, h * 0.12f, w * 1.1f, w * 1.1f)
        motion(all, pad = 0.4f, tracks = { listOf(AmbientTrack("opacity", 2 * PI) { 0.84 * libFlicker(it) }) }) {
            fill(circleP(g), rg(hex(0xffd77a).copy(alpha = 0.45f), hex(0xffd77a).copy(alpha = 0f), endRadius = w * 0.55f), g)
        }
        fill(ellipseP(lib(0.5f, 0.985f, 0.5f, 0.04f, w, h)), Color.Black.copy(alpha = 0.2f))
    }
    // tripod of lion legs
    for (s in listOf(-1f, 1f)) {
        val r = ctr(w * (0.5f + s * 0.09f), h * 0.93f, w * 0.16f, h * 0.12f)
        scaled(s, 1f, r.center) {
            fill(libPoly(r, 0.4f to 0f, 0.6f to 0f, 1f to 0.85f, 1f to 1f, 0.6f to 1f, 0.55f to 0.85f), LibC.bronze, r)
        }
    }
    fill(ellipseP(lib(0.5f, 0.875f, 0.16f, 0.025f, w, h)), hex(0x8a5a22))
    // fluted shaft with two knops
    val shaft = lib(0.5f, 0.52f, 0.045f, 0.7f, w, h)
    fill(rectP(shaft), LibC.bronze, shaft)
    for (y in listOf(0.66f, 0.36f)) {
        val k = lib(0.5f, y, 0.1f, 0.03f, w, h)
        fill(ellipseP(k), LibC.bronze, k); stroke(ellipseP(k), LibC.bronzeDark, 0.5f)
    }
    // the dish on top
    val dish = lib(0.5f, 0.165f, 0.32f, 0.04f, w, h)
    val dp = libPoly(dish, 0f to 0f, 1f to 0f, 0.75f to 1f, 0.25f to 1f)
    fill(dp, LibC.bronze, dish); stroke(dp, LibC.bronzeDark, 0.6f)
    // the clay lamp: round body, nozzle to the right, ring handle at the back
    stroke(circleP(lib(0.33f, 0.12f, 0.09f, 0.05f, w, h)), hex(0x9a4a26), max(1f, w * 0.025f))
    val noz = lib(0.62f, 0.13f, 0.2f, 0.035f, w, h)
    fill(libPoly(noz, 0f to 0.2f, 0.75f to 0.35f, 1f to 0.15f, 1f to 0.85f, 0.75f to 0.85f, 0f to 1f), lg(hex(0xd27a48), hex(0x9a4a26)), noz)
    val body = lib(0.47f, 0.128f, 0.26f, 0.055f, w, h)
    fill(ellipseP(body), lg(hex(0xe08c58), hex(0xa2522c)), body)
    stroke(ellipseP(lib(0.47f, 0.12f, 0.13f, 0.022f, w, h)), hex(0x7a3a1c), 0.7f)
    // flame
    val fl = ctr(w * 0.72f, h * (0.112f - 0.0375f), w * 0.07f, h * 0.075f)
    motion(all, anchor = Offset(0.72f, 0.112f), art = fl.inflate(max(fl.width, fl.height) * 0.4f),
        tracks = { listOf(AmbientTrack("transform.scale.y", 2 * PI) { libFlicker(it) }) }) {
        fill(libFlame(fl), lg(hex(0xfff3b0), hex(0xffb43c), hex(0xe8602a), start = UP.bottom, end = UP.top), fl)
    }
}

private fun libFlame(r: Rect): Path = Path().apply {
    moveTo(r.center.x, r.top)
    quadTo(Offset(r.center.x, r.bottom), Offset(r.right + r.width * 0.4f, r.bottom - r.height * 0.1f))
    quadTo(Offset(r.center.x, r.top), Offset(r.left - r.width * 0.4f, r.bottom - r.height * 0.1f))
}

// MARK: Wax tablet on a peg

private fun WD.libTablet(w: Float, h: Float) {
    // peg and cord
    fill(circleP(lib(0.5f, 0.06f, 0.08f, 0.08f, w, h)), LibC.woodDark)
    val cord = Path().apply {
        moveTo(w * 0.5f, h * 0.06f); lineTo(w * 0.22f, h * 0.32f)
        moveTo(w * 0.5f, h * 0.06f); lineTo(w * 0.78f, h * 0.32f)
    }
    stroke(cord, hex(0x6e4a2c), max(0.7f, w * 0.015f))
    // two wooden leaves, black wax with letters scratched in
    for (cx in listOf(0.27f, 0.73f)) {
        val leaf = lib(cx, 0.6f, 0.44f, 0.58f, w, h)
        fill(rrectP(leaf, w * 0.02f), LibC.wood, leaf); stroke(rrectP(leaf, w * 0.02f), LibC.woodDark, 0.8f)
        fill(rectP(lib(cx, 0.6f, 0.34f, 0.46f, w, h)), hex(0x2e2a20))
    }
    text("SALVE", lib(0.27f, 0.48f, 0.32f, 0.12f, w, h), luCinzel(w * 0.09f, bold = true), hex(0xd9c49a), minScale = 0.5f)
    text("ABC", lib(0.73f, 0.48f, 0.32f, 0.12f, w, h), luCinzel(w * 0.09f, bold = true), hex(0xd9c49a), minScale = 0.5f)
    for (i in 0 until 3) for (cx in listOf(0.27f, 0.73f)) {
        fill(capsuleP(lib(cx - 0.02f * (i % 2), 0.6f + i * 0.09f, 0.24f - i * 0.04f, 0.018f, w, h)), hex(0xd9c49a).copy(alpha = 0.55f))
    }
    // the stylus hanging on its string: sharp end writes, flat end rubs out
    stroke(Path().apply { moveTo(w * 0.5f, h * 0.33f); lineTo(w * 0.53f, h * 0.62f) }, hex(0x6e4a2c), 0.6f)
    val sty = lib(0.53f, 0.82f, 0.07f, 0.4f, w, h)
    fill(libPoly(sty, 0.3f to 0f, 0.7f to 0f, 0.6f to 0.85f, 0.5f to 1f, 0.4f to 0.85f), LibC.bronze, sty)
}

// MARK: Capsa

private fun WD.libCapsa(w: Float, h: Float, shadow: Boolean = true) {
    val leather = hlg(hex(0x9a4a2a), hex(0xc0663a), hex(0x7a3418))
    if (shadow) libShadow(w, h, 0.8f)
    // scrolls standing up inside, with tags
    val dys = listOf(0.04f, -0.02f, 0.01f, -0.04f, 0.05f)
    for (i in 0 until 5) {
        val x = 0.26f + i * 0.12f
        val y = 0.22f + dys[i]
        val body = lib(x, y + 0.12f, 0.11f, 0.24f, w, h)
        fill(rectP(body), hlg(LibC.papyrus, LibC.papyrusEdge), body)
        val end = lib(x, y, 0.11f, 0.05f, w, h)
        fill(ellipseP(end), LibC.scrollEnd); stroke(ellipseP(end), hex(0x9a7a3e), 0.6f)
        if (i % 2 == 0) fill(rectP(lib(x + 0.03f, y + 0.07f, 0.035f, 0.09f, w, h)), if (i == 2) hex(0x3d6b8f) else hex(0xb8322a))
    }
    // the leather drum with bronze bands
    val drum = lib(0.5f, 0.68f, 0.7f, 0.56f, w, h)
    fill(rectP(drum), leather, drum)
    val foot = lib(0.5f, 0.96f, 0.7f, 0.07f, w, h)
    fill(ellipseP(foot), leather, foot)
    stroke(ellipseP(lib(0.5f, 0.4f, 0.7f, 0.07f, w, h)), hex(0x5a2410), max(1f, w * 0.02f))
    for (y in listOf(0.5f, 0.86f)) {
        val b = lib(0.5f, y, 0.72f, 0.045f, w, h)
        fill(rectP(b), LibC.bronze, b)
    }
    // carrying strap
    val strap = Path().apply { moveTo(w * 0.16f, h * 0.5f); quadTo(Offset(w * 0.84f, h * 0.5f), Offset(w * 0.5f, h * 0.0f)) }
    stroke(strap, hex(0x5a2410), max(1.2f, w * 0.035f), cap = StrokeCap.Round)
    for (x in listOf(0.16f, 0.84f)) fill(circleP(lib(x, 0.5f, 0.06f, 0.06f, w, h)), Fr.gold)
}

// MARK: Writing desk

private fun WD.libDesk(w: Float, h: Float, shadow: Boolean = true) {
    if (shadow) libShadow(w, h, 0.95f)
    // turned legs with a stretcher
    for (x in listOf(0.1f, 0.9f)) {
        val l = lib(x, 0.79f, 0.09f, 0.4f, w, h)
        fill(libTurnedLeg(l), LibC.woodSide, l)
    }
    fill(rectP(lib(0.5f, 0.86f, 0.78f, 0.03f, w, h)), LibC.woodMid)
    // apron and top
    val apron = lib(0.5f, 0.56f, 0.96f, 0.08f, w, h)
    fill(rectP(apron), LibC.wood, apron); stroke(rectP(apron), LibC.woodDark, 1f)
    for (x in listOf(0.3f, 0.7f)) fill(circleP(lib(x, 0.56f, 0.035f, 0.035f, w, h)), Fr.gold)
    val top = lib(0.5f, 0.505f, 1.02f, 0.04f, w, h)
    val tp = libPoly(top, 0.03f to 0f, 0.97f to 0f, 1f to 1f, 0f to 1f)
    fill(tp, hex(0xb07440)); stroke(tp, LibC.woodDark, 1f)
    // a sheet of papyrus with lines of writing
    val sheet = lib(0.4f, 0.44f, 0.42f, 0.1f, w, h)
    val sp = libPoly(sheet, 0.1f to 0f, 0.95f to 0.05f, 0.9f to 1f, 0f to 0.92f)
    fill(sp, LibC.papyrus); stroke(sp, LibC.papyrusEdge, 0.7f)
    for (i in 0 until 3) fill(capsuleP(lib(0.4f, 0.415f + i * 0.024f, 0.28f - i * 0.03f, 0.009f, w, h)), Fr.ink.copy(alpha = 0.55f))
    // a rolled scroll
    val roll = lib(0.16f, 0.465f, 0.22f, 0.05f, w, h)
    fill(capsuleP(roll), lg(LibC.papyrus, LibC.papyrusEdge), roll); stroke(capsuleP(roll), hex(0x9a7a3e), 0.6f)
    fill(circleP(lib(0.06f, 0.465f, 0.03f, 0.03f, w, h)), hex(0x5e3c14))
    // bronze inkwell with its lid, and the reed pen
    val well = lib(0.78f, 0.43f, 0.12f, 0.09f, w, h)
    fill(rectP(well), LibC.bronze, well)
    val lid = lib(0.78f, 0.387f, 0.12f, 0.03f, w, h)
    fill(ellipseP(lid), hex(0xe6bd6e)); stroke(ellipseP(lid), LibC.bronzeDark, 0.6f)
    fill(circleP(lib(0.78f, 0.387f, 0.04f, 0.015f, w, h)), hex(0x1a1410))
    val pen = ctr(w * 0.86f, h * 0.33f, w * 0.3f, max(1.5f, h * 0.016f))
    rotated(-38f, pen.center) {
        fill(capsuleP(pen), hex(0xc7a35a)); stroke(capsuleP(pen), hex(0x8a6a22), 0.5f)
    }
}

private fun libTurnedLeg(r: Rect): Path {
    val p = Path()
    val x = r.center.x
    val w = r.width
    fun band(y: Float, k: Float, hh: Float) {
        p.addEllipse(xywh(x - w * k / 2, r.top + r.height * y, w * k, r.height * hh))
    }
    p.addRect(xywh(x - w * 0.22f, r.top, w * 0.44f, r.height * 0.95f))
    band(0.04f, 0.9f, 0.1f); band(0.3f, 1.0f, 0.16f); band(0.6f, 0.8f, 0.12f); band(0.88f, 0.7f, 0.12f)
    return p
}

// MARK: Reading couch (lectus)

private fun WD.libCouch(w: Float, h: Float, shadow: Boolean = true) {
    if (shadow) libShadow(w, h, 0.98f)
    // turned legs
    for (x in listOf(0.1f, 0.9f)) {
        val l = lib(x, 0.86f, 0.07f, 0.24f, w, h)
        fill(libTurnedLeg(l), LibC.bronze, l)
    }
    // frame
    val fr = lib(0.5f, 0.73f, 0.94f, 0.06f, w, h)
    fill(rectP(fr), LibC.wood, fr); stroke(rectP(fr), LibC.woodDark, 1f)
    fill(rectP(lib(0.5f, 0.715f, 0.9f, 0.008f, w, h)), Fr.gold.copy(alpha = 0.8f))
    // striped mattress
    fill(rrectP(lib(0.5f, 0.655f, 0.9f, 0.09f, w, h), h * 0.03f), hex(0xf1e2c0))
    for (i in 0 until 6) fill(rectP(lib(0.13f + i * 0.148f, 0.655f, 0.045f, 0.09f, w, h)), hex(0xb8322a).copy(alpha = 0.85f))
    // the curved headrest (fulcrum), trimmed in bronze, with a medallion at its foot
    val all = Rect(0f, 0f, w, h)
    stroke(libFulcrumCurve(all), LibC.woodMid, w * 0.045f, cap = StrokeCap.Round)
    stroke(libFulcrumCurve(all), hex(0xd9a95a), w * 0.012f, cap = StrokeCap.Round)
    val med = lib(0.075f, 0.665f, 0.065f, 0.065f, w, h)
    fill(circleP(med), LibC.bronze, med); stroke(circleP(med), LibC.bronzeDark, 0.6f)
    // a soft cushion and an open scroll left on the couch
    val cush = lib(0.25f, 0.575f, 0.24f, 0.1f, w, h)
    rotated(-8f, cush.center) { fill(capsuleP(cush), lg(hex(0x4f7a3a), hex(0x355a29)), cush) }
    val open = lib(0.62f, 0.592f, 0.2f, 0.05f, w, h)
    fill(rectP(open), LibC.papyrus); stroke(rectP(open), LibC.papyrusEdge, 0.6f)
    for (x in listOf(0.51f, 0.73f)) {
        val r = lib(x, 0.59f, 0.05f, 0.075f, w, h)
        fill(capsuleP(r), hlg(LibC.papyrus, LibC.papyrusEdge), r); stroke(capsuleP(r), hex(0x9a7a3e), 0.6f)
    }
    for (i in 0 until 2) fill(capsuleP(lib(0.62f, 0.58f + i * 0.02f, 0.13f, 0.006f, w, h)), Fr.ink.copy(alpha = 0.5f))
}

private fun libFulcrumCurve(r: Rect): Path {
    fun p(x: Float, y: Float) = Offset(r.left + x * r.width, r.top + y * r.height)
    return Path().apply {
        moveTo(p(0.075f, 0.66f))
        quadTo(p(0.06f, 0.47f), p(0.02f, 0.56f))
        quadTo(p(0.13f, 0.46f), p(0.08f, 0.42f))
        quadTo(p(0.27f, 0.61f), p(0.17f, 0.55f))
    }
}

// MARK: Virgil's Aeneid on its stand

private fun WD.libAeneid(w: Float, h: Float, shadow: Boolean = true) {
    if (shadow) libShadow(w, h, 0.6f)
    // a slender bronze stand: three legs, a column, a sloping rest
    for (s in listOf(-1f, 1f)) {
        val r = ctr(w * (0.5f + s * 0.09f), h * 0.91f, w * 0.2f, h * 0.16f)
        scaled(s, 1f, r.center) { fill(libPoly(r, 0.4f to 0f, 0.6f to 0f, 1f to 0.9f, 1f to 1f, 0.7f to 1f), LibC.bronze, r) }
    }
    val col = lib(0.5f, 0.66f, 0.05f, 0.42f, w, h)
    fill(rectP(col), LibC.bronze, col)
    val knop = lib(0.5f, 0.62f, 0.12f, 0.035f, w, h)
    fill(ellipseP(knop), LibC.bronze, knop); stroke(ellipseP(knop), LibC.bronzeDark, 0.5f)
    val rest = lib(0.5f, 0.445f, 0.96f, 0.05f, w, h)
    val rp = libPoly(rest, 0.06f to 0f, 0.94f to 0f, 1f to 1f, 0f to 1f)
    fill(rp, LibC.wood, rest); stroke(rp, LibC.woodDark, 0.8f)
    // the open scroll: papyrus sheet between two rolled ends with gilded knobs
    val sheet = lib(0.5f, 0.31f, 0.66f, 0.24f, w, h)
    fill(rectP(sheet), LibC.papyrus); stroke(rectP(sheet), LibC.papyrusEdge, 0.6f)
    text("ARMA VIRVMQVE CANO", lib(0.5f, 0.235f, 0.6f, 0.05f, w, h), luCinzel(w * 0.05f, bold = true), Fr.ink, minScale = 0.3f)
    for (i in 0 until 4) {
        fill(capsuleP(lib(0.5f - (i % 2) * 0.03f, 0.29f + i * 0.04f, 0.52f - (i % 2) * 0.06f, 0.012f, w, h)), Fr.ink.copy(alpha = 0.45f))
    }
    for (x in listOf(0.14f, 0.86f)) {
        val r = lib(x, 0.31f, 0.11f, 0.3f, w, h)
        fill(capsuleP(r), hlg(hex(0xd9c08a), LibC.papyrus, hex(0xb8995a)), r); stroke(capsuleP(r), hex(0x9a7a3e), 0.6f)
        for (y in listOf(0.145f, 0.475f)) {
            val k = lib(x, y, 0.07f, 0.07f, w, h)
            fill(circleP(k), rg(hex(0xfff0b0), Fr.gold, hex(0x8e6410), center = Offset(0.35f, 0.35f), endRadius = w * 0.04f), k)
        }
    }
    // the red title tag
    fill(libPoly(lib(0.86f, 0.55f, 0.07f, 0.12f, w, h), 0f to 0f, 1f to 0f, 1f to 1f, 0.5f to 0.8f, 0f to 1f), hex(0xb8322a))
}

// MARK: Card thumbnails

/** The part of each drawing's box that holds the picture (x0, x1, y0, y1), so the card can frame it. */
private val libraryThumbBox: Map<String, FloatArray> = mapOf(
    "lib_tablet" to floatArrayOf(0.03f, 0.97f, 0.02f, 1.0f),
    "lib_lamp" to floatArrayOf(0.22f, 0.88f, 0.04f, 0.5f),       // the lamp itself, on the top of its stand
    "lib_shelf" to floatArrayOf(0.05f, 0.95f, 0.0f, 1.0f),
    "lib_capsa" to floatArrayOf(0.08f, 0.98f, 0.08f, 1.0f),
    "lib_desk" to floatArrayOf(0.0f, 1.0f, 0.27f, 1.0f),
    "lib_couch" to floatArrayOf(0.0f, 1.0f, 0.42f, 1.0f),
    "lib_homer" to floatArrayOf(0.17f, 0.83f, 0.1f, 1.0f),
    "lib_virgil" to floatArrayOf(0.06f, 0.94f, 0.12f, 1.0f),
)

@Composable
fun LibraryThumb(id: String, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.clipToBounds()) {
        WingCanvas(Modifier.fillMaxSize()) { sz ->
            val w = sz.width
            val h = sz.height
            val b = libraryThumbBox[id] ?: floatArrayOf(0f, 1f, 0f, 1f)
            val f = min(w * 0.9f / (b[1] - b[0]), h * 0.86f / (b[3] - b[2]))
            val x = (w - f) / 2 + (0.5f - (b[0] + b[1]) / 2) * f
            val y = (h - f) / 2 + (0.5f - (b[2] + b[3]) / 2) * f
            clipped(Rect(0f, 0f, w, h)) { moved(x, y) { libThing(id, false, f, f) } }
        }
    }
}
