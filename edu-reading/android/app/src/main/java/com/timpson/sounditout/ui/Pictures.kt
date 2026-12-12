package com.timpson.sounditout.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.Settings

// Port of Pictures.swift.
// Finding a word's picture, in one place — the decks and the quiz both need it.
// Photos are assets/photos/<name>.jpg, copied from the iOS asset catalog at build
// time: "dog", "dog-2", "dog-3" … (UIImage(named:) on iOS).
object Pictures {
    private var context: Context? = null
    private var names: Map<String, String> = emptyMap()   // set name -> file name
    private val cache = object : LruCache<String, ImageBitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    fun init(ctx: Context) {
        context = ctx.applicationContext
        names = (ctx.assets.list("photos") ?: emptyArray()).associateBy { it.substringBeforeLast('.') }
    }

    /** Whether an asset by this name exists (UIImage(named:) != nil). */
    fun exists(name: String): Boolean = name in names

    fun photoCount(word: String): Int {
        if (!exists(word)) return 0
        var n = 1
        while (exists("$word-${n + 1}") && n < 6) n += 1
        return n
    }

    /** Variant 0 is "word", variant k is "word-(k+1)". Decoded once and cached. */
    fun photo(word: String, variant: Int = 0): ImageBitmap? {
        val name = if (variant == 0) word else "$word-${variant + 1}"
        val file = names[name] ?: return null
        cache.get(name)?.let { return it }
        val ctx = context ?: return null
        val bmp = runCatching {
            ctx.assets.open("photos/$file").use { BitmapFactory.decodeStream(it) }
        }.getOrNull()?.asImageBitmap() ?: return null
        cache.put(name, bmp)
        return bmp
    }

    fun drawing(word: String): String? =
        ReadingContent.shared.pictureWords.firstOrNull { it.word == word }?.images?.firstOrNull()

    /** Every word that can be shown as a picture at all. */
    val showable: List<ReadingContent.PictureWord>
        get() = ReadingContent.shared.pictureWords.filter { photoCount(it.word) > 0 || it.images.isNotEmpty() }

    /** The words a game may picture under Settings → Pictures. "Photos" and
     *  "Drawings" are separate decks there, and the games keep to the one chosen:
     *  a parent who picked drawings because the photos confuse their child must not
     *  meet photos in Find It or Match Up. */
    fun gameWords(style: Settings.PictureStyle): List<ReadingContent.PictureWord> = when (style) {
        Settings.PictureStyle.PHOTOS -> ReadingContent.shared.pictureWords.filter { photoCount(it.word) > 0 }
        Settings.PictureStyle.DRAWINGS -> ReadingContent.shared.pictureWords.filter { it.images.isNotEmpty() }
        Settings.PictureStyle.BOTH -> showable
    }
}

/** One word's picture, drawn the way the decks draw it: a photo fitted, or the
 *  drawing (an emoji) at 62% of the smaller side. */
@Composable
fun WordPicture(word: String, modifier: Modifier = Modifier, preferPhoto: Boolean = true) {
    val photo = remember(word) { Pictures.photo(word) }
    val drawing = remember(word) { Pictures.drawing(word) }
    when {
        preferPhoto && photo != null ->
            Image(photo, contentDescription = word, modifier = modifier, contentScale = ContentScale.Fit)
        drawing != null -> BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth, maxHeight)
            val size = with(LocalDensity.current) { (side * 0.62f).toSp() }
            Text(drawing, style = TextStyle(fontSize = size * com.timpson.sounditout.ui.theme.EMOJI_SCALE), modifier = Modifier.wrapContentSize())
        }
        photo != null ->
            Image(photo, contentDescription = word, modifier = modifier, contentScale = ContentScale.Fit)
    }
}
