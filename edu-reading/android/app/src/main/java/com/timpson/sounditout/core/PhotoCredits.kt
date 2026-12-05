package com.timpson.sounditout.core

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

// Port of PhotoCredits.swift.
// 72 of the bundled photos are CC BY, which legally requires naming the
// photographer. This is read by the grown-ups' area so every one of them is
// credited by name, and the licence and source link travel with it.
@Serializable
data class PhotoCredit(
    val word: String, val asset: String, val title: String,
    val creator: String, val license: String, val source: String,
) {
    val licenseName: String
        get() = when (license.lowercase()) {
            "cc0" -> "CC0 (public domain)"
            "by" -> "CC BY"
            "by-sa" -> "CC BY-SA"
            else -> license.uppercase()
        }

    companion object {
        var all: List<PhotoCredit> = emptyList(); private set

        fun load(context: Context) {
            all = runCatching {
                val text = context.assets.open("photo-credits.json").bufferedReader().use { it.readText() }
                ReadingContent.json.decodeFromString(ListSerializer(serializer()), text)
            }.getOrDefault(emptyList())
        }
    }
}
