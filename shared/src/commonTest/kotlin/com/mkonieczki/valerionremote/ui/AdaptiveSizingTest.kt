package com.mkonieczki.valerionremote.ui
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue


// Pure sizing math for the compact tab layouts; see .superpowers/sdd/bigger-keys/design.md.
class AdaptiveSizingTest {

    // --- remoteScale ---------------------------------------------------------------------

    // A fixed 100dp (padding, gaps) plus two parts: one that scales freely, one floored at 48dp.
    private val parts = listOf(ScaledHeight(full = 400f), ScaledHeight(full = 60f, min = 48f))

    @Test
    fun `scaled height follows the scale down to its floor`() {
        assertEquals(ScaledHeight(full = 60f, min = 48f).at(1f), 0.001f, 60f)
        assertEquals(ScaledHeight(full = 60f, min = 48f).at(0.9f), 0.001f, 54f)
        assertEquals(ScaledHeight(full = 60f, min = 48f).at(0.75f), 0.001f, 48f)
    }

    @Test
    fun `stack height adds the fixed height to every part at that scale`() {
        // 100 + 400*0.75 + max(45, 48)
        assertEquals(stackHeight(scale = 0.75f, fixedHeight = 100f, parts = parts), 0.001f, 448f)
    }

    @Test
    fun `remote scale is 1x when the full layout exactly fits`() {
        assertEquals(remoteScale(availableHeight = 560f, fixedHeight = 100f, parts = parts), 0.001f, 1f)
    }

    @Test
    fun `remote scale never grows past 1x when there is room to spare`() {
        assertEquals(remoteScale(availableHeight = 915f, fixedHeight = 100f, parts = parts), 0.001f, 1f)
    }

    @Test
    fun `remote scale shrinks only the scalable height between the clamps`() {
        // 0.9x: 100 + 360 + 54 = 514 — the fixed 100dp doesn't shrink.
        assertEquals(remoteScale(availableHeight = 514f, fixedHeight = 100f, parts = parts), 0.001f, 0.9f)
    }

    @Test
    fun `remote scale accounts for a part held at its floor`() {
        // At 0.78x the 60dp part is already floored (46.8 -> 48), so only the 400dp part shrinks:
        // 100 + 400*0.78 + 48 = 460. Ignoring the floor would pick a scale that overflows.
        val scale = remoteScale(availableHeight = 460f, fixedHeight = 100f, parts = parts)
        assertEquals(scale, 0.001f, 0.78f)
        assertTrue(stackHeight(scale, 100f, parts) <= 460f + 0.01f)
    }

    @Test
    fun `remote scale floors at 075x however little height is available`() {
        assertEquals(remoteScale(availableHeight = 100f, fixedHeight = 100f, parts = parts), 0.001f, 0.75f)
    }

    // --- optionKeyHeight -------------------------------------------------------------------

    @Test
    fun `option key height ceils at 52dp when there is plenty of room`() {
        assertEquals(optionKeyHeight(availableHeight = 2000f, fixedHeight = 236f, keyRows = 8), 0.001f, 52f)
    }

    @Test
    fun `option key height floors at the 48dp touch target`() {
        // RubberKey pads every key to 48dp of layout, so a smaller key would save no space.
        assertEquals(optionKeyHeight(availableHeight = 300f, fixedHeight = 236f, keyRows = 8), 0.001f, 48f)
        assertEquals(MinTouchTarget, 0f, 48f)
    }

    @Test
    fun `option key height in between the clamps follows the fit`() {
        // (636 - 236) / 8 = 50
        assertEquals(optionKeyHeight(availableHeight = 636f, fixedHeight = 236f, keyRows = 8), 0.001f, 50f)
    }

    @Test
    fun `option content height is the fixed height plus every key row`() {
        assertEquals(optionContentHeight(fixedHeight = 236f, keyRows = 8, keyHeight = 50f), 0.001f, 636f)
    }

    // --- optionKeyLabelSize ------------------------------------------------------------------

    @Test
    fun `option key label size is 13sp at the 48dp floor`() {
        assertEquals(optionKeyLabelSize(48f), 0.001f, 13f)
    }

    @Test
    fun `option key label size is 16sp at the 52dp ceiling`() {
        assertEquals(optionKeyLabelSize(52f), 0.001f, 16f)
    }

    @Test
    fun `option key label size grows linearly between the clamps`() {
        assertEquals(optionKeyLabelSize(50f), 0.001f, 14.5f)
    }

    @Test
    fun `option key label size clamps outside the key-height range`() {
        assertEquals(optionKeyLabelSize(40f), 0.001f, 13f)
        assertEquals(optionKeyLabelSize(60f), 0.001f, 16f)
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

    @Test
    fun `packRows leaves a lone leftover key its own short last row`() {
        // ModeGroupPanel's compact SDR and HDR grids: 7 single-column modes ("Energy Saving"
        // moved last, as the old Remote panel did) in 3 columns packs 3, 3, then 1 alone.
        assertEquals(
            listOf(listOf(0, 1, 2), listOf(3, 4, 5), listOf(6)),
            packRows(spans = List(7) { 1 }, columns = 3),
        )
    }

    // --- rowPaddingWeights (KeyGrid's centerLastRow) ---------------------------------------

    @Test
    fun `row padding weights put all the padding on the trailing edge when not centering`() {
        assertEquals(0f to 2f, rowPaddingWeights(remaining = 2, center = false))
    }

    @Test
    fun `row padding weights are zero when the row is already full`() {
        assertEquals(0f to 0f, rowPaddingWeights(remaining = 0, center = true))
    }

    @Test
    fun `row padding weights split evenly to centre a lone key in three columns`() {
        // 1 key in 3 columns: 2 empty columns split 1 and 1, landing the key in the middle column.
        assertEquals(1f to 1f, rowPaddingWeights(remaining = 2, center = true))
    }

    @Test
    fun `row padding weights split an odd remainder evenly too`() {
        // Fractional weights are fine: Compose's Row divides available width by total weight, so
        // 1.5/1.5 either side of the keys centres them exactly as 1/1 does.
        assertEquals(1.5f to 1.5f, rowPaddingWeights(remaining = 3, center = true))
    }
}
