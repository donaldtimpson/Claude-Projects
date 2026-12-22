package com.timpson.sounditout.ui

import com.timpson.sounditout.ui.safeArea
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.Award
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.andika
import com.timpson.sounditout.ui.theme.hex
import com.timpson.sounditout.ui.theme.softShadow
import com.timpson.sounditout.ui.theme.systemSize
import kotlinx.coroutines.delay

// Port of the view half of Achievements.swift.

/** The one thing on screen when something is earned. Deliberately brief and
 *  wordless-ish: the child sees the face and the colour, the adult reads the name. */
@Composable
fun AwardToast(award: Award, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier
            .padding(horizontal = 18.dp)
            .fillMaxWidth()
            .softShadow(Color.Black.copy(alpha = 0.16f), 14.dp, 6.dp, 18.dp)
            .background(Skin.live.card, shape)
            .border(2.dp, hex(award.tint).copy(alpha = 0.55f), shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(award.face, style = systemSize(34f))
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(award.name, style = andika(18, bold = true), color = Skin.live.cardInk)
            Text(award.blurb, style = andika(13), color = Skin.live.cardInkSoft)
        }
        Spacer(Modifier.weight(1f))
    }
}

/** Shows anything the engine has queued, one at a time, over whatever screen the
 *  child is on. Wrapped once around the root so no deck has to know about it. */
@Composable
fun AwardToastHost(content: @Composable () -> Unit) {
    val progress = LocalProgress.current
    var showing by remember { mutableStateOf<Award?>(null) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(progress) {
        snapshotFlow { progress.pending.size }.collect {
            while (progress.pending.isNotEmpty()) {
                val a = progress.pending.removeAt(0)
                Voice.chime()
                showing = a; visible = true
                delay(2600)
                visible = false
                delay(350)
                showing = null
            }
        }
    }

    Box {
        content()
        // Never blocks the back button or a choice underneath: no pointer input.
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeArea).padding(top = 6.dp),
            // .transition(.move(edge: .top).combined(with: .opacity)) both ways: in on
            // .spring(response: 0.4, dampingFraction: 0.7), out on .easeOut(0.3).
            enter = slideInVertically(swiftUISpring(0.4, 0.7)) { -it } + fadeIn(swiftUISpring(0.4, 0.7)),
            exit = slideOutVertically(tween(300, easing = SwiftEaseOut)) { -it } +
                fadeOut(tween(300, easing = SwiftEaseOut)),
        ) {
            showing?.let { AwardToast(it) }
        }
    }
}
