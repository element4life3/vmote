package com.mkonieczki.valerionremote.net

// Turns the raw status replies into something readable. Only what the AWOL Link response sheet
// actually documents is interpreted: %3FANS and %3TEMP are per-sensor lists (unused sensors
// report 0; AWOL support named %3TEMP's first two) and %3SINF is six fields, decoded with the code
// tables AWOL support sent on 2026-10-16 (docs/protocol/awol-link-sinf-codes.csv).
//
// Values that don't look like the documented shape are returned unchanged: showing something
// unexpected beats hiding it behind a label that may be wrong.

private fun sensorValues(raw: String): List<Int>? =
    raw.trim().takeIf { it.isNotEmpty() }
        ?.split(" ")
        ?.map { it.toIntOrNull() ?: return null }

/** e.g. "1620 1590 0 0 0 0 0" -> "1620, 1590 rpm"; null when no sensor reports. */
fun formatFanSpeeds(raw: String): String? {
    val values = sensorValues(raw) ?: return raw.ifBlank { null }
    val reporting = values.filter { it != 0 }
    return if (reporting.isEmpty()) null else reporting.joinToString(", ") + " rpm"
}

// What %3TEMP's values measure, by position (AWOL support, 2026-09-29); the rest are unassigned.
private val TEMPERATURE_NAMES = listOf("Ambient", "Laser")

/**
 * e.g. "30 47 0 0 0 0 0" -> "Ambient 30 °C · Laser 47 °C"; null when no sensor reports. A reading
 * of 0 is a sensor not reporting and is left out; values beyond the named ones are shown unnamed.
 *
 * The sheet doesn't state a unit; °C is the only plausible reading for a projector reporting
 * values in the 30-50 range.
 */
fun formatTemperatures(raw: String): String? {
    val values = sensorValues(raw) ?: return raw.ifBlank { null }
    val reporting = values.mapIndexedNotNull { i, value ->
        if (value == 0) null else listOfNotNull(TEMPERATURE_NAMES.getOrNull(i), "$value °C").joinToString(" ")
    }
    return if (reporting.isEmpty()) null else reporting.joinToString(" · ")
}

// "3840*2160p@60Hz": width, height, p/i, refresh rate (sometimes fractional, e.g. 23.976).
private val VIDEO_FORMAT = Regex("""^(\d+)\*(\d+)([pi])@(\d+(?:\.\d+)?)Hz$""")

/**
 * e.g. "3840*2160p@60Hz 1 10 2 1 1" -> "3840×2160 · 60 Hz" (interlaced keeps its "i":
 * "1920×1080i · 50 Hz"); "No signal" when nothing is playing.
 */
fun formatSignalInfo(raw: String): String? {
    val videoFormat = raw.trim().substringBefore(" ")
    // "255" is the sheet's "no information". On its own Home screen the Max sends 0*0p@0Hz and a
    // Pro2 00p@0Hz (Hattan, 2026-10-30), so any 0 Hz rate means no picture.
    val noSignal = videoFormat.isEmpty() ||
        videoFormat == "255" ||
        videoFormat.startsWith("0*0p") ||
        videoFormat.endsWith("@0Hz")
    if (noSignal) return "No signal"
    val match = VIDEO_FORMAT.matchEntire(videoFormat) ?: return videoFormat
    val (width, height, scan, rate) = match.destructured
    val interlaced = if (scan == "i") "i" else ""
    return "$width×$height$interlaced · $rate Hz"
}

// %3SINF's codes from AWOL's table (2026-10-16). The HDR, depth and format codes match what was
// measured on a Visionmaster Max on 2026-09-29 (streaming apps, Kodi, and a UHD Blu-ray player
// switched through each depth and format). 255 is "Unavailable" in every field, so it's left out.
private val HDR_FORMATS = mapOf("0" to "SDR", "1" to "HDR10", "2" to "HLG", "3" to "HDR10+", "4" to "Dolby Vision")
private val COLOUR_DEPTHS = mapOf("0" to "6-bit", "1" to "8-bit", "2" to "10-bit", "3" to "12-bit", "4" to "16-bit")
private val COLOUR_FORMATS = mapOf("0" to "4:2:0", "1" to "4:2:2", "2" to "4:4:4", "3" to "RGB")
private val COLOUR_PRIMARIES = mapOf("0" to "BT.709", "1" to "DCI-P3", "2" to "BT.2020")
private val AUDIO_FORMATS = mapOf(
    "0" to "PCM", "1" to "AAC", "2" to "HE-AAC", "3" to "Dolby Audio", "4" to "Dolby Atmos",
    "5" to "DTS", "6" to "DTS-HD", "7" to "DTS:X", "8" to "MP3", "9" to "FLAC", "10" to "WMA",
    "11" to "MPEG", "12" to "Other", "13" to "Multiple tracks",
)
private const val DOLBY_VISION = "4"
private const val YCBCR_422 = "1"

/** The playing format's name ("SDR", "HDR10", ...) from a %3SINF reply; null with no signal or an unmeasured code. */
internal fun hdrFormatName(raw: String?): String? {
    if (raw == null) return null
    val fields = raw.trim().split(Regex("\\s+"))
    if (fields.size < 6 || formatSignalInfo(raw) == "No signal") return null
    return HDR_FORMATS[fields[4]]
}

/**
 * The picture's format from a %3SINF reply, e.g. "3840*2160p@24Hz 6 3 2 1 2" -> "HDR10 · 12-bit ·
 * 4:4:4 · BT.2020"; null with nothing playing. Dolby Vision is named alone: over HDMI it travels inside an
 * 8-bit RGB signal, and depth and format describe that carrier. With 4:2:2 the depth is left out:
 * the projector always reports 8-bit for it. Codes not measured yet are left out, not guessed.
 */
fun formatSignalFormat(raw: String): String? {
    val fields = raw.trim().split(Regex("\\s+"))
    if (fields.size < 6) return null
    if (formatSignalInfo(raw) == "No signal") return null
    val (depth, colourFormat, hdr) = Triple(fields[2], fields[3], fields[4])
    // Dolby Vision's primaries are the carrier's too (AWOL's own Dolby Vision example reads BT.709).
    if (hdr == DOLBY_VISION) return HDR_FORMATS.getValue(DOLBY_VISION)
    val parts = listOfNotNull(
        HDR_FORMATS[hdr],
        COLOUR_DEPTHS[depth]?.takeIf { colourFormat != YCBCR_422 },
        COLOUR_FORMATS[colourFormat],
        COLOUR_PRIMARIES[fields[5]],
    )
    return parts.ifEmpty { null }?.joinToString(" · ")
}

/**
 * The sound's format from a %3SINF reply, e.g. "3840*2160p@24Hz 6 3 2 1 2" -> "DTS-HD"; null with
 * nothing playing, "Unavailable" (255), or a code outside AWOL's table. Shown as the projector
 * reports it: a Dolby Vision + Atmos stream read 3 (Dolby Audio), not 4.
 */
fun formatSignalAudio(raw: String): String? {
    val fields = raw.trim().split(Regex("\\s+"))
    if (fields.size < 6 || formatSignalInfo(raw) == "No signal") return null
    return AUDIO_FORMATS[fields[1]]
}

// Everyday names by picture height: 2160 is "4K" whether 3840 or 4096 wide.
private val RESOLUTION_NAMES = mapOf(4320 to "8K", 2160 to "4K")
private val LINE_COUNT_NAMES = setOf(1440, 1080, 720, 576, 480)

/** e.g. 3840×2160 -> "4K", 1920×1080 interlaced -> "1080i"; anything unusual as "1366×768". */
fun resolutionName(width: Int, height: Int, interlaced: Boolean): String {
    RESOLUTION_NAMES[height]?.let { return it }
    if (height in LINE_COUNT_NAMES) return "$height" + if (interlaced) "i" else "p"
    return "$width×$height" + if (interlaced) "i" else ""
}

/**
 * What's playing, in short, for the Status tab's Now playing card: [headline] like "4K HDR10",
 * the [refreshRate], the [audio] format, and the picture [details] (depth and primaries).
 */
data class SignalSummary(
    val headline: String,
    val refreshRate: String,
    val audio: String?,
    val details: List<String>,
)

/**
 * The Now playing card's summary of a %3SINF reply; null with nothing playing or a reply that
 * isn't the documented shape (the Signal row still shows it as it came). The same rules as
 * [formatSignalFormat]: Dolby Vision has no depth or primaries of its own, 4:2:2 always reports
 * 8-bit, and codes not in AWOL's table are left out.
 */
fun signalSummary(raw: String): SignalSummary? {
    val fields = raw.trim().split(Regex("\\s+"))
    if (fields.size < 6 || formatSignalInfo(raw) == "No signal") return null
    val match = VIDEO_FORMAT.matchEntire(fields[0]) ?: return null
    val (width, height, scan, rate) = match.destructured
    val (audio, depth, colourFormat, hdr, primaries) = fields.drop(1)
    val resolution = resolutionName(width.toInt(), height.toInt(), interlaced = scan == "i")
    val details = if (hdr == DOLBY_VISION) emptyList() else listOfNotNull(
        COLOUR_DEPTHS[depth]?.takeIf { colourFormat != YCBCR_422 },
        COLOUR_PRIMARIES[primaries],
    )
    return SignalSummary(
        headline = listOfNotNull(resolution, HDR_FORMATS[hdr]).joinToString(" "),
        refreshRate = "$rate Hz",
        audio = AUDIO_FORMATS[audio],
        details = details,
    )
}
