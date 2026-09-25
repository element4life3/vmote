# Asking for the MAC address and supporting the AWOL Link security code

Date: 2026-09-25 · Status: draft for review · Mockup: `.superpowers/brainstorm/24322-1790354975/content/mac-and-code.html` (approved)

## Why

A new owner who installs VMote from the Play Store has two setup steps that the app handles badly today:

1. **The MAC address.** Waking the projector from standby needs its MAC, which the user must type in. Today they
   only find out after pressing Power fails: the banner then says "Couldn't wake it — add the MAC under Status" and
   they have to find the setting themselves.
2. **The AWOL Link security code.** The projector has a "security code" option (All Settings → Inputs → External
   Inputs → AWOL Link; 0–32 ASCII characters). VMote detects a projector that wants one (`PJLINK 1` greeting) but
   the error is swallowed: `trySendWithReceipt` (`ConnectionViewModel.kt:373`) catches it as an ordinary
   `IOException`, so the user sees "Can't reach projector — check Wi-Fi" and, from polling, "Projector is off". Both
   are wrong and send them looking in the wrong place.

## What was ruled out

**Detecting the MAC automatically.** Tested on the real projector (2026-09-25): a listener on UDP 4352 saw nothing
from the projector across standby → wake → on → standby — no `%2LKUP`, no MAC. The search reply `%2ACKN` carries
only the device name, no AWOL command returns a MAC, and Android blocks apps from reading the ARP table. The MAC has
to be typed, so the app has to ask for it at the right moments.

## Goals

- Ask for the MAC **once, right after the first connection**, and **whenever Power is pressed with no MAC saved**
  (user's choice: both).
- **Support the security code**: ask for it when the projector wants it, remember it, and use it (user's choice:
  "ask and remember"). A wrong code says so plainly.
- Never again show "can't reach" or "projector is off" for a projector that is actually asking for a code.

## Design

### 1. MAC prompt (one sheet, two entry points)

A bottom sheet in the app's style (as in the mockup): title, one line of why, a recessed "On the projector: All
Settings → System → About → Status" note, a recessed MAC field, two rubber keys. Save stays plain until
`WakeOnLan.normalizeMac` accepts the input, then turns orange (Power tone), the same rule as the IP sheet's Connect.

| Entry point | Title | Keys |
|---|---|---|
| After the first connection | "Turn it on from VMote" + "You only do this once." | Not now · Save |
| Power pressed, no MAC | "Add the MAC address to turn it on" | Cancel · **Save and turn on** |

- **First-connection prompt**: shown when the app reaches Connected, no MAC is saved, and a new persisted flag
  `macPromptShown` is false. Showing it sets the flag (so "Not now" is final for this prompt; the Power entry point
  remains as the safety net). Not shown if a MAC is already saved (the MAC is kept across disconnects).
- **Power with no MAC**: `powerOn()` with no saved MAC and availability other than `On` opens the sheet instead of
  trying. "Save and turn on" saves the MAC and immediately runs the normal Power On. "Cancel" sends nothing. When the
  projector is confirmed `On`, Power behaves as today (it sends `%1POWR 1` over the open session, no MAC needed).
  This covers the Remote tab's Power key and the banner's Power On / Try again buttons on the other tabs. While the
  projector is waiting for a security code (CodeNeeded / CodeWrong, section 2), Power opens the security code sheet
  instead: nothing, including Power On, gets through until the code is right.
- **`WakeFailedNoMac` goes away.** Power no longer tries without a MAC while the projector might be off, so that
  state can't be reached; its banner text, "Open Status" button and the Remote-tab exception are removed.
- The Status tab's existing "Set MAC address / Change MAC" dialog is replaced by this same sheet (neutral title
  "MAC address", keys Cancel · Save), so there is one MAC entry UI.

### 2. Security code

**Protocol (to be verified first — see Verification).** Standard PJLink class-1 authentication: on connect the
projector sends `PJLINK 1 <random>`; the client prefixes its first command in that session with
`md5(<random> + <code>)` as 32 lowercase hex characters; later commands in the session need nothing extra. A wrong
code gets `PJLINK ERRA` and the session is closed. The code itself never goes over the network.

**Connection layer (`ProjectorConnection`).**
- Holds the security code to use (`setSecurityCode(code: String?)`).
- `openSession`: `PJLINK 0` → as today. `PJLINK 1 <random>` with a code → remember the digest and prefix it to the
  first write of that session. `PJLINK 1` with no code → throw `ProjectorSecurityCodeNeededException`.
- The listener recognises a `PJLINK ERRA` line and reports it (a new `authFailures` signal / exception on the next
  send), then the session is dropped.
- `ProjectorPasswordRequiredException` is renamed `ProjectorSecurityCodeNeededException`, plus
  `ProjectorSecurityCodeWrongException`. Both stay `IOException` subclasses (callers still catch `IOException`) but
  **every** send path checks for them first — the root of today's bug is that the generic catch runs first.

**App state (`ConnectionViewModel`).**
- New availability states **`CodeNeeded`** and **`CodeWrong`**, which take precedence over Off/NoNetwork: polling
  that fails because of the code must not read as "off". Keys dim, the same as Off.
- A `securityCodePrompt` state (`null` / `Needed` / `Wrong`) that opens the sheet from `AppRoot`, over whichever
  screen is showing. It opens on the transition into CodeNeeded/CodeWrong; after Cancel it stays closed until the
  user asks again.
- Banner for both states, on every tab including Remote (pressing Power can't fix a code): title "Needs a security
  code" (CodeWrong: "Security code didn't work"), subtitle "Enter the code set in AWOL Link", button "Enter code"
  that reopens the sheet.
- Entering a code: saved to prefs, handed to the connection, the current session dropped, and a query sent
  straight away so the result (accepted / wrong) shows within about a second.

**Sheet** (as mockups 3–4): "Enter the security code", "This projector has an AWOL Link security code. VMote will
remember it.", recessed note "Set on the projector at: All Settings → Inputs → External Inputs → AWOL Link", a
recessed field with the text hidden and a show/hide eye, normal text keyboard (any ASCII, max 32 characters),
Cancel · Connect. Wrong code: field outlined in the error colour and "That code didn't work. Check it on the
projector and try again."

**Storage.** `projector_security_code` in the existing DataStore, next to the MAC, kept across disconnects like the
MAC. Decision (open to change): the app's `allowBackup="true"` means it is included in Android's cloud backup,
which Android end-to-end encrypts with the screen lock; for a projector code this is accepted rather than adding
backup exclusion rules.

### 3. Status tab

The Connection panel lists **Wake from standby** (the MAC, or "Not set") and **Security code** ("Saved" / "None"),
with keys **Change MAC** (or "Add MAC") and **Security code**, and **Disconnect** on its own row below (mockup 5).
These keys never dim, as today.

## Verification plan (first, before building on the assumption)

1. **Security code protocol spike, on the real projector.** The user sets a temporary code in AWOL Link. From the
   Mac: open TCP 4352, read the greeting, send `md5(random+code)` + `%1POWR ?\r`, and check for `%1POWR=…`; repeat
   with a wrong code and check for `PJLINK ERRA`; and check whether `%2SRCH` discovery still answers with a code
   set. If Valerion's scheme differs, stop and revise this spec before implementing section 2.
2. Unit tests (JVM) for: digest computation against PJLink's published example; greeting parsing (`PJLINK 0`,
   `PJLINK 1 <random>`, missing random); `PJLINK ERRA` detection; availability precedence (CodeNeeded/CodeWrong over
   Off); MAC prompt rules (first-connection flag, Power with/without MAC by availability); banner content/buttons.
3. On the phone against the projector: code needed → prompt → correct code → keys work; wrong code → red field;
   code removed on the projector → app keeps working (greeting `PJLINK 0` ignores the saved code); first-connection
   MAC prompt once; Power with no MAC → sheet → "Save and turn on" wakes it. Projector returned to standby after.

## Out of scope

- Detecting the MAC automatically (ruled out above).
- Multiple saved projectors (the app still remembers one).
- The other known deferred items (tab switch cancelling a background search, discovery-screen flash on relaunch).
