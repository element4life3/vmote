# VMote: Play Console checklist

Answers for each Play Console form, in the order Play Console's dashboard asks for them. Check
each against the live form: wording and options change.

## Create the app

- App name: VMote: Projector Remote
- Default language: English (United States)
- App or game: App
- Free or paid: Free (**permanent**: a free app can never become paid)
- Declarations: accept the Developer Program Policies and US export laws

## Set up your app (dashboard tasks)

### Privacy policy
https://element4life3.github.io/vmote-privacy/

### App access (now called "Sign in details")
"All or some functionality is restricted." VMote needs a Valerion projector on the same Wi-Fi.
Suggested note for reviewers:
> VMote is a remote for Valerion projectors and needs one on the same Wi-Fi network. No login or
> account is required. Without a projector, the app opens on its "Find your projector" screen,
> where you can search or enter an IP address.

### Ads
No, the app does not contain ads.

### Content rating (IARC questionnaire)
- Category: "All other app types" (a utility)
- Violence, sexuality, language, controlled substances, gambling: No to all
- User interaction or sharing of content, location or personal info: No
- Digital purchases: No
- Expected result: rated for everyone (e.g. ESRB Everyone, PEGI 3)

### Target audience and content
- Target age: 18 and over (keeps the app out of the Families programme; it isn't aimed at children)
- Appeals to children: No

### News app
No.

### Data safety
The app itself sends nothing anywhere except to the user's own projector on the local network,
which Google does not count as collection. The only collection comes from Google ML Kit (text
recognition), which the optional camera scan uses. ML Kit keeps images on the device, but sends
Google usage and performance metrics.
([ML Kit data disclosure](https://developers.google.com/ml-kit/android-data-disclosure))

- Does your app collect or share any of the required user data types? **Yes**
- Is all user data encrypted in transit? **Yes** (ML Kit sends over HTTPS)
- Do you provide a way for users to request that their data is deleted? **No** (no accounts;
  on-device settings are deleted by uninstalling)
- Data types collected:
  - **App info and performance → Diagnostics**
    - Collected: yes · Shared: no
    - Processed ephemerally: no
    - Required or optional: **optional** (only when the user uses the camera scan)
    - Purpose: **Analytics**
  - **Device or other IDs → Device or other IDs** (ML Kit's "thin"/Play-services features collect
    "per-installation identifiers that are not intended to uniquely identify a user or physical
    device", checked 2026-10-01), with the same answers as Diagnostics.
- Not collected: location, personal info, financial, health, messages, photos or videos (camera
  frames are processed on-device and never leave the phone), audio, files, calendar, contacts, app
  activity, web browsing.

### Government apps, financial features, health
No, no, no.

## Store listing

Text and graphics: see [listing.md](listing.md).

## Release: closed testing (required for new personal accounts)

Google requires **12+ testers opted in for 14 consecutive days** before production access.

1. Testing → Closed testing → Create track (e.g. "Friends").
2. Testers: create an email list with each tester's Google account email (the one on their
   Android phone). Add 13–15, not exactly 12, in case someone drops out: a tester who leaves and
   rejoins restarts their 14 days.
3. Create a release: upload `app-release.aab`, release name "1.0 (1)", release notes below.
4. Review and roll out. Once the review passes (can take a few days), copy the **opt-in link** from
   the track's Testers tab and send it to your testers.
5. Each tester opens the link, taps "Become a tester", then installs VMote from the Play Store
   link on that page. They must stay opted in, and keep it installed, for 14 days.
6. After 14 days with 12+ testers: Dashboard → Apply for production. Google asks a few questions
   about the test (how testers were recruited, what feedback you got), so note any feedback.

Release notes for 1.0:
> First release: find and control your Valerion projector over Wi-Fi, with layouts for the
> cover and unfolded screens of foldables.

### Message to send testers

> Hi! I built an Android app, VMote, a remote for Valerion projectors, and Google needs 12 people
> to test it for 14 days before it can go on the Play Store. You don't need a projector: just
> install it and keep it installed for two weeks (opening it now and then helps).
>
> 1. Send me the Google account email you use on your Android phone.
> 2. When I send you a link, open it on your phone and tap "Become a tester".
> 3. Install VMote from the Play Store link on that page, and keep it for 14 days.
>
> Thanks!

## Upload key

- Keystore: `~/.android-keys/vmote-upload.jks` (alias `vmote-upload`)
- Passwords: `~/.gradle/gradle.properties` (`VMOTE_UPLOAD_*`)
- **Back up both** (a password manager is ideal). Play App Signing holds the real signing key, so
  a lost upload key can be reset through Play Console support, but that takes time.
- Build the upload file with: `./gradlew bundleRelease` →
  `app/build/outputs/bundle/release/app-release.aab`
- Every later upload needs a higher `versionCode` in `app/build.gradle.kts`.
