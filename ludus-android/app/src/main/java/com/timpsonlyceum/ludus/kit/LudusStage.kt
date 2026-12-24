package com.timpsonlyceum.ludus.kit

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.GameID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// MARK: - The stage: every screen is laid out for a phone (GameKit.swift `LudusStage`)
//
// On a tablet the screen is laid out on a phone-height stage (`designHeight` points tall, as wide as
// the screen's shape allows) and scaled up to fill it. Android does this WITHOUT a bitmap scale: the
// stage provides a Density of (screen density × k), so every dp inside is a stage point — layout,
// text, Canvas and touches all just work, crisp, at the phone's proportions. The font scale is
// pinned to 1 inside (iOS uses fixed sizes; see LudusTheme.kt).
//
//   LudusStage { HomeView() }                   → LudusStage { HomeView() }
//   LudusStage.scale(width:, height:, arcade:)  → LudusStage.scale(w, h, arcade)
//   LudusStage.screen                           → LudusStage.screen      (stage points)
//   .coordinateSpace(name: LudusStage.space)    → not needed: positions inside are stage dp
//
// Games are staged by `ArcadeShell`; the map, world pages, Album and Tabularium are wrapped at
// their presentation (nav/LudusRoot.kt).

object LudusStage {
    /** The phone height games are designed against (iPhone Pro ≈ 874, Pro Max ≈ 956). */
    const val designHeight = 900f
    /** Sideways tablets lay out on a shorter stage, so they still scale up. */
    const val landscapeDesignHeight = 800f
    /** A game held sideways plays on a shorter stage still (≈1.2× on an 11" tablet). */
    const val arcadeLandscapeHeight = 680f
    val arcadeMinWidth: Float get() = ArcadeLayout.columnWidth + 2 * ArcadeLayout.minRail
    /**
     * An upright tablet's stage is never narrower than this (Android only). Android tablets are
     * taller for their width than an iPad (a Pixel Tablet is 800 × 1280 dp, 1.6 : 1, against an 11"
     * iPad's 834 × 1194, 1.43 : 1), so scaling to the 900-pt height alone left a 563-pt stage — under
     * the 600-pt "wide" cut-off the world page and Tabularium use — and they fell back to the phone
     * arrangement an iPad never shows. Capping the scale by the width keeps every tablet wide (a
     * Pixel Tablet: 620 × 992); an iPad's shape never reaches the cap, phones are never scaled.
     */
    const val tabletMinWidth = 620f

    /** 1 on phones (and narrow windows); height ÷ the design height on wider screens. */
    fun scale(width: Float, height: Float, arcade: Boolean = false): Float {
        if (width < 600) return 1f
        if (height >= width) return max(1f, min(height / designHeight, width / tabletMinWidth))
        if (arcade) return max(1f, min(height / arcadeLandscapeHeight, width / arcadeMinWidth))
        return max(1f, height / landscapeDesignHeight)
    }

    /** The whole screen in stage points (updated by every stage as it lays out). */
    var screen: Size = Size(400f, 900f)
        internal set
}

/** The stage's scale `k` (1 on phones). */
val LocalStageScale = compositionLocalOf { 1f }

/** Lays [content] out on the phone-sized stage, scaled to fill a tablet. Fills the screen
 *  (insets included); content handles its own safe area (WindowInsets are in stage points here). */
@Composable
fun LudusStage(modifier: Modifier = Modifier, arcade: Boolean = false, content: @Composable () -> Unit) {
    val base = LocalDensity.current
    // The stage sizes against the WHOLE window (insets included), as iOS adds them back.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        val k = LudusStage.scale(w, h, arcade)
        LudusStage.screen = Size(w / k, h / k)
        val d = remember(base.density, k) { Density(base.density * k, 1f) }
        CompositionLocalProvider(LocalDensity provides d, LocalStageScale provides k) { content() }
    }
}

// MARK: - How a game sits on the screen

/**
 * On a phone, or a tablet held upright, a game fills the stage. On a tablet held sideways, the stage
 * is wider than tall: most games play in an upright column (`columnWidth`) with the scene running on
 * behind the side rails, which carry the HUD. Naturally wide games (`wideGames`) keep the full width.
 */
class ArcadeLayout(width: Float, height: Float, wide: Boolean) {
    val landscape: Boolean = width > height && width >= 900
    val column: Boolean = landscape && !wide
    /** How far the screen runs on past each side of the column (0 when there's no column). */
    val bleed: Float = if (column) max(0f, (width - columnWidth) / 2) else 0f

    /** The laurel path's width in a side rail (before `railScale`). */
    val railPathWidth: Float get() = min(220f, max(120f, (bleed - 32) / railScale))
    /** Pause / game-over card width. */
    val cardWidth: Float get() = if (landscape) 540f else 440f

    /** A change of shape (not a resize within it) is what pauses a run. */
    override fun equals(other: Any?): Boolean = other is ArcadeLayout && other.landscape == landscape && other.column == column
    override fun hashCode(): Int = (if (landscape) 2 else 0) + (if (column) 1 else 0)

    companion object {
        const val columnWidth = 600f
        /** How soft the scene goes behind a pause, laurel or game-over card (iOS `veilBlur` 7 pt:
         *  Compose's blur radius reads ~0.58× as a Gaussian sigma, so 12 dp looks the same). */
        const val VEIL_BLUR = 12f
        /** The least each side rail keeps beside the column (stage points). */
        const val minRail = 170f
        /** Rail HUD pieces draw a size up from the phone's. */
        const val railScale = 1.12f
        /** The laurel path in a wide game's corner HUD. */
        const val cornerPathWidth = 210f
        /** Games whose play field is horizontal (number lines, maps, races): full width sideways. */
        val wideGames: Set<GameID> = setOf(GameID.ballista, GameID.zooFerry, GameID.agrippaMap, GameID.pigeonPost, GameID.pianoMouse)
    }
}

/** False when the shell shows the HUD in side rails (landscape tablet): games don't reserve room. */
val LocalLudusHUDOnTop = compositionLocalOf { true }

/** In the landscape column: how far the screen runs on past each side of the play area (points). */
val LocalLudusColumnBleed = compositionLocalOf { 0f }

/** Widens a piece of play-area scenery past the column's edges (`.ludusBleed()`): laid out that
 *  much wider, centred where it was. */
fun Modifier.ludusBleed(): Modifier = composed {
    val b = LocalLudusColumnBleed.current
    if (b <= 0f) this else this.layout { m, c ->
        val px = (b * density).roundToInt()
        val maxW = if (c.hasBoundedWidth) c.maxWidth + 2 * px else Constraints.Infinity
        val p = m.measure(c.copy(minWidth = if (c.hasBoundedWidth) c.minWidth + 2 * px else c.minWidth, maxWidth = maxW))
        layout(max(c.minWidth, p.width - 2 * px), p.height) { p.place(-px, 0) }
    }
}

/** For a painted scene laid out in the column's own proportions: a mirror image of it on each side
 *  of the column, so its sky, walls and ground run on past the edges (decoration only). */
fun Modifier.ludusMirrorBleed(): Modifier = composed {
    val b = LocalLudusColumnBleed.current
    if (b <= 0f) this else this.drawWithContent {
        val w = size.width
        for (side in listOf(-1f, 1f)) {
            translate(side * w, 0f) {
                scale(-1f, 1f, Offset(w / 2, size.height / 2)) { this@drawWithContent.drawContent() }
            }
        }
        drawContent()
    }
}

/** Reads the column bleed for play content (`LudusColumnBleedReader`). */
@Composable
fun LudusColumnBleedReader(content: @Composable (bleed: Float) -> Unit) = content(LocalLudusColumnBleed.current)

/** The gap a game leaves at the top of its play area for the shell's HUD row (12 when the HUD
 *  lives in the side rails instead). */
@Composable
fun HUDSpace(height: Float = 56f) {
    val onTop = LocalLudusHUDOnTop.current
    Spacer(Modifier.height((if (onTop) height else 12f).dp))
}

