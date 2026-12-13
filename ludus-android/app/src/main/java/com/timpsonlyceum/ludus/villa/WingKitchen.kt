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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.ludus.core.AmbientTrack
import com.timpsonlyceum.ludus.core.SerifFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// MARK: - Wing: Kitchen (WingKitchen.swift; see VillaEstate.kt)
//
// The culina: whitewashed walls over a red dado, a herringbone brick floor (opus spicatum), a beam
// hung with garlic and onions, a little barred window, and — as in many Pompeian kitchens — the
// household shrine (lararium) painted with its guardian serpent, its lamp always lit. A plank shelf
// waits for the honey and the garum; the bread oven and the cooking hearth stand against the back
// wall, the oil jars, grain mill, market table and fig basket on the floor in front. Smoke rises
// from the oven, pots steam, the mill handle turns. Drawn in unit space like the Workshop.

val kitchenItems: List<VillaItem> = listOf(
    VillaItem("kit_figs", "Fig Basket", VillaCategory.garden, VillaPrice.denarii(40), "Fresh figs from the villa's own trees.", "kitchen"),
    VillaItem("kit_honey", "Honey Pots", VillaCategory.garden, VillaPrice.denarii(45), "Romans sweetened food with honey; sugar was a rare medicine from India.", "kitchen"),
    VillaItem("kit_garum", "Garum Jar", VillaCategory.garden, VillaPrice.denarii(50), "A salty fish sauce Romans put on almost everything.", "kitchen"),
    VillaItem("kit_amphorae", "Olive Oil Jars", VillaCategory.garden, VillaPrice.denarii(60), "Olive oil for cooking, for lamps, and for washing: Romans oiled their skin and scraped it clean.", "kitchen"),
    VillaItem("kit_hearth", "Cooking Hearth", VillaCategory.garden, VillaPrice.denarii(80), "Pots bubbled on a raised stone hearth.", "kitchen"),
    VillaItem("kit_quern", "Grain Mill", VillaCategory.garden, VillaPrice.denarii(90), "Two stones grind wheat into flour.", "kitchen"),
    VillaItem("kit_oven", "Bread Oven", VillaCategory.garden, VillaPrice.denarii(105), "Round loaves were marked in eight slices before baking.", "kitchen"),
    VillaItem("kit_table", "Market Table", VillaCategory.garden, VillaPrice.denarii(120), "Fruit, cheese and eggs, ready to sell.", "kitchen"),
)

/** Feet at canvas fractions (x, y), box `size` canvas-widths; `shadow` = width of its floor shadow. */
private class KtSpot(val x: Float, val y: Float, val size: Float, val shadow: Float)

private val kitchenSpots: Map<String, KtSpot> = mapOf(
    "kit_oven" to KtSpot(0.17f, 0.69f, 0.34f, 0.9f),
    "kit_hearth" to KtSpot(0.81f, 0.68f, 0.33f, 0.9f),
    "kit_honey" to KtSpot(0.425f, 0.475f, 0.13f, 0.0f),
    "kit_garum" to KtSpot(0.575f, 0.475f, 0.12f, 0.0f),
    "kit_amphorae" to KtSpot(0.11f, 0.965f, 0.24f, 0.8f),
    "kit_quern" to KtSpot(0.335f, 0.935f, 0.22f, 0.8f),
    "kit_table" to KtSpot(0.625f, 0.975f, 0.36f, 0.9f),
    "kit_figs" to KtSpot(0.895f, 0.975f, 0.17f, 0.75f),
)

@Composable
internal fun KitchenRoom(s: WingState) {
    WingRoom(floor = hex(0xb8714a), floorLine = 0.62f) { w, h ->
        val things = kitchenItems.filter { s.has(it.id) }.mapNotNull { item ->
            kitchenSpots[item.id]?.let { p ->
                WingPlaced(item.id, p.x, p.y, p.size, z = p.y, wholeBox = true) { sz ->
                    val side = w * p.size
                    // ZStack(alignment: .bottom): the shadow sits on the box's bottom, nudged down
                    if (p.shadow > 0f) {
                        fill(ellipseP(ctr(sz.width / 2, sz.height - side * 0.045f + side * 0.035f, side * p.shadow, side * 0.09f)), Color.Black.copy(alpha = 0.2f))
                    }
                    ktArt(item.id, sz.width, sz.height)
                }
            }
        }
        WingStage(s, w, h, things) {
            WingCanvas(Modifier.fillMaxSize()) { ktBackdrop(w, h) }
        }
    }
}

@Composable
fun KitchenThumb(id: String, modifier: Modifier = Modifier) {
    Box(modifier.clipToBounds()) {
        WingCanvas(Modifier.fillMaxSize()) { sz ->
            val side = min(sz.width, sz.height) * 0.92f
            // smoke and steam stay inside the card's picture
            clipped(Rect(0f, 0f, sz.width, sz.height)) {
                moved(sz.width / 2 - side / 2, sz.height - side - sz.height * 0.03f) { ktArt(id, side, side) }
            }
        }
    }
}

private fun WD.ktArt(id: String, w: Float, h: Float) {
    when (id) {
        "kit_oven" -> ktBreadOven(w, h)
        "kit_hearth" -> ktHearth(w, h)
        "kit_honey" -> ktHoneyPots(w, h)
        "kit_garum" -> ktGarum(w, h)
        "kit_amphorae" -> ktOilJars(w, h)
        "kit_quern" -> ktQuern(w, h)
        "kit_table" -> ktTable(w, h)
        "kit_figs" -> ktFigBasket(w, h)
    }
}

// MARK: Palette and drawing helpers

private object KtK {
    val bronze = hex(0xb7803d); val bronzeHi = hex(0xebbd6a); val bronzeDeep = hex(0x7a4e20)
    val wood = hex(0x94623a); val woodHi = hex(0xbb8653); val woodDeep = hex(0x5e3b1e)
    val brick = hex(0xae5b3e); val brickDeep = hex(0x7e3b25); val mortar = hex(0xd9b88f)
    val stone = hex(0xb9ab90); val stoneDeep = hex(0x8d7e65)
    val basalt = hex(0x77706a); val basaltDeep = hex(0x4c4642)
    val clay = hex(0xb5552f); val clayHi = hex(0xd9824f); val clayDeep = hex(0x8a3b1f)
    val plaster = hex(0xeee0c0); val plasterShade = hex(0xd9c49a)
    val fireCore = hex(0xfff2b0); val fireMid = hex(0xffb440); val fireEdge = hex(0xe2512a)
    val soot = hex(0x3a2a22)
    val crust = hex(0xc98a45); val crustDeep = hex(0x95592a)
    val fig = hex(0x5e2d5a); val figHi = hex(0x8d5384)
    val honey = hex(0xeaa82e)
    val linen = hex(0xf1e6cc)
}

/** SwiftUI's `.clear` at the end of a gradient from `c` (fades without darkening). */
private fun ktClear(c: Color): Color = c.copy(alpha = 0f)

/** Swift's `.at(x, y, bw, bh, s)`: the unit rect (x, y, bw, bh) of a `w × h` surface. */
private fun ktAt(x: Float, y: Float, bw: Float, bh: Float, w: Float, h: Float): Rect =
    ctr((x + bw / 2) * w, (y + bh / 2) * h, max(0.1f, bw * w), max(0.1f, bh * h))

private fun ktPoly(r: Rect, vararg pts: Pair<Float, Float>): Path = polyP(r, *pts)

/** Draws `art` laid out in the unit rect (x, y, bw, bh) of the `w × h` surface (a nested `Art`). */
private inline fun WD.ktIn(x: Float, y: Float, bw: Float, bh: Float, w: Float, h: Float, art: WD.(Float, Float) -> Unit) {
    val r = ktAt(x, y, bw, bh, w, h)
    moved(r.left, r.top) { art(r.width, r.height) }
}

/** A rectangle with a round top. */
private fun ktArch(r: Rect): Path {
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

private fun ktBricks(r: Rect, rows: Int, cols: Int): Path {
    val p = Path()
    val rh = r.height / rows
    val cw = r.width / cols
    for (i in 0..rows) { val y = r.top + i * rh; p.moveTo(r.left, y); p.lineTo(r.right, y) }
    for (i in 0 until rows) {
        val y0 = r.top + i * rh
        var x = r.left + (if (i % 2 == 0) 0f else cw / 2)
        while (x < r.right) { if (x > r.left) { p.moveTo(x, y0); p.lineTo(x, y0 + rh) }; x += cw }
    }
    return p
}

private fun ktFlame(r: Rect): Path = unitPath(r) { u ->
    moveTo(u(0.5f, 0f))
    curveTo(u(1f, 0.72f), u(0.62f, 0.28f), u(1f, 0.42f))
    quadTo(u(0f, 0.72f), u(0.5f, 1.12f))
    curveTo(u(0.5f, 0f), u(0f, 0.42f), u(0.38f, 0.28f))
    close()
}

private val ktFlameInk get() = lg(KtK.fireEdge, KtK.fireMid, KtK.fireCore)

/** `n` tongues of flame, each flickering about its base; `phase` offsets the flicker. */
private fun WD.ktFire(n: Int, phase: Double, fw: Float, fh: Float) {
    val wide = if (n == 1) 0.8f else 0.5f
    val wd = wide.toDouble()
    fun x(i: Int): Double = if (n == 1) 0.1 else i.toDouble() / (n - 1) * (1 - wd)
    fun tall(i: Int, t: Double): Double {
        val fi = i.toDouble()
        val u = t + phase
        return (if (i == n / 2) 1.0 else 0.72) * (0.82 + 0.12 * sin(u * 9 + fi * 2.1) + 0.06 * sin(u * 23 + fi * 4))
    }
    val fr = Rect(0f, 0f, fw, fh)
    sprites(fr, n, 2 * PI, Size(wide, 1f), pose = { i, t ->
        val hh = tall(i, t)
        WingPose(x(i) + wd / 2, 1 - hh / 2, sx = 1.0, sy = hh)
    }) { sz -> val r = Rect(0f, 0f, sz.width, sz.height); fill(ktFlame(r), ktFlameInk, r) }
    sprites(fr, n, 2 * PI, Size(wide * 0.4f, 0.5f), pose = { i, t ->
        val hh = tall(i, t)
        WingPose(x(i) + wd / 2, 1 - hh / 4, sx = 1.0, sy = hh)
    }) { sz -> fill(ktFlame(Rect(0f, 0f, sz.width, sz.height)), KtK.fireCore.copy(alpha = 0.9f)) }
}

/** A log end: `Circle().fill(woodHi).overlay(Circle().stroke(woodDeep, 1).padding(2))`. */
private fun WD.ktLog(r: Rect) {
    fill(circleP(r), KtK.woodHi)
    stroke(circleP(Rect(r.left + 2f, r.top + 2f, r.right - 2f, r.bottom - 2f)), KtK.woodDeep, 1f)
}

// MARK: The empty room

private fun WD.ktBackdrop(w: Float, h: Float) {
    val fy = h * 0.62f
    val pl = ctr(w / 2, (fy - h) / 2, w * 3, fy + h)
    fill(rectP(pl), lg(hex(0xe6d3ad), KtK.plaster), pl)
    // red dado with an ochre line
    val dado = ctr(w / 2, fy - h * 0.08f, w * 3, h * 0.16f)
    fill(rectP(dado), lg(hex(0xa8432f), hex(0x8a3324)), dado)
    fill(rectP(ctr(w / 2, fy - h * 0.16f, w * 3, max(1f, h * 0.01f))), Fr.ochre)
    // beam, with garlic and onions hanging from it
    val beam = ctr(w / 2, h * 0.0225f, w * 3, h * 0.045f)
    fill(rectP(beam), lg(KtK.woodHi, KtK.woodDeep), beam)
    for (i in -4 until 13) fill(rectP(ctr(w * (0.06f + i * 0.125f), h * 0.06f, w * 0.035f, h * 0.03f)), KtK.woodDeep)
    ktPlace(ctr(w * 0.765f, h * 0.14f, w * 0.07f, h * 0.2f)) { a, b -> ktHangingString(hex(0xf3ead8), hex(0xcbb99a), 5, a, b) }
    ktPlace(ctr(w * 0.675f, h * 0.125f, w * 0.07f, h * 0.17f)) { a, b -> ktHangingString(hex(0xc9803a), hex(0x8a4a1c), 4, a, b) }
    ktPlace(ctr(w * 0.33f, h * 0.1f, w * 0.06f, h * 0.13f)) { a, b -> ktHerbBunch(a, b) }
    // a small barred window, high on the wall
    ktPlace(ctr(w * 0.88f, h * 0.17f, w * 0.12f, h * 0.13f)) { a, b -> ktWindow(a, b) }
    // the household shrine
    ktPlace(ctr(w * 0.5f, h * 0.2f, w * 0.2f, h * 0.28f)) { a, b -> ktLararium(a, b) }
    // a plank shelf with utensils hanging below
    ktPlace(ctr(w * 0.5f, h * 0.535f, w * 0.36f, h * 0.13f)) { a, b -> ktShelf(a, b) }
    // herringbone brick floor
    stroke(ktHerringbone(ctr(w / 2, fy + h * 0.7f, w * 3, h * 1.4f)), hex(0x7e4428).copy(alpha = 0.38f), 1f)
}

private inline fun WD.ktPlace(r: Rect, art: WD.(Float, Float) -> Unit) {
    moved(r.left, r.top) { art(r.width, r.height) }
}

private fun ktHerringbone(r: Rect): Path {
    val p = Path()
    val cw = r.width / 60
    val step = cw * 0.9f
    var c = 0
    var x = r.left
    while (x < r.right) {
        p.moveTo(x, r.top); p.lineTo(x, r.bottom)
        var y = r.top
        while (y < r.bottom) {
            if (c % 2 == 0) { p.moveTo(x, y); p.lineTo(x + cw, y + cw * 0.6f) }
            else { p.moveTo(x, y + cw * 0.6f); p.lineTo(x + cw, y) }
            y += step
        }
        x += cw; c += 1
    }
    return p
}

private fun WD.ktHangingString(bulb: Color, shade: Color, n: Int, w: Float, h: Float) {
    fill(rectP(ktAt(0.48f, 0f, 0.04f, 0.95f, w, h)), hex(0x9c8460))
    for (i in 0 until n) {
        val y = 0.2f + i * (0.72f / n)
        val x = if (i % 2 == 0) 0.1f else 0.4f
        val r = ktAt(x, y, 0.55f, 0.55f * w / h, w, h)
        fill(circleP(r), rg(bulb, shade, center = Offset(0.35f, 0.35f), endRadius = w * 0.3f), r)
        fill(ktPoly(ktAt(x + 0.2f, y - 0.04f, 0.15f, 0.05f, w, h), 0.4f to 1f, 0.5f to 0f, 0.6f to 1f), shade)
    }
}

private fun WD.ktHerbBunch(w: Float, h: Float) {
    fill(rectP(ktAt(0.47f, 0f, 0.06f, 0.3f, w, h)), hex(0x9c8460))
    fill(rectP(ktAt(0.3f, 0.28f, 0.4f, 0.06f, w, h)), Fr.frame)
    for (i in 0 until 7) {
        val a = -40f + i * 13f
        val r = ctr(w * 0.5f, h * 0.62f, w * 0.22f, h * 0.62f)
        rotated(a, Offset(r.center.x, r.top)) { fill(capsuleP(r), if (i % 2 == 0) Fr.leaf else hex(0x6f9a4e)) }
    }
}

private fun WD.ktWindow(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    fill(rectP(all), lg(KtK.stone, KtK.stoneDeep), all)
    val sky = ktAt(0.12f, 0.12f, 0.76f, 0.72f, w, h)
    fill(rectP(sky), lg(hex(0x9cc3cf), hex(0xf1ddb0)), sky)
    clipped(sky) { fill(ellipseP(ktAt(-0.1f, 0.6f, 1.0f, 0.5f, w, h)), Fr.hillBack) }
    for (i in 0 until 3) fill(rectP(ktAt(0.27f + i * 0.21f, 0.12f, 0.05f, 0.72f, w, h)), hex(0x3d3a3a))
    fill(rectP(ktAt(-0.06f, 0.84f, 1.12f, 0.12f, w, h)), hex(0xe2d4b6))
}

private fun ktSerpent(all: Rect): Path = unitPath(all) { u ->
    moveTo(u(0.02f, 0.88f))
    curveTo(u(0.4f, 0.88f), u(0.12f, 0.78f), u(0.3f, 0.98f))
    curveTo(u(0.72f, 0.86f), u(0.5f, 0.78f), u(0.62f, 0.96f))
}

private fun WD.ktLararium(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    // pediment and cornice
    val ped = ktPoly(all, 0.0f to 0.2f, 0.5f to 0.0f, 1.0f to 0.2f)
    fill(ped, lg(hex(0xf7ecd4), KtK.plasterShade), all)
    stroke(ped, Fr.ochre, 1.5f)
    fill(circleP(ktAt(0.46f, 0.08f, 0.08f, 0.055f, w, h)), Fr.frame)
    fill(rectP(ktAt(-0.02f, 0.2f, 1.04f, 0.05f, w, h)), Fr.ochre)
    // niche
    val niche = ktAt(0.18f, 0.27f, 0.64f, 0.45f, w, h)
    fill(ktArch(niche), lg(hex(0x6b1d14), hex(0x8f2a1e)), niche)
    // columns
    for (x in listOf(0.05f, 0.83f)) {
        val c = ktAt(x, 0.25f, 0.12f, 0.48f, w, h)
        fill(rectP(c), hlg(Fr.marble, Fr.marbleShade), c)
        fill(rectP(ktAt(x - 0.02f, 0.25f, 0.16f, 0.03f, w, h)), Fr.marbleShade)
    }
    // the Lar: a little bronze dancer raising a drinking horn
    fill(circleP(ktAt(0.455f, 0.36f, 0.09f, 0.065f, w, h)), KtK.bronzeHi)
    fill(ktPoly(all, 0.44f to 0.43f, 0.56f to 0.43f, 0.62f to 0.66f, 0.38f to 0.66f), lg(KtK.bronzeHi, KtK.bronzeDeep), all)
    stroke(unitPath(all) { u -> moveTo(u(0.55f, 0.45f)); lineTo(u(0.62f, 0.39f)); moveTo(u(0.45f, 0.46f)); lineTo(u(0.38f, 0.55f)) },
        KtK.bronze, 1.6f, cap = StrokeCap.Round)
    fill(unitPath(all) { u -> moveTo(u(0.58f, 0.36f)); lineTo(u(0.68f, 0.33f)); quadTo(u(0.64f, 0.45f), u(0.7f, 0.42f)); quadTo(u(0.58f, 0.36f), u(0.63f, 0.38f)); close() },
        KtK.bronzeHi)
    fill(circleP(ktAt(0.37f, 0.53f, 0.05f, 0.035f, w, h)), KtK.bronzeHi)
    // ledge with a lamp, always alight
    val ledge = ktAt(0.0f, 0.72f, 1.0f, 0.05f, w, h)
    fill(rectP(ledge), lg(Fr.marble, Fr.marbleShade), ledge)
    val glow = ktAt(0.08f, 0.58f, 0.3f, 0.2f, w, h)
    val gc = KtK.fireMid.copy(alpha = 0.4f)
    fill(circleP(glow), rg(gc, ktClear(gc), endRadius = w * 0.14f), glow)
    sprites(all, 1, 2 * PI, Size(0.05f, 0.06f), pose = { _, t ->
        val f = 0.85 + 0.15 * sin(t * 10) * sin(t * 3)
        WingPose(0.295, 0.70 - 0.03 * f, sx = 1.0, sy = f)
    }) { sz -> val r = Rect(0f, 0f, sz.width, sz.height); fill(ktFlame(r), ktFlameInk, r) }
    fill(unitPath(all) { u -> moveTo(u(0.12f, 0.69f)); quadTo(u(0.3f, 0.7f), u(0.2f, 0.66f)); quadTo(u(0.12f, 0.69f), u(0.16f, 0.75f)) },
        lg(KtK.clayHi, KtK.clayDeep), all)
    // the guardian serpent painted below, slithering toward an altar
    stroke(ktSerpent(all), hex(0x5c7a3a), 3f, cap = StrokeCap.Round)
    stroke(ktSerpent(all), hex(0xd9c25a), 0.8f, cap = StrokeCap.Round, dash = floatArrayOf(2f, 3f))
    fill(ellipseP(ktAt(0.7f, 0.84f, 0.07f, 0.04f, w, h)), hex(0x5c7a3a))
    fill(rectP(ktAt(0.82f, 0.83f, 0.12f, 0.12f, w, h)), Fr.ochre)
    fill(rectP(ktAt(0.8f, 0.82f, 0.16f, 0.02f, w, h)), Fr.frame)
}

private fun WD.ktShelf(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    // brackets and plank (plank top sits at y 0.0)
    for (x in listOf(0.1f, 0.84f)) fill(ktPoly(ktAt(x, 0.05f, 0.06f, 0.2f, w, h), 0f to 0f, 1f to 0f, 0f to 1f), KtK.woodDeep)
    val plank = ktAt(0f, -0.02f, 1f, 0.08f, w, h)
    fill(rectP(plank), lg(KtK.woodHi, KtK.wood), plank)
    fill(rectP(ktAt(0f, 0.06f, 1f, 0.015f, w, h)), KtK.woodDeep)
    // hooks with a ladle, a strainer and a little pan
    stroke(unitPath(all) { u -> for (x in listOf(0.3f, 0.5f, 0.7f)) { moveTo(u(x, 0.07f)); lineTo(u(x, 0.16f)) } }, hex(0x3d3a3a), 1f)
    fill(rectP(ktAt(0.29f, 0.15f, 0.02f, 0.55f, w, h)), KtK.bronze)
    val ladle = ktAt(0.255f, 0.66f, 0.09f, 0.22f, w, h)
    fill(ellipseP(ladle), lg(KtK.bronzeHi, KtK.bronzeDeep), ladle)
    fill(rectP(ktAt(0.49f, 0.15f, 0.02f, 0.25f, w, h)), KtK.bronze)
    val strainer = ktAt(0.44f, 0.38f, 0.12f, 0.36f, w, h)
    fill(circleP(strainer), lg(KtK.bronzeHi, KtK.bronzeDeep), strainer)
    for (i in 0 until 5) fill(circleP(ktAt(0.47f + (i % 3) * 0.025f, 0.48f + (i / 3) * 0.1f, 0.012f, 0.035f, w, h)), KtK.bronzeDeep)
    fill(rectP(ktAt(0.69f, 0.15f, 0.02f, 0.3f, w, h)), KtK.bronzeDeep)
    val pan = ktAt(0.63f, 0.44f, 0.14f, 0.42f, w, h)
    fill(circleP(pan), rg(KtK.bronzeHi, KtK.bronzeDeep, endRadius = w * 0.07f), pan)
}

// MARK: The items

private fun ktOvenDome(all: Rect): Path = unitPath(all) { u ->
    moveTo(u(0.05f, 0.64f)); curveTo(u(0.5f, 0.14f), u(0.05f, 0.3f), u(0.25f, 0.14f))
    curveTo(u(0.95f, 0.64f), u(0.75f, 0.14f), u(0.95f, 0.3f)); close()
}

private fun WD.ktBreadOven(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    // smoke from the flue, rising and fading
    sprites(all, 4, 1 / 0.22, Size(0.26f, 0.26f), pose = { i, t ->
        val ph = (t * 0.22 + i * 0.25) % 1.0
        val sz = 0.1 + 0.16 * ph
        WingPose(0.5 + 0.12 * ph + 0.03 * sin(ph * 9), 0.04 - 0.62 * ph + sz / 2, scale = sz / 0.26, opacity = 1 - ph)
    }) { sz -> fill(circleP(Rect(0f, 0f, sz.width, sz.height)), hex(0x9a9088).copy(alpha = 0.5f)) }
    val flue = ktAt(0.43f, 0.02f, 0.14f, 0.18f, w, h)
    fill(rectP(flue), lg(hex(0xa86140), KtK.brickDeep), flue)
    fill(rectP(ktAt(0.41f, 0.01f, 0.18f, 0.03f, w, h)), KtK.brickDeep)
    // brick base with a wood store
    val base = ktAt(0.02f, 0.62f, 0.96f, 0.38f, w, h)
    fill(rectP(base), lg(KtK.brick, KtK.brickDeep), base)
    stroke(ktBricks(base, 4, 6), KtK.mortar.copy(alpha = 0.5f), 1f)
    fill(ktArch(ktAt(0.3f, 0.75f, 0.4f, 0.25f, w, h)), KtK.soot)
    for (i in 0 until 5) {
        val x = 0.33f + (i % 3) * 0.11f
        val y = 0.9f - (i / 3) * 0.08f
        ktLog(ktAt(x, y, 0.11f, 0.09f, w, h))
    }
    // the dome
    fill(ktOvenDome(all), lg(hex(0xe8c79a), hex(0xcf9f6c), hex(0xa8714a), start = UP.topLeading, end = UP.bottomTrailing), all)
    clipped(ktOvenDome(all)) {
        stroke(unitPath(all) { u -> for (y in listOf(0.3f, 0.42f, 0.53f)) { moveTo(u(0.06f, y + 0.04f)); quadTo(u(0.94f, y + 0.04f), u(0.5f, y - 0.05f)) } },
            hex(0x9a6a44).copy(alpha = 0.35f), 1f)
    }
    // mouth, glowing, a loaf inside
    fill(ktArch(ktAt(0.27f, 0.32f, 0.46f, 0.32f, w, h)), hex(0xc9a67a))
    fill(ktArch(ktAt(0.31f, 0.36f, 0.38f, 0.28f, w, h)), KtK.soot)
    val mouth = ctr(w * 0.5f, h * 0.5f, w * 0.38f, h * 0.28f)
    motion(mouth, tracks = { listOf(AmbientTrack("opacity", 2 * PI) { 0.8 + 0.2 * sin(it * 2) * sin(it + 1) }) }) {
        fill(ktArch(mouth), rg(listOf(KtK.fireMid.copy(alpha = 0.85f), KtK.fireEdge.copy(alpha = 0.3f), KtK.fireEdge.copy(alpha = 0f)),
            center = UP.bottom, endRadius = w * 0.22f), mouth)
    }
    fill(ellipseP(ktAt(0.4f, 0.54f, 0.2f, 0.07f, w, h)), KtK.crustDeep)
    // stone ledge and a finished loaf, marked in eight
    val ledge = ktAt(0.18f, 0.62f, 0.64f, 0.05f, w, h)
    fill(rrectP(ledge, 1.5f), lg(hex(0xd6caae), KtK.stoneDeep), ledge)
    ktIn(0.6f, 0.5f, 0.3f, 0.13f, w, h) { a, b -> ktLoaf(a, b) }
}

/** A Roman round loaf (panis quadratus), scored into eight wedges, tied round with a cord. */
private fun WD.ktLoaf(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    fill(ellipseP(ktAt(0f, 0.18f, 1f, 0.82f, w, h)), KtK.crustDeep)
    val top = ktAt(0f, 0f, 1f, 0.82f, w, h)
    fill(ellipseP(top), rg(hex(0xe0a85e), KtK.crust, center = Offset(0.4f, 0.35f), endRadius = w * 0.5f), top)
    stroke(unitPath(all) { u ->
        for (k in 0 until 4) {
            val a = k * PI / 4
            moveTo(u(0.5f + 0.46f * cos(a).toFloat(), 0.41f + 0.38f * sin(a).toFloat()))
            lineTo(u(0.5f - 0.46f * cos(a).toFloat(), 0.41f - 0.38f * sin(a).toFloat()))
        }
    }, KtK.crustDeep, 1f)
    stroke(ellipseP(ktAt(0.2f, 0.17f, 0.6f, 0.48f, w, h)), KtK.crustDeep.copy(alpha = 0.8f), 1f)
}

private fun WD.ktHearth(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    // steam from the cauldron
    sprites(all, 4, 1 / 0.35, Size(0.17f, 0.17f), pose = { i, t ->
        val ph = (t * 0.35 + i * 0.25) % 1.0
        val sz = 0.07 + 0.1 * ph
        WingPose(0.3 + 0.05 * sin(ph * 7 + i), 0.16 - 0.32 * ph + sz / 2, scale = sz / 0.17, opacity = 1 - ph)
    }) { sz -> fill(circleP(Rect(0f, 0f, sz.width, sz.height)), Color.White.copy(alpha = 0.6f)) }
    // plastered masonry body, two arches stacked with firewood
    val body = ktAt(0.04f, 0.5f, 0.92f, 0.5f, w, h)
    fill(rectP(body), lg(hex(0xeadbb8), hex(0xcdb48a)), body)
    for (x in listOf(0.12f, 0.56f)) {
        fill(ktArch(ktAt(x, 0.66f, 0.32f, 0.34f, w, h)), KtK.soot)
        for (i in 0 until 5) {
            val lx = x + 0.02f + (i % 3) * 0.095f
            val ly = 0.9f - (i / 3) * 0.085f
            ktLog(ktAt(lx, ly, 0.095f, 0.085f, w, h))
        }
    }
    fill(rectP(ktAt(0.04f, 0.54f, 0.92f, 0.03f, w, h)), hex(0xa8432f))
    // stone top with embers
    val top = ktAt(0.0f, 0.46f, 1.0f, 0.07f, w, h)
    fill(rrectP(top, 2f), lg(hex(0xd6caae), KtK.stoneDeep), top)
    fill(ellipseP(ktAt(0.1f, 0.41f, 0.8f, 0.08f, w, h)), KtK.soot)
    // glowing embers
    sprites(all, 6, 2 * PI / 3, Size(0.08f, 0.035f), pose = { i, t ->
        WingPose(0.18 + i * 0.12, 0.4475, opacity = 0.5 + 0.4 * sin(t * 3 + i))
    }) { sz -> fill(ellipseP(Rect(0f, 0f, sz.width, sz.height)), KtK.fireEdge) }
    ktIn(0.16f, 0.3f, 0.26f, 0.15f, w, h) { a, b -> ktFire(3, 0.0, a, b) }
    ktIn(0.62f, 0.34f, 0.2f, 0.11f, w, h) { a, b -> ktFire(2, 1.3, a, b) }
    // tripod and bronze cauldron, bubbling, a ladle in it
    stroke(unitPath(all) { u -> moveTo(u(0.16f, 0.46f)); lineTo(u(0.22f, 0.32f)); moveTo(u(0.44f, 0.46f)); lineTo(u(0.38f, 0.32f)) },
        hex(0x3d3a3a), 2f, cap = StrokeCap.Round)
    fill(rectP(ktAt(0.37f, 0.06f, 0.02f, 0.2f, w, h)), KtK.bronzeDeep)
    fill(unitPath(all) { u -> moveTo(u(0.12f, 0.17f)); lineTo(u(0.48f, 0.17f)); quadTo(u(0.3f, 0.38f), u(0.5f, 0.38f)); quadTo(u(0.12f, 0.17f), u(0.1f, 0.38f)) },
        lg(KtK.bronzeHi, KtK.bronze, KtK.bronzeDeep, start = UP.topLeading, end = UP.bottomTrailing), all)
    fill(ellipseP(ktAt(0.12f, 0.15f, 0.36f, 0.05f, w, h)), hex(0x9a6a3a))
    // bubbles
    sprites(all, 3, 1 / 1.3, Size(0.05f, 0.05f), pose = { i, t ->
        val ph = (t * 1.3 + i * 0.33) % 1.0
        val d = 0.03 + 0.02 * ph
        WingPose(0.18 + i * 0.09 + d / 2, 0.15 - 0.02 * ph + d / 2, scale = d / 0.05, opacity = 1 - ph)
    }) { sz -> stroke(circleP(Rect(0f, 0f, sz.width, sz.height)), hex(0xd9b48a), 1f) }
    stroke(ellipseP(ktAt(0.12f, 0.15f, 0.36f, 0.05f, w, h)), KtK.bronzeDeep, 1f)
    // frying pan (patella) with two eggs, handle out to the right
    val handle = ctr(w * 0.9f, h * 0.33f, w * 0.24f, w * 0.03f)
    rotated(-8f, handle.center) { fill(capsuleP(handle), KtK.bronzeDeep) }
    val pan = ktAt(0.52f, 0.31f, 0.32f, 0.08f, w, h)
    fill(ellipseP(pan), lg(KtK.bronze, KtK.bronzeDeep), pan)
    fill(ellipseP(ktAt(0.54f, 0.31f, 0.28f, 0.055f, w, h)), hex(0x3d2e22))
    for (x in listOf(0.57f, 0.68f)) {
        fill(ellipseP(ktAt(x, 0.315f, 0.12f, 0.045f, w, h)), hex(0xfaf4e6))
        fill(circleP(ktAt(x + 0.04f, 0.322f, 0.04f, 0.03f, w, h)), hex(0xf5b62e))
    }
}

private fun WD.ktHoneyPots(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    val linenInk = lg(KtK.linen, hex(0xd8c8a4))
    // covered pot, left
    ktIn(0.0f, 0.42f, 0.34f, 0.58f, w, h) { a, b -> ktPot(KtK.clay, a, b) }
    fill(unitPath(all) { u -> moveTo(u(0.03f, 0.5f)); quadTo(u(0.31f, 0.5f), u(0.17f, 0.36f)); lineTo(u(0.28f, 0.6f)); quadTo(u(0.06f, 0.6f), u(0.17f, 0.64f)); close() },
        linenInk, all)
    fill(rectP(ktAt(0.06f, 0.56f, 0.22f, 0.025f, w, h)), Fr.frame)
    // big open pot, honey brimming over, a wooden dipper
    ktIn(0.28f, 0.24f, 0.46f, 0.76f, w, h) { a, b -> ktPot(hex(0xc56a38), a, b) }
    val brim = ktAt(0.38f, 0.26f, 0.26f, 0.07f, w, h)
    fill(ellipseP(brim), lg(hex(0xf7c650), KtK.honey), brim)
    fill(unitPath(all) { u -> moveTo(u(0.43f, 0.29f)); lineTo(u(0.5f, 0.29f)); quadTo(u(0.47f, 0.46f), u(0.5f, 0.42f)); quadTo(u(0.43f, 0.29f), u(0.44f, 0.4f)) },
        KtK.honey)
    val dip = ctr(w * 0.62f, h * 0.16f, w * 0.05f, h * 0.42f)
    rotated(28f, dip.center) { fill(capsuleP(dip), KtK.woodHi) }
    val blob = ctr(w * 0.55f, h * 0.31f, w * 0.11f, h * 0.08f)
    rotated(28f, blob.center) { fill(ellipseP(blob), KtK.honey) }
    // small covered pot, right
    ktIn(0.7f, 0.56f, 0.28f, 0.44f, w, h) { a, b -> ktPot(KtK.clayDeep, a, b) }
    fill(unitPath(all) { u -> moveTo(u(0.72f, 0.62f)); quadTo(u(0.96f, 0.62f), u(0.84f, 0.5f)); lineTo(u(0.94f, 0.7f)); quadTo(u(0.74f, 0.7f), u(0.84f, 0.73f)); close() },
        linenInk, all)
    fill(rectP(ktAt(0.75f, 0.67f, 0.18f, 0.022f, w, h)), Fr.frame)
    // a bee who found it, buzzing round the pot
    sprites(all, 1, 2 * PI / 1.8, Size(0.12f, 0.09f * w / max(1f, h)), pose = { _, t ->
        val a = t * 1.8
        WingPose(0.6 + 0.22 * cos(a), 0.1 + 0.06 * sin(a * 2), sx = if (sin(a) > 0) -1.0 else 1.0, sy = 1.0)
    }) { sz -> ktBee(sz.width, sz.height) }
}

/** A little honeybee: striped ochre body, a dark head and two fluttering wings. */
private fun WD.ktBee(w: Float, h: Float) {
    val flap = 0.8f
    for (k in listOf(0f, 1f)) {
        val r = ctr(w * (0.42f + 0.14f * k), h * 0.3f, w * 0.36f, h * 0.42f * flap)
        rotated(if (k == 0f) -25f else 15f, r.center) {
            fill(ellipseP(r), Color.White.copy(alpha = 0.75f))
            stroke(ellipseP(r), hex(0x8a7a66).copy(alpha = 0.6f), 0.4f)
        }
    }
    val body = ktAt(0.22f, 0.4f, 0.6f, 0.48f, w, h)
    fill(ellipseP(body), lg(hex(0xf2c24a), hex(0xc98a1c)), body)
    for (x in listOf(0.4f, 0.56f)) fill(capsuleP(ktAt(x, 0.42f, 0.07f, 0.44f, w, h)), hex(0x3a2814))
    fill(circleP(ktAt(0.06f, 0.44f, 0.24f, 0.32f, w, h)), hex(0x3a2814))
    fill(ktPoly(Rect(0f, 0f, w, h), 0.8f to 0.6f, 0.98f to 0.66f, 0.8f to 0.72f), hex(0x3a2814))
}

/** An apple: a dimpled round fruit with a stem and one leaf. */
private fun WD.ktApple(hi: Color, lo: Color, w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    fill(unitPath(all) { u ->
        moveTo(u(0.5f, 0.22f))
        curveTo(u(0.5f, 0.98f), u(1.06f, -0.02f), u(1.02f, 0.98f))
        curveTo(u(0.5f, 0.22f), u(-0.02f, 0.98f), u(-0.06f, -0.02f))
        close()
    }, rg(hi, lo, center = Offset(0.35f, 0.4f), endRadius = w * 0.6f), all)
    fill(ellipseP(ktAt(0.22f, 0.34f, 0.14f, 0.18f, w, h)), Color.White.copy(alpha = 0.35f))
    stroke(unitPath(all) { u -> moveTo(u(0.5f, 0.28f)); quadTo(u(0.58f, 0.02f), u(0.5f, 0.1f)) }, hex(0x5a3a1c), max(0.8f, w * 0.08f), cap = StrokeCap.Round)
    val leaf = ctr(w * 0.74f, h * 0.1f, w * 0.34f, h * 0.15f)
    rotated(-20f, leaf.center) { fill(ellipseP(leaf), Fr.leaf) }
}

/** A pomegranate: a deep red globe topped with its little spiky crown. */
private fun WD.ktPomegranate(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    fill(ktPoly(all, 0.36f to 0.26f, 0.32f to 0.02f, 0.43f to 0.12f, 0.5f to -0.02f, 0.57f to 0.12f, 0.68f to 0.02f, 0.64f to 0.26f), hex(0x8e2230))
    val g = ktAt(0.02f, 0.18f, 0.96f, 0.82f, w, h)
    fill(ellipseP(g), rg(hex(0xd2485a), hex(0x7c1828), center = Offset(0.36f, 0.38f), endRadius = w * 0.6f), g)
    fill(ktPoly(all, 0.38f to 0.24f, 0.42f to 0.12f, 0.5f to 0.2f, 0.58f to 0.12f, 0.62f to 0.24f), hex(0xa52a3a))
    fill(ellipseP(ktAt(0.2f, 0.34f, 0.16f, 0.16f, w, h)), Color.White.copy(alpha = 0.3f))
}

/** A round-bellied terracotta pot with a lip, filling its frame. */
private fun WD.ktPot(color: Color, w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    fill(ktPotShape(all), color)
    fill(ktPotShape(all), LinearInk(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent, Color.Black.copy(alpha = 0.28f)), UP.leading, UP.trailing), all)
    fill(capsuleP(ktAt(0.14f, 0.02f, 0.72f, 0.08f, w, h)), color.brightness(0.08f))
}

private fun ktPotShape(r: Rect): Path = unitPath(r) { u ->
    moveTo(u(0.2f, 0.06f)); lineTo(u(0.8f, 0.06f))
    quadTo(u(0.72f, 0.2f), u(0.72f, 0.1f))
    curveTo(u(0.66f, 1f), u(1.08f, 0.38f), u(0.98f, 0.94f))
    lineTo(u(0.34f, 1f))
    curveTo(u(0.28f, 0.2f), u(0.02f, 0.94f), u(-0.08f, 0.38f))
    quadTo(u(0.2f, 0.06f), u(0.28f, 0.1f))
    close()
}

private fun WD.ktGarum(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    // the handle, behind the neck
    stroke(unitPath(all) { u -> moveTo(u(0.6f, 0.14f)); quadTo(u(0.74f, 0.44f), u(0.88f, 0.14f)) }, KtK.clayDeep, w * 0.06f, cap = StrokeCap.Round)
    // a tall one-handled jug (urceus)
    fill(unitPath(all) { u ->
        moveTo(u(0.38f, 0.04f)); lineTo(u(0.62f, 0.04f))
        lineTo(u(0.58f, 0.28f))
        curveTo(u(0.66f, 0.98f), u(0.86f, 0.42f), u(0.84f, 0.86f))
        lineTo(u(0.34f, 0.98f))
        curveTo(u(0.42f, 0.28f), u(0.16f, 0.86f), u(0.14f, 0.42f))
        close()
    }, hlg(hex(0xe0a070), hex(0xc07a4a), hex(0x8a5030)), all)
    fill(capsuleP(ktAt(0.34f, 0.02f, 0.32f, 0.05f, w, h)), hex(0xd99a6a))
    fill(capsuleP(ktAt(0.3f, 0.44f, 0.05f, 0.36f, w, h)), Color.White.copy(alpha = 0.25f))
    // a painted label: a fish, and the word for what's inside
    fill(unitPath(all) { u ->
        moveTo(u(0.36f, 0.55f)); quadTo(u(0.6f, 0.55f), u(0.48f, 0.47f))
        lineTo(u(0.68f, 0.5f)); lineTo(u(0.68f, 0.6f)); lineTo(u(0.6f, 0.55f))
        quadTo(u(0.36f, 0.55f), u(0.48f, 0.63f))
        close()
    }, hex(0x2f5f78))
    fill(circleP(ktAt(0.4f, 0.535f, 0.03f, 0.03f, w, h)), Color.White)
    text("GARVM", ktAt(0.24f, 0.66f, 0.52f, 0.1f, w, h),
        TextStyle(fontFamily = SerifFamily, fontWeight = FontWeight.ExtraBold, fontSize = max(4f, w * 0.11f).sp), hex(0x3a1d10), minScale = 0.5f)
}

private fun ktAmphoraBody(all: Rect): Path = unitPath(all) { u ->
    moveTo(u(0.4f, 0.03f)); lineTo(u(0.6f, 0.03f)); lineTo(u(0.58f, 0.2f))
    curveTo(u(0.52f, 0.94f), u(1.05f, 0.28f), u(0.86f, 0.66f))
    lineTo(u(0.5f, 1.0f)); lineTo(u(0.48f, 0.94f))
    curveTo(u(0.42f, 0.2f), u(0.14f, 0.66f), u(-0.05f, 0.28f))
    close()
}

private fun WD.ktAmphora(color: Color, w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    stroke(unitPath(all) { u ->
        moveTo(u(0.42f, 0.08f)); quadTo(u(0.18f, 0.3f), u(0.12f, 0.08f))
        moveTo(u(0.58f, 0.08f)); quadTo(u(0.82f, 0.3f), u(0.88f, 0.08f))
    }, color.copy(alpha = 0.85f), w * 0.07f, cap = StrokeCap.Round)
    fill(ktAmphoraBody(all), color.copy(alpha = 0.7f).brightness(-0.15f))
    fill(ktAmphoraBody(all), LinearInk(listOf(color.copy(alpha = 0.8f), color, Color.Black.copy(alpha = 0f)), UP.leading, UP.trailing), all)
    fill(capsuleP(ktAt(0.36f, 0.0f, 0.28f, 0.05f, w, h)), color.brightness(0.08f))
    fill(capsuleP(ktAt(0.26f, 0.3f, 0.06f, 0.3f, w, h)), Color.White.copy(alpha = 0.22f))
    // painted note of the contents (titulus pictus)
    stroke(unitPath(all) { u -> for (i in 0 until 3) { val y = 0.36f + i * 0.05f; moveTo(u(0.42f, y)); lineTo(u(0.6f - i * 0.04f, y)) } },
        hex(0x2a1a10).copy(alpha = 0.75f), 1f)
}

private fun WD.ktOilJars(w: Float, h: Float) {
    // two amphorae in a wooden rack, a small oil jug at their feet
    fill(rectP(ktAt(0.04f, 0.42f, 0.05f, 0.58f, w, h)), KtK.woodDeep)
    fill(rectP(ktAt(0.9f, 0.42f, 0.05f, 0.58f, w, h)), KtK.woodDeep)
    ktIn(0.03f, 0.0f, 0.48f, 0.98f, w, h) { a, b -> ktAmphora(hex(0xc9764a), a, b) }
    val r2 = ktAt(0.46f, 0.06f, 0.46f, 0.92f, w, h)
    rotated(6f, r2.center) { moved(r2.left, r2.top) { ktAmphora(hex(0xb5603a), r2.width, r2.height) } }
    val rail = ktAt(0.0f, 0.5f, 1.0f, 0.07f, w, h)
    fill(rectP(rail), lg(KtK.woodHi, KtK.wood), rail)
    fill(rectP(ktAt(0.0f, 0.565f, 1.0f, 0.015f, w, h)), KtK.woodDeep)
    // an oil jug
    val jug = ktAt(0.66f, 0.82f, 0.22f, 0.18f, w, h)
    fill(ellipseP(jug), hlg(hex(0xe0a070), hex(0x9a5a34)), jug)
    fill(rectP(ktAt(0.73f, 0.76f, 0.08f, 0.08f, w, h)), hex(0xb77548))
    fill(capsuleP(ktAt(0.71f, 0.74f, 0.12f, 0.03f, w, h)), hex(0xd0905e))
    fill(ellipseP(ktAt(0.735f, 0.738f, 0.07f, 0.02f, w, h)), hex(0xb9a23a))
}

private fun WD.ktQuernHandle(all: Rect, front: Boolean) {
    // the handle goes round with the upper stone: behind the stone, then in front
    sprites(all, 1, 2 * PI / 1.1, Size(0.06f, 0.32f), pose = { _, t ->
        val a = t * 1.1
        WingPose(0.36 + 0.22 * cos(a), 0.47 + 0.05 * sin(a) - 0.14, opacity = if ((sin(a) > 0) == front) 1.0 else 0.0)
    }) { sz -> val r = Rect(0f, 0f, sz.width, sz.height); fill(capsuleP(r), hlg(KtK.woodHi, KtK.woodDeep), r) }
}

private fun WD.ktQuern(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    // a sack of grain, ears of wheat poking out
    fill(unitPath(all) { u ->
        moveTo(u(0.66f, 0.5f)); quadTo(u(0.94f, 0.5f), u(0.8f, 0.58f))
        quadTo(u(0.96f, 0.98f), u(1.04f, 0.8f))
        lineTo(u(0.62f, 0.98f)); quadTo(u(0.66f, 0.5f), u(0.56f, 0.8f)); close()
    }, hlg(hex(0xd8c08e), hex(0xa88a58)), all)
    fill(rectP(ktAt(0.68f, 0.5f, 0.24f, 0.03f, w, h)), hex(0x8a6a3a))
    for (i in 0 until 4) {
        val r = ctr(w * (0.74f + i * 0.045f), h * 0.43f, w * 0.024f, h * 0.14f)
        rotated(-24f + i * 16f, r.center) { fill(capsuleP(r), hex(0xd9a944)) }
    }
    // flour spilled on the board
    val board = ktAt(0.0f, 0.84f, 0.72f, 0.14f, w, h)
    fill(ellipseP(board), lg(KtK.woodHi, KtK.woodDeep), board)
    fill(ellipseP(ktAt(0.04f, 0.82f, 0.64f, 0.1f, w, h)), hex(0xf6eedb))
    // lower stone
    val lo = ktAt(0.1f, 0.66f, 0.52f, 0.2f, w, h)
    fill(rectP(lo), hlg(KtK.basalt, KtK.basaltDeep), lo)
    val loB = ktAt(0.1f, 0.8f, 0.52f, 0.1f, w, h)
    fill(ellipseP(loB), hlg(KtK.basalt, KtK.basaltDeep), loB)
    ktQuernHandle(all, front = false)
    // upper stone with its grain hole
    val up = ktAt(0.12f, 0.5f, 0.48f, 0.16f, w, h)
    fill(rectP(up), hlg(hex(0x8a837c), KtK.basaltDeep), up)
    val upB = ktAt(0.12f, 0.61f, 0.48f, 0.1f, w, h)
    fill(ellipseP(upB), hlg(hex(0x8a837c), KtK.basaltDeep), upB)
    clipped(ktAt(0.0f, 0.67f, 1f, 0.1f, w, h)) { stroke(ellipseP(ktAt(0.11f, 0.62f, 0.5f, 0.1f, w, h)), hex(0xf6eedb), 1.2f) }
    val upT = ktAt(0.12f, 0.42f, 0.48f, 0.12f, w, h)
    fill(ellipseP(upT), lg(hex(0xa29b93), KtK.basalt), upT)
    for (i in 0 until 10) {
        fill(circleP(ktAt(0.15f + ((i * 37) % 40) / 100f, 0.53f + ((i * 13) % 20) / 100f, 0.015f, 0.015f, w, h)), Color.Black.copy(alpha = 0.18f))
    }
    fill(ellipseP(ktAt(0.29f, 0.455f, 0.14f, 0.05f, w, h)), KtK.basaltDeep)
    for (i in 0 until 4) fill(circleP(ktAt(0.31f + i * 0.025f, 0.46f + (i % 2) * 0.012f, 0.02f, 0.02f, w, h)), hex(0xd9a944))
    ktQuernHandle(all, front = true)
    // a little flour heap in front
    fill(ellipseP(ktAt(0.24f, 0.86f, 0.22f, 0.07f, w, h)), hex(0xfbf6ea))
}

private fun WD.ktTable(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    // a crate of cabbages beneath
    val crate = ktAt(0.3f, 0.8f, 0.4f, 0.18f, w, h)
    fill(rectP(crate), hlg(KtK.woodHi, KtK.wood), crate)
    stroke(unitPath(all) { u -> moveTo(u(0.3f, 0.86f)); lineTo(u(0.7f, 0.86f)); moveTo(u(0.3f, 0.92f)); lineTo(u(0.7f, 0.92f)) },
        KtK.woodDeep.copy(alpha = 0.6f), 1f)
    for (i in 0 until 3) {
        val r = ktAt(0.33f + i * 0.115f, 0.73f, 0.12f, 0.12f, w, h)
        fill(circleP(r), rg(hex(0xa8cf7a), hex(0x5f8f3e), endRadius = w * 0.06f), r)
    }
    // legs and stretcher
    for (x in listOf(0.07f, 0.87f)) { val r = ktAt(x, 0.52f, 0.05f, 0.48f, w, h); fill(rectP(r), hlg(KtK.wood, KtK.woodDeep), r) }
    fill(rectP(ktAt(0.07f, 0.86f, 0.85f, 0.025f, w, h)), KtK.woodDeep)
    // top and apron
    val top = ktAt(0.02f, 0.44f, 0.96f, 0.06f, w, h)
    fill(rectP(top), lg(KtK.woodHi, KtK.wood), top)
    fill(rectP(ktAt(0.04f, 0.5f, 0.92f, 0.04f, w, h)), KtK.woodDeep)
    // a wheel of cheese with a wedge cut away
    val ch = ktAt(0.05f, 0.33f, 0.26f, 0.11f, w, h)
    fill(rectP(ch), lg(hex(0xe9b850), hex(0xc9952e)), ch)
    fill(ellipseP(ktAt(0.05f, 0.4f, 0.26f, 0.06f, w, h)), hex(0xc9952e))
    fill(ellipseP(ktAt(0.05f, 0.3f, 0.26f, 0.06f, w, h)), hex(0xf6d78a))
    clipped(ktPoly(all, 0.18f to 0.3f, 0.32f to 0.31f, 0.32f to 0.45f, 0.18f to 0.45f)) {
        fill(ktPoly(all, 0.18f to 0.33f, 0.31f to 0.33f, 0.31f to 0.44f, 0.18f to 0.44f), hex(0xf8e2a0))
    }
    // a bowl of eggs
    for (i in 0 until 4) {
        val r = ktAt(0.36f + i * 0.045f, 0.29f + (if (i % 2 == 0) 0.02f else 0f), 0.055f, 0.07f, w, h)
        fill(ellipseP(r), lg(hex(0xfbf3e2), hex(0xe6d6b6)), r)
    }
    fill(unitPath(all) { u -> moveTo(u(0.33f, 0.35f)); lineTo(u(0.57f, 0.35f)); quadTo(u(0.45f, 0.44f), u(0.56f, 0.44f)); quadTo(u(0.33f, 0.35f), u(0.34f, 0.44f)) },
        lg(KtK.clayHi, KtK.clayDeep), all)
    // apples piled in a pyramid, a pomegranate (crowned) on top
    val pts = listOf(0.592f to 0.372f, 0.658f to 0.372f, 0.724f to 0.372f, 0.69f to 0.312f)
    val cols = listOf(hex(0xd8473a) to hex(0x9c2a22), hex(0xb9cf5a) to hex(0x7a9a36), hex(0xd8473a) to hex(0x9c2a22), hex(0xe8b84a) to hex(0xc0582c))
    for (i in 0 until 4) ktIn(pts[i].first, pts[i].second, 0.072f, 0.072f, w, h) { a, b -> ktApple(cols[i].first, cols[i].second, a, b) }
    ktIn(0.618f, 0.296f, 0.078f, 0.086f, w, h) { a, b -> ktPomegranate(a, b) }
    // grapes with a leaf
    fill(ktPoly(all, 0.78f to 0.3f, 0.94f to 0.27f, 0.9f to 0.36f), Fr.leaf)
    for (i in 0 until 9) {
        val row = if (i < 4) 0 else (if (i < 7) 1 else 2)
        val col = if (i < 4) i else (if (i < 7) i - 4 else i - 7)
        val n = listOf(4, 3, 2)[row]
        val r = ktAt(0.79f + col * 0.04f + (4 - n) * 0.02f, 0.31f + row * 0.035f, 0.042f, 0.042f, w, h)
        fill(circleP(r), rg(hex(0x8a4a8a), hex(0x4a2050), center = Offset(0.35f, 0.3f), endRadius = w * 0.02f), r)
    }
    // a few coins for the day's sales
    for (i in 0 until 3) {
        val r = ktAt(0.48f + i * 0.005f, 0.425f - i * 0.012f, 0.06f, 0.02f, w, h)
        fill(ellipseP(r), if (i == 2) Fr.gold else hex(0xd8d8d0))
        stroke(ellipseP(r), Color.Black.copy(alpha = 0.25f), 0.5f)
    }
}

private fun ktFigShape(r: Rect): Path = unitPath(r) { u ->
    moveTo(u(0.45f, 0.0f)); lineTo(u(0.55f, 0.0f)); lineTo(u(0.56f, 0.12f))
    curveTo(u(0.5f, 1f), u(0.95f, 0.3f), u(1.12f, 1.0f))
    curveTo(u(0.44f, 0.12f), u(-0.12f, 1.0f), u(0.05f, 0.3f))
    close()
}

/** A three-lobed fig leaf. */
private fun ktFigLeaf(r: Rect): Path = unitPath(r) { u ->
    moveTo(u(0.5f, 1f))
    quadTo(u(0.05f, 0.45f), u(0.1f, 0.85f))
    quadTo(u(0.32f, 0.4f), u(0.2f, 0.3f))
    quadTo(u(0.5f, 0.0f), u(0.25f, 0.1f))
    quadTo(u(0.68f, 0.4f), u(0.75f, 0.1f))
    quadTo(u(0.95f, 0.45f), u(0.8f, 0.3f))
    quadTo(u(0.5f, 1f), u(0.9f, 0.85f))
    close()
}

private fun WD.ktFigBasket(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    // fig leaf tucked behind
    val leaf = ctr(w * 0.26f, h * 0.38f, w * 0.42f, w * 0.42f)
    rotated(-30f, leaf.center) { fill(ktFigLeaf(leaf), lg(hex(0x6f9a4e), Fr.leafDark), leaf) }
    // figs piled
    val P = listOf(Triple(0.12f, 0.3f, -25f), Triple(0.32f, 0.27f, 8f), Triple(0.52f, 0.29f, -8f), Triple(0.22f, 0.14f, 15f), Triple(0.42f, 0.12f, -12f), Triple(0.6f, 0.2f, 22f))
    for (i in 0 until 6) {
        val r = ctr(w * (P[i].first + 0.15f), h * (P[i].second + 0.15f), w * 0.3f, w * 0.3f)
        rotated(P[i].third, r.center) {
            fill(ktFigShape(r), rg(KtK.figHi, KtK.fig, center = Offset(0.38f, 0.62f), endRadius = w * 0.17f), r)
            stroke(ktFigShape(r), hex(0x3e1a3c).copy(alpha = 0.5f), 0.7f)
        }
    }
    // one fig cut open
    fill(ellipseP(ktAt(0.58f, 0.3f, 0.28f, 0.22f, w, h)), hex(0x5e2d5a))
    val cut = ktAt(0.6f, 0.315f, 0.24f, 0.19f, w, h)
    fill(ellipseP(cut), rg(hex(0xf3d8b0), hex(0xd9506a), endRadius = w * 0.1f), cut)
    for (i in 0 until 6) fill(circleP(ktAt(0.66f + (i % 3) * 0.04f, 0.36f + (i / 3) * 0.05f, 0.018f, 0.018f, w, h)), hex(0xf6e8c8))
    // the wicker basket
    fill(ktPoly(all, 0.06f to 0.52f, 0.94f to 0.52f, 0.84f to 1.0f, 0.16f to 1.0f), lg(hex(0xd8a860), hex(0xa8783a)), all)
    stroke(unitPath(all) { u ->
        for (i in 0 until 5) { val y = 0.6f + i * 0.08f; moveTo(u(0.06f + (y - 0.52f) * 0.2f, y)); lineTo(u(0.94f - (y - 0.52f) * 0.2f, y)) }
        for (i in 0 until 8) { val x = 0.12f + i * 0.108f; moveTo(u(x, 0.53f)); lineTo(u(0.5f + (x - 0.5f) * 0.78f, 1.0f)) }
    }, hex(0x8a5e2a).copy(alpha = 0.7f), 1f)
    val rim = ktAt(0.02f, 0.48f, 0.96f, 0.08f, w, h)
    fill(capsuleP(rim), lg(hex(0xe2b670), hex(0xb07f3e)), rim)
}
