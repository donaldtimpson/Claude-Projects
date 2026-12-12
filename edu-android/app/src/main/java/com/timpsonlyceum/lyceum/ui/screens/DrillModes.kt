package com.timpsonlyceum.lyceum.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlin.math.ceil

/**
 * Rapid Fire — iOS `RapidFireView`: a countdown, a combo multiplier, a full-screen
 * green/red blink, and a high score. No reveal to read; an answer scores and the
 * next question is already there.
 */
@Composable
fun RapidFireView(
    def: DrillDef,
    level: Int,
    seconds: Int,
    auth: AuthViewModel,
    onSignIn: () -> Unit,
    onImmersive: (Boolean) -> Unit,
    onExit: () -> Unit,
) {
    val user by auth.user.collectAsState()
    val userId = user?.id ?: "guest"
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val recent = remember { mutableListOf<String>() }

    var round by remember { mutableIntStateOf(0) }   // bumps on Play again
    var problem by remember { mutableStateOf<DrillProblem?>(null) }
    var timeLeft by remember { mutableDoubleStateOf(seconds.toDouble()) }
    var score by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(0) }
    var bestCombo by remember { mutableIntStateOf(0) }
    var answered by remember { mutableIntStateOf(0) }
    var correctCount by remember { mutableIntStateOf(0) }
    var entry by remember { mutableStateOf("") }
    var tapped by remember { mutableStateOf<String?>(null) }
    var flash by remember { mutableStateOf<Boolean?>(null) }
    var locked by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var previousBest by remember { mutableIntStateOf(0) }
    var best by remember { mutableIntStateOf(DrillStore.rapidBest(userId, def.slug, level, seconds)) }

    SideEffect { onImmersive(def.landscape && !finished) }

    fun nextProblem() {
        problem = nextProblem(def, level, recent)
        entry = ""
        tapped = null
    }

    fun finish() {
        finished = true
        // Re-read the stored best: the server's bests merge in after this view
        // opened (DrillRunnerView's me() pull), so the remembered value may be stale.
        best = DrillStore.rapidBest(userId, def.slug, level, seconds)
        previousBest = best
        if (score > best) {
            best = score
            DrillStore.setRapidBest(userId, def.slug, level, seconds, score)
        }
        recordDrillSession(auth, def.slug, level, answered, correctCount, bestCombo, "timed", seconds, score)
    }

    LaunchedEffect(round) {
        DrillEngine.resetBag(def.slug, level)
        nextProblem()
        // Off the wall clock, not by counting ticks: a busy frame mustn't stretch the round.
        val start = System.nanoTime()
        while (timeLeft > 0) {
            delay(100)
            timeLeft = maxOf(0.0, seconds - (System.nanoTime() - start) / 1e9)
        }
        finish()
    }

    fun submit(correct: Boolean) {
        if (locked || finished) return
        locked = true
        answered++
        if (correct) {
            correctCount++
            combo++
            bestCombo = maxOf(bestCombo, combo)
            score += 10 + (combo - 1) * 2   // the combo bonus rewards streaks
            flash = true
            DrillHaptics.success(view)
        } else {
            combo = 0
            flash = false
            DrillHaptics.error(view)
        }
        scope.launch {
            delay(if (correct) 140 else 420)
            flash = null
            locked = false
            if (!finished) nextProblem()
        }
    }

    fun restart() {
        finished = false
        timeLeft = seconds.toDouble()
        score = 0; combo = 0; bestCombo = 0; answered = 0; correctCount = 0
        locked = false; flash = null
        round++
    }

    val topBar: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TimerRing(timeLeft, seconds)
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$score", style = ui(30, FontWeight.Bold).copy(color = Theme.crimson))
                Text("score", style = ui(12).copy(color = Theme.inkSoft))
            }
            Spacer(Modifier.weight(1f))
            ComboPill(combo)
        }
    }

    val p = problem
    val input = p?.input
    if (!finished && p != null && input is DrillInput.MapTap) {
        // Locate: the shared full-screen landscape map, with Rapid Fire's own top bar.
        // No result card — the green/red map reveal is the feedback.
        LocateScreen(
            kind = input.kind, targetId = p.dedupeKey.orEmpty(), prompt = p.prompt,
            revealed = locked, tappedId = tapped, flash = flash, showCard = false,
            onTap = { id ->
                if (!locked) {
                    tapped = id
                    submit(id == p.dedupeKey)
                }
            },
            topBar = topBar,
        )
        return
    }

    Box(Modifier.fillMaxSize()) {
        DrillFlash(flash)
        if (finished) {
            val acc = if (answered > 0) Math.round(correctCount * 100.0 / answered).toInt() else 0
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            ) {
                Text("Time!", style = ui(40, FontWeight.ExtraBold).copy(color = Theme.crimson))
                if (score > previousBest && score > 0) {
                    Text("★ New personal best", style = serif(17, FontWeight.SemiBold).copy(color = Theme.gold300))
                }
                Text("$score", style = ui(64, FontWeight.Bold).copy(color = Theme.ink))
                Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    RapidStat("$correctCount/$answered", "correct")
                    RapidStat("$acc%", "accuracy")
                    RapidStat("×$bestCombo", "best combo")
                }
                Text("Best: $best", style = ui(14).copy(color = Theme.inkSoft))
                if (!auth.isSignedIn) {
                    DrillSignInPrompt("This score isn't saved. An account keeps your high scores across devices.", onSignIn)
                }
                PrimaryButton("Play again") { restart() }
                SecondaryButton("Done") { onExit() }
            }
            return@Box
        }
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.padding(16.dp)) { topBar() }
            when (input) {
                is DrillInput.Choice -> Column(
                    Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        p.prompt,
                        style = ui(28, FontWeight.Bold).copy(color = Theme.ink, textAlign = TextAlign.Center),
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    )
                    p.diagram?.let { DrillDiagramView(it) }
                    DrillOptions(input.options, input.correctIndex, null, false, grid = true, optionImages = p.optionImages) { i ->
                        submit(i == input.correctIndex)
                    }
                }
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
                    Spacer(Modifier.weight(1f))
                    NumericKeypad(entry, input.unit, enabled = !locked) { v ->
                        entry = v
                        // Auto-submit at the answer's digit count (right or wrong).
                        if (!locked && v.length >= input.answer.toString().length) submit(v.toIntOrNull() == input.answer)
                    }
                    PrimaryButton("Skip", enabled = !locked) { submit(false) }
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun TimerRing(timeLeft: Double, seconds: Int) {
    val frac = (timeLeft / seconds).coerceIn(0.0, 1.0).toFloat()
    val ring = when {
        timeLeft <= 5 -> Theme.danger
        timeLeft <= 10 -> Theme.gold500
        else -> Theme.success
    }
    val track = Theme.parchmentDeep
    Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 6.dp.toPx()
            val inset = w / 2
            val sz = Size(size.width - w, size.height - w)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), sz, style = Stroke(w))
            drawArc(ring, -90f, 360f * frac, false, Offset(inset, inset), sz, style = Stroke(w, cap = StrokeCap.Round))
        }
        Text("${ceil(timeLeft).toInt()}", style = ui(20, FontWeight.Bold).copy(color = Theme.ink))
    }
}

@Composable
private fun ComboPill(combo: Int) {
    val s by animateFloatAsState(
        if (combo > 1) 1f else 0.9f,
        spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow),
        label = "combo",
    )
    Column(Modifier.widthIn(min = 52.dp).scale(s), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (combo > 1) "×$combo" else "—",
            style = ui(22, FontWeight.Bold).copy(color = if (combo > 1) Theme.gold300 else Theme.inkSoft),
        )
        Text("combo", style = ui(12).copy(color = Theme.inkSoft))
    }
}

@Composable
private fun RapidStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(value, style = ui(22, FontWeight.Bold).copy(color = Theme.ink))
        Text(label, style = ui(12).copy(color = Theme.inkSoft))
    }
}

/**
 * Learn — iOS `LearnDrillView`: a never-ending adaptive session over a drill's
 * items ([LearnSession]). New items arrive gradually, recently seen ones recur
 * soon, and each right answer raises the item's mastery box. You leave with Done;
 * the session is recorded then, as practice.
 */
@Composable
fun LearnDrillView(def: DrillDef, level: Int, userId: String, auth: AuthViewModel, onExit: () -> Unit) {
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val session = remember(def.slug, level) {
        LearnSession(userId, def.slug, def.poolItems?.invoke(level).orEmpty())
    }
    val startedAt = remember { System.currentTimeMillis() }
    var problem by remember { mutableStateOf<DrillProblem?>(null) }
    var choice by remember { mutableStateOf<Int?>(null) }
    var tapped by remember { mutableStateOf<String?>(null) }
    var revealed by remember { mutableStateOf(false) }
    var wasCorrect by remember { mutableStateOf(false) }
    var flash by remember { mutableStateOf<Boolean?>(null) }
    var locked by remember { mutableStateOf(false) }
    var masteredNow by remember { mutableIntStateOf(session.masteredCount) }
    var progressNow by remember { mutableDoubleStateOf(session.progress) }
    val total = session.items.size

    fun present() {
        val id = session.next() ?: return
        problem = def.problemForItem?.invoke(id, level)
        choice = null
        tapped = null
        revealed = false
        flash = null
        locked = false
    }

    LaunchedEffect(session) { present() }
    // A Learn session IS practice: record it on the way out so it feeds the streak.
    DisposableEffect(session) {
        onDispose {
            if (session.answered > 0) {
                recordDrillSession(
                    auth, def.slug, level, session.answered, session.correctCount, 0,
                    "count", ((System.currentTimeMillis() - startedAt) / 1000).toInt(),
                )
            }
        }
    }

    fun grade(correct: Boolean) {
        wasCorrect = correct
        if (correct) DrillHaptics.success(view) else DrillHaptics.error(view)
        session.grade(correct)
        masteredNow = session.masteredCount
        progressNow = session.progress
        val p = problem ?: return
        val token = p.id
        if (p.isIdentify) {
            locked = true
            flash = correct
            scope.launch {
                delay(if (correct) 140 else 420)
                flash = null
                locked = false
                if (problem?.id == token) present()
            }
        } else {
            // The reveal held a beat, then on (an early tap skips).
            revealed = true
            flash = correct
            scope.launch { delay(450); if (revealed) flash = null }
            scope.launch {
                delay(if (correct) 700 else 1400)
                if (revealed && problem?.id == token) present()
            }
        }
    }

    val p = problem
    if (p == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Theme.gold300) }
        return
    }
    val input = p.input
    if (input is DrillInput.MapTap) {
        LocateScreen(
            kind = input.kind, targetId = p.dedupeKey.orEmpty(), prompt = p.prompt,
            revealed = revealed, tappedId = tapped, flash = flash,
            resultOK = wasCorrect, resultDetail = if (wasCorrect) null else p.explanation,
            onAdvanceTap = { present() },
            onTap = { id ->
                if (!revealed) {
                    tapped = id
                    grade(id == p.dedupeKey)
                }
            },
        ) {
            LocateTopBar(onExit) {
                QuizProgressBar(progressNow.toFloat(), Modifier.weight(1f))
                Text("Mastered $masteredNow / $total", style = ui(13).copy(color = Theme.inkSoft))
            }
        }
        return
    }

    // Identify stays portrait: the highlighted map and the options, Rapid-Fire blink.
    Box(Modifier.fillMaxSize()) {
        DrillFlash(flash)
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                QuizProgressBar(progressNow.toFloat())
                Text("Mastered $masteredNow / $total", style = ui(14).copy(color = Theme.inkSoft))
            }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                // iOS leaves the prompt out here, which drops the sentence from a grammar
                // item and the "Capital of…" from a capitals one; it's shown when there is one.
                if (p.prompt.isNotEmpty()) {
                    Text(
                        p.prompt,
                        style = ui(28, FontWeight.Bold).copy(color = Theme.ink, textAlign = TextAlign.Center),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
                p.diagram?.let { DrillDiagramView(it) }
                if (input is DrillInput.Choice) {
                    val useGrid = p.forceGrid || input.options.all { it.length <= 12 }
                    DrillOptions(input.options, input.correctIndex, choice, false, useGrid, p.optionImages) { i ->
                        if (!locked && !revealed) {
                            choice = i
                            grade(i == input.correctIndex)
                        }
                    }
                }
            }
        }
    }
}
