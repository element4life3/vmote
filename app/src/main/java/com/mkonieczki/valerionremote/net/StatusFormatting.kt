package com.mkonieczki.valerionremote.net

// Turns the raw status replies into something readable. Only what the AWOL Link response sheet
// actually documents is interpreted: %3FANS and %3TEMP are per-sensor lists (unused sensors
// report 0; AWOL support named %3TEMP's first two) and %3SINF is six fields. The sheet gives no
// code tables for them; the HDR format, colour depth and colour format were measured
// (formatSignalFormat), while audio format and colour space are still not shown rather than guessed.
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

// %3SINF's HDR-format, colour-depth and colour-format codes, measured on a Visionmaster Max
// (2026-09-29): streaming apps, Kodi, and a Sony UHD Blu-ray player whose HDMI output was switched
// through each depth and format. Valerion's sheet has no tables for them yet.
private val HDR_FORMATS = mapOf("0" to "SDR", "1" to "HDR10", "2" to "HLG", "3" to "HDR10+", "4" to "Dolby Vision")
private val COLOUR_DEPTHS = mapOf("1" to "8-bit", "2" to "10-bit", "3" to "12-bit")
private val COLOUR_FORMATS = mapOf("0" to "4:2:0", "1" to "4:2:2", "2" to "4:4:4", "3" to "RGB")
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
 * 4:4:4"; null with nothing playing. Dolby Vision is named alone: over HDMI it travels inside an
 * 8-bit RGB signal, and depth and format describe that carrier. With 4:2:2 the depth is left out:
 * the projector always reports 8-bit for it. Codes not measured yet are left out, not guessed.
 */
fun formatSignalFormat(raw: String): String? {
    val fields = raw.trim().split(Regex("\\s+"))
    if (fields.size < 6) return null
    if (formatSignalInfo(raw) == "No signal") return null
    val (depth, colourFormat, hdr) = Triple(fields[2], fields[3], fields[4])
    if (hdr == DOLBY_VISION) return HDR_FORMATS.getValue(DOLBY_VISION)
    val parts = listOfNotNull(
        HDR_FORMATS[hdr],
        COLOUR_DEPTHS[depth]?.takeIf { colourFormat != YCBCR_422 },
        COLOUR_FORMATS[colourFormat],
    )
    return parts.ifEmpty { null }?.joinToString(" · ")
}
