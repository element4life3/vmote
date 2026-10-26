package com.mkonieczki.valerionremote.ui
import kotlin.test.Test
import kotlin.test.assertEquals


class AppTabTest {
    @Test
    fun `settings is the fifth tab - after status`() {
        assertEquals(listOf("Remote", "Picture", "Advanced", "Status", "Settings"), AppTab.entries.map { it.label })
    }
}
