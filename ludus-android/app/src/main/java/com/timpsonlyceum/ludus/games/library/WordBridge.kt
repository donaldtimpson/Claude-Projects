package com.timpsonlyceum.ludus.games.library

import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.dicePick
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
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
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.easeIn
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.linear
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.pressDip
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.LibrarySpeakerButton
import com.timpsonlyceum.ludus.kit.LocalLudusColumnBleed
import com.timpsonlyceum.ludus.kit.libHash
import com.timpsonlyceum.ludus.kit.libMarked
import com.timpsonlyceum.ludus.kit.libraryShake
import com.timpsonlyceum.ludus.kit.parchment
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

// MARK: - Rana's Editor  (Word Wizards · build sentences, capitals, punctuation, idioms) — WordBridgeView.swift
//
// Rana the frog hops home across the river on a sentence — and she is an editor: the stones must make
// a RIGHT sentence. Tap stones on the bank; each one that fits splashes into the river as the next
// stepping stone and Rana hops on. Capitals, commas and end marks are stones like the words, and
// sound-alike or apostrophe stones compete. Any order that makes a right sentence about the picture is
// accepted. A miss shows the corrected sentence with the fixed stone highlighted and a one-line rule;
// the right stone glows and drops in. Tapping a bank stone always says it — hearing is free.

private data class WBStone(val id: Int, val text: String)

/** How a stone is said aloud when tapped. */
private fun wbSpoken(t: String): String = when (t) {
    "." -> "period"
    "?" -> "question mark"
    "!" -> "exclamation point"
    "," -> "comma"
    else -> t
}

// MARK: - Model

private class BridgeModel : ArcadeModel(GameID.wordBridge.rawValue) {
    var item by mutableStateOf(wbItems[0])
    var pile by mutableStateOf<List<WBStone>>(emptyList())
    var placed by mutableStateOf<List<WBStone>>(emptyList())
    var sinking by mutableStateOf<WBStone?>(null)
    var sinkSlot by mutableIntStateOf(0)
    var glow by mutableStateOf<Int?>(null)
    var frogAt by mutableIntStateOf(-1)
    var home by mutableStateOf(false)
    var roundID by mutableIntStateOf(0)
    var busy by mutableStateOf(false)
    var lesson by mutableStateOf<String?>(null)
    var lessonRule by mutableStateOf<String?>(null)
    var ghost by mutableStateOf(false)
    var nod by mutableIntStateOf(0)
    var wobble by mutableStateOf<Int?>(null)
    var selected by mutableStateOf<Int?>(null)
    var mended by mutableStateOf<Set<Int>>(emptySet())
    var nudge by mutableStateOf(false)
    private var found = HashSet<Int>()

    private var gen = 0
    private var recent: List<String> = emptyList()

    init {
        if (LudusDebug.has("LUDUS_SELFCHECK")) {
            Thread {
                val t0 = System.currentTimeMillis()
                val out = wbSelfCheck(wbItems)
                val bad = out.dropLast(1)
                LudusDebug.log("BRIDGE SELFCHECK: ${if (bad.isEmpty()) "OK" else "${bad.size} PROBLEMS"} ${out.lastOrNull() ?: ""} in ${(System.currentTimeMillis() - t0) / 1000}s")
                bad.forEach { LudusDebug.log("BRIDGE SELFCHECK ✗ $it") }
            }.apply { priority = Thread.MIN_PRIORITY }.start()
        }
    }

    /** About 75 s a level: 15 at I, then 20. */
    override fun perLevel(level: Int): Int = if (level == 1) 15 else 20

    val isFix: Boolean get() = item.kind == WBKind.fix
    val markGiven: Boolean get() = item.kind == WBKind.hear
    private val laid: List<String> get() = placed.map { it.text }

    /** The accepted orders still open after the stones laid so far (hear: without the laid mark). */
    private val open: List<List<String>>
        get() {
            val done = laid
            return item.orders.map { if (markGiven) it.dropLast(1) else it }
                .filter { it.size >= done.size && it.take(done.size) == done }
        }
    /** The sentence the river is laid out for: the first order still open (fix: the river itself). */
    val target: List<String>
        get() {
            if (isFix) return laid
            return open.firstOrNull()?.let { if (markGiven) it + item.orders[0].last() else it } ?: item.orders[0]
        }
    val slots: Int get() = target.size

    override fun onBegin() { recent = emptyList(); next() }

    private fun next() {
        gen += 1
        val k = WBKind.entries.getOrNull(tier(wbKindStarts)) ?: WBKind.hear
        var deck = wbItems.filter { it.kind == k }
        if (k == WBKind.hear) {
            val most = rampInt(3, 4, from = 1.0, to = 1.8)
            deck = deck.filter { it.orders[0].size - 1 <= most }
        }
        val fresh = deck.filter { it.id !in recent }
        item = (if (fresh.isEmpty()) deck else fresh).dicePick()!!
        recent = (recent + item.id).takeLast(14)
        ghost = k == WBKind.hear && !chance(1.0, from = 1.3, to = 1.8)
        var id = 0
        pile = item.pile.diceShuffled().map { s -> id += 1; WBStone(id, s) }
        placed = if (isFix) item.shown.map { s -> id += 1; WBStone(id, s) } else emptyList()
        sinking = null; wobble = null; glow = null; frogAt = -1; home = false; busy = false
        lesson = null; lessonRule = null; selected = null; mended = emptySet(); nudge = false; found = HashSet()
        roundID += 1
        val rid = roundID
        say { if (roundID == rid) heardFor = rid }
    }

    private var heardFor = -1
    override val botReady: Boolean get() = item.kind != WBKind.hear || heardFor == roundID

    /** I: the sentence itself; later only the cue (never the answer). */
    fun say(done: (() -> Unit)? = null) {
        when {
            item.kind == WBKind.hear -> speak(item.orders[0], done)
            item.cue.isNotEmpty() -> LibraryVoice.say(item.cue, then = done)
            else -> done?.invoke()
        }
    }

    /** Says a whole sentence — with a lift for a question and real excitement for a "!". */
    private fun speak(stones: List<String>, done: (() -> Unit)? = null) {
        val text = wbSentence(stones)
        if (stones.lastOrNull() == "!") LibraryVoice.say(text, rate = 0.5f, pitch = 1.32f, then = done)
        else LibraryVoice.say(text, rate = 0.42f, then = done)
    }

    private fun later(t: Double, step: (BridgeModel) -> Unit) {
        val g = gen
        Main.after(t) { if (gen == g && phase == Phase.playing) step(this) }
    }

    // MARK: Build

    private fun fits(text: String): Boolean = open.any { it.size > laid.size && it[laid.size] == text }
    private val rightText: String? get() = open.firstOrNull { it.size > laid.size }?.let { it[laid.size] }
    private val rightNext: WBStone? get() = rightText?.let { r -> pile.firstOrNull { it.text == r } }
    private val complete: Boolean get() = open.any { it.size == laid.size }

    private fun stillNeeded(text: String): Boolean {
        val wanted = open.maxOfOrNull { o -> o.drop(laid.size).count { it == text } } ?: 0
        return pile.count { it.text == text } <= wanted
    }

    fun tap(s: WBStone) {
        if (phase != Phase.playing || busy || s !in pile) return
        if (isFix) { swapIn(s); return }
        if (fits(s.text)) { lay(s, true); return }
        busy = true
        val right = rightText ?: ""
        if (stillNeeded(s.text)) wobble = s.id
        else { pile = pile.filter { it != s }; sinkSlot = placed.size; sinking = s }
        nod += 1
        Sfx.play(SfxKind.thud, 0.7f)
        lesson = wbSentence(laid + right, laid.size) + (if (laid.size + 1 < target.size) " …" else "")
        lessonRule = wbRule(s.text, right, laid.size, item)
        miss(delay = 2.8)
        later(1.0) { m ->
            m.sinking = null; m.wobble = null
            val r = m.rightNext ?: return@later
            m.glow = r.id
            m.later(1.1) { m2 ->
                m2.glow = null
                if (m2.dying) return@later
                m2.lay(r, false)
                m2.later(1.4) { m3 -> if (!m3.home) { m3.lesson = null; m3.lessonRule = null } }
            }
        }
    }

    private fun lay(s: WBStone, scoring: Boolean) {
        busy = true
        pile = pile.filter { it != s }
        placed = placed + s
        Sfx.play(SfxKind.thud)
        Haptics.tap(0.5)
        if (scoring) hit()
        later(0.25) { m ->
            m.frogAt = m.placed.size - 1
            Sfx.play(SfxKind.pop, 0.5f)
            if (m.complete) m.later(0.45) { it.finishSentence() } else m.busy = false
        }
    }

    // MARK: Fix

    fun tapRiver(i: Int) {
        if (phase != Phase.playing || busy || !isFix || i !in placed.indices) return
        LibraryVoice.say(wbSpoken(placed[i].text))
        if (item.fixes[i] != null && i !in mended) {
            nudge = false
            selected = i
            if (found.add(i)) hit()
            return
        }
        busy = true
        wobble = placed[i].id
        nod += 1
        Sfx.play(SfxKind.thud, 0.7f)
        val slot = item.fixes.keys.sorted().firstOrNull { it !in mended }
        if (slot == null) { busy = false; return }
        showFix(slot, "*${placed[i].text}* is right. " + wbRule(item.shown[slot], item.fixes[slot]!!, slot, item))
        miss(delay = 2.8)
        later(1.0) { m -> m.wobble = null; m.autoMend(slot) }
    }

    private fun swapIn(s: WBStone) {
        val slot = selected
        if (slot == null) {
            nudge = true; wobble = s.id
            later(0.6) { it.wobble = null }
            return
        }
        val right = item.fixes[slot]!!
        if (s.text == right) { mend(slot, s, true); return }
        busy = true
        nod += 1
        Sfx.play(SfxKind.thud, 0.7f)
        wobble = s.id
        showFix(slot, wbRule(s.text, right, slot, item))
        miss(delay = 2.8)
        later(1.0) { m -> m.wobble = null; m.autoMend(slot) }
    }

    private fun showFix(slot: Int, rule: String) {
        val fixed = laid.toMutableList()
        fixed[slot] = item.fixes[slot]!!
        lesson = wbSentence(fixed, slot)
        lessonRule = rule
    }

    private fun autoMend(slot: Int) {
        val r = pile.firstOrNull { it.text == item.fixes[slot] } ?: return
        selected = slot
        glow = r.id
        later(1.1) { m ->
            m.glow = null
            if (m.dying) return@later
            m.mend(slot, r, false)
            m.later(1.4) { m2 -> if (!m2.home) { m2.lesson = null; m2.lessonRule = null } }
        }
    }

    private fun mend(slot: Int, s: WBStone, scoring: Boolean) {
        busy = true
        val old = placed[slot]
        pile = pile.filter { it != s }
        placed = placed.toMutableList().also { it[slot] = s }
        sinkSlot = slot; sinking = old
        mended = mended + slot
        selected = null
        Sfx.play(SfxKind.thud); Haptics.tap(0.5)
        if (scoring) hit()
        later(0.6) { m ->
            m.sinking = null
            if (m.mended.size == m.item.fixes.size) m.hopAcross(0) else m.busy = false
        }
    }

    private fun hopAcross(i: Int) {
        if (i >= placed.size) { finishSentence(); return }
        frogAt = i
        Sfx.play(SfxKind.pop, 0.4f)
        later(0.2) { it.hopAcross(i + 1) }
    }

    private fun finishSentence() {
        home = true
        lesson = null; lessonRule = null
        Sfx.play(SfxKind.sparkle)
        speak(if (markGiven) laid + item.orders[0].last() else laid)
        if (item.kind == WBKind.idiom) lessonRule = item.rule
        // Leftover trap stones sink.
        later(0.5) { it.pile = emptyList() }
        later(if (item.kind == WBKind.idiom) 3.4 else 2.2) { it.next() }
    }

    override fun botAct(correct: Boolean) {
        if (busy || home) return
        if (isFix) {
            val sel = selected
            if (sel != null) {
                val right = pile.firstOrNull { it.text == item.fixes[sel] }
                val wrong = pile.filter { it.text != item.fixes[sel] }
                if (correct || wrong.isEmpty()) right?.let { tap(it) } else tap(wrong.botPick()!!)
            } else {
                val bad = item.fixes.keys.sorted().filter { it !in mended }
                val good = placed.indices.filter { item.fixes[it] == null }
                if (correct || good.isEmpty()) bad.botPick()?.let { tapRiver(it) } else tapRiver(good.botPick()!!)
            }
            return
        }
        val wrong = pile.filter { !fits(it.text) }
        if (correct || wrong.isEmpty()) rightNext?.let { tap(it) } else tap(wrong.botPick()!!)
    }
}

// MARK: - Views

@Composable
fun WordBridgeView(onClose: () -> Unit) {
    val model = remember { BridgeModel() }
    ArcadeShell(
        model,
        GameID.wordBridge.spec ?: GameSpec("Rana's Editor", "", "", GameID.wordBridge),
        accent = 0x7fd6c2,
        onClose = { LibraryVoice.stop(); onClose() },
        backdrop = { RiverScene() },
    ) { BridgePlay(model) }
    DisposableEffect(Unit) { onDispose { LibraryVoice.stop() } }
}

/** Behind everything (full screen): sky above, sandy bank below. */
@Composable
private fun RiverScene() {
    Canvas(Modifier.fillMaxSize()) {
        val h2 = size.height / 2
        drawRect(Brush.verticalGradient(listOf(colorHex(0x8fd0f0), colorHex(0xd6eef5)), 0f, h2), size = Size(size.width, h2))
        drawRect(Brush.verticalGradient(listOf(colorHex(0xc9a46a), colorHex(0x9c7a48)), h2, size.height), Offset(0f, h2), Size(size.width, h2))
    }
}

/** A ripple: 34 wide, its crest 2.5 above the ends (whose line sits 1.5 below the art's centre). */
private val wbRipple = AmbientArt(Size(38f, 10f)) { sz ->
    val y = sz.height / 2 + 1.5f
    val p = Path().apply { moveTo(2f, y); quadraticTo(19f, y - 5, 36f, y) }
    drawPath(p, Color.White.opacity(0.28f), style = Stroke(2f))
}

/** Far bank with reeds and hills, the flowing river, the near bank's grassy lip and pebbles. */
@Composable
private fun RiverBand(size: Size, top: Float, bottom: Float, paused: Boolean) {
    val measurer = rememberTextMeasurer()
    val w = size.width
    Box(Modifier.fillMaxSize()) {
        PtCanvas(Modifier.size(w.dp, size.height.dp)) {
            drawOval(colorHex(0x9fcf86), Offset(w * 0.2f - w * 0.45f, top - 30 - 60), Size(w * 0.9f, 120f))
            drawOval(colorHex(0x8cc47a), Offset(w * 0.85f - w * 0.4f, top - 22 - 50), Size(w * 0.8f, 100f))
            drawRect(Brush.verticalGradient(listOf(colorHex(0x7fbf5a), colorHex(0x5a9c3f)), top - 58, top + 6), Offset(0f, top - 58), Size(w, 64f))
            drawRect(Brush.verticalGradient(listOf(colorHex(0x46a6cf), colorHex(0x2a7fb0), colorHex(0x2b6f9f)), top, bottom), Offset(0f, top), Size(w, bottom - top))
        }
        AmbientLayer(Modifier.size(w.dp, size.height.dp), fps = 20.0, paused = paused) { _ ->
            (0 until 24).map { i ->
                val y = top + 12 + libHash(i, 7) * (bottom - top - 24)
                val span = w + 120.0
                val v = 18 * (0.6 + libHash(i, 9))
                val x0 = libHash(i, 8) * span
                AmbientSprite(wbRipple, Offset(0f, y - 1.5f), tracks = listOf(
                    AmbientTrack("position.x", span / v) { t -> (x0 + t * v) % span - 60 + 17 }))
            }
        }
        PtCanvas(Modifier.size(w.dp, size.height.dp)) {
            drawRoundRect(colorHex(0x4f8a35), Offset(-10f, top - 5), Size(w + 20, 10f), CornerRadius(5f))
            drawRoundRect(colorHex(0x6aa84a), Offset(-10f, bottom - 7), Size(w + 20, 14f), CornerRadius(7f))
            for (k in 0 until 6) {
                val x = w * (0.04f + k * 0.13f)
                rotate((k % 3) * 6f - 6f, Offset(x, top - 14)) {
                    drawRoundRect(colorHex(0x3f7a2f), Offset(x - 2.5f, top - 14 - 18), Size(5f, 36f), CornerRadius(2.5f))
                }
                drawRoundRect(colorHex(0x7a4a24), Offset(x + 1 - 4, top - 32 - 8), Size(8f, 16f), CornerRadius(4f))
            }
            for (k in 0 until 10) {
                val x = libHash(k, 21) * w
                val y = bottom + 30 + libHash(k, 22) * (size.height - bottom - 40)
                if (k % 3 == 0) drawTextPt(measurer, listOf("🌼", "🌸", "🌿")[(k / 3) % 3], sysFont(16f), Offset(x, y))
                else { val ew = 10 + libHash(k, 23) * 10; drawOval(colorHex(0x8a6a40).opacity(0.6f), Offset(x - ew / 2, y - 3.5f), Size(ew, 7f)) }
            }
        }
    }
}

@Composable
private fun BridgePlay(model: BridgeModel) {
    val bleed = LocalLudusColumnBleed.current
    val shakes = remember { Animatable(0f) }
    val hop = remember { Animatable(0f) }
    val dens = LocalDensity.current.density

    LaunchedEffect(model.nod) { if (model.nod > 0) shakes.animateTo(shakes.value + 1, linear(0.5)) }
    var lastFrog by remember { mutableIntStateOf(model.frogAt) }
    LaunchedEffect(model.frogAt) {
        if (model.frogAt == lastFrog) return@LaunchedEffect
        lastFrog = model.frogAt
        hop.animateTo(1f, easeOut(0.12))
        hop.animateTo(0f, easeIn(0.14))
    }
    LaunchedEffect(model.home) {
        if (model.home) { hop.animateTo(1f, easeOut(0.18)); delay(20); hop.animateTo(0f, easeIn(0.2)) }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val size = Size(maxWidth.value, maxHeight.value)
        val small = model.slots > 6 || model.item.pile.size > 9
        val riverTop = max(236f, size.height * 0.33f)
        val riverBottom = size.height * 0.68f
        fun stoneW(s: String): Float {
            if (s.length == 1 && !(s.firstOrNull()?.isLetter() ?: false)) return if (small) 34f else 40f
            return max(s.length, 1) * (if (small) 11.2f else 13f) + (if (small) 22f else 28f)
        }
        val slots = slotCenters(model.target, size, small, riverTop, riverBottom, ::stoneW)
        val start = Offset(34f, slots.firstOrNull()?.y ?: (size.height * 0.35f))
        val homeP = Offset(size.width - 58, riverTop - 30)

        androidx.compose.runtime.key(model.roundID) {
            Box(Modifier.fillMaxSize()) {
                // The river runs on past the column's edges when sideways (centred, `bleed` each side).
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Box(Modifier.requiredSize((size.width + bleed * 2).dp, size.height.dp)) {
                        RiverBand(Size(size.width + bleed * 2, size.height), riverTop, riverBottom, model.phase != ArcadeModel.Phase.playing)
                    }
                }
                LilyPad(70f, Modifier.position(homeP))
                LilyPad(56f, Modifier.position(start))
                for (i in 0 until model.slots) if (i in slots.indices) androidx.compose.runtime.key("slot", i) {
                    Slot(model, i, slots[i], small, ::stoneW)
                }
                // The stone that sank (a trap, or the stone a fix replaced)
                val sinkShown = remember { arrayOfNulls<WBStone>(1) }
                model.sinking?.let { sinkShown[0] = it }
                val sp = slots.getOrNull(model.sinkSlot)
                if (sp != null) AnimatedVisibility(model.sinking != null, Modifier.position(sp),
                    enter = fadeIn(easeInOut(0.3)) + scaleIn(easeInOut(0.3), 1.4f),
                    exit = fadeOut(easeInOut(0.3)) + androidx.compose.animation.slideOutVertically(easeInOut(0.3)) { (30 * dens).toInt() }) {
                    sinkShown[0]?.let { StoneView(it.text, small, sunk = true) }
                }
                Frog(model, slots, start, homeP, { shakes.value }, { hop.value })
                PileView(model, size, small)
                Box(Modifier.fillMaxWidth().padding(top = 58.dp, start = 14.dp, end = 14.dp)) { BridgeBanner(model) }
            }
        }
    }
}


/** Slots flow like text across the river, centred row by row. */
private fun slotCenters(words: List<String>, size: Size, small: Boolean, riverTop: Float, riverBottom: Float, stoneW: (String) -> Float): List<Offset> {
    val maxW = size.width - 74
    val gapX = if (small) 6f else 8f
    val rows = mutableListOf(mutableListOf<Int>())
    val widths = mutableListOf(0f)
    for (i in words.indices) {
        val w = stoneW(words[i]) + gapX
        if (widths.last() + w > maxW && rows.last().isNotEmpty()) {
            val carry = mutableListOf<Int>()
            val isMark = words[i] == "," || words[i] in wbMarks
            if (isMark && rows.last().size > 1) {
                val last = rows.last().removeAt(rows.last().size - 1)
                carry.add(last); widths[widths.size - 1] = widths.last() - (stoneW(words[last]) + gapX)
            }
            rows.add(carry); widths.add(carry.map { stoneW(words[it]) + gapX }.sum())
        }
        rows.last().add(i); widths[widths.size - 1] = widths.last() + w
    }
    val mid = (riverTop + riverBottom) / 2
    val gap = min(94f, (riverBottom - riverTop - 56) / max(1, rows.size - 1))
    val out = MutableList(words.size) { Offset.Zero }
    rows.forEachIndexed { r, row ->
        val y = mid + (r - (rows.size - 1) / 2f) * gap
        var x = 66 + (maxW - widths[r]) / 2
        for (i in row) { val w = stoneW(words[i]) + gapX; out[i] = Offset(x + w / 2, y); x += w }
    }
    return out
}

@Composable
private fun Slot(model: BridgeModel, i: Int, p: Offset, small: Boolean, stoneW: (String) -> Float) {
    val word = model.target.getOrNull(i) ?: return
    val isMark = i == model.target.size - 1
    val px by animateFloatAsState(p.x, swiftSpring(0.38, 0.7), label = "sx")
    val py by animateFloatAsState(p.y, swiftSpring(0.38, 0.7), label = "sy")
    if (i < model.placed.size) {
        val s = model.placed[i]
        androidx.compose.runtime.key(s.id) {
            val inA = remember { Animatable(0f) }
            LaunchedEffect(Unit) { inA.animateTo(1f, swiftSpring(0.38, 0.7)) }
            val wob by animateFloatAsState(if (model.wobble == s.id) 1f else 0f, linear(0.45), label = "wob")
            Box(Modifier.position(px, py).graphicsLayer {
                val k = inA.value
                val sc = 1.5f - 0.5f * k
                scaleX = sc; scaleY = sc; alpha = k.coerceIn(0f, 1f)
                translationX = libraryShake(wob, 7f) * density
            }.then(if (model.isFix) Modifier.tap(wbSpoken(s.text)) { model.tapRiver(i) }.testTag("river.$i") else Modifier)) {
                StoneView(s.text, small, wrong = model.wobble == s.id, picked = model.selected == i, mended = i in model.mended)
            }
        }
    } else if (isMark && model.markGiven) {
        Box(Modifier.position(px, py)) { StoneView(word, small) }
    } else {
        // An empty ripple where the next stone goes (a faint ghost word while it's easy).
        val next = i == model.placed.size
        Box(Modifier.position(px, py).size(stoneW(word).dp, (if (small) 40 else 46).dp).drawBehind {
            val k = density
            val lw = (if (next) 3f else 2f) * k
            drawOval(Color.White.opacity(if (next) 0.75f else 0.3f), Offset(lw / 2, lw / 2), Size(size.width - lw, size.height - lw),
                style = Stroke(lw, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6 * k, 6 * k))))
        }, contentAlignment = Alignment.Center) {
            LuText(if (model.ghost) word else " ", luFont(if (small) 17f else 20f, Heavy), Color.White.opacity(0.45f), maxLines = 1)
        }
    }
}

@Composable
private fun Frog(model: BridgeModel, slots: List<Offset>, start: Offset, home: Offset, shakes: () -> Float, hop: () -> Float) {
    val p = when {
        model.home -> home
        model.frogAt >= 0 && model.frogAt in slots.indices -> slots[model.frogAt]
        else -> start
    }
    val spec = if (model.home) swiftSpring<Float>(0.6, 0.7) else swiftSpring(0.36, 0.72)
    val fx by animateFloatAsState(p.x, spec, label = "fx")
    val fy by animateFloatAsState(p.y, spec, label = "fy")
    Box(Modifier.position(fx, fy).size(70.dp, 64.dp).graphicsLayer {
        translationX = libraryShake(shakes(), 7f) * density
        translationY = (-42f - 12f * hop()) * density
        scaleX = 0.82f; scaleY = 0.82f
    }) {
        FrogView(model.home, model.lesson != null && !model.home)
    }
}

@Composable
private fun PileView(model: BridgeModel, size: Size, small: Boolean) {
    // Every stone the bank has held this round, in order; the ones gone animate out.
    val ever = remember(model.roundID) { mutableStateListOf<WBStone>() }
    for (s in model.pile) if (s !in ever) ever.add(s)
    val pileSet = model.pile.toSet()
    val finishing = model.home
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom)) {
        if (model.isFix && !model.home) {
            val sel = model.selected == null
            Box(Modifier.drawBehind { drawRoundRect(colorHex(0xf3e2b8).opacity(if (sel) 0.55f else 0.95f), cornerRadius = CornerRadius(size.height / 2)) }
                .padding(horizontal = 10.dp, vertical = 4.dp)) {
                LuText(if (sel) "SWAP-IN STONES" else "TAP THE STONE TO SWAP IN", luFont(13f, Heavy).tracking(1.4f),
                    colorHex(if (sel) 0x5a4426 else 0x2a1d10).opacity(if (sel) 0.7f else 1f))
            }
        }
        Box(Modifier.size((size.width - 24).dp, (size.height * 0.25f).dp).padding(bottom = 0.dp), contentAlignment = Alignment.Center) {
            FlowRows(if (small) 8f else 10f) {
                for (s in ever) androidx.compose.runtime.key(s.id) {
                    androidx.compose.animation.AnimatedVisibility(s in pileSet,
                        enter = fadeIn(swiftSpring(0.35, 0.7)) + scaleIn(swiftSpring(0.35, 0.7), 0.4f),
                        exit = if (finishing) fadeOut(easeIn(0.4)) + scaleOut(easeIn(0.4), 0.4f) else fadeOut(swiftSpring(0.35, 0.7)) + scaleOut(swiftSpring(0.35, 0.7), 0.4f)) {
                        val wob by animateFloatAsState(if (model.wobble == s.id) 1f else 0f, linear(0.45), label = "pw")
                        Box(Modifier.heightIn(min = 48.dp).graphicsLayer { translationX = libraryShake(wob, 8f) * density }
                            .tap(wbSpoken(s.text)) { LibraryVoice.say(wbSpoken(s.text)); model.tap(s) }.testTag("stone.${s.text}"),
                            contentAlignment = Alignment.Center) {
                            StoneView(s.text, small, glow = model.glow == s.id, wrong = model.wobble == s.id)
                        }
                    }
                }
            }
        }
        Box(Modifier.size(1.dp, 10.dp))
    }
}

/** Wraps its children into centred rows (children of zero width take no room). */
@Composable
private fun FlowRows(spacing: Float, content: @Composable () -> Unit) {
    Layout(content) { measurables, c ->
        val sp = (spacing * density).toInt()
        val ps = measurables.map { it.measure(Constraints()) }
        val width = if (c.hasBoundedWidth) c.maxWidth else 360
        data class Row(val idx: MutableList<Int>, var w: Int, var h: Int)
        val rows = mutableListOf(Row(mutableListOf(), 0, 0))
        ps.forEachIndexed { i, p ->
            if (p.width == 0) return@forEachIndexed
            val add = (if (rows.last().idx.isEmpty()) 0 else sp) + p.width
            if (rows.last().w + add > width && rows.last().idx.isNotEmpty()) rows.add(Row(mutableListOf(), 0, 0))
            val extra = (if (rows.last().idx.isEmpty()) 0 else sp) + p.width
            rows.last().idx.add(i); rows.last().w += extra; rows.last().h = max(rows.last().h, p.height)
        }
        val h = rows.sumOf { it.h } + sp * max(0, rows.size - 1)
        layout(width, min(h, if (c.hasBoundedHeight) c.maxHeight else h)) {
            var y = 0
            for (r in rows) {
                var x = (width - r.w) / 2
                for (i in r.idx) { val p = ps[i]; p.place(x, y + (r.h - p.height) / 2); x += p.width + sp }
                y += r.h + sp
            }
            // zero-width (gone) children still need a place
            ps.forEachIndexed { i, p -> if (p.width == 0) p.place(0, 0) }
        }
    }
}

// MARK: Banner

@Composable
private fun BridgeBanner(model: BridgeModel) {
    val item = model.item
    val heading = if (model.home) (if (item.kind == WBKind.idiom) "SAYING LEARNED!" else "HOP HOME!") else when (item.kind) {
        WBKind.hear -> "BUILD WHAT YOU HEAR"
        WBKind.picture, WBKind.capitals -> "SAY WHAT YOU SEE"
        WBKind.commas -> if (item.cue.isEmpty()) "SAY WHAT YOU SEE" else "ANSWER IN A SENTENCE"
        WBKind.apostrophes -> "PICK THE RIGHT WORD"
        WBKind.fix -> "FIX THE SENTENCE"
        WBKind.idiom -> item.title
        WBKind.join -> "JOIN THEM INTO ONE"
    }
    val prompt: String = when {
        model.home -> wbSentence(if (model.markGiven) model.placed.map { it.text } + item.orders[0].last() else model.placed.map { it.text })
        model.isFix -> {
            val left = item.fixes.size - model.mended.size
            when {
                model.nudge -> "First tap a *wrong* stone in the river"
                model.selected != null -> "Now tap the stone to swap in"
                left == 1 -> "*1 stone* is wrong — tap it"
                else -> "*$left stones* are wrong — tap one"
            }
        }
        item.cue.isNotEmpty() -> if (item.kind == WBKind.idiom && item.title == "WHAT DOES IT MEAN?") "*${item.cue}*" else item.cue
        else -> when (item.kind) {
            WBKind.hear -> "Tap the stones in order"
            WBKind.picture -> "Build a sentence about the picture"
            WBKind.capitals -> "Capitals and end marks count!"
            WBKind.commas -> "Commas are stones too"
            else -> "Build a sentence about the picture"
        }
    }
    val showSpeaker = item.kind == WBKind.hear || item.cue.isNotEmpty()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 84.dp).parchment(18f).padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (item.pic.isNotEmpty()) {
            Box(Modifier.size(84.dp, 62.dp).drawBehind {
                val k = density
                drawRoundRect(Color.White.opacity(0.55f), cornerRadius = CornerRadius(14 * k))
                drawRoundRect(colorHex(0x8a5a2b).opacity(0.35f), Offset(0.75f * k, 0.75f * k), Size(size.width - 1.5f * k, size.height - 1.5f * k), CornerRadius(13.25f * k), style = Stroke(1.5f * k))
            }, contentAlignment = Alignment.Center) {
                LuText(item.pic, sysFont(46f), maxLines = 1, minimumScaleFactor = 0.4f)
            }
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            Column(Modifier.alpha(if (model.lesson == null) 1f else 0f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                LuText(heading, luFont(13f, Heavy).tracking(1.4f), colorHex(0x6a4a22))
                LibRich(libMarked(prompt, 0x2a1d10, 0x1f6f5c), luFont(if (model.home) 18f else 16f, Heavy), maxLines = 2, minimumScaleFactor = 0.7f)
                val r = model.lessonRule
                if (model.home && r != null) LibRich(libMarked(r, 0x5a4426, 0x1f6f5c), luFont(13f, FontWeight.Bold), maxLines = 2, minimumScaleFactor = 0.85f)
            }
            val shown = remember { arrayOfNulls<Pair<String, String?>>(1) }
            model.lesson?.let { shown[0] = it to model.lessonRule }
            androidx.compose.animation.AnimatedVisibility(model.lesson != null, enter = fadeIn(easeOut(0.2)), exit = fadeOut(snap())) {
                shown[0]?.let { (l, r) ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        LibRich(libMarked(l, 0x2a1d10, 0xb0371c), luFont(17f, Heavy), maxLines = 2, minimumScaleFactor = 0.7f)
                        if (r != null) LibRich(libMarked(r, 0x5a4426, 0xb0371c), luFont(13f, FontWeight.Bold), maxLines = 2, minimumScaleFactor = 0.85f)
                    }
                }
            }
        }
        Spacer(Modifier.width(0.dp))   // iOS's Spacer(minLength: 0): one more spaced gap
        if (showSpeaker) LibrarySpeakerButton(size = 46f) { model.say() }
    }
}

/** A river stone with a word (or a mark) chiselled into it. */
@Composable
private fun StoneView(text: String, small: Boolean, glow: Boolean = false, wrong: Boolean = false, sunk: Boolean = false,
                      picked: Boolean = false, mended: Boolean = false) {
    val isMark = text.length == 1 && !(text.firstOrNull()?.isLetter() ?: false)
    // The glow pulses (scale 1 ↔ 1.1); still under Reduce Motion.
    val pulse = if (glow && !LudusMotion.reduced) {
        rememberInfiniteTransition(label = "glow").animateFloat(0f, 1f, infiniteRepeatable(tween(400, easing = com.timpsonlyceum.ludus.core.SwiftEaseInOut), RepeatMode.Reverse), label = "g").value
    } else if (glow) 1f else 0f
    val pk by animateFloatAsState(if (picked) 1f else 0f, swiftSpring(0.3, 0.6), label = "pk")
    val sc = 1f + 0.1f * pulse + 0.08f * pk
    val verdict = if (glow || mended) AnswerVerdict.right else if (wrong) AnswerVerdict.wrong else null
    // iOS animates every glow-driven property with the repeating ease (`.animation(…repeatForever, value: glow)`):
    // the outline's colour and width, the shadow, the scale — and the ✓'s fade-in transition, so the tick
    // pulses with it. `pulse` is that animation's progress.
    val baseStroke = colorHex(if (wrong || picked) Lu.coral else if (mended) Lu.mint else 0x6f6a60)
    val baseLw = if (wrong || picked) 4f else if (mended) 2.5f else 1.5f
    val stroke = androidx.compose.ui.graphics.lerp(baseStroke, colorHex(0xffd23f), pulse)
    val lw = baseLw + (4f - baseLw) * pulse
    val markA = if (glow) pulse else 1f
    val shadowC = androidx.compose.ui.graphics.lerp(Color.Black.opacity(0.25f), colorHex(0xffd23f).opacity(0.9f), pulse)
    val shape = RoundedCornerShape(16.dp)
    Box(Modifier.graphicsLayer { scaleX = sc; scaleY = sc; translationY = -6f * pk * density; alpha = if (sunk) 0.55f else 1f }) {
    Box(
        Modifier
            .dropShadow(shape, shadowC, (3f + 9f * pulse).dp, y = 2.dp)
            .drawBehind {
                val k = density
                val r = CornerRadius(16 * k)
                drawRoundRect(colorHex(0x6f6a60), Offset(0f, 4 * k), size, r)
                drawRoundRect(Brush.verticalGradient(if (mended) listOf(colorHex(0xe6f4dc), colorHex(0xa9c79a)) else listOf(colorHex(0xe9e2d2), colorHex(0xb9b09c))), cornerRadius = r)
                drawCircle(Color.White.opacity(0.25f), 5 * k, Offset(size.width / 2 - 12 * k, size.height / 2 - 10 * k))
                drawRoundRect(stroke, Offset(lw * k / 2, lw * k / 2), Size(size.width - lw * k, size.height - lw * k), CornerRadius(16 * k - lw * k / 2), style = Stroke(lw * k))
            }
            .widthIn(min = (if (isMark) (if (small) 30 else 36) else 40).dp)
            .heightIn(min = (if (small) 40 else 46).dp)
            .padding(horizontal = (if (isMark) 4 else if (small) 11 else 14).dp),
        contentAlignment = Alignment.Center,
    ) {
        LuText(text, luFont(if (isMark) (if (small) 30f else 34f) else (if (small) 17f else 20f), Heavy), colorHex(0x2b2620),
            Modifier.graphicsLayer { translationY = (if (isMark && text != "?" && text != "!") -7f else 0f) * density }, maxLines = 1)
    }
    Box(Modifier.matchParentSize().graphicsLayer { alpha = markA }.answerMark(verdict, (if (small) 18 else 20).dp, Alignment.TopEnd, 4.dp))
    }
}

/** A lily pad (a circle with its notch) and a pink flower; `size` wide, 0.62·size tall. */
@Composable
private fun LilyPad(size: Float, modifier: Modifier) {
    Canvas(modifier.size(size.dp, (size * 0.62f).dp).graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        val k = density
        val s = size * k
        val d = s * 0.62f
        val c = Offset(this.size.width / 2, this.size.height / 2)
        drawCircle(Brush.verticalGradient(listOf(colorHex(0x6cbf4f), colorHex(0x3f8a33)), 0f, this.size.height), d / 2, c)
        val nc = Offset(c.x + s * 0.22f, c.y - s * 0.12f)
        rotate(-30f, nc) { drawRect(Color.Black, Offset(nc.x - s * 0.25f, nc.y - s * 0.06f), Size(s * 0.5f, s * 0.12f), blendMode = BlendMode.DstOut) }
        drawCircle(colorHex(0xf3a6c8), s * 0.09f, Offset(c.x - s * 0.2f, c.y + s * 0.12f))
    }
}

/** Rana the frog: round body, big eye bumps, a wide smile — and an editor's pencil behind one eye. 70 × 64. */
@Composable
private fun FrogView(happy: Boolean, sad: Boolean) {
    val measurer = rememberTextMeasurer()
    Canvas(Modifier.fillMaxSize()) {
        val k = density
        // soft shadow (.shadow black .25, radius 3, y 3) of the body, legs and eye bumps — blurred in
        // pixels, outside the points scale, so the blur is the same width as iOS's
        drawIntoCanvas { cv ->
            val p = android.graphics.Paint().apply {
                isAntiAlias = true
                color = Color.Black.opacity(0.25f).toArgb()
                maskFilter = android.graphics.BlurMaskFilter(((3f - 0.5f) / 0.57735f) * k, android.graphics.BlurMaskFilter.Blur.NORMAL)
            }
            val sp = android.graphics.Path()
            fun oval(cx: Float, cy: Float, w: Float, h: Float) =
                sp.addOval(android.graphics.RectF((cx - w / 2) * k, (cy + 3 - h / 2) * k, (cx + w / 2) * k, (cy + 3 + h / 2) * k), android.graphics.Path.Direction.CW)
            oval(35f - 24, 32f + 14, 24f, 16f); oval(35f + 24, 32f + 14, 24f, 16f)
            oval(35f, 32f, 58f, 44f)
            oval(35f - 14, 32f - 20, 24f, 24f); oval(35f + 14, 32f - 20, 24f, 24f)
            cv.nativeCanvas.drawPath(sp, p)
        }
        scale(k, k, Offset.Zero) {
            val c = Offset(35f, 32f)
            // the editor's pencil
            val pc = Offset(c.x + 24, c.y - 30)
            rotate(-28f, pc) {
                val l = pc.x - 18
                drawRoundRect(colorHex(0xf2c14e), Offset(l, pc.y - 3), Size(30f, 6f), CornerRadius(3f))
                drawRoundRect(colorHex(0xe8899a), Offset(l, pc.y - 3), Size(6f, 6f), CornerRadius(3f))
                drawPath(Path().apply { moveTo(l + 29, pc.y - 3); lineTo(l + 36, pc.y); lineTo(l + 29, pc.y + 3); close() }, colorHex(0xf1dcb4))
            }
            drawOval(colorHex(0x3f9a3a), Offset(c.x - 24 - 12, c.y + 14 - 8), Size(24f, 16f))
            drawOval(colorHex(0x3f9a3a), Offset(c.x + 24 - 12, c.y + 14 - 8), Size(24f, 16f))
            drawOval(Brush.verticalGradient(listOf(colorHex(0x7ed957), colorHex(0x3f9a3a)), c.y - 22, c.y + 22), Offset(c.x - 29, c.y - 22), Size(58f, 44f))
            drawOval(colorHex(0xd9f5b0), Offset(c.x - 17, c.y + 10 - 10), Size(34f, 20f))
            for (sgn in listOf(-1f, 1f)) {
                val ec = Offset(c.x + sgn * 14, c.y - 20)
                drawCircle(colorHex(0x6cc94a), 12f, ec)
                drawCircle(Color.White, 8.5f, ec)
                if (happy) drawTextPt(measurer, "^", sysFont(14f / 0.86f, FontWeight.Black).copy(color = Color.Black), Offset(ec.x, ec.y + 2))
                else drawCircle(Color.Black, 4f, Offset(ec.x, ec.y + if (sad) 3 else 0))
            }
            // (iOS strokes a mouth Path inside a zero-size frame, which SwiftUI never draws: Rana has no mouth.)
            drawCircle(colorHex(0xf28b82).opacity(0.6f), 4f, Offset(c.x - 18, c.y - 2))
            drawCircle(colorHex(0xf28b82).opacity(0.6f), 4f, Offset(c.x + 18, c.y - 2))
        }
    }
}
