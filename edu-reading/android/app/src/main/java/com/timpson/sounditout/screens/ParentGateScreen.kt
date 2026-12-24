package com.timpson.sounditout.screens

import com.timpson.sounditout.ui.noLoneLastWord
import com.timpson.sounditout.core.Dice
import com.timpson.sounditout.core.dealt
import com.timpson.sounditout.core.dealtElement

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.timpson.sounditout.core.Listener
import com.timpson.sounditout.core.Awards
import com.timpson.sounditout.core.LearningPath
import com.timpson.sounditout.core.PhotoCredit
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.Settings
import com.timpson.sounditout.nav.Route
import com.timpson.sounditout.ui.LocalNav
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.LocalSettings
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.Theme
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.andika
import com.timpson.sounditout.ui.theme.kerning
import com.timpson.sounditout.ui.theme.systemSize

// Port of ParentGateView (+ AdultView, PathSummary, LetterGrid) — Views/ParentGateView.swift.
//
// App Store guideline 1.3 (and Google Play's Families policy): a kids' app may not
// link out, or present anything but child-appropriate content, unless it sits
// behind a parental gate. One gate serves all three of the adult-facing things
// here — the credits that satisfy CC BY attribution, the one mention of the
// Lyceum, and reset.
//
// The gate is a written-out multiplication, which is the standard shape: solvable
// by any adult, and not by the four-year-old the app is for.
@Composable
fun ParentGateScreen() {
    val a = rememberSaveable { Dice.pickInt(3..9, "gate.a") }
    val b = rememberSaveable { Dice.pickInt(4..9, "gate.b") }
    var entry by rememberSaveable { mutableStateOf("") }
    var open by rememberSaveable { mutableStateOf(false) }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current

    TitledPage(
        title = "For grown-ups",
        ground = { Box(Modifier.fillMaxSize().background(Theme.ground)) },
        titleColor = Skin.live.onSky,   // NavInk: every bar title is the world's onSky ink
    ) {
        Crossfade(open, label = "gate", modifier = Modifier.fillMaxSize()) { isOpen ->
            if (isOpen) AdultView() else Column(
                Modifier.fillMaxSize().padding(top = barTopPadding()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
            ) {
                Text(
                    "What is ${spelledDigit(a)} times ${spelledDigit(b)}?",
                    style = andika(24, bold = true), color = Theme.ink, textAlign = TextAlign.Center,
                )
                BasicTextField(
                    value = entry,
                    onValueChange = { v ->
                        entry = v
                        // Let go of focus before the field goes: otherwise it lands on
                        // the back button, which then wears a grey focus halo.
                        if (v.toIntOrNull() == a * b) { focus.clearFocus(force = true); open = true }
                    },
                    singleLine = true,
                    textStyle = andika(30, bold = true).copy(color = Theme.ink, textAlign = TextAlign.Center),
                    cursorBrush = SolidColor(barTint),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.size(130.dp, 62.dp)
                        .background(Theme.paper, RoundedCornerShape(12.dp))
                        .border(1.5.dp, Theme.line, RoundedCornerShape(12.dp)),
                    decorationBox = { inner ->
                        Box(Modifier.fillMaxSize().padding(horizontal = 8.dp), contentAlignment = Alignment.Center) { inner() }
                    },
                )
                Text(
                    "This keeps the grown-up area out of small hands.",
                    style = andika(13), color = Theme.inkSoft, textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun adultMargin(): androidx.compose.ui.unit.Dp {
    val w = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    return if (w in 403..599) ((w - 362) / 2f).dp else 20.dp
}

internal fun spelledDigit(n: Int): String =
    listOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine")[n]

@Composable
private fun AdultView() {
    val progress = LocalProgress.current
    val settings = LocalSettings.current
    val nav = LocalNav.current
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val c = ReadingContent.shared
    var confirmReset by remember { mutableStateOf(false) }

    // Google Play's Families policy, like Apple's guideline 1.3: a kids' app asks
    // for permissions only from behind a parental gate. This is it.
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        settings.listenForVoice = ok; settings.save()
    }
    fun micGranted() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    // iOS's permission alert carries the app's own reason (NSMicrophoneUsageDescription).
    // Android's system dialog has no room for one, so the same words come first, here.
    var explainMic by remember { mutableStateOf(false) }
    if (explainMic) AppAlert(
        title = "Allow \u201cSound It Out\u201d to access your microphone?",
        message = MIC_REASON,
        cancel = AlertButton("Don\u2019t Allow") { explainMic = false },
        confirm = AlertButton("Allow") { explainMic = false; askMic.launch(Manifest.permission.RECORD_AUDIO) },
        onDismiss = { explainMic = false },
    )

    Column(
        // On a phone the text column is the width the iPhone gives it, so
        // the grown-ups' paragraphs break at the same words on both: a Pixel is 9dp
        // wider, which was enough to rewrap several descriptions.
        Modifier.fillMaxSize().barScroll()
            .padding(horizontal = adultMargin(), vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        AdultSection("THE PATH") { PathSummary() }

        AdultSection("LETTERS") { LetterGrid() }

        AdultSection("COUNTS") {
            CountRow("Words read", "${progress.readWords.size}")
            CountRow("Words known by ear", "${progress.knownWords.size}")
            CountRow("Letters met", "${progress.seenLetters.size} of ${c.letters.size}")
            CountRow("Sentences read", "${progress.readSentences.size}")
            CountRow("Badges", "${progress.awards.size} of ${Awards.all.size}")
            Text("Progress and drawings stay on this device.", style = andika(13), color = Theme.inkSoft)
        }

        AdultSection("SETTINGS") {
            // Only offered where speech can be recognised on the phone itself.
            if (Listener.isSupported(context)) TintedToggle(settings.listenForVoice, { want ->
                if (want && !micGranted()) explainMic = true
                else { settings.listenForVoice = want; settings.save() }
            }) {
                ToggleLabel(
                    "Listen for their voice",
                    "The card listens while it's up — for a read word, a number, a color or a shape — and moves on when they say it. It only ever says yes; it never tells a child they got it wrong.",
                    // Honest about who hears it: the system recogniser, asked to stay on the device.
                    "Google's speech service listens; the app asks Google to keep it on this device where it can, and keeps no recordings.",
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Pictures", style = andika(16), color = Theme.ink)
                Segmented(Settings.PictureStyle.entries, settings.pictureStyle, { it.raw }) {
                    settings.pictureStyle = it; settings.save()
                }
                Text(
                    when (settings.pictureStyle) {
                        Settings.PictureStyle.BOTH -> "Photographs and drawings of the same word, spread apart. Meeting a real dog and a drawn one is how a child learns that both are \"dog\"."
                        Settings.PictureStyle.PHOTOS -> "Photographs only."
                        Settings.PictureStyle.DRAWINGS -> "Drawings only — often easier for a younger child, with less to look past."
                    },
                    style = andika(12), color = Theme.inkSoft,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Numbers go up to", style = andika(16), color = Theme.ink)
                Segmented(c.numbers.levels, settings.numberLevel, { "$it" }) {
                    settings.numberLevel = it; settings.save()
                }
                Text(
                    "Ten first. Twenty adds the teens, which are the irregular ones. Fifty and a hundred lay the counters out in rows of ten, which is the hundred-square.",
                    style = andika(12), color = Theme.inkSoft,
                )
            }

            TintedToggle(settings.autoTurn, { settings.autoTurn = it; settings.save() }) {
                ToggleLabel(
                    "Cards turn themselves",
                    if (settings.autoTurn) "Tap and the card says its word, then turns on its own. Tapping again just says it again."
                    else "Tap once to hear the card, tap again to turn it. Swiping works too.",
                )
            }

            TintedToggle(settings.showWordOnPictures, { settings.showWordOnPictures = it; settings.save() }) {
                ToggleLabel("Show the word on picture cards", "It's there for you, not them. Hide it once they start reading.")
            }

            TintedToggle(settings.showCardIds, { settings.showCardIds = it; settings.save() }) {
                ToggleLabel("Show card numbers", "A small number on each card, so a wrong picture or word is easy to tell us about.")
            }
        }

        AdultSection("GAMES") {
            GamePicker(
                "Find It — how many pictures", "Two is plenty for a beginner; four is a real test.",
                listOf(2, 3, 4), settings.quizChoices,
            ) { settings.quizChoices = it; settings.save() }

            TintedToggle(settings.quizReads, { settings.quizReads = it; settings.save() }) {
                ToggleLabel(
                    "Find It shows the word",
                    if (settings.quizReads) "On: the word is printed, so the child reads it."
                    else "Off: the word is only said aloud, so no reading is needed.",
                )
            }

            GamePicker(
                "Build a Word — extra letters",
                "Decoy letters in the tray. None is an unscramble; more is a harder find.",
                listOf(0, 2, 4), settings.spellDecoys,
            ) { settings.spellDecoys = it; settings.save() }

            GamePicker(
                "Rhyme Time — how many pictures", "How many pictures to choose the rhyme from.",
                listOf(2, 3, 4), settings.rhymeChoices,
            ) { settings.rhymeChoices = it; settings.save() }

            GamePicker(
                "Match Up — how many pairs",
                "More pairs on the board is a longer, harder memory game.",
                listOf(3, 4, 6), settings.matchPairs,
            ) { settings.matchPairs = it; settings.save() }
        }

        AdultSection("THANK YOU") {
            // CC BY / CC BY-SA attribution for everything the app ships.
            Credit("Andika", "SIL International, under the Open Font License. A typeface drawn for beginning readers — single-story a and g, and letterforms that can't be confused with one another.")
            Credit("Phonics sounds", "Phonicademy (phonicademy.com). Used under the Phonicademy Audio License; trimmed and leveled.")
            Credit("/b/ /d/ /g/ /w/", "From FreeReading (freereading.net), under Creative Commons Attribution-ShareAlike 3.0; trimmed from their example words and leveled. These four clips are shared under the same license.")
            Credit("Lingua Libre & Wikimedia Commons", "Recorded English pronunciations, contributed by volunteers under CC BY-SA.")
            Credit("Openverse", "How the photographs were found — an index of openly licensed images.")
            Text(
                "If a recording or picture here is yours, thank you. Tell us and we'll name you properly.",
                style = andika(13), color = Theme.inkSoft,
            )
            Row(
                Modifier.fillMaxWidth().plainButton { nav.go(Route.PhotoCredits) }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("The ${PhotoCredit.all.map { it.creator }.toSet().size} photographers", style = andika(16, bold = true), color = Theme.go)
                Spacer(Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Theme.inkSoft)
            }
        }

        AdultSection("MORE FROM US") {
            Text(
                "Timpson Lyceum has free courses in math, physics, history and grammar — for much older students than this app is for.",
                style = andika(15), color = Theme.ink,
            )
            Text(
                "timpson-lyceum.vercel.app", style = andika(15, bold = true), color = Theme.go,
                modifier = Modifier.plainButton { runCatching { uri.openUri("https://timpson-lyceum.vercel.app") } },
            )
        }

        AdultSection("START OVER") {
            val shape = RoundedCornerShape(11.dp)
            Text(
                if (confirmReset) "Tap again to erase everything" else "Erase all progress",
                style = andika(16, bold = true),
                color = if (confirmReset) Color.White else Theme.vowel,
                modifier = Modifier
                    .plainButton {
                        if (confirmReset) { progress.reset(); confirmReset = false } else confirmReset = true
                    }
                    .background(if (confirmReset) Theme.vowel else Theme.paper, shape)
                    .border(1.5.dp, Theme.vowel, shape)
                    .padding(horizontal = 16.dp, vertical = 11.dp),
            )
        }
    }
}

@Composable
private fun AdultSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(title, style = andika(12, bold = true).kerning(1.4f), color = Theme.inkSoft)
        content()
    }
}

@Composable
private fun CountRow(k: String, v: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(k, style = andika(16), color = Theme.ink)
        Spacer(Modifier.weight(1f))
        Text(v, style = andika(16, bold = true).copy(fontFeatureSettings = "tnum"), color = Theme.go)
    }
}

/** A titled segmented picker over integer options, saving on change. */
@Composable
private fun GamePicker(title: String, blurb: String, options: List<Int>, value: Int, set: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = andika(16), color = Theme.ink)
        Segmented(options, value, { "$it" }, set)
        Text(blurb.noLoneLastWord(), style = andika(12), color = Theme.inkSoft)
    }
}

@Composable
private fun Credit(name: String, what: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(name, style = andika(16, bold = true), color = Theme.ink)
        Text(what.noLoneLastWord(), style = andika(13), color = Theme.inkSoft)
    }
}

/** Where the child is on the learning path, what finishing this step takes, the
 *  steps around it, and a "start here" for a child who is past the beginning. */
@Composable
private fun PathSummary() {
    val progress = LocalProgress.current
    val steps = LearningPath.steps
    val at = LearningPath.currentIndex(progress)
    var menu by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(steps[at].emoji, style = systemSize(30f))
            // The text column ends where iOS's does (its emoji takes a little more room),
            // so "Moves on when…" breaks at the same words.
            Column(Modifier.padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Now: ${steps[at].title}", style = andika(16, bold = true), color = Theme.ink)
                Text(
                    "Step ${at + 1} of ${steps.size}. Moves on when: ${steps[at].detail}",
                    style = andika(12), color = Theme.inkSoft,
                )
            }
        }
        // Every step, done ones ticked — a map a grown-up can read at a glance.
        Column(Modifier.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            steps.forEachIndexed { i, s ->
                val done = s.isDone(progress)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val tint = if (done) Theme.go else if (i == at) Theme.heart else Theme.inkSoft.copy(alpha = 0.5f)
                    when {
                        done -> Icon(Icons.Rounded.CheckCircle, null, tint = tint, modifier = Modifier.size(19.dp))
                        i == at -> Icon(Icons.Rounded.PlayCircle, null, tint = tint, modifier = Modifier.size(19.dp))
                        // SF "circle": a thin open ring.
                        else -> Box(Modifier.size(19.dp).padding(1.5.dp).border(1.5.dp, tint, CircleShape))
                    }
                    Text(
                        s.title, style = andika(13, bold = i == at),
                        color = if (i == at) Theme.ink else Theme.inkSoft, modifier = Modifier.weight(1f),
                    )
                    if (i < at && i >= progress.pathFloor && !done) {
                        Text("skipped", style = andika(11), color = Theme.inkSoft)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Start them at", style = andika(14), color = Theme.ink)
            Spacer(Modifier.weight(1f))
            Box {
                Text(
                    steps[minOf(progress.pathFloor, steps.size - 1)].title,
                    style = andika(14, bold = true), color = Theme.go,
                    modifier = Modifier.plainButton { menu = true },
                )
                // A white menu in the app's typeface, as iOS draws it — Material's
                // default container is a lavender tint that belongs to no palette here.
                // Short enough to open below the choice and scroll, as iOS's menu does,
                // rather than growing to the top of the screen over the page title.
                DropdownMenu(
                    expanded = menu, onDismissRequest = { menu = false },
                    containerColor = Theme.paper, shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.heightIn(max = 400.dp),
                ) {
                    steps.forEachIndexed { i, s ->
                        DropdownMenuItem(
                            text = { Text(s.title, style = andika(16), color = Theme.ink) },
                            onClick = { progress.setPathFloor(i); menu = false },
                        )
                    }
                }
            }
        }
        Text(
            "For a child who already knows the early steps. The path never places them below this, and moves on from it as usual.",
            style = andika(12), color = Theme.inkSoft,
        )
    }
}

/** All 26 letters, each with three marks: the sound picked out in First Sound
 *  (twice = secure), traced, and met on a card. What to practice at the table. */
@Composable
private fun LetterGrid() {
    val progress = LocalProgress.current
    val c = ReadingContent.shared
    val letters = c.letters.sortedBy { it.lower }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            letters.chunked(7).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { l ->
                        val hits = progress.soundHits[c.phoneme(l)] ?: 0
                        val wrote = l.lower in progress.wroteLetters
                        val met = l.lower in progress.seenLetters
                        val secure = hits >= 2 && wrote
                        Column(
                            Modifier.weight(1f)
                                .background(if (secure) Theme.go else Theme.paperDim, RoundedCornerShape(10.dp))
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(l.lower, style = andika(20, bold = true), color = if (secure) Color.White else Theme.ink)
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                Dot(hits >= 2, secure); Dot(wrote, secure); Dot(met, secure)
                            }
                        }
                    }
                    repeat(7 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        // Two lines, so neither phone leaves a word on its own.
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text("Dots: sound heard right twice · traced · met on a card.", style = andika(12), color = Theme.inkSoft)
            Text("A green tile has all three.", style = andika(12), color = Theme.inkSoft)
        }
        val shaky = letters.filter { l ->
            l.lower in progress.seenLetters &&
                ((progress.soundHits[c.phoneme(l)] ?: 0) < 2 || l.lower !in progress.wroteLetters)
        }.take(6).map { it.lower }
        if (shaky.isNotEmpty()) {
            Text("Worth practicing: " + shaky.joinToString("  "), style = andika(14, bold = true), color = Theme.heart)
        }
    }
}

@Composable
private fun Dot(on: Boolean, secure: Boolean) {
    Box(
        Modifier.size(5.dp).background(
            if (on) (if (secure) Color.White else Theme.go) else Theme.inkSoft.copy(alpha = 0.25f),
            CircleShape,
        )
    )
}

/** The iOS NSMicrophoneUsageDescription, word for word (ios/Info.plist). */
private const val MIC_REASON =
    "So your child can read a word out loud and the app can cheer when they get it. The phone’s own speech service does the listening; Sound It Out keeps no recordings."
