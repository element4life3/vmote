package com.mkonieczki.valerionremote.net

// The Picture tab's modes, from the projector itself. Measured on the user's VisionMaster Max
// (firmware Q0718, 2026-10-09/10): %3PICL ? lists only the modes usable right now, in the
// projector's menu order and under its own names, for the playing format only. Built-in apps
// leave out every game mode; the Home screen with no signal lists SDR's. Names keep their format
// prefix ("HDR Theater", "Dolby Vision Dark", "HDR10+ Vivid") except FILMMAKER MODE and IMAX Mode.
// A VisionMaster Plus calls Vivid "Dynamic" and Theater "Cinema" (tester Joe, 2026-10-09), so VMote
// shows and sends whatever the list says. With no list (an error, or firmware without PICL), it
// falls back to AWOL's sheet and the locks in PictureModeLocks.kt.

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
        return PicturePanel(
            pictureListGroup(names),
            source,
            names.map { PictureKey(pictureModeCommand(it), null) },
            fromProjector = true,
        )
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
    val input = readings["INPT"]?.trim() ?: return s
    if (input !in HDMI_INPUTS) return s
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

/**
 * The card to show for [current], given the [last] one shown. While the projector is [powerOn], a
 * missing or fallback reading (the round's replies arrive one by one) keeps the last card, and
 * the projector's own list is not swapped for AWOL's modes in the meantime; off, only [current].
 */
fun panelToShow(current: PicturePanel?, last: PicturePanel?, powerOn: Boolean): PicturePanel? = when {
    !powerOn -> current
    // 2026-10-10: PICT arrives before PICL, so the fallback shows for a moment; the list is back within the round.
    last?.fromProjector == true && current?.fromProjector == false -> last
    else -> current ?: last
}
