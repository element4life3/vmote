package com.mkonieczki.valerionremote.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class AppTabTest {
    @Test
    fun `settings is the fifth tab, after status`() {
        assertEquals(listOf("Remote", "Picture", "Advanced", "Status", "Settings"), AppTab.entries.map { it.label })
    }
}
