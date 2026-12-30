# App Store listing — Sound It Out (draft)

Paste these into App Store Connect. Nothing here is binding; tweak freely.

## Names
- **App name** (30 char max): `Sound It Out: Phonics` — "Sound It Out" alone was taken on the store
- **Subtitle** (30 char max): `Learn to read, sound by sound` (29) — avoids echoing "Phonics" in the name
- **Home-screen name** (`CFBundleDisplayName`): `Sound It Out` (a subset of the store name, which Apple allows)
- **Developer / publisher name:** `Timpson Lyceum` (the "by …" line; groups future apps)
- **Icon:** speech-bubble `a` on amber (`icon/bubble.png`, set via `tools/set-icon.sh bubble`)

## Promotional text (170 char max, editable anytime without review)
`A calm, ad-free phonics app made by a teacher. Sound out letters and words, trace them with a finger, and play — all on-device, nothing collected.`

## Description
Sound It Out teaches young children to read the way reading actually works:
sounding words out, one letter at a time. It was built by a teacher, and it is
deliberately calm — no ads, no characters shouting, no timers, and nothing that
can ever tell a child they got it wrong.

One big Play button. The app picks a few short activities for where your child
is today — listening, letters, words, a little book — and ends every session with
a picture to draw and a sticker for their board.

A gentle path from listening to real reading:
• Listening first — Rhyme Time, Sound Hunt and First Sound train the ear
• Letter Sounds — hear a sound, tap its letter (with real recorded sounds)
• Blending and Word Families — cat, hat, sat
• Words — a ladder from three-sound words to vowel teams and beyond
• Sentences and Little Books — decodable stories, checked letter by letter
• By Heart — the rule-breakers (the, was, said)

Draw, and watch it come alive:
• Build a snowman, a rocket or a house one part at a time — then color it in,
  add stickers, and watch the snow fall and the rocket shake
• Every drawing goes on the fridge, and there's a blank page for anything
• Trace letters and numbers the way they're taught at school, stroke by stroke

Made for how children (and families) really use it:
• Look and Say: nearly 300 real photos and pictures in friendly decks
• Vowels are always red — a real phonics cue, held across the whole app
• Several children can share one device, each with their own profile
• New places to play are earned, so progress is something a child can see
• Grown-up settings (where to start, difficulty, microphone) sit behind a gate

Private by design: Sound It Out has no network connection at all. Nothing is
collected, nothing is uploaded, nothing is stored off your device — ever. If you
turn on voice, speech is recognized on the device and never recorded or sent.

## Keywords (100 char max, comma-separated, no spaces after commas)
`learn to read,reading,letters,drawing,tracing,sight words,abc,preschool,kindergarten,decodable`
(dropped "phonics" — it's already in the app name, so Apple indexes it; don't waste a keyword slot on it)

## URLs
- **Support URL** (required): a simple page or the Lyceum site — e.g. https://timpson-lyceum.vercel.app
- **Marketing URL** (optional): same or blank
- **Privacy Policy URL** (required): host PRIVACY.md publicly (GitHub Pages) and paste the URL

## Category & audience
- **Primary category:** Education
- **Secondary category:** (optional) Games
- **Made for Kids:** Yes — age band **6–8** (or 5 & under if you prefer)

## Age rating questionnaire → answer "None" to everything → results in 4+

## App Privacy → "Data Not Collected"
Answer **No** to every data-collection question. No tracking, no third parties.

## Export compliance
Info.plist already sets `ITSAppUsesNonExemptEncryption = false` → no extra docs.

## Screenshots (v2)
Ready to upload, not in git: `edu-reading/store-screenshots/v2/` — `iphone-*.png`
(1320×2868, the 6.9" set) and `ipad-*.png` (2064×2752, the 13" set), in order:
home, snowman alive, house colouring, fridge, Look and Say, a Little Book,
Letter Sounds, My World. To regenerate:
1. Restore the phonics clips first (`tools/sounds/decrypt.sh`; delete them after).
   Without them Home hides Sound Hunt, First Sound and Letter Sounds.
2. DEBUG build on a fresh iPhone 17 Pro Max / iPad Pro 13-inch simulator. A new
   iPad simulator starts in Windowed Apps mode (app name in the status bar, resize
   grip in the corner): switch Settings → Multitasking & Gestures → **Full Screen
   Apps** first. Before any capture, clean the status bar:
   `xcrun simctl status_bar <id> override --time 9:41 --batteryState discharging
   --batteryLevel 100 --cellularBars 4 --wifiBars 3 --dataNetwork wifi`.
   Use `discharging`, not `charged`: `charged` still draws a green battery with a
   bolt.
3. First launch `-seed 30 -seeddrawings -fixeddeal`, then each with
   `-fixeddeal`: a plain launch (home), `-screen drawpic -drawstate alive
   snowman`, `-screen drawpic -drawstate colour house`, `-screen gallery`,
   `-screen pictures`, `-screen book`, `-screen lettersound`, `-screen world`
   (see SoundItOutApp.swift), each captured with `xcrun simctl io <id>
   screenshot --mask ignored`. Wait about 12 s on Letter Sounds so its prompt
   finishes playing and the tiles are no longer dimmed. The snowman waves, so take
   a few frames and keep one with the arms partway up.
   **No Dynamic Island.** Real device screenshots never show it. `--mask black`
   paints the island and the rounded corners on; `--mask ignored` saves the raw
   framebuffer without them. Even so, SpringBoard sometimes draws the black pill
   into the framebuffer for a moment (the 2.0.0 home and some snowman frames had
   it), so take two or three frames per screen and keep one whose top centre is
   not a black pill.
4. Simulator PNGs carry an alpha channel, so redraw them onto an opaque RGB
   context (CoreGraphics) before uploading.
The home indicator is left in; the app has no screenshot mode that hides it.
Last regenerated 30 December 2026 for the 2.0.0 upload (clean status bar, no
Dynamic Island, iPad in Full Screen Apps).

## What's New (version 2.0.0)
```
A big new version.
• Play: one button picks today's activities, and every session ends with a sticker.
• Draw: build pictures part by part, color them in, add stickers, and watch them
  come alive. Every drawing is saved to the fridge, plus a blank page.
• Real recorded letter sounds, and new games: Letter Sounds, Sound Hunt, First Sound.
• Little Books: short decodable stories.
• Look and Say: nearly 300 words with clearer photos.
• Games now tell your child what to do, out loud.
```

## 2.0.0 upload

**2.0.0 (10) uploaded to App Store Connect on 30 December 2026.** Not submitted.
xcodebuild reported "Upload succeeded" and the package was processing (build
upload ID `ef7e00e6-6515-4d09-bd8c-023feac7f225`). Upload command, from `ios/`:
`xcodebuild -exportArchive -archivePath <archive> -exportOptionsPlist
ExportOptions.plist -exportPath build/export -allowProvisioningUpdates`.
Build 10 because 1.0.0 (1) was the only build uploaded before (Xcode's Products
cache; there were no Sound It Out archives in Organizer). The archive is in
Organizer under 2026-12-30. Release build checked before upload: 43 phonics clips
in the bundle, no networking symbols, no debug launch switches, PrivacyInfo
present, icon with no alpha.

Left for Donald in App Store Connect:
1. **+ Version** → iOS → `2.0.0`.
2. Paste **What's New (version 2.0.0)** from below; check the description and
   promotional text still read right.
3. Upload the **v2 screenshots** (`store-screenshots/v2/`, regenerated 30 Dec
   2026 against the current UI): `iphone-1…8` to 6.9" iPhone, `ipad-1…8` to
   13" iPad, in order.
4. **App Privacy**: leave as is, **Data Not Collected**.
5. **Build**: once 2.0.0 (10) finishes processing, attach it to the version.
6. Add the App Review Notes addition below, then **Submit for Review**.

**New for App Review Notes (v2):** append to the existing Notes —

```
New in 2.0: a drawing studio. Children's drawings are saved only on the device,
in the app's own storage, alongside the profiles, progress and settings already
described. They are never uploaded or shared and are deleted with the app.
The app still has no network connection of any kind. The phonics sounds are
recorded clips bundled in the app (credited behind the parental gate).
```

The grown-ups' page "More from us" link points at
`https://timpson-lyceum.vercel.app`, not a custom domain. It is behind the
parental gate, so it is fine for review; change it in `ParentGateView.swift` if
the Lyceum ever moves to its own domain.

## What's New (version 1.0.0)
`First release. Sound out letters and words, trace them, and play — all offline.`

## App Review Information

- **Sign-in required?** No. There are no accounts — leave the sign-in box unchecked; no demo account needed.
- **Contact:** Donald Timpson · `dt323259@gmail.com` · phone: _(add yours)_
- **Attachment (recommended):** a 30–60s screen recording demoing the optional mic/speech
  flow — launch → a few letter/word cards → open the grown-up gate → enable "Listen for
  their voice" → allow the mic → say a word and the card advances (positive-only). Record on
  a physical device with Control Center screen recording (Microphone ON), then upload the .mov.
  Not required, but pre-empts the usual kids-app microphone questions.

**Notes (paste into the Notes field):**

Sound It Out: Phonics is a fully offline phonics app for young children, made by a
teacher. There are no accounts and no sign-in — just open the app and use it.

Privacy / Made for Kids:
- No network connection of any kind. Nothing is collected, stored off-device, or transmitted.
- No third-party SDKs, analytics, ads, or in-app purchases.
- The one external link and all grown-up settings sit behind a parental gate
  (a spelled-out multiplication question), per Guideline 1.3.

Microphone / Speech — optional, OFF by default:
- Voice is disabled by default. A grown-up can enable "Listen for their voice" only
  from the Settings screen behind the parental gate; the microphone permission is
  requested only from there.
- When on, the app uses on-device speech recognition (SFSpeechRecognizer) so a child
  can read a word, number, color, or shape aloud and the card advances. It gives
  positive feedback only and never tells a child they are wrong.
- Audio is never recorded, saved, or sent anywhere.

How to review:
- Everything is usable immediately with no login.
- To test voice: open the grown-up Settings gate, answer the multiplication question,
  toggle "Listen for their voice," and allow the microphone when prompted.

Export compliance: uses only Apple's on-device frameworks; Info.plist sets
ITSAppUsesNonExemptEncryption = false.
