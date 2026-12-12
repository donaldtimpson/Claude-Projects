package com.timpsonlyceum.lyceum.drills

import android.content.Context
import android.content.SharedPreferences

/**
 * On-device drill state: Leitner boxes for Learn mode, aced lesson marks, Rapid
 * Fire high scores, and the recently-opened list.
 *
 * iOS keeps these in SwiftData and UserDefaults; the volumes here are small
 * (hundreds of integers) and every read happens during layout, so plain
 * preferences with an in-memory cache is the honest fit rather than a database.
 *
 * Everything is keyed by user id, which is not decoration: without it the next
 * account signed in on this device would inherit the previous student's mastery
 * and ✦ marks. [purgeAll] is wired into account deletion for the same reason.
 */
object DrillStore {
    private const val FILE = "lyceum_drills"
    private const val MASTERED_BOX = 5

    private lateinit var prefs: SharedPreferences

    /**
     * Bumped on every write the hub shows (✦, mastery, recents), so a composable
     * that reads it re-renders its rows — iOS's `acedRefresh` toggle, generalised.
     */
    val version = androidx.compose.runtime.mutableIntStateOf(0)
    private fun bump() { version.intValue++ }

    /**
     * Every read the screens show goes through here, so a composable that asks
     * "is this aced?" recomposes when it changes without having to remember to read
     * [version] itself. Always true (so it can lead an `&&`).
     */
    private fun observe(): Boolean { version.intValue; return true }

    fun init(context: Context) {
        prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    }

    private val boxCache = mutableMapOf<String, MutableMap<String, Int>>()

    // ---- Learn mode: a Leitner box 0…5 per item; 5 is mastered ----

    private fun scope(userId: String, slug: String) = "$userId:$slug"

    private fun boxes(userId: String, slug: String): MutableMap<String, Int> {
        val key = scope(userId, slug)
        boxCache[key]?.let { return it }
        val prefix = "box:$key:"
        val map = mutableMapOf<String, Int>()
        // One pass over the file rather than a lookup per item: mastery counts walk
        // the Gauntlet's 601 items while a row is being laid out.
        prefs.all.forEach { (k, v) ->
            if (k.startsWith(prefix) && v is Int) map[k.removePrefix(prefix)] = v
        }
        boxCache[key] = map
        return map
    }

    fun box(userId: String, slug: String, item: String): Int = boxes(userId, slug)[item] ?: 0

    /**
     * Grade one item and return its new box. Correct → +1 (cap 5); wrong → −2
     * (floor 0) — the iOS DrillMastery rule, so a lapse costs more than a hit earns.
     */
    fun grade(userId: String, slug: String, item: String, correct: Boolean): Int {
        val map = boxes(userId, slug)
        val cur = map[item] ?: 0
        val next = if (correct) minOf(cur + 1, MASTERED_BOX) else maxOf(cur - 2, 0)
        map[item] = next
        prefs.edit().putInt("box:${scope(userId, slug)}:$item", next).apply()
        bump()
        return next
    }

    fun masteredCount(userId: String, slug: String, items: List<String>): Int {
        observe()
        val map = boxes(userId, slug)
        return items.count { (map[it] ?: 0) >= MASTERED_BOX }
    }

    /**
     * How far along `items` are toward mastery, 0…1, with partial credit for every
     * box. Mastery takes five correct reps, so on a large pool "N mastered" only
     * ticks once per five right answers and reads as stuck — this moves on each.
     */
    fun progress(userId: String, slug: String, items: List<String>): Double {
        observe()
        if (items.isEmpty()) return 0.0
        val map = boxes(userId, slug)
        val sum = items.sumOf { minOf(map[it] ?: 0, MASTERED_BOX) }
        return sum.toDouble() / (items.size * MASTERED_BOX)
    }

    // ---- Lesson homework: the ✦ ----

    private var serverAced: MutableMap<String, Set<String>> = mutableMapOf()

    fun isAced(userId: String, slug: String): Boolean =
        observe() && prefs.getBoolean("aced:$userId:$slug", false) || serverAced[userId]?.contains(slug) == true

    fun markAced(userId: String, slug: String) {
        prefs.edit().putBoolean("aced:$userId:$slug", true).apply()
        bump()
    }

    /** Aced slugs the server derived from a flawless homework run elsewhere. */
    fun setServerAced(userId: String, slugs: List<String>) {
        serverAced[userId] = slugs.toSet()
        bump()
    }

    fun acedCount(userId: String, slugs: List<String>): Int = slugs.count { isAced(userId, it) }

    // ---- Rapid Fire high scores ----

    // Per device, as on iOS ("rapidbest_<slug>_L<level>_<seconds>"): the signed-in
    // bests are pulled down from /me on top of it (merge by max).
    @Suppress("UNUSED_PARAMETER")
    private fun bestKey(userId: String, slug: String, level: Int, seconds: Int) =
        "rapidbest:$slug:$level:$seconds"

    fun rapidBest(userId: String, slug: String, level: Int, seconds: Int): Int {
        observe()
        return prefs.getInt(bestKey(userId, slug, level, seconds), 0)
    }

    /** Merges by max, so a synced server score never lowers a local one. */
    fun setRapidBest(userId: String, slug: String, level: Int, seconds: Int, score: Int) {
        val key = bestKey(userId, slug, level, seconds)
        if (score > prefs.getInt(key, 0)) {
            prefs.edit().putInt(key, score).apply()
            bump()
        }
    }

    // ---- Last-used setup (one preference shared by every drill, as on iOS) ----

    var lastMode: String
        get() = prefs.getString("drill_last_mode", "practice") ?: "practice"
        set(v) { prefs.edit().putString("drill_last_mode", v).apply() }

    var lastRapidSeconds: Int
        get() = prefs.getInt("drill_last_rapidSeconds", 60)
        set(v) { prefs.edit().putInt("drill_last_rapidSeconds", v).apply() }

    /** 10, 20, or 0 = All. */
    var lastPracticeLen: Int
        get() = prefs.getInt("drill_last_practiceLen", 10)
        set(v) { prefs.edit().putInt("drill_last_practiceLen", v).apply() }

    // ---- Continue strip ----

    fun recents(): List<String> =
        prefs.getString("recents", "").orEmpty().split(",").filter { it.isNotBlank() }

    fun noteOpened(slug: String) {
        val next = (listOf(slug) + recents().filter { it != slug }).take(5)
        prefs.edit().putString("recents", next.joinToString(",")).apply()
        bump()
    }

    // ---- Account deletion ----

    fun purgeAll() {
        boxCache.clear()
        serverAced.clear()
        prefs.edit().clear().apply()
    }
}
