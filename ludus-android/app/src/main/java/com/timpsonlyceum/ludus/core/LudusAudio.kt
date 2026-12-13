package com.timpsonlyceum.ludus.core

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTimestamp
import android.media.AudioTrack
import android.os.Process

// MARK: - Audio out (LudusAudio.swift + the AVAudioEngine graphs of Sfx and ToneSynth)
//
// iOS: `LudusAudio` sets the AVAudioSession category off the main thread; Sfx and ToneSynth each run
// an AVAudioEngine with a pool of player nodes. Android: ONE software mixer feeding ONE low-latency
// AudioTrack at the device's native rate (no resampling, the fast mixer path). Sounds are
// pre-rendered sample arrays; a "slot" stands for a player node (a new sound on a slot cuts what that
// slot was playing — `.interrupts`). The mixer thread runs only while something sounds, then pauses
// the track after a few idle seconds, so nothing renders while no sound plays.
//
// Session categories don't exist on Android: effects and speech mix with other apps (no audio
// focus is taken); there is no silent switch — the Tabularium's sound switch (`LudusSettings.sound`)
// and LUDUS_MUTE are the mute.

object LudusAudio {
    /** Speech through the silent switch (iOS) — nothing to do on Android. */
    fun forSpeech() {}

    /** Sound effects' session (iOS) — nothing to do on Android. */
    fun forEffects() {}
}

object LudusMixer {
    /** The device's native output rate: every synth renders at it. */
    val sampleRate: Int by lazy {
        val r = AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC)
        if (r in 8000..192000) r else 48000
    }

    private class Voice(val samples: FloatArray, val gain: Float, val slot: Int, val start: Long) {
        var pos = 0
    }

    private val lock = Object()
    private val voices = ArrayList<Voice>()
    private var track: AudioTrack? = null
    private var thread: Thread? = null
    @Volatile private var framesWritten = 0L
    private var failed = false
    private const val block = 256
    private const val idleStopSeconds = 5.0

    /** Master level (iOS mixers: Sfx 0.8, ToneSynth 0.9 — applied by the callers). */
    var master = 1f

    /**
     * Plays [samples] (mono, at [sampleRate]) at [volume] on [slot]: anything [slot] was playing
     * stops (`.interrupts`). [atFrame]: start exactly at that output frame (see [frameFor]).
     */
    fun play(samples: FloatArray, volume: Float, slot: Int, atFrame: Long? = null) {
        if (samples.isEmpty() || failed) return
        synchronized(lock) {
            voices.removeAll { it.slot == slot }
            val start = maxOf(atFrame ?: 0L, framesWritten)
            voices.add(Voice(samples, volume, slot, start))
            ensureRunning()
            lock.notifyAll()
        }
    }

    /** Stops whatever [slot]s are playing. */
    fun stop(slots: Collection<Int>) {
        synchronized(lock) { voices.removeAll { it.slot in slots } }
    }

    /** Is anything on these slots still sounding (or waiting to start)? */
    fun sounding(slots: Collection<Int>): Boolean = synchronized(lock) { voices.any { it.slot in slots } }

    /** The output frame that will be written next (later sounds can't start before it). */
    val writeHead: Long get() = framesWritten

    /**
     * When output frame [frame] reaches the speaker, in [Main.now] seconds (latency included),
     * from the track's timestamp; an estimate from the buffer size until the track reports one.
     */
    fun timeOf(frame: Long): Double {
        val t = track
        val sr = sampleRate.toDouble()
        if (t != null) {
            val ts = AudioTimestamp()
            if (runCatching { t.getTimestamp(ts) }.getOrDefault(false) && ts.nanoTime > 0) {
                return ts.nanoTime / 1e9 + (frame - ts.framePosition) / sr
            }
        }
        // No timestamp yet: what's queued in the track is still ahead of the speaker.
        val buffered = (t?.bufferSizeInFrames ?: (2 * block)).toLong()
        return Main.now() + (frame - framesWritten + buffered) / sr
    }

    /** The frame that reaches the speaker [lead] seconds from now (for sample-accurate starts). */
    fun frameFor(lead: Double): Long = framesWritten + (lead * sampleRate).toLong() + (track?.bufferSizeInFrames ?: 0)

    private fun ensureRunning() {
        if (thread?.isAlive == true) return
        if (track == null) {
            track = runCatching { makeTrack() }.getOrNull()
            if (track == null) { failed = true; LudusDebug.log("LudusMixer: no audio output"); return }
        }
        val th = Thread({ runLoop() }, "ludus-mixer")
        thread = th
        th.start()
    }

    private fun makeTrack(): AudioTrack {
        val sr = sampleRate
        val min = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        val b = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(sr).setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(maxOf(min, block * 4 * 4))
            .setTransferMode(AudioTrack.MODE_STREAM)
        b.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
        return b.build()
    }

    private fun runLoop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val t = track ?: return
        val buf = FloatArray(block)
        var idleSince = -1.0
        runCatching { t.play() }
        while (true) {
            val anything: Boolean
            synchronized(lock) {
                java.util.Arrays.fill(buf, 0f)
                val f0 = framesWritten
                val it = voices.iterator()
                while (it.hasNext()) {
                    val v = it.next()
                    // Where this block meets the voice: it may start part-way in.
                    val off = (v.start - f0).coerceAtLeast(0L)
                    if (off >= block) continue
                    var i = off.toInt()
                    val g = v.gain * master
                    while (i < block && v.pos < v.samples.size) {
                        buf[i] += v.samples[v.pos] * g
                        i++; v.pos++
                    }
                    if (v.pos >= v.samples.size) it.remove()
                }
                anything = voices.isNotEmpty()
            }
            for (i in buf.indices) buf[i] = buf[i].coerceIn(-1f, 1f)
            val n = runCatching { t.write(buf, 0, block, AudioTrack.WRITE_BLOCKING) }.getOrDefault(-1)
            if (n < 0) break
            framesWritten += block
            if (anything) idleSince = -1.0 else {
                val now = Main.now()
                if (idleSince < 0) idleSince = now
                if (now - idleSince > idleStopSeconds) {
                    synchronized(lock) {
                        if (voices.isEmpty()) {
                            // (No flush: every written frame is played, so written = presented
                            // frames stay in step for `timeOf`.)
                            runCatching { t.pause() }
                            thread = null
                            return
                        }
                    }
                }
            }
        }
        synchronized(lock) { thread = null }
    }
}
