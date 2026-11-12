<p align="center">
  <img src="docs/play-store/graphics/vmote-feature-graphic.png" alt="VMote: your projector remote, right on your phone" width="720">
</p>

# VMote

**A Wi-Fi remote for Valerion projectors, built for foldables.** VMote turns your phone into a
remote with big, easy-to-hit keys, plus the controls the physical remote buries in menus:
picture modes for what's playing, lens zoom and focus, scenes, and a live status readout of
the signal, audio format, laser and temperatures.

<a href="https://play.google.com/store/apps/details?id=com.mkonieczki.vmote">Get it on Google Play</a>

<p align="center">
  <img src="docs/play-store/graphics/screenshots/phone_1_remote.png" alt="Remote" width="240">
  <img src="docs/play-store/graphics/screenshots/phone_2_picture.png" alt="Picture modes" width="240">
  <img src="docs/play-store/graphics/screenshots/phone_6_status.png" alt="Status" width="240">
</p>

## What it does

- **Finds the projector** on your Wi-Fi, reconnects if its address changes, and signs in with
  the projector's security code when one is set.
- **Remote:** power, D-pad, volume (including your phone's own volume buttons), inputs, and
  hold-to-repeat keys.
- **Picture:** picture modes named the way your projector names them for SDR, HDR10, HDR10+
  and Dolby Vision, aspect ratios, laser brightness, gamma, color temperature and more.
  Settings the current video format doesn't allow are shown as locked.
- **Scenes:** one tap sets several picture settings at once.
- **Status:** what's playing ("4K HDR10 · Dolby Atmos"), plus fan speed, laser level and
  temperatures, refreshed every few seconds.
- **Foldables:** a compact remote on the cover screen and a full control deck when unfolded.
- **Six color themes**, and the app icon follows the theme.

No accounts and no ads: VMote talks only to the projector on your own network.

## How it's built

- **Kotlin and Compose Multiplatform.** The projector protocol, status decoding, scenes, the
  view model and the screens themselves live in a shared module ([`shared/`](shared/)); the
  Android app ([`app/`](app/)) supplies its sockets, settings storage, camera and permissions.
- **The projector's own protocol.** VMote speaks AWOL Link, a PJLink-style text protocol over a
  TCP session on port 4352, found with a UDP broadcast search. Every command and reply is
  checked against the manufacturer's tables in [`docs/protocol/`](docs/protocol/).
- **Waking from standby** with a Wake-on-LAN packet. That needs the projector's MAC address,
  which you can type or **scan with the camera**: on-device text recognition (ML Kit) reads
  the projector's About screen and picks out the right address.
- **Layouts that fit the screen.** The Status tab measures itself and shares out the spare
  space so it fits without scrolling on phones of any height, cover screens included.
- **Tested.** About 600 unit tests cover the protocol, decoding, layout math and settings. A
  [GitLab pipeline](.gitlab-ci.yml) runs them on every push.

## Building it

- Open the project in Android Studio, or run `./gradlew :app:assembleDebug`.
- **No projector?** [`tools/fake-projector/`](tools/fake-projector/) stands in for one in the
  Android emulator.

The projector needs AWOL Link turned on (All Settings → Inputs → External Inputs → AWOL Link)
and must be on the same network as the phone.

---

VMote is an independent app by Michael Konieczki ([michaelkonieczki.com](https://www.michaelkonieczki.com)).
It is not made, endorsed or supported by Valerion or AWOL Vision. Valerion is a trademark of its
owner, used here only to describe compatibility.
