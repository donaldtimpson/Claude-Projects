package com.timpsonlyceum.ludus.home

import com.timpsonlyceum.ludus.core.ludusSafeInsets
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.album.AlbumGlyph
import com.timpsonlyceum.ludus.album.AlbumHinted
import com.timpsonlyceum.ludus.album.LaurelGlyph
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusEconomy
import com.timpsonlyceum.ludus.core.LudusImages
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.LudusProfiles
import com.timpsonlyceum.ludus.core.LudusStore
import com.timpsonlyceum.ludus.core.LudusWorld
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.easeIn
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luCinzel
import com.timpsonlyceum.ludus.core.mono
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.core.layerPosition
import com.timpsonlyceum.ludus.core.ludusRank
import com.timpsonlyceum.ludus.nav.LudusNav
import com.timpsonlyceum.ludus.nav.Route
import androidx.compose.animation.core.AnimationSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

// MARK: - The home screen (HomeView.swift)
//
// iOS keeps every bit of the map's state in the HomeView's @State while the world page, the album
// and the records cover it. Here those are routes that replace it, so the state lives in a
// `HomeModel` that outlives the composable (one per player and session, as iOS rebuilds the tree
// when the player changes). Animations run on the model's own scope, so a walk or a zoom finishes
// even while the map is off screen.

internal class HomeModel {
    val scope = CoroutineScope(AndroidUiDispatcher.Main + SupervisorJob())

    val travelerT = Animatable(0f)                 // arc-length position on the road (presented)
    var travelerTarget = 0f                        // …the model value (where it is going)
    val cam = Animatable(0f)                       // vertical camera offset (≤ 0); live while dragging
    var dragging = false
    var dragStartCam = 0f                          // camera offset at the start of a drag
    var selected by mutableStateOf<Landmark?>(null)
    var isTraveling by mutableStateOf(false)
    var travelSeq = 0
    var didInit = false
    var layout = HomeLayout()                      // latest stage shape (for travel math)
    // The arrival card: a scroll that rises furled onto the bar's tab, then its top rod rolls up.
    // (Sideways it slides into the side panel from its outer edge instead.)
    var cardLM by mutableStateOf<Landmark?>(null)  // non-null while the card is on screen
    val cardRise = Animatable(1f)                  // 1 = lowered/out + transparent, 0 = docked
    val cardOpen = Animatable(0f)                  // 0 = furled, 1 = unrolled
    var cardSeq = 0
    val plateOpen = Animatable(0f)                 // the selected seal's hanging name scroll
    // Entering a landmark: the map zooms into its building, then the landing page fades up over it.
    var entered: LudusWorld? = null
    val zoom = Animatable(0f)                      // 0 = map, 1 = zoomed into the landmark
    var zoomAnchor by mutableStateOf(TransformOrigin.Center)
    var albumWelcome by mutableStateOf(HomeAlbum.welcomeDue())   // once, after the update

    var lastSubject: String
        get() = LudusStore.defaults.string("ludus_last_world") ?: ""
        set(v) = LudusStore.defaults.set("ludus_last_world", v)

    private fun snap(a: Animatable<Float, AnimationVector1D>, v: Float) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) { a.snapTo(v) }
    }

    private fun anim(a: Animatable<Float, AnimationVector1D>, v: Float, spec: AnimationSpec<Float>) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) { a.animateTo(v, spec) }
    }

    /** The camera's current model value (the target while it animates). */
    val manualCamY: Float get() = cam.targetValue

    /** Games in a world vs. games the child has WON (reached the bronze-laurel level). */
    fun progress(world: LudusWorld, index: Int = 0): SealProgress {
        val n = world.games.count { it.playable }
        var done = world.games.count { it.won }
        if (LudusDebug.has("LUDUS_DEMO_PROGRESS")) done = (index * 2) % (n + 1)
        return SealProgress(n, done)
    }

    // MARK: Travel

    /** GO THERE: walk the traveler along the road to the landmark's stop, panning the camera on the
     *  SAME timeline, then raise its arrival card. */
    fun travel(lm: Landmark): Double {
        val world = lm.world ?: return 0.0
        if (layout.map.w <= 0) return 0.0
        Haptics.tap()
        if (cardLM != null) hideCard()
        // Selection changes ONLY the halo's opacity (no animation); only the pan and the name
        // scroll's own unroll animate.
        selected = lm
        snap(plateOpen, 0f)
        Main.async { anim(plateOpen, 1f, easeOut(0.32)) }

        val target = lm.arriveAt
        val dist = abs(target - travelerTarget)
        val dur = 0.5 + 2.0 * dist
        val camTarget = layout.map.cam(target, travel = true)

        travelSeq += 1
        val seq = travelSeq
        isTraveling = true
        travelerTarget = target
        anim(travelerT, target, easeInOut(dur))
        anim(cam, camTarget, easeInOut(dur))
        Main.after(dur) {
            if (seq != travelSeq) return@after    // superseded by a later tap
            isTraveling = false
            lastSubject = world.subject
            Haptics.light()
            showCard(lm)
            Onboarding.arrived(world.subject)
        }
        return dur
    }

    /** The card rises furled onto the bar's tab, then unrolls upward (title first, PLAY last). */
    private fun showCard(lm: Landmark) {
        cardSeq += 1
        val seq = cardSeq
        cardLM = lm; snap(cardRise, 1f); snap(cardOpen, 0f)
        Main.async {
            if (seq != cardSeq) return@async
            anim(cardRise, 0f, easeOut(0.22))
            Main.after(0.16) {
                if (seq != cardSeq) return@after
                anim(cardOpen, 1f, easeOut(0.36))
            }
        }
    }

    /** Reverse: roll the card back down onto its bottom rod, then sink it away. */
    fun hideCard() {
        Onboarding.cardGone()        // the first-launch hand goes back to the Temple
        cardSeq += 1
        val seq = cardSeq
        anim(cardOpen, 0f, easeIn(0.2))
        Main.after(0.16) {
            if (seq != cardSeq) return@after
            anim(cardRise, 1f, easeIn(0.18))
            Main.after(0.2) {
                if (seq != cardSeq) return@after
                cardLM = null
            }
        }
    }

    fun dismissCard() {
        hideCard()
        selected = null
        // If we were parked in the travel-only pad zone (last node), settle back into free-scroll bounds.
        val minIdle = layout.map.minIdle
        if (manualCamY < minIdle) anim(cam, minIdle, swiftSpring(0.4, 0.85))
    }

    // MARK: Free exploration

    /** Free vertical exploration when not traveling, hard-clamped to the map's edges (no rubber-band)
     *  so nothing behind the painting is ever revealed. An open arrival card doesn't block scrolling:
     *  it rolls itself away once its landmark scrolls off (or behind the card). Sideways the card lives
     *  in the side panel, covering nothing, so it stays while its landmark is selected. */
    fun panChanged(translation: Float) {
        if (isTraveling) return
        val mf = layout.map
        if (!dragging) { dragging = true; dragStartCam = manualCamY }
        snap(cam, clampCG(dragStartCam + translation, mf.minIdle, mf.camMax))
        dropCardIfOffscreen(mf)
    }

    fun panEnded(predictedTranslation: Float) {
        if (isTraveling) return
        if (!dragging) return
        val mf = layout.map
        dragging = false
        val end = clampCG(dragStartCam + predictedTranslation, mf.minIdle, mf.camMax)
        anim(cam, end, swiftSpring(0.5, 0.82))
        dropCardIfOffscreen(mf, end)   // judge where the fling lands
    }

    private fun dropCardIfOffscreen(mf: MapFrame, camY: Float? = null) {
        val lm = selected
        if (layout.atlas || lm == null || cardLM == null) return
        val y = lm.y * mf.h + (camY ?: manualCamY)          // the seal's screen position
        if (y < 40 || y > mf.vh - mf.cardBand + 60) {
            hideCard()
            selected = null
        }
    }

    // MARK: Entering a world

    /** PLAY: zoom the camera into the landmark's building, then fade its landing page up over it. */
    fun enter(world: LudusWorld, lm: Landmark) {
        val mf = layout.map
        if (entered != null || mf.w <= 0) return
        Onboarding.entered()
        entered = world
        val sy = lm.y * mf.h + clampCG(manualCamY, mf.minTravel, mf.camMax) - 40   // aim at the building, above its seal
        zoomAnchor = TransformOrigin(lm.x, clampCG(sy / mf.vh, 0.05f, 0.95f))
        anim(zoom, 1f, easeIn(0.42))
        Main.after(0.3) { LudusNav.push(Route.World(world.subject)) }
    }

    /** Back from a landing page: pull the camera back out to the map. */
    fun leave() {
        entered = null
        scope.launch(start = CoroutineStart.UNDISPATCHED) { zoom.animateTo(0f, easeOut(0.5, delay = 0.12)) }
    }

    fun setup(lay: HomeLayout) {
        val was = layout
        layout = lay
        if (lay.map.w <= 0) return
        if (!didInit) {
            didInit = true
            // Stand where the child last was; on a first-ever launch, at the Temple (where the first-launch hand points).
            val lm = landmarks.firstOrNull { it.subject == lastSubject } ?: landmarks.first { it.subject == "Math" }
            travelerTarget = lm.arriveAt
            snap(travelerT, lm.arriveAt)
            snap(cam, lay.map.cam(lm.arriveAt, travel = false))
            startDebugTour()
            return
        }
        // Rotated (or resized) mid-session: the map rescales to its new width, so re-frame the
        // camera on the traveler (on its destination if walking). The selection and card carry over;
        // the card just moves between the bar and the panel.
        if (was.map == lay.map) return
        dragging = false
        snap(cam, lay.map.cam(travelerTarget, travel = isTraveling || cardLM != null))
    }

    /** Validation hook: LUDUS_TOUR = comma-separated subjects (or "all" = every stop top→bottom then
     *  back up) and the traveler walks the route unattended, holding at each stop (LUDUS_TOUR_HOLD
     *  seconds, default 1.5). LUDUS_ENTER=<subject>: walk there, then press PLAY; back out after 4 s. */
    private fun startDebugTour() {
        LudusDebug.env("LUDUS_ENTER")?.let { sub ->
            val lm = landmarks.firstOrNull { it.subject == sub } ?: return@let
            val w = lm.world ?: return@let
            Main.after(1.5) {
                val dur = travel(lm)
                Main.after(dur + 1.6) { enter(w, lm) }
                Main.after(dur + 6) { if (LudusNav.top is Route.World) LudusNav.pop() }
            }
        }
        val spec = LudusDebug.env("LUDUS_TOUR")?.takeIf { it.isNotEmpty() } ?: return
        val hold = LudusDebug.double("LUDUS_TOUR_HOLD") ?: 1.5
        val stops: List<Landmark> = if (spec == "all") landmarks + landmarks.reversed().drop(1)
            else spec.split(",").mapNotNull { s -> landmarks.firstOrNull { it.subject == s } }
        fun step(i: Int) {
            if (i >= stops.size) return
            val dur = travel(stops[i])
            Main.after(dur + hold) { step(i + 1) }
        }
        Main.after(2.0) { step(0) }
    }

    companion object {
        private var key = ""
        private var model: HomeModel? = null

        /** The map's state for the current player (a new player = a fresh map, as iOS rebuilds it). */
        fun current(): HomeModel {
            val k = "${LudusProfiles.currentID}#${LudusProfiles.session}"
            model?.let { if (k == key) return it }
            key = k
            return HomeModel().also { model = it }
        }
    }
}

/** The upright iPad home's top inset, in stage points (what its GeometryReader reports). */
private const val TABLET_HOME_TOP = 32f

@Composable
internal fun HomeView() {
    val model = HomeModel.current()
    val d = LocalDensity.current
    // Back from a landing page (its route popped): pull the camera back out.
    LaunchedEffect(Unit) { if (model.entered != null && LudusNav.top == Route.Home) model.leave() }
    LaunchedEffect(Unit) { LudusImages.warm("ProvinceMap") }
    // On a phone the map lays out on the iPhone's safe area (as the games do, ArcadeSafeArea): the
    // LVDVS banner and the rank ribbon sit over the same part of the painted map on both platforms.
    val phone = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600
    val floor = androidx.compose.runtime.remember(phone) {
        if (phone) androidx.compose.foundation.layout.WindowInsets(top = com.timpsonlyceum.ludus.core.ArcadeSafeArea.TOP.dp,
            bottom = com.timpsonlyceum.ludus.core.ArcadeSafeArea.BOTTOM.dp) else null
    }
    androidx.compose.runtime.CompositionLocalProvider(com.timpsonlyceum.ludus.core.LocalSafeFloor provides floor) {
        BoxWithConstraints(Modifier.fillMaxSize().testTag("home")) {
            val ins = ludusSafeInsets
            // An upright tablet keeps the iPad home's top room (its status bar and hidden navigation
            // bar, 32 stage points), so the plaque hangs at the same height over the map and covers
            // the Vesuvius seal as it does on the iPad.
            val top = ins.getTop(d) / d.density
            val insets = Insets(if (!phone && maxHeight > maxWidth) maxOf(top, TABLET_HOME_TOP) else top, ins.getBottom(d) / d.density,
                ins.getLeft(d, LayoutDirection.Ltr) / d.density, ins.getRight(d, LayoutDirection.Ltr) / d.density)
            val lay = HomeLayout(Size(maxWidth.value, maxHeight.value), insets)
            val mf = lay.map
            SideEffect { if (model.layout != lay || !model.didInit) model.setup(lay) }
            val rankIndex = LudusEconomy.rank.index
            val fade = Modifier.graphicsLayer { alpha = 1f - model.zoom.value }

            // Physical-screen layer: the map, then the static chrome painted over it.
            Box(Modifier.fillMaxSize()) {
                Box(Modifier
                    .size(mf.w.dp, mf.vh.dp)
                    .clipToBounds()
                    .graphicsLayer {
                        val s = 1f + (if (LudusMotion.reduced) 0f else model.zoom.value * 1.6f)   // Reduce Motion: a crossfade
                        scaleX = s; scaleY = s
                        transformOrigin = model.zoomAnchor
                    }
                    .pointerInput(Unit) { panGesture(model) }) {
                    MapLayer(model, mf.w, mf.h, lay.atlas, rankIndex, Modifier.graphicsLayer {
                        val m = model.layout.map
                        val off = if (model.isTraveling || model.cardLM != null)
                            clampCG(model.cam.value, m.minTravel, m.camMax) else model.cam.value
                        translationY = off * density
                    })
                }
                TopTint(if (lay.atlas) 64f else 158f, fade.width(mf.w.dp))
                if (lay.atlas) {
                    SidePanel(model, lay, rankIndex, fade.offset(x = (mf.w - Chrome.panelShadow).dp))
                } else {
                    BottomBar(model, mf.w, rankIndex, fade.align(Alignment.BottomStart).width(mf.w.dp))
                }
            }
            if (!lay.atlas) {
                Box(fade.fillMaxSize().padding(top = insets.top.dp, start = insets.leading.dp, end = insets.trailing.dp)) {
                    Plaque(Modifier.align(Alignment.TopCenter).offset(y = (-4).dp))
                    // Whose map this is: the player's seal beside the plaque (opens "Who's playing?").
                    PlayerChip(compact = true, modifier = Modifier.align(Alignment.TopStart).padding(start = 8.dp).offset(y = (-2).dp))
                }
                CardLayer(model, mf.w, fade.fillMaxSize())
            }
            // Once, after the update: "Your villa became an album".
            val welcome = HomeAlbum.welcomeCard
            AnimatedVisibility(model.albumWelcome && welcome != null, enter = fadeIn(), exit = fadeOut(easeOut(0.2))) {
                welcome?.invoke({ closeWelcome(model); openAlbum(model) }, { closeWelcome(model) })
            }
            // First launch: make your seal (Onboarding.kt).
            AnimatedVisibility(Onboarding.stage == Onboarding.Stage.naming, enter = fadeIn(), exit = fadeOut()) {
                OnboardingNameView()
            }
        }
    }
}

private fun closeWelcome(model: HomeModel) {
    HomeAlbum.clearWelcome()
    model.albumWelcome = false
}

private fun openRecords(model: HomeModel) {
    if (model.isTraveling) return
    Haptics.tap(); Sfx.play(SfxKind.tick)
    LudusNav.push(Route.Tabularium)
}

private fun openAlbum(model: HomeModel) {
    if (model.isTraveling) return
    Haptics.tap(); Sfx.play(SfxKind.coin)
    HomeAlbum.hintSeen()
    LudusNav.push(Route.Album)
}

/** The map pan: a vertical drag past the touch slop; lifting flings to the predicted end. */
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.panGesture(model: HomeModel) {
    val vt = VelocityTracker()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
        vt.resetTracking()
        vt.addPosition(down.uptimeMillis, down.position)
        vt.addPosition(start.uptimeMillis, start.position)
        var dy = (start.position.y - down.position.y) / density
        model.panChanged(dy)
        verticalDrag(start.id) { c ->
            c.consume()
            vt.addPosition(c.uptimeMillis, c.position)
            dy = (c.position.y - down.position.y) / density
            model.panChanged(dy)
        }
        // SwiftUI's predicted end: where a flick would carry it (velocity × ¼ s).
        val v = vt.calculateVelocity().y / density
        model.panEnded(dy + v * 0.25f)
    }
}

// The scrolling world: painted map, the eight seals on their buildings, and the traveler.
@Composable
private fun MapLayer(model: HomeModel, w: Float, h: Float, atlas: Boolean, rankIndex: Int, modifier: Modifier) {
    val sealScale = if (atlas) 1.4f else 1f
    Box(modifier.wrapContentSize(Alignment.TopStart, unbounded = true).size(w.dp, h.dp)) {
        // Static art; motion is added selectively (the ambience layer, 15 fps).
        Spacer(Modifier.size(w.dp, h.dp).drawBehind { drawChrome("ProvinceMap", Rect(Offset.Zero, size)) })
        MapAmbience(Modifier.size(w.dp, h.dp)) {
            // the part of the map on screen (points)
            val m = model.layout.map
            val off = if (model.isTraveling || model.cardLM != null) clampCG(model.cam.value, m.minTravel, m.camMax) else model.cam.value
            -off to (-off + m.vh)
        }
        for ((i, lm) in landmarks.withIndex()) {
            val world = lm.world ?: continue
            val isSel = model.selected?.id == lm.id
            val cx = lm.x * w
            val cy = lm.y * h
            Box(Modifier
                .layerPosition { Offset(cx, cy) }
                .size((48 * sealScale).dp)
                .plaqueTap("${lm.name}, ${world.subject}", tag = "seal.${lm.key}") { model.travel(lm) },
                contentAlignment = Alignment.Center) {
                SealStack(lm.key, model.progress(world, i),
                    Modifier.wrapContentSize(unbounded = true).size((Chrome.sealBox * Chrome.mapSeal * sealScale).dp), halo = isSel)
            }
            // The name hangs below the seal on a little scroll; it unrolls on tap and stays open while
            // the traveler is there.
            NamePlate(lm.name, world.subject, lm.wax, open = { if (isSel) model.plateOpen.value else 0f },
                modifier = Modifier.topCenterAt(cx + lm.labelDX, cy - 24 * sealScale + (if (lm.plateAbove) -47 else 47) * sealScale))
            // First launch: a hand points at the Temple (Onboarding.kt).
            AnimatedVisibility(Onboarding.stage == Onboarding.Stage.toTemple && lm.subject == "Math" && !isSel,
                modifier = Modifier.topCenterAt(cx, cy - 24 * sealScale + 40 * sealScale),
                enter = fadeIn(easeOut(0.3)), exit = fadeOut(easeOut(0.25))) {
                PointingHand()
            }
        }
        // The standard's FOOT stands on the road point, so it rests exactly on the green mark.
        TravelerView(model.isTraveling, rankIndex, Modifier.layerPosition {
            val p = ludusRoad.point(model.travelerT.value)
            Offset(p.x * w, p.y * h + Traveler.centerToFoot)
        })
    }
}

/** Lays the child out at its own size with its top-centre at ([x], [y]) points (an overlay hung
 *  from a point). */
internal fun Modifier.topCenterAt(x: Float, y: Float): Modifier = layout { m, c ->
    val p = m.measure(androidx.compose.ui.unit.Constraints())
    layout(0, 0) { p.place((x * density - p.width / 2f).roundToInt(), (y * density).roundToInt()) }
}

// MARK: Chrome — every piece is a baked image; only text is live.

@Composable
internal fun Plaque(modifier: Modifier = Modifier) {
    Spacer(modifier
        .size(Chrome.plaque.width.dp, Chrome.plaque.height.dp)
        .semantics { contentDescription = "Ludus" }
        .drawBehind { drawChrome("TopPlaque", Rect(Offset.Zero, size)) })
}

/** The red wash the plaque hovers over (also darkens the status-bar area). */
@Composable
private fun TopTint(height: Float, modifier: Modifier) {
    Spacer(modifier.height(height.dp).drawBehind {
        drawRect(Brush.verticalGradient(
            0f to Prov.tint.opacity(0.92f), 0.25f to Prov.tint.opacity(0.61f), 0.5f to Prov.tint.opacity(0.35f),
            0.75f to Prov.tint.opacity(0.13f), 1f to Prov.tint.opacity(0f)))
    })
}

/**
 * The slim lacquer bar: a raised centre tab carrying the rank, coin totals in the corners, and the
 * same gilt moulding as the plaque along its top edge. Baked 440 pt wide and centre-cropped; wider
 * stages (tablets) take the 1000-pt bake, so the corners' coins always sit on lacquer.
 */
@Composable
private fun BottomBar(model: HomeModel, w: Float, rankIndex: Int, modifier: Modifier) {
    val wide = w > Chrome.barW
    val barH = Chrome.barTab + Chrome.barShadow
    Column(modifier) {
        // a short whisper of the top's tint, just above the bar (the bar overlaps its lower part)
        val whisper = 46f
        val overlap = Chrome.barTab + Chrome.barShadow - Chrome.barSide
        Spacer(Modifier
            .fillMaxWidth()
            .layout { m, c ->
                val p = m.measure(c.copy(minHeight = (whisper * density).roundToInt(), maxHeight = (whisper * density).roundToInt()))
                layout(p.width, ((whisper - overlap) * density).roundToInt()) { p.place(0, 0) }
            }
            .drawBehind {
                drawRect(Brush.verticalGradient(0f to Prov.tint.opacity(0f), 0.5f to Prov.tint.opacity(0.1f), 1f to Prov.tint.opacity(0.3f)))
            })
        Box(Modifier.width(w.dp).height(barH.dp)) {
            Box(Modifier.matchParentSize().clipToBounds().drawBehind {
                val bw = (if (wide) Chrome.barWideW else Chrome.barW) * density
                drawChrome(if (wide) "BottomBarWide" else "BottomBar", Rect((size.width - bw) / 2, 0f, (size.width + bw) / 2, size.height))
            }) {
                RankButton(model, rankIndex, Modifier.align(Alignment.TopCenter).padding(top = Chrome.barShadow.dp))
            }
            // The coin corner opens the Album (where silver is spent); the laurel corner, the records.
            Row(Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
                .fillMaxWidth()
                .padding(horizontal = 25.5.dp)
                .height(Chrome.coin.dp),
                verticalAlignment = Alignment.CenterVertically) {
                SilverButton(model, padTrailing = true, modifier = Modifier.wrapContentHeight(unbounded = true))
                Spacer(Modifier.weight(1f))
                GoldButton(model, padLeading = true, modifier = Modifier.wrapContentHeight(unbounded = true))
            }
        }
    }
}

@Composable
internal fun RankButton(model: HomeModel, rankIndex: Int, modifier: Modifier = Modifier) {
    Spacer(modifier
        .size(Chrome.rank.width.dp, Chrome.rank.height.dp)
        .plaqueButton("Rank: ${ludusRank()}. Open the hall of records", tag = "home.rank") { openRecords(model) }
        .drawBehind { drawChrome("Rank$rankIndex", Rect(Offset.Zero, size)) })
}

/** The coin corner opens the Album — where silver is spent: a little fan of cards, the silver count,
 *  and a gold dot when something there is ready. `padTrailing` = its 14-pt margin is part of the tap target. */
@Composable
internal fun SilverButton(model: HomeModel, padTrailing: Boolean, modifier: Modifier = Modifier, hintBeside: Boolean = false) {
    val denarii = LudusStore.denarii
    Row(modifier
        .plaqueButton("Your album. $denarii silver coins", tag = "home.album") { openAlbum(model) }
        .padding(vertical = 10.dp)
        .padding(end = if (padTrailing) 14.dp else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(5.5.dp), verticalAlignment = Alignment.CenterVertically) {
        // After the first game: a one-time hand pointing at the album (where the coins go).
        AlbumHinted(HomeAlbum.hintDue && Onboarding.stage == Onboarding.Stage.none && !model.albumWelcome, beside = hintBeside) {
            AlbumGlyph(Chrome.coin, ready = HomeAlbum.homeBadge())
        }
        CoinText("$denarii")
    }
}

/** Laurels held (not the gold balance — gold shows only where it's spent); opens the records. */
@Composable
internal fun GoldButton(model: HomeModel, padLeading: Boolean, modifier: Modifier = Modifier) {
    val laurels = LudusEconomy.laurels
    Row(modifier
        .plaqueButton("$laurels laurels won. Open the hall of records", tag = "home.laurels") { openRecords(model) }
        .padding(vertical = 10.dp)
        .padding(start = if (padLeading) 14.dp else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(5.5.dp), verticalAlignment = Alignment.CenterVertically) {
        CoinText("$laurels")
        LaurelGlyph(Chrome.coin)
    }
}

@Composable
internal fun CoinText(v: String) {
    val st = luCinzel(17f).tracking(0.4f).mono()
    Box {
        LuText(v, st, Color(40 / 255f, 6 / 255f, 4 / 255f).opacity(0.6f), Modifier.offset(y = 1.dp), maxLines = 1)
        LuText(v, st, Prov.coinInk, maxLines = 1)
    }
}

// The arrival card, laid out against the PHYSICAL screen bottom so its bottom rod rests on the tab.
@Composable
private fun CardLayer(model: HomeModel, w: Float, modifier: Modifier) {
    val lm = model.cardLM ?: return
    Box(modifier) {
        DestinationCardView(model, lm, min(Chrome.cardW, w - 58), Modifier
            .align(Alignment.BottomCenter)
            // bottom rod centre = the tab's top edge (+0.5): container bottom sits a rod-half lower
            .padding(bottom = (Chrome.barTab - 0.5f - DestinationCardMetrics.rodH / 2).dp)
            .graphicsLayer {
                alpha = 1f - model.cardRise.value
                translationY = model.cardRise.value * 36 * density
            })
    }
}

@Composable
internal fun DestinationCardView(model: HomeModel, lm: Landmark, width: Float, modifier: Modifier) {
    val world = lm.world ?: return
    Box(modifier) {
        DestinationCard(lm, world, model.progress(world, landmarks.indexOfFirst { it.id == lm.id }.coerceAtLeast(0)),
            width, open = { model.cardOpen.value },
            onPlay = { model.enter(world, lm) }, onClose = { model.dismissCard() })
        // First launch: once the traveler arrives, the hand moves onto PLAY (seen even with the sound off).
        val handUp = Onboarding.stage == Onboarding.Stage.toPlay && model.cardOpen.value > 0.9f
        AnimatedVisibility(handUp, Modifier
            .align(Alignment.BottomCenter)
            .layout { m, c ->
                val p = m.measure(androidx.compose.ui.unit.Constraints())
                layout(p.width, p.height) { p.place((width * 0.265f * density).roundToInt(), (30 * density).roundToInt()) }   // between the rank's laurel sprigs and the laurel count below
            }, enter = fadeIn(), exit = fadeOut()) {
            PointingHand(label = "TAP PLAY")
        }
    }
}
