# Picture Modes From the Projector Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The Picture tab (and the unfolded Remote tab's picture panel) shows only the playing format's modes, read from the projector with `%3PICL ?` under its own names, with aspect ratio as inline keys below and no false "Device malfunction" errors.

**Architecture:** A new pure Kotlin file `net/PictureModeList.kt` turns the readings map (`PICL`, `PICT`, `SINF`, `INPT`) into a `PicturePanel` (format, source, keys, game hint); when there is no `PICL` reading it falls back to today's AWOL lists and locks. The view model stores `PICL` like any other reading, remembers per format whether HDMI ever listed a game mode (DataStore), and re-reads `PICT` 1 s after an ERR4 instead of showing it. Compose screens only render a `PicturePanel`.

**Tech Stack:** Kotlin, Jetpack Compose, DataStore Preferences, JUnit 4 (JVM tests only; `./gradlew testDebugUnitTest`).

**Spec:** `docs/superpowers/specs/2026-10-09-picture-modes-from-projector-design.md` (mockups: `docs/superpowers/mockups/2026-10-09-picture-tab-mockups.html`)

## Global Constraints

- Branch `volume-presets`; this ships in 1.7. Do NOT bump the version.
- Build/test with `export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"` first (no system Java).
- NEVER run `installDebug` or install on the physical phone (serial `RFCX70GHXBB`); only the main session installs there, with the user's OK. Emulators: `adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk`.
- User-facing text is US English. Exact strings:
  - Hint: `Showing modes for what's currently playing`
  - Game line: `Game modes need an HDMI source.`
  - Aspect locked line: `Only works while watching an HDMI source.` (tap still shows `ASPECT_RATIO_LOCKED_MESSAGE`)
  - ERR4 that didn't switch: `The projector couldn't switch to that picture mode.`
  - Empty card: title `Nothing is playing`, body `Picture modes appear here when something plays.`
  - Playing tag: `● Now playing`; aspect section label: `Anamorphic lens`
- Never hard-code the user's projector (IP, model, names). Names come from `PICL`; fallback is AWOL's sheet.
- Match the surrounding code: explanatory `//` comments citing measurements with dates, KDoc on public functions, pure logic in `net/`, Compose in `ui/`.
- Status tab keeps showing the raw `PICT` value (e.g. "HDR Cinema"): it names the format, which the Status tab has no other place for. (Spec amended accordingly in Task 1.)

## Review Focus

1. A `PICL` reading and a `PICT` reading from different moments (content just changed from SDR to HDR): no crash, no key lit wrongly; the next poll settles it. → Task 1 test "a list and a mode from different formats light nothing".
2. `PICL` answers an error (older firmware): every screen falls back to today's AWOL lists, Cinema learning still works. → Task 1 fallback tests + Task 2 VM uses `Forget`.
3. Projector reports a name VMote has never seen (e.g. "HDR Cinema+"): shown exactly, sent exactly, lights when reported. → Task 1 test "an unknown name is shown and sent as is".
4. ERR4 for a switch that worked, followed by a poll in between: no message; ERR4 for a switch that didn't: exactly one message. → Task 3 tests.
5. Forgetting the projector (a different model) clears the remembered HDMI game sightings, so a Plus's "no Dolby Vision game" doesn't carry over to the next projector. → Task 4 clears them in `forgetModel`; Task 1's round-trip test pins that an empty store decodes to "nothing seen"; Task 7 checks it by hand (forget, reconnect, the game line shows again).

---

## File Structure

- **Create** `app/src/main/java/com/mkonieczki/valerionremote/net/PictureModeList.kt`: parse `PICL`, format of a list, labels, commands, source label, `PicturePanel` with fallback, game-sighting encode/decode/record, game hint.
- **Create** `app/src/test/java/com/mkonieczki/valerionremote/net/PictureModeListTest.kt`.
- **Modify** `net/ProjectorReadings.kt`: `ReplyEffect.Recheck`, PICT ERR4 → Recheck, `pictureRecheckMessage`.
- **Modify** `net/AwolCommand.kt`: `PICTURE_MODE_LIST_QUERY`.
- **Modify** `data/ProjectorPrefs.kt`: game-sightings key.
- **Modify** `ui/ConnectionViewModel.kt`: ERR4 recheck, record game sightings, clear on `forgetModel`, expose `gameSightings`.
- **Modify** `ui/PictureScreen.kt`: new layout (hint, one mode card, aspect card), new sizing constants.
- **Modify** `ui/AspectRatioSheet.kt` → rename to `ui/AspectRatioPanel.kt`: inline keys panel; sheet and row removed.
- **Modify** `ui/RemoteScreen.kt`: `PictureModePanel` uses `PicturePanel`; `PICL` in unfolded queries.
- **Modify** tests: `ProjectorReadingsTest.kt`, `TabQueriesTest.kt`, `CompactLayoutFitTest.kt`.

---

### Task 1: The picture panel model (pure)

**Files:**
- Create: `app/src/main/java/com/mkonieczki/valerionremote/net/PictureModeList.kt`
- Test: `app/src/test/java/com/mkonieczki/valerionremote/net/PictureModeListTest.kt`
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/net/AwolCommand.kt` (add query next to `PICTURE_MODE_QUERY`, line ~88)
- Modify: `docs/superpowers/specs/2026-10-09-picture-modes-from-projector-design.md` (Status line)

**Interfaces:**
- Consumes: `PictureGroup` (enum SDR, HDR, HDR10_PLUS, DOLBY_VISION with `.label`, `.modes`), `pictureGroupOf(pictureMode: String?, signalInfo: String?): PictureGroup?`, `pictureModeLock(command, nowPlaying, input): String?`, `formatSignalInfo(String): String` (returns "No signal" with no signal), `AwolCommand(code, label)`, `commandName`, `parameter`.
- Produces:
  - `AwolCommands.PICTURE_MODE_LIST_QUERY: AwolCommand` = `AwolCommand("%3PICL ?", "Picture Mode List")`
  - `const val PICTURE_LIST_READING = "PICL"`
  - `fun parsePictureList(reading: String?): List<String>?`
  - `fun pictureListGroup(names: List<String>): PictureGroup`
  - `fun pictureModeLabel(name: String): String`
  - `fun pictureModeCommand(name: String): AwolCommand`
  - `fun pictureSourceLabel(input: String?, signalInfo: String?): String?`
  - `data class PictureKey(val command: AwolCommand, val lock: String?)`
  - `data class PicturePanel(val group: PictureGroup, val source: String?, val keys: List<PictureKey>, val fromProjector: Boolean)`
  - `fun picturePanelOf(readings: Map<String, String>): PicturePanel?`
  - `fun isGameMode(name: String): Boolean`
  - `fun encodeGameSightings(s: Map<PictureGroup, Boolean>): String`, `fun decodeGameSightings(text: String?): Map<PictureGroup, Boolean>`
  - `fun recordGameSighting(s: Map<PictureGroup, Boolean>, readings: Map<String, String>): Map<PictureGroup, Boolean>`
  - `fun showsGameHint(panel: PicturePanel, input: String?, sightings: Map<PictureGroup, Boolean>): Boolean`
  - `const val GAME_HINT = "Game modes need an HDMI source."`

- [ ] **Step 1: Write the failing tests**

```kotlin
package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Lists measured on the user's VisionMaster Max (firmware Q0718), 2026-10-09/10, and the Plus
// names from tester Joe's menu (2026-10-09).
class PictureModeListTest {
    private val sdrApp = "Vivid,Standard,Sports,Energy Saving,Theater,FILMMAKER MODE"
    private val sdrHdmi = "Vivid,Standard,Sports,Energy Saving,PC/Game,Theater,FILMMAKER MODE"
    private val hdrHdmi = "HDR Vivid,HDR Standard,HDR Sports,HDR Energy Saving,HDR Game,HDR Theater,FILMMAKER MODE,IMAX Mode"
    private val hdrApp = "HDR Vivid,HDR Standard,HDR Sports,HDR Energy Saving,HDR Theater,FILMMAKER MODE,IMAX Mode"
    private val dvApp = "Dolby Vision Bright,Dolby Vision Dark,Dolby Vision Custom"
    private val hdr10pApp = "HDR10+ Vivid,HDR10+ Standard,HDR10+ Theater"
    private val plusHdr = "HDR Dynamic,HDR Standard,HDR Sports,HDR Energy Saving,HDR Game,HDR Cinema,FILMMAKER MODE,IMAX Mode"

    @Test
    fun `a list is split, trimmed and blanks dropped`() {
        assertEquals(listOf("Vivid", "Energy Saving", "Theater"), parsePictureList(" Vivid, Energy Saving ,,Theater,"))
        assertNull(parsePictureList(null))
        assertNull(parsePictureList("  "))
        assertNull(parsePictureList(","))
    }

    @Test
    fun `the format comes from the whole list`() {
        assertEquals(PictureGroup.SDR, pictureListGroup(parsePictureList(sdrApp)!!))
        // FILMMAKER MODE alone would read as SDR; in an HDR list it's HDR's.
        assertEquals(PictureGroup.HDR, pictureListGroup(parsePictureList(hdrHdmi)!!))
        assertEquals(PictureGroup.HDR, pictureListGroup(listOf("FILMMAKER MODE", "IMAX Mode")))
        assertEquals(PictureGroup.DOLBY_VISION, pictureListGroup(parsePictureList(dvApp)!!))
        // "HDR10+ " before "HDR ": an HDR10+ list must not read as HDR.
        assertEquals(PictureGroup.HDR10_PLUS, pictureListGroup(parsePictureList(hdr10pApp)!!))
    }

    @Test
    fun `labels drop the format and shorten Filmmaker`() {
        assertEquals("Cinema", pictureModeLabel("HDR Cinema"))
        assertEquals("Dark", pictureModeLabel("Dolby Vision Dark"))
        assertEquals("Theater", pictureModeLabel("HDR10+ Theater"))
        assertEquals("Filmmaker", pictureModeLabel("FILMMAKER MODE"))
        assertEquals("IMAX Mode", pictureModeLabel("IMAX Mode"))
        assertEquals("Dynamic", pictureModeLabel("Dynamic"))
    }

    @Test
    fun `an unknown name is shown and sent as is`() {
        val command = pictureModeCommand("Night Owl")
        assertEquals("%3PICT Night Owl", command.code)
        assertEquals("Night Owl", command.label)
    }

    @Test
    fun `a key sends exactly the listed name`() {
        assertEquals("%3PICT HDR Cinema", pictureModeCommand("HDR Cinema").code)
        assertEquals("Cinema", pictureModeCommand("HDR Cinema").label)
    }

    @Test
    fun `the source says HDMI n, built-in app, or Home screen`() {
        assertEquals("HDMI 2", pictureSourceLabel("32", "1920*1080p@60Hz 3 3 2 0 0"))
        assertEquals("Built-in app", pictureSourceLabel("30", "3840*2160p@24Hz 3 2 0 3 2"))
        assertEquals("Home screen", pictureSourceLabel("30", "0*0p@0Hz 0 255 3 0 0"))
        assertNull(pictureSourceLabel(null, null))
    }

    @Test
    fun `with a list, the panel is the projector's modes in its order, none locked`() {
        val panel = picturePanelOf(mapOf("PICL" to hdrHdmi, "PICT" to "HDR Theater", "INPT" to "32"))!!
        assertEquals(PictureGroup.HDR, panel.group)
        assertTrue(panel.fromProjector)
        assertEquals("HDMI 2", panel.source)
        assertEquals(
            listOf("Vivid", "Standard", "Sports", "Energy Saving", "Game", "Theater", "Filmmaker", "IMAX Mode"),
            panel.keys.map { it.command.label },
        )
        assertTrue(panel.keys.all { it.lock == null })
    }

    @Test
    fun `a Plus's names are used and light up`() {
        val readings = mapOf("PICL" to plusHdr, "PICT" to "HDR Cinema", "INPT" to "31")
        val panel = picturePanelOf(readings)!!
        val lit = panel.keys.filter { isActive(it.command, readings) }.map { it.command.label }
        assertEquals(listOf("Cinema"), lit)
        assertEquals("%3PICT HDR Dynamic", panel.keys.first().command.code)
    }

    @Test
    fun `Filmmaker in HDR lights in the HDR panel`() {
        val readings = mapOf("PICL" to hdrApp, "PICT" to "FILMMAKER MODE", "INPT" to "30")
        val panel = picturePanelOf(readings)!!
        assertEquals(PictureGroup.HDR, panel.group)
        assertEquals(listOf("Filmmaker"), panel.keys.filter { isActive(it.command, readings) }.map { it.command.label })
    }

    @Test
    fun `a list and a mode from different formats light nothing`() {
        // Content just changed: the list is still SDR's, the mode already HDR's. The next poll settles it.
        val readings = mapOf("PICL" to sdrApp, "PICT" to "HDR Theater")
        assertTrue(picturePanelOf(readings)!!.keys.none { isActive(it.command, readings) })
    }

    @Test
    fun `without a list, the panel falls back to AWOL's modes with locks`() {
        val readings = mapOf("PICT" to "Vivid", "INPT" to "30", "SINF" to "1920*1080p@60Hz 3 3 2 0 0")
        val panel = picturePanelOf(readings)!!
        assertFalse(panel.fromProjector)
        assertEquals(PictureGroup.SDR, panel.group)
        assertEquals(AwolCommands.PICTURE_MODES_SDR, panel.keys.map { it.command })
        // Game modes off HDMI stay locked in the fallback, as in 1.7 before PICL.
        assertEquals("Game modes only work with an HDMI source", panel.keys.first { it.command.label == "PC/Game" }.lock)
    }

    @Test
    fun `the Italian Max still works without a list`() {
        // Reports "Cinema" in SDR and "HDR Theater" in HDR (tester, fixed in 1.4).
        val sdr = mapOf("PICT" to "Cinema")
        val sdrPanel = picturePanelOf(sdr)!!
        assertEquals(PictureGroup.SDR, sdrPanel.group)
        assertEquals(listOf("Theater"), sdrPanel.keys.filter { isActive(it.command, sdr) }.map { it.command.label })
        val hdr = mapOf("PICT" to "HDR Theater")
        assertEquals(listOf("Theater"), picturePanelOf(hdr)!!.keys.filter { isActive(it.command, hdr) }.map { it.command.label })
    }

    @Test
    fun `the Italian Max with a list sends its own names`() {
        val sdr = mapOf("PICL" to "Vivid,Standard,Sports,Energy Saving,Cinema,FILMMAKER MODE", "PICT" to "Cinema")
        val key = picturePanelOf(sdr)!!.keys.first { it.command.label == "Cinema" }
        assertEquals("%3PICT Cinema", key.command.code)
        assertTrue(isActive(key.command, sdr))
        val hdr = mapOf("PICL" to hdrApp, "PICT" to "HDR Theater")
        assertEquals("%3PICT HDR Theater", picturePanelOf(hdr)!!.keys.first { it.command.label == "Theater" }.command.code)
    }

    @Test
    fun `nothing to go on means no panel`() {
        assertNull(picturePanelOf(emptyMap()))
    }

    @Test
    fun `game sightings survive a round trip and junk is dropped`() {
        val sightings = mapOf(PictureGroup.SDR to true, PictureGroup.DOLBY_VISION to false)
        assertEquals(sightings, decodeGameSightings(encodeGameSightings(sightings)))
        assertEquals(emptyMap<PictureGroup, Boolean>(), decodeGameSightings(null))
        assertEquals(emptyMap<PictureGroup, Boolean>(), decodeGameSightings(""))
        assertEquals(mapOf(PictureGroup.HDR to true), decodeGameSightings("HDR=1,NOPE=1,SDR=x"))
    }

    @Test
    fun `a sighting is only recorded on HDMI with a list`() {
        val none = emptyMap<PictureGroup, Boolean>()
        assertEquals(mapOf(PictureGroup.SDR to true), recordGameSighting(none, mapOf("PICL" to sdrHdmi, "INPT" to "32")))
        assertEquals(mapOf(PictureGroup.DOLBY_VISION to false), recordGameSighting(none, mapOf("PICL" to dvApp, "INPT" to "31")))
        assertEquals(none, recordGameSighting(none, mapOf("PICL" to sdrApp, "INPT" to "30")))
        assertEquals(none, recordGameSighting(none, mapOf("INPT" to "32")))
    }

    @Test
    fun `the game hint shows off HDMI when the list has no game mode`() {
        val sdr = picturePanelOf(mapOf("PICL" to sdrApp, "INPT" to "30"))!!
        assertTrue(showsGameHint(sdr, "30", emptyMap()))
        assertTrue(showsGameHint(sdr, "30", mapOf(PictureGroup.SDR to true)))
        // On HDMI it never shows.
        assertFalse(showsGameHint(picturePanelOf(mapOf("PICL" to sdrHdmi, "INPT" to "32"))!!, "32", emptyMap()))
        // A Plus in Dolby Vision: seen on HDMI with no game mode, so there's nothing to miss.
        val dv = picturePanelOf(mapOf("PICL" to dvApp, "INPT" to "30"))!!
        assertFalse(showsGameHint(dv, "30", mapOf(PictureGroup.DOLBY_VISION to false)))
        // The fallback has its own locks; no hint.
        assertFalse(showsGameHint(picturePanelOf(mapOf("PICT" to "Vivid", "INPT" to "30"))!!, "30", emptyMap()))
        assertFalse(showsGameHint(sdr, null, emptyMap()))
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" && ./gradlew testDebugUnitTest --tests '*PictureModeListTest' 2>&1 | grep -E "^e:|BUILD" | head`
Expected: compile errors, `Unresolved reference 'parsePictureList'` etc.

- [ ] **Step 3: Add the query to `AwolCommand.kt`** (directly after `val PICTURE_MODE_QUERY = ...`)

```kotlin
    // The modes the projector will take right now, in its own names and menu order, for the playing
    // format only (see PictureModeList.kt). In AWOL's sheet as "Picture modes:"; measured 2026-10-09.
    val PICTURE_MODE_LIST_QUERY = AwolCommand("%3PICL ?", "Picture Mode List")
```

- [ ] **Step 4: Write `PictureModeList.kt`**

```kotlin
package com.mkonieczki.valerionremote.net

// The Picture tab's modes, from the projector itself. Measured on the user's VisionMaster Max
// (firmware Q0718, 2026-10-09/10): %3PICL ? lists only the modes usable right now, in the
// projector's menu order and under its own names, for the playing format only. Built-in apps
// leave out every game mode; the Home screen with no signal lists SDR's. Names keep their format
// prefix ("HDR Theater", "Dolby Vision Dark", "HDR10+ Vivid") except FILMMAKER MODE and IMAX Mode,
// which only appear in a list with prefixed names. A VisionMaster Plus calls Vivid "Dynamic" and
// Theater "Cinema" (tester Joe, 2026-10-09), and AWOL says names vary by region, so VMote shows
// and sends whatever the list says. With no list (an error, or firmware without PICL), it falls
// back to AWOL's sheet and the locks in PictureModeLocks.kt.

const val PICTURE_LIST_READING = "PICL"
const val GAME_HINT = "Game modes need an HDMI source."

private const val FILMMAKER = "FILMMAKER MODE"
private const val IMAX = "IMAX Mode"
private val HDMI_INPUTS = mapOf("31" to "HDMI 1", "32" to "HDMI 2", "33" to "HDMI 3")
private const val BUILT_IN_INPUT = "30"

// Longest first: "HDR10+ " must win over "HDR ".
private val FORMAT_PREFIXES = listOf(
    "Dolby Vision " to PictureGroup.DOLBY_VISION,
    "HDR10+ " to PictureGroup.HDR10_PLUS,
    "HDR " to PictureGroup.HDR,
)

/** A %3PICL reading as names, trimmed, blanks dropped; null for no reading or an empty list. */
fun parsePictureList(reading: String?): List<String>? =
    reading?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }?.takeIf { it.isNotEmpty() }

/** Which format a list is for, from all its names (FILMMAKER MODE alone says nothing). */
fun pictureListGroup(names: List<String>): PictureGroup {
    for ((prefix, group) in FORMAT_PREFIXES) {
        if (names.any { it.startsWith(prefix) }) return group
    }
    return if (IMAX in names) PictureGroup.HDR else PictureGroup.SDR
}

/** A key's label: the name without its format prefix; FILMMAKER MODE reads "Filmmaker". */
fun pictureModeLabel(name: String): String {
    if (name == FILMMAKER) return "Filmmaker"
    val prefix = FORMAT_PREFIXES.firstOrNull { name.startsWith(it.first) }?.first ?: return name
    return name.removePrefix(prefix)
}

/** The command for a listed [name], sent exactly as the projector listed it. */
fun pictureModeCommand(name: String): AwolCommand = AwolCommand("%3PICT $name", pictureModeLabel(name))

/** "HDMI 2", "Built-in app" or "Home screen" (built-in input, no signal); null when unknown. */
fun pictureSourceLabel(input: String?, signalInfo: String?): String? {
    val key = input?.trim() ?: return null
    HDMI_INPUTS[key]?.let { return it }
    if (key != BUILT_IN_INPUT) return null
    return if (signalInfo != null && formatSignalInfo(signalInfo) == "No signal") "Home screen" else "Built-in app"
}

/** One picture-mode key: what it sends (its label is the key's text), and why it's locked, if it is. */
data class PictureKey(val command: AwolCommand, val lock: String?)

/**
 * The picture-mode card: the playing [group], where it plays from ([source]), its [keys], and
 * whether they came from the projector's own list ([fromProjector]) or AWOL's sheet.
 */
data class PicturePanel(
    val group: PictureGroup,
    val source: String?,
    val keys: List<PictureKey>,
    val fromProjector: Boolean,
)

/** The card for [readings]: from %3PICL when there is one, else AWOL's modes; null when nothing says what's playing. */
fun picturePanelOf(readings: Map<String, String>): PicturePanel? {
    val source = pictureSourceLabel(readings["INPT"], readings["SINF"])
    parsePictureList(readings[PICTURE_LIST_READING])?.let { names ->
        return PicturePanel(pictureListGroup(names), source, names.map { PictureKey(pictureModeCommand(it), null) }, fromProjector = true)
    }
    val group = pictureGroupOf(readings["PICT"], readings["SINF"]) ?: return null
    val keys = group.modes.map { PictureKey(it, pictureModeLock(it, group, readings["INPT"])) }
    return PicturePanel(group, source, keys, fromProjector = false)
}

/** Whether [name] is a game mode (PC/Game, HDR Game, HDR10+ Game, Dolby Vision Game). */
fun isGameMode(name: String): Boolean = name.endsWith("Game")

/** Per format, whether its list on HDMI had a game mode, as "SDR=1,DOLBY_VISION=0". */
fun encodeGameSightings(s: Map<PictureGroup, Boolean>): String =
    s.entries.joinToString(",") { (group, game) -> "${group.name}=${if (game) 1 else 0}" }

/** The stored sightings; unknown formats and values are dropped. */
fun decodeGameSightings(text: String?): Map<PictureGroup, Boolean> =
    text.orEmpty().split(",").mapNotNull { entry ->
        val (name, value) = entry.split("=").takeIf { it.size == 2 } ?: return@mapNotNull null
        val group = PictureGroup.entries.firstOrNull { it.name == name.trim() } ?: return@mapNotNull null
        when (value.trim()) {
            "1" -> group to true
            "0" -> group to false
            else -> null
        }
    }.toMap()

/** [s] with what the current list says about game modes on HDMI; unchanged off HDMI or with no list. */
fun recordGameSighting(s: Map<PictureGroup, Boolean>, readings: Map<String, String>): Map<PictureGroup, Boolean> {
    if (readings["INPT"]?.trim() !in HDMI_INPUTS) return s
    val names = parsePictureList(readings[PICTURE_LIST_READING]) ?: return s
    return s + (pictureListGroup(names) to names.any(::isGameMode))
}

/**
 * Whether to say [GAME_HINT] under [panel]: off HDMI, the projector's list has no game mode, and
 * this format isn't known to have none on HDMI either (a Plus has no Dolby Vision game mode).
 */
fun showsGameHint(panel: PicturePanel, input: String?, sightings: Map<PictureGroup, Boolean>): Boolean {
    if (!panel.fromProjector) return false
    val key = input?.trim() ?: return false
    if (key in HDMI_INPUTS) return false
    if (panel.keys.any { isGameMode(it.command.parameter) }) return false
    return sightings[panel.group] != false
}
```

- [ ] **Step 5: Amend the spec's Status line.** In the spec's "Where the list comes from" section, replace the bullet starting "Everywhere else VMote names the current mode (Status tab)…" with:

```markdown
- The Status tab keeps the projector's full name ("HDR Cinema", "FILMMAKER MODE"): it's the only place there that
  names the format.
```

- [ ] **Step 6: Run the tests to verify they pass**

Run: `./gradlew testDebugUnitTest --tests '*PictureModeListTest' 2>&1 | grep -E "^e:|FAILED|BUILD"`
Expected: `BUILD SUCCESSFUL`. If `formatSignalInfo` isn't visible from `net`, find it with `grep -rn "fun formatSignalInfo" app/src/main/java` and import it.

- [ ] **Step 7: Run all tests and commit**

```bash
./gradlew testDebugUnitTest 2>&1 | grep -E "FAILED|BUILD"
git add app/src/main/java/com/mkonieczki/valerionremote/net/PictureModeList.kt app/src/main/java/com/mkonieczki/valerionremote/net/AwolCommand.kt app/src/test/java/com/mkonieczki/valerionremote/net/PictureModeListTest.kt docs/superpowers/specs/2026-10-09-picture-modes-from-projector-design.md
git commit -m "Picture modes: the card's modes from the projector's own list (PICL), AWOL's as fallback"
```

---

### Task 2: Poll PICL where picture modes show

**Files:**
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/PictureScreen.kt:35-41` (`PictureQueries`)
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/RemoteScreen.kt:55-64` (`UnfoldedRemoteQueries`)
- Test: `app/src/test/java/com/mkonieczki/valerionremote/ui/TabQueriesTest.kt`

**Interfaces:**
- Consumes: `AwolCommands.PICTURE_MODE_LIST_QUERY` (Task 1).
- Produces: `readings["PICL"]` present on the Picture and unfolded Remote tabs (stored by the existing `ReplyEffect.Store`; an error answer `Forget`s it, which is the fallback).

- [ ] **Step 1: Write the failing test** (add to `TabQueriesTest`)

```kotlin
    @Test
    fun `tabs that show picture modes read the projector's list right after the mode`() {
        listOf(PictureQueries, UnfoldedRemoteQueries, UnfoldedRemoteQueriesWithVolume).forEach { queries ->
            val mode = queries.indexOf(AwolCommands.PICTURE_MODE_QUERY)
            assertEquals(AwolCommands.PICTURE_MODE_LIST_QUERY, queries[mode + 1])
        }
    }
```

- [ ] **Step 2: Run it to verify it fails**

Run: `./gradlew testDebugUnitTest --tests '*TabQueriesTest' 2>&1 | grep -E "FAILED|BUILD"`
Expected: FAILED.

- [ ] **Step 3: Add the query** right after `AwolCommands.PICTURE_MODE_QUERY,` in both `PictureQueries` and `UnfoldedRemoteQueries`:

```kotlin
    // The modes the projector takes right now, under its own names (see PictureModeList.kt).
    AwolCommands.PICTURE_MODE_LIST_QUERY,
```

- [ ] **Step 4: Run all tests; commit**

```bash
./gradlew testDebugUnitTest 2>&1 | grep -E "FAILED|BUILD"
git add app/src/main/java/com/mkonieczki/valerionremote/ui/PictureScreen.kt app/src/main/java/com/mkonieczki/valerionremote/ui/RemoteScreen.kt app/src/test/java/com/mkonieczki/valerionremote/ui/TabQueriesTest.kt
git commit -m "Picture and unfolded Remote tabs read the projector's picture-mode list"
```

---

### Task 3: A picture switch that worked doesn't report "Device malfunction"

**Files:**
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/net/ProjectorReadings.kt` (`ReplyEffect`, `replyEffect`)
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/ConnectionViewModel.kt` (reply handler `when (effect)` ~line 354, `sendSetting` ~line 1274, `connectTo` ~line 405)
- Test: `app/src/test/java/com/mkonieczki/valerionremote/net/ProjectorReadingsTest.kt`

**Interfaces:**
- Produces: `ReplyEffect.Recheck(command: String)`; `const val PICTURE_MODE_NOT_SWITCHED_MESSAGE`; `const val PICTURE_RECHECK_DELAY_MS = 1_000L`; `fun pictureRecheckMessage(sent: String?, reading: String): String?`.

Measured: on the Max's Home screen, Sports → Standard → Sports each answered `%3PICT=ERR4` and read back as sent (2026-10-10); Joe's Plus answers ERR4 for Filmmaker in HDR and SDR Sports.

- [ ] **Step 1: Write the failing tests** (add to `ProjectorReadingsTest`)

```kotlin
    @Test
    fun `a picture mode's ERR4 is checked before it's shown`() {
        val err4 = AwolResponse.Error("%3", "PICT", "ERR4", "Device malfunction")
        assertEquals(ReplyEffect.Recheck("PICT"), replyEffect(err4, SentKind.SETTING))
        // A background query's error stays silent, as for every command.
        assertEquals(ReplyEffect.Forget("PICT"), replyEffect(err4, SentKind.QUERY))
        // Other commands' ERR4 are still shown.
        assertEquals(ReplyEffect.ShowError("LASL: Device malfunction"), replyEffect(AwolResponse.Error("%3", "LASL", "ERR4", "Device malfunction"), SentKind.SETTING))
    }

    @Test
    fun `after an ERR4, only a reading that isn't the mode sent says it failed`() {
        assertNull(pictureRecheckMessage(sent = "Standard", reading = "Standard"))
        assertEquals(PICTURE_MODE_NOT_SWITCHED_MESSAGE, pictureRecheckMessage(sent = "Standard", reading = "Sports"))
        assertNull(pictureRecheckMessage(sent = null, reading = "Sports"))
    }
```

(Add `import org.junit.Assert.assertNull` if missing.)

- [ ] **Step 2: Run to verify they fail**

Run: `./gradlew testDebugUnitTest --tests '*ProjectorReadingsTest' 2>&1 | grep -E "^e:|FAILED|BUILD" | head -3`
Expected: `Unresolved reference 'Recheck'`.

- [ ] **Step 3: Implement in `ProjectorReadings.kt`.** Add to `sealed interface ReplyEffect` (next to `ShowError`):

```kotlin
    /** Not shown yet: read [command] again and decide then (see pictureRecheckMessage). */
    data class Recheck(val command: String) : ReplyEffect
```

In `replyEffect`, add a branch before the `"PICT" && "ERR2"` one:

```kotlin
        } else if (response.command == "PICT" && response.code == "ERR4") {
            // Some switches that work answer ERR4 anyway (every one on the Max's Home screen,
            // 2026-10-10; Filmmaker in HDR and Sports on a Plus): read the mode back first.
            ReplyEffect.Recheck(response.command)
```

And below `PICTURE_MODE_REFUSED_MESSAGE`'s neighbors (top level in this file):

```kotlin
/** Shown when a picture mode answered ERR4 and the read-back shows it really didn't switch. */
const val PICTURE_MODE_NOT_SWITCHED_MESSAGE = "The projector couldn't switch to that picture mode."

/** How long after an ERR4 to read the picture mode back, so the switch has settled. */
const val PICTURE_RECHECK_DELAY_MS = 1_000L

/** After an ERR4 for [sent], the message for the read-back [reading]: null when it switched (or nothing was sent). */
fun pictureRecheckMessage(sent: String?, reading: String): String? =
    if (sent == null || reading.trim() == sent) null else PICTURE_MODE_NOT_SWITCHED_MESSAGE
```

- [ ] **Step 4: Run the tests to verify they pass** (same command; expect the VM to fail to compile because `when (effect)` is no longer exhaustive — that's Step 5).

- [ ] **Step 5: Wire it in `ConnectionViewModel.kt`.** Next to `cinemaTried`:

```kotlin
    // The last picture mode sent, as sent (after withPictureModeName), for an ERR4's read-back.
    @Volatile private var pictureSent: String? = null
    // Set while an ERR4's delayed read-back is out: the next PICT reading decides (pictureRecheckMessage).
    @Volatile private var pictureRecheckFor: String? = null
```

In `sendSetting`, after `val command = withPictureModeName(setting, usesCinema)`:

```kotlin
        if (command.commandName == "PICT") pictureSent = command.parameter
```

In `connectTo`, next to `cinemaTried = false`:

```kotlin
        pictureSent = null
        pictureRecheckFor = null
```

In the reply handler, just before `when (effect) {`:

```kotlin
                if (command == "PICT" && effect is ReplyEffect.Store) {
                    pictureRecheckFor?.let { sent ->
                        pictureRecheckFor = null
                        pictureRecheckMessage(sent, effect.value)?.let(::showMessage)
                    }
                }
```

And a branch in `when (effect)`:

```kotlin
                    is ReplyEffect.Recheck -> {
                        val sent = pictureSent
                        viewModelScope.launch {
                            delay(PICTURE_RECHECK_DELAY_MS)
                            pictureRecheckFor = sent
                            quietQuery(AwolCommands.PICTURE_MODE_QUERY)
                        }
                    }
```

Add the imports for `PICTURE_RECHECK_DELAY_MS` and `pictureRecheckMessage`.

- [ ] **Step 6: Run all tests and build; commit**

```bash
./gradlew testDebugUnitTest assembleDebug 2>&1 | grep -E "^e:|FAILED|BUILD"
git add app/src/main/java/com/mkonieczki/valerionremote/net/ProjectorReadings.kt app/src/main/java/com/mkonieczki/valerionremote/ui/ConnectionViewModel.kt app/src/test/java/com/mkonieczki/valerionremote/net/ProjectorReadingsTest.kt
git commit -m "Picture modes: an ERR4 is read back first, so switches that worked stay quiet"
```

---

### Task 4: Remember game modes seen on HDMI

**Files:**
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/data/ProjectorPrefs.kt` (new key + flow + save/clear, beside the firmware ones)
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/ConnectionViewModel.kt` (state, load in the prefs `init` block next to `_firmware`, record on PICL Store, clear in `forgetModel`)

**Interfaces:**
- Consumes: `encodeGameSightings`, `decodeGameSightings`, `recordGameSighting` (Task 1).
- Produces: `val gameSightings: StateFlow<Map<PictureGroup, Boolean>>` on `ConnectionViewModel`.

- [ ] **Step 1: `ProjectorPrefs.kt`**

```kotlin
private val PICTURE_GAME_SIGHTINGS_KEY = stringPreferencesKey("picture_game_sightings")
```

```kotlin
    // Per picture format, whether its %3PICL list on HDMI had a game mode (see PictureModeList.kt).
    val savedGameSightings: Flow<String?> = context.projectorDataStore.data.map { it[PICTURE_GAME_SIGHTINGS_KEY] }

    suspend fun saveGameSightings(encoded: String) {
        context.projectorDataStore.edit { it[PICTURE_GAME_SIGHTINGS_KEY] = encoded }
    }

    suspend fun clearGameSightings() {
        context.projectorDataStore.edit { it.remove(PICTURE_GAME_SIGHTINGS_KEY) }
    }
```

- [ ] **Step 2: `ConnectionViewModel.kt` state** (near `_firmware`):

```kotlin
    // Per format, whether this projector listed a game mode on HDMI (see showsGameHint). Saved, cleared with the model.
    private val _gameSightings = MutableStateFlow<Map<PictureGroup, Boolean>>(emptyMap())
    val gameSightings: StateFlow<Map<PictureGroup, Boolean>> = _gameSightings.asStateFlow()
```

Load it after `_firmware.value = prefs.savedProjectorFirmware...`:

```kotlin
            _gameSightings.value = decodeGameSightings(prefs.savedGameSightings.catch { emit(null) }.first())
```

In `when (effect)`'s `is ReplyEffect.Store` branch, after `_readings.update { ... }`:

```kotlin
                        if (effect.command == PICTURE_LIST_READING) rememberGameSighting()
```

New private function next to `rememberFirmware`:

```kotlin
    private fun rememberGameSighting() {
        val now = recordGameSighting(_gameSightings.value, _readings.value.mapValues { it.value.value })
        if (now == _gameSightings.value) return
        _gameSightings.value = now
        viewModelScope.launch {
            try {
                prefs.saveGameSightings(encodeGameSightings(now))
            } catch (e: IOException) {
                // Best-effort: seen again the next time that format plays on HDMI.
            }
        }
    }
```

(`Reading` is `data class Reading(val value: String, val receivedAtMs: Long)` in `ProjectorReadings.kt`.)

In `forgetModel`, add `_gameSightings.value = emptyMap()` and `prefs.clearGameSightings()` inside the existing `try`.

- [ ] **Step 3: Build, run all tests, commit**

```bash
./gradlew testDebugUnitTest assembleDebug 2>&1 | grep -E "^e:|FAILED|BUILD"
git add app/src/main/java/com/mkonieczki/valerionremote/data/ProjectorPrefs.kt app/src/main/java/com/mkonieczki/valerionremote/ui/ConnectionViewModel.kt
git commit -m "Picture modes: remember which formats list a game mode on HDMI"
```

---

### Task 5: The new Picture tab with inline aspect ratio

**Files:**
- Rename: `ui/AspectRatioSheet.kt` → `ui/AspectRatioPanel.kt` (`git mv`), replace `AspectRatioPanel` and delete `AspectRatioSheet`, `SheetKey`, `AspectRatioRowHeight`
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/PictureScreen.kt` (everything after `PictureQueries`)
- Test: `app/src/test/java/com/mkonieczki/valerionremote/ui/CompactLayoutFitTest.kt` (Picture section)

**Interfaces:**
- Consumes: `picturePanelOf`, `showsGameHint`, `GAME_HINT`, `PicturePanel`, `PictureKey` (Task 1); `viewModel.gameSightings` (Task 4); existing `RecessedPanel(modifier, label, tag, highlighted, content)`, `KeyGrid(items, columns, spacing, centerLastRow) { item, keyModifier -> }`, `TextKey(label, onClick, modifier, active, height, fontSize)`, `PanelLabel(text)`, `LockedKeyAlpha`, `LocalKeysDimmed`, `isActive`, `aspectRatioName`, `aspectRatioLocked`, `ASPECT_RATIO_LOCKED_MESSAGE`, `viewModel.sendSetting`, `viewModel.showLockedSetting`, `WideLayoutMinWidth`, `WidePadding`, `BottomScrollFade`, `LabelledPanelChrome` (40dp), `PanelLabelHeight` (16dp), `KeyGridSpacing` (8dp), `VMote.colors`.
- Produces: `internal val PictureTabCompactHeight: Float` (the tallest compact content, for the fit test).

Layout (from the mockup, "Aspect ratio below"):
- Compact (folded): scrolling `Column`, 16dp padding, 12dp gaps: hint row, mode card, aspect card. Keys 48dp tall, 14sp. Mode grid 3 columns (4 when exactly 4 keys); aspect grid 3 columns, anamorphic 4.
- Wide (unfolded, `maxWidth >= WideLayoutMinWidth`): same column, `WidePadding`, 14dp gaps, keys 56dp, 13sp. Mode grid 4 columns; aspect grid 6 columns, anamorphic 4.

- [ ] **Step 1: Write the failing fit tests.** Replace the five `picture…` tests in `CompactLayoutFitTest` with:

```kotlin
    // One mode card (at most 8 modes: 3 rows of 48dp keys, plus its source and game lines) and a
    // locked aspect-ratio card (its line, two rows of ratios, the anamorphic label and row), all at
    // the 48dp touch-target size; nothing shrinks. RecessedPanel spaces its children 8dp apart.
    @Test
    fun `picture's tallest compact layout is 578dp`() {
        // 32 padding + 20 hint + 2x12 gaps
        // + mode card 40 chrome + 18 source + 8 + (3x48 + 2x8) + 8 + 18 game line = 252
        // + aspect card 40 chrome + 18 locked line + 8 + (2x48 + 8) + 8 + 16 label + 8 + 48 = 250
        assertEquals(578f, PictureTabCompactHeight, 0.001f)
    }

    @Test
    fun `picture fits a large phone, a typical phone and the Fold's cover screen`() {
        assertTrue(PictureTabCompactHeight <= large.available)
        assertTrue(PictureTabCompactHeight <= typical.available)
        assertTrue(PictureTabCompactHeight <= foldCover.available)
    }

    // 360x640 leaves 484dp: it scrolls, with the scroll fade as before. Accepted.
    @Test
    fun `picture scrolls on a small phone`() {
        assertFalse(PictureTabCompactHeight <= small.available)
    }
```

Available heights (screen minus 156dp of bars): large 759, typical 624, Fold cover 794, small 484. 1.7 as built scrolled 72dp on a typical phone; this layout fits it.

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew testDebugUnitTest --tests '*CompactLayoutFitTest' 2>&1 | grep -E "^e:|FAILED|BUILD" | head -3`
Expected: `Unresolved reference 'PictureTabCompactHeight'`.

- [ ] **Step 3: Write `AspectRatioPanel.kt`** (after `git mv app/src/main/java/com/mkonieczki/valerionremote/ui/AspectRatioSheet.kt app/src/main/java/com/mkonieczki/valerionremote/ui/AspectRatioPanel.kt`; replace the whole file):

```kotlin
package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.aspectRatioName
import com.mkonieczki.valerionremote.net.isActive
import com.mkonieczki.valerionremote.ui.components.KeyGrid
import com.mkonieczki.valerionremote.ui.components.KeyGridSpacing
import com.mkonieczki.valerionremote.ui.components.LocalKeysDimmed
import com.mkonieczki.valerionremote.ui.components.LockedKeyAlpha
import com.mkonieczki.valerionremote.ui.components.PanelLabel
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.components.TextKey
import com.mkonieczki.valerionremote.ui.theme.VMote

/** The line under the title while aspect ratio is locked (the tap says ASPECT_RATIO_LOCKED_MESSAGE). */
internal const val ASPECT_RATIO_LOCKED_LINE = "Only works while watching an HDMI source."

/**
 * The Picture tab's Aspect ratio card: all ten ratios as keys, the current one lit and named in the
 * title row (VMote never sets a default). While [locked] (see aspectRatioLocked) the title row says
 * "Locked", a line says why, the keys fade like Gamma's locked ones, and a tap goes to [onLockedTap].
 */
@Composable
fun AspectRatioPanel(
    readings: Map<String, String>,
    locked: Boolean,
    wide: Boolean,
    keyHeight: Dp,
    fontSize: TextUnit,
    onSend: (AwolCommand) -> Unit,
    onLockedTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tap: (AwolCommand) -> Unit = { if (locked) onLockedTap() else onSend(it) }
    // Already faded harder while the projector is off (LocalKeysDimmed); fading twice would hide them.
    val fade = if (locked && !LocalKeysDimmed.current) Modifier.alpha(LockedKeyAlpha) else Modifier
    val ratioKey: @Composable (AwolCommand, Modifier) -> Unit = { command, keyModifier ->
        TextKey(command.label, { tap(command) }, keyModifier.then(fade), active = !locked && isActive(command, readings), height = keyHeight, fontSize = fontSize)
    }
    RecessedPanel(
        modifier = modifier,
        label = "Aspect ratio",
        tag = if (locked) "Locked" else aspectRatioName(readings["ASPR"]),
    ) {
        if (locked) {
            Text(
                ASPECT_RATIO_LOCKED_LINE,
                style = MaterialTheme.typography.bodySmall,
                color = VMote.colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
        KeyGrid(AwolCommands.ASPECT_RATIOS, columns = if (wide) 6 else 3, spacing = KeyGridSpacingFor(wide), key = ratioKey)
        PanelLabel("Anamorphic lens")
        KeyGrid(AwolCommands.ASPECT_RATIOS_ANAMORPHIC, columns = 4, spacing = KeyGridSpacingFor(wide), key = ratioKey)
    }
}

/** The gap between option keys: the shared compact spacing folded, 10dp unfolded (as the old mode grids). */
internal fun KeyGridSpacingFor(wide: Boolean): Dp = if (wide) 10.dp else KeyGridSpacing
```

(`KeyGrid`'s item lambda parameter is named `key`. `RecessedPanel`'s tag shows the current ratio in the tag color, where the old row used `colors.secondary`; either is fine.)

- [ ] **Step 4: Rewrite `PictureScreen.kt`** below `PictureQueries` (delete `PictureCompactOuterPadding`, `PictureGroupCount`, `pictureCompactColumns`, `PictureCompactKeyRows`, `PictureCompactFixedHeight`, `ModeGroupPanel` and the sheet code):

```kotlin
// Shows only the playing format's modes (see PictureModeList.kt), then aspect ratio below, folded
// and unfolded alike (spec 2026-10-09, mockup "Aspect ratio below"). Keys stay at the 48dp touch
// target folded (56dp unfolded); a short phone scrolls, with the scroll fade.
private val PicturePadding = 16.dp
private val PictureGap = 12.dp
private const val PictureKeyHeight = 48f
private const val PictureHintHeight = 20f
private const val PictureLineHeight = 18f
private const val PictureMaxModeRows = 3 // 8 modes in 3 columns

/** The tallest compact content: the longest mode list with the game line, and a locked aspect card. */
internal val PictureTabCompactHeight: Float = run {
    val gap = PanelContentGap.value
    val modeGrid = PictureMaxModeRows * PictureKeyHeight + (PictureMaxModeRows - 1) * KeyGridSpacing.value
    val modeCard = LabelledPanelChrome.value + PictureLineHeight + gap + modeGrid + gap + PictureLineHeight
    val ratioGrid = 2 * PictureKeyHeight + KeyGridSpacing.value
    val aspectCard = LabelledPanelChrome.value + PictureLineHeight + gap + ratioGrid + gap + PanelLabelHeight.value + gap + PictureKeyHeight
    PicturePadding.value * 2 + PictureHintHeight + PictureGap.value * 2 + modeCard + aspectCard
}

@Composable
fun PictureScreen(viewModel: ConnectionViewModel) {
    PollWhileVisible(viewModel, PictureQueries)
    val readings by viewModel.statusValues.collectAsState()
    val sightings by viewModel.gameSightings.collectAsState()
    val panel = picturePanelOf(readings)
    val aspectLocked = aspectRatioLocked(readings["INPT"], readings["SINF"])

    // See AdaptiveLayout.kt for the shared 600dp breakpoint and why BoxWithConstraints must
    // sit outside the scrollable Column.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth >= WideLayoutMinWidth
        val keyHeight = if (wide) 56.dp else PictureKeyHeight.dp
        val fontSize = if (wide) 13.sp else 14.sp
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(if (wide) WidePadding else PicturePadding),
            verticalArrangement = Arrangement.spacedBy(if (wide) 14.dp else PictureGap),
        ) {
            PictureHint()
            if (panel == null) {
                NothingPlayingPanel()
            } else {
                PictureModePanel(viewModel, panel, readings, showsGameHint(panel, readings["INPT"], sightings), wide, keyHeight, fontSize)
            }
            AspectRatioPanel(
                readings, aspectLocked, wide, keyHeight, fontSize,
                onSend = { viewModel.sendSetting(it) },
                onLockedTap = { viewModel.showLockedSetting(ASPECT_RATIO_LOCKED_MESSAGE) },
            )
        }
        if (!wide) BottomScrollFade(scrollState)
    }
}

@Composable
private fun PictureHint() {
    val colors = VMote.colors
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = PictureHintHeight.dp).padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).background(colors.accent, CircleShape))
        Text("Showing modes for what's currently playing", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

// The playing format's card: outlined and tagged like the old playing group, its source under the
// title, the projector's own modes (or AWOL's, locked where the projector would refuse them).
@Composable
private fun PictureModePanel(
    viewModel: ConnectionViewModel,
    panel: PicturePanel,
    readings: Map<String, String>,
    gameHint: Boolean,
    wide: Boolean,
    keyHeight: Dp,
    fontSize: TextUnit,
) {
    val colors = VMote.colors
    val columns = when {
        wide -> 4
        panel.keys.size == 4 -> 4
        else -> 3
    }
    RecessedPanel(label = panel.group.label, tag = "● Now playing", highlighted = true) {
        panel.source?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(horizontal = 2.dp))
        }
        KeyGrid(panel.keys, columns = columns, spacing = KeyGridSpacingFor(wide)) { key, keyModifier ->
            val lock = key.lock
            TextKey(
                key.command.label,
                { if (lock != null) viewModel.showLockedSetting(lock) else viewModel.sendSetting(key.command) },
                if (lock != null) keyModifier.alpha(LockedKeyAlpha) else keyModifier,
                active = lock == null && isActive(key.command, readings),
                height = keyHeight,
                fontSize = if (key.command.label == "Energy Saving") energySavingLabelSize(fontSize.value).sp else fontSize,
            )
        }
        if (gameHint) {
            Text(GAME_HINT, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(horizontal = 2.dp))
        }
    }
}

@Composable
private fun NothingPlayingPanel() {
    val colors = VMote.colors
    RecessedPanel(label = "Picture mode") {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("Nothing is playing", style = MaterialTheme.typography.titleSmall)
            Text("Picture modes appear here when something plays.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}
```

Fix up imports (`Alignment`, `Box`, `CircleShape`, `background`, `size`, `heightIn`, `Text`, `MaterialTheme`, `VMote`, `picturePanelOf`, `showsGameHint`, `GAME_HINT`, `PicturePanel`, `PanelLabelHeight`, `energySavingLabelSize`) and remove unused ones (`pictureGroupOf`, `pictureModeLock`, `PictureGroup`, `optionKeyHeight`, `optionKeyLabelSize`, `rememberSaveable`, `mutableStateOf`, `setValue`). Also import `PanelContentGap` (8dp: `RecessedPanel` spaces its children by it) and `KeyGridSpacingFor` (from `AspectRatioPanel.kt`).

- [ ] **Step 5: Run all tests and build**

Run: `./gradlew testDebugUnitTest assembleDebug 2>&1 | grep -E "^e:|^w:|FAILED|BUILD"`
Expected: `BUILD SUCCESSFUL`, no warnings. `grep -rn "AspectRatioSheet\|AspectRatioRowHeight\|PictureCompact" app/src` returns nothing.

- [ ] **Step 6: Commit**

```bash
git add -A app/src
git commit -m "Picture tab: only the playing format's modes, aspect ratio keys inline below"
```

---

### Task 6: The unfolded Remote tab's picture panel follows the list

**Files:**
- Modify: `app/src/main/java/com/mkonieczki/valerionremote/ui/RemoteScreen.kt` (`PictureModePanel`, ~line 263-290)

**Interfaces:**
- Consumes: `picturePanelOf`, `PicturePanel`, `PictureKey` (Task 1).

- [ ] **Step 1: Replace the body of RemoteScreen's `PictureModePanel`:**

```kotlin
// Shows only the playing format's modes, from the projector's list when it gives one (see
// PictureModeList.kt). When nothing says what's playing, keep showing the last card rather than
// jumping to SDR. A fallback mode the projector would refuse fades and says why.
@Composable
private fun PictureModePanel(viewModel: ConnectionViewModel, readings: Map<String, String>, modifier: Modifier) {
    val detected = picturePanelOf(readings)
    var last by remember { mutableStateOf<PicturePanel?>(null) }
    LaunchedEffect(detected) { if (detected != null) last = detected }
    val panel = detected ?: last
    RecessedPanel(modifier = modifier, label = "Picture mode", tag = panel?.let { "${it.group.label} modes" }) {
        if (panel != null) {
            KeyGrid(panel.keys, columns = 4) { key, keyModifier ->
                val lock = key.lock
                TextKey(
                    key.command.label,
                    { if (lock != null) viewModel.showLockedSetting(lock) else viewModel.sendSetting(key.command) },
                    if (lock != null) keyModifier.alpha(LockedKeyAlpha) else keyModifier,
                    active = lock == null && isActive(key.command, readings),
                    fontSize = if (key.command.label == "Energy Saving") energySavingLabelSize(13f).sp else 13.sp,
                )
            }
        }
    }
}
```

(`rememberSaveable` can't hold a `PicturePanel`; plain `remember` is right here. Keep the existing `energySavingLast()` helper only if something else still uses it: `grep -rn "energySavingLast" app/src`; delete it and its test if not.)

- [ ] **Step 2: Run all tests and build; commit**

```bash
./gradlew testDebugUnitTest assembleDebug 2>&1 | grep -E "^e:|^w:|FAILED|BUILD"
git add -A app/src
git commit -m "Remote tab: the picture panel shows the projector's own modes"
```

---

### Task 7: Check it on the emulators (stand-in projector)

**Files:** none committed (scratchpad stand-in).

- [ ] **Step 1: Recreate the stand-in** in the session scratchpad as `fakeproj.py`: TCP 4352, greets `PJLINK 0 \r`, answers each CR-terminated command; UDP 4352 answers `%2SRCH` with `%2ACKN=VisionMaster Max`. State: `POWR=1`, `INPT`, `SINF`, `PICT`, `ASPR=3`, `PICL` chosen per scenario; `%3PICT <name>` sets PICT and answers `OK` (or `ERR4` for `Sports`, to exercise Task 3), `%3ASPR n` sets ASPR. Scenarios (switch with a command-line argument): every row of the spec's "What we measured" table plus the Plus HDR list and "no PICL" (answers `%3PICL=ERR1`).
- [ ] **Step 2: Install on emulators only** (`adb -s emulator-5554 install -r …`, same for `emulator-5556`), point VMote Dev at the Mac's LAN IP, and check each scenario folded (BigPhone 360×780) and unfolded (Fold emulator inner screen) against the mockup: hint, title, source, keys in order, lit key, game line, aspect lock line, nothing-playing card (no PICL, no PICT). Tap Sports in the ERR4 scenario: no message; make the stand-in keep the old mode on ERR4: one "couldn't switch" message.
- [ ] **Step 3: Report** screenshots of SDR built-in, HDR HDMI and Plus HDR (folded + unfolded) to the main session for the user. Do NOT install on the phone.

---

### Task 8 (after the user has tested on the Fold): store listing and tester email

**Files:**
- Modify: `docs/play-store/listing.md` (the "Locked, with the reason" picture-modes line)
- Replace: `docs/play-store/graphics/screenshots/phone_2_picture.png`, `tablet_3_picture.png` (same framing as the existing ones; headline "Your projector's picture modes, for what's playing")
- Modify: `docs/marketing/tester-emails/2026-10-1.7/vmote-1.7-email.html` ("Picture modes that explain themselves" section → the mockup's "Picture modes for what's playing" text, new screenshot uploaded to the vmote-privacy GitHub Pages repo, question box)

- [ ] **Step 1:** Draft the listing line and email text, show the user, apply after approval (US English; grep for "colour").
- [ ] **Step 2:** Make the screenshots from the stand-in (HDR HDMI scenario), show the user, commit after approval.
