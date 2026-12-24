package com.timpsonlyceum.ludus.kit

import com.timpsonlyceum.ludus.core.ludusSafeInsets
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.drawText
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.timpsonlyceum.ludus.core.GameSpec
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.LibraryVoice
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusBackground
import com.timpsonlyceum.ludus.core.LudusCloseButton
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.LudusPlays
import com.timpsonlyceum.ludus.core.LudusProgress
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.SfxTimbre
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.easeIn
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.fullBleed
import com.timpsonlyceum.ludus.core.luGlass
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.LudusMotion.enter
import com.timpsonlyceum.ludus.core.LudusMotion.exit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.random.Random

// MARK: - ArcadeShell (GameKit.swift)
//
// Wraps a game's play area with the shared HUD, intro, laurel moment, pause and game-over cards.
// The play area should do nothing (no timers, no spawns) unless `model.phase == playing`.
//
//   ArcadeShell(model: model, spec: spec, accent: Lu.tangerine, onClose: { … },
//               backdrop: { MyScene() }) { MyPlay(model: model) }
//   → ArcadeShell(model, spec, accent = Lu.tangerine, onClose = { … },
//                 backdrop = { MyScene() }) { MyPlay(model) }
//
// The shell stages itself (LudusStage, arcade), hides the status bar, SPEAKS (ShellVoice), pauses
// on leaving the foreground, maps the system Back to its ✕ / Back, and reacts to the model's
// counters (pays, hits, levelUps, streakMarks, praiseSeq, lastMiss) from snapshot flows — the shell
// itself never recomposes for a coin or a hit, only the pieces that show them.

/** The shell's coordinate space name (Swift `ArcadeShellSpace.name`) — see GameFeelKit.kt. */
object ArcadeShellSpace { const val name = "arcadeShell" }

@Stable
private class ShellState {
    var count by mutableStateOf<Int?>(null)
    var countLevel = 1
    var countSeq = 0
    var fullIntro by mutableStateOf(true)
    var introReady by mutableStateOf(false)
    var helpMode by mutableStateOf(false)
    var leaving by mutableStateOf(false)
    val coins = mutableStateListOf<FlyingCoin>()
    var purseFrame by mutableStateOf(Rect.Zero)
    var pursePulse by mutableIntStateOf(0)
    var levelPulse by mutableIntStateOf(0)
    var lastAct = Main.now()
    var nudges = 0
    var nudgeHand by mutableStateOf(false)
    val bursts = mutableStateListOf<ShellBurst>()
    val praises = mutableStateListOf<ShellPraise>()
    val missGlow = Animatable(0f)
    val shakeT = Animatable(0f)
    var notice by mutableStateOf<HUDNotice?>(null)
    val noticeQueue = ArrayList<HUDNotice>()
    var size = androidx.compose.ui.geometry.Size(400f, 800f)
    var ids = 0L
    fun nextId(): Long { ids += 1; return ids }
}

@Composable
fun <M : ArcadeModel> ArcadeShell(
    model: M,
    spec: GameSpec,
    accent: Int = Lu.gold,
    showHearts: Boolean = true,
    onClose: () -> Unit,
    backdrop: @Composable () -> Unit = { LudusBackground() },
    content: @Composable () -> Unit,
) {
    LudusStage(arcade = true) {
        HideStatusBar()
        // The scenery and the play area are recorded for the glass over them (cards, HUD) to blur.
        val glass = remember { com.timpsonlyceum.ludus.core.Backdrop() }
        // Behind a pause, laurel or game-over card the scene goes soft (blurred), so no line of a
        // prompt or a bubble half-shows, legible, past the card's edge — on any screen shape.
        val veiled = remember { mutableStateOf(false) }
        val veil by animateFloatAsState(if (veiled.value) ArcadeLayout.VEIL_BLUR else 0f, tween(200), label = "veil")
        // On a phone the game lays out on the iPhone's play area (ArcadeSafeArea): the same room above
        // the top bar and below the play area, so every scene comes out the size it is on iOS.
        val phone = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600
        val floor = remember(phone) {
            if (phone) WindowInsets(top = com.timpsonlyceum.ludus.core.ArcadeSafeArea.TOP.dp,
                bottom = com.timpsonlyceum.ludus.core.ArcadeSafeArea.BOTTOM.dp) else null
        }
        androidx.compose.runtime.CompositionLocalProvider(com.timpsonlyceum.ludus.core.LocalBackdrop provides glass,
            com.timpsonlyceum.ludus.core.LocalSafeFloor provides floor) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                com.timpsonlyceum.ludus.core.BackdropSource(glass, 0,
                    Modifier.fillMaxSize().blur(veil.dp, androidx.compose.ui.draw.BlurredEdgeTreatment.Rectangle)) { backdrop() }
                Box(Modifier.fillMaxSize().windowInsetsPadding(ludusSafeInsets)) {
                    ShellStage(model, spec, showHearts, onClose, veiled, veil, content)
                }
            }
        }
    }
}

/** iOS `.statusBarHidden(true)`: the status bar slides away while a game is up. */
@Composable
private fun HideStatusBar() {
    val view = LocalView.current
    DisposableEffect(Unit) {
        val window = (view.context as? Activity)?.window
        val c = window?.let { WindowCompat.getInsetsController(it, view) }
        c?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c?.hide(WindowInsetsCompat.Type.statusBars())
        onDispose { c?.show(WindowInsetsCompat.Type.statusBars()) }
    }
}

@Composable
private fun <M : ArcadeModel> ShellStage(model: M, spec: GameSpec, showHearts: Boolean, onClose: () -> Unit,
                                         veiled: androidx.compose.runtime.MutableState<Boolean>, veil: Float,
                                         content: @Composable () -> Unit) {
    val s = remember { ShellState() }
    val feel = remember(spec.game) { ArcadeFeel.of(spec.game) }
    val space = remember { ShellSpace() }
    val scope = rememberCoroutineScope()
    val reduceMotion = LudusMotion.reduced
    val density = LocalDensity.current.density

    // MARK: Intro → 3-2-1 → play

    fun startCount(level: Int) {
        ShellVoice.stop()
        s.countSeq += 1
        val seq = s.countSeq
        s.countLevel = level
        if (model.phase == ArcadeModel.Phase.over) model.phase = ArcadeModel.Phase.intro
        s.count = 3
        Sfx.play(SfxKind.tick)
        fun step(n: Int) {
            Main.after(0.7) {
                if (seq != s.countSeq || s.count == null) return@after
                // DEBUG LUDUS_COUNT_HOLD=n: the 3-2-1 stops on n (3, 2, 1, or 0 = "Go!") for a screenshot.
                LudusDebug.int("LUDUS_COUNT_HOLD")?.let { h -> if (n < h) return@after }
                s.count = n
                if (n > 0) {
                    Sfx.play(SfxKind.tick)
                    step(n - 1)
                } else {
                    Sfx.play(SfxKind.whoosh)
                    Main.after(0.45) {
                        if (seq != s.countSeq) return@after
                        s.count = null
                        model.begin(s.countLevel)
                    }
                }
            }
        }
        step(2)
    }

    fun cancelCount() {
        s.countSeq += 1
        s.count = null
    }

    /** First two plays: the full, spoken how-to; after that straight into a 3-2-1, or the quick
     *  "start where?" card once a laurel opened a later start. */
    fun prepareIntro() {
        if (model.phase != ArcadeModel.Phase.intro) return
        if (model.startLevel !in model.startChoices) model.startLevel = 1
        s.fullIntro = LudusPlays.wantsFullIntro(model.key)
        s.introReady = true
        if (!s.fullIntro && model.startChoices.size == 1) startCount(1)
    }

    /** Leaving from the pause card: the run ends (keeping what it earned) and the game closes. */
    fun leave() {
        ShellVoice.stop()
        val den = model.den
        s.leaving = true
        model.finish("You left")
        if (den > 0) ShellToast.show(den)
        onClose()
    }

    fun openHelp() {
        if (model.phase != ArcadeModel.Phase.playing || model.dying) return
        s.helpMode = true
        model.pause()
    }

    fun pauseRun() {
        s.helpMode = false
        model.pause()
    }

    // MARK: Coins

    fun flyCoins() {
        if (model.phase != ArcadeModel.Phase.playing && model.phase != ArcadeModel.Phase.celebrating) return
        val pf = s.purseFrame
        if (pf == Rect.Zero) return
        val n = model.lastPay.coerceIn(1, 6)
        val base = Offset(s.size.width / 2, s.size.height * 0.5f)
        val batch = (0 until n).map { i ->
            FlyingCoin(s.nextId(), Offset(base.x + Random.nextInt(-50, 51), base.y + Random.nextInt(-40, 41)), i * 0.07)
        }
        s.coins.addAll(batch)
        val ids = batch.map { it.id }.toSet()
        Main.after(CoinSpriteFlight) {
            s.pursePulse += 1
            Sfx.play(SfxKind.coin, 0.3f)
        }
        Main.after(CoinSpriteFlight + n * 0.07 + 0.1) { s.coins.removeAll { it.id in ids } }
    }

    // MARK: Feel

    /** Where the last right answer happened: the game's point, else the last touch, else the middle. */
    fun hitPoint(): Offset {
        val now = Main.now()
        model.burstPoint?.let { (at, whenT) -> if (now - whenT < 0.6) return at }
        if (now - TouchClock.lastPointAt < 0.9) {
            val p = TouchClock.lastPoint
            // Below the HUD row and on the screen: a touch up in the HUD isn't where an answer is.
            if (p.x >= 0 && p.x <= s.size.width && p.y >= 70 && p.y <= s.size.height) return p
        }
        return Offset(s.size.width / 2, s.size.height * 0.5f)
    }

    fun fireBurst(at: Offset, big: Boolean) {
        if (model.phase != ArcadeModel.Phase.playing && model.phase != ArcadeModel.Phase.celebrating) return
        if (s.bursts.size >= 4) s.bursts.removeAt(0)
        val b = ShellBurst(s.nextId(), at, big, Random.nextInt(0, 10_000))
        s.bursts.add(b)
        Main.after(0.8 * ArcadeFX.hold) { s.bursts.removeAll { it.id == b.id } }
    }

    fun floatPraise(text: String, at: Offset) {
        if (text.isEmpty() || (model.phase != ArcadeModel.Phase.playing && model.phase != ArcadeModel.Phase.celebrating)) return
        if (s.praises.size >= 2) s.praises.removeAt(0)
        val item = ShellPraise(s.nextId(), text, at)
        s.praises.add(item)
        Main.after(1.3 * ArcadeFX.hold) { s.praises.removeAll { it.id == item.id } }
    }

    fun show(n: HUDNotice) {
        s.notice = n
        if (LudusDebug.has("LUDUS_BOT")) LudusDebug.log("[Notice] ${n.text}")   // the bot runs check the order
        Main.after(n.duration * ArcadeFX.hold) {
            if (s.notice?.id != n.id) return@after
            if (s.noticeQueue.isEmpty() || model.phase != ArcadeModel.Phase.playing) {
                s.notice = null
                s.noticeQueue.clear()
            } else {
                show(s.noticeQueue.removeAt(0))
            }
        }
    }

    /** Queue a HUD notice: shown now if the slot is free, else after the ones before it. */
    fun post(n: HUDNotice) {
        if (model.phase != ArcadeModel.Phase.playing) return
        if (s.notice == null) { show(n); return }
        s.noticeQueue.removeAll { it.kind == n.kind }
        if (s.notice?.kind == n.kind && n.kind != HUDNotice.Kind.hearts) { show(n); return }
        s.noticeQueue.add(n)
    }

    fun clearNotices() {
        s.noticeQueue.clear()
        s.notice = null
    }

    /** ×5, ×10 …: a burst at the purse and the cheer in the HUD's notice slot. */
    fun streakMoment() {
        val n = model.combo
        val pf = s.purseFrame
        val purse = if (pf == Rect.Zero) Offset(s.size.width - 50, 40f) else pf.center
        fireBurst(purse, false)
        post(HUDNotice.cheer(ArcadePraise.streak(n), n))
        Haptics.success()
    }

    fun missReaction() {
        // Level I is practice (no heart lost): a gentler glow.
        val peak = if (model.level == 1) 0.55f else 1f
        if (ArcadeFX.hold > 1) LudusDebug.log("[Feel] miss glow %.2f shake %s".format(peak, if (reduceMotion) "off" else "on"))
        scope.launch {
            s.missGlow.animateTo(peak, easeOut(0.06))
            s.missGlow.animateTo(0f, easeIn(0.25 * ArcadeFX.hold))
        }
        if (reduceMotion) return
        scope.launch {
            s.shakeT.snapTo(0f)
            // (The shake keeps its real speed under LUDUS_FX_HOLD: a held screenshot shows the glow
            // with the scene already back in place, never caught mid-shake.)
            s.shakeT.animateTo(1f, tween(320, easing = LinearEasing))
        }
    }

    // MARK: Reactions to the run (snapshot flows: the shell doesn't recompose for these)

    LaunchedEffect(model) {
        launch { snapshotFlow { model.pays }.drop(1).collect { flyCoins() } }
        launch {
            snapshotFlow { model.combo }.drop(1).collect { c ->
                s.notice?.let { n -> if (n.kind == HUDNotice.Kind.cheer) s.notice = n.counting(c) }
                for (i in s.noticeQueue.indices) s.noticeQueue[i] = s.noticeQueue[i].counting(c)
            }
        }
        // The notice sources in ONE collector, handled in iOS's `.onChange` order (levelUps, then
        // streakMarks, then level): a 5th answer in a row that also climbs a level shows "Level 2!"
        // first, then "On fire ×5", then "Now hearts count!" — separate collectors raced for the slot.
        launch {
            var last = Triple(model.levelUps, model.streakMarks, model.level)
            snapshotFlow { Triple(model.levelUps, model.streakMarks, model.level) }.drop(1).collect { now ->
                val was = last
                last = now
                if (now.first != was.first) {
                    s.levelPulse += 1
                    // A laurel's level-up has its own moment; a plain one gets the ribbon.
                    if (model.phase == ArcadeModel.Phase.playing) post(HUDNotice.level(model.level))
                }
                if (now.second != was.second) streakMoment()
                if (now.third != was.third) {
                    // Level 1 was practice; from 2 a miss costs a heart — say so, once per run.
                    if (now.third == 2 && model.startLevel == 1 && showHearts && model.phase == ArcadeModel.Phase.playing) {
                        Main.async { post(HUDNotice.hearts) }
                    }
                }
            }
        }
        launch {
            snapshotFlow { model.hits }.drop(1).collect {
                // Next turn of the main loop: a game that reports its point right AFTER `hit()` is heard.
                Main.async { if (model.shellBurst) fireBurst(hitPoint(), false) }
            }
        }
        launch {
            snapshotFlow { model.praiseSeq }.drop(1).collect {
                Main.async { floatPraise(model.praiseText, hitPoint() + Offset(0f, -50f)) }
            }
        }
        launch { snapshotFlow { model.score }.drop(1).collect { s.lastAct = Main.now() } }
        launch { snapshotFlow { model.lastMiss }.drop(1).collect { s.lastAct = Main.now(); missReaction() } }
        launch {
            snapshotFlow { model.phase }.drop(1).collect { p ->
                if (p != ArcadeModel.Phase.playing) clearNotices()
                if (p == ArcadeModel.Phase.intro && s.count == null) prepareIntro()
                if (p == ArcadeModel.Phase.playing) s.leaving = false
                // The autoplayer can't tap "Keep going": carry on by itself.
                if (p == ArcadeModel.Phase.celebrating && LudusDebug.has("LUDUS_BOT")) Main.after(3.0) { model.continueRun() }
            }
        }
    }

    // MARK: Appear / disappear

    LaunchedEffect(Unit) {
        // The world's instrument for the right-answer ding, synthesized before the first answer.
        Sfx.timbre = feel.timbre
        Sfx.warm(feel.timbre)
        LibraryVoice.warm()
        if (LudusDebug.has("LUDUS_AUTOPLAY") || LudusDebug.has("LUDUS_BOT")) { model.begin(); return@LaunchedEffect }
        when (LudusDebug.env("LUDUS_INTRO")) {
            "full" -> { s.fullIntro = true; s.introReady = true; return@LaunchedEffect }
            "quick" -> { s.fullIntro = false; s.introReady = true; return@LaunchedEffect }
            "count" -> { startCount(1); return@LaunchedEffect }
        }
        if (LudusDebug.has("LUDUS_PAUSE")) {   // straight into a run, then the "?" card (screenshots)
            model.begin()
            Main.after(LudusDebug.double("LUDUS_PAUSE") ?: 1.0) { openHelp() }
            return@LaunchedEffect
        }
        prepareIntro()
    }
    DisposableEffect(Unit) {
        onDispose { ShellVoice.stop(); Sfx.timbre = SfxTimbre.bell }
    }

    // Leaving the foreground pauses the run (iOS scenePhase != .active).
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_PAUSE) model.pause() }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    // DEBUG autoplayer: LUDUS_BOT=<accuracy> (+ LUDUS_BOT_EVERY seconds).
    LaunchedEffect(Unit) {
        val acc = LudusDebug.double("LUDUS_BOT") ?: return@LaunchedEffect
        val every = LudusDebug.double("LUDUS_BOT_EVERY") ?: 1.2
        while (true) {
            delay((every * 1000).toLong())
            if (model.phase == ArcadeModel.Phase.playing && model.botReady) model.botAct(Random.nextDouble() < acc)
        }
    }

    // MARK: Idle nudge (a first-timer at level I who sits still hears the how-to again)

    LaunchedEffect(Unit) {
        if (LudusDebug.has("LUDUS_BOT")) return@LaunchedEffect
        if (LudusPlays.count(model.key) > 2 || LudusProgress.maxLevel(model.key) > 1) return@LaunchedEffect
        var wasPlaying = false
        while (true) {
            delay(500)
            val playing = model.phase == ArcadeModel.Phase.playing
            if (playing && !wasPlaying) s.lastAct = Main.now()
            wasPlaying = playing
            if (model.phase == ArcadeModel.Phase.intro) s.nudges = 0
            val eligible = playing && model.level == 1 && model.startLevel == 1 &&
                LudusPlays.count(model.key) <= 2 && LudusProgress.maxLevel(model.key) <= 1 &&
                spec.howTo.isNotEmpty() && model.idleNudgeOK
            if (!eligible || s.nudges >= 3 || LibraryVoice.speaking) continue
            val quiet = Main.now() - maxOf(s.lastAct, TouchClock.last)
            if (quiet < (if (s.nudges == 0) 6.0 else 12.0)) continue
            val step = spec.howTo[s.nudges % spec.howTo.size]
            s.nudges += 1
            s.lastAct = Main.now()
            ShellVoice.say(step.text)
            s.nudgeHand = true
            // The hand's appearance is a moment a capture can freeze on (LUDUS_FREEZE=[Nudge]).
            if (com.timpsonlyceum.ludus.core.LudusDebug.isDebug && com.timpsonlyceum.ludus.core.LudusDebug.has("LUDUS_PACE"))
                com.timpsonlyceum.ludus.core.LudusDebug.log("[Nudge] hand ${s.nudges}")
            delay(2600)
            s.nudgeHand = false
        }
    }

    // MARK: System back = the ✕ / Back of the moment

    BackHandler {
        val count = s.count
        when {
            count != null -> { cancelCount(); onClose() }
            model.phase == ArcadeModel.Phase.intro -> onClose()
            model.phase == ArcadeModel.Phase.playing -> pauseRun()
            model.phase == ArcadeModel.Phase.paused -> { ShellVoice.stop(); s.helpMode = false; model.resume() }
            model.phase == ArcadeModel.Phase.over -> onClose()
            else -> {}   // the laurel moment: "Keep going" carries on
        }
    }

    // MARK: Layout

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { space.coords = it }
            // The touch watcher: sees every touch begin and move, never consumes one.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        val c = e.changes.firstOrNull() ?: continue
                        if (c.pressed) TouchClock.touched(Offset(c.position.x / density, c.position.y / density))
                    }
                }
            },
    ) {
        val w = maxWidth.value
        val h = maxHeight.value
        s.size = androidx.compose.ui.geometry.Size(w, h)
        val layout = ArcadeLayout(w, h, spec.game?.let { it in ArcadeLayout.wideGames } ?: false)
        // Rotated mid-run: play carries on, except in games that can't re-lay out live.
        val firstLayout = remember { arrayOf(layout) }
        LaunchedEffect(layout.landscape, layout.column) {
            if (firstLayout[0] == layout) return@LaunchedEffect
            firstLayout[0] = layout
            if (model.pausesOnRelayout) model.pause()
        }

        CompositionLocalProvider(LocalShellSpace provides space) {
            val phase = model.phase
            val result = model.result
            // Off the tree under the intro; under a laurel-celebrating game-over card, the scene alone.
            if (phase != ArcadeModel.Phase.intro && !(phase == ArcadeModel.Phase.over && result?.newMedal == true)) {
                com.timpsonlyceum.ludus.core.BackdropSource(com.timpsonlyceum.ludus.core.LocalBackdrop.current, 1,
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { translationX = arcadeShake(s.shakeT.value) * density }
                        .blur(veil.dp, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded),
                ) {
                  Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    CompositionLocalProvider(LocalLudusHUDOnTop provides !layout.column, LocalLudusColumnBleed provides layout.bleed) {
                        Box(if (layout.column) Modifier.width(ArcadeLayout.columnWidth.dp).fillMaxHeight() else Modifier.fillMaxSize()) {
                            content()
                        }
                    }
                }
                }
            }
            // Always in the tree (at 0 it isn't drawn), so the glow can fade out rather than vanish.
            Spacer(Modifier.fullBleed().graphicsLayer().missVignette { s.missGlow.value })

            val hudAlpha by animateFloatAsState(if (phase == ArcadeModel.Phase.playing) 1f else 0f, easeOut(0.2), label = "hud")
            val hudMod = Modifier.graphicsLayer { alpha = hudAlpha }
            when {
                layout.column -> Rails(model, s, feel, showHearts, layout, hudMod, ::pauseRun, ::openHelp)
                layout.landscape -> CornerHUD(model, s, feel, showHearts, hudMod, ::pauseRun, ::openHelp)
                else -> TopHUD(model, s, feel, showHearts, hudMod, ::pauseRun, ::openHelp)
            }

            // Sparks of the world on right answers and streaks, and praise drifting up.
            for (b in s.bursts) androidx.compose.runtime.key(b.id) { ArcadeBurst(feel, Modifier.position(b.at), b.big, b.seed) }
            for (p in s.praises) androidx.compose.runtime.key(p.id) { PraiseFloat(p.text, Modifier.position(p.at)) }
            // Coins flying from the play area into the purse.
            val pf = s.purseFrame
            for (c in s.coins) androidx.compose.runtime.key(c.id) { CoinSprite(c, pf.center) }

            AnimatedVisibility(s.nudgeHand && phase == ArcadeModel.Phase.playing, Modifier.position(w / 2, h * 0.66f),
                enter = fadeIn(easeOut(0.25)), exit = fadeOut(easeIn(0.3))) {
                IdleNudgeHand()
            }

            if (phase == ArcadeModel.Phase.intro && s.introReady && s.count == null) {
                ArcadeIntroView(spec, model, s.fullIntro, layout.landscape, onClose = onClose,
                    onHelp = { s.fullIntro = true }, onStart = { lv -> startCount(lv) })
            }
            val celebration = model.celebration
            AnimatedVisibility(phase == ArcadeModel.Phase.celebrating && celebration != null, enter = fadeIn(easeOut(0.25)), exit = fadeOut(easeOut(0.25))) {
                val m = remember { arrayOf(celebration) }
                if (celebration != null) m[0] = celebration
                m[0]?.let { LaurelMoment(spec, it, model.goal, layout.cardWidth) { model.continueRun() } }
            }
            AnimatedVisibility(phase == ArcadeModel.Phase.paused, enter = fadeIn(easeOut(0.2)), exit = fadeOut(easeOut(0.2))) {
                ArcadePauseView(spec, model, layout.cardWidth, s.helpMode,
                    onResume = { s.helpMode = false; model.resume() }, onLeave = { leave() })
            }
            val overShown = phase == ArcadeModel.Phase.over && result != null && !s.leaving && s.count == null
            val veilNow = phase == ArcadeModel.Phase.paused || phase == ArcadeModel.Phase.celebrating || overShown
            androidx.compose.runtime.SideEffect { veiled.value = veilNow }
            AnimatedVisibility(overShown, enter = fadeIn(easeOut(0.2)), exit = fadeOut(easeOut(0.2))) {
                val r = remember { arrayOf(result) }
                if (result != null) r[0] = result
                r[0]?.let { res ->
                    ArcadeOverView(spec, res, model.goal, layout.cardWidth,
                        nextStart = model.startChoices.lastOrNull()?.takeIf { it > res.startLevel },
                        onAgain = { startCount(res.startLevel) }, onSkip = { lv -> startCount(lv) }, onClose = onClose)
                }
            }
            val count = s.count
            AnimatedVisibility(count != null, enter = fadeIn(easeOut(0.2)), exit = fadeOut(easeOut(0.15))) {
                val n = remember { intArrayOf(3) }
                if (count != null) n[0] = count
                CountdownView(n[0], ArcadeModel.lastStreak(model.key),
                    onClose = { cancelCount(); onClose() },
                    onHelp = {
                        cancelCount()
                        if (model.phase == ArcadeModel.Phase.over) model.phase = ArcadeModel.Phase.intro
                        s.fullIntro = true; s.introReady = true
                    })
            }
        }
    }
}

// MARK: HUD

/** The laurel path on smoked glass, with the HUD's notices taking its place for a moment. */
@Composable
private fun PathPill(model: ArcadeModel, s: ShellState, feel: ArcadeFeel, modifier: Modifier = Modifier) {
    val notice = s.notice
    Box(modifier, contentAlignment = Alignment.Center) {
        val dim by animateFloatAsState(if (notice == null) 1f else 0.25f, easeOut(0.25), label = "pathDim")
        LaurelPath(
            model.goal, model.level,
            Modifier.graphicsLayer { alpha = dim }.luGlass(14.dp).padding(horizontal = 6.dp),
            best = LudusProgress.maxLevel(model.key),
            progress = model.progress.toDouble() / maxOf(1, model.perLevel(model.level)),
            style = LaurelPathStyle.hud, pulse = s.levelPulse,
        )
        AnimatedContent(
            targetState = notice,
            transitionSpec = {
                enter(fadeIn(swiftSpring(0.35, 0.7)) + scaleIn(swiftSpring(0.35, 0.7), 0.6f)) togetherWith
                    exit(fadeOut(easeIn(0.25)) + scaleOut(easeIn(0.25), 0.6f)) using androidx.compose.animation.SizeTransform(clip = false)
            },
            contentKey = { it?.id },
            label = "notice",
        ) { n -> if (n != null) HUDNoticeView(n, feel) }
    }
}

@Composable
private fun Status(model: ArcadeModel, s: ShellState, showHearts: Boolean, modifier: Modifier = Modifier) {
    StatusPill(model.hearts, model.maxHearts, showHearts, model.level == 1, model.den, s.pursePulse, modifier,
        streak = if (model.phase == ArcadeModel.Phase.playing) model.combo else 0, onPurse = { s.purseFrame = it })
}

@Composable
private fun TopHUD(model: ArcadeModel, s: ShellState, feel: ArcadeFeel, showHearts: Boolean, modifier: Modifier,
                   pauseRun: () -> Unit, openHelp: () -> Unit) {
    Row(modifier.fillMaxWidth().padding(horizontal = 10.dp).padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
        // Mid-run, ✕ pauses first: leaving from the pause card keeps what the run earned.
        LudusCloseButton { pauseRun() }
        HelpButton { openHelp() }
        PathPill(model, s, feel, Modifier.weight(1f))
        Status(model, s, showHearts)
    }
}

/** Landscape tablet: the HUD in the side rails, a size up. */
@Composable
private fun Rails(model: ArcadeModel, s: ShellState, feel: ArcadeFeel, showHearts: Boolean, layout: ArcadeLayout, modifier: Modifier,
                  pauseRun: () -> Unit, openHelp: () -> Unit) {
    val k = ArcadeLayout.railScale
    Box(modifier.fillMaxSize()) {
        Row(Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 16.dp)
            .graphicsLayer { scaleX = k; scaleY = k; transformOrigin = TransformOrigin(0f, 0f) },
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LudusCloseButton { pauseRun() }
            HelpButton { openHelp() }
        }
        Column(Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = 16.dp)
            .graphicsLayer { scaleX = k; scaleY = k; transformOrigin = TransformOrigin(1f, 0f) },
            horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PathPill(model, s, feel, Modifier.width(layout.railPathWidth.dp))
            Status(model, s, showHearts)
        }
    }
}

/** Landscape tablet, wide game: the phone's HUD row, kept to the corners. */
@Composable
private fun CornerHUD(model: ArcadeModel, s: ShellState, feel: ArcadeFeel, showHearts: Boolean, modifier: Modifier,
                      pauseRun: () -> Unit, openHelp: () -> Unit) {
    Row(modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        LudusCloseButton { pauseRun() }
        HelpButton { openHelp() }
        Spacer(Modifier.weight(1f))
        PathPill(model, s, feel, Modifier.width(ArcadeLayout.cornerPathWidth.dp))
        Status(model, s, showHearts)
    }
}

// MARK: Idle nudge pieces

/** The idle nudge's hint: a hand pressing over the play area with a ring rippling out under it. */
@Composable
fun IdleNudgeHand() {
    val t = rememberInfiniteTransition(label = "nudge")
    val press by t.animateFloat(0f, 1f, infiniteRepeatable(tween(500, easing = com.timpsonlyceum.ludus.core.SwiftEaseInOut), RepeatMode.Reverse), label = "press")
    val ripple by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1000, easing = com.timpsonlyceum.ludus.core.SwiftEaseOut), RepeatMode.Restart), label = "ripple")
    Box(Modifier.size(160.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(90.dp).graphicsLayer {
            val sc = 0.5f + 1.1f * ripple
            scaleX = sc; scaleY = sc; alpha = 0.9f * (1 - ripple)
        }) { drawCircle(colorHex(Lu.gold), radius = size.minDimension / 2 - 2.dp.toPx(), style = Stroke(4.dp.toPx())) }
        LuText("👆", sysFont(64f), modifier = Modifier.graphicsLayer {
            translationY = (50f - 16f * press) * density
            val sc = 1f - 0.08f * press
            scaleX = sc; scaleY = sc
        })
    }
}

// MARK: Game emblems

/** A game's emblem (intro card, world page, Tabularium): an emoji, or a drawn one ("draw:pharos"). */
@Composable
fun GameEmblem(icon: String, size: Float, modifier: Modifier = Modifier) {
    when (icon) {
        "draw:pharos" -> PharosEmblem(modifier.size((size * 1.15f).dp, (size * 1.2f).dp))
        "🎼" -> ScoreEmoji(size, modifier)
        else -> LuText(icon, sysFont(size), modifier = modifier)
    }
}

/**
 * 🎼 as Apple draws it: a grey staff (with its end bar) and a glossy black treble clef. Noto's is a
 * slate-blue line drawing that all but vanishes on the shell's dark discs, so it's drawn here
 * (the clef is the musical-symbols font's 𝄞). `size` = the emoji's font size, as `sysFont(size)`.
 */
@Composable
fun ScoreEmoji(size: Float, modifier: Modifier = Modifier) {
    val tm = androidx.compose.ui.text.rememberTextMeasurer()
    val box = size * 1.17f
    PtCanvas(modifier.size(box.dp)) { sz ->
        val w = sz.width
        val h = sz.height
        val top = h * 0.24f
        val gap = h * 0.13f
        for (i in 0 until 5) {
            val y = top + i * gap
            drawLine(colorHex(0x8e8e93), Offset(w * 0.13f, y), Offset(w * 0.9f, y), maxOf(0.8f, h * 0.022f))
        }
        drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(colorHex(0x2c2c2e), colorHex(0x8e8e93)), w * 0.11f, w * 0.17f),
            Offset(w * 0.11f, top - h * 0.01f), androidx.compose.ui.geometry.Size(w * 0.06f, gap * 4 + h * 0.02f))
        val st = androidx.compose.ui.text.TextStyle(fontSize = androidx.compose.ui.unit.TextUnit(h * 0.56f, androidx.compose.ui.unit.TextUnitType.Sp))
        val r = tm.measure("\uD834\uDD1E", st, density = androidx.compose.ui.unit.Density(1f, 1f))
        val at = Offset(w * 0.53f - r.size.width / 2f, h * 0.5f - r.size.height / 2f)
        // a light rim first (the emoji's gloss), then the clef in near-black
        drawText(r, color = Color.White.copy(alpha = 0.55f), topLeft = at + Offset(-h * 0.012f, -h * 0.012f))
        drawText(r, color = colorHex(0x111113), topLeft = at)
    }
}

/** A little lighthouse: a striped tower on a rock, its lamp lit and throwing two beams. */
@Composable
fun PharosEmblem(modifier: Modifier = Modifier) {
    PtCanvas(modifier) { sz ->
        val w = sz.width
        val h = sz.height
        fun pt(x: Float, y: Float) = Offset(x * w, y * h)
        val ink = colorHex(0x3b2410)
        val lw = maxOf(1f, w * 0.03f)
        for (side in listOf(-1f, 1f)) {
            val b = androidx.compose.ui.graphics.Path().apply {
                val a = pt(0.5f, 0.22f); moveTo(a.x, a.y)
                val c = pt(0.5f + side * 0.5f, 0.06f); lineTo(c.x, c.y)
                val d = pt(0.5f + side * 0.5f, 0.36f); lineTo(d.x, d.y); close()
            }
            drawPath(b, androidx.compose.ui.graphics.Brush.linearGradient(listOf(colorHex(0xffe680).opacity(0.95f), colorHex(0xffe680).opacity(0.05f)),
                start = pt(0.5f, 0.22f), end = pt(0.5f + side * 0.5f, 0.22f)))
        }
        val rock = androidx.compose.ui.graphics.Path().apply {
            moveTo(0.1f * w, 0.97f * h); quadraticTo(0.2f * w, 0.82f * h, 0.5f * w, 0.82f * h)
            quadraticTo(0.8f * w, 0.82f * h, 0.9f * w, 0.97f * h); close()
        }
        drawPath(rock, colorHex(0x7a6650))
        drawRoundRect(colorHex(0x3f87b3), Offset(0f, 0.93f * h), androidx.compose.ui.geometry.Size(w, 0.07f * h),
            androidx.compose.ui.geometry.CornerRadius(0.035f * h))
        val tower = androidx.compose.ui.graphics.Path().apply {
            moveTo(0.39f * w, 0.34f * h); lineTo(0.61f * w, 0.34f * h); lineTo(0.67f * w, 0.88f * h); lineTo(0.33f * w, 0.88f * h); close()
        }
        drawPath(tower, colorHex(0xfbf3df))
        clipPath(tower) {
            for (y in listOf(0.43f, 0.61f, 0.79f)) drawRect(colorHex(0xd8473a), Offset(0f, y * h), androidx.compose.ui.geometry.Size(w, 0.09f * h))
        }
        drawPath(tower, ink, style = Stroke(lw))
        drawRoundRect(ink, Offset(0.46f * w, 0.74f * h), androidx.compose.ui.geometry.Size(0.08f * w, 0.14f * h), androidx.compose.ui.geometry.CornerRadius(0.04f * w))
        drawRoundRect(ink, Offset(0.33f * w, 0.31f * h), androidx.compose.ui.geometry.Size(0.34f * w, 0.05f * h), androidx.compose.ui.geometry.CornerRadius(0.02f * w))
        drawOval(colorHex(0xffd27a).opacity(0.5f), Offset(0.32f * w, 0.07f * h), androidx.compose.ui.geometry.Size(0.36f * w, 0.3f * h))
        val lampTL = Offset(0.41f * w, 0.17f * h)
        val lampSz = androidx.compose.ui.geometry.Size(0.18f * w, 0.14f * h)
        drawRect(colorHex(0xfff3b0), lampTL, lampSz)
        drawRect(ink, lampTL, lampSz, style = Stroke(lw))
        val dome = androidx.compose.ui.graphics.Path().apply {
            moveTo(0.38f * w, 0.175f * h); quadraticTo(0.5f * w, 0.03f * h, 0.62f * w, 0.175f * h); close()
        }
        drawPath(dome, colorHex(0xd8473a))
        drawPath(dome, ink, style = Stroke(lw))
    }
}

