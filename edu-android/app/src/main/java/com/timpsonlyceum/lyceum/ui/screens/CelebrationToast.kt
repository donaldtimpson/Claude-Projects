package com.timpsonlyceum.lyceum.ui.screens

import com.timpsonlyceum.lyceum.ui.theme.iosShadow
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.lyceum.model.Badge
import com.timpsonlyceum.lyceum.ui.Celebrations
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui

/**
 * "Achievement unlocked" — the web's toast, iOS `CelebrationToast`. Any write that
 * returns freshly unlocked badges hands them to [Celebrations]; this draws them at
 * the top of the screen for a few seconds. Tap (or ✕) to dismiss.
 */
@Composable
fun CelebrationToast() {
    val current by Celebrations.current.collectAsState()
    val haptics = LocalHapticFeedback.current
    // Hold the last badges while the toast animates out.
    var shown by remember { mutableStateOf<List<Badge>>(emptyList()) }
    LaunchedEffect(current) {
        if (current.isNotEmpty()) {
            shown = current
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    Box(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp)) {
        AnimatedVisibility(
            visible = current.isNotEmpty(),
            enter = slideInVertically(tween(350)) { -it } + fadeIn(tween(350)),
            exit = slideOutVertically(tween(250)) { -it } + fadeOut(tween(250)),
        ) {
            val shape = RoundedCornerShape(14.dp)
            Column(
                Modifier
                    // 14 dp, a little inside iOS's 16, so it fully covers the bar's 15 dp-inset buttons and their rims.
                    .padding(horizontal = 14.dp)
                    .fillMaxWidth()
                    .iosShadow(Color(0x40000000), blur = 16.dp, y = 6.dp)
                    .clip(shape)
                    .background(Theme.card)
                    .border(1.5.dp, Theme.ornament, shape)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { Celebrations.dismiss() }
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "✦ Achievement unlocked",
                        style = ui(13, FontWeight.Bold).copy(color = Theme.accentText),
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        com.timpsonlyceum.lyceum.ui.components.SfGlyphs.xmark, contentDescription = "Dismiss", tint = Theme.inkSoft,
                        modifier = Modifier.clickable { Celebrations.dismiss() }.size(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.sized(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.xmark, 12f)),
                    )
                }
                (if (current.isNotEmpty()) current else shown).forEach { badge ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(badge.name, style = serif(17, FontWeight.SemiBold))
                        Text(badge.blurb, style = ui(13).copy(color = Theme.inkSoft))
                    }
                }
            }
        }
    }
}
