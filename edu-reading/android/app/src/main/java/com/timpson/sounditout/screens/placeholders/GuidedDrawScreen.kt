package com.timpson.sounditout.screens

import androidx.compose.runtime.Composable
import com.timpson.sounditout.draw.DrawPicture

// PLACEHOLDER — not ported yet.
// Port of GuidedDrawView (DrawStudio.swift). Replace this file with the real implementation in
// screens/GuidedDrawScreen.kt (same package, same signature) and delete this one.
// Needs DrawLibrary.swift (draw/DrawLibrary.kt is names-only) and Strokes.swift.
@Composable
fun GuidedDrawScreen(picture: DrawPicture, next: DrawPicture? = null) {
    PlaceholderScreen(
        function = "GuidedDrawScreen",
        swift = "GuidedDrawView",
        file = "DrawStudio.swift",
        args = "picture: DrawPicture, next: DrawPicture? = null" + "  [" + listOf<Any?>(picture, next).joinToString() + "]",
    )
}
