# Scan the MAC address with the camera

Date: 2026-09-28 · Status: approved in chat, awaiting spec review

## Why

Waking the projector from standby needs its MAC address, and VMote can't discover it (the
projector never reports it; Android hides the ARP table; the Cast page shows zeros). Owners type
12 hex characters read off the projected **All Settings → System → About → Status** page — the most
tedious step of setup, and VMote is meant for other owners too. The camera can read it for them.

On the user's Visionmaster Max that page shows, in order: **IP address**, **Device MAC address**,
**Bluetooth address** — each label above its value. The Bluetooth address has the same shape as a
MAC, so the scanner must pick the value under the MAC label, never the Bluetooth one.

## Decisions (user, 2026-09-28)

- **Live scan** (camera preview in the app, needs the CAMERA permission once) — not a photo via the
  system camera app.
- **Button:** a full-width **"Scan with camera"** key under the MAC field (mockup `scan-button.html`, B).
- **Scan view:** the camera **inside the sheet**, sheet grown to near full height, instructions above
  the picture (mockup `scan-view.html`, A).
- **States** as in mockup `scan-states.html` (approved as drawn).
- **Text recognition:** ML Kit **via Google Play services** (`play-services-mlkit-text-recognition`),
  not bundled (~0.1 MB vs ~4.4 MB download / ~11 MB installed); the model is requested at install.

Mockups: `.superpowers/brainstorm/33888-1790620637/content/` (git-ignored, local only).

## User-visible behaviour

The MAC sheet (all three reasons: first connection, Power, Status tab) gains a full-width
**Scan with camera** key (camera icon) between the field and the dismiss/save keys. Everything else
about the sheet is unchanged.

Tapping it switches the sheet to the **scan view**:
- Title **"Scan the MAC address"**; body "Point the camera at \"Device MAC address\" on the
  projector's Status page."; the camera picture fills the space; bottom key **"Type it instead"**
  returns to the form unchanged (as does back / dismissing).
- Hint over the picture: "Looking for the address…". After **10 s** with no accepted read:
  "Can't read it yet: move a little closer and hold the phone steady". It never gives up by itself.
- If only an unlabelled address is in view (see rules): "Include the 'Device MAC address' label in
  the picture".

Outcomes:
1. **Found** — the camera closes, the form returns with the address in the field (canonical
   `aa:bb:cc:dd:ee:ff`) and a note under it: "✓ Scanned. Check it matches, then save." Nothing is
   saved until the user taps the sheet's save key. Editing the field removes the note.
2. **Can't tell which** — title "Which one is the Device MAC address?", body "VMote found more
   than one address. Pick the one labelled Device MAC address, not the Bluetooth address." (also
   covers two MAC-labelled addresses, e.g. Wi-Fi and Ethernet on other models),
   one key per address (tap fills the form as in Found), and **"Scan again"**.
3. **Camera not allowed** — in place of the picture: camera-off icon, "VMote needs the camera to read
   the address. The picture never leaves your phone.", key **"Allow camera"** (asks again) — or
   **"Open settings"** (app's system settings page) once Android won't ask again. "Type it instead"
   stays.
4. **Text reader not available** (Play services hasn't fetched the model yet, or no Play services):
   same shape as 3, text "The text reader isn't available yet. Try again in a minute, or type the
   address.", key **"Try again"**.

Permission is requested when Scan is tapped (the tap is the context; no separate explainer first).
A phone with no camera (`PackageManager.FEATURE_CAMERA_ANY` absent) doesn't show the Scan key.

## Picking the address (pure, JVM-tested)

`MacScanReading.kt` (package `ui` or `net`; no Android types). Input: the recognised text as lines,
each with its text and bounding box (`ScannedLine(text, left, top, right, bottom)` in image pixels).
Output per frame: `MacReading` = `Found(mac)` | `Choose(macs)` | `Unlabelled` | `Nothing`.

1. **Candidates.** In each line, find MAC-shaped runs: six 2-character groups separated by `:`, `-`,
   `.` or spaces (OCR sometimes turns `:` into `.` or drops it), or 12 contiguous characters. Before
   matching, correct non-hex look-alikes **inside a candidate only**: `O o`→`0`, `I l i | !`→`1`,
   `S s`→`5`, `Z z`→`2`. Hex letters (`a–f`, `A–F`, including `B`) are never changed. Validate with
   `WakeOnLan.normalizeMac` (rejects all-zero / all-FF).
2. **Labels.** For each candidate, its label is the nearest line **above** it (overlapping
   horizontally, within ~2 line heights) or **to its left on the same line** (`Label: value`
   layouts). A label containing "MAC" (case-insensitive) and not "Bluetooth"/"BT" marks a
   **device** candidate; one containing "Bluetooth" marks it **excluded**; anything else or none is
   **unlabelled**.
3. **Result.**
   - Exactly one distinct device MAC → `Found(mac)`.
   - More than one distinct device MAC → `Choose(those)`.
   - No device MAC, and two or more distinct **unlabelled** candidates (the labels aren't
     legible) → `Choose(the unlabelled ones)`. Bluetooth-labelled candidates are never offered.
   - No device MAC and exactly one unlabelled candidate → `Unlabelled` (keep scanning, hint).
   - Otherwise → `Nothing`.
4. **Stability.** A `Found` is accepted only when the **same MAC** is found in **two consecutive
   analysed frames**; a `Choose` likewise when the same set appears twice. (`MacScanStabilizer`,
   pure.)

## Structure

- `app/build.gradle.kts`: `androidx.camera:camera-camera2`, `camera-lifecycle`, `camera-compose`
  **1.6.2** (AAR metadata checked: minCompileSdk 36, AGP ≥ 8.9.1; project has 36 / 9.4.0) and
  `com.google.android.gms:play-services-mlkit-text-recognition` **19.0.1**. Versions verified
  against the resolved artifacts again at build time.
- `AndroidManifest.xml`: `CAMERA` permission; `<uses-feature android:name="android.hardware.camera.any"
  android:required="false"/>`; `<meta-data android:name="com.google.mlkit.vision.DEPENDENCIES"
  android:value="ocr"/>` in `<application>`.
- `MacScanReading.kt` — rules above + stabilizer (pure).
- `MacScanState.kt` — the sheet's mode as a pure state + transitions: `Form(scannedNote)`,
  `Scanning(slow, unlabelledHint)`, `Choosing(macs)`, `CameraBlocked(canAsk)`, `ReaderUnavailable`
  (pure, JVM-tested).
- `MacScanView.kt` — Compose: CameraX preview (`CameraXViewfinder`) + `ImageAnalysis`
  (keep-only-latest, back camera) → ML Kit `TextRecognition` → `ScannedLine`s → reading →
  stabilizer → callback. Binds to the lifecycle while shown and unbinds when it leaves; the analyser
  closes each `ImageProxy`. ML Kit `UNAVAILABLE` (model not ready / no Play services) →
  `ReaderUnavailable`.
- `SetupSheets.kt` — `MacAddressSheet` gets the Scan key and switches between the form and the scan
  view; the sheet grows to near full height while scanning. The permission request uses
  `rememberLauncherForActivityResult(RequestPermission())`; "Open settings" opens
  `Settings.ACTION_APPLICATION_DETAILS_SETTINGS` for the package.

## Privacy

Frames are analysed in memory by on-device text recognition and discarded; nothing is saved or sent.
Play Store data-safety: camera permission used, no data collected or shared. Stated in the "not
allowed" copy ("The picture never leaves your phone").

## Not changing

MAC validation, saving and the sheet's copy/keys; the security-code sheet; anything about waking.

## Verification

- JVM: `MacScanReadingTest` (look-alike correction; separators; B/b untouched; device vs Bluetooth by
  label above and by label on the left; labels unreadable → Choose; single unlabelled → Unlabelled;
  zero/FF rejected; duplicates of one MAC → one), `MacScanStabilizerTest`, `MacScanStateTest`.
- Emulator (not the phone): Scan key present; deny permission → Camera not allowed, then "Open
  settings" after a second denial; scan view layout on the cover screen.
- Phone (main session only): scan the real projected Status page; expect `b8:d8:2d:ad:2b:b6` and never
  the Bluetooth address; Found note; Save works. Projector returned to standby afterwards.
