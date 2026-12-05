package com.timpson.sounditout.core

import android.content.Context
import android.os.Handler
import android.os.Looper

/**
 * The Android stand-in for UserDefaults: string values by key. The app uses one
 * SharedPreferences file ("sound-it-out"); JVM tests use [MemoryStore]. Keys are
 * the same strings the iOS app uses ("sound-it-out.progress.<uuid>", …) and the
 * values are the same JSON snapshots.
 */
interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String?)
}

class PrefsStore(context: Context) : KeyValueStore {
    private val prefs = context.getSharedPreferences("sound-it-out", Context.MODE_PRIVATE)
    override fun getString(key: String): String? = prefs.getString(key, null)
    override fun putString(key: String, value: String?) {
        prefs.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply()
    }
}

class MemoryStore : KeyValueStore {
    val map = mutableMapOf<String, String>()
    override fun getString(key: String): String? = map[key]
    override fun putString(key: String, value: String?) {
        if (value == null) map.remove(key) else map[key] = value
    }
}

/** DispatchQueue.main.async / asyncAfter. Callbacks always land on the main thread. */
object Main {
    private val handler by lazy { Handler(Looper.getMainLooper()) }

    /** Tests set this so delayed work runs inline (there is no main looper on the JVM). */
    @Volatile var immediate: Boolean = false

    fun async(block: () -> Unit) {
        if (immediate) block() else handler.post(block)
    }

    fun after(seconds: Double, block: () -> Unit) {
        if (immediate) block() else handler.postDelayed(block, (seconds * 1000).toLong())
    }
}
