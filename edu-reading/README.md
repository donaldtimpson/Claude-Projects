# Sound It Out

A native iOS app that takes a child from spoken vocabulary to reading a sentence.
Separate from Timpson Lyceum in every way: different audience, different branding,
**no accounts, no network layer, and nothing stored off the device.**

```bash
cd ios && xcodegen generate && open SoundItOut.xcodeproj
```

> `xcodegen generate` rewrites the whole `.xcodeproj`, so anything set in Xcode's
> UI is lost on the next run. The signing team is therefore baked into
> `project.yml` — change it there, not in Xcode.

## How a child drives it

**In the card decks: tap the card, or swipe it away. That is the entire interface.**
No Next button, no chips — a child taps whatever is on screen expecting something
to happen, so anything that is not the card is a trap. (The games are different:
Trace, Build a Word and the Draw studio have their own big controls.) Levels advance on their own;
everything a grown-up would choose lives behind the parental gate.

**Turning a card.** Tap once and the card says what is on it; tap again and it
turns. Swiping works too, but is never required — a child who only ever taps can
finish the whole deck, which is the point: a tap that does nothing reads as
broken. The card is drawn as a visible *stack*, and on opening the top card
slides a little and springs back — a wordless demonstration that it moves
sideways, so the swipe is discoverable without being taught. For a younger child,
**Cards turn themselves** in the grown-ups' area makes one tap enough: it speaks
and then turns on its own, and tapping again just replays it.

**Voice (optional).** With it on, the card listens the whole time it is up and turns
itself when the word is read. The target word is known in advance, so this is
verification rather than open recognition — and it is built so it **can only ever
say yes**. A match celebrates; a non-match does nothing at all. A small child is
never told they were wrong on a signal we don't trust, which is what makes an
unreliable technology safe here. Recognition is forced on-device, so speech never
leaves the phone.

## The decks

A ladder from hearing to reading to writing, with the vocabulary decks alongside it.

| | Deck | What it does |
|---|---|---|
| ear | **Sound Hunt · First Sound** | Listening only, no print: hear /d/ /o/ /g/ and tap the dog; which picture starts with /m/? |
| ear | **Rhyme Time** | Pictures and sound only — each choice is named as it lights up |
| 1 | **Letters** | 26 letters; a tap plays the letter's *sound* from a recorded clip |
| 2 | **Blending** | Consonant, vowel, then the two pushed together, each dot lit as it sounds |
| 3 | **Word Blending** | Onset + rime families (at → cat, hat) |
| 4 | **Words** | 186 words, CVC → digraphs → blends → silent e → vowel teams → r-controlled → diphthongs → endings; a tap sounds the word out grapheme by grapheme |
| 5 | **By Heart** | 47 heart words, introduced just in time for the sentences that need them |
| 6 | **Sentences** | 101 decodable sentences across all eight levels |
| 7 | **Little Books** | Eight six-page decodable stories, one per level, ending in a picture question |
| write | **Draw · Trace · Build a Word** | Pre-writing strokes → letter formation → spelling by sound |
| — | **Look and Say** | 290 words in 19 decks + Mix, available any time |

**Look and Say is the gentlest thing in the app** and the entry point for a child
far too young for the rest of it: big picture, tap to hear it, swipe on. It is not
step one of reading and never gates the ladder. The word under the picture is for
the adult, so they know which word the image is meant to prompt; the child is
building spoken vocabulary. **Mix** deals twenty cards across every deck, the
words seen longest ago first, cycling each word's pictures across sessions — an
"all" deck that can actually be finished.

**The only rule for a picture is that it shows the word unambiguously.** The count
per word is free: a word with one clear picture beats a word with three where two
are guesses. "Could a child, seeing only this picture, name it something else?" If
yes, it goes — along with text or logos in the frame, a second dominant object,
trademarked characters, and identifiable children. Cuts are logged with reasons in
`tools/photos/rejected.json`.

Each photograph is **its own card**, dealt in rounds so every word appears once
before any word appears twice — meeting an unfamiliar dog thirty cards later asks
the child to recognise the *category*, which is the point of having more than one.

**Both decks were audited the same way, and the drawings needed it as much as the
photographs did.** An emoji is not automatically a good card: 🦁 had been filed
under *zoo*, 🥋 under *belt*, 🧻 under *towel*, 🪜 under *stairs*. Worse, the same
glyph was serving several words — 🪑 was *chair*, *table*, *bench* and *sit* at
once. 28 drawings were removed; no glyph now appears on two words.

**Words are matched to pictures, not pictures to words.** An earlier pass tried to
find three photographs for every word and the third was always a stretch — a
lion's face ended up on "zoo", a polar bear too. Now every photograph is judged on
its own: *what does this actually show?* The word follows the picture. Some words
have four pictures, many have one, and that unevenness is correct — a forced match
teaches the wrong thing, and a word with one good picture beats a word with three
where two are guesses.

### In order, or shuffled

Decks whose order carries meaning show a toggle in the top right, mirroring the
back button: **Letters** (A to Z), **Blending** (a rime, then the family built
from it), and **Numbers** (counting). Everywhere else there is nothing to be in
order *of*, so there is no control — a button that does nothing is worse than no
button.

Letters were briefly ordered by the phonics teaching sequence (s a t p i n first),
which is defensible on paper and unreadable as a button: a parent presses "in
order" and expects the alphabet. Shuffle is there for when they want something
else.

> **Always clean-build before verifying.** This has now bitten twice: incremental
> `xcodebuild` reports BUILD SUCCEEDED while reusing stale products, and the app
> renders the *previous* version of the code. Both times the symptom looked like a
> logic bug — letters ignoring the sort, new shapes rendering as circles.
> `strings` the dylib for something you just added.
>
> **Verify against a clean build.** Incremental `xcodebuild` in this project has
> silently reported BUILD SUCCEEDED while reusing stale products — several changes
> were "verified" against a binary that did not contain them. `strings` the dylib
> for something you just added, or `xcodebuild clean` first.

### Colours, shapes and numbers

Drawn rather than sourced — no photographs to hunt, nothing to audit, no licences,
and every card correct by construction. **One card per item**: an earlier version
gave each item several layouts, which made the decks longer without making them
broader. Twelve ways to look at a square is not the same as knowing twelve shapes,
so the decks grew by adding items.

| Deck | Items | The card |
|---|---|---|
| Colours | 11 | four unlike shapes in one colour |
| Shapes | 15 | one shape in four colours |
| Numbers | to 100 | a count, the numeral, and the word |

Each still applies the app's rule — vary everything except what is being taught —
since a single red circle labelled *red* teaches "circle" just as readily.

The fifteen shapes are the standard early-years 2D set. Cross, arrow and ring
were cut for the same reason peach was: they are **symbols rather than shapes** —
a child meets an arrow on a sign, not in a shape lesson, and names a ring
"circle". Trapezoid and parallelogram were the real gaps.

The eleven colours are the **basic colour terms of English** — the complete set a
language settles on and the set a child acquires as words. Twenty was worse, not
better: *peach* is not a word a child says, and putting peach, gold, cream and
maroon in the same deck as *brown* left brown with nothing to be distinct from.
Anything past the eleven is a shade adults argue about.

Counters group in **fives up to twenty**, because a row of seventeen cannot be
counted by eye, and in **tens above it**, which makes a hundred read as the
hundred-square a child meets later. Levels are 5 / 10 / 20 / 50 / 100 in the
grown-ups' area.

### Two decks, not one

**Photos** and **Drawings** can be separate decks (Settings → Pictures; the
default, Both, mixes them). They were interleaved at first —
the argument being that meeting a real dog and a drawn one teaches the category —
but testing showed the drawings are reliably legible while a fair number of the
photographs are not, and a bad photograph interrupting a good deck is worse than
either deck alone. Drawings-only is also often easiest for the youngest child:
less to look past.

### Every tinted surface is opaque

`Color.mixed(with:amount:)` blends toward another colour and stays opaque. Surfaces
that carry chrome (grounds, cards, tiles) never tint with `.opacity()` — small
state washes in the games do — because a translucent wash composites over
whatever is behind it — in dark mode the deck's accent ground turned near-black and
swallowed the dark back chevron drawn on top of it. The app also pins
`.preferredColorScheme(.light)`: the palette is a single fixed light one, chosen
for a lit room with an adult and a child sharing a screen, and half-inheriting dark
mode only produced surfaces neither palette expected.

### No title inside a deck

A child cannot read "Photos", and in landscape the title bar eats the one
dimension that is scarce. Decks show no title in either orientation; the back
chevron is enough to say where you are.

### Landscape and the back swipe

Cards are swiped left **and** right to move through a deck, which collides with the
iOS edge-swipe meaning "go back" — a slightly-too-far-left swipe threw the child
out of the deck. There is no direction left to reserve for navigation, so the edge
gesture is disabled inside a deck (`noBackSwipe()`); the bar's back button is the
way out, and the gesture is restored on the way out.

Landscape is supported on iPhone, and **there is no landscape layout**. Branching
on orientation was tried and thrown away: it made portrait worse to serve
landscape, and a debug override for it leaked into portrait. `AdaptiveCard` instead
gives the picture whatever room is left after the word and scales it to fit, so a
tall card yields a tall picture and a short one a short picture. One layout cannot
render the wrong way round.

`UITests/LandscapeShot.swift` rotates the Simulator and captures both picture
decks, because `simctl` cannot rotate and a layout nobody looks at is a layout
that is broken.

### Card numbers

Every card carries a plain number, so a bad one can be reported without describing
it. Numbers come from **content order**, so they are stable across shuffles,
launches and devices; each deck owns a range:

| Range | Deck |
|---|---|
| 1–999 | Photos |
| 1000–1999 | Drawings |
| 2000–2999 | Words |
| 3000–3999 | Sentences |
| 4000–4099 | Letters |
| 4100–4199 | By Heart |
| 5000–5999 | Blending |

`tools/photos/card-index.md` maps every number to its word, asset and source.
They are **off by default**; "Show card numbers" in the grown-ups' settings turns them on.

### Adding your own

Drop `dog.jpg` into `Assets.xcassets` as a **single-scale universal** imageset.
`dog-2`, `dog-3` become extra cards for the same word. No content edit, no code.

> Single-scale matters: an imageset declaring empty 2x/3x slots returns nil from
> `UIImage(named:)` on a 3x device even though the file is in `Assets.car` —
> indistinguishable from the image not being bundled.

Attribution is a legal requirement for the 406 CC BY photographs, so
`photo-credits.json` ships with them and the grown-ups' area names every
photographer.

## My World — players, badges, places

**What counts as earning was the whole problem.** A word used to be collected by
swiping past (later, tapping) its card, which is attendance rather than
achievement. A word is now *read* only when the child **says it aloud** (the
on-device listener in `Listener.swift`), picks its picture in Find It's **Read**
mode, or — with the microphone off — when a grown-up **presses and holds** the
card. A plain tap only *hears* the word, which is help, not reading. Words found by
ear in Find It (Listen mode) and Sound Hunt are kept separately as **words I
know**: real progress for a two-year-old, but vocabulary, not decoding.

**Players.** Several children, one phone, no passwords: a three-year-old signs in
by pointing at their own face. That is the only authentication a pre-reader can
perform, and it is all this needs — nothing stored is worth protecting and nothing
leaves the device. A first run creates a default player silently rather than gating
a child behind a setup screen.

**Badges.** In `Achievements.swift`. The first lands on the first word,
because a reward system that takes a week to start is not one. There is deliberately
**no streak** — a streak punishes a family holiday and hands the guilt to the
parent. *Welcome Back* rewards returning instead: it can be gained, never lost.

**Places.** Six themes (Classroom free; Meadow, Beach, Snow, Space, Reef earned), unlocked by badges and applied to **the whole app** —
ground, cards, word band, accents and chrome. The earlier version changed the sky
on one tab only, which is decoration wearing a progress bar's clothes.

They **escalate**, and the free one is deliberately the plainest:

| | |
|---|---|
| **Classroom** *(free)* | off-white and neutral — looks like a tool, not a toy |
| Meadow · Beach · Snow · Space · Reef | progressively warmer, more saturated, more playful |

A parent's first impression is therefore calm and trustworthy, the App Store
screenshots are the restrained version, and the playful looks are something a
child *earns* rather than a palette swap nobody asked for.

**The back of the card carries the theme.** It is the biggest themeable surface in
the app and it was blank. The two cards behind the top one are on screen the whole
time, so they are now **fanned** rather than squared up — squared up they sat
entirely hidden and the pattern they carry was invisible — and a card is **dealt
face down and flips over**, which is the moment the back is properly seen.

**Emoji are the illustration language**, on the backs and in the scenery. The
drawings deck is already entirely emoji, they cost nothing, they are correct at
every size, and a tiny shell says *beach* in a way a wavy line does not. Backs
carry a scattered motif — shells and palms and crabs, snowflakes and snowmen,
rockets and planets — and each theme has a composed **scene** behind the whole
app: a sun high on the right, a palm low on the left, a snowman in the corner.

Both are kept faint, and the scene is composed for the bands that are actually
visible — the top strip and the very bottom edge — because a card or a row of
tiles covers the middle of every screen. Classroom has no scenery at all, which
is most of what makes it the plain one.

This replaced the flat / paper / sunroom skins: a child has no reason to care
whether a shadow is soft or tight. The paper card treatment stayed as the house
style, and colour — the thing a child actually notices — became the reward.

## Find It — the only unambiguous answer in the app

Everything else is self-assessed: a card is tapped, a word is said, a grown-up
decides. **Tapping the right picture out of several is a real signal**, and it is
the one input a pre-literate child can give cleanly.

Two modes, one engine:

| | Prompt | Needs reading | From about |
|---|---|---|---|
| **Listen** | the app says the word | no | two |
| **Read** | the word is printed | yes | once decoding starts |

Listen mode is the more useful half and the one that is easy to overlook: it tests
**vocabulary** rather than decoding, so it works long before the reading ladder
does. Read mode is the same screen with the prompt swapped.

**Distractors come from the same deck.** Choosing between a dog and a rocket
teaches nothing; choosing between a dog and a fox teaches something. Two, three or
four pictures in the grown-ups' area — two is a real question for a two-year-old
and four is not, and two choices are drawn one above the other so each picture is
as large as possible.

**Input is locked until the word has been spoken.** A child who is enjoying it taps
fast, and without this the next question arrives under a finger already on its way
down and gets answered by accident. `Voice.say` reports when the utterance
finishes; the choices sit dimmed until then and settle to full opacity when they
are live, so the wait reads as the screen getting ready rather than as a warning.

**Right and wrong are unmistakable, and neither is a telling-off.** A correct tap
turns the card green with a tick, plays a chime and fires a success haptic. A wrong
tap flashes red, gives a soft haptic, and then **rules that picture out** — dimmed
and greyed but still on screen. Removing the option is definite feedback *and*
narrows the question, which is help rather than punishment. There is still no
buzzer and no score to lose.

## Content

`content/reading/reading.json` at the repo root is the source of truth. After
editing it:

```bash
./tools/sync-content.sh
```

Keeping the decks as data rather than Swift is what makes an Android port a copy
rather than a rewrite.

### Decodability is checked, not hoped for

Every reading word carries `parts` — its graphemes in order, each with its phoneme
when that isn't the usual one: cake is `c a:ay k e:_` (`_` = silent). The parts
drive sound-by-sound playback, the spelling tiles, and `tools/phonics.py`, which
`sync-content.sh` runs first. Each grapheme/phoneme pair is taught at one level; a
word may only use pairs taught by its level, and a sentence or book page only
words that pass at its level plus heart words introduced by then. Segmenting is
greedy against *every* grapheme the ladder knows, so "for" is f + **or** and fails
at the digraph stage instead of slipping through as f-o-r; soft c/g are never
taught, so "mice" and "huge" can't pass. `python3 tools/phonics.py parts <word>`
shows how a word segments.

## Sound

Whole words are on-device synthesis. **Letter sounds never are**: synthesis can't
make an isolated stop consonant — it gives silence or "kuh" — so every phoneme is
a bundled clip, `Resources/Sounds/ph_<id>.m4a`, ids from `phonemeDefaults` in the
content (`k`, `sh`, `ay`, `oo_short`…; "ng+k" plays two). With no clips bundled
the letter decks stay silent rather than teach a sound wrong, and Sound Hunt /
First Sound are hidden.

The clips are Phonicademy's (credit in the grown-ups' area) and are **not in git as
files** — the repo is public. They're committed encrypted as
`tools/sounds/clips.tar.enc`; on a fresh clone copy the key to
`~/.config/sound-it-out/sounds.key` and run `tools/sounds/decrypt.sh`. Details in
`tools/phoneme-clips-LICENSES.md`.

## Drawing and writing

**Draw** (`DrawLibrary.swift`, `DrawStudio.swift`) is a studio, rebuilt for v2
because drawing was v1's weakest part and the thing children like best. A picture
is built in PARTS, in the order a child would draw it (the snowman's body, head,
eyes, buttons, arms), from 24 pictures ordered by pre-writing development: lines
down and across, circles, circles with lines, corners and diagonals. Then:

- **The child's own line is the picture.** The finger always leaves crayon (faint
  where it wanders, full where it follows the guide); nothing is pasted over it.
  A stroke may start anywhere near the green dot, and a lifted finger carries on.
- **A goal and a demo:** the finished picture sits small in the corner, and a hand
  traces each part slowly — again whenever the child pauses for five seconds.
- **Color it in:** tap inside a shape to fill it (or tap a line to recolor it),
  scribble anywhere, add stickers (the snowman's hat lands on his head), undo.
- **It comes alive:** the picture's motion and particles (snow falls, arms wave,
  the fish swims, smoke curls from the chimney) and its word is shown and sounded out.
- **Kept on the fridge** (`DrawingStore`, JSON per profile in Application Support,
  newest 120) — the gallery, the My World strip and the home Draw card all show it.
  There is also a blank page.

Parts are `trace`, `dot`, `given` (pre-drawn, so early pictures can be rich) or
`free` (any line inside a dashed area — grass, a tail, a crab's legs — kept open
across strokes until the child pauses); closed parts are colorable, and color fills
the child's own outline. A part can offer **choose-your-own** shapes (`.choose`:
pointy or round ears, a smile or an "o") picked from two big buttons before it is
drawn; the pick is saved with the drawing. Tracing accepts a closed shape either
way round, never lets a quick swipe skip a small circle (reach is measured along
the line and 60% of it must be travelled), and keeps each touch a separate line. Every Play session ends with the next undrawn picture.
`-screen drawsheet` (DEBUG) renders every finished example at once;
`-screen drawpic -drawstate colour|alive|choose|part <name>` opens a picture mid-way
(`choose`: traced up to its first choose-your-own part; `part`: only its first part).
The drawstate also applies to the draw step of a Play session launched with it.
`-drawtime t` holds every living picture still at moment `t`, so the swimming fish
or the rain sits in the same place on both phones; `-scenetime t` does the same
for every place's scene (snow, planets, fish, blossom); `-bursttime g` holds the
read-it burst (a word read, a Match Up board won) at point `g` (0 to 1) of its run; `-screen freedraw
-drawstate scribble` starts the blank page with two fixed blue strokes.
`-soundhold n` stops any sounding-out on its n-th sound, lit. With `-fixeddeal`,
picks made in a view's init (a new player card's face and colour, the gate's
numbers) use `pickedElement` / `Dice.pickInt`, the key's first draw and never
counted, since SwiftUI may build a view many times. All are DEBUG only; the
Android extras are listed in android/README.md.
`UITests/DrawStudioTests.swift` draws the rain with a finger.

**Trace** teaches letter formation with the same manners: stroke order, a green
start dot and direction arrow, a slow hand demo that replays when idle, three-line
paper, lowercase first, and a faint trail wherever the finger goes. Strokes are
hand-authored in `Strokes.swift` (a tiny path language, documented there; the Draw
pictures use it too); progress only advances *along* a stroke, so a backwards or
scribbled letter doesn't pass. `-screen strokesheet lower|upper|digits` (DEBUG)
draws every stroke set at once for checking.

## Letter Sounds

Hear a sound, tap its letter (two choices while a set is new, three after). It is
what each Play letter step is built on: a letter step is done when every letter is
traced and its sound matched twice. (It used to need First Sound, whose pictured
words never start with a vowel — so the first letter step could never finish.)

## App Store notes

Guideline 1.3 forbids a Kids Category app from linking out except behind a
**parental gate**. `ParentGateView` is that gate, and it covers all three
adult-facing things at once: the CC BY attributions, the one Lyceum mention, and
reset. Guideline 5.1.4 bars sending device or personal information to third
parties — there is no networking code in this app at all.

## How it looks

The first version was flat, and the cause was not the palette — it was that the
card was **mostly empty white**, with a small photograph floating in the middle of
it. The picture now bleeds to the card's edges with the word in a band beneath,
which is the shape a flashcard actually has, and the dead space is gone.

Around that, `Skin.swift` holds three directions, switchable in the grown-ups' area
so they can be judged on a device with a child rather than argued from screenshots:

| | |
|---|---|
| **Plain** | what shipped: flat white card on a flat tint |
| **Paper** | a warm card resting on a lit table — tight contact shadow under a soft ambient one, a hairline edge, and a stack that is genuinely stacked |
| **Sunroom** | brighter and warmer, the deck's colour a wash of light behind the card |

Everything is depth rather than decoration. A children's app fails by burying the
content under pattern and colour, so the work went into making the card read as an
*object* — which is on-theme, since the app is a deck of cards.

Home and hub tiles carry each deck's own colour, so a child who cannot read the
names still has somewhere to aim.

## Typography

Bundled **Andika** (SIL, OFL) is load-bearing, not decoration: single-storey `a`
and `g` matching how children are taught to write, and `I`/`l`/`1` that can't be
confused. No system font on iOS has those letterforms.

**Type does not follow the system text size** (Dynamic Type is pinned to its
default; Android pins its font scale to 1). Every word is sized to the card, tile or
game it sits in, and the reader is a small child: a larger setting only pushed words
out of their cards, and at the accessibility sizes tile names truncated ("Look and…").

Vowels are red everywhere. That is a real phonics convention, and holding it across
all six decks is the strongest visual cue in the app.

## Icon

A single lowercase **a** in Andika, red on amber. Two reasons it is a letter and
not a mascot:

- Andika's single-storey `a` is a circle with a stem — the letterform that makes
  the app defensible is also the roundest, most toy-like shape in the alphabet, so
  the typographic argument and the kid appeal land on the same mark.
- **The letter is red because vowels are red.** The icon states the app's own rule
  rather than decorating it. The higher-contrast cream-on-red version was rejected
  for exactly this: it inverts the convention.

Six alternates sit in `icon/`, with `icon/candidates.png` showing them side by side
at home-screen size — which is the only size that decides anything.

```bash
./tools/set-icon.sh            # list
./tools/set-icon.sh bubble     # swap, then rebuild
```

## Prototype

`prototype.html` is the original clickable mockup, including variants not built
yet. Keep it — it is where pacing gets argued before it gets coded.
