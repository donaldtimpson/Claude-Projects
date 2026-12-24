package com.timpsonlyceum.ludus.album

import com.timpsonlyceum.ludus.core.ludusSafeInsets
import com.timpsonlyceum.ludus.core.backdropBlur
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.LudusImage
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.bleedFill
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luCinzel
import com.timpsonlyceum.ludus.core.luGaramond
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.rememberAmbientTime
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.villa.Fr
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// MARK: - A new card's reveal, and answering its question (gilding a grey card, or polishing) (RecallView.swift)
//
// A card that has just arrived (bought, or a laurel's gift) is SHOWN first: a little fanfare, the
// card face up in full colour with its name, its rarity and its fact, read aloud. "Make it gold!" then
// turns it over and asks its question — spoken, with picture choices: 2 for a child new to the
// arcade, up to 4 later (`Album.choiceCount`). A right answer turns the card over GOLD. A miss is
// gentle: no buzzer — the right answer lights up and is read out, and the card can be tried again
// after the next game. A polishing round asks up to five tarnished cards in a row (no reveal: that's
// the review) and pays 2 silver for each one polished.

/** Cards to ask about: one to gild (often straight after buying it), or a polishing round of up to 5. */
data class RecallRequest(
    val cards: List<AlbumCard>,
    val polish: Boolean = false,
    val justBought: Boolean = false,
    val gift: Boolean = false,              // a laurel's gift: shown with its own fanfare before the question
    val id: Long = nextRecallID++,
)
private var nextRecallID = 0L

@Composable
fun RecallView(book: AlbumBook, request: RecallRequest, onDone: () -> Unit) {
    var index by remember { mutableIntStateOf(0) }
    var choices by remember { mutableStateOf(emptyList<AlbumChoice>()) }
    var picked by remember { mutableStateOf<AlbumChoice?>(null) }
    var revealing by remember { mutableStateOf(false) }
    var right by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var burst by remember { mutableIntStateOf(0) }
    val pop = remember { Animatable(0.6f) }

    val card = request.cards[min(index, request.cards.size - 1)]
    val answered = picked != null
    val gotIt = picked == card.a
    val faceUp = revealing || answered

    /** The question names this choice as a whole word ("…the flag of Japan?"; not the C in "Caesar's"). */
    fun namedInQuestion(ch: AlbumChoice) = ch.pic.isNotEmpty() && Album.names(card.q, ch.text)

    fun speakQuestion() {
        var line = card.q
        if (choices.none { namedInQuestion(it) }) {
            // pictures help, but a pre-reader hears the choices too
            val words = choices.map { it.text }
            line += " " + words.dropLast(1).joinToString(", ") + (if (words.size > 1) ", or " else "") + (words.lastOrNull() ?: "") + "?"
        }
        AlbumVoice.say(line)
    }

    fun deal() {
        val c = request.cards[min(index, request.cards.size - 1)]
        var count = Album.choiceCount
        LudusDebug.int("LUDUS_CHOICES")?.let { count = it }   // screenshots
        val n = max(2, min(count, c.w.size + 1))
        choices = (listOf(c.a) + c.w.take(n - 1)).diceShuffled()
        picked = null
        if (request.justBought || request.gift) {
            // the reveal: a fanfare, the card face up, its name and fact read out
            revealing = true
            burst += 1
            Sfx.play(SfxKind.win); Haptics.success()
            Main.after(0.25) { Sfx.play(SfxKind.sparkle) }
            AlbumVoice.say((if (request.gift) "A gift for winning a laurel! " else "") + "${c.name}! ${c.fact}")
        } else {
            revealing = false
            speakQuestion()
        }
    }

    /** From the reveal to the question: the card turns over. */
    fun ask() {
        if (!revealing) return
        Sfx.play(SfxKind.whoosh)
        revealing = false
        speakQuestion()
    }

    fun pageJustCompleted(): Boolean =
        picked == card.a && !request.polish && book.gildedCount(card.page) == AlbumData.cards(card.page).size

    fun pick(ch: AlbumChoice) {
        if (picked != null || revealing) return
        val ok = ch == card.a
        picked = ch
        book.answer(card, ok)
        if (ok) {
            right += 1
            Sfx.play(SfxKind.win); Haptics.success()
            burst += 1
            // polishing pays as it goes: 2 silver for each card made to shine again
            if (request.polish) {
                book.payPolish(Album.polishPay)
                Main.after(0.3) { Sfx.play(SfxKind.coin) }
            }
            AlbumVoice.say((if (request.polish) "Shining again! Two silver coins. " else "Yes! It's gold! ") + card.fact +
                (if (pageJustCompleted()) " And that finishes the page!" else ""))
        } else {
            Sfx.play(SfxKind.tick); Haptics.light()
            AlbumVoice.say("It's ${card.a.text}. ${card.fact}" + (if (request.polish) "" else " Try again after your next game!"))
        }
    }

    fun close() {
        AlbumVoice.stop()
        onDone()
    }

    val polishedWords = if (right == 1) "1 card" else "$right cards"

    fun next() {
        if (index + 1 < request.cards.size) {
            index += 1
            deal()
        } else if (request.polish && request.cards.size > 1) {
            finished = true
            AlbumVoice.say(if (right == 0) "Good try! Polish them another day."
                else "You polished $polishedWords! ${right * Album.polishPay} silver coins.")
        } else {
            close()
        }
    }

    LaunchedEffect(Unit) {
        deal()
        launch { pop.animateTo(1f, swiftSpring(0.5, 0.6)) }
        // LUDUS_RECALL_ANSWER=right|wrong answers the first question by itself (for screenshots);
        // LUDUS_RECALL_ASK=1 skips straight past the reveal to the question.
        if (LudusDebug.has("LUDUS_RECALL_ASK") || LudusDebug.has("LUDUS_RECALL_ANSWER")) {
            Main.after(1.2) { if (revealing) ask() }
        }
        LudusDebug.env("LUDUS_RECALL_ANSWER")?.let { a ->
            Main.after(2.6) {
                val c = request.cards[min(index, request.cards.size - 1)]
                pick(if (a == "right") c.a else (choices.firstOrNull { it != c.a } ?: c.a))
            }
        }
    }
    BackHandler { close() }

    val heading = when {
        request.polish -> if (request.cards.size > 1) "Polish ${index + 1} of ${request.cards.size}" else "Polish this card"
        revealing -> if (request.gift) (if (request.cards.size > 1) "Laurel gift ${index + 1} of ${request.cards.size}" else "A gift for your laurel!") else "A new card!"
        else -> "Make it gold"
    }
    val look = when {
        revealing -> CardLook.fresh
        answered && gotIt -> CardLook.gold
        else -> if (request.polish) CardLook.tarnished else CardLook.grey
    }

    @Composable
    fun speaker(action: () -> Unit) {
        Box(Modifier.size(44.dp).drawBehind { drawCircle(Color.White.opacity(0.1f)) }
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = action)
            .semantics { contentDescription = "Say it again" }, contentAlignment = Alignment.Center) {
            Symbol("speaker.wave.2.fill", 17f, Fr.gold, weight = FontWeight.Bold)
        }
    }

    @Composable
    fun topBar() {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            LuText(heading.uppercase(), luCinzel(15f, bold = true).tracking(1.4f), Fr.gold, Modifier.weight(1f), maxLines = 1)
            Box(Modifier.size(44.dp).drawBehind { drawCircle(Color.White.opacity(0.12f)) }
                .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { close() }
                .semantics { contentDescription = "Close" }.testTag("recall.close"), contentAlignment = Alignment.Center) {
                Symbol("xmark", 16f, Fr.parchment.opacity(0.8f), weight = Heavy)
            }
        }
    }

    /** The card: face up while it's being shown or once answered, face down while its question is
     *  asked (its picture and name would give the answer away). Rays turn behind a new card. */
    @Composable
    fun cardStage(width: Float) {
        val w by animateFloatAsState(width, swiftSpring(0.5, 0.8), label = "cardW")
        val flip by animateFloatAsState(if (faceUp) 1f else 0f, swiftSpring(0.55, 0.8), label = "flip")
        val showRays = revealing || (answered && gotIt)
        val raysAlpha by animateFloatAsState(if (showRays) (if (revealing) 0.9f else 0.6f) else 0f, easeInOut(0.35), label = "rays")
        Box(Modifier.size(w.dp, (w * 1.4f).dp), contentAlignment = Alignment.Center) {
            // drawn behind, outside the card's own size (it never widens the layout)
            if (raysAlpha > 0.01f) Rays(Modifier.requiredSize((w * 2.4f).dp).graphicsLayer { alpha = raysAlpha })
            Box(Modifier.graphicsLayer {
                val s = pop.value
                scaleX = s; scaleY = s
            }, contentAlignment = Alignment.Center) {
                CardBack(w, Modifier.graphicsLayer {
                    rotationY = 180f * flip; cameraDistance = 14 * density; alpha = (1 - flip).coerceIn(0f, 1f)
                })
                AlbumCardView(card, look, Modifier.graphicsLayer {
                    rotationY = 180f * flip + 180f; cameraDistance = 14 * density; alpha = flip.coerceIn(0f, 1f)
                }, width = w)
                if (burst > 0) key(burst) { SparkleBurst() }
            }
        }
    }

    @Composable
    fun choiceGrid(tall: Boolean) {
        val hide = choices.any { namedInQuestion(it) }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for (row in choices.chunked(2)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (ch in row) Box(Modifier.weight(1f).albumPress { pick(ch) }.testTag(if (ch == card.a) "recall.right" else "recall.wrong")) {
                        ChoiceTile(ch, tall = tall, hideLabel = ch.pic.isNotEmpty() && hide)
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    @Composable
    fun reveal() {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            LuText(card.name, luCinzel(26f, bold = true), colorHex(0xfff0c2), maxLines = 2, minimumScaleFactor = 0.7f, align = TextAlign.Center)
            RarityTag(card.tier)
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LuText(card.fact, luGaramond(20f, semibold = true), Fr.parchment.opacity(0.95f), Modifier.weight(1f, fill = false), align = TextAlign.Center)
                speaker { AlbumVoice.say("${card.name}. ${card.fact}") }
            }
            Row(
                Modifier.padding(top = 4.dp)
                    .albumPress { ask() }
                    .testTag("recall.makeGold")
                    .dropShadow(CircleShape, Fr.gold.opacity(0.5f), 8.dp)
                    .height(54.dp)
                    .drawBehind { drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xfff0b0), Fr.gold)), cornerRadius = CornerRadius(size.height / 2)) }
                    .padding(horizontal = 30.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                LuText(if (request.polish) "POLISH IT" else "MAKE IT GOLD!", luCinzel(17f, bold = true).tracking(1f), Fr.frameDeep, maxLines = 1)
                Symbol("arrow.right", 15f, Fr.frameDeep, weight = Heavy)
            }
            LuText("Answer its question to turn it gold.", luGaramond(15f, semibold = true), Fr.gold.opacity(0.9f), align = TextAlign.Center)
        }
    }

    @Composable
    fun goldButton(title: String, tag: String, action: () -> Unit) {
        Box(Modifier.height(52.dp).clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = action).testTag(tag)
            .drawBehind { drawRoundRect(Fr.gold, cornerRadius = CornerRadius(size.height / 2)) }.padding(horizontal = 34.dp),
            contentAlignment = Alignment.Center) {
            LuText(title, luCinzel(16f, bold = true).tracking(1f), Fr.frameDeep, maxLines = 1)
        }
    }

    @Composable
    fun result() {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Symbol(if (gotIt) "checkmark.seal.fill" else "lightbulb.fill", 22f, if (gotIt) colorHex(0x8fd18a) else Fr.gold, weight = FontWeight.Bold)
                LuText(if (gotIt) (if (request.polish) "Shining again! +${Album.polishPay} silver" else "Yes! It's gold!") else "It's ${card.a.text}.",
                    luCinzel(19f, bold = true), Fr.parchment, Modifier.weight(1f, fill = false), align = TextAlign.Center)
            }
            if (!gotIt) {
                // every miss shows the right answer, picture and words
                // iOS's frame(minHeight: 96, maxHeight: 124) is offered more here, so the tile is 124 tall
                Box(Modifier.widthIn(max = 220.dp)) { ChoiceTile(card.a, tall = false, markRight = true, fullHeight = true) }
            }
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LuText(card.fact, luGaramond(19f, semibold = true), Fr.parchment.opacity(0.92f), Modifier.weight(1f, fill = false), align = TextAlign.Center)
                speaker { AlbumVoice.say(card.fact) }
            }
            if (!gotIt && !request.polish) {
                LuText("No coins lost. Try this card again after your next game!", luGaramond(15f, semibold = true), Fr.gold, align = TextAlign.Center)
            }
            if (pageJustCompleted()) {
                LuText("★ Page complete — the room is gilded! ★", luCinzel(15f, bold = true), colorHex(0xffe07a), align = TextAlign.Center)
            }
            Box(Modifier.padding(top = 4.dp)) {
                goldButton(if (index + 1 < request.cards.size) "NEXT CARD" else "DONE", "recall.next") { next() }
            }
        }
    }

    @Composable
    fun words(wide: Boolean) {
        when {
            revealing -> reveal()
            !answered -> Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LuText(card.q, luGaramond(if (wide) 24f else 21f, semibold = true), Fr.parchment, Modifier.weight(1f, fill = false), align = TextAlign.Center)
                    speaker { speakQuestion() }
                }
                choiceGrid(true)
            }
            else -> result()
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize()
            // The material: iOS blurs the album away. Blurred here too (Android 12+); else a plain tint hides it.
            .backdropBlur(0.dp, 30.dp, bleed = true)
            .bleedFill(if (com.timpsonlyceum.ludus.core.backdropActive()) com.timpsonlyceum.ludus.core.GlassMaterial else colorHex(0x2a2522).opacity(0.97f))
            .bleedFill(colorHex(0x1a0805).opacity(0.86f))
            .clickable(remember { MutableInteractionSource() }, null) {},
    ) {
        val sw = maxWidth.value
        val sh = maxHeight.value
        val wide = sw > sh && sw >= 700
        Box(Modifier.fillMaxSize().windowInsetsPadding(ludusSafeInsets)) {
            if (finished) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Symbol("sparkles", 44f, colorHex(0xffe07a), weight = FontWeight.Bold)
                    LuText(if (right == 0) "Good try!" else "You polished $polishedWords!", luCinzel(22f, bold = true), Fr.parchment)
                    if (right > 0) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        LudusImage("CoinSilver", Modifier.size(26.dp))
                        LuText("+${right * Album.polishPay}", luCinzel(24f, bold = true), Fr.parchment)
                    }
                    goldButton("DONE", "recall.done") { close() }
                }
            } else if (wide) {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.padding(horizontal = 28.dp).padding(top = 12.dp)) { topBar() }
                    Row(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 28.dp), horizontalArrangement = Arrangement.spacedBy(36.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width((sw * 0.36f).dp), contentAlignment = Alignment.Center) { cardStage(min(300f, sh * 0.42f)) }
                        Box(Modifier.weight(1f).widthIn(max = 600.dp)) { words(true) }
                    }
                }
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Column(
                        Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 18.dp).padding(top = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        topBar()
                        cardStage(if (revealing) min(200f, sw * 0.5f) else 132f)
                        words(false)
                    }
                }
            }
        }
    }
}

/** Slow-turning gold rays behind a card being shown off (a turn every 40 s, 15 fps steps). */
@Composable
fun Rays(modifier: Modifier = Modifier) {
    val time = rememberAmbientTime(15.0, paused = false)
    val still = LudusMotion.reduced
    Canvas(modifier.graphicsLayer { rotationZ = if (still) 0f else ((time.value % 40.0) / 40.0 * 360).toFloat() }) {
        val c = center
        val r = min(size.width, size.height) / 2
        val brush = Brush.radialGradient(listOf(colorHex(0xffe07a).opacity(0.55f), Color.Transparent), c, r)
        for (i in 0 until 16) {
            val a = i / 16.0 * 2 * PI
            val p = Path().apply {
                moveTo(c.x, c.y)
                lineTo(c.x + cos(a - 0.09).toFloat() * r, c.y + sin(a - 0.09).toFloat() * r)
                lineTo(c.x + cos(a + 0.09).toFloat() * r, c.y + sin(a + 0.09).toFloat() * r)
                close()
            }
            drawPath(p, brush)
        }
    }
}

/** "Common", "Rare"… in the tier's own colour, with its gems. */
@Composable
fun RarityTag(tier: CardTier) {
    val ink = CardRarity.ink(tier)
    Row(
        Modifier.drawBehind {
            drawRoundRect(Color.Black.opacity(0.35f), cornerRadius = CornerRadius(size.height / 2))
            drawRoundRect(ink.opacity(0.7f), Offset(0.5f * density, 0.5f * density), Size(size.width - density, size.height - density),
                CornerRadius(size.height / 2), style = Stroke(density))
        }.padding(horizontal = 12.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        RarityGems(tier, 9f)
        LuText(tier.title.uppercase(), luCinzel(12f, bold = true).tracking(1.6f), ink, maxLines = 1)
    }
}

/** One answer: its picture (if any) above its words, on a parchment tile. */
@Composable
fun ChoiceTile(choice: AlbumChoice, tall: Boolean = true, markRight: Boolean = false, hideLabel: Boolean = false, fullHeight: Boolean = false) {
    val hasPic = choice.pic.isNotEmpty()
    // a number picture already says what its label would ("10" over 10¢)
    val picSaysIt = choice.pic.startsWith("n:") && choice.pic.drop(2).contains(choice.text)
    val showText = !(hasPic && (hideLabel || picSaysIt))
    Column(
        Modifier.fillMaxWidth()
            .then(if (tall) Modifier.height(150.dp) else if (fullHeight) Modifier.height(124.dp) else Modifier.heightIn(min = 96.dp, max = 124.dp))
            .dropShadow(RoundedCornerShape(16.dp), Color.Black.opacity(0.3f), 4.dp, y = 3.dp)
            .drawBehind {
                val r = 16.dp.toPx()
                drawRoundRect(Fr.parchment, cornerRadius = CornerRadius(r))
                val sw = (if (markRight) 4f else 2f).dp.toPx()
                drawRoundRect(if (markRight) colorHex(0x5fb35a) else Fr.gold, cornerRadius = CornerRadius(r), style = Stroke(sw))
            }
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (hasPic) {
            val tintMul = choice.pic.startsWith("n:") || choice.pic.startsWith("s:") || choice.pic.startsWith("m:")
            CardArt(choice.pic, Modifier.fillMaxWidth().height((if (tall) (if (hideLabel || picSaysIt) 110f else 86f) else 60f).dp)
                .colorMultiply(if (tintMul) Fr.frame else Color.White), tint = Fr.frame, onLight = true)
        }
        if (showText) {
            LuText(choice.text,
                if (hasPic) luCinzel(15f, bold = true) else luGaramond(if (graphemes(choice.text) < 14) 26f else 19f, semibold = true),
                Fr.ink, maxLines = if (hasPic) 2 else 3, minimumScaleFactor = 0.7f, align = TextAlign.Center)
        }
    }
}
