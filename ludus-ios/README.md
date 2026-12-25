# Ludus (iOS)

The kids' arcade — the middle rung of the platform, between **Sound It Out** (ages 5–7,
learning to read) and the **Timpson Lyceum** (13+, real courses). Eight subject worlds on a
painted Roman province, **5 games each (40 in all)**, pitched so a 7-year-old can start every
one and a sharp 12-year-old still finds the top hard. Standalone app — nothing here touches `edu-ios`.

## Run it

```bash
cd ludus-ios
xcodegen generate       # writes Ludus.xcodeproj (gitignored)
open Ludus.xcodeproj
```
Pick an iPhone or simulator and ⌘R. Deployment target iOS 16. First launch of a game that
speaks (Library, Market…) can take a few seconds in the simulator while speech warms up.

## The shape of the app

- **Home** (`HomeView.swift`, `Map*.swift`) — the painted province. Tap a landmark: the
  traveler walks the road, a scroll unfurls, PLAY zooms into that world's landing page
  (`WorldView.swift`). The seals' gilt ring segments = games won in that world. Sideways
  iPads use "Atlas and Ledger": the map is a left column and a lacquer side panel holds the
  plaque, the arrival card (it slides in from the edge) and the rank + coins.
- **The coin corner of the home bar → the Album** (`Album/`): where silver is spent (a fan of
  cards + the silver count; a gold dot when a card is ready to gild or buy).
- **Rank, and the laurel corner, on the home bar → the Tabularium** (`TabulariumView.swift`):
  rank ladder, every game's laurels, the sound switch. The bar shows the laurel COUNT, never the
  gold balance (gold shows only where it's spent: the Wonders page and Prizes).
- **First launch** (`Onboarding.swift`): a spoken "What's your name?" seal-maker — a pre-reader
  just picks an animal, which stands in as the name ("Fox"); a grown-up can skip the naming — then a
  pointing hand at the Temple, which moves onto PLAY when the traveler arrives. The current
  player's seal sits beside the plaque (tap: "Who's playing?"). **"Who's playing?"** comes back
  after 10+ min away when 2+ children share the device (`Profiles.swift`); a newly added player
  becomes the current one.
- **Worlds catalog** (`Worlds.swift`) — every game's title, premise, how-to and routing.

## The economy (`Economy.swift`)

- **Denarii** (silver) — spending money, paid **by the level** (`LudusEconomy.pay`, called from
  GameKit's `hit()`). Every level holds a purse — 12 when the child plays at or above their *own* best
  Gradus in that game (the frontier), else 6 — shared out over that level's right answers with the
  fractions carried, so the HUD flies whole coins as they accrue; a level climbed pays +10 when it's a
  new best, else +5. Every game's level is tuned to take a child **about 75 s** (`perLevel` ≈ 75 s ÷
  the child's seconds per answer — e.g. Times Table Ninja 15→30 quick slices, Libra and Caesar's Wheel
  4→2 long puzzles, Arena Seating 6→10 seats), so every game earns about the same: ~17–21 silver a
  minute at the frontier, ~9 replaying, **~250–400 on a day of play** (`LudusEconomy.silverPerDay` =
  325 is what the album and prize suggestions assume). Relative to the child, so the youngest earn as
  much as the oldest, and farming easy levels pays half. (Score is each game's own business.)
- **Aurei** (gold) — earned only by **laurels**: bronze 1, silver +2, gold +3 per game (up to
  6 a game, 240 in all). Computed from progress — never bought, never stored separately.
- **Rank** = aurei *earned* (not the balance), so spending never demotes, and it runs the
  whole way to the 240 the laurels can earn: Tiro → Legionary (5) → Centurion (20) →
  Tribune (45) → Legate (80) → Consul (130) → Caesar (200).
- **The Album** (`Album/`, content in `Resources/Album/cards.json`) — a collectible card album:
  - **Pages**: eight world pages of 24 picture-fact cards (12 common at 40 silver, 8 uncommon at
    70, 4 rare at 120 — 1,520 a page ≈ 4–5 days of play, the whole album ~6 weeks) and a **Wonders** page of 12 legendary cards
    bought with gold (5 each). New pages ship as data: add a page and its cards to `cards.json`.
  - **The market stall**: three face-up cards, restocked after every game (`LudusStore.award`
    counts runs); no packs, no odds, no duplicates. A tap only says the name and price (spoken);
    **press and hold** buys. Can't afford it? No buzzer — "Save for this" makes it the goal.
  - **Pages are named as the map names the world** (The Temple, The Lighthouse…), with its seal;
    a page's tile shows its progress as a strip of 24 tiny cards (gold, silver, empty).
  - **The reveal, then gilding**: a card that has just arrived (bought, or a laurel's gift) is first
    SHOWN — a fanfare, the card face up, its name, rarity and fact read aloud — then "Make it gold!"
    turns it over to its question. A bought card is grey (a shadow) until the child answers it —
    spoken, with picture choices: 2 while the child is new, 3 from 4 laurels, 4 from 20
    (`Album.choiceCount`). EVERY choice has a picture (emoji, coin, wing drawing, or one drawn in
    `CardArt.swift`: `g:` world map, `b:` balance, `k:` clock, `y:` time line, `p:` pan-pipes);
    the self-check holds every non-legendary card to at least two (`abstract` exempts a rare/legendary
    name question). Right = the card turns over gold. A miss shows and reads the answer, costs
    nothing, and the card can be tried again after the next game.
  - **Rarity you can see**: an enamel rim and gems — common pearl, uncommon sapphire, rare ruby,
    legendary violet with a laurel; every gilded card has a foil glint, rare and legendary are
    holographic. Empty slots show the card's silhouette. Names are never smaller than 12 pt.
  - **Tarnish**: gilded cards dull after 7 days, then 14, 28, up to 60 (spaced review). One right
    answer polishes; "Polish 5 cards" pays 2 silver each. A dull card still counts.
  - **Covers**: each world page's cover is its drawn room (`Villa/Wing*.swift`, the old villa
    wings), furnishing itself as the page gilds; a finished page gets gold leaf. The Colosseum's
    room is now *The Game Court* (Logic). The Wonders cover is a skyline of the twelve.
  - **Laurel gifts**: winning a game gives its *signature card* (one per game, `sig` in the JSON;
    if it was already bought, the cheapest missing card on the same page). It is granted when the
    game-over card appears — "A new card for your album!" with its face — and the album opens on
    its reveal (tap the card, or next time the album opens). The goal on the game-over card is a
    button that opens the album (`EconomyGoalView`, presented over the game; no shell change).
  - **Prizes** (`Album/Prizes.swift`) — real rewards a grown-up writes and prices in silver
    (everyday) or gold (big). One list for the whole family; each claim carries the player who
    made it. Hold to claim; the claim waits on the board until a grown-up marks it given — or
    refunds it. Grown-up mode is behind a 4-digit PIN: setting the first one takes a 3-second hold
    and an "I'm a grown-up" step. A forgotten PIN is reset from the iPad's **Settings → Ludus →
    Reset prizes PIN** (`Resources/Settings.bundle`, honoured at launch and on every return).
  - **Saving goal** — one at a time (a card or a prize), shown as a picture and a fill bar in the
    Album and after every game (`EconomyGoalView`).
- **Migration** (`Album.migrate`, economy version 2): once per player, the villa's things and the
  coins are reset (laurels, levels and bests untouched); the child gets at least 400 silver and every
  laurel-holding game's signature card already gilded; per-player prize lists merge into the
  family list; a spoken "Your villa became an album" card shows once on the map.

## GameKit — how every game is built (`GameKit.swift`)

A game = an `ArcadeModel` subclass + its play view inside `ArcadeShell`, which owns the HUD,
the intro, the 3-2-1, the laurel moment, the pause card and game-over (views in `ShellViews.swift`).
The shell is built for a 7-year-old who can barely read:

- **It speaks** (`ShellVoice`, on `LibraryVoice`): the how-to (each picture step lights as it's
  read), the laurel moment, the game-over summary, "Now hearts count!". Silent under the sound
  switch / `LUDUS_MUTE`. A line that should follow the current one (the album goal after the
  game-over summary) goes through `ShellVoice.sayAfterCurrent(_:)`: dropped if the card goes or any
  other shell line starts, so it never lands on the world page or the next run's how-to.
- **A laurel is said once:** won mid-run it gets its own moment; the game-over card then leads with
  the coins and the album goal instead of announcing it again.
- **Idle nudge:** a first-timer at level I who doesn't touch for ~6 s hears the next how-to step
  and sees a hand pulse over the play area (max 3 a run; never acts or scores). A game with long
  watch/listen stretches at level I can veto it with `idleNudgeOK`.
- **Intro:** the full spoken how-to for a game's first two plays (`LudusPlays`), then straight
  into a 3-2-1 — or, once a laurel opened a later start, a quick "where do you start?" card.
  "?" in the HUD pauses and reads the how-to again.
- **One picture of progress, the laurel path** (`LaurelPath`): steps 1…8 with bronze / silver /
  gold wreaths on the game's goal levels, Arabic numbers. Same picture in the intro, HUD, pause,
  game-over and the world page's tablets. "Win" = the bronze laurel, everywhere.
- **HUD:** ✕ (44 pt) · ? · laurel path · hearts over the run's coin purse (coins fly into it on
  every payout; from a ×3 streak a 🔥 flame sits beside the coins, inside the purse). Level 1 shows
  PRACTICE instead of hearts (misses are free there). **Nothing the shell announces hangs over the
  play area:** "Level 4!", "Now hearts count!" and streak cheers ("On fire! ×5") queue and show one
  at a time over the laurel path (`HUDNotice`, ShellFeel.swift).
- **Laurel moment:** a laurel won mid-run sets `phase = .celebrating` — play freezes behind the
  same `phase == .playing` guards as a pause; the wreath drops, the voice says it, "Keep going"
  re-deals through `onBegin()`. Plain level-ups never cover play: the HUD marker bounces.
- **Game over** is a celebration: the path climbs from the run's start to how far it got, the
  coins count up, then ↻ Again · ⏭ Start at <laurel level> · 🏛 Back (64-pt pictures).
  `ArcadeShell.goalView` (= `ArcadeHooks.goalView`) is a slot for the economy's goal widget; the app
  sets it at launch to `EconomyGoalView` (saving goal or next stall card, picture + fill bar).
- **Payout:** `ArcadeModel.payout(_:)` is THE one place the denarii rates live; it asks
  `LudusEconomy.pay` (a 12 / 6 purse per level shared over its answers, +10 / +5 per level climbed).

- **Continuous difficulty.** Tune everything off `model.d` — a smooth number that climbs a
  little with every right answer (2.5 = halfway through Gradus II) and eases back after a
  miss. Helpers: `ramp(a, b, to:)`, `rampInt`, `chance(p, from:, to:)`, and
  `tier([1, 2.5, 4, …])` which picks a content *kind* — new kinds fade in over ~1.5 levels
  and old ones stay as review. **No per-level tables, no rule switches at a Gradus.**
- **Gradus / laurels** are milestones: a level per `perLevel` right answers (default 6; each game
  sets it so a level takes a child ~75 s, shorter at Level I — `d` moves 1/perLevel per answer, so
  content still ramps by the level); a missing heart comes back every 5 right answers or on a
  level-up, whichever is first; bronze/silver/gold at
  III/V/VIII by default. Level I is practice (misses cost no heart). Reached laurel levels
  become start options.
- **Own scene.** `ArcadeShell(…, backdrop: { MyScene() }) { play }` — the backdrop sits behind
  play, the intro and the game-over card. HUD and cards are smoked glass (`luGlass`) so they
  sit on any scene.
- **Sound.** `Sfx.play(.pop/.coin/.whoosh/.chomp/…)` — asset-free synthesized effects;
  right/wrong/level-up/laurel play automatically. Music games use `ToneSynth`; speech uses
  `LibraryVoice`.
- **Every miss shows the right answer.** Every game implements `botAct(correct:)` as an honest
  bot: one right/wrong decision per round (`botRoll`), a slip only when there's a real choice, a
  random wrong option, nothing the child can't see, and nothing before the prompt has been said or
  the clock armed (override `botReady`; the shell skips `botAct` until it's true).
- **Frame budget** (`GameClock.swift`; check with `tools/perfcheck.sh`). A bot-played game should
  stay under ~20% app CPU and an idle screen (home, a world page, the album, a paused game) under 2%:
  - No static scenery in a `TimelineView` or per-frame `Canvas` — draw it once, outside the clock.
  - Ambience (drifting clouds, a flickering beacon, embers, smoke, foil glints) is Core Animation:
    `AmbientLayer { size in [AmbientSprite] }` pre-draws each sprite once (`AmbientArt`) and the
    render server moves it (`AmbientTrack`s, stepped on one shared 15/20/24 fps grid; still under
    Reduce Motion; `paused:` freezes it — pass `phase != .playing`). The app does no per-frame work,
    but each animated layer costs the render server ~0.3–0.6% CPU, so keep it to a few dozen
    sprites; a field of many tiny twinklers (Pharos Beam's stars) is cheaper as one small Canvas
    in a `GameClock(paused:, fps: 24)`.
  - The Album's rooms (and the prize hall) are drawn once; their flames, sways, smoke and glints are
    Core Animation through `view.wingMotion { size in [AmbientTrack] }` (one part, turned/scaled about
    an anchor) and `WingSprites` (copies of a small picture on paths) in `VillaEstate.swift`. Both
    rest outside a room (card pictures), on grid covers and under Reduce Motion.
  - Per-frame play goes through `GameClock(model.phase, moving:) { now in … }`: ≤30 Hz, paused off
    `.playing` and whenever nothing is moving. 60 Hz only for rhythm timing (`rhythm: true`).
  - Never animate a shadow's or blur's radius/colour forever — pulse the opacity/scale of a
    pre-drawn glow (a gradient) instead. A SwiftUI `repeatForever` animation also costs the app
    every frame (it re-walks the screen's display list): an idle screen's pulse belongs in an
    `AmbientLayer`.
  - No per-frame `@Published` on `ArcadeModel` subclasses, and no `@State` written on a timer:
    every change re-renders the whole game.
- **Access** (`LudusAccess.swift`) — one place for it all:
  - `LudusMotion.reduced` (iOS Reduce Motion, or DEBUG `LUDUS_REDUCE_MOTION=1`): every shake stands
    still (the shell's coral glow is the cue), bursts and confetti fade in place, the map's zoom
    into a world is a crossfade. Gate any new juice on it.
  - Right/wrong is never colour alone: `.answerMark(_:)` pins a ✓/✗ badge on whatever turns
    mint/coral, `answerStroke` dashes a wrong outline.
  - Colour puzzles use `CVDSafe` (lightness-stepped, ≥ ΔE 38 apart under deutan/protan) and the
    house `SwatchPattern`s (red stripes, blue dots, green chevrons, yellow plain); colour clues
    name the colour in words.
  - "Relaxed timing" (Tabularium, per player; DEBUG `LUDUS_RELAXED=1`): `model.timeScale` is 1.5,
    and every timed game multiplies its clocks / spawn gaps / walks by it (`model.paced(_:)`).
  - Text floor: in-play text ≥ 13 pt (decorative labels ≥ 11), `minimumScaleFactor` ≥ ~0.7.
  - VoiceOver: answer tiles carry labels and the button trait; Canvas-drawn choices are
    `accessibilityElement`s. Agrippa's Map also takes tap-a-piece-then-tap-its-place; Comedy &
    Tragedy shows "See the music" (a keyboard of the notes) when the sound is off.
- **iPad = the phone layout, scaled.** `LudusStage` (GameKit.swift) lays every screen out at
  phone height (900 pt), as wide as the screen's shape allows, and scales it to fill a tablet
  (≈1.3× on iPad, 1.5× on a 13" Pro). Games are staged by `ArcadeShell`; the map, world pages,
  Album and Tabularium are wrapped at their presentation. Screen-relative geometry uses the
  `LudusStage.space` coordinate space or `LudusStage.screen`, never `.global` / `UIScreen`.
  Games held sideways use a shorter 680-pt stage (≈1.2× on an 11" iPad): most play in a 600-pt
  column with the HUD in the side rails (scenery runs on past the column via `ludusBleed` /
  `ludusMirrorBleed`; a game can also put its answers in a rail, see Clock Tower, Pharos Beam);
  `ArcadeLayout.wideGames` play full width with the HUD kept to the corners.
- **Pausing is free.** ✕ mid-run or leaving the app sets `phase = .paused`; resume re-deals via
  `onBegin()`. Keep every timer and callback behind `phase == .playing` (`.celebrating` relies
  on the same guards). Leaving from the pause card closes the game at once with a "+N kept" toast.
- **Feel is free too** (`ShellFeel.swift`). The shell reacts to `hit()`/`miss()`/level-ups with no
  game code: a burst of the world's sparks on every right answer (from `model.burst(at:)` if the
  game reports a point in `ArcadeShellSpace` coordinates, else the last touch, else mid-screen;
  games with their own burst kit are in `ArcadeFeel.selfBursting` or override `shellBurst`), a
  streak flame on the purse from ×3 (×5, ×10 … add a sting, a big burst, a cheer and a small bonus
  coin — at most 2 a level, so quick-answer games don't out-earn slow ones), a coral edge glow + small shake on a miss (no shake under Reduce Motion), a "Level 4!"
  ribbon on plain level-ups (play goes on), "best streak" on the game-over card and "Beat ×N" on
  the next 3-2-1. The right-answer ding plays on the world's instrument (`Sfx.timbre`), and
  `Sfx` has scene sounds (`.bell .splash .cheer .groan .gallop .creak .squeak .coo .bray .crow
  .hum .horn .ooh .clang .flap .sizzle`). `GameFeelKit.swift` has one-shot effects for games
  (`FeelRipple`, `FeelDust`, `FeelBump`) and `.shellFrame { … }` to turn a local point into the
  `model.burst(at:)` point.
  `model.praise(roundID)` returns (and floats) a rotating praise line.

### Debug hooks (DEBUG builds, via env / `SIMCTL_CHILD_…`)

`LUDUS_GAME=<id>` open a game · `LUDUS_AUTOPLAY=1` skip the intro · `LUDUS_BOT=0.9`
(+`LUDUS_BOT_EVERY`) autoplay · `LUDUS_START_LEVEL=n` · `LUDUS_WORLD=<subject>` ·
`LUDUS_SCREEN=album|records` · `LUDUS_GRANT=n` denarii · `LUDUS_AUREI=n` spare gold ·
`LUDUS_ALBUM=empty|starter|half|full|tarnish` album state · `LUDUS_ALBUM_PAGE=<page id>|prizes` ·
`LUDUS_RECALL=<card id>` (+`LUDUS_RECALL_POLISH=1`, `LUDUS_RECALL_GIFT=1`, `LUDUS_RECALL_ASK=1` past
the reveal, `LUDUS_RECALL_ANSWER=right|wrong`, `LUDUS_CHOICES=n`) open a card's reveal/question · `LUDUS_ZOOM=<card id>` (with `LUDUS_ALBUM_PAGE`: that card zoomed over the page) ·
`LUDUS_GIFT=<game id>` (with `LUDUS_ALBUM`) leaves that game's laurel gift due · `LUDUS_MIGRATE_DEMO=1`
(an old villa save, migrated at launch: shows the welcome card) · `LUDUS_PRIZES_DEMO=1` · `LUDUS_GROWNUP=confirm|pin|manage` (grown-up mode at that step) · `LUDUS_PIN=1234` (the grown-up PIN already set) · `LUDUS_PIN_RESET=1` ("Reset prizes PIN" just turned on: this launch clears the PIN and shows the reset notice) · `LUDUS_TARNISH_ONLY=id,id` (with `LUDUS_ALBUM`: only these cards stay dull, a small polishing round) ·
`LUDUS_MUTE=1` · `LUDUS_PACE=1` (every begin / right answer / level-up / game over on the console
with a timestamp and the purse — seconds per level, coins per minute) · `LUDUS_SELFCHECK=1` (per-game content checks + the Album's cards, stall, tarnish,
pay and migration: "ALBUM SELFCHECK … PASS") · `LUDUS_TOUR` (map tour) ·
`LUDUS_INTRO=full|quick|count` · `LUDUS_AS_KIND=0…4` (Arena Seating: always latin, 4 × 4 boxes, 6 × 6 boxes, sightlines or cages) · `LUDUS_TG_ERA=rome|feast|egypt|castle|west|diner|cave` (Time Guard: every scene in that era) · `LUDUS_CW_KIND=0…6` (Caesar's Wheel: always that puzzle kind — told key, find the key, Read it!, encode, no read-out, phrase, crack) · `LUDUS_PORCUS_KIND=0…7` (Porcus: always that round — 4 fewest coins, 5 dollar bills, 6 saving goal, 7 interest) · `LUDUS_MD_KIND=cheaper|decimal|deal|percent|b2g1` (Market Day: every decision stall that kind) · `LUDUS_BK_JUG=1` (Ursa's Cups: every step of a recipe with a liquid is a jug step) · `LUDUS_NO_BLINK=1` (Ursa never blinks: captures show the same face) · `LUDUS_PAUSE=s` (open the ? card, s seconds — 1 for any non-number — into the run) ·
`LUDUS_DIG_TRAP=pit|fossil` (The Dig: that trap in every section; the pit find logs `[Dig] pit: <name>`) · `LUDUS_ONBOARD=1|temple` /
`LUDUS_NO_ONBOARD=1` (first-launch tour; UI tests turn it off) · `LUDUS_FOCUS_NAME=1` (first launch: the name field takes the caret and the keyboard comes up, no tap) · `LUDUS_REASK_AFTER=s` (seconds away
before "Who's playing?" is asked again; default 600; skipped at launch when LUDUS_GAME / SCREEN /
WORLD is set) · `LUDUS_VOICE_LOG=1` (every shell line on the console — checks speech order muted) ·
`LUDUS_SFX_LOG=1` (every sound effect on the console, even muted) · `LUDUS_FX_HOLD=n` (shell
effects last n× longer, for screenshots) · `LUDUS_STALL=id,id,id` (the album stall) and
`LUDUS_GOAL=<card id | prize:id>` (the saving goal), so the game-over row matches between devices ·
`LUDUS_BEST=n` (with `LUDUS_GAME`: that game's best level is n, its laurels up to n already won) ·
`LUDUS_PLAYS=n` (with `LUDUS_GAME`: started n times — 2+ skips the spoken how-to) ·
`LUDUS_STREAK=n` (the last run's best streak reads as n: the "Beat ×n" dare on every 3-2-1) ·
`LUDUS_COUNT_HOLD=n` (a game's or the duel's 3-2-1 stops on n) ·
`LUDUS_SEED=n` (every game's content picks — rounds, words, prices, tunes, puzzles, answer order — and every `tier` / `chance` follow a fixed SplitMix64 sequence, `LudusDice` in `LudusDice.swift`, the same on Android, so both platforms deal the same round; not seeded: the bots' moves, particles, and the timer-driven spawns of Times Table Ninja's fruit and Flag Frenzy's balloons; self-checks run inside `LudusDice.quietly` so they never use the sequence up) · `LUDUS_DICE_LOG=1` (with the seed: every draw numbered on the console, to find where the two platforms part). `LUDUS_GLYPHPROBE=1` (both: the text symbols — arrows, ✗ ✓, ♭ ♯ ♪ ♫ — big, to compare the two platforms' glyphs; Android sets them in its bundled `ludus_symbols.ttf`). `LUDUS_FREEZE=<text>` (+`LUDUS_FREEZE_N=n`,
`LUDUS_FREEZE_AFTER=s`; both: s seconds after the n-th debug console line containing <text> — a PACE
line, `[Sfx] win`, `[LibraryVoice] …`, `[Notice] …` — the app stops itself with SIGSTOP so the screen
holds that exact moment for a side-by-side screenshot; `LudusFreeze.swift`, Android `LudusDebug.log`;
on Android the line must be logged, so set `LUDUS_PACE` / `LUDUS_SFX_LOG` / `LUDUS_VOICE_LOG` too).
Bot runs (`LUDUS_BOT`) log each HUD notice as
`[Notice] …`. With `LUDUS_PACE` both platforms also log moments on a game's own clock, to freeze on:
`[Nudge] hand n` (the idle hint hand appears), `[FF] spawn n` (Flag Festival balloons), `[Ninja] spawn n`,
`[Snake] step n`, `[Forge] done|fail 47°C` (the thermometer as the pot stops), `[Zoo] wrong` (the
Menagerie's ✗ is up). Flag Festival's, Times Table Ninja's and Synonym Snake's bots act on that game
clock (not the shell's wall-clock timer), and Vulcan's Forge steps its heat in fixed 1/60 s steps, so a
loaded machine can't put the two platforms at different moments.
The voice log also prints every spoken line as `[LibraryVoice] …` (game prompts and how-tos too).
Android has the same hooks as intent extras, plus `LUDUS_FONTPROBE` / `LUDUS_TEXTLOG` (its iOS
line-break model, `core/IosLines.kt`). `UITests/ScriptTests` drives taps and rotation for captures
(`TEST_RUNNER_SCRIPT="launch K=V,…; wait 3; tap <label>; orient landscape; shot name"`).

## The games

### The Temple — Math

| Game | Premise | id |
|---|---|---|
| Ballista | Aim the legion's ballista at the number on the long number line. | `ballista` |
| Omnibus Driver | Passengers hop on and off — how many are riding? | `omnibus` |
| Times Table Ninja | Slice the fruit from the right times table, dodge the bombs. | `timesTableNinja` |
| Leo's Fountain | Fill each jug to just the right level — ½, ¾, 0.7, 40%. | `fountain` |
| Libra | Do the same to both pans until the mystery sack stands alone — then name its weight. | `libra` |

### The Lighthouse — Geography

| Game | Premise | id |
|---|---|---|
| Pigeon Post | Pippa the pigeon flies your letters anywhere on the real world map. | `pigeonPost` |
| Agrippa's Map | Finish Agrippa's great map — fit each land in, then name them on a map with no holes. | `agrippaMap` |
| Pharos Beam | Light the way for ships in the dark — guide them past the rocks into Alexandria. | `pharosBeam` |
| The Escaped Menagerie | Drop each escaped animal on the world map where it really lives — continents, habitats, countries. | `zooFerry` |
| Flag Festival | Pop the balloon with the flag the herald calls — then names, continents and capitals. | `flagFrenzy` |

### The Library — Language Arts

| Game | Premise | id |
|---|---|---|
| Polyphemus Is Hungry | Feed the Cyclops only foods with his sound. | `polyphemus` |
| Scriptorium | Hear each sound of the word, then catch the letters that spell it. | `scrollCatcher` |
| Minerva's Owl | Aim the owl at the moth with the right kind of word. | `minervaOwl` |
| Rana's Editor | Rana the frog hops home on your sentence — build it right: capitals, commas, the right word. | `wordBridge` |
| Synonym Snake | Eat the words that fit the sign — dodge the rest. | `synonymSnake` |

### The Colosseum — Logic & Puzzles

| Game | Premise | id |
|---|---|---|
| Leo's Clues | Leo hides under a helmet — read the clue tablets (NOT / AND / OR, two hiders, one liar) and lift his. | `whereLeo` |
| Mosaic Mender | The Emperor's mosaic is missing a tile — Mus pinched it! Find the one that fits (rows, 3 × 3 grids, Roman numerals, mirrors). | `mosaicMender` |
| Chariot Code | Plan the chariot's route with arrows, then press GO — one free fix after a crash; repeats, then a P procedure at the top. | `chariotCode` |
| Porta Custos | Only gladiators who follow the rule may enter — AND, OR, NOT, EITHER…OR, secret rules. | `portaCustos` |
| Arena Seating | Seat every fan — no fan twice in a row or a column (sudoku family: boxes, sightlines, cages). | `torches` |

### Mount Vesuvius — Science

| Game | Premise | id |
|---|---|---|
| Vulcan's Forge | Melt, boil and freeze things in the fire inside Vesuvius. | `forge` |
| Eureka! Archimedes' Bath | Sink or float? Predict, drop it in the bath and watch — up to density, other liquids and the king's crown. | `dressMarcus` (id kept from the game it replaced) |
| Archimedes' Seesaw | Put the weight on the right peg to balance the beam. | `seesaw` |
| Zookeeper's Breakfast | Give every animal the food it really eats. | `zookeeper` |
| Critter Sort | Fling each animal into its house — mammal, bird, fish and more. | `critterSort` |

### The Forum — History

| Game | Premise | id |
|---|---|---|
| Milestone Mason | Carve Roman numerals on the milestones of the Via Appia. | `milestone` |
| The Dig | Build the dig layer by layer — older finds go deeper. | `dig` |
| Time Guard | Something in the old scene is from the wrong time. Zap it home! | `timeGuard` |
| Circus Maximus | A 7-lap chariot race against the Reds, Whites, Blues and Greens — answer Latin-roots questions at each turn to overtake. | `chariot` |
| Caesar's Wheel | Turn Caesar's secret wheel to read the message. | `caesarWheel` |

### The Market — Money & Life Skills

| Game | Premise | id |
|---|---|---|
| Porcus the Piggy Bank | Feed Porcus real coins — exactly the price of the prize. | `porcus` |
| The Fig Stall | Run the fruit stall — count up and give the right change. | `figStall` |
| The Clock Tower | Set the town clock to the time people need. | `clockTower` |
| Ursa's Measuring Cups | Scoop just the right amount with the baker bear's nested cups — then bake! | `bakery` |
| Market Day | A donkey-cart shopping trip: cheaper stalls, better deals, a treat or the bread, then check the change. | `donkeyDeal` |

### The Theatre — Music

| Game | Premise | id |
|---|---|---|
| Echo's Cave | Echo sings on the crystals — sing her tune back. | `echoCave` |
| Galley Drum | Drum the beat so the rowers keep time. | `galleyDrum` |
| Maestro Mouse | Conduct the animal band live — tap the speed, raise the baton for loud, follow the score. | `maestroMouse` |
| Piano Mouse | Find the key where the mouse hid her cheese. | `pianoMouse` |
| Comedy & Tragedy | Is the music happy or sad? Pick the mask that fits. | `comedyTragedy` |
## Art & tools

- `tools/icon_build.swift` — renders the app icon (wax seal + Cinzel L + laurel over the
  painted province): `swift tools/icon_build.swift tools/art/province_original.png Resources/Fonts/Cinzel-Black.ttf Resources/Assets.xcassets/AppIcon.appiconset/AppIcon.png 0.62`
- `tools/chrome/`, `tools/ambient_build.py`, `tools/map_trace.py` — the home map's baked
  chrome, living-painting ambience and road tracing. `chrome_build.py --only BottomBarWide,SidePanel`
  rebakes just the named pieces (the iPad-wide bar, the landscape side panel) and leaves the
  rest byte-identical.
- `tools/upscale_map.py` — run after `ambient_build.py`: AI-upscales the map plate (Upscayl
  UltraSharp, `brew install --cask upscayl`) to 1640px wide so it stays crisp on iPad.
- `tools/perfcheck.sh <udid> [seconds] [game …]` — app + render-server CPU per screen on a booted
  simulator (install a Release build with `SWIFT_ACTIVE_COMPILATION_CONDITIONS=DEBUG` first; the
  script's header has the command). Bot-played games over 20% and idle screens over 2% are flagged;
  `IDLE_ONLY=1` runs just the idle screens.
- `UITests/` — screenshot probes, e.g. `OrientationTests` rotates the app (there's no Simulator
  window to rotate by hand). Pass `TEST_RUNNER_SCREENSHOT_DIR` and any `TEST_RUNNER_LUDUS_*` env.
- Everything inside the games is drawn in code (SwiftUI shapes, Canvas, SF Symbols, emoji).
