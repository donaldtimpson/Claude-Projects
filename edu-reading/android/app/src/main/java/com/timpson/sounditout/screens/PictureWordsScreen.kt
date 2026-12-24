package com.timpson.sounditout.screens

import com.timpson.sounditout.core.Dice
import com.timpson.sounditout.core.dealt
import com.timpson.sounditout.core.dealtElement

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.KeyValueStore
import com.timpson.sounditout.core.PrefsStore
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.Settings
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.ui.AdaptiveCard
import com.timpson.sounditout.ui.CardIds
import com.timpson.sounditout.ui.CardTag
import com.timpson.sounditout.ui.DeckScreen
import com.timpson.sounditout.ui.LocalSettings
import com.timpson.sounditout.ui.Pictures
import com.timpson.sounditout.ui.theme.Phonics
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.mixed
import com.timpson.sounditout.ui.theme.systemSize
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

// Port of Views/PictureWordsView.swift (+ MixMemory).
//
// Photographs and drawings, each its own card. The word sits small at the bottom
// FOR THE ADULT, so they know which word the picture is prompting. The child is
// building spoken vocabulary — this is not step one of reading.
//
// Each picture is its own card, dealt in rounds so every word appears once before
// any word appears twice: meeting an unfamiliar dog thirty cards later asks the
// child to recognise the CATEGORY, which is the whole point of having several.

private data class PicCard(val word: String, val variant: Int, val id: Int, val drawing: Boolean)

/** `deck` null means every word (the screenshot router only). `mix`: a short mixed
 *  session across every deck instead of one deck — see makeMix. */
@Composable
fun PictureWordsScreen(deck: String? = null, mix: Boolean = false, mixSize: Int = 20) {
    val settings = LocalSettings.current
    val context = LocalContext.current
    val c = ReadingContent.shared
    val accent = DeckStyle.accent(deck)
    val pool = remember {
        MixMemory.attach(context)
        if (mix) makeMix(c, settings.pictureStyle, mixSize) else makePool(c, deck, settings.pictureStyle)
    }
    val index = remember { mutableStateOf(0) }
    LaunchedEffect(index.value) {
        if (mix && index.value < pool.size) MixMemory.saw(pool[index.value].word)
    }

    DeckScreen(
        title = deck ?: (if (mix) "Mix" else "Look and Say"),
        count = pool.size, index = index, accent = accent,
        onTap = { i -> if (i < pool.size) Voice.say(pool[i].word) },
    ) { i ->
        val card = pool[minOf(i, maxOf(pool.size - 1, 0))]
        val p = c.pictureWords.firstOrNull { it.word == card.word }
        val art = if (card.drawing) null else remember(card) { Pictures.photo(card.word, card.variant) }
        Box(Modifier.fillMaxSize()) {
            AdaptiveCard(
                Modifier.fillMaxSize(),
                aspect = art?.let { it.width.toFloat() / maxOf(it.height, 1) } ?: 1f,
                washBlur = if (card.drawing) 72.dp else 30.dp,
                washAlpha = if (card.drawing) 0.18f else 0.45f,
                art = {
                    if (card.drawing) {
                        if (p != null && p.images.isNotEmpty()) {
                            // A glyph cannot be resized like an image, so measure the
                            // space and pick a size that fills it. It sits on a faint
                            // wash of the deck's colour, so a drawing card has the same
                            // weight as a photo card.
                            BoxWithConstraints(
                                Modifier.fillMaxSize().background(Skin.live.card.mixed(accent, 0.10)),
                                contentAlignment = Alignment.Center,
                            ) {
                                val side = minOf(maxWidth, maxHeight)
                                val sp = with(LocalDensity.current) { (side * 0.62f).toSp() }
                                Text(p.images[card.variant % p.images.size], style = systemSize(sp.value))
                            }
                        }
                    } else if (art != null) {
                        // The WHOLE photograph, never cropped: cropping throws away the
                        // context a child reads the picture by.
                        Image(art, contentDescription = card.word, contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize())
                    }
                },
                caption = {
                    if (settings.showWordOnPictures) Phonics(card.word, 40f)
                },
            )
            CardTag(card.id, Modifier.align(Alignment.BottomEnd).padding(18.dp))
        }
    }
}

/** Twenty cards, one per word, spread across the decks, the words met longest ago
 *  first (never-met words count as oldest, in random order). Each word shows its
 *  next picture each time it comes round, so a word with four photos cycles through
 *  all four over successive sessions instead of always leading with one. */
private fun makeMix(c: ReadingContent, style: Settings.PictureStyle, size: Int): List<PicCard> {
    val all = makePool(c, null, style, c.pictureWords)
    val byWord = all.groupBy { it.word }
    val decks = c.pictureCategories
    // Freshest-first queue within each deck, then deal round-robin across decks.
    val queues: List<ArrayDeque<String>> = decks.map { d ->
        ArrayDeque(
            c.words(inDeck = d).map { it.word }.filter { byWord[it] != null }
                .dealt("mix.deck").sortedBy { MixMemory.last(it) }
        )
    }
    val picked = mutableListOf<String>()
    val deckOrder = queues.indices.sortedBy { MixMemory.last(queues[it].firstOrNull() ?: "") }
    while (picked.size < size && queues.any { it.isNotEmpty() }) {
        for (q in deckOrder) {
            if (queues[q].isNotEmpty() && picked.size < size) picked += queues[q].removeFirst()
        }
    }
    return picked.dealt("mix").mapNotNull { w ->
        val cards = byWord[w]
        if (cards.isNullOrEmpty()) null else cards[MixMemory.nextVariant(w) % cards.size]
    }
}

/** Ids are assigned by walking the content in order, so a card's number is the same
 *  on every launch and every device no matter how the deck is shuffled. */
private fun makePool(
    c: ReadingContent, deck: String?, style: Settings.PictureStyle,
    override: List<ReadingContent.PictureWord>? = null,
): List<PicCard> {
    val words = override ?: deck?.let { c.words(inDeck = it) } ?: c.pictureWords
    // Ids stay tied to overall content order, so a number means the same card
    // whichever deck it was met in.
    val photoId = HashMap<String, Int>()
    val drawId = HashMap<String, Int>()
    var pn = 0
    var dn = 0
    for (p in c.pictureWords) {
        photoId[p.word] = pn; pn += Pictures.photoCount(p.word)
        drawId[p.word] = dn; dn += p.images.size
    }
    val cards = mutableListOf<PicCard>()
    for (p in words) {
        if (style != Settings.PictureStyle.DRAWINGS) {
            for (v in 0 until Pictures.photoCount(p.word)) {
                cards += PicCard(p.word, v, CardIds.photos + (photoId[p.word] ?: 0) + v, drawing = false)
            }
        }
        if (style != Settings.PictureStyle.PHOTOS) {
            for (v in p.images.indices) {
                cards += PicCard(p.word, v, CardIds.drawings + (drawId[p.word] ?: 0) + v, drawing = true)
            }
        }
    }
    // Dealt in rounds so every word appears once before any word appears twice.
    val byWord = cards.groupBy { it.word }
    val deepest = byWord.values.maxOfOrNull { it.size } ?: 1
    val out = mutableListOf<PicCard>()
    for (r in 0 until deepest) {
        out += byWord.values.mapNotNull { it.getOrNull(r) }.dealt("pictures.round")
    }
    return out
}

/** When each picture word was last shown in Mix, and which of its pictures comes
 *  next. Device-wide rather than per child: it only decides what is fresh. Same keys
 *  as iOS; the dictionaries are stored as JSON. */
object MixMemory {
    private const val SEEN_KEY = "sound-it-out.mix.seen"
    private const val VARIANT_KEY = "sound-it-out.mix.variant"
    private var store: KeyValueStore? = null
    private val seenSer = MapSerializer(String.serializer(), Double.serializer())
    private val variantSer = MapSerializer(String.serializer(), Int.serializer())

    fun attach(context: Context) { if (store == null) store = PrefsStore(context.applicationContext) }

    private fun seen(): Map<String, Double> =
        store?.getString(SEEN_KEY)?.let { runCatching { ReadingContent.json.decodeFromString(seenSer, it) }.getOrNull() }
            ?: emptyMap()

    fun last(word: String): Double = seen()[word] ?: 0.0

    fun saw(word: String) {
        val d = seen().toMutableMap()
        d[word] = System.currentTimeMillis() / 1000.0
        store?.putString(SEEN_KEY, ReadingContent.json.encodeToString(seenSer, d))
    }

    /** Returns this word's picture index for now, and moves it on for next time. */
    fun nextVariant(word: String): Int {
        val d = (store?.getString(VARIANT_KEY)
            ?.let { runCatching { ReadingContent.json.decodeFromString(variantSer, it) }.getOrNull() }
            ?: emptyMap()).toMutableMap()
        val n = d[word] ?: 0
        d[word] = n + 1
        store?.putString(VARIANT_KEY, ReadingContent.json.encodeToString(variantSer, d))
        return n
    }
}
