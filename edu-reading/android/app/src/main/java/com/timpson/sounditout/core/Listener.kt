package com.timpson.sounditout.core

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

// Port of Listener.swift.
//
// "Can the child say the word and have us notice?"
//
// Yes — but only because this is verification, not open recognition: the target
// word is already known, so the job is to spot a match rather than transcribe a
// four-year-old from scratch. Children's speech is genuinely hard for recognisers
// (higher pitch, developing articulation, no sentence context on a lone word), so
// the whole thing is built around one rule:
//
//     IT CAN ONLY EVER SAY YES.
//
// A match celebrates. A non-match does nothing at all — no buzz, no red, no
// "try again". A small child is never told they were wrong on a signal we don't
// trust. That turns an unreliable technology into a safe one: false negatives are
// invisible, and there is no such thing as a false accusation.
//
// Recognition prefers on-device (the on-device recogniser where the system has one,
// EXTRA_PREFER_OFFLINE otherwise), so speech stays on the phone wherever it can.
//
// Android's SpeechRecognizer ends a session after each pause, where iOS's task runs
// until it is cancelled. To listen "the whole time the card is up" it is simply
// started again after every result or error, until stop() or a match.
class Listener(context: Context) {
    enum class State { OFF, LISTENING, HEARD, MATCHED }

    var state by mutableStateOf(State.OFF); private set
    /** Mic amplitude, 0…1, drives the pulsing ring. */
    var level by mutableDoubleStateOf(0.0); private set

    private val context = context.applicationContext
    private var recognizer: SpeechRecognizer? = null
    private var target = ""
    private var word = ""
    private var onMatch: (() -> Unit)? = null
    /** Bumped by stop() and every new listen(), so a callback from an old session
     *  (they arrive late) never restarts or matches for the new one. */
    private var run = 0

    fun listen(word: String, onMatch: () -> Unit) {
        if (!isAuthorized(context)) return
        stop()
        target = normalize(word)
        this.word = word
        this.onMatch = onMatch
        val r = makeRecognizer() ?: return
        recognizer = r
        state = State.LISTENING
        begin(++run)
    }

    fun stop() {
        run += 1
        recognizer?.let { r ->
            runCatching { r.cancel() }
            runCatching { r.destroy() }
        }
        recognizer = null
        level = 0.0
        if (state != State.MATCHED) state = State.OFF
    }

    /** Set once the on-device recogniser has said it has no English model: from then
     *  on the ordinary one (which still prefers offline) is used, as iOS falls back
     *  when `supportsOnDeviceRecognition` is false. Process-wide (in the companion),
     *  so each new deck doesn't trip over it again. */
    private var onDevice = false

    private fun makeRecognizer(): SpeechRecognizer? = runCatching {
        onDevice = !onDeviceFailed && Build.VERSION.SDK_INT >= 31 &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        if (onDevice) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        } else {
            SpeechRecognizer.createSpeechRecognizer(context)
        }
    }.getOrNull()

    private fun intent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        // Constrain the recogniser toward the word we are hoping for.
        if (Build.VERSION.SDK_INT >= 33) {
            putExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, arrayListOf(word))
        }
    }

    private fun begin(myRun: Int) {
        val r = recognizer ?: return
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                if (myRun != run) return
                // rmsdB runs roughly -2 (quiet room) to 10 (close, loud voice).
                level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f).toDouble()
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { if (myRun == run) level = 0.0 }
            override fun onError(error: Int) {
                if (myRun != run) return
                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) { stop(); return }
                // No English model to listen with. These never clear by retrying, so
                // a retry loop would just reopen the mic forever: fall back from the
                // on-device recogniser once, otherwise stay off — as iOS does when its
                // recogniser is unavailable. Nothing is ever reported to the child.
                if (Build.VERSION.SDK_INT >= 31 && (error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                        error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE)) {
                    if (onDevice) {
                        onDeviceFailed = true
                        val m = onMatch ?: return
                        Main.async { if (myRun == run) listen(word, m) }
                    } else {
                        stop()
                    }
                    return
                }
                // A non-match is never reported; just listen again.
                again(myRun, if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 0.5 else 0.15)
            }
            override fun onResults(results: Bundle?) {
                if (myRun != run) return
                heard(results)
                if (myRun == run && state != State.MATCHED) again(myRun, 0.05)
            }
            override fun onPartialResults(partialResults: Bundle?) {
                if (myRun != run) return
                heard(partialResults)
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        runCatching { r.startListening(intent()) }.onFailure { stop() }
    }

    private fun again(myRun: Int, after: Double) {
        Main.after(after) {
            if (myRun != run || recognizer == null || state == State.MATCHED) return@after
            begin(myRun)
        }
    }

    private fun heard(b: Bundle?) {
        val best = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return
        val said = normalize(best)
        if (said.isEmpty()) return
        if (state == State.LISTENING) state = State.HEARD
        if (matches(said, target)) {
            state = State.MATCHED
            val m = onMatch
            stop()
            m?.invoke()
        }
    }

    companion object {
        private var onDeviceFailed = false

        fun isAuthorized(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED && SpeechRecognizer.isRecognitionAvailable(context)

        // MARK: matching — generous on purpose

        fun normalize(s: String): String =
            s.lowercase().filter { it.isLetter() || it == ' ' }.trim(' ')

        /** Accepts the word anywhere in what was heard, and tolerates one wrong letter.
         *  A child saying "sad" for "sat" has done the reading work; the recogniser is
         *  far likelier to be at fault than the child. */
        fun matches(said: String, target: String): Boolean {
            if (said.contains(target)) return true
            for (token in said.split(" ").filter { it.isNotEmpty() }) {
                if (editDistance(token, target) <= (if (target.length <= 3) 1 else 2)) return true
            }
            return false
        }

        fun editDistance(a: String, b: String): Int {
            if (a.isEmpty()) return b.length
            if (b.isEmpty()) return a.length
            var prev = IntArray(b.length + 1) { it }
            for (i in 1..a.length) {
                val cur = IntArray(b.length + 1)
                cur[0] = i
                for (j in 1..b.length) {
                    cur[j] = if (a[i - 1] == b[j - 1]) prev[j - 1]
                    else minOf(prev[j - 1], prev[j], cur[j - 1]) + 1
                }
                prev = cur
            }
            return prev[b.length]
        }
    }
}

/**
 * Listener.requestAccess on iOS. Asked for only from the grown-ups' area — a Kids
 * app puts a parental gate before any permission prompt. Call the returned function
 * with a completion; it reports whether listening is now possible.
 *
 *     val ask = rememberListenerAccess()
 *     ask { ok -> settings.listenForVoice = ok; settings.save() }
 */
@Composable
fun rememberListenerAccess(): ((Boolean) -> Unit) -> Unit {
    val context = LocalContext.current
    val pending = remember { arrayOfNulls<(Boolean) -> Unit>(1) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val done = pending[0]; pending[0] = null
        done?.invoke(granted && SpeechRecognizer.isRecognitionAvailable(context))
    }
    return remember(launcher) {
        { done ->
            if (Listener.isAuthorized(context)) done(true)
            else { pending[0] = done; launcher.launch(Manifest.permission.RECORD_AUDIO) }
        }
    }
}
