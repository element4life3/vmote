# Picture modes from the projector: design

Approved in brainstorming on 2026-10-09 (for 1.7). Mockups: `docs/superpowers/mockups/2026-10-09-picture-tab-mockups.html`
(also published at https://claude.ai/artifact/Wj6JJQ9J6JutNCU21CMAZY). Pick what's playing, Max or Plus names, and
the unfolded layout; the user chose **Aspect ratio below**.

## Goal

Every owner sees their own projector's picture modes, under its own names, with the one that's on lit up, and
without false errors. Today VMote hard-codes AWOL's names, so:

- A **VisionMaster Plus** (tester Joe) calls Vivid "Dynamic" and Theater "Cinema" / "HDR Cinema". Nothing lights
  up for those modes, and tapping Vivid or HDR Theater answers "PICT: Invalid Parameter".
- **HDR has a Filmmaker mode** with the same name as SDR's (`FILMMAKER MODE`). VMote only shows it under SDR. In
  1.7 as built, a Filmmaker reading also makes VMote think SDR is playing, so it would lock every HDR mode while
  HDR plays.
- Some switches that work answer **ERR4 ("Device malfunction")**: Filmmaker during HDR and SDR Sports on Joe's
  Plus, and every switch on the Home screen on the user's Max. VMote shows it as an error.
- The Italian tester's Max says "Cinema" for SDR but "HDR Theater" for HDR. VMote 1.4 learned to switch the SDR
  name; that must keep working.

AWOL (2026-10-09) confirmed that Cinema and Theater are a regional naming difference with identical settings, and
that apps should send whatever name the projector shows. Nothing here may be tied to the user's own unit: other
owners use VMote with their own projectors.

## What we measured

On the user's VisionMaster Max (firmware V0000.01.00E.Q0718), 2026-10-09. `%3PICL ?` is in AWOL's sheet ("Picture
modes:") and VMote has never used it.

| Playing | `%3PICL ?` answer |
|---|---|
| SDR, built-in app | `Vivid,Standard,Sports,Energy Saving,Theater,FILMMAKER MODE` |
| SDR, HDMI 2 | `Vivid,Standard,Sports,Energy Saving,PC/Game,Theater,FILMMAKER MODE` |
| HDR10, HDMI 2 | `HDR Vivid,HDR Standard,HDR Sports,HDR Energy Saving,HDR Game,HDR Theater,FILMMAKER MODE,IMAX Mode` |
| HDR10, built-in app (2026-10-10) | `HDR Vivid,HDR Standard,HDR Sports,HDR Energy Saving,HDR Theater,FILMMAKER MODE,IMAX Mode` |
| Dolby Vision, built-in app (2026-10-10) | `Dolby Vision Bright,Dolby Vision Dark,Dolby Vision Custom` |
| HDR10+, built-in app (Prime Video, 2026-10-10) | `HDR10+ Vivid,HDR10+ Standard,HDR10+ Theater` |

So `PICL` lists **only the modes usable right now**, in the projector's menu order and under its own names: only the
playing format's group, and no game mode in a built-in app (matching the 2026-10-05 finding that built-in apps
refuse every game mode). The Max has HDR Filmmaker too.

Joe's Plus menu (not yet read over the network): SDR Dynamic, Standard, Sports, Energy Saving, PC/Game, Cinema,
FILMMAKER MODE; HDR Dynamic, Standard, Sports, Energy Saving, Game, Cinema, FILMMAKER MODE, IMAX Mode; Dolby Vision
Bright, Dark, Custom (no Game).

2026-10-10, **nothing playing** (Home screen, `INPT=30`, `SINF=0*0p@0Hz ...`): `PICL` still answers the SDR
built-in-app list, `Vivid,Standard,Sports,Energy Saving,Theater,FILMMAKER MODE`. Switching modes there **works but
answers ERR4**: Sports → Standard → Sports each answered `%3PICT=ERR4`, and each read back as the mode sent. Re-sending
the current mode (Sports) also answered ERR4. So the false ERR4 isn't Plus-only.

Dolby Vision and HDR10+ names keep their prefixes in `PICL`, so the format rule holds for every format. Every
built-in-app list drops its game mode. (`%3SINF`'s HDR field read 1 for HDR10, 3 for HDR10+, 4 for Dolby Vision.)

## Picture tab

Shows **only the playing format's modes**. Folded and unfolded, top to bottom:

1. A hint line: **"Showing modes for what's currently playing"** (accent dot, small muted text).
2. **Picture mode card**, outlined in the accent like today's playing group: title = the format (SDR, HDR, HDR10+,
   Dolby Vision), "● Now playing" on the right, the source under it ("HDMI 2", "Built-in app"). One key per listed
   mode, in the projector's order; the mode that's on is lit. Folded: 3 columns (4 when there are 4 modes).
   Unfolded: 4 columns.
3. When the source isn't HDMI and the list has no game mode: **"Game modes need an HDMI source."** under the keys
   (muted, like a lock reason). Not shown when this projector has played that format on HDMI before without listing
   a game mode (a Plus in Dolby Vision has none to miss). VMote remembers, per format, whether a game mode was ever
   listed on HDMI (DataStore, cleared with the model in `forgetModel`).
4. **Aspect ratio card**, inline (the drawer goes away): title, the current ratio on the right; keys Auto, 4:3, Zoom,
   16:9, 21:9, 32:9, then an "Anamorphic lens" label and 16:9, 2.39:1, 1.85:1, 2.0:1. The current one is lit. Off
   HDMI or with no signal (`aspectRatioLocked`), the keys dim, the title row says "Locked", the line under it says
   "Only works while watching an HDMI source.", and a tap shows `ASPECT_RATIO_LOCKED_MESSAGE` instead of sending.
   Folded: 3 columns, then 4. Unfolded: 6 on one row, then 4.

Unfolded, both cards span the full width, aspect ratio **below** the modes.

**Nothing playing:** the projector treats the Home screen as SDR and lists the SDR modes, and they work, so the tab
shows them like any SDR source, with "Home screen" as the source (input 30 with no signal). Only when there is no list
at all and the format can't be told does the card say "Nothing is playing" / "Picture modes appear here when
something plays."

## Where the list comes from

- `%3PICL ?` joins `PictureQueries` and the unfolded Remote tab's queries (its Picture mode panel already shows only
  the playing group and must follow the same list). Parsed as a comma-separated list, trimmed, blanks dropped.
- **Format of the list:** any name starting `Dolby Vision ` → Dolby Vision; `HDR10+ ` → HDR10+; `HDR ` or
  `IMAX Mode` → HDR; otherwise SDR. Checked over the whole list, so `FILMMAKER MODE` in an HDR list is HDR.
- **Key label:** the name minus its format prefix (`HDR Cinema` → Cinema, `Dolby Vision Dark` → Dark); `FILMMAKER
  MODE` → Filmmaker; anything else exactly as sent (a future name still shows and works).
- **Tap:** sends `%3PICT <name exactly as listed>`.
- **Lit:** the key whose name equals the `%3PICT` reading.
- The picture-mode locks (`pictureModeLock`) aren't needed with a list: everything listed works. They stay for the
  fallback below.
- Everywhere else VMote names the current mode (Status tab) uses the same label rule, so "HDR Cinema" reads
  "Cinema" there too. The playing format there comes from the list when there is one, then `pictureGroupOf` as
  today.

## When the projector doesn't answer PICL

Older firmware or another model may answer ERR or nothing. Then, for that connection, VMote works as 1.7 does today
with the new layout: AWOL's modes for the playing format (from `pictureGroupOf`), with the game and format locks, and
the SDR Cinema switch (`usesCinema`, `withPictureModeName`). The Italian tester's case gets its own test: a Max that
reports `Cinema` in SDR and `HDR Theater` in HDR shows Cinema in SDR, Theater in HDR, and sends each name correctly,
both with and without `PICL`.

## The false "Device malfunction"

When a picture-mode set answers ERR4, VMote doesn't show it straight away. It reads `%3PICT ?` back; if the reading
is the mode just sent, it stays silent. Otherwise it shows "The projector couldn't switch to that picture mode."
ERR2 keeps `PICTURE_MODE_REFUSED_MESSAGE`.

## Store listing and tester email

- Retake the 1.7 screenshots that show the Picture tab (`phone_2_picture`, `tablet_3_picture`); "Every picture mode,
  with the one playing highlighted" / "Every picture mode, one tap away" become something like "Your projector's
  picture modes, for what's playing". `listing.md`'s "Locked, with the reason" line changes to match.
- The 1.7 email's "Picture modes that explain themselves" section becomes "Picture modes for what's playing"
  (text in the mockup), with a new screenshot, ending with the question to testers: do they prefer only the playing
  format's modes, or every format with the unusable ones faded out?

## Testing

- **Unit (JVM):** PICL parsing (spaces, blanks, unknown names); format of a list, including `FILMMAKER MODE` in an
  HDR list; labels; which key is lit; the game-mode line (off HDMI, remembered HDMI sightings); the fallback when
  PICL errors; the Italian Max with and without PICL; Plus names (Dynamic, Cinema, HDR Cinema); the ERR4 read-back
  (silent when it took, message when not); aspect ratio keys locked off HDMI. `CompactLayoutFitTest` updated for the
  new tab (only one mode card now, plus the aspect ratio grid).
- **Emulator** (stand-in projector): each state from the mockup, folded and unfolded, ordinary phone sizes included.
- **The user's Max on the Fold:** SDR and HDR on HDMI and in a built-in app, aspect ratio on and off HDMI, Filmmaker
  in HDR, the Remote tab's picture panel.
- **Joe's Plus** (after 1.7 reaches testers, or a test build if he's willing): Dynamic and Cinema light up and work,
  HDR Filmmaker, no false ERR4 message.

## Out of scope

- Showing other formats' modes (the user chose only the playing one; the email asks testers).
- A per-model name table: `PICL` makes it unnecessary.
- Advanced tab locks (gamma, tone mapping) stay as they are.
