package com.timpsonlyceum.ludus.games.forum

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.sysFont
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// MARK: - Time Guard scenes (TimeGuardScenes.swift · Forum · History)
//
// Each era is a hidden-object picture painted in code: a Roman street, a Roman dining room, the
// Nile under the pyramids, a castle's great hall, a frontier street, a 1950s diner and an Ice-Age
// cave. Every scene lists SLOTS and the round generator puts each thing in a slot that suits it.

enum class TGEra { rome, feast, egypt, castle, west, diner, cave }

/** Where a thing can sit. A ground slot also takes small things; a hand or table slot is `small`. */
enum class TGPlace { small, ground, wall, sky, water }

data class TGSlot(val x: Float, val y: Float, val kind: TGPlace, val hand: Int? = null) {
    val shadow: Boolean get() = kind == TGPlace.ground || (kind == TGPlace.small && hand == null)
}

class TGFolk(val hat: ForumHat, val tunic: Int, val skin: Int, val beard: Boolean)

/** A local standing in the scene (unit position of the figure's centre). */
class TGLocal(val x: Float, val y: Float, val folk: TGFolk, val side: Float)

class TGSceneDef(
    val era: TGEra, val title: String, val `when`: String,
    val things: List<String>, val locals: List<TGLocal>, val slots: List<TGSlot>,
    val top: Int, val bottom: Int,
)

const val tgPersonSize = 96f

/** Where a thing goes; anything not listed is small (table, shelf, hand). */
fun tgPlace(key: String): TGPlace = when (key) {
    "✈️", "🚁", "🚀" -> TGPlace.sky
    "🐊", "🦆", "#reedBoat" -> TGPlace.water
    "🐎", "🐐", "🐄", "🐖", "🐕", "🦬", "🦣", "🐻", "🦌", "🐺", "🚗", "🚲", "🚂", "🛹", "🚦", "🌵", "🪨", "🛞", "🦃" -> TGPlace.ground
    "🛡️", "#scutum", "⚔️", "🏹", "🪓", "🔔", "💡", "#wreath", "#lyre", "#lantern", "🗝️", "🕰️" -> TGPlace.wall
    else -> TGPlace.small
}

fun tgFits(key: String, slot: TGSlot): Boolean {
    val p = tgPlace(key)
    return when (slot.kind) {
        TGPlace.ground -> p == TGPlace.ground || p == TGPlace.small
        TGPlace.small -> p == TGPlace.small
        else -> p == slot.kind
    }
}

private fun hand(i: Int) = TGSlot(0f, 0f, TGPlace.small, i)
private fun sl(x: Float, y: Float, k: TGPlace) = TGSlot(x, y, k)
private val S = TGPlace.small
private val G = TGPlace.ground
private val W = TGPlace.wall
private val K = TGPlace.sky
private val A = TGPlace.water

val tgScenes: List<TGSceneDef> = listOf(
    TGSceneDef(TGEra.rome, "Roman Street", "About 2,000 years ago",
        listOf("#amphora", "#scutum", "⚔️", "🐎", "🌿", "📜", "#oilLamp", "🎲", "🐐", "🐓", "#coin", "#wreath", "🍇", "🍞"),
        listOf(TGLocal(0.56f, 0.70f, TGFolk(ForumHat.laurel, 0xf2ead8, 0xe8b88e, false), 1f),
            TGLocal(0.86f, 0.71f, TGFolk(ForumHat.helmet, 0xa82820, 0xf0c49a, true), -1f)),
        listOf(sl(0.12f, 0.555f, S), sl(0.30f, 0.555f, S), sl(0.69f, 0.36f, W), sl(0.93f, 0.40f, W),
            sl(0.16f, 0.80f, G), sl(0.40f, 0.80f, G), sl(0.70f, 0.81f, G), sl(0.27f, 0.23f, K), hand(0), hand(1)),
        0x7fb6e0, 0xa49a84),
    TGSceneDef(TGEra.feast, "Roman Feast", "About 2,000 years ago",
        listOf("🍇", "🫒", "🍞", "🧀", "🍯", "🐟", "🍎", "🍐", "🥚", "#amphora", "#oilLamp", "🍗", "#lyre", "#wreath"),
        listOf(TGLocal(0.15f, 0.60f, TGFolk(ForumHat.laurel, 0xf2ead8, 0xe8b88e, false), 1f),
            TGLocal(0.85f, 0.60f, TGFolk(ForumHat.hair(0x3a2412), 0x4f7fb0, 0xd9a27a, false), -1f)),
        listOf(sl(0.37f, 0.635f, S), sl(0.50f, 0.615f, S), sl(0.63f, 0.635f, S), sl(0.20f, 0.34f, W), sl(0.80f, 0.34f, W),
            sl(0.16f, 0.80f, G), sl(0.50f, 0.81f, G), sl(0.84f, 0.80f, G), sl(0.50f, 0.30f, K), hand(0), hand(1)),
        0x8e2f25, 0xd9ccb0),
    TGSceneDef(TGEra.egypt, "Pharaoh's Egypt", "Over 3,000 years ago",
        listOf("🐈", "🐊", "🪲", "🌾", "🍞", "🧅", "🐟", "🦆", "🐄", "#egyptJar", "🐍", "#reedBoat", "#ankh", "📜"),
        listOf(TGLocal(0.20f, 0.71f, TGFolk(ForumHat.hair(0x1a1410), 0xf4eedc, 0xb07a4e, false), 1f),
            TGLocal(0.80f, 0.72f, TGFolk(ForumHat.hair(0x1a1410), 0x3f8fb0, 0xa86f44, false), -1f)),
        listOf(sl(0.40f, 0.655f, S), sl(0.58f, 0.655f, S), sl(0.885f, 0.33f, W), sl(0.885f, 0.47f, W),
            sl(0.30f, 0.52f, A), sl(0.60f, 0.53f, A), sl(0.14f, 0.81f, G), sl(0.48f, 0.80f, G), sl(0.86f, 0.81f, G),
            sl(0.20f, 0.23f, K), hand(0), hand(1)),
        0xf2a541, 0xd9b46a),
    TGSceneDef(TGEra.castle, "Knight's Castle", "About 700 years ago",
        listOf("👑", "🛡️", "⚔️", "🐎", "🏹", "🍗", "🍞", "🧀", "🍎", "🕯️", "🪓", "🗝️", "🐕", "🪶", "📜", "🐖"),
        listOf(TGLocal(0.13f, 0.76f, TGFolk(ForumHat.helmet, 0x6b7a8a, 0xf0c49a, true), 1f),
            TGLocal(0.87f, 0.76f, TGFolk(ForumHat.hood, 0x6b5a8a, 0xe8b88e, false), -1f)),
        listOf(sl(0.27f, 0.625f, S), sl(0.50f, 0.625f, S), sl(0.73f, 0.625f, S), sl(0.28f, 0.42f, W), sl(0.72f, 0.42f, W),
            sl(0.37f, 0.81f, G), sl(0.63f, 0.81f, G), sl(0.50f, 0.29f, K), hand(0), hand(1)),
        0x5e5a56, 0x6e665c),
    TGSceneDef(TGEra.west, "Wild West Town", "About 150 years ago",
        listOf("🐎", "🌵", "🦬", "🪕", "🎻", "🚂", "🪓", "🎩", "⛏️", "🥾", "🐄", "🌽", "🥔", "🔔", "#lantern"),
        listOf(TGLocal(0.34f, 0.72f, TGFolk(ForumHat.sunHat, 0x8a4a2a, 0xe8b88e, true), -1f),
            TGLocal(0.66f, 0.73f, TGFolk(ForumHat.hair(0x8a5a2a), 0x4f7fb0, 0xf0c49a, false), 1f)),
        listOf(sl(0.505f, 0.585f, S), sl(0.925f, 0.6f, S), sl(0.25f, 0.37f, W), sl(0.79f, 0.37f, W),
            sl(0.14f, 0.81f, G), sl(0.50f, 0.81f, G), sl(0.86f, 0.81f, G), sl(0.62f, 0.22f, K), hand(0), hand(1)),
        0xe8743b, 0xa25a2e),
    TGSceneDef(TGEra.diner, "1950s Diner", "About 70 years ago",
        listOf("🍔", "🍟", "🥤", "🍦", "🥧", "☕️", "📻", "🚗", "📺", "🍒", "🌭", "🥛", "🍩", "📰", "🕰️"),
        listOf(TGLocal(0.20f, 0.75f, TGFolk(ForumHat.hair(0x2a1a10), 0xe0684f, 0xf0c49a, false), 1f),
            TGLocal(0.66f, 0.75f, TGFolk(ForumHat.hair(0xd9a441), 0x4f9fd0, 0xe8b88e, false), -1f)),
        listOf(sl(0.14f, 0.575f, S), sl(0.40f, 0.575f, S), sl(0.64f, 0.575f, S), sl(0.62f, 0.40f, W), sl(0.82f, 0.40f, W),
            sl(0.42f, 0.81f, G), sl(0.88f, 0.81f, G), sl(0.94f, 0.375f, S), sl(0.25f, 0.31f, K), hand(0), hand(1)),
        0x8fd3c7, 0x2a2a2a),
    TGSceneDef(TGEra.cave, "Ice Age Cave", "Over 12,000 years ago",
        listOf("🦣", "🪨", "🦴", "🐺", "🦌", "🐻", "🍄", "🌰", "🐟", "🪶", "🐚"),
        listOf(TGLocal(0.33f, 0.72f, TGFolk(ForumHat.hair(0x3a2412), 0x9a7a5a, 0xd9a27a, true), -1f),
            TGLocal(0.68f, 0.72f, TGFolk(ForumHat.hair(0x5a3a22), 0x8a6a4a, 0xe0b088, false), 1f)),
        listOf(sl(0.07f, 0.585f, S), sl(0.19f, 0.59f, S), sl(0.31f, 0.60f, S), sl(0.62f, 0.40f, W), sl(0.88f, 0.45f, W),
            sl(0.14f, 0.81f, G), sl(0.86f, 0.81f, G), sl(0.88f, 0.64f, G), sl(0.20f, 0.31f, K), hand(0), hand(1)),
        0x1d120c, 0x3b2516),
)

fun tgScene(e: TGEra): TGSceneDef = tgScenes.first { it.era == e }

/** Scene position of a slot (hand slots follow their local). */
fun tgSlotPoint(s: TGSlot, scene: TGSceneDef, size: Size): Offset {
    val h = s.hand
    if (h != null && h < scene.locals.size) {
        val l = scene.locals[h]
        val k = tgPersonSize / 100
        return Offset(l.x * size.width + l.side * 30 * k, l.y * size.height + 22 * k)
    }
    return Offset(s.x * size.width, s.y * size.height)
}

// MARK: Painted scenes

@Composable
fun TGScenePainting(era: TGEra, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    // A SwiftUI Canvas clips to its frame: the cave's rock-texture ovals near the bottom spilled
    // past the scene (a dark arc over the bottom edge) on Android until the canvas clipped too.
    PtCanvas(modifier.clipToBounds()) { sz ->
        val p = TGPainter(this, sz.width, sz.height, measurer)
        when (era) {
            TGEra.rome -> p.rome()
            TGEra.feast -> p.feast()
            TGEra.egypt -> p.egypt()
            TGEra.castle -> p.castle()
            TGEra.west -> p.west()
            TGEra.diner -> p.diner()
            TGEra.cave -> p.cave()
        }
    }
}

/** Little drawing helpers in unit coordinates (points). */
private class TGPainter(val ds: DrawScope, val w: Float, val h: Float, val measurer: TextMeasurer) {
    fun r(x: Float, y: Float, rw: Float, rh: Float) = Rect(x * w, y * h, (x + rw) * w, (y + rh) * h)
    fun pt(x: Float, y: Float) = Offset(x * w, y * h)
    fun c(hex: Int, o: Float = 1f) = colorHex(hex).opacity(o)

    fun rect(x: Float, y: Float, rw: Float, rh: Float, hex: Int, o: Float = 1f, corner: Float = 0f) {
        val rr = r(x, y, rw, rh)
        if (corner > 0) ds.drawRoundRect(c(hex, o), rr.topLeft, rr.size, CornerRadius(corner))
        else ds.drawRect(c(hex, o), rr.topLeft, rr.size)
    }
    fun vgrad(x: Float, y: Float, rw: Float, rh: Float, a: Int, b: Int) {
        val rr = r(x, y, rw, rh)
        ds.drawRect(Brush.verticalGradient(listOf(colorHex(a), colorHex(b)), rr.top, rr.bottom), rr.topLeft, rr.size)
    }
    fun oval(x: Float, y: Float, rw: Float, rh: Float, hex: Int, o: Float = 1f) {
        val rr = r(x, y, rw, rh)
        ds.drawOval(c(hex, o), rr.topLeft, rr.size)
    }
    fun poly(pts: List<Pair<Float, Float>>, hex: Int, o: Float = 1f) {
        val p = Path().apply {
            moveTo(pts[0].first * w, pts[0].second * h)
            for (q in pts.drop(1)) lineTo(q.first * w, q.second * h)
            close()
        }
        ds.drawPath(p, c(hex, o))
    }
    fun line(a: Pair<Float, Float>, b: Pair<Float, Float>, hex: Int, lw: Float, o: Float = 1f) {
        ds.drawLine(c(hex, o), pt(a.first, a.second), pt(b.first, b.second), lw, StrokeCap.Round)
    }
    fun strokeRect(rr: Rect, hex: Int, lw: Float, o: Float = 1f, corner: Float = 0f) {
        ds.drawRoundRect(c(hex, o), rr.topLeft, rr.size, CornerRadius(corner), style = Stroke(lw))
    }
    fun glow(x: Float, y: Float, radius: Float, hex: Int, o: Float) {
        val center = pt(x, y)
        val rad = radius * w
        ds.drawCircle(Brush.radialGradient(listOf(colorHex(hex).opacity(o), Color.Transparent), center, rad), rad, center)
    }
    fun text(s: String, style: androidx.compose.ui.text.TextStyle, at: Offset) = ds.drawTextPt(measurer, s, style, at)

    // Roman street — a thermopolium (street-food bar) on the left, a house on the right.
    fun rome() {
        vgrad(0f, 0f, 1f, 0.68f, 0x7fb6e0, 0xf3d9a8)
        oval(0.70f, 0.02f, 0.2f, 0.09f, 0xffffff, 0.5f)
        oval(0.30f, 0.40f, 0.6f, 0.12f, 0x9cbf7a)
        poly(listOf(0.42f to 0.26f, 0.64f to 0.26f, 0.53f to 0.215f), 0xefe4cc, 0.85f)
        for (i in 0 until 5) rect(0.435f + i * 0.044f, 0.265f, 0.016f, 0.13f, 0xf4ecda, 0.85f)
        rect(0.42f, 0.39f, 0.22f, 0.02f, 0xe2d4b6, 0.85f)
        rect(0f, 0.30f, 0.47f, 0.38f, 0xd89a5a)
        rect(0f, 0.285f, 0.49f, 0.03f, 0xa8452e)
        for (i in 0 until 9) oval(i * 0.055f, 0.275f, 0.05f, 0.03f, 0xb85238)
        rect(0.06f, 0.33f, 0.08f, 0.06f, 0x5a3a22); rect(0.30f, 0.33f, 0.08f, 0.06f, 0x5a3a22)
        rect(0.02f, 0.44f, 0.43f, 0.24f, 0x4a2c18)
        for (i in 0 until 8) rect(0.02f + i * 0.054f, 0.41f, 0.054f, 0.04f, if (i % 2 == 0) 0xc0392b else 0xf3e3c0)
        poly(listOf(0.02f to 0.45f, 0.45f to 0.45f, 0.47f to 0.47f, 0.0f to 0.47f), 0x8a2a1a, 0.6f)
        for (i in 0 until 3) oval(0.06f + i * 0.12f, 0.47f, 0.06f, 0.03f, 0xc07040)
        rect(0.0f, 0.575f, 0.46f, 0.022f, 0xefe8da)
        rect(0.0f, 0.597f, 0.44f, 0.09f, 0xb5493a)
        for (i in 0 until 3) rect(0.03f + i * 0.14f, 0.61f, 0.1f, 0.055f, 0xe8b04a, 0.55f, corner = 3f)
        rect(0.58f, 0.27f, 0.42f, 0.41f, 0xe8c9a0)
        rect(0.58f, 0.60f, 0.42f, 0.08f, 0xa83a2a)
        rect(0.58f, 0.255f, 0.42f, 0.025f, 0xa8452e)
        rect(0.755f, 0.46f, 0.1f, 0.22f, 0x4a2c18, corner = 4f)
        oval(0.755f, 0.43f, 0.1f, 0.07f, 0x4a2c18)
        rect(0.6f, 0.29f, 0.18f, 0.03f, 0x8a2a1a, 0.8f, corner = 2f)
        rect(0f, 0.68f, 1f, 0.32f, 0xa49a84)
        rect(0f, 0.675f, 1f, 0.02f, 0xd8cfba)
        for (row in 0 until 4) for (col in 0 until 6) {
            val x = col * 0.18f + (if (row % 2 == 0) 0f else 0.09f) - 0.04f
            val y = 0.71f + row * 0.075f
            poly(listOf(x to y, (x + 0.15f) to (y + 0.005f), (x + 0.16f) to (y + 0.06f), (x + 0.01f) to (y + 0.065f)), if (row % 3 == 0) 0xb8ae98 else 0xaea48e)
        }
        for (i in 0 until 3) oval(0.52f + i * 0.09f, 0.76f, 0.07f, 0.035f, 0xd8cfba)
    }

    // Roman feast — a dining room: red walls, yellow panels, a doorway to the garden.
    fun feast() {
        rect(0f, 0f, 1f, 0.62f, 0x9a3324)
        rect(0.40f, 0.17f, 0.2f, 0.39f, 0x7fb6e0)
        oval(0.40f, 0.42f, 0.2f, 0.16f, 0x5f8f3e)
        rect(0.385f, 0.16f, 0.23f, 0.02f, 0xe8b04a); rect(0.385f, 0.16f, 0.015f, 0.4f, 0xe8b04a); rect(0.6f, 0.16f, 0.015f, 0.4f, 0xe8b04a)
        for (x in listOf(0.06f, 0.70f)) {
            rect(x, 0.22f, 0.24f, 0.24f, 0x6e2219, 0.6f)
            strokeRect(r(x, 0.22f, 0.24f, 0.24f), 0xe8b04a, 3f, 0.8f)
            val g = Path().apply { moveTo(x * w, 0.22f * h); quadraticTo((x + 0.12f) * w, 0.29f * h, (x + 0.24f) * w, 0.22f * h) }
            ds.drawPath(g, c(0x5f9e3a), style = Stroke(6f, cap = StrokeCap.Round))
        }
        rect(0f, 0.52f, 1f, 0.1f, 0x231410)
        rect(0f, 0.515f, 1f, 0.008f, 0xe8b04a)
        rect(0f, 0.62f, 1f, 0.38f, 0xd9ccb0)
        strokeRect(r(0.04f, 0.70f, 0.92f, 0.26f), 0x2a1a10, 4f, 0.7f)
        for (i in 0 until 12) rect(0.06f + i * 0.075f, 0.72f, 0.02f, 0.02f, 0x2a1a10, 0.6f)
        for (x in listOf(0.0f, 0.70f)) {
            rect(x, 0.60f, 0.30f, 0.07f, 0x6a3a1e, corner = 6f)
            rect(x + 0.01f, 0.585f, 0.28f, 0.035f, 0xc98a2a, corner = 8f)
            oval(x + (if (x == 0f) 0.01f else 0.19f), 0.57f, 0.10f, 0.03f, 0x4f7fb0)
        }
        oval(0.28f, 0.635f, 0.44f, 0.05f, 0x4a2a14)
        oval(0.28f, 0.625f, 0.44f, 0.05f, 0x8a5a30)
        rect(0.48f, 0.66f, 0.04f, 0.08f, 0x4a2a14)
        oval(0.42f, 0.73f, 0.16f, 0.02f, 0x000000, 0.2f)
    }

    // Egypt — the Nile, pyramids beyond, a temple wall with painted glyphs, an offering table.
    fun egypt() {
        vgrad(0f, 0f, 1f, 0.5f, 0xf2a541, 0xfbe3a0)
        oval(0.70f, 0.08f, 0.14f, 0.065f, 0xfff3c4)
        poly(listOf(0.04f to 0.47f, 0.24f to 0.26f, 0.44f to 0.47f), 0xd9a95b)
        poly(listOf(0.24f to 0.26f, 0.44f to 0.47f, 0.30f to 0.47f), 0xb98a44)
        poly(listOf(0.40f to 0.47f, 0.53f to 0.33f, 0.66f to 0.47f), 0xcf9d50)
        for ((x, s) in listOf(0.06f to 1.0f, 0.64f to 0.8f)) {
            line(x to 0.48f, (x + 0.02f) to (0.48f - 0.14f * s), 0x7a5a2a, 5f)
            var a = -2.6
            while (a <= -0.5 + 1e-9) {
                line((x + 0.02f) to (0.48f - 0.14f * s),
                    (x + 0.02f + 0.08f * s * cos(a).toFloat()) to (0.48f - 0.14f * s + 0.05f * s * sin(a).toFloat() + 0.03f), 0x3f7a2a, 5f)
                a += 0.52
            }
        }
        rect(0f, 0.47f, 1f, 0.11f, 0x3f8fb0)
        for (i in 0 until 6) rect(i * 0.18f, 0.50f + (i % 2) * 0.03f, 0.1f, 0.005f, 0xbfe4f2, 0.7f)
        for (x in listOf(0.02f, 0.12f, 0.82f, 0.9f)) {
            for (k in 0 until 3) line((x + k * 0.015f) to 0.59f, (x + k * 0.02f - 0.01f) to 0.50f, 0x5f8f3e, 3f)
            oval(x - 0.01f, 0.485f, 0.03f, 0.02f, 0x7bbf4a)
        }
        vgrad(0f, 0.58f, 1f, 0.42f, 0xe6c27a, 0xc9a157)
        rect(0.78f, 0.22f, 0.22f, 0.42f, 0xe8d2a0)
        rect(0.775f, 0.21f, 0.23f, 0.025f, 0x3f8fb0)
        for (row in 0 until 5) {
            val y = 0.27f + row * 0.07f
            rect(0.79f, y + 0.05f, 0.2f, 0.004f, 0x8a6a3a, 0.6f)
            for (k in 0 until 4) {
                val x = 0.80f + k * 0.05f
                when ((row + k) % 4) {
                    0 -> oval(x, y + 0.01f, 0.025f, 0.02f, 0x3f8fb0, 0.7f)
                    1 -> rect(x, y + 0.012f, 0.012f, 0.03f, 0xb5493a, 0.7f)
                    2 -> poly(listOf(x to (y + 0.04f), (x + 0.025f) to (y + 0.04f), (x + 0.012f) to (y + 0.012f)), 0x3f7a2a, 0.7f)
                    else -> line(x to (y + 0.03f), (x + 0.025f) to (y + 0.02f), 0x2a1a10, 2f, 0.6f)
                }
            }
        }
        rect(0.32f, 0.675f, 0.34f, 0.018f, 0x8a5a30)
        rect(0.34f, 0.69f, 0.02f, 0.06f, 0x6a3a1e); rect(0.62f, 0.69f, 0.02f, 0.06f, 0x6a3a1e)
        oval(0.33f, 0.745f, 0.33f, 0.015f, 0x000000, 0.15f)
    }

    // Castle — the great hall: stone walls, banners, torches, a window, the long table.
    fun castle() {
        rect(0f, 0f, 1f, 0.66f, 0x8d8a86)
        for (row in 0 until 13) {
            val y = row * 0.05f
            line(0f to y, 1f to y, 0x6e6a66, 1.5f, 0.8f)
            for (col in 0 until 7) {
                val x = col * 0.16f + (if (row % 2 == 0) 0.08f else 0f)
                line(x to y, x to (y + 0.05f), 0x6e6a66, 1.5f, 0.8f)
            }
        }
        rect(0.43f, 0.20f, 0.14f, 0.22f, 0x9fc7e8)
        oval(0.43f, 0.15f, 0.14f, 0.11f, 0x9fc7e8)
        line(0.5f to 0.15f, 0.5f to 0.42f, 0x4a4642, 3f)
        line(0.43f to 0.30f, 0.57f to 0.30f, 0x4a4642, 3f)
        strokeRect(r(0.43f, 0.20f, 0.14f, 0.22f), 0x4a4642, 4f)
        for ((x, col) in listOf(0.06f to 0xb3261e, 0.84f to 0x2a4a8a)) {
            rect(x - 0.01f, 0.17f, 0.12f, 0.012f, 0x5a3a1a)
            poly(listOf(x to 0.18f, (x + 0.10f) to 0.18f, (x + 0.10f) to 0.40f, (x + 0.05f) to 0.36f, x to 0.40f), col)
            oval(x + 0.025f, 0.24f, 0.05f, 0.05f, 0xe8b04a)
        }
        for (x in listOf(0.30f, 0.70f)) {
            glow(x, 0.26f, 0.12f, 0xffb060, 0.45f)
            rect(x - 0.01f, 0.27f, 0.02f, 0.06f, 0x3a2a1a)
            poly(listOf((x - 0.02f) to 0.27f, (x + 0.02f) to 0.27f, x to 0.22f), 0xf08a2a)
            poly(listOf((x - 0.01f) to 0.27f, (x + 0.01f) to 0.27f, x to 0.24f), 0xffe08a)
        }
        rect(0f, 0.66f, 1f, 0.34f, 0x6e665c)
        for (i in 0 until 5) line(0f to (0.70f + i * 0.07f), 1f to (0.70f + i * 0.07f), 0x5a524a, 1.5f)
        for (i in 0 until 10) line((i * 0.11f + 0.03f) to 0.82f, (i * 0.11f + 0.07f) to 0.80f, 0xc9b26a, 2f, 0.6f)
        rect(0.06f, 0.645f, 0.88f, 0.03f, 0x7a4a26)
        rect(0.06f, 0.675f, 0.88f, 0.02f, 0x5a3418)
        rect(0.10f, 0.69f, 0.025f, 0.08f, 0x5a3418); rect(0.875f, 0.69f, 0.025f, 0.08f, 0x5a3418)
        rect(0.16f, 0.74f, 0.68f, 0.018f, 0x6a3e1e)
    }

    // Wild West — a saloon, a general store, a boardwalk, mesas at sunset.
    fun west() {
        vgrad(0f, 0f, 1f, 0.56f, 0xe8743b, 0xf6c177)
        oval(0.30f, 0.38f, 0.2f, 0.1f, 0xffe08a, 0.9f)
        poly(listOf(0.0f to 0.52f, 0.08f to 0.40f, 0.26f to 0.40f, 0.34f to 0.52f), 0xb4572c)
        poly(listOf(0.56f to 0.52f, 0.62f to 0.43f, 0.78f to 0.43f, 0.86f to 0.52f), 0xa64f28)
        rect(0f, 0.26f, 0.46f, 0.38f, 0xa0612e)
        for (i in 0 until 9) line((i * 0.05f + 0.02f) to 0.26f, (i * 0.05f + 0.02f) to 0.64f, 0x7a4420, 1.2f)
        rect(0.06f, 0.28f, 0.34f, 0.05f, 0xf3e3c0, corner = 3f)
        text("SALOON", luSerif(w * 0.05f, FontWeight.Black).copy(color = colorHex(0x6a2a14)), pt(0.23f, 0.305f))
        rect(0.17f, 0.48f, 0.12f, 0.13f, 0x4a2410)
        rect(0.175f, 0.50f, 0.05f, 0.07f, 0xc98a4a); rect(0.235f, 0.50f, 0.05f, 0.07f, 0xc98a4a)
        rect(0f, 0.40f, 0.47f, 0.02f, 0x6a3a1e)
        rect(0.03f, 0.42f, 0.015f, 0.2f, 0x6a3a1e); rect(0.43f, 0.42f, 0.015f, 0.2f, 0x6a3a1e)
        rect(0.58f, 0.30f, 0.42f, 0.34f, 0xc98a4a)
        rect(0.62f, 0.32f, 0.34f, 0.04f, 0x6a3a1e, corner = 2f)
        text("STORE", luSerif(w * 0.04f, FontWeight.Black).copy(color = colorHex(0xf3e3c0)), pt(0.79f, 0.34f))
        rect(0.63f, 0.43f, 0.13f, 0.11f, 0x8fc0d8); strokeRect(r(0.63f, 0.43f, 0.13f, 0.11f), 0x6a3a1e, 3f)
        rect(0.83f, 0.45f, 0.09f, 0.17f, 0x5a2e14)
        rect(0f, 0.62f, 1f, 0.04f, 0x8a5a30)
        for (i in 0 until 20) line((i * 0.05f) to 0.62f, (i * 0.05f) to 0.66f, 0x6a3a1e, 1f)
        rect(0.47f, 0.60f, 0.07f, 0.06f, 0x7a4420, corner = 6f)
        line(0.47f to 0.615f, 0.54f to 0.615f, 0x3a2a1a, 2f); line(0.47f to 0.645f, 0.54f to 0.645f, 0x3a2a1a, 2f)
        rect(0.89f, 0.615f, 0.08f, 0.05f, 0xb88a4a)
        vgrad(0f, 0.66f, 1f, 0.34f, 0xc8743f, 0xa25a2e)
        for (i in 0 until 7) oval(i * 0.15f + 0.03f, 0.76f + (i % 3) * 0.06f, 0.06f, 0.012f, 0x8a4a22, 0.5f)
        rect(0.02f, 0.70f, 0.18f, 0.012f, 0x6a3a1e); rect(0.03f, 0.70f, 0.012f, 0.05f, 0x6a3a1e); rect(0.18f, 0.70f, 0.012f, 0.05f, 0x6a3a1e)
    }

    // 1950s diner — mint walls, chrome, a red counter with stools, checkerboard floor, jukebox.
    fun diner() {
        rect(0f, 0f, 1f, 0.62f, 0x8fd3c7)
        rect(0f, 0.16f, 1f, 0.012f, 0xd8dde3)
        rect(0.04f, 0.21f, 0.42f, 0.22f, 0xbfe0f2)
        oval(0.06f, 0.37f, 0.2f, 0.08f, 0x9cbf7a)
        strokeRect(r(0.04f, 0.21f, 0.42f, 0.22f), 0xd8dde3, 6f, corner = 8f)
        line(0.25f to 0.21f, 0.25f to 0.43f, 0xd8dde3, 4f)
        rect(0.54f, 0.20f, 0.42f, 0.13f, 0x2a2a2a, corner = 6f)
        text("MENU", luFont(w * 0.04f).copy(color = colorHex(0xffe08a)), pt(0.75f, 0.225f))
        for (i in 0 until 3) {
            rect(0.57f, 0.25f + i * 0.025f, 0.24f, 0.008f, 0xf6ecd4, 0.8f); rect(0.86f, 0.25f + i * 0.025f, 0.07f, 0.008f, 0xf6ecd4, 0.8f)
        }
        text("DINER", luFont(w * 0.08f, Heavy).copy(color = colorHex(0xff5a8a)), pt(0.25f, 0.12f))
        glow(0.25f, 0.12f, 0.16f, 0xff5a8a, 0.25f)
        rect(0.88f, 0.44f, 0.12f, 0.2f, 0xc0392b, corner = 10f)
        oval(0.885f, 0.40f, 0.11f, 0.09f, 0xf0a030)
        rect(0.9f, 0.48f, 0.08f, 0.06f, 0xffe08a, 0.8f, corner = 4f)
        rect(0f, 0.59f, 0.86f, 0.02f, 0xe8eef2)
        rect(0f, 0.61f, 0.86f, 0.06f, 0xc0392b)
        rect(0f, 0.655f, 0.86f, 0.008f, 0xe8eef2)
        rect(0f, 0.67f, 1f, 0.33f, 0xf4f4f0)
        for (row in 0 until 8) for (col in 0 until 10) {
            if ((row + col) % 2 == 0) rect(col * 0.1f, 0.67f + row * 0.042f, 0.1f, 0.042f, 0x2a2a2a)
        }
        for (x in listOf(0.08f, 0.30f, 0.52f, 0.74f)) {
            rect(x - 0.006f, 0.69f, 0.012f, 0.07f, 0xd8dde3)
            oval(x - 0.05f, 0.675f, 0.1f, 0.03f, 0xe04a3a)
            oval(x - 0.04f, 0.755f, 0.08f, 0.015f, 0xb8bec4)
        }
    }

    // Ice-Age cave — rock walls, a mouth onto snowy hills, paintings, the fire.
    fun cave() {
        rect(0f, 0f, 1f, 1f, 0x3a2618)
        for (i in 0 until 16) {
            val x = ((i * 37) % 100) / 100f
            val y = ((i * 53) % 100) / 100f
            oval(x, y, 0.16f, 0.07f, if (i % 2 == 0) 0x4a3222 else 0x2e1e12, 0.5f)
        }
        val mouth = Path().apply {
            moveTo(0f, 0.50f * h)
            cubicTo(0.02f * w, 0.14f * h, 0.40f * w, 0.12f * h, 0.44f * w, 0.48f * h)
            lineTo(0f, 0.50f * h)
            close()
        }
        ds.clipPath(mouth) {
            drawPath(mouth, Brush.verticalGradient(listOf(colorHex(0x4a5a8a), colorHex(0xd9b0a0)), 0.18f * h, 0.48f * h))
            val e1 = r(-0.1f, 0.40f, 0.4f, 0.14f); drawOval(colorHex(0xeef2f6), e1.topLeft, e1.size)
            val e2 = r(0.16f, 0.42f, 0.34f, 0.12f); drawOval(colorHex(0xdfe6ee), e2.topLeft, e2.size)
            val e3 = r(0.30f, 0.22f, 0.05f, 0.025f); drawOval(colorHex(0xfff3c4).opacity(0.8f), e3.topLeft, e3.size)
        }
        ds.drawPath(mouth, c(0x1d120c), style = Stroke(6f))
        text("🦬", sysFont(w * 0.10f), pt(0.66f, 0.26f))
        text("🦌", sysFont(w * 0.07f), pt(0.86f, 0.30f))
        rect(0.55f, 0.18f, 0.45f, 0.2f, 0x3a2618, 0.55f)
        for (k in 0 until 5) oval(0.58f + k * 0.07f, 0.36f, 0.025f, 0.03f, 0xb5493a, 0.5f)
        poly(listOf(0f to 0.6f, 0.38f to 0.62f, 0.36f to 0.66f, 0f to 0.66f), 0x5a3a24)
        poly(listOf(0.8f to 0.66f, 1f to 0.64f, 1f to 0.70f, 0.8f to 0.70f), 0x5a3a24)
        vgrad(0f, 0.66f, 1f, 0.34f, 0x5a3a24, 0x3b2516)
        glow(0.5f, 0.74f, 0.55f, 0xf08a3a, 0.45f)
        for (k in 0 until 5) line((0.42f + k * 0.04f) to 0.80f, 0.5f to 0.77f, 0x4a2a14, 5f)
        poly(listOf(0.44f to 0.79f, 0.56f to 0.79f, 0.5f to 0.67f), 0xf08a2a)
        poly(listOf(0.465f to 0.79f, 0.535f to 0.79f, 0.5f to 0.71f), 0xffd060)
        for (k in 0 until 7) oval(0.40f + k * 0.03f, 0.795f, 0.03f, 0.02f, 0x6a6a6a)
    }
}

// MARK: Drawn things (where an emoji would look wrong for the time)

@Composable
fun TGDrawnThing(key: String, size: Float, modifier: Modifier = Modifier) {
    PtCanvas(modifier.size(size.dp)) { sz -> drawTGThing(key, min(sz.width, sz.height)) }
}

fun DrawScope.drawTGThing(key: String, s: Float) {
    fun P(x: Float, y: Float) = Offset(x * s, y * s)
    fun fill(p: Path, hex: Int, o: Float = 1f) = drawPath(p, colorHex(hex).opacity(o))
    fun stroke(p: Path, hex: Int, lw: Float) = drawPath(p, colorHex(hex), style = Stroke(lw * s / 50, cap = StrokeCap.Round, join = StrokeJoin.Round))
    fun oval(x: Float, y: Float, w: Float, h: Float) = Path().apply { addOval(Rect(x * s, y * s, (x + w) * s, (y + h) * s)) }
    fun rectP(x: Float, y: Float, w: Float, h: Float) = Path().apply { addRect(Rect(x * s, y * s, (x + w) * s, (y + h) * s)) }
    fun seg(a: Offset, b: Offset) = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y) }
    when (key) {
        "#amphora" -> {
            val b = Path().apply {
                moveTo(P(0.42f, 0.18f).x, P(0.42f, 0.18f).y); lineTo(0.58f * s, 0.18f * s)
                cubicTo(0.86f * s, 0.34f * s, 0.70f * s, 0.76f * s, 0.52f * s, 0.92f * s)
                lineTo(0.48f * s, 0.92f * s)
                cubicTo(0.30f * s, 0.76f * s, 0.14f * s, 0.34f * s, 0.42f * s, 0.18f * s)
            }
            fill(b, 0xc0703a)
            fill(oval(0.36f, 0.30f, 0.12f, 0.42f), 0xe09a5a, 0.5f)
            fill(rectP(0.42f, 0.06f, 0.16f, 0.14f), 0xb0602e)
            fill(rectP(0.39f, 0.04f, 0.22f, 0.05f), 0x9a5228)
            val h1 = Path().apply { moveTo(0.42f * s, 0.10f * s); cubicTo(0.26f * s, 0.10f * s, 0.26f * s, 0.28f * s, 0.38f * s, 0.30f * s) }
            val h2 = Path().apply { moveTo(0.58f * s, 0.10f * s); cubicTo(0.74f * s, 0.10f * s, 0.74f * s, 0.28f * s, 0.62f * s, 0.30f * s) }
            stroke(h1, 0x9a5228, 4f); stroke(h2, 0x9a5228, 4f)
        }
        "#egyptJar" -> {
            fill(oval(0.18f, 0.28f, 0.64f, 0.62f), 0xd9a46a)
            fill(rectP(0.36f, 0.12f, 0.28f, 0.2f), 0xc98f58)
            fill(rectP(0.32f, 0.10f, 0.36f, 0.05f), 0xb07a46)
            fill(rectP(0.2f, 0.48f, 0.6f, 0.06f), 0x2f7fb0)
            for (k in 0 until 5) {
                val x = 0.26f + k * 0.12f
                fill(Path().apply { moveTo(x * s, 0.54f * s); lineTo((x + 0.04f) * s, 0.66f * s); lineTo((x + 0.08f) * s, 0.54f * s); close() }, 0x2f7fb0)
            }
            fill(rectP(0.24f, 0.40f, 0.52f, 0.025f), 0x1a1a1a, 0.7f)
        }
        "#reedBoat" -> {
            val hull = Path().apply {
                moveTo(0.02f * s, 0.48f * s); quadraticTo(0.5f * s, 0.98f * s, 0.98f * s, 0.48f * s)
                quadraticTo(0.5f * s, 0.72f * s, 0.02f * s, 0.48f * s); close()
            }
            fill(hull, 0xc9a84a)
            for (k in 1 until 8) {
                val x = k * 0.12f
                stroke(seg(P(x, 0.62f + abs(x - 0.5f) * -0.2f), P(x + 0.02f, 0.74f - abs(x - 0.5f) * 0.24f)), 0x8a6a2a, 2f)
            }
            stroke(seg(P(0.5f, 0.70f), P(0.5f, 0.06f)), 0x6a4a22, 3f)
            fill(Path().apply { moveTo(0.36f * s, 0.10f * s); lineTo(0.64f * s, 0.10f * s); lineTo(0.62f * s, 0.56f * s); lineTo(0.38f * s, 0.56f * s); close() }, 0xf3ead2)
            stroke(seg(P(0.34f, 0.10f), P(0.66f, 0.10f)), 0x6a4a22, 3f)
        }
        "#scutum" -> {
            val shield = Path().apply { addRoundRect(RoundRect(Rect(0.22f * s, 0.04f * s, 0.78f * s, 0.96f * s), CornerRadius(0.1f * s))) }
            fill(shield, 0xb3261e)
            fill(Path().apply { addRoundRect(RoundRect(Rect(0.22f * s, 0.04f * s, 0.40f * s, 0.96f * s), CornerRadius(0.1f * s))) }, 0x8a1a14, 0.6f)
            stroke(shield, 0xe8b04a, 3f)
            fill(oval(0.39f, 0.39f, 0.22f, 0.22f), 0xe8b04a)
            for (dy in listOf(-1f, 1f)) {
                val bolt = Path().apply {
                    moveTo(0.5f * s, (0.5f + dy * 0.12f) * s); lineTo(0.44f * s, (0.5f + dy * 0.24f) * s)
                    lineTo(0.56f * s, (0.5f + dy * 0.3f) * s); lineTo(0.48f * s, (0.5f + dy * 0.42f) * s)
                }
                stroke(bolt, 0xe8b04a, 3f)
            }
        }
        "#oilLamp" -> {
            fill(oval(0.66f, 0.06f, 0.14f, 0.34f), 0xffb030, 0.9f)
            fill(oval(0.69f, 0.18f, 0.08f, 0.2f), 0xffe08a)
            val body = Path().apply {
                moveTo(0.14f * s, 0.62f * s); quadraticTo(0.36f * s, 0.30f * s, 0.62f * s, 0.52f * s)
                lineTo(0.80f * s, 0.46f * s); lineTo(0.80f * s, 0.58f * s)
                quadraticTo(0.42f * s, 0.90f * s, 0.14f * s, 0.62f * s); close()
            }
            fill(body, 0xb5643a)
            fill(oval(0.30f, 0.48f, 0.18f, 0.08f), 0x5a2a14)
            val c = P(0.13f, 0.56f)
            val rr = 0.09f * s
            stroke(Path().apply { arcTo(Rect(c.x - rr, c.y - rr, c.x + rr, c.y + rr), 100f, 160f, true) }, 0x8a4a26, 4f)
        }
        "#coin" -> {
            fill(oval(0.08f, 0.08f, 0.84f, 0.84f), 0xd9a42a)
            stroke(oval(0.16f, 0.16f, 0.68f, 0.68f), 0xa87a1a, 2f)
            fill(oval(0.36f, 0.26f, 0.3f, 0.34f), 0xb88a1e)
            fill(oval(0.30f, 0.52f, 0.42f, 0.22f), 0xb88a1e)
            for (k in 0 until 5) fill(oval(0.36f + k * 0.06f, 0.22f + (k % 2) * 0.02f, 0.06f, 0.06f), 0x8a6a14)
        }
        "#wreath" -> {
            for (k in 0 until 14) {
                val a = k / 14.0 * 2 * PI
                val cx = 0.5f + 0.34f * cos(a).toFloat()
                val cy = 0.5f + 0.34f * sin(a).toFloat()
                val leaf = Path().apply { addOval(Rect(-0.06f * s, -0.12f * s, 0.06f * s, 0.12f * s)) }
                leaf.transform(Matrix().apply { translate(cx * s, cy * s); rotateZ(((a + PI / 4) * 180 / PI).toFloat()) })
                fill(leaf, if (k % 2 == 0) 0x5f9e3a else 0x7bbf4a)
            }
            fill(oval(0.44f, 0.80f, 0.12f, 0.12f), 0xb3261e)
        }
        "#lyre" -> {
            val arms = Path().apply {
                moveTo(0.24f * s, 0.10f * s); quadraticTo(0.04f * s, 0.6f * s, 0.34f * s, 0.86f * s)
                moveTo(0.76f * s, 0.10f * s); quadraticTo(0.96f * s, 0.6f * s, 0.66f * s, 0.86f * s)
            }
            stroke(arms, 0xe8b04a, 6f)
            fill(Path().apply { addRoundRect(RoundRect(Rect(0.28f * s, 0.76f * s, 0.72f * s, 0.94f * s), CornerRadius(0.06f * s))) }, 0xd9a42a)
            stroke(seg(P(0.18f, 0.16f), P(0.82f, 0.16f)), 0x6a3e1a, 4f)
            for (k in 0 until 5) { val x = 0.36f + k * 0.07f; stroke(seg(P(x, 0.16f), P(x, 0.78f)), 0xf3e3c0, 1.4f) }
        }
        "#ankh" -> {
            stroke(oval(0.32f, 0.04f, 0.36f, 0.36f), 0x1f7fa0, 8f)
            stroke(seg(P(0.5f, 0.40f), P(0.5f, 0.96f)), 0x1f7fa0, 9f)
            stroke(seg(P(0.18f, 0.48f), P(0.82f, 0.48f)), 0x1f7fa0, 9f)
        }
        "#lantern" -> {
            val c = P(0.5f, 0.2f)
            val rr = 0.16f * s
            stroke(Path().apply { arcTo(Rect(c.x - rr, c.y - rr, c.x + rr, c.y + rr), 180f, 180f, true) }, 0x3a3a3a, 3f)
            fill(rectP(0.3f, 0.22f, 0.4f, 0.06f), 0x4a4a4a)
            fill(oval(0.3f, 0.28f, 0.4f, 0.5f), 0xffe7a0, 0.85f)
            fill(oval(0.44f, 0.42f, 0.12f, 0.2f), 0xf0a030)
            stroke(oval(0.3f, 0.28f, 0.4f, 0.5f), 0x4a4a4a, 3f)
            fill(rectP(0.28f, 0.76f, 0.44f, 0.1f), 0x4a4a4a)
        }
        else -> {}
    }
}
