package com.timpsonlyceum.ludus.games.vesuvius

import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.LudusDice
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.layerPosition
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.luShade
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.rememberGameTime
import com.timpsonlyceum.ludus.core.shadow
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.LibrarySpeakerButton
import com.timpsonlyceum.ludus.kit.LocalLudusColumnBleed
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// MARK: - Critter Sort (VesuviusCritterView.swift — Vesuvius · Science: animal classes)
//
// A cart rolls into the Emperor's menagerie with one animal at a time. Around the sandy courtyard
// stand the animal houses — MAMMAL, BIRD, FISH, REPTILE, AMPHIBIAN, then INSECT, ARACHNID and OTHER.
// SWIPE (fling) the animal toward its house and it sails across; or tap a house. Right: it hops in.
// Wrong: it bounces off the door, then trots into the RIGHT house with the reason. Each roof shows
// the FEATURE that decides it, never an animal. Houses open, tricky ones, mysteries and the
// patience bar all come off `d` exactly as iOS.

private data class CHouse(val id: String, val title: String, val feature: String, val tint: Int, val why: String)

private val chHouses = listOf(
    CHouse("mammal", "MAMMAL", "fur · milk", 0xc8553d, "has fur or hair and feeds its babies milk"),
    CHouse("bird", "BIRD", "feathers", 0x3f86c6, "has feathers and lays eggs"),
    CHouse("fish", "FISH", "gills · fins", 0x2a9d8f, "breathes with gills and swims with fins"),
    CHouse("reptile", "REPTILE", "dry scales", 0x6a8f2e, "has dry, scaly skin"),
    CHouse("amphibian", "AMPHIBIAN", "damp skin", 0xc99a1e, "has smooth, damp skin and starts life in water"),
    CHouse("insect", "INSECT", "6 legs", 0x8a5ab8, "has 6 legs and 3 body parts"),
    CHouse("arachnid", "ARACHNID", "8 legs", 0x5a4a7a, "has 8 legs and 2 body parts"),
    CHouse("other", "OTHER", "none fit", 0x7a7468, "fits none of the other houses"),
)
/** When each house opens (d). */
private val chOpens = listOf(0.0, 0.0, 2.0, 3.0, 4.0, 5.0, 6.0, 6.0)

private data class CCritter(
    val emoji: String,              // "" = drawn (see CritterArt)
    val name: String,
    val cls: String,
    val hue: Double = 0.0,
    val tricky: String? = null,     // the special reason for a tricky one
    val clues: List<String> = emptyList(),   // mystery-crate clues (true, and enough to sort it)
)

private fun c(e: String, n: String, k: String, t: String? = null, hue: Double = 0.0, clues: List<String> = emptyList()) =
    CCritter(e, n, k, hue, t, clues)

private val chCritters: List<CCritter> = listOf(
    // Mammals
    c("🐕", "dog", "mammal"), c("🐈", "cat", "mammal"), c("🐄", "cow", "mammal"), c("🐖", "pig", "mammal"),
    c("🐎", "horse", "mammal"), c("🐇", "rabbit", "mammal"), c("🐘", "elephant", "mammal"), c("🐁", "mouse", "mammal"),
    c("🐒", "monkey", "mammal"), c("🦒", "giraffe", "mammal"), c("🐅", "tiger", "mammal"), c("🦓", "zebra", "mammal"),
    c("🐑", "sheep", "mammal"), c("🐐", "goat", "mammal"), c("🦔", "hedgehog", "mammal"), c("🐿️", "squirrel", "mammal"),
    c("🦇", "bat", "mammal", "it flies, but it has fur and feeds its babies milk",
        clues = listOf("flies at night", "has fur", "feeds its babies milk")),
    c("🐋", "whale", "mammal", "it lives in the sea, but breathes air and feeds its babies milk",
        clues = listOf("lives in the sea", "breathes air", "feeds its babies milk")),
    c("🐬", "dolphin", "mammal", "it swims, but breathes air and feeds its babies milk",
        clues = listOf("swims", "breathes air through a blowhole", "feeds its babies milk")),
    c("🦭", "seal", "mammal", "it swims, but has fur and feeds its babies milk"),
    c("🦦", "otter", "mammal", "it swims, but has thick fur and feeds its babies milk"),
    c("", "platypus", "mammal", "it lays eggs, but it has fur and feeds its babies milk",
        clues = listOf("has fur", "lays eggs", "feeds its babies milk")),
    // Birds
    c("🐓", "rooster", "bird"), c("🦆", "duck", "bird"), c("🦉", "owl", "bird"), c("🦜", "parrot", "bird"),
    c("🦅", "eagle", "bird"), c("🦢", "swan", "bird"), c("🦩", "flamingo", "bird"), c("🦚", "peacock", "bird"),
    c("🕊️", "dove", "bird"), c("🦃", "turkey", "bird"),
    c("🐧", "penguin", "bird", "it can't fly, but it has feathers and lays eggs", clues = listOf("can't fly", "swims", "has feathers")),
    c("🦤", "dodo", "bird", "it couldn't fly, but it had feathers and laid eggs"),
    // Fish
    c("🐠", "clownfish", "fish"), c("🐡", "pufferfish", "fish"), c("🐟", "trout", "fish"),
    c("🦈", "shark", "fish", "some sharks are as big as a bus, but a shark breathes with gills and swims with fins",
        clues = listOf("can grow as big as a bus", "breathes with gills", "has fins")),
    c("", "seahorse", "fish", "it looks like a little horse, but it breathes with gills and has fins",
        clues = listOf("looks like a tiny horse", "breathes with gills", "has fins")),
    // Reptiles
    c("🐍", "snake", "reptile"), c("🦎", "lizard", "reptile"), c("🐢", "tortoise", "reptile"), c("🐊", "crocodile", "reptile"),
    c("🐢", "sea turtle", "reptile", "it lives in the sea, but has dry, scaly skin and breathes air", hue = 40.0,
        clues = listOf("lives in the sea", "breathes air", "has dry, scaly skin")),
    c("🦎", "chameleon", "reptile", "it changes color, but it has dry, scaly skin", hue = 90.0,
        clues = listOf("changes color", "has dry, scaly skin", "lays eggs on land")),
    // Amphibians
    c("🐸", "frog", "amphibian"),
    c("🐸", "toad", "amphibian", "its skin is dry and bumpy, but it starts life as a tadpole in water", hue = -60.0,
        clues = listOf("has bumpy skin", "hops", "starts life as a tadpole")),
    c("", "newt", "amphibian"),
    c("", "axolotl", "amphibian",
        "it lives in water all its life and keeps its gills, but it has smooth, damp skin and legs — it's a kind of salamander",
        clues = listOf("keeps its gills all its life", "has legs", "has smooth, damp skin")),
    c("", "salamander", "amphibian", "it looks like a lizard, but has smooth, damp skin with no scales",
        clues = listOf("looks like a lizard", "has smooth, damp skin", "lays its eggs in water")),
    // Insects
    c("🐝", "bee", "insect"), c("🐜", "ant", "insect"), c("🦋", "butterfly", "insect"), c("🐞", "ladybug", "insect"),
    c("🪲", "beetle", "insect"), c("🦗", "grasshopper", "insect"), c("🪰", "fly", "insect"), c("🦟", "mosquito", "insect"),
    c("🐛", "caterpillar", "insect", "its stubby back legs fool you, but it has 6 true legs — it's a young butterfly or moth",
        clues = listOf("has lots of stubby legs", "has only 6 true legs", "grows into a butterfly")),
    // Arachnids
    c("🕷️", "spider", "arachnid", "it looks like a bug, but it has 8 legs and 2 body parts — not an insect",
        clues = listOf("has 8 legs", "has 2 body parts", "spins silk")),
    c("🦂", "scorpion", "arachnid", "its big claws aren't legs — it has 8 legs, like a spider",
        clues = listOf("has 8 legs", "has big claws", "has a stinging tail")),
    c("", "tick", "arachnid", "it's tiny, but it has 8 legs — an arachnid, like a spider", clues = listOf("tiny", "has 8 legs", "drinks blood")),
    // Neither vertebrates nor insects nor arachnids: the traps
    c("🦀", "crab", "other", "it has 10 legs and a hard shell — it's a crustacean, not an insect or an arachnid",
        clues = listOf("has 10 legs", "has a hard shell", "has no backbone")),
    c("🦞", "lobster", "other", "it has 10 legs and a hard shell — it's a crustacean"),
    c("🪱", "worm", "other", "it has no legs at all — a worm is not an insect"),
    c("🐌", "snail", "other", "it has a shell and no legs — a snail is a mollusk, not an insect"),
    c("🐙", "octopus", "other", "it has 8 arms, not legs, and no bones at all — it's a mollusk, not an arachnid",
        clues = listOf("has 8 arms", "has no bones at all", "lives in the sea")),
    c("", "centipede", "other", "it has far more than 6 legs — one pair on every body part; it's not an insect",
        clues = listOf("has a long body", "has lots and lots of legs", "has no backbone")),
)

/** Which animals are drawn (no emoji) — `CritterArt` must draw every one of them. */
private val chDrawn = setOf("platypus", "seahorse", "newt", "axolotl", "salamander", "centipede", "tick")

private fun chSelfCheck(): String? {
    val ids = chHouses.map { it.id }.toSet()
    if (chOpens.size != chHouses.size) return "opens vs houses"
    for (h in chHouses) if (chCritters.none { it.cls == h.id }) return "empty house ${h.id}"
    for (x in chCritters) {
        if (!ids.contains(x.cls)) return "${x.name}: unknown class"
        if (x.emoji.isEmpty() && !chDrawn.contains(x.name)) return "${x.name}: no picture"
        if (x.cls == "other" && x.tricky == null) return "${x.name}: OTHER needs a reason"
        x.tricky?.let { if (it.contains("like a frog")) return "${x.name}: circular reason" }
        if (x.clues.isNotEmpty() && x.clues.size < 2) return "${x.name}: too few clues"
        // A clue must not just name the answer.
        for (k in x.clues) if (k.lowercase().contains(x.cls) || k.lowercase().contains(x.name)) return "${x.name}: clue gives it away"
    }
    // The classic sorting facts, re-asserted independently of the table above.
    val truth = mapOf("bat" to "mammal", "whale" to "mammal", "dolphin" to "mammal", "platypus" to "mammal",
        "penguin" to "bird", "shark" to "fish", "seahorse" to "fish", "sea turtle" to "reptile",
        "axolotl" to "amphibian", "salamander" to "amphibian", "newt" to "amphibian", "toad" to "amphibian",
        "spider" to "arachnid", "scorpion" to "arachnid", "tick" to "arachnid", "caterpillar" to "insect",
        "crab" to "other", "octopus" to "other", "worm" to "other", "snail" to "other", "centipede" to "other")
    for ((n, k) in truth) if (chCritters.firstOrNull { it.name == n }?.cls != k) return "$n is not $k"
    if (chCritters.map { it.name }.toSet().size != chCritters.size) return "duplicate name"
    return null
}

// MARK: Model

private sealed class CStage {
    data object waiting : CStage()
    data class flying(val id: String) : CStage()
    data object home : CStage()
    data class bounced(val id: String) : CStage()
    data object walking : CStage()

    val isBounce: Boolean get() = this is bounced
}

private class CritterModel : ArcadeModel(GameID.critterSort.rawValue) {
    var houses by mutableStateOf<List<CHouse>>(emptyList())
    var critter by mutableStateOf(chCritters[0])
    var stage by mutableStateOf<CStage>(CStage.waiting)
    var mystery by mutableStateOf(false)
    var roundID by mutableIntStateOf(0)
    var lesson by mutableStateOf<String?>(null)
    var news by mutableStateOf<String?>(null)
    var deadline by mutableStateOf<Double?>(null)     // Main.now() seconds
    var patience by mutableDoubleStateOf(0.0)
    var prompt by mutableStateOf("")
    var cheers by mutableIntStateOf(0)
    /** The last animal sorted into each house (it peeks out of the door). */
    var residents by mutableStateOf<Map<String, CCritter>>(emptyMap())
    /** Houses opened so far this run — a resume never closes one. */
    private var maxOpened = 0
    private val clock = VesRunClock()
    private var recent: List<String> = emptyList()
    private var timeoutGen = 0

    /** About 75 s a level for a child: ~6 s a critter at I → 8 s by VI: 10 a level. */
    override fun perLevel(level: Int): Int = 10

    val namesAlpha: Double get() = ramp(0.0, 1.0, from = 1.4, to = 2.2)

    override fun onBegin() {
        clock.reset()
        val fresh = score == 0 && den == 0
        if (fresh) { maxOpened = 0; residents = emptyMap() }
        houses = chHouses.take(maxOpened)
        recent = emptyList()
        openHouses(announce = false)
        serve()
    }

    /** Opens every house whose time has come (never closes one). Returns the news line. */
    private fun openHouses(announce: Boolean): String? {
        val n = maxOf(houses.size, maxOpened, chOpens.count { it <= d })
        maxOpened = n
        if (n <= houses.size) return null
        val added = chHouses.subList(houses.size, n)
        houses = chHouses.take(n)
        if (!announce) return null
        val names = added.joinToString(" and ") { it.title }
        news = if (added.size > 1) "New houses: $names!" else "New house: $names!"
        Sfx.play(SfxKind.sparkle)
        clock.after(2.6) { news = null }
        return added.joinToString(" and ") { it.title.lowercase() }
    }

    private fun serve() {
        val announced = openHouses(announce = roundID > 0)
        roundID += 1
        val open = houses.map { it.id }
        val pool = chCritters.filter { open.contains(it.cls) && !recent.contains(it.name) }
        val tricky = pool.filter { it.tricky != null && (it.cls != "other" || d >= 6.3) }
        val plain = pool.filter { it.tricky == null }
        val pick: CCritter
        val newest = open.lastOrNull()
        val newestPick = if (newest != null && open.size > 2) pool.filter { it.cls == newest && (it.cls != "other" || d >= 6.3) } else emptyList()
        if (tricky.isNotEmpty() && chance(0.6, from = 4.5, to = 8.0)) {
            pick = tricky.dicePick()!!
        } else if (newest != null && open.size > 2 && LudusDice.unit() < 0.35 && newestPick.isNotEmpty()) {
            pick = newestPick.dicePick()!!
        } else {
            // Even over the open classes (not by how many animals each has). OTHER only holds traps.
            val cls = open.filter { it != "other" }.dicePick()!!
            pick = plain.filter { it.cls == cls }.dicePick() ?: pool.filter { it.cls == cls }.dicePick() ?: pool.dicePick()!!
        }
        critter = pick
        recent = (recent + pick.name).takeLast(8)
        mystery = pick.clues.isNotEmpty() && chance(0.5, from = 7.0, to = 9.0)
        stage = CStage.waiting
        lesson = null
        prompt = question(pick)
        // Patience (none below d≈7.8). The clock starts once the question has been said.
        timeoutGen += 1
        deadline = null
        patience = if (d >= 7.8) paced(ramp(15.0, 7.0, from = 7.8, to = 10.0)) else 0.0   // relaxed timing: more patience
        val id = roundID
        val lead = announced?.let { "New house${if (it.contains(" and ")) "s" else ""}: $it! " } ?: ""
        val spoken = if (mystery) "Mystery animal! It " + pick.clues.joinToString(", it ") { clueSentence(it) } + ". Which house?" else prompt
        LibraryVoice.say(lead + spoken) {
            if (roundID == id) {
                askedFor = id
                if (patience > 0) startClock(id)
            }
        }
    }

    /** "has fur" → "has fur"; "tiny" → "is tiny". */
    private fun clueSentence(k: String): String {
        val verbs = listOf("has", "lays", "feeds", "flies", "lives", "breathes", "swims", "can", "keeps", "looks", "changes",
            "starts", "hops", "spins", "drinks", "grows")
        return if (verbs.any { k.startsWith(it) }) k else "is $k"
    }

    /** "Is the goat a mammal or a bird?" — or, with five houses or more, "Which house does the goat go in?" */
    private fun question(c: CCritter): String {
        if (mystery) return "Mystery animal! Which house?"
        val names = houses.map { (if (it.id == "amphibian" || it.id == "insect" || it.id == "arachnid") "an " else "a ") + it.id }
        if (names.size > 4) return "Which house does the ${c.name} go in?"
        val list = if (names.size == 2) names.joinToString(" or ") else names.dropLast(1).joinToString(", ") + " or " + names.last()
        return "Is the ${c.name} $list?"
    }

    private fun startClock(id: Int) {
        if (phase != Phase.playing || stage != CStage.waiting) return
        deadline = Main.now() + patience
        val g = timeoutGen
        Main.after(patience) {
            if (g != timeoutGen || roundID != id || stage != CStage.waiting || phase != Phase.playing) return@after
            wrong(null)
        }
    }

    /** 🔊: ask again (a clock still waiting keeps waiting). */
    fun sayAgain() {
        LibraryVoice.say(if (mystery) "Mystery animal! It " + critter.clues.joinToString(", it ") { clueSentence(it) } + ". Which house?" else prompt)
    }

    /** Send the animal to house `id` (a swipe, a tap on a house, and the bot all land here). */
    fun send(id: String) {
        if (phase != Phase.playing || stage != CStage.waiting || houses.none { it.id == id }) return
        timeoutGen += 1; deadline = null
        Sfx.play(SfxKind.whoosh)
        stage = CStage.flying(id)
        if (id == critter.cls) {
            clock.after(0.45) {
                stage = CStage.home
                cheers += 1
                Sfx.play(SfxKind.pop)
                hit()
                if (mystery) lesson = "It was ${article(critter.name)} ${critter.name}!"
                clock.after(if (mystery) 1.6 else 0.9) { next() }
            }
        } else {
            clock.after(0.45) { wrong(id) }
        }
    }

    private fun article(w: String): String = if ("aeiou".contains(w.first())) "an" else "a"

    private fun wrong(id: String?) {
        Sfx.play(SfxKind.thud)
        stage = CStage.bounced(id ?: "")
        val last = miss(reason = if (id == null) "Too slow!" else "Out of hearts!", delay = 3.0)
        val h = chHouses.first { it.id == critter.cls }
        val art = article(critter.name).replaceFirstChar { it.uppercase() }
        val reason = critter.tricky ?: ("it " + h.why)
        val end = if (reason.lastOrNull()?.let { it in ".!?" } == true) "" else "."
        lesson = if (h.id == "other") "$art ${critter.name} goes in OTHER: $reason$end"
        else "$art ${critter.name} is ${article(h.id)} ${h.title}: $reason$end"
        clock.after(0.9) {
            Sfx.play(SfxKind.whoosh)
            stage = CStage.walking
        }
        if (!last) clock.after(3.6) { next() }
    }

    private fun next() {
        if (phase != Phase.playing) return
        residents = residents + (critter.cls to critter)
        serve()
    }

    /** The round whose question has been said: a mystery's clues are spoken, so the bot waits for them. */
    private var askedFor = -1
    override val botReady: Boolean get() = stage != CStage.waiting || !mystery || askedFor == roundID
    override fun botAct(correct: Boolean) {
        if (stage != CStage.waiting) return
        if (correct) send(critter.cls)
        else houses.filter { it.id != critter.cls }.botPick()?.let { send(it.id) }
    }
}

// MARK: Views

@Composable
fun CritterSwipeView(onClose: () -> Unit) {
    val model = remember { CritterModel() }
    ArcadeShell(
        model,
        GameID.critterSort.spec ?: GameSpec("Critter Sort", "", "", GameID.critterSort),
        accent = Lu.mint,
        onClose = onClose,
        backdrop = { Courtyard(paused = model.phase != ArcadeModel.Phase.playing) },
    ) {
        CritterPlay(model)
    }
    LaunchedEffect(Unit) { if (LudusDebug.has("LUDUS_SELFCHECK")) LudusDebug.log("SELFCHECK critterSort: ${LudusDice.quietly { chSelfCheck() } ?: "OK"}") }
}

private fun houseSize(n: Int): Size = when {
    n <= 3 -> Size(120f, 136f)
    n <= 5 -> Size(96f, 118f)
    else -> Size(82f, 104f)
}

/** Houses stand on an arc over the cart; with six or more a horseshoe around it. */
private fun houseSpots(n: Int, w: Float, h: Float, center: Offset): List<Offset> {
    val shoe = mapOf(
        6 to listOf(0.13f to 0.80f, 0.15f to 0.46f, 0.37f to 0.22f, 0.63f to 0.22f, 0.85f to 0.46f, 0.87f to 0.80f),
        7 to listOf(0.13f to 0.80f, 0.13f to 0.54f, 0.24f to 0.27f, 0.5f to 0.2f, 0.76f to 0.27f, 0.87f to 0.54f, 0.87f to 0.80f),
        8 to listOf(0.13f to 0.80f, 0.13f to 0.58f, 0.17f to 0.35f, 0.37f to 0.2f, 0.63f to 0.2f, 0.83f to 0.35f, 0.87f to 0.58f, 0.87f to 0.80f),
    )
    val size = houseSize(n)
    shoe[n]?.let { s ->
        val m = size.width / 2 + 4
        return s.map { Offset(min(w - m, max(m, w * it.first)), h * it.second) }
    }
    // (On a wide screen the arc stops short of the edges instead of pinning houses to them.)
    val rx = min(w / 2 - size.width / 2 - 8, w * 0.32f)
    val ry = h * 0.44f
    return (0 until n).map { i ->
        val a = if (n <= 1) PI / 2 else PI - i * PI / (n - 1)
        val lift = if (n == 2) h * 0.16f else 0f    // two houses sit a little higher than the cart
        Offset(center.x + rx * cos(a).toFloat(), center.y - ry * sin(a).toFloat() - lift)
    }
}

@Composable
private fun CritterPlay(model: CritterModel) {
    val bleed = LocalLudusColumnBleed.current
    var drag by remember { mutableStateOf(Offset.Zero) }
    val dragBack = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var critterH by remember { mutableFloatStateOf(140f) }
    var promptH by remember { mutableFloatStateOf(46f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(model.roundID) { drag = Offset.Zero; dragBack.snapTo(Offset.Zero) }
    val dens = LocalDensity.current.density
    val critterCoords = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        val center = Offset(w / 2, h * 0.66f)
        val n = model.houses.size
        val size = houseSize(n)
        // The question bar hangs from just under the HUD; the top houses' roofs stay clear of it.
        val promptTop = if (bleed > 0) 72f else 56f
        val minY = promptTop + promptH + 10 + size.height / 2
        val spots = houseSpots(n, w, h, center).map { Offset(it.x, max(it.y, minY)) }
        // read by the once-installed drag below: this layout's spots, not its first composition's
        val spotsNow = androidx.compose.runtime.rememberUpdatedState(spots to center)
        fun spot(id: String): Offset = model.houses.indexOfFirst { it.id == id }.let { if (it >= 0) spots[it] else center }
        /** Home, the animal (shrunk to 0.45) stands in the doorway, its tag just above the house's sign. */
        fun atHome(s: Offset): Offset {
            val sign = if (n >= 4) 36f else 42f
            val bottom = s.y + size.height / 2 - sign - 3
            return Offset(s.x, bottom - critterH * 0.45f / 2)
        }
        /** Bounced off the wrong house: two-thirds of the way there, its name tag (at 0.8) ending
         *  above that house's sign, so the tag never covers what the house is called. */
        fun bouncedAt(s: Offset): Offset {
            val sign = if (n >= 4) 36f else 42f
            val signTop = s.y + size.height / 2 - sign - 4
            return Offset((s.x * 2 + center.x) / 3, min((s.y * 2 + center.y) / 3 + 20, signTop - critterH * 0.8f / 2))
        }
        val st = model.stage
        val basePos = when (st) {
            CStage.waiting -> Offset(center.x, center.y - (if (model.mystery) 52f else 0f))
            is CStage.flying -> atHome(spot(st.id))     // lands in the doorway, already small
            CStage.home, CStage.walking -> atHome(spot(model.critter.cls))
            is CStage.bounced -> if (st.id.isEmpty()) center else spot(st.id).let { s -> bouncedAt(s) }
        }
        val inHouse = st == CStage.home || st == CStage.walking || st is CStage.flying
        val baseScale = if (inHouse) 0.45f else (if (st == CStage.waiting) 1f else 0.8f)

        // houses
        model.houses.forEachIndexed { i, hs ->
            key(hs.id) {
                HouseSlot(model, hs, spots[i], size, n >= 4, isTarget(model, hs.id))
            }
        }
        // the cart + the animal
        CartView(Modifier.position(center.x, center.y + 58))
        CritterSprite(model, basePos, baseScale, { drag + dragBack.value }, critterH = { critterH = it },
            modifier = Modifier.androidx_onPlaced(critterCoords).pointerInput(Unit) {
                // DragGesture(minimumDistance: 4): fling toward a house (by the predicted end), or spring back.
                // (Positions in root space: the sprite itself follows the finger.)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val k = density
                    fun root(p: Offset): Offset = critterCoords[0]?.takeIf { it.isAttached }?.localToRoot(p) ?: p
                    val r0 = root(down.position)
                    val vt = VelocityTracker()
                    vt.addPosition(down.uptimeMillis, r0)
                    var moved = false
                    var tr = Offset.Zero
                    while (true) {
                        val e = awaitPointerEvent()
                        val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                        val rp = root(ch.position)
                        vt.addPosition(ch.uptimeMillis, rp)
                        tr = (rp - r0) / k
                        if (!ch.pressed) break
                        if (!moved && hypot(tr.x, tr.y) >= 4) moved = true
                        if (moved && model.stage == CStage.waiting) drag = tr
                    }
                    if (!moved || model.stage != CStage.waiting) { drag = Offset.Zero; return@awaitEachGesture }
                    val v = vt.calculateVelocity()
                    // SwiftUI's predictedEndTranslation: where the flick would coast to.
                    val pred = tr + Offset(v.x / k, v.y / k) * 0.25f
                    val id = if (hypot(pred.x, pred.y) > 40) spotsNow.value.let { (sp, c) -> aim(model, pred.x, pred.y, sp, c) } else null
                    if (id != null) { drag = Offset.Zero; model.send(id) }
                    else {
                        val from = drag
                        drag = Offset.Zero
                        scope.launch { dragBack.snapTo(from); dragBack.animateTo(Offset.Zero, swiftSpring(0.35, 0.55)) }
                    }
                }
            })
        val burstAt = model.houses.indexOfFirst { it.id == model.critter.cls }.let { if (it >= 0) spots[it] else center }
        VesBurst(model.cheers, listOf("✨", "⭐️", "💛", "🎉"), Modifier.position(burstAt), radius = 90f, size = 26f)
        // the question
        Row(
            Modifier
                .position(w / 2, promptTop + promptH / 2)
                .widthIn(max = (w - 24 + 2 * min(bleed, 48f)).dp)
                .onSizeChanged { promptH = it.height / dens }
                .graphicsLayer { alpha = if (model.stage == CStage.waiting) 1f else 0.8f }
                .drawBehind {
                    val cr = CornerRadius(size.height / 2)
                    drawRoundRect(colorHex(0xfff6e0).opacity(0.95f), cornerRadius = cr)
                    drawRoundRect(colorHex(0x9c7b33), cornerRadius = cr, style = Stroke(2.dp.toPx()))
                }
                .padding(start = 6.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LibrarySpeakerButton(size = 36f) { model.sayAgain() }
            LuText(model.prompt, luSerif(18f, FontWeight.Black), colorHex(0x2a1a08), maxLines = 2, minimumScaleFactor = 0.7f)
        }
        // patience (full while the question is being asked)
        if (model.patience > 0 && (model.deadline != null || model.stage == CStage.waiting)) {
            val t = rememberGameTime(model.deadline == null || model.phase != ArcadeModel.Phase.playing, fps = 10.0)
            PtCanvas(Modifier.position(center.x, center.y + 104).size(150.dp, 10.dp)) { sz ->
                val dl = model.deadline
                val left = if (dl != null) min(1.0, max(0.0, dl - t.value) / max(0.1, model.patience)).toFloat() else 1f
                drawRoundRect(Color.Black.opacity(0.25f), Offset.Zero, sz, CornerRadius(5f))
                if (left > 0) drawRoundRect(colorHex(if (left < 0.3f) Lu.coral else Lu.mint), Offset.Zero, Size(150 * left, 10f), CornerRadius(5f))
            }
        }
        // lesson / news
        val text = model.lesson ?: model.news
        AnimatedContent(
            targetState = text,
            modifier = Modifier.position(w / 2, h - 46),
            transitionSpec = {
                LudusMotion.enter(fadeIn(swiftSpring(0.3, 0.7)) + scaleIn(swiftSpring(0.3, 0.7), 0.8f)) togetherWith
                    LudusMotion.exit(fadeOut(swiftSpring(0.3, 0.7)) + scaleOut(swiftSpring(0.3, 0.7), 0.8f)) using androidx.compose.animation.SizeTransform(clip = false)
            },
            contentAlignment = Alignment.Center,
            label = "lesson",
        ) { tx ->
            if (tx != null) {
                val isLesson = tx == model.lesson
                Box(
                    Modifier
                        .widthIn(max = (w - 32).dp)
                        .drawBehind {
                            val cr = CornerRadius(16.dp.toPx())
                            drawRoundRect(colorHex(if (isLesson) 0xfff3d0 else 0xd6f5c8), cornerRadius = cr)
                            drawRoundRect(colorHex(0x9c7b33), cornerRadius = cr, style = Stroke(2.dp.toPx()))
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    LuText(tx, luFont(17f, Heavy), colorHex(0x2a1a08), maxLines = 3, minimumScaleFactor = 0.7f, align = TextAlign.Center)
                }
            }
        }
    }
}

/** The house a fling points at: the smallest angle between the swipe and the house direction. */
private fun aim(model: CritterModel, dx: Float, dy: Float, spots: List<Offset>, center: Offset): String? {
    val a = atan2(dy, dx)
    var best: Pair<String, Float>? = null
    model.houses.forEachIndexed { i, h ->
        val s = spots[i]
        val b = atan2(s.y - center.y, s.x - center.x)
        var diff = abs(a - b); if (diff > PI.toFloat()) diff = 2 * PI.toFloat() - diff
        if (best == null || diff < best!!.second) best = h.id to diff
    }
    return best?.first
}

private enum class HMark { plain, right, wrong }

private fun isTarget(model: CritterModel, id: String): HMark = when (val s = model.stage) {
    CStage.home -> if (id == model.critter.cls) HMark.right else HMark.plain
    is CStage.bounced -> if (id == s.id) HMark.wrong else HMark.plain
    CStage.walking -> if (id == model.critter.cls) HMark.right else HMark.plain
    else -> HMark.plain
}

/** A house at its spot: pops in when it opens, slides when the arc re-forms, tap to send. */
@Composable
private fun HouseSlot(model: CritterModel, hs: CHouse, at: Offset, size: Size, compact: Boolean, state: HMark) {
    val pos = remember { Animatable(at, Offset.VectorConverter) }
    val pop = remember { Animatable(0f) }
    LaunchedEffect(at) { if (pos.value != at) pos.animateTo(at, swiftSpring(0.5, 0.7)) }
    LaunchedEffect(Unit) { pop.animateTo(1f, swiftSpring(0.5, 0.7)) }
    val sz by animateFloatAsState(size.width, swiftSpring(0.5, 0.7), label = "hw")
    val szh by animateFloatAsState(size.height, swiftSpring(0.5, 0.7), label = "hh")
    Box(
        Modifier
            .layerPosition { pos.value }
            .size(sz.dp, szh.dp)
            .graphicsLayer {
                val p = pop.value
                val s = if (LudusMotion.reduced) 1f else 0.2f + 0.8f * p
                scaleX = s; scaleY = s
                alpha = p.coerceIn(0f, 1f)
            }
            .tap("${hs.title}. ${hs.feature}") { model.send(hs.id) }
            .testTag("critter.house.${hs.id}"),
    ) {
        HouseView(hs, state, compact, model.residents[hs.id])
    }
}

@Composable
private fun CritterSprite(model: CritterModel, basePos: Offset, baseScale: Float, drag: () -> Offset,
                          critterH: (Float) -> Unit, modifier: Modifier) {
    val pos = remember { Animatable(basePos, Offset.VectorConverter) }
    val sc = remember { Animatable(baseScale) }
    val beats = remember { Animatable(0f) }
    val lastStage = remember { arrayOf<CStage>(model.stage) }
    val st = model.stage
    LaunchedEffect(basePos, baseScale, st) {
        val changed = st != lastStage[0]
        val prev = lastStage[0]
        lastStage[0] = st
        val spec: AnimationSpec<Float> = when {
            !changed -> swiftSpring(0.5, 0.7)
            st is CStage.flying -> easeOut(0.45)
            st == CStage.home -> swiftSpring(0.3, 0.5)
            st is CStage.bounced -> swiftSpring(0.35, 0.45)
            st == CStage.walking -> easeInOut(0.9)
            else -> easeInOut(0.3)          // the next animal (`withAnimation(.easeInOut(0.3)) { serve() }`)
        }
        @Suppress("UNCHECKED_CAST")
        val ospec: AnimationSpec<Offset> = when {
            !changed -> swiftSpring(0.5, 0.7)
            st is CStage.flying -> easeOut(0.45)
            st == CStage.home -> swiftSpring(0.3, 0.5)
            st is CStage.bounced -> swiftSpring(0.35, 0.45)
            st == CStage.walking -> easeInOut(0.9)
            else -> easeInOut(0.3)
        }
        launch { pos.animateTo(basePos, ospec) }
        launch { sc.animateTo(baseScale, spec) }
        val b = if (st.isBounce) 1f else 0f
        if (beats.value != b) launch { beats.animateTo(b, spec) }
        if (prev is CStage.bounced && st == CStage.waiting) beats.snapTo(0f)
    }
    val cr = model.critter
    val hidden = model.mystery && st != CStage.home && st != CStage.walking
    val waiting = st == CStage.waiting
    val dens = LocalDensity.current.density
    Box(
        Modifier
            .layerPosition { pos.value + drag() * 0.6f }
            .graphicsLayer {
                val s = sc.value
                scaleX = s; scaleY = s
                rotationZ = if (waiting) drag().x / 12 else 0f
                if (!LudusMotion.reduced) translationX += 10 * sin(beats.value * PI.toFloat() * 2 * 3) * density
            }
            .then(modifier)
            .semantics { contentDescription = if (model.mystery) "Mystery animal: " + cr.clues.joinToString(", ") else cr.name }
            .testTag("critter.animal")
            .padding(20.dp),       // .contentShape(Rectangle().inset(by: -20))
    ) {
        Column(
            Modifier.onSizeChanged { critterH(it.height / dens) },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (hidden) {
                MysteryCrate(cr.clues)
            } else {
                // Face into the courtyard (mirrored), with a hard drop shadow.
                Box(Modifier.graphicsLayer { scaleX = -1f }) { CritterPicture(cr, 92f, shadow = true) }
                Box(
                    Modifier
                        .graphicsLayer { alpha = if (model.mystery) 1f else model.namesAlpha.toFloat() }
                        .drawBehind {
                            val r = CornerRadius(10.dp.toPx())
                            drawRoundRect(colorHex(0xfff6e0), cornerRadius = r)
                            drawRoundRect(colorHex(0x9c7b33), cornerRadius = r, style = Stroke(2.dp.toPx()))
                        }
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                ) {
                    LuText(cr.name.split(" ").joinToString(" ") { it.replaceFirstChar { ch -> ch.uppercase() } },
                        luSerif(20f, FontWeight.Black), colorHex(0x2a1a08))
                }
            }
        }
    }
}

/** SwiftUI `.hueRotation(.degrees(d))`: the standard hue-rotate colour matrix. */
private fun hueMatrix(deg: Double): ColorMatrix {
    val a = deg * PI / 180
    val c = cos(a).toFloat()
    val s = sin(a).toFloat()
    return ColorMatrix(floatArrayOf(
        0.213f + c * 0.787f - s * 0.213f, 0.715f - c * 0.715f - s * 0.715f, 0.072f - c * 0.072f + s * 0.928f, 0f, 0f,
        0.213f - c * 0.213f + s * 0.143f, 0.715f + c * 0.285f + s * 0.140f, 0.072f - c * 0.072f - s * 0.283f, 0f, 0f,
        0.213f - c * 0.213f - s * 0.787f, 0.715f - c * 0.715f + s * 0.715f, 0.072f + c * 0.928f + s * 0.072f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    ))
}

/** An animal's picture: its emoji (hue-shifted for look-alikes) or, with no emoji, its drawing. */
@Composable
private fun CritterPicture(critter: CCritter, size: Float, shadow: Boolean = false) {
    if (critter.emoji.isEmpty()) {
        PtCanvas(Modifier.size((size * 1.25f).dp, size.dp)) { sz ->
            if (shadow) {
                // .shadow(color: .black.opacity(0.25), radius: 0, y: 4): the drawing's silhouette, dropped 4.
                drawIntoCanvas { cv ->
                    cv.saveLayer(Rect(0f, 0f, sz.width, sz.height + 8), Paint().apply {
                        colorFilter = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0.25f, 0f)))
                    })
                    translate(0f, 4f) { drawCritterArt(critter.name, sz) }
                    cv.restore()
                }
            }
            drawCritterArt(critter.name, sz)
        }
    } else {
        val style = sysFont(size).let { if (shadow) it.shadow(Color.Black.opacity(0.25f), 0f, 0f, 4f, LocalDensity.current.density) else it }
        val hue = critter.hue
        LuText(critter.emoji, style, modifier = if (hue == 0.0) Modifier else Modifier.drawWithContent {
            drawIntoCanvas { cv ->
                cv.saveLayer(Rect(Offset.Zero, this.size), Paint().apply { colorFilter = ColorFilter.colorMatrix(hueMatrix(hue)) })
                drawContent()
                cv.restore()
            }
        })
    }
}

/** The mystery: a slatted crate with "?" and the clue chips. */
@Composable
private fun MysteryCrate(clues: List<String>) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.size(84.dp, 70.dp).drawBehind {
                val r = CornerRadius(8.dp.toPx())
                drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xc58b4e), colorHex(0x8a5528))), cornerRadius = r)
                val k = density
                val total = 3 * 3 * k + 2 * 10 * k
                for (i in 0 until 3) drawRect(colorHex(0x5a3416), Offset(0f, size.height / 2 - total / 2 + i * 13 * k), Size(size.width, 3 * k))
                drawRoundRect(colorHex(0x4a2a10), cornerRadius = r, style = Stroke(2.5f * k))
            },
            contentAlignment = Alignment.Center,
        ) {
            LuText("?", luSerif(46f, FontWeight.Black).shadow(Color.Black.opacity(0.4f), 0f, 0f, 2f, LocalDensity.current.density), colorHex(0xfff1d6))
        }
        Column(Modifier.widthIn(max = 190.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (k in clues) {
                Box(
                    Modifier
                        .drawBehind {
                            val r = CornerRadius(size.height / 2)
                            drawRoundRect(colorHex(0xfff6e0), cornerRadius = r)
                            drawRoundRect(colorHex(0x9c7b33), cornerRadius = r, style = Stroke(1.5f * density))
                        }
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                ) { LuText(k, luFont(13f, Heavy), colorHex(0x2a1a08), maxLines = 1, minimumScaleFactor = 0.7f) }
            }
        }
    }
}

/** A little Roman animal house: a pediment roof with the class's FEATURE, columns, an arched door
 *  (the last animal sorted in peeks out), the sign. */
@Composable
private fun HouseView(house: CHouse, state: HMark, compact: Boolean, resident: CCritter?) {
    val sc by animateFloatAsState(if (state == HMark.right) 1.08f else 1f, swiftSpring(0.3, 0.5), label = "house")
    val shape = RoundedCornerShape(8.dp)
    // iOS shadows what is drawn: the corners beside the roof are empty, so no shadow shows there.
    val roofHdp = if (compact) 26f else 30f
    val shadowShape = object : androidx.compose.ui.graphics.Shape {
        override fun createOutline(size: Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density): androidx.compose.ui.graphics.Outline {
            val k = density.density
            val rh = roofHdp * k
            val r = 8f * k
            val round = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, CornerRadius(r))) }
            val drawn = Path().apply {
                moveTo(-4f * k, rh); lineTo(size.width / 2, 0f); lineTo(size.width + 4f * k, rh); close()
                addRect(Rect(0f, rh, size.width, size.height))
            }
            val both = Path().apply { op(round, drawn, androidx.compose.ui.graphics.PathOperation.Intersect) }
            return androidx.compose.ui.graphics.Outline.Generic(both)
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { scaleX = sc; scaleY = sc }
            .answerMark(if (state == HMark.right) AnswerVerdict.right else (if (state == HMark.wrong) AnswerVerdict.wrong else null), (if (compact) 24 else 28).dp)
            .dropShadow(shadowShape, if (state == HMark.right) colorHex(Lu.mint).opacity(0.9f) else Color.Black.opacity(0.25f),
                (if (state == HMark.right) 14 else 3).dp, 0.dp, 3.dp),
    ) {
        Column(Modifier.fillMaxSize().graphicsLayer { clip = true; this.shape = shape }) {
            // roof
            val roofH = if (compact) 26f else 30f
            Box(Modifier.fillMaxWidth().height(roofH.dp), contentAlignment = Alignment.Center) {
                PtCanvas(Modifier.fillMaxSize()) { sz ->
                    val p = Path().apply { moveTo(-4f, sz.height); lineTo(sz.width / 2, 0f); lineTo(sz.width + 4, sz.height); close() }
                    drawPath(p, luShade(house.tint, -30))
                }
                val gh = if (compact) 18f else 20f
                Box(Modifier.size((if (compact) 26 else 30).dp, gh.dp).graphicsLayer { translationY = 4 * density }, contentAlignment = Alignment.Center) {
                    PtCanvas(Modifier.fillMaxSize()) { sz -> drawFeatureGlyph(house.id, sz) }
                    if (house.id == "other") LuText("?", luFont(gh * 0.95f), colorHex(0xfff1d6), Modifier.wrapContentSize(unbounded = true))
                }
            }
            // body
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                PtCanvas(Modifier.fillMaxSize()) { sz ->
                    drawRect(Brush.verticalGradient(listOf(colorHex(0xf6ead2), colorHex(0xe2d2b2)), 0f, sz.height), Offset.Zero, sz)
                    drawRect(colorHex(0xd2c19f), Offset(6f, 0f), Size(6f, sz.height))
                    drawRect(colorHex(0xd2c19f), Offset(sz.width - 12, 0f), Size(6f, sz.height))
                    val dw = if (compact) 34f else 40f
                    val dh = if (compact) 38f else 46f
                    val l = sz.width / 2 - dw / 2
                    val t = sz.height - dh
                    val door = Path().apply {
                        moveTo(l, sz.height); lineTo(l, t + dw / 2)
                        arcTo(Rect(l, t, l + dw, t + dw), 180f, 180f, false)
                        lineTo(l + dw, sz.height); close()
                    }
                    drawPath(door, colorHex(0x3a2414))
                }
                AnimatedContent(
                    targetState = resident,
                    contentKey = { it?.name },
                    transitionSpec = {
                        LudusMotion.enter(fadeIn(swiftSpring(0.4, 0.6)) + scaleIn(swiftSpring(0.4, 0.6), 0f)) togetherWith
                            LudusMotion.exit(fadeOut(swiftSpring(0.4, 0.6)) + scaleOut(swiftSpring(0.4, 0.6), 0f)) using androidx.compose.animation.SizeTransform(clip = false)
                    },
                    contentAlignment = Alignment.BottomCenter,
                    label = "resident",
                ) { r ->
                    if (r != null) Box(Modifier.padding(bottom = 2.dp)) { CritterPicture(r, if (compact) 24f else 28f) }
                }
            }
            // sign
            Column(
                Modifier.fillMaxWidth().drawBehind { drawRect(colorHex(house.tint)) }.padding(3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LuText(house.title, luFont(if (compact) 13f else 16f), Color.White, maxLines = 1, minimumScaleFactor = 0.75f)
                LuText(house.feature, luFont(13f, FontWeight.Bold), Color.White.opacity(0.92f), maxLines = 1, minimumScaleFactor = if (compact) 0.75f else 0.8f)
            }
        }
        // border
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            val lw = if (state == HMark.plain) 2f else 5f
            drawRoundRect(colorHex(if (state == HMark.right) Lu.mint else if (state == HMark.wrong) Lu.coral else 0x7a5a2a),
                Offset.Zero, sz, CornerRadius(8f), style = Stroke(lw))
        }
    }
}

/** The deciding feature, drawn small for the roof. */
private fun DrawScope.drawFeatureGlyph(id: String, s: Size) {
    val w = s.width
    val h = s.height
    val ink = colorHex(0xfff1d6)
    fun line(a: Offset, b: Offset, lw: Float = 1.6f) = drawLine(ink, a, b, lw)
    when (id) {
        "mammal" -> for (i in 0 until 6) {          // a tuft of fur
            val x = w * (0.15f + i * 0.14f)
            val p = Path().apply { moveTo(x, h * 0.95f); quadraticTo(x - w * 0.1f, h * 0.45f, x + w * 0.08f, h * 0.1f) }
            drawPath(p, ink, style = Stroke(1.8f, cap = StrokeCap.Round))
        }
        "bird" -> {                                  // a feather
            val p = Path().apply {
                moveTo(w * 0.15f, h * 0.95f)
                quadraticTo(w * 0.35f, h * 0.2f, w * 0.85f, h * 0.05f)
                quadraticTo(w * 0.8f, h * 0.75f, w * 0.15f, h * 0.95f)
            }
            drawPath(p, ink.opacity(0.9f))
            line(Offset(w * 0.1f, h), Offset(w * 0.8f, h * 0.12f), 1.2f)
        }
        "fish" -> for (i in 0 until 3) {             // three gill slits
            val x = w * (0.3f + i * 0.18f)
            val p = Path().apply { moveTo(x, h * 0.05f); quadraticTo(x + w * 0.16f, h * 0.5f, x, h * 0.95f) }
            drawPath(p, ink, style = Stroke(2f, cap = StrokeCap.Round))
        }
        "reptile" -> for (row in 0 until 2) for (i in 0 until 4) {   // overlapping scales
            val x = w * (0.08f + i * 0.22f) + (if (row == 1) w * 0.11f else 0f)
            val y = h * (0.15f + row * 0.42f)
            val r = w * 0.1f
            // addArc(0° → 180°, clockwise: false) = the lower half on screen
            drawArc(ink, 0f, 180f, false, Offset(x + w * 0.1f - r, y - r), Size(2 * r, 2 * r), style = Stroke(1.6f))
        }
        "amphibian" -> {                             // a drop: damp skin
            val p = Path().apply {
                moveTo(w * 0.5f, 0f)
                quadraticTo(w * 0.05f, h * 0.95f, w * 0.5f, h)
                quadraticTo(w * 0.95f, h * 0.95f, w * 0.5f, 0f)
            }
            drawPath(p, colorHex(0x9fd8f5))
            drawPath(p, ink, style = Stroke(1.2f))
        }
        "insect", "arachnid" -> {                    // body parts in a row, legs out from the middle one
            val parts = if (id == "insect") 3 else 2
            val pairs = if (id == "insect") 3 else 4
            val pw = w * (if (id == "insect") 0.2f else 0.28f)
            val x0 = w / 2 - pw * parts / 2
            for (i in 0 until parts) drawOval(ink, Offset(x0 + i * pw, h * 0.32f), Size(pw, h * 0.36f))
            val mid = if (id == "insect") x0 + pw * 1.5f else x0 + pw * 0.5f
            for (k in 0 until pairs) {
                val x = mid + (k - (pairs - 1) / 2f) * w * 0.09f
                line(Offset(x, h * 0.4f), Offset(x + (k - 1) * w * 0.06f, 0f))
                line(Offset(x, h * 0.6f), Offset(x + (k - 1) * w * 0.06f, h))
            }
        }
        else -> {}   // "?" is drawn by the text layer below
    }
}

/** Drawings for the animals with no emoji. All side-on, facing left. */
private fun DrawScope.drawCritterArt(name: String, s: Size) {
    val w = s.width
    val h = s.height
    fun p(x: Float, y: Float) = Offset(x * w, y * h)
    fun oval(x: Float, y: Float, ow: Float, oh: Float, col: Color) = drawOval(col, Offset(x * w, y * h), Size(ow * w, oh * h))
    fun eye(x: Float, y: Float, r: Float = 0.05f) {
        oval(x - r, y - r, 2 * r, 2 * r * w / h, Color.White)
        oval(x - r * 0.5f, y - r * 0.4f, r, r * w / h, Color.Black)
    }
    when (name) {
        "newt", "salamander", "axolotl" -> {
            val body = colorHex(if (name == "newt") 0x7a5a32 else if (name == "salamander") 0x1e1c1a else 0xf2a8b8)
            val tail = Path().apply {
                moveTo(0.6f * w, 0.48f * h); quadraticTo(0.85f * w, 0.36f * h, 1.0f * w, 0.5f * h)
                quadraticTo(0.85f * w, 0.62f * h, 0.6f * w, 0.66f * h); close()
            }
            drawPath(tail, body)
            for ((x, y) in listOf(0.28f to 0.62f, 0.38f to 0.62f, 0.56f to 0.62f, 0.66f to 0.62f)) {
                drawLine(body, p(x, y), p(x - 0.04f, y + 0.2f), 0.05f * h, StrokeCap.Round)
            }
            oval(0.22f, 0.42f, 0.5f, 0.26f, body)
            if (name == "newt") oval(0.26f, 0.56f, 0.42f, 0.1f, colorHex(0xf08a2a))
            oval(0.04f, 0.38f, 0.26f, 0.24f, body)
            if (name == "salamander") for ((x, y) in listOf(0.1f to 0.4f, 0.3f to 0.45f, 0.45f to 0.5f, 0.58f to 0.44f, 0.75f to 0.48f)) {
                oval(x, y, 0.08f, 0.09f, colorHex(0xf5c518))
            }
            if (name == "axolotl") {
                for (k in 0 until 3) {
                    val a = (k - 1) * 0.5 - 1.5
                    drawLine(colorHex(0xd8436a), p(0.22f, 0.42f), Offset(0.22f * w + cos(a).toFloat() * 0.2f * w, 0.42f * h + sin(a).toFloat() * 0.34f * h),
                        0.05f * h, StrokeCap.Round)
                }
                val smile = Path().apply { moveTo(0.06f * w, 0.53f * h); quadraticTo(0.1f * w, 0.6f * h, 0.16f * w, 0.55f * h) }
                drawPath(smile, colorHex(0x8a2a44), style = Stroke(1.5f))
            }
            eye(0.13f, 0.46f, 0.035f)
        }
        "platypus" -> {
            oval(0.68f, 0.46f, 0.32f, 0.18f, colorHex(0x4a3222))
            oval(0.2f, 0.34f, 0.6f, 0.38f, colorHex(0x7a5232))
            for (x in listOf(0.3f, 0.6f)) oval(x, 0.66f, 0.14f, 0.12f, colorHex(0x3a2a1e))
            oval(0.1f, 0.36f, 0.22f, 0.26f, colorHex(0x7a5232))
            drawRoundRect(colorHex(0x2c2a2a), Offset(0f, 0.42f * h), Size(0.18f * w, 0.14f * h), CornerRadius(0.06f * w, 0.06f * h))
            eye(0.2f, 0.44f, 0.03f)
        }
        "seahorse" -> {
            val col = colorHex(0xf0a040)
            val t = Path().apply {
                moveTo(0.52f * w, 0.62f * h); quadraticTo(0.4f * w, 0.86f * h, 0.62f * w, 0.92f * h)
                quadraticTo(0.76f * w, 0.95f * h, 0.74f * w, 0.8f * h)
                quadraticTo(0.72f * w, 0.72f * h, 0.66f * w, 0.76f * h)
            }
            drawPath(t, col, style = Stroke(0.07f * w, cap = StrokeCap.Round))
            oval(0.4f, 0.3f, 0.26f, 0.4f, col)
            oval(0.4f, 0.06f, 0.24f, 0.22f, col)
            drawRoundRect(col, Offset(0.2f * w, 0.13f * h), Size(0.24f * w, 0.07f * h), CornerRadius(4f))
            val fin = Path().apply { moveTo(0.66f * w, 0.36f * h); lineTo(0.8f * w, 0.42f * h); lineTo(0.66f * w, 0.52f * h); close() }
            drawPath(fin, colorHex(0xf7d080))
            for (i in 0 until 4) drawLine(colorHex(0xc07020), p(0.42f, 0.36f + i * 0.08f), p(0.64f, 0.36f + i * 0.08f), 1.2f)
            eye(0.5f, 0.15f, 0.035f)
        }
        "centipede" -> {
            val col = colorHex(0xb5452a)
            for (i in 0 until 9) {
                val x = 0.1f + i * 0.09f
                val y = 0.45f + sin(i * 0.8).toFloat() * 0.06f
                for (side in listOf(-1f, 1f)) drawLine(colorHex(0x6a2a1a), p(x + 0.04f, y + 0.06f), p(x + 0.02f, y + 0.06f + side * 0.2f), 1.6f)
                oval(x, y - 0.02f, 0.1f, 0.16f, col)
            }
            val a = Path().apply {
                moveTo(0.12f * w, 0.45f * h); quadraticTo(0.02f * w, 0.4f * h, 0f, 0.2f * h)
                moveTo(0.12f * w, 0.45f * h); quadraticTo(0.12f * w, 0.3f * h, 0.06f * w, 0.14f * h)
            }
            drawPath(a, colorHex(0x6a2a1a), style = Stroke(1.6f))
        }
        "tick" -> {
            val col = colorHex(0x5a2a1e)
            for (k in 0 until 4) for (side in listOf(-1f, 1f)) {
                val x = 0.34f + k * 0.08f
                val l = Path().apply {
                    moveTo(x * w, 0.5f * h)
                    quadraticTo((x + (k - 1.5f) * 0.06f) * w, (0.5f + side * 0.3f) * h, (x + (k - 1.5f) * 0.1f) * w, (0.5f + side * 0.36f) * h)
                }
                drawPath(l, col, style = Stroke(2f))
            }
            oval(0.36f, 0.26f, 0.44f, 0.48f, colorHex(0x7a3a26))
            oval(0.44f, 0.32f, 0.26f, 0.22f, colorHex(0x3a1e16))
            oval(0.24f, 0.4f, 0.14f, 0.2f, col)
        }
        else -> {}
    }
}

/** The wooden cart the animals arrive on (150 × 70, centred on the modifier's position). */
@Composable
private fun CartView(modifier: Modifier) {
    PtCanvas(modifier.size(150.dp, 70.dp)) {
        drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xb07a45), colorHex(0x7a4a22)), 12f, 42f), Offset(0f, 12f), Size(150f, 30f), CornerRadius(6f))
        val total = 5 * 2f + 4 * 22f
        for (i in 0 until 5) drawRect(colorHex(0x5a3416), Offset(75 - total / 2 + i * 24f, 27f - 13), Size(2f, 26f))
        for (x in listOf(75f - 52, 75f + 52)) {
            drawCircle(colorHex(0x4a2a10), 17f, Offset(x, 51f), style = Stroke(6f))
            drawCircle(colorHex(0x4a2a10), 4f, Offset(x, 51f))
        }
    }
}

/** The menagerie courtyard: sand, a mosaic, a wall with Vesuvius peeking over and doves on it,
 *  potted palms and bay trees, a fountain basin, a hay pile, a keeper's bucket. */
@Composable
private fun Courtyard(paused: Boolean) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        val measurer = rememberTextMeasurer()
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            drawRect(Brush.verticalGradient(listOf(colorHex(0x9fd3ee), colorHex(0xd9eef5)), 0f, h / 2), Offset.Zero, sz)
        }
        VesMountain(Modifier.position(w * 0.62f, h * 0.13f).size((w * 0.7f).dp, (h * 0.14f).dp), smoke = true, tint = 0x8a7c88, paused = paused)
        PtCanvas(Modifier.fillMaxSize()) {
            // cypresses behind the wall
            for (i in 0 until 4) {
                val ch = 56f + (i % 2) * 14
                val cx = w * (0.08f + i * 0.1f)
                val cy = h * 0.17f - (i % 2) * 6
                drawRoundRect(colorHex(0x3e6b3a), Offset(cx - 7, cy - ch / 2), Size(14f, ch), CornerRadius(7f))
            }
            // courtyard wall
            drawRect(Brush.verticalGradient(listOf(colorHex(0xd99b6c), colorHex(0xb9784a)), h * 0.18f, h * 0.28f), Offset(0f, h * 0.18f), Size(w, h * 0.1f))
            drawRect(colorHex(0x8a4a2a), Offset(0f, h * 0.18f - 3), Size(w, 6f))
            // arched niches along the wall
            val gap = w / 9
            val total = 5 * 26f + 4 * gap
            for (i in 0 until 5) drawRoundRect(colorHex(0x9a5a34).opacity(0.55f), Offset(w / 2 - total / 2 + i * (26 + gap), h * 0.235f - h * 0.03f),
                Size(26f, h * 0.06f), CornerRadius(14f))
            // doves on the wall top
            for (i in 0 until 3) {
                val at = Offset(w * (0.2f + i * 0.31f), h * 0.18f - 9)
                scale(if (i == 1) -1f else 1f, 1f, pivot = at) { drawTextPt(measurer, "🕊️", sysFont(16f), at) }
            }
            // sand
            drawRect(Brush.verticalGradient(listOf(colorHex(0xf0d9a8), colorHex(0xe2c48a)), h * 0.28f, h * 1.01f), Offset(0f, h * 0.645f - h * 0.365f), Size(w, h * 0.73f))
            // circular mosaic in the middle
            val mc = Offset(w / 2, h * 0.72f)
            scale(1f, 0.55f, pivot = mc) {
                drawCircle(colorHex(0x2f5d8a).opacity(0.5f), w * 0.31f, mc, style = Stroke(10f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 5f))))
                drawCircle(colorHex(0xb5523b).opacity(0.45f), w * 0.24f, mc, style = Stroke(6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))))
            }
            // fountain basin, middle of the courtyard
            val fc = Offset(w / 2, h * 0.43f)
            drawOval(colorHex(0xcfc3aa), Offset(fc.x - 48, fc.y - 17), Size(96f, 34f))
            drawOval(colorHex(0x6fb6dc), Offset(fc.x - 40, fc.y - 2 - 12), Size(80f, 24f))
            drawRoundRect(colorHex(0xe6dcc7), Offset(fc.x - 5, fc.y - 16 - 13), Size(10f, 26f), CornerRadius(5f))
            drawCircle(Color.White.opacity(0.75f), 7f, Offset(fc.x, fc.y - 30))
            // potted palms in the corners, bay trees by the wall
            fun pot(cx: Float, top: Float, pw: Float, ph: Float, hex: Int) {
                val p = Path().apply {
                    moveTo(cx - pw / 2, top); lineTo(cx + pw / 2, top); lineTo(cx + pw / 2 - pw * 0.18f, top + ph); lineTo(cx - pw / 2 + pw * 0.18f, top + ph); close()
                }
                drawPath(p, colorHex(hex))
            }
            for (x in listOf(0.07f, 0.93f)) {
                val cx = w * x
                val cy = h * 0.9f
                // VStack(spacing: -6) { 🌴 (44) ; pot 34×26 } centred at (cx, cy)
                val eh = 44 * 1.2f
                val top = cy - (eh + 26 - 6) / 2
                drawTextPt(measurer, "🌴", sysFont(44f), Offset(cx, top + eh / 2))
                pot(cx, top + eh - 6, 34f, 26f, 0xb5523b)
            }
            // (out by the wall's ends: at 0.3 / 0.7 they poked through the intro's "Critter Sort")
            for (x in listOf(0.12f, 0.88f)) {
                val cx = w * x
                val cy = h * 0.315f
                val eh = 26 * 1.2f
                val top = cy - (eh + 14 - 4) / 2
                drawTextPt(measurer, "🌳", sysFont(26f), Offset(cx, top + eh / 2))
                pot(cx, top + eh - 4, 20f, 14f, 0xa04a34)
            }
            // a hay pile and the keeper's bucket
            drawTextPt(measurer, "🌾", sysFont(22f), Offset(w * 0.2f, h * 0.965f))
            drawTextPt(measurer, "🪣", sysFont(20f), Offset(w * 0.8f, h * 0.965f))
            // footprints
            for (i in 0 until 6) drawTextPt(measurer, "🐾", sysFont(14f), Offset(w * (0.2f + i * 0.12f), h * (0.95f - (i % 2) * 0.02f)), alpha = 0.18f)
        }
    }
}

private fun Modifier.androidx_onPlaced(holder: Array<androidx.compose.ui.layout.LayoutCoordinates?>): Modifier =
    this.then(Modifier.onGloballyPositioned { holder[0] = it })
