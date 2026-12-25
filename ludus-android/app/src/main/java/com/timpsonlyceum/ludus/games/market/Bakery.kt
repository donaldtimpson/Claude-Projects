package com.timpsonlyceum.ludus.games.market

import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.PLAIN_DISABLED_ALPHA
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.requiredHeightIn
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
import androidx.compose.foundation.layout.wrapContentWidth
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.AnswerMark
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.LibraryVoice
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.easeIn
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.LibrarySpeakerButton
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

// MARK: - Ursa's Measuring Cups (Market · Life skills) — measuring and recipes (BakeryView.swift)
//
// Ursa the baker bear reads out her recipe one step at a time. Tap a cup from her nested set
// (1, ½, ⅓, ¼ — later the tablespoon and teaspoon) to scoop it into the bowl; the bowl shows each
// scoop as its own coloured layer and the sum underneath ("1 + ¼ = 1¼ cups"). Fill every step and
// the bowl goes into the dome oven — out comes the muffins/bread/cake, and Ursa is delighted.
// Liquids (from d≈3) are poured into a glass jug instead: hold to pour, then nudge up or down and
// press Done — judged by the READING, with a forgiving band, never by speed.
//
// Amounts are kept in TEASPOONS (1 cup = 16 Tbsp = 48 tsp).

private const val bkCup = 48

/** One of Ursa's measures. tsp = teaspoons. */
internal enum class BKTool(val tsp: Int) {
    cup(48), half(24), third(16), quarter(12), tbsp(3), tspoon(1);

    val isSpoon: Boolean get() = this == tbsp || this == tspoon
    /** What's printed on the cup. */
    val glyph: String get() = when (this) { cup -> "1"; half -> "½"; third -> "⅓"; quarter -> "¼"; tbsp -> "Tbsp"; tspoon -> "tsp" }
    val toolName: String get() = when (this) { cup -> "1 cup"; half -> "½ cup"; third -> "⅓ cup"; quarter -> "¼ cup"; tbsp -> "tablespoon"; tspoon -> "teaspoon" }
    val spoken: String
        get() = when (this) {
            cup -> "the one-cup measure"; half -> "the half-cup measure"; third -> "the one-third cup"
            quarter -> "the one-quarter cup"; tbsp -> "the tablespoon"; tspoon -> "the teaspoon"
        }
    /** Colour of the plastic (spoons are steel). Thirds violet, quarters teal. */
    val color: Int get() = when (this) { cup -> 0xd9473a; half -> 0xe8973a; third -> 0x8e5ad1; quarter -> 0x2f9e8f; else -> 0xaeb6bf }
    /** Drawn size: cups by √volume so ⅓ is visibly bigger than ¼; spoons just small. */
    val drawSize: Float get() = when (this) { cup -> 62f; half -> 50f; third -> 43f; quarter -> 37f; tbsp -> 50f; tspoon -> 38f }
}

private val bkFracGlyph = mapOf(0 to "", 6 to "⅛", 12 to "¼", 16 to "⅓", 24 to "½", 32 to "⅔", 36 to "¾")
private val bkFracSaid = mapOf(6 to "an eighth", 12 to "a quarter", 16 to "a third", 24 to "a half", 32 to "two thirds", 36 to "three quarters")
private val bkNumSaid = listOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
    "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen")

/** True when `t` teaspoons is an everyday cup amount (whole cups + ¼ ⅓ ½ ⅔ ¾, or ⅛ cup). */
internal fun bkIsCupAmount(t: Int): Boolean = t > 0 && bkFracGlyph[t % bkCup] != null && (t % bkCup != 6 || t == 6)

/** "¾ cup", "1¼ cups", "2 cups", "⅓ cup" — or, for a spoon amount, "5 Tbsp + 1 tsp". */
internal fun bkAmt(t: Int): String {
    if (!bkIsCupAmount(t)) return bkSpoons(t)
    val w = t / bkCup
    val f = bkFracGlyph[t % bkCup] ?: "?"
    return (if (w == 0) f else "$w$f") + if (t <= bkCup) " cup" else " cups"
}

/** A spoon amount, written: "5 Tbsp + 1 tsp", "4 Tbsp", "1 tsp". */
internal fun bkSpoons(t: Int): String {
    val tb = t / 3
    val ts = t % 3
    val parts = ArrayList<String>()
    if (tb > 0) parts.add("$tb Tbsp")
    if (ts > 0 || tb == 0) parts.add("$ts tsp")
    return parts.joinToString(" + ")
}

private fun bkWord(n: Int): String = if (n < bkNumSaid.size) bkNumSaid[n] else "$n"

/** How an amount is SAID — speech never gets glyphs. */
internal fun bkSay(t: Int): String {
    if (!bkIsCupAmount(t)) {
        val tb = t / 3
        val ts = t % 3
        val parts = ArrayList<String>()
        if (tb > 0) parts.add(if (tb == 1) "one tablespoon" else "${bkWord(tb)} tablespoons")
        if (ts > 0 || tb == 0) parts.add(if (ts == 1) "one teaspoon" else "${bkWord(ts)} teaspoons")
        return parts.joinToString(" and ")
    }
    val w = t / bkCup
    val r = t % bkCup
    if (r == 0) return if (w == 1) "one cup" else "${bkWord(w)} cups"
    val part = bkFracSaid[r] ?: ""
    if (w == 0) return if (r == 24) "half a cup" else "$part of a cup"
    return "${bkWord(w)} and $part cups"
}

/** Scoops as a sum: "1 + ¼ + ¼"; spoons grouped ("¼ cup + 4 Tbsp"). */
private fun bkEquation(s: List<BKTool>): String {
    val cups = s.filter { !it.isSpoon }.sortedByDescending { it.tsp }
    val spoons = s.filter { it.isSpoon }.sumOf { it.tsp }
    if (spoons == 0) return cups.joinToString(" + ") { it.glyph }
    if (cups.isEmpty()) return bkSpoons(spoons)
    return (cups.map { it.toolName } + bkSpoons(spoons)).joinToString(" + ")
}

/** The fewest scoops that make exactly `t` from `tools` (largest first), or null if none can. */
internal fun bkSolve(t: Int, tools: List<BKTool>): List<BKTool>? {
    if (t <= 0 || tools.isEmpty()) return null
    val best = IntArray(t + 1) { Int.MAX_VALUE }
    val via = arrayOfNulls<BKTool>(t + 1)
    best[0] = 0
    for (a in 1..t) {
        for (tool in tools) {
            if (tool.tsp <= a && best[a - tool.tsp] != Int.MAX_VALUE && best[a - tool.tsp] + 1 < best[a]) {
                best[a] = best[a - tool.tsp] + 1; via[a] = tool
            }
        }
    }
    if (best[t] == Int.MAX_VALUE) return null
    val out = ArrayList<BKTool>()
    var a = t
    while (a > 0) { val tool = via[a] ?: break; out.add(tool); a -= tool.tsp }
    return out.sortedByDescending { it.tsp }
}

// MARK: - Ingredients and recipes

internal data class BKIngredient(val name: String, val color: Int, val liquid: Boolean, val speck: Int? = null,
                                 val holder: String = "sack", val spoonOnly: Boolean = false)

private val bkIngs = listOf(
    BKIngredient("flour", 0xf1e2bd, false, speck = 0xd2bb8a),                 // 0
    BKIngredient("sugar", 0xfdfaf2, false, speck = 0xe6e0f0),                 // 1
    BKIngredient("brown sugar", 0xb9793a, false, speck = 0x8f5524),           // 2
    BKIngredient("oats", 0xd9b877, false, speck = 0xa8834a),                  // 3
    BKIngredient("cocoa", 0x8a5232, false, speck = 0x5e3119),                 // 4
    BKIngredient("blueberries", 0x5566c4, false, speck = 0x2f3a86),           // 5
    BKIngredient("chocolate chips", 0x5b3520, false, speck = 0x8a5a3a),       // 6
    BKIngredient("cornmeal", 0xf0c03a, false, speck = 0xd09a1c),              // 7
    BKIngredient("cinnamon", 0xb5652e, false, speck = 0x8a4318, spoonOnly = true), // 8
    BKIngredient("milk", 0xfbfbf6, true, holder = "bottle"),                  // 9
    BKIngredient("water", 0x6cc0f0, true, holder = "bottle"),                 // 10
    BKIngredient("honey", 0xeea024, true, holder = "jar"),                    // 11
    BKIngredient("olive oil", 0xd3bd3c, true, holder = "bottle"),             // 12
)

internal data class BKRecipe(val name: String, val emoji: String, val dry: List<Int>, val wet: List<Int>)

private val bkRecipes = listOf(
    BKRecipe("Blueberry Muffins", "🧁", listOf(0, 1, 5), listOf(9)),
    BKRecipe("Oat Cookies", "🍪", listOf(3, 2, 6, 0), listOf(12)),
    BKRecipe("Honey Bread", "🍞", listOf(0, 3), listOf(11, 10)),
    BKRecipe("Cocoa Cake", "🎂", listOf(0, 4, 1), listOf(9, 12)),
    BKRecipe("Pancakes", "🥞", listOf(0, 1, 5), listOf(9)),
    BKRecipe("Corn Muffins", "🧁", listOf(7, 0, 1), listOf(9, 11)),
    BKRecipe("Spice Cake", "🍰", listOf(0, 2, 8), listOf(9)),
    BKRecipe("Berry Pie", "🥧", listOf(0, 1, 5), listOf(10)),
)

// MARK: - Tasks

private data class BKTask(
    var kind: Kind = Kind.scoop,
    var ing: Int,
    var target: Int,                    // teaspoons
    var tools: List<BKTool> = emptyList(), // cups on the rack (scoop)
    var mode: Mode = Mode.auto,
    var budget: Int? = null,            // fewest-scoops rounds
    var picture: Boolean = false,       // cups pictured on the recipe card
    var choiceTool: BKTool = BKTool.cup, // choice: the one cup you have
    var choices: List<Int> = emptyList(),
    var capacity: Int = 96, var grid: Int = 12,  // jug
    var labels: Boolean = true,
    var hidden: Boolean = false,        // the amount must be worked out (scaled)
    var scale: List<Int>? = null,       // [base, num, den] for a scaled step
    var line: String = "", var say: String = "", var why: String = "",
) {
    enum class Kind { scoop, choice, jug }
    enum class Mode { auto, done }       // scoop: check itself on the exact amount / wait for Done

    val answer: Int get() = if (kind == Kind.choice) target / choiceTool.tsp else target
    val solution: List<BKTool>
        get() = when (kind) {
            Kind.scoop -> bkSolve(target, tools) ?: emptyList()
            Kind.choice -> List(max(0, answer)) { choiceTool }
            Kind.jug -> emptyList()
        }
}

private val bkScaleWords = mapOf(      // "num/den": written, said, factor
    "2/1" to Triple("Double it!", "Double it!", "2 ×"), "3/1" to Triple("Triple it!", "Triple it!", "3 ×"),
    "1/2" to Triple("Make half!", "Make half!", "½ of"), "3/2" to Triple("Make 1½ batches!", "Make one and a half batches!", "1½ ×"),
)

private fun bkTask(m: ArcadeModel, recipe: BKRecipe, used: Set<Int>): BKTask {
    fun pick(pool: List<Int>): Int = pool.filter { it !in used }.dicePick() ?: pool.dicePick()!!
    // A liquid step now and then (never in Gradus I): poured in the jug, read on its marks.
    // DEBUG LUDUS_BK_JUG=1: every step of a recipe with a liquid is a jug step (captures).
    if (recipe.wet.isNotEmpty() && (LudusDice.unit() < m.ramp(0.0, 0.28, from = 3.0, to = 4.5) || LudusDebug.has("LUDUS_BK_JUG"))) {
        return bkJug(m, pick(recipe.wet))
    }
    val kind = m.tier(listOf(1.0, 1.8, 2.8, 3.8, 4.6, 5.6, 6.6, 7.6))
    val spoonScoop = LudusDice.coin()          // top tier: measure with spoons, or a spoon-facts question
    // Spices only ever go in by the spoon (the spoon-facts question); never a cup of cinnamon.
    val ing = if (kind == 7 && !spoonScoop) pick(recipe.dry) else pick(recipe.dry.filter { !bkIngs[it].spoonOnly })
    val nm = bkIngs[ing].name
    val nest = listOf(BKTool.cup, BKTool.half, BKTool.third, BKTool.quarter)
    fun plain(t: Int, tools: List<BKTool>, picture: Boolean = false): BKTask {
        val sol = bkSolve(t, tools) ?: emptyList()
        return BKTask(ing = ing, target = t, tools = tools, picture = picture,
            line = "${bkAmt(t)} of $nm", say = "${bkSay(t)} of $nm, please!",
            why = if (sol.size == 1) "${bkAmt(t)}: just one scoop of the ${sol[0].toolName}." else "${bkAmt(t)} = ${bkEquation(sol)}")
    }
    when (kind) {
        0 -> {
            val n = rnd(1, m.rampInt(2, 3, to = 1.6))
            return plain(n * bkCup, listOf(BKTool.cup, BKTool.half), picture = true)
        }
        1 -> return plain(listOf(24, 72, 120, 24, 72).dicePick()!!, listOf(BKTool.cup, BKTool.half), picture = true)
        2 -> return plain(listOf(12, 36, 60, 84, 108, 72, 36).dicePick()!!, listOf(BKTool.cup, BKTool.half, BKTool.quarter), picture = true)
        3 -> {
            val opts = mutableListOf(BKTool.half to listOf(48, 72, 96, 120), BKTool.quarter to listOf(24, 36, 48, 72, 96))
            if (m.d >= 4.6) opts += listOf(BKTool.third to listOf(32, 48, 64, 96), BKTool.third to listOf(48))
            val o = opts.dicePick()!!
            return bkChoice(o.first, o.second.dicePick()!!, ing)
        }
        4 -> return plain(listOf(12, 16, 24, 32, 36, 60, 64, 80, 84, 16, 32).dicePick()!!, nest)
        5 -> {
            val opts = listOf(listOf(36, 2, 1), listOf(24, 2, 1), listOf(12, 3, 1), listOf(48, 1, 2), listOf(72, 1, 2), listOf(16, 2, 1), listOf(32, 2, 1),
                listOf(24, 3, 2), listOf(48, 3, 2), listOf(64, 1, 2), listOf(96, 1, 2), listOf(16, 3, 1), listOf(36, 3, 1), listOf(32, 1, 2))
            val o = opts.dicePick()!!
            val t = o[0] * o[1] / o[2]
            val w = bkScaleWords["${o[1]}/${o[2]}"]!!
            val sol = bkSolve(t, nest) ?: emptyList()
            return BKTask(ing = ing, target = t, tools = nest, mode = BKTask.Mode.done, hidden = true, scale = o,
                line = "Recipe: ${bkAmt(o[0])} of $nm. ${w.first}",
                say = "The recipe needs ${bkSay(o[0])} of $nm. ${w.second}",
                why = "${w.third} ${bkAmt(o[0])} = ${bkAmt(t)}" + if (sol.size > 1) " = ${bkEquation(sol)}" else "")
        }
        6 -> {
            val t = listOf(32, 36, 60, 64, 80, 84, 112, 120, 128, 132, 32, 80).dicePick()!!
            val sol = bkSolve(t, nest) ?: emptyList()
            return BKTask(ing = ing, target = t, tools = nest, budget = sol.size,
                line = "${bkAmt(t)} of $nm in just ${sol.size} scoops!",
                say = "${bkSay(t)} of $nm, in just ${bkWord(sol.size)} scoops!",
                why = "${bkAmt(t)} = ${bkEquation(sol)} — ${sol.size} scoops")
        }
        else -> {
            if (spoonScoop) {
                val sp = listOf(BKTool.tbsp, BKTool.tspoon)
                val spoonOpts = listOf(12 to sp, 6 to sp, 16 to sp, 16 to sp, 24 to sp)
                val o = spoonOpts.dicePick()!!
                val sol = bkSolve(o.first, o.second) ?: emptyList()
                return BKTask(ing = ing, target = o.first, tools = o.second, mode = BKTask.Mode.done, hidden = true,
                    line = "The cups are in the wash! Measure ${bkAmt(o.first)} of $nm.",
                    say = "The cups are in the wash! Measure ${bkSay(o.first)} of $nm with what's left.",
                    why = "${bkAmt(o.first)} = ${bkEquation(sol)}")
            }
            // A spice gets only spice-sized amounts (1 Tbsp, ⅛ cup) — never "¼ cup of cinnamon".
            val quiz = listOf(BKTool.tspoon to 3, BKTool.tbsp to 12, BKTool.tbsp to 24, BKTool.tbsp to 48, BKTool.tspoon to 12, BKTool.tbsp to 6)
                .filter { !bkIngs[ing].spoonOnly || it.second <= 6 }
            val o = quiz.dicePick()!!
            return bkChoice(o.first, o.second, ing)
        }
    }
}

/** "Only the ⅓ cup — how many scoops make 1 cup?" (or "How many tablespoons make ¼ cup?"). */
private fun bkChoice(tool: BKTool, target: Int, ing: Int): BKTask {
    val n = target / tool.tsp
    val nm = bkIngs[ing].name
    // A decoy from the OTHER family (thirds vs quarters) when it's a whole number — the classic slip.
    var contrast: Int? = null
    if (tool == BKTool.third && target % 12 == 0) contrast = target / 12
    if (tool == BKTool.quarter && target % 16 == 0) contrast = target / 16
    val decoys = ArrayList<Int>()
    for (c in listOfNotNull(contrast, n + 1, n - 1, n + 2, n * 2)) if (c > 0 && c != n && c !in decoys) decoys.add(c)
    val choices = (listOf(n) + decoys.take(2)).sorted()
    val amt = bkAmt(target)
    val t = BKTask(kind = BKTask.Kind.choice, ing = ing, target = target, choiceTool = tool, choices = choices)
    if (tool.isSpoon) {
        t.line = "How many ${tool.toolName}s of $nm make $amt?"
        t.say = "How many ${tool.toolName}s of $nm make ${bkSay(target)}?"
        t.why = "$n ${tool.toolName}s = $amt"
    } else {
        t.line = "Only the ${tool.toolName} is clean! How many scoops make $amt of $nm?"
        t.say = "Only ${tool.spoken} is clean! How many scoops make ${bkSay(target)} of $nm?"
        t.why = "$n × ${tool.toolName} = $amt"
        contrast?.let { c -> t.why += if (tool == BKTool.third) " (with ¼ cups it takes $c)" else " (with ⅓ cups it takes $c)" }
    }
    return t
}

private fun bkJug(m: ArcadeModel, ing: Int): BKTask {
    val nm = bkIngs[ing].name
    val grid = if (m.d >= 5 && LudusDice.coin()) 16 else 12
    val t = BKTask(kind = BKTask.Kind.jug, ing = ing, target = grid, capacity = 96, grid = grid)
    t.labels = !m.chance(0.6, from = 6.5, to = 8.0)
    if (m.d >= 7 && LudusDice.unit() < 0.4) {
        val opts = if (grid == 12) listOf(listOf(36, 2, 1), listOf(24, 3, 2), listOf(48, 3, 2), listOf(72, 1, 2), listOf(12, 3, 1), listOf(24, 3, 1))
        else listOf(listOf(32, 2, 1), listOf(16, 3, 1), listOf(64, 1, 2), listOf(32, 3, 2), listOf(48, 2, 1), listOf(16, 2, 1))
        val o = opts.dicePick()!!
        val w = bkScaleWords["${o[1]}/${o[2]}"]!!
        t.target = o[0] * o[1] / o[2]; t.hidden = true; t.scale = o
        t.line = "Recipe: ${bkAmt(o[0])} of $nm. ${w.first}"
        t.say = "The recipe needs ${bkSay(o[0])} of $nm. ${w.second}"
        t.why = "${w.third} ${bkAmt(o[0])} = ${bkAmt(t.target)}"
    } else {
        val top = if (m.d < 4) bkCup / grid else 96 / grid
        t.target = grid * rnd(1, top)
        t.line = "Pour ${bkAmt(t.target)} of $nm."
        t.say = "Pour ${bkSay(t.target)} of $nm."
        t.why = "${bkAmt(t.target)} is this line"
    }
    return t
}

// MARK: - Model

private class BakeryModel : ArcadeModel(GameID.bakery.rawValue) {
    enum class Stage { working, result, baking }
    enum class Mood { calm, watching, happy, oops, delight }
    var recipe by mutableStateOf(bkRecipes[0])
    var stepCount by mutableIntStateOf(3)
    var doneIngs by mutableStateOf(listOf<Int>())          // ingredient of each finished step (the batter layers)
    var task by mutableStateOf(BKTask(ing = 0, target = 48, tools = listOf(BKTool.cup, BKTool.half)))
    var scoops by mutableStateOf(listOf<BKTool>())
    var jug by mutableDoubleStateOf(0.0)                   // teaspoons in the jug
    var holding by mutableStateOf(false)
    var stage by mutableStateOf(Stage.working)
    var mood by mutableStateOf(Mood.calm)
    var right by mutableStateOf<Boolean?>(null)
    var note by mutableStateOf("")
    var picked by mutableStateOf<Int?>(null)
    var revealed by mutableStateOf(false)                  // the bowl now holds the right answer (after a miss)
    var serial by mutableIntStateOf(0)
    var bakes by mutableStateOf(listOf<String>())
    var bakeStep by mutableIntStateOf(0)                   // 0 into the oven, 1 out it comes
    var scoopBump by mutableIntStateOf(0)
    private var holdStart = 0.0
    private var lastTick = 0.0
    private var lastTrickle = -1e9
    private var pourGen = 0

    /** About 75 s a level for a child: ~9 s a scoop at I → 12 s by VI: 8, then 6 from IV (70 s). */
    override fun perLevel(level: Int): Int = if (level <= 3) 8 else 6

    val sum: Int get() = scoops.sumOf { it.tsp }
    /** Half-width of the jug's band that counts, in teaspoons. */
    val band: Double get() = ramp(4.5, 3.0, from = 3.0, to = 9.0)
    val pourSpeed: Double get() = ramp(12.0, 16.0, from = 3.0, to = 9.0)   // tsp a second

    private var resuming = false

    companion object { @Volatile private var selfTested = false }

    override fun onBegin() {
        // 35,000 brute-checked steps take seconds: on Android that blocks input long enough for an ANR,
        // so the sweep runs once, on a throwaway model, off the main thread (iOS runs it inline).
        if ((LudusDebug.has("LUDUS_SELFCHECK") || LudusDebug.has("LUDUS_SELFTEST")) && !selfTested) {
            selfTested = true
            Thread { BakeryModel().selfTest() }.start()
        }
        // A resumed run keeps its cooling rack; a fresh run (or a laurel's "Keep going") starts empty.
        if (!resuming) bakes = emptyList()
        resuming = false
        newRecipe()
    }

    override fun resume() {
        resuming = phase == Phase.paused
        super.resume()
    }

    fun newRecipe() {
        val last = recipe.name
        recipe = bkRecipes.filter { it.name != last }.dicePick()!!
        stepCount = if (d < 2) 2 else 3
        doneIngs = emptyList()
        nextStep()
    }

    fun nextStep() {
        task = bkTask(this, recipe, doneIngs.toSet())
        stopPour()
        scoops = emptyList(); jug = 0.0; stage = Stage.working; mood = Mood.calm; right = null; note = ""; picked = null; revealed = false
        serial += 1
        if (d < 7) sayAgain()
    }

    fun sayAgain() = LibraryVoice.say(task.say.take(1).uppercase() + task.say.drop(1))

    // MARK: Scooping

    fun scoop(tool: BKTool) {
        if (phase != Phase.playing || stage != Stage.working || task.kind != BKTask.Kind.scoop) return
        task.budget?.let { b -> if (scoops.size >= b) return }
        scoops = scoops + tool; scoopBump += 1
        Sfx.play(SfxKind.pop, 0.6f); Haptics.light()
        if (task.mode != BKTask.Mode.auto) return
        val b = task.budget
        if (sum == task.target) resolve(true)
        else if (sum > task.target) resolve(false, "Too much!")
        else if (b != null && scoops.size >= b) resolve(false, "Out of scoops!")
    }

    fun tipOut() {
        if (phase != Phase.playing || stage != Stage.working || scoops.isEmpty()) return
        scoops = scoops.dropLast(1); Sfx.play(SfxKind.tick)
    }

    fun done() {
        if (phase != Phase.playing || stage != Stage.working) return
        when (task.kind) {
            BKTask.Kind.scoop -> {
                if (scoops.isEmpty()) return
                resolve(sum == task.target, if (sum > task.target) "Too much!" else "Not enough!")
            }
            BKTask.Kind.jug -> {
                stopPour()
                if (jug <= 0.5) return
                val diff = jug - task.target
                resolve(abs(diff) <= band, if (diff > 0) "A bit too much!" else "Not quite enough!")
            }
            BKTask.Kind.choice -> {}
        }
    }

    fun choose(n: Int) {
        if (phase != Phase.playing || stage != Stage.working || task.kind != BKTask.Kind.choice) return
        picked = n
        resolve(n == task.answer, "")
        // Either way, scoop the right number in so the child sees it add up.
        val s = serial
        val tool = task.choiceTool
        for (i in 0 until task.answer) {
            Main.after(0.35 + i * 0.24) {
                if (serial != s || phase != Phase.playing) return@after
                scoops = scoops + tool; scoopBump += 1; Sfx.play(SfxKind.pop, 0.4f)
            }
        }
    }

    // MARK: Pouring (jug)

    fun startPour() {
        if (phase != Phase.playing || stage != Stage.working || task.kind != BKTask.Kind.jug || holding) return
        holding = true; mood = Mood.watching
        holdStart = Main.now(); lastTick = Main.now()
        Sfx.play(SfxKind.whoosh, 0.4f)
        pourGen += 1
        val g = pourGen
        fun loop() { Main.after(1.0 / 60) { if (pourGen == g && holding) { tick(); loop() } } }
        loop()
    }

    fun stopPour() {
        holding = false
        pourGen += 1
        if (stage == Stage.working) mood = Mood.calm
    }

    private fun tick() {
        if (!holding || stage != Stage.working || phase != Phase.playing) { stopPour(); return }
        val now = Main.now()
        val held = now - holdStart
        val dt = now - lastTick
        lastTick = now
        pour(pourSpeed * min(1.0, 0.4 + held * 1.5) * dt)
        // a soft trickle while it pours, a little louder as the stream speeds up
        if (now - lastTrickle > 0.3) {
            lastTrickle = now
            Sfx.play(SfxKind.splash, (0.1 + 0.08 * min(1.0, held)).toFloat())
        }
    }

    /** Adds (or with a negative amount, pours back) teaspoons. Over the brim, it spills. */
    fun pour(amount: Double) {
        if (phase != Phase.playing || stage != Stage.working || task.kind != BKTask.Kind.jug) return
        jug = max(0.0, jug + amount)
        if (jug > task.capacity + 3.0) {
            jug = task.capacity + 3.0
            stopPour()
            resolve(false, "Oh crumbs — it spilled!")
        }
    }

    fun nudge(up: Boolean) {
        if (phase != Phase.playing || stage != Stage.working || task.kind != BKTask.Kind.jug) return
        Sfx.play(SfxKind.tick)
        pour(if (up) 2.0 else -2.0)
    }

    // MARK: Results and baking

    private fun resolve(ok: Boolean, note: String = "") {
        if (stage != Stage.working) return
        stopPour()
        stage = Stage.result; right = ok
        this.note = note
        if (ok) {
            mood = Mood.happy
            Sfx.play(SfxKind.sparkle, 0.5f)
            hit()
            praise(serial)
        } else {
            mood = Mood.oops
            miss(delay = 2.8)
            // Show the right amount: the bowl re-fills with the fewest-scoop answer.
            val s = serial
            if (task.kind == BKTask.Kind.scoop) {
                Main.after(0.7) { if (serial == s && phase == Phase.playing) { scoops = task.solution; revealed = true } }
            } else if (task.kind == BKTask.Kind.jug) {
                Main.after(0.8) { if (serial == s && phase == Phase.playing) jug = task.target.toDouble() }
            }
        }
        val s = serial
        val extra = if (task.kind == BKTask.Kind.choice) task.answer * 0.24 else 0.0
        Main.after((if (ok) 1.6 else 3.3) + extra) {
            if (serial != s || phase != Phase.playing || dying) return@after
            doneIngs = doneIngs + task.ing
            if (doneIngs.size >= stepCount) bake() else nextStep()
        }
    }

    private fun bake() {
        serial += 1
        val s = serial
        stage = Stage.baking; bakeStep = 0; mood = Mood.calm; right = null
        Sfx.play(SfxKind.whoosh, 0.5f)
        Main.after(1.3) {
            if (serial != s || phase != Phase.playing) return@after
            bakeStep = 1; mood = Mood.delight
            bakes = bakes + recipe.emoji
            Sfx.play(SfxKind.bell, 0.55f)          // the oven's "ding!"
            Sfx.play(SfxKind.sparkle, 0.5f); Haptics.success()
            LibraryVoice.say("${recipe.name}! Yum!")
        }
        Main.after(3.4) { if (serial == s && phase == Phase.playing) newRecipe() }
    }

    // MARK: Bot

    private var botSerial = -1
    private var botGood = true
    private var botPlan = ArrayList<BKTool>()
    private var botOver = true
    override fun botAct(correct: Boolean) {
        if (stage != Stage.working) return
        if (botSerial != serial) {
            botSerial = serial; botGood = correct
            // A jug slip over- or under-pours at random (under only when there's room below).
            botOver = LudusDice.botCoin() || task.target - (band * 2 + 4) < 2
            botPlan = ArrayList(if (task.kind != BKTask.Kind.scoop) emptyList() else if (correct) task.solution else botWrongPlan())
        }
        when (task.kind) {
            BKTask.Kind.choice -> {
                val a = task.answer
                choose(if (botGood) a else (task.choices.filter { it != a }.botPick() ?: (a + 1)))
            }
            BKTask.Kind.jug -> {
                val goal = task.target + if (botGood) 0.0 else (if (botOver) 1 else -1) * (band * 2 + 4)
                if (abs(goal - jug) < 0.5) done() else pour(goal - jug)
            }
            BKTask.Kind.scoop -> if (botPlan.isNotEmpty()) scoop(botPlan.removeAt(0)) else done()
        }
    }

    /** A plausible wrong set of scoops, picked at random. */
    private fun botWrongPlan(): List<BKTool> {
        if (task.tools.isEmpty()) return emptyList()
        if (task.mode == BKTask.Mode.done) {
            val sol = task.solution
            return if (sol.size > 1 && LudusDice.botCoin()) sol.dropLast(1) else sol + task.tools.botPick()!!
        }
        val plan = ArrayList<BKTool>()
        var s = 0
        while (s <= task.target && plan.size < 12) {
            val t = task.tools.filter { s + it.tsp != task.target }.botPick() ?: task.tools[0]
            plan.add(t); s += t.tsp
            val b = task.budget
            if (b != null && plan.size >= b) break
        }
        return plan
    }

    /** Brute-checks every kind of step at every Gradus. */
    private fun selfTest() {
        val errs = ArrayList<String>()
        var n = 0
        if (BKTool.tbsp.tsp * 16 != BKTool.cup.tsp || BKTool.tspoon.tsp * 3 != BKTool.tbsp.tsp
            || BKTool.third.tsp * 3 != bkCup || BKTool.quarter.tsp * 4 != bkCup || BKTool.half.tsp * 2 != bkCup) errs.add("unit table")
        if (bkSpoons(16) != "5 Tbsp + 1 tsp" || bkSpoons(12) != "4 Tbsp" || bkSpoons(6) != "2 Tbsp") errs.add("spoon facts")
        val glyphs = "¼⅓½⅔¾⅛×"
        marketSweep(this) {
            for (r in bkRecipes) {
                val t = bkTask(this, r, emptySet())
                n += 1
                val tag = "${t.kind} ${t.target} ${t.line}"
                if (t.target <= 0) errs.add("target ≤ 0: $tag")
                if (t.say.any { it in glyphs }) errs.add("glyph in speech: ${t.say}")
                if (t.line.contains("?") && t.kind != BKTask.Kind.choice) errs.add("fmt: $tag")
                t.scale?.let { s ->
                    if (s[0] * s[1] % s[2] != 0 || s[0] * s[1] / s[2] != t.target) errs.add("scale: $tag")
                    if (!bkIsCupAmount(s[0]) || !bkIsCupAmount(t.target)) errs.add("scale amt: $tag")
                }
                if (!t.why.contains(bkAmt(t.target))) errs.add("why: ${t.why} for ${bkAmt(t.target)}")
                if (bkIngs[t.ing].liquid != (t.kind == BKTask.Kind.jug)) errs.add("dry/wet: $tag")
                if (bkIngs[t.ing].spoonOnly && !(t.tools.all { it.isSpoon } && t.kind == BKTask.Kind.scoop) && !(t.kind == BKTask.Kind.choice && t.choiceTool.isSpoon)) {
                    errs.add("spice by the cup: $tag")
                }
                if (bkIngs[t.ing].spoonOnly && (t.target > 6 || !t.line.contains(bkIngs[t.ing].name))) errs.add("spice amount/name: $tag")
                if (t.line.contains("in the wash") && !t.tools.all { it.isSpoon }) errs.add("cup on the rack in the wash: $tag")
                when (t.kind) {
                    BKTask.Kind.scoop -> {
                        val sol = bkSolve(t.target, t.tools)
                        if (sol == null) { errs.add("no solution: $tag ${t.tools}"); continue }
                        if (sol.sumOf { it.tsp } != t.target) errs.add("solution sum: $tag")
                        if (sol.size > 1 && bkBrute(t.target, t.tools, sol.size - 1)) errs.add("not fewest: $tag")
                        t.budget?.let { b -> if (b != sol.size) errs.add("budget: $tag") }
                        if (t.tools.size < 2) errs.add("one cup: $tag")
                        if (t.mode == BKTask.Mode.auto && !t.line.contains(bkAmt(t.target))) errs.add("auto hides amount: $tag")
                    }
                    BKTask.Kind.choice -> {
                        if (t.target % t.choiceTool.tsp != 0) errs.add("choice not whole: $tag")
                        if (t.answer * t.choiceTool.tsp != t.target) errs.add("choice ans: $tag")
                        if (t.choices.count { it == t.answer } != 1 || t.choices.toSet().size != t.choices.size
                            || t.choices.size < 2 || t.choices.any { it <= 0 }) errs.add("choices: $tag ${t.choices}")
                    }
                    BKTask.Kind.jug -> {
                        if (t.target % t.grid != 0 || t.target > t.capacity) errs.add("jug grid: $tag")
                        if (!bkIsCupAmount(t.target)) errs.add("jug amt: $tag")
                    }
                }
            }
        }
        marketLog("BAKERY SELFTEST: ${if (errs.isEmpty()) "OK ($n steps)" else "${errs.size} errors ${errs.toSet().take(8)}"}")
    }
}

/** Is there ANY multiset of at most `maxCount` scoops from `tools` that sums to `t`? */
private fun bkBrute(t: Int, tools: List<BKTool>, maxCount: Int): Boolean {
    if (t == 0) return true
    if (maxCount == 0 || t < 0) return false
    return tools.any { bkBrute(t - it.tsp, tools, maxCount - 1) }
}

// MARK: - Scene

/** A warm Roman kitchen: blue-and-white tiles, a wooden worktop. */
@Composable
private fun BKKitchen() {
    PtCanvas(Modifier.fillMaxSize()) { sz ->
        val w = sz.width
        val h = sz.height
        drawRect(colorHex(0xf3e6cc), Offset.Zero, sz)
        val rows = (h * 0.75f / 34).toInt() + 1
        val cols = (w / 34).toInt() + 1
        for (r in 0 until rows) for (c in 0 until cols) {
            val o = Offset(c * 34f, r * 34f)
            drawRect(colorHex(if ((r + c) % 2 == 0) 0xf7efe0 else 0xdbe8f0), o, Size(34f, 34f))
            drawRect(colorHex(0xc9d6dc), Offset(o.x + 0.5f, o.y + 0.5f), Size(33f, 33f), style = Stroke(1f))
        }
        // Worktop
        val top = h * 0.75f
        drawRect(Brush.verticalGradient(listOf(colorHex(0xc48b55), colorHex(0x9a6334)), top, top + 18), Offset(0f, top), Size(w, 18f))
        drawRect(Brush.verticalGradient(listOf(colorHex(0x7a4b25), colorHex(0x4e2e15)), top + 18, h), Offset(0f, top + 18), Size(w, h * 0.25f - 18))
    }
}

/** Ursa: a round brown bear in a baker's hat and apron (130 × 180). `mood` drives her face. */
@Composable
private fun UrsaBear(playing: Boolean, mood: BakeryModel.Mood, modifier: Modifier = Modifier) {
    var blink by remember { mutableStateOf(false) }
    LaunchedEffect(playing) {
        // LUDUS_NO_BLINK (debug): eyes stay open, so side-by-side captures show the same face.
        if (LudusDebug.has("LUDUS_NO_BLINK")) return@LaunchedEffect
        while (playing) {
            delay((Random.nextDouble(2.5, 4.5) * 1000).toLong())
            blink = true; delay(140); blink = false
        }
    }
    val spec = swiftSpring<Float>(0.3, 0.45)
    val delight = mood == BakeryModel.Mood.delight
    val glad = mood == BakeryModel.Mood.happy || delight
    val d by animateFloatAsState(if (delight) 1f else 0f, spec, label = "delight")
    val blinkF by animateFloatAsState(if (blink) 1f else 0f, easeInOut(0.08), label = "blink")
    val measurer = rememberTextMeasurer()
    val fur0 = colorHex(0xb07a4a)
    val fur1 = colorHex(0x7a4f2a)
    PtCanvas(modifier.size(130.dp, 180.dp)) {
        translate(0f, -10f * d) {
            val cx = 65f
            val cy = 90f
            drawOval(Brush.verticalGradient(listOf(fur0, fur1), cy + 70 - 46, cy + 70 + 46), Offset(cx - 60, cy + 70 - 46), Size(120f, 92f))
            drawRoundRect(Color.White, Offset(cx - 32, cy + 74 - 33), Size(64f, 66f), CornerRadius(14f))
            drawTextPt(measurer, "U", luSerif(22f, FontWeight.Black).copy(color = colorHex(Lu.coral)), Offset(cx, cy + 74))
            // Paws: up in the air when delighted
            for (s in listOf(-1f, 1f)) {
                val pc = Offset(cx + (52 + 10 * d) * s, cy + 74 + (20 - 74) * d)
                rotate((20 + 130 * d) * s, pc) { drawOval(fur1, Offset(pc.x - 15, pc.y - 20), Size(30f, 40f)) }
            }
            for (s in listOf(-1f, 1f)) {
                drawCircle(fur1, 17f, Offset(cx + 40 * s, cy - 32))
                drawCircle(colorHex(0xe6b98c), 8f, Offset(cx + 40 * s, cy - 32))
            }
            drawCircle(Brush.radialGradient(0f to fur0, 2f / 60f to fur0, 1f to fur1, center = Offset(cx - 53 + 106 * 0.4f, cy - 53 + 106 * 0.35f), radius = 60f), 53f, Offset(cx, cy))
            // The baker's hat
            val hy = cy - 66
            // SwiftUI's `.shadow` on the hat's ZStack shades every piece on its own (no compositing
            // group), so each puff casts a soft rim over the one before it: three puffs, not one dome.
            val hatShade = Color.Black.opacity(0.12f)
            drawRoundRect(hatShade.copy(alpha = 0.06f), Offset(cx - 36, hy + 18 - 11 + 1), Size(72f, 22f), CornerRadius(7f))
            drawRoundRect(hatShade, Offset(cx - 35, hy + 18 - 10 + 1), Size(70f, 20f), CornerRadius(6f))
            drawRoundRect(Color.White, Offset(cx - 35, hy + 18 - 10), Size(70f, 20f), CornerRadius(6f))
            for ((dx, dy, r) in listOf(Triple(-18f, 0f, 18f), Triple(0f, -6f, 21f), Triple(18f, 0f, 18f))) {
                drawCircle(hatShade.copy(alpha = 0.06f), r + 1f, Offset(cx + dx, hy + dy + 1))
                drawCircle(hatShade, r, Offset(cx + dx, hy + dy + 1))
                drawCircle(Color.White, r, Offset(cx + dx, hy + dy))
            }
            drawOval(colorHex(0xe6c39a), Offset(cx - 26, cy + 18 - 20), Size(52f, 40f))
            drawOval(colorHex(0x2a1a10), Offset(cx - 9, cy + 8 - 6), Size(18f, 12f))
            // Mouth
            val mc = Offset(cx, cy + 26)
            val mouth = colorHex(0x8a2e2e)
            when (mood) {
                BakeryModel.Mood.happy -> drawOval(mouth, Offset(mc.x - 9, mc.y - 6), Size(18f, 12f))
                BakeryModel.Mood.delight -> drawOval(mouth, Offset(mc.x - 12, mc.y - 9), Size(24f, 18f))
                BakeryModel.Mood.oops -> drawOval(mouth, Offset(mc.x - 6, mc.y - 7), Size(12f, 14f))
                BakeryModel.Mood.watching -> drawRoundRect(mouth, Offset(mc.x - 5, mc.y - 2.5f), Size(10f, 5f), CornerRadius(2.5f))
                BakeryModel.Mood.calm -> drawPath(ursaArc(mc, 16f, 6f, flip = true), colorHex(0x2a1a10), style = Stroke(3f, cap = StrokeCap.Round))
            }
            // Eyes
            for (s in listOf(-1f, 1f)) {
                val ec = Offset(cx + 20 * s, cy - 10)
                if (glad) drawPath(ursaArc(ec, 14f, 7f), colorHex(0x2a1a10), style = Stroke(4f, cap = StrokeCap.Round))
                else {
                    val eh = if (mood == BakeryModel.Mood.watching) 15f else 12f
                    val hh = eh + (2f - eh) * blinkF
                    drawOval(colorHex(0x2a1a10), Offset(ec.x - 5.5f, ec.y - hh / 2), Size(11f, hh))
                }
            }
            if (mood == BakeryModel.Mood.oops) drawTextPt(measurer, "💦", sysFont(20f), Offset(cx + 48, cy - 28))
            if (delight) {
                drawTextPt(measurer, "💛", sysFont(22f), Offset(cx - 54, cy - 60))
                drawTextPt(measurer, "✨", sysFont(20f), Offset(cx + 56, cy - 52))
            }
            for (s in listOf(-1f, 1f)) drawCircle(colorHex(0xff8a8a).opacity(if (glad) 0.6f else 0.35f), 8f, Offset(cx + 34 * s, cy + 12))
        }
    }
}

/** ∩ (or ∪ with `flip`) in a w × h box centred at c. */
private fun ursaArc(c: Offset, w: Float, h: Float, flip: Boolean = false): Path = Path().apply {
    val l = c.x - w / 2
    val r = c.x + w / 2
    if (!flip) {
        moveTo(l, c.y + h / 2); quadraticTo(c.x, c.y - h / 2 - h * 0.8f, r, c.y + h / 2)
    } else {
        moveTo(l, c.y - h / 2); quadraticTo(c.x, c.y + h / 2 + h * 0.8f, r, c.y - h / 2)
    }
}

// MARK: - View

@Composable
fun BakeryView(onClose: () -> Unit) {
    val model = remember { BakeryModel() }
    ArcadeShell(model, GameID.bakery.spec!!, accent = Lu.tangerine,
        onClose = { LibraryVoice.stop(); onClose() }, backdrop = { BKKitchen() }) { BKPlay(model) }
    DisposableEffect(Unit) { onDispose { LibraryVoice.stop() } }
}

@Composable
private fun BKPlay(model: BakeryModel) {
    Column(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        HUDSpace(54f)
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(Modifier.size(116.dp, 166.dp), contentAlignment = Alignment.Center) {
                UrsaBear(model.phase == ArcadeModel.Phase.playing, model.mood, Modifier.requiredSize(130.dp, 180.dp).graphicsLayer { scaleX = 0.88f; scaleY = 0.88f })
                MarketSparks(model.bakes.size, Modifier.size(116.dp, 166.dp), glyphs = listOf("✨", "⭐️", model.bakes.lastOrNull() ?: "🥧"))
            }
            BKRecipeCard(model, Modifier.weight(1f))
        }
        BKStation(model, Modifier.fillMaxWidth().weight(1f))
        BKControls(model)
    }
}

// MARK: Recipe card

@Composable
private fun BKRecipeCard(model: BakeryModel, modifier: Modifier) {
    val t = model.task
    val ing = bkIngs[t.ing]
    Column(
        modifier
            .padding(top = 8.dp)
            .heightIn(min = 158.dp, max = 170.dp)
            .drawBehind {
                val k = density
                rotate(1.2f) {
                    drawRoundRect(Color.Black.opacity(0.12f), Offset(0f, 3 * k), size, CornerRadius(6 * k))
                    drawRoundRect(colorHex(0xfffaf0), cornerRadius = CornerRadius(6 * k))
                    // Ruled lines: six, 18 apart, under a 34-pt header, centred in the card as SwiftUI overlays are.
                    val block = (6 * 1 + 5 * 18 + 34) * k
                    var y = (size.height - block) / 2 + 34 * k
                    for (i in 0 until 6) { drawRect(colorHex(0xb9d4e6), Offset(0f, y), Size(size.width, 1 * k)); y += 19 * k }
                    drawRoundRect(colorHex(0xc9a46a), Offset(k, k), Size(size.width - 2 * k, size.height - 2 * k), CornerRadius(5 * k), style = Stroke(2 * k))
                }
            }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            LuText("${model.recipe.emoji} ${model.recipe.name.uppercase()}", luFont(14f, Heavy).tracking(1.2f), colorHex(0x8a5a2e),
                maxLines = 1, minimumScaleFactor = 0.7f, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(2.dp))   // iOS's Spacer(minLength: 2) in the spaced HStack
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (i in 0 until model.stepCount) {
                    val done = i < model.doneIngs.size
                    Box(Modifier.size(20.dp).drawBehind {
                        val k = density
                        if (done) drawCircle(colorHex(bkIngs[model.doneIngs[i]].color))
                        drawCircle(colorHex(if (i == model.doneIngs.size) 0xd9473a else 0xb99a6a), size.minDimension / 2 - k, style = Stroke(2 * k))
                    }, contentAlignment = Alignment.Center) {
                        if (done) Symbol("checkmark", 11f, colorHex(0x3a2510), weight = FontWeight.Black)
                    }
                }
            }
        }
        val r = model.right
        if (model.stage == BakeryModel.Stage.baking) {
            LuText(if (model.bakeStep == 0) "Into the oven…" else "${model.recipe.name}! Yum!", luFont(22f, Heavy), colorHex(0x2f7a3a),
                maxLines = 2, minimumScaleFactor = 0.7f)
        } else if (r != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                AnswerMark(if (r) AnswerVerdict.right else AnswerVerdict.wrong, 22.dp)      // shape, not only the colour
                LuText(if (r) "Mmm! Just right!" else model.note.ifEmpty { "Oh crumbs!" }, luFont(19f, Heavy), colorHex(if (r) 0x2f7a3a else 0xa33a24))
            }
            LuText(t.why, luFont(17f, Heavy), colorHex(Lu.inkDark), maxLines = 3, minimumScaleFactor = 0.7f)
        } else {
            LuText(t.line, luFont(if (t.line.length > 44) 17f else if (t.line.length > 26) 19f else 23f, Heavy), colorHex(Lu.inkDark),
                maxLines = 4, minimumScaleFactor = 0.7f)
            if (t.picture) BKAmountPicture(t.target, ing.color)
        }
        Spacer(Modifier.weight(1f))
        // Never squeezed: when a two-line step and its picture fill the card, SwiftUI lets this row
        // overflow at its own height (nothing in it can shrink); Compose would crush the speaker to a dot.
        Row(Modifier.fillMaxWidth().requiredHeightIn(min = 34.dp), verticalAlignment = Alignment.CenterVertically) {
            val b = t.budget
            if (b != null && t.kind == BKTask.Kind.scoop && model.stage == BakeryModel.Stage.working) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    LuText("Scoops", luFont(15f, Heavy), colorHex(0x8a5a2e), maxLines = 1)
                    for (i in 0 until b) {
                        Box(Modifier.size(16.dp).drawBehind {
                            drawCircle(colorHex(if (i < b - model.scoops.size) 0xe8973a else 0xe4d6bc))
                            drawCircle(colorHex(0xb96b1e), size.minDimension / 2 - 0.75f * density, style = Stroke(1.5f * density))
                        })
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            LibrarySpeakerButton(size = 34f) { model.sayAgain() }
        }
    }
}

/** A cup amount drawn as cups for the recipe card: 1¾ → one full cup and a ¾ cup. */
@Composable
private fun BKAmountPicture(amount: Int, color: Int) {
    val whole = amount / bkCup
    val part = amount % bkCup
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(whole) { BKCupGlyph(1f, color) }
        if (part > 0) BKCupGlyph(part.toFloat() / bkCup, color)
    }
}

@Composable
private fun BKCupGlyph(f: Float, color: Int) {
    PtCanvas(Modifier.padding(end = 6.dp).size(34.dp, 40.dp)) {
        drawRoundRect(colorHex(0x3a4658), Offset.Zero, Size(34f, 40f), CornerRadius(5f))
        drawRoundRect(colorHex(color), Offset(0f, 40 - 40 * f), Size(34f, 40 * f), CornerRadius(4f))
        if (f < 1) drawRect(Color.Black.opacity(0.25f), Offset(0f, 40 - 40 * f), Size(34f, 1.5f))
        drawRoundRect(colorHex(0x6a4a2a), Offset(1f, 1f), Size(32f, 38f), CornerRadius(4f), style = Stroke(2f))
        // The handle (trailing, offset 8)
        drawRoundRect(colorHex(0x6a4a2a), Offset(34 - 4.5f + 8 + 1, 20 - 9f + 1), Size(7f, 16f), CornerRadius(2f), style = Stroke(2f))
    }
}

// MARK: Station

@Composable
private fun BKStation(model: BakeryModel, modifier: Modifier) {
    val t = model.task
    val ing = bkIngs[t.ing]
    BoxWithConstraints(modifier) {
        val w = maxWidth.value
        val h = maxHeight.value
        val ovenW = min(120f, w * 0.3f)
        val bowlW = min(260f, w * 0.64f)
        val bowlH = min(h * 0.62f, bowlW * 0.78f)
        val baking = model.stage == BakeryModel.Stage.baking
        // The cooling rack: everything baked this run.
        BKRack(model.bakes, Modifier.position(w / 2, 40f).width(min(w, 330f).dp))
        // The dome oven, always waiting on the worktop.
        BKOven(baking && model.bakeStep == 0, baking && model.bakeStep == 1, ovenW, ovenW * 1.05f,
            Modifier.position(w - ovenW / 2 - 2, h - ovenW * 0.525f))
        if (t.kind == BKTask.Kind.jug && !baking) {
            BKJugStation(model, w - ovenW - 8, h)
        } else {
            // Into the oven it slides: shrinks along the worktop into the oven's mouth, then is gone.
            val slide by animateFloatAsState(if (baking) 1f else 0f, if (baking) easeIn(0.7) else swiftSpring(), label = "slide")
            val fade by animateFloatAsState(if (baking) 0f else 1f, if (baking) easeIn(0.15, delay = 0.65) else swiftSpring(), label = "fade")
            val colW = w - ovenW - 6
            Column(
                Modifier
                    .size(colW.dp, h.dp)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        val s = 1f - 0.84f * slide
                        scaleX = s; scaleY = s
                        translationX = slide * ((w - ovenW / 2 - 2) - colW / 2) * density
                        translationY = slide * (-ovenW * 1.05f * 0.22f) * density
                        alpha = fade
                    },
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom), horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!baking) BKSumStrip(model)
                // SwiftUI centres an HStack wider than its column and lets it spill evenly past both
                // edges; a Compose Row is clamped to the column and spills only to the right, which
                // pushed the cup and bowl ~20 pt right, over the oven. Measure it unbounded, centred.
                Row(Modifier.wrapContentWidth(Alignment.CenterHorizontally, unbounded = true),
                    verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (t.kind == BKTask.Kind.choice && !baking) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            BKToolView(t.choiceTool, ing.color, t.choiceTool.drawSize * 1.3f)
                            LuText("only this!", luFont(15f, Heavy), colorHex(0x6a3a0e), maxLines = 1,
                                modifier = Modifier.drawBehind { drawRoundRect(colorHex(0xfffaf0).opacity(0.92f), cornerRadius = CornerRadius(size.height / 2)) }
                                    .padding(horizontal = 8.dp, vertical = 2.dp))
                        }
                    }
                    val small = t.kind == BKTask.Kind.choice && !baking
                    BKBowl(model, ing, if (small) bowlW * 0.74f else bowlW, if (small) bowlH * 0.8f else bowlH)
                }
            }
        }
        val pop by animateFloatAsState(if (baking && model.bakeStep == 1) 1f else 0f, swiftSpring(0.5, 0.6), label = "pop")
        if (pop > 0.01f || (baking && model.bakeStep == 1)) {
            Box(Modifier.position(w * 0.42f, h * 0.45f).graphicsLayer {
                transformOrigin = TransformOrigin(1f, 1f)
                val s = 0.2f + 0.8f * pop; scaleX = s; scaleY = s; alpha = pop.coerceIn(0f, 1f)
            }, contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        PtCanvas(Modifier.size(1.dp)) {
                            drawCircle(Brush.radialGradient(0f to colorHex(0xffb347).opacity(0.55f), 1f to Color.Transparent, center = Offset.Zero, radius = 80f), 80f, Offset.Zero)
                        }
                        LuText(model.recipe.emoji, sysFont(110f), maxLines = 1)
                    }
                    LuText(model.recipe.name, luSerif(24f, FontWeight.Black), colorHex(0x5a2e10), maxLines = 1,
                        modifier = Modifier.drawBehind { drawRoundRect(colorHex(0xfffaf0).opacity(0.92f), cornerRadius = CornerRadius(size.height / 2)) }
                            .padding(horizontal = 12.dp, vertical = 4.dp))
                }
                MarketSparks(model.bakes.size, glyphs = listOf("✨", "⭐️", "💛"), radius = 120f)
            }
        }
    }
}

/** "1 + ¼ + ¼ = 1½ cups" under the bowl's rim — the scoops as a sum. */
@Composable
private fun BKSumStrip(model: BakeryModel) {
    val t = model.task
    val spoony = model.scoops.any { it.isSpoon }
    val text = if (model.scoops.isEmpty()) (if (t.kind == BKTask.Kind.choice) " " else "Tap a cup to scoop!")
    else if (model.scoops.size == 1 && !spoony) bkAmt(model.sum)
    else {
        val eq = bkEquation(model.scoops)
        if (!spoony && bkIsCupAmount(model.sum)) eq + " = " + bkAmt(model.sum) else eq
    }
    LuText(text, luFont(if (model.scoops.isEmpty()) 17f else 22f, Heavy), colorHex(if (model.revealed) 0x2f7a3a else 0x3a2510),
        maxLines = 1, minimumScaleFactor = 0.6f,
        // Nothing scooped yet on an "only this cup" step: the strip keeps its room but isn't drawn
        // (an empty capsule read as a stray disc over the bowl).
        modifier = Modifier.graphicsLayer { alpha = if (text.isBlank()) 0f else 1f }.drawBehind {
            val k = density
            val r = CornerRadius(size.height / 2)
            drawRoundRect(colorHex(0xfffaf0).opacity(0.92f), cornerRadius = r)
            drawRoundRect(colorHex(if (model.revealed) Lu.mint else 0xc9a46a), Offset(k, k), Size(size.width - 2 * k, size.height - 2 * k),
                CornerRadius(size.height / 2 - k), style = Stroke(2 * k))
        }.padding(horizontal = 14.dp, vertical = 6.dp))
}

@Composable
private fun BKJugStation(model: BakeryModel, w: Float, h: Float) {
    val t = model.task
    val ing = bkIngs[t.ing]
    val jugH = min(h - 165, 300f)
    val jugW = min(150f, w * 0.55f)
    val raw = (min(model.jug, t.capacity + 3.0) / t.capacity).toFloat()
    val frac by animateFloatAsState(raw, if (model.right == false) easeInOut(0.6) else com.timpsonlyceum.ludus.core.linear(0.05), label = "jug")
    val tilt by animateFloatAsState(if (model.holding) -110f else -20f, swiftSpring(0.3, 0.7), label = "tilt")
    val shake = remember { Animatable(model.lastMiss.toFloat()) }
    LaunchedEffect(model.lastMiss) { shake.animateTo(model.lastMiss.toFloat(), com.timpsonlyceum.ludus.core.linear(0.4)) }
    Box(Modifier.size(w.dp, h.dp), contentAlignment = Alignment.BottomCenter) {
        if (model.holding) {
            val sh = max(0f, jugH * (1 - min(1f, frac)) + 60)
            Box(Modifier.offset(x = (-jugW * 0.12f).dp, y = (-jugH * min(1f, frac)).dp).size(10.dp, sh.dp).drawBehind {
                drawRect(colorHex(ing.color))
                drawRect(Color.Black.opacity(0.15f), style = Stroke(1 * density))
            })
        }
        BKJug(frac, ing.color, t.capacity, t.grid, t.labels, if (model.right == false) t.target.toFloat() / t.capacity else null, jugW, jugH,
            Modifier.graphicsLayer { translationX = marketShake(shake.value) * density })
        BKHolder(ing, Modifier.offset(x = (jugW * 0.12f + 14).dp, y = (-jugH + 4).dp).graphicsLayer {
            transformOrigin = TransformOrigin(0f, 1f); rotationZ = tilt
        })
    }
}

// MARK: Controls

@Composable
private fun BKControls(model: BakeryModel) {
    val t = model.task
    val open = model.stage == BakeryModel.Stage.working
    Box(Modifier.fillMaxWidth().heightIn(min = 120.dp).graphicsLayer { alpha = if (model.stage == BakeryModel.Stage.baking) 0.35f else 1f },
        contentAlignment = Alignment.BottomCenter) {
        when (t.kind) {
            BKTask.Kind.scoop -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (t.mode == BKTask.Mode.done) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BKSmallButton("↩︎  Tip one out", 0xf0e2c4, 0xb99a6a, open && model.scoops.isNotEmpty(), Modifier.weight(1f).testTag("tipout")) { model.tipOut() }
                        BKSmallButton("✓  Done!", Lu.mint, 0x2a6a33, open && model.scoops.isNotEmpty(), Modifier.weight(1f).testTag("done")) { model.done() }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (tool in t.tools) {
                        BKRackButton(tool, bkIngs[t.ing].color, if (model.scoops.lastOrNull() == tool) model.scoopBump else 0,
                            open && (t.budget?.let { model.scoops.size < it } ?: true), Modifier.weight(1f)) { model.scoop(tool) }
                    }
                }
            }
            BKTask.Kind.choice -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (n in t.choices) {
                    val p = model.picked
                    val st = if (p == null) MarketChoiceState.open else if (n == t.answer) MarketChoiceState.right
                    else if (n == p) MarketChoiceState.wrong else MarketChoiceState.faded
                    Box(Modifier.weight(1f).testTag("choice.$n")) { MarketChoiceButton("$n", st, 84f) { model.choose(n) } }
                }
            }
            BKTask.Kind.jug -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BKSmallButton("−  pour back", 0xf0e2c4, 0xb99a6a, open && model.jug > 0, Modifier.weight(1f).testTag("pourback")) { model.nudge(false) }
                    BKSmallButton("+  a drop more", 0xf0e2c4, 0xb99a6a, open, Modifier.weight(1f).testTag("dropmore")) { model.nudge(true) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val k by animateFloatAsState(if (model.holding) 0.96f else 1f, swiftSpring(), label = "hold")
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 72.dp)
                            .graphicsLayer { scaleX = k; scaleY = k; alpha = if (open) 1f else 0.5f }
                            .drawBehind {
                                val d = density
                                val cols = if (model.holding) listOf(colorHex(Lu.tangerine), colorHex(0xc0702a)) else listOf(colorHex(Lu.gold), colorHex(Lu.tangerine))
                                drawRoundRect(Brush.verticalGradient(cols), cornerRadius = CornerRadius(18 * d))
                                drawRoundRect(colorHex(0xb96b1e), Offset(1.5f * d, 1.5f * d), Size(size.width - 3 * d, size.height - 3 * d), CornerRadius(16.5f * d), style = Stroke(3 * d))
                            }
                            .semantics { contentDescription = if (model.holding) "Pouring" else "Hold to pour" }
                            .testTag("pour")
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    model.startPour()
                                    while (true) {
                                        val e = awaitPointerEvent()
                                        if (e.changes.none { it.pressed }) break
                                    }
                                    model.stopPour()
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        LuText(if (model.holding) "POURING…" else "HOLD TO POUR", luSerif(20f, FontWeight.Black).tracking(1f), colorHex(0x3a2708), maxLines = 1)
                    }
                    val can = open && model.jug >= 0.5
                    // .opacity(0.5) + .disabled: SwiftUI fades each piece on its own (no compositing
                    // group), so the label is faded over the faded fill, not cut out of one layer.
                    val ba = if (can) 1f else 0.5f * PLAIN_DISABLED_ALPHA
                    Column(
                        Modifier
                            .size(120.dp, 72.dp)
                            .drawBehind {
                                val d = density
                                drawRoundRect(colorHex(Lu.mint), cornerRadius = CornerRadius(18 * d), alpha = ba)
                                drawRoundRect(colorHex(0x2a6a33), Offset(1.5f * d, 1.5f * d), Size(size.width - 3 * d, size.height - 3 * d), CornerRadius(16.5f * d), style = Stroke(3 * d), alpha = ba)
                            }
                            .tap("Into the bowl!", enabled = can) { model.done() }
                            .testTag("intobowl"),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        LuText("🥣", sysFont(28f), modifier = Modifier.graphicsLayer { alpha = ba }, maxLines = 1)
                        LuText("Into the bowl!", luFont(13f, Heavy), colorHex(0x1f3d29), Modifier.graphicsLayer { alpha = ba }, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun BKSmallButton(title: String, fill: Int, edge: Int, enabled: Boolean, modifier: Modifier, action: () -> Unit) {
    val a = if (enabled) 1f else 0.45f * PLAIN_DISABLED_ALPHA
    Box(
        modifier
            .heightIn(min = 48.dp)
            .drawBehind {   // .opacity(0.45) + .disabled, on each piece (see the bowl button)
                val d = density
                drawRoundRect(colorHex(fill), cornerRadius = CornerRadius(14 * d), alpha = a)
                drawRoundRect(colorHex(edge), Offset(1.25f * d, 1.25f * d), Size(size.width - 2.5f * d, size.height - 2.5f * d), CornerRadius(12.75f * d), style = Stroke(2.5f * d), alpha = a)
            }
            .tap(title, enabled = enabled, onClick = action),
        contentAlignment = Alignment.Center,
    ) { LuText(title, luFont(17f, Heavy), colorHex(0x2a1a10), Modifier.graphicsLayer { alpha = a }, maxLines = 1) }
}

// MARK: - Pieces

/** A wire cooling rack on the wall, filling up with what Ursa has baked this run. */
@Composable
private fun BKRack(bakes: List<String>, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.height(38.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            if (bakes.isEmpty()) LuText("Ursa's cooling rack", luFont(16f, Heavy), colorHex(0x6a4a2a), maxLines = 1)
            else bakes.takeLast(8).forEachIndexed { i, b ->
                key(i) {
                    val a = remember { Animatable(0f) }
                    LaunchedEffect(Unit) { a.animateTo(1f, swiftSpring(0.4, 0.6)) }
                    LuText(b, sysFont(30f), maxLines = 1, modifier = Modifier.graphicsLayer { scaleX = a.value; scaleY = a.value; alpha = a.value.coerceIn(0f, 1f) })
                }
            }
        }
        PtCanvas(Modifier.fillMaxWidth().height(12.dp)) { sz ->
            drawRoundRect(colorHex(0x6a5a4a), Offset(0f, 4f), Size(sz.width, 4f), CornerRadius(2f))
            // Nine prongs spread along the bar (each followed by an equal gap).
            val inner = sz.width - 12
            val gap = (inner - 9 * 2) / 9
            for (i in 0 until 9) drawRect(colorHex(0x8a7a6a), Offset(6 + i * (2 + gap), 6f + 5 - 5), Size(2f, 10f))
        }
    }
}

/** A cup on the rack: tap it to scoop. It tips when it has just been used. */
@Composable
private fun BKRackButton(tool: BKTool, fill: Int, bump: Int, enabled: Boolean, modifier: Modifier, action: () -> Unit) {
    val tip = remember { Animatable(0f) }
    LaunchedEffect(bump) {
        if (bump <= 0) return@LaunchedEffect
        tip.animateTo(1f, easeOut(0.12))
        delay(60)
        tip.animateTo(0f, swiftSpring(0.3, 0.5))
    }
    // .opacity(0.5) + .disabled. SwiftUI's opacity fades each drawn piece on its own (no compositing
    // group), so the card shows through the cup and the cup's parts through each other: [la] goes on
    // every piece, not on one layer (a layer read as a lighter, flatter cup).
    val la = if (enabled) 1f else 0.5f * PLAIN_DISABLED_ALPHA
    Column(
        modifier
            .heightIn(min = 100.dp)
            .drawBehind {
                val d = density
                drawRoundRect(colorHex(0xfff6e4), cornerRadius = CornerRadius(16 * d), alpha = la)
                drawRoundRect(colorHex(tool.color), Offset(1.5f * d, 1.5f * d), Size(size.width - 3 * d, size.height - 3 * d), CornerRadius(14.5f * d), style = Stroke(3 * d), alpha = la)
            }
            .tap("Scoop: ${tool.toolName}", enabled = enabled, onClick = action)
            .testTag("tool.${tool.name}"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.height(66.dp), contentAlignment = Alignment.BottomCenter) {
            BKToolView(tool, fill, tool.drawSize, la, Modifier.graphicsLayer { transformOrigin = TransformOrigin(0.5f, 1f); rotationZ = -35f * tip.value })
        }
        LuText(tool.toolName, luFont(if (tool.isSpoon) 13f else 16f, Heavy), colorHex(0x2a1a10).copy(alpha = la), maxLines = 1, minimumScaleFactor = 0.7f)
    }
}

/** A nested measuring cup (coloured plastic, heaped with the ingredient) or a steel spoon. */
@Composable
private fun BKToolView(tool: BKTool, fill: Int, size: Float, la: Float = 1f, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val s = size
    if (!tool.isSpoon) {
        // frame(1.7s × 1.05s).offset(x: 0.2s); every piece centred, then offset.
        PtCanvas(modifier.offset(x = (s * 0.2f).dp).size((s * 1.7f).dp, (s * 1.05f).dp)) {
            val c = Offset(s * 0.85f, s * 0.525f)
            val col = colorHex(tool.color)
            drawRoundRect(col.opacity(0.9f), Offset(c.x + s * 0.66f - s * 0.31f, c.y - s * 0.16f - s * 0.08f), Size(s * 0.62f, s * 0.16f), CornerRadius(s * 0.08f), alpha = la)
            val hc = Offset(c.x, c.y - s * 0.38f)
            drawOval(colorHex(fill), Offset(hc.x - s * 0.46f, hc.y - s * 0.17f), Size(s * 0.92f, s * 0.34f), alpha = la)
            drawOval(Color.Black.opacity(0.18f), Offset(hc.x - s * 0.46f, hc.y - s * 0.17f), Size(s * 0.92f, s * 0.34f), style = Stroke(1f), alpha = la)
            val bc = Offset(c.x, c.y + s * 0.02f)
            val body = bkCupShape(Rect(bc.x - s / 2, bc.y - s * 0.4f, bc.x + s / 2, bc.y + s * 0.4f))
            drawPath(body, Brush.horizontalGradient(listOf(col.opacity(0.95f), col.opacity(0.75f)), bc.x - s / 2, bc.x + s / 2), alpha = la)
            drawPath(body, Color.Black.opacity(0.25f), style = Stroke(1.5f), alpha = la)
            val st = luFont(s * 0.46f).copy(color = Color.White)
            drawTextPt(measurer, tool.glyph, st.copy(color = Color.Black.opacity(0.35f)), Offset(c.x, c.y + s * 0.06f + 1), alpha = la)
            drawTextPt(measurer, tool.glyph, st, Offset(c.x, c.y + s * 0.06f), alpha = la)
        }
    } else {
        PtCanvas(modifier.offset(x = (-s * 0.25f).dp).size((s * 1.9f).dp, (s * 0.8f).dp).graphicsLayer { scaleX = 1.15f; scaleY = 1.15f }) {
            val c = Offset(s * 0.95f, s * 0.4f)
            val hc = Offset(c.x + s * 0.62f, c.y - s * 0.05f)
            drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xe6eaee), colorHex(0x8d969f)), hc.y - s * 0.08f, hc.y + s * 0.08f),
                Offset(hc.x - s * 0.55f, hc.y - s * 0.08f), Size(s * 1.1f, s * 0.16f), CornerRadius(s * 0.08f), alpha = la)
            val bo = Offset(c.x - s * 0.39f, c.y - s * 0.25f)
            val bs = Size(s * 0.78f, s * 0.5f)
            drawOval(Brush.linearGradient(listOf(colorHex(0xf2f4f6), colorHex(0x8d969f)), bo, Offset(bo.x + bs.width, bo.y + bs.height)), bo, bs, alpha = la)
            drawOval(colorHex(fill), Offset(bo.x + s * 0.08f, bo.y + s * 0.08f - s * 0.04f), Size(bs.width - s * 0.16f, bs.height - s * 0.16f), alpha = la)
            drawOval(colorHex(0x5d666f), bo, bs, style = Stroke(1.2f), alpha = la)
        }
    }
}

private fun bkCupShape(r: Rect): Path = Path().apply {
    moveTo(r.left, r.top)
    lineTo(r.right, r.top)
    lineTo(r.right - r.width * 0.1f, r.bottom - r.height * 0.18f)
    quadraticTo(r.center.x, r.bottom + r.height * 0.12f, r.left + r.width * 0.1f, r.bottom - r.height * 0.18f)
    close()
}

/** The smoky-glass mixing bowl: every scoop a layer you can count, the finished steps as batter at
 *  the bottom. Revealed: the layers are the right answer (outlined green). */
@Composable
private fun BKBowl(model: BakeryModel, ing: BKIngredient, width: Float, height: Float) {
    val t = model.task
    val shake = remember { Animatable(model.lastMiss.toFloat()) }
    LaunchedEffect(model.lastMiss) { shake.animateTo(model.lastMiss.toFloat(), com.timpsonlyceum.ludus.core.linear(0.4)) }
    val capacity = run {
        val base = (if (t.kind == BKTask.Kind.choice) t.target else max(t.target, t.solution.maxOfOrNull { it.tsp } ?: 12)).toDouble()
        max(max(base * 1.35, model.sum * 1.08), 20.0)
    }
    val inner = height * 0.9f
    val batter = model.doneIngs.map { bkIngs[it].color }
    val usable = max(10f, inner - batter.size * 9f - 4)
    val measurer = rememberTextMeasurer()
    // Each layer grows in from the top (keyed by its slot and whether it's the revealed answer).
    val layers = model.scoops
    val anims = remember(model.serial, model.revealed) { HashMap<Int, Animatable<Float, *>>() }
    for (i in layers.indices) {
        val a = anims.getOrPut(i) { Animatable(0f) }
        LaunchedEffect(model.serial, model.revealed, i) { a.animateTo(1f, swiftSpring(0.35, 0.75)) }
    }
    PtCanvas(Modifier
        .size(width.dp, height.dp)
        .graphicsLayer { translationX = marketShake(shake.value) * density }
        .dropShadow(BowlShape, Color.Black.opacity(0.3f), 6.dp, y = 4.dp)) {
        val shape = bkBowlShape(Rect(0f, 0f, width, height))
        drawPath(shape, Brush.verticalGradient(listOf(colorHex(0x3a465a), colorHex(0x252d3b)), 0f, height))
        clipPath(shape) {
            var y = height
            // Batter (finished steps) at the bottom
            for (c in batter) {
                y -= 9
                drawRect(colorHex(c).opacity(0.85f), Offset(0f, y), Size(width, 9f))
                drawRect(Color.Black.opacity(0.15f), Offset(0f, y), Size(width, 1f))
            }
            for ((i, l) in layers.withIndex()) {
                val a = anims[i]?.value ?: 1f
                val lh = max(3f, usable * (l.tsp / capacity).toFloat()) * a
                y -= lh
                drawRect(colorHex(ing.color), Offset(0f, y), Size(width, lh))
                ing.speck?.let { sp -> drawSpeckle(sp, "${model.serial}-$i-${l.name}${if (model.revealed) "r" else ""}", Rect(0f, y, width, y + lh)) }
                if (lh >= 18) {
                    drawTextPt(measurer, l.glyph, luFont(min(18f, lh * 0.6f)).copy(color = Color.Black.opacity(0.55f)), Offset(width / 2, y + lh / 2))
                }
                drawRect(Color.White.opacity(0.75f), Offset(0f, y), Size(width, 1.5f))
                if (model.revealed) drawRect(colorHex(Lu.mint), Offset(0f, y), Size(width, 3f))
            }
        }
        // Glass sheen + rim
        drawPath(shape, Color.White.opacity(0.85f), style = Stroke(4f))
        drawPath(shape, colorHex(0x1a2030), style = Stroke(1.2f))
        drawOval(Color.White.opacity(0.7f), Offset(0f, -8f), Size(width, 16f), style = Stroke(3f))
        val sc = Offset(width / 2 - width * 0.36f, height * 0.4f)
        rotate(18f, sc) { drawRoundRect(Color.White.opacity(0.18f), Offset(sc.x - 5, sc.y - height * 0.25f), Size(10f, height * 0.5f), CornerRadius(5f)) }
        // Foot
        drawRoundRect(colorHex(0x2a3344), Offset(width / 2 - width * 0.18f, height - 4), Size(width * 0.36f, 10f), CornerRadius(5f))
    }
}

private val BowlShape: Shape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(bkBowlShape(Rect(0f, 0f, size.width, size.height)))
}

private fun bkBowlShape(r: Rect): Path = Path().apply {
    val w = r.width
    val h = r.height
    moveTo(r.left, r.top)
    lineTo(r.right, r.top)
    cubicTo(r.right, r.top + h * 0.7f, r.left + w * 0.86f, r.bottom, r.left + w * 0.68f, r.bottom)
    lineTo(r.left + w * 0.32f, r.bottom)
    cubicTo(r.left + w * 0.14f, r.bottom, r.left, r.top + h * 0.7f, r.left, r.top)
    close()
}

/** Little dots so oats, berries and chips read as what they are. */
private fun DrawScope.drawSpeckle(color: Int, seed: String, r: Rect) {
    var x = (seed.hashCode().toLong() and 0xffffffffL) or 1L
    fun rnd(): Float { x = x xor (x shl 13); x = x xor (x ushr 7); x = x xor (x shl 17); return ((x ushr 1) % 1000).toFloat() / 1000 }
    val n = (r.width * r.height / 140).toInt()
    val c = colorHex(color)
    for (i in 0 until n) {
        val d = 1.5f + rnd() * 2.5f
        drawOval(c, Offset(r.left + rnd() * r.width, r.top + rnd() * r.height), Size(d, d))
    }
}

/** Ursa's dome oven (a Roman bakery oven like the ones at Pompeii): brick dome, arched mouth. */
@Composable
private fun BKOven(glow: Boolean, open: Boolean, w: Float, h: Float, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    PtCanvas(modifier.size(w.dp, h.dp)) {
        // Base
        drawRoundRect(colorHex(0x8a8070), Offset(0f, h - h * 0.22f), Size(w, h * 0.22f), CornerRadius(4f))
        // Dome
        val dw = w * 0.92f
        val dh = h * 0.72f
        val dome = bkArch(Rect(w / 2 - dw / 2, h - h * 0.2f - dh, w / 2 + dw / 2, h - h * 0.2f))
        drawPath(dome, Brush.verticalGradient(listOf(colorHex(0xc0683e), colorHex(0x8a4428)), h - h * 0.2f - dh, h - h * 0.2f))
        clipPath(dome) {
            val block = 4 * 1.5f + 3 * h * 0.11f + h * 0.12f
            var y = (h - h * 0.2f - dh) + (dh - block) / 2 + h * 0.12f
            for (i in 0 until 4) { drawRect(colorHex(0x6a3420).opacity(0.5f), Offset(0f, y), Size(w, 1.5f)); y += 1.5f + h * 0.11f }
        }
        drawPath(dome, colorHex(0x5a2a18), style = Stroke(2f))
        // Mouth
        val mw = w * 0.42f
        val mh = h * 0.3f
        val mouthR = Rect(w / 2 - mw / 2, h - h * 0.2f - mh, w / 2 + mw / 2, h - h * 0.2f)
        val mouth = bkArch(mouthR)
        if (glow) {
            drawCircle(Brush.radialGradient(0f to colorHex(0xff9a3a).opacity(0.6f), 1f to Color.Transparent, center = mouthR.center, radius = mw * 0.9f), mw * 0.9f, mouthR.center)
            drawPath(mouth, Brush.radialGradient(0f to colorHex(0xffe08a), 2f / (w * 0.4f) to colorHex(0xffe08a), 0.5f to colorHex(0xff8a2a), 1f to colorHex(0x6a1a08),
                center = Offset(mouthR.center.x, mouthR.bottom), radius = w * 0.4f))
        } else {
            drawPath(mouth, Brush.verticalGradient(listOf(colorHex(0x2a1208), colorHex(if (open) 0x8a3a12 else 0x4a2210)), mouthR.top, mouthR.bottom))
        }
        // Chimney
        drawRect(colorHex(0x8a4428), Offset(w / 2 + w * 0.18f - w * 0.07f, h - h * 0.86f - h * 0.16f), Size(w * 0.14f, h * 0.16f))
        if (glow || open) {
            val st = sysFont(w * 0.2f)
            val sz = com.timpsonlyceum.ludus.core.measureTextPt(measurer, "💨", st)
            drawTextPt(measurer, "💨", st, Offset(w / 2 + w * 0.22f, h - h * 1.02f - sz.height / 2), alpha = 0.8f)
        }
    }
}

private fun bkArch(r: Rect): Path = Path().apply {
    moveTo(r.left, r.bottom)
    lineTo(r.left, r.top + r.width / 2)
    arcTo(Rect(r.left, r.top, r.right, r.top + r.width), 180f, 180f, false)
    lineTo(r.right, r.bottom)
    close()
}

/** The liquid's container: a bottle or a honey jar (80 × 90). */
@Composable
private fun BKHolder(ing: BKIngredient, modifier: Modifier) {
    Box(modifier.size(80.dp, 90.dp), contentAlignment = Alignment.Center) {
        if (ing.holder == "jar") {
            Box(Modifier.size(70.dp, 66.dp).drawBehind {
                val d = density
                drawRoundRect(colorHex(ing.color), cornerRadius = CornerRadius(18 * d))
                drawRoundRect(colorHex(0x8a5a10), Offset(d, d), Size(size.width - 2 * d, size.height - 2 * d), CornerRadius(17 * d), style = Stroke(2 * d))
            }, contentAlignment = Alignment.Center) { LuText("HONEY", luFont(11f, Heavy), colorHex(0x6a3a0e), maxLines = 1) }
            Box(Modifier.offset(y = (-36).dp).size(58.dp, 12.dp).drawBehind { drawRoundRect(colorHex(0xd9a33a), cornerRadius = CornerRadius(4 * density)) })
        } else {
            Box(Modifier.size(52.dp, 80.dp).drawBehind {
                val d = density
                drawRoundRect(colorHex(ing.color).opacity(0.95f), cornerRadius = CornerRadius(12 * d))
                drawRoundRect(colorHex(0x3a4658), Offset(1.25f * d, 1.25f * d), Size(size.width - 2.5f * d, size.height - 2.5f * d), CornerRadius(10.75f * d), style = Stroke(2.5f * d))
            }, contentAlignment = Alignment.Center) {
                LuText(ing.name.uppercase(), luFont(11f, Heavy), colorHex(0x2f3e5a), maxLines = 1,
                    modifier = Modifier.requiredSize(80.dp, 20.dp).graphicsLayer { rotationZ = -90f }, align = androidx.compose.ui.text.style.TextAlign.Center)
            }
            Box(Modifier.offset(y = (-50).dp).size(22.dp, 26.dp).drawBehind {
                val d = density
                drawRoundRect(colorHex(ing.color), cornerRadius = CornerRadius(4 * d))
                drawRoundRect(colorHex(0x3a4658), Offset(1.25f * d, 1.25f * d), Size(size.width - 2.5f * d, size.height - 2.5f * d), CornerRadius(2.75f * d), style = Stroke(2.5f * d))
            })
        }
    }
}

/** The glass jug, smoked dark so milk and water show, with bright marks. `answer`: the right line,
 *  shown in green after a miss. */
@Composable
private fun BKJug(fill: Float, color: Int, capacity: Int, grid: Int, labels: Boolean, answer: Float?, width: Float, height: Float, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    val inner = height - 16
    Box(modifier.size(width.dp, height.dp)) {
        PtCanvas(Modifier.size(width.dp, height.dp)) {
            drawRoundRect(Brush.verticalGradient(listOf(colorHex(0x33404f), colorHex(0x1f2834)), 0f, height), Offset.Zero, Size(width, height), CornerRadius(14f))
            val lh = max(0f, inner * min(1.02f, fill))
            if (lh > 0) {
                val o = Offset(8f, height - 8 - lh)
                drawRoundRect(colorHex(color), o, Size(width - 16, lh), CornerRadius(10f))
                drawRoundRect(Brush.verticalGradient(listOf(Color.White.opacity(0.3f), Color.Transparent), o.y, o.y + lh), o, Size(width - 16, lh), CornerRadius(10f))
            }
            drawRoundRect(Color.White.opacity(0.85f), Offset.Zero, Size(width, height), CornerRadius(14f), style = Stroke(4f))
            // The handle (right of the jug)
            val hc = Offset(width / 2 + width / 2 + 24, height - height * 0.3f - height * 0.25f)
            val ho = Offset(hc.x - 23, hc.y - height * 0.25f)
            drawRoundRect(colorHex(0x33404f), ho, Size(46f, height * 0.5f), CornerRadius(20f), style = Stroke(10f))
            drawRoundRect(Color.White.opacity(0.7f), ho, Size(46f, height * 0.5f), CornerRadius(20f), style = Stroke(2f))
            // Marks
            val n = capacity / grid
            for (i in 1..n) {
                val tw = i * grid
                val y = height - (8 + inner * tw / capacity)
                val whole = tw % bkCup == 0
                val half = tw % 24 == 0
                val right = width - 4
                val lw = if (whole) 44f else 28f
                val lt = if (whole) 4f else 3f
                drawRect(Color.Black.opacity(0.5f), Offset(right - lw, y - lt / 2 + 0.5f), Size(lw, lt))
                drawRect(colorHex(0xffd27a), Offset(right - lw, y - lt / 2), Size(lw, lt))
                if (labels || whole || half) {
                    val st = luFont(if (whole) 18f else 15f, Heavy).copy(color = colorHex(0x2a1a10))
                    val txt = bkMark(tw)
                    val sz = com.timpsonlyceum.ludus.core.measureTextPt(measurer, txt, st)
                    val cx = right - lw - 4 - (sz.width + 8) / 2
                    drawRoundRect(colorHex(0xffe7a8), Offset(cx - (sz.width + 8) / 2, y - sz.height / 2), Size(sz.width + 8, sz.height), CornerRadius(sz.height / 2))
                    drawTextPt(measurer, txt, st, Offset(cx, y))
                }
            }
        }
        if (answer != null) {
            // ━━━ ◀︎ ✓ at the right level
            Row(Modifier.align(Alignment.BottomCenter).requiredSize((width + 30).dp, 30.dp)
                .offset(x = 14.dp, y = (-(8 + inner * answer) + 15).dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).height(6.dp).drawBehind { drawRect(colorHex(Lu.mint)) })
                LuText("◀︎", luFont(22f), colorHex(Lu.mint), maxLines = 1)
                AnswerMark(AnswerVerdict.right, 22.dp)     // the right level, by shape too
            }
        }
    }
}

private fun bkMark(tw: Int): String {
    val w = tw / bkCup
    val f = bkFracGlyph[tw % bkCup] ?: ""
    return if (w == 0) f else "$w$f"
}
