package com.timpsonlyceum.ludus.games.market

import com.timpsonlyceum.ludus.core.plainDisabled
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.answerStroke
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.kit.ArcadeModel
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

// MARK: - Market helpers (MarketKit.swift + MarketCoinArt.swift) — small juice shared by the Market's
// games: the self-test sweep, the shake, sparks, the speech bubble, the big answer button, US money
// (drawn coins and bills), the drag-to-a-target helper and the clouds.

/** Runs `body` many times at every Gradus from I to XI (for the generators' self-tests). */
internal fun marketSweep(m: ArcadeModel, body: () -> Unit) {
    val keep = m.level
    for (lv in 1..11) { m.level = lv; repeat(400) { body() } }
    m.level = keep
}

/** Self-test output (iOS prints it and writes Documents/market_selftest.txt; here: logcat). */
internal fun marketLog(s: String) = LudusDebug.log(s)

/** Swift `Int.random(in: a...b)` (inclusive). */
internal fun rnd(a: Int, b: Int): Int = com.timpsonlyceum.ludus.core.LudusDice.int(a..b)   // DEBUG LUDUS_SEED: fixed (LudusDice)

/** `MarketShake`: a horizontal wobble, three shakes per whole unit of `shakes` (x offset in points). */
internal fun marketShake(shakes: Float, amount: Float = 9f): Float =
    if (LudusMotion.reduced) 0f else amount * sin(shakes * PI.toFloat() * 6)

/** A modifier that shakes on every bump of `trigger` (Swift: `.modifier(MarketShake(shakes:
 *  CGFloat(model.lastMiss))).animation(.linear(duration: d), value: model.lastMiss)`). */
internal fun Modifier.marketShakeOn(trigger: Int, duration: Double, amount: Float = 9f): Modifier = composedShake(trigger, duration, amount)

@Composable
private fun rememberShake(trigger: Int, duration: Double): Animatable<Float, *> {
    val a = remember { Animatable(trigger.toFloat()) }
    LaunchedEffect(trigger) {
        if (a.value != trigger.toFloat()) a.animateTo(trigger.toFloat(), com.timpsonlyceum.ludus.core.linear(duration))
    }
    return a
}

private fun Modifier.composedShake(trigger: Int, duration: Double, amount: Float): Modifier =
    composed {
        val a = rememberShake(trigger, duration)
        graphicsLayer { translationX = marketShake(a.value, amount) * density }
    }

/** A one-shot ring of emoji sparks, centred in this box. Bump `trigger` to fire again (0 = never). */
@Composable
internal fun MarketSparks(trigger: Int, modifier: Modifier = Modifier, glyphs: List<String> = listOf("✨", "⭐️", "🪙"), radius: Float = 90f) {
    Box(modifier, contentAlignment = Alignment.Center) {
        if (trigger > 0) key(trigger) { SparkBurst(glyphs, radius) }
    }
}

@Composable
private fun SparkBurst(glyphs: List<String>, radius: Float) {
    val still = remember { LudusMotion.reduced }
    val go = remember { Animatable(0f) }
    LaunchedEffect(Unit) { go.animateTo(1f, easeOut(0.8)) }
    for (i in 0 until 8) {
        val a = i / 8.0 * 2 * PI + 0.3
        // Reduce Motion: the sparks appear in a ring and fade, without flying.
        val r = if (still) radius * 0.55f else radius
        LuText(glyphs[i % glyphs.size], sysFont(24f), modifier = Modifier.graphicsLayer {
            val g = go.value
            val out = if (still) 1f else g
            translationX = cos(a).toFloat() * r * out * density
            translationY = sin(a).toFloat() * r * out * density
            val s = if (still) 1.15f else 0.3f + (1.15f - 0.3f) * g
            scaleX = s; scaleY = s
            alpha = 1 - g
        })
    }
}

/** A speech bubble with a little tail on its bottom-left (or right). */
@Composable
internal fun MarketBubble(modifier: Modifier = Modifier, tailRight: Boolean = false, fill: Int = Lu.ink, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier
            .drawBehind {
                val k = density
                val c = colorHex(fill)
                drawRoundRect(c, cornerRadius = CornerRadius(18 * k))
                // The tail: an 18 × 14 frame on the bottom corner, offset (±22, 12).
                val tw = 18 * k
                val th = 14 * k
                val top = size.height - th + 12 * k
                val p = Path()
                if (!tailRight) {
                    val l = 22 * k
                    p.moveTo(l, top); p.lineTo(l + tw, top); p.lineTo(l + tw * 0.15f, top + th); p.close()
                } else {
                    val r = size.width - 22 * k
                    p.moveTo(r, top); p.lineTo(r - tw, top); p.lineTo(r - tw * 0.15f, top + th); p.close()
                }
                drawPath(p, c)
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        content = content,
    )
}

/** A big, chunky answer button for the Market games (≥ 64 pt tall). */
internal enum class MarketChoiceState { open, right, wrong, faded }

@Composable
internal fun MarketChoiceButton(text: String, state: MarketChoiceState = MarketChoiceState.open, height: Float = 72f,
                                modifier: Modifier = Modifier, action: () -> Unit) {
    val verdict = when (state) { MarketChoiceState.right -> AnswerVerdict.right; MarketChoiceState.wrong -> AnswerVerdict.wrong; else -> null }
    val fill = when (state) { MarketChoiceState.right -> Lu.mint; MarketChoiceState.wrong -> Lu.coral; else -> Lu.panel2 }
    val grow by animateFloatAsState(if (state == MarketChoiceState.right && !LudusMotion.reduced) 1.04f else 1f,
        LudusMotion.anim(swiftSpring(0.3, 0.55)), label = "choice")
    Box(
        modifier
            .fillMaxWidth()
            .plainDisabled(state == MarketChoiceState.open)   // `.disabled(state != .open)` on a plain Button
            .graphicsLayer { scaleX = grow; scaleY = grow; alpha = if (state == MarketChoiceState.faded) 0.4f else 1f }
            .drawBehind {
                val k = density
                val r = CornerRadius(18 * k)
                drawRoundRect(colorHex(fill), cornerRadius = r)
                val sw = 2 * k
                drawRoundRect(colorHex(if (state == MarketChoiceState.open) Lu.goldLine else Lu.line), Offset(sw / 2, sw / 2),
                    Size(size.width - sw, size.height - sw), CornerRadius(18 * k - sw / 2), style = answerStroke(verdict, sw))
            }
            .answerMark(verdict, 26.dp)
            .tap(text, enabled = state == MarketChoiceState.open) { action() }
            .semantics { stateDescription = when (verdict) { AnswerVerdict.right -> "right"; AnswerVerdict.wrong -> "wrong"; else -> "" } }
            .padding(horizontal = 8.dp)
            .heightIn(min = height.dp),
        contentAlignment = Alignment.Center,
    ) {
        LuText(text, luFont(if (text.codePointCount(0, text.length) <= 6) 30f else 22f),
            colorHex(if (state == MarketChoiceState.right || state == MarketChoiceState.wrong) Lu.inkDark else Lu.ink),
            maxLines = 2, minimumScaleFactor = 0.7f, align = TextAlign.Center)
    }
}

// MARK: - US money (the real-world target: American coins and bills)
//
// Real sizes, real colours: the dime is the SMALLEST coin (17.91 mm) though worth more than the
// penny (19.05) and nickel (21.21); the quarter is the biggest (24.26). Penny = copper, the rest
// silver; dimes and quarters have a ridged (reeded) edge, pennies and nickels are smooth. Each coin
// carries its own picture (penny shield, nickel Monticello, dime torch, quarter Washington's head).

internal enum class USMoney(val cents: Int) {
    penny(1), nickel(5), dime(10), quarter(25), one(100), five(500), ten(1000), twenty(2000);

    val isBill: Boolean get() = cents >= 100
    val moneyName: String
        get() = when (this) {
            penny -> "penny"; nickel -> "nickel"; dime -> "dime"; quarter -> "quarter"
            one -> "one-dollar bill"; five -> "five-dollar bill"; ten -> "ten-dollar bill"; twenty -> "twenty-dollar bill"
        }
    val plural: String get() = if (this == penny) "pennies" else moneyName + "s"
    /** For TalkBack: "quarter, 25 cents", "five-dollar bill". */
    val spokenValue: String get() = if (isBill) moneyName else "$moneyName, $cents cent${if (cents == 1) "" else "s"}"
    /** The face value as written: 1¢, 25¢, $1, $20. */
    val label: String get() = if (isBill) "$${cents / 100}" else "$cents¢"
    /** Diameter relative to the quarter (real proportions). */
    val sizeRatio: Float
        get() = when (this) {
            dime -> 17.91f / 24.26f; penny -> 19.05f / 24.26f; nickel -> 21.21f / 24.26f; else -> 1f
        }
    val reeded: Boolean get() = this == dime || this == quarter

    companion object {
        val coins: List<USMoney> = listOf(penny, nickel, dime, quarter)
        fun of(cents: Int): USMoney? = entries.firstOrNull { it.cents == cents }
    }
}

/** An amount the way a child sees it on a price tag: 45¢ under a dollar, $1.25 from a dollar up. */
internal fun usMoney(cents: Int): String {
    if (cents < 100) return "$cents¢"
    return if (cents % 100 == 0) "$${cents / 100}" else String.format(Locale.US, "$%d.%02d", cents / 100, cents % 100)
}

/** Always dollars-and-cents ($0.45, $12.00). */
internal fun usDollars(cents: Int): String = String.format(Locale.US, "$%d.%02d", cents / 100, cents % 100)

/** The fewest pieces that make `cents` from `kinds` (US denominations are greedy-optimal). */
internal fun usFewest(cents: Int, kinds: List<USMoney> = USMoney.entries): List<USMoney> {
    var left = cents
    val out = ArrayList<USMoney>()
    for (k in kinds.sortedDescending()) while (left >= k.cents) { out.add(k); left -= k.cents }
    repeat(left) { out.add(USMoney.penny) }
    return out
}

/** A drawn US coin (or bill). `showValue` puts the face value on it in a little badge. `size` is the
 *  quarter's diameter; the other coins scale to real proportions; a bill is `size` × 0.9 tall. */
@Composable
internal fun USMoneyView(kind: USMoney, size: Float = 60f, showValue: Boolean = true, modifier: Modifier = Modifier) {
    val m = modifier.semantics { contentDescription = kind.spokenValue }
    if (kind.isBill) USBill(kind, size, showValue, m) else USCoin(kind, size, showValue, m)
}

private fun coinColors(kind: USMoney): Triple<Int, Int, Int> {
    val copper = kind == USMoney.penny
    // The nickel's metal is duller and greyer than the bright dime and quarter.
    val nickel = kind == USMoney.nickel
    return Triple(
        if (copper) 0xf2b48a else if (nickel) 0xe2e1da else 0xfbfbf8,
        if (copper) 0xc0703f else if (nickel) 0xa3a39b else 0xc3c6cc,
        if (copper) 0x7c3c1c else if (nickel) 0x5f5f58 else 0x80848c,
    )
}

/** The coin's metal, rings and emblem, in a d × d box at `o` (points scope). */
internal fun DrawScope.drawUSCoin(kind: USMoney, d: Float, showValue: Boolean, o: Offset = Offset.Zero) {
    val (hi, mid, lo) = coinColors(kind)
    val c = Offset(o.x + d / 2, o.y + d / 2)
    val end = d * 0.72f
    val f0 = 1f / end
    drawCircle(Brush.radialGradient(0f to colorHex(hi), f0 to colorHex(hi), (f0 + 1f) / 2 to colorHex(mid), 1f to colorHex(lo),
        center = Offset(o.x + d * 0.34f, o.y + d * 0.3f), radius = end), d / 2, c)
    if (kind.reeded) {
        drawCircle(colorHex(lo), d / 2 - d * 0.025f, c,
            style = Stroke(max(1.5f, d * 0.05f), pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.2f, 1.5f))))
    }
    drawCircle(colorHex(lo).opacity(0.55f), d / 2 - d * 0.1f, c, style = Stroke(max(1f, d * 0.025f)))
    // Each coin's own picture; with a value badge it rides above it, so both show.
    val e = d * (if (showValue) 0.46f else 0.6f)
    val ec = Offset(c.x, c.y + if (showValue) -d * 0.17f else 0f)
    drawPath(usCoinEmblem(kind, Rect(ec.x - e / 2, ec.y - e / 2, ec.x + e / 2, ec.y + e / 2)), colorHex(lo).opacity(0.85f))
}

@Composable
private fun USCoin(kind: USMoney, size: Float, showValue: Boolean, modifier: Modifier) {
    val d = size * kind.sizeRatio
    Box(modifier.size(d.dp).dropShadow(CircleShape, Color.Black.opacity(0.35f), 1.5.dp, y = 2.dp), contentAlignment = Alignment.Center) {
        PtCanvas(Modifier.fillMaxSize()) { drawUSCoin(kind, d, showValue) }
        if (showValue) {
            LuText(kind.label, luFont(d * 0.32f), colorHex(if (kind == USMoney.penny) 0x4a200c else 0x262a31),
                maxLines = 1, minimumScaleFactor = 0.5f,
                modifier = Modifier
                    .offset(y = (d * 0.18f).dp)
                    .widthIn(max = (d * 0.8f).dp)
                    .drawBehind { drawRoundRect(Color.White.opacity(0.75f), cornerRadius = CornerRadius(this.size.height / 2)) }
                    .padding(horizontal = (d * 0.06f).dp))
        }
    }
}

@Composable
private fun USBill(kind: USMoney, size: Float, showValue: Boolean, modifier: Modifier) {
    val h = size * 0.9f
    val w = h * 2.35f
    val n = "${kind.cents / 100}"
    Box(modifier.size(w.dp, h.dp).dropShadow(RoundedCornerShape((h * 0.06f).dp), Color.Black.opacity(0.3f), 1.5.dp, y = 2.dp),
        contentAlignment = Alignment.Center) {
        PtCanvas(Modifier.fillMaxSize()) {
            drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xe6eed8), colorHex(0xc3d3b1)), 0f, h), Offset.Zero, Size(w, h), CornerRadius(h * 0.06f))
            val ins = h * 0.07f
            drawRect(colorHex(0x3f6b4a), Offset(ins, ins), Size(w - 2 * ins, h - 2 * ins), style = Stroke(max(1.5f, h * 0.05f)))
            val ew = h * 0.6f
            val eh = h * 0.7f
            drawOval(colorHex(0xb5c7a1), Offset(w / 2 - ew / 2, h / 2 - eh / 2), Size(ew, eh))
            drawOval(colorHex(0x3f6b4a), Offset(w / 2 - ew / 2, h / 2 - eh / 2), Size(ew, eh), style = Stroke(max(1f, h * 0.03f)))
            val pw = h * 0.3f
            val ph = h * 0.42f
            val pc = Offset(w / 2, h / 2 + h * 0.05f)
            drawPath(usProfile(Rect(pc.x - pw / 2, pc.y - ph / 2, pc.x + pw / 2, pc.y + ph / 2)), colorHex(0x3f6b4a).opacity(0.75f))
        }
        val corner = luFont(h * 0.24f)
        for (al in listOf(Alignment.TopStart, Alignment.TopEnd, Alignment.BottomStart, Alignment.BottomEnd)) {
            Box(Modifier.fillMaxSize().padding(horizontal = (h * 0.15f).dp, vertical = (h * 0.1f).dp), contentAlignment = al) {
                LuText(n, corner, colorHex(0x2d5238), maxLines = 1)
            }
        }
        if (showValue) {
            LuText(kind.label, luFont(h * 0.32f), colorHex(0x1f3d29), maxLines = 1,
                modifier = Modifier
                    .offset(x = (-w * 0.27f).dp)
                    .drawBehind { drawRoundRect(Color.White.opacity(0.75f), cornerRadius = CornerRadius(this.size.height / 2)) }
                    .padding(horizontal = (h * 0.08f).dp))
        }
    }
}

/** A simple head-and-shoulders profile facing left, for coins and bills. */
internal fun usProfile(r: Rect): Path {
    val w = r.width
    val h = r.height
    fun x(f: Float) = r.left + f * w
    fun y(f: Float) = r.top + f * h
    return Path().apply {
        moveTo(x(0.55f), y(0.02f))
        cubicTo(x(0.82f), y(0.0f), x(1.0f), y(0.18f), x(0.96f), y(0.38f))
        cubicTo(x(0.94f), y(0.56f), x(0.84f), y(0.66f), x(0.72f), y(0.70f))
        lineTo(x(0.78f), y(0.80f))
        cubicTo(x(0.92f), y(0.86f), x(1.0f), y(0.92f), x(1.0f), y(1.0f))
        lineTo(x(0.0f), y(1.0f))
        cubicTo(x(0.04f), y(0.9f), x(0.2f), y(0.84f), x(0.36f), y(0.80f))
        lineTo(x(0.36f), y(0.70f))
        cubicTo(x(0.26f), y(0.68f), x(0.18f), y(0.64f), x(0.16f), y(0.56f))
        lineTo(x(0.06f), y(0.50f))
        lineTo(x(0.16f), y(0.44f))
        lineTo(x(0.08f), y(0.34f))
        cubicTo(x(0.12f), y(0.12f), x(0.3f), y(0.03f), x(0.55f), y(0.02f))
        close()
    }
}

/** The emblem for a coin (MarketCoinArt.swift `USCoinEmblem`), in rect `r`. */
internal fun usCoinEmblem(kind: USMoney, r: Rect): Path {
    fun px(x: Float) = r.left + x * r.width
    fun py(y: Float) = r.top + y * r.height
    val p = Path()
    when (kind) {
        USMoney.penny -> {   // the union shield: a top bar over a shield of stripes
            p.addRect(Rect(px(0.12f), py(0.08f), px(0.12f) + r.width * 0.76f, py(0.08f) + r.height * 0.2f))
            val n = 6
            for (i in 0 until n) {
                val x0 = 0.12f + i * 0.76f / n
                val w = 0.76f / n * 0.62f
                val mid = x0 + w / 2
                val bottom = 0.92f - (abs(mid - 0.5f) / 0.38f).toDouble().pow(2.0).toFloat() * 0.34f
                p.addRect(Rect(px(x0), py(0.3f), px(x0) + r.width * w, py(0.3f) + r.height * (bottom - 0.3f)))
            }
        }
        USMoney.nickel -> {  // Monticello: steps, columns, a pediment and a dome
            fun rect(x: Float, y: Float, w: Float, h: Float) = p.addRect(Rect(px(x), py(y), px(x) + r.width * w, py(y) + r.height * h))
            rect(0.04f, 0.84f, 0.92f, 0.1f)
            rect(0.1f, 0.76f, 0.8f, 0.07f)
            for (i in 0 until 4) { val x = 0.24f + i * 0.16f; rect(x - 0.035f, 0.5f, 0.07f, 0.26f) }
            rect(0.14f, 0.44f, 0.72f, 0.06f)
            p.moveTo(px(0.12f), py(0.44f)); p.lineTo(px(0.5f), py(0.3f)); p.lineTo(px(0.88f), py(0.44f)); p.close()
            rect(0.34f, 0.24f, 0.32f, 0.07f)
            p.moveTo(px(0.34f), py(0.25f))
            p.quadraticTo(px(0.5f), py(-0.02f), px(0.66f), py(0.25f))
            p.close()
        }
        USMoney.dime -> {    // the torch: a tapering handle, a cup, and a flame
            p.moveTo(px(0.42f), py(0.42f)); p.lineTo(px(0.58f), py(0.42f))
            p.lineTo(px(0.54f), py(0.96f)); p.lineTo(px(0.46f), py(0.96f)); p.close()
            p.addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(px(0.32f), py(0.34f), px(0.32f) + r.width * 0.36f, py(0.34f) + r.height * 0.1f),
                CornerRadius(2f, 2f)))
            p.moveTo(px(0.5f), py(0.02f))
            p.cubicTo(px(0.78f), py(0.18f), px(0.72f), py(0.33f), px(0.5f), py(0.33f))
            p.cubicTo(px(0.28f), py(0.33f), px(0.3f), py(0.16f), px(0.5f), py(0.02f))
            p.close()
        }
        else -> {            // Washington's head (facing left), the quarter's obverse
            p.addPath(usProfile(Rect(px(0.18f), py(0.04f), px(0.18f) + r.width * 0.64f, py(0.04f) + r.height * 0.84f)))
            p.addOval(Rect(px(0.68f), py(0.34f), px(0.68f) + r.width * 0.16f, py(0.34f) + r.height * 0.14f))
        }
    }
    return p
}

// MARK: - Drag helper

/**
 * Something a child can drag onto a target (or just tap) — `MarketDraggable`. Points are in ROOT
 * pixels (the drop targets report `boundsInRoot`). `drop` gets the release point and says whether it
 * landed (then it snaps home invisibly); otherwise it springs back.
 */
@Composable
internal fun MarketDraggable(
    enabled: Boolean,
    label: String,
    onDrag: (Offset?) -> Unit = {},
    drop: (Offset) -> Boolean,
    tap: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val drag = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var lifted by remember { mutableStateOf(false) }
    val lift by animateFloatAsState(if (lifted) 1f else 0f, swiftSpring(0.3, 0.8), label = "lift")
    val origin = remember { arrayOf(Offset.Zero) }
    val scope = rememberCoroutineScope()
    // Read inside the long-lived gesture lambda: always the newest values.
    val cur = remember { arrayOfNulls<Any>(4) }
    cur[0] = enabled; cur[1] = onDrag; cur[2] = drop; cur[3] = tap
    @Suppress("UNCHECKED_CAST")
    Box(
        modifier
            .zIndex(if (lifted) 10f else 0f)
            .onGloballyPositioned { origin[0] = it.positionInRoot() }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = label
                onClick { if (cur[0] as Boolean) (cur[3] as () -> Unit)(); true }
            }
            .pointerInput(Unit) {
                val slop = 6.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var moved = false
                    var last = down.position
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull { it.id == down.id } ?: break
                        last = c.position
                        if (!c.pressed) break
                        val en = cur[0] as Boolean
                        if (!moved && (c.position - down.position).getDistance() > slop) moved = true
                        if (moved && en) {
                            if (!lifted) { lifted = true; Haptics.light() }
                            scope.launch { drag.snapTo(c.position - down.position) }
                            (cur[1] as (Offset?) -> Unit)(origin[0] + c.position)
                            c.consume()
                        }
                    }
                    if (lifted) {
                        (cur[1] as (Offset?) -> Unit)(null)
                        lifted = false
                        val ok = (cur[0] as Boolean) && (cur[2] as (Offset) -> Boolean)(origin[0] + last)
                        scope.launch {
                            if (ok) drag.snapTo(Offset.Zero)
                            else drag.animateTo(Offset.Zero, LudusMotion.anim(swiftSpring(0.35, 0.6)))
                        }
                    } else if (!moved && (cur[0] as Boolean)) {
                        (cur[3] as () -> Unit)()
                    }
                }
            }
            .graphicsLayer {
                translationX = drag.value.x
                translationY = drag.value.y
                val s = 1f + 0.15f * lift
                scaleX = s; scaleY = s
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.drawBehind {
            if (lift > 0.01f) {
                val k = density
                drawCircle(Color.Black.opacity(0.35f * lift * 0.5f), size.minDimension / 2 + 4 * k, Offset(size.width / 2, size.height / 2 + 6 * k))
            }
        }) { content() }
    }
}

/** Reports this view's bounds in root pixels (Swift `.marketFrame(name, in: space)`). */
internal fun Modifier.marketFrame(set: (Rect) -> Unit): Modifier = onGloballyPositioned { set(it.boundsInRoot()) }

/** Soft clouds for the outdoor Market scenes, drawn about `c` (points scope); w = the cloud's width. */
internal fun DrawScope.drawMarketCloud(c: Offset, w: Float, alpha: Float = 1f) {
    val col = Color.White.opacity(0.85f * alpha)
    // ZStack frame w × 0.6w; every piece centred on the frame, then offset.
    drawOval(col, Offset(c.x - w / 2, c.y + w * 0.06f - w * 0.18f), Size(w, w * 0.36f))
    drawCircle(col, w * 0.21f, Offset(c.x - w * 0.18f, c.y - w * 0.04f))
    drawCircle(col, w * 0.26f, Offset(c.x + w * 0.08f, c.y - w * 0.1f))
}

/** Distance helper. */
internal fun dist(a: Offset, b: Offset): Float = hypot(a.x - b.x, a.y - b.y)

/** Inflates a rect by `d` pixels each side. */
internal fun Rect.grow(d: Float): Rect = Rect(left - d, top - d, right + d, bottom + d)

/** Draw a list of pieces, each translated (points scope) — tiny helper. */
internal inline fun DrawScope.at(o: Offset, block: DrawScope.() -> Unit) = translate(o.x, o.y, block)

/** SwiftUI `ViewThatFits(in: .horizontal)`: the first option whose natural width fits. */
@Composable
internal fun ViewThatFitsH(vararg options: @Composable () -> Unit) {
    androidx.compose.ui.layout.SubcomposeLayout { c ->
        var chosen: androidx.compose.ui.layout.Placeable? = null
        for ((i, o) in options.withIndex()) {
            val ms = subcompose(i, o)
            val free = ms.map { it.measure(androidx.compose.ui.unit.Constraints()) }
            val w = free.maxOfOrNull { it.width } ?: 0
            if (w <= c.maxWidth || i == options.size - 1) {
                chosen = if (w <= c.maxWidth) free.firstOrNull() else subcompose("fit$i", o).firstOrNull()?.measure(c.copy(minWidth = 0))
                break
            }
        }
        val p = chosen
        val w = (p?.width ?: 0).coerceIn(c.minWidth, c.maxWidth)
        val h = (p?.height ?: 0).coerceIn(c.minHeight, c.maxHeight)
        layout(w, h) { p?.place((w - p.width) / 2, (h - p.height) / 2) }
    }
}

/** Negative padding at the bottom (SwiftUI `.padding(.bottom, -n)`): the view reports `n` points
 *  less height, so what follows overlaps its bottom. */
internal fun Modifier.negativeBottom(n: Float): Modifier = this.layout { m, c ->
    val p = m.measure(c)
    val cut = (n * density).toInt()
    layout(p.width, (p.height - cut).coerceAtLeast(0)) { p.place(0, 0) }
}

/** A child laid out at its own height that reports no height to its parent (SwiftUI `.overlay`). */
internal fun Modifier.overlayHeight(): Modifier = this.layout { m, c ->
    val p = m.measure(c.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
    layout(p.width, 0) { p.place(0, 0) }
}

/** A patience bar's fill (1 → 0) at time `now` (Main.now() seconds); full until the clock starts. */
internal fun patienceLeft(deadline: Double?, patience: Double, now: Double): Float {
    if (patience <= 0) return 0f
    val left = if (deadline == null) patience else max(0.0, deadline - now)
    return (left / patience).toFloat()
}
