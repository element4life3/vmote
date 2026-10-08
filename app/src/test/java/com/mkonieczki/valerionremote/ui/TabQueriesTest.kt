package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.AwolCommands
import org.junit.Assert.assertEquals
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
}
