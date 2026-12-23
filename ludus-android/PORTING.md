# Porting Ludus to Android — the Swift → Kotlin map

Every world agent follows this file. The foundation (`core/`, `kit/`, `nav/`, `games/GameRegistry.kt`)
is shared: **don't edit it** — write a private helper in your own file and report the gap. The reference
port is **Ballista** (`games/temple/Ballista.kt`, from `TempleBallistaView.swift`): read it side by side
with the Swift before starting; it uses almost every pattern below.

```
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ANDROID_HOME=$HOME/Library/Android/sdk
cd ludus-android && ./gradlew assembleDebug -q
```

## Where things live

| Swift | Kotlin |
|---|---|
| `LudusTheme.swift` (Lu, luFont, luSerif, luGlass, LudusButton, LudusCloseButton, HeartsRow, StatPill, LaurelFrame, romanNumeral, luShade) | `core/LudusTheme.kt`, `core/LudusViews.kt`, `core/Economy.kt` (romanNumeral) |
| `LudusStore`, `LudusProgress`, `LudusPlays`, `LudusSettings`, `Haptics`, `GameGoal`, `Medal`, `HowTo` | `core/LudusStore.kt`, `core/Progress.kt` |
| `Economy.swift` (`LudusEconomy`, rank, `midSentence`) | `core/Economy.kt` |
| `Profiles.swift` (data model) | `core/Profiles.kt` (`LudusProfiles` = `LudusProfiles.shared`) |
| `Worlds.swift` (`GameID`, `GameSpec`, `LudusWorld`, `ludusWorlds`) + WorldView's `worldPlaces` | `core/Worlds.kt` (`world.place` = `worldPlaces[subject]`) |
| `GeoData/GeoShapes/GeoAtlas.swift`, `parseSVGPath`, `CountryContextView` | `core/Geo.kt` |
| `LudusAccess.swift` | `core/LudusAccess.kt` |
| `GameClock.swift` (GameClock, AmbientLayer/Art/Track/Sprite, AmbientBob, ambientBreath) | `core/GameClock.kt` |
| `Sfx.swift` / `ToneSynth.swift` / `LibraryVoice.swift` / `LudusAudio.swift` | `core/Sfx.kt`, `core/ToneSynth.kt`, `core/LibraryVoice.kt`, `core/LudusAudio.kt` (one mixer) |
| `GameKit.swift` (`ArcadeModel`, `ArcadeResult`) | `kit/ArcadeModel.kt` |
| `GameKit.swift` (`ArcadeShell`, `GameEmblem`, `PharosEmblem`, `IdleNudgeHand`, `TouchClock`) | `kit/ArcadeShell.kt`, `kit/GameFeelKit.kt` (TouchClock) |
| `LudusStage`, `ArcadeLayout`, `HUDSpace`, `ludusBleed`, `ludusMirrorBleed`, env keys | `kit/LudusStage.kt` |
| `ShellViews.swift` (ShellVoice, ShellToast, LaurelPath, LaurelMedal, cards…) | `kit/ShellVoice.kt`, `kit/ShellViews.kt` |
| `ShellFeel.swift` (ArcadeFeel, ArcadeFX, ArcadePraise, bursts, notices, MissVignette, shake) | `kit/ShellFeel.kt` (`libHash` lives here too) |
| `GameFeelKit.swift` + `FeelAnchor.swift` | `kit/GameFeelKit.kt` |
| `LibraryVoice.swift` (`LibrarySpeakerButton`, `LibraryShake`) + `LibraryKit.swift` (`LibraryBurst`, `Parchment`, `libMarked`) | `kit/LibraryKit.kt` |
| `ludusGame(_:onClose:)` | `games/GameRegistry.kt` + your `games/<world>/<World>Games.kt` |
| `LudusApp.swift` routing, DEBUG screens | `nav/LudusNav.kt`, `MainActivity.kt` |
| SF Symbols | `core/Symbols.kt` (`Symbol(name, size, color, weight = …)`) |
| `Image("Name")` (asset catalog) | `core/LudusImages.kt` (`LudusImage("Name", Modifier.size(…))`) |

## Your world file

Register each game in **your** file only, e.g. `games/forum/ForumGames.kt`:

```kotlin
val forumGames: Map<GameID, GameScreen> = mapOf(
    GameID.milestone to { onClose -> MilestoneMasonView(onClose) },
)
```

One Kotlin file per Swift game file is the norm (`games/forum/MilestoneMason.kt`), plus a
`<World>Kit.kt` for the Swift `…Kit.swift` your world shares (VesuviusKit, MarketKit, TheatreKit,
LighthouseKit, ForumFolk …). Keep Swift's names: `MilestoneModel`, `MilestoneMasonView`, private
pieces `private`. Package `com.timpsonlyceum.ludus.games.<world>`.

## Units and numbers

* **Points = dp.** Every SwiftUI number ports as is (`frame(width: 44)` → `Modifier.size(44.dp)`,
  `.font(luFont(19))` → `luFont(19f)`). Inside `LudusStage` (every screen, every game) the density is
  scaled so a dp IS a stage point on tablets too, and the font scale is pinned to 1.
* Colours: `Color(hex: Lu.ink)` → `colorHex(Lu.ink)`; `.opacity(0.5)` → `.opacity(0.5f)`;
  `Color.white` → `Color.White`. `luShade(hex, amt)` as Swift.
* **Rounding: Swift `x.rounded()` is half-away-from-zero. Use `x.rounded()` from `core/SwiftMath.kt`**
  (Kotlin's `round()` is half-even, `Math.round` half-up — both change content). See that file for
  the other Swift numerics (`rounded(.up)` → `roundedUp()`, `Int.random(in: a...b)` → `(a..b).random()`).
* `String(format: "%.2f", x)` → `String.format(Locale.US, "%.2f", x)` (never the device locale).
* Swift `switch … fallthrough` → call the next case's code yourself (Ballista's `challenge(c + 1)`).
* `stride(from:through:by:)` on Doubles → write the loop (Ballista's `bStride` keeps Swift's
  `(v / step).rounded() * step`).

## The model

```swift
@MainActor private final class FooModel: ArcadeModel {
    @Published var q = …;  @Published var stage: Stage = .idle
    override func perLevel(_ level: Int) -> Int { 10 }
    init() { super.init(key: GameID.foo.rawValue) }
    override func onBegin() { next() }
    override func botAct(correct: Bool) { … }
}
```
```kotlin
private class FooModel : ArcadeModel(GameID.foo.rawValue) {
    var q by mutableStateOf(…);  var stage by mutableStateOf(Stage.idle)
    var roundID by mutableIntStateOf(0)
    override fun perLevel(level: Int): Int = 10
    override fun onBegin() = next()
    override fun botAct(correct: Boolean) { … }
    override val botReady: Boolean get() = …        // a computed Swift `var botReady: Bool`
    override val idleNudgeOK: Boolean get() = …
}
```

Everything on `ArcadeModel` keeps its Swift name and meaning: `phase` (`Phase.intro/playing/paused/
celebrating/over`), `level`, `startLevel`, `progress`, `d`, `ramp(a, b, from = , to = )`, `rampInt`,
`tier(listOf(…), keep = )`, `tierWeights`, `chance(p, from = , to = )`, `hit(points = )`, `miss(reason = ,
delay = )`, `finish`, `pause`, `resume`, `continueRun`, `dying`, `runID`, `combo`, `hearts`, `den`,
`burst(at = Offset(x, y))`, `praise(roundID, speak = , show = )`, `botRoll(round, correct)`,
`timeScale`, `paced(s)`, `payout`, `startChoices`, `goal`, `shellBurst`, `pausesOnRelayout`,
`ArcadeModel.live`, `ArcadeModel.lastStreak(key)`. `ramp`'s defaults: `ramp(60.0, 140.0, to = 8.0)`.

**Timers behind phase guards.** Swift's pattern ports one-to-one with `Main.after`:

```kotlin
private var gen = 0
private fun later(t: Double, f: (FooModel) -> Unit) {
    val g = gen
    Main.after(t) { if (gen == g && phase == Phase.playing) f(this) }
}
```
`DispatchQueue.main.asyncAfter` → `Main.after(seconds) { }`, `DispatchQueue.main.async` → `Main.async { }`,
`Date()` for intervals → `Main.now()` (seconds, monotonic). Never use `Thread.sleep`/coroutines in a
model; never `GlobalScope`. A `Task { … }` loop in a view → `LaunchedEffect(key) { while (true) { delay(…) } }`.

**State discipline (frame budget).** Every `mutableStateOf` read recomposes its reader on change. Never
write model state per frame. Position/time per frame lives in the draw phase (see below).

## The view

```swift
struct FooView: View {
    let onClose: () -> Void
    @StateObject private var model = FooModel()
    var body: some View {
        ArcadeShell(model: model, spec: GameID.foo.spec!, accent: Lu.coral,
                    onClose: { LibraryVoice.stop(); onClose() }, backdrop: { FooScene() }) { FooPlay(model: model) }
        .onDisappear { LibraryVoice.stop() }
    }
}
```
```kotlin
@Composable
fun FooView(onClose: () -> Unit) {
    val model = remember { FooModel() }
    ArcadeShell(model, GameID.foo.spec!!, accent = Lu.coral,
        onClose = { LibraryVoice.stop(); onClose() }, backdrop = { FooScene() }) { FooPlay(model) }
    DisposableEffect(Unit) { onDispose { LibraryVoice.stop() } }
}
```
`showHearts = false` as in Swift. The shell stages itself, hides the status bar, pads the safe area
for play (the backdrop runs full bleed), pauses on leaving the app, and maps system Back to ✕ /
Keep playing / Back. Your play composable gets the safe-area box (like SwiftUI's GeometryReader):
start it with `BoxWithConstraints(Modifier.fillMaxSize()) { val w = maxWidth.value; val h = maxHeight.value … }`.

### SwiftUI → Compose

| SwiftUI | Compose (kit helpers in bold) |
|---|---|
| `ZStack(alignment: .topLeading)` + `.position(x:, y:)` | `Box(Modifier.fillMaxSize())` + **`Modifier.position(x, y)`** (centre at a point, in points) |
| a sprite that moves every frame | **`Modifier.layerPosition { Offset(x, y) }`** (graphics layer only — no relayout) |
| `.offset(x:, y:)` | `Modifier.offset(x.dp, y.dp)` (static) / `graphicsLayer { translationX = … * density }` (animated) |
| `.scaleEffect(s, anchor:)`, `.rotationEffect`, `.opacity` animated | `Modifier.graphicsLayer { scaleX = s; scaleY = s; transformOrigin = TransformOrigin(…); rotationZ = deg; alpha = a }` — read Animatables INSIDE the lambda |
| `VStack(spacing: 8)` / `HStack` | `Column(verticalArrangement = Arrangement.spacedBy(8.dp))` / `Row(horizontalArrangement = …)`; SwiftUI centres by default: add `horizontalAlignment = Alignment.CenterHorizontally` / `verticalAlignment = Alignment.CenterVertically` |
| `Spacer()` | `Spacer(Modifier.weight(1f))` inside Row/Column |
| `.padding(.horizontal, 16).background(luGlass(14))` | **`Modifier.luGlass(14.dp).padding(horizontal = 16.dp)`** — the order flips: the background modifier comes FIRST, then the padding it covers |
| `.frame(maxWidth: 440)` | `Modifier.widthIn(max = 440.dp).fillMaxWidth()` — a SwiftUI max-width frame FILLS up to 440 (widthIn alone shrinks to the content) |
| `.fixedSize()` | **`Modifier.fixedSize()`**, or just `LuText(…, maxLines = 1)` |
| `Text(s).font(luFont(19)).foregroundStyle(c).lineLimit(1).minimumScaleFactor(0.6)` | **`LuText(s, luFont(19f), c, maxLines = 1, minimumScaleFactor = 0.6f, align = TextAlign.Center)`** |
| `.monospacedDigit()`, `.tracking(2)`, text `.shadow(...)` | **`luFont(…).mono()`, `.tracking(2f)`, `.shadow(color, radius, x, y, density)`** |
| `luFont(15, .heavy)` / `.black` / `.bold` | `luFont(15f, Heavy)` / `luFont(15f)` (black is the default) / `luFont(15f, FontWeight.Bold)` |
| `luSerif(30, .black)` | `luSerif(30f, FontWeight.Black)` (default `.heavy`) |
| emoji `Text("🦁").font(.system(size: 40))` | `LuText("🦁", sysFont(40f))` (Noto emoji are set at 0.86×: they draw bigger than Apple's) |
| `Image(systemName: "heart.fill").font(.system(size: 14, weight: .bold))` | **`Symbol("heart.fill", 14f, color, weight = FontWeight.Bold)`** (drawn: see `core/Symbols.kt`; add a name there if missing — report it) |
| `Image("CoinSilver").resizable().frame(…)` | **`LudusImage("CoinSilver", Modifier.size(…))`** |
| `Button(action:) { … }.buttonStyle(.plain)` | **`Modifier.tap(label) { … }`** (no ripple) |
| `.disabled(x)` on a `.plain` Button | **`Modifier.plainDisabled(!x)`** before the label's background: iOS draws a disabled plain Button at 50 % (on top of any `.opacity`; measured). Custom ButtonStyles don't fade, so nothing for those |
| rich text outside `LuText` (`BasicText`) | add **`Modifier.iosLineBox(style)`**: `LuText` trims Compose's taller first/last line to iOS's line box by default (`LocalIosLineBox`) |
| `.buttonStyle(PressDip())` | **`Modifier.pressDip(label) { … }`** |
| `.accessibilityIdentifier("x")` | `Modifier.testTag("x")` (becomes the resource-id in `uiautomator dump`) |
| `.accessibilityLabel` | `Modifier.semantics { contentDescription = … }` |
| `Color.black.opacity(0.35).ignoresSafeArea()` | **`Modifier.bleedFill(Color.Black.opacity(0.35f))`**; a whole view: **`Modifier.fullBleed()`** |
| `.shadow(color:radius:x:y:)` on a shape | **`Modifier.dropShadow(shape, color, radius.dp, x.dp, y.dp)`** before the background |
| `.shadow` glow on a glyph | `Symbol(…, glow = color, glowRadius = r)` |
| `RoundedRectangle(cornerRadius:).fill(…).overlay(…stroke)` backgrounds | `Modifier.drawBehind { drawRoundRect(…); drawRoundRect(…, style = Stroke(w)) }` |
| `LinearGradient(colors:, startPoint: .top, endPoint: .bottom)` | `Brush.verticalGradient(listOf(…))` (give start/end y when it shouldn't span the whole box) |
| `RadialGradient(… startRadius: a, endRadius: b)` | `Brush.radialGradient(0f to c0, a/b to c0, 1f to c1, center, radius = b)` |
| `if cond { V().transition(.opacity) }` | `AnimatedVisibility(cond, enter = fadeIn(…), exit = fadeOut(…)) { V() }` |
| `.id(roundID).transition(.scale(0.9).combined(with: .opacity))` | `AnimatedContent(targetState = roundID, transitionSpec = { (fadeIn() + scaleIn(…, 0.9f)) togetherWith (fadeOut() + scaleOut(…)) })` |
| `.motionSafeTransition(t)` | `LudusMotion.enter(t)` / `LudusMotion.exit(t)` |
| `withAnimation(.spring(response: r, dampingFraction: f)) { x = 1 }` | `Animatable.animateTo(1f, swiftSpring(r, f))` / `animateFloatAsState(target, swiftSpring(r, f))` |
| `.easeOut(duration: d).delay(x)` | `easeOut(d, delay = x)` (seconds); also `easeIn`, `easeInOut`, `linear`, `timingCurve(a, b, c, d, dur)` |
| `.onAppear { withAnimation(…) { go = true } }` one-shot | `val go = remember { Animatable(0f) }; LaunchedEffect(Unit) { go.animateTo(1f, easeOut(0.7)) }` |
| `.onChange(of: model.x) { … }` | `LaunchedEffect(model.x) { … }` (runs on first composition too — guard with the initial value, see `feelHop`), or inside one `LaunchedEffect(Unit) { snapshotFlow { model.x }.drop(1).collect { … } }` |
| `.onDisappear` | `DisposableEffect(Unit) { onDispose { … } }` |
| `@State var x = 0` | `var x by remember { mutableIntStateOf(0) }` |
| `GeometryReader { g in … }` | `BoxWithConstraints { maxWidth.value … }` |
| `.allowsHitTesting(false)` | nothing to do: Compose views without click/pointer modifiers don't take touches |
| `@Environment(\.ludusHUDOnTop)` / `ludusColumnBleed` | `LocalLudusHUDOnTop.current` / `LocalLudusColumnBleed.current`; `HUDSpace(58f)`, `Modifier.ludusBleed()`, `Modifier.ludusMirrorBleed()` |
| `.feelAnchor { model.anchor = $0 }` / `.shellFrame { … }` | `Modifier.feelAnchor { model.anchor = it }` / `Modifier.shellFrame { rect -> }` (dp, shell space) |
| `.feelHop(trigger)` / `.feelShake(trigger)` / `FeelBump` | `Modifier.feelHop(trigger)` / `Modifier.feelShake(trigger)` / `Modifier.feelBump(dx, dy, grow) { t }` |
| `FeelRipple()`, `FeelDust()`, `ArcadeBurst`, `ConfettiPuff`, `LibraryBurst` at a point | `FeelRipple(Modifier.position(p))` … (they draw around their position; key them on the trigger: `key(trigger) { … }`) |
| `.answerMark(.right, size: 26, alignment: .leading, inset: 30)` | `Modifier.answerMark(AnswerVerdict.right, 26.dp, Alignment.CenterStart, 30.dp)` |
| `answerStroke(v, width:)` | `answerStroke(v, widthPx)` (a `Stroke`) |
| `SwatchPatternView` / `.fill(style, pattern:)` | `SwatchPatternView(pattern, …)` / `DrawScope.drawSwatchPattern(…)` (clip first) |
| `LibrarySpeakerButton(size: 46) { … }` | `LibrarySpeakerButton(size = 46f) { … }` |
| `Parchment()` background | `Modifier.parchment()` |
| `ArcadeShell.goalView` / `ArcadeHooks.goalView` | `ArcadeHooks.goalView` (a `@Composable (ArcadeResult) -> Unit`) |

### Drags and taps

SwiftUI `DragGesture(minimumDistance: 0)` (fires on touch-down, then moves, then ends):

```kotlin
Modifier.pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)   // .onChanged (first)
        … down.position / density  →  points
        while (true) {
            val e = awaitPointerEvent()
            val c = e.changes.firstOrNull { it.id == down.id } ?: break
            if (!c.pressed) break                                // .onEnded
            … c.position / density                               // .onChanged
        }
    }
}
```
`pointerInput(Unit)` keeps the SAME lambda for the composable's life: read `model.x` (state) inside,
never captured locals that change (Ballista reads `model.q`). For a plain drag with a threshold use
`detectDragGestures`; taps: `Modifier.tap { }` or `detectTapGestures`. The shell watches every touch
itself (bursts come from the last touch; the idle nudge) — you don't have to report taps.

## Drawing: Canvas

* **`PtCanvas(modifier) { size -> … }`** is a Canvas in POINTS: every number of a Swift `Canvas`
  ports unchanged (`ctx.fill(Path(ellipseIn: CGRect(x: 4, y: 4, width: 10, height: 10)), with: .color(c))`
  → `drawOval(c, Offset(4f, 4f), Size(10f, 10f))`; strokes too). `size` is in points. It is its own
  graphics layer, so a static scene is recorded ONCE and not redrawn when anything else moves.
* Plain `Canvas` is in pixels (`dp.toPx()` / `* density`).
* Text in a canvas: Swift `ctx.draw(ctx.resolve(Text(s).font(f)), at: p)` (centred) →
  `drawTextPt(measurer, s, style, p)` in a PtCanvas (`val measurer = rememberTextMeasurer()` outside);
  `measureTextPt` for its size. Measuring is not free: in an animating canvas measure once in
  `drawWithCache`.
* `ctx.clip(to: path)` → `clipPath(path) { … }`; `var c = ctx; c.opacity = 0.5` → pass `alpha = 0.5f`;
  `ctx.translateBy` / `rotate` / `scaleBy` → `translate { }`, `rotate(deg, pivot) { }`, `scale(sx, sy, pivot) { }`;
  `.linearGradient(g, startPoint:, endPoint:)` → `Brush.linearGradient(colors, start, end)`.
* `Path` API: `move(to:)` → `moveTo`, `addLine(to:)` → `lineTo`, `addQuadCurve(to: p, control: c)` →
  `quadraticTo(c.x, c.y, p.x, p.y)` (control FIRST), `addCurve(to:control1:control2:)` → `cubicTo(c1, c2, p)`,
  `addArc(center:radius:startAngle:endAngle:clockwise:)` → `arcTo(Rect, startDeg, sweepDeg, false)`
  (SwiftUI's `clockwise:` is inverted on screen — check the picture), `closeSubpath()` → `close()`.
* SwiftUI `Shape`s with `.frame(…).offset(…)` inside a ZStack: every child is CENTRED in the ZStack,
  whose size is its largest child — offsets never change that. Compute each piece's centre the same
  way (see Ballista's `BallistaEngine`, `Legionary`, `FieldDressing`).
* `.scaleEffect(…, anchor: .bottom)` AFTER `.position` scales about the PARENT's frame (the
  position-modified view is full-size) — Ballista's `PotRow` shows how to port that.

## Per-frame play: GameClock (frame budget, Compose terms)

* `GameClock(model.phase, moving: m) { now in … }` → read `val t = rememberGameTime(model.phase, moving = m)`
  and use `t.value` (seconds, `Main.now()` clock) INSIDE a `Canvas`/`PtCanvas` lambda or a
  `graphicsLayer {}` lambda: only that layer redraws; nothing recomposes. ≤ 30 Hz, stopped off
  `playing` and when `moving` is false; `rhythm = true` → 60 Hz.
  (`GameClock(phase) { now -> … }` exists for a small subtree that must recompose per tick.)
* Timeline-based motion = `start + elapsed` math from `Main.now()` — never per-frame state writes.
* **No static scenery in a ticking canvas.** Draw scenery in its own `PtCanvas` (recorded once), and
  keep the moving bits in a separate small one. A one-shot effect (`Animatable` read in its draw) must
  sit in its own layer (`Modifier.graphicsLayer()`), or its redraws re-record its siblings too.
* Ambience = `AmbientLayer(Modifier…, fps = 24.0, paused = model.phase != Phase.playing) { size -> listOf(AmbientSprite(art, center, tracks = listOf(AmbientTrack("transform.translation.y", 2.4) { t -> … }))) }`;
  `AmbientArt(Size(w, h)) { sz -> … }` draws in points (once, cached bitmap). Same key paths as Core
  Animation ("position.x/y", "transform.translation.x/y", "transform.scale(.x/.y)",
  "transform.rotation.z" radians, "opacity"), stepped on a grid shared by every layer, still under
  Reduce Motion, frozen while `paused`. `AmbientBob(amplitude = 6f, period = 1.2) { content }` as Swift.
* Never animate a blur/shadow forever: pulse the alpha/scale of a pre-drawn glow.
* A SwiftUI `.repeatForever` on an IDLE screen → AmbientLayer/AmbientBob; during play
  `rememberInfiniteTransition` read in `graphicsLayer {}` is fine (the shell's flame does this).
* Check: `adb shell dumpsys gfxinfo com.timpsonlyceum.ludus` — a paused game (`LUDUS_PAUSE=1`) must
  render 0 frames over 10 s. (The shared Mac is heavily loaded: frame TIMES on the emulator mean
  nothing; frame COUNTS do.)

## Sound and voice

| Swift | Kotlin |
|---|---|
| `Sfx.play(.pop)` | `Sfx.play(SfxKind.pop)` |
| `Sfx.play(.correct(combo: c), volume: 0.6)` | `Sfx.play(SfxKind.correct(c), 0.6f)` |
| `Sfx.timbre` / `Sfx.warm(t)` / `Sfx.muted` | same |
| `LibraryVoice.say(s, rate: 0.45) { … }` | `LibraryVoice.say(s, rate = 0.45f) { … }` (AVSpeech rate numbers; `/k/` sounds work) |
| `LibraryVoice.speaking` / `.stop()` | same |
| `ShellVoice.say/sayLines/sayAfterCurrent/expectLine/sayExpected/stop` | same |
| `ToneSynth.shared.start()/stop()/silence()/play([ToneEvent(…)])/playTimed(…, lead:)/note/chord/sequence` | same; `ToneEvent(at = , midi = , vel = , dur = , voice = ToneVoice.chime)`. Rendering runs on the synth's own thread and every event list is cached: `ToneSynth.shared.prepare(events)` renders a sound you'll need at once (a rhythm game's tap) ahead of time |
| `NotificationCenter … ToneSynth.disrupted` | `val off = ToneSynth.shared.onDisrupted { … }` (call `off()` on dispose) |
| `CACurrentMediaTime()` vs `playTimed`'s return | `Main.now()` (same clock as `playTimed`'s return and as touch handling) |

Speech is Android TextToSpeech (en-US, best installed voice). The emulator's TTS may be slow or absent;
completion callbacks still fire (fallback timer), and with `LUDUS_MUTE` everything runs on reading-time
pauses exactly as iOS.

## Debug hooks

Every `LUDUS_*` environment hook is an intent extra (debug builds only), read with
`LudusDebug.env("LUDUS_X")` / `has` / `int` / `double`; log with `LudusDebug.log(…)` (logcat tag `Ludus`).

```
adb -s emulator-NNNN shell am force-stop com.timpsonlyceum.ludus      # hooks are read at launch
adb -s emulator-NNNN shell am start -n com.timpsonlyceum.ludus/.MainActivity \
    --es LUDUS_GAME ballista --es LUDUS_BOT 0.9 --es LUDUS_VOICE_LOG 1 --es LUDUS_SFX_LOG 1
adb -s emulator-NNNN logcat -d -s Ludus:I
adb -s emulator-NNNN shell pm clear com.timpsonlyceum.ludus            # a fresh save (first-play intro)
```
Implemented in the kit: `LUDUS_GAME`, `LUDUS_WORLD`, `LUDUS_SCREEN` (album / records / duel / players),
`LUDUS_AUTOPLAY`, `LUDUS_BOT` (+`LUDUS_BOT_EVERY`), `LUDUS_START_LEVEL`, `LUDUS_INTRO=full|quick|count`,
`LUDUS_PAUSE`, `LUDUS_MUTE`, `LUDUS_PACE`, `LUDUS_VOICE_LOG` (`[ShellVoice] …` exactly as iOS, plus
`[LibraryVoice] …` for every spoken line), `LUDUS_SFX_LOG` (`[Sfx] pop (bell)`), `LUDUS_FX_HOLD`,
`LUDUS_REDUCE_MOTION`, `LUDUS_RELAXED`, `LUDUS_GRANT`, `LUDUS_AUREI`, `LUDUS_SELFCHECK` (Sfx, praise and
your game's `selfCheck()` — call it from a `LaunchedEffect` as Ballista does), `LUDUS_DEMO_PLAYERS`,
`LUDUS_DEMO_BANK`, `LUDUS_REASK_AFTER`. The Album/Home ports read their own (`LUDUS_ALBUM`, `LUDUS_RECALL`,
`LUDUS_ONBOARD`, `LUDUS_TOUR` …) in `installAlbum()` / `installHome()`.
For side-by-side captures (as on iOS, see ludus-ios/README.md): `LUDUS_BEST=n`, `LUDUS_PLAYS=n` (with
`LUDUS_GAME`: started n times, 2+ skips the spoken how-to), `LUDUS_STREAK=n` (the "Beat ×n" dare),
`LUDUS_COUNT_HOLD=n` (a game's or the duel's 3-2-1 stops on n), `LUDUS_STALL` / `LUDUS_GOAL`, and
`LUDUS_SEED=n`: every game's content picks (and every `tier` / `chance`) go through `core/LudusDice.kt`, a SplitMix64 sequence identical to iOS's `LudusDice` — call `diceShuffled()` / `dicePick()` / `LudusDice.int(…)` in the same order and count as the Swift code; bots, particles and timer-driven spawns stay on `Random`, and self-checks run inside `LudusDice.quietly { }`. `LUDUS_DICE_LOG=1` logs every draw, numbered, as iOS does. Bot runs log
each HUD notice as `[Notice] …` on both.

iOS takes the same names: `SIMCTL_CHILD_LUDUS_GAME=ballista … xcrun simctl launch --console-pty <udid> com.timpsonlyceum.Ludus`.

Tapping by id: every `testTag` is a resource-id (`intro.play`, `start.3`, `pause.resume`, `pause.leave`,
`laurel.continue`, `over.again`, `over.skip`, `over.back`, `close`, `help`, `speaker`, `countdown`,
`world.Temple`, `game.ballista` …): `uiautomator dump`, find `resource-id="intro.play"`, tap its bounds' centre.

## Saves

`LudusStore.defaults` is the current player's save (`LudusDefaults`, SharedPreferences): `integer(key)`,
`bool`, `double`, `string`, `has`, `set(key, value)`, `remove`. The keys are the iOS keys. Device-wide:
`LudusDefaults.standard`. Codable blobs: kotlinx.serialization JSON in a string.

## Gotchas (hit while porting Ballista)

* `/*` inside a KDoc opens a nested comment (breaks the build far away).
* A data class's own `toString` overrides one inherited from its sealed parent — logged names must be
  overridden in the data class (`SfxKind.Correct`).
* A canvas/text whose content changes while its SIZE doesn't is not redrawn unless the draw reads
  state: `LuText` handles it; your own measure-in-layout code must write the result to a state the draw
  reads.
* `LaunchedEffect(x)` runs once on entry — Swift's `.onChange` doesn't. Guard with the first value.
* `pointerInput(Unit)` captures its first composition's values forever: read state, not params.
* Compose `AnimatedVisibility` keeps showing content while it fades out: remember the last non-null
  value for content that depends on nullable state (see the shell's game-over card).
* `Modifier` order: background/draw modifiers before the padding they should cover; `graphicsLayer`
  scale/rotation applies to what comes after it in the chain.
* SwiftUI shadows/blur on content have no cheap Compose equivalent: shapes → `dropShadow`, glyphs →
  `Symbol(glow =)`, text → `TextStyle.shadow`. Material blur (`.ultraThinMaterial`) is a translucent
  tint (`luGlass`) — the scene shows through a little more than on iOS.
* Emoji: Noto Color Emoji differs from Apple's art; size is matched (`sysFont`), the pictures are not.
* Every `Random`: Kotlin `Random.nextInt(a, b)` excludes `b`; Swift `Int.random(in: a...b)` includes it.
* Never read `LudusStore.defaults` in a static initializer: the save is chosen in `MainActivity`.
* A `graphicsLayer` with alpha < 1 draws offscreen and CLIPS what hangs outside the view (SwiftUI's
  `.opacity` never clips): use `Modifier.fadeLayer(room) { alpha = … }` (core/Placement) for a faded
  view with a badge, shadow or base sticking out.
* A draw lambda must read every animated value BEFORE any early `return`, or it never subscribes to
  it (an `answerMark` that appeared mid-play never drew).
* A model that overrides Swift's `resume()` overrides `ArcadeModel.resume()` (it's open).
* Paused games draw 0 frames: a `rememberInfiniteTransition` must only exist while
  `phase == playing` (create it conditionally; read its value in the draw/layer lambda).
