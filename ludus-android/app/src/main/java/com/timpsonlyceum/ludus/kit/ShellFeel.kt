package com.timpsonlyceum.ludus.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.timpsonlyceum.ludus.core.drawTextPt
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.SfxTimbre
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.drawSymbol
import com.timpsonlyceum.ludus.core.easeIn
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.ludusWorlds
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.mono
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.shadow
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.symbolBox
import com.timpsonlyceum.ludus.core.sysFont
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// MARK: - Shell feel: the juice every game gets for free (ShellFeel.swift)
//
// `ArcadeShell` reacts to the run on its own: a right answer → a burst of the world's sparks; a
// streak → a flame in the purse from ×3, at ×5/×10… a sting, a burst, a cheer and a bonus coin; a
// miss → a coral edge glow and a small shake (no shake under Reduce Motion); a plain level-up → a
// "Level 4!" ribbon over the laurel path. Every effect here is a one-shot animation read in the
// draw / graphics-layer phase (one Canvas each), never a per-frame recomposition.

/** A world's sparks and sound. */
data class ArcadeFeel(val colors: List<Int>, val glyphs: List<String>, val timbre: SfxTimbre) {
    companion object {
        val house = ArcadeFeel(listOf(Lu.gold, Lu.ink, Lu.tangerine), listOf("✨", "⭐️"), SfxTimbre.bell)

        /** Per world (by subject, as in `ludusWorlds`). */
        fun of(game: GameID?): ArcadeFeel {
            val w = game?.let { g -> ludusWorlds.firstOrNull { w -> w.games.any { it.game == g } } } ?: return house
            return when (w.subject) {
                "Math" -> ArcadeFeel(listOf(Lu.gold, Lu.coral, 0xfff3c4), listOf("⭐️", "✨"), SfxTimbre.marimba)
                "Geography" -> ArcadeFeel(listOf(Lu.sky, 0xbfe8ff, Lu.gold), listOf("✨", "💫"), SfxTimbre.chime)
                "Language Arts" -> ArcadeFeel(listOf(Lu.mint, Lu.gold, 0xf3e2b8), listOf("✨", "🌟"), SfxTimbre.kalimba)
                "Logic & Puzzles" -> ArcadeFeel(listOf(Lu.grape, Lu.gold, 0xe9d8ff), listOf("⭐️", "🏆"), SfxTimbre.brass)
                "Science" -> ArcadeFeel(listOf(Lu.tangerine, Lu.coral, Lu.gold), listOf("✨", "🫧"), SfxTimbre.bubble)
                "History" -> ArcadeFeel(listOf(Lu.gold, 0xd08a4e, Lu.ink), listOf("⭐️", "✨"), SfxTimbre.bell)
                "Money & Life Skills" -> ArcadeFeel(listOf(Lu.gold, Lu.silver, Lu.mint), listOf("🪙", "✨"), SfxTimbre.woodblock)
                "Music" -> ArcadeFeel(listOf(Lu.coral, Lu.grape, Lu.gold), listOf("🎵", "🎶"), SfxTimbre.harp)
                else -> house
            }
        }

        /** Games that already burst on a right answer with their own kit. */
        val selfBursting: Set<GameID> = setOf(
            GameID.ballista,          // GoldBurst at the smashed pot
            GameID.timesTableNinja,   // fruit splats
            GameID.flagFrenzy,        // balloon pops + sparks
            GameID.synonymSnake,      // LibraryBurst on each word eaten
            GameID.minervaOwl,        // LibraryBurst at the caught moth
            GameID.scrollCatcher,     // its own spark particles
            GameID.mosaicMender,      // the tile's sparkle
            GameID.torches,           // ASConfetti
            GameID.timeGuard,         // TGSparks
            GameID.forge, GameID.seesaw, GameID.critterSort, GameID.zookeeper, GameID.dressMarcus,   // VesBurst
            GameID.figStall, GameID.porcus, GameID.bakery,                                           // MarketSparks
        )
    }
}

/** DEBUG `LUDUS_FX_HOLD=n`: every shell effect lasts n× longer (so a screenshot can catch it). */
object ArcadeFX {
    val hold: Double get() = LudusDebug.double("LUDUS_FX_HOLD")?.takeIf { it > 0 } ?: 1.0
}

/** Short, rotating, kid-friendly praise. */
object ArcadePraise {
    val lines = listOf("Great!", "Nice one!", "Brilliant!", "Super!", "Well done!", "You got it!",
        "Perfect!", "Splendid!", "Excellent!", "Bravo!", "Fantastic!", "Spot on!",
        "Wonderful!", "Way to go!", "Terrific!", "Yes!")

    /** The line for a round: the same round always gets the same line, the next never repeats it. */
    fun line(roundID: Int): String {
        val n = lines.size
        val i = ((roundID % n + n) * 7 + 3) % n
        return lines[i]
    }

    /** A streak milestone's cheer. */
    fun streak(n: Int): String = when {
        n < 10 -> "On fire!"
        n < 15 -> "Unstoppable!"
        n < 20 -> "Blazing!"
        else -> "Legendary!"
    }

    fun selfCheck() {
        var ok = true
        val seen = HashSet<String>()
        for (r in -40 until 400) {
            val a = line(r)
            val b = line(r + 1)
            if (a == b) { ok = false; LudusDebug.log("PRAISE repeat at round $r: $a") }
            seen.add(a)
        }
        if (seen.size != lines.size) { ok = false; LudusDebug.log("PRAISE only ${seen.size} of ${lines.size} lines used") }
        LudusDebug.log("PRAISE SELFCHECK ${if (ok) "PASS" else "FAIL"}")
    }
}

/** A deterministic pseudo-random number in 0..<1 for scenery (stable across redraws) — `libHash`. */
fun libHash(i: Int, salt: Int = 0): Float {
    var x = (i.toLong() * 2654435761L + salt.toLong() * 40503L + 12345L).toULong()
    x = x xor (x shr 13); x *= 0x5bd1e995uL; x = x xor (x shr 15)
    return (x % 10_000uL).toFloat() / 10_000f
}

// MARK: Burst

/** One shell burst in flight. */
data class ShellBurst(val id: Long, val at: Offset, val big: Boolean, val seed: Int)

/**
 * A one-shot puff of the world's sparks from a point (its centre is this node's top-left: place it
 * with `Modifier.position(at)`): a ring, coloured stars and a couple of the world's emoji flying out.
 */
@Composable
fun ArcadeBurst(feel: ArcadeFeel, modifier: Modifier = Modifier, big: Boolean = false, seed: Int = 0) {
    val still = remember { LudusMotion.reduced }
    val go = remember { Animatable(0f) }
    val fade = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        val h = ArcadeFX.hold
        launch { go.animateTo(1f, easeOut(0.7 * h)) }
        launch { fade.animateTo(1f, easeIn(0.35 * h, delay = 0.35 * h)) }
    }
    val measurer = rememberTextMeasurer()
    val n = if (big) 14 else 9
    val radius = if (big) 130f else 96f
    Spacer(modifier.size(1.dp).graphicsLayer().drawWithCache {
        val glyphStyle = sysFont(if (big) 30f else 26f)
        val glyphs = feel.glyphs.map { measurer.measure(it, glyphStyle, density = Density(density, 1f)) }
        onDrawBehind {
            val k = density
            val g = go.value
            val f = fade.value
            val fly = if (still) 1f else g
            // The ring.
            val ringScale = if (still) (if (big) 2.4f else 1.8f) else (0.3f + ((if (big) 3.4f else 2.5f) - 0.3f) * g)
            drawCircle(colorHex(feel.colors[0]).opacity(0.9f * (1 - f)), 22f * k * ringScale,
                center = Offset.Zero, style = Stroke((if (big) 5f else 3.5f) * k * ringScale))
            for (i in 0 until n) {
                val a = i.toDouble() / n * 2 * PI + libHash(i, seed) * 0.6
                val r = radius * (if (still) 0.5f else 0.7f + 0.45f * libHash(i + 7, seed))
                val x = (cos(a) * r * fly).toFloat() * k
                val y = ((sin(a) * r).toFloat() * fly + 14f * fly) * k
                val sc = 0.3f + 0.7f * fly
                val rot = if (!still) (libHash(i, seed + 3) * 240f - 120f) * g else 0f
                val alpha = 1 - f
                withTransform({
                    translate(x, y)
                    rotate(rot, Offset.Zero)
                    scale(sc, sc, Offset.Zero)
                }) {
                    if (i % 4 == 0) {
                        val t = glyphs[(i / 4) % glyphs.size]
                        if (alpha >= 0.999f) drawText(t, topLeft = Offset(-t.size.width / 2f, -t.size.height / 2f))
                        // (colour emoji ignore drawText's alpha — they stayed opaque while iOS's faded out)
                        else scale(k, k, Offset.Zero) { drawTextPt(measurer, feel.glyphs[(i / 4) % feel.glyphs.size], glyphStyle, Offset.Zero, alpha = alpha) }
                    } else {
                        val name = if (i % 2 == 0) "star.fill" else "sparkle"
                        val pt = (if (big) 20f else 17f) + 7f * libHash(i, seed + 9)
                        val box = symbolBox(name, pt * k)
                        translate(-box.width / 2, -box.height / 2) {
                            drawSymbolSized(name, colorHex(feel.colors[i % feel.colors.size]).opacity(alpha), box)
                        }
                    }
                }
            }
        }
    })
}

/** Draws a drawn-in-code symbol into a box of [box] px at the current origin. */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSymbolSized(name: String, color: Color, box: Size, weight: FontWeight = FontWeight.Black) {
    val dc = drawContext
    val old = dc.size
    dc.size = box
    drawSymbol(name, color, weight)
    dc.size = old
}

/** Confetti: little coloured slips thrown up and out, tumbling as they fall (one Canvas). */
@Composable
fun ConfettiPuff(colors: List<Int>, modifier: Modifier = Modifier, count: Int = 18, spread: Float = 150f, rise: Boolean = false) {
    if (LudusMotion.reduced) return   // Reduce Motion: no confetti at all
    val go = remember { Animatable(0f) }
    LaunchedEffect(Unit) { go.animateTo(1f, easeOut(1.1 * ArcadeFX.hold)) }
    Spacer(modifier.size(1.dp).graphicsLayer().drawBehind {
        val k = density
        val g = go.value
        for (i in 0 until count) {
            val x = (libHash(i, 41) - 0.5f) * 2 * spread
            val y = if (rise) -10 - libHash(i, 43) * 50 else -40 + libHash(i, 43) * 130
            val turn = (360 + libHash(i, 47) * 360) * g
            withTransform({
                translate(x * g * k, y * g * k)
                rotate(turn * 0.4f, Offset.Zero)
                // rotation3DEffect about a tilted axis ≈ a flip of the slip's width.
                scale(cos(turn * PI / 180).toFloat(), 1f, Offset.Zero)
            }) {
                drawRoundRect(colorHex(colors[i % colors.size]).opacity(1 - g), Offset(-3.5f * k, -5.5f * k), Size(7f * k, 11f * k),
                    CornerRadius(1.5f * k))
            }
        }
    })
}

// MARK: HUD streak flame

/** Inside the purse, beside the coins, from ×3: a flame and the streak. */
@Composable
fun StreakFlame(streak: Int, modifier: Modifier = Modifier) {
    val still = LudusMotion.reduced
    val flick = if (still) null else rememberInfiniteTransition(label = "flame")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(320, easing = com.timpsonlyceum.ludus.core.SwiftEaseInOut), RepeatMode.Reverse), label = "flick")
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .dropShadow(shape, colorHex(Lu.tangerine).opacity(0.6f), (2 + min(streak, 12) * 0.3f).dp)
            .drawBehind {
                drawRoundRect(Brush.verticalGradient(listOf(colorHex(Lu.tangerine), colorHex(Lu.coral))), cornerRadius = CornerRadius(size.height / 2))
                drawRoundRect(colorHex(Lu.gold).opacity(0.8f), cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.dp.toPx()))
            }
            .padding(start = 3.dp, end = 5.dp, top = 1.dp, bottom = 1.dp)
            .semantics { contentDescription = "Streak of $streak" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LuText("🔥", sysFont(12f), modifier = Modifier.graphicsLayer {
            val s = flick?.value?.let { 0.92f + (1.14f - 0.92f) * it } ?: 1f
            scaleX = s; scaleY = s
            transformOrigin = TransformOrigin(0.5f, 1f)
        })
        LuText("$streak", luFont(13f).mono(), Color.White, maxLines = 1)
    }
}

// MARK: HUD notices

/** A moment the HUD announces without stopping play. Shown one at a time in the laurel path's slot. */
data class HUDNotice(val kind: Kind, val text: String, val level: Int, val id: Long = nextId()) {
    enum class Kind { level, hearts, cheer }

    val duration: Double
        get() = when (kind) { Kind.level -> 1.5; Kind.hearts -> 2.4; Kind.cheer -> 1.6 }

    /** A cheer keeps counting while it shows (or waits): "Unstoppable! ×12", never ×10 beside the
     *  HUD's ×12 flame. The same notice (id), so it doesn't pop in again. */
    fun counting(streak: Int): HUDNotice =
        if (kind != Kind.cheer || streak <= level) this else copy(text = "${ArcadePraise.streak(streak)} ×$streak", level = streak)

    companion object {
        private var seq = 0L
        private fun nextId(): Long { seq += 1; return seq }
        fun level(n: Int) = HUDNotice(Kind.level, "Level $n!", n)
        val hearts: HUDNotice get() = HUDNotice(Kind.hearts, "Now hearts count!", 0)
        fun cheer(text: String, streak: Int) = HUDNotice(Kind.cheer, "$text ×$streak", streak)
    }
}

/** A notice, drawn to fit over the laurel path (it scales its text down rather than spill). */
@Composable
fun HUDNoticeView(notice: HUDNotice, feel: ArcadeFeel, modifier: Modifier = Modifier) {
    when (notice.kind) {
        HUDNotice.Kind.level -> LevelRibbon(notice.level, feel, modifier)
        HUDNotice.Kind.hearts -> NoticeLabel("❤️", notice.text, listOf(Lu.coral, 0xd9534a), modifier)
        HUDNotice.Kind.cheer -> NoticeLabel("🔥", notice.text, listOf(Lu.tangerine, Lu.coral), modifier)
    }
}

@Composable
private fun NoticeLabel(icon: String, text: String, fill: List<Int>, modifier: Modifier) {
    val shape = RoundedCornerShape(50)
    Box(modifier.padding(horizontal = 2.dp)) {
        LuText(
            "$icon $text", luFont(15f, Heavy), Color.White, maxLines = 1, minimumScaleFactor = 0.55f,
            modifier = Modifier
                .dropShadow(shape, Color.Black.opacity(0.3f), 3.dp, y = 2.dp)
                .drawBehind {
                    drawRoundRect(Brush.verticalGradient(fill.map { colorHex(it) }), cornerRadius = CornerRadius(size.height / 2))
                    drawRoundRect(colorHex(Lu.gold).opacity(0.7f), cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.dp.toPx()))
                }
                .padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

/** A plain level-up, said without stopping play: a ribbon over the laurel path and a confetti puff. */
@Composable
fun LevelRibbon(level: Int, feel: ArcadeFeel, modifier: Modifier = Modifier) {
    val still = remember { LudusMotion.reduced }
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, if (still) easeOut(0.2) else swiftSpring(0.35, 0.55)) }
    Box(modifier.semantics { contentDescription = "Level $level" }, contentAlignment = Alignment.Center) {
        ConfettiPuff(feel.colors + Lu.gold, Modifier.align(Alignment.Center), count = 16, spread = 90f, rise = true)
        LuText(
            "Level $level!", luSerif(22f, FontWeight.Black), colorHex(Lu.inkDark), maxLines = 1, minimumScaleFactor = 0.6f,
            modifier = Modifier
                .graphicsLayer {
                    val v = shown.value
                    val s = if (still) 1f else 0.4f + 0.6f * v
                    scaleX = s; scaleY = s
                    rotationZ = if (still) 0f else -8f * (1 - v)
                    alpha = v.coerceIn(0f, 1f)
                }
                .dropShadow(RibbonShape, Color.Black.opacity(0.35f), 4.dp, y = 3.dp)
                .drawBehind {
                    val o = RibbonShape.createOutline(size, LayoutDirection.Ltr, this) as Outline.Generic
                    drawPath(o.path, Brush.verticalGradient(listOf(colorHex(0xffe58a), colorHex(Lu.gold), colorHex(0xd9a52c))))
                    drawPath(o.path, colorHex(0x8a6420), style = Stroke(1.5.dp.toPx()))
                }
                .padding(horizontal = 22.dp, vertical = 5.dp),
        )
    }
}

/** A banner with swallow-tailed ends. */
val RibbonShape: Shape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val n = 10f * density.density
        val p = Path().apply {
            moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width - n, size.height / 2)
            lineTo(size.width, size.height); lineTo(0f, size.height); lineTo(n, size.height / 2); close()
        }
        return Outline.Generic(p)
    }
}

// MARK: Miss

/** A coral glow at the screen's edges (the centre stays clear). Draws the whole parent. */
fun Modifier.missVignette(alpha: () -> Float): Modifier = drawBehind {
    val a = alpha()
    if (a <= 0f) return@drawBehind
    val w = size.width
    val h = size.height
    val m = min(w, h)
    // SwiftUI EllipticalGradient(startRadiusFraction 0.36, endRadiusFraction 0.62): a radial
    // gradient stretched to the rect's shape.
    withTransform({ scale(1f, h / w, Offset(w / 2, h / 2)) }) {
        drawRect(
            Brush.radialGradient(
                0f to Color.Transparent, 0.36f / 0.62f to Color.Transparent,
                (0.36f + 0.62f) / 2 / 0.62f to colorHex(Lu.coral).opacity(0.35f), 1f to colorHex(Lu.coral).opacity(0.85f),
                center = Offset(w / 2, h / 2), radius = 0.62f * w,
            ),
            // (In the squeezed space the whole screen is a w × w square about the centre.)
            topLeft = Offset(0f, h / 2 - w / 2), size = Size(w, w), alpha = a,
        )
    }
    val sw = m * 0.02f
    drawRect(colorHex(Lu.coral).opacity(0.7f), Offset(sw / 2, sw / 2), Size(w - sw, h - sw), style = Stroke(sw), alpha = a)
}

/** A small side-to-side shake as `t` runs 0 → 1 (dies away): the x offset in points. */
fun arcadeShake(t: Float, amount: Float = 7f): Float {
    if (t <= 0 || t >= 1 || LudusMotion.reduced) return 0f
    return amount * sin(t * PI.toFloat() * 6) * (1 - t)
}

// MARK: Praise float

data class ShellPraise(val id: Long, val text: String, val at: Offset)

/** A praise line drifting up from a point and fading. */
@Composable
fun PraiseFloat(text: String, modifier: Modifier = Modifier, color: Int = Lu.gold) {
    val go = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(100)
        go.animateTo(1f, easeIn(1.1 * ArcadeFX.hold))
    }
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    LuText(
        text,
        luSerif(24f, FontWeight.Black).shadow(Color.Black.opacity(0.7f), 0f, 0f, 2f, density),
        colorHex(color), maxLines = 1,
        modifier = modifier.graphicsLayer {
            val g = go.value
            val s = 0.6f + 0.4f * g
            scaleX = s; scaleY = s
            translationY = -34f * g * this.density
            alpha = 1 - g
        },
    )
}

