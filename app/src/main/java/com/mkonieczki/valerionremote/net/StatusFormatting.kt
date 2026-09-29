package com.mkonieczki.valerionremote.net

// Turns the raw status replies into something readable. Only what the AWOL Link response sheet
// actually documents is interpreted: %3FANS and %3TEMP are per-sensor lists (unused sensors
// report 0; AWOL support named %3TEMP's first two) and %3SINF is six fields, of which only the first (video format) is human-readable
// — the sheet gives no code tables for audio format, colour depth, colour format, HDR format
// or colour space, so those are not shown rather than guessed at.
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
