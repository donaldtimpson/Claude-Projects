@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.timpson.sounditout.screens

import com.timpson.sounditout.ui.safeArea
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.DrawingStore
import com.timpson.sounditout.core.Pt
import com.timpson.sounditout.core.SavedDrawing
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.draw.ColourState
import com.timpson.sounditout.draw.ColourTools
import com.timpson.sounditout.draw.ColourTray
import com.timpson.sounditout.draw.Crayon
import com.timpson.sounditout.draw.DrawArt
import com.timpson.sounditout.ui.ReadItCelebration
import com.timpson.sounditout.draw.dragEvents
import com.timpson.sounditout.ui.BackChevron
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.noBackSwipe
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.AppGround
import com.timpson.sounditout.ui.theme.Theme
import com.timpson.sounditout.ui.theme.cardSurfaceStyle
import kotlin.math.min

// Port of DrawStudio.swift's FreeDrawView: a blank page.
@Composable
fun FreeDrawScreen() {
    val progress = LocalProgress.current
    var drawing by remember { mutableStateOf(SavedDrawing(picture = null)) }
    var state by remember { mutableStateOf(ColourState()) }
    var kept by remember { mutableStateOf(false) }

    val drawState = if (com.timpson.sounditout.BuildConfig.DEBUG)
        androidx.compose.ui.platform.LocalContext.current.findActivity()?.intent?.getStringExtra("drawstate") else null
    LaunchedEffect(Unit) {
        DrawingStore.shared.load(progress.profileID)
        state.colour = Crayon.colours[4]
        // Screenshots: `drawstate scribble` starts with the same two blue strokes as iOS.
        if (drawState == "scribble") {
            state.history = state.history + drawing
            drawing = drawing.copy(lines = debugScribble().map {
                SavedDrawing.Line(colour = state.colour, width = com.timpson.sounditout.draw.DrawArtStyle.inkWidth * 1.15f, points = it)
            })
        }
        Voice.say("Draw anything you like!")
    }

    fun keep() {
        if (drawing.lines.isEmpty() && drawing.stickers.isEmpty()) return
        drawing = drawing.copy(date = System.currentTimeMillis())
        DrawingStore.shared.keep(drawing)
        progress.drewPicture("blank page")
        StudioFx.yes(); StudioFx.celebrate()
        kept = true
    }

    // The edge-swipe exclusion goes on the canvas: Android honours only 200dp per edge.
    Box(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
        AppGround()
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeArea)) {
            val side = minOf(maxWidth - 32.dp, maxHeight - 12.dp - 42.dp - 130.dp - 52.dp - 4.dp)
            Column(
                Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(side).cardSurfaceStyle().padding(10.dp)) {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val density = LocalDensity.current
                        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
                        val s = min(w, h)
                        val geo by rememberUpdatedState(Triple(s, (w - s) / 2, (h - s) / 2))
                        val enabled by rememberUpdatedState(!kept)
                        Box(
                            Modifier.fillMaxSize().noBackSwipe().testTag("drawCanvas").pointerInput(Unit) {
                                dragEvents(
                                    onMove = { pos, travel ->
                                        val (sd, x0, y0) = geo
                                        ColourTools.move(enabled, state, Pt((pos.x - x0) / sd, (pos.y - y0) / sd),
                                            travel / density.density, { drawing }, { drawing = it })
                                    },
                                    onEnd = { pos, _ ->
                                        val (sd, x0, y0) = geo
                                        ColourTools.end(enabled, state, Pt((pos.x - x0) / sd, (pos.y - y0) / sd), null,
                                            { drawing }, { drawing = it }, StudioFx)
                                    },
                                    onCancel = { _, _ -> ColourTools.cancel(state) },
                                )
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.size(with(density) { s.toDp() }).background(Color.White, RoundedCornerShape(6.dp)))
                            DrawArt(drawing, Modifier.fillMaxSize(), alive = kept,
                                liveInk = listOf(state.scribble), liveColour = state.colour)
                            if (kept) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ReadItCelebration(Theme.go) }
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Box(Modifier.fillMaxWidth().heightIn(min = 120.dp), contentAlignment = Alignment.Center) {
                    if (kept) {
                        Box(
                            Modifier.size(78.dp).background(Theme.go, CircleShape)
                                .plainButton("A new page") {
                                    drawing = SavedDrawing(picture = null); state = ColourState(); kept = false
                                },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(40.dp)) }
                    } else {
                        ColourTray(state, { drawing }, { drawing = it }, emptyList(), StudioFx, ::keep)
                    }
                }
            }
            BackChevron(Modifier.align(Alignment.TopStart).padding(start = 10.dp, top = 6.dp))
        }
    }
}

/** A wave across the top and a loop low on the left (unit square), as on iOS. */
private fun debugScribble(): List<List<com.timpson.sounditout.core.Pt>> = listOf(
    (0..40).map { k ->
        val t = k / 40f
        com.timpson.sounditout.core.Pt(0.15f + 0.7f * t, 0.3f + 0.08f * kotlin.math.sin(t * Math.PI.toFloat() * 3))
    },
    (0..48).map { k ->
        val t = k / 48f * 2 * Math.PI.toFloat()
        com.timpson.sounditout.core.Pt(0.35f + 0.13f * kotlin.math.cos(t), 0.68f + 0.13f * kotlin.math.sin(t))
    },
)
