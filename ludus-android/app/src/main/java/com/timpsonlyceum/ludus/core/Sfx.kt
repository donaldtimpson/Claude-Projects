package com.timpsonlyceum.ludus.core

import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// MARK: - Sfx — the arcade's little sound kit (Sfx.swift), asset-free
//
// Short synthesized effects every game can use: a bright "ding" on a right answer that climbs a
// pentatonic step with each combo, a soft "bonk" on a miss, a fanfare on level-up, pops, coins,
// whooshes, chomps and scene sounds. The SAME partials, envelopes, glides and noise filters as iOS,
// rendered at the device's native rate and played through `LudusMixer` (6 slots = iOS's 6 player
// nodes, round-robin, each new sound cutting what its slot was playing).
//
//   Sfx.play(.pop)                              → Sfx.play(SfxKind.pop)
//   Sfx.play(.correct(combo: c), volume: 0.6)   → Sfx.play(SfxKind.correct(c), 0.6f)
//   Sfx.timbre = .marimba                       → Sfx.timbre = SfxTimbre.marimba
//
// Muted by the sound switch (`LudusSettings.sound`) or LUDUS_MUTE. LUDUS_SFX_LOG=1 logs every effect
// asked for, even muted ("[Sfx] pop (bell)" — the iOS format).

sealed class SfxKind(private val label: String) {
    data class Correct(val combo: Int) : SfxKind("correct") {
        override fun toString(): String = "correct(combo: $combo)"
    }
    data object wrong : SfxKind("wrong")
    data object levelUp : SfxKind("levelUp")
    data object win : SfxKind("win")          // a laurel earned
    data object pop : SfxKind("pop")          // bubble / balloon
    data object coin : SfxKind("coin")        // denarii clink
    data object whoosh : SfxKind("whoosh")    // swipe / throw
    data object chomp : SfxKind("chomp")      // eating
    data object tick : SfxKind("tick")        // a tiny UI tap
    data object thud : SfxKind("thud")        // something lands
    data object sparkle : SfxKind("sparkle")  // magic / reveal
    data object streak : SfxKind("streak")    // a streak milestone: a bright rising sting
    data object bell : SfxKind("bell")        // a tower bell
    data object splash : SfxKind("splash")    // something lands in water
    data object cheer : SfxKind("cheer")      // a crowd cheers
    data object groan : SfxKind("groan")      // a crowd goes "awww"
    data object gallop : SfxKind("gallop")    // hooves
    data object creak : SfxKind("creak")      // a wooden door / gate / oar
    data object squeak : SfxKind("squeak")    // a mouse
    data object coo : SfxKind("coo")          // a pigeon / dove
    data object bray : SfxKind("bray")        // a donkey's hee-haw
    data object crow : SfxKind("crow")        // a rooster
    data object hum : SfxKind("hum")          // a soft low hum
    data object horn : SfxKind("horn")        // a ship's horn: toot-toot
    data object ooh : SfxKind("ooh")          // a crowd's soft rising "oooh"
    data object clang : SfxKind("clang")      // iron bars slamming
    data object flap : SfxKind("flap")        // wings beating
    data object sizzle : SfxKind("sizzle")    // snow on hot metal

    /** Swift's `"\(kind)"`: "pop", "correct(combo: 3)". */
    override fun toString(): String = if (this is Correct) "correct(combo: $combo)" else label

    companion object {
        /** `.correct(combo:)` */
        fun correct(combo: Int): SfxKind = Correct(combo)
        val all: List<SfxKind> by lazy {
            listOf(wrong, levelUp, win, pop, coin, whoosh, chomp, tick, thud, sparkle, streak, bell, splash, cheer,
                groan, gallop, creak, squeak, coo, bray, crow, hum, horn, ooh, clang, flap, sizzle)
        }
    }
}

/** The voice of a world's right-answer ding (the shell sets `Sfx.timbre` from the game's world). */
enum class SfxTimbre { bell, marimba, chime, kalimba, brass, bubble, woodblock, harp }

object Sfx {
    private data class CacheKey(val kind: SfxKind, val timbre: SfxTimbre)

    private val cache = HashMap<CacheKey, FloatArray>()
    private val waiting = HashMap<CacheKey, MutableList<Float>>()
    private val making = HashSet<CacheKey>()
    private val synthQueue = Executors.newSingleThreadExecutor { r -> Thread(r, "ludus-sfx-synth").apply { priority = Thread.NORM_PRIORITY + 1 } }
    private var next = 0
    private const val slots = 6
    private const val slotBase = 0
    /** iOS mainMixerNode.outputVolume (0.8), times the −3 dB AVAudioEngine gives a mono player on
     *  its stereo mix (each channel 0.707×; Android's mono track plays the sample on both at 1×). */
    private const val mixerLevel = 0.8f * 0.70710678f

    /** The instrument `.correct` plays on (the shell sets it from the game's world). */
    var timbre: SfxTimbre = SfxTimbre.bell

    val muted: Boolean get() = LudusDebug.has("LUDUS_MUTE") || !LudusSettings.sound

    private val logging: Boolean get() = LudusDebug.has("LUDUS_SFX_LOG")

    fun play(kind: SfxKind, volume: Float = 1f) {
        if (logging) LudusDebug.log("[Sfx] $kind ($timbre)")
        if (muted) return
        val key = if (kind is SfxKind.Correct) CacheKey(SfxKind.Correct(kind.combo.coerceIn(1, 8)), timbre)
        else CacheKey(kind, SfxTimbre.bell)
        cache[key]?.let { start(it, volume); return }
        // Not made yet: synthesized off the main thread (a crowd takes a moment), played when ready.
        waiting.getOrPut(key) { ArrayList() }.add(volume)
        synthesize(key)
    }

    private fun start(buf: FloatArray, volume: Float) {
        val slot = slotBase + next
        next = (next + 1) % slots
        LudusMixer.play(buf, volume * mixerLevel, slot)
    }

    /** Synthesizes a world's right-answer dings (and the streak sting) before the first answer. */
    fun warm(t: SfxTimbre) {
        if (muted) return
        for (c in 1..8) synthesize(CacheKey(SfxKind.Correct(c), t))
        synthesize(CacheKey(SfxKind.streak, SfxTimbre.bell))
    }

    private fun synthesize(k: CacheKey) {
        if (cache.containsKey(k) || k in making) return
        making.add(k)
        val sr = LudusMixer.sampleRate.toDouble()
        synthQueue.execute {
            val samples = synth(k.kind, k.timbre, sr)
            Main.async {
                making.remove(k)
                cache[k] = samples
                for (v in waiting.remove(k).orEmpty()) start(samples, v)
            }
        }
    }

    /** LUDUS_SELFCHECK: every effect synthesizes to a short, audible, unclipped buffer. */
    fun selfCheck() {
        val sr = LudusMixer.sampleRate.toDouble()
        val bad = ArrayList<String>()
        fun check(name: String, s: FloatArray) {
            val peak = s.maxOfOrNull { abs(it) } ?: 0f
            val rms = sqrt(s.fold(0.0) { a, x -> a + x * x } / maxOf(1, s.size))
            val dur = s.size / sr
            if (s.isEmpty() || peak < 0.05f || peak > 0.91f || dur > 2.0 || s.any { it.isNaN() }) bad.add("$name peak=$peak dur=$dur")
            LudusDebug.log("[Sfx] check %s peak=%.2f rms=%.3f dur=%.2fs".format(name, peak, rms, dur))
        }
        for (k in SfxKind.all) check("$k", synth(k, SfxTimbre.bell, sr))
        for (t in SfxTimbre.entries) for (c in listOf(1, 4, 8)) check("correct$c/$t", synth(SfxKind.Correct(c), t, sr))
        LudusDebug.log("SFX SELFCHECK ${if (bad.isEmpty()) "PASS" else "FAIL"} ${bad.joinToString("; ")}")
    }

    // MARK: Synthesis (pure; runs on the synth thread)

    private fun hz(midi: Double) = 440 * 2.0.pow((midi - 69) / 12)

    private class Buf(val sr: Double) {
        var a = FloatArray(0)
        fun ensure(n: Int) {
            if (a.size < n) a = a.copyOf(n)
        }
    }

    /** A tone: sum of (harmonic, amp) partials, attack/decay envelope, optional pitch glide. */
    private fun tone(o: Buf, at: Double, midi: Double, dur: Double, gain: Float,
                     partials: List<Pair<Double, Double>> = listOf(1.0 to 1.0, 2.0 to 0.35, 3.0 to 0.12),
                     attack: Double = 0.004, decay: Double = 6.0, glide: Double = 0.0) {
        val sr = o.sr
        val start = (at * sr).toInt()
        val n = (dur * sr).toInt()
        o.ensure(start + n)
        val phase = DoubleArray(partials.size)
        for (i in 0 until n) {
            val t = i / sr
            val f = hz(midi + glide * t / dur)
            val env = min(1.0, t / attack) * exp(-decay * t) * min(1.0, (dur - t) / 0.01)
            var v = 0.0
            for (j in partials.indices) {
                phase[j] += 2 * PI * f * partials[j].first / sr
                v += sin(phase[j]) * partials[j].second
            }
            o.a[start + i] += (v * env).toFloat() * gain
        }
    }

    private fun noise(o: Buf, at: Double, dur: Double, gain: Float, decay: Double = 20.0, lowpass: Double = 0.3, attack: Double = 0.003) {
        val sr = o.sr
        // The one-pole lowpass was tuned at 44.1 kHz: keep its cutoff at another rate.
        val lp = 1 - (1 - lowpass).pow(44_100.0 / sr)
        val start = (at * sr).toInt()
        val n = (dur * sr).toInt()
        o.ensure(start + n)
        var y = 0.0
        for (i in 0 until n) {
            val t = i / sr
            val x = Random.nextDouble(-1.0, 1.0)
            y += lp * (x - y)
            val env = min(1.0, t / attack) * exp(-decay * t) * min(1.0, (dur - t) / 0.01)
            o.a[start + i] += (y * env).toFloat() * gain
        }
    }

    /** A train of tiny woody clicks at a varying rate (a creak). `period(x)` is the gap at x ∈ 0…1. */
    private fun clicks(o: Buf, at: Double, dur: Double, gain: Float, period: (Double) -> Double) {
        var t = 0.0
        while (t < dur) {
            val env = sin(PI * t / dur).toFloat()
            noise(o, at + t, 0.012, gain * env, decay = 260.0, lowpass = 0.35)
            tone(o, at + t, 50.0, 0.012, gain * 0.6f * env, partials = listOf(1.0 to 1.0, 3.0 to 0.5), decay = 200.0)
            t += period(t / dur)
        }
    }

    private fun p(vararg x: Pair<Double, Double>) = x.toList()

    /** The right-answer ding on a world's instrument; `base` climbs the pentatonic with the combo. */
    private fun ding(o: Buf, base: Double, timbre: SfxTimbre) {
        when (timbre) {
            SfxTimbre.bell -> {
                tone(o, 0.0, base, 0.18, 0.32f, decay = 14.0)
                tone(o, 0.07, base + 7, 0.28, 0.28f, decay = 10.0)
            }
            SfxTimbre.marimba -> {
                val m = p(1.0 to 1.0, 3.9 to 0.22, 9.2 to 0.05)
                tone(o, 0.0, base - 12, 0.22, 0.36f, m, attack = 0.002, decay = 13.0)
                tone(o, 0.08, base - 5, 0.32, 0.32f, m, attack = 0.002, decay = 10.0)
            }
            SfxTimbre.chime -> {
                val c = p(1.0 to 1.0, 2.76 to 0.35, 5.4 to 0.12)
                tone(o, 0.0, base + 5, 0.3, 0.25f, c, decay = 8.0)
                tone(o, 0.09, base + 12, 0.5, 0.22f, c, decay = 6.0)
            }
            SfxTimbre.kalimba -> {
                val k = p(1.0 to 1.0, 5.9 to 0.14, 2.0 to 0.1)
                tone(o, 0.0, base - 5, 0.25, 0.36f, k, attack = 0.002, decay = 11.0)
                tone(o, 0.075, base + 2, 0.38, 0.32f, k, attack = 0.002, decay = 8.0)
            }
            SfxTimbre.brass -> {
                val b = p(1.0 to 1.0, 2.0 to 0.55, 3.0 to 0.3, 4.0 to 0.15, 5.0 to 0.07)
                tone(o, 0.0, base - 12, 0.14, 0.2f, b, attack = 0.025, decay = 6.0)
                tone(o, 0.12, base - 5, 0.3, 0.22f, b, attack = 0.03, decay = 5.0)
            }
            SfxTimbre.bubble -> {
                tone(o, 0.0, base - 7, 0.12, 0.34f, p(1.0 to 1.0, 2.0 to 0.1), decay = 16.0, glide = 9.0)
                tone(o, 0.08, base, 0.18, 0.3f, p(1.0 to 1.0, 2.0 to 0.1), decay = 12.0, glide = 7.0)
            }
            SfxTimbre.woodblock -> {
                val w = p(1.0 to 1.0, 2.6 to 0.3)
                tone(o, 0.0, base - 12, 0.07, 0.38f, w, attack = 0.001, decay = 45.0)
                noise(o, 0.0, 0.015, 0.1f, decay = 200.0, lowpass = 0.5)
                tone(o, 0.09, base - 5, 0.09, 0.38f, w, attack = 0.001, decay = 38.0)
                noise(o, 0.09, 0.015, 0.1f, decay = 200.0, lowpass = 0.5)
            }
            SfxTimbre.harp -> {
                val h = p(1.0 to 1.0, 2.0 to 0.45, 3.0 to 0.2, 4.0 to 0.08)
                for ((i, m) in listOf(0.0, 4.0, 7.0).withIndex()) {
                    tone(o, i * 0.05, base - 12 + m, 0.45, 0.21f, h, attack = 0.002, decay = 6.0)
                }
            }
        }
    }

    internal fun synth(k: SfxKind, timbre: SfxTimbre, sr: Double): FloatArray {
        val o = Buf(sr)
        val penta = doubleArrayOf(0.0, 2.0, 4.0, 7.0, 9.0, 12.0, 14.0, 16.0)
        val nasal = p(1.0 to 1.0, 2.0 to 0.75, 3.0 to 0.55, 4.0 to 0.35, 5.0 to 0.2, 6.0 to 0.1)
        when (k) {
            is SfxKind.Correct -> ding(o, 76 + penta[k.combo.coerceIn(1, 8) - 1], timbre)
            SfxKind.wrong -> {
                tone(o, 0.0, 52.0, 0.26, 0.34f, p(1.0 to 1.0, 2.0 to 0.2), decay = 9.0, glide = -5.0)
                noise(o, 0.0, 0.05, 0.08f, decay = 60.0)
            }
            SfxKind.levelUp -> {
                for ((i, m) in listOf(72.0, 76.0, 79.0, 84.0).withIndex()) {
                    tone(o, i * 0.085, m, if (i == 3) 0.7 else 0.22, 0.26f, decay = if (i == 3) 3.5 else 9.0)
                }
                tone(o, 0.255, 88.0, 0.6, 0.12f, decay = 4.0)
            }
            SfxKind.win -> {
                for ((i, m) in listOf(67.0, 72.0, 76.0, 79.0, 84.0, 88.0).withIndex()) {
                    tone(o, i * 0.09, m, 0.9 - i * 0.05, 0.2f, decay = 3.0)
                }
                for (i in 0 until 6) tone(o, 0.55 + i * 0.05, 96 + (i % 3) * 3.0, 0.25, 0.05f, p(1.0 to 1.0), decay = 12.0)
            }
            SfxKind.pop -> {
                tone(o, 0.0, 84.0, 0.09, 0.35f, p(1.0 to 1.0), decay = 30.0, glide = 10.0)
                noise(o, 0.0, 0.03, 0.12f, decay = 120.0, lowpass = 0.6)
            }
            SfxKind.coin -> {
                tone(o, 0.0, 95.0, 0.12, 0.18f, p(1.0 to 1.0, 2.76 to 0.5, 5.4 to 0.25), decay = 25.0)
                tone(o, 0.06, 100.0, 0.4, 0.18f, p(1.0 to 1.0, 2.76 to 0.5, 5.4 to 0.25), decay = 8.0)
            }
            SfxKind.whoosh -> noise(o, 0.0, 0.25, 0.3f, decay = 8.0, lowpass = 0.08)
            SfxKind.chomp -> {
                noise(o, 0.0, 0.07, 0.35f, decay = 50.0, lowpass = 0.25)
                noise(o, 0.11, 0.07, 0.3f, decay = 50.0, lowpass = 0.25)
                tone(o, 0.0, 45.0, 0.08, 0.25f, p(1.0 to 1.0), decay = 40.0)
            }
            SfxKind.tick -> tone(o, 0.0, 96.0, 0.035, 0.15f, p(1.0 to 1.0), decay = 80.0)
            SfxKind.thud -> {
                tone(o, 0.0, 40.0, 0.18, 0.45f, p(1.0 to 1.0, 1.5 to 0.3), decay = 22.0, glide = -6.0)
                noise(o, 0.0, 0.06, 0.12f, decay = 70.0, lowpass = 0.15)
            }
            SfxKind.sparkle -> {
                val steps = doubleArrayOf(0.0, 4.0, 7.0, 11.0, 14.0)
                for (i in 0 until 5) tone(o, i * 0.045, 88 + steps[i], 0.3, 0.1f, p(1.0 to 1.0, 3.0 to 0.2), decay = 9.0)
            }
            SfxKind.streak -> {
                for ((i, m) in listOf(79.0, 83.0, 86.0, 91.0).withIndex()) {
                    tone(o, i * 0.055, m, if (i == 3) 0.5 else 0.12, 0.22f, p(1.0 to 1.0, 2.0 to 0.3), decay = if (i == 3) 6.0 else 18.0)
                }
                tone(o, 0.165, 95.0, 0.45, 0.08f, p(1.0 to 1.0, 2.76 to 0.3), decay = 7.0)
                noise(o, 0.15, 0.3, 0.04f, decay = 10.0, lowpass = 0.9)
            }
            SfxKind.bell -> {
                val partials = p(0.5 to 0.5, 1.0 to 1.0, 1.19 to 0.45, 1.5 to 0.3, 2.0 to 0.28, 2.5 to 0.15, 3.0 to 0.1)
                tone(o, 0.0, 67.0, 1.7, 0.3f, partials, attack = 0.002, decay = 2.2)
            }
            SfxKind.splash -> {
                noise(o, 0.0, 0.45, 0.55f, decay = 9.0, lowpass = 0.22)
                noise(o, 0.02, 0.2, 0.2f, decay = 18.0, lowpass = 0.6)
                for (i in 0 until 4) tone(o, 0.08 + i * 0.07, 80 + ((i * 3) % 7).toDouble(), 0.08, 0.08f, p(1.0 to 1.0), decay = 30.0, glide = 8.0)
            }
            SfxKind.cheer -> {
                for (i in 0 until 10) {
                    val t0 = i * 0.04
                    tone(o, t0, 57 + ((i * 5) % 12).toDouble(), 1.1 - t0, 0.05f, nasal, attack = 0.12, decay = 2.2, glide = 3.0 + (i % 3))
                }
                for (j in 0 until 6) noise(o, j * 0.12, 0.5, 0.12f, decay = 4.0, lowpass = 0.12, attack = 0.08)
            }
            SfxKind.groan -> {
                for (i in 0 until 6) tone(o, i * 0.03, 55 + ((i * 4) % 9).toDouble(), 0.8, 0.05f, nasal, attack = 0.1, decay = 2.5, glide = -5.0)
                noise(o, 0.0, 0.6, 0.06f, decay = 4.0, lowpass = 0.1, attack = 0.08)
            }
            SfxKind.gallop -> {
                for (bar in 0 until 2) for ((j, dt) in listOf(0.0, 0.085, 0.17).withIndex()) {
                    val t = bar * 0.38 + dt
                    tone(o, t, 43.0 + j, 0.07, 0.34f, p(1.0 to 1.0, 2.3 to 0.3), decay = 50.0)
                    noise(o, t, 0.04, 0.16f, decay = 90.0, lowpass = 0.4)
                }
            }
            SfxKind.creak -> clicks(o, 0.0, 0.55, 0.6f) { x -> 0.012 + 0.02 * abs(sin(x * PI * 1.5)) }
            SfxKind.squeak -> {
                tone(o, 0.0, 96.0, 0.09, 0.16f, p(1.0 to 1.0, 2.0 to 0.2), attack = 0.01, decay = 12.0, glide = 5.0)
                tone(o, 0.13, 98.0, 0.11, 0.15f, p(1.0 to 1.0, 2.0 to 0.2), attack = 0.01, decay = 10.0, glide = 4.0)
            }
            SfxKind.coo -> {
                val soft = p(1.0 to 1.0, 2.0 to 0.12)
                tone(o, 0.0, 62.0, 0.18, 0.32f, soft, attack = 0.04, decay = 4.0, glide = 2.0)
                tone(o, 0.2, 65.0, 0.34, 0.34f, soft, attack = 0.05, decay = 3.0, glide = -3.0)
                tone(o, 0.58, 61.0, 0.22, 0.24f, soft, attack = 0.04, decay = 5.0, glide = -1.0)
            }
            SfxKind.bray -> {
                for (r in 0 until 2) {
                    val t = r * 0.62
                    tone(o, t, 74.0, 0.24, 0.09f, nasal, attack = 0.03, decay = 3.0, glide = 2.0)
                    tone(o, t + 0.26, 58.0, 0.32, 0.11f, nasal, attack = 0.03, decay = 3.0, glide = -3.0)
                }
            }
            SfxKind.crow -> {
                val notes = listOf(doubleArrayOf(0.0, 72.0, 0.1, 0.0), doubleArrayOf(0.12, 77.0, 0.1, 0.0),
                    doubleArrayOf(0.24, 79.0, 0.12, 0.0), doubleArrayOf(0.39, 79.0, 0.5, -5.0))
                for (n in notes) tone(o, n[0], n[1], n[2], 0.1f, nasal, attack = 0.015, decay = 2.5, glide = n[3])
            }
            SfxKind.hum -> {
                tone(o, 0.0, 50.0, 0.34, 0.22f, p(1.0 to 1.0, 2.0 to 0.45, 3.0 to 0.15), attack = 0.08, decay = 2.0, glide = 0.6)
                tone(o, 0.0, 57.0, 0.34, 0.08f, p(1.0 to 1.0), attack = 0.1, decay = 2.0)
                noise(o, 0.0, 0.34, 0.04f, decay = 3.0, lowpass = 0.05, attack = 0.1)
            }
            SfxKind.horn -> {
                val reed = p(1.0 to 1.0, 2.0 to 0.8, 3.0 to 0.55, 4.0 to 0.3, 5.0 to 0.15, 6.0 to 0.08)
                tone(o, 0.0, 50.0, 0.24, 0.12f, reed, attack = 0.03, decay = 1.5)
                tone(o, 0.3, 50.0, 0.6, 0.13f, reed, attack = 0.04, decay = 1.4, glide = -0.6)
                tone(o, 0.3, 57.0, 0.6, 0.05f, reed, attack = 0.05, decay = 1.6, glide = -0.6)
            }
            SfxKind.ooh -> {
                for (i in 0 until 7) tone(o, i * 0.025, 57 + ((i * 5) % 9).toDouble(), 0.7, 0.07f,
                    p(1.0 to 1.0, 2.0 to 0.3, 3.0 to 0.08), attack = 0.14, decay = 3.0, glide = 2.5)
                noise(o, 0.0, 0.5, 0.05f, decay = 5.0, lowpass = 0.08, attack = 0.1)
            }
            SfxKind.clang -> {
                tone(o, 0.0, 43.0, 0.16, 0.35f, p(1.0 to 1.0, 1.5 to 0.3), decay = 26.0, glide = -4.0)
                tone(o, 0.0, 74.0, 0.6, 0.12f, p(1.0 to 1.0, 2.76 to 0.55, 5.4 to 0.3, 8.9 to 0.12), decay = 7.0)
                noise(o, 0.0, 0.05, 0.18f, decay = 80.0, lowpass = 0.5)
            }
            SfxKind.flap -> {
                for (i in 0 until 3) noise(o, i * 0.085, 0.07, 0.8f - i * 0.15f, decay = 45.0, lowpass = 0.22, attack = 0.012)
            }
            SfxKind.sizzle -> {
                noise(o, 0.0, 0.75, 0.2f, decay = 4.0, lowpass = 0.85, attack = 0.02)
                for (i in 0 until 7) noise(o, 0.03 + ((i * 37) % 60) / 100.0, 0.01, 0.22f, decay = 300.0, lowpass = 0.7)
            }
        }
        // Normalize gently so nothing clips.
        val out = o.a
        val peak = out.maxOfOrNull { abs(it) } ?: 0f
        if (peak > 0.9f) {
            val g = 0.9f / peak
            for (i in out.indices) out[i] *= g
        }
        return out
    }
}
