package com.timpsonlyceum.ludus.games.market

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.ludus.core.AnswerMark
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.LibraryVoice
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.easeIn
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.layerPosition
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.measureTextPt
import com.timpsonlyceum.ludus.core.mono
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.rememberGameTime
import com.timpsonlyceum.ludus.core.shadow
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.LibrarySpeakerButton
import com.timpsonlyceum.ludus.kit.LocalLudusColumnBleed
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.diceShuffled

// MARK: - Market Day (Market · Money & life skills) — comparing, budgeting, change (DonkeyDealView.swift)
//
// (GameID `donkeyDeal` — the slot that was "Donkey Deals" — so laurels already earned still count.)
//
// Asellus the donkey takes the family cart to market. Each trip starts at home with a shopping list
// and a purse of money. The cart trots down the street and stops at 3–4 market moments, each one a
// decision with a REAL consequence for the purse: the cheaper stall, the better pack deal, a treat
// (can you buy it and still afford the bread?), % off, buy 2 get 1 free — and last, the bakery: pay
// for the bread and check your change. The stall you pick is the one you pay.
//
// Difficulty is continuous (`d`). Kinds arrive at 1 (cheaper + change), 2.0 (treat), 3.4
// (dollars-and-cents traps), 4.4 (pack deals), 6.6 (% off), 7.6 (buy 2 get 1 free). Pennies are
// drawn and 2 choices until 2.6. The market bell (a timer) starts at 5.6.

internal enum class MDKind { cheaper, treat, decimal, deal, percent, b2g1, change }

/** Where each kind fades in (GameKit `tier` starts) — also drives the "still new" timer bonus. */
private fun mdStart(k: MDKind): Double = when (k) {
    MDKind.cheaper, MDKind.change -> 1.0
    MDKind.treat -> 2.0
    MDKind.decimal -> 3.4
    MDKind.deal -> 4.4
    MDKind.percent -> 6.6
    MDKind.b2g1 -> 7.6
}

private const val mdTimerFrom = 5.6

/** Seconds on the market bell for a moment of `kind` at difficulty `d` (0 = no bell). */
private fun mdPatience(kind: MDKind, d: Double): Double {
    if (d < mdTimerFrom) return 0.0
    val t = max(0.0, min(1.0, (d - mdTimerFrom) / (10 - mdTimerFrom)))
    var s = 30 - 15 * t
    when (kind) {
        MDKind.cheaper -> s *= 0.7
        MDKind.decimal, MDKind.treat -> s *= 0.8
        MDKind.change -> s *= 1.0
        MDKind.deal, MDKind.percent, MDKind.b2g1 -> s *= 1.3
    }
    if (d < mdStart(kind) + 1.2) s *= 1.5       // a kind still new gets a generous bell
    return s
}

internal enum class MDDeal { plain, b2g1, pack, each }

internal data class MDOption(
    val pic: String,
    val count: Int = 1,              // how many of `pic` to draw (a pack)
    val title: String,               // the big line on the sign
    val ribbon: String = "",         // "25% OFF", "BUY 2 GET 1 FREE"
    val sub: String = "",
    val pennies: Int = 0,            // pennies drawn under the price (Gradus I)
    val coins: List<USMoney> = emptyList(), // change options: the coins drawn
    val cost: Int = 0,               // what choosing it takes from the purse (cents)
    val work: String = "",           // revealed under the stall after answering
    val size: Int = 1,
    val total: Int = 0,              // the sign's price in cents (each price for `each`/`b2g1`)
    val pct: Int = 0,
    val deal: MDDeal = MDDeal.plain,
)

internal data class MDStop(
    val kind: MDKind,
    val pic: String,                 // the list item's emoji
    val name: String,                // "apples"
    val ask: String = "",
    val say: String = "",
    val hint: String = "",           // the line under the question before answering
    val options: List<MDOption> = emptyList(),
    val correct: Int = 0,
    val why: String = "",
    val need: Int = 1,               // deal / b2g1: how many you need
    val listSlot: Int? = null,       // index into the trip's list (null = the treat)
    val bread: Int = 0, val tender: Int = 0, val purseAt: Int = 0,
    val noMoney: Boolean = false,    // bakery reached without enough for the bread
)

internal data class MDTrip(val stops: List<MDStop>, val list: List<Pair<String, String>>, val purse: Int)

private data class MDGood(val pic: String, val one: String, val many: String)

private val mdProduce = listOf(
    MDGood("🍎", "apple", "apples"), MDGood("🍐", "pear", "pears"),
    MDGood("🥕", "carrot", "carrots"), MDGood("🥚", "egg", "eggs"),
    MDGood("🍋", "lemon", "lemons"), MDGood("🧅", "onion", "onions"),
    MDGood("🍑", "peach", "peaches"), MDGood("🧄", "garlic bulb", "garlic"),
    MDGood("🍇", "bunch of grapes", "grapes"), MDGood("🧀", "cheese", "cheese"),
    MDGood("🐟", "fish", "fish"), MDGood("🍯", "honey pot", "honey"),
)
/** Things counted in packs. */
private val mdCountable = listOf(
    MDGood("🥚", "egg", "eggs"), MDGood("🍎", "apple", "apples"),
    MDGood("🍋", "lemon", "lemons"), MDGood("🍐", "pear", "pears"),
    MDGood("🧅", "onion", "onions"), MDGood("🍑", "peach", "peaches"),
    MDGood("🕯️", "candle", "candles"), MDGood("🧼", "soap bar", "soap bars"),
)
private val mdBig = listOf(
    MDGood("🍉", "melon", "melons"), MDGood("🍍", "pineapple", "pineapples"),
    MDGood("🥥", "coconut", "coconuts"), MDGood("🕯️", "candle", "candles"),
    MDGood("🧺", "basket", "baskets"), MDGood("🏺", "jar", "jars"),
)
private val mdPricey = listOf(
    MDGood("🧥", "warm cloak", ""), MDGood("👡", "pair of sandals", ""),
    MDGood("🏺", "big vase", ""), MDGood("🪔", "oil lamp", ""),
    MDGood("🎒", "school bag", ""), MDGood("🧣", "scarf", ""),
    MDGood("🪴", "plant pot", ""),
)
private val mdTreats = listOf(
    MDGood("🧁", "cupcake", ""), MDGood("🍭", "lollipop", ""),
    MDGood("🍦", "ice cream", ""), MDGood("🎈", "balloon", ""),
    MDGood("🪀", "yo-yo", ""), MDGood("🍩", "doughnut", ""),
    MDGood("🥨", "pretzel", ""), MDGood("🪁", "kite", ""),
)
private val mdToys = listOf(
    MDGood("🪀", "yo-yo", ""), MDGood("🪁", "kite", ""),
    MDGood("🧸", "teddy bear", ""), MDGood("⚽️", "ball", ""),
    MDGood("🎨", "paint set", ""), MDGood("🛶", "toy boat", ""),
)

/** Money as words, for the voice ("35 cents", "2 dollars and 5 cents"). */
internal fun mdSay(c: Int): String {
    if (c < 100) return if (c == 1) "1 cent" else "$c cents"
    val dd = c / 100
    val r = c % 100
    val dollars = "$dd dollar${if (dd == 1) "" else "s"}"
    return if (r == 0) dollars else dollars + " and " + (if (r == 1) "1 cent" else "$r cents")
}

/** Money on a sign: 45¢ / $1.25 / $2, or always dollars-and-cents (`dollars`). */
private fun mdMoney(c: Int, dollars: Boolean = false): String = if (dollars && c >= 100) usDollars(c) else usMoney(c)

/** Swift `String.capitalized`. */
private fun cap(s: String): String = s.split(" ").joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.uppercase() } }

private fun mdShuffle(opts: List<MDOption>, correct: Int): Pair<List<MDOption>, Int> {
    val idx = opts.indices.diceShuffled()
    return idx.map { opts[it] } to idx.indexOf(correct)
}

private fun mdArgMin(v: List<Int>): Int = v.indices.minBy { v[it] }

private fun mdCheaper(m: ArcadeModel, g: MDGood): MDStop {
    val d = m.d
    val n = if (d < 2.6) 2 else m.rampInt(2, 4, from = 2.6, to = 5.5)
    val prices = ArrayList<Int>()
    if (d < 2.6) {
        val top = m.rampInt(6, 10, to = 2.4)
        while (prices.size < n) { val p = rnd(1, top); if (prices.all { abs(it - p) >= 2 }) prices.add(p) }
    } else {
        val top = m.rampInt(10, 19, from = 2.6, to = 4.0)
        while (prices.size < n) { val p = 5 * rnd(2, top); if (p !in prices) prices.add(p) }
    }
    val best = mdArgMin(prices)
    val opts = prices.map { p -> MDOption(g.pic, title = usMoney(p), pennies = if (d < 2.6) p else 0, cost = p, total = p) }
    val (o, c) = mdShuffle(opts, best)
    val word = if (n == 2) "CHEAPER" else "CHEAPEST"
    return MDStop(MDKind.cheaper, g.pic, g.many,
        ask = "${cap(g.many)}: which stall is $word?",
        say = "Which stall sells ${g.many} ${if (n == 2) "cheaper" else "cheapest"}?",
        hint = if (d < 2.6) "Fewer pennies = cheaper" else "Lowest price wins",
        options = o, correct = c, why = "${usMoney(prices[best])} is the lowest price")
}

private fun mdDecimal(m: ArcadeModel, g: MDGood): MDStop {
    val n = m.rampInt(2, 4, from = 3.4, to = 6.0)
    val dd = rnd(1, m.rampInt(3, 9, from = 3.4, to = 6.0))
    val traps = listOf(5 to 50, 4 to 40, 15 to 51, 45 to 54, 9 to 90, 25 to 52, 6 to 60)
    val (a, b) = traps.dicePick()!!
    val prices = mutableListOf(dd * 100 + a, dd * 100 + b)
    val extras = mutableListOf(dd * 100 + rnd(10, 95), (dd + 1) * 100 + rnd(1, 9))
    if (dd >= 1) extras.add((dd - 1) * 100 + 99)       // 99¢ vs $1.05, $2.99 vs $3.05
    extras.diceShuffled().let { extras.clear(); extras.addAll(it) }
    for (e in extras) if (prices.size < n && e !in prices) prices.add(e)
    while (prices.size < n) { val e = dd * 100 + rnd(1, 99); if (e !in prices) prices.add(e) }
    val best = mdArgMin(prices)
    val opts = prices.map { p -> MDOption(g.pic, title = mdMoney(p, dollars = true), cost = p, total = p) }
    val (o, c) = mdShuffle(opts, best)
    val word = if (n == 2) "CHEAPER" else "CHEAPEST"
    return MDStop(MDKind.decimal, g.pic, g.many,
        ask = "${cap(g.many)}: which stall is $word?",
        say = "Which stall sells ${g.many} ${if (n == 2) "cheaper" else "cheapest"}?",
        hint = "Dollars first, then dimes, then pennies",
        options = o, correct = c, why = "${mdMoney(prices[best], dollars = true)} is the lowest — dollars first, then dimes")
}

/** No pack may be "more items for less (or the same) money" than another. */
internal fun mdDominated(opts: List<Pair<Int, Int>>): Boolean {
    for (a in opts) for (b in opts) if (a.first > b.first && a.second <= b.second) return true
    return false
}

private fun mdDeal(m: ArcadeModel, g: MDGood): MDStop? {
    val d = m.d
    val needs = if (d < 5.5) listOf(4, 6) else if (d < 7) listOf(4, 6, 8, 10) else listOf(6, 8, 10, 12)
    val nn = needs.dicePick()!!
    val divs = (1..nn).filter { nn % it == 0 }
    val n = min(divs.size, m.rampInt(2, 4, from = 4.4, to = 7.5))
    repeat(600) {
        val sizes = divs.diceShuffled().take(n).sorted()
        val units = sizes.map { if (d < 6) 5 * rnd(2, 9) else rnd(8, 60) }
        if (units.toSet().size != n) return@repeat
        val gap = if (d < 6) 5 else 2
        val su = units.sorted()
        if (!su.zipWithNext().all { (x, y) -> y - x >= gap }) return@repeat
        val totals = sizes.zip(units).map { it.first * it.second }
        if (mdDominated(sizes.zip(totals))) return@repeat
        val best = mdArgMin(units)
        val opts = sizes.indices.map { i ->
            val s = sizes[i]; val t = totals[i]; val u = units[i]
            MDOption(g.pic, count = s, title = if (s == 1) "${usMoney(u)} each" else "$s for ${usMoney(t)}",
                cost = nn * u, work = "${usMoney(u)} each", size = s, total = t, deal = if (s == 1) MDDeal.each else MDDeal.pack)
        }
        val (o, c) = mdShuffle(opts, best)
        val word = if (n == 2) "BETTER" else "BEST"
        return MDStop(MDKind.deal, g.pic, g.many,
            ask = "You need $nn ${g.many}. Which is the $word DEAL?",
            say = "You need $nn ${g.many}. Which is the ${if (n == 2) "better" else "best"} deal?",
            hint = "Work out the price of ONE",
            options = o, correct = c,
            why = "${usMoney(units[best])} each is cheapest — $nn for ${usMoney(nn * units[best])}", need = nn)
    }
    return null
}

private fun gcdInt(a: Int, b: Int): Int = if (b == 0) a else gcdInt(b, a % b)

private fun mdPercent(m: ArcadeModel, g: MDGood): MDStop? {
    val d = m.d
    val n = m.rampInt(2, 3, from = 6.6, to = 8.2)
    val pcts = if (d < 7.5) listOf(10, 20, 25, 50) else listOf(10, 20, 25, 50, 30, 40, 75, 15)
    repeat(600) {
        val opts = ArrayList<MDOption>()
        val effs = ArrayList<Int>()
        val bases = ArrayList<Int>()
        // One (or two) discounts…
        val discounts = if (n == 3 && LudusDice.coin()) 2 else 1
        repeat(discounts) {
            val p = pcts.dicePick()!!
            val step = 100 / listOf(100, p).fold(100) { x, y -> gcdInt(x, y) }   // base × p ÷ 100 whole
            val base = step * rnd(max(1, 8 / step + 1), max(2, (if (d > 8) 90 else 60) / step))
            val eff = base - base * p / 100
            opts.add(MDOption(g.pic, title = "$$base", ribbon = "$p% OFF", cost = eff * 100, work = "= $$eff", total = base * 100, pct = p))
            effs.add(eff); bases.add(base)
        }
        // …and plain prices close to them.
        while (opts.size < n) {
            val ref = effs.dicePick()!!
            val plain = ref + (if (LudusDice.coin()) 1 else -1) * rnd(1, max(2, ref / 4))
            opts.add(MDOption(g.pic, title = "$$plain", cost = plain * 100, work = "= $$plain", total = plain * 100))
            effs.add(plain)
        }
        if (effs.toSet().size != n || !effs.all { it > 0 }) return@repeat
        // A plain price at or above a sale's ORIGINAL price is obviously worse — no maths needed.
        val plains = effs.drop(discounts)
        if (!plains.all { p -> bases.all { p < it } }) return@repeat
        // Two sales where one is as cheap or cheaper before AND a bigger cut: no maths needed.
        val sales = opts.filter { it.pct > 0 }
        if (mdObviousSales(sales.map { it.total to it.pct })) return@repeat
        val best = mdArgMin(effs)
        val (o, c) = mdShuffle(opts, best)
        return MDStop(MDKind.percent, g.pic, mdA(g.one),
            ask = "${mdA(g.one, cap = true)}: which costs ${if (n == 2) "LESS" else "LEAST"}?",
            say = "${mdA(g.one, cap = true)}. Which costs ${if (n == 2) "less" else "least"}?",
            hint = "Take the % off first",
            options = o, correct = c, why = "$${effs[best]} is the lowest after the discount")
    }
    return null
}

/** True when some sale starts no dearer than another AND takes at least as much off. */
internal fun mdObviousSales(s: List<Pair<Int, Int>>): Boolean {
    for (i in s.indices) for (j in s.indices) if (i != j && s[i].first <= s[j].first && s[i].second >= s[j].second) return true
    return false
}

private fun mdB2G1(m: ArcadeModel, g: MDGood): MDStop? {
    val n = m.rampInt(2, 3, from = 7.6, to = 9.0)
    repeat(600) {
        val e = 5 * rnd(10, 60)           // $0.50 – $3.00 each
        val free = 2 * e
        val p = free + 5 * (if (LudusDice.coin()) 1 else -1) * rnd(2, max(3, e / 20))
        val opts = mutableListOf(
            MDOption(g.pic, count = 3, title = "${usDollars(e)} each", ribbon = "BUY 2 GET 1 FREE", cost = free,
                work = "3 cost ${usDollars(free)}", total = e, deal = MDDeal.b2g1),
            MDOption(g.pic, count = 3, title = "3 for ${usDollars(p)}", cost = p, work = "3 cost ${usDollars(p)}", size = 3, total = p, deal = MDDeal.pack),
        )
        val costs = mutableListOf(free, p)
        if (n == 3) {
            val f = free / 3 + 5 * rnd(-3, 3)     // a plain price each, close to the deals
            val f5 = max(5, f - f % 5)
            if (f5 == e) return@repeat
            opts.add(MDOption(g.pic, count = 3, title = "${usDollars(f5)} each", cost = 3 * f5, work = "3 cost ${usDollars(3 * f5)}", total = f5, deal = MDDeal.each))
            costs.add(3 * f5)
        }
        if (p <= 0 || costs.toSet().size != n) return@repeat
        val sc = costs.sorted()
        if (!sc.zipWithNext().all { (x, y) -> y - x >= 10 }) return@repeat
        // The 3-pack must cost more than ONE at the plain price, or it's obviously the deal.
        if (p <= e) return@repeat
        val best = mdArgMin(costs)
        val (o, c) = mdShuffle(opts, best)
        return MDStop(MDKind.b2g1, g.pic, g.many,
            ask = "You need 3 ${g.many}. Which costs ${if (n == 2) "LESS" else "LEAST"}?",
            say = "You need 3 ${g.many}. Which costs ${if (n == 2) "less" else "least"}?",
            hint = "What do 3 cost each way?",
            options = o, correct = c, why = "${usDollars(costs[best])} for 3 is the lowest", need = 3)
    }
    return null
}

/** "a cupcake" / "an ice cream". */
internal fun mdA(w: String, cap: Boolean = false): String {
    val an = "aeiou".contains(w.lowercase().firstOrNull() ?: 'x')
    return (if (cap) (if (an) "An" else "A") else (if (an) "an" else "a")) + " " + w
}

/** Built on arrival, from what is really in the purse now. */
private fun mdTreat(m: ArcadeModel, purseP: Int, b: Int): MDStop {
    val d = m.d
    val (lo, capC, step) = if (d < 2.6) Triple(1, 12, 1) else if (d < 4) Triple(5, 95, 5) else Triple(25, 500, 5)
    val margin = purseP - b
    val gap = if (d < 3) 1 else 0                     // young players: no exactly-enough edge
    val dearFrom = max(lo, margin + 1 + gap)
    var t: Int
    if (margin >= lo + gap && (LudusDice.coin() || dearFrom > capC)) {
        // Affordable: T <= margin.
        val top = min(capC, margin - gap)
        val spread = max(step * 3, margin / 2)
        t = rnd(max(lo, top - spread), top)
        t = max(lo, t - t % step)
    } else {
        // Too dear: P - T < bread — but within the purse when it can be.
        val spread = max(step * 3, max(0, margin) / 3)
        val upper = if (purseP >= dearFrom) min(min(capC, dearFrom + spread), purseP) else dearFrom
        t = rnd(dearFrom, max(dearFrom, upper))
        t = (t + step - 1) / step * step
        if (t > purseP && t - step >= dearFrom) t -= step
    }
    val g = (if (t > 150) mdToys else mdTreats).dicePick()!!
    val buy = purseP - t >= b
    // A factual question, not a value judgement: YES buys it, NO walks on.
    val opts = listOf(
        MDOption(g.pic, title = "YES", ribbon = usMoney(t), sub = "Buy the ${g.one}", pennies = if (d < 2.6) t else 0, cost = t, total = t),
        MDOption("👛", title = "NO", sub = "Not enough", cost = 0, total = 0, deal = MDDeal.each),
    )
    val left = purseP - t
    val why = if (buy) "${usMoney(purseP)} − ${usMoney(t)} = ${usMoney(left)} — still enough for bread (${usMoney(b)})"
    else if (left >= 0) "${usMoney(purseP)} − ${usMoney(t)} = ${usMoney(left)} — not enough for bread (${usMoney(b)})"
    else "Only ${usMoney(purseP)} — no, not even for the ${g.one}"
    return MDStop(MDKind.treat, g.pic, g.one,
        ask = "${mdA(g.one, cap = true)} for ${usMoney(t)}: can you buy it AND still afford the bread?",
        say = "${mdA(g.one, cap = true)} for ${mdSay(t)}. You have ${mdSay(purseP)}, and bread costs ${mdSay(b)}. Can you buy it, and still afford the bread?",
        hint = "You have ${usMoney(purseP)} · bread is ${usMoney(b)}",
        options = opts, correct = if (buy) 0 else 1, why = why, bread = b, tender = 0, purseAt = purseP)
}

/** The bread's price and the coin/bill you'll pay with, picked when the trip is planned. */
private fun mdBread(m: ArcadeModel, treat: Boolean = false): Pair<Int, Int> {
    val d = m.d
    if (d < 2.6) return rnd(3, 8) to 10
    if (d < 4) return if (LudusDice.coin()) rnd(11, 22) to 25 else 5 * rnd(7, 19) to 100
    if (d < 6) return if (LudusDice.coin()) rnd(41, 97) to 100 else rnd(105, 480) to 500
    // A loaf stays a loaf ($1–$5); the bigger bill makes the change harder.
    return rnd(105, 480) to (if (!treat && LudusDice.coin()) 1000 else 500)
}

private fun mdTenderName(t: Int): Pair<String, String> = when (t) {
    10 -> "a dime (10¢)" to "a dime"
    25 -> "a quarter (25¢)" to "a quarter"
    100 -> "a $1 bill" to "a one-dollar bill"
    500 -> "a $5 bill" to "a five-dollar bill"
    1000 -> "a $10 bill" to "a ten-dollar bill"
    else -> "a $20 bill" to "a twenty-dollar bill"
}

private fun mdChange(m: ArcadeModel, purseP: Int, b: Int, t0: Int): MDStop {
    val d = m.d
    if (purseP < b) {
        return MDStop(MDKind.change, "🍞", "bread",
            ask = "Bread is ${usMoney(b)} — you only have ${usMoney(purseP)}!",
            say = "Oh no! Bread costs ${mdSay(b)}, and you only have ${mdSay(purseP)}. No bread today.",
            hint = "", options = emptyList(), correct = 0,
            why = "No bread today — spend carefully next trip!",
            bread = b, tender = t0, purseAt = purseP, noMoney = true)
    }
    val paysTender = purseP >= t0
    val given = if (paysTender) t0 else purseP
    val c = given - b
    val n = if (d < 2.6) 2 else m.rampInt(3, 4, from = 2.6, to = 5.5)
    val deltas = if (d < 2.6) listOf(1, -1, 2, -2) else if (c < 100) listOf(10, -10, 5, -5, 1, -1) else listOf(100, -100, 10, -10, 5, -5, 1)
    val values = mutableListOf(c)
    for (dl in deltas.diceShuffled()) if (values.size < n) { val v = c + dl; if (v in 0..given && v !in values) values.add(v) }
    var k = 3
    while (values.size < n) { if (c + k !in values) values.add(c + k); k += 1 }
    val opts = values.map { v ->
        MDOption("🪙", title = if (v == 0) (if (paysTender) "No change" else "Nothing left") else usMoney(v),
            pennies = if (d < 2.6) v else 0,
            coins = if (d >= 2.6 && v > 0 && v < 100) usFewest(v, USMoney.coins) else emptyList(),
            cost = 0, total = v)
    }
    val (o, cc) = mdShuffle(opts, 0)
    val tn = mdTenderName(t0)
    val ask: String; val say: String; val hint: String; val why: String
    if (paysTender) {
        ask = "Bread is ${usMoney(b)}. You pay with ${tn.first}. Your change?"
        say = "Bread costs ${mdSay(b)}. You pay with ${tn.second}. How much change do you get?"
        hint = "Count up from ${usMoney(b)} to ${usMoney(t0)}"
        why = "${usMoney(b)} + ${usMoney(c)} = ${usMoney(t0)} — change ${usMoney(c)}"
    } else {
        ask = "Bread is ${usMoney(b)}. You have ${usMoney(purseP)}. How much is left?"
        say = "Bread costs ${mdSay(b)}. You have ${mdSay(purseP)}. How much is left after you pay?"
        hint = "Count up from ${usMoney(b)} to ${usMoney(purseP)}"
        why = "${usMoney(purseP)} − ${usMoney(b)} = ${usMoney(c)}"
    }
    return MDStop(MDKind.change, "🍞", "bread", ask = ask, say = say, hint = hint,
        options = o, correct = cc, why = why, bread = b, tender = if (paysTender) t0 else 0, purseAt = purseP)
}

/** Plans a trip at the current difficulty: 2–3 decision stalls (the last maybe a treat), then the
 *  bakery. The purse holds exactly enough for the best choice at every stall plus the tender. */
private fun mdPlan(m: ArcadeModel): MDTrip {
    val decisions = m.rampInt(2, 3, from = 2.4, to = 3.4)
    var treat = m.chance(0.55, from = mdStart(MDKind.treat), to = 3.5)
    // LUDUS_MD_TREAT=1: every trip from d 2.0 has a treat stop (for checking it).
    if (LudusDebug.has("LUDUS_MD_TREAT") && m.d >= mdStart(MDKind.treat)) treat = true
    val stops = ArrayList<MDStop>()
    val used = HashSet<String>()
    fun pick(pool: List<MDGood>): MDGood {
        val fresh = pool.filter { it.pic !in used }
        val g = (fresh.ifEmpty { pool }).dicePick()!!
        used.add(g.pic); return g
    }
    val real = if (treat) decisions - 1 else decisions
    repeat(max(1, real)) {
        var t = m.tier(listOf(1.0, 3.4, 4.4, 6.6, 7.6), keep = 0.08)
        // LUDUS_MD_KIND=cheaper|decimal|deal|percent|b2g1: every decision stall is that kind (captures).
        mapOf("cheaper" to 0, "decimal" to 1, "deal" to 2, "percent" to 3, "b2g1" to 4)[LudusDebug.env("LUDUS_MD_KIND")]?.let { t = it }
        val s: MDStop? = when (t) {
            1 -> mdDecimal(m, pick(mdProduce))
            2 -> mdDeal(m, pick(mdCountable))
            3 -> mdPercent(m, pick(mdPricey))
            4 -> mdB2G1(m, pick(mdBig))
            else -> null
        }
        stops.add(s ?: mdCheaper(m, pick(mdProduce)))
    }
    val list = ArrayList<Pair<String, String>>()
    for (i in stops.indices) {
        stops[i] = stops[i].copy(listSlot = list.size)
        val s = stops[i]
        list.add(s.pic to if (s.need > 1) "${s.need}" else "")
    }
    val (b, t0) = mdBread(m, treat)
    if (treat) stops.add(MDStop(MDKind.treat, "🍬", "treat", bread = b))
    stops.add(MDStop(MDKind.change, "🍞", "bread", listSlot = list.size, bread = b, tender = t0))
    list.add("🍞" to usMoney(b))
    val best = stops.filter { it.kind != MDKind.treat && it.kind != MDKind.change }.sumOf { it.options[it.correct].cost }
    return MDTrip(stops, list, best + t0)
}

// MARK: - Model

private class MarketDayModel : ArcadeModel(GameID.donkeyDeal.rawValue) {
    enum class Stage { setOff, travel, choosing, trotting, done, home }
    enum class Got { pending, bought, missed }

    var stops by mutableStateOf(listOf<MDStop>())
    var at by mutableIntStateOf(-1)
    var stage by mutableStateOf(Stage.setOff)
    var purse by mutableIntStateOf(0)
    var list by mutableStateOf(listOf<Pair<String, String>>())
    var got by mutableStateOf(listOf<Got>())
    var haul by mutableStateOf(listOf<String>())
    var chosen by mutableStateOf<Int?>(null)
    var right by mutableStateOf<Boolean?>(null)
    var note by mutableStateOf("")             // a consequence line ("Not enough money!")
    var serial by mutableIntStateOf(0)
    var deadline by mutableStateOf<Double?>(null)
    var patience by mutableDoubleStateOf(0.0)
    var paid by mutableStateOf(0 to 0)          // (amount, serial)
    var unloaded by mutableIntStateOf(0)
    var homeLine by mutableStateOf("")
    // Travel: the camera is a pure function of time between two stop positions.
    var travelFrom by mutableDoubleStateOf(0.0)
    var travelTo by mutableDoubleStateOf(0.0)
    var travelStart by mutableStateOf<Double?>(null)
    val travelDur = 1.9
    var tripBase by mutableDoubleStateOf(0.0)

    /** About 75 s a level for a child: ~13 s a stop at I → 15 s by VI: 5 a level (65–75 s). */
    override fun perLevel(level: Int): Int = 5

    val stop: MDStop? get() = stops.getOrNull(at)
    /** Stops sit 1.3 screens apart, so one stop's stalls leave before the next one's arrive. */
    fun position(i: Int): Double = tripBase + (i + 1) * gap
    val homePos: Double get() = position(stops.size)

    fun travel(t: Double): Double {
        val s = travelStart ?: return travelTo
        val f = max(0.0, min(1.0, (t - s) / travelDur))
        val e = if (f < 0.5) 2 * f * f else 1 - (-2 * f + 2).pow(2) / 2
        return travelFrom + (travelTo - travelFrom) * e
    }

    override fun onBegin() {
        if (LudusDebug.has("LUDUS_SELFCHECK") || LudusDebug.has("LUDUS_SELFTEST")) selfCheck()
        newTrip(travelTo)
    }

    private fun newTrip(base: Double) {
        val trip = mdPlan(this)
        tripBase = base
        travelFrom = base; travelTo = base; travelStart = null
        stops = trip.stops; list = trip.list; purse = trip.purse
        got = List(trip.list.size) { Got.pending }
        haul = emptyList(); at = -1; unloaded = 0; homeLine = ""
        chosen = null; right = null; note = ""; deadline = null; patience = 0.0
        stage = Stage.setOff
        serial += 1
        val s = serial
        val names = trip.stops.mapNotNull { if (it.listSlot == null) null else it.name }
        val line = "Today's list: " + names.dropLast(1).joinToString(", ") + " and bread."
        if (d < 5) {
            LibraryVoice.say(line) { after(0.3, s) { it.go(0) } }
        } else {
            after(1.6, s) { it.go(0) }
        }
    }

    /** Runs `f` after `t` seconds if this round is still current and the game is playing. */
    private fun after(t: Double, s: Int, f: (MarketDayModel) -> Unit) {
        Main.after(t) { if (serial == s && phase == Phase.playing && !dying) f(this) }
    }

    private fun go(i: Int) {
        at = i
        chosen = null; right = null; note = ""; deadline = null
        travelFrom = travel(Main.now()); travelTo = position(i); travelStart = Main.now()
        stage = Stage.travel
        serial += 1
        val s = serial
        Sfx.play(SfxKind.whoosh, 0.35f)
        after(travelDur, s) { it.arrive() }
    }

    private fun arrive() {
        travelStart = null; travelFrom = travelTo
        val st = stop ?: return home()
        if (st.kind == MDKind.treat) stops = stops.toMutableList().also { it[at] = mdTreat(this, purse, st.bread) }
        if (st.kind == MDKind.change) {
            val ns = mdChange(this, purse, st.bread, st.tender).copy(listSlot = st.listSlot)
            stops = stops.toMutableList().also { it[at] = ns }
        }
        serial += 1
        val s = serial
        val cur = stops[at]
        if (cur.noMoney) {
            stage = Stage.done; right = false
            cur.listSlot?.let { slot -> got = got.toMutableList().also { it[slot] = Got.missed } }
            Sfx.play(SfxKind.thud, 0.6f)
            if (d < 5) LibraryVoice.say(cur.say)
            after(3.2, s) { it.go(it.at + 1) }
            return
        }
        stage = Stage.choosing
        Sfx.play(SfxKind.tick, 0.5f)
        patience = paced(mdPatience(cur.kind, d))   // relaxed timing: 1.5×
        if (d < 5) {
            LibraryVoice.say(cur.say) { startClock(s) }
        } else {
            after(min(3.0, LibraryVoice.readingTime(cur.ask) * 0.6 + 0.6), s) { it.startClock(s) }
        }
    }

    private fun startClock(s: Int) {
        if (serial != s || stage != Stage.choosing || phase != Phase.playing) return
        askedFor = s
        if (patience <= 0) return
        deadline = Main.now() + patience
        after(patience, s) { m -> if (m.stage == Stage.choosing) m.resolve(null) }
    }

    fun sayAgain() { val st = stop; if (st != null && stage == Stage.choosing) LibraryVoice.say(st.say) }

    fun choose(i: Int) {
        val st = stop ?: return
        if (phase != Phase.playing || stage != Stage.choosing || i !in st.options.indices) return
        chosen = i; stage = Stage.trotting; deadline = null
        Sfx.play(SfxKind.whoosh, 0.5f)
        val s = serial
        after(0.5, s) { it.resolve(i) }
    }

    private fun markGot(slot: Int?, g: Got) { if (slot != null) got = got.toMutableList().also { it[slot] = g } }

    private fun resolve(i: Int?) {
        val st = stop ?: return
        if (phase != Phase.playing || !(stage == Stage.choosing || stage == Stage.trotting)) return
        stage = Stage.done; deadline = null
        val ok = i == st.correct
        right = ok
        // The consequence: the stall you chose is the one you pay.
        when (st.kind) {
            MDKind.change -> {
                pay(st.bread); haul = haul + "🍞"
                markGot(st.listSlot, Got.bought)
            }
            MDKind.treat -> {
                if (i == null) note = "Too slow — the stall packed up!"
                if (i == 0) {
                    if (st.options[0].cost <= purse) { pay(st.options[0].cost); haul = haul + st.pic }
                    else note = "Not enough money in the purse!"
                }
            }
            else -> {
                if (i != null) {
                    val o = st.options[i]
                    if (o.cost <= purse) {
                        pay(o.cost); haul = haul + st.pic
                        markGot(st.listSlot, Got.bought)
                    } else {
                        note = "Not enough money in the purse!"
                        markGot(st.listSlot, Got.missed)
                    }
                } else {
                    note = "Too slow — the stall packed up!"
                    markGot(st.listSlot, Got.missed)
                }
            }
        }
        if (ok) {
            Sfx.play(SfxKind.coin, 0.7f)
            hit()
        } else {
            Sfx.play(SfxKind.thud, 0.5f)
            miss(delay = 3.0)
        }
        val s = serial
        after(if (ok) 1.7 else 3.4, s) { it.go(it.at + 1) }
    }

    private fun pay(c: Int) {
        if (c <= 0) return
        purse -= c
        paid = c to paid.second + 1
    }

    private fun home() {
        stage = Stage.home
        serial += 1
        val s = serial
        val have = got.count { it == Got.bought }
        val full = have == got.size
        homeLine = if (full) "Home! The whole list — and ${usMoney(purse)} left over." else "Home with $have of ${got.size} things on the list."
        if (full) score += 5
        Sfx.play(SfxKind.chomp, 0.4f)
        for (k in haul.indices) {
            after(0.35 + k * 0.32, s) { m -> m.unloaded = k + 1; Sfx.play(SfxKind.pop, 0.45f) }
        }
        after(0.6 + haul.size * 0.32, s) { Sfx.play(if (full) SfxKind.sparkle else SfxKind.thud, 0.6f) }
        after(2.9 + haul.size * 0.32, s) { it.newTrip(it.homePos) }
    }

    /** The stop whose question has been said (or had time to be read): the autoplayer waits for it. */
    private var askedFor = -1
    override val botReady: Boolean get() = stage != Stage.choosing || askedFor == serial
    override fun botAct(correct: Boolean) {
        val st = stop ?: return
        if (stage != Stage.choosing || st.options.isEmpty()) return
        if (correct) choose(st.correct)
        else choose(st.options.indices.filter { it != st.correct }.dicePick() ?: st.correct)
    }

    /** Brute-checks generated content. */
    private fun selfCheck() {
        val errs = ArrayList<String>()
        val count = HashMap<MDKind, Int>()
        var bigBest = 0; var deals = 0; var buys = 0; var treats = 0; var overPurse = 0
        fun err(s: String) { errs.add(s) }
        fun check(st: MDStop, d: Double) {
            count[st.kind] = (count[st.kind] ?: 0) + 1
            val o = st.options
            if (o.isEmpty()) { if (!st.noMoney) err("empty ${st.kind}"); return }
            if (st.correct !in o.indices) { err("bad index ${st.kind}"); return }
            if (o.map { it.title + it.ribbon }.toSet().size != o.size) err("same sign ${st.kind} ${o.map { it.title }}")
            if (o.size !in 2..4) err("count ${o.size} ${st.kind}")
            if (d < 2.6 && o.size != 2) err("Level I ${st.kind} has ${o.size} choices")
            var v: List<Int> = emptyList()
            when (st.kind) {
                MDKind.cheaper, MDKind.decimal -> {
                    v = o.map { it.total }
                    for (x in o) if (x.title != (if (st.kind == MDKind.decimal) mdMoney(x.total, dollars = true) else usMoney(x.total))) err("sign ${x.title}")
                    if (d < 2.6) for (x in o) if (x.pennies != x.total || x.total > 10) err("pennies ${x.total}")
                }
                MDKind.deal -> {
                    deals += 1
                    for (x in o) {
                        if (st.need % x.size != 0 || x.total % x.size != 0) err("deal not whole ${x.size} ${x.total}")
                        val want = if (x.size == 1) "${usMoney(x.total)} each" else "${x.size} for ${usMoney(x.total)}"
                        if (x.title != want) err("deal sign ${x.title}")
                    }
                    if (mdDominated(o.map { it.size to it.total })) err("DOMINATED ${o.map { it.title }}")
                    v = o.map { st.need / it.size * it.total }
                    if (o[st.correct].size == o.maxOf { it.size }) bigBest += 1
                }
                MDKind.percent -> {
                    for (x in o) if (x.pct > 0 && (x.total / 100 * x.pct) % 100 != 0) err("pct not whole")
                    v = o.map { if (it.pct > 0) it.total - it.total * it.pct / 100 else it.total }
                    val bases = o.filter { it.pct > 0 }.map { it.total }
                    if (bases.isEmpty()) err("no discount")
                    if (mdObviousSales(o.filter { it.pct > 0 }.map { it.total to it.pct })) err("obvious sales")
                    for (x in o) if (x.pct == 0 && bases.any { x.total >= it }) err("plain ≥ base")
                }
                MDKind.b2g1 -> v = o.map { x -> when (x.deal) { MDDeal.b2g1 -> 2 * x.total; MDDeal.pack -> x.total; else -> 3 * x.total } }
                MDKind.treat -> {
                    treats += 1
                    val buy = st.purseAt - o[0].total >= st.bread
                    if (buy) buys += 1
                    if (st.correct != (if (buy) 0 else 1)) err("treat answer")
                    if (d < 2.6 && o[0].pennies != o[0].total) err("treat pennies")
                    if (o[0].total > st.purseAt) overPurse += 1
                    if (d < mdStart(MDKind.treat)) err("treat before its start")
                    if (o[0].total <= 0 || o[0].total > 500) err("treat price ${o[0].total}")
                    return
                }
                MDKind.change -> {
                    val given = if (st.tender > 0) st.tender else st.purseAt
                    val c = given - st.bread
                    if (o.count { it.total == c } != 1 || o[st.correct].total != c) err("change $c")
                    if (o.any { it.total < 0 }) err("negative change")
                    if (o.map { it.total }.toSet().size != o.size) err("dup change")
                    return
                }
            }
            val lo = v.min()
            if (v.count { it == lo } != 1) err("TIE ${st.kind} ${o.map { it.title }}")
            if (v[st.correct] != lo) err("WRONG ${st.kind} ${o.map { it.title }}")
            if (o[st.correct].cost != lo) err("cost≠value ${st.kind}")
        }
        val keepStart = startLevel
        val keepLevel = level
        startLevel = 1
        for (k in MDKind.entries) if (abs(mdTimerFrom - mdStart(k)) < 0.8) err("bell within 0.8 of $k")
        for (k in MDKind.entries) {
            for (i in 0..200) {
                val t = 1.0 + i * 0.05
                val p = mdPatience(k, t)
                if (t < mdTimerFrom && p != 0.0) err("bell at d$t for $k")
                if (t >= mdTimerFrom && p < 10) err("bell too short $p at d$t for $k")
                if (t >= mdTimerFrom && t < mdStart(k) + 1.2 && mdPatience(k, mdStart(k) + 1.3) >= p) err("no newness bonus $k")
            }
        }
        marketSweep(this) {
            val trip = mdPlan(this)
            var pp = trip.purse
            for (st in trip.stops) {
                when (st.kind) {
                    MDKind.treat -> check(mdTreat(this, pp, st.bread), d)
                    MDKind.change -> {
                        if (pp < st.tender) err("purse short $pp < ${st.tender}")
                        check(mdChange(this, pp, st.bread, st.tender), d)
                        check(mdChange(this, rnd(0, max(0, pp - 1)), st.bread, st.tender), d)
                    }
                    else -> { check(st, d); pp -= st.options[st.correct].cost }
                }
            }
        }
        // Treats at many purse sizes.
        for (lv in listOf(2, 3, 5, 8)) {
            level = lv
            repeat(300) {
                val (b, _) = mdBread(this)
                check(mdTreat(this, rnd(0, b * 3 + 20), b), d)
            }
        }
        level = keepLevel; startLevel = keepStart
        val kinds = MDKind.entries.joinToString(" ") { "$it=${count[it] ?: 0}" }
        marketLog("MARKET DAY SELFCHECK: ${if (errs.isEmpty()) "OK" else "${errs.size} errors ${errs.toSet().take(10)}"} · $kinds · biggest-pack best $bigBest/$deals · treat buy $buys/$treats, over purse $overPurse")
    }

    companion object { const val gap = 1.3 }
}

// MARK: - Scene

private fun mdHash(i: Int): Int {
    var x = i.toLong() * -0x61c8864680b583ebL           // 0x9E3779B97F4A7C15
    x = x xor (x ushr 29); x *= -0x40a7b892e31b1a47L      // 0xBF58476D1CE4E5B9
    x = x xor (x ushr 32)
    return java.lang.Long.remainderUnsigned(x, 1000).toInt()
}

/** The sky (static): warm afternoon gradient, the sun, and two clouds. */
private fun DrawScope.mdSky(sz: Size) {
    drawRect(Brush.verticalGradient(listOf(colorHex(0x7cc3e8), colorHex(0xbfe2ef), colorHex(0xf7e3b5)), 0f, sz.height), Offset.Zero, sz)
    val sun = Offset(sz.width * 0.82f, sz.height * 0.2f)
    drawCircle(Brush.radialGradient(0f to colorHex(0xfff6c8), 10f / 80f to colorHex(0xfff6c8), 1f to colorHex(0xfff6c8).opacity(0f), center = sun, radius = 80f), 80f, sun)
    drawCircle(colorHex(0xfff1a8), 23f, sun)
    drawMarketCloud(Offset(sz.width * 0.22f, sz.height * 0.16f), 120f)
    drawMarketCloud(Offset(sz.width * 0.6f, sz.height * 0.26f), 80f, 0.8f)
}

/** The moving town: far hills with cypresses, a temple, the near town, the kerb and the cobbled
 *  road — each layer scrolls at its own speed off one number, `pos` (in screen widths). */
private fun DrawScope.mdLand(m: TextMeasurer, pos: Double, groundY: Float, sz: Size, unit: Float) {
    val ww = sz.width
    val u = if (unit > 0) unit.toDouble() else ww.toDouble()
    val gy = groundY.toDouble()
    // Far hills
    val o1 = pos * u * 0.12
    fun hillY(x: Double) = gy - 235 - 30 * sin(x / 110) - 14 * sin(x / 47 + 1.3)
    val hill = Path().apply {
        moveTo(0f, groundY)
        var x = 0.0
        while (x <= ww + 4) { lineTo(x.toFloat(), hillY(x + o1).toFloat()); x += 4 }
        lineTo(ww, groundY); close()
    }
    drawPath(hill, colorHex(0xa9c79b))
    // Temple on the far hill every 9 slots; cypresses elsewhere
    val j0 = floor(o1 / 70).toInt() - 1
    for (j in j0..(j0 + (ww / 70).toInt() + 3)) {
        val uu = j * 70.0
        val x = (uu - o1).toFloat()
        val y = hillY(uu).toFloat()
        if (Math.floorMod(j, 9) == 0) {
            drawRect(colorHex(0xe9e1cf), Offset(x - 34, y - 30), Size(68f, 30f))
            for (c in 0 until 5) drawRect(colorHex(0xc9bfa8), Offset(x - 30 + c * 14, y - 28), Size(5f, 26f))
            val roof = Path().apply { moveTo(x - 40, y - 30); lineTo(x, y - 48); lineTo(x + 40, y - 30); close() }
            drawPath(roof, colorHex(0xe9e1cf))
        } else if (mdHash(j) % 3 == 0) {
            drawOval(colorHex(0x587a52), Offset(x - 6, y - 52), Size(12f, 56f))
        }
    }
    // Nearer hills
    val o2 = pos * u * 0.25
    val hill2 = Path().apply {
        moveTo(0f, groundY)
        var x = 0.0
        while (x <= ww + 4) { val uu = x + o2; lineTo(x.toFloat(), (gy - 175 - 22 * sin(uu / 80 + 2) - 10 * sin(uu / 31)).toFloat()); x += 4 }
        lineTo(ww, groundY); close()
    }
    drawPath(hill2, colorHex(0x8fb57f))
    // The town (houses with tiled roofs)
    val o3 = pos * u * 0.5
    val hw = 104.0
    val k0 = floor(o3 / hw).toInt() - 1
    val walls = listOf(0xf1dcb5, 0xe8c59a, 0xf4e6cc, 0xdfb48a, 0xead2ae)
    for (k in k0..(k0 + (ww / hw).toInt() + 3)) {
        val r = mdHash(k)
        val x0 = (k * hw - o3).toFloat()
        val hgt = 120f + r % 100
        val wall = Rect(x0 + 3, groundY - hgt, x0 + 3 + (hw - 6).toFloat(), groundY)
        drawRect(colorHex(walls[r % walls.size]), wall.topLeft, wall.size)
        val roof = Path().apply { moveTo(wall.left - 8, wall.top + 2); lineTo(wall.center.x, wall.top - 22); lineTo(wall.right + 8, wall.top + 2); close() }
        drawPath(roof, colorHex(if (r % 2 == 0) 0xc0583b else 0xa9472e))
        drawLine(colorHex(0x7d3220), Offset(wall.left - 8, wall.top + 2), Offset(wall.right + 8, wall.top + 2), 3f)
        for (wdx in listOf(0.22f, 0.62f)) drawRoundRect(colorHex(0x5b3a26), Offset(wall.left + wall.width * wdx, wall.top + 18), Size(18f, 24f), CornerRadius(9f))
        if (r % 3 == 0) drawRoundRect(colorHex(0x6e4524), Offset(wall.center.x - 13, wall.bottom - 44), Size(26f, 44f), CornerRadius(12f))
        if (r % 5 == 1) drawTextPt(m, "🪴", sysFont(16f), Offset(wall.left + wall.width * 0.22f + 9, wall.top + 46))
    }
    // Haze so the town sits behind the stalls
    drawRect(colorHex(0xf7e3b5).opacity(0.18f), Offset.Zero, Size(ww, groundY))
    // Kerb
    drawRect(colorHex(0xcab79a), Offset(0f, groundY - 4), Size(ww, 14f))
    drawRect(colorHex(0x8f7a60), Offset(0f, groundY + 10), Size(ww, 3f))
    // Road + cobbles
    val roadTop = groundY + 13
    drawRect(Brush.verticalGradient(listOf(colorHex(0xc4a983), colorHex(0x9c8263)), roadTop, sz.height), Offset(0f, roadTop), Size(ww, sz.height - roadTop))
    val o4 = pos * u
    val cw = 36.0
    var row = 0
    var y = roadTop + 6.0
    while (y < sz.height) {
        val shift = if (row % 2 == 0) 0.0 else cw / 2
        val start = -((o4 + shift) % cw) - cw
        var x = start
        while (x < ww + cw) {
            drawRoundRect(Color.Black.opacity(0.07f), Offset((x + 2).toFloat(), y.toFloat()), Size((cw - 5).toFloat(), 11f), CornerRadius(5f))
            x += cw
        }
        row += 1; y += 15
    }
    // Tufts and flowers along the kerb
    val t0 = floor(o4 / 46).toInt() - 1
    for (t in t0..(t0 + (ww / 46).toInt() + 2)) {
        if (mdHash(t + 7) % 3 != 0) continue
        val x = (t * 46 - o4).toFloat()
        drawTextPt(m, if (mdHash(t) % 4 == 0) "🌼" else "🌿", sysFont(15f), Offset(x, groundY - 2))
    }
}

/** The shell's backdrop: the sky — plus a still town for the intro card. */
@Composable
private fun MDBackdrop(model: MarketDayModel) {
    val measurer = rememberTextMeasurer()
    PtCanvas(Modifier.fillMaxSize()) { sz -> mdSky(sz) }
    if (model.phase == ArcadeModel.Phase.intro) {
        PtCanvas(Modifier.fillMaxSize()) { sz -> mdLand(measurer, 0.0, sz.height - 230, sz, 0f) }
    }
}

// MARK: - Asellus and the cart

/** Asellus, side-on facing right, pulling the cart (256 × 150). */
private fun DrawScope.mdDonkey(m: TextMeasurer, gait: Double, roll: Double, mood: Boolean?, haul: List<String>, unloaded: Int) {
    val bob = abs(gait).toFloat() * 3
    val g = gait.toFloat()
    fun capsule(c: Offset, w: Float, h: Float, deg: Float, col: Color, pivot: Offset = c) {
        rotate(deg, pivot) { drawRoundRect(col, Offset(c.x - w / 2, c.y - h / 2), Size(w, h), CornerRadius(min(w, h) / 2)) }
    }
    // Shafts
    capsule(Offset(126f, 84 - bob / 2), 74f, 6f, -6f, colorHex(0x6b4122))
    // Cart: load
    val st = sysFont(24f)
    if (haul.isNotEmpty()) {
        val ws = haul.map { measureTextPt(m, it, st).width }
        val total = ws.sum() - 8 * (haul.size - 1)
        var x = 50 - total / 2
        haul.forEachIndexed { k, h ->
            if (k >= unloaded) drawTextPt(m, h, st, Offset(x + ws[k] / 2, 50f))
            x += ws[k] - 8
        }
    }
    drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xc08a52), colorHex(0x7a4b25)), 60f, 100f), Offset(0f, 60f), Size(100f, 40f), CornerRadius(5f))
    for (p in 0 until 3) drawRect(colorHex(0x5c3519), Offset(18 + p * 32f - 1, 62f), Size(2f, 36f))
    drawRoundRect(colorHex(0x5c3519), Offset(-3f, 58f), Size(106f, 6f), CornerRadius(3f))
    // Wheel
    val wc = Offset(50f, 112f)
    rotate(Math.toDegrees(roll).toFloat(), wc) {
        drawCircle(colorHex(0x4e2e15), 26f, wc, style = Stroke(6f))
        for (k in 0 until 6) rotate(k * 30f, wc) { drawRect(colorHex(0x6b4122), Offset(wc.x - 1.5f, wc.y - 22), Size(3f, 44f)) }
        drawCircle(colorHex(0x4e2e15), 5f, wc)
    }
    // Tail (turned about its top)
    val tc = Offset(120f, 92 - bob)
    rotate(24 + g * 12, Offset(tc.x, tc.y - 17)) {
        drawRoundRect(colorHex(0x6b6f75), Offset(tc.x - 3, tc.y - 17), Size(6f, 34f), CornerRadius(3f))
        drawRoundRect(colorHex(0x3e4247), Offset(tc.x - 5, tc.y + 17 - 12), Size(10f, 12f), CornerRadius(5f))
    }
    // Legs (far pair darker)
    val lx = listOf(140f, 150f, 188f, 198f)
    for (i in 0 until 4) {
        val far = i % 2 == 1
        val sw = (if (i == 0 || i == 3) 1f else -1f) * g * 24
        val c = Offset(lx[i], 116 - bob)
        rotate(sw, Offset(c.x, c.y - 22)) {
            drawRoundRect(colorHex(if (far) 0x7c8188 else 0x9a9fa6), Offset(c.x - 5.5f, c.y - 22), Size(11f, 44f), CornerRadius(5.5f))
            drawRoundRect(colorHex(0x3a3a3a), Offset(c.x - 5.5f, c.y + 22 - 7), Size(11f, 7f), CornerRadius(3.5f))
        }
    }
    // Body
    drawOval(Brush.verticalGradient(listOf(colorHex(0xbfc3c8), colorHex(0x8d9298)), 62 - bob, 114 - bob), Offset(120f, 62 - bob), Size(96f, 52f))
    drawOval(colorHex(0xe9e5dd), Offset(141f, 95 - bob), Size(58f, 18f))
    // Saddle blanket
    drawRoundRect(colorHex(0xb8432f), Offset(145f, 65 - bob), Size(34f, 30f), CornerRadius(5f))
    drawRoundRect(colorHex(Lu.gold), Offset(146f, 66 - bob), Size(32f, 28f), CornerRadius(4f), style = Stroke(2f))
    // Near-side shaft to the collar
    capsule(Offset(150f, 84 - bob), 104f, 6f, -5f, colorHex(0x7a4b25))
    // Neck + mane
    capsule(Offset(206f, 62 - bob), 30f, 58f, 28f, colorHex(0xa6abb1))
    capsule(Offset(197f, 54 - bob), 8f, 48f, 28f, colorHex(0x4e5258))
    // Collar
    capsule(Offset(200f, 74 - bob), 10f, 34f, 28f, colorHex(0x7a4b25))
    drawCircle(colorHex(Lu.gold), 3.5f, Offset(203f, 84 - bob))
    // Head (a 60 × 60 group centred at (220, 34 − bob))
    val hc = Offset(220f, 34 - bob)
    rotate(if (mood == false) 14f else g * 3, hc) {
        translate(hc.x - 30, hc.y - 30) {
            capsule(Offset(12f, 2f), 12f, 40f, if (mood == false) -70f else -18f, colorHex(0x9da2a8), Offset(12f, 22f))
            rotate(if (mood == false) -55f else 4f, Offset(22f, 20f)) {
                drawRoundRect(colorHex(0x8d9298), Offset(16f, -20f), Size(12f, 40f), CornerRadius(6f))
                drawRoundRect(colorHex(0xd6a3a3), Offset(19.5f, -12f), Size(5f, 24f), CornerRadius(2.5f))
            }
            rotate(-58f, Offset(26f, 34f)) {
                drawOval(Brush.verticalGradient(listOf(colorHex(0xc0c4c9), colorHex(0x9da2a8)), 7f, 61f), Offset(9f, 7f), Size(34f, 54f))
            }
            drawOval(colorHex(0xe9e5dd), Offset(32f, 33f), Size(24f, 22f))
            drawCircle(colorHex(0x3a3a3a), 2f, Offset(48f, 40f))
            if (mood == true) {
                val sm = Path().apply { moveTo(17f, 28.5f); quadraticTo(22f, 23.5f - 4f, 27f, 28.5f) }
                drawPath(sm, colorHex(0x2a2a2a), style = Stroke(2.5f, cap = StrokeCap.Round))
                val mo = Path().apply { moveTo(38f, 52f); quadraticTo(44f, 57f, 50f, 50f) }
                drawPath(mo, colorHex(0x2a2a2a), style = Stroke(2f, cap = StrokeCap.Round))
            } else {
                drawCircle(colorHex(0x2a2a2a), 4f, Offset(22f, 26f))
                drawCircle(Color.White, 1.5f, Offset(21f, 24f))
            }
        }
    }
}

/** Home: a little villa with a red roof and an open door (210 × 210). */
@Composable
private fun MDHome(modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    PtCanvas(modifier.size(210.dp, 210.dp)) {
        val roof = Path().apply { moveTo(0f, 60f); lineTo(105f, 6f); lineTo(210f, 60f); close() }
        drawPath(roof, Brush.verticalGradient(listOf(colorHex(0xd0623f), colorHex(0x9c3e25)), 6f, 60f))
        drawRoundRect(colorHex(0xf6e7c9), Offset(15f, 58f), Size(180f, 152f), CornerRadius(4f))
        drawRect(colorHex(0xd8c3a0), Offset(15f, 58f), Size(180f, 8f))
        for (s in listOf(-1f, 1f)) {
            val x = 105 + s * 53
            drawRoundRect(colorHex(0xe9dbbd), Offset(x - 7, 70f), Size(14f, 140f), CornerRadius(7f))
            drawRoundRect(colorHex(0xc7b38f), Offset(x - 7, 70f), Size(14f, 140f), CornerRadius(7f), style = Stroke(1.5f))
        }
        drawRoundRect(colorHex(0x3b2414), Offset(76f, 118f), Size(58f, 92f), CornerRadius(28f))
        // The door, swung open (seen edge-on: a narrow leaf by the jamb).
        val leaf = Path().apply { moveTo(66f, 124f); lineTo(76f, 120f); lineTo(76f, 210f); lineTo(66f, 206f); close() }
        drawPath(leaf, colorHex(0x7a4b25))
        drawTextPt(measurer, "DOMUS", luSerif(13f, FontWeight.Black).tracking(2f).copy(color = colorHex(0x7a4b25)), Offset(105f, 85f))
        drawTextPt(measurer, "🪴", sysFont(26f), Offset(167f, 208f), anchor = Offset(0.5f, 1f))
        drawTextPt(measurer, "🐈", sysFont(22f), Offset(45f, 208f), anchor = Offset(0.5f, 1f))
    }
}

// MARK: - Stalls

private val mdAwnings = listOf(0x3f8f6a, 0x2f6fa0, 0xc0563b, 0x8a5ac2)
private val mdKeepers = listOf("👨‍🌾", "👵", "🧔", "👩‍🌾", "👴", "👩")

/** One market stall with its goods, price sign, and (after answering) its working. */
@Composable
private fun MDStall(o: MDOption, index: Int, width: Float, height: Float, lit: Int?, showWork: Boolean, keeper: String) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier
            .size(width.dp, height.dp)
            .then(if (lit != null) Modifier.dropShadow(shape, colorHex(lit).opacity(0.8f), 12.dp, y = 3.dp) else Modifier.dropShadow(shape, Color.Black.opacity(0.25f), 4.dp, y = 3.dp))
            .drawWithContent {
                drawContent()
                val k = density
                val lw = (if (lit == null) 3f else 6f) * k
                drawRoundRect(colorHex(lit ?: 0x4e2e15), Offset(lw / 2, lw / 2), Size(size.width - lw, size.height - lw), CornerRadius(10 * k - lw / 2), style = Stroke(lw))
            }
            .clip(shape),
    ) {
        Column(Modifier.fillMaxSize()) {
            // Awning
            val c = mdAwnings[index % mdAwnings.size]
            PtCanvas(Modifier.fillMaxWidth().height(30.dp)) { sz ->
                val sw = sz.width / 6
                for (k in 0 until 6) drawRect(colorHex(if (k % 2 == 0) c else 0xfaf1dc), Offset(k * sw, 0f), Size(sw + 0.5f, 30f))
                clipRect(0f, 25f, sz.width, 35f) {
                    for (k in 0 until 6) drawCircle(colorHex(if (k % 2 == 0) c else 0xfaf1dc), sw / 2, Offset(k * sw + sw / 2, 30f))
                }
            }
            Box(Modifier.fillMaxWidth().weight(1f).drawBehind { drawRect(colorHex(0xfdf3d7)) }) {
                // As SwiftUI's VStack in a stall too short for it (a NO stall: purse, NO, "Not
                // enough"): the title gives up height first (minimumScaleFactor), so the line under
                // it still shows above the counter.
                Column(Modifier.fillMaxSize().padding(top = 8.dp, start = 5.dp, end = 5.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MDGoods(o, width)
                    LuText(o.title, luFont(if (width < 100) 19f else 24f), colorHex(Lu.inkDark), maxLines = 2, minimumScaleFactor = 0.65f, align = TextAlign.Center,
                        modifier = Modifier.weight(1f, fill = false))
                    if (o.ribbon.isNotEmpty()) {
                        LuText(o.ribbon, luFont(13f), Color.White, maxLines = 2, minimumScaleFactor = 0.75f, align = TextAlign.Center,
                            modifier = Modifier.graphicsLayer { rotationZ = -4f }
                                .drawBehind { drawRoundRect(colorHex(0xc0392b), cornerRadius = CornerRadius(5 * density)) }
                                .padding(horizontal = 6.dp, vertical = 3.dp))
                    }
                    if (o.sub.isNotEmpty()) LuText(o.sub, luFont(13f, Heavy), colorHex(0x6e4524), maxLines = 2, minimumScaleFactor = 0.8f, align = TextAlign.Center)
                    if (o.pennies > 0) MDPennies(o.pennies, width - 14)
                }
            }
            // Counter, with its keeper
            Box(Modifier.fillMaxWidth().height(30.dp).drawBehind {
                drawRect(Brush.verticalGradient(listOf(colorHex(0xb07a46), colorHex(0x7a4b25))))
            }) {
                LuText(keeper, sysFont(20f), maxLines = 1, modifier = Modifier.align(Alignment.CenterStart).padding(start = 6.dp).offset(y = (-12).dp))
            }
        }
        // The working, once answered — pinned on the awning.
        if (showWork && o.work.isNotEmpty()) {
            val a = remember { Animatable(0f) }
            LaunchedEffect(Unit) { a.animateTo(1f, swiftSpring(0.3, 0.6)) }
            LuText(o.work, luFont(if (width < 100) 13f else 15f), colorHex(0xfff4d6), maxLines = 2, minimumScaleFactor = 0.75f, align = TextAlign.Center,
                modifier = Modifier.align(Alignment.TopCenter).padding(horizontal = 3.dp).padding(top = 3.dp)
                    .graphicsLayer { scaleX = a.value; scaleY = a.value; alpha = a.value.coerceIn(0f, 1f) }
                    .drawBehind {
                        val k = density
                        val r = CornerRadius(size.height / 2)
                        drawRoundRect(colorHex(0x4e2e15), cornerRadius = r)
                        drawRoundRect(colorHex(0xc9a46a), Offset(0.75f * k, 0.75f * k), Size(size.width - 1.5f * k, size.height - 1.5f * k), CornerRadius(size.height / 2 - 0.75f * k), style = Stroke(1.5f * k))
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp))
        }
    }
}

/** The goods: one big picture, or exactly `count` of them (rows), so counting gives the sign's number. */
@Composable
private fun MDGoods(o: MDOption, width: Float) {
    if (o.count <= 1) {
        LuText(o.pic, sysFont(min(66f, width * 0.55f)), maxLines = 1, modifier = Modifier.padding(vertical = 4.dp))
    } else {
        val cols = if (o.count <= 4) 2 else if (o.count <= 9) 3 else 4
        val sz = min(26f, (width - 16) / cols * 0.8f)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy((-2).dp)) {
            for (r in 0 until o.count step cols) LuText(o.pic.repeat(min(cols, o.count - r)), sysFont(sz), maxLines = 1, minimumScaleFactor = 0.5f)
        }
    }
}

@Composable
private fun MDPennies(n: Int, width: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        for (r in 0 until n step 5) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(min(5, n - r)) { USMoneyView(USMoney.penny, min(22f, width / 5.4f), false) }
            }
        }
    }
}

// MARK: - View

@Composable
fun DonkeyDealView(onClose: () -> Unit) {
    val model = remember { MarketDayModel() }
    ArcadeShell(model, GameID.donkeyDeal.spec!!, accent = Lu.coral,
        onClose = { LibraryVoice.stop(); onClose() }, backdrop = { MDBackdrop(model) }) { MDPlay(model) }
    DisposableEffect(Unit) { onDispose { LibraryVoice.stop() } }
}

@Composable
private fun MDPlay(model: MarketDayModel) {
    val bleed = LocalLudusColumnBleed.current
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        val groundY = h - 168
        val top = 262f
        val bh = min(250f, max(190f, groundY - top))
        val moving = model.stage == MarketDayModel.Stage.travel || model.stage == MarketDayModel.Stage.trotting
        val clock = rememberGameTime(model.phase, moving = moving)
        fun pos(): Double = model.travel(clock.value)
        // The town (redrawn only while the cart moves).
        PtCanvas(Modifier.requiredSize((w + 2 * bleed).dp, (h + 220).dp).offset(y = 110.dp)) { sz ->
            mdLand(measurer, pos(), groundY, sz, w)
        }
        // Homes: where this trip started and where it ends.
        for (hp in listOf(model.tripBase, model.homePos)) {
            key(hp) { MDHome(Modifier.layerPosition { Offset(w / 2 + (hp - pos()).toFloat() * w + w * 0.2f, groundY - 105) }) }
        }
        // Stalls for the stops.
        model.stops.forEachIndexed { i, st ->
            val sp = model.position(i)
            Box(Modifier.layerPosition { Offset(w / 2 + (sp - pos()).toFloat() * w, groundY - bh / 2 + 4) }.size(w.dp, bh.dp)) {
                MDStopView(model, st, i, w, bh)
            }
        }
        MDDonkeyView(model, w, groundY, clock, ::pos)
        if (model.stage == MarketDayModel.Stage.home) {
            val n = model.haul.size
            for (k in 0 until min(model.unloaded, n)) key(k) {
                MDHop(model.haul[k], Offset(w * 0.42f - 78 + (k - (n - 1) / 2f) * 22, groundY + 45),
                    Offset(w / 2 + (model.homePos - pos()).toFloat() * w + w * 0.2f, groundY - 46))
            }
        }
        if (model.paid.second > 0) key(model.paid.second) { MDPayFloat("−" + usMoney(model.paid.first), Modifier.position(w - 70, 90f)) }
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HUDSpace(54f)
            MDListBar(model)
            MDSign(model)
        }
    }
}

@Composable
private fun MDStopView(model: MarketDayModel, st: MDStop, i: Int, w: Float, bh: Float) {
    val current = i == model.at
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        if (st.kind == MDKind.change) {
            MDBakery(model, st, current, w, bh)
        } else if (st.options.isEmpty()) {
            // A stall not reached yet (the treat is set out on arrival): a closed booth.
            MDStall(MDOption("🍬", title = "Treats!"), 3, min(160f, w * 0.42f), bh * 0.8f, null, false, "🧑")
        } else {
            val n = st.options.size
            val bw = min(180f, (w - 20 - 8 * (n - 1)) / n)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                for (k in 0 until n) {
                    val done = current && model.stage == MarketDayModel.Stage.done
                    val lit: Int? = if (done) (if (k == st.correct) Lu.mint else if (k == model.chosen) Lu.coral else null) else null
                    val grow by animateFloatAsState(if (lit == Lu.mint && !LudusMotion.reduced) 1.03f else 1f, swiftSpring(0.3, 0.6), label = "stall")
                    val dim by animateFloatAsState(if (done && lit == null) 0.6f else 1f, swiftSpring(0.3, 0.6), label = "dim")
                    val o = st.options[k]
                    Box(Modifier
                        .graphicsLayer { scaleX = grow; scaleY = grow; alpha = dim }
                        .answerMark(if (done) (if (k == st.correct) AnswerVerdict.right else if (k == model.chosen) AnswerVerdict.wrong else null) else null, 28.dp, inset = 2.dp)
                        .tap(listOf(o.title, o.ribbon, o.sub).filter { it.isNotEmpty() }.joinToString(", "),
                            enabled = current && model.stage == MarketDayModel.Stage.choosing) { model.choose(k) }
                        .testTag(if (current) "stall.$k" else "")) {
                        MDStall(o, (k + i) % 4, bw, if (st.kind == MDKind.treat && k == 1) bh * 0.8f else bh, lit, done, mdKeepers[(k + i * 2) % mdKeepers.size])
                    }
                }
            }
        }
    }
}

@Composable
private fun MDDonkeyView(model: MarketDayModel, w: Float, groundY: Float, clock: State<Double>, pos: () -> Double) {
    val measurer = rememberTextMeasurer()
    // Trots toward the chosen stall (and back to the road after).
    var dx = 0f
    val st = model.stop
    val c = model.chosen
    if (st != null && c != null && st.kind != MDKind.change && (model.stage == MarketDayModel.Stage.trotting || model.stage == MarketDayModel.Stage.done)) {
        val n = max(1, st.options.size).toFloat()
        val bw = min(180f, (w - 20 - 8 * (n - 1)) / n)
        val total = n * bw + 8 * (n - 1)
        val cx = (w - total) / 2 + c * (bw + 8) + bw / 2
        dx = max(-w * 0.1f, min(w * 0.28f, cx - w * 0.62f))   // (the cart stays on screen)
    }
    val dxA by animateFloatAsState(dx, swiftSpring(0.5, 0.8), label = "dx")
    val shake = remember { Animatable(model.lastMiss.toFloat()) }
    LaunchedEffect(model.lastMiss) { shake.animateTo(model.lastMiss.toFloat(), com.timpsonlyceum.ludus.core.linear(0.4)) }
    val mood = if (model.stage == MarketDayModel.Stage.done) model.right else null
    val stage = model.stage
    val haul = model.haul
    val unloaded = model.unloaded
    PtCanvas(Modifier
        .layerPosition { Offset(w * 0.42f + dxA + marketShake(shake.value), groundY + 70) }
        .size(256.dp, 150.dp)) {
        val p = pos()
        val gait = if (stage == MarketDayModel.Stage.travel) sin(p * w / 16)
        else if (stage == MarketDayModel.Stage.trotting) sin(clock.value * 16) else 0.0
        val roll = p * w / 26 + dxA / 26.0
        mdDonkey(measurer, gait, roll, mood, haul, unloaded)
    }
}

/** One thing hopping from the cart in through the front door. */
@Composable
private fun MDHop(text: String, from: Offset, to: Offset) {
    val go = remember { Animatable(0f) }
    val gone = remember { Animatable(0f) }
    LaunchedEffect(Unit) { go.animateTo(1f, easeInOut(0.5)) }
    LaunchedEffect(Unit) { gone.animateTo(1f, easeIn(0.15, delay = 0.45)) }
    LuText(text, sysFont(28f), maxLines = 1, modifier = Modifier.layerPosition {
        Offset(from.x + (to.x - from.x) * go.value, from.y + (to.y - from.y) * go.value)
    }.graphicsLayer {
        val s = 1.15f + (0.55f - 1.15f) * go.value
        scaleX = s; scaleY = s; alpha = 1 - gone.value
    })
}

/** "−35¢" rising from the purse when you pay. */
@Composable
private fun MDPayFloat(text: String, modifier: Modifier) {
    val go = remember { Animatable(0f) }
    LaunchedEffect(Unit) { go.animateTo(1f, easeOut(1.2)) }
    Box(modifier) {
        LuText(text, luFont(20f).shadow(Color.Black.opacity(0.5f), 2f, density = androidx.compose.ui.platform.LocalDensity.current.density), colorHex(0xffe08a), maxLines = 1,
            modifier = Modifier.graphicsLayer { translationY = (10 + 40 * go.value) * density; alpha = 1 - go.value })
    }
}

/** The bakery: the baker, the bread's price, what you pay with, and the change choices. */
@Composable
private fun MDBakery(model: MarketDayModel, st: MDStop, current: Boolean, w: Float, h: Float) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val shape = RoundedCornerShape(10.dp)
        Box(Modifier
            .size(min(w - 30, 380f).dp, min(150f, max(110f, h - 120)).dp)
            .dropShadow(shape, Color.Black.opacity(0.25f), 4.dp, y = 3.dp)
            .drawWithContent {
                drawContent()
                val k = density
                drawRoundRect(colorHex(0x4e2e15), Offset(1.5f * k, 1.5f * k), Size(size.width - 3 * k, size.height - 3 * k), CornerRadius(8.5f * k), style = Stroke(3 * k))
            }
            .clip(shape)
            .drawBehind { drawRect(colorHex(0xfdf3d7)) }) {
            Column {
                PtCanvas(Modifier.fillMaxWidth().height(26.dp)) { sz ->
                    val sw = sz.width / 8
                    for (k in 0 until 8) drawRect(colorHex(if (k % 2 == 0) 0xd9a13b else 0xfaf1dc), Offset(k * sw, 0f), Size(sw + 0.5f, 26f))
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically) {
                    LuText("👩‍🍳", sysFont(46f), maxLines = 1)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        LuText("🍞🥖🍞", sysFont(26f), maxLines = 1)
                        LuText("Bread ${usMoney(st.bread)}", luFont(22f), colorHex(Lu.inkDark), maxLines = 1, minimumScaleFactor = 0.7f)
                    }
                    val kind = USMoney.of(st.tender)
                    if (current && st.tender > 0 && !st.noMoney && kind != null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            LuText("YOU PAY", luFont(12f, Heavy).tracking(1f), colorHex(0x6e4524), maxLines = 1)
                            USMoneyView(kind, if (kind.isBill) 30f else 46f)
                        }
                    } else if (!st.noMoney && st.purseAt > 0 && current) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            LuText("YOU HAVE", luFont(12f, Heavy).tracking(1f), colorHex(0x6e4524), maxLines = 1)
                            LuText("👛 " + usMoney(st.purseAt), luFont(18f), colorHex(Lu.inkDark), maxLines = 1)
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().height(104.dp).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (current && st.options.isNotEmpty()) for (k in st.options.indices) MDChangeButton(model, st, k, Modifier.weight(1f))
        }
    }
}

@Composable
private fun MDChangeButton(model: MarketDayModel, st: MDStop, k: Int, modifier: Modifier) {
    val o = st.options[k]
    val done = model.stage == MarketDayModel.Stage.done
    val lit: Int? = if (done) (if (k == st.correct) Lu.mint else if (k == model.chosen) Lu.coral else null) else null
    val grow by animateFloatAsState(if (lit == Lu.mint && !LudusMotion.reduced) 1.05f else 1f, swiftSpring(0.3, 0.6), label = "chg")
    Box(modifier
        .fillMaxSize()
        .graphicsLayer { scaleX = grow; scaleY = grow; alpha = if (done && lit == null) 0.55f else 1f }
        .answerMark(if (done) (if (k == st.correct) AnswerVerdict.right else if (k == model.chosen) AnswerVerdict.wrong else null) else null, 24.dp)
        .drawBehind {
            val d = density
            drawRoundRect(colorHex(lit ?: 0xf3e2bd), cornerRadius = CornerRadius(14 * d))
            drawRoundRect(colorHex(0x7a4b25), Offset(1.5f * d, 1.5f * d), Size(size.width - 3 * d, size.height - 3 * d), CornerRadius(12.5f * d), style = Stroke(3 * d))
        }
        .tap(o.title, enabled = model.stage == MarketDayModel.Stage.choosing) { model.choose(k) }
        .testTag("change.$k")
        .padding(6.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LuText(o.title, luFont(if (o.title.length > 6) 17f else 22f), colorHex(Lu.inkDark), maxLines = 1, minimumScaleFactor = 0.75f)
            if (o.pennies > 0) MDPennies(o.pennies, 110f)
            else if (o.coins.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    for (r in o.coins.indices step 5) {
                        Row(horizontalArrangement = Arrangement.spacedBy((-3).dp)) {
                            for (j in r until min(o.coins.size, r + 5)) USMoneyView(o.coins[j], 20f, false)
                        }
                    }
                }
            }
        }
    }
}

/** The shopping list (what's still to buy, ticked or crossed) and the purse. */
@Composable
private fun MDListBar(model: MarketDayModel) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(50.dp)
            .dropShadow(RoundedCornerShape(12.dp), Color.Black.opacity(0.2f), 4.dp, y = 2.dp)
            .drawBehind {
                val k = density
                drawRoundRect(colorHex(0xf6e6c2), cornerRadius = CornerRadius(12 * k))
                drawRoundRect(colorHex(0xc9a46a), Offset(k, k), Size(size.width - 2 * k, size.height - 2 * k), CornerRadius(11 * k), style = Stroke(2 * k))
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        // A four-thing list draws everything a size down (pictures, gaps, the scroll and the purse),
        // so a purse like "$24.04" fits at one size on every phone instead of being shrunk to fit.
        val four = model.list.size >= 4
        val pic = if (four) 16f else 20f
        LuText("📜", sysFont(if (four) 18f else 22f), maxLines = 1)
        Row(horizontalArrangement = Arrangement.spacedBy(if (four) 3.dp else 5.dp), verticalAlignment = Alignment.CenterVertically) {
            model.list.forEachIndexed { k, item ->
                val s = model.got.getOrElse(k) { MarketDayModel.Got.pending }
                val mark by animateFloatAsState(if (s != MarketDayModel.Got.pending) 1f else 0f, swiftSpring(0.3, 0.6), label = "mark")
                Box {
                    Row(Modifier
                        .graphicsLayer { alpha = if (s == MarketDayModel.Got.missed) 0.6f else 1f }
                        .drawBehind { drawRoundRect(Color.White.opacity(if (s == MarketDayModel.Got.pending) 0.5f else 0.85f), cornerRadius = CornerRadius(8 * density)) }
                        .padding(horizontal = if (four) 3.dp else 5.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(1.dp), verticalAlignment = Alignment.CenterVertically) {
                        // Apple Color Emoji draws a 16–20 pt picture ~1.3× as wide as Noto at the app's
                        // usual 0.86× (measured on the list: a 19.4 pt melon against 14.9 pt), with a
                        // wider box; at the shared scale every chip came out ~7 pt narrower than on
                        // iOS and the picture butted against its price. Draw the list's pictures up.
                        LuText(item.first, sysFont(pic * 1.25f).copy(lineHeight = (pic * 1.2f).sp), maxLines = 1)
                        if (item.second.isNotEmpty()) LuText(item.second, luFont(13f), colorHex(0x4e2e15), maxLines = 1)
                    }
                    if (s != MarketDayModel.Got.pending || mark > 0.01f) {
                        Box(Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp).size(18.dp)
                            .graphicsLayer { scaleX = mark; scaleY = mark }
                            .drawBehind { drawCircle(colorHex(if (s == MarketDayModel.Got.bought) 0x3f8f4a else 0xc0392b)) },
                            contentAlignment = Alignment.Center) {
                            LuText(if (s == MarketDayModel.Got.bought) "✓" else "✗", luFont(13f), Color.White, maxLines = 1)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f).widthIn(min = 4.dp))
        Row(Modifier
            .drawBehind {
                val k = density
                val r = CornerRadius(size.height / 2)
                drawRoundRect(colorHex(0xffe9a8), cornerRadius = r)
                drawRoundRect(colorHex(0xc9a46a), Offset(k, k), Size(size.width - 2 * k, size.height - 2 * k), CornerRadius(size.height / 2 - k), style = Stroke(2 * k))
            }
            .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            LuText("👛", sysFont(22f), maxLines = 1)
            LuText(usMoney(model.purse), luFont(if (four) 18f else 20f).mono(), colorHex(0x4e2e15), maxLines = 1, minimumScaleFactor = 0.5f)
        }
    }
}

/** The question sign: the ask (≤ 2 lines), a fixed row for the hint / the working, and a thin bell bar. */
@Composable
private fun MDSign(model: MarketDayModel) {
    val st = model.stop
    val choosing = model.stage == MarketDayModel.Stage.choosing || model.stage == MarketDayModel.Stage.trotting
    val icon = when (model.stage) {
        MarketDayModel.Stage.setOff -> "📜"
        MarketDayModel.Stage.travel -> "🫏"
        MarketDayModel.Stage.home -> "🏠"
        else -> when (st?.kind) {
            null -> "🛒"
            MDKind.cheaper, MDKind.decimal, MDKind.percent, MDKind.b2g1 -> "🏷️"
            MDKind.deal -> "⚖️"
            MDKind.treat -> "🤔"
            MDKind.change -> "🪙"
        }
    }
    val title = when (model.stage) {
        MarketDayModel.Stage.setOff -> "Today's shopping list!"
        MarketDayModel.Stage.travel -> if (model.at >= model.stops.size) "Home we go!" else "Trot on to the next stall…"
        MarketDayModel.Stage.home -> model.homeLine
        else -> st?.ask ?: ""
    }
    val line = when (model.stage) {
        MarketDayModel.Stage.setOff -> "Buy everything — and keep enough for the bread (${model.list.lastOrNull()?.second ?: ""})"
        MarketDayModel.Stage.travel -> if (st == null) "" else if (st.kind == MDKind.change) "Next stop: the bakery 🍞"
        else if (st.kind == MDKind.treat) "Next stop: the sweet stall 🍬" else "Next stop: ${st.name} ${st.pic}"
        MarketDayModel.Stage.home -> if (model.got.contains(MarketDayModel.Got.missed)) "Spend carefully, and the bread money lasts." else ""
        MarketDayModel.Stage.done -> if (st == null) "" else {
            val head = if (model.right == true) "Hee-haw! " else ""
            if (model.note.isEmpty()) head + st.why else model.note + " " + st.why
        }
        else -> st?.hint ?: ""
    }
    val lineHex = if (model.stage == MarketDayModel.Stage.done) (if (model.right == true) 0xb8f0a8 else Lu.gold) else 0xe8d3a8
    val clock = rememberGameTime(model.phase, moving = model.deadline != null)
    Column(
        Modifier
            .fillMaxWidth()
            .dropShadow(RoundedCornerShape(12.dp), Color.Black.opacity(0.3f), 5.dp, y = 3.dp)
            .drawBehind {
                val k = density
                drawRoundRect(Brush.verticalGradient(listOf(colorHex(0x6e4524), colorHex(0x4e2e15))), cornerRadius = CornerRadius(12 * k))
                drawRoundRect(colorHex(0xc9a46a), Offset(1.5f * k, 1.5f * k), Size(size.width - 3 * k, size.height - 3 * k), CornerRadius(10.5f * k), style = Stroke(3 * k))
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(56.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            LuText(icon, sysFont(32f), maxLines = 1)
            LuText(title, luFont(if (title.length > 40) 18f else 21f, Heavy), colorHex(0xfdf3d7), maxLines = 2, minimumScaleFactor = 0.65f,
                modifier = Modifier.weight(1f))
            if (choosing) LibrarySpeakerButton(size = 38f) { model.sayAgain() }
        }
        // SwiftUI's frame(minHeight: 38, maxHeight: 56) in this VStack is offered more than 56, so
        // the row is always 56 tall there (the line centred in it).
        Row(Modifier.fillMaxWidth().height(56.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            val r = model.right
            if (model.stage == MarketDayModel.Stage.done && r != null) AnswerMark(if (r) AnswerVerdict.right else AnswerVerdict.wrong, 22.dp)
            LuText(line, luFont(15f, Heavy), colorHex(lineHex), maxLines = 3, minimumScaleFactor = 0.7f, modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().height(10.dp).graphicsLayer { alpha = if (model.patience > 0 && choosing && st != null) 1f else 0f },
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            LuText("🔔", sysFont(11f), maxLines = 1)
            Box(Modifier.weight(1f).height(6.dp).drawBehind {
                val f = patienceLeft(model.deadline, model.patience, clock.value)
                val rr = CornerRadius(size.height / 2)
                drawRoundRect(Color.Black.opacity(0.3f), cornerRadius = rr)
                drawRoundRect(colorHex(if (f < 0.3f) Lu.coral else Lu.mint), size = Size(max(0f, size.width * f), size.height), cornerRadius = rr)
            })
        }
    }
}

@Suppress("unused")
private val mdFormat = Locale.US
