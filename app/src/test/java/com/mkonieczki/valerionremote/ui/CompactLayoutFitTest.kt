package com.mkonieczki.valerionremote.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// Pins each compact tab's real sizing constants (not stand-in numbers) to the fits/scrolls outcome
// at the three reference phone sizes from .superpowers/sdd/bigger-keys/design.md. If a panel's
// padding, a grid's spacing or an option list changes, these say which phones start scrolling.
class CompactLayoutFitTest {

    private data class Phone(val name: String, val width: Float, val height: Float) {
        // Status bar + gesture bar + the app's tab bar, measured on the emulator as screen height
        // minus the tabs' BoxWithConstraints maxHeight: 156dp at all three sizes (part 2's report).
        val available get() = height - SystemAndTabBarChrome
    }

    private val large = Phone("412x915", 412f, 915f)
    private val typical = Phone("360x780", 360f, 780f)
    private val small = Phone("360x640", 360f, 640f)

    private fun optionTabFits(phone: Phone, fixedHeight: Float, keyRows: Int): Boolean {
        val keyHeight = optionKeyHeight(phone.available, fixedHeight, keyRows)
        return optionContentHeight(fixedHeight, keyRows, keyHeight) <= phone.available
    }

    // --- Picture -------------------------------------------------------------------------

    @Test
    fun `picture's compact layout is eight key rows over 224dp of chrome`() {
        assertEquals(8, PictureCompactKeyRows)
        // 16dp outer padding x2, four labelled panels at 40dp each, four extra 8dp grid rows.
        assertEquals(224f, PictureCompactFixedHeight, 0.001f)
    }

    @Test
    fun `picture fits a large phone`() {
        assertTrue(optionTabFits(large, PictureCompactFixedHeight, PictureCompactKeyRows))
    }

    @Test
    fun `picture fits a typical phone`() {
        assertTrue(optionTabFits(typical, PictureCompactFixedHeight, PictureCompactKeyRows))
    }

    @Test
    fun `picture scrolls on a small phone`() {
        assertFalse(optionTabFits(small, PictureCompactFixedHeight, PictureCompactKeyRows))
    }

    // --- Advanced ------------------------------------------------------------------------

    @Test
    fun `advanced's compact layout is six key rows over 328dp of chrome`() {
        assertEquals(6, AdvancedCompactKeyRows)
        // 16dp outer padding x2, the luminance panel (40dp chrome + 48dp stepper), five labelled
        // panels at 40dp each, and Motion enhancement's one extra 8dp grid row.
        assertEquals(328f, AdvancedCompactFixedHeight, 0.001f)
    }

    @Test
    fun `advanced fits a large phone`() {
        assertTrue(optionTabFits(large, AdvancedCompactFixedHeight, AdvancedCompactKeyRows))
    }

    @Test
    fun `advanced fits a typical phone`() {
        assertTrue(optionTabFits(typical, AdvancedCompactFixedHeight, AdvancedCompactKeyRows))
    }

    @Test
    fun `advanced scrolls on a small phone`() {
        assertFalse(optionTabFits(small, AdvancedCompactFixedHeight, AdvancedCompactKeyRows))
    }

    // --- Remote --------------------------------------------------------------------------

    @Test
    fun `remote input and nav keys never shrink below the touch target`() {
        assertTrue(RemoteInputHeight.at(0.75f) >= MinTouchTarget)
        assertTrue(RemoteNavKeySize.at(0.75f) >= MinTouchTarget)
    }

    @Test
    fun `remote is full size on a large phone`() {
        assertEquals(1f, remoteCompactScale(large.available, large.width), 0.001f)
    }

    @Test
    fun `remote reaches its 075x floor on a small phone`() {
        assertEquals(0.75f, remoteCompactScale(small.available, small.width), 0.001f)
    }

    @Test
    fun `remote never scrolls on any reference phone`() {
        listOf(large, typical, small).forEach { phone ->
            val scale = remoteCompactScale(phone.available, phone.width)
            val needed = remoteCompactMinHeight(scale, phone.width)
            assertTrue("${phone.name}: needs $needed dp, has ${phone.available}", needed <= phone.available)
        }
    }

    private fun assertFalse(condition: Boolean) = org.junit.Assert.assertFalse(condition)

    private companion object {
        const val SystemAndTabBarChrome = 156f
    }
}
