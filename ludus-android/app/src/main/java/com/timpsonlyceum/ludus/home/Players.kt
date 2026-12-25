package com.timpsonlyceum.ludus.home

import com.timpsonlyceum.ludus.core.ludusSafeInsets
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.timpsonlyceum.ludus.core.AmbientArt
import com.timpsonlyceum.ludus.core.AmbientLayer
import com.timpsonlyceum.ludus.core.AmbientSprite
import com.timpsonlyceum.ludus.core.AmbientTrack
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusButton
import com.timpsonlyceum.ludus.core.LudusProfile
import com.timpsonlyceum.ludus.core.LudusProfiles
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.ambientBreath
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.linear
import com.timpsonlyceum.ludus.core.luCinzel
import com.timpsonlyceum.ludus.core.luGaramond
import com.timpsonlyceum.ludus.core.luShade
import com.timpsonlyceum.ludus.core.ms
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ShellVoice
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// MARK: - "Who's playing?" — the player picker (ProfilePickerView.swift)
//
// One wax seal per child on a parchment sheet in the Tabularium's red lacquer hall. Tap your seal:
// it stamps down and the arcade re-opens as you. The last seal, an empty impression, adds a player.
//
// Grown-ups: press and hold the small "Grown-ups" control for two seconds to manage players — then
// tapping a seal opens it to rename, re-emblem, re-colour or erase (never the last player).
//
// First use: a device that has never named anyone has no players (the one child's save just lives
// in `.standard`). Opening the picker then asks "Who has been playing so far?" first — that name
// becomes player one and keeps the save — and only then offers "Add a player".

internal object Pk {
    val red = colorHex(0x8f2a1e)
    val redDeep = colorHex(0x5e1812)
    val gold = colorHex(0xd9a944)
    val parchment = colorHex(0xf4e7c9)
    val parchment2 = colorHex(0xe6d1a3)
    val ink = colorHex(0x3a2412)
}

// MARK: Player seal (reusable)

/** A wax puddle: a circle whose edge swells and dips the way poured wax spreads (`WaxBlob`). */
fun waxBlobPath(size: Size): Path {
    val c = Offset(size.width / 2, size.height / 2)
    val r = min(size.width, size.height) / 2
    val p = Path()
    val steps = 120
    for (i in 0..steps) {
        val t = i.toDouble() / steps * 2 * PI
        val k = 0.935 + 0.03 * sin(9 * t + 0.4) + 0.018 * sin(5 * t + 2.1) + 0.012 * sin(13 * t)
        val x = c.x + (r * k * cos(t)).toFloat()
        val y = c.y + (r * k * sin(t)).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    return p
}

val WaxBlobShape = GenericShape { size, _ -> addPath(waxBlobPath(size)) }

/** A player's wax seal: their wax colour, a pressed rim and their emblem in the middle. Pure
 *  drawing (no assets), so any size works. */
@Composable
fun PlayerSeal(profile: LudusProfile, size: Float = 96f, modifier: Modifier = Modifier) =
    PlayerSeal(LudusProfiles.emblems.getOrElse(profile.emblem) { "🦁" },
        LudusProfiles.waxes.getOrElse(profile.wax) { LudusProfiles.waxes[0] }, size, modifier)

@Composable
fun PlayerSeal(emblem: String, wax: Int, size: Float = 96f, modifier: Modifier = Modifier) {
    Box(modifier
        .size(size.dp)
        .dropShadow(WaxBlobShape, Color.Black.opacity(0.3f), (size * 0.04f).dp, y = (size * 0.03f).dp)
        .drawBehind {
            val k = density
            val s = this.size
            val blob = waxBlobPath(s)
            drawPath(blob, Brush.radialGradient(listOf(luShade(wax, 38), colorHex(wax), luShade(wax, -55)),
                center = Offset(s.width * 0.36f, s.height * 0.3f), radius = size * 0.62f * k))
            drawPath(blob, luShade(wax, -70).opacity(0.5f), style = Stroke(max(0.5f, size * 0.008f) * k))
            // The pressed disc: shadowed at the top-left, caught by light at the bottom-right.
            val d = s.width * 0.7f
            val c = Offset(s.width / 2, s.height / 2)
            drawCircle(Brush.radialGradient(listOf(luShade(wax, -18), colorHex(wax)), center = c, radius = size * 0.36f * k), d / 2, c)
            drawCircle(Brush.linearGradient(listOf(luShade(wax, -75).opacity(0.75f), luShade(wax, 70).opacity(0.85f)),
                start = Offset(c.x - d / 2, c.y - d / 2), end = Offset(c.x + d / 2, c.y + d / 2)), d / 2, c,
                style = Stroke(max(1f, size * 0.03f) * k))
        }
        .semantics { },
        contentAlignment = Alignment.Center) {
        LuText(emblem, sysFont(size * 0.4f).copy(shadow = Shadow(luShade(wax, -80).opacity(0.55f),
            Offset(size * 0.006f, size * 0.012f), 0f)))
    }
}

/** `SealPressStyle`: seals sink a little under the finger (0.94, a quick spring). */
internal fun Modifier.sealPress(label: String? = null, enabled: Boolean = true, tag: String? = null, onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val k by animateFloatAsState(if (pressed) 0.94f else 1f, swiftSpring(0.2, 0.6), label = "seal")
    this
        .then(if (tag != null) Modifier.testTag(tag) else Modifier)
        .graphicsLayer { scaleX = k; scaleY = k }
        .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
        .clickable(src, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
}

// MARK: Whose map is it

/**
 * The current player's seal and name on the home screen: a child sees at a glance whose save this
 * is, and a tap opens "Who's playing?" to hand over. `compact` = the phone's corner (seal over a
 * name tag); otherwise a wide plate for the sideways tablet's side panel. Nothing until a player has
 * been named.
 */
@Composable
fun PlayerChip(compact: Boolean = true, modifier: Modifier = Modifier) {
    val p = LudusProfiles.current ?: return
    val open = { Haptics.tap(); Sfx.play(SfxKind.tick); LudusProfiles.showPicker = true }
    if (compact) {
        Column(modifier
            .width(66.dp)
            .sealPress("Playing: ${p.name}. Who's playing?", tag = "player-chip", onClick = open),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy((-6).dp)) {
            PlayerSeal(p, 50f)
            Box(Modifier
                .widthIn(max = 66.dp).fillMaxWidth()   // .frame(maxWidth: 66): the capsule is 66 wide
                .dropShadow(RoundedCornerShape(50), Color.Black.opacity(0.35f), 2.dp, y = 1.dp)
                .drawBehind {
                    drawRoundRect(Pk.parchment, cornerRadius = CornerRadius(size.height / 2))
                    val w = density
                    drawRoundRect(Pk.gold, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(size.height / 2 - w / 2), style = Stroke(w))
                }
                .padding(horizontal = 6.dp, vertical = 2.dp)) {
                LuText(p.name.uppercase(), luCinzel(12f, bold = true).tracking(0.4f), Pk.ink, maxLines = 1, minimumScaleFactor = 0.6f)
            }
        }
    } else {
        Row(modifier
            .widthIn(max = 320.dp)
            .sealPress("Playing: ${p.name}. Who's playing?", tag = "player-chip", onClick = open)
            .drawBehind {
                drawRoundRect(Pk.redDeep.opacity(0.6f), cornerRadius = CornerRadius(size.height / 2))
                val w = 1.2f * density
                drawRoundRect(Pk.gold.opacity(0.6f), Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(size.height / 2 - w / 2), style = Stroke(w))
            }
            .padding(start = 6.dp, end = 18.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            PlayerSeal(p, 68f)
            Column(Modifier.weight(1f, fill = false)) {
                LuText(p.name.uppercase(), luCinzel(24f), Pk.parchment, maxLines = 1, minimumScaleFactor = 0.6f)
                LuText(if (LudusProfiles.all.size > 1) "Tap to switch player" else "Tap to add a player",
                    luGaramond(16f, semibold = true), Pk.gold, maxLines = 1)
            }
            Spacer(Modifier.weight(0.001f))
        }
    }
}

/** A page that hides the status bar still keeps the status bar's room at the top (iOS keeps its
 *  safe area under a hidden status bar), so its back button never hugs the screen's top edge. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
internal val pageInsets: WindowInsets
    @Composable get() = ludusSafeInsets.union(WindowInsets.statusBarsIgnoringVisibility)

/** iOS `.statusBarHidden(true)` for a full-screen page. */
@Composable
internal fun HideStatusBar() {
    val view = LocalView.current
    DisposableEffect(Unit) {
        val window = (view.context as? Activity)?.window
        val c = window?.let { WindowCompat.getInsetsController(it, view) }
        c?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c?.hide(WindowInsetsCompat.Type.statusBars())
        onDispose { c?.show(WindowInsetsCompat.Type.statusBars()) }
    }
}

// MARK: - The picker

internal sealed class EditorMode {
    data object first : EditorMode()          // naming the child who has been playing (becomes player one)
    data object add : EditorMode()
    data class edit(val p: LudusProfile) : EditorMode()
}

private sealed class Tile(val id: String) {
    class Player(val p: LudusProfile) : Tile(p.id)
    data object Add : Tile("+add")
    data object Unnamed : Tile("+unnamed")
}

@Composable
fun ProfilePickerView(onClose: () -> Unit = { LudusProfiles.showPicker = false }) {
    val profiles = LudusProfiles
    var editing by remember { mutableStateOf<EditorMode?>(null) }
    var manage by remember { mutableStateOf(false) }             // grown-ups mode: seals open the editor
    var stamping by remember { mutableStateOf<String?>(null) }   // the seal mid-stamp (input frozen meanwhile)
    var fresh by remember { mutableStateOf<String?>(null) }      // a just-added seal (stamps in)
    val shown = remember { Animatable(0f) }
    HideStatusBar()
    // System Back = the ✕ of whatever is up: the editor, else the picker (unless a choice is required).
    BackHandler {
        if (editing != null) editing = null
        else if (!profiles.mustPick) { Haptics.light(); Sfx.play(SfxKind.tick); onClose() }
    }
    LaunchedEffect(Unit) {
        // Never named anyone: the first question is who has been playing so far.
        if (profiles.all.isEmpty()) editing = EditorMode.first
        else if (profiles.all.size > 1) Main.after(0.5) { ShellVoice.say("Who's playing? Tap your seal!") }
        shown.animateTo(1f, swiftSpring(0.55, 0.8))
    }
    DisposableEffect(Unit) { onDispose { ShellVoice.stop() } }

    fun tap(p: LudusProfile) {
        if (manage) {
            Haptics.tap(0.5); Sfx.play(SfxKind.tick)
            editing = EditorMode.edit(p)
            return
        }
        // The stamp: the seal presses down with a thud, the gilt ring closes in, then the arcade
        // re-opens as this player.
        Sfx.play(SfxKind.thud); Haptics.tap(1.0)
        stamping = p.id
        Main.after(0.18) { Sfx.play(SfxKind.sparkle, 0.6f) }
        Main.after(0.5) {
            Haptics.success()
            profiles.select(p.id)
        }
    }

    BoxWithConstraints(Modifier
        .fillMaxSize()
        .testTag("picker")
        .pointerInput(Unit) { detectTapGestures { } }
        .drawBehind {
            drawRect(Brush.verticalGradient(listOf(Pk.red, Pk.redDeep)))
            drawRect(Brush.radialGradient(listOf(colorHex(0xd9a944).opacity(0.16f), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.3f), radius = max(size.width, size.height) * 0.6f))
        }) {
        val w = maxWidth.value
        val h = maxHeight.value
        val wide = w > h
        val dd = androidx.compose.ui.platform.LocalDensity.current
        // iOS's GeometryReader is the safe area (above the keyboard when it's up)
        val sd = pageInsets
        val safeH = h - (sd.getTop(dd) + sd.getBottom(dd)) / dd.density
        Column(Modifier.fillMaxSize().windowInsetsPadding(pageInsets)) {
            // the back button (not while a choice is required)
            Row(Modifier.padding(horizontal = 16.dp).padding(top = 6.dp).height(44.dp)) {
                if (!profiles.mustPick) {
                    Box(Modifier
                        .size(44.dp)
                        .drawBehind {
                            drawCircle(Pk.redDeep)
                            val sw = 1.5f * density
                            drawCircle(Pk.gold, radius = size.minDimension / 2 - sw / 2, style = Stroke(sw))
                        }
                        .tap("Back") { Haptics.light(); Sfx.play(SfxKind.tick); onClose() }
                        .testTag("close-picker"),
                        contentAlignment = Alignment.Center) {
                        Symbol("chevron.left", 17f, Pk.gold, weight = FontWeight.ExtraBold)
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                Column(Modifier
                    .fillMaxWidth()
                    // centred when it fits — in the space above the keyboard, as iOS's keyboard-avoiding
                    // GeometryReader is (else the seals sit low and peek out under an open editor)
                    .heightIn(min = (safeH - 140).coerceAtLeast(0f).dp)
                    .padding(bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (wide) 14.dp else 18.dp, Alignment.CenterVertically)) {
                    PickerTitle(manage)
                    Sheet(width = min(w - 32, if (wide) 1040f else 640f), k = if (wide && w >= 900) 1.3f else 1f,
                        manage = manage, stamping = stamping, fresh = fresh,
                        modifier = Modifier.graphicsLayer {
                            alpha = shown.value.coerceIn(0f, 1f)
                            translationY = (1 - shown.value) * 20 * density
                        },
                        onTap = ::tap,
                        onAdd = { first -> Haptics.tap(0.5); Sfx.play(SfxKind.tick); editing = if (first) EditorMode.first else EditorMode.add })
                }
            }
            Box(Modifier.fillMaxWidth().padding(bottom = 10.dp), contentAlignment = Alignment.Center) {
                if (manage) {
                    Box(Modifier
                        .height(44.dp)
                        .drawBehind { drawRoundRect(Pk.gold, cornerRadius = CornerRadius(size.height / 2)) }
                        .tap("Done") { Haptics.light(); Sfx.play(SfxKind.tick); manage = false }
                        .testTag("grownups-done")
                        .padding(horizontal = 30.dp), contentAlignment = Alignment.Center) {
                        LuText("DONE", luCinzel(15f).tracking(1.5f), Pk.redDeep)
                    }
                } else if (profiles.all.isNotEmpty()) {
                    HoldToUnlock { Haptics.success(); Sfx.play(SfxKind.sparkle, 0.6f); manage = true }
                }
            }
        }
        AnimatedVisibility(editing != null, enter = fadeIn(easeOut(0.2)) + scaleIn(easeOut(0.2), 0.96f),
            exit = fadeOut(easeOut(0.2)) + scaleOut(easeOut(0.2), 0.96f)) {
            val last = remember { arrayOfNulls<EditorMode>(1) }
            editing?.let { last[0] = it }
            last[0]?.let { mode ->
                PlayerEditor(mode, wide) { added ->
                    editing = null
                    if (added != null) fresh = added
                }
            }
        }
    }
}

@Composable
private fun PickerTitle(manage: Boolean) {
    val subtitle = if (manage) "Tap a seal to rename it, change it, or erase it." else when (LudusProfiles.all.size) {
        0 -> "First, tell us who has been playing so far."
        1 -> "Now add everyone else who plays — or tap your seal to keep going."
        else -> "Tap your seal."
    }
    Column(Modifier.padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LuText("QUIS LUDIT?", luCinzel(13f, bold = true).tracking(3f), Pk.gold)
        LuText(if (manage) "Change a player" else "Who’s playing?", luCinzel(32f), Pk.parchment, maxLines = 1, minimumScaleFactor = 0.6f)
        LuText(subtitle, luGaramond(19f, semibold = true), Pk.parchment.opacity(0.85f), Modifier.padding(horizontal = 24.dp),
            align = TextAlign.Center)
    }
}

/** The sheet of seals. `k` scales the seals and names up on a sideways tablet. */
@Composable
private fun Sheet(width: Float, k: Float, manage: Boolean, stamping: String?, fresh: String?, modifier: Modifier,
                  onTap: (LudusProfile) -> Unit, onAdd: (first: Boolean) -> Unit) {
    val profiles = LudusProfiles
    val tileW = 148 * k
    val gap = 10f
    val inner = width - 28
    val items: List<Tile> = if (profiles.all.isEmpty()) listOf(Tile.Unnamed)
        else profiles.all.map { Tile.Player(it) } + (if (manage) emptyList() else listOf(Tile.Add))
    // As many columns as fit, then evened out so the last row isn't a lone straggler (6 → 3 + 3).
    val fit = max(1, min(items.size, ((inner + gap) / (tileW + gap)).toInt()))
    val rowCount = (items.size + fit - 1) / fit
    val cols = (items.size + rowCount - 1) / rowCount
    val rows = items.chunked(cols)
    // Hugs its seals (a couple of players shouldn't float on a wide empty sheet).
    val sheetW = min(width, max(340f, cols * (tileW + gap) - gap + 28 + 48))
    Column(modifier
        .width(sheetW.dp)
        .dropShadow(RoundedCornerShape(18.dp), Color.Black.opacity(0.35f), 10.dp, y = 5.dp)
        .drawBehind { drawParchment(18f, 15f) }
        .padding(vertical = 22.dp, horizontal = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        for (row in rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap.dp), verticalAlignment = Alignment.Top) {
                for (t in row) Box(Modifier.width(tileW.dp)) { SealTile(t, k, manage, stamping, fresh, onTap, onAdd) }
            }
        }
    }
}

/** The parchment: a top-to-bottom wash, a gold rule and a fainter inner rule. */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawParchment(r: Float, inner: Float) {
    val k = density
    drawRoundRect(Brush.verticalGradient(listOf(Pk.parchment, Pk.parchment2)), cornerRadius = CornerRadius(r * k))
    // SwiftUI `.stroke` straddles the edge
    drawRoundRect(Pk.gold, cornerRadius = CornerRadius(r * k), style = Stroke(1.5f * k))
    val p = 3 * k
    drawRoundRect(Pk.gold.opacity(0.4f), Offset(p, p), Size(size.width - 2 * p, size.height - 2 * p), CornerRadius(inner * k), style = Stroke(0.75f * k))
}

@Composable
private fun SealTile(t: Tile, k: Float, manage: Boolean, stamping: String?, fresh: String?,
                     onTap: (LudusProfile) -> Unit, onAdd: (first: Boolean) -> Unit) {
    val profiles = LudusProfiles
    when (t) {
        is Tile.Player -> {
            val p = t.p
            val now = !profiles.mustPick && p.id == profiles.currentID
            val stamp by animateFloatAsState(if (stamping == p.id) 1f else 0f, swiftSpring(0.22, 0.45), label = "stamp")
            // A just-added seal drops onto the sheet like a stamp.
            val land = remember { Animatable(if (fresh == p.id) 0f else 1f) }
            LaunchedEffect(Unit) {
                if (land.value < 1f) {
                    launch { delay(ms(0.4)); Sfx.play(SfxKind.thud); Haptics.tap(0.9) }
                    delay(ms(0.25))
                    land.animateTo(1f, swiftSpring(0.32, 0.55))
                }
            }
            Column(Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val s = 1.7f - 0.7f * land.value
                    scaleX = s; scaleY = s
                    alpha = land.value.coerceIn(0f, 1f)
                }
                .sealPress(if (manage) "Change ${p.name}" else p.name, enabled = stamping == null, tag = "seal-${p.name}") { onTap(p) }
                .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size((124 * k).dp), contentAlignment = Alignment.Center) {
                    PlayerSeal(p, 112 * k, Modifier.graphicsLayer { val s = 1f - 0.1f * stamp; scaleX = s; scaleY = s })
                    Spacer(Modifier
                        .size((124 * k).dp)
                        .graphicsLayer { val s = 1.25f - 0.25f * stamp; scaleX = s; scaleY = s; alpha = stamp.coerceIn(0f, 1f) }
                        .drawBehind { drawCircle(Pk.gold, style = Stroke(3 * density)) })
                    if (manage) {
                        Box(Modifier
                            .align(Alignment.TopEnd)
                            .graphicsLayer { translationX = 4 * density; translationY = -2 * density }
                            .size(32.dp)
                            .drawBehind {
                                drawCircle(Pk.red)
                                val sw = 1.5f * density
                                drawCircle(Pk.gold, radius = size.minDimension / 2 - sw / 2, style = Stroke(sw))
                            }, contentAlignment = Alignment.Center) {
                            Symbol("pencil", 14f, Pk.parchment, weight = FontWeight.Black)
                        }
                    }
                }
                LuText(p.name.uppercase(), luCinzel(21 * k), Pk.ink, maxLines = 1, minimumScaleFactor = 0.6f)
                LuText(if (now) "PLAYING NOW" else " ", luCinzel(12 * k, bold = true).tracking(1.2f), Prov.red)
            }
        }
        Tile.Add, Tile.Unnamed -> {
            val first = t is Tile.Unnamed
            Column(Modifier
                .fillMaxWidth()
                .sealPress(if (first) "Name the player who has been playing" else "Add a player", enabled = stamping == null,
                    tag = if (first) "name-first-player" else "add-player") { onAdd(first) }
                .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size((124 * k).dp), contentAlignment = Alignment.Center) {
                    BeckonSeal(if (first) "questionmark" else "plus", 100 * k, beckoning = profiles.all.size <= 1)
                }
                LuText(if (first) "NAME ME" else "ADD A PLAYER", luCinzel((if (first) 21f else 17f) * k), Pk.ink.opacity(0.75f),
                    maxLines = 1, minimumScaleFactor = 0.6f)
                LuText(" ", luCinzel(12 * k, bold = true))
            }
        }
    }
}

/** An empty seal (a dashed ring and a ? or +). When it's the one to tap next it breathes. */
@Composable
private fun BeckonSeal(symbol: String, d: Float, beckoning: Boolean) {
    val draw: androidx.compose.ui.graphics.drawscope.DrawScope.(Size) -> Unit = { s ->
        drawCircle(Pk.ink.opacity(0.07f), s.width / 2, Offset(s.width / 2, s.height / 2))
        drawCircle(Pk.ink.opacity(0.35f), s.width / 2 - 1.25f, Offset(s.width / 2, s.height / 2),
            style = Stroke(2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 6f))))
    }
    Box(Modifier.size(d.dp), contentAlignment = Alignment.Center) {
        if (beckoning) {
            val art = remember(d) { AmbientArt(Size(d, d)) { s -> draw(s) } }
            Box(Modifier.size(d.dp)) {
                AmbientLayer(Modifier.size(d.dp), fps = 30.0) { size ->
                    listOf(AmbientSprite(art, Offset(size.width / 2, size.height / 2), tracks = listOf(
                        AmbientTrack("transform.scale", 1.8) { 1 + 0.06 * ambientBreath(it, 1.8) })))
                }
                BreathingSymbol(symbol, d)
            }
        } else {
            PtCanvas(Modifier.size(d.dp)) { s -> draw(s) }
            BeckonGlyph(symbol)
        }
    }
}

/** The ? or + on a breathing seal, swelling with it. */
@Composable
private fun BreathingSymbol(symbol: String, d: Float) {
    val t = com.timpsonlyceum.ludus.core.rememberAmbientTime(30.0, false)
    Box(Modifier.size(d.dp).graphicsLayer {
        val n = max(2, kotlin.math.round(1.8 * 30).toInt())
        val p = n / 30.0
        val idx = kotlin.math.floor(((t.value % p) + p) % p * 30)
        val s = (1 + 0.06 * ambientBreath(idx * p / n, 1.8)).toFloat()
        if (!com.timpsonlyceum.ludus.core.LudusMotion.reduced) { scaleX = s; scaleY = s }
    }, contentAlignment = Alignment.Center) {
        BeckonGlyph(symbol)
    }
}

/** The small "Grown-ups" control: hold it for two seconds (a gilt ring fills) to unlock. */
@Composable
private fun HoldToUnlock(action: () -> Unit) {
    val fill = remember { Animatable(0f) }
    var hint by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Column(Modifier
        .testTag("grownups")
        .semantics { contentDescription = "Grown-ups: hold for two seconds to manage players" }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                hint = true
                val job = scope.launch {
                    fill.snapTo(0f)
                    fill.animateTo(1f, linear(2.0))
                    fill.snapTo(0f)
                    action()
                }
                // released (or slid > 30 pt away) before two seconds: the ring drains
                while (true) {
                    val e = awaitPointerEvent()
                    val c = e.changes.firstOrNull { it.id == down.id } ?: break
                    if (!c.pressed) break
                    if ((c.position - down.position).getDistance() > 30 * density) break
                }
                if (job.isActive) {
                    job.cancel()
                    scope.launch { fill.animateTo(0f, easeOut(0.2)) }
                }
            }
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier
            .height(40.dp)
            .drawBehind {
                drawRoundRect(Pk.redDeep.opacity(0.7f), cornerRadius = CornerRadius(size.height / 2))
                val w = density
                drawRoundRect(Pk.gold.opacity(0.35f), Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(size.height / 2 - w / 2), style = Stroke(w))
            }
            .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(26.dp).drawBehind {
                val sw = 2.5f * density
                val r = size.minDimension / 2 - sw / 2
                drawCircle(Pk.gold.opacity(0.3f), r, style = Stroke(sw))
                drawArc(Pk.gold, -90f, 360f * fill.value, false, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw),
                    style = Stroke(sw, cap = StrokeCap.Round))
            }, contentAlignment = Alignment.Center) {
                Symbol("lock.fill", 11f, Pk.gold, weight = FontWeight.Bold)
            }
            LuText("Grown-ups", luGaramond(15f, semibold = true), Pk.parchment.opacity(0.75f))
        }
        LuText("Hold for 2 seconds", luGaramond(12f), Pk.parchment.opacity(if (hint) 0.75f else 0f))
    }
}

// MARK: - Add / edit a player

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun PlayerEditor(mode: EditorMode, wide: Boolean, onDone: (String?) -> Unit) {
    val profiles = LudusProfiles
    val editingProfile = (mode as? EditorMode.edit)?.p
    var name by remember { mutableStateOf("") }
    var emblem by remember { mutableIntStateOf(0) }
    var wax by remember { mutableIntStateOf(0) }
    var confirmErase by remember { mutableStateOf(false) }
    var nameFocused by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    val clean = LudusProfiles.clean(name)
    // Phone, keyboard up: the card folds to the seal and the name, sitting just above the keyboard
    // (the pickers would otherwise be sliced by the short scroll); they come back when it goes down.
    val typing = WindowInsets.isImeVisible && !wide

    LaunchedEffect(mode) {
        if (editingProfile != null) {
            name = editingProfile.name; emblem = editingProfile.emblem % LudusProfiles.emblems.size
            wax = editingProfile.wax % LudusProfiles.waxes.size
        } else {
            // Something nobody else on this device has yet.
            val usedE = profiles.all.map { it.emblem }.toSet()
            val usedW = profiles.all.map { it.wax }.toSet()
            emblem = LudusProfiles.emblems.indices.firstOrNull { it !in usedE } ?: 0
            wax = LudusProfiles.waxes.indices.firstOrNull { it !in usedW } ?: 0
            delay(ms(0.35))
            runCatching { requester.requestFocus() }
        }
    }

    fun commit() {
        if (clean.isEmpty()) return
        focus.clearFocus()
        Sfx.play(SfxKind.win); Haptics.success()
        if (editingProfile != null) {
            profiles.update(editingProfile.copy(name = clean, emblem = emblem, wax = wax))
            onDone(null)
        } else {
            val p = profiles.add(clean, emblem, wax)
            onDone(p.id)
        }
    }

    val heading = when (mode) {
        EditorMode.first -> "Who has been playing so far?"
        EditorMode.add -> "A new player"
        is EditorMode.edit -> "Change ${mode.p.name}"
    }
    val note = when (mode) {
        EditorMode.first -> "Their coins, laurels and album stay theirs. Next you can add another player."
        EditorMode.add -> "A fresh start: their own coins, laurels and album."
        is EditorMode.edit -> null
    }
    val saveTitle = when (mode) { EditorMode.first -> "That’s me!"; EditorMode.add -> "Add player"; is EditorMode.edit -> "Save" }

    Box(Modifier
        .fillMaxSize()
        .drawBehind { drawRect(Color.Black.opacity(0.55f)) }
        .pointerInput(Unit) { detectTapGestures { focus.clearFocus() } }
        .windowInsetsPadding(ludusSafeInsets)
        .imePadding()
        .padding(horizontal = 14.dp, vertical = 18.dp),
        contentAlignment = if (typing) Alignment.BottomCenter else Alignment.Center) {
        Column(Modifier
            .widthIn(max = if (wide) 820.dp else 460.dp).fillMaxWidth()
            .dropShadow(RoundedCornerShape(20.dp), Color.Black.opacity(0.4f), 16.dp, y = 8.dp)
            .drawBehind { drawParchment(20f, 17f) }
            .pointerInput(Unit) { detectTapGestures { focus.clearFocus() } }
            .testTag("player-editor")) {
            // header
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (mode == EditorMode.first) LuText("STEP 1 OF 2", luCinzel(10.5f, bold = true).tracking(1.5f), Prov.red)
                    LuText(heading, luCinzel(if (wide) 24f else 21f), Pk.ink)
                    note?.let { LuText(it, luGaramond(15f), Pk.ink.opacity(0.7f)) }
                }
                // iOS: HStack { VStack; Spacer(minLength: 8); ✕ } — measured 16 pt between the words and the ✕
                Spacer(Modifier.width(16.dp))
                Box(Modifier
                    .size(40.dp)
                    .drawBehind { drawCircle(Pk.ink.opacity(0.08f)) }
                    .tap("Cancel") { Haptics.light(); Sfx.play(SfxKind.tick); onDone(null) }
                    .testTag("editor-cancel"), contentAlignment = Alignment.Center) {
                    Symbol("xmark", 15f, Pk.ink.opacity(0.6f), weight = FontWeight.ExtraBold)
                }
            }
            val scroll = rememberScrollState()
            LaunchedEffect(nameFocused) {
                if (nameFocused) { delay(ms(0.4)); /* keep the name field in view while typing */ }
            }
            Column(Modifier
                .weight(1f, fill = false)
                .verticalScroll(scroll)
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = 8.dp)) {
                val preview: @Composable () -> Unit = {
                    PlayerSeal(LudusProfiles.emblems[emblem], LudusProfiles.waxes[wax], if (wide) 132f else 108f)
                }
                val nameField: @Composable () -> Unit = {
                    Column(Modifier.padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        FieldLabel("NAME")
                        NameField(name, { v -> name = v.take(LudusProfiles.maxNameLength) }, "Your name", nameFocused,
                            onFocus = { nameFocused = it }, onDone = { focus.clearFocus() },
                            modifier = Modifier.fillMaxWidth().testTag("name-field"), onboarding = false, requester = requester)
                    }
                }
                val emblemPicker: @Composable () -> Unit = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FieldLabel("PICK AN ANIMAL")
                        EmblemGrid(emblem, 6f, 52f, 30f, tile = { i, sel, content ->
                            Box(Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .sealPress("Animal ${i + 1}") { Haptics.light(); Sfx.play(SfxKind.tick); emblem = i }
                                .drawBehind {
                                    val r = CornerRadius(12 * density)
                                    drawRoundRect(if (sel) colorHex(LudusProfiles.waxes[wax]).opacity(0.22f) else Color.White.opacity(0.35f), cornerRadius = r)
                                    val sw = (if (sel) 2.5f else 1f) * density
                                    drawRoundRect(if (sel) Pk.gold else Pk.ink.opacity(0.12f), Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw),
                                        CornerRadius(r.x - sw / 2), style = Stroke(sw))
                                }, contentAlignment = Alignment.Center) { content() }
                        }) { emblem = it }
                    }
                }
                val waxPicker: @Composable () -> Unit = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FieldLabel("PICK YOUR WAX")
                        Row(Modifier.fillMaxWidth()) {
                            for (i in LudusProfiles.waxes.indices) {
                                val hex = LudusProfiles.waxes[i]
                                Box(Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .sealPress("Wax color ${i + 1}") { Haptics.light(); Sfx.play(SfxKind.tick); wax = i },
                                    contentAlignment = Alignment.Center) {
                                    Spacer(Modifier.size(38.dp).drawBehind {
                                        drawPath(waxBlobPath(size), Brush.radialGradient(listOf(luShade(hex, 35), colorHex(hex), luShade(hex, -45)),
                                            center = Offset(size.width * 0.35f, size.height * 0.3f), radius = 26 * density))
                                    })
                                    if (wax == i) {
                                        Spacer(Modifier.size(47.dp).drawBehind { drawCircle(Pk.gold, style = Stroke(3 * density)) })
                                        Symbol("checkmark", 15f, Color.White, weight = FontWeight.Black)
                                    }
                                }
                            }
                        }
                    }
                }
                val eraseRow: @Composable () -> Unit = {
                    if (editingProfile != null) {
                        Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
                            if (profiles.all.size > 1) {
                                Row(Modifier
                                    .heightIn(min = 40.dp)
                                    .tap { Haptics.error(); confirmErase = true }
                                    .testTag("erase-player"),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Symbol("trash", 16f, Prov.red)   // iOS Label(systemImage: "trash")
                                    LuText("Erase ${editingProfile.name} and their save", luGaramond(16f, semibold = true), Prov.red)
                                }
                            } else {
                                LuText("The only player can’t be erased.", luGaramond(14f), Pk.ink.opacity(0.55f))
                            }
                        }
                    }
                }
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(26.dp), verticalAlignment = Alignment.Top) {
                        Column(Modifier.width(300.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)) { preview(); nameField() }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) { emblemPicker(); waxPicker(); eraseRow() }
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        preview(); nameField()
                        if (!typing) { emblemPicker(); waxPicker(); eraseRow() }
                    }
                }
            }
            // Docked under the scroll: with the keyboard up the card shrinks above it.
            Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 6.dp, bottom = 18.dp), contentAlignment = Alignment.Center) {
                Box(Modifier
                    .then(if (wide) Modifier.widthIn(max = 420.dp) else Modifier)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = if (clean.isEmpty()) 0.45f else 1f }
                    .testTag("save-player")) {
                    LudusButton(saveTitle, fullWidth = true) { commit() }
                }
            }
        }
    }
    if (confirmErase && editingProfile != null) {
        AlertDialog(
            onDismissRequest = { confirmErase = false },
            title = { Text("Erase ${editingProfile.name}?") },
            text = { Text("Their coins, laurels, levels and album will be gone for good. This can’t be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmErase = false
                    profiles.remove(editingProfile.id)
                    Haptics.tap(); onDone(null)
                }) { Text("Erase", color = Prov.red) }
            },
            dismissButton = { TextButton(onClick = { confirmErase = false }) { Text("Keep") } },
        )
    }
}

@Composable
private fun FieldLabel(s: String) {
    LuText(s, luCinzel(11f, bold = true).tracking(1.5f), Pk.ink.opacity(0.6f), Modifier.fillMaxWidth())
}


/** The ? or + of an empty seal at 38 pt heavy (the + drawn: SF's heavy plus is bolder than Material's). */
@Composable
private fun BeckonGlyph(symbol: String) {
    if (symbol != "plus") { Symbol(symbol, 38f, Pk.ink.opacity(0.55f), weight = FontWeight.ExtraBold); return }
    Spacer(Modifier.size(38.dp).drawBehind {
        val k = density
        val arm = 15f * k; val w = 5.6f * k
        val c = Offset(size.width / 2, size.height / 2)
        val col = Pk.ink.opacity(0.55f)
        val r = androidx.compose.ui.geometry.CornerRadius(w / 2)
        val p = Path().apply {
            addRoundRect(androidx.compose.ui.geometry.RoundRect(c.x - arm - w / 2, c.y - w / 2, c.x + arm + w / 2, c.y + w / 2, r))
            addRoundRect(androidx.compose.ui.geometry.RoundRect(c.x - w / 2, c.y - arm - w / 2, c.x + w / 2, c.y + arm + w / 2, r))
        }
        drawPath(p, col)   // one fill: the crossing isn't darkened twice
    })
}
