package com.timpsonlyceum.lyceum.ui.screens

import com.timpsonlyceum.lyceum.ui.theme.iosShadow
import com.timpsonlyceum.lyceum.ui.theme.RAISED_SHADOW
import com.timpsonlyceum.lyceum.content.ContentStore
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.drills.*
import com.timpsonlyceum.lyceum.net.Repository
import com.timpsonlyceum.lyceum.ui.components.*
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui

/**
 * The Drills tab — iOS `DrillsView`: a leather masthead with the search set into
 * it, a Continue strip of what you last opened (pulled up over the masthead's
 * edge), and seven category rows you push into. Searching swaps the browse view
 * for matching categories and drills, with the match picked out in each.
 *
 * A drill opens full screen over everything (iOS `.fullScreenCover`), see [DrillCover].
 */
@Composable
fun DrillsScreen(
    auth: AuthViewModel,
    onOpenCategory: (String) -> Unit,
) {
    val user by auth.user.collectAsState()
    val userId = user?.id ?: "guest"
    // Recompose when new drill content lands (ContentStore).
    @Suppress("UNUSED_VARIABLE") val contentRevision = ContentStore.revision
    var query by rememberSaveable { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    val searching = searchFocused || query.isNotEmpty()
    var active by rememberSaveable { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current
    // Read so every ✦ / mastery / recents write re-renders the rows.
    @Suppress("UNUSED_VARIABLE") val version = DrillStore.version.intValue

    // Server-derived ✦: merge the user's aced lesson slugs into the local marks.
    LaunchedEffect(userId) {
        if (user != null) runCatching { Repository.lessons() }.onSuccess { DrillStore.setServerAced(userId, it.acedSlugs) }
    }

    BackHandler(enabled = searching) {
        query = ""
        focusManager.clearFocus()
    }

    fun open(slug: String) {
        DrillStore.noteOpened(slug)
        active = slug
    }

    val recents = DrillStore.recents().mapNotNull { DrillEngine.drill(it) }

    ChromeScreen(title = "Practice Drills", crest = true) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Masthead(overlap = if (!searching && recents.isNotEmpty()) 40.dp else 0.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!searching) {
                        GiltEyebrow("The Palaestra")
                        MastheadTitle("Practice Drills", size = 30)
                        Text(
                            "Short, sharp practice. Ace a drill to earn its ✦.",
                            style = serif(16).copy(color = Leather.onLeatherSoft, fontStyle = FontStyle.Italic),
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    LeatherSearchField(
                        prompt = "Search drills",
                        text = query,
                        onTextChange = { query = it },
                        focused = searchFocused,
                        onFocusChange = { searchFocused = it },
                    )
                }
            }
            if (query.isEmpty()) {
                Browse(recents, userId, searching, onOpen = ::open, onCategory = { onOpenCategory(it.title) })
            } else {
                SearchResults(query, userId, onOpen = ::open, onCategory = { onOpenCategory(it.title) })
            }
        }
    }

    active?.let { slug ->
        DrillCover(slug, auth, onDismiss = { active = null })
    }
}

@Composable
private fun Browse(
    recents: List<DrillDef>,
    userId: String,
    searching: Boolean,
    onOpen: (String) -> Unit,
    onCategory: (DrillCategoryRoute) -> Unit,
) {
    Column(
        Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (recents.isNotEmpty()) {
            Row(
                Modifier
                    .then(if (searching) Modifier.padding(top = 12.dp) else Modifier.pullUp(40.dp))
                    // Run the row out to the screen edges (past the column's 16 dp margins), as
                    // iOS's scroll view does, so a tile slides off the screen, not off the margin.
                    .layout { m, c ->
                        val edge = 16.dp.roundToPx()
                        val w = c.maxWidth + 2 * edge
                        val pl = m.measure(c.copy(minWidth = w, maxWidth = w))
                        layout(c.maxWidth, pl.height) { pl.place(-edge, 0) }
                    }
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 2.dp)
                    // Room for the tiles' shadow, which a scroll container would clip.
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                recents.forEach { d -> RecentTile(d, userId) { onOpen(d.slug) } }
            }
        }
        SectionTitle("Categories")
        Codex(dividerInset = 72.dp) {
            DrillCategories.all.forEach { cat ->
                row { CategoryRow(cat, userId) { onCategory(cat) } }
            }
        }
    }
}

@Composable
private fun SearchResults(
    query: String,
    userId: String,
    onOpen: (String) -> Unit,
    onCategory: (DrillCategoryRoute) -> Unit,
) {
    val cats = DrillCategories.all.filter { it.title.contains(query, ignoreCase = true) }
    // Matching on the category name too is why "geography" finds Name the Country.
    val drills = DrillEngine.all.filter { d ->
        "${d.title} ${d.blurb} ${DrillCategories.titleFor(d.slug)}".contains(query, ignoreCase = true)
    }
    Column(
        Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (cats.isEmpty() && drills.isEmpty()) {
            Text(
                "No matches for “$query”.",
                style = serif(16).copy(color = Theme.inkSoft, textAlign = TextAlign.Center),
                modifier = Modifier.fillMaxWidth().padding(top = 40.dp),
            )
        }
        if (cats.isNotEmpty()) {
            SectionTitle("Categories")
            Codex(dividerInset = 70.dp) {
                cats.forEach { cat -> row { CategoryRow(cat, userId, query) { onCategory(cat) } } }
            }
        }
        if (drills.isNotEmpty()) {
            SectionTitle("Drills")
            Codex(dividerInset = 70.dp) {
                drills.forEach { d -> row { DrillRow(d, userId, query) { onOpen(d.slug) } } }
            }
        }
    }
}

@Composable
private fun CategoryRow(cat: DrillCategoryRoute, userId: String, query: String = "", onClick: () -> Unit) {
    Row(
        Modifier.lyceumRow(onClick = onClick).codexRow().testTag("drillCategoryRow"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Medallion(cat.icon)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(searchHighlighted(cat.title, query), style = serif(17, FontWeight.SemiBold).copy(color = Theme.ink))
            if (DrillCategories.isLessons(cat)) {
                val aced = DrillStore.acedCount(userId, cat.slugs)
                Text(
                    if (aced > 0) "✦ $aced of ${cat.slugs.size} aced" else "${cat.slugs.size} lessons",
                    style = ui(13, if (aced > 0) FontWeight.SemiBold else FontWeight.Normal)
                        .copy(color = if (aced > 0) Theme.accentText else Theme.inkSoft),
                )
            } else {
                Text("${cat.slugs.size} drills", style = ui(13).copy(color = Theme.inkSoft))
            }
        }
        Chevron()
    }
}

@Composable
private fun Chevron() {
    Icon(
        com.timpsonlyceum.lyceum.ui.components.SfGlyphs.chevronRight, contentDescription = null,
        tint = Theme.inkSoft.copy(alpha = 0.6f), modifier = Modifier.size(20.dp).wrapContentSize().size(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.sized(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.chevronRight, 13f)),
    )
}

/** The shared full-width drill row: medallion, title, blurb, and its ✦ or mastery. */
@Composable
fun DrillRow(drill: DrillDef, userId: String, query: String = "", onClick: () -> Unit) {
    Row(
        Modifier.lyceumRow(onClick = onClick).codexRow().testTag("drillRow"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DrillIcon(drill)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(searchHighlighted(drill.title, query), style = serif(17, FontWeight.SemiBold).copy(color = Theme.ink))
            Text(
                searchHighlighted(drill.blurb, query),
                style = ui(14).copy(color = Theme.inkSoft),
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        // iOS's Spacer(minLength: 0) keeps the HStack's 12 pt on its leading side.
        Spacer(Modifier.width(0.dp))
        if (DrillStore.isAced(userId, drill.slug)) {
            Text("✦ Aced", style = ui(12, FontWeight.SemiBold).copy(color = Theme.accentText))
        } else {
            masterySubtitle(drill, userId)?.let {
                Text(it, style = ui(12).copy(color = Theme.inkSoft, textAlign = TextAlign.End))
            }
        }
    }
}

/** A drill's mark: the leather medallion struck with its glyph, or a lesson's numeral. */
@Composable
fun DrillIcon(drill: DrillDef, size: Dp = 42.dp) {
    val n = lessonNumber(drill.slug)
    if (n != null) Medallion(numeral = n, size = size)
    else Medallion(DrillSymbols.bySlug[drill.slug] ?: DrillSymbols.fallback, size = size)
}

/** "lesson-07" → 7. */
fun lessonNumber(slug: String): Int? =
    if (slug.startsWith("lesson-")) slug.removePrefix("lesson-").toIntOrNull() else null

/**
 * A drill's Learn pool, built once per slug: `poolItems` rebuilds its list on
 * every call, and for the map drills that is what forces the atlas to parse.
 */
private val poolItemsCache = mutableMapOf<String, List<String>>()

/** "N/total mastered" for Learn-capable drills (their whole pool), else null. */
fun masterySubtitle(d: DrillDef, userId: String): String? {
    val pool = d.poolItems ?: return null
    val items = poolItemsCache.getOrPut(d.slug) { pool(3) }
    val m = DrillStore.masteredCount(userId, d.slug, items)
    return if (m > 0) "$m/${items.size} mastered" else null
}

/** A Continue chip — a fixed, uniform card, content centred, so the strip reads evenly. */
@Composable
private fun RecentTile(d: DrillDef, userId: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .size(width = 128.dp, height = 124.dp)
            .iosShadow(RAISED_SHADOW, blur = 12.dp, y = 5.dp)
            .clip(shape)
            .background(Theme.card)
            .border(0.75.dp, Theme.line, shape)
            .lyceumPress(14.dp, onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        DrillIcon(d, size = 48.dp)
        // iOS shrinks a long title (to 75%) rather than cutting it off: step the size
        // down until two lines hold it, and only ellipsize past that.
        var scale by remember(d.title) { mutableFloatStateOf(1f) }
        // Material's Text, not the app's: in these shrinking tiles iOS leaves a short last
        // word alone ("Name the / Country").
        androidx.compose.material3.Text(
            d.title,
            style = serif(15 * scale, FontWeight.SemiBold).copy(color = Theme.ink, textAlign = TextAlign.Center),
            maxLines = 2, overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (it.hasVisualOverflow && scale > 0.76f) scale = maxOf(0.75f, scale - 0.05f) },
        )
        if (DrillStore.isAced(userId, d.slug)) {
            Text("✦ Aced", style = ui(13, FontWeight.SemiBold).copy(color = Theme.accentText))
        } else {
            masterySubtitle(d, userId)?.let { Text(it, style = ui(13).copy(color = Theme.inkSoft)) }
        }
    }
}

/** A pushed screen listing one category's drills as full-width rows. */
@Composable
fun CategoryDrillsScreen(title: String, auth: AuthViewModel, onBack: () -> Unit) {
    val user by auth.user.collectAsState()
    val userId = user?.id ?: "guest"
    var active by rememberSaveable { mutableStateOf<String?>(null) }
    @Suppress("UNUSED_VARIABLE") val version = DrillStore.version.intValue
    // Recompose when new drill content lands (ContentStore).
    @Suppress("UNUSED_VARIABLE") val contentRevision = ContentStore.revision
    val route = DrillCategories.byTitle(title)

    ChromeScreen(title = title, onBack = onBack, masthead = false) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .chromeTopPadding()
                .padding(16.dp),
        ) {
            if (route == null) {
                EmptyNote("Unknown category.")
            } else {
                Codex(dividerInset = 70.dp) {
                    DrillCategories.drills(route).forEach { d ->
                        row {
                            DrillRow(d, userId) {
                                DrillStore.noteOpened(d.slug)
                                active = d.slug
                            }
                        }
                    }
                }
            }
        }
    }

    active?.let { slug ->
        DrillCover(slug, auth, onDismiss = { active = null })
    }
}
