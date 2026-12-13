package com.timpsonlyceum.ludus.villa

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import com.timpsonlyceum.ludus.core.AmbientTrack
import com.timpsonlyceum.ludus.core.luCinzel
import com.timpsonlyceum.ludus.core.tracking
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

// MARK: - Wing: Tablinum — the Coin Cabinet (WingTablinum.swift; see VillaEstate.kt)
//
// The tablinum was the master's study off the atrium, where the family's records and treasures were
// kept. Here it holds a collector's cabinet: a walnut case with two navy-velvet trays, one slot per
// coin, laid out oldest to newest (Republic on the top tray, Empire below). An empty slot shows as a
// faint ring with its name plate, so the child can see what is left to collect. Above the cabinet
// hang the family's ancestor masks in their little shrines, joined by a painted family tree.
// Coins are drawn as real coins: an irregular struck flan in gold, silver, bronze or brass, a
// beaded border, the portrait or type in relief and the real legend around the rim.

val tablinumItems: List<VillaItem> = listOf(
    VillaItem("coin_janus", "Janus As", VillaCategory.garden, VillaPrice.denarii(40), "A bronze coin with two-faced Janus, god of doorways.", "tablinum"),
    VillaItem("coin_wolf", "She-Wolf Coin", VillaCategory.garden, VillaPrice.denarii(45), "Silver: the wolf that fed the twins Romulus and Remus.", "tablinum"),
    VillaItem("coin_nero", "Nero Sestertius", VillaCategory.garden, VillaPrice.denarii(75), "A big brass coin of the emperor Nero.", "tablinum"),
    VillaItem("coin_caesar", "Caesar Denarius", VillaCategory.garden, VillaPrice.denarii(90), "Julius Caesar: the first living Roman on a coin, 44 BC.", "tablinum"),
    VillaItem("coin_trajan", "Trajan Denarius", VillaCategory.garden, VillaPrice.denarii(90), "Under Trajan the empire was at its largest.", "tablinum"),
    VillaItem("coin_augustus", "Augustus Aureus", VillaCategory.garden, VillaPrice.denarii(120), "Rome's first emperor, in gold.", "tablinum"),
    VillaItem("coin_hadrian", "Hadrian Aureus", VillaCategory.garden, VillaPrice.denarii(135), "The emperor who built a wall across Britain.", "tablinum"),
    VillaItem("coin_constantine", "Constantine Solidus", VillaCategory.garden, VillaPrice.denarii(180), "A gold coin that stayed in use for over 700 years.", "tablinum"),
    VillaItem("tab_masks", "Ancestor Masks", VillaCategory.garden, VillaPrice.denarii(150), "Roman families kept wax masks of their ancestors.", "tablinum"),
)

// MARK: The coins

private enum class TabMetal(val light: Color, val mid: Color, val dark: Color) {
    gold(hex(0xfff0b0), hex(0xe3b23e), hex(0x8e6410)),
    silver(hex(0xfbfbf7), hex(0xbfc2c2), hex(0x6b7072)),
    bronze(hex(0xe0a877), hex(0xa6683c), hex(0x5a3519)),
    brass(hex(0xf2d692), hex(0xc39a4a), hex(0x6e5020)),
}

private sealed class TabDevice {
    class head(val beard: Boolean, val diadem: Boolean, val plump: Float) : TabDevice()
    data object janus : TabDevice()
    data object wolf : TabDevice()
}

private class TabCoinSpec(
    val id: String,
    val label: String,        // the name plate under its slot
    val metal: TabMetal,
    val device: TabDevice,
    val legend: String,       // around the rim, clockwise from lower left
    val top: String = "",     // a mark above the type (the as's value mark "I")
    val exergue: String = "", // a line under the type
    val big: Boolean = false, // the as and the sestertius are big coins
    val seed: Double,         // the shape of the hand-struck flan
)

/** Oldest to newest: the Republic on the top tray, the Empire below. */
private val tabCoins: List<TabCoinSpec> = listOf(
    TabCoinSpec("coin_wolf", "She-Wolf", TabMetal.silver, TabDevice.wolf, legend = "", exergue = "ROMANO", seed = 1.3),
    TabCoinSpec("coin_janus", "Janus", TabMetal.bronze, TabDevice.janus, legend = "", top = "I", big = true, seed = 4.1),
    TabCoinSpec("coin_caesar", "Caesar", TabMetal.silver, TabDevice.head(beard = false, diadem = false, plump = -0.4f),
        legend = "CAESAR·DICT·PERPETVO", seed = 2.2),
    TabCoinSpec("coin_augustus", "Augustus", TabMetal.gold, TabDevice.head(beard = false, diadem = false, plump = 0f),
        legend = "CAESAR AVGVSTVS DIVI F PATER PATRIAE", seed = 5.7),
    TabCoinSpec("coin_nero", "Nero", TabMetal.brass, TabDevice.head(beard = false, diadem = false, plump = 1f),
        legend = "NERO CLAVD CAESAR AVG GER P M TR P IMP P P", big = true, seed = 0.6),
    TabCoinSpec("coin_trajan", "Trajan", TabMetal.silver, TabDevice.head(beard = false, diadem = false, plump = 0.3f),
        legend = "IMP TRAIANO AVG GER DAC P M TR P", seed = 3.4),
    TabCoinSpec("coin_hadrian", "Hadrian", TabMetal.gold, TabDevice.head(beard = true, diadem = false, plump = 0.2f),
        legend = "HADRIANVS AVGVSTVS", seed = 6.2),
    TabCoinSpec("coin_constantine", "Constantine", TabMetal.gold, TabDevice.head(beard = false, diadem = true, plump = 0.2f),
        legend = "CONSTANTINVS P F AVG", seed = 2.9),
)

/** A hand-struck flan: round, but never perfectly. */
private fun tabFlan(r: Rect, seed: Double): Path {
    val p = Path()
    val c = r.center
    val rad = min(r.width, r.height) / 2
    for (i in 0..60) {
        val a = i / 60.0 * PI * 2
        val k = 0.975 + 0.018 * sin(3 * a + seed) + 0.009 * sin(5 * a + seed * 2.3)
        val x = c.x + (cos(a) * k).toFloat() * rad
        val y = c.y + (sin(a) * k).toFloat() * rad
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    return p
}

/** The beaded border just inside the rim. */
private fun tabBeads(r: Rect, n: Int = 44): Path {
    val p = Path()
    val c = r.center
    val rad = min(r.width, r.height) / 2
    val b = rad * 0.045f
    for (i in 0 until n) {
        val a = i.toDouble() / n * PI * 2
        p.addOval(xywh(c.x + cos(a).toFloat() * rad - b, c.y + sin(a).toFloat() * rad - b, 2 * b, 2 * b))
    }
    return p
}

private fun pt(r: Rect, x: Float, y: Float) = Offset(r.left + x * r.width, r.top + y * r.height)

/** A Roman portrait head in profile, facing right, in a unit box (neck truncated at the bottom). */
private fun tabHead(r: Rect, plump: Float = 0f): Path {
    fun p(x: Float, y: Float) = pt(r, x, y)
    val j = plump
    return Path().apply {
        moveTo(p(0.31f, 0.97f))
        quadTo(p(0.28f, 0.71f), p(0.32f - j * 0.02f, 0.83f))
        quadTo(p(0.19f, 0.50f), p(0.19f, 0.63f))
        quadTo(p(0.47f, 0.13f), p(0.15f, 0.17f))
        quadTo(p(0.71f, 0.31f), p(0.67f, 0.13f))
        quadTo(p(0.715f, 0.395f), p(0.735f, 0.36f))
        quadTo(p(0.805f, 0.525f), p(0.74f, 0.45f))
        quadTo(p(0.745f, 0.555f), p(0.79f, 0.56f))
        lineTo(p(0.765f, 0.59f))
        lineTo(p(0.74f, 0.61f))
        lineTo(p(0.755f, 0.645f))
        quadTo(p(0.715f + j * 0.02f, 0.745f + j * 0.02f), p(0.76f + j * 0.01f, 0.71f))
        quadTo(p(0.60f, 0.80f + j * 0.03f), p(0.67f + j * 0.06f, 0.81f + j * 0.05f))
        quadTo(p(0.67f, 0.97f), p(0.585f, 0.89f))
        close()
    }
}

/** The chased-in details of a head: eye, brow, ear, hair curls, mouth. */
private fun tabHeadLines(r: Rect): Path {
    fun p(x: Float, y: Float) = pt(r, x, y)
    return Path().apply {
        // eye and brow
        moveTo(p(0.60f, 0.42f)); quadTo(p(0.67f, 0.425f), p(0.635f, 0.395f))
        moveTo(p(0.60f, 0.42f)); quadTo(p(0.67f, 0.425f), p(0.635f, 0.45f))
        moveTo(p(0.57f, 0.37f)); quadTo(p(0.70f, 0.375f), p(0.64f, 0.34f))
        // mouth
        moveTo(p(0.745f, 0.61f)); lineTo(p(0.70f, 0.62f))
        // ear
        moveTo(p(0.42f, 0.42f)); quadTo(p(0.43f, 0.56f), p(0.35f, 0.48f))
        moveTo(p(0.42f, 0.45f)); quadTo(p(0.425f, 0.52f), p(0.39f, 0.485f))
        // hair: rows of comma curls over the skull
        for ((cx, cy) in listOf(0.30f to 0.30f, 0.40f to 0.24f, 0.52f to 0.22f, 0.27f to 0.42f, 0.36f to 0.34f, 0.47f to 0.31f, 0.58f to 0.27f, 0.30f to 0.55f, 0.25f to 0.62f)) {
            val c = p(cx, cy)
            val s = r.width * 0.045f
            moveTo(c.x - s, c.y + s * 0.4f)
            quadTo(Offset(c.x + s, c.y + s * 0.2f), Offset(c.x, c.y - s * 1.3f))
        }
    }
}

/** A laurel wreath over the crown, tied at the back with two ribbons. */
private fun tabLaurel(r: Rect): Path {
    fun p(x: Float, y: Float) = pt(r, x, y)
    val a = Path()
    val c = p(0.45f, 0.50f)
    val rad = r.width * 0.30f
    for (i in 0 until 9) {
        val ang = (188 + i * 13.5) * PI / 180
        val base = Offset(c.x + cos(ang).toFloat() * rad, c.y + sin(ang).toFloat() * rad * 1.05f)
        for (side in listOf(-1.0, 1.0)) {
            val la = ang + PI / 2 + side * 0.9 + PI * 0.15
            val len = r.width * 0.085f
            val tip = Offset(base.x + cos(la).toFloat() * len, base.y + sin(la).toFloat() * len)
            val n = Offset(-sin(la).toFloat() * len * 0.32f, cos(la).toFloat() * len * 0.32f)
            val mid = Offset((base.x + tip.x) / 2, (base.y + tip.y) / 2)
            a.moveTo(base)
            a.quadTo(tip, Offset(mid.x + n.x, mid.y + n.y))
            a.quadTo(base, Offset(mid.x - n.x, mid.y - n.y))
        }
    }
    // ties
    a.moveTo(p(0.17f, 0.48f)); a.quadTo(p(0.09f, 0.66f), p(0.10f, 0.54f)); a.lineTo(p(0.12f, 0.67f))
    a.quadTo(p(0.19f, 0.50f), p(0.14f, 0.56f))
    a.moveTo(p(0.19f, 0.50f)); a.quadTo(p(0.17f, 0.72f), p(0.15f, 0.62f)); a.lineTo(p(0.20f, 0.72f))
    a.quadTo(p(0.21f, 0.51f), p(0.19f, 0.62f))
    return a
}

/** A pearl diadem (late emperors wore a jewelled band instead of the laurel). */
private fun tabDiadem(r: Rect): Path {
    fun p(x: Float, y: Float) = pt(r, x, y)
    val a = Path()
    val c = p(0.46f, 0.53f)
    val rad = r.width * 0.29f
    val b = r.width * 0.032f
    for (i in 0 until 9) {
        val ang = (192 + i * 12.5) * PI / 180
        val q = Offset(c.x + cos(ang).toFloat() * rad, c.y + sin(ang).toFloat() * rad * 1.02f)
        a.addOval(xywh(q.x - b, q.y - b, 2 * b, 2 * b))
    }
    a.addOval(xywh(p(0.15f, 0.49f).x - b * 1.3f, p(0.15f, 0.49f).y - b * 1.3f, 2.6f * b, 2.6f * b))
    a.moveTo(p(0.15f, 0.50f)); a.quadTo(p(0.10f, 0.68f), p(0.10f, 0.56f)); a.lineTo(p(0.13f, 0.68f))
    a.quadTo(p(0.17f, 0.51f), p(0.14f, 0.58f))
    return a
}

/** A short curly beard along the jaw (Hadrian, Janus). */
private fun tabBeard(r: Rect): Path {
    fun p(x: Float, y: Float) = pt(r, x, y)
    return Path().apply {
        moveTo(p(0.44f, 0.53f))
        quadTo(p(0.56f, 0.79f), p(0.45f, 0.72f))
        quadTo(p(0.74f, 0.76f), p(0.68f, 0.84f))
        quadTo(p(0.755f, 0.65f), p(0.77f, 0.70f))
        lineTo(p(0.69f, 0.64f))
        quadTo(p(0.70f, 0.575f), p(0.66f, 0.61f))
        lineTo(p(0.745f, 0.565f))
        quadTo(p(0.60f, 0.60f), p(0.66f, 0.54f))
        quadTo(p(0.44f, 0.53f), p(0.52f, 0.62f))
        close()
    }
}

/** The she-wolf, standing right with her head turned back, the twins beneath her (didrachm, 269 BC). */
private fun tabWolf(r: Rect): Path {
    fun p(x: Float, y: Float) = pt(r, x, y)
    val a = Path()
    // body
    a.moveTo(p(0.26f, 0.40f))
    a.quadTo(p(0.70f, 0.38f), p(0.48f, 0.32f))
    a.quadTo(p(0.72f, 0.55f), p(0.78f, 0.46f))
    a.quadTo(p(0.27f, 0.56f), p(0.50f, 0.60f))
    a.quadTo(p(0.26f, 0.40f), p(0.21f, 0.48f))
    // head bent back over the shoulder, muzzle down toward the twins
    a.moveTo(p(0.70f, 0.52f))
    for ((x, y) in listOf(0.655f to 0.465f, 0.59f to 0.45f, 0.53f to 0.44f, 0.525f to 0.415f, 0.62f to 0.34f, 0.655f to 0.30f,
        0.665f to 0.195f, 0.70f to 0.27f, 0.735f to 0.20f, 0.745f to 0.29f, 0.765f to 0.35f, 0.775f to 0.45f)) {
        a.lineTo(p(x, y))
    }
    a.close()
    // legs
    for ((x, l) in listOf(0.30f to -0.02f, 0.36f to 0.015f, 0.63f to -0.01f, 0.69f to 0.02f)) {
        a.moveTo(p(x - 0.032f, 0.50f)); a.lineTo(p(x + 0.032f, 0.50f))
        a.lineTo(p(x + 0.017f + l, 0.72f)); a.lineTo(p(x + 0.04f + l, 0.745f))
        a.lineTo(p(x - 0.022f + l, 0.745f)); a.lineTo(p(x - 0.017f + l, 0.70f))
        a.close()
    }
    // tail
    a.moveTo(p(0.25f, 0.41f))
    a.quadTo(p(0.12f, 0.67f), p(0.10f, 0.47f))
    a.lineTo(p(0.19f, 0.67f))
    a.quadTo(p(0.28f, 0.48f), p(0.20f, 0.53f))
    a.close()
    return a
}

/** The wolf's eye, ear and fur, chased into the relief. */
private fun tabWolfLines(r: Rect): Path {
    fun p(x: Float, y: Float) = pt(r, x, y)
    val a = Path()
    val e = r.width * 0.012f
    a.addOval(xywh(p(0.645f, 0.35f).x - e, p(0.645f, 0.35f).y - e, 2 * e, 2 * e))
    a.moveTo(p(0.555f, 0.44f)); a.lineTo(p(0.61f, 0.425f))
    // the shaggy ruff on her neck and the fur along her flank
    for (i in 0 until 4) { val y = 0.33f + i * 0.04f; a.moveTo(p(0.70f, y)); a.lineTo(p(0.74f, y + 0.03f)) }
    for (i in 0 until 4) { val x = 0.36f + i * 0.06f; a.moveTo(p(x, 0.43f)); a.quadTo(p(x + 0.03f, 0.52f), p(x + 0.03f, 0.46f)) }
    return a
}

/** Romulus and Remus, kneeling under the wolf and looking up. */
private fun tabTwins(r: Rect): Path {
    fun p(x: Float, y: Float) = pt(r, x, y)
    val a = Path()
    for (x in listOf(0.43f, 0.54f)) {
        val hr = r.width * 0.032f
        a.addOval(xywh(p(x, 0.60f).x - hr, p(x, 0.60f).y - hr, 2 * hr, 2 * hr))
        a.addOval(xywh(p(x - 0.045f, 0.62f).x, p(x, 0.62f).y, r.width * 0.075f, r.height * 0.11f))
        a.moveTo(p(x - 0.01f, 0.64f)); a.lineTo(p(x + 0.02f, 0.585f)); a.lineTo(p(x + 0.035f, 0.59f)); a.lineTo(p(x + 0.01f, 0.65f))
    }
    return a
}

/**
 * SwiftUI's `.shadow(color:radius:x:y:)` on the coin (no `.compositingGroup()`) is not one shadow of
 * the whole coin: SwiftUI hands it down to EVERY shape and text inside, so each part casts its own
 * soft shadow onto the parts drawn before it — which is what makes the coins read darker on iOS.
 * `CoinSh` carries that shadow through the coin's drawing; each piece draws its shadow, then itself.
 */
private class CoinSh(val a: Float, val r: Float, val dx: Float, val dy: Float) {
    fun flippedX() = CoinSh(a, r, -dx, dy)
}

private fun WD.shFill(sh: CoinSh?, p: Path, alpha: Float) {
    if (sh == null || alpha <= 0f) return
    blurFill(Path().apply { addPath(p, Offset(sh.dx, sh.dy)) }, Color.Black, sh.r, sh.a * alpha)
}

private fun WD.cFill(sh: CoinSh?, p: Path, c: Color) { shFill(sh, p, c.alpha); fill(p, c) }
private fun WD.cFill(sh: CoinSh?, p: Path, ink: Ink, frame: Rect, shAlpha: Float = 1f) { shFill(sh, p, shAlpha); fill(p, ink, frame) }
private fun WD.cStroke(sh: CoinSh?, p: Path, c: Color, width: Float, cap: StrokeCap = StrokeCap.Butt) {
    if (sh != null) shFill(sh, strokedPath(p, width, cap), c.alpha)
    stroke(p, c, width, cap = cap)
}

/** A text with its (blurred) shadow — the blur approximated by a few faint offset copies. */
private fun WD.textShadow(sh: CoinSh, s: String, r: Rect, style: androidx.compose.ui.text.TextStyle, alpha: Float) {
    val k = sh.r * 0.5f
    for ((ox, oy) in listOf(-k to -k, k to -k, -k to k, k to k, 0f to 0f)) {
        text(s, r.translate(sh.dx + ox, sh.dy + oy), style, Color.Black, alpha = sh.a * alpha * 0.22f)
    }
}

private fun WD.cText(sh: CoinSh?, s: String, r: Rect, style: androidx.compose.ui.text.TextStyle, c: Color) {
    if (sh != null) textShadow(sh, s, r, style, c.alpha)
    text(s, r, style, c)
}

/** Raised relief on a coin: a cast shadow, a lit face and a dark edge. */
private fun WD.tabRelief(shape: (Rect) -> Path, r: Rect, metal: TabMetal, d: Float, sh: CoinSh? = null) {
    cFill(sh, shape(r.translate(d * 0.012f, d * 0.018f)), metal.dark.copy(alpha = 0.7f))
    cFill(sh, shape(r), lg(metal.light, metal.mid, start = UP.topLeading, end = UP.bottomTrailing), r)
    cStroke(sh, shape(r), metal.dark.copy(alpha = 0.8f), max(0.5f, d * 0.009f))
}

private fun WD.tabPortrait(r: Rect, beard: Boolean, diadem: Boolean, plump: Float, metal: TabMetal, d: Float, sh: CoinSh? = null) {
    tabRelief({ tabHead(it, plump) }, r, metal, d, sh)
    if (beard) {
        cFill(sh, tabBeard(r), metal.mid.copy(alpha = 0.9f))
        cStroke(sh, tabBeard(r), metal.dark.copy(alpha = 0.6f), max(0.5f, d * 0.008f))
    }
    cStroke(sh, tabHeadLines(r), metal.dark.copy(alpha = 0.75f), max(0.5f, d * 0.01f), cap = StrokeCap.Round)
    if (diadem) tabRelief(::tabDiadem, r, metal, d, sh) else tabRelief(::tabLaurel, r, metal, d, sh)
}

/** One Roman coin, face up, filling the square `r` (d = its side). */
private fun WD.tabCoin(spec: TabCoinSpec, r0: Rect, sh: CoinSh? = null) {
    val d = min(r0.width, r0.height)
    val r = ctr(r0.center.x, r0.center.y, d, d)
    val m = spec.metal
    val c = r.center
    // the coin's thickness, then the face
    cFill(sh, tabFlan(r.translate(0f, d * 0.022f), spec.seed), m.dark)
    cFill(sh, tabFlan(r, spec.seed), RadialInk(listOf(m.light, m.mid, m.dark), Offset(0.36f, 0.30f), 0f, d * 0.78f), r)
    // the struck field sits a little lower than the rim
    val field = ctr(c.x, c.y, d * 0.86f, d * 0.86f)
    cFill(sh, circleP(field), RadialInk(listOf(m.dark.copy(alpha = 0.16f), m.dark.copy(alpha = 0.32f)), Offset(0.4f, 0.35f), 0f, d * 0.45f), field, shAlpha = 0.26f)
    cFill(sh, tabBeads(field), m.dark.copy(alpha = 0.55f))
    tabDevice(spec, c, d, sh)
    tabLegend(spec, c, d, sh)
    if (spec.top.isNotEmpty()) {
        val st = luCinzel(d * 0.15f, bold = true)
        val sz = textSize(spec.top, st)
        cText(sh, spec.top, ctr(c.x, c.y - d * 0.31f, sz.width + 2, sz.height + 2), st, m.dark.copy(alpha = 0.85f))
    }
    if (spec.exergue.isNotEmpty()) {
        cFill(sh, rectP(ctr(c.x, c.y + d * 0.215f, d * 0.56f, max(0.6f, d * 0.012f))), m.dark.copy(alpha = 0.6f))
        val st = luCinzel(d * 0.105f, bold = true)
        val sz = textSize(spec.exergue, st)
        cText(sh, spec.exergue, ctr(c.x, c.y + d * 0.30f, sz.width + 2, sz.height + 2), st, m.dark.copy(alpha = 0.85f))
    }
    // a soft shine on the upper left, and the worn rim
    val shine = ctr(c.x - d * 0.17f, c.y - d * 0.22f, d * 0.42f, d * 0.22f)
    if (sh != null) {
        // the shine's own shadow, offset on the screen (the shadow sits outside the rotation)
        val ss = ctr(shine.center.x + sh.dx, shine.center.y + sh.dy, shine.width, shine.height)
        rotated(-35f, ss.center) { blurFill(ellipseP(ss), Color.Black, d * 0.03f + sh.r, sh.a * 0.30f) }
    }
    rotated(-35f, shine.center) { blurFill(ellipseP(shine), Color.White.copy(alpha = 0.30f), d * 0.03f) }
    cStroke(sh, tabFlan(r, spec.seed), m.dark.copy(alpha = 0.7f), max(0.6f, d * 0.018f))
}

private fun WD.tabDevice(spec: TabCoinSpec, c: Offset, d: Float, sh: CoinSh?) {
    val m = spec.metal
    when (val dev = spec.device) {
        is TabDevice.head ->
            tabPortrait(ctr(c.x - d * 0.02f, c.y + d * 0.01f, d * 0.66f, d * 0.66f), dev.beard, dev.diadem, dev.plump, m, d, sh)
        TabDevice.janus -> {
            val b = d * 0.54f
            val cy = c.y + d * 0.06f
            val left = ctr(c.x - b * 0.30f, cy, b, b)
            scaled(-1f, 1f, left.center) { tabPortrait(left, beard = true, diadem = false, plump = 0f, metal = m, d = d, sh = sh?.flippedX()) }
            tabPortrait(ctr(c.x + b * 0.30f, cy, b, b), beard = true, diadem = false, plump = 0f, metal = m, d = d, sh = sh)
        }
        TabDevice.wolf -> {
            val r = ctr(c.x, c.y - d * 0.07f, d * 0.74f, d * 0.74f)
            tabRelief(::tabWolf, r, m, d, sh)
            cStroke(sh, tabWolfLines(r), m.dark.copy(alpha = 0.8f), max(0.5f, d * 0.01f), cap = StrokeCap.Round)
            tabRelief(::tabTwins, r, m, d, sh)
        }
    }
}

/** The legend runs clockwise around the rim, starting at the lower left. */
private fun WD.tabLegend(spec: TabCoinSpec, c: Offset, d: Float, sh: CoinSh?) {
    val chars = spec.legend.toList()
    if (chars.isEmpty()) return
    val span = 290.0
    val step = min(span / chars.size, 24.0)
    val start = -step * (chars.size - 1) / 2
    val st = luCinzel(d * 0.095f, bold = true)
    for (i in chars.indices) {
        val a = (start + i * step) * PI / 180
        val s = chars[i].toString()
        val sz = textSize(s, st)
        val at = Offset(c.x + sin(a).toFloat() * d * 0.355f, c.y - cos(a).toFloat() * d * 0.355f)
        val col = m(spec).dark.copy(alpha = 0.9f)
        if (sh != null) {
            // the letter's shadow: offset on the screen, so drawn as its own rotated letter
            val so = Offset(at.x + sh.dx, at.y + sh.dy)
            rotated((a * 180 / PI).toFloat(), so) {
                textShadow(CoinSh(sh.a, sh.r, 0f, 0f), s, ctr(so.x, so.y, sz.width + 2, sz.height + 2), st, col.alpha)
            }
        }
        rotated((a * 180 / PI).toFloat(), at) {
            text(s, ctr(at.x, at.y, sz.width + 2, sz.height + 2), st, col)
        }
    }
}

private fun m(spec: TabCoinSpec) = spec.metal

// MARK: The room

/** The cabinet's geometry on the canvas (fractions), shared by the drawing and the coin spots. */
private object TabCab {
    const val left = 0.17f
    const val right = 0.83f
    const val top = 0.39f
    const val bottom = 0.955f
    const val trayTop = 0.44f
    const val trayMid = 0.605f
    const val trayBottom = 0.775f
    val xs = listOf(0.275f, 0.425f, 0.575f, 0.725f)
    val rowY = listOf(0.508f, 0.675f)
    const val labelDY = 0.068f
    fun slot(i: Int): Offset = Offset(xs[i % 4], rowY[i / 4])
    fun size(spec: TabCoinSpec): Float = if (spec.big) 0.122f else 0.106f
}

private val tabWood = lg(hex(0x8a5428), hex(0x5e3416))
private val tabWoodLight = hex(0xa86a36)
private val tabWoodDark = hex(0x3f220e)
private val tabVelvet = hex(0x1d2a4f)

@Composable
internal fun TablinumRoom(s: WingState) {
    WingRoom(floor = hex(0xd9c6a0), floorLine = 0.64f) { w, h ->
        val things = ArrayList<WingPlaced>()
        tabCoins.forEachIndexed { i, spec ->
            if (s.has(spec.id)) {
                val slot = TabCab.slot(i)
                val size = TabCab.size(spec)
                val p = Offset(slot.x, slot.y - (if (spec.big) 0.01f else 0f))      // big coins sit a little higher, clear of their plates
                things.add(WingPlaced(spec.id, p.x, p.y + size * w / 2 / h, size) { sz ->
                    val box = Rect(0f, 0f, sz.width, sz.height)
                    // .shadow(color: .black.opacity(0.45), radius: 1.5, x: 0.5, y: 1.5) — cast by every part (see CoinSh)
                    tabCoin(spec, box, CoinSh(0.45f, 1.5f, 0.5f, 1.5f))
                    tabGlint(box, i * 0.83, spec.metal == TabMetal.gold)
                })
            }
        }
        if (s.has("tab_masks")) things.add(WingPlaced("tab_masks", 0.5f, 0.355f, 0.72f) { sz -> tabMasks(sz.width, sz.height) })
        WingStage(s, w, h, things) {
            WingCanvas(Modifier.fillMaxSize()) {
                tabFloor(w, h)
                tabCurtains(w, h)
                tabCabinet(w, h)
                tabCoins.forEachIndexed { i, spec ->
                    val slot = TabCab.slot(i)
                    val size = TabCab.size(spec)
                    val y = slot.y - (if (spec.big) 0.01f else 0f)
                    tabSlot(Offset(slot.x * w, y * h), spec.label, w, w * size, if (spec.big) 0.01f * h else 0f)
                }
            }
        }
    }
}

/** Every few seconds a glint of light runs across a coin (moved in its layer; none at rest). */
private fun WD.tabGlint(box: Rect, phase: Double, gold: Boolean) {
    val d = box.width
    clipped(circleP(box)) {
        motion(box, showsAtRest = false, tracks = { s ->
            fun cyc(t: Double): Double = (t / 6.5 + phase) % 1.0
            listOf(
                // runs across during the first 14% of each cycle
                AmbientTrack("transform.translation.x", 6.5) { t -> s.width * (-0.9 + 1.8 * min(1.0, cyc(t) / 0.14)) },
                AmbientTrack("opacity", 6.5) { t -> if (cyc(t) < 0.14) 1.0 else 0.0 },
            )
        }) {
            val r = ctr(box.center.x, box.center.y, d * 0.3f, d * 1.4f)
            rotated(28f, r.center) {
                fill(capsuleP(r), LinearInk(listOf(Color.Transparent, Color.White.copy(alpha = if (gold) 0.6f else 0.45f), Color.Transparent), UP.leading, UP.trailing), r)
            }
        }
    }
}

/** An empty velvet slot (a faint ring to fill) with a little brass name plate below it. */
private fun WD.tabSlot(c: Offset, label: String, w: Float, d: Float, drop: Float) {
    val ring = ctr(c.x, c.y, d * 1.04f, d * 1.04f)
    fill(circleP(ring), RadialInk(listOf(Color.Black.copy(alpha = 0.42f), Color.Black.copy(alpha = 0.18f)), Offset(0.45f, 0.4f), 0f, d * 0.55f), ring)
    stroke(circleP(ctr(c.x, c.y, d * 0.92f, d * 0.92f)), Fr.gold.copy(alpha = 0.4f), max(0.6f, w * 0.0025f), dash = floatArrayOf(w * 0.008f, w * 0.006f))
    stroke(trimmed(circleP(ring), 0.05f, 0.45f), Color.White.copy(alpha = 0.12f), max(0.6f, w * 0.003f))
    // the plate: `.frame(maxWidth: w·0.13)` on a view proposed the whole room (it is `.position`ed)
    // takes the full w·0.13, so every plate is the same width; the label shrinks to fit inside
    val st = luCinzel(w * 0.017f, bold = true)
    val s = label.uppercase()
    val ts = textSize(s, st)
    val padH = w * 0.008f
    val padV = w * 0.002f
    val pw = w * 0.13f
    val ph = ts.height + 2 * padV
    val plate = ctr(c.x, c.y + w * 0.074f + drop, pw, ph)
    fill(rrectP(plate, 1f), lg(hex(0xf3d27a), hex(0xb98a2e)), plate)
    text(s, Rect(plate.left + padH, plate.top + padV, plate.right - padH, plate.bottom - padV), st, hex(0x4a3510), minScale = 0.5f)
}

/** A floor of opus sectile: cream and red marble squares set on the diagonal, in perspective. */
private fun WD.tabFloor(w: Float, h: Float) {
    val y0 = h * 0.64f
    val H = h * 1.2f - y0 + h * 0.6f
    moved(-w, y0) {
        val r = Rect(0f, 0f, w * 3, H)
        fill(tabFloorTiles(r, false), hex(0xeadcbc))
        fill(tabFloorTiles(r, true), hex(0xc0714f))
        stroke(tabFloorTiles(r, true), hex(0x7c3a22).copy(alpha = 0.25f), 0.6f)
        val g = Rect(0f, 0f, w * 3, h * 0.12f)
        fill(rectP(g), lg(Color.Black.copy(alpha = 0.28f), Color.Transparent), g)
    }
}

/** Perspective checker cells; `odd` picks one colour of the checker. */
private fun tabFloorTiles(r: Rect, odd: Boolean): Path {
    val p = Path()
    val vx = r.center.x
    val vy = r.top - r.height * 1.6f      // vanishing point far above the floor
    val rows = 11
    val cols = 40
    fun pt(u: Float, v: Float): Offset {
        // v: 0 at the wall, 1 at the bottom; rows grow nearer the viewer
        val y = r.top + r.height * v.pow(1.35f)
        val s = (y - vy) / (r.bottom - vy)
        return Offset(vx + (r.left + r.width * u - vx) * s, y)
    }
    for (i in 0 until rows) for (j in 0 until cols) {
        if ((i + j) % 2 != (if (odd) 1 else 0)) continue
        val v0 = i.toFloat() / rows
        val v1 = (i + 1).toFloat() / rows
        val u0 = j.toFloat() / cols
        val u1 = (j + 1).toFloat() / cols
        val um = (u0 + u1) / 2
        val vm = (v0 + v1) / 2
        // a diamond inside each cell, and the four corner triangles of the other colour
        if (odd) {
            p.moveTo(pt(um, v0)); p.lineTo(pt(u1, vm)); p.lineTo(pt(um, v1)); p.lineTo(pt(u0, vm)); p.close()
        } else {
            p.moveTo(pt(u0, v0)); p.lineTo(pt(u1, v0)); p.lineTo(pt(u1, v1)); p.lineTo(pt(u0, v1)); p.close()
        }
    }
    return p
}

/** Saffron curtains tied back at both sides: the tablinum opened onto the atrium. */
private fun WD.tabCurtains(w: Float, h: Float) {
    // the rod across the top
    val rod = ctr(w * 0.5f, h * 0.045f, w * 3, h * 0.016f)
    fill(capsuleP(rod), lg(hex(0xf3d27a), hex(0x9c7420)), rod)
    for (side in listOf(-1f, 1f)) {
        val r = ctr(if (side < 0) w * 0.06f else w * 0.94f, h * 0.045f + h * 0.31f, w * 0.22f, h * 0.62f)
        scaled(-side, 1f, r.center) {
            fill(tabDrape(r), lg(listOf(hex(0xd99a3a), hex(0xb06e22), hex(0xe2a948), hex(0xa5631c), hex(0xd99a3a)), UP.leading, UP.trailing), r)
            stroke(tabDrapeFolds(r), hex(0x7a4512).copy(alpha = 0.35f), 1f)
            // a red band along the hem (masked by the drape drawn in the band's own frame)
            val band = Rect(r.left, r.bottom - h * 0.025f, r.right, r.bottom)
            clipped(tabDrape(band)) { fill(rectP(band), Fr.frame) }
        }
        // the gold tie-back cord and tassel
        val cord = ctr(if (side < 0) w * 0.075f else w * 0.925f, h * 0.40f, w * 0.08f, h * 0.012f)
        rotated(side * 12, cord.center) { fill(capsuleP(cord), Fr.gold) }
        tabTassel(ctr(if (side < 0) w * 0.11f else w * 0.89f, h * 0.43f, w * 0.02f, h * 0.05f))
    }
}

/** A curtain hanging on the left, gathered in at the tie-back and flaring to the floor. */
private fun tabDrape(r: Rect): Path {
    fun p(x: Float, y: Float) = pt(r, x, y)
    return Path().apply {
        moveTo(p(-1.5f, 0f))
        lineTo(p(1.0f, 0f))
        quadTo(p(0.45f, 0.58f), p(0.85f, 0.4f))
        quadTo(p(0.75f, 1.0f), p(0.5f, 0.8f))
        lineTo(p(-1.5f, 1.0f))
        close()
    }
}

private fun tabDrapeFolds(r: Rect): Path {
    fun p(x: Float, y: Float) = pt(r, x, y)
    return Path().apply {
        for (f in listOf(0.15f, 0.35f, 0.55f, 0.75f)) {
            moveTo(p(f * 1.0f, 0.0f))
            quadTo(p(f * 0.4f, 0.58f), p(f * 0.9f, 0.4f))
            quadTo(p(f * 0.7f, 1.0f), p(f * 0.45f, 0.8f))
        }
    }
}

private fun WD.tabTassel(r: Rect) {
    val w = r.width
    val h = r.height
    // Circle().frame(width: w·0.8) is a square (a Circle sizes itself square), top-aligned
    fill(circleP(xywh(r.left + w * 0.1f, r.top, w * 0.8f, w * 0.8f)), Fr.gold)
    val t = xywh(r.left, r.top + h * 0.3f, w, h * 0.7f)
    fill(trapezoid2(t), lg(Fr.gold, hex(0x9c7420)), t)
}

private fun trapezoid2(r: Rect): Path = Path().apply {
    moveTo(r.center.x - r.width * 0.2f, r.top); lineTo(r.center.x + r.width * 0.2f, r.top)
    lineTo(r.right, r.bottom); lineTo(r.left, r.bottom); close()
}

/** The walnut coin cabinet: cornice, open glazed doors, two velvet trays, drawers and lion feet. */
private fun WD.tabCabinet(w: Float, h: Float) {
    val L = TabCab.left * w
    val R = TabCab.right * w
    val T = TabCab.top * h
    val B = TabCab.bottom * h
    val cw = R - L
    val line = max(0.8f, w * 0.004f)
    // shadow on the floor
    fill(ellipseP(ctr(w * 0.5f, B - h * 0.005f, cw * 1.12f, h * 0.04f)), Color.Black.copy(alpha = 0.28f))
    // open doors, swung out toward us
    for (side in listOf(-1f, 1f)) {
        val r = ctr(if (side < 0) L - w * 0.03f else R + w * 0.03f, (TabCab.trayTop + TabCab.trayBottom) / 2 * h,
            w * 0.075f, (TabCab.trayBottom - TabCab.trayTop + 0.04f) * h)
        scaled(-side, 1f, r.center) { tabDoor(r) }
    }
    // carcass
    val car = ctr(w * 0.5f, (T + B - h * 0.03f) / 2, cw, B - T - h * 0.03f)
    fill(rectP(car), tabWood, car); stroke(rectP(car), tabWoodDark, line)
    // pilasters with fluting
    for (x in listOf(L + cw * 0.025f, R - cw * 0.025f)) {
        val r = ctr(x, (TabCab.trayTop + TabCab.trayBottom) / 2 * h, cw * 0.045f, (TabCab.trayBottom - TabCab.trayTop + 0.02f) * h)
        fill(rectP(r), hlg(tabWoodLight, hex(0x6e3f1c)), r)
        val fw = max(0.6f, cw * 0.004f)
        val gap = cw * 0.008f
        val total = 3 * fw + 2 * gap
        for (k in 0 until 3) fill(rectP(xywh(r.center.x - total / 2 + k * (fw + gap), r.top, fw, r.height)), tabWoodDark.copy(alpha = 0.35f))
    }
    // velvet trays with a wooden shelf between and gilt beading round them
    for (row in 0 until 2) {
        val y0 = (if (row == 0) TabCab.trayTop else TabCab.trayMid + 0.008f) * h
        val y1 = (if (row == 0) TabCab.trayMid - 0.008f else TabCab.trayBottom) * h
        val tray = ctr(w * 0.5f, (y0 + y1) / 2, cw * 0.86f, y1 - y0)
        fill(rectP(tray), lg(hex(0x111a36), tabVelvet, hex(0x24345e)), tray)
        stroke(rectP(tray), Fr.gold.copy(alpha = 0.85f), line)
        // the shade under the shelf above
        val sh = ctr(w * 0.5f, y0 + h * 0.0125f, cw * 0.86f, h * 0.025f)
        fill(rectP(sh), lg(Color.Black.copy(alpha = 0.45f), Color.Transparent), sh)
    }
    // cornice: frieze with a plaque, dentils, and a moulded top
    val cor = ctr(w * 0.5f, T, cw * 1.1f, h * 0.022f)
    fill(rectP(cor), lg(tabWoodLight, hex(0x6e3f1c)), cor); stroke(rectP(cor), tabWoodDark, line)
    run {
        val dw = cw * 0.022f
        val gap = cw * 0.012f
        val total = 26 * dw + 25 * gap
        for (k in 0 until 26) fill(rectP(ctr(w * 0.5f - total / 2 + dw / 2 + k * (dw + gap), T + h * 0.016f, dw, h * 0.01f)), tabWoodDark.copy(alpha = 0.55f))
    }
    run {
        val st = luCinzel(w * 0.026f, bold = true).tracking(w * 0.006f)
        val ts = textSize("NVMMI", st)
        val plate = ctr(w * 0.5f, T + h * 0.034f, ts.width + 2 * w * 0.02f, ts.height + 2 * w * 0.002f)
        fill(rrectP(plate, 1.5f), lg(hex(0xf6dc8c), hex(0xb98a2e)), plate)
        stroke(rrectP(plate, 1.5f), hex(0x7a5a18), 0.6f)
        text("NVMMI", plate, st, hex(0x4a3510))
    }
    // drawers with bronze ring pulls
    for (row in 0 until 2) {
        val y = (TabCab.trayBottom + 0.035f + row * 0.06f) * h
        for (fx in listOf(0.36f, 0.64f)) {
            val x = L + cw * fx
            val dr = ctr(x, y, cw * 0.42f, h * 0.05f)
            fill(rrectP(dr, 1.5f), lg(hex(0x95602f), hex(0x6a3b19)), dr)
            stroke(rrectP(dr, 1.5f), tabWoodDark, line * 0.8f)
            val inner = Rect(dr.left + w * 0.006f, dr.top + w * 0.006f, dr.right - w * 0.006f, dr.bottom - w * 0.006f)
            stroke(rrectP(inner, 1f), tabWoodLight.copy(alpha = 0.6f), 0.6f)
            stroke(circleP(ctr(x, y + h * 0.006f, w * 0.018f, w * 0.018f)), Fr.gold, max(0.8f, w * 0.004f))
            fill(circleP(ctr(x, y - h * 0.004f, w * 0.008f, w * 0.008f)), hex(0x9c7420))
        }
    }
    // plinth and lion feet
    fill(rectP(ctr(w * 0.5f, B - h * 0.035f, cw * 1.04f, h * 0.014f)), tabWoodDark)
    for (x in listOf(L + cw * 0.06f, R - cw * 0.06f)) {
        val r = ctr(x, B - h * 0.012f, w * 0.06f, h * 0.034f)
        fill(tabPaw(r), lg(hex(0x7a4a22), tabWoodDark), r)
    }
}

/** An open glazed door, seen edge-on as it swings toward the viewer (drawn for the left side). */
private fun WD.tabDoor(r: Rect) {
    val w = r.width
    val h = r.height
    fill(tabSkew(r), tabWood, r)
    val g = Rect(r.left + w * 0.18f, r.top + h * 0.05f, r.right - w * 0.18f, r.bottom - h * 0.05f)
    fill(tabSkew(g), lg(Color.White.copy(alpha = 0.28f), hex(0x9cc3cf).copy(alpha = 0.18f), Color.White.copy(alpha = 0.05f), start = UP.topLeading, end = UP.bottomTrailing), g)
    stroke(tabSkew(r), tabWoodDark, 1f)
    fill(circleP(ctr(r.center.x - w * 0.3f, r.center.y, w * 0.12f, w * 0.12f)), Fr.gold)
}

private fun tabSkew(r: Rect): Path = Path().apply {
    moveTo(r.left, r.top - r.height * 0.04f); lineTo(r.right, r.top)
    lineTo(r.right, r.bottom); lineTo(r.left, r.bottom + r.height * 0.04f); close()
}

private fun tabPaw(r: Rect): Path = Path().apply {
    moveTo(r.left + r.width * 0.25f, r.top)
    lineTo(r.right - r.width * 0.25f, r.top)
    quadTo(Offset(r.right, r.bottom), Offset(r.right - r.width * 0.1f, r.center.y))
    for (i in 0 until 3) {
        val x0 = r.right - r.width * i / 3
        val x1 = r.right - r.width * (i + 1) / 3
        quadTo(Offset(x1, r.bottom), Offset((x0 + x1) / 2, r.bottom - r.height * 0.35f))
    }
    quadTo(Offset(r.left + r.width * 0.25f, r.top), Offset(r.left + r.width * 0.1f, r.center.y))
    close()
}

// MARK: Ancestor masks

private class TabMaskSpec(val title: String, val hair: Color, val beard: Boolean, val bald: Boolean, val curls: Boolean)

private val tabMaskSpecs: List<TabMaskSpec> = listOf(
    TabMaskSpec("ABAVVS", hex(0xe8e2d4), beard = true, bald = true, curls = false),     // great-great-grandfather
    TabMaskSpec("PROAVVS", hex(0x9a8f80), beard = false, bald = true, curls = false),   // great-grandfather
    TabMaskSpec("AVVS", hex(0x6e5236), beard = false, bald = false, curls = true),      // grandfather
    TabMaskSpec("PATER", hex(0x3e2a18), beard = false, bald = false, curls = false),    // father
)

/** Four wax masks in their wooden shrines, joined by the painted family tree, oldest on the left. */
private fun WD.tabMasks(W: Float, H: Float) {
    val sw = W * 0.19f
    val sh = W * 0.27f
    val base = H - W * 0.02f
    // the stemma: the family tree painted on the wall, a red line of descent from shrine to shrine
    for (i in 0 until 3) {
        val x0 = W * (0.14f + i * 0.24f)
        val x1 = W * (0.14f + (i + 1) * 0.24f)
        val y = base - W * 0.011f - sh - W * 0.004f
        stroke(Path().apply { moveTo(x0, y); quadTo(Offset(x1, y), Offset((x0 + x1) / 2, y - sh * 0.42f)) },
            hex(0x5c120c).copy(alpha = 0.9f), max(1f, W * 0.007f), cap = StrokeCap.Round)
        // a little laurel leaf at the top of each arc
        for (s in listOf(-1f, 1f)) {
            val leaf = ctr((x0 + x1) / 2 + s * W * 0.012f, y - sh * 0.21f - W * 0.004f, W * 0.026f, W * 0.011f)
            rotated(s * 30, leaf.center) { fill(ellipseP(leaf), Fr.leaf) }
        }
        fill(circleP(ctr((x0 + x1) / 2, y - sh * 0.21f, W * 0.012f, W * 0.012f)), hex(0xb8322a))
    }
    // the wall shelf
    val shelf = ctr(W * 0.5f, base, W * 0.86f, W * 0.022f)
    fill(rectP(shelf), tabWood, shelf); stroke(rectP(shelf), tabWoodDark, 1f)
    for (fx in listOf(0.12f, 0.88f)) {
        val r = ctr(W * fx, base + W * 0.032f, W * 0.03f, W * 0.045f)
        scaled(if (fx < 0.5f) 1f else -1f, 1f, r.center) { fill(tabBracket(r), hex(0x5e3416)) }
    }
    for (i in tabMaskSpecs.indices) {
        tabShrine(tabMaskSpecs[i], ctr(W * (0.14f + i * 0.24f), base - W * 0.011f - sh / 2, sw, sh))
    }
}

/** (Swift's bracket uses `r.maxX * 0.9`, `r.maxY * 0.7` — absolute in its own frame: drawn at 0,0.) */
private fun tabBracket(r: Rect): Path = Path().apply {
    val w = r.width
    val h = r.height
    moveTo(r.left, r.top); lineTo(r.right, r.top)
    quadTo(Offset(r.left, r.bottom), Offset(r.left + w * 0.9f, r.top + h * 0.7f))
    close()
}

/** A little gabled cupboard holding one wax mask, its doors open and a name plate under it. */
private fun WD.tabShrine(spec: TabMaskSpec, r: Rect) {
    val w = r.width
    val h = r.height
    val cx = r.center.x
    val top = r.top
    // gable
    val gable = xywh(cx - w * 0.52f, top, w * 1.04f, h * 0.2f)
    fill(tabGable(gable), lg(tabWoodLight, hex(0x6e3f1c)), gable); stroke(tabGable(gable), tabWoodDark, 1f)
    // Circle().frame(width: w·0.08) is a square, top-aligned, then .offset(y: h·0.09)
    fill(circleP(xywh(cx - w * 0.04f, top + h * 0.09f, w * 0.08f, w * 0.08f)), Fr.gold)
    // box with a dark interior
    val box = xywh(cx - w * 0.45f, top + h * 0.2f, w * 0.9f, h * 0.62f)
    fill(rectP(box), tabWood, box); stroke(rectP(box), tabWoodDark, 1f)
    val inner = xywh(cx - w * 0.36f, top + h * 0.25f, w * 0.72f, h * 0.52f)
    fill(rectP(inner), lg(hex(0x2a160a), hex(0x4a2a14)), inner)
    // open doors
    for (s in listOf(-1f, 1f)) {
        val d = xywh(cx + s * w * 0.52f - w * 0.07f, top + h * 0.23f, w * 0.14f, h * 0.56f)
        scaled(s, 1f, d.center) { fill(tabSkew(d), hex(0x7a4a22)); stroke(tabSkew(d), tabWoodDark, 0.8f) }
    }
    tabMaskFace(spec, xywh(cx - w * 0.28f, top + h * 0.27f, w * 0.56f, h * 0.48f))
    // titulus
    val tit = xywh(cx - w * 0.43f, top + h * 0.85f, w * 0.86f, h * 0.11f)
    fill(rectP(tit), Fr.parchment); stroke(rectP(tit), Fr.trunk, 0.6f)
    text(spec.title, tit, luCinzel(w * 0.13f, bold = true), Fr.ink, minScale = 0.4f)
}

private fun tabGable(r: Rect): Path = Path().apply {
    moveTo(r.left, r.bottom); lineTo(r.center.x, r.top); lineTo(r.right, r.bottom); close()
}

/** A wax portrait mask, front view: warm wax skin, closed calm features, painted hair. */
private fun WD.tabMaskFace(spec: TabMaskSpec, r: Rect) {
    val w = r.width
    val h = r.height
    moved(r.left, r.top) {
        val cx = w / 2
        val cy = h / 2
        val faceR = ctr(cx, cy, w * 0.78f, h * 0.94f)
        val wax = lg(hex(0xf6e7c8), hex(0xd8bf92), start = UP.topLeading, end = UP.bottomTrailing)
        val line = hex(0x7a5a36)
        // ears
        for (s in listOf(-1f, 1f)) fill(ellipseP(ctr(cx + s * w * 0.38f, cy, w * 0.16f, h * 0.24f)), hex(0xe2cba0))
        fill(ellipseP(faceR), wax, faceR)
        // hair cap
        if (spec.bald) {
            stroke(trimmed(ellipseP(ctr(cx, cy, w * 0.78f, h * 0.9f)), 0.55f, 0.95f), spec.hair, h * 0.06f, alpha = 0.9f)
        } else {
            fill(trimmed(ellipseP(ctr(cx, cy - h * 0.18f, w * 0.82f, h * 0.6f)), 0.5f, 1.0f), spec.hair)
            if (spec.curls) {
                val d = w * 0.15f
                for (k in 0 until 5) fill(circleP(ctr(cx - 2.5f * d + d / 2 + k * d, cy - h * 0.2f, d, d)), spec.hair)
            }
        }
        // brows, closed eyes, nose, mouth
        val f = Path().apply {
            for (s in listOf(-1f, 1f)) {
                moveTo(w * (0.5f + s * 0.08f), h * 0.36f)
                quadTo(Offset(w * (0.5f + s * 0.27f), h * 0.37f), Offset(w * (0.5f + s * 0.18f), h * 0.31f))
                moveTo(w * (0.5f + s * 0.1f), h * 0.44f)
                quadTo(Offset(w * (0.5f + s * 0.25f), h * 0.44f), Offset(w * (0.5f + s * 0.175f), h * 0.48f))
            }
            moveTo(w * 0.49f, h * 0.42f); lineTo(w * 0.46f, h * 0.6f)
            quadTo(Offset(w * 0.56f, h * 0.6f), Offset(w * 0.5f, h * 0.64f))
            moveTo(w * 0.40f, h * 0.725f); quadTo(Offset(w * 0.60f, h * 0.725f), Offset(w * 0.5f, h * 0.735f))
            // age lines
            if (spec.bald) {
                moveTo(w * 0.36f, h * 0.25f); quadTo(Offset(w * 0.64f, h * 0.25f), Offset(w * 0.5f, h * 0.22f))
                moveTo(w * 0.31f, h * 0.58f); quadTo(Offset(w * 0.36f, h * 0.76f), Offset(w * 0.3f, h * 0.68f))
                moveTo(w * 0.69f, h * 0.58f); quadTo(Offset(w * 0.64f, h * 0.76f), Offset(w * 0.7f, h * 0.68f))
            }
        }
        stroke(f, line, max(0.6f, w * 0.035f), cap = StrokeCap.Round)
        if (spec.beard) {
            clipped(ellipseP(faceR)) {
                fill(trimmed(ellipseP(ctr(cx, cy + h * 0.2f, w * 0.74f, h * 0.5f)), 0.0f, 0.5f), spec.hair)
            }
            stroke(Path().apply { moveTo(w * 0.4f, h * 0.72f); quadTo(Offset(w * 0.6f, h * 0.72f), Offset(w * 0.5f, h * 0.75f)) },
                line, max(0.6f, w * 0.035f))
        }
    }
}

// MARK: Card thumbnails

@Composable
fun TablinumThumb(id: String, modifier: Modifier = Modifier) {
    WingCanvas(modifier) { sz ->
        val w = sz.width
        val h = sz.height
        val spec = tabCoins.firstOrNull { it.id == id }
        if (spec != null) {
            val d = min(w, h) * (if (spec.big) 0.86f else 0.78f)
            val box = ctr(w / 2, h / 2, d, d)
            // .shadow(color: .black.opacity(0.35), radius: 2, x: 1, y: 2) — cast by every part (see CoinSh)
            tabCoin(spec, box, CoinSh(0.35f, 2f, 1f, 2f))
        } else if (id == "tab_masks") {
            // two of the shrines, joined by the family-tree line
            val sh = min(h * 0.76f, w * 0.42f / 0.7f)
            val sw = sh * 0.7f
            stroke(Path().apply {
                moveTo(w / 2 - sw * 0.55f, h / 2 - sh * 0.5f)
                quadTo(Offset(w / 2 + sw * 0.55f, h / 2 - sh * 0.5f), Offset(w / 2, h / 2 - sh * 0.75f))
            }, hex(0x5c120c), 1.2f)
            val total = sw * 2.1f
            tabShrine(tabMaskSpecs[0], xywh(w / 2 - total / 2, h / 2 - sh / 2, sw, sh))
            tabShrine(tabMaskSpecs[3], xywh(w / 2 - total / 2 + sw * 1.1f, h / 2 - sh / 2, sw, sh))
        }
    }
}

@Suppress("unused")
private val tabSizeRef = Size.Zero
