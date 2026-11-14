package com.mkonieczki.valerionremote.ios

import kotlin.test.Test
import kotlin.test.assertEquals

class AppleModelNamesTest {
    @Test
    fun `a known model reads as its name with the identifier after it`() {
        assertEquals("iPhone 13 (iPhone14,5)", appleModelName("iPhone14,5"))
        assertEquals("iPhone 15 Pro Max (iPhone16,2)", appleModelName("iPhone16,2"))
        assertEquals("iPhone Duo (iPhone19,4)", appleModelName("iPhone19,4"))
    }

    @Test
    fun `a model the table doesn't know is just its identifier`() {
        assertEquals("iPhone99,1", appleModelName("iPhone99,1"))
        // The Simulator reports the Mac's processor.
        assertEquals("arm64", appleModelName("arm64"))
    }
}
