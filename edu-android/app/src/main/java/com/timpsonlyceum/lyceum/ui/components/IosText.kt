package com.timpsonlyceum.lyceum.ui.components

import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit

/** [s] with its last two words joined by a no-break space (three words or more). */
fun noOrphan(s: String): String {
    val t = s.trimEnd()
    val i = t.lastIndexOf(' ')
    if (i <= 0 || '\n' in t || t.count { it == ' ' } < 2) return s
    return t.substring(0, i) + " " + t.substring(i + 1)
}

/**
 * True when a two-line layout of [text] leaves one short word alone on its second line.
 * iOS pushes a short last word's neighbour down ("columns", "direction", "question.")
 * but leaves a long one alone ("underscores." stays by itself), so only words of up
 * to nine letters count.
 */
internal fun lonelyLastWord(text: String, r: TextLayoutResult): Boolean {
    if (r.lineCount != 2 || r.hasVisualOverflow) return false
    val last = text.substring(r.getLineStart(1).coerceAtMost(text.length)).trim()
    // "Ax = b" held together by no-break spaces (keepMathTogether) is three words to iOS.
    // A year or number alone is left where it falls ("First-Order Predicate Logic / (2024)").
    return last.isNotEmpty() && last.none { it == ' ' || it == '\u00A0' } && last.any { it.isLetter() } &&
        last.count { it.isLetterOrDigit() } <= 9
}

/**
 * Where an ellipsized layout of [shown] stops, when the cut lands just after a space:
 * the offset to cut at, with the space dropped. iOS sets "…and Linear…" where Android
 * keeps the space ("…and Linear …"). Null when there's nothing to fix.
 */
internal fun spaceBeforeEllipsis(shown: CharSequence, r: TextLayoutResult): Int? {
    if (!r.hasVisualOverflow || r.lineCount == 0) return null
    val line = r.lineCount - 1
    if (!r.isLineEllipsized(line)) return null
    val end = r.getLineEnd(line, visibleEnd = true).coerceAtMost(shown.length)
    if (end <= 0 || !shown[end - 1].isWhitespace()) return null
    var cut = end
    while (cut > 0 && shown[cut - 1].isWhitespace()) cut--
    return cut.takeIf { it > 0 }
}

/**
 * The app's Text: Material's, wrapping like iOS. When a text runs to exactly two
 * lines, iOS doesn't leave one short word alone on the second; its standard line breaking
 * pushes the word before it down too ("…every one of / its columns", where Android
 * set "…every one of its / columns"). Three lines or more are left as they fall, on
 * iOS as here. So a two-line text with a lone last word is set again with its last
 * two words joined. Screens import this instead of androidx.compose.material3.Text.
 */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    var joined by remember(text) { mutableStateOf(false) }
    var cut by remember(text) { mutableStateOf<String?>(null) }
    val shown = cut ?: if (joined) noOrphan(text) else text
    androidx.compose.material3.Text(
        text = shown,
        modifier = modifier, color = color, fontSize = fontSize, fontStyle = fontStyle,
        fontWeight = fontWeight, fontFamily = fontFamily, letterSpacing = letterSpacing,
        textDecoration = textDecoration, textAlign = textAlign, lineHeight = lineHeight,
        overflow = overflow, softWrap = softWrap, maxLines = maxLines, minLines = minLines,
        onTextLayout = { r ->
            if (!joined && softWrap && maxLines >= 2 && lonelyLastWord(text, r)) {
                joined = true
            } else if (cut == null && overflow == TextOverflow.Ellipsis) {
                spaceBeforeEllipsis(shown, r)?.let { cut = shown.substring(0, it) + "…" }
            }
            onTextLayout?.invoke(r)
        },
        style = style,
    )
}

/** [s] with its last two words joined by a no-break space, styles kept (same length). */
fun noOrphan(s: AnnotatedString): AnnotatedString {
    val t = s.text.trimEnd()
    val i = t.lastIndexOf(' ')
    if (i <= 0 || '\n' in t || t.count { it == ' ' } < 2) return s
    val joined = s.text.substring(0, i) + " " + s.text.substring(i + 1)
    return AnnotatedString(joined, s.spanStyles, s.paragraphStyles)
}

/** Styled text: Material's, wrapping like iOS as the plain [Text] above does. */
@Composable
fun Text(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    inlineContent: Map<String, InlineTextContent> = mapOf(),
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current,
) {
    var joined by remember(text) { mutableStateOf(false) }
    var cut by remember(text) { mutableStateOf<AnnotatedString?>(null) }
    val shown = cut ?: if (joined) noOrphan(text) else text
    androidx.compose.material3.Text(
        text = shown,
        modifier = modifier, color = color, fontSize = fontSize, fontStyle = fontStyle,
        fontWeight = fontWeight, fontFamily = fontFamily, letterSpacing = letterSpacing,
        textDecoration = textDecoration, textAlign = textAlign, lineHeight = lineHeight,
        overflow = overflow, softWrap = softWrap, maxLines = maxLines, minLines = minLines,
        inlineContent = inlineContent,
        onTextLayout = { r ->
            if (!joined && softWrap && maxLines >= 2 && inlineContent.isEmpty() && lonelyLastWord(text.text, r)) {
                joined = true
            } else if (cut == null && overflow == TextOverflow.Ellipsis && inlineContent.isEmpty()) {
                spaceBeforeEllipsis(shown.text, r)?.let { cut = shown.subSequence(0, it) + AnnotatedString("…") }
            }
            onTextLayout(r)
        },
        style = style,
    )
}
