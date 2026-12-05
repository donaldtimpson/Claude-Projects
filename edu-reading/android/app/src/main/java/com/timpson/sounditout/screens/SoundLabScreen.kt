package com.timpson.sounditout.screens

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.Theme
import com.timpson.sounditout.ui.theme.Skin

// Port of SoundLab (SoundLab.swift) — DEBUG only (`--es screen sounds`).
// A private audition bench for the reward sound. Rather than guess, this plays a
// spread of distinct, clean candidates (and a few system sounds) — tap through,
// pick the winner, and it gets wired into Voice.celebrate().
//
// iOS's second section plays AudioServices system sounds 1013…1335, which Android
// doesn't have; here that section auditions ToneGenerator's built-in tones instead.
private typealias T = Voice.Tone

private fun candidates(): List<Pair<String, ShortArray?>> = listOf(
    "Harp glissando (current)" to Voice.harpGliss(),
    "Music box arpeggio" to Voice.render(
        listOf(T(523.25, 0.0, 0.9, 0.9), T(659.25, 0.1, 0.9, 0.8), T(783.99, 0.2, 0.9, 0.75), T(1046.5, 0.3, 0.9, 0.7)),
        partials = listOf(1.0 to 1.0, 2.0 to 0.25), decay = 3.6,
    ),
    "Marimba triad" to Voice.render(
        listOf(T(523.25, 0.0, 0.7, 0.9), T(659.25, 0.0, 0.7, 0.8), T(783.99, 0.0, 0.7, 0.8)),
        partials = listOf(1.0 to 1.0, 4.0 to 0.35, 10.0 to 0.08), decay = 7.0,
    ),
    "Bell / glockenspiel" to Voice.render(
        listOf(T(880.0, 0.0, 1.6, 1.0)),
        partials = listOf(1.0 to 1.0, 2.76 to 0.4, 5.4 to 0.16), decay = 2.2,
    ),
    "Star collect (game pickup)" to Voice.render(
        listOf(T(987.77, 0.0, 0.28, 0.9), T(1318.51, 0.09, 0.5, 0.9)),
        partials = listOf(1.0 to 1.0, 2.0 to 0.3), decay = 6.0,
    ),
    "Twinkle sprinkle" to Voice.render(
        listOf(1318.51, 1567.98, 1046.5, 1760.0, 1174.66, 987.77, 1396.91)
            .mapIndexed { i, f -> T(f, i * 0.06, 0.5, 0.7) },
        partials = listOf(1.0 to 1.0, 2.0 to 0.15), decay = 5.0,
    ),
    "Rising ta-da (two chords)" to Voice.render(
        listOf(
            T(392.0, 0.0, 0.5, 0.7), T(493.88, 0.0, 0.5, 0.7), T(587.33, 0.0, 0.5, 0.7),
            T(523.25, 0.18, 0.9, 0.8), T(659.25, 0.18, 0.9, 0.8), T(783.99, 0.18, 0.9, 0.8),
        ),
        partials = listOf(1.0 to 1.0, 2.0 to 0.2), decay = 3.2,
    ),
)

private val systemTones: List<Pair<String, Int>> = listOf(
    "PROP_ACK" to ToneGenerator.TONE_PROP_ACK,
    "PROP_BEEP" to ToneGenerator.TONE_PROP_BEEP,
    "PROP_BEEP2" to ToneGenerator.TONE_PROP_BEEP2,
    "PROP_PROMPT" to ToneGenerator.TONE_PROP_PROMPT,
    "SUP_CONFIRM" to ToneGenerator.TONE_SUP_CONFIRM,
    "SUP_PIP" to ToneGenerator.TONE_SUP_PIP,
    "CDMA_CONFIRM" to ToneGenerator.TONE_CDMA_CONFIRM,
    "CDMA_ALERT_AUTOREDIAL_LITE" to ToneGenerator.TONE_CDMA_ALERT_AUTOREDIAL_LITE,
    "CDMA_HIGH_PBX_SLS" to ToneGenerator.TONE_CDMA_HIGH_PBX_SLS,
    "CDMA_MED_SS" to ToneGenerator.TONE_CDMA_MED_SS,
)

@Composable
fun SoundLabScreen() {
    val synth = remember { candidates() }
    val tones = remember { runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 90) }.getOrNull() }
    DisposableEffect(Unit) { onDispose { tones?.release() } }

    // An inset-grouped List, as SwiftUI draws it.
    TitledPage(
        title = "Sound lab",
        ground = { Box(Modifier.fillMaxSize().background(Color(0xFFF2F2F7))) },
        titleColor = Skin.live.onSky,   // NavInk: every bar title is the world's onSky ink
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LabSection("Synth candidates", synth.map { (name, pcm) -> name to { pcm?.let { Voice.playEffect(it) }; Unit } })
            LabSection("System sounds", systemTones.map { (name, id) -> "System $name" to { tones?.startTone(id, 600); Unit } })
        }
    }
}

@Composable
private fun LabSection(title: String, rows: List<Pair<String, () -> Unit>>) {
    Text(
        title.uppercase(), style = TextStyle(fontSize = 13.sp, color = Color(0xFF6D6D72)),
        modifier = Modifier.padding(start = 16.dp, top = 16.dp),
    )
    Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(10.dp))) {
        rows.forEachIndexed { i, (name, play) ->
            if (i > 0) HorizontalDivider(Modifier.padding(start = 52.dp), color = Color(0xFFC6C6C8), thickness = 0.5.dp)
            Row(
                Modifier.fillMaxWidth().height(44.dp).plainButton(name, play).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Rounded.PlayCircle, null, tint = Theme.go, modifier = Modifier.size(22.dp))
                Text(name, style = TextStyle(fontSize = 17.sp), color = Theme.ink)
            }
        }
    }
}
