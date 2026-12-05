package com.timpson.sounditout.core

// Port of the data half of World.swift (the live look, Skin2, is ui/theme/World.kt).
//
// Themes escalate. The one a parent meets first is deliberately the plainest --
// an off-white classroom that looks like a tool rather than a toy -- and the
// playful ones are earned. Two things fall out of that: the store screenshots
// are the calm version, and unlocking is a real change rather than a palette
// swap nobody asked for.
//
// The card is themed too, not just the ground. We never see the back of a card, so
// the surface available is the paper itself, the band the word sits in, and the
// edge — which turns out to be plenty: a sand-coloured card on a warm ground reads
// as "beach" without a single decorative shell.
data class World(
    val id: String,
    val name: String,
    val face: String,
    /** App ground, top to bottom. */
    val sky: List<Long>,
    /** The card's paper. Tinted towards the world rather than left white: a sheet
     *  of white paper in five different rooms is the same sheet of paper, and the
     *  theme stops at the edges. Everything that must be judged on its own colour
     *  — the colour swatches above all — draws its own white and is unaffected. */
    val card: Long,
    /** The strip the word sits in. */
    val band: Long,
    val accent: Long,
    /** Text drawn ON the ground rather than on a card. Without this every theme
     *  had to stay pale enough for dark ink, which is why "space" came out pink. */
    val onSky: Long,
    /** A soft light at the horizon, for the themes that want atmosphere. The plain
     *  one has none, which is most of what makes it plain. */
    val glow: Long?,
) {
    companion object {
        const val FREE = "classroom"

        val all: List<World> = listOf(
            // Free, and on purpose the quietest thing here.
            World("classroom", "Classroom", "📋",
                sky = listOf(0xF3F1EC, 0xE9E6DF), card = 0xFFFEFB, band = 0xF7F5F0,
                accent = 0x5E6B73, onSky = 0x1B2A33, glow = null),
            // Each one further from the plain default than the last, so unlocking is
            // visibly a step rather than a shuffle.
            // A real sky over a real field: blue up top so the clouds read, greening
            // toward the hills at the bottom. Pale green everywhere was what made it flat.
            World("meadow", "Meadow", "🌱",
                sky = listOf(0xAEDCF0, 0xE9F5C6), card = 0xF7FCEC, band = 0xE4F2CD,
                accent = 0x4F9440, onSky = 0x1E2A18, glow = 0xEAF0A8),
            World("beach", "Beach", "🏖️",
                sky = listOf(0xFFF3D9, 0xF8D69B), card = 0xFFF7E6, band = 0xFCE4B8,
                accent = 0xDD7F1E, onSky = 0x33240F, glow = 0xFFC978),
            // A winter night rather than a white-out: on a pale sky the snow was
            // invisible, so the sky drops to a deep twilight blue and the snow, moon and
            // aurora light up against it. A dark theme all through — the cards go dark too
            // (see Skin2.cardInk), so white paper never glares against the night.
            World("snow", "Snow", "❄️",
                sky = listOf(0x16233B, 0x35597F), card = 0x213A57, band = 0x18293F,
                accent = 0x76C0F5, onSky = 0xEAF3FF, glow = 0x2C4A72),
            // Actually dark — a night sky is the whole idea, and now the cards are dark
            // with it (see Skin2.cardInk) so nothing glares white against space.
            World("space", "Space", "🚀",
                sky = listOf(0x0B1030, 0x241A4A), card = 0x241E52, band = 0x191340,
                accent = 0xB49BFF, onSky = 0xEDE9FF, glow = 0x3A2C6E),
            // Under the sea: a deep-water gradient going darker with depth. A dark theme
            // all through. Earned by writing every letter.
            World("reef", "Reef", "🐠",
                sky = listOf(0x0E5A78, 0x041B2E), card = 0x0C3B52, band = 0x08293A,
                accent = 0x5AD6E0, onSky = 0xEAFBFF, glow = 0x1C6E86),
        )

        fun find(id: String): World = all.firstOrNull { it.id == id } ?: all[0]
    }
}
