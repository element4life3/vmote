package com.mkonieczki.valerionremote.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TabPagesTest {
    @Test
    fun `pages follow the tab bar order`() {
        assertEquals(listOf(0, 1, 2, 3, 4), AppTab.entries.map { it.page })
        assertEquals(AppTab.entries.size, TabPageCount)
    }

    @Test
    fun `every page maps back to its tab`() {
        AppTab.entries.forEach { assertEquals(it, tabAt(it.page)) }
    }

    @Test
    fun `a page out of range is clamped to the nearest end, no wrap-around`() {
        assertEquals(AppTab.Remote, tabAt(-1))
        assertEquals(AppTab.Settings, tabAt(TabPageCount))
    }

    @Test
    fun `only the settled page polls - never two at once`() {
        for (settled in 0 until TabPageCount) {
            val polling = (0 until TabPageCount).filter { pagePolls(page = it, settledPage = settled) }
            assertEquals(listOf(settled), polling)
        }
    }

    @Test
    fun `mid-swipe the page being dragged in does not poll until it settles`() {
        // Remote settled, Picture partly on screen: only Remote polls.
        assertTrue(pagePolls(page = AppTab.Remote.page, settledPage = AppTab.Remote.page))
        assertFalse(pagePolls(page = AppTab.Picture.page, settledPage = AppTab.Remote.page))
        // Settled on Picture: it takes over.
        assertFalse(pagePolls(page = AppTab.Remote.page, settledPage = AppTab.Picture.page))
        assertTrue(pagePolls(page = AppTab.Picture.page, settledPage = AppTab.Picture.page))
    }
}
