package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.ProjectorAvailability
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NowPlayingTest {

    private val movie = mapOf("SINF" to "3840*2160p@24Hz 4 2 0 1 2", "INPT" to "31", "PICT" to "HDR Theater")

    @Test
    fun `a movie shows its format, refresh rate and picture mode`() {
        assertEquals(
            NowPlaying.Playing(
                headline = "4K HDR10",
                subtitle = "24 Hz · HDR Theater",
                audio = "Dolby Atmos",
                details = listOf("10-bit", "BT.2020"),
            ),
            nowPlaying(movie, ProjectorAvailability.On),
        )
    }

    @Test
    fun `without a picture mode reading the subtitle is just the refresh rate`() {
        assertEquals("24 Hz", (nowPlaying(movie - "PICT", ProjectorAvailability.On) as NowPlaying.Playing).subtitle)
    }

    @Test
    fun `nothing coming in names the input`() {
        val values = mapOf("SINF" to "0*0p@0Hz 0 255 3 0 0", "INPT" to "32")
        assertEquals(NowPlaying.Idle("No signal", "Nothing is coming in on HDMI 2"), nowPlaying(values, ProjectorAvailability.On))
        assertEquals(NowPlaying.Idle("No signal", null), nowPlaying(values - "INPT", ProjectorAvailability.On))
    }

    @Test
    fun `the projector's own home screen isn't called no signal`() {
        val values = mapOf("SINF" to "0*0p@0Hz 0 255 3 0 0", "INPT" to "30")
        assertEquals(NowPlaying.Idle("Home screen", null), nowPlaying(values, ProjectorAvailability.On))
    }

    @Test
    fun `hidden whenever a banner is up or nothing is known yet`() {
        ProjectorAvailability.entries.filter { it != ProjectorAvailability.On }.forEach {
            assertNull(it.name, nowPlaying(movie, it))
        }
        assertNull(nowPlaying(movie - "SINF", ProjectorAvailability.On))
        // A reply that isn't the documented shape: the Signal row shows it as it came.
        assertNull(nowPlaying(mapOf("SINF" to "weird"), ProjectorAvailability.On))
    }
}
