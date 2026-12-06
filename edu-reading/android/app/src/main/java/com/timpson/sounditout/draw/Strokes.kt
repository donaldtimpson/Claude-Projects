package com.timpson.sounditout.draw

import com.timpson.sounditout.core.Pt
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

// Port of Strokes.swift.
//
// How each letter, digit and picture is DRAWN: its strokes, in order, each with a
// start and a direction. Tracing used to check only that ink covered the shape, so a
// backwards or scribbled letter passed — and correct formation is the whole point of
// handwriting practice. These are hand-authored in a simple school model ("start at
// the top"): ball-and-stick lowercase, straight capitals.
//
// Coordinates: x right, y DOWN. Letters sit on three-line paper — y 0 is the top
// line, 0.5 the dashed midline, 1 the baseline, 1.5 the bottom of a descender.
// Draw-studio pictures (DrawLibrary.kt) use the same language on a 0–1 square.
//
// A tiny path language, one stroke per `|`:
//   M x y        move (starts the stroke)      L x y   line to
//   A cx cy r a0 a1        arc, degrees, 0 = right, 90 = DOWN; a0 → a1 in that
//                          direction (decreasing = anticlockwise on screen)
//   E cx cy rx ry a0 a1    the same, for an ellipse
//   W x0 y x1 amp n        a wave of n periods      S cx cy r turns   a spiral, inward
//   D x y        a dot (one tap)
object Strokes {
    data class Stroke(val points: List<Pt>, val isDot: Boolean)

    val lower: Map<String, String> = mapOf(
        "a" to "A .25 .75 .25 -30 -390 | M .5 .5 L .5 1",
        "b" to "M 0 0 L 0 1 | A .25 .75 .25 180 540",
        "c" to "A .25 .75 .25 -40 -320",
        "d" to "A .25 .75 .25 -30 -390 | M .5 0 L .5 1",
        "e" to "M 0 .75 L .5 .75 A .25 .75 .25 0 -310",
        "f" to "A .38 .18 .14 -20 -180 L .24 1 | M .05 .5 L .45 .5",
        "g" to "A .25 .75 .25 -30 -390 | M .5 .5 L .5 1.28 A .3 1.28 .2 0 160",
        "h" to "M 0 0 L 0 1 | A .25 .75 .25 180 360 L .5 1",
        "i" to "M .1 .5 L .1 1 | D .1 .3",
        "j" to "M .35 .5 L .35 1.3 A .18 1.3 .17 0 170 | D .35 .3",
        "k" to "M 0 0 L 0 1 | M .45 .5 L .03 .76 L .48 1",
        "l" to "M .1 0 L .1 1",
        "m" to "M 0 .5 L 0 1 | A .16 .72 .16 180 360 L .32 1 L .32 .72 A .48 .72 .16 180 360 L .64 1",
        "n" to "M 0 .5 L 0 1 | A .25 .75 .25 180 360 L .5 1",
        "o" to "A .25 .75 .25 -90 -450",
        "p" to "M 0 .5 L 0 1.5 | A .25 .75 .25 180 540",
        "q" to "A .25 .75 .25 -30 -390 | M .5 .5 L .5 1.5",
        "r" to "M 0 .5 L 0 1 | A .22 .75 .22 180 300",
        "s" to "A .22 .625 .125 -20 -270 A .22 .875 .125 -90 150",
        "t" to "M .2 .15 L .2 1 | M 0 .5 L .4 .5",
        "u" to "M 0 .5 L 0 .75 A .25 .75 .25 180 0 L .5 .5 | M .5 .5 L .5 1",
        "v" to "M 0 .5 L .25 1 L .5 .5",
        "w" to "M 0 .5 L .16 1 L .32 .62 L .48 1 L .64 .5",
        "x" to "M 0 .5 L .5 1 | M .5 .5 L 0 1",
        "y" to "M 0 .5 L .25 1 | M .5 .5 L .08 1.5",
        "z" to "M 0 .5 L .5 .5 L 0 1 L .5 1",
    )

    val upper: Map<String, String> = mapOf(
        "A" to "M .35 0 L 0 1 | M .35 0 L .7 1 | M .13 .62 L .57 .62",
        "B" to "M 0 0 L 0 1 | M 0 0 L .25 0 A .25 .24 .24 -90 90 L 0 .48 | M 0 .48 L .3 .48 A .3 .74 .26 -90 90 L 0 1",
        "C" to "A .5 .5 .5 -40 -320",
        "D" to "M 0 0 L 0 1 | M 0 0 L .2 0 A .2 .5 .5 -90 90 L 0 1",
        "E" to "M 0 0 L 0 1 | M 0 0 L .55 0 | M 0 .5 L .45 .5 | M 0 1 L .55 1",
        "F" to "M 0 0 L 0 1 | M 0 0 L .55 0 | M 0 .5 L .45 .5",
        "G" to "A .5 .5 .5 -40 -360 L .55 .5",
        "H" to "M 0 0 L 0 1 | M .65 0 L .65 1 | M 0 .5 L .65 .5",
        "I" to "M .25 0 L .25 1 | M 0 0 L .5 0 | M 0 1 L .5 1",
        "J" to "M .45 0 L .45 .72 A .22 .72 .23 0 170",
        "K" to "M 0 0 L 0 1 | M .6 0 L .04 .55 L .6 1",
        "L" to "M 0 0 L 0 1 L .55 1",
        "M" to "M 0 0 L 0 1 | M 0 0 L .38 .62 L .76 0 L .76 1",
        "N" to "M 0 0 L 0 1 | M 0 0 L .65 1 L .65 0",
        "O" to "A .5 .5 .5 -90 -450",
        "P" to "M 0 0 L 0 1 | M 0 0 L .28 0 A .28 .26 .26 -90 90 L 0 .52",
        "Q" to "A .5 .5 .5 -90 -450 | M .62 .72 L .98 1.05",
        "R" to "M 0 0 L 0 1 | M 0 0 L .28 0 A .28 .26 .26 -90 90 L 0 .52 | M .25 .52 L .62 1",
        "S" to "A .32 .25 .25 -20 -270 A .32 .75 .25 -90 150",
        "T" to "M 0 0 L .7 0 | M .35 0 L .35 1",
        "U" to "M 0 0 L 0 .68 A .32 .68 .32 180 0 L .64 0",
        "V" to "M 0 0 L .35 1 L .7 0",
        "W" to "M 0 0 L .22 1 L .45 .35 L .68 1 L .9 0",
        "X" to "M 0 0 L .65 1 | M .65 0 L 0 1",
        "Y" to "M 0 0 L .33 .5 | M .66 0 L .33 .5 L .33 1",
        "Z" to "M 0 0 L .65 0 L 0 1 L .65 1",
    )

    val digits: Map<String, String> = mapOf(
        "0" to "E .3 .5 .3 .5 -90 -450",
        "1" to "M .1 .2 L .35 0 L .35 1",
        "2" to "A .27 .27 .25 -160 20 L 0 1 L .55 1",
        "3" to "A .25 .25 .23 -150 90 A .25 .74 .26 -90 150",
        "4" to "M .38 0 L 0 .66 L .58 .66 | M .42 .3 L .42 1",
        "5" to "M .5 0 L .08 0 L .04 .44 A .25 .7 .28 -130 150",
        "6" to "M .45 0 L .06 .58 A .3 .72 .28 -150 -510",
        "7" to "M 0 0 L .58 0 L .15 1",
        "8" to "A .28 .25 .22 -20 -270 A .28 .72 .27 -90 270 A .28 .25 .22 90 -20",
        "9" to "A .27 .3 .27 0 -360 L .5 1",
    )

    fun strokes(glyph: String): List<Stroke>? {
        val src = lower[glyph] ?: upper[glyph] ?: digits[glyph] ?: return null
        return parse(src)
    }

    /** Parse the path language into strokes of evenly spaced points (~0.02 apart). */
    // Swift's split(separator:) drops empty pieces ("a||b", a trailing "|"), so no empty strokes.
    fun parse(src: String): List<Stroke> = src.split("|").filter { it.isNotEmpty() }.map { part ->
        // Built in Double (Swift CGFloat), stored as Float points.
        val xs = ArrayList<Double>()
        val ys = ArrayList<Double>()
        var dot = false
        val t = part.split(" ").filter { it.isNotEmpty() }
        var i = 0
        fun num(k: Int): Double = t.getOrNull(i + k)?.toDoubleOrNull() ?: 0.0
        fun add(x: Double, y: Double) { xs.add(x); ys.add(y) }
        fun lineTo(x: Double, y: Double) {
            if (xs.isEmpty()) { add(x, y); return }
            val lx = xs.last(); val ly = ys.last()
            val n = max(1, ceil(hypot(x - lx, y - ly) / 0.02).toInt())
            for (k in 1..n) {
                val f = k.toDouble() / n
                add(lx + (x - lx) * f, ly + (y - ly) * f)
            }
        }
        fun arc(cx: Double, cy: Double, rx: Double, ry: Double, a0: Double, a1: Double) {
            val sweep = (a1 - a0) * PI / 180
            val n = max(2, ceil(abs(sweep) * max(rx, ry) / 0.02).toInt())
            for (k in 0..n) {
                val a = a0 * PI / 180 + sweep * k / n
                val x = cx + rx * cos(a); val y = cy + ry * sin(a)
                if (k == 0 && xs.isNotEmpty()) lineTo(x, y) else add(x, y)
            }
        }
        while (i < t.size) {
            when (t[i]) {
                "M" -> { add(num(1), num(2)); i += 3 }
                "L" -> { lineTo(num(1), num(2)); i += 3 }
                "A" -> { arc(num(1), num(2), num(3), num(3), num(4), num(5)); i += 6 }
                "E" -> { arc(num(1), num(2), num(3), num(4), num(5), num(6)); i += 7 }
                "D" -> { xs.clear(); ys.clear(); add(num(1), num(2)); dot = true; i += 3 }
                "W" -> {
                    val x0 = num(1); val y = num(2); val x1 = num(3); val amp = num(4); val n = num(5)
                    val steps = ceil((x1 - x0) / 0.015).toInt()
                    for (k in 0..steps) {
                        val f = k.toDouble() / steps
                        val px = x0 + (x1 - x0) * f
                        val py = y - amp * sin(f * n * 2 * PI)
                        if (k == 0 && xs.isNotEmpty()) lineTo(px, py) else add(px, py)
                    }
                    i += 6
                }
                "S" -> {
                    val cx = num(1); val cy = num(2); val r = num(3); val turns = num(4)
                    val total = turns * 2 * PI
                    val steps = ceil(total * r / 0.02).toInt()
                    for (k in 0..steps) {
                        val f = k.toDouble() / steps
                        val a = -PI / 2 - f * total
                        val rr = r * (1 - f * 0.92)
                        add(cx + rr * cos(a), cy + rr * sin(a))
                    }
                    i += 5
                }
                else -> i += 1
            }
        }
        Stroke(xs.indices.map { Pt(xs[it].toFloat(), ys[it].toFloat()) }, dot)
    }
}
