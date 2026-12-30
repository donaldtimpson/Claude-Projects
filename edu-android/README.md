# Lyceum for Android

A native Kotlin + Jetpack Compose port of `edu-ios`, against the same
`/api/mobile/v1` backend in `edu-web`. The iOS app is the reference: where a
screen exists on both, it should behave the same way and use the same words.

## Running it

Everything needed is already on this machine; there is no separate SDK install.

```sh
cd edu-android
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME=$HOME/Library/Android/sdk

./gradlew assembleDebug

# an emulator, if one isn't already up
# headless; a windowed emulator hangs on this Mac
$ANDROID_HOME/emulator/emulator -avd Lyceum_A -no-window -gpu swiftshader_indirect -no-audio &

$ANDROID_HOME/platform-tools/adb install -r app/build/outputs/apk/debug/app-debug.apk
$ANDROID_HOME/platform-tools/adb shell am start -n com.timpsonlyceum.lyceum/.MainActivity
```

Or just open the folder in Android Studio and press Run.

The app talks to **production** by default, so it works from an emulator with no
LAN address to keep in sync. To point it at `npm run dev` on this Mac, set
`AppConfig.override = "http://10.0.2.2:3000"` (a debug build takes it at launch: `am start -n com.timpsonlyceum.lyceum/.MainActivity --es apiBase http://10.0.2.2:3000`) — `10.0.2.2` is the host as seen
from inside the emulator.

Versions are pinned: Gradle 8.11.1, AGP 8.10.1, Kotlin 2.0.21, compileSdk and
targetSdk 36 (Android 16, which Play requires), minSdk 26. Release builds are
shrunk with R8 (`app/proguard-rules.pro`). The Homebrew Gradle is 9.x, which AGP will not accept — use the
wrapper (`./gradlew`), not `gradle`.

## What's here

Parity with the iOS app as of 1.1.0 (the leather-and-gold redesign), screen for
screen, in light and dark, ported and then checked two ways in December 2026: an
independent line-by-line audit of every screen against its Swift source, and side
by side screenshots against the iOS design tour (`edu-ios/tools/audit.sh`).

| Area | State |
| --- | --- |
| Courses: catalog, search, Up next, categories, course page, syllabus, registration, course map, Hall of Scholars, scholar pages | Done |
| Lecture: video, notes (KaTeX, Share as PDF), quiz, Hall of Aces, prev/next, practice | Done; video **unverified on hardware** |
| Course test, course review, problem sets with inline solutions | Done |
| Daily review (spaced repetition) | Done |
| Progress, class hub, homework submission, achievements, Settings (appearance), delete account | Done |
| Drills: all 63, Practice / Learn / Rapid Fire, tap-to-locate in landscape | Done |
| `lyceum://` deep links (same paths as iOS `Router.open`) | Done |
| Offline write queue | Done (same four writes as iOS) |
| Lecture discussion | Ported (thread, compose, reply, delete, Report, Block); off in release as on iOS, debug builds turn it on with `--ez comments true` |

Signed-out behaviour matches iOS and is the thing not to regress: the app opens
on the catalog, and lectures, notes, quizzes, and drills all work with no
account. Only Review and saved progress need one, and each says what signing in
buys rather than refusing.

Release builds and the Play listing: see `PLAY_STORE.md`.

## Design system

`ui/theme/Theme.kt` mirrors `edu-ios/Sources/Theme.swift`: the same role tokens
(`page`, `card`, `ink`, `accent`, …) with a light and a dark value each, resolved
from snapshot state so a plain `Theme.ink` works anywhere, Canvas included. The
older names (`parchment`, `gold300`, …) alias them exactly as on iOS. Fonts are
Source Serif 4 / Inter / Cinzel, one static file per weight cut from the iOS
variable fonts (variable weights came out Regular after a cold start).

`ui/components/Ornaments.kt` is `Ornaments.swift`: leather, gilt, the masthead
and its chrome bar (`ChromeScreen`), codex lists, `GiltBar`, `GradeRing`,
medallions. `Common.kt` is `Components.swift`. Port a screen by reaching for the
same names.

## Known gaps

**The video player is unverified on hardware.** The IFrame player loads on the
emulator (title, controls, full-screen button) but the emulator does not decode
video, exactly as the iOS Simulator doesn't.

**Country flags are emoji, as on iOS.** Each flag is drawn as its own text run so
the system emoji font composes it, at 0.77× iOS's point size because Noto's flags
are larger than Apple's (`FLAG_EMOJI_SCALE` in QuizKit). The app carries
EmojiCompat (androidx.emoji2, through Compose), so a device font without a flag
gets EmojiCompat's glyph rather than two boxed letters. US states use bundled flag
images (`assets/drills/flags`), as on iOS.

**Type follows iOS's optical sizing.** Inter and Source Serif 4 have an `opsz` axis
that iOS sets to the point size automatically; `serif()`/`ui()` in `Theme.kt` pin
it the same way, so a line sets to the same width on both.

**Same problems on both, for comparison.** A debug build started with
`--es seed 7` (iOS: launch environment `LYCEUM_SEED=7`) restarts one shared
SplitMix64 stream at every drill session, so both apps show identical drill
problems and option orders (`drills/DrillRandom.kt`). `--es seed ""` turns it off.

**No Play Store account yet.** Everything else for release is ready; see
`PLAY_STORE.md`.

## Layout

```
drills/     the drill engine — pure generators, JSON-backed grammar and geo,
            the category lists, Learn's scheduler, and DrillStore
model/      the API contract, mirroring edu-ios Sources/Models
net/        AppConfig, TokenStore, ApiClient, Repository
offline/    the write queue (watched, quiz, drill session, review grade)
ui/theme/   palette and type, names matched to the iOS Theme
ui/components/  Ornaments (leather, gilt, chrome), Common, QuizKit, WebViews
ui/graphs/  each area's routes: Courses, Lecture, Account, Drills
ui/screens/ the screens
ui/         Navigation (tabs, Routes), DeepLinks, Celebrations
assets/     grammar.json, lessons.json (written by tools/grammar/build_app_content.py),
            capitals, the two atlases, state flags, the notes WebView's fonts
```

To see the app in a given state quickly: `adb shell am start -a
android.intent.action.VIEW -d "lyceum://courses/<id>/<videoId>"
com.timpsonlyceum.lyceum`, and `adb shell cmd uimode night yes|no` for the theme
(the app follows the system unless Settings says otherwise).
