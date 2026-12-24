package com.timpsonlyceum.ludus.games.theatre

import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.dicePick
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.timpsonlyceum.ludus.core.AnswerMark
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.GameID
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
import com.timpsonlyceum.ludus.core.ToneEvent
import com.timpsonlyceum.ludus.core.ToneSynth
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.roundedDown
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.LocalLudusHUDOnTop
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

// MARK: - Piano Mouse (Theatre · Music) (PianoMouseView.swift)
//
// A mouse lives INSIDE a grand piano and hides cheese under the keys. The sheet on the music desk
// says which key — or the piano PLAYS it and you find it by ear; tap it — every key plays. Right:
// the mouse scampers along the key rail and nibbles the cheese. Wrong: she jumps in fright, runs to
// the right key, the key lights green with its name and sounds, and the sheet explains.
//
// Continuous ladder (all off `d`; new kinds fade in, old ones stay as review):
//   1 the WHITE key that shines · 1.8 BLACK/WHITE, HIGHEST/LOWEST · 2.2 👂 two glowing keys ·
//   2.6 C D E F by the black-key groups · 3.5 any letter · 4 👂 within a group · 4.8 sharps & flats ·
//   5.8 treble staff · 6.4 👂 anywhere vs C · 7 intervals up · 7.8 👂 a tune by ear · 8.5 intervals
//   down · 9 the bass clef. The keyboard is one octave (C–B) until the staff arrives, then C4–G5.

private sealed class PMTask {
    data class glow(val k: Int) : PMTask()
    data class color(val black: Boolean) : PMTask()
    data class end(val high: Boolean) : PMTask()
    data class name(val s: Spelled, val hint: Boolean) : PMTask()
    data class staff(val step: Int, val note: Spelled, val bass: Boolean) : PMTask()
    data class interval(val from: Int, val steps: Int, val down: Boolean) : PMTask()
    /** Find the key you hear among `candidates` (empty = anywhere); `ref` is a lit, named key played first. */
    data class ear(val target: Int, val candidates: List<Int>, val ref: Int?) : PMTask()
    /** Play the heard tune from its lit first key, heard in its rhythm (`beats`); `song` names it. */
    data class tune(val notes: List<Int>, val beats: List<Double>, val song: String?) : PMTask()

    val isTune: Boolean get() = this is tune
    val isEar: Boolean get() = this is ear || this is tune
}

private data class PMQuestion(val task: PMTask, val keys: IntRange, val answers: Set<Int>)

private val pmNameHint = listOf(
    "C sits just left of the 2 black keys", "D sits between the 2 black keys", "E sits just right of the 2 black keys",
    "F sits just left of the 3 black keys", "G is the 1st key inside the 3 black keys", "A is the 2nd key inside the 3 black keys",
    "B sits just right of the 3 black keys",
)

/** How a note's name is said aloud ("B♭" → "B flat"). */
private fun pmSpoken(s: Spelled): String = Spelled.letters[s.letter] + (if (s.acc > 0) " sharp" else if (s.acc < 0) " flat" else "")

/** MIDI of a staff step above middle C (0 = C4, 1 = D4 … 11 = G5; −7 = C3) plus an accidental. */
private fun pmStaffMidi(step: Int, acc: Int): Int {
    val oct = (step.toDouble() / 7).roundedDown().toInt()
    val l = step - 7 * oct
    return 60 + 12 * oct + Spelled.naturalPC[l] + acc
}

private fun pmLetter(step: Int): Int = ((step % 7) + 7) % 7

/** Tier starts (index = kind): glow, colour/end, ear-2, easy names, any letter, ear-group,
 *  sharps/flats, staff, ear-anywhere, interval up, tune, interval down, bass clef. */
private val pmStarts = listOf(1.0, 1.8, 2.2, 2.6, 3.5, 4.0, 4.8, 5.8, 6.4, 7.0, 7.8, 8.5, 9.0)

private class PianoMouseModel : ArcadeModel(GameID.pianoMouse.rawValue) {
    var q by mutableStateOf(PMQuestion(PMTask.glow(64), 60..71, setOf(64)))
    var mouseKey by mutableIntStateOf(64)
    var mouseMood by mutableStateOf(StageMouseMood.calm)
    var cheeseKey by mutableStateOf<Int?>(null)
    var wrongKey by mutableStateOf<Int?>(null)
    var reveal by mutableStateOf(setOf<Int>())
    var revealText by mutableStateOf<String?>(null)
    var nibble by mutableIntStateOf(0)
    var fright by mutableIntStateOf(0)
    var locked by mutableStateOf(false)
    var tunePos by mutableIntStateOf(0)              // notes of a tune played right so far
    var goodKey by mutableStateOf<Int?>(null)        // a right note mid-tune flashes green
    var listening by mutableStateOf(false)           // the piano is playing the question
    var preview by mutableStateOf<Int?>(null)        // a candidate key sounding (and lit) before the mystery note
    var mystery by mutableStateOf(false)             // the mystery note itself is sounding
    private var token = 0

    /** About 75 s a level for a child: 12, then 10 from V. */
    override fun perLevel(level: Int): Int = if (level <= 4) 12 else 10

    override fun onBegin() { mouseMood = StageMouseMood.calm; next() }

    /** One octave until staff reading arrives, then middle C up to G5. */
    val range: IntRange get() = if (d >= 5.5) 60..79 else 60..71

    /** Weights per kind; the shiny-key warm-up is gone once d passes 2. */
    fun weights(): List<Double> {
        val w = tierWeights(pmStarts).toMutableList()
        if (d > 2) w[0] = 0.0
        return w
    }

    fun make(kind: Int): PMQuestion {
        val keys = range
        val all = keys.toList()
        val whites = all.filter { !isBlackKey(it) }
        val blacks = all.filter { isBlackKey(it) }
        fun one(t: PMTask, a: Set<Int>, k: IntRange? = null) = PMQuestion(t, k ?: keys, a)
        when (kind) {
            0 -> {
                val k = if (chance(0.3, from = 1.6, to = 3.0)) blacks.dicePick()!! else whites.dicePick()!!
                return one(PMTask.glow(k), setOf(k))
            }
            1 -> {
                if (LudusDice.coin()) {
                    val black = LudusDice.coin()
                    return one(PMTask.color(black), all.filter { isBlackKey(it) == black }.toSet())
                }
                val high = LudusDice.coin()
                return one(PMTask.end(high), setOf(if (high) keys.last else keys.first))
            }
            2 -> {
                // Two glowing white keys, far apart at first (a 6th+), a step apart by ~4.5.
                val minGap = rampInt(5, 1, from = 2.2, to = 4.5)
                val ws = whites.take(8)
                var a: Int
                var b: Int
                do {
                    a = LudusDice.below(ws.size); b = LudusDice.below(ws.size)
                } while (abs(a - b) < minGap || abs(a - b) > max(minGap + 2, 3) || abs(ws[a] - ws[b]) < 2)   // never a half step
                val c = listOf(ws[a], ws[b]).sorted()
                val t = c.dicePick()!!
                return one(PMTask.ear(t, c, null), setOf(t))
            }
            3, 4 -> {
                val easy = kind == 3
                val s = if (easy) Spelled(listOf(0, 0, 1, 2, 3).dicePick()!!) else Spelled(LudusDice.below(7))
                val hint = LudusDice.unit() < ramp(1.0, 0.0, from = 3.5, to = 5.0)    // review at the top goes bare
                return one(PMTask.name(s, hint), all.filter { pitchClass(it) == s.pc }.toSet())
            }
            5 -> {
                // A group: 3–4 neighbouring white keys, or (later) the 2 or 3 black keys of a group.
                val blackGroup = chance(0.35, from = 5.5, to = 7.0)
                val c: List<Int>
                if (blackGroup) {
                    c = if (LudusDice.coin()) listOf(61, 63) else listOf(66, 68, 70)
                } else {
                    val n = rampInt(3, 4, from = 4.0, to = 5.5)
                    val i = LudusDice.int(0..(min(whites.size, 8) - n))
                    c = whites.subList(i, i + n).toList()
                }
                val t = c.dicePick()!!
                return one(PMTask.ear(t, c, null), setOf(t))
            }
            6 -> {
                val (sh, fl) = blackKeyNames(listOf(1, 3, 6, 8, 10).dicePick()!!)
                val s = if (LudusDice.coin()) sh else fl
                return one(PMTask.name(s, false), all.filter { pitchClass(it) == s.pc }.toSet())
            }
            7, 12 -> {
                val bass = kind == 12
                val lo = if (bass) -7 else 0
                val hi = if (bass) 0 else rampInt(4, 11, from = 5.8, to = 7.8)
                val step = LudusDice.int(lo..hi)
                val k: IntRange = if (bass) 48..64 else keys
                var acc = 0
                if (chance(0.45, from = 8.0, to = 10.0)) {
                    val letter = pmLetter(step)
                    val sharpOK = letter in listOf(0, 1, 3, 4, 5)
                    val flatOK = letter in listOf(1, 2, 4, 5, 6)
                    acc = if (sharpOK && (!flatOK || LudusDice.coin())) 1 else (if (flatOK) -1 else 0)
                    if (pmStaffMidi(step, acc) !in k) acc = 0
                }
                return one(PMTask.staff(step, Spelled(pmLetter(step), acc), bass), setOf(pmStaffMidi(step, acc)), k)
            }
            8 -> {
                // Anywhere, against a reference: C4 played (and lit) first, then a note up to C5.
                val pool = if (chance(0.3, from = 7.5, to = 9.5)) (61..72).toList() else listOf(62, 64, 65, 67, 69, 71, 72)
                val t = pool.dicePick()!!
                return one(PMTask.ear(t, emptyList(), 60), setOf(t), 60..72)
            }
            10 -> {
                // A tune by ear: a song's first phrase, or a made-up stepwise one, from its lit first key.
                if (LudusDice.coin()) {
                    val s = folkSongs.filter { f -> f.phrases[0].map { it.midi }.toSet().size >= 2 }.dicePick()
                    if (s != null) {
                        val notes = s.phrases[0].map { it.midi }
                        return one(PMTask.tune(notes, s.phrases[0].map { it.beats }, s.name), setOf(notes[0]))
                    }
                }
                val n = rampInt(3, 5, from = 7.8, to = 9.5)
                val ws = whites.take(8)
                var i = LudusDice.below(ws.size)
                val notes = mutableListOf(ws[i])
                while (notes.size < n) {
                    i = max(0, min(ws.size - 1, i + listOf(-2, -1, 1, 1, 2).dicePick()!!))
                    notes.add(ws[i])
                }
                if (notes.toSet().size == 1) notes[n - 1] = ws[if (i == 0) 1 else i - 1]
                return one(PMTask.tune(notes, notes.map { 1.0 }, null), setOf(notes[0]))
            }
            else -> {
                val down = kind == 11
                val n = LudusDice.int(2..rampInt(4, 8, from = 7.0, to = 9.0))
                val i = if (down) LudusDice.int((n - 1) until whites.size) else LudusDice.int(0..(whites.size - n))
                val from = whites[i]
                val to = whites[if (down) i - (n - 1) else i + (n - 1)]
                return one(PMTask.interval(from, n, down), setOf(to))
            }
        }
    }

    fun pick(avoid: PMTask?): PMQuestion {
        var nq: PMQuestion
        var tries = 0
        do {
            val w = weights()
            var r = LudusDice.unit() * max(0.0001, w.sum())
            var kind = 3
            for ((i, x) in w.withIndex()) { if (r < x) { kind = i; break }; r -= x }
            LudusDebug.int("LUDUS_PM_KIND")?.let { k -> if (avoid != null) kind = k }   // screenshots
            nq = make(kind)
            tries += 1
        } while (nq.task == avoid && tries < 6)
        return nq
    }

    private fun guard(tok: Int, f: () -> Unit): () -> Unit = { if (phase == Phase.playing && token == tok) f() }

    private fun next() {
        token += 1
        q = pick(q.task)
        cheeseKey = null; wrongKey = null; reveal = emptySet(); revealText = null; locked = false; mouseMood = StageMouseMood.calm
        tunePos = 0; goodKey = null; listening = false; preview = null; mystery = false
        when (val t = q.task) {
            is PMTask.glow -> mouseKey = t.k
            is PMTask.interval -> mouseKey = t.from
            is PMTask.tune -> mouseKey = t.notes[0]
            else -> if (mouseKey !in q.keys) mouseKey = q.keys.first + 4
        }
        // Ear questions: the piano plays it (after a word of warning while that's still new).
        if (q.task.isEar) {
            locked = true; listening = true
            if (d < 4.6) LibraryVoice.say("Listen! Which key is it?") { playQuestion(0.2) } else playQuestion(0.6)
            return
        }
        // Pre-readers hear the job (voice), until the sheet is all notation.
        if (d < 6) {
            when (val t = q.task) {
                is PMTask.glow -> if (d < 1.6) LibraryVoice.say("Tap the shiny key")
                is PMTask.color -> LibraryVoice.say(if (t.black) "Tap a black key" else "Tap a white key")
                is PMTask.end -> LibraryVoice.say(if (t.high) "Tap the highest key" else "Tap the lowest key")
                is PMTask.name -> LibraryVoice.say("Find ${pmSpoken(t.s)}")
                else -> {}
            }
        }
    }

    /** Plays an ear/tune question; the keys unlock once it has been heard. */
    fun playQuestion(after: Double = 0.0) {
        val tok = token
        Main.after(after, guard(tok) {
            listening = true; locked = true
            var len = 0.0
            when (val t = q.task) {
                is PMTask.ear -> {
                    // Never a perfect-pitch test: the glowing candidates each sound (and light) low →
                    // high first — or the lit C does — and only then the mystery note.
                    val refs = t.ref?.let { listOf(it) } ?: t.candidates.sorted()
                    val gap = 0.7
                    val ev = refs.mapIndexed { i, m -> ToneEvent(at = i * gap, midi = m, vel = 0.68f, dur = 0.6) }.toMutableList()
                    val mysteryAt = refs.size * gap + 0.55
                    ev.add(ToneEvent(at = mysteryAt, midi = t.target, vel = 0.78f, dur = 1.0))
                    len = ToneSynth.shared.play(ev)
                    for ((i, k) in refs.withIndex()) Main.after(i * gap, guard(tok) { preview = k })
                    Main.after(mysteryAt - 0.25, guard(tok) { preview = null; mystery = true })
                }
                is PMTask.tune -> {
                    val beat = ramp(0.55, 0.4, from = 7.8, to = 10.0)
                    var at = 0.0
                    val ev = ArrayList<ToneEvent>()
                    for ((m, b) in t.notes.zip(t.beats)) { ev.add(ToneEvent(at = at, midi = m, vel = 0.72f, dur = b * beat * 1.05)); at += b * beat }
                    len = ToneSynth.shared.play(ev)
                }
                else -> {}
            }
            Main.after(max(0.3, len - 0.4), guard(tok) {
                listening = false; mystery = false; preview = null
                if (revealText == null && cheeseKey == null) locked = false
            })
        })
    }

    fun hearAgain() {
        if (phase != Phase.playing || listening || revealText != null || cheeseKey != null) return
        if (q.task.isEar) playQuestion()
    }

    fun press(k: Int) {
        if (phase != Phase.playing || locked || k !in q.keys) return
        ToneSynth.shared.note(k, vel = 0.75f)
        val t = q.task
        if (t is PMTask.tune) {
            if (t.notes[tunePos] == k) {
                tunePos += 1
                mouseKey = k
                if (tunePos == t.notes.size) win(k) else flashGood(k)
            } else lose(k)
            return
        }
        if (k in q.answers) win(k) else lose(k)
    }

    private fun flashGood(k: Int) {
        goodKey = k
        Main.after(0.3) { if (goodKey == k) goodKey = null }
    }

    private fun win(k: Int) {
        locked = true
        if (abs(k - mouseKey) > 2) Sfx.play(SfxKind.whoosh, 0.4f)
        mouseKey = k
        cheeseKey = k
        (q.task as? PMTask.tune)?.song?.let { revealText = "🎶 $it!" }
        Main.after(0.4) {
            if (phase != Phase.playing) return@after
            nibble += 1; mouseMood = StageMouseMood.glee
            Sfx.play(SfxKind.chomp, 0.7f)
        }
        hit()
        val tok = token
        Main.after(if (revealText == null) 1.1 else 1.7, guard(tok) { next() })
    }

    private fun lose(k: Int) {
        locked = true
        wrongKey = k
        mouseMood = StageMouseMood.scared
        fright += 1
        // Show the answer nearest the tap (a whole colour shows all of them; a tune shows the note it wanted).
        val task = q.task
        val show: List<Int> = when (task) {
            is PMTask.color -> q.answers.toList()
            is PMTask.tune -> listOf(task.notes[tunePos])
            else -> listOf(q.answers.minByOrNull { abs(it - k) }!!)
        }
        reveal = show.toSet()
        revealText = teach(k)
        val tok = token
        var wait = 2.3
        val ref = (task as? PMTask.ear)?.ref
        val ans = show.firstOrNull()
        if (ref != null && ans != null) {
            // Against the reference: C (lit blue) then the answer (lit green), so the gap is heard.
            wait = 3.0
            Main.after(0.45, guard(tok) {
                mouseKey = ans
                ToneSynth.shared.play(listOf(ToneEvent(at = 0.0, midi = ref, vel = 0.66f, dur = 0.7), ToneEvent(at = 0.85, midi = ans, vel = 0.72f, dur = 1.0)))
            })
        } else {
            Main.after(0.35, guard(tok) {
                val first = show.firstOrNull() ?: return@guard
                mouseKey = first
                ToneSynth.shared.note(first, vel = 0.65f)
            })
        }
        if (task is PMTask.tune) {
            // Hear the whole tune again (in its rhythm), now that the next note is showing.
            val beat = 0.5
            wait = 3.0 + task.beats.sum() * beat
            Main.after(1.3, guard(tok) {
                var at = 0.0
                val ev = ArrayList<ToneEvent>()
                for ((m, b) in task.notes.zip(task.beats)) { ev.add(ToneEvent(at = at, midi = m, vel = 0.7f, dur = b * beat * 1.05)); at += b * beat }
                ToneSynth.shared.play(ev)
            })
        }
        val last = miss(delay = wait - 0.1)
        if (last) return
        Main.after(wait, guard(tok) { next() })
    }

    /** What a miss teaches, per task. */
    private fun teach(k: Int): String = when (val t = q.task) {
        is PMTask.glow -> "This key was shining ✨"
        is PMTask.color -> if (t.black) "Black keys are the short dark ones" else "White keys are the long ones"
        is PMTask.end -> if (t.high) "High notes live on the right ➡️" else "Low notes live on the left ⬅️"
        is PMTask.name -> {
            val s = t.s
            if (s.acc != 0) {
                val (sh, fl) = blackKeyNames(s.pc)
                "${if (s.acc > 0) "♯ = the key just to the right" else "♭ = the key just to the left"} · ${sh.name} = ${fl.name}"
            } else if (t.hint) {
                // The sheet already shows the hint: don't just repeat it, point at the key.
                "Here is ${s.name} — spot the ${if (s.letter < 3) 2 else 3} black keys first"
            } else pmNameHint[s.letter]
        }
        is PMTask.staff -> {
            val step = t.step
            val line = if (t.bass) (if (step == 0) "on its own little line above" else null)
            else (if (step == 0) "on its own little line below" else if (step == 1) "just under the bottom line" else null)
            val where = line ?: (if ((step - (if (t.bass) -10 else 2)) % 2 == 0) "on a line" else "in a space")
            "That note is ${t.note.name} — $where"
        }
        is PMTask.interval -> "${whiteKeyName(t.from).name} is 1 — count ${t.steps} white keys ${if (t.down) "down" else "up"}"
        is PMTask.ear -> {
            val tt = t.target
            val name = if (isBlackKey(tt)) blackKeyNames(pitchClass(tt)).first.name else whiteKeyName(tt).name
            val ref = t.ref
            if (ref != null) {
                val steps = (ref..tt).count { !isBlackKey(it) }
                if (isBlackKey(tt)) "It was $name — the black key just right of ${whiteKeyName(tt - 1).name}"
                else "It was $name — ${intervalName(steps)} up from C"
            } else if (t.candidates.size == 2) {
                if (tt > k) "It was the HIGHER one ➡️" else "It was the LOWER one ⬅️"
            } else "It was ${if (tt > k) "higher ⬆️" else "lower ⬇️"}" + (if (d >= 2.4) " — $name" else "")
        }
        is PMTask.tune -> {
            val want = t.notes[tunePos]
            val name = whiteKeyName(want).name
            if (tunePos == 0) "The tune starts on the blue key — $name"
            else {
                val prev = t.notes[tunePos - 1]
                if (want == prev) "Note ${tunePos + 1} stays on $name" else "Note ${tunePos + 1} goes ${if (want > prev) "up ⬆️" else "down ⬇️"} to $name"
            }
        }
    }

    /** One decision per question (not per note): a wrong tune misses ONE note, at a random place;
     *  an ear slip picks one of the other glowing keys (the child's real choice), not any key. */
    private var botFor = -1
    private var botSlipAt: Int? = null
    override fun botAct(correct: Boolean) {
        if (phase != Phase.playing || locked) return
        val task = q.task
        if (botFor != token) {
            botFor = token
            val n = if (task is PMTask.tune) task.notes.size else 1
            botSlipAt = if (correct) null else LudusDice.botBelow(n)
        }
        var right = q.answers.toList()
        var good = botSlipAt == null
        if (task is PMTask.tune) { right = listOf(task.notes[tunePos]); good = botSlipAt != tunePos }
        var wrong = q.keys.filter { it !in right && (task.isTune || it !in q.answers) }
        if (task is PMTask.ear && task.candidates.size > 1) wrong = task.candidates.filter { it !in right }
        (if (good || wrong.isEmpty()) right else wrong).botPick()?.let { press(it) }
    }

    companion object {
        /** LUDUS_SELFCHECK: every generated question at every difficulty has a reachable answer and
         *  the answers are exactly the keys described. */
        fun selfCheck() {
            val m = PianoMouseModel()
            val fails = (theatreTheoryCheck() + folkSongCheck()).toMutableList()
            // Hand-checked staff spots.
            for ((s, a, want) in listOf(Triple(0, 0, 60), Triple(2, 0, 64), Triple(6, 0, 71), Triple(7, 0, 72), Triple(9, 0, 76), Triple(11, 0, 79),
                Triple(3, 1, 66), Triple(6, -1, 70), Triple(-7, 0, 48), Triple(-10, 0, 43), Triple(-4, 0, 53), Triple(-2, 0, 57))) {
                if (pmStaffMidi(s, a) != want) fails.add("staff $s,$a")
            }
            if (blackKeyNames(pitchClass(66)).second.name != "G♭") fails.add("66 = G♭")
            val seen = HashSet<String>()
            for (i in 0 until 4000) {
                val lv = 1 + i % 11
                m.level = lv; m.startLevel = lv
                if (m.d > 2 && m.weights()[0] > 0) fails.add("glow past 2")
                val q = m.pick(null)
                if (q.answers.isEmpty() || !q.keys.toSet().containsAll(q.answers)) { fails.add("answers L$lv ${q.task}"); continue }
                when (val t = q.task) {
                    is PMTask.glow -> { seen.add("glow"); if (q.answers != setOf(t.k) || m.d > 2) fails.add("glow") }
                    is PMTask.color -> if (q.answers != q.keys.filter { isBlackKey(it) == t.black }.toSet()) fails.add("color")
                    is PMTask.end -> if (q.answers != setOf(if (t.high) q.keys.last else q.keys.first) || isBlackKey(q.keys.last)) fails.add("end")
                    is PMTask.name -> if (q.answers != q.keys.filter { pitchClass(it) == t.s.pc }.toSet()) fails.add("name ${t.s.name}")
                    is PMTask.staff -> {
                        seen.add(if (t.bass) "bass" else "staff")
                        if (q.answers != setOf(pmStaffMidi(t.step, t.note.acc)) || t.note.letter != pmLetter(t.step)) fails.add("staff ${t.step}")
                        if (if (t.bass) !(t.step >= -7 && t.step <= 0) else !(t.step >= 0 && t.step <= 11)) fails.add("staff range ${t.step}")
                    }
                    is PMTask.interval -> {
                        val to = q.answers.first()
                        val whites = q.keys.filter { !isBlackKey(it) && it >= min(t.from, to) && it <= max(t.from, to) }
                        if (isBlackKey(t.from) || isBlackKey(to) || whites.size != t.steps || (if (t.down) to >= t.from else to <= t.from)) fails.add("interval")
                    }
                    is PMTask.ear -> {
                        val c = t.candidates
                        seen.add(if (t.ref != null) "ear-any" else "ear-${c.size}")
                        if (q.answers != setOf(t.target) || (c.isNotEmpty() && t.target !in c) || c.toSet().size != c.size) fails.add("ear ${t.target} $c")
                        val ref = t.ref
                        if (ref != null && (t.target <= ref || t.target > ref + 12 || q.keys != ref..(ref + 12))) fails.add("ear ref ${t.target}")
                        if (c.size == 2 && abs(c[0] - c[1]) < 2) fails.add("ear pair $c")
                    }
                    is PMTask.tune -> {
                        seen.add("tune")
                        if (t.beats.size != t.notes.size || t.beats.any { it <= 0 }) fails.add("tune beats")
                        val song = t.song
                        if (song != null && folkSongs.firstOrNull { it.name == song }?.phrases?.get(0)?.map { it.beats } != t.beats) fails.add("tune rhythm $song")
                        if (t.notes.size < 3 || !t.notes.all { it in q.keys } || q.answers != setOf(t.notes[0]) || t.notes.toSet().size < 2) fails.add("tune ${t.notes}")
                        if (song != null && folkSongs.firstOrNull { it.name == song }?.phrases?.get(0)?.map { it.midi } != t.notes) fails.add("tune song $song")
                    }
                }
            }
            for (k in listOf("glow", "staff", "bass", "ear-2", "ear-any", "tune")) if (k !in seen) fails.add("never saw $k")
            LudusDebug.log("PianoMouse self-check: ${failText(fails)}")
        }
    }
}

// MARK: View

@Composable
fun PianoMouseView(onClose: () -> Unit) {
    val model = remember { PianoMouseModel() }
    ArcadeShell(model, GameID.pianoMouse.spec!!, accent = Lu.gold, onClose = onClose, backdrop = { PianoInterior() }) {
        val hud = if (LocalLudusHUDOnTop.current) 58f else 12f
        // VStack(spacing: 8): HUD gap, the sheet, the reveal line, a spacer, the keyboard (320…440
        // tall: it takes the room left up to 440, the spacer the rest).
        Layout(
            content = {
                PMMusicDesk(model, Modifier.widthIn(max = 680.dp).fillMaxWidth())
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { PMReveal(model) }
                PMKeyboard(model, Modifier.fillMaxSize())
            },
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
        ) { ms, c ->
            val sp = 8.dp.roundToPx()
            val top = hud.dp.roundToPx()
            val desk = ms[0].measure(c.copy(minHeight = 0, minWidth = 0))
            val revH = 52.dp.roundToPx()
            val rev = ms[1].measure(Constraints.fixed(c.maxWidth, revH))
            val bottomPad = 6.dp.roundToPx()
            val fixed = top + sp + desk.height + sp + revH + sp + sp + bottomPad
            val rem = max(0, c.maxHeight - fixed)
            val kbH = rem.coerceIn(320.dp.roundToPx(), 440.dp.roundToPx())
            val kb = ms[2].measure(Constraints.fixed(c.maxWidth, kbH))
            layout(c.maxWidth, c.maxHeight) {
                var y = top + sp
                desk.place((c.maxWidth - desk.width) / 2, y); y += desk.height + sp
                rev.place(0, y)
                kb.place(0, max(y + revH + sp, c.maxHeight - bottomPad - kbH))
            }
        }
    }
    TheatreSound(model.phase == ArcadeModel.Phase.playing)
    LaunchedEffect(Unit) { if (LudusDebug.has("LUDUS_SELFCHECK")) PianoMouseModel.selfCheck() }
}

@Composable
private fun PMReveal(model: PianoMouseModel) {
    val shown = remember { arrayOfNulls<String>(1) }
    model.revealText?.let { shown[0] = it }
    AnimatedVisibility(model.revealText != null,
        enter = LudusMotion.enter(scaleIn(swiftSpring(0.3, 0.6)) + fadeIn()), exit = LudusMotion.exit(scaleOut() + fadeOut())) {
        LuText(shown[0] ?: "", luFont(17f, Heavy), colorHex(0xffe6a0), maxLines = 2, minimumScaleFactor = 0.7f, align = TextAlign.Center,
            modifier = Modifier
                .drawBehind { drawRoundRect(Color.Black.opacity(0.45f), cornerRadius = CornerRadius(size.height / 2)) }
                .padding(horizontal = 12.dp, vertical = 6.dp))
    }
}

/** Inside the grand piano: dark mahogany case, the gold iron frame with its round holes, and a fan
 *  of bronze strings running back toward the hammers. */
@Composable
private fun PianoInterior() {
    PtCanvas(Modifier.fillMaxSize()) { s ->
        val w = s.width
        val h = s.height
        drawRect(Brush.verticalGradient(listOf(colorHex(0x3c1d10), colorHex(0x1e0d06)), 0f, h), Offset.Zero, s)
        // The gold plate
        val pw = w * 1.1f
        val ph = h * 0.62f
        val tl = Offset(w * 0.5f - pw / 2, h * 0.3f - ph / 2)
        drawRoundRect(Brush.linearGradient(listOf(colorHex(0xc4964a), colorHex(0x8a6226)), tl, tl + Offset(pw, ph)), tl, Size(pw, ph), CornerRadius(40f), alpha = 0.85f)
        for (i in 0 until 5) {
            val c = Offset(w * (0.12f + i * 0.19f), h * (0.12f + (if (i % 2 == 0) 0f else 0.05f)))
            drawCircle(colorHex(0x2a1408), w * 0.06f, c)
            drawCircle(colorHex(0xe8c070), w * 0.06f - 1, c, style = Stroke(2f))
        }
        // Strings
        for (i in 0 until 34) {
            val x0 = s.width * (-0.05f + i * 0.033f)
            drawLine(colorHex(if (i % 3 == 0) 0xe9d3a0 else 0xb89458).opacity(0.75f), Offset(x0 + s.width * 0.08f, s.height * 0.02f), Offset(x0, s.height * 0.6f),
                if (i < 12) 1.6f else 1f)
        }
        // Bridge
        drawRoundRect(colorHex(0x6a3a18), Offset(w / 2 - w * 0.55f, h * 0.5f - 5), Size(w * 1.1f, 10f), CornerRadius(5f))
        // Shadow down toward the keys
        drawRect(Brush.verticalGradient(listOf(Color.Black.opacity(0f), Color.Black.opacity(0.65f)), h * 0.505f, h * 1.055f),
            Offset(0f, h * 0.505f), Size(w, h * 0.55f))
    }
}

/** The sheet on the music desk: what to find (pictures, a name, a staff, or an interval). */
@Composable
private fun PMMusicDesk(model: PianoMouseModel, modifier: Modifier) {
    val ink = colorHex(0x2a1a10)
    val task = model.q.task
    // The wooden ledge the sheet rests on (behind the sheet's bottom edge, 6 pt wider each side).
    Box(modifier.bottomLedge()) {
        Row(
            Modifier
                .padding(bottom = 10.dp)
                .fillMaxWidth()
                .heightIn(min = 124.dp)
                .dropShadow(RoundedCornerShape(6.dp), Color.Black.opacity(0.5f), 6.dp, y = 4.dp)
                .drawBehind {
                    drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xfaf0d6), colorHex(0xead9b0))), cornerRadius = CornerRadius(6.dp.toPx()))
                }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (task is PMTask.staff) {
                TrebleStaff(task.step, Modifier.size(190.dp, 112.dp), accidental = task.note.acc,
                    noteColor = if (model.revealText != null) colorHex(0x2e8a3a) else ink, bass = task.bass)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                    LuText("Find this note", luFont(20f), ink)
                    if (task.bass) LuText("Bass clef 𝄢", luFont(14f, FontWeight.Bold), ink.opacity(0.7f))
                    if (model.revealText != null) NoteName(task.note, 34f, colorHex(0x2e8a3a))
                }
            } else {
                Box(Modifier.width(58.dp), contentAlignment = Alignment.Center) { LuText(pmIcon(task), sysFont(46f)) }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                    PMMain(model, ink)
                    pmSub(task)?.let { LuText(it, luFont(15f, FontWeight.Bold), ink.opacity(0.7f), maxLines = 2, minimumScaleFactor = 0.7f) }
                }
            }
            Spacer(Modifier.width(0.dp))   // iOS's Spacer(minLength: 0): one more spaced gap
            if (task.isEar) {
                Box(
                    Modifier.size(56.dp)
                        .alpha(if (model.listening) 0.4f else 1f)
                        .tap("Hear it again") { model.hearAgain() }
                        .drawBehind {
                            drawCircle(colorHex(0xe8d4a4))
                            drawCircle(colorHex(0x8a6a3a), size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
                        },
                    contentAlignment = Alignment.Center,
                ) { ReplayKeycap() }
            }
        }
    }
}

/** The ledge: a dark wooden strip 16 pt tall at the bottom, 6 pt wider than the sheet each side. */
private fun Modifier.bottomLedge(): Modifier = this.then(
    Modifier.drawBehind {
        val k = density
        val hgt = 16 * k
        drawRoundRect(Brush.verticalGradient(listOf(colorHex(0x7a4422), colorHex(0x40200e)), size.height - hgt, size.height),
            Offset(-6 * k, size.height - hgt), Size(size.width + 12 * k, hgt), CornerRadius(4 * k))
    }
)

private fun pmIcon(t: PMTask): String = when (t) {
    is PMTask.glow -> "✨"
    is PMTask.color -> "🎹"
    is PMTask.end -> if (t.high) "🐦" else "🐻"
    is PMTask.name -> "🧀"
    is PMTask.interval -> "🪜"
    is PMTask.staff -> "🎼"
    is PMTask.ear -> "🎧"
    is PMTask.tune -> "🎶"
}

@Composable
private fun PMMain(model: PianoMouseModel, ink: Color) {
    when (val t = model.q.task) {
        is PMTask.glow -> LuText("Tap the shiny key!", luFont(25f), ink)
        is PMTask.color -> LuText(if (t.black) "Tap a BLACK key" else "Tap a WHITE key", luFont(25f), ink)
        is PMTask.end -> LuText(if (t.high) "Tap the HIGHEST key ➡️" else "⬅️ Tap the LOWEST key", luFont(23f), ink, maxLines = 1, minimumScaleFactor = 0.7f)
        is PMTask.name -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LuText("Find", luSerif(38f, FontWeight.Black), ink, modifier = Modifier.alignByBaseline())
            NoteName(t.s, 38f, ink, Modifier.alignByBaseline())
        }
        is PMTask.ear -> LuText(
            if (model.listening) (if (model.mystery) "…and the mystery note!" else (if (t.ref != null) "Here's C…" else "Here are the keys…"))
            else (if (t.ref != null) "C first… then which key?" else if (t.candidates.size == 2) "Which key did you hear?" else "Which one did you hear?"),
            luFont(24f), ink, maxLines = 2, minimumScaleFactor = 0.7f)
        is PMTask.tune -> LuText(if (model.listening) "Listen…" else "Play the tune back!", luFont(24f), ink, maxLines = 1, minimumScaleFactor = 0.7f)
        is PMTask.interval -> LuText("From ${whiteKeyName(t.from).name}, ${if (t.down) "down" else "up"} ${intervalName(t.steps)}", luFont(25f), ink,
            maxLines = 1, minimumScaleFactor = 0.7f)
        is PMTask.staff -> {}
    }
}

private fun pmSub(t: PMTask): String? = when (t) {
    is PMTask.glow -> "Then the mouse gets her cheese"
    is PMTask.name -> if (t.hint) pmNameHint[t.s.letter] else null
    is PMTask.interval -> "${whiteKeyName(t.from).name} is 1 · count white keys ${if (t.down) "down" else "up"}"
    is PMTask.ear -> if (t.ref != null) "The blue key is C · the mystery note is higher" else (if (t.candidates.size == 2) "One of the 2 glowing keys" else "One of the glowing keys")
    is PMTask.tune -> "It starts on the blue key · ${t.notes.size} notes"
    else -> null
}

/** The keyboard: a wooden rail the mouse runs along, white keys in a row, black keys over the gaps.
 *  One drag gesture finds the key under the finger (black keys first) on touch-down. */
@Composable
private fun PMKeyboard(model: PianoMouseModel, modifier: Modifier) {
    var pressed by remember { mutableStateOf<Int?>(null) }
    val hop = remember { Animatable(0f) }
    val first = remember { intArrayOf(model.fright) }
    LaunchedEffect(model.fright) {
        if (first[0] == model.fright) return@LaunchedEffect
        first[0] = model.fright
        if (LudusMotion.reduced) return@LaunchedEffect   // Reduce Motion: no fright hop
        hop.animateTo(1f, swiftSpring(0.2, 0.4))
        delay(250)
        hop.animateTo(0f, swiftSpring(0.3, 0.5))
    }
    BoxWithConstraints(modifier) {
        val W = maxWidth.value
        val H = maxHeight.value
        val keys = model.q.keys
        val whites = keys.filter { !isBlackKey(it) }
        val ww = W / whites.size
        val laneH = 70f
        val kh = H - laneH
        val bw = ww * 0.6f
        val bh = kh * 0.6f
        fun centerX(k: Int): Float = if (isBlackKey(k)) (whites.indexOf(k - 1) + 1) * ww else (whites.indexOf(k) + 0.5f) * ww
        Box(
            Modifier.fillMaxSize().pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val p = down.position / density
                    // (Re-read the board: the keyboard changes size between questions.)
                    val ks = model.q.keys
                    val wh = ks.filter { !isBlackKey(it) }
                    val w2 = size.width / density / wh.size
                    val k2 = size.height / density - 70f
                    val b2w = w2 * 0.6f
                    val b2h = k2 * 0.6f
                    fun cx(k: Int): Float = if (isBlackKey(k)) (wh.indexOf(k - 1) + 1) * w2 else (wh.indexOf(k) + 0.5f) * w2
                    if (p.y > 70f) {
                        val y = p.y - 70f
                        var hitKey: Int? = null
                        if (y < b2h) hitKey = ks.filter { isBlackKey(it) }.firstOrNull { abs(cx(it) - p.x) < b2w / 2 + 2 }
                        if (hitKey == null) hitKey = wh[min(wh.size - 1, max(0, (p.x / w2).toInt()))]
                        pressed = hitKey
                        model.press(hitKey)
                    }
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) break
                    }
                    pressed = null
                }
            },
        ) {
            // The rail and the felt hammers behind it
            PtCanvas(Modifier.fillMaxSize()) { _ ->
                val n = whites.size * 2
                val cw = (W - 2 * (n - 1)) / n
                for (i in 0 until n) {
                    val x = i * (cw + 2)
                    drawRoundRect(colorHex(0xd8cbb0), Offset(x, 9f), Size(cw, 18f), CornerRadius(min(cw, 18f) / 2))
                    drawRect(colorHex(0x8a2a2a), Offset(x, 21f), Size(cw, 6f))
                }
                drawRoundRect(Brush.verticalGradient(listOf(colorHex(0x6e3a1a), colorHex(0x3a1a0a)), laneH - 22, laneH),
                    Offset(0f, laneH - 22), Size(W, 22f), CornerRadius(4f))
            }
            // White keys
            for (k in whites) PMWhiteKey(model, k, pressed, Modifier.position(centerX(k), laneH + kh / 2).size((ww - 3).dp, kh.dp))
            // Black keys
            for (k in keys.filter { isBlackKey(it) }) PMBlackKey(model, k, pressed, Modifier.position(centerX(k), laneH + bh / 2).size(bw.dp, bh.dp))
            // A named black key gets a big callout above it (its two names, sharp and flat)
            for (k in keys.filter { isBlackKey(it) && pmBlackNamed(model, it) }) {
                val (sh, fl) = blackKeyNames(pitchClass(k))
                Row(
                    Modifier.position(min(max(centerX(k), 60f), W - 60f), laneH + bh + 26).zIndex(2f)
                        .dropShadow(RoundedCornerShape(50), Color.Black.opacity(0.4f), 3.dp, y = 2.dp)
                        .drawBehind { drawRoundRect(colorHex(Lu.mint), cornerRadius = CornerRadius(size.height / 2)) }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NoteName(sh, 20f, colorHex(Lu.inkDark))
                    LuText("=", luFont(15f), colorHex(Lu.inkDark).opacity(0.6f))
                    NoteName(fl, 20f, colorHex(Lu.inkDark))
                }
            }
            // The mouse on the rail
            val mx by animateFloatAsState(min(max(centerX(model.mouseKey), 30f), W - 30f), swiftSpring(0.42, 0.7), label = "mouseX")
            val nib by animateFloatAsState(if (model.nibble % 2 == 1) 1.12f else 1f, swiftSpring(0.3, 0.45), label = "nibble")
            StageMouse(
                Modifier.position(0f, laneH - 50).size(78.dp, 62.dp)
                    .graphicsLayer {
                        translationX = mx * density
                        translationY = -18 * hop.value * density
                        scaleX = nib; scaleY = nib
                    },
                mood = model.mouseMood, facingLeft = false,
            )
        }
    }
}

private fun pmFill(model: PianoMouseModel, k: Int, black: Boolean, pressed: Int?): Color {
    val t = model.q.task
    if (model.cheeseKey == k || k in model.reveal) return colorHex(Lu.mint)
    if (model.wrongKey == k) return colorHex(Lu.coral)
    if (pmIsCandidate(model, k)) return if (black) colorHex(0x2a5a7a) else colorHex(0xd4ecfa)
    if (t is PMTask.glow && t.k == k) return colorHex(Lu.gold)
    if (model.goodKey == k) return colorHex(Lu.mint)
    if (model.preview == k) return if (black) colorHex(0x3a7ab0) else colorHex(0x9fd4f4)
    if (t is PMTask.interval && t.from == k) return colorHex(Lu.sky)
    if (t is PMTask.ear && t.ref == k) return colorHex(Lu.sky)
    if (t is PMTask.tune && t.notes[0] == k && model.tunePos == 0) return colorHex(Lu.sky)
    if (pressed == k) return if (black) colorHex(0x4a4458) else colorHex(0xd8d0c0)
    return if (black) colorHex(0x15121c) else colorHex(0xfaf4e6)
}

/** Ear questions: the candidate keys wear a pulsing blue ring. */
private fun pmIsCandidate(model: PianoMouseModel, k: Int): Boolean {
    val t = model.q.task
    return t is PMTask.ear && k in t.candidates && model.cheeseKey == null && model.reveal.isEmpty()
}

private fun pmIsGlow(model: PianoMouseModel, k: Int): Boolean {
    val t = model.q.task
    return t is PMTask.glow && t.k == k && model.cheeseKey == null
}

/** Letters appear on keys as they're learned: on the answer after a miss, on every white key once
 *  intervals are being counted. */
private fun pmLabel(model: PianoMouseModel, k: Int): String? {
    val named = model.cheeseKey == k || k in model.reveal
    val t = model.q.task
    if (t is PMTask.interval) return if (t.from == k || named) whiteKeyName(k).name else null
    if (t is PMTask.ear && t.ref == k) return whiteKeyName(k).name
    if (isBlackKey(k)) return null       // black keys are named in a callout above the key
    if (named && model.d >= 2.4) return whiteKeyName(k).name
    return null
}

private fun pmBlackNamed(model: PianoMouseModel, k: Int): Boolean = (model.cheeseKey == k || k in model.reveal) && model.d >= 4.5

/** Not by colour alone: ✓ on the cheese key / the answer shown after a miss, ✗ on a wrong tap. */
private fun pmVerdict(model: PianoMouseModel, k: Int): AnswerVerdict? {
    if (model.cheeseKey == k || k in model.reveal) return AnswerVerdict.right
    if (model.wrongKey == k) return AnswerVerdict.wrong
    return null
}

/** TalkBack: keys are named by place so a "find the note" question isn't answered by the label. */
private fun pmAx(model: PianoMouseModel, k: Int): String {
    val whites = model.q.keys.filter { !isBlackKey(it) }
    val label = if (isBlackKey(k) && (k - 1) in whites) "Black key after white key ${whites.indexOf(k - 1) + 1}"
    else if (k in whites) "White key ${whites.indexOf(k) + 1} of ${whites.size}" else "Key"
    val parts = ArrayList<String>()
    pmLabel(model, k)?.let { parts.add(Spelled.of(it).spokenName) }
    if (model.cheeseKey == k) parts.add("cheese, right") else if (k in model.reveal) parts.add("the right key") else if (model.wrongKey == k) parts.add("wrong")
    if (pmIsGlow(model, k)) parts.add("glowing")
    if (pmIsCandidate(model, k)) parts.add("one of the glowing keys")
    return if (parts.isEmpty()) label else label + ", " + parts.joinToString(", ")
}

@Composable
private fun PMWhiteKey(model: PianoMouseModel, k: Int, pressed: Int?, modifier: Modifier) {
    val lbl = pmLabel(model, k)
    val fill = pmFill(model, k, false, pressed)
    Box(modifier.semantics { contentDescription = pmAx(model, k) }) {
        PtCanvas(Modifier.fillMaxSize()) { s ->
            drawRoundRect(fill, Offset.Zero, s, CornerRadius(9f))
            drawRoundRect(colorHex(0x5a4a3a), Offset.Zero, s, CornerRadius(9f), style = Stroke(1.5f))
            drawRect(Color.Black.opacity(0.08f), Offset(0f, s.height - 10), Size(s.width, 10f))
        }
        if (pmIsGlow(model, k)) PMGlowRing(9f, 5f, running = model.phase == ArcadeModel.Phase.playing)
        if (pmIsCandidate(model, k)) PMGlowRing(9f, 5f, Lu.sky, model.phase == ArcadeModel.Phase.playing)
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)) {
            AnimatedVisibility(model.cheeseKey == k, enter = scaleIn(), exit = scaleOut()) { LuText("🧀", sysFont(30f)) }
            if (lbl != null) LuText(lbl, luFont(if (model.q.keys.count() > 12) 19f else 23f), colorHex(Lu.inkDark))
        }
        pmVerdict(model, k)?.let { AnswerMark(it, 26.dp, Modifier.align(Alignment.TopCenter).padding(top = 8.dp)) }
    }
}

@Composable
private fun PMBlackKey(model: PianoMouseModel, k: Int, pressed: Int?, modifier: Modifier) {
    val lbl = pmLabel(model, k)
    val fill = pmFill(model, k, true, pressed)
    Box(modifier.semantics { contentDescription = pmAx(model, k) }.dropShadow(RoundedCornerShape(5.dp), Color.Black.opacity(0.4f), 2.dp, 1.dp, 2.dp)) {
        PtCanvas(Modifier.fillMaxSize()) { s ->
            drawRoundRect(fill, Offset.Zero, s, CornerRadius(5f))
            drawRect(Color.White.opacity(0.12f), Offset(3f, s.height - 10), Size(s.width - 6, 6f))
        }
        if (pmIsGlow(model, k)) PMGlowRing(5f, 4f, running = model.phase == ArcadeModel.Phase.playing)
        if (pmIsCandidate(model, k)) PMGlowRing(5f, 4f, Lu.sky, model.phase == ArcadeModel.Phase.playing)
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (model.cheeseKey == k) LuText("🧀", sysFont(20f))
            if (lbl != null) LuText(lbl, luFont(13f), colorHex(Lu.inkDark), align = TextAlign.Center)
        }
        pmVerdict(model, k)?.let { AnswerMark(it, 20.dp, Modifier.align(Alignment.TopCenter).padding(top = 6.dp)) }
    }
}

/** The shiny key's pulsing ring (its glow drawn once; only its strength pulses). */
@Composable
private fun PMGlowRing(radius: Float, width: Float, hex: Int = Lu.gold, running: Boolean = true) {
    // (Stops while the run is paused: a paused game draws nothing.)
    val anim = remember { Animatable(0f) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        while (true) {
            anim.animateTo(1f, easeInOut(0.6))
            anim.animateTo(0f, easeInOut(0.6))
        }
    }
    Box(
        Modifier.fillMaxSize()
            // The pulse goes into the paint, not a graphicsLayer alpha: an alpha layer clips to the
            // key's bounds, cutting off the ring's outer half and its glow (iOS: shadow 2 → 10).
            .drawBehind {
                val k = density
                val v = anim.value
                val col = colorHex(hex).copy(alpha = 0.4f + 0.6f * v)
                drawIntoCanvas { cv ->
                    val p = Paint()
                    val fp = p.asFrameworkPaint()
                    fp.isAntiAlias = true
                    fp.style = android.graphics.Paint.Style.STROKE
                    fp.strokeWidth = width * k
                    fp.color = col.toArgb()
                    fp.setShadowLayer((2 + 8 * v) * k, 0f, 0f, col.toArgb())
                    cv.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, radius * k, radius * k, fp)
                }
            },
    )
}
