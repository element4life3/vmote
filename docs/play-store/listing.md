# VMote: Play Store listing (draft)

Worded so VMote reads as an independent app that *works with* Valerion projectors, never as
Valerion's own. Keep "Valerion" out of the app name and icon; mention it only to say what VMote
controls.

## App name (max 30)

VMote: Projector Remote

## Short description (max 80)

Unofficial Wi-Fi remote for Valerion projectors: picture modes, lens and status.

## Full description (max 4000)

<!-- Paste exactly as below: no hard line breaks inside paragraphs. -->

VMote turns your phone into a remote for your Valerion projector over your home Wi-Fi, with big, easy-to-hit keys for every control.

Needs AWOL Link turned on (All Settings → Inputs → External Inputs → AWOL Link) and the projector on the same Wi-Fi network as your phone.

FIND AND CONNECT
• Finds your projector on your Wi-Fi automatically, or enter its IP address
• Reconnects automatically if the projector's IP address changes
• Supports the projector's AWOL Link security code

REMOTE
• Power on from standby, and hold to turn off
• D-pad, OK, back, home, menu and settings keys
• Hold an arrow or volume key to repeat it
• Volume and mute, with the projector's mute state shown
• Use your phone's volume buttons to change the projector's volume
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
• The app icon changes to match your theme
• See your projector's firmware version and send feedback right from Settings

WORKS ON ANY PHONE, GREAT ON FOLDABLES
• Big, soft-touch keys that are easy to hit without looking
• Swipe left or right to move between tabs
• On foldables, a compact remote on the cover screen and a full control deck when you unfold

SETUP TIP
To turn the projector on from standby, VMote needs its MAC address, found on the projector under All Settings → System → About → Status. You can type it or scan it with the camera. Waking works when the projector is on Wi-Fi.

PRIVACY
No accounts and no ads. VMote talks only to your projector on your own network. The optional camera scan reads the MAC address on your phone, and images are never saved or sent.

VMote is an independent app. It is not made, endorsed or supported by Valerion or AWOL Vision. Valerion is a trademark of its owner. It is used here only to describe compatibility.

## Category and tags

- Category: Tools (alternative: Video Players & Editors, which is less accurate)
- Tags: remote control, projector

## Contact details

- Email: vmote.remote@gmail.com (shown publicly)
- Website: optional
- Privacy policy: https://element4life3.github.io/vmote-privacy/

## Graphics

- App icon: 512 × 512 PNG (`graphics/vmote-play-icon-512.png`)
- Feature graphic: 1024 × 500 PNG (`graphics/vmote-feature-graphic.png`)
- Phone screenshots (`graphics/screenshots/phone_*.png`, 1080 × 1920, in upload order): remote, picture,
  scenes (the editor), advanced, lens, status, themes (Settings in Midnight), find. Play allows 8; the Forest Remote
  shot was dropped for Scenes in 1.8. For 1.9 (2026-10-16) remote, scenes, status, tablet remote and tablet status were
  recaptured (shorter SOUND key, Audio row, clean Wi-Fi icon) and pasted into the existing frames. Taken on a Pixel 9 Pro XL
  emulator against a fake projector playing HDR10 (Gamma Locked, tone mapping Low), and framed, since modern phones are
  taller than Play's 2:1 limit.
- Tablet screenshots (`graphics/screenshots/tablet_*.png`, 1920 × 1080): unfolded Fold, framed 16:9 with
  captions (Play requires 16:9 or 9:16 screenshots). 7-inch slot = 3 picture (with Scenes), 4 status; 10-inch slot =
  1 remote, 2 advanced, 5 settings (Violet). Keep the two slots DIFFERENT: on a large screen Play shows both sets in one row,
  so the same images in both slots appear twice.
- 1.13 (2026-10-28): all five tablet shots recaptured for the new layouts (split Remote, tabs along the bottom when an
  unfolded foldable is upright, new readings, version 1.13) on the Pixel Fold emulator (2076 × 2152, the frames' screen
  size: 897 × 930 at (903, 75), corner radius 41) in demo mode (12:00), from a release build against a fake projector
  reached as 192.168.68.71, and pasted into the existing frames. Uploaded to Play as v113-tablet_*.png.
- 1.14 (2026-11-01): phone_8_find recaptured with the "Before you search" checklist on the Pixel 9 Pro XL emulator
  (1344 × 2992; the frame's screen is 680 × 1514 at (200, 386), corner radius 55), status bar kept from the old shot.
