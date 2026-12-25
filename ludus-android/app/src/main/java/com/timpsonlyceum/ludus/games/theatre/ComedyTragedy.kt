package com.timpsonlyceum.ludus.games.theatre

import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.dicePick
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.LibraryVoice
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.LudusStore
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.ToneEvent
import com.timpsonlyceum.ludus.core.ToneSynth
import com.timpsonlyceum.ludus.core.ToneVoice
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.easeIn
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.fullBleed
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.rounded
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.feelAnchor
import com.timpsonlyceum.ludus.kit.feelHop
import com.timpsonlyceum.ludus.kit.libHash
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.random.Random

// MARK: - Comedy & Tragedy (Theatre · Music) (ComedyTragedyView.swift)
//
// An open-air Roman theatre at dusk. A chord (or a little tune) plays: is it HAPPY or SAD? Tap the
// mask that fits — comedy (major) or tragedy (minor). The right mask comes alive and the crowd's
// lamps flare. A miss lights the right mask, says what it was, and plays the music again. The masks
// wake only once the piece has been heard to the end the first time. Nothing glows the answer.
//
// Continuous ladder (all off `d`):
//   1 a PAIR of chords — which one was SAD? · 1.6 one chord at a time · ~2.3 any root · 3 broken
//   chords · 3.6 the same tune twice, major and minor · 4.4 short tunes alone · 5.2 + 😱 SPOOKY
//   (diminished) · 6.5 + 💭 DREAMY (augmented) · 7.2 chord names on the masks · 8 spelled notes,
//   close voicings · past gold: 8.5 inversions, 9 sevenths, 9 cadences.

private enum class CTMood(val rawValue: Int) {
    happy(0), sad(1), spooky(2), dreamy(3);

    val quality: ChordQuality get() = ChordQuality.of(rawValue)
    val word: String get() = listOf("HAPPY", "SAD", "SPOOKY", "DREAMY")[rawValue]
    val emoji: String get() = listOf("😀", "😢", "😱", "💭")[rawValue]
    val hex: Int get() = listOf(Lu.gold, Lu.sky, Lu.grape, Lu.mint)[rawValue]
    /** The mask's colour (gilded comedy, silver-blue tragedy, violet spook, sea-green dream). */
    val face: Pair<Int, Int> get() = listOf(0xffe38a to 0xd89a2a, 0xcfe4f2 to 0x6f9ab8, 0xd9c2f0 to 0x8a5cb8, 0xc6f0d4 to 0x4fa078)[rawValue]
}

private enum class CTKind { block, arpeggio, melody, cadence }

/** Semitones of the 7th added on top past gold: C7 (minor 7th on a major triad), Cm7, C°7. */
private fun ctSeventh(m: CTMood): Int? = listOf(10, 10, 9, null)[m.rawValue]

private data class CTPair(val first: CTMood, val ask: CTMood, val split: Double)

private data class CTItem(
    val mood: CTMood,
    val root: Spelled,
    val kind: CTKind,
    val events: List<ToneEvent>,
    val options: List<CTMood>,
    val names: Boolean,             // the masks show chord names
    val spelled: List<Spelled>?,    // the chord's notes on show
    /** A pair round: two plain masks sing in turn. */
    val pair: CTPair? = null,
    val seventh: Boolean = false,
    val inversion: Int = 0,
) {
    val name: String get() = maskName(mood)
    /** The chord name a mask carries (with the 7th when this piece has one). */
    fun maskName(m: CTMood): String {
        if (seventh && ctSeventh(m) != null) return root.name + listOf("7", "m7", "°7", "")[m.rawValue]
        return chordName(root, m.quality)
    }
    /** Pair rounds: which slot (0 or 1) holds the asked-for mood. */
    val pairAnswer: Int? get() = pair?.let { if (it.first == it.ask) 0 else 1 }
}

private val ctRoots = listOf("C", "D♭", "D", "E♭", "E", "F", "F♯", "G", "A♭", "A", "B♭", "B").map { Spelled.of(it) }
/** Minor and diminished chords take the sharp name for those two keys (C♯m, not D♭m). */
private val ctRootsMinor = listOf("C", "C♯", "D", "E♭", "E", "F", "F♯", "G", "G♯", "A", "B♭", "B").map { Spelled.of(it) }
/** Notes a young reader shouldn't meet in a spelling: F♭, C♭, E♯, B♯ and any 𝄫/𝄪. */
private val ctOddNotes: Set<Spelled> = (listOf(Spelled.of("F♭"), Spelled.of("C♭"), Spelled.of("E♯"), Spelled.of("B♯")) +
    (0 until 7).flatMap { listOf(Spelled(it, 2), Spelled(it, -2)) }).toSet()
private fun ctClean(notes: List<Spelled>): Boolean = notes.none { it in ctOddNotes }

/** A root works when every mask's chord exists; the piece's own chord spells cleanly; and — when the
 *  masks carry chord names — every mask's chord spells cleanly too. */
private fun ctRootOK(root: Spelled, q: ChordQuality, moods: List<CTMood>, named: Boolean = false): Boolean {
    if (moods.any { spellTriad(root, it.quality) == null }) return false
    val notes = spellTriad(root, q) ?: return false
    if (!ctClean(notes)) return false
    return !named || moods.all { spellTriad(root, it.quality)?.let(::ctClean) == true }
}

/** Scale-degree tunes (0 = tonic … 4 = 5th); every one uses the 3rd. */
private val ctTunes = listOf(listOf(0, 1, 2, 1, 0), listOf(0, 2, 4, 2, 0), listOf(4, 3, 2, 1, 0), listOf(0, 1, 2, 3, 4, 2, 0),
    listOf(2, 1, 0, 1, 2, 2, 2), listOf(0, 2, 1, 3, 2, 0))

private class ComedyModel : ArcadeModel(GameID.comedyTragedy.rawValue) {
    var item by mutableStateOf(CTItem(CTMood.happy, Spelled.of("C"), CTKind.block, emptyList(), listOf(CTMood.happy, CTMood.sad), false, null))
    var revealed by mutableStateOf(false)
    var chosen by mutableStateOf<CTMood?>(null)
    var listening by mutableStateOf(false)
    var heard by mutableStateOf(false)
    var performer by mutableStateOf<CTMood?>(null)
    var lesson by mutableStateOf<String?>(null)
    var chosenSlot by mutableStateOf<Int?>(null)
    var singing by mutableStateOf<Int?>(null)             // pair rounds: which plain mask is singing now
    var shows by mutableIntStateOf(0)
    /** Bumps on every note's onset while a piece plays: the footlights flare, the masks bob. */
    var beat by mutableIntStateOf(0)
    /** The curtain: closed for a moment between rounds. */
    var curtain by mutableStateOf(false)
    /** The audience's answer to the last pick: flowers (right) or one soft tomato (wrong). */
    var toss by mutableStateOf<Pair<Boolean, Int>?>(null)
    /** The weather on the backdrop once a piece is revealed: its mood. */
    var weather by mutableStateOf<CTMood?>(null)
    /** This round's praise line (the caption shows it). */
    var bravo by mutableStateOf("Bravo!")
    /** Each mask's middle in shell coordinates (mood masks by mood, pair masks by slot). */
    val moodAnchor = HashMap<CTMood, Offset>()
    val slotAnchor = HashMap<Int, Offset>()
    private var tossSeq = 0
    private var soundUntil = 0.0
    private var playToken = 0

    /** Fresh run or resume after a pause: whatever was mid-piece is void. */
    override fun onBegin() {
        listening = false; singing = null; playToken += 1
        item = item.copy(mood = CTMood.happy); next()
    }

    private var round = 0
    /** Runs `f` after `t` seconds if still playing the same round. */
    private fun later(t: Double, f: () -> Unit) {
        val r = round
        Main.after(t) { if (phase == Phase.playing && round == r) f() }
    }

    /** About 75 s a level for a child: 7 at I, then 10. */
    override fun perLevel(level: Int): Int = if (level == 1) 7 else 10

    /** How often each presentation comes up: a pair of chords, a single piece, the same tune as a
     *  major/minor pair, a cadence. */
    fun presentation(): Int {
        val w = listOf(ramp(1.0, 0.15, from = 1.6, to = 2.6) * (if (d < 4) 1 else 0),
            ramp(0.0, 1.0, from = 1.6, to = 2.4),
            ramp(0.0, 0.35, from = 3.6, to = 4.4),
            ramp(0.0, 0.3, from = 9.0, to = 10.0))
        var r = LudusDice.unit() * max(0.0001, w.sum())
        for ((i, x) in w.withIndex()) { if (r < x) return i; r -= x }
        return 1
    }

    /** The notes of one piece (block / arpeggio / melody / cadence) at `t0` seconds. */
    fun voice(kind: CTKind, r: Int, q: ChordQuality, sev: Int?, inversion: Int, close: Boolean, tune: List<Int>, t0: Double): List<ToneEvent> {
        val ev = ArrayList<ToneEvent>()
        when (kind) {
            CTKind.block -> {
                // Open voicing with the 3rd doubled on top, rolled up slowly at first, then held together.
                var notes = if (close) listOf(r, r + q.third, r + q.fifth) else listOf(r - 12, r, r + q.third, r + q.fifth, r + 12 + q.third)
                if (inversion == 1) notes = listOf(r + q.third - 12, r + q.fifth - 12, r, r + q.third, r + q.fifth)
                if (inversion == 2) notes = listOf(r + q.fifth - 12, r, r + q.third, r + q.fifth, r + 12 + q.third)
                if (sev != null) notes = listOf(r - 12, r, r + q.third, r + q.fifth, r + sev, r + 12 + q.third)
                val roll = if (close) 0.03 else ramp(0.22, 0.03, from = 1.0, to = 3.0)
                val hold = (notes.size - 1) * roll + (if (close) 1.1 else 1.6)
                notes.forEachIndexed { i, m -> ev.add(ToneEvent(at = t0 + i * roll, midi = m, vel = 0.6f, dur = hold - i * roll)) }
            }
            CTKind.arpeggio -> {
                var notes = listOf(r, r + q.third, r + q.fifth, r + 12, r + q.fifth, r + q.third, r)
                if (sev != null) notes = listOf(r, r + q.third, r + q.fifth, r + sev, r + 12, r + sev, r + q.fifth, r + q.third, r)
                val beat = ramp(0.3, 0.2, from = 2.4, to = 8.0)
                val total = notes.size * beat + 0.5
                notes.forEachIndexed { i, m -> ev.add(ToneEvent(at = t0 + i * beat, midi = m, vel = 0.6f, dur = total - i * beat)) }
                ev.add(ToneEvent(at = t0, midi = r - 12, vel = 0.4f, dur = total))
            }
            CTKind.melody -> {
                val scale = if (q == ChordQuality.major) listOf(0, 2, 4, 5, 7) else listOf(0, 2, 3, 5, 7)
                val beat = ramp(0.4, 0.28, from = 3.6, to = 9.0)
                tune.forEachIndexed { i, s ->
                    ev.add(ToneEvent(at = t0 + i * beat, midi = r + 12 + scale[s], vel = 0.65f, dur = if (i == tune.size - 1) 1.1 else beat * 0.95))
                }
                val end = t0 + (tune.size - 1) * beat
                for (m in listOf(r - 12, r, r + q.third, r + q.fifth)) ev.add(ToneEvent(at = end, midi = m, vel = 0.32f, dur = 1.1))
            }
            CTKind.cadence -> {
                // I–IV–V–I (major) or i–iv–V–i (minor, with the raised 7th in V); only the quality differs.
                val m3 = q.third
                val iv3 = if (q == ChordQuality.major) 9 else 8
                val chords = listOf(r - 12 to listOf(r, r + m3, r + 7), r - 7 to listOf(r, r + 5, r + iv3),
                    r - 5 to listOf(r - 1, r + 2, r + 7), r - 12 to listOf(r, r + m3, r + 7))
                val step = ramp(0.75, 0.55, from = 9.0, to = 11.0)
                chords.forEachIndexed { i, (bass, top) ->
                    val at = t0 + i * step
                    val dur = if (i == 3) 1.4 else step * 0.95
                    ev.add(ToneEvent(at = at, midi = bass, vel = 0.45f, dur = dur))
                    for (m in top) ev.add(ToneEvent(at = at, midi = m + 12, vel = 0.5f, dur = dur))
                }
            }
        }
        return ev
    }

    /** Builds the next piece off `d`. */
    fun make(last: CTMood?): CTItem {
        val moods = mutableListOf(CTMood.happy, CTMood.sad)
        if (d >= 5.2) moods.add(CTMood.spooky)
        if (d >= 6.5) moods.add(CTMood.dreamy)
        val pres = presentation()
        var mood: CTMood
        // Each new mood fades in and leads for a while, then the four settle evenly.
        val spooky = ramp(0.0, 0.5, from = 5.2, to = 6.4)
        val dreamy = if (d < 7.7) ramp(0.0, 0.7, from = 6.5, to = 7.7) else ramp(0.7, 0.5, from = 7.7, to = 8.7)
        val roll = LudusDice.unit() * (1 + spooky + dreamy)
        mood = if (roll >= 1 + spooky) CTMood.dreamy else if (roll >= 1) CTMood.spooky else (if (LudusDice.coin()) CTMood.happy else CTMood.sad)
        if (pres != 1) mood = if (LudusDice.coin()) CTMood.happy else CTMood.sad          // pairs and cadences: happy vs sad
        if (mood == last && LudusDice.coin() && pres == 1) mood = moods.dicePick()!!   // fewer long runs
        val names = pres == 1 && chance(1.0, from = 7.2, to = 8.2)
        var root = Spelled.of("C")
        if (LudusDice.unit() < ramp(0.0, 0.85, from = 2.3, to = 3.6)) {
            val pool = if (mood.quality == ChordQuality.minor || mood.quality == ChordQuality.diminished || pres != 1) ctRootsMinor else ctRoots
            do { root = pool.dicePick()!! } while (!ctRootOK(root, mood.quality, if (pres == 1) moods else listOf(CTMood.happy, CTMood.sad), named = names))
        }
        val r = if (root.pc <= 6) 60 + root.pc else 48 + root.pc          // G3 … F♯4
        val q = mood.quality
        val tune = ctTunes.dicePick()!!
        when (pres) {
            0, 2 -> {
                // The pair: the same thing twice, major and minor, in a random order.
                val kind = if (pres == 0) CTKind.block else CTKind.melody
                val first = if (LudusDice.coin()) CTMood.happy else CTMood.sad
                val second = if (first == CTMood.happy) CTMood.sad else CTMood.happy
                val a = voice(kind, r, first.quality, null, 0, false, tune, 0.0)
                val split = (a.maxOfOrNull { it.at + it.dur } ?: 2.0) + 0.45
                val b = voice(kind, r, second.quality, null, 0, false, tune, split)
                val ask = if (LudusDice.coin()) CTMood.happy else CTMood.sad
                return CTItem(ask, root, kind, a + b, listOf(CTMood.happy, CTMood.sad), false, null, CTPair(first, ask, split))
            }
            3 -> return CTItem(mood, root, CTKind.cadence, voice(CTKind.cadence, r, q, null, 0, false, tune, 0.0),
                listOf(CTMood.happy, CTMood.sad), false, null)      // a key is major or minor
            else -> {
                var kind = listOf(CTKind.block, CTKind.arpeggio, CTKind.melody)[tier(listOf(1.0, 3.0, 4.4))]
                if (kind == CTKind.melody && q.rawValue > 1) kind = CTKind.arpeggio
                val close = chance(0.5, from = 8.0, to = 10.0)
                val sev = if (kind != CTKind.melody && chance(0.4, from = 9.0, to = 10.5)) ctSeventh(mood) else null
                val inv = if (kind == CTKind.block && sev == null && chance(0.5, from = 8.5, to = 10.0)) LudusDice.int(1..2) else 0
                return CTItem(mood, root, kind, voice(kind, r, q, sev, inv, close, tune, 0.0), moods, names,
                    if (names && sev == null && chance(1.0, from = 8.0, to = 9.5)) spellTriad(root, q) else null,
                    seventh = sev != null, inversion = inv)
            }
        }
    }

    private fun next() {
        round += 1
        // The curtain swishes shut, the stage is reset behind it, and it opens on the next piece.
        val first = shows == 0 && !revealed
        if (!first) {
            Sfx.play(SfxKind.whoosh, 0.45f)
            curtain = true
        }
        later(if (first) 0.0 else 0.34) {
            item = make(item.mood)
            revealed = false; chosen = null; chosenSlot = null; lesson = null; performer = null; heard = false
            toss = null
            weather = null
            if (!first) curtain = false
        }
        later(if (first) 0.6 else 0.95) {
            play {
                heard = true                               // the masks wake once it has all been heard
                val p = item.pair
                if (p != null && d < 3.4) LibraryVoice.say("Which one was ${if (p.ask == CTMood.sad) "sad" else "happy"}?")
            }
        }
    }

    fun play(then: (() -> Unit)? = null) {
        if (phase != Phase.playing || listening) return
        val dur = ToneSynth.shared.play(item.events)
        listening = true
        soundUntil = Main.now() + dur
        playToken += 1
        val tok = playToken
        // the footlights flare on every note's onset (only the onsets, so a few per piece)
        val onsets = item.events.map { (it.at * 20).rounded() / 20 }.toSet().sorted()
        for (t in onsets) Main.after(t) { if (playToken == tok && phase == Phase.playing) beat += 1 }
        item.pair?.let { p ->
            singing = 0
            // LUDUS_PACE: which mask starts singing, so a capture can freeze both platforms on it.
            val pace = com.timpsonlyceum.ludus.core.LudusDebug.isDebug && com.timpsonlyceum.ludus.core.LudusDebug.has("LUDUS_PACE")
            if (pace) com.timpsonlyceum.ludus.core.LudusDebug.log("[Comedy] mask 1")
            Main.after(p.split) {
                if (playToken == tok) {
                    singing = 1
                    if (pace) com.timpsonlyceum.ludus.core.LudusDebug.log("[Comedy] mask 2")
                }
            }
        }
        Main.after(dur) {
            if (playToken != tok) return@after
            listening = false; singing = null
            then?.invoke()
        }
    }

    fun replay() { if (!revealed) play { heard = true } }

    fun choose(m: CTMood) {
        if (phase != Phase.playing || !heard || revealed) return
        revealed = true; chosen = m
        val wait = max(0.0, soundUntil - Main.now())
        val it = item
        if (m == it.mood) {
            performer = m; shows += 1
            applaud(moodAnchor[m])
            hit()
            bravo = praise(round)
            later(max(1.5, wait + 0.5)) { next() }
        } else {
            performer = it.mood
            lesson = if (it.seventh) "It was ${it.name} — a ${it.mood.word.lowercase()} (${it.mood.quality.word}) chord with ${if (it.mood == CTMood.happy) "a bluesy 7th" else "a 7th"} on top"
            else if (it.kind == CTKind.cadence) "It ended ${it.mood.word} ${it.mood.emoji} — a ${it.mood.quality.word} key"
            else if (it.names) "It was ${it.name} — ${it.root.name} ${it.mood.quality.word}"
            else "It was ${it.mood.word} ${it.mood.emoji} — ${it.mood.quality.word}"
            boo()
            val lastHeart = miss(delay = wait + 3.2)
            // Hear it again, now knowing what it was; move on once it has finished.
            later(wait + 0.4) {
                listening = false
                play { if (!lastHeart) later(0.7) { next() } }
            }
        }
    }

    /** Pair rounds: the child picks mask 1 or mask 2. */
    fun chooseSlot(i: Int) {
        val p = item.pair ?: return
        val ans = item.pairAnswer ?: return
        if (phase != Phase.playing || !heard || revealed) return
        chosenSlot = i
        val right = i == ans
        revealed = true
        val wait = max(0.0, soundUntil - Main.now())
        if (right) {
            performer = p.ask; shows += 1
            applaud(slotAnchor[i])
            hit()
            bravo = praise(round)
            later(max(1.8, wait + 0.5)) { next() }
        } else {
            performer = p.ask
            lesson = "Number ${ans + 1} was ${p.ask.word} ${p.ask.emoji} — ${p.ask.quality.word}. Listen again!"
            boo()
            val lastHeart = miss(delay = wait + 3.2)
            later(wait + 0.6) {
                listening = false
                play { if (!lastHeart) later(0.7) { next() } }
            }
        }
    }

    /** A right pick: flowers thrown on stage, a pleased crowd, the weather turns to the mood. */
    private fun applaud(p: Offset?) {
        tossSeq += 1
        toss = true to tossSeq
        weather = performer
        Sfx.play(SfxKind.sparkle, 0.5f)
        Sfx.play(SfxKind.cheer, 0.4f)
        if (p != null) burst(p)
    }

    /** A wrong pick: one soft tomato lands on the boards and the crowd goes "aww". */
    private fun boo() {
        tossSeq += 1
        toss = false to tossSeq
        weather = performer
        Sfx.play(SfxKind.groan, 0.35f)
    }

    override fun botAct(correct: Boolean) {
        if (phase != Phase.playing || !heard || revealed) return
        item.pairAnswer?.let { ans -> chooseSlot(if (correct) ans else 1 - ans); return }
        val wrong = item.options.filter { it != item.mood }
        choose(if (correct || wrong.isEmpty()) item.mood else wrong.botPick()!!)
    }

    companion object {
        const val seeKey = "ludus_ct_see"

        /** LUDUS_SELFCHECK: across the whole difficulty range each piece's notes really are the
         *  answer's chord quality, tunes use the scale's 3rd, options are distinct and contain the
         *  answer, and chord names/spellings exist and match. */
        fun selfCheck() {
            val model = ComedyModel()
            val fails = theatreTheoryCheck()
            var last: CTMood? = null
            for (i in 0 until 3000) {
                val lv = 1 + i % 12
                model.level = lv; model.startLevel = lv
                val it = model.make(last); last = it.mood
                if (it.mood !in it.options || it.options.toSet().size != it.options.size) fails.add("options")
                if (model.d < 1.5 && it.pair == null) fails.add("level I not a pair")
                val rel = { e: ToneEvent -> (pitchClass(e.midi) - it.root.pc + 12) % 12 }
                val p = it.pair
                if (p != null) {
                    val a = it.events.filter { e -> e.at < p.split }
                    val b = it.events.filter { e -> e.at >= p.split }
                    val qa = p.first.quality
                    val qb = if (p.first == CTMood.happy) ChordQuality.minor else ChordQuality.major
                    for ((half, q) in listOf(a to qa, b to qb)) {
                        val pcs = half.map(rel).toSet()
                        val bad = if (it.kind == CTKind.block) pcs != setOf(0, q.third, q.fifth)
                        else (q.third !in pcs || (if (q == ChordQuality.major) 3 else 4) in pcs)
                        if (bad) fails.add("pair half ${pcs.sorted()}")
                    }
                    if (a.size != b.size || a.maxOf { e -> e.at + e.dur } > p.split) fails.add("pair overlap")
                    val slotMood = if (it.pairAnswer == 0) p.first else (if (p.first == CTMood.happy) CTMood.sad else CTMood.happy)
                    if (slotMood != p.ask || it.mood != p.ask) fails.add("pair answer")
                    continue
                }
                val q = it.mood.quality
                val pcs = it.events.filter { e -> e.voice == ToneVoice.piano }.map(rel).toSet()
                val sev = if (it.seventh) ctSeventh(it.mood) else null
                if (it.seventh && sev == null) fails.add("7th on ${it.mood}")
                when (it.kind) {
                    CTKind.block, CTKind.arpeggio -> {
                        if (pcs != (listOf(0, q.third, q.fifth) + listOfNotNull(sev)).toSet()) fails.add("chord shape ${it.name} ${pcs.sorted()}")
                        if (it.inversion > 0) {
                            val low = it.events.minByOrNull { e -> e.midi }
                            if (low != null && rel(low) != (if (it.inversion == 1) q.third else q.fifth)) fails.add("inversion bass")
                        }
                    }
                    CTKind.melody -> if (q.rawValue > 1 || q.third !in pcs || (if (q == ChordQuality.major) 3 else 4) in pcs) fails.add("tune ${it.name}")
                    CTKind.cadence -> {
                        if (q.rawValue > 1) fails.add("cadence mood")
                        val lastAt = it.events.maxOf { e -> e.at }
                        val tonic = it.events.filter { e -> e.at == lastAt }.map(rel).toSet()
                        if (tonic != setOf(0, q.third, 7)) fails.add("cadence tonic ${tonic.sorted()}")
                        val times = it.events.map { e -> e.at }.toSet().sorted()
                        val dom = it.events.filter { e -> e.at == times[2] }.map(rel).toSet()
                        if (dom != setOf(7, 11, 2)) fails.add("cadence V ${dom.sorted()}")
                        val sub = it.events.filter { e -> e.at == times[1] }.map(rel).toSet()
                        if (sub != setOf(5, if (q == ChordQuality.major) 9 else 8, 0)) fails.add("cadence IV ${sub.sorted()}")
                    }
                }
                for (o in it.options) if (spellTriad(it.root, o.quality) == null) fails.add("unspellable ${it.root.name}${o.quality.suffix}")
                spellTriad(it.root, q)?.let { n -> if (n.any { x -> x in ctOddNotes }) fails.add("odd spelling ${it.name}") }
                if (it.names) {
                    for (o in it.options) if (spellTriad(it.root, o.quality)?.let(::ctClean) != true) fails.add("named mask ${it.maskName(o)}")
                    if (CTMood.sad in it.options && it.maskName(CTMood.sad).startsWith("D♭")) fails.add("D♭m")
                }
            }
            LudusDebug.log("ComedyTragedy self-check: ${failText(fails)}")
        }
    }
}

// MARK: View

@Composable
fun ComedyTragedyView(onClose: () -> Unit) {
    val model = remember { ComedyModel() }
    val silent = rememberSoundSilent()
    // "See the music" — on by itself whenever the music can't be heard; a child who can't hear well
    // can turn it on for good with the 👀 button (kept per player).
    var seeOn by remember { mutableStateOf(LudusStore.defaults.bool(ComedyModel.seeKey)) }
    val showSee = seeOn || silent || Sfx.muted
    val playing = model.phase == ArcadeModel.Phase.playing
    ArcadeShell(model, GameID.comedyTragedy.spec!!, accent = Lu.gold, onClose = onClose,
        backdrop = { CTTheatre(model.performer?.let { colorHex(it.hex) }, model.beat, model.weather, playing) }) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(horizontal = 14.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HUDSpace(58f)
                Box(Modifier.fillMaxWidth().height(50.dp), contentAlignment = Alignment.Center) { CTCaption(model) }
                AnimatedVisibility(showSee, enter = fadeIn(), exit = fadeOut()) { CTSeeStrip(model.item) }
                Spacer(Modifier.weight(1f))
                Box(contentAlignment = Alignment.Center) {
                    CTMasks(model)
                    model.toss?.let { (hit, seq) -> key(seq) { Box(Modifier.matchParentSize()) { CTToss(hit) } } }
                }
                Box(Modifier.fillMaxWidth().height(52.dp), contentAlignment = Alignment.Center) {
                    val shown = remember { arrayOfNulls<String>(1) }
                    model.lesson?.let { shown[0] = it }
                    androidx.compose.animation.AnimatedVisibility(model.lesson != null, enter = scaleIn(swiftSpring(0.3, 0.6)) + fadeIn(), exit = scaleOut() + fadeOut()) {
                        LuText(shown[0] ?: "", luFont(18f, Heavy), colorHex(0xffe6a0), maxLines = 3, minimumScaleFactor = 0.75f, align = TextAlign.Center,
                            modifier = Modifier
                                .drawBehind { drawRoundRect(Color.Black.opacity(0.5f), cornerRadius = CornerRadius(size.height / 2)) }
                                .padding(horizontal = 14.dp, vertical = 6.dp))
                    }
                }
                Spacer(Modifier.weight(2f))
                Row(Modifier.height(58.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    ReplayButton(enabled = !model.listening && !model.revealed && model.heard) { model.replay() }
                    SoundHint()
                    Box(
                        Modifier.size(54.dp)
                            .semantics { contentDescription = "See the music, " + (if (seeOn) "On" else "Off") }
                            .tap {
                                seeOn = !seeOn
                                LudusStore.defaults.set(ComedyModel.seeKey, seeOn)
                                Sfx.play(SfxKind.tick)
                            }
                            .drawBehind {
                                drawCircle(Color.Black.opacity(if (seeOn) 0.55f else 0.3f))
                                drawCircle(colorHex(Lu.gold), style = Stroke((if (seeOn) 3 else 1).dp.toPx()))
                            },
                        contentAlignment = Alignment.Center,
                    ) { LuText("👀", sysFont(26f)) }
                }
                Spacer(Modifier.height(6.dp))
            }
            CTCurtain(model.curtain, Modifier.fillMaxSize().fullBleed())
        }
    }
    TheatreSound(playing)
    LaunchedEffect(Unit) { if (LudusDebug.has("LUDUS_SELFCHECK")) ComedyModel.selfCheck() }
}

@Composable
private fun CTCaption(model: ComedyModel) {
    val it = model.item
    Box(
        Modifier
            .drawBehind { drawRoundRect(Color.Black.opacity(0.35f), cornerRadius = CornerRadius(size.height / 2)) }
            .padding(horizontal = 18.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        val s = it.spelled
        if (s != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) { for (n in s) NoteName(n, 30f, colorHex(Lu.ink)) }
        } else if (it.names) {
            LuText("Root: ${it.root.name}", luSerif(28f, FontWeight.Black), colorHex(Lu.ink))
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (model.listening || (!model.heard && !model.revealed)) CTNotes(model.phase == ArcadeModel.Phase.playing)
                val right = if (it.pair == null) model.chosen == it.mood else model.chosenSlot == it.pairAnswer
                val text = if (model.listening || !model.heard) (if (it.pair != null) "Listen to both…" else "Listen…")
                else if (model.revealed) (if (right) "${model.bravo} 🎉" else "Listen again…")
                else it.pair?.let { p -> "Which one was ${p.ask.word}? ${p.ask.emoji}" }
                    ?: (if (it.kind == CTKind.cadence) "How does it end?" else if (it.options.size > 2) "Which mood?" else "Happy or sad?")
                LuText(text, luFont(22f, Heavy), colorHex(Lu.ink))
            }
        }
    }
}

/**
 * "See the music": the piece's notes lit on a little keyboard, so the game can be played with the
 * sound off. Pair rounds show the two pieces side by side, numbered like the masks.
 */
@Composable
private fun CTSeeStrip(item: CTItem) {
    val p = item.pair
    val groups = if (p == null) listOf(item.events) else listOf(item.events.filter { it.at < p.split - 0.01 }, item.events.filter { it.at >= p.split - 0.01 })
    val names = listOf("C", "C sharp", "D", "E flat", "E", "F", "F sharp", "G", "A flat", "A", "B flat", "B")
    Column(
        Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "The notes: " + item.events.map { it.midi }.sorted().joinToString(", ") { names[pitchClass(it)] } }
            .drawBehind { drawRoundRect(Color.Black.opacity(0.4f), cornerRadius = CornerRadius(12.dp.toPx())) }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for ((i, g) in groups.withIndex()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)) {
                    if (groups.size > 1) LuText("${i + 1}", luFont(14f), colorHex(Lu.ink))
                    CTKeys(ctChordShape(item, g), g.minOfOrNull { it.midi }, Modifier.fillMaxWidth().widthIn(min = 150.dp).height(54.dp))
                }
            }
        }
        if ((item.kind == CTKind.block || item.kind == CTKind.arpeggio) && item.inversion == 0 && !item.seventh) {
            LuText("Count the keys up from the ★ note:  😀 4 + 3   ·   😢 3 + 4", luFont(13f, Heavy), colorHex(Lu.ink), maxLines = 1, minimumScaleFactor = 0.75f)
        }
    }
}

/** Chords are shown CLOSE, one octave up from the bass; tunes and cadences show every note they play. */
private fun ctChordShape(item: CTItem, g: List<ToneEvent>): Set<Int> {
    val bass = g.minOfOrNull { it.midi }
    if ((item.kind != CTKind.block && item.kind != CTKind.arpeggio) || bass == null) return g.map { it.midi }.toSet()
    return g.map { bass + (((it.midi - bass) % 12) + 12) % 12 }.toSet()
}

/** A little keyboard from the C at or below the lowest note to the top note, notes lit gold, the
 *  lowest (bass) note starred. */
@Composable
private fun CTKeys(notes: Set<Int>, bass: Int?, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    PtCanvas(modifier) { size ->
        val lo = notes.minOrNull() ?: return@PtCanvas
        val hi = notes.maxOrNull() ?: return@PtCanvas
        val start = lo - pitchClass(lo)
        val end = max(hi, start + 11)
        val whites = (start..end).filter { !isBlackKey(it) }
        val ww = size.width / whites.size
        fun whiteX(m: Int): Float = whites.indexOf(m).coerceAtLeast(0) * ww
        val lit = colorHex(Lu.gold)
        for (m in whites) {
            val tl = Offset(whiteX(m) + 0.5f, 0f)
            val sz = Size(ww - 1, size.height)
            drawRoundRect(if (m in notes) lit else colorHex(0xf6ecd4), tl, sz, CornerRadius(3f))
            drawRoundRect(Color.Black.opacity(0.5f), tl, sz, CornerRadius(3f), style = Stroke(1f))
            if (m == bass) drawTextPt(measurer, "★", TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Black, color = colorHex(0x6a3a00)),
                Offset(tl.x + sz.width / 2, size.height - 9))
        }
        for (m in start..end) {
            if (!isBlackKey(m)) continue
            val x = whiteX(m - 1) + ww * 0.68f
            val r = Rect(Offset(x, 0f), Size(ww * 0.64f, size.height * 0.6f))
            drawRoundRect(if (m in notes) colorHex(0xe0a020) else colorHex(0x241533), r.topLeft, r.size, CornerRadius(2f))
            if (m == bass) drawTextPt(measurer, "★", TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Black, color = Color.White), Offset(r.center.x, r.bottom - 7))
        }
    }
}

/** Little notes bouncing while the music plays. */
@Composable
private fun CTNotes(running: Boolean) {
    val up = remember { Animatable(0f) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        while (true) { up.animateTo(1f, easeInOut(0.3)); up.animateTo(0f, easeInOut(0.3)) }
    }
    val st = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold)
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        LuText("♪", st, colorHex(Lu.gold), modifier = Modifier.graphicsLayer { translationY = (3f - 7f * up.value) * density })
        LuText("♫", st, colorHex(Lu.gold), modifier = Modifier.graphicsLayer { translationY = (-4f + 7f * up.value) * density })
    }
}

/** A tiny deterministic RNG so the stars don't jump between redraws. */
private class SeededRNG(seed: ULong) {
    var state: ULong = (seed * 0x9E3779B97F4A7C15uL) or 1uL
    fun next(): ULong { state = state xor (state shl 13); state = state xor (state shr 7); state = state xor (state shl 17); return state }
}

/**
 * The theatre: a dusk sky, the stone stage wall (scaenae frons) with columns and arches, the
 * semicircle of stone seats, and oil lamps along the stage edge that flare when a mask performs.
 */
@Composable
private fun CTTheatre(lit: Color?, beat: Int, weather: CTMood?, playing: Boolean) {
    val flare = remember { Animatable(0f) }
    val first = remember { intArrayOf(beat) }
    LaunchedEffect(beat) {
        if (first[0] == beat) return@LaunchedEffect
        first[0] = beat
        flare.snapTo(1f)
        flare.animateTo(0f, easeOut(0.32))
    }
    val litK by animateFloatAsState(if (lit == null) 0f else 1f, easeInOut(0.4), label = "lit")
    val lastLit = remember { arrayOf(Color(0xffffa040)) }
    if (lit != null) lastLit[0] = lit
    val shownWeather = remember { arrayOfNulls<CTMood>(1) }
    if (weather != null) shownWeather[0] = weather
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        PtCanvas(Modifier.fillMaxSize()) { s ->
            drawRect(Brush.verticalGradient(listOf(colorHex(0x1b1b4a), colorHex(0x5a3a6e), colorHex(0xe08a5a)), 0f, s.height), Offset.Zero, s)
            // Stars
            val rng = SeededRNG(7uL)
            for (i in 0 until 40) {
                val x = (rng.next() % 1000uL).toFloat() / 1000 * s.width
                val y = (rng.next() % 1000uL).toFloat() / 1000 * s.height * 0.3f
                drawOval(Color.White.opacity(0.7f), Offset(x, y), Size(2f, 2f))
            }
            // Stage wall
            val top = s.height * 0.16f
            val bottom = s.height * 0.78f
            val stone = colorHex(0xc9a77c)
            val dark = colorHex(0x8a6a48)
            drawRect(Brush.verticalGradient(listOf(stone, dark), top, bottom), Offset(0f, top), Size(s.width, bottom - top))
            // Cornice
            drawRect(colorHex(0xe0c49a), Offset(-10f, top - 14), Size(s.width + 20, 18f))
            drawRect(dark, Offset(-10f, top + 4), Size(s.width + 20, 4f))
            // Arched doorways and columns
            val n = 4
            for (i in 0 until n) {
                val cx = s.width * (i + 0.5f) / n
                val aw = s.width / n * 0.5f
                val arch = Path().apply {
                    moveTo(cx - aw / 2, bottom)
                    lineTo(cx - aw / 2, top + s.height * 0.22f)
                    arcTo(Rect(Offset(cx, top + s.height * 0.22f), aw / 2), 180f, 180f, false)
                    lineTo(cx + aw / 2, bottom)
                }
                drawPath(arch, colorHex(0x2a1a24).opacity(0.85f))
            }
            for (i in 0..n) {
                val x = s.width * i / n
                val cw = 16f
                drawRect(colorHex(0xf0dcb8), Offset(x - cw / 2, top + 10), Size(cw, bottom - top - 10))
                for (f in 0 until 3) drawRect(dark.opacity(0.6f), Offset(x - cw / 2 + 3 + f * 4, top + 14), Size(1.2f, bottom - top - 18))
                drawRect(colorHex(0xe0c49a), Offset(x - cw / 2 - 4, top + 8), Size(cw + 8, 7f))
            }
            // Stage floor
            drawRect(Brush.verticalGradient(listOf(colorHex(0x7a4a2a), colorHex(0x4a2a16)), bottom, bottom + s.height * 0.06f),
                Offset(0f, bottom), Size(s.width, s.height * 0.06f))
            // Seats: stone arcs in the foreground
            for (i in 0 until 4) {
                val y = s.height * (0.86f + i * 0.05f)
                val p = Path().apply {
                    moveTo(-20f, y - 18)
                    quadraticTo(s.width / 2, y + 22, s.width + 20, y - 18)
                    lineTo(s.width + 20, s.height + 40); lineTo(-20f, s.height + 40); close()
                }
                drawPath(p, colorHex(if (i % 2 == 0) 0x8f7356 else 0x7a6048))
            }
        }
        // The weather over the stage once a piece is revealed: its mood.
        AnimatedVisibility(weather != null, enter = fadeIn(tween(600)), exit = fadeOut(tween(500)),
            modifier = Modifier.position(w / 2, h * 0.3f).size(w.dp, (h * 0.6f).dp)) {
            shownWeather[0]?.let { CTWeather(it, playing) }
        }
        // Lamps along the stage edge (flaring on every note while the music plays)
        Row(Modifier.fillMaxWidth().position(w / 2, h * 0.77f)) {
            for (i in 0 until 5) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    PtCanvas(Modifier.size(52.dp).graphicsLayer {
                        val k = 1f + 0.6f * flare.value
                        scaleX = k; scaleY = k
                    }) { s ->
                        val c = Offset(s.width / 2, s.height / 2)
                        val r = 14f + 12f * litK
                        val tint = (if (litK > 0) lastLit[0] else colorHex(0xffa040))
                        val core = colorHex(0xfff2b0)
                        val b = 0.15f * flare.value
                        fun br(cl: Color) = Color((cl.red + b).coerceAtMost(1f), (cl.green + b).coerceAtMost(1f), (cl.blue + b).coerceAtMost(1f), cl.alpha)
                        drawOval(thtRadial(listOf(br(core), br(tint).opacity(0.6f), br(tint).copy(alpha = 0f)), c, 0f, r), Offset.Zero, s)
                    }
                    Box(Modifier.size(18.dp, 7.dp).graphicsLayer { translationY = -18 * density }
                        .drawBehind { drawRoundRect(colorHex(0x3a2414), cornerRadius = CornerRadius(size.height / 2)) })
                }
            }
        }
    }
}

/**
 * The sky's answer to the mood once a piece is revealed: sunbeams (happy), rain (sad), a creeping
 * mist (spooky), drifting sparkles (dreamy). It moves only while the run plays.
 */
@Composable
private fun CTWeather(mood: CTMood, running: Boolean) {
    val go = remember { Animatable(0f) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        val dur = if (mood == CTMood.sad) 0.8 else 1.6
        while (true) {
            if (mood == CTMood.sad) { go.snapTo(0f); go.animateTo(1f, tween((dur * 1000).toInt(), easing = LinearEasing)) }
            else {
                go.animateTo(1f, tween(((1 - go.value) * dur * 1000).toInt().coerceAtLeast(1), easing = LinearEasing))
                go.animateTo(0f, tween((dur * 1000).toInt(), easing = LinearEasing))
            }
        }
    }
    val measurer = rememberTextMeasurer()
    PtCanvas(
        Modifier.fillMaxSize().clipToBounds()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Black.opacity(0.8f), Color.Transparent)), blendMode = BlendMode.DstIn)
            },
    ) { s ->
        val w = s.width
        val h = s.height
        val g = go.value
        when (mood) {
            CTMood.happy -> {
                drawRect(thtRadial(listOf(colorHex(0xfff0a0).opacity(0.55f), colorHex(0xfff0a0).opacity(0f)), Offset(w * 0.5f, h * 0.05f), 0f, w * 0.8f), Offset.Zero, s)
                for (i in 0 until 9) {
                    val ang = (i - 4) * 14f + (-4f + 8f * g)
                    val bh = h * 1.1f
                    val topY = h * 0.55f - bh / 2
                    rotate(ang, Offset(w / 2, topY)) {
                        drawRoundRect(colorHex(0xfff4b8).opacity(0.22f), Offset(w / 2 - 13, topY), Size(26f, bh), CornerRadius(13f))
                    }
                }
                rotate(-12f + 24f * g, Offset(w / 2, 34f)) { drawTextPt(measurer, "☀️", sysFont(64f), Offset(w / 2, 34f)) }
            }
            CTMood.sad -> {
                drawRect(colorHex(0x2a3550).opacity(0.35f), Offset.Zero, s)
                for (i in 0 until 26) {
                    val x = w * libHash(i, 5) - 26 * g
                    val y0 = h * libHash(i, 9)
                    val y = y0 - h * 0.5f + h * g
                    rotate(12f, Offset(x, y)) {
                        drawRoundRect(colorHex(0xbcd8ff).opacity(0.7f), Offset(x - 1.25f, y - 8), Size(2.5f, 16f), CornerRadius(1.25f))
                    }
                }
                drawTextPt(measurer, "🌧️", sysFont(54f), Offset(w * 0.2f, 34f))
                drawTextPt(measurer, "☁️", sysFont(60f), Offset(w * 0.78f, 40f))
            }
            CTMood.spooky -> {
                drawRect(colorHex(0x241238).opacity(0.4f), Offset.Zero, s)
                for (i in 0 until 5) {
                    val cx = w * (0.3f + 0.4f * g) + (i % 2) * 40f
                    val cy = h * (0.35f + 0.14f * i)
                    // (a soft-edged mist bank: SwiftUI's blur(14) as a radial fade)
                    scale(1f, 60f / (w * 0.7f), Offset(cx, cy)) {
                        drawCircle(thtRadial(listOf(colorHex(0xd8c8ff).opacity(0.22f), colorHex(0xd8c8ff).opacity(0.16f), colorHex(0xd8c8ff).opacity(0f)),
                            Offset(cx, cy), 0f, w * 0.35f + 14), w * 0.35f + 14, Offset(cx, cy))
                    }
                }
                drawCTMoon(Offset(w * 0.8f, 36f), 23f)
            }
            CTMood.dreamy -> {
                for (i in 0 until 16) {
                    val st = sysFont(14 + 10 * libHash(i, 3))
                    drawTextPt(measurer, if (i % 3 == 0) "✨" else "⭐️", st, Offset(w * libHash(i, 11), h * libHash(i, 13) * 0.8f + (16 - 32 * g)),
                        alpha = 0.35f + 0.6f * g)
                }
            }
        }
    }
}

/** The theatre's red curtain: two halves that swish shut between pieces and open on the next. */
@Composable
private fun CTCurtain(closed: Boolean, modifier: Modifier) {
    val k by animateFloatAsState(if (closed) 1f else 0f, if (closed) easeIn(0.3) else easeOut(0.4), label = "curtain")
    if (k <= 0f) return
    BoxWithConstraints(modifier) {
        val W = maxWidth.value
        val half = W / 2 + 6
        // Closed: each drape's centre at ∓(half/2 − 6) from the middle; open: ∓(1.5·half + 10).
        val leftC = W / 2 + (-half * 1.5f - 10) + ((-half / 2 + 6) - (-half * 1.5f - 10)) * k
        val rightC = W / 2 + (half * 1.5f + 10) + ((half / 2 - 6) - (half * 1.5f + 10)) * k
        for (c in listOf(leftC, rightC)) {
            PtCanvas(Modifier.position(c, maxHeight.value / 2).size(half.dp, maxHeight)
                .dropShadow(androidx.compose.ui.graphics.RectangleShape, Color.Black.opacity(0.5f), 8.dp)) { s ->
                val stops = (0 until 8).flatMap { i ->
                    val a = i / 8f
                    val b = a + 1 / 16f
                    listOf(a to colorHex(0x8e1a22), b to colorHex(0xc8323a))
                }.toTypedArray()
                drawRect(Brush.horizontalGradient(*stops, startX = 0f, endX = s.width), Offset.Zero, s)
                drawRect(colorHex(Lu.gold), Offset(0f, s.height - 10), Size(s.width, 10f))
            }
        }
    }
}

/**
 * The audience throws: a right pick → three flowers arc up onto the stage; a wrong pick → one soft
 * tomato lands on the boards in front of the masks (never on a face) and goes splat.
 */
@Composable
private fun CTToss(hit: Boolean) {
    val up = remember { Animatable(0f) }
    val down = remember { Animatable(0f) }
    val fade = remember { Animatable(0f) }
    var landed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        launch { delay(1700); fade.animateTo(1f, easeIn(0.4)) }
        up.animateTo(1f, easeOut(0.32))
        landed = true
        if (!hit) Sfx.play(SfxKind.thud, 0.35f)
        down.animateTo(1f, easeIn(0.28))
    }
    val measurer = rememberTextMeasurer()
    PtCanvas(Modifier.fillMaxSize()) { s ->
        val w = s.width
        val h = s.height
        val items = if (hit) listOf("💐", "🌹", "🌸") else listOf("🍅")
        val a = 1 - fade.value
        for (i in items.indices) {
            val x0 = w * (if (hit) listOf(0.2f, 0.5f, 0.8f)[i] else 0.62f)
            val x1 = w * (if (hit) listOf(0.3f, 0.52f, 0.72f)[i] else 0.5f)
            val apex = h * (if (hit) 0.15f else 0.35f)
            val land = h + (if (hit) 46 else 104)     // the tomato lands below the lesson line, on the boards
            if (!hit && landed) {
                // the splat: a squashed red blot with a few drops
                val al = 0.9f * a
                drawOval(colorHex(0xd8392b).opacity(al), Offset(x1 - 28, land - 9), Size(56f, 18f))
                for (k in 0 until 5) drawCircle(colorHex(0xe8513f).opacity(al), 3.5f, Offset(x1 + (k - 2) * 15f, land - 6f - (k % 2) * 6f))
            } else {
                val u = up.value
                val dn = down.value
                val x = x0 + (x1 - x0) * u
                val y = if (landed) apex + (land - apex) * dn else (h + 140) + (apex - (h + 140)) * u
                val rot = (if (landed) 90f + 110f * dn else 90f * u) * (if (i % 2 == 0) 1 else -1)
                rotate(rot, Offset(x, y)) { drawTextPt(measurer, items[i], sysFont(if (hit) 40f else 38f), Offset(x, y), alpha = a) }
            }
        }
    }
}

/** The masks hang on the wall: 2 big ones, then 3, then a 2×2. They sway while the run plays; the
 *  performing one bounces (comedy), droops and weeps (tragedy) or floats. */
@Composable
private fun CTMasks(model: ComedyModel) {
    val sway = remember { Animatable(0f) }
    val playing = model.phase == ArcadeModel.Phase.playing
    LaunchedEffect(playing) {
        if (playing) {
            while (true) { sway.animateTo(1f, easeInOut(1.4)); sway.animateTo(0f, easeInOut(1.4)) }
        } else sway.animateTo(0f, easeOut(0.2))
    }
    if (model.item.pair != null) CTPairMasks(model, sway) else CTMoodMasks(model, sway)
}

private fun Modifier.ctTone(sat: Float, bright: Float): Modifier =
    if (sat == 1f && bright == 0f) this else drawWithContent {
        val m = ColorMatrix().apply { setToSaturation(sat) }
        val off = bright * 255f
        m[0, 4] = off; m[1, 4] = off; m[2, 4] = off
        val p = Paint().apply { colorFilter = ColorFilter.colorMatrix(m) }
        drawIntoCanvas { c ->
            c.saveLayer(Rect(-200f, -200f, size.width + 200f, size.height + 200f), p)
            drawContent()
            c.restore()
        }
    }

/** The bronze peg a mask hangs on. */
@Composable
private fun CTPeg() {
    PtCanvas(Modifier.size(12.dp)) { s ->
        // (its little shadow, radius 1, y 1: a soft disc just below)
        drawCircle(Color.Black.opacity(0.3f), s.width / 2 + 0.5f, Offset(s.width / 2, s.height / 2 + 1))
        drawCircle(thtRadial(listOf(colorHex(0xf0c870), colorHex(0x7a5418)), Offset(s.width * 0.35f, s.height * 0.35f), 0f, 7f), s.width / 2, Offset(s.width / 2, s.height / 2))
    }
}

/** Pair rounds: two plain masks, numbered, each lighting while it sings; after the answer they show
 *  their true faces. */
@Composable
private fun CTPairMasks(model: ComedyModel, sway: Animatable<Float, *>) {
    val p = model.item.pair ?: return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        for (i in 0 until 2) {
            val mood = if (i == 0) p.first else (if (p.first == CTMood.happy) CTMood.sad else CTMood.happy)
            val isAns = i == model.item.pairAnswer
            val on = model.singing == i
            val sc by animateFloatAsState(if (on) 1.06f else 1f, swiftSpring(0.25, 0.6), label = "sing")
            Column(
                Modifier.weight(1f).heightIn(min = 262.dp)
                    .tap("Mask ${i + 1}") { model.chooseSlot(i) }
                    .ctTone(if (model.heard || model.revealed) 1f else 0.5f, 0f)
                    .graphicsLayer {
                        rotationZ = (if (i == 0) -3f else 3f) * sway.value
                        transformOrigin = TransformOrigin(0.5f, 0f)
                    },
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CTPeg()
                Box(Modifier.size(150.dp, 176.dp).feelAnchor { model.slotAnchor[i] = it }
                    .graphicsLayer { scaleX = sc; scaleY = sc }) {
                    CTMaskFace(mood, Modifier.fillMaxSize().ctTone(1f, if (on) 0.08f else 0f)
                        .dropShadow(MaskShape, if (on) colorHex(0xffd860) else Color.Black.opacity(0.5f), (if (on) 26 else 6).dp),
                        performing = model.revealed && model.performer == mood && isAns, blank = !model.revealed)
                    if (on) LuText("♪", TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Bold), colorHex(Lu.gold),
                        modifier = Modifier.align(Alignment.TopCenter).graphicsLayer { translationX = 54 * density; translationY = -14 * density })
                    if (model.revealed && model.chosenSlot == i && !isAns) LuText("✗", luFont(30f), colorHex(Lu.coral), modifier = Modifier.align(Alignment.TopEnd))
                }
                val labelBg = if (model.revealed && isAns) 0xb8f0b0 else (if (on) Lu.gold else 0xf3e6c8)
                LuText(if (model.revealed) "${i + 1} · ${mood.word}" else "${i + 1}", luFont(if (model.revealed) 18f else 26f), colorHex(Lu.inkDark),
                    modifier = Modifier.ctLabel(labelBg).padding(horizontal = 14.dp, vertical = 3.dp))
            }
        }
    }
}

private fun Modifier.ctLabel(bg: Int): Modifier = drawBehind {
    val r = CornerRadius(6.dp.toPx())
    drawRoundRect(colorHex(bg), cornerRadius = r)
    drawRoundRect(colorHex(0x6a4a28), cornerRadius = r, style = Stroke(1.5.dp.toPx()))
}

@Composable
private fun CTMoodMasks(model: ComedyModel, sway: Animatable<Float, *>) {
    val opts = model.item.options
    val cols = if (opts.size == 3) 3 else 2
    val height = if (opts.size <= 2) 262f else (if (opts.size == 3) 200f else 176f)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (row in opts.indices.chunked(cols)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (i in row) CTMaskButton(model, opts[i], height, i, sway, Modifier.weight(1f))
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun CTMaskButton(model: ComedyModel, m: CTMood, height: Float, i: Int, sway: Animatable<Float, *>, modifier: Modifier) {
    val it = model.item
    val right = model.revealed && m == it.mood
    val wrong = model.revealed && model.chosen == m && m != it.mood
    val small = it.options.size > 2
    val awake by animateFloatAsState(if (model.heard || model.revealed) 1f else 0f, easeOut(0.3), label = "awake")
    val sc by animateFloatAsState(if (right) 1.06f else 1f, swiftSpring(0.3, 0.55), label = "right")
    Column(
        modifier.heightIn(min = height.dp)
            .graphicsLayer {
                rotationZ = (if (i % 2 == 0) -3f else 3f) * sway.value
                transformOrigin = TransformOrigin(0.5f, 0f)
            }
            .tap("${m.word} mask") { model.choose(m) }
            // Asleep (greyed, still solid) until the piece has been heard to the end.
            .ctTone(0.6f + 0.4f * awake, -0.06f * (1 - awake))
            .graphicsLayer { scaleX = sc; scaleY = sc },
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CTPeg()
        Box(
            Modifier.size((if (small) 112 else 176).dp, (if (small) 128 else 204).dp)
                .feelAnchor { p -> model.moodAnchor[m] = p }
                .feelHop(model.beat, if (model.listening) 5f else 0f),
        ) {
            CTMaskFace(m, Modifier.fillMaxSize().dropShadow(MaskShape, if (right) colorHex(m.hex) else Color.Black.opacity(0.5f), (if (right) 16 else 6).dp),
                performing = model.performer == m, dim = model.revealed && !right && !wrong)
            if (wrong) LuText("✗", luFont(30f), colorHex(Lu.coral), modifier = Modifier.align(Alignment.TopEnd))
        }
        Column(Modifier.ctLabel(if (right) 0xb8f0b0 else 0xf3e6c8).padding(horizontal = 10.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            if (it.names) LuText(it.maskName(m), luSerif(if (small) 24f else 30f, FontWeight.Black), colorHex(Lu.inkDark))
            LuText(m.word, luFont(if (small) 14f else 19f), colorHex(Lu.inkDark))
        }
    }
}

/** The mask's shield outline in a w × h box. */
private fun maskPath(w: Float, h: Float): Path = Path().apply {
    moveTo(w * 0.5f, h * 0.02f)
    cubicTo(w * 0.82f, h * 0.02f, w * 0.98f, h * 0.12f, w * 0.98f, h * 0.32f)
    cubicTo(w * 0.98f, h * 0.7f, w * 0.75f, h * 0.99f, w * 0.5f, h * 0.99f)
    cubicTo(w * 0.25f, h * 0.99f, w * 0.02f, h * 0.7f, w * 0.02f, h * 0.32f)
    cubicTo(w * 0.02f, h * 0.12f, w * 0.18f, h * 0.02f, w * 0.5f, h * 0.02f)
    close()
}

private val MaskShape = GenericShape { size, _ -> addPath(maskPath(size.width, size.height)) }

/**
 * A theatre mask drawn on a canvas: a shield-shaped face with carved eye holes and an open mouth whose
 * shape is the mood. Performing: comedy bounces, tragedy weeps, the others float.
 */
@Composable
private fun CTMaskFace(mood: CTMood, modifier: Modifier, performing: Boolean = false, dim: Boolean = false, blank: Boolean = false) {
    // SwiftUI flips `t` on with a repeating animation: the drawing shows `t` at once, the bounce
    // (offset / rotation) swings 6 times.
    var t by remember { mutableStateOf(false) }
    val swing = remember { Animatable(0f) }
    LaunchedEffect(performing) {
        t = false
        swing.snapTo(0f)
        if (performing) {
            t = true
            for (k in 0 until 6) swing.animateTo(if (k % 2 == 0) 1f else 0f, easeInOut(0.3))
            swing.snapTo(1f)
        }
    }
    Box(
        modifier
            .graphicsLayer {
                val v = swing.value
                if (performing) {
                    translationY = (when (mood) {
                        CTMood.happy -> -14f * v
                        CTMood.sad -> 4f
                        else -> -8f * v
                    }) * density
                    rotationZ = when (mood) {
                        CTMood.happy -> -8f + 16f * v
                        CTMood.dreamy -> 6f - 12f * v
                        else -> 0f
                    }
                }
            }
            .ctTone(if (dim) 0.3f else 1f, if (dim) -0.2f else 0f),     // dimmed but solid
    ) {
        PtCanvas(Modifier.fillMaxSize()) { s -> drawMask(s, mood, performing && t, blank) }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMask(s: Size, mood: CTMood, t: Boolean, blank: Boolean) {
    val w = s.width
    val h = s.height
    val face = maskPath(w, h)
    val (hi, lo) = if (blank) (0xf4ead2 to 0xb8a47e) else mood.face
    drawPath(face, Brush.linearGradient(listOf(colorHex(hi), colorHex(lo)), Offset(w * 0.3f, 0f), Offset(w * 0.7f, h)))
    drawPath(face, colorHex(0x3a2414).opacity(0.6f), style = Stroke(2f))
    val hole = colorHex(0x1a0e16)
    if (blank) {
        // Calm almond eyes and a small round "o" — it's waiting to sing.
        for (cx in listOf(0.32f, 0.68f)) drawOval(hole, Offset((cx - 0.11f) * w, 0.33f * h), Size(0.22f * w, 0.09f * h))
        drawOval(hole, Offset(0.42f * w, 0.64f * h), Size(0.16f * w, 0.13f * h))
        return
    }
    // Brows + eyes
    fun eye(cx: Float, flip: Float) {
        val e = Path()
        when (mood) {
            CTMood.happy -> {   // crescent eyes, smiling
                e.moveTo((cx - 0.12f) * w, 0.4f * h)
                e.quadraticTo(cx * w, 0.26f * h, (cx + 0.12f) * w, 0.4f * h)
                e.quadraticTo(cx * w, 0.34f * h, (cx - 0.12f) * w, 0.4f * h)
            }
            CTMood.sad -> {     // eyes sloping down at the outside
                e.moveTo((cx - 0.12f * flip) * w, 0.42f * h)
                e.quadraticTo((cx - 0.02f * flip) * w, 0.48f * h, (cx + 0.12f * flip) * w, 0.34f * h)
                e.quadraticTo(cx * w, 0.33f * h, (cx - 0.12f * flip) * w, 0.42f * h)
            }
            CTMood.spooky -> e.addOval(Rect(Offset((cx - 0.1f) * w, 0.27f * h), Size(0.2f * w, 0.17f * h)))
            CTMood.dreamy -> {  // sleepy half-closed
                e.moveTo((cx - 0.12f) * w, 0.37f * h)
                e.quadraticTo(cx * w, 0.46f * h, (cx + 0.12f) * w, 0.37f * h)
                e.close()
            }
        }
        drawPath(e, hole)
        val by = if (mood == CTMood.spooky) 0.2f else 0.25f
        val brow = Path()
        if (mood == CTMood.sad) {
            brow.moveTo((cx + 0.1f * flip) * w, by * h - 7)
            brow.lineTo((cx - 0.12f * flip) * w, by * h + 5)
        } else {
            brow.moveTo((cx - 0.12f) * w, by * h)
            brow.quadraticTo(cx * w, (by - 0.06f) * h, (cx + 0.12f) * w, by * h)
        }
        drawPath(brow, colorHex(lo).opacity(0.9f), style = Stroke(3f, cap = StrokeCap.Round))
    }
    eye(0.32f, 1f); eye(0.68f, -1f)
    // Mouth
    val m = Path()
    when (mood) {
        CTMood.happy -> {
            m.moveTo(0.24f * w, 0.6f * h)
            m.quadraticTo(0.5f * w, 0.64f * h, 0.76f * w, 0.6f * h)
            m.quadraticTo(0.5f * w, (if (t) 0.98f else 0.9f) * h, 0.24f * w, 0.6f * h)
        }
        CTMood.sad -> {
            m.moveTo(0.26f * w, 0.8f * h)
            m.quadraticTo(0.5f * w, 0.56f * h, 0.74f * w, 0.8f * h)
            m.quadraticTo(0.5f * w, 0.72f * h, 0.26f * w, 0.8f * h)
        }
        CTMood.spooky -> m.addOval(Rect(Offset(0.38f * w, 0.6f * h), Size(0.24f * w, (if (t) 0.3f else 0.24f) * h)))
        CTMood.dreamy -> {
            m.moveTo(0.3f * w, 0.7f * h)
            m.cubicTo(0.43f * w, 0.62f * h, 0.57f * w, 0.78f * h, 0.7f * w, 0.7f * h)
            m.cubicTo(0.57f * w, 0.84f * h, 0.43f * w, 0.7f * h, 0.3f * w, 0.7f * h)
        }
    }
    drawPath(m, hole)
    // Cheeks
    if (mood == CTMood.happy || mood == CTMood.dreamy) {
        drawOval(colorHex(0xf08a7a).opacity(0.5f), Offset(0.12f * w, 0.5f * h), Size(0.14f * w, 0.08f * h))
        drawOval(colorHex(0xf08a7a).opacity(0.5f), Offset(0.74f * w, 0.5f * h), Size(0.14f * w, 0.08f * h))
    }
    // Tears while weeping
    if (mood == CTMood.sad && t) {
        for ((x, off) in listOf(0.24f to 0f, 0.72f to 0.5f)) {
            val y = 0.45f + (0.35f + off * 0.1f)
            val d = Path().apply {
                moveTo(x * w, (y - 0.07f) * h)
                quadraticTo((x + 0.07f) * w, (y + 0.02f) * h, x * w, (y + 0.04f) * h)
                quadraticTo((x - 0.07f) * w, (y + 0.02f) * h, x * w, (y - 0.07f) * h)
            }
            drawPath(d, colorHex(0x6ac0f0))
        }
    }
}

/** The spooky scene's full moon, drawn as on iOS (Noto's 🌕 is grey-beige; Apple's is yellow). Points. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCTMoon(c: Offset, r: Float) {
    drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(
        listOf(colorHex(0xfff4b8), colorHex(0xf6d04d), colorHex(0xd9a12c)),
        Offset(c.x - r * 0.3f, c.y - r * 0.35f), r * 1.45f), r, c)
    for ((x, y, k) in listOf(Triple(0.62f, 0.36f, 0.13f), Triple(0.34f, 0.62f, 0.1f), Triple(0.68f, 0.7f, 0.075f), Triple(0.4f, 0.3f, 0.06f))) {
        drawCircle(colorHex(0xc8922a).opacity(0.42f), 2 * r * k, Offset(c.x - r + 2 * r * x, c.y - r + 2 * r * y))
    }
}
