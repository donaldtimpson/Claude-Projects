package com.timpsonlyceum.ludus.core

import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale

// MARK: - Library read-aloud (Games/LibraryVoice.swift) on Android TextToSpeech
//
// On-device synthesized speech so pre-readers can play: a 🔊 button repeats the cue, and each new
// item is said once automatically. en-US, the best offline voice, a child-friendly pace near iOS's
// (AVSpeech rate 0.42 ≈ 0.84× normal; pitch 1.05). Off with the sound switch / LUDUS_MUTE — then
// `then` still runs after a reading-time pause.
//
//   LibraryVoice.say("Seven", rate: 0.45) { … }   → LibraryVoice.say("Seven", rate = 0.45f) { … }
//   LibraryVoice.speaking / LibraryVoice.stop()    → the same
//
// A sound written between slashes — "What starts with /k/?" — is spoken as the bare sound (IPA via
// SSML <phoneme>, see `phonics`), not the letter name.
//
// LUDUS_VOICE_LOG=1 logs every line ("[LibraryVoice] …"; the shell's own lines also log as
// "[ShellVoice] …", the iOS format).

object LibraryVoice {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var failed = false
    /** A line asked for before the engine was ready: said as soon as it is. */
    private var pending: (() -> Unit)? = null
    private var pendingOnce: Once? = null
    private val finished = HashMap<String, Once>()
    private var seq = 0
    private var current: String? = null
    /** Set by the 🔊 button: the next `say` is a REPEAT (see iOS). */
    internal var repeatNext = false

    /** Starts the engine early (MainActivity), so the first line isn't late. */
    fun warm() {
        if (tts != null) return
        tts = TextToSpeech(Ludus.context) { status ->
            Main.async {
                if (status != TextToSpeech.SUCCESS) { failed = true; LudusDebug.log("LibraryVoice: no TTS engine"); flushPending(); return@async }
                val t = tts ?: return@async
                t.language = Locale.US
                pickVoice(t)
                t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) { id?.let { Main.async { done(it) } } }
                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) { id?.let { Main.async { done(it) } } }
                    override fun onStop(id: String?, interrupted: Boolean) { id?.let { Main.async { done(it) } } }
                })
                ready = true
                flushPending()
            }
        }
    }

    private fun flushPending() {
        val p = pending
        pendingOnce = null
        pending = null
        pendingOnce?.run(); pendingOnce = null
        p?.invoke()
    }

    /** The best en-US voice installed on the device (offline first, highest quality). */
    private fun pickVoice(t: TextToSpeech) {
        val vs: Set<Voice> = runCatching { t.voices }.getOrNull() ?: return
        val best = vs.filter { it.locale.language == "en" && it.locale.country == "US" && !it.features.contains("notInstalled") }
            .sortedWith(compareBy<Voice>({ it.isNetworkConnectionRequired }, { -it.quality }, { it.latency }))
            .firstOrNull() ?: return
        runCatching { t.voice = best }
    }

    /**
     * Says [text]. [then] runs once the voice is done (finished, cut off by the next line, or — when
     * sound is off — after a reading-time pause), so a game can start its clock AFTER the directions.
     * [rate] and [pitch] are AVSpeech's numbers (0.5 = normal rate).
     */
    fun say(text: String, rate: Float = 0.42f, pitch: Float = 1.05f, then: (() -> Unit)? = null) {
        val once = Once(then)
        val isRepeat = repeatNext
        repeatNext = false
        if (LudusDebug.has("LUDUS_VOICE_LOG")) LudusDebug.log("[LibraryVoice] $text")
        if (Sfx.muted || text.isEmpty()) {
            Main.after(readingTime(text)) { once.run() }
            return
        }
        warm()
        val speakNow = speakNow@{
            val t = tts
            if (t == null || failed) { Main.after(readingTime(text)) { once.run() }; return@speakNow }
            seq += 1
            val id = "lv$seq"
            if (isRepeat) {
                val held = finished.values.toList()
                finished.clear()
                held.forEach { it.held = true }
                once.chain(held)
            }
            // A new line cuts the one being said (QUEUE_FLUSH): its completion fires (onStop).
            finished[id] = once
            current = id
            t.setSpeechRate(rate / 0.5f)
            t.setPitch(pitch)
            val params = Bundle()
            t.speak(spoken(text), TextToSpeech.QUEUE_FLUSH, params, id)
        }
        if (ready || failed) speakNow() else {
            // Not ready yet: only the latest line waits (a later line would have cut it anyway).
            pendingOnce?.run()   // the line it replaces counts as cut off
            pendingOnce = once
            pending = { speakNow() }
        }
        // Belt and braces: if the voice never reports back, don't hold the game hostage.
        Main.after(readingTime(text) * 1.6 + 3) { once.run() }
    }

    /** True while a line is being spoken (lets a later line wait its turn instead of cutting in). */
    val speaking: Boolean
        get() = current != null || pending != null

    fun stop() {
        pending = null
        pendingOnce?.run(); pendingOnce = null
        current = null
        runCatching { tts?.stop() }
    }

    /** Roughly how long `text` takes to say at the game voice's pace. */
    fun readingTime(text: String): Double = max(0.8, text.length * 0.075)

    private fun max(a: Double, b: Double) = if (a > b) a else b

    /** Bare sounds the games ask for, as IPA (the iOS table, unchanged). */
    val phonics: Map<String, String> = mapOf(
        "b" to "bə", "k" to "kə", "c" to "kə", "p" to "pə", "t" to "tə", "d" to "də", "g" to "gə", "h" to "hə",
        "w" to "wə", "j" to "dʒə", "r" to "ɹə", "y" to "jə",
        "m" to "mmm", "n" to "nnn", "s" to "sss", "f" to "fff", "l" to "lll", "v" to "vvv", "z" to "zzz",
        "a" to "æ", "e" to "ɛ", "i" to "ɪ", "o" to "ɑ", "u" to "ʌ",
        "ă" to "æ", "ĕ" to "ɛ", "ĭ" to "ɪ", "ŏ" to "ɑ", "ŭ" to "ʌ",
        "ā" to "eɪ", "ē" to "i", "ī" to "aɪ", "ō" to "oʊ", "ū" to "u",
        "ch" to "tʃə", "sh" to "ʃʃʃ", "th" to "θθθ", "ck" to "kə", "ll" to "lll", "ng" to "ŋŋŋ",
        "br" to "bɹə", "cr" to "kɹə", "dr" to "dɹə", "fr" to "fɹə", "gr" to "gɹə", "pr" to "pɹə", "tr" to "tɹə",
        "cl" to "klə", "fl" to "flə", "pl" to "plə", "bl" to "blə", "gl" to "glə", "sl" to "sllə",
        "sn" to "snə", "sp" to "spə", "st" to "stə", "sk" to "skə", "sm" to "smə", "sw" to "swə",
        "oo" to "u", "yoo" to "ju", "aw" to "ɔ", "awf" to "ɔf", "ŭf" to "ʌf", "er" to "ɝ", "air" to "ɛɹ", "eer" to "ɪɹ",
        "shun" to "ʃən", "zhun" to "ʒən", "ks" to "ks", "ə" to "ʌ", "əl" to "əl",
    )

    /** The utterance for `text`: plain, or SSML with every /sound/ as an IPA <phoneme>. */
    private fun spoken(text: String): CharSequence {
        if (!Regex("/[^/]+/").containsMatchIn(text)) return text
        val sb = StringBuilder("<speak>")
        var rest = text
        while (true) {
            val open = rest.indexOf('/')
            val close = if (open >= 0) rest.indexOf('/', open + 1) else -1
            if (open < 0 || close < 0) break
            val key = rest.substring(open + 1, close)
            sb.append(esc(rest.substring(0, open)))
            val ipa = phonics[key.lowercase()]
            if (ipa != null) sb.append("<phoneme alphabet=\"ipa\" ph=\"").append(esc(ipa)).append("\">").append(esc(key)).append("</phoneme>")
            else sb.append(esc(key))
            rest = rest.substring(close + 1)
        }
        sb.append(esc(rest)).append("</speak>")
        return sb.toString()
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun done(id: String) {
        if (current == id) current = null
        finished.remove(id)?.run()
    }

    /** A completion that runs at most once. A `held` one ignores its own triggers and runs only
     *  when the repeat it was handed to finishes. */
    internal class Once(f: (() -> Unit)?) {
        private var f: (() -> Unit)? = f
        private var next = ArrayList<Once>()
        var held = false
        fun chain(others: List<Once>) { next.addAll(others) }
        fun run() {
            if (held) return
            val g = f
            f = null
            g?.invoke()
            val n = next
            next = ArrayList()
            n.forEach { it.held = false; it.run() }
        }
    }
}
