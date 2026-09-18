# Valerion Remote Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build an Android app that controls a Valerion Visionmaster Max projector over its AWOL Link UDP protocol, with 4 screens (Remote, Picture, Advanced, Lens & Status) and an adaptive layout for foldables.

**Architecture:** Native Kotlin + Jetpack Compose. A pure-Kotlin `net` layer (command table, response parser, UDP socket wrapper, broadcast discovery) is unit-tested without a real projector; a `ConnectionViewModel` bridges it to Compose UI; 4 screen composables plus an adaptive `NavigationSuiteScaffold` make up the UI layer.

**Tech Stack:** Kotlin, Jetpack Compose, Compose Material 3, `androidx.compose.material3:material3-adaptive-navigation-suite`, `androidx.datastore:datastore-preferences`, `kotlinx.coroutines`, JUnit4.

**Spec:** `docs/superpowers/specs/2026-09-16-valerion-remote-design.md`

## Global Constraints

- Application ID / package: `com.mkonieczki.valerionremote`
- Minimum SDK: API 26 (Android 8.0)
- AWOL Link protocol: UDP, port `4352`, plain ASCII text commands, sent to the projector's LAN IP
- Toolchain (build-verified during Task 1 — a real `./gradlew clean assembleDebug` passes on these):
  - Android Gradle Plugin 9.4.0, Gradle wrapper 9.7.1, Kotlin 2.4.20, JDK 21
  - `compileSdk` / `targetSdk` = 36, `minSdk` = 26
  - Under AGP 9, the `org.jetbrains.kotlin.android` plugin must NOT be applied (Kotlin is built into AGP; applying it fails the build). `org.jetbrains.kotlin.plugin.compose` is still applied normally.
- Dependency versions (corrected during Task 1 against real AAR metadata — every artifact below is
  confirmed compileSdk-36-compatible; the versions this list originally carried were rejected by
  `:app:checkDebugAarMetadata` because they declare `minCompileSdk=37`. Do not "upgrade" these
  without checking each artifact's AAR metadata, not just that the version exists):
  - Compose BOM `androidx.compose:compose-bom:2026.06.01` (BOM 2026.08.00+ ships Compose 1.12, which requires compileSdk 37)
  - `androidx.compose.material3:material3:1.4.0` (via the BOM)
  - `androidx.compose.material3:material3-adaptive-navigation-suite:1.4.0` (stable; 1.5.0-alpha28 requires compileSdk 37 and drags the whole Compose stack to alphas)
  - `androidx.core:core-ktx:1.18.0` (1.19.0+ requires compileSdk 37)
  - `androidx.lifecycle:lifecycle-runtime-ktx:2.10.0` (2.11.0+ requires compileSdk 37)
  - `androidx.datastore:datastore-preferences:1.2.1`
  - `org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0`
  - `org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0` (test only)
- All command/response strings come from Valerion's "AWOL Link Command List" Google Sheet (linked from the spec); do not invent or guess additional command codes.
- No placeholder UI: every screen ships with real commands wired up, not stubs.

---

## Task 1: Project scaffold

**Files:**
- Create (via Android Studio wizard): `app/build.gradle.kts`, `build.gradle.kts`, `settings.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/com/mkonieczki/valerionremote/MainActivity.kt`, `app/src/main/java/com/mkonieczki/valerionremote/ui/theme/*`
- Modify: `app/build.gradle.kts` (add dependencies), `app/src/main/AndroidManifest.xml` (add permission)

**Interfaces:**
- Produces: a runnable Android Studio project at the repo root, with Compose Material 3 + the extra dependencies listed in Global Constraints resolved and ready to use in later tasks.

- [ ] **Step 1: Confirm Android Studio is installed**

If it isn't already, download and install the latest stable Android Studio from `https://developer.android.com/studio`.

- [ ] **Step 2: Create the project with the New Project wizard**

In Android Studio: **File > New > New Project > Phone and Tablet > Empty Activity**, then set these fields exactly:

- Name: `Valerion Remote`
- Package name: `com.mkonieczki.valerionremote`
- Save location: `/Users/michaelkonieczki/Documents/Claude_Projects/Valerion_Remote`
- Language: `Kotlin`
- Minimum SDK: `API 26 ("Android 8.0" Oreo)`
- Build configuration language: `Kotlin DSL (build.gradle.kts)` (select this if the wizard offers a choice)

The exact "Name" value matters: Android Studio generates the Compose theme composable as `ValerionRemoteTheme` from it, and later tasks reference that exact symbol.

Click **Finish** and wait for Gradle sync to finish.

- [ ] **Step 3: Run the default template on a device**

Connect your Android phone via USB with USB debugging enabled (Settings > About phone > tap "Build number" 7 times to unlock Developer options > enable USB debugging), or start an emulator from Android Studio's Device Manager. Click the green **Run ▶** button.

Expected: the default "Hello Android!" screen appears on your device. This confirms the toolchain works before we add any of our own code.

- [ ] **Step 4: Add the extra dependencies**

Open `app/build.gradle.kts` and add these lines inside the existing `dependencies { ... }` block:

```kotlin
implementation("androidx.compose.material3:material3-adaptive-navigation-suite:1.4.0")
implementation("androidx.datastore:datastore-preferences:1.2.1")
implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
```

- [ ] **Step 5: Add the network permission**

Open `app/src/main/AndroidManifest.xml` and add this line inside the `<manifest>` element, above `<application ...>`:

```xml
<uses-permission android:name="android.permission.INTERNET" />
```

- [ ] **Step 6: Sync and re-run**

Click **Sync Now** in the notification banner (or **File > Sync Project with Gradle Files**). Click **Run ▶** again.

Expected: the app still builds and launches with no errors — we've only added unused dependencies and a permission so far, nothing should visually change.

- [ ] **Step 7: Commit**

```bash
git add app build.gradle.kts settings.gradle.kts gradle gradlew gradlew.bat .gitignore gradle.properties local.properties
git commit -m "Scaffold Valerion Remote Android project"
```

(If Android Studio generated its own `.gitignore` that conflicts with the repo's existing one, merge them so `.superpowers/` stays ignored and Android's standard ignores — `local.properties`, `/build`, `.gradle/` — are present.)

---

## Task 2: Command table (`AwolCommand`, `AwolCommands`)

**Files:**
- Create: `app/src/main/java/com/mkonieczki/valerionremote/net/AwolCommand.kt`
- Test: `app/src/test/java/com/mkonieczki/valerionremote/net/AwolCommandsTest.kt`

**Interfaces:**
- Produces:
  - `data class AwolCommand(val code: String, val label: String)`
  - `object AwolCommands` with `const val PORT = 4352`, `val SEARCH`, power/input/mute/volume/nav constants, `PICTURE_MODES_SDR` / `_HDR` / `_HDR10_PLUS` / `_DOLBY_VISION` lists, `ENHANCED_BLACK_LEVELS`, `MOTION_ENHANCEMENTS`, `GAMMA_OPTIONS`, `DYNAMIC_TONE_MAPPING_OPTIONS`, `COLOR_TEMPERATURE_OPTIONS`, lens menu commands, status query commands, and `fun volumeSet(level: Int)` / `fun laserLuminance(level: Int)`.

- [ ] **Step 1: Write the failing tests**

Create `app/src/test/java/com/mkonieczki/valerionremote/net/AwolCommandsTest.kt`:

```kotlin
package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AwolCommandsTest {

    @Test
    fun `power commands use the documented AWOL Link codes`() {
        assertEquals("%1POWR 1", AwolCommands.POWER_ON.code)
        assertEquals("%1POWR 0", AwolCommands.POWER_STANDBY.code)
        assertEquals("%1POWR 2", AwolCommands.POWER_OFF.code)
    }

    @Test
    fun `volumeSet builds an absolute volume command within range`() {
        assertEquals("%3VOLM 42", AwolCommands.volumeSet(42).code)
    }

    @Test
    fun `volumeSet rejects out-of-range values`() {
        assertThrows(IllegalArgumentException::class.java) { AwolCommands.volumeSet(101) }
        assertThrows(IllegalArgumentException::class.java) { AwolCommands.volumeSet(-1) }
    }

    @Test
    fun `laserLuminance builds a command within the 0 to 10 range`() {
        assertEquals("%3LASL 7", AwolCommands.laserLuminance(7).code)
    }

    @Test
    fun `laserLuminance rejects out-of-range values`() {
        assertThrows(IllegalArgumentException::class.java) { AwolCommands.laserLuminance(11) }
    }

    @Test
    fun `picture mode groups have the expected sizes`() {
        assertEquals(7, AwolCommands.PICTURE_MODES_SDR.size)
        assertEquals(7, AwolCommands.PICTURE_MODES_HDR.size)
        assertEquals(4, AwolCommands.PICTURE_MODES_HDR10_PLUS.size)
        assertEquals(4, AwolCommands.PICTURE_MODES_DOLBY_VISION.size)
    }
}
```

- [ ] **Step 2: Run the tests and confirm they fail**

Run: `./gradlew testDebugUnitTest --tests "com.mkonieczki.valerionremote.net.AwolCommandsTest"`
Expected: FAIL — `AwolCommands` is unresolved.

- [ ] **Step 3: Implement `AwolCommand.kt`**

Create `app/src/main/java/com/mkonieczki/valerionremote/net/AwolCommand.kt`:

```kotlin
package com.mkonieczki.valerionremote.net

/** A command to send to the projector over AWOL Link, and a human-readable label for it. */
data class AwolCommand(val code: String, val label: String)

object AwolCommands {
    const val PORT = 4352

    val SEARCH = AwolCommand("%2SRCH", "Search")

    // Power
    val POWER_ON = AwolCommand("%1POWR 1", "Power On")
    val POWER_STANDBY = AwolCommand("%1POWR 0", "Standby")
    val POWER_OFF = AwolCommand("%1POWR 2", "Power Off")
    val POWER_QUERY = AwolCommand("%1POWR ?", "Power Status")

    // Input
    val INPUT_HOME = AwolCommand("%1INPT 30", "Home")
    val INPUT_HDMI1 = AwolCommand("%1INPT 31", "HDMI 1")
    val INPUT_HDMI2 = AwolCommand("%1INPT 32", "HDMI 2")
    val INPUT_HDMI3 = AwolCommand("%1INPT 33", "HDMI 3")
    val INPUT_QUERY = AwolCommand("%1INPT ?", "Input Status")

    // Mute
    val MUTE_ON = AwolCommand("%1AVMT 21", "Mute")
    val MUTE_OFF = AwolCommand("%1AVMT 20", "Unmute")
    val MUTE_QUERY = AwolCommand("%1AVMT ?", "Mute Status")

    // Simple relative volume (class 2)
    val VOLUME_DOWN = AwolCommand("%2SVOL 0", "Volume Down")
    val VOLUME_UP = AwolCommand("%2SVOL 1", "Volume Up")

    // Absolute volume (class 3)
    val VOLUME_QUERY = AwolCommand("%3VOLM ?", "Volume Status")
    fun volumeSet(level: Int): AwolCommand {
        require(level in 0..100) { "Volume must be 0..100" }
        return AwolCommand("%3VOLM $level", "Volume $level")
    }

    // D-pad / remote navigation (class 3)
    val NAV_UP = AwolCommand("%3RCNC 0", "Up")
    val NAV_DOWN = AwolCommand("%3RCNC 1", "Down")
    val NAV_LEFT = AwolCommand("%3RCNC 2", "Left")
    val NAV_RIGHT = AwolCommand("%3RCNC 3", "Right")
    val NAV_OK = AwolCommand("%3RCNC 4", "OK")
    val NAV_RETURN = AwolCommand("%3RCNC 5", "Return")
    val NAV_MENU = AwolCommand("%3RCNC 6", "Menu")
    val NAV_SETTINGS = AwolCommand("%3RCNC 7", "Settings")
    val NAV_HOME = AwolCommand("%3RCNC 8", "Home")

    // Picture modes, grouped the way the AWOL Link command sheet groups them
    val PICTURE_MODES_SDR = listOf(
        AwolCommand("%3PICT Standard", "Standard"),
        AwolCommand("%3PICT Vivid", "Vivid"),
        AwolCommand("%3PICT Sports", "Sports"),
        AwolCommand("%3PICT Energy Saving", "Energy Saving"),
        AwolCommand("%3PICT PC/Game", "PC/Game"),
        AwolCommand("%3PICT Theater", "Theater"),
        AwolCommand("%3PICT FILMMAKER MODE", "Filmmaker"),
    )
    val PICTURE_MODES_HDR = listOf(
        AwolCommand("%3PICT HDR Standard", "Standard"),
        AwolCommand("%3PICT HDR Vivid", "Vivid"),
        AwolCommand("%3PICT HDR Sports", "Sports"),
        AwolCommand("%3PICT HDR Energy Saving", "Energy Saving"),
        AwolCommand("%3PICT HDR Game", "Game"),
        AwolCommand("%3PICT HDR Theater", "Theater"),
        AwolCommand("%3PICT IMAX Mode", "IMAX Mode"),
    )
    val PICTURE_MODES_HDR10_PLUS = listOf(
        AwolCommand("%3PICT HDR10+ Standard", "Standard"),
        AwolCommand("%3PICT HDR10+ Vivid", "Vivid"),
        AwolCommand("%3PICT HDR10+ Game", "Game"),
        AwolCommand("%3PICT HDR10+ Theater", "Theater"),
    )
    val PICTURE_MODES_DOLBY_VISION = listOf(
        AwolCommand("%3PICT Dolby Vision Bright", "Bright"),
        AwolCommand("%3PICT Dolby Vision Dark", "Dark"),
        AwolCommand("%3PICT Dolby Vision Custom", "Custom"),
        AwolCommand("%3PICT Dolby Vision Game", "Game"),
    )
    val PICTURE_MODE_QUERY = AwolCommand("%3PICT ?", "Picture Mode Status")

    // Laser luminance, 0..10
    val LASER_LUMINANCE_QUERY = AwolCommand("%3LASL ?", "Laser Luminance Status")
    fun laserLuminance(level: Int): AwolCommand {
        require(level in 0..10) { "Laser luminance must be 0..10" }
        return AwolCommand("%3LASL $level", "Laser Luminance $level")
    }

    // Enhanced black level
    val ENHANCED_BLACK_LEVELS = listOf(
        AwolCommand("%3ENBL 0", "Off"),
        AwolCommand("%3ENBL 1", "Low"),
        AwolCommand("%3ENBL 2", "Medium"),
        AwolCommand("%3ENBL 3", "High"),
    )
    val ENHANCED_BLACK_LEVEL_QUERY = AwolCommand("%3ENBL ?", "Enhanced Black Level Status")

    // Motion enhancement. The AWOL Link sheet's Command Set and Response Data
    // tabs disagree on the labels for values 3-5 (Standard/Smooth/Smooth vs.
    // Clear/Standard/Smooth) - these labels follow Response Data, since that's
    // what the projector itself reports back on query.
    val MOTION_ENHANCEMENTS = listOf(
        AwolCommand("%3MOTN 0", "Off"),
        AwolCommand("%3MOTN 1", "Custom"),
        AwolCommand("%3MOTN 2", "Film"),
        AwolCommand("%3MOTN 3", "Clear"),
        AwolCommand("%3MOTN 4", "Standard"),
        AwolCommand("%3MOTN 5", "Smooth"),
    )
    val MOTION_ENHANCEMENT_QUERY = AwolCommand("%3MOTN ?", "Motion Enhancement Status")

    // Gamma
    val GAMMA_OPTIONS = listOf(
        AwolCommand("%3GAMA 0", "2.0"),
        AwolCommand("%3GAMA 1", "2.2"),
        AwolCommand("%3GAMA 2", "2.4"),
        AwolCommand("%3GAMA 3", "BT.1886"),
    )
    val GAMMA_QUERY = AwolCommand("%3GAMA ?", "Gamma Status")

    // Dynamic tone mapping
    val DYNAMIC_TONE_MAPPING_OPTIONS = listOf(
        AwolCommand("%3DYTM 0", "Off"),
        AwolCommand("%3DYTM 1", "Low"),
        AwolCommand("%3DYTM 2", "High"),
    )
    val DYNAMIC_TONE_MAPPING_QUERY = AwolCommand("%3DYTM ?", "Dynamic Tone Mapping Status")

    // Color temperature
    val COLOR_TEMPERATURE_OPTIONS = listOf(
        AwolCommand("%3CLTP 0", "Warm 1"),
        AwolCommand("%3CLTP 1", "Warm 2"),
        AwolCommand("%3CLTP 2", "Standard"),
        AwolCommand("%3CLTP 3", "Cool"),
    )
    val COLOR_TEMPERATURE_QUERY = AwolCommand("%3CLTP ?", "Color Temperature Status")

    // Lens menus - sending the query is what opens the menu on the projector.
    val LENS_SHIFT_MENU = AwolCommand("%3LSMN ?", "Lens Shift")
    val ZOOM_MENU = AwolCommand("%3ZMMN ?", "Zoom")
    val FOCUS_MENU = AwolCommand("%3FCMN ?", "Focus")

    // Status queries
    val ASPECT_RATIO_QUERY = AwolCommand("%3ASPR ?", "Aspect Ratio")
    val SIGNAL_INFO_QUERY = AwolCommand("%3SINF ?", "Signal Info")
    val FAN_SPEED_QUERY = AwolCommand("%3FANS ?", "Fan Speed")
    val TEMPERATURE_QUERY = AwolCommand("%3TEMP ?", "Temperature")
    val LED_STATUS_QUERY = AwolCommand("%3LEDS ?", "LED Status")
}
```

- [ ] **Step 4: Run the tests and confirm they pass**

Run: `./gradlew testDebugUnitTest --tests "com.mkonieczki.valerionremote.net.AwolCommandsTest"`
Expected: PASS (6 tests).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/net/AwolCommand.kt app/src/test/java/com/mkonieczki/valerionremote/net/AwolCommandsTest.kt
git commit -m "Add AWOL Link command table"
```

---

## Task 3: Response parser (`AwolResponse`, `AwolResponseParser`)

**Files:**
- Create: `app/src/main/java/com/mkonieczki/valerionremote/net/AwolResponse.kt`
- Test: `app/src/test/java/com/mkonieczki/valerionremote/net/AwolResponseParserTest.kt`

**Interfaces:**
- Consumes: nothing (pure, standalone).
- Produces:
  - `sealed class AwolResponse` with `data class Success(val classPrefix: String, val command: String, val value: String)`, `data class Error(val classPrefix: String, val command: String, val code: String, val message: String)`, `data class Unrecognized(val raw: String)`
  - `object AwolResponseParser { fun parse(raw: String): AwolResponse }`

- [ ] **Step 1: Write the failing tests**

Create `app/src/test/java/com/mkonieczki/valerionremote/net/AwolResponseParserTest.kt`:

```kotlin
package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Test

class AwolResponseParserTest {

    @Test
    fun `parses a status response into Success`() {
        val result = AwolResponseParser.parse("%1POWR=1")
        assertEquals(AwolResponse.Success("%1", "POWR", "1"), result)
    }

    @Test
    fun `parses an OK acknowledgement into Success`() {
        val result = AwolResponseParser.parse("%3PICT=OK")
        assertEquals(AwolResponse.Success("%3", "PICT", "OK"), result)
    }

    @Test
    fun `parses a known error code with its documented message`() {
        val result = AwolResponseParser.parse("%1POWR=ERR3")
        assertEquals(AwolResponse.Error("%1", "POWR", "ERR3", "Command not available"), result)
    }

    @Test
    fun `parses an unmapped error code with a generic fallback message`() {
        val result = AwolResponseParser.parse("%3LASL=ERR9")
        assertEquals(AwolResponse.Error("%3", "LASL", "ERR9", "Unknown error"), result)
    }

    @Test
    fun `handles an empty value such as a discovery acknowledgement`() {
        val result = AwolResponseParser.parse("%2ACKN=")
        assertEquals(AwolResponse.Success("%2", "ACKN", ""), result)
    }

    @Test
    fun `treats a string with no equals sign as unrecognized`() {
        val result = AwolResponseParser.parse("garbage")
        assertEquals(AwolResponse.Unrecognized("garbage"), result)
    }

    @Test
    fun `trims surrounding whitespace before parsing`() {
        val result = AwolResponseParser.parse("  %1POWR=1  ")
        assertEquals(AwolResponse.Success("%1", "POWR", "1"), result)
    }
}
```

- [ ] **Step 2: Run the tests and confirm they fail**

Run: `./gradlew testDebugUnitTest --tests "com.mkonieczki.valerionremote.net.AwolResponseParserTest"`
Expected: FAIL — `AwolResponse` / `AwolResponseParser` are unresolved.

- [ ] **Step 3: Implement `AwolResponse.kt`**

Create `app/src/main/java/com/mkonieczki/valerionremote/net/AwolResponse.kt`:

```kotlin
package com.mkonieczki.valerionremote.net

sealed class AwolResponse {
    data class Success(val classPrefix: String, val command: String, val value: String) : AwolResponse()
    data class Error(val classPrefix: String, val command: String, val code: String, val message: String) : AwolResponse()
    data class Unrecognized(val raw: String) : AwolResponse()
}

object AwolResponseParser {
    private val ERROR_MESSAGES = mapOf(
        "ERR1" to "Not installed",
        "ERR2" to "Invalid parameter",
        "ERR3" to "Command not available",
        "ERR4" to "Device malfunction",
    )

    fun parse(raw: String): AwolResponse {
        val trimmed = raw.trim()
        val eqIndex = trimmed.indexOf('=')
        if (!trimmed.startsWith("%") || eqIndex == -1 || eqIndex < 3) {
            return AwolResponse.Unrecognized(raw)
        }
        val classPrefix = trimmed.take(2)
        val command = trimmed.substring(2, eqIndex)
        val value = trimmed.substring(eqIndex + 1)
        return if (value.startsWith("ERR")) {
            AwolResponse.Error(classPrefix, command, value, ERROR_MESSAGES[value] ?: "Unknown error")
        } else {
            AwolResponse.Success(classPrefix, command, value)
        }
    }
}
```

- [ ] **Step 4: Run the tests and confirm they pass**

Run: `./gradlew testDebugUnitTest --tests "com.mkonieczki.valerionremote.net.AwolResponseParserTest"`
Expected: PASS (7 tests).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/net/AwolResponse.kt app/src/test/java/com/mkonieczki/valerionremote/net/AwolResponseParserTest.kt
git commit -m "Add AWOL Link response parser"
```

---

## Task 4: UDP connection (`ProjectorConnection`)

**Files:**
- Create: `app/src/main/java/com/mkonieczki/valerionremote/net/ProjectorConnection.kt`
- Test: `app/src/test/java/com/mkonieczki/valerionremote/net/ProjectorConnectionTest.kt`

**Interfaces:**
- Consumes: `AwolCommand` (Task 2), `AwolResponse` / `AwolResponseParser` (Task 3).
- Produces: `class ProjectorConnection(scope: CoroutineScope)` with `val responses: SharedFlow<AwolResponse>`, `suspend fun connect(ipAddress: String, port: Int = AwolCommands.PORT)`, `suspend fun send(command: AwolCommand)`, `fun disconnect()`.

- [ ] **Step 1: Write the failing tests**

These tests stand up a throwaway `DatagramSocket` on localhost to play the part of the projector, so they run as ordinary JVM unit tests — no real hardware or emulator needed.

Create `app/src/test/java/com/mkonieczki/valerionremote/net/ProjectorConnectionTest.kt`:

```kotlin
package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.DatagramPacket
import java.net.DatagramSocket

class ProjectorConnectionTest {

    @Test
    fun `send writes the command bytes to the target address and port`() = runTest {
        val fakeProjector = DatagramSocket(0)
        val connection = ProjectorConnection(this)
        try {
            connection.connect("127.0.0.1", fakeProjector.localPort)
            connection.send(AwolCommands.POWER_ON)

            val packet = DatagramPacket(ByteArray(64), 64)
            fakeProjector.soTimeout = 2000
            fakeProjector.receive(packet)

            assertEquals("%1POWR 1", String(packet.data, 0, packet.length, Charsets.US_ASCII))
        } finally {
            fakeProjector.close()
            connection.disconnect()
        }
    }

    @Test
    fun `incoming datagrams are parsed and published on the responses flow`() = runTest {
        val fakeProjector = DatagramSocket(0)
        val connection = ProjectorConnection(this)
        try {
            connection.connect("127.0.0.1", fakeProjector.localPort)

            // Subscribe BEFORE triggering the exchange. `responses` has replay = 0, so a reply
            // emitted while no collector is attached is dropped — and first() would then wait
            // forever for a packet that already came and went. onSubscription fires after the
            // subscription is registered but before any emission, which is the signal we need.
            val subscribed = CompletableDeferred<Unit>()
            val received = async {
                connection.responses
                    .onSubscription { subscribed.complete(Unit) }
                    .first()
            }
            subscribed.await()

            connection.send(AwolCommands.POWER_QUERY)
            val requestPacket = DatagramPacket(ByteArray(64), 64)
            fakeProjector.soTimeout = 2000
            fakeProjector.receive(requestPacket)

            val replyBytes = "%1POWR=1".toByteArray(Charsets.US_ASCII)
            fakeProjector.send(DatagramPacket(replyBytes, replyBytes.size, requestPacket.address, requestPacket.port))

            assertEquals(AwolResponse.Success("%1", "POWR", "1"), received.await())
        } finally {
            fakeProjector.close()
            connection.disconnect()
        }
    }
}
```

- [ ] **Step 2: Run the tests and confirm they fail**

Run: `./gradlew testDebugUnitTest --tests "com.mkonieczki.valerionremote.net.ProjectorConnectionTest"`
Expected: FAIL — `ProjectorConnection` is unresolved.

- [ ] **Step 3: Implement `ProjectorConnection.kt`**

Create `app/src/main/java/com/mkonieczki/valerionremote/net/ProjectorConnection.kt`:

```kotlin
package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

private const val LISTEN_POLL_TIMEOUT_MS = 500

class ProjectorConnection(private val scope: CoroutineScope) {
    // Written from connect(), read from send() and the listener thread — which may be
    // different threads in the Dispatchers.IO pool, so writes must be visible across them.
    @Volatile private var socket: DatagramSocket? = null
    @Volatile private var targetAddress: InetAddress? = null
    @Volatile private var targetPort: Int = AwolCommands.PORT

    private val _responses = MutableSharedFlow<AwolResponse>(extraBufferCapacity = 32)
    val responses: SharedFlow<AwolResponse> = _responses

    suspend fun connect(ipAddress: String, port: Int = AwolCommands.PORT) = withContext(Dispatchers.IO) {
        socket?.close()
        val newSocket = DatagramSocket()
        newSocket.soTimeout = LISTEN_POLL_TIMEOUT_MS
        socket = newSocket
        targetAddress = InetAddress.getByName(ipAddress)
        targetPort = port
        scope.launch(Dispatchers.IO) { listen(newSocket) }
    }

    suspend fun send(command: AwolCommand) = withContext(Dispatchers.IO) {
        // IOException, not IllegalStateException: callers guard sends with catch(IOException)
        // and a background-thread crash is far worse than a "can't reach projector" message.
        val address = targetAddress ?: throw IOException("Not connected")
        val bytes = command.code.toByteArray(Charsets.US_ASCII)
        socket?.send(DatagramPacket(bytes, bytes.size, address, targetPort))
    }

    private fun listen(activeSocket: DatagramSocket) {
        val buffer = ByteArray(1024)
        try {
            while (scope.isActive && !activeSocket.isClosed) {
                val packet = DatagramPacket(buffer, buffer.size)
                try {
                    activeSocket.receive(packet)
                } catch (e: SocketTimeoutException) {
                    // Nothing arrived this interval. The poll timeout exists so this loop
                    // re-checks scope.isActive: closing the socket is otherwise the only way
                    // to unblock receive(), so without it a cancelled scope would leak this
                    // thread and its socket for the life of the process.
                    continue
                } catch (e: Exception) {
                    break
                }
                val text = String(packet.data, 0, packet.length, Charsets.US_ASCII)
                _responses.tryEmit(AwolResponseParser.parse(text))
            }
        } finally {
            activeSocket.close()
        }
    }

    fun disconnect() {
        socket?.close()
        socket = null
        targetAddress = null
    }
}
```

- [ ] **Step 4: Run the tests and confirm they pass**

Run: `./gradlew testDebugUnitTest --tests "com.mkonieczki.valerionremote.net.ProjectorConnectionTest"`
Expected: PASS (2 tests).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/net/ProjectorConnection.kt app/src/test/java/com/mkonieczki/valerionremote/net/ProjectorConnectionTest.kt
git commit -m "Add UDP connection to the projector"
```

---

## Task 5: Broadcast discovery (`ProjectorDiscovery`)

This talks to real network broadcast, which sandboxed/CI JVM unit tests can't reliably exercise — it's tested manually against the real projector, per the spec's testing section.

**Files:**
- Create: `app/src/main/java/com/mkonieczki/valerionremote/net/ProjectorDiscovery.kt`

**Interfaces:**
- Consumes: `AwolCommands.SEARCH`, `AwolCommands.PORT` (Task 2).
- Produces: `data class DiscoveredProjector(val ipAddress: String, val rawResponse: String)`, `object ProjectorDiscovery { suspend fun search(): List<DiscoveredProjector> }`.

- [ ] **Step 1: Implement `ProjectorDiscovery.kt`**

Create `app/src/main/java/com/mkonieczki/valerionremote/net/ProjectorDiscovery.kt`:

```kotlin
package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

data class DiscoveredProjector(val ipAddress: String, val rawResponse: String)

object ProjectorDiscovery {
    private const val BROADCAST_ADDRESS = "255.255.255.255"
    private const val SEARCH_TIMEOUT_MS = 3000L
    private const val PROBE_INTERVAL_MS = 1000L
    private const val SOCKET_POLL_TIMEOUT_MS = 300

    suspend fun search(): List<DiscoveredProjector> = withContext(Dispatchers.IO) {
        val found = mutableListOf<DiscoveredProjector>()
        DatagramSocket().use { socket ->
            socket.broadcast = true
            socket.soTimeout = SOCKET_POLL_TIMEOUT_MS

            val requestBytes = AwolCommands.SEARCH.code.toByteArray(Charsets.US_ASCII)
            val probe = DatagramPacket(
                requestBytes, requestBytes.size,
                InetAddress.getByName(BROADCAST_ADDRESS), AwolCommands.PORT
            )

            // A manual deadline, not withTimeoutOrNull: DatagramSocket.receive() is a
            // blocking call, not a suspend function, so cooperative coroutine
            // cancellation would never actually interrupt this loop. isActive is checked
            // every poll so backing out of the search screen stops it within one interval.
            val deadline = System.currentTimeMillis() + SEARCH_TIMEOUT_MS
            var nextProbeAt = 0L
            val buffer = ByteArray(1024)

            while (isActive && System.currentTimeMillis() < deadline) {
                // Re-probe across the window: UDP broadcast is lossy, and a single dropped
                // packet would otherwise report "no projectors found" on a healthy network.
                val now = System.currentTimeMillis()
                if (now >= nextProbeAt) {
                    try {
                        socket.send(probe)
                    } catch (e: IOException) {
                        break
                    }
                    nextProbeAt = now + PROBE_INTERVAL_MS
                }

                val packet = DatagramPacket(buffer, buffer.size)
                try {
                    socket.receive(packet)
                } catch (e: SocketTimeoutException) {
                    continue
                } catch (e: IOException) {
                    // Return whatever was already found instead of throwing out of
                    // search() — the caller treats this as a plain list, not a throwing call.
                    break
                }
                val ip = packet.address.hostAddress ?: continue
                if (found.none { it.ipAddress == ip }) {
                    found.add(DiscoveredProjector(ip, String(packet.data, 0, packet.length, Charsets.US_ASCII)))
                }
            }
        }
        found
    }
}
```

- [ ] **Step 2: Build**

Run: `./gradlew compileDebugKotlin`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Manual test against the real projector**

Turn the Visionmaster Max on, make sure your phone and the projector are on the same Wi-Fi network, and confirm its firmware is `V0000.01.00E.Q0718` or newer (Settings > About, per the spec). We don't have a UI to call `search()` yet — this gets a real end-to-end check once Task 7 (Discovery screen) is done. For now this task's deliverable is verified by the build succeeding; note in your working notes to re-verify discovery once Task 7 is running.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/net/ProjectorDiscovery.kt
git commit -m "Add UDP broadcast discovery for AWOL Link projectors"
```

---

## Task 6: Preferences and connection view model

**Files:**
- Create: `app/src/main/java/com/mkonieczki/valerionremote/data/ProjectorPrefs.kt`
- Create: `app/src/main/java/com/mkonieczki/valerionremote/ui/ConnectionViewModel.kt`

**Interfaces:**
- Consumes: `ProjectorConnection` (Task 4), `ProjectorDiscovery` / `DiscoveredProjector` (Task 5), `AwolCommand` / `AwolCommands` (Task 2), `AwolResponse` (Task 3).
- Produces:
  - `class ProjectorPrefs(context: Context) { val savedIpAddress: Flow<String?>; suspend fun saveIpAddress(ip: String) }`
  - `sealed class ConnectionUiState` with `data object Disconnected`, `data object Searching`, `data class Found(val projectors: List<DiscoveredProjector>)`, `data class Connected(val ipAddress: String)`
  - `class ConnectionViewModel(application: Application) : AndroidViewModel(application)` with `val uiState: StateFlow<ConnectionUiState>`, `val errorEvents: SharedFlow<String>`, `val statusValues: StateFlow<Map<String, String>>`, `fun search()`, `fun connectTo(ipAddress: String)`, `fun sendCommand(command: AwolCommand)`, `fun refreshStatus()`.

- [ ] **Step 1: Implement `ProjectorPrefs.kt`**

Create `app/src/main/java/com/mkonieczki/valerionremote/data/ProjectorPrefs.kt`:

```kotlin
package com.mkonieczki.valerionremote.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.projectorDataStore by preferencesDataStore(name = "projector_prefs")
private val PROJECTOR_IP_KEY = stringPreferencesKey("projector_ip")

class ProjectorPrefs(private val context: Context) {
    val savedIpAddress: Flow<String?> = context.projectorDataStore.data.map { it[PROJECTOR_IP_KEY] }

    suspend fun saveIpAddress(ip: String) {
        context.projectorDataStore.edit { it[PROJECTOR_IP_KEY] = ip }
    }
}
```

- [ ] **Step 2: Implement `ConnectionViewModel.kt`**

Create `app/src/main/java/com/mkonieczki/valerionremote/ui/ConnectionViewModel.kt`:

```kotlin
package com.mkonieczki.valerionremote.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mkonieczki.valerionremote.data.ProjectorPrefs
import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.AwolResponse
import com.mkonieczki.valerionremote.net.DiscoveredProjector
import com.mkonieczki.valerionremote.net.ProjectorConnection
import com.mkonieczki.valerionremote.net.ProjectorDiscovery
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

sealed class ConnectionUiState {
    data object Disconnected : ConnectionUiState()
    data object Searching : ConnectionUiState()
    data class Found(val projectors: List<DiscoveredProjector>) : ConnectionUiState()
    data class Connected(val ipAddress: String) : ConnectionUiState()
}

class ConnectionViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = ProjectorPrefs(application)
    private val connection = ProjectorConnection(viewModelScope)

    private val _uiState = MutableStateFlow<ConnectionUiState>(ConnectionUiState.Disconnected)
    val uiState: StateFlow<ConnectionUiState> = _uiState.asStateFlow()

    private val _errorEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val errorEvents: SharedFlow<String> = _errorEvents

    private val _statusValues = MutableStateFlow<Map<String, String>>(emptyMap())
    val statusValues: StateFlow<Map<String, String>> = _statusValues.asStateFlow()

    init {
        viewModelScope.launch {
            connection.responses.collect { response ->
                when (response) {
                    is AwolResponse.Error -> _errorEvents.tryEmit("${response.command}: ${response.message}")
                    is AwolResponse.Success -> _statusValues.update { it + (response.command to response.value) }
                    is AwolResponse.Unrecognized -> Unit
                }
            }
        }
        viewModelScope.launch {
            prefs.savedIpAddress.first()?.let { connectTo(it) }
        }
    }

    fun search() {
        _uiState.value = ConnectionUiState.Searching
        viewModelScope.launch {
            // ProjectorDiscovery swallows per-packet I/O errors, but creating the socket
            // itself can still fail (no network at all), and an uncaught throw here would
            // take the app down from a button tap.
            val results = try {
                ProjectorDiscovery.search()
            } catch (e: IOException) {
                _errorEvents.tryEmit("Search failed — check that Wi-Fi is on")
                emptyList()
            }
            _uiState.value = if (results.isEmpty()) {
                ConnectionUiState.Disconnected
            } else {
                ConnectionUiState.Found(results)
            }
        }
    }

    fun connectTo(ipAddress: String) {
        viewModelScope.launch {
            try {
                connection.connect(ipAddress)
                prefs.saveIpAddress(ipAddress)
                _uiState.value = ConnectionUiState.Connected(ipAddress)
            } catch (e: IOException) {
                _errorEvents.tryEmit("Can't reach projector at $ipAddress — check Wi-Fi")
                _uiState.value = ConnectionUiState.Disconnected
            }
        }
    }

    fun sendCommand(command: AwolCommand) {
        viewModelScope.launch {
            try {
                connection.send(command)
            } catch (e: IOException) {
                _errorEvents.tryEmit("Can't reach projector — check Wi-Fi")
            }
        }
    }

    fun refreshStatus() {
        sendCommand(AwolCommands.POWER_QUERY)
        sendCommand(AwolCommands.INPUT_QUERY)
        sendCommand(AwolCommands.SIGNAL_INFO_QUERY)
        sendCommand(AwolCommands.FAN_SPEED_QUERY)
        sendCommand(AwolCommands.TEMPERATURE_QUERY)
        sendCommand(AwolCommands.LED_STATUS_QUERY)
    }
}
```

- [ ] **Step 3: Build**

Run: `./gradlew compileDebugKotlin`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/data/ProjectorPrefs.kt app/src/main/java/com/mkonieczki/valerionremote/ui/ConnectionViewModel.kt
git commit -m "Add projector prefs and connection view model"
```

---

## Task 7: Discovery screen

Wires `MainActivity` directly to the discovery flow for the first time — this is the first task you can run and actually see something connect to the projector. The wiring here is intentionally provisional: Task 12 replaces it with the full 4-tab app once those tabs exist.

**Files:**
- Create: `app/src/main/java/com/mkonieczki/valerionremote/ui/DiscoveryScreen.kt`
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/MainActivity.kt`

**Interfaces:**
- Consumes: `ConnectionViewModel`, `ConnectionUiState` (Task 6).
- Produces: `@Composable fun DiscoveryScreen(viewModel: ConnectionViewModel, uiState: ConnectionUiState)`.

- [ ] **Step 1: Implement `DiscoveryScreen.kt`**

Create `app/src/main/java/com/mkonieczki/valerionremote/ui/DiscoveryScreen.kt`:

```kotlin
package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
fun DiscoveryScreen(viewModel: ConnectionViewModel, uiState: ConnectionUiState) {
    var manualIp by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Text("Find your Valerion projector", style = MaterialTheme.typography.headlineSmall)
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = { viewModel.search() }, enabled = uiState !is ConnectionUiState.Searching) {
            Text(if (uiState is ConnectionUiState.Searching) "Searching..." else "Search")
        }
        Spacer(modifier = Modifier.height(16.dp))

        // This Box owns all the leftover vertical space, so the manual-IP controls below
        // stay pinned and reachable no matter how many projectors answer the broadcast.
        // An unweighted LazyColumn here would expand to fill the column once the list got
        // long enough and squeeze the manual entry — the one fallback for when discovery
        // misbehaves — off the bottom, with no outer scroll to reach it.
        Box(modifier = Modifier.weight(1f)) {
            if (uiState is ConnectionUiState.Found) {
                Column {
                    Text("Found projectors", style = MaterialTheme.typography.titleMedium)
                    LazyColumn {
                        items(uiState.projectors) { projector ->
                            ListItem(
                                headlineContent = { Text(projector.ipAddress) },
                                modifier = Modifier.clickable { viewModel.connectTo(projector.ipAddress) }
                            )
                        }
                    }
                }
            }
        }

        Text("Or enter the projector's IP manually", style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(
            value = manualIp,
            onValueChange = { manualIp = it },
            label = { Text("Projector IP address") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = { viewModel.connectTo(manualIp) },
            enabled = manualIp.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Connect")
        }
    }
}
```

- [ ] **Step 2: Wire it into `MainActivity.kt`**

Replace the contents of `app/src/main/java/com/mkonieczki/valerionremote/MainActivity.kt` with:

```kotlin
package com.mkonieczki.valerionremote

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.mkonieczki.valerionremote.ui.ConnectionUiState
import com.mkonieczki.valerionremote.ui.ConnectionViewModel
import com.mkonieczki.valerionremote.ui.DiscoveryScreen
import com.mkonieczki.valerionremote.ui.theme.ValerionRemoteTheme

class MainActivity : ComponentActivity() {
    private val connectionViewModel: ConnectionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ValerionRemoteTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val uiState by connectionViewModel.uiState.collectAsState()
                    when (val state = uiState) {
                        is ConnectionUiState.Connected -> Text("Connected to ${state.ipAddress} — tabs come in a later task")
                        else -> DiscoveryScreen(connectionViewModel, uiState)
                    }
                }
            }
        }
    }
}
```

- [ ] **Step 3: Manual test against the real projector**

Run the app on your device. Tap **Search** with the projector powered on and on the same Wi-Fi network — expect it to appear in the list within a few seconds; tap it to connect, and expect the screen to change to "Connected to `<ip>`...". Kill and relaunch the app — expect it to skip straight to "Connected" using the cached IP (no need to search again). If discovery finds nothing, verify the "Or enter the projector's IP manually" fallback connects successfully using the projector's IP from its own network settings menu.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/ui/DiscoveryScreen.kt app/src/main/java/com/mkonieczki/valerionremote/MainActivity.kt
git commit -m "Add projector discovery screen"
```

---

## Task 8: Remote screen

**Files:**
- Create: `app/src/main/java/com/mkonieczki/valerionremote/ui/RemoteScreen.kt`

**Interfaces:**
- Consumes: `ConnectionViewModel.sendCommand` (Task 6), `AwolCommands` (Task 2).
- Produces: `@Composable fun RemoteScreen(viewModel: ConnectionViewModel)`.

- [ ] **Step 1: Implement `RemoteScreen.kt`**

Create `app/src/main/java/com/mkonieczki/valerionremote/ui/RemoteScreen.kt`:

```kotlin
package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.AwolCommands

@Composable
fun RemoteScreen(viewModel: ConnectionViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { viewModel.sendCommand(AwolCommands.POWER_ON) }, modifier = Modifier.weight(1f)) {
                Text("Power On")
            }
            OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.POWER_STANDBY) }, modifier = Modifier.weight(1f)) {
                Text("Standby")
            }
        }

        Text("Input", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                // "Home Screen", not "Home": the Navigate row below has its own Home button
                // (the remote's HOME key), and two identically-labelled buttons doing
                // different things on one screen is a trap.
                "Home Screen" to AwolCommands.INPUT_HOME,
                "HDMI 1" to AwolCommands.INPUT_HDMI1,
                "HDMI 2" to AwolCommands.INPUT_HDMI2,
                "HDMI 3" to AwolCommands.INPUT_HDMI3,
            ).forEach { (label, command) ->
                FilterChip(selected = false, onClick = { viewModel.sendCommand(command) }, label = { Text(label) })
            }
        }

        Text("Volume", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.VOLUME_DOWN) }, modifier = Modifier.weight(1f)) {
                Text("Vol −")
            }
            OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.VOLUME_UP) }, modifier = Modifier.weight(1f)) {
                Text("Vol +")
            }
        }
        // Mute and Unmute are separate buttons rather than one toggle: nothing queries the
        // projector's mute state, so a toggle would have to guess, and a guess that's wrong
        // leaves the user pressing a button that does the opposite of its label.
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 8.dp)
        ) {
            OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.MUTE_ON) }, modifier = Modifier.weight(1f)) {
                Text("Mute")
            }
            OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.MUTE_OFF) }, modifier = Modifier.weight(1f)) {
                Text("Unmute")
            }
        }

        Text("Navigate", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Button(onClick = { viewModel.sendCommand(AwolCommands.NAV_UP) }, modifier = Modifier.size(56.dp)) { Text("▲") }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { viewModel.sendCommand(AwolCommands.NAV_LEFT) }, modifier = Modifier.size(56.dp)) { Text("◀") }
                Button(onClick = { viewModel.sendCommand(AwolCommands.NAV_OK) }, modifier = Modifier.size(56.dp)) { Text("OK") }
                Button(onClick = { viewModel.sendCommand(AwolCommands.NAV_RIGHT) }, modifier = Modifier.size(56.dp)) { Text("▶") }
            }
            Button(onClick = { viewModel.sendCommand(AwolCommands.NAV_DOWN) }, modifier = Modifier.size(56.dp)) { Text("▼") }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
            listOf(
                "Return" to AwolCommands.NAV_RETURN,
                "Menu" to AwolCommands.NAV_MENU,
                "Settings" to AwolCommands.NAV_SETTINGS,
                "Home" to AwolCommands.NAV_HOME,
            ).forEach { (label, command) ->
                OutlinedButton(onClick = { viewModel.sendCommand(command) }) { Text(label) }
            }
        }
    }
}
```

- [ ] **Step 2: Build**

Run: `./gradlew compileDebugKotlin`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/ui/RemoteScreen.kt
git commit -m "Add Remote screen"
```

(Manual verification of this screen happens in Task 12, once it's wired into the app's navigation.)

---

## Task 9: Picture screen

**Files:**
- Create: `app/src/main/java/com/mkonieczki/valerionremote/ui/PictureScreen.kt`

**Interfaces:**
- Consumes: `ConnectionViewModel.sendCommand` (Task 6), `AwolCommand` / `AwolCommands.PICTURE_MODES_*` (Task 2).
- Produces: `@Composable fun PictureScreen(viewModel: ConnectionViewModel)`.

- [ ] **Step 1: Implement `PictureScreen.kt`**

Create `app/src/main/java/com/mkonieczki/valerionremote/ui/PictureScreen.kt`:

```kotlin
package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.AwolCommands

@Composable
fun PictureScreen(viewModel: ConnectionViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        PictureModeGroup("SDR", AwolCommands.PICTURE_MODES_SDR, viewModel)
        PictureModeGroup("HDR", AwolCommands.PICTURE_MODES_HDR, viewModel)
        PictureModeGroup("HDR10+", AwolCommands.PICTURE_MODES_HDR10_PLUS, viewModel)
        PictureModeGroup("Dolby Vision", AwolCommands.PICTURE_MODES_DOLBY_VISION, viewModel)
    }
}

@Composable
private fun PictureModeGroup(title: String, modes: List<AwolCommand>, viewModel: ConnectionViewModel) {
    Text(title, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        modes.forEach { command ->
            FilterChip(selected = false, onClick = { viewModel.sendCommand(command) }, label = { Text(command.label) })
        }
    }
}
```

- [ ] **Step 2: Build**

Run: `./gradlew compileDebugKotlin`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/ui/PictureScreen.kt
git commit -m "Add Picture screen"
```

---

## Task 10: Advanced screen

**Files:**
- Create: `app/src/main/java/com/mkonieczki/valerionremote/ui/AdvancedScreen.kt`

**Interfaces:**
- Consumes: `ConnectionViewModel.sendCommand` (Task 6), `AwolCommand` / `AwolCommands.laserLuminance` / `AwolCommands.ENHANCED_BLACK_LEVELS` / `AwolCommands.MOTION_ENHANCEMENTS` / `AwolCommands.GAMMA_OPTIONS` / `AwolCommands.DYNAMIC_TONE_MAPPING_OPTIONS` / `AwolCommands.COLOR_TEMPERATURE_OPTIONS` (Task 2).
- Produces: `@Composable fun AdvancedScreen(viewModel: ConnectionViewModel)`.

- [ ] **Step 1: Implement `AdvancedScreen.kt`**

Create `app/src/main/java/com/mkonieczki/valerionremote/ui/AdvancedScreen.kt`:

```kotlin
package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.AwolCommands

@Composable
fun AdvancedScreen(viewModel: ConnectionViewModel) {
    var luminance by remember { mutableFloatStateOf(5f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("Laser Luminance: ${luminance.toInt()}", style = MaterialTheme.typography.labelLarge)
        Slider(
            value = luminance,
            onValueChange = { luminance = it },
            onValueChangeFinished = { viewModel.sendCommand(AwolCommands.laserLuminance(luminance.toInt())) },
            valueRange = 0f..10f,
            steps = 9,
        )

        ChipGroup("Enhanced Black Level", AwolCommands.ENHANCED_BLACK_LEVELS, viewModel)
        ChipGroup("Motion Enhancement", AwolCommands.MOTION_ENHANCEMENTS, viewModel)
        ChipGroup("Gamma", AwolCommands.GAMMA_OPTIONS, viewModel)
        ChipGroup("Dynamic Tone Mapping", AwolCommands.DYNAMIC_TONE_MAPPING_OPTIONS, viewModel)
        ChipGroup("Color Temperature", AwolCommands.COLOR_TEMPERATURE_OPTIONS, viewModel)
    }
}

@Composable
private fun ChipGroup(title: String, options: List<AwolCommand>, viewModel: ConnectionViewModel) {
    Text(title, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { command ->
            FilterChip(selected = false, onClick = { viewModel.sendCommand(command) }, label = { Text(command.label) })
        }
    }
}
```

- [ ] **Step 2: Build**

Run: `./gradlew compileDebugKotlin`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/ui/AdvancedScreen.kt
git commit -m "Add Advanced screen"
```

---

## Task 11: Lens & Status screen

**Files:**
- Create: `app/src/main/java/com/mkonieczki/valerionremote/ui/LensStatusScreen.kt`

**Interfaces:**
- Consumes: `ConnectionViewModel.sendCommand` / `.refreshStatus` / `.statusValues` (Task 6), `AwolCommands.LENS_SHIFT_MENU` / `.ZOOM_MENU` / `.FOCUS_MENU` (Task 2).
- Produces: `@Composable fun LensStatusScreen(viewModel: ConnectionViewModel)`.

- [ ] **Step 1: Implement `LensStatusScreen.kt`**

Create `app/src/main/java/com/mkonieczki/valerionremote/ui/LensStatusScreen.kt`:

```kotlin
package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.AwolCommands
import kotlinx.coroutines.delay

// The projector answers status queries with unsolicited UDP replies and never signals
// "done", so there is nothing to await. Show the indicator briefly — long enough for
// replies to land and for the pull gesture to feel acknowledged — then clear it.
private const val REFRESH_INDICATOR_MS = 800L

private val STATUS_LABELS = linkedMapOf(
    "POWR" to "Power",
    "INPT" to "Input",
    "SINF" to "Signal",
    "FANS" to "Fan speed",
    "TEMP" to "Temperature",
    "LEDS" to "LED status",
)

private fun friendlyValue(code: String, raw: String): String = when (code) {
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
    else -> raw
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LensStatusScreen(viewModel: ConnectionViewModel) {
    val statusValues by viewModel.statusValues.collectAsState()
    var isRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.refreshStatus() }

    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            delay(REFRESH_INDICATOR_MS)
            isRefreshing = false
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            viewModel.refreshStatus()
            isRefreshing = true
        },
        modifier = Modifier.fillMaxSize()
    ) {
        // Scrollable like the other three screens: the lens buttons, the explanatory line and
        // the six-row status card together overflow a short screen in landscape or at large
        // accessibility font sizes, and without this there is no way to reach the rest.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text("Lens", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(bottom = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.LENS_SHIFT_MENU) }, modifier = Modifier.weight(1f)) {
                    Text("Lens Shift")
                }
                OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.ZOOM_MENU) }, modifier = Modifier.weight(1f)) {
                    Text("Zoom")
                }
                OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.FOCUS_MENU) }, modifier = Modifier.weight(1f)) {
                    Text("Focus")
                }
            }
            Text(
                "Opens the projector's on-screen menu — adjust with the D-pad on the Remote tab.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp)
            )

            Text("Status", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp))
            Card {
                Column(modifier = Modifier.padding(16.dp)) {
                    STATUS_LABELS.forEach { (code, label) ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                statusValues[code]?.let { friendlyValue(code, it) } ?: "—",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }
}
```

- [ ] **Step 2: Build**

Run: `./gradlew compileDebugKotlin`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/ui/LensStatusScreen.kt
git commit -m "Add Lens & Status screen"
```

---

## Task 12: Adaptive navigation, nav icons, and final wiring

This is the integration task: it adds the 4-tab adaptive scaffold, custom nav icons, error snackbar, and rewires `MainActivity` to the real app instead of Task 7's provisional discovery-only screen.

**Files:**
- Create: `app/src/main/java/com/mkonieczki/valerionremote/ui/NavIcons.kt`
- Create: `app/src/main/java/com/mkonieczki/valerionremote/ui/MainTabsScaffold.kt`
- Create: `app/src/main/java/com/mkonieczki/valerionremote/ui/AppRoot.kt`
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/MainActivity.kt`

**Interfaces:**
- Consumes: `ConnectionViewModel`, `ConnectionUiState` (Task 6), `DiscoveryScreen` (Task 7), `RemoteScreen` (Task 8), `PictureScreen` (Task 9), `AdvancedScreen` (Task 10), `LensStatusScreen` (Task 11).
- Produces: `@Composable fun AppRoot(viewModel: ConnectionViewModel)` — the single entry point `MainActivity` now calls.

- [ ] **Step 1: Implement custom nav icons**

No extra icon library needed — these are drawn directly with Compose `Canvas`, matching the shapes reviewed in the design mockups.

Create `app/src/main/java/com/mkonieczki/valerionremote/ui/NavIcons.kt`:

```kotlin
package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RemoteIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(22.dp)) {
        val stroke = Stroke(width = size.minDimension * 0.09f)
        drawRoundRect(
            color = tint,
            topLeft = Offset(size.width * 0.28f, size.height * 0.05f),
            size = Size(size.width * 0.44f, size.height * 0.9f),
            cornerRadius = CornerRadius(size.width * 0.12f),
            style = stroke
        )
        drawCircle(color = tint, radius = size.minDimension * 0.06f, center = Offset(size.width * 0.5f, size.height * 0.28f))
        drawLine(
            color = tint,
            start = Offset(size.width * 0.42f, size.height * 0.78f),
            end = Offset(size.width * 0.58f, size.height * 0.78f),
            strokeWidth = size.minDimension * 0.09f
        )
    }
}

@Composable
fun PictureIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(22.dp)) {
        val stroke = Stroke(width = size.minDimension * 0.09f)
        drawCircle(color = tint, radius = size.minDimension * 0.42f, style = stroke)
        val dotRadius = size.minDimension * 0.06f
        listOf(0.5f to 0.22f, 0.75f to 0.42f, 0.65f to 0.68f, 0.35f to 0.68f, 0.25f to 0.42f).forEach { (fx, fy) ->
            drawCircle(color = tint, radius = dotRadius, center = Offset(size.width * fx, size.height * fy))
        }
    }
}

@Composable
fun AdvancedIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(22.dp)) {
        drawCircle(color = tint, radius = size.minDimension * 0.16f, style = Stroke(width = size.minDimension * 0.09f))
        val center = Offset(size.width * 0.5f, size.height * 0.5f)
        val outerRadius = size.minDimension * 0.44f
        val innerRadius = size.minDimension * 0.34f
        for (i in 0 until 8) {
            val angle = (i * 45.0) * (Math.PI / 180.0)
            val start = Offset(
                center.x + (innerRadius * cos(angle)).toFloat(),
                center.y + (innerRadius * sin(angle)).toFloat()
            )
            val end = Offset(
                center.x + (outerRadius * cos(angle)).toFloat(),
                center.y + (outerRadius * sin(angle)).toFloat()
            )
            drawLine(color = tint, start = start, end = end, strokeWidth = size.minDimension * 0.09f)
        }
    }
}

@Composable
fun LensStatusIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(22.dp)) {
        val center = Offset(size.width * 0.42f, size.height * 0.42f)
        drawCircle(color = tint, radius = size.minDimension * 0.3f, center = center, style = Stroke(width = size.minDimension * 0.09f))
        drawLine(
            color = tint,
            start = Offset(size.width * 0.64f, size.height * 0.64f),
            end = Offset(size.width * 0.88f, size.height * 0.88f),
            strokeWidth = size.minDimension * 0.1f
        )
    }
}
```

- [ ] **Step 2: Implement the adaptive tab scaffold**

Create `app/src/main/java/com/mkonieczki/valerionremote/ui/MainTabsScaffold.kt`:

```kotlin
package com.mkonieczki.valerionremote.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

enum class AppTab(val label: String) {
    Remote("Remote"),
    Picture("Picture"),
    Advanced("Advanced"),
    LensStatus("Lens & Status"),
}

@Composable
fun MainTabsScaffold(viewModel: ConnectionViewModel) {
    // rememberSaveable, not remember: folding or unfolding the device is a configuration
    // change that recreates the activity, and plain remember would drop the user back to
    // the Remote tab on every fold — during the exact interaction this app is built for.
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.Remote) }
    // Read the theme colours out here, not inside navigationSuiteItems. That lambda has a
    // plain NavigationSuiteScope receiver and is NOT a composable context, so reading
    // MaterialTheme.colorScheme inside it is a compile error; only item()'s own icon and
    // label parameters are composable-typed lambdas.
    val selectedTint = MaterialTheme.colorScheme.primary
    val unselectedTint = MaterialTheme.colorScheme.onSurfaceVariant

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            AppTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val tint = if (selected) selectedTint else unselectedTint
                item(
                    selected = selected,
                    onClick = { selectedTab = tab },
                    icon = {
                        when (tab) {
                            AppTab.Remote -> RemoteIcon(tint)
                            AppTab.Picture -> PictureIcon(tint)
                            AppTab.Advanced -> AdvancedIcon(tint)
                            AppTab.LensStatus -> LensStatusIcon(tint)
                        }
                    },
                    label = { Text(tab.label) },
                )
            }
        }
    ) {
        when (selectedTab) {
            AppTab.Remote -> RemoteScreen(viewModel)
            AppTab.Picture -> PictureScreen(viewModel)
            AppTab.Advanced -> AdvancedScreen(viewModel)
            AppTab.LensStatus -> LensStatusScreen(viewModel)
        }
    }
}
```

- [ ] **Step 3: Implement `AppRoot` with error snackbar wiring**

Create `app/src/main/java/com/mkonieczki/valerionremote/ui/AppRoot.kt`:

```kotlin
package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

@Composable
fun AppRoot(viewModel: ConnectionViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.errorEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (uiState) {
            is ConnectionUiState.Connected -> MainTabsScaffold(viewModel)
            else -> DiscoveryScreen(viewModel, uiState)
        }
        SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    }
}
```

- [ ] **Step 4: Rewire `MainActivity.kt` to the real app**

Replace the contents of `app/src/main/java/com/mkonieczki/valerionremote/MainActivity.kt` with:

```kotlin
package com.mkonieczki.valerionremote

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.mkonieczki.valerionremote.ui.AppRoot
import com.mkonieczki.valerionremote.ui.ConnectionViewModel
import com.mkonieczki.valerionremote.ui.theme.ValerionRemoteTheme

class MainActivity : ComponentActivity() {
    private val connectionViewModel: ConnectionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ValerionRemoteTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppRoot(connectionViewModel)
                }
            }
        }
    }
}
```

- [ ] **Step 5: Build**

Run: `./gradlew compileDebugKotlin`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 6: Manual end-to-end test against the real projector**

Run the app, connect to the projector (via search or cached IP), and confirm:
- The 4 tabs appear at the bottom, each with its own icon, and switching between them shows the right screen.
- **Remote:** Power On/Standby, each input button, Vol +/−/Mute, and every D-pad direction all produce a visible reaction on the projector.
- **Picture:** tapping a mode in each of the 4 groups (SDR/HDR/HDR10+/Dolby Vision) changes the projector's picture mode.
- **Advanced:** the laser luminance slider and each chip group change the corresponding projector setting.
- **Lens & Status:** Lens Shift/Zoom/Focus open their respective menus on the projector; the status card populates with real values within a couple seconds of opening the tab, and pull-to-refresh updates it again.
- Force an error (e.g. send a command while briefly toggling Wi-Fi off) and confirm a snackbar with a readable message appears instead of the app silently failing.
- **Foldable check:** if you have a Galaxy Fold (or the Android Studio Fold emulator profile), unfold it while the app is open and confirm the bottom nav switches to a left-side rail live, without restarting the app; fold it back and confirm it switches back.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/ui/NavIcons.kt app/src/main/java/com/mkonieczki/valerionremote/ui/MainTabsScaffold.kt app/src/main/java/com/mkonieczki/valerionremote/ui/AppRoot.kt app/src/main/java/com/mkonieczki/valerionremote/MainActivity.kt
git commit -m "Wire up adaptive 4-tab navigation and finish app integration"
```
