package com.mkonieczki.valerionremote.net

// Aspect ratio (%3ASPR), measured on the user's VisionMaster Max (firmware Q0718, 2026-10-07).
// All ten values set fine on an HDMI input with a signal. On the Home screen input (INPT 30, SINF
// "0*0p@0Hz ...") the projector refuses changes: another value answers ERR2 and re-sending the
// current one ERR3. So it is locked unless an HDMI source is playing.

const val ASPECT_RATIO_LOCKED_MESSAGE = "Aspect ratio can only be changed while watching an HDMI source."

private val ASPECT_RATIO_NAMES = listOf(
    "Auto", "4:3", "Zoom", "16:9", "21:9", "32:9",
    "Anamorphic 16:9", "Anamorphic 2.39:1", "Anamorphic 1.85:1", "Anamorphic 2.0:1",
)

/** The full name of an %3ASPR reading ("3" -> "16:9", "6" -> "Anamorphic 16:9"); null for no reading or a value outside 0-9. */
fun aspectRatioName(reading: String?): String? = reading?.toIntOrNull()?.let(ASPECT_RATIO_NAMES::getOrNull)

private val HDMI_INPUTS = setOf("31", "32", "33")

/**
 * Whether the projector will refuse aspect ratio changes: the input ([input], an %1INPT reading)
 * isn't HDMI 1-3, or the %3SINF reply says there is no signal. Like the Gamma lock
 * (AdvancedLocks.kt) it only locks on what a reading says: with no reading yet (or an SINF that
 * doesn't parse) nothing is locked, so VMote never hides a control that may work. A set that is
 * refused anyway shows the same message (see replyEffect).
 */
fun aspectRatioLocked(input: String?, signalInfo: String?): Boolean {
    if (input != null && input.trim() !in HDMI_INPUTS) return true
    return signalInfo != null && formatSignalInfo(signalInfo) == "No signal"
}
