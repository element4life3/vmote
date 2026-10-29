package com.mkonieczki.valerionremote.ui

import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.DiscoveredProjector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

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

    // The user asked (2026-10-29) for "nothing found" to keep the searching size; only a list of
    // found projectors always takes the small radar, since the list can run long.
    @Test
    fun `only found projectors fix the radar small`() {
        assertEquals(RadarCompactDiameter, radarFixedDiameter(ConnectionUiState.Found(listOf(DiscoveredProjector("192.168.1.20", "%2ACKN=Projector")))))
        assertNull(radarFixedDiameter(ConnectionUiState.NothingFound))
        assertNull(radarFixedDiameter(ConnectionUiState.Searching))
        assertNull(radarFixedDiameter(ConnectionUiState.Disconnected))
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
            "AWOL Link is turned on" to "All Settings → Inputs → External Inputs → AWOL Link",
            setupChecks[1]
        )
    }

    // On narrow screens (the closed iPhone Duo) the path wraps; a no-break space keeps the menu
    // item's name whole instead of leaving "Link" alone on the second line.
    @Test
    fun `the path never splits AWOL Link across lines`() {
        val path = setupChecks[1].second!!
        assertTrue(path.endsWith("AWOL Link"))
    }

    // The checklist under it already says to turn AWOL Link on, so the line doesn't repeat it.
    @Test
    fun `searching says how long it takes`() {
        assertEquals("Searching…" to "This takes a few seconds.", headlineFor(ConnectionUiState.Searching))
    }
}
