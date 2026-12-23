package com.timpsonlyceum.ludus.games.market

import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.LudusDice
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.timpsonlyceum.ludus.core.AnswerMark
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.LibraryVoice
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusButton
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.fixedSize
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.luShade
import com.timpsonlyceum.ludus.core.mono
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.pressDip
import com.timpsonlyceum.ludus.core.rememberGameTime
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

// MARK: - The Fig Stall (Market · Money) — making change (FigStallView.swift)
//
// You keep a fruit stall on a sunny market street, with a queue of customers waiting their turn.
// A customer buys fruit and puts their money on the counter; you give the CHANGE by tapping coins
// (and later bills) out of the till into their purse. The count-up strip does it the way real
// cashiers do: start at the price and count UP to what they paid — pennies to the next round
// number, then a nickel, dimes, quarters, bills: "37… 38, 39, 40, 50!".
//
// Difficulty (continuous, `d`): paid with a nickel (I) → a dime → a quarter → a dollar → two
// fruits → $5 and $10 bills → $20 with three fruits. Helps leave per KIND of sale, never with a new
// one: the count-up strip fades (d 4–6) only on kinds at least 2 levels old, the coins' value
// badges (6–8) only on kinds 1.5 old; the customers' patience bar (from d 5.8, 45 s tightening to
// 20 s, running only once they've set their money down) and the fewest-pieces rule (7.5–9.5) only
// on kinds a level old.

internal data class FSFruit(val id: String, val emoji: String, val one: String, val lo: Int, val hi: Int, val basket: Boolean = false)

internal val fsFruits = listOf(
    FSFruit("fig", "", "fig", 1, 45),            // drawn (there's no fig emoji)
    FSFruit("lemon", "🍋", "lemon", 1, 60),
    FSFruit("banana", "🍌", "banana", 1, 60),
    FSFruit("apple", "🍎", "apple", 2, 95),
    FSFruit("pear", "🍐", "pear", 2, 95),
    FSFruit("orange", "🍊", "orange", 3, 95),
    FSFruit("peach", "🍑", "peach", 5, 95),
    FSFruit("cherries", "🍒", "bag of cherries", 40, 300),
    FSFruit("grapes", "🍇", "bunch of grapes", 50, 300),
    FSFruit("coconut", "🥥", "coconut", 100, 400),
    FSFruit("pineapple", "🍍", "pineapple", 150, 500),
    FSFruit("melon", "🍉", "melon", 150, 700),
    FSFruit("strawberries", "🍓", "basket of strawberries", 100, 600, basket = true),
    FSFruit("figBasket", "", "basket of figs", 300, 1000, basket = true),
    FSFruit("orangeBasket", "🍊", "basket of oranges", 400, 1000, basket = true),
    FSFruit("appleBasket", "🍎", "basket of apples", 400, 1000, basket = true),
)

private fun fsFruit(id: String): FSFruit = fsFruits.firstOrNull { it.id == id } ?: fsFruits[3]

/** `n` different fruits, one for each price, each price inside that fruit's band. */
private fun fsPick(prices: List<Int>): List<String> {
    val out = ArrayList<String>()
    for (p in prices) {
        val fits = fsFruits.filter { p >= it.lo && p <= it.hi && it.id !in out }
        out.add((fits.dicePick() ?: fsFruits.filter { it.id !in out }.dicePick()!!).id)
    }
    return out
}

// MARK: Counting up

/** The change in COUNT-UP order: the fewest pieces, smallest first. */
internal fun fsCountUp(change: Int, till: List<USMoney>): List<USMoney> = usFewest(change, till).sorted()

/** The checkpoints a cashier says counting up from `price`: where each kind of piece finishes. */
internal fun fsCheckpoints(price: Int, plan: List<USMoney>): List<Int> {
    val out = ArrayList<Int>()
    var run = price
    plan.forEachIndexed { i, k ->
        run += k.cents
        if (i == plan.size - 1 || plan[i + 1] != k) out.add(run)
    }
    return out
}

// MARK: Sales

private data class FSSale(
    val items: List<Pair<String, Int>>,   // (fruit, price)
    val paid: List<USMoney>,              // what the customer hands over
    val till: List<USMoney>,              // the compartments you can give change from
    var kind: Int = 0,                    // which kind of sale (the tier)
    var age: Double = 9.0,                // how long (in d) this kind has been around
    var showTrack: Boolean = true,
    var showValues: Boolean = true,
    var fewest: Boolean = false,          // must give the fewest pieces
) {
    val total: Int get() = items.sumOf { it.second }
    val paidSum: Int get() = paid.sumOf { it.cents }
    val change: Int get() = paidSum - total
    val plan: List<USMoney> get() = fsCountUp(change, till)
    val checkpoints: List<Int> get() = fsCheckpoints(total, plan)
}

private val fsTiers = listOf(1.0, 2.0, 3.0, 4.0, 5.2, 6.4, 7.8)

private fun fsSale(m: ArcadeModel): FSSale {
    val coinsTill = USMoney.coins
    val k = m.tier(fsTiers, keep = 0.08)
    val s: FSSale = when (k) {
        0 -> {
            val p = rnd(max(1, 4 - m.rampInt(1, 3, to = 2.0)), 4)
            FSSale(listOf(fsPick(listOf(p))[0] to p), listOf(USMoney.nickel), listOf(USMoney.penny))
        }
        1 -> {
            val p = rnd(m.rampInt(5, 2, from = 2.0, to = 3.0), 9)
            FSSale(listOf(fsPick(listOf(p))[0] to p), listOf(USMoney.dime), listOf(USMoney.penny, USMoney.nickel))
        }
        2 -> {
            val p = rnd(m.rampInt(15, 5, from = 3.0, to = 4.0), 24)
            FSSale(listOf(fsPick(listOf(p))[0] to p), listOf(USMoney.quarter), listOf(USMoney.penny, USMoney.nickel, USMoney.dime))
        }
        3 -> {
            val p = rnd(m.rampInt(50, 10, from = 4.0, to = 5.5), 95)
            FSSale(listOf(fsPick(listOf(p))[0] to p), listOf(USMoney.one), coinsTill)
        }
        4 -> {
            val a = rnd(10, 45)
            val b = rnd(10, 95 - a)
            FSSale(fsPick(listOf(a, b)).zip(listOf(a, b)), listOf(USMoney.one), coinsTill)
        }
        5 -> {
            val bill = if (m.d > 7.5 && LudusDice.coin()) USMoney.ten else USMoney.five
            val p = 5 * rnd(21, if (bill == USMoney.five) 95 else 190)
            FSSale(listOf(fsPick(listOf(p))[0] to p), listOf(bill),
                listOf(USMoney.penny, USMoney.nickel, USMoney.dime, USMoney.quarter, USMoney.one, USMoney.five))
        }
        else -> {
            val ps = (0 until 3).map { 5 * rnd(15, m.rampInt(80, 120, from = 8.0, to = 10.0)) }
            FSSale(fsPick(ps).zip(ps), listOf(USMoney.twenty),
                listOf(USMoney.penny, USMoney.nickel, USMoney.dime, USMoney.quarter, USMoney.one, USMoney.five, USMoney.ten))
        }
    }
    // Helps leave per kind, never while that kind is new.
    val age = m.d - fsTiers[k]
    s.kind = k; s.age = age
    s.showTrack = k == 0 || m.d < 3 || age < 2 || !m.chance(1.0, from = 4.0, to = 6.0)
    s.showValues = k == 0 || m.d < 3 || age < 1.5 || !m.chance(1.0, from = 6.0, to = 8.0)
    s.fewest = k >= 3 && age >= 1 && m.chance(1.0, from = 7.5, to = 9.5)
    return s
}

// MARK: Customers

private data class FSCustomer(val face: String, val tunic: Int, val yay: String)

private val fsCustomers = listOf(
    FSCustomer("👵", 0x7a6bc4, "Thank you, dear!"),
    FSCustomer("🐻", 0x3f8f6a, "Yum yum! Thanks!"),
    FSCustomer("🦊", 0xd0603a, "Perfect change!"),
    FSCustomer("🐵", 0xd9a33a, "Ooh-ooh! Thanks!"),
    FSCustomer("🐰", 0x5f8fd0, "Hop-hop, hooray!"),
    FSCustomer("🐸", 0xa64d79, "Ribbit! Thank you!"),
    FSCustomer("👴", 0x6d7f3a, "Grazie, friend!"),
    FSCustomer("🐼", 0xc4553f, "Bamboo-tiful!"),
    FSCustomer("👧", 0x3d79a6, "Yay! Thank you!"),
    FSCustomer("🦁", 0x8a4fb0, "A roaring good job!"),
)

// MARK: - Model

private class FigStallModel : ArcadeModel(GameID.figStall.rawValue) {
    enum class Stage { giving, done }
    enum class Mood { waiting, happy, cross }

    var sale by mutableStateOf(FSSale(listOf("fig" to 3), listOf(USMoney.nickel), listOf(USMoney.penny)))
    var customer by mutableStateOf(fsCustomers[0])
    var queue by mutableStateOf(fsCustomers.diceShuffled().take(3))
    var served by mutableIntStateOf(0)
    var given by mutableStateOf(listOf<USMoney>())
    var stage by mutableStateOf(Stage.giving)
    var mood by mutableStateOf(Mood.waiting)
    var serial by mutableIntStateOf(0)
    var reveal by mutableStateOf(false)
    var note by mutableStateOf("")
    var sparks by mutableIntStateOf(0)
    var deadline by mutableStateOf<Double?>(null)
    var patience by mutableDoubleStateOf(0.0)

    /** About 75 s a level for a child: ~8 s a sale at I → 15–25 s by VI: 6, then 4 from IV (50–80 s). */
    override fun perLevel(level: Int): Int = if (level <= 3) 6 else 4

    val givenSum: Int get() = given.sumOf { it.cents }
    val needsDone: Boolean get() = !sale.showTrack || sale.fewest

    override fun onBegin() {
        if (LudusDebug.has("LUDUS_SELFCHECK") || LudusDebug.has("LUDUS_SELFTEST")) selfTest()
        served = 0
        next()
    }

    fun next() {
        // The next in the queue steps up; a new face joins the back.
        val q = queue.toMutableList()
        val c = if (q.isEmpty()) fsCustomers.dicePick()!! else q.removeAt(0)
        customer = c
        var add = fsCustomers.dicePick()!!
        while (add == c || add in q) add = fsCustomers.dicePick()!!
        q.add(add)
        queue = q
        sale = fsSale(this)
        given = emptyList(); stage = Stage.giving; mood = Mood.waiting; reveal = false; note = ""
        serial += 1
        // Patience only from d 5.8, and never on a kind of sale that is still new.
        patience = if (d < 5.8 || sale.age < 1) 0.0 else paced(ramp(45.0, 20.0, from = 5.8, to = 10.0))   // relaxed timing: 1.5×
        deadline = null
        val s = serial
        countPending = null        // a stale count from the last sale is never said over this one
        if (d < 3) {
            // Said exactly as the bubble shows it.
            LibraryVoice.say("$order Here's ${sale.paidSum} cents.")
        }
        // The customer's patience runs only once they've walked up and set their money down.
        Main.after(1.2) { startClock(s) }
    }

    /** What the customer asks for, as the bubble shows it: "One fig, please!", "These, please!" */
    val order: String
        get() = if (sale.items.size != 1) "These, please!" else "One ${fsFruit(sale.items[0].first).one}, please!"

    /** Starts the patience bar for sale `s` (it sits full until now). */
    private fun startClock(s: Int) {
        if (serial != s || stage != Stage.giving || phase != Phase.playing || patience <= 0) return
        deadline = Main.now() + patience
        Main.after(patience) {
            if (serial != s || stage != Stage.giving || phase != Phase.playing) return@after
            note = "Too slow! The change was ${usMoney(sale.change)}."
            resolve(false)
        }
    }

    fun give(k: USMoney) {
        if (phase != Phase.playing || stage != Stage.giving) return
        given = given + k
        Sfx.play(SfxKind.coin, 0.7f); Haptics.tap(0.45)
        // Count up out loud, the cashier's way — "38… 39… 40… 50!" — right up to the last piece.
        if (givenSum <= sale.change && d < 3.5 && sale.showTrack) {
            val v = sale.total + givenSum
            sayCount((if (v < 100) "$v" else usMoney(v)) + (if (givenSum == sale.change) "!" else ""))
        }
        if (givenSum > sale.change) {
            note = "Too much! The change is ${usMoney(sale.change)}."
            resolve(false)
        } else if (givenSum == sale.change && !needsDone) {
            resolve(true)
        }
    }

    /** Says a running total without cutting the one being said: a tap made while a number is
     *  still being spoken waits, and only the newest waiting total is said next. */
    private var countSpeaking = false
    private var countPending: String? = null
    private fun sayCount(s: String) {
        if (countSpeaking) { countPending = s; return }
        countSpeaking = true
        LibraryVoice.say(s) {
            countSpeaking = false
            countPending?.let { p -> countPending = null; sayCount(p) }
        }
    }

    /** Tap the purse: take the last piece back. */
    fun takeBack() {
        if (phase != Phase.playing || stage != Stage.giving || given.isEmpty()) return
        given = given.dropLast(1); Sfx.play(SfxKind.tick); Haptics.light()
    }

    fun done() {
        if (phase != Phase.playing || stage != Stage.giving) return
        if (givenSum != sale.change) {
            note = if (givenSum < sale.change) "Not enough! The change is ${usMoney(sale.change)}."
            else "Too much! The change is ${usMoney(sale.change)}."
            resolve(false)
        } else if (sale.fewest && given.size > sale.plan.size) {
            note = "Right amount — but use fewer coins!"
            resolve(false)
        } else {
            resolve(true)
        }
    }

    private fun resolve(right: Boolean) {
        stage = Stage.done; deadline = null
        if (right) {
            mood = Mood.happy; sparks += 1; served += 1
            Sfx.play(SfxKind.sparkle, 0.5f)
            hit()
        } else {
            mood = Mood.cross; reveal = true
            miss(delay = 3.4)
        }
        val s = serial
        // A little longer after a counted-aloud win, so "…40, 50!" finishes before the next order.
        val counted = d < 3.5 && sale.showTrack
        Main.after(if (right) (if (counted) 1.9 else 1.3) else 3.6) {
            if (serial == s && phase == Phase.playing && !dying) next()
        }
    }

    // One piece per call, counting UP as a cashier does (smallest first). A wrong round grabs a
    // piece bigger than what's left, or gives up short.
    private var botSerial = -1
    private var botGood = true
    override fun botAct(correct: Boolean) {
        if (stage != Stage.giving) return
        if (botSerial != serial) { botSerial = serial; botGood = correct }
        val left = sale.change - givenSum
        if (left == 0) { done(); return }
        if (!botGood) {
            val big = sale.till.firstOrNull { it.cents > left }
            if (big != null) give(big) else done()
            return
        }
        give(fsCountUp(left, sale.till).first())
    }

    private fun selfTest() {
        val errs = ArrayList<String>()
        marketSweep(this) {
            val s = fsSale(this)
            if (s.change <= 0) errs.add("change ${s.change} paid ${s.paidSum} total ${s.total}")
            if (s.items.any { it.second <= 0 }) errs.add("price")
            if (s.till.all { it.cents > s.change }) errs.add("till can't make ${s.change}")
            if (s.items.map { it.first }.toSet().size != s.items.size) errs.add("same fruit twice")
            for (it in s.items) {
                val f = fsFruit(it.first)
                if (it.second < f.lo || it.second > f.hi) errs.add("${f.one} at ${usMoney(it.second)} outside its band")
            }
            val plan = s.plan
            if (plan.sumOf { it.cents } != s.change) errs.add("plan sum")
            if (plan.any { it !in s.till }) errs.add("plan off till")
            if (plan != plan.sorted()) errs.add("plan not ascending")
            val cp = s.checkpoints
            if (cp.lastOrNull() != s.paidSum) errs.add("last checkpoint ${cp.lastOrNull() ?: -1} ≠ paid ${s.paidSum}")
            if (cp.zipWithNext().any { (a, b) -> a >= b } || (cp.firstOrNull() ?: 0) <= s.total) errs.add("checkpoints not rising")
            if (cp.drop(1).any { it % 5 != 0 } || (plan.firstOrNull() != USMoney.penny && cp.any { it % 5 != 0 })) errs.add("checkpoint not round $cp")
            if (s.age < 1.5 && !s.showValues) errs.add("badges gone on a new kind")
            if (s.age < 2 && !s.showTrack) errs.add("strip gone on a new kind")
        }
        if (fsCheckpoints(37, fsCountUp(13, USMoney.coins)) != listOf(40, 50)) errs.add("37→50")
        if (fsCheckpoints(60, fsCountUp(40, USMoney.coins)) != listOf(65, 75, 100)) errs.add("60→100")
        if (fsCheckpoints(345, fsCountUp(155, listOf(USMoney.penny, USMoney.nickel, USMoney.dime, USMoney.quarter, USMoney.one, USMoney.five))) != listOf(350, 400, 500)) errs.add("3.45→5")
        marketLog("FIGSTALL SELFTEST: ${if (errs.isEmpty()) "OK" else "${errs.size} errors ${errs.toSet().take(8)}"}")
    }
}

// MARK: - Scene

/** A sunny market street: sky, terracotta roofs and columns, and the stall's striped awning. */
@Composable
private fun FSStreet() {
    PtCanvas(Modifier.fillMaxSize()) { sz ->
        val w = sz.width
        val h = sz.height
        drawRect(Brush.verticalGradient(listOf(colorHex(0x7cc3ea), colorHex(0xcfe9f2)), 0f, h), Offset.Zero, sz)
        drawMarketCloud(Offset(w * 0.2f, h * 0.16f), 130f)
        drawMarketCloud(Offset(w * 0.8f, h * 0.11f), 90f)
        // Houses across the street — tall, so the town fills the sky (the horizon sits at 32%).
        val horizon = h * 0.32f
        val roofs = listOf(0xb5532e, 0xa4482a, 0xc0603a, 0xa94f2c, 0xb85a32)
        val walls = listOf(0xf1d9a8, 0xe8c48e, 0xf4e2bd, 0xdcb684, 0xefd09e)
        val hs = listOf(170f, 215f, 150f, 200f, 182f)
        val hw = w / 5
        for (i in 0 until 5) {
            val hh = max(60f, min(horizon - 10, hs[i]))
            val x0 = i * hw
            val top = horizon - hh
            val roof = Path().apply { moveTo(x0 - 4, top + 28); lineTo(x0 + hw / 2, top); lineTo(x0 + hw + 4, top + 28); close() }
            drawPath(roof, colorHex(roofs[i]))
            val wallTop = top + 28
            val wallH = hh - 28
            drawRect(colorHex(walls[i]), Offset(x0, wallTop), Size(hw, wallH))
            clipRectPt(x0, wallTop, hw, wallH) {
                for (r in 0 until 3) for (c in 0 until 2) {
                    val wx = x0 + hw / 2 - 21 + c * 28
                    val wy = wallTop + 14 + r * 34
                    drawRoundRect(colorHex(0x6b4a2e).opacity(0.7f), Offset(wx, wy), Size(14f, 20f), CornerRadius(3f))
                }
            }
        }
        // The street (a darker kerb along the far side)
        drawRect(colorHex(0x9a7f5a), Offset(0f, horizon), Size(w, 6f))
        drawRect(Brush.verticalGradient(listOf(colorHex(0xc9b08a), colorHex(0xa88d68)), horizon + 6, h), Offset(0f, horizon + 6), Size(w, h - horizon - 6))
        // Awning (its shadow first)
        val sw = w / 8
        for (pass in 0 until 2) {
            val dy = if (pass == 0) 3f else 0f
            for (i in 0 until 8) {
                val col = if (pass == 0) Color.Black.opacity(0.12f) else colorHex(if (i % 2 == 0) 0xd9473a else 0xfaf1dc)
                drawRect(col, Offset(i * sw, dy), Size(sw + 0.5f, 70f))
                val sc = Path().apply {
                    moveTo(i * sw, 70f + dy); lineTo(i * sw + sw, 70f + dy)
                    quadraticTo(i * sw + sw / 2, 70f + 36f + dy, i * sw, 70f + dy)
                }
                drawPath(sc, col)
            }
        }
    }
}

private inline fun androidx.compose.ui.graphics.drawscope.DrawScope.clipRectPt(x: Float, y: Float, w: Float, h: Float,
                                                                                 block: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) =
    clipRect(x, y, x + w, y + h, block = block)

// MARK: - Pieces

/** A fruit picture — the emoji (or a drawn fig); baskets show three in a little basket. */
@Composable
internal fun FSFruitIcon(id: String, size: Float = 40f, modifier: Modifier = Modifier) {
    val f = fsFruit(id)
    if (f.basket) {
        Box(modifier.size(size.dp), contentAlignment = Alignment.BottomCenter) {
            Row(Modifier.offset(y = (-size * 0.4f).dp), horizontalArrangement = Arrangement.spacedBy((-size * 0.14f).dp)) {
                repeat(3) { FSSingle(f, size * 0.44f) }
            }
            LuText("🧺", sysFont(size * 0.74f))
        }
    } else {
        FSSingle(f, size, modifier)
    }
}

@Composable
private fun FSSingle(f: FSFruit, size: Float, modifier: Modifier = Modifier) {
    if (f.emoji.isEmpty()) {
        PtCanvas(modifier.size(size.dp)) {
            val c = Offset(size / 2, size / 2)
            val bc = Offset(c.x, c.y + size * 0.1f)
            val r = size * 0.37f
            drawCircle(Brush.radialGradient(0f to colorHex(0xa86bb8), (1f / (size * 0.45f)) to colorHex(0xa86bb8), 1f to colorHex(0x5b2a6e),
                center = Offset(bc.x - r + size * 0.74f * 0.35f, bc.y - r + size * 0.74f * 0.35f), radius = size * 0.45f), r, bc)
            drawOval(colorHex(0x6e3482), Offset(c.x - size * 0.17f, c.y - size * 0.16f - size * 0.21f), Size(size * 0.34f, size * 0.42f))
            val st = Offset(c.x + size * 0.02f, c.y - size * 0.4f)
            rotate(15f, st) {
                drawRoundRect(colorHex(0x6a9a3a), Offset(st.x - size * 0.045f, st.y - size * 0.1f), Size(size * 0.09f, size * 0.2f), CornerRadius(size * 0.045f))
            }
        }
    } else {
        Box(modifier.size(size.dp), contentAlignment = Alignment.Center) { LuText(f.emoji, sysFont(size * 0.86f), maxLines = 1) }
    }
}

/** The top of the stall: its hanging sign (with the day's tally), the queue and the fruit crates. */
@Composable
private fun FSStallTop(model: FigStallModel, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val h = maxHeight.value
        Box(Modifier.fillMaxSize()) {
            if (h > 170) Box(Modifier.align(Alignment.TopCenter).padding(top = 4.dp)) { FSSign(model) }
            if (h > 90) {
                Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.Bottom) {
                    FSQueue(model)
                    Spacer(Modifier.weight(1f).widthIn(min = 8.dp))
                    FSCrates()
                }
            }
        }
    }
}

@Composable
private fun FSSign(model: FigStallModel) {
    Column(
        Modifier
            .dropShadow(RoundedCornerShape(8.dp), Color.Black.opacity(0.3f), 4.dp, y = 3.dp)
            .drawBehind {
                val k = density
                drawRoundRect(Brush.verticalGradient(listOf(colorHex(0x8a5a30), colorHex(0x5e3a1c))), cornerRadius = CornerRadius(8 * k))
                drawRoundRect(colorHex(0xc9a46a), Offset(1.25f * k, 1.25f * k), Size(size.width - 2.5f * k, size.height - 2.5f * k),
                    CornerRadius(6.75f * k), style = Stroke(2.5f * k))
            }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            FSFruitIcon("fig", 26f)
            LuText("THE FIG STALL", luSerif(20f, FontWeight.Black).tracking(1.5f), colorHex(0xfdf3d7), maxLines = 1)
            FSFruitIcon("fig", 26f)
        }
        LuText(if (model.served == 0) "Open for business!" else "Customers served: ${model.served}", luFont(13f, Heavy),
            colorHex(0xf3d9b0).opacity(0.9f), maxLines = 1)
    }
}

@Composable
private fun FSPost() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(12.dp).drawBehind { drawCircle(colorHex(Lu.gold)) })
        Box(Modifier.size(5.dp, 26.dp).drawBehind { drawRect(colorHex(0xb8902e)) })
        Box(Modifier.size(20.dp, 5.dp).drawBehind { drawRoundRect(colorHex(0x8a6a1e), cornerRadius = CornerRadius(size.height / 2)) })
    }
}

/** The queue: the next customer first (nearest the counter), the rest behind, a little smaller. */
@Composable
private fun FSQueue(model: FigStallModel) {
    Box {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
            model.queue.forEachIndexed { i, c ->
                key(c.face) {
                    val k = listOf(0.6f, 0.52f, 0.45f)[min(i, 2)]
                    val kk by animateFloatAsState(k, swiftSpring(0.5, 0.8), label = "q")
                    val enter = remember { Animatable(if (model.serial > 0 && i == model.queue.size - 1) 0f else 1f) }
                    LaunchedEffect(Unit) { enter.animateTo(1f, swiftSpring(0.5, 0.8)) }
                    Column(Modifier.zIndex((10 - i).toFloat()).graphicsLayer {
                        translationX = (1 - enter.value) * 60 * density
                        alpha = enter.value.coerceIn(0f, 1f)
                    }, horizontalAlignment = Alignment.CenterHorizontally) {
                        if (i == 0) {
                            LuText("NEXT", luFont(11f, Heavy).tracking(1.5f), colorHex(Lu.inkDark), maxLines = 1,
                                modifier = Modifier.drawBehind { drawRoundRect(colorHex(0xfdf3d7), cornerRadius = CornerRadius(size.height / 2)) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                        Box(Modifier.size((130 * kk).dp, (150 * kk).dp), contentAlignment = Alignment.Center) {
                            Box(Modifier.requiredSize(130.dp, 150.dp).graphicsLayer { scaleX = kk; scaleY = kk }) {
                                FSCustomerView(c, FigStallModel.Mood.waiting, model.phase == ArcadeModel.Phase.playing)
                            }
                        }
                    }
                }
            }
        }
        // A rope line in front of the queue, on two brass posts.
        Box(Modifier.matchParentSize()) {
            Box(Modifier.align(Alignment.BottomCenter).offset(y = 4.dp).fillMaxWidth().height(44.dp)) {
                Box(Modifier.align(Alignment.Center).offset(y = (-14).dp).padding(horizontal = 6.dp).fillMaxWidth().height(6.dp)
                    .drawBehind { drawRoundRect(colorHex(0xa8322c), cornerRadius = CornerRadius(size.height / 2)) })
                Box(Modifier.align(Alignment.CenterStart)) { FSPost() }
                Box(Modifier.align(Alignment.CenterEnd)) { FSPost() }
            }
        }
    }
}

/** Wooden crates heaped with fruit, stacked two and one. */
@Composable
private fun FSCrates() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy((-4).dp)) {
        FSCrate(listOf("🍊", "🍊", "🍊"))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FSCrate(listOf("🍎", "🍎", "🍎"))
            FSCrate(listOf("fig", "fig", "fig"))
        }
    }
}

@Composable
private fun FSCrate(fruit: List<String>) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy((-12).dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy((-8).dp), verticalAlignment = Alignment.CenterVertically) {
            for (f in fruit) if (f == "fig") FSFruitIcon("fig", 26f) else LuText(f, sysFont(22f), maxLines = 1)
        }
        PtCanvas(Modifier.size(66.dp, 28.dp).zIndex(1f)) {
            drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xc48a4c), colorHex(0x8d5a2e)), 0f, 28f), Offset.Zero, Size(66f, 28f), CornerRadius(3f))
            // Two slats, 5 apart, centred.
            drawRect(colorHex(0x6e4524).opacity(0.7f), Offset(4f, 14f - 2.5f - 2f), Size(58f, 2f))
            drawRect(colorHex(0x6e4524).opacity(0.7f), Offset(4f, 14f + 2.5f), Size(58f, 2f))
            drawRoundRect(colorHex(0x5a3519), Offset.Zero, Size(66f, 28f), CornerRadius(3f), style = Stroke(2f))
        }
    }
}

/** The customer: a face over a tunic, arms resting on the counter (a 130 × 150 box). */
@Composable
private fun FSCustomerView(c: FSCustomer, mood: FigStallModel.Mood, playing: Boolean, modifier: Modifier = Modifier) {
    // The idle bob (SwiftUI easeInOut 1.1 s, autoreversing), on the game clock: still while paused.
    val clock = rememberGameTime(!playing, fps = 30.0)
    val bob = object { val value: Float get() = ((1 - kotlin.math.cos(clock.value * Math.PI / 1.1)) / 2).toFloat() }
    val happy by animateFloatAsState(if (mood == FigStallModel.Mood.happy) 1f else 0f, swiftSpring(0.3, 0.45), label = "happy")
    val cross by animateFloatAsState(if (mood == FigStallModel.Mood.cross) 1f else 0f, swiftSpring(0.3, 0.45), label = "cross")
    val badge = remember { arrayOf("😍") }
    if (mood != FigStallModel.Mood.waiting) badge[0] = if (mood == FigStallModel.Mood.happy) "😍" else "😠"
    val shown by animateFloatAsState(if (mood != FigStallModel.Mood.waiting) 1f else 0f, swiftSpring(0.3, 0.45), label = "badge")
    Box(modifier.size(130.dp, 150.dp).graphicsLayer { translationX = marketShake(cross) * density }, contentAlignment = Alignment.Center) {
        PtCanvas(Modifier.size(130.dp, 150.dp)) {
            val tl = Offset(65f - 60f, 75f + 52f - 45f)
            drawPath(fsTunic(Rect(tl, Size(120f, 90f))), Brush.verticalGradient(listOf(luShade(c.tunic, 25), luShade(c.tunic, -30)), tl.y, tl.y + 90))
            drawRoundRect(colorHex(0xdcb48c), Offset(65f - 33f, 75f + 44f - 4f), Size(66f, 8f), CornerRadius(4f))
        }
        LuText(c.face, sysFont(84f), maxLines = 1, modifier = Modifier.graphicsLayer {
            translationY = (-18f - 3f * bob.value) * density
            rotationZ = -8f * happy
        })
        if (shown > 0.01f) {
            LuText(badge[0], sysFont(30f), maxLines = 1, modifier = Modifier.offset(46.dp, (-54).dp).graphicsLayer {
                scaleX = shown; scaleY = shown; alpha = shown.coerceIn(0f, 1f)
            })
        }
    }
}

private fun fsTunic(r: Rect): Path = Path().apply {
    val mx = r.center.x
    moveTo(mx - r.width * 0.2f, r.top)
    lineTo(mx + r.width * 0.2f, r.top)
    quadraticTo(r.right - 6, r.top, r.right, r.top + r.height * 0.35f)
    lineTo(r.right - 8, r.bottom)
    lineTo(r.left + 8, r.bottom)
    lineTo(r.left, r.top + r.height * 0.35f)
    quadraticTo(r.left + 6, r.top, mx - r.width * 0.2f, r.top)
    close()
}

/** A leather purse, open: the change you give lands in it (150 × 84). */
@Composable
private fun FSPurse(given: List<USMoney>, showValues: Boolean) {
    Box(Modifier.size(150.dp, 84.dp)) {
        PtCanvas(Modifier.size(150.dp, 84.dp)) {
            val p = fsPurseShape(Rect(0f, 0f, 150f, 84f))
            drawPath(p, Brush.verticalGradient(listOf(colorHex(0x9a5b2e), colorHex(0x6a3a18)), 0f, 84f))
            drawPath(p, colorHex(0x3f210c), style = Stroke(3f))
            drawOval(colorHex(0x2c160a), Offset(14f, 2f), Size(122f, 22f))
            // The gold kiss-lock frame, sprung open
            rotate(-14f, Offset(68f, 10f)) {
                drawPath(fsClasp(Rect(8f, -10f, 68f, 10f)), colorHex(Lu.gold), style = Stroke(4f, cap = StrokeCap.Round))
            }
            rotate(14f, Offset(82f, 10f)) {
                scale(-1f, 1f, Offset(112f, 0f)) {
                    drawPath(fsClasp(Rect(82f, -10f, 142f, 10f)), colorHex(Lu.gold), style = Stroke(4f, cap = StrokeCap.Round))
                }
            }
        }
        if (given.isEmpty()) {
            LuText("CHANGE", luFont(13f, Heavy).tracking(2f), colorHex(0xf3d9b0).opacity(0.7f), maxLines = 1,
                modifier = Modifier.align(Alignment.TopCenter).offset(y = 44.dp))
        }
        // Bills three to a row and coins six, so a fistful of change stays inside the purse.
        val rows = ArrayList<List<Int>>()
        for (bills in listOf(true, false)) {
            val idx = given.indices.filter { given[it].isBill == bills }
            val cols = if (bills) 3 else 6
            for (r in idx.indices step cols) rows.add(idx.subList(r, min(idx.size, r + cols)))
        }
        Column(Modifier.align(Alignment.TopCenter).offset(y = (-14).dp).overlayHeight(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy((-10).dp)) {
            for (row in rows) {
                Row(horizontalArrangement = Arrangement.spacedBy((-8).dp), verticalAlignment = Alignment.CenterVertically) {
                    for (i in row) key(i) {
                        val a = remember { Animatable(0f) }
                        LaunchedEffect(Unit) { a.animateTo(1f, swiftSpring(0.3, 0.65)) }
                        USMoneyView(given[i], if (given[i].isBill) 22f else 34f, showValues, Modifier.graphicsLayer {
                            translationY = (1 - a.value) * 30 * density; alpha = a.value.coerceIn(0f, 1f)
                        })
                    }
                }
            }
        }
    }
}

/** Half of a purse's clasp: an arc ending in a little ball. */
private fun fsClasp(r: Rect): Path = Path().apply {
    moveTo(r.left, r.bottom)
    quadraticTo(r.left + r.width * 0.2f, r.top, r.right, r.bottom)
    addOval(Rect(r.right - 5, r.bottom - 12, r.right + 4, r.bottom - 3))
}

private fun fsPurseShape(r: Rect): Path = Path().apply {
    moveTo(r.left + 6, r.top + 10)
    lineTo(r.right - 6, r.top + 10)
    quadraticTo(r.right + 6, r.bottom - 6, r.right - 22, r.bottom)
    lineTo(r.left + 22, r.bottom)
    quadraticTo(r.left - 6, r.bottom - 6, r.left + 6, r.top + 10)
    close()
}

// MARK: - View

@Composable
fun FigStallView(onClose: () -> Unit) {
    val model = remember { FigStallModel() }
    ArcadeShell(model, GameID.figStall.spec!!, accent = Lu.tangerine,
        onClose = { LibraryVoice.stop(); onClose() }, backdrop = { FSStreet() }) { FSPlay(model) }
    DisposableEffect(Unit) { onDispose { LibraryVoice.stop() } }
}

@Composable
private fun FSPlay(model: FigStallModel) {
    Column(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(96.dp))
        // Spare height goes up here — the sign, the queue and the crates — so the counter stays in
        // one piece right above the till.
        FSStallTop(model, Modifier.fillMaxWidth().weight(1f))
        FSPatienceBar(model)
        FSCustomerRow(model)
        FSCounter(model)
        FSTrack(model)
        Spacer(Modifier.height(10.dp))
        LuText("THE TILL — tap to give change", luFont(13f, Heavy).tracking(1f), colorHex(0x4e2e15).opacity(0.8f), maxLines = 1)
        FSTill(model)
        if (model.needsDone) {
            val ready = model.stage == FigStallModel.Stage.giving
            val empty = model.given.isEmpty()
            Box(Modifier.fillMaxWidth().graphicsLayer { alpha = if (empty) 0.6f else 1f }) {
                LudusButton("Give change 🤝", Modifier.testTag("give"),
                    fill = if (ready) listOf(Lu.mint, 0x3f8f4a) else listOf(Lu.silver, 0xa79f8b),
                    shadow = if (ready) 0x2a6a33 else 0x6f6857, fullWidth = true) { if (!empty) model.done() }
            }
        }
    }
}

@Composable
private fun FSPatienceBar(model: FigStallModel) {
    val on = model.patience > 0 && model.stage == FigStallModel.Stage.giving
    val t = rememberGameTime(model.phase, moving = model.deadline != null)
    Row(Modifier.fillMaxWidth().height(14.dp).graphicsLayer { alpha = if (on) 1f else 0f },
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        LuText("⏳", sysFont(14f), maxLines = 1)
        Box(Modifier.weight(1f).height(8.dp).drawBehind {
            // Full until the customer has settled; then it drains.
            val f = patienceLeft(model.deadline, model.patience, t.value)
            val r = CornerRadius(size.height / 2)
            drawRoundRect(Color.Black.opacity(0.25f), cornerRadius = r)
            drawRoundRect(colorHex(if (f < 0.3f) Lu.coral else Lu.mint), size = Size(max(0f, size.width * f), size.height), cornerRadius = r)
        })
    }
}

@Composable
private fun FSCustomerRow(model: FigStallModel) {
    val s = model.sale
    Row(Modifier.fillMaxWidth().negativeBottom(14f), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(contentAlignment = Alignment.Center) {
            AnimatedContent(model.serial to model.customer, transitionSpec = {
                (slideInVertically(swiftSpring(0.45, 0.75)) { -it } + fadeIn(swiftSpring(0.45, 0.75))) togetherWith fadeOut(swiftSpring(0.45, 0.75))
            }, contentKey = { it.first }, label = "customer") { (s, c) ->
                // The customer leaving keeps the face they had (happy / cross) while it fades.
                val last = remember { arrayOf(model.mood) }
                if (s == model.serial) last[0] = model.mood
                FSCustomerView(c, if (s == model.serial) model.mood else last[0], model.phase == ArcadeModel.Phase.playing)
            }
            MarketSparks(model.sparks, Modifier.size(130.dp, 150.dp), glyphs = listOf("✨", "⭐️", "🪙"))
        }
        MarketBubble(Modifier.weight(1f).padding(bottom = 60.dp), fill = 0xfdf6e3) {
            Column(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
                if (model.mood == FigStallModel.Mood.happy) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        AnswerMark(AnswerVerdict.right, 22.dp)
                        LuText(model.customer.yay, luFont(20f, Heavy), colorHex(Lu.inkDark))
                    }
                } else if (model.reveal) {
                    // A miss: ✗ by shape as well as the red words.
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                        AnswerMark(AnswerVerdict.wrong, 22.dp)
                        LuText(model.note, luFont(18f, Heavy), colorHex(0xa33a24))
                    }
                } else {
                    LuText(model.order, luFont(17f, Heavy), colorHex(Lu.inkDark), maxLines = 2, minimumScaleFactor = 0.8f)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        LuText("Here's", luFont(17f, Heavy), colorHex(Lu.inkDark))
                        LuText(usMoney(s.paidSum), luFont(22f), colorHex(0x2f7a3a))
                    }
                }
            }
        }
    }
}

/** The counter: the fruit with price tags, their open purse (the change goes in), the money paid. */
@Composable
private fun FSCounter(model: FigStallModel) {
    val s = model.sale
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp)
            .dropShadow(RoundedCornerShape(10.dp), Color.Black.opacity(0.3f), 5.dp, y = 3.dp)
            .drawBehind {
                val k = density
                drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xb07a46), colorHex(0x7a4b25))), cornerRadius = CornerRadius(10 * k))
                drawRoundRect(colorHex(0x4e2e15), Offset(1.5f * k, 1.5f * k), Size(size.width - 3 * k, size.height - 3 * k), CornerRadius(8.5f * k), style = Stroke(3 * k))
            }
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.widthIn(min = 84.dp), verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            for (it in s.items) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    FSFruitIcon(it.first, if (s.items.size > 1) 30f else 46f)
                    LuText(usMoney(it.second), luFont(if (s.items.size > 1) 14f else 18f, Heavy), colorHex(Lu.inkDark), maxLines = 1,
                        modifier = Modifier.drawBehind { drawRoundRect(colorHex(0xfdf3d7), cornerRadius = CornerRadius(size.height / 2)) }
                            .padding(horizontal = 5.dp))
                }
            }
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Box(Modifier
                .semantics { contentDescription = "Their purse: change given so far" + if (s.showValues) ", ${usMoney(model.givenSum)}" else "" }
                .then(Modifier.pressDip("purse", scale = 1f) { model.takeBack() })
                .testTag("purse")) {
                FSPurse(model.given, s.showValues)
            }
        }
        Column(Modifier.widthIn(min = 70.dp), verticalArrangement = Arrangement.spacedBy(2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            LuText("PAID", luFont(11f, Heavy).tracking(1.5f), colorHex(0xfdf3d7), maxLines = 1)
            for (k in s.paid) USMoneyView(k, if (k.isBill) 34f else 50f, true)
        }
    }
}

/** Count UP from the price to what they paid. While giving: the price, every running total so far,
 *  and the round-number checkpoints still ahead (dashed). On a miss: the right change. */
@Composable
private fun FSTrack(model: FigStallModel) {
    val s = model.sale
    val steps = model.given.indices.map { i -> s.total + model.given.subList(0, i + 1).sumOf { it.cents } }
    val cur = steps.lastOrNull() ?: s.total
    val cps = s.checkpoints
    val ahead = cps.filter { it > cur }
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .drawBehind { drawRoundRect(Color.White.opacity(if (model.reveal) 0.85f else 0.6f), cornerRadius = CornerRadius(14 * density)) }
            .padding(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (model.reveal) {
            ViewThatFitsH({ AnswerRow(s, big = true) }, { AnswerRow(s, big = false) }, { AnswerTwoRows(s) })
        } else if (s.showTrack) {
            val scroll = rememberScrollState()
            val xs = remember(model.serial) { HashMap<Int, Pair<Int, Int>>() }
            LaunchedEffect(model.given.size) {
                val n = model.given.size
                val p = xs[max(0, n - 1)] ?: return@LaunchedEffect
                val target = p.first + p.second / 2 - scroll.viewportSize / 2
                scroll.animateScrollTo(target.coerceIn(0, scroll.maxValue))
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(scroll).padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Chip(usMoney(s.total), Lu.ink, Lu.inkDark, model.d)
                steps.forEachIndexed { i, v ->
                    Arrow()
                    Box(Modifier.onGloballyPositioned { xs[i] = it.positionInParent().x.toInt() to it.size.width }) {
                        Chip(usMoney(v), if (v > s.paidSum) Lu.coral else if (v == s.paidSum) Lu.mint else if (v in cps) Lu.gold else 0xfdf3d7, Lu.inkDark, model.d,
                            // Too far (✗) / just right (✓) by shape as well as colour.
                            Modifier.answerMark(if (v > s.paidSum) AnswerVerdict.wrong else if (v == s.paidSum) AnswerVerdict.right else null, 18.dp, inset = 4.dp))
                    }
                }
                for (v in ahead) {
                    LuText(if (cur == s.total && v == ahead.first()) "→" else "…", luFont(14f), colorHex(Lu.inkDark).opacity(0.5f), maxLines = 1)
                    Ghost(usMoney(v), v == s.paidSum, model.d)
                }
            }
        } else {
            LuText(if (s.items.size > 1) "Add it up, then count up to ${usMoney(s.paidSum)}!" else "Count up from ${usMoney(s.total)} to ${usMoney(s.paidSum)}!",
                luFont(16f, Heavy), colorHex(Lu.inkDark).opacity(0.75f), maxLines = 1, minimumScaleFactor = 0.7f)
        }
    }
}

@Composable
private fun Arrow() = LuText("→", luFont(14f), colorHex(Lu.inkDark).opacity(0.6f), maxLines = 1)

@Composable
private fun Chip(t: String, bg: Int, fg: Int, d: Double, modifier: Modifier = Modifier) {
    LuText(t, luFont(if (d < 4) 24f else 18f, Heavy).mono(), colorHex(fg), maxLines = 1,
        modifier = modifier.drawBehind { drawRoundRect(colorHex(bg), cornerRadius = CornerRadius(size.height / 2)) }
            .padding(horizontal = 8.dp, vertical = 4.dp))
}

/** A checkpoint still ahead: dashed, waiting to be counted to. */
@Composable
private fun Ghost(t: String, last: Boolean, d: Double) {
    LuText(t, luFont(if (d < 4) 22f else 16f, Heavy).mono(), colorHex(Lu.inkDark).opacity(if (last) 0.85f else 0.55f), maxLines = 1,
        modifier = Modifier.drawBehind {
            val k = density
            val r = CornerRadius(size.height / 2)
            drawRoundRect(colorHex(if (last) Lu.gold else 0xfdf3d7).opacity(if (last) 0.6f else 0.35f), cornerRadius = r)
            drawRoundRect(colorHex(Lu.inkDark).opacity(0.35f), Offset(0.75f * k, 0.75f * k), Size(size.width - 1.5f * k, size.height - 1.5f * k),
                CornerRadius(size.height / 2 - 0.75f * k), style = Stroke(1.5f * k, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4 * k, 3 * k))))
        }.padding(horizontal = 8.dp, vertical = 4.dp))
}

private fun answerGroups(s: FSSale): List<Pair<USMoney, Int>> {
    val acc = ArrayList<Pair<USMoney, Int>>()
    for (k in s.plan) {
        if (acc.isNotEmpty() && acc.last().first == k) acc[acc.size - 1] = k to acc.last().second + 1 else acc.add(k to 1)
    }
    return acc
}

/** The right change, counted up: 37¢ ·1¢×3→ 40¢ ·10¢→ 50¢. */
@Composable
private fun AnswerTwoRows(s: FSSale) {
    val n = answerGroups(s).size
    val cut = (n + 1) / 2
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AnswerRow(s, false, 0 until cut)
        AnswerRow(s, false, cut until n)
    }
}

@Composable
private fun AnswerRow(s: FSSale, big: Boolean, range: IntRange? = null) {
    val groups = answerGroups(s)
    val r = range ?: groups.indices
    val cps = s.checkpoints
    Row(Modifier.fixedSize().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(if (big) 4.dp else 2.dp),
        verticalAlignment = Alignment.CenterVertically) {
        SmallChip(usMoney(if (r.first == 0) s.total else cps[r.first - 1]), if (r.first == 0) Lu.ink else Lu.gold, big)
        groups.forEachIndexed { i, g ->
            if (i !in r) return@forEachIndexed
            Row(horizontalArrangement = Arrangement.spacedBy(1.dp), verticalAlignment = Alignment.CenterVertically) {
                LuText("+", luFont(if (big) 14f else 12f, Heavy), colorHex(Lu.inkDark).opacity(0.6f), maxLines = 1)
                USMoneyView(g.first, if (g.first.isBill) (if (big) 22f else 18f) else (if (big) 30f else 24f), true)
                if (g.second > 1) LuText("×${g.second}", luFont(if (big) 14f else 13f, Heavy), colorHex(Lu.inkDark), maxLines = 1)
            }
            LuText("→", luFont(if (big) 13f else 11f), colorHex(Lu.inkDark).opacity(0.6f), maxLines = 1)
            SmallChip(usMoney(cps[i]), if (i == cps.size - 1) Lu.mint else Lu.gold, big)
        }
    }
}

@Composable
private fun SmallChip(t: String, bg: Int, big: Boolean) {
    LuText(t, luFont(if (big) 17f else 14f, Heavy).mono(), colorHex(Lu.inkDark), maxLines = 1,
        modifier = Modifier.drawBehind { drawRoundRect(colorHex(bg), cornerRadius = CornerRadius(size.height / 2)) }
            .padding(horizontal = (if (big) 6 else 4).dp, vertical = 3.dp))
}

/** The till: a drawer of compartments; tap one to give that coin or bill. */
@Composable
private fun FSTill(model: FigStallModel) {
    val s = model.sale
    val bills = s.till.filter { it.isBill }
    val coins = s.till.filter { !it.isBill }
    Column(
        Modifier
            .fillMaxWidth()
            .dropShadow(RoundedCornerShape(16.dp), Color.Black.opacity(0.35f), 6.dp, y = 3.dp)
            .drawBehind {
                val k = density
                drawRoundRect(Brush.verticalGradient(listOf(colorHex(0x5a3519), colorHex(0x3e230f))), cornerRadius = CornerRadius(16 * k))
                drawRoundRect(colorHex(0xc9a46a), Offset(1.5f * k, 1.5f * k), Size(size.width - 3 * k, size.height - 3 * k), CornerRadius(14.5f * k), style = Stroke(3 * k))
            }
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (bills.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { for (k in bills) Compartment(model, k) }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { for (k in coins) Compartment(model, k) }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Compartment(model: FigStallModel, k: USMoney) {
    val s = model.sale
    val sz = if (k.isBill) 36f else 64f
    Box(
        Modifier
            .weight(1f)
            .pressDip("Give a ${k.spokenValue}", enabled = model.stage == FigStallModel.Stage.giving) { model.give(k) }
            .testTag("till.${k.cents}")
            .heightIn(min = if (k.isBill) 54.dp else 80.dp)
            .drawBehind { drawRoundRect(colorHex(0x2a170a), cornerRadius = CornerRadius(10 * density)) },
        contentAlignment = Alignment.Center,
    ) {
        for (i in 0 until 3) {
            USMoneyView(k, sz, false, Modifier.offset(x = if (k.isBill) (i * 2).dp else 0.dp, y = ((2 - i) * -3).dp).graphicsLayer { alpha = 0.85f })
        }
        USMoneyView(k, sz, s.showValues)
    }
}

