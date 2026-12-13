package com.timpson.sounditout.draw

import com.timpson.sounditout.core.Dice
import com.timpson.sounditout.core.dealt
import com.timpson.sounditout.core.dealtElement

import com.timpson.sounditout.core.Progress
import com.timpson.sounditout.core.Pt

// Port of DrawLibrary.swift (plus withArticle / after / next from DrawStudio.swift).
//
// The Draw studio's pictures. A picture is built in PARTS, in the order a child
// would draw it: the snowman's body, then his head, his eyes, his buttons, his
// arms. Each part is traced (or tapped, for a dot) and the child's own line stays
// as the drawing — nothing is ever pasted over it. Closed parts can then be
// coloured in, stickers added, and the finished picture comes alive.
//
// Paths use the stroke language in Strokes.kt, on a 0–1 square, y DOWN. The
// order of pictures follows pre-writing development: lines down and across first,
// then circles, then circles with lines, then corners and diagonals.
//
// A part can also be GIVEN — drawn already, in pale ink — so the earliest pictures
// can be rich (a cloud to rain from) while the child only does the easy strokes.

/** A rectangle in unit space (CGRect). `contains` is half-open, as CGRect's is. */
data class URect(val x: Float, val y: Float, val width: Float, val height: Float) {
    val minX get() = x
    val minY get() = y
    val maxX get() = x + width
    val maxY get() = y + height
    val midX get() = x + width / 2
    val midY get() = y + height / 2
    fun insetBy(dx: Float, dy: Float) = URect(x + dx, y + dy, width - 2 * dx, height - 2 * dy)
    fun contains(p: Pt) = p.x >= minX && p.x < maxX && p.y >= minY && p.y < maxY
}

data class DrawPart(
    val kind: Kind,
    val path: String,
    /** A closed shape: it can be coloured in by tapping inside it. */
    val closed: Boolean = false,
    /** What the finished picture uses for this part in the "goal" thumbnail. */
    val fill: Long? = null,
    /** The line colour of this part in the goal thumbnail (and its default ink). */
    val ink: Long? = null,
    /** The part moves when the picture comes alive (arms wave, wings flap). */
    val wiggle: Wiggle? = null,
    /** A FREE part: drawn any way the child likes inside this area (the cat's tail,
     *  grass). `path` is then only the sample shown in the finished example. */
    val area: URect? = null,
    /** What to say when this part comes up (free parts ask for it in words). */
    val say: String? = null,
    /** Choose-your-own: alternative shapes for this part (the first is `path`).
     *  The child picks one before drawing it — pointy ears or round ones. */
    val options: List<String>? = null,
) {
    enum class Kind { TRACE, DOT, GIVEN, FREE }

    data class Wiggle(val anchor: Pt, val degrees: Double, val speed: Double = 2.2)

    companion object {
        fun trace(p: String, closed: Boolean = false, fill: Long? = null, ink: Long? = null, wiggle: Wiggle? = null) =
            DrawPart(Kind.TRACE, p, closed, fill, ink, wiggle)

        /** A part the child chooses before drawing: `options[0]` is the default. */
        fun choose(options: List<String>, closed: Boolean = false, fill: Long? = null, ink: Long? = null,
                   wiggle: Wiggle? = null, say: String) =
            DrawPart(Kind.TRACE, options[0], closed, fill, ink, wiggle, say = say, options = options)

        fun free(area: URect, sample: String, ink: Long? = null, say: String) =
            DrawPart(Kind.FREE, sample, ink = ink, area = area, say = say)

        fun dot(x: Double, y: Double, ink: Long? = null) = DrawPart(Kind.DOT, "D $x $y", ink = ink)

        fun given(p: String, closed: Boolean = false, fill: Long? = null) = DrawPart(Kind.GIVEN, p, closed, fill)

        /** A given (pre-drawn) line with a colour, for ground lines and the like. */
        fun givenInk(p: String, ink: Long) = DrawPart(Kind.GIVEN, p, false, null, ink)
    }
}

/** A sticker the picture offers, and (optionally) where it belongs — the hat goes
 *  on the snowman's head, not wherever the finger lets go. */
data class DrawSticker(val emoji: String, val at: Pt? = null, val size: Float = 0.16f)

/** How the finished picture moves. */
enum class DrawMotion { BOB, BOUNCE, FLOAT, SWAY, DRIVE, SWIM, ROCK, PULSE, CRAWL, LAUNCH, STILL }

sealed class DrawParticles {
    data object None : DrawParticles()
    data object Rain : DrawParticles()
    data object Snow : DrawParticles()
    data object Bubbles : DrawParticles()
    data object Sparkles : DrawParticles()
    data object Hearts : DrawParticles()
    data object Leaves : DrawParticles()
    data class Smoke(val from: Pt) : DrawParticles()
    data object Stars : DrawParticles()
}

/** Where a finished picture lives: a sky and a ground behind the child's drawing. */
enum class DrawScene(
    /** Top and bottom of the sky, then the ground colour and how much of the square it takes. */
    val top: Long, val bottom: Long, val ground: Long?, val groundHeight: Float,
) {
    MEADOW(0xBFE3F7, 0xE8F5FC, 0x9CCB72, 0.16f),
    SKY(0xA9D8F5, 0xEAF6FD, null, 0f),
    SNOW(0xC9DDF0, 0xEEF4FA, 0xFFFFFF, 0.2f),
    SEA(0xBFE3F7, 0xE8F5FC, 0x5DA9DC, 0.2f),
    WATER(0x8FCBEB, 0x4E9FD0, null, 0f),
    NIGHT(0x8394D0, 0xBCC6EC, null, 0f),
    ROAD(0xBFE3F7, 0xE8F5FC, 0x9AA3AB, 0.16f),
    RAINY(0xB7C4CF, 0xE3E9EE, 0x9CCB72, 0.12f),
    POND(0xBFE3F7, 0xE8F5FC, 0x6FB3C9, 0.24f),
    BEACH(0xA9D8F5, 0xEAF6FD, 0xF2D9A0, 0.18f),
}

class DrawPicture(
    val name: String,           // spoken, and shown as a word at the end
    val parts: List<DrawPart> = emptyList(),
    val stickers: List<DrawSticker> = emptyList(),
    val motion: DrawMotion = DrawMotion.BOB,
    val particles: DrawParticles = DrawParticles.Sparkles,
) {
    val id: String get() = name

    /** The scene it comes alive in. */
    val scene: DrawScene
        get() = when (name) {
            "rain", "umbrella" -> DrawScene.RAINY
            "snowman" -> DrawScene.SNOW
            "boat" -> DrawScene.SEA
            "fish" -> DrawScene.WATER
            "frog" -> DrawScene.POND
            "car", "bus" -> DrawScene.ROAD
            "rocket", "moon", "star", "owl" -> DrawScene.NIGHT
            "ice cream", "crab" -> DrawScene.BEACH
            "ball", "balloon", "kite", "sun", "rainbow", "apple", "robot" -> DrawScene.SKY
            else -> DrawScene.MEADOW
        }

    /** Parsed strokes for each part — parsed once per picture, not on every frame and touch. */
    val strokes: List<List<Strokes.Stroke>> get() = strokes(emptyMap())

    /** The strokes with this drawing's choose-your-own picks applied. */
    fun strokes(choices: Map<Int, Int>): List<List<Strokes.Stroke>> {
        val key = name + choices.entries.sortedBy { it.key }.joinToString("") { "|${it.key}:${it.value}" }
        synchronized(cache) { cache[key]?.let { return it } }
        val v = parts.indices.map { i ->
            val k = choices[i]
            val opts = parts[i].options
            if (k != null && opts != null && k < opts.size) Strokes.parse(opts[k]) else Strokes.parse(parts[i].path)
        }
        synchronized(cache) { cache[key] = v }
        return v
    }

    val traceable: List<Int> get() = parts.indices.filter { parts[it].kind != DrawPart.Kind.GIVEN }

    // Hashable on the name, as on iOS.
    override fun equals(other: Any?) = other is DrawPicture && other.name == name
    override fun hashCode() = name.hashCode()
    override fun toString() = "DrawPicture($name)"

    private companion object { val cache = HashMap<String, List<List<Strokes.Stroke>>>() }
}

object Crayon {
    val colours: List<Long> = listOf(
        0xE5483B, 0xF28C28, 0xF6C945, 0x4CAF50, 0x3B8ED0,
        0x8E5BBE, 0xF28DB2, 0x8B5A2B, 0x2E2E2E,
    )
    const val ink: Long = 0x3B4A5A
}

object DrawLibrary {
    private const val red = 0xE5483BL; private const val orange = 0xF28C28L; private const val yellow = 0xF6C945L
    private const val green = 0x4CAF50L; private const val blue = 0x3B8ED0L; private const val purple = 0x8E5BBEL
    private const val pink = 0xF28DB2L; private const val brown = 0x8B5A2BL; private const val black = 0x2E2E2EL
    private const val grey = 0xB8C2CCL; private const val white = 0xFFFFFFL; private const val sky = 0x9FD3F0L

    private fun trace(p: String, closed: Boolean = false, fill: Long? = null, ink: Long? = null, wiggle: DrawPart.Wiggle? = null) =
        DrawPart.trace(p, closed, fill, ink, wiggle)
    private fun choose(o: List<String>, closed: Boolean = false, fill: Long? = null, ink: Long? = null,
                       wiggle: DrawPart.Wiggle? = null, say: String) = DrawPart.choose(o, closed, fill, ink, wiggle, say)
    private fun dot(x: Double, y: Double, ink: Long? = null) = DrawPart.dot(x, y, ink)
    private fun wig(x: Double, y: Double, deg: Double, speed: Double = 2.2) =
        DrawPart.Wiggle(Pt(x.toFloat(), y.toFloat()), deg, speed)
    private fun s(e: String) = DrawSticker(e)
    private fun s(e: String, x: Double, y: Double, size: Double) = DrawSticker(e, Pt(x.toFloat(), y.toFloat()), size.toFloat())
    private fun r(x: Double, y: Double, w: Double, h: Double) = URect(x.toFloat(), y.toFloat(), w.toFloat(), h.toFloat())

    fun find(name: String): DrawPicture? = all.firstOrNull { it.name == name }

    val all: List<DrawPicture> = listOf(
        // ── Lines down ─────────────────────────────────────────────
        DrawPicture("rain", listOf(
            DrawPart.given("A .3 .3 .13 160 290 A .5 .22 .16 215 325 A .7 .3 .13 250 380 L .8 .42 L .2 .42",
                closed = true, fill = grey),
            trace("M .28 .5 L .28 .66", ink = blue),
            trace("M .44 .5 L .44 .72", ink = blue),
            trace("M .6 .5 L .6 .66", ink = blue),
            trace("M .76 .5 L .76 .72", ink = blue),
        ), listOf(s("☂️"), s("🐸"), s("🌈")), DrawMotion.BOB, DrawParticles.Rain),

        DrawPicture("fence", listOf(
            DrawPart.givenInk("M .04 .86 L .96 .86", green),
            trace("M .16 .3 L .16 .86", ink = brown),
            trace("M .39 .3 L .39 .86", ink = brown),
            trace("M .62 .3 L .62 .86", ink = brown),
            trace("M .85 .3 L .85 .86", ink = brown),
            trace("M .1 .46 L .91 .46", ink = brown),
            trace("M .1 .68 L .91 .68", ink = brown),
        ), listOf(s("🌻"), s("🐦"), s("🐌")), DrawMotion.STILL, DrawParticles.Leaves),

        // ── Circles ────────────────────────────────────────────────
        DrawPicture("ball", listOf(
            trace("A .5 .52 .32 -90 -450", closed = true, fill = red),
            trace("A .12 .52 .3 -50 50"),
        ), listOf(s("🐶"), s("⭐️")), DrawMotion.BOUNCE, DrawParticles.Sparkles),

        DrawPicture("sun", listOf(
            trace("A .5 .5 .2 -90 -450", closed = true, fill = yellow),
            trace("M .5 .2 L .5 .05", ink = orange),
            trace("M .5 .8 L .5 .95", ink = orange),
            trace("M .2 .5 L .05 .5", ink = orange),
            trace("M .8 .5 L .95 .5", ink = orange),
            dot(0.43, 0.46), dot(0.57, 0.46),
            choose(listOf("A .5 .53 .08 20 160", "A .5 .57 .035 -90 -450"), say = "A smile, or an oh?"),
        ), listOf(s("🕶️", 0.5, 0.47, 0.2), s("☁️")), DrawMotion.PULSE, DrawParticles.Sparkles),

        DrawPicture("balloon", listOf(
            trace("E .5 .36 .24 .29 -90 -450", closed = true, fill = red),
            trace("M .5 .65 L .45 .74 L .55 .84 L .5 .95"),
        ), listOf(s("🎀", 0.5, 0.66, 0.1), s("🐻")), DrawMotion.FLOAT, DrawParticles.Hearts),

        DrawPicture("apple", listOf(
            trace("A .5 .58 .3 -90 -450", closed = true, fill = red),
            trace("M .5 .28 L .52 .12", ink = brown),
            trace("E .65 .19 .1 .05 180 -180", closed = true, fill = green),
        ), listOf(s("🐛", 0.62, 0.62, 0.13)), DrawMotion.ROCK, DrawParticles.Sparkles),

        DrawPicture("snowman", listOf(
            trace("A .5 .68 .24 90 -270", closed = true, fill = white),
            trace("A .5 .3 .15 -90 -450", closed = true, fill = white),
            dot(0.45, 0.27), dot(0.55, 0.27),
            dot(0.5, 0.6), dot(0.5, 0.7), dot(0.5, 0.8),
            choose(listOf("M .29 .58 L .1 .44", "M .29 .56 L .16 .3", "M .29 .6 L .08 .7"), ink = brown,
                wiggle = wig(0.29, 0.58, 16.0, 3.0), say = "Which way does his arm go?"),
            choose(listOf("M .71 .58 L .9 .44", "M .71 .56 L .84 .3", "M .71 .6 L .92 .7"), ink = brown,
                wiggle = wig(0.71, 0.58, -16.0, 3.0), say = "And his other arm?"),
        ), listOf(s("🎩", 0.5, 0.12, 0.2), s("🧣", 0.5, 0.47, 0.15), s("🥕", 0.53, 0.345, 0.085)),
            DrawMotion.STILL, DrawParticles.Snow),

        DrawPicture("flower", listOf(
            trace("A .5 .14 .1 -90 -450", closed = true, fill = pink),
            trace("A .32 .32 .1 180 -180", closed = true, fill = pink),
            trace("A .68 .32 .1 0 -360", closed = true, fill = pink),
            trace("A .5 .32 .08 -90 -450", closed = true, fill = yellow),
            trace("M .5 .39 L .5 .95", ink = green),
            trace("E .62 .78 .11 .05 180 -180", closed = true, fill = green),
        ), listOf(s("🐝"), s("🦋")), DrawMotion.SWAY, DrawParticles.Sparkles),

        // ── Circles with lines, more parts ─────────────────────────
        DrawPicture("tree", listOf(
            trace("A .5 .33 .26 -90 -450", closed = true, fill = green),
            trace("M .44 .57 L .44 .95 L .56 .95 L .56 .57", closed = true, fill = brown),
            dot(0.38, 0.3), dot(0.6, 0.24), dot(0.55, 0.43),
            DrawPart.free(r(0.04, 0.86, 0.92, 0.12), sample = "W .08 .93 .92 .025 7",
                ink = 0x4CAF50, say = "Now draw some grass!"),
        ), listOf(s("🐿️"), s("🦉"), s("🍎")), DrawMotion.SWAY, DrawParticles.Leaves),

        DrawPicture("fish", listOf(
            trace("E .44 .5 .3 .2 -90 -450", closed = true, fill = orange),
            trace("M .73 .5 L .94 .32 L .94 .68 L .73 .5", closed = true, fill = orange),
            dot(0.27, 0.45),
            trace("A .36 .52 .06 -40 40"),
        ), listOf(s("🫧"), s("🐚")), DrawMotion.SWIM, DrawParticles.Bubbles),

        DrawPicture("cat", listOf(
            trace("A .5 .58 .3 -90 -450", closed = true, fill = orange),
            choose(listOf("M .26 .42 L .25 .12 L .45 .3", "M .24 .42 A .3 .3 .13 160 380"),
                closed = true, fill = orange, say = "Pointy ears, or round ears?"),
            choose(listOf("M .55 .3 L .75 .12 L .74 .42", "M .56 .32 A .7 .3 .13 160 380"),
                closed = true, fill = orange, say = "And the other one!"),
            dot(0.4, 0.54), dot(0.6, 0.54),
            dot(0.5, 0.64),
            trace("M .36 .66 L .1 .62", wiggle = wig(0.36, 0.66, 8.0)),
            trace("M .64 .66 L .9 .62", wiggle = wig(0.64, 0.66, -8.0)),
            DrawPart.free(r(0.74, 0.62, 0.24, 0.34), sample = "M .76 .86 A .84 .74 .12 120 -60",
                ink = 0xF28C28, say = "Now give the cat a tail — any way you like!"),
        ), listOf(s("🎀", 0.7, 0.33, 0.12), s("🐟")), DrawMotion.ROCK, DrawParticles.Hearts),

        DrawPicture("snail", listOf(
            trace("E .48 .76 .4 .07 -90 -450", closed = true, fill = 0xC9B27A),
            trace("A .57 .48 .25 -90 -450", closed = true, fill = orange),
            trace("S .57 .48 .16 1.25", ink = brown),
            trace("M .14 .72 L .1 .55", ink = 0x8A7A4A),
            dot(0.1, 0.52),
            DrawPart.free(r(0.06, 0.84, 0.88, 0.13), sample = "W .3 .9 .95 .015 3",
                ink = 0x8FC1E3, say = "Snails leave a shiny trail. Draw one!"),
        ), listOf(s("🍄"), s("🌿")), DrawMotion.CRAWL, DrawParticles.Leaves),

        DrawPicture("ladybug", listOf(
            trace("A .5 .56 .3 -90 -450", closed = true, fill = red),
            trace("A .5 .24 .12 180 360 L .38 .24", closed = true, fill = black),
            trace("M .5 .26 L .5 .86", ink = black),
            dot(0.37, 0.45), dot(0.63, 0.45), dot(0.38, 0.68), dot(0.62, 0.68),
        ), listOf(s("🍃"), s("🌼")), DrawMotion.CRAWL, DrawParticles.Sparkles),

        DrawPicture("frog", listOf(
            trace("E .5 .62 .32 .24 -90 -450", closed = true, fill = green),
            trace("A .34 .38 .1 -90 -450", closed = true, fill = white),
            trace("A .66 .38 .1 -90 -450", closed = true, fill = white),
            dot(0.34, 0.39), dot(0.66, 0.39),
            choose(listOf("A .5 .6 .15 20 160", "A .5 .66 .05 -90 -450", "M .38 .64 L .62 .64"),
                say = "Happy, surprised, or sleepy?"),
        ), listOf(s("👑", 0.5, 0.22, 0.13), s("🪷"), s("🪰")), DrawMotion.BOUNCE, DrawParticles.Sparkles),

        // ── Corners and diagonals ──────────────────────────────────
        DrawPicture("kite", listOf(
            trace("M .5 .05 L .78 .38 L .5 .72 L .22 .38 L .5 .05", closed = true, fill = purple),
            trace("M .5 .05 L .5 .72", ink = brown),
            trace("M .22 .38 L .78 .38", ink = brown),
            trace("M .5 .72 L .42 .8 L .56 .87 L .46 .95", ink = red),
        ), listOf(s("🎀"), s("☁️"), s("🐦")), DrawMotion.FLOAT, DrawParticles.Leaves),

        DrawPicture("house", listOf(
            trace("M .2 .45 L .2 .92 L .8 .92 L .8 .45 L .2 .45", closed = true, fill = yellow),
            trace("M .12 .47 L .5 .12 L .88 .47", closed = true, fill = red),
            trace("M .42 .92 L .42 .68 L .58 .68 L .58 .92", closed = true, fill = brown),
            trace("M .66 .27 L .66 .14 L .76 .14 L .76 .36", ink = red),
            DrawPart.given("M .25 .54 L .38 .54 L .38 .67 L .25 .67 L .25 .54", closed = true, fill = sky),
            DrawPart.given("M .62 .54 L .75 .54 L .75 .67 L .62 .67 L .62 .54", closed = true, fill = sky),
        ), listOf(s("🐈", 0.3, 0.86, 0.12), s("🌷"), s("☀️")), DrawMotion.STILL,
            DrawParticles.Smoke(Pt(0.71f, 0.12f))),

        DrawPicture("car", listOf(
            trace("M .08 .68 L .08 .48 L .28 .48 L .38 .28 L .66 .28 L .76 .48 L .92 .48 L .92 .68 L .08 .68",
                closed = true, fill = blue),
            trace("M .41 .33 L .63 .33 L .7 .46 L .34 .46 L .41 .33", closed = true, fill = sky),
            trace("A .28 .72 .1 90 -270", closed = true, fill = black),
            trace("A .72 .72 .1 90 -270", closed = true, fill = black),
        ), listOf(s("🐶", 0.5, 0.38, 0.12), s("💨")), DrawMotion.DRIVE, DrawParticles.None),

        DrawPicture("boat", listOf(
            trace("M .1 .62 L .9 .62 L .76 .82 L .24 .82 L .1 .62", closed = true, fill = red),
            trace("M .5 .62 L .5 .1", ink = brown),
            trace("M .52 .14 L .82 .55 L .52 .55", closed = true, fill = white),
            trace("W .05 .9 .95 .03 3", ink = blue),
        ), listOf(s("🐳"), s("🚩", 0.53, 0.07, 0.1)), DrawMotion.ROCK, DrawParticles.None),

        DrawPicture("ice cream", listOf(
            trace("A .5 .38 .22 -180 0 L .28 .38", closed = true, fill = pink),
            trace("M .3 .42 L .5 .94 L .7 .42", closed = true, fill = 0xE0B070),
            dot(0.5, 0.12),
        ), listOf(s("🍒", 0.5, 0.12, 0.12), s("🍫")), DrawMotion.ROCK, DrawParticles.Sparkles),

        DrawPicture("umbrella", listOf(
            trace("A .5 .48 .38 180 360 L .12 .48", closed = true, fill = purple),
            trace("M .5 .48 L .5 .82 A .42 .82 .08 0 180", ink = black),
        ), listOf(s("🦆"), s("💧")), DrawMotion.SWAY, DrawParticles.Rain),

        DrawPicture("rainbow", listOf(
            trace("A .5 .78 .42 180 360", ink = red),
            trace("A .5 .78 .3 180 360", ink = yellow),
            trace("A .5 .78 .18 180 360", ink = blue),
            DrawPart.given("A .14 .8 .09 180 330 A .3 .8 .09 210 360 L .05 .8", closed = true, fill = white),
            DrawPart.given("A .7 .8 .09 180 330 A .86 .8 .09 210 360 L .61 .8", closed = true, fill = white),
        ), listOf(s("🦄"), s("☀️")), DrawMotion.STILL, DrawParticles.Sparkles),

        DrawPicture("pig", listOf(
            trace("A .5 .55 .3 -90 -450", closed = true, fill = pink),
            trace("M .28 .35 L .24 .1 L .44 .27", closed = true, fill = pink),
            trace("M .56 .27 L .76 .1 L .72 .35", closed = true, fill = pink),
            dot(0.39, 0.45), dot(0.61, 0.45),
            trace("E .5 .64 .13 .09 -90 -450", closed = true, fill = 0xF7B5CC),
            dot(0.45, 0.64), dot(0.55, 0.64),
            DrawPart.free(r(0.06, 0.86, 0.88, 0.12), sample = "W .08 .93 .92 .02 4",
                ink = brown, say = "Now give the pig some mud!"),
        ), listOf(s("🎀", 0.7, 0.3, 0.1), s("🌼")), DrawMotion.BOUNCE, DrawParticles.Hearts),

        DrawPicture("bus", listOf(
            trace("M .06 .74 L .06 .26 L .94 .26 L .94 .74 L .06 .74", closed = true, fill = yellow),
            trace("M .12 .33 L .4 .33 L .4 .5 L .12 .5 L .12 .33", closed = true, fill = sky),
            trace("M .46 .33 L .72 .33 L .72 .5 L .46 .5 L .46 .33", closed = true, fill = sky),
            trace("M .78 .74 L .78 .33 L .89 .33 L .89 .74", closed = true, fill = sky),
            trace("A .26 .78 .09 90 -270", closed = true, fill = black),
            trace("A .72 .78 .09 90 -270", closed = true, fill = black),
        ), listOf(s("🐶", 0.26, 0.42, 0.11), s("🐱", 0.59, 0.42, 0.11)), DrawMotion.DRIVE,
            DrawParticles.Smoke(Pt(0.03f, 0.7f))),

        DrawPicture("crab", listOf(
            trace("E .5 .6 .26 .16 -90 -450", closed = true, fill = red),
            trace("M .42 .45 L .4 .29"), trace("M .58 .45 L .6 .29"),
            dot(0.4, 0.26), dot(0.6, 0.26),
            trace("M .27 .53 L .2 .46"), trace("M .73 .53 L .8 .46"),
            trace("A .16 .38 .09 -80 -370", closed = true, fill = red),
            trace("A .84 .38 .09 -100 190", closed = true, fill = red),
            DrawPart.free(r(0.06, 0.7, 0.88, 0.24),
                sample = "M .16 .86 L .3 .72 L .36 .9 L .5 .78 L .64 .9 L .7 .72 L .84 .86",
                say = "Give the crab lots of legs!"),
        ), listOf(s("🐚"), s("⭐️")), DrawMotion.CRAWL, DrawParticles.Bubbles),

        DrawPicture("owl", listOf(
            trace("E .5 .56 .28 .34 -90 -450", closed = true, fill = brown),
            trace("M .3 .33 L .26 .14 L .42 .24", closed = true, fill = brown),
            trace("M .58 .24 L .74 .14 L .7 .33", closed = true, fill = brown),
            trace("A .38 .44 .1 -90 -450", closed = true, fill = white),
            trace("A .62 .44 .1 -90 -450", closed = true, fill = white),
            dot(0.38, 0.45), dot(0.62, 0.45),
            trace("M .45 .56 L .5 .64 L .55 .56 L .45 .56", closed = true, fill = orange),
            trace("A .32 .62 .14 240 120", wiggle = wig(0.25, 0.5, 12.0)),
            trace("A .68 .62 .14 -60 60", wiggle = wig(0.75, 0.5, -12.0)),
            DrawPart.givenInk("M .1 .93 L .9 .93", brown),
        ), listOf(s("🌙"), s("⭐️")), DrawMotion.BOB, DrawParticles.Stars),

        DrawPicture("robot", listOf(
            trace("M .3 .1 L .7 .1 L .7 .36 L .3 .36 L .3 .1", closed = true, fill = grey),
            trace("M .5 .1 L .5 .02", wiggle = wig(0.5, 0.1, 15.0)),
            dot(0.41, 0.2), dot(0.59, 0.2),
            trace("M .4 .29 L .6 .29"),
            trace("M .5 .36 L .5 .42"),
            trace("M .22 .42 L .78 .42 L .78 .82 L .22 .82 L .22 .42", closed = true, fill = blue),
            trace("M .22 .5 L .08 .64", wiggle = wig(0.22, 0.5, 20.0)),
            trace("M .78 .5 L .92 .64", wiggle = wig(0.78, 0.5, -20.0)),
            trace("M .36 .82 L .36 .95"), trace("M .64 .82 L .64 .95"),
        ), listOf(s("❤️", 0.5, 0.6, 0.12), s("⚡️")), DrawMotion.ROCK, DrawParticles.Sparkles),

        DrawPicture("dinosaur", listOf(
            trace("E .45 .62 .26 .17 -90 -450", closed = true, fill = green),
            trace("M .58 .48 L .72 .2 L .8 .23 L .7 .57", closed = true, fill = green),
            trace("E .84 .18 .1 .065 -90 -450", closed = true, fill = green),
            dot(0.87, 0.16),
            trace("M .2 .66 L .03 .8 L .23 .73", closed = true, fill = green),
            trace("M .3 .76 L .3 .93"), trace("M .58 .77 L .58 .93"),
            DrawPart.free(r(0.2, 0.32, 0.42, 0.16),
                sample = "M .22 .54 L .26 .4 L .32 .48 L .37 .36 L .43 .46 L .49 .36 L .54 .47",
                ink = orange, say = "Give the dinosaur spikes on his back!"),
        ), listOf(s("🥚"), s("🌋")), DrawMotion.BOUNCE, DrawParticles.Leaves),

        DrawPicture("butterfly", listOf(
            trace("A .32 .38 .16 -90 -450", closed = true, fill = purple, wiggle = wig(0.5, 0.45, 0.0, 5.0)),
            trace("A .68 .38 .16 -90 -450", closed = true, fill = purple, wiggle = wig(0.5, 0.45, 0.0, 5.0)),
            trace("A .36 .66 .11 -90 -450", closed = true, fill = pink, wiggle = wig(0.5, 0.55, 0.0, 5.0)),
            trace("A .64 .66 .11 -90 -450", closed = true, fill = pink, wiggle = wig(0.5, 0.55, 0.0, 5.0)),
            trace("M .5 .25 L .5 .8", ink = black),
            trace("M .48 .25 L .4 .1", ink = black),
            trace("M .52 .25 L .6 .1", ink = black),
        ), listOf(s("🌸"), s("🌼")), DrawMotion.FLOAT, DrawParticles.Sparkles),

        DrawPicture("rocket", listOf(
            trace("M .5 .06 L .64 .26 L .64 .7 L .36 .7 L .36 .26 L .5 .06", closed = true, fill = white),
            trace("A .5 .38 .07 -90 -450", closed = true, fill = sky),
            trace("M .36 .5 L .22 .74 L .36 .7", closed = true, fill = red),
            trace("M .64 .5 L .78 .74 L .64 .7", closed = true, fill = red),
            trace("M .4 .72 L .5 .94 L .6 .72", closed = true, fill = orange),
        ), listOf(s("👩‍🚀", 0.5, 0.38, 0.1), s("🪐"), s("⭐️")), DrawMotion.LAUNCH, DrawParticles.Stars),

        DrawPicture("moon", listOf(
            trace("A .5 .5 .36 -60 -300 A .78 .5 .33 107 253", closed = true, fill = yellow),
            dot(0.8, 0.2, ink = yellow), dot(0.86, 0.72, ink = yellow),
        ), listOf(s("🦉"), s("☁️")), DrawMotion.BOB, DrawParticles.Stars),

        DrawPicture("star", listOf(
            trace("M .5 .07 L .62 .38 L .94 .38 L .68 .58 L .78 .9 L .5 .7 L .22 .9 L .32 .58 L .06 .38 L .38 .38 L .5 .07",
                closed = true, fill = yellow),
            dot(0.43, 0.5), dot(0.57, 0.5),
        ), listOf(s("✨")), DrawMotion.PULSE, DrawParticles.Stars),
    )

    fun withArticle(name: String): String {
        if (name == "rain") return "the rain"
        return (if ((name.firstOrNull() ?: 'x') in "aeiou") "an " else "a ") + name
    }

    fun after(p: DrawPicture): DrawPicture? {
        val i = all.indexOfFirst { it.name == p.name }
        return if (i >= 0 && i + 1 < all.size) all[i + 1] else null
    }

    /** The next picture this child hasn't drawn, in order — for Play sessions. */
    fun next(p: Progress): DrawPicture = all.firstOrNull { it.name !in p.drawings } ?: all.dealtElement("draw.next")!!
}
