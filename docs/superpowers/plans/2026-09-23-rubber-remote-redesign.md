# Rubber-Remote Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Restyle all four tabs as a "soft-touch rubber" physical remote, add live projector readings (lit keys, display windows) with background polling, and fill the unfolded Remote with a display window, picture-mode panel and black-level panel.

**Architecture:** Pure, JVM-tested helpers (`net/StatusFormatting.kt`, new `net/ProjectorReadings.kt`) decide formatting, which key is lit, the picture-mode group, luminance steps and staleness. `ConnectionViewModel` gains timestamped readings, a quiet poll loop and `sendSetting`. A new `ui/components/` package draws every key, rocker, D-pad, panel and display; the four screen files are rewritten on top of it.

**Tech Stack:** Kotlin, Jetpack Compose (BOM 2026.06.01 → compose-ui 1.11.4, material3 1.4.0), lifecycle 2.10.0, kotlinx-coroutines 1.11.0, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-09-23-rubber-remote-redesign-design.md`. Visual reference: `docs/superpowers/mockups/2026-09-23-*.html`. Where spec and mockup disagree, the spec wins.

## Global Constraints

- `compileSdk = 36`. Do **not** add or bump any dependency except `androidx.lifecycle:lifecycle-runtime-compose:2.10.0` (Task 4). Newer lifecycle/core versions require compileSdk 37 and break the build.
- Every Gradle command needs `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home` prefixed. Run `clean` as its own invocation, never together with a build task.
- `adb` is at `/opt/homebrew/share/android-commandlinetools/platform-tools/adb` (not on PATH). The phone's serial is `RFCX70GHXBB`; an emulator may also be attached, so always pass `-s`.
- Command strings in `AwolCommand.kt` must not change.
- Colours come from `ui/theme/Color.kt`; no screen hard-codes a colour.
- Poll interval **3 seconds**; a reading older than **10 seconds** is unknown.
- Polling never emits to `errorEvents` and never triggers address recovery.
- The first input key is labelled "Home Screen" (the round Home key does something else).
- The app is for other owners too: never hard-code the user's IP, MAC or projector name.
- Work on branch `rubber-remote`. Commit messages end with:
  `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`

---

### Task 1: Readable signal format

**Files:**
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/net/StatusFormatting.kt` (the `formatSignalInfo` function and its doc comment)
- Test: `app/src/test/java/com/mkonieczki/valerionremote/net/StatusFormattingTest.kt`

**Interfaces:**
- Produces: `fun formatSignalInfo(raw: String): String?` (same signature, new output shape)

- [ ] **Step 0: Create the branch**

```bash
cd /Users/michaelkonieczki/Documents/Claude_Projects/Valerion_Remote
git checkout -b rubber-remote
```

- [ ] **Step 1: Replace the existing "shows the video format" test with the new expectations**

In `StatusFormattingTest.kt`, replace the whole `signal info shows the video format` test with:

```kotlin
    @Test
    fun `signal info shows resolution and refresh rate`() {
        assertEquals("3840×2160 · 60 Hz", formatSignalInfo("3840*2160p@60Hz 1 10 2 1 1"))
        // Captured 2026-09-23 while Dolby Vision + Atmos played from a built-in app.
        assertEquals("3840×2160 · 25 Hz", formatSignalInfo("3840*2160p@25Hz 3 2 0 4 0"))
    }

    @Test
    fun `interlaced signals keep their i`() {
        assertEquals("1920×1080i · 50 Hz", formatSignalInfo("1920*1080i@50Hz 1 8 0 0 0"))
    }

    @Test
    fun `fractional refresh rates are kept`() {
        assertEquals("1920×1080 · 23.976 Hz", formatSignalInfo("1920*1080p@23.976Hz"))
    }

    @Test
    fun `an unexpected video format is shown as sent`() {
        assertEquals("weird", formatSignalInfo("weird 1 2 3 4 5"))
    }
```

- [ ] **Step 2: Run the tests and watch them fail**

Run: `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew -q testDebugUnitTest --tests '*StatusFormattingTest*'`
Expected: FAIL. `signal info shows resolution and refresh rate` expects `3840×2160 · 60 Hz` but gets `3840*2160p@60Hz`.

- [ ] **Step 3: Implement**

Replace `formatSignalInfo` and its doc comment in `StatusFormatting.kt` with:

```kotlin
// "3840*2160p@60Hz": width, height, p/i, refresh rate (sometimes fractional, e.g. 23.976).
private val VIDEO_FORMAT = Regex("""^(\d+)\*(\d+)([pi])@(\d+(?:\.\d+)?)Hz$""")

/**
 * e.g. "3840*2160p@60Hz 1 10 2 1 1" -> "3840×2160 · 60 Hz" (interlaced keeps its "i":
 * "1920×1080i · 50 Hz"); "No signal" when nothing is playing.
 */
fun formatSignalInfo(raw: String): String? {
    val videoFormat = raw.trim().substringBefore(" ")
    // "255" is the sheet's "no information"; the projector sends 0*0p@0Hz on its own home screen.
    val noSignal = videoFormat.isEmpty() ||
        videoFormat == "255" ||
        videoFormat.startsWith("0*0p")
    if (noSignal) return "No signal"
    val match = VIDEO_FORMAT.matchEntire(videoFormat) ?: return videoFormat
    val (width, height, scan, rate) = match.destructured
    val interlaced = if (scan == "i") "i" else ""
    return "$width×$height$interlaced · $rate Hz"
}
```

- [ ] **Step 4: Run the tests and watch them pass**

Run: `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew -q testDebugUnitTest --tests '*StatusFormattingTest*'`
Expected: PASS. The `no signal` tests still pass unchanged.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/net/StatusFormatting.kt app/src/test/java/com/mkonieczki/valerionremote/net/StatusFormattingTest.kt
git commit -m "Show the signal as resolution and refresh rate

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 2: Reading helpers (lit keys, picture-mode group, luminance steps, staleness, query tracking)

**Files:**
- Create: `app/src/main/java/com/mkonieczki/valerionremote/net/ProjectorReadings.kt`
- Test: `app/src/test/java/com/mkonieczki/valerionremote/net/ProjectorReadingsTest.kt`

**Interfaces:**
- Consumes: `AwolCommand(code, label)`, `AwolCommands.*` (existing)
- Produces (all in package `com.mkonieczki.valerionremote.net`):
  - `val AwolCommand.commandName: String`: `"%3PICT Dolby Vision Dark"` → `"PICT"`
  - `val AwolCommand.parameter: String`: `"%3PICT Dolby Vision Dark"` → `"Dolby Vision Dark"`, `""` if none
  - `val AwolCommand.query: AwolCommand`: `"%1INPT 31"` → `AwolCommand("%1INPT ?", "HDMI 1 status")`
  - `fun isActive(command: AwolCommand, readings: Map<String, String>): Boolean`
  - `enum class PictureGroup(val label: String, val modes: List<AwolCommand>) { SDR, HDR, HDR10_PLUS, DOLBY_VISION }`
  - `fun pictureGroupOf(pictureMode: String?, signalInfo: String?): PictureGroup?`
  - `const val LASER_LUMINANCE_MAX = 10`
  - `fun steppedLuminance(current: String?, delta: Int): Int?`
  - `data class Reading(val value: String, val receivedAtMs: Long)`
  - `const val READING_MAX_AGE_MS = 10_000L`
  - `fun pruneStale(readings: Map<String, Reading>, nowMs: Long, maxAgeMs: Long = READING_MAX_AGE_MS): Map<String, Reading>`
  - `class QueryTracker { fun sent(commandName: String); fun answered(commandName: String): Boolean; fun clear() }`

- [ ] **Step 1: Write the failing tests**

Create `ProjectorReadingsTest.kt`:

```kotlin
package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Everything the redesigned tabs decide from the projector's replies: which key is lit, which
// picture-mode group is playing, what one −/+ press sends, and when a reading is too old to trust.
class ProjectorReadingsTest {

    @Test
    fun `a command's name and parameter are split out of its code`() {
        assertEquals("PICT", AwolCommands.PICTURE_MODES_DOLBY_VISION[1].commandName)
        assertEquals("Dolby Vision Dark", AwolCommands.PICTURE_MODES_DOLBY_VISION[1].parameter)
        assertEquals("INPT", AwolCommands.INPUT_HDMI1.commandName)
        assertEquals("31", AwolCommands.INPUT_HDMI1.parameter)
        assertEquals("", AwolCommands.SEARCH.parameter)
    }

    @Test
    fun `a setting's query asks for the same thing`() {
        assertEquals("%1INPT ?", AwolCommands.INPUT_HDMI1.query.code)
        assertEquals("%3LASL ?", AwolCommands.laserLuminance(7).query.code)
        assertEquals("%3PICT ?", AwolCommands.PICTURE_MODES_SDR[0].query.code)
    }

    @Test
    fun `a key is lit when the reading matches its parameter`() {
        val readings = mapOf("PICT" to "Dolby Vision Dark", "ENBL" to "2", "INPT" to "30")
        assertTrue(isActive(AwolCommands.PICTURE_MODES_DOLBY_VISION[1], readings))
        assertFalse(isActive(AwolCommands.PICTURE_MODES_DOLBY_VISION[0], readings))
        assertTrue(isActive(AwolCommands.ENHANCED_BLACK_LEVELS[2], readings))
        assertTrue(isActive(AwolCommands.INPUT_HOME, readings))
        assertFalse(isActive(AwolCommands.INPUT_HDMI1, readings))
    }

    @Test
    fun `nothing is lit without a reading, and queries are never lit`() {
        assertFalse(isActive(AwolCommands.INPUT_HOME, emptyMap()))
        assertFalse(isActive(AwolCommands.INPUT_QUERY, mapOf("INPT" to "?")))
    }

    @Test
    fun `the picture-mode group comes from the mode's name`() {
        assertEquals(PictureGroup.DOLBY_VISION, pictureGroupOf("Dolby Vision Dark", null))
        assertEquals(PictureGroup.HDR10_PLUS, pictureGroupOf("HDR10+ Game", null))
        assertEquals(PictureGroup.HDR, pictureGroupOf("HDR Theater", null))
        assertEquals(PictureGroup.HDR, pictureGroupOf("IMAX Mode", null))
        assertEquals(PictureGroup.SDR, pictureGroupOf("Theater", null))
        assertEquals(PictureGroup.SDR, pictureGroupOf("FILMMAKER MODE", null))
    }

    @Test
    fun `without a picture mode, Dolby Vision is recognised from the signal`() {
        // HDR format field 4 = Dolby Vision, confirmed on the user's projector 2026-09-23.
        assertEquals(PictureGroup.DOLBY_VISION, pictureGroupOf(null, "3840*2160p@25Hz 3 2 0 4 0"))
        assertEquals(PictureGroup.DOLBY_VISION, pictureGroupOf("Something new", "3840*2160p@25Hz 3 2 0 4 0"))
    }

    @Test
    fun `an unknown group is null rather than a guess`() {
        assertNull(pictureGroupOf(null, null))
        assertNull(pictureGroupOf(null, "3840*2160p@60Hz 1 10 2 1 1"))
        assertNull(pictureGroupOf("Something new", null))
    }

    @Test
    fun `every picture group lists the matching commands`() {
        assertEquals(AwolCommands.PICTURE_MODES_SDR, PictureGroup.SDR.modes)
        assertEquals(AwolCommands.PICTURE_MODES_DOLBY_VISION, PictureGroup.DOLBY_VISION.modes)
        assertEquals("HDR10+", PictureGroup.HDR10_PLUS.label)
    }

    @Test
    fun `a luminance press moves one step`() {
        assertEquals(8, steppedLuminance("7", +1))
        assertEquals(6, steppedLuminance("7", -1))
    }

    @Test
    fun `a luminance press at the end of the range sends nothing`() {
        assertNull(steppedLuminance("10", +1))
        assertNull(steppedLuminance("0", -1))
    }

    @Test
    fun `a luminance press with no reading sends nothing`() {
        assertNull(steppedLuminance(null, +1))
        assertNull(steppedLuminance("ERR3", +1))
    }

    @Test
    fun `readings older than ten seconds are dropped`() {
        val readings = mapOf(
            "INPT" to Reading("31", receivedAtMs = 0L),
            "PICT" to Reading("Vivid", receivedAtMs = 1L),
        )
        assertEquals(readings, pruneStale(readings, nowMs = 10_000L))
        assertEquals(setOf("PICT"), pruneStale(readings, nowMs = 10_001L).keys)
    }

    @Test
    fun `a reply answers an outstanding query once`() {
        val tracker = QueryTracker()
        tracker.sent("PICT")
        assertTrue(tracker.answered("PICT"))
        assertFalse(tracker.answered("PICT"))
    }

    @Test
    fun `replies nobody asked for are not query answers`() {
        val tracker = QueryTracker()
        assertFalse(tracker.answered("PICT"))
        tracker.sent("PICT")
        tracker.sent("PICT")
        tracker.clear()
        assertFalse(tracker.answered("PICT"))
    }
}
```

- [ ] **Step 2: Run the tests and watch them fail**

Run: `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew -q testDebugUnitTest --tests '*ProjectorReadingsTest*'`
Expected: FAIL. Compilation errors: `Unresolved reference: commandName` (and the other new names).

- [ ] **Step 3: Implement**

Create `ProjectorReadings.kt`:

```kotlin
package com.mkonieczki.valerionremote.net

// Decisions the redesigned tabs make from the projector's replies. Kept free of Android and
// Compose so they can be unit-tested; see
// docs/superpowers/specs/2026-09-23-rubber-remote-redesign-design.md.

/** "%3PICT Dolby Vision Dark" -> "PICT", the name the projector's replies are keyed by. */
val AwolCommand.commandName: String
    get() = code.drop(2).substringBefore(' ')

/** "%3PICT Dolby Vision Dark" -> "Dolby Vision Dark"; "" for a command without one. */
val AwolCommand.parameter: String
    get() = code.substringAfter(' ', missingDelimiterValue = "")

/** The query that reads back what this command sets: "%1INPT 31" -> "%1INPT ?". */
val AwolCommand.query: AwolCommand
    get() = AwolCommand("${code.take(2)}$commandName ?", "$label status")

/** True when the projector's current setting (per [readings]) is what [command] sets. */
fun isActive(command: AwolCommand, readings: Map<String, String>): Boolean {
    val parameter = command.parameter
    if (parameter.isEmpty() || parameter == "?") return false
    return readings[command.commandName] == parameter
}

enum class PictureGroup(val label: String, val modes: List<AwolCommand>) {
    SDR("SDR", AwolCommands.PICTURE_MODES_SDR),
    HDR("HDR", AwolCommands.PICTURE_MODES_HDR),
    HDR10_PLUS("HDR10+", AwolCommands.PICTURE_MODES_HDR10_PLUS),
    DOLBY_VISION("Dolby Vision", AwolCommands.PICTURE_MODES_DOLBY_VISION),
}

// %3SINF is "<video> <audio> <depth> <colour format> <HDR format> <colour space>". The vendor
// sheet gives no code table; only 4 = Dolby Vision has been observed (2026-09-23).
private const val HDR_FORMAT_FIELD = 4
private const val HDR_FORMAT_DOLBY_VISION = "4"

/**
 * Which picture-mode group is playing, from the %3PICT reading's name, falling back to the
 * %3SINF HDR field when the name doesn't say; null when neither does.
 */
fun pictureGroupOf(pictureMode: String?, signalInfo: String?): PictureGroup? {
    if (pictureMode != null) {
        when {
            pictureMode.startsWith("Dolby Vision ") -> return PictureGroup.DOLBY_VISION
            // Before "HDR ": "HDR10+ Game" must not read as HDR.
            pictureMode.startsWith("HDR10+ ") -> return PictureGroup.HDR10_PLUS
            pictureMode.startsWith("HDR ") || pictureMode == "IMAX Mode" -> return PictureGroup.HDR
            AwolCommands.PICTURE_MODES_SDR.any { it.parameter == pictureMode } -> return PictureGroup.SDR
        }
    }
    val hdrFormat = signalInfo?.trim()?.split(" ")?.getOrNull(HDR_FORMAT_FIELD)
    return if (hdrFormat == HDR_FORMAT_DOLBY_VISION) PictureGroup.DOLBY_VISION else null
}

const val LASER_LUMINANCE_MAX = 10

/**
 * The level one press of − ([delta] -1) or + (+1) should set, or null when there is nothing to
 * send: no trustworthy reading, or already at the end of the range.
 */
fun steppedLuminance(current: String?, delta: Int): Int? {
    val level = current?.toIntOrNull() ?: return null
    val next = (level + delta).coerceIn(0, LASER_LUMINANCE_MAX)
    return next.takeIf { it != level }
}

/** A value the projector reported, and when it arrived (elapsed-realtime milliseconds). */
data class Reading(val value: String, val receivedAtMs: Long)

/** Older than this, a reading is treated as unknown, so no key shows a setting that may have changed. */
const val READING_MAX_AGE_MS = 10_000L

fun pruneStale(
    readings: Map<String, Reading>,
    nowMs: Long,
    maxAgeMs: Long = READING_MAX_AGE_MS,
): Map<String, Reading> = readings.filterValues { nowMs - it.receivedAtMs <= maxAgeMs }

/**
 * Counts the app's own queries still awaiting a reply, per command name, so an error reply can
 * be told apart: one answering a background query is silent, anything else is shown.
 */
class QueryTracker {
    private val outstanding = mutableMapOf<String, Int>()

    @Synchronized
    fun sent(commandName: String) {
        outstanding[commandName] = (outstanding[commandName] ?: 0) + 1
    }

    /** True, and consumed, if a query for [commandName] was outstanding. */
    @Synchronized
    fun answered(commandName: String): Boolean {
        val count = outstanding[commandName] ?: return false
        if (count <= 1) outstanding.remove(commandName) else outstanding[commandName] = count - 1
        return true
    }

    @Synchronized
    fun clear() = outstanding.clear()
}
```

- [ ] **Step 4: Run the tests and watch them pass**

Run: `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew -q testDebugUnitTest --tests '*ProjectorReadingsTest*'`
Expected: PASS (14 tests).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/net/ProjectorReadings.kt app/src/test/java/com/mkonieczki/valerionremote/net/ProjectorReadingsTest.kt
git commit -m "Decide lit keys, picture group and luminance steps from readings

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 3: Live readings in the view model (quiet polling, timestamped readings, sendSetting)

**Files:**
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/ConnectionViewModel.kt`
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/LensStatusScreen.kt` (two call sites only: `refreshStatus()`)

**Interfaces:**
- Consumes: from Task 2, `Reading`, `pruneStale`, `QueryTracker`, `commandName`, `query`
- Produces on `ConnectionViewModel`:
  - `val statusValues: StateFlow<Map<String, String>>`: same name and type as today, now only fresh readings, never `"OK"`
  - `fun startPolling(queries: List<AwolCommand>): Job`
  - `fun stopPolling(job: Job)`
  - `fun pollNow()`
  - `fun sendSetting(command: AwolCommand)`: sends, then re-queries that setting quietly
  - `refreshStatus()` is **removed**

- [ ] **Step 1: Replace the readings state and the response handling**

In `ConnectionViewModel.kt`:

Add imports:

```kotlin
import android.os.SystemClock
import com.mkonieczki.valerionremote.net.QueryTracker
import com.mkonieczki.valerionremote.net.Reading
import com.mkonieczki.valerionremote.net.commandName
import com.mkonieczki.valerionremote.net.pruneStale
import com.mkonieczki.valerionremote.net.query
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
```

Replace:

```kotlin
    private val _statusValues = MutableStateFlow<Map<String, String>>(emptyMap())
    val statusValues: StateFlow<Map<String, String>> = _statusValues.asStateFlow()
```

with:

```kotlin
    // The projector's latest replies, keyed by command name ("PICT", "INPT", ...), each with
    // the time it arrived so the poll can drop anything too old to trust (see pruneStale).
    private val _readings = MutableStateFlow<Map<String, Reading>>(emptyMap())
    val statusValues: StateFlow<Map<String, String>> = _readings
        .map { readings -> readings.mapValues { it.value.value } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private val queryTracker = QueryTracker()
    private var pollJob: Job? = null
    private var pollQueries: List<AwolCommand> = emptyList()
```

Replace the `connection.responses.collect { ... }` body inside `init` with:

```kotlin
            connection.responses.collect { response ->
                when (response) {
                    is AwolResponse.Error ->
                        // An error answering one of our own background queries (e.g. ERR3 for a
                        // setting that isn't available right now) just means "unknown".
                        if (queryTracker.answered(response.command)) {
                            _readings.update { it - response.command }
                        } else {
                            _errorEvents.tryEmit("${response.command}: ${response.message}")
                        }
                    is AwolResponse.Success -> {
                        queryTracker.answered(response.command)
                        // "OK" acknowledges a set command; it isn't a reading of anything.
                        if (response.value != "OK") {
                            val reading = Reading(response.value, SystemClock.elapsedRealtime())
                            _readings.update { it + (response.command to reading) }
                        }
                    }
                    is AwolResponse.Unrecognized -> Unit
                }
            }
```

In `disconnect()`, replace `_statusValues.value = emptyMap()` with:

```kotlin
            pollJob?.cancel()
            pollJob = null
            queryTracker.clear()
            _readings.value = emptyMap()
```

- [ ] **Step 2: Add polling and sendSetting; remove refreshStatus**

Delete the whole `fun refreshStatus() { ... }` block at the end of the class and add, in its place:

```kotlin
    // While a tab is on screen it polls the readings it shows (see PollWhileVisible). The job is
    // returned so a screen stops only its own poll: the next tab's poll may already have started.
    fun startPolling(queries: List<AwolCommand>): Job {
        pollJob?.cancel()
        pollQueries = queries
        val job = viewModelScope.launch {
            while (isActive) {
                pollOnce(queries)
                delay(POLL_INTERVAL_MS)
            }
        }
        pollJob = job
        return job
    }

    fun stopPolling(job: Job) {
        job.cancel()
        if (pollJob === job) pollJob = null
    }

    /** One poll round right now, e.g. for pull-to-refresh. */
    fun pollNow() {
        val queries = pollQueries
        viewModelScope.launch { pollOnce(queries) }
    }

    private suspend fun pollOnce(queries: List<AwolCommand>) {
        if (uiState.value !is ConnectionUiState.Connected) return
        // Stop at the first failure: an unreachable projector would otherwise cost a connect
        // timeout per query, every round.
        for (query in queries) {
            if (!quietQuery(query)) break
        }
        _readings.update { pruneStale(it, SystemClock.elapsedRealtime()) }
    }

    // Background reads never show an error and never start an address search: in standby the
    // projector is simply off the network, and the keys going dark says so.
    private suspend fun quietQuery(query: AwolCommand): Boolean {
        val name = query.commandName
        queryTracker.sent(name)
        val sent = trySend(query)
        if (!sent) queryTracker.answered(name)
        return sent
    }

    /** Sends a setting, then reads it straight back so its key lights without waiting for the poll. */
    fun sendSetting(command: AwolCommand) {
        viewModelScope.launch {
            try {
                if (!sendOrRecover(command)) {
                    _errorEvents.tryEmit("Can't reach projector — check Wi-Fi")
                    return@launch
                }
            } catch (e: ProjectorPasswordRequiredException) {
                _errorEvents.tryEmit("The projector requires a password, which this app doesn't support")
                return@launch
            }
            quietQuery(command.query)
        }
    }
```

Add a private constant at the top of the file, below the imports:

```kotlin
private const val POLL_INTERVAL_MS = 3_000L
```

Update the two stale comments that mention `refreshStatus()` in `ConnectionViewModel.kt`:
- Above `recoveryMutex`, change "refreshStatus() fires six commands together, and six simultaneous searches" to "several commands can fail together, and several simultaneous searches".
- In `sendOrRecover`, change "refreshStatus() fires six commands at once;" to "Several commands can fail at once;" and "behind the other five failing sends" to "behind the other failing sends".

- [ ] **Step 3: Keep the Status screen compiling until Task 8 rewrites it**

In `LensStatusScreen.kt`, replace `LaunchedEffect(Unit) { viewModel.refreshStatus() }` with:

```kotlin
    PollWhileVisibleCompat(viewModel)
```

and inside `onRefresh`, replace `viewModel.refreshStatus()` with `viewModel.pollNow()`. At the bottom of `LensStatusScreen.kt` add this temporary helper (Task 8 deletes it):

```kotlin
// Temporary until Task 8: poll the Status tab's readings while it is shown.
@Composable
private fun PollWhileVisibleCompat(viewModel: ConnectionViewModel) {
    DisposableEffect(Unit) {
        val job = viewModel.startPolling(
            listOf(
                AwolCommands.POWER_QUERY,
                AwolCommands.INPUT_QUERY,
                AwolCommands.SIGNAL_INFO_QUERY,
                AwolCommands.FAN_SPEED_QUERY,
                AwolCommands.TEMPERATURE_QUERY,
                AwolCommands.LED_STATUS_QUERY,
            )
        )
        onDispose { viewModel.stopPolling(job) }
    }
}
```

- [ ] **Step 4: Build and run all unit tests**

Run: `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew -q assembleDebug testDebugUnitTest 2>&1 | grep -E '^w:|^e:|FAILED' ; echo "exit=$?"`
Expected: no `e:` lines, no `FAILED`, and no new `w:` warnings (the build was warning-free before).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/ui/ConnectionViewModel.kt app/src/main/java/com/mkonieczki/valerionremote/ui/LensStatusScreen.kt
git commit -m "Poll the projector quietly and keep only fresh readings

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 4: Rubber-remote components

**Files:**
- Modify: `app/build.gradle.kts` (one dependency line)
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/theme/Color.kt` (append colours)
- Create: `app/src/main/java/com/mkonieczki/valerionremote/ui/components/KeyIcons.kt`
- Create: `app/src/main/java/com/mkonieczki/valerionremote/ui/components/Keys.kt`
- Create: `app/src/main/java/com/mkonieczki/valerionremote/ui/components/Rocker.kt`
- Create: `app/src/main/java/com/mkonieczki/valerionremote/ui/components/DPad.kt`
- Create: `app/src/main/java/com/mkonieczki/valerionremote/ui/components/Panels.kt`
- Create: `app/src/main/java/com/mkonieczki/valerionremote/ui/components/LevelStepper.kt`
- Create: `app/src/main/java/com/mkonieczki/valerionremote/ui/PollWhileVisible.kt`

**Interfaces:**
- Consumes: `ConnectionViewModel.startPolling/stopPolling` (Task 3)
- Produces (package `com.mkonieczki.valerionremote.ui.components` unless noted):
  - `object KeyIcons { Power, Standby, Up, Down, Left, Right, Return, Home, Menu, Settings, Plus, Minus, Mute, Unmute, LensShift, Zoom, Focus }` (all `ImageVector`)
  - `enum class KeyTone { Rubber, Ok, Power }`
  - `@Composable fun RubberKey(onClick: () -> Unit, modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(10.dp), tone: KeyTone = KeyTone.Rubber, active: Boolean = false, enabled: Boolean = true, content: @Composable BoxScope.() -> Unit)`
  - `@Composable fun TextKey(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, active: Boolean = false, height: Dp = 36.dp)`
  - `@Composable fun RoundIconKey(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 48.dp, tone: KeyTone = KeyTone.Rubber)`
  - `@Composable fun Rocker(label: String, topIcon: ImageVector, topDescription: String, onTop: () -> Unit, bottomIcon: ImageVector, bottomDescription: String, onBottom: () -> Unit, modifier: Modifier = Modifier, width: Dp = 56.dp, height: Dp = 108.dp)`
  - `@Composable fun DPad(onUp: () -> Unit, onDown: () -> Unit, onLeft: () -> Unit, onRight: () -> Unit, onOk: () -> Unit, modifier: Modifier = Modifier, diameter: Dp = 188.dp)`
  - `@Composable fun PanelLabel(text: String, modifier: Modifier = Modifier, tag: String? = null)`
  - `@Composable fun RecessedPanel(modifier: Modifier = Modifier, label: String? = null, tag: String? = null, highlighted: Boolean = false, content: @Composable ColumnScope.() -> Unit)`
  - `@Composable fun <T> KeyGrid(items: List<T>, columns: Int, modifier: Modifier = Modifier, span: (T) -> Int = { 1 }, spacing: Dp = 8.dp, key: @Composable (item: T, modifier: Modifier) -> Unit)`
  - `data class DisplayItem(val label: String, val value: String, val weight: Float = 1f)`
  - `@Composable fun DisplayCells(items: List<DisplayItem>, modifier: Modifier = Modifier)`: one row of label/value cells (Remote)
  - `@Composable fun DisplayRows(items: List<DisplayItem>, modifier: Modifier = Modifier, rowPadding: Dp = 8.dp)`: label/value rows (Status)
  - `@Composable fun LevelStepper(level: Int?, max: Int, onStep: (delta: Int) -> Unit, decreaseDescription: String, increaseDescription: String, modifier: Modifier = Modifier)`
  - package `com.mkonieczki.valerionremote.ui`: `@Composable fun PollWhileVisible(viewModel: ConnectionViewModel, queries: List<AwolCommand>)`

These APIs were checked against this project's resolved libraries on 2026-09-23: `HapticFeedbackType.VirtualKey` (compose-ui 1.11.4), `PathParser().parsePathString(..).toNodes()` and `ImageVector.Builder.addPath(...)` (compose-ui-graphics 1.11.4), `LifecycleResumeEffect` (lifecycle-runtime-compose 2.10.0).

- [ ] **Step 1: Add the lifecycle-compose dependency**

In `app/build.gradle.kts`, below `implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.10.0")`, add:

```kotlin
    // LifecycleResumeEffect for PollWhileVisible. Already on the classpath transitively at this
    // exact version; declared so the code doesn't depend on another library's internals.
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
```

- [ ] **Step 2: Add the colours**

Append to `ui/theme/Color.kt`:

```kotlin
// Soft-touch rubber keys (docs/superpowers/specs/2026-09-23-rubber-remote-redesign-design.md).
val KeyTop = Color(0xFF2A221C)
val KeyBottom = Color(0xFF1A1510)
val KeyOkTop = Color(0xFF2E251E)
val KeyOkBottom = Color(0xFF1B1611)
val PowerKeyTop = Color(0xFFF59A55)
val PowerKeyBottom = Color(0xFFD9702A)
val DPadEdge = Color(0xFF15110D)
// The near-black inset well that groups keys, and the dark cells of the luminance bar.
val RecessWell = Color(0xFF0A0A0C)
```

- [ ] **Step 3: Create `KeyIcons.kt`**

```kotlin
package com.mkonieczki.valerionremote.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

// Line icons for the keys, from the same 24×24 SVG path data as the approved mockups. Drawn
// white; Icon() tints them with the key's content colour. SVG <circle>s are written as two arcs.
private fun strokeIcon(name: String, vararg paths: String): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        paths.forEach { d ->
            addPath(
                pathData = PathParser().parsePathString(d).toNodes(),
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

object KeyIcons {
    val Power = strokeIcon("Power", "M12 3v8", "M6.3 6.8a8 8 0 1 0 11.4 0")
    val Standby = strokeIcon("Standby", "M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5z")
    val Up = strokeIcon("Up", "M6 15l6-6 6 6")
    val Down = strokeIcon("Down", "M6 9l6 6 6-6")
    val Left = strokeIcon("Left", "M15 6l-6 6 6 6")
    val Right = strokeIcon("Right", "M9 6l6 6-6 6")
    val Return = strokeIcon("Return", "M9 14L4 9l5-5", "M4 9h11a5 5 0 0 1 0 10h-4")
    val Home = strokeIcon("Home", "M4 11l8-7 8 7", "M6 10v10h12V10")
    val Menu = strokeIcon("Menu", "M5 7h14M5 12h14M5 17h14")
    val Settings = strokeIcon(
        "Settings",
        "M4 7h10M18 7h2M4 17h4M12 17h8",
        "M14 7a2 2 0 1 0 4 0a2 2 0 1 0 -4 0",
        "M8 17a2 2 0 1 0 4 0a2 2 0 1 0 -4 0",
    )
    val Plus = strokeIcon("Plus", "M12 6v12M6 12h12")
    val Minus = strokeIcon("Minus", "M6 12h12")
    val Mute = strokeIcon("Mute", "M4 9v6h4l5 4V5L8 9z", "M17 9l4 6M21 9l-4 6")
    val Unmute = strokeIcon("Unmute", "M4 9v6h4l5 4V5L8 9z", "M17 8.5a5 5 0 0 1 0 7")
    val LensShift = strokeIcon("LensShift", "M12 3v18M3 12h18M12 3l-3 3M12 3l3 3M12 21l-3-3M12 21l3-3")
    val Zoom = strokeIcon("Zoom", "M5 11a6 6 0 1 0 12 0a6 6 0 1 0 -12 0", "M20 20l-4.5-4.5M8.5 11h5M11 8.5v5")
    val Focus = strokeIcon("Focus", "M4 8V4h4M16 4h4v4M20 16v4h-4M8 20H4v-4", "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0")
}
```

- [ ] **Step 4: Create `Keys.kt`**

```kotlin
package com.mkonieczki.valerionremote.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.ui.theme.KeyBottom
import com.mkonieczki.valerionremote.ui.theme.KeyOkBottom
import com.mkonieczki.valerionremote.ui.theme.KeyOkTop
import com.mkonieczki.valerionremote.ui.theme.KeyTop
import com.mkonieczki.valerionremote.ui.theme.LampOrange
import com.mkonieczki.valerionremote.ui.theme.OnInk
import com.mkonieczki.valerionremote.ui.theme.OnInkVariant
import com.mkonieczki.valerionremote.ui.theme.OnLampOrange
import com.mkonieczki.valerionremote.ui.theme.PowerKeyBottom
import com.mkonieczki.valerionremote.ui.theme.PowerKeyTop

enum class KeyTone { Rubber, Ok, Power }

/**
 * A raised soft-touch key: sinks ~2dp and loses its shadow while pressed, ticks the haptics, and
 * when [active] (the projector's current setting) shows an orange label and ring.
 */
@Composable
fun RubberKey(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp),
    tone: KeyTone = KeyTone.Rubber,
    active: Boolean = false,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    val (top, bottom) = when (tone) {
        KeyTone.Rubber -> KeyTop to KeyBottom
        KeyTone.Ok -> KeyOkTop to KeyOkBottom
        KeyTone.Power -> PowerKeyTop to PowerKeyBottom
    }
    val contentColor = when {
        !enabled -> OnInkVariant.copy(alpha = 0.4f)
        tone == KeyTone.Power -> OnLampOrange
        active -> LampOrange
        else -> OnInk
    }
    val edge = if (active) {
        BorderStroke(1.5.dp, LampOrange)
    } else {
        // The soft highlight along the key's top edge.
        val highlight = if (tone == KeyTone.Power) 0.35f else 0.07f
        BorderStroke(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = highlight), Color.Transparent)))
    }
    val glow = if (active || tone == KeyTone.Power) LampOrange else Color.Black

    Box(
        // Keys can be drawn shorter than 48dp (e.g. 34dp mode keys), but the touch target never
        // is: this pads the tappable area out to 48dp around the drawn key.
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .then(modifier)
            .offset(y = if (pressed) 2.dp else 0.dp)
            .shadow(elevation = if (pressed) 1.dp else 6.dp, shape = shape, ambientColor = glow, spotColor = glow)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(top, bottom)))
            .border(edge, shape)
            .drawWithContent {
                drawContent()
                if (pressed) drawRect(Color.Black.copy(alpha = 0.18f))
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    onClick()
                },
            )
            .semantics { selected = active },
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) { content() }
    }
}

@Composable
fun TextKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    height: Dp = 36.dp,
) {
    RubberKey(onClick = onClick, modifier = modifier.height(height), active = active) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun RoundIconKey(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    tone: KeyTone = KeyTone.Rubber,
) {
    RubberKey(onClick = onClick, modifier = modifier.size(size), shape = CircleShape, tone = tone) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(size * 0.42f))
    }
}
```

- [ ] **Step 5: Create `Rocker.kt`**

```kotlin
package com.mkonieczki.valerionremote.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.ui.theme.KeyBottom
import com.mkonieczki.valerionremote.ui.theme.KeyTop
import com.mkonieczki.valerionremote.ui.theme.OnInk
import com.mkonieczki.valerionremote.ui.theme.OnInkVariant

/** A two-way rocker, like a remote's VOL key: top and bottom halves are separate buttons. */
@Composable
fun Rocker(
    label: String,
    topIcon: ImageVector,
    topDescription: String,
    onTop: () -> Unit,
    bottomIcon: ImageVector,
    bottomDescription: String,
    onBottom: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 56.dp,
    height: Dp = 108.dp,
) {
    val shape = RoundedCornerShape(percent = 50)
    Column(
        modifier = modifier
            .size(width, height)
            .shadow(6.dp, shape)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(KeyTop, KeyBottom)))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.07f), Color.Transparent)), shape),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RockerHalf(topIcon, topDescription, onTop, Modifier.weight(1f))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
            color = OnInkVariant,
        )
        RockerHalf(bottomIcon, bottomDescription, onBottom, Modifier.weight(1f))
    }
}

@Composable
private fun RockerHalf(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(if (pressed) Color.Black.copy(alpha = 0.35f) else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = OnInk, modifier = Modifier.size(22.dp))
    }
}
```

- [ ] **Step 6: Create `DPad.kt`**

```kotlin
package com.mkonieczki.valerionremote.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.ui.theme.DPadEdge
import com.mkonieczki.valerionremote.ui.theme.KeyTop
import com.mkonieczki.valerionremote.ui.theme.LampOrange

/** The round navigation pad: four orange arrow zones around a raised OK key. */
@Composable
fun DPad(
    onUp: () -> Unit,
    onDown: () -> Unit,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onOk: () -> Unit,
    modifier: Modifier = Modifier,
    diameter: Dp = 188.dp,
) {
    val arrow = diameter * 0.27f
    val inset = diameter * 0.02f
    Box(
        modifier = modifier
            .size(diameter)
            .shadow(8.dp, CircleShape)
            .clip(CircleShape)
            .drawBehind {
                // Lit from slightly above centre, like the mockup's rubber disc.
                drawCircle(
                    Brush.radialGradient(
                        listOf(KeyTop, DPadEdge),
                        center = Offset(size.width / 2, size.height * 0.35f),
                        radius = size.minDimension * 0.7f,
                    )
                )
            },
    ) {
        DPadArrow(KeyIcons.Up, "Up", onUp, Modifier.align(Alignment.TopCenter).padding(top = inset).size(arrow))
        DPadArrow(KeyIcons.Down, "Down", onDown, Modifier.align(Alignment.BottomCenter).padding(bottom = inset).size(arrow))
        DPadArrow(KeyIcons.Left, "Left", onLeft, Modifier.align(Alignment.CenterStart).padding(start = inset).size(arrow))
        DPadArrow(KeyIcons.Right, "Right", onRight, Modifier.align(Alignment.CenterEnd).padding(end = inset).size(arrow))
        RubberKey(
            onClick = onOk,
            modifier = Modifier.align(Alignment.Center).size(diameter * 0.43f),
            shape = CircleShape,
            tone = KeyTone.Ok,
        ) {
            Text("OK", fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, fontSize = (diameter.value * 0.075f).sp)
        }
    }
}

@Composable
private fun DPadArrow(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (pressed) LampOrange.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = LampOrange, modifier = Modifier.size(24.dp))
    }
}
```

- [ ] **Step 7: Create `Panels.kt`**

```kotlin
package com.mkonieczki.valerionremote.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.ui.theme.Apricot
import com.mkonieczki.valerionremote.ui.theme.InkContainer
import com.mkonieczki.valerionremote.ui.theme.LampOrange
import com.mkonieczki.valerionremote.ui.theme.OnInkVariant
import com.mkonieczki.valerionremote.ui.theme.RecessWell

@Composable
fun PanelLabel(text: String, modifier: Modifier = Modifier, tag: String? = null) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
            color = OnInkVariant,
        )
        if (tag != null) {
            Text(tag, style = MaterialTheme.typography.labelSmall, color = LampOrange)
        }
    }
}

/** The inset well that groups keys like a cluster on a real remote. [highlighted] outlines it in orange. */
@Composable
fun RecessedPanel(
    modifier: Modifier = Modifier,
    label: String? = null,
    tag: String? = null,
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val edge = if (highlighted) {
        BorderStroke(1.dp, LampOrange.copy(alpha = 0.45f))
    } else {
        // Dark along the top, a faint catch-light along the bottom: reads as sunk into the body.
        BorderStroke(1.dp, Brush.verticalGradient(listOf(Color.Black, Color.White.copy(alpha = 0.04f))))
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(RecessWell)
            .border(edge, shape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (label != null) PanelLabel(label, tag = tag)
        content()
    }
}

/**
 * Keys in a fixed number of equal columns; an item spanning several columns (e.g. "Energy
 * Saving" across a whole row) starts a new row when it doesn't fit. A short last row is padded.
 */
@Composable
fun <T> KeyGrid(
    items: List<T>,
    columns: Int,
    modifier: Modifier = Modifier,
    span: (T) -> Int = { 1 },
    spacing: Dp = 8.dp,
    key: @Composable (item: T, modifier: Modifier) -> Unit,
) {
    val rows = mutableListOf<MutableList<T>>()
    var used = columns
    items.forEach { item ->
        val width = span(item).coerceIn(1, columns)
        if (used + width > columns) {
            rows += mutableListOf<T>()
            used = 0
        }
        rows.last() += item
        used += width
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing)) {
        rows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                row.forEach { item -> key(item, Modifier.weight(span(item).coerceIn(1, columns).toFloat())) }
                val filled = row.sumOf { span(it).coerceIn(1, columns) }
                if (filled < columns) Spacer(modifier = Modifier.weight((columns - filled).toFloat()))
            }
        }
    }
}

data class DisplayItem(val label: String, val value: String, val weight: Float = 1f)

private val displayValueStyle = TextStyle(
    color = Apricot,
    fontSize = 14.sp,
    fontFeatureSettings = "tnum",
    shadow = Shadow(color = LampOrange.copy(alpha = 0.35f), blurRadius = 8f),
)

/** The Remote's "LCD": one row of small label-over-value cells. */
@Composable
fun DisplayCells(items: List<DisplayItem>, modifier: Modifier = Modifier) {
    RecessedPanel(modifier = modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items.forEach { item ->
                Column(modifier = Modifier.weight(item.weight)) {
                    Text(
                        item.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                        color = OnInkVariant,
                    )
                    Text(item.value, style = displayValueStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** The Status readout: label on the left, glowing value on the right, one row each. */
@Composable
fun DisplayRows(items: List<DisplayItem>, modifier: Modifier = Modifier, rowPadding: Dp = 8.dp) {
    RecessedPanel(modifier = modifier) {
        items.forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(color = InkContainer)
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = rowPadding),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(item.label, style = MaterialTheme.typography.bodyMedium, color = OnInkVariant)
                Text(item.value, style = displayValueStyle)
            }
        }
    }
}
```

- [ ] **Step 8: Create `LevelStepper.kt`**

```kotlin
package com.mkonieczki.valerionremote.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.ui.theme.InkContainerHigh
import com.mkonieczki.valerionremote.ui.theme.LampOrange
import com.mkonieczki.valerionremote.ui.theme.PowerKeyBottom
import com.mkonieczki.valerionremote.ui.theme.PowerKeyTop

/**
 * − [level bar] N +. [level] null means unknown: both keys are disabled rather than stepping
 * from a made-up value.
 */
@Composable
fun LevelStepper(
    level: Int?,
    max: Int,
    onStep: (delta: Int) -> Unit,
    decreaseDescription: String,
    increaseDescription: String,
    modifier: Modifier = Modifier,
) {
    val keyShape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        RubberKey(onClick = { onStep(-1) }, modifier = Modifier.size(44.dp), shape = keyShape, enabled = level != null) {
            Icon(KeyIcons.Minus, contentDescription = decreaseDescription, modifier = Modifier.size(20.dp))
        }
        Row(modifier = Modifier.weight(1f).height(16.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(max) { index ->
                val lit = level != null && index < level
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            if (lit) Brush.verticalGradient(listOf(PowerKeyTop, PowerKeyBottom))
                            else SolidColor(InkContainerHigh)
                        )
                )
            }
        }
        Text(
            level?.toString() ?: "—",
            style = MaterialTheme.typography.titleLarge,
            color = LampOrange,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 28.dp),
        )
        RubberKey(onClick = { onStep(+1) }, modifier = Modifier.size(44.dp), shape = keyShape, enabled = level != null) {
            Icon(KeyIcons.Plus, contentDescription = increaseDescription, modifier = Modifier.size(20.dp))
        }
    }
}
```

- [ ] **Step 9: Create `ui/PollWhileVisible.kt`**

```kotlin
package com.mkonieczki.valerionremote.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.mkonieczki.valerionremote.net.AwolCommand

/**
 * Polls [queries] while this composable is on screen and the app is in the foreground. Pass a
 * stable list (a top-level val): a new list instance restarts the poll.
 */
@Composable
fun PollWhileVisible(viewModel: ConnectionViewModel, queries: List<AwolCommand>) {
    LifecycleResumeEffect(queries) {
        val job = viewModel.startPolling(queries)
        onPauseOrDispose { viewModel.stopPolling(job) }
    }
}
```

- [ ] **Step 10: Build**

Run: `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew -q assembleDebug testDebugUnitTest 2>&1 | grep -E '^w:|^e:|FAILED'; echo done`
Expected: no `e:`, `w:` or `FAILED` lines. Unused-component warnings don't exist in Kotlin, so a clean result is expected even before screens use them.

- [ ] **Step 11: Commit**

```bash
git add app/build.gradle.kts app/src/main/java/com/mkonieczki/valerionremote/ui/theme/Color.kt app/src/main/java/com/mkonieczki/valerionremote/ui/components app/src/main/java/com/mkonieczki/valerionremote/ui/PollWhileVisible.kt
git commit -m "Add the soft-touch rubber key components

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 5: Remote tab

**Files:**
- Create: `app/src/main/java/com/mkonieczki/valerionremote/ui/StatusText.kt` (shared value wording)
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/LensStatusScreen.kt` (delete `friendlyValue`, which moves to StatusText.kt)
- Rewrite: `app/src/main/java/com/mkonieczki/valerionremote/ui/RemoteScreen.kt`

**Interfaces:**
- Consumes: Task 2 (`isActive`, `pictureGroupOf`, `PictureGroup`), Task 3 (`statusValues`, `sendSetting`, `sendCommand`, `powerOn`), Task 4 (all components, `PollWhileVisible`)
- Produces in `StatusText.kt` (used by Tasks 5, 6 and 8): `internal fun friendlyValue(code: String, raw: String): String` (today's cases plus `"LASL"` → `"$raw / 10"`; `"PICT"` falls through to raw); `internal fun Map<String, String>.shown(code: String): String`; `internal fun List<AwolCommand>.energySavingLast(): List<AwolCommand>`

- [ ] **Step 1: Move `friendlyValue` into `StatusText.kt`**

Create `ui/StatusText.kt`:

```kotlin
package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.LASER_LUMINANCE_MAX
import com.mkonieczki.valerionremote.net.formatFanSpeeds
import com.mkonieczki.valerionremote.net.formatSignalInfo
import com.mkonieczki.valerionremote.net.formatTemperatures

/** How a reading is worded on screen, by command name ("INPT" "31" -> "HDMI 1"). */
internal fun friendlyValue(code: String, raw: String): String = when (code) {
    "POWR" -> when (raw) {
        "0" -> "Standby"; "1" -> "On"; "2" -> "Off"; else -> raw
    }
    "INPT" -> when (raw) {
        "30" -> "Home"; "31" -> "HDMI 1"; "32" -> "HDMI 2"; "33" -> "HDMI 3"; else -> raw
    }
    "LEDS" -> when (raw) {
        "0" -> "Normal"; "1" -> "Overtemperature"; "2" -> "Open circuit"
        "3" -> "Fan error"; "4" -> "Startup error"; "6" -> "Obstacle detection"
        else -> raw
    }
    "SINF" -> formatSignalInfo(raw) ?: raw
    "FANS" -> formatFanSpeeds(raw) ?: "—"
    "TEMP" -> formatTemperatures(raw) ?: "—"
    "LASL" -> "$raw / $LASER_LUMINANCE_MAX"
    else -> raw
}

/** Picture modes with the full-row "Energy Saving" key moved last, so the grid stays even. */
internal fun List<com.mkonieczki.valerionremote.net.AwolCommand>.energySavingLast() =
    sortedBy { it.label == "Energy Saving" }

/** The worded reading for [code], or "—" when there is no fresh one. */
internal fun Map<String, String>.shown(code: String): String = this[code]?.let { friendlyValue(code, it) } ?: "—"
```

In `LensStatusScreen.kt`, delete the `private fun friendlyValue(...)` function and its now-unused imports (`formatFanSpeeds`, `formatSignalInfo`, `formatTemperatures`).

- [ ] **Step 2: Rewrite `RemoteScreen.kt`**

Replace the whole file with:

```kotlin
package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.PictureGroup
import com.mkonieczki.valerionremote.net.isActive
import com.mkonieczki.valerionremote.net.pictureGroupOf
import com.mkonieczki.valerionremote.ui.components.*
import com.mkonieczki.valerionremote.ui.theme.OnInkVariant

// Folded, only the input keys light up, so only the input is read.
private val FoldedRemoteQueries = listOf(AwolCommands.INPUT_QUERY)
private val UnfoldedRemoteQueries = listOf(
    AwolCommands.INPUT_QUERY,
    AwolCommands.SIGNAL_INFO_QUERY,
    AwolCommands.PICTURE_MODE_QUERY,
    AwolCommands.LASER_LUMINANCE_QUERY,
    AwolCommands.ENHANCED_BLACK_LEVEL_QUERY,
)

// "Home Screen", not "Home": the round Home key below is the remote's HOME button, and two
// identically-labelled keys doing different things on one screen is a trap.
private val InputKeys = listOf(
    "HOME SCREEN" to AwolCommands.INPUT_HOME,
    "HDMI 1" to AwolCommands.INPUT_HDMI1,
    "HDMI 2" to AwolCommands.INPUT_HDMI2,
    "HDMI 3" to AwolCommands.INPUT_HDMI3,
)

@Composable
fun RemoteScreen(viewModel: ConnectionViewModel) {
    val readings by viewModel.statusValues.collectAsState()
    // See AdaptiveLayout.kt for why 600dp and why this must sit outside the scrollable Column.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (maxWidth >= WideLayoutMinWidth) {
            PollWhileVisible(viewModel, UnfoldedRemoteQueries)
            WideRemoteLayout(viewModel, readings)
        } else {
            PollWhileVisible(viewModel, FoldedRemoteQueries)
            CompactRemoteLayout(viewModel, readings)
        }
    }
}

@Composable
private fun CompactRemoteLayout(viewModel: ConnectionViewModel, readings: Map<String, String>) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            PowerKey(viewModel)
            Text(
                "VALERION",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 3.5.sp),
                color = OnInkVariant,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            StandbyKey(viewModel)
        }
        InputRow(viewModel, readings, height = 36.dp)
        NavigationPad(viewModel, diameter = 188.dp)
        NavKeys(viewModel, size = 48.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            VolumeRocker(viewModel, height = 108.dp)
            SoundRocker(viewModel, height = 108.dp)
        }
    }
}

// Unfolded (see docs/superpowers/mockups/2026-09-23-unfolded-remote.html): a display window,
// power + inputs, the pad between the two rockers, the round keys, then the picture-mode and
// black-level panels that use the rest of the inner screen.
@Composable
private fun WideRemoteLayout(viewModel: ConnectionViewModel, readings: Map<String, String>) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        DisplayCells(
            listOf(
                DisplayItem("Input", readings.shown("INPT"), weight = 0.8f),
                DisplayItem("Signal", readings.shown("SINF"), weight = 1.5f),
                DisplayItem("Picture", readings.shown("PICT"), weight = 1.2f),
                DisplayItem("Laser", readings.shown("LASL"), weight = 0.7f),
            )
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PowerKey(viewModel)
            StandbyKey(viewModel)
            InputRow(viewModel, readings, height = 40.dp, modifier = Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(30.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VolumeRocker(viewModel, height = 124.dp)
            NavigationPad(viewModel, diameter = 220.dp)
            SoundRocker(viewModel, height = 124.dp)
        }
        NavKeys(viewModel, size = 52.dp, modifier = Modifier.align(Alignment.CenterHorizontally))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PictureModePanel(viewModel, readings, modifier = Modifier.weight(1.75f))
            RecessedPanel(modifier = Modifier.weight(1f), label = "Black level") {
                KeyGrid(AwolCommands.ENHANCED_BLACK_LEVELS, columns = 2) { command, keyModifier ->
                    TextKey(command.label, { viewModel.sendSetting(command) }, keyModifier, active = isActive(command, readings))
                }
            }
        }
    }
}

// Shows only the group for what's playing. When the group can't be told (nothing fresh, or a
// mode name we don't recognise), keep showing the last one rather than jumping to SDR.
@Composable
private fun PictureModePanel(viewModel: ConnectionViewModel, readings: Map<String, String>, modifier: Modifier) {
    val detected = pictureGroupOf(readings["PICT"], readings["SINF"])
    var lastGroup by rememberSaveable { mutableStateOf(PictureGroup.SDR) }
    LaunchedEffect(detected) { if (detected != null) lastGroup = detected }
    val group = detected ?: lastGroup
    RecessedPanel(modifier = modifier, label = "Picture mode", tag = "${group.label} modes") {
        KeyGrid(group.modes.energySavingLast(), columns = 4, span = { if (it.label == "Energy Saving") 2 else 1 }) { command, keyModifier ->
            TextKey(command.label, { viewModel.sendSetting(command) }, keyModifier, active = isActive(command, readings))
        }
    }
}

@Composable
private fun PowerKey(viewModel: ConnectionViewModel) {
    RoundIconKey(KeyIcons.Power, "Power on", { viewModel.powerOn() }, size = 56.dp, tone = KeyTone.Power)
}

@Composable
private fun StandbyKey(viewModel: ConnectionViewModel) {
    RoundIconKey(KeyIcons.Standby, "Standby", { viewModel.sendCommand(AwolCommands.POWER_STANDBY) }, size = 56.dp)
}

@Composable
private fun InputRow(
    viewModel: ConnectionViewModel,
    readings: Map<String, String>,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        InputKeys.forEach { (label, command) ->
            val weight = if (command == AwolCommands.INPUT_HOME) 1.5f else 1f
            RubberKey(
                onClick = { viewModel.sendSetting(command) },
                modifier = Modifier.weight(weight).height(height),
                active = isActive(command, readings),
            ) {
                Text(label, style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, letterSpacing = 0.5.sp), maxLines = 1)
            }
        }
    }
}

@Composable
private fun NavigationPad(viewModel: ConnectionViewModel, diameter: Dp) {
    DPad(
        onUp = { viewModel.sendCommand(AwolCommands.NAV_UP) },
        onDown = { viewModel.sendCommand(AwolCommands.NAV_DOWN) },
        onLeft = { viewModel.sendCommand(AwolCommands.NAV_LEFT) },
        onRight = { viewModel.sendCommand(AwolCommands.NAV_RIGHT) },
        onOk = { viewModel.sendCommand(AwolCommands.NAV_OK) },
        diameter = diameter,
    )
}

@Composable
private fun NavKeys(viewModel: ConnectionViewModel, size: Dp, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        RoundIconKey(KeyIcons.Return, "Return", { viewModel.sendCommand(AwolCommands.NAV_RETURN) }, size = size)
        RoundIconKey(KeyIcons.Home, "Home", { viewModel.sendCommand(AwolCommands.NAV_HOME) }, size = size)
        RoundIconKey(KeyIcons.Menu, "Menu", { viewModel.sendCommand(AwolCommands.NAV_MENU) }, size = size)
        RoundIconKey(KeyIcons.Settings, "Settings", { viewModel.sendCommand(AwolCommands.NAV_SETTINGS) }, size = size)
    }
}

@Composable
private fun VolumeRocker(viewModel: ConnectionViewModel, height: Dp) {
    Rocker(
        label = "VOL",
        topIcon = KeyIcons.Plus, topDescription = "Volume up",
        onTop = { viewModel.sendCommand(AwolCommands.VOLUME_UP) },
        bottomIcon = KeyIcons.Minus, bottomDescription = "Volume down",
        onBottom = { viewModel.sendCommand(AwolCommands.VOLUME_DOWN) },
        height = height,
    )
}

// Mute and Unmute stay separate (top and bottom of the rocker) rather than one toggle: nothing
// reads the projector's mute state, so a toggle would have to guess.
@Composable
private fun SoundRocker(viewModel: ConnectionViewModel, height: Dp) {
    Rocker(
        label = "SOUND",
        topIcon = KeyIcons.Mute, topDescription = "Mute",
        onTop = { viewModel.sendCommand(AwolCommands.MUTE_ON) },
        bottomIcon = KeyIcons.Unmute, bottomDescription = "Unmute",
        onBottom = { viewModel.sendCommand(AwolCommands.MUTE_OFF) },
        height = height,
    )
}
```

- [ ] **Step 3: Build**

Run: `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew -q assembleDebug testDebugUnitTest 2>&1 | grep -E '^w:|^e:|FAILED'; echo done`
Expected: no `e:`, `w:` or `FAILED` lines.

- [ ] **Step 4: Check it on the Fold emulator, both screens**

```bash
SDK=/opt/homebrew/share/android-commandlinetools
$SDK/emulator/emulator -avd Fold -no-window -no-audio -no-boot-anim &   # skip if emulator-5554 is already running
ADB="$SDK/platform-tools/adb -s emulator-5554"
$ADB wait-for-device; JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ANDROID_SERIAL=emulator-5554 ./gradlew -q installDebug
$ADB shell am start -n com.mkonieczki.valerionremote/.MainActivity
```

In the app, use "Know the IP address?" and enter any address, e.g. `192.0.2.1` (the emulator can't reach a projector, so every key stays dark; this step checks layout only). Then:

```bash
$ADB emu fold;   sleep 3; $ADB shell dumpsys SurfaceFlinger --display-id    # note the display ids
$ADB exec-out screencap -p -d <outer-id> > /tmp/remote-folded.png
$ADB emu unfold; sleep 3
$ADB exec-out screencap -p -d <inner-id> > /tmp/remote-unfolded.png
```

(Use the scratchpad directory rather than `/tmp` if one is available.) Compare with `docs/superpowers/mockups/2026-09-23-folded-all-tabs.html` (Remote) and `2026-09-23-unfolded-remote.html`:
- Folded: Power orange left, VALERION centred, Standby right; four input keys, HOME SCREEN widest; round D-pad; four round keys; VOL and SOUND rockers side by side. Nothing clipped.
- Unfolded: display window with four cells showing "—"; power, standby and inputs on one row; VOL, D-pad, SOUND in a row; round keys; the Picture mode panel (SDR, 4 columns, Energy Saving across 2) and the Black level panel (2×2) side by side.
- Press any key: it visibly sinks. No snackbar appears from the background polling, even though nothing answers.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/ui/StatusText.kt app/src/main/java/com/mkonieczki/valerionremote/ui/RemoteScreen.kt app/src/main/java/com/mkonieczki/valerionremote/ui/LensStatusScreen.kt
git commit -m "Restyle the Remote tab as a rubber remote with a live display

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 6: Picture tab

**Files:**
- Rewrite: `app/src/main/java/com/mkonieczki/valerionremote/ui/PictureScreen.kt`

**Interfaces:**
- Consumes: Task 2 (`PictureGroup`, `pictureGroupOf`, `isActive`), Task 3 (`statusValues`, `sendSetting`), Task 4 (`RecessedPanel`, `KeyGrid`, `TextKey`, `PollWhileVisible`), Task 5 (`energySavingLast`)

- [ ] **Step 1: Rewrite `PictureScreen.kt`**

```kotlin
package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.PictureGroup
import com.mkonieczki.valerionremote.net.isActive
import com.mkonieczki.valerionremote.net.pictureGroupOf
import com.mkonieczki.valerionremote.ui.components.KeyGrid
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.components.TextKey

private val PictureQueries = listOf(AwolCommands.PICTURE_MODE_QUERY, AwolCommands.SIGNAL_INFO_QUERY)

@Composable
fun PictureScreen(viewModel: ConnectionViewModel) {
    PollWhileVisible(viewModel, PictureQueries)
    val readings by viewModel.statusValues.collectAsState()
    val nowPlaying = pictureGroupOf(readings["PICT"], readings["SINF"])

    // See AdaptiveLayout.kt for the shared 600dp breakpoint and why BoxWithConstraints must
    // sit outside the scrollable Column.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth >= WideLayoutMinWidth
        val panel: @Composable (PictureGroup) -> Unit = { group ->
            ModeGroupPanel(viewModel, group, readings, playing = group == nowPlaying, wide = wide)
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(if (wide) 20.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (wide) {
                // Two columns so every group is visible at once on the inner screen.
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        panel(PictureGroup.SDR)
                        panel(PictureGroup.HDR10_PLUS)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        panel(PictureGroup.HDR)
                        panel(PictureGroup.DOLBY_VISION)
                    }
                }
            } else {
                PictureGroup.entries.forEach { panel(it) }
            }
        }
    }
}

// The group matching what's playing is outlined and tagged; its active mode is lit. Every group
// stays pressable, since the reading can lag the content by a few seconds.
@Composable
private fun ModeGroupPanel(
    viewModel: ConnectionViewModel,
    group: PictureGroup,
    readings: Map<String, String>,
    playing: Boolean,
    wide: Boolean,
) {
    val fourModes = group.modes.size == 4
    val columns = when {
        wide && fourModes -> 2
        fourModes -> 4
        else -> 3
    }
    RecessedPanel(
        label = group.label,
        tag = if (playing) "● Now playing" else null,
        highlighted = playing,
    ) {
        KeyGrid(
            group.modes.energySavingLast(),
            columns = columns,
            span = { if (it.label == "Energy Saving") columns else 1 },
            spacing = if (wide) 10.dp else 7.dp,
        ) { command, keyModifier ->
            TextKey(
                command.label,
                { viewModel.sendSetting(command) },
                keyModifier,
                active = isActive(command, readings),
                height = if (wide) 56.dp else 34.dp,
            )
        }
    }
}
```

- [ ] **Step 2: Build**

Run: `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew -q assembleDebug testDebugUnitTest 2>&1 | grep -E '^w:|^e:|FAILED'; echo done`
Expected: no `e:`, `w:` or `FAILED` lines.

- [ ] **Step 3: Check it on the Fold emulator, both screens**

Install and open the Picture tab as in Task 5 Step 4. Folded: four stacked panels (SDR and HDR 3 columns with Energy Saving across the row; HDR10+ and Dolby Vision 4 columns). No label is truncated with "…" except where the screen is genuinely too narrow; if "Filmmaker" or "PC/Game" truncates on the cover screen, drop `TextKey`'s font to 12.sp for compact only. Unfolded: two columns matching `2026-09-23-unfolded-other-tabs.html`, with keys noticeably taller. No panel is outlined, because nothing is playing.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/ui/PictureScreen.kt
git commit -m "Restyle the Picture tab and mark the group that's playing

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 7: Advanced tab

**Files:**
- Rewrite: `app/src/main/java/com/mkonieczki/valerionremote/ui/AdvancedScreen.kt`

**Interfaces:**
- Consumes: Task 2 (`isActive`, `steppedLuminance`, `LASER_LUMINANCE_MAX`), Task 3 (`statusValues`, `sendSetting`), Task 4 (`RecessedPanel`, `KeyGrid`, `TextKey`, `LevelStepper`, `PollWhileVisible`)

- [ ] **Step 1: Rewrite `AdvancedScreen.kt`**

```kotlin
package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.LASER_LUMINANCE_MAX
import com.mkonieczki.valerionremote.net.isActive
import com.mkonieczki.valerionremote.net.steppedLuminance
import com.mkonieczki.valerionremote.ui.components.KeyGrid
import com.mkonieczki.valerionremote.ui.components.LevelStepper
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.components.TextKey

private val AdvancedQueries = listOf(
    AwolCommands.LASER_LUMINANCE_QUERY,
    AwolCommands.ENHANCED_BLACK_LEVEL_QUERY,
    AwolCommands.MOTION_ENHANCEMENT_QUERY,
    AwolCommands.GAMMA_QUERY,
    AwolCommands.DYNAMIC_TONE_MAPPING_QUERY,
    AwolCommands.COLOR_TEMPERATURE_QUERY,
)

@Composable
fun AdvancedScreen(viewModel: ConnectionViewModel) {
    PollWhileVisible(viewModel, AdvancedQueries)
    val readings by viewModel.statusValues.collectAsState()

    // See AdaptiveLayout.kt for the shared 600dp breakpoint and why BoxWithConstraints must
    // sit outside the scrollable Column.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth >= WideLayoutMinWidth
        val keyHeight = if (wide) 46.dp else 34.dp
        val setting: @Composable (String, List<AwolCommand>, Int) -> Unit = { title, options, columns ->
            SettingPanel(viewModel, title, options, columns, readings, keyHeight)
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(if (wide) 20.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            LuminancePanel(viewModel, readings["LASL"])
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        setting("Enhanced black level", AwolCommands.ENHANCED_BLACK_LEVELS, 2)
                        setting("Motion enhancement", AwolCommands.MOTION_ENHANCEMENTS, 2)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        setting("Gamma", AwolCommands.GAMMA_OPTIONS, 2)
                        setting("Dynamic tone mapping", AwolCommands.DYNAMIC_TONE_MAPPING_OPTIONS, 3)
                        setting("Color temperature", AwolCommands.COLOR_TEMPERATURE_OPTIONS, 2)
                    }
                }
            } else {
                setting("Enhanced black level", AwolCommands.ENHANCED_BLACK_LEVELS, 4)
                setting("Motion enhancement", AwolCommands.MOTION_ENHANCEMENTS, 3)
                setting("Gamma", AwolCommands.GAMMA_OPTIONS, 4)
                setting("Dynamic tone mapping", AwolCommands.DYNAMIC_TONE_MAPPING_OPTIONS, 3)
                setting("Color temperature", AwolCommands.COLOR_TEMPERATURE_OPTIONS, 4)
            }
        }
    }
}

// −/+ send one step from the projector's own reading, so the level can't drift from a guess.
// Until a reading arrives both keys are disabled (the old slider started at a made-up 5).
@Composable
private fun LuminancePanel(viewModel: ConnectionViewModel, reading: String?) {
    RecessedPanel(label = "Laser luminance") {
        LevelStepper(
            level = reading?.toIntOrNull(),
            max = LASER_LUMINANCE_MAX,
            onStep = { delta ->
                steppedLuminance(reading, delta)?.let { viewModel.sendSetting(AwolCommands.laserLuminance(it)) }
            },
            decreaseDescription = "Laser luminance down",
            increaseDescription = "Laser luminance up",
        )
    }
}

@Composable
private fun SettingPanel(
    viewModel: ConnectionViewModel,
    title: String,
    options: List<AwolCommand>,
    columns: Int,
    readings: Map<String, String>,
    keyHeight: Dp,
) {
    RecessedPanel(label = title) {
        KeyGrid(options, columns = columns) { command, keyModifier ->
            TextKey(command.label, { viewModel.sendSetting(command) }, keyModifier, active = isActive(command, readings), height = keyHeight)
        }
    }
}
```

- [ ] **Step 2: Build**

Run: `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew -q assembleDebug testDebugUnitTest 2>&1 | grep -E '^w:|^e:|FAILED'; echo done`
Expected: no `e:`, `w:` or `FAILED` lines. (`mutableFloatStateOf` and the `Slider` are gone.)

- [ ] **Step 3: Check it on the Fold emulator, both screens**

As in Task 5 Step 4, open Advanced. Folded: luminance panel with −, ten dark bar cells, "—" and +, both keys greyed out (no reading); five setting panels below. Unfolded: luminance full width, then two columns as in `2026-09-23-unfolded-other-tabs.html`.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/ui/AdvancedScreen.kt
git commit -m "Restyle the Advanced tab; step laser luminance from the real level

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 8: Status tab

**Files:**
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/LensStatusScreen.kt` (everything except `WakeMacDialog`, which stays as is)

**Interfaces:**
- Consumes: Task 3 (`statusValues`, `pollNow`), Task 4 (`RecessedPanel`, `PanelLabel`, `TextKey`, `RubberKey`, `KeyIcons`, `DisplayRows`, `DisplayItem`, `PollWhileVisible`), Task 5 (`shown`)

- [ ] **Step 1: Replace the top of the file down to (not including) `ConnectionCard`**

Replace the imports, `REFRESH_INDICATOR_MS`, `STATUS_LABELS`, `LensStatusScreen`, `CompactLensStatusLayout` and `WideLensStatusLayout` with:

```kotlin
package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.ui.components.*
import com.mkonieczki.valerionremote.ui.theme.OnInkVariant
import kotlinx.coroutines.delay

// Pull-to-refresh runs one poll round; its replies arrive asynchronously with no "done" signal,
// so the indicator shows for a fixed time.
private const val REFRESH_INDICATOR_MS = 800L

private val STATUS_LABELS = linkedMapOf(
    "POWR" to "Power",
    "INPT" to "Input",
    "SINF" to "Signal",
    "PICT" to "Picture mode",
    "LASL" to "Laser",
    "FANS" to "Fan speed",
    "TEMP" to "Temperature",
    "LEDS" to "LED status",
)

private val StatusQueries = listOf(
    AwolCommands.POWER_QUERY,
    AwolCommands.INPUT_QUERY,
    AwolCommands.SIGNAL_INFO_QUERY,
    AwolCommands.PICTURE_MODE_QUERY,
    AwolCommands.LASER_LUMINANCE_QUERY,
    AwolCommands.FAN_SPEED_QUERY,
    AwolCommands.TEMPERATURE_QUERY,
    AwolCommands.LED_STATUS_QUERY,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LensStatusScreen(viewModel: ConnectionViewModel, connectedIpAddress: String) {
    PollWhileVisible(viewModel, StatusQueries)
    val statusValues by viewModel.statusValues.collectAsState()
    var isRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            delay(REFRESH_INDICATOR_MS)
            isRefreshing = false
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            viewModel.pollNow()
            isRefreshing = true
        },
        modifier = Modifier.fillMaxSize()
    ) {
        // See AdaptiveLayout.kt for the shared 600dp breakpoint and why BoxWithConstraints
        // must sit outside the scrollable content.
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            if (maxWidth >= WideLayoutMinWidth) {
                WideLensStatusLayout(viewModel, connectedIpAddress, statusValues)
            } else {
                CompactLensStatusLayout(viewModel, connectedIpAddress, statusValues)
            }
        }
    }
}

@Composable
private fun CompactLensStatusLayout(
    viewModel: ConnectionViewModel,
    connectedIpAddress: String,
    statusValues: Map<String, String>,
) {
    // Scrollable: at large font sizes or in landscape the panels overflow a short screen.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ConnectionCard(viewModel, connectedIpAddress, statusValues)
        LensSection(viewModel, keyHeight = 68.dp)
        PanelLabel("Status")
        StatusDisplay(statusValues, rowPadding = 6.dp)
    }
}

// Connection and lens on the left, the readout on the right; both columns scroll together.
@Composable
private fun WideLensStatusLayout(
    viewModel: ConnectionViewModel,
    connectedIpAddress: String,
    statusValues: Map<String, String>,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ConnectionCard(viewModel, connectedIpAddress, statusValues)
            LensSection(viewModel, keyHeight = 104.dp)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PanelLabel("Status")
            StatusDisplay(statusValues, rowPadding = 14.dp)
        }
    }
}

@Composable
private fun StatusDisplay(statusValues: Map<String, String>, rowPadding: Dp) {
    DisplayRows(
        STATUS_LABELS.map { (code, label) -> DisplayItem(label, statusValues.shown(code)) },
        rowPadding = rowPadding,
    )
}
```

- [ ] **Step 2: Restyle `ConnectionCard`**

Replace the body of `ConnectionCard` (from `Card(modifier = modifier) {` through the closing brace of that `Card`) with the following. Keep the `wakeMacAddress`/`editingMac` lines above it and the `if (editingMac) { WakeMacDialog(...) }` block below it unchanged.

```kotlin
    RecessedPanel(modifier = modifier, label = "Connection") {
        Text("Connected to $connectedIpAddress", style = MaterialTheme.typography.bodyMedium)
        if (statusValues.isEmpty()) {
            Text(
                "No reply from the projector yet — check the IP and that it's on the same Wi-Fi.",
                style = MaterialTheme.typography.bodySmall,
                color = OnInkVariant,
            )
        }
        Text(
            wakeMacAddress?.let { "Wake from standby: MAC $it" }
                ?: "Add the projector's MAC address so Power On can wake it from standby.",
            style = MaterialTheme.typography.bodySmall,
            color = OnInkVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextKey("Disconnect", { viewModel.disconnect() }, Modifier.weight(1f), height = 40.dp)
            TextKey(
                if (wakeMacAddress == null) "Set MAC address" else "Change MAC",
                { editingMac = true },
                Modifier.weight(1f),
                height = 40.dp,
            )
        }
    }
```

- [ ] **Step 3: Replace the lens and status helpers**

Delete `LensHeading`, `LensButtons`, `StatusHeading`, `StatusCard` and the temporary `PollWhileVisibleCompat` from Task 3. Keep `LensExplanation`. Add:

```kotlin
@Composable
private fun LensSection(viewModel: ConnectionViewModel, keyHeight: Dp) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PanelLabel("Lens")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LensKey(KeyIcons.LensShift, "Lens Shift", AwolCommands.LENS_SHIFT_MENU, viewModel, keyHeight, Modifier.weight(1f))
            LensKey(KeyIcons.Zoom, "Zoom", AwolCommands.ZOOM_MENU, viewModel, keyHeight, Modifier.weight(1f))
            LensKey(KeyIcons.Focus, "Focus", AwolCommands.FOCUS_MENU, viewModel, keyHeight, Modifier.weight(1f))
        }
        LensExplanation()
    }
}

@Composable
private fun LensKey(
    icon: ImageVector,
    label: String,
    command: AwolCommand,
    viewModel: ConnectionViewModel,
    height: Dp,
    modifier: Modifier,
) {
    RubberKey(
        onClick = { viewModel.sendCommand(command) },
        modifier = modifier.height(height),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // The label below already names the key for TalkBack.
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}
```

Change `LensExplanation`'s text colour by adding `color = OnInkVariant,` to its `Text`.

- [ ] **Step 4: Build**

Run: `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew -q assembleDebug testDebugUnitTest 2>&1 | grep -E '^w:|^e:|FAILED'; echo done`
Expected: no `e:`, `w:` or `FAILED` lines. If the compiler flags an unused import (for example `Card`, via the material3 wildcard, is not an issue, but explicit ones are), remove it.

- [ ] **Step 5: Check it on the Fold emulator, both screens**

As in Task 5 Step 4, open Status. Folded: Connection panel with "No reply from the projector yet…", the two keys, the lens keys with icons, and the Status display with eight rows of "—". Unfolded: two columns as in `2026-09-23-unfolded-other-tabs.html`. Tap "Set MAC address": the existing dialog opens unchanged. Pull down: the refresh indicator shows briefly, and no snackbar appears.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/ui/LensStatusScreen.kt
git commit -m "Restyle the Status tab with lens keys and a live readout

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 9: Verify on the phone against the projector

**Files:**
- Possibly modify: `app/src/main/java/com/mkonieczki/valerionremote/net/ProjectorReadings.kt` and its test (only if Step 3 finds the projector reports SDR names during Dolby Vision)

This task needs the user: the projector must be on, and for Step 3, Dolby Vision content must be playing. Ask before sending any command that changes the projector's state, and say which one.

- [ ] **Step 1: Install on the phone**

```bash
JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ANDROID_SERIAL=RFCX70GHXBB ./gradlew -q installDebug
/opt/homebrew/share/android-commandlinetools/platform-tools/adb -s RFCX70GHXBB shell am start -n com.mkonieczki.valerionremote/.MainActivity
```

The phone has a secure lock screen; if `dumpsys window | grep mDreamingLockscreen` says `true`, ask the user to unlock it. Never try to bypass it.

- [ ] **Step 2: Lit keys match the projector**

With the projector on, check each tab on both screens. Compare the lit keys with the projector's own values, read independently from the Mac:

```bash
python3 - <<'EOF'
import socket
IP="<projector ip from the app's Status tab>"
for c in [b"%1INPT ?", b"%3PICT ?", b"%3SINF ?", b"%3LASL ?", b"%3ENBL ?", b"%3MOTN ?", b"%3GAMA ?", b"%3DYTM ?", b"%3CLTP ?"]:
    t = socket.create_connection((IP, 4352), timeout=3); t.recv(64); t.sendall(c + b"\r"); t.settimeout(4)
    print(c.decode(), "->", t.recv(128)); t.close()
EOF
```

The projector serves one session at a time, so while the app polls these may time out. Switch the phone to its home screen (polling stops on pause) before running the script.

Expected: every lit key equals the Mac's reading, e.g. `%3ENBL=2` lights "Medium".

- [ ] **Step 3: Dolby Vision group check (spec "must be verified")**

Ask the user to play something they know is Dolby Vision. Read `%3PICT ?` and `%3SINF ?` together with the script above.
- If PICT is a `Dolby Vision …` name: the design holds. The unfolded Remote's panel should read "Dolby Vision modes", and Picture should tag Dolby Vision "● Now playing".
- If PICT is an SDR name while SINF's fifth field is `4`: make the signal field win. In `pictureGroupOf`, move the `hdrFormat` check above the `when`, and add this test to `ProjectorReadingsTest`:

```kotlin
    @Test
    fun `the Dolby Vision signal wins over an SDR mode name`() {
        assertEquals(PictureGroup.DOLBY_VISION, pictureGroupOf("Theater", "3840*2160p@24Hz 3 2 0 4 0"))
    }
```

Run the tests, then commit with the message "Trust the Dolby Vision signal over the picture-mode name" and the Co-Authored-By trailer. Record the finding in the spec's "Picture-mode group" section.

- [ ] **Step 4: Pressing lights the key within about a second**

With the user's OK (it changes projector settings), press a different Black level key on the unfolded Remote. Expected: the new key lights within ~1 s and the projector's own menu agrees. Press the original value to restore it.

- [ ] **Step 5: Standby behaviour**

With the user's OK, press Standby. Expected: within ~13 s (10 s freshness plus one 3 s poll) every lit key goes dark and the display shows "—", with **no** snackbar at any point. Then press Power On and confirm the keys light up again once the projector answers.

- [ ] **Step 6: Laser stepper**

With the user's OK, press + once on Advanced. Expected: the reading rises by exactly one, the bar gains one lit cell, and at 10 the + key sends nothing. Press − to restore.

- [ ] **Step 7: Final checks and wrap-up**

Run the whole suite one last time:

```bash
JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew -q clean
JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ./gradlew -q assembleDebug testDebugUnitTest 2>&1 | grep -E '^w:|^e:|FAILED'; echo done
```

Expected: no output lines besides `done`. Then use superpowers:finishing-a-development-branch.
