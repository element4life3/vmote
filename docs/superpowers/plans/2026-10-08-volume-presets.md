# Volume Presets Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** An opt-in Settings option that adds a LEVEL rocker to the Remote tab, stepping the projector's built-in-speaker volume through up to five owner-chosen levels; plus Motion in place of Picture in the unfolded Remote's top display.

**Architecture:** Pure rules (parse the five boxes, store/restore, choose the next level) live in a new `net/VolumePresets.kt` with unit tests. `ProjectorPrefs` stores two values; `ConnectionViewModel` exposes them and sends `%3VOLM n`. The UI adds a Settings box, an edit drawer built on the existing `SetupSheet`, and a `LevelRocker` component placed on the Remote tab only while the option is on.

**Tech Stack:** Kotlin, Jetpack Compose (Material 3), DataStore Preferences, JUnit 4. Build with Android Studio's JDK: `export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"`.

**Spec:** `docs/superpowers/specs/2026-10-08-volume-presets-design.md`

## Global Constraints

- Defaults: levels **5, 10, 15, 20, 25**; at most **5** levels; each level a whole number **1–100**; the option is **off by default**.
- Exact copy (US English, no "colour"):
  - Settings switch: "Preset levels"; box title "Volume presets"; button "Edit levels".
  - Off note: "Adds a LEVEL key to the Remote tab that jumps between set volume levels. Only for the projector's built-in speakers. With a receiver connected it only turns the receiver down."
  - On note: "For the projector's built-in speakers only."
  - Drawer title "Volume levels"; line "Up to 5 levels, from 1 to 100. Leave a box empty to use fewer."
  - Drawer warning: "Over 30 is fairly loud on the built-in speakers. 90–100 could potentially damage them over time."
  - Drawer note: "For the projector's built-in speakers only. With a receiver connected, levels only turn the receiver down."
  - Errors: "10 is already used" (the repeated number), "Add at least one level", "Levels go from 1 to 100".
  - Ends: "Already at the highest level", "Already at the lowest level".
- No hold-to-repeat on LEVEL. VOL rocker, Sound key and phone volume buttons unchanged.
- Never install on or uninstall from the user's phone (`RFCX70GHXBB`). Build with `./gradlew assembleDebug`; install only on emulators with `adb -s emulator-5556 install -r app/build/outputs/apk/debug/app-debug.apk`.
- `PollWhileVisible` needs stable top-level query lists; every list starts with `AwolCommands.POWER_QUERY`.

## Review Focus

- Volume reading missing or stale (just connected, reply dropped): ▲/▼ go to the lowest level, never a higher one — pinned in Task 1 (`no reading goes to the lowest level whichever key`).
- Stored levels text corrupt or hand-edited (`"abc"`, `"0,200,5,5"`, more than five): falls back to valid, sorted, de-duplicated levels or the defaults, never crashes — pinned in Task 1 (`decode cleans up bad stored text`).
- Leading zeros or spaces typed in a box (`" 05"`): read as 5, and duplicates of it caught — pinned in Task 1 (`leading zeros and spaces count as the same number`).
- Volume reading above the top level or below the bottom one (e.g. 40 with levels up to 25, or 2 with lowest 5): ▲ says highest, ▼ goes down to 25; ▼ says lowest, ▲ goes to 5 — pinned in Task 1 (`readings outside the levels`).
- Switching the option off while the projector is on: LEVEL disappears and the Remote stops reading the volume — pinned in Task 5 (`the volume is only read while presets are on`) and checked on the emulator in Task 6.

---

## File Structure

- Create `app/src/main/java/com/mkonieczki/valerionremote/net/VolumePresets.kt` — pure rules and copy constants.
- Create `app/src/test/java/com/mkonieczki/valerionremote/net/VolumePresetsTest.kt`.
- Modify `app/src/main/java/com/mkonieczki/valerionremote/data/ProjectorPrefs.kt` — two preferences.
- Modify `app/src/main/java/com/mkonieczki/valerionremote/ui/ConnectionViewModel.kt` — preset state, save, step.
- Modify `app/src/main/java/com/mkonieczki/valerionremote/ui/StatusText.kt` — Motion wording.
- Modify `app/src/test/java/com/mkonieczki/valerionremote/ui/StatusTextRowTest.kt` — Motion wording test.
- Create `app/src/main/java/com/mkonieczki/valerionremote/ui/VolumePresetsSheet.kt` — Settings box and edit drawer.
- Modify `app/src/main/java/com/mkonieczki/valerionremote/ui/SetupSheets.kt` — make `ErrorText` and `SheetKeys` internal.
- Modify `app/src/main/java/com/mkonieczki/valerionremote/ui/SettingsScreen.kt` — place the box.
- Modify `app/src/main/java/com/mkonieczki/valerionremote/ui/components/Rocker.kt` — `LevelRocker`.
- Modify `app/src/main/java/com/mkonieczki/valerionremote/ui/RemoteScreen.kt` — queries, LEVEL in both layouts, Motion cell, compact sizing.
- Modify `app/src/test/java/com/mkonieczki/valerionremote/ui/TabQueriesTest.kt` and `CompactLayoutFitTest.kt`.

---

### Task 1: Preset rules (pure)

**Files:**
- Create: `app/src/main/java/com/mkonieczki/valerionremote/net/VolumePresets.kt`
- Test: `app/src/test/java/com/mkonieczki/valerionremote/net/VolumePresetsTest.kt`

**Interfaces:**
- Produces:
  - `val DEFAULT_VOLUME_PRESETS: List<Int>`; `const val MAX_VOLUME_PRESETS: Int`
  - `sealed interface PresetInput { data class Valid(val levels: List<Int>); data class Invalid(val message: String, val badBox: Int?) }`
  - `fun parsePresetBoxes(boxes: List<String>): PresetInput`
  - `fun encodePresets(levels: List<Int>): String`; `fun decodePresets(text: String?): List<Int>`
  - `sealed interface LevelStep { data class Send(val level: Int); data object AtTop; data object AtBottom }`
  - `fun stepLevel(levels: List<Int>, current: Int?, up: Boolean): LevelStep`
  - `const val HIGHEST_LEVEL_MESSAGE`, `const val LOWEST_LEVEL_MESSAGE`

- [ ] **Step 1: Write the failing tests**

```kotlin
package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Test

class VolumePresetsTest {
    @Test
    fun `defaults are five levels from 5 to 25`() {
        assertEquals(listOf(5, 10, 15, 20, 25), DEFAULT_VOLUME_PRESETS)
        assertEquals(5, MAX_VOLUME_PRESETS)
    }

    @Test
    fun `empty boxes are skipped wherever they are`() {
        assertEquals(PresetInput.Valid(listOf(5, 15, 30)), parsePresetBoxes(listOf("5", "", "15", " ", "30")))
        assertEquals(PresetInput.Valid(listOf(20)), parsePresetBoxes(listOf("", "", "", "", "20")))
    }

    @Test
    fun `levels are sorted low to high`() {
        assertEquals(PresetInput.Valid(listOf(5, 10, 40)), parsePresetBoxes(listOf("40", "5", "", "10", "")))
    }

    @Test
    fun `a repeated number is refused, pointing at the second box`() {
        assertEquals(PresetInput.Invalid("10 is already used", badBox = 2), parsePresetBoxes(listOf("5", "10", "10", "", "")))
    }

    @Test
    fun `leading zeros and spaces count as the same number`() {
        assertEquals(PresetInput.Valid(listOf(5, 10)), parsePresetBoxes(listOf(" 05", "10", "", "", "")))
        assertEquals(PresetInput.Invalid("5 is already used", badBox = 1), parsePresetBoxes(listOf("5", "005", "", "", "")))
    }

    @Test
    fun `all boxes empty needs at least one level`() {
        assertEquals(PresetInput.Invalid("Add at least one level", badBox = null), parsePresetBoxes(listOf("", "", "", "", "")))
    }

    @Test
    fun `levels outside 1 to 100 are refused`() {
        assertEquals(PresetInput.Invalid("Levels go from 1 to 100", badBox = 0), parsePresetBoxes(listOf("0", "10", "", "", "")))
        assertEquals(PresetInput.Invalid("Levels go from 1 to 100", badBox = 3), parsePresetBoxes(listOf("5", "10", "15", "101", "")))
        assertEquals(PresetInput.Valid(listOf(1, 100)), parsePresetBoxes(listOf("100", "1", "", "", "")))
    }

    @Test
    fun `encode and decode round-trip`() {
        assertEquals("5,10,15,20,25", encodePresets(DEFAULT_VOLUME_PRESETS))
        assertEquals(listOf(5, 15, 30), decodePresets("5,15,30"))
    }

    @Test
    fun `decode cleans up bad stored text`() {
        assertEquals(DEFAULT_VOLUME_PRESETS, decodePresets(null))
        assertEquals(DEFAULT_VOLUME_PRESETS, decodePresets(""))
        assertEquals(DEFAULT_VOLUME_PRESETS, decodePresets("abc"))
        assertEquals(listOf(5), decodePresets("0,200,5,5"))
        assertEquals(listOf(1, 2, 3, 4, 5), decodePresets("6,5,4,3,2,1"))
    }

    private val levels = listOf(5, 10, 15, 20, 25)

    @Test
    fun `up and down go to the next level`() {
        assertEquals(LevelStep.Send(15), stepLevel(levels, current = 10, up = true))
        assertEquals(LevelStep.Send(5), stepLevel(levels, current = 10, up = false))
    }

    @Test
    fun `between levels up and down go to the neighbors`() {
        assertEquals(LevelStep.Send(15), stepLevel(levels, current = 12, up = true))
        assertEquals(LevelStep.Send(10), stepLevel(levels, current = 12, up = false))
    }

    @Test
    fun `at the ends nothing is sent`() {
        assertEquals(LevelStep.AtTop, stepLevel(levels, current = 25, up = true))
        assertEquals(LevelStep.AtBottom, stepLevel(levels, current = 5, up = false))
    }

    @Test
    fun `readings outside the levels`() {
        assertEquals(LevelStep.AtTop, stepLevel(levels, current = 40, up = true))
        assertEquals(LevelStep.Send(25), stepLevel(levels, current = 40, up = false))
        assertEquals(LevelStep.AtBottom, stepLevel(levels, current = 2, up = false))
        assertEquals(LevelStep.Send(5), stepLevel(levels, current = 2, up = true))
    }

    @Test
    fun `no reading goes to the lowest level whichever key`() {
        assertEquals(LevelStep.Send(5), stepLevel(levels, current = null, up = true))
        assertEquals(LevelStep.Send(5), stepLevel(levels, current = null, up = false))
    }

    @Test
    fun `a single level`() {
        assertEquals(LevelStep.Send(20), stepLevel(listOf(20), current = 3, up = true))
        assertEquals(LevelStep.AtTop, stepLevel(listOf(20), current = 20, up = true))
        assertEquals(LevelStep.AtBottom, stepLevel(listOf(20), current = 20, up = false))
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `./gradlew -q testDebugUnitTest --tests '*VolumePresetsTest'`
Expected: compile errors, "Unresolved reference 'parsePresetBoxes'" etc.

- [ ] **Step 3: Write the implementation**

```kotlin
package com.mkonieczki.valerionremote.net

// Volume presets for the projector's built-in speakers (see the 2026-10-08 volume presets spec).
// Measured on a VisionMaster Max: with the speakers, %3VOLM n sets the volume to n and %3VOLM ?
// reads it back; with audio going to a receiver, %3VOLM n only steps the receiver down. VMote can't
// tell the two apart, so presets are an opt-in setting for speaker owners.

val DEFAULT_VOLUME_PRESETS = listOf(5, 10, 15, 20, 25)
const val MAX_VOLUME_PRESETS = 5
private val LEVEL_RANGE = 1..100

const val HIGHEST_LEVEL_MESSAGE = "Already at the highest level"
const val LOWEST_LEVEL_MESSAGE = "Already at the lowest level"

/** The edit drawer's five boxes read as levels, or the first problem and which box (0-4) has it. */
sealed interface PresetInput {
    data class Valid(val levels: List<Int>) : PresetInput
    data class Invalid(val message: String, val badBox: Int?) : PresetInput
}

/** Reads the boxes: empty ones skipped wherever they are, then sorted low to high. */
fun parsePresetBoxes(boxes: List<String>): PresetInput {
    val seen = mutableSetOf<Int>()
    for ((index, box) in boxes.withIndex()) {
        val text = box.trim()
        if (text.isEmpty()) continue
        val level = text.toIntOrNull()
        if (level == null || level !in LEVEL_RANGE) return PresetInput.Invalid("Levels go from 1 to 100", index)
        if (!seen.add(level)) return PresetInput.Invalid("$level is already used", index)
    }
    if (seen.isEmpty()) return PresetInput.Invalid("Add at least one level", null)
    return PresetInput.Valid(seen.sorted())
}

fun encodePresets(levels: List<Int>): String = levels.joinToString(",")

/** The stored levels, cleaned up (in range, no repeats, sorted, at most five); the defaults if none survive. */
fun decodePresets(text: String?): List<Int> {
    val levels = text.orEmpty().split(",")
        .mapNotNull { it.trim().toIntOrNull() }
        .filter { it in LEVEL_RANGE }
        .distinct()
        .sorted()
        .take(MAX_VOLUME_PRESETS)
    return levels.ifEmpty { DEFAULT_VOLUME_PRESETS }
}

/** What a LEVEL press does. */
sealed interface LevelStep {
    data class Send(val level: Int) : LevelStep
    data object AtTop : LevelStep
    data object AtBottom : LevelStep
}

/**
 * The level for ▲ ([up]) or ▼ from [current] (the projector's reading), given [levels] sorted and
 * non-empty. With no reading, either key goes to the lowest level, the quietest choice.
 */
fun stepLevel(levels: List<Int>, current: Int?, up: Boolean): LevelStep {
    if (current == null) return LevelStep.Send(levels.first())
    return if (up) {
        levels.firstOrNull { it > current }?.let { LevelStep.Send(it) } ?: LevelStep.AtTop
    } else {
        levels.lastOrNull { it < current }?.let { LevelStep.Send(it) } ?: LevelStep.AtBottom
    }
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `./gradlew -q testDebugUnitTest --tests '*VolumePresetsTest'`
Expected: no output (pass). Confirm: `grep -o 'tests="[0-9]*" skipped="0" failures="0"' app/build/test-results/testDebugUnitTest/TEST-com.mkonieczki.valerionremote.net.VolumePresetsTest.xml` prints `tests="15" ... failures="0"`.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/net/VolumePresets.kt app/src/test/java/com/mkonieczki/valerionremote/net/VolumePresetsTest.kt
git commit -m "Volume presets: rules for the five boxes, storage text and LEVEL steps"
```

---

### Task 2: Store the option and send levels

**Files:**
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/data/ProjectorPrefs.kt`
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/ConnectionViewModel.kt`

**Interfaces:**
- Consumes: `decodePresets`, `encodePresets`, `stepLevel`, `LevelStep`, `HIGHEST_LEVEL_MESSAGE`, `LOWEST_LEVEL_MESSAGE` (Task 1); `AwolCommands.volumeSet(level: Int)` (exists).
- Produces on `ConnectionViewModel`:
  - `val volumePresetsEnabled: StateFlow<Boolean>`
  - `val volumePresetLevels: StateFlow<List<Int>>`
  - `fun setVolumePresetsEnabled(enabled: Boolean)`
  - `fun saveVolumePresetLevels(levels: List<Int>)`
  - `fun stepVolumeLevel(up: Boolean, current: Int?): Int?` — the level sent, or null if nothing was sent.

- [ ] **Step 1: Add the preferences** — in `ProjectorPrefs.kt`, next to the other keys add:

```kotlin
private val VOLUME_PRESETS_ENABLED_KEY = booleanPreferencesKey("volume_presets_enabled")
private val VOLUME_PRESET_LEVELS_KEY = stringPreferencesKey("volume_preset_levels")
```

and at the end of the class, after `saveThemeName`:

```kotlin
    // Volume presets (app-wide, not per projector): off by default; levels as "5,10,15" (see decodePresets).
    val savedVolumePresetsEnabled: Flow<Boolean> =
        context.projectorDataStore.data.map { it[VOLUME_PRESETS_ENABLED_KEY] ?: false }

    suspend fun saveVolumePresetsEnabled(enabled: Boolean) {
        context.projectorDataStore.edit { it[VOLUME_PRESETS_ENABLED_KEY] = enabled }
    }

    val savedVolumePresetLevels: Flow<String?> = context.projectorDataStore.data.map { it[VOLUME_PRESET_LEVELS_KEY] }

    suspend fun saveVolumePresetLevels(text: String) {
        context.projectorDataStore.edit { it[VOLUME_PRESET_LEVELS_KEY] = text }
    }
```

- [ ] **Step 2: Add the state and load it** — in `ConnectionViewModel.kt`, after the `appTheme` state (line ~132):

```kotlin
    // Volume presets for the projector's built-in speakers (see VolumePresets.kt).
    private val _volumePresetsEnabled = MutableStateFlow(false)
    val volumePresetsEnabled: StateFlow<Boolean> = _volumePresetsEnabled.asStateFlow()
    private val _volumePresetLevels = MutableStateFlow(DEFAULT_VOLUME_PRESETS)
    val volumePresetLevels: StateFlow<List<Int>> = _volumePresetLevels.asStateFlow()
```

In `init`, right after the theme-loading `viewModelScope.launch { ... }` block, add:

```kotlin
        viewModelScope.launch {
            // Same corrupt-prefs fallback as the theme: unreadable means off, with the default levels.
            _volumePresetsEnabled.value = prefs.savedVolumePresetsEnabled.catch { emit(false) }.first()
            _volumePresetLevels.value = decodePresets(prefs.savedVolumePresetLevels.catch { emit(null) }.first())
        }
```

Imports to add: `com.mkonieczki.valerionremote.net.DEFAULT_VOLUME_PRESETS`, `decodePresets`, `encodePresets`, `stepLevel`, `LevelStep`, `HIGHEST_LEVEL_MESSAGE`, `LOWEST_LEVEL_MESSAGE`.

- [ ] **Step 3: Add save and step** — after `selectTheme(...)`:

```kotlin
    fun setVolumePresetsEnabled(enabled: Boolean) {
        _volumePresetsEnabled.value = enabled
        viewModelScope.launch {
            try {
                prefs.saveVolumePresetsEnabled(enabled)
            } catch (e: IOException) {
                showMessage("Couldn't save the volume presets")
            }
        }
    }

    /** [levels] already checked by parsePresetBoxes: in range, no repeats, sorted. */
    fun saveVolumePresetLevels(levels: List<Int>) {
        _volumePresetLevels.value = levels
        viewModelScope.launch {
            try {
                prefs.saveVolumePresetLevels(encodePresets(levels))
            } catch (e: IOException) {
                showMessage("Couldn't save the volume presets")
            }
        }
    }

    /**
     * A LEVEL press: sends the next preset above ([up]) or below the projector's volume [current]
     * (null with no reading), or says it's already at that end. The level sent, or null if nothing was.
     */
    fun stepVolumeLevel(up: Boolean, current: Int?): Int? {
        if (holdBackPress()) return null
        return when (val step = stepLevel(_volumePresetLevels.value, current, up)) {
            is LevelStep.Send -> step.level.takeIf { sendSetting(AwolCommands.volumeSet(it)) }
            LevelStep.AtTop -> { showMessage(HIGHEST_LEVEL_MESSAGE); null }
            LevelStep.AtBottom -> { showMessage(LOWEST_LEVEL_MESSAGE); null }
        }
    }
```

(`sendSetting` reads `%3VOLM ?` straight back after the set, so the reading updates at once.)

- [ ] **Step 4: Build and run all tests**

Run: `./gradlew -q testDebugUnitTest assembleDebug 2>&1 | grep -E "^e:|^w:|FAIL"`
Expected: no output.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/data/ProjectorPrefs.kt app/src/main/java/com/mkonieczki/valerionremote/ui/ConnectionViewModel.kt
git commit -m "Volume presets: save the option and levels, send the next level"
```

---

### Task 3: Motion instead of Picture in the unfolded top display

**Files:**
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/StatusText.kt`
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/RemoteScreen.kt` (the `DisplayCells` call in `WideRemoteLayout`, and `UnfoldedRemoteQueries`)
- Test: `app/src/test/java/com/mkonieczki/valerionremote/ui/StatusTextRowTest.kt`

**Interfaces:**
- Produces: `friendlyValue("MOTN", raw)` returns the motion label ("2" → "Film"); `UnfoldedRemoteQueries` includes `AwolCommands.MOTION_ENHANCEMENT_QUERY`.

- [ ] **Step 1: Write the failing test** — add to `StatusTextRowTest`:

```kotlin
    @Test
    fun `motion reads as its setting's name`() {
        assertEquals("Off", mapOf("MOTN" to "0").shown("MOTN"))
        assertEquals("Film", mapOf("MOTN" to "2").shown("MOTN"))
        assertEquals("Smooth", mapOf("MOTN" to "5").shown("MOTN"))
        // A value outside the sheet's list is shown as it came.
        assertEquals("9", mapOf("MOTN" to "9").shown("MOTN"))
    }
```

- [ ] **Step 2: Run it to verify it fails**

Run: `./gradlew -q testDebugUnitTest --tests '*StatusTextRowTest'`
Expected: FAIL, `expected:<Off> but was:<0>`.

- [ ] **Step 3: Implement** — in `friendlyValue`, before `else -> raw`:

```kotlin
    "MOTN" -> AwolCommands.MOTION_ENHANCEMENTS.firstOrNull { it.parameter == raw }?.label ?: raw
```

(imports: `com.mkonieczki.valerionremote.net.AwolCommands`, `com.mkonieczki.valerionremote.net.parameter`). In `RemoteScreen.kt`, in `WideRemoteLayout`, replace the Picture cell:

```kotlin
                DisplayItem("Picture", readings.shown("PICT"), weight = 1.2f),
```

with

```kotlin
                // Picture is already on the picture-mode panel below.
                DisplayItem("Motion", readings.shown("MOTN"), weight = 1.2f),
```

and add `AwolCommands.MOTION_ENHANCEMENT_QUERY,` to `UnfoldedRemoteQueries` after `AwolCommands.ENHANCED_BLACK_LEVEL_QUERY,`.

- [ ] **Step 4: Run all tests**

Run: `./gradlew -q testDebugUnitTest 2>&1 | grep -E "^e:|FAIL"`
Expected: no output.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/ui/StatusText.kt app/src/main/java/com/mkonieczki/valerionremote/ui/RemoteScreen.kt app/src/test/java/com/mkonieczki/valerionremote/ui/StatusTextRowTest.kt
git commit -m "Unfolded Remote: Motion replaces Picture in the top display"
```

---

### Task 4: Settings box and edit drawer

**Files:**
- Create: `app/src/main/java/com/mkonieczki/valerionremote/ui/VolumePresetsSheet.kt`
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/SetupSheets.kt` (`private fun ErrorText` → `internal fun ErrorText`; `private fun SheetKeys` → `internal fun SheetKeys`)
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/SettingsScreen.kt`

**Interfaces:**
- Consumes: `parsePresetBoxes`, `PresetInput`, `MAX_VOLUME_PRESETS` (Task 1); `volumePresetsEnabled`, `volumePresetLevels`, `setVolumePresetsEnabled`, `saveVolumePresetLevels` (Task 2); existing `RecessedPanel`, `SetupSheet`, `SheetHeading`, `RecessedTextField`, `RubberKey`, `KeyIcons.Warning`.
- Produces: `@Composable fun VolumePresetsPanel(viewModel: ConnectionViewModel, modifier: Modifier = Modifier)`.

- [ ] **Step 1: Write the panel and drawer** — `VolumePresetsSheet.kt`:

```kotlin
package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.MAX_VOLUME_PRESETS
import com.mkonieczki.valerionremote.net.PresetInput
import com.mkonieczki.valerionremote.net.parsePresetBoxes
import com.mkonieczki.valerionremote.ui.components.KeyIcons
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.components.RecessedTextField
import com.mkonieczki.valerionremote.ui.components.RubberKey
import com.mkonieczki.valerionremote.ui.theme.VMote

private const val OFF_NOTE = "Adds a LEVEL key to the Remote tab that jumps between set volume levels. " +
    "Only for the projector's built-in speakers. With a receiver connected it only turns the receiver down."
private const val ON_NOTE = "For the projector's built-in speakers only."
private const val LOUDNESS_WARNING =
    "Over 30 is fairly loud on the built-in speakers. 90–100 could potentially damage them over time."
private const val RECEIVER_NOTE =
    "For the projector's built-in speakers only. With a receiver connected, levels only turn the receiver down."

/** The Settings tab's Volume presets box: the switch and, while on, the levels and Edit levels. */
@Composable
fun VolumePresetsPanel(viewModel: ConnectionViewModel, modifier: Modifier = Modifier) {
    val colors = VMote.colors
    val enabled by viewModel.volumePresetsEnabled.collectAsState()
    val levels by viewModel.volumePresetLevels.collectAsState()
    var editing by rememberSaveable { mutableStateOf(false) }
    if (editing) {
        VolumePresetsSheet(
            levels = levels,
            onSave = { viewModel.saveVolumePresetLevels(it); editing = false },
            onDismiss = { editing = false },
        )
    }
    RecessedPanel(modifier = modifier, label = "Volume presets") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Preset levels", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(
                    checked = enabled,
                    onCheckedChange = viewModel::setVolumePresetsEnabled,
                    colors = SwitchDefaults.colors(checkedTrackColor = colors.accent),
                )
            }
            if (enabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    levels.forEach { level ->
                        Text(
                            "$level",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.accent,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.recessWell)
                                .padding(vertical = 8.dp),
                        )
                    }
                    // Keep chips the same width whatever the count.
                    repeat(MAX_VOLUME_PRESETS - levels.size) { Spacer(Modifier.weight(1f)) }
                }
                RubberKey(
                    onClick = { editing = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("Edit levels", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
            }
            Text(if (enabled) ON_NOTE else OFF_NOTE, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

/** Five number boxes; Save only while parsePresetBoxes accepts them. Swipe, back or Cancel discards. */
@Composable
private fun VolumePresetsSheet(levels: List<Int>, onSave: (List<Int>) -> Unit, onDismiss: () -> Unit) {
    val colors = VMote.colors
    var boxes by rememberSaveable {
        mutableStateOf(List(MAX_VOLUME_PRESETS) { i -> levels.getOrNull(i)?.toString() ?: "" })
    }
    val parsed = parsePresetBoxes(boxes)
    val save = { (parsed as? PresetInput.Valid)?.let { onSave(it.levels) } }
    SetupSheet(onDismiss = onDismiss) {
        SheetHeading("Volume levels", "Up to 5 levels, from 1 to 100. Leave a box empty to use fewer.")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            boxes.forEachIndexed { index, text ->
                RecessedTextField(
                    value = text,
                    // Digits only, at most three ("100").
                    onValueChange = { new -> boxes = boxes.toMutableList().also { it[index] = new.filter(Char::isDigit).take(3) } },
                    description = "Level ${index + 1}",
                    isError = (parsed as? PresetInput.Invalid)?.badBox == index,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    onDone = { save() },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (parsed is PresetInput.Invalid) ErrorText(parsed.message)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.accent.copy(alpha = 0.12f))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(KeyIcons.Warning, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
            Text(LOUDNESS_WARNING, style = MaterialTheme.typography.bodySmall, color = colors.secondary)
        }
        Text(RECEIVER_NOTE, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        SheetKeys(
            dismissLabel = "Cancel",
            onDismiss = onDismiss,
            confirmLabel = "Save",
            confirmEnabled = parsed is PresetInput.Valid,
            onConfirm = { save() },
        )
    }
}
```

If `RecessedTextField` centers text poorly in a narrow box, keep it; layout polish happens in Task 6 with screenshots. If `colors.recessWell` or `colors.secondary` don't exist under those names, use the names `WhereToFind` in `SetupSheets.kt` uses (`colors.recessWell`) and the Apricot secondary used for aspect ratio's value (`colors.secondary`) — both appear in existing code.

- [ ] **Step 2: Make the shared sheet parts internal** — in `SetupSheets.kt` change `private fun ErrorText(` to `internal fun ErrorText(` and `private fun SheetKeys(` to `internal fun SheetKeys(`.

- [ ] **Step 3: Place the box** — in `SettingsScreen.kt`, wide layout: replace

```kotlin
                        ThemePanel(selected, viewModel::selectTheme)
                        AboutPanel(viewModel)
```

with

```kotlin
                        ThemePanel(selected, viewModel::selectTheme)
                        VolumePresetsPanel(viewModel)
                        AboutPanel(viewModel)
```

compact layout: replace

```kotlin
                    ThemePanel(selected, viewModel::selectTheme, compact = true)
                    AboutPanel(viewModel, rowPadding = CompactRowPadding)
```

with

```kotlin
                    ThemePanel(selected, viewModel::selectTheme, compact = true)
                    VolumePresetsPanel(viewModel)
                    AboutPanel(viewModel, rowPadding = CompactRowPadding)
```

and update the compact comment above it: `// Tighter spacing throughout; the page scrolls to reach About.`

- [ ] **Step 4: Build and run all tests**

Run: `./gradlew -q testDebugUnitTest assembleDebug 2>&1 | grep -E "^e:|^w:|FAIL"`
Expected: no output.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/ui/VolumePresetsSheet.kt app/src/main/java/com/mkonieczki/valerionremote/ui/SetupSheets.kt app/src/main/java/com/mkonieczki/valerionremote/ui/SettingsScreen.kt
git commit -m "Settings: Volume presets box with an edit drawer for up to five levels"
```

---

### Task 5: LEVEL rocker on the Remote tab

**Files:**
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/components/Rocker.kt`
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/RemoteScreen.kt`
- Test: `app/src/test/java/com/mkonieczki/valerionremote/ui/TabQueriesTest.kt`, `app/src/test/java/com/mkonieczki/valerionremote/ui/CompactLayoutFitTest.kt`

**Interfaces:**
- Consumes: `volumePresetsEnabled`, `stepVolumeLevel(up, current): Int?` (Task 2); `AwolCommands.VOLUME_QUERY` (exists).
- Produces:
  - `val LevelRockerMinHeight: Dp` and `@Composable fun LevelRocker(value: String, onUp: () -> Unit, onDown: () -> Unit, modifier: Modifier = Modifier, width: Dp = 56.dp, height: Dp = 108.dp)` in `Rocker.kt`.
  - Top-level `FoldedRemoteQueriesWithVolume`, `UnfoldedRemoteQueriesWithVolume` in `RemoteScreen.kt`.
  - `remoteCompactScale(availableHeight, maxWidth, withLevel: Boolean = false)` and `remoteCompactMinHeight(scale, maxWidth, withLevel: Boolean = false)`.

- [ ] **Step 1: Write the failing tests** — add to `TabQueriesTest`'s `everyTabsQueries` map:

```kotlin
        "Remote folded with presets" to FoldedRemoteQueriesWithVolume,
        "Remote unfolded with presets" to UnfoldedRemoteQueriesWithVolume,
```

and add:

```kotlin
    @Test
    fun `the volume is only read while presets are on`() {
        assertFalse(AwolCommands.VOLUME_QUERY in FoldedRemoteQueries)
        assertFalse(AwolCommands.VOLUME_QUERY in UnfoldedRemoteQueries)
        assertEquals(FoldedRemoteQueries + AwolCommands.VOLUME_QUERY, FoldedRemoteQueriesWithVolume)
        assertEquals(UnfoldedRemoteQueries + AwolCommands.VOLUME_QUERY, UnfoldedRemoteQueriesWithVolume)
    }
```

(import `org.junit.Assert.assertFalse`). Add to `CompactLayoutFitTest` (next to the other remote tests, using the same `large`/`typical`/`small` phones):

```kotlin
    @Test
    fun `with presets the rockers never shrink below the LEVEL rocker's height`() {
        listOf(large, typical, small).forEach { phone ->
            val scale = remoteCompactScale(phone.available, phone.width, withLevel = true)
            assertTrue(remoteRockerHeight(scale, withLevel = true) >= LevelRockerMinHeight.value)
        }
    }

    @Test
    fun `with presets the remote still fits large and typical phones`() {
        listOf(large, typical).forEach { phone ->
            val scale = remoteCompactScale(phone.available, phone.width, withLevel = true)
            assertTrue(remoteCompactMinHeight(scale, phone.width, withLevel = true) <= phone.available)
        }
    }
```

(imports: `com.mkonieczki.valerionremote.ui.components.LevelRockerMinHeight`). These also need `internal fun remoteRockerHeight(scale: Float, withLevel: Boolean): Float` from Step 4.

- [ ] **Step 2: Run them to verify they fail**

Run: `./gradlew -q testDebugUnitTest --tests '*TabQueriesTest' --tests '*CompactLayoutFitTest'`
Expected: compile errors for the unresolved names.

- [ ] **Step 3: Add `LevelRocker`** — in `Rocker.kt`, after `Rocker`:

```kotlin
// The LEVEL rocker's middle: the volume number above the LEVEL label.
private val LevelMiddleHeight = 30.dp

/** The shortest a [LevelRocker] lays out: two 48dp halves plus the number and label. */
val LevelRockerMinHeight: Dp = RockerMinHalfHeight * 2 + LevelMiddleHeight

/**
 * The volume-presets rocker: ▲/▼ halves (one step per tap, no repeat) around the projector's current
 * [value] (e.g. "10", or "—") above the word LEVEL.
 */
@Composable
fun LevelRocker(
    value: String,
    onUp: () -> Unit,
    onDown: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 56.dp,
    height: Dp = 108.dp,
) {
    val colors = VMote.colors
    val shape = RoundedCornerShape(percent = 50)
    val halfHeight = ((height - LevelMiddleHeight) / 2).coerceAtLeast(RockerMinHalfHeight)
    val dimmed = LocalKeysDimmed.current
    Column(
        modifier = modifier
            .width(width)
            .alpha(if (dimmed) DimmedKeyAlpha else 1f)
            .shadow(6.dp, shape)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(colors.keyTop, colors.keyBottom)))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.07f), Color.Transparent)), shape),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RockerHalf(KeyIcons.Up, "Volume level $value. Next level up", onUp, null, Modifier.height(halfHeight))
        Column(
            modifier = Modifier.height(LevelMiddleHeight).clearAndSetSemantics { },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(value, style = MaterialTheme.typography.labelLarge, color = colors.accent)
            Text("LEVEL", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp), color = colors.onSurfaceVariant)
        }
        RockerHalf(KeyIcons.Down, "Volume level $value. Next level down", onDown, null, Modifier.height(halfHeight))
    }
}
```

(imports: `androidx.compose.foundation.layout.Arrangement`, `com.mkonieczki.valerionremote.ui.components.KeyIcons` is the same package — no import needed.)

- [ ] **Step 4: Remote tab wiring** — in `RemoteScreen.kt`:

Queries, after `UnfoldedRemoteQueries`:

```kotlin
// With volume presets on, the volume is read too, for the LEVEL rocker's number (last: least urgent).
internal val FoldedRemoteQueriesWithVolume = FoldedRemoteQueries + AwolCommands.VOLUME_QUERY
internal val UnfoldedRemoteQueriesWithVolume = UnfoldedRemoteQueries + AwolCommands.VOLUME_QUERY
```

In `RemoteScreen` where the layouts call `PollWhileVisible` (lines ~76–82), read `val presets by viewModel.volumePresetsEnabled.collectAsState()` once at the top of `RemoteScreen` and choose:

```kotlin
            PollWhileVisible(viewModel, if (presets) UnfoldedRemoteQueriesWithVolume else UnfoldedRemoteQueries)
```

```kotlin
            PollWhileVisible(viewModel, if (presets) FoldedRemoteQueriesWithVolume else FoldedRemoteQueries)
```

and pass `presets` into `CompactRemoteLayout(..., presets = presets)` and `WideRemoteLayout(..., presets = presets)` (add a `presets: Boolean` parameter to each).

Compact sizing: replace the rocker part so the LEVEL rocker's taller minimum is planned for only when it shows:

```kotlin
private val RemoteRockerHeight = ScaledHeight(full = 160f, min = RockerMinHeight.value)
private val RemoteRockerHeightWithLevel = ScaledHeight(full = 160f, min = LevelRockerMinHeight.value)

private fun remoteParts(maxWidth: Float, withLevel: Boolean): List<ScaledHeight> =
    listOf(RemotePowerSize, RemoteInputHeight, remoteDPadDiameter(maxWidth), RemoteNavKeySize,
        if (withLevel) RemoteRockerHeightWithLevel else RemoteRockerHeight)

internal fun remoteCompactScale(availableHeight: Float, maxWidth: Float, withLevel: Boolean = false): Float = remoteScale(
    availableHeight = availableHeight,
    fixedHeight = RemoteVerticalPadding.value * 2 + RemoteGroupSpacing.value * (RemoteGroupCount - 1),
    parts = remoteParts(maxWidth, withLevel),
)

internal fun remoteCompactMinHeight(scale: Float, maxWidth: Float, withLevel: Boolean = false): Float =
    stackHeight(scale, fixedHeight = RemoteVerticalPadding.value * 2, parts = remoteParts(maxWidth, withLevel))

/** The bottom row's rocker height at [scale]; with LEVEL showing, never below its minimum. */
internal fun remoteRockerHeight(scale: Float, withLevel: Boolean): Float =
    (if (withLevel) RemoteRockerHeightWithLevel else RemoteRockerHeight).at(scale)
```

(`ScaledHeight.at` already applies the `min`; check how `RemoteRockerHeight.at(scale)` is used today and keep the same call.) In `CompactRemoteLayout`, compute `val scale = remoteCompactScale(availableHeight = minHeight.value, maxWidth = maxWidth.value, withLevel = presets)` and replace the bottom row with:

```kotlin
            Row(horizontalArrangement = Arrangement.spacedBy(RemoteRockerSpacing)) {
                val rockerWidth = (RemoteFullRockerWidth * scale).dp
                val rockerHeight = remoteRockerHeight(scale, withLevel = presets).dp
                VolumeRocker(viewModel, width = rockerWidth, height = rockerHeight)
                if (presets) VolumeLevelRocker(viewModel, readings, width = rockerWidth, height = rockerHeight)
                SoundToggle(viewModel, readings, width = rockerWidth, height = rockerHeight)
            }
```

Every other caller of `remoteCompactScale`/`remoteCompactMinHeight` keeps working through the `false` default; pass `withLevel = presets` wherever `CompactRemoteLayout` computes its scrolling/min height.

Unfolded: the D-pad and SOUND must not move. Replace

```kotlin
            VolumeRocker(viewModel, height = 124.dp)
            NavigationPad(viewModel, diameter = 220.dp)
            SoundToggle(viewModel, readings, height = 124.dp)
```

with

```kotlin
            if (presets) {
                // LEVEL takes VOL's place beside the D-pad; VOL sits one place further out, drawn
                // outside this slot so the row's centering (and the D-pad and SOUND) stay put.
                Box {
                    VolumeLevelRocker(viewModel, readings, height = 124.dp)
                    Box(Modifier.offset(x = -(56.dp + 12.dp))) { VolumeRocker(viewModel, height = 124.dp) }
                }
            } else {
                VolumeRocker(viewModel, height = 124.dp)
            }
            NavigationPad(viewModel, diameter = 220.dp)
            SoundToggle(viewModel, readings, height = 124.dp)
```

(imports: `androidx.compose.foundation.layout.offset`, `Box`.) Compose doesn't clip hit testing to a parent's bounds, so VOL stays tappable; Task 6 checks it by tapping VOL on the emulator.

The LEVEL key itself, after `VolumeRocker`:

```kotlin
// How long a sent level is shown before falling back to the projector's reading.
private const val PENDING_LEVEL_MS = 2_000L

// Volume presets: ▲/▼ send the next preset level (see stepVolumeLevel), one per tap. The number is
// the projector's %3VOLM reading, or the level just sent until that reading catches up.
@Composable
private fun VolumeLevelRocker(viewModel: ConnectionViewModel, readings: Map<String, String>, height: Dp, width: Dp = 56.dp) {
    val reading = readings["VOLM"]?.toIntOrNull()
    var pending by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(reading) { if (pending != null && reading == pending) pending = null }
    LaunchedEffect(pending) {
        if (pending != null) {
            delay(PENDING_LEVEL_MS)
            pending = null
        }
    }
    val shown = pending ?: reading
    LevelRocker(
        value = shown?.toString() ?: NO_VALUE,
        onUp = { viewModel.stepVolumeLevel(up = true, current = shown)?.let { pending = it } },
        onDown = { viewModel.stepVolumeLevel(up = false, current = shown)?.let { pending = it } },
        width = width,
        height = height,
    )
}
```

- [ ] **Step 5: Run all tests and build**

Run: `./gradlew -q testDebugUnitTest assembleDebug 2>&1 | grep -E "^e:|^w:|FAIL"`
Expected: no output. If `with presets the remote still fits large and typical phones` fails for `typical`, the taller LEVEL minimum forces a little scrolling there; report the numbers rather than shrinking touch targets below 48dp.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/mkonieczki/valerionremote/ui/components/Rocker.kt app/src/main/java/com/mkonieczki/valerionremote/ui/RemoteScreen.kt app/src/test/java/com/mkonieczki/valerionremote/ui/TabQueriesTest.kt app/src/test/java/com/mkonieczki/valerionremote/ui/CompactLayoutFitTest.kt
git commit -m "Remote: LEVEL rocker for volume presets, folded and unfolded"
```

---

### Task 6: Check it on the emulators

**Files:** none changed unless a check fails (then fix in the file the problem is in, rerun tests, commit with a message naming the fix).

- [ ] **Step 1: Build and install on both emulators only**

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew -q assembleDebug
ADB=~/Library/Android/sdk/platform-tools/adb
$ADB -s emulator-5556 install -r app/build/outputs/apk/debug/app-debug.apk
$ADB -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
```

- [ ] **Step 2: Run a stand-in projector that answers `%3VOLM`** — the scratchpad `fakeproj.py` already stores `"VOLM": "25"` and answers sets; start it in the background (`python3 <scratchpad>/fakeproj.py`), and force-stop VMote Dev on the emulator you're not using so its polls don't mix in.

- [ ] **Step 3: Screens to capture and check** (each with `adb -s <emulator> exec-out screencap -p`):
  1. Settings, option off: switch and the off note; nothing dimmed.
  2. Settings, option on: chips `5 10 15 20 25`, Edit levels, the on note. Settings scrolls to About.
  3. Drawer: defaults; type `10` into box 3 → box outlined, "10 is already used", Save disabled; clear all boxes → "Add at least one level"; `5`, blank, `15`, blank, `30` → Save → chips `5 15 30`.
  4. Remote folded, option on (levels 5/15/30 from step 3, stand-in volume 25): VOL · LEVEL · SOUND with the number 25; ▲ sends `%3VOLM 30` and the number reads 30; ▲ again says "Already at the highest level"; ▼ goes to 15, then 5, then says "Already at the lowest level". Option off: back to VOL · SOUND, and the stand-in's log shows no more `%3VOLM ?`.
  5. Remote unfolded (Fold emulator, inner display id `4619827259835644672`): VOL · LEVEL · D-pad · SOUND with the D-pad and SOUND where they are with the option off (compare the two screenshots' D-pad position); tap VOL + and confirm the stand-in logs `%2SVOL 1`; top display reads Input · Signal · Motion · Laser with Motion = "Film".
  6. Projector off (stop the stand-in): LEVEL dims like the other keys; a tap says the projector is off.

- [ ] **Step 4: Run the full test suite once more**

Run: `./gradlew -q testDebugUnitTest 2>&1 | grep -E "^e:|FAIL"`
Expected: no output.

- [ ] **Step 5: Hand over for the real projector test** — the user tests on the Fold with the projector on its built-in speakers. Install VMote Dev on the phone only from the main session with the user's go-ahead (`adb -s RFCX70GHXBB install -r ...`, never uninstall). Keep test levels at or below 15 and restore the original volume (read it first with `%3VOLM ?`).
