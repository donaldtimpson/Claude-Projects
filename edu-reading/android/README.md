# Sound It Out for Android

A native Kotlin + Jetpack Compose port of the iOS app in `../ios`. The goal is
**identical functionality and look**: same words, same spoken prompts, same logic,
same numbers. The Swift is the reference. Where a Swift comment explains *why*,
the Kotlin keeps that reasoning as a short comment.

This README is the brief for anyone porting a screen. Read "Core APIs" and the
file map before starting. Releasing to Google Play: see `PLAY_STORE.md`.

## Build and run

```sh
cd edu-reading/android
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME=$HOME/Library/Android/sdk

./gradlew assembleDebug testDebugUnitTest

# emulator (AVD "SIO_Pixel": pixel_7, android-35 google_apis arm64). Run only one, and
# headless: windowed hangs. An android-36 image is installed too (Play target).
$ANDROID_HOME/emulator/emulator -avd SIO_Pixel -no-window -gpu swiftshader_indirect &
$ANDROID_HOME/platform-tools/adb install -r app/build/outputs/apk/debug/app-debug.apk
$ANDROID_HOME/platform-tools/adb shell am start -n com.timpson.sounditout/.MainActivity
```

Use the wrapper (`./gradlew`), not Homebrew Gradle. The Homebrew Gradle is 9.x and
AGP 8.10 won't accept it. Pinned versions: Gradle 8.11.1, AGP 8.10.1, Kotlin 2.0.21,
Compose BOM 2024.12.01, navigation-compose 2.8.5, kotlinx-serialization 1.7.3,
compileSdk/targetSdk 36 (Android 16, which Play requires of new apps), minSdk 26.
Release builds are shrunk by R8 (`app/proguard-rules.pro`). `applicationId` is `com.timpson.sounditout`,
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
| `seeddrawings true` (bool) | `-seeddrawings` | also keep five pictures and five stickers (with seed ≥ 20: eight rhymes, eight Sound Hunt words and s a t p i n heard right, so the path is at Letters: s a t p i n) |
| `seedwriting true` (bool) | `-seedwriting` | also trace all twenty-six letters (Every Letter Written opens the Reef); with `seed 100` the child has honestly earned every place, for the places' screenshots |
| `drawstate colour\|alive\|freegrass` | `-drawstate …` | with `screen drawpic`: start with the example already traced (colouring / finished / all but the free part) |
| `autoflip true` / `slowflip true` (bool) | `-autoflip` / `-slowflip` | decks turn by themselves every 3.2 s (9 s slowed), and slowflip slows the throw and turn right down, so a turn can be screenshotted mid-move |
| `level <n>` | `-level n` | the Numbers deck counts to n, whatever the setting |
| `fixeddeal true` (bool) | `-fixeddeal` | every shuffle and random pick comes from one seeded generator (core/Shuffle.kt `Dice`, written identically in Shuffle.swift), keyed by what is dealt, so the two platforms deal the same cards for side-by-side screenshots |
| `realunlocks true` (bool) | `-realunlocks` | places open only when earned, as in release (debug builds otherwise open all six), so My World's locked places can be photographed |
| `pathfloor <n>` (int) | `-pathfloor n` | set the path floor as "Start them at" does (step n, 0-based; after `seed`, which resets), to open a session further along the path |
| `soundhold <n>` (int) | `-soundhold n` | a sounding-out (Words, books, Build a Word) stops on its n-th sound (0-based), lit, so both platforms can be photographed on the same sound |
| `drawstate part` | `-drawstate part` | only the first part traced, as the example draws it (with `screen drawpic`, or launched from Home into a Play session's draw step) |
| `drawtime <t>` | `-drawtime t` | every living picture (the fridge's fish, the session's rain) holds still at moment `t`, for photographs |
| `scenetime <t>` | `-scenetime t` | every place's scene (snow, planets, fish, blossom) holds still at moment `t` on the scene clock, so both phones show it in the same place |
| `bursttime <g>` | `-bursttime g` | the read-it burst (a word read, a Match Up board won) holds still at point `g` of its run (0 to 1, after easing), so both phones catch the same moment |
| `drawstate choose` / `drawstate scribble` | `-drawstate choose` / `-drawstate scribble` | `choose` (with `screen drawpic`): every part before the first choose-your-own part already traced, as the example draws it. `scribble` (with `screen freedraw`): the blank page starts with the same two blue strokes on both, so where Finished puts a sticker matches |

With `fixeddeal`, picks made where a view can be built many times (a new player card's face and colour, the parental gate's numbers) use `pickedElement` / `Dice.pickInt`: always the key's first draw, never counted, because SwiftUI runs a view's init far more often than Compose remembers a value.

See `Route.forDebugScreen` in `nav/Routes.kt`. When a debug screen is the start
destination, back with nothing to pop exits the app.

## Asset pipeline (no binaries duplicated in git)

Everything the app ships comes straight from the iOS tree at build time.
`app/build.gradle.kts` registers two tasks as **generated source directories**
through `androidComponents.onVariants`, so they run before `merge*Assets` and
`merge*Resources`.

- `iosAssets` writes to `build/generated/ios/assets/`:
  - `reading.json` and `photo-credits.json`, from `ios/Resources/Content/`.
  - `photos/<setname>.<ext>`: one file per `ios/Resources/Assets.xcassets/*.imageset`, with the filename read from each `Contents.json`. AppIcon is excluded. There are 391 photos (by 324 photographers): `dog`, `dog-2`, ….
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
                        (+ GameParts, ChoiceTiles, Deal: shared by the games, books and Play session)
screens/placeholders/   one file per unported screen, all in package `...screens`
draw/                   the Draw studio's non-screen code: Strokes, DrawLibrary, DrawArt (+ example),
                        GuidedDrawModel + StrokeTracerModel (the tracing rules, JVM-tested),
                        ColourTools (+ DrawTray UI), DrawGeometry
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
- `openedToday()`, `has(id)`, `opened(world)` (true for every world in debug builds, as on iOS, unless the `realunlocks` extra is set), `knows(word)`, `load(profileId)`, `reset()`.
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
- `chime()`, `celebrate()` (each on its own track, so they overlap like iOS system sounds), `render(tones, partials, decay): ShortArray?`, `harpGliss()`, `playEffect(pcm)` (one at a time, for SoundLab) and `wav(pcm)`.
- **Completion semantics match iOS.** Every callback is posted to the main thread. The `owner` guard means that when an utterance or clip is interrupted, its stop callback never fires the new one's completion. Replacing a clip drops the old one silently. `whenIdle` can call `done` twice (once from the finish, once from its 2.5 s safety net), exactly like iOS.
- **Backgrounding (Android-only).** iOS suspends the app when it leaves the screen, so nothing carries on from the pocket. Here `SoundItOutApp` calls `Voice.background()` when the last activity stops (not on rotation): speech, clips and effects stop, and the interrupted prompt (or one asked for meanwhile: a timer in a chain still fires) is held. `Voice.foreground()` says it again from the start, and its completion carries the chain on, so nothing is cut in half or skipped.
- **Debug voice trace.** Debug builds log every say / phoneme / effect start, finish, cancel (a prompt replaced before it finished), stale callback, soundOut step, and background/foreground to logcat tag `SIOVoice`: `adb logcat -s SIOVoice`. Release builds compile it out (`BuildConfig.DEBUG`).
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

### Decks (ui/CardStack.kt, ui/AdaptiveCard.kt, ui/SayCard.kt, ui/Shapes.kt, core/Listener.kt)
- `DeckScreen(title, count, index: MutableState<Int>, accent, onTap, ordered?, speaks, advance, onAdvance, onHold) { i -> card }`: ground, card, dots, back chevron, order toggle. A `Binding` is a `MutableState`.
- `CardStack(...)` is the card on its own; `Dots(count, index, accent)` the dots/scrubber (Books uses it). Bump `advance` to turn the card as a swipe would. In a Play session, turning past the last card calls `session.finish()`.
- `LocalDeckScale.current` is `@Environment(\.deckScale)` (DeckScaled). `CardIds`, `CardTag(id)`, `OrderToggle`, `Sparkle`.
- `AdaptiveCard(modifier, aspect, art = {}, caption = {})`.
- `SayCard(text, size, sentence, accent, caption, sounds, active) { onSaid }`, `ListenToSay(word, modifier, accent, pop, inFront, onMatch) { content }` (the `.listensToSay` modifier), `ListeningPill`, `ReadItCelebration(accent)` (200dp, bursts beyond), `markRead(word, progress)`, `celebrateMark()`, `FitText`.
- `Listener(context)`: `listen(word) {}`, `stop()`, `state`, `level`; `Listener.isAuthorized(context)`; `Listener.matches/normalize/editDistance`; `rememberListenerAccess()` for the grown-ups' toggle.
- `swiftUISpring(response, damping)` and `SwiftEaseIn/Out/InOut` match SwiftUI's animation curves. `DeckOnChange(value) {}` is `.onChange(of:)`.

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
| DrawStudio.swift: DrawArt, `DrawLibrary.example` | draw/DrawArt.kt (`DrawArt`, `DrawArtStyle`, `DrawLibrary.example`) | ported |
| DrawStudio.swift: GuidedDrawView, OptionPreview, TapHint | screens/GuidedDrawScreen.kt (UI) + draw/GuidedDrawModel.kt (state, tolerances, timers) | ported |
| DrawStudio.swift: ColourTools | draw/ColourTools.kt (gesture logic, stickers, undo) + draw/DrawTray.kt (Tray, `dragEvents`) | ported |
| DrawStudio.swift: FreeDrawView, DrawHub, GalleryView | screens/{FreeDraw,DrawHub,Gallery}Screen.kt | ported |
| DrawLibrary.swift | draw/DrawLibrary.kt (+ withArticle/after/next from DrawStudio.swift) | ported (all 31 pictures) |
| Strokes.swift (Strokes, StrokeSheet) | draw/Strokes.kt, screens/StrokeSheetScreen.kt | ported |
| SoundItOutApp.swift: DEBUG drawsheet grid | screens/DrawSheetScreen.kt | ported |
| CardStack.swift (CardStack, Dots, Sparkle, DeckScreen, CardIds, CardTag, AdaptiveCard, OrderToggle, Flip, DeckScale) | ui/CardStack.kt (+ `LocalDeckScale`, `swiftUISpring`, `SwiftEase*`, `DeckOnChange`), ui/AdaptiveCard.kt; BackChevron/GlassCircle in ui/Chrome.kt; Flip is a graphicsLayer rotationY | ported |
| SayCard.swift (SayCard, ListenToSay, ListeningPill, ReadItCelebration, markRead, celebrateMark) | ui/SayCard.kt (+ `FitText`, the one-line shrink-to-fit) | ported |
| Listener.swift (on-device speech recognition) | core/Listener.kt (+ `rememberListenerAccess()` = `requestAccess`) | ported (see differences) |
| SoundLab.swift | screens/SoundLabScreen.kt | ported (DEBUG; the iOS system-sound section auditions ToneGenerator tones instead) |
| Views/SessionView.swift (SessionView, StickerReward) | screens/SessionScreen.kt (StickerBoard in ui/StickerBoard.kt) | ported |
| Views/DeckStyle.swift (DeckStyle, PictureDecksHub) | screens/PictureDecksHubScreen.kt | ported |
| Views/PictureWordsView.swift (+ MixMemory) | screens/PictureWordsScreen.kt | ported |
| Views/QuizView.swift | screens/QuizScreen.kt | ported (no `-quizread`/`-autoright` screenshot flags) |
| Views/SoundGameView.swift | screens/SoundGameScreen.kt (+ SoundGameMode.kt; dealing in Deal.kt, tiles in ChoiceTiles.kt) | ported |
| Views/LetterSoundView.swift | screens/LetterSoundScreen.kt (dealing in Deal.kt) | ported |
| Views/RhymeView.swift | screens/RhymeScreen.kt (dealing in Deal.kt) | ported |
| Views/MatchView.swift | screens/MatchScreen.kt | ported |
| Views/LettersView.swift | screens/LettersScreen.kt | ported |
| Views/BlendingView.swift (BlendingView, SyllableCard, BlendArrow, WordBlendingView) | screens/BlendingScreen.kt (+ SyllableCard, BlendArrow), screens/WordBlendingScreen.kt | ported |
| Views/WordsView.swift | screens/WordsScreen.kt | ported |
| Views/HeartWordsView.swift | screens/HeartWordsScreen.kt | ported |
| Views/SentencesView.swift | screens/SentencesScreen.kt | ported |
| Views/BooksView.swift (BooksView, BookReader, WrapWords, FlowLayout) | screens/BooksScreen.kt, screens/BookReaderScreen.kt (WrapWords = FlowRow) | ported |
| Views/TraceView.swift (TraceView, StrokeTracer, Mapper) | screens/TraceScreen.kt (UI) + draw/StrokeTracerModel.kt (judging, demo, `TraceMapper`) | ported |
| Views/SpellView.swift (+ Shake) | screens/SpellScreen.kt (dealing in Deal.kt) | ported |
| Views/IdeaDecks.swift (Colors, Shapes, Numbers, Swatch, shapes, ColourSheet, ShapeSheet) | screens/{Colors,Shapes,Numbers,ColourSheet,ShapeSheet}Screen.kt; Swatch, AnyShapeProxy (a Compose `Shape`), starPath, hexString in ui/Shapes.kt | ported |
| Views/WorldView.swift (WorldView, ProfilePicker, ProfileEditor) | screens/{World,ProfilePicker,ProfileEditor}Screen.kt (+ screens/WorldKit.kt: inline title bar, adaptive grid, segmented picker, toggle) | ported (the editor is pushed, not a sheet) |
| Views/ParentGateView.swift (+ AdultView, PathSummary, LetterGrid) | screens/ParentGateScreen.kt | ported ("Listen for their voice" asks for RECORD_AUDIO behind the gate) |
| Views/PhotoCreditsView.swift | screens/PhotoCreditsScreen.kt | ported |

## Where Android can't be identical

- **chime / celebrate.** iOS plays system sounds 1104 and 1322, which Android can't ship. `chime()` is a short synthesised two-note rise, and `celebrate()` is the synthesised harp gliss from SoundLab's own audition.
- **Listening ("listen for their voice").** Android's SpeechRecognizer ends after each pause, so `Listener` restarts it after every result or error until it is stopped or matches. It uses the on-device recogniser when `isOnDeviceRecognitionAvailable` (API 31+), otherwise `EXTRA_PREFER_OFFLINE` — like iOS, which only forces on-device when it's supported. `EXTRA_BIASING_STRINGS` (API 33+) stands in for `contextualStrings`. The mic level comes from `onRmsChanged` (dB), not a tap on the raw buffer. Some recognisers play a start beep on each restart. Permission is RECORD_AUDIO, asked for from the grown-ups' area through `rememberListenerAccess()`.
- **The microphone's reason.** iOS shows the app's own reason (NSMicrophoneUsageDescription) inside its permission alert; Android's system dialog has no room for one, so the grown-ups' area first shows the same words in the app's alert (Not Now / Continue), then the system question. iOS asks twice (speech recognition, then microphone); Android once.
- **Safe area on its side.** Android insets only the camera-cutout side in landscape; the app uses `WindowInsets.safeArea` (ui/SafeArea.kt: `safeDrawing` with left and right made equal), which is what the iPhone's safe area is, so centred layouts stay centred. Use it instead of `safeDrawing`.
- **Text size.** The font scale is pinned to 1 in MainActivity, as iOS pins Dynamic Type (see the iOS README, Typography).
- **AdaptiveCard's blurred wash** needs RenderEffect (API 31+). Below that the mat around a wide photo is the plain card colour.
- **The speech voice.** TextToSpeech uses the device's engine (Google TTS on the emulator), so the voice differs from AVSpeech's. The rate and pitch are mapped from the Swift values.
- **Shadows.** SwiftUI shadows are drawn as blurred round-rects (`softShadow`, BlurMaskFilter), which looks close. BlurMaskFilter needs hardware support from API 28, so API 26–27 get a sharp shadow edge.
- **Back-swipe.** Android's back gesture can only be excluded over 200dp of height per edge. Apply `noBackSwipe()` to the card itself, not the whole screen.
- **Emoji.** Android renders Noto Color Emoji, not Apple's, so the same characters look different.
- **Reduce Motion** maps to the system "Remove animations" setting (animator duration scale 0).
- **Draw studio.** SwiftUI's "compact vertical size class" (the side-by-side canvas and tray) is taken as a window under 500dp tall and wider than tall. SF Symbols become Material icons (Replay, PlayArrow, Check, Add, Delete, TouchApp), except the tray's undo (`arrow.uturn.backward`) and Finished tick (`checkmark`, heavy), which are drawn to the SF shapes and the marker's `arrowtriangle.right.fill` is drawn as a triangle. The 1/60 s Timers are coroutine/Handler ticks. Everything that decides whether a stroke counts is the Swift logic, unchanged (see draw/GuidedDrawModel.kt).
- **SF Symbols in the games** are Material Rounded icons: ear.fill → Hearing, waveform → GraphicEq, speaker.wave → VolumeUp (Find It's big `speaker.wave.3.fill` is drawn: `SpeakerWave3` in ui/Chrome.kt), forward.end.fill → SkipNext, house.fill → Home, questionmark → QuestionMark. Little Books has no system navigation bar, so its "Little Books" title sits beside a BackChevron.
- **Late callbacks in the games are guarded.** Where a Swift game's `asyncAfter` could still fire after the view left (speaking over the next activity, a Match board resetting twice, Find It's 3 s fallback arming the next question early, a Spell skip during the cheer skipping two words, a skipped session step's own late finish advancing twice), the Kotlin checks a generation / liveness flag first. In a Play session a game also stops its prompt chain the moment its step starts sliding out (`LocalExiting`).

## Tests

`app/src/test` holds JVM tests that need no device. They parse the real
`reading.json` from the iOS tree; the path comes from the `sio.iosResources`
system property set in Gradle.

- `ContentTest`: `phoneme(of:)`, `sounds(of:)`, every word re-splitting to itself, `shuffledWithin`.
- `PathTest`: step order, sessions, the floor, sound activities dropped when there are no clips, books closing levels.
- `ListenerTest`: the generous matching (normalize, anywhere-in-the-phrase, one or two letters' slack).
- `ProgressTest`: award thresholds, world unlocks, snapshot round-trip, old snapshots still loading, came-back, reset, Settings and Profiles persistence.
- `draw/StrokesTest`: the stroke language (spacing, arc direction, dots, waves, spirals), every glyph and all 31 pictures parse, `example`.
- `draw/GuidedDrawTest`: the iOS DrawStudioTests run against `GuidedDrawModel` (rain, snowman one touch per part, tree + free grass, small circle either way, grass in many blades, cat ear choices) plus colouring, stickers, the 0.6 s grace, hints. `FakeTime` drives the timers.
- `draw/StrokeTracerTest`: letter tracing — start tolerance, no backwards, lift and carry on, dots, the demo.
- `DealTest` (screens): the games' dealing rules — First Sound has exactly one right choice, Sound Hunt never offers the same sounds twice, Letter Sounds never repeats and favours sounds short of two hits, Rhyme decoys come from other families, Build a Word's pool order and tray (word + n decoys, one a vowel).

Use `MemoryStore` in place of SharedPreferences, `Main.immediate = true` to run
delayed work inline, and `Voice.clips` to simulate bundled clips.
