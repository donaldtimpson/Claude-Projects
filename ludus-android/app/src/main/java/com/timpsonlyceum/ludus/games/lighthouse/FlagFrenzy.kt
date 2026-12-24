package com.timpsonlyceum.ludus.games.lighthouse

import com.timpsonlyceum.ludus.core.bottomBleed

import com.timpsonlyceum.ludus.core.ludusSafeInsets
import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.LudusDice
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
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
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.rememberGameTime
import com.timpsonlyceum.ludus.core.shadow
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// MARK: - Flag Festival  (Lighthouse · pop the balloons; GameID .flagFrenzy)  — FlagFrenzyView.swift
//
// It's the festival of nations on the lighthouse quay: balloons printed with flags float up into
// the dusk sky and the herald's banner calls which one to pop. A wrong pop shows that flag's name
// and makes the right balloon(s) glow — a miss always teaches. Escaped balloons cost nothing, and
// the right flag is always kept on screen.
//
// Continuous difficulty (tuned off `d`, never the level) — kinds of call fade in by tier, old
// kinds stay as review:
//   1    MATCH: the banner shows the flag itself; very different flags. Gradus I only.
//   1.6  NAME among the 8 very different flags (the call is read aloud while d < 3.5)
//   2.6  NAME among 22 famous flags (+ a continent chip as a hint)
//   4.5  CONTINENT: "pop a flag from 🦘 Oceania" — balloons coloured by continent
//   5.5  CONTINENT without the colours, more flags
//   6.5  NAME among look-alikes (Ireland / Italy / Ivory Coast, Indonesia / Poland / Austria…)
//   7.5  CAPITAL: "pop the flag of the country whose capital is Nairobi"
// Rise speed 55 → 115 pt/s, spawn gap 1.9 → 0.85 s, balloons on screen 3 → 9, size 58 → 44.
//
// Android: the flags are the real flags (LHFlags), since Android has no flag emoji.

private class Cont(val name: String, val icon: String, val tint: Int)
private val ffConts: Map<String, Cont> = mapOf(
    "af" to Cont("Africa", "🦁", Lu.tangerine),
    "as" to Cont("Asia", "🐼", Lu.coral),
    "eu" to Cont("Europe", "🏰", Lu.sky),
    "na" to Cont("North America", "🦅", Lu.mint),
    "sa" to Cont("South America", "🦜", Lu.gold),
    "oc" to Cont("Oceania", "🦘", Lu.grape),
)

private data class FFCountry(val name: String, val flag: String, val cont: String?)   // cont nil = spans two continents

private fun c(n: String, f: String, k: String?) = FFCountry(n, f, k)

/** Level I: eight flags that look nothing alike. */
private val ffTierA = listOf(
    c("Japan", "🇯🇵", "as"), c("Canada", "🇨🇦", "na"), c("Brazil", "🇧🇷", "sa"), c("United States", "🇺🇸", "na"),
    c("United Kingdom", "🇬🇧", "eu"), c("Kenya", "🇰🇪", "af"), c("Australia", "🇦🇺", "oc"), c("China", "🇨🇳", "as"),
)
/** Level II+: more famous flags. */
private val ffTierB = listOf(
    c("France", "🇫🇷", "eu"), c("Italy", "🇮🇹", "eu"), c("Germany", "🇩🇪", "eu"), c("Mexico", "🇲🇽", "na"),
    c("India", "🇮🇳", "as"), c("South Africa", "🇿🇦", "af"), c("Argentina", "🇦🇷", "sa"), c("South Korea", "🇰🇷", "as"),
    c("Greece", "🇬🇷", "eu"), c("Jamaica", "🇯🇲", "na"), c("New Zealand", "🇳🇿", "oc"), c("Nigeria", "🇳🇬", "af"),
    c("Switzerland", "🇨🇭", "eu"), c("Spain", "🇪🇸", "eu"),
)
/** Level V+: the rest (many are look-alikes of each other or of the famous ones). */
private val ffTierC = listOf(
    c("Ireland", "🇮🇪", "eu"), c("Ivory Coast", "🇨🇮", "af"), c("Indonesia", "🇮🇩", null), c("Monaco", "🇲🇨", "eu"),
    c("Poland", "🇵🇱", "eu"), c("Romania", "🇷🇴", "eu"), c("Chad", "🇹🇩", "af"), c("Netherlands", "🇳🇱", "eu"),
    c("Luxembourg", "🇱🇺", "eu"), c("Colombia", "🇨🇴", "sa"), c("Ecuador", "🇪🇨", "sa"), c("Venezuela", "🇻🇪", "sa"),
    c("Norway", "🇳🇴", "eu"), c("Iceland", "🇮🇸", "eu"), c("Denmark", "🇩🇰", "eu"), c("Sweden", "🇸🇪", "eu"),
    c("Finland", "🇫🇮", "eu"), c("Mali", "🇲🇱", "af"), c("Senegal", "🇸🇳", "af"), c("Guinea", "🇬🇳", "af"),
    c("Austria", "🇦🇹", "eu"), c("Peru", "🇵🇪", "sa"), c("Chile", "🇨🇱", "sa"), c("Belgium", "🇧🇪", "eu"),
    c("Hungary", "🇭🇺", "eu"), c("Bulgaria", "🇧🇬", "eu"), c("Ghana", "🇬🇭", "af"), c("Cameroon", "🇨🇲", "af"),
    c("Fiji", "🇫🇯", "oc"), c("Papua New Guinea", "🇵🇬", "oc"), c("Samoa", "🇼🇸", "oc"), c("Thailand", "🇹🇭", "as"),
    c("Vietnam", "🇻🇳", "as"), c("Bangladesh", "🇧🇩", "as"), c("Pakistan", "🇵🇰", "as"), c("Philippines", "🇵🇭", "as"),
    c("Cuba", "🇨🇺", "na"), c("Honduras", "🇭🇳", "na"), c("Guatemala", "🇬🇹", "na"), c("Uruguay", "🇺🇾", "sa"),
    c("Bolivia", "🇧🇴", "sa"), c("Morocco", "🇲🇦", "af"), c("Ethiopia", "🇪🇹", "af"),
    c("Egypt", "🇪🇬", null),     // Sinai is in Asia: a name/capital flag only, never in a continent round
)
private val ffAll = ffTierA + ffTierB + ffTierC
private fun ffFind(n: String): FFCountry = ffAll.first { it.name == n }

/** Every flag Flag Festival can show (for the flag check). */
internal val ffFlagISOs: List<String> get() = ffAll.mapNotNull { LHFlags.iso(it.flag) }

/** Flags that are easy to mix up. */
private val ffLookalikes: List<List<String>> = listOf(
    listOf("Ireland", "Italy", "Ivory Coast", "Mexico"), listOf("Indonesia", "Poland", "Austria"),
    listOf("Romania", "Belgium", "Mali"), listOf("Netherlands", "Luxembourg", "France"),
    listOf("Australia", "New Zealand", "United Kingdom", "Fiji"), listOf("Colombia", "Ecuador", "Venezuela"),
    listOf("Norway", "Iceland", "Denmark", "Sweden", "Finland"), listOf("Mali", "Senegal", "Guinea", "Cameroon", "Ghana"),
    listOf("Austria", "Peru", "Canada"), listOf("Germany", "Belgium", "Hungary", "Bulgaria"),
    listOf("Japan", "Bangladesh", "South Korea"), listOf("Chile", "Cuba", "United States"),
    listOf("Honduras", "Guatemala", "Argentina", "Uruguay"),
)

/** Flags that are practically identical: never on screen together. */
private val ffTwins: List<Set<String>> = listOf(setOf("Monaco", "Indonesia"), setOf("Chad", "Romania"))
private fun ffClashes(a: FFCountry, b: FFCountry): Boolean = ffTwins.any { a.name in it && b.name in it && a.name != b.name }
/** Drop any flag whose twin is already kept (earlier entries win, so a target listed first stays). */
private fun ffNoTwins(list: List<FFCountry>): List<FFCountry> {
    val kept = ArrayList<FFCountry>()
    for (x in list) if (kept.none { ffClashes(it, x) }) kept.add(x)
    return kept
}

private enum class FFMode { match, named, continent, capital }

/** Capitals asked in CAPITAL rounds (only countries with one clear, official capital city). */
private val ffCapitals: Map<String, String> = mapOf(
    "Japan" to "Tokyo", "Canada" to "Ottawa", "Brazil" to "Brasília", "United States" to "Washington, D.C.",
    "United Kingdom" to "London", "Kenya" to "Nairobi", "Australia" to "Canberra", "China" to "Beijing",
    "France" to "Paris", "Italy" to "Rome", "Germany" to "Berlin", "Mexico" to "Mexico City", "India" to "New Delhi",
    "Argentina" to "Buenos Aires", "South Korea" to "Seoul", "Greece" to "Athens", "Jamaica" to "Kingston",
    "New Zealand" to "Wellington", "Nigeria" to "Abuja", "Spain" to "Madrid", "Ireland" to "Dublin", "Norway" to "Oslo",
    "Sweden" to "Stockholm", "Poland" to "Warsaw", "Peru" to "Lima", "Chile" to "Santiago", "Thailand" to "Bangkok",
    "Vietnam" to "Hanoi", "Cuba" to "Havana", "Austria" to "Vienna", "Hungary" to "Budapest", "Denmark" to "Copenhagen",
    "Finland" to "Helsinki", "Iceland" to "Reykjavík", "Colombia" to "Bogotá", "Ghana" to "Accra", "Morocco" to "Rabat",
    "Ethiopia" to "Addis Ababa", "Philippines" to "Manila", "Pakistan" to "Islamabad", "Bangladesh" to "Dhaka",
    "Belgium" to "Brussels", "Romania" to "Bucharest", "Bulgaria" to "Sofia", "Uruguay" to "Montevideo",
    "Venezuela" to "Caracas", "Ecuador" to "Quito", "Fiji" to "Suva", "Egypt" to "Cairo",
)

/** What to pop right now, and which flags may float meanwhile. */
private data class FFTarget(
    val mode: FFMode,
    val country: FFCountry?,       // match / name
    val cont: String?,             // continent
    val rings: Boolean,            // bubbles ringed in continent colours
    val kinds: List<FFCountry>,    // what may float (always includes right answers)
) {
    fun isRight(x: FFCountry): Boolean = if (mode == FFMode.continent) x.cont == cont else x.name == country?.name
    val capital: String get() = country?.let { ffCapitals[it.name] } ?: ""
}

/** `kind` 0…6 (see the header); `n` = how many different flags float. */
private fun ffTarget(kind: Int, n: Int = 4, avoid: String?): FFTarget {
    fun pick(pool: List<FFCountry>): FFCountry {
        var t = pool.dicePick()!!
        for (i in 0 until 8) if (t.name == avoid) t = pool.dicePick()!!
        return t
    }
    fun others(pool: List<FFCountry>, not: FFCountry, n: Int): List<FFCountry> =
        ffNoTwins(listOf(not) + pool.filter { it.name != not.name }.diceShuffled()).drop(1).take(n)
    /** Distractors for the early rounds: never one of the target's look-alikes. */
    fun unlike(pool: List<FFCountry>, not: FFCountry, n: Int): List<FFCountry> {
        val mates = ffLookalikes.filter { not.name in it }.flatten().toSet()
        return others(pool.filter { it.name !in mates }, not, n)
    }
    fun continent(pool: List<FFCountry>, rings: Boolean): FFTarget {
        val usable = pool.filter { it.cont != null }
        // sorted, as on iOS (whose Set order changes from launch to launch)
        val k = usable.mapNotNull { it.cont }.toSet().toList().sorted().dicePick()!!
        val right = ffNoTwins(usable.filter { it.cont == k }.diceShuffled()).take(2)
        val wrong = ffNoTwins(right + usable.filter { it.cont != k }.diceShuffled()).drop(right.size).take(3)
        return FFTarget(FFMode.continent, null, k, rings, right + wrong)
    }
    fun lookalike(): FFTarget {
        val g = ffLookalikes.dicePick()!!.map(::ffFind)
        val t = pick(g)
        return FFTarget(FFMode.named, t, null, false, listOf(t) + others(g, t, 3))
    }
    return when (kind) {
        0 -> { val t = pick(ffTierA); FFTarget(FFMode.match, t, null, true, listOf(t) + unlike(ffTierA, t, max(2, n - 1))) }
        1 -> { val t = pick(ffTierA); FFTarget(FFMode.named, t, null, true, listOf(t) + unlike(ffTierA, t, max(2, n - 1))) }
        2 -> { val pool = ffTierA + ffTierB; val t = pick(pool); FFTarget(FFMode.named, t, null, true, listOf(t) + unlike(pool, t, n - 1)) }
        3 -> continent(ffTierA + ffTierB, true)
        4 -> continent(ffAll, false)
        5 -> lookalike()
        else -> {
            val pool = ffAll.filter { ffCapitals[it.name] != null }
            val t = pick(pool)
            FFTarget(FFMode.capital, t, null, false, listOf(t) + others(ffAll, t, n - 1))
        }
    }
}

// MARK: - Engine

private class FFBubble(
    var x: Float, var y: Float, val r: Float, var vx: Float, var phase: Float,
    val country: FFCountry,
    val hex: Int,                 // its own colour — never a clue, except in coloured continent rounds
    var pop: Float = 0f,          // > 0 while popping (good)
    var burst: Float = 0f,        // > 0 while bursting (wrong)
)
private class FFFloater(var x: Float, var y: Float, val text: String, var life: Float, val hex: Int)
private class FFSpark(var x: Float, var y: Float, var vx: Float, var vy: Float, var life: Float, val glyph: String)

private val ffBalloonHexes = listOf(0xe0684f, 0xf5c542, 0x63b96b, 0x4fa6cf, 0xa96fd6, 0xe8973a, 0xff8fb1)

private class FlagFrenzyModel : ArcadeModel(GameID.flagFrenzy.rawValue) {
    var target by mutableStateOf(ffTarget(0, avoid = null))
    var note by mutableStateOf<String?>(null)

    val bubbles = ArrayList<FFBubble>()
    private val floaters = ArrayList<FFFloater>()
    private val sparks = ArrayList<FFSpark>()
    private var area = Size.Zero
    private var lastTick: Double? = null
    private var spawnAcc = 0.0
    private var glowUntil = 0.0
    private var noteToken = 0
    private var slipOwed = false

    /** About 75 s a level for a child: ~4 s an answer at I → 3.5 s by VI: 15 at I (60 s), then 20 (~70–80 s). */
    override fun perLevel(level: Int): Int = if (level == 1) 15 else 20

    // Pace, all smooth in `d`: rise speed (pt/s), seconds between spawns, most balloons at once, radius.
    private val speed: Float get() = (ramp(55.0, 115.0, to = 9.5) / timeScale).toFloat()
    private val spawnEvery: Double get() = paced(ramp(1.9, 0.85, to = 9.0))
    private val maxBubbles: Int get() = rampInt(3, 9, to = 8.0)
    private val radius: Float get() = ramp(58.0, 44.0, to = 6.0).toFloat()

    private fun nextTarget(avoid: String?): FFTarget {
        var kind = tier(listOf(1.0, 1.6, 2.6, 4.5, 5.5, 6.5, 7.5))
        // Matching a flag to the same picture is Gradus I practice only.
        if (kind == 0 && d >= 2) kind = 1
        val t = ffTarget(kind, rampInt(3, 5, to = 6.0), avoid)
        // Younger players hear name calls read out (they may not read "Kenya" yet).
        if (t.mode == FFMode.named && d < 3.5) t.country?.let { LibraryVoice.say("Find the flag of ${it.name}!") }
        return t
    }

    override fun onBegin() {
        bubbles.clear(); floaters.clear(); sparks.clear(); note = null
        lastTick = null; spawnAcc = 0.0; glowUntil = 0.0
        target = nextTarget(null)
    }

    // MARK: Simulation (runs inside the Canvas; touches no snapshot state)

    fun advance(date: Double, size: Size) {
        this.area = size
        val prev = lastTick
        if (prev == null) { lastTick = date; seed(); return }
        lastTick = date
        val dt = min(max(date - prev, 0.0), 0.05)
        if (phase != Phase.playing) return
        // The autoplayer pops on the game's own clock (see `botReady`).
        botEvery?.let { every ->
            botClock += dt
            if (botClock >= every) {
                botClock -= every
                val c = kotlin.random.Random.nextDouble() < botAccuracy
                com.timpsonlyceum.ludus.core.Main.async { botAct(c) }   // after the draw pass
            }
        }
        val dtf = dt.toFloat()

        spawnAcc += dt
        if (spawnAcc >= spawnEvery) {
            spawnAcc = 0.0
            if (bubbles.count { it.pop == 0f && it.burst == 0f } < maxBubbles) spawnOne()
        }
        // Keep a right answer findable: if none is low enough to tap, launch one now.
        val t = target
        val live = bubbles.filter { it.pop == 0f && it.burst == 0f }
        if (live.none { t.isRight(it.country) && it.y > size.height * 0.35f }) {
            spawn(ffPick(t.kinds.filter(t::isRight))!!)
        }

        for (i in bubbles.indices.reversed()) {
            val b = bubbles[i]
            if (b.pop > 0) { b.pop += dtf * 5; if (b.pop >= 1) bubbles.removeAt(i); continue }
            if (b.burst > 0) { b.burst += dtf * 1.4f; if (b.burst >= 1) bubbles.removeAt(i); continue }
            b.phase += dtf * 2
            b.y -= speed * dtf
            b.x += b.vx * dtf + sin(b.phase) * 0.35f
            val r = b.r
            if (b.x < r) { b.x = r; b.vx = abs(b.vx) }
            if (b.x > size.width - r) { b.x = size.width - r; b.vx = -abs(b.vx) }
            if (b.y < -r) bubbles.removeAt(i)      // escaped: no penalty
        }
        // Balloons that drift into each other ease apart, so every flag stays readable and tappable.
        val liveIdx = bubbles.indices.filter { bubbles[it].pop == 0f && bubbles[it].burst == 0f }
        for ((n, i) in liveIdx.withIndex()) {
            for (j in liveIdx.subList(n + 1, liveIdx.size)) {
                val bi = bubbles[i]; val bj = bubbles[j]
                val dx = bj.x - bi.x
                val dy = bj.y - bi.y
                val gap = bi.r + bj.r + 6
                val dist = max(0.5f, hypot(dx * 1.1f, dy * 0.8f))   // balloons are taller than wide (+ string)
                if (dist >= gap) continue
                val k = (gap - dist) * min(1f, dtf * 4) / dist
                val ux = if (dx == 0f) 1f else dx
                bi.x -= ux * k * 0.5f; bj.x += ux * k * 0.5f
                bi.y -= dy * k * 0.3f; bj.y += dy * k * 0.3f
            }
        }
        for (b in bubbles) b.x = min(max(b.x, b.r), size.width - b.r)
        for (i in sparks.indices.reversed()) {
            val s = sparks[i]
            s.life -= dtf * 1.6f
            if (s.life <= 0) { sparks.removeAt(i); continue }
            s.x += s.vx * dtf; s.y += s.vy * dtf
            s.vy += 300 * dtf
        }
        for (i in floaters.indices.reversed()) {
            val f = floaters[i]
            f.life -= dtf * 0.8f
            f.y -= 30 * dtf
            if (f.life <= 0) floaters.removeAt(i)
        }
    }

    private fun seed() {
        if (area.width <= 0) return
        val t = target
        val rights = t.kinds.filter(t::isRight)
        spawn(ffPick(rights)!!, area.height * 0.62f)
        for (k in 0 until 2) spawnOne(area.height * (0.78f + k * 0.14f))
    }

    private fun spawnOne(y: Float? = null) {
        // About a third of spawns are a right answer.
        val t = target
        val rights = t.kinds.filter(t::isRight)
        val wrongs = t.kinds.filter { !t.isRight(it) }
        val pick = if (LudusDice.spawnUnit() < 0.33 || wrongs.isEmpty()) ffPick(rights)!! else ffPick(wrongs)!!
        spawn(pick, y)
    }

    /** The launch picks (LudusDice's spawn sequence: seeded under LUDUS_SEED, the same balloons in
     *  the same order as iOS; else system random). */
    private fun rnd(a: Float, b: Float): Float = if (b > a) a + LudusDice.spawnUnit().toFloat() * (b - a) else a
    private fun <T> ffPick(a: List<T>): T? = if (a.isEmpty()) null else a[LudusDice.spawnBelow(a.size)]

    private var spawnCount = 0

    private fun spawn(country: FFCountry, y: Float? = null) {
        if (area.width <= 0) return
        // LUDUS_PACE: each launch numbered, on the game's own clock, so a capture can freeze both
        // platforms on the same launch (LUDUS_FREEZE=[FF] spawn) with the same pieces in the air.
        if (com.timpsonlyceum.ludus.core.LudusDebug.isDebug && com.timpsonlyceum.ludus.core.LudusDebug.has("LUDUS_PACE")) {
            spawnCount += 1; com.timpsonlyceum.ludus.core.LudusDebug.log("[FF] spawn $spawnCount")
        }
        val r = radius
        // Spread out: try a few x positions and keep the one farthest from nearby bubbles.
        var best = rnd(r, area.width - r)
        var bestGap = -1f
        for (i in 0 until 6) {
            val x = rnd(r, area.width - r)
            val gap = bubbles.filter { it.y > area.height * 0.6f }.minOfOrNull { abs(it.x - x) } ?: Float.POSITIVE_INFINITY
            if (gap > bestGap) { best = x; bestGap = gap }
        }
        bubbles.add(FFBubble(best, y ?: (area.height + r), r, rnd(-12f, 12f), rnd(0f, 6.28f), country, ffPick(ffBalloonHexes)!!))
    }

    // MARK: Input

    fun tap(p: Offset) {
        if (phase != Phase.playing || dying) return
        // Overlapping balloons: the one whose middle is nearest the finger wins.
        fun dist(b: FFBubble) = hypot(p.x - b.x, (p.y - b.y) * 0.85f)
        val b = bubbles.filter { it.pop == 0f && it.burst == 0f && dist(it) <= it.r + 10 }.minByOrNull(::dist) ?: return
        val t = target
        if (t.isRight(b.country)) {
            b.pop = 0.001f
            for (k in 0 until (if (LudusMotion.reduced) 0 else 14)) {   // Reduce Motion: the pop fades, no confetti
                val a = k / 14.0 * 2 * PI + Random.nextDouble(0.0, 0.3)
                val v = Random.nextDouble(120.0, 220.0)
                sparks.add(FFSpark(b.x, b.y, (cos(a) * v).toFloat(), (sin(a) * v - 80).toFloat(), 1f, ""))
            }
            val label = if (t.mode == FFMode.capital) "${t.capital} → ${b.country.name}" else b.country.name
            floaters.add(FFFloater(b.x, b.y - b.r - 8, "✓ $label", 1.2f, 0xffffff))
            hit()
            Sfx.play(SfxKind.pop)
            target = nextTarget(b.country.name)
            retireAmbiguous()
        } else {
            b.burst = 0.001f
            floaters.add(FFFloater(b.x, b.y - b.r - 10, "× ${b.country.flag} ${b.country.name}", 1.6f, Lu.coral))
            glowUntil = Main.now() + 1.8
            val why = when (t.mode) {
                FFMode.continent -> {
                    val k = b.country.cont?.let { ffConts[it] }
                    k?.let { "${b.country.name} is in ${it.icon} ${it.name}" } ?: "${b.country.name} isn't in ${ffConts[t.cont!!]!!.name}"
                }
                FFMode.capital -> "That's ${b.country.name}. ${t.capital} is in ${t.country!!.name}!"
                else -> "That's ${b.country.name} — find the glowing one!"
            }
            say(why)
            miss(delay = 1.6)
        }
    }

    /** Balloons from the last call keep floating, but not ones the NEW call can't judge fairly. */
    private fun retireAmbiguous() {
        val t = target
        val rights = t.kinds.filter(t::isRight)
        // Early (ringed) flag rounds also clear the target's look-alikes, as their deal does.
        val mates: Set<String> = if (t.rings && t.mode != FFMode.continent)
            ffLookalikes.filter { (t.country?.name ?: "") in it }.flatten().toSet() - setOf(t.country?.name ?: "")
        else emptySet()
        for (b in bubbles) {
            if (b.pop != 0f || b.burst != 0f) continue
            val c = b.country
            if (c.name in mates) { b.pop = 0.001f; continue }
            val twinNotInCall = ffTwins.any { c.name in it } && c !in t.kinds
            if ((t.mode == FFMode.continent && (c.cont == null || twinNotInCall)) || rights.any { ffClashes(it, c) }) {
                b.pop = 0.001f
            }
        }
    }

    private fun say(s: String) {
        noteToken += 1
        val tk = noteToken
        note = s
        Main.after(2.2) { if (noteToken == tk) note = null }
    }

    /** DEBUG autoplayer: it acts from [advance] on the balloons' own clock, not on the shell's
     *  wall-clock timer, so a bot run pops the same balloons at the same moments on every device
     *  (and on iOS), however smoothly the frames come. */
    override val botReady: Boolean get() = false
    private val botAccuracy = com.timpsonlyceum.ludus.core.LudusDebug.double("LUDUS_BOT") ?: 1.0
    private val botEvery: Double? = if (com.timpsonlyceum.ludus.core.LudusDebug.isDebug && com.timpsonlyceum.ludus.core.LudusDebug.double("LUDUS_BOT") != null)
        (com.timpsonlyceum.ludus.core.LudusDebug.double("LUDUS_BOT_EVERY") ?: 1.2) else null
    private var botClock = 0.0

    override fun botAct(correct: Boolean) {
        val t = target
        val tappable = bubbles.filter { it.pop == 0f && it.burst == 0f && it.y > area.height * 0.3f && it.y < area.height - 30 }
        // Like a child, it only slips when there's a choice to make.
        if (tappable.none { t.isRight(it.country) }) return
        // A slip with no wrong balloon in reach is owed, not dropped: paid on the next tick that has one.
        if (!correct) slipOwed = true
        val wrong = tappable.filter { !t.isRight(it.country) }
        val choice: FFBubble? = if (slipOwed && wrong.isNotEmpty()) { slipOwed = false; wrong.botPick()!! }
        else if (correct) tappable.filter { t.isRight(it.country) }.botPick()
        else null
        choice?.let { tap(Offset(it.x, it.y)) }
    }

    // MARK: Drawing

    fun render(ds: DrawScope, measurer: TextMeasurer, now: Double) = with(ds) {
        val glow = now < glowUntil
        val t = now
        val tg = target
        for (b in bubbles) {
            var r = b.r
            var alpha = 1f
            var dx = 0f
            var squash = 1f
            if (b.pop > 0) { r *= 1 + b.pop * 0.6f; alpha = 1 - b.pop }
            if (b.burst > 0) { dx = LudusMotion.shake(sin(b.burst * 40) * 8 * (1 - b.burst)); alpha = 1 - b.burst * b.burst; squash = 1 - b.burst * 0.35f }
            alpha *= min(1f, max(0f, (b.y - 190) / 130))      // fade out under the banner
            if (alpha <= 0f) continue
            val cx = b.x + dx
            val cy = b.y
            val w = r * 1.84f * squash
            val h = r * 2.16f * squash
            val body = rectXYWH(cx - w / 2, cy - h / 2, w, h)
            // Only a coloured continent round paints balloons by continent (the colour is that round's help).
            val hex = if (tg.mode == FFMode.continent && tg.rings) (b.country.cont?.let { ffConts[it]?.tint } ?: Lu.line) else b.hex
            // string
            val s = Path().apply {
                moveTo(cx, body.bottom + 4)
                for (k in 1..6) {
                    val yy = body.bottom + 4 + k * r * 0.22f
                    lineTo(cx + sin(t.toFloat() * 3 + b.phase + k) * 4, yy)
                }
            }
            drawPath(s, Color.White.opacity(0.75f), alpha = alpha, style = Stroke(1.3f))
            val rightGlow = glow && b.pop == 0f && b.burst == 0f && tg.isRight(b.country)
            if (rightGlow) {
                val pulse = 0.5 + 0.5 * sin(t * 10)
                val g = body.insetBy(-12f, -12f)
                drawOval(colorHex(Lu.gold).opacity(0.7f), g.topLeft, g.size, alpha = alpha * (0.5f + 0.5f * pulse.toFloat()))
            }
            // knot
            val knot = Path().apply {
                moveTo(cx - 6, body.bottom + 6); lineTo(cx + 6, body.bottom + 6); lineTo(cx, body.bottom - 2); close()
            }
            drawPath(knot, colorHex(hex).opacity(0.9f), alpha = alpha)
            // balloon body
            val gr = h * 0.8f
            drawOval(Brush.radialGradient(0f to colorHex(hex).opacity(0.8f), (2f / gr) to colorHex(hex).opacity(0.8f),
                ((2f + (gr - 2f) / 2) / gr) to colorHex(hex), 1f to colorHex(hex).opacity(0.85f),
                center = Offset(cx - w * 0.2f, cy - h * 0.25f), radius = gr), body.topLeft, body.size, alpha = alpha)
            drawOval(Color.Black.opacity(0.18f), body.topLeft, body.size, alpha = alpha, style = Stroke(1.5f))
            // flag patch
            val pr = r * 0.66f
            drawOval(colorHex(0xfffaf0), Offset(cx - pr, cy - pr - h * 0.04f), Size(pr * 2, pr * 2), alpha = alpha)
            val fs = r * 1.05f
            LHFlags.iso(b.country.flag)?.let { iso ->
                if (alpha >= 0.999f) LHFlags.draw(this, iso, rectXYWH(cx - fs * 0.625f, cy - h * 0.04f - fs * 0.5f, fs * 1.25f, fs))
                else {
                    // (A layer, so the flag fades with its balloon.)
                    drawContext.canvas.saveLayer(Rect(cx - fs, cy - fs, cx + fs, cy + fs),
                        androidx.compose.ui.graphics.Paint().apply { this.alpha = alpha })
                    LHFlags.draw(this, iso, rectXYWH(cx - fs * 0.625f, cy - h * 0.04f - fs * 0.5f, fs * 1.25f, fs))
                    drawContext.canvas.restore()
                }
            }
            // shine
            drawOval(Color.White.opacity(0.55f), Offset(cx - w * 0.36f, cy - h * 0.38f), Size(w * 0.16f, h * 0.22f), alpha = alpha)
            // After a miss the right balloon glows AND wears a ✓ (not colour alone).
            if (rightGlow) {
                val m = max(22f, r * 0.62f)
                val c = Offset(cx + w * 0.42f, cy - h * 0.36f)
                drawCircle(Color.White, m / 2, c, alpha = alpha)
                drawCircle(colorHex(AnswerVerdict.right.fill), m / 2 - m * 0.09f, c, alpha = alpha)
                drawCheck(c, m * 0.5f, alpha)
            }
        }
        for (s in sparks) {
            val a = max(0f, s.life).coerceAtMost(1f)
            if (s.glyph.isEmpty()) {
                val hex = ffBalloonHexes[abs(s.vx).toInt() % ffBalloonHexes.size]
                rotate(((s.life * 9 + s.vx) * 180 / PI).toFloat(), Offset(s.x, s.y)) {
                    drawRect(colorHex(hex), Offset(s.x - 4, s.y - 2.5f), Size(8f, 5f), alpha = a)
                }
            }
        }
        for (f in floaters) {
            val a = min(1f, max(0f, f.life))
            val style = luFont(20f).copy(color = colorHex(f.hex))
            // One layout sizes the pill AND is drawn in it: the tag can never outgrow its pill.
            val lay = LHFlags.layout(measurer, f.text, style)
            val m = Size(lay.size.width.toFloat(), lay.size.height.toFloat())
            val half = m.width / 2 + 10
            val p = Offset(min(max(f.x, half + 8), area.width - half - 8), f.y)   // a margin from the edge
            drawRoundRect(Color.Black.opacity(0.45f), Offset(p.x - half, p.y - m.height / 2 - 4), Size(half * 2, m.height + 8),
                CornerRadius(10f), alpha = a)
            LHFlags.drawLayout(this, lay, f.text, p, alpha = a)
        }
    }

    companion object {
        /** Every target has at least one right flag among its kinds, and (except continent rounds)
         *  exactly one; continent rounds never use a two-continent country; no flag or name twice. */
        fun selfCheck() {
            val problems = ArrayList<String>()
            if (ffAll.map { it.name }.toSet().size != ffAll.size || ffAll.map { it.flag }.toSet().size != ffAll.size) problems.add("duplicate")
            for (g in ffLookalikes) for (n in g) if (ffAll.none { it.name == n }) problems.add("lookalike $n")
            for (n in ffCapitals.keys) if (ffAll.none { it.name == n }) problems.add("capital $n has no flag")
            for (lv in 0..6) {
                repeat(300) {
                    val t = ffTarget(lv, Random.nextInt(3, 6), null)
                    val right = t.kinds.count(t::isRight)
                    if (right < 1) problems.add("no right flag at $lv")
                    for (a in t.kinds) for (b in t.kinds) if (ffClashes(a, b)) problems.add("twin flags together at $lv")
                    if (t.mode != FFMode.continent) { if (right != 1) problems.add("two right flags at $lv") }
                    else if (!(t.kinds.all { it.cont != null } && right < t.kinds.size)) problems.add("bad continent round")
                }
            }
            if (problems.isEmpty()) LudusDebug.log("SELFCHECK flagFrenzy OK")
            else LudusDebug.log("SELFCHECK FAIL flagFrenzy: ${problems.toSet().take(6)}")
        }
    }
}

/** A heavy white check mark centred at `c`, `g` points tall (SF "checkmark", black weight). */
internal fun DrawScope.drawCheck(c: Offset, g: Float, alpha: Float = 1f, color: Color = Color.White) {
    val w = g * 1.12f
    val h = g * 1.08f
    val x = c.x - w / 2
    val y = c.y - h / 2
    val p = Path().apply { moveTo(x + w * 0.2f, y + h * 0.54f); lineTo(x + w * 0.42f, y + h * 0.76f); lineTo(x + w * 0.82f, y + h * 0.24f) }
    drawPath(p, color, alpha = alpha, style = Stroke(minOf(w, h) * 0.17f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

// MARK: - View

@Composable
fun FlagFrenzyView(onClose: () -> Unit) {
    val model = remember { FlagFrenzyModel() }
    ArcadeShell(
        model, GameID.flagFrenzy.spec ?: GameSpec("Flag Festival", "", "", GameID.flagFrenzy),
        accent = Lu.sky, onClose = onClose,
        backdrop = { FFFestival(paused = model.phase != ArcadeModel.Phase.playing) },
    ) {
        Box(Modifier.fillMaxSize()) {
            val time = rememberGameTime(model.phase)
            val measurer = rememberTextMeasurer()
            val density = LocalDensity.current.density
            PtCanvas(
                // (Runs on under the gesture bar, as on iOS: the balloons rise from the screen's edge.)
                Modifier.fillMaxSize().bottomBleed()
                    .semantics { contentDescription = "Flag balloons rising. Tap the balloon the banner calls." }
                    .pointerInput(Unit) { detectTapGestures { o -> model.tap(Offset(o.x / density, o.y / density)) } },
            ) { sz ->
                val now = time.value
                model.advance(now, sz)
                model.render(this, measurer, now)
            }
            Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
                HUDSpace(58f)
                FFBanner(model.target, model.note, model.combo)
            }
        }
    }
    LaunchedEffect(Unit) {
        if (LudusDebug.has("LUDUS_SELFCHECK")) {
            FlagFrenzyModel.selfCheck()
            LHFlags.selfCheck(ffFlagISOs + pbFlagISOs)
        }
    }
    if (LudusDebug.has("LUDUS_LH_FLAGS")) LHFlagGallery()
}

/** The herald's banner: a cloth pennant hung from a rope of bunting. */
@Composable
private fun FFBanner(target: FFTarget, note: String?, combo: Int) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // A new call swaps in at once (the old one is gone the same frame) and pops up from slightly small.
        key(target) {
            val pop = remember { Animatable(0f) }
            LaunchedEffect(Unit) { pop.animateTo(1f, swiftSpring(0.35, 0.7)) }
            val reduced = LudusMotion.reduced
            Column(
                Modifier.fillMaxWidth()
                    .graphicsLayer {
                        if (reduced) alpha = pop.value.coerceIn(0f, 1f)
                        else { val s = 0.85f + 0.15f * pop.value; scaleX = s; scaleY = s }
                    }
                    .dropShadow(FFPennantShape, Color.Black.opacity(0.35f), 6.dp, 0.dp, 3.dp)
                    .drawBehind {
                        val p = ffPennant(size, density)
                        drawPath(p, Brush.verticalGradient(listOf(colorHex(0xfbf0d6), colorHex(0xefdcb2))))
                        drawPath(p, colorHex(0x9c7b33), style = Stroke(2.dp.toPx()))
                    }
                    .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                when (target.mode) {
                    FFMode.match -> {
                        Caption("POP THIS FLAG")
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            LHFlag(target.country!!.flag, 54f)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                LuText(target.country.name, luSerif(22f, FontWeight.Black), colorHex(lhInk), maxLines = 1, minimumScaleFactor = 0.7f)
                                Chip(target.country.cont)
                            }
                        }
                    }
                    FFMode.named -> {
                        Caption("FIND THE FLAG OF")
                        LuText(target.country!!.name, luSerif(30f, FontWeight.Black), colorHex(lhInk), maxLines = 1, minimumScaleFactor = 0.7f)
                        if (target.rings) Chip(target.country.cont)
                    }
                    FFMode.continent -> {
                        Caption("POP A FLAG FROM")
                        val k = ffConts[target.cont!!]!!
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            LuText(k.icon, sysFont(38f))
                            LuText(k.name, luSerif(28f, FontWeight.Black), colorHex(lhInk), maxLines = 1, minimumScaleFactor = 0.7f)
                            if (target.rings) Box(Modifier.size(18.dp).drawBehind { drawCircle(colorHex(k.tint)) })
                        }
                    }
                    FFMode.capital -> {
                        Caption("WHOSE CAPITAL CITY IS")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            LuText("🏛️", sysFont(30f))
                            LuText(target.capital, luSerif(28f, FontWeight.Black), colorHex(lhInk), maxLines = 1, minimumScaleFactor = 0.7f)
                        }
                    }
                }
            }
        }
        Box(Modifier.height(40.dp), contentAlignment = Alignment.Center) {
            if (note != null) {
                key(note) {
                    val s = remember { Animatable(0.7f) }
                    LaunchedEffect(Unit) { s.animateTo(1f, swiftSpring(0.3, 0.6)) }
                    // iOS's 40-pt slot keeps the lesson on one line, shrunk to fit (it never wraps there).
                    LuText(note, luFont(17f, Heavy), colorHex(Lu.inkDark), align = TextAlign.Center, minimumScaleFactor = 0.7f, maxLines = 1,
                        modifier = Modifier.graphicsLayer { scaleX = s.value; scaleY = s.value }
                            .drawBehind { drawRoundRect(colorHex(Lu.gold), cornerRadius = CornerRadius(size.height / 2)) }
                            .padding(horizontal = 14.dp, vertical = 8.dp))
                }
            } else if (combo >= 2) {
                key(combo) {
                    val s = remember { Animatable(1.3f) }
                    LaunchedEffect(Unit) { s.animateTo(1f, swiftSpring(0.3, 0.5)) }
                    val density = LocalDensity.current.density
                    LuText("COMBO ×$combo!", luFont(18f).shadow(Color.Black.opacity(0.5f), 2f, 0f, 0f, density), Color.White,
                        modifier = Modifier.graphicsLayer { scaleX = s.value; scaleY = s.value })
                }
            }
        }
    }
}

@Composable
private fun Caption(s: String) = LuText(s, luFont(13f, Heavy).tracking(2f), colorHex(lhInkSoft))

@Composable
private fun Chip(cont: String?) {
    val k = cont?.let { ffConts[it] } ?: return
    Row(
        Modifier.drawBehind { drawRoundRect(colorHex(k.tint), cornerRadius = CornerRadius(size.height / 2)) }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        LuText(k.icon, sysFont(16f))
        LuText(k.name, luFont(13f, Heavy), colorHex(Lu.inkDark))
    }
}

/** A banner with a swallow-tail notch along the bottom edge (`pt` = px per point). */
private fun ffPennant(s: Size, pt: Float): Path = Path().apply {
    val r = Rect(0f, 0f, s.width, s.height)
    moveTo(r.left + 8 * pt, r.top)
    lineTo(r.right - 8 * pt, r.top)
    quadraticTo(r.right, r.top, r.right, r.top + 8 * pt)
    lineTo(r.right, r.bottom)
    lineTo(r.center.x + 22 * pt, r.bottom - 8 * pt)
    lineTo(r.center.x, r.bottom)
    lineTo(r.center.x - 22 * pt, r.bottom - 8 * pt)
    lineTo(r.left, r.bottom)
    lineTo(r.left, r.top + 8 * pt)
    quadraticTo(r.left, r.top, r.left + 8 * pt, r.top)
    close()
}
private val FFPennantShape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(ffPennant(size, density.density))
}

/** Festival dusk over the harbour town: a warm sky, a low sun, bunting, rooftops and the Pharos.
 *  Drawn once; the drifting clouds and the beacon's flicker are ambient sprites. */
@Composable
private fun FFFestival(paused: Boolean) {
    val cloud = remember {
        AmbientArt(Size(110f, 56f)) { size ->
            val ox = size.width / 2 - 25
            val oy = size.height / 2      // the puff group's anchor
            for ((dx, dy, rr) in listOf(Triple(0f, 0f, 22f), Triple(24f, -8f, 28f), Triple(52f, 0f, 20f), Triple(26f, 8f, 26f))) {
                drawOval(colorHex(0xffe9d6).opacity(0.35f), Offset(ox + dx - rr, oy + dy - rr * 0.6f), Size(rr * 2, rr * 1.2f))
            }
        }
    }
    val beaconGlow = remember { AmbientArt(Size(52f, 52f)) { s -> drawOval(colorHex(0xffd27a).opacity(0.45f), Offset(s.width / 2 - 22, s.height / 2 - 22), Size(44f, 44f)) } }
    val beaconCore = remember { AmbientArt(Size(14f, 20f)) { s -> drawOval(colorHex(0xfff1b8), Offset.Zero, s) } }
    // Where the play area starts (the bunting hangs just under the herald's banner).
    val dens = androidx.compose.ui.platform.LocalDensity.current
    val top = ludusSafeInsets.getTop(dens) / dens.density
    Box(Modifier.fillMaxSize()) {
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            val w = sz.width
            val h = sz.height
            drawRect(Brush.verticalGradient(listOf(colorHex(0x2b3a7a), colorHex(0x7a4f9a), colorHex(0xe9806a), colorHex(0xffc983)), 0f, h), size = sz)
            // Sun.
            val sc = Offset(w * 0.3f, h * 0.82f)
            drawCircle(colorHex(0xffe3a3).opacity(0.25f), 90f, sc)
            drawCircle(colorHex(0xffd27a), 46f, sc)
        }
        // Drifting clouds.
        AmbientLayer(Modifier.fillMaxSize(), fps = 24.0, paused = paused) { size ->
            val w = size.width
            val h = size.height
            (0 until 3).map { i ->
                val v = 6 + i * 4.0
                val span = w + 200.0
                AmbientSprite(cloud, Offset(0f, h * listOf(0.32f, 0.5f, 0.62f)[i]), tracks = listOf(
                    AmbientTrack("position.x", span / v) { t -> (t * v + i * 160.0) % span - 100 + 25 }))
            }
        }
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            val w = sz.width
            val h = sz.height
            // Rooftops + the Pharos silhouette.
            val base = h - 70
            val town = Path().apply {
                moveTo(0f, h)
                var x = 0f
                var i = 0
                val bws = floatArrayOf(46f, 34f, 58f, 40f, 52f)
                val bhs = floatArrayOf(40f, 62f, 34f, 70f, 48f)
                while (x < w) {
                    val bw = bws[i % 5]
                    val bh = bhs[i % 5]
                    lineTo(x, base - bh)
                    if (i % 3 == 1) lineTo(x + bw / 2, base - bh - 16)   // a gable
                    lineTo(x + bw, base - bh)
                    x += bw; i += 1
                }
                lineTo(w, h); close()
            }
            drawPath(town, colorHex(0x3a2350))
            val lx = w * 0.82f
            val tower = Path().apply {
                moveTo(lx - 22, base - 30); lineTo(lx - 12, base - 170); lineTo(lx + 12, base - 170); lineTo(lx + 22, base - 30); close()
            }
            drawPath(tower, colorHex(0x2c1a40))
            // Lit windows.
            for (k in 0 until 9) {
                val wx = ((k * 97) % 100) / 100f * w * 0.7f + 10
                drawRect(colorHex(0xffd27a).opacity(0.8f), Offset(wx, base - 22), Size(7f, 10f))
            }
            // Bunting across the top, hung from the play area's top just under the herald's banner.
            for (row in 0 until 2) {
                val y0 = top + 160f + h * row * 0.06f
                val rope = Path().apply { moveTo(-10f, y0); quadraticTo(w / 2, y0 + 40, w + 10, y0) }
                drawPath(rope, Color.White.opacity(0.5f), style = Stroke(1.2f))
                for (k in 0 until 12) {
                    val u = k / 11f
                    val px = -10 + (w + 20) * u
                    val py = y0 + 2 * (1 - u) * u * 40
                    val flag = Path().apply { moveTo(px - 8, py); lineTo(px + 8, py); lineTo(px, py + 16); close() }
                    drawPath(flag, colorHex(ffBalloonHexes[(k + row * 3) % ffBalloonHexes.size]).opacity(0.85f))
                }
            }
        }
        // The beacon on the Pharos: a flickering glow round its flame.
        AmbientLayer(Modifier.fillMaxSize(), fps = 24.0, paused = paused) { size ->
            val lx = size.width * 0.82f
            val base = size.height - 70
            listOf(
                AmbientSprite(beaconGlow, Offset(lx, base - 196), tracks = listOf(
                    AmbientTrack("transform.scale", 2 * PI / 11) { t -> 1 + 0.12 * sin(t * 11) })),
                AmbientSprite(beaconCore, Offset(lx, base - 186)),
            )
        }
    }
}

/** LUDUS_LH_FLAGS=1 (DEBUG): every flag the Lighthouse games can show, with its code (art review). */
@Composable
private fun LHFlagGallery() {
    val isos = remember { (LHAtlasRings.iso.values + ffFlagISOs + pbFlagISOs).toSortedSet().toList() }
    Box(Modifier.fillMaxSize().drawBehind { drawRect(colorHex(0xfbf0d6)) }) {
        LazyVerticalGrid(GridCells.Fixed(6), Modifier.fillMaxSize().padding(top = 40.dp, start = 6.dp, end = 6.dp)) {
            items(isos) { iso ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(2.dp)) {
                    LHFlag(String(Character.toChars(0x1F1E6 + (iso[0] - 'A'))) + String(Character.toChars(0x1F1E6 + (iso[1] - 'A'))), 40f)
                    LuText(iso, luFont(10f), colorHex(lhInk))
                }
            }
        }
    }
}
