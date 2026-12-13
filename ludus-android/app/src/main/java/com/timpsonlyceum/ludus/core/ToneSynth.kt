package com.timpsonlyceum.ludus.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

// MARK: - ToneSynth — the Theatre's little piano (Games/ToneSynth.swift)
//
// One shared, asset-free synth for the Music games. Each note is synthesised once (a few harmonics,
// each with a two-stage exponential decay — a plucky, piano-ish tone) and cached; a call to `play`
// mixes its whole event list into ONE buffer and plays it on a free slot of `LudusMixer` (8 slots =
// iOS's 8 player nodes). Same voices, envelopes, loudness trim and reverb sends as iOS; the hall
// (AVAudioUnitReverb .mediumHall, 100 % wet on a send bus) is a small Schroeder reverb rendered into
// the buffer at the event list's send level.
//
//   ToneSynth.shared.start() / stop() / silence() / play([...]) / playTimed([...], lead:) / note / chord / sequence
//
// `playTimed` returns WHEN its first sample reaches the speaker, in `Main.now()` seconds (output
// latency included, from the AudioTrack's timestamp) — judge taps (`Main.now()` at the touch)
// against it. `ToneSynth.disrupted` listeners run when headphones are pulled (the engine "lost" it).

/** piano = plucky keys; drum = soft kick; tom = the galley's big drum; block = a woodblock click;
 *  chime = a glassy crystal bell (Echo's cave). */
enum class ToneVoice { piano, drum, tom, block, chime }

/** One sound in a `play` call: `at` seconds from now, a MIDI note (60 = middle C), a velocity and
 *  how long it's held before it's damped. */
data class ToneEvent(
    val at: Double = 0.0,
    val midi: Int,
    val vel: Float = 0.7f,
    val dur: Double = 1.0,
    val voice: ToneVoice = ToneVoice.piano,
)

class ToneSynth private constructor() {
    companion object {
        val shared: ToneSynth by lazy { ToneSynth() }

        /** How much of a sound goes to the hall: the loudest-voiced event decides. */
        fun sendLevel(events: List<ToneEvent>): Float {
            val per = mapOf(ToneVoice.piano to 0.42f, ToneVoice.chime to 0.62f, ToneVoice.tom to 0.16f,
                ToneVoice.drum to 0.1f, ToneVoice.block to 0.06f)
            return events.maxOfOrNull { per[it.voice] ?: 0.3f } ?: 0.3f
        }

        /** Equal-loudness trim: (C4 / f)^0.28, capped at +1.4 dB below middle C. */
        fun loudnessTrim(midi: Int): Float {
            val f = 440 * 2.0.pow((midi - 69) / 12.0)
            return min(1.18, (261.6 / f).pow(0.28)).toFloat()
        }

        fun synthPiano(midi: Int, sr: Double): FloatArray {
            val f = 440 * 2.0.pow((midi - 69) / 12.0)
            val len = (sr * 1.8).toInt()
            val out = FloatArray(len)
            val ring = 0.75 * (261.6 / f).pow(0.4)
            val harm = listOf(1.0 to 1f, 2.0 to 0.5f, 3.0 to 0.25f, 4.0 to 0.14f, 5.0 to 0.07f, 6.0 to 0.035f)
            for ((h, a) in harm) {
                if (f * h >= sr * 0.45) continue
                val w = 2 * PI * f * h
                val slow = ring / (1 + 0.7 * (h - 1))
                val fast = 0.09 / (1 + 0.3 * (h - 1))
                for (i in 0 until len) {
                    val t = i / sr
                    val env = 0.45 * exp(-t / slow) + 0.55 * exp(-t / fast)
                    out[i] += (sin(w * t) * env * a).toFloat()
                }
            }
            val att = (0.003 * sr).toInt()
            val rel = (0.05 * sr).toInt()
            for (i in 0 until att) out[i] *= i.toFloat() / att
            for (i in (len - rel) until len) out[i] *= (len - i).toFloat() / rel
            val peak = out.maxOf { abs(it) }
            if (peak > 0) for (i in out.indices) out[i] /= peak
            return out
        }

        /** A soft kick drum: a sine sweeping 160 → 50 Hz under a fast decay. */
        fun synthDrum(sr: Double): FloatArray {
            val len = (sr * 0.35).toInt()
            return FloatArray(len) { i ->
                val t = i / sr
                val phase = 2 * PI * (50 * t + 110 * 0.04 * (1 - exp(-t / 0.04)))
                val a = min(1.0, t / 0.002) * exp(-t / 0.11)
                (sin(phase) * a).toFloat()
            }
        }

        /** A big hand drum: a low sine bending onto its pitch, a skin-slap of noise on top. */
        fun synthTom(midi: Int, sr: Double): FloatArray {
            val f = 440 * 2.0.pow((midi - 69) / 12.0)
            val len = (sr * 0.6).toInt()
            var y = 0.0
            val lp = 1 - (1 - 0.35).pow(44_100.0 / sr)
            return FloatArray(len) { i ->
                val t = i / sr
                val phase = 2 * PI * (f * t + f * 0.6 * 0.03 * (1 - exp(-t / 0.03)))
                val body = sin(phase) * exp(-t / 0.18) + 0.3 * sin(2.02 * phase) * exp(-t / 0.06)
                val x = Random.nextDouble(-1.0, 1.0)
                y += lp * (x - y)
                val slap = y * exp(-t / 0.012) * 0.8
                ((body + slap) * min(1.0, t / 0.0015)).toFloat()
            }
        }

        /** A woodblock: two short inharmonic partials, gone in 60 ms. */
        fun synthBlock(midi: Int, sr: Double): FloatArray {
            val f = 440 * 2.0.pow((midi - 69) / 12.0)
            val len = (sr * 0.09).toInt()
            return FloatArray(len) { i ->
                val t = i / sr
                val a = min(1.0, t / 0.0008) * exp(-t / 0.014)
                ((sin(2 * PI * f * t) + 0.5 * sin(2 * PI * f * 2.71 * t)) * a / 1.5).toFloat()
            }
        }

        /** A glassy chime: a pure fundamental, a quickly fading 4.2× partial and a long ring. */
        fun synthChime(midi: Int, sr: Double): FloatArray {
            val f = 440 * 2.0.pow((midi - 69) / 12.0)
            val len = (sr * 1.8).toInt()
            return FloatArray(len) { i ->
                val t = i / sr
                val a = min(1.0, t / 0.002) * min(1.0, (1.8 - t) / 0.05)
                val v = sin(2 * PI * f * t) * exp(-t / 0.9) + 0.35 * sin(2 * PI * f * 2 * t) * exp(-t / 0.3) +
                    0.25 * sin(2 * PI * f * 4.2 * t) * exp(-t / 0.08)
                (v * a / 1.4).toFloat()
            }
        }
    }

    /** Master level (0…1). */
    var volume: Float = 0.9f

    private val voices = 8
    private val slotBase = 100
    private val slots = (slotBase until slotBase + voices).toList()
    private var nextPlayer = 0
    private val reserved = HashMap<Int, Double>()   // timed phrases keep their slot until they end
    private val cache = HashMap<Int, FloatArray>()
    private var active = false
    private var busyUntil = 0.0
    private val disruptedListeners = ArrayList<() -> Unit>()
    private var noisy: BroadcastReceiver? = null
    private val sr: Double get() = LudusMixer.sampleRate.toDouble()

    /** `NotificationCenter.addObserver(forName: ToneSynth.disrupted…)`; returns a remover. */
    fun onDisrupted(f: () -> Unit): () -> Unit {
        disruptedListeners.add(f)
        return { disruptedListeners.remove(f) }
    }

    private fun playerIndex(): Int {
        val now = Main.now()
        repeat(voices) {
            val i = nextPlayer
            nextPlayer = (nextPlayer + 1) % voices
            if ((reserved[i] ?: 0.0) <= now) return i
        }
        val i = nextPlayer
        nextPlayer = (nextPlayer + 1) % voices
        return i
    }

    /** A Theatre game appeared. */
    fun start() {
        if (active) return
        active = true
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) { lost() }
        }
        noisy = r
        runCatching { Ludus.context.registerReceiver(r, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)) }
    }

    /** The game closed: silence everything. */
    fun stop() {
        if (!active) return
        active = false
        generation++
        LudusMixer.stop(slots)
        reserved.clear()
        busyUntil = 0.0
        noisy?.let { runCatching { Ludus.context.unregisterReceiver(it) } }
        noisy = null
    }

    /** Cut off whatever is sounding (the hall's ring-out too). */
    fun silence() {
        generation++
        LudusMixer.stop(slots)
        reserved.clear()
        busyUntil = 0.0
    }

    private fun lost() {
        if (!active) return
        silence()
        disruptedListeners.toList().forEach { it() }
    }

    /** Is something (that this synth scheduled) still sounding? */
    val isSounding: Boolean get() = Main.now() < busyUntil

    /** LUDUS_SYNTH_TEST (the iOS self-test's phrase: A4, a C-major chord, a drum): renders it and
     *  logs its RMS, the hall's tail RMS and the loudness trims — the numbers iOS logs, over the same
     *  span (the phrase + 1.5 s of ring-out; the tail = everything after the phrase).
     *  Reference (Apple's graph: the mono player at −3 dB on the stereo mix + .mediumHall, rendered
     *  on the Mac): RMS 0.0316, tail 0.0025; Android: 0.0317, 0.0029. (The iOS simulator's own self-test logs 0.0312 / 0.0020:
     *  its offline render leaves the hall silent — the split player connection feeds no reverb there
     *  — and its "tail" is the last chunk of the dry phrase.) */
    fun selfTest() {
        val events = listOf(ToneEvent(at = 0.0, midi = 69, vel = 0.8f, dur = 0.9)) +
            listOf(60, 64, 67).map { ToneEvent(at = 1.2, midi = it, vel = 0.6f, dur = 1.0) } +
            listOf(ToneEvent(at = 2.6, midi = 0, vel = 1f, dur = 0.3, voice = ToneVoice.drum))
        val t0 = Main.now()
        val s = synchronized(lock) { render(events) }
        val ms = (Main.now() - t0) * 1000
        val dryN = synchronized(lock) { dryLength(events) }
        val n = minOf(s.size, dryN + (sr * 1.5).toInt())
        fun rms(a: Int, b: Int): Double {
            var sum = 0.0
            for (i in a until b) sum += s[i].toDouble() * s[i]
            return kotlin.math.sqrt(sum / maxOf(1, b - a))
        }
        LudusDebug.log("ToneSynth self-test: rendered %d frames, RMS %.4f, reverb tail RMS %.4f, trim C4 %.2f C6 %.2f (render %.0f ms)".format(
            n, rms(0, n), rms(dryN, n), loudnessTrim(60), loudnessTrim(84), ms))
    }

    // Rendering runs on its own thread, never the main one (a drum tap took up to 1.7 s on a loaded
    // emulator), and every rendered event list is kept: a rhythm game's click, drum and tom repeat,
    // so after the first time a sound starts at once. (iOS caches each voice's samples the same way —
    // a tom's noise is the same every time there too.)
    private val lock = Any()
    private val worker = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "ToneSynth").apply { priority = Thread.MAX_PRIORITY; isDaemon = true }
    }
    private val rendered = object : LinkedHashMap<List<ToneEvent>, FloatArray>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<List<ToneEvent>, FloatArray>?): Boolean = size > 48
    }
    @Volatile private var generation = 0
    private val logging: Boolean get() = LudusDebug.has("LUDUS_SYNTH_LOG")

    private fun cached(events: List<ToneEvent>): FloatArray? = synchronized(lock) { rendered[events] }

    private fun renderCached(events: List<ToneEvent>): FloatArray = synchronized(lock) {
        rendered[events] ?: render(events).also { rendered[events] = it }
    }

    /** Renders `events` ahead of time on the synth's thread, so their first `play` starts at once
     *  (call it when a game knows what it will play next — a click track, its drums). */
    fun prepare(events: List<ToneEvent>) {
        if (events.isEmpty() || cached(events) != null) return
        worker.execute { renderCached(events) }
    }

    /** Plays a list of events as one sound. Returns the musical length in seconds. */
    fun play(events: List<ToneEvent>): Double {
        val length = events.maxOfOrNull { it.at + it.dur } ?: 0.0
        if (!active || events.isEmpty()) return length
        val i = playerIndex()
        val vol = volume
        busyUntil = max(busyUntil, Main.now() + length)
        val t0 = Main.now()
        val ready = cached(events)
        if (ready != null) {
            LudusMixer.play(ready, vol, slotBase + i)
            if (logging) LudusDebug.log("ToneSynth play: cached, handed to the mixer in %.1f ms".format((Main.now() - t0) * 1000))
        } else {
            val g = generation
            worker.execute {
                val s = renderCached(events)
                if (generation == g && active) LudusMixer.play(s, vol, slotBase + i)
                if (logging) LudusDebug.log("ToneSynth play: rendered off the main thread, handed to the mixer after %.1f ms".format((Main.now() - t0) * 1000))
            }
            if (logging) LudusDebug.log("ToneSynth play: main thread free after %.1f ms".format((Main.now() - t0) * 1000))
        }
        return length
    }

    /** Starts the sound `lead` seconds from now, sample-accurately; returns WHEN its first sample
     *  reaches the speaker (in `Main.now()` seconds, latency included). A sound not rendered yet is
     *  rendered on the synth's thread meanwhile (`lead` is its budget; `prepare` it to be sure). */
    fun playTimed(events: List<ToneEvent>, lead: Double = 0.12): Double {
        val now = Main.now()
        if (!active || events.isEmpty()) return now + lead
        val frame = LudusMixer.writeHead + (lead * sr).toLong()
        val at = LudusMixer.timeOf(frame)
        val idx = playerIndex()
        val vol = volume
        val length = events.maxOfOrNull { it.at + it.dur } ?: 0.0
        val ready = cached(events)
        val n = ready?.size ?: ((length + 0.08 + 1.5) * sr).toInt()
        reserved[idx] = now + lead + n / sr
        busyUntil = max(busyUntil, now + lead + length)
        if (ready != null) {
            LudusMixer.play(ready, vol, slotBase + idx, atFrame = frame)
        } else {
            val g = generation
            worker.execute {
                val s = renderCached(events)
                if (generation == g && active) LudusMixer.play(s, vol, slotBase + idx, atFrame = frame)
            }
        }
        return at
    }

    fun note(midi: Int, vel: Float = 0.7f, dur: Double = 0.9): Double = play(listOf(ToneEvent(midi = midi, vel = vel, dur = dur)))

    /** A chord; `roll` spreads the notes a little, low to high. */
    fun chord(midis: List<Int>, vel: Float = 0.6f, dur: Double = 1.4, roll: Double = 0.0): Double =
        play(midis.sorted().mapIndexed { i, m -> ToneEvent(at = i * roll, midi = m, vel = vel, dur = dur) })

    /** A tune: one note per beat at `bpm` (`null` = a rest). */
    fun sequence(midis: List<Int?>, bpm: Double, vel: Float = 0.7f): Double {
        val beat = 60 / bpm
        val ev = ArrayList<ToneEvent>()
        for ((i, m) in midis.withIndex()) if (m != null) ev.add(ToneEvent(at = i * beat, midi = m, vel = vel, dur = beat * 0.95))
        return play(ev)
    }

    // MARK: Synthesis (on the synth's thread, under `lock`)

    private fun samples(voice: ToneVoice, midi: Int): FloatArray {
        val k = voice.ordinal * 1000 + midi
        cache[k]?.let { return it }
        val s = when (voice) {
            ToneVoice.piano -> synthPiano(midi, sr).also { a -> val g = loudnessTrim(midi); for (i in a.indices) a[i] *= g }
            ToneVoice.drum -> synthDrum(sr)
            ToneVoice.tom -> synthTom(midi, sr)
            ToneVoice.block -> synthBlock(midi, sr)
            ToneVoice.chime -> synthChime(midi, sr).also { a -> val g = loudnessTrim(midi); for (i in a.indices) a[i] *= g }
        }
        cache[k] = s
        return s
    }

    private fun dryLength(events: List<ToneEvent>): Int {
        var total = 0
        for (e in events) {
            val n = min(samples(e.voice, e.midi).size, ((e.dur + 0.08) * sr).toInt())
            total = max(total, (e.at * sr).toInt() + n)
        }
        return total
    }

    /**
     * What iOS's graph puts out for `events`, as one mono buffer: the notes mixed (each cut at its
     * `dur` with a short damper fade) and peak-limited to 0.95 as Swift's `render`, then
     *  - the dry path at −3 dB: AVAudioEngine pans the mono player to the centre of its stereo mix
     *    (each channel 0.707×); Android's mono track plays the same sample on both channels, so the
     *    0.707 is applied here;
     *  - the hall (.mediumHall, 100 % wet, at the events' send level) and its 1.5 s ring-out.
     */
    fun render(events: List<ToneEvent>): FloatArray {
        val release = 0.08
        var total = 0
        class Part(val start: Int, val n: Int, val src: FloatArray, val gain: Float)
        val parts = ArrayList<Part>()
        for (e in events) {
            val src = samples(e.voice, e.midi)
            val n = min(src.size, ((e.dur + release) * sr).toInt())
            val start = (e.at * sr).toInt()
            parts.add(Part(start, n, src, e.vel.coerceIn(0f, 1f) * 0.32f))
            total = max(total, start + n)
        }
        val dry = FloatArray(total)
        val fadeN = (release * sr).toInt()
        for (p in parts) {
            val f0 = max(0, p.n - fadeN)
            for (i in 0 until p.n) {
                var v = p.src[i]
                if (p.n < p.src.size && i >= f0) v *= (p.n - i).toFloat() / (p.n - f0)
                dry[p.start + i] += v * p.gain
            }
        }
        var peak = 0f
        for (x in dry) peak = max(peak, abs(x))
        if (peak > 0.95f) { val k = 0.95f / peak; for (i in dry.indices) dry[i] *= k }
        val send = sendLevel(events)
        val out = FloatArray(total + (sr * 1.5).toInt())
        hall(dry, out, send * HALL_GAIN)
        for (i in 0 until total) out[i] += dry[i] * DRY_PAN
        return out
    }

    /**
     * A Schroeder hall (4 damped combs → 2 allpasses) standing in for AVAudioUnitReverb .mediumHall,
     * written into `out` at `gain`. Feedback, damping, comb lengths and gain were fitted to Apple's
     * hall rendered on the Mac (the iOS self-test phrase, wet only, at the piano's, chime's and drum's
     * sends): the same level and ring-out (tail RMS 0.0029 vs 0.0025), its 250 ms envelope within
     * ~2 dB on most windows (Apple answers a low drum a little sooner — its early reflections).
     */
    private fun hall(dry: FloatArray, out: FloatArray, gain: Float) {
        if (gain <= 0f) return
        val k = sr / 44_100.0
        val combs = intArrayOf(1557, 1617, 1491, 1422).map { (it * k * 0.85).toInt() }
        val aps = intArrayOf(556, 441).map { (it * k).toInt() }
        // Apple's hall rings less in the bass: a one-pole high-pass (200 Hz) on what goes in.
        val a = exp(-2 * PI * 200 / sr).toFloat()
        var lp = 0f
        val input = FloatArray(dry.size) { i -> lp = (1 - a) * dry[i] + a * lp; dry[i] - lp }
        val wet = FloatArray(out.size)
        val fb = 0.90f
        val damp = 0.15f
        for (d in combs) {
            val line = FloatArray(d)
            var idx = 0
            var store = 0f
            for (i in wet.indices) {
                val x = if (i < input.size) input[i] else 0f
                val y = line[idx]
                store = y * (1 - damp) + store * damp
                line[idx] = x * 0.12f + store * fb
                idx++; if (idx == d) idx = 0
                wet[i] += y
            }
        }
        for (d in aps) {
            val line = FloatArray(d)
            var idx = 0
            for (i in wet.indices) {
                val b = line[idx]
                val x = wet[i]
                line[idx] = x + b * 0.5f
                wet[i] = b - x
                idx++; if (idx == d) idx = 0
            }
        }
        // Inverted: Apple's hall comes out of phase with the dry note at its low end (its mix with the
        // dry is 0.0316 RMS, not 0.0350): this one, flipped, sums with the dry the same way (0.0317).
        for (i in out.indices) out[i] -= wet[i] * gain
    }
}

/** iOS's mono player on the stereo main mix: −3 dB per channel (equal-power centre pan). */
private const val DRY_PAN = 0.70710678f
/** The hall's output per unit of send (fitted to .mediumHall, see `hall`). */
private const val HALL_GAIN = 0.792f
