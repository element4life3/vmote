package com.mkonieczki.valerionremote.net

// Reading the MAC address off the projector's Status page with the camera
// (docs/superpowers/specs/2026-09-28-mac-scan-design.md). The page lists, each label above its
// value, "IP address", "Device MAC address" and "Bluetooth address" — and the Bluetooth address
// is MAC-shaped too, so an address only counts when its label says MAC.

/** One line of text the camera's text reader found, with its box in image pixels. */
data class ScannedLine(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val height: Int get() = bottom - top
}

/** What one camera frame says about the MAC address. */
sealed interface MacReading {
    /** One address labelled as the device's MAC. */
    data class Found(val mac: String) : MacReading

    /** Several possible addresses (distinct, sorted) and no way to tell which: the user picks. */
    data class Choose(val macs: List<String>) : MacReading

    /** A single address with no label in view: it might be the Bluetooth one, so keep looking. */
    data object Unlabelled : MacReading

    data object Nothing : MacReading
}

// Characters OCR mistakes for hex digits. Only corrected inside something MAC-shaped; hex letters
// (including B/b) are never touched.
private val LOOKALIKES = mapOf(
    'O' to '0', 'o' to '0',
    'I' to '1', 'i' to '1', 'l' to '1', '|' to '1', '!' to '1',
    'S' to '5', 's' to '5',
    'Z' to '2', 'z' to '2',
)
private const val MAC_CHAR = "[0-9A-Fa-fOoIil|!SsZz]"
private const val EDGE_BEFORE = "(?<![0-9A-Za-z|!])"
private const val EDGE_AFTER = "(?![0-9A-Za-z|!])"
// Six pairs with a separator (OCR sometimes reads ':' as '.' or a space), or twelve in a row.
private val SEPARATED = Regex("$EDGE_BEFORE$MAC_CHAR{2}(?:[:.\\- ]$MAC_CHAR{2}){5}$EDGE_AFTER")
private val CONTIGUOUS = Regex("$EDGE_BEFORE$MAC_CHAR{12}$EDGE_AFTER")
private val BT = Regex("\\bbt\\b")

private data class Candidate(val mac: String, val line: ScannedLine, val prefix: String)

private enum class Label { DEVICE, BLUETOOTH, NONE }

private fun candidates(line: ScannedLine): List<Candidate> {
    val found = mutableListOf<Candidate>()
    val taken = mutableListOf<IntRange>()
    for (regex in listOf(SEPARATED, CONTIGUOUS)) {
        for (match in regex.findAll(line.text)) {
            if (taken.any { it.first <= match.range.last && match.range.first <= it.last }) continue
            val corrected = match.value.map { LOOKALIKES[it] ?: it }.joinToString("").replace(" ", "")
            val mac = WakeOnLan.normalizeMac(corrected) ?: continue
            taken += match.range
            found += Candidate(mac, line, line.text.substring(0, match.range.first))
        }
    }
    return found
}

private fun labelOf(text: String): Label {
    val lower = text.lowercase()
    return when {
        "bluetooth" in lower || BT.containsMatchIn(lower) -> Label.BLUETOOTH
        "mac" in lower -> Label.DEVICE
        else -> Label.NONE
    }
}

// The candidate's label: text before it on its own line ("MAC address: b8:…"), else a line to its
// left on the same row, else the nearest line above it (overlapping horizontally, within two line
// heights) — the Status page's layout.
private fun labelFor(candidate: Candidate, lines: List<ScannedLine>): Label {
    labelOf(candidate.prefix).takeIf { it != Label.NONE }?.let { return it }
    val own = candidate.line
    val others = lines.filter { it !== own }
    val left = others
        .filter { it.right <= own.left + own.height && it.top < own.bottom && own.top < it.bottom }
        .maxByOrNull { it.right }
    if (left != null) labelOf(left.text).takeIf { it != Label.NONE }?.let { return it }
    val above = others
        .filter {
            it.bottom <= own.top + own.height / 2 &&
                own.top - it.bottom <= own.height * 2 &&
                it.left < own.right && own.left < it.right
        }
        .maxByOrNull { it.bottom }
    return above?.let { labelOf(it.text) } ?: Label.NONE
}

/** What [lines] (one frame's text) say about the device's MAC address; see [MacReading]. */
fun readMac(lines: List<ScannedLine>): MacReading {
    val labelled = lines.flatMap(::candidates).map { it.mac to labelFor(it, lines) }
    val bluetooth = labelled.filter { it.second == Label.BLUETOOTH }.map { it.first }.toSet()
    val device = labelled.filter { it.second == Label.DEVICE }.map { it.first }
        .filter { it !in bluetooth }.distinct().sorted()
    val unlabelled = labelled.filter { it.second == Label.NONE }.map { it.first }
        .filter { it !in bluetooth && it !in device }.distinct().sorted()
    return when {
        device.size == 1 -> MacReading.Found(device.single())
        device.size > 1 -> MacReading.Choose(device)
        unlabelled.size >= 2 -> MacReading.Choose(unlabelled)
        unlabelled.size == 1 -> MacReading.Unlabelled
        else -> MacReading.Nothing
    }
}

/**
 * Accepts a [MacReading.Found] or [MacReading.Choose] only once two frames in a row agree on it,
 * so a one-frame misread never fills the field.
 */
class MacScanStabilizer {
    private var previous: MacReading? = null

    /** The reading once it's stable, otherwise null. */
    fun accept(reading: MacReading): MacReading? {
        val stable = reading.takeIf { (it is MacReading.Found || it is MacReading.Choose) && it == previous }
        previous = reading
        return stable
    }
}
