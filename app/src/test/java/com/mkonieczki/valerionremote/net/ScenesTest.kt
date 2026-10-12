package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScenesTest {
    private val sports = Scene(
        name = "Sports",
        modes = mapOf(PictureGroup.SDR to "Sports", PictureGroup.HDR to "HDR Sports", PictureGroup.DOLBY_VISION to "Dolby Vision Bright"),
        settings = mapOf("GAMA" to "1", "DYTM" to "2", "CLTP" to "3", "ENBL" to "0", "MOTN" to "5", "ASPR" to "3"),
    )

    @Test
    fun `scenes round-trip through their stored text`() {
        val odd = Scene("Movie & night = 🎬\nlate", modes = mapOf(PictureGroup.HDR10_PLUS to "HDR10+ Theater"), settings = mapOf("LASL" to "10"))
        assertEquals(listOf(sports, odd), decodeScenes(encodeScenes(listOf(sports, odd))))
    }

    @Test
    fun `nothing stored is no scenes`() {
        assertEquals(emptyList<Scene>(), decodeScenes(null))
        assertEquals(emptyList<Scene>(), decodeScenes(""))
    }

    @Test
    fun `unknown fields and out-of-range values are dropped, a scene without a name is dropped`() {
        val text = "name=Game&SDR=PC%2FGame&LASL=11&MOTN=9&FUTURE=1&ENBL=2\nSDR=Vivid"
        assertEquals(
            listOf(Scene("Game", modes = mapOf(PictureGroup.SDR to "PC/Game"), settings = mapOf("ENBL" to "2"))),
            decodeScenes(text),
        )
    }

    @Test
    fun `settings are applied in the spec's order`() {
        assertEquals(listOf("GAMA", "DYTM", "CLTP", "LASL", "ENBL", "MOTN", "ASPR"), SCENE_SETTING_ORDER)
        assertEquals((0..10).map(Int::toString), SCENE_SETTING_VALUES["LASL"])
        assertEquals((0..9).map(Int::toString), SCENE_SETTING_VALUES["ASPR"])
    }

    @Test
    fun `a scene needs a name, a unique one, and at least one setting`() {
        assertEquals("Give the scene a name.", sceneProblem(sports.copy(name = "  "), emptyList()))
        assertEquals("Pick at least one setting.", sceneProblem(Scene("Empty"), emptyList()))
        assertEquals("There's already a scene called Sports.", sceneProblem(sports.copy(name = " sports "), listOf("Sports")))
        assertNull(sceneProblem(sports, listOf("Movie night")))
        assertTrue(Scene("x").isEmpty())
        assertEquals(12, SCENE_NAME_MAX)
    }
}
