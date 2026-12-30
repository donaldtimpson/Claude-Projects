package com.timpsonlyceum.ludus.core

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.timpsonlyceum.ludus.BuildConfig

// MARK: - The main thread, the app context and the DEBUG hooks
//
// Swift → Kotlin:
//   DispatchQueue.main.asyncAfter(deadline: .now() + t) { … }   →  Main.after(t) { … }
//   DispatchQueue.main.async { … }                              →  Main.async { … }
//   ProcessInfo.processInfo.environment["LUDUS_X"]              →  LudusDebug.env("LUDUS_X")
//   NSLog("…")                                                  →  LudusDebug.log("…")   (logcat tag "Ludus")
//   Date()  (for intervals)                                     →  Main.now()            (seconds, monotonic)

/** The application context (set by [com.timpsonlyceum.ludus.LudusApplication]). */
@SuppressLint("StaticFieldLeak")
object Ludus {
    lateinit var context: Context
        private set

    fun install(app: Context) {
        context = app.applicationContext
    }
}

/** The main thread: `DispatchQueue.main` in Kotlin. Every model and the shell run on it. */
object Main {
    private val handler = Handler(Looper.getMainLooper())

    /** Runs [block] on the main thread after [seconds] (`DispatchQueue.main.asyncAfter`). */
    fun after(seconds: Double, block: () -> Unit): Runnable {
        val r = Runnable(block)
        handler.postDelayed(r, (seconds * 1000).toLong().coerceAtLeast(0))
        return r
    }

    /** Runs [block] on the next turn of the main loop (`DispatchQueue.main.async`). */
    fun async(block: () -> Unit): Runnable {
        val r = Runnable(block)
        handler.post(r)
        return r
    }

    /** Drops a pending [after] / [async] (rarely needed: guard on a generation counter instead). */
    fun cancel(r: Runnable?) {
        if (r != null) handler.removeCallbacks(r)
    }

    /** Seconds on the monotonic clock (`System.nanoTime`, the same base as audio timestamps and
     *  touch events) — for "how long since" (Swift `Date()` arithmetic) and rhythm timing. */
    fun now(): Double = System.nanoTime() / 1e9

    /** A game's clock: [now] (or a frame time [t] read from it), held at the frozen moment in a
     *  DEBUG hold freeze (`LUDUS_FREEZE_HOLD`, [LudusDebug]) so the game holds still — iOS's
     *  `ludusMediaTime()` / `ludusFrameDate`. */
    fun gameNow(t: Double = now()): Double = minOf(t, frozenAt)

    @Volatile internal var frozenAt = Double.POSITIVE_INFINITY

    /** Wall-clock milliseconds (for saves that store a date). */
    fun wallMillis(): Long = System.currentTimeMillis()

    @Suppress("unused")
    private val boot = SystemClock.elapsedRealtime()

    val isMain: Boolean get() = Looper.myLooper() == Looper.getMainLooper()
}

/**
 * The DEBUG hooks. Every `LUDUS_*` environment variable of the iOS app is an intent extra here,
 * read once at launch (debug builds only; a release build always answers null):
 *
 *     adb shell am start -n com.timpsonlyceum.ludus/.MainActivity \
 *         --es LUDUS_GAME ballista --es LUDUS_AUTOPLAY 1 --es LUDUS_BOT 0.9
 *
 * Any extra type works (`--es`, `--ei`, `--ez`, `--ef`); values are read as strings.
 * A hook that only needs to be present (`LUDUS_MUTE`, `LUDUS_VOICE_LOG` …) can take any value.
 */
object LudusDebug {
    private var extras: Map<String, String> = emptyMap()

    /** Reads the `LUDUS_*` extras of the launch intent (MainActivity.onCreate / onNewIntent). */
    fun load(intent: Intent?) {
        if (!BuildConfig.DEBUG) return
        val b = intent?.extras ?: return
        val m = HashMap<String, String>()
        for (k in b.keySet()) {
            if (!k.startsWith("LUDUS_")) continue
            @Suppress("DEPRECATION")
            m[k] = b.get(k)?.toString() ?: "1"
        }
        if (m.isNotEmpty()) {
            extras = m
            log("debug hooks: $m")
        }
    }

    /** `ProcessInfo.processInfo.environment[name]` — null in release builds or when unset. */
    fun env(name: String): String? = if (BuildConfig.DEBUG) extras[name] else null

    /** The hook is set (any value). */
    fun has(name: String): Boolean = env(name) != null

    fun int(name: String): Int? = env(name)?.trim()?.toIntOrNull()
    fun double(name: String): Double? = env(name)?.trim()?.toDoubleOrNull()

    val isDebug: Boolean get() = BuildConfig.DEBUG

    /** `NSLog` — logcat tag "Ludus" (`adb logcat -s Ludus`). */
    fun log(msg: String) {
        if (!BuildConfig.DEBUG) return      // release builds log nothing
        Log.i("Ludus", msg)
        freezeSee(msg)
    }

    /** A freeze point that is not logged: [msg] stands for the moment [at] on the game clock (a
     *  beat scheduled ahead, e.g. "[Maestro] beat=40."), see `LUDUS_FREEZE_HOLD` below. */
    fun freezePoint(msg: String, at: Double) = freezeSee(msg, at)

    private var freezeSeen = 0

    /**
     * DEBUG `LUDUS_FREEZE=<text>` (+ `LUDUS_FREEZE_N=n`, default 1, and `LUDUS_FREEZE_AFTER=s`,
     * default 0): `s` seconds after the n-th debug log line containing <text> (a PACE line,
     * `[Sfx] win`, `[LibraryVoice] …`, `[Notice] …`) the app stops itself (SIGSTOP), so the screen
     * holds that exact moment for a screenshot — the same hook as iOS's `LudusFreeze`.
     *
     * `LUDUS_FREEZE_HOLD=<settle s>`: the game clock ([Main.gameNow]) stops at exactly `s` seconds
     * after that line, measured from the line itself, so a busy main thread that draws late still
     * draws that moment; the app keeps drawing for <settle> more seconds (the last frame lands,
     * flying coins come to rest) and only then stops itself.
     */
    private fun freezeSee(msg: String, gameTime: Double? = null) {
        if (!BuildConfig.DEBUG) return
        val text = extras["LUDUS_FREEZE"] ?: return
        if (text.isEmpty() || msg.startsWith("debug hooks") || msg.startsWith("[Freeze]") || !msg.contains(text)) return
        freezeSeen += 1
        if (freezeSeen != (int("LUDUS_FREEZE_N") ?: 1)) return
        val after = double("LUDUS_FREEZE_AFTER") ?: 0.0
        Log.i("Ludus", "[Freeze] %.2fs after: %s".format(after, msg))
        val hold = double("LUDUS_FREEZE_HOLD")
        if (hold != null) {
            val now = System.nanoTime() / 1e9
            Main.frozenAt = (gameTime ?: now) + after
            val wait = maxOf(0.0, Main.frozenAt - now)
            Main.after(wait) { Log.i("Ludus", "[Freeze] hold") }
            Main.after(wait + hold) {
                Log.i("Ludus", "[Freeze] now")
                android.os.Process.sendSignal(android.os.Process.myPid(), 19)   // SIGSTOP
            }
            return
        }
        Main.after(after) {
            Log.i("Ludus", "[Freeze] now")
            android.os.Process.sendSignal(android.os.Process.myPid(), 19)   // SIGSTOP
        }
    }
}
