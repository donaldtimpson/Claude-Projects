# Ludus — Google Play runbook (first release, 1.0.0 (1))

Written for someone who has never used Google Play. Do the parts in order. Everything to type or
paste is here. The Android counterpart of `../ludus-ios/APP_STORE.md`, with the same decisions:
**educational first**, Kids audience **9–12**, **no data collected**.

| Fact | Value |
| --- | --- |
| Package name (applicationId) | `com.timpsonlyceum.ludus` (permanent: it can never change once uploaded) |
| Version | `versionName 1.0.0`, `versionCode 1` (`app/build.gradle.kts`) |
| Target / min SDK | target **36** (Android 16, what Play requires of new apps), min 26 (Android 8.0) |
| Devices | phones (portrait), tablets and foldables (every orientation, any window size) |
| Store name | `Ludus: Learning Games for Kids` (home-screen name stays `Ludus`) |
| Privacy policy | `https://timpson-lyceum.vercel.app/apps/ludus/privacy` |
| Website / support | `https://timpson-lyceum.vercel.app/apps/ludus` |
| Upload bundle | `app/build/outputs/bundle/release/app-release.aab` (signed with the upload key) |
| Upload key | `~/.android-keys/ludus-upload.jks` + `ludus-upload.properties` (**not in git**; back both up) |
| Upload key SHA-256 | `2E:98:B8:18:3C:AF:7C:D4:06:7F:2E:7D:E5:66:DE:C1:94:BF:A2:33:F0:B8:4C:22:FA:DC:FC:45:68:49:1B:9F` |
| Store art | `store-screenshots/` (gitignored; recipes in §9) |

(The old `/jr/ludus` URLs redirect to `/apps/ludus`; use the `/apps` ones everywhere. Open both
in a browser before submitting.)

**How long it takes, start to finish:** account and identity checks, a few days; app setup, an
evening; then the **closed test, 14 days minimum**; then Google's production-access review (up to
about 7 days); then the release review (usually hours to a few days). Plan on about a month.

---

## 1. The developer account (once)

Sources: [Get started with Play Console](https://support.google.com/googleplay/android-developer/answer/6112435),
[Account details and verification](https://support.google.com/googleplay/android-developer/answer/13628312),
[Device verification](https://support.google.com/googleplay/android-developer/answer/14316361),
[Testing requirements for new personal accounts](https://support.google.com/googleplay/android-developer/answer/14151465).

1. Go to <https://play.google.com/console/signup> signed in with the Google account that should
   own Ludus for good (it can't be moved to another account cheaply later). You must be 18+.
2. **Account type: Personal.** Same as the Apple account (Individual). An **Organization**
   account needs a registered business with a **D-U-N-S number** from Dun & Bradstreet, and shows a
   business phone and address publicly. A personal account shows your **legal name, country and
   developer email** on the store page (your home address only if you ever sell something; Ludus
   doesn't). The trade-off: personal accounts must do the device check and the closed test below.
3. **Pay the one-time US$25 fee** (Visa, Mastercard, Amex or Discover; no prepaid cards).
4. **Verify your identity.** Google takes the legal name and address from the Google payments
   profile created in step 3 and may ask for a **government photo ID** (and a card in the same
   name). The contact email, contact phone and developer email are each checked with a one-time
   code. If the ID check fails Google keeps the fee, so make the names match your ID exactly.
   Approval usually takes a few days; an email arrives.
5. **Developer name** (shown under the app title): your choice, e.g. `Donald Timpson` or
   `The Timpson Lyceum`. The legal name shows on the developer page either way.
6. **Prove you have an Android device.** New personal accounts must sign in to the **Play Console
   mobile app** on a real, non-rooted Android phone or tablet running **Android 10 or later**, with
   the same Google account, and tap through the check (under a minute). The task sits on the Play
   Console Home page and blocks publishing until done. **You own no Android device**, so borrow
   one for ten minutes (a family member's, a friend's, or a cheap Android 10+ phone): add your
   Google account, install *Google Play Console* from the Play Store, complete the task, then
   remove your account from the device. The same device can verify several accounts; an emulator
   won't do.
7. **Closed testing before production** (new personal accounts only): at least **12 testers
   opted in continuously for 14 days** on a closed track (§6). If a tester leaves and rejoins,
   their 14 days start again. Only then does the Dashboard's **Apply for production** button work.

---

## 2. Create the app

Play Console → **Home** → **Create app**:

| Field | Answer |
| --- | --- |
| App name | `Ludus: Learning Games for Kids` |
| Default language | English (United States) – en-US |
| App or game | **App** |
| Free or paid | **Free** (can't be changed to paid later; that's fine) |
| Declarations | tick Developer Program Policies and US export laws |

Why **App** and not Game: it mirrors the iOS choice of **Education** as primary category (§3). Every
one of the 40 games teaches a school subject, and Education is where parents look. Kids placement
does not come from the category; it comes from the target audience (§4.4).

The new app opens on its **Dashboard**, which lists every setup task. Work down it; the sections
below are in the same order.

---

## 3. Store settings and store listing

**Grow users → Store presence → Store settings**
- **App category:** Education. **Tags:** pick up to five that fit, e.g. Educational games,
  Kids, Math, Geography, Language learning (only if offered; the list is Google's).
- **Store listing contact details:** email (**shown publicly**; required), website
  `https://timpson-lyceum.vercel.app/apps/ludus`, phone optional (leave blank).

**Grow users → Store presence → Main store listing** — paste these. Character counts are checked
(Play counts each character, `½` and `•` as one).

**App name** (30 max) — 30
```
Ludus: Learning Games for Kids
```
"for Kids" in the title is allowed here because it describes who the app is for; Play forbids
promotional words (best, #1, free, new) in the title and icon, which this has none of.

**Short description** (80 max) — 80
```
40 learning games a teacher made for his own kids: math, reading, maps, science.
```

**Full description** (4000 max) — 3035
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
• The Market (money and life skills): pay exactly with coins, give change at the fig stall, set the clock tower, measure with Ursa's cups, shop smart on market day.
• The Theatre (music): sing Echo's tune back on the crystals, drum for the rowers, conduct Maestro Mouse's band.

Fair, gentle rewards:
• Every game pays the same silver for the same effort, and laurels earn gold.
• Silver buys picture-fact cards for a collectible album, eight pages of history, science and more. A new card turns gold when your child answers its question, and dull cards come back for a quick review.
• No packs, no random prizes, no timers that punish. Every miss shows the right answer.

Made for families:
• Several children can share one device, each with their own seal and progress.
• Two players can race head to head on one tablet in Duel in the Arena.
• Grown-ups can write real-world prizes ("pick tonight's dinner") for children to save up for. That area is protected by a grown-up PIN.
• Relaxed timing, support for Android's "Remove animations" setting, and right/wrong never shown by colour alone.
• Phones play upright; tablets and foldables play either way up, with layouts made for the wider screen.

Private by design: Ludus has no network connection at all. No accounts, no ads, no in-app purchases, no analytics and no third-party code. It shows no permission prompts (its only permission is vibration, for gentle taps). Nothing is collected and nothing leaves your device.
```
(The iOS text with three Android changes: "one iPad" → "one tablet", Reduce Motion → Android's
"Remove animations" (the app honours it), and the permissions line, because Android lists
vibration as a permission. Real-world coins became "coins": the Market uses Roman-style coins.)

**Graphics** (files in `store-screenshots/`, all opaque PNGs):

| Slot | File | Size |
| --- | --- | --- |
| App icon | `icon-512.png` | 512 × 512 (from the iOS 1024 icon; no transparency) |
| Feature graphic | `feature-graphic-1024x500.png` | 1024 × 500, no alpha (required) |
| Phone screenshots | `phone/1-…6-….png` | 1080 × 1920 (9:16), six, in this order |
| 7-inch tablet screenshots | `tablet-7/1-…6-….png` | 1080 × 1920 (9:16, upright), six |
| 10-inch tablet screenshots | `tablet-10/1-…6-….png` | 2560 × 1440 (16:9, sideways), six |

The six, same as the iOS set: 1 home map with the Temple card · 2 Polyphemus Is Hungry ·
3 Pigeon Post · 4 Circus Maximus · 5 the Album (Lighthouse page) · 6 a finished villa room (Temple).
They meet Play's bar for promotion formats (at least four, 9:16 or 16:9, 1080 px+). The tablet
sets are optional but worth it here: many children play on family tablets, and without tablet
shots the listing on a tablet falls back to phone screenshots and is less likely to be featured.
Spec: [Preview assets](https://support.google.com/googleplay/android-developer/answer/9866151).
No video is needed.

---

## 4. App content (Policy → App content)

Every item must show **Completed**. Families-specific items are marked ★.

### 4.1 Privacy policy
`https://timpson-lyceum.vercel.app/apps/ludus/privacy` — required for any app whose audience
includes children.

### 4.2 Ads
**No, my app does not contain ads.** (True: no ad SDK, no network.)

### 4.3 App access
**All functionality is available without any access restrictions.** There is no account or
login. The grown-up prize mode is behind a PIN that whoever opens it chooses on the spot, so a
reviewer needs no credentials. (If the form asks anyway, add this note: *The Prizes board's
grown-up mode: hold the "Grown-ups" button for 3 seconds, tap "I'm a grown-up — choose a PIN",
and choose any 4 digits.*)

### 4.4 ★ Target audience and content
Source: [Target audience and content](https://support.google.com/googleplay/android-developer/answer/9867159).
- **Target age groups:** tick **Ages 9–12** only. Play's bands are 5 and under, 6–8, 9–12, 13–15,
  16–17, 18+. This mirrors the iOS Kids band (9–11); the games start gently enough for a younger
  child, so a 7-year-old still gets plenty, but the band you choose is about who it's designed for.
  (Adding 6–8 is allowed later if you want the younger band too; see "Decisions".)
- **Store presence / appeal to children:** answer that the app **is designed for children** (the
  store listing and art are for them).
- Choosing a child age group puts Ludus under the **Families policy** (next item). Play then shows a
  checklist; tick that you've read it.

### 4.5 ★ Families policy (what Ludus commits to)
Source: [Google Play Families Policies](https://support.google.com/googleplay/android-developer/answer/9893335).
"Designed for Families" was the old opt-in program; since 2020 its commitments live in the
**Families policy**, which applies automatically to any app whose target audience includes children.
Ludus meets each one, and must keep meeting them in every update:

| Requirement | Ludus |
| --- | --- |
| Content appropriate for children | Yes (rated Everyone, §4.6) |
| Ads only from Families self-certified ad SDKs | No ads at all |
| No collection of device identifiers, Advertising ID, location or personal info from children; COPPA/GDPR compliant | No network, collects nothing; no `AD_ID` permission |
| Only Families-approved SDKs | No third-party SDKs: AndroidX, Jetpack Compose and Kotlin libraries only (no analytics, crash reporting, ads, Firebase or Play services) |
| No augmented-reality, no location, no misleading or interstitial ads, no links that leave the app without a grown-up gate | None of these; no links out at all |
| Accurate Data safety and privacy policy | §4.7 and the hosted policy |
| Purchases / payments | None (coins are earned in play and can't be bought) |
| Permissions | Only `VIBRATE` (install-time, no prompt) |

**Teacher Approved** ([source](https://support.google.com/googleplay/android-developer/answer/10075896)):
there is **nothing to apply for**. Families-policy apps that meet the review bar are submitted to the
program automatically after release; teachers and specialists rate design, appeal, enrichment and
age-appropriateness. If chosen, the app gets the Teacher Approved badge and can appear in the Kids
tab. Status shows under **Policy and programs → Teacher approved**. Ludus is a good fit (no ads,
no purchases, no social features, not classroom-only), but selection is Google's call and isn't
guaranteed or quick.

### 4.6 ★ Content rating (IARC questionnaire)
Source: [Content ratings](https://support.google.com/googleplay/android-developer/answer/9898843).
- Email: your contact email. **Category: Game** (the questions about game content fit best).
- Answer **No** to every content question: violence (pots smashed by a toy ballista and fruit
  sliced in Times Table Ninja aren't violence against characters), blood, fear/horror, sexuality,
  nudity, crude humour, language, drugs/alcohol/tobacco, gambling or simulated gambling (album
  cards are three face-up cards at fixed prices: no packs, no odds, no real money).
- **Interactive elements:** users interact or exchange content: **No**; shares location: **No**;
  digital purchases: **No**; unrestricted internet: **No**.
- Expected: **Everyone** (ESRB), **PEGI 3**, **USK 0**, and equivalents elsewhere. Apply the rating.

### 4.7 ★ Data safety
Source: [Data safety section](https://support.google.com/googleplay/android-developer/answer/10787469).
- **Does your app collect or share any of the required user data types?** → **No.**
  That ends the form; the listing shows **"No data collected"** and **"No data shared with third
  parties"**.
- Why that's accurate: the app has no network code and no INTERNET permission, so nothing can leave
  the device. Player names (or animals), progress, album, prizes and the grown-up PIN are stored in
  the app's private on-device storage and deleted on uninstall. Google defines "collect" as
  "transmitting data from your app off a user's device"; data "only processed locally on the
  user's device" needn't be disclosed.
  (Android's own device backup can copy app data into the user's Google account; that's the
  user's backup under their control, not collection by Ludus.)

### 4.8 Everything else on the App content page
- **Advertising ID:** No, the app doesn't use it.
- **Government apps:** No. **Financial features:** none. **Health:** none. **News app:** No.
- **Content declarations / other prompts:** answer no for anything about accounts, user-generated
  content, social features, or location.

---

## 5. Upload the bundle (with Play App Signing)

Source: [Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756).

The bundle is already built and signed with the **upload key**. Google re-signs what users get with
an **app signing key** that Google creates and keeps (Play App Signing, mandatory for new apps).
If the upload key is ever lost, Play support can reset it; the app signing key is never lost.

Rebuild it (any time) from `ludus-android/`:
```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ANDROID_HOME=$HOME/Library/Android/sdk
./gradlew testDebugUnitTest bundleRelease
"$JAVA_HOME/bin/jarsigner" -verify app/build/outputs/bundle/release/app-release.aab   # "jar verified."
```
**Every upload needs a higher `versionCode`** in `app/build.gradle.kts` (1 → 2 → 3 …); the
`versionName` follows the iOS marketing version. A rejected or abandoned upload still uses up its
versionCode.

The first upload happens on the closed testing track (§6): **Test and release → Testing → Closed
testing → Create track** (or use the default "Closed testing – Alpha") → **Create new release**:
1. Play App Signing: **Use Google-generated key** (the default; just continue).
2. Drag in `app-release.aab`. Play reads package, version and target SDK from it; it should say
   `1 (1.0.0)`, target SDK 36, no warnings about permissions. (The R8 mapping file for readable crash
   reports is inside the bundle; no extra upload.)
3. **Release name:** `1.0.0 (1)`. **Release notes** (500 max) — 102:
   ```
   <en-US>
   First release: 40 learning games across eight worlds, made by a teacher for his own kids. All offline.
   </en-US>
   ```
4. **Next** → review warnings → **Save**, then send for review from **Publishing overview**.

---

## 6. Closed test: 12 testers for 14 days

Source: [Testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465),
[Set up testing](https://support.google.com/googleplay/android-developer/answer/9845334).

**For a kids app the testers are parents.** Each tester is a grown-up with a Google account who
installs Ludus on their own Android phone or tablet and lets their children play it. A child's
supervised (Family Link) account can't be a tester; the parent's account is.

1. **Testers tab** of the closed track: create an email list (e.g. "Ludus families") with at
   least **12** Gmail/Google addresses. Aim for 15–20 so a drop-out doesn't reset the count.
   Countries: at least United States (add any country where testers live).
2. **Feedback URL or email:** your email.
3. Send the release for review (first review can take a few days). Once it's live on the track,
   copy the **opt-in link** from the Testers tab and send it to each parent with this:
   > Thanks for helping! On your Android phone or tablet, open this link signed in with the Google
   > account I invited, tap "Become a tester", then install Ludus from the Play Store link on that
   > page. Please keep it installed and stay opted in for at least 14 days, let your kids play
   > (ages 7–12), and tell me anything that breaks or confuses them.
4. The **14 days** count from when 12 testers are opted in at the same time, continuously.
   Dashboard shows progress. Testers should also actually open the app: Google asks about
   engagement when you apply.
5. Fix anything they find by uploading a new bundle (higher versionCode) to the same track; the
   test continues.
6. Meanwhile you can also use **Internal testing** (up to 100 testers, no review wait) for quick
   checks, but internal testing doesn't count toward the 14 days.

You have no Android device: test sessions on your behalf are the emulator checks below plus the
parents' reports. Ask one tester to check sound and vibration on a real device in the first days.

---

## 7. Apply for production, then release

1. After 14 days: **Dashboard → Apply for production**. Three groups of questions: about the closed
   test (how you recruited testers, how engaged they were, what feedback you got and what you
   changed), about the app (who it's for: children 9–12, made by a teacher; what it does), and about
   production readiness. Answer plainly; mention the families who tested. Google usually replies
   within **7 days**.
2. Once granted: **Test and release → Production → Create new release** → **Add from library** (the
   tested bundle) → release notes as §5 → **Countries/regions:** add all (or start with the US).
3. **Managed publishing** (Publishing overview) lets you choose the moment it goes live after
   approval; off means it publishes as soon as it's approved.
4. Send for review. Families apps get a closer look; first reviews take from hours to about a week.

---

## 8. What was checked before 1.0.0 (2026-12-30)

- **Target API 36.** `compileSdk`/`targetSdk` 36, AGP 8.10.1 (Gradle 8.11.1, Kotlin 2.0.21
  unchanged; no library changes needed). Android 16 changes handled:
  - *Large screens ignore orientation/resizability limits (sw ≥ 600 dp).* Ludus already turned
    freely on tablets and lays out every screen from the window's size (`kit/LudusStage.kt`), so a
    tablet or unfolded foldable in any orientation or split window gets a proper layout. The
    portrait lock for phones is now re-applied on every configuration change (a fold to the outer
    screen locks portrait again). Phones (sw < 600 dp) keep portrait; checked by rotating an API 36
    phone: the app stays upright.
  - *Predictive back* (default at target 36; `enableOnBackInvokedCallback="true"` stated in the
    manifest). All back handling is Compose `BackHandler`; nothing uses `onBackPressed` or
    `KEYCODE_BACK`. Checked with back gestures: a game pauses, Leave → world page → map → the
    system's back-to-home.
  - *Edge-to-edge* (enforced since 35, no opt-out at 36): `enableEdgeToEdge()` and inset-aware
    screens already; checked on phone and tablet.
- **Checked on API 36 emulators** (release build for the flows below, debug hooks for the
  per-world sweep): Pixel 9 phone and Pixel Tablet (10.95") in both orientations, Nexus 7 (7") for
  screenshots. Home map, a world page, one game per world (Ballista, Polyphemus, Pigeon Post,
  Where's Leo, Seesaw, Circus Maximus, Fig Stall, Maestro Mouse), the Album, a villa room, Prizes and
  the grown-up PIN gate.
- **R8 on** for release (minify + resource shrink). `adb shell monkey`, release build: 18,000
  events on the phone and 18,000 on the tablet (with rotations): **0 crashes, 0 ANRs**.
- **Release safety.** Every `LUDUS_*` hook goes through `LudusDebug`, which reads intent extras only
  `if (BuildConfig.DEBUG)` and returns null otherwise (freeze, zoom, self-checks, PACE, demo data);
  release builds also log nothing. Five hook names survive as inert string constants in the release
  dex; none can be switched on.
- **Merged release manifest:** the only permission is `android.permission.VIBRATE`. No INTERNET.
  androidx.core's `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` is removed (`tools:node="remove"`; the
  app never uses that shim). Dependencies: AndroidX/Compose/Kotlin only.
- **16 KB pages:** the one native library (`libandroidx.graphics.path.so`, from Compose) is 16 KB
  aligned (Play requires it for target 35+).
- **Signature:** `jarsigner -verify` → jar verified; signer `CN=Ludus, O=The Timpson Lyceum, C=US`.
- `./gradlew testDebugUnitTest`: 11 tests, 0 failures.

**Not verified (no real device):** audible sound and text-to-speech voice quality, vibration, and
how dragging feels on glass. Ask the closed-test parents.

---

## 9. Regenerating the store art

Debug build (`./gradlew assembleDebug`, install `app/build/outputs/apk/debug/app-debug.apk`) on
your own API 36 emulators. Launch with intent extras (the `LUDUS_*` hooks, debug builds only):
```sh
adb shell am start -n com.timpsonlyceum.ludus/.MainActivity --es LUDUS_MUTE 1 --es LUDUS_NO_ONBOARD 1 …
```
Clear data first (`adb shell pm clear com.timpsonlyceum.ludus`) for each shot. Recipes:
1. `LUDUS_DEMO_LAURELS 1 LUDUS_DEMO_PROGRESS 1 LUDUS_GRANT 186 LUDUS_ALBUM half`, wait 16 s, tap the
   Temple seal, wait 7 s.
2–4. `LUDUS_AUTOPLAY 1 LUDUS_SEED 1 LUDUS_START_LEVEL 3 LUDUS_PLAYS 3 LUDUS_BOT 0.95
   LUDUS_GAME polyphemus|pigeonPost|chariot`, wait 13–14 s.
5. `LUDUS_SCREEN album LUDUS_ALBUM half LUDUS_GRANT 186 LUDUS_ALBUM_PAGE harbor`.
6. `LUDUS_SCREEN album LUDUS_ALBUM full LUDUS_ALBUM_PAGE counting LUDUS_GRANT 186`.

Screen shapes (Play wants 9:16 or 16:9; native emulator screens aren't):
- Phone: Pixel 9 AVD with `adb shell wm size 1080x1920`.
- 7-inch: Nexus 7 2013 AVD with `wm size 1080x1920` and `wm density 280` (617 dp wide, still a tablet).
- 10-inch: Pixel Tablet AVD, landscape, `wm size 2560x1440`.

Clean status bar (SystemUI demo mode): `adb shell settings put global sysui_demo_allowed 1`, then
`adb shell am broadcast -a com.android.systemui.demo -e command …` with `enter`; `clock -e hhmm 0941`;
`battery -e level 100 -e plugged false`; `network -e wifi show -e level 4 -e fully true`;
`network -e mobile hide`; `notifications -e visible false`. Games and the Album hide the status bar
themselves. Capture with `adb exec-out screencap -p > shot.png`, then redraw each PNG onto an
opaque RGB canvas (Play rejects screenshots and feature graphics with an alpha channel). Reset with
`wm size reset` / `wm density reset` afterwards.

---

## Decisions for Donald

1. **Borrow an Android 10+ device** for the one-time Play Console app check (§1.6).
2. **Public contact email** (shown on the store page): your Gmail, or a dedicated address.
3. **Developer name:** `Donald Timpson` or `The Timpson Lyceum`.
4. **Twelve-plus parent testers** with Android phones or tablets, willing to stay opted in 14 days.
5. **Age band:** 9–12 only (mirrors iOS), or also 6–8.
