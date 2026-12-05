package com.timpson.sounditout.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.nav.Route
import com.timpson.sounditout.ui.BackChevron
import com.timpson.sounditout.ui.LocalNav
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.AppGround
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.Theme
import com.timpson.sounditout.ui.theme.andika
import com.timpson.sounditout.ui.theme.hex
import com.timpson.sounditout.ui.theme.softShadow

// Port of Views/BooksView.swift: BooksView (the shelf). BookReader is in BookReaderScreen.kt.
//
// The payoff of decoding: a whole little book. Sentences on cards are practice; a
// book is a milestone a child and a grown-up share — a cover, a few pages that
// make a story, and THE END. Every word is decodable at the book's level (checked
// by tools/phonics.py), so a child who has done that level can read it alone.
//
// Tapping a word is help: it is sounded out (or said). The page is never read
// aloud for them. At the end, one question answered by picture — the first check
// in the app that the child understood what they read, not just said it.

/** BookReader.tints: one colour per book level. */
internal val BookTints: List<Long> = listOf(0xD9646E, 0x3E8FA8, 0x6FA368, 0xE0A038, 0x2E7D6E, 0x7A5EA8, 0xC98A3E, 0x4E7FBF)

internal fun bookTint(b: ReadingContent.Book): Color = hex(BookTints[Math.floorMod(b.level - 1, BookTints.size)])

@Composable
fun BooksScreen() {
    val nav = LocalNav.current
    val books = ReadingContent.shared.books ?: emptyList()
    Box(Modifier.fillMaxSize()) {
        AppGround()
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            // The inline navigation bar: back, and the title in the middle.
            Box(Modifier.fillMaxWidth().height(54.dp)) {
                BackChevron(Modifier.align(Alignment.CenterStart).padding(start = 10.dp))
                Text(
                    "Little Books", style = andika(17, bold = true), color = Skin.live.onSky,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(books, key = { it.title }) { b ->
                    Cover(b, Modifier.plainButton(b.title) { nav.go(Route.BookReader(b.title)) })
                }
            }
        }
    }
}

@Composable
private fun Cover(b: ReadingContent.Book, modifier: Modifier) {
    val read = b.title in LocalProgress.current.books
    val tint = bookTint(b)
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier
            .softShadow(Color.Black.copy(alpha = 0.07f), 5.dp, 3.dp, cornerRadius = 18.dp)
            .clip(shape)
            .background(Skin.live.card),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier.fillMaxWidth().height(104.dp)
                    .clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(b.cover, style = emoji(64f))
            }
            Box(Modifier.heightIn(min = 40.dp), contentAlignment = Alignment.Center) {
                Text(
                    b.title, style = andika(15, bold = true), color = Skin.live.cardInk,
                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(b.level) { Box(Modifier.size(6.dp).background(tint, CircleShape)) }
                if (read) Icon(Icons.Rounded.CheckCircle, null, tint = Theme.go, modifier = Modifier.size(15.dp))
            }
        }
        // A spine, so it reads as a book rather than a tile.
        Box(Modifier.matchParentSize()) {
            Box(Modifier.width(6.dp).fillMaxHeight().background(tint))
        }
    }
}
