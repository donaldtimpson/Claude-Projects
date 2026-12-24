package com.timpson.sounditout.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.PhotoCredit
import com.timpson.sounditout.ui.Pictures
import com.timpson.sounditout.ui.theme.Theme
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.andika

// Port of PhotoCreditsView (Views/PhotoCreditsView.swift).
// One row per bundled photograph. CC BY obliges us to name the photographer, and
// naming them properly is the price of the pictures being free.
@Composable
fun PhotoCreditsScreen() {
    val credits = PhotoCredit.all
    TitledPage(
        title = "Photographers",
        ground = { Box(Modifier.fillMaxSize().background(Theme.ground)) },
        titleColor = Skin.live.onSky,   // NavInk: every bar title is the world's onSky ink
    ) {
        val list = androidx.compose.foundation.lazy.rememberLazyListState()
        ReportBarScroll { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0 }
        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp, top = 20.dp + barTopPadding()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    "Every picture in Look and Say was taken by someone who chose to share it. Thank you.",
                    style = andika(15), color = Theme.inkSoft, modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            items(credits, key = { it.asset }) { c ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                    val photo = remember(c.asset) { Pictures.photo(c.asset) }
                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(8.dp))) {
                        if (photo != null) Image(photo, c.word, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(c.word, style = andika(16, bold = true), color = Theme.ink)
                        Text(c.creator, style = andika(13), color = Theme.inkSoft)
                        Text(c.licenseName, style = andika(11), color = Theme.go)
                    }
                }
            }
        }
    }
}
