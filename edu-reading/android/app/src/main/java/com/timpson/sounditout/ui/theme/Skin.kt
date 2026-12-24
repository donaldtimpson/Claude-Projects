package com.timpson.sounditout.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.KeyValueStore
import com.timpson.sounditout.core.World

// Port of World.swift's Skin2 (the live look) and Skin.swift (the house card style).

/** The app's live look. Read everywhere (Skin.live), so unlocking a world changes
 *  every screen. Compose state, so every reader recomposes on a switch. */
class Skin2 {
    var world: World by mutableStateOf(World.find(World.FREE)); private set
    private var store: KeyValueStore? = null

    /** `forced` is the DEBUG `world` launch extra (iOS `-world <id>`): shown, not saved. */
    fun load(store: KeyValueStore, forced: String? = null) {
        this.store = store
        if (forced != null) { world = World.find(forced); return }
        store.getString(KEY)?.let { world = World.find(it) }
    }

    /** `animated`: iOS WorldView sets the world inside `withAnimation(.easeInOut(duration:
     *  0.45))`, so the whole app crossfades into the new place. The root's
     *  [com.timpson.sounditout.ui.WorldCrossfade] installs [animator] to do that. */
    fun set(w: World, animated: Boolean = false) {
        val n = ++changes
        val a = animator
        // The animated change lands a frame or two later (after the snapshot); a
        // later set always wins over it.
        if (animated && a != null) a { if (n == changes) apply(w) } else apply(w)
    }
    private var changes = 0

    private fun apply(w: World) {
        world = w
        store?.putString(KEY, w.id)
    }

    /** Runs a world change under the root's crossfade (null when there is no root). */
    var animator: ((change: () -> Unit) -> Unit)? = null

    val card: Color get() = hex(world.card)
    val band: Color get() = hex(world.band)
    val accent: Color get() = hex(world.accent)

    /** True when the sky is dark enough that ink drawn on it has to flip to light.
     *  Derived from the ink the theme already declares rather than a separate flag,
     *  so the two can never disagree. */
    val isDark: Boolean
        get() {
            val c = world.onSky
            val r = ((c shr 16) and 0xFF).toDouble()
            val g = ((c shr 8) and 0xFF).toDouble()
            val b = (c and 0xFF).toDouble()
            return (0.299 * r + 0.587 * g + 0.114 * b) > 140
        }

    /** The night places (snow, space, reef) have dark cards and tiles. */
    val darkCard: Boolean
        get() {
            val c = world.card
            val l = 0.299 * ((c shr 16) and 0xFF) + 0.587 * ((c shr 8) and 0xFF) + 0.114 * (c and 0xFF)
            return l < 110
        }

    /** For text and chrome drawn on the ground, not on a card. */
    val onSky: Color get() = hex(world.onSky)
    val onSkySoft: Color get() = hex(world.onSky).copy(alpha = 0.65f)

    // Ink and hairlines drawn ON a card. The day themes keep light cards with dark
    // ink; the night themes (snow, space, reef) have dark cards, so their ink flips
    // to light. Every card-content view reads these instead of the fixed Theme.ink,
    // so one world switch re-inks the whole app.
    val cardInk: Color get() = if (isDark) hex(0xEAF1FB) else Theme.ink
    val cardInkSoft: Color get() = if (isDark) hex(0xEAF1FB).copy(alpha = 0.62f) else Theme.inkSoft
    val cardEdge: Color get() = if (isDark) Color.White.copy(alpha = 0.12f) else hex(0x2B2018).copy(alpha = 0.10f)
    /** Vowels stay red (the phonics convention), brightened on dark cards to read. */
    val vowel: Color get() = if (isDark) hex(0xFF8A80) else Theme.vowel

    companion object { const val KEY = "sound-it-out.world" }
}

/** The world's sky alone (Skin2.ground): gradient, plus a glow low at the horizon. */
@Composable
fun WorldGround(modifier: Modifier = Modifier, world: World = Skin.live.world) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(world.sky.map { hex(it) })))
        world.glow?.let { g ->
            val r = with(LocalDensity.current) { 460.dp.toPx() }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.radialGradient(
                        colors = listOf(hex(g), hex(g).copy(alpha = 0f)),
                        center = Offset(w * 0.5f, h * 1.06f),
                        radius = r,
                    )
                )
            )
        }
    }
}

// The card treatment that came out of the aesthetic work — a warm card resting on
// a lit table — is the fixed house style. A child has no reason to care whether the
// shadow is soft or tight; the thing they notice is COLOUR, and colour is the reward
// (see World.kt). This reads its colours from the live world.
object Skin {
    val live = Skin2()
    /** `Skin.current` on iOS — the house style, read from the live world. */
    val current: SkinStyle get() = SkinStyle
}

object SkinStyle {
    val cardFill: Color get() = Skin.live.card
    val cardRadius = 30.dp
    /** (colour, radius, y) — a tight contact shadow and a wide ambient one. */
    val contact get() = Triple(Color.Black.copy(alpha = 0.16f), 5.dp, 2.dp)
    val ambient get() = Triple(Color.Black.copy(alpha = 0.11f), 26.dp, 14.dp)
    val cardEdge: Color get() = Skin.live.cardEdge
    const val stackTilt = 1.6
    val stackDrop = 11.dp
    @Suppress("UNUSED_PARAMETER")
    fun stackFill(accent: Color): Color = cardFill.mixed(hex(0x8A7A62), 0.10)
    val tileFill: Color get() = Skin.live.card
}

/** The tint of the ground now on screen (a deck's accent, or none for the plain
 *  world), so the round chrome buttons can be painted in the ground's own colour. */
object GroundTint {
    var accent: Color? by mutableStateOf(null)
}

/** A deck's own ground: the world's sky, tinted toward that deck's colour so each
 *  deck still feels like a different room inside the same world. */
@Composable
fun DeckGround(accent: Color, modifier: Modifier = Modifier) {
    androidx.compose.runtime.SideEffect { GroundTint.accent = accent }
    Box(modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(Skin.live.world.sky.map { hex(it).mixed(accent, 0.14) })
            )
        )
        Backdrop()
    }
}

/** Home and hub ground — the world itself, untinted, with its living backdrop. */
@Composable
fun AppGround(modifier: Modifier = Modifier) {
    androidx.compose.runtime.SideEffect { GroundTint.accent = null }
    Box(modifier.fillMaxSize()) {
        WorldGround()
        Backdrop()
    }
}

/** The card surface (CardSurfaceStyle), in one place so every deck gets the same object. */
fun Modifier.cardSurfaceStyle(skin: SkinStyle = Skin.current): Modifier {
    val shape = RoundedCornerShape(skin.cardRadius)
    val (cc, cr, cy) = skin.contact
    val (ac, ar, ay) = skin.ambient
    return this
        .softShadow(ac, ar, ay, skin.cardRadius)
        .softShadow(cc, cr, cy, skin.cardRadius)
        .clip(shape)
        .background(skin.cardFill)
        .border(1.dp, skin.cardEdge, shape)
}
