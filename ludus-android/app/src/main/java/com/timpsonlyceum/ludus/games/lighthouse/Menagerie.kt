package com.timpsonlyceum.ludus.games.lighthouse

import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.botShuffled
import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.dicePick
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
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
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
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
import com.timpsonlyceum.ludus.core.GeoAtlas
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
import com.timpsonlyceum.ludus.core.SwiftEaseInOut
import com.timpsonlyceum.ludus.core.answerStroke
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.easeIn
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.measureTextPt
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
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.LibrarySpeakerButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

// MARK: - The Escaped Menagerie  (Globe Trotters · drop it on the real map)  — MenagerieView.swift
//
// The emperor's menagerie gates were left open and the animals are out. Each one waits in the
// keeper's wagon: drag it onto the big world map and drop it where it REALLY lives (wild and native).
// Right: it trots home, its whole range glows and it stays on the map as a sticker. Wrong: it lands,
// the keeper says where that was ("That's Asia!"), then its true range lights up, the map flies there
// and it hops home — every miss shows the answer. The map is BIG and pans sideways around the globe.
//
// Continuous difficulty (tuned off `d`): two big continents, spoken (1) → any continent (2.5) →
// habitats on a biome-tinted map (4.5) → countries for famous natives (6.5) → "who lives here?" and
// look-alike traps (8). Continent tints fade (d 2.5 → 5); the biome hint word fades (d 6 → 7); trays
// grow 3 → 4 (d 8 → 10); prompts read aloud below d 6; a patience bar from d 9.6 (30 s → 14 s by d 12).

internal enum class EMKind { pair, continent, biome, country, reverse, trap }

internal sealed class EMPlace {
    data class Continent(val c: String) : EMPlace()
    data class Country(val c: String) : EMPlace()
    val name: String get() = when (this) { is Continent -> c; is Country -> c }
}

internal class EMRound(
    val kind: EMKind,
    val animal: EMAnimal,                // the answer
    val tray: List<EMAnimal>,
    val pair: List<String> = emptyList(),
    val place: EMPlace? = null,
    val twin: EMAnimal? = null,
    val camera: Rect,
    val fill: Boolean,
    val line: String,
    val spoken: String,
)

private class EMHop(val from: Offset, val to: Offset, val start: Double)
private class EMCamTarget(val rect: Rect, val fill: Boolean, val id: Int)

private sealed class EMVerdict {
    object Right : EMVerdict() { override fun toString() = "right" }
    data class Wrong(val msg: String) : EMVerdict() { override fun toString() = "wrong(\"$msg\")" }
    data class Soft(val msg: String) : EMVerdict() { override fun toString() = "soft(\"$msg\")" }
}

private class MenagerieModel(probe: Boolean = false) : ArcadeModel(GameID.zooFerry.rawValue) {
    enum class Stage { waiting, landing, right, wrong }
    var round by mutableStateOf(run {
        val a = EM.byID["kangaroo"] ?: EM.deck.firstOrNull() ?: EMAnimal("x", EMLook.Emoji("🦘"), "Kangaroo", 1, true, listOf("Oceania"), null, null, emptyList(), "", emptyList())
        EMRound(EMKind.pair, a, listOf(a), listOf("Africa", "Oceania"), camera = LH.world, fill = false, line = "", spoken = "")
    })
    var roundID by mutableIntStateOf(0)
    var stage by mutableStateOf(Stage.waiting)
    var dropped by mutableStateOf<EMAnimal?>(null)
    var dropAt by mutableStateOf<Offset?>(null)
    var hop by mutableStateOf<EMHop?>(null)
    var reveal by mutableStateOf(false)
    var said by mutableStateOf<String?>(null)
    var soft by mutableStateOf<String?>(null)
    var stickers by mutableStateOf(listOf<Pair<EMLook, Offset>>())
    var cam by mutableStateOf(EMCamTarget(LH.world, true, 0))
    var tLeft by mutableStateOf(0.0)
    var perQ by mutableStateOf(0.0)
    var clockOn by mutableStateOf(false)
    private val recent = ArrayList<String>()
    private var softID = 0

    init { if (!probe) EM.warmUp() }

    // Aids that fade as the child grows.
    val tintAlpha: Double get() = ramp(1.0, 0.0, from = 2.5, to = 5.0)
    val hoverVoice: Boolean get() = d < 4 && (round.kind == EMKind.pair || round.kind == EMKind.continent)
    val biomeHint: Boolean get() = d < 7

    override fun onBegin() { recent.clear(); stickers = emptyList(); next() }

    fun next() {
        round = makeRound()
        stage = Stage.waiting; dropped = null; dropAt = null; hop = null; reveal = false; said = null; soft = null
        cam = EMCamTarget(round.camera, round.fill, cam.id + 1)
        perQ = if (d < 9.6) 0.0 else paced(ramp(30.0, 14.0, from = 9.6, to = 12.0)); tLeft = perQ
        clockOn = false
        roundID += 1
        val id = roundID
        val start = { if (roundID == id && phase == Phase.playing) clockOn = true }
        if (d < 6) LibraryVoice.say(round.spoken, then = start)
        else Main.after(0.9) { start() }
    }

    fun tick(dt: Double) {
        if (phase != Phase.playing || stage != Stage.waiting || perQ <= 0 || !clockOn) return
        tLeft -= dt
        if (tLeft <= 0) {
            stage = Stage.wrong; said = "Too slow — the ${round.animal.lower} wandered off!"
            dropped = round.animal
            miss(reason = "The animals got away!", delay = 2.6)
            showAnswer(null)
        }
    }

    // MARK: Rounds

    private fun fresh(pool0: List<EMAnimal>): EMAnimal {
        var pool = pool0
        // LUDUS_EM_ANIMAL=id,id narrows every pool to those animals (for screenshots).
        LudusDebug.env("LUDUS_EM_ANIMAL")?.split(",")?.let { ids ->
            val only = pool.filter { it.id in ids }
            if (only.isNotEmpty()) pool = only
        }
        val ok = pool.filter { it.id !in recent }
        val pick = (if (ok.isEmpty()) pool else ok).dicePick() ?: EM.deck.dicePick()
            ?: return EMAnimal("kangaroo", EMLook.Emoji("🦘"), "Kangaroo", 1, true, listOf("Oceania"), null, null, emptyList(),
                "Kangaroos hop across Australia, in Oceania.", listOf(EMPart.Country("Australia", null, null)))
        recent.add(pick.id); if (recent.size > 8) recent.removeAt(0)
        return pick
    }

    private val fameCap: Int get() = if (d < 3.3) 1 else (if (d < 4.8) 2 else 3)

    fun makeRound(): EMRound {
        var k = tier(listOf(1.0, 2.5, 4.5, 6.5, 8.0))
        // LUDUS_EM_KIND=pair|continent|biome|country|trap|top forces a round kind (for screenshots):
        // trap = the top tier as dealt (a trap round or a reversed one), top = the reversed round.
        LudusDebug.env("LUDUS_EM_KIND")?.let { f -> listOf("pair", "continent", "biome", "country", "trap", "top").indexOf(f).takeIf { it >= 0 }?.let { k = it } }
        return when (k) {
            0 -> if (d < 3.5) pairRound() else continentRound()     // review at today's level, not Gradus I
            1 -> continentRound()
            2 -> biomeRound()
            3 -> countryRound()
            5 -> reverseRound()
            else -> (if (LudusDice.coin()) trapRound() else null) ?: reverseRound()
        }
    }

    /** Gradus I: two big continents, the iconic animals. */
    fun pairRound(forced: EMAnimal? = null): EMRound {
        val pool = EM.deck.filter { it.cont && it.fame == 1 }
        val a = forced ?: fresh(pool)
        val home = a.homes.maxByOrNull { EM.stats(a).continentShare[it] ?: 0.0 } ?: a.homes[0]
        val wrong = (neighbours[home] ?: emptyList()).filter { !EM.livesOn(a, it) }.dicePick() ?: "Europe"
        val pair = if (LudusDice.coin()) listOf(home, wrong) else listOf(wrong, home)
        var cam: Rect
        if ("Antarctica" in pair) {
            val o = EM.region(pair.first { it != "Antarctica" })
            cam = o.unionR(rectXYWH(o.left, LH.iceTop + 40, o.width, 1f))
        } else cam = EM.region(pair[0]).unionR(EM.region(pair[1]))
        cam = cam.insetBy(-12f, -12f)
        val the = a.lower
        return EMRound(EMKind.pair, a, listOf(a), pair, camera = cam, fill = false,
            line = "Does it live in ${pair[0]} or ${pair[1]}?",
            spoken = "The $the escaped! Does it live in ${pair[0]}, or in ${pair[1]}?")
    }

    /** Any continent, on the whole (pannable) world. */
    fun continentRound(forced: EMAnimal? = null): EMRound {
        val pool = EM.deck.filter { it.cont && it.fame <= fameCap }
        val a = forced ?: fresh(pool)
        return EMRound(EMKind.continent, a, listOf(a), camera = worldStart(), fill = true,
            line = "Drop it on the continent where it lives.",
            spoken = "The ${a.lower} escaped! Which continent is its home?")
    }

    /** Habitats: the map is tinted by biome; drop it in its habitat, in its part of the world. */
    fun biomeRound(forced: EMAnimal? = null): EMRound {
        val cap = if (d < 5.6) 2 else 3
        val pool = EM.deck.filter { it.biome != null && it.fame <= cap }
        val a = forced ?: fresh(pool)
        val b = a.biome!!
        val hint = biomeHint
        return EMRound(EMKind.biome, a, listOf(a), camera = worldStart(), fill = true,
            line = if (hint) "Take it home to ${b.spoken}!" else "Drop it in its habitat.",
            spoken = if (hint) "Take the ${a.lower} home to ${b.spoken}!" else "Where is the ${a.lower}'s habitat?")
    }

    /** Countries for famous natives — zoomed to the region. */
    fun countryRound(forced: EMAnimal? = null): EMRound {
        val pool = EM.deck.filter { it.star != null && it.fame <= (if (d < 7.5) 2 else 3) }
        val a = forced ?: fresh(pool)
        return EMRound(EMKind.country, a, listOf(a), camera = countryCamera(a.star!!, true), fill = false,
            line = "Which country is its home?",
            spoken = "The ${a.lower} escaped! Which country is its home?")
    }

    /** A look-alike: drop THIS one — not its twin — where it lives. */
    fun trapRound(forced: EMAnimal? = null): EMRound? {
        val pool = EM.deck.filter { EM.twins(it).isNotEmpty() }
        val a = forced ?: (if (pool.isEmpty()) null else fresh(pool)) ?: return null
        val t = EM.twins(a).dicePick() ?: return null
        var box = EM.stats(a).box.unionR(EM.stats(t).box)
        if (box.width > 640 || a.polar || t.polar) box = worldStart()
        var cam = if (box.width > 640) box else box.insetBy(-max(20f, box.width * 0.15f), -max(20f, box.height * 0.15f))
        if (cam.width > 420) cam = LH.world.offsetBy(cam.midX - LH.world.midX, 0f)   // far apart: the whole (pannable) world
        return EMRound(EMKind.trap, a, listOf(a), twin = t, camera = cam, fill = cam.width > 420,
            line = "Not the ${t.lower}! Where does it live?",
            spoken = "Careful! The ${a.lower}, not the ${t.lower}. Where does it live?")
    }

    /** "Who lives here?" — a place glows; drag the one animal (of 3–4) that lives there onto it. */
    fun reverseRound(): EMRound {
        val n = rampInt(3, 4, from = 8.0, to = 10.0)
        val byCountry = d >= 8.5 && LudusDice.coin()     // well before the clock (9.6)
        val answer: EMAnimal
        val place: EMPlace
        var cam: Rect
        var distract: List<EMAnimal>
        if (byCountry) {
            val pool = EM.deck.filter { it.star != null }
            answer = fresh(pool)
            val c = answer.star!!
            place = EMPlace.Country(c)
            cam = countryCamera(c, false)
            // Hardest distractors first: the twins, then animals of the same continent.
            val cont = EM.continent(GeoAtlas.named(c)?.let { LH.pin(it) } ?: Offset.Zero) ?: ""
            distract = EM.deck.filter { !EM.livesIn(it, c) && it.id != answer.id }.map { it to s(it, answer, cont) }.sortedByDescending { it.second }.map { it.first }
        } else {
            val pool = EM.deck.filter { it.cont }
            answer = fresh(pool)
            val c = answer.homes.dicePick()!!
            place = EMPlace.Continent(c)
            cam = EM.region(c).insetBy(-30f, -30f)
            if (c == "Antarctica") cam = rectXYWH(250f, LH.iceTop - 200, 500f, 290f)
            distract = EM.deck.filter { it.cont && !EM.livesOn(it, c) }.map { it to s(it, answer, "") }.sortedByDescending { it.second }.map { it.first }
        }
        // Keep the top few hard ones, then mix (so the same twin isn't always the trap).
        val top = distract.take(6).diceShuffled()
        val tray = arrayListOf(answer)
        for (x in top + distract.diceShuffled()) {
            if (tray.size < n && x !in tray && tray.none { it.look == x.look }) tray.add(x)
        }
        tray.diceShuffled().let { tray.clear(); tray.addAll(it) }
        val where = EM.place(place.name)
        return EMRound(EMKind.reverse, answer, tray, place = place, camera = cam, fill = false,
            line = "Who lives in $where? Drag it there.",
            spoken = "Who lives in $where? Drag that animal onto it.")
    }
    /** Distractor score: twins first, then the same continent, then the rest. */
    private fun s(x: EMAnimal, a: EMAnimal, cont: String): Int =
        (if (x in EM.twins(a)) 10 else 0) + (if (cont.isNotEmpty() && EM.livesOn(x, cont)) 3 else 0) + LudusDice.int(0..2)

    /** The whole world, starting with a random side in view (so the middle isn't the answer). */
    private fun worldStart(): Rect = LH.world.offsetBy(listOf(-250f, 0f, 0f, 260f, 400f).dicePick()!!, 0f)

    private fun rnd(a: Float, b: Float): Float = a + LudusDice.unit().toFloat() * (b - a)   // through LudusDice, as iOS

    /** A country's continent (or, for a small one, its neighbourhood) — off-centre if `jitter`. */
    fun countryCamera(name: String, jitter: Boolean): Rect {
        val c = GeoAtlas.named(name) ?: return LH.world
        val pin = LH.pin(c)
        val cont = EM.continent(pin) ?: c.continent
        var cam = EM.region(cont)
        val mb = LH.mainBox(c)
        if (name == "Russia" || name == "Canada" || name == "United States") cam = cam.unionR(mb)
        // Only a tiny country gets a closer look — and never so close that it's the only land in view.
        if (max(mb.width, mb.height) < cam.width * 0.04f) {
            val w = max(cam.width * 0.6f, mb.width * 10)
            val h = max(cam.height * 0.6f, mb.height * 10)
            cam = rectXYWH(mb.midX - w / 2, mb.midY - h / 2, w, h)
        }
        if (jitter) {
            cam = cam.offsetBy(rnd(-0.15f, 0.15f) * cam.width, rnd(-0.12f, 0.12f) * cam.height)
            if (!cam.insetBy(cam.width * 0.08f, cam.height * 0.08f).containsP(pin)) cam = cam.offsetBy(pin.x - cam.midX, pin.y - cam.midY)
        }
        return cam
    }

    // MARK: Judging

    fun judge(x: EMAnimal, p: Offset, tol: Float): EMVerdict {
        val r = round
        val a = round.animal
        when (r.kind) {
            EMKind.pair -> {
                val cs = EM.continents(p, tol)
                if (cs.isEmpty()) return EMVerdict.Soft("Drop it on ${r.pair[0]} or ${r.pair[1]}!")
                if (cs.any { it in a.homes } || EM.inRange(a, p, tol)) return EMVerdict.Right
                cs.firstOrNull { it in r.pair }?.let { return EMVerdict.Wrong("That's $it!") }
                return EMVerdict.Soft("Drop it on ${r.pair[0]} or ${r.pair[1]}!")
            }
            EMKind.continent -> {
                val cs = EM.continents(p, tol)
                val c = cs.firstOrNull() ?: return EMVerdict.Soft("Splash! That's the sea — drop it on land.")
                if (cs.any { it in a.homes } || EM.inRange(a, p, tol)) return EMVerdict.Right
                return EMVerdict.Wrong("That's $c!")
            }
            EMKind.biome -> {
                val b = a.biome ?: EMBiome.forest
                val onLand = EM.countryName(p, tol) != null || p.y >= LH.iceTop || (a.arctic && EM.inArcticZone(p))
                if (!onLand) return EMVerdict.Soft("Splash! That's the sea — drop it on land.")
                for (q in EM.ring(p, tol)) {
                    if (!EM.inRange(a, q)) continue
                    val bq = if (a.arctic && EM.countryName(q) == null) EMBiome.polar else EM.biome(q)
                    if (bq == b) return EMVerdict.Right
                }
                val here = EM.biome(p)
                if (here != b) return EMVerdict.Wrong("That's ${here.label.lowercase()}${if (here == EMBiome.forest || here == EMBiome.grassland) " land" else ""}!")
                return EMVerdict.Wrong("Right habitat — wrong part of the world!")
            }
            EMKind.country, EMKind.trap -> {
                var n = EM.countryName(p, tol)
                if (n == null) {
                    if (p.y >= LH.iceTop) return if (a.polar) EMVerdict.Right else EMVerdict.Wrong("That's Antarctica!")
                    return EMVerdict.Soft("Splash! That's the sea — drop it on land.")
                }
                if (n == "Galápagos") n = "Ecuador"
                if (n in a.countries || n in EM.stats(a).countries || EM.inRange(a, p, tol)) return EMVerdict.Right
                val t = r.twin
                if (t != null && EM.livesIn(t, n)) return EMVerdict.Wrong("That's ${EM.place(n)} — where the ${t.lower} lives!")
                return EMVerdict.Wrong("That's ${EM.place(n)}!")
            }
            EMKind.reverse -> {
                val place = r.place ?: return EMVerdict.Soft("")
                val inPlace = when (place) {
                    is EMPlace.Continent -> place.c in EM.continents(p, tol)
                    is EMPlace.Country -> { val n = EM.countryName(p, tol); n == place.c || (place.c == "Ecuador" && n == "Galápagos") }
                }
                if (!inPlace) return EMVerdict.Soft("Drop it on the glowing ${place.name}!")
                if (x == a) return EMVerdict.Right
                return EMVerdict.Wrong("The ${x.lower} doesn't live in ${EM.place(place.name)}!")
            }
        }
    }

    /** An animal is dropped at map point `p` (`tol` = a fingertip, in map units). */
    fun drop(x: EMAnimal, p: Offset, tol: Float) {
        if (phase != Phase.playing || stage != Stage.waiting) return
        val verdict = judge(x, p, tol)
        if (LudusDebug.has("LUDUS_BOT")) {
            LudusDebug.log("MENAGERIE d=${String.format(Locale.US, "%.1f", d)} ${round.kind} ${round.animal.id} drop ${x.id} at " +
                "${LH.lat(p.y).rounded()},${LH.lon(p.x).rounded()} → $verdict")
        }
        when (verdict) {
            is EMVerdict.Soft -> {
                Sfx.play(SfxKind.tick); Haptics.light()
                softID += 1
                val id = softID
                soft = verdict.msg
                Main.after(1.8) { if (softID == id) soft = null }
            }
            EMVerdict.Right -> {
                // Scored at once (a pause can't undo it); the show follows, tied to this round.
                soft = null
                land(x, p)
                hit()
                stickers = (stickers + (x.look to p)).let { if (it.size > 14) it.drop(1) else it }
                later(0.35) { m ->
                    m.stage = Stage.right; m.reveal = true
                    m.said = m.round.animal.fact
                    Sfx.play(SfxKind.sparkle)
                    m.later(2.1) { it.next() }
                }
            }
            is EMVerdict.Wrong -> {
                soft = null
                land(x, p)
                miss(reason = "The animals got away!", delay = 4.0)
                later(0.35) { m ->
                    m.stage = Stage.wrong
                    m.said = verdict.msg
                    // LUDUS_PACE: the wrong drop's ✗ and line are up (a capture can freeze on it).
                    if (com.timpsonlyceum.ludus.core.LudusDebug.isDebug && com.timpsonlyceum.ludus.core.LudusDebug.has("LUDUS_PACE"))
                        com.timpsonlyceum.ludus.core.LudusDebug.log("[Zoo] wrong")
                    m.showAnswer(p)
                }
            }
        }
    }

    /** Runs `f` after `t` seconds — only if still playing the SAME round. */
    private fun later(t: Double, f: (MenagerieModel) -> Unit) {
        val id = roundID
        Main.after(t) { if (phase == Phase.playing && roundID == id) f(this) }
    }

    private fun land(x: EMAnimal, p: Offset) {
        dropped = x; dropAt = p; stage = Stage.landing
        Sfx.play(SfxKind.thud); Haptics.tap(0.5)
    }

    /** The true range lights up, the map flies there, and the right animal hops home. */
    private fun showAnswer(p: Offset?) {
        val a = round.animal
        later(1.0) { m ->
            val b = if (m.round.kind == EMKind.biome) a.biome else null
            var pin = EM.homePin(a, b)
            val place = m.round.place
            if (place is EMPlace.Continent) EM.stats(a).points.firstOrNull { EM.continent(it) == place.c }?.let { pin = EM.homePin(a, near = it) }
            if (place is EMPlace.Country) EM.stats(a).points.firstOrNull {
                EM.countryName(it) == place.c || (place.c == "Ecuador" && EM.countryName(it) == "Galápagos")
            }?.let { pin = it }
            // Show the whole range (or the glowing place), unless it already fills the view.
            if (m.round.kind != EMKind.reverse) {
                val box = EM.stats(a).box
                var r = if (box.width > 600) LH.world.offsetBy(pin.x - 500, 0f)
                else box.insetBy(-max(24f, box.width * 0.25f), -max(24f, box.height * 0.25f))
                if (r.width < 170) r = r.insetBy(-(170 - r.width) / 2, 0f)
                if (r.height < 170) r = r.insetBy(0f, -(170 - r.height) / 2)
                m.cam = EMCamTarget(r, box.width > 600, m.cam.id + 1)
            }
            m.reveal = true
            m.dropped = a
            m.hop = EMHop(p ?: pin, pin, Main.now() + 0.5)
            m.said = a.fact
            Sfx.play(SfxKind.sparkle)
        }
        later(4.2) { m -> if (!m.dying) m.next() }
    }

    // MARK: Bot

    override fun botAct(correct: Boolean) {
        if (stage != Stage.waiting) return
        val r = round
        val a = round.animal
        if (correct) {
            when (r.kind) {
                EMKind.reverse -> drop(a, placePin(r.place!!, a), 3f)
                EMKind.biome -> drop(a, EM.homePin(a, a.biome), 3f)
                EMKind.country, EMKind.trap -> {
                    val c = a.star?.let { GeoAtlas.named(it) }
                    if (c != null && r.kind == EMKind.country) drop(a, LH.pin(c), 3f) else drop(a, EM.homePin(a), 3f)
                }
                else -> drop(a, EM.homePin(a), 3f)
            }
        } else {
            val x = if (r.kind == EMKind.reverse) r.tray.firstOrNull { it != a } else null
            if (x != null) drop(x, placePin(r.place!!, a), 3f) else drop(a, wrongPoint(), 3f)
        }
    }

    fun placePin(place: EMPlace, a: EMAnimal): Offset = when (place) {
        is EMPlace.Continent -> EM.stats(a).points.firstOrNull { EM.continent(it) == place.c }?.let { EM.homePin(a, near = it) } ?: EM.anchor(place.c)
        is EMPlace.Country -> if (place.c == "Ecuador" && a.galapagos) EM.galapagosCentre
            else GeoAtlas.named(place.c)?.let { LH.pin(it) } ?: EM.anchor("Africa")
    }

    /** A plainly wrong (but on-land, on-target-area) drop for the bot. */
    fun wrongPoint(): Offset {
        val r = round
        val a = round.animal
        return when (r.kind) {
            EMKind.pair -> EM.anchor(r.pair.firstOrNull { it !in a.homes } ?: "Europe")
            EMKind.reverse -> placePin(r.place!!, a)
            EMKind.biome -> {
                val probes = listOf(23.0 to 10.0, -5.0 to -62.0, 75.0 to -40.0, 33.0 to 88.0, -2.0 to 36.0, 51.0 to 10.0)
                for ((la, lo) in probes.botShuffled()) {
                    val p = LH.point(la, lo)
                    if (judge(a, p, 3f) is EMVerdict.Wrong) return p
                }
                LH.point(23.0, 10.0)
            }
            EMKind.country, EMKind.trap -> {
                val cont = EM.continent(EM.homePin(a)) ?: "Africa"
                GeoAtlas.countries.filter { LH.continent(it) == cont && !EM.livesIn(a, it.name) && !EM.inRange(a, LH.pin(it), 4f) }.botPick()
                    ?.let { LH.pin(it) } ?: EM.anchor(if (cont == "Africa") "Europe" else "Africa")
            }
            else -> EM.anchor(LH.continents.filter { !EM.livesOn(a, it) }.botPick() ?: "Antarctica")
        }
    }

    /** Every round kind, many times: the answer's own pin judges right, a plainly wrong drop judges
     *  wrong, and a reverse tray holds exactly one animal that lives in the place. */
    suspend fun selfCheckRounds() {
        var fails = 0
        var n = 0
        fun fail(s: String) { fails += 1; if (fails < 30) LudusDebug.log("SELFCHECK FAIL menagerie round: $s") }
        val saved = round
        for (a in EM.deck) {
            delay(2)
            val makers = ArrayList<() -> EMRound?>()
            if (a.cont && a.fame == 1) makers.add { pairRound(a) }
            if (a.cont) makers.add { continentRound(a) }
            if (a.biome != null) makers.add { biomeRound(a) }
            if (a.star != null) makers.add { countryRound(a) }
            if (EM.twins(a).isNotEmpty()) makers.add { trapRound(a) }
            for (mk in makers) {
                repeat(3) {
                    val r = mk() ?: return@repeat
                    round = r; n += 1
                    val pin = when (r.kind) {
                        EMKind.biome -> EM.homePin(a, a.biome)
                        EMKind.country -> GeoAtlas.named(a.star!!)?.let { LH.pin(it) } ?: EM.homePin(a)
                        else -> EM.homePin(a)
                    }
                    if (judge(a, pin, 2f) != EMVerdict.Right) fail("${a.id} ${r.kind} home pin not right")
                    val w = wrongPoint()
                    if (judge(a, w, 2f) == EMVerdict.Right) fail("${a.id} ${r.kind} wrong point judged right")
                    if (r.kind == EMKind.pair && r.pair.count { EM.livesOn(a, it) } != 1) fail("${a.id} pair ${r.pair}")
                }
            }
        }
        for (i in 0 until 400) {
            if (i % 20 == 0) delay(2)
            val r = reverseRound()
            round = r; n += 1
            val place = r.place ?: continue
            val lives = r.tray.filter { x ->
                when (place) {
                    is EMPlace.Continent -> EM.livesOn(x, place.c)
                    is EMPlace.Country -> EM.livesIn(x, place.c)
                }
            }
            if (lives != listOf(r.animal)) fail("reverse ${place.name}: ${lives.map { it.id }} live there, tray ${r.tray.map { it.id }}")
            if (judge(r.animal, placePin(place, r.animal), 2f) != EMVerdict.Right) fail("reverse ${place.name} pin for ${r.animal.id}")
        }
        round = saved
        LudusDebug.log("SELFCHECK menagerie rounds ${if (fails == 0) "OK" else "FAILED ($fails)"}: $n rounds")
    }

    companion object {
        val neighbours: Map<String, List<String>> = mapOf(
            "Africa" to listOf("Asia", "Europe", "South America", "Oceania"),
            "Asia" to listOf("Africa", "Europe", "Oceania"),
            "Oceania" to listOf("Asia", "Africa", "Antarctica"),
            "North America" to listOf("South America", "Europe"),
            "South America" to listOf("North America", "Africa", "Antarctica"),
            "Europe" to listOf("Africa", "Asia"),
            "Antarctica" to listOf("Oceania", "South America", "Africa"),
        )
    }
}

// MARK: - Camera

/** A view of the (sideways-wrapping) map: a centre and a zoom. */
private data class EMCam(val center: Offset, val scale: Float, val size: Size) {
    fun view(p: Offset) = Offset((p.x - center.x) * scale + size.width / 2, (p.y - center.y) * scale + size.height / 2)
    fun map(v: Offset) = Offset((v.x - size.width / 2) / scale + center.x, (v.y - size.height / 2) / scale + center.y)
    val visible: Rect get() = rectXYWH(center.x - size.width / 2 / scale, center.y - size.height / 2 / scale, size.width / scale, size.height / scale)
    /** The copy of a map point nearest the middle of the view (the map wraps every 1000). */
    fun near(p: Offset): Offset {
        val k = ((center.x - p.x) / 1000f).rounded()
        return Offset(p.x + k * 1000, p.y)
    }
    /** Keeps the view on the map vertically (Arctic to the Antarctic ice). */
    fun clamped(): EMCam {
        val h2 = size.height / 2 / scale
        val lo = 36 + h2
        val hi = LH.iceTop + 64 - h2
        val cy = if (lo > hi) (36 + LH.iceTop + 64) / 2 else min(max(center.y, lo), hi)
        return copy(center = Offset(center.x, cy))
    }

    companion object {
        fun fit(r: Rect, fill: Boolean, size: Size): EMCam {
            val sw = size.width / max(r.width, 1f)
            // The fit reads the box as at most 1.25× as tall as wide, so a taller box (a phone with
            // shorter system bars) shows a little more sea above and below, not a bigger map.
            val sh = min(size.height, size.width * 1.25f) / max(r.height, 1f)
            // Fit, but a wide view may lose a sliver at the sides (the map pans sideways) — never top or bottom.
            var s = if (fill) max(sw, sh) else (if (sw < sh) min(sh, sw * 1.12f) else sh)
            s = min(s, 9f)
            return EMCam(Offset(r.midX, r.midY), s, size).clamped()
        }
    }
}

/** The view's camera flight and the child's pan (plain fields: read by the per-frame draw). */
private class EMView {
    var camFrom: EMCam? = null
    var camStart = -1e9
    var camTo: EMCamTarget? = null
    var pan = Offset.Zero
    var panStart: Offset? = null
    var lastPan = -1e9
    var autoPan = 0f
    var mapFrame = Rect.Zero      // window px
    var root = Offset.Zero        // window px
    var density = 1f

    fun cam(m: MenagerieModel, now: Double): EMCam {
        val size = if (mapFrame.width <= 0) Size(370f, 480f) else Size(mapFrame.width / density, mapFrame.height / density)
        val to = EMCam.fit(camTo?.rect ?: m.cam.rect, camTo?.fill ?: m.cam.fill, size)
        var c = to
        camFrom?.let { from ->
            val t = LH.smooth((now - camStart) / 0.75)
            // Fly the short way round the wrapping world.
            val fx = from.center.x + ((to.center.x - from.center.x) / 1000f).rounded() * 1000
            c = c.copy(center = Offset(fx + (to.center.x - fx) * t, from.center.y + (to.center.y - from.center.y) * t),
                scale = from.scale * (to.scale / max(from.scale, 0.01f)).pow(t))
        }
        return c.copy(center = Offset(c.center.x + pan.x, c.center.y + pan.y), size = size).clamped()
    }
}

@Composable
fun MenagerieView(onClose: () -> Unit) {
    val m = remember { MenagerieModel() }
    val v = remember { EMView() }
    var dragging by remember { mutableStateOf<EMAnimal?>(null) }
    var dragPoint by remember { mutableStateOf(Offset.Zero) }      // play area points
    var hover by remember { mutableStateOf<String?>(null) }
    val density = LocalDensity.current.density
    v.density = density
    fun resetTouch() { dragging = null; hover = null; v.autoPan = 0f; v.panStart = null }
    fun inMap(p: Offset): Boolean {   // p in play-area points
        val f = v.mapFrame
        val x = p.x * density + v.root.x
        val y = p.y * density + v.root.y
        return x >= f.left && x < f.right && y >= f.top && y < f.bottom
    }
    fun mapLocal(p: Offset) = Offset(p.x - (v.mapFrame.left - v.root.x) / density, p.y - (v.mapFrame.top - v.root.y) / density)
    fun updateHover(loc: Offset) {
        if (!inMap(loc)) { hover = null; v.autoPan = 0f; return }
        val edge = 26f
        val local = mapLocal(loc)
        val mw = v.mapFrame.width / density
        v.autoPan = if (m.round.fill) (if (local.x < edge) -1f else if (local.x > mw - edge) 1f else 0f) else 0f
        val c = v.cam(m, Main.now())
        val p = c.map(local)
        val h = when (m.round.kind) {
            EMKind.pair, EMKind.continent -> EM.continent(p, 6 / c.scale)
            EMKind.country, EMKind.trap -> EM.countryName(p, 6 / c.scale)
            else -> null
        }
        if (h != hover) {
            hover = h
            if (h != null && m.hoverVoice) LibraryVoice.say(h)
        }
    }
    val drag = EMDrag(
        start = { a, at ->
            if (m.stage == MenagerieModel.Stage.waiting && m.phase == ArcadeModel.Phase.playing) {
                if (dragging == null) { Sfx.play(SfxKind.tick); Haptics.light() }
                dragging = a
                dragPoint = Offset((at.x - v.root.x) / density, (at.y - v.root.y) / density)
                updateHover(dragPoint)
            }
        },
        move = { a, at ->
            if (dragging == a && m.stage == MenagerieModel.Stage.waiting && m.phase == ArcadeModel.Phase.playing) {
                dragPoint = Offset((at.x - v.root.x) / density, (at.y - v.root.y) / density)
                updateHover(dragPoint)
            }
        },
        end = { a ->
            val wasDragging = dragging == a
            dragging = null; hover = null; v.autoPan = 0f
            if (wasDragging && m.stage == MenagerieModel.Stage.waiting && inMap(dragPoint)) {
                val c = v.cam(m, Main.now())
                m.drop(a, c.map(mapLocal(dragPoint)), 14 / c.scale)
            }
        },
        dragging = { dragging },
    )
    ArcadeShell(
        m, GameID.zooFerry.spec ?: GameSpec("The Escaped Menagerie", "", "", GameID.zooFerry),
        accent = Lu.tangerine, onClose = onClose, backdrop = { EMBackdrop(paused = m.phase != ArcadeModel.Phase.playing) },
    ) {
        Box(Modifier.fillMaxSize().onGloballyPositioned { v.root = it.positionInWindow() }) {
            Column(Modifier.fillMaxSize().padding(start = 10.dp, end = 10.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HUDSpace(56f)
                EMCard(m)
                // The map box is at most 1.25× as tall as wide (as on iOS); spare height stays below it.
                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    EMMapArea(m, v, { hover }, Modifier.fillMaxWidth().height(minOf(maxHeight, maxWidth * 1.25f)).onGloballyPositioned { v.mapFrame = it.boundsInWindow() })
                }
                EMWagonView(m, drag, Modifier.fillMaxWidth().height((if (m.round.tray.size > 1) 138 else 124).dp))
            }
            dragging?.let { EMDragToken(it, dragPoint) }
            LudusDebug.env("LUDUS_EM_GALLERY")?.let { EMGallery(it.toIntOrNull() ?: 0) }
        }
    }
    LaunchedEffect(m.cam.id) {
        if (m.cam.id == 0) return@LaunchedEffect
        val now = Main.now()
        v.camFrom = v.cam(m, now); v.camTo = m.cam; v.camStart = now; v.pan = Offset.Zero
    }
    LaunchedEffect(m.roundID) { resetTouch() }
    LaunchedEffect(m.phase) { resetTouch() }    // a drag cut short by a pause must not stay "held"
    LaunchedEffect(Unit) {
        var last = Main.now()
        var tickAcc = 0.0
        while (true) {
            delay(33)
            val now = Main.now(); val dt = now - last; last = now
            if (m.phase != ArcadeModel.Phase.playing) { tickAcc = 0.0; continue }
            if (v.autoPan != 0f && dragging != null) {
                val s = v.cam(m, now).scale
                v.pan = Offset(v.pan.x + v.autoPan * 300 / s * dt.toFloat(), v.pan.y)
            }
            tickAcc += dt
            if (tickAcc >= 0.1) { m.tick(tickAcc); tickAcc = 0.0 }
        }
    }
    LaunchedEffect(Unit) {
        if (!LudusDebug.has("LUDUS_SELFCHECK")) return@LaunchedEffect
        // The checks run after the game is up, a slice at a time, on a separate probe model.
        delay(1500)
        val t0 = Main.now()
        LH.selfCheckContinents()
        delay(50)
        // (Android: off the main thread — the emulator can't afford iOS's main-actor slices.)
        val probe = MenagerieModel(probe = true)
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            emSelfCheck()   // (LUDUS_SELFCHECK only: don't combine it with LUDUS_SEED)
            probe.selfCheckRounds()
        }
        LudusDebug.log(String.format(Locale.US, "SELFCHECK menagerie took %.1f s (in slices, after launch)", Main.now() - t0))
    }
}

private class EMDrag(
    val start: (EMAnimal, Offset) -> Unit,
    val move: (EMAnimal, Offset) -> Unit,
    val end: (EMAnimal) -> Unit,
    val dragging: () -> EMAnimal?,
)

// MARK: The call card

@Composable
private fun EMCard(m: MenagerieModel) {
    key(m.roundID) {
        val r = m.round
        val grow = remember { Animatable(if (m.roundID == 0) 1f else 0f) }
        LaunchedEffect(Unit) { grow.animateTo(1f, swiftSpring(0.4, 0.75)) }
        Box(
            Modifier.fillMaxWidth().heightIn(min = 84.dp)
                .graphicsLayer {
                    val s = 0.9f + 0.1f * grow.value
                    scaleX = s; scaleY = s; transformOrigin = TransformOrigin(0.5f, 0f); alpha = grow.value.coerceIn(0f, 1f)
                }
                .lhParchment(),
        ) {
            Row(Modifier.fillMaxWidth().heightIn(min = 84.dp).padding(horizontal = 14.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        val rev = r.kind == EMKind.reverse
                        LuText(if (rev) "WHO LIVES HERE?" else "ESCAPED!", luFont(13f).tracking(1.5f), Color.White,
                            modifier = Modifier.drawBehind { drawRoundRect(colorHex(if (rev) 0x3d7a4a else 0xb23a26), cornerRadius = CornerRadius(size.height / 2)) }
                                .padding(horizontal = 6.dp, vertical = 2.dp))
                        val b = r.animal.biome
                        if (r.kind == EMKind.biome && m.biomeHint && b != null) {
                            LuText("${b.icon} ${b.label}", luFont(13f, Heavy), colorHex(lhInk),
                                modifier = Modifier.drawBehind { drawRoundRect(colorHex(b.hex).opacity(0.55f), cornerRadius = CornerRadius(size.height / 2)) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    }
                    LuText(if (r.kind == EMKind.reverse) EM.place(r.place?.name ?: "") else r.animal.name,
                        luSerif(if (r.animal.name.length > 15) 22f else 26f, FontWeight.Black), colorHex(lhInk), maxLines = 1, minimumScaleFactor = 0.7f)
                    LuText(r.line, luFont(14f, FontWeight.Bold), colorHex(lhInkSoft), maxLines = 2, minimumScaleFactor = 0.7f)
                }
                Spacer(Modifier.width(0.dp))   // iOS's Spacer(minLength: 0): one more spaced gap
                r.twin?.let { t ->
                    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                        EMAnimalPic(t.look, 40f, Modifier.graphicsLayer { alpha = 0.75f })
                        Canvas(Modifier.size(44.dp)) {
                            drawLine(colorHex(0xb23a26), Offset(4 * density, 4 * density), Offset(40 * density, 40 * density), 4 * density, StrokeCap.Round)
                        }
                    }
                }
                LibrarySpeakerButton(size = 42f) { LibraryVoice.say(r.spoken) }
            }
            if (m.perQ > 0 && m.stage == MenagerieModel.Stage.waiting) {
                LHPatienceBar({ if (m.clockOn) m.tLeft else m.perQ }, m.perQ,
                    Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 5.dp))
            }
        }
    }
}

// MARK: The map

@Composable
private fun EMMapArea(m: MenagerieModel, v: EMView, hover: () -> String?, modifier: Modifier) {
    val time = rememberGameTime(m.phase)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current.density
    val glyphs = remember {
        EMBiome.entries.associateWith { b -> AmbientArt(Size(16f, 16f)) { s -> drawTextPt(measurer, b.icon, sysFont(11f), Offset(s.width / 2, s.height / 2)) } }
    }
    val scope = rememberCoroutineScope()
    Box(
        modifier
            .dropShadow(RoundedCornerShape(16.dp), Color.Black.opacity(0.35f), 8.dp, 0.dp, 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .semantics { contentDescription = "World map" }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { if (m.phase == ArcadeModel.Phase.playing) v.panStart = v.pan },
                    onDragEnd = { v.panStart = null; v.lastPan = Main.now() },
                    onDragCancel = { v.panStart = null; v.lastPan = Main.now() },
                    onDrag = { c, d ->
                        if (m.phase == ArcadeModel.Phase.playing) {
                            c.consume()
                            val s = v.cam(m, Main.now()).scale
                            v.pan = Offset(v.pan.x - d.x / density / s, v.pan.y - d.y / density / s)
                            v.lastPan = Main.now()
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                detectTapGestures { o ->
                    // A tap drops the (single) escaped animal right there — but never the tail end of a pan.
                    if (m.round.tray.size != 1 || m.stage != MenagerieModel.Stage.waiting || v.panStart != null ||
                        Main.now() - v.lastPan <= 0.35) return@detectTapGestures
                    val c = v.cam(m, Main.now())
                    m.drop(m.round.animal, c.map(Offset(o.x / density, o.y / density)), 14 / c.scale)
                }
            },
    ) {
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            val now = time.value
            val c = v.cam(m, if (m.phase == ArcadeModel.Phase.playing) now else Main.now())
            drawEMMap(m, c, now, hover(), glyphs, density)
            drawEMStickers(m, c, measurer)
            drawEMLabels(m, c, measurer)
            drawEMLanded(m, c, now, measurer)
        }
        if (m.round.kind == EMKind.biome) Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.TopCenter) { EMLegend() }
        if (m.round.fill) {
            Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                for ((icon, dir) in listOf("chevron.left" to -1f, "chevron.right" to 1f)) {
                    Box(Modifier.size(30.dp, 56.dp)
                        .drawBehind { drawRoundRect(Color.White.opacity(0.55f), cornerRadius = CornerRadius(10 * density)) }
                        .tap(if (dir < 0) "Pan left" else "Pan right") {
                            val s = v.cam(m, Main.now())
                            val from = v.pan.x
                            val to = from + dir * s.size.width * 0.6f / s.scale
                            scope.launch { animate(from, to, animationSpec = com.timpsonlyceum.ludus.core.easeInOut(0.45)) { x, _ -> v.pan = Offset(x, v.pan.y) } }
                            Sfx.play(SfxKind.whoosh)
                        }, contentAlignment = Alignment.Center) {
                        Symbol(icon, 18f, colorHex(lhInk), weight = FontWeight.Black)
                    }
                    if (dir < 0) Spacer(Modifier.weight(1f))
                }
            }
        }
        EMBubble(m)
        Canvas(Modifier.fillMaxSize()) {
            drawRoundRect(colorHex(0x9c7b33), Offset(1.5f * density, 1.5f * density), Size(size.width - 3 * density, size.height - 3 * density),
                CornerRadius(14.5f * density), style = Stroke(3 * density))
        }
    }
}

private fun DrawScope.drawEMMap(m: MenagerieModel, cam: EMCam, now: Double, hover: String?, glyphs: Map<EMBiome, AmbientArt>, density: Float) {
    val size = cam.size
    drawRect(Brush.verticalGradient(listOf(colorHex(0x6fb6d6), colorHex(0x3f87b3)), 0f, size.height), size = size)
    val vis = cam.visible
    val lo = floor((vis.left + 10) / 1000).toInt()
    val hi = floor((vis.right - 1) / 1000).toInt()
    for (k in lo..max(lo, hi)) {
        translate(size.width / 2, size.height / 2) {
            scale(cam.scale, cam.scale, Offset.Zero) {
                translate(-cam.center.x + k * 1000, -cam.center.y) {
                    drawEMWorld(m, cam, vis.offsetBy(-k * 1000f, 0f), now, hover)
                }
            }
        }
    }
    // Biome glyphs in view space (crisp at any zoom).
    if (m.round.kind == EMKind.biome) {
        val every = max(1, (26 / (22 * cam.scale).toDouble()).roundedUp().toInt())
        for (g in EMGlyphs.all) {
            if (g.b == EMBiome.polar || g.row % every != 0 || g.col % every != 0) continue
            val p = cam.view(cam.near(g.p))
            if (p.x <= -8 || p.x >= size.width + 8 || p.y <= -8 || p.y >= size.height + 8) continue
            val img: ImageBitmap = glyphs[g.b]!!.image(density)
            translate(p.x - 8, p.y - 8) { scale(1 / density, 1 / density, Offset.Zero) { drawImage(img) } }
        }
    }
}

private fun DrawScope.drawEMWorld(m: MenagerieModel, cam: EMCam, vis: Rect, now: Double, hover: String?) {
    val r = m.round
    val line = 0.7f / cam.scale
    val parchment = colorHex(0xe9dcb8)
    val pulse = (0.5 + 0.5 * sin(now * 4)).toFloat()

    // Arctic sea ice (the polar bear's hunting ground).
    for (p in EM.biomePolys[EMBiome.polar].orEmpty()) drawPath(p.path, Color.White.opacity(if (r.kind == EMKind.biome) 0.55f else 0.22f))

    // Land.
    when (r.kind) {
        EMKind.biome -> {
            clipPath(EM.landPath) {
                for (b in EMBiome.entries) EM.biomeRegion[b]?.let { drawPath(it, colorHex(b.hex)) }
            }
            LH.drawLand(this, vis, line, Color.Black.opacity(0.22f)) { _, _ -> null }
        }
        EMKind.pair -> {
            val style: (String) -> Color = { k -> if (k in r.pair) colorHex(LH.hex(k)).opacity(if (hover == k) 1f else 0.88f) else colorHex(0xb9b2a0).opacity(0.55f) }
            LH.drawLand(this, vis, line) { _, cont -> style(cont) }
            emFixups(line, style)
        }
        EMKind.continent -> {
            val t = m.tintAlpha
            val style: (String) -> Color = { cont ->
                val base = if (t > 0.02) parchment.mix(colorHex(LH.hex(cont)), t * 0.85) else parchment
                if (hover == cont) base.mix(Color.White, 0.35) else base
            }
            LH.drawLand(this, vis, line) { _, cont -> style(cont) }
            emFixups(line, style)
        }
        else -> LH.drawLand(this, vis, line) { country, _ -> if (hover == country.name) parchment.mix(colorHex(Lu.gold), 0.45) else parchment }
    }
    // Antarctica + the Galápagos.
    val iceLit = (r.kind == EMKind.pair && "Antarctica" in r.pair) || r.kind == EMKind.biome
    drawPath(LH.antarctica, colorHex(if (iceLit || r.kind != EMKind.pair) 0xf4fbff else 0xd7dde0))
    drawPath(LH.antarctica, colorHex(0x9cc3d8), style = Stroke(line * 1.5f))
    val gal = EM.galapagosPath
    drawPath(gal, if (r.kind == EMKind.biome) colorHex(EMBiome.forest.hex) else parchment)
    drawPath(gal, Color.Black.opacity(0.4f), style = Stroke(line))
    if (cam.scale < 2.5f) {   // too small to see: a ring marks the islands
        drawCircle(Color.White.opacity(0.7f), 5 / cam.scale, EM.galapagosCentre, style = Stroke(1.2f / cam.scale))
    }

    // The glowing place ("Who lives here?").
    r.place?.let { place ->
        val glow = colorHex(Lu.gold).opacity(0.55f + 0.3f * pulse)
        when (place) {
            is EMPlace.Continent -> {
                if (place.c == "Antarctica") drawPath(LH.antarctica, glow)
                LH.drawLand(this, vis, line) { _, cont -> if (cont == place.c) glow else null }
                emFixups(line) { if (it == place.c) glow else parchment }
            }
            is EMPlace.Country -> {
                GeoAtlas.named(place.c)?.let {
                    drawPath(it.path, glow)
                    drawPath(it.path, colorHex(0x9c7b33), style = Stroke(2 / cam.scale))
                }
                if (place.c == "Ecuador") drawPath(gal, glow)
            }
        }
    }

    // The true range: striped and outlined, so it reads on any tint.
    if (m.reveal) {
        val a = r.animal
        var range = EM.rangePath(a)
        if (r.kind == EMKind.biome && a.biome != null && !a.arctic) {
            EM.biomeRegion[a.biome]?.let { region -> range = emRangeIn(a, a.biome, range, region) }
        }
        clipPath(range) {
            drawPath(range, colorHex(Lu.mint).opacity(0.75f))
            val box = range.getBounds()
            val gap = 9 / cam.scale
            val stripes = Path()
            var x = box.left - box.height
            while (x < box.right) {
                stripes.moveTo(x, box.bottom); stripes.lineTo(x + box.height, box.top)
                x += gap
            }
            drawPath(stripes, Color.White.opacity(0.35f + 0.35f * pulse), style = Stroke(3 / cam.scale))
        }
        drawPath(range, Color.White, style = Stroke(4 / cam.scale))
        drawPath(range, colorHex(0x1f6b2c), style = Stroke(1.8f / cam.scale))
        if (a.galapagos) drawCircle(colorHex(Lu.mint), max(3f, 9 / cam.scale), EM.galapagosCentre, style = Stroke(3 / cam.scale))
    }
}

private val emRangeInCache = HashMap<String, Path>()
private fun emRangeIn(a: EMAnimal, b: EMBiome, range: Path, region: Path): Path =
    emRangeInCache.getOrPut("${a.id}/${b.raw}") { Path.combine(PathOperation.Intersect, range, region) }

/** The parts of countries that lie on another continent repainted by the continent the judge gives them. */
private fun DrawScope.emFixups(line: Float, style: (String) -> Color) {
    for (r in LH.splitRegions) {
        val a = GeoAtlas.named(r.country) ?: continue
        clipPath(r.path) {
            drawPath(a.path, style(r.continent))
            drawPath(a.path, Color.Black.opacity(0.28f), style = Stroke(line))
        }
    }
}

private fun clampIn(p: Offset, s: Size) = Offset(min(max(p.x, 78f), s.width - 78), min(max(p.y, 22f), s.height - 22))

/** Continent names on the two choices (Gradus I) and on the glowing place. */
private fun DrawScope.drawEMLabels(m: MenagerieModel, c: EMCam, measurer: TextMeasurer) {
    val r = m.round
    fun tag(s: String, hex: Int, at: Offset) {
        val st = luFont(if (s.length > 1) 14f else 22f).copy(color = colorHex(lhInk))
        val ts = measureTextPt(measurer, s, st)
        val w = ts.width + 20
        val h = ts.height + 8
        val o = Offset(at.x - w / 2, at.y - h / 2)
        drawRoundRect(Color.Black.opacity(0.12f), Offset(o.x, o.y + 2), Size(w, h), CornerRadius(h / 2))
        drawRoundRect(Color.White.opacity(0.9f), o, Size(w, h), CornerRadius(h / 2))
        drawRoundRect(colorHex(hex), o, Size(w, h), CornerRadius(h / 2), style = Stroke(3f))
        drawTextPt(measurer, s, st, at)
    }
    if (r.kind == EMKind.pair) for (k in r.pair) tag(k.uppercase(), LH.hex(k), clampIn(c.view(c.near(EM.anchor(k))), c.size))
    val place = r.place
    if (place != null && m.stage == MenagerieModel.Stage.waiting) {
        val pin = when (place) {
            is EMPlace.Continent -> EM.anchor(place.c)
            is EMPlace.Country -> GeoAtlas.named(place.c)?.let { LH.pin(it) } ?: Offset.Zero
        }
        tag("?", Lu.gold, clampIn(c.view(c.near(pin)), c.size))
    }
}

/** Animals already taken home stay on the map. */
private fun DrawScope.drawEMStickers(m: MenagerieModel, c: EMCam, measurer: TextMeasurer) {
    val list = m.stickers
    for ((i, s) in list.withIndex()) {
        val v = c.view(c.near(s.second))
        if (v.x <= -20 || v.x >= c.size.width + 20 || v.y <= -20 || v.y >= c.size.height + 20) continue
        if (i == list.size - 1 && m.stage != MenagerieModel.Stage.waiting) continue
        drawCircle(Color.White.opacity(0.7f), 13f, v)
        drawEMPic(s.first, v, 24f, measurer)
    }
}

/** The animal where it was dropped — then, on a miss, hopping home. */
private fun DrawScope.drawEMLanded(m: MenagerieModel, c: EMCam, now: Double, measurer: TextMeasurer) {
    val a = m.dropped ?: return
    if (m.stage == MenagerieModel.Stage.waiting) return
    val h = m.hop
    var pos: Offset
    var airborne = false
    if (h != null) {
        val t = LH.smooth((now - h.start) / 0.9)
        val f = c.view(c.near(h.from))
        val to = c.view(c.near(h.to))
        val lift = min(120f, hypot(to.x - f.x, to.y - f.y) * 0.4f)
        pos = Offset(f.x + (to.x - f.x) * t, f.y + (to.y - f.y) * t - lift * 4 * t * (1 - t))
        airborne = t > 0 && t < 1
    } else pos = c.view(c.near(m.dropAt ?: Offset.Zero))
    val wrongSpot = m.stage == MenagerieModel.Stage.wrong && h == null
    val at = m.dropAt
    if (at != null && h != null) drawAnswerPin(AnswerVerdict.wrong, c.view(c.near(at)), 18f)   // where it was wrongly dropped
    if (!airborne && !(m.stage == MenagerieModel.Stage.right || h != null || wrongSpot)) {
        drawCircle(Color.White, 5f, pos); drawCircle(Color.White, 5f, pos, style = Stroke(2f))
    }
    val ps = if (m.stage == MenagerieModel.Stage.right) 1.15f else 1f
    val pc = Offset(pos.x, pos.y - 24)
    rotate(if (wrongSpot) -8f else 0f, pc) { scale(ps, ps, pc) { drawEMPic(a.look, pc, 46f, measurer) } }
    // The pin: a check mark where it really lives, a cross on a wrong drop (not colour alone) —
    // drawn over the animal, so it always shows.
    if (!airborne && (m.stage == MenagerieModel.Stage.right || h != null || wrongSpot))
        drawAnswerPin(if (wrongSpot) AnswerVerdict.wrong else AnswerVerdict.right, pos, 18f)
    if (m.stage == MenagerieModel.Stage.right) drawTextPt(measurer, "\u2665\uFE0E", sysFont(18f, FontWeight.Black).copy(color = colorHex(Lu.coral)), Offset(pos.x + 22, pos.y - 52))   // a text ♥ in coral (iOS .system black), not the red emoji
}

@Composable
private fun EMLegend() {
    // Two rows of three, so every label is readable (13 pt) on a phone.
    val all = EMBiome.entries
    Column(
        Modifier.padding(horizontal = 6.dp)
            .drawBehind { drawRoundRect(Color.White.opacity(0.85f), cornerRadius = CornerRadius(12.dp.toPx())) }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (row in listOf(all.take(3), all.drop(3))) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                for (b in row) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(12.dp).drawBehind {
                            drawRoundRect(colorHex(b.hex), cornerRadius = CornerRadius(3.dp.toPx()))
                            drawRoundRect(Color.Black.opacity(0.25f), cornerRadius = CornerRadius(3.dp.toPx()), style = Stroke(0.5.dp.toPx()))
                        })
                        LuText(b.label, luFont(13f, Heavy), colorHex(lhInk), maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun EMBubble(m: MenagerieModel) {
    val good = m.stage == MenagerieModel.Stage.right
    val s = m.soft ?: (if (m.stage == MenagerieModel.Stage.right || m.stage == MenagerieModel.Stage.wrong) m.said else null) ?: return
    val isSoft = m.soft != null
    val ok = good || m.hop != null
    val mark = if (isSoft) "" else (if (ok) "✓ " else "✗ ")
    key(s) {
        val pop = remember { Animatable(0f) }
        LaunchedEffect(Unit) { pop.animateTo(1f, swiftSpring(0.35, 0.6)) }
        Box(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, bottom = 10.dp), contentAlignment = Alignment.BottomCenter) {
            LuText(mark + s, luFont(15f, Heavy), colorHex(lhInk), align = TextAlign.Center, maxLines = 3, minimumScaleFactor = 0.7f,
                modifier = Modifier
                    .graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = pop.value.coerceIn(0f, 1f) }
                    .drawBehind {
                        val r = CornerRadius(14.dp.toPx())
                        drawRoundRect(colorHex(if (isSoft) 0xfff7e0 else (if (ok) 0xdff2d4 else 0xfbe3d6)), cornerRadius = r)
                        drawRoundRect(colorHex(if (isSoft) Lu.gold else (if (ok) Lu.mint else Lu.coral)), cornerRadius = r,
                            style = answerStroke(if (isSoft || ok) null else AnswerVerdict.wrong, 2.dp.toPx()))
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp))
        }
    }
}

// MARK: The keeper's wagon

@Composable
private fun EMWagonView(m: MenagerieModel, drag: EMDrag, modifier: Modifier) {
    val playing = m.phase == ArcadeModel.Phase.playing && !LudusMotion.reduced
    val inf = rememberInfiniteTransition(label = "bob")
    val bobInf by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(800, easing = SwiftEaseInOut), RepeatMode.Reverse), label = "bob")
    key(m.roundID) {
        val r = m.round
        val slide = remember { Animatable(if (m.roundID <= 1) 1f else 0f) }
        LaunchedEffect(Unit) { slide.animateTo(1f, swiftSpring(0.45, 0.8)) }
        BoxWithConstraints(modifier.graphicsLayer {
            translationY = (1 - slide.value) * size.height
            alpha = slide.value.coerceIn(0f, 1f)
        }, contentAlignment = Alignment.BottomCenter) {
            PtCanvas(Modifier.fillMaxSize()) { sz -> drawEMWagon(sz) }
            val big = r.tray.size == 1
            // iOS: each animal is `.frame(maxWidth: 88)` (120 alone) — a greedy frame, so the animals spread
            // across the cart up to that width — in an HStack that centres them vertically.
            val gap = if (big) 0f else 6f
            val slotW = minOf(if (big) 120f else 88f, (maxWidth.value - 28f - gap * (r.tray.size - 1)) / maxOf(1, r.tray.size))
            Row(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 26.dp), horizontalArrangement = Arrangement.spacedBy(gap.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically) {
                for (a in r.tray) EMTrayAnimal(m, a, big, drag, slotW) { if (playing && m.stage == MenagerieModel.Stage.waiting) 4f - 8f * bobInf else 0f }
            }
            if (big && m.stage == MenagerieModel.Stage.waiting && drag.dragging() == null) {
                Box(Modifier.fillMaxSize().padding(top = 6.dp, end = 14.dp), contentAlignment = Alignment.TopEnd) {
                    LuText(if (m.d < 3) "👆 Drag me onto the map!" else "👆 Drag onto the map", luFont(13f, Heavy), colorHex(lhInk),
                        modifier = Modifier.drawBehind { drawRoundRect(Color.White.opacity(0.9f), cornerRadius = CornerRadius(size.height / 2)) }
                            .padding(horizontal = 10.dp, vertical = 4.dp))
                }
            }
        }
    }
}

private fun Modifier.emDrag(a: EMAnimal, drag: EMDrag): Modifier = composed {
    val o = remember { arrayOf(Offset.Zero, Offset.Zero) }
    this.onGloballyPositioned { o[0] = it.positionInWindow() }
        .pointerInput(a.id) {
            detectDragGestures(
                onDragStart = { s -> o[1] = o[0] + s; drag.start(a, o[1]) },
                onDragEnd = { drag.end(a) },
                onDragCancel = { drag.end(a) },
                onDrag = { c, d -> c.consume(); o[1] = o[1] + d; drag.move(a, o[1]) },
            )
        }
}

@Composable
private fun EMTrayAnimal(m: MenagerieModel, a: EMAnimal, big: Boolean, drag: EMDrag, slotW: Float, tilt: () -> Float) {
    val gone = drag.dragging() == a || (m.dropped == a && m.stage != MenagerieModel.Stage.waiting && m.hop == null) ||
        (m.hop != null && m.round.animal == a)
    Column(
        Modifier.width(slotW.dp)
            .graphicsLayer { alpha = if (gone) 0.15f else 1f }
            // TalkBack: the animal, with an action for each place it can be sent (where that's a short list).
            .semantics {
                contentDescription = a.name
                onClick(label = "Drag onto the map") { false }
                val r = m.round
                val places = when (r.kind) {
                    EMKind.pair -> r.pair
                    EMKind.continent -> LH.continents
                    EMKind.reverse -> listOf(EM.place(r.place?.name ?: ""))
                    else -> emptyList()
                }
                customActions = places.map { c ->
                    CustomAccessibilityAction("Send to $c") {
                        if (m.stage == MenagerieModel.Stage.waiting && m.phase == ArcadeModel.Phase.playing) {
                            val rr = m.round
                            val place = rr.place
                            if (rr.kind == EMKind.reverse && place != null) m.drop(a, m.placePin(place, rr.animal), 3f)
                            else m.drop(a, m.placePin(EMPlace.Continent(c), a), 3f)
                        }
                        true
                    }
                }
            }
            .emDrag(a, drag),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val s = if (big) 78f else 56f
        EMAnimalPic(a.look, s, Modifier.graphicsLayer { rotationZ = tilt(); transformOrigin = TransformOrigin(0.5f, 1f) })
        if (!big) {
            LuText(a.name, luFont(13f, Heavy), colorHex(lhInk), maxLines = 2, minimumScaleFactor = 0.7f, align = TextAlign.Center,
                modifier = Modifier.widthIn(max = 84.dp)
                    .drawBehind { drawRoundRect(colorHex(0xfbf0d6), cornerRadius = CornerRadius(5.dp.toPx())) }
                    .padding(horizontal = 4.dp, vertical = 1.dp))
        }
    }
}

/** The animal under the child's finger (lifted above it, with a pin where it will land). */
@Composable
private fun EMDragToken(a: EMAnimal, p: Offset) {
    val measurer = rememberTextMeasurer()
    PtCanvas(Modifier.fillMaxSize()) { _ ->
        drawLine(colorHex(lhInk).opacity(0.6f), p, Offset(p.x, p.y - 30), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f)))
        drawCircle(Color.White.opacity(0.5f), 8f, p)
        drawCircle(colorHex(lhInk), 8f, p, style = Stroke(2.5f))
        drawEMPic(a.look, Offset(p.x, p.y - 58), 64f, measurer)
    }
}

/** Biome glyph points (a sparse grid over the land), for texture on the habitat map. */
private object EMGlyphs {
    class G(val p: Offset, val b: EMBiome, val row: Int, val col: Int)
    val all: List<G> by lazy {
        val out = ArrayList<G>()
        var y = 70f
        var row = 0
        while (y < LH.iceTop - 6) {
            var x = if (row % 2 == 0) 4f else 15f
            var col = 0
            while (x < 1000) {
                val p = Offset(x, y)
                if (LH.country(p) != null) out.add(G(p, EM.biome(p), row, col))
                x += 22; col += 1
            }
            y += 19; row += 1
        }
        out
    }
}

// MARK: - Scene

/** The keeper's wagon: a wooden cage cart with its door swung open. */
private fun DrawScope.drawEMWagon(size: Size) {
    val w = size.width
    val h = size.height
    val bed = rectXYWH(8f, h - 34, w - 16, 16f)
    // wheels
    for (x in listOf(w * 0.18f, w * 0.82f)) {
        val r = 17f
        val c = rectXYWH(x - r, h - r * 2 - 1, r * 2, r * 2)
        drawOval(colorHex(0x5a3a1e), c.topLeft, c.size)
        val ins = c.insetBy(4f, 4f)
        drawOval(colorHex(0xc79a58), ins.topLeft, ins.size, style = Stroke(3f))
        for (k in 0 until 6) {
            val a = k / 6.0 * Math.PI
            drawLine(colorHex(0xc79a58), Offset(x - kotlin.math.cos(a).toFloat() * 12, c.midY - kotlin.math.sin(a).toFloat() * 12),
                Offset(x + kotlin.math.cos(a).toFloat() * 12, c.midY + kotlin.math.sin(a).toFloat() * 12), 2f)
        }
    }
    // back wall + floor
    drawRoundRect(Brush.verticalGradient(listOf(colorHex(0x8a5a2e).opacity(0.55f), colorHex(0x6b4423).opacity(0.75f)), 10f, h - 30),
        Offset(14f, 10f), Size(w - 28, h - 40), CornerRadius(10f))
    drawRoundRect(colorHex(0x7b4f28), bed.topLeft, bed.size, CornerRadius(4f))
    drawRoundRect(colorHex(0x4a2e14), bed.topLeft, bed.size, CornerRadius(4f), style = Stroke(2f))
    // straw
    for (i in 0 until (w / 7).toInt()) {
        val x = 16 + i * 7f
        drawLine(colorHex(0xe8c769), Offset(x, bed.top + 1), Offset(x + ((i * 37) % 9) - 4, bed.top - 6), 1.5f)
    }
    // roof beam
    drawRoundRect(colorHex(0x7b4f28), Offset(6f, 4f), Size(w - 12, 12f), CornerRadius(5f))
    // bars on the left and right ends only (the middle is the open door)
    for (i in 0 until 3) for (side in listOf(22f, w - 22)) {
        val x = side + (if (side < w / 2) i.toFloat() else -i.toFloat()) * 12
        drawRoundRect(colorHex(0x3b3b42), Offset(x - 2.5f, 14f), Size(5f, bed.top - 14), CornerRadius(2.5f))
    }
    // the open door, swung out
    drawRoundRect(colorHex(0x3b3b42), Offset(w - 30, 18f), Size(22f, bed.top - 22), CornerRadius(3f), style = Stroke(3f))
}

/** The menagerie courtyard: a warm Roman sky, an arcade of stone arches, sand underfoot, paw prints. */
@Composable
private fun EMBackdrop(paused: Boolean) {
    val cloud = remember {
        AmbientArt(Size(124f, 46f)) { size ->
            val ox = size.width / 2 - 29
            val oy = size.height / 2
            for ((dx, r) in listOf(0f to 26f, 28f to 34f, 60f to 24f)) {
                drawOval(Color.White.opacity(0.75f), Offset(ox + dx - r, oy - r * 0.6f), Size(r * 2, r * 1.2f))
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        PtCanvas(Modifier.fillMaxSize()) { size ->
            drawRect(Brush.verticalGradient(listOf(colorHex(0x86c6e6), colorHex(0xcde7ee), colorHex(0xf6dcae)), 0f, size.height * 0.62f), size = size)
        }
        AmbientLayer(Modifier.fillMaxSize(), fps = 20.0, paused = paused) { size ->
            val w = size.width
            val h = size.height
            (0 until 3).map { i ->
                val v = (6 + i * 3).toDouble()
                val span = w + 260.0
                AmbientSprite(cloud, Offset(0f, h * listOf(0.08f, 0.2f, 0.33f)[i]), tracks = listOf(
                    AmbientTrack("position.x", span / v) { t -> (t * v + i * 220.0) % span - 130 + 29 }))
            }
        }
        PtCanvas(Modifier.fillMaxSize()) { size ->
            val w = size.width
            val h = size.height
            // the arcade
            val top = h * 0.5f
            val arch = 64f
            drawRect(colorHex(0xe2c9a0), Offset(0f, top - 30), Size(w, h * 0.22f))
            var x = -arch / 2
            while (x < w + arch) {
                val p = Path().apply {
                    moveTo(x + 12, top + h * 0.18f)
                    lineTo(x + 12, top + 10)
                    val rr = arch / 2 - 12
                    arcTo(Rect(x + arch / 2 - rr, top + 10 - rr, x + arch / 2 + rr, top + 10 + rr), 180f, 180f, false)
                    lineTo(x + arch - 12, top + h * 0.18f); close()
                }
                drawPath(p, colorHex(0x9a7d58).opacity(0.55f))
                x += arch
            }
            drawRect(colorHex(0xc4a77c), Offset(0f, top - 36), Size(w, 8f))
            // sand
            val ground = top + h * 0.18f
            drawRect(Brush.verticalGradient(listOf(colorHex(0xe8cf9c), colorHex(0xd4b47a)), ground, h), Offset(0f, ground), Size(w, h - ground))
            // a trail of paw prints, heading out of the gate
            for (i in 0 until 9) {
                val px = w * 0.1f + i * w * 0.1f
                val py = ground + 30 + (i % 2) * 14 + i * 6
                drawOval(colorHex(0xb8975e).opacity(0.6f), Offset(px, py), Size(9f, 8f))
                for (k in 0 until 3) drawOval(colorHex(0xb8975e).opacity(0.6f), Offset(px - 3 + k * 5, py - 5), Size(4f, 4f))
            }
        }
    }
}

/** LUDUS_EM_GALLERY=0|1|2: every animal's picture with its name, 40 a page (art review). */
@Composable
private fun EMGallery(page: Int) {
    val list = EM.deck.drop(page * 40).take(40)
    Box(Modifier.fillMaxSize().drawBehind { drawRect(colorHex(0xfbf0d6)) }) {
        LazyVerticalGrid(GridCells.Fixed(5), Modifier.fillMaxSize().padding(top = 60.dp, start = 6.dp, end = 6.dp)) {
            items(list) { a ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    EMAnimalPic(a.look, 54f)
                    LuText(a.name, luFont(9f, FontWeight.Bold), colorHex(lhInk), maxLines = 2, align = TextAlign.Center)
                }
            }
        }
    }
}
