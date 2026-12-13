package com.timpsonlyceum.ludus.core

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.truncate

// MARK: - Swift numerics that differ in Kotlin (port these exactly — they change content!)
//
//   x.rounded()          Swift: half AWAY from zero (2.5 → 3, −2.5 → −3).
//                        Kotlin's round() is half-EVEN and Math.round is half-UP: use `x.rounded()` here.
//   x.rounded(.up)       → x.roundedUp()        x.rounded(.down) → x.roundedDown()
//   Int(x)               → x.toInt()            (both truncate toward zero)
//   a % b on Doubles     → a.rem(b) / a % b     (both truncating, sign of a — same as Swift's truncatingRemainder)
//   Int.random(in: a...b)   → (a..b).random()   Double.random(in: a..<b) → Random.nextDouble(a, b)
//   Bool.random()           → Random.nextBoolean()   array.randomElement()! → list.random()
//   stride(from:through:by:) → (from..through step by)   (Int)  — Double strides: write the loop

/** Swift's `.rounded()`: to the nearest whole number, halves away from zero. */
fun Double.rounded(): Double = if (this >= 0) floor(this + 0.5) else -floor(-this + 0.5)
fun Float.rounded(): Float = if (this >= 0) floor(this + 0.5f) else -floor(-this + 0.5f)

/** Swift's `.rounded(.up)` / `.rounded(.down)` / `.rounded(.towardZero)`. */
fun Double.roundedUp(): Double = ceil(this)
fun Double.roundedDown(): Double = floor(this)
fun Double.roundedTowardZero(): Double = truncate(this)

/** `Int(x.rounded())` */
fun Double.roundInt(): Int = rounded().toInt()
