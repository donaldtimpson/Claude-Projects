package com.timpsonlyceum.ludus.games.vesuvius

import com.timpsonlyceum.ludus.core.drawSwiftPathShadow
import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.LudusDice
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.AmbientArt
import com.timpsonlyceum.ludus.core.AmbientLayer
import com.timpsonlyceum.ludus.core.AmbientSprite
import com.timpsonlyceum.ludus.core.AmbientTrack
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.GameSpec
import com.timpsonlyceum.ludus.core.Haptics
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
import com.timpsonlyceum.ludus.core.SwiftEaseInOut
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.answerStroke
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.luShade
import com.timpsonlyceum.ludus.core.measureTextPt
import com.timpsonlyceum.ludus.core.mono
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.rememberGameTime
import com.timpsonlyceum.ludus.core.rounded
import com.timpsonlyceum.ludus.core.roundedUp
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.FeelDust
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.LibrarySpeakerButton
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// MARK: - Vulcan's Forge (VesuviusForgeView.swift — Vesuvius · Science, states of matter)
//
// Deep inside Vesuvius, Vulcan's crucible sits over a fire. Each order says what to make — and how
// hot it may get. HOLD the bellows and the fire roars, the thermometer climbs, and the stuff in the
// pot really changes. HOLD the snow bucket to cool. The ring on the order card fills only while the
// pot is in the asked-for state, inside the window, AND neither button is roaring at full — so
// holding BLOW never wins. (Boiling and evaporating need the fire; overshooting spoils the order.)
// PREDICTION rounds (from d≈4.6): two pots on one fire — "Which melts first?" — and later
// "which turns SOLID first?" and dry ice (it sublimes). Everything is tuned off `d` as on iOS.

// MARK: Materials

private enum class FState { solid, liquid, gas;
    val word: String get() = listOf("SOLID", "LIQUID", "GAS")[ordinal]
}

private data class FMat(
    val key: String,
    val name: String,
    val melt: Double,
    val boil: Double?,
    val lo: Double, val hi: Double,
    val solidHex: Int, val liquidHex: Int,
    val glows: Boolean,
    val fact: String,
) {
    val span: Double get() = hi - lo
}

private val fWater = FMat("water", "water", 0.0, 100.0, -30.0, 130.0, 0xc9ecff, 0x3f9be0, false,
    "Ice melts at 0°C and water boils at 100°C")
private val fMats: Map<String, FMat> = mapOf(
    "water" to fWater,
    "seawater" to FMat("seawater", "sea water", -2.0, 100.0, -10.0, 130.0, 0xd6eef5, 0x2f9a9a, false,
        "Water evaporates even below boiling and leaves its salt behind — Romans made salt in salt pans"),
    "chocolate" to FMat("chocolate", "chocolate", 34.0, null, 0.0, 70.0, 0x6b3b1f, 0x7a4425, false,
        "Chocolate melts at about 34°C — just under body heat — and scorches above about 50°C"),
    "wax" to FMat("wax", "candle wax", 60.0, null, 0.0, 120.0, 0xf4ead2, 0xe9d9a8, false,
        "Candle wax melts at about 60°C; candle makers keep it below about 90°C"),
    "tin" to FMat("tin", "tin", 232.0, null, 0.0, 400.0, 0xbfc4c9, 0xdfe4ea, false, "Tin melts at 232°C"),
    "lead" to FMat("lead", "lead", 327.0, null, 0.0, 500.0, 0x8d939c, 0xb3b9c2, false,
        "Lead melts at 327°C — Romans made water pipes from it (Latin: plumbum)"),
    "silver" to FMat("silver", "silver", 962.0, null, 0.0, 1400.0, 0xd9dde3, 0xf2f4f7, true,
        "Silver melts at 962°C — a little cooler than gold"),
    "gold" to FMat("gold", "gold", 1064.0, null, 0.0, 1500.0, 0xf2c230, 0xffd75a, true, "Gold melts at 1064°C"),
    "iron" to FMat("iron", "iron", 1538.0, null, 0.0, 2200.0, 0x6d6f75, 0xff9a3c, true,
        "Iron melts at 1538°C — hotter than gold"),
    "rock" to FMat("rock", "rock", 1150.0, null, 0.0, 1600.0, 0x4a4646, 0xff6a1a, true,
        "Basalt rock melts at about 1000–1200°C into magma; out of a volcano it's called lava"),
    "dryice" to FMat("dryice", "dry ice", -78.5, null, -100.0, 20.0, 0xf4f8fb, 0xf4f8fb, false,
        "Dry ice (frozen carbon dioxide) turns straight into gas at −78.5°C — that's called sublimation"),
)

/** Reference melting / boiling points (°C) the self-check holds the table to. */
private val fReference: Map<String, Pair<Double, Double?>> = mapOf(
    "water" to (0.0 to 100.0), "seawater" to (-2.0 to 100.0), "chocolate" to (34.0 to null), "wax" to (60.0 to null),
    "tin" to (232.0 to null), "lead" to (327.0 to null), "silver" to (962.0 to null), "gold" to (1064.0 to null),
    "iron" to (1538.0 to null), "rock" to (1150.0 to null), "dryice" to (-78.5 to null),
)

private fun aOrAn(w: String): String = if ("aeiou".contains(w.lowercase().firstOrNull() ?: 'x')) "an" else "a"

private sealed class FGoal {
    data class state(val s: FState) : FGoal()
    data object boiling : FGoal()
    data object evaporate : FGoal()
}

private data class FOrder(
    val mat: FMat,
    val start: FState,
    val startT: Double,
    val goal: FGoal,
    val lo: Double, val hi: Double,            // the window (°C)
    val ruinAbove: Double? = null,             // spoiled above this
    val ruinWhy: String = "",
    val ruinFrozen: Boolean = false,           // a liquid order that freezes solid is spoiled
    val ruinBoilDry: Boolean = false,
    val leak: Double = 0.1,                    // how fast heat drains toward room temperature
    val say: String,                           // the order card's words
    val done: String,                          // the cheer line
    val icon: String,                          // the order card's picture
    val title: String,                         // "MAKE IT LIQUID"
) {
    /** A cooling order (the snow does the work): to a colder state, or colder within the same one. */
    val cooling: Boolean
        get() {
            val g = goalState ?: return false
            return start.ordinal > g.ordinal || (start == g && hi < startT)
        }
    val goalState: FState?
        get() = when (goal) {
            is FGoal.state -> goal.s
            FGoal.boiling -> null
            FGoal.evaporate -> FState.liquid
        }
}

/** A prediction round: two pots (or dry ice and two answers). */
private data class FPredict(
    val kind: Kind,
    val mats: List<FMat>,                      // two for melt/freeze-first; one for sublime
    val labels: List<String> = emptyList(),    // the pots' names ("ice" for solid water)
    val answer: Int,                           // the pot (or 0 = LIQUID, 1 = GAS)
    val say: String,
    val fact: String,
    val from: Double, val to: Double,          // the shared thermometer's sweep
) {
    enum class Kind { meltFirst, freezeFirst, sublime }
}

private fun niceUp(x: Double, step: Double): Double = (x / step).roundedUp() * step

private fun fmtThousands(n: Int): String = String.format(Locale.US, "%,d", n)

/** One order from content tier `t` (difficulty `d` narrows the metal windows). */
private fun fOrder(t: Int, d: Double): FOrder {
    fun m(k: String): FMat = fMats.getValue(k)
    when (t) {
        0 -> {
            if (LudusDice.coin()) {
                return FOrder(fWater, FState.solid, -12.0, FGoal.state(FState.liquid), 0.0, 99.0, ruinBoilDry = true,
                    say = "Melt the ice into water — then let it sit!", done = "Ice → water!", icon = "💧", title = "MAKE IT LIQUID")
            }
            val c = m("chocolate")
            return FOrder(c, FState.solid, 14.0, FGoal.state(FState.liquid), 34.0, 50.0,
                ruinAbove = 52.0, ruinWhy = "Burnt! Chocolate scorches above about 50°C",
                say = "Melt the chocolate, but keep it under 50°C!", done = "Melted chocolate! 😋", icon = "🫗", title = "MAKE IT LIQUID")
        }
        1 -> return when (LudusDice.below(if (d > 3.2) 5 else 3)) {
            0 -> FOrder(fWater, FState.liquid, 20.0, FGoal.boiling, 100.0, 100.0, ruinBoilDry = true,
                say = "Boil the water — but don't let it boil dry!", done = "Bubbling away! ♨️", icon = "♨️", title = "KEEP IT BOILING")
            1 -> FOrder(fWater, FState.liquid, 18.0, FGoal.state(FState.solid), -30.0, -1.0,
                say = "Freeze the water into ice!", done = "Water → ice!", icon = "🧊", title = "MAKE IT SOLID")
            2 -> FOrder(m("wax"), FState.solid, 20.0, FGoal.state(FState.liquid), 60.0, 90.0,
                ruinAbove = 95.0, ruinWhy = "Too hot! Candle makers keep wax under 90°C",
                say = "Melt the candle wax — no hotter than 90°C!", done = "Melted wax!", icon = "🕯️", title = "MAKE IT LIQUID")
            3 -> FOrder(fWater, FState.gas, 118.0, FGoal.state(FState.liquid), 1.0, 99.0, ruinFrozen = true,
                say = "Cool the steam back into water!", done = "Steam → water drops!", icon = "💧", title = "MAKE IT LIQUID")
            else -> FOrder(fWater, FState.liquid, 26.0, FGoal.state(FState.liquid), 0.0, 12.0, ruinFrozen = true,
                say = "Chill the drink with snow — cold, but don't freeze it!", done = "Ice-cold, like Nero liked it!",
                icon = "🥤", title = "MAKE IT COLD")
        }
        2, 4 -> {
            val k = if (t == 4) "rock" else listOf("tin", "lead", "silver", "gold", "iron").dicePick()!!
            val mat = m(k)
            val w = max(0.1, min(0.2, 0.2 - (d - 3.8) / 5.2 * 0.1))
            val step = if (mat.span > 1000) 50.0 else 10.0
            // Rock: lava is about 1,000–1,250°C, so its window stops there.
            val ceil = if (k == "rock") 1250.0 else niceUp(mat.melt + w * mat.span, step)
            val what = if (k == "rock") "the rock into lava" else "the ${mat.name}"
            if (LudusDice.coin()) {
                return FOrder(mat, FState.solid, 20.0, FGoal.state(FState.liquid), mat.melt, ceil,
                    ruinAbove = ceil + mat.span * 0.04,
                    ruinWhy = if (k == "rock") "Too hot — that's hotter than real lava!" else "Too hot! Overheated metal spoils the casting",
                    say = "Melt $what — no hotter than ${fmtThousands(ceil.toInt())}°C!",
                    done = if (k == "rock") "Rock → lava! 🌋" else "Molten ${mat.name}!", icon = "🔥", title = "MAKE IT LIQUID")
            }
            val bar = if (k == "rock") "new rock (basalt)" else "${aOrAn(mat.name)} ${mat.name} bar"
            return FOrder(mat, FState.liquid, mat.melt + mat.span * 0.2, FGoal.state(FState.solid),
                mat.lo, mat.melt - mat.span * 0.05, leak = 0.03,
                say = if (k == "rock") "Cool the lava into rock — use the snow!" else "Cast the ${mat.name}: cool it SOLID with snow!",
                done = if (k == "rock") "Lava → new rock (basalt)!" else cap(bar) + "!",
                icon = if (k == "rock") "🪨" else "🧱", title = "MAKE IT SOLID")
        }
        else -> return FOrder(m("seawater"), FState.liquid, 20.0, FGoal.evaporate, 40.0, 99.0,
            ruinAbove = 99.5, ruinWhy = "It's boiling — the brine spits! Evaporate it gently, below 100°C",
            say = "Dry the sea water into salt — warm, but don't let it boil!", done = "Salt! 🧂",
            icon = "🧂", title = "EVAPORATE IT")
    }
}

private fun cap(s: String): String = s.take(1).uppercase() + s.drop(1)

/** Swift's `String.capitalized`: every word's first letter up, the rest down. */
private fun capWords(s: String): String = s.lowercase().split(" ").joinToString(" ") { cap(it) }

/** Melting-point pairs for "which melts first?", easy (far apart) to hard (close). Like with like. */
private val fKitchen: Set<String> = setOf("water", "chocolate", "wax")
private val fPairsEasy: List<Pair<String, String>> = listOf("water" to "wax", "tin" to "gold", "lead" to "iron", "tin" to "iron")
private val fPairsHard: List<Pair<String, String>> = listOf("water" to "chocolate", "chocolate" to "wax", "tin" to "lead",
    "lead" to "silver", "silver" to "gold", "gold" to "iron")

private fun fPredict(d: Double): FPredict {
    val roll = LudusDice.unit()
    if (d >= 6.5 && roll < 0.3) {
        // Sublimation: dry ice (gas) — or, as a check, ordinary ice (liquid).
        val dry = LudusDice.unit() < 0.7
        val mat = if (dry) fMats.getValue("dryice") else fWater
        return FPredict(FPredict.Kind.sublime, listOf(mat), listOf(if (dry) "dry ice" else "ice"), if (dry) 1 else 0,
            say = if (dry) "Dry ice is frozen carbon dioxide. Warm it: does it turn into a LIQUID or a GAS?"
            else "Warm the ice: what does it turn into first — a LIQUID or a GAS?",
            fact = if (dry) mat.fact else "Ice melts into liquid water first — it only boils into steam at 100°C",
            from = if (dry) -95.0 else -20.0, to = if (dry) 10.0 else 30.0)
    }
    val hard = LudusDice.unit() < max(0.0, min(0.8, (d - 4.6) / 3))
    val p = (if (hard) fPairsHard else fPairsEasy).dicePick()!!
    var mats = listOf(fMats.getValue(p.first), fMats.getValue(p.second)).diceShuffled()
    val freeze = d >= 6.5 && roll < 0.65
    if (mats[0].melt == mats[1].melt) mats = listOf(fWater, fMats.getValue("iron"))
    val low = if (mats[0].melt < mats[1].melt) 0 else 1
    val top = max(mats[0].melt, mats[1].melt)
    val bottom = min(mats[0].melt, mats[1].melt)
    val pad = max(15.0, (top - bottom) * 0.25)
    // Never sweep far below room temperature (and never anywhere near absolute zero).
    val cold = max(min(20.0, bottom - 15), bottom - pad)
    if (freeze) {
        val hi = 1 - low
        val nm = mats.map { it.name }
        return FPredict(FPredict.Kind.freezeFirst, mats, nm, hi,
            say = "Both are melted. As they cool, which turns SOLID first — the ${nm[0]} or the ${nm[1]}?",
            fact = "The ${nm[hi]} turns solid at ${mats[hi].melt.toInt()}°C, the ${nm[low]} only at ${mats[low].melt.toInt()}°C — a higher melting point sets sooner",
            from = top + pad, to = cold)
    }
    val nm = mats.map { if (it.key == "water") "ice" else it.name }
    return FPredict(FPredict.Kind.meltFirst, mats, nm, low,
        say = "Both on one fire: which melts first — the ${nm[0]} or the ${nm[1]}?",
        fact = "The ${nm[low]} melts at ${mats[low].melt.toInt()}°C, the ${nm[1 - low]} at ${mats[1 - low].melt.toInt()}°C",
        from = cold, to = top + pad)
}

// MARK: Heat physics (enthalpy, in thermometer degrees)

private data class FRead(val t: Double, val melted: Double, val boiled: Double)

/** The heat a material holds, with plateaus at its melting / boiling points (latent heat). */
private class FHeat(val mat: FMat) {
    val L1: Double get() = mat.span * 0.22
    val L2: Double get() = mat.span * 0.28

    fun h(forT: Double, state: FState): Double = when (state) {
        FState.solid -> min(forT, mat.melt)
        FState.liquid -> max(mat.melt, min(forT, mat.boil ?: Double.POSITIVE_INFINITY)) + L1
        FState.gas -> max(forT, mat.boil ?: forT) + L1 + L2
    }

    /** Temperature, fraction melted (0…1) and fraction boiled (0…1) for heat `h`. */
    fun read(h: Double): FRead {
        if (h < mat.melt) return FRead(h, 0.0, 0.0)
        if (h < mat.melt + L1) return FRead(mat.melt, (h - mat.melt) / L1, 0.0)
        val b = mat.boil ?: return FRead(h - L1, 1.0, 0.0)
        if (h < b + L1) return FRead(h - L1, 1.0, 0.0)
        if (h < b + L1 + L2) return FRead(b, 1.0, (h - b - L1) / L2)
        return FRead(h - L1 - L2, 1.0, 1.0)
    }

    fun state(h: Double): FState? {
        val r = read(h)
        if (r.boiled >= 1) return FState.gas
        if (r.melted >= 1 && r.boiled <= 0) return FState.liquid
        if (r.melted <= 0) return FState.solid
        return null      // part-way through a change
    }

    val hMin: Double get() = mat.lo
    val hMax: Double get() = mat.hi + L1 + (if (mat.boil == null) 0.0 else L2)
}

/** Is the order's goal met at heat `h` (state + window)? */
private fun fGoalMet(o: FOrder, h: Double): Boolean {
    val p = FHeat(o.mat)
    val r = p.read(h)
    return when (val g = o.goal) {
        FGoal.boiling -> r.boiled > 0.02 && r.boiled < 0.98
        FGoal.evaporate -> p.state(h) == FState.liquid && r.t >= o.lo && r.t <= o.hi
        is FGoal.state -> p.state(h) == g.s && r.t >= o.lo - 0.01 && r.t <= o.hi + 0.01
    }
}

/** A comfortable heat inside the goal (the answer shown after a miss; the bot's aim). */
private fun fGoalHeat(o: FOrder): Double {
    val p = FHeat(o.mat)
    return when (val g = o.goal) {
        FGoal.boiling -> (o.mat.boil ?: 100.0) + p.L1 + p.L2 * 0.35
        FGoal.evaporate -> p.h(80.0, FState.liquid)
        is FGoal.state -> {
            val mid = if (g.s == FState.solid) max(o.lo, o.hi - o.mat.span * 0.08) else (o.lo + o.hi) / 2
            p.h(mid, g.s)
        }
    }
}

/** Why the pot is spoiled at heat `h` (null = fine). */
private fun fRuin(o: FOrder, h: Double): String? {
    val p = FHeat(o.mat)
    val r = p.read(h)
    o.ruinAbove?.let { top -> if (r.t > top) return o.ruinWhy }
    if (o.ruinBoilDry && r.boiled >= 1) return if (o.goal == FGoal.boiling) "It boiled dry!" else "It all boiled away!"
    if (o.ruinFrozen && p.state(h) == FState.solid) return "Oops — it froze solid!"
    return null
}

/** How long the pot must keep boiling: longer than it takes to boil dry with the bellows held. */
private fun fBoilDwell(o: FOrder, pace: Double, dwell: Double): Double {
    val p = FHeat(o.mat)
    val net = o.mat.span * 0.2 * pace - ((o.mat.boil ?: 100.0) - 20) * o.leak
    return max(dwell, p.L2 / max(1.0, net) * 1.3)
}

/** What a timed-out order says (each its own). */
private fun fTimeoutLine(o: FOrder): String {
    if (!o.cooling) return "The fire went out!"
    val g = o.goal
    if (g is FGoal.state && g.s == FState.solid) {
        if (o.mat.key == "water") return "Too slow — the snow ran out before it froze!"
        if (o.mat.key == "rock") return "Too slow — the lava's still glowing!"
        return "Too slow — the ${o.mat.name} is still molten!"
    }
    return if (o.start == FState.gas) "Too slow — the steam drifted away!" else "Too slow — the drink got warm!"
}

/** One step of the pot's heat (the same rule the game ticks and the self-check simulate). */
private fun fStep(o: FOrder, heat: Double, flame: Double, cooling: Double, pace: Double, dt: Double): Double {
    val p = FHeat(o.mat)
    val span = o.mat.span
    val t = p.read(heat).t
    var dh = (span * 0.2 * flame - span * 0.28 * cooling) * pace
    dh -= (t - 20) * o.leak                          // heat leaks toward room temperature
    return max(p.hMin, min(p.hMax, heat + dh * dt))
}

/** Melting / boiling points match the reference; every order's window lies where its goal can be
 *  met; holding ONE button the whole time never fills the ring, aiming for the goal and letting go does. */
private fun fgSelfCheck(): String? {
    for ((k, ref) in fReference) {
        val m = fMats[k] ?: return "missing $k"
        if (m.melt != ref.first || m.boil != ref.second) return "$k: melting/boiling point"
        if (m.lo >= m.melt && k != "dryice") return "$k: range starts above melting"
    }
    for (di in 0..18) {
        val d = 1.0 + di * 0.5
        val pace = max(0.6, min(1.0, 0.6 + (d - 1) / 5 * 0.4))
        val lag = max(0.15, min(0.9, 0.15 + (d - 1) / 8 * 0.75))
        val dwell = max(1.4, min(2.6, 1.4 + (d - 1) / 8 * 1.2))
        for (t in 0..5) {
            repeat(12) {
                val o = fOrder(t, d)
                val p = FHeat(o.mat)
                if (o.say.contains("A iron") || o.done.startsWith("A i") || o.done.startsWith("A a")) return "article: ${o.done}"
                if (!fGoalMet(o, fGoalHeat(o))) return "${o.say}: the answer heat misses the goal"
                if (fRuin(o, fGoalHeat(o)) != null) return "${o.say}: the answer heat is spoiled"
                // 0: hold BLOW the whole time · 1: hold COOL · 2: aim for the goal like the bot.
                for (plan in 0..2) {
                    var h = p.h(o.startT, o.start)
                    var flame = 0.0
                    var cool = 0.0
                    var ring = 0.0
                    var won = false
                    val goalH = fGoalHeat(o)
                    for (step in 0 until 30 * 45) {
                        val dt = 1.0 / 30
                        val fire = plan == 0 || (plan == 2 && h < goalH - o.mat.span * 0.02)
                        val snow = plan == 1 || (plan == 2 && h > goalH + o.mat.span * 0.02)
                        flame += ((if (fire) 1.0 else 0.0) - flame) * min(1.0, dt / lag)
                        cool += ((if (snow) 1.0 else 0.0) - cool) * min(1.0, dt / 0.15)
                        h = fStep(o, h, flame, cool, pace, dt)
                        if (fRuin(o, h) != null) break
                        val handsOff = !fire && !snow && flame < 0.8 && cool < 0.8
                        if (o.goal == FGoal.evaporate) {
                            if (fGoalMet(o, h)) ring += dt / 4 * max(0.3, (p.read(h).t - 25) / 60)
                        } else if (o.goal == FGoal.boiling) {
                            if (fGoalMet(o, h) && flame > 0.2) ring += dt / fBoilDwell(o, pace, dwell)
                            else if (!fGoalMet(o, h)) ring = max(0.0, ring - dt / (dwell * 1.5))
                        } else if (fGoalMet(o, h) && handsOff) {
                            ring += dt / dwell
                        } else if (!fGoalMet(o, h)) {
                            ring = max(0.0, ring - dt / (dwell * 1.5))
                        }
                        if (ring >= 1) { won = true; break }
                    }
                    if (plan < 2 && won) return "d$d ${o.say}: holding ${if (plan == 0) "BLOW" else "COOL"} wins"
                    if (plan == 2 && !won) return "d$d ${o.say}: aiming for the goal doesn't win"
                }
            }
        }
    }
    // Predictions: the answer really is the lower (melt) / higher (freeze) melting point.
    for ((a, b) in fPairsEasy + fPairsHard) if (fKitchen.contains(a) != fKitchen.contains(b)) return "pair $a/$b mixes kitchen and metal"
    repeat(300) {
        val q = fPredict(Random.nextDouble(4.6, 10.0))
        when (q.kind) {
            FPredict.Kind.meltFirst -> if (q.mats[q.answer].melt >= q.mats[1 - q.answer].melt) return "melt-first answer"
            FPredict.Kind.freezeFirst -> if (q.mats[q.answer].melt <= q.mats[1 - q.answer].melt) return "freeze-first answer"
            FPredict.Kind.sublime -> if ((q.mats[0].key == "dryice") != (q.answer == 1)) return "sublimation answer"
        }
        if (q.mats.size == 2 && abs(q.mats[0].melt - q.mats[1].melt) < 25) return "pair too close"
        if (q.mats.any { it.key == "water" } && max(q.from, q.to) >= 100) return "water would boil in a prediction"
        if (q.mats.any { fKitchen.contains(it.key) } && max(q.from, q.to) > 100) return "kitchen pot overheated"
    }
    return null
}

// MARK: Model

/** The pot's moment-to-moment physics, written 30 times a second while it moves. Only the drawing
 *  that reads it (the crucible, the thermometer, the ring, the fuel, the bellows) redraws. */
@Stable
private class ForgeLive {
    var heat by mutableDoubleStateOf(-10.0)
    var flame by mutableDoubleStateOf(0.0)          // 0…1 — how hard the fire is burning
    var cooling by mutableDoubleStateOf(0.0)        // 0…1 — the snow bucket
    var hold by mutableDoubleStateOf(0.0)           // 0…1 — the "keep it there" ring
    var evap by mutableDoubleStateOf(0.0)           // 0…1 — sea water dried away
    var fuel by mutableStateOf<Double?>(null)       // seconds left (null = no limit)
    var letGoHint by mutableStateOf(false)          // in the goal but a button is still held
    var predT by mutableDoubleStateOf(0.0)
}

private class ForgeModel : ArcadeModel(GameID.forge.rawValue) {
    enum class Stage { working, done, failed }

    val live = ForgeLive()
    var order by mutableStateOf(fOrder(0, 1.0))
    var heat: Double get() = live.heat; set(v) { live.heat = v }
    var flame: Double get() = live.flame; set(v) { live.flame = if (v < 0.002) 0.0 else v }
    var cooling: Double get() = live.cooling; set(v) { live.cooling = if (v < 0.002) 0.0 else v }
    var hold: Double get() = live.hold; set(v) { live.hold = v }
    var evap: Double get() = live.evap; set(v) { live.evap = v }
    var stage by mutableStateOf(Stage.working)
    var fuel: Double? get() = live.fuel; set(v) { live.fuel = v }
    var line by mutableStateOf<String?>(null)       // the cheer / the lesson
    var roundID by mutableIntStateOf(0)
    var cheers by mutableIntStateOf(0)
    var oops by mutableIntStateOf(0)                // a ruined pot: a puff of soot from the crucible
    var steams by mutableIntStateOf(0)              // snow on a hot pot: a puff of steam
    var sizzleAt = -1e9
        private set
    var letGoHint: Boolean get() = live.letGoHint; set(v) { live.letGoHint = v }
    // Prediction rounds
    var predict by mutableStateOf<FPredict?>(null)
    var picked by mutableStateOf<Int?>(null)
    var predT: Double get() = live.predT; set(v) { live.predT = v }

    var bellows by mutableStateOf(false)            // finger on the bellows
    var snow by mutableStateOf(false)               // finger on the snow bucket
    private var botGoal: Double? = null
    private var timerGen = 0
    private var last = Main.now()
    private val clock = VesRunClock()
    private var lastState: FState? = null
    private var dwell = 1.4
    private var lag = 0.15
    private var pace = 0.6
    private var fuelLit = false               // the fuel burns only once the order has been said
    /** A miss's answer: the pot eases to the goal heat over 1 s (Swift `withAnimation(.easeInOut(1))`). */
    private var heatAnim: Triple<Double, Double, Double>? = null

    val physics: FHeat get() = FHeat(order.mat)

    /** 🔊: say the order again (the fuel keeps waiting if it hasn't started). */
    fun sayAgain() = LibraryVoice.say(predict?.say ?: order.say)
    val reading: FRead get() = physics.read(heat)
    /** How visible the window band on the thermometer is (1 → 0 between d 4 and 7). */
    val bandAlpha: Double get() = ramp(1.0, 0.0, from = 4.0, to = 7.0)
    /** From d≈6 the thermometer shows only neutral round-number ticks. */
    val neutralTicks: Boolean get() = d >= 6
    val showSnow: Boolean get() = order.cooling || d >= 2.5
    val processGoal: Boolean get() = order.goal == FGoal.evaporate

    /** About 75 s a level for a child: ~14 s an experiment at I → 20 s by VI: 5, then 4 from V. */
    override fun perLevel(level: Int): Int = if (level <= 4) 5 else 4

    override fun onBegin() {
        clock.reset()
        newOrder()
        last = Main.now(); stepAcc = 0.0
        timerGen += 1
        val g = timerGen
        fun loop() {
            Main.after(1.0 / 30) {
                if (timerGen != g) return@after
                tick()
                if (timerGen == g) loop()
            }
        }
        loop()
    }

    private fun newOrder() {
        roundID += 1
        flame = 0.0; cooling = 0.0; hold = 0.0; evap = 0.0; line = null; letGoHint = false
        stage = Stage.working
        botGoal = null
        heatAnim = null
        picked = null
        bellows = false; snow = false
        val t = tier(listOf(1.0, 2.3, 3.8, 4.6, 5.3, 6.5))
        if (t == 3 || (t == 5 && LudusDice.coin())) {
            val q = fPredict(d)
            predict = q
            predT = q.from
            fuel = null
            LibraryVoice.say(q.say)
            return
        }
        predict = null
        var o = fOrder(t, d)
        if (o.say == order.say) o = fOrder(t, d)
        order = o
        heat = FHeat(o.mat).h(o.startT, o.start)
        lastState = o.start
        dwell = ramp(1.4, 2.6, to = 9.0)
        lag = ramp(0.15, 0.9, to = 9.0)
        pace = ramp(0.6, 1.0, to = 6.0)
        fuel = if (d < 3) null else paced(ramp(45.0, 13.0, from = 3.0, to = 9.5))   // relaxed timing: more fuel
        fuelLit = false
        val id = roundID
        LibraryVoice.say(o.say) { if (roundID == id) fuelLit = true }
    }

    private fun tick() {
        val now = Main.now()
        val dt = min(0.1, now - last)
        last = now
        if (phase != Phase.playing) {
            if (phase == Phase.over) timerGen += 1
            return
        }
        val q = predict
        if (q != null) {
            // The two pots heat (or cool) together once a guess is in.
            if (picked != null) {
                val step = (q.to - q.from) / 3.4 * dt
                predT = if (q.to > q.from) min(q.to, predT + step) else max(q.to, predT + step)
            }
            return
        }
        // Fixed 1/60 s steps (the clock's own frame time wobbles), so the pot follows the same curve
        // on every device: the thermometer reads the same at the same moment on both platforms.
        stepAcc += dt
        while (stepAcc >= STEP_DT) {
            stepAcc -= STEP_DT
            step(STEP_DT, now)
        }
    }

    private var stepAcc = 0.0

    private fun step(dt: Double, now: Double) {
        // The bot holds the buttons the way a finger would.
        val g = botGoal
        if (g != null && stage == Stage.working) {
            val band = physics.mat.span * 0.02
            bellows = heat < g - band
            snow = heat > g + band
        }
        // The fire and the snow follow the buttons with some lag (momentum).
        flame += ((if (bellows && stage == Stage.working) 1.0 else 0.0) - flame) * min(1.0, dt / max(0.05, lag))
        cooling += ((if (snow && stage == Stage.working) 1.0 else 0.0) - cooling) * min(1.0, dt / 0.15)
        heatAnim?.let { (from, to, start) ->
            val u = min(1.0, (now - start) / 1.0)
            heat = from + (to - from) * SwiftEaseInOut.transform(u.toFloat())
            if (u >= 1) heatAnim = null
        }
        if (stage != Stage.working) return
        // Snow held on a hot pot keeps hissing (and steaming) while it's held.
        if (snow && reading.t > 60 && now - sizzleAt > 0.7) snowHits()
        heat = fStep(order, heat, flame, cooling, pace, dt)
        val f = fuel
        if (fuelLit && f != null) {
            fuel = max(0.0, f - dt)
            if (fuel == 0.0) { fail(fTimeoutLine(order)); return }
        }
        // State bookkeeping.
        val s = physics.state(heat)
        if (s != null && s != lastState) {
            lastState = s
            Sfx.play(if (s == FState.gas) SfxKind.whoosh else (if (s == FState.solid) SfxKind.thud else SfxKind.pop))
            Haptics.tap(0.6)
        }
        fRuin(order, heat)?.let { why -> fail(why); return }
        val met = fGoalMet(order, heat)
        val handsOff = !bellows && !snow && flame < 0.8 && cooling < 0.8
        if (order.goal == FGoal.evaporate) {
            if (met) evap = min(1.0, evap + dt / 4 * max(0.3, (reading.t - 25) / 60))
            hold = evap
            if (evap >= 1) succeed()
            return
        }
        if (order.goal == FGoal.boiling) {
            // Boiling needs the fire: the ring fills while it bubbles with the fire lit.
            if (met && flame > 0.2) {
                hold = min(1.0, hold + dt / fBoilDwell(order, pace, dwell))
                if (hold >= 1) succeed()
            } else if (!met) {
                hold = max(0.0, hold - dt / (dwell * 1.5))
            }
            letGoHint = false
            return
        }
        if (met && (handsOff || processGoal)) {
            hold = min(1.0, hold + dt / dwell)
            if (hold >= 1) succeed()
        } else if (!met) {
            hold = max(0.0, hold - dt / (dwell * 1.5))
        }
        letGoHint = met && !handsOff && !processGoal && d < 4
    }

    private fun succeed() {
        stage = Stage.done
        // LUDUS_PACE: the thermometer's reading as the pot stops (captures check both platforms match).
        if (com.timpsonlyceum.ludus.core.LudusDebug.isDebug && com.timpsonlyceum.ludus.core.LudusDebug.has("LUDUS_PACE"))
            com.timpsonlyceum.ludus.core.LudusDebug.log("[Forge] ${if (stage == Stage.done) "done" else "fail"} ${reading.t.rounded().toInt()}°C")
        bellows = false; snow = false; letGoHint = false
        line = order.done
        cheers += 1
        Sfx.play(SfxKind.sparkle)
        hit()
        clock.after(1.0) { line = order.mat.fact }
        clock.after(2.8) { next() }
    }

    private fun fail(why: String) {
        stage = Stage.failed
        // LUDUS_PACE: the thermometer's reading as the pot stops (captures check both platforms match).
        if (com.timpsonlyceum.ludus.core.LudusDebug.isDebug && com.timpsonlyceum.ludus.core.LudusDebug.has("LUDUS_PACE"))
            com.timpsonlyceum.ludus.core.LudusDebug.log("[Forge] ${if (stage == Stage.done) "done" else "fail"} ${reading.t.rounded().toInt()}°C")
        bellows = false; snow = false; letGoHint = false
        line = why
        oops += 1
        val lastHeart = miss(delay = 3.8)
        // Show the answer: bring the pot to the asked-for state, and say the fact.
        clock.after(1.1) {
            heatAnim = Triple(heat, fGoalHeat(order), Main.now())
            line = order.mat.fact
        }
        if (!lastHeart) clock.after(3.8) { next() }
    }

    /** A prediction: tap a pot (or LIQUID / GAS); then watch. */
    fun pick(i: Int) {
        val q = predict
        if (phase != Phase.playing || q == null || picked != null) return
        picked = i
        Sfx.play(SfxKind.tick)
        val right = i == q.answer
        if (right) {
            cheers += 1
            line = "Watch…"
            hit()
        } else {
            oops += 1
            line = "Watch…"
            miss(delay = 4.6)
        }
        clock.after(3.5) {
            line = q.fact
            if (right) Sfx.play(SfxKind.sparkle)
        }
        clock.after(if (right) 6.2 else 6.6) { next() }
    }

    private fun next() {
        if (phase != Phase.playing) return
        newOrder()
    }

    fun press(which: String, down: Boolean) {
        if (phase != Phase.playing || stage != Stage.working || predict != null) { bellows = false; snow = false; return }
        if (down) fuelLit = true
        if (which == "fire") {
            if (down && !bellows) Sfx.play(SfxKind.whoosh, 0.5f)
            bellows = down
        } else {
            if (down && !snow) {
                if (reading.t > 60) snowHits() else Sfx.play(SfxKind.splash, 0.3f)
            }
            snow = down
        }
    }

    /** Snow meets hot metal: a sizzle and a puff of steam. */
    private fun snowHits() {
        sizzleAt = Main.now()
        Sfx.play(SfxKind.sizzle, 0.8f)
        steams += 1
    }

    override fun botAct(correct: Boolean) {
        val q = predict
        if (q != null) {
            if (picked == null) pick(if (correct) q.answer else 1 - q.answer)
            return
        }
        if (stage != Stage.working || botGoal != null) return
        if (correct) botGoal = fGoalHeat(order)
        else {
            // A wrong plan: hold the one button all the way.
            botGoal = if (order.cooling) physics.hMin else physics.hMax
            fuel = min(fuel ?: 4.0, 4.0)
        }
    }
}

// MARK: Views

@Composable
fun ForgeView(onClose: () -> Unit) {
    val model = remember { ForgeModel() }
    ArcadeShell(
        model,
        GameID.forge.spec ?: GameSpec("Vulcan's Forge", "", "", GameID.forge),
        accent = Lu.tangerine,
        onClose = onClose,
        backdrop = { ForgeCave(paused = model.phase != ArcadeModel.Phase.playing) },
    ) {
        ForgePlay(model)
    }
    LaunchedEffect(Unit) {
        if (LudusDebug.has("LUDUS_SELFCHECK")) Thread {
            val bad = LudusDice.quietly { fgSelfCheck() }
            LudusDebug.log("SELFCHECK forge: ${bad ?: "OK"}")
        }.start()
    }
}

private data class FCard(val id: Int, val order: FOrder, val predict: FPredict?)

@Composable
private fun ForgePlay(model: ForgeModel) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = maxHeight.value
        val bottomPad = max(8f, h * 0.01f).dp
        Column(
            Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HUDSpace(50f)
            OrderCard(model)
            val q = model.predict
            if (q != null) {
                PredictStage(model, q, Modifier.weight(1f).fillMaxWidth())
                LineView(model)
                PredictControls(model, q, Modifier.padding(bottom = bottomPad))
            } else {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    val o = model.order
                    ForgeThermometer(
                        lo = o.mat.lo, hi = o.mat.hi, t = { model.reading.t },
                        marks = marks(model, o), band = if (o.goal == FGoal.boiling) 97.0 to 103.0 else o.lo to o.hi,
                        bandAlpha = if (model.stage == ForgeModel.Stage.failed) 1.0 else model.bandAlpha,
                        modifier = Modifier.width(78.dp).fillMaxHeight(),
                    )
                    BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                        val pw = maxWidth.value
                        val ph = maxHeight.value
                        Crucible(model)
                        VesBurst(model.cheers, listOf("✨", "⭐️", "🔥", "💛"), Modifier.fillMaxSize(), radius = 120f, size = 28f)
                        // A ruined pot coughs soot; snow on a hot one steams (from the pot's mouth).
                        val mouth = Offset(pw / 2, ph * 0.33f)
                        if (model.oops > 0 && model.stage == ForgeModel.Stage.failed) key("soot${model.oops}") {
                            FeelDust(Modifier.position(mouth), colorHex(0x3a3330).opacity(0.9f), count = 10, spread = 70f, rise = 90f, blob = 40f, seed = model.oops)
                        }
                        if (model.steams > 0) key("steam${model.steams}") {
                            FeelDust(Modifier.position(mouth), Color.White.opacity(0.75f), count = 7, spread = 50f, rise = 80f, blob = 32f, seed = model.steams + 99)
                        }
                    }
                }
                LineView(model)
                Controls(model, Modifier.padding(bottom = bottomPad))
            }
        }
    }
}

/** Thermometer ticks: the material's melting / boiling marks (until d≈6), then only neutral round
 *  numbers so the scale never prints the answer. */
private fun marks(model: ForgeModel, o: FOrder): List<Double> {
    val m = o.mat
    val v = ArrayList<Double>()
    if (!model.neutralTicks) {
        v.add(m.melt)
        m.boil?.let { v.add(it) }
    }
    val step = if (m.span > 1000) 500.0 else if (m.span > 300) 100.0 else if (m.span > 100) 50.0 else 20.0
    var x = (m.lo / step).roundedUp() * step
    while (x <= m.hi) {
        if (v.all { abs(it - x) > m.span * 0.11 }) v.add(x)
        x += step
    }
    return v
}

@Composable
private fun OrderCard(model: ForgeModel) {
    AnimatedContent(
        targetState = FCard(model.roundID, model.order, model.predict),
        contentKey = { it.id },
        transitionSpec = {
            LudusMotion.enter(fadeIn(easeOut(0.3)) + scaleIn(easeOut(0.3), 0.9f)) togetherWith
                LudusMotion.exit(fadeOut(easeOut(0.3)) + scaleOut(easeOut(0.3), 0.9f)) using androidx.compose.animation.SizeTransform(clip = false)
        },
        label = "order",
    ) { card ->
        val o = card.order
        val q = card.predict
        Row(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    val r = CornerRadius(18.dp.toPx())
                    drawRoundRect(colorHex(0x1c0d0a).opacity(0.82f), cornerRadius = r)
                    drawRoundRect(colorHex(0x9c5a2a), cornerRadius = r, style = Stroke(2.dp.toPx()))
                }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val icon = if (q == null) o.icon else (if (q.kind == FPredict.Kind.sublime) "❓" else (if (q.kind == FPredict.Kind.freezeFirst) "🧊" else "🫕"))
            Box(
                Modifier.size(58.dp).drawBehind {
                    drawCircle(colorHex(0x2a1410))
                    val hold = if (q == null) model.live.hold.toFloat() else 0f
                    if (hold > 0f) {
                        val sw = 5.dp.toPx()
                        drawArc(colorHex(Lu.gold), -90f, 360f * hold, false, style = Stroke(sw, cap = StrokeCap.Round))
                    }
                },
                contentAlignment = Alignment.Center,
            ) { LuText(icon, sysFont(36f)) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                LuText(if (q == null) o.title else "PREDICT!", luFont(13f, Heavy).tracking(1.5f), colorHex(Lu.gold))
                LuText(q?.say ?: o.say, luSerif(if (q == null) 21f else 18f, FontWeight.Black), colorHex(0xfff1d6),
                    maxLines = 3, minimumScaleFactor = 0.7f)
            }
            Spacer(Modifier.width(0.dp))   // iOS's Spacer(minLength: 0): one more spaced gap
            LibrarySpeakerButton(size = 38f) { model.sayAgain() }
            FuelGauge(model, o)
        }
    }
}

@Composable
private fun FuelGauge(model: ForgeModel, o: FOrder) {
    val f = model.live.fuel ?: return
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        LuText(if (o.cooling) "⏳" else "🪵", sysFont(22f))
        LuText("${f.roundedUp().toInt()}", luFont(16f).mono(), colorHex(if (f < 5) Lu.coral else 0xfff1d6))
    }
}

@Composable
private fun LineView(model: ForgeModel) {
    val text = model.line ?: (if (model.live.letGoHint) "Now let go — let it sit! ✋" else null)
    Box(Modifier.fillMaxWidth().height(60.dp), contentAlignment = Alignment.Center) {
        AnimatedContent(
            targetState = text,
            transitionSpec = {
                LudusMotion.enter(fadeIn(swiftSpring(0.3, 0.7)) + scaleIn(swiftSpring(0.3, 0.7), 0.8f)) togetherWith
                    LudusMotion.exit(fadeOut(swiftSpring(0.3, 0.7)) + scaleOut(swiftSpring(0.3, 0.7), 0.8f)) using androidx.compose.animation.SizeTransform(clip = false)
            },
            contentAlignment = Alignment.Center,
            label = "line",
        ) { l ->
            if (l != null) {
                val c = if (model.stage == ForgeModel.Stage.failed) 0xffd27a else (if (model.line == null) 0xfff1d6 else Lu.mint)
                Box(
                    Modifier
                        .drawBehind { drawRoundRect(Color.Black.opacity(0.55f), cornerRadius = CornerRadius(size.height / 2)) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    LuText(l, luFont(17f, Heavy), colorHex(c), maxLines = 3, minimumScaleFactor = 0.75f, align = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun Controls(model: ForgeModel, modifier: Modifier) {
    Row(modifier.fillMaxWidth().height(112.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        HoldButton("BLOW", "the bellows", 0xd8622a, model.bellows, Modifier.weight(1f).testTag("forge.blow"),
            onPress = { model.press("fire", it) }) { BellowsArt { model.live.flame } }
        AnimatedVisibility(model.showSnow, Modifier.weight(1f),
            enter = LudusMotion.enter(fadeIn(swiftSpring(0.35, 0.7)) + scaleIn(swiftSpring(0.35, 0.7))),
            exit = LudusMotion.exit(fadeOut(swiftSpring(0.35, 0.7)) + scaleOut(swiftSpring(0.35, 0.7)))) {
            HoldButton("COOL", "snow bucket", 0x4f8fc9, model.snow, Modifier.testTag("forge.cool"),
                onPress = { model.press("snow", it) }) { LuText("❄️", sysFont(40f)) }
        }
    }
}

/** Prediction answers: tap a pot (the pots themselves are buttons too), or LIQUID / GAS. */
@Composable
private fun PredictControls(model: ForgeModel, q: FPredict, modifier: Modifier) {
    val opts: List<Pair<String, String>> = if (q.kind == FPredict.Kind.sublime) listOf("💧" to "LIQUID", "💨" to "GAS")
    else q.labels.map { "👆" to it.uppercase() }
    Row(modifier.fillMaxWidth().height(100.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        opts.forEachIndexed { i, o ->
            val reveal = model.picked != null
            val isAnswer = i == q.answer
            val verdict = if (reveal && isAnswer) AnswerVerdict.right else (if (reveal && model.picked == i) AnswerVerdict.wrong else null)
            val strokeHex = if (reveal && isAnswer) Lu.mint else (if (reveal && model.picked == i) Lu.coral else 0xffffff)
            val sw = if (reveal && (isAnswer || model.picked == i)) 4f else 2f
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .graphicsLayer { alpha = if (model.picked != null) 0.5f else 1f }   // SwiftUI `.disabled` fade
                    .drawBehind {
                        val r = CornerRadius(22.dp.toPx())
                        drawRoundRect(Brush.verticalGradient(listOf(luShade(0x8a5a2e, 10), luShade(0x8a5a2e, -50))), cornerRadius = r)
                        drawRoundRect(colorHex(strokeHex).opacity(if (reveal) 1f else 0.35f), cornerRadius = r,
                            style = answerStroke(if (reveal && !isAnswer && model.picked == i) AnswerVerdict.wrong else null, sw * density))
                    }
                    .answerMark(verdict, 28.dp)
                    .tap(capWords(o.second), enabled = model.picked == null) { model.pick(i) }
                    .testTag("forge.answer.$i"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            ) {
                LuText(o.first, sysFont(34f))
                LuText(o.second, luSerif(20f, FontWeight.Black), Color.White, maxLines = 1, minimumScaleFactor = 0.7f)
            }
        }
    }
}

/** A prediction: one shared fire under two small pots (or one pot of dry ice), a shared thermometer
 *  sweeping from `from` to `to` once a guess is in. */
@Composable
private fun PredictStage(model: ForgeModel, q: FPredict, modifier: Modifier) {
    val time = rememberGameTime(model.phase)
    val lo = min(q.from, q.to)
    val hi = max(q.from, q.to)
    val reveal by remember(q) { derivedStateOf { model.picked != null && model.live.predT == q.to } }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ForgeThermometer(lo, hi, { model.live.predT }, neutral(lo, hi), null, 0.0, Modifier.width(78.dp).fillMaxHeight())
        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
            val w = maxWidth.value
            val h = maxHeight.value
            val n = q.mats.size
            val potW = min(w / n * 0.82f, 170f)
            val heating = q.kind != FPredict.Kind.freezeFirst
            PtCanvas(Modifier.fillMaxSize()) {
                val power = if (model.picked == null) 0.25 else (if (heating) 0.9 else 0.05)
                drawFlames(power, time.value, Rect(w / 2 - w * 0.45f, h * 0.78f - 45f, w / 2 + w * 0.45f, h * 0.78f + 45f))
            }
            for (i in 0 until n) {
                val m = q.mats[i]
                val x = if (n == 1) w / 2 else w * (if (i == 0) 0.27f else 0.73f)
                val sublime = q.kind == FPredict.Kind.sublime && m.key == "dryice"
                val verdict = if (reveal && q.kind != FPredict.Kind.sublime)
                    (if (i == q.answer) AnswerVerdict.right else (if (model.picked == i) AnswerVerdict.wrong else null)) else null
                val label = if (q.kind == FPredict.Kind.sublime) m.name else capWords(q.labels[i])
                var mod = Modifier.position(x, h * 0.5f).size(potW.dp, (potW * 0.95f).dp).answerMark(verdict, 30.dp, inset = (-4).dp)
                mod = if (q.kind != FPredict.Kind.sublime) mod.tap(label) { model.pick(i) }.testTag("forge.pot.$i")
                else mod.semantics { contentDescription = label }
                Box(mod) {
                    PtCanvas(Modifier.fillMaxSize()) { sz ->
                        val width = abs(q.to - q.from) * 0.06
                        val melted = max(0.0, min(1.0, (model.live.predT - m.melt) / max(1.0, width)))
                        drawMiniPot(m, melted, sublime, time.value, reveal && q.kind != FPredict.Kind.sublime && i == q.answer, sz)
                    }
                }
                if (q.kind != FPredict.Kind.sublime) {
                    Box(
                        Modifier.position(x, h * 0.5f + potW * 0.6f)
                            .drawBehind { drawRoundRect(Color.Black.opacity(0.5f), cornerRadius = CornerRadius(size.height / 2)) }
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                    ) { LuText(capWords(q.labels[i]), luFont(16f, Heavy), colorHex(0xfff1d6)) }
                }
            }
            VesBurst(model.cheers, listOf("✨", "⭐️", "🔥", "💛"), Modifier.position(w / 2, h / 2), radius = 120f, size = 28f)
        }
    }
}

private fun neutral(lo: Double, hi: Double): List<Double> {
    val span = hi - lo
    val step = if (span > 1000) 500.0 else if (span > 300) 100.0 else if (span > 100) 50.0 else 20.0
    val v = ArrayList<Double>()
    var x = (lo / step).roundedUp() * step
    while (x <= hi) { v.add(x); x += step }
    return v
}

/** A small crucible for predictions: a solid lump that shrinks into a pool as it melts (or, for dry
 *  ice, into curling fog with no puddle at all). */
private fun DrawScope.drawMiniPot(mat: FMat, melted: Double, sublime: Boolean, time: Double, ring: Boolean, sz: Size) {
    val w = sz.width
    val h = sz.height
    val rimY = h * 0.42f
    ovalAt(colorHex(0x2a120a), w / 2, rimY, w - 6, h * 0.2f)
    if (!sublime && melted > 0.02) {
        val lw = (w - 14) * (0.5f + 0.5f * melted.toFloat())
        val lh = h * 0.16f * (0.5f + 0.5f * melted.toFloat())
        if (mat.glows) glowOval(w / 2, rimY + 2, lw, lh, 10f, Color(0xFFFFA500).opacity(0.7f))
        ovalAt(Brush.verticalGradient(listOf(luShade(mat.liquidHex, 45), colorHex(mat.liquidHex)), rimY + 2 - lh / 2, rimY + 2 + lh / 2),
            w / 2, rimY + 2, lw, lh)
    }
    if (melted < 0.99) {
        val lw = w * 0.5f
        val lh = h * 0.45f
        val bottom = rimY + 8
        val s = (0.2f + 0.8f * (1 - melted)).toFloat()
        scale(s, s, pivot = Offset(w / 2, bottom)) { drawSolidLump(mat, 0.0, Rect(w / 2 - lw / 2, bottom - lh, w / 2 + lw / 2, bottom)) }
    }
    if (sublime && melted > 0.02) {
        for (i in 0 until 6) {
            val k = ((time * 0.45 + i / 6.0) % 1.0).toFloat()
            val d = 24 + 40 * k
            drawCircle(Color.White.opacity(0.7f * (1 - k) * min(1f, melted.toFloat() * 2)), d / 2,
                Offset(w / 2 + sin(time + i * 2).toFloat() * 20, rimY - k * h * 0.4f))
        }
    }
    val potRect = Rect(0f, rimY, w, rimY + h * 0.5f)
    val pot = potPath(potRect, h * 0.1f)
    drawPath(pot, Brush.verticalGradient(listOf(colorHex(0xb8643a), colorHex(0x7a3a1c), colorHex(0x4e220e)), potRect.top, potRect.bottom))
    drawPath(pot, colorHex(0x3a1808), style = Stroke(2f))
    ovalAt(colorHex(if (ring) Lu.mint else 0xd27848), w / 2, rimY, w + 4, h * 0.21f, Stroke(if (ring) 7f else 5f))
}

/** A big press-and-hold button. */
@Composable
private fun HoldButton(label: String, sub: String, tint: Int, active: Boolean, modifier: Modifier,
                       onPress: (Boolean) -> Unit, art: @Composable () -> Unit) {
    var down by remember { mutableStateOf(false) }
    val press by rememberUpdatedState(onPress)
    val sc by animateFloatAsState(if (down) 0.95f else 1f, easeOut(0.1), label = "hold")
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .fillMaxHeight()
            .graphicsLayer { scaleX = sc; scaleY = sc }
            .dropShadow(shape, colorHex(tint).opacity(if (active) 0.8f else 0f), 16.dp)
            .drawBehind {
                val r = CornerRadius(22.dp.toPx())
                drawRoundRect(Brush.verticalGradient(listOf(luShade(tint, if (active) 30 else 10), luShade(tint, if (active) -10 else -50))), cornerRadius = r)
                drawRoundRect(Color.White.opacity(if (active) 0.9f else 0.35f), cornerRadius = r, style = Stroke((if (active) 3 else 2).dp.toPx()))
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val first = awaitFirstDown(requireUnconsumed = false)
                    if (!down) { down = true; Haptics.tap(0.5); press(true) }
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull { it.id == first.id } ?: break
                        if (!c.pressed) break
                    }
                    down = false
                    press(false)
                }
            }
            .semantics { contentDescription = "${capWords(label)} $sub" }
            .padding(horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.size(64.dp, 52.dp), contentAlignment = Alignment.Center) { art() }
        LuText(label, luSerif(22f, FontWeight.Black), Color.White, maxLines = 1, minimumScaleFactor = 0.7f)
        LuText(sub, luFont(13f, FontWeight.Bold), Color.White.opacity(0.85f), maxLines = 1, minimumScaleFactor = 0.8f)
    }
}

/** A leather bellows that squeezes as the fire is blown (reads the live flame in its draw). */
@Composable
private fun BellowsArt(squeeze: () -> Double) {
    PtCanvas(Modifier.size(64.dp, 52.dp)) { sz ->
        val s = squeeze().toFloat()
        val cx = sz.width / 2
        val cy = sz.height / 2
        drawRoundRect(colorHex(0x9a9aa2), Offset(cx + 26 - 13, cy - 4), Size(26f, 8f), CornerRadius(4f))
        val eh = 46 - s * 18
        ovalAt(colorHex(0x8a4a22), cx, cy, 46f, eh)
        ovalAt(colorHex(0x4a220e), cx, cy, 46f, eh, Stroke(2f))
        val dy = 23 - s * 9
        drawRoundRect(colorHex(0xc58b4e), Offset(cx - 25, cy - dy - 3.5f), Size(50f, 7f), CornerRadius(3.5f))
        drawRoundRect(colorHex(0xc58b4e), Offset(cx - 25, cy + dy - 3.5f), Size(50f, 7f), CornerRadius(3.5f))
    }
}

/** The thermometer: range ticks, the window band, the reading (`t` read in the draw). */
@Composable
private fun ForgeThermometer(lo: Double, hi: Double, t: () -> Double, marks: List<Double>, band: Pair<Double, Double>?,
                             bandAlpha: Double, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    val markStyle = luFont(13f, Heavy).copy(color = Color.White.opacity(0.85f))
    val readStyle = luFont(15f).mono().copy(color = colorHex(0xfff1d6))
    PtCanvas(modifier) { sz ->
        val hgt = sz.height
        val span = hi - lo
        val top = 14f
        val bottom = 40f
        val tubeH = max(40f, hgt - top - bottom)
        fun y(v: Double): Float = top + tubeH * (1 - (min(hi, max(lo, v)) - lo) / span).toFloat()
        if (band != null) {
            val bh = max(3f, y(band.first) - y(band.second))
            val cy = (y(band.first) + y(band.second)) / 2
            drawRect(colorHex(0x7be07f).opacity((0.45 * bandAlpha).toFloat()), Offset(22 - 17f, cy - bh / 2), Size(34f, bh))
        }
        drawRoundRect(Color.White.opacity(0.9f), Offset(22 - 9f, top + tubeH / 2 - (tubeH + 10) / 2), Size(18f, tubeH + 10), CornerRadius(9f))
        val tv = t()
        val mh = max(6f, y(lo) - y(max(lo, tv)) + 6)
        val mcy = (y(max(lo, tv)) + y(lo)) / 2 + 2
        drawRoundRect(colorHex(0xd8352a), Offset(22 - 4.5f, mcy - mh / 2), Size(9f, mh), CornerRadius(4.5f))
        drawCircle(colorHex(0xd8352a), 14f, Offset(22f, top + tubeH + 14))
        for (v in marks) {
            val s = if (v == v.rounded()) "${v.toInt()}°" else String.format(Locale.US, "%.1f°", v)
            val ts = measureTextPt(measurer, s, markStyle)
            val left = 52 - (10 + ts.width) / 2
            val yy = y(v)
            drawRect(Color.White.opacity(0.8f), Offset(left, yy - 1), Size(8f, 2f))
            drawTextPt(measurer, s, markStyle, Offset(left + 10, yy), anchor = Offset(0f, 0.5f))
        }
        // SwiftUI's Text("\(Int)°C") groups thousands ("1,171°C"): the same here.
        val rs = String.format(java.util.Locale.US, "%,d°C", tv.rounded().toInt())
        val rsz = measureTextPt(measurer, rs, readStyle)
        val k = if (rsz.width > 74) max(0.75f, 74 / rsz.width) else 1f
        scale(k, k, pivot = Offset(37f, hgt - 6)) { drawTextPt(measurer, rs, readStyle, Offset(37f, hgt - 6)) }
    }
}

/** The crucible on its fire, with the material inside in whatever state it's in. */
@Composable
private fun Crucible(model: ForgeModel) {
    val time = rememberGameTime(model.phase)
    val measurer = rememberTextMeasurer()
    PtCanvas(Modifier.fillMaxSize()) { sz ->
        val tm = time.value
        val w = sz.width
        val h = sz.height
        val potW = min(w * 0.84f, 250f)
        val potH = potW * 0.6f
        val rimY = h * 0.36f
        val potBottom = rimY + potH
        val m = model.order.mat
        val live = model.live
        val r = FHeat(m).read(live.heat)
        val flame = live.flame
        val evap = live.evap
        val heatGlow = if (m.glows) max(0.0, min(1.0, (r.t - m.lo - m.span * 0.35) / (m.span * 0.4))) else 0.0
        val liquid = (r.melted * (1 - r.boiled) * (1 - 0.8 * evap)).toFloat()
        val liquidColor = blend(m.liquidHex, 0xff7a1a, heatGlow * 0.5)
        val flameH = (46 + 110 * flame).toFloat()
        drawFlames(flame, tm, Rect(w / 2 - potW * 0.475f, potBottom + 40 - flameH, w / 2 + potW * 0.475f, potBottom + 40))
        // coals
        val cw = potW / 7.4f
        val total = 7 * cw + 6 * 3
        for (i in 0 until 7) ovalAt(colorHex(if (i % 2 == 0) 0x5a4c46 else 0x463a35), w / 2 - total / 2 + cw / 2 + i * (cw + 3), potBottom + 46, cw, 24f)
        ovalAt(colorHex(0x2a120a), w / 2, rimY, potW - 6, 52f)
        // salt left behind as the sea water dries
        if (evap > 0.15) {
            for (i in 0 until 9) {
                val c = Offset(w / 2 + ((i * 37) % 120 - 60), rimY + ((i * 13) % 14) - 4)
                rotate(45f, c) { drawRect(Color.White.opacity(min(1.0, evap * 1.4).toFloat()), Offset(c.x - 3.5f, c.y - 3.5f), Size(7f, 7f)) }
            }
        }
        if (liquid > 0.01f) {
            val lw = (potW - 16) * (0.6f + 0.4f * liquid)
            val lh = 42 * (0.6f + 0.4f * liquid)
            val cy = rimY + 2 + (1 - liquid) * 8
            if (heatGlow > 0.2) glowOval(w / 2, cy, lw, lh, 14f, Color(0xFFFFA500).opacity(heatGlow.toFloat()))
            ovalAt(Brush.verticalGradient(listOf(luShade(m.liquidHex, 45), liquidColor), cy - lh / 2, cy + lh / 2), w / 2, cy, lw, lh)
            ovalAt(Color.White.opacity(0.35f), w / 2, cy, lw - 12, lh - 12, Stroke(2f))
            // bubbles
            val boils = m.boil?.let { r.t > it - 25 } ?: (heatGlow > 0.6)
            if (boils) {
                val ds = (0 until 5).map { i -> 6f + ((tm * 7).toInt() + i * 2) % 4 * 3f }
                var x = w / 2 - (ds.sum() + 4 * 12) / 2
                for (d in ds) {
                    drawCircle(Color.White.opacity(0.7f), d / 2 - 1, Offset(x + d / 2, cy - 6), style = Stroke(2f))
                    x += d + 12
                }
            }
        }
        if (r.melted < 0.99) {
            val lw = potW * 0.5f
            val lh = potH * 0.8f
            val bottom = rimY + 14
            val s = (0.25 + 0.75 * (1 - r.melted)).toFloat()
            scale(s, s, pivot = Offset(w / 2, bottom)) { drawSolidLump(m, heatGlow, Rect(w / 2 - lw / 2, bottom - lh, w / 2 + lw / 2, bottom)) }
        }
        val cooling = live.cooling
        if (cooling > 0.05) {
            val x0 = w / 2 - potW / 2
            for (i in 0 until 26) {
                val x = ((i * 53) % 100) / 100f * potW
                val y = ((tm * 160 + i * 29) % rimY).toFloat()
                drawOval(Color.White.opacity((0.95 * cooling).toFloat()), Offset(x0 + x, y), Size(7f, 7f))
            }
        }
        // the pot
        val potRect = Rect(w / 2 - potW / 2, rimY, w / 2 + potW / 2, rimY + potH)
        if (flame > 0.01) glowOval(w / 2, rimY + potH / 2 + 10, potW, potH, 18f, Color(0xFFFFA500).opacity((0.35 * flame).toFloat()))
        val pot = potPath(potRect, 27f)
        drawPath(pot, Brush.verticalGradient(listOf(colorHex(0xb8643a), colorHex(0x7a3a1c), colorHex(0x4e220e)), potRect.top, potRect.bottom))
        drawPath(pot, colorHex(0x3a1808), style = Stroke(2f))
        val pcy = rimY + potH / 2
        drawRect(colorHex(0xe0a83e).opacity(0.75f), Offset(w / 2 - potW * 0.43f, pcy - potH * 0.22f - 2.5f), Size(potW * 0.86f, 5f))
        drawRect(colorHex(0xe0a83e).opacity(0.5f), Offset(w / 2 - potW * 0.4f, pcy - potH * 0.12f - 1f), Size(potW * 0.8f, 2f))
        ovalAt(colorHex(0xd27848), w / 2, rimY, potW + 4, 54f, Stroke(7f))
        val mood = when {
            model.stage == ForgeModel.Stage.done -> SalMood.cheer
            model.stage == ForgeModel.Stage.failed -> SalMood.worried
            flame > 0.6 -> SalMood.hot
            else -> SalMood.idle
        }
        translate(min(w - 50, w / 2 + potW * 0.42f) - 48, potBottom + 92 - 32) { drawSalamander(mood, tm, measurer) }
        // steam (or the gentle vapour of evaporation)
        if (m.boil != null) {
            val o = model.order
            val steam = maxOf(r.boiled, if (r.t > 70) (r.t - 70) / 60 else 0.0,
                if (o.start == FState.gas && r.boiled > 0) 1.0 else 0.0, if (o.goal == FGoal.evaporate && r.t > 40) 0.35 else 0.0)
            if (steam > 0) for (i in 0 until 7) {
                val k = ((tm * 0.5 + i / 7.0) % 1.0).toFloat()
                val d = 30 + 60 * k
                drawCircle(Color.White.opacity(0.65f * (1 - k) * min(1.0, steam).toFloat()), d / 2,
                    Offset(w / 2 + sin(tm * 1.3 + i * 2).toFloat() * 34, rimY - 14 - k * rimY * 0.95f))
            }
        }
    }
}

private fun blend(a: Int, b: Int, t: Double): Color {
    fun c(x: Int, s: Int): Double = ((x shr s) and 0xff) / 255.0
    val k = max(0.0, min(1.0, t))
    return Color((c(a, 16) * (1 - k) + c(b, 16) * k).toFloat(), (c(a, 8) * (1 - k) + c(b, 8) * k).toFloat(),
        (c(a, 0) * (1 - k) + c(b, 0) * k).toFloat())
}

// MARK: Drawing helpers (points)

/** An ellipse centred at (cx, cy). */
private fun DrawScope.ovalAt(c: Color, cx: Float, cy: Float, w: Float, h: Float, stroke: Stroke? = null) {
    if (stroke != null) drawOval(c, Offset(cx - w / 2, cy - h / 2), Size(w, h), style = stroke)
    else drawOval(c, Offset(cx - w / 2, cy - h / 2), Size(w, h))
}

private fun DrawScope.ovalAt(b: Brush, cx: Float, cy: Float, w: Float, h: Float) =
    drawOval(b, Offset(cx - w / 2, cy - h / 2), Size(w, h))

/** A soft glow around an ellipse (SwiftUI `.shadow(color:radius:)` on a static shape). */
private fun DrawScope.glowOval(cx: Float, cy: Float, w: Float, h: Float, r: Float, c: Color) {
    if (c.alpha <= 0.005f || w <= 0 || h <= 0) return
    val rx = w / 2 + r * 1.6f
    scale(1f, (h / 2 + r * 1.6f) / rx, pivot = Offset(cx, cy)) {
        val inner = (w / 2 - r * 0.5f).coerceAtLeast(0f) / rx
        drawCircle(Brush.radialGradient(0f to c, inner to c.opacity(0.85f), 1f to c.opacity(0f), center = Offset(cx, cy), radius = rx), rx, Offset(cx, cy))
    }
}

/** A round-bellied clay crucible (open at the top). Its top edge is the NEAR half of the rim
 *  ellipse (`rim` = the ellipse's half-height), so the mouth and whatever is in it show whole. */
private fun potPath(r: Rect, rim: Float): Path = Path().apply {
    moveTo(r.left, r.top)
    quadraticTo(r.center.x, r.top + rim * 2, r.right, r.top)
    cubicTo(r.right + r.width * 0.02f, r.top + r.height * 0.6f, r.right - r.width * 0.1f, r.bottom, r.center.x + r.width * 0.25f, r.bottom)
    lineTo(r.center.x - r.width * 0.25f, r.bottom)
    cubicTo(r.left + r.width * 0.1f, r.bottom, r.left - r.width * 0.02f, r.top + r.height * 0.6f, r.left, r.top)
    close()
}

private fun ingotPath(r: Rect): Path = Path().apply {
    moveTo(r.left + r.width * 0.14f, r.top); lineTo(r.right - r.width * 0.14f, r.top)
    lineTo(r.right, r.bottom); lineTo(r.left, r.bottom); close()
}

private val rockPts = listOf(0.05f to 1f, 0f to 0.6f, 0.15f to 0.25f, 0.42f to 0.05f, 0.7f to 0.12f, 0.92f to 0.35f, 1f to 0.75f, 0.9f to 1f)

private fun rockPath(r: Rect): Path = Path().apply {
    moveTo(r.left + r.width * rockPts[0].first, r.top + r.height * rockPts[0].second)
    for (q in rockPts.drop(1)) lineTo(r.left + r.width * q.first, r.top + r.height * q.second)
    close()
}

private fun rockCracks(r: Rect): Path = Path().apply {
    moveTo(r.left + r.width * 0.3f, r.top + r.height * 0.3f)
    lineTo(r.left + r.width * 0.45f, r.top + r.height * 0.6f)
    lineTo(r.left + r.width * 0.4f, r.top + r.height * 0.9f)
    moveTo(r.left + r.width * 0.45f, r.top + r.height * 0.6f)
    lineTo(r.left + r.width * 0.75f, r.top + r.height * 0.55f)
}

/** What a solid looks like, in the frame `f` (bottom-aligned): an ice cube, a chocolate bar, a
 *  candle, an ingot, a lump of basalt, smoking blocks of dry ice. */
private fun DrawScope.drawSolidLump(mat: FMat, glow: Double, f: Rect) {
    val base = colorHex(mat.solidHex)
    val g = glow.toFloat()
    when (mat.key) {
        "water", "seawater" -> {
            val s = min(f.width, f.height)
            val r = Rect(f.center.x - s / 2, f.bottom - s, f.center.x + s / 2, f.bottom)
            drawRoundRect(Brush.linearGradient(listOf(Color.White, base, colorHex(0x8fd0f5)), r.topLeft, r.bottomRight), r.topLeft, r.size, CornerRadius(12f))
            drawRoundRect(Color.White, r.topLeft, r.size, CornerRadius(12f), style = Stroke(2f))
            val c = Offset(r.left + 10 + 15, r.top + 10 + 3.5f)
            rotate(-30f, c) { drawRoundRect(Color.White.opacity(0.9f), Offset(c.x - 15, c.y - 3.5f), Size(30f, 7f), CornerRadius(3.5f)) }
        }
        "dryice" -> {
            val bw = (f.width - 6) / 3
            for (i in 0 until 3) {
                val bh = if (i == 1) 46f else 34f
                val tl = Offset(f.left + i * (bw + 3), f.bottom - bh)
                drawRoundRect(Brush.verticalGradient(listOf(Color.White, colorHex(0xdfe9f0)), tl.y, f.bottom), tl, Size(bw, bh), CornerRadius(5f))
                drawRoundRect(colorHex(0xb9c9d4), tl, Size(bw, bh), CornerRadius(5f), style = Stroke(1.5f))
            }
        }
        "chocolate" -> {
            val bw = min(f.width, f.height * 0.8f)
            val bh = bw / 0.8f
            val r = Rect(f.center.x - bw / 2, f.bottom - bh, f.center.x + bw / 2, f.bottom)
            drawRoundRect(base, r.topLeft, r.size, CornerRadius(6f))
            val grid = Path().apply {
                for (i in 1 until 4) { val x = r.left + r.width * i / 4; moveTo(x, r.top); lineTo(x, r.bottom) }
                moveTo(r.left, r.center.y); lineTo(r.right, r.center.y)
            }
            drawPath(grid, colorHex(0x4a2612), style = Stroke(3f))
            drawRoundRect(colorHex(0x4a2612), r.topLeft, r.size, CornerRadius(6f), style = Stroke(2f))
        }
        "wax" -> {
            val tl = Offset(f.center.x - 23, f.top)
            drawRoundRect(base, tl, Size(46f, f.height), CornerRadius(8f))
            drawRoundRect(colorHex(0xc9b98a), tl, Size(46f, f.height), CornerRadius(8f), style = Stroke(2f))
            drawRoundRect(colorHex(0x3a2a1a), Offset(f.center.x - 1.5f, f.top - 10), Size(3f, 12f), CornerRadius(1.5f))
        }
        "rock" -> {
            val p = rockPath(f)
            drawPath(p, Brush.verticalGradient(listOf(luShade(mat.solidHex, 30), base), f.top, f.bottom))
            drawPath(p, colorHex(0x2a2626), style = Stroke(2f))
            if (g > 0) drawPath(rockCracks(f), colorHex(0xff7a1a).opacity(g), style = Stroke(3f))
        }
        else -> {   // metal ingot
            val ih = min(f.height, 64f)
            val r = Rect(f.left, f.bottom - ih, f.right, f.bottom)
            if (g > 0.01f) glowOval(r.center.x, r.center.y, r.width, r.height, 12f, Color(0xFFFFA500).opacity(g))
            val p = ingotPath(r)
            drawPath(p, Brush.verticalGradient(listOf(luShade(mat.solidHex, 50), base, luShade(mat.solidHex, -40)), r.top, r.bottom))
            drawPath(p, luShade(mat.solidHex, -70), style = Stroke(2f))
            if (g > 0) drawPath(p, colorHex(0xff5a1a).opacity(g * 0.6f))
        }
    }
}

private enum class SalMood { idle, hot, cheer, worried }

/** Sal: a black-and-yellow fire salamander, in its 96 × 64 box at the scope's origin. */
private fun DrawScope.drawSalamander(mood: SalMood, time: Double, measurer: TextMeasurer) {
    val hop = if (mood == SalMood.cheer) abs(sin(time * 9)).toFloat() * 12 else 0f
    val blink = mood == SalMood.idle && (time % 3.2) < 0.12
    val ink = colorHex(0x1c1a1a)
    val yellow = colorHex(0xf5c518)
    val red = colorHex(0xe05a5a)
    translate(0f, -hop) {
        // tail
        val tail = Path().apply { moveTo(30f, 40f); quadraticTo(8f, 52f, 2f, (30 + sin(time * 3) * 6).toFloat()) }
        drawPath(tail, ink, style = Stroke(9f, cap = StrokeCap.Round))
        // legs
        for (x in listOf(28f, 58f)) {
            drawRoundRect(ink, Offset(x - 3.5f, 45f), Size(7f, 14f), CornerRadius(3.5f))
            drawRoundRect(ink, Offset(x + 8 - 3.5f, 45f), Size(7f, 14f), CornerRadius(3.5f))
        }
        // body
        ovalAt(ink, 46f, 40f, 56f, 26f)
        for (i in 0 until 4) ovalAt(yellow, 30f + i * 11, if (i % 2 == 0) 34f else 44f, 10f, 7f)
        // head
        ovalAt(ink, 78f, 32f, 34f, 28f)
        ovalAt(yellow, 72f, 22f, 10f, 8f)
        // eyes
        for (x in listOf(72f, 86f)) {
            val hh = if (blink) 2f else 12f
            clipRect(x - 6, 26 - hh / 2, x + 6, 26 + hh / 2) {
                drawCircle(Color.White, (if (mood == SalMood.worried) 13f else 11f) / 2, Offset(x, 26f))
                if (!blink) drawCircle(Color.Black, 2.5f, Offset(x + 1, 26f + if (mood == SalMood.worried) -1 else 1))
            }
        }
        // mouth
        when (mood) {
            SalMood.cheer -> ovalAt(red, 82f, 39f, 12f, 8f)
            SalMood.worried -> drawRoundRect(red, Offset(78f, 37f), Size(8f, 4f), CornerRadius(2f))
            SalMood.hot -> {
                drawRoundRect(red, Offset(77f, 36f), Size(10f, 6f), CornerRadius(3f))
                drawRoundRect(colorHex(0xff8a8a), Offset(80f, 39f), Size(4f, 6f), CornerRadius(2f))
            }
            SalMood.idle -> drawRoundRect(red, Offset(76f, 37.5f), Size(12f, 3f), CornerRadius(1.5f))
        }
        if (mood == SalMood.cheer) drawTextPt(measurer, "✨", sysFont(16f), Offset(92f, 6f))
        if (mood == SalMood.worried) drawTextPt(measurer, "💦", sysFont(14f), Offset(96f, 12f))
    }
}

/** Flickering flames in `f`; `power` 0…1 (a few embers at 0). */
private fun DrawScope.drawFlames(power: Double, time: Double, f: Rect) {
    val n = 7
    val sw = f.width
    val sh = f.height
    for (i in 0 until n) {
        val fx = (i + 0.5) / n
        val flick = 0.75 + 0.25 * sin(time * (9 + i) + i * 1.7)
        val h = (sh * (0.25 + 0.75 * power) * flick * (1 - abs(fx - 0.5) * 0.9)).toFloat()
        val w = sw / n * 1.5f
        val x = f.left + (sw * fx).toFloat()
        val base = f.bottom
        val p = Path().apply {
            moveTo(x - w / 2, base)
            quadraticTo(x - w * 0.55f, base - h * 0.5f, x + sin(time * 5 + i).toFloat() * 4, base - h)
            quadraticTo(x + w * 0.55f, base - h * 0.5f, x + w / 2, base)
        }
        if (h > 0.5f) drawPath(p, Brush.linearGradient(listOf(colorHex(0xffe27a), colorHex(0xff8a1e), colorHex(0xd8341a).opacity(0.7f)),
            Offset(x, base), Offset(x, base - h)))
    }
    // embers
    for (i in 0 until 5) {
        val x = f.left + sw * (0.15f + 0.7f * i / 4f)
        drawOval(colorHex(0xff5a1a).opacity((0.6 + 0.3 * sin(time * 3 + i)).toFloat()), Offset(x - 9, f.bottom - 10), Size(18f, 10f))
    }
}

private val forgeEmber = AmbientArt(Size(4f, 4f)) { sz -> drawOval(colorHex(0xffa040), Offset.Zero, sz) }

/** Vulcan's forge, deep in the volcano: dark basalt walls, glowing magma cracks, drifting embers. */
@Composable
private fun ForgeCave(paused: Boolean) {
    Box(Modifier.fillMaxSize()) {
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            val w = sz.width
            val h = sz.height
            drawRect(Brush.verticalGradient(listOf(colorHex(0x1a0e0c), colorHex(0x2e1712), colorHex(0x40160c))), Offset.Zero, sz)
            // cave wall slabs
            for (i in 0 until 7) {
                val fx = i / 6f
                val cx = w * fx
                val cy = h * (if (i % 2 == 0) 0.08f else 0.16f)
                val rw = w * 0.42f
                val rh = h * 0.22f
                drawPath(rockPath(Rect(cx - rw / 2, cy - rh / 2, cx + rw / 2, cy + rh / 2)), colorHex(if (i % 2 == 0) 0x2a1915 else 0x231410))
            }
            // magma river at the bottom
            drawRect(Brush.radialGradient(listOf(colorHex(0xff7a1a).opacity(0.75f), Color.Transparent), Offset(w / 2, h), h * 0.4f), Offset.Zero, sz)
            val river = Path().apply {
                moveTo(0f, h * 0.93f)
                cubicTo(w * 0.3f, h * 0.87f, w * 0.7f, h * 0.97f, w, h * 0.9f)
                lineTo(w, h); lineTo(0f, h); close()
            }
            drawPath(river, Brush.verticalGradient(listOf(colorHex(0xffb347), colorHex(0xe8481a)), 0f, h))   // iOS: the Path view fills the whole frame, so its gradient runs top to bottom of the screen
            // glowing cracks up the walls
            val cracks = Path().apply {
                moveTo(w * 0.06f, h * 0.9f); lineTo(w * 0.1f, h * 0.7f); lineTo(w * 0.04f, h * 0.52f)
                moveTo(w * 0.95f, h * 0.88f); lineTo(w * 0.9f, h * 0.66f); lineTo(w * 0.97f, h * 0.45f)
            }
            // (.stroke(0xff6a1a .7, 3) + .shadow(.orange, radius 6): the shadow takes the stroke's .7 alpha)
            drawSwiftPathShadow(cracks, Color(0xFFFFA500).opacity(0.7f), 6f, density, strokeWidth = 3f)
            drawPath(cracks, colorHex(0xff6a1a).opacity(0.7f), style = Stroke(3f, cap = StrokeCap.Round))
        }
        // embers drifting up (sprites: no per-frame work)
        AmbientLayer(fps = 20.0, paused = paused) { size ->
            (0 until 18).map { i ->
                val sp = 0.05 + (i % 4) * 0.015
                val k0 = i * 0.137
                fun k(t: Double): Double = (t * sp + k0) % 1.0
                val w = size.width.toDouble()
                val h = size.height.toDouble()
                AmbientSprite(forgeEmber, Offset(((i * 67) % 100) / 100f * size.width + 2, 0f), tracks = listOf(
                    AmbientTrack("position.y", 1 / sp) { t -> h * (1 - k(t)) + 2 },
                    AmbientTrack("opacity", 1 / sp) { t -> 0.8 * (1 - k(t)) },
                    AmbientTrack("transform.translation.x", 2 * Math.PI / 0.7) { t -> sin(t * 0.7 + i) * 0.02 * w },
                ))
            }
        }
        // anvil silhouette
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            val cx = sz.width * 0.86f
            val cy = sz.height * 0.86f
            val r = Rect(cx - 45, cy - 25, cx + 45, cy + 25)
            val p = Path().apply {
                moveTo(r.left, r.top); lineTo(r.right, r.top)
                lineTo(r.right - r.width * 0.1f, r.top + r.height * 0.3f)
                lineTo(r.center.x + r.width * 0.12f, r.top + r.height * 0.4f)
                lineTo(r.center.x + r.width * 0.25f, r.bottom)
                lineTo(r.center.x - r.width * 0.25f, r.bottom)
                lineTo(r.center.x - r.width * 0.12f, r.top + r.height * 0.4f)
                lineTo(r.left + r.width * 0.2f, r.top + r.height * 0.3f)
                close()
            }
            drawPath(p, colorHex(0x120908))
        }
    }
}

private const val STEP_DT = 1.0 / 60
