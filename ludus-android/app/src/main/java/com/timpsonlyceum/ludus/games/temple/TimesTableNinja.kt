package com.timpsonlyceum.ludus.games.temple

import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.LudusDice
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotateRad
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.GameSpec
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.LibraryVoice
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.fullBleed
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luShade
import com.timpsonlyceum.ludus.core.measureTextPt
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.rememberGameTime
import com.timpsonlyceum.ludus.core.shadow
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// MARK: - Times Table Ninja  (Number Crunchers · slash)  — TimesTableNinjaView.swift
//
// Night in the villa's moonlit garden. Fruit — oranges, apples, plums, lemons, melons — is tossed
// up past the lanterns, each with a number on it. The banner names a times table ("Slice the 3s");
// swipe (or just tap) the fruit in that table: it splits into two halves and splashes juice. Slicing
// a wrong one (or a bomb) is a miss: the game says why ("7 is not in the 2s") and rings the fruit
// that IS right. Fruit that falls unsliced is fine — no penalty. The table changes every 3 slices
// (the fruit in the air puffs away so nothing changes meaning mid-flight). Each new table is said
// aloud ("Slice the threes!") and no fruit is thrown until that's done — the rush starts AFTER the
// child knows what to slice.
//
// Strand: skip counting → times tables → division facts. Tuned off `d` (GameKit):
//   • which table: `tier` over 2s → 5s → 10s → 3s → 4s → 6s → 7s → 8s → 9s → 11s → 12s → ÷ facts
//     ("Make 8": slice 56÷7). Each new table fades in; the older ones stay as review;
//   • the table's opening sequence is shown while it's new; counting dots for the 2s / 5s early on;
//   • products reach further (×5 → ×12); gravity, launch rate and double launches ramp up; bombs
//     fade in from ~IV; fruit shrinks a little.

private class TTNFruit(
    var x: Float, var y: Float, var vx: Float, var vy: Float, var r: Float,
    var spin: Float, var spinV: Float,
    val v: Int,                  // the number (or the quotient, for a ÷ fact)
    val label: String,           // what's written on it ("14", "56÷7")
    val bomb: Boolean,
    val kind: Int,               // which fruit it is
) {
    var pop = 0f                 // 0 alive; 0→1 while bursting (wrong ones)
    var fade = 0f                // 0 alive; 0→1 while puffing away (table changed)
    var glow = 0f                // seconds of "this one!" ring after a miss
    val alive: Boolean get() = pop == 0f && fade == 0f
}

/** A sliced half flying off. */
private class TTNHalf(var x: Float, var y: Float, var vx: Float, var vy: Float, var angle: Float, val spinV: Float, var r: Float,
                      val kind: Int, var life: Float)
private class TTNParticle(var x: Float, var y: Float, val vx: Float, var vy: Float, var life: Float, val r: Float, val hex: Int)
private class TTNSplat(var x: Float, var y: Float, val r: Float, val hex: Int, var life: Float)
private class TTNFloater(var x: Float, var y: Float, val text: String, var life: Float, val hex: Int, val size: Float)
private class TTNBladePoint(val p: Offset, var life: Float)

/** Skin / flesh colours of the fruit kinds: orange, apple, plum, lemon, lime, peach. */
private val ttnSkins: List<Pair<Int, Int>> = listOf(
    0xf28c28 to 0xffc56b, 0xd8342c to 0xfbeed0, 0x7b3fa0 to 0xf2c94c, 0xf4d03f to 0xfdf2a6, 0x6fb33c to 0xd6f09a, 0xf4a07a to 0xffd8a8,
)

/** The tables in the order they fade in, and the difficulty each starts at. The last entry is the
 *  ÷ mode ("Make q"). */
private val ttnTables = listOf(2, 5, 10, 3, 4, 6, 7, 8, 9, 11, 12, 0)
private val ttnStarts = listOf(1.0, 2.0, 2.8, 3.6, 4.3, 5.0, 5.6, 6.2, 6.7, 7.1, 7.5, 7.9)

/** The wrong numbers a child really confuses with the `t` table (all NON-multiples of `t`, 2…just
 *  past t×maxMul): one either side of a product (27/29 for the 7s), digit swaps (63 → 36 in the
 *  7s), the half-table (the 4s' 12, 20, 28 posing as 8s), and the neighbouring tables' products
 *  (the 6s' and 8s' 48, 54, 64 posing as 7s). */
private fun ttnNearMisses(t: Int, maxMul: Int): List<Int> {
    val hi = t * maxMul + max(1, t / 2)
    val c = HashSet<Int>()
    for (m in 1..maxMul) {
        val p = m * t
        c.add(p - 1); c.add(p + 1)
        if (t >= 6) { c.add(p - 2); c.add(p + 2) }
        val swapped = p.toString().reversed()
        if (p >= 10 && swapped.first() != '0') swapped.toIntOrNull()?.let { c.add(it) }
        if (t % 2 == 0 && t >= 4) c.add(p - t / 2)                     // a half-table step
    }
    for (nb in listOf(t - 1, t + 1)) if (nb >= 3) for (m in 2..maxMul) c.add(nb * m)
    return c.filter { it >= 2 && it <= hi && it % t != 0 }.sorted()
}

/** A fruit for `target`: (value, label). Multiples: a multiple of `target` up to `maxMul`× it, or
 *  (wrong) a near miss with probability `near`, else any non-multiple in the same range.
 *  Division: a÷b = q whose quotient is `target` (right) or, wrong, mostly one off it. */
private fun ttnMakeFruit(division: Boolean, target: Int, maxMul: Int, right: Boolean, near: Double = 0.0): Pair<Int, String> {
    if (division) {
        var q = target
        if (!right) {
            val close = listOf(target - 1, target + 1, target - 2, target + 2).filter { it in 1..12 }
            q = if (LudusDice.spawnUnit() < near) ttnPick(close)!!
            else ttnPick((1..max(maxMul, target + 1)).filter { it != target })!!
        }
        val b = 2 + LudusDice.spawnBelow(maxMul - 1)
        return q to "${q * b}÷$b"
    }
    if (right) { val n = target * (1 + LudusDice.spawnBelow(maxMul)); return n to "$n" }
    val pool = ttnNearMisses(target, maxMul)
    val n = if (pool.isNotEmpty() && LudusDice.spawnUnit() < near) ttnPick(pool)!!
    else ttnPick((2..(target * maxMul)).filter { it % target != 0 }) ?: (target + 1)
    return n to "$n"
}

/** The launch picks (LudusDice's spawn sequence: seeded under LUDUS_SEED, else system random). */
private fun <T> ttnPick(a: List<T>): T? = if (a.isEmpty()) null else a[LudusDice.spawnBelow(a.size)]
private fun ttnSpan(lo: Float, hi: Float): Float = lo + LudusDice.spawnUnit().toFloat() * (hi - lo)

private fun rnd(a: Double, b: Double): Double = if (b > a) Random.nextDouble(a, b) else a
private fun rndF(a: Float, b: Float): Float = rnd(a.toDouble(), b.toDouble()).toFloat()

private class TTNEngine : ArcadeModel(GameID.timesTableNinja.rawValue) {
    var target by mutableIntStateOf(2)
        private set
    var division by mutableStateOf(false)
        private set
    var tableIndex by mutableIntStateOf(0)
        private set

    private val fruit = ArrayList<TTNFruit>()
    private val halves = ArrayList<TTNHalf>()
    private val particles = ArrayList<TTNParticle>()
    private val splats = ArrayList<TTNSplat>()
    private val floaters = ArrayList<TTNFloater>()
    private val blade = ArrayList<TTNBladePoint>()
    private var size = Size.Zero
    private var spawnAcc = 0.0
    private var lastTick: Double? = null
    private var shake = 0f
    private var swiping = false
    private var hitsOnTarget = 0
    private var swipeSound = false
    /** True while a new table is being announced: no launches until the voice is done. */
    private var cueing = false
    private var cueID = 0

    /** About 75 s a level for a child: ~3 s an answer at I → 2.2 s by VI: 15, 20, 25, then 30 answers (45 s at I, ~65 s from IV). */
    override fun perLevel(level: Int): Int = min(30, 10 + 5 * level)

    // Continuous tuning: gravity (pt/s² on an 800-pt field), seconds between launches, fruit radius.
    // Relaxed timing stretches every flight by `timeScale` (same arcs: gravity ÷ scale²) and the
    // gap between launches by `timeScale`.
    private val gravity: Float get() = (ramp(200.0, 520.0, to = 9.5) / (timeScale * timeScale)).toFloat()
    private val interval: Double get() = paced(ramp(1.7, 0.8, to = 9.5))
    private val radius: Float get() = radius(size.width)
    private fun radius(w: Float): Float = max(36f, min(56f, w * ramp(0.135, 0.108, to = 6.0).toFloat()))
    val maxMul: Int get() = rampInt(5, 12, to = 8.0)
    private val bombChance: Double get() = ramp(0.0, 0.1, from = 4.0, to = 9.0)
    /** How often a wrong fruit is a near miss (±1, a digit swap, a neighbouring table) rather than
     *  any old non-multiple: about half at the start, nearly always by Gradus VI. */
    private val nearShare: Double get() = ramp(0.5, 0.95, to = 6.0)
    /** Show the opening sequence while the table is new to this run's difficulty. */
    val hint: Boolean get() = !division && d < ttnStarts[tableIndex] + 1.4
    private val showDots: Boolean get() = !division && (target == 2 || target == 5) && d < 2.7

    override fun onBegin() {
        fruit.clear(); halves.clear(); particles.clear(); splats.clear(); floaters.clear(); blade.clear()
        spawnAcc = 0.8; lastTick = null; shake = 0f; swiping = false
        hitsOnTarget = 0
        pickTarget(avoidSame = false)
        announce()
    }

    /** Says the table, holding launches until it's said (or, muted, until it could be read). */
    private fun announce() {
        cueing = true
        cueID += 1
        val id = cueID
        val words = mapOf(2 to "twos", 3 to "threes", 4 to "fours", 5 to "fives", 6 to "sixes", 7 to "sevens", 8 to "eights",
            9 to "nines", 10 to "tens", 11 to "elevens", 12 to "twelves")
        val line = if (division) "Make $target. Slice each division that equals $target."
        else "Slice the ${words[target] ?: "${target}s"}!"
        LibraryVoice.say(line, rate = 0.47f) {
            if (cueID != id) return@say
            cueing = false
            spawnAcc = interval          // first fruit right away
        }
    }

    /** Choose the next table (or ÷ answer) by the difficulty tiers. */
    private fun pickTarget(avoidSame: Boolean) {
        var idx = tier(ttnStarts, keep = 0.15)
        var tries = 0
        while (avoidSame && idx == tableIndex && tries < 4 && d > 2) { idx = tier(ttnStarts, keep = 0.15); tries += 1 }
        tableIndex = idx
        if (ttnTables[idx] == 0) {
            division = true
            var q = LudusDice.int(2..9)
            while (avoidSame && q == target && tries < 8) { q = LudusDice.int(2..9); tries += 1 }
            target = q
        } else {
            division = false
            target = ttnTables[idx]
        }
    }

    /** New table: the fruit in the air puffs away, so nothing changes meaning mid-flight. */
    private fun switchTarget() {
        hitsOnTarget = 0
        val old = target to division
        pickTarget(avoidSame = true)
        if (old != (target to division)) {
            for (f in fruit) if (f.alive) f.fade = 0.001f
            Sfx.play(SfxKind.sparkle, 0.5f)
            announce()
        }
    }

    // MARK: Simulation (inside the Canvas draw pass — no state writes)

    fun advance(date: Double, size: Size) {
        if (this.size != size) relayout(this.size, size)
        this.size = size
        if (phase != Phase.playing) { lastTick = null; return }
        val prev = lastTick ?: run { lastTick = date; return }
        lastTick = date
        val dt = min(max(date - prev, 0.0), 0.05)
        val fdt = dt.toFloat()
        // The autoplayer slices on the fruit's own clock (see `botReady`), after the draw pass.
        botEvery?.let { every ->
            botClock += dt
            if (botClock >= every) {
                botClock -= every
                val c = kotlin.random.Random.nextDouble() < botAccuracy
                com.timpsonlyceum.ludus.core.Main.async { botAct(c) }
            }
        }
        val g = gravity * size.height / 800

        if (!dying && !cueing) {
            spawnAcc += dt
            if (spawnAcc >= interval) {
                spawnAcc = 0.0
                spawnOne()
                if (chance(0.35, from = 5.0, to = 9.5)) spawnOne()
            }
        }
        for (i in fruit.indices.reversed()) {
            val f = fruit[i]
            if (f.pop > 0) {
                f.pop += fdt * 5.5f
                if (f.pop >= 1) fruit.removeAt(i)
                continue
            }
            if (f.fade > 0) {
                f.fade += fdt * 2.5f
                if (f.fade >= 1) fruit.removeAt(i)
                continue
            }
            if (f.glow > 0) f.glow -= fdt
            f.vy += g * fdt
            f.x += f.vx * fdt
            f.y += f.vy * fdt
            f.spin += f.spinV * fdt
            if (f.vy > 0 && f.y > size.height + f.r + 20) fruit.removeAt(i)   // fell: no penalty
        }
        for (i in halves.indices.reversed()) {
            val h = halves[i]
            h.vy += g * 1.2f * fdt
            h.x += h.vx * fdt
            h.y += h.vy * fdt
            h.angle += h.spinV * fdt
            h.life -= fdt * 0.8f
            if (h.life <= 0 || h.y > size.height + 80) halves.removeAt(i)
        }
        for (i in particles.indices.reversed()) {
            val p = particles[i]
            p.life -= fdt * 1.7f
            if (p.life <= 0) { particles.removeAt(i); continue }
            p.vy += (420 * dt).toFloat()
            p.x += p.vx * fdt
            p.y += p.vy * fdt
        }
        for (i in splats.indices.reversed()) {
            val s = splats[i]
            s.life -= fdt * 0.6f
            s.y += (10 * dt).toFloat()
            if (s.life <= 0) splats.removeAt(i)
        }
        for (i in floaters.indices.reversed()) {
            val f = floaters[i]
            f.life -= fdt * 0.75f
            f.y -= (28 * dt).toFloat()
            if (f.life <= 0) floaters.removeAt(i)
        }
        for (i in blade.indices.reversed()) {
            blade[i].life -= fdt * 6
            if (blade[i].life <= 0) blade.removeAt(i)
        }
        if (shake > 0) shake -= fdt
    }

    /** Turning the tablet mid-throw: everything in the air is carried into the new field as the same
     *  FRACTION of it (gravity scales with the field's height and time is untouched). */
    private fun relayout(old: Size, new: Size) {
        if (old.width <= 0 || old.height <= 0 || new.width <= 0 || new.height <= 0) return
        val sx = new.width / old.width
        val sy = new.height / old.height
        val r = radius(new.width)
        for (f in fruit) { f.x *= sx; f.vx *= sx; f.y *= sy; f.vy *= sy; f.r = r }
        for (h in halves) { h.x *= sx; h.vx *= sx; h.y *= sy; h.vy *= sy; h.r = r }
        for (p in particles) { p.x *= sx; p.y *= sy }
        for (s in splats) { s.x *= sx; s.y *= sy }
        for (f in floaters) { f.x = min(max(f.x * sx, 120f), max(120f, new.width - 120)); f.y *= sy }
        blade.clear()
    }

    private var spawnCount = 0

    private fun spawnOne() {
        if (size.width <= 0 || size.height <= 0) return
        // LUDUS_PACE: each launch numbered, on the game's own clock, so a capture can freeze both
        // platforms on the same launch (LUDUS_FREEZE=[Ninja] spawn) with the same pieces in the air.
        if (com.timpsonlyceum.ludus.core.LudusDebug.isDebug && com.timpsonlyceum.ludus.core.LudusDebug.has("LUDUS_PACE")) {
            spawnCount += 1; com.timpsonlyceum.ludus.core.LudusDebug.log("[Ninja] spawn $spawnCount")
        }
        val r = radius
        val g = gravity * size.height / 800
        val bomb = LudusDice.spawnUnit() < bombChance
        val right = !bomb && LudusDice.spawnUnit() < 0.58
        val (v, label) = ttnMakeFruit(division, target, maxMul, right, nearShare)
        val x0 = ttnSpan(size.width * 0.18f, size.width * 0.82f)
        val y0 = size.height + r
        val apex = size.height * ttnSpan(0.3f, 0.48f)
        val vy = -sqrt(2 * g * (y0 - apex))
        val flight = 2 * -vy / g
        val land = ttnSpan(size.width * 0.15f, size.width * 0.85f)
        fruit.add(TTNFruit(x0, y0, (land - x0) / flight, vy, r, 0f, ttnSpan(-0.8f, 0.8f), v, label, bomb, LudusDice.spawnBelow(ttnSkins.size)))
        Sfx.play(SfxKind.whoosh, 0.25f)
    }

    // MARK: Blade (gesture-driven)

    fun bladeMove(p: Offset) {
        if (!swiping) { swiping = true; swipeSound = false; blade.clear() }
        val prev = blade.lastOrNull()?.p ?: p          // a plain tap tests the touch point itself
        blade.add(TTNBladePoint(p, 1f))
        if (blade.size > 8) repeat(blade.size - 8) { blade.removeAt(0) }
        if (!swipeSound && hypot(p.x - prev.x, p.y - prev.y) > 18) { swipeSound = true; Sfx.play(SfxKind.whoosh, 0.4f) }
        testSegment(prev, p)
    }

    fun bladeEnd() { swiping = false }

    private fun testSegment(a: Offset, b: Offset) {
        if (phase != Phase.playing || dying) return
        for (i in fruit.indices.reversed()) {
            if (i >= fruit.size || !fruit[i].alive) continue
            val f = fruit[i]
            if (ttnSegmentHitsCircle(a, b, Offset(f.x, f.y), f.r + 8)) {
                val ang = atan2(b.y - a.y, b.x - a.x)
                slice(i, if (a == b) rndF(-0.4f, 0.4f) else ang)
                if (dying) return
            }
        }
    }

    private fun isRight(f: TTNFruit): Boolean = if (division) f.v == target else f.v % target == 0

    private fun slice(i: Int, angle: Float) {
        val f = fruit[i]
        if (f.bomb) {
            f.pop = 0.001f
            burst(f.x, f.y, Lu.coral, 16)
            Sfx.play(SfxKind.thud)
            wrong(f, "💥 BOOM!", "Boom!")
        } else if (isRight(f)) {
            fruit.removeAt(i)
            // Two halves fly apart across the cut; juice splats on the night air.
            val nx = -sin(angle)
            val ny = cos(angle)
            for (s in listOf(-1f, 1f)) {
                halves.add(TTNHalf(f.x + nx * s * 4, f.y + ny * s * 4, f.vx * 0.5f + nx * s * 120,
                    min(f.vy, 0f) * 0.3f + ny * s * 120 - 60, angle + (if (s < 0) Math.PI.toFloat() else 0f),
                    s * rndF(2f, 4f), f.r, f.kind, 1f))
            }
            splats.add(TTNSplat(f.x, f.y, f.r * 1.1f, ttnSkins[f.kind].second, 1f))
            burst(f.x, f.y, ttnSkins[f.kind].second, 12)
            Sfx.play(SfxKind.pop)
            val pts = min(combo + 1, 5)
            hitsOnTarget += 1
            val climbed = hit()
            floaters.add(TTNFloater(f.x, f.y - f.r, "+$pts", 1f, Lu.gold, 28f))
            if (!climbed && hitsOnTarget >= 3 && d >= 2) switchTarget()
        } else {
            f.pop = 0.001f
            burst(f.x, f.y, Lu.coral, 10)
            val why = if (division) "${f.label} = ${f.v}" else "${f.v} is not in the ${target}s"
            wrong(f, why, "Out of hearts!")
        }
    }

    private fun wrong(f: TTNFruit, text: String, reason: String) {
        shake = if (LudusMotion.reduced) 0f else 0.3f      // Reduce Motion: no screen shake (the shell's glow says it)
        floaters.add(TTNFloater(min(max(f.x, 120f), size.width - 120), max(f.y - f.r - 10, 260f), "✗ $text", 1.5f, Lu.coral, 26f))
        // Teach: ring the fruit that IS right.
        for (j in fruit) if (j.alive && !j.bomb && isRight(j)) j.glow = 1.6f
        miss(reason = reason, delay = 1.2)
    }

    /** DEBUG autoplayer: a short swipe through a right fruit (or, when wrong, a wrong one / bomb).
     *  Like a child, it only slips when there's a choice to make (a right fruit is up too); a slip
     *  rolled while nothing wrong is clear to cut is owed to the next tick that has one. It never
     *  aims at a fruit that overlaps another (one swipe would cut both). */
    private var slipOwed = false
    /** DEBUG autoplayer: it slices from [advance] on the fruit's own clock, not on the shell's
     *  wall-clock timer, so a bot run cuts the same fruit at the same moments on every device (and
     *  on iOS), however smoothly the frames come. */
    override val botReady: Boolean get() = false
    private val botAccuracy = com.timpsonlyceum.ludus.core.LudusDebug.double("LUDUS_BOT") ?: 1.0
    private val botEvery: Double? = if (com.timpsonlyceum.ludus.core.LudusDebug.isDebug && com.timpsonlyceum.ludus.core.LudusDebug.double("LUDUS_BOT") != null)
        (com.timpsonlyceum.ludus.core.LudusDebug.double("LUDUS_BOT_EVERY") ?: 1.2) else null
    private var botClock = 0.0

    override fun botAct(correct: Boolean) {
        val live = fruit.filter { it.alive && it.y > 200 && it.y < size.height - it.r }
        fun clear(f: TTNFruit): Boolean =
            live.none { (it.x != f.x || it.y != f.y) && hypot(it.x - f.x, it.y - f.y) < it.r + f.r + 24 }
        val rightOnes = live.filter { !it.bomb && isRight(it) && clear(it) }
        if (rightOnes.isEmpty()) return
        if (!correct) slipOwed = true
        val wrongOnes = live.filter { (it.bomb || !isRight(it)) && clear(it) }
        val pick: TTNFruit? = if (slipOwed && wrongOnes.isNotEmpty()) { slipOwed = false; wrongOnes.botPick()!! }
        else if (correct) rightOnes.minByOrNull { it.y }
        else null
        val f = pick ?: return
        bladeMove(Offset(f.x - 6, f.y))
        bladeMove(Offset(f.x + 6, f.y))
        bladeEnd()
    }

    private fun burst(x: Float, y: Float, hex: Int, n: Int) {
        if (LudusMotion.reduced) return   // Reduce Motion: no flying juice (the splat fades in place)
        repeat(n) {
            val a = Random.nextDouble(0.0, 6.28)
            val sp = Random.nextDouble(70.0, 280.0)
            particles.add(TTNParticle(x, y, (cos(a) * sp).toFloat(), (sin(a) * sp - 60).toFloat(), 1f, rndF(3f, 7f), hex))
        }
    }

    // MARK: Drawing (points)

    fun render(ds: DrawScope, measurer: TextMeasurer, size: Size) = with(ds) {
        var sx = 0f
        var sy = 0f
        if (shake > 0 && !LudusMotion.reduced) {
            val m = shake / 0.3f * 12
            sx = rndF(-m, m); sy = rndF(-m, m)
        }
        translate(sx, sy) {
            for (s in splats) {
                val a = max(0f, s.life) * 0.45f
                for (k in 0 until 5) {
                    val ang = k * 1.3
                    val rr = s.r * (if (k == 0) 1f else 0.35f)
                    val cx = s.x + (if (k == 0) 0f else cos(ang).toFloat() * s.r * 1.1f)
                    val cy = s.y + (if (k == 0) 0f else sin(ang).toFloat() * s.r * 1.1f)
                    drawCircle(colorHex(s.hex), rr, Offset(cx, cy), alpha = a)
                }
            }
            for (h in halves) drawHalf(h)
            for (f in fruit) drawFruit(f, measurer)
            for (p in particles) drawCircle(colorHex(p.hex), p.r, Offset(p.x, p.y), alpha = max(0f, p.life))
            if (blade.size >= 2) {
                val path = Path().apply {
                    moveTo(blade[0].p.x, blade[0].p.y)
                    for (pt in blade.drop(1)) lineTo(pt.p.x, pt.p.y)
                }
                val head = blade.last().life
                drawPath(path, colorHex(0x9fd8ff), alpha = (0.35f * head).coerceIn(0f, 1f),
                    style = Stroke(18f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, Color.White, alpha = (0.95f * head).coerceIn(0f, 1f),
                    style = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            for (f in floaters) {
                val a = max(0f, min(1f, f.life))
                val style = luFont(f.size).copy(color = colorHex(f.hex))
                // The why-line is wider than any fruit: keep its whole pill on screen.
                val w = measureTextPt(measurer, f.text, style).width + 24
                val x = if (w + 16 >= size.width) size.width / 2 else min(max(f.x, w / 2 + 8), size.width - w / 2 - 8)
                if (f.hex == Lu.coral) {
                    drawRoundRect(colorHex(0x0e1430).opacity(0.9f), Offset(x - w / 2, f.y - f.size * 0.75f), Size(w, f.size * 1.5f),
                        CornerRadius(12f), alpha = a)
                }
                drawTextPt(measurer, f.text, style, Offset(x, f.y), alpha = a)
            }
        }
    }

    private fun DrawScope.drawFruit(f: TTNFruit, measurer: TextMeasurer) {
        val grow = if (f.pop > 0) 1 + f.pop * 0.7f else 1f
        val r = f.r * grow
        val alpha = if (f.pop > 0) 1 - f.pop else if (f.fade > 0) (1 - f.fade) * 0.6f else 1f
        val a = alpha.coerceIn(0f, 1f)
        if (f.glow > 0) {
            drawCircle(colorHex(Lu.gold), r + 8, Offset(f.x, f.y), alpha = min(1f, f.glow), style = Stroke(6f))
        }
        if (f.bomb) {
            drawCircle(Brush.radialGradient(0f to colorHex(0x5a5a6a), 0.1f to colorHex(0x5a5a6a), 0.55f to colorHex(0x24242c), 1f to Color.Black,
                center = Offset(f.x - r * 0.3f, f.y - r * 0.34f), radius = r), r, Offset(f.x, f.y), alpha = a)
            val fuse = Path().apply {
                moveTo(f.x + r * 0.4f, f.y - r * 0.8f)
                quadraticTo(f.x + r * 0.9f, f.y - r * 0.8f, f.x + r * 0.8f, f.y - r * 1.25f)
            }
            drawPath(fuse, colorHex(0xb08a5a), alpha = a, style = Stroke(4f))
            val spark = rndF(4f, 8f)
            drawCircle(colorHex(Lu.gold), spark, Offset(f.x + r * 0.8f, f.y - r * 1.25f), alpha = a)
            drawTextPt(measurer, "✕", luFont(r * 0.8f).copy(color = colorHex(Lu.coral)), Offset(f.x, f.y + 2), alpha = a)
            return
        }
        val (skin, _) = ttnSkins[f.kind]
        // Stem + leaf turn with the spin.
        translate(f.x, f.y) {
            rotateRad(f.spin * 0.25f, Offset.Zero) {
                drawRoundRect(colorHex(0x6b4a2a), Offset(-2.5f, -r - 9), Size(5f, 13f), CornerRadius(2f), alpha = a)
                drawOval(colorHex(0x4f9a3e), Offset(1f, -r - 12), Size(r * 0.55f, r * 0.26f), alpha = a)
            }
        }
        val body = if (f.kind == 3) Rect(f.x - r - r * 0.08f, f.y - r + r * 0.06f, f.x + r + r * 0.08f, f.y + r - r * 0.06f)
        else Rect(f.x - r, f.y - r, f.x + r, f.y + r)
        val s0 = 0.1f / 1.05f
        drawOval(Brush.radialGradient(s0 to luShade(skin, 60), (s0 + 1) / 2 to colorHex(skin), 1f to luShade(skin, -50),
            center = Offset(f.x - r * 0.32f, f.y - r * 0.36f), radius = r * 1.05f), body.topLeft, body.size, alpha = a)
        drawOval(Color.White, Offset(f.x - r * 0.62f, f.y - r * 0.7f), Size(r * 0.5f, r * 0.28f), alpha = a * 0.45f)
        // A cream label disc keeps the number readable on every skin.
        val lr = r * 0.66f
        drawCircle(colorHex(0xfff8e6).opacity(0.92f), lr, Offset(f.x, f.y), alpha = a)
        val ink = colorHex(Lu.inkDark)
        if (showDots && f.v <= 20) {
            drawTextPt(measurer, f.label, luFont(r * 0.5f).copy(color = ink), Offset(f.x, f.y - r * 0.24f), alpha = a)
            drawCountingDots(f.v, if (target == 2) 2 else 5, Offset(f.x, f.y + r * 0.32f), r * 0.7f, ink, a)
        } else {
            val n = f.label.length
            val fs = if (n >= 5) r * 0.36f else if (n == 4) r * 0.42f else if (n == 3) r * 0.56f else r * 0.72f
            drawTextPt(measurer, f.label, luFont(fs).copy(color = ink), Offset(f.x, f.y), alpha = a)
        }
    }

    private fun DrawScope.drawHalf(h: TTNHalf) {
        val (skin, flesh) = ttnSkins[h.kind]
        val a = max(0f, min(1f, h.life * 1.5f))
        translate(h.x, h.y) {
            rotateRad(h.angle, Offset.Zero) {
                // The lower half-disc (SwiftUI's 0°→180° sweeps through +y on screen).
                drawArc(colorHex(skin), 0f, 180f, true, Offset(-h.r, -h.r), Size(h.r * 2, h.r * 2), alpha = a)
                val fr = h.r * 0.84f
                drawArc(colorHex(flesh), 0f, 180f, true, Offset(-fr, -fr), Size(fr * 2, fr * 2), alpha = a)
                for (k in 0 until 3) {     // seeds
                    val ang = (k + 1) * Math.PI / 4
                    drawOval(colorHex(0x5a3a1a).opacity(0.7f), Offset(cos(ang).toFloat() * h.r * 0.45f - 2.5f, sin(ang).toFloat() * h.r * 0.45f - 4),
                        Size(5f, 8f), alpha = a)
                }
            }
        }
    }

    companion object {
        /** Every fruit must be clearly right or wrong for its target; ÷ facts always divide exactly. */
        fun selfCheck() {
            for ((i, t) in ttnTables.withIndex()) {
                for (maxMul in listOf(5, 8, 12)) {
                    for (k in 0 until 300) {
                        val right = k % 2 == 0
                        if (t == 0) {
                            val q = 2 + k % 8
                            val (v, label) = ttnMakeFruit(true, q, maxMul, right, if (k % 3 == 0) 0.0 else 1.0)
                            val parts = label.split("÷").mapNotNull { it.toIntOrNull() }
                            check(parts.size == 2 && parts[0] % parts[1] == 0 && parts[0] / parts[1] == v) { "bad fact $label" }
                            check((v == q) == right) { "$label vs $q" }
                        } else {
                            val (v, label) = ttnMakeFruit(false, t, maxMul, right, if (k % 3 == 0) 0.0 else 1.0)
                            check(label.toIntOrNull() == v && v > 1 && v <= t * maxMul + max(1, t / 2)) { "bad $label" }
                            check((v % t == 0) == right) { "$v vs the ${t}s" }
                        }
                    }
                }
                if (t > 0) LudusDebug.log("SELFCHECK timesTableNinja ${t}s near misses (×12): ${ttnNearMisses(t, 12).take(14).joinToString(" ")} …")
                LudusDebug.log("SELFCHECK timesTableNinja tier $i (${if (t == 0) "÷" else "${t}s"}) ok")
            }
        }
    }
}

/** Does the segment a→b pass within `r` of point c? */
private fun ttnSegmentHitsCircle(a: Offset, b: Offset, c: Offset, r: Float): Boolean {
    val abx = b.x - a.x
    val aby = b.y - a.y
    val len2 = abx * abx + aby * aby
    val t = if (len2 > 0) max(0f, min(1f, ((c.x - a.x) * abx + (c.y - a.y) * aby) / len2)) else 0f
    val dx = c.x - (a.x + abx * t)
    val dy = c.y - (a.y + aby * t)
    return dx * dx + dy * dy <= r * r
}

/** Counting dots (pairs, or rows of `group`) under a number. */
private fun DrawScope.drawCountingDots(n: Int, group: Int, c: Offset, r: Float, color: Color, alpha: Float) {
    if (n <= 0) return
    val cols = if (group == 2) (n + 1) / 2 else min(n, group)
    val rows = if (group == 2) min(n, 2) else (n + group - 1) / group
    val s = minOf(r * 0.3f, r * 1.5f / max(cols, 1), r * 0.8f / max(rows, 1))
    val dr = s * 0.4f
    for (k in 0 until n) {
        val col = if (group == 2) k / 2 else k % group
        val row = if (group == 2) k % 2 else k / group
        val x = c.x + (col - (cols - 1) / 2f) * s
        val y = c.y + (row - (rows - 1) / 2f) * s
        drawCircle(color, dr, Offset(x, y), alpha = alpha)
    }
}

// MARK: - View

@Composable
fun TimesTableNinjaView(onClose: () -> Unit) {
    val game = remember { TTNEngine() }
    ArcadeShell(
        game,
        GameID.timesTableNinja.spec ?: GameSpec("Times Table Ninja", "slash", "", GameID.timesTableNinja),
        accent = Lu.coral,
        onClose = { LibraryVoice.stop(); onClose() },
        backdrop = { MoonGarden() },
    ) {
        Box(Modifier.fillMaxSize()) {
            val t = rememberGameTime(game.phase)
            val measurer = rememberTextMeasurer(cacheSize = 64)
            val density = LocalDensity.current.density
            PtCanvas(
                Modifier
                    .fullBleed()
                    .semantics { contentDescription = "Fruit flying up. Swipe through the fruit that fits the sign." }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            game.bladeMove(down.position / density)
                            while (true) {
                                val e = awaitPointerEvent()
                                val c = e.changes.firstOrNull { it.id == down.id } ?: break
                                if (!c.pressed) break
                                game.bladeMove(c.position / density)
                            }
                            game.bladeEnd()
                        }
                    },
            ) { sz ->
                game.advance(t.value, sz)
                game.render(this, measurer, sz)
            }

            Column(
                Modifier.fillMaxSize().graphicsLayer { alpha = if (game.phase == ArcadeModel.Phase.playing) 1f else 0f },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                HUDSpace(62f)
                TTNBanner(game.target, game.division, game.hint, game.maxMul, game.combo)
            }
        }
    }
    DisposableEffect(Unit) { onDispose { LibraryVoice.stop() } }
    LaunchedEffect(Unit) { if (LudusDebug.has("LUDUS_SELFCHECK")) TTNEngine.selfCheck() }
}

/** The villa garden at night: a deep sky, a big moon, stars, a tiled wall with glowing lanterns,
 *  cypress silhouettes (drawn once). */
@Composable
private fun MoonGarden() {
    PtCanvas(Modifier.fillMaxSize()) { sz ->
        val w = sz.width
        val h = sz.height
        drawRect(Brush.verticalGradient(listOf(colorHex(0x0b1030), colorHex(0x1d2257), colorHex(0x3b2f6b)), 0f, h))
        for (i in 0 until 40) {
            val x = w * ((i * 73) % 100) / 100f
            val y = h * ((i * 37) % 60) / 100f
            drawCircle(Color.White.opacity(if (i % 3 == 0) 0.9f else 0.5f), if (i % 4 == 0) 1.5f else 1f, Offset(x, y))
        }
        val moon = Offset(w * 0.75f, h * 0.3f)
        drawCircle(Brush.radialGradient(0f to colorHex(0xfff6d8).opacity(0.5f), 40f / 140f to colorHex(0xfff6d8).opacity(0.5f),
            1f to colorHex(0xfff6d8).opacity(0f), center = moon, radius = 140f), 140f, moon)
        drawCircle(colorHex(0xfdf1c8), 55f, moon)
        drawCircle(colorHex(0xe9d9a8), 9f, Offset(w * 0.72f, h * 0.29f))
        drawCircle(colorHex(0xe9d9a8), 6f, Offset(w * 0.79f, h * 0.32f))
        // Cypresses
        val cx = listOf(0.06f, 0.16f, 0.86f, 0.96f)
        val ch = listOf(0.3f, 0.22f, 0.26f, 0.34f)
        for (i in 0 until 4) {
            val x = w * cx[i]
            val th = h * ch[i]
            drawRoundRect(colorHex(0x0d1a24), Offset(x - 17, h * 0.8f - th), Size(34f, th), CornerRadius(17f))
        }
        // Wall with roof tiles and lanterns
        drawRect(Brush.verticalGradient(listOf(colorHex(0x3a2236), colorHex(0x22142a)), h * 0.78f, h * 1.02f),
            Offset(0f, h * 0.78f), Size(w, h * 0.24f))
        for (i in 0 until 18) drawRoundRect(colorHex(0x6a2c22), Offset(i * 26f, h * 0.77f), Size(26f, 20f), CornerRadius(10f))
        for (fx in listOf(0.18f, 0.5f, 0.82f)) {
            val c = Offset(w * fx, h * 0.85f)
            drawCircle(Brush.radialGradient(0f to colorHex(0xffb347).opacity(0.55f), 4f / 60f to colorHex(0xffb347).opacity(0.55f),
                1f to colorHex(0xffb347).opacity(0f), center = c, radius = 60f), 60f, c)
            drawRoundRect(colorHex(0xf08a24), Offset(c.x - 11, c.y - 15), Size(22f, 30f), CornerRadius(8f))
            drawRoundRect(colorHex(0x3a1a0a), Offset(c.x - 13, c.y - 16 - 2.5f), Size(26f, 5f), CornerRadius(2f))
        }
    }
}

/** The ninja himself, drawn: a dark hood, a peach eye-band with two eyes, a red headband whose
 *  tails flutter. */
@Composable
private fun NinjaHead() {
    PtCanvas(Modifier.size(44.dp, 36.dp)) {
        val tails = Path().apply {
            moveTo(26f, 12f); quadraticTo(36f, 14f, 42f, 4f)
            moveTo(26f, 14f); quadraticTo(34f, 12f, 40f, 20f)
        }
        drawPath(tails, colorHex(0xd33b2c), style = Stroke(4f, cap = StrokeCap.Round))
        drawCircle(colorHex(0x1d1b2a), 18f, Offset(18f, 18f))
        drawRoundRect(colorHex(0xf3c9a0), Offset(18f - 14, 17f - 5.5f), Size(28f, 11f), CornerRadius(5.5f))
        drawCircle(Color.Black, 2.5f, Offset(13f, 17f))
        drawCircle(Color.Black, 2.5f, Offset(23f, 17f))
        drawRoundRect(colorHex(0xd33b2c), Offset(18f - 17, 8f - 2.5f), Size(34f, 5f), CornerRadius(2.5f))
    }
}

/** "Slice the 2s" (+ the opening of the table while it's new), or "Make 8" for ÷ facts. */
@Composable
private fun TTNBanner(target: Int, division: Boolean, hint: Boolean, maxMul: Int, combo: Int) {
    val density = LocalDensity.current.density
    Box {
        AnimatedContent(
            targetState = Triple(target, division, hint to maxMul),
            contentKey = { "${it.first}${it.second}" },
            transitionSpec = {
                LudusMotion.enter(fadeIn(swiftSpring(0.35, 0.6)) + scaleIn(swiftSpring(0.35, 0.6), 0.8f)) togetherWith
                    LudusMotion.exit(fadeOut(swiftSpring(0.35, 0.6)) + scaleOut(swiftSpring(0.35, 0.6), 0.8f)) using androidx.compose.animation.SizeTransform(clip = false)
            },
            contentAlignment = Alignment.TopCenter,
            label = "banner",
        ) { (tg, div, hm) ->
            Column(
                Modifier
                    .semantics(mergeDescendants = true) {}
                    .drawBehind {
                        val k = density
                        val cr = CornerRadius(14 * k)
                        drawRoundRect(Color.Black.opacity(0.4f), Offset(0f, 4 * k), size, cr)
                        drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xf6e7c4), colorHex(0xdcc394))), cornerRadius = cr)
                        drawRoundRect(colorHex(0x8a5a2b), cornerRadius = cr, style = Stroke(3 * k))
                    }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    NinjaHead()
                    LuText(if (div) "Make $tg" else "Slice the ${tg}s", luFont(28f), colorHex(0x2b1708), maxLines = 1)
                }
                if (div) {
                    LuText("slice each ÷ that equals $tg", luFont(15f, FontWeight.Bold), colorHex(0x6e4520), maxLines = 1)
                } else if (hm.first) {
                    val shown = (1..min(5, hm.second)).joinToString(" · ") { "${it * tg}" }
                    LuText("$shown …", luFont(17f, Heavy), colorHex(0xa2401c), maxLines = 1)
                }
            }
        }
        // COMBO ×n! hangs under the banner (an overlay: it never moves the banner).
        AnimatedContent(
            targetState = combo,
            transitionSpec = {
                fadeIn(swiftSpring(0.3, 0.5)) + scaleIn(swiftSpring(0.3, 0.5), 1.25f) togetherWith
                    fadeOut(swiftSpring(0.3, 0.5)) + scaleOut(swiftSpring(0.3, 0.5), 1.25f) using androidx.compose.animation.SizeTransform(clip = false)
            },
            modifier = Modifier.align(Alignment.BottomCenter).wrapContentSize(unbounded = true).offset(y = 28.dp),
            label = "combo",
        ) { c ->
            if (c >= 2) {
                LuText("COMBO ×$c!", luFont(18f).shadow(Color.Black, 0f, 1f, 1f, density), colorHex(Lu.mint), maxLines = 1)
            } else Box(Modifier.size(1.dp))
        }
    }
}
