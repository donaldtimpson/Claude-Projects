package com.timpsonlyceum.lyceum.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.lyceum.ui.components.ChromeDisc
import com.timpsonlyceum.lyceum.ui.components.ChromeGlyphs
import com.timpsonlyceum.lyceum.ui.components.Gilt
import com.timpsonlyceum.lyceum.ui.components.Leather
import com.timpsonlyceum.lyceum.ui.components.Medallion
import com.timpsonlyceum.lyceum.ui.components.accentFill
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.timpsonlyceum.lyceum.ui.components.codexRow
import com.timpsonlyceum.lyceum.ui.components.leather
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// Small pieces the account screens share (Review, Progress, Settings, a class, an
// assignment). Kept in the account area rather than in components/ — named with an
// `Account`/`acct` prefix so they never collide with another area's helpers.

/** A percentage for a grade; null reads "—" (pending, not failed) — iOS `ProfileView.pct`. */
internal fun acctPct(v: Double?): String = v?.let { "${Math.round(it)}%" } ?: "—"

/** ISO-8601 → short local "Sep 20, 5:00 PM" — iOS `dueDisplay`. */
internal fun dueDisplay(iso: String): String? = runCatching {
    val date = OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault())
    DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.US).format(date)
}.getOrNull()

/** True when an ISO date is in the past. */
internal fun isPast(iso: String): Boolean =
    runCatching { OffsetDateTime.parse(iso).toInstant().isBefore(java.time.Instant.now()) }.getOrDefault(false)

/**
 * A row that opens something, marked with the leather medallion — iOS `LinkRow`.
 * [external] swaps the chevron for an outward arrow.
 */
@Composable
internal fun AccountLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    external: Boolean = false,
) {
    Row(Modifier.codexRow(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Medallion(icon, size = 34.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = serif(17, FontWeight.SemiBold))
            if (subtitle != null) Text(subtitle, style = ui(13).copy(color = Theme.inkSoft))
        }
        Icon(
            if (external) com.timpsonlyceum.lyceum.ui.components.SfGlyphs.arrowUpRight else com.timpsonlyceum.lyceum.ui.components.SfGlyphs.chevronRight,
            contentDescription = null,
            tint = Theme.inkSoft.copy(alpha = 0.6f),
            // iOS: arrow.up.right / chevron.right at 13 pt semibold.
            modifier = Modifier.size(if (external) 15.dp else 20.dp).wrapContentSize().size(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.sized(if (external) com.timpsonlyceum.lyceum.ui.components.SfGlyphs.arrowUpRight else com.timpsonlyceum.lyceum.ui.components.SfGlyphs.chevronRight, 13f)),
        )
    }
}

/** A row's trailing chevron, as the iOS rows draw it. */
@Composable
internal fun AcctChevron(size: Dp = 18.dp) {
    Icon(
        com.timpsonlyceum.lyceum.ui.components.SfGlyphs.chevronRight, contentDescription = null,
        tint = Theme.inkSoft.copy(alpha = 0.6f), modifier = Modifier.size(size).wrapContentSize().size(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.sized(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.chevronRight, 13f)),
    )
}

/**
 * The two-up action label of the Today card — iOS `ButtonLabel`: accent fill for
 * the primary, a quiet bordered fill for the other.
 */
@Composable
internal fun AcctButtonLabel(title: String, primary: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .then(
                if (primary) Modifier.accentFill()
                else Modifier.clip(shape).background(Theme.button).border(1.dp, Theme.strongLine.copy(alpha = 0.7f), shape),
            )
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(title, style = ui(16, FontWeight.SemiBold).copy(color = if (primary) Theme.onAccent else Theme.ink), maxLines = 1)
    }
}

/** A category's score as a gold-leaf bar — iOS `ScoreBar`. */
@Composable
internal fun ScoreBar(pct: Double?, modifier: Modifier = Modifier) {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(pct) {
        kotlinx.coroutines.delay(150)
        shown.animateTo(((pct ?: 0.0) / 100).coerceIn(0.0, 1.0).toFloat(), spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessLow))
    }
    Canvas(modifier.fillMaxWidth().height(6.dp)) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(Theme.tint, cornerRadius = r)
        if (pct != null && shown.value > 0f) {
            drawRoundRect(Gilt.bar, size = Size(maxOf(6.dp.toPx(), size.width * shown.value), size.height), cornerRadius = r)
        }
    }
}

/**
 * A laurel branch in gold leaf — the SF Symbols `laurel.leading` / `laurel.trailing`
 * that frame a score, drawn to match (SfGlyphs).
 */
@Composable
internal fun Laurel(trailing: Boolean, modifier: Modifier = Modifier, height: Dp = 64.dp) {
    val glyph = if (trailing) com.timpsonlyceum.lyceum.ui.components.SfGlyphs.laurelTrailing
    else com.timpsonlyceum.lyceum.ui.components.SfGlyphs.laurelLeading
    // [height] is the symbol's frame (1.24 × its point size); the width follows SF's proportions.
    com.timpsonlyceum.lyceum.ui.components.GiltGlyph(
        glyph,
        androidx.compose.ui.unit.DpSize(height * (glyph.viewportWidth / glyph.viewportHeight), height),
        modifier,
    )
}

/**
 * A sheet in the app's chrome — iOS's `.sheet { NavigationStack { … .leatherBar(title,
 * leading: ✕) } }`: a full-height bottom sheet topped with a slim leather bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LyceumSheet(
    title: String,
    onDismiss: () -> Unit,
    closeLabel: String = "Cancel",
    content: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        scope.launch { state.hide() }.invokeOnCompletion { if (!state.isVisible) onDismiss() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = Theme.page,
        scrimColor = com.timpsonlyceum.lyceum.ui.theme.sheetScrim,
        dragHandle = null,
        // iOS 26's large sheet: 38 pt corners, its top 62 pt down the screen, and it stays there
        // when the keyboard comes up (the keyboard covers its lower part).
        shape = RoundedCornerShape(topStart = 38.dp, topEnd = 38.dp),
        contentWindowInsets = { androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0) },
    ) {
        Column(Modifier.fillMaxWidth().largeSheet()) {
            Row(
                // iOS's sheet bar: 69.5 pt of leather, its controls centred 7.5 pt below the middle.
                Modifier.fillMaxWidth().leather().height(69.5.dp).padding(top = 7.5.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(38.dp)) { ChromeDisc(ChromeGlyphs.xmark, closeLabel, close) }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        title,
                        style = serif(17, FontWeight.SemiBold).copy(color = Leather.onLeather),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(38.dp))
            }
            content(close)
        }
    }
}

/** A plain text field in the sheets' style (card fill, hairline, 8dp corners). */
@Composable
internal fun AcctTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
    keyboardActions: androidx.compose.foundation.text.KeyboardActions = androidx.compose.foundation.text.KeyboardActions.Default,
    fill: Color = Theme.card,
    radius: Dp = 8.dp,
    borderWidth: Dp = 0.75.dp,   // iOS strokes 1.5 then clips: 0.75 shows
    textStyle: androidx.compose.ui.text.TextStyle = ui(17),
    visual: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None,
    contentDescription: String = placeholder,
    // iOS's plain `.padding()` TextField (handle, DELETE): 16 all round around a 22 pt
    // system-font line, 54 tall.
    roomy: Boolean = false,
) {
    val shape = RoundedCornerShape(radius)
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = if (roomy) 54.dp else 0.dp)
            .clip(shape)
            .background(fill)
            .border(borderWidth, Theme.line, shape)
            .padding(horizontal = if (roomy) 16.dp else 14.dp, vertical = 14.dp),
        contentAlignment = androidx.compose.ui.Alignment.CenterStart,
    ) {
        if (value.isEmpty()) Text(placeholder, style = textStyle.copy(color = Theme.placeholder), maxLines = 1)
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = textStyle.copy(color = Theme.ink),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(Theme.link),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visual,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { this.contentDescription = contentDescription },
        )
    }
}

/**
 * What the account screens last loaded for the signed-in student, kept for the
 * process: the Progress tab and a class hub reopen on their last data at once
 * (iOS keeps them alive in its navigation stack) and refresh quietly, and
 * Achievements opens on the badges Progress loaded. Per-user: cleared on sign-out
 * and account deletion, and whenever a different student is seen ([forUser]).
 */
internal object AccountCache {
    private var userId: String? = null
    var badges by mutableStateOf<List<com.timpsonlyceum.lyceum.model.Badge>>(emptyList())
    var me: com.timpsonlyceum.lyceum.model.MeResponse? = null
    var progress: com.timpsonlyceum.lyceum.model.ProgressResponse? = null
    val classHubs = mutableMapOf<String, com.timpsonlyceum.lyceum.model.ClassHub>()

    /** Drops another student's cached data before [id]'s screens read it. */
    fun forUser(id: String?): AccountCache {
        if (id != userId) {
            clear()
            userId = id
        }
        return this
    }

    fun clear() {
        userId = null
        badges = emptyList()
        me = null
        progress = null
        classHubs.clear()
    }
}



/** iOS 26's large sheet height: the whole window (which the keyboard doesn't change) less 62 dp at the top. */
@Composable
internal fun largeSheetHeight(): androidx.compose.ui.unit.Dp {
    val context = androidx.compose.ui.platform.LocalContext.current
    val windowPx = androidx.compose.runtime.remember(context) {
        if (android.os.Build.VERSION.SDK_INT >= 30)
            context.getSystemService(android.view.WindowManager::class.java).currentWindowMetrics.bounds.height()
        else context.resources.displayMetrics.heightPixels
    }
    return with(androidx.compose.ui.platform.LocalDensity.current) { windowPx.toDp() } - 62.dp
}

/**
 * iOS 26's large sheet: its top 62 dp down the screen whatever the keyboard does. The sheet's
 * window shrinks above the keyboard, so the height is what's available less 62 dp (the whole
 * window's, from [largeSheetHeight], if the space is unbounded).
 */
@Composable
internal fun Modifier.largeSheet(): Modifier {
    SheetWindowEdgeToEdge()
    androidx.compose.runtime.DisposableEffect(Unit) {
        com.timpsonlyceum.lyceum.ui.components.SheetCover.open++
        onDispose { com.timpsonlyceum.lyceum.ui.components.SheetCover.open-- }
    }
    val fallback = largeSheetHeight()
    return this.layout { m, c ->
        val h = if (c.hasBoundedHeight) c.maxHeight - 62.dp.roundToPx() else fallback.roundToPx()
        val p = m.measure(c.copy(minHeight = h, maxHeight = h))
        layout(p.width, h) { p.place(0, 0) }
    }
}

/**
 * A bottom sheet's own window draws under the status bar, transparent, so the dimmed page
 * shows there as on iOS (otherwise Android paints a black strip above the scrim).
 */
@Composable
internal fun SheetWindowEdgeToEdge() {
    val view = androidx.compose.ui.platform.LocalView.current
    // Posted as well, so it also runs once the sheet's window is attached: on the first
    // composition the view may have no parent yet.
    androidx.compose.runtime.SideEffect {
        applySheetEdgeToEdge(view)
        view.post { applySheetEdgeToEdge(view) }
    }
}

private fun applySheetEdgeToEdge(view: android.view.View) {
    run {
        var v: android.view.ViewParent? = view.parent
        var window: android.view.Window? = null
        while (v != null && window == null) {
            window = (v as? androidx.compose.ui.window.DialogWindowProvider)?.window
            v = v.parent
        }
        window?.let {
            androidx.core.view.WindowCompat.setDecorFitsSystemWindows(it, false)
            @Suppress("DEPRECATION")
            it.statusBarColor = android.graphics.Color.TRANSPARENT
            @Suppress("DEPRECATION")
            it.navigationBarColor = android.graphics.Color.TRANSPARENT
            androidx.core.view.WindowCompat.getInsetsController(it, it.decorView).isAppearanceLightStatusBars = false
        }
    }
}
