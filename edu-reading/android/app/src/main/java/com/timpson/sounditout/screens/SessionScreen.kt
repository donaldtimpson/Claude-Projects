package com.timpson.sounditout.screens

import com.timpson.sounditout.ui.safeArea
import com.timpson.sounditout.core.Dice
import com.timpson.sounditout.core.dealt
import com.timpson.sounditout.core.dealtElement

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.Activity
import com.timpson.sounditout.core.Buzz
import com.timpson.sounditout.core.LearningPath
import com.timpson.sounditout.core.LocalSession
import com.timpson.sounditout.core.Main
import com.timpson.sounditout.core.Progress
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.SessionStep
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.draw.DrawLibrary
import com.timpson.sounditout.ui.LocalNav
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.StickerBoard
import com.timpson.sounditout.ui.glassCircle
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.AppGround
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.Theme
import com.timpson.sounditout.ui.theme.softShadow

// Port of Views/SessionView.swift (SessionView + StickerReward; StickerBoard is in ui/).
//
// Play: one button, a few minutes, the right things for THIS child today. The path
// (Path.kt) picks four or five short activities; each runs with a small target
// (five right answers, one picture drawn, a short deck) and hands over to the next
// on its own. Between them, a single big picture says what's coming — nothing to
// read. At the end the child picks a sticker for their board, which is the reward
// a pre-reader can actually see accumulating.

private class SessionModel {
    var plan by mutableStateOf<List<Activity>>(emptyList())
    var at by mutableIntStateOf(0)
    var showingNext by mutableStateOf(true)
    var finished by mutableStateOf(false)
    var stepToken by mutableIntStateOf(0)
    /** One per activity, kept in state: a fresh one on every render would reset
     *  the count of right answers. */
    var current by mutableStateOf<SessionStep?>(null)
    var alive = true

    fun introduce() {
        showingNext = true
        if (at >= plan.size) return
        val token = stepToken
        Voice.say(plan[at].spoken) {
            Main.after(0.4) { if (alive && showingNext && token == stepToken) start() }
        }
        // If speech never reports back, don't strand the child on this screen.
        Main.after(3.5) { if (alive && showingNext && token == stepToken) start() }
    }

    fun start() {
        if (at >= plan.size) return
        lateinit var step: SessionStep
        // Only the activity on screen may move the session on (a skip followed by
        // the skipped game's own late finish must not skip twice).
        step = SessionStep(plan[at].rounds) { if (alive && current === step) advance() }
        current = step
        stepToken += 1
        showingNext = false
    }

    fun advance() {
        current = null
        if (at + 1 >= plan.size) {
            finished = true
        } else {
            at += 1
            introduce()
        }
    }
}

/** What's on screen; AnimatedContent animates between these. */
private data class Phase(val finished: Boolean, val at: Int, val upNext: Boolean, val token: Int, val step: SessionStep?)

@Composable
fun SessionScreen() {
    val progress = LocalProgress.current
    val nav = LocalNav.current
    val m = remember { SessionModel() }

    LaunchedEffect(Unit) {
        if (m.plan.isEmpty()) m.plan = LearningPath.session(progress)
        m.introduce()
    }
    DisposableEffect(Unit) { onDispose { m.alive = false } }

    val phase = Phase(m.finished, m.at, m.showingNext, m.stepToken, m.current)

    Box(Modifier.fillMaxSize()) {
        AppGround()
        AnimatedContent(
            targetState = phase,
            transitionSpec = { transition(initialState, targetState) },
            contentKey = { if (it.finished) "done" else if (it.upNext) "next-${it.at}" else "act-${it.token}" },
            label = "session",
        ) { p ->
            when {
                p.finished -> StickerReward { nav.home() }
                p.at < m.plan.size && p.upNext -> UpNext(m.plan[p.at]) { m.start() }
                p.at < m.plan.size -> CompositionLocalProvider(
                    LocalSession provides p.step,
                    LocalExiting provides (transition.targetState == EnterExitState.PostExit),
                ) {
                    key(p.token) { ActivityView(m.plan[p.at], progress) }
                }
                else -> Box(Modifier.fillMaxSize())
            }
        }

        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeArea)) {
            // Decks and books carry their own dots; two rows stacked read as noise.
            val ownDots = m.at < m.plan.size && !m.showingNext && m.plan[m.at].hasOwnDots
            if (!m.finished && !ownDots) {
                ProgressDots(m.plan.size, m.at, Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp))
            }
            // A way past an activity that isn't working today, without losing the
            // session (and its sticker) — the back button leaves the whole session.
            if (!m.finished && !m.showingNext) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 12.dp, bottom = 2.dp)
                        .size(36.dp)
                        .glassCircle()
                        .plainButton("Skip this one") { Voice.cancelSoundOut(); m.advance() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.SkipNext, null, tint = Skin.live.onSkySoft, modifier = Modifier.size(23.dp))  // SF forward.end.fill 13pt bold is ~17pt wide
                }
            }
        }
    }
}

private fun transition(from: Phase, to: Phase): ContentTransform {
    val ease = tween<Float>(300, easing = FastOutSlowInEasing)
    val slide = tween<androidx.compose.ui.unit.IntOffset>(300, easing = FastOutSlowInEasing)
    // An activity slides in from (and out to) the trailing edge; the up-next picture
    // fades; the sticker choice pops in.
    val enter = when {
        to.finished -> scaleIn(swiftSpring(0.5f, 0.75f), initialScale = 0.9f) + fadeIn(ease)
        to.upNext -> fadeIn(ease)
        else -> slideInHorizontally(slide) { it } + fadeIn(ease)
    }
    val exit = when {
        from.finished || from.upNext -> fadeOut(ease)
        else -> slideOutHorizontally(slide) { it } + fadeOut(ease)
    }
    return enter togetherWith exit
}

/** Where we are in today's session — one dot per activity. */
@Composable
private fun ProgressDots(count: Int, at: Int, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        for (i in 0 until count) {
            val w by animateDpAsState(if (i == at) 22.dp else 9.dp, swiftSpring(0.35f, 0.7f), label = "dot")
            val col = if (i < at) Theme.go else if (i == at) Skin.live.accent else Skin.live.onSkySoft.copy(alpha = 0.65f * 0.3f)
            Box(Modifier.size(w, 9.dp).background(col, RoundedCornerShape(50)))
        }
    }
}

/** Between activities: one big picture of what's next, spoken aloud. Tap to start now. */
@Composable
private fun UpNext(a: Activity, start: () -> Unit) {
    val d = LocalDensity.current
    Column(
        Modifier.fillMaxSize().plainButton(a.spoken) { start() },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Text(
            a.emoji,
            style = emoji(130f).copy(
                shadow = Shadow(Color.Black.copy(alpha = 0.1f), androidx.compose.ui.geometry.Offset(0f, with(d) { 6.dp.toPx() }), with(d) { 10.dp.toPx() }),
            ),
        )
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun ActivityView(a: Activity, progress: Progress) {
    when (a) {
        is Activity.LookMix -> PictureWordsScreen(mix = true, mixSize = a.n)
        is Activity.Find -> QuizScreen()
        is Activity.Draw -> {
            // Chosen once per step: drawing it changes progress, and the picture must not.
            val pic = remember { DrawLibrary.next(progress) }
            GuidedDrawScreen(pic)
        }
        is Activity.DrawWord -> {
            val pic = remember {
                val pics = a.names.mapNotNull { DrawLibrary.find(it) }
                pics.firstOrNull { it.name !in progress.drawings } ?: pics.dealtElement("session.draw") ?: DrawLibrary.next(progress)
            }
            GuidedDrawScreen(pic)
        }
        is Activity.Rhyme -> RhymeScreen()
        is Activity.SoundHunt -> SoundGameScreen(SoundGameMode.BLEND)
        is Activity.FirstSound -> SoundGameScreen(SoundGameMode.FIRST, only = a.only)
        is Activity.LetterSound -> LetterSoundScreen(only = a.learning, known = a.known)
        is Activity.Letters -> LettersScreen(only = a.only)
        is Activity.Trace -> TraceScreen(only = a.only)
        is Activity.Words -> WordsScreen(level = a.level, allowed = a.allowed)
        is Activity.Spell -> SpellScreen(level = a.level)
        is Activity.Sentences -> SentencesScreen(level = a.level)
        is Activity.Book -> ReadingContent.shared.books?.firstOrNull { it.title == a.title }?.let { BookReaderScreen(it) }
    }
}

/** The end of a session: three stickers, pick one, it goes on your board. */
@Composable
private fun StickerReward(done: () -> Unit) {
    val progress = LocalProgress.current
    var chosen by remember { mutableStateOf<String?>(null) }
    val offer = remember {
        val fresh = STICKER_POOL.filter { it !in progress.stickers }
        (if (fresh.size >= 3) fresh else STICKER_POOL).dealt("stickers").take(3)
    }
    LaunchedEffect(Unit) { Voice.celebrate() }
    // iOS gives this screen no back chevron and no back-swipe: the only way on is to
    // pick a sticker, then Home. System back mustn't drop the reward.
    BackHandler { if (chosen != null) done() }

    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeArea)) {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            Spacer(Modifier.weight(1f))
            val c = chosen
            if (c != null) {
                AnimatedVisibility(
                    visibleState = remember { MutableTransitionState(false).apply { targetState = true } },
                    enter = scaleIn(swiftSpring(0.45f, 0.6f), initialScale = 0.3f) + fadeIn(),
                ) {
                    Text(c, style = emoji(150f))
                }
                StickerBoard(progress.stickers, Modifier.fillMaxWidth().padding(horizontal = 24.dp), size = 30f)
            } else {
                Text("🎉", style = emoji(70f))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    for (s in offer) {
                        Box(
                            Modifier
                                .plainButton(s) {
                                    Buzz.yes()
                                    progress.keptSticker(s)
                                    chosen = s
                                }
                                .size(100.dp, 112.dp)
                                .softShadow(Color.Black.copy(alpha = 0.1f), 6.dp, 3.dp, cornerRadius = 24.dp)
                                .background(Skin.live.card, RoundedCornerShape(24.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(s, style = emoji(72f))
                        }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            if (chosen != null) {
                Box(
                    Modifier
                        .padding(bottom = 30.dp)
                        .plainButton("Home") { done() }
                        .size(74.dp)
                        .softShadow(Theme.go.copy(alpha = 0.4f), 8.dp, 4.dp, cornerRadius = 37.dp)
                        .background(Theme.go, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    com.timpson.sounditout.ui.GlyphIcon(com.timpson.sounditout.ui.Glyphs.house, Color.White, 26f)
                }
            }
        }
        if (chosen != null) GameCelebration(Skin.live.accent)
    }
}

private val STICKER_POOL = listOf(
    "🦄", "🐳", "🦖", "🚀", "🌈", "🦋", "🐙", "🦁", "🌻", "🍩", "🎈", "⭐️",
    "🐢", "🦊", "🐝", "🍓", "🚂", "🐧", "🌙", "🎸", "🐸", "🦒", "🍉", "🪐",
    "🐬", "🦜", "🐞", "🧁", "🚁", "🦔", "🐼", "🏰", "⛵️", "🌋", "🦀", "🐿️",
)
