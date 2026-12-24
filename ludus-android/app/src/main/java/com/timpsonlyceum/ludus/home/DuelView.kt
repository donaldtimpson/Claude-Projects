package com.timpsonlyceum.ludus.home

import com.timpsonlyceum.ludus.core.ludusSafeInsets
import com.timpsonlyceum.ludus.core.PLAIN_DISABLED_ALPHA
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusButton
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.LudusProfiles
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.linear
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luGlass
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.luShade
import com.timpsonlyceum.ludus.core.mono
import com.timpsonlyceum.ludus.core.ms
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.core.tracking
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.min

// MARK: - Duel in the Arena — two players, one flat tablet (DuelView.swift)
//
// The arena floor seen from above: raked sand, the stands' red-and-cream awning at both ends, and a
// marble spina across the middle carrying each player's tally of shields. The screen splits into two
// halves facing the two edges the children sit at; the top half is turned 180° so its player reads
// it the right way up. Every half is laid out from its own size, so the same code serves phone and
// tablet. Answers fire on touch-DOWN (a race shouldn't wait for a finger to lift), each on its own
// gesture, so presses on both halves land at the same time.

@Composable
fun DuelView(onClose: () -> Unit) {
    val model = remember { DuelModel() }
    HideStatusBar()
    // System Back = the spina's ✕: "Leave the duel?" (and Back again stays).
    BackHandler { model.paused = !model.paused }
    val d = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize().testTag("duel")) {
        val ins = ludusSafeInsets
        val insTop = ins.getTop(d) / d.density
        val insBottom = ins.getBottom(d) / d.density
        val w = maxWidth.value
        val h = maxHeight.value
        val bandH = if (w < 500) 100f else 116f
        val halfH = (h - bandH) / 2
        DuelArena(model.top.wax, model.bottom.wax)
        Column(Modifier.fillMaxSize()) {
            DuelHalf(model, DuelSide.top, max(insTop, 12f), onClose, Modifier.height(halfH.dp).graphicsLayer { rotationZ = 180f })
            DuelSpina(model, Modifier.height(bandH.dp))
            DuelHalf(model, DuelSide.bottom, max(insBottom, 12f), onClose, Modifier.height(halfH.dp))
        }
        AnimatedVisibility(model.paused, enter = fadeIn(easeOut(0.2)), exit = fadeOut(easeOut(0.2))) {
            DuelLeaveCard(onStay = { model.paused = false }, onLeave = onClose)
        }
    }
}

// MARK: - One player's half

@Composable
private fun DuelHalf(model: DuelModel, side: DuelSide, outer: Float, onClose: () -> Unit, modifier: Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val w = maxWidth.value
        val wide = w >= 560
        Box(Modifier
            .then(if (wide && w < 900) Modifier.widthIn(max = 1000.dp) else Modifier)
            .fillMaxSize()
            .padding(horizontal = if (wide) 28.dp else 14.dp)
            .padding(top = 12.dp, bottom = (outer + 16).dp), contentAlignment = Alignment.Center) {
            when (val ph = model.phase) {
                DuelPhase.setup -> DuelSetup(model, side, wide)
                is DuelPhase.won -> DuelResult(model, side, ph.side == side, onClose)
                is DuelPhase.countdown -> Countdown(model, side, ph.n, wide)
                DuelPhase.playing, is DuelPhase.roundOver -> DuelPlay(model, side, wide, strip = w >= 900)
            }
        }
    }
}

/** The white-gold-amber lettering (`LinearGradient(colors: [.white, gold, tangerine])`). */
private fun goldLetters(style: TextStyle, shadowY: Float, shadowA: Float): TextStyle = style.copy(
    // SwiftUI spreads the gradient over the glyphs' own box (ascent to descent); Compose spreads it
    // over the taller line box, which washed the white out — so the stops sit where the glyphs are.
    brush = Brush.verticalGradient(0.22f to Color.White, 0.55f to colorHex(Lu.gold), 0.88f to colorHex(Lu.tangerine)),
    shadow = Shadow(Color.Black.opacity(shadowA), Offset(0f, shadowY), 0.1f))

@Composable
private fun Countdown(model: DuelModel, side: DuelSide, n: Int, wide: Boolean) {
    val me = model[side]
    val d = LocalDensity.current.density
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DuelBadge(me)
        Spacer(Modifier.weight(1f))
        AnimatedContent(n, transitionSpec = {
            (fadeIn(swiftSpring(0.3, 0.6)) + LudusMotion.enter(scaleIn(swiftSpring(0.3, 0.6), 1.8f))) togetherWith
                (fadeOut(swiftSpring(0.3, 0.6)) + LudusMotion.exit(scaleOut(swiftSpring(0.3, 0.6), 1.8f))) using androidx.compose.animation.SizeTransform(clip = false)
        }, label = "count") { k ->
            LuText(if (k == 0) "GO!" else "$k", goldLetters(luSerif(if (wide) 110f else 88f, FontWeight.Black), 4f * d, 0.45f))
        }
        LuText("${me.level.icon} ${me.level.label}", luFont(18f, Heavy), colorHex(0x4a2a12))
        Spacer(Modifier.weight(1f))
    }
}

/** Who's at this end: their emblem on a wax seal, and their name. */
@Composable
private fun DuelBadge(player: DuelPlayer, trailing: String? = null) {
    Row(Modifier
        .drawBehind {
            drawRoundRect(colorHex(Lu.ground).opacity(0.78f), cornerRadius = CornerRadius(size.height / 2))
            drawRoundRect(colorHex(Lu.goldLine), cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.5f * density))
        }
        .padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).drawBehind {
            drawCircle(Brush.radialGradient(0f to luShade(player.wax, 40), 1f / 24 to luShade(player.wax, 40), 1f to colorHex(player.wax),
                center = Offset(size.width * 0.35f, size.height * 0.3f), radius = 24 * density))
            drawCircle(luShade(player.wax, -50), style = Stroke(2 * density))
        }, contentAlignment = Alignment.Center) {
            LuText(player.emblem, sysFont(22f))
        }
        LuText(player.name, luSerif(20f, FontWeight.Black), colorHex(Lu.ink), Modifier.weight(1f, fill = false), maxLines = 1, minimumScaleFactor = 0.7f)
        trailing?.let { LuText(it, luFont(13f, Heavy), colorHex(Lu.inkDim), maxLines = 1, minimumScaleFactor = 0.7f) }
    }
}

// MARK: Setup — pick who you are, your challenge, then Ready

@Composable
private fun DuelSetup(model: DuelModel, side: DuelSide, wide: Boolean) {
    val me = model[side]
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (wide) 14.dp else 10.dp, Alignment.CenterVertically)) {
        if (LudusProfiles.all.size >= 2) {
            // SwiftUI's horizontal ScrollView lays its chips from the leading edge (not centred).
            Row(Modifier.fillMaxWidth().height(46.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                for (p in LudusProfiles.all) {
                    val on = me.profileID == p.id
                    val taken = model[side.other].profileID == p.id
                    val wax = LudusProfiles.waxes[p.wax % LudusProfiles.waxes.size]
                    Row(Modifier
                        // .opacity(0.35) on the label, and .disabled: a disabled plain button draws at 50 %.
                        .graphicsLayer { alpha = (if (taken) 0.35f else 1f) * (if (taken || me.ready) PLAIN_DISABLED_ALPHA else 1f) }
                        .height(44.dp)
                        .drawBehind {
                            drawRoundRect(colorHex(Lu.ground).opacity(if (on) 0.9f else 0.6f), cornerRadius = CornerRadius(size.height / 2))
                            drawRoundRect(colorHex(if (on) Lu.gold else Lu.goldLine), cornerRadius = CornerRadius(size.height / 2),
                                style = Stroke((if (on) 3f else 1f) * density))
                        }
                        .tap(p.name, enabled = !taken && !me.ready) { model.choose(side, p) }
                        .padding(start = 5.dp, end = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(32.dp).drawBehind { drawCircle(colorHex(wax)) }, contentAlignment = Alignment.Center) {
                            LuText(LudusProfiles.emblems[p.emblem % LudusProfiles.emblems.size], sysFont(20f))
                        }
                        LuText(p.name, luSerif(17f, FontWeight.Black), colorHex(Lu.ink), maxLines = 1)
                    }
                }
            }
        } else {
            DuelBadge(me)
        }
        LuText("CHOOSE YOUR CHALLENGE", luFont(13f, Heavy).tracking(2f), colorHex(0x4a2a12))
        val cols = if (wide) 4 else 2
        Column(Modifier
            .graphicsLayer { alpha = if (me.ready) 0.55f else 1f }
            .padding(bottom = if (wide) 10.dp else 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (row in DuelLevel.entries.chunked(cols)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (lv in row) Box(Modifier.weight(1f)) { LevelChip(model, side, lv, wide) }
                }
            }
        }
        if (me.ready) {
            Row(Modifier
                .height(58.dp)
                .drawBehind { drawRoundRect(colorHex(Lu.ground).opacity(0.8f), cornerRadius = CornerRadius(size.height / 2)) }
                .tap { model.toggleReady(side) }
                .testTag("duel.${side.rawValue}.ready")
                .padding(horizontal = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Symbol("checkmark.seal.fill", 19f, colorHex(Lu.mint), weight = Heavy)
                LuText(if (model[side.other].ready) "Here we go!" else "Ready! Waiting for ${model[side.other].name}…",
                    luFont(19f, Heavy), colorHex(Lu.ink), maxLines = 1, minimumScaleFactor = 0.7f)
            }
        } else {
            LudusButton("Ready!", Modifier.testTag("duel.${side.rawValue}.ready")) { model.toggleReady(side) }
        }
    }
}

@Composable
private fun LevelChip(model: DuelModel, side: DuelSide, lv: DuelLevel, wide: Boolean) {
    val on = model[side].level == lv
    Row(Modifier
        .fillMaxWidth()
        .height(if (wide) 74.dp else 62.dp)
        .dropShadow(RoundedCornerShape(16.dp), Color.Black.opacity(if (on) 0.3f else 0.15f), (if (on) 6 else 3).dp, y = 3.dp)
        .drawBehind {
            val r = CornerRadius(16 * density)
            if (on) drawRoundRect(Brush.verticalGradient(listOf(colorHex(Lu.gold), colorHex(Lu.tangerine))), cornerRadius = r)
            else drawRoundRect(colorHex(Lu.ground).opacity(0.72f), cornerRadius = r)
            drawRoundRect(colorHex(if (on) 0xfff1c0 else Lu.goldLine), cornerRadius = r, style = Stroke((if (on) 2.5f else 1.5f) * density))
        }
        .tap(lv.label) { model.choose(side, lv) }
        .testTag("duel.${side.rawValue}.level.${lv.rank}")
        .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        LuText(lv.icon, sysFont(if (wide) 30f else 26f))
        Column(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            LuText(lv.label, luFont(if (wide) 20f else 17f, Heavy), colorHex(if (on) Lu.inkDark else Lu.ink), maxLines = 1, minimumScaleFactor = 0.7f)
            LuText("like ${lv.sample}", luFont(if (wide) 14f else 12f, FontWeight.Bold), colorHex(if (on) 0x5a3a08 else Lu.inkDim),
                maxLines = 1, minimumScaleFactor = 0.7f)
        }
    }
}

// MARK: Play — the wax tablet with the question, and the answer stones

@Composable
private fun DuelPlay(model: DuelModel, side: DuelSide, wide: Boolean, strip: Boolean) {
    val me = model[side]
    val roundWinner = (model.phase as? DuelPhase.roundOver)?.side
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = maxHeight.value
        val stoneH = if (strip) min(160f, max(80f, h * 0.42f)) else min(if (wide) 140f else 108f, max(80f, h * 0.36f))
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.height(46.dp), contentAlignment = Alignment.Center) { DuelBadge(me, trailing = me.level.label) }
            Box(Modifier.weight(1f).fillMaxWidth().padding(top = 24.dp, bottom = 14.dp), contentAlignment = Alignment.Center) {
                DuelTablet(model, side, roundWinner, wide, strip)
            }
            // Stones swap at once, no fade: last round's never sit under a finger mid-change.
            val opts = me.q?.options ?: emptyList()
            val round = model.round
            Row(Modifier.then(if (wide && !strip) Modifier.widthIn(max = 860.dp) else Modifier).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (wide) 16.dp else 10.dp, Alignment.CenterHorizontally)) {
                for ((i, v) in opts.withIndex()) {
                    val right = v == me.q?.answer
                    val look = when {
                        i in me.wrong -> StoneLook.crossed
                        roundWinner != null -> if (right) (if (roundWinner == side) StoneLook.won else StoneLook.shown) else StoneLook.dim
                        me.locked -> StoneLook.dim
                        else -> StoneLook.normal
                    }
                    Box(Modifier.weight(1f, fill = false)) {
                        androidx.compose.runtime.key(round, i) {
                            DuelStone(v, look, stoneH, "duel.${side.rawValue}.answer.${if (right) "right" else "wrong$i"}",
                                maxWidth = if (strip) 10_000f else 220f) { model.tap(side, i, round) }
                        }
                    }
                }
            }
        }
    }
}

// The question on a wax tablet (tabula cerata) in a wooden frame. Once the round is decided it shows
// the answer: green if you took it, gold if the other side did ("too slow").
@Composable
private fun DuelTablet(model: DuelModel, side: DuelSide, roundWinner: DuelSide?, wide: Boolean, strip: Boolean) {
    val me = model[side]
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val fs = min(if (wide) 76f else 60f, maxHeight.value * 0.56f)
        Box(Modifier
            .then(if (strip) Modifier.widthIn(max = 900.dp) else if (wide) Modifier.widthIn(max = 640.dp) else Modifier)
            .fillMaxSize()
            .dropShadow(RoundedCornerShape(18.dp), Color.Black.opacity(0.35f), 8.dp, y = 5.dp)
            .drawBehind {
                val k = density
                drawRoundRect(Brush.verticalGradient(listOf(colorHex(0x8a5a2e), colorHex(0x5e3a1a))), cornerRadius = CornerRadius(18 * k))
                drawRoundRect(Brush.verticalGradient(listOf(colorHex(0x3b2618), colorHex(0x2a1a10))), Offset(9 * k, 9 * k),
                    Size(size.width - 18 * k, size.height - 18 * k), CornerRadius(11 * k))
            }, contentAlignment = Alignment.Center) {
            AnimatedContent(model.round, transitionSpec = {
                (fadeIn(swiftSpring(0.32, 0.7)) + LudusMotion.enter(scaleIn(swiftSpring(0.32, 0.7), 0.6f))) togetherWith fadeOut(swiftSpring(0.32, 0.7)) using androidx.compose.animation.SizeTransform(clip = false)
            }, label = "question") { _ ->
                val q = me.q
                if (q != null) {
                    Row(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy((fs * 0.25f).dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        val st = luFont(fs).mono()
                        LuText("${q.prompt} =", st, colorHex(0xf3e2b8), maxLines = 1, minimumScaleFactor = 0.5f)
                        LuText(if (roundWinner == null) "?" else "${q.answer}", st,
                            colorHex(if (roundWinner == null) Lu.gold else if (roundWinner == side) Lu.mint else Lu.gold), maxLines = 1)
                    }
                }
            }
            Feedback(me, side, roundWinner, Modifier.align(Alignment.TopCenter).offset(y = (-16).dp))
        }
    }
}

/** The little flag on the tablet's corner: a point won, too slow, or locked out. */
@Composable
private fun Feedback(me: DuelPlayer, side: DuelSide, roundWinner: DuelSide?, modifier: Modifier) {
    Box(modifier) {
        AnimatedVisibility(roundWinner != null, enter = fadeIn() + LudusMotion.enter(scaleIn(initialScale = 0.4f)),
            exit = fadeOut() + LudusMotion.exit(scaleOut(targetScale = 0.4f))) {
            val last = remember { arrayOfNulls<DuelSide>(1) }
            roundWinner?.let { last[0] = it }
            val mine = last[0] == side
            Row(Modifier
                .dropShadow(RoundedCornerShape(50), Color.Black.opacity(0.3f), 4.dp, y = 2.dp)
                .drawBehind { drawRoundRect(colorHex(if (mine) Lu.mint else 0xf3e2b8), cornerRadius = CornerRadius(size.height / 2)) }
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .testTag("duel.${side.rawValue}.${if (mine) "point" else "slow"}"),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val c = colorHex(if (mine) 0x173d1a else 0x4a2a12)
                if (mine) {
                    ShieldGlyph(22f, c, filled = true)
                    LuText("+1", luFont(22f), c)
                } else {
                    LuText("Too slow — next one!", luFont(17f), c, maxLines = 1)
                }
            }
        }
        AnimatedVisibility(roundWinner == null && me.locked, enter = fadeIn() + LudusMotion.enter(scaleIn(initialScale = 0.6f)),
            exit = fadeOut() + LudusMotion.exit(scaleOut(targetScale = 0.6f))) {
            Row(Modifier
                .dropShadow(RoundedCornerShape(50), Color.Black.opacity(0.3f), 4.dp, y = 2.dp)
                .drawBehind { drawRoundRect(colorHex(Lu.coral), cornerRadius = CornerRadius(size.height / 2)) }
                .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.runtime.key(me.lockID) { DuelLockRing() }
                LuText("Oops! Wait a moment…", luFont(16f, Heavy), Color.White, maxLines = 1)
            }
        }
    }
}

internal enum class StoneLook { normal, dim, crossed, won, shown }

/** An answer: a marble stone with a dark ledge. Fires the moment a finger lands on it. */
@Composable
private fun DuelStone(value: Int, look: StoneLook, height: Float, id: String, maxWidth: Float, action: () -> Unit) {
    val ledge = 7f
    var down by remember { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }
    val face = when (look) {
        StoneLook.normal, StoneLook.dim -> listOf(0xfbf4e2, 0xe6d6b2)
        StoneLook.crossed -> listOf(0xeea08f, Lu.coral)
        StoneLook.won -> listOf(0xa4e0a0, Lu.mint)
        StoneLook.shown -> listOf(0xfff1c0, Lu.gold)
    }
    val base = when (look) {
        StoneLook.normal, StoneLook.dim -> 0x9c8158
        StoneLook.crossed -> 0x9a3b28
        StoneLook.won -> 0x2f7a39
        StoneLook.shown -> 0xb98a1e
    }
    LaunchedEffect(look) {
        if (look == StoneLook.crossed && !LudusMotion.reduced) {   // Reduce Motion: the ✗ and colour say it, no shake
            repeat(5) { k -> shake.animateTo(if (k % 2 == 0) 8f else 0f, linear(0.05)) }
            delay(ms(0.05))
            shake.snapTo(0f)
        }
    }
    val spec = LudusMotion.anim(swiftSpring<Float>(0.25, 0.55))
    val alpha by animateFloatAsState(if (look == StoneLook.dim) 0.45f else 1f, spec, label = "dim")
    val grow by animateFloatAsState(if (look == StoneLook.won) 1.06f else 1f, spec, label = "won")
    val sink by animateFloatAsState(if (down && look == StoneLook.normal) ledge else 0f, swiftSpring(0.25, 0.55), label = "sink")
    val r = 20f
    Box(Modifier
        .widthIn(max = maxWidth.dp)
        .fillMaxWidth()
        .height(height.dp)
        .graphicsLayer {
            this.alpha = alpha
            scaleX = grow; scaleY = grow
            translationX = shake.value * density
        }
        .dropShadow(RoundedCornerShape(r.dp), if (look == StoneLook.won) colorHex(Lu.mint).opacity(0.8f) else Color.Black.opacity(0.25f),
            (if (look == StoneLook.won) 14 else 6).dp, y = 4.dp)
        .testTag(id)
        .semantics { contentDescription = "$value" }
        // Touch-down, on this stone's own gesture: presses on the other half are independent.
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                down = true
                action()
                waitForUpOrCancellation()
                down = false
            }
        }
        .drawBehind {
            val k = density
            drawRoundRect(colorHex(base), Offset(0f, ledge * k), Size(size.width, size.height - ledge * k), CornerRadius(r * k))
        }) {
        Box(Modifier
            .fillMaxWidth()
            .height((height - ledge).dp)
            .graphicsLayer { translationY = sink * density }
            .answerMark(when (look) { StoneLook.crossed -> AnswerVerdict.wrong; StoneLook.won, StoneLook.shown -> AnswerVerdict.right; else -> null },
                min(30f, max(22f, height * 0.28f)).dp)
            .drawBehind {
                val k = density
                drawRoundRect(Brush.verticalGradient(face.map { colorHex(it) }), cornerRadius = CornerRadius(r * k))
                // the top lip: a white rim fading out by the middle
                clipRect(bottom = size.height / 2) {
                    drawRoundRect(Brush.verticalGradient(listOf(Color.White.opacity(0.7f), Color.Transparent), endY = size.height / 2),
                        Offset(0.75f * k, 0.75f * k), Size(size.width - 1.5f * k, size.height - 1.5f * k), CornerRadius(r * k), style = Stroke(1.5f * k))
                }
            }, contentAlignment = Alignment.Center) {
            LuText("$value", luFont(min(height * 0.48f, if (maxWidth > 220) 72f else 58f)).mono(),
                colorHex(if (look == StoneLook.crossed) 0x5a1e12 else Lu.inkDark), Modifier.padding(horizontal = 6.dp),
                maxLines = 1, minimumScaleFactor = 0.5f)
            if (look == StoneLook.crossed) Symbol("xmark", height * 0.5f, colorHex(0x5a1e12).opacity(0.45f), weight = Heavy)
        }
    }
}

/** The lockout countdown: a ring that drains over the lockout. */
@Composable
private fun DuelLockRing() {
    val left = remember { Animatable(1f) }
    LaunchedEffect(Unit) { left.animateTo(0f, linear(DuelModel.lockSeconds)) }
    Spacer(Modifier.size(20.dp).drawBehind {
        val sw = 4 * density
        val r = size.minDimension / 2
        drawCircle(Color.White.opacity(0.3f), r - sw / 2 + sw / 2, style = Stroke(sw))
        drawArc(Color.White, -90f, 360f * left.value, false, style = Stroke(sw, cap = StrokeCap.Round))
    })
}

// MARK: Result — the victor's crossed swords, and a kind word for the other side

@Composable
private fun DuelResult(model: DuelModel, side: DuelSide, won: Boolean, onClose: () -> Unit) {
    val me = model[side]
    val them = model[side.other]
    val pop = remember { Animatable(if (LudusMotion.reduced) 1f else 0f) }
    LaunchedEffect(Unit) { delay(ms(0.15)); pop.animateTo(1f, swiftSpring(0.5, 0.55)) }
    val d = LocalDensity.current.density
    Column(Modifier
        .widthIn(max = 560.dp)
        .fillMaxSize()
        .dropShadow(RoundedCornerShape(26.dp), if (won) colorHex(Lu.gold).opacity(0.4f) else Color.Black.opacity(0.3f), 16.dp, y = 6.dp)
        .drawBehind {
            val r = CornerRadius(26 * density)
            drawRoundRect(colorHex(Lu.ground).opacity(0.82f), cornerRadius = r)
            drawRoundRect(colorHex(if (won) Lu.gold else Lu.goldLine), cornerRadius = r, style = Stroke((if (won) 3f else 1.5f) * density))
        }
        .padding(vertical = 18.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Spacer(Modifier.weight(1f))
        if (won) {
            LuText("⚔️", sysFont(64f), modifier = Modifier.graphicsLayer {
                val s = 0.3f + 0.7f * pop.value
                scaleX = s; scaleY = s; rotationZ = -25f * (1 - pop.value)
            })
            LuText("VICTOR!", goldLetters(luSerif(46f, FontWeight.Black).tracking(2f), 3f * d, 0.5f))
            LuText("${me.emblem} ${me.name} wins ${me.score}–${them.score}", luFont(20f, Heavy), colorHex(Lu.ink),
                maxLines = 1, minimumScaleFactor = 0.7f)
        } else {
            Box(Modifier
                .size(70.dp)
                .graphicsLayer { val s = 0.5f + 0.5f * pop.value; scaleX = s; scaleY = s }
                .drawBehind {
                    drawCircle(colorHex(me.wax))
                    drawCircle(luShade(me.wax, -50), style = Stroke(3 * density))
                }, contentAlignment = Alignment.Center) { LuText(me.emblem, sysFont(40f)) }
            LuText("Well fought!", luSerif(36f, FontWeight.Black).copy(shadow = Shadow(Color.Black.opacity(0.5f), Offset(0f, 3f * d), 0.1f)),
                colorHex(Lu.ink))
            LuText("${them.name} wins ${them.score}–${me.score} — rematch?", luFont(18f, Heavy), colorHex(Lu.inkDim),
                maxLines = 1, minimumScaleFactor = 0.7f)
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
            LudusButton("Rematch", Modifier.testTag("duel.${side.rawValue}.rematch")) { model.rematch() }
            Box(Modifier
                .height(54.dp)
                .drawBehind { drawRoundRect(colorHex(Lu.ground).opacity(0.75f), cornerRadius = CornerRadius(size.height / 2)) }
                .tap("Done", onClick = onClose)
                .testTag("duel.${side.rawValue}.done")
                .padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                LuText("Done", luFont(18f, FontWeight.Bold), colorHex(Lu.ink))
            }
        }
    }
}

// MARK: - The spina: the marble strip down the middle with both shield tallies

@Composable
private fun DuelSpina(model: DuelModel, modifier: Modifier) {
    val inSetup = model.phase == DuelPhase.setup
    Box(modifier
        .fillMaxWidth()
        .dropShadow(androidx.compose.ui.graphics.RectangleShape, Color.Black.opacity(0.35f), 8.dp)
        .drawBehind {
            val k = density
            // Marble with gilt edges.
            drawRect(Brush.verticalGradient(listOf(colorHex(0xe9dcc0), colorHex(0xf8f0dc), colorHex(0xe1d2b1))))
            drawRect(colorHex(Lu.goldLine), Offset.Zero, Size(size.width, 3 * k))
            drawRect(colorHex(Lu.gold).opacity(0.7f), Offset(0f, 5 * k), Size(size.width, k))
            drawRect(colorHex(Lu.goldLine), Offset(0f, size.height - 6 * k), Size(size.width, 3 * k))
            drawRect(colorHex(Lu.gold).opacity(0.7f), Offset(0f, size.height - k), Size(size.width, k))
            drawRect(colorHex(0xc9b48a).opacity(0.6f), Offset(0f, size.height / 2 - k / 2), Size(size.width, k))
        }) {
        Column(Modifier.fillMaxSize().padding(vertical = 6.dp)) {
            Box(Modifier.weight(1f).fillMaxWidth().graphicsLayer { rotationZ = 180f }, contentAlignment = Alignment.Center) {
                SpinaRow(model, DuelSide.top, inSetup)
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { SpinaRow(model, DuelSide.bottom, inSetup) }
        }
        Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier
                .size(44.dp)
                .drawBehind {
                    drawCircle(colorHex(0xd9c8a2))
                    drawCircle(colorHex(Lu.goldLine), style = Stroke(1.5f * density))
                }
                .tap("Close") { model.paused = true }
                .testTag("duel.close"), contentAlignment = Alignment.Center) {
                Symbol("xmark", 15f, colorHex(0x6a5434), weight = Heavy)
            }
            Spacer(Modifier.weight(1f))
            // The goal, readable from either end (numerals are symmetric enough: a plain VII).
            Box(Modifier.size(40.dp).drawBehind { drawCircle(colorHex(Lu.goldLine), style = Stroke(1.5f * density)) },
                contentAlignment = Alignment.Center) {
                LuText("${model.targetPoints}", luFont(18f), colorHex(0x6a5434))
            }
        }
    }
}

/** One player's line on the spina, facing them: the title while picking, then their tally. */
@Composable
private fun SpinaRow(model: DuelModel, side: DuelSide, inSetup: Boolean) {
    if (inSetup) {
        Row(Modifier.padding(horizontal = 60.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val c = colorHex(0x6a4a1c)
            HalfShield(19f, c, leftHalf = true)
            LuText("DUEL IN THE ARENA", luSerif(19f, FontWeight.Black).tracking(2f), c, Modifier.weight(1f, fill = false),
                maxLines = 1, minimumScaleFactor = 0.7f)
            HalfShield(19f, c, leftHalf = false)
        }
    } else {
        val p = model[side]
        val leading = p.score > model[side.other].score
        Row(Modifier.padding(horizontal = 60.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            for (i in 0 until model.targetPoints) {
                val got = i < p.score
                // A shield per point won (the arcade's laurels mean games won, not duel points).
                val k by animateFloatAsState(if (got) 1.1f else 0.9f, swiftSpring(0.35, 0.5), label = "shield")
                Box(Modifier.graphicsLayer { scaleX = k; scaleY = k }) {
                    if (got) ShieldGlyph(22f, colorHex(Lu.gold).opacity(0.8f), filled = true, modifier = Modifier.graphicsLayer {
                        // a soft gold glow behind the won shield (`.shadow(color: gold, radius: 4)`)
                        scaleX = 1.15f; scaleY = 1.15f; alpha = 0.6f
                    })
                    ShieldGlyph(22f, colorHex(if (got) (if (side == DuelSide.top) model.top.wax else model.bottom.wax) else 0xb8a57c), filled = got)
                }
            }
            LuText("${p.score}", luFont(22f).mono(), colorHex(if (leading) 0x9a6a08 else 0x6a5434),
                Modifier.widthIn(min = 28.dp).testTag("duel.${side.rawValue}.score"), align = TextAlign.Center)
        }
    }
}

/** SF `shield.fill` / `shield` (drawn: core/SymbolsExtra.kt). */
@Composable
private fun ShieldGlyph(size: Float, color: Color, filled: Boolean, modifier: Modifier = Modifier) {
    Symbol(if (filled) "shield.fill" else "shield", size, color, modifier)
}

/** SF `shield.lefthalf.filled` / `shield.righthalf.filled`: an outlined shield, one half filled. */
@Composable
private fun HalfShield(size: Float, color: Color, leftHalf: Boolean) {
    Symbol(if (leftHalf) "shield.lefthalf.filled" else "shield.righthalf.filled", size, color)
}

/** ✕ on the spina: are we really leaving? */
@Composable
private fun DuelLeaveCard(onStay: () -> Unit, onLeave: () -> Unit) {
    Box(Modifier
        .fillMaxSize()
        .drawBehind { drawRect(Color.Black.opacity(0.7f)) }
        .pointerInput(Unit) { awaitEachGesture { awaitFirstDown() } },
        contentAlignment = Alignment.Center) {
        Column(Modifier
            .widthIn(max = 400.dp).fillMaxWidth()   // iOS: .padding(24).frame(maxWidth: 400) — no outer margin
            // iOS's luGlass here is a blurring material over the busy arena: the chips and their
            // words behind it melt into a dark wash. luGlass's tint (no blur) left them readable
            // through the card, so this card takes the wash's own colour, measured off iOS (≈ #2E2A26),
            // nearly opaque, with luGlass's rim.
            .drawBehind {
                val r = CornerRadius(24.dp.toPx())
                drawRoundRect(Color(0xFF2E2A26).opacity(0.98f), cornerRadius = r)
                val w = 1.dp.toPx()
                drawRoundRect(Color.White.opacity(0.22f), topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w),
                    cornerRadius = CornerRadius(max(0f, r.x - w / 2)), style = Stroke(w))
            }
            .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            LuText("Leave the duel?", luSerif(30f, FontWeight.Black), colorHex(Lu.ink))
            LudusButton("Keep playing", fullWidth = true, onClick = onStay)
            Box(Modifier.heightIn(min = 30.dp).tap("Leave the arena", onClick = onLeave).testTag("duel.leave"), contentAlignment = Alignment.Center) {
                LuText("Leave the arena", luFont(16f, FontWeight.Bold), colorHex(Lu.inkDim))
            }
        }
    }
}

// MARK: - The arena floor from above

@Composable
private fun DuelArena(topWax: Int, bottomWax: Int) {
    Box(Modifier.fillMaxSize()) {
        Spacer(Modifier.matchParentSize().clipToBounds().drawBehind {
            val w = size.width
            val h = size.height
            drawRect(Brush.radialGradient(listOf(colorHex(0xe6c48a), colorHex(0xcf9f5e)), radius = max(w, h) * 0.6f))
            // Raked rings around the centre, as the arena hands leave the sand.
            for (i in 1 until 9) {
                val ew = w * 0.24f * i
                val eh = h * 0.16f * i
                drawOval(colorHex(0x9c7440).opacity(0.16f), Offset((w - ew) / 2, (h - eh) / 2), Size(ew, eh), style = Stroke(2 * density))
            }
            // Each player's colours wash in from their own end.
            drawRect(Brush.verticalGradient(listOf(colorHex(topWax).opacity(0.3f), Color.Transparent), startY = 0f, endY = h * 0.22f))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, colorHex(bottomWax).opacity(0.3f)), startY = h * 0.78f, endY = h))
            val r0 = min(w, h) * 0.3f
            val r1 = max(w, h) * 0.75f
            drawRect(Brush.radialGradient(0f to Color.Transparent, r0 / r1 to Color.Transparent, 1f to colorHex(0x5a3414).opacity(0.3f), radius = r1))
        })
        // The stands' awning at both ends, scallops pointing in at the sand.
        DuelAwning(Modifier.align(Alignment.TopCenter).graphicsLayer { rotationZ = 180f })
        DuelAwning(Modifier.align(Alignment.BottomCenter))
    }
}

/** A strip of red-and-cream scallops along an edge (points up, toward the sand above it). */
@Composable
private fun DuelAwning(modifier: Modifier) {
    Spacer(modifier.fillMaxWidth().height(18.dp).drawBehind {
        val n = max(8, (size.width / density / 46).toInt())
        val sw = size.width / n
        // .shadow(color: .black.opacity(0.35), radius: 4, y: -2)
        for (pass in 0..1) for (i in 0 until n) {
            val x0 = i * sw
            val r = androidx.compose.ui.geometry.Rect(x0, 0f, x0 + sw, size.height)
            val p = Path().apply {
                moveTo(r.left, r.bottom)
                lineTo(r.left, r.bottom - r.height * 0.6f)
                quadraticTo(r.center.x, r.top - r.height * 0.5f, r.right, r.bottom - r.height * 0.6f)
                lineTo(r.right, r.bottom)
                close()
            }
            if (pass == 0) {
                drawContext.canvas.save()
                drawContext.canvas.translate(0f, -2 * density)
                drawPath(p, Color.Black.opacity(0.18f))
                drawContext.canvas.restore()
            } else drawPath(p, colorHex(if (i % 2 == 0) 0xa8322a else 0xf0dfbd))
        }
    })
}

