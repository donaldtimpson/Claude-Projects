package com.timpson.sounditout.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/**
 * `WindowInsets.safeDrawing` with the left and right insets made equal (the larger
 * of the two), which is what the iOS safe area is on a phone on its side: the
 * notch side and the other side are inset alike, so a centred card stays centred.
 * Android insets only the camera-cutout side, which pushed every landscape screen
 * off-centre. In portrait both sides are 0 and nothing changes.
 */
val WindowInsets.Companion.safeArea: WindowInsets
    @Composable get() {
        val base = WindowInsets.safeDrawing
        return remember(base) { SymmetricInsets(base) }
    }

private class SymmetricInsets(private val base: WindowInsets) : WindowInsets {
    private fun side(density: Density, dir: LayoutDirection) =
        maxOf(base.getLeft(density, dir), base.getRight(density, dir))
    override fun getLeft(density: Density, layoutDirection: LayoutDirection) = side(density, layoutDirection)
    override fun getRight(density: Density, layoutDirection: LayoutDirection) = side(density, layoutDirection)
    override fun getTop(density: Density) = base.getTop(density)
    override fun getBottom(density: Density) = base.getBottom(density)
    override fun equals(other: Any?) = other is SymmetricInsets && other.base == base
    override fun hashCode() = base.hashCode() * 31 + 1
}
