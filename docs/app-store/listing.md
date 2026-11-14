# VMote: App Store listing (draft)

The iPhone and iPad listing. Based on the Play listing (`docs/play-store/listing.md`), minus what the
Apple app doesn't have (volume buttons, the app icon following the theme) and without naming other
platforms, which Apple doesn't allow. Same rule as Play: VMote *works with* Valerion projectors and
is never presented as Valerion's own.

## Name (max 30)

VMote: Projector Remote

## Subtitle (max 30)

Unofficial Valerion remote

## Promotional text (max 170; can change without a new build)

Control your Valerion projector from your iPhone or iPad: big keys, picture modes for what's playing, lens zoom and focus, and a live status readout.

## Keywords (max 100, comma separated; no need to repeat words from the name)

valerion,visionmaster,laser,home theater,cinema,hdr,dolby vision,wifi,lens,focus,picture mode,pjlink

## Description (max 4000)

VMote turns your iPhone or iPad into a remote for your Valerion projector over your home Wi-Fi, with big, easy-to-hit keys for every control.

Needs AWOL Link turned on (All Settings → Inputs → External Inputs → AWOL Link) and the projector on the same Wi-Fi network as your device.

FIND AND CONNECT
• Finds your projector on your Wi-Fi automatically, or enter its IP address
• Reconnects automatically if the projector's IP address changes
• Supports the projector's AWOL Link security code

REMOTE
• Power on from standby, and hold to turn off
• D-pad, OK, back, home, menu and settings keys
• Hold an arrow or volume key to repeat it
• Volume and mute, with the projector's mute state shown
• Optional volume presets for the projector's built-in speakers: a LEVEL key steps through up to five volume levels you choose
• Home screen, HDMI 1, HDMI 2 and HDMI 3 inputs, with the current one highlighted

PICTURE AND ADVANCED
• Picture modes for what's playing (SDR, HDR, HDR10+ or Dolby Vision), named the way your projector names them, with the active one highlighted
• Aspect ratio: Auto, 4:3, Zoom, 16:9, 21:9, 32:9 and the anamorphic modes
• Laser brightness, enhanced black level, motion enhancement
• Gamma, color temperature and tone mapping
• Settings the current video format doesn't allow are marked Locked
• Scenes: one-tap buttons that set several picture settings at once, like a Sports or Movie night setup, with a picture mode for each video format
• Zoom and focus, plus lens shift on the VisionMaster Max, with their own D-pad

STATUS AT A GLANCE
• Input, signal resolution and frame rate
• HDR format, color depth, color format and color primaries
• Audio format, like Dolby Atmos, DTS:X or PCM
• Picture mode, laser level, fan speed and temperatures

MAKE IT YOURS
• Six color themes: Cinema, Midnight, Forest, Crimson, Violet and Slate
• See your projector's firmware version and send feedback right from Settings

MADE FOR IPHONE AND IPAD
• Big, soft-touch keys that are easy to hit without looking
• Swipe left or right to move between tabs
• On iPad, the remote, picture and advanced controls share one screen
• Layouts for iPhone Duo, folded and unfolded

SETUP TIP
To turn the projector on from standby, VMote needs its MAC address, found on the projector under All Settings → System → About → Status. You can type it or scan it with the camera. Waking works when the projector is on Wi-Fi.

PRIVACY
No accounts and no ads. VMote talks only to your projector on your own network. The optional camera scan reads the MAC address on your device, and images are never saved or sent.

VMote is an independent app. It is not made, endorsed or supported by Valerion or AWOL Vision. Valerion is a trademark of its owner. It is used here only to describe compatibility.

## Details

- Primary category: Utilities
- Price: Free
- Age rating: 4+ (answer "None" throughout the questionnaire)
- Copyright: 2026 Michael Konieczki
- Support URL: https://www.michaelkonieczki.com/vmote/
- Marketing URL: https://www.michaelkonieczki.com/vmote/
- Privacy policy URL: https://element4life3.github.io/vmote-privacy/
- App privacy answers: Data Not Collected

## Screenshots

- iPhone 6.9" (1320 × 2868, iPhone 17 Pro Max simulator): required.
- iPad 13" (2064 × 2752, iPad Pro 13-inch simulator): required, since the app runs on iPad.
- iPhone Duo: optional.
- Taken against the fake projector (`tools/fake-projector`), opening each tab with VMOTE_TEST_TAB.

## Notes for App Review (draft)

VMote controls a Valerion home theater projector over the local Wi-Fi network, so most of the app
needs that hardware. Without a projector, the app shows its search screen. A demo video of the app
controlling a projector is attached. The app asks for Local Network access to find and control the
projector, and for the camera only if the user chooses to scan the projector's MAC address.
