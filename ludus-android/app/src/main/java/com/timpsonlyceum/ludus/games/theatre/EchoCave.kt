package com.timpsonlyceum.ludus.games.theatre

import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.dicePick
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.ludus.core.AnswerMark
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.ToneEvent
import com.timpsonlyceum.ludus.core.ToneSynth
import com.timpsonlyceum.ludus.core.ToneVoice
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.rememberGameTime
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// MARK: - Echo's Cave (Theatre · Music) — sing it back by ear (EchoCaveView.swift)
//
// Deep in a cave lives Echo, a little glowing spirit who can only repeat what she hears. Singing
// crystals grow from the cave pool, BIG ones low and small ones high, each note always the same
// colour. Echo sings — mostly the openings of songs every child knows, in their real rhythms — and
// you play it back by tapping the crystals in order. A wrong crystal: she flies to the right one,
// it lights and sings, and she sings the whole tune again WITH the lights on.
//
// Continuous ladder (all off `d`):
//   1     HIGH or LOW: two crystals an octave apart, one or two notes, lit as she sings
//   1.2   songs fade in — the first phrase of the easy ones (E D C); more of each song as `d` climbs
//   2.5   LIGHTS OUT fades in (only her first note lights, as a starting pitch, until ~5)
//   3.2   a made-up tune now and then (≤ ~20%): 4 → 8 crystals, mostly steps
//   4     letter names under the crystals (they stay for the run once shown)
//   5.5   WRONG NOTE: tap the bead of the note that was wrong (one 🔁 hear-again)
//   tempo 88 → 132 bpm by 9

/** One colour per letter (C D E F G A B), C5 red again. */
private val ecHues = listOf(0xff5a5a, 0xff9a3a, 0xffd23a, 0x6ad86a, 0x3ad0c8, 0x4a9aff, 0xc36aff)
private fun ecHue(midi: Int): Int = ecHues[whiteKeyName(midi).letter]

/** White keys from `lo` to `hi` (MIDI). */
private fun ecWhites(lo: Int, hi: Int): List<Int> = (lo..hi).filter { !isBlackKey(it) }

private enum class ECStage { idle, singing, yours, done }
private enum class ECKind { highLow, song, random, oddNote }

private class EchoModel : ArcadeModel(GameID.echoCave.rawValue) {
    var pitches by mutableStateOf(listOf(60, 72))
    var tune by mutableStateOf(listOf<Int>())          // crystal indices
    var beats by mutableStateOf(listOf<Double>())      // each note's length (quarter beats)
    var kind by mutableStateOf(ECKind.highLow)
    var song by mutableStateOf<FolkSong?>(null)
    var stage by mutableStateOf(ECStage.idle)
    var lit by mutableStateOf<Int?>(null)              // the crystal ringing now
    var bead by mutableStateOf<Int?>(null)             // the note (position in the tune) sounding now
    var echoAt by mutableStateOf<Int?>(null)           // which crystal Echo hovers over (null = centre)
    var played by mutableIntStateOf(0)                 // how many notes of the tune you've got right
    var wrong by mutableStateOf<Int?>(null)
    var dark by mutableStateOf(false)                  // ear only: crystals don't light while she sings
    var showNames by mutableStateOf(false)
    var twirl by mutableIntStateOf(0)
    var sad by mutableStateOf(false)
    var lesson by mutableStateOf<String?>(null)
    var cheer by mutableStateOf<String?>(null)         // the song's name on a right echo
    // Wrong-note rounds
    var oddAt by mutableStateOf<Int?>(null)            // the note she sang wrong
    var oddSung by mutableStateOf(listOf<Int>())       // what she actually sang (crystal indices)
    var beadPicked by mutableStateOf<Int?>(null)
    var replaysLeft by mutableIntStateOf(0)
    private var bpm = 88.0
    private var token = 0

    /** About 75 s a level for a child: 8, then 6 from III, 4 from V. */
    override fun perLevel(level: Int): Int = if (level <= 2) 8 else (if (level <= 4) 6 else 4)

    override fun onBegin() { showNames = d >= 4; next(0.7) }

    val beat: Double get() = 60 / bpm

    // MARK: Building a round

    /** Weights of the four kinds at this `d`. */
    fun kindWeights(): List<Double> = listOf(
        ramp(1.0, 0.08, from = 1.2, to = 2.4) * (if (d < 3.5) 1 else 0),
        ramp(0.0, 1.0, from = 1.2, to = 2.0),
        ramp(0.0, 0.28, from = 3.2, to = 5.0),
        ramp(0.0, 0.45, from = 5.5, to = 7.0),
    )

    fun pickKind(): ECKind {
        val w = kindWeights()
        var r = LudusDice.unit() * w.sum()
        for ((i, x) in w.withIndex()) { if (r < x) return ECKind.entries[i]; r -= x }
        return ECKind.song
    }

    /** The longest opening of a song that fits `cap` notes (≥ 2 different pitches), or null. */
    fun songOpening(s: FolkSong, cap: Int): List<SongNote>? {
        var best: List<SongNote>? = null
        for (k in 1..s.written.size) {
            if (s.count(k) > cap) continue
            val o = s.opening(k)
            if (o.map { it.midi }.toSet().size >= 2) best = o
        }
        return best
    }

    class Round(val kind: ECKind, val song: FolkSong?, val pitches: List<Int>, val tune: List<Int>, val beats: List<Double>,
                val odd: Pair<Int, List<Int>>?)

    fun makeRound(k: ECKind): Round {
        when (k) {
            ECKind.highLow -> {
                val len = if (chance(1.0, from = 1.4, to = 2.2)) 2 else 1
                val t = MutableList(len) { LudusDice.below(2) }
                if (len == 2 && t[0] == t[1] && LudusDice.coin()) t[1] = 1 - t[0]
                return Round(k, null, listOf(60, 72), t, t.map { 1.5 }, null)
            }
            ECKind.random -> {
                val n = rampInt(4, 8, from = 3.2, to = 7.5)
                val ps = ecWhites(60, 72).take(n)
                val len = rampInt(3, 7, from = 3.2, to = 9.5)
                val t = mutableListOf(LudusDice.below(n))
                while (t.size < len) {
                    val nx = if (LudusDice.unit() < 0.75) t.last() + listOf(-2, -1, -1, 0, 1, 1, 2).dicePick()!! else LudusDice.below(n)
                    t.add(max(0, min(n - 1, nx)))
                }
                if (t.toSet().size == 1) t[t.size - 1] = if (t[0] == 0) 1 else t[0] - 1
                return Round(k, null, ps, t, t.map { 1.0 }, null)
            }
            ECKind.song, ECKind.oddNote -> {
                val odd = k == ECKind.oddNote
                val cap = if (odd) max(7, rampInt(7, 11, from = 5.5, to = 9.0)) else rampInt(3, 14, from = 1.2, to = 7.5)
                val pool = folkSongs.filter { s -> (!odd || s.famous) && songOpening(s, cap)?.let { !odd || it.size >= 6 } == true }
                val s = pool.filter { it.name != song?.name }.dicePick() ?: pool.dicePick() ?: folkSongs[0]
                val notes = songOpening(s, cap) ?: s.opening(1)
                // The crystals: the tune's own span (at least 3), plus decoys either side as `d` climbs.
                var lo = notes.minOf { it.midi }
                var hi = notes.maxOf { it.midi }
                val extra = if (odd) 1 else rampInt(0, 2, from = 4.0, to = 7.0)
                repeat(extra) {
                    if (lo > 60) lo = ecWhites(60, lo).dropLast(1).lastOrNull() ?: lo
                    if (hi < 72) hi = ecWhites(hi, 72).drop(1).firstOrNull() ?: hi
                }
                while (ecWhites(lo, hi).size < 3) {
                    if (hi < 72) hi = ecWhites(hi, 72).drop(1).first() else lo = ecWhites(60, lo).dropLast(1).last()
                }
                val ps = ecWhites(lo, hi)
                val t = notes.map { ps.indexOf(it.midi) }
                var oddInfo: Pair<Int, List<Int>>? = null
                if (odd) {
                    // One note (never the first two — they set the key) moved a step or two off.
                    val at = LudusDice.int(2 until t.size)
                    val sung = t.toMutableList()
                    val moves = listOf(-2, -1, 1, 2).map { t[at] + it }.filter { it >= 0 && it < ps.size }
                    sung[at] = moves.dicePick()!!
                    oddInfo = at to sung
                }
                return Round(k, s, ps, t, notes.map { it.beats }, oddInfo)
            }
        }
    }

    private fun guard(tok: Int, f: () -> Unit): () -> Unit = { if (phase == Phase.playing && token == tok) f() }

    fun next(after: Double) {
        token += 1
        val tok = token
        stage = ECStage.idle
        Main.after(after, guard(tok) {
            var k = pickKind()
            LudusDebug.int("LUDUS_EC_KIND")?.let { f -> k = ECKind.entries[f] }   // screenshots
            val r = makeRound(k)
            kind = r.kind; song = r.song; pitches = r.pitches; tune = r.tune; beats = r.beats
            oddAt = r.odd?.first; oddSung = r.odd?.second ?: emptyList()
            beadPicked = null; replaysLeft = if (r.kind == ECKind.oddNote) 1 else 0
            bpm = ramp(88.0, 132.0, to = 9.0)
            // Lights out: 0 → 70% (2.5 → 4.3), → 90% by 8. Wrong-note rounds are always dark.
            val pDark = ramp(0.0, 0.7, from = 2.5, to = 4.3) + ramp(0.0, 0.2, from = 6.5, to = 8.0)
            dark = r.kind == ECKind.oddNote || (r.kind != ECKind.highLow && LudusDice.unit() < pDark)
            showNames = showNames || d >= 4     // once learned, the names stay for the run
            played = 0; wrong = null; sad = false; lesson = null; cheer = null
            val starter = dark && r.kind != ECKind.oddNote && LudusDice.unit() < ramp(1.0, 0.0, from = 4.2, to = 5.5)
            sing(if (r.kind == ECKind.oddNote) oddSung else tune, lights = !dark, firstLit = starter) {
                stage = ECStage.yours; echoAt = null
            }
        })
    }

    /** Echo sings `notes` (crystal indices) in the round's rhythm; crystals light unless `lights` is
     *  off (`firstLit` still shows her starting note), and she floats along. */
    fun sing(notes: List<Int>, lights: Boolean, firstLit: Boolean = false, then: () -> Unit) {
        stage = ECStage.singing
        val tok = token
        var at = 0.0
        val ev = ArrayList<ToneEvent>()
        val onsets = ArrayList<Double>()
        for ((i, c) in notes.withIndex()) {
            val len = beats[i] * beat
            onsets.add(at)
            ev.add(ToneEvent(at = at, midi = pitches[c], vel = 0.72f, dur = max(0.35, len * 1.25), voice = ToneVoice.chime))
            at += len
        }
        ToneSynth.shared.play(ev)
        for ((i, c) in notes.withIndex()) {
            Main.after(onsets[i], guard(tok) {
                bead = i
                if (lights || (firstLit && i == 0)) { lit = c; echoAt = if (lights) c else null } else { lit = null; echoAt = null }
            })
        }
        Main.after(at + 0.1, guard(tok) {
            lit = null; bead = null
            then()
        })
    }

    // MARK: Playing back

    fun tap(i: Int) {
        if (phase != Phase.playing || stage != ECStage.yours || kind == ECKind.oddNote || i >= pitches.size) return
        ToneSynth.shared.play(listOf(ToneEvent(midi = pitches[i], vel = 0.75f, dur = 0.9, voice = ToneVoice.chime)))
        flash(i)
        if (tune[played] == i) {
            played += 1
            if (played == tune.size) {
                stage = ECStage.done
                twirl += 1
                Sfx.play(SfxKind.sparkle, 0.6f)
                song?.let { s -> cheer = "${s.emoji} ${s.name}!" }
                hit()
                next(if (song == null) 1.3 else 2.0)
            }
        } else {
            stage = ECStage.done
            wrong = i
            sad = true
            val want = tune[played]
            lesson = ecLesson(i, want)
            val lastHeart = miss(delay = 3.0)
            val tok = token
            // Show the right crystal, then sing the whole tune again with the lights on.
            Main.after(0.5, guard(tok) {
                echoAt = want; lit = want
                ToneSynth.shared.play(listOf(ToneEvent(midi = pitches[want], vel = 0.75f, dur = 0.9, voice = ToneVoice.chime)))
            })
            Main.after(1.5, guard(tok) {
                lit = null; dark = false
                sing(tune, lights = true) {
                    if (!lastHeart) {
                        stage = ECStage.done
                        next(0.8)
                    }
                }
            })
        }
    }

    /** Wrong-note rounds: which note (bead) was wrong? */
    fun pickBead(i: Int) {
        val odd = oddAt
        if (phase != Phase.playing || stage != ECStage.yours || kind != ECKind.oddNote || odd == null || i >= tune.size) return
        stage = ECStage.done
        beadPicked = i
        val right = i == odd
        val should = whiteKeyName(pitches[tune[odd]]).name
        val sang = whiteKeyName(pitches[oddSung[odd]]).name
        val dir = if (tune[odd] > oddSung[odd]) "higher ⬆️" else "lower ⬇️"
        var lastHeart = false
        if (right) {
            twirl += 1
            Sfx.play(SfxKind.sparkle, 0.6f)
            lesson = "Yes! Note ${odd + 1} should go $dir" + (if (showNames) " — $should, not $sang" else "")
            hit()
        } else {
            sad = true
            lesson = "It was note ${odd + 1} — it should go $dir" + (if (showNames) " ($should, not $sang)" else "")
            lastHeart = miss(delay = 3.5)
        }
        // Then she sings it the right way, lit, so the fix is heard.
        val tok = token
        Main.after(0.9, guard(tok) {
            dark = false
            sing(tune, lights = true) {
                if (!lastHeart) {
                    val s = song
                    if (s != null && right) cheer = "${s.emoji} ${s.name}!"
                    stage = ECStage.done
                    next(1.2)
                }
            }
        })
    }

    fun replayOdd() {
        if (phase != Phase.playing || stage != ECStage.yours || kind != ECKind.oddNote || replaysLeft <= 0) return
        replaysLeft -= 1
        sing(oddSung, lights = false) { stage = ECStage.yours }
    }

    private fun ecLesson(tapped: Int, want: Int): String {
        val higher = pitches[want] > pitches[tapped]
        if (kind == ECKind.highLow) return if (higher) "She sang HIGH — the small crystal" else "She sang LOW — the big crystal"
        return "Note ${played + 1} was ${if (higher) "higher ⬆️" else "lower ⬇️"}" + (if (showNames) " — ${whiteKeyName(pitches[want]).name}" else "")
    }

    var flashKey by mutableIntStateOf(0)
    var flashIdx by mutableStateOf<Int?>(null)
    private fun flash(i: Int) {
        flashIdx = i; flashKey += 1
        val k = flashKey
        Main.after(0.3) { if (flashKey == k) flashIdx = null }
    }

    /** One decision per tune (not per note): a wrong tune misses ONE note, at a random place in it. */
    private var botFor = -1
    private var botSlipAt: Int? = null
    override fun botAct(correct: Boolean) {
        if (phase != Phase.playing || stage != ECStage.yours) return
        if (botFor != token) {
            botFor = token
            botSlipAt = if (correct) null else LudusDice.botBelow(max(1, tune.size))
        }
        val odd = oddAt
        if (kind == ECKind.oddNote && odd != null) {
            val others = tune.indices.filter { it != odd }
            pickBead(if (botSlipAt == null || others.isEmpty()) odd else others.botPick()!!)
            return
        }
        if (played >= tune.size) return
        val want = tune[played]
        val wrongs = pitches.indices.filter { it != want }
        tap(if (botSlipAt != played || wrongs.isEmpty()) want else wrongs.botPick()!!)
    }

    companion object {
        /** LUDUS_SELFCHECK: the song tables match their hand-written melodies; across the ladder every
         *  round's tune lands on its own crystals, crystals are white keys in order, wrong-note
         *  rounds change exactly one note (not the first two) by a step or two. */
        fun selfCheck() {
            val m = EchoModel()
            val fails = (theatreTheoryCheck() + folkSongCheck()).toMutableList()
            val kinds = sortedMapOf<ECKind, Int>()
            for (i in 0 until 4000) {
                val lv = 1 + i % 11
                m.level = lv; m.startLevel = lv
                val k = m.pickKind()
                val r = m.makeRound(k)
                kinds[k] = (kinds[k] ?: 0) + 1
                if (r.tune.isEmpty() || r.tune.size != r.beats.size || r.tune.any { it < 0 || it >= r.pitches.size }) { fails.add("tune $k"); continue }
                if (r.pitches != r.pitches.sorted() || r.pitches.any { isBlackKey(it) } || r.pitches.first() < 60 || r.pitches.last() > 72) fails.add("crystals ${r.pitches}")
                if (r.pitches.size > 8 || r.pitches.size < 2) fails.add("crystal count ${r.pitches.size}")
                r.song?.let { s ->
                    val got = r.tune.map { r.pitches[it] }
                    val full = s.opening(s.written.size).map { it.midi }
                    if (full.take(got.size) != got) fails.add("song ${s.name}")
                    if (got.toSet().size < 2) fails.add("one-note ${s.name}")
                }
                if (k == ECKind.oddNote) {
                    val o = r.odd
                    val s = r.song
                    if (o == null || s == null) { fails.add("odd missing"); continue }
                    val diffs = r.tune.indices.filter { r.tune[it] != o.second[it] }
                    if (diffs != listOf(o.first) || o.first < 2 || abs(r.tune[o.first] - o.second[o.first]) > 2 || !s.famous) fails.add("odd ${s.name} $diffs")
                }
            }
            if ((kinds[ECKind.oddNote] ?: 0) == 0 || (kinds[ECKind.random] ?: 0) == 0 || (kinds[ECKind.song] ?: 0) < 1000) fails.add("kind mix $kinds")
            LudusDebug.log("EchoCave self-check: ${failText(fails)} (kinds $kinds)")
        }
    }
}

// MARK: View

@Composable
fun EchoCaveView(onClose: () -> Unit) {
    val model = remember { EchoModel() }
    ArcadeShell(model, GameID.echoCave.spec!!, accent = Lu.sky, onClose = onClose, backdrop = { ECCave() }) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 4.dp)) {
            val w = maxWidth.value
            Column(Modifier.fillMaxSize()) {
                HUDSpace(64f)
                Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.Center) { ECStatus(model) }
                if (model.kind == ECKind.oddNote) {
                    ECBeads(model, Modifier.padding(top = 8.dp).fillMaxWidth().height(64.dp))
                }
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    ECCrystals(model, Modifier.fillMaxSize().padding(bottom = 6.dp))
                    ECSpirit(model, Modifier.fillMaxSize())
                }
                Box(Modifier.fillMaxWidth().height(60.dp), contentAlignment = Alignment.Center) {
                    ECFooter(model, w)
                }
                Box(Modifier.height(8.dp))
            }
        }
    }
    TheatreSound(model.phase == ArcadeModel.Phase.playing)
    LaunchedEffect(Unit) { if (LudusDebug.has("LUDUS_SELFCHECK")) EchoModel.selfCheck() }
}

private sealed class ECFoot {
    data class Cheer(val text: String) : ECFoot()
    data class Lesson(val text: String) : ECFoot()
    data object Replay : ECFoot()
    data object Hint : ECFoot()
}

@Composable
private fun ECFooter(model: EchoModel, w: Float) {
    val foot = model.cheer?.let { ECFoot.Cheer(it) } ?: model.lesson?.let { ECFoot.Lesson(it) }
        ?: (if (model.kind == ECKind.oddNote && model.stage == ECStage.yours && model.replaysLeft > 0) ECFoot.Replay else ECFoot.Hint)
    AnimatedContent(foot, transitionSpec = {
        // Only the cheer springs in (Swift animates on `cheer`); the rest swap in place.
        if (targetState is ECFoot.Cheer || initialState is ECFoot.Cheer)
            ContentTransform(LudusMotion.enter(scaleIn(swiftSpring(0.35, 0.6)) + fadeIn()), LudusMotion.exit(scaleOut() + fadeOut()))
        else ContentTransform(fadeIn(tween0()), fadeOut(tween0()))
    }, contentAlignment = Alignment.Center, label = "ecFoot") { f ->
        when (f) {
            is ECFoot.Cheer -> LuText("🎶 " + f.text, luSerif(22f, FontWeight.Black), colorHex(Lu.inkDark), maxLines = 2, minimumScaleFactor = 0.7f,
                align = TextAlign.Center,
                modifier = Modifier.widthIn(max = (w - 8).dp)
                    .dropShadow(RoundedCornerShape(50), colorHex(Lu.gold).opacity(0.7f), 12.dp)
                    .drawBehind {
                        drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xffe9a0), colorHex(Lu.gold))), cornerRadius = CornerRadius(size.height / 2))
                    }
                    .padding(horizontal = 18.dp, vertical = 8.dp))
            is ECFoot.Lesson -> LuText(f.text, luFont(17f, Heavy), colorHex(0xd8f0ff), maxLines = 2, minimumScaleFactor = 0.7f, align = TextAlign.Center,
                modifier = Modifier.widthIn(max = (w - 8).dp)
                    .drawBehind { drawRoundRect(Color.Black.opacity(0.45f), cornerRadius = CornerRadius(size.height / 2)) }
                    .padding(horizontal = 14.dp, vertical = 6.dp))
            ECFoot.Replay -> ReplayButton { model.replayOdd() }
            ECFoot.Hint -> SoundHint()
        }
    }
}

private fun <T> tween0() = androidx.compose.animation.core.snap<T>()

/** "Listen…" / "Ears only!" / your progress through the tune as dots. */
@Composable
private fun ECStatus(model: EchoModel) {
    val text = when (model.stage) {
        ECStage.singing -> if (model.kind == ECKind.oddNote) "👂 One note is WRONG…" else (if (model.dark) "🌑 Lights out — listen…" else "👂 Listen…")
        ECStage.yours -> if (model.kind == ECKind.oddNote) "Which note was wrong?" else (if (model.dark) "👂 By ear — your turn!" else "Your turn!")
        else -> " "
    }
    Row(
        Modifier
            .drawBehind { drawRoundRect(Color.Black.opacity(0.3f), cornerRadius = CornerRadius(size.height / 2)) }
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LuText(text, luFont(20f), colorHex(Lu.ink), maxLines = 1, minimumScaleFactor = 0.7f, modifier = Modifier.weight(1f, fill = false))
        if (model.kind != ECKind.oddNote) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (i in 0 until model.tune.size) {
                    val c = colorHex(if (i < model.played) Lu.mint else 0x3a4a7a)
                    Box(Modifier.size(11.dp).drawBehind {
                        drawCircle(c)
                        drawCircle(Color.White.opacity(0.5f), style = Stroke(1.dp.toPx()))
                    })
                }
            }
        }
    }
}

/** Wrong-note rounds: one bead per note of the song, lighting in time as she sings; tap the bead of
 *  the note that sounded wrong. */
@Composable
private fun ECBeads(model: EchoModel, modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val n = max(1, model.tune.size)
        val size = min(44f, (maxWidth.value - 16) / n - 4)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            for (i in 0 until n) {
                val on = model.bead == i
                val picked = model.beadPicked == i
                val isOdd = model.oddAt == i && model.beadPicked != null
                val fill = if (isOdd) Lu.mint else (if (picked) Lu.coral else (if (on) 0xbfe6ff else 0x2a3a6a))
                val sc by animateFloatAsState(if (on) 1.15f else 1f, swiftSpring(0.18, 0.55), label = "bead")
                Box(
                    Modifier.width((size + 4).dp).height(60.dp)
                        .semantics { contentDescription = "Note ${i + 1}" + (if (isOdd) ", the wrong note" else if (picked) ", not this one" else "") }
                        .tap { model.pickBead(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.size(size.dp)
                            .graphicsLayer { scaleX = sc; scaleY = sc }
                            .answerMark(if (isOdd) AnswerVerdict.right else (if (picked) AnswerVerdict.wrong else null), max(16f, size * 0.45f).dp, inset = 4.dp)
                            .drawBehind {
                                drawCircle(colorHex(fill))
                                drawCircle(Color.White.opacity(0.6f), style = Stroke(1.5.dp.toPx()))
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        LuText("♪", TextStyle(fontSize = (size * 0.5f).sp, fontWeight = FontWeight.Bold),
                            colorHex(if (on || isOdd || picked) Lu.inkDark else 0xbfe6ff))
                    }
                }
            }
        }
    }
}

/** The cave: a blue-violet hollow, stalactites hanging from the roof, and a dark still pool. */
@Composable
private fun ECCave() {
    PtCanvas(Modifier.fillMaxSize()) { s ->
        val w = s.width
        val h = s.height
        drawRect(thtRadial(listOf(colorHex(0x2a3a7a), colorHex(0x141a40), colorHex(0x080a1c)), Offset(w * 0.5f, h * 0.45f), 20f, h * 0.7f), Offset.Zero, s)
        // Stalactites
        val tips = listOf(Triple(0.04f, 0.1f, 0.16f), Triple(0.14f, 0.06f, 0.24f), Triple(0.27f, 0.08f, 0.13f), Triple(0.38f, 0.05f, 0.19f),
            Triple(0.52f, 0.07f, 0.1f), Triple(0.63f, 0.06f, 0.21f), Triple(0.75f, 0.09f, 0.14f), Triple(0.86f, 0.05f, 0.26f), Triple(0.96f, 0.08f, 0.12f))
        for ((x, hw, len) in tips) {
            val p = Path().apply {
                moveTo((x - hw) * w, 0f)
                quadraticTo((x - hw * 0.3f) * w, len * 0.6f * h, x * w, len * h)
                quadraticTo((x + hw * 0.3f) * w, len * 0.6f * h, (x + hw) * w, 0f)
                close()
            }
            drawPath(p, Brush.linearGradient(listOf(colorHex(0x1a1a3a), colorHex(0x3a4a8a)), Offset(0f, 0f), Offset(0f, len * h)))
            ellipse(x * w - 2, len * h + 6, 4f, 6f, colorHex(0x8ad0ff).opacity(0.6f))
        }
        // Back wall rocks
        val rock = Path().apply {
            moveTo(0f, h * 0.62f)
            cubicTo(w * 0.3f, h * 0.52f, w * 0.7f, h * 0.68f, w, h * 0.6f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(rock, colorHex(0x10142e))
        // The pool
        drawOval(Brush.verticalGradient(listOf(colorHex(0x1a3a6a), colorHex(0x0a1630)), h * 0.86f - h * 0.1f, h * 0.86f + h * 0.1f),
            Offset(w / 2 - w * 0.65f, h * 0.86f - h * 0.1f), Size(w * 1.3f, h * 0.2f))
        drawOval(colorHex(0x6ab0ff).opacity(0.25f), Offset(w / 2 - w * 0.55f + 1, h * 0.86f - h * 0.07f + 1), Size(w * 1.1f - 2, h * 0.14f - 2), style = Stroke(2f))
    }
}

/** The crystal outline (`ECGem`). */
private fun gemPath(x: Float, y: Float, w: Float, h: Float): Path = Path().apply {
    moveTo(x + w / 2, y)
    lineTo(x + w, y + w * 0.55f)
    lineTo(x + w - w * 0.08f, y + h)
    lineTo(x + w * 0.08f, y + h)
    lineTo(x, y + w * 0.55f)
    close()
}

private val GemShape = GenericShape { size, _ -> addPath(gemPath(0f, 0f, size.width, size.height)) }

/**
 * The crystals: a row standing in the pool, each as tall as its note is low (C4 tallest, C5 smallest
 * — the same height every round) and coloured by its letter. Each column — the whole strip — is the
 * tap target. In the dark they turn to ice.
 */
@Composable
private fun ECCrystals(model: EchoModel, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val n = model.pitches.size
        val cw = maxWidth.value / max(1, n)
        val gh = maxHeight.value
        Row(Modifier.fillMaxSize().alpha(if (model.kind == ECKind.oddNote && model.stage != ECStage.done) 0.75f else 1f),
            verticalAlignment = Alignment.Bottom) {
            for (i in 0 until n) {
                val midi = model.pitches[i]
                val ch = gh * (0.3f + 0.34f * (72 - midi) / 12f)      // big = low
                val on = model.lit == i || model.flashIdx == i
                val isWrong = model.wrong == i
                val hue = if (model.dark && !on) 0xbfe6ff else ecHue(midi)
                val sc by animateFloatAsState(if (on) 1.07f else 1f, swiftSpring(0.18, 0.5), label = "gem")
                val name = whiteKeyName(midi).name
                Column(
                    Modifier.width(cw.dp).fillMaxHeight()
                        .semantics { contentDescription = if (model.showNames) "Crystal $name" else "Crystal ${i + 1} of $n" }
                        .tap { model.tap(i) },
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.Bottom),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val gw = min(cw * 0.86f, 96f)
                    Box(
                        Modifier.width(gw.dp).height(ch.dp)
                            .graphicsLayer { scaleX = sc; scaleY = sc; transformOrigin = TransformOrigin(0.5f, 1f) }
                            .then(if (on) Modifier.dropShadow(GemShape, colorHex(hue), 22.dp) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        PtCanvas(Modifier.fillMaxSize()) { s ->
                            val gem = gemPath(0f, 0f, s.width, s.height)
                            drawPath(gem, Brush.verticalGradient(listOf(colorHex(hue).opacity(if (on) 1f else 0.6f), colorHex(hue).opacity(if (on) 0.8f else 0.28f)), 0f, s.height))
                            drawPath(gem, Color.White.opacity(if (on) 0.95f else 0.45f), style = Stroke(if (on) 3f else 1.5f))
                            val r = s
                            val facets = Path().apply {
                                moveTo(r.width / 2, 0f); lineTo(r.width / 2 - r.width * 0.12f, r.height)
                                moveTo(0f, r.width * 0.55f); lineTo(r.width / 2 - r.width * 0.12f, r.width * 0.9f)
                                lineTo(r.width, r.width * 0.55f)
                            }
                            drawPath(facets, Color.White.opacity(0.3f), style = Stroke(1f))
                        }
                        // ✗ on a wrong crystal; ✓ on the right one while it lights after the miss.
                        if (isWrong) AnswerMark(AnswerVerdict.wrong, 34.dp)
                        else if (model.wrong != null && model.lit == i) AnswerMark(AnswerVerdict.right, 34.dp)
                    }
                    LuText(if (model.showNames) name else " ", luSerif(20f, FontWeight.Black), colorHex(0xd8ecff))
                }
            }
        }
    }
}

/**
 * Echo: a round glowing spirit with big eyes, a wispy tail, and a mouth that opens into an "o" as
 * she sings. She floats over the crystal she's singing, twirls when echoed right, droops on a miss.
 */
@Composable
private fun ECSpirit(model: EchoModel, modifier: Modifier) {
    val spin = remember { Animatable(0f) }
    val first = remember { intArrayOf(model.twirl) }
    LaunchedEffect(model.twirl) {
        if (first[0] == model.twirl) return@LaunchedEffect
        first[0] = model.twirl
        if (LudusMotion.reduced) return@LaunchedEffect   // Reduce Motion: no twirl
        spin.animateTo(spin.value + 360f, easeInOut(0.7))
    }
    val time = rememberGameTime(model.phase)
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val gw = maxWidth.value
        val gh = maxHeight.value
        val n = model.pitches.size
        val cw = gw / max(1, n)
        val x = model.echoAt?.let { (it + 0.5f) * cw } ?: (gw / 2)
        val ax by animateFloatAsState(min(max(x, 55f), gw - 55f), swiftSpring(0.35, 0.7), label = "echoX")
        val sadK by animateFloatAsState(if (model.sad) 1f else 0f, swiftSpring(0.4, 0.6), label = "echoSad")
        val singing = model.stage == ECStage.singing && model.lit != null
        val glowHex = model.lit?.let { if (it < model.pitches.size) ecHue(model.pitches[it]) else 0xbfe6ff } ?: 0xbfe6ff
        val sad = model.sad
        Box(
            Modifier.position(ax, gh * 0.2f).size(110.dp, 120.dp)
                .graphicsLayer {
                    val t = time.value
                    rotationZ = spin.value
                    translationY = (sadK * 14f + (1 - sadK) * (sin(t * 2) * 6).toFloat()) * density
                },
        ) {
            PtCanvas(Modifier.fillMaxSize()) { s ->
                val t = time.value
                val w = s.width
                val h = s.height
                val glow = colorHex(glowHex)
                // Halo
                drawOval(thtRadial(listOf(glow.opacity(0.55f), glow.copy(alpha = 0f)), Offset(w / 2, h * 0.42f), 4f, w * 0.5f),
                    Offset.Zero, Size(w, h * 0.85f))
                // Wispy tail
                val tail = Path().apply {
                    moveTo(w * 0.32f, h * 0.55f)
                    quadraticTo(w * 0.3f, h * 0.85f, w * 0.5f + (sin(t * 3) * 10).toFloat(), h * 0.98f)
                    quadraticTo(w * 0.7f, h * 0.8f, w * 0.68f, h * 0.55f)
                }
                drawPath(tail, colorHex(0xe8f6ff).opacity(0.85f))
                // Body
                ellipse(w * 0.22f, h * 0.14f, w * 0.56f, h * 0.52f, thtRadial(listOf(Color.White, colorHex(0xcfeaff)), Offset(w * 0.42f, h * 0.3f), 2f, w * 0.4f))
                // Eyes
                val eyeY = h * 0.34f
                if (sad) {
                    for (ex in listOf(0.4f, 0.6f)) {
                        drawLine(colorHex(0x1a2048), Offset((ex - 0.05f) * w, eyeY - 2), Offset((ex + 0.05f) * w, eyeY + 3), 3f, StrokeCap.Round)
                    }
                } else {
                    for (ex in listOf(0.4f, 0.6f)) {
                        ellipse(ex * w - 6, eyeY - 8, 12f, 16f, colorHex(0x1a2048))
                        ellipse(ex * w - 3, eyeY - 6, 5f, 5f, Color.White)
                    }
                }
                // Cheeks
                ellipse(w * 0.3f, h * 0.42f, 10f, 6f, colorHex(0xffa0c0).opacity(0.7f))
                ellipse(w * 0.7f - 10, h * 0.42f, 10f, 6f, colorHex(0xffa0c0).opacity(0.7f))
                // Mouth: "o" while singing, smile otherwise, wobble when sad
                if (singing) {
                    ellipse(w * 0.5f - 6, h * 0.45f, 12f, 13f, colorHex(0x6a2a4a))
                } else {
                    val m = Path().apply {
                        moveTo(w * 0.45f, h * (if (sad) 0.5f else 0.47f))
                        quadraticTo(w * 0.5f, h * (if (sad) 0.45f else 0.52f), w * 0.55f, h * (if (sad) 0.5f else 0.47f))
                    }
                    drawPath(m, colorHex(0x6a2a4a), style = Stroke(2.5f, cap = StrokeCap.Round))
                }
                if (singing) {
                    drawTextPt(measurer, "♪", TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = glow),
                        Offset(w * 0.85f, h * 0.12f - (sin(t * 6) * 4).toFloat()))
                }
            }
        }
    }
}
