package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.AwolCommands
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TabQueriesTest {
    // Every tab, Settings included: a tab that doesn't read power never notices the projector
    // going to standby or coming on while it's showing (Settings missed it in 1.5-1.6, so its
    // firmware query never fired when the projector came on there).
    private val everyTabsQueries = mapOf(
        "Remote folded" to FoldedRemoteQueries,
        "Remote unfolded" to UnfoldedRemoteQueries,
        "Picture" to PictureQueries,
        "Advanced" to AdvancedQueries,
        "Status" to StatusQueries,
        "Settings" to SettingsQueries,
        "Remote folded with presets" to FoldedRemoteQueriesWithVolume,
        "Remote unfolded with presets" to UnfoldedRemoteQueriesWithVolume,
    )

    @Test
    fun `every tab polls power first`() {
        everyTabsQueries.forEach { (tab, queries) ->
            assertEquals(tab, AwolCommands.POWER_QUERY, queries.first())
        }
    }

    // Send feedback's email gives the input, signal and picture mode; without polling them here they
    // went stale while on Settings and the email said "unknown" (found on the Fold, 2026-10-16).
    @Test
    fun `Settings polls power, then what the feedback email reports`() {
        assertEquals(
            listOf(AwolCommands.POWER_QUERY, AwolCommands.INPUT_QUERY, AwolCommands.SIGNAL_INFO_QUERY, AwolCommands.PICTURE_MODE_QUERY),
            SettingsQueries,
        )
    }

    @Test
    fun `tabs that show picture modes read the projector's list right after the mode`() {
        listOf(PictureQueries, UnfoldedRemoteQueries, UnfoldedRemoteQueriesWithVolume).forEach { queries ->
            val mode = queries.indexOf(AwolCommands.PICTURE_MODE_QUERY)
            assertEquals(AwolCommands.PICTURE_MODE_LIST_QUERY, queries[mode + 1])
        }
    }

    @Test
    fun `every tab that polls the mode list polls the input before it`() {
        // A game sighting pairs the list with the input, so the input must not be a round stale.
        everyTabsQueries.values.filter { AwolCommands.PICTURE_MODE_LIST_QUERY in it }.forEach { queries ->
            assertTrue(queries.indexOf(AwolCommands.INPUT_QUERY) in 0 until queries.indexOf(AwolCommands.PICTURE_MODE_LIST_QUERY))
        }
    }

    @Test
    fun `the volume is only read while presets are on`() {
        assertFalse(AwolCommands.VOLUME_QUERY in FoldedRemoteQueries)
        assertFalse(AwolCommands.VOLUME_QUERY in UnfoldedRemoteQueries)
        assertEquals(FoldedRemoteQueries + AwolCommands.VOLUME_QUERY, FoldedRemoteQueriesWithVolume)
        assertEquals(UnfoldedRemoteQueries + AwolCommands.VOLUME_QUERY, UnfoldedRemoteQueriesWithVolume)
    }

    // Color temperature moved from Advanced to Picture (2026-10-10): only the tab that shows it reads it.
    @Test
    fun `color temperature is read on the Picture tab, not Advanced`() {
        assertTrue(AwolCommands.COLOR_TEMPERATURE_QUERY in PictureQueries)
        assertFalse(AwolCommands.COLOR_TEMPERATURE_QUERY in AdvancedQueries)
    }
}
