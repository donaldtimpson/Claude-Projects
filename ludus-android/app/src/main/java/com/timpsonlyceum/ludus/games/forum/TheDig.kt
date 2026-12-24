package com.timpsonlyceum.ludus.games.forum

import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.LudusDice
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.timpsonlyceum.ludus.core.AnswerMark
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.LibraryVoice
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luShade
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.shadow
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.LibrarySpeakerButton
import com.timpsonlyceum.ludus.kit.ludusBleed
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

// MARK: - The Dig (TheDigView.swift · Forum · History · chronology & stratigraphy)
//
// You're the archaeologist building a dig SECTION. Layers carry NO labels: the only clues are the
// finds already buried. A find comes up in the sieve; drop it into the gap where it belongs — deeper
// is older. When the section is complete the brush sweeps each layer and its dates appear.

// MARK: Model

private class DigModel : ArcadeModel(GameID.dig.rawValue) {
    enum class Stage { settling, waiting, placed, missed, reveal }

    data class Layer(val id: Int, val finds: List<DigFind>, val soil: Int)

    var layers by mutableStateOf<List<Layer>>(emptyList())      // bottom → top
    var current by mutableStateOf<DigFind?>(null)
    var stage by mutableStateOf(Stage.settling)
    var roundNo by mutableIntStateOf(0)
    var sectionNo by mutableIntStateOf(0)
    var datesShown by mutableStateOf(false)
    var tiesOn by mutableStateOf(false)
    var pitBeside by mutableStateOf<Int?>(null)
    var lastPlaced by mutableStateOf<Int?>(null)                 // layer id the trowel pats
    var trowelTick by mutableIntStateOf(0)
    var missedLayer by mutableStateOf<Int?>(null)
    var revealed by mutableIntStateOf(0)
    var line by mutableStateOf("")
    var sub by mutableStateOf("")
    var good by mutableStateOf(true)
    private var queue = ArrayList<DigFind>()
    private var pit = false
    private var layerSerial = 0

    init {
        if (LudusDebug.has("LUDUS_SELFCHECK")) DigGen.selfCheck()
    }

    override fun onBegin() { LibraryVoice.stop(); newSection() }

    private fun later(s: Double, f: (DigModel) -> Unit) = forumAfter(this, s, { it.roundNo }, f)

    fun newSection() {
        roundNo += 1; sectionNo += 1
        datesShown = tier(listOf(1.0, 6.3)) == 1
        // Without dates, eras stay at least 2 apart (so 5 finds at most).
        val n = if (datesShown) rampInt(2, 6, to = 6.0) else min(5, rampInt(2, 6, to = 6.0))
        val gap = rampInt(5, 2, from = 1.0, to = 5.5)
        tiesOn = d >= 7.9
        val tie = tiesOn && chance(0.55, from = 7.9, to = 9.2)
        var trap = if (chance(0.55, from = 8.4, to = 9.6)) (if (LudusDice.coin()) DigTrap.fossil else DigTrap.pit) else DigTrap.none
        // LUDUS_DIG_TRAP=pit|fossil forces that trap into every section (for checking it).
        LudusDebug.env("LUDUS_DIG_TRAP")?.let { trap = if (it == "pit") DigTrap.pit else DigTrap.fossil }
        val s = DigGen.section(n, gap, datesShown, tie, trap, easy = d < 2.5)
        if (tie || trap != DigTrap.none) datesShown = true
        queue = ArrayList(s.finds); pit = s.pit
        layers = emptyList(); current = null; stage = Stage.settling; revealed = 0
        pitBeside = null; missedLayer = null; lastPlaced = null
        line = "A new trench!"; sub = "Deeper is older."; good = true
        later(0.6) { it.buryFirst() }
    }

    private fun buryFirst() {
        if (queue.isEmpty()) return
        val f = queue.removeAt(0)
        insert(f, DigSlot.gap(0))
        Sfx.play(SfxKind.thud)
        line = f.name; sub = "goes in first"
        val round = roundNo
        LibraryVoice.say(if (d < 4) "First, ${f.name}." else f.name) {
            if (roundNo == round && phase == Phase.playing) later(0.3) { it.nextFind() }
        }
    }

    fun nextFind() {
        roundNo += 1
        if (queue.isEmpty()) { reveal(); return }
        val f = queue.removeAt(0)
        current = f
        missedLayer = null
        pitBeside = if (pit && queue.isEmpty() && layers.size >= 2) LudusDice.int(0..(layers.size - 2)) else null
        stage = Stage.waiting
        good = true
        line = f.name
        val j = pitBeside
        sub = if (j != null) "Found in a pit, down by ${layers[j].finds[0].the}!"
        else if (d < 3) "Older or newer? Deeper is older."
        else if (layers.size == 1) "Above it, or below?" else "Where does it go?"
        // With LUDUS_DIG_TRAP set, log the pit or fossil find as it comes up (the capture scripts wait for it).
        if (LudusDebug.has("LUDUS_DIG_TRAP") && (j != null || f.fossil)) LudusDebug.log(if (f.fossil) "[Dig] fossil: ${f.name}" else "[Dig] pit: ${f.name}")
        val round = roundNo
        LibraryVoice.say(if (d < 3) "${f.name}. Older, or newer?" else f.name) {
            if (roundNo == round) namedFor = round
        }
    }

    val openSlots: List<DigSlot>
        get() = (0..layers.size).map { DigSlot.gap(it) } + (if (tiesOn) layers.indices.map { DigSlot.layer(it) } else emptyList())

    val rightSlot: DigSlot? get() = current?.let { DigGen.slot(it, layers.map { l -> l.finds }) }

    private fun insert(f: DigFind, s: DigSlot) {
        when (s) {
            is DigSlot.gap -> {
                val k = s.k
                val near = setOf(if (k > 0) layers[k - 1].soil else -1, if (k < layers.size) layers[k].soil else -1)
                val soil = DigSoil.palette.indices.filter { it !in near }.dicePick() ?: 0
                layerSerial += 1
                layers = layers.toMutableList().also { it.add(k, Layer(layerSerial, listOf(f), soil)) }
                lastPlaced = layerSerial
            }
            is DigSlot.layer -> {
                val i = s.i
                layers = layers.toMutableList().also { it[i] = it[i].copy(finds = it[i].finds + f) }
                lastPlaced = layers[i].id
            }
        }
        trowelTick += 1
    }

    fun drop(s: DigSlot) {
        if (phase != Phase.playing || stage != Stage.waiting) return
        val f = current ?: return
        val right = rightSlot ?: return
        val before = layers
        val wasPit = pitBeside != null
        current = null
        pitBeside = null
        if (s == right) {
            insert(f, right)
            stage = Stage.placed
            good = true
            hit()
            Sfx.play(SfxKind.thud)
            line = if (f.fossil) "A fossil — deepest of all!" else if (wasPit) "The pit was dug down from the top!"
            else listOf("Yes!", "Right!", "Spot on!", "Good digging!").dicePick()!!
            sub = if (f.fossil) "Millions of years before people." else if (wasPit) "So it's newer than every layer it cuts."
            else if (datesShown) f.dates else ""
            later(1.2) { it.nextFind() }
        } else {
            insert(f, right)
            stage = Stage.missed
            good = false
            missedLayer = lastPlaced
            val (l, sb) = explain(f, right, s, before, wasPit)
            line = l; sub = sb
            val last = miss(reason = "Out of hearts!", delay = 3.2)
            LibraryVoice.say(line)
            if (!last) later(3.4) { it.nextFind() }
        }
    }

    private fun explain(f: DigFind, right: DigSlot, chosen: DigSlot, before: List<Layer>, wasPit: Boolean): Pair<String, String> {
        if (f.fossil) return "A fossil — far older than people!" to f.dates
        when (right) {
            is DigSlot.layer -> return "Same time as ${before[right.i].finds[0].the}!" to "Their dates overlap — one layer."
            is DigSlot.gap -> {
                val k = right.k
                val pos = when (chosen) { is DigSlot.gap -> chosen.k.toDouble(); is DigSlot.layer -> chosen.i + 0.5 }
                val other: DigFind
                val text: String
                if (pos > k) {
                    other = before[k].finds[0]
                    text = "Older than ${other.the} — deeper!"
                } else {
                    other = before[k - 1].finds[0]
                    text = "Newer than ${other.the} — higher!"
                }
                if (wasPit) return text to "The pit was dug down from the top — so it's newer than every layer it cuts."
                val crosses = (f.hi < 0 && other.lo > 0) || (other.hi < 0 && f.lo > 0)
                if (crosses && max(f.hi, other.hi) < 1_000 && min(f.lo, other.lo) > -1_000) {
                    return text to "BC comes before AD — and there's no year 0."
                }
                if (f.hi < 0 && other.hi < 0 && max(f.lo, other.lo) > -5_000) return text to "BC years count down: bigger is older."
                // Each date range stays whole on its line ("38,000–33,000 BC" never splits at the dash).
                fun whole(d: String) = d.replace("–", "–\u2060").replace(" ", "\u00A0")
                return text to "${whole(f.dates)}  ·  ${whole(other.dates)}"
            }
        }
    }

    private fun reveal() {
        stage = Stage.reveal
        current = null
        missedLayer = null
        line = "Brush off the dates!"
        sub = "Oldest at the bottom."
        good = true
        for (k in 0 until layers.size) {
            later(0.35 + 0.42 * k) { m -> m.revealed = k + 1; Sfx.play(SfxKind.tick) }
        }
        val end = 0.35 + 0.42 * layers.size
        later(end) { m ->
            m.line = "Your section is done!"; m.sub = "Oldest at the bottom, newest on top."
            Sfx.play(SfxKind.sparkle)
        }
        later(end + 1.8) { it.newSection() }
    }

    /** The find that has been named aloud (the autoplayer waits for it, like a listening child). */
    private var namedFor = -1
    override val botReady: Boolean get() = stage != Stage.waiting || namedFor == roundNo
    override fun botAct(correct: Boolean) {
        if (stage != Stage.waiting) return
        val right = rightSlot ?: return
        drop(if (correct) right else (openSlots.filter { it != right }.botPick() ?: right))
    }
}

// MARK: View

@Composable
fun TheDigView(onClose: () -> Unit) {
    val model = remember { DigModel() }
    ArcadeShell(model, GameID.dig.spec!!, accent = Lu.tangerine,
        onClose = { LibraryVoice.stop(); onClose() },
        backdrop = { DigBackdrop() }) {
        DigPlay(model)
    }
    DisposableEffect(Unit) { onDispose { LibraryVoice.stop() } }
}

@Composable
private fun DigBackdrop() {
    PtCanvas(Modifier.fillMaxSize()) { sz ->
        val w = sz.width
        val h = sz.height
        drawRect(Brush.verticalGradient(listOf(colorHex(0x6fb3e0), colorHex(0xd9ecf0)), 0f, 330f), Offset.Zero, Size(w, 330f))
        drawRect(Brush.verticalGradient(listOf(colorHex(0x5a4030), colorHex(0x2e2018)), 330f, h), Offset(0f, 330f), Size(w, max(0f, h - 330)))
        // Distant hills and a ruined temple on the skyline.
        drawPath(digHills(Rect(0f, 172f, w, 252f)), colorHex(0x9cbf8a))
        translate(w * 0.78f - 60, 206f - 32) { drawPath(digRuin(120f, 64f), colorHex(0xe9dcc0).opacity(0.85f)) }
        val sun = Offset(w * 0.86f, 92f)
        drawCircle(Brush.radialGradient(0f to colorHex(0xffd75a).opacity(0.85f), 23f / 41f to colorHex(0xffd75a).opacity(0.5f),
            1f to colorHex(0xffd75a).opacity(0f), center = sun, radius = 41f), 41f, sun)
        drawCircle(colorHex(0xfff3b0), 23f, sun)
    }
}

private fun digHills(r: Rect): Path = Path().apply {
    moveTo(r.left, r.bottom)
    lineTo(r.left, r.top + r.height * 0.55f)
    quadraticTo(r.width * 0.2f, r.top - 6, r.width * 0.45f, r.top + r.height * 0.4f)
    quadraticTo(r.width * 0.75f, r.top + r.height * 0.75f, r.right, r.top + r.height * 0.3f)
    lineTo(r.right, r.bottom)
    close()
}

/** A broken temple front: steps, four columns (one snapped), a fallen pediment corner. */
private fun digRuin(w: Float, h: Float): Path = Path().apply {
    addRect(Rect(0f, h * 0.86f, w, h))
    addRect(Rect(w * 0.06f, h * 0.78f, w * 0.94f, h * 0.86f))
    listOf(0.2f, 0.2f, 0.52f, 0.2f).forEachIndexed { k, top ->
        val x = w * (0.12f + 0.22f * k)
        addRect(Rect(x, h * top, x + w * 0.09f, h * 0.78f))
    }
    addRect(Rect(w * 0.06f, h * 0.12f, w * 0.66f, h * 0.2f))
    moveTo(w * 0.06f, h * 0.12f)
    lineTo(w * 0.36f, 0f)
    lineTo(w * 0.62f, h * 0.1f)
    lineTo(w * 0.62f, h * 0.12f)
    close()
}

private class DigLayout {
    val layers = ArrayList<Rect>()
    val gaps = ArrayList<Rect>()       // gaps[0] = the bottom
    var floorY = 0f
}

private fun digLayout(n: Int, open: Boolean, w: Float, h: Float): DigLayout {
    val L = DigLayout()
    val floor = 40f
    val top = 26f
    val H = h - floor - top
    L.floorY = h - floor
    if (n <= 0) return L
    val maxLayer = 150f
    var slot = if (open) max(42f, min(64f, H * 0.42f / (n + 1))) else 0f
    var lh = min(maxLayer, (H - slot * (n + 1)) / n)
    if (open && lh >= maxLayer) slot = min(150f, (H - lh * n) / (n + 1))
    lh = min(maxLayer, (H - slot * (n + 1)) / n)
    var y = L.floorY
    L.gaps.add(Rect(0f, y - slot, w, y)); y -= slot
    repeat(n) {
        L.layers.add(Rect(0f, y - lh, w, y)); y -= lh
        L.gaps.add(Rect(0f, y - slot, w, y)); y -= slot
    }
    return L
}

@Composable
private fun DigPlay(model: DigModel) {
    var drag by remember { mutableStateOf(Offset.Zero) }
    var dragPoint by remember { mutableStateOf<Offset?>(null) }
    var trenchOrigin by remember { mutableStateOf(Offset.Zero) }
    var trenchSize by remember { mutableStateOf(Size.Zero) }
    var shakes by remember { mutableIntStateOf(0) }
    var trowelOn by remember { mutableStateOf(false) }
    var pat by remember { mutableStateOf(false) }
    val column = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val dens = LocalDensity.current.density

    LaunchedEffect(model.roundNo) { drag = Offset.Zero; dragPoint = null }
    LaunchedEffect(Unit) { snapshotFlow { model.lastMiss }.drop(1).collect { shakes += 1 } }
    LaunchedEffect(model.trowelTick) {
        if (model.trowelTick == 0) return@LaunchedEffect
        trowelOn = true
        pat = !pat
        delay(1000)
        trowelOn = false
    }

    val slotsOpen = model.stage == DigModel.Stage.waiting
    fun slotAt(p: Offset, L: DigLayout): DigSlot? {
        if (L.gaps.isEmpty() || p.y <= -40 || p.y >= trenchSize.height + 10) return null
        if (model.tiesOn) {
            for ((i, r) in L.layers.withIndex()) {
                val inset = r.height * 0.22f
                if (p.y > r.top + inset && p.y < r.bottom - inset) return DigSlot.layer(i)
            }
        }
        val k = L.gaps.indices.minByOrNull { abs(L.gaps[it].center.y - p.y) } ?: 0
        return DigSlot.gap(k)
    }
    val hover: DigSlot? = dragPoint?.let { p ->
        slotAt(Offset(p.x - trenchOrigin.x, p.y - trenchOrigin.y), digLayout(model.layers.size, slotsOpen, trenchSize.width, trenchSize.height))
    }

    Column(Modifier.fillMaxSize().onGloballyPositioned { column[0] = it }) {
        HUDSpace(56f)
        DigSurface(model, Modifier.zIndex(2f), lifted = dragPoint != null, drag = drag,
            onDrag = { t, loc ->
                if (model.stage == DigModel.Stage.waiting && model.phase == ArcadeModel.Phase.playing) {
                    if (dragPoint == null) { Haptics.light(); Sfx.play(SfxKind.tick) }
                    drag = t; dragPoint = loc
                }
            },
            onEnd = { loc ->
                // (read live: this lambda is held by the find's once-installed drag)
                val s = slotAt(Offset(loc.x - trenchOrigin.x, loc.y - trenchOrigin.y),
                    digLayout(model.layers.size, model.stage == DigModel.Stage.waiting, trenchSize.width, trenchSize.height))
                dragPoint = null
                drag = Offset.Zero
                if (s != null && loc.y > trenchOrigin.y - 30) model.drop(s)
            },
            column = column)
        Box(
            Modifier
                .zIndex(1f)
                .fillMaxWidth()
                .weight(1f)
                // Sideways tablet: undug ground runs on past the column.
                .drawBehind {
                    drawRect(Brush.verticalGradient(listOf(colorHex(0x6a4a34), colorHex(0x3e2a1e))))
                }
                .onGloballyPositioned {
                    val d = it.size
                    val p = it.positionInParent()
                    trenchOrigin = Offset(p.x / dens, p.y / dens)
                    trenchSize = Size(d.width / dens, d.height / dens)
                },
        ) {
            DigTrench(model, hover, shakes, trowelOn, pat)
        }
    }
}

// MARK: Surface: the archaeologist, her sieve, and what she says

@Composable
private fun DigSurface(
    model: DigModel, modifier: Modifier, lifted: Boolean, drag: Offset,
    onDrag: (Offset, Offset) -> Unit, onEnd: (Offset) -> Unit, column: Array<LayoutCoordinates?>,
) {
    val mood = when (model.stage) {
        DigModel.Stage.placed, DigModel.Stage.reveal -> ForumMood.cheer
        DigModel.Stage.missed -> ForumMood.oops
        DigModel.Stage.waiting -> if (lifted) ForumMood.think else ForumMood.talk
        DigModel.Stage.settling -> ForumMood.happy
    }
    Box(modifier.fillMaxWidth().height(190.dp), contentAlignment = Alignment.BottomCenter) {
        // The meadow beside the trench, where the archaeologist stands.
        PtCanvas(Modifier.fillMaxWidth().height(64.dp).ludusBleed()) { sz ->
            drawRect(Brush.verticalGradient(listOf(colorHex(0x9ccf6a), colorHex(0x5f9a3a)), 0f, sz.height), Offset.Zero, sz)
            drawPath(digTufts(Rect(0f, -6f, sz.width, 6f)), colorHex(0x4f8a2e))
        }
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            ForumPerson(Modifier.offset(y = 6.dp), mood = mood, hat = ForumHat.sunHat, tunic = 0x6b8f9e, skin = 0xc98d62, size = 108f, lookX = 0.6f)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DigCaption(model)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    DigSieve(model, lifted, drag, onDrag, onEnd, column)
                    val f = model.current
                    if (f != null && model.datesShown) DigDateTag(f.dates, big = true)
                    Spacer(Modifier.weight(1f))
                }
            }
            Spacer(Modifier.width(0.dp))   // iOS's Spacer(minLength: 0): one more 6-pt gap
        }
    }
}

private fun digTufts(r: Rect): Path = Path().apply {
    var x = r.left
    var k = 0
    while (x < r.right) {
        val h = r.height * (0.5f + ((k * 7) % 5) / 8f)
        moveTo(x, r.bottom)
        lineTo(x + 3, r.bottom - h)
        lineTo(x + 6, r.bottom)
        x += 9; k += 1
    }
}

@Composable
private fun DigCaption(model: DigModel) {
    Box(Modifier.fillMaxWidth().heightIn(min = 58.dp), contentAlignment = Alignment.Center) {
        ForumBubble(Modifier.fillMaxWidth(), fill = 0xfdf6e3, tailX = 0.08f) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                // A miss is said by shape too (✗), not only the red line.
                if (!model.good) AnswerMark(AnswerVerdict.wrong, 24.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    LuText(model.line, luFont(17f, Heavy), colorHex(if (model.good) Lu.inkDark else 0x9a3a1a), maxLines = 2, minimumScaleFactor = 0.7f)
                    if (model.sub.isNotEmpty()) LuText(model.sub, luFont(13f, FontWeight.Bold), colorHex(0x6a5a48), maxLines = 2, minimumScaleFactor = 0.7f)
                }
                Spacer(Modifier.width(0.dp))   // iOS's Spacer(minLength: 0): one more spaced gap
                LibrarySpeakerButton(size = 34f) {
                    LibraryVoice.say(model.current?.let { "${it.name}. Deeper is older." } ?: model.line)
                }
            }
        }
    }
}

/** The wooden sieve with the find: drag it down into the section (or tap a gap). */
@Composable
private fun DigSieve(
    model: DigModel, lifted: Boolean, drag: Offset,
    onDrag: (Offset, Offset) -> Unit, onEnd: (Offset) -> Unit, column: Array<LayoutCoordinates?>,
) {
    Box(Modifier.size(84.dp).zIndex(3f), contentAlignment = Alignment.Center) {
        PtCanvas(Modifier.size(84.dp)) {
            drawCircle(colorHex(0x9a6a3a), 42f, Offset(42f, 42f))
            drawCircle(colorHex(0x6a4224), 42f, Offset(42f, 42f), style = Stroke(5f))
            clipPath(Path().apply { addOval(Rect(7f, 7f, 77f, 77f)) }) {
                drawPath(digMesh(Rect(7f, 7f, 77f, 77f)), colorHex(0x6a4a2a).opacity(0.5f), style = Stroke(1f))
            }
        }
        val f = model.current
        if (f != null) key(f.id) {
            val enter = remember { Animatable(0f) }
            LaunchedEffect(Unit) { enter.animateTo(1f, swiftSpring()) }
            val dx by animateFloatAsState(drag.x, if (lifted) swiftSpring(0.15, 0.86) else swiftSpring(0.45, 0.75), label = "dx")
            val dy by animateFloatAsState(drag.y, if (lifted) swiftSpring(0.15, 0.86) else swiftSpring(0.45, 0.75), label = "dy")
            val lift by animateFloatAsState(if (lifted) 1f else 0f, swiftSpring(0.3, 0.8), label = "lift")
            val me = remember { arrayOfNulls<LayoutCoordinates>(1) }
            val density = LocalDensity.current.density
            Box(
                Modifier
                    .onGloballyPositioned { me[0] = it }
                    .semantics { contentDescription = "The find: ${f.name}. Tap a gap in the trench to put it there." }
                    .testTag("dig.find")
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var started = false
                            fun loc(p: Offset): Offset {
                                val c = column[0]
                                val m = me[0]
                                val q = if (c != null && m != null) c.localPositionOf(m, p) else p
                                return Offset(q.x / density, q.y / density)
                            }
                            var last = down.position
                            while (true) {
                                val e = awaitPointerEvent()
                                val c = e.changes.firstOrNull { it.id == down.id } ?: break
                                last = c.position
                                val t = (c.position - down.position) / density
                                if (!started && t.getDistance() >= 2f) started = true
                                if (started && c.pressed) { onDrag(t, loc(c.position)); c.consume() }
                                if (!c.pressed) break
                            }
                            if (started) onEnd(loc(last))
                        }
                    }
                    .graphicsLayer {
                        val s = (0.3f + 0.7f * enter.value) * (1f + 0.2f * lift)
                        translationX = dx * density; translationY = dy * density
                        scaleX = s; scaleY = s
                        alpha = enter.value.coerceIn(0f, 1f)
                    },
            ) {
                // A soft shadow under the find (radius 3 → 8 as it lifts).
                PtCanvas(Modifier.size(60.dp).align(Alignment.Center)) { sz ->
                    drawOval(Brush.radialGradient(listOf(Color.Black.opacity(0.28f), Color.Transparent),
                        center = Offset(sz.width / 2, sz.height / 2 + 2 + 4 * lift), radius = 26f + 6 * lift),
                        Offset(4f, 8f + 4 * lift), Size(sz.width - 8, sz.height - 8))
                }
                DigGlyph(f.emoji, 50f, Modifier.align(Alignment.Center))
            }
        }
    }
}

@Composable
private fun DigDateTag(s: String, big: Boolean = false) {
    Box(
        Modifier
            .dropShadow(CircleShape, Color.Black.opacity(0.3f), 2.dp, 0.dp, 1.dp)
            .drawBehind {
                val r = CornerRadius(size.height / 2)
                drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xffe08a), colorHex(0xe0a93a))), cornerRadius = r)
                drawRoundRect(colorHex(0x7a5418), cornerRadius = r, style = Stroke(1 * density))
            }
            .padding(horizontal = (if (big) 12 else 7).dp, vertical = (if (big) 6 else 3).dp),
    ) {
        LuText(s, luFont(if (big) 17f else 14f, Heavy), colorHex(0x2a1a0c), maxLines = 1, minimumScaleFactor = 0.5f)   // "190–66 million years ago" fits whole
    }
}

// MARK: The trench

@Composable
private fun DigTrench(model: DigModel, hover: DigSlot?, shakes: Int, trowelOn: Boolean, pat: Boolean) {
    val slotsOpen = model.stage == DigModel.Stage.waiting
    BoxWithConstraints(Modifier.fillMaxSize().forumShake(shakes, 5f)) {
        val w = maxWidth.value
        val h = maxHeight.value
        val L = digLayout(model.layers.size, slotsOpen, w, h)
        DigTrenchBack(L.floorY)
        // The layers, bottom → top.
        model.layers.forEachIndexed { i, layer ->
            if (i < L.layers.size) key(layer.id) {
                val r = L.layers[i]
                val top by animateFloatAsState(r.top, swiftSpring(0.5, 0.82), label = "top")
                val hh by animateFloatAsState(r.height, swiftSpring(0.5, 0.82), label = "h")
                val enter = remember { Animatable(0f) }
                LaunchedEffect(Unit) { enter.animateTo(1f, swiftSpring(0.5, 0.82)) }
                val missed = model.missedLayer == layer.id
                DigLayerView(model, i, layer, w, hh, hover == DigSlot.layer(i),
                    Modifier
                        .zIndex(if (missed) 2f else 0f)
                        .offset { IntOffset(0, (top * density).roundToInt()) }
                        .graphicsLayer {
                            translationY = -(1 - enter.value) * (r.bottom) * density
                            alpha = enter.value.coerceIn(0f, 1f)
                        })
            }
        }
        // Open gaps between layers.
        if (slotsOpen) {
            val fade = remember { Animatable(0f) }
            LaunchedEffect(Unit) { fade.animateTo(1f, swiftSpring(0.45, 0.85)) }
            L.gaps.forEachIndexed { k, r ->
                DigGapView(model, k, r, hover == DigSlot.gap(k), L.gaps.size,
                    Modifier
                        .position(r.center.x - 6, r.center.y)
                        .size((r.width - 56).dp, max(0f, r.height - 8).dp)
                        .graphicsLayer { alpha = fade.value }
                        .semantics {
                            contentDescription = if (k == 0) "Put it here, at the bottom" else if (k == L.gaps.size - 1) "Put it here, on top"
                            else "Put it here, gap ${k + 1} from the bottom"
                        }
                        .testTag("dig.gap.$k")
                        .tap { model.drop(DigSlot.gap(k)) })
            }
        }
        val j = model.pitBeside
        if (j != null && j < L.layers.size) {
            val ph = L.layers[j].center.y + 4
            PtCanvas(Modifier.position(w * 0.74f, ph / 2).size(74.dp, ph.dp)) { sz ->
                val p = digPit(Rect(0f, 0f, sz.width, sz.height))
                drawPath(p, colorHex(0x2c1e14).opacity(0.85f))
                drawPath(p, colorHex(0xe8c890).opacity(0.7f), style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))))
            }
        }
        // "Same time?" tags sit above the pit so it never hides them.
        if (model.tiesOn && model.stage == DigModel.Stage.waiting) {
            L.layers.forEachIndexed { i, r ->
                DigSameTimeTag(hover == DigSlot.layer(i), Modifier.position(r.right - 74, r.center.y + 2)
                    .semantics { contentDescription = "Same time as layer ${i + 1}" }
                    .testTag("dig.same.$i")
                    .tap { model.drop(DigSlot.layer(i)) })
            }
        }
        DigSideMarks(L.floorY, w, Modifier.zIndex(3f))
        DigTrowelPat(model, L, trowelOn, pat, Modifier.zIndex(4f))
        DigBrushAt(model, L, Modifier.zIndex(4f))
    }
}

/** A soil band with a gently wavy top edge (`DigWavy`), in a w × h box. */
private fun digWavy(seed: Int, w: Float, h: Float): Path = Path().apply {
    val amp = 4f
    moveTo(0f, amp)
    val steps = 8
    for (k in 1..steps) {
        val x = w * k / steps
        val y = amp + amp * sin((k + seed * 3) * 1.3).toFloat()
        val cx = x - w / steps / 2
        quadraticTo(cx, amp - amp * cos((k + seed) * 1.7).toFloat(), x, y)
    }
    lineTo(w, h + 1)
    lineTo(0f, h + 1)
    close()
}

private class WavyShape(val seed: Int) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val k = density.density
        val p = digWavy(seed, size.width / k, size.height / k)
        p.transform(androidx.compose.ui.graphics.Matrix().apply { scale(k, k) })
        return Outline.Generic(p)
    }
}

@Composable
private fun DigLayerView(model: DigModel, i: Int, layer: DigModel.Layer, w: Float, h: Float, hover: Boolean, modifier: Modifier) {
    val showDates = model.datesShown || model.stage == DigModel.Stage.missed || i < model.revealed
    val missed = model.missedLayer == layer.id
    val tint = DigSoil.palette[layer.soil % DigSoil.palette.size]
    val emojiSize = min(40f, max(24f, h * 0.42f))
    val lead = (20 + (layer.id * 37) % 46).toFloat()
    val shape = remember(layer.id) { WavyShape(layer.id) }
    Box(
        modifier
            .size(w.dp, h.dp)
            .then(if (missed) Modifier.dropShadow(shape, colorHex(0xff7a50).opacity(0.8f), 10.dp) else Modifier)
            .answerMark(if (missed) AnswerVerdict.wrong else null, 26.dp, Alignment.CenterStart, (-6).dp)
            .semantics {
                contentDescription = "Layer ${i + 1} from the bottom: " + layer.finds.joinToString(", ") { it.name } + (if (missed) ". Wrong place" else "")
            }
            .then(if (model.tiesOn) Modifier.tap { model.drop(DigSlot.layer(i)) } else Modifier),
        contentAlignment = Alignment.CenterStart,
    ) {
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            val p = digWavy(layer.id, sz.width, sz.height)
            drawPath(p, Brush.verticalGradient(listOf(luShade(tint, 10), luShade(tint, -26)), 0f, sz.height))
            drawDigGrain(layer.id, sz)
        }
        Row(Modifier.padding(start = (if (layer.finds.size > 1) 10f else lead).dp, top = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            for (f in layer.finds) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(contentAlignment = Alignment.Center) {
                        PtCanvas(Modifier.size((emojiSize * 1.35f).dp, (emojiSize * 0.9f).dp)) { sz -> drawOval(Color.Black.opacity(0.22f), Offset.Zero, sz) }
                        DigGlyph(f.emoji, emojiSize, Modifier.graphicsLayer { rotationZ = ((f.id * 29) % 40 - 20).toFloat() })
                    }
                    Column(Modifier.widthIn(max = (if (layer.finds.size > 1) 104 else 150).dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val d = LocalDensity.current.density
                        LuText(f.name, luFont(if (layer.finds.size > 1) 13f else 16f, Heavy).shadow(Color.Black.opacity(0.6f), 1.5f, density = d),
                            // One find: one line, shrunk to fit beside "same time?" (two lines pushed its date chip off).
                            colorHex(Lu.ink), maxLines = if (layer.finds.size > 1) 2 else 1, minimumScaleFactor = if (layer.finds.size > 1) 0.7f else 0.45f)
                        if (showDates) DigDateTag(f.dates)
                    }
                }
            }
        }
        // The outline (and the hover brightening) over everything.
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            val p = digWavy(layer.id, sz.width, sz.height)
            if (hover) drawPath(p, Color.White.opacity(0.08f))
            drawPath(p, colorHex(if (missed) 0xff7a50 else if (hover) Lu.gold else 0x2a1a10).opacity(if (missed || hover) 1f else 0.55f),
                style = Stroke(if (missed || hover) 4f else 1.2f))
        }
    }
}

@Composable
private fun DigSameTimeTag(hover: Boolean, modifier: Modifier) {
    Box(
        modifier
            .drawBehind {
                val r = CornerRadius(size.height / 2)
                drawRoundRect(if (hover) colorHex(Lu.gold) else colorHex(0x2a1a10).opacity(0.75f), cornerRadius = r)
                drawRoundRect(colorHex(Lu.ink).opacity(0.5f), cornerRadius = r,
                    style = Stroke(1 * density, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3 * density, 3 * density))))
            }
            .padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
        LuText("same time?", luFont(13f, Heavy), colorHex(if (hover) 0x2a1a0c else Lu.ink).opacity(0.9f))
    }
}

@Composable
private fun DigGapView(model: DigModel, k: Int, r: Rect, hover: Boolean, count: Int, modifier: Modifier) {
    val hint: String? = if (model.d < 3.5) (if (k == count - 1) "newer ↑" else if (k == 0) "older ↓" else null) else null
    val ink = colorHex(if (hover) 0x2a1a0c else Lu.ink).opacity(0.9f)
    Box(
        modifier.drawBehind {
            val k2 = density
            val cr = CornerRadius(12 * k2)
            drawRoundRect(if (hover) colorHex(Lu.gold).opacity(0.45f) else Color.White.opacity(0.12f), cornerRadius = cr)
            val lw = (if (hover) 3 else 2) * k2
            drawRoundRect(colorHex(if (hover) Lu.gold else Lu.ink).opacity(if (hover) 1f else 0.7f), cornerRadius = cr,
                style = Stroke(lw, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8 * k2, 6 * k2))))
        },
        contentAlignment = Alignment.Center,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Symbol("plus.circle.fill", min(26f, r.height * 0.45f), ink, weight = FontWeight.Bold)
            if (hint != null) LuText(hint, luFont(15f, Heavy), ink)
        }
    }
}

@Composable
private fun DigTrowelPat(model: DigModel, L: DigLayout, trowelOn: Boolean, pat: Boolean, modifier: Modifier) {
    val id = model.lastPlaced
    val i = model.layers.indexOfFirst { it.id == id }
    val puff = remember { Animatable(if (pat) 1f else 0f) }
    val angle = remember { Animatable(if (pat) -24f else 8f) }
    val on by animateFloatAsState(if (trowelOn) 1f else 0f, easeInOut(0.35), label = "trowel")
    LaunchedEffect(pat) {
        launch { puff.animateTo(if (pat) 1f else 0f, easeOut(0.7)) }
        // `.easeInOut(0.15).repeatCount(5, autoreverses: true)` toward the new angle.
        val to = if (pat) -24f else 8f
        val from = angle.value
        repeat(5) { k -> angle.animateTo(if (k % 2 == 0) to else from, easeInOut(0.15)) }
    }
    if (id == null || i < 0 || i >= L.layers.size || on <= 0f) return
    val r = L.layers[i]
    Box(modifier.position(r.width * 0.62f, r.top + 6).graphicsLayer { alpha = on }) {
        PtCanvas(Modifier.size(1.dp)) {
            val p = puff.value
            for (k in 0 until 5) {
                val s = 0.5f + (2.2f - 0.5f) * p
                drawCircle(colorHex(0xe8d4a8).opacity(0.6f * (1 - p)), 5f * s, Offset(0.5f + (k - 2) * 14f, 0.5f + 6f + (-18f - 6f) * p))
            }
        }
        // The trowel: 72×34, offset (30, −12), turned about its trailing edge.
        PtCanvas(Modifier.offset((30 - 36).dp, (-12 - 17).dp).size(72.dp, 34.dp).graphicsLayer {
            rotationZ = angle.value
            transformOrigin = TransformOrigin(1f, 0.5f)
        }) { sz -> drawDigTrowel(sz.width, sz.height) }
    }
}

@Composable
private fun DigBrushAt(model: DigModel, L: DigLayout, modifier: Modifier) {
    if (!(model.stage == DigModel.Stage.reveal && model.revealed > 0 && model.revealed <= L.layers.size)) return
    val r = L.layers[model.revealed - 1]
    val x by animateFloatAsState(r.width - (if (model.revealed % 2 == 0) 64 else 52), easeInOut(0.38), label = "bx")
    val y by animateFloatAsState(r.center.y + 10, easeInOut(0.38), label = "by")
    PtCanvas(modifier.position(x, y).size(58.dp, 30.dp).graphicsLayer { rotationZ = -18f }) { sz -> drawDigBrush(sz.width, sz.height) }
}

// MARK: Drawing kit

/** The trench itself: loose topsoil above the section, bedrock below, cut walls at the sides. */
@Composable
private fun DigTrenchBack(floorY: Float) {
    PtCanvas(Modifier.fillMaxSize()) { sz ->
        val w = sz.width
        val h = sz.height
        drawRect(Brush.verticalGradient(listOf(colorHex(0x4a3426), colorHex(0x3a291e)), 0f, h), Offset.Zero, sz)
        drawDigGrain(99, sz, alpha = 0.7f)
        // Bedrock under the floor.
        val bh = max(0f, h - floorY)
        drawRect(Brush.verticalGradient(listOf(colorHex(0x6d6a66), colorHex(0x4a4845)), floorY, floorY + bh), Offset(0f, floorY), Size(w, bh))
        val cracks = Path().apply {
            for (k in 0 until 7) {
                val x = w * k / 7 + 20
                moveTo(x, floorY); lineTo(x + 8, floorY + bh / 2); lineTo(x - 4, floorY + bh)
            }
        }
        drawPath(cracks, Color.Black.opacity(0.35f), style = Stroke(1.2f))
        // Grass lip with roots poking into the trench.
        drawRect(Brush.verticalGradient(listOf(colorHex(0x86c255), colorHex(0x4f8a32)), 0f, 14f), Offset.Zero, Size(w, 14f))
        val roots = Path().apply {
            for (k in 0 until 9) {
                val x = w * (k + 0.4f) / 9
                moveTo(x, 12f)
                quadraticTo(x + 6, 12 + 40 * 0.3f, x + (k % 3 - 1) * 8, 12 + 40 * (0.4f + (k % 4) * 0.15f))
            }
        }
        drawPath(roots, colorHex(0xd8c08a).opacity(0.55f), style = Stroke(1.4f))
        // The surveyor's string line with its pegs.
        drawRect(colorHex(0xfdf6e3).opacity(0.8f), Offset(0f, 20f), Size(w, 1.5f))
        for (x in listOf(0.03f, 0.97f)) drawRoundRect(colorHex(0xb07a40), Offset(w * x - 3, 9f), Size(6f, 18f), CornerRadius(2f))
        // Cut walls.
        drawRect(Brush.horizontalGradient(listOf(Color.Black.opacity(0.45f), Color.Transparent), 0f, 18f), Offset.Zero, Size(18f, h))
        drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black.opacity(0.45f)), w - 18, w), Offset(w - 18, 0f), Size(18f, h))
    }
}

/** The ranging pole (red and white, every band the same height) and the up arrow. */
@Composable
private fun DigSideMarks(height: Float, w: Float, modifier: Modifier) {
    val top = 26f
    val h = max(0f, height - top)
    val bands = max(1, (h / 40).toInt())
    Box(modifier.fillMaxSize()) {
        PtCanvas(Modifier.position(w - 16, top + h / 2).size(10.dp, h.dp)
            .dropShadow(androidx.compose.ui.graphics.RectangleShape, Color.Black.opacity(0.4f), 2.dp, (-1).dp, 0.dp)) { sz ->
            val bh = sz.height / bands
            for (k in 0 until bands) drawRect(colorHex(if (k % 2 == 0) 0xd9412f else 0xf4efe4), Offset(0f, k * bh), Size(sz.width, bh))
            drawRect(Color.Black.opacity(0.4f), Offset.Zero, sz, style = Stroke(1f))
        }
        Symbol("arrow.up", 11f, colorHex(Lu.ink).opacity(0.8f), Modifier.position(w - 16, top - 6), weight = FontWeight.Black)
    }
}

private fun digMesh(r: Rect): Path = Path().apply {
    var x = r.left
    while (x <= r.right + 1e-3f) { moveTo(x, r.top); lineTo(x, r.bottom); x += 7 }
    var y = r.top
    while (y <= r.bottom + 1e-3f) { moveTo(r.left, y); lineTo(r.right, y); y += 7 }
}

/** A pit dug down from the surface: wide at the top, rounded at the bottom. */
private fun digPit(r: Rect): Path = Path().apply {
    moveTo(r.left, r.top)
    lineTo(r.right, r.top)
    lineTo(r.right - r.width * 0.18f, r.bottom - 14)
    quadraticTo(r.center.x, r.bottom + 8, r.left + r.width * 0.18f, r.bottom - 14)
    close()
}

/** Stones, specks and faint bedding lines — a different mix for every layer (`DigGrain`). */
private fun DrawScope.drawDigGrain(seed: Int, size: Size, alpha: Float = 1f) {
    val rng = DigRNG((seed.toLong() * 2654435761L + 17L).toULong())
    val stones = 6 + (rng.next() % 10UL).toInt()
    repeat(stones) {
        val w = (4UL + rng.next() % 9UL).toFloat()
        val h = w * (0.55f + (rng.next() % 30UL).toFloat() / 100f)
        val x = (rng.next() % 1000UL).toFloat() / 1000f * size.width
        val y = (rng.next() % 1000UL).toFloat() / 1000f * size.height * 0.85f + size.height * 0.1f
        val g = (rng.next() % 40UL).toFloat() / 100f + 0.35f
        drawOval(Color(g, g, g).opacity(0.55f * alpha), Offset(x, y), Size(w, h))
        drawOval(Color.Black.opacity(0.25f * alpha), Offset(x, y), Size(w, h), style = Stroke(0.7f))
    }
    repeat(60) {
        val x = (rng.next() % 1000UL).toFloat() / 1000f * size.width
        val y = (rng.next() % 1000UL).toFloat() / 1000f * size.height
        val c = if (rng.next() % 2UL == 0UL) Color.Black.opacity(0.25f * alpha) else Color.White.opacity(0.18f * alpha)
        drawOval(c, Offset(x, y), Size(1.8f, 1.8f))
    }
    for (k in 1..2) {
        val y = size.height * k / 3 + (rng.next() % 8UL).toFloat()
        val p = Path().apply {
            moveTo(0f, y)
            cubicTo(size.width * 0.3f, y - 4, size.width * 0.7f, y + 6, size.width, y + 3)
        }
        drawPath(p, Color.White.opacity(0.07f * alpha), style = Stroke(2f))
    }
}

/** An archaeologist's pointing trowel: a steel diamond blade on a wooden handle. */
private fun DrawScope.drawDigTrowel(w: Float, h: Float) {
    val blade = Path().apply {
        moveTo(0f, h * 0.5f); lineTo(w * 0.5f, h * 0.12f); lineTo(w * 0.6f, h * 0.5f); lineTo(w * 0.5f, h * 0.88f); close()
    }
    translate(0f, 2f) {
        drawPath(blade, Color.Black.opacity(0.2f))
        drawRoundRect(Color.Black.opacity(0.2f), Offset(w * 0.68f, h * 0.35f), Size(w * 0.32f, h * 0.3f), CornerRadius(h * 0.15f))
    }
    drawPath(blade, Brush.verticalGradient(listOf(colorHex(0xe6ecef), colorHex(0x8b969c)), h * 0.12f, h * 0.88f))
    drawLine(Color.Black.opacity(0.25f), Offset(0f, h * 0.5f), Offset(w * 0.6f, h * 0.5f), 1f)
    drawRect(colorHex(0x6a6a6a), Offset(w * 0.65f - w * 0.05f, h * 0.5f - h * 0.06f), Size(w * 0.1f, h * 0.12f))
    drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xb07a40), colorHex(0x6a4222)), h * 0.35f, h * 0.65f),
        Offset(w * 0.84f - w * 0.16f, h * 0.35f), Size(w * 0.32f, h * 0.3f), CornerRadius(h * 0.15f))
}

/** A soft brush for the reveal. */
private fun DrawScope.drawDigBrush(w: Float, h: Float) {
    translate(0f, 2f) {
        drawRoundRect(Color.Black.opacity(0.2f), Offset(w * 0.72f - w * 0.275f, h * 0.36f), Size(w * 0.55f, h * 0.28f), CornerRadius(h * 0.14f))
    }
    drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xc98a4a), colorHex(0x7a4a22)), h * 0.36f, h * 0.64f),
        Offset(w * 0.72f - w * 0.275f, h * 0.36f), Size(w * 0.55f, h * 0.28f), CornerRadius(h * 0.14f))
    drawRoundRect(colorHex(0xb8b8b8), Offset(w * 0.42f - w * 0.04f, h * 0.25f), Size(w * 0.08f, h * 0.5f), CornerRadius(2f))
    for (k in 0 until 7) {
        val y = h * (0.2f + 0.1f * k)
        drawRoundRect(colorHex(0xf2e2b8), Offset(w * 0.2f - w * 0.18f, y - 1.3f), Size(w * 0.36f, 2.6f), CornerRadius(1.3f))
    }
}

// MARK: Drawn finds (objects no emoji shows well); `emoji` "#name" picks one.

@Composable
private fun DigGlyph(emoji: String, size: Float, modifier: Modifier = Modifier) {
    when (emoji) {
        "#caesar", "#penny", "#augustus", "#jade" ->
            PtCanvas(modifier.size((size * 1.05f).dp)) { sz -> drawDigDrawn(emoji, sz.width) }
        "#cob" -> PtCanvas(modifier.size((size * 1.05f).dp, (size * 1.05f * 0.92f).dp)) { sz -> drawDigCob(sz.width, sz.height) }
        "#knife" -> PtCanvas(modifier.size((size * 1.1f * 0.8f).dp, (size * 1.1f).dp)) { sz -> drawDigKnife(sz, size * 1.1f) }
        else -> LuText(emoji, sysFont(size), modifier = modifier)
    }
}

/** The soft shadow a drawn find casts (radius 2, y 1). */
private fun DrawScope.findShadow(path: Path) {
    translate(0f, 1.2f) { drawPath(path, Color.Black.opacity(0.18f)) }
}

private fun DrawScope.drawDigDrawn(kind: String, d: Float) {
    val c = Offset(d / 2, d / 2)
    if (kind == "#jade") {
        val face = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(c.x - d * 0.36f, c.y - d * 0.45f, c.x + d * 0.36f, c.y + d * 0.45f), CornerRadius(d * 0.3f))) }
        findShadow(face)
        drawPath(face, Brush.verticalGradient(listOf(colorHex(0x7fd3a0), colorHex(0x1f7a52)), c.y - d * 0.45f, c.y + d * 0.45f))
        clipPath(face) { drawPath(digMesh(Rect(c.x - d * 0.36f, c.y - d * 0.45f, c.x + d * 0.36f, c.y + d * 0.45f)), colorHex(0x0f4a30).opacity(0.35f), style = Stroke(0.8f)) }
        for (side in listOf(-1f, 1f)) {
            val e = Offset(c.x + side * d * 0.15f, c.y - d * 0.12f)
            drawOval(colorHex(0xf4f0e2), Offset(e.x - d * 0.1f, e.y - d * 0.055f), Size(d * 0.2f, d * 0.11f))
            drawCircle(colorHex(0x1a1a1a), d * 0.035f, e)
        }
        drawRoundRect(colorHex(0x1f7a52), Offset(c.x - d * 0.04f, c.y + d * 0.04f - d * 0.1f), Size(d * 0.08f, d * 0.2f), CornerRadius(d * 0.04f))
        drawRoundRect(colorHex(0xa8483a), Offset(c.x - d * 0.13f, c.y + d * 0.25f - d * 0.035f), Size(d * 0.26f, d * 0.07f), CornerRadius(d * 0.035f))
        return
    }
    val metal = when (kind) { "#caesar" -> listOf(0xf0f0ee, 0x9a9da2); "#penny" -> listOf(0xd99a6c, 0x8a4a28); else -> listOf(0xe8e8e4, 0x8e9196) }
    val ink = luShade(metal[1], -30)
    findShadow(Path().apply { addOval(Rect(0f, 0f, d, d)) })
    drawCircle(Brush.radialGradient(0f to colorHex(metal[0]), 1f / (d * 0.7f) to colorHex(metal[0]), 1f to colorHex(metal[1]),
        center = Offset(d * 0.35f, d * 0.3f), radius = d * 0.7f), d / 2, c)
    drawCircle(ink.opacity(0.6f), d / 2 - d * 0.06f, c,
        style = Stroke(max(1f, d * 0.035f), pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f, d * 0.05f))))
    when (kind) {
        "#caesar" -> {
            // Caesar: profile facing right, a laurel wreath round his head.
            drawPath(digProfile(Rect(c.x + d * 0.01f - d * 0.23f, c.y + d * 0.02f - d * 0.3f, c.x + d * 0.01f + d * 0.23f, c.y + d * 0.02f + d * 0.3f)), ink.opacity(0.55f))
            for (k in 0 until 6) {
                val lc = Offset(c.x - d * 0.15f + k * d * 0.055f, c.y - d * 0.15f - (2.5f - abs(k - 2.5f)) * d * 0.018f)
                rotate(-50f + k * 18f, lc) { drawOval(colorHex(0x4f7a3a).opacity(0.9f), Offset(lc.x - d * 0.05f, lc.y - d * 0.0225f), Size(d * 0.1f, d * 0.045f)) }
            }
        }
        "#penny" -> {
            // Victoria: profile facing left, hair drawn back into a bun.
            val pc = Offset(c.x - d * 0.01f, c.y + d * 0.02f)
            scale(-1f, 1f, pc) { drawPath(digProfile(Rect(pc.x - d * 0.23f, pc.y - d * 0.3f, pc.x + d * 0.23f, pc.y + d * 0.3f)), ink.opacity(0.6f)) }
            drawCircle(ink.opacity(0.8f), d * 0.075f, Offset(c.x + d * 0.13f, c.y - d * 0.05f))
            val bc = Offset(c.x + d * 0.02f, c.y - d * 0.12f)
            rotate(-20f, bc) { drawRoundRect(ink.opacity(0.45f), Offset(bc.x - d * 0.11f, bc.y - d * 0.02f), Size(d * 0.22f, d * 0.04f), CornerRadius(d * 0.02f)) }
        }
        else -> {
            // Augustus's grandsons Gaius and Lucius, each with a round shield and a spear.
            for (side in listOf(-1f, 1f)) {
                val fc = Offset(c.x + side * d * 0.13f, c.y)
                drawRoundRect(ink.opacity(0.65f), Offset(fc.x - d * 0.045f, fc.y - d * 0.17f), Size(d * 0.09f, d * 0.34f), CornerRadius(d * 0.045f))
                drawCircle(ink.opacity(0.65f), d * 0.045f, Offset(fc.x, fc.y - d * 0.21f))
                drawCircle(ink.opacity(0.75f), d * 0.075f, Offset(fc.x + side * -d * 0.06f, fc.y + d * 0.02f), style = Stroke(max(1f, d * 0.025f)))
                val sw = max(1f, d * 0.02f)
                drawRect(ink.opacity(0.65f), Offset(fc.x + side * d * 0.07f - sw / 2, fc.y - d * 0.04f - d * 0.25f), Size(sw, d * 0.5f))
            }
        }
    }
}

/** A head-and-shoulders profile facing right. */
private fun digProfile(r: Rect): Path {
    fun x(v: Float) = r.left + r.width * v
    fun y(v: Float) = r.top + r.height * v
    return Path().apply {
        moveTo(x(0.18f), y(1.0f))
        lineTo(x(0.28f), y(0.74f))
        quadraticTo(x(0.0f), y(0.62f), x(0.08f), y(0.36f))
        quadraticTo(x(0.12f), y(0.02f), x(0.55f), y(0.02f))
        quadraticTo(x(0.8f), y(0.06f), x(0.82f), y(0.3f))
        lineTo(x(0.98f), y(0.46f))
        lineTo(x(0.84f), y(0.5f))
        lineTo(x(0.88f), y(0.56f))
        lineTo(x(0.83f), y(0.6f))
        quadraticTo(x(0.86f), y(0.7f), x(0.7f), y(0.72f))
        lineTo(x(0.66f), y(0.8f))
        quadraticTo(x(0.7f), y(0.94f), x(0.86f), y(1.0f))
        close()
    }
}

/** A Spanish "cob": a lumpy, hand-cut silver piece of eight with a cross stamped on it. */
private fun DrawScope.drawDigCob(w: Float, h: Float) {
    val d = w
    val pts = listOf(0.5f to 0.02f, 0.8f to 0.1f, 0.98f to 0.38f, 0.9f to 0.72f, 0.66f to 0.97f, 0.3f to 0.92f, 0.06f to 0.74f, 0.02f to 0.4f, 0.2f to 0.12f)
    val lump = Path().apply {
        moveTo(w * pts[0].first, h * pts[0].second)
        for ((i, q) in pts.withIndex()) {
            val n = pts[(i + 1) % pts.size]
            quadraticTo(w * (q.first + n.first) / 2 * 1.02f, h * (q.second + n.second) / 2 * 0.98f, w * n.first, h * n.second)
        }
        close()
    }
    findShadow(lump)
    drawPath(lump, Brush.radialGradient(0f to colorHex(0xf2f2ee), 1f / (d * 0.7f) to colorHex(0xf2f2ee), 1f to colorHex(0x8a8d92),
        center = Offset(w * 0.35f, h * 0.3f), radius = d * 0.7f))
    drawPath(lump, colorHex(0x5a5d62).opacity(0.6f), style = Stroke(1f))
    val c = Offset(w / 2, h / 2)
    drawRect(colorHex(0x4a4d52).opacity(0.7f), Offset(c.x - d * 0.035f, c.y - d * 0.25f), Size(d * 0.07f, d * 0.5f))
    drawRect(colorHex(0x4a4d52).opacity(0.7f), Offset(c.x - d * 0.25f, c.y - d * 0.035f), Size(d * 0.5f, d * 0.07f))
    for (k in 0 until 4) {
        drawCircle(colorHex(0x4a4d52).opacity(0.6f), d * 0.04f,
            Offset(c.x + (if (k % 2 == 0) -1 else 1) * d * 0.14f, c.y + (if (k < 2) -1 else 1) * d * 0.14f))
    }
}

/** Wang Mang's bronze knife coin: a round coin head with a square hole, on a long blade. */
private fun DrawScope.drawDigKnife(sz: Size, d: Float) {
    val c = Offset(sz.width / 2, sz.height / 2)
    val bronze = Brush.linearGradient(listOf(colorHex(0xb08a4a), colorHex(0x5e7a52)),
        Offset(c.x - d * 0.19f, c.y - d * 0.31f), Offset(c.x + d * 0.19f, c.y + d * 0.31f))
    rotate(-24f, c) {
        val blade = Path().apply {
            addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(c.x - d * 0.1f, c.y + d * 0.18f - d * 0.31f, c.x + d * 0.1f, c.y + d * 0.18f + d * 0.31f), CornerRadius(d * 0.04f)))
            addOval(Rect(Offset(c.x, c.y - d * 0.25f), d * 0.19f))
        }
        findShadow(blade)
        drawPath(blade, bronze)
        drawCircle(colorHex(0x3e4a32).opacity(0.6f), d * 0.15f, Offset(c.x, c.y - d * 0.25f), style = Stroke(1.2f))
        drawRect(Color.Black.opacity(0.55f), Offset(c.x - d * 0.05f, c.y - d * 0.25f - d * 0.05f), Size(d * 0.1f, d * 0.1f))
        for (k in 0 until 3) {
            drawRect(colorHex(0x3e4a32).opacity(0.55f), Offset(c.x - d * 0.04f, c.y + d * (0.04f + 0.1f * k) - 0.7f), Size(d * 0.08f, 1.4f))
        }
    }
}
