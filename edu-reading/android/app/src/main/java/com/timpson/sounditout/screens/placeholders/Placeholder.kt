package com.timpson.sounditout.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.LocalSession
import com.timpson.sounditout.ui.BackChevron
import com.timpson.sounditout.ui.theme.AppGround
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.Theme
import com.timpson.sounditout.ui.theme.andika

/**
 * The stand-in every unported screen shows: which function to implement and which
 * Swift to port it from. Inside a Play session it offers "Done", so the session
 * flow can be walked end to end before the games exist.
 */
@Composable
fun PlaceholderScreen(function: String, swift: String, file: String, args: String = "") {
    val session = LocalSession.current
    Box(Modifier.fillMaxSize()) {
        AppGround()
        Column(
            Modifier.align(Alignment.Center).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("🚧", style = andika(64))
            Text("Not ported yet", style = andika(22, bold = true), color = Skin.live.onSky)
            Text("$function()", style = andika(17, bold = true), color = Skin.live.onSky, textAlign = TextAlign.Center)
            Text("from $swift\nios/Sources/$file", style = andika(14), color = Skin.live.onSkySoft, textAlign = TextAlign.Center)
            if (args.isNotBlank()) Text(args, style = andika(12), color = Skin.live.onSkySoft, textAlign = TextAlign.Center)
            if (session != null) {
                Text(
                    "Done",
                    style = andika(18, bold = true), color = Color.White,
                    modifier = Modifier.padding(top = 12.dp)
                        .background(Theme.go, RoundedCornerShape(50))
                        .clickable { session.finish() }
                        .padding(horizontal = 26.dp, vertical = 10.dp),
                )
            }
        }
        if (session == null) {
            BackChevron(Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(start = 10.dp, top = 6.dp))
        }
    }
}
