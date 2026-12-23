package com.timpsonlyceum.ludus.games.temple

import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.LudusDice
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.togetherWith
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.GameID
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
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.answerStroke
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.easeIn
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.mono
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.layerPosition
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.feelAnchor
import com.timpsonlyceum.ludus.kit.feelHop
import com.timpsonlyceum.ludus.kit.ludusBleed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

// MARK: - Omnibus Driver (Temple · Math) — riders hop on and off the donkey-bus; how many now?
// (OmnibusView.swift)
//
// The bus never stops running. It pulls up, riders hop on and off (a few quick seconds), and the
// inspector asks — then on it goes to the next stop, with everyone still aboard. The count CARRIES
// from question to question: early on the bus's badge tells you how many are riding as each leg
// starts; later it doesn't, and the child keeps a running total in their head. A question comes
// every ~5–8 s of play; a miss lights the right number and spells out the sum.
//
// Difficulty is continuous (GameKit `d`); one new thing at a time —
//   • Gradus I: riders only get ON, the windows are clear (count the faces), 2 choices;
//   • ~I½–II¼: the windows mist over — count the riders walking up from the kerb and ADD;
//   • ~III: riders get off too (both ways in a leg); a full bus without "off" yet empties at the
//     terminus (shown, not asked);
//   • ~IV: families & crowds board as one token with a number; two stops a leg; two events a stop;
//   • ~IV¾: "Some get off…" — a ? group leaves, the bus says how many are left: HOW MANY GOT OFF?
//     (missing addend; also "some get on");
//   • ~V½–VI½: the badge no longer gives the count as a leg starts — keep the running total;
//   • ~VII¼: "3 families of 4", "half get off", "how many got off in all?", three-stop legs;
//   • ~VIII: fares ("each new rider paid 3 🪙") and "25% get off".
// No clock anywhere; the pace comes from the short legs.
//
// The leg is a script with waits (Swift `Task` + `Task.sleep`): here a coroutine on the main thread,
// in a scope the model owns and the view cancels when it goes — the same cancellation semantics.

// MARK: - Legs

private data class OBEvent(
    val on: Boolean,
    val count: Int,
    val label: String,        // caption ("2 get on", "Half get off", "Some get off…")
    val groups: List<Int>,    // how the riders move: [1,1] one by one, [4,4,4] three families, [9] a crowd
    val badge: String?,       // tag on a group token (defaults to its size)
    val term: String,         // its piece of the sum ("+ 3", "− 7 (½ of 14)", "− ?")
    val hidden: Boolean = false, // the count isn't shown — it's the question
)

private sealed class OBAsk {
    data object now : OBAsk()
    data object change : OBAsk()
    data object offTotal : OBAsk()
    data class fare(val f: Int) : OBAsk() { override fun toString() = "fare($f)" }
}

private data class OBLeg(
    val before: Int,              // riders as the leg starts (after any terminus)
    val showBefore: Boolean,      // the badge shows `before` as the leg starts
    val terminus: Boolean = false,// a full bus empties first (shown, not asked)
    val stops: List<List<OBEvent>>,
    val ask: OBAsk,
    val fog: Boolean,
    val final: Int,
    val answer: Int,
    val options: List<Int>,
    val sum: String,
) {
    val question: String
        get() = when (ask) {
            OBAsk.now -> "How many are on the bus now?"
            OBAsk.change -> {
                val ev = stops.flatten().firstOrNull { it.hidden }
                if (ev?.on == true) "How many got ON?" else "How many got OFF?"
            }
            OBAsk.offTotal -> "How many got OFF in all?"
            is OBAsk.fare -> "Each new rider paid ${ask.f} 🪙. How many coins?"
        }
}

private data class OBTier(
    val stops: Int,
    val perStop: Int,
    val each: IntRange,
    val cap: Int,
    val crowd: Boolean = false,      // a big group boards as one token with a number on it
    val family: Boolean = false,
    val multi: Boolean = false,      // "3 families of 4"
    val fraction: Boolean = false,   // half / a third / a quarter get off
)

private data class OBKnobs(
    val tier: OBTier,
    val ask: OBAsk,
    val fog: Boolean,          // the windows mist over: count the walkers and add
    val offs: Boolean,         // riders may get off
    val hideCount: Boolean,    // the badge no longer gives the count as a leg starts
    val percent: Boolean,      // "25% get off" opens the leg
    val choices: Int,
    val tight: Boolean,        // distractors within ±2 (the very start)
)

private fun obKnobs(m: ArcadeModel): OBKnobs {
    val stops = 1 + (if (m.chance(0.6, from = 4.0, to = 5.2)) 1 else 0) + (if (m.chance(0.3, from = 7.2, to = 8.6)) 1 else 0)
    val perStop = 1 + (if (m.chance(0.55, from = 4.0, to = 6.0)) 1 else 0)
    val hi = m.rampInt(2, 9, to = 8.5)
    val t = OBTier(stops, perStop, 1..hi, m.rampInt(6, 60, to = 8.5),
        crowd = m.chance(1.0, from = 4.0, to = 4.8), family = m.chance(1.0, from = 4.0, to = 4.8),
        multi = m.chance(1.0, from = 7.2, to = 8.0), fraction = m.chance(1.0, from = 7.2, to = 8.2))
    val kinds: List<OBAsk> = listOf(OBAsk.now, OBAsk.change, OBAsk.offTotal, OBAsk.fare(LudusDice.int(2..m.rampInt(3, 9, from = 8.0, to = 9.5))))
    // "How many now?" stays as review (keep 0.12 — it's the running-total skill itself).
    val ask = kinds[m.tier(listOf(1.0, 4.8, 7.2, 8.0), keep = 0.12)]
    return OBKnobs(t, ask, fog = m.chance(1.0, from = 1.6, to = 2.3),
        offs = m.chance(1.0, from = 3.1, to = 3.8), hideCount = m.chance(1.0, from = 5.6, to = 6.4),
        percent = m.chance(0.4, from = 8.0, to = 9.5), choices = if (m.d < 1.8) 2 else 3, tight = m.d < 1.8)
}

private class OBGen(val start: Int) {
    var r = start
    val stops = ArrayList<List<OBEvent>>()
    var cur = ArrayList<OBEvent>()
    var onTotal = 0
    var offTotal = 0
    var offEvents = 0
    var peak = start                     // most riders aboard at once
    var usedFraction = false

    fun on(n: Int, label: String? = null, groups: List<Int>? = null, badge: String? = null, term: String? = null,
           crowd: Boolean = false, hidden: Boolean = false) {
        r += n; onTotal += n; peak = max(peak, r)
        // More than 6 walkers won't fit on the kerb one by one: they come as a crowd token.
        val g = groups ?: (if (crowd || n > 6) listOf(n) else List(n) { 1 })
        cur.add(OBEvent(true, n, label ?: (if (n == 1) "1 gets on" else "$n get on"), g, badge, term ?: "+ $n", hidden))
    }

    fun off(n: Int, label: String? = null, groups: List<Int>? = null, badge: String? = null, term: String? = null,
            crowd: Boolean = false, hidden: Boolean = false) {
        r -= n; offTotal += n; offEvents += 1
        val g = groups ?: (if (crowd || n > 6) listOf(n) else List(n) { 1 })
        cur.add(OBEvent(false, n, label ?: (if (n == 1) "1 gets off" else "$n get off"), g, badge, term ?: "− $n", hidden))
    }

    fun endStop() { stops.add(cur); cur = ArrayList() }

    /** One random on/off event within the tier's limits. */
    fun random(t: OBTier, offs: Boolean, fractions: Boolean) {
        val space = t.cap - r
        val wantOn = !offs || r == 0 || (space >= 1 && LudusDice.unit() < (if (r < t.cap / 3) 0.7 else (if (r > t.cap * 3 / 4) 0.2 else 0.45)))
        if (wantOn) {
            val room = max(1, space)
            if (t.multi && LudusDice.unit() < 0.35) {
                val k = LudusDice.int(2..3)
                val g = LudusDice.int(3..5)
                if (k * g <= room) {
                    on(k * g, label = "$k families of $g get on", groups = List(k) { g }, badge = "$g", term = "+ $k × $g"); return
                }
            }
            if (t.family && LudusDice.unit() < 0.3) {
                val g = LudusDice.int(3..5)
                if (g <= room) { on(g, label = "A family of $g gets on", groups = listOf(g)); return }
            }
            val n = min(LudusDice.int(t.each), room)
            on(n, crowd = t.crowd && n > 3)
        } else {
            if (fractions && t.fraction && !usedFraction && LudusDice.unit() < 0.45) {
                val opts = listOf(Triple(2, "Half", "½"), Triple(3, "A third", "⅓"), Triple(4, "A quarter", "¼"))
                    .filter { r % it.first == 0 && r >= it.first * 2 }
                opts.dicePick()?.let { (d, name, sym) ->
                    usedFraction = true
                    off(r / d, label = "$name get off", groups = listOf(r / d), badge = sym, term = "− ${r / d} ($sym of $r)"); return
                }
            }
            val n = LudusDice.int(min(t.each.first, r)..min(t.each.last, r))
            off(n, crowd = t.crowd && n > 3)
        }
    }
}

/** The next leg, from `riders` aboard. `forceShow`: the child can't know the count (first leg,
 *  after a question that didn't ask it) — the badge gives it. */
private fun obLeg(m: ArcadeModel, riders: Int, forceShow: Boolean): OBLeg {
    var tries = 0
    while (true) {
        tries += 1
        val k = obKnobs(m)
        val ask: OBAsk = if (tries > 150) OBAsk.now else k.ask
        var startR = riders
        var terminus = false
        // Without "off" yet, a full bus empties at the terminus (shown, not asked).
        if (!k.offs && startR + k.tier.each.last * k.tier.stops * k.tier.perStop > k.tier.cap) { startR = 0; terminus = riders > 0 }
        // With "off", a bus far past this difficulty's cap (after a run's difficulty eased) also empties.
        if (k.offs && startR > k.tier.cap + 10) { startR = 0; terminus = true }
        val pcts = listOf(10, 20, 25, 50, 75)
        val pct = k.percent && ask == OBAsk.now && pcts.any { startR > 0 && startR * it % 100 == 0 && startR * it / 100 >= 1 }
        val g = OBGen(startR)
        val nStops = if (ask == OBAsk.change) 1 else k.tier.stops
        for (s in 0 until nStops) {
            if (s == 0 && pct) {
                val p = pcts.filter { startR * it % 100 == 0 && startR * it / 100 >= 1 }.dicePick()!!
                val n = startR * p / 100
                g.off(n, label = "$p% get off", groups = listOf(n), badge = "$p%", term = "− $n ($p% of $startR)")
            }
            val events = if (ask == OBAsk.change) LudusDice.int(0..(k.tier.perStop - 1)) else k.tier.perStop
            repeat(events) { g.random(k.tier, k.offs, fractions = ask == OBAsk.now) }
            if (ask == OBAsk.change) {
                // "Some get off…" (or on): the count is the question; the badge then says how many are left.
                val offWay = g.r >= 2 && (LudusDice.coin() || g.r > k.tier.cap * 2 / 3)
                if (offWay) {
                    val n = LudusDice.int(1..min(g.r - 1, max(1, k.tier.each.last)))
                    g.off(n, label = "Some get off…", groups = listOf(n), badge = "?", term = "− ?", hidden = true)
                } else {
                    val n = LudusDice.int(1..max(1, min(k.tier.each.last, k.tier.cap - g.r)))
                    g.on(n, label = "Some get on…", groups = listOf(n), badge = "?", term = "+ ?", hidden = true)
                }
            }
            g.endStop()
        }
        val events = g.stops.flatten()
        if (tries <= 300) {
            if (events.isEmpty() || events.any { it.count <= 0 }) continue
            if (ask == OBAsk.offTotal && g.offEvents < 2) continue
            if (ask is OBAsk.fare && (g.onTotal < 2 || g.onTotal > 30)) continue
            if (g.r < 0 || g.r > k.tier.cap + 10) continue
            // Once riders also get off, a two-event leg should usually show both ways.
            if (k.offs && events.size >= 2 && (g.onTotal == 0 || g.offEvents == 0) && LudusDice.coin()) continue
        }

        val answer: Int
        val sum: String
        val terms = events.joinToString(" ") { it.term }
        when (ask) {
            OBAsk.now -> { answer = g.r; sum = "${g.start} $terms = ${g.r}" }
            OBAsk.change -> {
                val h = events.first { it.hidden }
                answer = h.count
                sum = "${g.start} $terms = ${g.r}   →   ? = ${h.count}"
            }
            OBAsk.offTotal -> {
                answer = g.offTotal
                sum = events.filter { !it.on }.joinToString(" + ") { "${it.count}" } + " = ${g.offTotal} got off"
            }
            is OBAsk.fare -> { answer = g.onTotal * ask.f; sum = "${g.onTotal} got on × ${ask.f} 🪙 = $answer 🪙" }
        }

        // Distractors: near misses and the classic slips (a wrong sign, a forgotten step).
        val last = events.lastOrNull()?.count ?: 1
        val cands: List<Int> = when (ask) {
            OBAsk.now -> listOf(g.start + g.onTotal + g.offTotal, answer + last, answer - last, g.start, answer + 1, answer - 1, answer + 2, answer - 2)
            OBAsk.change -> listOf(g.r, g.start, g.start + g.r, answer + 1, answer - 1, answer + 2, answer - 2)
            OBAsk.offTotal -> listOf(g.onTotal, answer - last, answer + 1, answer - 1, answer + 2)
            is OBAsk.fare -> listOf(answer + ask.f, answer - ask.f, g.onTotal + ask.f, answer + 1, answer - 1)
        }
        val n = k.choices
        val opts = arrayListOf(answer)
        val picked = if (k.tight) cands.filter { abs(it - answer) <= 2 } else cands
        for (c in picked.diceShuffled()) if (c >= 0 && !opts.contains(c) && opts.size < n) opts.add(c)
        for (c in listOf(answer + 1, answer + 2, answer + 3)) if (opts.size < n && !opts.contains(c)) opts.add(c)
        val show = forceShow || terminus || !k.hideCount || (ask == OBAsk.change && m.d < 7.5)
        // The windows seat 10: a fuller bus is always misted (counted in your head, not by eye).
        return OBLeg(g.start, show, terminus, g.stops.toList(), ask,
            fog = k.fog || g.peak > 10 || g.start > 10, final = g.r, answer = answer, options = opts.sorted(), sum = sum)
    }
}

private val obWalkers = listOf("🚶", "🚶‍♀️", "🧍", "🧍‍♀️", "🚶‍♂️", "🧍‍♂️")
private val obPeople = listOf("👩", "👨", "👧", "👦", "👵", "👴", "🧔", "👱‍♀️", "🧕", "👮", "🧑‍🌾", "👷", "👩‍🦰", "🧒")

// MARK: - Model

private sealed class OBLoc {
    data class curb(val k: Int) : OBLoc()
    data object door : OBLoc()
    data class seat(val i: Int) : OBLoc()
    data object inside : OBLoc()
    data class away(val k: Int) : OBLoc()
    /** Rides with the bus (seats, the door, inside). */
    val onBus: Boolean get() = this is seat || this == door || this == inside
}

/** How a change animates (SwiftUI's `withAnimation(...)` around it): none, ease-in-out, ease-in or
 *  ease-out over `dur` seconds. */
private data class OBAnim(val curve: Int, val dur: Double) {
    fun <T> spec(): AnimationSpec<T> = when (curve) {
        1 -> easeInOut(dur)
        2 -> easeIn(dur)
        3 -> easeOut(dur)
        else -> snap()
    }
    companion object {
        val none = OBAnim(0, 0.0)
        fun inOut(d: Double) = OBAnim(1, d)
        fun eIn(d: Double) = OBAnim(2, d)
        fun eOut(d: Double) = OBAnim(3, d)
    }
}

private data class OBToken(
    val id: Int,
    val faces: List<String>,
    val badge: String?,
    val loc: OBLoc,
    val hidden: Boolean = false,      // a "some get on/off" group: a shadowy crowd, so it can't be counted
    val move: Int = 0,                // bumps on every move
    val anim: OBAnim = OBAnim.none,   // how the last move animates
    val fadeIn: OBAnim = OBAnim.none, // how it appeared
)

/** The bus's last move: jump to `from` (if any), then go to `to` with `anim`. */
private data class OBBusMove(val seq: Int, val from: Double?, val to: Double, val anim: OBAnim)

private class OmnibusModel : ArcadeModel(GameID.omnibus.rawValue) {
    enum class Stage { watching, asking, revealed }

    var route by mutableStateOf(OBLeg(0, true, stops = emptyList(), ask = OBAsk.now, fog = false, final = 0, answer = 0, options = listOf(0), sum = ""))
    var stage by mutableStateOf(Stage.watching)
    val tokens = mutableStateListOf<OBToken>()
    /** In scene widths: 0 = at the stop. */
    var bus by mutableStateOf(OBBusMove(0, -1.4, -1.4, OBAnim.none))
    val busX: Double get() = bus.to
    var caption by mutableStateOf("")
    var busBadge by mutableStateOf<String?>(null)
    /** The badge went without an animation (it just vanishes). */
    var badgeQuiet by mutableStateOf(true)
    var chosen by mutableStateOf<Int?>(null)
    var routeNo by mutableIntStateOf(0)
    /** Bumps on a right answer: the riders hop, the donkey brays and hops, ✓s pop over the faces. */
    var cheer by mutableIntStateOf(0)
    /** A right answer on a misted leg wipes the windows: the riders show through for a moment. */
    var lifted by mutableStateOf(false)
    /** The bus's middle, in shell coordinates (where a right answer bursts). */
    var busAnchor: Offset? = null

    /** Riders actually aboard (carries from leg to leg). */
    private var riders = 0
    private var mustShow = true
    private var atStop = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var task: Job? = null
    private var nextID = 0

    /** About 75 s a level for a child: ~9.5 s a ride at I → 16 s by VI: 5 a level (~50 s at I, 80 s at VI). */
    override fun perLevel(level: Int): Int = 5

    override fun onBegin() {
        riders = LudusDice.int(0..rampInt(2, 12, from = 1.0, to = 8.0))
        mustShow = true; atStop = false
        tokens.clear(); setBus(-1.4)
        newLeg()
    }

    fun stop() { task?.cancel() }
    fun dispose() { scope.cancel() }

    private fun setBus(x: Double, anim: OBAnim = OBAnim.none, from: Double? = null) {
        bus = OBBusMove(bus.seq + 1, from ?: (if (anim == OBAnim.none) x else null), x, anim)
    }

    private fun newLeg() {
        if (lifted) { lifted = false; badgeQuiet = true; busBadge = null }
        val next = obLeg(this, riders, mustShow)
        // the faces shown through a wiped window go before a misted leg drives on
        if (next.fog) tokens.removeAll { it.loc is OBLoc.seat }
        route = next; routeNo += 1
        if (LudusDebug.isDebug) check(route.options.count { it == route.answer } == 1 && route.options.toSet().size == route.options.size)
        riders = route.final
        // After "how many got off in all" / fares the child wasn't asked the count: give it next time.
        mustShow = route.ask == OBAsk.offTotal || route.ask is OBAsk.fare
        run()
    }

    private fun run() {
        task?.cancel()
        stage = Stage.watching; chosen = null
        task = scope.launch { play() }
    }

    private suspend fun wait(s: Double): Boolean {
        delay((s * 1000).toLong())
        return currentCoroutineContext().isActive && phase == Phase.playing
    }

    private fun token(n: Int, badge: String?, at: OBLoc): OBToken {
        nextID += 1
        val hidden = badge == "?"
        val faces = (0 until (if (hidden) 2 else min(n, if (n > 5) 3 else n))).map { obPeople.dicePick()!! }
        return OBToken(nextID, faces, if (n > 1 || hidden) (badge ?: "$n") else null, at, hidden)
    }

    private val seated: List<OBToken> get() = tokens.filter { it.loc is OBLoc.seat }

    private fun move(id: Int, to: OBLoc, dur: Double) {
        val i = tokens.indexOfFirst { it.id == id }
        if (i >= 0) tokens[i] = tokens[i].copy(loc = to, move = tokens[i].move + 1, anim = OBAnim.inOut(dur))
    }

    /** Everyone on the kerb strolls away (`withAnimation(.easeIn(duration:))`). */
    private fun curbAway(dur: Double) {
        for (i in tokens.indices) {
            val l = tokens[i].loc
            if (l is OBLoc.curb) tokens[i] = tokens[i].copy(loc = OBLoc.away(l.k), move = tokens[i].move + 1, anim = OBAnim.eIn(dur))
        }
    }

    private fun say(text: String) { caption = text }

    private fun showBadge(text: String) { badgeQuiet = false; busBadge = text }

    /** Drives off to the right and pulls up at the next stop from the left. */
    private suspend fun driveOn(): Boolean {
        Sfx.play(SfxKind.gallop, 0.55f)
        setBus(1.4, OBAnim.eIn(0.45))
        if (!wait(0.47)) return false
        tokens.removeAll { it.loc !is OBLoc.seat }
        setBus(0.0, OBAnim.eOut(0.6), from = -1.4)
        if (!wait(0.62)) return false
        Sfx.play(SfxKind.bell, 0.32f)    // the stop's bell as the bus pulls up
        return true
    }

    /** Plays one leg: (drive on) → the count → riders on and off → the question. */
    private suspend fun play() {
        val rt = route
        val began = Main.now()
        val stagger = ramp(0.34, 0.14, to = 8.5)        // seconds between riders stepping off the kerb
        val walk = ramp(0.42, 0.26, to = 8.5)           // a rider's walk to the door
        // Windows: clear → the seated faces match the count; misted → nobody shows inside.
        fun seatAll(n: Int) {
            tokens.removeAll { it.loc is OBLoc.seat }
            if (!rt.fog) tokens.addAll((0 until n).map { token(1, null, OBLoc.seat(it)) })
        }
        val wasAtStop = atStop
        if (atStop) {
            say("Next stop! 🫏")
            if (!driveOn()) return
        } else {
            seatAll(rt.before)
            say("Here comes the bus!")
            Sfx.play(SfxKind.gallop, 0.55f)
            setBus(0.0, OBAnim.eOut(0.8), from = -1.4)
            if (!wait(0.82)) return
            Sfx.play(SfxKind.bell, 0.32f)
            atStop = true
        }
        if (rt.terminus && wasAtStop) {
            say("Last stop — all off! 🏁")
            val t = token(max(2, seated.size), "all", OBLoc.inside)
            tokens.removeAll { it.loc is OBLoc.seat }; tokens.add(t)
            move(t.id, OBLoc.curb(0), 0.6)
            if (!wait(0.9)) return
            curbAway(0.7)
            seatAll(rt.before)
        } else if (seated.size != (if (rt.fog) 0 else rt.before)) {
            seatAll(rt.before)
        }
        if (rt.showBefore) {
            showBadge("${rt.before}")
            say(if (rt.before == 0) "The bus is empty" else (if (rt.before == 1) "1 is riding" else "${rt.before} are riding"))
            if (!wait(ramp(1.0, 0.6, to = 6.0))) return
        } else {
            badgeQuiet = true; busBadge = null
            say("Keep counting! 🧠")
            if (!wait(0.5)) return
        }

        for ((si, stop) in rt.stops.withIndex()) {
            if (si > 0) {
                say("Next stop! 🫏")
                if (!driveOn()) return
            }
            for (ev in stop) {
                caption = (if (ev.on) "⬆️ " else "⬇️ ") + ev.label
                badgeQuiet = false; busBadge = null
                if (ev.on) {
                    val waiting = ev.groups.mapIndexed { k, g -> token(g, ev.badge, OBLoc.curb(k)).copy(fadeIn = OBAnim.eOut(0.25)) }
                    tokens.addAll(waiting)
                    if (!wait(0.35)) return
                    for ((i, t) in waiting.withIndex()) {
                        val id = t.id
                        val seat = if (rt.fog) null else freeSeatAfter(i)
                        scope.launch {
                            move(id, OBLoc.door, walk)
                            if (!wait(walk + 0.02)) return@launch
                            Sfx.play(SfxKind.pop, 0.45f)
                            move(id, seat?.let { OBLoc.seat(it) } ?: OBLoc.inside, 0.25)
                            if (!wait(0.27)) return@launch
                            if (seat == null) tokens.removeAll { it.id == id }
                        }
                        if (!wait(stagger)) return
                    }
                    if (!wait(walk + 0.3)) return
                } else {
                    val leaving = ArrayList<Int>()
                    for (g in ev.groups) {
                        if (rt.fog || g > 1 || ev.hidden) {
                            val t = token(g, ev.badge, OBLoc.inside)
                            tokens.add(t)
                            leaving.add(t.id)
                        } else {
                            seated.filter { !leaving.contains(it.id) }.dicePick()?.let { leaving.add(it.id) }
                        }
                    }
                    if (!rt.fog && !ev.hidden && ev.groups.any { it > 1 }) {
                        // a group stepping off a clear bus: its faces leave the windows too
                        val gone = seated.take(ev.count).map { it.id }.toSet()
                        tokens.removeAll { gone.contains(it.id) }
                    }
                    if (!wait(0.05)) return
                    for ((k, id) in leaving.withIndex()) {
                        scope.launch {
                            move(id, OBLoc.door, walk * 0.8)
                            if (!wait(walk * 0.8 + 0.02)) return@launch
                            Sfx.play(SfxKind.pop, 0.4f)
                            move(id, OBLoc.curb(k), walk)
                        }
                        if (!wait(stagger)) return
                    }
                    if (!wait(walk * 1.8 + 0.15)) return
                }
                if (ev.hidden) {
                    showBadge("${rt.final}")
                    say("Now ${rt.final} ${if (rt.final == 1) "is" else "are"} riding")
                    if (!wait(0.9)) return
                } else {
                    if (!wait(0.25)) return
                }
                // riders who got off stroll away, clearing the kerb for the next event
                curbAway(0.8)
            }
        }
        if (!wait(0.2)) return
        caption = rt.question; stage = Stage.asking
        if (LudusDebug.has("LUDUS_TRACE")) {
            LudusDebug.log(String.format(Locale.US, "OMNIBUS d=%.2f leg %.1fs ask=%s fog=%s show=%s events=%s", d, Main.now() - began,
                rt.ask, rt.fog, rt.showBefore, rt.stops.map { it.size }))
        }
        if (d < 3.6) LibraryVoice.say(rt.question.replace("OFF", "off").replace("ON", "on"), rate = 0.46f)
    }

    /** A right answer: misted windows wipe clear to show who's riding now, the riders hop with a ✓
     *  each, the donkey brays and hops, and the sparks burst from the bus. */
    private fun celebrate() {
        if (route.fog) {
            val n = route.final
            val faces = (0 until min(n, 10)).map { token(1, null, OBLoc.seat(it)).copy(fadeIn = OBAnim.eOut(0.35)) }
            lifted = true
            tokens.removeAll { it.loc is OBLoc.seat }
            tokens.addAll(faces)
            showBadge("$n")
        }
        cheer += 1
        Sfx.play(SfxKind.bray, 0.75f)
        busAnchor?.let { burst(it) }
    }

    /** Distinct free seats for a group boarding together (the i-th walker's seat). */
    private fun freeSeatAfter(i: Int): Int {
        val used = tokens.mapNotNull { (it.loc as? OBLoc.seat)?.i }.toSet()
        val free = (0 until 40).filter { !used.contains(it) }
        return free[min(i, free.size - 1)]
    }

    fun choose(i: Int) {
        if (phase != Phase.playing || stage != Stage.asking || i !in route.options.indices) return
        chosen = i
        val right = route.options[i] == route.answer
        stage = Stage.revealed
        if (right) {
            celebrate()
            hit()
            praise(routeNo)
        } else miss(reason = "Out of hearts!", delay = 2.6)
        val no = routeNo
        Main.after(if (right) 1.2 else 3.0) {
            if (routeNo != no || phase != Phase.playing || dying) return@after
            newLeg()
        }
    }

    override fun botAct(correct: Boolean) {
        if (stage != Stage.asking) return
        val right = route.options.indexOf(route.answer).let { if (it < 0) 0 else it }
        val wrong = route.options.indices.filter { it != right }
        choose(if (correct || wrong.isEmpty()) right else wrong.botPick()!!)
    }

    companion object {
        /** LUDUS_SELFCHECK: a long chain of legs at every difficulty — the running total never goes
         *  negative, each leg's answer re-computes from its events, the options hold the answer once,
         *  and the windows are misted whenever more than 10 would have to show. */
        fun selfCheck() {
            val m = OmnibusModel()
            val problems = ArrayList<String>()
            var legs = 0
            val seen = LinkedHashMap<String, Int>()
            for (lv in 1..9) {
                m.startLevel = lv; m.level = lv
                var r = (0..4).random()
                var show = true
                repeat(400) {
                    val l = obLeg(m, r, show); legs += 1
                    val evs = l.stops.flatten()
                    var x = l.before
                    var on = 0
                    var off = 0
                    for (e in evs) {
                        if (e.on) { x += e.count; on += e.count } else { x -= e.count; off += e.count }
                        if (x < 0) problems.add("negative")
                    }
                    if (x != l.final) problems.add("final $x ≠ ${l.final}")
                    if (!l.terminus && l.before != r) problems.add("carry $r → ${l.before}")
                    if (l.terminus && l.before != 0) problems.add("terminus not empty")
                    val want: Int = when (val a = l.ask) {
                        OBAsk.now -> { seen["now"] = (seen["now"] ?: 0) + 1; x }
                        OBAsk.change -> {
                            seen["change"] = (seen["change"] ?: 0) + 1
                            if (evs.count { it.hidden } != 1) problems.add("hidden count")
                            evs.firstOrNull { it.hidden }?.count ?: -1
                        }
                        OBAsk.offTotal -> { seen["offTotal"] = (seen["offTotal"] ?: 0) + 1; off }
                        is OBAsk.fare -> { seen["fare"] = (seen["fare"] ?: 0) + 1; on * a.f }
                    }
                    if (want != l.answer) problems.add("answer ${l.answer} ≠ $want (${l.ask})")
                    if (l.options.count { it == l.answer } != 1 || l.options.toSet().size != l.options.size || l.options.any { it < 0 }) {
                        problems.add("options ${l.options}")
                    }
                    var peak = l.before
                    var y = l.before
                    for (e in evs) { y += if (e.on) e.count else -e.count; peak = max(peak, y) }
                    if (peak > 10 && !l.fog) problems.add("clear windows with $peak")
                    if (lv == 1 && !l.fog && evs.any { !it.on }) problems.add("offs at I")
                    r = l.final
                    show = l.ask == OBAsk.offTotal || l.ask is OBAsk.fare
                }
            }
            val asks = seen.entries.joinToString(", ", "[", "]") { "\"${it.key}\": ${it.value}" }
            LudusDebug.log("OMNIBUS SELFCHECK legs=$legs asks=$asks problems=${problems.size} ${problems.toSet().take(6)}")
        }
    }
}

// MARK: - Views

@Composable
fun OmnibusView(onClose: () -> Unit) {
    val model = remember { OmnibusModel() }
    ArcadeShell(model, GameID.omnibus.spec!!, accent = Lu.gold, onClose = { LibraryVoice.stop(); onClose() },
        backdrop = { OBStreetBackdrop() }) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // The street scene is laid out at 330 pt and scaled up into whatever height the screen
            // has spare (so a tall phone isn't half empty pavement under the answers).
            val k = min(1.4f, max(1f, (maxHeight.value - 56 - 74 - 200) / 330))
            val colW = maxWidth.value - 28
            Column(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HUDSpace(56f)
                // A new caption replaces the old at once.
                LuText(model.caption, luFont(if (model.stage == OmnibusModel.Stage.watching) 26f else 22f), colorHex(0x2b1708),
                    maxLines = 2, minimumScaleFactor = 0.7f, align = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .obSign()
                        .heightIn(min = 64.dp)
                        .padding(horizontal = 12.dp)
                        .wrapContentSize(Alignment.Center))

                // The street runs edge to edge (past the column too, when sideways).
                BoxWithConstraints(Modifier.fillMaxWidth().height((330 * k).dp).padding(horizontal = 0.dp)
                    .layoutWiden(14f).ludusBleed()) {
                    val sw = maxWidth.value / k
                    Box(Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).requiredSize(sw.dp, 330.dp).graphicsLayer {
                        scaleX = k; scaleY = k; transformOrigin = TransformOrigin(0f, 0f)
                    }) {
                        OBScene(model, Size(sw, 330f))
                    }
                }

                AnswerArea(model, colW)
                Spacer(Modifier.weight(1f))
            }
        }
    }
    DisposableEffect(Unit) { onDispose { model.stop(); model.dispose(); LibraryVoice.stop() } }
    LaunchedEffect(Unit) { if (LudusDebug.has("LUDUS_SELFCHECK")) OmnibusModel.selfCheck() }
}

/** SwiftUI `.padding(.horizontal, -14)`: the view is laid out `by` points wider on each side. */
private fun Modifier.layoutWiden(by: Float): Modifier = this.layout { m, c ->
    val px = (by * density).toInt()
    val p = m.measure(c.copy(minWidth = c.minWidth + 2 * px, maxWidth = if (c.hasBoundedWidth) c.maxWidth + 2 * px else c.maxWidth))
    layout(p.width - 2 * px, p.height) { p.place(-px, 0) }
}

/** A wooden street sign for the caption (before the padding it covers). */
private fun Modifier.obSign(): Modifier = drawBehind {
    val k = density
    val cr = CornerRadius(14 * k)
    drawRoundRect(Color.Black.opacity(0.3f), Offset(0f, 4 * k), size, cr)
    drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xf3dfb0), colorHex(0xd9b97c))), cornerRadius = cr)
    drawRoundRect(colorHex(0x8a5a2b), cornerRadius = cr, style = Stroke(3 * k))
}

@Composable
private fun AnswerArea(model: OmnibusModel, w: Float) {
    // The question arrives in a spring (the pill and the choices cross-fade); a new leg's
    // "Watch the bus!" comes back at once.
    AnimatedContent(
        targetState = model.stage == OmnibusModel.Stage.watching,
        transitionSpec = {
            if (targetState) EnterTransition.None togetherWith ExitTransition.None
            else fadeIn(swiftSpring(0.3, 0.7)) togetherWith fadeOut(swiftSpring(0.3, 0.7))
        },
        label = "answers",
    ) { watching -> AnswerBody(model, watching) }
}

@Composable
private fun AnswerBody(model: OmnibusModel, watching: Boolean) {
    if (watching) {
        Box(Modifier.fillMaxWidth().height(96.dp), contentAlignment = Alignment.Center) {
            Row(
                Modifier.drawBehind { drawRoundRect(colorHex(0xf3e6c8).opacity(0.9f), cornerRadius = CornerRadius(size.height / 2)) }
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Symbol("eye.fill", 20f, colorHex(0x3a2410), weight = Heavy)
                LuText("Watch the bus!", luFont(20f, Heavy), colorHex(0x3a2410), maxLines = 1)
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                model.route.options.forEachIndexed { i, v ->
                    OBChoice(v, v == model.route.answer, model.chosen == i, model.stage == OmnibusModel.Stage.revealed,
                        Modifier.weight(1f).testTag("omnibus.choice.$i")) { model.choose(i) }
                }
            }
            AnimatedVisibility(model.stage == OmnibusModel.Stage.revealed,
                enter = fadeIn(swiftSpring(0.3, 0.6)) + scaleIn(swiftSpring(0.3, 0.6), 0.9f), exit = ExitTransition.None) {
                val gotIt = model.chosen?.let { model.route.options.getOrNull(it) == model.route.answer } == true
                val v = if (gotIt) AnswerVerdict.right else AnswerVerdict.wrong
                LuText((if (gotIt) "✓ " else "✗ ") + model.route.sum, luFont(19f, Heavy), colorHex(0x2b1708),
                    maxLines = 3, minimumScaleFactor = 0.7f, align = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            val k = density
                            val cr = CornerRadius(16 * k)
                            drawRoundRect(colorHex(0xf6ecd4), cornerRadius = cr)
                            drawRoundRect(colorHex(if (gotIt) Lu.mint else Lu.coral), cornerRadius = cr, style = answerStroke(v, 3 * k))
                        }
                        .padding(vertical = 10.dp, horizontal = 12.dp)
                        .wrapContentSize(Alignment.Center))
            }
        }
    }
}

/** An answer: a bronze-edged token with the number. */
@Composable
private fun OBChoice(value: Int, isAnswer: Boolean, chosen: Boolean, revealed: Boolean, modifier: Modifier, action: () -> Unit) {
    val fillHex = if (revealed) (if (isAnswer) 0x8fd27f else (if (chosen) 0xf08a70 else 0xf6ecd4)) else 0xf6ecd4
    val fill by animateColorAsState(colorHex(fillHex), swiftSpring(0.3, 0.5), label = "fill")
    val sc by animateFloatAsState(if (revealed && isAnswer) 1.06f else 1f, swiftSpring(0.3, 0.5), label = "sc")
    val op by animateFloatAsState(if (revealed && !isAnswer && !chosen) 0.45f else 1f, swiftSpring(0.3, 0.5), label = "op")
    // SwiftUI dims a disabled plain Button (`.disabled(revealed)`) to half opacity, badges and all:
    // once the answer is shown every choice sits back at 0.5 (measured on the iOS screen).
    val dim by animateFloatAsState(if (revealed) 0.5f else 1f, swiftSpring(0.3, 0.6), label = "dim")
    Box(
        modifier
            .semantics {
                contentDescription = "$value"
                stateDescription = if (revealed) (if (isAnswer) "Right answer" else (if (chosen) "Wrong" else "")) else ""
            }
            .tap(enabled = !revealed) { action() }
            .heightIn(min = 96.dp)
            .graphicsLayer { scaleX = sc; scaleY = sc; alpha = op * dim }
            .drawBehind {
                val k = density
                val cr = CornerRadius(20 * k)
                drawRoundRect(Color.Black.opacity(0.3f), Offset(0f, 4 * k), size, cr)
                drawRoundRect(fill, cornerRadius = cr)
                drawRoundRect(colorHex(0x9a6634), cornerRadius = cr, style = Stroke(4 * k))
                drawRoundRect(colorHex(0x9a6634).opacity(0.35f), Offset(7 * k, 7 * k), Size(size.width - 14 * k, size.height - 14 * k),
                    CornerRadius(14 * k), style = Stroke(2 * k, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5 * k, 4 * k))))
            }
            // Right and wrong are marked, not only coloured.
            .answerMark(right = revealed && isAnswer, wrong = revealed && chosen && !isAnswer, size = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        LuText("$value", luFont(46f).mono(), colorHex(0x2b1708), maxLines = 1, minimumScaleFactor = 0.7f)
    }
}

/** Morning over the city: a warm sky, a sun, clouds; flagstones below the street (drawn once). */
@Composable
private fun OBStreetBackdrop() {
    PtCanvas(Modifier.fillMaxSize()) { sz ->
        val w = sz.width
        val h = sz.height
        drawRect(Brush.verticalGradient(listOf(colorHex(0x6fb2e0), colorHex(0xcfe6f0), colorHex(0xf7e2b8)), 0f, h))
        drawCircle(colorHex(0xfff2c0), 35f, Offset(w * 0.18f, h * 0.2f))
        val xs = listOf(0.62f, 0.86f, 0.36f)
        val ys = listOf(0.12f, 0.24f, 0.3f)
        for (i in 0 until 3) drawCloud(Offset(w * xs[i], h * ys[i]))
        val top = h * 0.55f
        drawRect(colorHex(0xb8a27a), Offset(0f, top), Size(w, h - top))
        var y = top
        var row = 0
        while (y < h) {
            var x = if (row % 2 == 0) 0f else -35f
            while (x < w) {
                drawRoundRect(colorHex(if ((row + (x / 70).toInt()) % 3 == 0) 0xcdb88f else 0xc6b086), Offset(x + 2, y + 2), Size(66f, 36f), CornerRadius(6f))
                x += 70
            }
            y += 40; row += 1
        }
    }
}

/** A cloud: a 110 × 40 puff (a capsule and two circles), centred on `c`. */
private fun DrawScope.drawCloud(c: Offset) {
    val white = Color.White.opacity(0.9f)
    drawRoundRect(white, Offset(c.x - 55, c.y + 8 - 13), Size(110f, 26f), CornerRadius(13f))
    drawCircle(white, 20f, Offset(c.x - 18, c.y))
    drawCircle(white, 17f, Offset(c.x + 14, c.y + 2))
}

/** Scene geometry: the road, the bus (moved by `busX`), the kerb. */
private class OBGeo(val w: Float, val h: Float, val busX: Float) {
    val roadTop get() = h * 0.62f
    val curbTop get() = roadTop + 30
    val busW get() = min(w * 0.64f, 260f)
    val busH = 124f
    val busCX get() = w * 0.40f + busX * w
    val busBottom get() = roadTop + 6
    val busTop get() = busBottom - busH
    val busLeft get() = busCX - busW / 2
    val busRight get() = busCX + busW / 2
    val door get() = Offset(busLeft + 23, busBottom - 40)
    val winLeft get() = busLeft + 44
    fun seat(i: Int): Offset {
        val col = i % 5
        val row = i / 5
        return Offset(winLeft + (busRight - 8 - winLeft) * (col + 0.5f) / 5, busTop + 36 + row * 36)
    }
    fun curb(k: Int, wide: Boolean): Offset = Offset(if (wide) 60 + k * 100f else 30 + k * 46f, curbTop + (h - curbTop) / 2)
    fun point(t: OBToken): Offset = when (val l = t.loc) {
        is OBLoc.curb -> curb(l.k, t.faces.size > 1)
        is OBLoc.away -> { val p = curb(l.k, t.faces.size > 1); Offset(p.x - w * 0.55f, p.y) }
        OBLoc.door, OBLoc.inside -> door
        is OBLoc.seat -> seat(l.i)
    }
}

@Composable
private fun OBScene(model: OmnibusModel, size: Size) {
    // The bus's x (scene widths), animated as SwiftUI animates `busX`; everything aboard rides with it.
    val busX = remember { Animatable(model.busX.toFloat()) }
    LaunchedEffect(model.bus) {
        val b = model.bus
        b.from?.let { busX.snapTo(it.toFloat()) }
        if (b.anim == OBAnim.none) busX.snapTo(b.to.toFloat()) else busX.animateTo(b.to.toFloat(), b.anim.spec())
    }
    val g = OBGeo(size.width, size.height, 0f)       // laid out at the stop; the bus layer slides by busX
    val fog = model.route.fog
    val misted = fog && !model.lifted
    val seated = model.tokens.filter { it.loc is OBLoc.seat }.sortedBy { (it.loc as OBLoc.seat).i }
    val busShift = { busX.value * size.width }
    Box(Modifier.requiredSize(size.width.dp, size.height.dp)) {
        // the city behind the street, the road, the kerb, the stop (drawn once)
        OBStreet(size.width, size.height, g)

        OBBus(g, misted, model, busShift, busX)
        // where a right answer bursts: the middle of the bus (at the stop)
        Box(Modifier.position(g.busCX, g.busTop + g.busH * 0.4f).size(2.dp).feelAnchor { model.busAnchor = it })

        for (t in model.tokens) key(t.id) {
            val num = if (model.stage == OmnibusModel.Stage.revealed && !fog) seated.indexOfFirst { it.id == t.id }.takeIf { it >= 0 }?.plus(1) else null
            val seatIx = seated.indexOfFirst { it.id == t.id }
            OBTokenSprite(t, g, num, model.cheer, if (seatIx >= 0) seatIx * 0.035 else 0.0, busShift)
        }
    }
}

/** One rider (or a group), walking between the kerb, the door and a seat. */
@Composable
private fun OBTokenSprite(t: OBToken, g: OBGeo, count: Int?, cheer: Int, hopDelay: Double, busShift: () -> Float) {
    val target = g.point(t)
    val pos = remember { Animatable(target, Offset.VectorConverter) }
    val alphaTarget = if (t.loc == OBLoc.inside || t.loc is OBLoc.away) 0f else 1f
    val scaleTarget = if (t.loc == OBLoc.inside) 0.6f else 1f
    val fade = remember { Animatable(if (t.fadeIn == OBAnim.none) alphaTarget else 0f) }
    val scale = remember { Animatable(scaleTarget) }
    LaunchedEffect(t.move) {
        if (t.move == 0) {
            if (t.fadeIn != OBAnim.none) fade.animateTo(alphaTarget, t.fadeIn.spec())
            return@LaunchedEffect
        }
        val spec = t.anim
        kotlinx.coroutines.coroutineScope {
            launch { pos.animateTo(target, spec.spec()) }
            launch { fade.animateTo(alphaTarget, spec.spec()) }
            launch { scale.animateTo(scaleTarget, spec.spec()) }
        }
    }
    val rides = t.loc.onBus
    Box(
        Modifier
            .layerPosition {
                val o = pos.value
                Offset(o.x + if (rides) busShift() else 0f, o.y)
            }
            .graphicsLayer {
                alpha = fade.value.coerceIn(0f, 1f)
                scaleX = scale.value; scaleY = scale.value
            }
            .feelHop(cheer, height = 10f, delaySeconds = hopDelay),
    ) {
        OBTokenView(t, count, cheer, hopDelay)
    }
}

@Composable
private fun OBTokenView(token: OBToken, count: Int?, cheer: Int, hopDelay: Double) {
    var check by remember { mutableStateOf(false) }
    val first = remember { intArrayOf(cheer) }
    LaunchedEffect(cheer) {
        if (first[0] == cheer || cheer <= 0) return@LaunchedEffect
        first[0] = cheer
        delay((hopDelay * 1000).toLong())
        check = true
        delay(1100)
        check = false
    }
    val seat = token.loc is OBLoc.seat
    val overlap = if (token.faces.size > 3) -14 else -10
    Box {
        Row(horizontalArrangement = Arrangement.spacedBy(overlap.dp), verticalAlignment = Alignment.CenterVertically) {
            token.faces.forEachIndexed { k, f ->
                // In a window you see a face; on the street, the whole person walking.
                if (seat) LuText(f, sysFont(34f))
                else if (token.hidden) {
                    // a shadowy crowd — how many is the question, so it can't be counted
                    LuText(obWalkers[(token.id + k) % obWalkers.size], sysFont(50f),
                        modifier = Modifier.graphicsLayer { alpha = 0.55f }.blur(1.5.dp).silhouette())
                } else LuText(obWalkers[(token.id + k) % obWalkers.size], sysFont(50f))
            }
        }
        token.badge?.let { b ->
            LuText(b, luFont(14f, Heavy), colorHex(Lu.inkDark), maxLines = 1,
                modifier = Modifier.align(Alignment.TopEnd).offset(10.dp, (-10).dp).wrapContentSize(unbounded = true)
                    .drawBehind { drawRoundRect(colorHex(Lu.gold), cornerRadius = CornerRadius(size.height / 2)) }
                    .padding(horizontal = 6.dp, vertical = 2.dp))
        }
        AnimatedVisibility(count != null, modifier = Modifier.align(Alignment.TopCenter).offset(y = (-20).dp).wrapContentSize(unbounded = true),
            enter = fadeIn(swiftSpring(0.3, 0.6)) + scaleIn(swiftSpring(0.3, 0.6)), exit = ExitTransition.None) {
            val last = remember { intArrayOf(0) }
            if (count != null) last[0] = count
            Box(Modifier.size(22.dp).drawBehind { drawCircle(colorHex(Lu.gold)) }, contentAlignment = Alignment.Center) {
                LuText("${last[0]}", luFont(15f, Heavy), colorHex(Lu.inkDark), maxLines = 1)
            }
        }
        // a right answer: each rider hops and a ✓ pops over the face
        AnimatedVisibility(check, modifier = Modifier.align(Alignment.BottomEnd).offset(6.dp, 4.dp).wrapContentSize(unbounded = true),
            enter = fadeIn(swiftSpring(0.25, 0.5)) + scaleIn(swiftSpring(0.25, 0.5), 0.2f),
            exit = fadeOut(easeIn(0.25)) + scaleOut(easeIn(0.25), 0.2f)) {
            CheckBadge(17f)
        }
    }
}

/** SF `checkmark.circle.fill` in the palette (white check on green), drawn. */
@Composable
private fun CheckBadge(size: Float) {
    PtCanvas(Modifier.size((size * 1.2f).dp)) { sz ->
        val r = sz.width / 2
        drawCircle(colorHex(0x3f9e4a), r, Offset(r, r))
        val p = Path().apply { moveTo(r * 0.55f, r * 1.02f); lineTo(r * 0.88f, r * 1.34f); lineTo(r * 1.45f, r * 0.68f) }
        drawPath(p, Color.White, style = Stroke(r * 0.26f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}

/** SwiftUI `.colorMultiply(.black)`: the content as a black silhouette (alpha kept). */
private fun Modifier.silhouette(): Modifier = drawWithContent {
    drawIntoCanvas { c ->
        val p = Paint().apply { colorFilter = ColorFilter.tint(Color.Black, BlendMode.SrcIn) }
        c.saveLayer(Rect(-20f, -20f, size.width + 20, size.height + 20), p)
        drawContent()
        c.restore()
    }
}

/** The street (drawn once): the town houses, the road with cobbles, the pavement, the kerb, the stop. */
@Composable
private fun OBStreet(w: Float, h: Float, g: OBGeo) {
    Box(Modifier.requiredSize(w.dp, h.dp)) {
        PtCanvas(Modifier.requiredSize(w.dp, h.dp)) {
            drawFacades(w, g.roadTop)
            drawRect(colorHex(0x6e655c), Offset(0f, g.roadTop), Size(w, g.curbTop - g.roadTop))
            for (i in 0 until (w / 22).toInt() + 1) {
                drawRoundRect(colorHex(0x857a6e), Offset(i * 22f, g.roadTop + 10), Size(18f, 10f), CornerRadius(4f))
            }
            drawRect(colorHex(0xb8a27a), Offset(0f, g.curbTop), Size(w, h - g.curbTop))
            drawRect(colorHex(0xe2d3b0), Offset(0f, g.curbTop), Size(w, 6f))
            // the stop: a post with a sign (inset so the sign's board and its rim sit wholly on screen)
            drawRoundRect(colorHex(0x6b4423), Offset(w - 40 - 3, g.curbTop + 40 - 30), Size(6f, 60f), CornerRadius(3f))
            drawRoundRect(colorHex(Lu.gold), Offset(w - 40 - 26, g.curbTop + 8 - 18), Size(52f, 36f), CornerRadius(6f))
            drawRoundRect(colorHex(0x6b4423), Offset(w - 40 - 26, g.curbTop + 8 - 18), Size(52f, 36f), CornerRadius(6f), style = Stroke(2f))
        }
        Column(Modifier.position(w - 40, g.curbTop + 8).size(52.dp, 36.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            LuText("STATIO", luSerif(11f, FontWeight.Black), colorHex(0x2b1708), maxLines = 1)
            Symbol("bus.fill", 14f, colorHex(0x8a2a1c), weight = FontWeight.Bold)
        }
    }
}

/** A row of Roman town houses (insulae) behind the street: ochre and terracotta walls, shuttered
 *  windows, tiled roof edges, an arched shop front. */
private fun DrawScope.drawFacades(w: Float, base: Float) {
    val cols = listOf(0xd99a5a, 0xe6c288, 0xc9714a, 0xe0b070)
    val widths = listOf(0.3f, 0.26f, 0.24f, 0.3f)
    val heights = listOf(0.78f, 0.62f, 0.86f, 0.7f)
    for (i in 0 until 4) {
        val x0 = w * widths.take(i).sum()
        val bw = w * widths[i]
        val bh = base * heights[i]
        val top = base - bh
        val fw = bw + 1
        drawRect(colorHex(cols[i]), Offset(x0, top), Size(fw, bh))
        drawRect(colorHex(0x9a4426), Offset(x0, top), Size(fw, 10f))
        val rows = max(1, (bh / 60).toInt())
        val cx = x0 + fw / 2
        for (r in 0 until rows) {
            val wy = top + 24 + r * 38f + 12          // window centre
            for (side in listOf(-1f, 1f)) {
                val wx = cx + side * 16
                drawRoundRect(colorHex(0x4a2c1a).opacity(0.8f), Offset(wx - 9, wy - 12), Size(18f, 24f), CornerRadius(3f))
                drawRect(colorHex(0x7a8a4a), Offset(wx - 11, wy + 14 - 2), Size(22f, 4f))
            }
        }
        if (i == 2) {
            val aw = 46f
            val ah = 54f
            val l = cx - aw / 2
            val t = base - ah
            val p = Path().apply {
                moveTo(l, base)
                lineTo(l, t + aw / 2)
                arcTo(Rect(l, t, l + aw, t + aw), 180f, 180f, false)
                lineTo(l + aw, base)
                close()
            }
            drawPath(p, colorHex(0x3a2014).opacity(0.85f))
        }
    }
}

/** The donkey-bus: a terracotta carriage with a gold canopy, windows, a door, cart wheels. Drawn at
 *  the stop; the whole layer slides by `busShift` (points). */
@Composable
private fun OBBus(g: OBGeo, fog: Boolean, model: OmnibusModel, busShift: () -> Float, busX: Animatable<Float, AnimationVector1D>) {
    val wheelR = 19f
    val mist = remember { Animatable(if (fog) 1f else 0f) }
    LaunchedEffect(fog) { if (fog) mist.snapTo(1f) else mist.animateTo(0f, easeOut(0.35)) }
    Box(Modifier.fillMaxSize().graphicsLayer { translationX = busShift() * density }) {
        // shafts to the donkey
        PtCanvas(Modifier.fillMaxSize()) {
            drawLine(colorHex(0x6b4423), Offset(g.busRight - 4, g.busBottom - 34), Offset(g.busRight + 34, g.busBottom - 26), 5f)
        }
        // iOS draws the 🫏 emoji (mirrored, pulling to the right). Android's donkey emoji is a bucking
        // donkey with its head on the road, so the donkey is drawn: standing, facing the way it pulls.
        PtCanvas(Modifier.position(g.busRight + 42, g.busBottom - 22).size(62.dp, 56.dp)
            .feelHop(model.cheer, height = 16f)) { drawDonkey() }
        PtCanvas(Modifier.fillMaxSize()) {
            // body
            drawRoundRect(Brush.verticalGradient(listOf(colorHex(Lu.coral), colorHex(0xa9452f)), g.busTop, g.busTop + g.busH),
                Offset(g.busLeft, g.busTop), Size(g.busW, g.busH), CornerRadius(14f))
            // canopy
            drawRoundRect(colorHex(Lu.gold), Offset(g.busLeft - 7, g.busTop - 8), Size(g.busW + 14, 14f), CornerRadius(6f))
            // windows (clear)
            val ww = g.busRight - 8 - g.winLeft
            drawRoundRect(colorHex(0xbfe3f0), Offset(g.winLeft, g.busTop + 12), Size(ww, 76f), CornerRadius(8f))
        }
        // steamed-up glass (fades out when a right answer wipes it)
        val ww = g.busRight - 8 - g.winLeft
        Box(Modifier.position(g.winLeft + ww / 2, g.busTop + 12 + 38).size(ww.dp, 76.dp).graphicsLayer {
            alpha = mist.value
            clip = true
            shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
        }) {
            PtCanvas(Modifier.fillMaxSize()) { sz ->
                drawRect(Brush.linearGradient(listOf(colorHex(0xf4f6f8), colorHex(0xc8d3de)), Offset.Zero, Offset(sz.width, sz.height)))
            }
            Box(Modifier.fillMaxSize().blur(3.dp)) {
                PtCanvas(Modifier.fillMaxSize()) { sz ->
                    val c = Offset(sz.width / 2, sz.height / 2)
                    val ew = listOf(70f, 50f, 64f, 44f, 58f)
                    val eh = listOf(30f, 24f, 28f, 22f, 26f)
                    val ex = listOf(-60f, 10f, 62f, -20f, 40f)
                    val ey = listOf(-14f, 18f, -6f, 10f, 20f)
                    for (i in 0 until 5) drawOval(Color.White.opacity(0.7f), Offset(c.x + ex[i] - ew[i] / 2, c.y + ey[i] - eh[i] / 2), Size(ew[i], eh[i]))
                    for (i in 0 until 3) {
                        val p = Offset(c.x + i * 54f - 54, c.y - 22 + i * 6f)
                        rotate(-24f, p) { drawRoundRect(Color.White.opacity(0.85f), Offset(p.x - 23, p.y - 2), Size(46f, 4f), CornerRadius(2f)) }
                    }
                }
            }
        }
        PtCanvas(Modifier.fillMaxSize()) {
            // door
            drawRoundRect(colorHex(0x6b4423), Offset(g.busLeft + 8, g.busTop + 16), Size(30f, 84f), CornerRadius(5f))
            drawRoundRect(colorHex(Lu.gold), Offset(g.busLeft + 8, g.busTop + 16), Size(30f, 84f), CornerRadius(5f), style = Stroke(2f))
            // gold stripe
            drawRect(colorHex(Lu.gold).opacity(0.8f), Offset(g.winLeft, g.busBottom - 18), Size(g.busRight - 6 - g.winLeft, 4f))
        }
        for (x in listOf(g.busLeft + 44, g.busRight - 40)) {
            PtCanvas(Modifier.position(x, g.busBottom).size((wheelR * 2).dp).graphicsLayer {
                rotationZ = (busX.value * g.w / wheelR * 180 / Math.PI).toFloat()
            }) { sz -> drawWheel(wheelR) }
        }
        val last = remember { arrayOf("") }
        model.busBadge?.let { last[0] = it }
        AnimatedVisibility(model.busBadge != null,
            modifier = Modifier.position(g.busCX, g.busTop - 30),
            enter = fadeIn(swiftSpring(0.3, 0.6)) + scaleIn(swiftSpring(0.3, 0.6)),
            exit = if (model.badgeQuiet) ExitTransition.None else fadeOut(swiftSpring(0.3, 0.7)) + scaleOut(swiftSpring(0.3, 0.7))) {
            LuText("👥 ${last[0]}", luFont(22f), colorHex(Lu.inkDark), maxLines = 1,
                modifier = Modifier
                    .drawBehind {
                        val cr = CornerRadius(size.height / 2)
                        drawRoundRect(colorHex(Lu.gold), cornerRadius = cr)
                        drawRoundRect(colorHex(Lu.inkDark).opacity(0.4f), cornerRadius = cr, style = Stroke(2 * density))
                    }
                    .padding(horizontal = 12.dp, vertical = 4.dp))
        }
    }
}

/** A small grey donkey standing side-on, facing right, in a 62 × 56 box (points). */
private fun DrawScope.drawDonkey() {
    val grey = colorHex(0x9a958e)
    val dark = colorHex(0x6c6660)
    val pale = colorHex(0xd8d2c8)
    // tail
    drawPath(Path().apply { moveTo(8f, 24f); quadraticTo(2f, 30f, 4f, 40f) }, dark, style = Stroke(2.5f, cap = StrokeCap.Round))
    drawOval(dark, Offset(1f, 37f), Size(6f, 8f))
    // legs (far pair darker)
    for ((x, c) in listOf(14f to dark, 34f to dark, 18f to grey, 38f to grey)) {
        drawRoundRect(c, Offset(x, 34f), Size(5f, 18f), CornerRadius(2.5f))
        drawRoundRect(colorHex(0x3a3430), Offset(x - 0.5f, 49f), Size(6f, 4f), CornerRadius(1.5f))
    }
    // body
    drawOval(grey, Offset(6f, 19f), Size(40f, 22f))
    drawOval(pale, Offset(14f, 31f), Size(26f, 9f))
    // neck + head
    val neck = Path().apply { moveTo(36f, 24f); lineTo(44f, 10f); lineTo(52f, 13f); lineTo(46f, 30f); close() }
    drawPath(neck, grey)
    drawPath(Path().apply { moveTo(38f, 22f); lineTo(45f, 9f) }, dark, style = Stroke(3f, cap = StrokeCap.Round))   // mane
    rotate(28f, Offset(52f, 16f)) {
        drawRoundRect(grey, Offset(44f, 10f), Size(17f, 11f), CornerRadius(5.5f))
        drawRoundRect(pale, Offset(54f, 11.5f), Size(7f, 8f), CornerRadius(4f))
    }
    // long ears
    rotate(-18f, Offset(46f, 9f)) { drawOval(grey, Offset(43.5f, -3f), Size(5f, 14f)) }
    rotate(8f, Offset(49f, 9f)) { drawOval(dark, Offset(47f, -2f), Size(4.5f, 13f)) }
    drawCircle(colorHex(0x1e1a18), 1.6f, Offset(50.5f, 14.5f))
}

private fun DrawScope.drawWheel(r: Float) {
    val c = Offset(r, r)
    drawCircle(colorHex(0x3b2a1a), r, c)
    drawCircle(colorHex(0xc89a5a), r, c, style = Stroke(4f))
    for (i in 0 until 4) {
        rotate(i * 45f, c) { drawRoundRect(colorHex(0xc89a5a), Offset(r - 1.5f, 2f), Size(3f, r * 2 - 4), CornerRadius(1.5f)) }
    }
}
