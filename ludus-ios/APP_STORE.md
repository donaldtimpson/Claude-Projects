# Ludus — App Store runbook (first release, 1.0.0 (1))

Paste-ready. Ludus is a **Kids Category** app (age band **9–11**), modelled on Sound It Out
(`edu-reading/store-listing.md`, `edu-reading/app-review-reply-1.3.md`), which is live in the
Kids Category with the same "offline, nothing collected" shape.

| Fact | Value |
| --- | --- |
| Bundle ID | `com.timpsonlyceum.Ludus` |
| Team | `LGF933VBP2` (Donald Timpson, Individual) |
| Version / build | `1.0.0` (`1`) — `MARKETING_VERSION` / `CURRENT_PROJECT_VERSION` in `project.yml` |
| Devices | iPhone (portrait) and iPad (all four orientations, Split View / Stage Manager OK) |
| Minimum iOS | 16.0 |
| Home-screen name | `Ludus` (`CFBundleDisplayName`) |
| Privacy Policy URL | `https://timpson-lyceum.vercel.app/jr/ludus/privacy` |
| Support URL | `https://timpson-lyceum.vercel.app/jr/ludus` |
| Marketing URL (optional) | `https://timpson-lyceum.vercel.app/jr` |
| Review contact | Donald Timpson · dt323259@gmail.com · 1-435-619-1784 |

The two URLs are edu-web pages (`edu-web/app/(site)/jr/ludus/`), the same pattern as Sound
It Out's `/jr/sound-it-out` and `/jr/sound-it-out/privacy`. They go live when main deploys
to Vercel. **Check both open in a browser before submitting** (a `curl` gets the Vercel
firewall's 429 challenge; that's expected and App Review uses a browser).

---

## 1. Create the App Store Connect record (Donald, once)

1. <https://appstoreconnect.apple.com> → **Apps** → **+** → **New App**.
2. Fill the dialog:
   - **Platforms:** iOS (only).
   - **Name:** `Ludus: Learning Games for Kids` (chosen 2026-12-30, §2).
   - **Primary Language:** English (U.S.).
   - **Bundle ID:** pick `com.timpsonlyceum.Ludus` from the menu. It is registered already: the
     archive's automatic signing created the App ID. If it isn't in the menu, register it at
     <https://developer.apple.com/account/resources/identifiers/list> → **+** → App IDs → App →
     Explicit, Bundle ID `com.timpsonlyceum.Ludus`, description `Ludus`, no capabilities. Then
     reload the dialog.
   - **SKU:** `ludus-ios-001` (private, never shown; anything unique to your account).
   - **User Access:** Full Access.
3. **Create.** Note the app's **Apple ID** (a number under App Information) for the record.

Then, on the new app:

4. **App Information** (left sidebar):
   - Subtitle (§2), Category (§3), Content Rights: **No, it does not contain, show, or access
     third-party content** (the fonts, Cinzel and EB Garamond, are SIL Open Font License and
     bundled; everything else was made for the app).
   - **Age Rating** → Edit → answers in §4. This is where **Made for Kids → 9–11** is chosen.
5. **App Privacy** → Privacy Policy URL, then **Get Started** → answers in §5.
6. **Pricing and Availability** → Free; all countries (or as you like).
7. **iOS App 1.0** (the version page): screenshots (§8), promotional text, description,
   keywords, support/marketing URLs, copyright `2026 Donald Timpson`, App Review information
   (§6), and **Version Release** = manually or automatically, your choice.
8. Ask me to upload (§9), then attach the build and submit.

---

## 2. Names and listing text

### App name (30 max): decided 2026-12-30

**`Ludus: Learning Games for Kids`** (30). Donald's choice: the name has to say
*educational* first. He built these as the games he wants his own children to play, to
get general knowledge into them early in a fun way. "Roman" is left out on purpose: the
word *ludus* and the art carry the theme. Plain `Ludus` is taken (a sports app), and
`Ludus: Learn Korean` exists in Education, so avoid "Ludus: Learn …". "for Kids" is
allowed in metadata only because this is a Kids Category app (Guideline 1.3). The
home-screen name stays `Ludus`.

### Subtitle (30 max)

```
Math, reading, maps & science
```
(29)

### Promotional text (170 max; editable any time without review)

```
A teacher made these 40 games for his own kids: math, reading, maps, science, history, logic, money and music. Fun first, learning throughout. No ads, nothing collected.
```

### Description (4000 max)

```
I'm a teacher, and I made Ludus for my own children. I wanted them picking up real general knowledge early (numbers, words, maps, science, history) and enjoying it so much they'd ask to play. These are the games I want my own kids to play.

In Latin, "ludus" means both "play" and "school". A Roman child's first school was called a ludus, and the app's motto, Disce ludendo, means "learn by playing". That is the whole idea: 40 learning games, set in a painted Roman province, that are genuinely fun.

Every game starts easy enough for a seven-year-old and keeps climbing until a sharp twelve-year-old finds it hard. Everything is read aloud, so a child who is still learning to read can play too.

Eight worlds, five games each:
• The Temple (math): aim the ballista at a number line, slice the right times table, fill jugs to ½ or 0.7, balance Libra's scales.
• The Lighthouse (geography): fly Pippa the pigeon across the real world map, fit Agrippa's map together, pop the right flag.
• The Library (reading and writing): feed Polyphemus foods with his sound, catch the letters that spell a word, build sentences, chase synonyms.
• The Colosseum (logic): read clue tablets to find Leo, mend the emperor's mosaic, code a chariot's route, seat every fan.
• Mount Vesuvius (science): melt and freeze in Vulcan's forge, predict sink or float in Archimedes' bath, balance the seesaw, sort animals.
• The Forum (history): carve Roman numerals, dig through layers of time, spot what doesn't belong, race the Circus Maximus on Latin roots, crack Caesar's cipher.
• The Market (money and life skills): pay exactly with real coins, give change at the fig stall, set the clock tower, measure with Ursa's cups, shop smart on market day.
• The Theatre (music): sing Echo's tune back on the crystals, drum for the rowers, conduct Maestro Mouse's band.

Fair, gentle rewards:
• Every game pays the same silver for the same effort, and laurels earn gold.
• Silver buys picture-fact cards for a collectible album, eight pages of history, science and more. A new card turns gold when your child answers its question, and dull cards come back for a quick review.
• No packs, no random prizes, no timers that punish. Every miss shows the right answer.

Made for families:
• Several children can share one device, each with their own seal and progress.
• Two players can race head to head on one iPad in Duel in the Arena.
• Grown-ups can write real-world prizes ("pick tonight's dinner") for children to save up for. That area is protected by a grown-up PIN.
• Relaxed timing, Reduce Motion support, and right/wrong never shown by colour alone.

Private by design: Ludus has no network connection at all. No accounts, no ads, no in-app purchases, no analytics, no third-party code, and it asks for no permissions. Nothing is collected and nothing leaves your device.
```

### Keywords (100 max; comma-separated, no spaces)

```
math,times tables,geography,spelling,reading,science,history,logic,money,music,rome,puzzles,school
```
("Ludus", "learning", "games" and "kids" are in the name, and the subtitle is indexed too;
Apple doesn't need them repeated.)

### What's New (1.0.0)

```
First release: 40 learning games across eight worlds, made by a teacher for his own kids. All offline.
```

---

## 3. Category

- **Primary: Education.** **Secondary: Games** (subcategories Educational and Family, if offered).

Why Education rather than Games: every one of the 40 games teaches a school subject, and the
app is built around a curriculum ladder (levels tuned from age 7 to 12). Education is where
parents browse for this, it matches Sound It Out and the Lyceum brand, and in Games it would
compete with big-budget titles on very different terms. The fun-first game side still shows through
the secondary category.

The **Kids Category** placement is separate from both: it comes from **Made for Kids → 9–11**
in the age rating questionnaire (§4), not from the category menu.

---

## 4. Age rating questionnaire

Answer every content question **None** / **No**:

| Question | Answer | Note |
| --- | --- | --- |
| Parental controls | No | The prizes PIN guards a family prize list, not content. |
| Age assurance | No | |
| Unrestricted web access | No | No web view, no links. |
| User-generated content | No | A grown-up's prize names stay on the device; nothing is shared. |
| Messaging and chat | No | |
| Advertising | No | |
| Cartoon or fantasy violence | None | The closest things are a ballista aimed at a number line and fruit sliced in Times Table Ninja, both 4+ territory. "Infrequent/Mild" still gives 4+ if you'd rather be cautious. |
| Realistic violence; prolonged graphic or sadistic violence; guns or other weapons | None | |
| Profanity or crude humor; horror/fear; mature or suggestive themes | None | |
| Sexual content or nudity (all forms) | None | |
| Alcohol, tobacco or drug use or references | None | |
| Medical or treatment information; health or wellness topics | None | |
| Simulated gambling; contests; gambling | None / No | The album stall shows 3 face-up cards at fixed prices: no packs, no odds. |
| Loot boxes | No | Same reason. |

- **Made for Kids:** **Yes** → age band **Ages 9–11**.
- Expected result: **4+**, listed in the Kids Category, 9–11.

Note: Kids Category apps get the Guideline 1.3 / 5.1.4 checks on every update, and Apple
makes it hard to leave the category once in it, so treat "no links, no purchases, no data"
as permanent. Ludus already meets them: §7.

---

## 5. App Privacy

- **Privacy Policy URL:** `https://timpson-lyceum.vercel.app/jr/ludus/privacy`
- **Data collection:** "Do you or your third-party partners collect data from this app?" →
  **No, we do not collect data from this app.** → result **Data Not Collected**.

That is accurate: the app has no networking code, so nothing can leave the device. Names
typed for player seals, progress and prizes live only in the app's UserDefaults, which Apple
does not count as collection. The app's `Resources/PrivacyInfo.xcprivacy` says the same
(no tracking, no collected data types; required-reason API: UserDefaults, `CA92.1`).

## Export compliance

`ITSAppUsesNonExemptEncryption = NO` is in `Support/Info.plist` (from `project.yml`), so App
Store Connect won't ask, and no documentation is needed. It's accurate: no networking, no
encryption code of our own.

---

## 6. App Review information

- **Sign-in required:** No (leave the box unchecked; no demo account).
- **Contact:** Donald Timpson · dt323259@gmail.com · 1-435-619-1784
- **Notes** (paste; about 2,300 characters, under the 4,000 limit):

```
Ludus is a fully offline set of 40 learning games for children (Kids Category, ages 9–11), made by a teacher for his own kids. There are no accounts and no sign-in: open the app and play.

Privacy / Made for Kids (Guidelines 1.3 and 5.1.4):
- No network connection of any kind. The app contains no networking code; nothing is collected, uploaded or received.
- No third-party SDKs, analytics, advertising, in-app purchases, links out of the app, Game Center, chat or leaderboards.
- The app requests no permissions (no microphone, camera, photos, location, contacts, tracking or notifications).
- Player names typed at first launch (or an animal, for a child who can't type) exist only so siblings can share one device. They, the progress and the album are stored on the device only (UserDefaults) and deleted with the app.

How to review:
1. First launch asks the player's name; type any name or pick an animal (a grown-up can skip). A pointing hand then shows the Temple.
2. Tap a landmark on the map, then PLAY to enter that world; each world has five games. Every game explains itself aloud, then a 3-2-1 starts it. Level 1 is practice.
3. The coin corner of the top bar opens the Album, where earned silver buys picture-fact cards (three face-up cards at fixed prices; no packs, no random rewards, no real money).
4. The rank / laurel corner of the top bar opens the Tabularium: progress, the sound switch and relaxed timing.

Grown-up area:
The Album's Prizes page lets a parent write real-world rewards that children save their game silver for. Editing prizes, handing them out and refunds sit behind a grown-up gate: hold the "Grown-ups" button for three seconds, read a grown-up notice and tap "I'm a grown-up — choose a PIN", then set a 4-digit PIN. Later visits ask for the PIN. A forgotten PIN is reset from the iOS Settings app (Settings > Ludus > Reset prizes PIN); the prize board then shows the date of the reset until a grown-up has checked it. The grown-up area contains no links, purchases or data collection.

iPad: every screen has a landscape layout, and the app supports all orientations and multitasking. "Duel in the Arena" (from a world page or the Tabularium) is a two-player race on one iPad.

Export compliance: Apple frameworks only; Info.plist sets ITSAppUsesNonExemptEncryption = NO.
```

---

## 7. Pre-empted Kids Category questions (Guideline 1.3)

If App Review asks the usual Kids data questions, paste this as the Resolution Center reply.
(The §6 notes plus this block would pass the 4,000-character Notes limit, so keep it as the reply.) Same structure as Sound It Out's accepted 1.3 reply.

```
Thank you. Ludus is a fully offline app for children with no network connection of any kind. It contains no networking code, so nothing it holds can be sent, uploaded, or received. Answering each question directly:

1. Does the app include third-party analytics?
No. There is no analytics of any kind, third-party or first-party. The app contains no analytics SDK and no telemetry, and because it has no network layer there is nowhere for analytics data to be sent.

2. Does the app include third-party advertising?
No. There is no advertising of any kind, and no ad networks or advertising SDKs are integrated. There are no in-app purchases either.

3. Will the data be shared with any third parties?
No. No data is shared with any third party for any purpose, because no data ever leaves the device. There are no third-party SDKs, no servers, and no network requests anywhere in the app.

4. Is the app collecting any user or device data for purposes beyond third-party analytics or third-party advertising?
No data is collected in the App Store privacy sense: nothing is transmitted off the device. For full transparency, here is everything the app stores, all of it locally on the device only, in the app's own sandboxed storage, never linked to an identity and never transmitted:
- Player seals: a first name or nickname typed at first launch (or an animal chosen instead, for a child who can't type yet; a grown-up can skip naming), so several children can share one device.
- Game progress: levels reached, laurels won, coins earned, and the album cards collected.
- Prizes a grown-up writes for the family, and the 4-digit grown-up PIN that protects editing them.
- Settings: sound on/off and relaxed timing.
All of it is stored with Apple's standard on-device storage (UserDefaults) and is removed when the app is deleted. No device identifiers, no advertising identifiers, no location, no contacts, and no usage data are collected. The app requests no permissions at all.

There are no links out of the app, no purchases, no Game Center, no chat and no leaderboards. The only grown-up area (writing and handing out family prizes) is behind a grown-up gate: a 3-second hold, a grown-up notice, then a 4-digit PIN. The app complies with COPPA and Apple's Kids Category requirements and collects no data. Our App Privacy answers are set to Data Not Collected, which accurately reflects the above.

Review contact: Donald Timpson · dt323259@gmail.com · 1-435-619-1784
```

### What was checked for 1.3 / 5.1.4 (2026-12-30)

- **Network:** no `URLSession`, `URL(string:)`, web views, `openURL` or `Link` anywhere in
  `Sources/`. Imports are SwiftUI, UIKit, Foundation, AVFoundation, Combine, CoreGraphics,
  QuartzCore and Accelerate only. No third-party packages.
- **External links / purchases / permission prompts:** none, so no parental gate is required.
  The prizes PIN is an extra.
- **Game Center / social:** none. The Duel is two children on one iPad.
- **Settings.bundle:** one switch, "Reset prizes PIN" (Grown-ups group). It clears only the PIN;
  prizes and claims are kept, and the reset is announced on the prize board.
- **Permissions:** none requested, so no usage-description strings are needed. Speech is
  `AVSpeechSynthesizer` (output only); music is synthesized; there is no microphone use.
- **Privacy manifest:** `Resources/PrivacyInfo.xcprivacy` (UserDefaults CA92.1; no tracking;
  no collected data).
- **Icon:** opaque, no alpha (`tools/icon_build.swift` now renders into a `noneSkipLast`
  context; the pixels are identical to the old icon).
- **Orientation:** iPhone portrait only; iPad all four orientations and any window size, which
  is what iPad multitasking needs, so `UIRequiresFullScreen` stays unset.
- **Launch screen:** `UILaunchScreen` with the red lacquer colour and the LUDUS plaque.
- **Debug hooks:** every `LUDUS_*` environment hook is inside `#if DEBUG` (the two
  `LUDUS_SELFCHECK` calls in Circus Maximus and Leo's Clues were the last ones outside; now
  guarded). Verified on the Release binary: `strings` finds no `LUDUS_` text.

---

## 8. Screenshots

Ready to upload, not in git (`store-screenshots/` is gitignored, like edu-reading's):
`ludus-ios/store-screenshots/ios/`

- `iphone-*.png` — **1320 × 2868**, the 6.9" iPhone set (iPhone 17 Pro Max). App Store
  Connect scales it down for every smaller iPhone.
- `ipad-*.png` — **2064 × 2752**, the 13" iPad set (iPad Pro 13-inch (M5)). Required because
  the app runs on iPad.

Six per device, opaque PNGs (no alpha), upload in this order:

| # | File (`iphone-` / `ipad-`) | Shows |
| --- | --- | --- |
| 1 | `1-home-map.png` | The painted province, the Temple's arrival card with PLAY |
| 2 | `2-polyphemus.png` | Polyphemus Is Hungry (Library: first sounds, picture choices) |
| 3 | `3-pigeon-post.png` | Pigeon Post (Lighthouse: the real world map) |
| 4 | `4-circus-maximus.png` | Circus Maximus (Forum: chariot race on Latin roots) |
| 5 | `5-album.png` | The Album, Lighthouse page: villa room cover filling as cards gild |
| 6 | `6-villa-room.png` | A finished page (The Temple): the gilded villa room and gold cards |

Recipes used (2026-12-30), each on fresh app data, `LUDUS_MUTE=1`:
1. `LUDUS_NO_ONBOARD=1 LUDUS_DEMO_LAURELS=1 LUDUS_DEMO_PROGRESS=1 LUDUS_GRANT=186 LUDUS_ALBUM=half`, wait 14 s, tap "The Temple, Math", wait 7 s.
2–4. `LUDUS_NO_ONBOARD=1 LUDUS_AUTOPLAY=1 LUDUS_SEED=1 LUDUS_START_LEVEL=3 LUDUS_PLAYS=3 LUDUS_BOT=0.95 LUDUS_GAME=polyphemus|pigeonPost|chariot`, wait 12–14 s.
5. `LUDUS_NO_ONBOARD=1 LUDUS_SCREEN=album LUDUS_ALBUM=half LUDUS_GRANT=186 LUDUS_ALBUM_PAGE=harbor`.
6. `LUDUS_NO_ONBOARD=1 LUDUS_SCREEN=album LUDUS_ALBUM=full LUDUS_ALBUM_PAGE=counting LUDUS_GRANT=186`.

A new iPad simulator on iPadOS 26+ starts in Windowed Apps mode (the app name shows in the
status bar): switch Settings → Multitasking & Gestures → **Full Screen Apps** first.

To regenerate: a DEBUG build on your own iPhone 17 Pro Max / iPad Pro 13-inch simulators,
`xcrun simctl status_bar <udid> override --time 9:41 --batteryState discharging --batteryLevel 100
--cellularBars 4 --wifiBars 3 --dataNetwork wifi` (**discharging**, not `charged`: `charged` draws
the green battery with a lightning bolt, which is what Sound It Out's set shipped with), then launch with the debug hooks (README "Debug hooks"):
`LUDUS_MUTE=1 LUDUS_NO_ONBOARD=1` plus e.g. `LUDUS_WORLD=Math`, `LUDUS_GAME=<id>
LUDUS_AUTOPLAY=1 LUDUS_START_LEVEL=n LUDUS_SEED=1`, `LUDUS_SCREEN=album LUDUS_ALBUM=half
LUDUS_ALBUM_PAGE=<page>`, and `xcrun simctl io <udid> screenshot --mask ignored <file>`.

**No Dynamic Island.** Real device screenshots never show it. `--mask black` paints the island
and the rounded corners on; `--mask ignored` saves the raw framebuffer without them. Even so,
SpringBoard often draws the black pill into the framebuffer for a moment (five of the six first
iPhone shots had it, and a burst of game frames showed it in about a third of them), so take a burst
(e.g. 12 frames 0.3 s apart for the games, 3 for the still screens) and keep a frame whose top
centre is not a black pill. The iPad has no island; check it has no rounded corners either.
Then redraw each PNG onto an opaque RGB context (no alpha) before uploading.

---

## 9. Archive and upload

The Release archive and an exported `.ipa` for 1.0.0 (1) were built on 2026-12-30:

- Archive: `ludus-ios/build/Ludus.xcarchive`, copied to
  `~/Library/Developer/Xcode/Archives/2026-12-30/Ludus 1.0.0 (1).xcarchive` (Organizer sees it).
- Export: `ludus-ios/build/export/Ludus.ipa` (`ExportOptions.plist`: app-store-connect,
  destination export).

**Upload once the record exists** (from `ludus-ios/`):

```sh
xcodebuild -exportArchive \
  -archivePath build/Ludus.xcarchive \
  -exportOptionsPlist ExportOptions-upload.plist \
  -exportPath build/upload \
  -allowProvisioningUpdates
```

`ExportOptions-upload.plist` is `ExportOptions.plist` with `destination` = `upload`, which
sends the build straight to App Store Connect (cloud-managed distribution signing; no local
distribution certificate needed). Alternatives: Organizer → Ludus 1.0.0 (1) → Distribute App
→ App Store Connect → Upload, or drag `build/export/Ludus.ipa` into Transporter.

To rebuild from scratch:

```sh
cd ludus-ios && xcodegen generate
xcodebuild -project Ludus.xcodeproj -scheme Ludus -configuration Release \
  -destination 'generic/platform=iOS' -archivePath build/Ludus.xcarchive \
  -allowProvisioningUpdates archive
xcodebuild -exportArchive -archivePath build/Ludus.xcarchive \
  -exportOptionsPlist ExportOptions.plist -exportPath build/export -allowProvisioningUpdates
```

Every upload needs a higher build number: bump `CURRENT_PROJECT_VERSION` in `project.yml`
and re-run `xcodegen generate` before archiving again.

### After the upload

1. Wait for the build to finish processing (10–30 minutes; an email arrives).
2. **TestFlight** (optional, recommended): TestFlight tab → the build → answer the export
   compliance prompt if shown (it shouldn't be) → add yourself to **Internal Testing** and
   install it on a real iPhone and iPad. Play a game per world with sound on.
3. **App Store** tab → iOS App 1.0 → **Build** → **+** → choose 1.0.0 (1).
4. Check every section has a green tick (screenshots, App Privacy, age rating, pricing).
5. **Add for Review** → **Submit for Review**. First reviews usually land in 24–48 hours.

| Build | Date | Outcome |
| --- | --- | --- |
| 1.0.0 (1) | archived 2026-12-30 | Waiting for the App Store Connect record; not uploaded |

Before 1.0.0 (1) was archived, `xcodebuild test -scheme Ludus` (LudusUITests) ran on an iPhone 17 Pro
Max / iOS 27.3 simulator: 18 tests, 17 passed, 1 skipped (`OrientationTests.testRotateMidPlay`
needs `LUDUS_GAME`; it is a capture probe), 0 failures.
