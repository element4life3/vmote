package com.mkonieczki.valerionremote.ui

import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.DiscoveredProjector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DiscoveryLayoutTest {

    // --- The radar's size above the checklist ------------------------------------------------

    @Test
    fun `the radar stays full size when it and the headline fit`() {
        assertEquals(RadarFullDiameter, radarDiameterFor(available = 400.dp, headlineHeight = 80.dp))
    }

    @Test
    fun `the radar shrinks when the full size would crowd the headline`() {
        assertEquals(RadarCompactDiameter, radarDiameterFor(available = 280.dp, headlineHeight = 80.dp))
    }

    @Test
    fun `exactly enough room keeps the full size`() {
        val exact = RadarFullDiameter + RadarHeadlineGap + 80.dp
        assertEquals(RadarFullDiameter, radarDiameterFor(available = exact, headlineHeight = 80.dp))
        assertEquals(RadarCompactDiameter, radarDiameterFor(available = exact - 1.dp, headlineHeight = 80.dp))
    }

    // --- Which checklist the screen shows ----------------------------------------------------

    @Test
    fun `the checklist shows before and during a search`() {
        assertEquals("Before you search", checklistLabel(ConnectionUiState.Disconnected))
        assertEquals("Before you search", checklistLabel(ConnectionUiState.Searching))
    }

    @Test
    fun `a search that finds nothing keeps its own label`() {
        assertEquals("Check these", checklistLabel(ConnectionUiState.NothingFound))
    }

    @Test
    fun `no checklist once projectors are found`() {
        assertNull(checklistLabel(ConnectionUiState.Found(listOf(DiscoveredProjector("192.168.1.20", "%2ACKN=Projector")))))
        assertNull(checklistLabel(ConnectionUiState.Starting))
    }

    @Test
    fun `the AWOL Link step gives the projector's full menu path`() {
        assertEquals(
            "AWOL Link is turned on" to "All Settings → Inputs → External Inputs → AWOL Link",
            setupChecks[1]
        )
    }

    // The checklist under it already says to turn AWOL Link on, so the line doesn't repeat it.
    @Test
    fun `searching says how long it takes`() {
        assertEquals("Searching…" to "This takes a few seconds.", headlineFor(ConnectionUiState.Searching))
    }
}
