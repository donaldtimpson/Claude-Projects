package com.timpsonlyceum.ludus.album

import com.timpsonlyceum.ludus.core.ludusSafeInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusEconomy
import com.timpsonlyceum.ludus.core.LudusImage
import com.timpsonlyceum.ludus.core.LudusProfiles
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luCinzel
import com.timpsonlyceum.ludus.core.luGaramond
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.villa.Fr
import com.timpsonlyceum.ludus.villa.LocalCoverStill
import com.timpsonlyceum.ludus.villa.WingState
import com.timpsonlyceum.ludus.villa.wingRoom
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// MARK: - The Album screen (AlbumView.swift)
//
// Home: the market stall (three cards, hold to buy), cards waiting to turn gold, a polish round when
// cards have tarnished, then the pages — each shown by its cover room — the Wonders and the Prizes.
// A page: its cover (furnishing itself as the page gilds) over a grid of its 24 cards.
// Opened from the home bar's coin corner.

sealed interface AlbumRoute {
    data object Home : AlbumRoute
    data class Page(val id: String) : AlbumRoute
    data object Prizes : AlbumRoute
}

@Composable
fun AlbumView(onClose: () -> Unit) {
    val book = remember { AlbumBook() }
    var route by remember {
        mutableStateOf(LudusDebug.env("LUDUS_ALBUM_PAGE")?.let { p ->
            if (p == "prizes") AlbumRoute.Prizes else if (AlbumData.page(p) != null) AlbumRoute.Page(p) else AlbumRoute.Home
        } ?: AlbumRoute.Home)
    }
    var recall by remember {
        mutableStateOf(LudusDebug.env("LUDUS_RECALL")?.let { AlbumData.card(it) }?.let { c ->
            val polish = LudusDebug.has("LUDUS_RECALL_POLISH")
            RecallRequest(listOf(c), polish = polish, justBought = !polish, gift = LudusDebug.has("LUDUS_RECALL_GIFT"))
        })
    }
    // LUDUS_ZOOM=<card id> (debug): open with that card zoomed over the page (page at the top).
    var zoom by remember { mutableStateOf<AlbumCard?>(LudusDebug.env("LUDUS_ZOOM")?.let { AlbumData.card(it) }) }

    fun go(r: AlbumRoute) {
        Sfx.play(SfxKind.whoosh)
        AlbumVoice.stop()
        route = r
    }

    AlbumHideStatusBar()
    LaunchedEffect(Unit) {
        book.refresh()
        // a laurel's gift not yet seen: the album opens on its reveal
        val gifts = book.pendingGifts
        if (gifts.isNotEmpty() && recall == null) {
            book.giftsShown()
            delay(350)
            recall = RecallRequest(gifts, gift = true)
        }
    }
    DisposableEffect(Unit) { onDispose { AlbumVoice.stop() } }
    BackHandler(enabled = route != AlbumRoute.Home) { go(AlbumRoute.Home) }

    // The album under a card's question is recorded so the question's veil can blur it (iOS's material).
    val glass = remember { com.timpsonlyceum.ludus.core.Backdrop() }
    // On a phone the album lays out on the iPhone's safe area, as the games and the home map do
    // (ArcadeSafeArea): the album hides the status bar but iOS keeps its 62-pt room, so headers,
    // the card sheets and the grown-up sheets sit where they do on the iPhone. Opened over a game
    // it already has the game's floor; opened from the map it had only Android's shorter bar.
    val phone = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600
    val inherited = com.timpsonlyceum.ludus.core.LocalSafeFloor.current
    val floor = remember(phone, inherited) {
        inherited ?: if (phone) androidx.compose.foundation.layout.WindowInsets(top = com.timpsonlyceum.ludus.core.ArcadeSafeArea.TOP.dp,
            bottom = com.timpsonlyceum.ludus.core.ArcadeSafeArea.BOTTOM.dp) else null
    }
    androidx.compose.runtime.CompositionLocalProvider(com.timpsonlyceum.ludus.core.LocalBackdrop provides glass,
        com.timpsonlyceum.ludus.core.LocalSafeFloor provides floor) {
    Box(Modifier.fillMaxSize()) {
        com.timpsonlyceum.ludus.core.BackdropSource(glass, 0, Modifier.fillMaxSize()) {
        AlbumBackdrop()
        AnimatedContent(route, transitionSpec = { fadeIn(easeOut(0.22)) togetherWith fadeOut(easeOut(0.22)) }, label = "albumRoute") { r ->
            when (r) {
                AlbumRoute.Home -> AlbumHome(book, onClose, ::go) { recall = it }
                is AlbumRoute.Page -> AlbumData.page(r.id)?.let { page ->
                    AlbumPageView(book, page, onBack = { go(AlbumRoute.Home) }, recall = { recall = it }, zoom = { zoom = it })
                }
                AlbumRoute.Prizes -> PrizeBoard(book) { go(AlbumRoute.Home) }
            }
        }
        }
        var lastZoom by remember { mutableStateOf<AlbumCard?>(null) }
        if (zoom != null) lastZoom = zoom
        AnimatedVisibility(zoom != null, enter = fadeIn(easeOut(0.2)), exit = fadeOut(easeOut(0.2))) {
            lastZoom?.let { z -> CardZoom(z, book.look(z.id)) { zoom = null } }
        }
        var lastRecall by remember { mutableStateOf<RecallRequest?>(null) }
        if (recall != null) lastRecall = recall
        AnimatedVisibility(recall != null, enter = fadeIn(easeOut(0.25)), exit = fadeOut(easeOut(0.25))) {
            lastRecall?.let { r -> androidx.compose.runtime.key(r.id) { RecallView(book, r) { recall = null } } }
        }
    }
    }
}

// MARK: - Home

@Composable
private fun AlbumHome(book: AlbumBook, onClose: () -> Unit, open: (AlbumRoute) -> Unit, recall: (RecallRequest) -> Unit) {
    val prizes = PrizeBook.shared
    val name = LudusProfiles.current?.name
    val title = if (!name.isNullOrEmpty()) "$name's Album" else "My Album"

    LaunchedEffect(Unit) {
        prizes.reload()
        if (!book.introHeard) {
            book.heardIntro()
            AlbumVoice.say("This is your album! Hold a card at the market stall to buy it. Then answer its question to make it gold.")
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val gw = maxWidth.value
        val gh = maxHeight.value
        val wide = gw > gh && gw >= 900
        Column(Modifier.fillMaxSize().windowInsetsPadding(ludusSafeInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {   // the scrolls run on under the gesture bar (iOS)
            AlbumHeader(title, "Cards to collect and make gold", silver = book.denarii, onBack = onClose)
            if (wide) {
                // A sideways tablet: the stall and what's waiting on the left, the pages on the right.
                Row(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.Top) {
                    Column(Modifier.width((gw * 0.44f).dp).verticalScroll(rememberScrollState()).windowInsetsPadding(ludusSafeInsets.only(WindowInsetsSides.Bottom)).padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        MarketStall(book, recall, cardWidth = min(150f, (gw * 0.44f - 60) / 3))
                        if (book.goal != null) EconomyGoalView(dark = false)
                        Waiting(book, recall)
                        Polish(book, recall)
                        Spacer(Modifier.height(20.dp))
                    }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).windowInsetsPadding(ludusSafeInsets.only(WindowInsetsSides.Bottom)).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        PagesGrid(book, 3, open)
                        Row(Modifier.fillMaxWidth().height(170.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            WondersTile(book, Modifier.weight(1f), open)
                            PrizesTile(prizes, Modifier.weight(1f), open)
                        }
                        Spacer(Modifier.height(20.dp))
                    }
                }
            } else {
                Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).windowInsetsPadding(ludusSafeInsets.only(WindowInsetsSides.Bottom)), contentAlignment = Alignment.TopCenter) {
                    Column(Modifier.widthIn(max = 680.dp).fillMaxWidth().padding(horizontal = 16.dp).padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        MarketStall(book, recall)
                        if (book.goal != null) EconomyGoalView(dark = false)
                        Waiting(book, recall)
                        Polish(book, recall)
                        PagesGrid(book, 2, open)
                        Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            WondersTile(book, Modifier.weight(1f), open)
                            PrizesTile(prizes, Modifier.weight(1f), open)
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }
}

/** Grey cards that can be answered now. */
@Composable
private fun Waiting(book: AlbumBook, recall: (RecallRequest) -> Unit) {
    val ready = book.greyCards.filter { book.canTry(it.id) }
    if (ready.isEmpty()) return
    Row(
        Modifier.fillMaxWidth()
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { recall(RecallRequest(listOf(ready[0]))) }
            .testTag("album.waiting")
            .drawBehind {
                val r = CornerRadius(14.dp.toPx())
                drawRoundRect(Fr.parchment, cornerRadius = r)
                val sw = 1.5.dp.toPx()
                drawRoundRect(Fr.gold, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), CornerRadius(14.dp.toPx() - sw / 2), style = Stroke(sw))
            }
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(66.dp, 58.dp), contentAlignment = Alignment.Center) {
            for ((i, c) in ready.take(3).withIndex().reversed()) {
                AlbumCardView(c, CardLook.grey, Modifier.offset(x = (i * 9).dp).graphicsLayer { rotationZ = i * 8f - 8f }, width = 38f)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            LuText(if (ready.size == 1) "1 card is waiting to turn gold" else "${ready.size} cards are waiting to turn gold",
                luCinzel(14f, bold = true), Fr.ink)
            LuText("Tap to answer its question", luGaramond(14f, semibold = true), Fr.ink.opacity(0.7f))
        }
        Spacer(Modifier.width(0.dp))   // iOS's Spacer(minLength: 0): one more spaced gap
        Symbol("chevron.right", 15f, Fr.frame, weight = FontWeight.Bold)
    }
}

/** Tarnished cards: a gentle polishing round (5 at most), a few coins for it. */
@Composable
private fun Polish(book: AlbumBook, recall: (RecallRequest) -> Unit) {
    val dull = book.tarnished
    if (dull.isEmpty()) return
    Row(
        Modifier.fillMaxWidth()
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { recall(RecallRequest(dull.shuffled().take(5), polish = true)) }
            .testTag("album.polish")
            .drawBehind {
                val r = CornerRadius(14.dp.toPx())
                drawRoundRect(colorHex(0x6a4c1e), cornerRadius = r)
                val sw = 1.dp.toPx()
                drawRoundRect(Fr.gold.opacity(0.7f), Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), CornerRadius(14.dp.toPx() - sw / 2), style = Stroke(sw))
            }
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Symbol("sparkles", 22f, colorHex(0xfff0a8), weight = FontWeight.Bold)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            LuText("Polish ${min(5, dull.size)} card${if (dull.size == 1) "" else "s"}", luCinzel(15f, bold = true), Fr.parchment)
            LuText("Some gold has gone dull. One right answer makes it shine — 2 silver each.", luGaramond(13f, semibold = true), Fr.parchment.opacity(0.8f))
        }
        Spacer(Modifier.width(0.dp))   // iOS's Spacer(minLength: 0): one more spaced gap
    }
}

@Composable
private fun PagesGrid(book: AlbumBook, columns: Int, open: (AlbumRoute) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LuText("PAGES", luCinzel(13f, bold = true).tracking(2f), Fr.gold)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for (row in AlbumData.silverPages.chunked(columns)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (p in row) Box(Modifier.weight(1f).albumPress { open(AlbumRoute.Page(p.id)) }.testTag("album.page.${p.id}")) { PageTile(book, p) }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun WondersTile(book: AlbumBook, modifier: Modifier, open: (AlbumRoute) -> Unit) {
    Box(
        modifier.fillMaxSize()
            .albumPress { AlbumData.wonders?.let { open(AlbumRoute.Page(it.id)) } }
            .testTag("album.wonders")
            .clip(RoundedCornerShape(12.dp))
            .drawWithContent {
                drawContent()
                val sw = 2.dp.toPx()
                drawRoundRect(Fr.gold, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), CornerRadius(12.dp.toPx() - sw / 2), style = Stroke(sw))
            },
    ) {
        WondersHall(book, compact = true)
        Box(Modifier.fillMaxSize().drawBehind {
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.opacity(0.7f)), size.height / 2, size.height),
                Offset(0f, size.height / 2), Size(size.width, size.height / 2))
        })
        Column(Modifier.align(Alignment.BottomStart).padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            LuText("WONDERS", luCinzel(15f, bold = true).tracking(1f), colorHex(0xffe9a8))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                LudusImage("CoinGold", Modifier.size(14.dp))
                LuText("Bought with gold · ${book.ownedCount("wonders")}/12", luGaramond(13f, semibold = true), Fr.parchment.opacity(0.85f), maxLines = 1)
            }
        }
    }
}

@Composable
private fun PrizesTile(prizes: PrizeBook, modifier: Modifier, open: (AlbumRoute) -> Unit) {
    Box(modifier.fillMaxSize().albumPress { open(AlbumRoute.Prizes) }.testTag("album.prizes")) {
        Box(
            Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))
                .drawBehind { drawRect(Brush.verticalGradient(listOf(colorHex(0x5a2a1c), colorHex(0x2c1810)))) }
                .drawWithContent {
                    drawContent()
                    val sw = 2.dp.toPx()
                    drawRoundRect(Fr.gold, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), CornerRadius(12.dp.toPx() - sw / 2), style = Stroke(sw))
                },
            contentAlignment = Alignment.Center,
        ) {
            Arca(0.6, Modifier.offset(40.dp, (-42).dp).size(84.dp, 62.dp))
            LuText("🎁", sysFont(30f), modifier = Modifier.offset((-34).dp, (-50).dp))
            Column(Modifier.align(Alignment.BottomStart).padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                LuText("PRIZES", luCinzel(15f, bold = true).tracking(1f), colorHex(0xffe9a8))
                LuText(if (prizes.prizes.isEmpty()) "Ask a grown-up" else "${prizes.prizes.size} to choose from",
                    luGaramond(13f, semibold = true), Fr.parchment.opacity(0.85f), maxLines = 1)
            }
        }
        if (prizes.pending.isNotEmpty()) {
            Box(Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp).size(22.dp).drawBehind { drawCircle(colorHex(0xc0392b)) },
                contentAlignment = Alignment.Center) {
                LuText("${prizes.pending.size}", TextStyle(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold), Color.White)
            }
        }
    }
}

// MARK: - A page's tile on the home grid (its cover, its progress)

@Composable
private fun PageTile(book: AlbumBook, page: AlbumPage) {
    val n = AlbumData.cards(page.id).size
    val gilded = book.gildedCount(page.id)
    val owned = book.ownedCount(page.id)
    val complete = gilded == n
    Box(
        Modifier.fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = "${page.title}: $gilded gold cards, ${owned - gilded} gray, of $n" }
            .dropShadow(RoundedCornerShape(12.dp), Color.Black.opacity(0.3f), 5.dp, y = 3.dp)
            // iOS clips the whole tile (room, parchment, seal) to its rounded card
            .clip(RoundedCornerShape(12.dp)),
    ) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))) {
            // the room drawn full-width (its own 400 × 450 shape), cropped to the furnished lower part
            BoxWithConstraints(Modifier.fillMaxWidth().height(150.dp).clipToBounds()) {
                val w = maxWidth.value
                Box(Modifier.fillMaxWidth()
                    .layout { m, c ->
                        // the room is taller than its 150-pt window: lay it out at full height, bottom-aligned
                        val p = m.measure(Constraints.fixed(c.maxWidth, (w * 450 / 400 * density).toInt()))
                        layout(c.maxWidth, (150 * density).toInt()) { p.place(0, (150 * density).toInt() - p.height) }
                    }) {
                    CompositionLocalProvider(LocalCoverStill provides true) { PageCover(page, gilded, n) }
                }
            }
            Column(Modifier.fillMaxWidth().background(Fr.parchment).padding(start = 9.dp, end = 9.dp, top = 7.dp, bottom = 9.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LuText(page.title, luCinzel(14f, bold = true), Fr.ink, Modifier.padding(start = 38.dp), maxLines = 1, minimumScaleFactor = 0.7f)
                CardStrip(book, page.id)
            }
        }
        // the world's seal from the map, riding on the seam between room and parchment
        page.place?.key?.let { key ->
            Shadowed(Color.Black.opacity(0.35f), 2f, y = 1f, modifier = Modifier.offset(x = 2.dp, y = (150 - 18).dp)) {
                LudusImage("Seal$key", Modifier.size(42.dp), contentScale = ContentScale.Fit)
            }
        }
        // the gold rim on the tile's own size (the old parent-size helper measured 0 high in the
        // grid, so the rim was a single line across the top)
        Box(Modifier.matchParentSize().drawBehind {
            val sw = (if (complete) 2.5f else 1.5f).dp.toPx()
            drawRoundRect(Fr.gold.opacity(if (complete) 1f else 0.6f), Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw),
                CornerRadius(12.dp.toPx() - sw / 2), style = Stroke(sw))
        })
        if (complete) {
            Box(Modifier.align(Alignment.TopEnd).padding(6.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(20.dp).drawBehind { drawCircle(Fr.frameDeep) })
                Symbol("checkmark.seal.fill", 22f, Fr.gold)
            }
        }
    }
}

/** A page's progress as a picture: one tiny card per slot — gold, silver (bought, still to answer) or
 *  an empty outline — in two rows of twelve. */
@Composable
fun CardStrip(book: AlbumBook, page: String) {
    val looks = AlbumData.cards(page).map { book.look(it.id) }
    // gold first, then silver, then the empty slots: it reads as a filling bar
    val order = looks.filter { it == CardLook.gold || it == CardLook.tarnished } + looks.filter { it == CardLook.grey } + looks.filter { it == CardLook.empty }
    val perRow = (order.size + 1) / 2
    Canvas(Modifier.fillMaxWidth().height(34.dp)) {
        val k = density
        val gap = 2f
        val gw = size.width / k
        val w = min((gw - gap * (perRow - 1)) / max(1, perRow), (34f - 3) / 2 / 1.35f)
        val r = 1.8f * k
        for (row in 0 until 2) for (i in 0 until perRow) {
            val idx = row * perRow + i
            if (idx >= order.size) continue
            val o = Offset(i * (w + gap) * k, row * (w * 1.35f + 3) * k)
            val sz = Size(w * k, w * 1.35f * k)
            when (order[idx]) {
                CardLook.gold, CardLook.tarnished -> {
                    drawRoundRect(Brush.linearGradient(listOf(colorHex(0xfff0b0), colorHex(0xe6b43c), colorHex(0xb07a1c)), o, o + Offset(sz.width, sz.height)), o, sz, CornerRadius(r))
                    drawRoundRect(colorHex(0x8a5a14), o, sz, CornerRadius(r), style = Stroke(0.6f * k))
                }
                CardLook.grey, CardLook.fresh -> {
                    drawRoundRect(Brush.linearGradient(listOf(colorHex(0xf4f5f7), colorHex(0x9aa0a8)), o, o + Offset(sz.width, sz.height)), o, sz, CornerRadius(r))
                    drawRoundRect(colorHex(0x5a6068), o, sz, CornerRadius(r), style = Stroke(0.6f * k))
                }
                CardLook.empty -> {
                    val lw = 0.8f * k
                    drawRoundRect(Fr.ink.opacity(0.3f), o + Offset(lw / 2, lw / 2), Size(sz.width - lw, sz.height - lw), CornerRadius(r - lw / 2),
                        style = Stroke(lw, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(2f * k, 1.5f * k))))
                }
            }
        }
    }
}

/** A page's cover: its room with a share of the furnishings (by gilded cards), or the Wonders hall. */
@Composable
fun PageCover(page: AlbumPage, gilded: Int, total: Int, state: WingState? = null) {
    if (page.gold) {
        WondersHall(null, compact = false)
    } else {
        val wing = page.wing ?: return
        val f = gilded.toDouble() / max(1, total)
        val s = if (state != null) WingState(owned = wing.furnished(f), justBought = state.justBought, poke = state.poke, onTap = state.onTap)
            else WingState(owned = wing.furnished(f))
        wingRoom(wing, s, gilded = gilded >= total && total > 0)
    }
}

/** The Wonders page cover: twelve silhouettes on a night skyline — gold once that wonder is yours. */
@Composable
fun WondersHall(book: AlbumBook?, compact: Boolean = false, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        val cards = AlbumData.cards("wonders")
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(colorHex(0x120c2e), colorHex(0x2c2160), colorHex(0x6a3f5a))))
            for (i in 0 until 24) {
                drawCircle(Color.White.opacity(0.5f + 0.5f * ((i * 37) % 7) / 7f), 1f * density,
                    Offset(size.width * ((i * 53) % 97) / 97f, size.height * 0.55f * ((i * 29) % 89) / 89f))
            }
            drawRect(colorHex(0x0c0820), Offset(0f, size.height * 0.96f), Size(size.width, size.height * 0.04f))
        }
        if (!compact) LuText("MIRACULA", luCinzel(w * 0.06f, bold = true).tracking(4f), colorHex(0xffe9a8).opacity(0.85f),
            Modifier.position(w / 2, h * 0.14f), maxLines = 1)
        // two rows of six along the horizon
        for ((i, c) in cards.withIndex()) {
            val row = i / 6
            val col = i % 6
            val size = w / (if (compact) 5.2f else 5.6f)
            val have = book?.let { it.look(c.id) == CardLook.gold || it.look(c.id) == CardLook.tarnished } ?: false
            val owned = book?.owns(c.id) ?: false
            WonderArt(c.art.drop(2), Modifier.position(w * (col + 0.5f) / 6, h - size * (if (row == 0) (if (compact) 1.25f else 1.5f) else 0.55f))
                .size(size.dp).graphicsLayer { alpha = if (have) 1f else (if (owned) 0.75f else 0.9f) }, dark = !have)
        }
        // (the horizon strip is drawn over the silhouettes' feet, as the ZStack's last layer)
        Canvas(Modifier.fillMaxSize()) { drawRect(colorHex(0x0c0820), Offset(0f, size.height * 0.96f), Size(size.width, size.height * 0.04f)) }
    }
}

// MARK: - The market stall

@Composable
private fun MarketStall(book: AlbumBook, recall: (RecallRequest) -> Unit, cardWidth: Float = 104f) {
    var wanting by remember { mutableStateOf<String?>(null) }
    var popped by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        // LUDUS_STALL_WANT=1: the first card out of reach shows its "save for this" bubble (screenshots).
        if (LudusDebug.has("LUDUS_STALL_WANT")) wanting = book.stallCards.firstOrNull { !book.canAfford(it) }?.id
    }

    fun tap(c: AlbumCard, sold: Boolean) {
        if (sold) {
            if (book.look(c.id) == CardLook.grey && book.canTry(c.id)) recall(RecallRequest(listOf(c)))
            else AlbumVoice.say("${c.name}. It's yours!")
            return
        }
        popped = c.id
        Main.after(0.25) { if (popped == c.id) popped = null }
        if (book.canAfford(c)) {
            wanting = null
            AlbumVoice.say("${c.name}. ${LudusEconomy.silver(c.price)}. Hold the card to buy it.")
        } else {
            wanting = c.id
            val n = book.need(c)
            AlbumVoice.say(if (book.goal == c.id) "${c.name}. You're saving for it: ${LudusEconomy.silver(n)} to go!"
                else "${c.name}. You need ${LudusEconomy.silver(n)} more. Want to save for it?")
        }
    }

    fun buy(c: AlbumCard) {
        if (!book.buy(c)) return
        Sfx.play(SfxKind.coin); Haptics.success()
        Main.after(0.15) { Sfx.play(SfxKind.sparkle) }
        popped = c.id; wanting = null
        Main.after(0.7) {
            popped = null
            recall(RecallRequest(listOf(c), justBought = true))
        }
    }

    Column(Modifier.fillMaxWidth().dropShadow(RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp), Color.Black.opacity(0.35f), 8.dp, y = 4.dp)) {
        Awning(Modifier.fillMaxWidth().height(30.dp))
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp))
                .drawBehind {
                    drawRect(Brush.verticalGradient(listOf(colorHex(0x6e4a2c), colorHex(0x4a2f1a))))
                    val b = 10.dp.toPx()
                    val s = 3.dp.toPx()
                    drawRect(colorHex(0x8a5e36), Offset(0f, size.height - b - s), Size(size.width, b))
                    drawRect(Color.Black.opacity(0.25f), Offset(0f, size.height - s), Size(size.width, s))
                }
                .padding(start = 10.dp, end = 10.dp, top = 14.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                for (id in book.save.stall) {
                    val c = AlbumData.card(id) ?: continue
                    Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) { StallSlot(book, c, cardWidth, popped == c.id, ::tap, ::buy) }
                }
                if (book.save.stall.isEmpty()) {
                    LuText("You have every card! New pages are coming.", luGaramond(16f, semibold = true), Fr.parchment,
                        Modifier.weight(1f).padding(vertical = 30.dp), align = TextAlign.Center)
                }
            }
            // Under the stall: the card the child wants but can't afford yet, and "Save for this".
            val wc = wanting?.let { AlbumData.card(it) }
            AnimatedVisibility(wc != null && !book.owns(wc.id) && !book.canAfford(wc),
                enter = fadeIn() + scaleIn(swiftSpring(0.3, 0.75), 0.85f), exit = fadeOut() + scaleOut(targetScale = 0.85f)) {
                var last by remember { mutableStateOf(wc) }
                if (wc != null) last = wc
                last?.let { c ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        LuText(c.name, luCinzel(14f, bold = true), colorHex(0xffe9a8))
                        SaveForThis(saving = book.goal == c.id, need = book.need(c)) {
                            book.setGoal(c.id)
                            Sfx.play(SfxKind.sparkle)
                            AlbumVoice.say("Saving for ${c.name}! You'll see how close you are after every game.")
                        }
                    }
                }
            }
            LuText("Hold a card to buy it · new cards after every game", luGaramond(14f, semibold = true), Fr.parchment.opacity(0.8f), align = TextAlign.Center)
        }
    }
}

@Composable
private fun StallSlot(book: AlbumBook, c: AlbumCard, cardWidth: Float, popped: Boolean, tap: (AlbumCard, Boolean) -> Unit, buy: (AlbumCard) -> Unit) {
    val sold = book.owns(c.id)
    val afford = book.canAfford(c)
    val saving = book.goal == c.id
    val pop by animateFloatAsState(if (popped) 1.12f else 1f, swiftSpring(0.3, 0.6), label = "pop")
    HoldToAct(enabled = afford && !sold, onTap = { tap(c, sold) }, onHold = { buy(c) }, modifier = Modifier.testTag("stall.${c.id}")) { prog ->
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                AlbumCardView(c, if (sold) CardLook.grey else CardLook.fresh, Modifier.graphicsLayer { scaleX = pop; scaleY = pop },
                    width = cardWidth, saving = saving && !sold, sold = sold)
                if (popped) SparkleBurst()
            }
            if (!sold) PriceTag(c.price, afford = afford, progress = prog)
            else Box(Modifier.height(34.dp), contentAlignment = Alignment.Center) { LuText("Yours!", luCinzel(14f, bold = true), colorHex(0xffe9a8)) }
        }
    }
}

/** The stall's striped awning with a scalloped edge. */
@Composable
private fun Awning(modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.TopCenter) {
        val w = maxWidth.value
        val h = maxHeight.value
        val n = max(6, (w / 34).toInt())
        Canvas(Modifier.fillMaxSize()) {
            val k = density
            val sw = size.width / n
            val red = colorHex(0xb8382a)
            val cream = colorHex(0xf3e3bf)
            for (i in 0 until n) drawRect(if (i % 2 == 0) red else cream, Offset(i * sw, 0f), Size(sw, h * 0.62f * k))
            // the scallops: circles sitting at the bottom of a band from 0.24h to h, clipped to it
            clipRect(0f, h * 0.24f * k, size.width, size.height) {
                for (i in 0 until n) drawCircle(if (i % 2 == 0) red else cream, sw / 2, Offset(i * sw + sw / 2, size.height - sw / 2))
            }
            drawRect(colorHex(0x5e3a1e), Offset.Zero, Size(size.width, 5 * k))
        }
        LuText("MERCATUS · MARKET STALL", luCinzel(11f, bold = true).tracking(1.6f), colorHex(0x5e3a1e),
            Modifier.offset(y = (h * 0.08f).dp)
                .drawBehind {
                    drawRoundRect(colorHex(0xf3e3bf), cornerRadius = CornerRadius(size.height / 2))
                    val s = 1.5.dp.toPx()
                    drawRoundRect(colorHex(0x5e3a1e), Offset(s / 2, s / 2), Size(size.width - s, size.height - s), CornerRadius((size.height - s) / 2), style = Stroke(s))
                }
                .padding(horizontal = 10.dp, vertical = 2.dp), maxLines = 1)
    }
}

// MARK: - A page

@Composable
private fun AlbumPageView(book: AlbumBook, page: AlbumPage, onBack: () -> Unit, recall: (RecallRequest) -> Unit, zoom: (AlbumCard) -> Unit) {
    val cards = AlbumData.cards(page.id)
    val gilded = book.gildedCount(page.id)
    var poke by remember { mutableStateOf<String?>(null) }
    var gridW by remember { mutableFloatStateOf(358f) }

    LaunchedEffect(Unit) {
        AlbumVoice.say(if (page.gold) "Wonders of the World. These cards cost gold coins, from laurels."
            else "${page.title}. $gilded of ${cards.size} cards are gold.")
    }

    @Composable
    fun cover(height: Float, modifier: Modifier = Modifier) {
        val wing = page.wing
        val shown = wing?.furnished(gilded.toDouble() / max(1, cards.size))?.size ?: 0
        val all = wing?.furnishings?.size ?: 0
        Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AlbumFrame(Modifier.fillMaxWidth().height((height + 12).dp)) {
                PageCover(page, gilded, cards.size, WingState(owned = emptySet(), poke = poke, onTap = { id ->
                    val item = wing?.furnishings?.firstOrNull { it.id == id } ?: return@WingState
                    Sfx.play(SfxKind.tick)
                    poke = id
                    Main.after(0.5) { if (poke == id) poke = null }
                    AlbumVoice.say("${item.name}. ${item.blurb}")
                }))
            }
            if (!page.gold) {
                LuText(if (gilded >= cards.size) "Page complete — the room is gilded!"
                    else (if (shown == 0) "Gild cards on this page to furnish the room." else "$shown of $all things in the room · gild more cards to fill it"),
                    luGaramond(14f, semibold = true), Fr.parchment.opacity(0.8f), align = TextAlign.Center)
            }
        }
    }

    @Composable
    fun grid(cols: Int) {
        val gap = 12f
        val cw = max(40f, floor((gridW - gap * (cols - 1)) / cols))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                for (row in cards.chunked(cols)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(gap.dp), verticalAlignment = Alignment.Top) {
                        for (c in row) Box(Modifier.width(cw.dp)) { Cell(book, c, cw, recall, zoom) }
                        repeat(cols - row.size) { Spacer(Modifier.width(cw.dp)) }
                    }
                }
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val gw = maxWidth.value
        val gh = maxHeight.value
        val wide = gw > gh && gw >= 900
        val dens = LocalDensity.current.density
        Column(Modifier.fillMaxSize().windowInsetsPadding(ludusSafeInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {   // the scrolls run on under the gesture bar (iOS)
            AlbumHeader(page.title, if (page.gold) "Bought with gold" else "$gilded of ${cards.size} cards gold",
                sealKey = page.place?.key, silver = if (page.gold) null else book.denarii, gold = if (page.gold) book.aurei else null, onBack = onBack)
            if (wide) {
                // A sideways tablet: the room large on the left, the cards beside it.
                Row(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.Top) {
                    cover(min(gh - 150, (gw * 0.42f) * 450 / 400), Modifier.width((gw * 0.42f).dp))
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).windowInsetsPadding(ludusSafeInsets.only(WindowInsetsSides.Bottom))
                        .onSizeChanged { gridW = it.width / dens }) {
                        Box(Modifier.padding(top = 4.dp)) { grid(5) }
                        Spacer(Modifier.height(30.dp))
                    }
                }
            } else {
                Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).windowInsetsPadding(ludusSafeInsets.only(WindowInsetsSides.Bottom)), contentAlignment = Alignment.TopCenter) {
                    Column(Modifier.widthIn(max = 680.dp).fillMaxWidth().padding(horizontal = 16.dp).padding(top = 4.dp)
                        .onSizeChanged { gridW = it.width / dens },
                        verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        cover(270f)
                        grid(if (gridW > 520) 5 else 3)
                        Spacer(Modifier.height(30.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun Cell(book: AlbumBook, c: AlbumCard, width: Float, recall: (RecallRequest) -> Unit, zoom: (AlbumCard) -> Unit) {
    val look = book.look(c.id)
    if (look == CardLook.empty) {
        if (c.gold) {
            val afford = book.canAfford(c)
            HoldToAct(enabled = afford, onTap = {
                AlbumVoice.say(if (book.canAfford(c)) "${c.name}. ${LudusEconomy.gold(c.price)}. Hold to buy it."
                    else "${c.name}. It costs ${LudusEconomy.gold(c.price)}. Gold comes from laurels in the games.")
            }, onHold = {
                if (book.buy(c)) {
                    Sfx.play(SfxKind.coin); Haptics.success(); Sfx.play(SfxKind.sparkle)
                    recall(RecallRequest(listOf(c), justBought = true))
                }
            }, modifier = Modifier.testTag("cell.${c.id}")) { prog ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptySlotView(c, width, showArt = true)
                    PriceTag(c.price, gold = true, afford = afford, progress = prog, modifier = Modifier.graphicsLayer { scaleX = 0.85f; scaleY = 0.85f })
                }
            }
        } else {
            EmptySlotView(c, width, modifier = Modifier.testTag("cell.${c.id}").clickable(remember { MutableInteractionSource() }, null) {
                Sfx.play(SfxKind.tick)
                AlbumVoice.say(if (book.save.stall.contains(c.id)) "This card is at the market stall right now!"
                    else "This space is waiting for a card. Look for it at the market stall — new cards come after every game.")
            })
        }
    } else {
        Column(Modifier.testTag("cell.${c.id}").clickable(remember { MutableInteractionSource() }, null) {
            Sfx.play(SfxKind.tick)
            when (look) {
                CardLook.grey -> if (book.canTry(c.id)) recall(RecallRequest(listOf(c))) else AlbumVoice.say("${c.name}. Play a game, then try this one again!")
                CardLook.tarnished -> recall(RecallRequest(listOf(c), polish = true))
                else -> zoom(c)
            }
        }) {
            Box(contentAlignment = Alignment.BottomCenter) {
                AlbumCardView(c, look, width = width)
                if (look == CardLook.grey && !book.canTry(c.id)) {
                    Box(Modifier.offset(y = (width * 0.1f).dp).drawBehind { drawCircle(Color.Black.opacity(0.55f)) }.padding(5.dp)) {
                        Symbol("hourglass", width * 0.16f, Color.White, weight = FontWeight.Bold)
                    }
                }
            }
            if (c.gold) Spacer(Modifier.height(44.dp))
        }
    }
}

// MARK: - A gold card, up close

@Composable
private fun CardZoom(card: AlbumCard, look: CardLook, onClose: () -> Unit) {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        AlbumVoice.say("${card.name}. ${card.fact}")
        shown.animateTo(1f, swiftSpring(0.45, 0.7))
    }
    BackHandler { onClose() }
    Box(Modifier.fillMaxSize().background(Color.Black.opacity(0.75f)).clickable(remember { MutableInteractionSource() }, null, onClick = onClose),
        contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AlbumCardView(card, look, Modifier.graphicsLayer { rotationY = 70f * (1 - shown.value); cameraDistance = 14 * density }, width = 220f)
            LuText(card.fact, luGaramond(20f, semibold = true), Fr.parchment, Modifier.padding(horizontal = 30.dp), align = TextAlign.Center)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(50.dp).drawBehind { drawCircle(Fr.frame) }
                    .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { AlbumVoice.say("${card.name}. ${card.fact}") }
                    .semantics { contentDescription = "Say it again" }, contentAlignment = Alignment.Center) {
                    Symbol("speaker.wave.2.fill", 20f, Fr.gold, weight = FontWeight.Bold)
                }
                Box(Modifier.height(50.dp).clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClose).testTag("zoom.done")
                    .drawBehind { drawRoundRect(Fr.gold, cornerRadius = CornerRadius(size.height / 2)) }.padding(horizontal = 30.dp),
                    contentAlignment = Alignment.Center) {
                    LuText("Done", luCinzel(16f, bold = true), Fr.frameDeep)
                }
            }
        }
    }
}

/** A ring of sparks (a purchase, a card turning gold). Draws around its own centre. */
@Composable
fun SparkleBurst() {
    val go = remember { Animatable(0f) }
    LaunchedEffect(Unit) { go.animateTo(1f, easeOut(0.8)) }
    Box(Modifier.size(0.dp), contentAlignment = Alignment.Center) {
        for (i in 0 until 10) {
            val a = i / 10.0 * 2 * Math.PI
            Box(Modifier.requiredSize(20.dp).graphicsLayer {
                val g = go.value
                translationX = (cos(a) * 80 * g).toFloat() * density
                translationY = (sin(a) * 80 * g).toFloat() * density
                alpha = 1 - g
                val s = 1.3f + (0.6f - 1.3f) * g
                scaleX = s; scaleY = s
            }, contentAlignment = Alignment.Center) {
                Symbol("sparkle", 14f, colorHex(0xffe07a), weight = FontWeight.Bold)
            }
        }
    }
}

// MARK: - "Your villa became an album" (once, after the update; shown on the home map)

@Composable
fun AlbumWelcomeCard(onOpen: () -> Unit, onClose: () -> Unit) {
    LaunchedEffect(Unit) {
        AlbumVoice.say("Your villa became an album! Buy picture cards with your coins, and answer their questions to make them gold.")
    }
    Box(Modifier.fillMaxSize().background(Color.Black.opacity(0.6f)).clickable(remember { MutableInteractionSource() }, null) {},
        contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(24.dp).widthIn(max = 360.dp).fillMaxWidth()
                .drawBehind {
                    val r = CornerRadius(20.dp.toPx())
                    drawRoundRect(Fr.parchment, cornerRadius = r)
                    val sw = 2.dp.toPx()
                    drawRoundRect(Fr.gold, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), CornerRadius(20.dp.toPx() - sw / 2), style = Stroke(sw))
                }
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy((-16).dp)) {
                for (id in listOf("geo_italy", "sci_saturn", "mus_lyre")) {
                    AlbumData.card(id)?.let { c ->
                        AlbumCardView(c, CardLook.gold, Modifier.graphicsLayer { rotationZ = if (id == "geo_italy") -10f else if (id == "mus_lyre") 10f else 0f }, width = 74f)
                    }
                }
            }
            LuText("Your villa became an album!", luCinzel(21f, bold = true), Fr.ink, align = TextAlign.Center)
            LuText("Buy picture cards with your coins, answer their questions to make them gold, and watch each room fill up. You have at least ${Album.starterPurse} silver coins to start, and every game you've won gave you its card!",
                luGaramond(17f, semibold = true), Fr.ink.opacity(0.85f), align = TextAlign.Center)
            Box(Modifier.height(50.dp).clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onOpen).testTag("welcome.open")
                .drawBehind {
                    drawRoundRect(Fr.frame, cornerRadius = CornerRadius(size.height / 2))
                    val sw = 1.5.dp.toPx()
                    drawRoundRect(Fr.gold, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), CornerRadius((size.height - sw) / 2), style = Stroke(sw))
                }.padding(horizontal = 26.dp), contentAlignment = Alignment.Center) {
                LuText("OPEN MY ALBUM", luCinzel(16f, bold = true).tracking(1f), Fr.parchment)
            }
            LuText("Later", luGaramond(16f, semibold = true), Fr.ink.opacity(0.6f),
                Modifier.clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClose).testTag("welcome.later"))
        }
    }
}
