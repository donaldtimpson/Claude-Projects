package com.timpsonlyceum.ludus.games.vesuvius

import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.iosLineBox
import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.diceShuffled
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.fadeLayer
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.GameSpec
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
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.fixedSize
import com.timpsonlyceum.ludus.core.layerPosition
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.luShade
import com.timpsonlyceum.ludus.core.measureTextPt
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.rememberGameTime
import com.timpsonlyceum.ludus.core.rounded
import com.timpsonlyceum.ludus.core.shadow
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.kit.ArcadeLayout
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.LibrarySpeakerButton
import androidx.compose.runtime.LaunchedEffect
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

// MARK: - Eureka! Archimedes' Bath (EurekaBathView.swift — Vesuvius · Science: density, sink & float)
//
// Old Archimedes soaks in a Roman bath. Things arrive on the shelf above the water; the child
// PREDICTS — sink or float? — and the moment they answer, the thing drops in and does what it really
// would: a floater plunges, bobs and settles with the right share of itself underwater (density ÷ the
// liquid's), a sinker drifts down (slowly if only a little denser, fast if metal), trailing bubbles.
// Every answer ends with one line of why. Five right in a row and Archimedes leaps out shouting
// "Eureka!". Content kinds fade in by `tier` (all off `d`), exactly as iOS. No clock at any level.

// MARK: Content

private sealed class EBArt {
    data class emoji(val e: String) : EBArt()
    data object duck : EBArt()
    data object clayLump : EBArt()
    data object clayBoat : EBArt()
    data object peeledOrange : EBArt()
    data object cork : EBArt()
    data object marble : EBArt()
    data object goldRing : EBArt()
    data class block(val c: Int) : EBArt()      // a wooden block of this colour
    data class cube(val c: Int) : EBArt()       // a test block (compute rounds)
}

private data class EBItem(
    val name: String,          // shown under it ("Rubber duck")
    val noun: String,          // in sentences ("the rubber duck")
    val art: EBArt,
    val rho: Double,           // g/cm³ — the WHOLE object, air inside included
    val size: Float = 1f,      // drawing scale (1 ≈ 60 pt)
    val why: String = "",      // one line: what it does in fresh water, and why
    val plural: Boolean = false,
) {
    fun does(verb: String): String = if (plural) verb else verb + "s"
    val itIs: String get() = if (plural) "they're" else "it's"
    val isAre: String get() = if (plural) "are" else "is"

    /** Drawn box (w, h) in points. */
    val box: Size
        get() {
            val s = 74 * size
            return when (art) {
                is EBArt.emoji -> Size(s, s)
                EBArt.duck -> Size(s, s * 0.86f)
                EBArt.clayLump -> Size(s, s * 0.62f)
                EBArt.clayBoat -> Size(s * 1.3f, s * 0.5f)
                EBArt.peeledOrange, EBArt.marble, EBArt.goldRing -> Size(s * 0.9f, s * 0.9f)
                EBArt.cork -> Size(s * 0.62f, s * 0.78f)
                is EBArt.block -> Size(s, s * 0.62f)
                is EBArt.cube -> Size(s * 0.86f, s * 0.86f)
            }
        }
}

private enum class EBLiquid {
    water, salty, oil, syrup, mercury;

    val rho: Double
        get() = when (this) {
            water -> 1.0
            salty -> 1.2      // saturated brine ≈ 1.2 (the Dead Sea is ≈ 1.24)
            oil -> 0.9        // cooking oil ≈ 0.91–0.93
            syrup -> 1.3      // corn / golden syrup ≈ 1.3–1.4
            mercury -> 13.5   // 13.53 at room temperature
        }
    val label: String
        get() = when (this) {
            water -> "water"
            salty -> "very salty water"
            oil -> "oil"
            syrup -> "syrup"
            mercury -> "mercury"
        }
    val colors: Triple<Int, Int, Double>
        get() = when (this) {
            water -> Triple(0x9ad8f2, 0x2f86b8, 0.52)
            salty -> Triple(0xb6e8dc, 0x3c9f98, 0.58)
            oil -> Triple(0xf5dc78, 0xc9962a, 0.68)
            syrup -> Triple(0xc9782c, 0x6b2e0c, 0.84)
            mercury -> Triple(0xeef0f3, 0x8a929c, 0.93)
        }
    /** Archimedes stays in for water and brine; for anything else he climbs out onto a plank. */
    val bathable: Boolean get() = this == water || this == salty
}

private object EB {
    // Tier 0 — the obvious ones.
    val rock = EBItem("Rock", "the rock", EBArt.emoji("🪨"), 2.6, 0.95f, "A rock is heavy for its size — it sinks!")
    val duck = EBItem("Rubber duck", "the rubber duck", EBArt.duck, 0.12, why = "A rubber duck is full of air — it floats!")
    val key = EBItem("Iron key", "the iron key", EBArt.emoji("🗝️"), 7.9, 0.9f, "Iron is heavy for its size — the key sinks!")
    val anchor = EBItem("Anchor", "the anchor", EBArt.emoji("⚓"), 7.9, 1.05f, "An iron anchor is made to sink — and it does!")
    val ball = EBItem("Ball", "the ball", EBArt.emoji("⚽"), 0.08, why = "A ball is full of air — it floats!")
    val leaf = EBItem("Leaf", "the leaf", EBArt.emoji("🍃"), 0.3, 0.85f, "A leaf is light and thin — it floats!")
    val feather = EBItem("Feather", "the feather", EBArt.emoji("🪶"), 0.1, 0.9f, "A feather is light as air — it floats!")
    val spoon = EBItem("Metal spoon", "the spoon", EBArt.emoji("🥄"), 7.9, 0.9f, "A metal spoon is heavy for its size — it sinks!")
    val boat = EBItem("Toy boat", "the toy boat", EBArt.emoji("⛵"), 0.3, 1.05f, "Boats are made to float — and it does!")
    val ice = EBItem("Ice", "the ice", EBArt.emoji("🧊"), 0.917, 0.9f, "Ice is a little lighter than water — it floats!")
    val balloon = EBItem("Balloon", "the balloon", EBArt.emoji("🎈"), 0.02, why = "A balloon is full of air — it floats!")
    val brick = EBItem("Brick", "the brick", EBArt.emoji("🧱"), 1.9, 0.9f, "A brick is heavy for its size — it sinks!")
    val obviousSink = listOf(rock, key, anchor, spoon, brick)
    val obviousFloat = listOf(duck, ball, leaf, feather, boat, balloon)

    // Tier 1 — surprises.
    val log = EBItem("Big log", "the big log", EBArt.emoji("🪵"), 0.6, 1.55f, "A big log floats — wood is lighter than the same amount of water.")
    val coin = EBItem("Tiny coin", "the tiny coin", EBArt.emoji("🪙"), 8.0, 0.5f, "Tiny, but metal is heavy for its size — the coin sinks.")
    val apple = EBItem("Apple", "the apple", EBArt.emoji("🍎"), 0.8, 0.85f, "An apple is about a quarter air — it floats!")
    val grapes = EBItem("Grapes", "the grapes", EBArt.emoji("🍇"), 1.08, 0.75f, "Grapes are a little denser than water — they sink.", plural = true)
    val pumpkin = EBItem("Big pumpkin", "the big pumpkin", EBArt.emoji("🎃"), 0.6, 1.4f, "A big pumpkin is hollow inside — it floats!")
    val egg = EBItem("Fresh egg", "the egg", EBArt.emoji("🥚"), 1.08, 0.75f,
        "A fresh egg is a bit denser than water — it sinks. (An old egg floats — it gains an air pocket.)")
    val potato = EBItem("Potato", "the potato", EBArt.emoji("🥔"), 1.08, 0.85f, "A potato is a little denser than water — it sinks.")
    val orange = EBItem("Orange", "the orange", EBArt.emoji("🍊"), 0.85, 0.85f, "Its peel is full of tiny air pockets — the orange floats!")
    val candle = EBItem("Candle", "the candle", EBArt.emoji("🕯️"), 0.9, 0.95f, "Candle wax is a little lighter than water — it floats.")
    val pencil = EBItem("Pencil", "the pencil", EBArt.emoji("✏️"), 0.6, 0.9f, "A pencil is mostly wood — it floats!")
    val bread = EBItem("Bread", "the bread", EBArt.emoji("🍞"), 0.25, 0.9f, "Bread is full of air bubbles — it floats!")
    val marble = EBItem("Glass marble", "the marble", EBArt.marble, 2.5, 0.45f, "Tiny, but glass is heavy for its size — the marble sinks.")
    val ring = EBItem("Gold ring", "the gold ring", EBArt.goldRing, 19.3, 0.55f, "Gold is over 19 times denser than water — the ring sinks.")
    val surpriseSink = listOf(coin, grapes, egg, potato, marble, ring)
    val surpriseFloat = listOf(log, apple, pumpkin, orange, candle, pencil, bread, ice)

    /** Pairs for "which one sinks / floats?": (big, small). In most the BIG one floats. */
    val sizePairs = listOf(log to coin, pumpkin to grapes, log to marble, pumpkin to ring, log to key, pumpkin to coin)
    val plainPairs = listOf(anchor to feather, brick to balloon, rock to leaf)

    // Tier 3 — shape.
    val clayLump = EBItem("Clay lump", "the clay lump", EBArt.clayLump, 1.8, 1.0f,
        "Squashed into a lump, the clay pushes aside only a little water — it sinks.")
    val clayBoat = EBItem("Clay boat", "the clay boat", EBArt.clayBoat, 0.4, 1.0f,
        "Same clay — but the hollow boat pushes aside lots of water, so it floats!")
    val bolt = EBItem("Steel bolt", "the steel bolt", EBArt.emoji("🔩"), 7.9, 0.7f, "Solid steel is 8 times denser than water — the bolt sinks.")
    val ship = EBItem("Steel ship", "the steel ship", EBArt.emoji("🚢"), 0.3, 1.25f,
        "A steel ship is hollow and full of air — the whole ship is less dense than water.")
    val peeled = EBItem("Peeled orange", "the peeled orange", EBArt.peeledOrange, 1.04, 0.8f,
        "Without its airy peel the orange is a bit denser than water — it sinks!")
    val ebony = EBItem("Ebony wood", "the ebony", EBArt.block(0x2e2622), 1.2, 0.9f,
        "Ebony is about 1.2 g/cm³ — the wood that sinks! Not all wood floats.")

    // Tier 5 — how much is underwater.
    val corkI = EBItem("Cork", "the cork", EBArt.cork, 0.24, 1.0f)
    val pine = EBItem("Pine block", "the pine block", EBArt.block(0xe6c58c), 0.5, 1.0f)
    val oak = EBItem("Oak block", "the oak block", EBArt.block(0xa8713e), 0.75, 1.0f)
    val fractionPool = listOf(corkI, pine, oak, ice, candle)
    val rankPool = listOf(duck, corkI, pine, oak, ice)

    val fractions: List<Pair<Double, String>> = listOf(0.25 to "¼", 0.5 to "½", 0.75 to "¾", 0.9 to "9/10")
}

private sealed class EBChoiceStyle {
    data object sink : EBChoiceStyle()
    data object float : EBChoiceStyle()
    data class item(val i: Int) : EBChoiceStyle()
    data class fraction(val f: Double) : EBChoiceStyle()
    data object text : EBChoiceStyle()
}

private data class EBChoice(val label: String, val style: EBChoiceStyle)

private data class EBRound(
    var kind: Kind = Kind.obvious,
    var items: List<EBItem> = listOf(EB.rock),   // what drops on the reveal
    var context: EBItem? = null,                 // already in the bath (shape rounds)
    var liquid: EBLiquid = EBLiquid.water,
    var ask: String = "Sink or float?",
    var say: String = "Sink or float?",
    var tablet: List<String> = emptyList(),
    var choices: List<EBChoice> = sinkFloat,
    var answer: Int = 0,
    var verdict: String = "It sinks!",
    var why: String = "",
    var mass: Double = 0.0, var volume: Double = 0.0,
    var pure: Boolean = false,
) {
    enum class Kind { obvious, surprise, pair, shape, salty, fraction, rank, compute, density, crown }

    val itemChoices: Boolean get() = choices.firstOrNull()?.style is EBChoiceStyle.item
}

private val sinkFloat = listOf(EBChoice("Sinks", EBChoiceStyle.sink), EBChoice("Floats", EBChoiceStyle.float))

/** "1.5", "0.95", "2", "0.67". */
private fun ebFmt(x: Double): String {
    if (abs(x - x.rounded()) < 1e-9) return x.rounded().toInt().toString()
    var s = String.format(Locale.US, "%.2f", x)
    while (s.endsWith("0")) s = s.dropLast(1)
    return s
}

/** A (density, volume) pair from `rhos` whose mass comes out a whole number of grams. */
private fun ebWhole(rhos: List<Double>): Pair<Double, Double> {
    val vols = listOf(8.0, 10.0, 20.0, 25.0, 40.0, 50.0)
    val ok = rhos.flatMap { r -> vols.mapNotNull { v -> if (abs(r * v - (r * v).rounded()) < 1e-9) r to v else null } }
    return ok.dicePick() ?: ((rhos.firstOrNull() ?: 2.0) to 10.0)
}

private fun ebCap(s: String): String = s.take(1).uppercase() + s.drop(1)

/** One round of the given kind. Pure (the self-check calls it). */
private fun ebRound(kind: EBRound.Kind, d: Double, recent: List<String>, wantSink: Boolean): EBRound {
    val r = EBRound()
    r.kind = kind
    fun pick(pool: List<EBItem>): EBItem = pool.filter { !recent.contains(it.name) }.dicePick() ?: pool.dicePick()!!
    fun single(it: EBItem, liquid: EBLiquid = EBLiquid.water, why: String? = null) {
        r.items = listOf(it)
        r.liquid = liquid
        r.choices = sinkFloat
        val sinks = it.rho > liquid.rho
        r.answer = if (sinks) 0 else 1
        r.verdict = if (it.plural) (if (sinks) "They sink!" else "They float!") else (if (sinks) "It sinks!" else "It floats!")
        r.why = why ?: it.why
        r.ask = "${it.name}: sink or float?"
        r.say = r.ask
    }
    when (kind) {
        EBRound.Kind.obvious -> single(pick(if (wantSink) EB.obviousSink else EB.obviousFloat))
        EBRound.Kind.surprise -> single(pick(if (wantSink) EB.surpriseSink else EB.surpriseFloat))
        EBRound.Kind.pair -> {
            val surprising = LudusDice.unit() < 0.75
            val (a, b) = (if (surprising) EB.sizePairs else EB.plainPairs).dicePick()!!
            val pair = if (LudusDice.coin()) listOf(a, b) else listOf(b, a)
            val askSink = LudusDice.coin()
            r.items = pair
            r.choices = pair.mapIndexed { i, e -> EBChoice(e.name, EBChoiceStyle.item(i)) }
            r.answer = pair.indexOfFirst { (it.rho > 1) == askSink }
            val sinker = pair.first { it.rho > 1 }
            val floater = pair.first { it.rho < 1 }
            r.ask = if (askSink) "Which one sinks?" else "Which one floats?"
            r.say = r.ask
            r.verdict = if (askSink) "${ebCap(sinker.noun)} ${sinker.does("sink")}!" else "${ebCap(floater.noun)} ${floater.does("float")}!"
            val their = { x: EBItem -> if (x.plural) "their" else "its" }
            r.why = if (surprising)
                "Size doesn't decide! ${ebCap(floater.noun)} ${floater.does("float")}; ${sinker.noun} ${sinker.does("sink")} — ${sinker.itIs} heavy for ${their(sinker)} size."
            else "${ebCap(sinker.noun)} ${sinker.isAre} heavy for ${their(sinker)} size; ${floater.noun} ${floater.isAre} light for ${their(floater)} size."
        }
        EBRound.Kind.shape -> {
            val sets: List<Triple<EBItem?, EBItem, String>> = listOf(
                Triple(EB.clayLump, EB.clayBoat, "This clay lump sank. Same clay, made into a boat:"),
                Triple(EB.clayBoat, EB.clayLump, "This clay boat floats. Squash it into a lump:"),
                Triple(EB.bolt, EB.ship, "A steel bolt sinks. A whole ship of steel:"),
                Triple(EB.ship, EB.bolt, "A steel ship floats. A solid steel bolt:"),
                Triple(EB.orange, EB.peeled, "An orange floats. Peel it:"),
                Triple(null, EB.ebony, "Ebony is a kind of wood:"),
            )
            val fit = sets.filter { (it.second.rho > 1) == wantSink }
            val s = fit.filter { !recent.contains(it.second.name) }.dicePick() ?: fit.dicePick()!!
            single(s.second)
            r.context = s.first
            r.ask = "${s.third} sink or float?"
            r.say = r.ask
        }
        EBRound.Kind.salty -> {
            // Mostly the ones salt changes; sometimes one it can't.
            val changed = listOf(EB.egg, EB.potato)
            val unchanged = if (wantSink) listOf(EB.rock, EB.coin, EB.key) else listOf(EB.ice, EB.apple, EB.log)
            val it = if (LudusDice.unit() < 0.65) pick(changed) else pick(unchanged)
            val why = if (it == EB.egg || it == EB.potato) {
                if (d < 6.5) "Salt makes the water denser than ${it.noun} — now it floats!"
                else "Salty water is 1.2 g/cm³; ${it.noun} is only about ${ebFmt(it.rho)} — it floats!"
            } else if (it.rho > 1.2) {
                "Even salty water is far less dense than ${it.noun} — it still sinks."
            } else {
                "It floated in fresh water — salty water is denser still, so it floats even higher."
            }
            single(it, EBLiquid.salty, why)
            r.ask = "Very salty water! ${it.name}: sink or float?"
            r.say = r.ask
        }
        EBRound.Kind.fraction -> {
            val it = pick(EB.fractionPool)
            r.items = listOf(it)
            val best = EB.fractions.minBy { f -> abs(f.first - it.rho) }
            val others = EB.fractions.filter { f -> f.first != best.first }.diceShuffled().take(2)
            val opts = (listOf(best) + others).sortedBy { o -> o.first }
            r.choices = opts.map { o -> EBChoice(o.second, EBChoiceStyle.fraction(o.first)) }
            r.answer = opts.indexOfFirst { o -> o.first == best.first }
            r.ask = "About how much of ${it.noun} is underwater?"
            r.say = r.ask
            r.verdict = "About ${best.second} underwater!"
            r.why = if (it == EB.ice) "Ice is about 9/10 as dense as water — so 9/10 hides underwater, like an iceberg."
            else "${ebCap(it.noun)} is about ${best.second} as dense as water, so about ${best.second} of it is underwater."
        }
        EBRound.Kind.rank -> {
            var trio: List<EBItem> = emptyList()
            for (n in 0 until 200) {
                val t = EB.rankPool.diceShuffled().take(3)
                val ok = t.indices.all { i -> t.indices.all { j -> i == j || abs(t[i].rho - t[j].rho) >= 0.15 } }
                if (ok) { trio = t; break }
            }
            if (trio.isEmpty()) trio = listOf(EB.corkI, EB.pine, EB.ice).diceShuffled()
            val highest = LudusDice.coin()
            r.items = trio
            r.choices = trio.mapIndexed { i, e -> EBChoice(e.name, EBChoiceStyle.item(i)) }
            val lo = trio.indices.minBy { trio[it].rho }
            val hi = trio.indices.maxBy { trio[it].rho }
            r.answer = if (highest) lo else hi
            r.ask = if (highest) "Which floats highest?" else "Which floats lowest — most underwater?"
            r.say = r.ask
            r.verdict = if (highest) "${ebCap(trio[lo].noun)} floats highest!" else "${ebCap(trio[hi].noun)} sits lowest!"
            r.why = if (highest) "${ebCap(trio[lo].noun)} is the least dense, so the least of it is underwater."
            else "${ebCap(trio[hi].noun)} is the densest (closest to water), so the most of it is underwater."
        }
        EBRound.Kind.compute -> {
            val roll = LudusDice.unit()
            val liquid = if (roll < 0.3) EBLiquid.water else if (roll < 0.55) EBLiquid.oil else if (roll < 0.8) EBLiquid.syrup
            else (if (d >= 8.8) EBLiquid.mercury else EBLiquid.water)
            val l = liquid.rho
            val rhos: List<Double> = when (liquid) {
                EBLiquid.oil -> if (wantSink) listOf(0.96, 1.1, 1.2) else listOf(0.6, 0.75, 0.8)      // 0.96: floats in water, sinks in oil
                EBLiquid.syrup -> if (wantSink) listOf(1.4, 1.5, 2.0) else listOf(0.96, 1.1, 1.2)    // 1.1–1.2: sink in water, float in syrup
                EBLiquid.mercury -> if (wantSink) listOf(19.3) else listOf(7.9, 11.3, 8.9)
                else -> if (wantSink) listOf(1.2, 1.25, 1.5, 2.0, 2.5) else listOf(0.6, 0.75, 0.8, 0.9)
            }
            val (rho0, vol) = ebWhole(rhos)
            val mass = (rho0 * vol).rounded()
            val rho = mass / vol
            val names = mapOf(7.9 to "Iron", 11.3 to "Lead", 8.9 to "Copper", 19.3 to "Gold")
            val merc = liquid == EBLiquid.mercury
            val it = EBItem(if (merc) "${names[rho] ?: "Metal"} block" else "Block", "the block",
                EBArt.cube(if (merc) (if (rho > 15) 0xe8c04a else if (rho > 10) 0x7d8590 else if (rho > 8.5) 0xc2774a else 0x6e6a66)
                else listOf(0x8a9aa8, 0xb98a5e, 0x7da387, 0xb07ab0).dicePick()!!),
                rho, 0.85f)
            val sinks = rho > l
            r.mass = mass; r.volume = vol
            r.items = listOf(it); r.liquid = liquid
            r.choices = sinkFloat
            r.answer = if (sinks) 0 else 1
            val tab = mutableListOf("${it.name}: ${ebFmt(mass)} g, ${ebFmt(vol)} cm³", "${ebCap(liquid.label)}: ${ebFmt(l)} g per cm³")
            if (d < 9.5) tab.add("density = mass ÷ volume")
            r.tablet = tab
            r.ask = "Sink or float in ${liquid.label}?"
            r.say = r.ask
            r.verdict = if (sinks) "It sinks!" else "It floats!"
            r.why = "${ebFmt(mass)} ÷ ${ebFmt(vol)} = ${ebFmt(rho)} g/cm³ — ${if (sinks) "more" else "less"} than ${liquid.label}'s ${ebFmt(l)}, so it ${if (sinks) "sinks" else "floats"}."
        }
        EBRound.Kind.density -> {
            val rhos = listOf(0.4, 0.5, 0.6, 0.75, 0.8, 1.2, 1.25, 1.5, 2.0, 2.5, 3.0)
            val (rho0, vol) = ebWhole(rhos.filter { (it > 1) == wantSink })
            val mass = (rho0 * vol).rounded()
            val rho = mass / vol
            val right = ebFmt(rho)
            val opts = mutableListOf(right)
            for (w in listOf(vol / mass, rho * 2, rho + 0.5, rho / 2, rho + 1)) {
                val s = ebFmt((w * 100).rounded() / 100)
                if (!opts.contains(s) && opts.size < 3) opts.add(s)
            }
            opts.diceShuffled().let { opts.clear(); opts.addAll(it) }
            val it = EBItem("Block", "the block", EBArt.cube(listOf(0x8a9aa8, 0xb98a5e, 0x7da387, 0xb07ab0).dicePick()!!), rho, 0.85f)
            r.mass = mass; r.volume = vol
            r.items = listOf(it)
            r.choices = opts.map { EBChoice("$it g/cm³", EBChoiceStyle.text) }
            r.answer = opts.indexOf(right)
            val tab = mutableListOf("Block: ${ebFmt(mass)} g", "Volume: ${ebFmt(vol)} cm³")
            if (d < 9.5) tab.add("density = mass ÷ volume")
            r.tablet = tab
            r.ask = "What is the block's density?"
            r.say = r.ask
            val sinks = rho > 1
            r.verdict = "$right g/cm³ — it ${if (sinks) "sinks" else "floats"}!"
            r.why = "${ebFmt(mass)} ÷ ${ebFmt(vol)} = $right g/cm³ — ${if (sinks) "denser" else "less dense"} than water's 1, so it ${if (sinks) "sinks" else "floats"}."
        }
        EBRound.Kind.crown -> {
            val v0 = listOf(20.0, 30.0, 40.0, 50.0, 60.0, 100.0).dicePick()!!
            val mass = (19.3 * v0).rounded()
            val pure = !wantSink                     // (re-using the coin flip)
            var vol = v0
            if (!pure) {
                val silver = listOf(0.2, 0.3, 0.4, 0.5).dicePick()!!
                vol = (mass * (1 - silver) / 19.3 + mass * silver / 10.5).rounded()
            }
            val rho = mass / vol
            r.mass = mass; r.volume = vol; r.pure = pure
            r.items = listOf(EBItem("Crown", "the crown", EBArt.emoji("👑"), rho, 0.8f))
            r.choices = listOf(EBChoice("Pure gold", EBChoiceStyle.text), EBChoice("Not pure!", EBChoiceStyle.text))
            r.answer = if (pure) 0 else 1
            r.tablet = listOf("Crown: ${ebFmt(mass)} g", "Pushes aside ${ebFmt(vol)} cm³ of water", "Pure gold: 19.3 g per cm³")
            r.ask = "The king's crown: is it pure gold?"
            r.say = "Is the king's crown pure gold?"
            r.verdict = if (pure) "Pure gold!" else "A cheat — not pure gold!"
            r.why = if (pure) "${ebFmt(mass)} ÷ ${ebFmt(vol)} = 19.3 g/cm³ — exactly gold's density."
            else "${ebFmt(mass)} ÷ ${ebFmt(vol)} ≈ ${String.format(Locale.US, "%.1f", rho)} g/cm³ — less than gold's 19.3: less dense silver (lighter for its size) was mixed in!"
        }
    }
    return r
}

/** How long the reveal takes to play out (fall + settle), from the physics below. */
private fun ebSettle(r: EBRound): Double =
    r.items.map { if (it.rho > r.liquid.rho) ebFall + ebSinkTime(it.rho - r.liquid.rho) else ebFall + 1.05 }.maxOrNull() ?: 1.3

private const val ebFall = 0.34

/** Sinking time: a barely-denser egg drifts down; metal drops fast. */
private fun ebSinkTime(excess: Double): Double = 0.75 + 1.15 * (1 - min(1.0, excess / 1.5))

private fun ebSelfCheck() {
    val problems = ArrayList<String>()
    var count = 0
    // The catalog: every pool says what the item does in fresh water — check it against density.
    for (it in EB.obviousSink + EB.surpriseSink + listOf(EB.clayLump, EB.bolt, EB.peeled, EB.ebony)) if (!(it.rho > 1.0))
        problems.add("${it.name} listed as a sinker, rho ${it.rho}")
    for (it in EB.obviousFloat + EB.surpriseFloat + listOf(EB.clayBoat, EB.ship) + EB.fractionPool + EB.rankPool) if (!(it.rho < 1.0))
        problems.add("${it.name} listed as a floater, rho ${it.rho}")
    for (it in EB.obviousSink + EB.obviousFloat + EB.surpriseSink + EB.surpriseFloat) if (it.why.isEmpty()) problems.add("${it.name} has no why")
    for (kind in 0..9) {
        for (i in 0 until 800) {
            val d = LudusDice.double(1.0, 11.0)
            val r = ebRound(EBRound.Kind.entries[kind], d, emptyList(), i % 2 == 0)
            count += 1
            val l = r.liquid.rho
            fun bad(s: String) { problems.add("k$kind: $s [${r.ask}]") }
            if (r.answer !in r.choices.indices) { bad("answer out of range"); continue }
            if (r.choices.map { it.label }.toSet().size != r.choices.size) bad("duplicate choices")
            when (r.kind) {
                EBRound.Kind.obvious, EBRound.Kind.surprise, EBRound.Kind.shape, EBRound.Kind.salty, EBRound.Kind.compute -> {
                    if (r.items.size != 1) { bad("items"); continue }
                    val it = r.items[0]
                    val sinks = it.rho > l
                    if (abs(it.rho - l) < 0.03) bad("${it.name} too close to ${r.liquid.label}")
                    if (r.choices[r.answer].style != (if (sinks) EBChoiceStyle.sink else EBChoiceStyle.float)) bad("${it.name} in ${r.liquid.label} answer wrong")
                    if (!r.verdict.contains(if (sinks) "sink" else "float")) bad("verdict")
                    if (r.why.contains("sinks") && !sinks && r.kind != EBRound.Kind.shape) bad("why says sinks")
                    if (r.kind == EBRound.Kind.compute) {
                        if (abs(r.mass / r.volume - it.rho) > 1e-9) bad("mass/volume")
                        if (abs(it.rho - l) < 0.055) bad("compute too close ${it.rho} in $l")
                        if (r.mass != r.mass.rounded()) bad("mass not whole")
                    }
                    r.context?.let { c -> if ((c.rho > 1) == (it.rho > 1)) bad("context does the same thing") }
                }
                EBRound.Kind.pair -> {
                    val want = r.ask.contains("sinks")
                    val matches = r.items.indices.filter { (r.items[it].rho > 1) == want }
                    if (matches != listOf(r.answer)) bad("pair ${r.items.map { it.name }}")
                }
                EBRound.Kind.fraction -> {
                    val it = r.items[0]
                    val st = r.choices[r.answer].style as? EBChoiceStyle.fraction
                    if (st == null) { bad("style"); continue }
                    if (abs(it.rho - st.f) > 0.06) bad("${it.name} rho ${it.rho} vs ${st.f}")
                    for (c in r.choices) if (c != r.choices[r.answer]) {
                        val g = (c.style as? EBChoiceStyle.fraction)?.f
                        if (g != null && abs(it.rho - g) < 0.1) bad("${it.name} distractor $g too close")
                    }
                }
                EBRound.Kind.rank -> {
                    if (!r.items.all { it.rho < 1 }) bad("rank sinker")
                    for (a in r.items) for (b in r.items) if (a != b && abs(a.rho - b.rho) < 0.15) bad("rank gap")
                    val want = if (r.ask.contains("highest")) r.items.minOf { it.rho } else r.items.maxOf { it.rho }
                    if (r.items[r.answer].rho != want) bad("rank answer")
                }
                EBRound.Kind.density -> {
                    val rho = r.mass / r.volume
                    if (r.choices[r.answer].label != "${ebFmt(rho)} g/cm³") bad("density label")
                    if (abs(r.items[0].rho - rho) > 1e-9) bad("density item")
                    if (r.mass != r.mass.rounded()) bad("mass not whole")
                }
                EBRound.Kind.crown -> {
                    val rho = r.mass / r.volume
                    if (r.pure != (abs(rho - 19.3) < 0.05)) bad("crown pure $rho")
                    if (!r.pure && rho > 18.5) bad("crown fake too close $rho")
                    if ((r.answer == 0) != r.pure) bad("crown answer")
                }
            }
        }
    }
    LudusDebug.log("EB-SELFCHECK rounds=$count problems=${problems.size} ${problems.toSet().take(8)}")
}

// MARK: Model

private class EurekaModel : ArcadeModel(GameID.dressMarcus.rawValue) {   // the slot Dress Marcus held (laurels carry over)
    enum class Stage { arriving, asking, dropping, result }

    var round by mutableStateOf(EBRound())
    var stage by mutableStateOf(Stage.arriving)
    var picked by mutableStateOf<Int?>(null)
    var right by mutableStateOf(false)
    var dropAt by mutableStateOf<Double?>(null)
    var roundStart by mutableStateOf(Main.now())
    var roundID by mutableIntStateOf(0)
    var cheers by mutableIntStateOf(0)
    var splashes by mutableIntStateOf(0)
    var eureka by mutableIntStateOf(0)          // bumps on every "Eureka!" leap
    var leaping by mutableStateOf(false)
    private val clock = VesRunClock()
    private var recent: List<String> = emptyList()
    private val outcomes = ArrayList<Boolean>()
    private var toldCrown = false

    override fun onBegin() {
        clock.reset()
        leaping = false
        if (phase == Phase.playing && score == 0) toldCrown = false
        newRound()
    }

    private fun newRound() {
        roundID += 1
        var k = EBRound.Kind.entries[tier(listOf(1.0, 2.3, 3.2, 4.2, 5.0, 6.0, 6.8, 7.8, 8.5, 9.2))]
        // LUDUS_EB_KIND=n (or "a,b,…") forces the content kind(s), for checking each one.
        LudusDebug.env("LUDUS_EB_KIND")?.let { v ->
            val ks = v.split(",").mapNotNull { it.trim().toIntOrNull() }.mapNotNull { EBRound.Kind.entries.getOrNull(it) }
            ks.dicePick()?.let { k = it }
        }
        // Balance sinks and floats; never three the same in a row.
        var wantSink = LudusDice.coin()
        val last2 = outcomes.takeLast(2)
        if (last2.size == 2 && last2.toSet().size == 1) wantSink = !outcomes.last()
        val r = ebRound(k, d, recent, wantSink)
        // The crown is a legend: say so the first time it comes up in a run.
        if (r.kind == EBRound.Kind.crown && !toldCrown) {
            toldCrown = true
            r.ask = "The story goes (Vitruvius tells it): is the king's crown pure gold?"
            r.say = "The story goes — the Roman writer Vitruvius tells it — that a king asked Archimedes: is my new crown pure gold?"
        }
        // Only true sink/float questions count towards the balance.
        if (r.kind in listOf(EBRound.Kind.obvious, EBRound.Kind.surprise, EBRound.Kind.shape, EBRound.Kind.salty, EBRound.Kind.compute))
            outcomes.add(r.answer == 0)
        recent = (recent + r.items.map { it.name }).takeLast(5)
        // Swapped at once (no transition): the new things slide onto the shelf on `roundStart`'s clock.
        round = r
        picked = null; dropAt = null; stage = Stage.arriving
        roundStart = Main.now()
        clock.after(0.5) {
            if (phase != Phase.playing) return@after
            stage = Stage.asking
            LibraryVoice.say(round.say)
        }
    }

    fun choose(i: Int) {
        if (phase != Phase.playing || stage != Stage.asking || i !in round.choices.indices) return
        picked = i
        right = i == round.answer
        stage = Stage.dropping
        dropAt = Main.now()
        Sfx.play(SfxKind.whoosh)
        clock.after(ebFall) {
            splashes += 1
            Sfx.play(SfxKind.pop)
        }
        val rd = round
        if (rd.items.any { it.rho > rd.liquid.rho }) {
            val t = ebFall + ebSinkTime((rd.items.filter { it.rho > rd.liquid.rho }.minOfOrNull { it.rho } ?: 2.0) - rd.liquid.rho)
            clock.after(t) { Sfx.play(SfxKind.thud, 0.5f) }
        }
        clock.after(max(1.15, ebSettle(rd))) { reveal() }
    }

    private fun reveal() {
        if (phase != Phase.playing) return
        stage = Stage.result
        // Young players hear what happened and why; the next round waits until the voice is done.
        val speak = d < 4
        var hold = 2.3
        var ended = false
        if (right) {
            cheers += 1
            hit()
            if (combo > 0 && combo % 5 == 0) {
                eureka += 1
                Sfx.play(SfxKind.sparkle)
                leaping = true
                clock.after(2.0) { leaping = false }
                hold = 2.9
            }
        } else {
            ended = miss(delay = if (speak) 5.5 else 3.4)
            hold = 3.8
        }
        if (speak) {
            val token = roundID
            val start = Main.now()
            LibraryVoice.say(round.verdict + " " + round.why, then = {
                if (!ended && roundID == token) {
                    // At least as long as the silent pause, plus a beat after the voice.
                    val wait = max(0.6, hold - (Main.now() - start))
                    clock.after(wait) { next() }
                }
            })
        } else if (!ended) {
            clock.after(hold) { next() }
        }
    }

    private fun next() {
        if (phase != Phase.playing) return
        newRound()
    }

    override fun botAct(correct: Boolean) {
        if (stage != Stage.asking) return
        if (correct) { choose(round.answer); return }
        round.choices.indices.filter { it != round.answer }.botPick()?.let { choose(it) }
    }
}

// MARK: Physics (pure functions of time since the drop)

private data class EBPose(val y: Float, val rot: Double, val underwater: Boolean)

/** Where an item's centre sits (y) and how it tilts, `t` seconds after the drop. */
private fun ebPose(it: EBItem, liquid: EBLiquid, t: Double, shelfY: Float, waterTop: Float, bottom: Float): EBPose {
    val h = it.box.height
    val y0 = shelfY - h / 2                    // resting on the shelf
    val ys = waterTop - h / 2                  // bottom just touching the surface
    if (t <= ebFall) {
        val k = t / ebFall
        return EBPose(y0 + (ys - y0) * (k * k).toFloat(), 0.0, false)
    }
    val s = t - ebFall
    val l = liquid.rho
    if (it.rho < l) {
        // Damped bob about the waterline where the share underwater = rho / L.
        val f = max(0.06, min(0.94, it.rho / l))
        val ye = waterTop + h * (f - 0.5).toFloat()
        val x0 = (ys - ye).toDouble()
        val v0 = 260.0 * (0.4 + 0.6 * f)       // plunges in (denser → deeper plunge)
        val k = 2.6
        val w = 2 * PI / 0.85
        val e = exp(-k * s)
        var y = ye + e * (x0 * cos(w * s) + (v0 + k * x0) / w * sin(w * s))
        y = min(y, (bottom - h / 2).toDouble())
        y += sin(t * 2.1) * 1.4                // the water's gentle rocking
        val rot = e * sin(w * s * 0.7) * 10
        return EBPose(y.toFloat(), rot, true)
    } else {
        val tt = ebSinkTime(it.rho - l)
        val p = min(1.0, s / tt)
        val ease = 1 - (1 - p).pow(1.7)
        val yb = bottom - h / 2 - 3
        val y = ys + (yb - ys) * ease.toFloat()
        val rot = (1 - p) * sin(s * 7) * 8
        return EBPose(y, rot, true)
    }
}

// MARK: Views

@Composable
fun EurekaBathView(onClose: () -> Unit) {
    val model = remember { EurekaModel() }
    ArcadeShell(
        model,
        GameID.dressMarcus.spec ?: GameSpec("Eureka! Archimedes' Bath", "", "", GameID.dressMarcus),
        accent = Lu.tangerine,
        onClose = onClose,
        backdrop = { BathHall(paused = model.phase != ArcadeModel.Phase.playing) },
    ) {
        EurekaPlay(model)
    }
    LaunchedEffect(Unit) { if (LudusDebug.has("LUDUS_SELFCHECK")) Thread { LudusDice.quietly { ebSelfCheck() } }.start() }
}

@Composable
private fun EurekaPlay(model: EurekaModel) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        HUDSpace(54f)
        PromptCard(model)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            BathScene(model, maxWidth.value, maxHeight.value)
        }
        ChoiceRow(model, Modifier.padding(horizontal = 14.dp).padding(bottom = 10.dp))
    }
}

/** The question — and, once the thing has landed, what happened and why. */
@Composable
private fun PromptCard(model: EurekaModel) {
    val r = model.round
    val done = model.stage == EurekaModel.Stage.result
    val fill = if (done) (if (model.right) 0xdff3d2 else 0xfbe3cf) else 0xf7ecd0
    Row(
        Modifier
            .padding(horizontal = 14.dp)
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .drawBehind {
                val cr = CornerRadius(22.dp.toPx())
                drawRoundRect(colorHex(fill).opacity(0.95f), cornerRadius = cr)
                drawRoundRect(colorHex(0xb08a4a), cornerRadius = cr, style = Stroke(2.dp.toPx()))
            }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LibrarySpeakerButton(size = 34f) { LibraryVoice.say(if (done) r.verdict + " " + r.why else r.say) }
        Column(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (done) {
                // The ✓ / ✗ from the system font: the serif's own ✓ reads as a "√".
                val mark = if (model.right) "✓ " else "✗ "
                androidx.compose.foundation.text.BasicText(
                    androidx.compose.ui.text.buildAnnotatedString {
                        pushStyle(androidx.compose.ui.text.SpanStyle(fontFamily = androidx.compose.ui.text.font.FontFamily.Default))
                        append(mark); pop(); append(r.verdict)
                    },
                    style = luSerif(20f, FontWeight.Black).copy(color = colorHex(if (model.right) 0x1f6b2a else 0x9a2a14), textAlign = TextAlign.Center),
                    modifier = Modifier.iosLineBox(luSerif(20f, FontWeight.Black)),
                    maxLines = 3,
                )
                LuText(r.why, luFont(15f, FontWeight.Bold), colorHex(0x3b2410), maxLines = 3, minimumScaleFactor = 0.7f, align = TextAlign.Center)
            } else {
                LuText(r.ask, luSerif(21f, FontWeight.Black), colorHex(0x3b2410), maxLines = 3, minimumScaleFactor = 0.7f, align = TextAlign.Center)
            }
        }
    }
}

private enum class EBFaceState { idle, picked, right, wrong, dim }

@Composable
private fun ChoiceRow(model: EurekaModel, modifier: Modifier) {
    val r = model.round
    fun state(i: Int): EBFaceState {
        if (!(model.stage == EurekaModel.Stage.result || model.stage == EurekaModel.Stage.dropping)) return EBFaceState.idle
        if (model.stage == EurekaModel.Stage.result && i == r.answer) return EBFaceState.right
        if (i == model.picked) return if (model.stage == EurekaModel.Stage.result) (if (model.right) EBFaceState.right else EBFaceState.wrong) else EBFaceState.picked
        return EBFaceState.dim
    }
    Row(
        modifier.fillMaxWidth().height(68.dp).fadeLayer(16.dp) { alpha = if (model.stage == EurekaModel.Stage.arriving) 0.5f else 1f },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        r.choices.forEachIndexed { i, c ->
            ChoiceFace(c, r, state(i), Modifier.weight(1f).fillMaxHeight()
                // SwiftUI's `.disabled` fades a plain button's label (measured ≈ 0.5 on iOS).
                .fadeLayer(16.dp) { alpha = if (model.stage != EurekaModel.Stage.asking) 0.5f else 1f }
                .tap(c.label, enabled = model.stage == EurekaModel.Stage.asking) { model.choose(i) }
                .testTag("eureka.choice.$i"))
        }
    }
}

/** One answer button: SINKS / FLOATS with a little drawing, a fraction gauge, an item, or text. */
@Composable
private fun ChoiceFace(choice: EBChoice, round: EBRound, state: EBFaceState, modifier: Modifier) {
    val base = when (choice.style) {
        EBChoiceStyle.sink -> 0x3f6e95
        EBChoiceStyle.float -> 0xe9a93a
        else -> 0x8a5a34
    }
    val fill = if (state == EBFaceState.right) 0x3f9a4a else if (state == EBFaceState.wrong) 0xc0442c else base
    val isBig = choice.style is EBChoiceStyle.fraction || choice.style == EBChoiceStyle.sink || choice.style == EBChoiceStyle.float
    val sc by animateFloatAsState(if (state == EBFaceState.picked) 0.96f else 1f, swiftSpring(0.3, 0.6), label = "face")
    val al by animateFloatAsState(if (state == EBFaceState.dim) 0.45f else 1f, swiftSpring(0.3, 0.6), label = "faceA")
    Row(
        modifier
            // fadeLayer, not graphicsLayer: a dimmed (alpha < 1) layer is drawn offscreen and clipped
            // to the button, which cut the ✓ badge that hangs over its corner (and the drop shadow).
            .fadeLayer(16.dp) { scaleX = sc; scaleY = sc; alpha = al }
            .answerMark(if (state == EBFaceState.right) AnswerVerdict.right else (if (state == EBFaceState.wrong) AnswerVerdict.wrong else null), 26.dp)
            .drawBehind {
                val cr = CornerRadius(20.dp.toPx())
                // iOS's `.shadow(radius: 0, y: 4)` falls from each piece: face, rim and label (see Tablet).
                translate(0f, 4.dp.toPx()) { drawRoundRect(Color.Black.opacity(0.3f), cornerRadius = cr) }
                drawRoundRect(Brush.verticalGradient(listOf(luShade(fill, 30), colorHex(fill))), cornerRadius = cr)
                translate(0f, 4.dp.toPx()) { drawRoundRect(Color.Black.opacity(0.3f), cornerRadius = cr, style = Stroke(2.5f * density)) }
                drawRoundRect(luShade(fill, -60), cornerRadius = cr, style = Stroke(2.5f * density))
            }
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChoiceIcon(choice, round)
        val d = androidx.compose.ui.platform.LocalDensity.current.density
        LuText(if (isBig) choice.label.uppercase() else choice.label,
            (if (isBig) luFont(22f) else luFont(16f, Heavy)).shadow(Color.Black.opacity(0.3f), y = 4f, density = d), Color.White,
            maxLines = 2, minimumScaleFactor = 0.7f, align = TextAlign.Center)
    }
}

@Composable
private fun ChoiceIcon(choice: EBChoice, round: EBRound) {
    when (val st = choice.style) {
        EBChoiceStyle.sink, EBChoiceStyle.float -> {
            val sink = st == EBChoiceStyle.sink
            Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                PtCanvas(Modifier.size(36.dp)) { sz ->
                    val rr = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, 36f, 36f, CornerRadius(6f))) }
                    drawPath(rr, Color.White.opacity(0.25f))
                    clipPath(rr) { drawRect(colorHex(0x9ad8f2), Offset(0f, 14f), Size(36f, 22f)) }
                    val c = Offset(18f, 18f + if (sink) 11f else -5f)
                    drawCircle(colorHex(if (sink) 0x6e6a66 else 0xffd23f), 7f, c)
                    drawCircle(Color.Black.opacity(0.35f), 7f, c, style = Stroke(1.5f))
                }
                Box(Modifier.graphicsLayer { translationX = 10 * density; translationY = -8 * density }) {
                    Symbol(if (sink) "arrow.down" else "arrow.up", 11f, Color.White, weight = FontWeight.Black)
                }
            }
        }
        is EBChoiceStyle.fraction -> {
            // A block standing in water with that share under.
            PtCanvas(Modifier.size(30.dp, 34.dp)) {
                val rr = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, 30f, 34f, CornerRadius(3f))) }
                clipPath(rr) {
                    drawRoundRect(colorHex(0xe6c58c), Offset(6f, 4f), Size(18f, 30f), CornerRadius(3f))
                    val wh = 30 * st.f.toFloat()
                    drawRect(colorHex(0x2f86b8).opacity(0.75f), Offset(0f, 34 - wh), Size(30f, wh))
                }
            }
        }
        is EBChoiceStyle.item -> if (st.i in round.items.indices) ItemArt(round.items[st.i], Modifier.size(30.dp))
        EBChoiceStyle.text -> {}
    }
}

/** The bath: shelf, water, Archimedes, the things — positioned by the physics while they drop. */
@Composable
private fun BathScene(model: EurekaModel, w: Float, h: Float) {
    val r = model.round
    val out = !r.liquid.bathable
    val shelfY = h * 0.36f
    val baseTop = h * 0.52f
    // Archimedes displaces water: out of the bath (leaping or on his plank), it sits lower.
    val waterTop = baseTop + (if (out || model.leaping) 7f else 0f)
    val bottom = h - 22
    val lanes = laneXs(r, w)
    val time = rememberGameTime(model.phase)
    val measurer = rememberTextMeasurer()
    Box(Modifier.fillMaxSize()) {
        // The static bath (walls, shelf, tiles) is drawn once, outside the clock.
        PtCanvas(Modifier.fillMaxSize()) { bathBack(w, baseTop, bottom, measurer); shelf(w * 0.66f, shelfY + 8, w * 0.64f) }
        // Archimedes — in the bath, on his plank, or mid-leap.
        ArchimedesFigure(model, w, baseTop, out)
        // The context item (already in the bath).
        r.context?.let { c ->
            val p = ebPose(c, r.liquid, 30.0, shelfY, waterTop, bottom)
            ItemArt(c, Modifier.position(w * 0.47f, p.y).size(c.box.width.dp, c.box.height.dp)
                .graphicsLayer { rotationZ = (sin(time.value * 1.3) * 2).toFloat() })
        }
        // The things (new ones slide in from the right along the shelf).
        androidx.compose.runtime.key(model.roundID) {
            r.items.forEachIndexed { i, it ->
                BathItem(model, it, i, lanes[min(i, lanes.size - 1)], { time.value }, shelfY, waterTop, bottom, w)
            }
        }
        // Bubbles behind sinkers, ripples where things went in.
        PtCanvas(Modifier.fillMaxSize()) {
            val drop = model.dropAt ?: return@PtCanvas
            val t = time.value - drop
            if (t > ebFall) r.items.forEachIndexed { i, it -> effects(it, r.liquid, lanes[min(i, lanes.size - 1)], t, shelfY, waterTop, bottom) }
        }
        // The water itself, over everything in it.
        val wt by animateFloatAsState(waterTop, easeInOut(0.6), label = "waterTop")
        PtCanvas(Modifier.fillMaxSize()) {
            val top = wt - 6
            translate(12f, top) { drawWater(r.liquid, time.value, Size(w - 24, bottom - wt + 6)) }
        }
        PtCanvas(Modifier.fillMaxSize()) { bathFront(w, baseTop, bottom) }
        if (r.liquid != EBLiquid.water) {
            val label = when (r.liquid) {
                EBLiquid.salty -> "🧂 VERY SALTY WATER"
                EBLiquid.mercury -> "☠️ MERCURY · a liquid metal, poisonous! · 13.5 g/cm³"
                else -> "${r.liquid.label.uppercase()} · ${ebFmt(r.liquid.rho)} g/cm³"
            }
            Box(Modifier.position(w * 0.66f, bottom - 14).fixedSize()
                .drawBehind {
                    val cr = CornerRadius(size.height / 2)
                    drawRoundRect(colorHex(0xf7ecd0), cornerRadius = cr)
                    drawRoundRect(colorHex(0xb08a4a), cornerRadius = cr, style = Stroke(1.5f * density))
                }
                .padding(horizontal = 8.dp, vertical = 3.dp)) {
                LuText(label, luFont(13f), colorHex(0x3b2410), maxLines = 1)
            }
        }
        // Steam over the water.
        PtCanvas(Modifier.fillMaxSize()) { translate(w * 0.1f, baseTop - 65) { drawSteam(time.value, Size(w * 0.8f, 70f)) } }
        lanes.take(max(1, r.items.size)).forEach { x ->
            VesBurst(model.splashes, listOf("💧", "💦", "💧"), Modifier.position(x, waterTop - 6), radius = 52f, size = 18f)
        }
        VesBurst(model.cheers, listOf("✨", "⭐️", "💛", "🫧"), Modifier.position(w * 0.62f, waterTop - 40), radius = 120f, size = 26f)
        if (r.tablet.isNotEmpty()) Tablet(r.tablet, w, Modifier.position(w * 0.64f, 44f))
        AnimatedVisibility(model.leaping, Modifier.position(w * 0.17f + 120, baseTop - (if (out) 190f else 215f)),
            enter = LudusMotion.enter(fadeIn(swiftSpring(0.45, 0.5)) + scaleIn(swiftSpring(0.45, 0.5), 0.4f)),
            exit = LudusMotion.exit(fadeOut(swiftSpring(0.5, 0.65)) + scaleOut(swiftSpring(0.5, 0.65), 0.4f))) {
            VesBubble("Εὕρηκα!\nEureka!", Modifier.fixedSize(), hex = Lu.gold)
        }
    }
}

private fun laneXs(r: EBRound, w: Float): List<Float> {
    if (r.context != null) return listOf(w * 0.78f)
    return when (r.items.size) {
        1 -> listOf(w * 0.66f)
        2 -> listOf(w * 0.52f, w * 0.8f)
        else -> listOf(w * 0.44f, w * 0.64f, w * 0.85f)
    }
}

/** One thing: on the shelf (sliding in), or dropped and posed by the physics (in its own layer). */
@Composable
private fun BathItem(model: EurekaModel, it: EBItem, i: Int, x: Float, now: () -> Double, shelfY: Float, waterTop: Float, bottom: Float, w: Float) {
    val r = model.round
    val tappable = r.itemChoices && model.stage == EurekaModel.Stage.asking
    val mark: Int? = if (model.stage == EurekaModel.Stage.result && r.itemChoices)
        (if (i == r.answer) 0x3f9a4a else (if (i == model.picked) 0xc0442c else null)) else null
    val glow = tappable || mark != null
    val box = it.box
    val side = max(box.width, box.height) + 18
    val frame = if (glow) Size(max(side, box.width), max(side, box.height)) else box
    fun pose(): Pair<Float, EBPose> {
        val tn = now()
        val drop = model.dropAt
        val t = if (drop != null) tn - drop else -1.0
        val a = min(1.0, max(0.0, (tn - model.roundStart) / 0.45))
        val slide = w * 0.6f * (1 - a).pow(3).toFloat()
        val xx = x + (if (t < 0) slide else 0f)
        val p = if (t >= 0) ebPose(it, r.liquid, t, shelfY, waterTop, bottom) else EBPose(shelfY - box.height / 2, 0.0, false)
        return xx to p
    }
    // The name under it, on the shelf (fades once dropped).
    Box(Modifier.layerPosition { Offset(pose().first, shelfY + 30) }.fixedSize()
        .graphicsLayer { alpha = if (model.dropAt != null) 0f else 1f }
        .drawBehind { drawRoundRect(colorHex(0xf7ecd0), cornerRadius = CornerRadius(size.height / 2)) }
        .padding(horizontal = 7.dp, vertical = 2.dp)) {
        LuText(it.name, luFont(13f, Heavy), colorHex(0x3b2410), maxLines = 1)
    }
    var mod = Modifier
        .layerPosition { val (xx, p) = pose(); Offset(xx, p.y) }
        .size(frame.width.dp, frame.height.dp)
        .graphicsLayer { rotationZ = pose().second.rot.toFloat() }
        .answerMark(if (mark == null) null else (if (i == r.answer) AnswerVerdict.right else AnswerVerdict.wrong), 26.dp, inset = (-2).dp)
    mod = if (tappable) mod.tap(it.name) { model.choose(i) }.testTag("eureka.item.$i") else mod.semantics { contentDescription = it.name }
    Box(mod, contentAlignment = Alignment.Center) {
        if (glow) {
            val gc = colorHex(mark ?: Lu.gold).opacity(0.35f)
            PtCanvas(Modifier.fillMaxSize()) { sz ->
                val c = Offset(sz.width / 2, sz.height / 2)
                val rad = side / 2 + 4
                drawCircle(Brush.radialGradient(0f to gc, ((side / 2 - 4) / rad) to gc, 1f to gc.opacity(0f), center = c, radius = rad), rad, c)
            }
        }
        ItemArt(it, Modifier.size(box.width.dp, box.height.dp))
    }
}

private fun DrawScope.effects(it: EBItem, liquid: EBLiquid, x: Float, t: Double, shelfY: Float, waterTop: Float, bottom: Float) {
    val s = t - ebFall
    // Ripple rings on the surface.
    for (k in 0 until 2) {
        val q = ((s - k * 0.25) / 1.1).toFloat()
        if (q > 0 && q < 1) {
            val ew = 30 + 120 * q
            val eh = 6 + 10 * q
            drawOval(Color.White.opacity(0.7f * (1 - q)), Offset(x - ew / 2, waterTop - eh / 2), Size(ew, eh), style = Stroke(2f))
        }
    }
    // Bubbles trailing a sinker.
    if (it.rho > liquid.rho && s < ebSinkTime(it.rho - liquid.rho) + 0.8) {
        val p = ebPose(it, liquid, t, shelfY, waterTop, bottom)
        for (j in 0 until 5) {
            val ph = ((s * 1.6 + j / 5.0) % 1.0).toFloat()
            val by = p.y - it.box.height * 0.3f - ph * 70
            if (by > waterTop + 4) {
                val d = 5 + (j % 3) * 3f
                drawCircle(Color.White.opacity(0.85f * (1 - ph)), d / 2, Offset(x + sin(s * 5 + j * 1.7).toFloat() * 8 + (j - 2) * 5, by), style = Stroke(1.5f))
            }
        }
    }
}

/** Back wall of the bath: blue mosaic tiles, a dolphin-and-wave band. */
private fun DrawScope.bathBack(w: Float, waterTop: Float, bottom: Float, measurer: TextMeasurer) {
    val top = waterTop - 16
    val bw = w - 24
    val bh = bottom - top
    clipRect(12f, top, 12f + bw, bottom) {
        translate(12f, top) {
            drawRect(Brush.verticalGradient(listOf(colorHex(0x2c6d96), colorHex(0x1d4e73)), 0f, bh), Offset.Zero, Size(bw, bh))
            val grid = Path()
            var y = 0f
            while (y < bh) { grid.moveTo(0f, y); grid.lineTo(w, y); y += 18 }
            var x = 0f
            while (x < w) { grid.moveTo(x, 0f); grid.lineTo(x, bh); x += 18 }
            drawPath(grid, colorHex(0x6fb0d6).opacity(0.35f), style = Stroke(1f))
            // a dolphin-and-wave band
            val st = sysFont(16f)
            val glyphs = (0 until 8).map { if (it % 3 == 1) "🐬" else "〰️" }
            val ws = glyphs.map { measureTextPt(measurer, it, st).width }
            var gx = bw / 2 - (ws.sum() + 7 * 22) / 2
            for ((i, g) in glyphs.withIndex()) {
                drawTextPt(measurer, g, st, Offset(gx + ws[i] / 2, bh * 0.62f), alpha = 0.55f)
                gx += ws[i] + 22
            }
        }
    }
}

/** The shelf the things arrive on (centre cx, cy; width sw; 16 tall). */
private fun DrawScope.shelf(cx: Float, cy: Float, sw: Float) {
    val tl = Offset(cx - sw / 2, cy - 8)
    val sz = Size(sw, 16f)
    drawRoundRect(Color.Black.opacity(0.25f), tl + Offset(0f, 3f), sz, CornerRadius(4f))
    drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xc58b4e), colorHex(0x8a5528)), tl.y, tl.y + 16), tl, sz, CornerRadius(4f))
    drawRoundRect(colorHex(0x5a3416), tl, sz, CornerRadius(4f), style = Stroke(2f))
    val sp = (sw - 66) / 3
    drawRoundRect(colorHex(0x7a4820).opacity(0.4f), Offset(tl.x + sp, cy - 1), Size(40f, 2f), CornerRadius(1f))
    drawRoundRect(colorHex(0x7a4820).opacity(0.4f), Offset(tl.x + 2 * sp + 40, cy - 1), Size(26f, 2f), CornerRadius(1f))
}

/** Marble walls, floor and rim. */
private fun DrawScope.bathFront(w: Float, waterTop: Float, bottom: Float) {
    val top = waterTop - 16
    val marble = Brush.verticalGradient(listOf(colorHex(0xfaf4e6), colorHex(0xd8cdb6)), top, bottom + 16)
    drawRect(marble, Offset(0f, top), Size(14f, bottom - top + 16))
    drawRect(marble, Offset(w - 14, top), Size(14f, bottom - top + 16))
    drawRect(Brush.verticalGradient(listOf(colorHex(0xfaf4e6), colorHex(0xd8cdb6)), bottom, bottom + 16), Offset(0f, bottom), Size(w, 16f))
    drawRoundRect(colorHex(0xfffaf0), Offset(12 - 15f, top - 2 - 5), Size(30f, 10f), CornerRadius(4f))
    drawRoundRect(colorHex(0xfffaf0), Offset(w - 12 - 15f, top - 2 - 5), Size(30f, 10f), CornerRadius(4f))
}

/** The liquid: a translucent body with a moving wavy surface, in `sz` (surface line at y = 6). */
private fun DrawScope.drawWater(liquid: EBLiquid, time: Double, sz: Size) {
    val (a, b, op) = liquid.colors
    val fill = Brush.verticalGradient(listOf(colorHex(a).opacity((op * 0.85).toFloat()), colorHex(b).opacity(min(1.0, op + 0.15).toFloat())), 0f, sz.height)
    val top = 6f
    val amp = 2.5f
    val phase = time * 1.6
    val wave = Path().apply {
        moveTo(0f, top + amp * sin(phase).toFloat())
        var x = 0f
        while (x <= sz.width) { lineTo(x, top + amp * sin(phase + x / 26.0).toFloat()); x += 6 }
    }
    val body = Path().apply { addPath(wave); lineTo(sz.width, sz.height); lineTo(0f, sz.height); close() }
    drawPath(body, fill)
    drawPath(wave, Color.White.opacity(0.75f), style = Stroke(2f))
    if (liquid == EBLiquid.salty) {
        for (i in 0 until 14) {
            drawCircle(Color.White.opacity((0.6 + 0.3 * sin(time * 2 + i)).toFloat()), 1.5f, Offset(i * 27f + 12, 30f + (i * 37) % 120))
        }
    }
}

private fun DrawScope.drawSteam(time: Double, sz: Size) {
    for (i in 0 until 6) {
        val k = (time * 0.12 + i / 6.0) % 1.0
        val a = (0.22 * sin(k * PI)).toFloat()
        if (a <= 0.005f) continue
        val ew = (30 + 30 * k).toFloat()
        val eh = (18 + 14 * k).toFloat()
        val c = Offset(sz.width * ((i * 0.37) % 1.0).toFloat() + sin(time + i).toFloat() * 8, sz.height * (1 - k.toFloat()))
        // .blur(radius: 6): a soft-edged ellipse
        val rx = ew / 2 + 9
        scale(1f, (eh / 2 + 9) / rx, pivot = c) {
            val col = Color.White.opacity(a)
            drawCircle(Brush.radialGradient(0f to col, ((ew / 2 - 6) / rx).coerceAtLeast(0f) to col.opacity(0.8f), 1f to col.opacity(0f), center = c, radius = rx), rx, c)
        }
    }
}

@Composable
private fun Tablet(lines: List<String>, w: Float, modifier: Modifier) {
    Column(
        modifier
            .width((w * 0.62f).dp)
            .drawBehind {
                val cr = CornerRadius(10.dp.toPx())
                // iOS's `.shadow(radius: 0, y: 3)` on the tablet (no compositingGroup) is cast by each
                // piece: the card, its rim and every line of text (the dark lip under the words).
                val sh = Color.Black.opacity(0.3f)
                translate(0f, 3.dp.toPx()) { drawRoundRect(sh, cornerRadius = cr) }
                drawRoundRect(colorHex(0xd9b56a), cornerRadius = cr)
                translate(0f, 3.dp.toPx()) { drawRoundRect(sh, cornerRadius = cr, style = Stroke(3.dp.toPx())) }
                drawRoundRect(colorHex(0x6b4a1e), cornerRadius = cr, style = Stroke(3.dp.toPx()))
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val d = androidx.compose.ui.platform.LocalDensity.current.density
        lines.forEachIndexed { i, l ->
            val formula = i == 2 && l.startsWith("density")
            // `.italic()` on SF Rounded draws upright on iOS (there is no rounded italic): upright here too.
            LuText(l, (if (formula) luFont(13f, FontWeight.Bold) else luFont(16f, Heavy)).shadow(Color.Black.opacity(0.3f), y = 3f, density = d),
                colorHex(if (formula) 0x6b4a1e else 0x2a1606), maxLines = 1, minimumScaleFactor = 0.75f)
        }
    }
}

/** An item, drawn: emoji, or a code drawing for the things emoji don't have. */
@Composable
private fun ItemArt(item: EBItem, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    PtCanvas(modifier) { sz -> drawItemArt(item, sz, measurer) }
}

private fun DrawScope.drawItemArt(item: EBItem, sz: Size, measurer: TextMeasurer) {
    val w = sz.width
    val h = sz.height
    fun oval(c: Color, cx: Float, cy: Float, ow: Float, oh: Float) = drawOval(c, Offset(cx - ow / 2, cy - oh / 2), Size(ow, oh))
    when (val art = item.art) {
        is EBArt.emoji -> drawTextPt(measurer, art.e, sysFont(min(w, h) * 0.9f), Offset(w / 2, h / 2))
        EBArt.duck -> {
            oval(colorHex(0xffd23f), w * 0.46f, h * 0.7f, w * 0.86f, h * 0.52f)
            drawCircle(colorHex(0xffd23f), min(w * 0.44f, h) / 2, Offset(w * 0.66f, h * 0.32f))
            oval(colorHex(0xf08a1c), w * 0.9f, h * 0.36f, w * 0.24f, h * 0.11f)
            drawCircle(colorHex(0x2a1a10), w * 0.035f, Offset(w * 0.7f, h * 0.27f))
            oval(colorHex(0xf2b91c), w * 0.4f, h * 0.66f, w * 0.36f, h * 0.2f)
            drawOval(colorHex(0xc9921a), Offset(w * 0.46f - w * 0.43f, h * 0.7f - h * 0.26f), Size(w * 0.86f, h * 0.52f), style = Stroke(1.5f))
        }
        EBArt.clayLump -> {
            val rad = w * 0.6f
            drawOval(Brush.radialGradient(0f to colorHex(0xc98b66), (2 / rad) to colorHex(0xc98b66), 1f to colorHex(0x8e5536),
                center = Offset(w * 0.35f, h * 0.3f), radius = rad), Offset.Zero, sz)
            drawOval(colorHex(0x6b3a20), Offset.Zero, sz, style = Stroke(1.5f))
            drawCircle(colorHex(0x7c4628).opacity(0.5f), min(w * 0.12f, h) / 2, Offset(w * 0.62f, h * 0.55f))
        }
        EBArt.clayBoat -> {
            val p = Path().apply {
                moveTo(0f, h * 0.1f); lineTo(w, h * 0.1f)
                cubicTo(w - w * 0.05f, h * 0.8f, w - w * 0.25f, h, w / 2, h)
                cubicTo(w * 0.25f, h, w * 0.05f, h * 0.8f, 0f, h * 0.1f)
                close()
            }
            drawPath(p, Brush.verticalGradient(listOf(colorHex(0xc98b66), colorHex(0x8e5536)), 0f, h))
            drawPath(p, colorHex(0x6b3a20), style = Stroke(1.5f))
            oval(colorHex(0x6b3a20).opacity(0.55f), w / 2, h * 0.14f, w * 0.8f, h * 0.22f)
        }
        EBArt.peeledOrange -> {
            val c = Offset(w / 2, h / 2)
            val rad = min(w, h) / 2
            drawCircle(Brush.radialGradient(0f to colorHex(0xffc070), (2 / (w * 0.5f)) to colorHex(0xffc070), 1f to colorHex(0xf0903a), center = c, radius = w * 0.5f), rad, c)
            for (k in 0 until 6) {
                rotate(k * 30f, c) {
                    drawRoundRect(colorHex(0xfff1d6).opacity(0.85f), Offset(c.x - 1, c.y - h * 0.46f), Size(2f, h * 0.46f), CornerRadius(1f))
                }
            }
            drawCircle(colorHex(0xfff1d6), rad - 1, c, style = Stroke(2f))
        }
        EBArt.cork -> {
            val p = Path().apply { moveTo(0f, 4f); lineTo(w, 4f); lineTo(w - w * 0.14f, h - 3); lineTo(w * 0.14f, h - 3); close() }
            drawPath(p, Brush.horizontalGradient(listOf(colorHex(0xdcb07a), colorHex(0xa9783f)), 0f, w))
            drawPath(p, colorHex(0x7a5228), style = Stroke(1.5f))
            for (k in 0 until 9) {
                drawCircle(colorHex(0x7a5228).opacity(0.6f), 1.5f,
                    Offset(w * (0.3f + 0.4f * ((k * 37) % 10) / 10f), h * (0.15f + 0.7f * ((k * 53) % 10) / 10f)))
            }
        }
        EBArt.goldRing -> {
            // A plain gold band (the 💍 emoji is a diamond ring — not what the fact is about).
            val c = Offset(w / 2, h / 2)
            fun oval(fw: Float, fh: Float) = Pair(Offset(c.x - w * fw / 2, c.y - h * fh / 2), Size(w * fw, h * fh))
            val (o, sz) = oval(0.82f, 0.58f)
            drawOval(Brush.verticalGradient(listOf(colorHex(0xfff1a8), colorHex(0xe5b23a), colorHex(0xa8721c)), o.y - w * 0.075f, o.y + sz.height + w * 0.075f),
                o, sz, style = Stroke(w * 0.15f))
            oval(0.97f, 0.73f).let { (a, b) -> drawOval(colorHex(0x7a5212).opacity(0.55f), a, b, style = Stroke(1f)) }
            oval(0.67f, 0.43f).let { (a, b) -> drawOval(colorHex(0x7a5212).opacity(0.55f), a, b, style = Stroke(1f)) }
            // the glint: SwiftUI's trim(0.55…0.8) of the ellipse, which starts at 3 o'clock and runs clockwise
            drawArc(Color.White.opacity(0.75f), 0.55f * 360f, 0.25f * 360f, false, o, sz, style = Stroke(w * 0.035f, cap = StrokeCap.Round))
        }
        EBArt.marble -> {
            val c = Offset(w / 2, h / 2)
            val rad = w * 0.55f
            drawCircle(Brush.radialGradient(0f to colorHex(0x9fe0ff), (1 / rad) to colorHex(0x9fe0ff), 1f to colorHex(0x2a7fb8),
                center = Offset(w * 0.35f, h * 0.3f), radius = rad), min(w, h) / 2, c)
            rotate(-30f, c) {
                drawRoundRect(colorHex(0xff6a3d).opacity(0.85f), Offset(c.x - w * 0.25f, c.y - h * 0.07f), Size(w * 0.5f, h * 0.14f), CornerRadius(h * 0.07f))
            }
            drawCircle(Color.White.opacity(0.85f), w * 0.11f, Offset(w * 0.33f, h * 0.3f))
        }
        is EBArt.block -> {
            val c = art.c
            drawRoundRect(Brush.verticalGradient(listOf(luShade(c, 25), colorHex(c)), 0f, h), Offset.Zero, sz, CornerRadius(4f))
            val gap = h * 0.16f
            var y = h / 2 - (3 * 1.5f + 2 * gap) / 2
            for (k in 0 until 3) {
                val lw = w * (0.5f + 0.15f * (k % 2))
                drawRoundRect(luShade(c, -40).opacity(0.6f), Offset(w / 2 - lw / 2, y), Size(lw, 1.5f), CornerRadius(0.75f))
                y += 1.5f + gap
            }
            drawRoundRect(luShade(c, -70), Offset.Zero, sz, CornerRadius(4f), style = Stroke(1.5f))
        }
        is EBArt.cube -> {
            val c = art.c
            drawRoundRect(Brush.linearGradient(listOf(luShade(c, 40), colorHex(c), luShade(c, -30)), Offset.Zero, Offset(w, h)), Offset.Zero, sz, CornerRadius(5f))
            drawRoundRect(luShade(c, -80), Offset.Zero, sz, CornerRadius(5f), style = Stroke(2f))
            drawRoundRect(Color.White.opacity(0.35f), Offset(5f, 5f), Size(w - 10, h - 10), CornerRadius(3f), style = Stroke(1.5f))
        }
    }
}

// MARK: Archimedes

private enum class ArchMood { watch, cheer, shock, eureka }

@Composable
private fun ArchimedesFigure(model: EurekaModel, w: Float, waterTop: Float, out: Boolean) {
    val mood = if (model.leaping) ArchMood.eureka
    else if (model.stage == EurekaModel.Stage.result) (if (model.right) ArchMood.cheer else ArchMood.shock) else ArchMood.watch
    val armsUp = mood == ArchMood.cheer || mood == ArchMood.eureka
    val arm by animateFloatAsState(if (armsUp) -150f else if (mood == ArchMood.shock) 158f else -62f, swiftSpring(0.3, 0.55), label = "arm")
    val up by animateFloatAsState(if (mood == ArchMood.shock || mood == ArchMood.eureka) -4f else 0f, swiftSpring(0.3, 0.55), label = "brow")
    val lift by animateFloatAsState(if (model.leaping) 1f else 0f,
        if (model.leaping) swiftSpring(0.45, 0.5) else swiftSpring(0.5, 0.65), label = "leap")
    if (out) {
        PtCanvas(Modifier.fillMaxSize()) {
            drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xc58b4e), colorHex(0x8a5528)), waterTop - 12, waterTop),
                Offset(w * 0.17f - w * 0.17f, waterTop - 12), Size(w * 0.34f, 12f), CornerRadius(3f))
        }
    }
    val cy = { if (out) waterTop - 120 - 30 * lift else waterTop + 2 - 150 * lift }
    PtCanvas(Modifier.layerPosition { Offset(w * 0.17f, cy()) }.size(120.dp, 220.dp)) {
        drawArchimedes(mood, dressed = out, submerged = !out && !model.leaping, arm = arm, up = up)
    }
}

/** Old Archimedes in his 120 × 220 box: bald crown, white fringe and beard. */
private fun DrawScope.drawArchimedes(mood: ArchMood, dressed: Boolean, submerged: Boolean, arm: Float, up: Float) {
    val skin = colorHex(0xe8b48a)
    val skinDark = colorHex(0xc98e64)
    val white = colorHex(0xf4f1ea)
    val whiteShade = colorHex(0xd6d0c4)
    fun capsuleAt(c: Color, cx: Float, cy: Float, cw: Float, ch: Float) =
        drawRoundRect(c, Offset(cx - cw / 2, cy - ch / 2), Size(cw, ch), CornerRadius(min(cw, ch) / 2))
    fun oval(c: Color, cx: Float, cy: Float, ow: Float, oh: Float) = drawOval(c, Offset(cx - ow / 2, cy - oh / 2), Size(ow, oh))
    // legs (only seen out of the water)
    if (!submerged) for (x in listOf(-14f, 14f)) {
        capsuleAt(skin, 60 + x, 190f, 15f, 52f)
        capsuleAt(colorHex(0x8a5528), 60 + x + 3, 214f, 20f, 9f)
    }
    // arms (behind the torso)
    for (s in listOf(-1f, 1f)) {
        val cx = 60 + s * 30
        // resting along the water (watch), flung up (cheer / eureka), hands to cheeks (shock): s × arm
        rotate(s * arm, Offset(cx, 124 - 27f)) {
            capsuleAt(skin, cx, 124f, 16f, 54f)
            drawCircle(skin, 9.5f, Offset(cx, 124f + 22))
        }
    }
    // torso
    if (dressed) {
        drawRoundRect(Brush.verticalGradient(listOf(white, whiteShade), 92f, 188f), Offset(21f, 92f), Size(78f, 96f), CornerRadius(22f))
        rotate(28f, Offset(62f, 138f)) { capsuleAt(colorHex(0x9a3b2e), 62f, 138f, 10f, 104f) }
        drawRoundRect(colorHex(0xb5ab98), Offset(21f, 92f), Size(78f, 96f), CornerRadius(22f), style = Stroke(1.5f))
    } else {
        drawRoundRect(Brush.verticalGradient(listOf(skin, skinDark), 90f, 170f), Offset(23f, 90f), Size(74f, 80f), CornerRadius(24f))
        // towel at the waist
        if (!submerged) {
            drawRoundRect(colorHex(0xf4f1ea), Offset(21f, 155f), Size(78f, 26f), CornerRadius(8f))
            val total = 4 * 3f + 3 * 8f
            for (k in 0 until 4) drawRect(colorHex(0x5a8fc0), Offset(60 - total / 2 + k * 11f, 155f), Size(3f, 26f))
        }
    }
    // beard (long, white, wavy)
    val br = Rect(31f, 56f, 89f, 108f)
    val beard = Path().apply {
        moveTo(br.left, br.top)
        quadraticTo(br.center.x, br.top + 14, br.right, br.top)
        cubicTo(br.right, br.top + br.height * 0.6f, br.center.x + 14, br.bottom, br.center.x, br.bottom)
        cubicTo(br.center.x - 14, br.bottom, br.left, br.top + br.height * 0.6f, br.left, br.top)
        close()
    }
    drawPath(beard, Brush.verticalGradient(listOf(white, whiteShade), br.top, br.bottom))
    // head
    drawCircle(skin, 28f, Offset(60f, 46f))
    rotate(-20f, Offset(50f, 26f)) { oval(Color.White.opacity(0.35f), 50f, 26f, 18f, 9f) }
    // fringe of white hair
    for (s in listOf(-1f, 1f)) oval(white, 60 + s * 27, 48f, 18f, 30f)
    // brows + eyes
    for (s in listOf(-1f, 1f)) {
        val bx = 60 + s * 11
        rotate(if (mood == ArchMood.cheer) s * -8 else s * 8, Offset(bx, 36 + up)) { capsuleAt(white, bx, 36 + up, 13f, 4f) }
        if (mood == ArchMood.cheer) {
            val p = Path().apply { moveTo(bx - 4.5f, 47.5f); quadraticTo(bx, 42.5f - 3, bx + 4.5f, 47.5f) }
            drawPath(p, colorHex(0x2a1a10), style = Stroke(2.5f))
        } else {
            drawCircle(Color.White, 5.5f, Offset(bx, 45f))
            drawCircle(colorHex(0x2a1a10), 2.75f, Offset(bx + (if (mood == ArchMood.watch) 2.5f else 0f), 45f + (if (mood == ArchMood.watch) 1f else 0f)))
        }
    }
    // nose + cheeks
    oval(skinDark, 60f, 53f, 10f, 13f)
    for (s in listOf(-1f, 1f)) drawCircle(colorHex(0xf08a8a).opacity(0.45f), 5f, Offset(60 + s * 17, 56f))
    // moustache + mouth
    val mr = Rect(45f, 57.5f, 75f, 66.5f)
    val moustache = Path().apply {
        moveTo(mr.center.x, mr.top)
        quadraticTo(mr.left + 4, mr.top, mr.left, mr.bottom)
        quadraticTo(mr.center.x - 6, mr.bottom, mr.center.x, mr.center.y + 1)
        quadraticTo(mr.center.x + 6, mr.bottom, mr.right, mr.bottom)
        quadraticTo(mr.right - 4, mr.top, mr.center.x, mr.top)
    }
    drawPath(moustache, white)
    when (mood) {
        ArchMood.watch -> capsuleAt(colorHex(0x7a3a2a), 60f, 70f, 10f, 3f)
        ArchMood.cheer -> {
            val p = Path().apply { moveTo(51f, 65.5f); quadraticTo(60f, 65.5f + 9 * 1.6f, 69f, 65.5f); close() }
            drawPath(p, colorHex(0x7a3a2a))
        }
        ArchMood.shock, ArchMood.eureka -> oval(colorHex(0x5a1f14), 60f, 70f, 12f, if (mood == ArchMood.eureka) 16f else 12f)
    }
}

// MARK: Backdrop

/** A Roman bath hall: warm plaster, a red frieze, an arched window onto smoking Vesuvius, columns,
 *  and a mosaic floor. */
@Composable
private fun BathHall(paused: Boolean) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            drawRect(Brush.verticalGradient(listOf(colorHex(0xf0d6ac), colorHex(0xe2b886))), Offset.Zero, sz)
            drawRect(colorHex(0x9a3b2e), Offset(0f, h * 0.07f - 8), Size(w, 16f))
        }
        VesMosaicBand(Modifier.position(w / 2, h * 0.085f).size(w.dp, 10.dp), a = 0x9a3b2e, b = 0x2f5d8a)
        // arched window with the volcano
        Box(Modifier.position(w * 0.5f, h * 0.33f).size(140.dp, 170.dp)) {
            val arch = { sz: Size ->
                Path().apply {
                    val rad = sz.width / 2
                    moveTo(0f, sz.height); lineTo(0f, rad)
                    arcTo(Rect(0f, 0f, sz.width, sz.width), 180f, 180f, false)
                    lineTo(sz.width, sz.height); close()
                }
            }
            PtCanvas(Modifier.fillMaxSize()) { sz ->
                drawPath(arch(sz), Brush.verticalGradient(listOf(colorHex(0x7cc3ea), colorHex(0xf6e3bf)), 0f, sz.height))
            }
            // The mountain, clipped to the arch.
            Box(Modifier.fillMaxSize().drawWithArchClip(arch)) {
                // (iOS leaves this smoke to Core Animation even while paused; here a paused game draws nothing.)
                VesMountain(Modifier.position(70f + 10, 85f + 52).size(150.dp, 90.dp), smoke = true, paused = paused)
            }
            PtCanvas(Modifier.fillMaxSize()) { sz -> drawPath(arch(sz), colorHex(0xb0814a), style = Stroke(6f)) }
        }
        // columns
        val off = if (w > h) min(w * 0.45f, ArcadeLayout.columnWidth / 2 + 40) else w * 0.44f
        for (s in listOf(-1f, 1f)) VesColumn(Modifier.position(w / 2 + s * off, h * 0.36f).size(30.dp, (h * 0.5f).dp))
        // floor
        PtCanvas(Modifier.fillMaxSize()) { drawRect(colorHex(0xd9c7a4), Offset(0f, h * 0.8f), Size(w, h * 0.2f)) }
        VesMosaicBand(Modifier.position(w / 2, h * 0.8f).size(w.dp, 12.dp))
    }
}

/** Clips the content to a shape given in points. */
private fun Modifier.drawWithArchClip(shape: (Size) -> Path): Modifier = this.then(
    Modifier.graphicsLayer {
        clip = true
        this.shape = object : androidx.compose.ui.graphics.Shape {
            override fun createOutline(size: Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density): androidx.compose.ui.graphics.Outline {
                val k = density.density
                val p = shape(Size(size.width / k, size.height / k))
                val m = androidx.compose.ui.graphics.Matrix().also { mm -> mm.scale(k, k, 1f) }
                p.transform(m)
                return androidx.compose.ui.graphics.Outline.Generic(p)
            }
        }
    },
)
