# Valerion Remote — Design Spec

Date: 2026-09-16

## Purpose

A personal Android app that acts as a remote control for a Valerion
Visionmaster Max projector (also applies to the Pro2/Pro/Plus2/Plus, per
Valerion's docs), using Valerion's "AWOL Link" IP control protocol instead
of IR. Built for the owner's own use — not intended for the Play Store.

## Protocol (confirmed against Valerion's docs)

- **Source:** [What is AWOL Link?](https://support.valerion.com/hc/en-us/articles/17088458288143-What-is-AWOL-Link) and the linked "AWOL Link Command List" Google Sheet.
- **Transport:** UDP, port `4352`, sent directly to the projector's LAN IP. No pairing, no auth, no proprietary SDK.
- **Command format:** plain ASCII text, PJLink-style, e.g. `%1POWR 1`, `%3RCNC 0`, `%3PICT Vivid`. Commands are prefixed `%1`/`%2`/`%3` depending on which subsystem they target (core PJLink-derived commands vs. Valerion's extended set).
- **Responses:** the projector replies with strings like `%1POWR=OK`, `%1POWR=1` (status), or `%1POWR=ERR3` (error). Response meanings are documented in the sheet's "Response Data" tab.
- **Discovery:** `%2SRCH` broadcast on the LAN is answered by `%2ACKN=` / `%2LKUP=` from any AWOL Link projector that hears it — this is how the app finds the projector's IP without the user typing it in.
- **Requirement:** phone and projector must be on the same Wi-Fi network/subnet (broadcast discovery won't cross subnets or VPNs). Projector firmware must be `V0000.01.00E.Q0718` or higher.

Full command list (104 commands) covers: power, input switching, mute/volume,
D-pad navigation, ~20 picture-mode presets (SDR/HDR/HDR10+/Dolby Vision),
laser luminance, enhanced black level, motion enhancement, gamma, dynamic
tone mapping, color temperature, lens shift/zoom/focus menu triggers, and
status queries (signal info, fan speed, temperature, LED status, device
info). The exact control-code strings live in the Google Sheet linked above
and will be transcribed into the app's command table during implementation.

## Scope (v1)

All four control categories the user selected, laid out across separate
screens rather than one dense screen:

1. **Remote** — power on/standby, input switch (Home/HDMI1-3), mute/volume,
   D-pad (Up/Down/Left/Right/OK/Return/Menu/Settings/Home).
2. **Picture** — picture-mode presets, grouped by signal type (SDR, HDR,
   HDR10+, Dolby Vision) since the command set itself splits them that way.
3. **Advanced** — laser luminance (0-10 slider), enhanced black level,
   motion enhancement, gamma, dynamic tone mapping, color temperature —
   each as a row of selectable chips.
4. **Lens & Status** — buttons that open the projector's on-screen Lens
   Shift/Zoom/Focus menus (adjusted afterward via the Remote tab's D-pad),
   plus a read-only status panel (power state, current input, signal info,
   fan speed, temperature, LED status) that polls on tab open and on pull-to-refresh.

**Explicitly out of scope for v1** (can be revisited later, not designed
now): a customizable remote builder (user hand-picking which of the 104
commands get a button), managing more than one saved projector, and Play
Store distribution.

## Approach

Native Android, **Kotlin + Jetpack Compose**. No cross-platform framework —
single target platform, and Compose has the most current beginner-oriented
tooling/tutorials in Android Studio. Raw UDP sockets are simple to use
directly from Kotlin (`DatagramSocket`), no bridging needed.

## App structure

Adaptive navigation via Compose Material 3's `NavigationSuiteScaffold`:

- **Compact width (phone, folded state):** bottom navigation bar with the
  4 tabs (Remote / Picture / Advanced / Lens & Status), single-column
  content per tab.
- **Expanded width (e.g. Galaxy Fold unfolded):** left-side navigation
  rail instead of bottom bar, and wider multi-column layout within a tab
  (e.g. the Remote tab's D-pad flanked by Volume controls on one side and
  Menu/Return/Settings/Home on the other, instead of stacking everything
  in one narrow column).
- This switch is driven by Compose's window size class
  (`currentWindowAdaptiveInfo()`), which recomputes live as the device
  folds/unfolds — no restart required, no manual detection code needed
  beyond using the adaptive APIs as intended.

Mockups for both layouts were reviewed and approved during design (see
`.superpowers/brainstorm/` session for reference; not committed to git).

## Connection & discovery

- On first launch (and via a manual "Reconnect" action), the app
  broadcasts `%2SRCH` on the local Wi-Fi and lists projectors that reply —
  tap to select.
- The chosen projector's IP is cached (`SharedPreferences` / DataStore) so
  the app reconnects automatically on next launch without re-discovering.
- **Manual IP fallback:** if discovery finds nothing (different Wi-Fi
  band/VLAN, router blocking broadcast, etc.), the app shows a "Projector
  not found — enter IP manually" option rather than being a dead end.
  This is a fallback path, not the primary flow.

## Networking layer

A single `ProjectorConnection` class wraps a `DatagramSocket`:

- **Send:** fire-and-forget UDP text commands to `<projectorIP>:4352` on a
  background coroutine — button taps never block the UI thread.
- **Receive:** a background listener coroutine reads reply datagrams to
  (a) show a brief success/error indication per command (green flash /
  toast on `ERRx`) and (b) populate the Lens & Status tab's status panel
  from query responses.
- Command strings and response-parsing are pure functions/tables, kept
  separate from the socket I/O so they're unit-testable without a real
  projector.

## Error handling

- No Wi-Fi / projector unreachable: a banner on the Remote tab showing the
  cached IP with a manual retry action.
- Command returns `ERRx`: a brief toast with a plain-English reason,
  mapped from the Response Data sheet's documented error meanings.
- Both devices must share a Wi-Fi network — surfaced as in-app guidance
  text near the discovery/connect flow, since it's the one real usage
  constraint.

## Testing

Hardware-dependent — there's no simulator for the projector. Testing
strategy:

- Unit tests for command-string formatting and response parsing (pure
  functions, no network involved).
- Manual verification against the actual Visionmaster Max for each
  button/control as each tab is built.

## Open items for implementation planning

- Exact list of all 104 control-code strings needs to be transcribed from
  the Google Sheet into the app's command table (not re-derived here to
  avoid transcription errors in the spec; the implementation plan should
  pull directly from the source sheet).
- Minimum supported Android version / target SDK to be chosen during
  implementation planning (recommend a recent-but-not-bleeding-edge minSdk
  given this targets the user's own device).
