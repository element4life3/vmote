package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.MacReading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MacScanModeTest {

    @Test
    fun `a found address goes back to the form, remembering it was scanned`() {
        assertEquals(MacSheetMode.Form("b8:d8:2d:ad:2b:b6"), modeAfterReading(MacReading.Found("b8:d8:2d:ad:2b:b6")))
    }

    @Test
    fun `a choice shows the choices`() {
        val macs = listOf("b8:d8:2d:ad:2b:b6", "b8:d8:2d:ad:2b:b7")
        assertEquals(MacSheetMode.Choosing(macs), modeAfterReading(MacReading.Choose(macs)))
    }

    @Test
    fun `anything else keeps scanning`() {
        assertNull(modeAfterReading(MacReading.Unlabelled))
        assertNull(modeAfterReading(MacReading.Nothing))
    }

    @Test
    fun `the scanned note shows while the field still holds the scanned address`() {
        val mode = MacSheetMode.Form("b8:d8:2d:ad:2b:b6")
        assertEquals(true, showScannedNote(mode, "b8:d8:2d:ad:2b:b6"))
        assertEquals(true, showScannedNote(mode, "B8-D8-2D-AD-2B-B6"))  // same address, other spelling
        assertEquals(false, showScannedNote(mode, "b8:d8:2d:ad:2b:b"))   // edited
        assertEquals(false, showScannedNote(MacSheetMode.Form(), "b8:d8:2d:ad:2b:b6"))  // typed, not scanned
    }

    @Test
    fun `the hint asks for the label first, then for patience`() {
        assertEquals(ScanHint.LOOKING, scanHint(slow = false, sawUnlabelled = false))
        assertEquals(ScanHint.SLOW, scanHint(slow = true, sawUnlabelled = false))
        assertEquals(ScanHint.NEEDS_LABEL, scanHint(slow = true, sawUnlabelled = true))
        assertEquals(ScanHint.NEEDS_LABEL, scanHint(slow = false, sawUnlabelled = true))
    }

    @Test
    fun `hint wording`() {
        assertEquals("Looking for the address…", scanHintText(ScanHint.LOOKING))
        assertEquals("Can't read it yet: move a little closer and hold the phone steady", scanHintText(ScanHint.SLOW))
        assertEquals("Include the \"Device MAC address\" label in the picture", scanHintText(ScanHint.NEEDS_LABEL))
    }

    @Test
    fun `every mode survives being saved and restored (fold, unfold, rotation)`() {
        // The sheet's mode used to reset to the plain form, losing a scan in progress, the
        // "Scanned" note or the choices, and popping the keyboard.
        val modes = listOf(
            MacSheetMode.Form(),
            MacSheetMode.Form("b8:d8:2d:ad:2b:b6"),
            MacSheetMode.Scanning,
            MacSheetMode.Choosing(listOf("b8:d8:2d:ad:2b:b6", "b8:d8:2d:ad:2b:b7")),
            MacSheetMode.CameraBlocked(canAsk = true),
            MacSheetMode.CameraBlocked(canAsk = false),
            MacSheetMode.ReaderUnavailable,
        )
        for (mode in modes) assertEquals(mode, macSheetModeFromSaved(mode.toSaved()))
    }

    @Test
    fun `anything unreadable restores to the plain form`() {
        assertEquals(MacSheetMode.Form(), macSheetModeFromSaved(emptyList()))
        assertEquals(MacSheetMode.Form(), macSheetModeFromSaved(listOf("something else")))
    }
}
