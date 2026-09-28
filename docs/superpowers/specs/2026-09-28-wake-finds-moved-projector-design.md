# Power On finds a projector that woke at a new address

Date: 2026-09-28 · Status: approved in chat, awaiting spec review

## Why

Tested on the user's Visionmaster Max from the Mac (2026-09-28):

1. After more than 24 h in standby, the router had given the projector's saved address (.69) to
   another device (which refuses port 4352). Woken by the IR remote, the projector came back at .79.
2. Power On today sends the Wake-on-LAN packet (addressed by MAC, so it wakes the projector
   wherever it is), then retries Power On at the **saved** address for the whole
   `POWER_ON_RETRY_WINDOW_MS` (22 s) before searching once. With a moved address that is ~33 s
   to wake — the slow wakes the user saw — and, with "Network IP Control Port" on, long enough
   for the projector to fall back asleep with no power command (see `powerOn`'s comment).
3. After a short standby (2 min) the same packet had it answering a search in 1.7 s, same
   address, fully on.
4. After the >24 h standby no packet woke it at all and its MAC was absent from the network
   ("deep standby"); only the IR remote works then. The app can't fix that, only say so.

## What changes

### 1. The wake loop

`sendPowerOn`, after sending the Wake-on-LAN packet, runs rounds within the existing 22 s
window instead of `retryOnIoError` at the saved address:

- **Try the current address:** send Power On (registered with the reply router per attempt, as
  today). Got through → done (null).
- **On an IOException that isn't a security-code problem:** run one `ProjectorDiscovery.search()`
  and apply `recoveryFor(current, results)`:
  - `Reconnect(ip)` → switch to `ip` (connect, `uiState` Connected(ip), save the address, emit
    `backgroundReconnectMessage(ip)`), then start the next round immediately.
  - `Choose(list)` → the chooser, exactly as `sendOrRecover` does today; the loop ends
    (NO_ANSWER is not reported over the chooser — it ends like a disconnect).
  - `GiveUp` → wait 1 s, next round.
- **Ends early** on a security-code exception (as today: the code banner/sheet take over and
  entering the code sends Power On again), or when the user disconnects or connects elsewhere
  (pollGeneration / uiState changed) — nothing is switched or saved after that.
- **Window over** with nothing got through → `WakeStatus.NO_ANSWER`. The old trailing
  `sendOrRecoverSetting` search is removed: every round already searched.

**Amended after the final review (user's choice, 2026-09-28):**
- *Grace period* (`WAKE_SWITCH_GRACE_MS` = 6 s): no switch and no chooser until the saved address
  has had 6 s — a second Valerion/AWOL projector already on in the house must not be taken for
  the user's while theirs is still coming up. A moved-address wake is found at the second search,
  ~7–9 s after the press (was ~33 s).
- *Search stops early* when the saved address answers (`ProjectorDiscovery.search(stopWhen)`), and
  the next send then goes out with no wait. The first send right after the packet usually fails
  (network up ~1.7 s after it, 1.5 s connect timeout), so without this a same-address wake would
  have been ~3 s slower than before; with it, it is about as fast as before (~2.5 s).

Searches take `recoveryMutex` so they never overlap a key press's recovery; `powerOn` already
cancels the background search.

### 2. Structure and tests

The loop lives in a new pure-ish suspend function in `net/` (e.g. `wakeRounds` in
`net/WakeRounds.kt`) with its steps injected — `trySend(): Unit` (throws IOException),
`search(): List<DiscoveredProjector>`, `switchTo(ip): Boolean`, `currentAddress(): String?`,
`stillOurs(): Boolean`, clock and delay — returning an outcome: `SENT`, `NO_ANSWER`, `CHOOSE(list)`,
`ABANDONED`. Security-code exceptions propagate to the caller unchanged. `ConnectionViewModel`
keeps the reply-router bookkeeping, `noteSendOutcome`, the mutex, prefs and messages.

JVM tests with a fake clock (like `RetryTest`):
- address unchanged: first send succeeds, no search;
- moved: first send fails, search finds one projector elsewhere → switch → send succeeds;
- found only on round 3 (searches empty twice);
- old address refuses fast (another device holds it) — same as moved;
- two projectors, none at the old address → CHOOSE, no switch;
- still at the old address (search answers from it) → no switch, keeps retrying;
- security-code exception → propagates, no further rounds;
- user disconnected mid-loop → ABANDONED, no switch;
- window runs out → NO_ANSWER; no round starts past the window;
- switch fails (connect error) → next round, not a crash.

### 3. Banner text

`WakeFailed` becomes title **"Couldn't wake projector"**, subtitle **"After a long standby, turn
it on with its own remote"** (user's wording). Update `BannerContentTest`; check on the cover
screen that the banner keeps its fixed height and the subtitle isn't cut off.

## Not changing

- Waking display window (30 s), availability rules, the background search, the chooser.
- The `powerOn` comment about "Network IP Control Port" — observed earlier on this projector; not
  reproduced on 2026-09-28, but the faster loop only helps if it holds.
- Deep standby itself: nothing the app sends reaches it.

## Verification on the device

The phone still has the stale .69 saved and the projector is in short standby at .79. Install the
build (main session only), press Power in the app: expect the projector on and "Now connected to
the projector at 192.168.68.79" within ~7 s, then the saved address .79 in the DataStore. Put the
projector back in standby afterwards. Deep standby can't be produced on demand: the banner is
checked visually (emulator/phone) only.
