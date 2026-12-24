package com.timpsonlyceum.ludus.home

import com.timpsonlyceum.ludus.core.ludusSafeInsets
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.wrapContentSize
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.GameSpec
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.LudusProgress
import com.timpsonlyceum.ludus.core.LudusWorld
import com.timpsonlyceum.ludus.core.Medal
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.ambientBreath
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luCinzel
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luGaramond
import com.timpsonlyceum.ludus.core.luShade
import com.timpsonlyceum.ludus.core.ms
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.rememberAmbientTime
import com.timpsonlyceum.ludus.core.rounded
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.GameEmblem
import com.timpsonlyceum.ludus.kit.LaurelPath
import com.timpsonlyceum.ludus.kit.LaurelPathStyle
import com.timpsonlyceum.ludus.kit.ShellVoice
import com.timpsonlyceum.ludus.nav.LudusNav
import com.timpsonlyceum.ludus.nav.Route
import kotlinx.coroutines.delay
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// MARK: - World landing page — "entering" a landmark (WorldView.swift)
//
// The landmark's own corner of the painted map (Vista<key>) is the hero; below it the page turns to
// parchment: the seal with its laurel ring, the place's name, and one tablet per game — its emblem in
// a wax roundel, how far the child has climbed (Gradus) and the three laurels. Static apart from a
// one-off entrance, so it idles at 0%.
//
// On a tablet held sideways the vista becomes a full-height left column with the seal and name over
// its fade, and the five tablets stand beside it. Upright (phone or tablet) the vista is a band across
// the top ~30% of the screen — cropped, never squashed — with the seal and name over its fade, so all
// five tablets fit below it without scrolling.

private object Page {
    val paper = colorHex(0xefdfba)
    val paper2 = colorHex(0xe4cd9b)
    val tablet = colorHex(0xf8edd3)
    val gilt = colorHex(0xc99a3a)
    /** Upright: the vista's share of the screen height (status bar included). */
    const val heroShare = 0.3f
    const val heroShareWide = 0.25f
    /** How far the seal-and-name header rides up onto the vista's fade. */
    const val headerLift = 64f
    /** The baked vistas' shape (width ÷ height, 1290 × 1032). */
    const val vistaAspect = 1290f / 1032f
}

@Composable
fun WorldView(world: LudusWorld, onBack: () -> Unit) {
    ludusSeedDemoLaurels()
    val place = world.place
    val games = world.games.filter { it.playable }
    // the one-off entrance
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    DisposableEffect(Unit) { onDispose { ShellVoice.stop() } }
    val d = LocalDensity.current
    BoxWithConstraints(Modifier
        .fillMaxSize()
        .testTag("world.${place.key}")
        .drawBehind {
            // flat paper where the vista fades out (no seam), deepening further down
            drawRect(Brush.verticalGradient(0f to Page.paper, 0.45f to Page.paper, 1f to Page.paper2))
        }) {
        val ins = ludusSafeInsets
        val top = ins.getTop(d) / d.density
        val bottom = ins.getBottom(d) / d.density
        val w = maxWidth.value
        val fullH = maxHeight.value
        val wide = w >= 600
        val landscape = wide && w > fullH && w >= 900
        if (landscape) {
            SideBySide(world, place.key, place.wax, games, w, fullH, top, bottom, shown)
        } else {
            // Upright: the vista as a band (~30% of the screen, cropped to fit), the seal and name on its
            // fade, then the five tablets — all in view without scrolling.
            val heroTotal = (fullH * (if (wide) Page.heroShareWide else Page.heroShare)).rounded()
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Hero(place.key, w, heroTotal - top, top, shown)
                SideHeader(world, place.key, place.wax, games, compact = !wide, Modifier.layout { m, c ->
                    val p = m.measure(c)
                    val lift = (Page.headerLift * density).roundToInt()
                    layout(p.width, p.height - lift) { p.place(0, -lift) }
                })
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Tablets(world, games, place.wax, wide = false, compact = !wide, shown = shown, modifier = Modifier
                        .then(if (wide) Modifier.widthIn(max = 600.dp) else Modifier.fillMaxWidth())
                        .padding(horizontal = if (wide) 16.dp else 14.dp)
                        .padding(top = 8.dp, bottom = ((if (wide) 24f else 28f) + bottom).dp))
                }
            }
        }
        BackButton(wide, onBack, Modifier.padding(start = if (wide) 20.dp else 14.dp, top = (top + if (wide) 10f else 6f).dp))
        if (world.subject == "Math") {
            // The duel, up where it's seen at once (not under the five games).
            val a by animateFloatAsState(if (shown) 1f else 0f, easeOut(0.4, delay = 0.3), label = "duelChip")
            Box(Modifier
                .fillMaxWidth()
                .padding(top = (top + if (wide) 13f else 6f).dp)
                .padding(start = if (landscape) 84.dp else 0.dp, end = if (landscape) 0.dp else (if (wide) 20.dp else 14.dp))
                .graphicsLayer { alpha = a },
                contentAlignment = if (landscape) Alignment.TopStart else Alignment.TopEnd) {
                DuelChip(wide) { LudusNav.push(Route.Duel) }
            }
        }
    }
}

/** The game to suggest: least progress (lowest level reached), first in the list on a tie. None
 *  once every game holds gold. */
private fun suggested(games: List<GameSpec>): GameSpec? {
    fun lv(s: GameSpec) = s.game?.let { LudusProgress.maxLevel(it.rawValue) } ?: 0
    return games.filter { it.medal.rawValue < Medal.gold.rawValue }.minByOrNull { lv(it) }
}

@Composable
private fun Tablets(world: LudusWorld, games: List<GameSpec>, wax: Int, wide: Boolean, compact: Boolean, shown: Boolean,
                    modifier: Modifier = Modifier) {
    val next = suggested(games)?.id
    Column(modifier, verticalArrangement = Arrangement.spacedBy(if (wide) 14.dp else if (compact) 8.dp else 12.dp)) {
        for ((i, spec) in games.withIndex()) {
            val enter = remember { Animatable(if (shown) 0f else 0f) }
            LaunchedEffect(shown) {
                if (shown) { delay(ms(0.12 + i * 0.06)); enter.animateTo(1f, swiftSpring(0.5, 0.8)) }
            }
            GameTablet(spec, wax, wide, compact, suggested = spec.id == next, modifier = Modifier.graphicsLayer {
                alpha = enter.value.coerceIn(0f, 1f)
                translationY = (1 - enter.value) * 24 * density
            }) { spec.game?.let { LudusNav.push(Route.Game(it)) } }
        }
        if (world.subject == "Math") {
            val a by animateFloatAsState(if (shown) 1f else 0f, easeOut(0.4, delay = 0.5), label = "duelInvite")
            DuelInvite(wide, Modifier.graphicsLayer { alpha = a }) { LudusNav.push(Route.Duel) }
        }
    }
}

/** Sideways tablet: the vista as a full-height column (seal and name over its fade), tablets beside. */
@Composable
private fun SideBySide(world: LudusWorld, key: String, wax: Int, games: List<GameSpec>, w: Float, fullH: Float,
                       top: Float, bottom: Float, shown: Boolean) {
    val heroW = (w * 0.42f).rounded()
    val zoom by animateFloatAsState(if (shown) 1f else 1.12f, easeOut(0.9), label = "vista")
    Row(Modifier.fillMaxSize()) {
        Box(Modifier.size(heroW.dp, fullH.dp).clipToBounds(), contentAlignment = Alignment.BottomCenter) {
            Spacer(Modifier.matchParentSize().graphicsLayer { scaleX = zoom; scaleY = zoom }.drawBehind {
                // aspect fill
                val img = Page.vistaAspect
                val bw: Float; val bh: Float
                if (size.width / size.height > img) { bw = size.width; bh = size.width / img } else { bh = size.height; bw = size.height * img }
                drawChrome("Vista$key", Rect((size.width - bw) / 2, (size.height - bh) / 2, (size.width + bw) / 2, (size.height + bh) / 2))
            })
            Spacer(Modifier.fillMaxWidth().height((fullH * 0.52f).dp).drawBehind {
                drawRect(Brush.verticalGradient(0f to Page.paper.opacity(0f), 0.5f to Page.paper.opacity(0.9f), 1f to Page.paper))
            })
            Spacer(Modifier.align(Alignment.TopCenter).fillMaxWidth().height((top + 70).dp).drawBehind {
                drawRect(Brush.verticalGradient(listOf(Color.Black.opacity(0.35f), Color.Transparent)))
            })
            Header(world, key, wax, games, wide = true, modifier = Modifier.padding(bottom = (bottom + 40).dp))
            // a soft seam where the painting meets the parchment
            Spacer(Modifier.align(Alignment.CenterEnd).width(90.dp).height(fullH.dp).drawBehind {
                drawRect(Brush.horizontalGradient(listOf(Page.paper.opacity(0f), Page.paper)))
            })
        }
        Column(Modifier.weight(1f).height(fullH.dp).verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().heightIn(min = fullH.dp), contentAlignment = Alignment.Center) {
                Tablets(world, games, wax, wide = true, compact = false, shown = shown, modifier = Modifier
                    .padding(horizontal = 28.dp)   // (outside the 580 frame, as on iOS)
                    .widthIn(max = 580.dp).fillMaxWidth()
                    .padding(top = (top + 12).dp, bottom = (bottom + 12).dp))
            }
        }
    }
}

/** The landmark's corner of the map, fading into the page. */
@Composable
private fun Hero(key: String, width: Float, height: Float, topInset: Float, shown: Boolean) {
    val frameH = height + topInset
    val fade = min(130f, height * 0.62f)
    // The painting at its own shape (never squashed), cropped: its landmark (≈ 1/3 down the vista) is
    // centred in the clear band between the status bar and the fade.
    val imgW = max(width, frameH * Page.vistaAspect)
    val imgH = imgW / Page.vistaAspect
    val clearMid = (topInset + frameH - fade * 0.5f) / 2
    val shift = min(max(0f, imgH * 0.33f - clearMid), max(0f, imgH - frameH))
    val zoom by animateFloatAsState(if (shown) 1f else 1.12f, easeOut(0.9), label = "vista")
    Box(Modifier.size(width.dp, frameH.dp)) {
        Spacer(Modifier.matchParentSize().clipToBounds().graphicsLayer { scaleX = zoom; scaleY = zoom; clip = true }.drawBehind {
            val k = density
            val x0 = (size.width - imgW * k) / 2
            drawChrome("Vista$key", Rect(x0, -shift * k, x0 + imgW * k, (-shift + imgH) * k))
        })
        // Deep enough for the seal and name that sit on it to read clearly.
        Spacer(Modifier.align(Alignment.BottomCenter).offset(y = 3.dp).fillMaxWidth().height((fade + 3).dp).drawBehind {
            drawRect(Brush.verticalGradient(0f to Page.paper.opacity(0f), 0.5f to Page.paper.opacity(0.82f), 0.85f to Page.paper, 1f to Page.paper))
        })
        Spacer(Modifier.align(Alignment.TopCenter).fillMaxWidth().height((topInset + 60).dp).drawBehind {
            drawRect(Brush.verticalGradient(listOf(Color.Black.opacity(0.35f), Color.Transparent)))
        })
    }
}

private fun tally(won: Int, n: Int) = if (won == 0) "$n games to win" else if (won >= n) "Every game won — Ave!" else "$won of $n games won"

/** The upright header, on the vista's fade: seal on the left, subject / name / tally beside it. */
@Composable
private fun SideHeader(world: LudusWorld, key: String, wax: Int, games: List<GameSpec>, compact: Boolean, modifier: Modifier) {
    val n = games.size
    val won = games.count { it.won }
    val seal = if (compact) 70f else 96f
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Row(Modifier.widthIn(max = (600 - 32).dp).fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 18.dp), verticalAlignment = Alignment.CenterVertically) {
            SealStack(key, SealProgress(n, won), Modifier.size(seal.dp), shadow = true)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 3.dp)) {
                LuText(world.subject.uppercase(), luCinzel(if (compact) 12f else 15f, bold = true).tracking(2f), waxInk(wax, 25.0), maxLines = 1)
                EngravedText(world.place.name.uppercase(), luCinzel(if (compact) 25f else 32f).tracking(0.8f), Prov.ink,
                    colorHex(0xfff5dc).opacity(0.7f), 0.8f, minimumScaleFactor = 0.6f)
                LuText(tally(won, n), luGaramond(if (compact) 15f else 18f, semibold = true), Prov.ink.opacity(0.78f))
            }
        }
    }
}

@Composable
private fun Header(world: LudusWorld, key: String, wax: Int, games: List<GameSpec>, wide: Boolean, modifier: Modifier) {
    val n = games.size
    val won = games.count { it.won }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SealStack(key, SealProgress(n, won), Modifier.size((if (wide) 104 else 92).dp), shadow = true)
        LuText(world.subject.uppercase(), luCinzel(if (wide) 15f else 13f, bold = true).tracking(2f), waxInk(wax, 25.0))
        EngravedText(world.place.name.uppercase(), luCinzel(if (wide) 34f else 30f).tracking(0.8f), Prov.ink,
            colorHex(0xfff5dc).opacity(0.6f), 0.8f, Modifier.padding(horizontal = 20.dp), minimumScaleFactor = 0.6f)
        LuText(tally(won, n), luGaramond(if (wide) 19f else 17f, semibold = true), Prov.ink.opacity(0.75f))
        BoxWithConstraints(Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(horizontal = 40.dp).padding(top = 6.dp)) {
            InkedRule(maxWidth.value, 14f, 0.8f, Prov.rule.opacity(0.8f), 6f, Prov.red)
        }
    }
}

@Composable
private fun BackButton(wide: Boolean, onBack: () -> Unit, modifier: Modifier) {
    val d = if (wide) 50f else 44f
    Box(modifier
        .size(d.dp)
        .plaqueButton("Back to the map", tag = "world.back", onClick = onBack)
        .dropShadow(CircleShape, Color.Black.opacity(0.3f), 3.dp, y = 2.dp)
        .drawBehind {
            drawCircle(colorHex(0x6a1a16).opacity(0.92f))
            val sw = 2 * density
            drawCircle(Page.gilt, radius = size.minDimension / 2 - sw / 2, style = Stroke(sw))
        }, contentAlignment = Alignment.Center) {
        Symbol("chevron.left", if (wide) 20f else 17f, colorHex(0xfff3d6), weight = FontWeight.Bold)
    }
}

/** Games that can't be played without hearing them: their world-page tablet says so. */
object WorldSoundNote {
    fun note(g: GameID): Pair<String, String>? = when (g) {
        GameID.echoCave -> "🔊 Needs sound" to "Needs sound"
        GameID.comedyTragedy -> "🔊 Needs sound — or 👀 see it" to "Needs sound, or turn on See the music"
        else -> null
    }
}

/**
 * One game on the landing page: emblem roundel (tap it to HEAR what the game is), title, premise and
 * the game's laurel path; the rest of the tablet plays. `wide` = tablet: a size up all round.
 */
@Composable
private fun GameTablet(spec: GameSpec, wax: Int, wide: Boolean, compact: Boolean, suggested: Boolean,
                       modifier: Modifier = Modifier, onPlay: () -> Unit) {
    val reached = spec.game?.let { LudusProgress.maxLevel(it.rawValue) } ?: 0
    val roundel = if (wide) 72f else if (compact) 54f else 62f
    var speaking by remember { mutableStateOf(false) }
    val speak by animateFloatAsState(if (speaking) 1f else 0f,
        if (speaking) swiftSpring(0.25, 0.5) else easeOut(0.2), label = "speak")
    Box(modifier) {
        Row(Modifier
            .fillMaxWidth()
            .drawBehind {
                val k = density
                val r = CornerRadius(16 * k)
                drawRoundRect(colorHex(0x7a5420).opacity(0.22f), Offset(0f, 2.5f * k), size, r)
                drawRoundRect(Page.tablet, cornerRadius = r)
                val sw = (if (suggested) 2f else 1.2f) * k
                drawRoundRect(if (suggested) Prov.red.opacity(0.8f) else Page.gilt.opacity(0.75f), Offset(sw / 2, sw / 2),
                    Size(size.width - sw, size.height - sw), CornerRadius(r.x - sw / 2), style = Stroke(sw))
                val p = 4 * k
                val sw2 = 0.6f * k
                drawRoundRect(Page.gilt.opacity(0.3f), Offset(p + sw2 / 2, p + sw2 / 2), Size(size.width - 2 * p - sw2, size.height - 2 * p - sw2),
                    CornerRadius(13 * k - sw2 / 2), style = Stroke(sw2))
            }
            .padding(horizontal = if (wide) 18.dp else 12.dp, vertical = if (wide) 14.dp else if (compact) 8.dp else 12.dp),
            horizontalArrangement = Arrangement.spacedBy(if (wide) 16.dp else if (compact) 10.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            // The roundel: tap to hear what the game is.
            Box(Modifier
                .plaqueButton("Hear about ${spec.title}", tag = "hear.${spec.game?.rawValue}") {
                    Haptics.light()
                    speaking = true
                    ShellVoice.say("${spec.title}. ${spec.premise}") { speaking = false }
                }
                .padding(vertical = if (compact) 0.dp else 4.dp)) {
                Box(Modifier
                    .size(roundel.dp)
                    .graphicsLayer { val s = 1f + 0.08f * speak; scaleX = s; scaleY = s }
                    .dropShadow(CircleShape, if (speak > 0.5f) Page.gilt else Color.Black.opacity(0.18f), (2 + 6 * speak).dp, y = 1.5.dp)
                    .drawBehind {
                        val k = density
                        drawCircle(Brush.radialGradient(0f to luShade(wax, 40), 0.05f to luShade(wax, 40), 0.525f to colorHex(wax), 1f to luShade(wax, -45),
                            center = Offset(size.width * 0.35f, size.height * 0.3f), radius = 40 * k))
                        val sw = 2.5f * k
                        drawCircle(Page.gilt, radius = size.minDimension / 2 - sw / 2, style = Stroke(sw))
                        val sw2 = 0.8f * k
                        drawCircle(Color.Black.opacity(0.2f), radius = size.minDimension / 2 - 4 * k - sw2 / 2, style = Stroke(sw2))
                    }, contentAlignment = Alignment.Center) {
                    GameEmblem(spec.icon, if (wide) 36f else if (compact) 27f else 30f)
                    val b = if (wide) 24f else 21f
                    Box(Modifier
                        .align(Alignment.BottomEnd)
                        .offset(3.dp, 3.dp)
                        .size(b.dp)
                        .drawBehind {
                            drawCircle(Prov.ink.opacity(0.85f))
                            drawCircle(Page.gilt, radius = size.minDimension / 2 - density / 2, style = Stroke(density))
                        }, contentAlignment = Alignment.Center) {
                        Symbol("speaker.wave.2.fill", if (wide) 11f else 9f, colorHex(0xfff3d6), weight = FontWeight.Bold)
                    }
                }
            }
            // The rest of the tablet plays.
            Row(Modifier
                .weight(1f)
                .plaqueButton("Play ${spec.title}. ${spec.premise}", tag = "game.${spec.game?.rawValue}", onClick = onPlay),
                horizontalArrangement = Arrangement.spacedBy(if (wide) 14.dp else 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 3.dp)) {
                    LuText(spec.title.uppercase(), luCinzel(if (wide) 18f else if (compact) 15f else 16f), Prov.ink, maxLines = 1, minimumScaleFactor = 0.7f)
                    // Games played by ear say so up front.
                    spec.game?.let { WorldSoundNote.note(it) }?.let { (text, _) ->
                        Box(Modifier
                            .drawBehind { drawRoundRect(Prov.red.opacity(0.85f), cornerRadius = CornerRadius(size.height / 2)) }
                            .padding(horizontal = 8.dp, vertical = 2.dp)) {
                            LuText(text, luFont(13f, Heavy), colorHex(0xfff3d6), maxLines = 1)
                        }
                    }
                    LuText(spec.premise, luGaramond(if (wide) 17f else if (compact) 14f else 15f), Prov.ink.opacity(0.75f),
                        maxLines = if (compact) 2 else 3, minimumScaleFactor = if (compact) 0.8f else 1f)
                    // How far the child has climbed, and the wreaths ahead — the same picture as in the game.
                    LaurelPath(spec.goal, reached, Modifier.padding(top = if (compact) 0.dp else 2.dp), best = reached,
                        style = LaurelPathStyle.parchment, showMarker = false)
                }
                Spacer(Modifier.width(2.dp))   // iOS's Spacer(minLength: 2) in the spaced HStack
                PlayDisc(if (wide) 50f else if (compact) 38f else 42f, if (wide) 19f else 16f, breathing = suggested)
            }
        }
        if (suggested) {
            Row(Modifier
                .align(Alignment.TopEnd)
                .offset((-14).dp, (-10).dp)
                .dropShadow(RoundedCornerShape(50), Color.Black.opacity(0.2f), 2.dp, y = 1.dp)
                .drawBehind {
                    drawRoundRect(Prov.red, cornerRadius = CornerRadius(size.height / 2))
                    val sw = density
                    drawRoundRect(Page.gilt, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), CornerRadius(size.height / 2 - sw / 2), style = Stroke(sw))
                }
                .padding(horizontal = 10.dp, vertical = 2.dp),   // slim: clear of the tablet's title under it
                horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Symbol("play.fill", 9f, colorHex(0xfff3d6), weight = FontWeight.Black)
                LuText("TRY THIS NEXT", luCinzel(if (wide) 11f else 10f, bold = true).tracking(1f), colorHex(0xfff3d6), maxLines = 1)
            }
        }
    }
}

/** The play button's red disc. On the suggested game it breathes — swells while a gold glow
 *  brightens round it (stepped at 30 fps on the ambience clock, in the graphics layer only). */
@Composable
private fun PlayDisc(d: Float, icon: Float, breathing: Boolean) {
    val t = if (breathing) rememberAmbientTime(30.0, false) else null
    val still = LudusMotion.reduced
    fun breath(): Float {
        val now = t?.value ?: return 0f
        if (still) return 0f
        val n = (1.8 * 30).toInt()
        val p = n / 30.0
        val idx = floor((((now % p) + p) % p) * 30)
        return ambientBreath(idx * p / n, 1.8).toFloat()
    }
    Box(Modifier.size(d.dp), contentAlignment = Alignment.Center) {
        if (breathing) {
            Spacer(Modifier
                .wrapContentSize(unbounded = true)
                .size((d + 20).dp)
                .graphicsLayer {
                    val b = breath()
                    val s = 1 + 0.12f * b
                    scaleX = s; scaleY = s
                    alpha = 0.25f + 0.65f * b
                }
                .drawBehind {
                    val gold = colorHex(0xc99a3a)
                    drawCircle(Brush.radialGradient(0f to gold, 0.9f * d / (d + 20) to gold, 1f to gold.opacity(0f)))
                })
        }
        Box(Modifier
            .size(d.dp)
            .graphicsLayer { if (breathing) { val s = 1 + 0.12f * breath(); scaleX = s; scaleY = s } }
            .drawBehind {
                drawCircle(Prov.red)
                val sw = 1.5f * density
                drawCircle(Page.gilt, radius = size.minDimension / 2 - 0.75f * density, style = Stroke(sw))
            }, contentAlignment = Alignment.Center) {
            Symbol("play.fill", icon, colorHex(0xfff3d6), weight = FontWeight.Black)
        }
    }
}

/** On the Temple's page, at the top: the two-player duel (found without scrolling past the games). */
@Composable
private fun DuelChip(wide: Boolean, action: () -> Unit) {
    Row(Modifier
        .plaqueButton("Duel a friend", tag = "duel-chip", onClick = action)
        .dropShadow(RoundedCornerShape(50), Color.Black.opacity(0.2f), 3.dp, y = 2.dp)
        .height(44.dp)
        .drawBehind {
            drawRoundRect(colorHex(0x7a1f1a), cornerRadius = CornerRadius(size.height / 2))
            val sw = 1.5f * density
            drawRoundRect(Page.gilt, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), CornerRadius(size.height / 2 - sw / 2), style = Stroke(sw))
        }
        .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        LuText("⚔️", sysFont(if (wide) 22f else 19f))
        LuText("DUEL A FRIEND", luCinzel(if (wide) 14f else 12f, bold = true).tracking(1f), colorHex(0xfff3d6), maxLines = 1)
    }
}

/** Under the Temple's games: the two-player duel (two kids at opposite ends of one tablet). */
@Composable
private fun DuelInvite(wide: Boolean, modifier: Modifier, action: () -> Unit) {
    Row(modifier
        .fillMaxWidth()
        .plaqueButton("Duel for two", tag = "duel-invite", onClick = action)
        .dropShadow(RoundedCornerShape(14.dp), Color.Black.opacity(0.2f), 3.dp, y = 2.dp)
        .drawBehind {
            val r = CornerRadius(14 * density)
            drawRoundRect(colorHex(0x7a1f1a), cornerRadius = r)
            val sw = 1.5f * density
            drawRoundRect(Page.gilt, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), CornerRadius(r.x - sw / 2), style = Stroke(sw))
        }
        .padding(horizontal = 18.dp, vertical = if (wide) 16.dp else 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        LuText("⚔️", sysFont(if (wide) 34f else 28f))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            LuText("DUEL FOR TWO", luCinzel(if (wide) 18f else 16f, bold = true).tracking(1.2f), colorHex(0xfff3d6))
            // iOS says "one iPad"; on Android the device is a tablet.
            LuText("Race a friend at sums and tables — one tablet, two ends", luGaramond(if (wide) 16f else 14f, semibold = true),
                colorHex(0xfff3d6).opacity(0.8f))
        }
        Spacer(Modifier.width(0.dp))   // iOS's Spacer(minLength: 0): one more 14-pt gap
        Symbol("chevron.right", 16f, Page.gilt, weight = FontWeight.Bold)
    }
}
