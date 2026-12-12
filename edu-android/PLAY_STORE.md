# Google Play release — The Timpson Lyceum (Android)

The Play counterpart to `../edu-ios/APP_STORE.md`. Everything here is ready to
paste. Nothing in here has been submitted: there is no Play developer account yet
(one-time $25; Google verifies identity, which can take a few days).

## What is ready

| Thing | Where |
| --- | --- |
| Signed upload bundle | `./gradlew bundleRelease` → `app/build/outputs/bundle/release/app-release.aab` |
| Upload key | `~/.android-keys/lyceum-upload.jks` + `.properties` (password inside). **Not in git.** Back both files up somewhere safe (a password manager). |
| Phone screenshots (8, 1080×2160, dark, same order as the iOS set) | `store-screenshots/phone-*.png` (git-ignored, like the iOS set) |
| App icon 512×512 | `store-screenshots/icon-512.png` |
| Feature graphic 1024×500 | `store-screenshots/feature-1024x500.png` |
| Privacy policy | `https://timpson-lyceum.vercel.app/privacy` — already covers the apps |

To regenerate the screenshots: debug build on the `Lyceum_A` AVD (headless), dark
mode (`adb shell cmd uimode night yes`), signed into the review account, then open
each screen with `lyceum://` links (courses, a course scrolled to its lectures,
Grammar Lesson 11's notes, drills, a drill's setup, a review card, dashboard,
achievements) and crop 96 px off the top and 144 off the bottom of each
1080×2400 capture. Tablet screenshots are optional on Play; the app runs full
width on tablets, as iOS does on iPad.

The release build is checked: signed (`jarsigner -verify`), and 12,000 random
taps and swipes (`adb shell monkey`, network off) with no crash or ANR.

**Every new upload needs a higher `versionCode`** in `app/build.gradle.kts`
(1 → 2 → 3 …). `versionName` follows the iOS marketing version (now 1.1.0).

## Signing: let Google hold the real key

On the first upload, accept **Play App Signing** (the default). Google keeps the
key that signs what users install; ours only signs uploads. If the upload key is
ever lost it can be reset from the Play Console, which is why it can live on this
Mac only — but back it up anyway.

## Before the first production release: the closed test

A new personal developer account must run a **closed test with at least 12
testers, opted in, for 14 days in a row** before Play will allow a production
release. Create a Closed testing track, upload the bundle there, add the testers'
Google accounts (an email list or a Google Group), and share the opt-in link.
Students in the live classes are the obvious testers. After 14 days, apply for
production access from the Console's dashboard.

## Store listing

- **App name** (30 max): `The Timpson Lyceum`
- **Short description** (80 max): `Full courses in math, physics, logic & philosophy. Lectures, quizzes, review.` (77)
- **Full description** (4000 max): the App Store description in
  `../edu-ios/APP_STORE.md` §2 works as-is. Nothing in it is Apple-specific.
- **Category:** Education. **Tags:** Education, Mathematics, Physics.
- **Contact email:** required and shown publicly — use the support address.
- **Website:** `https://timpson-lyceum.vercel.app`
- **Privacy policy URL:** `https://timpson-lyceum.vercel.app/privacy`

## App content (the Policy section of the Console)

- **Privacy policy:** the URL above.
- **Ads:** No.
- **App access:** "All or some functionality is restricted." Most of the app works
  signed out (courses, lectures, notes, quizzes, drills); Review and saved
  progress need an account. Give the review account:
  ```
  appreview@timpsonlyceum.com
  LyceumReview2026!
  ```
  Instructions: _Open the Progress tab and sign in. The account has a streak,
  badges, review cards due, and watched lectures. Account deletion is under
  Progress → Settings (the gear) → Delete account._
  Re-seed it from `edu-web` with `npx tsx scripts/seed-review-account.ts --reset`.
- **Content rating (IARC questionnaire):** category _Reference, News, or
  Educational_. Answer No to violence, sex, language, drugs, gambling, purchases.
  User interaction: the app shows a public leaderboard of chosen handles (Hall of
  Scholars); lecture comments are off in the app. Expected: Everyone / PEGI 3.
- **Target audience:** 13–17 and 18+. Not designed for children, so the Families
  Policy does not apply.
- **News app:** No. **Government app:** No. **Financial features:** None.
  **Health:** None.
- **Data safety:** see below.

## Data safety

Matches the iOS App Privacy answers (`../edu-ios/APP_STORE.md` §4) and the
`/privacy` page. All data is encrypted in transit (HTTPS only), the user can
request deletion (in-app, Settings → Delete account), and nothing is shared with
third parties or used for ads.

| Data type | Collected | Shared | Purpose | Optional |
| --- | --- | --- | --- | --- |
| Personal info → Email address | Yes | No | Account management | No (for an account) |
| Personal info → Name | Yes | No | Account management | Yes |
| Personal info → User IDs | Yes | No | Account management, App functionality | No |
| App activity → App interactions | Yes | No | App functionality (watch progress, quiz/drill attempts, reviews, streak) | No |
| App activity → Other user-generated content | Yes | No | App functionality (homework links a registered student submits) | Yes |

**Account deletion URL — needs a decision.** Play asks for a web page where someone
can request deletion *without* the app. `https://timpson-lyceum.vercel.app/support`
explains the in-app path (Progress → Settings → Delete account) but offers no
web-only route. Either add a line there such as "or email us from the address on
your account and we'll delete it", or add a delete button to the website's account
page, then give Play that URL.

## Release checks

Before each upload: `./gradlew bundleRelease`, then
`jarsigner -verify app/build/outputs/bundle/release/app-release.aab` should print
`jar verified.` The app uses only INTERNET and ACCESS_NETWORK_STATE, targets SDK
35, allows cleartext only to the emulator's dev-server address, and does not back
up the encrypted sign-in token.
