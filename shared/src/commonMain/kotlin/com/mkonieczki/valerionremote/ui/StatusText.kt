package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.LASER_LUMINANCE_MAX
import com.mkonieczki.valerionremote.net.ProjectorAvailability
import com.mkonieczki.valerionremote.net.formatFanSpeeds
import com.mkonieczki.valerionremote.net.formatSignalAudio
import com.mkonieczki.valerionremote.net.formatSignalFormat
import com.mkonieczki.valerionremote.net.formatSignalInfo
import com.mkonieczki.valerionremote.net.formatTemperatures
import com.mkonieczki.valerionremote.net.parameter
import com.mkonieczki.valerionremote.net.signalSummary

/** How a reading is worded on screen, by command name ("INPT" "31" -> "HDMI 1"). */
fun friendlyValue(code: String, raw: String): String = when (code) {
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
    "MOTN" -> AwolCommands.MOTION_ENHANCEMENTS.firstOrNull { it.parameter == raw }?.label ?: raw
    else -> raw
}

/** The Status tab's Format row: the picture's format, read from the Signal (%3SINF) reply. */
const val FORMAT_ROW = "FORMAT"

/** The Status tab's Audio row: the sound's format, read from the same Signal (%3SINF) reply. */
const val AUDIO_ROW = "AUDIO"

/** What a value shows when there is no fresh reading of it. */
const val NO_VALUE = "—"

/**
 * The worded reading for [code], or [NO_VALUE] when there is no fresh one. With nothing playing,
 * Format and Audio say "No signal" as Signal does, so they don't look like the projector is off
 * (user 2026-10-27).
 */
fun Map<String, String>.shown(code: String): String =
    when (code) {
        FORMAT_ROW -> this["SINF"]?.let { formatSignalFormat(it) ?: noSignalOrNull(it) } ?: NO_VALUE
        AUDIO_ROW -> this["SINF"]?.let { formatSignalAudio(it) ?: noSignalOrNull(it) } ?: NO_VALUE
        else -> this[code]?.let { friendlyValue(code, it) } ?: NO_VALUE
    }

// "No signal" when the Signal reply says nothing is playing; null for a reply it can't read.
private fun noSignalOrNull(signal: String): String? =
    formatSignalInfo(signal).takeIf { it == "No signal" }

/** The Status tab's Now playing card: what's playing, or why nothing is. */
sealed interface NowPlaying {
    /** A picture is coming in: [headline] like "4K HDR10", [subtitle] like "24 Hz · HDR Theater". */
    data class Playing(val headline: String, val subtitle: String, val audio: String?, val details: List<String>) : NowPlaying

    /** On, but nothing is playing: "No signal", or the projector's own home screen. */
    data class Idle(val headline: String, val subtitle: String?) : NowPlaying
}

/**
 * The Now playing card for these readings, or null when it isn't shown: whenever the projector
 * isn't On (the banner above the tabs says why), before the Signal reading arrives, or with a
 * Signal reply that isn't the documented shape.
 */
fun nowPlaying(values: Map<String, String>, availability: ProjectorAvailability): NowPlaying? {
    if (availability != ProjectorAvailability.On) return null
    val signal = values["SINF"] ?: return null
    signalSummary(signal)?.let { summary ->
        val pictureMode = values.shown("PICT").takeIf { it != NO_VALUE }
        return NowPlaying.Playing(
            headline = summary.headline,
            subtitle = listOfNotNull(summary.refreshRate, pictureMode).joinToString(" · "),
            audio = summary.audio,
            details = summary.details,
        )
    }
    if (formatSignalInfo(signal) != "No signal") return null
    val input = values.shown("INPT").takeIf { it != NO_VALUE }
    // The projector reports no signal on its own home screen; that's not something to fix.
    if (input == "Home") return NowPlaying.Idle("Home screen", null)
    return NowPlaying.Idle("No signal", input?.let { "Nothing is coming in on $it" })
}
