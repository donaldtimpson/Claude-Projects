package com.timpsonlyceum.lyceum.ui.components

import com.timpsonlyceum.lyceum.ui.theme.iosShadow
import com.timpsonlyceum.lyceum.ui.theme.CARD_LIFT
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.ThemeState
import com.timpsonlyceum.lyceum.ui.theme.display
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui

// The app's own materials, on top of the shared web palette — a port of edu-ios
// Sources/Views/Ornaments.swift. The web is paper and ink; the app is the bound
// book: oxblood leather for the mastheads that open each tab, gold leaf for
// progress, rules and numerals, and pages (grouped "codex" lists) in place of a
// stack of separate cards.

// MARK: - Materials

object Gilt {
    val stops = arrayOf(
        0f to Color(0xFF9A7420),
        0.32f to Color(0xFFD6AA42),
        0.52f to Color(0xFFF4E09C),
        0.74f to Color(0xFFCF9F34),
        1f to Color(0xFFA57B22),
    )
    /** Gold leaf, lit from the top left: rings, medallions, numerals. */
    val diagonal: Brush = Brush.linearGradient(*stops)
    /** Gold leaf along a bar. */
    val bar: Brush = Brush.horizontalGradient(*stops)
}

object Leather {
    /** Leather for mastheads and primary buttons: crimson by day, oxblood by night. */
    val top get() = Color(if (ThemeState.dark) 0xFF431212 else 0xFF8E2424)
    val bottom get() = Color(if (ThemeState.dark) 0xFF220808 else 0xFF5C1212)
    /** The masthead's own top colour, used for anything above it (overscroll). */
    val mastheadTop get() = Color(if (ThemeState.dark) 0xFF561B16 else 0xFFA13628)
    val brush: Brush get() = Brush.verticalGradient(listOf(top, bottom))

    /** Text set on leather, in either theme. */
    val onLeather = Color(0xFFF7EEDB)
    val onLeatherSoft = Color(0xFFF7EEDB).copy(alpha = 0.74f)
    val giltText = Color(0xFFE8C96E)
}

/**
 * The leather: a crimson field lit softly from the top left, falling away to wine at
 * the bottom right, edged with one fine gilt line. In dark mode the same on oxblood.
 * iOS draws a 3×3 mesh gradient; this is its two dominant gradients (the diagonal
 * fall-off and the top-left light) layered, which reads the same at phone scale.
 */
fun Modifier.leather(hairline: Boolean = true): Modifier = drawBehind {
    val dark = ThemeState.dark
    fun c(l: Long, d: Long) = Color(if (dark) d else l)
    drawRect(
        Brush.linearGradient(
            0f to c(0xFF942828, 0xFF4A1616),
            0.45f to c(0xFF7A1C22, 0xFF361012),
            1f to c(0xFF4A0F24, 0xFF1A0712),
            start = Offset(size.width * 0.2f, 0f),
            end = Offset(size.width, size.height),
        ),
    )
    // The light, from the top left.
    drawRect(
        Brush.radialGradient(
            listOf(c(0xFFA63A2C, 0xFF5A1C16), Color.Transparent),
            center = Offset(0f, 0f),
            radius = maxOf(size.width, size.height) * 0.75f,
        ),
    )
    // The left edge stays warm to the bottom, as in the mesh's left column.
    // A radial wash anchored at the bottom-left corner, so it has no edges.
    drawRect(
        Brush.radialGradient(
            listOf(c(0xFF6C1A1E, 0xFF2C0C0E).copy(alpha = 0.5f), Color.Transparent),
            center = Offset(0f, size.height),
            radius = maxOf(size.width * 0.55f, size.height * 0.6f),
        ),
    )
    if (hairline) {
        val h = 0.75.dp.toPx()
        drawRect(
            Brush.horizontalGradient(
                listOf(Leather.giltText.copy(alpha = 0f), Leather.giltText.copy(alpha = 0.7f), Leather.giltText.copy(alpha = 0f)),
            ),
            topLeft = Offset(0f, size.height - h),
            size = Size(size.width, h),
        )
    }
}

@Composable
fun LeatherBackground(modifier: Modifier = Modifier) {
    Box(modifier.leather())
}

// MARK: - Chrome
//
// The app's one navigation bar: a slim band of tooled leather with a gilt rule, a
// cream title and dark, gilt-ringed buttons, in either theme. Over a masthead it
// starts clear (the masthead *is* the bar): the masthead's text slips out of sight
// at the bar's edge, and once the last of it has gone the bar's own leather fades
// in. On a screen without a masthead it's leather from the start.

/** A button in a chrome bar, drawn by [ChromeScreen] so every bar button matches. */
data class ChromeAction(
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit,
)

/** Measured geometry shared by a [ChromeScreen] and the masthead inside it. */
class ChromeState(val masthead: Boolean) {
    /** The bar's bottom edge, in root pixels. */
    var barBottom by mutableFloatStateOf(0f)
    /** The bottom of the masthead's text, in root pixels; null until measured. */
    var textBottom by mutableStateOf<Float?>(null)
    var density by mutableFloatStateOf(1f)

    /** 0 while the masthead fills the bar, 1 once it's gone (or there isn't one). */
    val solid: Float
        get() {
            if (!masthead) return 1f
            val tb = textBottom ?: return 1f
            return ((barBottom + 16 * density - tb) / (24 * density)).coerceIn(0f, 1f)
        }
}

val LocalChrome = compositionLocalOf<ChromeState?> { null }

/** The height of the chrome bar including the status bar; content pads its top by this. */
val LocalChromeInset = compositionLocalOf { 0.dp }

/** The bar's own height, below the status bar. */
val ChromeBarHeight = 56.dp

/**
 * A screen in the app's chrome. [content] is drawn from the very top of the screen,
 * under the bar: a masthead screen opens with [Masthead] (which pads itself), any
 * other screen pads its top by [LocalChromeInset] (or uses [chromeTopPadding]).
 *
 * - [onBack]: shows the back disc (null on a tab's root).
 * - [leading]: a leading button in place of Back (a full-screen session's Close).
 * - [masthead] false: leather bar from the start.
 * - [crest]: the Lyceum wordmark in the bar while it's over the masthead.
 */
@Composable
fun ChromeScreen(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    leading: ChromeAction? = null,
    actions: List<ChromeAction> = emptyList(),
    masthead: Boolean = true,
    crest: Boolean = false,
    content: @Composable () -> Unit,
) {
    val state = remember(masthead) { ChromeState(masthead) }
    val density = LocalDensity.current
    state.density = density.density
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val inset = statusTop + ChromeBarHeight

    CompositionLocalProvider(LocalChrome provides state, LocalChromeInset provides inset) {
        Box(modifier.fillMaxSize().background(Theme.page)) {
            content()

            val solid = state.solid
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(inset)
                    .onGloballyPositioned { state.barBottom = it.positionInRoot().y + it.size.height }
                    .graphicsLayer { alpha = solid }
                    .leather(),
            )
            // Bar content sits above the leather layer at full opacity.
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = statusTop)
                    .height(ChromeBarHeight)
                    // iOS's bar buttons sit 16 pt in from the edges (disc centre 35 pt).
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.widthIn(min = 38.dp)) {
                    when {
                        leading != null -> ChromeDisc(leading.icon, leading.label, leading.onClick)
                        onBack != null -> ChromeDisc(SfGlyphs.chevronLeft, "Back", onBack)
                    }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        title,
                        style = serif(17, FontWeight.SemiBold).copy(color = Leather.onLeather),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.alpha(solid).padding(horizontal = 8.dp),
                    )
                    if (crest && solid < 1f) LyceumCrest(Modifier.alpha(1f - solid))
                }
                Row(Modifier.widthIn(min = 38.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    actions.forEach { ChromeDisc(it.icon, it.label, it.onClick) }
                }
            }
        }
    }
}

/** Top padding for a screen without a masthead, so content starts under the bar. */
@Composable
fun Modifier.chromeTopPadding(extra: Dp = 0.dp): Modifier = padding(top = LocalChromeInset.current + extra)

/** A bar button's face: a dark disc with a gilt hairline and a cream glyph. */
@Composable
fun ChromeDisc(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    // iOS's bars draw their 16 pt symbols at the large image scale: SF glyphs (drawn at the
    // symbol's point size) grow to match; the older chrome glyphs already carry that size.
    // (sf_flagCheckered is drawn at its bar size already.)
    scale: Float = if (icon.name.startsWith("sf_") && icon.name != "sf_flagCheckered") 1.27f else 1f,
) {
    // Under a large sheet iOS sets the page back behind it, so the bar's buttons never show
    // past the sheet's rounded top corners; here they fade out instead (not the sheet's own ✕).
    val view = androidx.compose.ui.platform.LocalView.current
    val inSheet = remember(view) {
        generateSequence(view.parent) { it.parent }.any { it is androidx.compose.ui.window.DialogWindowProvider }
    }
    val covered = !inSheet && SheetCover.open > 0
    val shown by animateFloatAsState(if (covered) 0f else 1f, tween(200), label = "chrome-disc")
    Box(
        Modifier
            .alpha(shown)
            .size(38.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.24f))
            .border(0.75.dp, giltBrush(0.6f), CircleShape)
            // Never takes input focus: after typing with a hardware keyboard (non-touch mode),
            // a text field giving up focus handed it to the first bar disc, which then kept a
            // grey focus fill (iOS bar buttons never take focus like this). TalkBack's own
            // accessibility focus is unaffected.
            .focusProperties { canFocus = false }
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        // Material icons (24 dp) sit at 20 dp; drawn SF stand-ins (ChromeGlyphs) carry their own size.
        val size = if (icon.defaultWidth == 24.dp) androidx.compose.ui.unit.DpSize(20.dp, 20.dp)
        else androidx.compose.ui.unit.DpSize(icon.defaultWidth * scale, icon.defaultHeight * scale)
        Icon(icon, contentDescription = null, tint = Leather.onLeather, modifier = Modifier.size(size))
    }
}

/** How many confirmations / alerts are up: iOS greys the tab bar's tint meanwhile. */
object SystemDim {
    var count by mutableIntStateOf(0)
}

/** How many large sheets are up (see `Modifier.largeSheet`): the page's bar buttons hide meanwhile. */
object SheetCover {
    var open by mutableIntStateOf(0)
}

/** The wordmark that sits in the bar over a tab's masthead. */
@Composable
fun LyceumCrest(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        GiltDiamond(4.5.dp)
        Text(
            "THE TIMPSON LYCEUM",
            style = display(11.5f).copy(brush = Gilt.diagonal, letterSpacing = 2.2.sp),
            maxLines = 1,
            softWrap = false,
        )
        GiltDiamond(4.5.dp)
    }
}

// MARK: - Masthead

/**
 * The leather band that opens a tab. Drawn from the top of the screen, under the
 * bar, so the top of the screen is always leather; leaves room at the bottom for
 * the first card to overlap the edge (offset that card by `-overlap`).
 */
@Composable
fun Masthead(
    modifier: Modifier = Modifier,
    overlap: Dp = 36.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .leather()
            .padding(top = LocalChromeInset.current + 6.dp)
            .padding(horizontal = 20.dp)
            .padding(bottom = 22.dp + overlap),
    ) {
        Column(Modifier.clipsUnderBar()) { content() }
    }
}

/**
 * Text on a masthead: hidden where it passes under the bar, feathered over 14dp,
 * and reported so the bar knows when it has all gone.
 */
@Composable
fun Modifier.clipsUnderBar(): Modifier {
    val chrome = LocalChrome.current ?: return this
    var top by remember { mutableFloatStateOf(0f) }
    return this
        .onGloballyPositioned {
            top = it.positionInRoot().y
            chrome.textBottom = top + it.size.height
        }
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val line = chrome.barBottom - top
            if (line > -20f) {
                val feather = 14.dp.toPx()
                val start = line - 10.dp.toPx()
                drawRect(
                    Brush.verticalGradient(
                        0f to Color.Transparent, 1f to Color.Black,
                        startY = start, endY = start + feather,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
        }
}

/** Small Cinzel caps in gold, for the line above a masthead's title. */
@Composable
fun GiltEyebrow(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = display(12).copy(brush = Gilt.diagonal, letterSpacing = 2.4.sp),
        modifier = modifier,
    )
}

/** A masthead's title: large serif in cream. */
@Composable
fun MastheadTitle(text: String, modifier: Modifier = Modifier, size: Int = 32) {
    Text(
        text,
        style = serif(size, FontWeight.Bold).copy(color = Leather.onLeather, lineHeight = (size * 1.12f).sp),
        modifier = modifier.semantics { heading() },
    )
}

/**
 * A tab's search, set into its masthead: a dark groove in the leather with cream
 * type, and a Cancel once it's in use.
 */
@Composable
fun LeatherSearchField(
    prompt: String,
    text: String,
    onTextChange: (String) -> Unit,
    focused: Boolean,
    onFocusChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = remember { FocusRequester() }
    val manager = LocalFocusManager.current
    val active = focused || text.isNotEmpty()
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .height(40.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.26f))
                .border(0.75.dp, giltBrush(if (focused) 0.75f else 0.35f), CircleShape)
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { focus.requestFocus() }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SfIcon(SfGlyphs.magnifyingglass, 15f, Leather.onLeatherSoft)
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                if (text.isEmpty()) Text(prompt, style = ui(16).copy(color = Leather.onLeatherSoft), maxLines = 1)
                BasicTextField(
                    value = text,
                    onValueChange = onTextChange,
                    singleLine = true,
                    textStyle = ui(16).copy(color = Leather.onLeather),
                    cursorBrush = SolidColor(Leather.giltText),
                    keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search, autoCorrectEnabled = false),
                    keyboardActions = KeyboardActions(onSearch = { manager.clearFocus() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus)
                        .onFocusChanged { onFocusChange(it.isFocused) }
                        .semantics { contentDescription = prompt },
                )
            }
            if (text.isNotEmpty()) {
                Icon(
                    SfGlyphs.xmarkCircleFill, contentDescription = "Clear search", tint = Leather.onLeatherSoft,
                    modifier = Modifier.clickable { onTextChange("") }.size(SfGlyphs.sized(SfGlyphs.xmarkCircleFill, 17f)),
                )
            }
        }
        if (active) {
            Text(
                "Cancel",
                style = ui(16, FontWeight.Medium).copy(color = Leather.onLeather),
                modifier = Modifier
                    .padding(start = 12.dp)
                    .clickable {
                        onTextChange("")
                        manager.clearFocus()
                        onFocusChange(false)
                    },
            )
        }
    }
}

/** Gold leaf at partial opacity (hairlines on leather). */
fun giltBrush(alpha: Float): Brush =
    Brush.linearGradient(*Gilt.stops.map { it.first to it.second.copy(alpha = alpha) }.toTypedArray())

/**
 * Pulls a block up by [by], into the bottom of the block above it, and gives the
 * space back — SwiftUI's `.padding(.top, -n)`, the card that overlaps a masthead.
 */
fun Modifier.pullUp(by: Dp): Modifier = layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    val dy = by.roundToPx()
    layout(p.width, (p.height - dy).coerceAtLeast(0)) { p.place(0, -dy) }
}

// MARK: - Codex (grouped list)

/** Collects a [Codex]'s rows. Plain Kotlin control flow works inside. */
class CodexScope {
    internal val rows = mutableListOf<@Composable () -> Unit>()
    fun row(content: @Composable () -> Unit) { rows += content }
}

/**
 * Rows bound together as one page: a single card with hairlines between rows, the
 * iOS inset-grouped list in the Lyceum's materials. Rows inside shouldn't draw
 * their own card.
 */
@Composable
fun Codex(
    modifier: Modifier = Modifier,
    dividerInset: Dp = 16.dp,
    content: CodexScope.() -> Unit,
) {
    val scope = CodexScope().apply(content)
    Column(modifier.fillMaxWidth().lyceumSurface()) {
        scope.rows.forEachIndexed { i, row ->
            if (i > 0) Box(Modifier.padding(start = dividerInset).fillMaxWidth().height(0.5.dp).background(Theme.line))
            row()
        }
    }
}

/** A codex row from a list. */
@Composable
fun <T> CodexList(
    items: List<T>,
    modifier: Modifier = Modifier,
    dividerInset: Dp = 16.dp,
    row: @Composable (T) -> Unit,
) {
    Codex(modifier, dividerInset) { items.forEach { item -> row { row(item) } } }
}

/** The card fill, hairline, and light-mode lift without padding (Codex, panels). */
@Composable
fun Modifier.lyceumSurface(radius: Dp = 14.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .then(if (!ThemeState.dark) Modifier.iosShadow(CARD_LIFT, blur = 10.dp, y = 3.dp, radius = radius) else Modifier)
        .clip(shape)
        .background(Theme.card)
        .border(0.75.dp, Theme.line, shape)
}

/** A row's standard insets inside a Codex — iOS `.codexRow()`. */
fun Modifier.codexRow(): Modifier = fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)

/**
 * Press feedback for a row inside a Codex: the row lights, nothing moves —
 * iOS `.buttonStyle(.lyceumRow)`.
 */
@Composable
fun Modifier.lyceumRow(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val wash by animateFloatAsState(if (pressed) 0.07f else 0f, tween(if (pressed) 0 else 250), label = "row")
    return this
        .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
        .drawBehind { if (wash > 0f) drawRect(Theme.ink.copy(alpha = wash)) }
}

/**
 * Press feedback for a tappable card: a faint wash and a small press-in, like a
 * physical card — iOS `.buttonStyle(.lyceumPress)`.
 */
@Composable
fun Modifier.lyceumPress(radius: Dp = 14.dp, enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val t by animateFloatAsState(if (pressed) 1f else 0f, tween(if (pressed) 0 else 220), label = "press")
    return this
        .scale(1f - 0.03f * t)
        .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
        .drawWithContent {
            drawContent()
            if (t > 0f) drawRoundRect(Theme.ink.copy(alpha = 0.06f * t), cornerRadius = CornerRadius(radius.toPx()))
        }
}

// MARK: - Gold leaf

/**
 * A progress bar in gold leaf that fills in when it appears, then catches the
 * light once: a sheen runs along the leaf.
 */
@Composable
fun GiltBar(fraction: Double, modifier: Modifier = Modifier, height: Dp = 7.dp, onLeather: Boolean = false) {
    val target = fraction.coerceIn(0.0, 1.0).toFloat()
    val shown = remember { Animatable(0f) }
    val sheen = remember { Animatable(-0.1f) }
    LaunchedEffect(target) {
        if (shown.value == 0f) kotlinx.coroutines.delay(150)
        shown.animateTo(target, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow))
    }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(900)
        sheen.animateTo(1.1f, tween(1100, easing = FastOutSlowInEasing))
    }
    val track = if (onLeather) Color.Black.copy(alpha = 0.28f) else Theme.tint
    val trackLine = if (onLeather) Color.White.copy(alpha = 0.08f) else Theme.line.copy(alpha = 0.7f)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = "Progress ${(target * 100).toInt()} percent" },
    ) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = r)
        drawRoundRect(trackLine, cornerRadius = r, style = Stroke(0.5.dp.toPx()))
        val s = shown.value
        if (s > 0f) {
            val w = maxOf(size.height, size.width * s)
            drawRoundRect(Color(0x59B8860B), topLeft = Offset(0f, 0.5.dp.toPx()), size = Size(w, size.height), cornerRadius = r)
            // The leaf's gradient runs along the filled part, as iOS fills the capsule it
            // sizes to the fraction (not the whole track, which left a short bar all dark gold).
            drawRoundRect(Brush.horizontalGradient(*Gilt.stops, startX = 0f, endX = w), size = Size(w, size.height), cornerRadius = r)
            // The leaf's catch-light.
            val hl = maxOf(1f, size.height * 0.28f)
            drawRoundRect(
                Color.White.copy(alpha = 0.45f),
                topLeft = Offset(size.height / 2, size.height * 0.14f),
                size = Size(maxOf(0f, w - size.height), hl),
                cornerRadius = CornerRadius(hl / 2),
            )
            // The sheen: added light (iOS .plusLighter), inside the leaf's capsule.
            val x = sheen.value * w
            val sw = 36.dp.toPx()
            val leaf = androidx.compose.ui.graphics.Path().apply {
                addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, size.height, r))
            }
            clipPath(leaf) {
                drawRect(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.75f), Color.Transparent),
                        startX = x - sw / 2, endX = x + sw / 2,
                    ),
                    topLeft = Offset(x - sw / 2, 0f), size = Size(sw, size.height),
                    blendMode = androidx.compose.ui.graphics.BlendMode.Plus,
                )
            }
        }
    }
}

/** A grade as a gold-leaf ring with the figure inside in its grade tier. */
@Composable
fun GradeRing(pct: Double?, modifier: Modifier = Modifier, size: Dp = 64.dp, lineWidth: Dp = 6.dp, onLeather: Boolean = false) {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(pct) {
        kotlinx.coroutines.delay(150)
        shown.animateTo(((pct ?: 0.0) / 100).coerceIn(0.0, 1.0).toFloat(), spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessVeryLow))
    }
    Box(
        modifier.size(size).semantics { contentDescription = pct?.let { "Grade ${it.toInt()} percent" } ?: "No grade yet" },
        contentAlignment = Alignment.Center,
    ) {
        val track = if (onLeather) Color.White.copy(alpha = 0.14f) else Theme.tint
        Canvas(Modifier.fillMaxSize()) {
            val stroke = lineWidth.toPx()
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(track, 0f, 360f, false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke))
            if (pct != null) {
                drawArc(
                    Gilt.diagonal, -90f, 360f * shown.value, false,
                    topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
        Text(
            pct?.let { "${Math.round(it)}%" } ?: "—",
            style = ui(size.value * 0.25f, FontWeight.Bold).copy(
                color = if (onLeather) Leather.onLeather else Theme.grade(pct),
                fontFeatureSettings = "tnum",
            ),
            maxLines = 1,
        )
    }
}

/**
 * The fill behind a primary action: tooled crimson leather by day, gold leaf by
 * night, with a bevel — iOS `AccentFill`.
 */
fun Modifier.accentFill(radius: Dp = 12.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    val dark = ThemeState.dark
    return this
        .iosShadow(Color(if (dark) 0x47B8860B else 0x475C1212), blur = 6.dp, y = 3.dp, radius = radius)
        .clip(shape)
        .background(if (dark) Gilt.diagonal else Brush.verticalGradient(listOf(Color(0xFF9A2828), Color(0xFF6A1515))))
        .border(
            1.dp,
            Brush.verticalGradient(listOf(Color.White.copy(alpha = if (dark) 0.5f else 0.28f), Color.Transparent, Color.Black.copy(alpha = 0.18f))),
            shape,
        )
}

/** A small gilt diamond, the app's fleuron. */
@Composable
fun GiltDiamond(size: Dp = 6.dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size * 1.42f), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size).rotate(45f).background(Gilt.diagonal))
    }
}

// MARK: - Cover hero

/**
 * A course's cover art across the top of the screen (under the status bar),
 * dissolving into a band of leather that carries the title.
 */
@Composable
fun CoverHero(
    imageUrl: String?,
    modifier: Modifier = Modifier,
    overlap: Dp = 36.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 10f).leather(hairline = false)) {
            if (!imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = imageUrl, contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.45f),
                        0.3f to Color.Transparent,
                        0.55f to Color.Transparent,
                        1f to Leather.top,
                    ),
                ),
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .leather()
                .padding(horizontal = 20.dp)
                .padding(top = 2.dp, bottom = 22.dp + overlap),
        ) {
            Column(Modifier.clipsUnderBar()) { content() }
        }
    }
}

/**
 * The loading state of a masthead screen: the leather band already in place, so
 * the bar and its buttons don't flash from page to leather when the content lands.
 */
@Composable
fun LoadingLeather() {
    Column(Modifier.fillMaxSize().background(Theme.page)) {
        Box(Modifier.fillMaxWidth().height(LocalChromeInset.current + 28.dp).leather())
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Theme.link)
        }
    }
}

/**
 * A category's or drill's mark: a gold glyph (or numeral) struck on a small leather
 * medallion with an inset gilt ring — iOS `Medallion`.
 */
@Composable
fun Medallion(icon: ImageVector? = null, size: Dp = 44.dp, modifier: Modifier = Modifier, numeral: Int? = null) {
    Box(
        modifier
            .size(size)
            .iosShadow(Color(0x403A0B0B), blur = 2.dp, y = 1.dp, circle = true)
            .clip(CircleShape)
            .background(Leather.brush)
            .drawWithContent {
                drawContent()
                val inset = 2.5.dp.toPx() + 0.375.dp.toPx()
                drawCircle(giltBrush(0.55f), radius = this.size.minDimension / 2 - inset, style = Stroke(0.75.dp.toPx()))
            },
        contentAlignment = Alignment.Center,
    ) {
        when {
            numeral != null -> Text(
                "$numeral",
                style = serif(size.value * 0.44f, FontWeight.Bold).copy(brush = Gilt.diagonal, fontFeatureSettings = "tnum"),
            )
            icon != null -> Icon(
                icon, contentDescription = null,
                modifier = Modifier
                    // 24 viewport units fill the glyph box; a DrillGlyphs drawing with a wider viewport
                    // overhangs it, as the same SF Symbol does on iOS.
                    // An SfGlyphs drawing carries SF's own box: iOS sets it at 0.4 x the medallion.
                    .then(
                        if (icon.name.startsWith("sf_")) Modifier.size(SfGlyphs.sized(icon, size.value * 0.4f))
                        else Modifier.size(size * 0.46f * (icon.viewportWidth / 24f), size * 0.46f * (icon.viewportHeight / 24f))
                    )
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(Gilt.diagonal, blendMode = BlendMode.SrcIn)
                    },
                tint = Color.White,
            )
        }
    }
}

/** An icon painted in gold leaf. */
@Composable
fun GiltIcon(icon: ImageVector, size: Dp, modifier: Modifier = Modifier, contentDescription: String? = null) {
    Icon(
        icon, contentDescription = contentDescription, tint = Color.White,
        modifier = modifier
            .size(size)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(Gilt.diagonal, blendMode = BlendMode.SrcIn)
            },
    )
}
