package com.timpsonlyceum.ludus.album

import android.app.Activity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.LibraryVoice
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusEconomy
import com.timpsonlyceum.ludus.core.LudusImage
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.linear
import com.timpsonlyceum.ludus.core.luCinzel
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luGaramond
import com.timpsonlyceum.ludus.core.mono
import com.timpsonlyceum.ludus.core.ms
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.LudusStage
import com.timpsonlyceum.ludus.kit.ShellVoice
import com.timpsonlyceum.ludus.villa.Fr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

// MARK: - Small pieces shared by the Album screens (and the game-over goal) (AlbumKit.swift)

/** Every economy message is spoken too, for pre-readers. */
object AlbumVoice {
    /** The line now speaking that was said with a tag (null once it's done or something else spoke). */
    private var current: Any? = null

    fun say(text: String) { current = null; LibraryVoice.say(text, rate = 0.45f) }
    fun stop() { current = null; LibraryVoice.stop() }

    /** Says `text` as the line of whoever holds `tag`, so they can cancel it — and only it — when
     *  they go away (`stop(tag)`): a card that disappears never talks over the next screen. */
    fun say(text: String, tag: Any) {
        current = tag
        LibraryVoice.say(text, rate = 0.45f) { if (current === tag) current = null }
    }
    fun stop(tag: Any) {
        if (current !== tag) return
        current = null
        LibraryVoice.stop()
    }
}

/** The SwiftUI `AlbumPress` button style: a 0.96 dip while pressed (easeOut 0.12). */
fun Modifier.albumPress(label: String? = null, enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val k by animateFloatAsState(if (pressed) 0.96f else 1f, easeOut(0.12), label = "albumPress")
    this
        .graphicsLayer { scaleX = k; scaleY = k }
        .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
        .clickable(src, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
}

/**
 * Press-and-hold to act (a gold ring fills, ~0.6 s); a quick tap only looks and speaks. When not
 * `enabled`, a hold does what a tap does (explain) — never a buzzer.
 */
@Composable
fun HoldToAct(
    enabled: Boolean = true,
    duration: Double = 0.6,
    onTap: () -> Unit,
    onHold: () -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (progress: Float) -> Unit,
) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    // the gesture reads the latest values (pointerInput keeps its first lambda)
    val latest = remember { arrayOfNulls<Any>(3) }
    latest[0] = enabled; latest[1] = onTap; latest[2] = onHold
    Box(
        modifier.pointerInput(duration) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val on = latest[0] as Boolean
                if (on) {
                    Haptics.light()
                    scope.launch { progress.animateTo(1f, linear(duration)) }
                }
                val slop = 24.dp.toPx()
                // 0 = released (a tap), 1 = cancelled (moved / scrolled), null = held the whole time
                val outcome = withTimeoutOrNull(ms(duration)) {
                    var r = 0
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull { it.id == down.id }
                        if (c == null) { r = 1; break }
                        if (c.isConsumed || (c.position - down.position).getDistance() > slop) { r = 1; break }
                        if (!c.pressed) { r = 0; break }
                    }
                    r
                }
                @Suppress("UNCHECKED_CAST")
                when (outcome) {
                    null -> {
                        scope.launch { progress.animateTo(0f, easeOut(0.15)) }
                        if (latest[0] as Boolean) (latest[2] as () -> Unit)() else (latest[1] as () -> Unit)()
                        // swallow the rest of this touch
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                        }
                    }
                    0 -> {
                        if (on) scope.launch { progress.animateTo(0f, easeOut(0.2)) }
                        Sfx.play(SfxKind.tick)
                        (latest[1] as () -> Unit)()
                    }
                    else -> if (on) scope.launch { progress.animateTo(0f, easeOut(0.2)) }
                }
            }
        },
    ) { label(progress.value) }
}

/** A rounded-rect / capsule outline path from its top-left tangent point, clockwise (SwiftUI's
 *  `.trim(from:to:)` order on a shape). */
internal fun roundRectPath(x: Float, y: Float, w: Float, h: Float, r: Float): Path = Path().apply {
    addRoundRect(RoundRect(x, y, x + w, y + h, CornerRadius(min(r, min(w, h) / 2))))
}

/** Draws the first `fraction` of `path`'s length. */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTrimmed(path: Path, fraction: Float, color: Color, stroke: Stroke) {
    if (fraction <= 0f) return
    val pm = PathMeasure()
    pm.setPath(path, false)
    val seg = Path()
    pm.getSegment(0f, pm.length * fraction.coerceAtMost(1f), seg, true)
    drawPath(seg, color, style = stroke)
}

/** A price capsule (silver or gold coin + amount) with the hold ring around it. */
@Composable
fun PriceTag(amount: Int, gold: Boolean = false, afford: Boolean = true, progress: Float = 0f, big: Boolean = false, modifier: Modifier = Modifier) {
    val fg = if (afford) Fr.parchment else Fr.parchment.opacity(0.6f)
    Row(
        modifier
            .semantics { contentDescription = "$amount ${if (gold) "gold" else "silver"}. Hold to buy." }
            .height(if (big) 40.dp else 34.dp)
            .drawWithContent {
                val h = size.height
                drawRoundRect(if (afford) Fr.frame else colorHex(0x5a3a30), cornerRadius = CornerRadius(h / 2))
                val sw = 1.5.dp.toPx()
                drawRoundRect(Fr.gold.opacity(if (afford) 0.8f else 0.35f), Offset(sw / 2, sw / 2), Size(size.width - sw, h - sw),
                    CornerRadius((h - sw) / 2), style = Stroke(sw))
                drawContent()
                if (progress > 0f) {
                    val p = 3.dp.toPx()
                    drawTrimmed(roundRectPath(-p, -p, size.width + 2 * p, h + 2 * p, h / 2 + p), progress, colorHex(0xffe07a),
                        Stroke(4.dp.toPx(), cap = StrokeCap.Round))
                }
            }
            .padding(horizontal = if (big) 16.dp else 12.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        LudusImage(if (gold) "CoinGold" else "CoinSilver", Modifier.size(if (big) 24.dp else 20.dp))
        LuText("$amount", luCinzel(if (big) 19f else 16f, bold = true).mono(), fg, maxLines = 1)
    }
}

/** "12 more" + a "Save for this" button (a piggy bank), or "Saving!" when it's already the goal. */
@Composable
fun SaveForThis(saving: Boolean, need: Int, gold: Boolean = false, modifier: Modifier = Modifier, onSave: () -> Unit) {
    Row(
        modifier
            .dropShadow(CircleShape, Color.Black.opacity(0.25f), 3.dp, y = 2.dp)
            .drawBehind { drawRoundRect(Fr.parchment, cornerRadius = CornerRadius(size.height / 2)) }
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
            LuText("$need more", luGaramond(15f, semibold = true), Fr.ink, maxLines = 1)
            LudusImage(if (gold) "CoinGold" else "CoinSilver", Modifier.size(15.dp))
        }
        Row(
            Modifier
                .graphicsLayer { alpha = if (saving) 0.5f else 1f }      // SwiftUI .disabled(saving) fades the button
                .height(30.dp)
                .drawBehind { drawRoundRect(if (saving) Fr.gold else colorHex(0x3f7a4a), cornerRadius = CornerRadius(size.height / 2)) }
                .then(if (saving) Modifier else Modifier.clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onSave))
                .testTag("album.saveForThis")
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            LuText("🐷", sysFont(15f))
            LuText(if (saving) "SAVING!" else "SAVE FOR THIS", luCinzel(11.5f, bold = true).tracking(0.4f),
                if (saving) Fr.frameDeep else Fr.parchment, maxLines = 1)
        }
    }
}

/** A rounded gold fill bar. */
@Composable
fun FillBar(fraction: Double, modifier: Modifier = Modifier, height: Float = 8f, track: Color = Color.Black.opacity(0.3f)) {
    Box(modifier.fillMaxWidth().height(height.dp).drawBehind {
        val hh = size.height
        drawRoundRect(track, cornerRadius = CornerRadius(hh / 2))
        val f = min(1.0, max(0.0, fraction)).toFloat()
        val w = max(if (fraction > 0) hh else 0f, size.width * f)
        if (w > 0f) drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xfff0a8), Fr.gold, colorHex(0xc98a3c))),
            size = Size(w, hh), cornerRadius = CornerRadius(hh / 2))
    })
}

/** The Album's header: back, a title, and the purse — silver, plus gold only where gold is spent. */
@Composable
fun AlbumHeader(
    title: String,
    subtitle: String? = null,
    sealKey: String? = null,          // a world page: its seal from the map beside the name
    silver: Int? = null,
    gold: Int? = null,
    onBack: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).drawBehind {
                drawCircle(Fr.frame)
                drawCircle(Fr.gold, radius = size.minDimension / 2 - 0.75.dp.toPx(), style = Stroke(1.5.dp.toPx()))
            }.clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onBack)
                .semantics { contentDescription = "Back" }.testTag("album.back"),
            contentAlignment = Alignment.Center,
        ) { Symbol("chevron.left", 18f, Fr.gold, weight = Heavy) }
        if (sealKey != null) {
            Shadowed(Color.Black.opacity(0.35f), 2f, y = 1f) {
                LudusImage("Seal$sealKey", Modifier.size(46.dp), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
            }
        }
        // (layoutPriority(-1): the title gives way to the purses)
        Column(Modifier.weight(1f, fill = true), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            LuText(title.uppercase(), luCinzel(22f, bold = true).tracking(1.2f), Fr.parchment, maxLines = 1, minimumScaleFactor = 0.6f)
            if (subtitle != null) LuText(subtitle, luGaramond(14f, semibold = true), Fr.gold, maxLines = 1)
        }
        Spacer(Modifier.width(4.dp))   // iOS's Spacer(minLength: 4) in the spaced HStack
        if (silver != null) Purse("CoinSilver", silver)
        if (gold != null) Purse("CoinGold", gold)
    }
}

@Composable
private fun Purse(img: String, v: Int) {
    Row(
        Modifier
            .semantics { contentDescription = "$v ${if (img == "CoinGold") "gold" else "silver"}" }
            .drawBehind {
                drawRoundRect(Fr.frame, cornerRadius = CornerRadius(size.height / 2))
                val sw = 1.dp.toPx()
                drawRoundRect(Fr.gold.opacity(0.7f), Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw),
                    CornerRadius((size.height - sw) / 2), style = Stroke(sw))
            }
            .padding(horizontal = 11.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        LudusImage(img, Modifier.size(24.dp))
        LuText(if (v >= 10_000) String.format(Locale.US, "%.1fk", v / 1000.0) else "$v", luCinzel(18f, bold = true).mono(), Fr.parchment, maxLines = 1)
    }
}

/** The red-and-gold fresco frame around a cover (`.albumFrame(radius:)`): wrap the content. */
@Composable
// (iOS's `.frame(height: h).albumFrame()` pads 6 OUTSIDE the h-tall content: callers pass h + 12.)
fun AlbumFrame(modifier: Modifier = Modifier, radius: Float = 8f, content: @Composable () -> Unit) {
    Box(
        modifier
            .dropShadow(RoundedCornerShape((radius + 4).dp), Color.Black.opacity(0.35f), 8.dp, y = 4.dp)
            .drawBehind {
                val r = (radius + 4).dp.toPx()
                drawRoundRect(Fr.frame, cornerRadius = CornerRadius(r))
                val s2 = 2.dp.toPx()
                drawRoundRect(Fr.gold, Offset(s2 / 2, s2 / 2), Size(size.width - s2, size.height - s2), CornerRadius(r - s2 / 2), style = Stroke(s2))
                val i = 3.dp.toPx()
                val s1 = 1.dp.toPx()
                drawRoundRect(Fr.gold.opacity(0.5f), Offset(i + s1 / 2, i + s1 / 2), Size(size.width - 2 * i - s1, size.height - 2 * i - s1),
                    CornerRadius((radius + 1).dp.toPx() - s1 / 2), style = Stroke(s1))
            }
            .padding(6.dp),
    ) {
        Box(Modifier.clip(RoundedCornerShape(radius.dp))) { content() }
    }
}

/** The Album's backdrop: deep Pompeian red with a soft light from above. */
@Composable
fun AlbumBackdrop(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().drawBehind {
        drawRect(Brush.verticalGradient(listOf(colorHex(0x7a2418), Fr.frameDeep, colorHex(0x3e100b))))
        drawRect(Brush.radialGradient(listOf(colorHex(0xffcf7a).opacity(0.18f), Color.Transparent),
            center = Offset(size.width / 2, 0f), radius = 520.dp.toPx()))
    })
}

/** iOS `.statusBarHidden(true)` (the album hides it, as the games do). */
@Composable
internal fun AlbumHideStatusBar() {
    val view = LocalView.current
    DisposableEffect(Unit) {
        val window = (view.parent as? DialogWindowProvider)?.window ?: (view.context as? Activity)?.window
        val c = window?.let { WindowCompat.getInsetsController(it, view) }
        c?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c?.hide(WindowInsetsCompat.Type.statusBars())
        onDispose { c?.show(WindowInsetsCompat.Type.statusBars()) }
    }
}

/** SwiftUI `.fullScreenCover`: [content] in its own full-screen window over everything (the game
 *  under it keeps its state). System Back = [onDismiss]. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun AlbumCover(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnClickOutside = false)) {
        val view = LocalView.current
        DisposableEffect(Unit) {
            (view.parent as? DialogWindowProvider)?.window?.let { w ->
                w.setDimAmount(0f)
                w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
                // over the camera cutout too (as the activity is, edge to edge), or the game shows through
                // a band at the top while the status bar is hidden
                if (android.os.Build.VERSION.SDK_INT >= 28) {
                    w.attributes = w.attributes.apply {
                        layoutInDisplayCutoutMode = if (android.os.Build.VERSION.SDK_INT >= 30)
                            android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                        else android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
            }
            onDispose {}
        }
        Box(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) { LudusStage { content() } }
    }
}

// MARK: - The saving goal, as a picture and a fill bar (Album home, and after every game)

/**
 * What the child is saving for (a card or a prize), or — with no goal — the next card on the stall
 * they can reach. Shown on the game-over card (`ArcadeHooks.goalView`) and at the top of the Album.
 *
 * On the game-over card it is also where a laurel's GIFT shows up: building it builds an AlbumBook,
 * whose refresh grants any laurel gift due — so a game just won shows "A new card for your album!"
 * with the card's face. Tapping it opens the Album over the game (on the gift's reveal, or at the
 * stall when the goal is ready to buy).
 */
@Composable
fun EconomyGoalView(dark: Boolean = true) {    // on the game-over glass (light text) or on the album's parchment
    val book = remember { AlbumBook() }
    var spoken by remember { mutableStateOf(false) }
    var showAlbum by remember { mutableStateOf(false) }
    PrizeBook.shared.prizes   // read: a prize goal redraws when the list loads

    class Goal(val title: String, val card: AlbumCard?, val emoji: String?, val price: Int, val gold: Boolean, val saving: Boolean)

    fun goal(): Goal? {
        val g = book.goal
        if (g != null) {
            if (g.startsWith("prize:")) {
                val id = g.drop(6)
                PrizeBook.shared.prizes.firstOrNull { it.id == id }?.let { p ->
                    return Goal(p.name, null, p.emoji, p.cost, !p.isSilver, true)
                }
            } else {
                val c = AlbumData.card(g)
                if (c != null && !book.owns(c.id)) return Goal(c.name, c, null, c.price, c.gold, true)
            }
        }
        // no goal: the cheapest card on the stall right now
        val c = book.stallCards.filter { !book.owns(it.id) }.minByOrNull { it.price } ?: return null
        return Goal(c.name, c, null, c.price, false, false)
    }

    /** Cards a laurel brought just now (game-over only). */
    val gifts = if (dark) book.justGiven else emptyList()

    fun open() {
        if (!dark) return
        Haptics.tap(); Sfx.play(SfxKind.coin)
        ShellVoice.cancelAfterCurrent()     // the album speaks for itself
        Album.hintSeen()
        showAlbum = true
    }

    LaunchedEffect(Unit) {
        book.refresh()
        // After a game, say it once for pre-readers — after the shell's spoken summary, and only if
        // this card is still on screen (and the album hasn't been opened over it).
        if (dark && !spoken) {
            spoken = true
            val gs = book.justGiven
            val gl = goal()
            val line: String? = if (gs.isNotEmpty()) {
                "You won a laurel, and a new card for your album: ${gs.first().name}! Tap it to see it."
            } else if (gl != null) {
                val have = if (gl.gold) book.aurei else book.denarii
                val coin = if (gl.gold) LudusEconomy.gold(gl.price - have) else LudusEconomy.silver(gl.price - have)
                if (have >= gl.price) "You can buy ${gl.title} now! Tap here to open your album."
                else (if (gl.saving) "Saving for ${gl.title}: $coin to go." else "${gl.title} is at the market stall: $coin to go.")
            } else null
            // after the shell's spoken summary — dropped if the card goes or anything else speaks
            if (line != null) ShellVoice.sayAfterCurrent(line)
        }
    }

    val gift = gifts.firstOrNull()
    if (gift != null) {
        GiftPanel(gift, gifts.size, ::open)
    } else {
        goal()?.let { g -> GoalPanel(book, dark, g.title, g.card, g.emoji, g.price, g.gold, g.saving, ::open) }
    }

    if (showAlbum) {
        AlbumCover(onDismiss = { showAlbum = false; book.refresh() }) {
            AlbumView(onClose = { showAlbum = false; book.refresh() })
        }
    }
}

@Composable
private fun GiftPanel(c: AlbumCard, count: Int, open: () -> Unit) {
    val shine = remember { Animatable(0f) }
    var shone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        launch { delay(500); Sfx.play(SfxKind.sparkle) }
        delay(400)
        shone = true
        shine.animateTo(1f, swiftSpring(0.5, 0.5))
    }
    Row(
        Modifier
            .widthIn(max = 360.dp)
            .fillMaxWidth()
            .albumPress("A new card for your album: ${c.name}. Open the album.", onClick = open)
            .testTag("over.albumGift")
            .drawBehind {
                val r = CornerRadius(14.dp.toPx())
                drawRoundRect(Color.White.opacity(0.1f), cornerRadius = r)
                val sw = 1.5.dp.toPx()
                drawRoundRect(colorHex(Lu.gold).opacity(0.8f), Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw),
                    CornerRadius(14.dp.toPx() - sw / 2), style = Stroke(sw))
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.Center) {
            AlbumCardView(c, CardLook.fresh, width = 60f, modifier = Modifier.graphicsLayer { rotationZ = 4f - 8f * shine.value })
            if (shone) SparkleBurst()
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LuText("A new card for your album!", luFont(16f, Heavy), colorHex(Lu.gold), maxLines = 2, minimumScaleFactor = 0.8f)
            LuText(c.name, luCinzel(15f, bold = true), colorHex(Lu.ink), maxLines = 1, minimumScaleFactor = 0.7f)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                LuText(if (count > 1) "A gift for your laurels · tap to see them" else "A gift for your laurel · tap to see it",
                    luFont(12f, FontWeight.Bold), colorHex(Lu.inkDim), Modifier.weight(1f, fill = false), maxLines = 1, minimumScaleFactor = 0.7f)
                Symbol("chevron.right", 11f, colorHex(Lu.gold), weight = Heavy)
            }
        }
        Spacer(Modifier.width(0.dp))   // iOS's Spacer(minLength: 0): one more spaced gap
    }
}

@Composable
private fun GoalPanel(book: AlbumBook, dark: Boolean, title: String, card: AlbumCard?, emoji: String?, price: Int, gold: Boolean,
                      saving: Boolean, open: () -> Unit) {
    val have = if (gold) book.aurei else book.denarii
    val ready = have >= price
    Row(
        Modifier
            .widthIn(max = 360.dp)
            .fillMaxWidth()
            .then(if (dark) Modifier.albumPress(onClick = open) else Modifier)   // inside the album it's only a picture
            .testTag("over.albumGoal")
            .drawBehind {
                val r = CornerRadius(14.dp.toPx())
                drawRoundRect(if (dark) Color.White.opacity(0.08f) else Fr.parchment, cornerRadius = r)
                if (ready && dark) {
                    val sw = 1.5.dp.toPx()
                    drawRoundRect(colorHex(Lu.gold).opacity(0.8f), Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw),
                        CornerRadius(14.dp.toPx() - sw / 2), style = Stroke(sw))
                }
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (card != null) AlbumCardView(card, CardLook.fresh, width = 40f)
        else Box(Modifier.width(40.dp).height(56.dp), contentAlignment = Alignment.Center) { LuText(emoji ?: "🎁", sysFont(34f)) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            LuText(if (saving) "Saving for $title" else "At the stall: $title",
                if (dark) luFont(14f, Heavy) else luCinzel(14f, bold = true), if (dark) colorHex(Lu.ink) else Fr.ink,
                maxLines = 1, minimumScaleFactor = 0.7f)
            FillBar(have.toDouble() / max(1, price), height = 9f, track = if (dark) Color.White.opacity(0.15f) else Color.Black.opacity(0.15f))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                LudusImage(if (gold) "CoinGold" else "CoinSilver", Modifier.size(14.dp))
                LuText(if (ready) "You can buy it now — tap to open your album!" else "${min(have, price)} of $price · ${price - have} more",
                    if (dark) luFont(12f, FontWeight.Bold) else luGaramond(13f, semibold = true),
                    if (dark) colorHex(if (ready) Lu.gold else Lu.inkDim) else Fr.ink.opacity(0.75f),
                    maxLines = 1, minimumScaleFactor = 0.7f)
            }
        }
        if (dark) Symbol("chevron.right", 13f, colorHex(if (ready) Lu.gold else Lu.inkDim), weight = Heavy)
    }
}
