package com.timpsonlyceum.ludus.home

import com.timpsonlyceum.ludus.core.ludusSafeInsets
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.AmbientBob
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusButton
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusProfiles
import com.timpsonlyceum.ludus.core.LudusStore
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.luCinzel
import com.timpsonlyceum.ludus.core.luGaramond
import com.timpsonlyceum.ludus.core.ms
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ShellVoice
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.delay

// MARK: - First launch (Onboarding.swift)
//
// A brand-new install has nobody named and nothing played. Instead of dropping a 7-year-old onto a
// silent map, the arcade:
//   1. asks — out loud — "What's your name?" on a seal-making card (name, animal, wax colour);
//      a grown-up can skip it;
//   2. points a bobbing hand at the Temple and says "Tap the Temple…", then "Now tap PLAY!" when the
//      traveler arrives. Entering any world ends the tour.
// A player added later (from "Who's playing?") gets step 2 the first time they play. The flag is
// per player (`ludus_onboarded` in their save). Children who were already playing are never toured.
//
// DEBUG: LUDUS_NO_ONBOARD=1 turns it off; LUDUS_ONBOARD=1 forces it on (use with the empty sandbox
// LUDUS_DEMO_PLAYERS=0 to see the naming card); LUDUS_ONBOARD=temple: straight to the hand.

object Onboarding {
    /** `toTemple`: the hand points at the Temple's seal on the map. `toPlay`: the traveler has
     *  arrived and the hand points at PLAY on the arrival card. */
    enum class Stage { none, naming, toTemple, toPlay }

    var stage: Stage by mutableStateOf(Stage.none)
        private set

    const val doneKey = "ludus_onboarded"
    /** A grown-up skipped the naming card: don't ask for a name again on the next launch. */
    const val namingSkippedKey = "ludus_onboard_naming_skipped"
    /** The tour's hand is up (on the Temple or on PLAY). */
    val touring: Boolean get() = stage == Stage.toTemple || stage == Stage.toPlay

    /** Has this save played anything at all? */
    private val hasProgress: Boolean
        get() {
            if (LudusStore.denarii > 0) return true
            val d = LudusStore.defaults
            return d.keys.any { it.startsWith("ludus_lvl_") && d.integer(it) > 0 }
        }

    /** Decide on launch (and whenever the player changes). */
    fun start() {
        if (LudusDebug.has("LUDUS_NO_ONBOARD")) { stage = Stage.none; return }
        val forced = LudusDebug.has("LUDUS_ONBOARD")
        if (LudusDebug.env("LUDUS_ONBOARD") == "temple") { pointAtTemple(); return }
        if (!forced && listOf("LUDUS_GAME", "LUDUS_SCREEN", "LUDUS_WORLD", "LUDUS_TOUR", "LUDUS_ENTER").any { LudusDebug.has(it) }) {
            stage = Stage.none; return
        }
        val d = LudusStore.defaults
        if (d.bool(doneKey)) { stage = Stage.none; return }
        if (hasProgress && !forced) {
            d.set(doneKey, true)   // already playing before this existed
            stage = Stage.none
            return
        }
        val profiles = LudusProfiles
        stage = if (profiles.all.isEmpty() && !d.bool(namingSkippedKey)) {
            Stage.naming
        } else if (!profiles.showPicker) {
            pointAtTemple(); return
        } else {
            Stage.none        // the picker is up; we'll be asked again once someone is chosen
        }
    }

    fun named() = pointAtTemple()

    /** "Grown-up? Skip this": skips only the naming — the child still gets the hand to the Temple. */
    fun skip() {
        LudusStore.defaults.set(namingSkippedKey, true)
        ShellVoice.stop()
        pointAtTemple()
    }

    private fun pointAtTemple() {
        stage = Stage.toTemple
        Main.after(0.8) {
            if (stage != Stage.toTemple) return@after
            val name = LudusProfiles.current?.name
            ShellVoice.say("${name?.let { "Ave, $it! " } ?: ""}Tap the Temple to play your first game!")
        }
    }

    /** The traveler reached a landmark: the hand moves onto PLAY on its arrival card. */
    fun arrived(subject: String) {
        if (!touring) return
        stage = Stage.toPlay
        ShellVoice.say(if (subject == "Math") "Now tap PLAY!" else "Tap PLAY to go in!")
    }

    /** The arrival card went away without PLAY (closed, scrolled off, another seal tapped): the
     *  hand goes back to the Temple. */
    fun cardGone() {
        if (stage != Stage.toPlay) return
        stage = Stage.toTemple
    }

    /** The child went into a world: the tour is done. */
    fun entered() {
        if (!touring) return
        LudusStore.defaults.set(doneKey, true)
        stage = Stage.none
    }
}

/** The hand that points at the Temple on the first visit (and then at PLAY). */
@Composable
fun PointingHand(modifier: Modifier = Modifier, label: String = "TAP HERE") {
    AmbientBob(modifier.testTag("tour-hand").semantics { contentDescription = label.lowercase().replaceFirstChar { it.uppercase() } }) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            LuText("👆", sysFont(46f).copy(shadow = androidx.compose.ui.graphics.Shadow(Color.Black.opacity(0.4f), Offset(0f, 2f), 3f)))
            Box(Modifier
                .drawBehind {
                    drawRoundRect(Prov.red, cornerRadius = CornerRadius(size.height / 2))
                    val w = density
                    drawRoundRect(colorHex(0xc99a3a), Offset(w / 2, w / 2), Size(size.width - w, size.height - w),
                        CornerRadius(size.height / 2 - w / 2), style = Stroke(w))
                }
                .padding(horizontal = 10.dp, vertical = 4.dp)) {
                LuText(label, luCinzel(12f, bold = true).tracking(1.2f), colorHex(0xfff3d6), maxLines = 1)
            }
        }
    }
}

private val animalNames = listOf("lion", "eagle", "wolf", "dolphin", "owl", "horse",
    "elephant", "fox", "turtle", "bee", "octopus", "dragon")

/**
 * Step 1: make your seal. Spoken, big targets, a grown-up can type the name; a grown-up can skip.
 * A child who can't type yet just picks an animal: it stands in as the name ("Fox"), so "That's me!"
 * always works. The button stays docked above the keyboard; a tap outside the field closes it.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun OnboardingNameView() {
    var name by remember { mutableStateOf("") }
    var emblem by remember { mutableIntStateOf(0) }
    var wax by remember { mutableIntStateOf(0) }
    var focused by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val shown = remember { Animatable(0f) }
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        Main.after(0.6) { speakWelcome() }
        // LUDUS_FOCUS_NAME (debug): put the caret in the name field (keyboard up) without a tap.
        if (LudusDebug.has("LUDUS_FOCUS_NAME")) Main.after(1.0) { runCatching { requester.requestFocus() } }
        delay(ms(0.2))
        shown.animateTo(1f, swiftSpring(0.5, 0.6))
    }
    val clean = LudusProfiles.clean(name)
    val standIn = animalNames[emblem].replaceFirstChar { it.uppercase() }    // the animal, as a name
    val finalName = if (clean.isEmpty()) standIn else clean

    fun commit() {
        focus.clearFocus()
        Sfx.play(SfxKind.win); Haptics.success()
        LudusProfiles.add(finalName, emblem, wax)
        Onboarding.named()
    }

    BoxWithConstraints(Modifier
        .fillMaxSize()
        .testTag("onboarding")
        .drawBehind { drawRect(Brush.verticalGradient(listOf(colorHex(0x8f2a1e), colorHex(0x5e1812)))) }
        .pointerInput(Unit) { detectTapGestures { focus.clearFocus() } }) {
        val wide = maxWidth.value > 700
        // Phone, keyboard up: the animal and wax rows fold away (no row is cut by the short scroll).
        val typing = WindowInsets.isImeVisible && !wide
        Column(Modifier.fillMaxSize().windowInsetsPadding(ludusSafeInsets).imePadding()) {
            Column(Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.weight(1f))
                    Box(Modifier
                        .size(48.dp)
                        .drawBehind { drawCircle(colorHex(0xd9a944)) }
                        .tap("Say it again") { speakWelcome() },
                        contentAlignment = Alignment.Center) {
                        Symbol("speaker.wave.2.fill", 18f, colorHex(Lu.inkDark), weight = FontWeight.Bold)
                    }
                }
                LuText("AVE!", luCinzel(15f, bold = true).tracking(3f), colorHex(0xd9a944))
                LuText("What’s your name?", luCinzel(if (wide) 36f else 30f), colorHex(0xf4e7c9), align = TextAlign.Center)
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy((-10).dp)) {
                    val pop by animateFloatAsState(emblem.toFloat(), swiftSpring(0.3, 0.6), label = "emblem")
                    PlayerSeal(LudusProfiles.emblems[emblem], LudusProfiles.waxes[wax], size = if (wide) 150f else 124f,
                        modifier = Modifier.graphicsLayer {
                            val s = 0.4f + 0.6f * shown.value
                            scaleX = s; scaleY = s
                            @Suppress("UNUSED_EXPRESSION") pop
                        })
                    // The name the seal will carry — the animal's until one is typed.
                    Box(Modifier
                        .dropShadow(RoundedCornerShape(50), Color.Black.opacity(0.3f), 3.dp, y = 2.dp)
                        .drawBehind {
                            drawRoundRect(colorHex(0xf4e7c9), cornerRadius = CornerRadius(size.height / 2))
                            val w = 1.5f * density
                            drawRoundRect(colorHex(0xd9a944), Offset(w / 2, w / 2), Size(size.width - w, size.height - w),
                                CornerRadius(size.height / 2 - w / 2), style = Stroke(w))
                        }
                        .padding(horizontal = 16.dp, vertical = 5.dp)
                        .testTag("onboard-seal-name")) {
                        LuText(finalName.uppercase(), luCinzel(19f).tracking(1f), Prov.ink, maxLines = 1, minimumScaleFactor = 0.6f)
                    }
                }
                NameField(name, { v -> name = v.take(LudusProfiles.maxNameLength) }, "Type your name", focused,
                    onFocus = { focused = it }, onDone = { focus.clearFocus() },
                    modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().testTag("onboard-name"), requester = requester)
                if (!typing) EmblemGrid(emblem, spacing = 8f, cell = 56f, emoji = 32f, modifier = Modifier.widthIn(max = 480.dp)) { i ->
                    Haptics.light(); emblem = i; focus.clearFocus()
                    ShellVoice.say("The ${animalNames[i]}!")
                }
                if (!typing) Row(Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
                    for (i in LudusProfiles.waxes.indices) {
                        Box(Modifier
                            .weight(1f)
                            .height(50.dp)
                            .tap("Wax color ${i + 1}") { Haptics.light(); wax = i; focus.clearFocus() },
                            contentAlignment = Alignment.Center) {
                            Spacer(Modifier.size(36.dp).drawBehind { drawPath(waxBlobPath(size), colorHex(LudusProfiles.waxes[i])) })
                            if (wax == i) Spacer(Modifier.size(46.dp).drawBehind {
                                val w = 3 * density
                                drawCircle(colorHex(0xd9a944), radius = size.minDimension / 2, style = Stroke(w))
                            })
                        }
                    }
                }
            }
            // Always reachable: docked under the scroll, so the keyboard pushes it up instead of covering it.
            Column(Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(Brush.verticalGradient(0f to colorHex(0x5e1812).opacity(0f), 0.5f to colorHex(0x5e1812), 1f to colorHex(0x5e1812)),
                        size = Size(size.width, size.height + 200 * density))
                }
                .padding(horizontal = 20.dp)
                .padding(top = 10.dp, bottom = if (focused) 8.dp else 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                LudusButton("That’s me!", Modifier.widthIn(max = 420.dp).testTag("onboard-save"), fullWidth = true) { commit() }
                if (!focused) {
                    Box(Modifier
                        .heightIn(min = 44.dp)
                        .tap { focus.clearFocus(); Onboarding.skip() }
                        .testTag("onboard-skip"), contentAlignment = Alignment.Center) {
                        LuText("Grown-up? Skip this", luGaramond(16f, semibold = true), colorHex(0xf4e7c9).opacity(0.7f))
                    }
                }
            }
        }
    }
}

private fun speakWelcome() {
    ShellVoice.say("Ave! Welcome to Ludus! Pick your animal and your color. A grown-up can type your name. Then tap That's me!")
}

/** The name field: Cinzel, centred, words capitalised, no autocorrect; Done closes the keyboard. */
@Composable
internal fun NameField(
    value: String, onChange: (String) -> Unit, prompt: String, focused: Boolean,
    onFocus: (Boolean) -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier,
    onboarding: Boolean = true, requester: FocusRequester? = null,
) {
    val style = luCinzel(if (onboarding) 26f else 22f).copy(color = Prov.ink, textAlign = TextAlign.Center)
    // iOS (a centred UITextField with a prompt): while empty, the caret sits at the START of the
    // centred placeholder, not in the middle of it. The empty field is laid out from the left,
    // inset by the placeholder's own left edge; the first letter re-centres, as on iOS.
    val measurer = rememberTextMeasurer()
    val promptW = remember(prompt, style) { measurer.measure(prompt, style, maxLines = 1, softWrap = false).size.width }
    var boxW by remember { mutableIntStateOf(0) }
    val empty = value.isEmpty()
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = if (empty) style.copy(textAlign = TextAlign.Start) else style,
        cursorBrush = SolidColor(colorHex(0x2f6fd0)),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, autoCorrectEnabled = false, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier
            .then(if (requester != null) Modifier.focusRequester(requester) else Modifier)
            .onFocusChanged { onFocus(it.isFocused) }
            .height(if (onboarding) 60.dp else 54.dp)
            .drawBehind {
                val r = CornerRadius((if (onboarding) 14 else 12) * density)
                if (onboarding) {
                    drawRoundRect(colorHex(0xf4e7c9), cornerRadius = r)
                    val w = (if (focused) 3f else 1.5f) * density
                    drawRoundRect(colorHex(0xd9a944), Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(r.x - w / 2), style = Stroke(w))
                } else {
                    drawRoundRect(Color.White.opacity(0.55f), cornerRadius = r)
                    val w = (if (focused) 2f else 1f) * density
                    drawRoundRect(if (focused) colorHex(0xd9a944) else Prov.ink.opacity(0.25f), Offset(w / 2, w / 2),
                        Size(size.width - w, size.height - w), CornerRadius(r.x - w / 2), style = Stroke(w))
                }
            }
            .padding(horizontal = 14.dp),
        decorationBox = { inner ->
            Box(Modifier.fillMaxSize().onSizeChanged { boxW = it.width }, contentAlignment = Alignment.Center) {
                if (empty) {
                    LuText(prompt, style, Prov.ink.opacity(0.35f), align = TextAlign.Center, maxLines = 1)
                    val inset = with(LocalDensity.current) { ((boxW - promptW) / 2).coerceAtLeast(0).toDp() }
                    Box(Modifier.fillMaxSize().padding(start = inset), contentAlignment = Alignment.CenterStart) { inner() }
                } else inner()
            }
        },
    )
}

/** Six animals to a row (`LazyVGrid(columns: 6 × .flexible(spacing:))`). */
@Composable
internal fun EmblemGrid(selected: Int, spacing: Float, cell: Float, emoji: Float, modifier: Modifier = Modifier,
                        tile: (@Composable (i: Int, sel: Boolean, content: @Composable () -> Unit) -> Unit)? = null,
                        onPick: (Int) -> Unit) {
    val all = LudusProfiles.emblems
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.dp)) {
        for (row in all.indices.chunked(6)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.dp)) {
                for (i in row) {
                    val sel = selected == i
                    val content: @Composable () -> Unit = { LuText(all[i], sysFont(emoji)) }
                    if (tile != null) {
                        Box(Modifier.weight(1f)) { tile(i, sel, content) }
                    } else {
                        Box(Modifier
                            .weight(1f)
                            .height(cell.dp)
                            .drawBehind {
                                val r = CornerRadius(14 * density)
                                drawRoundRect(colorHex(0xf4e7c9).opacity(if (sel) 0.95f else 0.2f), cornerRadius = r)
                                if (sel) {
                                    val w = 3 * density
                                    drawRoundRect(colorHex(0xd9a944), Offset(w / 2, w / 2), Size(size.width - w, size.height - w),
                                        CornerRadius(r.x - w / 2), style = Stroke(w))
                                }
                            }
                            .tap(animalNames[i]) { onPick(i) },
                            contentAlignment = Alignment.Center) { content() }
                    }
                }
            }
        }
    }
}

/** The naming card as a route (LUDUS_ONBOARD pushes it): shown while the stage is `.naming`. */
@Composable
internal fun OnboardingRoute(onDone: () -> Unit) {
    LaunchedEffect(Onboarding.stage) { if (Onboarding.stage != Onboarding.Stage.naming) onDone() }
    if (Onboarding.stage == Onboarding.Stage.naming) OnboardingNameView()
}

