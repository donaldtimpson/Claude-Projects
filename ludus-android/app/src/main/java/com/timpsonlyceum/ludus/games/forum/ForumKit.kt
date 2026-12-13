package com.timpsonlyceum.ludus.games.forum

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.linear
import com.timpsonlyceum.ludus.core.luShade
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.kit.ArcadeModel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// MARK: - Forum folk (ForumFolk.swift · the History world's shared drawing kit)
//
// The people of the History world, drawn from shapes: a round head with real eyes and brows, a
// mouth that reacts, a tunic, and a hat that says who they are. Every Forum game uses them.

enum class ForumMood { idle, happy, cheer, oops, think, talk }

sealed class ForumHat {
    object helmet : ForumHat()
    object laurel : ForumHat()
    object sunHat : ForumHat()
    object cap : ForumHat()
    data class hair(val color: Int) : ForumHat()
    object hood : ForumHat()
}

/** `ForumPerson`: a frame of 0.8·size × size points; the figure is centred in it (and may draw
 *  outside it, as the SwiftUI ZStack does). */
@Composable
fun ForumPerson(
    modifier: Modifier = Modifier,
    mood: ForumMood = ForumMood.idle,
    hat: ForumHat = ForumHat.hair(0x4a2f1e),
    tunic: Int = 0xc0392b,
    skin: Int = 0xf2c59a,
    size: Float = 120f,
    beard: Boolean = false,
    lookX: Float = 0f,
    salute: Boolean = false,
) {
    val armTarget = when (mood) {
        ForumMood.cheer -> 150f
        ForumMood.happy -> 35f
        ForumMood.oops -> 70f
        ForumMood.think -> 20f
        else -> 14f
    }
    val moodSpring = swiftSpring<Float>(0.3, 0.55)
    val arm by animateFloatAsState(armTarget, moodSpring, label = "arm")
    val sal by animateFloatAsState(if (salute) 1f else 0f, swiftSpring(0.3, 0.5), label = "salute")
    val tilt by animateFloatAsState(if (mood == ForumMood.oops) 14f else if (mood == ForumMood.think) -10f else 0f, moodSpring, label = "tilt")
    val lift by animateFloatAsState(if (mood == ForumMood.oops || mood == ForumMood.cheer) -2.5f else 0f, moodSpring, label = "lift")
    val look by animateFloatAsState(lookX, moodSpring, label = "look")
    PtCanvas(modifier.size((size * 0.8f).dp, size.dp)) { sz ->
        drawForumPerson(Offset(sz.width / 2, sz.height / 2), size / 100f, mood, hat, tunic, skin, beard, look,
            armRight = arm + (150f - arm) * sal, armLeft = arm, tilt = tilt, lift = lift)
    }
}

/** The figure drawn about its frame centre [c] (points), scale [s] = size / 100. */
fun DrawScope.drawForumPerson(
    c: Offset, s: Float, mood: ForumMood, hat: ForumHat, tunic: Int, skin: Int, beard: Boolean, lookX: Float,
    armRight: Float, armLeft: Float, tilt: Float, lift: Float,
) {
    val skinC = colorHex(skin)
    // Arms (behind the body), rotated about their tops.
    for (side in listOf(-1f, 1f)) {
        val ang = (if (side > 0) armRight else armLeft) * side
        val ax = c.x + side * 21 * s
        val top = Offset(ax, c.y + 13 * s - 15 * s)
        rotate(ang, top) {
            drawRoundRect(skinC, Offset(ax - 4.5f * s, top.y), Size(9 * s, 30 * s), CornerRadius(4.5f * s))
        }
    }
    // Body: tunic with a belt.
    val by = c.y + 16 * s
    drawRoundRect(Brush.verticalGradient(listOf(luShade(tunic, 18), luShade(tunic, -28)), by - 22 * s, by + 22 * s),
        Offset(c.x - 23 * s, by - 22 * s), Size(46 * s, 44 * s), CornerRadius(14 * s))
    drawRect(colorHex(0x5a3a1a), Offset(c.x - 23 * s, by + 6 * s - 2.25f * s), Size(46 * s, 4.5f * s))
    drawCircle(colorHex(Lu.gold), 2.5f * s, Offset(c.x, by + 6 * s))
    // Neck + head.
    drawRect(skinC, Offset(c.x - 6 * s, c.y - 8 * s - 5 * s), Size(12 * s, 10 * s))
    val h = Offset(c.x, c.y - 28 * s)
    hatBack(h, s, hat)
    drawCircle(skinC, 20 * s, h)
    drawCircle(luShade(skin, -18), 4.5f * s, Offset(h.x - 20 * s, h.y + 2 * s))
    drawCircle(luShade(skin, -18), 4.5f * s, Offset(h.x + 20 * s, h.y + 2 * s))
    if (beard) {
        clipRect(h.x - 20 * s, h.y + 6 * s, h.x + 20 * s, h.y + 22 * s) {
            drawOval(colorHex(0x5a3a22), Offset(h.x - 17 * s, h.y + 11 * s - 11 * s), Size(34 * s, 22 * s))
        }
    }
    drawCircle(colorHex(Lu.coral).opacity(0.3f), 4 * s, Offset(h.x - 11 * s, h.y + 6 * s))
    drawCircle(colorHex(Lu.coral).opacity(0.3f), 4 * s, Offset(h.x + 11 * s, h.y + 6 * s))
    // Eyes.
    val ey = h.y - 2 * s
    val dark = colorHex(0x2a1a10)
    if (mood == ForumMood.happy || mood == ForumMood.cheer) {
        for (side in listOf(-1f, 1f)) {
            val ex = h.x + side * 8.5f * s
            drawPath(forumArc(Rect(ex - 4 * s, ey - 2 * s, ex + 4 * s, ey + 2 * s)), dark, style = Stroke(2.4f * s, cap = StrokeCap.Round))
        }
    } else {
        for (side in listOf(-1f, 1f)) {
            val ex = h.x + side * 9 * s
            val eh = if (mood == ForumMood.oops) 11 * s else 9 * s
            drawOval(Color.White, Offset(ex - 4.5f * s, ey - eh / 2), Size(9 * s, eh))
            drawCircle(dark, 2.5f * s, Offset(ex + lookX * 2 * s, ey + if (mood == ForumMood.think) -2 * s else 0f))
        }
    }
    // Brows.
    val bwy = h.y - 10 * s + lift * s
    for (side in listOf(-1f, 1f)) {
        val bx = h.x + side * 8.5f * s
        rotate(if (side < 0) tilt else -tilt, Offset(bx, bwy)) {
            drawRoundRect(colorHex(0x3a2412), Offset(bx - 4.5f * s, bwy - 1.1f * s), Size(9 * s, 2.2f * s), CornerRadius(1.1f * s))
        }
    }
    // Mouth.
    val my = h.y + 10 * s
    val lip = colorHex(0x6a1f1f)
    when (mood) {
        ForumMood.cheer, ForumMood.talk -> {
            val mh = (if (mood == ForumMood.cheer) 9 else 6) * s
            drawOval(lip, Offset(h.x - 5.5f * s, my - mh / 2), Size(11 * s, mh))
        }
        ForumMood.happy -> rotate(180f, Offset(h.x, my)) {
            drawPath(forumArc(Rect(h.x - 6.5f * s, my - 2.5f * s, h.x + 6.5f * s, my + 2.5f * s)), lip, style = Stroke(2.4f * s, cap = StrokeCap.Round))
        }
        ForumMood.oops -> drawCircle(lip, 3.5f * s, Offset(h.x, my))
        ForumMood.think -> rotate(-10f, Offset(h.x + 3 * s, my)) {
            drawRoundRect(lip, Offset(h.x + 3 * s - 4 * s, my - 1.1f * s), Size(8 * s, 2.2f * s), CornerRadius(1.1f * s))
        }
        ForumMood.idle -> rotate(180f, Offset(h.x, my)) {
            drawPath(forumArc(Rect(h.x - 4.5f * s, my - 1.5f * s, h.x + 4.5f * s, my + 1.5f * s)), lip, style = Stroke(2.2f * s, cap = StrokeCap.Round))
        }
    }
    hatFront(h, s, hat)
}

private fun DrawScope.hatBack(h: Offset, s: Float, hat: ForumHat) {
    when (hat) {
        ForumHat.helmet -> {
            val cy = h.y - 31 * s
            drawOval(Brush.verticalGradient(listOf(colorHex(0xe0443a), colorHex(0x9a1f1a)), cy - 8 * s, cy + 8 * s),
                Offset(h.x - 20 * s, cy - 8 * s), Size(40 * s, 16 * s))
        }
        ForumHat.hood -> drawCircle(colorHex(0x6b5a8a), 25 * s, Offset(h.x, h.y + 2 * s))
        else -> {}
    }
}

private fun DrawScope.dome(c: Offset, w: Float, hh: Float, brush: Brush) =
    drawPath(forumDome(Rect(c.x - w / 2, c.y - hh / 2, c.x + w / 2, c.y + hh / 2)), brush)

private fun DrawScope.dome(c: Offset, w: Float, hh: Float, color: Color) =
    drawPath(forumDome(Rect(c.x - w / 2, c.y - hh / 2, c.x + w / 2, c.y + hh / 2)), color)

private fun DrawScope.hatFront(h: Offset, s: Float, hat: ForumHat) {
    when (hat) {
        ForumHat.helmet -> {
            val dy = h.y - 20 * s
            dome(Offset(h.x, dy), 44 * s, 17 * s, Brush.verticalGradient(listOf(colorHex(0xd9dde3), colorHex(0x8d939c)), dy - 8.5f * s, dy + 8.5f * s))
            drawRoundRect(colorHex(Lu.gold), Offset(h.x - 23 * s, h.y - 12.5f * s - 2 * s), Size(46 * s, 4 * s), CornerRadius(2 * s))
            for (side in listOf(-1f, 1f)) {
                drawRoundRect(colorHex(0xa9aeb6), Offset(h.x + side * 19 * s - 3.5f * s, h.y - 3 * s - 9 * s), Size(7 * s, 18 * s), CornerRadius(3 * s))
            }
        }
        ForumHat.laurel -> {
            dome(Offset(h.x, h.y - 13 * s), 40 * s, 16 * s, colorHex(0x5a3a22))
            for (k in 0 until 7) {
                val a = (k - 3) * 22.0
                val lc = Offset(h.x + (sin(a * PI / 180) * 21 * s).toFloat(), h.y - (cos(a * PI / 180) * 15 * s).toFloat() - 2 * s)
                rotate((a + 90).toFloat(), lc) {
                    drawOval(colorHex(if (k % 2 == 0) 0x5f9e3a else 0x7bbf4a), Offset(lc.x - 3 * s, lc.y - 5.5f * s), Size(6 * s, 11 * s))
                }
            }
        }
        ForumHat.sunHat -> {
            drawOval(colorHex(0xc9a46a), Offset(h.x - 31 * s, h.y - 12 * s - 6 * s), Size(62 * s, 12 * s))
            dome(Offset(h.x, h.y - 24 * s), 36 * s, 18 * s, colorHex(0xd8b77c))
            drawRect(colorHex(0x7a4a26), Offset(h.x - 18 * s, h.y - 17 * s - 2 * s), Size(36 * s, 4 * s))
        }
        ForumHat.cap -> {
            dome(Offset(h.x, h.y - 12 * s), 42 * s, 18 * s, colorHex(0x8a6a4a))
            drawRoundRect(colorHex(0x6f5238), Offset(h.x - 22 * s, h.y - 4 * s - 2 * s), Size(44 * s, 4 * s), CornerRadius(2 * s))
        }
        is ForumHat.hair -> dome(Offset(h.x, h.y - 12 * s), 42 * s, 18 * s, colorHex(hat.color))
        ForumHat.hood -> dome(Offset(h.x, h.y - 12 * s), 46 * s, 22 * s, colorHex(0x7d6b9e))
    }
}

/** An arc bulging upward (a closed happy eye; flipped, a smile). */
fun forumArc(r: Rect): Path = Path().apply {
    moveTo(r.left, r.bottom)
    quadraticTo(r.center.x, r.top - r.height * 0.6f, r.right, r.bottom)
}

/** A half-disc sitting on its flat side (helmet bowls, hair, hats). */
fun forumDome(r: Rect): Path = Path().apply {
    moveTo(r.left, r.bottom)
    cubicTo(r.left, r.top - r.height * 0.3f, r.right, r.top - r.height * 0.3f, r.right, r.bottom)
    close()
}

fun forumTriangle(r: Rect): Path = Path().apply {
    moveTo(r.center.x, r.top)
    lineTo(r.right, r.bottom)
    lineTo(r.left, r.bottom)
    close()
}

/** The speech bubble's outline: an 18-pt rounded rect with an 18×14 tail pointing down at tailX. */
private class ForumBubbleShape(val tailX: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val k = density.density
        val p = Path().apply {
            addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(18 * k)))
            val tx = size.width * tailX
            val ty = size.height + 6 * k
            // The triangle (18×14, rotated 180°): its point at the bottom.
            moveTo(tx - 9 * k, ty - 7 * k)
            lineTo(tx + 9 * k, ty - 7 * k)
            lineTo(tx, ty + 7 * k)
            close()
        }
        return Outline.Generic(p)
    }
}

/** `ForumBubble { … }`: a speech bubble with a tail pointing down toward the speaker. The content
 *  is padded 14 × 10 inside it. */
@Composable
fun ForumBubble(modifier: Modifier = Modifier, fill: Int = 0xfdf6e3, tailX: Float = 0.18f, content: @Composable () -> Unit) {
    val shape = remember(tailX) { ForumBubbleShape(tailX) }
    Box(
        modifier
            .dropShadow(shape, Color.Black.opacity(0.25f), 6.dp, 0.dp, 3.dp)
            .drawBehind {
                val o = shape.createOutline(size, layoutDirection, this)
                if (o is Outline.Generic) drawPath(o.path, colorHex(fill))
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) { content() }
}

/** `ForumShake`: a side-to-side shake (amount · sin(shakes·4π)) re-run each time [trigger] bumps
 *  (a 0.45 s linear run, as the Swift callers animate it). Still under Reduce Motion. */
fun Modifier.forumShake(trigger: Int, amount: Float = 9f, duration: Double = 0.45, cycles: Float = 4f): Modifier = composed {
    val a = remember { Animatable(trigger.toFloat()) }
    LaunchedEffect(trigger) {
        if (a.value.toInt() == trigger && a.targetValue == trigger.toFloat()) return@LaunchedEffect
        a.animateTo(trigger.toFloat(), linear(duration))
    }
    graphicsLayer {
        translationX = if (LudusMotion.reduced) 0f else amount * sin(a.value * PI.toFloat() * cycles) * density
    }
}

/** Run [f] after [s] seconds if the model is still on the same round and still playing. */
fun <M : ArcadeModel> forumAfter(m: M, s: Double, round: (M) -> Int, f: (M) -> Unit) {
    val n = round(m)
    Main.after(s) {
        if (m.phase == ArcadeModel.Phase.playing && round(m) == n) f(m)
    }
}

/** Translate helper for drawing in a sub-box. */
internal inline fun DrawScope.at(o: Offset, block: DrawScope.() -> Unit) = translate(o.x, o.y, block)

/** The Forum games' press style (`MMPress`, `DigPress` …): sinks to 0.92 and 2 pt down while
 *  held (0.08 s ease-out). A plain tap target otherwise (no ripple), announced as a button. */
fun Modifier.forumPress(label: String?, enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val k by animateFloatAsState(if (pressed) 1f else 0f, com.timpsonlyceum.ludus.core.easeOut(0.08), label = "press")
    this
        .graphicsLayer {
            val s = 1f - 0.08f * k
            scaleX = s; scaleY = s
            translationY = 2f * k * density
        }
        .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
        .clickable(src, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
}
