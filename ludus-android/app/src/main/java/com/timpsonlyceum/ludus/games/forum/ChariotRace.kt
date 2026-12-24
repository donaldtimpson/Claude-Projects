package com.timpsonlyceum.ludus.games.forum

import androidx.compose.ui.draw.clipToBounds
import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.LudusDice
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.CVDSafe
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
import com.timpsonlyceum.ludus.core.SwatchPattern
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.answerStroke
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.drawSwatchPattern
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.layerPosition
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luGlass
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.measureTextPt
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.rememberGameTime
import com.timpsonlyceum.ludus.core.rounded
import com.timpsonlyceum.ludus.core.shadow
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.FeelDust
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.LibrarySpeakerButton
import com.timpsonlyceum.ludus.kit.feelBump
import com.timpsonlyceum.ludus.kit.shellFrame
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

// MARK: - Circus Maximus (ChariotRaceView.swift · Forum · History · Latin roots)
//
// A seven-lap race round the spina against the other three teams (Reds, Whites, Blues, Greens).
// Each lap, at the turn round the far meta, the herald asks a Latin-roots question and two or three
// gates stand across the track: steer through the right one for a burst of speed (you overtake the
// team ahead); miss, and a rival thunders past. After lap seven: the podium.

private class CRTeam(val name: String, val latin: String, val hex: Int, val ink: Int, val pattern: SwatchPattern)
private val crTeams = listOf(
    CRTeam("Reds", "RUSSATA", CVDSafe.red, 0xffffff, SwatchPattern.stripes),
    CRTeam("Whites", "ALBATA", 0xf3eee2, Lu.inkDark, SwatchPattern.plain),
    CRTeam("Blues", "VENETA", CVDSafe.blue, 0xffffff, SwatchPattern.dots),
    CRTeam("Greens", "PRASINA", 0x3fa87e, 0xffffff, SwatchPattern.chevrons),
)
/** Gate colours (not team colours — the teams are the rivals). */
private val crGateHex = listOf(0x7b4fa8, 0xc9782a, 0x23847f)
private val crPlaces = listOf("1st", "2nd", "3rd", "4th")

private const val PAST = -1e9
private const val FUTURE = 1e18

/** A value easing from `from` to `to` over `dur` seconds from `start` (Main.now() seconds). */
private class CRMove(val from: Double, val to: Double, val start: Double, val dur: Double) {
    fun at(t: Double): Double {
        val f = max(0.0, min(1.0, (t - start) / max(0.01, dur)))
        val e = if (f < 0.5) 2 * f * f else 1 - (-2 * f + 2).pow(2) / 2
        return from + (to - from) * e
    }
    companion object { fun still(v: Double) = CRMove(v, v, PAST, 1.0) }
}

// MARK: Model

private class CircusModel : ArcadeModel(GameID.chariot.rawValue) {
    enum class Stage { pickTeam, starting, asking, charging, result, podium }

    companion object {
        const val laps = 7
        const val waitD = 0.40
        const val gap = 0.045
    }

    var stage by mutableStateOf(Stage.pickTeam)
    var team by mutableIntStateOf(2)
    var order by mutableStateOf(listOf(0, 1, 3, 2))
    var lap by mutableIntStateOf(0)
    var q by mutableStateOf(CRQ.empty)
    var lanes by mutableIntStateOf(2)
    var lane by mutableDoubleStateOf(0.5)
    /** How the chariot swings to `lane` (spring response, damping); bumped with every change. */
    var laneSpring: Pair<Double, Double> = 0.15 to 0.86
    var picked by mutableStateOf<Int?>(null)
    var lastRight by mutableStateOf(false)
    var news by mutableStateOf("")
    var roundNo by mutableIntStateOf(0)
    var raceNo by mutableIntStateOf(0)
    var goAt by mutableDoubleStateOf(FUTURE)
    var off by mutableStateOf(false)
    var podiumAt = PAST
    var clockStart by mutableDoubleStateOf(FUTURE)
    var bonus by mutableIntStateOf(0)
    var overtakes by mutableIntStateOf(0)
    var passedBy by mutableIntStateOf(0)
    var trackFrame: Rect = Rect.Zero
    var timed = false
    var travel = 14.0
    var gateFrom = PAST
    var chargeStart = PAST
    var chargeFrom = waitD
    var resultAt = PAST
    val track = HashMap<Int, CRMove>()
    val lateral = HashMap<Int, Double>()
    val depth = HashMap<Int, CRMove>()
    private var recent: List<String> = emptyList()
    private var seenRun = -1

    init {
        if (LudusDebug.has("LUDUS_SELFCHECK")) LudusDice.quietly { crSelfCheck() }
    }

    override fun onBegin() {
        // A fresh run (begin) — not a resume or a laurel's "keep going" — starts at the team pick.
        if (seenRun != runID || raceNo == 0) {
            seenRun = runID
            stage = Stage.pickTeam
            raceNo = 0
            placeAtGates()
            LibraryVoice.say("Pick your team!")
            return
        }
        when (stage) {
            Stage.pickTeam, Stage.podium -> {}
            Stage.starting -> startRace()
            Stage.result -> {
                lap += 1
                if (lap >= laps) finishRace() else { retarget(0.3, anchor(lap)); next() }
            }
            else -> { retarget(0.3, anchor(lap)); next() }
        }
    }

    val myRank: Int get() = order.indexOf(team).let { if (it < 0) 3 else it }
    fun name(t: Int) = crTeams[t].name

    fun anchor(k: Int): Double = if (k >= laps) laps + 0.14 else k + 0.30

    private fun placeAtGates() {
        for (t in 0 until 4) {
            track[t] = CRMove.still(-0.035)
            lateral[t] = t.toDouble()
            depth[t] = CRMove.still(-0.5)
        }
    }

    fun pick(t: Int) {
        if (!(phase == Phase.playing && stage == Stage.pickTeam)) return
        team = t
        Haptics.tap(0.6); Sfx.play(SfxKind.pop)
        startRace()
    }

    fun startRace() {
        raceNo += 1
        lap = 0
        news = ""
        order = listOf(0, 1, 2, 3).filter { it != team }.diceShuffled() + team
        order.forEachIndexed { i, t -> lateral[t] = i.toDouble(); track[t] = CRMove.still(-0.035) }
        val now = Main.now()
        for (t in order) if (t != team) depth[t] = CRMove.still(-0.5)
        stage = Stage.starting
        off = false
        goAt = now + 2.2
        LibraryVoice.say("The magistrate drops the white cloth. Go, ${name(team)}!")
        val n = raceNo
        Main.after(2.2) {
            if (!(phase == Phase.playing && raceNo == n && stage == Stage.starting)) return@after
            Sfx.play(SfxKind.whoosh, 0.7f); Haptics.tap(0.8)
            off = true
            retarget(2.4, anchor(0))
            Main.after(1.6) {
                if (!(phase == Phase.playing && raceNo == n && stage == Stage.starting)) return@after
                next()
            }
        }
    }

    fun next() {
        roundNo += 1
        lanes = if (d >= 5.3) 3 else 2
        val kind = tier(listOf(1.0, 2.3, 4.3, 6.3, 8.3))
        q = crMake(kind, lanes, d < 7.3, chance(0.5, from = 7.8, to = 8.8), d >= 4.3, recent)
        recent = (recent + q.answer.text).takeLast(8)
        picked = null
        laneSpring = 0.15 to 0.86
        lane = (lanes - 1) / 2.0
        lastRight = false
        news = ""
        stage = Stage.asking
        gateFrom = Main.now()
        clockStart = FUTURE
        timed = d >= 3.3
        travel = paced(ramp(14.0, 6.0, from = 3.3, to = 9.0) + (if (q.kind >= 2) ramp(3.0, 2.0, from = 4.0, to = 9.0) else 0.0))
        val n = roundNo
        LibraryVoice.say(q.say) {
            if (!(roundNo == n && phase == Phase.playing && stage == Stage.asking)) return@say
            heardFor = n
            if (!timed) return@say
            clockStart = Main.now() + 0.15
            forumAfter(this, travel + 0.15, { it.roundNo }) { m -> if (m.stage == Stage.asking) m.resolve() }
        }
    }

    /** The gates' depth now (1 far … 0 at the horses). */
    fun gateD(t: Double): Double = when (stage) {
        Stage.asking -> {
            if (t >= clockStart) waitD * (1 - min(1.0, (t - clockStart) / travel))
            else {
                val f = min(1.0, max(0.0, (t - gateFrom) / 0.9))
                1 - (1 - waitD) * (1 - (1 - f).pow(3))
            }
        }
        Stage.charging -> chargeFrom * (1 - min(1.0, (t - chargeStart) / 0.45))
        else -> 1.0
    }

    fun steer(l: Double) {
        if (!(phase == Phase.playing && stage == Stage.asking)) return
        val before = lane.rounded().toInt()
        laneSpring = 0.15 to 0.86
        lane = max(0.0, min((lanes - 1).toDouble(), l))
        if (lane.rounded().toInt() != before) Haptics.light()
    }

    fun choose(i: Int) {
        if (!(phase == Phase.playing && stage == Stage.asking && i >= 0 && i < lanes)) return
        val now = Main.now()
        if (now - gateFrom <= 0.5) return
        chargeFrom = gateD(now)
        chargeStart = now
        picked = i
        stage = Stage.charging
        laneSpring = 0.32 to 0.75
        lane = i.toDouble()
        Sfx.play(SfxKind.whoosh, 0.5f); Haptics.light()
        forumAfter(this, 0.45, { it.roundNo }) { it.resolve() }
    }

    fun resolve() {
        if (!(phase == Phase.playing && (stage == Stage.asking || stage == Stage.charging))) return
        val ok = picked == q.correct
        lastRight = ok
        stage = Stage.result
        resultAt = Main.now()
        val me = myRank
        if (ok) {
            if (me > 0) {
                val passed = order[me - 1]
                order = order.toMutableList().also { val x = it[me - 1]; it[me - 1] = it[me]; it[me] = x }
                news = "You pass the ${name(passed)}!"
                Sfx.play(SfxKind.gallop)
                overtakes += 1
            } else {
                news = "Clean turn — you pull away!"
                Sfx.play(SfxKind.cheer, 0.8f)
            }
            val i = picked
            if (trackFrame.width > 0 && i != null) {
                val w = trackFrame.width
                val o = (i - (lanes - 1) / 2f) * (w * 0.8f / max(2, lanes))
                burst(Offset(trackFrame.left + w / 2 + 14 + o, trackFrame.bottom - 80))
            }
            hit()
            retarget(1.5, anchor(lap + 1))
            forumAfter(this, 2.1, { it.roundNo }) { it.afterTurn() }
        } else {
            if (me < 3) {
                val by = order[me + 1]
                order = order.toMutableList().also { val x = it[me]; it[me] = it[me + 1]; it[me + 1] = x }
                news = "The ${name(by)} pass you!"
                Sfx.play(SfxKind.groan, 0.8f)
                Sfx.play(SfxKind.gallop, 0.6f)
                passedBy += 1
            } else {
                news = if (picked == null) "Too slow at the turn!" else "You swing wide at the turn!"
            }
            Sfx.play(SfxKind.thud)
            retarget(1.8, anchor(lap + 1))
            val last = miss(delay = 3.0)
            if (!last) {
                val n = roundNo
                val shown = Main.now()
                LibraryVoice.say(q.sayWhy) {
                    if (roundNo != n) return@say
                    val wait = max(0.7, 2.6 - (Main.now() - shown))
                    forumAfter(this, wait, { it.roundNo }) { m -> if (m.stage == Stage.result) m.afterTurn() }
                }
            }
        }
    }

    private fun afterTurn() {
        if (stage != Stage.result) return
        lap += 1
        if (lap >= laps) finishRace() else next()
    }

    private fun finishRace() {
        stage = Stage.podium
        podiumAt = Main.now()
        val place = myRank
        bonus = listOf(10, 5, 2, 0)[place]
        score += bonus
        Sfx.play(if (place == 0) SfxKind.sparkle else SfxKind.pop)
        if (place == 0) Haptics.success()
        LibraryVoice.say(if (place == 0) "The ${name(team)} win the race!" else "The ${name(team)} come ${listOf("first", "second", "third", "fourth")[place]}.")
    }

    fun nextRace() {
        if (!(phase == Phase.playing && stage == Stage.podium)) return
        Haptics.tap(0.5)
        startRace()
    }

    fun retarget(dur: Double, a: Double) {
        val now = Main.now()
        val me = myRank
        order.forEachIndexed { r, t ->
            val cur = track[t]?.at(now) ?: a
            track[t] = CRMove(cur, a - gap * r, now, dur)
            if (t == team) return@forEachIndexed
            val target = if (r < me) 0.58 + 0.13 * (me - 1 - r) else (if (r == me + 1) -0.07 else -0.6)
            val curD = depth[t]?.at(now) ?: target
            depth[t] = CRMove(curD, target, now, dur)
        }
    }

    private var heardFor = -1
    override val botReady: Boolean get() = stage != Stage.asking || heardFor == roundNo
    override fun botAct(correct: Boolean) {
        when (stage) {
            Stage.pickTeam -> pick(LudusDice.botInt(0 until 4))
            Stage.podium -> if (Main.now() - podiumAt > 5) nextRace()
            Stage.asking -> {
                val wrong = (0 until lanes).filter { it != q.correct }
                choose(if (correct) q.correct else (wrong.botPick() ?: q.correct))
            }
            else -> {}
        }
    }
}

// MARK: View

@Composable
fun ChariotRaceView(onClose: () -> Unit) {
    val model = remember { CircusModel() }
    ArcadeShell(model, GameID.chariot.spec!!, accent = Lu.gold,
        onClose = { LibraryVoice.stop(); onClose() },
        backdrop = { CRStands(paused = model.phase != ArcadeModel.Phase.playing) }) {
        CRPlay(model)
    }
    DisposableEffect(Unit) { onDispose { LibraryVoice.stop() } }
}

@Composable
private fun CRPlay(model: CircusModel) {
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HUDSpace(56f)
            CROverview(model, Modifier.padding(horizontal = 10.dp).fillMaxWidth().height(158.dp))
            val hidden = model.stage == CircusModel.Stage.pickTeam || model.stage == CircusModel.Stage.podium
            val ha by animateFloatAsState(if (hidden) 0f else 1f, easeOut(0.25), label = "herald")
            CRHerald(model, Modifier.padding(horizontal = 12.dp).graphicsLayer { alpha = ha })
            CRBoards(model, Modifier.padding(horizontal = 12.dp).fillMaxWidth().height(70.dp))
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) { CRTrack(model, maxWidth.value, maxHeight.value) }
        }
        AnimatedVisibility(model.stage == CircusModel.Stage.pickTeam, Modifier.align(Alignment.Center),
            enter = fadeIn(easeOut(0.25)), exit = fadeOut(easeOut(0.25))) { CRTeamPick(model) }
        AnimatedVisibility(model.stage == CircusModel.Stage.podium, Modifier.align(Alignment.Center),
            enter = LudusMotion.enter(fadeIn(easeOut(0.25)) + scaleIn(easeOut(0.25), 0.85f)),
            exit = LudusMotion.exit(fadeOut(easeOut(0.25)) + scaleOut(easeOut(0.25), 0.85f))) { CRPodium(model) }
    }
}

// MARK: The Circus from above

/** The loop the chariots run: straights along top and bottom, a turn round each meta. */
private class CRLoop(val cx: Float, val cy: Float, val a: Float, val r: Float) {
    /** Point and heading (radians) at distance `s` (laps; 0 = the bottom straight's left end) and `off` outward. */
    fun point(s: Double, off: Float): Pair<Offset, Double> {
        val len = 2 * a + 2 * PI.toFloat() * r
        var u = (s - floor(s)).toFloat() * len
        val rr = r + off
        if (u < a) return Offset(cx - a / 2 + u, cy + rr) to 0.0
        u -= a
        if (u < PI.toFloat() * r) {
            val th = (u / r).toDouble()
            return Offset(cx + a / 2 + rr * sin(th).toFloat(), cy + rr * cos(th).toFloat()) to -th
        }
        u -= PI.toFloat() * r
        if (u < a) return Offset(cx + a / 2 - u, cy - rr) to -PI
        u -= a
        val th = (u / r).toDouble()
        return Offset(cx - a / 2 - rr * sin(th).toFloat(), cy - rr * cos(th).toFloat()) to (-PI - th)
    }
}

private class CRGeo(val pad: Float, val r: Float, val loop: CRLoop)

private fun crGeometry(w: Float, h: Float): CRGeo {
    val pad = 16f
    val r = (h - 2 * pad) / 2 - 2
    return CRGeo(pad, r, CRLoop(w / 2 + 8, h / 2 + 2, w - 2 * pad - 2 * r - 40, r * 0.62f))
}

/** The crowd's seats for one frame size (built once). */
private class CRCrowd {
    class Seat(val rect: Rect, val k: Int, val c: Int)
    val colors: List<Color> = listOf(0xd8443a, 0x3f7fd0, 0x3f9a4a, 0xf1ece0, 0x8a5a3a, 0xe2b48a).map { colorHex(it).opacity(0.8f) }
    var size: Size = Size.Zero
        private set
    var open: List<Seat> = emptyList()
        private set
    var rest: List<Pair<Color, List<Rect>>> = emptyList()
        private set

    fun prepare(size: Size, inArena: (Offset) -> Boolean, gates: Rect) {
        if (size == this.size) return
        this.size = size
        val rects = List(colors.size) { ArrayList<Rect>() }
        val open = ArrayList<Seat>()
        var k = 0
        val w = size.width
        val h = size.height
        var row = 4f
        while (row < h) {
            var col = if (row % 14f == 4f) 2f else 5.5f
            while (col < w) {
                k += 1
                val c = (k * 7) % 6
                val rect = Rect(col - 2.2f, row - 2.2f, col + 2.2f, row + 2.2f)
                rects[c].add(rect)
                val reach = Rect(rect.left - 3, rect.top - 4.5f, rect.right + 3, rect.bottom + 4.5f)
                val pts = listOf(reach.center, reach.topLeft, reach.topRight, reach.bottomLeft, reach.bottomRight,
                    Offset(reach.center.x, reach.top), Offset(reach.center.x, reach.bottom), Offset(reach.left, reach.center.y), Offset(reach.right, reach.center.y))
                if (!reach.overlaps(gates) && pts.none(inArena)) open.add(Seat(rect, k, c))
                col += 7f
            }
            row += 7f
        }
        this.open = open
        rest = colors.zip(rects)
    }
}

@Composable
private fun CROverview(model: CircusModel, modifier: Modifier) {
    val crowd = remember { CRCrowd() }
    val measurer = rememberTextMeasurer()
    val time = rememberGameTime(model.phase, fps = 30.0)
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier
            .dropShadow(shape, Color.Black.opacity(0.35f), 6.dp, 0.dp, 3.dp)
            .drawBehind { drawRoundRect(colorHex(0xb49468), cornerRadius = CornerRadius(18 * density)) }
            .clip(shape),
    ) {
        val lap = model.lap
        key(lap) {
            PtCanvas(Modifier.fillMaxSize()) { sz -> crDrawGround(sz, lap, crowd, measurer) }
        }
        PtCanvas(Modifier.fillMaxSize()) { sz -> crDrawLive(model, sz, time.value, crowd) }
        // The lap and the place.
        val pickHidden = model.stage == CircusModel.Stage.pickTeam
        if (!pickHidden) {
            val shown = min(CircusModel.laps, model.lap + (if (model.stage == CircusModel.Stage.podium) 0 else 1))
            Row(
                Modifier.align(Alignment.TopStart).padding(8.dp)
                    .drawBehind { drawRoundRect(Color.Black.opacity(0.55f), cornerRadius = CornerRadius(size.height / 2)) }
                    .padding(horizontal = 9.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                LuText("LAP", luFont(12f, Heavy).tracking(1f), colorHex(Lu.ink))
                LuText("$shown", luFont(18f), colorHex(Lu.ink))
                LuText("/ 7", luFont(13f, Heavy), colorHex(Lu.ink))
            }
            val pk by animateFloatAsState(1f, swiftSpring(0.3, 0.5), label = "place")
            Row(
                Modifier.align(Alignment.TopEnd).padding(8.dp).graphicsLayer { scaleX = pk; scaleY = pk }
                    .drawBehind { drawRoundRect(Color.Black.opacity(0.55f), cornerRadius = CornerRadius(size.height / 2)) }
                    .padding(horizontal = 9.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                PtCanvas(Modifier.size(12.dp)) {
                    drawCircle(colorHex(crTeams[model.team].hex), 6f, Offset(6f, 6f))
                    drawCircle(Color.White, 6f, Offset(6f, 6f), style = Stroke(1.5f))
                }
                LuText(crPlaces[model.myRank], luFont(18f), colorHex(Lu.ink))
            }
        }
        // The gilt rim.
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            drawRoundRect(colorHex(Lu.goldLine), Offset(1.25f, 1.25f), Size(sz.width - 2.5f, sz.height - 2.5f), CornerRadius(16.75f), style = Stroke(2.5f))
        }
    }
}

/** Everything that stays still: the stands with the crowd at rest, the arena, ruts, gates, finish
 *  line and the spina (its eggs and dolphins showing `done` laps). */
private fun DrawScope.crDrawGround(sz: Size, done: Int, crowd: CRCrowd, measurer: TextMeasurer) {
    val w = sz.width
    val h = sz.height
    drawRect(colorHex(0xb49468), Offset.Zero, sz)
    val g = crGeometry(w, h)
    val pad = g.pad
    val r = g.r
    val loop = g.loop
    val left = pad + 14
    val right = w - pad
    val arena = Path().apply {
        moveTo(left, loop.cy - r)
        lineTo(right - r, loop.cy - r)
        arcTo(Rect(right - 2 * r, loop.cy - r, right, loop.cy + r), -90f, 180f, false)
        lineTo(left, loop.cy + r)
        close()
    }
    val cTop = loop.cy - r
    val cH = 2 * r
    val inArena: (Offset) -> Boolean = { p ->
        p.x >= left && abs(p.y - loop.cy) <= r &&
            (p.x <= right - r || (p.x - (right - r)) * (p.x - (right - r)) + (p.y - loop.cy) * (p.y - loop.cy) <= r * r)
    }
    crowd.prepare(sz, inArena, Rect(pad, cTop, pad + 14, cTop + cH))
    for ((c, rects) in crowd.rest) for (rc in rects) drawOval(c, rc.topLeft, rc.size)
    drawPath(arena, Brush.verticalGradient(listOf(colorHex(0xead09a), colorHex(0xd7b475)), 0f, h))
    drawPath(arena, colorHex(0xf6eedc), style = Stroke(3f))
    for (off in listOf(-10f, 0f, 10f)) {
        val rut = Path()
        for (i in 0..80) {
            val p = loop.point(i / 80.0, off).first
            if (i == 0) rut.moveTo(p.x, p.y) else rut.lineTo(p.x, p.y)
        }
        drawPath(rut, colorHex(0xb8925a).opacity(0.35f), style = Stroke(1f))
    }
    drawRect(colorHex(0xe9dfca), Offset(pad, cTop), Size(14f, cH))
    for (i in 0 until 12) {
        val y = cTop + 2 + i * (cH - 4) / 12
        drawRoundRect(colorHex(0x6a4a2a), Offset(pad + 6, y + 1), Size(8f, (cH - 4) / 12 - 2), CornerRadius(2f))
    }
    val fp = loop.point(0.14, 0f).first
    drawRect(Color.White.opacity(0.9f), Offset(fp.x - 1.5f, loop.cy + loop.r - 16), Size(3f, r - loop.r + 14))
    crDrawSpina(loop, done, measurer)
}

private fun DrawScope.crDrawSpina(loop: CRLoop, done: Int, measurer: TextMeasurer) {
    val x0 = loop.cx - loop.a / 2 - 6
    val x1 = loop.cx + loop.a / 2 + 6
    drawRoundRect(Color.Black.opacity(0.25f), Offset(x0, loop.cy - 8 + 2), Size(x1 - x0, 16f), CornerRadius(4f))
    drawRoundRect(colorHex(0xf1e9d8), Offset(x0, loop.cy - 8), Size(x1 - x0, 16f), CornerRadius(4f))
    drawRoundRect(colorHex(0x9c8a6a), Offset(x0, loop.cy - 8), Size(x1 - x0, 16f), CornerRadius(4f), style = Stroke(1f))
    drawRect(colorHex(0x6fb3d6).opacity(0.8f), Offset(x0 + 18, loop.cy - 1.5f), Size(x1 - x0 - 36, 3f))
    val span = (x1 - x0) / 2 - 34
    for (i in 0 until 7) {
        val x = x0 + 22 + i * span / 7 + span / 14
        val down = i < done
        val egg = Rect(x - 3.2f, loop.cy - 7.5f + (if (down) 4 else 0), x + 3.2f, loop.cy - 7.5f + (if (down) 4 else 0) + (if (down) 4 else 8))
        drawOval(if (down) colorHex(0x9c8a6a).opacity(0.5f) else colorHex(0xf7d36a), egg.topLeft, egg.size)
        if (!down) drawOval(colorHex(0x8a6a1a), egg.topLeft, egg.size, style = Stroke(0.8f))
    }
    val ds = sysFont(9f)
    for (i in 0 until 7) {
        val x = x1 - 22 - span + i * span / 7 + span / 14
        val turned = i < done
        translate(x, loop.cy - 1) {
            scale(if (turned) -1f else 1f, 1f, Offset.Zero) {
                drawTextPt(measurer, "🐬", ds, Offset.Zero, alpha = if (turned) 0.55f else 1f)
            }
        }
    }
    val ob = Path().apply {
        moveTo(loop.cx - 3, loop.cy + 6); lineTo(loop.cx - 2, loop.cy - 18)
        lineTo(loop.cx, loop.cy - 22); lineTo(loop.cx + 2, loop.cy - 18)
        lineTo(loop.cx + 3, loop.cy + 6); close()
    }
    drawPath(ob, colorHex(0xc9a46a))
    drawPath(ob, colorHex(0x7a5a2a), style = Stroke(0.8f))
    for (x in listOf(x0 - 3, x1 + 3)) for (j in -1..1) {
        val cy = loop.cy + j * 5
        val cone = Path().apply { moveTo(x - 3, cy + 3); lineTo(x, cy - 9); lineTo(x + 3, cy + 3); close() }
        drawPath(cone, colorHex(Lu.gold))
        drawPath(cone, colorHex(0x8a6a1a), style = Stroke(0.7f))
    }
}

/** The moving part, 30 times a second: the fans jumping up right now, and the chariots. */
private fun DrawScope.crDrawLive(model: CircusModel, sz: Size, t: Double, crowd: CRCrowd) {
    if (crowd.size == sz) {
        val stand = colorHex(0xb49468)
        for (d in crowd.open) {
            if (sin(t * 5 + d.k) > 0.92) {
                drawOval(stand, Offset(d.rect.left - 0.6f, d.rect.top - 0.6f), Size(d.rect.width + 1.2f, d.rect.height + 1.2f))
                drawOval(crowd.colors[d.c], Offset(d.rect.left, d.rect.top - 1.5f), d.rect.size)
            }
        }
    }
    val g = crGeometry(sz.width, sz.height)
    val loop = g.loop
    val teams = model.order.sortedBy { model.track[it]?.at(t) ?: 0.0 }
    for (tm in teams) {
        val s = model.track[tm]?.at(t) ?: 0.0
        val lat = model.lateral[tm] ?: 0.0
        val off = ((lat - 1.5) * 6.5).toFloat()
        var (p, head) = loop.point(s, off)
        if (s < 0) {
            val gp = Offset(g.pad + 22, loop.cy + ((lat - 1.5) * 13).toFloat())
            val f = max(0.0, min(1.0, (s + 0.035) / 0.035)).toFloat()
            p = Offset(gp.x + (p.x - gp.x) * f, gp.y + (loop.point(0.0, off).first.y - gp.y) * f); head = 0.0
        }
        crDrawMini(p, head, tm, tm == model.team, t)
    }
}

/** A chariot seen from above: two horses ahead, the car in team colours. Ours wears a gold ring. */
private fun DrawScope.crDrawMini(p: Offset, heading: Double, team: Int, me: Boolean, t: Double) {
    translate(p.x, p.y) {
        rotate((heading * 180 / PI).toFloat(), Offset.Zero) {
            if (me) drawOval(colorHex(Lu.gold).opacity(0.45f), Offset(-15f, -10f), Size(30f, 20f))
            for (j in 0 until 3) {
                val f = ((t * 2.2 + j / 3.0) % 1.0).toFloat()
                val rr = 2 + 4 * f
                drawOval(colorHex(0xf3e2b8).opacity(0.55f * (1 - f)), Offset(-10 - 10 * f - rr, -rr + (j - 1) * 2), Size(rr * 2, rr * 2))
            }
            for (side in listOf(-1f, 1f)) drawOval(colorHex(0x6a4224), Offset(1f, side * 2.6f - 1.8f), Size(10f, 3.6f))
            drawRoundRect(colorHex(crTeams[team].hex), Offset(-7f, -4.5f), Size(8f, 9f), CornerRadius(2.5f))
            drawRoundRect(if (me) colorHex(Lu.gold) else Color.Black.opacity(0.6f), Offset(-7f, -4.5f), Size(8f, 9f), CornerRadius(2.5f),
                style = Stroke(if (me) 1.6f else 0.8f))
        }
    }
}

// MARK: The herald

@Composable
private fun CRHerald(model: CircusModel, modifier: Modifier) {
    val q = model.q
    val after = model.stage == CircusModel.Stage.result
    val headline = when (model.stage) {
        CircusModel.Stage.starting -> "THE MAGISTRATE DROPS THE WHITE CLOTH"
        CircusModel.Stage.result -> if (model.lastRight) "CLEAN TURN! ✓" else "THE RIGHT GATE WAS…"
        else -> "LAP ${model.lap + 1} · " + q.ask
    }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 84.dp)
            .dropShadow(RoundedCornerShape(18.dp), Color.Black.opacity(0.3f), 6.dp, 0.dp, 3.dp)
            .drawBehind {
                val k = density
                drawRoundRect(colorHex(0xfdf6e3), cornerRadius = CornerRadius(18 * k))
                drawRoundRect(colorHex(Lu.goldLine), Offset(1.5f * k, 1.5f * k), Size(size.width - 3 * k, size.height - 3 * k), CornerRadius(16.5f * k), style = Stroke(3 * k))
            }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            LuText(headline, luFont(13f, Heavy).tracking(1.2f), colorHex(if (after) (if (model.lastRight) 0x2e7d32 else 0xb3261e) else 0x8a6a3a))
            if (model.stage == CircusModel.Stage.starting) {
                LuText(if (model.off) "And they're off!" else "Ready… steady…", luSerif(30f, FontWeight.Black), colorHex(Lu.inkDark))
            } else if (after) {
                LuText(q.why, luFont(if (q.why.length > 44) 15f else 18f, Heavy), colorHex(Lu.inkDark), maxLines = 3, minimumScaleFactor = 0.7f)
            } else {
                val serif = q.kind == 0 || (q.kind == 3 && !q.cue.startsWith("“")) || q.cue.length <= 14
                LuText(q.cue, if (serif) luSerif(if (q.cue.length > 16) 24f else 32f, FontWeight.Black) else luFont(if (q.cue.length > 34) 17f else 20f, Heavy),
                    colorHex(Lu.inkDark), maxLines = 2, minimumScaleFactor = 0.7f)
                q.gloss?.let { LuText(it, luFont(13f, Heavy), colorHex(0x6a4a8a), maxLines = 1, minimumScaleFactor = 0.7f) }
            }
        }
        Spacer(Modifier.width(0.dp))   // iOS's Spacer(minLength: 0): one more spaced gap
        if (model.stage == CircusModel.Stage.asking || model.stage == CircusModel.Stage.charging) {
            LibrarySpeakerButton(size = 40f) { LibraryVoice.say(model.q.say) }
        }
    }
}

/** One board per gate — readable at a glance, and tappable. */
@Composable
private fun CRBoards(model: CircusModel, modifier: Modifier) {
    val live = model.stage == CircusModel.Stage.asking || model.stage == CircusModel.Stage.charging || model.stage == CircusModel.Stage.result
    val la by animateFloatAsState(if (live) 1f else 0f, swiftSpring(0.3, 0.6), label = "boards")
    key(model.roundNo) {
        Row(modifier.graphicsLayer { alpha = la }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            model.q.options.forEachIndexed { i, o -> CRBoard(model, i, o, Modifier.weight(1f).fillMaxHeight()) }
        }
    }
}

@Composable
private fun CRBoard(model: CircusModel, i: Int, o: CROpt, modifier: Modifier) {
    val revealed = model.stage == CircusModel.Stage.result
    val isAnswer = revealed && i == model.q.correct
    val wrongPick = revealed && model.picked == i && i != model.q.correct
    val here = model.picked == i
    val gate = colorHex(crGateHex[i % crGateHex.size])
    val k by animateFloatAsState(if (isAnswer) 1.06f else (if (wrongPick) 0.94f else 1f), swiftSpring(0.3, 0.6), label = "board")
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .graphicsLayer { scaleX = k; scaleY = k }
            .answerMark(isAnswer, wrongPick, 26.dp, inset = 6.dp)
            .semantics { contentDescription = o.text + (if (isAnswer) ", right answer" else if (wrongPick) ", wrong" else "") }
            .testTag("cr.board.$i")
            .tap(enabled = model.stage == CircusModel.Stage.asking) { model.choose(i) }
            .dropShadow(shape, if (isAnswer) colorHex(Lu.gold) else Color.Black.opacity(0.25f), if (isAnswer) 10.dp else 3.dp, 0.dp, 2.dp)
            .drawBehind {
                val d = density
                val cr = CornerRadius(14 * d)
                val clip = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, cr)) }
                clipPath(clip) {
                    drawRect(colorHex(0xfdf6e3))
                    drawRect(gate, Offset.Zero, Size(size.width, 7 * d))
                }
                val lw = (if (isAnswer || wrongPick) 5f else (if (here) 4f else 2.5f)) * d
                drawRoundRect(if (isAnswer) colorHex(Lu.gold) else if (wrongPick) colorHex(0xb3261e) else gate.opacity(if (here) 1f else 0.7f),
                    cornerRadius = cr, style = answerStroke(if (wrongPick) AnswerVerdict.wrong else null, lw))
            }
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.graphicsLayer { alpha = if (revealed && !isAnswer && !wrongPick) 0.4f else 1f },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
            if (o.emoji != null) {
                LuText(o.emoji, sysFont(34f))
                if (model.d >= 2) LuText(o.text, luFont(13f, Heavy), colorHex(Lu.inkDark))
            } else {
                LuText(o.text, luFont(if (o.text.length > 16) 14f else 17f, Heavy), colorHex(Lu.inkDark), maxLines = 2, minimumScaleFactor = 0.7f, align = TextAlign.Center)
            }
        }
    }
}

// MARK: The driver's view

private const val farK = 0.3f
private fun crScale(D: Double): Float = farK + (1 - farK) * (1 - D).toFloat()
/** Screen y for a depth (1 far … 0 near; negative = beside / behind us). */
private fun crY(depth: Double, near: Float): Float {
    val p = max(0.0, 1 - depth).pow(1.6)
    return 8 + (near - 8) * p.toFloat()
}
private fun crEdges(yy: Float, w: Float, h: Float): Pair<Float, Float> {
    val f = yy / h
    val farHalf = w * 0.46f * farK
    val nearHalf = w * 0.56f
    val half = farHalf + (nearHalf - farHalf) * f
    return (w / 2 + 14 - half) to (w / 2 + 14 + half)
}

@Composable
private fun CRTrack(model: CircusModel, w: Float, h: Float) {
    val near = h - 92
    val measurer = rememberTextMeasurer()
    val time = rememberGameTime(model.phase, fps = 30.0)
    var skid by remember { mutableIntStateOf(0) }
    LaunchedEffect(model.stage) {
        if (model.stage == CircusModel.Stage.result && !model.lastRight) skid += 1
    }
    val bump = remember { Animatable(0f) }
    LaunchedEffect(model.overtakes) {
        if (model.overtakes == 0) return@LaunchedEffect
        bump.animateTo(model.overtakes.toFloat(), easeOut(0.45))
    }
    val laneShown = remember { Animatable(model.lane.toFloat()) }
    LaunchedEffect(model.lane, model.roundNo) {
        val sp = model.laneSpring
        laneShown.animateTo(model.lane.toFloat(), swiftSpring(sp.first, sp.second))
    }
    fun laneWidth(): Float = w * 0.8f / max(2, model.lanes)
    fun laneX(l: Double, depth: Double): Float {
        val s = farK + (1 - farK) * (1 - depth).toFloat()
        val o = (l.toFloat() - (model.lanes - 1) / 2f) * laneWidth()
        return w / 2 + 14 + o * s
    }
    fun laneIndex(x: Float): Double {
        val o = (x - w / 2 - 14) / laneWidth() + (model.lanes - 1) / 2f
        return max(0f, min((model.lanes - 1).toFloat(), o)).toDouble()
    }
    val density = LocalDensity.current.density
    Box(
        Modifier
            .fillMaxSize()
            .shellFrame { model.trackFrame = it }
            .feelBump(dy = -6f, grow = 0.045f) { bump.value }
            .testTag("cr.track")
            .pointerInput(w, h) {   // laneIndex / the gate test use the track's size: re-install when it changes
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val start = down.position / density
                    model.steer(laneIndex(start.x))
                    var last = start
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull { it.id == down.id } ?: break
                        last = c.position / density
                        if (!c.pressed) break
                        model.steer(laneIndex(last.x))
                    }
                    // Commit only a real steer (the finger travelled) or a tap on a gate.
                    val D = model.gateD(Main.now())
                    val gy = crY(D, h - 92)
                    val s = crScale(D)
                    val onGate = start.y > gy - 160 * s && start.y < gy + 16
                    if (abs(last.x - start.x) > 30 || onGate) model.choose(laneIndex(last.x).rounded().toInt())
                }
            },
    ) {
        PtCanvas(Modifier.fillMaxSize().clipToBounds()) { crDrawSand(w, h) }
        PtCanvas(Modifier.fillMaxSize().clipToBounds()) {
            val t = time.value
            val st = model.stage
            val moving = st == CircusModel.Stage.asking || st == CircusModel.Stage.charging || st == CircusModel.Stage.result ||
                (st == CircusModel.Stage.starting && t >= model.goAt)
            val fast = st == CircusModel.Stage.charging || (st == CircusModel.Stage.result && model.lastRight)
            crDrawStones(w, h, if (moving) t * (if (fast) 1.5 else 0.8) else 0.0)
        }
        PtCanvas(Modifier.fillMaxSize().clipToBounds()) {
            crDrawRuts(w, h)
            crDrawSpina(w, h)
        }
        PtCanvas(Modifier.fillMaxSize().clipToBounds()) {
            val t = time.value
            val st = model.stage
            val moving = st == CircusModel.Stage.asking || st == CircusModel.Stage.charging || st == CircusModel.Stage.result ||
                (st == CircusModel.Stage.starting && t >= model.goAt)
            val fast = st == CircusModel.Stage.charging || (st == CircusModel.Stage.result && model.lastRight)
            val gD = model.gateD(t)
            val showGates = st == CircusModel.Stage.asking || st == CircusModel.Stage.charging
            val rivals = model.order.filter { it != model.team }.map { it to (model.depth[it]?.at(t) ?: -1.0) }.sortedByDescending { it.second }
            val ln = laneShown.value.toDouble()
            for ((tm, D) in rivals) if (D > gD) crDrawRival(model, tm, D, w, near, t, ln)
            if (showGates) crDrawGates(model, w, near, gD, measurer, ::laneX, laneWidth())
            for ((tm, D) in rivals) if (D <= gD && D > -0.45) crDrawRival(model, tm, D, w, near, t, ln)
            if (moving) crDrawDust(laneX(ln, 0.0), h - 20, t, fast)
            if (fast) crDrawSpeedLines(w, h, t)
        }
        val happy = model.stage == CircusModel.Stage.result && model.lastRight
        val missLean = model.stage == CircusModel.Stage.result && !model.lastRight
        CRChariot(model.team, happy, time, Modifier
            .layerPosition { Offset(laneX(laneShown.value.toDouble(), 0.0), h - 64) }
            .forumShake(skid, 10f, 0.5)
            .graphicsLayer {
                val l = laneShown.value
                rotationZ = if (missLean) 9f else (l - l.rounded()) * 14
            })
        if (model.overtakes > 0) key("o${model.overtakes}") {
            FeelDust(Modifier.position(laneX(model.lane, 0.0), h - 24), colorHex(0xd9bd8a), 10, 90f, 40f, 34f, model.overtakes)
        }
        if (model.passedBy > 0) key("p${model.passedBy}") {
            FeelDust(Modifier.position(laneX(model.lane, 0.0) + 60, h - 30), colorHex(0xcfb07a), 8, 70f, 30f, 30f, model.passedBy + 50)
        }
        if (model.stage == CircusModel.Stage.result && model.news.isNotEmpty()) key(model.roundNo) {
            CRNews(model.news, model.lastRight, Modifier.position(w / 2, h * 0.36f))
        }
        if (model.stage == CircusModel.Stage.result && model.lastRight) key(model.roundNo) {
            CRCheer(Modifier.position(w / 2, h * 0.5f))
        }
        if (model.stage == CircusModel.Stage.starting) key(model.raceNo) {
            CRMappa(model.goAt, model.phase != ArcadeModel.Phase.playing, Modifier.position(w / 2, h * 0.3f))
        }
    }
}

/** The still ground under the stones: the sand and the white outer barrier. */
private fun DrawScope.crDrawSand(w: Float, h: Float) {
    val (l0, r0) = crEdges(0f, w, h)
    val (l1, r1) = crEdges(h, w, h)
    val sand = Path().apply { moveTo(l0, 0f); lineTo(r0, 0f); lineTo(r1, h); lineTo(l1, h); close() }
    drawPath(sand, Brush.verticalGradient(listOf(colorHex(0xdcbd84), colorHex(0xebcd90), colorHex(0xd2aa69)), 0f, h))
    drawLine(colorHex(0xf4ecda), Offset(r0, 0f), Offset(r1, h), 6f)
}

private fun DrawScope.crDrawStones(w: Float, h: Float, roll: Double) {
    val stone = colorHex(0xa98552).opacity(0.55f)
    for (j in 0 until 18) {
        val f = (j / 18.0 + roll + (j % 3) * 0.13) % 1.0
        val d = 1 - f
        val lx = (((j * 37) % 100) / 100.0) * 2.6 - 1.3
        val s = crScale(d)
        val p = Offset(w / 2 + 14 + lx.toFloat() * w * 0.4f * s, crY(d, h))
        val r = 1.5f + 3.5f * (1 - d).toFloat()
        drawOval(stone, Offset(p.x - r * 1.6f, p.y - r / 2), Size(r * 3.2f, r))
    }
}

private fun DrawScope.crDrawRuts(w: Float, h: Float) {
    for (k in listOf(-0.55f, -0.18f, 0.18f, 0.55f)) {
        drawLine(colorHex(0xb38a50).opacity(0.25f), Offset(w / 2 + 14 + k * w * 0.4f * farK, 8f), Offset(w / 2 + 14 + k * w * 0.4f, h), 2f)
    }
}

/** The spina along our left: a marble wall with statues, Augustus's obelisk, and the meta. */
private fun DrawScope.crDrawSpina(w: Float, h: Float) {
    val (l0, _) = crEdges(0f, w, h)
    val (l1, _) = crEdges(h, w, h)
    val topH0 = 5f
    val topH1 = 60f
    val face = Path().apply { moveTo(l0, 2f); lineTo(l1, h); lineTo(l1 - 34, h - topH1); lineTo(l0 - 3, 2 - topH0); close() }
    drawPath(face, Brush.linearGradient(listOf(colorHex(0xd9cdb4), colorHex(0xbfae8c)), Offset(l1, h), Offset(l1 - 40, h - 60)))
    drawPath(face, colorHex(0x8e7b58), style = Stroke(1.2f))
    for (k in 1 until 8) {
        val d = k / 8.0
        val yy = crY(1 - d, h)
        val (lx, _) = crEdges(yy, w, h)
        val hh = topH0 + (topH1 - topH0) * yy / h
        drawLine(colorHex(0x8e7b58).opacity(0.6f), Offset(lx, yy), Offset(lx - hh * 0.55f, yy - hh), 1f)
    }
    for ((D, tall, isObelisk) in listOf(Triple(0.78, 110f, true), Triple(0.5, 46f, false), Triple(0.28, 52f, false))) {
        val yy = crY(D, h)
        val (lx, _) = crEdges(yy, w, h)
        val s = crScale(D)
        val hh = topH0 + (topH1 - topH0) * yy / h
        val base = Offset(lx - hh * 0.3f, yy - hh * 0.55f)
        if (isObelisk) {
            val bw = 12 * s
            val th = tall * s
            val ob = Path().apply {
                moveTo(base.x - bw / 2, base.y); lineTo(base.x - bw * 0.35f, base.y - th)
                lineTo(base.x, base.y - th - 9 * s); lineTo(base.x + bw * 0.35f, base.y - th)
                lineTo(base.x + bw / 2, base.y); close()
            }
            drawPath(ob, Brush.horizontalGradient(listOf(colorHex(0xd9b27a), colorHex(0xa8804a)), base.x - bw, base.x + bw))
            for (g in 0 until 5) {
                val gy = base.y - th * (0.2f + 0.15f * g)
                drawRect(colorHex(0x6a4a2a).opacity(0.6f), Offset(base.x - 1.5f * s, gy), Size(3 * s, 2 * s))
            }
        } else {
            val s2 = s * tall / 50
            drawRect(colorHex(0xe8e0cc), Offset(base.x - 7 * s2, base.y - 10 * s2), Size(14 * s2, 10 * s2))
            drawRoundRect(colorHex(0xf3eadb), Offset(base.x - 4.5f * s2, base.y - 34 * s2), Size(9 * s2, 24 * s2), CornerRadius(3 * s2))
            drawOval(colorHex(0xf3eadb), Offset(base.x - 4 * s2, base.y - 42 * s2), Size(8 * s2, 8 * s2))
            drawRoundRect(colorHex(0xf3eadb), Offset(base.x + 3 * s2, base.y - 40 * s2), Size(3 * s2, 14 * s2), CornerRadius(1.5f * s2))
        }
    }
    val m = Offset(l0 - 6, 6f)
    drawRoundRect(colorHex(0xe8e0cc), Offset(m.x - 13, m.y - 3), Size(26f, 6f), CornerRadius(2f))
    for (j in -1..1) {
        val cx = m.x + j * 8
        val cone = Path().apply { moveTo(cx - 4, m.y - 2); lineTo(cx, m.y - 24); lineTo(cx + 4, m.y - 2); close() }
        drawPath(cone, Brush.horizontalGradient(listOf(colorHex(0xffe08a), colorHex(0xc9961f)), cx - 4, cx + 4))
    }
}

private fun DrawScope.crDrawGates(model: CircusModel, w: Float, near: Float, D: Double, measurer: TextMeasurer,
                                  laneX: (Double, Double) -> Float, laneW: Float) {
    val s = crScale(D)
    val gy = crY(D, near)
    val lw = laneW * s
    for (i in 0 until model.lanes) {
        val cx = laneX(i.toDouble(), D)
        val col = colorHex(crGateHex[i % crGateHex.size])
        val gw = lw * 0.88f
        val gh = 128 * s
        val postW = 9 * s
        for (side in listOf(-1f, 1f)) {
            val o = Offset(cx + side * gw / 2 - postW / 2, gy - gh)
            drawRoundRect(colorHex(0xf1e7cf), o, Size(postW, gh), CornerRadius(2 * s))
            drawRoundRect(Color.Black.opacity(0.25f), o, Size(postW, gh), CornerRadius(2 * s), style = Stroke(1f))
        }
        val lo = Offset(cx - gw / 2 - postW, gy - gh - 20 * s)
        val ls = Size(gw + postW * 2, 24 * s)
        drawRoundRect(col, lo, ls, CornerRadius(5 * s))
        drawRoundRect(Color.Black.opacity(0.3f), lo, ls, CornerRadius(5 * s), style = Stroke(1.5f))
        val o = model.q.options.getOrNull(i) ?: CROpt(null, "")
        val banner = Rect(cx - gw * 0.36f, gy - gh + 4 * s, cx + gw * 0.36f, gy - gh + 4 * s + 58 * s)
        val pen = Path().apply {
            moveTo(banner.left, banner.top); lineTo(banner.right, banner.top)
            lineTo(banner.right, banner.bottom); lineTo(banner.center.x, banner.bottom - 12 * s)
            lineTo(banner.left, banner.bottom); close()
        }
        drawPath(pen, colorHex(0xfdf6e3))
        drawPath(pen, col, style = Stroke(2.5f * s))
        val at = Offset(banner.center.x, banner.center.y - 5 * s)
        if (o.emoji != null) {
            drawTextPt(measurer, o.emoji, sysFont(32 * s), at)
        } else if (o.text.isNotEmpty()) {
            val full = luFont(14 * s, Heavy)
            val wide = measureTextPt(measurer, o.text, full).width
            val fit = if (wide > banner.width * 0.9f) 14 * s * banner.width * 0.9f / wide else 14 * s
            drawTextPt(measurer, o.text, luFont(fit, Heavy).copy(color = colorHex(Lu.inkDark)), at)
        }
    }
}

/** A rival chariot from behind, galloping, with its dust. */
private fun DrawScope.crDrawRival(model: CircusModel, tm: Int, D: Double, w: Float, near: Float, t: Double, lane: Double) {
    val s = crScale(max(0.0, D)) * 0.95f
    val ourRight = lane > (model.lanes - 1) / 2.0 + 0.01
    val side = if (D < 0.25) (if (ourRight) -1f else 1f) else listOf(-1f, 1f, -1f, 1f)[tm] * (if (tm >= 2) 0.55f else 0.85f)
    val x = w / 2 + 14 + side * w * 0.36f * crScale(max(0.0, D))
    val yy = crY(D, near) + 30 * s
    val col = colorHex(crTeams[tm].hex)
    val g = sin(t * 13 + tm)
    for (j in 0 until 5) {
        val f = ((t * 1.4 + j / 5.0) % 1.0).toFloat()
        val r = (8 + 22 * f) * s
        val p = Offset(x + sin(j * 2.1).toFloat() * 14 * s, yy - 6 * s + f * 12 * s)
        drawOval(colorHex(0xf1dfb4).opacity(0.5f * (1 - f)), Offset(p.x - r, p.y - r * 0.6f), Size(r * 2, r * 1.2f))
    }
    for (hs in listOf(-1f, 1f)) {
        val hx = x + hs * 14 * s
        for (lsd in listOf(-1f, 1f)) {
            val lift = (g * hs * lsd).toFloat() * 4 * s
            drawRoundRect(colorHex(0x4e2f18), Offset(hx + lsd * 5 * s - 3 * s, yy - 46 * s - lift), Size(6 * s, 22 * s), CornerRadius(3 * s))
        }
        drawOval(colorHex(0x5e3a1e), Offset(hx - 9 * s, yy - 82 * s - (g * hs).toFloat() * 1.5f * s), Size(18 * s, 13 * s))
        drawOval(colorHex(0x7a4e2c), Offset(hx - 15 * s, yy - 74 * s), Size(30 * s, 34 * s))
        drawRoundRect(colorHex(0x2e1c0e), Offset(hx - 2.5f * s, yy - 56 * s), Size(5 * s, 18 * s), CornerRadius(2.5f * s))
    }
    for (ws in listOf(-1f, 1f)) {
        drawRoundRect(colorHex(0x3e2614), Offset(x + ws * 24 * s - 3.5f * s, yy - 30 * s), Size(7 * s, 30 * s), CornerRadius(3 * s))
    }
    drawRoundRect(col, Offset(x - 21 * s, yy - 30 * s), Size(42 * s, 22 * s), CornerRadius(6 * s))
    drawRoundRect(Color.Black.opacity(0.35f), Offset(x - 21 * s, yy - 30 * s), Size(42 * s, 22 * s), CornerRadius(6 * s), style = Stroke(1f))
    drawRoundRect(colorHex(Lu.gold), Offset(x - 22 * s, yy - 32 * s), Size(44 * s, 4 * s), CornerRadius(2 * s))
    drawRoundRect(col, Offset(x - 9 * s, yy - 50 * s), Size(18 * s, 20 * s), CornerRadius(5 * s))
    drawRoundRect(Color.Black.opacity(0.3f), Offset(x - 9 * s, yy - 50 * s), Size(18 * s, 20 * s), CornerRadius(5 * s), style = Stroke(0.8f))
    drawOval(colorHex(0x9aa0a8), Offset(x - 6 * s, yy - 61 * s), Size(12 * s, 12 * s))
}

private fun DrawScope.crDrawDust(x: Float, y: Float, t: Double, big: Boolean) {
    for (j in 0 until 8) {
        val f = ((t * (if (big) 2.2 else 1.4) + j / 8.0) % 1.0).toFloat()
        val r = 10 + (if (big) 34 else 22) * f
        val px = x + sin(j * 1.7).toFloat() * 40 + (if (j % 2 == 0) -1 else 1) * f * 40
        val py = y + f * 30
        drawOval(colorHex(0xf1dfb4).opacity(0.55f * (1 - f)), Offset(px - r, py - r * 0.6f), Size(r * 2, r * 1.2f))
    }
}

private fun DrawScope.crDrawSpeedLines(w: Float, h: Float, t: Double) {
    for (j in 0 until 10) {
        val f = ((t * 2.5 + j / 10.0) % 1.0).toFloat()
        val left = j % 2 == 0
        val x0 = if (left) w * 0.08f else w * 0.92f
        val yy = h * 0.1f + ((j * 53) % 80) / 100f * h
        drawLine(Color.White.opacity(0.6f * (1 - f)), Offset(x0, yy + f * 60), Offset(x0 + (if (left) -8 else 8), yy + f * 60 + 50), 3f, StrokeCap.Round)
    }
}

/** Our own chariot from behind: two horses, the car and the driver in our team's colours (150 × 150). */
@Composable
private fun CRChariot(team: Int, happy: Boolean, time: androidx.compose.runtime.State<Double>, modifier: Modifier) {
    val arm by animateFloatAsState(if (happy) 150f else 30f, swiftSpring(0.3, 0.5), label = "arm")
    val dy by animateFloatAsState(if (happy) 4f else 10f, swiftSpring(0.3, 0.5), label = "dy")
    PtCanvas(modifier.size(150.dp)) {
        val gallop = sin(time.value * 14)
        val col = colorHex(crTeams[team].hex)
        val dark = if (team == 1) colorHex(0xb9b2a0) else Color.Black.opacity(0.35f)
        val c = Offset(75f, 75f)
        drawLine(colorHex(0x5a3a1a), Offset(70f, 100f), Offset(44f, 50f), 2f)
        drawLine(colorHex(0x5a3a1a), Offset(80f, 100f), Offset(106f, 50f), 2f)
        crDrawHorse(Offset(c.x - 30, c.y - 38 + gallop.toFloat() * 2), gallop)
        crDrawHorse(Offset(c.x + 30, c.y - 38 - gallop.toFloat() * 2), -gallop)
        for (side in listOf(-1f, 1f)) drawRoundRect(colorHex(0x4a2f1e), Offset(c.x + side * 40 - 5, c.y + 46 - 22), Size(10f, 44f), CornerRadius(4f))
        val car = Offset(c.x - 36, c.y + 50 - 18)
        drawRoundRect(col, car, Size(72f, 36f), CornerRadius(10f))
        drawRoundRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.opacity(0.25f)), car.y, car.y + 36), car, Size(72f, 36f), CornerRadius(10f))
        drawRoundRect(dark, Offset(car.x + 0.75f, car.y + 0.75f), Size(70.5f, 34.5f), CornerRadius(9.25f), style = Stroke(1.5f))
        drawRoundRect(colorHex(Lu.gold), Offset(c.x - 38, c.y + 33 - 3), Size(76f, 6f), CornerRadius(3f))
        val d = Offset(c.x, c.y + dy)
        for (side in listOf(-1f, 1f)) {
            val top = Offset(d.x + side * 14, d.y + 6 - 12)
            rotate(side * arm, top) { drawRoundRect(colorHex(0xe2b48a), Offset(top.x - 3.5f, top.y), Size(7f, 24f), CornerRadius(3.5f)) }
        }
        drawRoundRect(col, Offset(d.x - 17, d.y + 10 - 17), Size(34f, 34f), CornerRadius(10f))
        drawRoundRect(dark, Offset(d.x - 17 + 0.5f, d.y + 10 - 17 + 0.5f), Size(33f, 33f), CornerRadius(9.5f), style = Stroke(1f))
        drawCircle(colorHex(0x5a3a22), 11f, Offset(d.x, d.y - 12))
        drawPath(forumDome(Rect(d.x - 13, d.y - 18 - 6, d.x + 13, d.y - 18 + 6)), colorHex(0xb9bec6))
    }
}

/** A horse seen from behind: rump, tail, legs pumping, head and ears beyond (about its centre). */
private fun DrawScope.crDrawHorse(c: Offset, phase: Double) {
    drawOval(colorHex(0x6a4224), Offset(c.x - 10, c.y - 30 - 13), Size(20f, 26f))
    for (s in listOf(-1f, 1f)) drawPath(forumTriangle(Rect(c.x + s * 6 - 3.5f, c.y - 45 - 4.5f, c.x + s * 6 + 3.5f, c.y - 45 + 4.5f)), colorHex(0x5a361c))
    drawRoundRect(colorHex(0x3a2412), Offset(c.x - 5, c.y - 18 - 13), Size(10f, 26f), CornerRadius(5f))
    for (s in listOf(-1f, 1f)) {
        drawRoundRect(colorHex(0x5a361c), Offset(c.x + s * 9 - 4.5f, c.y + 22 + (phase * s).toFloat() * 5 - 13), Size(9f, 26f), CornerRadius(4.5f))
    }
    drawOval(Brush.verticalGradient(listOf(colorHex(0x8a5a34), colorHex(0x5e3a1e)), c.y - 20, c.y + 20), Offset(c.x - 19, c.y - 20), Size(38f, 40f))
    val top = Offset(c.x, c.y + 14 - 13)
    rotate((phase * 18).toFloat(), top) { drawRoundRect(colorHex(0x2e1c0e), Offset(top.x - 4, top.y), Size(8f, 26f), CornerRadius(4f)) }
}

/** "You pass the Greens!" — a banner over the track. */
@Composable
private fun CRNews(text: String, good: Boolean, modifier: Modifier) {
    val go = remember { Animatable(0f) }
    LaunchedEffect(Unit) { go.animateTo(1f, swiftSpring(0.35, 0.55)) }
    Box(
        modifier
            .graphicsLayer { val s = 0.5f + 0.5f * go.value; scaleX = s; scaleY = s; alpha = go.value.coerceIn(0f, 1f) }
            .dropShadow(RoundedCornerShape(50), Color.Black.opacity(0.4f), 6.dp, 0.dp, 3.dp)
            .drawBehind {
                val r = CornerRadius(size.height / 2)
                drawRoundRect(colorHex(if (good) 0x2e7d32 else 0xa8322a), cornerRadius = r)
                drawRoundRect(colorHex(Lu.gold), Offset(density, density), Size(size.width - 2 * density, size.height - 2 * density),
                    CornerRadius(size.height / 2 - density), style = Stroke(2 * density))
            }
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        LuText(text, luSerif(24f, FontWeight.Black), Color.White, maxLines = 1)
    }
}

/** The crowd throws petals when we turn clean. */
@Composable
private fun CRCheer(modifier: Modifier) {
    val go = remember { Animatable(0f) }
    LaunchedEffect(Unit) { go.animateTo(1f, easeOut(1.1)) }
    Box(modifier) {
        for (i in 0 until 10) {
            val a = i / 10.0 * 2 * PI
            LuText(listOf("🌹", "🌸", "✨")[i % 3], sysFont(22f), modifier = Modifier.align(Alignment.Center).graphicsLayer {
                translationX = cos(a).toFloat() * 130 * go.value * density
                translationY = (sin(a).toFloat() * 80 + 50) * go.value * density
                alpha = 1f - go.value
            })
        }
    }
}

/** The white cloth (mappa) fluttering down from the magistrate's box — the Romans' starting signal. */
@Composable
private fun CRMappa(goAt: Double, paused: Boolean, modifier: Modifier) {
    val time = rememberGameTime(paused = paused, fps = 30.0)
    val after = time.value >= goAt
    if (after) {
        val d = LocalDensity.current.density
        LuText("GO!", luSerif(64f, FontWeight.Black).copy(brush = Brush.verticalGradient(listOf(Color.White, colorHex(Lu.gold))))
            .shadow(Color.Black.opacity(0.5f), 5f, 0f, 2f, d), modifier = modifier)
    } else {
        PtCanvas(modifier.size(1.dp)) {
            val t = time.value
            val f = max(0.0, min(1.0, 1 - (goAt - t) / 1.4)).toFloat()
            translate(0.5f, 0.5f - 60 + f * 120) {
                rotate((sin(t * 9) * 14).toFloat(), Offset.Zero) {
                    drawRoundRect(Color.Black.opacity(0.2f), Offset(-22f, -15f + 2f), Size(44f, 30f), CornerRadius(3f))
                    drawRoundRect(Color.White, Offset(-22f, -15f), Size(44f, 30f), CornerRadius(3f))
                }
            }
        }
    }
}

// MARK: Team pick + podium

/** The team picker's and the podium's card: the house glass over a near-opaque dusk-brown fill. */
@Composable
private fun Modifier.crCardBacking(): Modifier = this
    .drawBehind { drawRoundRect(colorHex(0x24160c).opacity(0.94f), cornerRadius = CornerRadius(22 * density)) }
    .luGlass(22.dp)

@Composable
private fun CRTeamPick(model: CircusModel) {
    Column(
        Modifier.padding(horizontal = 20.dp).widthIn(max = 400.dp).crCardBacking().padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LuText("PICK YOUR TEAM", luSerif(28f, FontWeight.Black), colorHex(Lu.ink))
        LuText("Rome had four racing teams. Which will you drive for?", luFont(14f, FontWeight.SemiBold), colorHex(Lu.inkDim), align = TextAlign.Center)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (row in listOf(0..1, 2..3)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (i in row) {
                        val t = crTeams[i]
                        Column(
                            Modifier
                                .weight(1f)
                                .tap(t.name) { model.pick(i) }
                                .testTag("cr.team.$i")
                                .dropShadow(RoundedCornerShape(16.dp), Color.Black.opacity(0.35f), 4.dp, 0.dp, 3.dp)
                                .drawBehind {
                                    val k = density
                                    val cr = CornerRadius(16 * k)
                                    val clip = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, cr)) }
                                    clipPath(clip) {
                                        drawRect(colorHex(t.hex))
                                        drawSwatchPattern(t.pattern, Color.White.opacity(0.22f), 14 * k)
                                    }
                                    drawRoundRect(colorHex(Lu.gold), Offset(1.25f * k, 1.25f * k), Size(size.width - 2.5f * k, size.height - 2.5f * k),
                                        CornerRadius(14.75f * k), style = Stroke(2.5f * k))
                                }
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            CRMiniChariot(t.hex, Modifier.size(70.dp, 44.dp))
                            // (The card's shadow falls on its words too, as SwiftUI's `.shadow` on the label does.)
                            val dd = LocalDensity.current.density
                            LuText(t.name, luSerif(22f, FontWeight.Black).shadow(Color.Black.opacity(0.35f), 4f, 0f, 3f, dd), colorHex(t.ink))
                            LuText(t.latin, luFont(12f, Heavy).tracking(1.5f).shadow(Color.Black.opacity(0.35f), 4f, 0f, 3f, dd), colorHex(t.ink).opacity(0.8f))
                        }
                    }
                }
            }
        }
    }
}

/** A little side-on chariot for the team cards and the podium. */
@Composable
private fun CRMiniChariot(hex: Int, modifier: Modifier) {
    PtCanvas(modifier) { sz ->
        val w = sz.width
        val h = sz.height
        drawOval(colorHex(0x7a4e2c), Offset(w * 0.42f, h * 0.22f), Size(w * 0.42f, h * 0.34f))
        drawOval(colorHex(0x6a4224), Offset(w * 0.78f, h * 0.02f), Size(w * 0.2f, h * 0.3f))
        listOf(0.48f, 0.58f, 0.7f, 0.78f).forEachIndexed { i, x ->
            drawRect(colorHex(0x4e2f18), Offset(w * x, h * 0.5f), Size(w * 0.04f, h * (if (i % 2 == 0) 0.38f else 0.32f)))
        }
        drawRoundRect(colorHex(hex), Offset(w * 0.06f, h * 0.3f), Size(w * 0.34f, h * 0.36f), CornerRadius(5f))
        drawRoundRect(Color.Black.opacity(0.4f), Offset(w * 0.06f, h * 0.3f), Size(w * 0.34f, h * 0.36f), CornerRadius(5f), style = Stroke(1f))
        drawOval(colorHex(0x3e2614), Offset(w * 0.1f, h * 0.52f), Size(h * 0.44f, h * 0.44f), style = Stroke(3f))
        drawLine(colorHex(0x3e2614), Offset(w * 0.38f, h * 0.55f), Offset(w * 0.55f, h * 0.45f), 2f)
    }
}

@Composable
private fun CRPodium(model: CircusModel) {
    val place = model.myRank
    val me = crTeams[model.team]
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, swiftSpring(0.4, 0.6)) }
    Column(
        Modifier.padding(horizontal = 20.dp).graphicsLayer { val s = 0.9f + 0.1f * pop.value; scaleX = s; scaleY = s }
            .widthIn(max = 400.dp).crCardBacking().padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LuText(if (place == 0) "VICTORY!" else "RACE OVER", luSerif(30f, FontWeight.Black).copy(brush = Brush.verticalGradient(listOf(Color.White, colorHex(Lu.gold)))))
        LuText("The ${me.name} came ${crPlaces[place]}" + (if (place == 0) " — the palm branch is yours!" else "."), luFont(16f, Heavy), colorHex(Lu.ink), align = TextAlign.Center)
        Row(Modifier.height(190.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            CRStep(model, 1, 70f)
            CRStep(model, 0, 100f)
            CRStep(model, 2, 50f)
        }
        LuText("4th: ${crTeams[model.order[3]].name}", luFont(13f, Heavy), colorHex(Lu.inkDim))
        if (model.bonus > 0) LuText("+${model.bonus} score for the finish", luFont(14f, Heavy), colorHex(Lu.gold))
        LuText("Winning drivers got a palm branch, a crown — and prize money.", luFont(13f, FontWeight.SemiBold), colorHex(Lu.inkDim), align = TextAlign.Center)
        Box(
            Modifier.tap("NEXT RACE") { model.nextRace() }.testTag("cr.nextRace")
                .drawBehind { drawRoundRect(colorHex(Lu.gold), cornerRadius = CornerRadius(size.height / 2)) }
                .padding(horizontal = 28.dp, vertical = 12.dp),
        ) {
            LuText("NEXT RACE ▶", luFont(18f), colorHex(Lu.inkDark))
        }
    }
}

@Composable
private fun CRStep(model: CircusModel, rank: Int, height: Float) {
    val tm = model.order[rank]
    val t = crTeams[tm]
    val mine = tm == model.team
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (rank == 0) LuText("🌿", sysFont(24f))
        CRMiniChariot(t.hex, Modifier.size(62.dp, 40.dp))
        LuText(if (mine) "YOU" else t.name, luFont(13f), colorHex(if (mine) Lu.gold else Lu.ink))
        Box(
            Modifier.size(84.dp, height.dp).drawBehind {
                val k = density
                drawRoundRect(colorHex(0xefe6d2), cornerRadius = CornerRadius(6 * k))
                val lw = (if (mine) 3f else 1.5f) * k
                drawRoundRect(colorHex(if (mine) Lu.gold else 0x9c8a6a), Offset(lw / 2, lw / 2), Size(size.width - lw, size.height - lw),
                    CornerRadius(6 * k - lw / 2), style = Stroke(lw))
            },
            contentAlignment = Alignment.Center,
        ) {
            LuText(listOf("I", "II", "III")[rank], luSerif(26f, FontWeight.Black), colorHex(0x6a5a3a))
        }
    }
}

// MARK: Backdrop

/** The Circus Maximus: sky over the Palatine, packed stands with waving crowds, team bunting. */
@Composable
private fun CRStands(paused: Boolean) {
    val reduced = LudusMotion.reduced
    val beatTime = rememberGameTime(paused = paused || reduced, fps = 4.0)
    fun DrawScope.crowd(sz: Size, fan: DrawScope.(Float, Float, Int, Int) -> Unit, row: DrawScope.(Float, Int) -> Unit) {
        val top = sz.height * 0.1f
        val n = 26
        for (r in 0 until 22) {
            val y = top + r * sz.height * 0.04f
            row(y, r)
            for (k in 0 until n) fan((k + (if (r % 2 == 0) 0.5f else 0f)) * sz.width / n, y, r, k)
        }
    }
    Box(Modifier.fillMaxSize()) {
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            val w = sz.width
            val h = sz.height
            drawRect(Brush.verticalGradient(listOf(colorHex(0x5aa0d8), colorHex(0xa8d4ee), colorHex(0xf3dcae)), 0f, h), Offset.Zero, sz)
            drawOval(colorHex(0x7a9a5a), Offset(w * 0.3f - w * 0.65f, h * 0.13f - h * 0.1f), Size(w * 1.3f, h * 0.2f))
            for (i in 0 until 7) drawRect(colorHex(0xefe4cc), Offset(w * (0.12f + 0.05f * i) - 2.5f, h * 0.06f - h * 0.02f), Size(5f, h * 0.04f))
            crowd(sz, { x, y, r, k ->
                val hue = listOf(0xd8443a, 0x3f7fd0, 0x3f9a4a, 0xf1ece0, 0x9a6a3a, 0x6b5a8a)[(k * 7 + r * 3) % 6]
                drawRoundRect(colorHex(hue), Offset(x - 5, y + 9), Size(10f, 9f), CornerRadius(3f))
            }, { y, r ->
                drawRect(colorHex(if (r % 2 == 0) 0xcdb38a else 0xbfa478), Offset(0f, y), Size(sz.width, sz.height * 0.04f))
            })
        }
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            val beat = (beatTime.value * 4).toLong().toInt()
            val skin = colorHex(0xe2b48a)
            crowd(sz, { x, y, r, k ->
                val up = Math.floorMod(k * 13 + r * 7 + beat, 9) == 0
                drawOval(skin, Offset(x - 4, y + (if (up) -1 else 2)), Size(8f, 8f))
                if (up) {
                    drawRect(skin, Offset(x - 6, y - 4), Size(2f, 8f))
                    drawRect(skin, Offset(x + 4, y - 4), Size(2f, 8f))
                }
            }, { _, _ -> })
        }
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            val w = sz.width
            val cy = sz.height * 0.09f
            val tw = w / 16
            for (i in 0 until 16) {
                val x = i * tw
                val p = Path().apply { moveTo(x, cy - 9); lineTo(x + tw, cy - 9); lineTo(x + tw / 2, cy + 9); close() }
                drawPath(p, colorHex(crTeams[i % 4].hex))
            }
        }
    }
}
