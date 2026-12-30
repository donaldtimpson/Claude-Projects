# Google Play release: The Timpson Lyceum (Android)

The Play counterpart to `../edu-ios/APP_STORE.md`, written for someone who has never
opened Play Console. Work through it top to bottom. Every box you have to fill in
has its answer here, ready to paste.

Nothing has been submitted. There is no Play developer account yet.

**Version 1.2.0 (versionCode 1)**, the same marketing version as iOS 1.2.0, which was
submitted on 2026-12-30. versionCode is Play's internal build number. It starts at 1
because this is the first Play upload.

---

## 0. What is already done (no Play account needed)

| Thing | Where | State |
| --- | --- | --- |
| Signed upload bundle (.aab) | `app/build/outputs/bundle/release/app-release.aab` (about 10 MB) | Built 2026-12-30, targets API 36, signed with the upload key |
| R8 mapping file (for crash reports) | `app/build/outputs/mapping/release/mapping.txt` | Upload it with the bundle (§7) |
| Upload key | `~/.android-keys/lyceum-upload.jks` + `lyceum-upload.properties` (the password is inside). **Not in git.** | **Back both files up** to a password manager or a USB stick now |
| Phone screenshots (8, 1080×2160) | `store-screenshots/phone-*.png` (git-ignored) | Regenerated against the 1.2.0 UI |
| 7-inch tablet screenshots (8, 1080×1920) | `store-screenshots/tablet7-*.png` | Optional on Play |
| 10-inch tablet screenshots (8, 1440×2560) | `store-screenshots/tablet10-*.png` | Optional on Play |
| App icon 512×512 | `store-screenshots/icon-512.png` | Checked |
| Feature graphic 1024×500 | `store-screenshots/feature-1024x500.png` | Checked |
| Privacy policy | `https://timpson-lyceum.vercel.app/privacy` | Live, and already covers the apps |
| Account-deletion page | `https://timpson-lyceum.vercel.app/account/delete` | Live. The 2026-12-30 edit (steps, email route and retention, all shown signed out) must be on `main` and deployed before you fill in Data safety (§5.6) |
| Review account | `appreview@timpsonlyceum.com` / `LyceumReview2026!` | Seeded on production |

`store-screenshots/` lives in the main checkout's `edu-android/` folder.

---

## 1. Before you start: three facts about new personal accounts

These come from Google's help pages, checked 2026-12-30. They are the reason the first
Android release takes weeks, not days.

1. **You must verify a real Android phone.** New personal accounts must "verify that
   they have access to a real Android mobile device" before an app can go on Google
   Play. You install the **Play Console** app on a phone running Android 10 or later
   (not rooted), sign in, and tap **Verify**. It takes under a minute. An emulator
   does not count. **You own no Android phone, so borrow one** (a student's, a
   colleague's, a family member's). It does not have to be yours, you do not keep it,
   and the same phone can verify several accounts.
   Source: [Verify access to an Android mobile device](https://support.google.com/googleplay/android-developer/answer/14316361).

2. **A closed test with 12 testers for 14 days.** Personal accounts created after
   13 November 2023 "must run a closed test for their app with a minimum of 12 testers
   who have been opted in continuously for at least 14 days" before they can apply
   for production. Testers who leave and rejoin do not count toward the 14 days in a
   row. Google then reviews the application, usually within 7 days.
   Source: [App testing requirements for new personal developer accounts](https://support.google.com/googleplay/android-developer/answer/14151465).

3. **Per account, or per app?** The *account* rules (identity check, phone check) are
   done once per account. The *testing* rule is written about "your app", and Google's
   page does not say whether a second app on the same account is exempt. Plan as if
   **every app** (Lyceum, Sound It Out, Ludus) needs its own 12 testers for 14 days.
   You can run them at the same time with the same people. Each app needs its own
   closed track and each tester must opt in to each app.

**Organization accounts skip the testing rule and the phone check**, but they need a
D-U-N-S number for a legal business. Dun & Bradstreet issues it free, but it "can take up
to 30 days". A teacher publishing under his own name is a **personal** account. Choose
organization only if you already have, or want, a registered business (an LLC, say).
Source: [Required information to create a Play Console developer account](https://support.google.com/googleplay/android-developer/answer/13628312).

---

## 2. Create the developer account (once)

1. Go to <https://play.google.com/console/signup> and sign in with the Google account
   that should own the apps. Use a long-lived personal Gmail rather than a school
   account, because the account cannot be transferred easily later.
2. **Account type:** *Yourself* (a personal account). See §1.
3. **Developer name:** `Donald Timpson`. This is shown publicly under the app name on
   Google Play. (`The Timpson Lyceum` also works, but your other apps would then sit
   under the Lyceum name.)
4. **Legal name and address:** these come from your Google payments profile and must
   match your government ID exactly.
5. **Contact email:** the support address (`dt323259@gmail.com`, the same as
   `edu-web/lib/legal.ts`). It is verified with a one-time code.
6. **Phone number:** verified by a code too. It is shown publicly only if you declare
   yourself a trader (EU and UK sales). You sell nothing, so you are not a trader.
7. **Pay the US$25 registration fee.** It is one payment, by credit or debit card in
   your name. Prepaid cards are not accepted.
8. **Identity verification:** Google may ask for a photo of a government ID. It usually
   clears in a day or two but can take longer. You can create the app record while
   you wait.
9. **Device verification:** from the Console's Home page, open *Verify that you have
   access to an Android mobile device*, scan the QR code with the borrowed phone, and
   follow §1.1.

Source: [Get started with Play Console](https://support.google.com/googleplay/android-developer/answer/6112435).

---

## 3. Create the app

Home → **Create app**.

| Field | Answer |
| --- | --- |
| App name | `The Timpson Lyceum` |
| Default language | English (United States) – en-US |
| App or game | **App** |
| Free or paid | **Free**. This cannot be changed to paid later, which is fine. |
| Declarations | Tick both: Developer Program Policies, and US export laws |

The **package name** (`com.timpsonlyceum.lyceum`) is set by the first upload and can
never change.

The app's Dashboard then shows a checklist, *Set up your app*. Sections 4 to 6 below
go through it in order.

---

## 4. Store settings

Grow → Store presence → **Store settings**.

- **App category:** Category **Education**.
- **Tags:** pick up to five. Choose *Education*, *Mathematics*, *Physics*, *Science*,
  and *Philosophy* if offered (the list is Google's, so use the nearest ones).
- **Store listing contact details:**
  - Email: `dt323259@gmail.com` (required, shown publicly)
  - Phone: leave blank
  - Website: `https://timpson-lyceum.vercel.app/apps/lyceum`
- **External marketing:** leave on.

---

## 5. App content (Policy → App content)

Every row on this page must say *Completed* before you can publish anywhere, including
closed testing. Answers follow, in the order the Console lists them. Google adds and
reorders rows now and then. If something appears that is not here, the safe answer for
this app is almost always "No / Not applicable", but read it first.

### 5.1 Privacy policy

`https://timpson-lyceum.vercel.app/privacy`

### 5.2 App access

Choose **All or some functionality in my app is restricted**, then **Add instructions**:

- Name: `Review account`
- Username: `appreview@timpsonlyceum.com`
- Password: `LyceumReview2026!`
- Tick **No other information is required to access my app**? Leave it **unticked**
  and paste this into *Any other information*:

```
Most of the app works without an account: courses, lectures, notes, quizzes and
practice drills all open signed out. Only the daily Review and saved progress
need an account.

To sign in: open the Progress tab and sign in with the account above. It has a
streak, badges, review cards due and watched lectures.

Account deletion: Progress > Settings (the gear, top right) > Delete account.
It asks you to type DELETE, then permanently removes the account.
The same can be done on the web at https://timpson-lyceum.vercel.app/account/delete
```

If the account ever looks empty, re-seed it from `edu-web`:
`npx tsx scripts/seed-review-account.ts --reset`.

### 5.3 Ads

**No, my app does not contain ads.**

### 5.4 Content rating

Start the questionnaire.

- Email: `dt323259@gmail.com`
- Category: **Reference, News, or Educational**
- Answer **No** to every content question: violence, blood, fear, sexuality, nudity,
  language (profanity and crude humour), controlled substances (drugs, alcohol,
  tobacco), gambling and simulated gambling, discrimination.
- **Does the app allow users to interact or exchange content?** **No.** There is no
  chat, no messaging, and lecture comments are off in the app (as on iOS). The only
  public trace of a user is the @handle they pick for the Hall of Scholars
  leaderboard. If you'd rather declare that, answering Yes only adds a "Users
  Interact" note and does not change the rating.
- **Shares user's current location:** No.
- **Allows users to purchase digital goods:** No.
- **Unrestricted internet / web browser:** No. Links to the privacy and support pages
  open in the phone's own browser.
- **Is the app a web browser or search engine?** No.

Expected result: **Everyone / PEGI 3 / USK 0**. That matches iOS 4+.

### 5.5 Target audience and content

- **Target age groups:** tick **13–15**, **16–17** and **18 and over**. Do **not** tick
  any group under 13: the material is high-school and college level, and the privacy
  policy says the app is not for children under thirteen.
- **Could your store listing unintentionally appeal to children?** **No.**
- Because no under-13 group is ticked, the Families Policy does not apply and there is
  no Teacher Approved step.

### 5.6 Data safety

This must match the iOS App Privacy answers (`../edu-ios/APP_STORE.md` §4) and the
`/privacy` page.

**Data collection and security**

| Question | Answer |
| --- | --- |
| Does your app collect or share any of the required user data types? | **Yes** |
| Is all of the user data collected by your app encrypted in transit? | **Yes** (HTTPS only; release builds refuse plain HTTP) |
| Which account creation methods does your app support? | **Username and password** (email + password) |
| Delete account URL | `https://timpson-lyceum.vercel.app/account/delete` |
| Do you provide a way for users to request that some or all of their data is deleted, without requiring them to delete their account? | **No** (deletion is of the whole account) |
| Independent security review | No (leave unticked) |

**Data types.** Tick exactly these five. For every one: **Collected: Yes. Shared: No.
Processed ephemerally: No.**

| Data type | Required or optional | Purposes (tick only these) |
| --- | --- | --- |
| Personal info → **Email address** | Required (for an account) | App functionality, Account management |
| Personal info → **Name** | Optional (display name and @handle) | App functionality, Account management |
| Personal info → **User IDs** | Required | App functionality, Account management |
| App activity → **App interactions** | Required | App functionality (watch progress, quiz and drill scores, review schedule, streak) |
| App activity → **Other user-generated content** | Optional | App functionality (the homework links a registered student turns in, seen only by their teacher) |

Leave every other type unticked: location, financial info, health, messages, photos and
videos, audio, files, calendar, contacts, web browsing, app info and performance (there
is no crash or analytics SDK), and device or other IDs (there is no advertising ID).
Never tick Advertising or marketing, Analytics, Personalization or Fraud prevention as
purposes.

**What the deletion page shows** (Google requires each item): the app name, three
ways to delete (website, in the app, by email), what is deleted, and the one thing
retained: copies in the encrypted nightly database backups, which are deleted after
30 days.

### 5.7 Government apps

**No.**

### 5.8 Financial features

**My app doesn't provide any financial features.**

### 5.9 Health

**My app does not have any health features.** (Leave every health category unticked.)

### 5.10 News apps

**No**, it is not a news app.

### 5.11 Advertising ID

**No**, the app does not use an advertising ID. (The manifest has no `AD_ID`
permission. It asks only for INTERNET and ACCESS_NETWORK_STATE.)

### 5.12 Anything else on the list

Photo and video permissions, foreground services, full-screen intents, exact alarms,
COVID-19 apps, and so on: **not applicable**. The app uses none of those permissions.
If a row asks, the answer is No.

---

## 6. Main store listing

Grow → Store presence → **Main store listing**.

**App name** (30 max, 18 used)

```
The Timpson Lyceum
```

**Short description** (80 max, 77 used)

```
Free courses in math, physics, logic & philosophy: lectures, quizzes, drills.
```

**Full description** (4000 max)

```
The Timpson Lyceum is a free classical curriculum in mathematics, physics, logic, and philosophy — the same courses I teach, in full, with nothing held back for a paid tier.

Fifteen courses and nearly 300 lectures, from Intermediate and College Algebra through Calculus, Linear Algebra, Real Analysis, General Topology, Discrete Math, and Computation Theory; Geometry; University Physics I and II; First-Order Predicate Logic; Beginning Grammar; and full surveys of the History of Philosophy and the History of Rome.

WHAT'S IN IT

Lectures. Every course is a complete lecture series, in order, with chapter markers so you can find the part you need.

Written notes. Most lectures have companion notes with the mathematics properly typeset — the derivations, worked examples, and definitions, in a form you can read instead of scrub through.

Quizzes. Ten questions per lecture, with an explanation on every answer, so you find out whether you actually followed it.

Daily review. Questions you have answered enter a spaced-repetition schedule and come back across all your courses in one daily deck, timed so you meet them again just as they start to fade.

Practice drills. More than sixty drills — grammar, geography, arithmetic, and more — in practice, timed Rapid Fire, and learn modes. These run entirely on your device, so they work with no connection; your scores sync when you're back online.

Progress that follows you. Streaks, badges, and a place in the Hall of Scholars, shared with the website and the iPhone app — start a lecture on your laptop and pick it up on your phone.

WHO IT'S FOR

Students in my classes, students taking these subjects somewhere else, and anyone who wants to work through a real curriculum rather than a playlist. The material is high-school and college level.

No ads, no purchases, no subscription. An account keeps your progress, your review schedule, and your streak; you can delete it, and everything attached to it, from inside the app at any time.
```

**Graphics**

| Field | File | Notes |
| --- | --- | --- |
| App icon | `store-screenshots/icon-512.png` | 512×512 PNG, no transparency |
| Feature graphic | `store-screenshots/feature-1024x500.png` | 1024×500 |
| Phone screenshots | `store-screenshots/phone-01…08.png` | Upload all 8 in number order. Play needs 2 to 8. |
| 7-inch tablet screenshots | `store-screenshots/tablet7-01…08.png` | Optional, but they help on tablets |
| 10-inch tablet screenshots | `store-screenshots/tablet10-01…08.png` | Optional, same |
| Video | leave blank | |

The first three phone screenshots are what people see in search results, so the order
leads with the catalog, a course, and typeset notes.

Save. You do not need translations.

---

## 7. Upload the bundle to closed testing

The first upload goes to a **closed testing** track, not production (see §1.2).

### 7.1 Build it (already done for 1.2.0)

```sh
cd edu-android
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ANDROID_HOME=$HOME/Library/Android/sdk
./gradlew testDebugUnitTest bundleRelease
"$JAVA_HOME/bin/jarsigner" -verify app/build/outputs/bundle/release/app-release.aab   # prints "jar verified."
```

The bundle is signed with the upload key in `~/.android-keys`. Its certificate
SHA-256 is
`65:32:C8:39:84:CA:9A:D7:FE:95:AB:B2:F1:C2:72:78:06:AC:FA:19:B1:03:27:34:20:34:EB:C4:06:D5:9B:69`.

### 7.2 Create the closed track and testers

1. Test and release → Testing → **Closed testing** → the default track (*Closed
   testing - Alpha*) → **Manage track**.
2. **Testers** tab → **Create email list**. Name it `Lyceum testers` and add at least
   **15** Gmail addresses (12 is the minimum; extras cover dropouts, because someone
   who leaves resets nothing for the others but no longer counts). Students in the live
   classes, colleagues and family are fine. Each tester needs an Android phone and the
   Gmail address they use on Google Play.
   - Instead of an email list you can use a Google Group: testers join the group
     themselves, which is easier when there are many.
3. **Feedback URL or email:** `dt323259@gmail.com`.
4. Save. Under *How testers join your test*, copy the **opt-in link** (web). Send it to
   every tester. They open it, tap **Become a tester**, then install from the Play link
   on the same page. **The 14 days count from when the twelfth tester has opted in.**
5. Countries: Test and release → Testing → Closed testing → **Countries / regions** →
   add the United States (or all countries).

### 7.3 Create the release

1. On the closed track, **Create new release**.
2. **App integrity / Play App Signing:** the first time, Play asks how to sign. Choose
   **Use Google-generated key** (the default). Google keeps the key that signs what
   users install; our key only signs uploads. If the upload key is ever lost, the
   Console can reset it, which is why losing it is recoverable. Back it up anyway.
3. **App bundles:** upload `app/build/outputs/bundle/release/app-release.aab`.
4. After it processes, open the bundle's **⋮ → Upload deobfuscation file** and upload
   `app/build/outputs/mapping/release/mapping.txt`, so crash reports show real names.
   (Play may also warn about a missing debug-symbols file; there is no native code of
   our own, so ignore it.)
5. **Release name:** `1.2.0 (1)` (filled in automatically).
6. **Release notes:** paste:

```
<en-US>
The Timpson Lyceum on Android: full courses in mathematics, physics, logic and philosophy, with lectures, typeset notes, quizzes, daily spaced review and more than sixty practice drills.

Drill content updates on its own, new grammar lessons, maps and flags download in the background. Lectures you mark watched offline are saved once you're back online, and a dropped connection never signs you out.
</en-US>
```

   (That is the Android first-release version of the iOS 1.2 "What's New". For a
   later update, paste only what changed.)
7. **Next → Save → Go to overview → Send changes for review.** The first review of a
   new app can take several days. Testers can install once it is approved.

### 7.4 During the 14 days

- Keep at least 12 testers opted in the whole time. Ask them to open the app a few
  times; Google's production application asks how testers used it.
- If you fix something, raise `versionCode` in `app/build.gradle.kts` (1 → 2),
  rebuild, and create a new release on the same closed track. A new upload does not
  restart the 14 days.

---

## 8. Apply for production

When the closed test has had 12+ testers opted in for 14 days in a row, the Dashboard
shows **Apply for production**. It asks three groups of questions. Suggested answers:

**About your closed test**
- How easy was it to recruit testers? *Easy.* Testers were students in my live classes
  and colleagues.
- How did testers engage? They opened lectures, read notes, took quizzes, ran drills,
  and used the daily review over two weeks.
- Feedback and what changed: summarise honestly whatever testers reported (or "No
  issues reported" if none were).

**About your app**
- Intended audience: high-school and college students, my own students first.
- How is it different: a complete taught curriculum (lectures, notes, quizzes,
  spaced review) from one teacher, free, with no ads or purchases.
- Expected installs in the first year: be realistic (for example, a few hundred).

**Production readiness**
- What did you change based on testing: list any fixes, or say none were needed.
- Why is it ready: the same app has been live on the App Store since 2026 at version
  1.2, and the Android build was tested by the closed track for 14 days.

Google usually answers within 7 days. Once approved: Test and release → **Production**
→ **Create new release** → **Add from library** (pick the tested 1.2.0 bundle) →
paste the same release notes → countries (all, or the United States) → **Send for
review**. Optionally use a staged rollout (for example 20%), but for a first release
100% is normal.

---

## 9. Release safety (what was checked for 1.2.0)

Done on 2026-12-30, on API 36 emulators (a Pixel 7 phone at density 430 and a Pixel
Tablet), against production:

- **Target API 36** (Android 16), as Play has required for new apps and updates since
  31 August 2026 ([target API requirement](https://support.google.com/googleplay/android-developer/answer/11926878)).
  compileSdk 36, AGP 8.10.1, Gradle 8.11.1, Kotlin 2.0.21.
- **Android 16 behaviour changes:**
  - *Edge-to-edge is enforced.* The app was already edge-to-edge (`enableEdgeToEdge`
    in MainActivity, transparent bars on the account sheets). Checked every screen in
    light and dark: nothing sits under the status or navigation bar.
  - *Predictive back is on by default.* All back handling goes through
    `BackHandler` / Navigation, which use the new callback API, and the manifest now
    says `enableOnBackInvokedCallback="true"` explicitly. The back key and the edge
    swipe both pop screens, close sheets and leave the locate map (which restores
    portrait).
  - *Large screens (600dp and wider) ignore orientation and resizability locks.* The
    app only locks phones to portrait, and lets tablets turn freely, so nothing
    changes. The locate drill's landscape request was already skipped on tablets; it
    was checked in tablet portrait and landscape.
  - Nothing else in the Android 16 list applies (no `elegantTextHeight`, no
    JobScheduler, no ordered broadcasts, no health or local-network permissions).
- **16 KB pages:** the only native library (`libandroidx.graphics.path.so`, from
  Compose) has 16 KB-aligned segments on all four ABIs.
- **R8 shrinking is on** (it was off before 1.2.0). The release APK went from 19 MB to
  7.7 MB. Browse, a course, a lecture with KaTeX notes, the YouTube player, drills
  (procedural, and the landscape locate map), sign-in with the review account,
  Progress, Settings and the delete sheet (opened, not confirmed) all work in the
  shrunk build.
- **Debug-only switches are inert.** `DebugOverrides.apply` returns at once unless
  `BuildConfig.DEBUG`, and R8 removes the dead code: `apiBase`, `api_base_url`,
  `videoAt` and `debug_overrides` do not appear in the release dex. A release build
  started with `--es apiBase … --ez comments true --es seed 7` still loads production
  and shows no Discussion tab. **Comments are off in release**, as on iOS. WebView
  debugging turns on only for a debuggable build.
- **Network:** the release network config is HTTPS only. The cleartext exception
  for the emulator's dev server (`10.0.2.2`) now lives in `src/debug` only.
- `adb shell monkey` on the shrunk release build, network off (so random taps
  can't sign up or write to production): 12,000 events on the phone and 8,000 on
  the tablet, with no crash and no ANR.
- Unit tests: `testDebugUnitTest` 21/21.

**Every later upload needs a higher `versionCode`** (1 → 2 → 3 …). `versionName`
follows the iOS marketing version.

## 10. Regenerating the screenshots

Release or debug build, on a headless API 36 emulator (never one of Donald's AVDs),
signed into the review account, in **dark** mode (`adb shell cmd uimode night yes`).

```sh
# phone: Pixel 7 AVD, captured at exactly 2:1 so nothing has to be cropped
adb shell wm size 1080x2160 && adb shell wm density 430
# 7-inch tablet: 9:16 at 600dp wide
adb shell wm size 1080x1920 && adb shell wm density 288
# 10-inch tablet: 9:16 at 800dp wide
adb shell wm size 1440x2560 && adb shell wm density 288

# clean status bar: 9:41, full Wi-Fi and signal, 100% battery not charging, no icons
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0941
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false
adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 -e mobile show -e level 4 -e datatype none
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false
```

Then open each screen (deep links help: `lyceum://courses`, `lyceum://drills`,
`lyceum://review`, `lyceum://dashboard`) and `adb exec-out screencap -p`. The eight
shots, in order: catalog, a course scrolled to its lectures, Grammar Lesson 11's
notes, the drills hub, a drill's setup, a review card, Progress, Achievements. Undo
with `wm size reset`, `wm density reset` and `-e command exit`.
