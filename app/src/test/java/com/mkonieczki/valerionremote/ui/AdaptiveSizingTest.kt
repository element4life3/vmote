package com.mkonieczki.valerionremote.ui

import org.junit.Assert.assertEquals
import org.junit.Test

// Pure sizing math for the compact tab layouts; see .superpowers/sdd/bigger-keys/design.md.
class AdaptiveSizingTest {

    // --- remoteScale ---------------------------------------------------------------------

    @Test
    fun `remote scale is 1x when the full layout exactly fits`() {
        assertEquals(1f, remoteScale(availableHeight = 664f, remoteFullHeight = 664f), 0.001f)
    }

    @Test
    fun `remote scale never grows past 1x when there is room to spare`() {
        assertEquals(1f, remoteScale(availableHeight = 915f, remoteFullHeight = 664f), 0.001f)
    }

    @Test
    fun `remote scale shrinks proportionally between the clamps`() {
        // 90% of the full height is available -> scales down to 0.9x.
        assertEquals(0.9f, remoteScale(availableHeight = 597.6f, remoteFullHeight = 664f), 0.001f)
    }

    @Test
    fun `remote scale floors at 075x however little height is available`() {
        assertEquals(0.75f, remoteScale(availableHeight = 100f, remoteFullHeight = 664f), 0.001f)
    }

    @Test
    fun `remote scale at the 075x floor exactly`() {
        assertEquals(0.75f, remoteScale(availableHeight = 498f, remoteFullHeight = 664f), 0.001f)
    }

    // --- optionKeyHeight -------------------------------------------------------------------

    @Test
    fun `option key height ceils at 52dp when there is plenty of room`() {
        assertEquals(52f, optionKeyHeight(availableHeight = 2000f, fixedHeight = 436f, keyRows = 8), 0.001f)
    }

    @Test
    fun `option key height floors at 40dp when there is too little room`() {
        assertEquals(40f, optionKeyHeight(availableHeight = 300f, fixedHeight = 436f, keyRows = 8), 0.001f)
    }

    @Test
    fun `option key height in between the clamps follows the fit`() {
        // (780 - 436) / 8 = 43
        assertEquals(43f, optionKeyHeight(availableHeight = 780f, fixedHeight = 436f, keyRows = 8), 0.001f)
    }

    @Test
    fun `option key height at the large phone size`() {
        // (915 - 436) / 8 = 59.875 -> clamped to the 52dp ceiling
        assertEquals(52f, optionKeyHeight(availableHeight = 915f, fixedHeight = 436f, keyRows = 8), 0.001f)
    }

    @Test
    fun `option key height at the small phone size hits the floor`() {
        // (640 - 436) / 8 = 25.5 -> clamped to the 40dp floor, so the tab scrolls instead
        assertEquals(40f, optionKeyHeight(availableHeight = 640f, fixedHeight = 436f, keyRows = 8), 0.001f)
    }

    // --- optionKeyLabelSize ------------------------------------------------------------------

    @Test
    fun `option key label size is 13sp at the 40dp floor`() {
        assertEquals(13f, optionKeyLabelSize(40f), 0.001f)
    }

    @Test
    fun `option key label size is 16sp at the 52dp ceiling`() {
        assertEquals(16f, optionKeyLabelSize(52f), 0.001f)
    }

    @Test
    fun `option key label size grows linearly between the clamps`() {
        assertEquals(14.5f, optionKeyLabelSize(46f), 0.001f)
    }

    @Test
    fun `option key label size clamps outside the key-height range`() {
        assertEquals(13f, optionKeyLabelSize(20f), 0.001f)
        assertEquals(16f, optionKeyLabelSize(60f), 0.001f)
    }

    // --- packRows (shared by KeyGrid and the key-row count feeding optionKeyHeight) --------

    @Test
    fun `packRows fills a row before starting a new one`() {
        assertEquals(listOf(listOf(0, 1, 2)), packRows(spans = listOf(1, 1, 1), columns = 3))
    }

    @Test
    fun `packRows starts a new row when the next item would overflow`() {
        assertEquals(listOf(listOf(0, 1, 2), listOf(3)), packRows(spans = listOf(1, 1, 1, 1), columns = 3))
    }

    @Test
    fun `packRows gives a full-span item its own row`() {
        // Standard, Vivid, Sports, PC-Game, Theater, then Energy Saving spanning all 3 columns:
        // matches ModeGroupPanel's compact SDR and HDR grids.
        assertEquals(
            listOf(listOf(0, 1, 2), listOf(3, 4), listOf(5)),
            packRows(spans = listOf(1, 1, 1, 1, 1, 3), columns = 3),
        )
    }

    @Test
    fun `packRows puts four equal keys in one row of four columns`() {
        // HDR10+ and Dolby Vision's compact grids: 4 modes, no Energy Saving key, 4 columns.
        assertEquals(listOf(listOf(0, 1, 2, 3)), packRows(spans = listOf(1, 1, 1, 1), columns = 4))
    }
}
