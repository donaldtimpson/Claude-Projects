package com.timpsonlyceum.ludus.games.library

import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.dicePick
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.GameSpec
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.LibraryVoice
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.layerPosition
import com.timpsonlyceum.ludus.core.linear
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.luShade
import com.timpsonlyceum.ludus.core.measureTextPt
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.rememberGameTime
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.LibraryBurst
import com.timpsonlyceum.ludus.kit.LibrarySpeakerButton
import com.timpsonlyceum.ludus.kit.libHash
import com.timpsonlyceum.ludus.kit.libMarked
import com.timpsonlyceum.ludus.kit.libraryShake
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// MARK: - Minerva's Owl  (Word Wizards · aim & swoop, parts of speech in a real sentence) — MinervaOwlView.swift
//
// Night over Minerva's temple. A sentence flutters past as a line of moths, one word on each. The owl
// on the olive branch is told which KIND of word to catch ("Catch the verb."). Pull the owl back like
// a slingshot, aim the dotted line at the right moth and let go — she swoops and snatches it. A wrong
// moth makes her spit it out, hoot why, and then swoop for the right one herself. Tapping a moth says
// its word; while the game is easy (d < 3.2) a SECOND tap on it sends the owl. Articles and most terms
// follow Harvey's English Grammar.

private class OPart(val tag: Char, val name: String, val kid: String, val hint: String, val icon: String)

private val oParts: Map<Char, OPart> = mapOf(
    'n' to OPart('n', "NOUN", "naming word", "a person, place or thing", "🧸"),
    'v' to OPart('v', "VERB", "doing word", "an action, or a being word like *is*", "🏃"),
    'a' to OPart('a', "ADJECTIVE", "describing word", "what kind, which, how many — *a*, *an*, *the* too", "🌈"),
    'r' to OPart('r', "ADVERB", "how / when / where word", "tells how, when or where", "⏱️"),
    'p' to OPart('p', "PRONOUN", "stand-in word", "takes a noun's place: *he*, *she*, *it*, *we*", "👉"),
    'e' to OPart('e', "PREPOSITION", "link word", "links a noun to the rest: *in*, *on*, *for*, *about*", "📦"),
    'c' to OPart('c', "CONJUNCTION", "joining word", "joins words or ideas: *and*, *but*, *or*", "🔗"),
    'i' to OPart('i', "INTERJECTION", "feeling word", "a burst of feeling: *Wow!* *Ouch!*", "❗"),
    's' to OPart('s', "SUBJECT", "who-or-what word", "who or what the sentence is about", "🎯"),
    'o' to OPart('o', "OBJECT", "receiving word", "who or what gets the action", "🎁"),
    'k' to OPart('k', "PREDICATE NOUN", "renaming word", "after *is* / *was* / *became* — renames the subject", "🪪"),
    'j' to OPart('j', "PREDICATE ADJECTIVE", "describes the subject", "after *is* / *seems* / *looks* — describes the subject", "🎨"),
    'g' to OPart('g', "INDIRECT OBJECT", "to-whom word", "to or for whom, *to* understood: gave (to) *him* a kite", "📬"),
    't' to OPart('t', "PARTICIPLE", "verb that describes", "a verb form describing a noun: the *broken* cup", "🧩"),
    'u' to OPart('u', "PARTICIPIAL NOUN", "-ing naming word", "an -ing word naming an action: I like *skating*", "⛸️"),
    'f' to OPart('f', "INFINITIVE", "to + verb", "to + a verb, asserting nothing: *to swim*", "🏹"),
)

private val oTiers: List<List<Char>> = listOf(listOf('n', 'v'), listOf('a'), listOf('r'), listOf('p', 'e'), listOf('c', 'i'), listOf('s', 'o'), listOf('k', 'j', 'g'), listOf('t', 'u', 'f'))
private val oTierStarts: List<Double> = listOf(1.0, 2.3, 3.5, 4.6, 5.8, 7.2, 8.0, 8.8)
/** Sentence jobs (not parts of speech): a wrong catch is explained by its job first. */
private val oRoles: List<Char> = listOf('s', 'o', 'g', 'k', 'j', 'f', 'u', 't')
private val oAdvancedTags: Set<Char> = setOf('k', 'j', 'g', 't', 'u', 'f')

private data class OToken(val raw: String, val tags: Set<Char>) {
    val text: String get() = raw.replace("_", " ")
    val bare: String get() = text.filter { it.isLetter() || it == '\'' || it == ' ' }
}

/** "The|d dog|ns runs.|v" — each word with its tags. An article (d) is also an adjective (a). */
private fun oParse(s: String): List<OToken> = s.split(" ").filter { it.isNotEmpty() }.map { part ->
    val bits = part.split("|", limit = 2)
    val tags = (if (bits.size > 1) bits[1].toSet() else emptySet()).toMutableSet()
    if ('d' in tags) tags.add('a')
    OToken(bits[0], tags)
}

private val oSentences: List<List<OToken>> = listOf(
    "The|d dog|ns runs.|v", "The|d cat|ns naps.|v", "Birds|ns sing.|v", "Fish|ns swim.|v",
    "The|d baby|ns cries.|v", "A|d frog|ns jumps.|v", "The|d sun|ns shines.|v", "Ducks|ns quack.|v",
    "The|d bell|ns rings.|v", "Bees|ns buzz.|v", "Lions|ns roar.|v", "Mom|ns bakes|v bread.|no",
    "Sam|ns reads|v books.|no", "Dogs|ns dig|v holes.|no", "Cows|ns eat|v grass.|no", "Tom|ns kicks|v the|d ball.|no",
    "The|d big|a dog|ns barks.|v", "A|d red|a kite|ns flies.|v", "The|d tiny|a ant|ns works.|v",
    "Sam|ns has|v a|d green|a hat.|no", "The|d soup|ns is|v hot.|aj", "Three|a ducks|ns swim.|v",
    "The|d fluffy|a cat|ns purrs.|v", "Tall|a trees|ns sway.|v", "The|d hungry|a bear|ns ate|v honey.|no",
    "Kim|ns found|v a|d shiny|a shell.|no",
    "The|d snail|ns moves|v slowly.|r", "Dogs|ns bark|v loudly.|r", "We|ps ate|v lunch|no early.|r",
    "The|d baby|ns sleeps|v quietly.|r", "She|ps sings|v sweetly.|r", "The|d rabbit|ns hopped|v away.|r",
    "Tom|ns always|r eats|v carrots.|no", "The|d fox|ns ran|v very|r fast.|r", "The|d old|a dog|ns slept|v peacefully.|r",
    "Yesterday|r we|ps visited|v Grandma.|no", "The|d team|ns played|v well.|r",
    "She|ps hid|v under|e the|d bed.|n", "He|ps sat|v on|e the|d bench.|n", "They|ps swam|v in|e the|d lake.|n",
    "The|d cat|ns slept|v under|e a|d warm|a blanket.|n", "It|ps rolled|v down|e the|d hill.|n",
    "We|ps walked|v to|e school|n together.|r", "I|ps put|v the|d book|no on|e the|d shelf.|n",
    "The|d bird|ns flew|v over|e the|d wall.|n", "After|e lunch,|n we|ps played|v outside.|r",
    "Mia|ns helped|v him.|po", "Dad|ns called|v us|po for|e dinner.|n", "The|d puppy|ns followed|v them|po everywhere.|r",
    "The|d keys|ns are|v behind|e the|d door.|n",
    "Cats|ns and|c dogs|ns play.|v", "I|ps wanted|v cake,|no but|c we|ps had|v pie.|no",
    "Wow,|i the|d cake|ns is|v huge!|aj", "Oops!|i The|d milk|ns spilled.|v", "Hooray!|i We|ps won!|v",
    "Ouch!|i It|ps hurt.|v", "Do|v you|ps want|v tea|no or|c juice?|no",
    "We|ps stayed|v inside|r because|c it|ps rained.|v", "Sam|ns ran,|v but|c he|ps missed|v the|d bus.|no",
    "Hey,|i wait|v for|e me!|p", "The|d sky|ns was|v gray|aj and|c cold.|aj", "Lena|ns sang|v and|c danced.|v",
    "The|d tall|a girl|ns kicked|v the|d red|a ball.|no",
    "A|d clever|a crow|ns dropped|v pebbles|no into|e the|d jar.|n",
    "The|d brave|a knight|ns rescued|v the|d frightened|at dragon.|no",
    "The|d old|a sailor|ns told|v stories|no about|e the|d sea.|n",
    "Marcus|ns carefully|r carried|v the|d heavy|a scroll|no to|e the|d library.|n",
    "Under|e the|d bridge,|n a|d grumpy|a troll|ns counted|v coins.|no",
    "The|d children|ns quickly|r cleaned|v the|d messy|a classroom.|no",
    "After|e the|d storm,|n the|d farmers|ns repaired|v the|d broken|at fence.|no",
    "Julia|ns wrote|v a|d long|a letter|no to|e Cicero.|n",
    "The|d curious|a students|ns asked|v many|a questions.|no",
    "Suddenly,|r the|d little|a mouse|ns squeaked|v loudly.|r",
    "Wow!|i The|d ancient|a temple|ns has|v forty|a columns.|no",
    "We|ps fish|v in|e the|d river.|n", "The|d fish|ns swam|v away.|r",
    "Light|v the|d candle.|no", "The|d light|ns is|v bright.|aj",
    "Paint|v the|d fence|no white.|a", "The|d paint|ns is|v wet.|aj",
    "She|ps runs|v fast.|r", "The|d fast|a car|ns zoomed|v past.|r",
    "We|ps worked|v hard.|r", "The|d hard|a rock|ns cracked.|v",
    "The|d hungry|a owl|ns quietly|r watched|v the|d dark|a field.|no",
    "Before|e sunrise,|n the|d busy|a baker|ns sold|v warm|a bread|no and|c sweet|a figs.|no",
).map(::oParse)

private val oAdvanced: List<List<OToken>> = listOf(
    "Leo|ns is|v a|d brave|a lion.|nk", "Whales|ns are|v mammals.|nk", "Marcus|ns became|v a|d soldier.|nk",
    "She|ps was|v the|d winner.|nk", "Rome|ns is|v an|d old|a city.|nk", "The|d old|a dog|ns is|v a|d hero.|nk",
    "Rome|ns was|v once|r a|d village.|nk", "The|d owl|ns is|v a|d symbol|nk of|e wisdom.|n",
    "The|d soup|ns tastes|v salty.|aj", "The|d sky|ns looks|v stormy.|aj", "The|d bread|ns smells|v fresh.|aj",
    "The|d twins|ns seem|v tired.|aj", "The|d water|ns grew|v cold.|aj", "The|d road|ns was|v long|aj and|c dusty.|aj",
    "Grandma|ns gave|v me|pg a|d kite.|no", "Julia|ns sent|v Cicero|ng a|d letter.|no",
    "The|d teacher|ns showed|v us|pg a|d map.|no", "Dad|ns told|v the|d children|ng a|d story.|no",
    "The|d baker|ns handed|v Tom|ng a|d warm|a roll.|no", "Mia|ns bought|v him|pg a|d drum.|no",
    "The|d queen|ns gave|v the|d sailors|ng gold.|no", "The|d owl|ns brought|v Minerva|ng a|d moth.|no",
    "The|d broken|at cup|ns lay|v on|e the|d floor.|n", "A|d rippling|at stream|ns flows|v by|e the|d cottage.|n",
    "The|d children|ns ran|v off,|r shouting|t with|e joy.|n", "Having_eaten,|t the|d dog|ns slept|v by|e the|d fire.|n",
    "The|d laughing|at baby|ns grabbed|v the|d spoon.|no", "The|d girl|ns waved,|v smiling|t at|e us.|p",
    "The|d frightened|at deer|ns ran|v away.|r", "Barking|at dogs|ns woke|v the|d baby.|no",
    "Swimming|us is|v good|a exercise.|nk", "Reading|us improves|v the|d mind.|no", "I|ps like|v skating.|uo",
    "He|ps grew|v tired|aj of|e waiting.|u", "Mom|ns enjoys|v baking|uo bread.|n", "Painting|us the|d fence|n took|v hours.|no",
    "We|ps want|v to_swim.|fo", "To_love|fs is|v to_obey.|f", "Marcus|ns stopped|v to_rest.|f",
    "Ships|ns need|v wind|no to_sail.|f", "Julia|ns loves|v to_paint.|fo", "Leo|ns ran|v to_catch|f the|d bus.|no",
).map(::oParse)

// MARK: - Model

private class OwlModel : ArcadeModel(GameID.minervaOwl.rawValue) {
    var tokens by mutableStateOf<List<OToken>>(emptyList())
    var target by mutableStateOf('n')
    var need by mutableIntStateOf(1)
    var caught by mutableStateOf<Set<Int>>(emptySet())
    var roundID by mutableIntStateOf(0)
    var owlAt by mutableStateOf<Offset?>(null)
    var carrying by mutableStateOf<Int?>(null)
    var spat by mutableStateOf<Int?>(null)
    var glow by mutableStateOf<Int?>(null)
    var lesson by mutableStateOf<String?>(null)
    var busy by mutableStateOf(false)
    var deadline by mutableStateOf<Double?>(null)
    var roundPatience by mutableStateOf(0.0)
    var dawnWaiting by mutableStateOf(false)
    var hoot by mutableIntStateOf(0)

    /** Moth centres in the play area, written by the view on every drawn frame. */
    var centers: List<Offset> = emptyList()
    var perch = Offset.Zero
    fun track(live: List<Offset>, perch: Offset) { if (live.size == tokens.size) centers = live; this.perch = perch }
    private var gen = 0
    private var recent: List<Int> = emptyList()

    init { if (LudusDebug.has("LUDUS_SELFCHECK")) LudusDice.quietly { oSelfCheck() } }

    /** About 75 s a level: 8 at I, then 10. */
    override fun perLevel(level: Int): Int = if (level == 1) 8 else 10

    val part: OPart get() = oParts[target]!!
    val tapFlies: Boolean get() = d < 3.2
    val showAimTarget: Boolean get() = d < 4
    val bob: Float get() = ramp(3.0, 10.0, to = 9.0).toFloat()
    val drift: Float get() = ramp(0.0, 22.0, from = 3.5, to = 9.0).toFloat()
    val targets: List<Int> get() = tokens.indices.filter { target in tokens[it].tags }
    val done: Boolean get() = caught.intersect(targets.toSet()).size >= need

    override fun onBegin() { recent = emptyList(); next() }

    private fun next() {
        gen += 1
        val tags = oTiers[tier(oTierStarts)]
        val want = tags.dicePick()!!
        val maxLen = rampInt(3, 10, from = 1.0, to = 8.0)
        val all = oSentences + oAdvanced
        val source = if (want in oAdvancedTags) all.indices.toList() else oSentences.indices.toList()
        var pool = source.filter { i -> all[i].any { want in it.tags } && all[i].size <= maxLen && i !in recent }
        if (pool.isEmpty()) pool = source.filter { i -> all[i].any { want in it.tags } }
        val long = pool.filter { all[it].size >= maxLen - 3 }
        val pick = (if (long.isEmpty() || LudusDice.unit() < 0.3) pool else long).dicePick()!!
        recent = (recent + pick).takeLast(8)
        tokens = all[pick]
        target = want
        val count = tokens.count { want in it.tags }
        need = if (count > 1 && chance(0.7, from = 3.0, to = 7.0)) count else 1
        caught = emptySet(); carrying = null; spat = null; glow = null; lesson = null; owlAt = null; busy = false
        roundID += 1
        val kindStart = oTierStarts[oTiers.indexOfFirst { want in it }.let { if (it < 0) 0 else it }]
        val fresh = want in oAdvancedTags && d < kindStart + 1.5
        val p = if (d < 6.4 || fresh) 0.0 else paced(ramp(20.0, 8.0, from = 6.4, to = 10.0))
        roundPatience = p
        deadline = null
        dawnWaiting = p > 0
        val g = gen
        LibraryVoice.say(cueLine) {
            if (gen != g) return@say
            cuedFor = g
            if (p <= 0 || phase != Phase.playing || done || lesson != null) return@say
            startDawn(p)
        }
    }

    private fun startDawn(p: Double) {
        dawnWaiting = false
        deadline = Main.now() + p
        val g = gen
        Main.after(p) {
            if (gen != g || phase != Phase.playing || busy || done) return@after
            timedOut()
        }
    }

    /** What to catch, then the sentence: "Catch the verb. The dog runs." */
    val cueLine: String
        get() {
            val sentence = tokens.joinToString(" ") { it.text }
            val extra = if (twoClauses) " One in each clause." else ""
            return "Catch ${if (need > 1) "every" else "the"} ${part.name.lowercase()}.$extra $sentence"
        }

    val twoClauses: Boolean
        get() {
            if (need <= 1 || !(target == 's' || target == 'o')) return false
            val at = targets
            val a = at.firstOrNull() ?: return false
            val b = at.lastOrNull() ?: return false
            if (a >= b) return false
            return tokens.subList(a + 1, b).any { 'v' in it.tags }
        }

    val hintLine: String
        get() {
            if (need <= 1 || !(target == 's' || target == 'o')) return part.hint
            if (twoClauses) return "two clauses — each has its own ${part.name.lowercase()}"
            return if (target == 's') "two who-or-whats, joined by *and* / *or*" else "two who-or-whats get the action"
        }

    fun sayCue() = LibraryVoice.say(cueLine)

    private fun later(t: Double, step: (OwlModel) -> Unit) {
        val g = gen
        Main.after(t) { if (gen == g && phase == Phase.playing) step(this) }
    }

    /** The owl flies to `point`; if `moth` is set she snatches it there. */
    fun launch(moth: Int?, toward: Offset) {
        if (phase != Phase.playing || busy) return
        busy = true
        spat = null
        Sfx.play(SfxKind.whoosh)
        Haptics.tap(0.4)
        owlAt = toward
        later(0.42) { m ->
            if (moth != null) m.snatch(moth) else { m.owlAt = null; m.later(0.45) { it.busy = false } }
        }
    }

    private fun snatch(i: Int) {
        if (target in tokens[i].tags && i !in caught) {
            carrying = i
            caught = caught + i
            Sfx.play(SfxKind.pop)
            hit()
            owlAt = null
            later(0.5) { m ->
                m.carrying = null
                Sfx.play(SfxKind.chomp, 0.6f)
                if (m.done) { m.deadline = null; m.later(0.6) { it.next() } } else m.busy = false
            }
        } else {
            spat = i
            hoot += 1
            deadline = null; dawnWaiting = false
            val l = whyNot(tokens[i])
            lesson = l
            miss(delay = 2.8)
            LibraryVoice.say("Hoo? " + l.replace("*", ""), rate = 0.46f)
            owlAt = null
            later(0.9) { it.reveal() }
        }
    }

    private fun whyNot(t: OToken): String {
        fun named(p: OPart): String {
            if (p.tag == 's' || p.tag == 'o') return "the ${p.name}"
            return (if ("AEIOU".contains(p.name.firstOrNull() ?: 'x')) "an " else "a ") + p.name
        }
        if (target in oRoles) {
            val r = oRoles.firstOrNull { it in t.tags }
            val p = r?.let { oParts[it] }
            if (p != null) return "*${t.bare}* is ${named(p)} — ${p.hint}"
            if (target == 's' || target == 'o') return "*${t.bare}* isn't ${named(part)} — ${part.hint}"
        }
        if ('d' in t.tags) return "*${t.bare}* is an article — an adjective, not ${named(part)}"
        val order = listOf('n', 'p', 'v', 'a', 'r', 'e', 'c', 'i')
        val r = order.firstOrNull { it in t.tags }
        val p = r?.let { oParts[it] }
        if (p != null) return "*${t.bare}* is ${named(p)} — ${p.hint}"
        return "*${t.bare}* isn't ${named(part)}"
    }

    private fun timedOut() {
        deadline = null
        busy = true
        lesson = "Dawn! The ${part.name.lowercase()} flew off"
        miss(reason = "The sun came up!", delay = 2.6)
        later(0.4) { it.reveal() }
    }

    /** Show the right moth, then swoop for it (no points). */
    private fun reveal() {
        val right = targets.firstOrNull { it !in caught }
        if (right == null) { next(); return }
        busy = true
        glow = right
        later(1.1) { m ->
            if (right !in m.centers.indices) { m.next(); return@later }
            Sfx.play(SfxKind.whoosh)
            m.owlAt = m.centers[right]
            m.later(0.42) { m2 ->
                m2.carrying = right
                m2.caught = m2.caught + right
                m2.owlAt = null
                m2.later(0.6) { m3 ->
                    m3.carrying = null; m3.glow = null
                    if (m3.dying) return@later
                    m3.lesson = null
                    if (m3.done) m3.next() else m3.busy = false
                }
            }
        }
    }

    private var cuedFor = -1
    override val botReady: Boolean get() = cuedFor == gen
    override fun botAct(correct: Boolean) {
        if (busy || centers.size != tokens.size) return
        val open = targets.filter { it !in caught }
        val wrong = tokens.indices.filter { target !in tokens[it].tags }
        val i = (if (correct || wrong.isEmpty()) open.botPick() else wrong.botPick()) ?: return
        launch(i, centers[i])
    }
}

private fun oSelfCheck() {
    val problems = ArrayList<String>()
    val copulas = setOf("is", "are", "was", "were", "became", "become", "seem", "seems", "looks", "tastes", "smells", "feels", "felt", "grew")
    val participles = setOf("broken", "frightened", "having eaten")
    (oSentences + oAdvanced).forEachIndexed { k, s ->
        val advanced = k >= oSentences.size
        val line = s.joinToString(" ") { it.text }
        val words = s.map { it.bare.lowercase() }
        for (t in s) if (t.tags.isEmpty()) problems.add("untagged ${t.text} in $line")
        for (t in s) if ('s' in t.tags && t.tags.intersect(setOf('n', 'p', 'u', 'f')).isEmpty()) problems.add("subject ${t.text}")
        for (t in s) if ('o' in t.tags && t.tags.intersect(setOf('n', 'p', 'u', 'f')).isEmpty()) problems.add("object ${t.text}")
        for (t in s) if (t.bare.lowercase() in listOf("the", "a", "an") && t.tags != setOf('d', 'a')) problems.add("article ${t.text}")
        for (t in s) if ('d' in t.tags && t.bare.lowercase() !in listOf("the", "a", "an")) problems.add("not an article ${t.text}")
        for (t in s) if (t.bare.lowercase() in listOf("my", "his", "her", "your", "their", "our", "its")) problems.add("possessive ${t.text}")
        if (s.none { 'v' in it.tags }) problems.add("no verb: $line")
        s.forEachIndexed { i, t ->
            if ('k' in t.tags || 'j' in t.tags) {
                if (words.subList(0, i).none { it in copulas }) problems.add("no copula before ${t.text}: $line")
                if ('k' in t.tags && t.tags.intersect(setOf('n', 'p')).isEmpty()) problems.add("pred noun ${t.text}")
                if ('j' in t.tags && 'a' !in t.tags) problems.add("pred adj ${t.text}")
            }
            if ('g' in t.tags) {
                if (s.subList(i + 1, s.size).none { 'o' in it.tags }) problems.add("indirect object without object: $line")
                if (t.tags.intersect(setOf('n', 'p')).isEmpty()) problems.add("indirect ${t.text}")
            }
        }
        for (t in s) if ('f' in t.tags && !t.raw.lowercase().startsWith("to_")) problems.add("infinitive ${t.text}")
        for (t in s) if ('u' in t.tags && !t.bare.lowercase().endsWith("ing")) problems.add("participial noun ${t.text}")
        for (t in s) if ('t' in t.tags && !t.bare.lowercase().endsWith("ing") && t.bare.lowercase() !in participles) problems.add("participle ${t.text}")
        for (t in s) if (t.raw.contains("_") && t.tags.intersect(setOf('f', 't')).isEmpty()) problems.add("joined ${t.text}")
        if (!advanced && s.any { it.tags.intersect(setOf('g', 'u', 'f')).isNotEmpty() }) problems.add("verbal/indirect in plain set: $line")
        for (t in s) {
            val pos = t.tags.intersect(setOf('n', 'p', 'v', 'r', 'e', 'c', 'i'))
            if (pos.size > 1) problems.add("two parts ${t.text}")
            if (pos.isEmpty() && t.tags.intersect(setOf('a', 't', 'u', 'f')).isEmpty()) problems.add("no part ${t.text}")
        }
    }
    oTiers.forEachIndexed { n, tier ->
        val pool = if (oAdvancedTags.containsAll(tier)) oSentences + oAdvanced else oSentences
        for (tag in tier) {
            val have = pool.count { s -> s.any { tag in it.tags } }
            if (have < (if (n >= 6) 4 else 1)) problems.add("only $have sentences for $tag")
        }
    }
    LudusDebug.log("OWL SELFCHECK: ${if (problems.isEmpty()) "OK" else problems.joinToString(" | ")}")
}

// MARK: - Views

@Composable
fun MinervaOwlView(onClose: () -> Unit) {
    val model = remember { OwlModel() }
    ArcadeShell(
        model,
        GameID.minervaOwl.spec ?: GameSpec("Minerva's Owl", "", "", GameID.minervaOwl),
        accent = 0x9fc6ff,
        onClose = { LibraryVoice.stop(); onClose() },
        backdrop = { OwlNight() },
    ) { OwlPlay(model) }
    DisposableEffect(Unit) { onDispose { LibraryVoice.stop() } }
}

/** The night sky over Minerva's temple: stars, the moon, the temple roofline. Drawn once. */
@Composable
private fun OwlNight() {
    PtCanvas(Modifier.fillMaxSize()) { sz ->
        val w = sz.width
        val h = sz.height
        drawRect(Brush.verticalGradient(listOf(colorHex(0x0b1030), colorHex(0x1b2456), colorHex(0x3a3a72)), 0f, h))
        for (i in 0 until 90) {
            val x = libHash(i, 1) * w
            val y = libHash(i, 2) * h * 0.75f
            val r = 0.6f + libHash(i, 3) * 1.6f
            drawCircle(Color.White.opacity(0.35f + libHash(i, 4) * 0.6f), r, Offset(x, y))
        }
        val moon = Offset(w * 0.84f, h * 0.64f)
        drawCircle(Brush.radialGradient(0f to colorHex(0xfff2b0).opacity(0.7f), 0.55f to colorHex(0xfff2b0).opacity(0.3f), 1f to colorHex(0xfff2b0).opacity(0f), center = moon, radius = 37f + 30f), 67f, moon)
        drawCircle(Brush.radialGradient(0f to colorHex(0xfffbe6), 4f / 40f to colorHex(0xfffbe6), 1f to colorHex(0xf1e2a8), center = moon, radius = 40f), 37f, moon)
        drawPath(owlTemple(Rect(0f, h * 0.68f, w, h)), colorHex(0x0d1029).opacity(0.9f))
    }
}

private fun owlTemple(r: Rect): Path = Path().apply {
    val baseY = r.bottom
    val top = r.top + r.height * 0.18f
    val left = r.left + r.width * 0.08f
    val right = r.right - r.width * 0.08f
    moveTo(left - 10, top + 30); lineTo(r.center.x, top); lineTo(right + 10, top + 30); close()
    addRect(Rect(left - 6, top + 30, right + 6, top + 42))
    val n = 6
    for (k in 0 until n) {
        val x = left + (right - left) * k / (n - 1)
        addRect(Rect(x - 9, top + 42, x + 9, baseY))
    }
    addRect(Rect(r.left, baseY - 18, r.right, baseY))
}

/** The olive branch the owl perches on (Minerva's tree), `width` × 60 points, centred on `c`. */
private fun DrawScope.drawOliveBranch(c: Offset, width: Float) {
    val r = Rect(c.x - width / 2, c.y - 30, c.x + width / 2, c.y + 30)
    val p = Path().apply {
        moveTo(r.left, r.center.y - 4)
        quadraticTo(r.center.x, r.center.y + 14, r.right, r.center.y - 10)
        lineTo(r.right, r.center.y + 6)
        quadraticTo(r.center.x, r.center.y + 30, r.left, r.center.y + 12)
        close()
    }
    drawPath(p, Brush.verticalGradient(listOf(colorHex(0x4a3322), colorHex(0x2b1d13)), r.top, r.bottom))
    for (k in 0 until 10) {
        val lx = c.x + width * (k / 9f - 0.5f) * 0.92f + (if (k == 4) -50f else if (k == 5) 50f else 0f)
        val ly = c.y - 10 + (k % 2) * 16
        rotate((k % 3) * 25f - 25f, Offset(lx, ly)) { drawOval(colorHex(if (k % 2 == 0) 0x5f7d4a else 0x7f9a62), Offset(lx - 15, ly - 5.5f), Size(30f, 11f)) }
    }
    for ((k, fx) in listOf(-0.38f, -0.22f, 0.26f, 0.41f).withIndex()) {
        drawOval(colorHex(0x2f3a1f), Offset(c.x + width * fx - 4.5f, c.y + 12 - 6), Size(9f, 12f))
    }
}

private fun wordWidth(s: String): Float = s.length * 12.5f + 30

@Composable
private fun OwlPlay(model: OwlModel) {
    val scope = rememberCoroutineScope()
    var pull by remember { mutableStateOf(Offset.Zero) }
    var aiming by remember { mutableStateOf(false) }
    val bursts = remember { mutableStateListOf<Pair<Long, Offset>>() }
    val shake = remember { Animatable(0f) }
    var flap by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<Int?>(null) }
    val density = LocalDensity.current.density
    val t = rememberGameTime(model.phase)

    LaunchedEffect(model.hoot) { if (model.hoot > 0) shake.animateTo(shake.value + 1, linear(0.5)) }
    LaunchedEffect(model.roundID) { picked = null }
    LaunchedEffect(model.busy) { if (model.busy) picked = null }
    LaunchedEffect(model.carrying) {
        val c = model.carrying ?: return@LaunchedEffect
        if (c in model.centers.indices) {
            flap = !flap
            val id = Main.wallMillis()
            bursts.add(id to model.centers[c])
            scope.launch { delay(1000); bursts.removeAll { it.first == id } }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val size = Size(maxWidth.value, maxHeight.value)
        val perch = Offset(size.width / 2, size.height - 150)
        val tokens = model.tokens
        val base = remember(tokens, size) { layout(tokens, size) }
        fun moving(p: Offset, i: Int, tt: Double): Offset {
            if (model.carrying == i) return p
            val b = model.bob
            val dr = model.drift
            return Offset(p.x + dr * sin(tt * 0.9 + p.y * 0.05).toFloat(), p.y + b * sin(tt * 2.1 + i * 0.9).toFloat())
        }
        fun live(tt: Double) = base.indices.map { moving(base[it], it, tt) }
        // The gesture below is installed once (pointerInput(Unit)): it must read this round's moths
        // and perch through updated state, never the values captured at its first composition.
        val liveNow = rememberUpdatedState { tt: Double -> live(tt) }
        val perchNow = rememberUpdatedState(perch)

        // The owl's place: on the branch (pulled back while aiming), or flying to `owlAt`.
        val owl = remember { Animatable(perch, Offset.VectorConverter) }
        LaunchedEffect(model.owlAt, perch) {
            val a = model.owlAt
            owl.animateTo(if (a != null) Offset(a.x, a.y + 30) else perch + pull * 0.35f, easeInOut(0.4))
        }

        Box(
            Modifier.fillMaxSize()
                .semantics { contentDescription = "Moths: " + tokens.joinToString(", ") { it.bare } }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val perch = perchNow.value
                        val start = down.position
                        var lastPos = start
                        fun change(pos: Offset) {
                            if (model.phase != ArcadeModel.Phase.playing || model.busy) return
                            val tr = (pos - start) / density
                            val moved = hypot(tr.x, tr.y)
                            if (moved > 12) {
                                if (!aiming) { Haptics.light(); Sfx.play(SfxKind.tick) }
                                aiming = true
                                val l = max(1f, moved)
                                val k = min(moved, 160f) / l
                                pull = tr * k
                                scope.launch { owl.snapTo(perch + pull * 0.35f) }
                            }
                        }
                        change(start)
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull { it.id == down.id } ?: break
                            lastPos = c.position
                            if (!c.pressed) break
                            change(c.position)
                        }
                        val loc = lastPos / density
                        val wasAiming = aiming
                        val p = pull
                        // (defer) pull springs back, aiming ends
                        fun release() {
                            pull = Offset.Zero; aiming = false
                            if (model.owlAt == null) scope.launch { owl.animateTo(perch, swiftSpring(0.3, 0.5)) }
                        }
                        if (model.phase != ArcadeModel.Phase.playing) { release(); return@awaitEachGesture }
                        val lv = liveNow.value(Main.now())
                        val toks = model.tokens
                        fun mothAt(skipCaught: Boolean) = lv.indices.firstOrNull { j ->
                            (!skipCaught || j !in model.caught) && j < toks.size &&
                                abs(lv[j].x - loc.x) < (wordWidth(toks[j].text) + 16) / 2 && abs(lv[j].y - loc.y) < 32
                        }
                        if (model.busy) {
                            // Hearing is free even mid-swoop or during a lesson: a tap still says the word.
                            if (!wasAiming) mothAt(false)?.let { LibraryVoice.say(toks[it].bare) }
                            release(); return@awaitEachGesture
                        }
                        if (wasAiming) {
                            if (hypot(p.x, p.y) > 30) {
                                val dir = Offset(-p.x, -p.y)
                                val i = firstHit(perch, dir, lv, toks, model.caught)
                                pull = Offset.Zero; aiming = false
                                if (i != null) { model.centers = lv; model.launch(i, lv[i]) }
                                else {
                                    val l = hypot(dir.x, dir.y)
                                    model.launch(null, Offset(perch.x + dir.x / l * 420, perch.y + dir.y / l * 420))
                                }
                                if (model.owlAt == null) scope.launch { owl.animateTo(perch, swiftSpring(0.3, 0.5)) }
                                return@awaitEachGesture
                            }
                        } else {
                            mothAt(true)?.let { i ->
                                if (model.tapFlies && picked == i) {
                                    picked = null
                                    model.centers = lv; model.launch(i, lv[i])
                                } else {
                                    LibraryVoice.say(toks[i].bare)
                                    if (model.tapFlies) { picked = i; Sfx.play(SfxKind.tick) }
                                }
                            }
                        }
                        release()
                    }
                },
        ) {
            // Branch
            PtCanvas(Modifier.fillMaxSize()) { drawOliveBranch(Offset(size.width / 2, perch.y + 66), size.width) }
            // The tap / aim hint
            if (model.d < 4.5 && !aiming && !model.busy) {
                Box(Modifier.position(size.width / 2, min(size.height - 14, perch.y + 112))
                    .drawBehind { drawRoundRect(colorHex(0x0b1030).opacity(0.7f), cornerRadius = CornerRadius(size.height / 2)) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)) {
                    LuText(if (model.tapFlies) (if (picked == null) "👆 Tap a moth to hear it · tap again to catch" else "👆 Tap it again to send the owl") else "✋ Pull the owl back, aim, let go!",
                        luFont(14f, Heavy), colorHex(0xdfe8ff).opacity(0.9f), maxLines = 1)
                }
            }
            if (aiming) PtCanvas(Modifier.fillMaxSize()) {
                val dir = Offset(-pull.x, -pull.y)
                val l = max(1f, hypot(dir.x, dir.y))
                val end = Offset(perch.x + dir.x / l * 900, perch.y + dir.y / l * 900)
                drawLine(Color.White.opacity(0.75f), perch, end, 3f, StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(2f, 12f)))
            }
            // Moths
            val measurer = rememberTextMeasurer(cacheSize = 16)
            for (i in tokens.indices) androidx.compose.runtime.key(model.roundID, i) {
                Moth(model, i, tokens[i], { tt -> moving(base[i], i, tt) }, t, owl, perch, { aiming }, { pull }, { picked }, base, measurer)
            }
            // Track the moths every frame (the bot and the reveal swoop read `centers`).
            Canvas(Modifier.size(1.dp)) { model.track(live(t.value), perch) }
            // The owl
            Box(Modifier.layerPosition { owl.value }.size(150.dp).graphicsLayer {
                translationX += libraryShake(shake.value, 8f) * density
            }) {
                OwlBird(model, perch, aiming, { pull }, flap, t) { tt -> live(tt) }
            }
            for ((id, at) in bursts) androidx.compose.runtime.key(id) { LibraryBurst(Modifier.position(at)) }
        }
        // Banner
        Box(Modifier.fillMaxWidth().padding(top = 58.dp, start = 14.dp, end = 14.dp)) { OwlBanner(model) }
    }
}

/** The sentence wraps into rows of moths, in reading order. */
private fun layout(tokens: List<OToken>, size: Size): List<Offset> {
    val maxW = size.width - 40
    val rows = mutableListOf(mutableListOf<Int>())
    val widths = mutableListOf(0f)
    for (i in tokens.indices) {
        val w = wordWidth(tokens[i].text) + 30
        if (widths.last() + w > maxW && rows.last().isNotEmpty()) { rows.add(mutableListOf()); widths.add(0f) }
        rows.last().add(i); widths[widths.size - 1] = widths.last() + w
    }
    val out = MutableList(tokens.size) { Offset.Zero }
    val top = 230f
    val gap = 84f
    val span = max(1f, min((rows.size - 1) * gap, size.height - 150 - 140 - top))
    rows.forEachIndexed { r, row ->
        var x = (size.width - widths[r]) / 2
        val y = if (rows.size == 1) top + 40 else top + span * r / (rows.size - 1)
        for (i in row) {
            val w = wordWidth(tokens[i].text) + 30
            out[i] = Offset(x + w / 2, y)
            x += w
        }
    }
    return out
}

/** The moth the aim line points at: the uncaught card whose CENTRE lies closest to the line. */
private fun firstHit(o: Offset, dir: Offset, live: List<Offset>, toks: List<OToken>, caught: Set<Int>): Int? {
    val l = hypot(dir.x, dir.y)
    if (l <= 1) return null
    val dx = dir.x / l
    val dy = dir.y / l
    var best: Pair<Int, Float>? = null
    for (i in live.indices) {
        if (i in caught || i >= toks.size) continue
        val halfW = (wordWidth(toks[i].text) + 10) / 2
        val halfH = 30f
        val v = Offset(live[i].x - o.x, live[i].y - o.y)
        if (v.x * dx + v.y * dy <= 0) continue
        val off = abs(v.x * dy - v.y * dx)
        val reach = halfW * abs(dy) + halfH * abs(dx)
        val score = off / max(1f, reach)
        if (score < 1.15f && (best == null || score < best.second)) best = i to score
    }
    return best?.first
}

@Composable
private fun Moth(
    model: OwlModel, i: Int, tok: OToken, pos: (Double) -> Offset, t: androidx.compose.runtime.State<Double>,
    owl: Animatable<Offset, *>, perch: Offset, aiming: () -> Boolean, pull: () -> Offset, picked: () -> Int?,
    base: List<Offset>,
    measurer: androidx.compose.ui.text.TextMeasurer,
) {
    val carried = model.carrying == i
    val gone = i in model.caught && !carried
    val sc by animateFloatAsState(if (carried) 0.6f else if (gone) 0.2f else 1f, if (gone) easeOut(0.3) else easeInOut(0.4), label = "ms")
    val al by animateFloatAsState(if (gone) 0f else 1f, easeOut(0.3), label = "ma")
    val rot by animateFloatAsState(if (model.spat == i) 14f else 0f, swiftSpring(0.3, 0.6), label = "mr")
    // A carried moth rides back to the branch with the owl.
    val carry = remember { Animatable(0f) }
    val carryFrom = remember { floatArrayOf(0f, 0f) }
    LaunchedEffect(carried) {
        if (carried) {
            val p = pos(t.value); carryFrom[0] = p.x; carryFrom[1] = p.y
            carry.snapTo(0f); carry.animateTo(1f, easeInOut(0.4))
        } else carry.snapTo(0f)
    }
    val textW = remember(tok.text) { measureTextPt(measurer, tok.text, luFont(21f, Heavy)).width }
    val boxW = max(tok.text.length * 12.5f + 50, textW + 24)
    val glowState = model.glow == i
    val wrong = model.spat == i
    val tint = listOf(0xf7c6e0, 0xc6e3f7, 0xf7e7a8, 0xd6f0c2, 0xe3d0f7)[i % 5]
    Box(
        Modifier
            .layerPosition {
                if (carried) {
                    val k = carry.value
                    val to = Offset(perch.x, perch.y + 46)
                    Offset(carryFrom[0] + (to.x - carryFrom[0]) * k, carryFrom[1] + (to.y - carryFrom[1]) * k)
                } else pos(t.value)
            }
            .size(boxW.dp, 52.dp)
            .graphicsLayer { scaleX = sc; scaleY = sc; alpha = al }
            .answerMark(glowState, wrong, 26.dp, Alignment.TopEnd, 0.dp),
    ) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = rot }) {
            val k = density
            val tt = t.value
            val aimed = aiming() && model.showAimTarget && run {
                val p = pull()
                firstHit(perch, Offset(-p.x, -p.y), liveAll(model, base, tt), model.tokens, model.caught) == i
            }
            val glow = glowState || aimed || picked() == i
            val flutter = abs(sin(tt * 9 + i)).toFloat()
            scale(k, k, Offset.Zero) { drawMoth(tok.text, boxW, flutter, glow, wrong, tint, measurer) }
        }
    }
}

/** Every moth's live centre at `tt` (as the view lays them out). */
private fun liveAll(model: OwlModel, base: List<Offset>, tt: Double): List<Offset> = base.indices.map { i ->
    val p = base[i]
    if (model.carrying == i) p else Offset(p.x + model.drift * sin(tt * 0.9 + p.y * 0.05).toFloat(), p.y + model.bob * sin(tt * 2.1 + i * 0.9).toFloat())
}

/** A moth carrying one word: pastel wings that flutter behind a little card (points, box W × 52). */
private fun DrawScope.drawMoth(word: String, W: Float, flutter: Float, glow: Boolean, wrong: Boolean, tint: Int, measurer: androidx.compose.ui.text.TextMeasurer) {
    val wingW = word.length * 12.5f + 50
    val x0 = (W - wingW) / 2
    val cy = 26f
    val style = luFont(21f, Heavy).copy(color = colorHex(0x2a1d10))
    val tw = measureTextPt(measurer, word, style).width
    val cardW = tw + 24
    val card = RoundRect(W / 2 - cardW / 2, cy - 20, W / 2 + cardW / 2, cy + 20, CornerRadius(20f))
    val s = 0.55f + flutter * 0.45f
    // left wing: frame x0…x0+34, scaled about its trailing edge; right: mirrored about W−34's leading edge
    val leftAnchor = x0 + 34
    val rightAnchor = x0 + wingW - 34
    fun wing(anchor: Float, sx: Float, draw: Boolean, path: Path?) {
        // the wing's three parts in wing space (34 wide, centred at x = 17 from its frame's left)
        val parts = listOf(Triple(Offset(17f, cy - 6), Size(34f, 40f), 0), Triple(Offset(19f, cy + 14), Size(24f, 24f), 1), Triple(Offset(13f, cy - 10), Size(9f, 9f), 2))
        for ((c, sz, kind) in parts) {
            // the frame's left is anchor − 34 (left wing) / anchor (right wing); scale x about the anchor
            val frameLeft = if (sx > 0) anchor - 34 else anchor
            val cxRaw = frameLeft + c.x
            val cx = anchor + (cxRaw - anchor) * sx
            val w = sz.width * abs(sx)
            val rect = Rect(cx - w / 2, c.y - sz.height / 2, cx + w / 2, c.y + sz.height / 2)
            if (path != null) { if (kind < 2) path.addOval(rect) }
            else if (draw) when (kind) {
                0 -> drawOval(colorHex(tint).opacity(0.92f), rect.topLeft, rect.size)
                1 -> drawOval(luShade(tint, -30).opacity(0.9f), rect.topLeft, rect.size)
                else -> drawOval(Color.White.opacity(0.7f), rect.topLeft, rect.size)
            }
        }
    }
    // The soft glow / shadow behind the whole moth.
    val silhouette = Path().apply { addRoundRect(card) }
    wing(leftAnchor, s, false, silhouette)
    wing(rightAnchor, -s, false, silhouette)
    drawIntoCanvas { cv ->
        val paint = android.graphics.Paint().apply {
            isAntiAlias = true
            color = (if (glow) colorHex(0xffe27a).opacity(0.95f) else colorHex(0xbfd4ff).opacity(0.35f)).toArgb()
            maskFilter = android.graphics.BlurMaskFilter((if (glow) 16f else 8f), android.graphics.BlurMaskFilter.Blur.NORMAL)
        }
        cv.nativeCanvas.drawPath(silhouette.asAndroidPathCompat(), paint)
    }
    wing(leftAnchor, s, true, null)
    wing(rightAnchor, -s, true, null)
    // antennae
    val o = Offset(W / 2, cy - 18)
    val ant = Path().apply {
        moveTo(o.x - 4, o.y); quadraticTo(o.x - 4, o.y - 10, o.x - 12, o.y - 14)
        moveTo(o.x + 4, o.y); quadraticTo(o.x + 4, o.y - 10, o.x + 12, o.y - 14)
    }
    drawPath(ant, colorHex(0x3a2a1a), style = Stroke(2f))
    // the word card
    val cardPath = Path().apply { addRoundRect(card) }
    drawPath(cardPath, Brush.verticalGradient(listOf(colorHex(0xfff8e4), colorHex(0xead8b0)), card.top, card.bottom))
    val lw = if (glow || wrong) 4f else 2f
    drawPath(cardPath, colorHex(if (wrong) Lu.coral else if (glow) 0xffe27a else 0x8a6a3a), style = Stroke(lw))
    drawTextPt(measurer, word, style, Offset(W / 2, cy))
}

private fun Path.asAndroidPathCompat(): android.graphics.Path = (this as androidx.compose.ui.graphics.AndroidPath).internalPath

/** Minerva's little owl, drawn from shapes: big round eyes that follow the aim, ear tufts, a feathered
 *  belly, wings that spread in flight. 150 × 150 points. */
@Composable
private fun OwlBird(model: OwlModel, perch: Offset, aiming: Boolean, pull: () -> Offset, flap: Boolean, t: androidx.compose.runtime.State<Double>, live: (Double) -> List<Offset>) {
    val flying = model.owlAt != null
    val confused = model.spat != null
    val full = model.carrying != null
    val fly by animateFloatAsState(if (flying) 1f else 0f, swiftSpring(0.3, 0.6), label = "fly")
    val fullS by animateFloatAsState(if (full) 1.06f else 1f, swiftSpring(0.3, 0.5), label = "full")
    val feet by animateFloatAsState(if (flying) 0f else 1f, swiftSpring(0.3, 0.6), label = "feet")
    val measurer = rememberTextMeasurer()
    Canvas(Modifier.fillMaxSize().graphicsLayer { scaleX = fullS; scaleY = fullS }) {
        val k = density
        scale(k, k, Offset.Zero) {
            val c = Offset(75f, 75f)
            // look direction
            val look: Offset = if (aiming) {
                val p = pull(); val l = max(1f, hypot(p.x, p.y)); Offset(-p.x / l, -p.y / l)
            } else model.glow?.let { g ->
                val lv = live(t.value)
                if (g in lv.indices) {
                    val v = Offset(lv[g].x - perch.x, lv[g].y - perch.y); val l = max(1f, hypot(v.x, v.y)); Offset(v.x / l, v.y / l)
                } else null
            } ?: Offset(0f, -0.4f)
            // Wings
            for (sgn in listOf(-1f, 1f)) {
                val ww = 34 + (70 - 34) * fly
                val wh = 74 + (40 - 74) * fly
                val rot = sgn * 8 + (sgn * -18 - sgn * 8) * fly
                val wc = Offset(c.x + sgn * (40 + 18 * fly), c.y + 12 + (-6 - 12) * fly)
                rotate(rot, wc) {
                    drawOval(Brush.verticalGradient(listOf(colorHex(0x8a6440), colorHex(0x5a3e26)), wc.y - wh / 2, wc.y + wh / 2), Offset(wc.x - ww / 2, wc.y - wh / 2), Size(ww, wh))
                }
            }
            // Body
            drawOval(Brush.verticalGradient(listOf(colorHex(0xa57a4f), colorHex(0x6f4c2d)), c.y + 10 - 56, c.y + 10 + 56), Offset(c.x - 48, c.y + 10 - 56), Size(96f, 112f))
            drawOval(colorHex(0xe9d6b0), Offset(c.x - 31, c.y + 24 - 35), Size(62f, 70f))
            val chev = luFont(12f, FontWeight.Bold).copy(fontFamily = null, color = colorHex(0x9a7a52))
            for (r in 0 until 3) for (cc in 0 until (3 - r % 2)) {
                drawTextPt(measurer, "v", chev, Offset(c.x + cc * 14 - (2 - r % 2) * 7, c.y + 14 + r * 14))
            }
            // Ear tufts
            for (sgn in listOf(-1f, 1f)) {
                val tc = Offset(c.x + sgn * 32, c.y - 50)
                rotate(sgn * 18, tc) {
                    drawPath(Path().apply { moveTo(tc.x, tc.y - 13); lineTo(tc.x + 11, tc.y + 13); lineTo(tc.x - 11, tc.y + 13); close() }, colorHex(0x6f4c2d))
                }
            }
            // Eyes
            for (sgn in listOf(-1f, 1f)) {
                val ec = Offset(c.x + sgn * 22, c.y - 22)
                drawCircle(colorHex(0xf6ead0), 20f, ec)
                drawCircle(colorHex(if (confused) 0xd88a2a else 0xf3b630), 13f, Offset(ec.x + look.x * 6, ec.y + look.y * 6))
                drawCircle(Color.Black, 6.5f, Offset(ec.x + look.x * 7, ec.y + look.y * 7))
                drawCircle(Color.White, 2.5f, Offset(ec.x + look.x * 7 - 3, ec.y + look.y * 7 - 3))
                drawCircle(colorHex(0x5a3e26), 20f, ec, style = Stroke(3f))
            }
            // Beak (pointing down)
            val bc = Offset(c.x, c.y - 4)
            drawPath(Path().apply { moveTo(bc.x - 7, bc.y - 7); lineTo(bc.x + 7, bc.y - 7); lineTo(bc.x, bc.y + 7); close() }, colorHex(0xf0a83a))
            // Feet
            if (feet > 0.01f) for (sgn in listOf(-1f, 1f)) {
                drawRoundRect(colorHex(0xf0a83a).opacity(feet), Offset(c.x + sgn * 17 - 8, c.y + 64 - 4), Size(16f, 8f), CornerRadius(4f))
            }
            if (confused) drawTextPt(measurer, "?", luFont(34f).copy(color = colorHex(0xfff3c4)), Offset(c.x + 46, c.y - 64))
        }
    }
}

// MARK: Banner — what to catch

@Composable
private fun OwlBanner(model: OwlModel) {
    val part = model.part
    Box {
        Row(
            Modifier.fillMaxWidth().drawBehind {
                val k = density
                val r = CornerRadius(20 * k)
                drawRoundRect(colorHex(0x141b42).opacity(0.85f), cornerRadius = r)
                drawRoundRect(colorHex(0x9fb2e8).opacity(0.5f), Offset(k, k), Size(size.width - 2 * k, size.height - 2 * k), CornerRadius(19 * k), style = Stroke(2 * k))
            }.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(58.dp).drawBehind { drawCircle(colorHex(0x24305e)) }, contentAlignment = Alignment.Center) {
                LuText(part.icon, sysFont(38f))
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                Column(Modifier.alpha(if (model.lesson == null) 1f else 0f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    LuText((if (model.need > 1) "CATCH EVERY" else "CATCH THE") + "  ·  " + part.kid.uppercase(), luFont(13f, Heavy).tracking(1.5f),
                        colorHex(0xb9c7ef), maxLines = 1, minimumScaleFactor = 0.7f)
                    LuText(part.name + (if (model.need > 1) "  ×${model.need}" else ""), luSerif(24f, FontWeight.Black), colorHex(0xfff3c4),
                        maxLines = 1, minimumScaleFactor = 0.7f)
                    LibRich(libMarked(model.hintLine, 0xd8e0f7, 0xfff3c4, quoted = true), luFont(13f, FontWeight.Bold), maxLines = 1, minimumScaleFactor = 0.7f)
                }
                val shown = remember { arrayOfNulls<String>(1) }
                model.lesson?.let { shown[0] = it }
                androidx.compose.animation.AnimatedVisibility(model.lesson != null, enter = fadeIn(easeOut(0.25)), exit = fadeOut(snap())) {
                    shown[0]?.let { LibRich(libMarked(it, 0xfff3c4, 0xffb37a, quoted = true), luFont(17f, Heavy), maxLines = 3, minimumScaleFactor = 0.75f) }
                }
            }
            Spacer(Modifier.width(0.dp))   // iOS's Spacer(minLength: 0): one more spaced gap
            LibrarySpeakerButton(size = 46f) { model.sayCue() }
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 18.dp).offset(y = 8.dp)) { DawnBar(model) }
    }
}

@Composable
private fun DawnBar(model: OwlModel) {
    val per = model.roundPatience
    if (per <= 0) return
    val deadline = model.deadline
    val t = rememberGameTime(paused = model.phase != ArcadeModel.Phase.playing || deadline == null, fps = 10.0)
    Canvas(Modifier.fillMaxWidth().height(6.dp).graphicsLayer()) {
        val left = deadline?.let { max(0.0, it - t.value) } ?: 0.0
        val frac = if (model.dawnWaiting) 1f else (left / per).toFloat()
        val r = CornerRadius(size.height / 2)
        drawRoundRect(colorHex(0x0b1030), cornerRadius = r)
        val fw = max(0f, size.width * frac)
        if (fw > 0) drawRoundRect(Brush.horizontalGradient(listOf(colorHex(0x9fc6ff), colorHex(if (frac < 0.3f) 0xffa64d else 0xdfe8ff)), 0f, fw),
            size = Size(fw, size.height), cornerRadius = CornerRadius(min(fw, size.height) / 2))
    }
}
