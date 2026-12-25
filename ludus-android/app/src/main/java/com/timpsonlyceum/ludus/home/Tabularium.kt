package com.timpsonlyceum.ludus.home

import com.timpsonlyceum.ludus.core.ludusSafeInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.GameSpec
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusEconomy
import com.timpsonlyceum.ludus.core.LudusImage
import com.timpsonlyceum.ludus.core.LudusPace
import com.timpsonlyceum.ludus.core.LudusProfiles
import com.timpsonlyceum.ludus.core.LudusProgress
import com.timpsonlyceum.ludus.core.LudusSettings
import com.timpsonlyceum.ludus.core.LudusStore
import com.timpsonlyceum.ludus.core.LudusWorld
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.Medal
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luCinzel
import com.timpsonlyceum.ludus.core.luGaramond
import com.timpsonlyceum.ludus.core.luShade
import com.timpsonlyceum.ludus.core.ludusWorlds
import com.timpsonlyceum.ludus.core.mono
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.GameEmblem
import com.timpsonlyceum.ludus.kit.ShellVoice
import com.timpsonlyceum.ludus.nav.LudusNav
import com.timpsonlyceum.ludus.nav.Route
import kotlin.math.max
import kotlin.math.min

// MARK: - The Tabularium — the hall of records (TabulariumView.swift)
//
// Opened by tapping the rank on the home bar. One place to see how far you've come: the rank
// ladder (Tiro → Caesar) with how many aurei to the next rung, and the laurel wall — every world's
// games as wax emblems, ringed in the metal of the best laurel held, three pips each for the
// laurels still to win. Plus the sound switch and "Switch player".
//
// Sideways tablet: the ladder is a column on the left, the whole wall on the right, no scrolling.
// Upright (tablet and phone): the ladder sits above the wall.

private object Tb {
    val red = colorHex(0x8f2a1e)
    val redDeep = colorHex(0x5e1812)
    val gold = colorHex(0xd9a944)
    val parchment = colorHex(0xf4e7c9)
    val parchment2 = colorHex(0xe6d1a3)
    val ink = colorHex(0x3a2412)
    /** Laurel metals, tuned to read on parchment (the in-game silver is too pale here). */
    fun metal(m: Medal): Color = when (m) {
        Medal.none -> ink.opacity(0.18f)
        Medal.bronze -> colorHex(0xa8612a)
        Medal.silver -> colorHex(0x8a96a3)
        Medal.gold -> colorHex(0xc9910f)
    }
}

/** Laurels held across the arcade — counted ONE way everywhere: each bronze, silver and gold wreath
 *  is one laurel (so a game with gold holds three), out of three per game. */
internal val tabulariumLaurels: Pair<Int, Int>
    get() {
        val specs = ludusWorlds.flatMap { w -> w.games.filter { it.playable } }
        return specs.sumOf { it.medal.rawValue } to specs.size * 3
    }

/** One picture per rank, so a child who can't read the inscriptions still sees the climb. */
private val rankPictures = listOf("🌱", "🛡️", "⚔️", "🐎", "🦅", "🏛️", "👑")

/** Read the rank out on arrival (a pre-reader can't read the inscription). */
private fun announce() {
    val (held, _) = tabulariumLaurels
    val r = LudusEconomy.rank
    var s = "You are a ${r.name}! You have $held laurel${if (held == 1) "" else "s"}."
    if (held == 0) s = "You are a ${r.name}! Win a game to earn your first laurel."
    ShellVoice.say(s)
}

@Composable
fun TabulariumView(onClose: () -> Unit) {
    ludusSeedDemoLaurels()
    HideStatusBar()
    LaunchedEffect(Unit) { Main.after(0.5) { announce() } }
    DisposableEffect(Unit) { onDispose { ShellVoice.stop() } }
    BoxWithConstraints(Modifier
        .fillMaxSize()
        .testTag("tabularium")
        .drawBehind { drawRect(Brush.verticalGradient(listOf(Tb.red, Tb.redDeep))) }
        // iOS ScrollView: the content runs on under the home indicator (its bottom inset is padding
        // inside the scroll, not a clip ~30 pt above the gesture bar).
        .windowInsetsPadding(pageInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
        val w = maxWidth.value
        val h = maxHeight.value
        val wide = w >= 600
        val landscape = wide && w > h && w >= 900
        if (landscape) {
            Row(Modifier.fillMaxSize().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally)) {
                // The back button and sound switch stay put; the rest scrolls if it must.
                Column(Modifier.width(360.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TopBar(true, onClose)
                    Column(Modifier.verticalScroll(rememberScrollState()).windowInsetsPadding(ludusSafeInsets.only(WindowInsetsSides.Bottom)).padding(bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Ladder()
                        PlayerButton(true, onClose)
                        DuelButton(true)
                        RelaxedButton(true)
                    }
                }
                Column(Modifier.width((w - 360 - 3 * 28).dp).verticalScroll(rememberScrollState()).windowInsetsPadding(ludusSafeInsets.only(WindowInsetsSides.Bottom))) {
                    // SwiftUI's .frame(minHeight:) centres the wall in the column when it is shorter.
                    Box(Modifier.heightIn(min = (h - 24).dp), contentAlignment = Alignment.Center) { Wall(columns = 2, wide = true, emblem = 54f) }
                }
            }
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).windowInsetsPadding(ludusSafeInsets.only(WindowInsetsSides.Bottom)), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier
                    .then(if (wide) Modifier.widthIn(max = 640.dp) else Modifier)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 6.dp, bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    TopBar(wide, onClose)
                    Ladder()
                    RelaxedButton(wide)
                    Wall(columns = if (wide) 2 else 1, wide = wide, emblem = if (wide) 44f else 54f)
                    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PlayerButton(wide, onClose, Modifier.weight(1f, fill = false))
                        DuelButton(wide)
                    }
                }
            }
        }
    }
}

/** A capsule on the hall's red (`Capsule().fill(Tb.redDeep).overlay(Capsule().stroke(Tb.gold, lineWidth: 1.5))` + shadow). */
private fun Modifier.hallCapsule(): Modifier = this
    .dropShadow(RoundedCornerShape(50), Color.Black.opacity(0.3f), 4.dp, y = 2.dp)
    .drawBehind {
        drawRoundRect(Tb.redDeep, cornerRadius = CornerRadius(size.height / 2))
        drawRoundRect(Tb.gold, cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.5f * density))
    }

/** The two-player duel, from the hall too (not only on the Temple's page). */
@Composable
private fun DuelButton(wide: Boolean) {
    Row(Modifier
        .plaqueButton("Duel a friend", tag = "records.duel") { LudusNav.push(Route.Duel) }
        .heightIn(min = if (wide) 64.dp else 56.dp)
        .hallCapsule()
        .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        LuText("⚔️", sysFont(if (wide) 22f else 19f))
        LuText("Duel", luCinzel(if (wide) 17f else 15f), Tb.parchment)
    }
}

/** Relaxed timing, for this player: every timed game gives 1.5× the time (falls, walks, clocks). */
@Composable
private fun RelaxedButton(wide: Boolean) {
    var relaxed by remember { mutableStateOf(LudusPace.relaxed) }
    val knob by animateFloatAsState(if (relaxed) 1f else 0f, easeOut(0.15), label = "knob")
    Row(Modifier
        .widthIn(max = if (wide) 360.dp else 340.dp)
        .fillMaxWidth()
        .plaqueButton("Relaxed timing ${if (relaxed) "On" else "Off"}", tag = "records.relaxed") {
            relaxed = !relaxed; LudusPace.relaxed = relaxed
            Sfx.play(SfxKind.tick)
            ShellVoice.say(if (relaxed) "Relaxed timing is on. Timed games go slower." else "Relaxed timing is off.")
        }
        .heightIn(min = if (wide) 64.dp else 56.dp)
        .hallCapsule()
        .padding(start = 8.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        val d = if (wide) 48f else 40f
        Box(Modifier.size(d.dp).drawBehind {
            drawCircle(Tb.red)
            val sw = 2 * density
            drawCircle(Tb.gold, radius = size.minDimension / 2 - sw / 2, style = Stroke(sw))
        }, contentAlignment = Alignment.Center) {
            LuText(if (relaxed) "🐢" else "🐇", sysFont(if (wide) 26f else 23f))
        }
        Column(Modifier.weight(1f)) {
            LuText("Relaxed timing", luCinzel(if (wide) 19f else 16f), Tb.parchment, maxLines = 1, minimumScaleFactor = 0.8f)
            LuText(if (relaxed) "On — more time in timed games" else "Off — normal speed", luGaramond(if (wide) 17f else 15f, semibold = true),
                Tb.gold, maxLines = 1, minimumScaleFactor = 0.8f)
        }
        Spacer(Modifier.width(6.dp))   // iOS's Spacer(minLength: 6) in the spaced HStack
        // A switch picture: the knob sits right and gilds when it's on.
        Box(Modifier.size(46.dp, 26.dp).drawBehind {
            val k = density
            drawRoundRect(if (relaxed) Tb.gold else Tb.red, cornerRadius = CornerRadius(size.height / 2))
            drawRoundRect(Tb.gold, cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.5f * k))
            val r = 10 * k
            val x = 3 * k + r + knob * (size.width - 6 * k - 2 * r)
            drawCircle(Tb.parchment, r, Offset(x, size.height / 2))
        })
    }
}

@Composable
private fun TopBar(wide: Boolean, onClose: () -> Unit) {
    val d = if (wide) 54f else 46f
    var sound by remember { mutableStateOf(LudusSettings.sound) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        RoundButton(d, "Back to the map", "records.back", onClose) {
            Symbol("chevron.left", if (wide) 21f else 18f, Tb.gold, weight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.weight(1f).widthIn(min = 4.dp))
        Column(Modifier.padding(top = 2.dp).weight(10f, fill = false), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)) {
            LuText("TABULARIUM", luCinzel(if (wide) 30f else 26f).tracking(if (wide) 3f else 2.5f), Tb.parchment, maxLines = 1, minimumScaleFactor = 0.7f)
            LuText("The hall of records", luGaramond(if (wide) 18f else 16f, semibold = true), Tb.gold)
        }
        Spacer(Modifier.weight(1f).widthIn(min = 4.dp))
        RoundButton(d, if (sound) "Sound on" else "Sound off", "records.sound", {
            sound = !sound; LudusSettings.sound = sound
            if (sound) Sfx.play(SfxKind.tick)
        }) {
            Symbol(if (sound) "speaker.wave.2.fill" else "speaker.slash.fill", if (wide) 20f else 17f, Tb.gold, weight = FontWeight.Bold)
        }
    }
}

@Composable
private fun RoundButton(d: Float, label: String, tag: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier
        .size(d.dp)
        .plaqueButton(label, tag = tag, onClick = onClick)
        .drawBehind {
            drawCircle(Tb.redDeep)
            drawCircle(Tb.gold, style = Stroke(1.5f * density))
        }, contentAlignment = Alignment.Center) { content() }
}

/** Who's playing — tap to hand the tablet to someone else (or, with one child, to add a second). */
@Composable
private fun PlayerButton(wide: Boolean, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val p = LudusProfiles.current
    val d = if (wide) 48f else 40f
    // iOS: the plaque's Spacer stretches it to its 360 / 320-pt cap (the + at the far end), so it
    // spans the side column; hugging its words left it noticeably narrower than on the iPad.
    Row(modifier
        .widthIn(max = if (wide) 360.dp else 320.dp)
        .fillMaxWidth()
        .plaqueButton(p?.let { "${it.name}. Switch player" } ?: "Add a player", tag = "records.player") {
            // The picker is presented from the app root, so step out of this page first.
            onClose()
            Main.after(0.45) { LudusProfiles.showPicker = true }
        }
        .heightIn(min = if (wide) 64.dp else 56.dp)
        .hallCapsule()
        .padding(start = 8.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(d.dp).drawBehind {
            if (p != null) drawCircle(colorHex(LudusProfiles.waxes[p.wax % LudusProfiles.waxes.size]))
            else drawCircle(Tb.red)
            val sw = 2 * density
            drawCircle(Tb.gold, radius = size.minDimension / 2 - sw / 2, style = Stroke(sw))
        }, contentAlignment = Alignment.Center) {
            if (p != null) LuText(LudusProfiles.emblems[p.emblem % LudusProfiles.emblems.size], sysFont(d * 0.55f))
            else Symbol("person.fill.badge.plus", d * 0.42f, Tb.parchment, weight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f)) {
            LuText(p?.name ?: "Add a player", luCinzel(if (wide) 19f else 16f), Tb.parchment, maxLines = 1, minimumScaleFactor = 0.7f)
            LuText(if (p == null) "One save for each child" else "Switch player", luGaramond(if (wide) 17f else 15f, semibold = true), Tb.gold, maxLines = 1)
        }
        Spacer(Modifier.width(6.dp))
        Symbol(if (p == null) "plus" else "arrow.left.arrow.right", if (wide) 18f else 15f, Tb.gold, weight = FontWeight.ExtraBold)
    }
}

// MARK: The rank ladder

/** The rank as a 7-year-old sees it: the gilt inscription (tap to hear it), a staircase of pictures
 *  with the child's seal on their step, and the way to the next step as coins to fill. Underneath,
 *  smaller, the numbers for older children. */
@Composable
private fun Ladder() {
    val earned = LudusEconomy.aureiEarned
    val rank = LudusEconomy.rank
    Column(Modifier
        .fillMaxWidth()
        .drawBehind {
            val r = CornerRadius(18 * density)
            drawRoundRect(Color.Black.opacity(0.18f), cornerRadius = r)
            drawRoundRect(Tb.gold.opacity(0.45f), cornerRadius = r, style = Stroke(density))
        }
        .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // The baked rank inscription (Rank<i>: laurels, name, pips), cropped to its lettering.
        Box(Modifier
            .plaqueButton("Rank: ${rank.name}. Hear it", tag = "records.rank") { announce() }
            .size(280.dp, (280 * 0.2f).dp)
            .clipToBounds()
            .drawBehind {
                val h = size.width * 228 / 660
                drawChrome("Rank${rank.index}", Rect(0f, (size.height - h) / 2, size.width, (size.height + h) / 2))
            })
        Stairs(rank)
        NextBar(rank, earned)
        LaurelTally()
    }
}

/** Seven steps rising left to right, each with its rank's picture; the child's seal stands on theirs.
 *  Tap a step to hear its name and price. */
@Composable
private fun Stairs(rank: LudusEconomy.Rank) {
    val steps = LudusEconomy.rankSteps
    Row(Modifier.widthIn(max = 400.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom) {
        for ((i, step) in steps.withIndex()) {
            val here = i == rank.index
            val reached = i <= rank.index
            Column(Modifier
                .weight(1f)
                .plaqueButton(if (here) "${step.first}: you are here" else step.first, tag = "records.step.$i") {
                    Haptics.light()
                    ShellVoice.say(if (here) "You are a ${step.first}!"
                        else if (reached) "${step.first}. You've been one!"
                        else "${step.first}. ${LudusEconomy.gold(step.second)} from laurels.")
                },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)) {
                val p = LudusProfiles.current
                if (here && p != null) PlayerSeal(p, 30f)
                else if (here) Symbol("arrowtriangle.down.fill", 14f, Tb.gold, weight = FontWeight.Black)
                Greyable(!reached, if (reached) 1f else 0.6f) { LuText(rankPictures[i], sysFont(if (here) 34f else 24f)) }
                Spacer(Modifier.fillMaxWidth().height((10 + i * 7).dp).drawBehind {
                    val r = CornerRadius(5 * density)
                    if (reached) drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xf3cb5c), colorHex(0xc78c24))), cornerRadius = r)
                    else drawRoundRect(Tb.redDeep, cornerRadius = r)
                    drawRoundRect(Tb.gold.opacity(if (reached) 0.9f else 0.5f), cornerRadius = r, style = Stroke(1.2f * density))
                })
            }
        }
    }
}

/** `.saturation(0)` (+ opacity): a picture in grey. */
@Composable
private fun Greyable(grey: Boolean, alpha: Float, saturation: Float = 0f, content: @Composable () -> Unit) {
    Box(Modifier.graphicsLayer { this.alpha = alpha }.then(if (grey) Modifier.saturate(saturation) else Modifier)) { content() }
}

/** Desaturates whatever is drawn (SwiftUI `.saturation(s)`). */
internal fun Modifier.saturate(s: Float): Modifier = this.then(Modifier.drawWithContentSaturated(s))

private fun Modifier.drawWithContentSaturated(s: Float): Modifier = this.drawWithCache {
    val paint = androidx.compose.ui.graphics.Paint().apply {
        colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(s) })
    }
    onDrawWithContent {
        drawContext.canvas.saveLayer(Rect(Offset.Zero, size), paint)
        drawContent()
        drawContext.canvas.restore()
    }
}

/** The climb to the next rank: this rank's picture → coins to fill → the next one's. Coins as slots
 *  when there are few enough to count; a bar beyond that. The words come smaller, after. */
@Composable
private fun NextBar(rank: LudusEconomy.Rank, earned: Int) {
    val next = rank.next
    if (next != null) {
        val prev = LudusEconomy.rankSteps[rank.index].second
        val span = max(1, next - prev)
        val have = max(0, min(span, earned - prev))
        val to = LudusEconomy.rankSteps[rank.index + 1].first
        Column(Modifier.padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                LuText(rankPictures[rank.index], sysFont(30f))
                if (span <= 10) {
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally)) {
                        for (k in 0 until span) {
                            if (k < have) LudusImage("CoinGold", Modifier.size(24.dp))
                            else Spacer(Modifier.size(24.dp).drawBehind {
                                val sw = 1.6f * density
                                drawCircle(Tb.gold.opacity(0.55f), radius = size.minDimension / 2 - sw / 2,
                                    style = Stroke(sw, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3 * density, 2 * density))))
                            })
                        }
                    }
                } else {
                    BoxWithConstraints(Modifier.weight(1f).height(18.dp)) {
                        val bw = maxWidth.value
                        Spacer(Modifier.matchParentSize().drawBehind {
                            val r = CornerRadius(size.height / 2)
                            drawRoundRect(Tb.redDeep, cornerRadius = r)
                            drawRoundRect(Tb.gold.opacity(0.6f), cornerRadius = r, style = Stroke(density))
                            val fw = max(18f, bw * have / span) * density
                            drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xf3cb5c), colorHex(0xc78c24))), size = Size(fw, size.height), cornerRadius = r)
                        })
                        LudusImage("CoinGold", Modifier.align(Alignment.CenterStart).offset(x = (-2).dp).size(22.dp))
                    }
                }
                Symbol("arrow.right", 15f, Tb.gold, weight = FontWeight.ExtraBold)
                Greyable(true, 0.8f, saturation = 0.3f) { LuText(rankPictures[rank.index + 1], sysFont(30f)) }
            }
            LuText("${next - earned} more aure${if (next - earned == 1) "us" else "i"} to become $to",
                luGaramond(14f, semibold = true), Tb.parchment.opacity(0.7f), align = TextAlign.Center)
        }
    } else {
        LuText("The highest rank in Rome. Ave, Caesar!", luGaramond(17f, semibold = true), Tb.parchment, align = TextAlign.Center)
    }
}

/** Laurels held and still to win, across the arcade — and what each is worth. */
@Composable
private fun LaurelTally() {
    val (held, total) = tabulariumLaurels
    val left = total - held
    Column(Modifier.padding(top = 2.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            LaurelPair(18f, Tb.gold)
            LuText(if (left == 0) "Every laurel won!" else "$held of $total laurels", luGaramond(19f, semibold = true), Tb.parchment)
        }
        LuText("Laurels earn gold aurei: 1 for bronze, 2 more for silver, 3 more for gold — 6 a game",
            luGaramond(13f), Tb.parchment.opacity(0.65f), align = TextAlign.Center)
    }
}

// MARK: The laurel wall

/** The eight worlds' plaques under a heading that keys the pips. */
@Composable
private fun Wall(columns: Int, wide: Boolean, emblem: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            LuText("THE LAUREL WALL", luCinzel(if (wide) 21f else 18f).tracking(1.5f), Tb.parchment, Modifier.weight(1f),
                maxLines = 1, minimumScaleFactor = 0.8f)
            Spacer(Modifier.width(4.dp))   // iOS's Spacer(minLength: 4) in the spaced HStack
            for (m in listOf(Medal.bronze, Medal.silver, Medal.gold)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.size(11.dp).drawBehind {
                        drawCircle(Tb.metal(m))
                        drawCircle(Tb.parchment.opacity(0.6f), style = Stroke(density))
                    })
                    LuText(listOf("", "bronze", "silver", "gold")[m.rawValue], luGaramond(15f, semibold = true), Tb.parchment.opacity(0.85f))
                }
            }
        }
        for (row in ludusWorlds.chunked(columns)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                for (wd in row) Box(Modifier.weight(1f)) { WorldPlaque(wd, emblem) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** One world on the laurel wall: seal, place, laurels left; its games as wax emblems. */
@Composable
private fun WorldPlaque(world: LudusWorld, emblem: Float) {
    val place = world.place
    val games = world.games.filter { it.playable }
    val held = games.sumOf { it.medal.rawValue }
    val left = games.size * 3 - held
    val won = games.count { it.won }
    Column(Modifier
        .fillMaxWidth()
        .dropShadow(RoundedCornerShape(16.dp), Color.Black.opacity(0.35f), 8.dp, y = 4.dp)
        .drawBehind { drawParchment(16f, 13f) }
        .padding(12.dp)
        .testTag("plaque.${place.key}"),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            SealStack(place.key, SealProgress(games.size, won), Modifier.size(44.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                LuText(place.name, luCinzel(17f), Tb.ink, maxLines = 1, minimumScaleFactor = 0.75f)
                LuText(world.subject.uppercase(), luCinzel(13f, bold = true).tracking(0.8f), waxInk(place.wax, 25.0), maxLines = 1, minimumScaleFactor = 0.7f)
            }
            Spacer(Modifier.width(2.dp))   // iOS's Spacer(minLength: 2) in the spaced HStack
            if (left == 0) {
                Symbol("crown.fill", 18f, Tb.metal(Medal.gold), weight = FontWeight.Bold)
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy((-1).dp)) {
                    LuText("$held/${games.size * 3}", luCinzel(18f).mono(), Tb.ink, maxLines = 1)
                    LaurelPair(12f, Tb.metal(Medal.gold))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (g in games) Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Emblem(g, place.wax, emblem) }
        }
    }
}

/** A game's wax emblem, ringed in the metal of its best laurel; three pips under it, one per laurel
 *  (bronze, silver, gold) — hollow until won. */
@Composable
private fun Emblem(spec: GameSpec, wax: Int, size: Float) {
    val medal = spec.medal
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier
            .size(size.dp)
            .then(if (medal == Medal.none) Modifier.saturate(0.55f) else Modifier),
            contentAlignment = Alignment.Center) {
            Spacer(Modifier.matchParentSize().drawBehind {
                val k = density
                val pad = (if (medal == Medal.none) 2 else 4) * k
                val r = this.size.width / 2 - pad
                val end = this.size.width * 0.6f
                val s0 = k / end      // startRadius 1 pt
                drawCircle(Brush.radialGradient(0f to luShade(wax, 40), s0 to luShade(wax, 40),
                    (s0 + 1) / 2 to colorHex(wax), 1f to luShade(wax, -45),
                    center = Offset(this.size.width * 0.35f, this.size.height * 0.3f), radius = end), r)
                val sw = (if (medal == Medal.none) 1.5f else 4f) * k
                drawCircle(if (medal == Medal.none) Tb.ink.opacity(0.22f) else Tb.metal(medal), this.size.width / 2 - sw / 2, style = Stroke(sw))
            })
            GameEmblem(spec.icon, size * 0.46f)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (m in listOf(Medal.bronze, Medal.silver, Medal.gold)) {
                val got = medal.rawValue >= m.rawValue
                Spacer(Modifier.size((size * 0.17f).dp).drawBehind {
                    if (got) drawCircle(Tb.metal(m))
                    else drawCircle(Tb.ink.opacity(0.3f), style = Stroke(1.2f * density))
                })
            }
        }
    }
}

/** The two laurel branches as one glyph. */
@Composable
private fun LaurelPair(size: Float, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy((-size * 0.2f).dp), verticalAlignment = Alignment.CenterVertically) {
        Symbol("laurel.leading", size, color, weight = FontWeight.Bold)
        Symbol("laurel.trailing", size, color, weight = FontWeight.Bold)
    }
}

private var demoLaurelsDone = false

/** LUDUS_DEMO_LAURELS=1 fakes a spread of levels across every game (once per launch), so the records
 *  wall and the world pages can be checked with progress on them (=0 wipes every level). */
internal fun ludusSeedDemoLaurels() {
    val v = LudusDebug.env("LUDUS_DEMO_LAURELS") ?: return
    if (demoLaurelsDone) return
    demoLaurelsDone = true
    val spread = if (v == "0") listOf(0) else listOf(0, 1, 3, 0, 5, 8, 2, 4, 9, 0, 6)
    var k = 0
    for (w in ludusWorlds) for (g in w.games) {
        val id = g.game ?: continue
        LudusStore.defaults.set(LudusProgress.levelKey(id.rawValue), spread[(k * 7) % spread.size]); k += 1
    }
}

