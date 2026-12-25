package com.timpsonlyceum.lyceum.ui.screens

import androidx.compose.runtime.DisposableEffect
import com.timpsonlyceum.lyceum.content.ContentStore
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.drills.*
import com.timpsonlyceum.lyceum.model.DrillSessionBody
import com.timpsonlyceum.lyceum.model.makeClientId
import com.timpsonlyceum.lyceum.net.Repository
import com.timpsonlyceum.lyceum.ui.components.*
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.unscaled
import com.timpsonlyceum.lyceum.ui.theme.ThemeState
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

enum class DrillMode(val key: String) {
    PRACTICE("practice"), LEARN("learn"), RAPID_FIRE("rapidFire");

    companion object {
        fun of(key: String) = entries.firstOrNull { it.key == key } ?: PRACTICE
    }
}

/**
 * A drill, full screen over the whole app — iOS presents `DrillRunnerView` as a
 * `.fullScreenCover`, above the tab bar. Here that is [FullScreenCover]: the drill
 * drawn in the activity's own window above everything else, so it sits under the
 * same edge-to-edge status bar as the rest of the app. Closes from its ✕ or the
 * system back gesture.
 */
@Composable
fun DrillCover(
    slug: String,
    auth: AuthViewModel,
    onDismiss: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onSignIn: (() -> Unit)? = null,
) {
    // Signing in from a drill's summary happens here, over the cover — iOS presents
    // `AuthSheet` over the `.fullScreenCover` — so the drill (and its result) stays
    // put underneath and the student returns to it. [onSignIn] is no longer called.
    var authReason by remember(slug) { mutableStateOf<String?>(null) }
    // New drill content waits while a drill is open, and lands when it closes.
    val appContext = LocalContext.current.applicationContext
    DisposableEffect(slug) {
        ContentStore.drillOpened()
        onDispose { ContentStore.drillClosed(appContext) }
    }
    FullScreenCover(onBack = onDismiss) {
        Box(Modifier.fillMaxSize()) {
            DrillRunnerView(slug, auth, onClose = onDismiss, onSignIn = { authReason = it })
            authReason?.let { reason ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Theme.page)
                        // Taps on the form's empty space must not reach the drill below.
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                ) {
                    BackHandler { authReason = null }
                    SignInScreen(auth, reason) { authReason = null }
                }
            }
        }
    }
}

/** The reason a drill's summary gives for signing in (iOS DrillRunnerView). */
internal const val DRILL_SIGN_IN_REASON = "Save your drill progress, streak, and badges."
/** The reason Rapid Fire's summary gives for signing in (iOS RapidFireView). */
internal const val RAPID_FIRE_SIGN_IN_REASON = "Save your Rapid Fire high scores."

/**
 * Content laid over the whole activity window (tab bar included), sliding up into
 * place — the Android shape of a SwiftUI `.fullScreenCover`. A full-window dialog
 * would be the obvious tool, but a dialog window is placed below the status bar
 * and gets no navigation-bar insets, so the leather stops short and the keypad
 * runs under the gesture bar. A view added to the decor shares the activity's
 * edge-to-edge window; the parent composition carries the theme and back
 * dispatcher across.
 */
@Composable
fun FullScreenCover(onBack: () -> Unit, content: @Composable () -> Unit) {
    val activity = LocalContext.current.findActivity() ?: return
    val latest = rememberUpdatedState(content)
    val latestBack = rememberUpdatedState(onBack)
    val parent = rememberCompositionContext()
    DisposableEffect(activity) {
        val decor = activity.window.decorView as ViewGroup
        val view = ComposeView(activity).apply {
            // Taps that land on no control must not fall through to the screen below.
            isClickable = true
            setParentCompositionContext(parent)
            setContent {
                BackHandler { latestBack.value() }
                var shown by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { shown = true }
                AnimatedVisibility(
                    shown,
                    enter = slideInVertically(tween(320)) { it },
                ) {
                    Box(Modifier.fillMaxSize().background(Theme.page)) {
                        latest.value()
                        // The cover sits over the app's own toast; a badge the drill
                        // earns (Warmed Up, In the Zone…) has to show up here.
                        CelebrationToast()
                    }
                }
            }
        }
        decor.addView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        // The screen underneath is out of reach while the cover is up, so TalkBack
        // must not find it either (iOS's full-screen cover is modal the same way).
        val below = activity.findViewById<View>(android.R.id.content)
        val priorImportance = below?.importantForAccessibility
        below?.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        onDispose {
            decor.removeView(view)
            if (below != null && priorImportance != null) below.importantForAccessibility = priorImportance
        }
    }
}

/** Success / error / tap haptics, as iOS `Haptics`. */
internal object DrillHaptics {
    fun success(v: View) = v.performHapticFeedback(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY,
    )
    fun error(v: View) = v.performHapticFeedback(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS,
    )
}

/**
 * Where drill results are written from: an app-lifetime scope, not the screen's —
 * iOS records in a detached `Task`, so ✕, Practice again or Done mid-POST never
 * cancels the write. (A cancelled [Repository.recordDrillSession] would rethrow
 * before [com.timpsonlyceum.lyceum.offline.WriteQueue] could queue it, silently
 * losing the session.)
 */
private val drillWriteScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

/** Records a finished session (count = practice/learn, timed = Rapid Fire); signed in only. */
internal fun recordDrillSession(
    auth: AuthViewModel,
    slug: String, level: Int, total: Int, correct: Int, bestStreak: Int,
    mode: String, durationSec: Int, score: Int? = null,
) {
    if (!auth.isSignedIn) return
    val body = DrillSessionBody(
        slug = slug, level = level, total = total, correct = correct, bestStreak = bestStreak,
        mode = mode, durationSec = durationSec, score = score, clientId = makeClientId(),
    )
    drillWriteScope.launch {
        runCatching { Repository.recordDrillSession(body) }
        auth.refresh()
    }
}

/**
 * One drill: its setup, then the run, then the summary — iOS `DrillRunnerView`.
 * Practice runs here; Learn and Rapid Fire are presented by [LearnDrillView] and
 * [RapidFireView]. The tap-to-locate drills run on the full-screen landscape map
 * with no bar; everything else sits under the leather bar with its ✕.
 */
@Composable
fun DrillRunnerView(slug: String, auth: AuthViewModel, onClose: () -> Unit, onSignIn: (reason: String) -> Unit) {
    val def = remember(slug) { DrillEngine.drill(slug) }
    val user by auth.user.collectAsState()
    val userId = user?.id ?: "guest"
    val scope = rememberCoroutineScope()

    // Remembered across launches (one last-used config for every drill), sanitised
    // per drill when a stored choice isn't available for it.
    var mode by remember { mutableStateOf(DrillMode.of(DrillStore.lastMode)) }
    var rapidSeconds by remember { mutableIntStateOf(DrillStore.lastRapidSeconds) }
    var practiceLen by remember { mutableIntStateOf(DrillStore.lastPracticeLen) }
    // A lesson's homework run is the point of opening it, so this is not remembered.
    var lessonHomework by remember { mutableStateOf(true) }
    var launchedLevel by remember { mutableStateOf<Int?>(null) }
    var practice by remember { mutableStateOf<PracticeConfig?>(null) }
    var childImmersive by remember { mutableStateOf(false) }

    LaunchedEffect(def) {
        if (def != null) {
            if (mode == DrillMode.LEARN && def.poolItems == null) mode = DrillMode.PRACTICE
            if (practiceLen == 0 && def.poolSize == null) practiceLen = 10
        }
    }
    // Pull the server's Rapid Fire bests down (merge by max), so high scores follow
    // the student across devices.
    LaunchedEffect(slug, user?.id) {
        if (user == null) return@LaunchedEffect
        runCatching { Repository.me() }.onSuccess { me ->
            me.drillBests.orEmpty().filter { it.slug == slug }.forEach {
                DrillStore.setRapidBest(userId, slug, it.level, it.durationSec, it.best)
            }
        }
    }

    // A homework drill has exactly one shape — the run that earns the ✦ — so the mode
    // is overridden for it rather than written to, and the stored choice survives.
    val activeMode = if (def?.homeworkLength != null) DrillMode.PRACTICE else mode
    val running = practice != null || launchedLevel != null
    // The locate map runs full screen with no bar (iOS hides it); the child says when.
    val immersive = running && def?.landscape == true && childImmersive

    if (def == null) {
        ChromeScreen("Drill", leading = ChromeAction(ChromeGlyphs.xmark, "Close", onClose), masthead = false) {
            Box(Modifier.fillMaxSize().chromeTopPadding(), contentAlignment = Alignment.Center) {
                Text("Unknown drill.", style = serif(16).copy(color = Theme.inkSoft))
            }
        }
        return
    }

    val body: @Composable () -> Unit = {
        val p = practice
        val lvl = launchedLevel
        when {
            lvl != null && activeMode == DrillMode.RAPID_FIRE -> RapidFireView(
                def, lvl, rapidSeconds, auth, { onSignIn(RAPID_FIRE_SIGN_IN_REASON) },
                onImmersive = { childImmersive = it },
            ) { launchedLevel = null }
            lvl != null && activeMode == DrillMode.LEARN -> {
                SideEffect { childImmersive = true }
                LearnDrillView(def, lvl, userId, auth, onExit = { launchedLevel = null })
            }
            p != null -> PracticeRunner(
                def, p, userId, auth, onClose = onClose, onSignIn = { onSignIn(DRILL_SIGN_IN_REASON) },
                onImmersive = { childImmersive = it },
                onAgain = { practice = null },
            )
            else -> DrillSetupBody(
                def, userId, activeMode, mode, rapidSeconds, practiceLen, lessonHomework,
                onMode = { mode = it; DrillStore.lastMode = it.key },
                onRapidSeconds = { rapidSeconds = it; DrillStore.lastRapidSeconds = it },
                onPracticeLen = { practiceLen = it; DrillStore.lastPracticeLen = it },
                onLessonHomework = { lessonHomework = it },
            ) { level ->
                when (activeMode) {
                    DrillMode.RAPID_FIRE, DrillMode.LEARN -> launchedLevel = level
                    DrillMode.PRACTICE -> {
                        val hl = def.homeworkLength
                        val count = if (hl != null) {
                            if (lessonHomework) hl else 10
                        } else {
                            if (practiceLen == 0) def.poolSize?.invoke(level) ?: 20 else practiceLen
                        }
                        // A fresh shuffle bag, so "All" walks every item once.
                        DrillRandom.beginSession(); DrillEngine.resetBag(def.slug, level)
                        practice = PracticeConfig(level, count, System.currentTimeMillis())
                    }
                }
            }
        }
    }

    val learnActive = launchedLevel != null && activeMode == DrillMode.LEARN
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(Modifier.fillMaxSize().background(Theme.page)) {
        // One tree whether or not the bar shows, so a run keeps its state across the switch.
        Box(
            Modifier
                .fillMaxSize()
                .padding(top = if (immersive) 0.dp else statusTop + ChromeBarHeight)
                .then(if (immersive) Modifier else Modifier.windowInsetsPadding(WindowInsets.navigationBars)),
        ) { body() }
        if (!immersive) {
            DrillBar(def.title, statusTop, onClose, trailing = if (learnActive) ({ launchedLevel = null }) else null)
        }
    }
}

/**
 * The leather bar over a drill: ✕ on the leading side, the drill's title, and
 * Learn's "Done" — the same bar `ChromeScreen` draws, kept local so the locate map
 * can drop it without the run below losing its place.
 */
@Composable
private fun DrillBar(title: String, statusTop: androidx.compose.ui.unit.Dp, onClose: () -> Unit, trailing: (() -> Unit)?) {
    Box(Modifier.fillMaxWidth().height(statusTop + ChromeBarHeight).leather()) {
        // The title is centred on the screen, as iOS centres its bar title, whatever sits
        // either side of it (Learn's "Done" is wider than the ✕).
        Box(
            Modifier
                .fillMaxWidth()
                .padding(top = statusTop)
                .height(ChromeBarHeight)
                // iOS's bar buttons sit 16 pt in from the edge (as ChromeScreen's do).
                .padding(horizontal = 16.dp),
        ) {
            Box(Modifier.align(Alignment.CenterStart)) { ChromeDisc(ChromeGlyphs.xmark, "Close", onClose) }
            Text(
                title,
                style = serif(17, FontWeight.SemiBold).copy(color = Leather.onLeather),
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 60.dp),
            )
            if (trailing != null) {
                // iOS's bar text button keeps its glass button's inset from the edge.
                Text(
                    "Done",
                    style = ui(16, FontWeight.SemiBold).copy(color = Leather.onLeather),
                    modifier = Modifier.align(Alignment.CenterEnd).clickable(onClick = trailing).padding(start = 4.dp, end = 15.dp, top = 4.dp, bottom = 4.dp),
                )
            }
        }
    }
}

/** A Practice session's shape: its difficulty, length and start time. */
data class PracticeConfig(val level: Int, val count: Int, val startedAt: Long)

@Composable
private fun DrillSetupBody(
    def: DrillDef,
    userId: String,
    activeMode: DrillMode,
    mode: DrillMode,
    rapidSeconds: Int,
    practiceLen: Int,
    lessonHomework: Boolean,
    onMode: (DrillMode) -> Unit,
    onRapidSeconds: (Int) -> Unit,
    onPracticeLen: (Int) -> Unit,
    onLessonHomework: (Boolean) -> Unit,
    onStart: (Int) -> Unit,
) {
    @Suppress("UNUSED_VARIABLE") val version = DrillStore.version.intValue
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        DrillIcon(def, size = 76.dp)
        Text(def.blurb, style = serif(17).copy(color = Theme.ink, textAlign = TextAlign.Center))

        val hl = def.homeworkLength
        if (hl == null) {
            SegmentedRow(
                buildList {
                    add("Practice" to DrillMode.PRACTICE)
                    if (def.poolItems != null) add("Learn" to DrillMode.LEARN)
                    add("Rapid Fire" to DrillMode.RAPID_FIRE)
                },
                mode, onMode,
            )
        }
        when (activeMode) {
            DrillMode.RAPID_FIRE -> SegmentedRow(listOf("60s" to 60, "120s" to 120), rapidSeconds, onRapidSeconds)
            DrillMode.PRACTICE -> if (hl != null) {
                SegmentedRow(listOf("Homework · $hl" to true, "Practice · 10" to false), lessonHomework, onLessonHomework)
            } else {
                SegmentedRow(
                    buildList {
                        add("10" to 10); add("20" to 20)
                        if (def.poolSize != null) add("All" to 0)
                    },
                    practiceLen, onPracticeLen,
                )
            }
            DrillMode.LEARN -> Unit
        }

        Text(
            modeBlurb(def, activeMode, practiceLen, lessonHomework),
            style = serif(16).copy(color = Theme.inkSoft, textAlign = TextAlign.Center),
        )

        // Drills with a meaningful Easy/Medium/Hard axis get three buttons; a
        // single-concept drill gets one Start and always runs its whole pool.
        if (def.difficultyTiers) {
            Eyebrow("Choose a difficulty")
            listOf(1 to "Easy", 2 to "Medium", 3 to "Hard").forEach { (value, label) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SecondaryButton(label) { onStart(value) }
                    DifficultyStat(def, activeMode, value, rapidSeconds, userId)
                }
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PrimaryButton("Start") { onStart(3) }
                DifficultyStat(def, activeMode, 3, rapidSeconds, userId)
            }
        }
    }
}

private fun modeBlurb(def: DrillDef, mode: DrillMode, practiceLen: Int, lessonHomework: Boolean): String = when (mode) {
    DrillMode.RAPID_FIRE -> "Beat the clock — build a combo for a high score."
    DrillMode.LEARN -> "Practice until you've mastered them all — weak ones come back more."
    DrillMode.PRACTICE -> {
        val hl = def.homeworkLength
        when {
            hl != null && lessonHomework ->
                "A random $hl from the pool. Get every one right to earn the ✦ — full credit if this lesson is assigned in your class."
            hl != null -> "10 questions at your pace. Practice only — the ✦ needs the full $hl."
            practiceLen == 0 -> "Every one, once, at your pace."
            else -> "$practiceLen problems at your pace."
        }
    }
}

/** The per-mode line under a difficulty button: a Rapid Fire best, or Learn mastery. */
@Composable
private fun DifficultyStat(def: DrillDef, mode: DrillMode, level: Int, rapidSeconds: Int, userId: String) {
    when (mode) {
        DrillMode.RAPID_FIRE -> {
            val best = DrillStore.rapidBest(userId, def.slug, level, rapidSeconds)
            Text(
                if (best > 0) "${rapidSeconds}s best · $best" else "No ${rapidSeconds}s score yet",
                style = ui(12).copy(color = if (best > 0) Theme.ink else Theme.inkSoft),
            )
        }
        DrillMode.LEARN -> {
            val items = remember(def.slug, level) { def.poolItems?.invoke(level).orEmpty() }
            val m = DrillStore.masteredCount(userId, def.slug, items)
            Text("$m / ${items.size} mastered", style = ui(12).copy(color = if (m > 0) Theme.ink else Theme.inkSoft))
        }
        DrillMode.PRACTICE -> Unit
    }
}

/**
 * A segmented control in the Lyceum's materials — iOS's branded `.segmented`
 * picker: a leather thumb (crimson by day, oxblood by night) lettered in cream or
 * gold, sliding on the page's quiet track.
 */
@Composable
fun <T> SegmentedRow(
    options: List<Pair<String, T>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    val dark = ThemeState.dark
    val thumb = Color(if (dark) 0xFF4A1A1A else 0xFF8E2424)
    val onThumb = Color(if (dark) 0xFFDDB954 else 0xFFF7EEDB)
    val index = options.indexOfFirst { it.second == selected }.coerceAtLeast(0)
    var width by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val segW = with(density) { (width / options.size.coerceAtLeast(1)).toDp() }
    val x by animateDpAsState(segW * index, tween(220), label = "segment")
    Box(
        Modifier
            .fillMaxWidth()
            .height(32.dp)
            .clip(CircleShape)
            .background(Theme.segmentTrack)
            .onSizeChanged { width = it.width },
    ) {
        if (width > 0) {
            Box(
                Modifier
                    .offset(x = x)
                    .width(segW)
                    .fillMaxHeight()
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(thumb),
            )
        }
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, (label, value) ->
                val on = i == index
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(value) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = ui(14, FontWeight.Medium)
                            .copy(color = if (on) onThumb else Theme.inkSoft, textAlign = TextAlign.Center).unscaled(14f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * The quiet nudge where an account would save something — iOS `SignInPrompt`: a
 * soft line and a link-styled "Sign in to save it" (Common.kt's version draws a
 * full primary button, which competes with the summary's own).
 */
@Composable
internal fun DrillSignInPrompt(message: String, onSignIn: () -> Unit) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(message, style = ui(14).copy(color = Theme.inkSoft, textAlign = TextAlign.Center))
        Text(
            "Sign in to save it",
            style = ui(15, FontWeight.SemiBold).copy(color = Theme.link),
            modifier = Modifier.clickable(onClick = onSignIn).padding(horizontal = 4.dp),
        )
    }
}
