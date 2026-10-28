package com.mkonieczki.valerionremote.ui

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Sizes in points: iPad mini 744 x 1133, iPad Pro 11" 834 x 1210, iPad Pro 13" 1032 x 1376,
// regular iPad 820 x 1180. Phones and foldables report no tablet screen at all (null).
class TabletModeTest {
    @Test
    fun `offered on 11-inch iPads and up but not the mini or phones and foldables`() {
        assertTrue(tabletModeAvailable(834.dp))
        assertTrue(tabletModeAvailable(1032.dp))
        assertTrue(tabletModeAvailable(820.dp))
        assertFalse(tabletModeAvailable(744.dp))
        assertFalse(tabletModeAvailable(null))
    }

    @Test
    fun `shown either way up on a big tablet with the setting on`() {
        assertTrue(tabletModeShown(834.dp, enabled = true, windowWidth = 834.dp, windowHeight = 1210.dp))
        assertTrue(tabletModeShown(834.dp, enabled = true, windowWidth = 1210.dp, windowHeight = 834.dp))
    }

    @Test
    fun `not shown with the setting off`() {
        assertFalse(tabletModeShown(1032.dp, enabled = false, windowWidth = 1032.dp, windowHeight = 1376.dp))
    }

    @Test
    fun `not shown on the mini or phones or foldables even with the setting on`() {
        assertFalse(tabletModeShown(744.dp, enabled = true, windowWidth = 744.dp, windowHeight = 1133.dp))
        assertFalse(tabletModeShown(null, enabled = true, windowWidth = 900.dp, windowHeight = 1100.dp))
    }

    @Test
    fun `not shown while split view leaves VMote a smaller window`() {
        // A 13-inch iPad sharing the screen half and half: 678 x 1024.
        assertFalse(tabletModeShown(1032.dp, enabled = true, windowWidth = 678.dp, windowHeight = 1024.dp))
    }

    @Test
    fun `tabs along the bottom on any tablet held upright and the rail sideways`() {
        assertTrue(tabsAlongBottom(windowWidth = 744.dp, windowHeight = 1133.dp))
        assertTrue(tabsAlongBottom(windowWidth = 1032.dp, windowHeight = 1376.dp))
        assertFalse(tabsAlongBottom(windowWidth = 1133.dp, windowHeight = 744.dp))
        assertFalse(tabsAlongBottom(windowWidth = 1376.dp, windowHeight = 1032.dp))
    }

    @Test
    fun `foldables unfolded upright get them along the bottom too but phones and sideways do not`() {
        // The Fold 6 and the iPhone Duo unfolded, upright: the split Remote needs the width.
        assertTrue(tabsAlongBottom(windowWidth = 674.dp, windowHeight = 785.dp))
        assertTrue(tabsAlongBottom(windowWidth = 669.dp, windowHeight = 951.dp))
        assertFalse(tabsAlongBottom(windowWidth = 785.dp, windowHeight = 674.dp))
        assertFalse(tabsAlongBottom(windowWidth = 400.dp, windowHeight = 870.dp))
    }

    @Test
    fun `a narrow split view window gets the phone layout's bar instead`() {
        assertFalse(tabsAlongBottom(windowWidth = 375.dp, windowHeight = 1024.dp))
    }

    @Test
    fun `tablet mode drops the Picture and Advanced tabs`() {
        assertEquals(listOf(AppTab.Remote, AppTab.LensStatus, AppTab.Settings), visibleTabs(tabletMode = true))
        assertEquals(AppTab.entries.toList(), visibleTabs(tabletMode = false))
    }

    @Test
    fun `switching tablet mode keeps the tab or lands on Remote when it goes away`() {
        val all = visibleTabs(tabletMode = false)
        val tablet = visibleTabs(tabletMode = true)
        assertEquals(2, pageAfterTabsChange(AppTab.Settings, tablet))
        assertEquals(4, pageAfterTabsChange(AppTab.Settings, all))
        assertEquals(0, pageAfterTabsChange(AppTab.Picture, tablet))
        assertEquals(0, pageAfterTabsChange(AppTab.Advanced, tablet))
        assertEquals(1, pageAfterTabsChange(AppTab.LensStatus, tablet))
    }

    @Test
    fun `pages map to the visible tabs and clamp at the ends`() {
        val tablet = visibleTabs(tabletMode = true)
        assertEquals(AppTab.LensStatus, tabAt(1, tablet))
        assertEquals(AppTab.Settings, tabAt(9, tablet))
        assertEquals(AppTab.Remote, tabAt(-1, tablet))
    }

    @Test
    fun `the combined screen polls everything its three sections show once each`() {
        val queries = tabletRemoteQueries(presets = false)
        (FoldedRemoteQueries + PictureQueries + AdvancedQueries).forEach { assertTrue(it in queries, "$it missing") }
        assertEquals(queries.distinct(), queries)
        assertTrue(com.mkonieczki.valerionremote.net.AwolCommands.VOLUME_QUERY in tabletRemoteQueries(presets = true))
    }
}
