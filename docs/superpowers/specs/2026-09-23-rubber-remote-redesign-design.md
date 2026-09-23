# Rubber-Remote Redesign — Design Spec

Date: 2026-09-23

## Purpose

Replace the app's stock Material buttons and chips with keys that look and feel like a
physical remote — "soft-touch rubber", in the existing cinema palette — on all four tabs,
and use the unfolded screen for more than a scaled-up remote. Every tab also starts showing
the projector's **current** settings (lit keys, a live display) instead of only sending
commands.

Approved mockups (open in a browser; they are fragments, so the page chrome is unstyled):

- `docs/superpowers/mockups/2026-09-23-folded-all-tabs.html` — all four tabs, folded
- `docs/superpowers/mockups/2026-09-23-unfolded-remote.html` — unfolded Remote (Dolby Vision
  and HDR examples)
- `docs/superpowers/mockups/2026-09-23-unfolded-other-tabs.html` — unfolded Picture,
  Advanced, Status

The mockups are the visual reference for sizes, spacing and colours; where this document and
a mockup disagree, this document wins.

## Visual language ("style A")

- **Rubber key:** warm dark vertical gradient (`#2A221C` → `#1A1510`), a 1dp top highlight
  and a soft drop shadow. Pressed: shifts down ~2dp and the shadow collapses to an inset.
  Light haptic tick on press.
- **Power key:** the same shape filled with the lamp-orange gradient.
- **Active key** (the projector's current setting): orange label plus a 1.5dp orange ring and
  a faint orange glow.
- **Recessed panel:** near-black inset well (`#0A0A0C`, inner shadow) that groups related keys,
  like a cluster on a real remote. Small uppercase label above or inside it.
- **Display window:** a recessed panel whose values are drawn in apricot with a faint glow,
  like a remote's LCD.
- **Icons** replace text on the transport keys: power, standby (moon), Return, Home, Menu,
  Settings, volume ±, mute/unmute, the lens keys. Drawn from the mockups' SVG path data, and
  each has a content description for TalkBack. Keys with words (inputs, modes) keep text.
- All keys stay at least 48dp in their touch dimension.

## Tabs

### Remote

- **Folded:** as in the folded mockup. Power (orange) and Standby as round keys either side
  of a small "VALERION" wordmark; four input keys ("Home Screen", HDMI 1–3); a circular D-pad
  (orange arrows, raised OK); Return / Home / Menu / Settings as round icon keys; a VOL rocker
  (+/−) and a SOUND rocker (mute/unmute). The first input key is labelled "Home Screen"
  because the round Home key does something different.
- **Unfolded:** a display window at the top (Input, Signal, Picture, Laser); power, standby
  and inputs on one row; the D-pad with the VOL rocker left and the SOUND rocker right; the
  four round keys below; at the bottom, a **Picture mode** panel and a **Black level** panel
  side by side.
- The Picture mode panel shows only the group for what is playing (see "Picture-mode group")
  with its active mode lit. The Black level panel shows Off / Low / Medium / High with the
  current value lit.
- On both screens, the input key for the current input is lit.

### Picture

Each group (SDR, HDR, HDR10+, Dolby Vision) is a recessed panel of mode keys in a grid.
Folded: one column. Unfolded: two columns (SDR and HDR10+ left, HDR and Dolby Vision right).
The group matching what is playing gets an orange outline and a "● Now playing" tag; its
active mode is lit. The other groups stay fully pressable.

### Advanced

- **Laser luminance** becomes a stepper: a − key, a 10-segment level bar, the number, and a
  + key. Each press sends the current reading ±1, clamped to 0–10. Both keys are disabled
  until the first reading arrives, so the app never steps from a made-up value (today's slider
  starts at a hard-coded 5).
- Enhanced black level, motion enhancement, gamma, dynamic tone mapping and colour
  temperature are recessed panels of keys, the current value lit. Folded: one column.
  Unfolded: luminance full width, then two columns (as in the mockup).

### Status

- Connection panel (address, Wake-from-standby state, Disconnect and Set/Change MAC keys),
  then the three lens keys with icons, then the status readout as a display window.
- The readout adds **Picture mode** and **Laser** rows to today's six. Unfolded: connection
  and lens on the left, the readout on the right.
- The MAC dialog itself is unchanged.

### Unchanged

The navigation bar/rail, the discovery (launch) screen, the MAC dialog, the 600dp
compact/wide breakpoint, and all command strings.

## Live projector state

Today only the Status tab queries the projector, once when it opens. The redesign needs
fresh readings on every tab.

- **Polling:** while a tab is on screen, the app is in the foreground and a projector is
  connected, the tab's queries are sent every **3 seconds**. Polling stops on tab change,
  when the app goes to the background, and on disconnect.
- **Per-tab queries:**
  - Remote folded: input.
  - Remote unfolded: input, signal info, picture mode, laser level, black level.
  - Picture: picture mode, signal info.
  - Advanced: laser level, black level, motion, gamma, tone mapping, colour temperature.
  - Status: today's six plus picture mode and laser level.
- **Freshness:** each reading carries the time it arrived. A reading older than **10
  seconds** counts as unknown, so a key goes dark rather than showing a stale setting. This
  is the condition that makes lighting the input key safe; it was declined earlier because the
  reading could be stale.
- **Silence:** polling must never produce a snackbar or trigger address recovery. An error
  reply to any query (for example `ERR3`, "not available") marks that reading unknown,
  silently. Error replies to set commands still show as today.
- **After a press:** pressing a setting key sends the set command and then immediately
  re-queries that setting, so the key lights within about a second instead of waiting for
  the next poll.
- **Active-key rule:** a key is lit when the latest fresh reading equals its command's
  parameter (e.g. reading `Dolby Vision Dark` lights the key whose command is
  `%3PICT Dolby Vision Dark`; reading `2` lights `%3ENBL 2`). The rule is one pure function
  shared by every tab.
- **Session note:** the projector serves one TCP session at a time and the app keeps its
  session open while it polls, so another controller (for example a laptop) may find the
  projector busy while the app is open on a polling tab.

## Picture-mode group

The group is derived from the picture-mode reading's name:

| Reading starts with / equals | Group |
|---|---|
| `Dolby Vision ` | Dolby Vision |
| `HDR10+ ` | HDR10+ |
| `HDR `, or equals `IMAX Mode` | HDR |
| any SDR mode name | SDR |

If the picture mode is unknown, the fallback is the signal-info HDR field: `4` (confirmed
2026-09-23) means Dolby Vision. Anything else shows the group last shown in this session
(SDR at first), with no key lit.

**Verified on the projector (2026-09-23):** during Dolby Vision playback it reports
`Dolby Vision Bright` (signal `3840×2160 · 25 Hz`), so the name-first order holds. Originally
flagged: during Dolby Vision playback the projector should report a `Dolby Vision …` name. Once, shortly
after Dolby Vision content was confirmed playing, it reported plain `Theater`, possibly
because the content had changed by then. If the projector does report SDR names during
Dolby Vision playback, the signal-info HDR field becomes the primary source.

## Formatting

The Signal value is reformatted: `3840*2160p@25Hz` → `3840×2160 · 25 Hz`, and interlaced
formats keep their `i` (`1920×1080i · 50 Hz`). "No signal" stays as today, and an
unexpected shape is shown raw, as today.

## Structure

- New `ui/components/` package holding the reusable pieces: `RubberKey` (pill and round),
  `PowerKey`, `RoundIconKey`, `Rocker`, `DPad`, `RecessedPanel`, `DisplayWindow`,
  `LevelStepper`, and `KeyIcons` (the icon vectors). No screen draws key styling itself.
- The view model keeps `statusValues: StateFlow<Map<String, String>>` for the screens,
  backed by a private timestamped `Map<String, Reading>` (value plus arrival time per
  command name) so stale readings can be dropped. A `ReplyRouter` routes each reply to the
  oldest outstanding send of its name, forgetting sends left unanswered past a reply
  timeout, so a background query's error stays silent while a set command's error shows.
  Alongside these sit the poll loop and the quiet-query path.
- Pure, JVM-testable functions: signal formatting, picture-mode group, active-key matching,
  luminance stepping and freshness, `ReplyRouter`, and `replyEffect` (what a reply does:
  store, forget silently, show an error, or ignore).
- The four screen files keep their compact/wide split and are rewritten to use the
  components.

## Testing

- **Unit (JVM):** signal formatting (progressive, interlaced, no signal, unexpected); the
  picture-mode group table, including IMAX and the fallback; active-key matching for a
  name-valued and a number-valued setting; the luminance clamp at 0 and 10 and the disabled
  state when unknown; freshness at the 10-second edge; poll errors never reaching the error
  channel.
- **Emulator (Fold AVD, both displays):** every tab folded and unfolded, compared against the
  mockups; press states; TalkBack labels on the icon keys.
- **On the phone, against the projector:**
  - Lit keys match the projector's own menu, and pressing a mode lights it within about a
    second.
  - Standby makes the keys go dark within about 10 seconds, with no snackbar spam.
  - The picture-mode group follows the content, including the Dolby Vision check above.
  - The luminance stepper moves one step per press.

## Out of scope

- Merging Picture and Advanced into one unfolded tab (discussed; deferred).
- Decoding the other signal-info codes (audio, colour depth, colour format, colour space).
  They wait on the vendor's reply to the email drafted 2026-09-23.
- A faster Power On after the projector's address changes (search right after the wake
  packet instead of retrying the old address for 15 seconds). Separate change.
- Any change to discovery, connection or Wake-on-LAN behaviour.
