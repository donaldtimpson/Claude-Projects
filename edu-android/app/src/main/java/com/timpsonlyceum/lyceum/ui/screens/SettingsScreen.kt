package com.timpsonlyceum.lyceum.ui.screens

import com.timpsonlyceum.lyceum.ui.theme.iosShadow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.net.AppConfig
import com.timpsonlyceum.lyceum.ui.components.*
import com.timpsonlyceum.lyceum.ui.theme.Appearance
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.ThemeState
import com.timpsonlyceum.lyceum.ui.theme.display
import com.timpsonlyceum.lyceum.ui.theme.lyceumCard
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui

/**
 * Settings: appearance, the policy pages, and account controls — iOS `SettingsView`.
 * Reachable signed in or out (Privacy and Support must be findable without an
 * account). Signing out or deleting the account here calls [onSignedOut], which
 * returns to the Progress tab's root (the sign-in form when signed out).
 */
@Composable
fun SettingsScreen(auth: AuthViewModel, onBack: () -> Unit, onSignedOut: () -> Unit) {
    val user by auth.user.collectAsState()
    val uri = LocalUriHandler.current
    val haptics = LocalHapticFeedback.current
    var showDelete by remember { mutableStateOf(false) }

    // Only a sign-out that happens while this screen is up sends it home.
    var wasSignedIn by remember { mutableStateOf(user != null) }
    LaunchedEffect(user) {
        if (wasSignedIn && user == null) onSignedOut()
        wasSignedIn = user != null
    }

    ChromeScreen("Settings", onBack = onBack, masthead = false) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Theme.page)
                .verticalScroll(rememberScrollState())
                .chromeTopPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionTitle("Appearance")
            // Like Display & Brightness: a small page in each look, tap to choose.
            Row(Modifier.fillMaxWidth().lyceumCard(8.dp).padding(vertical = 8.dp)) {
                Appearance.entries.forEach { option ->
                    val on = ThemeState.appearance == option
                    Column(
                        Modifier
                            .weight(1f)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.RadioButton) {
                                if (!on) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                ThemeState.choose(option)
                            }
                            .semantics(mergeDescendants = true) { contentDescription = option.label; selected = on },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppearanceSwatch(option)
                        Text(option.label, style = ui(14, FontWeight.Medium))
                        Icon(
                            if (on) com.timpsonlyceum.lyceum.ui.components.SfGlyphs.checkCircleFill else com.timpsonlyceum.lyceum.ui.components.SfGlyphs.circle,
                            contentDescription = null,
                            tint = if (on) Theme.accent else Theme.inkSoft.copy(alpha = 0.5f),
                            modifier = Modifier.size(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.sized(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.circle, 20f)),
                        )
                    }
                }
            }
            Footnote("Light is easier to read in a bright room or on a projector. System follows your device.")

            SectionTitle("About")
            Codex(dividerInset = 60.dp) {
                row {
                    Box(Modifier.lyceumRow { uri.openUri(AppConfig.assetUrl("/privacy")) }) {
                        AccountLinkRow(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.handRaisedFill, "Privacy Policy", external = true)
                    }
                }
                row {
                    Box(Modifier.lyceumRow { uri.openUri(AppConfig.assetUrl("/support")) }) {
                        AccountLinkRow(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.questionmark, "Support", external = true)
                    }
                }
                row {
                    Box(Modifier.lyceumRow { uri.openUri(AppConfig.assetUrl("/")) }) {
                        AccountLinkRow(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.buildingColumnsFill, "The Timpson Lyceum website", external = true)
                    }
                }
            }

            val u = user
            if (u != null) {
                SectionTitle("Account")
                Codex {
                    row {
                        Column(Modifier.codexRow(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Signed in as", style = ui(13).copy(color = Theme.inkSoft))
                            Text(u.email, style = serif(17, FontWeight.SemiBold))
                        }
                    }
                    row {
                        Text(
                            "Sign out",
                            style = ui(16, FontWeight.Medium),
                            modifier = Modifier.lyceumRow { auth.logout() }.codexRow(),
                        )
                    }
                    // Account deletion must be reachable in the app (Guideline 5.1.1(v); Play's policy too).
                    row {
                        Text(
                            "Delete account",
                            style = ui(16, FontWeight.Medium).copy(color = Theme.danger),
                            modifier = Modifier.lyceumRow { showDelete = true }.codexRow(),
                        )
                    }
                }
            }

            // The colophon.
            Column(
                Modifier.fillMaxWidth().padding(top = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GiltDiamond(6.dp)
                Text("The Timpson Lyceum", style = display(13).copy(color = Theme.inkSoft, letterSpacing = 1.4.sp))
                Text(versionString(), style = ui(12).copy(color = Theme.inkSoft.copy(alpha = 0.8f)))
            }
        }
    }

    if (showDelete) DeleteAccountSheet(auth) { showDelete = false }
}

@Composable
private fun Footnote(text: String) {
    Text(text, style = ui(13).copy(color = Theme.inkSoft), modifier = Modifier.padding(horizontal = 4.dp))
}

@Composable
private fun versionString(): String {
    val context = LocalContext.current
    return remember {
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            @Suppress("DEPRECATION")
            val code = if (android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
            "Version ${info.versionName} ($code)"
        }.getOrDefault("Version ? (?)")
    }
}

/**
 * A thumbnail of the app in one appearance: a leather masthead over a page with two
 * cards. System is split down the middle, light and dark.
 */
@Composable
private fun AppearanceSwatch(option: Appearance) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .size(width = 64.dp, height = 104.dp)
            .iosShadow(Color(0x1F000000), blur = 4.dp, y = 2.dp, radius = 12.dp)
            .clip(shape)
            .border(1.dp, Theme.strongLine.copy(alpha = 0.6f), shape),
    ) {
        when (option) {
            Appearance.Light -> SwatchPage(dark = false)
            Appearance.Dark -> SwatchPage(dark = true)
            Appearance.System -> {
                SwatchPage(dark = false)
                Box(Modifier.fillMaxSize().clipRight()) { SwatchPage(dark = true) }
            }
        }
    }
}

/** Clips to the right half. */
private fun Modifier.clipRight(): Modifier = drawWithContent {
    clipRect(left = size.width / 2) { this@drawWithContent.drawContent() }
}

@Composable
private fun SwatchPage(dark: Boolean) {
    Column(
        Modifier.fillMaxSize().background(Color(if (dark) 0xFF0F0404 else 0xFFF6F2EC)),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(34.dp)
                .background(
                    Brush.verticalGradient(
                        if (dark) listOf(Color(0xFF431212), Color(0xFF220808)) else listOf(Color(0xFF8E2424), Color(0xFF5C1212)),
                    ),
                ),
        ) {
            // iOS overlays these on the header's leading edge, centred, then pads them 8 down.
            Column(Modifier.align(Alignment.CenterStart).padding(start = 7.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(Modifier.size(18.dp, 2.5.dp).clip(CircleShape).background(Color(0xFFE8C96E)))
                Box(Modifier.size(30.dp, 4.dp).clip(CircleShape).background(Color(0xFFF7EEDB)))
            }
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(1.dp).background(Gilt.bar))
        }
        repeat(2) {
            Box(
                Modifier
                    .padding(horizontal = 6.dp)
                    .fillMaxWidth()
                    .height(22.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(if (dark) 0xFF1A0909 else 0xFFFFFDF9))
                    .padding(5.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(Modifier.size(30.dp, 3.dp).clip(CircleShape).background(Color(if (dark) 0xFFF5ECD8 else 0xFF1D1814)))
                    Box(Modifier.size(22.dp, 2.5.dp).clip(CircleShape).background(Gilt.bar))
                }
            }
        }
    }
}
