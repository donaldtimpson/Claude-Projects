package com.timpson.sounditout.draw

import com.timpson.sounditout.core.Progress

// PARTIAL PORT of DrawLibrary.swift — names and ordering only.
//
// The core (LearningPath.session, the Draw routes, Home's Draw card) only needs each
// picture's NAME and the library order, so that is all that is here. The Draw-studio
// porter replaces this file with the full library: DrawPart, DrawSticker, DrawMotion,
// DrawParticles, DrawScene, the parts/paths of every picture, Crayon, strokes parsing.
// Keep `DrawPicture.name`, `DrawLibrary.all` (same order), `find`, `after`, `next`,
// `withArticle` — other code calls them.

/** TODO(draw port): add parts, stickers, motion, particles, scene, strokes… */
data class DrawPicture(
    val name: String,           // spoken, and shown as a word at the end
)

object Crayon {
    val colours: List<Long> = listOf(
        0xE5483B, 0xF28C28, 0xF6C945, 0x4CAF50, 0x3B8ED0,
        0x8E5BBE, 0xF28DB2, 0x8B5A2B, 0x2E2E2E,
    )
    const val ink: Long = 0x3B4A5A
}

object DrawLibrary {
    /** Same order as DrawLibrary.all on iOS. */
    val all: List<DrawPicture> = listOf(
        "rain", "fence", "ball", "sun", "balloon", "apple", "snowman", "flower", "tree", "fish",
        "cat", "snail", "ladybug", "frog", "kite", "house", "car", "boat", "ice cream", "umbrella",
        "rainbow", "pig", "bus", "crab", "owl", "robot", "dinosaur", "butterfly", "rocket", "moon", "star",
    ).map { DrawPicture(it) }

    fun find(name: String): DrawPicture? = all.firstOrNull { it.name == name }

    fun withArticle(name: String): String {
        if (name == "rain") return "the rain"
        return (if ((name.firstOrNull() ?: 'x') in "aeiou") "an " else "a ") + name
    }

    fun after(p: DrawPicture): DrawPicture? {
        val i = all.indexOfFirst { it.name == p.name }
        return if (i >= 0 && i + 1 < all.size) all[i + 1] else null
    }

    /** The next picture this child hasn't drawn, in order — for Play sessions. */
    fun next(p: Progress): DrawPicture = all.firstOrNull { it.name !in p.drawings } ?: all.random()
}
