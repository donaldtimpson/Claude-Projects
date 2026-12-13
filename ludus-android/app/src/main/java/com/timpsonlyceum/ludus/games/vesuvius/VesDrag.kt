package com.timpsonlyceum.ludus.games.vesuvius

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import com.timpsonlyceum.ludus.core.swiftSpring
import kotlinx.coroutines.launch
import kotlin.math.hypot

// MARK: - Vesuvius drag kit (VesuviusKit.swift: VesDropZones, vesDropZone, vesZoneHit, VesDragToken)
//
// A chunky picture card the child drags onto a character (or a pen): drop zones that report their
// frames in the game's named space, a generous hit test, and a draggable card that springs home
// when refused (a tap counts too — easiest for a 7-year-old).

/**
 * The game's named coordinate space plus the frames of its drop zones in it, in points. Mark the
 * space's root with [vesSpace], each zone with [vesDropZone]; a zone that leaves drops out of [zones].
 */
class VesSpace {
    var root: LayoutCoordinates? = null
    val zones = HashMap<Int, Rect>()

    /** The bounds of `c` in this space, in points. */
    fun rectOf(c: LayoutCoordinates, density: Float): Rect? {
        val r = root ?: return null
        if (!r.isAttached || !c.isAttached) return null
        val b = r.localBoundingBoxOf(c, clipBounds = false)
        return Rect(b.left / density, b.top / density, b.right / density, b.bottom / density)
    }

    /** A point local to `c` (px), in this space (points). */
    fun pointOf(c: LayoutCoordinates, local: Offset, density: Float): Offset? {
        val r = root ?: return null
        if (!r.isAttached || !c.isAttached) return null
        return r.localPositionOf(c, local) / density
    }
}

/** `.coordinateSpace(name:)`: the root the zones and drags are measured in. */
fun Modifier.vesSpace(space: VesSpace): Modifier = this.then(Modifier.onGloballyPositioned { space.root = it })

/** Marks this view as drop zone `id` (frame measured in `space`). */
fun Modifier.vesDropZone(id: Int, space: VesSpace): Modifier = composed {
    val dens = LocalDensity.current.density
    DisposableEffect(id) { onDispose { space.zones.remove(id) } }
    onGloballyPositioned { c -> space.rectOf(c, dens)?.let { space.zones[id] = it } }
}

/** The zone a drop at `p` lands in. Generous: anywhere within `slop` pt of a zone counts, and the
 *  nearest centre wins when padded zones overlap. */
fun vesZoneHit(p: Offset, zones: Map<Int, Rect>, slop: Float = 30f): Int? {
    fun d(r: Rect): Float = hypot(r.center.x - p.x, r.center.y - p.y)
    return zones.filter { it.value.inflate(slop).contains(p) }.minByOrNull { d(it.value) }?.key
}

/**
 * A card the child drags (finger location reported in `space`) or taps. `onRelease` returns whether
 * the drop was taken; if not, the card springs back home. While lifted it grows 1.12× and sits
 * above its siblings.
 */
@Composable
fun VesDragToken(
    space: VesSpace,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: String? = null,
    onRelease: (Offset) -> Boolean,
    onTap: (() -> Unit)? = null,
    onLift: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val offset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var lifted by remember { mutableStateOf(false) }
    val lift by animateFloatAsState(if (lifted) 1.12f else 1f, swiftSpring(0.2, 0.6), label = "lift")
    val en by rememberUpdatedState(enabled)
    val release by rememberUpdatedState(onRelease)
    val tapped by rememberUpdatedState(onTap)
    val lifting by rememberUpdatedState(onLift)
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val scope = rememberCoroutineScope()
    Box(
        modifier
            .zIndex(if (lifted) 1f else 0f)
            .graphicsLayer {
                translationX = offset.value.x * density
                translationY = offset.value.y * density
                scaleX = lift; scaleY = lift
            }
            .onGloballyPositioned { coords[0] = it }
            // VoiceOver / TalkBack: the card is one element; a double-tap is the same as a tap.
            .semantics(mergeDescendants = true) {
                label?.let { contentDescription = it }
                onClick { if (en) tapped?.invoke(); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val k = density
                    val c0 = coords[0] ?: return@awaitEachGesture
                    val start = space.pointOf(c0, down.position, k) ?: return@awaitEachGesture
                    var at = start
                    var picked = false
                    // DragGesture(minimumDistance: 0): the card lifts on touch-down.
                    if (en) { picked = true; lifting?.invoke(); lifted = true }
                    while (true) {
                        val e = awaitPointerEvent()
                        val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                        coords[0]?.let { c -> space.pointOf(c, ch.position, k)?.let { at = it } }
                        if (!ch.pressed) break
                        if (!en) continue
                        if (!picked) { picked = true; lifting?.invoke(); lifted = true }
                        val tr = at - start
                        scope.launch { offset.snapTo(tr) }
                    }
                    var taken = false
                    if (en) {
                        val tr = at - start
                        if (hypot(tr.x, tr.y) < 10) tapped?.invoke() else taken = release(at)
                    }
                    lifted = false
                    if (taken) scope.launch { offset.snapTo(Offset.Zero) }
                    else scope.launch { offset.animateTo(Offset.Zero, swiftSpring(0.42, 0.55)) }
                }
            },
    ) { content() }
}
