package com.mkonieczki.valerionremote.ui
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue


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

    // An iPhone 13's Status tab, measured: 683dp tall, 576dp of content without row padding or gaps,
    // 10 rows, 3 gaps (Now playing card shown).
    @Test
    fun `a phone that would otherwise scroll gets tight spacing and then fits`() {
        assertEquals(StatusSpacingTight, statusSpacing(screenDp = 683f, coreDp = 576f, rowCount = 10, gapCount = 3))
        val t = StatusSpacingTight
        val padding = statusRowPadding(683f - 2 * t.edgeDp, 3 * t.gapDp, 576f, 10)
        assertEquals(683f - 2 * t.edgeDp - 3 * t.gapDp - 576f, 20 * padding, 0.001f)  // filled exactly, no scroll
    }

    @Test
    fun `a tall phone keeps roomy spacing`() {
        // 780 - 32 - 576 - 36 = 136dp for 20 row edges: well over the minimum.
        assertEquals(StatusSpacingRoomy, statusSpacing(780f, 576f, 10, 3))
    }

    @Test
    fun `before anything is measured the spacing is roomy`() {
        assertEquals(StatusSpacingRoomy, statusSpacing(683f, 0f, 10, 3))
    }

    // An iPhone 15 Pro Max, measured: 759dp tall, roomy spacing, 538.33dp of rows unpadded. The
    // exact padding (7.63dp, 22.9px) laid out as 23px per edge, 2px too tall, and the tab bounced.
    @Test
    fun `the padded rows never come out taller than the room - however it rounds`() {
        val herPhone = statusRowPadding(759f - 32f, 36f, 538.3333f, rowCount = 10, density = 3f)
        assertTrue(laidOutPx(1615, herPhone, 10, 3f) <= (759f - 32f - 36f) * 3f, "padding $herPhone")
        for (density in listOf(2f, 2.625f, 3f)) for (naturalPx in 900..1600 step 7) for (available in 600..900 step 11) {
            val padding = statusRowPadding(available.toFloat(), 0f, naturalPx / density, rowCount = 10, density = density)
            if (padding > StatusRowPaddingMin && padding < StatusRowPaddingMax) {
                assertTrue(laidOutPx(naturalPx, padding, 10, density) <= available * density + 0.01f, "density=$density natural=$naturalPx available=$available")
            }
        }
    }
}
