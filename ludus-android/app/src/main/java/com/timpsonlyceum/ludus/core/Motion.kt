package com.timpsonlyceum.ludus.core

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import kotlin.math.PI
import kotlin.math.pow

// MARK: - SwiftUI animation curves, in Compose
//
//   .spring(response: r, dampingFraction: f)   →  swiftSpring(r, f)
//   .spring()                                  →  swiftSpring()            (0.55, 0.825)
//   .interactiveSpring()                       →  swiftSpring(0.15, 0.86)
//   .easeOut(duration: d).delay(x)             →  easeOut(d, delay = x)
//   .easeIn / .easeInOut / .linear             →  easeIn(d) / easeInOut(d) / linear(d)
//   .timingCurve(a, b, c, d, duration: t)      →  timingCurve(a, b, c, d, t)
//   .default (withAnimation { })               →  easeInOut(0.35)
//
// A SwiftUI spring with `response` r and `dampingFraction` f is a damped spring of unit mass with
// stiffness (2π / r)² and damping ratio f — the same curve as Compose's `spring(f, (2π/r)²)`.
// Durations are in seconds, like Swift, everywhere in the kit.

val SwiftEaseIn: Easing = CubicBezierEasing(0.42f, 0f, 1f, 1f)
val SwiftEaseOut: Easing = CubicBezierEasing(0f, 0f, 0.58f, 1f)
val SwiftEaseInOut: Easing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

fun <T> swiftSpring(response: Double = 0.55, dampingFraction: Double = 0.825): FiniteAnimationSpec<T> =
    spring(dampingRatio = dampingFraction.toFloat(), stiffness = (2 * PI / response).pow(2).toFloat())

// A delayed spring (`.spring(…).delay(x)`): Compose springs take no delay — `delay(ms(x))` in the
// coroutine, then `animateTo(target, swiftSpring(…))`.

fun <T> easeOut(duration: Double, delay: Double = 0.0): FiniteAnimationSpec<T> =
    tween((duration * 1000).toInt(), (delay * 1000).toInt(), SwiftEaseOut)

fun <T> easeIn(duration: Double, delay: Double = 0.0): FiniteAnimationSpec<T> =
    tween((duration * 1000).toInt(), (delay * 1000).toInt(), SwiftEaseIn)

fun <T> easeInOut(duration: Double = 0.35, delay: Double = 0.0): FiniteAnimationSpec<T> =
    tween((duration * 1000).toInt(), (delay * 1000).toInt(), SwiftEaseInOut)

fun <T> linear(duration: Double, delay: Double = 0.0): FiniteAnimationSpec<T> =
    tween((duration * 1000).toInt(), (delay * 1000).toInt(), LinearEasing)

fun <T> timingCurve(a: Float, b: Float, c: Float, d: Float, duration: Double, delay: Double = 0.0): FiniteAnimationSpec<T> =
    tween((duration * 1000).toInt(), (delay * 1000).toInt(), CubicBezierEasing(a, b, c, d))

/** Seconds → milliseconds for `delay(...)` in a coroutine. */
fun ms(seconds: Double): Long = (seconds * 1000).toLong()
