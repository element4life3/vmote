# MAC Prompts and AWOL Link Security Code Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** VMote asks for the projector's MAC address at the moments it matters, and supports the AWOL Link security code (asking for it, remembering it, and saying plainly when it's wrong) instead of calling a code-protected projector unreachable or off.

**Architecture:** The connection layer (`ProjectorConnection`) performs Valerion's verified sign-in on every new TCP session and throws two specific exceptions (code needed / code wrong). The view model catches them in the one place every send goes through (`trySendWithReceipt`), records a `CodeProblem`, and feeds it into the pure `projectorAvailability` function as two new states that win over Off. Two bottom sheets (MAC, security code), hosted in `AppRoot`, are driven by view-model prompt state; the decisions behind them (which sheet Power opens, whether to ask for the MAC after connecting, the sheet wording) are pure functions with JVM tests.

**Tech Stack:** Kotlin, Jetpack Compose (Material 3), kotlinx.coroutines, AndroidX DataStore (Preferences), JUnit 4 JVM tests.

**Spec:** `docs/superpowers/specs/2026-09-25-mac-and-security-code-design.md`

## Global Constraints

- Every Gradle command is prefixed with `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home`; run `./gradlew` from the repo root. Run `clean` only as its own invocation.
- `adb` is `/opt/homebrew/share/android-commandlinetools/platform-tools/adb`. **Never** use `installDebug` or install/uninstall on the physical phone (serial `RFCX70GHXBB`) from a subagent; device installs are done only in Task 5 by the main session, with `adb -s RFCX70GHXBB install -r`.
- Security code handshake (verified on the real projector): greeting `PJLINK 1 <random>` → send `md5(code + random)` as 32 lowercase hex characters on its own `\r`-terminated line → projector replies `PJLINK 1 OK` or `PJLINK ERRA`. Code first, then random. Commands follow only after `PJLINK 1 OK`.
- Security code: 0–32 printable ASCII characters (AWOL Link's own limit).
- MAC location text, verbatim: "All Settings → System → About → Status". Security code location text, verbatim: "All Settings → Inputs → External Inputs → AWOL Link".
- Don't hard-code the user's projector details (IP, MAC, name) anywhere; examples in UI are placeholders like `00:1A:2B:3C:4D:5E`.
- The application ID `com.mkonieczki.valerionremote` must not change.
- Build must stay warning-free; all existing JVM tests must keep passing.

## Review Focus

1. **The code is changed on the projector while VMote is open.** The next new session gets `PJLINK ERRA`; the banner must switch to "Security code didn't work" and the sheet reopen — never "Projector is off". (Task 1 test: wrong code → `ProjectorSecurityCodeWrongException`; Task 2 test: CodeWrong wins over a failed poll.)
2. **The code is removed on the projector but is still saved in VMote.** The projector greets `PJLINK 0`; VMote must just work and send no digest line. (Task 1 test.)
3. **A pasted or typed code with non-ASCII characters or more than 32 characters.** It must be trimmed to what AWOL Link accepts before it's used or saved. (Task 1 test for `sanitizeSecurityCode`.)
4. **The projector says nothing after the digest line** (network hiccup mid-sign-in). This must fail as an ordinary `IOException` within the greeting timeout — not hang, and not be reported as a wrong code. (Task 1 test.)
5. **Power pressed right after launch, before the first poll (availability Unknown), with no MAC saved**, and **Power pressed while a code is needed.** The first opens the MAC sheet, the second the code sheet; neither sends anything. (Task 2 tests for `powerPressAction`.)

---

### Task 1: Security code sign-in in the connection layer

**Files:**
- Create: `app/src/main/java/com/mkonieczki/valerionremote/net/SecurityCode.kt`
- Create: `app/src/test/java/com/mkonieczki/valerionremote/net/SecurityCodeTest.kt`
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/net/ProjectorConnection.kt` (exception at line 26–27, class comment lines 29–33, `openSession` lines 145–175, new members)
- Modify: `app/src/test/java/com/mkonieczki/valerionremote/net/ProjectorConnectionTest.kt` (replace the test at lines 283–296, add tests)
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/ConnectionViewModel.kt` (rename only: `ProjectorPasswordRequiredException` → `ProjectorSecurityCodeNeededException` at the import and the four uses; behaviour unchanged until Task 3)

**Interfaces:**
- Produces (net package):
  - `const val SECURITY_CODE_MAX_LENGTH = 32`
  - `sealed class Greeting { data object Open; data class Challenge(val random: String); data object Refused; data class Unexpected(val line: String) }`
  - `fun parseGreeting(line: String): Greeting`
  - `fun securityCodeDigest(code: String, random: String): String`
  - `fun sanitizeSecurityCode(input: String): String`
  - `class ProjectorSecurityCodeNeededException : IOException`
  - `class ProjectorSecurityCodeWrongException : IOException`
  - `ProjectorConnection.setSecurityCode(code: String?)`
  - `suspend fun ProjectorConnection.closeCurrentSession()`

- [ ] **Step 1: Write the failing pure-function tests**

Create `app/src/test/java/com/mkonieczki/valerionremote/net/SecurityCodeTest.kt`:

```kotlin
package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Test

class SecurityCodeTest {

    @Test
    fun `the digest is md5 of the code then the random, as lowercase hex`() {
        // Accepted by the real Visionmaster Max on 2026-09-25 (code "1234", greeting "PJLINK 1 9c3d2438").
        assertEquals("f1baa6e67bda0fb729c59f7c3eaeb866", securityCodeDigest("1234", "9c3d2438"))
        assertEquals("6ffbe2fbf4b8c4d1a07db709d80a29c4", securityCodeDigest("test123@", "6a27d5c3"))
    }

    @Test
    fun `no code greeting is Open`() {
        assertEquals(Greeting.Open, parseGreeting("PJLINK 0"))
        assertEquals(Greeting.Open, parseGreeting("PJLINK 0 "))
    }

    @Test
    fun `a code greeting carries its random`() {
        assertEquals(Greeting.Challenge("9c3d2438"), parseGreeting("PJLINK 1 9c3d2438"))
    }

    @Test
    fun `a code greeting without a random is unexpected`() {
        assertEquals(Greeting.Unexpected("PJLINK 1"), parseGreeting("PJLINK 1"))
    }

    @Test
    fun `an ERRA greeting is Refused`() {
        assertEquals(Greeting.Refused, parseGreeting("PJLINK ERRA"))
    }

    @Test
    fun `anything else is unexpected`() {
        assertEquals(Greeting.Unexpected("HELLO"), parseGreeting("HELLO"))
    }

    @Test
    fun `a code keeps printable ASCII and at most 32 characters`() {
        assertEquals("test123@ !~", sanitizeSecurityCode("test123@ !~"))
        assertEquals("abcd", sanitizeSecurityCode("ab€c\nd"))
        assertEquals("a".repeat(SECURITY_CODE_MAX_LENGTH), sanitizeSecurityCode("a".repeat(40)))
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew testDebugUnitTest --tests 'com.mkonieczki.valerionremote.net.SecurityCodeTest'`
Expected: FAIL — compilation errors, `securityCodeDigest` / `parseGreeting` / `Greeting` / `sanitizeSecurityCode` unresolved.

- [ ] **Step 3: Write `SecurityCode.kt`**

```kotlin
package com.mkonieczki.valerionremote.net

import java.security.MessageDigest

// Valerion's AWOL Link security code (All Settings → Inputs → External Inputs → AWOL Link),
// verified on a Visionmaster Max on 2026-09-25. It is NOT standard PJLink class-1 authentication
// (md5(random + password) prefixed to the first command — the projector rejects that even with
// the right code). What it accepts, also what the open-source Unfolded Circle integration does:
//   projector: "PJLINK 1 <random>"   (instead of "PJLINK 0" when a code is set)
//   app:       md5(<code> + <random>) as 32 lowercase hex characters, on its own CR-terminated line
//   projector: "PJLINK 1 OK", or "PJLINK ERRA" and it hangs up
// after which commands work as in a session with no code. The code itself never crosses the network.

/** The most characters AWOL Link's security code setting accepts. */
const val SECURITY_CODE_MAX_LENGTH = 32

/** The projector's reply to the digest line when the code is right. */
internal const val SIGN_IN_ACCEPTED = "PJLINK 1 OK"

/** The projector's reply when the code is wrong or missing (it then closes the session). */
internal const val SIGN_IN_REJECTED = "PJLINK ERRA"

/** What the first line of a new session asks of the app. */
sealed class Greeting {
    /** No security code set: commands can be sent straight away. */
    data object Open : Greeting()

    /** A security code is set: answer with [securityCodeDigest] of this random first. */
    data class Challenge(val random: String) : Greeting()

    /** The projector refused the session outright. */
    data object Refused : Greeting()

    data class Unexpected(val line: String) : Greeting()
}

fun parseGreeting(line: String): Greeting {
    val parts = line.trim().split(" ")
    return when {
        line.startsWith("PJLINK 0") -> Greeting.Open
        line.startsWith(SIGN_IN_REJECTED) -> Greeting.Refused
        line.startsWith("PJLINK 1") && parts.size >= 3 && parts[2].isNotEmpty() -> Greeting.Challenge(parts[2])
        else -> Greeting.Unexpected(line)
    }
}

/** The line that signs in with [code] against the greeting's [random]. */
fun securityCodeDigest(code: String, random: String): String =
    MessageDigest.getInstance("MD5")
        .digest((code + random).toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

/** [input] reduced to what AWOL Link accepts: printable ASCII, at most [SECURITY_CODE_MAX_LENGTH]. */
fun sanitizeSecurityCode(input: String): String =
    input.filter { it.code in 0x20..0x7E }.take(SECURITY_CODE_MAX_LENGTH)
```

- [ ] **Step 4: Run the pure tests to verify they pass**

Run: `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew testDebugUnitTest --tests 'com.mkonieczki.valerionremote.net.SecurityCodeTest'`
Expected: PASS (7 tests).

- [ ] **Step 5: Write the failing connection tests**

In `ProjectorConnectionTest.kt`, **replace** the test `a password-protected projector fails with a specific IOException` (lines 283–296) with these. The file's existing imports cover them.

```kotlin
    @Test
    fun `with a code set, the digest goes on its own line before the command`() = runTest {
        FakeProjector(greeting = "PJLINK 1 9c3d2438\r").use { fake ->
            val connection = ProjectorConnection(backgroundScope)
            connection.setSecurityCode("1234")
            connection.connect("127.0.0.1", fake.port)
            val projectorSide = async(Dispatchers.IO) {
                fake.accept().use { socket ->
                    val digestLine = fake.readCommand(socket)
                    fake.reply(socket, "PJLINK 1 OK\r")
                    digestLine to fake.readCommand(socket)
                }
            }

            connection.send(AwolCommands.POWER_QUERY)

            assertEquals("f1baa6e67bda0fb729c59f7c3eaeb866\r" to "%1POWR ?\r", projectorSide.await())
            connection.disconnect()
        }
    }

    @Test
    fun `a wrong code fails with its own IOException`() = runTest {
        FakeProjector(greeting = "PJLINK 1 9c3d2438\r").use { fake ->
            val connection = ProjectorConnection(backgroundScope)
            connection.setSecurityCode("9999")
            connection.connect("127.0.0.1", fake.port)
            val projectorSide = async(Dispatchers.IO) {
                fake.accept().also { socket ->
                    fake.readCommand(socket)
                    fake.reply(socket, "PJLINK ERRA\r")
                }
            }

            val error = runCatching { connection.send(AwolCommands.POWER_QUERY) }.exceptionOrNull()

            assertTrue("was $error", error is ProjectorSecurityCodeWrongException)
            projectorSide.await().close()
            connection.disconnect()
        }
    }

    @Test
    fun `a projector that wants a code, with none set, fails with its own IOException`() = runTest {
        FakeProjector(greeting = "PJLINK 1 498e4a67\r").use { fake ->
            val connection = ProjectorConnection(backgroundScope)
            connection.connect("127.0.0.1", fake.port)
            val projectorSide = async(Dispatchers.IO) { fake.accept() }

            val error = runCatching { connection.send(AwolCommands.POWER_QUERY) }.exceptionOrNull()

            assertTrue("was $error", error is ProjectorSecurityCodeNeededException)
            projectorSide.await().close()
            connection.disconnect()
        }
    }

    @Test
    fun `an ERRA greeting counts as a code being needed`() = runTest {
        FakeProjector(greeting = "PJLINK ERRA\r").use { fake ->
            val connection = ProjectorConnection(backgroundScope)
            connection.setSecurityCode("1234")
            connection.connect("127.0.0.1", fake.port)
            val projectorSide = async(Dispatchers.IO) { fake.accept() }

            val error = runCatching { connection.send(AwolCommands.POWER_QUERY) }.exceptionOrNull()

            assertTrue("was $error", error is ProjectorSecurityCodeNeededException)
            projectorSide.await().close()
            connection.disconnect()
        }
    }

    @Test
    fun `a saved code is ignored by a projector that no longer has one`() = runTest {
        FakeProjector().use { fake ->
            val connection = ProjectorConnection(backgroundScope)
            connection.setSecurityCode("1234")
            connection.connect("127.0.0.1", fake.port)
            val received = async(Dispatchers.IO) { fake.accept().use { fake.readCommand(it) } }

            connection.send(AwolCommands.POWER_QUERY)

            // No digest line: the first thing the projector reads is the command.
            assertEquals("%1POWR ?\r", received.await())
            connection.disconnect()
        }
    }

    @Test
    fun `silence after the digest is an ordinary IOException, not a wrong code`() = runTest {
        FakeProjector(greeting = "PJLINK 1 9c3d2438\r").use { fake ->
            val connection = ProjectorConnection(backgroundScope)
            connection.setSecurityCode("1234")
            connection.connect("127.0.0.1", fake.port)
            val projectorSide = async(Dispatchers.IO) { fake.accept().also { fake.readCommand(it) } }

            val error = runCatching { connection.send(AwolCommands.POWER_QUERY) }.exceptionOrNull()

            assertTrue("was $error", error is IOException)
            assertTrue("was $error", error !is ProjectorSecurityCodeWrongException)
            assertTrue("was $error", error !is ProjectorSecurityCodeNeededException)
            projectorSide.await().close()
            connection.disconnect()
        }
    }

    @Test
    fun `closeCurrentSession makes the next send open a fresh session`() = runTest {
        FakeProjector().use { fake ->
            val connection = ProjectorConnection(backgroundScope)
            connection.connect("127.0.0.1", fake.port)
            val first = async(Dispatchers.IO) { fake.accept().also { fake.readCommand(it) } }
            val firstReceipt = connection.send(AwolCommands.POWER_QUERY)
            val firstSocket = first.await()

            connection.closeCurrentSession()
            val second = async(Dispatchers.IO) { fake.accept().use { fake.readCommand(it) } }
            val secondReceipt = connection.send(AwolCommands.POWER_QUERY)

            assertEquals("%1POWR ?\r", second.await())
            assertTrue(secondReceipt.openedSession)
            assertTrue(secondReceipt.sessionId != firstReceipt.sessionId)
            firstSocket.close()
            connection.disconnect()
        }
    }
```

(`SendReceipt` already has `sessionId` and `openedSession`; `IOException` is already imported.)

- [ ] **Step 6: Run to verify they fail**

Run: `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew testDebugUnitTest --tests 'com.mkonieczki.valerionremote.net.ProjectorConnectionTest'`
Expected: FAIL — compilation errors (`setSecurityCode`, `closeCurrentSession`, the two exception classes unresolved).

- [ ] **Step 7: Implement in `ProjectorConnection.kt`**

Replace lines 26–27 (the password exception) with:

```kotlin
/** The projector wants an AWOL Link security code and none is set (see SecurityCode.kt). */
class ProjectorSecurityCodeNeededException : IOException("Projector needs its security code")

/** The projector rejected the security code ("PJLINK ERRA"). */
class ProjectorSecurityCodeWrongException : IOException("Projector rejected the security code")
```

In the class comment (lines 29–33), after the sentence about `"PJLINK 0 \r"`, add: `With an AWOL Link security code set it greets "PJLINK 1 <random>" instead, and openSession signs in first (SecurityCode.kt).`

Add inside the class, below the `session` field:

```kotlin
    // The AWOL Link security code to sign in with when a projector asks for one; null for none.
    // Volatile: set from the view model, read under sessionMutex by openSession.
    @Volatile private var securityCode: String? = null

    /** The code to answer a "PJLINK 1" greeting with from the next new session on; null or empty for none. */
    fun setSecurityCode(code: String?) {
        securityCode = code?.takeIf { it.isNotEmpty() }
    }

    /**
     * Closes the current session, keeping the address, so the next send opens (and, with a code,
     * signs in to) a new one. Used after the code changes: a session opened with the old code
     * would otherwise take the next send without asking.
     */
    suspend fun closeCurrentSession() = withContext(Dispatchers.IO) {
        sessionMutex.withLock { closeSession() }
    }
```

In `openSession`, replace the greeting `when` block:

```kotlin
            when {
                greeting.startsWith("PJLINK 0") -> Unit
                greeting.startsWith("PJLINK 1") -> throw ProjectorPasswordRequiredException()
                else -> throw IOException("Unexpected greeting from projector: $greeting")
            }
```

with:

```kotlin
            when (val parsed = parseGreeting(greeting)) {
                Greeting.Open -> Unit
                is Greeting.Challenge -> signIn(socket, input, parsed.random)
                Greeting.Refused -> throw ProjectorSecurityCodeNeededException()
                is Greeting.Unexpected -> throw IOException("Unexpected greeting from projector: $greeting")
            }
```

and add this private function next to `openSession`:

```kotlin
    // Answers a "PJLINK 1 <random>" greeting (see SecurityCode.kt). Still under the greeting
    // timeout, so a projector that goes quiet here fails as an ordinary IOException. Caller holds
    // sessionMutex; on any throw openSession closes the socket.
    private fun signIn(socket: Socket, input: InputStream, random: String) {
        val code = securityCode ?: throw ProjectorSecurityCodeNeededException()
        val output = socket.getOutputStream()
        output.write((securityCodeDigest(code, random) + "\r").toByteArray(Charsets.US_ASCII))
        output.flush()
        when (val answer = readLine(input)) {
            SIGN_IN_ACCEPTED -> Unit
            SIGN_IN_REJECTED -> throw ProjectorSecurityCodeWrongException()
            null -> throw IOException("Projector closed the connection while signing in")
            else -> throw IOException("Unexpected answer to the security code: $answer")
        }
    }
```

- [ ] **Step 8: Rename the old exception in `ConnectionViewModel.kt`**

Replace every `ProjectorPasswordRequiredException` (import on line 35; uses at lines 301, 469, 484, 697) with `ProjectorSecurityCodeNeededException`. Change nothing else in this file in this task.

- [ ] **Step 9: Run the whole suite**

Run: `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, no `w:` lines, all tests pass (the old password test is gone, 7 connection tests and 7 SecurityCode tests added).

- [ ] **Step 10: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/net/SecurityCode.kt app/src/test/java/com/mkonieczki/valerionremote/net/SecurityCodeTest.kt app/src/main/java/com/mkonieczki/valerionremote/net/ProjectorConnection.kt app/src/test/java/com/mkonieczki/valerionremote/net/ProjectorConnectionTest.kt app/src/main/java/com/mkonieczki/valerionremote/ui/ConnectionViewModel.kt
git commit -m "Sign in with the AWOL Link security code when the projector asks for one"
```

---

### Task 2: Code states in availability, and the rules for Power, banners and blocked presses

**Files:**
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/net/ProjectorAvailability.kt`
- Modify: `app/src/test/java/com/mkonieczki/valerionremote/net/ProjectorAvailabilityTest.kt`
- Create: `app/src/main/java/com/mkonieczki/valerionremote/ui/PowerPress.kt`
- Create: `app/src/test/java/com/mkonieczki/valerionremote/ui/PowerPressTest.kt`
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/UiMessage.kt`, `app/src/test/java/com/mkonieczki/valerionremote/ui/UiMessageTest.kt`
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/BannerContent.kt`, `app/src/test/java/com/mkonieczki/valerionremote/ui/BannerContentTest.kt`
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/ConnectionViewModel.kt` (code-problem state, availability wiring, code-prompt state, `NO_MAC` removal)
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/MainTabsScaffold.kt:145-150`, `app/src/main/java/com/mkonieczki/valerionremote/ui/AppRoot.kt:29-33`
- Modify (comments only): `RemoteScreen.kt:231-236`, `LensStatusScreen.kt:167-169`, `components/KeyIcons.kt:56`, `theme/Color.kt:57`, `components/ProjectorOffBanner.kt:61,142`

**Interfaces:**
- Consumes: nothing from Task 1 except that it compiles.
- Produces:
  - `enum class CodeProblem { NEEDED, WRONG }` (net)
  - `ProjectorAvailability.CodeNeeded`, `ProjectorAvailability.CodeWrong`; `WakeFailedNoMac` and `WakeStatus.NO_MAC` removed
  - `projectorAvailability(onLocalNetwork, lastPoll, power, wake, nowMs, code: CodeProblem? = null)`
  - `enum class PowerPress { POWER_ON, ASK_FOR_MAC, ASK_FOR_CODE }` and `fun powerPressAction(availability: ProjectorAvailability, hasMac: Boolean): PowerPress` (ui)
  - `fun shouldAskForMacAfterConnect(savedMac: String?, promptShown: Boolean): Boolean` (ui)
  - `UiAction.EnterCode`; `BannerButtonAction { PowerOn, EnterCode }`
  - In `ConnectionViewModel`: `data class CodePrompt(val problem: CodeProblem, val checking: Boolean = false)` (top level, ui package), `val codePrompt: StateFlow<CodePrompt?>`, `fun openCodePrompt()`, `fun dismissCodePrompt()`, private `_codeProblem: MutableStateFlow<CodeProblem?>`

- [ ] **Step 1: Write the failing availability tests**

In `ProjectorAvailabilityTest.kt`:
1. Remove the import of `WakeFailedNoMac`; add `import com.mkonieczki.valerionremote.net.ProjectorAvailability.CodeNeeded` and `...CodeWrong`.
2. Give the `availability(...)` helper a last parameter `code: CodeProblem? = null` and pass it: `projectorAvailability(onLocalNetwork, lastPoll, power, wake, nowMs, code)`.
3. In the two loops `for (status in listOf(WakeStatus.NO_ANSWER, WakeStatus.NO_MAC))` (tests at lines 145 and 154), change the list to `listOf(WakeStatus.NO_ANSWER)`.
4. Delete the whole test `no MAC saved and nothing answered is its own state once the window ends` (line 167).
5. In `a failed wake stays while it answers but reports standby` (line 173), delete the assertion that uses `WakeStatus.NO_MAC` (line 175).
6. In `failed only once the sending has finished and the window has passed` (line 222), delete the `val noMac = ...` line and the assertion using it (lines 224, 227).
7. In `presses are held back only while the projector is known to be unavailable` (line 231), replace `assertTrue(WakeFailedNoMac.blocksPresses)` with `assertTrue(CodeNeeded.blocksPresses)` and add `assertTrue(CodeWrong.blocksPresses)`.
8. Add:

```kotlin
    @Test
    fun `a security code problem wins over everything but no network`() {
        assertEquals(CodeNeeded, availability(lastPoll = FAILED, code = CodeProblem.NEEDED))
        assertEquals(CodeWrong, availability(lastPoll = FAILED, code = CodeProblem.WRONG))
        assertEquals(CodeNeeded, availability(lastPoll = SUCCEEDED, power = "1", code = CodeProblem.NEEDED))
        val (wake, now) = waking()
        assertEquals(CodeNeeded, availability(wake = wake, nowMs = now, code = CodeProblem.NEEDED))
        assertEquals(NoNetwork, availability(onLocalNetwork = false, code = CodeProblem.NEEDED))
    }
```

- [ ] **Step 2: Write the failing rule tests**

Create `app/src/test/java/com/mkonieczki/valerionremote/ui/PowerPressTest.kt`:

```kotlin
package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.ProjectorAvailability
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerPressTest {

    @Test
    fun `with a MAC, Power powers on whatever the state`() {
        for (state in listOf(ProjectorAvailability.Off, ProjectorAvailability.Unknown, ProjectorAvailability.On,
            ProjectorAvailability.WakeFailed, ProjectorAvailability.NoNetwork)) {
            assertEquals(state.name, PowerPress.POWER_ON, powerPressAction(state, hasMac = true))
        }
    }

    @Test
    fun `without a MAC, Power asks for it unless the projector is known to be on`() {
        assertEquals(PowerPress.ASK_FOR_MAC, powerPressAction(ProjectorAvailability.Off, hasMac = false))
        assertEquals(PowerPress.ASK_FOR_MAC, powerPressAction(ProjectorAvailability.WakeFailed, hasMac = false))
        // Right after launch, before the first poll: it might be in standby, so ask.
        assertEquals(PowerPress.ASK_FOR_MAC, powerPressAction(ProjectorAvailability.Unknown, hasMac = false))
        assertEquals(PowerPress.POWER_ON, powerPressAction(ProjectorAvailability.On, hasMac = false))
    }

    @Test
    fun `while a code is needed or wrong, Power asks for the code first`() {
        for (hasMac in listOf(true, false)) {
            assertEquals(PowerPress.ASK_FOR_CODE, powerPressAction(ProjectorAvailability.CodeNeeded, hasMac))
            assertEquals(PowerPress.ASK_FOR_CODE, powerPressAction(ProjectorAvailability.CodeWrong, hasMac))
        }
    }

    @Test
    fun `the MAC is asked for after connecting only if none is saved and it hasn't been asked before`() {
        assertTrue(shouldAskForMacAfterConnect(savedMac = null, promptShown = false))
        assertFalse(shouldAskForMacAfterConnect(savedMac = null, promptShown = true))
        assertFalse(shouldAskForMacAfterConnect(savedMac = "00:1a:2b:3c:4d:5e", promptShown = false))
    }
}
```

In `UiMessageTest.kt`, delete the line `assertEquals(expected, blockedPressMessage(ProjectorAvailability.WakeFailedNoMac))` (line 22) and add:

```kotlin
    @Test
    fun `a security code problem asks for the code`() {
        val expected = UiMessage("Enter the projector's security code first", UiAction.EnterCode)
        assertEquals(expected, blockedPressMessage(ProjectorAvailability.CodeNeeded))
        assertEquals(expected, blockedPressMessage(ProjectorAvailability.CodeWrong))
    }
```

In `BannerContentTest.kt`:
- Delete the test that checks `bannerContent(ProjectorAvailability.WakeFailedNoMac)` (it starts at the `@Test` before line 55 and ends before the next `@Test`), the test `WakeFailedNoMac offers Open Status on every tab except Status itself` (line 74 onward, to the next `@Test`), and the line `assertFalse(powerKeyPulses(ProjectorAvailability.WakeFailedNoMac))` (line 109); rename that test to `` `the Power key pulses only for Off and WakeFailed` ``.
- Add:

```kotlin
    @Test
    fun `code states are the warning tone and point at the code`() {
        assertEquals(
            BannerContent("Needs a security code", "Enter the code set in AWOL Link", warning = true),
            bannerContent(ProjectorAvailability.CodeNeeded),
        )
        assertEquals(
            BannerContent("Security code didn't work", "Enter the code set in AWOL Link", warning = true),
            bannerContent(ProjectorAvailability.CodeWrong),
        )
    }

    @Test
    fun `code states offer Enter code on every tab`() {
        val expected = BannerButton("Enter code", BannerButtonAction.EnterCode)
        for (tab in AppTab.entries) {
            assertEquals(expected, bannerButton(ProjectorAvailability.CodeNeeded, tab))
            assertEquals(expected, bannerButton(ProjectorAvailability.CodeWrong, tab))
        }
    }

    @Test
    fun `the Power key doesn't pulse while a code is needed`() {
        assertFalse(powerKeyPulses(ProjectorAvailability.CodeNeeded))
        assertFalse(powerKeyPulses(ProjectorAvailability.CodeWrong))
    }
```

- [ ] **Step 3: Run to verify they fail**

Run: `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew testDebugUnitTest`
Expected: FAIL — compilation errors (`CodeProblem`, `CodeNeeded`, `CodeWrong`, `PowerPress`, `powerPressAction`, `shouldAskForMacAfterConnect`, `UiAction.EnterCode`, `BannerButtonAction.EnterCode` unresolved).

- [ ] **Step 4: Update `ProjectorAvailability.kt`**

- In the enum, delete `WakeFailedNoMac` and its doc comment; after `WakeFailed`, add:

```kotlin
    /** The projector wants its AWOL Link security code and VMote has none. */
    CodeNeeded,
    /** The projector rejected the security code VMote has. */
    CodeWrong;
```

(`WakeFailed` now ends with `,`; `CodeWrong` ends the list with `;`.)
- In `WakeStatus`, delete `NO_MAC` and its comment.
- Above `projectorAvailability`, add:

```kotlin
/** Why the projector won't take commands although it answers: its AWOL Link security code. */
enum class CodeProblem { NEEDED, WRONG }
```

- Give `projectorAvailability` a last parameter `code: CodeProblem? = null`, document it in the KDoc ("A security code problem wins over everything but no network: the projector is answering, so it is neither off nor unreachable."), and make the body start:

```kotlin
    if (!onLocalNetwork) return ProjectorAvailability.NoNetwork
    when (code) {
        CodeProblem.NEEDED -> return ProjectorAvailability.CodeNeeded
        CodeProblem.WRONG -> return ProjectorAvailability.CodeWrong
        null -> Unit
    }
```

- Replace the tail of the `wake != null` branch

```kotlin
        return if (wake.status == WakeStatus.NO_MAC) {
            ProjectorAvailability.WakeFailedNoMac
        } else {
            ProjectorAvailability.WakeFailed
        }
```

with `return ProjectorAvailability.WakeFailed`, and change "WakeFailed / WakeFailedNoMac" to "WakeFailed" in the KDoc.

- [ ] **Step 5: Create `ui/PowerPress.kt`**

```kotlin
package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.ProjectorAvailability

/** What pressing Power (the Remote key, a banner's Power On / Try again, a snackbar's Power On) does. */
enum class PowerPress { POWER_ON, ASK_FOR_MAC, ASK_FOR_CODE }

/**
 * Nothing gets through while the security code is missing or wrong, so that comes first. With no
 * MAC saved, Power can only reach a projector that's already on (in standby it's off the network),
 * so unless it's known to be on, ask for the MAC instead of trying and failing first.
 */
fun powerPressAction(availability: ProjectorAvailability, hasMac: Boolean): PowerPress = when {
    availability == ProjectorAvailability.CodeNeeded || availability == ProjectorAvailability.CodeWrong ->
        PowerPress.ASK_FOR_CODE
    !hasMac && availability != ProjectorAvailability.On -> PowerPress.ASK_FOR_MAC
    else -> PowerPress.POWER_ON
}

/** Whether to show the one-time "Turn it on from VMote" MAC prompt after connecting. */
fun shouldAskForMacAfterConnect(savedMac: String?, promptShown: Boolean): Boolean =
    savedMac == null && !promptShown
```

- [ ] **Step 6: Update `UiMessage.kt`**

```kotlin
/** An action a snackbar can offer. */
enum class UiAction(val label: String) { PowerOn("Power On"), EnterCode("Enter code") }
```

and in `blockedPressMessage`, before the `else` branch:

```kotlin
    availability == ProjectorAvailability.CodeNeeded || availability == ProjectorAvailability.CodeWrong ->
        UiMessage("Enter the projector's security code first", UiAction.EnterCode)
```

- [ ] **Step 7: Update `BannerContent.kt`**

- In `bannerContent`, replace the `WakeFailedNoMac` entry with:

```kotlin
    ProjectorAvailability.CodeNeeded ->
        BannerContent("Needs a security code", "Enter the code set in AWOL Link", warning = true)
    ProjectorAvailability.CodeWrong ->
        BannerContent("Security code didn't work", "Enter the code set in AWOL Link", warning = true)
```

- `enum class BannerButtonAction { PowerOn, EnterCode }`.
- In `bannerButton`, replace the `WakeFailedNoMac` entry with:

```kotlin
    // On every tab, Remote included: pressing Power can't fix a missing or wrong code.
    ProjectorAvailability.CodeNeeded, ProjectorAvailability.CodeWrong ->
        BannerButton("Enter code", BannerButtonAction.EnterCode)
```

- Rewrite the two KDocs that mention `WakeFailedNoMac`: `bannerButton` — "The Remote tab's banner has no button for Off/WakeFailed (the Power key pulses instead). The security code states are the exception on every tab: pressing Power can't fix them, so their banner offers Enter code."; `powerKeyPulses` — "Off or WakeFailed, both of which mean "press Power" and have no banner button of their own on the Remote tab. Not the security code states: Power can't fix those."

- [ ] **Step 8: Wire the code problem into `ConnectionViewModel.kt`**

- Imports: add `com.mkonieczki.valerionremote.net.CodeProblem`.
- Above `class ConnectionViewModel`, add:

```kotlin
/** The security code sheet: why it's open, and whether a code just entered is being checked. */
data class CodePrompt(val problem: CodeProblem, val checking: Boolean = false)
```

- After `_wakeWindowTick`, add:

```kotlin
    // Set when the projector asks for its security code and VMote has none, or rejects the one it
    // has; cleared by the next send that gets through. Wins over Off in projectorAvailability.
    private val _codeProblem = MutableStateFlow<CodeProblem?>(null)

    // The security code sheet, when open.
    private val _codePrompt = MutableStateFlow<CodePrompt?>(null)
    val codePrompt: StateFlow<CodePrompt?> = _codePrompt.asStateFlow()
```

- Replace the `availability` combine (lines 148–159) with the version below. Kotlin's typed `combine` takes at most five flows, so Power On's progress and its display-window tick are folded into one; pairing them (rather than emitting `wake` alone) keeps a new value on every tick, which is what re-derives availability when the window ends:

```kotlin
    val availability: StateFlow<ProjectorAvailability> = combine(
        LocalNetworkMonitor(application).onLocalNetwork
            // A missing permission or the system's callback limit must not crash the app;
            // assuming a network just means presses are tried and fail the old way.
            .catch { emit(true) },
        _pollOutcome,
        _readings.map { it[POWER_READING]?.value },
        combine(_wake, _wakeWindowTick) { wake, tick -> wake to tick },
        _codeProblem,
    ) { onLocalNetwork, lastPoll, power, (wake, _), code ->
        projectorAvailability(onLocalNetwork, lastPoll, power, wake, SystemClock.elapsedRealtime(), code)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ProjectorAvailability.Unknown)
```

- Add public functions next to `disconnect()`:

```kotlin
    /** Opens the security code sheet (banner's Enter code, a snackbar, or Power while a code is needed). */
    fun openCodePrompt() {
        _codePrompt.value = CodePrompt(_codeProblem.value ?: CodeProblem.NEEDED)
    }

    fun dismissCodePrompt() {
        _codePrompt.value = null
    }
```

- In `resetAvailability()`, add `_codeProblem.value = null` and `_codePrompt.value = null`.
- In `sendPowerOn()`, replace the no-MAC branch comment and return:

```kotlin
        if (mac == null) {
            // Only reached while the projector is known to be on (see powerPressAction): the
            // command alone is enough then.
            return if (sendOrRecoverSetting(AwolCommands.POWER_ON)) null else WakeStatus.NO_ANSWER
        }
```

- In the `powerOn()` comment block, change "WakeFailed / WakeFailedNoMac" to "WakeFailed".

- [ ] **Step 9: Update the two call sites**

`MainTabsScaffold.kt`, the banner's `onButtonClick`:

```kotlin
                                when (action) {
                                    BannerButtonAction.PowerOn -> viewModel.powerOn()
                                    BannerButtonAction.EnterCode -> viewModel.openCodePrompt()
                                }
```

`AppRoot.kt`, the snackbar action:

```kotlin
                when (message.action) {
                    UiAction.PowerOn -> viewModel.powerOn()
                    UiAction.EnterCode -> viewModel.openCodePrompt()
                    null -> Unit
                }
```

- [ ] **Step 10: Update comments that name `WakeFailedNoMac`**

- `RemoteScreen.kt:231-236`: replace "Not WakeFailedNoMac: pressing Power can't fix a missing MAC, so that state keeps an "Open Status" button on the Remote tab too (see BannerContent.bannerButton) and the key doesn't pulse." with "Not the security code states: Power can't fix those, so their banner keeps an Enter code button on the Remote tab too (see BannerContent.bannerButton)."
- `LensStatusScreen.kt:167-169`: replace "and WakeFailedNoMac's banner sends people here specifically to set the MAC," with "and they are how the MAC and security code get changed,".
- `components/KeyIcons.kt:56`, `theme/Color.kt:57`, `components/ProjectorOffBanner.kt:61`: replace `WakeFailed/WakeFailedNoMac` with `WakeFailed/CodeNeeded/CodeWrong`.
- `components/ProjectorOffBanner.kt:142`: replace `WakeFailedNoMac's "Open Status"` with `the code states' "Enter code"`.

Then confirm nothing is left: `grep -rn "WakeFailedNoMac\|NO_MAC\|OpenStatus" app/src` must print nothing.

- [ ] **Step 11: Run the whole suite**

Run: `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, no `w:` lines, all tests pass.

- [ ] **Step 12: Commit**

```bash
git add -A app/src
git commit -m "Add security code availability states and the Power, banner and press rules for them"
```

---

### Task 3: View model — handle code errors everywhere, remember the code, and ask for the MAC

**Files:**
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/data/ProjectorPrefs.kt`
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/ConnectionViewModel.kt`
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/RemoteScreen.kt:269`, `MainTabsScaffold.kt` (banner PowerOn), `AppRoot.kt` (snackbar PowerOn)

**Interfaces:**
- Consumes: Task 1's `ProjectorSecurityCodeNeededException`, `ProjectorSecurityCodeWrongException`, `ProjectorConnection.setSecurityCode`, `closeCurrentSession`, `sanitizeSecurityCode`; Task 2's `CodeProblem`, `CodePrompt`, `_codeProblem`, `_codePrompt`, `powerPressAction`, `PowerPress`, `shouldAskForMacAfterConnect`.
- Produces (on `ConnectionViewModel`):
  - `enum class MacPromptReason { FIRST_CONNECTION, POWER, SETTINGS }` (top level, ui package)
  - `val macPrompt: StateFlow<MacPromptReason?>`, `fun openMacSettings()`, `fun dismissMacPrompt()`, `fun saveMacFromPrompt(input: String): Boolean`, `fun removeMacFromPrompt()`
  - `val securityCodeSaved: StateFlow<Boolean>`, `fun submitSecurityCode(input: String)`, `fun removeSecurityCode()`
  - `val codeSettingsOpen: StateFlow<Boolean>`, `fun openCodeSettings()` (the Status tab's entry: same sheet, plus "Remove security code")
  - `fun onPowerPressed()`; `powerOn()` becomes `private`
- Produces (on `ProjectorPrefs`): `savedSecurityCode: Flow<String?>`, `saveSecurityCode(code: String)`, `clearSecurityCode()`, `macPromptShown: Flow<Boolean>`, `setMacPromptShown()`

This task is wiring inside an `AndroidViewModel` (no JVM tests exist for it; its decisions were made pure and tested in Tasks 1–2). Verification is the full suite plus the on-device checks in Task 5.

- [ ] **Step 1: Add the prefs**

In `ProjectorPrefs.kt` add `import androidx.datastore.preferences.core.booleanPreferencesKey`, the keys

```kotlin
private val PROJECTOR_SECURITY_CODE_KEY = stringPreferencesKey("projector_security_code")
private val MAC_PROMPT_SHOWN_KEY = booleanPreferencesKey("mac_prompt_shown")
```

and in the class:

```kotlin
    // The AWOL Link security code (SecurityCode.kt). Kept across disconnects like the MAC; a
    // projector without a code greets "PJLINK 0" and never asks for it.
    val savedSecurityCode: Flow<String?> = context.projectorDataStore.data.map { it[PROJECTOR_SECURITY_CODE_KEY] }

    suspend fun saveSecurityCode(code: String) {
        context.projectorDataStore.edit { it[PROJECTOR_SECURITY_CODE_KEY] = code }
    }

    suspend fun clearSecurityCode() {
        context.projectorDataStore.edit { it.remove(PROJECTOR_SECURITY_CODE_KEY) }
    }

    // Whether the one-time "Turn it on from VMote" MAC prompt has been shown.
    val macPromptShown: Flow<Boolean> = context.projectorDataStore.data.map { it[MAC_PROMPT_SHOWN_KEY] ?: false }

    suspend fun setMacPromptShown() {
        context.projectorDataStore.edit { it[MAC_PROMPT_SHOWN_KEY] = true }
    }
```

- [ ] **Step 2: Add state and load the saved code before connecting**

In `ConnectionViewModel.kt`, imports: add `com.mkonieczki.valerionremote.net.ProjectorSecurityCodeWrongException`, `com.mkonieczki.valerionremote.net.sanitizeSecurityCode`. Above the class add:

```kotlin
/** Why the MAC sheet is open; each has its own wording (see macSheetCopy). */
enum class MacPromptReason { FIRST_CONNECTION, POWER, SETTINGS }
```

After `codePrompt`, add:

```kotlin
    // The MAC sheet, when open.
    private val _macPrompt = MutableStateFlow<MacPromptReason?>(null)
    val macPrompt: StateFlow<MacPromptReason?> = _macPrompt.asStateFlow()

    // Whether a security code is saved (the Status tab shows "Saved" / "None"; never the code).
    private val _securityCodeSaved = MutableStateFlow(false)
    val securityCodeSaved: StateFlow<Boolean> = _securityCodeSaved.asStateFlow()
```

In `init`, replace the coroutine that reads `savedIpAddress` and calls `connectTo` with:

```kotlin
        viewModelScope.launch {
            // The code first: the first poll after connecting must already sign in with it.
            // Same corrupt-prefs fallback as the address.
            val code = prefs.savedSecurityCode.catch { emit(null) }.first()
            connection.setSecurityCode(code)
            _securityCodeSaved.value = code != null
            // DataStore.data emits IOException if the prefs file is corrupt or unreadable.
            // viewModelScope has no exception handler, so an uncaught throw here would crash
            // the process on every launch with no way to recover short of clearing app data;
            // fall back to "no saved address" instead.
            prefs.savedIpAddress.catch { emit(null) }.first()?.let { connectTo(it) }
        }
```

- [ ] **Step 3: Record and clear code problems in the one send path**

Add private helpers after `noteWrite()`:

```kotlin
    // The projector asked for its code or rejected ours. Opens the sheet when the problem is new
    // (or changes), and when a code the user just entered was rejected — not on every poll round
    // while the user leaves it unanswered.
    private fun noteCodeProblem(problem: CodeProblem) {
        val previous = _codeProblem.value
        _codeProblem.value = problem
        if (previous != problem || _codePrompt.value?.checking == true) _codePrompt.value = CodePrompt(problem)
    }

    // A send got through (so the code, if any, was accepted): the problem and its sheet are over.
    private fun clearCodeProblem() {
        if (_codeProblem.value == null && _codePrompt.value?.checking != true) return
        _codeProblem.value = null
        _codePrompt.value = null
    }
```

Replace `trySendWithReceipt` with:

```kotlin
    // trySend, returning the connection's receipt (null if it didn't go out). Every send passes
    // through here, so this is where a security code problem is caught — before the generic
    // IOException, which would otherwise read it as "can't reach" and, in polling, as Off.
    private suspend fun trySendWithReceipt(command: AwolCommand, kind: SentKind): SendReceipt? = try {
        val receipt = connection.send(command)
        noteWrite()
        replyRouter.written(command.commandName, kind)
        clearCodeProblem()
        receipt
    } catch (e: ProjectorSecurityCodeNeededException) {
        noteCodeProblem(CodeProblem.NEEDED)
        null
    } catch (e: ProjectorSecurityCodeWrongException) {
        noteCodeProblem(CodeProblem.WRONG)
        null
    } catch (e: IOException) {
        null
    } catch (e: CancellationException) {
        // A poll stopped while this waited to go out, or just after it went. Which, we can't
        // tell; stamped, the entry ages out like any send, where unstamped it never would.
        replyRouter.written(command.commandName, kind)
        throw e
    }
```

In `sendOrRecover`, directly after `if (trySend(command, kind)) return true`, add:

```kotlin
        // It answered and wants a code: it hasn't moved, so no address search.
        if (_codeProblem.value != null) return false
```

- [ ] **Step 4: Simplify `sendCommand` and `sendSetting`**

`sendCommand` body becomes:

```kotlin
        if (holdBackPress()) return
        viewModelScope.launch {
            val name = command.commandName
            replyRouter.sent(name, SentKind.SETTING)
            if (!sendOrRecover(command, SentKind.SETTING)) {
                replyRouter.unsent(name, SentKind.SETTING)
                // A code problem has its own banner and sheet; "check Wi-Fi" would be wrong.
                if (_codeProblem.value == null) showMessage("Can't reach projector — check Wi-Fi")
            }
        }
```

`sendSetting` body becomes:

```kotlin
        if (holdBackPress()) return
        viewModelScope.launch {
            val name = command.commandName
            replyRouter.sent(name, SentKind.SETTING)
            if (!sendOrRecover(command, SentKind.SETTING)) {
                replyRouter.unsent(name, SentKind.SETTING)
                if (_codeProblem.value == null) showMessage("Can't reach projector — check Wi-Fi")
                return@launch
            }
            quietQuery(command.query)
        }
```

- [ ] **Step 5: Power On handles code problems**

In `sendPowerOn()`, the `retryOnIoError` call becomes:

```kotlin
            retryOnIoError(
                windowMs = POWER_ON_RETRY_WINDOW_MS,
                intervalMs = 1_000,
                // It answered and wants its code: another 22 s of asking won't change that.
                giveUpOn = { it is ProjectorSecurityCodeNeededException || it is ProjectorSecurityCodeWrongException },
            ) {
                // Registered per attempt, so the Status tab's POWR query can't be answered by
                // Power On's reply (or the other way round); a failed attempt reached nothing.
                replyRouter.sent(name, SentKind.SETTING)
                try {
                    connection.send(AwolCommands.POWER_ON)
                    noteWrite()
                    replyRouter.written(name, SentKind.SETTING)
                    clearCodeProblem()
                } catch (e: IOException) {
                    replyRouter.unsent(name, SentKind.SETTING)
                    throw e
                }
            }
            null
```

and replace the `catch (e: ProjectorSecurityCodeNeededException)` block after it with:

```kotlin
        } catch (e: ProjectorSecurityCodeNeededException) {
            // It woke and answered: the code banner and sheet take it from here, and entering
            // the code sends Power On again (submitSecurityCode).
            noteCodeProblem(CodeProblem.NEEDED)
            null
        } catch (e: ProjectorSecurityCodeWrongException) {
            noteCodeProblem(CodeProblem.WRONG)
            null
```

(keep the final `catch (e: IOException)` block as is.)

Make `powerOn()` `private` and add above it:

```kotlin
    /** Power from anywhere in the UI: powers on, or first asks for what's missing (see powerPressAction). */
    fun onPowerPressed() {
        when (powerPressAction(availability.value, hasMac = _wakeMacAddress.value != null)) {
            PowerPress.POWER_ON -> powerOn()
            PowerPress.ASK_FOR_MAC -> _macPrompt.value = MacPromptReason.POWER
            PowerPress.ASK_FOR_CODE -> openCodePrompt()
        }
    }
```

- [ ] **Step 6: No address search while a code is the problem**

In `decideRound`, change the `RoundVerdict.FAILED -> when (...) { ... }` branch to:

```kotlin
            RoundVerdict.FAILED ->
                // It answered and wants its code: availability already says so, and a search
                // would only find it where it is.
                if (_codeProblem.value != null) {
                    _pollOutcome.value = PollOutcome.FAILED
                } else when (
                    unansweredRoundAction(
                        waking = wakeInProgress(_wake.value, now),
                        searching = backgroundSearchJob?.isActive == true,
                        lastSearchAtMs = lastBackgroundSearchAtMs,
                        nowMs = now,
                    )
                ) {
                    UnansweredRoundAction.OFF -> _pollOutcome.value = PollOutcome.FAILED
                    UnansweredRoundAction.SEARCH_FIRST -> {
                        if (pollJob?.isActive != true) return
                        startBackgroundSearch(generation)
                        return
                    }
                    UnansweredRoundAction.AWAIT_SEARCH -> return
                }
```

(Keep the two existing comments inside `SEARCH_FIRST` exactly as they are in the current file.)

- [ ] **Step 7: Entering and removing the code**

First add the Status-tab flag after `securityCodeSaved`:

```kotlin
    // Whether the code sheet was opened from the Status tab (it then offers "Remove security code").
    private val _codeSettingsOpen = MutableStateFlow(false)
    val codeSettingsOpen: StateFlow<Boolean> = _codeSettingsOpen.asStateFlow()
```

add one helper that every "close the code sheet" goes through, and use it in `dismissCodePrompt()` (from Task 2), `clearCodeProblem()` (Step 3) and `resetAvailability()` in place of `_codePrompt.value = null`:

```kotlin
    private fun closeCodePrompt() {
        _codePrompt.value = null
        _codeSettingsOpen.value = false
    }
```

Then add after `dismissCodePrompt()`:

```kotlin
    /**
     * Saves and uses [input] as the security code, then checks it straight away: a query (or, if
     * Power On is in progress, Power On again — with "Network IP Control Port" on, a wake that
     * isn't followed by a power command goes back to sleep). The sheet shows "checking" until the
     * projector accepts it (sheet closes) or rejects it (sheet shows the error).
     */
    fun submitSecurityCode(input: String) {
        val code = sanitizeSecurityCode(input)
        if (code.isEmpty()) return
        connection.setSecurityCode(code)
        _securityCodeSaved.value = true
        _codePrompt.value = CodePrompt(_codeProblem.value ?: CodeProblem.NEEDED, checking = true)
        viewModelScope.launch {
            try {
                prefs.saveSecurityCode(code)
            } catch (e: IOException) {
                showMessage("Couldn't save the security code")
            }
            if (uiState.value !is ConnectionUiState.Connected) {
                closeCodePrompt()
                return@launch
            }
            // A session opened with the old code (or none) would take the next send unchecked.
            connection.closeCurrentSession()
            val sent = if (wakeInProgress(_wake.value, SystemClock.elapsedRealtime())) {
                sendOrRecoverSetting(AwolCommands.POWER_ON)
            } else {
                quietQuery(AwolCommands.POWER_QUERY) != null
            }
            // Neither accepted nor rejected — nothing answered at all. Close the sheet; the
            // banner says what's wrong now.
            if (!sent && _codePrompt.value?.checking == true) closeCodePrompt()
        }
    }

    /** The Status tab's Security code key: the same sheet, plus "Remove security code" when one is saved. */
    fun openCodeSettings() {
        openCodePrompt()
        _codeSettingsOpen.value = true
    }

    /** Forgets the security code (the sheet's "Remove security code", Status tab only). */
    fun removeSecurityCode() {
        connection.setSecurityCode(null)
        _securityCodeSaved.value = false
        closeCodePrompt()
        viewModelScope.launch {
            try {
                prefs.clearSecurityCode()
            } catch (e: IOException) {
                // Best-effort, like clearing the MAC.
            }
            connection.closeCurrentSession()
        }
    }
```

- [ ] **Step 8: The MAC prompts**

Add after `clearWakeMacAddress()`:

```kotlin
    /** The Status tab's Add MAC / Change MAC. */
    fun openMacSettings() {
        _macPrompt.value = MacPromptReason.SETTINGS
    }

    fun dismissMacPrompt() {
        _macPrompt.value = null
    }

    /**
     * Saves the MAC typed into the sheet; false (sheet stays open) if it isn't a valid MAC. From
     * the Power prompt it then powers on straight away ("Save and turn on").
     */
    fun saveMacFromPrompt(input: String): Boolean {
        if (!setWakeMacAddress(input)) return false
        val reason = _macPrompt.value
        _macPrompt.value = null
        if (reason == MacPromptReason.POWER) powerOn()
        return true
    }

    fun removeMacFromPrompt() {
        clearWakeMacAddress()
        _macPrompt.value = null
    }

    // Once per install, after connecting with no MAC saved: the only moment we can ask before the
    // user needs it. "Not now" is final for this prompt; pressing Power asks again.
    private suspend fun askForMacOnce() {
        try {
            val savedMac = prefs.savedMacAddress.first()
            if (!shouldAskForMacAfterConnect(savedMac, prefs.macPromptShown.first())) return
            prefs.setMacPromptShown()
            _macPrompt.value = MacPromptReason.FIRST_CONNECTION
        } catch (e: IOException) {
            // A convenience only; Power still asks.
        }
    }
```

In `connectTo`, after `_uiState.value = ConnectionUiState.Connected(ipAddress)`, add `askForMacOnce()`.

- [ ] **Step 9: Point every Power entry at `onPowerPressed`**

- `RemoteScreen.kt:269`: `{ viewModel.powerOn() },` → `{ viewModel.onPowerPressed() },`
- `MainTabsScaffold.kt`: `BannerButtonAction.PowerOn -> viewModel.powerOn()` → `BannerButtonAction.PowerOn -> viewModel.onPowerPressed()`
- `AppRoot.kt`: `UiAction.PowerOn -> viewModel.powerOn()` → `UiAction.PowerOn -> viewModel.onPowerPressed()`

Then `grep -rn "\.powerOn()" app/src/main` must print only uses inside `ConnectionViewModel.kt`.

- [ ] **Step 10: Run the whole suite**

Run: `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew testDebugUnitTest assembleDebug lintDebug`
Expected: BUILD SUCCESSFUL, no `w:` lines, all tests pass, no new lint findings in `.kt` files.

- [ ] **Step 11: Commit**

```bash
git add -A app/src
git commit -m "Handle the security code in every send, remember it, and ask for the MAC when it's needed"
```

---

### Task 4: The MAC and security code sheets, and the Status tab

**Files:**
- Create: `app/src/main/java/com/mkonieczki/valerionremote/ui/components/RecessedTextField.kt`
- Create: `app/src/main/java/com/mkonieczki/valerionremote/ui/SetupSheets.kt`
- Create: `app/src/test/java/com/mkonieczki/valerionremote/ui/SetupSheetsTest.kt`
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/DiscoveryParts.kt` (replace the private `IpAddressField`, lines 311–end of that function, with `RecessedTextField`)
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/AppRoot.kt`
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/LensStatusScreen.kt` (`ConnectionCard`, delete `WakeMacDialog`)

**Interfaces:**
- Consumes: Task 3's `macPrompt`, `codePrompt`, `securityCodeSaved`, `wakeMacAddress`, `saveMacFromPrompt`, `dismissMacPrompt`, `removeMacFromPrompt`, `openMacSettings`, `submitSecurityCode`, `dismissCodePrompt`, `removeSecurityCode`, `openCodePrompt`; Task 1's `SECURITY_CODE_MAX_LENGTH`, `sanitizeSecurityCode`; existing `WakeOnLan.normalizeMac(input: String): String?`, `RubberKey`, `KeyTone`, `PanelLabel`, `DisplayRows`, `DisplayItem`, `TextKey`, `LocalKeysDimmed`, `RecessWell`.
- Produces: `RecessedTextField(...)`, `MacAddressSheet(...)`, `SecurityCodeSheet(...)`, `data class MacSheetCopy`, `fun macSheetCopy(reason: MacPromptReason): MacSheetCopy`.

- [ ] **Step 1: Write the failing copy test**

Create `app/src/test/java/com/mkonieczki/valerionremote/ui/SetupSheetsTest.kt`:

```kotlin
package com.mkonieczki.valerionremote.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class SetupSheetsTest {

    @Test
    fun `after first connecting, the MAC sheet explains it's a one-time step`() {
        assertEquals(
            MacSheetCopy(
                title = "Turn it on from VMote",
                body = "To wake the projector from standby, VMote needs its MAC address. You only do this once.",
                dismissLabel = "Not now",
                saveLabel = "Save",
            ),
            macSheetCopy(MacPromptReason.FIRST_CONNECTION),
        )
    }

    @Test
    fun `from Power, the MAC sheet saves and turns it on`() {
        assertEquals(
            MacSheetCopy(
                title = "Add the MAC address to turn it on",
                body = "The projector is in standby, so VMote wakes it using its MAC address.",
                dismissLabel = "Cancel",
                saveLabel = "Save and turn on",
            ),
            macSheetCopy(MacPromptReason.POWER),
        )
    }

    @Test
    fun `from the Status tab, the MAC sheet is neutral`() {
        assertEquals(
            MacSheetCopy(
                title = "MAC address",
                body = "Power On wakes the projector from standby using its MAC address.",
                dismissLabel = "Cancel",
                saveLabel = "Save",
            ),
            macSheetCopy(MacPromptReason.SETTINGS),
        )
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew testDebugUnitTest --tests 'com.mkonieczki.valerionremote.ui.SetupSheetsTest'`
Expected: FAIL — `MacSheetCopy` / `macSheetCopy` unresolved.

- [ ] **Step 3: Extract `RecessedTextField`**

Create `components/RecessedTextField.kt` from the body of `DiscoveryParts.IpAddressField`, generalised:

```kotlin
package com.mkonieczki.valerionremote.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.ui.theme.RecessWell

/**
 * A sunken entry well, like the panels on the tabs, instead of Material's outlined text field.
 * The border lights orange while it has focus, or the error colour when [isError]. [hidden] shows
 * dots instead of the text (the security code); [trailing] sits at the end (its show/hide eye).
 */
@Composable
fun RecessedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    description: String,
    keyboardOptions: KeyboardOptions,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    hidden: Boolean = false,
    isError: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    val edge = when {
        isError -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.error)
        focused -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
        else -> BorderStroke(1.dp, Brush.verticalGradient(listOf(Color.Black, Color.White.copy(alpha = 0.04f))))
    }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        visualTransformation = if (hidden) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = keyboardOptions,
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = description },
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(shape)
                    .background(RecessWell)
                    .border(edge, shape)
                    .padding(start = 16.dp, end = if (trailing != null) 4.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty() && placeholder != null) {
                        Text(placeholder, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.outline)
                    }
                    inner()
                }
                trailing?.invoke()
            }
        },
    )
}
```

In `DiscoveryParts.kt`, delete the private `IpAddressField` function (and its comment), and in `ManualIpSheet` replace the `IpAddressField(...)` call with:

```kotlin
            RecessedTextField(
                value = ipAddress,
                onValueChange = { ipAddress = it },
                description = "Projector IP address",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                onDone = { if (canConnect) onConnect(ipAddress.trim()) },
                modifier = Modifier.focusRequester(focusRequester),
            )
```

Add `import com.mkonieczki.valerionremote.ui.components.RecessedTextField` and remove imports that become unused (`BasicTextField`, `onFocusChanged`, `SolidColor`, `semantics`/`contentDescription`, `RecessWell` — only if nothing else in the file uses them; the build must stay warning-free).

- [ ] **Step 4: Write `SetupSheets.kt`**

```kotlin
package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.CodeProblem
import com.mkonieczki.valerionremote.net.WakeOnLan
import com.mkonieczki.valerionremote.net.sanitizeSecurityCode
import com.mkonieczki.valerionremote.ui.components.KeyIcons
import com.mkonieczki.valerionremote.ui.components.KeyTone
import com.mkonieczki.valerionremote.ui.components.PanelLabel
import com.mkonieczki.valerionremote.ui.components.RecessedTextField
import com.mkonieczki.valerionremote.ui.components.RubberKey
import com.mkonieczki.valerionremote.ui.theme.LampOrange
import com.mkonieczki.valerionremote.ui.theme.OnInkVariant
import com.mkonieczki.valerionremote.ui.theme.RecessWell

/** The MAC sheet's wording for why it's open. */
data class MacSheetCopy(val title: String, val body: String, val dismissLabel: String, val saveLabel: String)

fun macSheetCopy(reason: MacPromptReason): MacSheetCopy = when (reason) {
    MacPromptReason.FIRST_CONNECTION -> MacSheetCopy(
        title = "Turn it on from VMote",
        body = "To wake the projector from standby, VMote needs its MAC address. You only do this once.",
        dismissLabel = "Not now",
        saveLabel = "Save",
    )
    MacPromptReason.POWER -> MacSheetCopy(
        title = "Add the MAC address to turn it on",
        body = "The projector is in standby, so VMote wakes it using its MAC address.",
        dismissLabel = "Cancel",
        saveLabel = "Save and turn on",
    )
    MacPromptReason.SETTINGS -> MacSheetCopy(
        title = "MAC address",
        body = "Power On wakes the projector from standby using its MAC address.",
        dismissLabel = "Cancel",
        saveLabel = "Save",
    )
}

private const val MAC_LOCATION = "All Settings → System → About → Status"
private const val CODE_LOCATION = "All Settings → Inputs → External Inputs → AWOL Link"

/** The MAC sheet (mockups 1–2): why, where to find it, the field, and dismiss / save keys. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MacAddressSheet(
    reason: MacPromptReason,
    currentMac: String?,
    onDismiss: () -> Unit,
    onSave: (String) -> Boolean,
    onRemove: (() -> Unit)?,
) {
    val copy = macSheetCopy(reason)
    var input by rememberSaveable { mutableStateOf(currentMac.orEmpty()) }
    var invalid by rememberSaveable { mutableStateOf(false) }
    val valid = WakeOnLan.normalizeMac(input) != null
    val save = { if (!onSave(input)) invalid = true }
    SetupSheet(onDismiss = onDismiss) {
        SheetHeading(copy.title, copy.body)
        WhereToFind("On the projector", MAC_LOCATION)
        PanelLabel("MAC address")
        RecessedTextField(
            value = input,
            onValueChange = { input = it; invalid = false },
            description = "MAC address",
            placeholder = "e.g. 00:1A:2B:3C:4D:5E",
            isError = invalid,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Ascii,
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
            onDone = save,
            modifier = Modifier.focusRequester(rememberAutoFocus()),
        )
        if (invalid) ErrorText("Enter the 12-character address, like a1:b2:c3:d4:e5:f6")
        SheetKeys(
            dismissLabel = copy.dismissLabel,
            onDismiss = onDismiss,
            confirmLabel = copy.saveLabel,
            confirmEnabled = valid,
            onConfirm = save,
        )
        if (onRemove != null) {
            TextButton(onClick = onRemove, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Remove MAC address", color = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

/** The security code sheet (mockups 3–4): hidden field with show/hide, and the wrong-code state. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityCodeSheet(
    prompt: CodePrompt,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
    onRemove: (() -> Unit)?,
) {
    var input by rememberSaveable { mutableStateOf("") }
    var shown by rememberSaveable { mutableStateOf(false) }
    // The error shows until the user starts typing a new code.
    var edited by rememberSaveable(prompt) { mutableStateOf(false) }
    val wrong = prompt.problem == CodeProblem.WRONG && !prompt.checking && !edited
    val submit = { if (input.isNotEmpty() && !prompt.checking) onSubmit(input) }
    SetupSheet(onDismiss = onDismiss) {
        SheetHeading("Enter the security code", "This projector has an AWOL Link security code. VMote will remember it.")
        WhereToFind("Set on the projector at", CODE_LOCATION)
        PanelLabel("Security code")
        RecessedTextField(
            value = input,
            onValueChange = { input = sanitizeSecurityCode(it); edited = true },
            description = "Security code",
            hidden = !shown,
            isError = wrong,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
            onDone = submit,
            trailing = {
                IconButton(onClick = { shown = !shown }) {
                    Icon(
                        if (shown) KeyIcons.EyeOff else KeyIcons.Eye,
                        contentDescription = if (shown) "Hide code" else "Show code",
                        tint = OnInkVariant,
                    )
                }
            },
            modifier = Modifier.focusRequester(rememberAutoFocus()),
        )
        if (wrong) ErrorText("That code didn't work. Check it on the projector and try again.")
        SheetKeys(
            dismissLabel = "Cancel",
            onDismiss = onDismiss,
            confirmLabel = if (prompt.checking) "Checking…" else "Connect",
            confirmEnabled = input.isNotEmpty() && !prompt.checking,
            onConfirm = submit,
        )
        if (onRemove != null) {
            TextButton(onClick = onRemove, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Remove security code", color = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SetupSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
private fun SheetHeading(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// The recessed "where to find it" note: an info dot, a small heading and the menu path.
@Composable
private fun WhereToFind(heading: String, path: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(RecessWell)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier.size(28.dp).clip(CircleShape).background(LampOrange.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(KeyIcons.Info, contentDescription = null, tint = LampOrange, modifier = Modifier.size(16.dp))
        }
        Column {
            PanelLabel(heading)
            Text(path, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ErrorText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

@Composable
private fun SheetKeys(
    dismissLabel: String,
    onDismiss: () -> Unit,
    confirmLabel: String,
    confirmEnabled: Boolean,
    onConfirm: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val shape = RoundedCornerShape(14.dp)
        val label = @Composable { text: String ->
            Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        RubberKey(onClick = onDismiss, modifier = Modifier.height(50.dp).weight(1f), shape = shape) { label(dismissLabel) }
        RubberKey(
            onClick = onConfirm,
            modifier = Modifier.height(50.dp).weight(1.4f),
            shape = shape,
            // Orange only once there's something valid to confirm (like the IP sheet's Connect).
            tone = if (confirmEnabled) KeyTone.Power else KeyTone.Rubber,
            enabled = confirmEnabled,
        ) { label(confirmLabel) }
    }
}

// Opens the sheet straight onto the keyboard: typing is the only thing to do there.
@Composable
private fun rememberAutoFocus(): FocusRequester {
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) { requester.requestFocus() }
    return requester
}
```

`KeyIcons` has no `Eye`, `EyeOff` or `Info` yet. Add them to `components/KeyIcons.kt` (icons are built with `strokeIcon(name, vararg paths)` from 24×24 SVG path data):

```kotlin
    val Eye = strokeIcon("Eye", "M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z", "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0")
    val EyeOff = strokeIcon("EyeOff", "M3 3l18 18", "M10.6 5.1A10.9 10.9 0 0 1 12 5c6.4 0 10 7 10 7a17.6 17.6 0 0 1-3.2 4.2", "M6.6 6.6A17.4 17.4 0 0 0 2 12s3.6 7 10 7a10.4 10.4 0 0 0 5.4-1.6", "M9.9 9.9a3 3 0 0 0 4.2 4.2")
    val Info = strokeIcon("Info", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0", "M12 11v5", "M12 7.5v.5")
```

Add them to the `KeyIcons` object after `Warning` (the file writes circles as two arcs, as above).

- [ ] **Step 5: Host the sheets in `AppRoot`**

After the `when (val state = uiState) { ... }` block, add:

```kotlin
    // Over whichever screen is showing. The security code comes first: nothing works until it's right.
    val codePrompt by viewModel.codePrompt.collectAsState()
    val codeSettingsOpen by viewModel.codeSettingsOpen.collectAsState()
    val securityCodeSaved by viewModel.securityCodeSaved.collectAsState()
    val macPrompt by viewModel.macPrompt.collectAsState()
    val wakeMacAddress by viewModel.wakeMacAddress.collectAsState()
    val code = codePrompt
    val mac = macPrompt
    when {
        code != null -> SecurityCodeSheet(
            prompt = code,
            onDismiss = viewModel::dismissCodePrompt,
            onSubmit = viewModel::submitSecurityCode,
            onRemove = if (codeSettingsOpen && securityCodeSaved) viewModel::removeSecurityCode else null,
        )
        mac != null -> MacAddressSheet(
            reason = mac,
            currentMac = wakeMacAddress,
            onDismiss = viewModel::dismissMacPrompt,
            onSave = viewModel::saveMacFromPrompt,
            onRemove = if (mac == MacPromptReason.SETTINGS && wakeMacAddress != null) viewModel::removeMacFromPrompt else null,
        )
    }
```

- [ ] **Step 6: Status tab `ConnectionCard`**

In `LensStatusScreen.kt`, replace `ConnectionCard`'s body and delete `WakeMacDialog` entirely (plus imports only it used: `KeyboardActions`, `KeyboardOptions`, `ImeAction`, `KeyboardCapitalization`, `KeyboardType` — remove each only if unused elsewhere in the file):

```kotlin
@Composable
private fun ConnectionCard(
    viewModel: ConnectionViewModel,
    connectedIpAddress: String,
    modifier: Modifier = Modifier,
) {
    val wakeMacAddress by viewModel.wakeMacAddress.collectAsState()
    val securityCodeSaved by viewModel.securityCodeSaved.collectAsState()
    // Not "no readings right now": those also age out, e.g. ten seconds after Standby.
    val hasReplied by viewModel.hasReplied.collectAsState()

    RecessedPanel(modifier = modifier, label = "Connection") {
        Text("Connected to $connectedIpAddress", style = MaterialTheme.typography.bodyMedium)
        if (!hasReplied) {
            Text(
                "No reply from the projector yet — check the IP and that it's on the same Wi-Fi.",
                style = MaterialTheme.typography.bodySmall,
                color = OnInkVariant,
            )
        }
        DisplayRows(
            listOf(
                DisplayItem("Wake from standby", wakeMacAddress ?: "Not set"),
                DisplayItem("Security code", if (securityCodeSaved) "Saved" else "None"),
            ),
        )
        // Disconnect, the MAC and the security code aren't projector commands — they work while
        // off (design.md), and they are how the MAC and security code get changed, so these keys
        // must not look inactive like the rest of the (genuinely blocked) UI.
        CompositionLocalProvider(LocalKeysDimmed provides false) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextKey(
                    if (wakeMacAddress == null) "Add MAC" else "Change MAC",
                    { viewModel.openMacSettings() },
                    Modifier.weight(1f),
                    height = 40.dp,
                )
                TextKey("Security code", { viewModel.openCodeSettings() }, Modifier.weight(1f), height = 40.dp)
            }
            TextKey("Disconnect", { viewModel.disconnect() }, Modifier.fillMaxWidth(), height = 40.dp)
        }
    }
}
```

(`rememberSaveable`, `mutableStateOf` imports may become unused; the file uses `androidx.compose.runtime.*`, so nothing to remove there. Keep `import androidx.compose.runtime.saveable.rememberSaveable` only if something else in the file still uses it.)

- [ ] **Step 7: Run the whole suite**

Run: `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew testDebugUnitTest assembleDebug lintDebug`
Expected: BUILD SUCCESSFUL, no `w:` lines, all tests pass (3 new SetupSheets tests), no new lint findings in `.kt` files.

- [ ] **Step 8: Check the sheets on the emulator (layout only)**

Emulator only (serial `emulator-5554`, the `Fold` AVD); never the phone here. `adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk`, then:
- Status tab → "Add MAC" / "Change MAC" → sheet titled "MAC address" with the location note; an invalid entry turns the field red with the hint; "Remove MAC address" shows when a MAC is saved.
- Status tab → "Security code" → sheet with hidden field and eye toggle; Connect stays plain until something is typed.
- Screenshot both at the cover-screen width (`adb -s emulator-5554 shell wm density 468`, reset afterwards with `wm density reset`) and confirm nothing is clipped and the keyboard doesn't cover the keys.

- [ ] **Step 9: Commit**

```bash
git add -A app/src
git commit -m "Add the MAC and security code sheets, and show both settings on the Status tab"
```

---

### Task 5: Verify on the real projector (main session only)

**Files:** none (verification). Record results in the branch's final summary.

The projector currently has security code `1234` set (the user chose to keep it). The phone's VMote has MAC `b8:d8:2d:ad:2b:b6` and address `192.168.68.69` saved and no security code. Put the projector back in standby at the end.

- [ ] **Step 1: Install on the phone**

`adb -s RFCX70GHXBB install -r app/build/outputs/apk/debug/app-debug.apk`; confirm the saved IP and MAC survived: `adb -s RFCX70GHXBB exec-out run-as com.mkonieczki.valerionremote cat files/datastore/projector_prefs.preferences_pb | strings`.

- [ ] **Step 2: Code needed**

Open VMote with the projector in standby, press Power (MAC saved → Wake-on-LAN). Expected: Waking, then the "Needs a security code" banner and the code sheet open by themselves — no "Projector is off", no "Can't reach projector".

- [ ] **Step 3: Wrong code, then right code**

Enter `9999` → "Checking…" then the red field and "That code didn't work…". Enter `1234` → sheet closes, the banner clears once it reports on, keys light up; the prefs file now contains `projector_security_code`.

- [ ] **Step 4: Status tab**

"Security code: Saved"; "Security code" key opens the sheet with "Remove security code".

- [ ] **Step 5: Power with no MAC**

Status → Change MAC → Remove MAC address. Put the projector in Standby (moon key). Press Power → the "Add the MAC address to turn it on" sheet opens instead of trying. Enter `b8:d8:2d:ad:2b:b6` → "Save and turn on" → it wakes.

- [ ] **Step 6: First-connection prompt**

Don't reproduce this on the phone (it would mean wiping the user's saved settings). Verify on the emulator instead: fresh install there (`adb -s emulator-5554 uninstall com.mkonieczki.valerionremote` then install), connect via "Know the IP address?" to `10.0.2.2` → "Turn it on from VMote" appears once; "Not now" → reconnecting doesn't show it again.

- [ ] **Step 7: Leave the projector in standby**

Moon key; confirm the "Projector is off" banner. Report every step's result (pass/fail with what was seen).
