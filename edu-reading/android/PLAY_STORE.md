# Google Play release — Sound It Out (Android)

The Play counterpart to `../store-listing.md` (App Store). Everything in here is
ready to paste. Nothing in here has been submitted.

## What is ready

| Thing | Where |
| --- | --- |
| Signed upload bundle | `./gradlew bundleRelease` → `app/build/outputs/bundle/release/app-release.aab` |
| Upload key | `~/.android-keys/sounditout-upload.jks` + `.properties` (password inside). **Not in git.** Back both files up somewhere safe (a password manager). |
| Phone screenshots (8, 1080×2160) | `../store-screenshots/android/phone-*.png` (git-ignored, like the iOS set) |
| Tablet screenshots (8, 1640×2270) | `../store-screenshots/android/tablet-*.png` |
| App icon 512×512 | `../store-screenshots/android/icon-512.png` |
| Feature graphic 1024×500 | `../store-screenshots/android/feature-1024x500.png` |
| Privacy policy | `../PRIVACY.md` — covers Android too. Host it publicly and paste the URL. |

The release build is checked: signed (`apksigner verify`), target SDK 35,
permissions only VIBRATE + RECORD_AUDIO (no INTERNET), all 43 phoneme clips
inside, and 14,000 random taps/swipes (`adb shell monkey`) with no crash.

To regenerate the screenshots: debug build on the `SIO_Pixel` / `SIO_Tablet`
AVDs, first launch `--es screen home --ei seed 30 --ez seeddrawings true`, then
`drawpic snowman (drawstate alive)`, `drawpic house (drawstate colour)`, `gallery`,
`pictures`, `book`, `letters`, `world`; crop off the status and gesture bars.

**Every new upload needs a higher `versionCode`** in `app/build.gradle.kts`
(1 → 2 → 3 …). `versionName` follows the iOS marketing version.

## Signing: let Google hold the real key

On the first upload, accept **Play App Signing** (the default). Google keeps the
key that signs what users install; ours only signs uploads. If the upload key is
ever lost, it can be reset from the Play Console. That's why it's fine that it
lives on this Mac only — but back it up anyway.

## Store listing

- **App name** (30 max): `Sound It Out: Phonics`
- **Short description** (80 max): `Calm, ad-free phonics by a teacher. Sound out, trace, draw. Nothing collected.` (78)
- **Full description** (4000 max): the App Store description in `../store-listing.md`
  works as-is, with one change in the last paragraph — say "speech is recognized
  on the device" (no Apple wording). Already true of that text.
- **App icon / feature graphic / screenshots:** see the table above.
- **Category:** Education. **Tags:** Education, Kids, Reading.
- **Contact email:** required, and it is shown publicly — use a support address.
- **Privacy policy URL:** the hosted PRIVACY.md.

## App content (the Policy section of the Console)

- **Privacy policy:** the URL above.
- **Ads:** No, the app contains no ads.
- **App access:** "All functionality is available without special access."
  In the instructions box: _Grown-up settings sit behind a parental gate that asks
  a spelled-out multiplication question; answer it to reach them._
- **Content rating (IARC questionnaire):** category _Reference, News, or Educational_;
  answer No to everything (violence, sex, language, drugs, gambling, user
  interaction, sharing location, purchases). Expected result: Everyone / PEGI 3.
- **Target audience and content:** ages **5 and under** and **6–8**. This puts the
  app under the **Families Policy**, which it already meets: no ads, no
  analytics/SDKs, no network, no data collected, the mic permission asked only
  behind the parental gate.
- **Appeal to children:** Yes (it's for them).
- **Data safety:** "Does your app collect or share any of the required user data
  types?" → **No**. (Audio is processed on the device only and never leaves it,
  which Play does not count as collection.) Encryption in transit: n/a — no
  network. Deletion: n/a.
- **Government / financial / health / news apps:** No to all.
- **Advertising ID:** the app does not use it.

## Microphone — how Android keeps the privacy promise

Android's ordinary speech recognizer streams audio to Google on most phones, so
the app never uses it. "Listen for their voice" uses only the **on-device**
recognizer (Android 12+, `createOnDeviceSpeechRecognizer`). On a phone without
one, the toggle isn't shown in the grown-ups' area at all. iOS has the same rule
(`requiresOnDeviceRecognition`, toggle hidden without on-device support).

## Testing before production (new personal accounts)

Personal developer accounts made after Nov 2023 must run a **closed test with at
least 12 testers, opted in for 14 days in a row**, before they can apply for
production. (Organisation accounts — which need a D-U-N-S number — skip this.)

1. Play Console → Testing → Closed testing → create a track, upload the `.aab`.
2. Add testers by email list (or a Google Group), share the opt-in link.
3. After 14 days with ≥12 opted in, apply for production access from the Dashboard.

Internal testing (up to 100 testers, no review, no 14-day rule) is the quickest
way to get the app onto any real Android phone in the meantime.

## Not verified (no real Android device)

Audible sound, the microphone path, and how finger drawing feels on real glass.
Everything else is checked on emulators against the iOS app (see README.md).
