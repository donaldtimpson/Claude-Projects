package com.timpsonlyceum.lyceum.net

import android.content.Context
import android.content.Intent
import com.timpsonlyceum.lyceum.BuildConfig

/**
 * Debug-build-only switches, set from the launch intent and kept until changed,
 * so later deep links (which carry no extras) still see them. The iOS debug build
 * reads the same from its launch environment (API_BASE_URL, LYCEUM_COMMENTS, LYCEUM_SEED).
 *
 *   adb shell am start -n com.timpsonlyceum.lyceum/.MainActivity \
 *       --es apiBase http://10.0.2.2:3000 --ez comments true --es seed 7
 *
 * `--es apiBase ""` goes back to production, `--es seed ""` back to random drills
 * (a seed makes every drill session play the same problems as iOS with the same seed;
 * see drills/DrillRandom). Release builds ignore all of it.
 */
object DebugOverrides {
    /** Lecture discussion on (off in every release build, as on iOS). */
    var commentsEnabled: Boolean = false
        private set

    /** `--es videoAt <seconds>`: the lecture player loops the two seconds from there at quarter speed (iOS LYCEUM_VIDEO_AT). */
    var videoAt: Double? = null
        private set

    /** `--ez still true`: the LIVE badge's dot holds solid instead of pulsing (iOS LYCEUM_STILL=1). */
    var still: Boolean = false
        private set

    fun apply(context: Context, intent: Intent?) {
        if (!BuildConfig.DEBUG) return
        val prefs = context.getSharedPreferences("debug_overrides", Context.MODE_PRIVATE)
        intent?.let {
            val e = prefs.edit()
            if (it.hasExtra("apiBase")) e.putString("apiBase", it.getStringExtra("apiBase").orEmpty())
            if (it.hasExtra("comments")) e.putBoolean("comments", it.getBooleanExtra("comments", false))
            if (it.hasExtra("seed")) e.putString("seed", it.getStringExtra("seed").orEmpty())
            if (it.hasExtra("still")) e.putBoolean("still", it.getBooleanExtra("still", false))
            if (it.hasExtra("videoAt")) e.putString("videoAt", it.getStringExtra("videoAt").orEmpty())
            e.apply()
        }
        AppConfig.override = prefs.getString("apiBase", null)?.takeIf { it.isNotBlank() }
        commentsEnabled = prefs.getBoolean("comments", false)
        still = prefs.getBoolean("still", false)
        videoAt = prefs.getString("videoAt", null)?.toDoubleOrNull()
        com.timpsonlyceum.lyceum.drills.DrillRandom.seed = prefs.getString("seed", null)?.toLongOrNull()
    }
}
