package com.timpsonlyceum.lyceum.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Brush
import com.timpsonlyceum.lyceum.ui.theme.iosShadow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.timpsonlyceum.lyceum.model.CommentItem
import com.timpsonlyceum.lyceum.ui.components.SecondaryButton
import com.timpsonlyceum.lyceum.ui.components.SignInPrompt
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.lyceumCard
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

/**
 * Lecture discussion — iOS `CommentsView.swift` and the dialogs in `LectureView`.
 * Off in release on both platforms (Guideline 1.2: a content filter and agreed
 * terms first); a debug build turns it on with [com.timpsonlyceum.lyceum.net.DebugOverrides].
 */

/** "2h ago" from the API's ISO-8601 createdAt — iOS `RelativeDateTimeFormatter`, abbreviated, en_US. */
fun relativeTime(iso: String): String {
    val then = runCatching { Instant.parse(iso) }.getOrNull() ?: return ""
    val s = Duration.between(then, Instant.now()).seconds
    val past = s >= 0
    val a = kotlin.math.abs(s)
    val (n, unit) = when {
        a < 60 -> a to "s"
        a < 3600 -> a / 60 to "m"
        a < 86_400 -> a / 3600 to "h"
        a < 7 * 86_400 -> a / 86_400 to "d"
        a < 30 * 86_400 -> a / (7 * 86_400) to "w"
        a < 365 * 86_400 -> a / (30 * 86_400) to "mo"
        else -> a / (365 * 86_400) to "y"
    }
    return if (past) "$n$unit ago" else "in $n$unit"
}

/** Total non-deleted comments across both levels — the "Discussion (N)" label. */
fun liveCommentCount(comments: List<CommentItem>): Int =
    comments.sumOf { c -> (if (c.deleted) 0 else 1) + c.replies.count { !it.deleted } }

/** The Discussion segment body: a compose affordance (or sign-in nudge) and the thread. */
@Composable
internal fun DiscussionSection(
    comments: List<CommentItem>,
    signedIn: Boolean,
    currentUserId: String?,
    onSignIn: () -> Unit,
    onAdd: () -> Unit,
    onReply: (CommentItem) -> Unit,
    /** Each fires once the student has confirmed it (the confirmations sit on the buttons, as on iOS). */
    onDelete: (CommentItem) -> Unit,
    onReport: (CommentItem, String) -> Unit,
    onBlock: (CommentItem) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (signedIn) {
            SecondaryButton("Add a comment", onClick = onAdd)
        } else {
            SignInPrompt("Sign in to join the discussion.", actionTitle = "Sign in", onSignIn = onSignIn)
        }
        if (comments.isEmpty()) {
            Text(
                "No comments yet. Be the first!",
                style = serif(16).copy(color = Theme.inkSoft, textAlign = TextAlign.Center),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
        } else {
            comments.forEach { c ->
                CommentThread(c, signedIn, currentUserId, onReply, onDelete, onReport, onBlock)
            }
        }
    }
}

/** A top-level comment with its (single-level) replies indented beneath it. */
@Composable
private fun CommentThread(
    comment: CommentItem,
    signedIn: Boolean,
    currentUserId: String?,
    onReply: (CommentItem) -> Unit,
    onDelete: (CommentItem) -> Unit,
    onReport: (CommentItem, String) -> Unit,
    onBlock: (CommentItem) -> Unit,
) {
    Column(Modifier.fillMaxWidth().lyceumCard(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CommentBody(comment, signedIn, currentUserId, canReply = signedIn,
            onReply = { onReply(comment) }, onDelete = { onDelete(comment) },
            onReport = { onReport(comment, it) }, onBlock = { onBlock(comment) })
        if (comment.replies.isNotEmpty()) {
            val line = Theme.line
            Column(
                Modifier
                    .fillMaxWidth()
                    .drawBehind { drawRect(line, Offset.Zero, androidx.compose.ui.geometry.Size(1.dp.toPx(), size.height)) }
                    .padding(start = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                comment.replies.forEach { r ->
                    CommentBody(r, signedIn, currentUserId, canReply = false,
                        onReply = {}, onDelete = { onDelete(r) },
                        onReport = { onReport(r, it) }, onBlock = { onBlock(r) })
                }
            }
        }
    }
}

@Composable
private fun CommentBody(
    comment: CommentItem,
    signedIn: Boolean,
    currentUserId: String?,
    canReply: Boolean,
    onReply: () -> Unit,
    onDelete: () -> Unit,
    onReport: (String) -> Unit,
    onBlock: () -> Unit,
) {
    // Confirmations, anchored to the button that asked (iOS's popover points at it).
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmReport by remember { mutableStateOf(false) }
    var confirmBlock by remember { mutableStateOf(false) }
    val isOwn = !comment.deleted && currentUserId != null && comment.user.id == currentUserId
    // Report + Block on other people's live comments once signed in (Guideline 1.2);
    // never on your own comment or a deleted placeholder.
    val canModerate = !comment.deleted && signedIn && currentUserId != null && comment.user.id != currentUserId
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (comment.deleted) "deleted" else comment.user.name,
                style = ui(14, FontWeight.SemiBold).copy(color = if (comment.deleted) Theme.inkSoft else Theme.ink),
            )
            Text(relativeTime(comment.createdAt), style = ui(13).copy(color = Theme.inkSoft))
        }
        Text(
            comment.body,
            style = serif(16).copy(
                color = if (comment.deleted) Theme.inkSoft else Theme.ink,
                fontStyle = if (comment.deleted) FontStyle.Italic else FontStyle.Normal,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        if (!comment.deleted && (canReply || isOwn || canModerate)) {
            Row(
                Modifier.padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                if (canReply) TextAction("Reply", Theme.link, onReply)
                if (isOwn) Box {
                    TextAction("Delete", systemRed) { confirmDelete = true }
                    if (confirmDelete) ActionSheet(
                        // "Delete this comment?" stays unseen, as iOS hides the title (automatic visibility).
                        title = null,
                        actions = listOf(SheetAction("Delete", destructive = true) { confirmDelete = false; onDelete() }),
                        onCancel = { confirmDelete = false },
                    )
                }
                if (canModerate) {
                    var open by remember { mutableStateOf(false) }
                    // A 20 dp tall target around iOS's 13 pt ellipsis; hidden while its menu is
                    // open, as iOS's menu grows out of the button and takes its place.
                    Box(
                        Modifier.height(20.dp).clip(RoundedCornerShape(4.dp)).clickable { open = true }.alpha(if (open) 0f else 1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            com.timpsonlyceum.lyceum.ui.components.ChromeGlyphs.ellipsis, contentDescription = "More actions", tint = Theme.inkSoft,
                            modifier = Modifier.size(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.sized(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.ellipsis, 13f)),
                        )
                        if (open) GlassMenu(
                            items = listOf(
                                MenuRow("Report comment", com.timpsonlyceum.lyceum.ui.components.ChromeGlyphs.flag) { open = false; confirmReport = true },
                                MenuRow("Block ${comment.user.name}", com.timpsonlyceum.lyceum.ui.components.ChromeGlyphs.handRaised) { open = false; confirmBlock = true },
                            ),
                            onDismiss = { open = false },
                        )
                        if (confirmReport) ActionSheet(
                            title = "Report this comment",
                            actions = com.timpsonlyceum.lyceum.model.ReportReason.all.map { reason ->
                                SheetAction(reason.label, destructive = true) { confirmReport = false; onReport(reason.value) }
                            },
                            onCancel = { confirmReport = false },
                        )
                        if (confirmBlock) ActionSheet(
                            title = "Block ${comment.user.name}?",
                            message = "You won't see this person's comments anymore.",
                            actions = listOf(SheetAction("Block", destructive = true) { confirmBlock = false; onBlock() }),
                            onCancel = { confirmBlock = false },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TextAction(title: String, color: Color, onClick: () -> Unit) {
    Text(
        title,
        style = ui(14, FontWeight.SemiBold).copy(color = color),
        modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onClick),
    )
}

/**
 * The compose sheet for a new comment or a reply — iOS `CommentComposeSheet`:
 * Cancel and Post either side of the title, a serif editor, an inline error.
 * The draft is saveable, so an appearance change keeps it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CommentComposeSheet(
    replyingTo: CommentItem?,
    onDismiss: () -> Unit,
    onSubmit: suspend (String) -> Boolean,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val trimmed = text.trim()
    val focus = remember { FocusRequester() }
    val close: () -> Unit = { scope.launch { state.hide() }.invokeOnCompletion { if (!state.isVisible) onDismiss() } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = Theme.page,
        scrimColor = com.timpsonlyceum.lyceum.ui.theme.sheetScrim,
        dragHandle = null,
        // iOS 26's large sheet: 38 pt corners, its top 62 pt down the screen, and it stays there
        // when the keyboard comes up (the keyboard covers its lower part; the editor shrinks).
        shape = RoundedCornerShape(topStart = 38.dp, topEnd = 38.dp),
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        Column(Modifier.fillMaxWidth().largeSheet()) {
            // iOS's sheet bar: the page itself, Cancel and Post in capsules either side.
            // iOS's bar sits 6.5 pt lower in the sheet and its capsules 15 pt in from the edges.
            Box(Modifier.fillMaxWidth().padding(top = 6.5.dp).height(64.dp).padding(horizontal = 15.dp)) {
                BarCapsule("Cancel", enabled = true, Modifier.align(Alignment.CenterStart), onClick = close)
                Text(
                    if (replyingTo == null) "New comment" else "Reply",
                    style = serif(17).copy(color = Theme.ink),
                    modifier = Modifier.align(Alignment.Center),
                )
                BarCapsule("Post", enabled = trimmed.isNotEmpty() && !submitting, Modifier.align(Alignment.CenterEnd), confirm = true) {
                    submitting = true
                    errorText = null
                    scope.launch {
                        val ok = onSubmit(trimmed)
                        submitting = false
                        if (ok) close() else errorText = "Couldn't post your comment. Try again."
                    }
                }
            }
            Column(Modifier.weight(1f).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                replyingTo?.let {
                    Text("Replying to ${it.user.name}", style = serif(15).copy(color = Theme.inkSoft))
                }
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    textStyle = serif(17).copy(color = Theme.ink),
                    cursorBrush = SolidColor(Theme.link),
                    // iOS's TextEditor starts each sentence with a capital; so does this.
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .heightIn(min = 150.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Theme.parchmentDeep)
                        .padding(13.dp)
                        .focusRequester(focus)
                        .semantics { contentDescription = "Comment" },
                )
                errorText?.let { Text(it, style = ui(14).copy(color = Theme.danger)) }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

@Composable
private fun BarCapsule(title: String, enabled: Boolean, modifier: Modifier, confirm: Boolean = false, onClick: () -> Unit) {
    val dark = com.timpsonlyceum.lyceum.ui.theme.ThemeState.dark
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier
            .height(44.dp)
            // iOS 26's glass bar buttons: a soft shadow under the capsule, a pale pill in light,
            // a grey-brown one in dark, brighter at its centre than at its rim.
            .iosShadow(Color(if (dark) 0x40000000 else 0x1A2A0A0A), blur = 8.dp, y = 3.dp, radius = 22.dp, cutout = true)
            .clip(shape)
            .background(if (dark) Color(0xFF312323) else Color(0xFFF7F3EE))
            .background(
                Brush.radialGradient(
                    listOf(Color.White.copy(alpha = if (dark) 0.03f else 0.45f), Color.Transparent),
                ),
            )
            .border(0.6.dp, glassEdge, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        // The confirming action (Post) is semibold, as iOS sets .confirmationAction; turned off,
        // either reads in iOS's neutral grey rather than a faded link colour.
        Text(
            title,
            style = ui(17, if (confirm) FontWeight.SemiBold else FontWeight.Normal).copy(
                color = if (enabled) Theme.link else Color(if (dark) 0xFF665858 else 0xFFA9A5A0),
            ),
        )
    }
}

/** One choice of an [ActionSheet]. */
internal class SheetAction(val title: String, val destructive: Boolean = false, val onClick: () -> Unit)

/**
 * iOS `.confirmationDialog`, which iOS 26+ draws on iPhone as a small floating
 * card of pill buttons (a popover) pointing at the button that asked, rather than
 * the old bottom sheet: an optional title (and message) over the choices; a tap
 * outside, or Back, cancels — there is no Cancel row, as on iOS. Call it from
 * inside the asking button's Box: it is placed against that anchor.
 */
@Composable
internal fun ActionSheet(
    title: String?,
    message: String? = null,
    actions: List<SheetAction>,
    onCancel: () -> Unit,
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    // Where the arrow's tip sits down the card, set by the position provider once it has placed the card.
    val arrowY = remember { mutableStateOf(0f) }
    val provider = remember(density) {
        with(density) { PopoverPosition(8.dp.roundToPx(), 8.dp.roundToPx(), 0, 0, arrowY) }
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        com.timpsonlyceum.lyceum.ui.components.SystemDim.count++
        onDispose { com.timpsonlyceum.lyceum.ui.components.SystemDim.count-- }
    }
    androidx.compose.ui.window.Popup(
        popupPositionProvider = provider,
        onDismissRequest = onCancel,
        properties = androidx.compose.ui.window.PopupProperties(focusable = true),
    ) {
        val shape = PopoverShape(with(density) { ARROW_W.toPx() }, with(density) { ARROW_BASE.toPx() }, with(density) { 34.dp.toPx() }, arrowY.value)
        Column(
            Modifier
                .padding(end = 8.dp, top = 8.dp, bottom = 8.dp)
                .width(240.dp + ARROW_W)
                .shadow(16.dp, shape, ambientColor = Color.Black.copy(alpha = 0.18f), spotColor = Color.Black.copy(alpha = 0.18f))
                .clip(shape)
                .background(glassSurface)
                .border(0.6.dp, glassEdge, shape)
                .padding(start = ARROW_W + 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (title != null) {
                Column(
                    Modifier.fillMaxWidth().padding(
                        start = if (message != null) 15.dp else 0.dp, end = if (message != null) 15.dp else 0.dp,
                        top = 8.dp, bottom = if (message != null) 12.dp else 14.dp,
                    ),
                    horizontalAlignment = if (message != null) Alignment.Start else Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        title,
                        style = if (message != null) ui(17, FontWeight.SemiBold).copy(color = Theme.ink)
                        else ui(17).copy(color = Theme.ink, textAlign = TextAlign.Center),
                    )
                    // iOS sets a popover's message in the system's secondary label grey, paler than inkSoft.
                    message?.let {
                        val grey = Color(if (com.timpsonlyceum.lyceum.ui.theme.ThemeState.dark) 0x99DECAC8 else 0x993A3834)
                        Text(it, style = ui(15).copy(color = grey))
                    }
                }
            }
            actions.forEach { a ->
                PillButton(a.title, if (a.destructive) glassRed else Theme.link, FontWeight.Normal, 48.dp, glassPill, a.onClick)
            }
        }
    }
}

/** One row of a [GlassMenu]: a red title after its outline glyph. */
internal class MenuRow(val title: String, val glyph: androidx.compose.ui.graphics.vector.ImageVector, val onClick: () -> Unit)

/**
 * iOS 26 `Menu`: a wide frosted card that grows out of its button and covers it
 * (left edge on the button's left, bottom just below its centre); a tap outside
 * or Back closes it. Call it from inside the button's Box.
 */
@Composable
internal fun GlassMenu(items: List<MenuRow>, onDismiss: () -> Unit) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val provider = remember(density) { with(density) { MenuPosition(8.dp.roundToPx(), 2.dp.roundToPx()) } }
    androidx.compose.ui.window.Popup(
        popupPositionProvider = provider,
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.PopupProperties(focusable = true),
    ) {
        val shape = RoundedCornerShape(30.dp)
        Column(
            Modifier
                .padding(8.dp)
                .width(250.dp)
                .shadow(16.dp, shape, ambientColor = Color.Black.copy(alpha = 0.18f), spotColor = Color.Black.copy(alpha = 0.18f))
                .clip(shape)
                .background(glassSurface)
                .border(0.6.dp, glassEdge, shape)
                .padding(vertical = 10.dp),
        ) {
            items.forEach { row ->
                Row(
                    Modifier.fillMaxWidth().height(42.dp).clickable(onClick = row.onClick).padding(start = 30.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(row.glyph, contentDescription = null, tint = Theme.link, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(15.dp))
                    Text(row.title, style = ui(17).copy(color = glassRed), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun PillButton(title: String, color: Color, weight: FontWeight, height: androidx.compose.ui.unit.Dp, fill: Color = Theme.tint, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(fill)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(title, style = ui(17, weight).copy(color = color))
    }
}

/** iOS `.alert` (iOS 26+): a title and a message set at the start, one wide OK pill. */
@Composable
internal fun NoticeAlert(title: String, message: String, onDismiss: () -> Unit) {
    androidx.compose.runtime.DisposableEffect(Unit) {
        com.timpsonlyceum.lyceum.ui.components.SystemDim.count++
        onDispose { com.timpsonlyceum.lyceum.ui.components.SystemDim.count-- }
    }
    val dark = com.timpsonlyceum.lyceum.ui.theme.ThemeState.dark
    Dialog(onDismissRequest = onDismiss) {
        // iOS's alert, sampled from the simulator: a light wash over the page (a deeper one in
        // dark), a frosted grey card, a grey message and a grey OK pill.
        val view = androidx.compose.ui.platform.LocalView.current
        androidx.compose.runtime.SideEffect {
            (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window?.setDimAmount(if (dark) 0.47f else 0.2f)
        }
        Column(
            Modifier
                .width(320.dp)
                .clip(RoundedCornerShape(34.dp))
                .background(Color(if (dark) 0xFF392826 else 0xFFEAE8E5))
                .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // iOS sets an alert in SF Pro (17 pt title, 15 pt message); Inter runs wider, so a step
            // smaller here gives the same lines.
            Text(title, style = ui(17, FontWeight.SemiBold).copy(color = Theme.ink), modifier = Modifier.padding(horizontal = 14.dp))
            Text(message, style = ui(14).copy(color = Color(if (dark) 0xFF907C79 else 0xFF7E7A76)), modifier = Modifier.padding(horizontal = 14.dp))
            Spacer(Modifier.height(14.dp))
            PillButton("OK", Theme.link, FontWeight.Medium, 48.dp, Color(if (dark) 0xFF4F4443 else 0xFFCAC8C5), onClick = onDismiss)
        }
    }
}

/** iOS system red (role: .destructive), which Delete, Report and Block use there, not the app danger ink. */
private val systemRed: Color
    get() = if (com.timpsonlyceum.lyceum.ui.theme.ThemeState.dark) Color(0xFFFF4245) else Color(0xFFFF383C)

/** A floating menu or dialog: the card in light, lifted off the dark page in dark (iOS frosted glass). */
private val floatSurface: Color
    get() = if (com.timpsonlyceum.lyceum.ui.theme.ThemeState.dark) Color(0xFF3A2424) else Theme.card

/** iOS's red on the frosted glass of a menu or popover: system red, lifted in dark as the glass's vibrancy does. */
private val glassRed: Color
    get() = if (com.timpsonlyceum.lyceum.ui.theme.ThemeState.dark) Color(0xFFFF6467) else Color(0xFFFF383C)

/** The frosted glass of an iOS 26 menu or popover, its hairline edge, and the grey pills on it. */
private val glassSurface: Color
    get() = if (com.timpsonlyceum.lyceum.ui.theme.ThemeState.dark) Color(0xFF3E2827) else Color(0xFFFFFBF7)
private val glassEdge: Color
    get() = if (com.timpsonlyceum.lyceum.ui.theme.ThemeState.dark) Color(0xFF6E5450) else Color(0xFFC9C3BE)
private val glassPill: Color
    get() = if (com.timpsonlyceum.lyceum.ui.theme.ThemeState.dark) Color(0xFF5C4846) else Color(0xFFDED8D4)

private val ARROW_W = 13.dp
private val ARROW_BASE = 26.dp

/** A popover card with its arrow on the left edge, the tip [arrowY] px down from the top. */
private class PopoverShape(private val arrowW: Float, private val base: Float, private val radius: Float, private val arrowY: Float) :
    androidx.compose.ui.graphics.Shape {
    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: androidx.compose.ui.unit.Density,
    ): androidx.compose.ui.graphics.Outline {
        val card = androidx.compose.ui.graphics.Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    arrowW, 0f, size.width, size.height,
                    androidx.compose.ui.geometry.CornerRadius(radius, radius),
                ),
            )
        }
        val y = arrowY.coerceIn(radius + base / 2, maxOf(radius + base / 2, size.height - radius - base / 2))
        val arrow = androidx.compose.ui.graphics.Path().apply {
            moveTo(arrowW + 1f, y - base / 2)
            cubicTo(arrowW * 0.55f, y - base * 0.22f, arrowW * 0.15f, y - base * 0.08f, 0f, y)
            cubicTo(arrowW * 0.15f, y + base * 0.08f, arrowW * 0.55f, y + base * 0.22f, arrowW + 1f, y + base / 2)
            close()
        }
        return androidx.compose.ui.graphics.Outline.Generic(
            androidx.compose.ui.graphics.Path.combine(androidx.compose.ui.graphics.PathOperation.Union, card, arrow),
        )
    }
}

/**
 * Where iOS 26 puts these popovers on a phone: beside the anchor, the arrow's tip
 * just right of it at its centre, the card moved up or down to stay inside the
 * window (which on Android already stops at the system bars, where iOS's safe area
 * does); [arrowY] gets where the tip lands on the card ([pad] is the card's shadow room).
 */
private class PopoverPosition(
    private val pad: Int, private val top: Int, private val bottom: Int, private val gap: Int,
    private val arrowY: MutableState<Float>,
) : androidx.compose.ui.window.PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: androidx.compose.ui.unit.IntRect,
        windowSize: androidx.compose.ui.unit.IntSize,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        popupContentSize: androidx.compose.ui.unit.IntSize,
    ): androidx.compose.ui.unit.IntOffset {
        val maxX = maxOf(0, windowSize.width - popupContentSize.width)
        val maxY = maxOf(top - pad, windowSize.height - popupContentSize.height - bottom + pad)
        val x = (anchorBounds.right + gap).coerceIn(0, maxX)
        val y = (anchorBounds.center.y - popupContentSize.height / 2).coerceIn(top - pad, maxY)
        arrowY.value = (anchorBounds.center.y - y - pad).toFloat()
        return androidx.compose.ui.unit.IntOffset(x, y)
    }
}

/** iOS 26's menu over its button: left edges together, the card's bottom [drop] px below the button's centre. */
private class MenuPosition(private val pad: Int, private val drop: Int) : androidx.compose.ui.window.PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: androidx.compose.ui.unit.IntRect,
        windowSize: androidx.compose.ui.unit.IntSize,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        popupContentSize: androidx.compose.ui.unit.IntSize,
    ): androidx.compose.ui.unit.IntOffset {
        val x = (anchorBounds.left - pad).coerceIn(0, maxOf(0, windowSize.width - popupContentSize.width))
        val y = (anchorBounds.center.y + drop + pad - popupContentSize.height).coerceIn(0, maxOf(0, windowSize.height - popupContentSize.height))
        return androidx.compose.ui.unit.IntOffset(x, y)
    }
}

