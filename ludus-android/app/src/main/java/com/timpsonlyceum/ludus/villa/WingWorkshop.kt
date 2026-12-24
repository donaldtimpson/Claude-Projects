package com.timpsonlyceum.ludus.villa

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import com.timpsonlyceum.ludus.core.AmbientTrack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// MARK: - Wing: Workshop (WingWorkshop.swift; see VillaEstate.kt)
//
// The officina: a plastered workroom with a stone dado, a ceiling beam, a hanging oil lamp, a tool
// board (tongs, saw, dividers, set square) and an arched window onto the hills and an aqueduct. The
// back row stands against the wall (forge, water clock, Archimedes' screw, glass furnace); the front
// row stands on the flagstones (steam ball, anvil, potter's wheel, herb trough). Fire flickers,
// water drips and climbs, the steam ball spins. Every piece is drawn in unit space of its box
// (`wkAt(x, y, w, h)` = Swift's `.at(x, y, w, h, s)`), so the same drawing serves the room and the card.

val workshopItems: List<VillaItem> = listOf(
    VillaItem("wrk_herbs", "Herb Garden", VillaCategory.garden, VillaPrice.denarii(50), "Mint, rosemary and thyme, for cooking and medicine.", "workshop"),
    VillaItem("wrk_anvil", "Anvil and Hammer", VillaCategory.garden, VillaPrice.denarii(60), "Beat hot iron into shape.", "workshop"),
    VillaItem("wrk_wheel", "Potter's Wheel", VillaCategory.garden, VillaPrice.denarii(80), "Spin wet clay into pots.", "workshop"),
    VillaItem("wrk_forge", "Forge", VillaCategory.garden, VillaPrice.denarii(105), "Hot enough to soften iron for the smith.", "workshop"),
    VillaItem("wrk_glass", "Glass Furnace", VillaCategory.garden, VillaPrice.denarii(120), "Romans blew glass into cups and bottles.", "workshop"),
    VillaItem("wrk_clock", "Water Clock", VillaCategory.garden, VillaPrice.denarii(135), "A clepsydra: dripping water tells the time.", "workshop"),
    VillaItem("wrk_screw", "Archimedes' Screw", VillaCategory.garden, VillaPrice.denarii(165), "Turn the handle and water climbs uphill.", "workshop"),
    VillaItem("wrk_steam", "Steam Ball", VillaCategory.garden, VillaPrice.denarii(240), "Hero of Alexandria's aeolipile, spun by steam.", "workshop"),
)

/** Feet at canvas fractions (x, y), box `size` canvas-widths; `shadow` = stands on the floor. */
private class WkSpot(val x: Float, val y: Float, val size: Float, val shadow: Float)

private val workshopSpots: Map<String, WkSpot> = mapOf(
    "wrk_forge" to WkSpot(0.155f, 0.68f, 0.31f, 0.9f),
    "wrk_clock" to WkSpot(0.405f, 0.665f, 0.22f, 0.6f),
    "wrk_screw" to WkSpot(0.61f, 0.70f, 0.27f, 0.0f),
    "wrk_glass" to WkSpot(0.87f, 0.68f, 0.26f, 0.85f),
    "wrk_steam" to WkSpot(0.15f, 0.965f, 0.27f, 0.75f),
    "wrk_anvil" to WkSpot(0.385f, 0.935f, 0.2f, 0.6f),
    "wrk_wheel" to WkSpot(0.62f, 0.95f, 0.23f, 0.8f),
    "wrk_herbs" to WkSpot(0.865f, 0.975f, 0.22f, 0.85f),
)

@Composable
internal fun WorkshopRoom(s: WingState) {
    WingRoom(floor = hex(0xb79c76), floorLine = 0.62f) { w, h ->
        val things = workshopItems.filter { s.has(it.id) }.mapNotNull { item ->
            workshopSpots[item.id]?.let { p ->
                WingPlaced(item.id, p.x, p.y, p.size, z = p.y, wholeBox = true) { sz ->
                    val bw = sz.width
                    val bh = sz.height
                    val side = w * p.size
                    // ZStack(alignment: .bottom): the shadow sits on the box's bottom, nudged down
                    if (p.shadow > 0f) {
                        fill(ellipseP(ctr(bw / 2, bh - side * 0.045f + side * 0.035f, side * p.shadow, side * 0.09f)), Color.Black.copy(alpha = 0.18f))
                    }
                    // the clock stands mirrored, its pillar beside the forge
                    if (item.id == "wrk_clock") scaled(-1f, 1f, Offset(bw / 2, bh / 2)) { wkArt(item.id, false, bw, bh) }
                    else wkArt(item.id, false, bw, bh)
                }
            }
        }
        WingStage(s, w, h, things) {
            WingCanvas(Modifier.fillMaxSize()) { wkBackdrop(w, h, soot = s.has("wrk_forge")) }
        }
    }
}

@Composable
fun WorkshopThumb(id: String, modifier: Modifier = Modifier) {
    Box(modifier.clipToBounds()) {
        WingCanvas(Modifier.fillMaxSize()) { sz ->
            val side = min(sz.width, sz.height) * 0.92f
            // smoke and steam stay inside the card's picture
            clipped(Rect(0f, 0f, sz.width, sz.height)) {
                moved(sz.width / 2 - side / 2, sz.height - side - sz.height * 0.03f) { wkArt(id, true, side, side) }
            }
        }
    }
}

private fun WD.wkArt(id: String, thumb: Boolean, w: Float, h: Float) {
    when (id) {
        "wrk_forge" -> wkForge(w, h, chimney = !thumb)
        "wrk_clock" -> wkWaterClock(w, h)
        "wrk_screw" -> wkScrew(w, h)
        "wrk_glass" -> wkGlassFurnace(w, h)
        "wrk_steam" -> wkSteamBall(w, h)
        "wrk_anvil" -> wkAnvil(w, h)
        "wrk_wheel" -> wkPottersWheel(w, h)
        "wrk_herbs" -> wkHerbTrough(w, h)
    }
}

// MARK: Palette and drawing helpers

private object WkK {
    val iron = hex(0x4d4846); val ironHi = hex(0x8f8882); val ironDeep = hex(0x2b2826)
    val bronze = hex(0xb7803d); val bronzeHi = hex(0xebbd6a); val bronzeDeep = hex(0x7a4e20)
    val wood = hex(0x94623a); val woodHi = hex(0xbb8653); val woodDeep = hex(0x5e3b1e)
    val brick = hex(0xae5b3e); val brickDeep = hex(0x7e3b25); val mortar = hex(0xd9b88f)
    val stone = hex(0xb9ab90); val stoneDeep = hex(0x8d7e65)
    val clay = hex(0xb5552f); val clayHi = hex(0xd9824f); val clayDeep = hex(0x8a3b1f)
    val fireCore = hex(0xfff2b0); val fireMid = hex(0xffb440); val fireEdge = hex(0xe2512a)
    val glass = hex(0x6fc0b2); val glassDeep = hex(0x3f8f86)
    val water = hex(0x5fa6c4); val waterDeep = hex(0x3f7f9a)
    val soot = hex(0x3a2a22)
}

/** SwiftUI's `.clear` at the end of a gradient from `c` (fades without darkening). */
private fun wkClear(c: Color): Color = c.copy(alpha = 0f)

/** Swift's `.at(x, y, bw, bh, s)`: the unit rect (x, y, bw, bh) of a `w × h` surface. */
private fun wkAt(x: Float, y: Float, bw: Float, bh: Float, w: Float, h: Float): Rect =
    ctr((x + bw / 2) * w, (y + bh / 2) * h, max(0.1f, bw * w), max(0.1f, bh * h))

private fun wkPoly(r: Rect, vararg pts: Pair<Float, Float>): Path = polyP(r, *pts)

/** A rectangle with a round top (doorways, oven mouths, windows). */
private fun wkArch(r: Rect): Path {
    val rad = r.width / 2
    val k = 0.5523f
    val cy = r.top + min(rad, r.height)
    return Path().apply {
        moveTo(r.left, r.bottom)
        lineTo(r.left, cy)
        curveTo(Offset(r.center.x, r.top), Offset(r.left, cy - k * (cy - r.top)), Offset(r.center.x - k * rad, r.top))
        curveTo(Offset(r.right, cy), Offset(r.center.x + k * rad, r.top), Offset(r.right, cy - k * (cy - r.top)))
        lineTo(r.right, r.bottom)
        close()
    }
}

/** Mortar joints: `rows` courses, `cols` blocks per course, every other course staggered. */
private fun wkBricks(r: Rect, rows: Int, cols: Int): Path {
    val p = Path()
    val rh = r.height / rows
    val cw = r.width / cols
    for (i in 0..rows) { val y = r.top + i * rh; p.moveTo(r.left, y); p.lineTo(r.right, y) }
    for (i in 0 until rows) {
        val y0 = r.top + i * rh
        val shift = if (i % 2 == 0) 0f else cw / 2
        var x = r.left + shift
        while (x < r.right) { if (x > r.left) { p.moveTo(x, y0); p.lineTo(x, y0 + rh) }; x += cw }
    }
    return p
}

/** A teardrop flame, point up. */
private fun wkFlame(r: Rect): Path = unitPath(r) { u ->
    moveTo(u(0.5f, 0f))
    curveTo(u(1f, 0.72f), u(0.62f, 0.28f), u(1f, 0.42f))
    quadTo(u(0f, 0.72f), u(0.5f, 1.12f))
    curveTo(u(0.5f, 0f), u(0f, 0.42f), u(0.38f, 0.28f))
    close()
}

private val wkFlameInk get() = lg(WkK.fireEdge, WkK.fireMid, WkK.fireCore)

/** `n` tongues of flame, each flickering about its base, filling a `fw × fh` frame. */
private fun WD.wkFire(n: Int, fw: Float, fh: Float) {
    val wide = if (n == 1) 0.8f else 0.5f
    val wd = wide.toDouble()
    fun x(i: Int): Double = if (n == 1) 0.1 else i.toDouble() / (n - 1) * (1 - wd)
    fun tall(i: Int, t: Double): Double {
        val fi = i.toDouble()
        return (if (i == n / 2) 1.0 else 0.72) * (0.82 + 0.12 * sin(t * 9 + fi * 2.1) + 0.06 * sin(t * 23 + fi * 4))
    }
    val fr = Rect(0f, 0f, fw, fh)
    sprites(fr, n, 2 * PI, Size(wide, 1f), pose = { i, t ->
        val hh = tall(i, t)
        WingPose(x(i) + wd / 2, 1 - hh / 2, sx = 1.0, sy = hh)
    }) { sz -> val r = Rect(0f, 0f, sz.width, sz.height); fill(wkFlame(r), wkFlameInk, r) }
    sprites(fr, n, 2 * PI, Size(wide * 0.4f, 0.5f), pose = { i, t ->
        val hh = tall(i, t)
        WingPose(x(i) + wd / 2, 1 - hh / 4, sx = 1.0, sy = hh)
    }) { sz -> fill(wkFlame(Rect(0f, 0f, sz.width, sz.height)), WkK.fireCore.copy(alpha = 0.9f)) }
}

/** Draws `art` laid out in the unit rect (x, y, bw, bh) of the `w × h` surface (a nested `Art`). */
private inline fun WD.wkIn(x: Float, y: Float, bw: Float, bh: Float, w: Float, h: Float, art: WD.(Float, Float) -> Unit) {
    val r = wkAt(x, y, bw, bh, w, h)
    moved(r.left, r.top) { art(r.width, r.height) }
}

// MARK: The empty room

private fun WD.wkBackdrop(w: Float, h: Float, soot: Boolean) {
    val fy = h * 0.62f
    // warm plaster, a little darker toward the ceiling
    val pl = ctr(w / 2, (fy - h) / 2, w * 3, fy + h)
    fill(rectP(pl), lg(hex(0xc4a578), hex(0xdcc398)), pl)
    // soot breathed up the wall by years of fires (left, behind the forge)
    if (soot) {
        val r = ctr(w * 0.155f, h * 0.2f, w * 0.45f, h * 0.55f)
        val c = hex(0x6b5440).copy(alpha = 0.3f)
        fill(ellipseP(r), rg(c, wkClear(c), endRadius = w * 0.2f), r)
    }
    // stone dado
    val dado = ctr(w / 2, fy - h * 0.075f, w * 3, h * 0.15f)
    fill(rectP(dado), lg(WkK.stone, WkK.stoneDeep), dado)
    stroke(wkBricks(dado, 2, 27), WkK.stoneDeep.copy(alpha = 0.9f), 1f)
    fill(rectP(ctr(w / 2, fy - h * 0.15f, w * 3, max(1f, h * 0.008f))), hex(0xe6d3ad))
    // ceiling beam with joist ends
    val beam = ctr(w / 2, h * 0.0225f, w * 3, h * 0.045f)
    fill(rectP(beam), lg(WkK.woodHi, WkK.woodDeep), beam)
    for (i in -4 until 13) fill(rectP(ctr(w * (0.06f + i * 0.125f), h * 0.06f, w * 0.035f, h * 0.03f)), WkK.woodDeep)
    // sunlight from the window, falling across the floor
    val all = Rect(0f, 0f, w, h)
    val sun = hex(0xfff4d6)
    fill(wkPoly(all, 0.415f to 0.40f, 0.585f to 0.40f, 0.84f to 0.88f, 0.5f to 0.88f), lg(sun.copy(alpha = 0.22f), sun.copy(alpha = 0f)), all)
    val win = ctr(w * 0.5f, h * 0.25f, w * 0.2f, h * 0.3f)
    moved(win.left, win.top) { wkWindow(win.width, win.height) }
    val tb = ctr(w * 0.845f, h * 0.2f, w * 0.25f, h * 0.15f)
    moved(tb.left, tb.top) { wkToolBoard(tb.width, tb.height) }
    val lamp = ctr(w * 0.3f, h * 0.145f, w * 0.08f, h * 0.2f)
    moved(lamp.left, lamp.top) { wkHangingLamp(lamp.width, lamp.height) }
    // flagstones
    stroke(wkFlagstones(ctr(w / 2, fy + h * 0.7f, w * 3, h * 1.4f)), hex(0x6b5638).copy(alpha = 0.28f), 1f)
}

private fun wkFlagstones(r: Rect): Path {
    val p = Path()
    var y = r.top
    var rowH = r.height * 0.045f
    var row = 0
    while (y < r.bottom) {
        p.moveTo(r.left, y); p.lineTo(r.right, y)
        val cw = rowH * 2.6f
        var x = r.left + (if (row % 2 == 0) 0f else cw * 0.5f) + (row % 3) * cw * 0.2f
        while (x < r.right) { p.moveTo(x, y); p.lineTo(x, y + rowH); x += cw }
        y += rowH; rowH *= 1.18f; row += 1
    }
    return p
}

private fun WD.wkWindow(w: Float, h: Float) {
    // stone surround and sill
    val sr = wkAt(0f, 0f, 1f, 0.94f, w, h)
    fill(wkArch(sr), lg(WkK.stone, WkK.stoneDeep), sr)
    wkIn(0.12f, 0.08f, 0.76f, 0.8f, w, h) { iw, ih ->
        val a = Rect(0f, 0f, iw, ih)
        clipped(wkArch(a)) {
            fill(rectP(a), lg(hex(0x9cc3cf), hex(0xf1ddb0)), a)
            // a drifting cloud
            fun cx(t: Double): Double = (t * 0.01) % 1.6 - 0.4
            sprites(a, 1, 160.0, Size(0.4f, 0.07f), fps = 5.0, pose = { _, t -> WingPose(cx(t) + 0.2, 0.275) }) { sz ->
                fill(capsuleP(Rect(0f, 0f, sz.width, sz.height)), Color.White.copy(alpha = 0.85f))
            }
            sprites(a, 1, 160.0, Size(0.22f, 0.07f), fps = 5.0, pose = { _, t -> WingPose(cx(t) + 0.21, 0.235) }) { sz ->
                fill(capsuleP(Rect(0f, 0f, sz.width, sz.height)), Color.White.copy(alpha = 0.85f))
            }
            // hills and an aqueduct striding across them
            fill(ellipseP(wkAt(-0.4f, 0.62f, 1.3f, 0.5f, iw, ih)), Fr.hillBack)
            fill(ellipseP(wkAt(0.3f, 0.7f, 1.2f, 0.5f, iw, ih)), Fr.hillFront)
            fill(rectP(wkAt(-0.1f, 0.5f, 1.2f, 0.04f, iw, ih)), hex(0xd8c39a))
            for (i in 0 until 4) {
                fill(wkArch(wkAt(-0.06f + i * 0.3f, 0.56f, 0.2f, 0.2f, iw, ih)), hex(0x86a35a))
                fill(rectP(wkAt(0.14f + i * 0.3f - 0.3f, 0.54f, 0.1f, 0.22f, iw, ih)), hex(0xc9ae80))
            }
            fill(rectP(wkAt(-0.1f, 0.54f, 1.2f, 0.025f, iw, ih)), hex(0xc9ae80))
            fill(ellipseP(wkAt(0.68f, 0.48f, 0.1f, 0.3f, iw, ih)), Fr.leafDark)
        }
    }
    // the sill
    val sill = wkAt(-0.06f, 0.88f, 1.12f, 0.08f, w, h)
    fill(rrectP(sill, 1f), lg(hex(0xe2d4b6), WkK.stoneDeep), sill)
}

private fun WD.wkToolBoard(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    fill(rrectP(all, 2f), lg(WkK.woodHi, WkK.wood), all)
    stroke(rrectP(all, 2f), WkK.woodDeep, 1f)
    for (i in 0 until 4) fill(circleP(wkAt(0.1f + i * 0.25f, 0.1f, 0.05f, 0.08f, w, h)), WkK.woodDeep)
    // tongs
    stroke(unitPath(all) { u -> moveTo(u(0.12f, 0.14f)); lineTo(u(0.07f, 0.9f)); moveTo(u(0.12f, 0.14f)); lineTo(u(0.2f, 0.9f)) },
        WkK.iron, 2f, cap = StrokeCap.Round)
    // saw: wooden handle, toothed iron blade
    fill(rrectP(wkAt(0.28f, 0.16f, 0.08f, 0.2f, w, h), 2f), WkK.woodDeep)
    fill(unitPath(all) { u ->
        moveTo(u(0.3f, 0.36f)); lineTo(u(0.36f, 0.36f))
        for (k in 0 until 7) { val y = 0.36f + k * 0.08f; lineTo(u(0.38f, y + 0.04f)); lineTo(u(0.36f, y + 0.08f)) }
        lineTo(u(0.3f, 0.9f)); close()
    }, WkK.ironHi)
    // dividers (a compass) for laying out circles
    stroke(unitPath(all) { u -> moveTo(u(0.6f, 0.18f)); lineTo(u(0.52f, 0.88f)); moveTo(u(0.6f, 0.18f)); lineTo(u(0.7f, 0.88f)) },
        WkK.bronze, 2.2f, cap = StrokeCap.Round)
    fill(circleP(wkAt(0.575f, 0.13f, 0.05f, 0.1f, w, h)), WkK.bronzeHi)
    // set square
    stroke(wkPoly(all, 0.8f to 0.2f, 0.8f to 0.86f, 0.96f to 0.86f), WkK.bronze, 2f)
}

private fun WD.wkHangingLamp(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    // three chains to a bronze lamp
    stroke(unitPath(all) { u -> moveTo(u(0.5f, 0f)); lineTo(u(0.5f, 0.55f)); lineTo(u(0.15f, 0.78f)); moveTo(u(0.5f, 0.55f)); lineTo(u(0.85f, 0.78f)) },
        WkK.bronzeDeep, 1f)
    val g = wkAt(-0.5f, 0.48f, 2f, 0.5f, w, h)
    val gc = WkK.fireMid.copy(alpha = 0.35f)
    fill(circleP(g), rg(gc, wkClear(gc), endRadius = w * 0.9f), g)
    sprites(all, 1, 2 * PI, Size(0.18f, 0.12f), pose = { _, t ->
        val f = 0.85 + 0.15 * sin(t * 11) * sin(t * 3)
        WingPose(0.87, 0.84 - 0.06 * f, sx = 1.0, sy = f)
    }) { sz -> val r = Rect(0f, 0f, sz.width, sz.height); fill(wkFlame(r), wkFlameInk, r) }
    // lamp body: a boat-shaped bowl with a spout
    fill(unitPath(all) { u ->
        moveTo(u(0.05f, 0.8f)); quadTo(u(0.95f, 0.84f), u(0.5f, 0.74f))
        quadTo(u(0.05f, 0.8f), u(0.4f, 1.02f))
    }, lg(WkK.bronzeHi, WkK.bronzeDeep), all)
}

// MARK: The items

/** The forge fire's glow breathes (seamless over 2π s). */
private fun wkForgeGlow(t: Double): Double = 0.78 + 0.22 * sin(t * 3) * sin(t * 2 + 1)

private fun WD.wkForge(w: Float, h: Float, chimney: Boolean) {
    val all = Rect(0f, 0f, w, h)
    val glowing = { _: Size -> listOf(AmbientTrack("opacity", 2 * PI) { wkForgeGlow(it) }) }
    if (chimney) {
        val r = wkAt(0.37f, -1.42f, 0.26f, 1.5f, w, h)
        fill(rectP(r), lg(hex(0x7a6248), hex(0xb79b75)), r)
    } else {
        val r = wkAt(0.37f, -0.02f, 0.26f, 0.1f, w, h)
        fill(rectP(r), lg(hex(0x9a8060), hex(0xb79b75)), r)
    }
    // hood
    fill(wkPoly(all, 0.06f to 0.3f, 0.94f to 0.3f, 0.64f to 0.06f, 0.36f to 0.06f), lg(hex(0xa48764), hex(0xc7ab84)), all)
    fill(rrectP(wkAt(0.03f, 0.28f, 0.94f, 0.04f, w, h), 1f), WkK.stoneDeep)
    val g1 = ctr(w * 0.5f, h * 0.36f, w * 0.84f, h * 0.36f)
    motion(g1, tracks = glowing) {
        val c = WkK.fireMid.copy(alpha = 0.5f)
        fill(ellipseP(g1), rg(c, wkClear(c), endRadius = w * 0.34f), g1)
    }
    // brick hearth with a glowing ash pit
    val hearth = wkAt(0.05f, 0.5f, 0.9f, 0.5f, w, h)
    fill(rectP(hearth), lg(WkK.brick, WkK.brickDeep), hearth)
    stroke(wkBricks(hearth, 5, 5), WkK.mortar.copy(alpha = 0.55f), 1f)
    fill(wkArch(wkAt(0.34f, 0.7f, 0.32f, 0.3f, w, h)), WkK.soot)
    val g2 = ctr(w * 0.5f, h * 0.85f, w * 0.32f, h * 0.3f)
    motion(g2, tracks = glowing) {
        val c = WkK.fireMid.copy(alpha = 0.75f)
        fill(wkArch(g2), rg(c, wkClear(c), center = UP.bottom, endRadius = w * 0.18f), g2)
    }
    // stone top, coal bed, fire
    val top = wkAt(0.02f, 0.46f, 0.96f, 0.07f, w, h)
    fill(rrectP(top, 2f), lg(hex(0xcfc2a6), WkK.stoneDeep), top)
    fill(ellipseP(wkAt(0.18f, 0.41f, 0.56f, 0.09f, w, h)), WkK.soot)
    // glowing coals
    sprites(all, 7, 2 * PI / 4, Size(0.06f, 0.045f), pose = { i, t ->
        WingPose(0.25 + i * 0.065, 0.4475 + (if (i % 2 == 0) 0.0 else 0.02), opacity = 0.55 + 0.45 * sin(t * 4 + i * 1.3))
    }) { sz ->
        val r = Rect(0f, 0f, sz.width, sz.height)
        fill(circleP(r), rg(WkK.fireMid, hex(0x8a2e14), center = UP.top, endRadius = w * 0.04f), r)
    }
    wkIn(0.26f, 0.15f, 0.4f, 0.3f, w, h) { fw, fh -> wkFire(3, fw, fh) }
    // sparks
    sprites(all, 4, 1 / 0.8, Size(0.025f, 0.025f), pose = { i, t ->
        val ph = (t * 0.8 + i * 0.25) % 1.0
        WingPose(0.4625 + 0.14 * sin(i * 2.3 + ph * 4), 0.3125 - 0.22 * ph, opacity = 1 - ph)
    }) { sz -> fill(circleP(Rect(0f, 0f, sz.width, sz.height)), WkK.fireCore) }
    // bellows, nozzle into the fire, pumping (squeezed)
    val bel = ctr(w * 0.84f, h * 0.385f, w * 0.32f, h * 0.17f)
    motion(bel, tracks = { listOf(AmbientTrack("transform.scale.y", 2 * PI / 2.2) { 1 - 0.12 * (1 + sin(it * 2.2)) / 0.88 }) }) {
        fill(wkPoly(bel, 0.97f to 0.06f, 0.28f to 0.4f, 0.28f to 0.6f, 0.97f to 0.94f), lg(hex(0x8a5a36), hex(0x5e3b22)), bel)
        stroke(unitPath(bel) { u -> moveTo(u(0.97f, 0.06f)); lineTo(u(0.28f, 0.4f)); moveTo(u(0.97f, 0.94f)); lineTo(u(0.28f, 0.6f)) },
            WkK.woodHi, 2f, cap = StrokeCap.Round)
    }
    fill(wkPoly(wkAt(0.6f, 0.3f, 0.14f, 0.17f, w, h), 0.3f to 0.4f, 0f to 0.5f, 0.3f to 0.6f), WkK.iron)
}

private fun WD.wkAnvil(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    // the stump, rings on its top
    val st = wkAt(0.28f, 0.66f, 0.44f, 0.32f, w, h)
    fill(rectP(st), hlg(WkK.woodHi, WkK.woodDeep), st)
    val stTop = wkAt(0.28f, 0.62f, 0.44f, 0.08f, w, h)
    fill(ellipseP(stTop), lg(WkK.woodHi, WkK.wood), stTop)
    fill(ellipseP(wkAt(0.27f, 0.94f, 0.46f, 0.06f, w, h)), WkK.woodDeep.copy(alpha = 0.9f))
    stroke(unitPath(all) { u -> moveTo(u(0.36f, 0.7f)); lineTo(u(0.38f, 0.96f)); moveTo(u(0.6f, 0.72f)); lineTo(u(0.62f, 0.95f)) },
        WkK.woodDeep.copy(alpha = 0.6f), 1f)
    // the anvil: horn to the left, a heavy waist and foot
    fill(unitPath(all) { u ->
        moveTo(u(0.06f, 0.42f))
        quadTo(u(0.32f, 0.36f), u(0.16f, 0.36f))
        lineTo(u(0.88f, 0.36f)); lineTo(u(0.88f, 0.46f)); lineTo(u(0.65f, 0.48f))
        lineTo(u(0.6f, 0.56f)); lineTo(u(0.72f, 0.6f)); lineTo(u(0.72f, 0.65f))
        lineTo(u(0.28f, 0.65f)); lineTo(u(0.28f, 0.6f)); lineTo(u(0.4f, 0.56f))
        lineTo(u(0.36f, 0.48f))
        quadTo(u(0.06f, 0.42f), u(0.2f, 0.47f))
        close()
    }, lg(WkK.ironHi, WkK.ironDeep), all)
    fill(rectP(wkAt(0.32f, 0.36f, 0.56f, 0.015f, w, h)), Color.White.copy(alpha = 0.35f))
    // a red-hot bar on the horn, cooling and glowing
    motion(all, tracks = { listOf(AmbientTrack("opacity", PI) { 0.75 + 0.25 * sin(it * 2) }) }) {
        val bar = wkAt(0.12f, 0.31f, 0.34f, 0.05f, w, h)
        fill(capsuleP(bar), hlg(WkK.fireEdge, WkK.fireCore), bar)
        blurFill(capsuleP(wkAt(0.1f, 0.27f, 0.38f, 0.12f, w, h)), WkK.fireMid.copy(alpha = 0.3f), 2f)
    }
    // the hammer resting on the face
    val handle = ctr(w * 0.8f, h * 0.24f, w * 0.46f, w * 0.045f)
    rotated(-24f, handle.center) { fill(capsuleP(handle), hlg(WkK.woodHi, WkK.wood), handle) }
    val head = ctr(w * 0.6f, h * 0.3f, w * 0.1f, w * 0.2f)
    rotated(-24f, head.center) { fill(rrectP(head, 1.5f), hlg(WkK.ironHi, WkK.iron), head) }
}

private fun WD.wkPottersWheel(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    // a finished jug waiting beside the wheel
    val jn = wkAt(0.065f, 0.72f, 0.07f, 0.12f, w, h)
    fill(rectP(jn), hlg(WkK.clayHi, WkK.clayDeep), jn)
    val jb = wkAt(0.0f, 0.8f, 0.2f, 0.2f, w, h)
    fill(ellipseP(jb), hlg(WkK.clayHi, WkK.clayDeep), jb)
    fill(capsuleP(wkAt(0.05f, 0.71f, 0.1f, 0.03f, w, h)), WkK.clayHi)
    // heavy kick wheel below, turning
    val kw = wkAt(0.16f, 0.8f, 0.7f, 0.18f, w, h)
    fill(ellipseP(kw), lg(WkK.woodHi, WkK.woodDeep), kw)
    fill(rectP(wkAt(0.16f, 0.88f, 0.7f, 0.04f, w, h)), WkK.woodDeep)
    // spokes going round
    sprites(all, 4, 2 * PI / 2.4, Size(0.02f, 0.07f), pose = { i, t ->
        val a = t * 2.4 + i * PI / 2
        WingPose(0.51 + 0.3 * cos(a), 0.855, opacity = if (sin(a) > 0) 1.0 else 0.31)
    }) { sz -> fill(rectP(Rect(0f, 0f, sz.width, sz.height)), WkK.woodDeep.copy(alpha = 0.8f)) }
    // shaft and wheel head
    val shaft = wkAt(0.47f, 0.52f, 0.08f, 0.32f, w, h)
    fill(rectP(shaft), hlg(WkK.woodHi, WkK.woodDeep), shaft)
    val wh = wkAt(0.24f, 0.48f, 0.54f, 0.09f, w, h)
    fill(ellipseP(wh), lg(WkK.woodHi, WkK.wood), wh)
    fill(rectP(wkAt(0.24f, 0.52f, 0.54f, 0.03f, w, h)), WkK.woodDeep)
    // the wet clay pot, spinning (a sheen sliding round it)
    fill(unitPath(all) { u ->
        moveTo(u(0.4f, 0.2f)); lineTo(u(0.62f, 0.2f))
        quadTo(u(0.6f, 0.31f), u(0.58f, 0.25f))
        quadTo(u(0.6f, 0.52f), u(0.76f, 0.44f))
        lineTo(u(0.42f, 0.52f))
        quadTo(u(0.42f, 0.31f), u(0.26f, 0.44f))
        quadTo(u(0.4f, 0.2f), u(0.44f, 0.25f))
        close()
    }, hlg(hex(0xb8775a), hex(0x8a4e38)), all)
    sprites(all, 1, 2 * PI / 5, Size(0.03f, 0.2f), pose = { _, t -> WingPose(0.395 + 0.22 * (0.5 + 0.5 * sin(t * 5)), 0.4) }) { sz ->
        fill(capsuleP(Rect(0f, 0f, sz.width, sz.height)), Color.White.copy(alpha = 0.28f))
    }
    fill(ellipseP(wkAt(0.415f, 0.19f, 0.19f, 0.035f, w, h)), hex(0x6e3a28))
    clipped(wkAt(0.3f, 0.3f, 0.42f, 0.22f, w, h)) {
        stroke(unitPath(all) { u -> for (y in listOf(0.36f, 0.42f, 0.47f)) { moveTo(u(0.33f, y)); lineTo(u(0.69f, y)) } },
            hex(0x6e3a28).copy(alpha = 0.35f), 0.8f)
    }
    // a bowl of water for wetting the hands
    val bowl = wkAt(0.8f, 0.88f, 0.2f, 0.1f, w, h)
    fill(ellipseP(bowl), lg(WkK.clayHi, WkK.clayDeep), bowl)
    fill(ellipseP(wkAt(0.82f, 0.885f, 0.16f, 0.04f, w, h)), WkK.water)
}

private fun wkDome(r: Rect): Path = unitPath(r) { u ->
    moveTo(u(0.08f, 1.0f)); curveTo(u(0.5f, 0.14f), u(0.04f, 0.5f), u(0.22f, 0.14f))
    curveTo(u(0.92f, 1.0f), u(0.78f, 0.14f), u(0.96f, 0.5f))
    close()
}

private fun WD.wkGlassFurnace(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    val glowing = { _: Size -> listOf(AmbientTrack("opacity", 2 * PI) { 0.8 + 0.2 * sin(it * 3) * sin(it + 2) }) }
    // flue with a shimmer of heat
    val flue = wkAt(0.43f, 0.02f, 0.14f, 0.16f, w, h)
    fill(rectP(flue), lg(WkK.brickDeep, WkK.brick), flue)
    sprites(all, 2, 1 / 0.4, Size(0.26f, 0.2f), pose = { i, t ->
        val ph = (t * 0.4 + i * 0.5) % 1.0
        WingPose(0.5 + 0.11 * ph, -0.02 - 0.31 * ph, scale = (0.16 + 0.1 * ph) / 0.26, opacity = 1 - ph)
    }) { sz -> fill(circleP(Rect(0f, 0f, sz.width, sz.height)), hex(0x8a7a6a).copy(alpha = 0.35f)) }
    // beehive dome of brick and clay
    fill(wkDome(all), lg(hex(0xc98a5e), WkK.brick, WkK.brickDeep, start = UP.topLeading, end = UP.bottomTrailing), all)
    clipped(wkDome(all)) {
        stroke(unitPath(all) { u -> for (y in listOf(0.34f, 0.5f, 0.66f, 0.82f)) { moveTo(u(0.05f, y)); quadTo(u(0.95f, y), u(0.5f, y - 0.06f)) } },
            WkK.mortar.copy(alpha = 0.4f), 1f)
    }
    // the glory hole, white-hot
    val g1 = ctr(w * 0.5f, h * 0.6f, w * 0.6f, h * 0.6f)
    motion(g1, tracks = glowing) {
        val c = WkK.fireMid.copy(alpha = 0.55f)
        fill(circleP(g1), rg(c, wkClear(c), endRadius = w * 0.3f), g1)
    }
    fill(circleP(wkAt(0.33f, 0.46f, 0.34f, 0.3f, w, h)), WkK.soot)
    val g2 = ctr(w * 0.5f, h * 0.61f, w * 0.28f, h * 0.24f)
    motion(g2, tracks = glowing) {
        fill(circleP(g2), rg(WkK.fireCore, WkK.fireMid, WkK.fireEdge, endRadius = w * 0.14f), g2)
    }
    val base = wkAt(0.04f, 0.92f, 0.92f, 0.08f, w, h)
    fill(rectP(base), lg(WkK.stone, WkK.stoneDeep), base)
    // a blowpipe with a glowing gather of glass
    val pipe = ctr(w * 0.76f, h * 0.43f, w * 0.6f, w * 0.025f)
    rotated(-32f, pipe.center) { fill(capsuleP(pipe), WkK.iron) }
    val gather = wkAt(0.47f, 0.54f, 0.1f, 0.1f, w, h)
    fill(circleP(gather), rg(WkK.fireCore, WkK.fireMid, endRadius = w * 0.05f), gather)
    // finished glass at the foot: a flask and a beaker
    wkIn(0.0f, 0.66f, 0.2f, 0.34f, w, h) { fw, fh -> wkFlask(fw, fh) }
    wkIn(0.8f, 0.76f, 0.18f, 0.24f, w, h) { fw, fh -> wkBeaker(fw, fh) }
}

private fun WD.wkFlask(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    fill(unitPath(all) { u ->
        moveTo(u(0.4f, 0f)); lineTo(u(0.6f, 0f)); lineTo(u(0.6f, 0.4f))
        quadTo(u(0.5f, 1f), u(1.15f, 0.85f)); quadTo(u(0.4f, 0.4f), u(-0.15f, 0.85f))
        close()
    }, hlg(WkK.glass.copy(alpha = 0.9f), WkK.glassDeep.copy(alpha = 0.85f)), all)
    fill(capsuleP(wkAt(0.24f, 0.55f, 0.08f, 0.25f, w, h)), Color.White.copy(alpha = 0.55f))
}

private fun WD.wkBeaker(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    fill(wkPoly(all, 0.05f to 0f, 0.95f to 0f, 0.8f to 1f, 0.2f to 1f), hlg(hex(0x8fd3e6).copy(alpha = 0.85f), hex(0x4b98b5).copy(alpha = 0.85f)), all)
    fill(ellipseP(wkAt(0.05f, -0.08f, 0.9f, 0.16f, w, h)), Color.White.copy(alpha = 0.5f))
    fill(capsuleP(wkAt(0.24f, 0.2f, 0.1f, 0.6f, w, h)), Color.White.copy(alpha = 0.55f))
}

/** One fill every 40 seconds: the water rises, the float lifts the pointer up the hours. */
/** One fill every 40 s; at rest (t = 0) it stands 60 % through one, so a still cover shows its water. */
private fun wkClockLevel(t: Double): Double = 0.86 - 0.34 * ((t / 40 + 0.6) % 1.0)

private fun WD.wkWaterClock(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    // marble pillar ruled with the hours
    val pil = wkAt(0.56f, 0.1f, 0.24f, 0.84f, w, h)
    fill(rectP(pil), hlg(Fr.marble, Fr.marbleShade), pil)
    fill(rectP(wkAt(0.53f, 0.07f, 0.3f, 0.04f, w, h)), Fr.marbleShade)
    stroke(unitPath(all) { u ->
        for (i in 0..11) { val y = 0.2f + i * 0.05f; moveTo(u(0.6f, y)); lineTo(u(if (i % 3 == 0) 0.76f else 0.7f, y)) }
    }, hex(0x8a6a22), 1f)
    // the receiving vessel, cut away to show its water
    val ves = wkAt(0.15f, 0.42f, 0.36f, 0.5f, w, h)
    fill(rrectP(ves, 2f), hex(0xe8f1f0).copy(alpha = 0.75f))
    sprites(all, 1, 40.0, Size(0.36f, 0.4f), fps = 5.0, pose = { _, t ->
        val l = wkClockLevel(t)
        WingPose(0.33, (l + 0.92) / 2, sx = 1.0, sy = (0.92 - l) / 0.4)
    }) { sz -> val r = Rect(0f, 0f, sz.width, sz.height); fill(rectP(r), lg(WkK.water, WkK.waterDeep), r) }
    sprites(all, 1, 40.0, Size(0.36f, 0.012f), fps = 5.0, pose = { _, t -> WingPose(0.33, wkClockLevel(t) + 0.006) }) { sz ->
        fill(rectP(Rect(0f, 0f, sz.width, sz.height)), Color.White.copy(alpha = 0.5f))
    }
    stroke(rrectP(ves, 2f), WkK.bronze, 2f)
    fill(rectP(wkAt(0.13f, 0.42f, 0.4f, 0.025f, w, h)), WkK.bronze)
    // float, rod and gold pointer
    sprites(all, 1, 40.0, Size(0.37f, 0.405f), fps = 5.0, pose = { _, t -> WingPose(0.405, wkClockLevel(t) - 0.1975) }) { sz ->
        val bw = sz.width
        val bh = sz.height
        fill(capsuleP(wkAt(0f, 0.901f, 0.595f, 0.099f, bw, bh)), WkK.woodHi)
        fill(rectP(wkAt(0.27f, 0.074f, 0.054f, 0.84f, bw, bh)), WkK.bronzeDeep)
        fill(wkPoly(wkAt(0.27f, 0f, 0.73f, 0.148f, bw, bh), 0f to 0.2f, 0.75f to 0.2f, 1f to 0.5f, 0.75f to 0.8f, 0f to 0.8f), Fr.gold)
    }
    // the upper tank on its bracket, dripping
    fill(rectP(wkAt(0.4f, 0.17f, 0.18f, 0.025f, w, h)), WkK.bronzeDeep)
    val tank = wkAt(0.06f, 0.1f, 0.34f, 0.16f, w, h)
    fill(unitPath(tank) { u -> moveTo(u(0f, 0f)); lineTo(u(1f, 0f)); quadTo(u(0.5f, 1f), u(0.98f, 0.95f)); quadTo(u(0f, 0f), u(0.02f, 0.95f)) },
        lg(WkK.bronzeHi, WkK.bronzeDeep), tank)
    fill(ellipseP(wkAt(0.08f, 0.09f, 0.3f, 0.035f, w, h)), WkK.water)
    fill(rectP(wkAt(0.215f, 0.25f, 0.03f, 0.03f, w, h)), WkK.bronzeDeep)
    // a drop falling (56 drops to a fill)
    sprites(all, 1, 40.0, Size(0.04f, 0.05f), pose = { _, t ->
        val d = (t * 1.4) % 1.0
        WingPose(0.23, 0.305 + (wkClockLevel(t) - 0.3) * d * d)
    }) { sz -> fill(wkFlame(Rect(0f, 0f, sz.width, sz.height)), WkK.water) }
    // plinth
    val pl = wkAt(0.1f, 0.92f, 0.76f, 0.08f, w, h)
    fill(rectP(pl), lg(Fr.marble, Fr.marbleShade), pl)
}

private fun WD.wkScrew(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    // tub of water at the low end
    val tub = wkAt(0.0f, 0.8f, 0.3f, 0.2f, w, h)
    fill(rectP(tub), hlg(WkK.woodHi, WkK.woodDeep), tub)
    stroke(unitPath(tub) { u -> for (x in listOf(0.25f, 0.5f, 0.75f)) { moveTo(u(x, 0f)); lineTo(u(x, 1f)) } }, WkK.woodDeep.copy(alpha = 0.6f), 1f)
    fill(rectP(wkAt(0.0f, 0.86f, 0.3f, 0.02f, w, h)), WkK.iron)
    val tw = wkAt(0.0f, 0.77f, 0.3f, 0.07f, w, h)
    fill(ellipseP(tw), lg(WkK.water, WkK.waterDeep), tw)
    // trestle under the middle
    stroke(unitPath(all) { u -> moveTo(u(0.38f, 1f)); lineTo(u(0.49f, 0.58f)); lineTo(u(0.6f, 1f)) }, WkK.woodDeep, 3f, cap = StrokeCap.Round)
    // trough and post at the high end, water pouring in and running off
    fill(rectP(wkAt(0.9f, 0.36f, 0.05f, 0.64f, w, h)), WkK.woodDeep)
    fill(wkPoly(all, 0.74f to 0.3f, 1.0f to 0.33f, 1.0f to 0.39f, 0.76f to 0.36f), lg(WkK.woodHi, WkK.wood), all)
    val pour = ctr(w * 0.8525f, h * 0.31f, w * 0.035f, h * 0.08f)
    motion(pour, tracks = { listOf(AmbientTrack("opacity", 2 * PI / 6) { 0.7 + 0.3 * sin(it * 6) }) }) {
        fill(capsuleP(pour), WkK.water)
    }
    fill(rectP(wkAt(0.78f, 0.315f, 0.22f, 0.02f, w, h)), WkK.water.copy(alpha = 0.8f))
    // the screw itself: a wooden drum wound with a helix, turning so the water climbs
    val drum = ctr(w * 0.47f, h * 0.56f, w * 0.92f, w * 0.2f)
    rotated(-36f, drum.center) { wkScrewDrum(drum) }
    // crank at the top
    stroke(unitPath(all) { u -> moveTo(u(0.84f, 0.29f)); lineTo(u(0.9f, 0.2f)); lineTo(u(0.96f, 0.22f)) },
        WkK.iron, 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fill(capsuleP(wkAt(0.94f, 0.16f, 0.035f, 0.08f, w, h)), WkK.woodHi)
}

private fun WD.wkScrewDrum(d: Rect) {
    clipped(capsuleP(d)) {
        fill(capsuleP(d), lg(WkK.woodHi, WkK.woodDeep), d)
        // the helix: its turns slide up the drum, one turn every 2.2 s
        motion(d, tracks = { s -> listOf(AmbientTrack("transform.translation.x", 1 / 0.45) { s.width / 7.0 * ((it * 0.45) % 1.0) }) }) {
            stroke(unitPath(d) { u -> for (i in -2 until 10) { val x = i / 7f; moveTo(u(x + 0.06f, 0f)); lineTo(u(x - 0.06f, 1f)) } }, WkK.water, 5f)
            stroke(unitPath(d) { u -> for (i in -2 until 10) { val x = (i + 0.5f) / 7f; moveTo(u(x + 0.06f, 0f)); lineTo(u(x - 0.06f, 1f)) } }, WkK.woodDeep, 3f)
        }
        // three iron bands (an HStack of maxWidth cells, 8 pt apart, inside 14 pt of padding)
        val cw = (d.width - 28f - 16f) / 3
        for (i in 0 until 3) {
            val cx = d.left + 14f + cw / 2 + i * (cw + 8f)
            fill(rectP(Rect(cx - 1.5f, d.top, cx + 1.5f, d.bottom)), WkK.iron)
        }
        stroke(capsuleP(d), WkK.woodDeep, 1f)
        fill(capsuleP(Rect(d.left + 10f, d.top + 2f, d.right - 10f, d.top + 5f)), Color.White.copy(alpha = 0.18f))
    }
}

private fun WD.wkSteamBall(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    val a = 0.0           // the ball's turn, drawn once (the motion spins it)
    val cx = 0.5f
    val cy = 0.3f
    val r = 0.15f
    // stone hearth with a fire under the boiler
    val hearth = wkAt(0.12f, 0.88f, 0.76f, 0.12f, w, h)
    fill(rectP(hearth), lg(WkK.stone, WkK.stoneDeep), hearth)
    stroke(wkBricks(hearth, 1, 4), WkK.stoneDeep, 1f)
    wkIn(0.28f, 0.7f, 0.44f, 0.2f, w, h) { fw, fh -> wkFire(3, fw, fh) }
    // the bronze boiler on short legs
    stroke(unitPath(all) { u -> moveTo(u(0.3f, 0.72f)); lineTo(u(0.26f, 0.88f)); moveTo(u(0.7f, 0.72f)); lineTo(u(0.74f, 0.88f)) },
        WkK.bronzeDeep, 2.5f, cap = StrokeCap.Round)
    fill(unitPath(all) { u -> moveTo(u(0.2f, 0.52f)); lineTo(u(0.8f, 0.52f)); quadTo(u(0.5f, 0.8f), u(0.84f, 0.8f)); quadTo(u(0.2f, 0.52f), u(0.16f, 0.8f)) },
        lg(WkK.bronzeHi, WkK.bronze, WkK.bronzeDeep, start = UP.topLeading, end = UP.bottomTrailing), all)
    val rim = wkAt(0.17f, 0.5f, 0.66f, 0.05f, w, h)
    fill(capsuleP(rim), lg(WkK.bronzeHi, WkK.bronze), rim)
    // the steam pipe up to the ball's pivot
    val pipe = wkAt(0.47f, cy, 0.06f, 0.21f, w, h)
    fill(rectP(pipe), hlg(WkK.bronzeHi, WkK.bronzeDeep), pipe)
    // the ball
    val ball = wkAt(cx - r, cy - r, 2 * r, 2 * r, w, h)
    fill(circleP(ball), rg(listOf(WkK.bronzeHi, WkK.bronze, WkK.bronzeDeep), center = Offset(0.35f, 0.32f), endRadius = w * 0.18f), ball)
    // seams, nozzles and steam, all turning with it
    motion(all, anchor = Offset(cx, cy), tracks = { listOf(AmbientTrack("transform.rotation.z", 2 * PI / 2.6) { it * 2.6 }) }) {
        stroke(unitPath(all) { u ->
            for (k in 0 until 2) {
                val b = a + k * PI / 2
                moveTo(u(cx + r * 0.95f * cos(b).toFloat(), cy + r * 0.95f * sin(b).toFloat()))
                lineTo(u(cx - r * 0.95f * cos(b).toFloat(), cy - r * 0.95f * sin(b).toFloat()))
            }
        }, WkK.bronzeDeep.copy(alpha = 0.45f), 1f)
        // two bent nozzles, puffing steam backward as it spins
        for (k in 0 until 2) {
            val b = a + k * PI
            val ux = cos(b).toFloat()
            val uy = sin(b).toFloat()
            val tx = (-sin(b)).toFloat()
            val ty = cos(b).toFloat()   // direction of travel
            val base = Offset(cx + ux * r * 0.9f, cy + uy * r * 0.9f)
            val elbow = Offset(cx + ux * r * 1.4f, cy + uy * r * 1.4f)
            val tip = Offset(elbow.x - tx * 0.07f, elbow.y - ty * 0.07f)
            val noz = unitPath(all) { u -> moveTo(u(base.x, base.y)); lineTo(u(elbow.x, elbow.y)); lineTo(u(tip.x, tip.y)) }
            stroke(noz, WkK.bronzeDeep, w * 0.04f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            stroke(noz, WkK.bronzeHi, w * 0.015f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            for (j in 0 until 4) {
                val fj = j.toFloat()
                val back = b - j * 0.45 - 0.25
                val rr = r * (1.55f + fj * 0.14f)
                val sz = 0.07f + fj * 0.03f
                fill(circleP(wkAt(cx + rr * cos(back).toFloat() - sz / 2, cy + rr * sin(back).toFloat() - sz / 2, sz, sz, w, h)),
                    Color.White.copy(alpha = (0.75 - j * 0.17).toFloat()))
            }
        }
    }
    fill(circleP(wkAt(cx - 0.025f, cy - 0.025f, 0.05f, 0.05f, w, h)), WkK.bronzeDeep)
}

private fun WD.wkHerbTrough(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    // soil
    fill(ellipseP(wkAt(0.06f, 0.6f, 0.88f, 0.08f, w, h)), hex(0x5a3e28))
    // mint: broad bright leaves
    for (i in 0 until 16) {
        val ang = i * 2.39996
        val rr = sqrt(i / 16.0)
        val x = 0.22f + 0.15f * (rr * cos(ang)).toFloat()
        val y = 0.47f + 0.14f * (rr * sin(ang)).toFloat()
        val lf = ctr(x * w, y * h, w * 0.075f, w * 0.1f)
        rotated((i * 47).toFloat(), lf.center) {
            fill(ellipseP(lf), lg(if (i % 3 == 0) hex(0x9fd06a) else hex(0x79b44e), hex(0x4f8a34)), lf)
            fill(capsuleP(ctr(lf.center.x, lf.center.y, 0.8f, lf.height - 2f)), hex(0x3f7a2c).copy(alpha = 0.55f))
        }
    }
    // rosemary: tall needled stems with pale blue flowers
    stroke(unitPath(all) { u ->
        for (i in 0 until 5) {
            val x0 = 0.5f
            val top = 0.08f + (i % 2) * 0.08f
            val x1 = 0.38f + i * 0.06f
            moveTo(u(x0, 0.64f)); lineTo(u(x1, top))
            for (kk in 1..9) {
                val k = kk * 0.1f
                val x = x0 + (x1 - x0) * k
                val y = 0.64f + (top - 0.64f) * k
                moveTo(u(x, y)); lineTo(u(x - 0.035f, y - 0.03f))
                moveTo(u(x, y)); lineTo(u(x + 0.035f, y - 0.03f))
            }
        }
    }, hex(0x3f6a44), 1.4f, cap = StrokeCap.Round)
    for (i in 0 until 5) fill(circleP(wkAt(0.4f + i * 0.05f, 0.2f + ((i * 7) % 5) * 0.06f, 0.035f, 0.035f, w, h)), hex(0xa9c4ee))
    // thyme: a low cushion of tiny leaves and pink-purple flowers
    for (i in 0 until 30) {
        val ang = i * 2.39996
        val rr = sqrt(i / 30.0)
        val x = 0.79f + 0.14f * (rr * cos(ang)).toFloat()
        val y = 0.5f + 0.12f * (rr * sin(ang)).toFloat()
        fill(circleP(wkAt(x - 0.03f, y - 0.03f, 0.06f, 0.06f, w, h)), if (i % 3 == 0) hex(0x5f7d3d) else hex(0x7f9d56))
    }
    for (i in 0 until 8) {
        val ang = i * 2.2 + 0.5
        fill(circleP(wkAt(0.775f + 0.11f * cos(ang).toFloat(), 0.46f + 0.08f * sin(ang).toFloat(), 0.035f, 0.035f, w, h)), hex(0xc996d6))
    }
    // terracotta trough with a raised garland
    fill(wkPoly(all, 0.04f to 0.66f, 0.96f to 0.66f, 0.9f to 1f, 0.1f to 1f), lg(WkK.clayHi, WkK.clay), all)
    val lip = wkAt(0.02f, 0.62f, 0.96f, 0.07f, w, h)
    fill(rrectP(lip, 1.5f), lg(hex(0xe39563), WkK.clayHi), lip)
    stroke(unitPath(all) { u ->
        moveTo(u(0.14f, 0.76f))
        for (i in 0 until 4) { val x = 0.14f + i * 0.18f; quadTo(u(x + 0.18f, 0.76f), u(x + 0.09f, 0.9f)) }
    }, hex(0xe8a070), 1.5f)
    for (i in 0 until 5) fill(circleP(wkAt(0.125f + i * 0.18f, 0.745f, 0.03f, 0.03f, w, h)), hex(0xe8a070))
}
