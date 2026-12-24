package com.timpsonlyceum.ludus.games.forum

import com.timpsonlyceum.ludus.core.ludusSafeInsets
import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.plainDisabled
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.AnswerMark
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.GameID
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
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.easeIn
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
import com.timpsonlyceum.ludus.kit.ludusMirrorBleed
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// MARK: - Time Guard (TimeGuardView.swift · Forum · History)
//
// A clumsy time-wizard keeps dropping things from the wrong time into history. Each round you stand
// IN a painted scene from one era with things placed where they belong; exactly ONE is from the
// wrong time. Tap it and a time-portal zaps it home while the locals cheer. A miss lights up the
// intruder and the Time Guard says why in one line.

// MARK: Intruders

private class TGIntruder(val emoji: String, val tier: Int, val bad: Set<TGEra>, val why: String)

private val tgAll = TGEra.entries.toSet()
private val tgNotDiner = tgAll - TGEra.diner
private val tgOldWorld = setOf(TGEra.rome, TGEra.feast, TGEra.egypt, TGEra.castle)
private val tgBefore1800 = tgAll - setOf(TGEra.west, TGEra.diner)

private fun tgFood(e: String, name: String) =
    TGIntruder(e, 2, tgOldWorld, "$name came from the Americas — no one here had any before 1492!")

private val tgIntruders: List<TGIntruder> = listOf(
    // Tier 0 — blatant modern gadgets (level I uses only these).
    TGIntruder("📱", 0, tgAll, "Smartphones are from our time!"),
    TGIntruder("💻", 0, tgAll, "Laptop computers came in the 1980s!"),
    TGIntruder("🎮", 0, tgAll, "Home video games came in the 1970s!"),
    TGIntruder("🚀", 0, tgNotDiner, "Space rockets are from modern times!"),
    TGIntruder("📺", 0, tgNotDiner, "TVs are from modern times!"),
    TGIntruder("✈️", 0, tgNotDiner, "Planes first flew in 1903!"),
    TGIntruder("🚁", 0, tgNotDiner, "Helicopters are from modern times!"),
    TGIntruder("🚗", 0, tgBefore1800, "Cars hadn't been invented yet!"),
    // Tier 1 — inventions of the 1800s and 1900s.
    TGIntruder("💡", 1, tgBefore1800, "Light bulbs came in the 1800s!"),
    TGIntruder("🚲", 1, tgBefore1800, "Bicycles came in the 1800s!"),
    TGIntruder("📷", 1, tgBefore1800, "Cameras came in the 1800s!"),
    TGIntruder("🚂", 1, tgBefore1800, "Steam trains came in the 1800s!"),
    TGIntruder("🧸", 1, tgNotDiner, "Teddy bears came in 1902!"),
    TGIntruder("🛹", 1, tgNotDiner, "Skateboards came in the 1950s!"),
    TGIntruder("🎧", 1, tgNotDiner, "Headphones are from modern times!"),
    TGIntruder("🚦", 1, tgNotDiner, "Traffic lights are over 100 years old!"),
    TGIntruder("💿", 1, tgAll, "CDs came in the 1980s!"),
    TGIntruder("🖥️", 1, tgAll, "Home computers came in the 1970s and 80s!"),
    // Tier 2 — food from the Americas at Old-World tables (Columbus crossed in 1492).
    tgFood("🍅", "Tomatoes"), tgFood("🥔", "Potatoes"), tgFood("🌽", "Corn"),
    tgFood("🌶️", "Chili peppers"), tgFood("🍍", "Pineapples"), tgFood("🥑", "Avocados"),
    tgFood("🥜", "Peanuts"), tgFood("🦃", "Turkeys"),
    TGIntruder("🍫", 2, tgOldWorld, "Chocolate is made from cacao from the Americas — no one here had it before 1492!"),
    // Tier 3 — subtler: older inventions, still too late for the scene.
    TGIntruder("👓", 3, setOf(TGEra.rome, TGEra.feast, TGEra.egypt, TGEra.cave), "Glasses were invented about 700 years ago!"),
    TGIntruder("🔭", 3, tgBefore1800, "Telescopes were invented about 400 years ago!"),
    TGIntruder("✏️", 3, tgBefore1800, "Pencils came about 450 years ago!"),
    TGIntruder("🎻", 3, tgBefore1800, "Violins came about 500 years ago!"),
    TGIntruder("⚔️", 3, setOf(TGEra.cave), "Metal swords came long after the Ice Age!"),
    TGIntruder("📜", 3, setOf(TGEra.cave), "Writing came long after the Ice Age!"),
    TGIntruder("🛞", 3, setOf(TGEra.cave), "The wheel came long after the Ice Age!"),
)

/** Level I's Roman things: the unmistakably old-looking ones. */
private val tgClassicRome = listOf("#amphora", "#scutum", "⚔️", "🐎", "📜", "🐐", "#wreath", "🍇", "#coin")

/** Blatant, instantly-recognisable gadgets for level I. */
private val tgLevelOne = setOf("📱", "🚗", "📺", "🚀", "🎮", "💻", "✈️")

// MARK: Rounds

private enum class TGKind { spot, two, `when` }

private class TGItem(val id: Int, val key: String, val slot: TGSlot, val intruder: Boolean)

private class TGRound(val scene: TGSceneDef, val kind: TGKind, val items: List<TGItem>, val intruders: List<TGIntruder>, val whens: List<String>) {
    val intruderIDs: Set<Int> get() = items.filter { it.intruder }.map { it.id }.toSet()
    fun why(item: TGItem): String? = intruders.firstOrNull { it.emoji == item.key }?.why
    /** The line said after a "when" round. */
    val whenLine: String get() = "It's ${tgPhrase(scene.era)} — ${scene.`when`.lowercase()}!"
}

private object TGGen {
    /** A round in `era` with `n` things, `k` of them intruders of `tier` (k = 0: a "when" round). */
    fun round(era: TGEra, tier: Int, n: Int, k: Int, classic: Boolean, avoid: String?): TGRound? {
        val scene = tgScene(era)
        val slots = scene.slots.diceShuffled().toMutableList()
        val items = ArrayList<TGItem>()
        fun place(key: String, intruder: Boolean): Boolean {
            val i = slots.indexOfFirst { tgFits(key, it) }
            if (i < 0) return false
            items.add(TGItem(items.size, key, slots[i], intruder))
            slots.removeAt(i)
            return true
        }
        val chosen = ArrayList<TGIntruder>()
        if (k > 0) {
            var pool = tgIntruders.filter { it.tier == tier && era in it.bad && it.emoji !in scene.things && it.emoji != avoid }
            if (classic) pool = pool.filter { it.emoji in tgLevelOne }
            for (cand in pool.diceShuffled()) {
                if (chosen.size < k && place(cand.emoji, true)) chosen.add(cand)
            }
            if (chosen.size != k) return null
        }
        val things = if (classic && era == TGEra.rome) tgClassicRome else scene.things
        for (t in things.diceShuffled()) if (items.size < n) place(t, false)
        if (items.size != n) return null
        var whens = emptyList<String>()
        if (k == 0) {
            val others = (tgScenes.map { it.`when` }.toSet() - scene.`when`).sorted().diceShuffled().take(2)
            whens = (listOf(scene.`when`) + others).sortedByDescending { tgAgeRank(it) }
        }
        return TGRound(scene, if (k == 0) TGKind.`when` else (if (k == 2) TGKind.two else TGKind.spot), items, chosen, whens)
    }

    fun selfCheck() {
        val problems = ArrayList<String>()
        for (s in tgScenes) {
            if (s.things.toSet().size != s.things.size) problems.add("dup thing in ${s.title}")
            for (t in s.things) if (tgIntruders.any { it.emoji == t && s.era in it.bad }) problems.add("$t is both right and wrong in ${s.title}")
            for (t in s.things) if (s.slots.none { tgFits(t, it) }) problems.add("$t has no slot in ${s.title}")
        }
        var rounds = 0
        for (era in TGEra.entries) for (tier in 0..3) for (n in 3..8) for (k in 0..2) for (classic in listOf(false, true)) {
            repeat(20) {
                val r = round(era, tier, n, k, classic, null) ?: return@repeat
                rounds += 1
                val wrong = r.items.filter { e -> tgIntruders.any { it.emoji == e.key && r.scene.era in it.bad } }
                if (wrong.size != k || r.items.count { it.intruder } != k || r.items.size != n
                    || r.items.map { it.key }.toSet().size != r.items.size
                    || !r.items.all { tgFits(it.key, it.slot) }
                    || (k == 0 && (r.whens.toSet().size != 3 || r.scene.`when` !in r.whens))) {
                    problems.add("${r.scene.title}: ${r.items.joinToString("") { it.key }}")
                }
            }
        }
        for (era in TGEra.entries) {
            val ok = (0 until 60).count { round(era, 0, 8, 1, false, null) != null }
            if (ok < 57) problems.add("full gadget rounds in $era: $ok/60")
        }
        LudusDebug.log("TG-SELFCHECK rounds=$rounds problems=${problems.size} ${problems.take(5)}")
    }
}

/** How the Time Guard names a scene in a sentence. */
private fun tgPhrase(e: TGEra): String = when (e) {
    TGEra.rome -> "a Roman street"
    TGEra.feast -> "a Roman feast"
    TGEra.egypt -> "Pharaoh's Egypt"
    TGEra.castle -> "a knight's castle"
    TGEra.west -> "a Wild West town"
    TGEra.diner -> "a 1950s diner"
    TGEra.cave -> "an Ice Age cave"
}

/** Orders the "how long ago" phrases, oldest first. */
private fun tgAgeRank(w: String): Int = w.filter { it.isDigit() }.toIntOrNull() ?: 0

// MARK: Model

private class TimeGuardModel : ArcadeModel(GameID.timeGuard.rawValue) {
    sealed class Stage {
        object asking : Stage()
        object zapped : Stage()
        data class missed(val tapped: Int?) : Stage()
    }

    var round by mutableStateOf(TGGen.round(TGEra.rome, 0, 3, 1, true, null)!!)
    var stage by mutableStateOf<Stage>(Stage.asking)
    var roundNo by mutableIntStateOf(0)
    var found by mutableStateOf<Set<Int>>(emptySet())
    var lastWhy by mutableStateOf("")
    var pickedWhen by mutableStateOf<Int?>(null)
    var tLeft by mutableDoubleStateOf(0.0)
    var perQ by mutableDoubleStateOf(0.0)

    init {
        if (LudusDebug.has("LUDUS_SELFCHECK")) TGGen.selfCheck()
    }

    /** The hourglass may drain (the scene has landed / the job has been said). */
    private var clockArmed = false
    private var lastKind: TGKind? = null

    /** About 75 s a level for a child: 10 a level, then 8 from V. */
    override fun perLevel(level: Int): Int = if (level <= 4) 10 else 8
    override fun onBegin() { lastKind = null; next() }

    val job: String
        get() = when (round.kind) {
            TGKind.spot -> "Tap the thing from the WRONG time!"
            TGKind.two -> "TWO things are from the wrong time — find both!"
            TGKind.`when` -> "When is this scene from?"
        }

    fun next() {
        val n = rampInt(3, 8, to = 8.5)
        val classic = d < 1.8
        val groups = listOf(listOf(TGEra.rome), listOf(TGEra.feast, TGEra.egypt, TGEra.castle), listOf(TGEra.west, TGEra.diner, TGEra.cave))
        val k = if (classic) 1 else if (chance(0.25, from = 5.2, to = 6.5)) 0 else if (chance(0.35, from = 7.2, to = 8.6)) 2 else 1
        var made: TGRound? = null
        for (attempt in 0 until 60) {
            if (made != null) break
            // DEBUG LUDUS_TG_ERA=<rome|feast|egypt|castle|west|diner|cave>: every scene in that era (captures).
            val era = LudusDebug.env("LUDUS_TG_ERA")?.let { n -> TGEra.entries.firstOrNull { it.name == n } }
                ?: groups[tier(listOf(1.0, 1.8, 3.0))].dicePick()!!
            if (k == 0 && era == round.scene.era) continue
            val t = if (classic) 0 else tier(listOf(1.0, 2.6, 3.8, 5.0))
            made = TGGen.round(era, t, n, k, classic, round.intruders.firstOrNull()?.emoji)
        }
        val fresh = made ?: TGGen.round(TGEra.rome, 0, min(n, 6), 1, false, null)!!
        round = fresh
        stage = Stage.asking
        found = emptySet(); lastWhy = ""; pickedWhen = null
        roundNo += 1
        val base = if (d >= 6.2) ramp(24.0, 9.0, from = 6.2, to = 10.5) else 0.0
        perQ = (if (round.kind == TGKind.two) (if (d >= 8) base * 1.6 else 0.0) else base) * timeScale
        tLeft = perQ
        clockArmed = false
        val thisRound = roundNo
        val arm: () -> Unit = { if (roundNo == thisRound) clockArmed = true }
        // The job is said when it changes (and on a run's first scene); the clock waits for it.
        val say = lastKind != round.kind
        lastKind = round.kind
        forumAfter(this, 0.6, { it.roundNo }) { m ->
            if (say) LibraryVoice.say(m.job, then = arm) else arm()
        }
    }

    /** After a zap or a miss: say why, then move on once he's done (never sooner than `minimum`). */
    private fun explainThenNext(line: String, minimum: Double) {
        val n = roundNo
        val shown = Main.now()
        LibraryVoice.say(line) {
            val wait = max(0.4, minimum - (Main.now() - shown))
            Main.after(wait) {
                if (phase == Phase.playing && roundNo == n) next()
            }
        }
    }

    fun tap(id: Int) {
        if (!(phase == Phase.playing && stage == Stage.asking && round.kind != TGKind.`when`)) return
        val item = if (id >= 0) round.items.firstOrNull { it.id == id } else null
        if (item == null) { fail(null); return }
        if (item.intruder) {
            if (id in found) return
            found = found + id
            lastWhy = round.why(item) ?: ""
            Sfx.play(SfxKind.sparkle)
            if (found == round.intruderIDs) {
                stage = Stage.zapped
                hit(if (round.kind == TGKind.two) 2 else 1)
                explainThenNext(lastWhy, 1.6)
            } else {
                Haptics.success()
                LibraryVoice.say("$lastWhy One more!")
            }
        } else {
            fail(id)
        }
    }

    fun pickWhen(i: Int) {
        if (!(phase == Phase.playing && stage == Stage.asking && round.kind == TGKind.`when`)) return
        pickedWhen = i
        if (round.whens[i] == round.scene.`when`) {
            stage = Stage.zapped
            hit()
            Sfx.play(SfxKind.sparkle)
            explainThenNext(round.whenLine, 1.6)
        } else {
            fail(null)
        }
    }

    private fun fail(tapped: Int?) {
        stage = Stage.missed(tapped)
        val line = if (round.kind == TGKind.`when`) round.whenLine
        else round.items.firstOrNull { it.intruder && it.id !in found }?.let { round.why(it) } ?: ""
        lastWhy = line
        val timeUp = tapped == null && pickedWhen == null
        val last = miss(reason = if (timeUp) "The hourglass ran out!" else "Out of hearts!", delay = 2.8)
        if (!last) explainThenNext(line, 2.4) else LibraryVoice.say(line)
    }

    fun tick(dt: Double) {
        if (!(phase == Phase.playing && stage == Stage.asking && perQ > 0 && clockArmed)) return
        tLeft -= dt
        if (tLeft <= 0) {
            tLeft = 0.0
            if (round.kind == TGKind.`when`) fail(null) else tap(-1)
        }
    }

    /** One decision per scene: a wrong "find TWO" scene slips on one of its two taps, at random. */
    private var botFor = -1
    private var botGood = true
    private var botSlipAt = 0
    override fun botAct(correct: Boolean) {
        if (stage != Stage.asking) return
        if (botFor != roundNo) { botFor = roundNo; botGood = correct; botSlipAt = LudusDice.botInt(0 until max(1, round.intruderIDs.size)) }
        if (round.kind == TGKind.`when`) {
            val right = round.whens.indexOf(round.scene.`when`)
            pickWhen(if (botGood) right else round.whens.indices.filter { it != right }.botPick()!!)
            return
        }
        val todo = round.items.filter { it.intruder && it.id !in found }
        val wrong = round.items.filter { !it.intruder }
        val good = botGood || found.size != botSlipAt
        tap(if (good) todo.botPick()!!.id else (wrong.botPick()?.id ?: -1))
    }
    override val botReady: Boolean get() = stage != Stage.asking || clockArmed
}

// MARK: View

@Composable
fun TimeGuardView(onClose: () -> Unit) {
    val model = remember { TimeGuardModel() }
    val scene = if (model.phase == ArcadeModel.Phase.intro) tgScene(TGEra.rome) else model.round.scene
    ArcadeShell(model, GameID.timeGuard.spec!!, accent = Lu.gold,
        onClose = { LibraryVoice.stop(); onClose() },
        backdrop = {
            // Above and below the play area: the scene's own sky and floor colours.
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().weight(1f).drawBehind { drawRect(colorHex(scene.top)) })
                Box(Modifier.fillMaxWidth().weight(1f).drawBehind { drawRect(colorHex(scene.bottom)) })
            }
        }) {
        Box(Modifier.fillMaxSize()) {
            key(model.roundNo) {
                val enter = remember { Animatable(if (model.roundNo <= 1) 1f else 0f) }
                LaunchedEffect(Unit) { enter.animateTo(1f, easeOut(0.35)) }
                // The scene runs up under the HUD to the screen's top edge (no flat band above it).
                val topIn = ludusSafeInsets.getTop(androidx.compose.ui.platform.LocalDensity.current)
                TGSceneView(model, Modifier.layout { m, c ->
                    val p = m.measure(c.copy(minHeight = c.minHeight + topIn, maxHeight = c.maxHeight + topIn))
                    layout(p.width, c.maxHeight) { p.place(0, -topIn) }
                }.graphicsLayer {
                    val s = 1.04f - 0.04f * enter.value
                    scaleX = s; scaleY = s
                    alpha = enter.value
                })
            }
            Column(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HUDSpace(58f)
                TGHeader(model)
                Spacer(Modifier.weight(1f))
                TGCaption(model)
            }
        }
    }
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(100)
            model.tick(0.1)
        }
    }
    DisposableEffect(Unit) { onDispose { LibraryVoice.stop() } }
}

/** A carved sign: where and when we are (hidden on a "when" round until it's answered), and the
 *  hourglass once there's a rush. */
@Composable
private fun TGHeader(model: TimeGuardModel) {
    val r = model.round
    val hide = r.kind == TGKind.`when` && model.stage == TimeGuardModel.Stage.asking
    Row(
        Modifier
            .fillMaxWidth()
            .dropShadow(RoundedCornerShape(14.dp), Color.Black.opacity(0.25f), 4.dp, 0.dp, 2.dp)
            .drawBehind {
                val k = density
                drawRoundRect(colorHex(0xf3e3c0).opacity(0.94f), cornerRadius = CornerRadius(14 * k))
                drawRoundRect(colorHex(Lu.goldLine), Offset(k, k), Size(size.width - 2 * k, size.height - 2 * k), CornerRadius(13 * k), style = Stroke(2 * k))
            }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            LuText(if (hide) "Where in time?" else r.scene.title, luSerif(22f, FontWeight.Black), colorHex(0x3a2412))
            LuText(if (hide) "READ THE SCENE" else r.scene.`when`.uppercase(), luFont(13f, Heavy).tracking(1.5f), colorHex(0x8a5a2a))
        }
        Spacer(Modifier.width(8.dp))   // iOS's Spacer() (8-pt minimum) in the spaced HStack
        if (r.kind == TGKind.two) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (i in 0 until 2) {
                    Symbol(if (i < model.found.size) "checkmark.circle.fill" else "circle.dashed", 20f,
                        colorHex(if (i < model.found.size) 0x3f8a3a else 0x8a5a2a), weight = FontWeight.Bold)
                }
            }
        }
        if (model.perQ > 0) TGHourglass(model.tLeft / model.perQ)
    }
}

/** The Time Guard himself, saying the job — or why, after a zap or a miss; on a "when" round, the
 *  three answers. */
@Composable
private fun TGCaption(model: TimeGuardModel) {
    val r = model.round
    val st = model.stage
    val mood = when (st) {
        TimeGuardModel.Stage.asking -> ForumMood.talk
        TimeGuardModel.Stage.zapped -> ForumMood.cheer
        is TimeGuardModel.Stage.missed -> ForumMood.oops
    }
    val (text, hex) = when (st) {
        TimeGuardModel.Stage.asking -> (if (model.lastWhy.isEmpty()) model.job else "Zapped one! " + model.lastWhy) to Lu.inkDark
        TimeGuardModel.Stage.zapped -> (if (r.kind == TGKind.`when`) "Yes! " + r.whenLine else "Zapped! " + model.lastWhy) to 0x2f6a2a
        is TimeGuardModel.Stage.missed -> (if (r.kind == TGKind.`when`) r.whenLine else "That one! " + model.lastWhy) to 0x9a3a1a
    }
    val shownEmoji: String? = if (st == TimeGuardModel.Stage.asking || r.kind == TGKind.`when`) null
    else r.items.firstOrNull { it.intruder && (st == TimeGuardModel.Stage.zapped || it.id !in model.found) }?.key
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (r.kind == TGKind.`when` && st == TimeGuardModel.Stage.asking) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                r.whens.forEachIndexed { i, w ->
                    Box(
                        Modifier
                            .weight(1f)
                            .tap(w) { model.pickWhen(i) }
                            .testTag("tg.when.$i")
                            .heightIn(min = 58.dp)
                            .dropShadow(RoundedCornerShape(14.dp), Color.Black.opacity(0.3f), 4.dp, 0.dp, 2.dp)
                            .drawBehind {
                                val k = density
                                drawRoundRect(colorHex(0xf3e3c0), cornerRadius = CornerRadius(14 * k))
                                drawRoundRect(colorHex(Lu.goldLine), Offset(k, k), Size(size.width - 2 * k, size.height - 2 * k), CornerRadius(13 * k), style = Stroke(2 * k))
                            }
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        LuText(w, luFont(15f, Heavy), colorHex(Lu.inkDark), maxLines = 2, minimumScaleFactor = 0.7f, align = TextAlign.Center)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
            ForumPerson(mood = mood, hat = ForumHat.helmet, tunic = 0x6a3fa0, skin = 0xf0c49a, size = 84f)
            Box(Modifier.weight(1f).padding(bottom = 22.dp).heightIn(min = 60.dp), contentAlignment = Alignment.CenterStart) {
                ForumBubble(Modifier.fillMaxWidth(), fill = 0xfdf6e3, tailX = 0.06f) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        // Right / wrong said by shape too, not only the green / red words.
                        if (st == TimeGuardModel.Stage.zapped) AnswerMark(AnswerVerdict.right, 24.dp)
                        if (st is TimeGuardModel.Stage.missed) AnswerMark(AnswerVerdict.wrong, 24.dp)
                        if (shownEmoji != null) TGThingGlyph(shownEmoji, 30f)
                        LuText(text, luFont(16f, Heavy), colorHex(hex), Modifier.weight(1f), maxLines = 3, minimumScaleFactor = 0.7f)
                        Spacer(Modifier.width(0.dp))   // iOS's Spacer(minLength: 0): one more spaced gap
                    }
                }
            }
        }
    }
}

/** A sand-glass that drains. */
@Composable
private fun TGHourglass(frac: Double) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        LuText("⏳", sysFont(22f))
        PtCanvas(Modifier.size(80.dp, 10.dp)) {
            drawRoundRect(colorHex(0xd9c49a), cornerRadius = CornerRadius(5f), size = Size(80f, 10f))
            val f = max(0.0, min(1.0, frac)).toFloat()
            drawRoundRect(colorHex(if (frac < 0.3) Lu.coral else 0xc98a2a), size = Size(80f * f, 10f), cornerRadius = CornerRadius(min(5f, 40f * f)))
        }
    }
}

// MARK: Scene

/** The painted scene, its locals and the things placed in it. */
@Composable
private fun TGSceneView(model: TimeGuardModel, modifier: Modifier) {
    var shake by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { snapshotFlow { model.lastMiss }.drop(1).collect { shake += 1 } }
    BoxWithConstraints(modifier.fillMaxSize().forumShake(shake, 9f, 0.4, cycles = 6f)) {
        val size = Size(maxWidth.value, maxHeight.value)
        val r = model.round
        TGScenePainting(r.scene.era, Modifier.fillMaxSize().ludusMirrorBleed())
        // The scene's locals, dressed for their time: they cheer on a zap and gasp on a miss.
        val mood = when (model.stage) {
            TimeGuardModel.Stage.asking -> ForumMood.idle
            TimeGuardModel.Stage.zapped -> ForumMood.cheer
            is TimeGuardModel.Stage.missed -> ForumMood.oops
        }
        r.scene.locals.forEachIndexed { i, l ->
            val hop = remember { Animatable(0f) }
            LaunchedEffect(model.stage == TimeGuardModel.Stage.zapped) {
                delay((i * 70).toLong())
                hop.animateTo(if (model.stage == TimeGuardModel.Stage.zapped) -10f else 0f, swiftSpring(0.28, 0.35))
            }
            ForumPerson(Modifier.position(l.x * size.width, l.y * size.height).graphicsLayer { translationY = hop.value * density },
                mood = mood, hat = l.folk.hat, tunic = l.folk.tunic, skin = l.folk.skin, size = tgPersonSize,
                beard = l.folk.beard, lookX = -l.side * 0.8f)
        }
        for (item in r.items) {
            val p = tgSlotPoint(item.slot, r.scene, size)
            TGThingView(item, tgGlyph(item.slot), model.stage, item.id in model.found, r.scene.era == TGEra.cave,
                r.kind != TGKind.`when`, Modifier.position(p.x, p.y)) { model.tap(item.id) }
        }
    }
}

private fun tgGlyph(s: TGSlot): Float = when (s.kind) {
    TGPlace.ground -> 56f
    TGPlace.sky -> 48f
    TGPlace.water -> 54f
    TGPlace.wall -> 44f
    TGPlace.small -> if (s.hand != null) 40f else 44f
}

/** An emoji, or a thing drawn in code ("#amphora"). */
@Composable
private fun TGThingGlyph(key: String, size: Float, modifier: Modifier = Modifier) {
    if (key.startsWith("#")) TGDrawnThing(key, size * 1.1f, modifier)
    else LuText(key, sysFont(size), modifier = modifier)
}

/** One thing in the scene. The intruder spins into a portal on a zap; on a miss the tapped one gets
 *  a ✗ and the intruder a glowing ring. */
@Composable
private fun TGThingView(
    item: TGItem, size: Float, stage: TimeGuardModel.Stage, found: Boolean, lamp: Boolean, active: Boolean,
    modifier: Modifier, action: () -> Unit,
) {
    val zapped = found
    val reveal = stage is TimeGuardModel.Stage.missed && item.intruder && !found
    val wrongTap = stage is TimeGuardModel.Stage.missed && stage.tapped == item.id
    val faded = active && stage != TimeGuardModel.Stage.asking && !item.intruder && !wrongTap
    val reduced = LudusMotion.reduced
    val zap by animateFloatAsState(if (zapped) 1f else 0f, easeIn(0.7), label = "zap")
    val rev by animateFloatAsState(if (reveal) 1f else 0f, swiftSpring(0.35, 0.5), label = "reveal")
    val wt by animateFloatAsState(if (wrongTap) 1f else 0f, swiftSpring(0.3, 0.5), label = "wrongTap")
    val fade by animateFloatAsState(if (faded) 0.6f else 1f, easeOut(0.3), label = "fade")
    val box = max(60f, size * 1.35f)
    Box(
        modifier
            .size(box.dp)
            .plainDisabled(active)   // `.disabled(!active)` on a plain Button
            .graphicsLayer { alpha = fade }
            .semantics {
                contentDescription = if (item.key.startsWith("#")) item.key.drop(1) else item.key
                stateDescription = if (zapped) "Zapped" else if (reveal) "From the wrong time" else if (wrongTap) "Wrong" else ""
            }
            .testTag("tg.item.${item.id}")
            .tap(enabled = active) { action() },
        contentAlignment = Alignment.Center,
    ) {
        if (lamp) {
            PtCanvas(Modifier.size((size * 1.6f).dp)) { sz ->
                val c = Offset(sz.width / 2, sz.height / 2)
                drawCircle(Brush.radialGradient(0f to colorHex(0xffd9a0).opacity(0.45f), 0.5f to colorHex(0xffb060).opacity(0.15f), 1f to Color.Transparent,
                    center = c, radius = size * 0.8f), size * 0.8f, c)
            }
        }
        if (item.slot.shadow) {
            PtCanvas(Modifier.size((size * 0.9f).dp, (size * 0.2f).dp).graphicsLayer { translationY = size * 0.48f * density }) { sz ->
                drawOval(Color.Black.opacity(0.22f), Offset.Zero, sz)
            }
        }
        if (zapped) {
            TGPortal(size * 1.5f)
            if (!reduced) TGSparks(size)
        }
        if (rev > 0.001f) {
            PtCanvas(Modifier.size((size * 1.5f).dp).graphicsLayer {
                val s = if (reduced) 1f else 1.8f - 0.8f * rev
                scaleX = s; scaleY = s
                alpha = rev.coerceIn(0f, 1f)
            }) { sz ->
                val c = Offset(sz.width / 2, sz.height / 2)
                // The glow (shadow radius 8) and the 5-pt gold ring.
                drawCircle(colorHex(Lu.gold).opacity(0.35f), sz.width / 2, c, style = Stroke(13f))
                drawCircle(colorHex(Lu.gold), sz.width / 2, c, style = Stroke(5f))
            }
            // The one that was from the wrong time: ✓ (the answer), not just a gold ring.
            AnswerMark(AnswerVerdict.right, 24.dp, Modifier.graphicsLayer {
                translationX = -size * 0.5f * density; translationY = -size * 0.5f * density
                alpha = rev.coerceIn(0f, 1f)
            })
        }
        TGThingGlyph(item.key, size, Modifier.graphicsLayer {
            rotationZ = if (!reduced) 540f * zap else 0f
            val s = (1f - 0.95f * zap) * (1f + 0.2f * rev)
            scaleX = s; scaleY = s
            alpha = 1f - zap
        })
        if (wt > 0.001f) {
            PtCanvas(Modifier.size(24.dp).graphicsLayer {
                translationX = size * 0.45f * density; translationY = -size * 0.45f * density
                scaleX = wt; scaleY = wt; alpha = wt.coerceIn(0f, 1f)
            }) {
                drawCircle(colorHex(Lu.coral), 12f, Offset(12f, 12f))
                drawLine(Color.White, Offset(7.5f, 7.5f), Offset(16.5f, 16.5f), 3f, StrokeCap.Round)
                drawLine(Color.White, Offset(16.5f, 7.5f), Offset(7.5f, 16.5f), 3f, StrokeCap.Round)
            }
        }
    }
}

/** The time-portal: a swirl that opens, spins and closes again. */
@Composable
private fun TGPortal(size: Float) {
    val t = remember { Animatable(0f) }
    val close = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { t.animateTo(1f, easeOut(0.9)) }
        close.animateTo(1f, easeIn(0.35, delay = 0.95))
    }
    val reduced = LudusMotion.reduced
    // Wider than the item it swirls over: unbounded, or it ellipsised to "…" (iOS lets it overflow).
    LuText("🌀", sysFont(size), modifier = Modifier.wrapContentSize(unbounded = true).graphicsLayer {
        rotationZ = if (reduced) 0f else -540f * t.value
        val s = if (close.value > 0f) 1.1f * t.value + (0.01f - 1.1f * t.value) * close.value else 0.1f + 1.0f * t.value
        scaleX = s; scaleY = s
    })
}

/** A few ✨ flying out of the portal. */
@Composable
private fun TGSparks(size: Float) {
    val out = remember { Animatable(0f) }
    LaunchedEffect(Unit) { out.animateTo(1f, easeOut(0.9)) }
    Box {
        for (i in 0 until 6) {
            val a = i / 6.0 * 2 * PI
            LuText(if (i % 2 == 0) "✨" else "⭐️", sysFont(18f), modifier = Modifier.align(Alignment.Center).graphicsLayer {
                translationX = cos(a).toFloat() * size * out.value * density
                translationY = sin(a).toFloat() * size * out.value * density
                alpha = 1f - out.value
            })
        }
    }
}
