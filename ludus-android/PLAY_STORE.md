# Google Play release — Ludus (Android)

The Play counterpart to the iOS app (`../ludus-ios/README.md`; Ludus has no separate App Store
listing file yet). Everything here is ready to paste. Nothing in here has been submitted: there is
no Play developer account yet (one-time $25; Google verifies identity, which can take a few days).

## What is ready

| Thing | Where |
| --- | --- |
| Signed upload bundle | `./gradlew bundleRelease` → `app/build/outputs/bundle/release/app-release.aab` |
| Signed APK (sideload / testing) | `./gradlew assembleRelease` → `app/build/outputs/apk/release/app-release.apk` |
| Upload key | `~/.android-keys/ludus-upload.jks` + `ludus-upload.properties` (password inside). **Not in git.** Back both files up somewhere safe (a password manager). |
| App icon 512×512 | resize `../ludus-ios/Resources/Assets.xcassets/AppIcon.appiconset/AppIcon.png` (1024²) |
| Screenshots / feature graphic | not made yet — see "Screenshots" below |
| Privacy policy | needed by Play for a kids' app: a short page saying the app collects nothing (see Data safety) |

The release build is checked: signed with the upload key (`apksigner verify` → `CN=Ludus,
O=The Timpson Lyceum, C=US`), target SDK 35, and the only permission is VIBRATE (no INTERNET:
the app never talks to a network).

**Every new upload needs a higher `versionCode`** in `app/build.gradle.kts` (1 → 2 → 3 …).
`versionName` follows the iOS marketing version (now 0.1.0, `ludus-ios/project.yml`).

## Signing: let Google hold the real key

The upload key was made the same way as the Lyceum's and Sound It Out's (RSA 4096, PKCS12,
valid ~27 years, alias `ludus-upload`); `app/build.gradle.kts` reads
`~/.android-keys/ludus-upload.properties` and signs release builds with it. Without that file,
release builds come out unsigned (and Play would refuse them).

On the first upload, accept **Play App Signing** (the default). Google keeps the key that signs
what users install; ours only signs uploads. If the upload key is ever lost it can be reset from
the Play Console, which is why it can live on this Mac only — but back it up anyway.

## Before the first production release: the closed test

A new personal developer account must run a **closed test with at least 12 testers, opted in, for
14 days in a row** before Play will allow a production release. Create a Closed testing track,
upload the bundle, add the testers' Google accounts (an email list or a Google Group) and share the
opt-in link. Internal testing (up to 100 testers, no review, no 14-day rule) is the quickest way to
get it onto a real phone in the meantime.

## Store listing

- **App name** (30 max): `Ludus`
- **Short description** (80 max): `A Roman arcade of 40 learning games for ages 7–12. No ads, nothing collected.` (78)
- **Full description** (4000 max):

  > Ludus is a painted Roman province full of games. Eight worlds — the Temple (math), the
  > Lighthouse (geography), the Library (language arts), the Colosseum (logic), Vesuvius
  > (science), the Forum (history), the Market (money) and the Theatre (music) — hold five games
  > each: forty in all, pitched so a 7-year-old can start every one and a sharp 12-year-old still
  > finds the top hard.
  >
  > Every game climbs by levels and wins bronze, silver and gold laurels. Coins earned in play buy
  > picture cards for the Album — cards with a real fact and a question that turns them gold — and
  > each world's room fills up as its page is collected. Grown-ups can add real-world prizes a
  > child saves up for, behind a PIN.
  >
  > Several children can share one device, each with their own seal, coins, laurels and album.
  > Everything is drawn in the app; every sound is made by it. No ads, no in-app purchases, no
  > accounts, no internet connection needed, and nothing about your child is collected or leaves
  > the device.
- **Category:** Games → **Educational** (Play has no separate "Kids" category; the kids' placement
  comes from the target audience below — Play's counterpart of the App Store's Kids category). **Tags:** Educational, Kids, Puzzle.
- **Contact email:** required, and shown publicly — use a support address.
- **Privacy policy URL:** the hosted privacy page.

## App content (the Policy section of the Console)

- **Ads:** No, the app contains no ads.
- **In-app purchases:** none. The coins are pretend money earned in play; nothing is sold.
- **App access:** "All functionality is available without special access." In the instructions
  box: _The Prizes board's grown-up mode sits behind a 4-digit PIN that the grown-up sets on first
  use (a 3-second hold, then "I'm a grown-up")._
- **Content rating (IARC questionnaire):** category _Game_; answer No to everything (violence,
  sex, language, drugs, gambling — the coins are not money and can't be bought —, user interaction,
  sharing location, purchases). Expected result: Everyone / PEGI 3.
- **Target audience and content:** ages **6–8** and **9–12**. This puts the app under the
  **Families Policy**, which it already meets: no ads, no analytics or third-party SDKs, no
  network, no data collected, no links out of the app.
- **Appeal to children:** Yes (it's for them).
- **Data safety:** "Does your app collect or share any of the required user data types?" → **No**.
  Players' names and progress are stored on the device only. Encryption in transit: n/a — no
  network. Deletion: n/a (uninstalling removes everything).
- **Government / financial / health / news apps:** No to all.
- **Advertising ID:** the app does not use it.

## Screenshots

Play wants 2–8 phone screenshots (and tablet ones to be featured on tablets), plus a 1024×500
feature graphic. To make them: debug build on a Pixel 7 AVD (headless), and open each screen with
the `LUDUS_*` debug extras described in `../ludus-ios/README.md` — e.g. the home map, a world page
(`LUDUS_WORLD=Math`), a game mid-play (`LUDUS_GAME=ballista LUDUS_AUTOPLAY=1`), the Album
(`LUDUS_SCREEN=album LUDUS_ALBUM=half`), Prizes (`LUDUS_PRIZES_DEMO=1`) — then crop off the
status and gesture bars. The side-by-side review set in `.parity/docs/ludus/` shows every screen.

## Not verified (no real Android device)

Audible sound, haptics, and how dragging feels on real glass. Everything else is checked on
emulators against the iOS app.
