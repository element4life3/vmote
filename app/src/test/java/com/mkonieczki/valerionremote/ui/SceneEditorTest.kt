package com.mkonieczki.valerionremote.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class SceneEditorTest {
    @Test
    fun `rows show the choice in the app's own words`() {
        assertEquals("Don't change", settingValueLabel("CLTP", null))
        assertEquals("Warm 1", settingValueLabel("CLTP", "0"))
        assertEquals("2.4", settingValueLabel("GAMA", "2"))
        assertEquals("High", settingValueLabel("DYTM", "2"))
        assertEquals("7", settingValueLabel("LASL", "7"))
        assertEquals("Smooth", settingValueLabel("MOTN", "5"))
        assertEquals("Anamorphic 2.39:1", settingValueLabel("ASPR", "7"))
        assertEquals("Don't change", modeValueLabel(null))
        assertEquals("Theater", modeValueLabel("HDR Theater"))
        assertEquals("Filmmaker", modeValueLabel("FILMMAKER MODE"))
    }
}
