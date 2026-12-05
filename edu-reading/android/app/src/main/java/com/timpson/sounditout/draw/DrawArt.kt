package com.timpson.sounditout.draw

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.SavedDrawing

// PLACEHOLDER for DrawArt (DrawStudio.swift) — the renderer of a SavedDrawing: the
// picture's given parts, colour regions, crayon lines, stickers, and (alive) its
// motion, wiggles and particles; `scenery` draws its DrawScene behind it.
// Until the Draw studio is ported this shows the picture's emoji drawing, so Home's
// Draw card and anything else that embeds DrawArt has something sensible in it.
// The porter replaces this file, keeping the signature (add the live-drawing params:
// guides, current, liveInk, liveColour, liveFaint, pour).
@Composable
fun DrawArt(
    drawing: SavedDrawing,
    modifier: Modifier = Modifier,
    alive: Boolean = false,
    scenery: Boolean = false,
) {
    val name = drawing.picture
    val glyph = name?.let { n ->
        ReadingContent.shared.pictureWords.firstOrNull { it.word == n }?.images?.firstOrNull()
    } ?: placeholderGlyphs[name] ?: "🖍️"
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        Text(glyph, style = TextStyle(fontSize = with(LocalDensity.current) { (side * 0.7f).toSp() }))
    }
}

/** The finished example of a library picture (DrawLibrary.example on iOS). Placeholder:
 *  just names the picture; the porter fills in lines, fills and stickers. */
fun DrawLibrary.example(p: DrawPicture): SavedDrawing = SavedDrawing(picture = p.name)

private val placeholderGlyphs = mapOf("snowman" to "⛄", "rain" to "🌧️", "ice cream" to "🍦")
