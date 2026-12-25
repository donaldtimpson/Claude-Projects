package com.timpsonlyceum.ludus.core

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp

/**
 * SwiftUI `Circle().frame(width: 2r).shadow(color: c, radius: s)` — the soft glow a sun or moon
 * casts — drawn as a radial gradient that follows the true profile of a disc blurred with a
 * gaussian of σ ≈ s (measured against the iOS captures). Draw it BEFORE the opaque disc itself.
 * A hand-made "inner alpha → 0 at r + s" ramp reads as a hard, much brighter halo; this doesn't.
 */
fun DrawScope.drawSwiftCircleShadow(color: Color, r: Float, swiftRadius: Float, center: Offset) {
    if (swiftRadius <= 0f || r <= 0f) return
    val sigma = swiftRadius
    val outer = r + 3f * sigma
    val profile = blurredDiscProfile(r, sigma, outer)
    val stops = Array(profile.size) { i ->
        (i.toFloat() / (profile.size - 1)) to color.copy(alpha = color.alpha * profile[i])
    }
    drawCircle(Brush.radialGradient(*stops, center = center, radius = outer), outer, center)
}

/**
 * SwiftUI `.shadow(color: c, radius: s)` under a filled or stroked [path] given in points, drawn
 * from a scope scaled by [k] px a point (a `PtCanvas`). The blur runs in pixels with σ ≈ s points,
 * the same softness iOS gives it. [color]'s alpha should already include the shape's own opacity.
 */
fun DrawScope.drawSwiftPathShadow(path: androidx.compose.ui.graphics.Path, color: Color, swiftRadius: Float, k: Float,
                                  strokeWidth: Float = 0f, round: Boolean = true) {
    val sigmaPx = swiftRadius * k
    val m = android.graphics.Matrix().apply { setScale(k, k) }
    val p = android.graphics.Path((path as androidx.compose.ui.graphics.AndroidPath).internalPath).apply { transform(m) }
    val paint = android.graphics.Paint().apply {
        isAntiAlias = true
        this.color = android.graphics.Color.argb((color.alpha * 255).toInt(), (color.red * 255).toInt(), (color.green * 255).toInt(), (color.blue * 255).toInt())
        if (strokeWidth > 0f) {
            style = android.graphics.Paint.Style.STROKE
            this.strokeWidth = strokeWidth * k
            if (round) { strokeCap = android.graphics.Paint.Cap.ROUND; strokeJoin = android.graphics.Paint.Join.ROUND }
        }
        if (sigmaPx > 0.5f) maskFilter = android.graphics.BlurMaskFilter((sigmaPx - 0.5f) / 0.57735f, android.graphics.BlurMaskFilter.Blur.NORMAL)
    }
    drawContext.canvas.nativeCanvas.apply {
        save(); scale(1 / k, 1 / k)
        drawPath(p, paint)
        restore()
    }
}

private val profileCache = HashMap<Triple<Int, Int, Int>, FloatArray>()

/** Value of a unit disc of radius [r] blurred by a gaussian of [sigma], sampled at N radii 0…[outer]. */
private fun blurredDiscProfile(r: Float, sigma: Float, outer: Float): FloatArray {
    val key = Triple((r * 4).toInt(), (sigma * 4).toInt(), (outer * 4).toInt())
    synchronized(profileCache) { profileCache[key]?.let { return it } }
    val n = 28
    val nr = 40
    val nt = 48
    val s2 = 2.0 * sigma * sigma
    val norm = 1.0 / (PI * s2)
    val out = FloatArray(n)
    for (i in 0 until n) {
        val d = outer.toDouble() * i / (n - 1)
        var sum = 0.0
        for (a in 0 until nr) {
            val rho = r * (a + 0.5) / nr
            val dr = r.toDouble() / nr
            var ring = 0.0
            for (b in 0 until nt) {
                val th = 2 * PI * (b + 0.5) / nt
                ring += exp(-(d * d + rho * rho - 2 * d * rho * cos(th)) / s2)
            }
            sum += ring * (2 * PI / nt) * rho * dr
        }
        out[i] = (sum * norm).coerceIn(0.0, 1.0).toFloat()
    }
    synchronized(profileCache) { profileCache[key] = out }
    return out
}
