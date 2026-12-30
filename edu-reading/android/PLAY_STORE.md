# Google Play release — Sound It Out 2.0.0 (Android)

This is a step-by-step guide for a **first app, on a new personal Play account,
by someone who has never used Google Play**. It is the Play counterpart to
`../store-listing.md` (App Store). Every answer and every piece of text below is
ready to paste. Nothing in it has been submitted, and no account exists yet.

**Allow about a month in total.** Google makes new personal accounts run a closed
test with at least 12 testers for 14 days in a row before the app can go to
everyone (step 7). Plan for these waits:

- Account checks: a few days.
- Closed test: at least 14 days.
- Production-access decision: about 7 days.
- First review: up to about 7 days.

Google's help pages were checked on 30 December 2026. Each step links the page it
relies on, so if the Console looks different, read that page first.

---

## 0. What is already done

| Thing | Where | Checked |
| --- | --- | --- |
| Signed upload bundle (2.0.0, versionCode 1) | `android/app/build/outputs/bundle/release/app-release.aab` (25.7 MB). Rebuild with `./gradlew bundleRelease`. | `jarsigner -verify`: jar verified. Upload cert SHA-256 `E7:26:B3:BD:92:94:DC:5F:77:36:D0:00:B5:F1:BB:3C:E6:8D:64:0E:D5:8E:EF:A8:81:C7:14:D4:28:56:AC:32` |
| Target API | `targetSdk = 36` (Android 16), `compileSdk = 36`, `minSdk = 26` | Required for new apps since 31 Aug 2026 ([target API](https://developer.android.com/google/play/requirements/target-sdk)) |
| Upload key | `~/.android-keys/sounditout-upload.jks` + `.properties` (password inside). **Not in git.** | **Back both files up** in a password manager. |
| Permissions in the release build | `VIBRATE`, `RECORD_AUDIO`. Nothing else. | No INTERNET, no AD_ID, no network code in the dex |
| Phonics clips | all **43** `ph_*.m4a` in `base/assets/sounds/` of the .aab | counted in the bundle |
| R8 (code shrinking) | on; the mapping file is inside the .aab, so Play can turn crash reports back into readable stack traces | release build driven through every main flow, plus `adb shell monkey` (see section 10) |
| 16 KB page support | the only native library (`libandroidx.graphics.path.so`, from Compose) is 16 KB aligned | `zipalign -c -P 16` |
| Phone screenshots (8, 1080×2400) | `../store-screenshots/android/phone-1-home.png` … `phone-8-world.png` | git-ignored, like the iOS set |
| 7-inch tablet screenshots (8, 1200×1920) | `../store-screenshots/android/tablet7-*.png` | |
| 10-inch tablet screenshots (8, 1600×2560) | `../store-screenshots/android/tablet10-*.png` | |
| App icon 512×512 | `../store-screenshots/android/icon-512.png` | |
| Feature graphic 1024×500 | `../store-screenshots/android/feature-1024x500.png` | |
| Privacy policy | https://timpson-lyceum.vercel.app/apps/sound-it-out/privacy (it covers Android: Google's on-device speech recognition, Families Policy) | |
| Website / support page | https://timpson-lyceum.vercel.app/apps/sound-it-out | |

**Before you start, you will need:**

- A Google account to own the developer account. A new one just for publishing is
  tidiest, for example a `timpsonlyceum.apps@gmail.com`-style address.
- A credit or debit card. Prepaid cards are not accepted.
- A government photo ID.
- **An Android phone for about two minutes** (borrowed is fine). See step 1d.

---

## 1. Create the developer account

Go to https://play.google.com/console/signup and sign in with the Google account
that will own the apps.

### 1a. Personal or organization: choose **Personal**

([account types](https://support.google.com/googleplay/android-developer/answer/13628312))

- **Organization** accounts are for registered businesses. They need a
  **D-U-N-S number**: "You can't create an organization developer account without
  a valid D-U-N-S number." Getting one is free, but it can take up to 30 days.
- **Personal** is right for one teacher with no company.
- You can still publish as **Timpson Lyceum**. The *developer name* shown on
  Google Play can differ from your legal name, and you can change it later (a
  change is reviewed first).

**What is public on a personal account:**

- Google shows your **legal name**, your **country** and your **developer email
  address** on the store page.
- Your full address is shown only if you sell something. This app is free, so it
  isn't.
- Use a developer email you're happy to make public, not your personal inbox.

### 1b. Pay the US$25 fee

It is a one-time fee ([registration](https://support.google.com/googleplay/android-developer/answer/6112435)).

- Cards accepted: Visa, Mastercard, American Express, and Discover (US only).
- Prepaid cards are not accepted.
- Checking the payment method can take a few days.

### 1c. Verify your identity

Your legal name and address come from the Google payments profile that is
created with the payment. Play then asks you to **verify** them:

- upload a photo of a government ID if asked;
- confirm your contact email, contact phone and developer email with one-time
  codes.

A personal account needs a verified phone number only for "trader" status, which
applies in the EU and UK, not here. Expect this to take a few days. Play emails
you when it's done.

### 1d. Verify that you have an Android device

([device verification](https://support.google.com/googleplay/android-developer/answer/14316361))

New personal accounts must "verify access to an Android device using the Play
Console mobile app before publishing apps."

- **What it needs:** any non-rooted physical Android phone with Android 10 or
  newer.
  1. Install the **Google Play Console** app from the Play Store on that phone.
  2. Sign in with the **same Google account** that owns the developer account.
  3. Follow the prompt. It takes about a minute.
- **You own no Android phone.** Borrow one for a few minutes, for example from a
  family member, colleague or school device. The prompt stays on the Console's
  Home page until it's done, and it has to be done before you can **publish**. It
  doesn't block setting the app up or uploading it.
- **Afterwards:** sign out of the Play Console app and remove your account from
  the borrowed phone (Settings → Passwords & accounts).
- Google says it "may ask you to verify in the future, but you will not have to
  use same device."

> The 2026 **Android developer verification** program (needed for apps installed
> on certified devices from 2027 worldwide) needs nothing extra from Play
> developers. When you create the app in the Console, Play registers the package
> name to your account automatically
> ([guide](https://developer.android.com/developer-verification/guides/google-play-console)).

---

## 2. Create the app

Play Console → **Home** → **Create app**.

| Field | Answer |
| --- | --- |
| App name | `Sound It Out: Phonics` |
| Default language | English (United States) – en-US |
| App or game | **App** |
| Free or paid | **Free**. This can never be changed to paid later, which is fine. |
| Declarations | Tick the Developer Program Policies and US export laws boxes. |

The package name `com.timpson.sounditout` is fixed by the first upload and can
never change.

The app's **Dashboard** then shows a "Set up your app" checklist. Work through it
in the order below. Every item is under **Policy → App content** or **Grow → Store
presence**.

---

## 3. App content (the declarations)

Play Console → **Policy and programs → App content**. Do these first. Target
audience can't be started until the privacy policy and ads answers are in.

### 3a. Privacy policy
`https://timpson-lyceum.vercel.app/apps/sound-it-out/privacy`

### 3b. Ads
**No, my app does not contain ads.**

### 3c. App access
**All functionality in my app is available without any access restrictions.**

There is no login. The grown-up area sits behind a question, but anyone can
answer it. If you want reviewers to have a note anyway, choose "All or some
functionality is restricted" and paste:

```
No account or login. Grown-up settings are behind a parental gate that asks a
spelled-out multiplication question (for example "What is three times five?");
type the number (15) to open them.
```

### 3d. Content rating (IARC questionnaire)

([content ratings](https://support.google.com/googleplay/android-developer/answer/188189))

1. **Start questionnaire**. Enter your email address; IARC writes to it.
2. Category: the general non-game option. Recent versions call it **"All Other
   App Types"**; older ones say **"Reference, News, or Educational"**. Either is
   right for this app. Don't pick Game, Social or Communication, or Content
   Aggregator. Google's help page doesn't list the categories, so check the
   wording on screen.
3. Answer **No** to everything:
   - violence;
   - fear;
   - sexuality;
   - language;
   - controlled substances;
   - crude humour;
   - gambling or simulated gambling.
4. Then the interactive questions:
   - **Can users interact or exchange content with each other?** No.
   - **Does the app share the user's current location with other users?** No.
   - **Does the app allow users to purchase digital goods?** No.
   - **Does the app contain unrestricted internet access** (a browser or search
     engine)? No. The one link, to the Lyceum site, is behind the parental gate
     and opens the phone's own browser.
5. **Save → Submit.**

Expected result: **Everyone / PEGI 3 / USK 0**, the Android counterpart of the
iOS 4+.

### 3e. Target audience and content

([Families](https://support.google.com/googleplay/android-developer/answer/9867159),
[Families Policy](https://support.google.com/googleplay/android-developer/answer/9893335))

- **Target age groups:** tick **5 and under** and **6–8**, matching the iOS Kids
  band. Leave every older group unticked.
- **Appeal to children:** this question may not appear once child ages are chosen.
  If it does, answer Yes.
- **The store listing could unintentionally appeal to children?** Not asked when
  children are the target.

Because a children's age group is chosen, the app falls under the **Families
Policy**, which it already meets:

| Families Policy rule | Sound It Out |
| --- | --- |
| Only Families-certified ad SDKs, no personalised ads | no ads, no ad SDK |
| No SDKs not approved for child-directed apps | no third-party SDKs at all (AndroidX, Compose, Kotlin only) |
| Accurate privacy policy | yes, and it covers Android |
| No advertising ID (AAID), no location | neither: `AD_ID` is explicitly removed from the manifest; no location permission |
| Permissions explained, nothing sensitive by default | the mic is off by default and asked for only behind the parental gate |

**Teacher Approved** is optional, and you don't apply for it. Teachers rate apps
in the Families program on their own, and inclusion isn't guaranteed. Nothing to
do.

The Families review can take up to 7 days or longer.

### 3f. Data safety

([Data safety](https://support.google.com/googleplay/android-developer/answer/10787469))

Google's definition: "'Collect' means transmitting data from your app off a user's
device." Data that is "only processed locally on the user's device and not sent
off device" is not collected and isn't declared.

1. **Does your app collect or share any of the required user data types?**
   **No.**
2. Encryption in transit and account deletion questions are skipped when the
   answer is No.
3. **Independent security review:** No (optional; ignore).
4. On the store page it then reads **"No data collected"** and **"No data
   shared"**.

**The microphone is still "not collected".**

- "Listen for their voice" is off by default.
- A grown-up can turn it on only behind the parental gate. Android then asks for
  the microphone permission.
- The app only ever creates Android's **on-device** speech recogniser
  (`createOnDeviceSpeechRecognizer`, Android 12+). Audio goes from the microphone
  to the phone's own speech service and is turned into text on the phone.
- The app compares that text with the word on the card. Nothing is recorded,
  stored or sent, and the app has no network permission at all.
- On a phone without an on-device English recogniser, the toggle isn't shown. If
  the language pack is missing, listening switches itself off for the session.
  Either way it never falls back to a server.
- So the data never leaves the device through the app: **not collected**.
- On the API 36 emulator the system log showed the request going to the offline
  recogniser ("SodaSpeechRecognizer: Offline recognizer - start listening"). There
  was no English pack on the emulator, so it stopped cleanly.

**Backups.** Like iOS, the app doesn't opt out of the phone's own system backup.
Android may include the app's progress in the user's Google account backup, the
way an iPhone includes it in iCloud. That backup is the user's own, done by the
system; the app never sees or receives it. Google's Data safety FAQ treats data
that the user uploads to their own cloud account, and that the developer never
accesses, as not collected. That is the closest guidance Google gives; it doesn't
mention Android backup by name.

### 3g. The rest

| Item | Answer |
| --- | --- |
| Government apps | No |
| Financial features | My app doesn't provide any financial features |
| Health | My app does not have any health features |
| News app | No |
| Advertising ID | **No**, the app doesn't use an advertising ID. (It is removed from the manifest, so this matches.) |
| COVID-19 apps | No |
| Photo and video permissions / foreground service / full-screen intent / exact alarm | not asked: the app uses none of them |

---

## 4. Store listing

Play Console → **Grow users → Store presence → Main store listing**. Character
counts below are checked; the limits are 30 / 80 / 4000
([limits](https://support.google.com/googleplay/android-developer/answer/9859152)).

**App name** (21 of 30):
```
Sound It Out: Phonics
```

**Short description** (71 of 80):
```
Learn to read, sound by sound. Calm, ad-free phonics made by a teacher.
```

**Full description** (2,030 of 4,000).

- This is the iOS v2 description from `../store-listing.md` (30 Dec), with one
  line added at the end.
- Play has **no keyword field**: it searches the description itself. The added
  last line carries the iOS keywords that weren't already in the text
  (preschool, kindergarten, ABC, sight words).
- Paste it exactly as below. Each paragraph is a single line, because Play keeps
  line breaks.

```
Sound It Out teaches young children to read the way reading actually works: sounding words out, one letter at a time. It was built by a teacher, and it is deliberately calm — no ads, no characters shouting, no timers, and nothing that can ever tell a child they got it wrong.

One big Play button. The app picks a few short activities for where your child is today — listening, letters, words, a little book — and ends every session with a picture to draw and a sticker for their board.

A gentle path from listening to real reading:
• Listening first — Rhyme Time, Sound Hunt and First Sound train the ear
• Letter Sounds — hear a sound, tap its letter (with real recorded sounds)
• Blending and Word Families — cat, hat, sat
• Words — a ladder from three-sound words to vowel teams and beyond
• Sentences and Little Books — decodable stories, checked letter by letter
• By Heart — the rule-breakers (the, was, said)

Draw, and watch it come alive:
• Build a snowman, a rocket or a house one part at a time — then color it in, add stickers, and watch the snow fall and the rocket shake
• Every drawing goes on the fridge, and there's a blank page for anything
• Trace letters and numbers the way they're taught at school, stroke by stroke

Made for how children (and families) really use it:
• Look and Say: nearly 300 real photos and pictures in friendly decks
• Vowels are always red — a real phonics cue, held across the whole app
• Several children can share one device, each with their own profile
• New places to play are earned, so progress is something a child can see
• Grown-up settings (where to start, difficulty, microphone) sit behind a gate

Private by design: Sound It Out has no network connection at all. Nothing is collected, nothing is uploaded, nothing is stored off your device — ever. If you turn on voice, speech is recognized on the device and never recorded or sent.

For preschool, kindergarten and first grade: ABC letter sounds, tracing, sight words, drawing and decodable books, all in one calm app.
```

**Graphics** ([asset specs](https://support.google.com/googleplay/android-developer/answer/9866151)).
All files are in `edu-reading/store-screenshots/android/`, and all are PNG with
no transparency.

| Slot | Upload |
| --- | --- |
| App icon (512×512) | `icon-512.png` |
| Feature graphic (1024×500) | `feature-1024x500.png` |
| Phone screenshots (2–8) | `phone-1-home.png` … `phone-8-world.png`, in order |
| 7-inch tablet screenshots | `tablet7-1-home.png` … `tablet7-8-world.png` |
| 10-inch tablet screenshots | `tablet10-1-home.png` … `tablet10-8-world.png` |
| Video | leave empty |

The screenshot order matches iOS:

1. Home
2. the snowman come alive
3. colouring the house
4. the fridge
5. Look and Say
6. a Little Book
7. Letter Sounds
8. My World

**Store settings** (same section, "Store settings" page):

| Field | Answer |
| --- | --- |
| App category | **Education**. Play has no "Kids" category; the Families answers handle that. |
| Tags | up to 5, for example Education, Language learning, Kids, Reading. Pick from Play's list. |
| Email | the support address, which is shown publicly |
| Website | `https://timpson-lyceum.vercel.app/apps/sound-it-out` |
| Phone | leave empty |
| External marketing | your choice; it only allows Google to advertise the app outside Play |

**Release notes for 2.0.0** (490 of 500). Paste these in step 5 and again in step 8:

```
First release on Android.
• Play: one button picks today's activities, and every session ends with a sticker.
• Draw: build pictures part by part, color them in, add stickers, and watch them come alive. Every drawing is saved to the fridge, plus a blank page.
• Real recorded letter sounds, and listening games: Letter Sounds, Sound Hunt, First Sound.
• Little Books: short decodable stories.
• Look and Say: nearly 300 words with clear photos.
• Games tell your child what to do, out loud.
```

---

## 5. Upload the .aab (and Play App Signing)

([Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756))

The first upload goes to a **closed test** track (step 6), not production.

1. **Testing → Closed testing → Create track.** Use the default "Closed testing
   – Alpha", or name it "Parents".
2. **Create new release.**
3. **App integrity / Play App Signing:** accept the default, *Google-generated
   key*. The app is enrolled automatically on the first upload.
   - **Google** holds the key that signs what users install.
   - **Ours** (`sounditout-upload.jks`) only proves uploads come from us.
   - **If our key is ever lost:** make a new one, then Play Console → Test and
     release → App integrity → **Request upload key reset**. You're never locked
     out of the app.
4. Drag in `edu-reading/android/app/build/outputs/bundle/release/app-release.aab`.
   - Play reads `2.0.0 (1)` from it.
   - Expect **no warnings** about target API, missing deobfuscation file or
     16 KB pages: all three are handled.
5. Release name: `2.0.0`. Release notes: paste the text from section 4.
6. **Next → Save.** Don't roll out until the testers are set (step 6).

**Every later upload needs a higher `versionCode`** in `app/build.gradle.kts`
(1 → 2 → 3 …), even for a test build. `versionName` follows the iOS marketing
version.

---

## 6. Closed testing with parents

([testing requirements for new personal accounts](https://support.google.com/googleplay/android-developer/answer/14151465))

Personal accounts created after 13 November 2023 must have **at least 12 testers
opted in to a closed test, continuously for the 14 days before** applying for
production.

- Aim for 15 to 20 testers, so a few dropping out doesn't reset the count.
- Testers must stay opted in. A tester who opts out and back in restarts their
  own 14 days.

**Who:** parents of young children with Android phones, such as families from
school, friends and relatives. Each tester needs a Google account (Gmail) and an
Android phone.

**Steps:**

1. Closed testing track → **Testers** tab → **Create email list**. Name it
   "Parents" and paste their Gmail addresses, comma-separated.
   - A Google Group works too and is easier to grow. Tick it on the same tab.
2. **Feedback URL or email:** your support email.
3. **Countries/regions** (on the track): add the United States, plus anywhere a
   tester lives.
4. **Review release → Start rollout to Closed testing.** The first review of a
   new app can take several days.
5. Once it's approved, copy the **"Join on Android" link** from the Testers tab.
   Send it to every tester with a note like this:

   ```
   Thanks for helping test Sound It Out, my phonics app for young children.
   1. Open this link on your Android phone, signed in with the Gmail I added: <link>
   2. Tap "Become a tester", then "Download it on Google Play".
   3. Please keep it installed and stay opted in for at least two weeks (Google
      requires 14 days before the app can be public). Use it with your child
      whenever you like and tell me anything that confuses them or breaks.
   ```
6. Write down what testers tell you. The production application asks about it.

**Optional, for you, before the closed test:**

- **Internal testing** (Testing → Internal testing) has up to 100 testers, no
  review and no 14-day clock.
- It's the fastest way to see the app on a borrowed phone. Upload the same .aab
  there too. The same versionCode can sit on several tracks.

---

## 7. Apply for production access

After 14 days with 12 or more testers opted in, **Dashboard → Apply for
production**. The form has three parts:

- **About the closed test:** how easy it was to recruit testers, how engaged they
  were, and a summary of their feedback.
- **About the app:**
  - intended audience: parents of 3–8-year-olds learning to read;
  - value: a calm, ad-free, offline phonics path made by a teacher;
  - expected installs in year one: an honest estimate.
- **Production readiness:** what you changed because of the feedback, and how you
  decided it was ready.

Google says it decides in **7 days or less**.

---

## 8. Release to production

1. **Test and release → Production → Countries/regions:** add the countries. Start
   with the United States, or "all countries" if you're happy with that.
2. **Create new release → Add from library:** pick `2.0.0 (1)`, the same bundle
   the testers used. Paste the release notes.
3. **Review release → Start rollout to Production.**
   - A staged rollout percentage is offered. 100% is fine for a new app.
4. Review takes up to about 7 days for a new account. Kids' apps can take longer.
5. Play emails you when it's live. The store page is then
   `https://play.google.com/store/apps/details?id=com.timpson.sounditout`.
   Add that link to the Lyceum's `/apps/sound-it-out` page.

**If the review asks about the microphone:** paste section 3f's microphone
paragraph.

---

## 9. Rebuilding the bundle

```sh
cd edu-reading
tools/sounds/decrypt.sh            # restores the 43 clips into ios/Resources/Sounds (git-ignored)
cd android
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ANDROID_HOME=$HOME/Library/Android/sdk
./gradlew testDebugUnitTest bundleRelease
unzip -l app/build/outputs/bundle/release/app-release.aab | grep -c 'base/assets/sounds/ph_'   # must be 43
"$JAVA_HOME/bin/jarsigner" -verify app/build/outputs/bundle/release/app-release.aab        # "jar verified."
rm ../ios/Resources/Sounds/ph_*.m4a   # the clips are licensed: never commit them, don't leave them lying around
```

**Without the clips the app still builds.** But the sound games disappear, so
**always check the 43**. Without `~/.android-keys/sounditout-upload.properties`
the bundle comes out unsigned, and Play refuses it.

---

## 10. What was verified for 2.0.0 (30 December 2026)

### Emulators

API 36 (Android 16) phone (Pixel 7) and tablet (Pixel Tablet, both
orientations), `google_apis` images. The **R8-shrunk release build** was used
throughout. Checked:

- Home.
- A Play session, skipping step by step through to the reward sticker and back
  home.
- Draw:
  - the hub;
  - a guided picture with "Show me how";
  - the blank page;
  - rotating the tablet halfway through a drawing (the drawing is kept).
- Look and Say, Little Books and a book, Trace, Build a Word, Colors, Find It,
  Letter Sounds, Match Up.
- The grown-up gate: a wrong answer stays shut, the right answer opens it.
- The microphone flow behind the gate:
  - the app's own explanation;
  - the system question;
  - granted;
  - the card then listens via the offline recogniser.
- Profiles: new card, name and colour, switch player.

### Android 16 behaviour changes

- **Edge-to-edge is enforced:** the app was already edge-to-edge
  (`enableEdgeToEdge`, safe-area insets). No content sits under the bars.
- **Predictive back is on by default:** system back and the back gesture pop
  screens. A Play session's back still goes home from the reward screen.
- **On screens 600dp and wider, orientation and resizability locks are ignored:**
  the app never set any (`screenOrientation="unspecified"`, resizable).

### Monkey and tests

- `adb shell monkey`, first run: the tablet hit an **ANR** (the app stopped
  responding).
  - **Cause:** Find It checked whether each word in the deck had a photo by
    *decoding* the photo. On iOS, `UIImage(named:)` is lazy and cheap; on Android
    it decoded around 300 JPEGs on the main thread every round.
  - **Fix:** it now only asks whether the file exists (`Pictures.exists`).
- After the fix: 15,000 events on the tablet and 15,000 on the phone, no crash
  and no ANR in the app.
  - The first phone run was cut short when the system **launcher** crashed. That
    is Google's launcher, not this app.
- 101 JVM unit tests: all pass.

### Not verified (no real Android device)

- Audible sound.
- Speech recognition with a real English language pack.
- How finger drawing feels on real glass.

A tester's phone in step 6 covers these. Ask one parent to try "Listen for their
voice".

---

## 11. Regenerating the screenshots

Last regenerated **30 December 2026**, against the 2.0.0 UI. The content is the
same as the iOS v2 set (`../store-screenshots/v2/`).

### Setup

1. Restore the clips first (`tools/sounds/decrypt.sh`). Without them Home hides
   the sound games.
2. Install a **debug** build on API 36 emulators, started headless:
   `-no-window -gpu swiftshader_indirect`.
   - Phone: `pixel_7`, 1080×2400.
   - 10-inch tablet: `pixel_tablet` rotated to portrait
     (`settings put system accelerometer_rotation 0`,
     `settings put system user_rotation 1`), 1600×2560.
   - 7-inch tablet: the same tablet with `wm size 1920x1200` and
     `wm density 320`, giving 1200×1920 at 600dp wide. Afterwards run
     `wm size reset` and `wm density reset`.
3. Clean the status bar with System UI demo mode:

   ```sh
   adb shell settings put global sysui_demo_allowed 1
   adb shell am broadcast -a com.android.systemui.demo -e command enter
   adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0941
   adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false
   adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 -e fully true
   adb shell am broadcast -a com.android.systemui.demo -e command network -e mobile hide
   adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false
   ```

### Capture

Every launch adds `--ez fixeddeal true --ez realunlocks true`, so the cards dealt
and the locked places match iOS. Launch these in order:

1. **First launch:** `--ei seed 30 --ez seeddrawings true` (Home).
2. `--es screen drawpic --es arg snowman --es drawstate alive`. Take a few frames
   and keep one with the arms partway up.
3. `--es screen drawpic --es arg house --es drawstate colour`
4. `--es screen gallery`
5. `--es screen pictures`
6. `--es screen book`
7. `--es screen lettersound`. Wait about 14 s, until the tiles are no longer
   dimmed.
8. `--es screen world`

Capture each with `adb exec-out screencap -p`, then save it as opaque RGB PNG:
Play rejects alpha.

The gesture bar is left in, as the home indicator is on iOS.
