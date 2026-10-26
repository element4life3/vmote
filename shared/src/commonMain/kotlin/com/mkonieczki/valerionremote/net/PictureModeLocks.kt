package com.mkonieczki.valerionremote.net

// Which picture modes the projector will refuse. Measured on the user's Visionmaster Max
// (2026-10-05): it only takes modes from the group for what's playing (during Dolby Vision, SDR
// "Theater" and "HDR Theater" answered ERR2), and the built-in apps refused every game mode, also
// within the playing group (PC/Game on the Home screen input, HDR Game, Dolby Vision Game). Game
// modes on an HDMI source were never refused, so they stay open there. Like AdvancedLocks.kt, an
// unknown reading locks nothing, so VMote never hides a mode that works.

/** Shown when the projector refuses a picture mode VMote didn't see coming (a lagging reading). */
const val PICTURE_MODE_REFUSED_MESSAGE = "That picture mode isn't available for what's playing"

private val HDMI_INPUT_READINGS = setOf("31", "32", "33")

private fun AwolCommand.isGameMode(): Boolean = parameter.endsWith("Game")

/**
 * Why [command] (a picture mode) can't be chosen while [nowPlaying] plays on [input] (an %1INPT
 * reading), or null when it can.
 */
fun pictureModeLock(command: AwolCommand, nowPlaying: PictureGroup?, input: String?): String? {
    val group = PictureGroup.entries.firstOrNull { command in it.modes }
    if (group != null && nowPlaying != null && group != nowPlaying) {
        return "${group.label} modes only work while ${group.label} is playing"
    }
    if (command.isGameMode() && input != null && input.trim() !in HDMI_INPUT_READINGS) {
        return "Game modes only work with an HDMI source"
    }
    return null
}
