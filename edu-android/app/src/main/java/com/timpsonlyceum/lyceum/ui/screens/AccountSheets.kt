package com.timpsonlyceum.lyceum.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.ui.components.PrimaryButton
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.lyceumCard
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui
import kotlinx.coroutines.launch

/**
 * Pick the public handle — iOS `HandleEditorSheet`, the mobile twin of the web
 * dashboard's HandleForm. Validation lives on the server (PUT /me/handle), so the
 * rules can't drift; this only mirrors the length cap and shows what the server says.
 */
@Composable
fun HandleEditorSheet(auth: AuthViewModel, current: String?, assigned: String?, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var handle by remember { mutableStateOf(current ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    // Matches HANDLE_MIN / HANDLE_MAX in lib/gamification/handle.ts.
    val maxLength = 20
    val trimmed = handle.trim()
    val canSubmit = trimmed.length >= 3 && trimmed != current

    LyceumSheet("Your Handle", onDismiss = onDismiss) { close ->
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(
                "This is the only name shown publicly in the Hall of Scholars — never your real name or email.",
                style = serif(15).copy(color = Theme.inkSoft),
            )
            if (current == null && assigned != null) {
                Text(
                    "You're currently shown as @$assigned, assigned automatically. Pick your own below.",
                    style = serif(15).copy(color = Theme.gold400),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Handle", style = ui(13).copy(color = Theme.inkSoft))
                AcctTextField(
                    value = handle,
                    onValueChange = {
                        val v = it.take(maxLength)
                        // Only an edit clears the server's message; the keyboard re-sending the
                        // same text (it does on an appearance change) must not.
                        if (v != handle) error = null
                        handle = v
                    },
                    placeholder = "Scholar", roomy = true,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, capitalization = KeyboardCapitalization.None),
                )
                Text("3–$maxLength characters. Letters, numbers, hyphens, and underscores.", style = ui(13).copy(color = Theme.inkSoft))
            }
            error?.let { Text(it, style = ui(15).copy(color = Theme.danger)) }
            PrimaryButton("Save handle", enabled = canSubmit, loading = busy) {
                busy = true
                error = null
                scope.launch {
                    runCatching { auth.setHandle(trimmed) }
                        .onSuccess { close() }
                        // The server's message is the useful one ("already taken", "reserved").
                        .onFailure { error = it.message ?: "Couldn't save your handle." }
                    busy = false
                }
            }
        }
    }
}

/**
 * Permanent account deletion, initiated in the app — iOS `DeleteAccountSheet`.
 *
 * One gate: the student types DELETE. No password field: App Review rejected iOS
 * 1.0 (3) over one (Guideline 5.1.1(v) — the flow must not require adding a password
 * to complete deletion), and Play's policy is the same in substance. The typed
 * phrase stays because this is the one screen in the app with no undo.
 */
@Composable
fun DeleteAccountSheet(auth: AuthViewModel, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var confirmation by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val phrase = "DELETE"
    val canSubmit = confirmation.trim().uppercase() == phrase
    val losses = listOf(
        "Your progress through every lecture",
        "Your quiz and drill history, and your high scores",
        "Your review queue, streak, and badges",
        "Your place in the Hall of Scholars",
        "Any comments you have posted",
        "Your class enrollment and homework submissions",
    )

    LyceumSheet("Delete Account", onDismiss = onDismiss) { _ ->
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text("This cannot be undone.", style = serif(24, FontWeight.Bold).copy(color = Theme.danger))
            Column(Modifier.fillMaxWidth().lyceumCard(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Deleting your account permanently removes:", style = serif(16))
                losses.forEach { item ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                        Text("•", style = serif(15).copy(color = Theme.inkSoft))
                        Text(item, style = serif(15).copy(color = Theme.inkSoft))
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Type $phrase to confirm", style = ui(13).copy(color = Theme.inkSoft))
                AcctTextField(
                    value = confirmation,
                    onValueChange = { confirmation = it },
                    placeholder = phrase, roomy = true,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, capitalization = KeyboardCapitalization.Characters),
                )
            }
            error?.let { Text(it, style = ui(15).copy(color = Theme.danger)) }
            PrimaryButton("Delete my account", enabled = canSubmit, loading = busy, destructive = true) {
                busy = true
                error = null
                scope.launch {
                    // On success the auth model clears the session; Settings sees that and
                    // returns to the Progress tab's root, and this sheet goes with it.
                    runCatching { auth.deleteAccount() }
                        .onSuccess { onDismiss() }
                        .onFailure { error = it.message ?: "Couldn't delete your account." }
                    busy = false
                }
            }
        }
    }
}
