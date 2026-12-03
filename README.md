<p align="center">
  <img src="docs/readme/hero.png" alt="VMote: the Wi-Fi remote for your Valerion projector, on Android, iPhone and iPad" width="100%">
</p>

<p align="center">
  <a href="https://play.google.com/store/apps/details?id=com.mkonieczki.vmote"><img src="https://img.shields.io/badge/Google_Play-Get_VMote-f08a3e?style=for-the-badge&logo=googleplay&logoColor=white" alt="Get VMote on Google Play"></a>
  <a href="https://apps.apple.com/app/vmote-projector-remote/id6834610486"><img src="https://img.shields.io/badge/App_Store-Get_VMote-f08a3e?style=for-the-badge&logo=apple&logoColor=white" alt="Get VMote on the App Store"></a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-8.0%2B-3a2414?style=flat-square" alt="Android 8.0 or newer">
  <img src="https://img.shields.io/badge/iOS_and_iPadOS-18.5%2B-3a2414?style=flat-square" alt="iOS and iPadOS 18.5 or newer">
  <img src="https://img.shields.io/badge/Kotlin-Compose_Multiplatform-3a2414?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin and Compose Multiplatform">
  <a href="https://github.com/element4life3/vmote/actions/workflows/tests.yml"><img src="https://img.shields.io/github/actions/workflow/status/element4life3/vmote/tests.yml?branch=main&label=tests&style=flat-square" alt="Test status"></a>
</p>

# VMote

**A Wi-Fi remote for Valerion projectors.** VMote turns your phone or tablet into a remote with
big, easy-to-hit keys, plus the controls the physical remote buries in menus: picture modes for
what's playing, lens zoom and focus, scenes, and a live status readout of the signal, audio
format, laser and temperatures.

It's free, with no ads and no account. VMote talks only to the projector on your own network.

<p align="center">
  <img src="docs/readme/screens.png" alt="VMote's Remote, Picture, Scenes and Status screens" width="100%">
  <br><a href="docs/screenshots.md">See every screen on phone, foldable and tablet</a>
</p>

## Contents

- [What it does](#what-it-does)
- [What you need](#what-you-need)
- [Help and guides](#help-and-guides)
- [How it's built](#how-its-built)
- [Project layout](#project-layout)
- [Building it](#building-it)
- [Feedback and support](#feedback-and-support)
- [License](#license)

## What it does

- **Finds the projector** on your Wi-Fi, reconnects if its address changes, and signs in with
  the projector's security code when one is set.
- **Remote:** power, D-pad, volume, inputs and hold-to-repeat keys. On Android, your phone's
  own volume buttons work too.
- **Picture:** picture modes named the way your projector names them for SDR, HDR10, HDR10+
  and Dolby Vision, aspect ratios, laser brightness, gamma, color temperature and more.
  Settings the current video format doesn't allow are shown as locked.
- **Scenes:** one tap sets several picture settings at once, like a Movie night or Sports setup.
- **Lens:** zoom and focus, plus lens shift on the VisionMaster Max.
- **Status:** what's playing ("4K HDR10 · Dolby Atmos"), plus fan speed, laser level and
  temperatures, refreshed every few seconds.
- **Every screen size:** phones, tablets and foldables each get their own layout, from a
  compact remote on a cover screen to a full control deck on a tablet.
- **Six color themes.**

## What you need

- A Valerion projector with **AWOL Link** turned on
  (All Settings → Inputs → External Inputs → AWOL Link).
- The projector and your device on the same network.
- Android 8.0 or newer, or iOS or iPadOS 18.5 or newer.

VMote can only change what AWOL Link offers. If a setting isn't in VMote, AWOL Link doesn't
give apps access to it yet.

## Help and guides

| | |
|---|---|
| [**Screenshots**](docs/screenshots.md) | Every screen on phone, foldable and tablet |
| [**Fixing common problems**](docs/troubleshooting.md) | VMote can't connect, won't power on, or a setting is locked |
| [**Which projectors work**](docs/protocol/compatibility.md) | What works on each VisionMaster model |
| [**What's new**](CHANGELOG.md) | Every version, newest first |
| [**AWOL Link field notes**](docs/protocol/field-notes.md) | For developers: how the projectors really behave, measured on real hardware |
| [**Fake projector**](tools/fake-projector/) | For developers: test your own remote or integration without a projector |

## How it's built

- **Kotlin and Compose Multiplatform.** The projector protocol, status decoding, scenes, the
  view model and the screens themselves live in one shared module, so Android and iOS run the
  same code. Each platform supplies only its sockets, settings storage, camera and permissions.
- **The projector's own protocol.** VMote speaks AWOL Link, a PJLink-style text protocol over a
  TCP session on port 4352, found with a UDP broadcast search. Every command and reply is
  checked against the manufacturer's tables in [`docs/protocol/`](docs/protocol/).
- **Waking from standby** with a Wake-on-LAN packet. That needs the projector's MAC address,
  which you can type or scan with the camera: on-device text recognition reads the projector's
  About screen and picks out the right address.
- **Layouts that fit the screen.** The Status tab measures itself and shares out the spare
  space so it fits without scrolling on phones of any height, cover screens included.
- **Tested.** More than 550 unit tests cover the protocol, decoding, layout math and settings,
  and run on both Android and iOS. [GitHub Actions](.github/workflows/tests.yml) runs them on
  every push.

## Project layout

| Path | What's in it |
|---|---|
| [`shared/`](shared/) | The app itself: protocol, view model and every screen, shared by both platforms |
| [`app/`](app/) | The Android app: sockets, storage, camera and permissions |
| [`iosApp/`](iosApp/) | The iPhone and iPad app: the Xcode project that hosts the shared code |
| [`tools/fake-projector/`](tools/fake-projector/) | Stand-in projectors for testing without the real one |
| [`docs/protocol/`](docs/protocol/) | AWOL's command tables, plus field notes on how real projectors behave |
| [`docs/superpowers/`](docs/superpowers/) | Design notes: the thinking behind each larger feature |
| [`docs/`](docs/) | The help guide, store listings, release notes and screenshots |

## Building it

**Android**

```sh
./gradlew :app:assembleDebug
```

Or open the project in Android Studio and run the `app` configuration.

**iPhone and iPad** (needs a Mac with Xcode and [XcodeGen](https://github.com/yonaskolb/XcodeGen))

```sh
./gradlew :shared:linkDebugFrameworkIosSimulatorArm64
cd iosApp && xcodegen
open VMote.xcodeproj
```

**Tests**

```sh
./gradlew :shared:testAndroidHostTest
```

**No projector?** [`tools/fake-projector/`](tools/fake-projector/) stands in for one in the
Android emulator or the iOS Simulator.

## Feedback and support

- **Something not working?** Start with [Fixing common problems](docs/troubleshooting.md).
- **Questions, bugs or ideas:** use Send feedback in the app's Settings, or email
  [vmote.remote@gmail.com](mailto:vmote.remote@gmail.com).
- **On GitHub:** [report a bug, or tell me how VMote works on your model](https://github.com/element4life3/vmote/issues/new/choose).
  Reports from Plus, Plus2, Pro and Pro2 owners are especially welcome.
- **Say thanks:** VMote is free and always will be. If it's made your movie nights easier,
  there's a tip jar at [ko-fi.com/vmote](https://ko-fi.com/vmote).

## License

The source is public so you can see how VMote works. It isn't open source: no license is
granted, and all rights are reserved. © Michael Konieczki.

---

VMote is an independent app by Michael Konieczki ([michaelkonieczki.com](https://www.michaelkonieczki.com)).
It is not made, endorsed or supported by Valerion or AWOL Vision. Valerion is a trademark of its
owner, used here only to describe compatibility.
