package com.timpsonlyceum.ludus.games.market

import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.LudusDice
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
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
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.fixedSize
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.mono
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ArcadeLayout
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.LibrarySpeakerButton
import com.timpsonlyceum.ludus.kit.LocalLudusHUDOnTop
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

// MARK: - Porcus the Piggy Bank (Market · Money) — PorcusView.swift
//
// A ceramic piggy bank sits on a bedroom desk; a prize hangs on the shelf with its price tag.
// Drag real US coins (and later dollar bills) from the tray into the slot on Porcus's back to
// pay exactly the price. He gulps each coin, gets rounder, and the chalk tag on his side counts along —
// until the tag goes blank and YOU must count (then you press PAY). Too much and he coughs the
// coins back out, and a miss always shows a set of coins that works.
//
// Difficulty (continuous, `d`): pennies (I) → + nickels → + dimes → + quarters → fewest coins →
// dollar bills → "feed the rest" (saving toward a goal) → interest. The running total on Porcus's
// tag fades away (d 3.3–5.3), and the coins' value badges only once every kind has settled in (9.3–10.8).

internal data class PItem(val emoji: String, val name: String)

private val pPrizes = listOf(
    PItem("🪁", "kite"), PItem("⚽️", "ball"), PItem("🧸", "teddy"),
    PItem("🛹", "skateboard"), PItem("🎨", "paint set"), PItem("🪀", "yo-yo"),
    PItem("🎈", "balloon"), PItem("🦖", "dinosaur"), PItem("🚂", "toy train"),
    PItem("🛼", "roller skate"), PItem("📚", "book"), PItem("🎲", "dice game"),
)

// MARK: Tasks

private data class PorcusTask(
    val kind: Kind,
    val prize: PItem,
    val price: Int,            // what the prize costs (cents)
    val saved: Int = 0,        // already in Porcus (goal / interest)
    val target: Int,           // what you must feed
    val tray: List<USMoney>,   // the stacks on the tray, small → big
    val showTotal: Boolean = true,
    val showValues: Boolean = true,
    val line: String = "",     // what Porcus says (spoken too)
    val explain: String = "",  // how the answer works (shown on a miss)
) {
    enum class Kind { count, fewest, dollars, goal, interest }
}

/** A price that NEEDS the newest coin (so each kind teaches its coin). */
private fun pPrice(lo: Int, hi: Int, coin: USMoney?): Int {
    repeat(50) {
        val p = rnd(lo, max(lo, hi))
        if (coin != null) { if (p >= coin.cents) return p } else return p
    }
    return max(lo, coin?.cents ?: lo)
}

private fun porcusTask(m: ArcadeModel): PorcusTask {
    val prize = pPrizes.dicePick()!!
    // Staggered so no two arrive with a new coin: the running total fades between d 3.3 and 5.3.
    val values = !m.chance(1.0, from = 9.3, to = 10.8)
    val total = !m.chance(1.0, from = 3.3, to = 5.3)
    val all5 = listOf(USMoney.penny, USMoney.nickel, USMoney.dime, USMoney.quarter, USMoney.one)
    var kind = m.tier(listOf(1.0, 1.8, 2.8, 3.8, 5.0, 6.0, 7.0, 8.5), keep = 0.08)
    // LUDUS_PORCUS_KIND=0…7: always that kind of round (4 fewest, 5 dollars, 6 goal, 7 interest), for captures.
    LudusDebug.int("LUDUS_PORCUS_KIND")?.takeIf { it in 0..7 }?.let { kind = it }
    when (kind) {
        0 -> {
            val p = pPrice(2, m.rampInt(4, 9, to = 2.5), null)
            return PorcusTask(PorcusTask.Kind.count, prize, p, target = p, tray = listOf(USMoney.penny), showTotal = true, showValues = true,
                line = "Feed me $p cents for the ${prize.name}!", explain = "$p pennies = $p¢")
        }
        1 -> {
            val p = pPrice(5, m.rampInt(9, 19, from = 1.8, to = 3.5), USMoney.nickel)
            return PorcusTask(PorcusTask.Kind.count, prize, p, target = p, tray = listOf(USMoney.penny, USMoney.nickel), showTotal = total || m.d < 3,
                showValues = values || m.d < 3, line = "$p cents, please! A nickel is 5.", explain = pExplain(p, listOf(USMoney.penny, USMoney.nickel)))
        }
        2 -> {
            val p = pPrice(10, m.rampInt(25, 49, from = 2.8, to = 4.5), USMoney.dime)
            val tr = listOf(USMoney.penny, USMoney.nickel, USMoney.dime)
            return PorcusTask(PorcusTask.Kind.count, prize, p, target = p, tray = tr, showTotal = total,
                showValues = values, line = "$p cents! A dime is 10.", explain = pExplain(p, tr))
        }
        3 -> {
            val p = pPrice(25, m.rampInt(50, 99, from = 3.8, to = 5.5), USMoney.quarter)
            return PorcusTask(PorcusTask.Kind.count, prize, p, target = p, tray = USMoney.coins, showTotal = total,
                showValues = values, line = "$p cents! A quarter is 25.", explain = pExplain(p, USMoney.coins))
        }
        4 -> {
            val p = pPrice(m.rampInt(30, 55, from = 5.0, to = 7.0), 99, USMoney.quarter)
            val n = usFewest(p, USMoney.coins).size
            return PorcusTask(PorcusTask.Kind.fewest, prize, p, target = p, tray = USMoney.coins, showTotal = total,
                showValues = values, line = "$p cents — with the FEWEST coins!",
                explain = "Fewest: $n coins — " + pExplain(p, USMoney.coins))
        }
        5 -> {
            val p = 5 * rnd(21, m.rampInt(60, 99, from = 6.0, to = 8.0))
            return PorcusTask(PorcusTask.Kind.dollars, prize, p, target = p, tray = all5,
                showTotal = total, showValues = values, line = "The ${prize.name} costs ${usMoney(p)}. Feed me exactly that!",
                explain = pExplain(p, all5))
        }
        6 -> {
            val p = 5 * rnd(12, m.rampInt(30, 80, from = 7.0, to = 9.0))
            val s = 5 * rnd(2, p / 5 - 3)
            val need = p - s
            return PorcusTask(PorcusTask.Kind.goal, prize, p, saved = s, target = need,
                tray = if (need >= 100) all5 else USMoney.coins,
                showTotal = false, showValues = values,
                line = "I've saved ${usMoney(s)}. The ${prize.name} costs ${usMoney(p)}. Feed me the rest!",
                explain = "${usMoney(p)} − ${usMoney(s)} = ${usMoney(need)}")
        }
        else -> {
            // Interest: whole-cent answers only.
            val rates = listOf(10) + (if (m.d > 9) listOf(5, 20, 25, 50) else if (m.d > 8.8) listOf(20, 50) else emptyList())
            val r = rates.dicePick()!!
            val step = if (r == 10) 10 else if (r == 5) 20 else if (r == 20) 5 else if (r == 25) 4 else 2
            var held: Int
            do { held = step * rnd(max(1, 100 / step), 1000 / step) } while (held % 100 != 0 && LudusDice.coin())
            val i = held * r / 100
            return PorcusTask(PorcusTask.Kind.interest, PItem("💰", "interest"), held + i, saved = held, target = i,
                tray = if (i >= 100) all5 else USMoney.coins,
                showTotal = false, showValues = values,
                line = "I hold ${usMoney(held)}. It earns $r% interest per year. Feed me one year's interest!",
                explain = "$r% of ${usMoney(held)} = ${usMoney(i)} a year")
        }
    }
}

private fun pExplain(p: Int, tray: List<USMoney>): String {
    val f = usFewest(p, tray)
    val groups = tray.sortedDescending().mapNotNull { k ->
        val n = f.count { it == k }
        if (n == 0) null else "$n × ${k.label}"
    }
    return groups.joinToString(" + ") + " = ${usMoney(p)}"
}

// MARK: - Model

private class PorcusModel : ArcadeModel(GameID.porcus.rawValue) {
    enum class Stage { feeding, done }
    enum class Mood { calm, gulp, happy, cough, sad }

    var task by mutableStateOf(PorcusTask(PorcusTask.Kind.count, pPrizes[0], 3, target = 3, tray = listOf(USMoney.penny)))
    var fed by mutableStateOf(listOf<USMoney>())
    var stage by mutableStateOf(Stage.feeding)
    var mood by mutableStateOf(Mood.calm)
    var say by mutableStateOf("")
    var shelf by mutableStateOf(listOf<String>())
    var serial by mutableIntStateOf(0)
    var plinks by mutableIntStateOf(0)
    var sparks by mutableIntStateOf(0)
    var reveal by mutableStateOf(false)
    /** Shown after the first overshoot until the child has taken a coin back once. */
    var takeBackHint by mutableStateOf(false)
    private var tookBack = false

    /** About 75 s a level for a child: ~9 s a prize at I → 15 s by VI: 6, then 5 from IV (55–75 s). */
    override fun perLevel(level: Int): Int = if (level <= 3) 6 else 5

    val sum: Int get() = fed.sumOf { it.cents }
    /** A PAY button is needed when the tag doesn't count for you, or the fewest-coins rule applies. */
    val needsPay: Boolean get() = !task.showTotal || task.kind == PorcusTask.Kind.fewest

    override fun onBegin() {
        if (LudusDebug.has("LUDUS_SELFCHECK") || LudusDebug.has("LUDUS_SELFTEST")) selfTest()
        shelf = emptyList()
        takeBackHint = false; tookBack = false
        newTask()
    }

    fun newTask() {
        task = porcusTask(this)
        fed = emptyList(); stage = Stage.feeding; mood = Mood.calm; reveal = false
        say = task.line
        serial += 1
        if (d < 4) LibraryVoice.say(task.line)
    }

    fun sayAgain() = LibraryVoice.say(task.line)

    /** What's in him now, said in full: "that's 45¢." — or, saving toward a goal, the coins fed
     *  PLUS what was already saved: "$2 + 60¢ saved = $2.60." */
    val sumLine: String
        get() = if (task.kind == PorcusTask.Kind.goal) "${usMoney(sum)} + ${usMoney(task.saved)} saved = ${usMoney(sum + task.saved)}."
        else "that's ${usMoney(sum)}."

    fun feed(k: USMoney) {
        if (phase != Phase.playing || stage != Stage.feeding) return
        fed = fed + k; plinks += 1
        Sfx.play(SfxKind.coin, 0.8f); Haptics.tap(0.5)
        mood = Mood.gulp
        val s = serial
        Main.after(0.35) { if (serial == s && mood == Mood.gulp) mood = Mood.calm }
        if (sum > task.target) {
            if (!tookBack) {
                // Until the child has once taken a coin back, an overshoot doesn't end the round:
                // he coughs, and the hint shows how to fix it right now.
                mood = Mood.cough
                say = "Cough, cough! Too much — $sumLine Tap me to take one back!"
                takeBackHint = true
                Haptics.light()
                if (d < 4) LibraryVoice.say("Too much! Tap me to take one back.")
            } else {
                say = "Cough, cough! Too much — $sumLine"
                resolve(false, cough = true)
            }
        } else if (sum == task.target && !needsPay) {
            resolve(true)
        } else if (task.showTotal) {
            say = "${usMoney(sum)}…"
        }
    }

    /** Tap Porcus: shake the last coin back out. */
    fun shakeOut() {
        if (phase != Phase.playing || stage != Stage.feeding || fed.isEmpty()) return
        fed = fed.dropLast(1)
        tookBack = true; takeBackHint = false
        if (mood == Mood.cough) mood = Mood.calm
        Sfx.play(SfxKind.tick); Haptics.light()
        say = if (task.showTotal) "${usMoney(sum)}…" else "Clink! One back out."
    }

    fun pay() {
        if (phase != Phase.playing || stage != Stage.feeding || fed.isEmpty()) return
        if (sum != task.target) {
            say = (if (sum < task.target) "Not enough yet — " else "Too much — ") + sumLine
            resolve(false)
        } else if (task.kind == PorcusTask.Kind.fewest && fed.size > usFewest(task.target, task.tray).size) {
            say = "Right amount — but fewer coins can do it!"
            resolve(false)
        } else {
            resolve(true)
        }
    }

    private fun resolve(right: Boolean, cough: Boolean = false) {
        stage = Stage.done
        if (right) {
            mood = Mood.happy; sparks += 1
            say = if (task.kind == PorcusTask.Kind.goal)
                "Oink! ${usMoney(sum)} + ${usMoney(task.saved)} saved = ${usMoney(task.price)} — the ${task.prize.name} is mine!"
            else listOf("Oink! Exactly right!", "Hooray! Oink-oink!", "Perfect! 💕", "Clink-clink — yes!").dicePick()!!
            if (task.kind != PorcusTask.Kind.interest || shelf.size < 12) shelf = shelf + task.prize.emoji
            Sfx.play(SfxKind.sparkle, 0.6f)
            hit()
        } else {
            mood = if (cough) Mood.cough else Mood.sad
            reveal = true
            miss(delay = 2.8)
        }
        val s = serial
        Main.after(if (right) 1.4 else 3.0) {
            if (serial == s && phase == Phase.playing && !dying) newTask()
        }
    }

    // One move per call, as a child would: the right next coin (fewest-coins order), then PAY.
    // A wrong round overshoots with a big coin, or pays one penny short.
    private var botSerial = -1
    private var botGood = true
    override fun botAct(correct: Boolean) {
        if (stage != Stage.feeding) return
        if (botSerial != serial) { botSerial = serial; botGood = correct }
        val left = task.target - sum
        // Over (while take-back is still being taught): tap Porcus to get a coin back, as a child would.
        if (left < 0) { shakeOut(); return }
        if (!botGood) {
            val big = task.tray.firstOrNull { it.cents > left }
            if (LudusDice.botCoin() && big != null) feed(big)
            else if (left > 1) { feed(usFewest(left - 1, task.tray).firstOrNull() ?: USMoney.penny); if (sum == task.target - 1) pay() }
            else feed(task.tray.max())
            return
        }
        if (left == 0) { pay(); return }
        feed(usFewest(left, task.tray).first())
    }

    private fun selfTest() {
        val errs = ArrayList<String>()
        marketSweep(this) {
            val t = porcusTask(this)
            if (t.target <= 0) errs.add("target ${t.target} ${t.kind}")
            if (usFewest(t.target, t.tray).sumOf { it.cents } != t.target) errs.add("unmakeable ${t.target}")
            if (t.kind == PorcusTask.Kind.goal && t.saved + t.target != t.price) errs.add("goal sum")
            if (t.kind == PorcusTask.Kind.interest && t.saved + t.target != t.price) errs.add("interest sum")
            if (t.tray == listOf(USMoney.penny) && t.target > 10) errs.add("more than the 10 pennies laid out: ${t.target}")
        }
        marketLog("PORCUS SELFTEST: ${if (errs.isEmpty()) "OK" else "${errs.size} errors ${errs.toSet().take(8)}"}")
    }
}

// MARK: - Scene

/** A cosy bedroom at dusk: striped wallpaper, a window with the moon, a wooden desk. */
@Composable
private fun PorcusRoom() {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        PtCanvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(colorHex(0x6b4a6e), colorHex(0x8a5d6b)), 0f, h), Offset.Zero, Size(w, h))
            // Wallpaper stripes
            for (i in 0 until (w / 44).toInt() + 2) drawRect(Color.White.opacity(0.05f), Offset(i * 44f, 0f), Size(22f, h))
            // Desk
            val top = h * 0.62f
            drawRect(Brush.verticalGradient(listOf(colorHex(0xb07a46), colorHex(0x8d5a2e)), top, top + 16), Offset(0f, top), Size(w, 16f))
            drawRect(Brush.verticalGradient(listOf(colorHex(0x7a4b25), colorHex(0x4e2e15)), top + 16, h), Offset(0f, top + 16), Size(w, h * 0.38f - 16))
        }
        // Sideways on a tablet the window hangs just right of the play column, below the HUD rails.
        // Upright, it's part of the play area (the shelf row).
        if (w > h) PorcusWindow(Modifier.position(min(w - 66, w / 2 + ArcadeLayout.columnWidth / 2 + 90), h * 0.32f))
    }
}

/** The bedroom window with the night sky and the moon. */
@Composable
private fun PorcusWindow(modifier: Modifier = Modifier) {
    PtCanvas(modifier.size(104.dp, 108.dp)) {
        val w = 104f
        val h = 108f
        val c = Offset(w / 2, h / 2)
        drawRoundRect(Brush.verticalGradient(listOf(colorHex(0x1d2a5c), colorHex(0x4a4f8f)), 0f, h), Offset.Zero, Size(w, h), CornerRadius(10f))
        val moon = Offset(c.x + 22, c.y - 26)
        drawCircle(Brush.radialGradient(0f to colorHex(0xfff4c9).opacity(0.8f), 0.6f to colorHex(0xfff4c9).opacity(0.3f), 1f to Color.Transparent,
            center = moon, radius = 30f), 30f, moon)
        drawCircle(colorHex(0xfff4c9), 17f, moon)
        val xs = listOf(-40, -20, 10, -46, 34, -8)
        val ys = listOf(-40, 10, 30, 22, 26, -44)
        for (i in 0 until 6) drawCircle(Color.White.opacity(0.8f), 1.25f, Offset(c.x + xs[i], c.y + ys[i]))
        drawRect(colorHex(0xe9d7b8), Offset(c.x - 3, 0f), Size(6f, h))
        drawRect(colorHex(0xe9d7b8), Offset(0f, c.y - 3), Size(w, 6f))
        drawRoundRect(colorHex(0xe9d7b8), Offset.Zero, Size(w, h), CornerRadius(10f), style = Stroke(8f))
    }
}

// MARK: - Porcus himself

private val pink = listOf(colorHex(0xffc4d6), colorHex(0xf28aa8), colorHex(0xc9587a))

/** A pink ceramic piggy bank, side-on, facing left: coin slot on his back, curly tail, blushing
 *  cheeks. `fat` (0…1) rounds him out as coins go in. Drawn in a 280 × 220 box. */
@Composable
private fun PorcusPig(playing: Boolean, mood: PorcusModel.Mood, fat: Float, modifier: Modifier = Modifier) {
    var blink by remember { mutableStateOf(false) }
    LaunchedEffect(playing) {
        while (playing) {
            delay((Random.nextDouble(2.2, 4.5) * 1000).toLong())
            blink = true
            delay(140)
            blink = false
        }
    }
    val f by animateFloatAsState(fat, swiftSpring(0.3, 0.5), label = "fat")
    val gulp = mood == PorcusModel.Mood.gulp
    val moodSpec = swiftSpring<Float>(0.25, 0.6)
    val snoutH by animateFloatAsState(if (gulp) 50f else 56f, moodSpec, label = "snout")
    val cheekD by animateFloatAsState(if (gulp) 32f else 24f, moodSpec, label = "cheek")
    val cheekA by animateFloatAsState(if (gulp) 0.75f else 0.45f, moodSpec, label = "cheekA")
    val tail by animateFloatAsState(if (mood == PorcusModel.Mood.happy) 20f else 0f, moodSpec, label = "tail")
    val blinkF by animateFloatAsState(if (blink) 1f else 0f, easeInOut(0.08), label = "blink")
    val measurer = rememberTextMeasurer()
    PtCanvas(modifier.size(280.dp, 220.dp)) {
        val cx = 140f
        val cy = 110f
        val bw = 200 + f * 26
        val bh = 138 + f * 18
        // Legs
        val lx = listOf(-62f, -30f, 34f, 66f)
        for (i in 0 until 4) {
            val c = Offset(cx + lx[i] * (bw / 200), cy + bh * 0.42f)
            drawRoundRect(if (i % 2 == 0) pink[2] else pink[1], Offset(c.x - 15, c.y - 20), Size(30f, 40f), CornerRadius(9f))
        }
        // Tail (turned about the pig's middle when he's happy, as SwiftUI turns the offset frame)
        rotate(tail, Offset(cx, cy)) {
            val o = Offset(cx + bw * 0.52f - 15, cy - bh * 0.08f - 15)
            drawPath(pTail(Rect(o, Size(30f, 30f))), pink[2], style = Stroke(6f, cap = StrokeCap.Round))
        }
        // Body
        drawOval(Brush.radialGradient(0f to pink[0], 4f / (bw * 0.62f) to pink[0], (4f / (bw * 0.62f) + 1f) / 2 to pink[1], 1f to pink[2],
            center = Offset(cx - bw / 2 + bw * 0.38f, cy - bh / 2 + bh * 0.3f), radius = bw * 0.62f),
            Offset(cx - bw / 2, cy - bh / 2), Size(bw, bh))
        val hc = Offset(cx - bw * 0.06f, cy - bh * 0.3f)
        rotate(-10f, hc) { drawOval(Color.White.opacity(0.35f), Offset(hc.x - bw * 0.18f, hc.y - bh * 0.08f), Size(bw * 0.36f, bh * 0.16f)) }
        // Coin slot
        val sc = Offset(cx + bw * 0.06f, cy - bh * 0.44f)
        drawRoundRect(colorHex(0x5a1c33), Offset(sc.x - 26, sc.y - 5), Size(52f, 10f), CornerRadius(5f))
        drawRoundRect(pink[2], Offset(sc.x - 26, sc.y - 5), Size(52f, 10f), CornerRadius(5f), style = Stroke(2f))
        // Ears (back, front)
        fun ear(w: Float, h: Float, deg: Float, c: Offset, col: Color) {
            rotate(deg, c) { drawPath(pEar(Rect(c.x - w / 2, c.y - h / 2, c.x + w / 2, c.y + h / 2)), col) }
        }
        ear(34f, 40f, -18f, Offset(cx - bw * 0.26f, cy - bh * 0.48f), pink[2])
        ear(36f, 44f, -30f, Offset(cx - bw * 0.36f, cy - bh * 0.44f), pink[1])
        // Snout
        val nc = Offset(cx - bw * 0.5f, cy - bh * 0.02f)
        drawOval(Brush.verticalGradient(listOf(pink[0], pink[1]), nc.y - snoutH / 2, nc.y + snoutH / 2), Offset(nc.x - 23, nc.y - snoutH / 2), Size(46f, snoutH))
        drawOval(pink[2], Offset(nc.x - 23, nc.y - snoutH / 2), Size(46f, snoutH), style = Stroke(2.5f))
        for (s in listOf(-1f, 1f)) drawRoundRect(colorHex(0x8a2e4f), Offset(nc.x + s * 8.5f - 4, nc.y - 7), Size(8f, 14f), CornerRadius(4f))
        // Eye
        val ec = Offset(cx - bw * 0.3f, cy - bh * 0.17f)
        when (mood) {
            PorcusModel.Mood.happy -> drawPath(pSmileArc(Rect(ec.x - 12, ec.y - 6, ec.x + 12, ec.y + 6)), colorHex(0x3a1424), style = Stroke(5f, cap = StrokeCap.Round))
            PorcusModel.Mood.cough -> drawTextPt(measurer, "✕", luFont(22f).copy(color = colorHex(0x3a1424)), ec)
            else -> {
                val eh = 28f + (3f - 28f) * blinkF
                drawOval(Color.White, Offset(ec.x - 12, ec.y - eh / 2), Size(24f, eh))
                if (blinkF < 0.5f) {
                    drawCircle(colorHex(0x2a1020), 7f, Offset(ec.x - 3, ec.y + 2))
                    drawCircle(Color.White, 2.5f, Offset(ec.x - 6, ec.y - 2))
                }
                if (mood == PorcusModel.Mood.sad) {
                    val bc = Offset(ec.x, ec.y - 18)
                    rotate(-16f, bc) { drawRoundRect(colorHex(0x3a1424), Offset(bc.x - 13, bc.y - 2.5f), Size(26f, 5f), CornerRadius(2.5f)) }
                }
            }
        }
        // Cheek
        drawCircle(colorHex(0xff6f91).opacity(cheekA), cheekD / 2, Offset(cx - bw * 0.3f, cy + bh * 0.1f))
        // Mouth
        val mc = Offset(cx - bw * 0.36f, cy + bh * 0.22f)
        val mouth = colorHex(0x8a2e4f)
        when (mood) {
            PorcusModel.Mood.happy, PorcusModel.Mood.gulp -> {
                val mh = if (gulp) 10f else 16f
                drawOval(mouth, Offset(mc.x - 11, mc.y - mh / 2), Size(22f, mh))
            }
            PorcusModel.Mood.cough -> drawOval(mouth, Offset(mc.x - 9, mc.y - 10), Size(18f, 20f))
            PorcusModel.Mood.sad -> drawPath(pSmileArc(Rect(mc.x - 9, mc.y - 3.5f, mc.x + 9, mc.y + 3.5f)), mouth, style = Stroke(4f, cap = StrokeCap.Round))
            PorcusModel.Mood.calm -> rotate(180f, mc) {
                drawPath(pSmileArc(Rect(mc.x - 10, mc.y - 4, mc.x + 10, mc.y + 4)), mouth, style = Stroke(4f, cap = StrokeCap.Round))
            }
        }
    }
}

private fun pEar(r: Rect): Path = Path().apply {
    moveTo(r.left, r.bottom)
    quadraticTo(r.left, r.top + r.height * 0.2f, r.center.x, r.top)
    quadraticTo(r.right, r.top + r.height * 0.3f, r.right, r.bottom)
    close()
}

private fun pTail(r: Rect): Path = Path().apply {
    val w = r.width
    val h = r.height
    val x0 = r.left
    val y0 = r.top
    moveTo(x0, y0 + h / 2)
    cubicTo(x0 + w * 0.4f, y0 + h, x0 + w, y0 + h * 0.6f, x0 + w * 0.8f, y0)
    cubicTo(x0 + w * 0.6f, y0 - h * 0.2f, x0 + w * 0.4f, y0, x0 + w * 0.45f, y0 + h * 0.3f)
    cubicTo(x0 + w * 0.5f, y0 + h * 0.6f, x0 + w, y0 + h * 0.7f, x0 + w, y0 + h * 0.45f)
}

/** ∩ — an arc up from the bottom corners. */
private fun pSmileArc(r: Rect): Path = Path().apply {
    moveTo(r.left, r.bottom)
    quadraticTo(r.center.x, r.top - r.height * 0.8f, r.right, r.bottom)
}

// MARK: - View

@Composable
fun PorcusView(onClose: () -> Unit) {
    val model = remember { PorcusModel() }
    ArcadeShell(model, GameID.porcus.spec!!, accent = Lu.coral,
        onClose = { LibraryVoice.stop(); onClose() }, backdrop = { PorcusRoom() }) { PorcusPlay(model) }
    DisposableEffect(Unit) { onDispose { LibraryVoice.stop() } }
}


@Composable
private fun PorcusPlay(model: PorcusModel) {
    val pigFrame = remember { arrayOf(Rect.Zero) }
    var hover by remember { mutableStateOf(false) }
    val hudOnTop = LocalLudusHUDOnTop.current
    var plunk by remember { mutableStateOf(false) }
    LaunchedEffect(model.plinks) {
        if (model.plinks == 0) return@LaunchedEffect
        plunk = true
        delay(250)
        plunk = false
    }
    val t = model.task
    Column(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        HUDSpace(54f)
        Shelf(model, hudOnTop)
        Box(Modifier.padding(top = 26.dp).fillMaxWidth().heightIn(min = 70.dp), contentAlignment = Alignment.Center) { Bubble(model) }
        // Porcus grows into whatever room the screen has, and sits at the bottom of it, just above the coins.
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).heightIn(min = 250.dp)) {
            val gw = maxWidth.value
            val gh = maxHeight.value
            val k = max(1f, min(min(gh / 250, (gw - 12) / 290), 1.45f))
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                Box(Modifier.fillMaxWidth().height((250 * k).dp).marketFrame { pigFrame[0] = it }, contentAlignment = Alignment.Center) {
                    PigZone(model, k, hover, plunk)
                }
            }
        }
        Bottom(model, pigFrame, setHover = { hover = it })
    }
}

/** The shelf: the prize standing on it with its price tag hanging below, and the prizes
 *  already bought lined up beside it. */
@Composable
private fun Shelf(model: PorcusModel, hudOnTop: Boolean) {
    val t = model.task
    Box(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val grow by animateFloatAsState(if (model.stage == PorcusModel.Stage.done && model.mood == PorcusModel.Mood.happy) 1.25f else 1f,
                    swiftSpring(0.3, 0.45), label = "prize")
                AnimatedContent(model.serial to model.task.prize.emoji, contentKey = { it.first }, transitionSpec = {
                    (fadeIn(swiftSpring(0.4, 0.7)) + scaleIn(swiftSpring(0.4, 0.7))) togetherWith (fadeOut(swiftSpring(0.4, 0.7)) + scaleOut(swiftSpring(0.4, 0.7))) using androidx.compose.animation.SizeTransform(clip = false)
                }, modifier = Modifier.width(88.dp), contentAlignment = Alignment.Center, label = "prize") { (s, emoji) ->
                    Box(Modifier.width(88.dp), contentAlignment = Alignment.Center) {
                        LuText(emoji, sysFont(52f), modifier = Modifier.graphicsLayer { val g = if (s == model.serial) grow else 1f; scaleX = g; scaleY = g })
                    }
                }
                Row(Modifier.weight(1f).padding(end = 112.dp)) {
                    val shown = model.shelf.takeLast(7)
                    shown.forEachIndexed { i, e ->
                        key(i) {
                            val a = remember { Animatable(0f) }
                            LaunchedEffect(Unit) { a.animateTo(1f, swiftSpring(0.4, 0.6)) }
                            LuText(e, sysFont(24f), modifier = Modifier.graphicsLayer {
                                val s = 0.2f + 0.8f * a.value; scaleX = s; scaleY = s; alpha = a.value.coerceIn(0f, 1f)
                            })
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth()) {
                Box(Modifier.padding(end = 112.dp).fillMaxWidth().height(10.dp).drawBehind {
                    drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xa06a3a), colorHex(0x6e4524))), cornerRadius = CornerRadius(3 * density))
                })
                PriceTag(usMoney(t.price), Modifier.offset(14.dp, 12.dp).graphicsLayer {
                    rotationZ = -6f
                    alpha = if (t.kind == PorcusTask.Kind.interest) 0f else 1f
                })
            }
        }
        // Upright, the window sits in the gap the shelf leaves for it (sideways, the room draws it).
        if (hudOnTop) Box(Modifier.align(Alignment.TopEnd).overlayHeight()) { PorcusWindow(Modifier.padding(top = 4.dp)) }
    }
}

/** A paper price tag with a punched hole. */
@Composable
private fun PriceTag(text: String, modifier: Modifier) {
    LuText(text, luFont(24f), colorHex(Lu.inkDark), maxLines = 1,
        modifier = modifier.drawBehind {
            val k = density
            val p = pTagShape(Rect(0f, 0f, size.width, size.height), k)
            drawPath(p, colorHex(0xfdf3d7))
            drawPath(p, colorHex(0x9c7b33), style = Stroke(2 * k))
        }.padding(start = 16.dp, end = 10.dp, top = 3.dp, bottom = 3.dp))
}

private fun pTagShape(r: Rect, k: Float): Path = Path().apply {
    fillType = PathFillType.EvenOdd
    val n = 12 * k
    moveTo(r.left + n, r.top)
    lineTo(r.right - 4 * k, r.top)
    quadraticTo(r.right, r.top, r.right, r.top + 4 * k)
    lineTo(r.right, r.bottom - 4 * k)
    quadraticTo(r.right, r.bottom, r.right - 4 * k, r.bottom)
    lineTo(r.left + n, r.bottom)
    lineTo(r.left, r.center.y)
    close()
    addOval(Rect(r.left + 6 * k, r.center.y - 3 * k, r.left + 12 * k, r.center.y + 3 * k))
}

@Composable
private fun Bubble(model: PorcusModel) {
    val t = model.task
    MarketBubble(Modifier.fillMaxWidth(), fill = 0xfdf6e3) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LuText(model.say, luFont(if (t.line.length > 60) 17f else 20f, Heavy), colorHex(Lu.inkDark), maxLines = 3, minimumScaleFactor = 0.7f)
                AnimatedVisibility(model.reveal, enter = fadeIn(easeOut(0.2)), exit = fadeOut(easeOut(0.2))) {
                    LuText(t.explain, luFont(16f, Heavy), colorHex(0x2f7a3a), maxLines = 2, minimumScaleFactor = 0.7f)
                }
            }
            LibrarySpeakerButton(size = 40f) { model.sayAgain() }
        }
    }
}

@Composable
private fun PigZone(model: PorcusModel, k: Float, hover: Boolean, plunk: Boolean) {
    val fat = min(1f, (model.sum + model.task.saved).toFloat() / max(1, model.task.price))
    val hov by animateFloatAsState(if (hover) 1.24f else 1.16f, swiftSpring(0.25, 0.6), label = "hover")
    val pl by animateFloatAsState(if (plunk) 1f else 0f, swiftSpring(0.2, 0.5), label = "plunk")
    val shake = remember { Animatable(model.lastMiss.toFloat()) }
    LaunchedEffect(model.lastMiss) { shake.animateTo(model.lastMiss.toFloat(), com.timpsonlyceum.ludus.core.linear(0.5)) }
    Box(contentAlignment = Alignment.Center) {
        Box(Modifier
            .graphicsLayer { translationX = marketShake(shake.value) * density }
            .graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 1f)
                scaleX = 1f + 0.05f * pl; scaleY = 1f - 0.05f * pl
            }
            .graphicsLayer { scaleX = hov * k; scaleY = hov * k }
            .semantics { contentDescription = "Porcus the piggy bank" }
            .tap("Porcus the piggy bank") { model.shakeOut() }
            .testTag("porcus")) {
            PorcusPig(model.phase == ArcadeModel.Phase.playing, model.mood, fat)
        }
        // Coins coughed back out
        if (model.mood == PorcusModel.Mood.cough && !LudusMotion.reduced) {
            MarketSparks(model.lastMiss, glyphs = listOf("🪙"), radius = 120f)
        }
        MarketSparks(model.sparks, glyphs = listOf("💕", "✨", "🪙"), radius = 110f)
        ChalkTag(model, Modifier.offset((28 * k).dp, (40 * k).dp))
        // Taught after the first overshoot: tapping him gives the last coin back.
        AnimatedVisibility(model.takeBackHint && model.stage == PorcusModel.Stage.feeding,
            enter = fadeIn(easeOut(0.2)) + scaleIn(easeOut(0.2)), exit = fadeOut(easeOut(0.2)) + scaleOut(easeOut(0.2)),
            modifier = Modifier.offset(y = (-112 * k).dp)) {
            LuText("👆 Too many? Tap me — one coin comes back out!", luFont(14f, Heavy), colorHex(Lu.inkDark), maxLines = 1,
                modifier = Modifier.fixedSize().drawBehind {
                    val r = CornerRadius(size.height / 2)
                    drawRoundRect(colorHex(0xfdf3d7), cornerRadius = r)
                    drawRoundRect(colorHex(0x9c7b33), cornerRadius = r, style = Stroke(2 * density))
                }.padding(horizontal = 10.dp, vertical = 5.dp))
        }
    }
}

/** The chalk tag on his side: the running total, or "?" once you must count yourself. */
@Composable
private fun ChalkTag(model: PorcusModel, modifier: Modifier) {
    val t = model.task
    val text = if (t.kind == PorcusTask.Kind.goal || t.kind == PorcusTask.Kind.interest) {
        usMoney(t.saved) + if (model.fed.isEmpty()) "" else " + ?"
    } else if (t.showTotal) usMoney(model.sum) else if (model.fed.isEmpty()) "0¢" else "?"
    LuText(text, luFont(22f).mono(), Color.White, maxLines = 1, modifier = modifier.drawBehind {
        val k = density
        drawRoundRect(colorHex(0x2f3b33), cornerRadius = CornerRadius(8 * k))
        drawRoundRect(colorHex(0xa07a46), Offset(1.5f * k, 1.5f * k), Size(size.width - 3 * k, size.height - 3 * k), CornerRadius(6.5f * k), style = Stroke(3 * k))
    }.padding(horizontal = 12.dp, vertical = 4.dp))
}

@Composable
private fun Bottom(model: PorcusModel, pigFrame: Array<Rect>, setHover: (Boolean) -> Unit) {
    val t = model.task
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.height(78.dp), contentAlignment = Alignment.Center) {
            androidx.compose.animation.AnimatedVisibility(model.reveal, enter = fadeIn(easeOut(0.2)) + scaleIn(easeOut(0.2), 0.8f),
                exit = fadeOut(easeOut(0.2)) + scaleOut(easeOut(0.2), 0.8f)) {
                // A set of coins that works.
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        AnswerMark(AnswerVerdict.right, 18.dp)      // the answer, by shape as well as the green
                        LuText(if (t.kind == PorcusTask.Kind.fewest) "FEWEST COINS" else "THIS WORKS", luFont(13f, Heavy).tracking(2f),
                            colorHex(Lu.ink).opacity(0.8f))
                    }
                    // One piece per kind with its count ("× 3"), so even $5 in bills fits the width.
                    val f = usFewest(t.target, t.tray)
                    Row(Modifier.drawBehind { drawRoundRect(colorHex(Lu.mint).opacity(0.85f), cornerRadius = CornerRadius(14 * density)) }.padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        for (k in t.tray.sortedDescending().filter { it in f }) {
                            val n = f.count { it == k }
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                                USMoneyView(k, if (k.isBill) 34f else 40f, true)
                                if (n > 1) LuText("× $n", luFont(18f, Heavy), colorHex(Lu.inkDark))
                            }
                        }
                    }
                }
            }
            if (!model.reveal) {
                // What's already gone in, small (so you can recount); a long run shows its last
                // dozen and how many more.
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (model.fed.size > 12) LuText("+${model.fed.size - 12}", luFont(15f, Heavy), colorHex(Lu.ink))
                    for (k in model.fed.takeLast(12)) {
                        USMoneyView(k, if (k.isBill) 20f else if (model.fed.size > 9) 24f else 30f, t.showValues)
                    }
                }
            }
        }
        Tray(model, pigFrame, setHover)
        if (model.needsPay) {
            val ready = model.fed.isNotEmpty() && model.stage == PorcusModel.Stage.feeding
            LudusButton("Pay 🛒", Modifier.graphicsLayer { alpha = if (ready) 1f else 0.85f }.testTag("pay"),
                fill = if (ready) listOf(Lu.mint, 0x3f8f4a) else listOf(Lu.silver, 0xa79f8b),
                shadow = if (ready) 0x2a6a33 else 0x6f6857, fullWidth = true) { model.pay() }
        }
    }
}

/** The coin tray: one stack per kind; drag a coin to Porcus's slot (or tap the stack). */
@Composable
private fun Tray(model: PorcusModel, pigFrame: Array<Rect>, setHover: (Boolean) -> Unit) {
    val t = model.task
    val dens = androidx.compose.ui.platform.LocalDensity.current.density
    key(model.serial) {
        Box(Modifier.fillMaxWidth()
            .dropShadow(RoundedCornerShape(20.dp), Color.Black.opacity(0.35f), 6.dp, y = 4.dp)
            .drawBehind {
                val k = density
                drawRoundRect(Brush.verticalGradient(listOf(colorHex(0x2f5e46), colorHex(0x1f4232))), cornerRadius = CornerRadius(20 * k))
                drawRoundRect(colorHex(0xc9a46a), Offset(2 * k, 2 * k), Size(size.width - 4 * k, size.height - 4 * k), CornerRadius(18 * k), style = Stroke(4 * k))
            }
            .padding(10.dp)) {
            val onDrag: (Offset?) -> Unit = { p -> setHover(p != null && pigFrame[0].grow(20 * dens).contains(p)) }
            val dropOn: (USMoney) -> (Offset) -> Boolean = { k -> { p ->
                if (pigFrame[0].grow(30 * dens).contains(p)) { model.feed(k); true } else false
            } }
            if (t.tray == listOf(USMoney.penny)) {
                // Pennies-only rounds lay out ten single pennies to count off one by one.
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (row in 0 until 2) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (col in 0 until 5) {
                                val i = row * 5 + col
                                Box(Modifier.weight(1f).heightIn(min = 50.dp), contentAlignment = Alignment.Center) {
                                    PtCanvas(Modifier.size(46.dp)) {
                                        drawCircle(Color.White.opacity(0.18f), 22f, Offset(23f, 23f),
                                            style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))))
                                    }
                                    androidx.compose.animation.AnimatedVisibility(i < 10 - model.fed.size,
                                        enter = fadeIn(swiftSpring(0.3, 0.7)) + scaleIn(swiftSpring(0.3, 0.7), 0.3f),
                                        exit = fadeOut(swiftSpring(0.3, 0.7)) + scaleOut(swiftSpring(0.3, 0.7), 0.3f)) {
                                        MarketDraggable(model.stage == PorcusModel.Stage.feeding, USMoney.penny.spokenValue, onDrag,
                                            dropOn(USMoney.penny), { model.feed(USMoney.penny) }, Modifier.testTag("coin.1")) {
                                            USMoneyView(USMoney.penny, 58f, t.showValues)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // SwiftUI's HStack gives each stack an equal share but never less than its minWidth:
                // the bill keeps its 110 pt and the coins share the rest (equal weights squeezed
                // the bill to a fifth and pushed it out past the tray's edge).
                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                val total = maxWidth.value - 8f * (t.tray.size - 1)
                val bills = t.tray.count { it.isBill }
                val billW = if (bills > 0) kotlin.math.max(110f, total / t.tray.size) else 0f
                val coinW = (total - billW * bills) / kotlin.math.max(1, t.tray.size - bills)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    for (k in t.tray) {
                        Box(Modifier.width((if (k.isBill) billW else coinW).dp), contentAlignment = Alignment.Center) {
                            Box(Modifier.widthIn(min = if (k.isBill) 110.dp else 52.dp).heightIn(min = 64.dp), contentAlignment = Alignment.Center) {
                                if (!k.isBill) {
                                    for (i in 0 until 3) USMoneyView(k, 58f, false, Modifier.offset(y = ((3 - i) * 3).dp).graphicsLayer { alpha = 0.9f })
                                } else {
                                    USMoneyView(k, 50f, false, Modifier.offset(3.dp, 4.dp).graphicsLayer { alpha = 0.9f })
                                }
                                key(k, model.plinks) {
                                    MarketDraggable(model.stage == PorcusModel.Stage.feeding, k.spokenValue, onDrag, dropOn(k), { model.feed(k) },
                                        Modifier.testTag("coin.${k.cents}")) {
                                        USMoneyView(k, if (k.isBill) 50f else 58f, t.showValues)
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }
}
