package com.timpsonlyceum.ludus.album

import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusDefaults
import com.timpsonlyceum.ludus.core.LudusEconomy
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.LudusProfiles
import com.timpsonlyceum.ludus.core.LudusStore
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.linear
import com.timpsonlyceum.ludus.core.luCinzel
import com.timpsonlyceum.ludus.core.luGaramond
import com.timpsonlyceum.ludus.core.ms
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.rememberAmbientTime
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.villa.Fr
import com.timpsonlyceum.ludus.villa.WingRoom
import com.timpsonlyceum.ludus.villa.wingMotion
import com.timpsonlyceum.ludus.core.AmbientTrack
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

// MARK: - Prizes — real rewards a grown-up sets, paid for in silver or gold (Prizes.swift)
//
// A grown-up writes the prizes ("Pick tonight's dinner", "20 minutes extra play") and prices each in
// silver (everyday prizes — silver comes from every right answer) or gold (big ones — gold comes only
// from laurels). ONE list for the whole family; a claim carries the player who made it. The child
// holds the price to claim (a tap only says what it costs), the coins are spent, and the claim waits on
// the board — "Show a grown-up!" — until a grown-up marks it given (or refunds it).
//
// Grown-up mode sits behind a 4-digit PIN. Setting the FIRST PIN takes a 3-second hold and a "I'm a
// grown-up" step. A forgotten PIN is reset from Android's Settings (Apps → Ludus → "Additional
// settings in the app" → "Reset prizes PIN": `PinResetActivity`; `GrownUpPIN.honourSettingsReset` runs
// at launch and on every return to the app) — never by a sum or the device passcode, which the
// children know.
//
// Saved family-wide in `LudusProfiles.root`: `ludus_family_prizes`, `ludus_family_claims` (JSON).

@Serializable
data class FamilyPrize(
    val id: String = UUID.randomUUID().toString().uppercase(),
    val name: String,
    val emoji: String,
    val cost: Int,
    val silver: Boolean? = null,        // null/false = gold aurei
) {
    val isSilver: Boolean get() = silver ?: false
    val coinImage: String get() = if (isSilver) "CoinSilver" else "CoinGold"
    val coinWords: String get() = if (isSilver) LudusEconomy.silver(cost) else LudusEconomy.gold(cost)
}

@Serializable
data class PrizeClaim(
    val id: String = UUID.randomUUID().toString().uppercase(),
    val name: String,
    val emoji: String,
    val date: Double,
    val given: Boolean = false,
    val player: String? = null,          // LudusProfile id
    val playerName: String? = null,
    val cost: Int? = null,
    val silver: Boolean? = null,
    val refunded: Boolean? = null,
)

class PrizeBook private constructor() {
    var prizes: List<FamilyPrize> by mutableStateOf(emptyList())
        private set
    var claims: List<PrizeClaim> by mutableStateOf(emptyList())
        private set
    private val store: LudusDefaults get() = LudusProfiles.root
    private var didDemo = false

    /** Loaded at once, so the game-over goal can show a prize before the Album has been opened. */
    init { reload() }

    fun reload() {
        // LUDUS_PRIZES_DEMO: four suggested prizes and one claim waiting (for screenshots).
        if (!didDemo && LudusDebug.has("LUDUS_PRIZES_DEMO")) {
            didDemo = true
            prizes = suggestions.take(3) + listOf(suggestions[6])
            claims = listOf(PrizeClaim(name = "A trip to the park", emoji = "🛝", date = nowDate(), player = LudusProfiles.currentID,
                playerName = LudusProfiles.current?.name, cost = 8, silver = false))
            save(); return
        }
        prizes = decode(store, prizesKey, FamilyPrize.serializer()) ?: emptyList()
        claims = decode(store, claimsKey, PrizeClaim.serializer()) ?: emptyList()
    }

    /** Claims still waiting for a grown-up (every player's). */
    val pending: List<PrizeClaim> get() = claims.filter { !it.given && it.refunded != true }

    fun add(p: FamilyPrize) { prizes = prizes + FamilyPrize(name = p.name, emoji = p.emoji, cost = p.cost, silver = p.silver); save() }
    fun update(p: FamilyPrize) { val i = prizes.indexOfFirst { it.id == p.id }; if (i >= 0) { prizes = prizes.toMutableList().also { it[i] = p }; save() } }
    fun remove(p: FamilyPrize) { prizes = prizes.filter { it.id != p.id }; save() }

    fun canAfford(p: FamilyPrize): Boolean = if (p.isSilver) LudusStore.denarii >= p.cost else LudusEconomy.aurei >= p.cost
    fun need(p: FamilyPrize): Int = max(0, p.cost - (if (p.isSilver) LudusStore.denarii else LudusEconomy.aurei))

    /** The current player spends the coins; the claim goes on the board. False if they can't afford it. */
    fun claim(p: FamilyPrize): Boolean {
        if (!canAfford(p)) return false
        if (p.isSilver) LudusEconomy.spendDenarii(p.cost) else LudusEconomy.spendAurei(p.cost)
        claims = claims + PrizeClaim(name = p.name, emoji = p.emoji, date = nowDate(), player = LudusProfiles.currentID,
            playerName = LudusProfiles.current?.name, cost = p.cost, silver = p.isSilver)
        save()
        return true
    }

    fun markGiven(c: PrizeClaim) {
        val i = claims.indexOfFirst { it.id == c.id }
        if (i >= 0) { claims = claims.toMutableList().also { it[i] = it[i].copy(given = true) }; save() }
    }

    /** Whether the player who made a claim still exists (a removed player's save is gone: no refunds). */
    fun canRefund(c: PrizeClaim): Boolean {
        if (c.cost == null) return false
        val id = c.player ?: LudusProfiles.firstID
        val all = LudusProfiles.all
        return if (all.isEmpty()) id == LudusProfiles.firstID else all.any { it.id == id }
    }

    /** Gives the coins back to whoever claimed it and takes it off the board. */
    fun refund(c: PrizeClaim) {
        val i = claims.indexOfFirst { it.id == c.id }
        if (!canRefund(c) || i < 0 || claims[i].refunded == true) return
        c.cost?.let { cost ->
            val d = LudusProfiles.defaults(c.player ?: LudusProfiles.firstID)
            if (c.silver == true) d.set(LudusStore.denariiKey, d.integer(LudusStore.denariiKey) + cost)
            else d.set(LudusEconomy.spentAureiKey, d.integer(LudusEconomy.spentAureiKey) - cost)
        }
        claims = claims.toMutableList().also { it[i] = it[i].copy(refunded = true) }
        save()
    }

    private fun save() {
        store.set(prizesKey, Album.json.encodeToString(ListSerializer(FamilyPrize.serializer()), prizes))
        // keep every claim still waiting, and only the latest 60 settled ones
        val settled = claims.filter { it.given || it.refunded == true }.takeLast(60)
        claims = claims.filter { (!it.given && it.refunded != true) || settled.contains(it) }
        store.set(claimsKey, Album.json.encodeToString(ListSerializer(PrizeClaim.serializer()), claims))
    }

    companion object {
        val shared: PrizeBook by lazy { PrizeBook() }
        const val prizesKey = "ludus_family_prizes"
        const val claimsKey = "ludus_family_claims"

        /** Ideas a grown-up can add with one tap. Silver prices assume ~250–400 silver a day of play
         *  (`LudusEconomy.silverPerDay`): the everyday ones cost about a day. */
        val suggestions: List<FamilyPrize> = listOf(
            FamilyPrize(name = "20 minutes extra play", emoji = "⏰", cost = 250, silver = true),
            FamilyPrize(name = "Pick tonight's dinner", emoji = "🍝", cost = 350, silver = true),
            FamilyPrize(name = "Stay up 15 minutes later", emoji = "🌙", cost = 350, silver = true),
            FamilyPrize(name = "A special treat", emoji = "🍦", cost = 450, silver = true),
            FamilyPrize(name = "Choose the family movie", emoji = "🎬", cost = 5),
            FamilyPrize(name = "Skip one chore", emoji = "🧹", cost = 6),
            FamilyPrize(name = "A trip to the park", emoji = "🛝", cost = 8),
            FamilyPrize(name = "A new book", emoji = "📕", cost = 15),
        )

        private fun <T> decode(d: LudusDefaults, key: String, s: kotlinx.serialization.KSerializer<T>): List<T>? =
            d.string(key)?.let { runCatching { Album.json.decodeFromString(ListSerializer(s), it) }.getOrNull() }

        // MARK: Migration: one player's old list (`ludus_prizes`, `ludus_prize_claims`) joins the family's

        @Serializable private data class LegacyPrize(val name: String, val emoji: String, val cost: Int, val silver: Boolean? = null)
        @Serializable private data class LegacyClaim(val name: String, val emoji: String, val date: Double, val given: Boolean)

        fun mergeLegacy(d: LudusDefaults, playerID: String) {
            val root = LudusProfiles.root
            val prizes = (decode(root, prizesKey, FamilyPrize.serializer()) ?: emptyList()).toMutableList()
            val claims = (decode(root, claimsKey, PrizeClaim.serializer()) ?: emptyList()).toMutableList()
            val old = decode(d, "ludus_prizes", LegacyPrize.serializer()) ?: emptyList()
            val oldClaims = decode(d, "ludus_prize_claims", LegacyClaim.serializer()) ?: emptyList()
            if (old.isEmpty() && oldClaims.isEmpty()) return
            for (p in old) if (prizes.none { it.name == p.name && it.isSilver == (p.silver ?: false) }) {
                prizes.add(FamilyPrize(name = p.name, emoji = p.emoji, cost = p.cost, silver = p.silver))
            }
            for (c in oldClaims) claims.add(PrizeClaim(name = c.name, emoji = c.emoji, date = c.date, given = c.given, player = playerID))
            root.set(prizesKey, Album.json.encodeToString(ListSerializer(FamilyPrize.serializer()), prizes))
            root.set(claimsKey, Album.json.encodeToString(ListSerializer(PrizeClaim.serializer()), claims))
            d.remove("ludus_prizes"); d.remove("ludus_prize_claims")
        }
    }
}

/** Swift `date.formatted(date: .abbreviated, time: .shortened)` (en-US): "Dec 12, 2026 at 5:30 PM". */
internal fun abbreviatedDateTime(seconds: Double): String =
    SimpleDateFormat("MMM d, yyyy 'at' h:mm a", Locale.US).format(Date((seconds * 1000).toLong()))

/** Swift `date.formatted(date: .omitted, time: .shortened)`: "5:30 PM". */
internal fun shortTime(seconds: Double): String = SimpleDateFormat("h:mm a", Locale.US).format(Date((seconds * 1000).toLong()))

// MARK: - The prize page of the Album

// DEBUG LUDUS_GROWNUP=confirm|pin|manage opens grown-up mode at that step (screenshots; with
// LUDUS_ALBUM_PAGE=prizes).
private val debugGrownUp: String? get() = LudusDebug.env("LUDUS_GROWNUP")

@Composable
fun PrizeBoard(album: AlbumBook, onClose: () -> Unit) {
    val book = PrizeBook.shared
    var manage by remember { mutableStateOf(debugGrownUp != null) }
    var wanting by remember { mutableStateOf<String?>(null) }   // a prize the child can't afford yet: "save for this?"
    LaunchedEffect(Unit) { book.reload() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val gw = maxWidth.value
        val gh = maxHeight.value
        val wide = gw > gh && gw >= 900
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {   // the scrolls run on under the gesture bar (iOS)
            AlbumHeader("Prizes", "Praemia", silver = album.denarii, gold = album.aurei, onBack = onClose)
            if (wide) {
                // A sideways tablet: the prize hall large on the left, the list beside it.
                Row(Modifier.fillMaxSize().padding(horizontal = 24.dp).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column(Modifier.width((gw * 0.42f).dp), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        GrownUpPIN.resetNotice?.let { PINResetNotice(it) }
                        AlbumFrame(Modifier.fillMaxWidth().height((minOf(gh - 220, gw * 0.42f * 0.8f) + 12).dp)) { PrizeHall(book) }
                        GrownUpHold { manage = true }
                    }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).padding(top = 4.dp, bottom = 30.dp)) {
                        PrizeList(book, album, wanting) { wanting = it }
                    }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).padding(horizontal = 16.dp).padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        GrownUpPIN.resetNotice?.let { PINResetNotice(it) }
                        AlbumFrame(Modifier.fillMaxWidth().height((250 + 12).dp)) { PrizeHall(book) }
                        PrizeList(book, album, wanting) { wanting = it }
                        GrownUpHold(Modifier.padding(top = 6.dp, bottom = 30.dp)) { manage = true }
                    }
                }
            }
        }
        if (manage) GrownUpSheet(onDismiss = { manage = false; book.reload(); album.refresh() }) { dismiss ->
            GrownUpGate(dismiss) { PrizeManager(dismiss) }
        }
    }
}

@Composable
private fun PrizeList(book: PrizeBook, album: AlbumBook, wanting: String?, setWanting: (String?) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (book.prizes.isEmpty()) {
            LaunchedEffect(Unit) { AlbumVoice.say("No prizes yet. Ask a grown-up to add some!") }
            Column(Modifier.padding(vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                LuText("🎁", sysFont(40f))
                LuText("No prizes yet. Ask a grown-up to add some!", luGaramond(19f, semibold = true), Fr.parchment, align = TextAlign.Center)
                LuText("Grown-ups: hold the Grown-ups button for three seconds.", luGaramond(14f), Fr.parchment.opacity(0.7f), align = TextAlign.Center)
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (p in book.prizes) PrizeRow(p, book, album, wanting == p.id) { setWanting(p.id) }
            }
            LuText("Hold a prize's price tag to claim it. You can claim a prize again and again.",
                luGaramond(14f, semibold = true), Fr.parchment.opacity(0.75f), align = TextAlign.Center)
        }
    }
}

/** The prize hall: claims waiting on the board above the family strongbox. */
@Composable
private fun PrizeHall(book: PrizeBook) {
    WingRoom(wall = colorHex(0x5a2a1c), panel = colorHex(0x7a3a26), floorLine = 0.7f) { w, h ->
        Box(Modifier.fillMaxSize()) {
            Arca(0.5, moving = true, modifier = Modifier.position(w * 0.5f, h * 0.86f).size((w * 0.3f).dp, (w * 0.22f).dp))
            Column(
                Modifier.position(w * 0.5f, h * 0.4f).width((w * 0.86f).dp)
                    .drawBehind {
                        val r = CornerRadius(8.dp.toPx())
                        drawRoundRect(colorHex(0x2c1810).opacity(0.92f), cornerRadius = r)
                        val sw = 2.dp.toPx()
                        drawRoundRect(Fr.gold, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), CornerRadius(8.dp.toPx() - sw / 2), style = Stroke(sw))
                    }
                    .padding((w * 0.04f).dp),
                verticalArrangement = Arrangement.spacedBy((w * 0.02f).dp), horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LuText("SHOW A GROWN-UP!", luCinzel(w * 0.045f, bold = true).tracking(1.2f), Fr.gold, maxLines = 1)
                val pending = book.pending
                if (pending.isEmpty()) {
                    LuText("Prizes you claim wait here until a grown-up gives them to you.", luGaramond(w * 0.045f, semibold = true),
                        Fr.parchment.opacity(0.85f), align = TextAlign.Center)
                } else {
                    for (c in pending.takeLast(3)) {
                        Row(
                            Modifier.fillMaxWidth().drawBehind { drawRoundRect(Fr.parchment, cornerRadius = CornerRadius(6.dp.toPx())) }
                                .padding(horizontal = (w * 0.03f).dp, vertical = (w * 0.012f).dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LuText(c.emoji, sysFont(w * 0.06f))
                            LuText(c.name, luGaramond(w * 0.045f, semibold = true), Fr.ink, Modifier.weight(1f), maxLines = 1, minimumScaleFactor = 0.6f)
                            Spacer(Modifier.width(0.dp))   // iOS Spacer(minLength: 0): one more spaced gap
                            c.playerName?.let { LuText(it, luCinzel(w * 0.032f, bold = true), Fr.frame, maxLines = 1) }
                        }
                    }
                    if (pending.size > 3) LuText("+${pending.size - 3} more", luGaramond(w * 0.04f), Fr.parchment)
                }
            }
        }
    }
}

@Composable
private fun PrizeRow(p: FamilyPrize, book: PrizeBook, album: AlbumBook, wanting: Boolean, setWanting: () -> Unit) {
    val afford = book.canAfford(p).also { album.denarii; album.aurei }   // (re-read when the purse changes)
    val goalID = "prize:" + p.id
    val isGoal = album.goal == goalID
    Column(
        Modifier.fillMaxWidth()
            .drawBehind {
                val r = CornerRadius(14.dp.toPx())
                drawRoundRect(Fr.parchment, cornerRadius = r)
                val sw = (if (isGoal) 2.5f else 1f).dp.toPx()
                drawRoundRect(if (isGoal) Fr.gold else Fr.gold.opacity(0.5f), Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw),
                    CornerRadius(14.dp.toPx() - sw / 2), style = Stroke(sw))
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            LuText(p.emoji, sysFont(34f))
            LuText(p.name, luCinzel(15f, bold = true), Fr.ink, Modifier.weight(1f), maxLines = 2, minimumScaleFactor = 0.8f)
            Spacer(Modifier.width(4.dp))   // iOS Spacer(minLength: 4) in the spaced HStack
            HoldToAct(enabled = afford, onTap = {
                if (afford) {
                    AlbumVoice.say("${p.name}. ${p.coinWords}. Hold the price tag to claim it.")
                } else {
                    setWanting()
                    val n = book.need(p)
                    AlbumVoice.say("${p.name}. You need ${if (p.isSilver) LudusEconomy.silver(n) else LudusEconomy.gold(n)} more. Want to save for it?")
                }
            }, onHold = {
                if (book.claim(p)) {
                    Sfx.play(SfxKind.coin); Haptics.success()
                    Main.after(0.15) { Sfx.play(SfxKind.sparkle) }
                    if (album.goal == goalID) album.setGoal(null)
                    album.refresh()
                    AlbumVoice.say("${p.name}! Show a grown-up to get your prize.")
                }
            }, modifier = Modifier.testTag("prize.${p.name}")) { prog ->
                PriceTag(p.cost, gold = !p.isSilver, afford = afford, progress = prog)
            }
        }
        if (wanting && !afford) {
            SaveForThis(saving = isGoal, need = book.need(p), gold = !p.isSilver) {
                album.setGoal(goalID)
                AlbumVoice.say("Saving for ${p.name}! You'll see how close you are after every game.")
            }
        }
    }
}

/** A Roman strongbox: oak body, domed lid, gilt bands and a lock plate. `moving`: a sheen of light
 *  slides to and fro across it (15 fps steps, in its own layer). */
@Composable
fun Arca(glint: Double, modifier: Modifier = Modifier, moving: Boolean = false) {
    Box(modifier) {
        Box(Modifier.fillMaxSize().drawBehind {
            val w = size.width
            val h = size.height
            val wood = Brush.verticalGradient(listOf(colorHex(0x8a5a32), colorHex(0x5e3a1e)), h * 0.36f, h * 0.98f)
            fun gold(y0: Float, y1: Float) = Brush.verticalGradient(listOf(colorHex(0xf7d36b), Fr.gold, colorHex(0xa87a1f)), y0, y1)
            drawOval(Color.Black.opacity(0.25f), Offset(-w * 0.025f, h * 0.9f), Size(w * 1.05f, h * 0.16f))
            drawRoundRect(wood, Offset(0f, h * 0.36f), Size(w, h * 0.62f), CornerRadius(w * 0.03f))
            // the domed lid: big top corners, tiny bottom ones
            val lid = androidx.compose.ui.graphics.Path().apply {
                addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, h * 0.38f,
                    topLeftCornerRadius = CornerRadius(w * 0.2f), topRightCornerRadius = CornerRadius(w * 0.2f),
                    bottomRightCornerRadius = CornerRadius(2 * density), bottomLeftCornerRadius = CornerRadius(2 * density)))
            }
            drawPath(lid, Brush.verticalGradient(listOf(colorHex(0x9c6a3c), colorHex(0x6e4524)), 0f, h * 0.38f))
            for (f in listOf(0.16f, 0.5f, 0.84f)) drawRect(gold(h * 0.01f, h * 0.99f), Offset(w * f - w * 0.035f, h * 0.01f), Size(w * 0.07f, h * 0.98f))
            drawRect(gold(h * 0.34f, h * 0.4f), Offset(0f, h * 0.34f), Size(w, h * 0.06f))
            drawRoundRect(gold(h * 0.4f, h * 0.64f), Offset(w * 0.42f, h * 0.4f), Size(w * 0.16f, h * 0.24f), CornerRadius(3 * density))
            drawRoundRect(colorHex(0x3a2412), Offset(w * 0.4825f, h * 0.47f), Size(w * 0.035f, h * 0.1f), CornerRadius(w * 0.0175f))
            if (!moving) {
                drawRect(Color.White.opacity((0.3 * glint).toFloat()), Offset(w * (0.08f + 0.82f * glint.toFloat()), h * 0.12f), Size(w * 0.035f, h * 0.8f),
                    blendMode = androidx.compose.ui.graphics.BlendMode.Screen)
            }
        })
        if (moving) {
            // the sheen: drawn once at 0.49w, slid to and fro and faded with g(t) = ½ + ½·sin 1.6t (wingMotion)
            Box(Modifier.fillMaxSize().wingMotion { sz ->
                fun g(t: Double) = 0.5 + 0.5 * sin(t * 1.6)
                listOf(AmbientTrack("transform.translation.x", 2 * PI / 1.6) { sz.width * 0.82 * (g(it) - 0.5) },
                    AmbientTrack("opacity", 2 * PI / 1.6) { g(it) })
            }.drawBehind {
                drawRect(Color.White.opacity(0.3f), Offset(size.width * 0.49f, size.height * 0.12f), Size(size.width * 0.035f, size.height * 0.8f))
            })
        }
    }
}

// MARK: - The grown-up PIN

object GrownUpPIN {
    const val key = "ludus_grownup_pin"
    /** The settings switch (Android: Settings → Apps → Ludus → Additional settings in the app → "Reset prizes PIN"). */
    const val resetKey = "ludus_reset_pin"
    const val setAtKey = "ludus_pin_set_at"
    const val resetAtKey = "ludus_pin_reset_at"           // shown until a grown-up dismisses it
    const val missesKey = "ludus_pin_misses"
    const val lockedUntilKey = "ludus_pin_locked_until"
    const val lockoutsKey = "ludus_pin_lockouts"
    private val d: LudusDefaults get() = LudusDefaults.standard

    /** Bumped on every change, so screens that show the PIN's state redraw. */
    var version by mutableIntStateOf(0)
        private set

    val saved: String? get() { version; return d.string(key) }

    fun set(pin: String) {
        d.set(key, pin)
        d.set(setAtKey, nowDate())
        version++
    }

    /** Clears the PIN if a grown-up turned on "Reset prizes PIN" in the settings (and turns it off),
     *  and remembers when, so the prize board says so until a grown-up has looked. */
    fun honourSettingsReset() {
        if (!d.bool(resetKey)) return
        d.remove(key)
        d.set(resetKey, false)
        d.set(resetAtKey, nowDate())
        clearMisses()
        version++
    }

    val resetNotice: Double? get() { version; val t = d.double(resetAtKey); return if (t > 0) t else null }
    fun dismissResetNotice() { d.remove(resetAtKey); version++ }

    // Wrong guesses survive closing the keypad: 5 misses lock it for 1 minute, then 5, then 30.
    val lockedUntil: Double? get() { version; val t = d.double(lockedUntilKey); return if (t > nowDate()) t else null }
    fun miss() {
        val m = d.integer(missesKey) + 1
        if (m >= 5) {
            val n = d.integer(lockoutsKey)
            val minutes = listOf(1.0, 5.0, 30.0)[minOf(n, 2)]
            d.set(lockedUntilKey, nowDate() + minutes * 60)
            d.set(lockoutsKey, n + 1)
            d.set(missesKey, 0)
        } else {
            d.set(missesKey, m)
        }
        version++
    }
    fun clearMisses() { for (k in listOf(missesKey, lockedUntilKey, lockoutsKey)) d.remove(k); version++ }

    /** DEBUG `LUDUS_PIN=1234`: the grown-up PIN is already set. `LUDUS_PIN_RESET=1`: "Reset prizes
     *  PIN" was just turned on, so this launch clears the PIN and shows the reset notice (captures). */
    fun debugSeed() {
        if (!LudusDebug.isDebug) return
        LudusDebug.env("LUDUS_PIN")?.takeIf { it.isNotEmpty() }?.let { set(it) }
        if (LudusDebug.has("LUDUS_PIN_RESET")) d.set(resetKey, true)
    }
}

/** "The prizes PIN was reset on …" — on the prize board until a grown-up has seen it in grown-up mode. */
@Composable
fun PINResetNotice(date: Double) {
    Row(
        Modifier.fillMaxWidth()
            .drawBehind {
                val r = CornerRadius(10.dp.toPx())
                drawRoundRect(Color.Black.opacity(0.3f), cornerRadius = r)
                drawRoundRect(Fr.gold.opacity(0.6f), Offset(0.5.dp.toPx(), 0.5.dp.toPx()), Size(size.width - 1.dp.toPx(), size.height - 1.dp.toPx()),
                    r, style = Stroke(1.dp.toPx()))
            }
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        Symbol("exclamationmark.lock.fill", 17f, Fr.gold)
        LuText("Grown-ups: the prizes PIN was reset on ${abbreviatedDateTime(date)}.", luGaramond(14f, semibold = true), Fr.parchment,
            Modifier.weight(1f, fill = false))
    }
}

/** The sheet the grown-up screens slide up in (SwiftUI `.sheet`): the album dims behind it. */
@Composable
private fun GrownUpSheet(onDismiss: () -> Unit, content: @Composable (dismiss: () -> Unit) -> Unit) {
    val up = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    fun dismiss() {
        if (closing) return
        closing = true
        scope.launch { up.animateTo(0f, easeOut(0.25)); onDismiss() }
    }
    LaunchedEffect(Unit) { up.animateTo(1f, swiftSpring(0.4, 1.0)) }
    BackHandler { dismiss() }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = up.value }.background(Color.Black.opacity(0.4f))
            .clickable(remember { MutableInteractionSource() }, null) { dismiss() })
        val top = with(LocalDensity.current) { WindowInsets.safeDrawing.getTop(this).toDp() }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // A regular-width screen (a tablet): SwiftUI's `.sheet` is a form sheet — a card of about
            // 580 × 660 pt centred on the screen (measured on the iPad Pro 11" simulator), not a
            // full-width sheet from the top. It slides up from below the screen all the same.
            // The form sheet is presented by the system in real points, outside LudusStage's scaled
            // stage: test the real screen, and size the card in stage points (÷ the stage's scale).
            val cfg = LocalConfiguration.current
            val form = cfg.screenWidthDp >= 700 && cfg.screenHeightDp >= 700
            val k = if (maxWidth.value > 0f) cfg.screenWidthDp / maxWidth.value else 1f
            val screenH = constraints.maxHeight.toFloat()
            Box(
                (if (form) Modifier.align(Alignment.Center).size(minOf(580.dp / k, maxWidth - 20.dp), minOf(660.dp / k, maxHeight - 40.dp))
                // iOS's phone sheet starts 6 pt above the safe-area top, so it covers the screen's
                // header (which sits just below that top); the same rule here, or the album header
                // peeks out above the sheet once the status bar is hidden.
                else Modifier.fillMaxSize().padding(top = maxOf(top - 6.dp, 6.dp)))
                    .graphicsLayer { translationY = (1 - up.value) * (if (form) screenH else size.height) }
                    .clip(if (form) RoundedCornerShape(26.dp) else RoundedCornerShape(topStart = 38.dp, topEnd = 38.dp))
                    .background(Fr.parchment)
                    .clickable(remember { MutableInteractionSource() }, null) {},
            ) {
                // …and its contents are laid out in real points too (UIKit's sheet isn't scaled).
                if (form) {
                    val d = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(d.density / k, d.fontScale)) { content(::dismiss) }
                } else content(::dismiss)
            }
        }
    }
}

/**
 * A 4-digit grown-up PIN in front of `content`. The first time: a grown-up step (which also says how
 * to reset a forgotten PIN), then choose and repeat the PIN. Shared by every player
 * (LudusDefaults.standard), so one PIN covers the family.
 */
@Composable
fun GrownUpGate(dismiss: () -> Unit, content: @Composable () -> Unit) {
    var confirmed by remember { mutableStateOf(GrownUpPIN.saved != null || debugGrownUp == "pin") }
    var entry by remember { mutableStateOf("") }
    var first by remember { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf(debugGrownUp == "manage") }
    var wrong by remember { mutableStateOf(false) }
    var now by remember { mutableDoubleStateOf(nowDate()) }
    val saved = GrownUpPIN.saved

    // The Lyceum's quiet grown-up look: Cinzel heads and Garamond text, ink on parchment, the Pompeian
    // red for actions — calm and plain, clearly not a children's screen.
    @Composable
    fun cancel() {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Spacer(Modifier.weight(1f))
            LuText("Cancel", luGaramond(18f, semibold = true), Fr.frame,
                Modifier.clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = dismiss).testTag("grownup.cancel"))
        }
    }

    when {
        open -> content()
        !confirmed -> Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            cancel()
            Symbol("lock.shield.fill", 40f, Fr.frame)
            LuText("GROWN-UP MODE", luCinzel(22f, bold = true).tracking(2f), Fr.ink)
            LuText("Grown-up mode lets you write prizes, hand them out and give refunds. You'll choose a PIN of 4 digits that only grown-ups know.\n\nChildren: please go and fetch a grown-up!",
                luGaramond(18f), Fr.ink.opacity(0.85f), Modifier.padding(horizontal = 28.dp), align = TextAlign.Center)
            Column(Modifier.fillMaxWidth().padding(horizontal = 28.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LuText("If you forget the PIN", luCinzel(14f, bold = true).tracking(0.8f), Fr.frame)
                // (Android: the iOS Settings-app switch lives in Ludus's own settings, reached from Android's Settings.)
                LuText("Open the Settings app, tap Apps, then Ludus, then “Additional settings in the app”, and turn on “Reset prizes PIN”, then come back to Ludus. Ludus will show the date of any reset on the prize board until you've checked it here.",
                    luGaramond(15f), Fr.ink.opacity(0.75f))
                LuText("To stop children doing this themselves, use Google Family Link (parental controls) to manage this device.",
                    luGaramond(15f), Fr.ink.opacity(0.75f))
            }
            LuText("I'm a grown-up — choose a PIN", luGaramond(18f, semibold = true), Fr.parchment,
                Modifier.padding(top = 6.dp)
                    .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { confirmed = true }
                    .testTag("grownup.confirm")
                    .drawBehind {
                        drawRoundRect(Fr.frame, cornerRadius = CornerRadius(size.height / 2))
                        val sw = 1.5.dp.toPx()
                        drawRoundRect(Fr.gold, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), CornerRadius((size.height - sw) / 2), style = Stroke(sw))
                    }
                    .padding(horizontal = 22.dp, vertical = 11.dp))
        }
        else -> {
            LaunchedEffect(Unit) { while (true) { delay(5000); now = nowDate() } }
            val locked = now.let { GrownUpPIN.lockedUntil }
            val title = if (saved != null) "Grown-up PIN" else (if (first == null) "Choose a 4-digit grown-up PIN" else "Type it again")
            val hint = when {
                locked != null -> "Too many tries. Try again at ${shortTime(locked)}."
                saved == null -> if (wrong) "Those didn't match — choose it again." else "It keeps prizes in grown-up hands."
                else -> if (wrong) "That's not it — try again." else " "
            }
            fun press(k: String) {
                if (GrownUpPIN.lockedUntil != null) return
                if (k == "⌫") { if (entry.isNotEmpty()) entry = entry.dropLast(1); return }
                if (entry.length >= 4) return
                entry += k
                if (entry.length != 4) return
                val pin = GrownUpPIN.saved
                if (pin != null) {
                    if (entry == pin) { GrownUpPIN.clearMisses(); open = true } else {
                        wrong = true; entry = ""
                        GrownUpPIN.miss(); now = nowDate()
                    }
                } else if (first != null) {
                    if (entry == first) { GrownUpPIN.set(entry); GrownUpPIN.clearMisses(); open = true }
                    else { first = null; entry = ""; wrong = true }
                } else {
                    first = entry; entry = ""; wrong = false
                }
            }
            Column(
                Modifier.fillMaxSize().padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp), horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                cancel()
                LuText(title, luCinzel(19f, bold = true).tracking(0.8f), Fr.ink, Modifier.padding(horizontal = 16.dp), align = TextAlign.Center)
                LuText(hint, luGaramond(16f, semibold = wrong || locked != null), if (wrong || locked != null) Fr.frame else Fr.ink.opacity(0.7f),
                    Modifier.testTag("grownup.hint"), align = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    for (i in 0 until 4) Box(Modifier.size(16.dp).drawBehind {
                        drawCircle(if (i < entry.length) Fr.ink else Fr.ink.opacity(0.15f))
                        drawCircle(Fr.ink.opacity(0.35f), size.minDimension / 2 - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))
                    })
                }
                Column(Modifier.graphicsLayer { alpha = if (locked == null) 1f else 0.4f }, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    for (row in listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "⌫"))) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {     // GridItem(.fixed(84)): 8 pt between columns
                            for (k in row) Box(Modifier.width(84.dp).height(64.dp), contentAlignment = Alignment.Center) {
                                if (k.isNotEmpty()) Box(
                                    Modifier.size(76.dp, 64.dp)
                                        .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { press(k) }
                                        .semantics { contentDescription = if (k == "⌫") "Delete" else k }
                                        .testTag("pin.$k")
                                        .drawBehind {
                                            val r = 32.dp.toPx()
                                            drawCircle(Color.White.opacity(0.6f), r)
                                            drawCircle(Fr.gold.opacity(0.8f), r - 0.75.dp.toPx(), style = Stroke(1.5.dp.toPx()))
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    // ⌫ falls back to the system font, as on iOS (Android's fallback glyph draws ~1.5× bigger)
                                    LuText(k, luCinzel(if (k == "⌫") 19f else 28f), Fr.ink)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** A section head in the grown-up screens. */
@Composable
private fun GrownUpHeader(text: String) {
    LuText(text.uppercase(), luCinzel(12f, bold = true).tracking(1.2f), Fr.frame, Modifier.padding(start = 20.dp, bottom = 8.dp, top = 6.dp))
}

/** An inset-grouped section (iOS `List` row group): white rounded card, rows with hairlines. */
@Composable
private fun GrownUpSection(header: String?, rows: List<@Composable () -> Unit>) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        if (header != null) GrownUpHeader(header)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White)) {
            rows.forEachIndexed { i, r ->
                // iOS inset-grouped rows: ~14 pt above and below, never shorter than 53 pt with 17 pt Garamond
                Box(Modifier.fillMaxWidth().heightIn(min = 53.dp).padding(horizontal = 20.dp, vertical = 14.dp), contentAlignment = Alignment.CenterStart) { r() }
                // iOS 27 insets the hairline on both sides (it stops 20 pt short of the card's right edge too)
                if (i < rows.size - 1) Box(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(0.5.dp).background(Color.Black.opacity(0.15f)))
            }
        }
    }
}

private val sysText = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium)

/** iOS `Stepper`'s − | + control. */
@Composable
private fun StepperControl(onMinus: () -> Unit, onPlus: () -> Unit, minusOK: Boolean, plusOK: Boolean, tag: String) {
    Row(Modifier.height(32.dp).clip(RoundedCornerShape(16.dp)).background(colorHex(0x767680).opacity(0.12f)), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(47.dp).height(32.dp).clickable(enabled = minusOK, onClick = onMinus).testTag("$tag.minus"), contentAlignment = Alignment.Center) {
            LuText("−", TextStyle(fontSize = 22.sp), if (minusOK) Color.Black else Color.Black.opacity(0.25f))
        }
        Box(Modifier.width(1.dp).height(18.dp).background(Color.Black.opacity(0.15f)))
        Box(Modifier.width(47.dp).height(32.dp).clickable(enabled = plusOK, onClick = onPlus).testTag("$tag.plus"), contentAlignment = Alignment.Center) {
            LuText("+", TextStyle(fontSize = 22.sp), if (plusOK) Color.Black else Color.Black.opacity(0.25f))
        }
    }
}

/** Grown-up mode: write prizes, hand out (or refund) claimed ones. */
@Composable
private fun PrizeManager(dismiss: () -> Unit) {
    val book = PrizeBook.shared
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("🎁") }
    var cost by remember { mutableIntStateOf(150) }
    var silver by remember { mutableStateOf(true) }
    var resetNotice by remember { mutableStateOf(GrownUpPIN.resetNotice) }
    val emojis = listOf("🎁", "🍝", "🍦", "🎬", "⏰", "🌙", "🛝", "📕", "🧸", "🎮", "🧹", "🚲", "🎨", "⚽", "🏊", "🍕")
    val body = luGaramond(17f)
    val secondary = Fr.ink.opacity(0.55f)

    Column(Modifier.fillMaxSize()) {
        // the toolbar: PRIZES in the middle, Done on the right
        Box(Modifier.fillMaxWidth().height(72.dp).padding(horizontal = 16.dp)) {
            LuText("PRIZES", luCinzel(18f, bold = true).tracking(2f), Fr.frame, Modifier.align(Alignment.Center))
            LuText("Done", luGaramond(18f, semibold = true), Fr.ink,
                Modifier.align(Alignment.CenterEnd)
                    .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = dismiss)
                    .testTag("grownup.done")
                    .drawBehind {
                        drawRoundRect(colorHex(0xfbf3df), cornerRadius = CornerRadius(size.height / 2))
                        drawRoundRect(Fr.gold.opacity(0.5f), cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.dp.toPx()))
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp))
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).padding(bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
            resetNotice?.let { whenAt ->
                GrownUpSection("PIN reset", listOf(
                    { LuText("The prizes PIN was reset from the settings on ${abbreviatedDateTime(whenAt)}. If that wasn't you, a child may have reset it: check the prizes and claims below.", body, Fr.ink) },
                    { LuText("OK, I've checked", body, Fr.frame, Modifier.clickable { GrownUpPIN.dismissResetNotice(); resetNotice = null }) },
                ))
            }
            if (book.pending.isNotEmpty()) {
                GrownUpSection("Waiting for you", book.pending.map { c -> @Composable {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LuText(c.emoji, sysFont(17f))
                            Column(Modifier.weight(1f)) {
                                LuText(c.name, body, Fr.ink)
                                c.playerName?.let { LuText(it, luGaramond(14f), secondary) }
                            }
                            LuText("Given ✓", luGaramond(17f, semibold = true), Color.White,
                                Modifier.clickable { book.markGiven(c) }.testTag("grownup.given")
                                    .drawBehind { drawRoundRect(Fr.leaf, cornerRadius = CornerRadius(size.height / 2)) }
                                    .padding(horizontal = 14.dp, vertical = 7.dp))
                        }
                        val cst = c.cost
                        if (cst != null && book.canRefund(c)) {
                            LuText("Refund $cst ${if (c.silver == true) "silver" else "gold"}", luGaramond(15f, semibold = true), Fr.frame,
                                Modifier.clickable { book.refund(c) }.testTag("grownup.refund"))
                        } else if (cst != null) {
                            LuText("This player was removed, so there's no one to refund.", luGaramond(15f), secondary)
                        }
                    }
                } })
            }
            GrownUpSection("Add a prize", listOf(
                {
                    Box {
                        if (name.isEmpty()) LuText("Prize (e.g. Pick tonight's dinner)", body, Fr.ink.opacity(0.3f))
                        BasicTextField(name, { name = it }, Modifier.fillMaxWidth().testTag("grownup.name"), textStyle = body.copy(color = Fr.ink),
                            singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                    }
                },
                {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (e in emojis) Box(
                            // iOS: a 22-pt emoji (≈25 wide) padded 4 all round — 33 × 34, eight to a row.
                            Modifier.size(33.dp, 34.dp).drawBehind { if (e == emoji) drawCircle(Fr.gold.opacity(0.45f)) }
                                .clickable(remember { MutableInteractionSource() }, null) { emoji = e },
                            contentAlignment = Alignment.Center,
                        ) { LuText(e, sysFont(22f)) }
                    }
                },
                {
                    // the segmented "Paid in" picker
                    Row(Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(18.dp)).background(colorHex(0x767680).opacity(0.12f)).padding(3.dp)) {
                        for ((v, label) in listOf(true to "Silver (everyday)", false to "Gold (big prizes)")) {
                            Box(
                                Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(15.dp))
                                    .background(if (silver == v) Color.White else Color.Transparent)
                                    .clickable { if (silver != v) { silver = v; cost = if (v) 150 else 5 } }
                                    .testTag(if (v) "grownup.silver" else "grownup.gold"),
                                contentAlignment = Alignment.Center,
                            ) { LuText(label, sysText, Color.Black, maxLines = 1) }
                        }
                    }
                },
                {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LuText(if (silver) "Costs $cost silver" else "Costs $cost gold", body, Fr.ink, Modifier.weight(1f))
                        val lo = if (silver) 10 else 1
                        val hi = if (silver) 3000 else 60
                        val step = if (silver) 10 else 1
                        StepperControl({ cost = max(lo, cost - step) }, { cost = minOf(hi, cost + step) }, cost > lo, cost < hi, "grownup.cost")
                    }
                },
                {
                    val ok = name.trim().isNotEmpty()
                    LuText("Add prize", body, if (ok) Fr.frame else Fr.ink.opacity(0.3f),
                        Modifier.fillMaxWidth().clickable(enabled = ok) {
                            book.add(FamilyPrize(name = name.trim(), emoji = emoji, cost = cost, silver = silver))
                            name = ""
                        }.testTag("grownup.add"))
                },
            ))
            val ideas = PrizeBook.suggestions.filter { s -> book.prizes.none { it.name == s.name } }
            if (ideas.isNotEmpty()) GrownUpSection("Ideas — tap to add", ideas.map { s -> @Composable {
                Row(Modifier.fillMaxWidth().clickable { book.add(s) }.testTag("grownup.idea.${s.name}"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    LuText(s.emoji, sysFont(17f))
                    LuText(s.name, body, Fr.frame, Modifier.weight(1f))
                    LuText("${s.cost} ${if (s.isSilver) "silver" else "gold"}", body, Fr.frame.opacity(0.55f))
                }
            } })
            if (book.prizes.isNotEmpty()) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    GrownUpHeader("Prizes for the whole family (swipe to remove)")
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White)) {
                        book.prizes.forEachIndexed { i, p ->
                            androidx.compose.runtime.key(p.id) { FamilyPrizeRow(p, book, body) }
                            if (i < book.prizes.size - 1) Box(Modifier.padding(start = 20.dp).fillMaxWidth().height(0.5.dp).background(Color.Black.opacity(0.15f)))
                        }
                    }
                }
            }
            GrownUpSection(null, listOf({
                LuText("Silver: 12 for each level a child plays at their own best (6 for a level below it), paid out a coin at a time as they answer, plus 5–10 for each level climbed — roughly 250–400 on a day of play, so silver suits everyday prizes. Gold comes only from laurels (1 for bronze, 2 more for silver, 3 more for gold: up to 6 a game, 240 in all), so gold suits big ones. Every player shares this list; each claim shows who made it.",
                    luGaramond(15f), secondary)
            }))
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun FamilyPrizeRow(p: FamilyPrize, book: PrizeBook, body: TextStyle) {
    val state = rememberSwipeToDismissBoxState(confirmValueChange = { v ->
        if (v == SwipeToDismissBoxValue.EndToStart) { book.remove(p); true } else false
    })
    SwipeToDismissBox(state, enableDismissFromStartToEnd = false, backgroundContent = {
        Box(Modifier.fillMaxSize().background(colorHex(0xff3b30)).padding(end = 20.dp), contentAlignment = Alignment.CenterEnd) {
            LuText("Delete", TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Medium), Color.White)
        }
    }) {
        Row(Modifier.fillMaxWidth().heightIn(min = 53.dp).background(Color.White).padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            LuText(p.emoji, sysFont(17f))
            LuText(p.name, body, Fr.ink, Modifier.weight(1f))
            LuText("${p.cost} ${if (p.isSilver) "silver" else "gold"}", body, Fr.ink)
            val lo = if (p.isSilver) 10 else 1
            val hi = if (p.isSilver) 3000 else 60
            val step = if (p.isSilver) 10 else 1
            StepperControl({ book.update(p.copy(cost = max(lo, p.cost - step))) }, { book.update(p.copy(cost = minOf(hi, p.cost + step))) },
                p.cost > lo, p.cost < hi, "grownup.prize")
        }
    }
}

/** A small "Grown-ups" control: hold to open (a gilt ring fills) — 2 seconds, or 3 before any PIN is set. */
@Composable
fun GrownUpHold(modifier: Modifier = Modifier, action: () -> Unit) {
    val ring = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val seconds = if (GrownUpPIN.saved == null) 3.0 else 2.0
    val latest = remember { arrayOfNulls<Any>(2) }
    latest[0] = seconds; latest[1] = action
    Row(
        modifier
            .height(34.dp)
            .drawBehind {
                drawRoundRect(Color.Black.opacity(0.35f), cornerRadius = CornerRadius(size.height / 2))
                drawRoundRect(Fr.gold.opacity(0.4f), Offset(0.5.dp.toPx(), 0.5.dp.toPx()), Size(size.width - 1.dp.toPx(), size.height - 1.dp.toPx()),
                    CornerRadius(size.height / 2), style = Stroke(1.dp.toPx()))
            }
            // One TalkBack button (a TalkBack user can't hold): activating it opens the PIN keypad, so
            // the PIN, not the hold, keeps it in grown-up hands.
            .semantics(mergeDescendants = true) {
                contentDescription = "Grown-ups"
                // iOS's hint: "Opens grown-up mode to manage prizes. Needs the grown-up PIN." (TalkBack
                // reads an action label as "double-tap to …")
                onClick(label = "open grown-up mode to manage prizes. Needs the grown-up PIN") { action(); true }
            }
            .testTag("prize-grownups")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val secs = latest[0] as Double
                    scope.launch { ring.animateTo(1f, linear(secs)) }
                    val slop = 30.dp.toPx()
                    val held = withTimeoutOrNull(ms(secs)) {
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed || (c.position - down.position).getDistance() > slop) break
                        }
                        false
                    } == null
                    scope.launch { ring.animateTo(0f, easeOut(0.2)) }
                    if (held) {
                        @Suppress("UNCHECKED_CAST") (latest[1] as () -> Unit)()
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                        }
                    }
                }
            }
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(20.dp).drawBehind {
            val sw = 2.dp.toPx()
            val r = size.minDimension / 2 - sw / 2
            drawCircle(Fr.gold.opacity(0.3f), r, style = Stroke(sw))
            if (ring.value > 0f) drawArc(Fr.gold, -90f, 360f * ring.value, false, Offset(sw / 2, sw / 2), Size(2 * r, 2 * r),
                style = Stroke(sw, cap = StrokeCap.Round))
        }, contentAlignment = Alignment.Center) { Symbol("lock.fill", 9f, Fr.gold, weight = FontWeight.Bold) }
        LuText("Grown-ups", luGaramond(14f, semibold = true), Fr.parchment.opacity(0.85f))
    }
}
