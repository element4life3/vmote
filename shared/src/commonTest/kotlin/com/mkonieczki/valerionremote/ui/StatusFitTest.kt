package com.mkonieczki.valerionremote.ui
import kotlin.test.Test
import kotlin.test.assertEquals


class StatusFitTest {

    @Test
    fun `with room to spare the rows keep their full padding`() {
        assertEquals(statusRowPadding(availableDp = 900f, otherContentDp = 300f, rowsNaturalDp = 250f, rowCount = 8), 0.001f, StatusRowPaddingMax)
    }

    @Test
    fun `when space is short the rows tighten just enough to fit`() {
        // 600 - 300 - 250 = 50 dp left for 8 rows x 2 edges = 3.125 dp each.
        assertEquals(statusRowPadding(600f, 300f, 250f, 8), 0.001f, 3.125f.coerceAtLeast(StatusRowPaddingMin))
        // 650 - 300 - 250 = 100 dp -> 6.25 dp each.
        assertEquals(statusRowPadding(650f, 300f, 250f, 8), 0.001f, 6.25f)
    }

    @Test
    fun `never tighter than the minimum — past that the tab scrolls`() {
        assertEquals(statusRowPadding(400f, 300f, 250f, 8), 0.001f, StatusRowPaddingMin)
    }

    @Test
    fun `before anything is measured the rows get their full padding`() {
        assertEquals(statusRowPadding(700f, 0f, 0f, 8), 0.001f, StatusRowPaddingMax)
    }

    // The Status tab shook: its fit re-measured every frame (163 frames in 3 s on an idle screen),
    // flipping between two paddings. Row padding is laid out in whole pixels per edge, so the
    // readout's measured height minus the exact dp padding still depended on the padding.
    private fun laidOutPx(naturalPx: Int, paddingDp: Float, rows: Int, density: Float) =
        // Rounded as Compose lays padding out (Dp.roundToPx: halves go up), not Kotlin's round-half-even.
        naturalPx + 2 * rows * (paddingDp * density).let { kotlin.math.floor(it + 0.5f).toInt() }

    @Test
    fun `the unpadded height doesn't depend on the padding - however it rounds`() {
        val density = 2.625f  // the Fold's cover screen
        for (naturalPx in 900..1300 step 7) {
            for (padding in listOf(4f, 4.317f, 4.492f, 5.5f, 7.25f, 10f)) {
                val measured = laidOutPx(naturalPx, padding, rows = 9, density = density)
                assertEquals(statusRowsNaturalDp(measured, padding, rowCount = 9, density = density), 0.001f, naturalPx / density)
            }
        }
    }

    @Test
    fun `the fit settles after one measurement`() {
        val density = 2.625f
        for (naturalPx in 900..1300 step 7) for (available in 700..900 step 11) {
            var rowsNatural = 0f
            val paddings = (1..6).map {
                val padding = statusRowPadding(available.toFloat(), 300f, rowsNatural, rowCount = 9)
                rowsNatural = statusRowsNaturalDp(laidOutPx(naturalPx, padding, 9, density), padding, 9, density)
                padding
            }
            assertEquals(1, paddings.drop(1).toSet().size, "available=$available natural=$naturalPx: $paddings")
        }
    }
}
