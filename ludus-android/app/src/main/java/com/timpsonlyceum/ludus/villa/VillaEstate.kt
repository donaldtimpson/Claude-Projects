package com.timpsonlyceum.ludus.villa

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Canvas as GCanvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.timpsonlyceum.ludus.core.AmbientArt
import com.timpsonlyceum.ludus.core.AmbientLayer
import com.timpsonlyceum.ludus.core.AmbientSprite
import com.timpsonlyceum.ludus.core.AmbientTrack
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.rememberAmbientTime
import com.timpsonlyceum.ludus.core.sparklePath
import com.timpsonlyceum.ludus.core.swiftSpring
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// MARK: - The wing rooms — now the covers of the Album's pages (VillaEstate.swift)
//
// Each world of the arcade has a drawn ROOM (the Library for Language Arts, the Music Room for Music…),
// first made as the villa's wings. In the Album each one is a page's cover: the room furnishes itself,
// thing by thing, as the child gilds that page's cards, and a finished page gets gold leaf.
// Each room lives in its own file (Wing<Name>.kt): its furnishings (`VillaItem`s, cheapest first =
// the order they arrive), where each stands, and the drawings (also used as card pictures, `t:` art).
//
// A room is drawn on a fixed design canvas (`wingCanvas`, 400 × 450) scaled to fit; spare room on a
// wide or tall frame becomes more wall above and more floor below, never a stretched room.
//
// Album side: `wingRoom(wing, state, gilded)` (a page's cover), `wingThumb(id)` (a card's picture,
// WingThumbs.kt), `LocalCoverStill provides true` (a cover in the grid holds still), and
// `WingRoom { w, h -> }` + `Modifier.wingMotion` for the prize hall.

/** The fixed design canvas every room is drawn on. */
val wingCanvas = Size(400f, 450f)

/** A room's furnishing (what the villa used to sell; now each arrives as its page gilds). */
data class VillaItem(
    val id: String,
    val name: String,
    val category: VillaCategory,
    val price: VillaPrice,
    val blurb: String,
    val place: String = "",
)

sealed class VillaPrice {
    data class denarii(val n: Int) : VillaPrice()
    data class aurei(val n: Int) : VillaPrice()

    val amount: Int get() = when (this) { is denarii -> n; is aurei -> n }
}

enum class VillaCategory { garden }

/** Every room's furnishings, by wing id. */
val wingFurnishings: Map<String, List<VillaItem>> by lazy {
    mapOf(
        "library" to libraryItems, "counting" to countingItems, "odeum" to odeumItems, "harbor" to harborItems,
        "workshop" to workshopItems, "tablinum" to tablinumItems, "kitchen" to kitchenItems, "palaestra" to palaestraItems,
    )
}

// MARK: - Fresco palette

object Fr {
    val frame = hex(0x8f2a1e)       // Pompeian red
    val frameDeep = hex(0x6b1d14)
    val gold = hex(0xd9a944)
    val skyTop = hex(0x9cc3cf)
    val skyLow = hex(0xf3dfb0)
    val hillBack = hex(0x9fae7c)
    val hillFront = hex(0x7f9560)
    val lawn = hex(0x86a35a)
    val lawnDeep = hex(0x5f7d3d)
    val stucco = hex(0xf1e2c0)
    val stuccoShade = hex(0xd9c49a)
    val ochre = hex(0xc98a3c)
    val tile = hex(0xb5552f)
    val tileDeep = hex(0x8a3b1f)
    val marble = hex(0xf7f2e6)
    val marbleShade = hex(0xc9c1ae)
    val path = hex(0xd8c39a)
    val water = hex(0x5fa6c4)
    val leaf = hex(0x4f7a3a)
    val leafDark = hex(0x355a29)
    val trunk = hex(0x6e4a2c)
    val parchment = hex(0xf4e7c9)
    val ink = hex(0x3a2412)
}

/** Covers in a grid hold still (no per-frame redraw); the open page's cover moves. (`\.coverStill`) */
val LocalCoverStill = compositionLocalOf { false }

/** Inside a room (`WingRoom`): its parts move. The same drawings on a card hold still. (`\.wingLive`) */
val LocalWingLive = compositionLocalOf { false }

data class VillaWing(
    val id: String,          // "library" — items in it carry `place == id`
    val name: String,        // "The Library"
    val latin: String,       // "Bibliotheca"
    val short: String,       // "Library" — the place switcher's chip
    val landmark: String,    // the home map's name for its world ("The Library") — what to win a laurel in
    val subject: String,     // the world's subject (LudusWorld.subject)
    val icon: String,        // SF Symbol for the place switcher
    val blurb: String,       // what the room is, in one line
) {
    val ownedID: String get() = "wing_$id"

    /** Furnishings in the order they arrive (cheapest first, as the villa priced them — except the
     *  Game Court, where the puzzles and games come first and the athletics after). */
    val furnishings: List<VillaItem>
        get() {
            val all = (wingFurnishings[id] ?: emptyList()).sortedBy { it.price.amount }
            if (id != "palaestra") return all
            val order = listOf("pal_tali", "pal_board", "pal_maze", "pal_sand", "pal_dummy", "pal_discus", "pal_weights", "pal_horse")
            return all.sortedBy { order.indexOf(it.id).let { i -> if (i < 0) 99 else i } }
        }

    /** The first `fraction` (0…1) of them. */
    fun furnished(fraction: Double): Set<String> {
        val all = furnishings
        val n = floor(all.size * min(1.0, max(0.0, fraction))).toInt()
        return all.take(n).map { it.id }.toSet()
    }
}

val villaWings: List<VillaWing> = listOf(
    VillaWing("library", "The Library", "Bibliotheca", "Library", "The Library", "Language Arts", "books.vertical.fill",
        "Scrolls, a writing desk and the great poets."),
    VillaWing("counting", "The Counting Room", "Tabula", "Counting", "The Temple", "Math", "number",
        "Where Romans counted, weighed and measured."),
    VillaWing("odeum", "The Music Room", "Odeum", "Music", "The Theatre", "Music", "music.note",
        "Lyres, pipes and drums for the household band."),
    VillaWing("harbor", "The Harbor", "Portus", "Harbor", "The Lighthouse", "Geography", "sailboat.fill",
        "Your own dock on the sea — ships, maps and a lighthouse."),
    VillaWing("workshop", "The Workshop", "Officina", "Workshop", "Mount Vesuvius", "Science", "hammer.fill",
        "Fire, water and clever machines."),
    VillaWing("tablinum", "The Tablinum", "Tablinum", "Tablinum", "The Forum", "History", "seal.fill",
        "The family's record room: ancestors' masks and a cabinet of Roman coins."),
    VillaWing("kitchen", "The Kitchen", "Culina", "Kitchen", "The Market", "Money & Life Skills", "frying.pan.fill",
        "Bread, olive oil and a busy market table."),
    VillaWing("palaestra", "The Game Court", "Ludus", "Games", "The Colosseum", "Logic & Puzzles", "puzzlepiece.fill",
        "A labyrinth, board games and puzzles in the sun."),
)

// MARK: - The room every wing is drawn in
//
// A wing draws its furniture on the fixed design canvas (400 × 450), scaled to fit and centered; spare
// room on a wide or tall frame becomes more wall above and more floor below, never a stretched room.
// `WingRoom` paints the shared fresco wall (a dado, red panels, a frieze) and a floor, then lays the
// wing's content over the canvas. Content places things with `WingSpot` (feet at canvas fractions).
//
// Frame budget: the room is drawn ONCE (each piece its own recorded layer). What moves in it (a
// lamp's flame, a plumb line, a coin's glint, smoke) is a part pre-drawn once and moved in an overlay
// layer at 15 fps (`WD.motion` / `WD.sprites`, `Modifier.wingMotion`), so an open page redraws only
// those small layers. A cover in the album's grid and Reduce Motion show each part at rest. Only a
// thing being played with (a lyre strummed) runs a clock (`WingCanvas(moving = true)` = `WingTick`).

/**
 * The room: wall (or sky), floor and the wing's [content] laid over the design canvas, which is
 * `w × h` points at `(ox, oy)` inside this frame. [content] gets (w, h) and is placed and sized there.
 */
@Composable
fun WingRoom(
    modifier: Modifier = Modifier,
    wall: Color = Fr.frame,
    panel: Color = hex(0xa8432f),
    floor: Color = hex(0xc9a46b),
    floorLine: Float = 0.62f,          // where the wall meets the floor (canvas fraction)
    outdoor: Boolean = false,          // harbor/yard: sky instead of wall
    content: @Composable (w: Float, h: Float) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val fw = maxWidth.value
        val fh = maxHeight.value
        val c = wingCanvas
        val k = max(0.01f, min(fw / c.width, fh / c.height))
        val w = c.width * k
        val h = c.height * k
        val ox = (fw - w) / 2
        val oy = (fh - h) * 0.55f
        val fy = oy + h * floorLine
        WingCanvas(Modifier.fillMaxSize()) { sz ->
            if (outdoor) {
                val r = Rect(0f, 0f, sz.width, max(1f, fy))
                fill(rectP(r), lg(hex(0x9cc3cf), hex(0xf3dfb0)), r)
            } else {
                frescoWall(wall, panel, w, ox, sz.width, max(1f, fy))
            }
            val fr = Rect(0f, fy, sz.width, fy + max(0f, sz.height - fy))
            fill(rectP(fr), lg(floor, floor.copy(alpha = floor.alpha * 0.82f)), fr)
            if (!outdoor) fill(rectP(Rect(0f, fy, sz.width, fy + 3f)), Color.Black.copy(alpha = 0.18f))
        }
        CompositionLocalProvider(LocalWingLive provides true) {
            Box(Modifier.offset(ox.dp, oy.dp).requiredSize(w.dp, h.dp)) {
                content(w, h)
            }
        }
    }
}

/** The painted wall of a room: Pompeian red panels framed in ochre over a dark dado, under a frieze. */
private fun WD.frescoWall(wall: Color, panel: Color, w: Float, ox: Float, fw: Float, height: Float) {
    fill(rectP(Rect(0f, 0f, fw, height)), wall)
    val pw = w * 0.22f
    val gap = w * 0.04f
    val n = ceil(fw / (pw + gap)).toInt() + 2
    // panels, lined up with the canvas so they sit the same on every screen
    for (i in -n / 2 until n) {
        val x = ox + w * 0.07f + i * (pw + gap)
        val r = xywh(x, height * 0.16f, pw, max(1f, height * 0.56f))
        fill(rrectP(r, 2f), panel)
        stroke(rrectP(r, 2f), Fr.ochre.copy(alpha = 0.9f), 2f)
    }
    // frieze along the top and a dark dado along the bottom
    fill(rectP(Rect(0f, 0f, fw, max(1f, height * 0.06f))), Fr.ochre)
    fill(rectP(xywh(0f, height * 0.06f, fw, 2f)), Color.Black.copy(alpha = 0.25f))
    fill(rectP(xywh(0f, height * 0.82f, fw, max(1f, height * 0.18f))), hex(0x3b2418))
}

/** The moment a thing at rest is drawn at. */
const val wingStillTime: Double = 0.0

/**
 * A clock for a thing being played with (tapped), at 30 Hz while [moving]; otherwise [content] is
 * drawn once at `wingStillTime`. (Idle ambience is never a clock: use `wingMotion`.) For drawings in
 * the wing kit use `WingCanvas(moving = …)` and read `t` instead.
 */
@Composable
fun WingTick(moving: Boolean = false, content: @Composable (t: Double) -> Unit) {
    if (!moving || !wingIsLive()) content(wingStillTime)
    else {
        val t by com.timpsonlyceum.ludus.core.rememberGameTime(paused = false)
        content(t)
    }
}

/**
 * Draws this view ONCE and moves it in its graphics layer: `tracks` (given the view's size, points)
 * rotate or scale it about `anchor` (a unit point of its frame), slide it ("transform.translation.x/y",
 * in points) or fade it ("opacity"), stepped at [fps] on the shared ambient grid. At rest — this view
 * as drawn (or nothing, if not `showsAtRest`: a passing glint) — outside a room (a card's picture), on
 * a cover in the album's grid and under Reduce Motion. (`pad` is kept for parity: a graphics layer
 * never clips what draws outside the frame.)
 */
@Suppress("UNUSED_PARAMETER")
fun Modifier.wingMotion(anchor: Offset = UP.center, pad: Float = 0f, fps: Double = 15.0, showsAtRest: Boolean = true,
                        tracks: (Size) -> List<AmbientTrack>): Modifier = composed {
    if (!wingIsLive()) {
        if (showsAtRest) this else this.graphicsLayer { alpha = 0f }
    } else {
        val time = rememberAmbientTime(fps, paused = false)
        val tr by rememberUpdatedState(tracks)
        this.graphicsLayer {
            val k = density
            val s = Size(size.width / k, size.height / k)
            val now = time.value
            transformOrigin = TransformOrigin(anchor.x, anchor.y)
            for (t in tr(s)) {
                val n = max(2, (t.period * fps).roundToInt())
                val p = n / fps
                val idx = floor(((now % p + p) % p) * fps).coerceIn(0.0, (n - 1).toDouble())
                val v = t.value(idx * p / n)
                when (t.keyPath) {
                    "transform.translation.x" -> translationX = (v * k).toFloat()
                    "transform.translation.y" -> translationY = (v * k).toFloat()
                    "transform.scale" -> { scaleX = v.toFloat(); scaleY = v.toFloat() }
                    "transform.scale.x" -> scaleX = v.toFloat()
                    "transform.scale.y" -> scaleY = v.toFloat()
                    "transform.rotation.z", "transform.rotation" -> rotationZ = (v * 180 / PI).toFloat()
                    "opacity" -> alpha = v.toFloat().coerceIn(0f, 1f)
                }
            }
        }
    }
}

/** A flame's flicker (≈ 1 ± 0.19), seamless over 2π seconds when `a` and `b` are whole numbers. */
fun wingFlicker(t: Double, a: Double = 9.0, b: Double = 23.0, phase: Double = 1.0): Double =
    1 + 0.12 * sin(t * a) + 0.07 * sin(t * b + phase)

/** Where a moving picture is at a moment: its centre (a unit point of the frame it moves in), its
 *  scale across and down (negative flips it), its turn (degrees) and its opacity. */
class WingPose(
    val x: Double, val y: Double,
    scale: Double = 1.0, sx: Double? = null, sy: Double? = null,
    val angle: Double = 0.0, val opacity: Double = 1.0,
) {
    val sx: Double = sx ?: scale
    val sy: Double = sy ?: scale
}

/**
 * `count` copies of one small picture (a puff of smoke, a bubble, a flame, a bee) moved about this
 * frame: `pose(i, t)` says where copy i is at time t, looping every `period` s. `size` is the
 * picture's frame in fractions of this frame; `picture` draws in its own box (points). At rest (on a
 * card, a grid cover, Reduce Motion) each copy is drawn as it is at t = 0. Not hit-testable.
 * (Inside a wing-kit drawing use `WD.sprites`.)
 */
@Composable
fun WingSprites(modifier: Modifier = Modifier, count: Int = 1, period: Double, size: Size, fps: Double = 15.0,
                pose: (Int, Double) -> WingPose, picture: WD.(Size) -> Unit) {
    WingCanvas(modifier.fillMaxSize()) { s ->
        sprites(Rect(0f, 0f, s.width, s.height), count, period, size, fps, pose, picture)
    }
}

/**
 * Places a thing by its FEET at canvas fractions (x, y) with a box `size` canvas-widths wide.
 * `lift` is the bounce when bought or tapped (springs up as the album animates it; drops back at once).
 */
@Composable
fun WingSpot(x: Float, y: Float, size: Float, w: Float, h: Float, lift: Float = 1f, modifier: Modifier = Modifier,
             thing: @Composable () -> Unit) {
    val s = w * size
    // the album springs a thing up (`withAnimation(.spring(response: 0.25, dampingFraction: 0.5))`)
    // and lets it drop back without an animation
    val anim = remember { Animatable(lift) }
    LaunchedEffect(lift) { if (lift > anim.value) anim.animateTo(lift, swiftSpring(0.25, 0.5)) else anim.snapTo(lift) }
    Box(
        modifier
            .offset((x * w - s / 2).dp, (y * h - s).dp)
            .size(s.dp)
            .graphicsLayer { val l = anim.value; scaleX = l; scaleY = l; transformOrigin = TransformOrigin(0.5f, 1f) },
    ) { thing() }
}

/** What a room shows: which furnishings are in, and which one is bouncing (tapped). */
data class WingState(
    val owned: Set<String>,
    val justBought: String? = null,
    val poke: String? = null,
    val onTap: (String) -> Unit = {},
) {
    fun has(id: String): Boolean = owned.contains(id)
    fun lift(id: String): Float = if (justBought == id || poke == id) 1.14f else 1f
}

/**
 * One thing standing in a room: its spot (feet at canvas fractions, box `size` canvas-widths), its
 * stacking order (`zIndex`; things of equal z keep list order), whether its whole box takes a tap
 * (`contentShape(Rectangle())`; otherwise, as SwiftUI, only where it is drawn), whether it is being
 * played with (`moving` → its `t` runs) and its drawing (in its square box, points).
 */
internal class WingPlaced(
    val id: String, val x: Float, val y: Float, val size: Float,
    val z: Float = 0f,
    val wholeBox: Boolean = false,
    val moving: Boolean = false,
    val draw: WD.(Size) -> Unit,
)

/**
 * The content of a room: [backdrop] (drawn first, takes no taps) and the [things] on their spots
 * (each its own layer, lifted when bought/tapped). A tap goes to the front-most thing drawn under
 * the finger, as SwiftUI hit-tests shapes.
 */
@Composable
internal fun WingStage(s: WingState, w: Float, h: Float, things: List<WingPlaced>, onTap: (String) -> Unit = s.onTap,
                       backdrop: @Composable () -> Unit) {
    val tm = rememberTextMeasurer()
    Box(Modifier.fillMaxSize().wingTaps(things, w, h, tm, onTap)) {
        backdrop()
        for (p in things) {
            key(p.id) {
                WingSpot(p.x, p.y, p.size, w, h, s.lift(p.id), Modifier.zIndex(p.z)) {
                    WingCanvas(Modifier.fillMaxSize(), moving = p.moving) { sz -> p.draw(this, sz) }
                }
            }
        }
    }
}

private fun Modifier.wingTaps(things: List<WingPlaced>, w: Float, h: Float, tm: TextMeasurer, onTap: (String) -> Unit): Modifier = composed {
    val ts by rememberUpdatedState(things)
    val geo by rememberUpdatedState(Size(w, h))
    val tap by rememberUpdatedState(onTap)
    pointerInput(Unit) {
        detectTapGestures { p ->
            val x = p.x / density
            val y = p.y / density
            val front = ts.withIndex().sortedWith(compareByDescending<IndexedValue<WingPlaced>> { it.value.z }.thenByDescending { it.index })
            val hit = front.firstOrNull { (_, t) ->
                val b = spotBox(t.x, t.y, t.size, geo.width, geo.height)
                if (!b.contains(Offset(x, y))) false
                else t.wholeBox || drawnAt(t, (x - b.left) / b.width, (y - b.top) / b.height, tm)
            }
            hit?.let { tap(it.value.id) }
        }
    }
}

/** Is the thing drawn at unit point (u, v) of its box? (A small still render, alpha-tested.) */
private fun drawnAt(t: WingPlaced, u: Float, v: Float, tm: TextMeasurer): Boolean {
    val n = 96
    val bmp = ImageBitmap(n, n)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, GCanvas(bmp), Size(n.toFloat(), n.toFloat())) {
        wingStill(tm) { t.draw(this, Size(n.toFloat(), n.toFloat())) }
    }
    val px = IntArray(n * n)
    bmp.readPixels(px)
    val cx = (u * n).toInt()
    val cy = (v * n).toInt()
    for (dy in -2..2) for (dx in -2..2) {
        val xx = cx + dx
        val yy = cy + dy
        if (xx in 0 until n && yy in 0 until n && (px[yy * n + xx] ushr 24) > 24) return true
    }
    return false
}

/** A thing's box on the canvas (WingSpot's frame). */
internal fun spotBox(x: Float, y: Float, size: Float, w: Float, h: Float): Rect {
    val s = w * size
    return Rect(x * w - s / 2, y * h - s, x * w + s / 2, y * h)
}

/** A room drawn with the things in `s`; gold leaf along the top when `gilded` (a finished page). */
@Composable
fun wingRoom(wing: VillaWing, s: WingState, gilded: Boolean = false, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize()) {
        wingRoomArt(wing, s)
        if (gilded) GildOverlay(Modifier.fillMaxSize())
    }
}

@Composable
private fun wingRoomArt(wing: VillaWing, s: WingState) {
    when (wing.id) {
        "library" -> LibraryRoom(s)
        "counting" -> CountingRoom(s)
        "odeum" -> OdeumRoom(s)
        "harbor" -> HarborRoom(s)
        "workshop" -> WorkshopRoom(s)
        "tablinum" -> TablinumRoom(s)
        "kitchen" -> KitchenRoom(s)
        "palaestra" -> PalaestraRoom(s)
        else -> {}
    }
}

// MARK: - Gold leaf

/** A gilded wing: a gold frieze along the top, warm gold light from above and a few slow glints. */
@Composable
fun GildOverlay(modifier: Modifier = Modifier) {
    val still = LocalCoverStill.current      // a cover in the album's grid holds still
    BoxWithConstraints(modifier) {
        val w = maxWidth.value
        val h = maxHeight.value
        WingCanvas(Modifier.fillMaxSize()) { sz ->
            val all = Rect(0f, 0f, sz.width, sz.height)
            fill(rectP(all), LinearInk(listOf(hex(0xffd76a).copy(alpha = 0.28f), Color.Transparent), UP.top, UP.center), all)
            // the frieze: a gilt band with a running row of rosettes
            val bh = max(8f, h * 0.05f)
            val band = Rect(0f, 0f, sz.width, bh)
            fill(rectP(band), lg(hex(0xfbe08a), Fr.gold, hex(0xa87a1f)), band)
            val n = max(4, (w / 26).toInt())
            val d = max(4f, h * 0.018f)
            val cell = sz.width / n
            for (i in 0 until n) fill(circleP(ctr(cell * (i + 0.5f), bh / 2, d, d)), hex(0xfff2c0))
            fill(rectP(Rect(0f, bh, sz.width, bh + 2f)), hex(0x7a5410))
        }
        // glints drifting along the frieze (ambient sprites: no per-frame work in the app's tree)
        AmbientLayer(Modifier.fillMaxSize(), fps = 15.0, paused = still) { size ->
            val fs = max(9f, size.width * 0.03f)
            val art = AmbientArt(Size(fs * 1.6f, fs * 1.6f)) { sz ->
                // SF "sparkle" at .bold, point size fs
                drawPath(sparklePath(sz.width / 2, sz.height / 2, fs * 1.22f * 0.5f), hex(0xfff4c4))
            }
            (0 until 3).map { i ->
                fun ph(t: Double): Double = (t * 0.07 + i / 3.0) % 1.0
                AmbientSprite(art, Offset(0f, max(4f, size.height * 0.025f)), tracks = listOf(
                    AmbientTrack("position.x", 1 / 0.07) { t -> size.width * ph(t) },
                    AmbientTrack("opacity", 1 / 0.07) { t -> sin(ph(t) * PI) },
                ))
            }
        }
    }
}

/** Unused-import guard for LudusMotion (Reduce Motion is read through `wingIsLive`). */
@Suppress("unused")
private val motionRef = LudusMotion
