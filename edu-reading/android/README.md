# Sound It Out for Android

A native Kotlin + Jetpack Compose port of the iOS app in `../ios`. The goal is
**identical functionality and look**: same words, same spoken prompts, same logic,
same numbers. The Swift is the reference. Where a Swift comment explains *why*,
the Kotlin keeps that reasoning as a short comment.

This README is the brief for anyone porting a screen. Read "Core APIs" and the
file map before starting.

## Build and run

```sh
cd edu-reading/android
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME=$HOME/Library/Android/sdk

./gradlew assembleDebug testDebugUnitTest

# emulator (AVD "SIO_Pixel": pixel_7, android-35 google_apis arm64). Run only one.
$ANDROID_HOME/emulator/emulator -avd SIO_Pixel &
$ANDROID_HOME/platform-tools/adb install -r app/build/outputs/apk/debug/app-debug.apk
$ANDROID_HOME/platform-tools/adb shell am start -n com.timpson.sounditout/.MainActivity
```

Use the wrapper (`./gradlew`), not Homebrew Gradle. The Homebrew Gradle is 9.x and
AGP 8.7 won't accept it. Pinned versions: Gradle 8.11.1, AGP 8.7.3, Kotlin 2.0.21,
Compose BOM 2024.12.01, navigation-compose 2.8.5, kotlinx-serialization 1.7.3,
compileSdk/targetSdk 35, minSdk 26. `applicationId` is `com.timpson.sounditout`,
and `versionName` 2.0.0 matches iOS `MARKETING_VERSION`.

### Debug launch extras (the iOS `-screen` arguments)

In debug builds, intent extras stand in for the iOS DEBUG launch arguments:

```sh
adb shell am start -n com.timpson.sounditout/.MainActivity --es screen letters --es arg 5
adb shell am start -n com.timpson.sounditout/.MainActivity --es screen home --es world snow
adb shell am start -n com.timpson.sounditout/.MainActivity --es screen home --ei seed 30 --ez seeddrawings true
```

| extra | iOS | meaning |
| --- | --- | --- |
| `screen <name>` | `-screen <name>` | open straight onto that screen. The names are the same as iOS: letters blending wordblending trace draw drawpic freedraw drawsheet gallery strokesheet spell rhyme soundhunt firstsound lettersound match words sentences books session home book heart pictures hub colors shapes numbers world quiz profiles parent shapesheet colorsheet scene sounds. There are also two Android extras: `credits` and `profileeditor`. |
| `arg <value>` | the trailing argument | the start index for letters/numbers, the picture name for drawpic, the set for strokesheet, the title for book |
| `world <id>` | `-world <id>` | force a theme (shown, not saved) |
| `seed <n>` (int) | `-seed n` | reset, then read n words and meet n letters (toasts suppressed) |
| `seeddrawings true` (bool) | `-seeddrawings` | also keep five pictures and five stickers |

See `Route.forDebugScreen` in `nav/Routes.kt`. When a debug screen is the start
destination, back with nothing to pop exits the app.

## Asset pipeline (no binaries duplicated in git)

Everything the app ships comes straight from the iOS tree at build time.
`app/build.gradle.kts` registers two tasks as **generated source directories**
through `androidComponents.onVariants`, so they run before `merge*Assets` and
`merge*Resources`.

- `iosAssets` writes to `build/generated/ios/assets/`:
  - `reading.json` and `photo-credits.json`, from `ios/Resources/Content/`.
  - `photos/<setname>.<ext>`: one file per `ios/Resources/Assets.xcassets/*.imageset`, with the filename read from each `Contents.json`. AppIcon is excluded. There are 391 photos: `dog`, `dog-2`, ….
  - `sounds/*.m4a`: everything in `ios/Resources/Sounds/`, which is the 43 `ph_*.m4a` phoneme clips.
- `iosFonts` writes `build/generated/ios/res/font/andika_regular.ttf` and `andika_bold.ttf`.

**The phoneme clips are licensed recordings and must never be committed.** The
repo is public. The clips are gitignored on iOS (`edu-reading/.gitignore`) and only
ever land in `build/` here. On a fresh machine, restore them with
`tools/sounds/decrypt.sh` (see `tools/phoneme-clips-LICENSES.md`). Without them
the app still builds and behaves like iOS without clips: `Voice.hasAnyLetterAudio`
is false, the sound games disappear from Home, and the path skips them.

The launcher icon is in `app/src/main/res/mipmap-*`. Those PNGs are small, are
committed, and were generated with `sips` from
`AppIcon.appiconset/icon-1024.png`. It's an adaptive icon: the full-bleed iOS icon
is scaled to 76dp inside the 108dp canvas and padded with the icon's amber
`#E89A22`.

## Package layout (`app/src/main/java/com/timpson/sounditout/`)

```
SoundItOutApp.kt        Application: loads content, credits, photos index, LetterFit,
                        Voice; owns Progress/Settings/Profiles; points DrawingStore at filesDir
MainActivity.kt         RootView: provides the locals, loads progress, openedToday, world,
                        DEBUG extras + Seed, AwardToastHost around AppNavHost
core/                   no UI: Content, Progress, Settings, Profiles, Achievements (data),
                        World (data), Voice + Buzz, Path (+ SessionStep, LocalSession),
                        DrawingStore (+ SavedDrawing), PhotoCredits, Shuffle, Store (prefs, Main)
ui/theme/               Theme (colours, Andika, phonics text, LetterFit, card surface,
                        softShadow), Skin (Skin.live = Skin2, grounds, cardSurfaceStyle), Scenery
ui/                     Locals, Chrome (BackChevron, glassCircle, noBackSwipe, plainButton,
                        SystemBarsInk), AwardToast(+Host), StickerBoard, Pictures (+WordPicture)
nav/                    Routes (every destination + DEBUG names), Nav (Nav class + AppNavHost)
screens/                HomeScreen, SceneScreen, SoundGameMode, and every screen as it's ported
screens/placeholders/   one file per unported screen, all in package `...screens`
draw/                   DrawLibrary (names only, partial), DrawArt (placeholder)
```

Every screen composable lives in package `com.timpson.sounditout.screens`,
including the placeholders. Porting a screen means **deleting
`screens/placeholders/XScreen.kt` and adding `screens/XScreen.kt` with the same
signature**. No imports change anywhere.

## Core APIs

### State and environment

SwiftUI `@Observable` + `@Environment` becomes Compose state in plain classes,
provided as CompositionLocals (`ui/Locals.kt`). A read inside composition is
observed.

| Swift | Kotlin |
| --- | --- |
| `@Environment(Progress.self)` | `LocalProgress.current` |
| `@Environment(Settings.self)` | `LocalSettings.current` |
| `@Environment(Profiles.self)` | `LocalProfiles.current` |
| `@Environment(\.session)` | `LocalSession.current` (`SessionStep?`, in core/Path.kt) |
| `@Environment(\.dismiss)` | `LocalNav.current.back()` |
| `NavigationLink { X() }` | `LocalNav.current.go(Route.X)` |
| `Skin.live` / `Skin.current` | `Skin.live` (Skin2) / `Skin.current` (SkinStyle) |
| `Voice.shared`, `DrawingStore.shared` | `Voice`, `DrawingStore.shared` |
| `ReadingContent.shared` | `ReadingContent.shared` |

Persistence works like UserDefaults: SharedPreferences file `sound-it-out`, the
same keys, and JSON snapshots via kotlinx.serialization with the same field names.
The keys are `sound-it-out.progress.<PROFILE-UUID|solo>`, `sound-it-out.settings.v1`,
`sound-it-out.profiles.v1`, `sound-it-out.profile.current` and
`sound-it-out.world`. Drawings are `filesDir/drawings-<uuid|default>.json`. Profile
ids are upper-case UUID strings.

### ReadingContent (core/Content.kt)
- Data classes mirror `reading.json`.
- `phoneme(of: Letter)` and `sounds(of: Word): List<Sound>` (`Sound(grapheme, phoneme)`, `"_"` = silent).
- `sightSet`, `blendVowels`, `syllableConsonants`, `wordLevels`, `pictureCategories`, `words(inDeck)`, `collectibles`.
- `ReadingContent.parse(text)` and `install(c)`, used by the tests.

### Progress (core/Progress.kt)
- Read-only state: `readWords knownWords seenLetters readSentences colours shapes counted awards worlds finishedDecks quizRight wroteLetters spelledWords drawings books soundHits blendRight stickers pathFloor rhymeRight matchWins lastDay`, plus `pending: SnapshotStateList<Award>`.
- Earning: `readWord knewWord metLetter readSentence namedColour namedShape counted(n) finishedDeck wroteLetter heardFirstSound blended keptSticker setPathFloor finishedBook drewPicture spelledWord rhymeGot matchWon answeredQuiz`.
- `openedToday()`, `has(id)`, `opened(world)` (true for every world in debug builds, as on iOS), `knows(word)`, `load(profileId)`, `reset()`.
- Award thresholds match `check()` exactly.

### Settings (core/Settings.kt)
- `listenForVoice showWordOnPictures autoTurn pictureStyle(BOTH/PHOTOS/DRAWINGS) showCardIds numberLevel quizChoices quizReads spellDecoys rhymeChoices matchPairs`.
- Call `save()` after changing them, as on iOS.

### Profiles (core/Profiles.kt)
- `all`, `currentID`, `current`.
- `add(name, face, colour)`, `select`, `remove` (which also clears that child's drawings), `update(p, name, face, colour)`, `setWorld(id)`.
- `Profiles.faces` and `Profiles.colours`.
- The first run makes "Me" silently.

### Voice and Buzz (core/Voice.kt)
- `Voice.say(text, then)` plays the recording `sounds/<text>.m4a` if one is bundled. Otherwise it uses TextToSpeech in en-US at rate 0.72, which is AVSpeech 0.36 against its 0.5 default, and pitch 1.05.
- `Voice.phoneme(id, then)`: `"ng+k"` plays two clips, and `"_"` finishes at once.
- `Voice.soundOut(sounds, word, onStep: (Int?) -> Unit, then)` and `cancelSoundOut()`.
- `whenIdle(done)`, `hasPhoneme(id)`, `hasAnyLetterAudio`.
- `chime()`, `celebrate()`, `render(tones, partials, decay): ShortArray?`, `harpGliss()`, `playEffect(pcm)` and `wav(pcm)`.
- **Completion semantics match iOS.** Every callback is posted to the main thread. The `owner` guard means that when an utterance or clip is interrupted, its stop callback never fires the new one's completion. Replacing a clip drops the old one silently. `whenIdle` can call `done` twice (once from the finish, once from its 2.5 s safety net), exactly like iOS.
- `Buzz.yes()`, `Buzz.no()` and `Buzz.pick()` use predefined vibration effects: double-click, tick, tick.

### Path (core/Path.kt)
- `sealed class Activity` with `LookMix Find Draw DrawWord Rhyme SoundHunt FirstSound LetterSound Letters Trace Words Spell Sentences Book`.
- Each activity has `.emoji .spoken .hasOwnDots .needsSounds .rounds`. `.rounds` is SessionView's `rounds(_:)`.
- `LearningPath.steps`, `currentIndex(p)`, `current(p)`, `session(p)` and `levelTitle`.
- `SessionStep(rounds, onFinish)` has `finish()` (fires once, 0.9 s later) and `scored()`.
- `LocalSession` is null outside Play, so a game checks `LocalSession.current?.scored()`.

### Theme and Skin (ui/theme)
- `hex(0xRRGGBB)` and `Color.mixed(with, amount)`, which stays opaque.
- `Theme.ground paper paperDim line ink inkSoft vowel go heart heartSoft`.
- `andika(size, bold)` returns a TextStyle in sp (1 pt = 1 sp). `systemSize(size)` is for emoji. `TextStyle.kerning(k)`.
- `Phonics(s, size)`, `PhonicsParts(sounds, active, size)` and `PhonicsSentence(s, size, sight)`. The string builders `phonicsString`, `phonicsParts` and `phonicsSentence` return text plus coloured underlines, drawn by `InkText`. `VOWELS`.
- `LetterFit.lowerScale(upper, lower)`, measured from the bundled Andika-Bold.
- `Modifier.cardSurface(tint)` (Theme.swift CardSurface) and `Modifier.cardSurfaceStyle()` (Skin.swift CardSurfaceStyle).
- `Modifier.softShadow(color, radius, y, cornerRadius)` is SwiftUI `.shadow`. Apply it before the background.
- `Skin.live` holds the world, `set(w)`, `card band accent onSky onSkySoft isDark cardInk cardInkSoft cardEdge vowel`.
- `Skin.current` holds `cardFill cardRadius contact ambient stackTilt stackDrop stackFill tileFill`.
- `WorldGround()`, `AppGround()` (Home/hub ground plus Backdrop) and `DeckGround(accent)`.
- `Backdrop()` and `LivingScene` cover all six worlds, animated at about 30 fps, and go still when animator scale is 0.

### Chrome (ui)
- `BackChevron(modifier, action = nav.back)`. Place it at top-start, padded 10/6 inside the safe area.
- `Modifier.glassCircle()`, `Modifier.plainButton(label) {}` (SwiftUI `.buttonStyle(.plain)`), `Modifier.noBackSwipe()` (system-gesture exclusion; see Chrome.kt) and `SystemBarsInk()`.
- `AwardToast`, and `AwardToastHost`, which is already at the root.
- `StickerBoard(stickers, size)`.
- `Pictures.photoCount/photo/drawing/showable` and `WordPicture(word)`.

### Navigation (nav)
- `Route.*` covers every destination. `AppNavHost` registers all of them with iOS-style push and pop slides.
- `Nav.go(route)`, `back()`, `home()` (a session's house button) and `replace(route)`.
- **Play-session activities are not routes.** `SessionScreen` calls the screen composables directly, with `LocalSession` provided, so the session-only parameters (`only`, `known`, `allowed`, `level`) are composable parameters.
- iOS hides the nav bar and draws a BackChevron on every screen. Do the same; there is no top app bar. The system back button and gesture pop as usual. Use `noBackSwipe()` on swipeable cards.

| Route | Screen function |
| --- | --- |
| `Home` | `HomeScreen()` **ported** |
| `Session` | `SessionScreen()` |
| `PictureDecksHub` | `PictureDecksHubScreen()` |
| `PictureWords(deck, mix, mixSize)` | `PictureWordsScreen(deck: String? = null, mix = false, mixSize = 20)` |
| `Quiz` | `QuizScreen()` |
| `SoundGame("blend"/"first")` | `SoundGameScreen(mode: SoundGameMode, only: List<String>? = null)` |
| `LetterSound` | `LetterSoundScreen(only: List<String>? = null, known: List<String> = emptyList())` |
| `Rhyme` | `RhymeScreen()` |
| `Match` | `MatchScreen()` |
| `Letters(start)` | `LettersScreen(start = 0, only: List<String>? = null)` |
| `Blending` | `BlendingScreen()` |
| `WordBlending` | `WordBlendingScreen()` |
| `Words` | `WordsScreen(level: String? = null, allowed: List<String>? = null)` |
| `HeartWords` | `HeartWordsScreen()` |
| `Sentences` | `SentencesScreen(level: Int? = null)` |
| `Books` | `BooksScreen()` |
| `BookReader(title)` | `BookReaderScreen(book: ReadingContent.Book)` |
| `Trace` | `TraceScreen(only: List<String>? = null)` |
| `Spell` | `SpellScreen(level: String? = null)` |
| `Colors` / `Shapes` | `ColorsScreen()` / `ShapesScreen()` |
| `Numbers(start)` | `NumbersScreen(start = 0)` |
| `DrawHub` | `DrawHubScreen()` |
| `FreeDraw` | `FreeDrawScreen()` |
| `Gallery` | `GalleryScreen()` |
| `GuidedDraw(picture, chain)` | `GuidedDrawScreen(picture: DrawPicture, next: DrawPicture? = null)` |
| `World` | `WorldScreen()` |
| `ProfilePicker` | `ProfilePickerScreen()` |
| `ProfileEditor(id?)` | `ProfileEditorScreen(editing: Profile? = null)`. This is a sheet on iOS. |
| `ParentGate` | `ParentGateScreen()` |
| `PhotoCredits` | `PhotoCreditsScreen()` |
| `DrawSheet`, `StrokeSheet(set)`, `ShapeSheet`, `ColourSheet`, `SoundLab` | DEBUG `…Screen()` |
| `Scene` | `SceneScreen()` **ported** |

When a placeholder runs inside a Play session it shows a **Done** button that
calls `session.finish()`, so the whole session flow can be walked before any game
exists.

## Swift → Kotlin file map

| iOS (`ios/Sources/`) | Kotlin | Status |
| --- | --- | --- |
| Content.swift | core/Content.kt | ported |
| Progress.swift | core/Progress.kt | ported |
| Settings.swift | core/Settings.kt | ported |
| Profiles.swift | core/Profiles.kt | ported |
| Achievements.swift | core/Achievements.kt (Award, Awards) + ui/AwardToast.kt (toast, host) | ported |
| World.swift | core/World.kt (data) + ui/theme/Skin.kt (Skin2) + ui/Chrome.kt `SystemBarsInk` (NavInk) | ported |
| Voice.swift | core/Voice.kt (Voice, Buzz) | ported (see differences) |
| Theme.swift | ui/theme/Theme.kt | ported |
| Skin.swift | ui/theme/Skin.kt | ported |
| Scenery.swift | ui/theme/Scenery.kt | ported |
| Chrome.swift | ui/Chrome.kt (`noBackSwipe`) | ported |
| Pictures.swift | ui/Pictures.kt | ported |
| Shuffle.swift | core/Shuffle.kt | ported |
| PhotoCredits.swift | core/PhotoCredits.kt | ported |
| Path.swift | core/Path.kt | ported (model + SessionStep + LocalSession) |
| SoundItOutApp.swift | SoundItOutApp.kt, MainActivity.kt (RootView, Seed), nav/Routes.kt (`-screen`) | ported |
| Views/HomeView.swift | screens/HomeScreen.kt | ported |
| DrawStudio.swift: SavedDrawing, DrawingStore | core/DrawingStore.kt | ported |
| DrawStudio.swift: DrawArt | draw/DrawArt.kt | placeholder (shows the picture's emoji) |
| DrawStudio.swift: GuidedDrawView, FreeDrawView, DrawHub, GalleryView, ColourTools, `DrawLibrary.example` | screens/placeholders/{GuidedDraw,FreeDraw,DrawHub,Gallery}Screen.kt; `example` stub in draw/DrawArt.kt | placeholder, owner TBD |
| DrawLibrary.swift | draw/DrawLibrary.kt | partial (names, order, Crayon, find/after/next/withArticle); owner TBD |
| Strokes.swift (Strokes, StrokeSheet) | screens/placeholders/StrokeSheetScreen.kt | placeholder, owner TBD |
| CardStack.swift (CardStack, Dots, Sparkle, DeckScreen, CardIds, CardTag, AdaptiveCard, OrderToggle, Flip, DeckScale) | — (BackChevron and GlassCircle are already in ui/Chrome.kt) | owner TBD. Needed by every deck. |
| SayCard.swift (SayCard, ListenToSay, ListeningPill, ReadItCelebration) | — | owner TBD |
| Listener.swift (on-device speech recognition) | — | owner TBD (needs RECORD_AUDIO plus SpeechRecognizer with on-device preference) |
| SoundLab.swift | screens/placeholders/SoundLabScreen.kt | placeholder (DEBUG) |
| Views/SessionView.swift (SessionView, StickerReward) | screens/placeholders/SessionScreen.kt | placeholder. StickerBoard is ported in ui/StickerBoard.kt. |
| Views/DeckStyle.swift (DeckStyle, PictureDecksHub) | screens/placeholders/PictureDecksHubScreen.kt | placeholder |
| Views/PictureWordsView.swift (+ MixMemory) | screens/placeholders/PictureWordsScreen.kt | placeholder |
| Views/QuizView.swift | screens/placeholders/QuizScreen.kt | placeholder |
| Views/SoundGameView.swift | screens/placeholders/SoundGameScreen.kt (+ screens/SoundGameMode.kt) | placeholder |
| Views/LetterSoundView.swift | screens/placeholders/LetterSoundScreen.kt | placeholder |
| Views/RhymeView.swift | screens/placeholders/RhymeScreen.kt | placeholder |
| Views/MatchView.swift | screens/placeholders/MatchScreen.kt | placeholder |
| Views/LettersView.swift | screens/placeholders/LettersScreen.kt | placeholder |
| Views/BlendingView.swift (BlendingView, SyllableCard, BlendArrow, WordBlendingView) | screens/placeholders/{Blending,WordBlending}Screen.kt | placeholder |
| Views/WordsView.swift | screens/placeholders/WordsScreen.kt | placeholder |
| Views/HeartWordsView.swift | screens/placeholders/HeartWordsScreen.kt | placeholder |
| Views/SentencesView.swift | screens/placeholders/SentencesScreen.kt | placeholder |
| Views/BooksView.swift (BooksView, BookReader, WrapWords, FlowLayout) | screens/placeholders/{Books,BookReader}Screen.kt | placeholder |
| Views/TraceView.swift (TraceView, StrokeTracer) | screens/placeholders/TraceScreen.kt | placeholder |
| Views/SpellView.swift (+ Shake) | screens/placeholders/SpellScreen.kt | placeholder |
| Views/IdeaDecks.swift (Colors, Shapes, Numbers, Swatch, shapes, ColourSheet, ShapeSheet) | screens/placeholders/{Colors,Shapes,Numbers,ColourSheet,ShapeSheet}Screen.kt | placeholder |
| Views/WorldView.swift (WorldView, ProfilePicker, ProfileEditor) | screens/placeholders/{World,ProfilePicker,ProfileEditor}Screen.kt | placeholder |
| Views/ParentGateView.swift (+ AdultView, PathSummary, LetterGrid) | screens/placeholders/ParentGateScreen.kt | placeholder |
| Views/PhotoCreditsView.swift | screens/placeholders/PhotoCreditsScreen.kt | placeholder |

## Where Android can't be identical

- **chime / celebrate.** iOS plays system sounds 1104 and 1322, which Android can't ship. `chime()` is a short synthesised two-note rise, and `celebrate()` is the synthesised harp gliss from SoundLab's own audition.
- **The speech voice.** TextToSpeech uses the device's engine (Google TTS on the emulator), so the voice differs from AVSpeech's. The rate and pitch are mapped from the Swift values.
- **Shadows.** SwiftUI shadows are drawn as blurred round-rects (`softShadow`, BlurMaskFilter), which looks close. BlurMaskFilter needs hardware support from API 28, so API 26–27 get a sharp shadow edge.
- **Back-swipe.** Android's back gesture can only be excluded over 200dp of height per edge. Apply `noBackSwipe()` to the card itself, not the whole screen.
- **Emoji.** Android renders Noto Color Emoji, not Apple's, so the same characters look different.
- **Reduce Motion** maps to the system "Remove animations" setting (animator duration scale 0).

## Tests

`app/src/test` holds JVM tests that need no device. They parse the real
`reading.json` from the iOS tree; the path comes from the `sio.iosResources`
system property set in Gradle.

- `ContentTest`: `phoneme(of:)`, `sounds(of:)`, every word re-splitting to itself, `shuffledWithin`.
- `PathTest`: step order, sessions, the floor, sound activities dropped when there are no clips, books closing levels.
- `ProgressTest`: award thresholds, world unlocks, snapshot round-trip, old snapshots still loading, came-back, reset, Settings and Profiles persistence.

Use `MemoryStore` in place of SharedPreferences, `Main.immediate = true` to run
delayed work inline, and `Voice.clips` to simulate bundled clips.
