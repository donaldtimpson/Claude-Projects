package com.timpson.sounditout.screens

import com.timpson.sounditout.ui.safeArea
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.DrawingStore
import com.timpson.sounditout.core.SavedDrawing
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.draw.Crayon
import com.timpson.sounditout.draw.DrawArt
import com.timpson.sounditout.ui.BackChevron
import com.timpson.sounditout.ui.LocalProfiles
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.Phonics
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.andika
import com.timpson.sounditout.ui.theme.hex
import com.timpson.sounditout.ui.theme.softShadow
import com.timpson.sounditout.ui.theme.systemSize
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Port of DrawStudio.swift's GalleryView.
// The fridge: every picture kept, pinned up a little crooked. Tap one to see it move.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen() {
    val progress = LocalProgress.current
    val profiles = LocalProfiles.current
    val store = DrawingStore.shared
    var open by remember { mutableStateOf<SavedDrawing?>(null) }
    var confirmDelete by remember { mutableStateOf<SavedDrawing?>(null) }
    LaunchedEffect(Unit) { store.load(progress.profileID) }

    Box(Modifier.fillMaxSize().background(hex(0xEDEFF2))) {
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeArea)) {
            val cols = if (maxWidth > 700.dp) 4 else if (maxWidth > 500.dp) 3 else 2
            if (store.drawings.isEmpty()) {
                Column(
                    Modifier.fillMaxWidth().padding(top = 160.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text("🖍️", style = systemSize(80f))
                    Text("Your drawings go here.", style = andika(18, bold = true), color = Skin.live.onSky)
                }
            } else {
                LazyVerticalGrid(
                    GridCells.Fixed(cols),
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 70.dp, bottom = 30.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    itemsIndexed(store.drawings, key = { _, d -> d.id }) { i, d ->
                        Box(
                            Modifier.rotate(((i * 37) % 9 - 4).toFloat()).plainButton { open = d },
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            DrawArt(
                                d,
                                Modifier
                                    .softShadow(Color.Black.copy(alpha = 0.15f), 5.dp, 3.dp, 4.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.White)
                                    .padding(8.dp),
                                scenery = true,
                            )
                            Box(
                                Modifier.offset(y = (-6).dp).size(18.dp)
                                    .softShadow(Color.Black.copy(alpha = 0.33f), 1.dp, 0.dp, 9.dp)
                                    .background(hex(Crayon.colours[i % Crayon.colours.size]), CircleShape),
                            )
                        }
                    }
                }
            }
            // Behind an open drawing iOS shows only the dimmed strip above the sheet;
            // the chevron's top would otherwise peek over the sheet's corner.
            if (open == null) BackChevron(Modifier.align(Alignment.TopStart).padding(start = 10.dp, top = 6.dp))
        }
    }

    open?.let { d ->
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { open = null },
            sheetState = sheet,
            // iOS's large sheet stops just below the status bar, with the screen it
            // came from showing (dimmed) above it, and has no grabber (one detent).
            // Material's default ran up under the status bar with its handle there.
            modifier = Modifier.statusBarsPadding().padding(top = 10.dp),
            containerColor = hex(0xEDEFF2),
            dragHandle = null,
            // iOS dims the screen above a sheet lightly; Material's default scrim is darker.
            scrimColor = Color.Black.copy(alpha = 0.2f),
        ) {
            // The first time they drew this same picture, if there was one — then and
            // now, side by side, is progress a child (and a parent) can see.
            val first = d.picture?.let { name ->
                store.drawings.lastOrNull { it.picture == name && it.id != d.id && it.date < d.date }
            }
            val grey = hex(0x6B7785)
            // `.presentationDetents([.large])` with the content centred in it: the sheet
            // is full height, and the picture takes what the rest leaves (aspect-fit).
            Column(
                Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
            ) {
                DrawArt(
                    d,
                    Modifier.weight(1f, fill = false).padding(horizontal = 24.dp)
                        .softShadow(Color.Black.copy(alpha = 0.12f), 8.dp, 4.dp, 8.dp)
                        .background(Color.White, RoundedCornerShape(8.dp))
                        .padding(12.dp)
                        // A swimming fish stays inside its picture, as on iOS.
                        .clipToBounds(),
                    alive = true, scenery = true,
                )
                d.picture?.let { name -> Phonics(name, 40f, Modifier.plainButton { Voice.say(name) }) }
                val date = SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(d.date))
                Text("by ${profiles.current?.name ?: "me"} · $date", style = andika(15), color = grey)
                if (first != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            DrawArt(first, Modifier.size(92.dp), scenery = true)
                            Text("first time", style = andika(12), color = grey)
                        }
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = grey)
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            DrawArt(d, Modifier.size(92.dp), scenery = true)
                            Text("now", style = andika(12, bold = true), color = hex(0x3B4A5A))
                        }
                    }
                }
                Box(
                    Modifier.size(44.dp).plainButton("Take it off the fridge") { confirmDelete = d },
                    contentAlignment = Alignment.Center,
                ) { TrashGlyph(hex(0x9AA3AB)) }
            }
            confirmDelete?.let { x ->
                AppAlert(
                    title = "Take this drawing off the fridge?",
                    cancel = AlertButton("Keep it") { confirmDelete = null },
                    confirm = AlertButton("Remove", destructive = true) { store.remove(x); confirmDelete = null; open = null },
                    onDismiss = { confirmDelete = null },
                )
            }
        }
    }
}

/** The bin, drawn like the iPhone's outline bin (lid with a handle, a tapering can
 *  with three ridges) rather than Material's plain one, so both read the same. */
@Composable
private fun TrashGlyph(tint: Color) {
    Canvas(Modifier.size(15.dp, 17.dp)) {
        val u = size.width / 12f
        val v = size.height / 15f
        val w = 1.2.dp.toPx()
        val st = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val handle = Path().apply {
            moveTo(4.2f * u, 2.5f * v); lineTo(4.2f * u, 1.3f * v)
            quadraticTo(4.2f * u, 0.6f * v, 4.9f * u, 0.6f * v); lineTo(7.1f * u, 0.6f * v)
            quadraticTo(7.8f * u, 0.6f * v, 7.8f * u, 1.3f * v); lineTo(7.8f * u, 2.5f * v)
        }
        drawPath(handle, tint, style = st)
        drawLine(tint, Offset(0.7f * u, 2.6f * v), Offset(11.3f * u, 2.6f * v), w, StrokeCap.Round)
        val can = Path().apply {
            moveTo(1.8f * u, 2.6f * v); lineTo(2.5f * u, 13.2f * v)
            quadraticTo(2.6f * u, 14.3f * v, 3.7f * u, 14.3f * v); lineTo(8.3f * u, 14.3f * v)
            quadraticTo(9.4f * u, 14.3f * v, 9.5f * u, 13.2f * v); lineTo(10.2f * u, 2.6f * v)
        }
        drawPath(can, tint, style = st)
        for (x in listOf(4.3f, 6f, 7.7f)) drawLine(tint, Offset(x * u, 5f * v), Offset(x * u, 12f * v), w * 0.9f, StrokeCap.Round)
    }
}
