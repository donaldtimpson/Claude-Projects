package com.timpsonlyceum.ludus.kit

import com.timpsonlyceum.ludus.core.ludusSafeInsets
import com.timpsonlyceum.ludus.core.backdropBlur
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.GameGoal
import com.timpsonlyceum.ludus.core.GameSpec
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.HowTo
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusButton
import com.timpsonlyceum.ludus.core.LudusCloseButton
import com.timpsonlyceum.ludus.core.LudusImage
import com.timpsonlyceum.ludus.core.LudusProgress
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.Medal
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.bleedFill
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.drawSymbolIn
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.easeIn
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luGlass
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.mono
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.positionBy
import com.timpsonlyceum.ludus.core.layerPosition
import com.timpsonlyceum.ludus.core.pressDip
import com.timpsonlyceum.ludus.core.shadow
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.symbolBox
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.core.tracking
import kotlinx.coroutines.delay
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.drawscope.translate
import kotlinx.coroutines.launch

// MARK: - The shell's faces: HUD pieces, the laurel path, intro, 3-2-1, the laurel moment, pause
// and game-over — shared by all 40 games (ShellViews.swift; wired up in ArcadeShell.kt).
//
// Built for a 7-year-old who can barely read: ONE picture of progress (the LAUREL PATH), every card
// SPEAKS what it says, every button is a big picture first, money is a purse the coins fly into.

// MARK: Toast (shown on the world page after leaving a game from its pause card)

object ShellToast {
    val shared: ShellToast get() = this
    var coins by mutableStateOf<Int?>(null)
        private set
    private var seq = 0

    fun show(coins: Int) {
        seq += 1
        val s = seq
        Main.after(0.45) {
            if (s != seq) return@after
            this.coins = coins
            Sfx.play(SfxKind.coin)
            Main.after(2.6) { if (s == seq) this.coins = null }
        }
    }
}

/** The "+N kept!" toast: put it over the world page (and home). */
@Composable
fun ShellToastView(modifier: Modifier = Modifier) {
    val n = ShellToast.coins
    val last = remember { intArrayOf(0) }
    if (n != null) last[0] = n
    Box(modifier.fillMaxSize().windowInsetsPadding(ludusSafeInsets).padding(top = 54.dp),
        contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            visible = n != null,
            enter = slideInVertically(swiftSpring(0.4, 0.7)) { -it } + fadeIn(swiftSpring(0.4, 0.7)),
            exit = slideOutVertically(easeIn(0.3)) { -it } + fadeOut(easeIn(0.3)),
        ) {
            val shape = RoundedCornerShape(50)
            Row(
                Modifier
                    .dropShadow(shape, Color.Black.opacity(0.35f), 8.dp, y = 4.dp)
                    .drawBehind {
                        drawRoundRect(colorHex(Lu.ground).opacity(0.92f), cornerRadius = CornerRadius(size.height / 2))
                        drawRoundRect(colorHex(Lu.goldLine), cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.5.dp.toPx()))
                    }
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .semantics { contentDescription = "Kept ${last[0]} denarii" },
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                LudusImage("CoinSilver", Modifier.size(28.dp))
                LuText("+${last[0]}", luFont(24f).mono(), colorHex(Lu.ink))
                LuText("kept!", luFont(18f, Heavy), colorHex(Lu.inkDim))
            }
        }
    }
}

// MARK: Metals and wreaths

/** A laurel wreath in a medal's metal: full and glowing when earned; faint when still to win. */
@Composable
fun LaurelMedal(medal: Medal, earned: Boolean, modifier: Modifier = Modifier, size: Float = 26f, parchment: Boolean = false) {
    val hex = if (parchment) medal.parchmentHex else medal.hex
    val c = colorHex(hex).opacity(if (earned) 1f else (if (parchment) 0.38f else 0.42f))
    val glow = if (earned && !parchment) colorHex(hex).opacity(0.55f) else null
    Row(modifier, horizontalArrangement = Arrangement.spacedBy((-size * 0.18f).dp), verticalAlignment = Alignment.CenterVertically) {
        Symbol("laurel.leading", size, c, weight = FontWeight.Bold, glow = glow, glowRadius = size * 0.22f)
        Symbol("laurel.trailing", size, c, weight = FontWeight.Bold, glow = glow, glowRadius = size * 0.22f)
    }
}

/** A laurel's step on the path: the level's numbered stone ringed by a wreath in its metal. */
@Composable
private fun WreathStep(medal: Medal, level: Int, earned: Boolean, size: Float, modifier: Modifier = Modifier,
                       parchment: Boolean = false, showNumber: Boolean = true) {
    val hex = if (parchment) medal.parchmentHex else medal.hex
    Box(modifier.size(size.dp), contentAlignment = Alignment.Center) {
        val g = size * 0.66f
        Row(horizontalArrangement = Arrangement.spacedBy((-size * 0.16f).dp), verticalAlignment = Alignment.CenterVertically) {
            val c = colorHex(hex).opacity(if (earned) 1f else 0.6f)
            val glow = if (earned && !parchment) colorHex(hex).opacity(0.6f) else null
            Symbol("laurel.leading", g, c, weight = FontWeight.Bold, glow = glow, glowRadius = size * 0.15f)
            Symbol("laurel.trailing", g, c, weight = FontWeight.Bold, glow = glow, glowRadius = size * 0.15f)
        }
        if (showNumber) {
            val d = size * 0.5f
            Box(
                Modifier.offset(y = (-size * 0.03f).dp).size(d.dp).drawBehind {
                    val fill = if (earned) colorHex(hex) else if (parchment) colorHex(0xf8edd3) else colorHex(0x241a2e)
                    drawCircle(fill)
                    val w = maxOf(1f, size * 0.04f) * density
                    drawCircle(colorHex(hex), radius = this.size.minDimension / 2 - w / 2, style = Stroke(w))
                },
                contentAlignment = Alignment.Center,
            ) {
                LuText("$level", luFont(d * 0.6f, FontWeight.Black).mono(),
                    if (earned) colorHex(Lu.inkDark) else if (parchment) ProvInk else colorHex(Lu.ink), maxLines = 1)
            }
        }
    }
}

/** The province's ink (HomeView `Prov.ink`), for parchment-styled shell pieces. */
val ProvInk: Color = colorHex(0x3b2410)

// MARK: The laurel path

enum class LaurelPathStyle { hud, card, parchment }

/**
 * THE picture of progress: steps 1…(gold level) left to right, with the game's three laurels as
 * wreaths on their levels. Steps already climbed (ever) are lit; `level` carries a marker;
 * `progress` (HUD) fills the way to the next step. `pulse` bumps → the marker bounces.
 */
@Composable
fun LaurelPath(
    goal: GameGoal,
    level: Int,
    modifier: Modifier = Modifier,
    best: Int = 0,
    progress: Double = 0.0,
    style: LaurelPathStyle = LaurelPathStyle.card,
    pulse: Int = 0,
    showMarker: Boolean = true,
) {
    val n = maxOf(goal.gold, 2)
    val height = when (style) { LaurelPathStyle.hud -> 46f; LaurelPathStyle.card -> 60f; else -> 34f }
    val wreath = when (style) { LaurelPathStyle.hud -> 30f; LaurelPathStyle.card -> 44f; else -> 30f }
    val dot = when (style) { LaurelPathStyle.hud -> 8f; LaurelPathStyle.card -> 22f; else -> 15f }
    val marker = when (style) { LaurelPathStyle.hud -> 28f; LaurelPathStyle.card -> 36f; else -> 22f }
    val parchment = style == LaurelPathStyle.parchment
    val lit = if (parchment) colorHex(0xb8862a) else colorHex(Lu.gold)
    val track = if (parchment) ProvInk.opacity(0.18f) else Color.White.opacity(0.22f)
    val climbed = minOf(best, n)
    val here = minOf(maxOf(level, 1), n)

    // Bounce on every pulse (a level-up): up fast, settle back.
    val bounce = remember { Animatable(0f) }
    val firstPulse = remember { intArrayOf(pulse) }
    LaunchedEffect(pulse) {
        if (firstPulse[0] == pulse) return@LaunchedEffect
        firstPulse[0] = pulse
        launch { bounce.animateTo(1f, swiftSpring(0.25, 0.4)) }
        delay(350)
        bounce.animateTo(0f, swiftSpring(0.4, 0.6))
    }
    val fill by animateFloatAsState(progress.toFloat().coerceIn(0f, 1f), easeOut(0.25), label = "pathFill")
    val markerX = remember { Animatable(here.toFloat()) }
    LaunchedEffect(here) { markerX.animateTo(here.toFloat(), swiftSpring(0.45, 0.7)) }

    val next = goal.levels.firstOrNull { it > maxOf(best, level) }
    var a11y = "Level $level"
    if (next != null) Medal.at(next, goal)?.let { a11y += ". Level $next wins the ${it.word} laurel" }

    BoxWithConstraints(modifier.fillMaxWidth().height(height.dp).semantics { contentDescription = a11y }) {
        val w = maxWidth.value
        val pad = wreath / 2
        val step = (w - 2 * pad) / (n - 1)
        fun x(i: Int) = pad + (minOf(maxOf(i, 1), n) - 1) * step
        val midY = height / 2
        val barH = if (style == LaurelPathStyle.hud) 3f else 4f
        val fillH = if (style == LaurelPathStyle.hud) 4f else 5f
        // The track, the climbed stretch and the way to the next step (one Canvas).
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            val k = density
            fun capsule(x0: Float, x1: Float, h: Float, c: Color) {
                if (x1 <= x0) return
                drawRoundRect(c, Offset(x0 * k, (midY - h / 2) * k), Size((x1 - x0) * k, h * k), CornerRadius(h / 2 * k))
            }
            capsule(x(1), x(n), barH, track)
            if (climbed > 1) capsule(x(1), x(climbed), barH, lit.opacity(0.55f))
            if (showMarker && level >= 1) {
                val to = if (here < n) x(here) + step * fill else x(n)
                capsule(x(1), maxOf(x(1), to), fillH, lit)
            }
            // HUD style: the plain steps are dots.
            if (style == LaurelPathStyle.hud) for (i in 1..n) {
                if (Medal.at(i, goal) != null) continue
                val reached = i <= maxOf(climbed, if (showMarker) here else 0)
                drawCircle(if (reached) lit else track, dot / 2 * k, Offset(x(i) * k, midY * k))
            }
        }
        for (i in 1..n) {
            val reached = i <= maxOf(climbed, if (showMarker) here else 0)
            val m = Medal.at(i, goal)
            if (m != null) {
                WreathStep(m, i, best >= i, wreath, Modifier.position(x(i), midY), parchment,
                    showNumber = style != LaurelPathStyle.hud || !(showMarker && i == here))
            } else if (style != LaurelPathStyle.hud) {
                Box(
                    Modifier.position(x(i), midY).size(dot.dp).drawBehind {
                        drawCircle(if (reached) lit.opacity(if (parchment) 0.9f else 1f) else if (parchment) Color.White.opacity(0.5f) else Color.Black.opacity(0.35f))
                        drawCircle(if (parchment) ProvInk.opacity(0.25f) else Color.White.opacity(0.3f), style = Stroke(1.dp.toPx()),
                            radius = this.size.minDimension / 2 - 0.5.dp.toPx())
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    LuText("$i", luFont(dot * 0.55f, FontWeight.Black).mono(),
                        if (reached) colorHex(Lu.inkDark) else if (parchment) ProvInk.opacity(0.55f) else colorHex(Lu.ink).opacity(0.7f), maxLines = 1)
                }
            }
        }
        if (showMarker && level >= 1) {
            val onLaurel = Medal.at(level, goal)
            Box(
                Modifier
                    .positionByX({ x(1) + (markerX.value - 1) * step }, midY)
                    .size(marker.dp)
                    .graphicsLayer {
                        val s = 1f + 0.35f * bounce.value
                        scaleX = s; scaleY = s
                    },
                contentAlignment = Alignment.Center,
            ) {
                // The glow (the SwiftUI shadow): a soft gold disc that swells with the bounce.
                // (`.shadow(color: gold.opacity(bounce ? 0.95 : 0.45), radius: bounce ? 12 : 5)`: a halo
                // just past the disc's edge, wider and brighter at the bounce.)
                Canvas(Modifier.requiredSize((marker + 2 * 14f).dp)) {
                    val b = bounce.value
                    val k = density
                    val edge = marker / 2 * k
                    val r = edge + (5f + 7f * b) * k
                    drawCircle(Brush.radialGradient(
                        0f to colorHex(Lu.gold).opacity(0.45f + 0.5f * b), (edge / r) to colorHex(Lu.gold).opacity((0.45f + 0.5f * b) * 0.7f),
                        1f to Color.Transparent, radius = r), radius = r)
                }
                if (onLaurel != null) {
                    LaurelMedal(onLaurel, true, Modifier.graphicsLayer { scaleX = 1.15f; scaleY = 1.15f }, size = marker * 0.78f)
                }
                val dsz = if (onLaurel == null) marker else marker * 0.78f
                Box(Modifier.size(dsz.dp).drawBehind {
                    drawCircle(Brush.verticalGradient(listOf(colorHex(0xfff1b8), colorHex(Lu.gold), colorHex(0xd08a1e))))
                    drawCircle(Color.White.opacity(0.85f), radius = size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
                }, contentAlignment = Alignment.Center) {
                    LuText("$level", luFont(marker * (if (onLaurel == null) 0.5f else 0.42f), FontWeight.Black).mono(),
                        colorHex(Lu.inkDark), maxLines = 1, minimumScaleFactor = 0.5f)
                }
            }
        }
    }
}

/** Centres the view at (x(), y) points, x read at placement (an animated marker). */
private fun Modifier.positionByX(x: () -> Float, y: Float): Modifier = layerPosition { Offset(x(), y) }

// MARK: HUD pieces

/** The HUD's right-hand pill: the hearts (or, on level 1, "Practice") over the run's coin purse. */
@Composable
fun StatusPill(hearts: Int, maxHearts: Int, showHearts: Boolean, practice: Boolean, den: Int, pulse: Int,
               modifier: Modifier = Modifier, streak: Int = 0, onPurse: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null) {
    Column(
        modifier.widthIn(min = 64.dp).heightIn(min = 46.dp).luGlass(14.dp).padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        if (showHearts) {
            if (practice) {
                Row(Modifier.height(17.dp).semantics { contentDescription = "Practice: mistakes are free on level 1" },
                    horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Symbol("leaf.fill", 11f, colorHex(Lu.mint), weight = FontWeight.Bold)
                    LuText("PRACTICE", luFont(11f, Heavy).tracking(0.3f), colorHex(Lu.ink), maxLines = 1, minimumScaleFactor = 0.9f)
                }
            } else {
                Row(Modifier.height(17.dp).semantics { contentDescription = "$hearts hearts" },
                    horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    for (i in 0 until maxHearts) {
                        val on = i < hearts
                        val k by animateFloatAsState(if (on) 1f else 0.85f, swiftSpring(0.3, 0.5), label = "heart")
                        Symbol(if (on) "heart.fill" else "heart", 14f, if (on) colorHex(Lu.coral) else Color.White.opacity(0.45f),
                            Modifier.graphicsLayer { scaleX = k; scaleY = k }, weight = FontWeight.Bold)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
            CoinPurse(den, pulse = pulse, compact = showHearts, onPurse = onPurse)
            AnimatedVisibility(
                visible = streak >= 3,
                enter = fadeIn(swiftSpring(0.3, 0.6)) + androidx.compose.animation.scaleIn(swiftSpring(0.3, 0.6), 0.3f,
                    androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)),
                exit = fadeOut(swiftSpring(0.3, 0.6)) + androidx.compose.animation.scaleOut(swiftSpring(0.3, 0.6), 0.3f,
                    androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)),
            ) {
                val last = remember { intArrayOf(3) }
                if (streak >= 3) last[0] = streak
                StreakFlame(last[0])
            }
        }
    }
}

/** The run's denarii: a coin purse the earnings fly into. Reports its coin's frame (shell dp). */
@Composable
fun CoinPurse(den: Int, modifier: Modifier = Modifier, pulse: Int = 0, compact: Boolean = false,
              onPurse: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null) {
    val pop = remember { Animatable(0f) }
    val first = remember { intArrayOf(pulse) }
    LaunchedEffect(pulse) {
        if (first[0] == pulse) return@LaunchedEffect
        first[0] = pulse
        launch { pop.animateTo(1f, swiftSpring(0.2, 0.4)) }
        delay(180)
        pop.animateTo(0f, swiftSpring(0.3, 0.6))
    }
    Row(modifier.semantics { contentDescription = "$den denarii this game" },
        horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp), verticalAlignment = Alignment.CenterVertically) {
        val s = if (compact) 18f else 24f
        LudusImage("CoinSilver", Modifier
            .size(s.dp)
            .then(if (onPurse != null) Modifier.shellFrame(onPurse) else Modifier)
            .graphicsLayer { val k = 1f + 0.45f * pop.value; scaleX = k; scaleY = k })
        LuText("$den", luFont(if (compact) 16f else 19f).mono(), colorHex(Lu.ink), Modifier.widthIn(min = 18.dp),
            maxLines = 1, minimumScaleFactor = 0.6f, align = TextAlign.Center)
    }
}

/** A coin flying from the play area into the purse (an arc up and over), drawn from `from` to `to`. */
data class FlyingCoin(val id: Long, val from: Offset, val delay: Double)

@Composable
fun CoinSprite(coin: FlyingCoin, to: Offset) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, easeIn(CoinSpriteFlight, delay = coin.delay)) }
    LudusImage("CoinSilver", Modifier
        .layerPosition {
            val v = t.value
            Offset(coin.from.x + (to.x - coin.from.x) * v,
                coin.from.y + (to.y - coin.from.y) * v - kotlin.math.sin(v * Math.PI.toFloat()) * 60f)
        }
        .size(26.dp)
        .graphicsLayer {
            val v = t.value
            val s = 1.2f - 0.45f * v
            scaleX = s; scaleY = s
            alpha = if (v < 0.98f) 1f else 0f
        })
}

const val CoinSpriteFlight = 0.55

/** "?" — replays how to play (pauses the run and reads it aloud). */
@Composable
fun HelpButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.size(44.dp).luGlass(12.dp).tap("How to play", onClick = onClick).testTag("help"), contentAlignment = Alignment.Center) {
        Symbol("questionmark", 19f, colorHex(Lu.inkDim), weight = Heavy)
    }
}

/** At level 1 a miss costs nothing: this sits where the hearts will. */
@Composable
fun PracticeBadge(modifier: Modifier = Modifier) {
    Column(modifier.height(46.dp).luGlass(14.dp).padding(horizontal = 9.dp).semantics { contentDescription = "Practice: mistakes are free on level 1" },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)) {
        Symbol("leaf.fill", 15f, colorHex(Lu.mint), weight = FontWeight.Bold)
        LuText("PRACTICE", luFont(11f, Heavy).tracking(0.6f), colorHex(Lu.ink))
    }
}

// MARK: How to play (picture steps, the one being read lit up)

@Composable
private fun HowToSteps(steps: List<HowTo>, modifier: Modifier = Modifier, lit: Int = -1, big: Boolean = true) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(if (big) 10.dp else 8.dp)) {
        steps.forEachIndexed { i, h ->
            val on = i == lit
            val k by animateFloatAsState(if (on) 1.03f else 1f, swiftSpring(0.3, 0.7), label = "step")
            val a by animateFloatAsState(if (on) 1f else 0f, swiftSpring(0.3, 0.7), label = "stepLit")
            Row(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer { scaleX = k; scaleY = k }
                    .drawBehind {
                        val r = CornerRadius(16.dp.toPx())
                        drawRoundRect(colorHex(Lu.gold).opacity(0.18f * a), cornerRadius = r)
                        if (a > 0) drawRoundRect(colorHex(Lu.gold).opacity(0.9f * a), cornerRadius = r, style = Stroke(2.dp.toPx()))
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                val d = if (big) 54f else 44f
                Box(Modifier.size(d.dp).drawBehind { drawCircle(Color.White.opacity(if (on) 0.22f else 0.1f)) }, contentAlignment = Alignment.Center) {
                    if (h.icon == "🎼") ScoreEmoji(if (big) 32f else 26f) else LuText(h.icon, sysFont(if (big) 32f else 26f))
                }
                LuText(h.text, luFont(if (big) 19f else 17f, FontWeight.Bold), colorHex(Lu.ink), Modifier.weight(1f))
                // iOS's `Spacer(minLength: 0)` after the text is a child of the spaced HStack: the
                // text ends 14 pt short of the row's edge, so it wraps where iOS wraps.
                Spacer(Modifier.width(0.dp))
            }
        }
    }
}

/** The 🔊 that reads a card again. */
@Composable
private fun SayAgainButton(onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).drawBehind {
            drawCircle(colorHex(Lu.gold))
            drawCircle(colorHex(Lu.goldLine), radius = size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
        }.tap("Say it again", onClick = onClick).testTag("sayAgain"),
        contentAlignment = Alignment.Center,
    ) {
        Symbol("speaker.wave.2.fill", 18f, colorHex(Lu.inkDark), weight = FontWeight.Bold)
    }
}

/** What to aim for next, in words (the path shows it in pictures). */
fun nextGoalLine(best: Int, goal: GameGoal): String = when (LudusProgress.medal(best, goal)) {
    Medal.none -> "Reach ${goal.won} to win!"
    Medal.bronze -> "Reach ${goal.silver} for silver!"
    Medal.silver -> "Reach ${goal.gold} for gold!"
    Medal.gold -> "Every laurel won!"
}

fun spokenGoal(best: Int, goal: GameGoal): String = when (LudusProgress.medal(best, goal)) {
    Medal.none -> "Reach level ${goal.won} to win!"
    Medal.bronze -> "Reach level ${goal.silver} for the silver laurel!"
    Medal.silver -> "Reach level ${goal.gold} for the gold laurel!"
    Medal.gold -> "You have every laurel. Play for fun!"
}

// MARK: Intro

/**
 * Before a run. FULL (first two plays): the how-to as big picture steps, read aloud one by one,
 * the laurel path with what wins, where to start, PLAY. QUICK (later): "where do you start?".
 */
@Composable
fun ArcadeIntroView(
    spec: GameSpec,
    model: ArcadeModel,
    full: Boolean,
    landscape: Boolean = false,
    onClose: () -> Unit,
    onHelp: () -> Unit,
    onStart: (Int) -> Unit,
) {
    var lit by remember { mutableIntStateOf(-1) }
    val shown = remember { Animatable(0f) }
    val best = LudusProgress.maxLevel(model.key)
    fun speak() {
        if (full) {
            val lines = listOf("${spec.title}!") + spec.howTo.map { it.text } + listOf(spokenGoal(best, model.goal))
            ShellVoice.sayLines(lines) { i -> lit = if (i >= 1 && i <= spec.howTo.size) i - 1 else -1 }
        } else {
            ShellVoice.say("${spec.title}! Where do you want to start?")
        }
    }
    LaunchedEffect(Unit) {
        launch { shown.animateTo(1f, swiftSpring(0.5, 0.8)) }
        delay(450)
        speak()
    }
    val firstFull = remember { booleanArrayOf(full) }
    LaunchedEffect(full) {
        if (firstFull[0] == full) return@LaunchedEffect
        firstFull[0] = full
        speak()
    }

    @Composable
    fun title(icon: Float, size: Float) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GameEmblem(spec.icon, icon, Modifier.graphicsLayer { val s = 0.4f + 0.6f * shown.value; scaleX = s; scaleY = s })
            val d = LocalDensity.current.density
            LuText(spec.title, luSerif(size, FontWeight.Black).shadow(Color.Black.opacity(0.4f), 0f, 0f, 2f, d), colorHex(Lu.ink),
                maxLines = 2, minimumScaleFactor = 0.6f, align = TextAlign.Center)
        }
    }

    @Composable
    fun goalPanel() {
        Column(Modifier.luGlass(18.dp).padding(vertical = 12.dp, horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LaurelPath(model.goal, 0, Modifier.padding(horizontal = 6.dp), best = best, style = LaurelPathStyle.card, showMarker = false)
            LuText(nextGoalLine(best, model.goal), luFont(17f, Heavy), colorHex(Lu.gold))
        }
    }

    @Composable
    fun startRow() {
        val choices = model.startChoices
        if (choices.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                LuText("Start at", luFont(15f, Heavy), colorHex(Lu.inkDim))
                for (lv in choices) {
                    StartStone(lv, model.goal, 50f, model.startLevel == lv) { Sfx.play(SfxKind.tick); model.startLevel = lv }
                }
            }
        }
    }

    @Composable
    fun playButton() {
        PlayDisc(size = 76f, modifier = Modifier.testTag("intro.play")) { onStart(model.startLevel) }
    }

    Box(Modifier.fillMaxSize().bleedFill(Color.Black.opacity(0.35f))) {
        if (full) {
            if (landscape) {
                Column(Modifier.fillMaxSize().padding(start = 28.dp, end = 28.dp, top = 8.dp, bottom = 16.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        LudusCloseButton(onClick = onClose)
                        Spacer(Modifier.weight(1f))
                        SayAgainButton { speak() }
                    }
                    Row(Modifier.fillMaxWidth().weight(1f).align(Alignment.CenterHorizontally).widthIn(max = 1000.dp),
                        horizontalArrangement = Arrangement.spacedBy(36.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            title(96f, 42f)
                            goalPanel()
                        }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            HowToSteps(spec.howTo, Modifier.luGlass(18.dp).padding(14.dp), lit)
                            startRow()
                            playButton()
                        }
                    }
                }
            } else {
                // SwiftUI's VStack(spacing: 14) { bar; Spacer; title; steps; goal; start; Spacer; play }: when
                // it's short of height, the title (lineLimit 2, minimumScaleFactor 0.6) is what gives —
                // it shrinks, to one line if need be — so the title gets only the height the rest leaves.
                IntroStack(Modifier.fillMaxSize().padding(start = 18.dp, end = 18.dp, top = 4.dp), gap = 14f) {
                    Row(Modifier.fillMaxWidth()) {
                        LudusCloseButton(onClick = onClose)
                        Spacer(Modifier.weight(1f))
                        SayAgainButton { speak() }
                    }
                    Box(contentAlignment = Alignment.Center) { title(64f, 32f) }
                    HowToSteps(spec.howTo, Modifier.luGlass(18.dp).padding(12.dp), lit)
                    Box(contentAlignment = Alignment.Center) { goalPanel() }
                    Box(contentAlignment = Alignment.Center) { startRow() }
                    Box(Modifier.padding(bottom = 8.dp)) { playButton() }
                }
            }
        } else {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(top = 4.dp)) {
                    LudusCloseButton(onClick = onClose)
                    Spacer(Modifier.weight(1f))
                    HelpButton(onClick = onHelp)
                }
                Spacer(Modifier.weight(1f))
                // The card's stacked lines on iOS's line box (as the game-over card): ~4 % taller otherwise.
                androidx.compose.runtime.CompositionLocalProvider(com.timpsonlyceum.ludus.core.LocalIosLineBox provides true) {
                Column(
                    Modifier
                        .padding(horizontal = 18.dp)
                        .graphicsLayer { val s = 0.92f + 0.08f * shown.value; scaleX = s; scaleY = s; alpha = shown.value.coerceIn(0f, 1f) }
                        .luGlass(24.dp)
                        .padding(vertical = 22.dp, horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    title(64f, 30f)
                    LuText("Where do you start?", luFont(18f, Heavy), colorHex(Lu.inkDim))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        for (lv in model.startChoices) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                StartStone(lv, model.goal, 74f, false) { model.startLevel = lv; onStart(lv) }
                                LuText(if (lv == 1) "From the start" else "Skip ahead", luFont(13f, Heavy), colorHex(Lu.inkDim), maxLines = 1)
                            }
                        }
                    }
                }
                }
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** A level you can start a run at: a plain stone for 1, its laurel's wreath for later starts. */
@Composable
private fun StartStone(level: Int, goal: GameGoal, size: Float, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size.dp)
            .pressDip("Start at level $level", onClick = onClick)
            .testTag("start.$level")
            .drawBehind {
                drawCircle(if (selected) colorHex(Lu.gold) else Color.Black.opacity(0.4f))
                val w = (if (selected) 3f else 1.5f) * density
                drawCircle(Color.White.opacity(if (selected) 0.9f else 0.3f), radius = this.size.minDimension / 2 - w / 2, style = Stroke(w))
            },
        contentAlignment = Alignment.Center,
    ) {
        val m = Medal.at(level, goal)
        if (m != null) {
            LaurelMedal(m, true, size = size * 0.52f)
            Box(Modifier.offset(y = (-size * 0.02f).dp).size((size * 0.4f).dp).drawBehind { drawCircle(colorHex(m.hex)) })
            LuText("$level", luFont(size * 0.26f, FontWeight.Black).mono(), colorHex(Lu.inkDark), Modifier.offset(y = (-size * 0.02f).dp))
        } else {
            LuText("$level", luFont(size * 0.36f, FontWeight.Black).mono(), colorHex(if (selected) Lu.inkDark else Lu.ink))
        }
    }
}

/** The big round ▶. */
@Composable
fun PlayDisc(modifier: Modifier = Modifier, size: Float = 76f, label: String = "Play", enabled: Boolean = true, onClick: () -> Unit) {
    Column(modifier.pressDip(label, enabled = enabled, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            Modifier
                .size(size.dp)
                .dropShadow(CircleShape, Color.Black.opacity(0.35f), 8.dp, y = 5.dp)
                .drawBehind {
                    drawCircle(Brush.verticalGradient(listOf(colorHex(Lu.gold), colorHex(Lu.tangerine))))
                    drawCircle(Color.White.opacity(0.6f), radius = this.size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
                },
            contentAlignment = Alignment.Center,
        ) {
            Symbol("play.fill", size * 0.4f, colorHex(0x3a2708), Modifier.offset(x = (size * 0.04f).dp), weight = FontWeight.Black)
        }
        LuText(label, luFont(15f, Heavy), colorHex(Lu.ink))
    }
}

/**
 * The portrait intro card's column (children: bar, title, steps, goal, start row, play), laid out as
 * SwiftUI's VStack with a Spacer before the title and one before PLAY: every child but the title is
 * measured first, the title gets the height left (so it shrinks rather than pushing the rest off), and
 * the spare height is split between the two spacers. An empty child (no start row) takes no gap.
 */
@Composable
private fun IntroStack(modifier: Modifier, gap: Float, content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content, modifier) { ms, c ->
        val g = (gap * density).toInt()
        val loose = c.copy(minWidth = 0, minHeight = 0)
        val p = arrayOfNulls<androidx.compose.ui.layout.Placeable>(ms.size)
        for (i in ms.indices) if (i != 1) p[i] = ms[i].measure(loose)
        fun gaps(): Int {
            // spacing between the visible children and the two spacers (bar | sp | title … start | sp | play)
            val visible = p.indices.count { it == 1 || (p[it]?.height ?: 0) > 0 }
            return (visible + 2 - 1) * g
        }
        val fixed = p.indices.filter { it != 1 }.sumOf { p[it]!!.height }
        val titleMax = (c.maxHeight - fixed - gaps()).coerceAtLeast(0)
        p[1] = ms[1].measure(loose.copy(maxHeight = titleMax))
        val free = (c.maxHeight - fixed - p[1]!!.height - gaps()).coerceAtLeast(0)
        layout(c.maxWidth, c.maxHeight) {
            var y = 0
            fun put(i: Int) {
                val q = p[i]!!
                q.place((c.maxWidth - q.width) / 2, y)
                y += q.height + g
            }
            put(0)
            y += free / 2 + g          // the first spacer
            for (i in 1..4) if (i == 1 || p[i]!!.height > 0) put(i)
            y += free - free / 2 + g   // the second spacer
            put(5)
        }
    }
}

// MARK: 3-2-1

@Composable
fun CountdownView(n: Int, beat: Int = 0, onClose: () -> Unit, onHelp: () -> Unit) {
    Box(Modifier.fillMaxSize().bleedFill(Color.Black.opacity(0.28f)), contentAlignment = Alignment.Center) {
        Row(Modifier.align(Alignment.TopStart).fillMaxWidth().padding(horizontal = 10.dp).padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LudusCloseButton(onClick = onClose)
            HelpButton(onClick = onHelp)
        }
        androidx.compose.animation.AnimatedContent(
            targetState = n,
            transitionSpec = {
                (fadeIn(swiftSpring(0.3, 0.6)) + androidx.compose.animation.scaleIn(swiftSpring(0.3, 0.6), 1.8f)) togetherWith
                    (fadeOut(swiftSpring(0.3, 0.6)) + androidx.compose.animation.scaleOut(swiftSpring(0.3, 0.6), 1.8f)) using
                    androidx.compose.animation.SizeTransform(clip = false)   // "1" → "Go!": never cut the wider word mid-grow
            },
            label = "countdown",
        ) { v ->
            val d = LocalDensity.current.density
            LuText(
                if (v == 0) "Go!" else "$v",
                luFont(if (v == 0) 110f else 150f, FontWeight.Black).mono()
                    .copy(brush = Brush.verticalGradient(listOf(Color.White, colorHex(Lu.gold), colorHex(Lu.tangerine))))
                    .shadow(Color.Black.opacity(0.5f), 0f, 0f, 5f, d),
                modifier = Modifier.testTag("countdown"), maxLines = 1,
            )
        }
        if (beat >= 3) {
            val shape = RoundedCornerShape(50)
            Row(
                Modifier
                    .offset(y = 130.dp)
                    .dropShadow(shape, Color.Black.opacity(0.4f), 6.dp, y = 3.dp)
                    .drawBehind {
                        drawRoundRect(Brush.verticalGradient(listOf(colorHex(Lu.tangerine), colorHex(Lu.coral))), cornerRadius = CornerRadius(size.height / 2))
                        drawRoundRect(colorHex(Lu.gold), cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.5.dp.toPx()))
                    }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .semantics { contentDescription = "Beat your streak of $beat" },
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                LuText("🔥", sysFont(22f))
                LuText("Beat ×$beat", luFont(22f, FontWeight.Black).mono(), Color.White)
            }
        }
    }
}

// MARK: The laurel moment (mid-run)

/** A laurel just won: play stands still, the wreath drops in, the voice says it, one big button. */
@Composable
fun LaurelMoment(spec: GameSpec, medal: Medal, goal: GameGoal, maxWidth: Float, onContinue: () -> Unit) {
    val drop = remember { Animatable(0f) }
    var ready by remember { mutableStateOf(false) }
    val headline = when (medal) {
        Medal.bronze -> "You won ${spec.inSentence}!"
        Medal.silver -> "Silver laurel!"
        else -> "Gold laurel!"
    }
    val next: Pair<Medal, Int>? = when (medal) {
        Medal.bronze -> Medal.silver to goal.silver
        Medal.silver -> Medal.gold to goal.gold
        else -> null
    }
    val spoken = when (medal) {
        Medal.bronze -> "Bronze laurel! You won ${spec.inSentence}! Keep going for silver!"
        Medal.silver -> "Silver laurel! Keep going for gold!"
        else -> "Gold laurel! You mastered ${spec.inSentence}!"
    }
    LaunchedEffect(Unit) {
        launch { delay(50); drop.animateTo(1f, swiftSpring(0.45, 0.55)) }
        launch { delay(350); Haptics.success() }
        // The button wakes a beat later (faint till then), so an excited tap can't skip the moment.
        launch { delay(1100); ready = true }
        delay(400)
        ShellVoice.say(spoken)
    }
    val readyA by animateFloatAsState(if (ready) 1f else 0.35f, easeOut(0.35), label = "ready")
    // The card's stacked lines on iOS's line box (as the game-over card): ~3 % taller otherwise.
    androidx.compose.runtime.CompositionLocalProvider(com.timpsonlyceum.ludus.core.LocalIosLineBox provides true) {
    Box(Modifier.fillMaxSize().bleedFill(Color.Black.opacity(0.45f)), contentAlignment = Alignment.Center) {
        LeafFall(medal.hex)
        Column(
            Modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = maxWidth.dp).fillMaxWidth()   // SwiftUI .frame(maxWidth:) fills up to it
                .shellPanel()
                .padding(vertical = 20.dp, horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.height(104.dp), contentAlignment = Alignment.Center) {
                LaurelMedal(medal, true, Modifier.graphicsLayer {
                    val v = drop.value
                    val s = 0.35f + 0.65f * v
                    scaleX = s; scaleY = s
                    rotationZ = -25f * (1 - v)
                    alpha = (0.2f + 0.8f * v).coerceIn(0f, 1f)
                    // fade without an offscreen layer: that layer is the medal's box, and would cut its glow square
                    compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                }, size = 96f)
            }
            LuText(medal.title.uppercase(), luFont(14f, Heavy).tracking(3f), colorHex(medal.hex))
            LuText(headline, luSerif(32f, FontWeight.Black), colorHex(Lu.ink), maxLines = 2, minimumScaleFactor = 0.6f, align = TextAlign.Center)
            if (next != null) {
                Row(
                    Modifier.drawBehind { drawRoundRect(Color.Black.opacity(0.3f), cornerRadius = CornerRadius(size.height / 2)) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    LuText("Keep going for", luFont(16f, Heavy), colorHex(Lu.inkDim))
                    LaurelMedal(next.first, true, size = 22f)
                    LuText("at ${next.second}", luFont(16f, Heavy), colorHex(next.first.hex))
                }
            }
            PlayDisc(Modifier.padding(top = 6.dp).graphicsLayer { alpha = readyA }.testTag("laurel.continue"),
                size = 72f, label = "Keep going", enabled = ready, onClick = onContinue)
        }
    }
    }
}

/** Laurel leaves drifting down (26 of them, one Canvas). */
@Composable
private fun LeafFall(hex: Int) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(3.6f, tween(3600, easing = LinearEasing)) }
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        val k = density
        val w = size.width
        val h = size.height
        val now = t.value
        for (i in 0 until 26) {
            val dur = 2.4f + ((i * 13) % 10) / 8f
            val u = (now / dur).coerceIn(0f, 1f)
            val e = easeInCurve(u)
            val x = ((i * 37) % 100) / 100f * w
            val y0 = (-40f - (i * 29) % 300) * k
            val y1 = h + 40f * k
            val y = y0 + (y1 - y0) * e
            val spin = ((i * 53) % 360).toFloat()
            val pt = (14 + (i * 7) % 14).toFloat()
            val name = if (i % 2 == 0) "leaf.fill" else "laurel.leading"
            val box = symbolBox(name, pt * k)
            val color = colorHex(if (i % 3 == 0) Lu.gold else hex)
            rotate(spin + 220f * e, Offset(x, y)) {
                translateBy(x - box.width / 2, y - box.height / 2) { drawSymbolIn(name, color, FontWeight.Bold, box) }
            }
        }
    }
}

private fun easeInCurve(u: Float): Float {
    // CubicBezier(0.42, 0, 1, 1) — SwiftUI .easeIn.
    return androidx.compose.animation.core.CubicBezierEasing(0.42f, 0f, 1f, 1f).transform(u)
}

private inline fun androidx.compose.ui.graphics.drawscope.DrawScope.translateBy(x: Float, y: Float, block: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) =
    translate(x, y, block)

/** The card surface the pause, laurel and game-over cards share (`ShellPanel`): smoked glass made
 *  dark enough to read on any scene. Put it before the card's padding. */
@Composable
fun Modifier.shellPanel(): Modifier {
    val blurred = com.timpsonlyceum.ludus.core.backdropActive()
    return this
    .dropShadow(RoundedCornerShape(28.dp), Color.Black.opacity(0.45f), 18.dp, y = 8.dp)
    .backdropBlur(28.dp)
    .drawBehind {
        val r = CornerRadius(28.dp.toPx())
        drawRoundRect(com.timpsonlyceum.ludus.core.GlassMaterial, cornerRadius = r)
        // iOS: ultraThinMaterial (a blur: nothing behind stays legible) + ground at 0.78. Where there is no
        // backdrop blur (before Android 12) the ground goes on at 0.9: no crisp text behind.
        drawRoundRect(colorHex(Lu.ground).opacity(if (blurred) 0.78f else 0.9f), cornerRadius = r)
        val w = 1.5.dp.toPx()
        drawRoundRect(colorHex(Lu.goldLine), Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(r.x - w / 2), style = Stroke(w))
    }
}

// MARK: Game over

/**
 * After a run — a celebration, not a ledger: the path climbs from where the run started to how far
 * it got, the coins count into the purse, the economy's goal (if any), and three big picture buttons.
 */
@Composable
fun ArcadeOverView(
    spec: GameSpec,
    result: ArcadeResult,
    goal: GameGoal,
    maxWidth: Float,
    nextStart: Int?,
    onAgain: () -> Unit,
    onSkip: (Int) -> Unit,
    onClose: () -> Unit,
) {
    var shownLevel by remember { mutableIntStateOf(result.startLevel) }
    var shownCoins by remember { mutableIntStateOf(0) }
    val pop = remember { Animatable(0f) }
    /** A laurel won this run that already had its own moment mid-run: lead with the coins. */
    val celebrated = result.newMedal && !result.freshMedal
    val headline = when {
        result.freshMedal -> if (result.medalAfter == Medal.bronze) "You won ${spec.inSentence}!" else result.medalAfter.title + "!"
        result.newBestLevel -> "New best: level ${result.level}!"
        result.level > result.startLevel -> "You climbed to ${result.level}!"
        else -> "Good try!"
    }
    val spoken: String = run {
        if (celebrated) return@run if (result.den > 0) "You got ${result.den} coin${if (result.den == 1) "" else "s"}!" else "Well played!"
        var s = when {
            result.freshMedal -> if (result.medalAfter == Medal.bronze) "Bronze laurel! You won ${spec.inSentence}!" else "${result.medalAfter.title}!"
            result.newBestLevel -> "New best! You reached level ${result.level}!"
            else -> "You reached level ${result.level}."
        }
        if (result.den > 0) s += " You got ${result.den} coin${if (result.den == 1) "" else "s"}."
        s += " " + spokenGoal(result.bestAfter, goal)
        s
    }
    LaunchedEffect(Unit) {
        // Claim the voice now, so a follow-up queued by the goal widget waits for the summary.
        val ticket = ShellVoice.expectLine()
        launch { delay(150); pop.animateTo(1f, swiftSpring(0.5, 0.55)) }
        shownLevel = result.startLevel
        val steps = maxOf(0, result.level - result.startLevel)
        for (i in 0 until steps) {
            Main.after(0.45 + i * 0.3) {
                shownLevel = result.startLevel + i + 1
                Sfx.play(SfxKind.correct(i + 1), 0.6f)
            }
        }
        val coinStart = if (celebrated) 0.35 else 0.5 + steps * 0.3
        val ticks = minOf(result.den, 20)
        for (k in 0 until ticks) {
            Main.after(coinStart + k * 0.05) {
                shownCoins = if (k == ticks - 1) result.den else result.den * (k + 1) / ticks
                if (k % 4 == 0) Sfx.play(SfxKind.coin, 0.35f)
            }
        }
        // (Silent if anything spoke or stopped meanwhile — e.g. "Again" tapped at once.)
        Main.after(0.6) { ShellVoice.sayExpected(spoken, ticket) }
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        // Gone ("Again", "Back"): a line queued to follow the summary is moot.
        onDispose { ShellVoice.cancelAfterCurrent() }
    }

    @Composable
    fun coinRow(big: Boolean) {
        Row(
            Modifier.semantics {
                contentDescription = if (result.bestStreak >= 3) "${result.den} denarii, best streak ${result.bestStreak}" else "${result.den} denarii"
            },
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            val s = if (big) 52f else 36f
            LudusImage("CoinSilver", Modifier.size(s.dp).graphicsLayer {
                var k = if (shownCoins > 0 && shownCoins == result.den) 1.1f else 1f
                if (big) k *= 0.4f + 0.6f * pop.value
                scaleX = k; scaleY = k
            })
            LuText("+$shownCoins", luFont(if (big) 50f else 34f).mono(), colorHex(Lu.ink), maxLines = 1)
            if (result.bestStreak >= 3) {
                val shape = RoundedCornerShape(50)
                Column(
                    Modifier
                        .padding(start = 6.dp)
                        .graphicsLayer { val k = 0.5f + 0.5f * pop.value; scaleX = k; scaleY = k }
                        .drawBehind {
                            drawRoundRect(Brush.verticalGradient(listOf(colorHex(Lu.tangerine), colorHex(Lu.coral))), cornerRadius = CornerRadius(size.height / 2))
                            drawRoundRect(colorHex(Lu.gold).opacity(0.8f), cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.dp.toPx()))
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    LuText("🔥 ×${result.bestStreak}", luFont(if (big) 22f else 18f, FontWeight.Black).mono(), Color.White, maxLines = 1)
                    LuText("best streak", luFont(12f, Heavy).tracking(0.3f), Color.White.opacity(0.9f), maxLines = 1)
                }
                @Suppress("UNUSED_VARIABLE") val unused = shape
            }
        }
    }

    @Composable
    fun pathPanel() {
        Column(
            Modifier.drawBehind { drawRoundRect(Color.Black.opacity(0.25f), cornerRadius = CornerRadius(18.dp.toPx())) }.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LaurelPath(goal, maxOf(1, shownLevel), best = result.bestAfter, style = LaurelPathStyle.card)
            LuText(nextGoalLine(result.bestAfter, goal), luFont(16f, Heavy), colorHex(Lu.gold))
        }
    }

    // Every line of the card (and the economy's goal row inside it) on iOS's line box: the stacked
    // text otherwise stands ~0.17 em taller per block and the card ran ~3 % taller than on iOS.
    androidx.compose.runtime.CompositionLocalProvider(com.timpsonlyceum.ludus.core.LocalIosLineBox provides true) {
    Box(Modifier.fillMaxSize().bleedFill(Color.Black.opacity(0.42f)), contentAlignment = Alignment.Center) {
        if (result.freshMedal) LeafFall(result.medalAfter.hex)
        Column(
            Modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = maxWidth.dp).fillMaxWidth()   // SwiftUI .frame(maxWidth:) fills up to it
                .shellPanel()
                .padding(vertical = 22.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (celebrated) {
                // The laurel had its own moment: a heading still says how the run went.
                LuText(headline, luSerif(26f, FontWeight.Black), colorHex(Lu.ink), maxLines = 2, minimumScaleFactor = 0.6f, align = TextAlign.Center)
                coinRow(big = true)
                ArcadeHooks.goalView?.invoke(result)
                pathPanel()
            } else {
                when {
                    result.freshMedal -> LaurelMedal(result.medalAfter, true, Modifier.graphicsLayer {
                        val v = pop.value
                        val s = 0.3f + 0.7f * v
                        scaleX = s; scaleY = s
                        rotationZ = -25f * (1 - v)
                    }, size = 72f)
                    result.newBestLevel -> Symbol("star.fill", 46f, colorHex(Lu.gold), Modifier.graphicsLayer {
                        val s = 0.3f + 0.7f * pop.value
                        scaleX = s; scaleY = s
                    }, weight = FontWeight.Bold, glow = colorHex(Lu.gold).opacity(0.6f), glowRadius = 10f)
                    else -> GameEmblem(spec.icon, 52f, Modifier.graphicsLayer { val s = 0.5f + 0.5f * pop.value; scaleX = s; scaleY = s })
                }
                LuText(headline, luSerif(30f, FontWeight.Black), colorHex(Lu.ink), maxLines = 2, minimumScaleFactor = 0.6f, align = TextAlign.Center)
                if (!result.newMedal && result.outOfHearts) {
                    LuText("Out of hearts — one more go?", luFont(14f, FontWeight.Bold), colorHex(Lu.inkDim))
                }
                pathPanel()
                coinRow(big = false)
                ArcadeHooks.goalView?.invoke(result)
            }
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.Top) {
                OverButton("arrow.counterclockwise", "Again", true, Modifier.testTag("over.again"), onAgain)
                if (nextStart != null) OverButton("forward.end.fill", "Start at $nextStart", false, Modifier.testTag("over.skip")) { onSkip(nextStart) }
                OverButton("building.columns.fill", "Back", false, Modifier.testTag("over.back"), onClose)
            }
        }
    }
    }
}

/** A 64-pt picture button with a short word under it. */
@Composable
private fun OverButton(system: String, label: String, primary: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.pressDip(label, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier
                .size(64.dp)
                .dropShadow(CircleShape, Color.Black.opacity(0.3f), 6.dp, y = 4.dp)
                .drawBehind {
                    if (primary) drawCircle(Brush.verticalGradient(listOf(colorHex(Lu.gold), colorHex(Lu.tangerine))))
                    else drawCircle(Color.White.opacity(0.14f))
                    drawCircle(Color.White.opacity(if (primary) 0.6f else 0.3f), radius = size.minDimension / 2 - 0.75.dp.toPx(), style = Stroke(1.5.dp.toPx()))
                },
            contentAlignment = Alignment.Center,
        ) {
            Symbol(system, 26f, colorHex(if (primary) 0x3a2708 else Lu.ink), weight = FontWeight.Black)
        }
        LuText(label, luFont(14f, Heavy), colorHex(Lu.ink), maxLines = 1)
    }
}

// MARK: Pause

/** Mid-run pause (✕), or "?" (then it reads the how-to aloud). */
@Composable
fun ArcadePauseView(spec: GameSpec, model: ArcadeModel, maxWidth: Float, speakHowTo: Boolean, onResume: () -> Unit, onLeave: () -> Unit) {
    var lit by remember { mutableIntStateOf(-1) }
    fun speak() { ShellVoice.sayLines(spec.howTo.map { it.text }) { i -> lit = i } }
    LaunchedEffect(Unit) { if (speakHowTo) speak() }
    Box(Modifier.fillMaxSize().bleedFill(Color.Black.opacity(0.35f)), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = maxWidth.dp).fillMaxWidth()   // SwiftUI .frame(maxWidth:) fills up to it
                .shellPanel()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                GameEmblem(spec.icon, 36f)
                LuText(spec.title, luSerif(24f, FontWeight.Black), colorHex(Lu.ink), Modifier.weight(1f), maxLines = 2, minimumScaleFactor = 0.6f)
                Spacer(Modifier.width(0.dp))   // iOS's Spacer(minLength: 0): one more 12-pt gap
                SayAgainButton { speak() }
            }
            LaurelPath(model.goal, model.level, best = LudusProgress.maxLevel(model.key),
                progress = model.progress.toDouble() / maxOf(1, model.perLevel(model.level)), style = LaurelPathStyle.card)
            HowToSteps(spec.howTo, Modifier.drawBehind { drawRoundRect(Color.Black.opacity(0.25f), cornerRadius = CornerRadius(18.dp.toPx())) }
                .padding(10.dp), lit, big = false)
            LudusButton("Keep playing", Modifier.padding(top = 4.dp).testTag("pause.resume"), fullWidth = true) { ShellVoice.stop(); onResume() }
            Row(
                Modifier
                    .pressDip(onClick = onLeave)
                    .testTag("pause.leave")
                    .height(50.dp)
                    .drawBehind {
                        drawRoundRect(Color.White.opacity(0.12f), cornerRadius = CornerRadius(size.height / 2))
                        drawRoundRect(Color.White.opacity(0.3f), cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.5.dp.toPx()))
                    }
                    .padding(horizontal = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Symbol("building.columns.fill", 17f, colorHex(Lu.ink), weight = FontWeight.Bold)
                LuText("Leave", luFont(18f, Heavy), colorHex(Lu.ink))
                if (model.den > 0) {
                    LudusImage("CoinSilver", Modifier.size(20.dp))
                    LuText("+${model.den}", luFont(17f, Heavy).mono(), colorHex(Lu.ink))
                }
            }
        }
    }
}

/** Hooks other parts of the app plug into the shell. */
object ArcadeHooks {
    /** Drawn on the game-over card under the coins: what the child is saving up for. The economy
     *  (Album port) sets this at launch. Null = nothing. */
    var goalView: (@Composable (ArcadeResult) -> Unit)? = null
}
