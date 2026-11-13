package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.MacReading
import com.mkonieczki.valerionremote.net.WakeOnLan

/** What the MAC sheet is showing (docs/superpowers/specs/2026-09-28-mac-scan-design.md). */
sealed interface MacSheetMode {
    /** The form; [scannedMac] is what a scan filled in (for the "Scanned" note), null if typed. */
    data class Form(val scannedMac: String? = null) : MacSheetMode

    /** The camera, reading. */
    data object Scanning : MacSheetMode

    /** Several addresses and no telling which: the user taps one. */
    data class Choosing(val macs: List<String>) : MacSheetMode

    /** Camera permission refused; [canAsk] false once Android won't ask again (then: settings). */
    data class CameraBlocked(val canAsk: Boolean) : MacSheetMode

    /** Play services' text reader isn't there (not downloaded yet, or no Play services). */
    data object ReaderUnavailable : MacSheetMode
}

enum class ScanHint { LOOKING, SLOW, NEEDS_LABEL }

/** After this long scanning without a result, the hint suggests moving closer. */
const val SLOW_SCAN_MS: Long = 10_000

/** The hint over the camera: the missing label is the more useful thing to say. */
fun scanHint(slow: Boolean, sawUnlabelled: Boolean): ScanHint = when {
    sawUnlabelled -> ScanHint.NEEDS_LABEL
    slow -> ScanHint.SLOW
    else -> ScanHint.LOOKING
}

fun scanHintText(hint: ScanHint): String = when (hint) {
    ScanHint.LOOKING -> "Looking for the address…"
    ScanHint.SLOW -> "Can't read it yet: move a little closer and hold your device steady"
    ScanHint.NEEDS_LABEL -> "Include the \"Device MAC address\" label in the picture"
}

/** Where a stable reading takes the sheet; null to keep scanning. */
fun modeAfterReading(reading: MacReading): MacSheetMode? = when (reading) {
    is MacReading.Found -> MacSheetMode.Form(scannedMac = reading.mac)
    is MacReading.Choose -> MacSheetMode.Choosing(reading.macs)
    MacReading.Unlabelled, MacReading.Nothing -> null
}

/** Whether to show "Scanned. Check it matches, then save." — only while the field is unedited. */
fun showScannedNote(mode: MacSheetMode, input: String): Boolean =
    mode is MacSheetMode.Form && mode.scannedMac != null && WakeOnLan.normalizeMac(input) == mode.scannedMac

// The mode as plain strings, so it survives the activity being recreated (fold/unfold, rotation)
// — resetting it lost a scan in progress, the "Scanned" note or the choices.
fun MacSheetMode.toSaved(): List<String> = when (this) {
    is MacSheetMode.Form -> listOfNotNull("form", scannedMac)
    MacSheetMode.Scanning -> listOf("scanning")
    is MacSheetMode.Choosing -> listOf("choosing") + macs
    is MacSheetMode.CameraBlocked -> listOf("blocked", canAsk.toString())
    MacSheetMode.ReaderUnavailable -> listOf("unavailable")
}

/** [toSaved] reversed; anything unreadable is the plain form. */
fun macSheetModeFromSaved(saved: List<String>): MacSheetMode = when (saved.firstOrNull()) {
    "form" -> MacSheetMode.Form(saved.getOrNull(1))
    "scanning" -> MacSheetMode.Scanning
    "choosing" -> MacSheetMode.Choosing(saved.drop(1))
    "blocked" -> MacSheetMode.CameraBlocked(canAsk = saved.getOrNull(1) == "true")
    "unavailable" -> MacSheetMode.ReaderUnavailable
    else -> MacSheetMode.Form()
}
