package com.timpsonlyceum.ludus.core

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

// MARK: - Saves: UserDefaults → SharedPreferences
//
// `LudusDefaults` is `UserDefaults` with the same method names, over one SharedPreferences file.
// The keys are the iOS keys, character for character (`ludus_best_ballista`, `ludus_lvl_ballista` …).
//
//   UserDefaults.standard            → LudusDefaults.standard          (device-wide: sound, player list)
//   LudusStore.defaults              → LudusStore.defaults             (the CURRENT player's save)
//   d.integer(forKey: k)             → d.integer(k)
//   d.set(v, forKey: k)              → d.set(k, v)
//   d.bool(forKey: k) / string / double / object(forKey:) != nil  →  d.bool(k) / d.string(k) / d.double(k) / d.has(k)
//   d.data(forKey:) (Codable JSON)   → d.string(k) holding the JSON (kotlinx.serialization)
//   d.removeObject(forKey: k)        → d.remove(k)

class LudusDefaults(val name: String) {
    val prefs: SharedPreferences = Ludus.context.getSharedPreferences(name, Context.MODE_PRIVATE)

    fun has(key: String): Boolean = prefs.contains(key)

    /** `integer(forKey:)` — 0 when unset (also reads a stored Long/Double/Bool the way iOS would). */
    fun integer(key: String): Int = when (val v = prefs.all[key]) {
        is Int -> v
        is Long -> v.toInt()
        is Float -> v.toInt()
        is Boolean -> if (v) 1 else 0
        is String -> v.toDoubleOrNull()?.toInt() ?: 0
        else -> 0
    }

    fun bool(key: String): Boolean = when (val v = prefs.all[key]) {
        is Boolean -> v
        is Int -> v != 0
        is String -> v == "1" || v == "true"
        else -> false
    }

    /** `object(forKey:) as? Bool` — null when unset. */
    fun boolOrNull(key: String): Boolean? = if (prefs.contains(key)) bool(key) else null

    fun double(key: String): Double = when (val v = prefs.all[key]) {
        is Float -> v.toDouble()
        is Int -> v.toDouble()
        is Long -> v.toDouble()
        is String -> v.toDoubleOrNull() ?: 0.0
        else -> 0.0
    }

    fun string(key: String): String? = prefs.all[key] as? String

    fun set(key: String, value: Int) = prefs.edit().putInt(key, value).apply()
    fun set(key: String, value: Boolean) = prefs.edit().putBoolean(key, value).apply()
    /** Doubles are kept exactly (as a string), unlike a Float pref. */
    fun set(key: String, value: Double) = prefs.edit().putString(key, value.toString()).apply()
    fun set(key: String, value: String?) {
        if (value == null) remove(key) else prefs.edit().putString(key, value).apply()
    }

    fun remove(key: String) = prefs.edit().remove(key).apply()

    /** Every key in this save (`dictionaryRepresentation().keys`). */
    val keys: Set<String> get() = prefs.all.keys

    /** Wipes this whole file (`removePersistentDomain`). */
    fun clear() = prefs.edit().clear().apply()

    companion object {
        /** `UserDefaults.standard`: the device-wide file (and player one's save). */
        val standard: LudusDefaults by lazy { LudusDefaults("ludus_standard") }
    }
}

/** Shared keys: one economy across every game. */
object LudusStore {
    const val denariiKey = "ludus_denarii"   // global soft-currency bank
    fun bestKey(game: String) = "ludus_best_$game"

    /** The current player's save (see Profiles.kt). Swapped when the player changes. */
    var defaults: LudusDefaults = LudusDefaults.standard

    val denarii: Int get() = defaults.integer(denariiKey)

    /** Pays a finished run's coins (GameKit `finish`). Also counts the run — the Album's market
     *  stall restocks after every game. */
    fun award(n: Int) {
        defaults.set(denariiKey, denarii + n)
        // A run with no right answer (start and quit) is not a game.
        if (n > 0) defaults.set(AlbumRuns.runsKey, AlbumRuns.runs + 1)
    }

    fun recordBest(game: String, score: Int): Boolean {
        val key = bestKey(game)
        if (score > defaults.integer(key)) {
            defaults.set(key, score); return true
        }
        return false
    }

    fun best(game: String): Int = defaults.integer(bestKey(game))
}

/** The Album's run counter and economy version (iOS `Album.runsKey` / `Album.versionKey`): kept in
 *  core because GameKit and Profiles write them. The Album port reads these, never redefines them. */
object AlbumRuns {
    const val runsKey = "ludus_runs"
    const val versionKey = "ludus_economy_version"
    const val economyVersion = 2
    val runs: Int get() = LudusStore.defaults.integer(runsKey)
}

/** Device-wide settings (never per player). */
object LudusSettings {
    const val soundKey = "ludus_sound_on"
    var sound: Boolean
        get() = LudusDefaults.standard.boolOrNull(soundKey) ?: true
        set(v) = LudusDefaults.standard.set(soundKey, v)
}

// MARK: Haptics (UIImpactFeedbackGenerator / UINotificationFeedbackGenerator)

object Haptics {
    private val vibrator: Vibrator? by lazy {
        val ctx = Ludus.context
        if (Build.VERSION.SDK_INT >= 31) {
            (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun buzz(ms: Long, amp: Int) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            v.vibrate(VibrationEffect.createOneShot(ms, amp.coerceIn(1, 255)))
        } catch (_: Throwable) {
        }
    }

    private fun predefined(id: Int, fallbackMs: Long, amp: Int) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= 29) v.vibrate(VibrationEffect.createPredefined(id)) else buzz(fallbackMs, amp)
        } catch (_: Throwable) {
        }
    }

    fun prime() {}
    fun tap(intensity: Double = 0.7) = buzz(18, (255 * intensity.coerceIn(0.1, 1.0)).toInt())
    fun light() = predefined(if (Build.VERSION.SDK_INT >= 29) VibrationEffect.EFFECT_TICK else 0, 10, 80)
    fun success() = predefined(if (Build.VERSION.SDK_INT >= 29) VibrationEffect.EFFECT_DOUBLE_CLICK else 0, 30, 160)
    fun error() = predefined(if (Build.VERSION.SDK_INT >= 29) VibrationEffect.EFFECT_HEAVY_CLICK else 0, 45, 220)
}
