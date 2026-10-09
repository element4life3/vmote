# Volume presets: design

Approved in brainstorming on 2026-10-08. Mockups live in `.superpowers/brainstorm/46070-1791494455/content/`
(`presets-v1.html` for the Settings box and drawer choice, `presets-v2.html` for the folded Remote tab and
Settings page, `presets-v6.html` for the final unfolded Remote tab).

## Goal

Let owners who listen through the projector's built-in speakers jump straight to set volume levels, instead
of tapping VOL many times. The idea came from a tester (seven20p) who watches YouTube on the projector's
speakers without starting his AV receiver.

## What we measured

On the user's VisionMaster Max (firmware V0000.01.00E.Q0718), 2026-10-08:

- With the audio output set to the **built-in speakers**, `%3VOLM <n>` sets the volume to exactly n (each set
  answered `OK` in about 0.1–0.2 s) and `%3VOLM ?` reads it back. 3 → 5 → 8 → 3 all read back as sent;
  10 → 15 → 20 too, and the user muted at 20 because it was too loud.
- With the audio going to an **AV receiver**, every `%3VOLM <n>` only stepped the receiver down 0.5 dB,
  whatever n was (33 presses, including 100).
- `%3VOLM ?` reads a separate level per output (3 for the speakers, 15 for the receiver). It's an ordinary
  number either way, so VMote **can't tell which output is in use**.
- seven20p (VisionMaster Pro 2, same firmware, speakers only) found 5 a whisper, 25 very loud, and 95–100
  rattles the speaker.

Because VMote can't detect the output, presets are an opt-in setting that says plainly it's for the built-in
speakers only.

## Settings: Volume presets box

A new box on the Settings tab, **below Theme** and above About. Settings scrolls; that's fine.

- **Title:** Volume presets.
- **Switch:** "Preset levels", **off by default**.
- **Off:** the switch and this note: "Adds a LEVEL key to the Remote tab that jumps between set volume levels.
  Only for the projector's built-in speakers. With a receiver connected it only turns the receiver down."
- **On:** the switch, the saved levels as chips in order (e.g. `5 · 10 · 15 · 20 · 25`), an **Edit levels**
  button, and "For the projector's built-in speakers only."
- The switch and Edit work while the projector is off (they're app settings, not projector commands), like
  the Theme picker. Nothing in the box dims.

### Edit levels drawer

Pulls up from the bottom, the same kind of drawer as the aspect ratio one.

- **Title:** Volume levels. **Line under it:** "Up to 5 levels, from 1 to 100. Leave a box empty to use fewer."
- **Five number boxes** in a row, filled with the saved levels in order; the rest are empty. They take whole
  numbers only, with the number keyboard. Defaults (first time on): **5, 10, 15, 20, 25**.
- **Empty boxes are skipped wherever they are.** `5 · _ · 15 · _ · 30` saves three levels: 5, 15, 30.
- **Saved levels are sorted low to high**, whatever order they were typed in.
- **Duplicates aren't allowed.** The second box with a repeated number is outlined in the error color and the
  line under the boxes says "10 is already used". Save is disabled until it's fixed.
- **At least one level is required.** With every box empty, the line says "Add at least one level" and Save is
  disabled. (To stop using presets, the owner turns the switch off.)
- **Out of range** (0, or over 100) gets "Levels go from 1 to 100" in the same place, and Save is disabled.
- **Warning box** (amber, always shown): "Over 30 is fairly loud on the built-in speakers. 90–100 could
  potentially damage them over time." Levels over 30 are still allowed: it's the owner's choice.
- **Note:** "For the projector's built-in speakers only. With a receiver connected, levels only turn the
  receiver down."
- **Save** stores the levels and closes the drawer. Swiping the drawer away discards the edits.

## Remote tab: LEVEL rocker

Shown only while the setting is on. With it off, the Remote tab is exactly as in 1.6.

- **Folded:** the bottom row becomes **VOL · LEVEL · SOUND**, same rocker size and spacing as today. It shrinks
  with the rest of the remote on small screens, as VOL and SOUND do now.
- **Unfolded:** **VOL · LEVEL · D-pad · SOUND**. The D-pad and SOUND stay exactly where they are in 1.6; LEVEL
  takes VOL's current place next to the D-pad, and VOL moves one place out to the left. The row is lopsided on
  purpose; nothing re-centers.
- **Look:** a rocker like VOL: ▲ on top, ▼ at the bottom, and in the middle the projector's **current volume
  number** (smaller than the first mockup, accent color) above the word LEVEL. "—" until the first reading.
- **▲** sends `%3VOLM` with the next saved level **above** the current volume; **▼** the next one **below**.
  Between levels (e.g. 12 with levels 10 and 15), ▲ goes to 15 and ▼ to 10. With no reading yet, either key
  goes to the **lowest** level, the quietest choice.
- **At the ends:** at or above the highest level, ▲ sends nothing and shows "Already at the highest level";
  at or below the lowest, ▼ shows "Already at the lowest level".
- **One level per press. No hold-to-repeat**, so a held key can't climb to loud.
- After a press, the number shows the level just sent until the next reading confirms it (the same pattern as
  the laser level), so it responds instantly.
- **While the projector is off** it dims and a tap says why, like every other key.
- **TalkBack:** "Volume level, 10. Next level up" / "Next level down".

### Noticing a receiver (added 2026-10-08)

Measured with the audio going to the AV receiver: `%3VOLM 5` answered OK but `%3VOLM ?` still read 18. With the
built-in speakers the read-back is always the level sent. So after a LEVEL press, if the read-back (the reading after
the set's OK) isn't the level sent, VMote says "Volume levels only work with the projector's built-in speakers. It
looks like your sound goes to a receiver." and fades LEVEL like a locked key; taps then show that message and send
nothing. It unlocks when the volume reading changes (each output keeps its own level, so switching back to the
speakers shows up) or when VMote reconnects. The first press can't be avoided: it still steps the receiver down once.
While a LEVEL press waits for the projector's answer (up to ~0.8 s measured), further presses send nothing (for at
most 3 s), so quick taps can't step a receiver down several times before it's noticed. On the speakers, quick double
taps count as one step.

### Reading the volume

While the setting is on, the Remote tab adds `%3VOLM ?` to its poll (folded and unfolded), after power. With
the setting off, the volume isn't read, so nothing changes for receiver owners.

### Unchanged

The VOL rocker (`%2SVOL` steps, hold-to-repeat), the Sound key, and the phone's volume buttons all work as in
1.6, setting on or off.

## Remote tab, unfolded: top display

The display window above the power key changes from **Input · Signal · Picture · Laser** to
**Input · Signal · Motion · Laser**, independent of the preset setting. Picture is already shown by the
picture-mode panel below. Motion shows the motion enhancement setting (Off, Custom, Film, Clear, Standard,
Smooth), so the unfolded Remote tab adds `%3MOTN ?` to its poll.

## Storage

Two new app preferences in the existing DataStore (`ProjectorPrefs`):

- `volume_presets_enabled` (boolean, default false)
- `volume_preset_levels` (text, e.g. `"5,10,15,20,25"`; missing or unreadable means the defaults)

They belong to the app, not to one projector, so connecting to another projector doesn't clear them.

## Code shape

- **`net/VolumePresets.kt`** (pure, unit-tested): parse and validate the five boxes (skip empties, sort,
  duplicates, range, at least one) into either a level list or the first problem to show; encode/decode the
  stored text; and pick the level for ▲/▼ from the levels and the current reading (or "already at the end").
- **`ProjectorPrefs`**: read/save the two preferences. **`ConnectionViewModel`**: expose them as state, save
  them, and send a level (`%3VOLM n`) with the same off/blocked handling as other settings.
- **`ui/VolumePresetsSheet.kt`**: the drawer. **`SettingsScreen`**: the new box.
- **`RemoteScreen`**: the LEVEL rocker in both layouts, and the volume (and, unfolded, motion) queries. The
  query lists stay stable top-level values (one per layout with and without the volume query), as
  `PollWhileVisible` requires.
- **`components/Rocker.kt`**: a LEVEL rocker variant whose middle shows the number above its label.

## Testing

- Unit tests for everything in `VolumePresets.kt`: blanks in any box, sorting, duplicates, range, all empty,
  stepping up/down/between/at the ends/with no reading, and stored-text round trips including bad text.
- `TabQueriesTest` keeps power first in the new query lists; a test that the volume query is only in the
  preset-on lists.
- Layout: the folded bottom row with three rockers fits the 360 dp cover screen (the existing compact fit
  tests); the unfolded row keeps the D-pad's and SOUND's positions.
- Emulator screenshots of the Settings box (off/on), the drawer (defaults, duplicate error, all empty), and the
  Remote tab folded and unfolded with the setting on and off.
- On the user's Fold with the real projector on its built-in speakers, at low levels only (stay at or below
  15, restore the original volume afterwards): ▲/▼ step through the levels and the number follows.
