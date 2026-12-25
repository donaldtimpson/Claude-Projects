package com.timpsonlyceum.lyceum.ui.screens

import com.timpsonlyceum.lyceum.ui.theme.iosShadow
import com.timpsonlyceum.lyceum.content.ContentStore
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import com.timpsonlyceum.lyceum.isTablet
import android.graphics.BitmapFactory
import android.view.Window
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.lyceum.ui.components.FLAG_EMOJI_SCALE
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.timpsonlyceum.lyceum.drills.GeoMapKind
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.ui

// The full-screen landscape tap-to-locate screen (iOS LocateScreen.swift), and the
// small pieces the drill screens share: the flag images, the green/red flash, the
// result card, and the glass close disc.

/** U.S. state flags ("us-ca"): downloaded or bundled PNGs (see ContentStore). Cached. */
object FlagImages {
    private val cache = HashMap<String, ImageBitmap?>()
    fun load(context: Context, name: String): ImageBitmap? = synchronized(cache) {
        cache.getOrPut(name) {
            runCatching {
                ContentStore.openFlag(context, name).use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
            }.getOrNull()
        }
    }

    /** Drops decoded flags so new ones are read after a content update. */
    fun clear() = synchronized(cache) { cache.clear() }
}

/** A bundled flag image at a fixed height, with a rounded hairline edge. */
@Composable
fun FlagImage(name: String, height: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val img = remember(name) { FlagImages.load(context, name) } ?: return
    val shape = RoundedCornerShape(3.dp)
    Image(
        img, contentDescription = null, contentScale = ContentScale.Fit,
        modifier = modifier
            .height(height)
            .aspectRatio(img.width.toFloat() / img.height)
            .clip(shape)
            .border(0.5.dp, Theme.line, shape),
    )
}

/**
 * The flag beside the "Find X" prompt, as on iOS: a country's emoji flag (its own run,
 * so the emoji font composes it), a U.S. state's bundled image.
 */
@Composable
fun LocateFlag(kind: GeoMapKind, id: String) {
    if (kind == GeoMapKind.WORLD) {
        val flag = atlas(kind).region(id)?.flag.orEmpty()
        if (flag.isNotEmpty()) Text(flag, fontSize = (26 * FLAG_EMOJI_SCALE).sp)
        return
    }
    val iso = atlas(kind).region(id)?.iso ?: return
    FlagImage("us-${iso.lowercase()}", 22.dp)
}

/**
 * The full-screen tint that blinks green or red on an answer, behind the content
 * so it washes the margins rather than tinting the map itself — iOS `DrillFlash`.
 */
@Composable
fun DrillFlash(correct: Boolean?) {
    val c by animateColorAsState(
        when (correct) {
            true -> Theme.success.copy(alpha = 0.22f)
            false -> Theme.danger.copy(alpha = 0.22f)
            null -> Color.Transparent
        },
        tween(150), label = "drill-flash",
    )
    Box(Modifier.fillMaxSize().background(c))
}

/** The compact translucent result card shown over the map during a reveal. */
@Composable
fun DrillResultCard(ok: Boolean, detail: String?, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier
            .widthIn(max = 260.dp)
            .iosShadow(Color(0x40000000), blur = 8.dp, y = 2.dp, radius = 12.dp, cutout = true)
            .clip(shape)
            .background(Theme.card.copy(alpha = 0.86f))
            .border(0.5.dp, Color.White.copy(alpha = 0.18f), shape)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        CorrectLabel(ok, ui(15, FontWeight.Bold), 12f)
        if (detail != null) Text(detail, style = ui(13).copy(color = Theme.ink))
    }
}

/** The locate screens' close button: a frosted disc with a gold ✕. */
@Composable
fun GlassClose(label: String = "Close", onClick: () -> Unit) {
    Box(
        Modifier
            .size(42.dp)
            .iosShadow(Color(0x33000000), blur = 6.dp, y = 2.dp, circle = true, cutout = true)
            .clip(CircleShape)
            // iOS's ultra-thin material over the parchment: a soft grey by day, a warm
            // charcoal by night (sampled from the simulator); its hairline edge doesn't show.
            .background(Color(if (com.timpsonlyceum.lyceum.ui.theme.ThemeState.dark) 0xFF262020 else 0xFFECEAE5))
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        com.timpsonlyceum.lyceum.ui.components.SfIcon(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.xmark, 17f, Theme.gold300)
    }
}

internal fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/** The window this composable is drawn into (a drill's full-screen dialog, else the activity's). */
@Composable
internal fun currentWindow(): Window? {
    val view = LocalView.current
    return (view.parent as? DialogWindowProvider)?.window ?: LocalContext.current.findActivity()?.window
}

/**
 * Real landscape (either direction) while on screen, back to what it was on exit,
 * with the status bar hidden — iOS `.landscapeWhilePresented()` + `.statusBarHidden()`.
 */
@Composable
fun LandscapeWhilePresented() {
    val context = LocalContext.current
    val window = currentWindow()
    val view = LocalView.current
    DisposableEffect(Unit) {
        // On a phone, the one place the app leaves portrait. A tablet already turns
        // freely, and iPadOS ignores the landscape request for a multitasking app.
        val activity = context.findActivity()?.takeIf { !it.isTablet() }
        val prior = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.hide(WindowInsetsCompat.Type.statusBars())
        onDispose {
            activity?.requestedOrientation = prior
            controller?.show(WindowInsetsCompat.Type.statusBars())
        }
    }
}

/**
 * The full-screen landscape tap-to-locate screen, shared by Practice, Learn and
 * Rapid Fire so they present identically. The map fills the frame; the caller
 * supplies a mode-specific [topBar], the reveal state, and the tap handler.
 */
@Composable
fun LocateScreen(
    kind: GeoMapKind,
    targetId: String,
    prompt: String,
    revealed: Boolean,
    tappedId: String?,
    flash: Boolean?,
    showCard: Boolean = true,
    resultOK: Boolean = false,
    resultDetail: String? = null,
    onAdvanceTap: (() -> Unit)? = null,
    onTap: (String?) -> Unit,
    topBar: @Composable () -> Unit,
) {
    LandscapeWhilePresented()
    Box(Modifier.fillMaxSize().background(Theme.parchment)) {
        DrillFlash(flash)
        Column(
            Modifier
                .fillMaxSize()
                .symmetricSafeArea()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            topBar()
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Find $prompt", style = ui(22, FontWeight.Bold).copy(color = Theme.ink))
                LocateFlag(kind, targetId)
            }
            // The map is at most twice as wide as it is tall (iOS LocateScreen), so a phone's
            // landscape frame, and with it the zoomed window, is the same shape on both.
            Box(
                Modifier.fillMaxWidth().weight(1f).layout { m, c ->
                    val w = minOf(c.maxWidth, (c.maxHeight * 2.0f).toInt())
                    val p = m.measure(androidx.compose.ui.unit.Constraints.fixed(w, c.maxHeight))
                    layout(c.maxWidth, c.maxHeight) { p.place((c.maxWidth - w) / 2, 0) }
                },
            ) {
                MapTapCard(kind, targetId, revealed, tappedId, fillFrame = true, onTap = onTap)
                // Tap anywhere after answering to skip ahead early.
                if (revealed && onAdvanceTap != null) {
                    Box(
                        Modifier.matchParentSize().pointerInput(targetId) {
                            detectTapGestures { onAdvanceTap() }
                        },
                    )
                }
                androidx.compose.animation.AnimatedVisibility(
                    revealed && showCard, enter = fadeIn(), exit = fadeOut(),
                    modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
                ) {
                    DrillResultCard(resultOK, resultDetail)
                }
            }
        }
    }
}

/** The locate screens' top bar row: close, progress, and whatever trails it. */
@Composable
fun LocateTopBar(onClose: () -> Unit, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlassClose(onClick = onClose)
        content()
    }
}


/**
 * The cutout and navigation bar insets with the larger side margin on both sides, and at
 * least iPhone's 62 pt landscape margin: the map and its bar stay centred on the screen,
 * the same size as on iPhone, whichever way the phone is turned.
 */
@Composable
private fun Modifier.symmetricSafeArea(): Modifier {
    val insets = WindowInsets.displayCutout.union(WindowInsets.navigationBars)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val dir = androidx.compose.ui.platform.LocalLayoutDirection.current
    // (A tablet, like iPad, has no landscape margin of its own.)
    val phone = androidx.compose.ui.platform.LocalContext.current.findActivity()?.isTablet() != true
    val side = maxOf(if (phone) 62.dp else 0.dp, with(density) { maxOf(insets.getLeft(this, dir), insets.getRight(this, dir)).toDp() })
    val top = with(density) { insets.getTop(this).toDp() }
    val bottom = with(density) { insets.getBottom(this).toDp() }
    return this.padding(start = side, end = side, top = top, bottom = bottom)
}
