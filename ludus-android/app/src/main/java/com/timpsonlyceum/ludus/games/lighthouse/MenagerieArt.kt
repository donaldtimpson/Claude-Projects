package com.timpsonlyceum.ludus.games.lighthouse

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.sysFont
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// MARK: - The Escaped Menagerie — animal pictures  (MenagerieArt.swift)
//
// Most animals are emoji. A few emoji are recoloured where that really makes the animal (a grey 🐆 is
// a snow leopard, a white 🦊 an Arctic fox, a black 🦢 a black swan). Animals with no emoji are drawn
// here in code (kiwi, lemur, platypus…), on a 100 × 100 board facing right.

/** An animal's picture, `size` points square. */
@Composable
internal fun EMAnimalPic(look: EMLook, size: Float, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    PtCanvas(modifier.size(size.dp)) { sz -> drawEMPic(look, Offset(sz.width / 2, sz.height / 2), size, measurer) }
}

/** Draws an animal's picture centred at `c`, `size` points square (points scope). */
internal fun DrawScope.drawEMPic(look: EMLook, c: Offset, size: Float, measurer: TextMeasurer, alpha: Float = 1f) {
    when (look) {
        is EMLook.Emoji -> drawTextPt(measurer, look.e, sysFont(size * 0.86f), c, alpha = alpha)
        is EMLook.Tint -> {
            val f = ColorFilter.colorMatrix(emTint(look.how))
            drawIntoCanvas { cv ->
                cv.saveLayer(Rect(c.x - size, c.y - size, c.x + size, c.y + size), Paint().apply { colorFilter = f; this.alpha = alpha })
                drawTextPt(measurer, look.e, sysFont(size * 0.86f), c)
                cv.restore()
            }
        }
        is EMLook.Drawn -> translate(c.x - size / 2, c.y - size / 2) {
            scale(size / 100, size / 100, Offset.Zero) {
                if (alpha >= 0.999f) EMCritters.draw(look.k, this)
                else drawIntoCanvas { cv ->
                    cv.saveLayer(Rect(0f, 0f, 100f, 100f), Paint().apply { this.alpha = alpha })
                    EMCritters.draw(look.k, this)
                    cv.restore()
                }
            }
        }
    }
}

// The SwiftUI colour effects, as 4 × 5 matrices on 0…1 colours (offsets scaled to 0…255 at the end).
private class CM(val m: FloatArray) {
    /** this after o (apply `o` first, then this). */
    fun after(o: CM): CM {
        val r = FloatArray(20)
        for (i in 0 until 4) {
            for (j in 0 until 4) {
                var s = 0f
                for (k in 0 until 4) s += m[i * 5 + k] * o.m[k * 5 + j]
                r[i * 5 + j] = s
            }
            var t = m[i * 5 + 4]
            for (k in 0 until 4) t += m[i * 5 + k] * o.m[k * 5 + 4]
            r[i * 5 + 4] = t
        }
        return CM(r)
    }
    fun compose(): ColorMatrix = ColorMatrix(FloatArray(20) { i -> if (i % 5 == 4) m[i] * 255 else m[i] })

    companion object {
        val identity = CM(floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f))
        fun saturation(s: Float): CM {
            val lr = 0.2126f; val lg = 0.7152f; val lb = 0.0722f
            val i = 1 - s
            return CM(floatArrayOf(
                lr * i + s, lg * i, lb * i, 0f, 0f,
                lr * i, lg * i + s, lb * i, 0f, 0f,
                lr * i, lg * i, lb * i + s, 0f, 0f,
                0f, 0f, 0f, 1f, 0f))
        }
        fun brightness(b: Float) = CM(floatArrayOf(1f, 0f, 0f, 0f, b, 0f, 1f, 0f, 0f, b, 0f, 0f, 1f, 0f, b, 0f, 0f, 0f, 1f, 0f))
        fun contrast(c: Float): CM { val t = 0.5f * (1 - c); return CM(floatArrayOf(c, 0f, 0f, 0f, t, 0f, c, 0f, 0f, t, 0f, 0f, c, 0f, t, 0f, 0f, 0f, 1f, 0f)) }
        fun multiply(hex: Int): CM {
            val r = ((hex shr 16) and 0xff) / 255f; val g = ((hex shr 8) and 0xff) / 255f; val b = (hex and 0xff) / 255f
            return CM(floatArrayOf(r, 0f, 0f, 0f, 0f, 0f, g, 0f, 0f, 0f, 0f, 0f, b, 0f, 0f, 0f, 0f, 0f, 1f, 0f))
        }
        fun gray(w: Float) = CM(floatArrayOf(w, 0f, 0f, 0f, 0f, 0f, w, 0f, 0f, 0f, 0f, 0f, w, 0f, 0f, 0f, 0f, 0f, 1f, 0f))
        fun hueRotation(deg: Double): CM {
            val a = deg * PI / 180
            val c = cos(a).toFloat(); val s = sin(a).toFloat()
            return CM(floatArrayOf(
                0.213f + c * 0.787f - s * 0.213f, 0.715f - c * 0.715f - s * 0.715f, 0.072f - c * 0.072f + s * 0.928f, 0f, 0f,
                0.213f - c * 0.213f + s * 0.143f, 0.715f + c * 0.285f + s * 0.140f, 0.072f - c * 0.072f - s * 0.283f, 0f, 0f,
                0.213f - c * 0.213f - s * 0.787f, 0.715f - c * 0.715f + s * 0.715f, 0.072f + c * 0.928f + s * 0.072f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f))
        }
    }
}

private val emTintCache = HashMap<String, ColorMatrix>()
/** The recolouring for a `tint:` look (snow, dark, dusk, gold, sand, gila, blue), effects applied in order. */
private fun emTint(how: String): ColorMatrix = emTintCache.getOrPut(how) {
    fun chain(vararg e: CM): CM = e.fold(CM.identity) { acc, x -> x.after(acc) }
    when (how) {
        "snow" -> chain(CM.saturation(0f), CM.brightness(0.22f), CM.contrast(1.15f))
        "dark" -> chain(CM.gray(0.3f), CM.contrast(1.2f))
        "dusk" -> chain(CM.gray(0.58f), CM.contrast(1.1f))
        "gold" -> chain(CM.multiply(0xffb02e), CM.saturation(1.4f), CM.brightness(0.12f))
        "sand" -> chain(CM.saturation(0f), CM.brightness(0.15f), CM.multiply(0xe0a35e))
        "gila" -> chain(CM.saturation(0f), CM.brightness(0.1f), CM.multiply(0xf2875a), CM.contrast(1.3f))
        "blue" -> chain(CM.hueRotation(105.0), CM.saturation(1.3f))
        else -> CM.identity
    }.compose()
}

internal object EMCritters {
    fun draw(k: String, c: DrawScope) {
        when (k) {
            "kiwi" -> c.kiwi()
            "lemur" -> c.lemur()
            "platypus" -> c.platypus()
            "emu" -> c.bigBird(0x6d5a45, 0x4d3e30, 0x7c8fa8, 0x5f6f84, 0x5a4a3a, casque = false, wattle = false)
            "ostrich" -> c.ostrich()
            "cassowary" -> c.bigBird(0x1d1d22, 0x0e0e12, 0x2c74c9, 0x3a8be0, 0x6e6a5a, casque = true, wattle = true)
            "meerkat" -> c.meerkat()
            "redpanda" -> c.redPanda()
            "capybara" -> c.capybara()
            "toucan" -> c.toucan()
            "okapi" -> c.okapi()
            "devil" -> c.devil()
            "moose" -> c.moose()
            else -> c.drawOval(Color.Gray, Offset(20f, 30f), Size(60f, 40f))
        }
    }

    private fun col(h: Int) = colorHex(h)
    private fun DrawScope.oval(x: Float, y: Float, w: Float, h: Float, color: Color) = drawOval(color, Offset(x, y), Size(w, h))
    private fun DrawScope.oval(x: Float, y: Float, w: Float, h: Float, brush: Brush) = drawOval(brush, Offset(x, y), Size(w, h))
    private fun DrawScope.eye(x: Float, y: Float, r: Float = 3.2f, iris: Int = 0x1a1208) {
        oval(x - r, y - r, r * 2, r * 2, col(iris))
        oval(x - r * 0.15f, y - r * 0.75f, r * 0.7f, r * 0.7f, Color.White)
    }
    private fun DrawScope.line(pts: List<Offset>, h: Int, w: Float) {
        val p = Path().apply { moveTo(pts[0].x, pts[0].y); for (q in pts.drop(1)) lineTo(q.x, q.y) }
        drawPath(p, col(h), style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    private fun DrawScope.line(x0: Float, y0: Float, x1: Float, y1: Float, h: Int, w: Float) = line(listOf(Offset(x0, y0), Offset(x1, y1)), h, w)
    private fun DrawScope.shadow(x: Float, w: Float) = oval(x, 88f, w, 8f, Color.Black.opacity(0.18f))
    private fun lin(a: Int, b: Int, x0: Float, y0: Float, x1: Float, y1: Float) = Brush.linearGradient(listOf(col(a), col(b)), Offset(x0, y0), Offset(x1, y1))

    // Kiwi: round brown body, long thin beak to the ground, stout legs.
    private fun DrawScope.kiwi() {
        shadow(18f, 62f)
        line(38f, 70f, 34f, 90f, 0xc9a77a, 5f)
        line(52f, 70f, 54f, 90f, 0xc9a77a, 5f)
        line(28f, 91f, 40f, 91f, 0xc9a77a, 3f)
        line(48f, 91f, 60f, 91f, 0xc9a77a, 3f)
        oval(14f, 34f, 62f, 46f, lin(0x9a7650, 0x6b4c2e, 40f, 34f, 40f, 80f))
        for (i in 0 until 9) {      // shaggy feather strokes
            val x = 20f + i * 6
            val y = 44f + (i % 3) * 9
            line(x, y, x - 4, y + 7, 0x4e3620, 1.6f)
        }
        oval(58f, 32f, 22f, 20f, col(0x8a6744))
        eye(70f, 39f, 2.4f)
        val beak = Path().apply { moveTo(77f, 41f); quadraticTo(93f, 52f, 97f, 82f) }
        drawPath(beak, col(0xd9c08a), style = Stroke(4f, cap = StrokeCap.Round))
    }

    // Ring-tailed lemur: grey body, white face with a black mask, a tall black-and-white ringed tail.
    private fun DrawScope.lemur() {
        shadow(14f, 66f)
        for (i in 0 until 12) {
            val t = i / 11f
            val x = 26 - 14 * sin(t * 2.4f)
            val y = 70 - 62 * t
            oval(x - 5, y - 5, 10f, 10f, col(if (i % 2 == 0) 0x1c1c1c else 0xf2f2ee))
        }
        line(40f, 68f, 38f, 88f, 0x8c8a86, 6f)
        line(64f, 68f, 66f, 88f, 0x8c8a86, 6f)
        oval(28f, 48f, 46f, 28f, lin(0xa9a49c, 0x7f7a73, 50f, 48f, 50f, 76f))
        oval(62f, 30f, 26f, 26f, col(0xf4f2ec))
        oval(60f, 27f, 9f, 10f, col(0x3a3836))         // ears
        oval(80f, 27f, 9f, 10f, col(0x3a3836))
        oval(64f, 37f, 9f, 9f, col(0x1d1d1d))          // mask around the eyes
        oval(76f, 37f, 9f, 9f, col(0x1d1d1d))
        eye(68.5f, 41.5f, 2.6f, 0xe58a1c)
        eye(80.5f, 41.5f, 2.6f, 0xe58a1c)
        oval(71f, 46f, 10f, 9f, col(0x1d1d1d))         // muzzle
    }

    // Platypus: flat brown body, a broad flat duck's bill, a beaver's paddle tail, webbed feet.
    private fun DrawScope.platypus() {
        shadow(10f, 82f)
        oval(4f, 50f, 30f, 20f, col(0x5b3f28))            // tail
        line(34f, 72f, 30f, 84f, 0x3d2a1a, 5f)
        line(62f, 72f, 66f, 84f, 0x3d2a1a, 5f)
        oval(24f, 84f, 12f, 5f, col(0x2f2f35))
        oval(60f, 84f, 12f, 5f, col(0x2f2f35))
        oval(20f, 46f, 60f, 32f, lin(0x8a613c, 0x5e4027, 50f, 46f, 50f, 78f))
        oval(66f, 46f, 20f, 22f, col(0x7a5534))
        eye(76f, 52f, 2.2f)
        drawRoundRect(col(0x3a3a42), Offset(80f, 52f), Size(18f, 12f), CornerRadius(6f))
        oval(91f, 55f, 2f, 2f, col(0x15151a))
    }

    // Emu / cassowary: a shaggy oval body on long legs, a long bare neck.
    fun DrawScope.bigBird(body: Int, shag: Int, neck: Int, head: Int, legs: Int, casque: Boolean, wattle: Boolean) {
        shadow(22f, 56f)
        line(42f, 62f, 38f, 91f, legs, 5f)
        line(56f, 62f, 60f, 91f, legs, 5f)
        line(31f, 92f, 44f, 92f, legs, 3f)
        line(54f, 92f, 67f, 92f, legs, 3f)
        oval(18f, 34f, 56f, 36f, col(body))
        for (i in 0 until 10) {
            val x = 22f + i * 5
            line(x, 58f, x - 3, 72f, shag, 2f)
        }
        val n = Path().apply { moveTo(62f, 44f); quadraticTo(74f, 34f, 72f, 14f) }
        drawPath(n, col(neck), style = Stroke(8f, cap = StrokeCap.Round))
        oval(66f, 6f, 16f, 14f, col(head))
        if (casque) {
            val h = Path().apply { moveTo(68f, 9f); quadraticTo(72f, -6f, 79f, 8f); close() }
            drawPath(h, col(0x8a6a3a))
        }
        if (wattle) {
            oval(64f, 22f, 6f, 12f, col(0xd8322a))
            oval(69f, 22f, 6f, 12f, col(0xd8322a))
        }
        eye(75f, 12f, 1.8f, 0x7a3e10)
        val beak = Path().apply { moveTo(81f, 11f); lineTo(90f, 14f); lineTo(81f, 17f); close() }
        drawPath(beak, col(0x3b3328))
    }

    // Ostrich: black body with white plumes, long pink neck and legs.
    private fun DrawScope.ostrich() {
        bigBird(0x1e1b1b, 0x111010, 0xe7a8a0, 0xd99a92, 0xe0a39a, casque = false, wattle = false)
        oval(12f, 40f, 16f, 12f, col(0xf5f2ea))      // white wing and tail plumes
        oval(40f, 38f, 22f, 12f, col(0xf5f2ea))
    }

    // Meerkat: standing tall on its back legs, dark eye patches, paws tucked.
    private fun DrawScope.meerkat() {
        shadow(26f, 50f)
        val tail = Path().apply { moveTo(44f, 84f); quadraticTo(30f, 92f, 22f, 90f) }
        drawPath(tail, col(0x8a6c46), style = Stroke(5f, cap = StrokeCap.Round))
        oval(36f, 34f, 28f, 56f, lin(0xd9b88a, 0xb38f5f, 40f, 34f, 60f, 90f))
        oval(42f, 44f, 16f, 38f, col(0xead1a8))       // pale belly
        oval(37f, 10f, 28f, 26f, col(0xd2b083))
        oval(34f, 15f, 7f, 8f, col(0x3a2a1a))           // ears
        oval(61f, 15f, 7f, 8f, col(0x3a2a1a))
        oval(41f, 18f, 9f, 9f, col(0x3a2a1a))           // eye patches
        oval(53f, 18f, 9f, 9f, col(0x3a2a1a))
        eye(45.5f, 22.5f, 2.3f); eye(57.5f, 22.5f, 2.3f)
        oval(48f, 28f, 6f, 5f, col(0x2a1a10))
        line(40f, 48f, 46f, 56f, 0xb38f5f, 5f)
        line(60f, 48f, 54f, 56f, 0xb38f5f, 5f)
    }

    // Red panda: rust fur, white face markings, dark legs, ringed bushy tail.
    private fun DrawScope.redPanda() {
        shadow(12f, 74f)
        for (i in 0 until 7) {
            val x = 30f - i * 4
            val y = 62f + i * 3
            oval(x - 7, y - 7, 15f, 15f, col(if (i % 2 == 0) 0xc0582a else 0x7a3416))
        }
        line(38f, 68f, 37f, 88f, 0x2a1810, 7f)
        line(62f, 68f, 63f, 88f, 0x2a1810, 7f)
        oval(28f, 46f, 46f, 30f, lin(0xd2652e, 0x9c421c, 50f, 46f, 50f, 76f))
        oval(58f, 24f, 32f, 28f, col(0xd2652e))
        oval(57f, 20f, 10f, 10f, col(0xf2ece0))         // ears, white-rimmed
        oval(81f, 20f, 10f, 10f, col(0xf2ece0))
        oval(59f, 22f, 6f, 6f, col(0x7a3416))
        oval(83f, 22f, 6f, 6f, col(0x7a3416))
        oval(62f, 32f, 10f, 8f, col(0xf6f1e6))          // white brows and cheeks
        oval(76f, 32f, 10f, 8f, col(0xf6f1e6))
        oval(66f, 42f, 20f, 10f, col(0xf6f1e6))
        eye(67f, 39f, 2.4f); eye(81f, 39f, 2.4f)
        oval(73f, 44f, 6f, 4f, col(0x1a1008))
    }

    // Capybara: a big brown barrel with a blunt square head.
    private fun DrawScope.capybara() {
        shadow(10f, 80f)
        for (x in listOf(26f, 40f, 60f, 72f)) line(x, 70f, x, 88f, 0x6a4a2c, 7f)
        oval(12f, 36f, 66f, 42f, lin(0xa77a4b, 0x7c5532, 40f, 36f, 40f, 78f))
        drawRoundRect(col(0x9a6f44), Offset(62f, 30f), Size(32f, 28f), CornerRadius(12f))
        oval(64f, 26f, 9f, 8f, col(0x6a4a2c))
        eye(74f, 38f, 2.3f)
        oval(86f, 42f, 6f, 5f, col(0x3a2414))
    }

    // Toucan: black bird on a branch, white throat, huge orange bill with a black tip.
    private fun DrawScope.toucan() {
        line(6f, 82f, 94f, 78f, 0x6b4a2a, 6f)
        val tail = Path().apply { moveTo(24f, 64f); lineTo(12f, 92f); lineTo(22f, 94f); lineTo(32f, 70f); close() }
        drawPath(tail, col(0x141414))
        oval(20f, 30f, 32f, 48f, col(0x1a1a1a))
        oval(34f, 30f, 18f, 22f, col(0xfaf3d2))          // throat
        oval(33f, 54f, 10f, 6f, col(0xd8322a))
        oval(30f, 18f, 24f, 22f, col(0x1a1a1a))
        oval(40f, 23f, 10f, 10f, col(0x6fc3e6))          // blue eye ring
        eye(45f, 28f, 2.4f)
        val bill = Path().apply { moveTo(51f, 22f); quadraticTo(82f, 14f, 96f, 34f); quadraticTo(78f, 40f, 52f, 36f); close() }
        drawPath(bill, lin(0xffc21e, 0xf36d1b, 52f, 22f, 92f, 34f))
        oval(88f, 29f, 9f, 7f, col(0x141414))
        line(36f, 76f, 36f, 81f, 0x5a6a8a, 3f)
    }

    // Okapi: dark chocolate body, zebra-striped legs and rump, a giraffe-like head.
    private fun DrawScope.okapi() {
        shadow(12f, 72f)
        for (x in listOf(24f, 34f)) {            // striped hind legs
            line(x, 60f, x, 90f, 0xf2ece0, 7f)
            for (k in 0 until 4) line(x - 3.5f, 64f + k * 7, x + 3.5f, 66f + k * 7, 0x2a1a12, 3f)
        }
        line(58f, 60f, 58f, 90f, 0xe9e1cf, 6f)
        line(67f, 60f, 67f, 90f, 0xe9e1cf, 6f)
        oval(16f, 36f, 58f, 30f, col(0x4a2a1e))
        for (k in 0 until 3) line(20f + k * 5, 50f, 18f + k * 5, 64f, 0xf2ece0, 2.5f)
        val neck = Path().apply { moveTo(62f, 44f); lineTo(74f, 16f); lineTo(84f, 20f); lineTo(74f, 50f); close() }
        drawPath(neck, col(0x55311f))
        oval(72f, 10f, 26f, 16f, col(0x55311f))
        oval(84f, 15f, 14f, 11f, col(0xd9cdb5))           // pale face
        oval(70f, 4f, 8f, 12f, col(0x3a1f14))             // big ears
        eye(82f, 15f, 2f)
    }

    // Moose: dark brown, long legs, a shoulder hump, a long drooping nose, flat palm-shaped antlers.
    private fun DrawScope.moose() {
        shadow(12f, 70f)
        for (x in listOf(24f, 34f, 56f, 64f)) line(x, 58f, x, 91f, 0x3b2a1e, 5f)
        val body = Path().apply {
            moveTo(16f, 50f); quadraticTo(26f, 32f, 48f, 30f)
            quadraticTo(60f, 26f, 70f, 40f)          // the hump
            lineTo(70f, 60f); quadraticTo(42f, 68f, 16f, 60f)
            close()
        }
        drawPath(body, lin(0x6b4a32, 0x4a3222, 40f, 28f, 40f, 66f))
        val head = Path().apply {
            moveTo(66f, 36f); lineTo(78f, 30f)
            quadraticTo(96f, 36f, 96f, 50f)
            quadraticTo(92f, 58f, 84f, 56f)
            lineTo(70f, 48f); close()
        }
        drawPath(head, col(0x5a3e2a))
        oval(72f, 48f, 8f, 12f, col(0x4a3222))                // the bell under the chin
        eye(82f, 38f, 2f)
        oval(90f, 47f, 4f, 3f, col(0x1e140c))
        for (side in listOf(-1f, 1f)) {                         // palmate antlers
            val bx = 76f + side * 3
            val a = Path().apply {
                moveTo(bx, 30f)
                quadraticTo(bx + side * 8, 20f, bx + side * 20, 18f)
                lineTo(bx + side * 22, 8f); lineTo(bx + side * 17, 13f)
                lineTo(bx + side * 15, 5f); lineTo(bx + side * 11, 12f)
                lineTo(bx + side * 8, 6f); quadraticTo(bx + side * 2, 20f, bx, 28f)
                close()
            }
            drawPath(a, col(0xcbb48a))
            drawPath(a, col(0x8a7350), style = Stroke(1f))
        }
    }

    // Tasmanian devil: black, a white band across the chest, pink ears, mouth open.
    private fun DrawScope.devil() {
        shadow(14f, 72f)
        for (x in listOf(30f, 42f, 60f, 70f)) line(x, 66f, x, 88f, 0x161414, 7f)
        val tail = Path().apply { moveTo(22f, 56f); quadraticTo(10f, 58f, 6f, 72f) }
        drawPath(tail, col(0x1a1818), style = Stroke(7f, cap = StrokeCap.Round))
        oval(18f, 42f, 60f, 32f, col(0x1f1c1c))
        oval(56f, 48f, 10f, 22f, col(0xf2eee6))           // white chest band
        oval(60f, 28f, 32f, 28f, col(0x252222))
        oval(60f, 22f, 11f, 11f, col(0xe58f97))           // pink ears
        oval(80f, 22f, 11f, 11f, col(0xe58f97))
        eye(72f, 37f, 2.4f); eye(83f, 37f, 2.4f)
        val mouth = Path().apply { moveTo(78f, 46f); lineTo(96f, 44f); lineTo(90f, 54f); close() }
        drawPath(mouth, col(0xc94550))
        drawRect(Color.White, Offset(86f, 44f), Size(2f, 3f))
        drawRect(Color.White, Offset(91f, 44f), Size(2f, 3f))
    }
}
