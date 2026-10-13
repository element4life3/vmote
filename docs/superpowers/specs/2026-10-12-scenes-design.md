# Scenes: design

Agreed in brainstorming on 2026-10-12 (for 1.8). Mockups: https://claude.ai/artifact/SFFjpYpSRifGXPv74EiyjU
(source: `docs/superpowers/mockups/2026-10-12-scenes-mockups.html`). "Scenes" is the working name
("presets" is taken by volume presets).

## Goal

One tap sets several projector settings at once. A viewer who watches sports, or settles in for a film, sets their
picture up once as a scene and taps it from then on, instead of tapping five or six settings each time.

Nothing here may be tied to the user's own projector: other owners use VMote with other models, regions and menu
languages.

## Turning it on

Settings gets a **Scenes** switch next to Volume presets, **on by default** (user 2026-10-13, so people find it; changed from off),  with the line "Buttons on the Picture tab that
change several settings in one tap, like a Sports or Movie night setup." Stored in DataStore like
`volume_presets_enabled` (a missing value reads as on, so people updating see the card too). Turning it off hides the
card but keeps the scenes, and is remembered.

## The Scenes card (Picture tab)

The last card on the Picture tab, under Aspect ratio, folded and unfolded.

- **No scenes yet:** the "SCENES" title and one dashed-outline **+ New scene** key in the key grid, as in mockup 1
  (user 2026-10-13; the first build's accent text was too small to spot). It must not make the folded tab scroll where
  it doesn't scroll today: on the Fold 6 cover screen the Picture keys give up 2dp (50dp) for it. On smaller phones the tab already scrolls (accepted in 1.7) and may scroll a little more.
- **With scenes:** title row with a small **Edit** key (32dp) on the right; one key per scene in the order made, then a dashed **+ New** key, in
  the Picture tab's key grid (3 columns folded, 4 unfolded). More than fits one row wraps to more rows; the tab may then
  scroll (user, 2026-10-12). Keys use the tab's adaptive key size; `CompactLayoutFitTest` gains the card.
- **Tap** applies the scene (below). The key highlights while it applies. **Long-press** or **Edit** opens the editor.
- Projector off or unreachable: the keys dim like every other key, and a tap shows the existing "turn it on" message;
  nothing is sent.

## The scene editor

A full-screen sheet: a name field, then two cards. Every choice starts as **Don't change**, and a scene sets only what
it names.

1. **Picture mode, by what's playing:** one row per format (SDR, HDR, HDR10+, Dolby Vision), each with a picture mode
   picker. SDR also has **Gamma** (2.0, 2.2, 2.4, BT.1886); HDR also has **Tone mapping** (Off, Low, High; "HDR10
   only"). Their rows use the Advanced tab's names, "Gamma" (note "SDR only") and "Tone mapping" (note "HDR10 only"), placed
   right under their format's row. These follow `AdvancedLocks.kt`: gamma works only in SDR, tone mapping only in HDR10.
2. **Every format:** Color temperature, Laser brightness (0-10), Enhanced black level, Motion enhancement, Aspect
   ratio ("HDMI only"; the ten values of `ASPECT_RATIOS`).

**Rows, not dropdowns.** Each setting is a full-width row (at least 52dp tall) with its name on the left and its
choice on the right (muted when Don't change, in the accent otherwise), then a clear arrow button (a 22dp chevron in a 34dp round key-colored badge, pointing down when closed and up when open). Tapping a row opens the same keys the app uses
on the Picture and Advanced tabs, with **Don't change** as the first key; tapping a key picks it and closes the row.
One row is open at a time. Keys are three to a row in every row, all the same size (user 2026-10-13). Laser brightness
uses the Advanced tab's stepper (−, the bar, +; a tap on the bar picks that level; from Don't change, − or + starts at
5) and stays open while it's adjusted. Aspect ratio shows the anamorphic ratios under a small "Anamorphic lens" heading,
without an "Ana." prefix, as on the Picture tab. Mockup: the editor in the mockup link above.

**Unsaved work is safe** (user 2026-10-13, after losing a scene to a swipe): the editor can't be swiped down or
closed by a tap outside it. Back, or another scene's key at the top, with unsaved changes shows "Discard your changes to
this scene?" with Discard and Keep editing; with no changes they just go. Cancel closes without asking.

Save, and Delete scene (with an in-sheet confirm). A scene needs a name (trimmed, non-empty, at most 12 characters, so every name fits a key at full size on the Fold cover; user 2026-10-12)
and at least one setting that isn't Don't change. No limit on the number of scenes beyond what's sensible to store.

**Picture mode names.** The pickers show each format's modes with no label saying where the names came from (user:
it must be invisible):
- VMote remembers each format's `%3PICL` list per projector the first time that format plays (DataStore, like the
  game sightings, and cleared with them in `forgetModel`). A remembered format's picker shows those names.
- A format not seen yet shows AWOL's standard names (`AwolCommand` SDR/HDR/HDR10+/Dolby Vision lists).
- When a format's list is first learned, any standard name saved in a scene for that format that isn't in the list is
  rewritten to its equivalent if it has one (below). The editor then shows the projector's own name.

When a format's chosen mode is a game mode (`isGameMode`), its row shows "HDMI only" under the format name, like
Aspect ratio, because built-in apps don't offer game modes.

**Made ahead of time.** The editor never depends on what's playing: every format and setting can be set at any time,
and saving sends nothing to the projector. Only tapping a scene applies it, to whatever is playing then.

Pickers show key labels as on the Picture tab (prefix dropped, FILMMAKER MODE → Filmmaker) and store the full name.

## Applying a scene

1. Read what's playing now: the format from the live picture list (`pictureListGroup` of the current `%3PICL`), else
   `pictureGroupOf(PICT, SINF)`; the source from `INPT`/`SINF`.
2. **Picture mode first**, because switching mode loads that mode's own stored values for the other settings.
   Measured on the Max 2026-10-12 (SDR, built-in app): in Sports, LASL 8→7, CLTP 2→3, ENBL 2→1, MOTN 4→3, GAMA 1→2;
   switching to Standard read LASL 10, CLTP 2, ENBL 0, MOTN 2, GAMA 1 (Standard's own); back to Sports read 7, 3, 1,
   3, 2. So every one of these is remembered per picture mode, color temperature included, and a scene's values
   become that mode's stored values (as a manual tap does today). Then gamma (SDR only), tone
   mapping (HDR10 only), color temperature, laser, black level, motion, aspect ratio.
3. **Name matching for the picture mode**, against the live list for what's playing:
   - the saved name is in the list → send it;
   - else a known equivalent is (Vivid ↔ Dynamic, Theater ↔ Cinema, in each format's prefixed form; AWOL confirmed
     2026-10-09 that these are regional names for the same mode) → send that;
   - else skip it, with the reason.
   With no live list (the projector doesn't answer PICL), fall back to today's handling (`withPictureModeName`).
4. **Skip what can't apply right now, without sending:** gamma outside SDR, tone mapping outside HDR10, aspect ratio
   when `aspectRatioLocked`. A format's mode set to Don't change sends nothing.
5. **One at a time:** send a setting, wait for its reply (`REPLY_TIMEOUT_MS`), then the next. A refused setting (ERR2,
   ERR3) is noted and the rest continue. A picture mode ERR4 goes through the existing read-back check
   (`PICTURE_RECHECK_DELAY_MS`) and counts as set if it took.
6. **One message at the end:** "Sports: set 6 settings." plus, if any, "Skipped aspect ratio (HDMI only)." "Picture mode
   skipped: game modes need an HDMI source." (a game mode in a built-in app), or "Picture mode skipped: this projector
   has no Dolby Vision Game. Edit the scene to pick another."
7. The keys on the Picture tab update from the read-backs, as for single taps.

**Interruptions.**
- The connection drops partway → stop; "Sports was interrupted. Tap it again to finish." Re-sending is safe: a value
  the projector already has changes nothing.
- Another scene is tapped while one applies → the first stops and the new one starts.
- A single setting key tapped while a scene applies → the scene stops after its current command; the tap goes through.

## Storage

Scenes as a small JSON list in DataStore (`scenes`): name, and per field either a value or absent (Don't change). Kept
when the projector changes (they're the owner's, and names are matched at apply time). Learned picture lists:
`picture_lists`, per format, cleared in `forgetModel`.

## Out of scope

- A scene for the Remote tab (input, volume): Picture tab settings only.
- Saving what's on now into a scene (option A in brainstorming; the user chose to pick each setting).
- Sharing scenes between phones.
- Collecting projector data from users. **Follow-up after Scenes (user, 2026-10-12):** Send feedback's email gains a
  short block the sender can see before sending: model, firmware, the picture mode lists learned per format, and the
  %3SINF codes seen. No server and no automatic collection (the privacy policy promises VMote talks only to the
  projector).

## Testing

- **Unit (JVM):** scene JSON round-trip and unknown fields; Don't change sends nothing; order (picture mode first);
  name matching (exact, Vivid ↔ Dynamic, Theater ↔ Cinema in SDR, HDR, HDR10+, no match → skip with message); skips
  for gamma/tone mapping/aspect by format and source; learned-list rewrite of standard names; message text; a refusal
  mid-scene continues; interruption and a second scene cancel the first; empty-card and one-row layouts in
  `CompactLayoutFitTest` (empty card adds no scroll on the Fold cover).
- **Emulator** (fake projector): editor, empty and full card, folded and unfolded, apply in SDR and HDR, a skip.
- **The user's Max on the Fold:** a scene in SDR and HDR on HDMI and in a built-in app; the measurement in step 2.
- **Joe's Plus** (after release): a scene saved before HDR played switches to HDR Cinema.
