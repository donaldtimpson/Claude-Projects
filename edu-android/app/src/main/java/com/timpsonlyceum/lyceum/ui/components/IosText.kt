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
    return last.isNotEmpty() && ' ' !in last && last.count { it.isLetterOrDigit() } <= 9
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
    androidx.compose.material3.Text(
        text = if (joined) noOrphan(text) else text,
        modifier = modifier, color = color, fontSize = fontSize, fontStyle = fontStyle,
        fontWeight = fontWeight, fontFamily = fontFamily, letterSpacing = letterSpacing,
        textDecoration = textDecoration, textAlign = textAlign, lineHeight = lineHeight,
        overflow = overflow, softWrap = softWrap, maxLines = maxLines, minLines = minLines,
        onTextLayout = { r ->
            if (!joined && softWrap && maxLines >= 2 && lonelyLastWord(text, r)) joined = true
            onTextLayout?.invoke(r)
        },
        style = style,
    )
}

/** Styled text: Material's, unchanged. */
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
) = androidx.compose.material3.Text(
    text = text, modifier = modifier, color = color, fontSize = fontSize, fontStyle = fontStyle,
    fontWeight = fontWeight, fontFamily = fontFamily, letterSpacing = letterSpacing,
    textDecoration = textDecoration, textAlign = textAlign, lineHeight = lineHeight,
    overflow = overflow, softWrap = softWrap, maxLines = maxLines, minLines = minLines,
    inlineContent = inlineContent, onTextLayout = onTextLayout, style = style,
)
