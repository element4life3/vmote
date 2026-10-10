package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.AwolCommands
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun `Settings polls only power - it shows no other live reading`() {
        assertEquals(listOf(AwolCommands.POWER_QUERY), SettingsQueries)
    }

    @Test
    fun `tabs that show picture modes read the projector's list right after the mode`() {
        listOf(PictureQueries, UnfoldedRemoteQueries, UnfoldedRemoteQueriesWithVolume).forEach { queries ->
            val mode = queries.indexOf(AwolCommands.PICTURE_MODE_QUERY)
            assertEquals(AwolCommands.PICTURE_MODE_LIST_QUERY, queries[mode + 1])
        }
    }

    @Test
    fun `the volume is only read while presets are on`() {
        assertFalse(AwolCommands.VOLUME_QUERY in FoldedRemoteQueries)
        assertFalse(AwolCommands.VOLUME_QUERY in UnfoldedRemoteQueries)
        assertEquals(FoldedRemoteQueries + AwolCommands.VOLUME_QUERY, FoldedRemoteQueriesWithVolume)
        assertEquals(UnfoldedRemoteQueries + AwolCommands.VOLUME_QUERY, UnfoldedRemoteQueriesWithVolume)
    }
}
