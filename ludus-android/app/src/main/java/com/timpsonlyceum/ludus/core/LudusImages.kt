package com.timpsonlyceum.ludus.core

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale

// MARK: - The iOS asset catalog, by name
//
//   Image("CoinSilver").resizable().frame(width: 28, height: 28)
//     → LudusImage("CoinSilver", Modifier.size(28.dp))
//
// Every imageset of ludus-ios/Resources/Assets.xcassets is copied at build time to
// assets/images/<SetName>.png (its largest scale). Bitmaps are decoded once and cached.

object LudusImages {
    private val cache = HashMap<String, ImageBitmap?>()

    /** The decoded picture, or null if there is no such imageset. Main thread. */
    fun bitmap(name: String): ImageBitmap? = cache.getOrPut(name) {
        runCatching {
            Ludus.context.assets.open("images/$name.png").use { s ->
                BitmapFactory.decodeStream(s, null, BitmapFactory.Options().apply { inScaled = false })?.asImageBitmap()
            }
        }.getOrNull().also { if (it == null) LudusDebug.log("LudusImages: no image \"$name\"") }
    }

    /** Decodes ahead of first use (big plates). */
    fun warm(vararg names: String) = names.forEach { bitmap(it) }
}

/** `Image("Name").resizable()` — stretched to the modifier's size (FillBounds), like SwiftUI. */
@Composable
fun LudusImage(name: String, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.FillBounds, alpha: Float = 1f) {
    val bmp = LudusImages.bitmap(name) ?: return
    Image(bmp, contentDescription = null, modifier = modifier, contentScale = contentScale, alpha = alpha)
}
