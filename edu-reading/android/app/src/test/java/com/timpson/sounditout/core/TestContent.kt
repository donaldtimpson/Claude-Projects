package com.timpson.sounditout.core

import java.io.File

/** Loads the real reading.json straight from the iOS tree (path set by Gradle). */
object TestContent {
    fun install(): ReadingContent {
        val dir = System.getProperty("sio.iosResources") ?: "../../ios/Resources"
        val c = ReadingContent.parse(File(dir, "Content/reading.json").readText())
        ReadingContent.install(c)
        Main.immediate = true
        return c
    }

    /** Every clip on iOS, by name, without needing the (gitignored) files. */
    val allClips: Set<String> = listOf(
        "a", "ar", "aw", "ay", "b", "ch", "d", "dh", "e", "ee", "er", "f", "g", "h", "i", "igh", "j", "k",
        "ks", "kw", "l", "m", "n", "ng", "o", "oa", "oi", "oo", "oo_short", "or", "ow", "p", "r", "s", "sh",
        "t", "th", "u", "v", "w", "y", "yoo", "z",
    ).map { "ph_$it" }.toSet()
}
