package com.timpsonlyceum.lyceum.ui.screens

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.drills.*
import com.timpsonlyceum.lyceum.ui.components.*
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Draws the next problem, avoiding the last three identities (a region id for
 * the map drills, whose prompt is constant). Capped so a tiny domain can't spin.
 */
fun nextProblem(def: DrillDef, level: Int, recent: MutableList<String>): DrillProblem {
    var p = def.generate(level)
    var tries = 0
    while (recent.contains(p.identity) && tries < 8) {
        p = def.generate(level)
        tries++
    }
    recent += p.identity
    if (recent.size > 3) recent.removeAt(0)
    return p
}

/** "Name the…" drills (a highlighted-map diagram): Rapid-Fire style blink and advance. */
internal val DrillProblem.isIdentify get() = diagram is DrillDiagram.GeoMap
/** "Where's the…" drills: tap the region on the map. */
internal val DrillProblem.isLocate get() = input is DrillInput.MapTap

/**
 * A Practice run — iOS `DrillRunnerView`'s runner and summary. Math drills hold
 * the result until a tap; the geography drills auto-advance after a beat (the
 * map *is* the question); numeric answers submit themselves at the answer's
 * digit count, so there is no Check button.
 */
@Composable
fun PracticeRunner(
    def: DrillDef,
    config: PracticeConfig,
    userId: String,
    auth: AuthViewModel,
    onClose: () -> Unit,
    onSignIn: () -> Unit,
    onImmersive: (Boolean) -> Unit,
    onAgain: () -> Unit,
) {
    val level = config.level
    val count = config.count
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val recent = remember(config) { mutableListOf<String>() }

    var problem by remember(config) { mutableStateOf(nextProblem(def, level, recent)) }
    var answered by remember(config) { mutableIntStateOf(0) }
    var correctCount by remember(config) { mutableIntStateOf(0) }
    var streak by remember(config) { mutableIntStateOf(0) }
    var bestStreak by remember(config) { mutableIntStateOf(0) }
    var entry by remember(config) { mutableStateOf("") }
    var choice by remember(config) { mutableStateOf<Int?>(null) }
    var tapped by remember(config) { mutableStateOf<String?>(null) }
    var revealed by remember(config) { mutableStateOf(false) }
    var wasCorrect by remember(config) { mutableStateOf(false) }
    var finished by remember(config) { mutableStateOf(false) }
    var flash by remember(config) { mutableStateOf<Boolean?>(null) }
    var locked by remember(config) { mutableStateOf(false) }
    // The question on screen, 1-based. `answered` counts it as soon as it's answered, so
    // while its result is showing (or flashing) the counter must not run ahead to the next.
    val questionNumber = (if (revealed || locked) answered else answered + 1).coerceIn(1, count)

    SideEffect { onImmersive(def.landscape && !finished) }

    fun generate() {
        problem = nextProblem(def, level, recent)
        entry = ""
        choice = null
        tapped = null
        revealed = false
        flash = null
        locked = false
    }

    fun next() {
        if (answered >= count) {
            // Homework: a flawless run earns the lesson's ✦ (on-device, honour system).
            if (def.homeworkLength != null && correctCount == count) DrillStore.markAced(userId, def.slug)
            recordDrillSession(
                auth, def.slug, level, answered, correctCount, bestStreak, "count",
                ((System.currentTimeMillis() - config.startedAt) / 1000).toInt(),
            )
            finished = true
        } else {
            generate()
        }
    }

    fun reveal(correct: Boolean) {
        wasCorrect = correct
        answered++
        if (correct) {
            correctCount++; streak++; bestStreak = maxOf(bestStreak, streak)
            DrillHaptics.success(view)
        } else {
            streak = 0
            DrillHaptics.error(view)
        }
        val token = problem.id
        when {
            problem.isIdentify -> {
                // Exactly like Rapid Fire: blink, hold briefly (no reveal, no card), advance.
                locked = true
                flash = correct
                scope.launch {
                    delay(if (correct) 140 else 420)
                    flash = null
                    locked = false
                    if (problem.id == token) next()
                }
            }
            problem.isLocate -> {
                // The green/red map reveal, held a beat, then on (an early tap skips).
                revealed = true
                flash = correct
                scope.launch { delay(450); if (revealed) flash = null }
                scope.launch {
                    delay(if (correct) 700 else 1400)
                    if (revealed && problem.id == token) next()
                }
            }
            else -> revealed = true   // math and grammar: tap to continue
        }
    }

    if (finished) {
        DrillSummary(def, correctCount, count, bestStreak, auth.isSignedIn, onSignIn, onAgain)
        return
    }

    val p = problem
    val input = p.input
    if (def.landscape && input is DrillInput.MapTap) {
        LocateScreen(
            kind = input.kind, targetId = p.dedupeKey.orEmpty(), prompt = p.prompt,
            revealed = revealed, tappedId = tapped, flash = flash,
            resultOK = wasCorrect, resultDetail = if (wasCorrect) null else p.explanation,
            onAdvanceTap = { next() },
            onTap = { id ->
                if (!revealed) {
                    tapped = id
                    reveal(id == p.dedupeKey)
                }
            },
        ) {
            LocateTopBar(onClose) {
                QuizProgressBar(answered.toFloat() / count, Modifier.weight(1f))
                Text("$questionNumber / $count", style = ui(13).copy(color = Theme.inkSoft))
                StreakPill(streak)
            }
        }
        return
    }

    Box(Modifier.fillMaxSize()) {
        DrillFlash(flash)
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                QuizProgressBar(answered.toFloat() / count)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$questionNumber / $count", style = ui(14).copy(color = Theme.inkSoft))
                    Spacer(Modifier.weight(1f))
                    StreakPill(streak)
                }
            }
            when (input) {
                is DrillInput.Numeric -> Column(
                    Modifier.fillMaxWidth().weight(1f).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Spacer(Modifier.weight(1f))
                    Text(
                        p.prompt,
                        style = ui(46, FontWeight.Bold).copy(color = Theme.ink, textAlign = TextAlign.Center, lineHeight = 52.sp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (revealed) RevealedFeedback(wasCorrect, p.explanation, answered >= count, 16.dp) { next() }
                    Spacer(Modifier.weight(1f))
                    NumericKeypad(entry, input.unit, enabled = !revealed) { v ->
                        entry = v
                        // Auto-submit once the entry reaches the answer's digit count.
                        if (!revealed && v.length >= input.answer.toString().length) reveal(v.toIntOrNull() == input.answer)
                    }
                }
                is DrillInput.Choice -> Column(
                    Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    if (p.prompt.isNotEmpty()) {
                        DrillPrompt(p.prompt, 8.dp)
                    }
                    p.diagram?.let { DrillDiagramView(it) }
                    // Layout is fixed per drill so it doesn't flip question to question.
                    val useGrid = !p.forceList && (p.forceGrid || input.options.all { it.length <= 12 })
                    DrillOptions(
                        input.options, input.correctIndex, choice,
                        revealed = if (p.isIdentify) false else revealed,
                        grid = useGrid, optionImages = p.optionImages,
                    ) { i ->
                        if (!revealed && !locked) {
                            choice = i
                            reveal(i == input.correctIndex)
                        }
                    }
                    if (revealed) RevealedFeedback(wasCorrect, p.explanation, answered >= count, 22.dp) { next() }
                }
                is DrillInput.MapTap -> Column(
                    Modifier.fillMaxWidth().weight(1f).padding(horizontal = 24.dp).padding(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Find ${p.prompt}",
                        style = ui(24, FontWeight.Bold).copy(color = Theme.ink, textAlign = TextAlign.Center),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Box(Modifier.weight(1f)) {
                        MapTapCard(input.kind, p.dedupeKey.orEmpty(), revealed, tapped, aspect = 2.1f) { id ->
                            if (!revealed) {
                                tapped = id
                                reveal(id == p.dedupeKey)
                            }
                        }
                    }
                }
            }
        }
        // Tap-anywhere-to-advance exists only AFTER answering (the options are inert then).
        // A bare tap detector, not a clickable: a full-screen semantics node would
        // cover — and so drop — the problem and its feedback from the accessibility
        // tree. TalkBack continues from the feedback, which is the button for it.
        if (revealed) {
            val advance by rememberUpdatedState { next() }
            Box(Modifier.matchParentSize().pointerInput(p.id) { detectTapGestures { advance() } })
        }
    }
}

/**
 * The verdict, the worked line and "Tap to continue", read by TalkBack as one
 * button that advances — the screen-wide tap target's accessible stand-in.
 */
@Composable
private fun RevealedFeedback(correct: Boolean, explanation: String?, last: Boolean, spacing: androidx.compose.ui.unit.Dp, onContinue: () -> Unit) {
    Column(
        Modifier.semantics(mergeDescendants = true) {
            role = Role.Button
            onClick(label = if (last) "Finish" else "Continue") { onContinue(); true }
        },
        verticalArrangement = Arrangement.spacedBy(spacing),
    ) {
        DrillFeedback(correct, explanation)
        TapHint(last)
    }
}

/**
 * A choice drill's question — iOS `Text(prompt).frame(maxWidth: .infinity)`: one line
 * sits centred; a sentence that wraps reads left-aligned as a centred block, not as
 * ragged centred lines.
 */
@Composable
internal fun DrillPrompt(prompt: String, top: androidx.compose.ui.unit.Dp) {
    // A wrapped Text takes the whole width here, so the block sat flush left; iOS sizes
    // it to its longest line and centres that. Measure the lines, then hug them.
    var hug by remember(prompt) { mutableStateOf<Int?>(null) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    Box(Modifier.fillMaxWidth().padding(top = top), contentAlignment = Alignment.Center) {
        Text(
            flagsScaled(prompt),
            style = ui(28, FontWeight.Bold).copy(color = Theme.ink),
            modifier = hug?.let { Modifier.width(with(density) { it.toDp() }) } ?: Modifier,
            onTextLayout = { r ->
                if (hug == null && r.lineCount > 1) {
                    hug = kotlin.math.ceil((0 until r.lineCount).maxOf { r.getLineRight(it) - r.getLineLeft(it) }).toInt() + 1
                }
            },
        )
    }
}

@Composable
internal fun TapHint(last: Boolean) {
    Text(
        if (last) "Tap to finish" else "Tap to continue",
        style = ui(14).copy(color = Theme.inkSoft, textAlign = TextAlign.Center),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun DrillFeedback(correct: Boolean, explanation: String?) {
    AnimatedVisibility(true, enter = fadeIn()) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Theme.parchmentDeep)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CorrectLabel(correct, serif(17, FontWeight.SemiBold), 13f)
            if (explanation != null) Text(flagsScaled(explanation), style = ui(15).copy(color = Theme.ink))
        }
    }
}

@Composable
private fun DrillSummary(
    def: DrillDef,
    correct: Int,
    count: Int,
    bestStreak: Int,
    signedIn: Boolean,
    onSignIn: () -> Unit,
    onAgain: () -> Unit,
) {
    val pct = if (count > 0) Math.round(correct * 100.0 / count).toInt() else 0
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = com.timpsonlyceum.lyceum.ui.components.spacedAboveCenter(18.dp),
    ) {
        if (pct == 100) Text("✦", fontSize = 52.sp, color = Theme.gold400)
        // iOS sets ✓ in the 52 pt system font; Roboto's is a different mark (√-like), so it's drawn.
        else androidx.compose.material3.Icon(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.checkText, contentDescription = "✓", tint = Theme.gold400)
        Text(if (pct == 100) "Flawless" else "Nice work", style = serif(26, FontWeight.Bold).copy(color = Theme.crimson))
        Text("$correct / $count correct · $pct%", style = ui(17).copy(color = Theme.ink))
        if (def.homeworkLength != null && pct < 100) {
            Text(
                "Homework needs a flawless run — try again for the ✦.",
                style = ui(14).copy(color = Theme.inkSoft, textAlign = TextAlign.Center),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Best streak", style = ui(14).copy(color = Theme.inkSoft))
            StreakPill(bestStreak)
        }
        if (!signedIn) {
            DrillSignInPrompt(
                "This run isn't saved. An account keeps your drill progress, streak, and badges.",
                onSignIn,
            )
        }
        PrimaryButton("Practice again", onClick = onAgain)
    }
}

/**
 * The drills' option buttons. Most drills use the shared [OptionButtons]; the
 * U.S.-state drills carry a flag *image* on each tile (iOS `optionImages`), which
 * the shared component doesn't take, so those tiles are drawn here in its style.
 */
@Composable
internal fun DrillOptions(
    options: List<String>,
    correctIndex: Int,
    selected: Int?,
    revealed: Boolean,
    grid: Boolean,
    optionImages: List<String>?,
    onSelect: (Int) -> Unit,
) {
    if (optionImages == null) {
        OptionButtons(options, correctIndex, selected, revealed, grid, onSelect)
        return
    }
    val view = LocalView.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        options.indices.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
                pair.forEach { i ->
                    val shape = RoundedCornerShape(14.dp)
                    val bg = when {
                        !revealed -> if (i == selected) Theme.tint else Theme.field
                        i == correctIndex -> Theme.successFill
                        i == selected -> Theme.dangerFill
                        else -> Theme.field
                    }
                    val edge = when {
                        !revealed -> if (i == selected) Theme.accentText else Theme.line
                        i == correctIndex -> Theme.successLine
                        i == selected -> Theme.dangerLine
                        else -> Theme.line
                    }
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 92.dp)
                            .clip(shape)
                            .background(bg)
                            .border(1.dp, edge, shape)   // as QuizKit tiles: the 1 pt iOS shows
                            .clickable(enabled = !revealed) {
                                view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                                onSelect(i)
                            }
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
                    ) {
                        optionImages.getOrNull(i)?.let { FlagImage(it, 26.dp) }
                        Text(
                            options[i],
                            style = ui(18, FontWeight.SemiBold).copy(color = Theme.ink, textAlign = TextAlign.Center),
                            maxLines = 2,
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/**
 * "Correct" with a drawn check mark (the ✓ character reads as a square-root sign in the
 * serif face), or "Not quite ✗" — iOS `CorrectLabel`, the same check on both.
 */
@Composable
internal fun CorrectLabel(ok: Boolean, style: androidx.compose.ui.text.TextStyle, checkPt: Float) {
    val color = if (ok) Theme.success else Theme.danger
    if (ok) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "Correct" },
        ) {
            Text("Correct", style = style.copy(color = color))
            com.timpsonlyceum.lyceum.ui.components.SfIcon(com.timpsonlyceum.lyceum.ui.components.SfGlyphs.checkmarkBold, checkPt, color)
        }
    } else {
        Text("Not quite ✗", style = style.copy(color = color))
    }
}
