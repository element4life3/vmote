# Power On Finds a Moved Projector — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** After the Wake-on-LAN packet, Power On alternates "send to the saved address" with "search the network", so a projector that woke at a new address is found in ~5–7 s instead of ~33 s; and the failed-wake banner points at deep standby.

**Architecture:** A new suspend function `wakeRounds` in `net/WakeRounds.kt` owns the round logic with every side effect injected (send, search, switch, address, "still ours", clock), so it is JVM-tested with virtual time like `retryOnIoError`. `ConnectionViewModel.sendPowerOn` replaces its `retryOnIoError(...)` + trailing `sendOrRecoverSetting` with one `wakeRounds` call, keeping the reply-router bookkeeping, `noteSendOutcome`, `recoveryMutex`, prefs and messages. The banner change is a copy edit in `ui/BannerContent.kt`.

**Tech Stack:** Kotlin, coroutines (`kotlinx-coroutines-test` `runTest`/`currentTime`), JUnit 4, Jetpack Compose (banner only).

**Spec:** `docs/superpowers/specs/2026-09-28-wake-finds-moved-projector-design.md`

## Global Constraints

- Window stays `POWER_ON_RETRY_WINDOW_MS` (22 000 ms); retry interval 1 000 ms; `WAKE_DISPLAY_WINDOW_MS` (30 000 ms) unchanged.
- Address decisions go through the existing `recoveryFor(current, results)` — no new rule for "moved".
- Switching address reuses `switchAddressQuietly` (connect, `uiState`, save, message "Now connected to the projector at <ip>").
- Chooser case message and state exactly as `sendOrRecover`: `"The projector's address changed — pick it again"`, `ConnectionUiState.Found(list)`.
- Banner WakeFailed copy, verbatim: title `Couldn't wake projector`, subtitle `After a long standby, turn it on with its own remote`, `warning = true`.
- Never hard-code the user's addresses/MAC in app code (other owners use the app). Test fixtures may use them.
- **Subagents must never run `installDebug` or any adb install/uninstall** — it hits the user's phone. Device checks are done by the main session only.
- Every Gradle command needs `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home` prefixed.

## Review Focus

1. Power pressed twice quickly (or Disconnect / connect elsewhere mid-wake): the first loop must stop without switching, saving or showing anything — pinned by the "not ours any more" tests in Task 1.
2. The projector answers the search from the **saved** address but the send still failed (it serves one TCP session at a time — e.g. another phone connected): no switch, keep retrying — pinned in Task 1.
3. Wi-Fi drops mid-wake so the search itself throws: treated as "nothing found", ends as NoAnswer, no crash — pinned in Task 1.
4. A switch that lands right at the end of the window still gets its one send at the new address (the projector is known awake there) — pinned in Task 1.
5. Two projectors on the network, one at the saved address: no chooser, keep retrying the saved one — pinned in Task 1.

---

### Task 1: `wakeRounds` — the round logic, fully unit-tested

**Files:**
- Create: `app/src/main/java/com/mkonieczki/valerionremote/net/WakeRounds.kt`
- Test: `app/src/test/java/com/mkonieczki/valerionremote/net/WakeRoundsTest.kt`

**Interfaces:**
- Consumes: `recoveryFor(currentIpAddress: String, searchResults: List<DiscoveredProjector>): Recovery` and `Recovery.{Reconnect(ipAddress), Choose(projectors), GiveUp}` (net/AddressRecovery.kt); `DiscoveredProjector(ipAddress: String, rawResponse: String)`; `ProjectorSecurityCodeNeededException`, `ProjectorSecurityCodeWrongException` (both `IOException` subclasses, net/ProjectorConnection.kt).
- Produces:
  ```kotlin
  sealed class WakeRoundsResult {
      data object Sent : WakeRoundsResult()
      data object NoAnswer : WakeRoundsResult()
      data class Choose(val projectors: List<DiscoveredProjector>) : WakeRoundsResult()
      data object Abandoned : WakeRoundsResult()
  }
  suspend fun wakeRounds(
      windowMs: Long,
      intervalMs: Long,
      now: () -> Long = System::currentTimeMillis,
      currentAddress: () -> String?,
      stillOurs: () -> Boolean,
      trySend: suspend () -> Unit,
      search: suspend () -> List<DiscoveredProjector>,
      switchTo: suspend (String) -> Boolean,
  ): WakeRoundsResult
  ```
  Security-code exceptions thrown by `trySend` propagate out of `wakeRounds` unchanged.

- [ ] **Step 1: Write the failing tests**

Create `app/src/test/java/com/mkonieczki/valerionremote/net/WakeRoundsTest.kt`:

```kotlin
package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

private const val OLD = "192.168.68.69"
private const val NEW = "192.168.68.79"
private const val OTHER = "192.168.68.80"

private fun projector(ip: String) = DiscoveredProjector(ip, "%2ACKN=VisionMaster Max x Valerion Visionmaster")

// A scripted network for wakeRounds. Each search takes 3 s of virtual time, like the real one.
private class Network(var address: String? = OLD) {
    val sends = mutableListOf<Pair<Long, String?>>()  // (virtual time, address sent to)
    val searches = mutableListOf<Long>()
    val switches = mutableListOf<String>()
    var ours = true
    // Throw from here to fail a send. Default: every send gets through.
    var onSend: (attempt: Int, address: String?) -> Unit = { _, _ -> }
    var onSearch: (attempt: Int) -> List<DiscoveredProjector> = { emptyList() }
    var onSwitch: (attempt: Int, ip: String) -> Boolean = { _, _ -> true }
}

// The saved address is taken by another device (it refuses) or silent; only NEW answers.
private val onlyNewAnswers: (Int, String?) -> Unit = { _, address ->
    if (address != NEW) throw IOException("Connection refused")
}

private suspend fun TestScope.wake(net: Network, windowMs: Long = 22_000): WakeRoundsResult = wakeRounds(
    windowMs = windowMs,
    intervalMs = 1_000,
    now = { currentTime },
    currentAddress = { net.address },
    stillOurs = { net.ours },
    trySend = {
        net.sends += currentTime to net.address
        net.onSend(net.sends.size, net.address)
    },
    search = {
        net.searches += currentTime
        delay(3_000)
        net.onSearch(net.searches.size)
    },
    switchTo = { ip ->
        net.switches += ip
        net.onSwitch(net.switches.size, ip).also { if (it) net.address = ip }
    },
)

// currentTime is still marked experimental in kotlinx-coroutines-test.
@OptIn(ExperimentalCoroutinesApi::class)
class WakeRoundsTest {

    @Test
    fun `address unchanged - the first send gets through and nothing is searched`() = runTest {
        val net = Network()
        assertEquals(WakeRoundsResult.Sent, wake(net))
        assertEquals(listOf(0L to OLD), net.sends)
        assertTrue(net.searches.isEmpty())
        assertEquals(0L, currentTime)
    }

    @Test
    fun `moved - found by the first search, switched to and sent there at once`() = runTest {
        // Observed 2026-09-28: after a day in standby the router gave .69 to another device and
        // the projector woke at .79.
        val net = Network().apply {
            onSend = onlyNewAnswers
            onSearch = { listOf(projector(NEW)) }
        }
        assertEquals(WakeRoundsResult.Sent, wake(net))
        assertEquals(listOf(NEW), net.switches)
        assertEquals(listOf(0L to OLD, 3_000L to NEW), net.sends)
        assertEquals(3_000L, currentTime)
    }

    @Test
    fun `moved - only the third search finds it`() = runTest {
        val net = Network().apply {
            onSend = onlyNewAnswers
            onSearch = { attempt -> if (attempt < 3) emptyList() else listOf(projector(NEW)) }
        }
        assertEquals(WakeRoundsResult.Sent, wake(net))
        // Each unanswered round: send, 3 s search, 1 s wait.
        assertEquals(listOf(0L, 4_000L, 8_000L), net.searches)
        assertEquals(listOf(0L to OLD, 4_000L to OLD, 8_000L to OLD, 11_000L to NEW), net.sends)
    }

    @Test
    fun `answering the search from the saved address means no switch - it keeps retrying there`() = runTest {
        // The projector serves one TCP session at a time: a send can fail while it's right there.
        val net = Network().apply {
            onSend = { _, _ -> throw IOException("busy") }
            onSearch = { listOf(projector(OLD)) }
        }
        assertEquals(WakeRoundsResult.NoAnswer, wake(net, windowMs = 10_000))
        assertTrue(net.switches.isEmpty())
        assertEquals(3, net.sends.size)
    }

    @Test
    fun `two projectors, one at the saved address - no chooser, keeps retrying`() = runTest {
        val net = Network().apply {
            onSend = { _, _ -> throw IOException("busy") }
            onSearch = { listOf(projector(OLD), projector(OTHER)) }
        }
        assertEquals(WakeRoundsResult.NoAnswer, wake(net, windowMs = 10_000))
        assertTrue(net.switches.isEmpty())
    }

    @Test
    fun `two projectors, none at the saved address - the user picks`() = runTest {
        val found = listOf(projector(NEW), projector(OTHER))
        val net = Network().apply {
            onSend = { _, _ -> throw IOException("refused") }
            onSearch = { found }
        }
        assertEquals(WakeRoundsResult.Choose(found), wake(net))
        assertTrue(net.switches.isEmpty())
        assertEquals(1, net.sends.size)
    }

    @Test
    fun `a projector asking for its code ends the rounds at once`() = runTest {
        val net = Network().apply { onSend = { _, _ -> throw ProjectorSecurityCodeNeededException() } }
        val error = runCatching { wake(net) }.exceptionOrNull()
        assertTrue("was $error", error is ProjectorSecurityCodeNeededException)
        assertEquals(1, net.sends.size)
        assertTrue(net.searches.isEmpty())
    }

    @Test
    fun `a wrong code at the new address ends the rounds too`() = runTest {
        val net = Network().apply {
            onSend = { _, address ->
                if (address == NEW) throw ProjectorSecurityCodeWrongException()
                throw IOException("refused")
            }
            onSearch = { listOf(projector(NEW)) }
        }
        val error = runCatching { wake(net) }.exceptionOrNull()
        assertTrue("was $error", error is ProjectorSecurityCodeWrongException)
        assertEquals(listOf(NEW), net.switches)
    }

    @Test
    fun `not ours any more after the search - abandoned without switching`() = runTest {
        // The user disconnected, connected elsewhere or pressed Power again during the search.
        val net = Network().apply {
            onSend = onlyNewAnswers
            onSearch = { ours = false; listOf(projector(NEW)) }
        }
        assertEquals(WakeRoundsResult.Abandoned, wake(net))
        assertTrue(net.switches.isEmpty())
    }

    @Test
    fun `switch refused because the user acted first - the next round is abandoned unsent`() = runTest {
        val net = Network().apply {
            onSend = { _, _ -> throw IOException("refused") }
            onSearch = { listOf(projector(NEW)) }
            // The user disconnected while it switched: switchAddressQuietly returns null (→ false).
            onSwitch = { _, _ -> ours = false; false }
        }
        assertEquals(WakeRoundsResult.Abandoned, wake(net))
        assertEquals(1, net.sends.size)
        assertEquals(OLD, net.address)
    }

    @Test
    fun `no address (disconnected) - abandoned without sending`() = runTest {
        val net = Network(address = null)
        assertEquals(WakeRoundsResult.Abandoned, wake(net))
        assertTrue(net.sends.isEmpty())
    }

    @Test
    fun `nothing anywhere - NoAnswer, and no round starts past the window`() = runTest {
        val net = Network().apply { onSend = { _, _ -> throw IOException("refused") } }
        assertEquals(WakeRoundsResult.NoAnswer, wake(net, windowMs = 22_000))
        assertEquals(listOf(0L, 4_000L, 8_000L, 12_000L, 16_000L, 20_000L), net.sends.map { it.first })
    }

    @Test
    fun `a failed switch is retried next round, not fatal`() = runTest {
        val net = Network().apply {
            onSend = onlyNewAnswers
            onSearch = { listOf(projector(NEW)) }
            onSwitch = { attempt, _ -> attempt >= 2 }
        }
        assertEquals(WakeRoundsResult.Sent, wake(net))
        assertEquals(listOf(NEW, NEW), net.switches)
        assertEquals(listOf(0L to OLD, 4_000L to OLD, 7_000L to NEW), net.sends)
    }

    @Test
    fun `a switch at the end of the window still gets its send at the new address`() = runTest {
        // It answered the search, so it's awake there: one more send is worth more than the window.
        val net = Network().apply {
            onSend = onlyNewAnswers
            onSearch = { attempt -> if (attempt < 2) emptyList() else listOf(projector(NEW)) }
        }
        assertEquals(WakeRoundsResult.Sent, wake(net, windowMs = 5_000))
        assertEquals(7_000L to NEW, net.sends.last())
    }

    @Test
    fun `a search that fails (Wi-Fi gone) counts as nothing found`() = runTest {
        val net = Network().apply {
            onSend = { _, _ -> throw IOException("no route") }
            onSearch = { throw IOException("network unreachable") }
        }
        assertEquals(WakeRoundsResult.NoAnswer, wake(net, windowMs = 5_000))
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run:
```bash
JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew :app:testDebugUnitTest --tests 'com.mkonieczki.valerionremote.net.WakeRoundsTest'
```
Expected: compilation FAILS — `Unresolved reference: wakeRounds` / `WakeRoundsResult`.

- [ ] **Step 3: Write the implementation**

Create `app/src/main/java/com/mkonieczki/valerionremote/net/WakeRounds.kt`:

```kotlin
package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.delay
import java.io.IOException

/** How [wakeRounds] ended. */
sealed class WakeRoundsResult {
    /** Power On got through. */
    data object Sent : WakeRoundsResult()

    /** The window ran out without it getting through anywhere. */
    data object NoAnswer : WakeRoundsResult()

    /** Several projectors answered and none at the address in use: which one is the user's call. */
    data class Choose(val projectors: List<DiscoveredProjector>) : WakeRoundsResult()

    /** The user disconnected, connected elsewhere or pressed Power again: not this wake's call now. */
    data object Abandoned : WakeRoundsResult()
}

/**
 * Power On after the Wake-on-LAN packet. The packet finds the projector by MAC wherever it is,
 * but its address may have changed during a long standby (observed: .69 went to another device
 * and the projector came back at .79), so sending only to the saved address wasted the whole
 * window. Each round: [trySend] to [currentAddress]; if that fails, [search] once and follow
 * [recoveryFor] — [switchTo] a single projector found elsewhere and send there straight away,
 * stop for the user to pick among several, otherwise wait [intervalMs] and go again.
 *
 * No round starts past [windowMs] (measured on [now], like [retryOnIoError]) — except the send
 * right after a switch: the projector just answered there, so it's awake. Security code
 * exceptions from [trySend] propagate (retrying can't fix them). A failing [search] counts as
 * nothing found. [stillOurs] false, or no address, ends it as [WakeRoundsResult.Abandoned]
 * before anything else is sent or switched.
 */
suspend fun wakeRounds(
    windowMs: Long,
    intervalMs: Long,
    now: () -> Long = System::currentTimeMillis,
    currentAddress: () -> String?,
    stillOurs: () -> Boolean,
    trySend: suspend () -> Unit,
    search: suspend () -> List<DiscoveredProjector>,
    switchTo: suspend (String) -> Boolean,
): WakeRoundsResult {
    val start = now()
    while (true) {
        if (!stillOurs()) return WakeRoundsResult.Abandoned
        val current = currentAddress() ?: return WakeRoundsResult.Abandoned
        try {
            trySend()
            return WakeRoundsResult.Sent
        } catch (e: IOException) {
            if (e is ProjectorSecurityCodeNeededException || e is ProjectorSecurityCodeWrongException) throw e
        }
        val results = try {
            search()
        } catch (e: IOException) {
            emptyList()
        }
        if (!stillOurs()) return WakeRoundsResult.Abandoned
        when (val recovery = recoveryFor(current, results)) {
            is Recovery.Reconnect -> if (switchTo(recovery.ipAddress)) continue
            is Recovery.Choose -> return WakeRoundsResult.Choose(recovery.projectors)
            Recovery.GiveUp -> Unit
        }
        if (now() - start + intervalMs > windowMs) return WakeRoundsResult.NoAnswer
        delay(intervalMs)
    }
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run the same command as Step 2. Expected: all 15 `WakeRoundsTest` tests PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/net/WakeRounds.kt app/src/test/java/com/mkonieczki/valerionremote/net/WakeRoundsTest.kt
git commit -m "Add wakeRounds: alternate Power On at the saved address with a search"
```
(End the message with the `Co-Authored-By` line from the session's attribution reminder.)

---

### Task 2: Use `wakeRounds` in `ConnectionViewModel.sendPowerOn`

**Files:**
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/ConnectionViewModel.kt` — `powerOn()` (~line 682), `sendPowerOn()` (~lines 708–765), `switchAddressQuietly` KDoc (~line 924), imports.
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/net/ProjectorAvailability.kt` — KDoc of `POWER_ON_RETRY_WINDOW_MS` (~line 58).

**Interfaces:**
- Consumes: `wakeRounds(...)`, `WakeRoundsResult` from Task 1 (exact signature in Task 1).
- Produces: `private suspend fun sendPowerOn(attempt: Int): WakeStatus?` (same return contract as today: null = got through or not this wake's call; `WakeStatus.NO_ANSWER` = nothing answered).

There are no ViewModel unit tests in this project (it needs an Android `Application`); this task is verified by the full JVM suite, a warning-free build and the device check in Task 4.

- [ ] **Step 1: Pass the attempt into `sendPowerOn`**

In `powerOn()`, change
```kotlin
            val failure = sendPowerOn()
```
to
```kotlin
            val failure = sendPowerOn(attempt)
```

- [ ] **Step 2: Replace the body of `sendPowerOn` after the Wake-on-LAN send**

Change the signature to `private suspend fun sendPowerOn(attempt: Int): WakeStatus? {` and keep everything up to and including the `WakeOnLan.send(mac)` try/catch unchanged. Replace everything from `val name = AwolCommands.POWER_ON.commandName` to the end of the function with:

```kotlin
        val name = AwolCommands.POWER_ON.commandName
        // pollGeneration as the latest attempt started, for noteSendOutcome.
        var generation = pollGeneration
        // The connection this wake belongs to: a disconnect/connect since, or a later press, ends it.
        val wakeGeneration = pollGeneration
        val result = try {
            wakeRounds(
                windowMs = POWER_ON_RETRY_WINDOW_MS,
                intervalMs = 1_000,
                currentAddress = { (uiState.value as? ConnectionUiState.Connected)?.ipAddress },
                stillOurs = { attempt == wakeAttempt && wakeGeneration == pollGeneration },
                trySend = {
                    // Registered per attempt, so the Status tab's POWR query can't be answered by
                    // Power On's reply (or the other way round); a failed attempt reached nothing.
                    replyRouter.sent(name, SentKind.SETTING)
                    generation = pollGeneration
                    try {
                        connection.send(AwolCommands.POWER_ON)
                        noteWrite()
                        replyRouter.written(name, SentKind.SETTING)
                        noteSendOutcome(generation, SendOutcome.GOT_THROUGH)
                    } catch (e: IOException) {
                        replyRouter.unsent(name, SentKind.SETTING)
                        throw e
                    }
                },
                // One search or switch at a time: a key press's recovery may be at it too.
                search = { recoveryMutex.withLock { ProjectorDiscovery.search() } },
                switchTo = { ip ->
                    recoveryMutex.withLock {
                        // connection, uiState and prefs must end up agreeing (as for the background search).
                        withContext(NonCancellable) { switchAddressQuietly(ip, wakeGeneration) } == true
                    }
                },
            )
        } catch (e: ProjectorSecurityCodeNeededException) {
            // It woke and answered: the code banner and sheet take it from here, and entering
            // the code sends Power On again (submitSecurityCode).
            noteSendOutcome(generation, SendOutcome.CODE_NEEDED)
            return null
        } catch (e: ProjectorSecurityCodeWrongException) {
            noteSendOutcome(generation, SendOutcome.CODE_WRONG)
            return null
        }
        return when (result) {
            // Abandoned: a later press or a connect/disconnect owns the wake status now.
            WakeRoundsResult.Sent, WakeRoundsResult.Abandoned -> null
            // The chooser asks the user to act; a "couldn't wake" banner behind it would say nothing new.
            is WakeRoundsResult.Choose -> {
                showMessage("The projector's address changed — pick it again")
                _uiState.value = ConnectionUiState.Found(result.projectors)
                null
            }
            WakeRoundsResult.NoAnswer -> {
                // Nothing answered in the whole window: no code state to keep.
                noteSendOutcome(generation, SendOutcome.NOTHING_ANSWERED)
                WakeStatus.NO_ANSWER
            }
        }
    }
```

Add imports (keep the file's alphabetical import order):
```kotlin
import com.mkonieczki.valerionremote.net.WakeRoundsResult
import com.mkonieczki.valerionremote.net.wakeRounds
```
Remove `import com.mkonieczki.valerionremote.net.retryOnIoError` if nothing else in the file uses it (check with `grep -n retryOnIoError app/src/main/java/com/mkonieczki/valerionremote/ui/ConnectionViewModel.kt`). `NonCancellable`, `withContext`, `withLock`, `ProjectorDiscovery` are already imported.

- [ ] **Step 3: Update the comments that describe the old flow**

In `powerOn()`'s leading comment, after "So the command is retried until the projector is listening, covering both." add:
```kotlin
    // Between retries it searches (wakeRounds): after a long standby the projector often wakes
    // at a new address, and the saved one may even belong to another device by then.
```

Replace the first line of `switchAddressQuietly`'s KDoc
```kotlin
    // The background search's reconnect: the new address in use, shown and saved, and a word to
```
with
```kotlin
    // The background search's and Power On's reconnect: the new address in use, shown and saved, and a word to
```

In `ProjectorAvailability.kt`, replace the KDoc of `POWER_ON_RETRY_WINDOW_MS` with:
```kotlin
/**
 * How long Power On keeps trying to get its command through, alternating the saved address with
 * an address search (see wakeRounds). Past the old 15 s, because a projector was seen to take
 * longer than that to come up (and with "Network IP Control Port" on, the network-only wake
 * sleeps again unless a power command follows). Usually over around the end of the display
 * window; when it runs longer, the banner waits for it (see [Wake.inFlight]).
 */
```

- [ ] **Step 4: Build and run the full JVM suite**

Run:
```bash
JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew :app:testDebugUnitTest :app:assembleDebug --warning-mode all
```
Expected: BUILD SUCCESSFUL, all tests pass (249 existing + 15 new = 264), and no Kotlin compiler warnings (`w:` lines) in the output.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/ui/ConnectionViewModel.kt app/src/main/java/com/mkonieczki/valerionremote/net/ProjectorAvailability.kt
git commit -m "Power On searches between retries, so a projector that moved is found in seconds"
```
(End the message with the `Co-Authored-By` line from the session's attribution reminder.)

---

### Task 3: Failed-wake banner points at deep standby

**Files:**
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/BannerContent.kt:24-28`
- Test: `app/src/test/java/com/mkonieczki/valerionremote/ui/BannerContentTest.kt:43-52`
- Comment-only mentions of the old title: `ui/MainTabsScaffold.kt:58`, `ui/components/KeyIcons.kt:56`, `net/ProjectorAvailability.kt:52`, `test/.../net/ProjectorAvailabilityTest.kt:198`.

**Interfaces:**
- Consumes: nothing new.
- Produces: `bannerContent(ProjectorAvailability.WakeFailed) == BannerContent("Couldn't wake projector", "After a long standby, turn it on with its own remote", warning = true)`.

- [ ] **Step 1: Update the test to the new copy**

In `BannerContentTest.kt`, replace
```kotlin
                "Couldn't wake it",
                "Use its own remote once, then try again",
```
with
```kotlin
                "Couldn't wake projector",
                "After a long standby, turn it on with its own remote",
```

- [ ] **Step 2: Run it to verify it fails**

```bash
JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew :app:testDebugUnitTest --tests 'com.mkonieczki.valerionremote.ui.BannerContentTest'
```
Expected: FAIL — `expected:<BannerContent(title=Couldn't wake projector, ...` but was `...Couldn't wake it...`.

- [ ] **Step 3: Change the copy**

In `BannerContent.kt`, replace
```kotlin
    ProjectorAvailability.WakeFailed -> BannerContent(
        "Couldn't wake it",
        "Use its own remote once, then try again",
        warning = true,
    )
```
with
```kotlin
    // Power On searches for a projector that moved, so a wake that still gets no answer is
    // almost always deep standby: after a long standby its network is off and only its own
    // remote wakes it (observed 2026-09-28).
    ProjectorAvailability.WakeFailed -> BannerContent(
        "Couldn't wake projector",
        "After a long standby, turn it on with its own remote",
        warning = true,
    )
```
Then replace `Couldn't wake it` with `Couldn't wake projector` in the four comments listed under **Files** (text only; no code changes there).

- [ ] **Step 4: Run the full suite**

```bash
JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew :app:testDebugUnitTest
```
Expected: all pass. `grep -rn "Couldn't wake it" app/src` prints nothing.

- [ ] **Step 5: Commit**

```bash
git add -A app/src
git commit -m "Failed-wake banner: after a long standby, use the projector's own remote"
```
(End the message with the `Co-Authored-By` line from the session's attribution reminder.)

---

### Task 4: Verify on the emulator and the phone (MAIN SESSION ONLY — not a subagent)

**Files:** none changed (unless a check fails).

- [ ] **Step 1: Banner fit on the Fold emulator (cover screen)**

Start the `Fold` AVD headless, `installDebug` **to the emulator only** (`-s emulator-5554` / `ANDROID_SERIAL`), connect by IP to an address nothing answers on, save any valid MAC, press Power, wait 30 s. Screenshot the cover display: the banner shows "Couldn't wake projector" and the full two-line subtitle, not ellipsized, and the banner height is unchanged (compare with an Off-banner screenshot). Repeat unfolded.

- [ ] **Step 2: Moved-address wake on the phone**

Preconditions: projector in short standby (it's at .79); phone's saved address still the stale .69 (confirm via `adb exec-out run-as com.mkonieczki.valerionremote cat files/datastore/projector_prefs.preferences_pb | strings`). Install on the phone from the main session, open VMote, press Power, time it. Expected: projector on, snackbar "Now connected to the projector at 192.168.68.79", Waking banner cleared, all within ~7–10 s; DataStore now shows .79.

- [ ] **Step 3: Normal wake still fast**

Put the projector in standby from the app (hold Power), wait ~2 min, press Power. Expected: on within the old 4–18 s, no address message.

- [ ] **Step 4: Leave the projector in standby** (user's standing request).
