package com.mkonieczki.valerionremote.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class StatusFitTest {

    @Test
    fun `with room to spare the rows keep their full padding`() {
        assertEquals(StatusRowPaddingMax, statusRowPadding(availableDp = 900f, otherContentDp = 300f, rowsNaturalDp = 250f, rowCount = 8), 0.001f)
    }

    @Test
    fun `when space is short the rows tighten just enough to fit`() {
        // 600 - 300 - 250 = 50 dp left for 8 rows x 2 edges = 3.125 dp each.
        assertEquals(3.125f.coerceAtLeast(StatusRowPaddingMin), statusRowPadding(600f, 300f, 250f, 8), 0.001f)
        // 650 - 300 - 250 = 100 dp -> 6.25 dp each.
        assertEquals(6.25f, statusRowPadding(650f, 300f, 250f, 8), 0.001f)
    }

    @Test
    fun `never tighter than the minimum — past that the tab scrolls`() {
        assertEquals(StatusRowPaddingMin, statusRowPadding(400f, 300f, 250f, 8), 0.001f)
    }

    @Test
    fun `before anything is measured the rows get their full padding`() {
        assertEquals(StatusRowPaddingMax, statusRowPadding(700f, 0f, 0f, 8), 0.001f)
    }
}
