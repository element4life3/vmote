package com.mkonieczki.valerionremote.ui

import kotlin.test.Test
import kotlin.test.assertEquals

// Where a bottom sheet sits across the window: (left edge, width), in pixels at 1x for readability.
class SheetSpanTest {

    private val max = 640

    @Test
    fun `a phone with nothing along its sides gets a full-width sheet`() {
        assertEquals(0 to 400, sheetSpan(width = 400, maxWidth = max, insetLeft = 0, insetRight = 0))
    }

    @Test
    fun `a wide window centers the sheet at its maximum width`() {
        assertEquals(180 to 640, sheetSpan(width = 1000, maxWidth = max, insetLeft = 0, insetRight = 0))
    }

    // The open iPhone Duo: the clock column on the right is far from the centered sheet, so the
    // sheet ignores it (it used to pad its contents by the column's width, leaving a gap).
    @Test
    fun `a centered sheet that clears the side column stays centered and full width`() {
        assertEquals(180 to 640, sheetSpan(width = 1000, maxWidth = max, insetLeft = 0, insetRight = 84))
    }

    // The closed iPhone Duo: a full-width sheet would run under the clock column, so it stops
    // where the column starts instead of leaving an empty band inside it.
    @Test
    fun `a sheet that would run under the side column stops at it`() {
        assertEquals(0 to 382, sheetSpan(width = 466, maxWidth = max, insetLeft = 0, insetRight = 84))
    }

    @Test
    fun `a column on the left moves the sheet's left edge`() {
        assertEquals(40 to 360, sheetSpan(width = 400, maxWidth = max, insetLeft = 40, insetRight = 0))
    }

    // Just wide enough to center at full width, but the centered sheet would still touch the column.
    @Test
    fun `a centered sheet that would touch the column shifts clear of it`() {
        val (left, width) = sheetSpan(width = 700, maxWidth = max, insetLeft = 0, insetRight = 84)
        assertEquals(616, width)
        assertEquals(0, left)
        assertEquals(true, left + width <= 700 - 84)
    }
}
