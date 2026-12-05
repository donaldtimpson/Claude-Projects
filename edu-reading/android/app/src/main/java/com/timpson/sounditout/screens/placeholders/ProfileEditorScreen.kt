package com.timpson.sounditout.screens

import androidx.compose.runtime.Composable
import com.timpson.sounditout.core.Profile

// PLACEHOLDER — not ported yet.
// Port of ProfileEditor (Views/WorldView.swift). Replace this file with the real implementation in
// screens/ProfileEditorScreen.kt (same package, same signature) and delete this one.
// A sheet on iOS; a route here.
@Composable
fun ProfileEditorScreen(editing: Profile? = null) {
    PlaceholderScreen(
        function = "ProfileEditorScreen",
        swift = "ProfileEditor",
        file = "Views/WorldView.swift",
        args = "editing: Profile? = null" + "  [" + listOf<Any?>(editing).joinToString() + "]",
    )
}
