package com.timpson.sounditout.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.timpson.sounditout.BuildConfig
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tanh

// Port of Voice.swift.
//
// Speech has two tiers, and the order matters.
//
// 1. A bundled recording, if one exists. This is where real human audio lands:
//    Lingua Libre / Wikimedia Commons publishes ~107k English word recordings
//    under CC BY-SA, and the 44 letter sounds are worth recording by hand so the
//    schwa is controlled ("/b/", never "buh").
// 2. On-device synthesis (TextToSpeech), so every word speaks today.
//
// Drop `<word>.m4a` into ios/Resources/Sounds and tier 1 takes over with no code
// change (Gradle copies every .m4a there into assets/sounds/).
//
// Every completion callback runs on the main thread.
//
// Debug builds log every start, finish, cancel and interruption to logcat tag
// "SIOVoice" (see [trace]); release builds compile it out.
object Voice {
    private var appContext: Context? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    /** The engine failed to start: speech completes at once, as if said. */
    private var ttsFailed = false
    /** The utterance handed to the engine and not yet finished. AVSpeechSynthesizer's
     *  isSpeaking is true the moment speak() returns; TextToSpeech.isSpeaking lags
     *  until the engine picks the request up, so whenIdle reads this as well. */
    private var ttsSpeaking: String? = null
    /** The app is in the background. iOS suspends the app (no background audio
     *  mode), so nothing is heard; here the voice is stopped and new prompts are
     *  held silently until the app comes back (see [background]). */
    private var backgrounded = false
    /** An utterance asked for before the engine finished starting up. */
    private var queued: Pair<String, String>? = null
    private var player: MediaPlayer? = null
    private var fx: AudioTrack? = null
    private var utteranceSeq = 0

    /** Called when the current utterance or recording finishes, so a caller can
     *  hold off on accepting input until the word has actually been said. */
    private var onDone: (() -> Unit)? = null
    /** The utterance id (String) or MediaPlayer that owns `onDone`. A callback from
     *  anything else — typically the utterance a new one just interrupted — is
     *  ignored; otherwise the old one's "stopped" would run the NEW one's completion
     *  straight away (choices unlocking while the prompt is still being said). */
    private var owner: Any? = null
    /** What `owner` is saying, for the debug trace. */
    private var ownerLabel: String? = null

    const val TAG = "SIOVoice"

    /** Debug-only voice trace (logcat tag SIOVoice). The message is built only in
     *  debug builds; BuildConfig.DEBUG is a constant, so release drops it. */
    private inline fun trace(msg: () -> String) {
        if (BuildConfig.DEBUG) Log.d(TAG, msg())
    }

    /** Take ownership of the completion slot. Whatever owned it is dropped silently,
     *  exactly as on iOS (its completion never runs) — traced as a cancel. */
    private fun own(source: Any?, label: String, done: (() -> Unit)?) {
        if (owner != null) trace { "cancel $ownerLabel (interrupted by $label)" }
        owner = source; ownerLabel = label; onDone = done; ownerReplay = null
    }

    /** How to say what `owner` is saying again from the start — for coming back from
     *  the background ([background], [foreground]). */
    private var ownerReplay: (() -> Unit)? = null

    /** The bundled .m4a names (without extension) under assets/sounds/. Tests may set it. */
    @Volatile internal var clips: Set<String> = emptySet()

    // AVSpeechUtterance rate 0.36 against AVSpeech's default of 0.5 — "a beginning
    // reader needs it slow". TextToSpeech's rate is relative to 1.0 normal.
    const val SPEECH_RATE = 0.36f / 0.5f
    const val SPEECH_PITCH = 1.05f

    fun init(context: Context) {
        if (appContext != null) return
        val ctx = context.applicationContext
        appContext = ctx
        clips = (ctx.assets.list("sounds") ?: emptyArray())
            .filter { it.endsWith(".m4a") }.map { it.removeSuffix(".m4a") }.toSet()
        Buzz.init(ctx)
        tts = TextToSpeech(ctx) { status ->
            Main.async {
                val t = tts ?: return@async
                if (status == TextToSpeech.SUCCESS) {
                    t.language = Locale.US
                    t.setSpeechRate(SPEECH_RATE)
                    t.setPitch(SPEECH_PITCH)
                    t.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
                    )
                    t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String?) { trace { "tts playing $id" } }
                        override fun onDone(id: String?) { Main.async { ttsEnded(id, "done"); finish(id) } }
                        @Deprecated("Deprecated in Java")
                        override fun onError(id: String?) { Main.async { ttsEnded(id, "error"); finish(id) } }
                        override fun onStop(id: String?, interrupted: Boolean) { Main.async { ttsEnded(id, "stopped"); finish(id) } }
                    })
                    ttsReady = true
                    trace { "tts ready" }
                    queued?.let { (text, id) -> queued = null; if (owner == id && !backgrounded) speakNow(text, id) }
                } else {
                    // No engine: never strand a caller waiting for "done" — now or later.
                    ttsFailed = true
                    trace { "tts failed to start (status $status)" }
                    queued?.let { (_, id) -> queued = null; finish(id) }
                }
            }
        }
        // Warm the effects so the first chime isn't late.
        Thread { chimePcm; celebratePcm }.start()
    }

    fun say(text: String, then: (() -> Unit)? = null) {
        val key = text.lowercase().trim { it in ".!?, " }
        if (backgrounded) { hold("say \"$text\"", then) { say(text, then) }; return }
        if (key in clips) {
            val p = makePlayer(key)
            replacePlayer(p)
            own(p, "say \"$text\" (recording)", then)
            ownerReplay = { say(text, then) }
            trace { "start $ownerLabel" }
            if (p == null) { finish(null); return }
            p.setOnCompletionListener { finish(it) }
            runCatching { p.start() }.onFailure { finish(p) }
            return
        }
        val t = tts
        stopTts()
        val id = "u${++utteranceSeq}"
        own(id, "say \"$text\" ($id)", then)
        ownerReplay = { say(text, then) }
        when {
            t == null || ttsFailed -> { trace { "start $ownerLabel: no engine, finishing" }; finish(id) }
            !ttsReady -> { trace { "queued $ownerLabel (engine starting)" }; queued = text to id }
            else -> { trace { "start $ownerLabel" }; speakNow(text, id) }
        }
    }

    private fun speakNow(text: String, id: String) {
        ttsSpeaking = id
        val r = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) ?: TextToSpeech.ERROR
        if (r != TextToSpeech.SUCCESS) { ttsEnded(id, "rejected"); finish(id) }
    }

    /** synth.stopSpeaking(at: .immediate). The interrupted utterance's own stop
     *  callback arrives later and, no longer owning anything, is ignored. */
    private fun stopTts() {
        tts?.stop()
        ttsSpeaking = null
    }

    private fun ttsEnded(id: String?, how: String) {
        if (id != null && id == ttsSpeaking) ttsSpeaking = null
        trace { "tts $how $id" }
    }

    /** While backgrounded: take the completion slot without playing anything, and
     *  play it when the app comes back ([foreground]). iOS suspends the app, so its
     *  timers wait and the next prompt in a chain is heard on return, not skipped. */
    private fun hold(label: String, done: (() -> Unit)?, replay: () -> Unit) {
        val token = Any()
        own(token, label, done)
        held = token to replay
        trace { "held $ownerLabel (app in background)" }
    }

    /** The prompt asked for while in the background, to play on return. */
    private var held: Pair<Any, () -> Unit>? = null

    private fun finish(source: Any?) {
        if (source != null && source != owner) { trace { "ignored stale callback" }; return }
        val d = onDone
        trace { "finish ${ownerLabel ?: "(nothing)"}" }
        onDone = null; owner = null; ownerLabel = null; ownerReplay = null
        Main.async { d?.invoke() }
    }

    // MARK: app lifecycle (Android-only; iOS gets this from suspension)

    /** The app left the screen. iOS (no background audio mode) goes silent here;
     *  Android would keep talking from the pocket, so stop everything. Whatever was
     *  being said is said again from the start when the app comes back (a word cut
     *  in half is no prompt), and its completion then carries the chain on. */
    fun background() {
        if (backgrounded) return
        backgrounded = true
        trace { "interrupted: app in background${ownerLabel?.let { ", holding $it" } ?: ""}" }
        // Detach the completion from the player/utterance first, so the stop below
        // can't complete it now (and start the chain's next prompt in the background).
        if (owner != null) {
            val token = Any()
            owner = token
            ownerReplay?.let { held = token to it }
        }
        stopTts()
        queued = null
        replacePlayer(null)
        runCatching { fx?.stop() }
        stopSystemSounds()
    }

    /** Back on screen: say again whatever was cut off, or play what was asked for
     *  meanwhile, so the prompt chain carries on (as iOS, suspended, carries on). */
    fun foreground() {
        if (!backgrounded) return
        backgrounded = false
        trace { "resumed: app in foreground${ownerLabel?.let { ", resuming $it" } ?: ""}" }
        val h = held
        held = null
        if (h != null && h.first === owner) {
            trace { "replaying held $ownerLabel" }
            owner = null; ownerLabel = null; onDone = null
            h.second()
        } else if (owner != null) finish(owner)
    }

    private fun makePlayer(name: String): MediaPlayer? {
        val ctx = appContext ?: return null
        return runCatching {
            ctx.assets.openFd("sounds/$name.m4a").use { afd ->
                MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
                    )
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    prepare()
                }
            }
        }.getOrNull()
    }

    /** As on iOS, replacing the player silently drops the old one — no completion fires. */
    private fun replacePlayer(p: MediaPlayer?) {
        player?.let { old -> old.setOnCompletionListener(null); runCatching { old.release() } }
        player = p
    }

    private val isPlayerPlaying: Boolean get() = runCatching { player?.isPlaying == true }.getOrDefault(false)

    // MARK: effects

    /** A short rising tone for "you read it". Deliberately not a voice saying
     *  "well done" — that gets old by the fifth card, and it talks over the child.
     *  (iOS plays system sound 1104; Android has no equivalent, so it is synthesised.) */
    fun chime() { trace { "effect chime" }; chimePcm?.let { playSystemSound(it) } }

    /** The "YOU READ IT!" reward, for the one moment that earns it: a child saying a
     *  word aloud. iOS uses system sound 1322 (chosen by ear in SoundLab); Android
     *  can't ship that, so it plays the synthesised harp gliss from the same audition.
     *  A beginning reader often has their mouth at the speaker with eyes off the
     *  screen, so the reward has to be heard, not only seen. */
    fun celebrate() { trace { "effect celebrate" }; celebratePcm?.let { playSystemSound(it) } }

    private val chimePcm: ShortArray? by lazy {
        render(listOf(Tone(880.0, 0.0, 0.22, 0.7), Tone(1318.51, 0.07, 0.3, 0.8)), decay = 9.0)
    }
    private val celebratePcm: ShortArray? by lazy { harpGliss() }

    /** Effects in flight from [chime]/[celebrate]. iOS plays those as system sounds
     *  (AudioServicesPlaySystemSound), which never cut each other off — a Match board's
     *  celebrate and the award toast's chime 70 ms later both ring out — so each gets
     *  its own track, released once it has played. */
    private val systemSounds = mutableListOf<AudioTrack>()

    private fun playSystemSound(pcm: ShortArray) {
        if (backgrounded) { trace { "effect skipped (app in background)" }; return }
        val track = makeTrack(pcm) ?: return
        systemSounds += track
        runCatching { track.play() }
        Main.after(pcm.size.toDouble() / SAMPLE_RATE + 0.2) {
            if (systemSounds.remove(track)) runCatching { track.release() }
        }
    }

    private fun stopSystemSounds() {
        systemSounds.forEach { runCatching { it.stop(); it.release() } }
        systemSounds.clear()
    }

    /** Play rendered 16-bit mono 44.1kHz audio, replacing the last one (iOS keeps one
     *  `fx` player). Used by the sound audition (SoundLab). */
    fun playEffect(pcm: ShortArray) {
        if (backgrounded) { trace { "effect skipped (app in background)" }; return }
        runCatching { fx?.release() }
        fx = makeTrack(pcm)
        runCatching { fx?.play() }
    }

    private fun makeTrack(pcm: ShortArray): AudioTrack? =
        runCatching {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                )
                .setAudioFormat(
                    AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()
            track.write(pcm, 0, pcm.size)
            track
        }.getOrNull()

    /** One note struck at a time. */
    data class Tone(val f: Double, val start: Double, val dur: Double, val amp: Double)

    const val SAMPLE_RATE = 44_100

    /** Additive synth shared by every candidate sound: a click-free raised-cosine
     *  attack, a smooth exponential ring, then normalise-to-headroom + tanh soft-clip
     *  + tail-fade so nothing rattles a phone speaker. Returns 16-bit PCM (mono). */
    fun render(
        tones: List<Tone>,
        partials: List<Pair<Double, Double>> = listOf(1.0 to 1.0, 2.0 to 0.25),
        decay: Double = 3.6,
    ): ShortArray? {
        val sr = SAMPLE_RATE.toDouble()
        val end = tones.maxOfOrNull { it.start + it.dur } ?: return null
        if (end <= 0) return null
        val total = (end * sr).toInt()
        val buf = DoubleArray(total)
        for (tone in tones) {
            val start = (tone.start * sr).toInt()
            val n = (tone.dur * sr).toInt()
            for (k in 0 until n) {
                val i = start + k
                if (i >= total) break
                val t = k / sr
                val attack = if (t < 0.012) 0.5 - 0.5 * cos(PI * t / 0.012) else 1.0
                val env = attack * exp(-t * decay)
                var w = 0.0
                for ((h, a) in partials) w += a * sin(2 * PI * tone.f * h * t)
                buf[i] += env * w * tone.amp
            }
        }
        var peak = 1e-9
        for (v in buf) peak = max(peak, abs(v))
        val norm = 0.72 / peak
        val fadeN = (0.04 * sr).toInt()
        return ShortArray(total) { i ->
            var v = tanh(buf[i] * norm)
            if (i > total - fadeN) v *= (total - i).toDouble() / fadeN
            (max(-1.0, min(1.0, v)) * 32_000).toInt().toShort()
        }
    }

    /** A major-pentatonic run up just over an octave — the classic success sweep. */
    fun harpGliss(): ShortArray? {
        val freqs = listOf(523.25, 587.33, 659.25, 783.99, 880.0, 1046.50, 1174.66, 1318.51)
        val tones = freqs.mapIndexed { i, f -> Tone(f, i * 0.05, 0.9, 0.85) }
        return render(tones, partials = listOf(1.0 to 1.0, 2.0 to 0.2), decay = 4.2)
    }

    /** A RIFF/WAVE wrapper, as Voice.wav on iOS (for anything that wants a file). */
    fun wav(pcm: ShortArray, sampleRate: Int = SAMPLE_RATE): ByteArray {
        val dataBytes = pcm.size * 2
        val out = java.io.ByteArrayOutputStream(44 + dataBytes)
        fun u32(v: Int) { out.write(v and 0xff); out.write((v shr 8) and 0xff); out.write((v shr 16) and 0xff); out.write((v shr 24) and 0xff) }
        fun u16(v: Int) { out.write(v and 0xff); out.write((v shr 8) and 0xff) }
        out.write("RIFF".toByteArray()); u32(36 + dataBytes)
        out.write("WAVE".toByteArray())
        out.write("fmt ".toByteArray()); u32(16); u16(1); u16(1)
        u32(sampleRate); u32(sampleRate * 2); u16(2); u16(16)
        out.write("data".toByteArray()); u32(dataBytes)
        for (s in pcm) u16(s.toInt())
        return out.toByteArray()
    }

    /** Calls back when whatever is playing finishes — or straight away if nothing
     *  is. Callers use it to stop accepting taps while a word is being said.
     *  (As on iOS, `done` can run twice: once on finish and once from the safety net.) */
    fun whenIdle(done: () -> Unit) {
        // A sound-out is a chain of clips with gaps between them; waiting on the clip
        // playing now would re-arm a deck after its first sound, and the next tap would
        // throw the card away mid-word. Wait for the whole word instead. (iOS waits on
        // the first clip only — a bug there; its own comment says "until the word has
        // finished".)
        if (sequence != 0) {
            trace { "whenIdle: waiting for sequence $sequence" }
            sequenceWaiters += done
            Main.after(SEQUENCE_NET, done)
            return
        }
        val speaking = ttsSpeaking != null || tts?.isSpeaking == true || (queued != null)
        if (speaking || isPlayerPlaying) {
            trace { "whenIdle: busy with ${ownerLabel ?: "audio"}" }
            val existing = onDone
            onDone = { existing?.invoke(); done() }
            // A callback can be missed; never leave the screen dead because of it.
            Main.after(2.5, done)
        } else {
            Main.after(0.25, done)
        }
    }

    // MARK: phonemes

    /** Whether the phoneme clips are bundled. Until they are, the letters deck has
     *  nothing to play and should not ask for two taps. */
    val hasAnyLetterAudio: Boolean get() = hasPhoneme("s")

    /** A phoneme clip is `ph_<id>.m4a`, one per sound the app teaches, from the
     *  Phonicademy 44 Sounds pack (see tools/phoneme-clips-LICENSES.md). Synthesis
     *  can't make an isolated stop consonant — it gives silence or "kuh" — so a sound
     *  with no clip is never faked. */
    fun hasPhoneme(id: String): Boolean = id.split("+").filter { it.isNotEmpty() }.all { "ph_$it" in clips }

    /** Play one phoneme. "ng+k" plays two clips back to back; "_" (a silent letter)
     *  plays nothing and finishes straight away. */
    fun phoneme(id: String, then: (() -> Unit)? = null) {
        // Swift's split drops empty pieces, so "" plays nothing.
        val list = id.split("+").filter { it.isNotEmpty() && it != "_" }
        trace { "phoneme $id" }
        playClips(list, gap = 0.0, done = then, label = id)
    }

    private fun playClips(list: List<String>, gap: Double, done: (() -> Unit)?, label: String) {
        val first = list.firstOrNull()
        if (first == null) { trace { "phoneme $label done" }; Main.async { done?.invoke() }; return }
        if ("ph_$first" !in clips) { trace { "phoneme $label: no clip ph_$first" }; playClips(list.drop(1), gap, done, label); return }
        stopTts()
        queued = null
        val next: () -> Unit = { Main.after(gap) { playClips(list.drop(1), gap, done, label) } }
        if (backgrounded) { hold("phoneme ph_$first", done) { playClips(list, gap, done, label) }; return }
        val p = makePlayer("ph_$first")
        replacePlayer(p)
        own(p, "phoneme ph_$first", next)
        ownerReplay = { playClips(list, gap, done, label) }
        trace { "start $ownerLabel" }
        if (p == null) { finish(null); return }
        p.setOnCompletionListener { finish(it) }
        runCatching { p.start() }.onFailure { finish(p) }
    }

    private var soundOutRun = 0
    /** A prompt made of several clips with gaps between them (a sound-out, a blend)
     *  that is playing now (0 = none), and whoever is waiting for it ([whenIdle]). */
    private var sequence = 0
    private var sequenceCount = 0
    private val sequenceWaiters = mutableListOf<() -> Unit>()
    /** Safety net while waiting on a sequence: longer than any word's clips. */
    private const val SEQUENCE_NET = 8.0

    /** Start a multi-clip prompt, so [whenIdle] waits for all of it rather than the
     *  clip playing now. Ends any sequence before it. */
    fun beginSequence(): Int {
        endSequence(sequence)
        sequenceCount += 1
        sequence = sequenceCount
        return sequence
    }

    /** The multi-clip part is over (its last clip or word is starting, or it was cut
     *  short): waiters now wait on what is playing, as [whenIdle] always has. */
    fun endSequence(id: Int) {
        if (id == 0 || id != sequence) return
        sequence = 0
        val w = sequenceWaiters.toList()
        sequenceWaiters.clear()
        w.forEach { whenIdle(it) }
    }

    /** Sound a word out: each grapheme's phoneme in turn (onStep lights it up),
     *  a breath, then the whole word. Silent letters light up with their partner
     *  but make no sound. A new call cancels one in progress. */
    /** Set from MainActivity's debug extras only (`soundhold n`). */
    @Volatile var soundHold: Int? = null

    fun soundOut(sounds: List<Sound>, word: String, onStep: (Int?) -> Unit, then: (() -> Unit)? = null) {
        soundOutRun += 1
        val run = soundOutRun
        endSequence(sequence)
        trace { "soundOut \"$word\" run $run: ${sounds.joinToString(" ") { "${it.grapheme}/${it.phoneme}" }}" }
        // Only sound a word out when every sound in it has a real recording. A word
        // with a sound we have no clip for (sh, ee …) is simply said whole: better
        // than sounding out three letters and skipping the fourth.
        if (!sounds.all { it.phoneme == "_" || hasPhoneme(it.phoneme) }) {
            trace { "soundOut \"$word\": a sound has no clip, saying it whole" }
            onStep(null)
            say(word, then)
            return
        }
        val seq = beginSequence()
        fun step(i: Int) {
            if (run != soundOutRun) { trace { "soundOut \"$word\" run $run stopped at step $i" }; return }
            if (i >= sounds.size) {
                Main.after(0.35) {
                    if (run != soundOutRun) return@after
                    onStep(null)
                    say(word, then)
                    endSequence(seq)
                }
                return
            }
            if (sounds[i].phoneme == "_") { step(i + 1); return }
            trace { "soundOut \"$word\" step $i ${sounds[i].grapheme}" }
            onStep(i)
            // Screenshots (debug `soundhold n`): stop a sounding-out on its n-th sound, lit.
            if (soundHold == i) return
            phoneme(sounds[i].phoneme) { Main.after(0.18) { step(i + 1) } }
        }
        step(0)
    }

    /** Stop any sounding-out in progress (leaving a card, starting another). */
    fun cancelSoundOut() {
        soundOutRun += 1
        trace { "soundOut cancel (run ${soundOutRun - 1})" }
        endSequence(sequence)
    }
}

/** A small physical yes and no. Feedback a child feels is more definite than
 *  anything on screen, and unlike a buzzer it carries no scolding. */
object Buzz {
    private var vibrator: Vibrator? = null

    fun init(context: Context) {
        vibrator = if (Build.VERSION.SDK_INT >= 31) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    // UINotificationFeedbackGenerator.success is a quick double tap.
    fun yes() = buzz(VibrationEffect.EFFECT_DOUBLE_CLICK, longArrayOf(0, 18, 60, 24), intArrayOf(0, 120, 0, 200))
    // UIImpactFeedbackGenerator(.soft)
    fun no() = buzz(VibrationEffect.EFFECT_TICK, longArrayOf(0, 20), intArrayOf(0, 90))
    /** A small tick under the finger while choosing — a face, a colour. Lighter than
     *  yes/no: it marks a choice, it does not judge it. */
    fun pick() = buzz(VibrationEffect.EFFECT_TICK, longArrayOf(0, 10), intArrayOf(0, 70))

    private fun buzz(predefined: Int, timings: LongArray, amps: IntArray) {
        val v = vibrator ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= 29) v.vibrate(VibrationEffect.createPredefined(predefined))
            else v.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
        }
    }
}
