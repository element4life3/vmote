package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.ui.components.LevelRockerMinHeight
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
    // Galaxy Z Fold 6 cover screen, 904x2316 px at the Fold AVD's 390 dpi (2.4375 px/dp).
    private val foldCover = Phone("fold cover", 371f, 950f)

    private fun optionTabFits(phone: Phone, fixedHeight: Float, keyRows: Int): Boolean {
        val keyHeight = optionKeyHeight(phone.available, fixedHeight, keyRows)
        return optionContentHeight(fixedHeight, keyRows, keyHeight) <= phone.available
    }

    // --- Picture -------------------------------------------------------------------------

    // One mode card (at most 8 modes: 3 key rows, plus its source and game lines) and a locked
    // aspect-ratio card (its line, two rows of ratios, the anamorphic label and row): six key rows
    // sized like Advanced's (optionKeyHeight, 48-52dp). RecessedPanel spaces its children 8dp apart.
    @Test
    fun `picture's compact layout is six key rows over 290dp of chrome`() {
        assertEquals(6, PictureCompactKeyRows)
        // 32 padding + 20 hint + 2x12 gaps
        // + mode card 40 chrome + 18 source + 8 + 2x8 grid gaps + 8 + 18 game line = 108
        // + aspect card 40 chrome + 18 locked line + 8 + 8 grid gap + 8 + 16 label + 8 = 106
        assertEquals(290f, PictureCompactFixedHeight, 0.001f)
    }

    // The user asked for Motion enhancement's key and label size (2026-10-10): on the Fold's cover
    // screen Advanced reaches the 52dp / 16sp ceiling, and Picture now does too.
    @Test
    fun `picture's keys match Advanced's on the Fold's cover screen`() {
        val picture = optionKeyHeight(foldCover.available, PictureCompactFixedHeight, PictureCompactKeyRows)
        val advanced = optionKeyHeight(foldCover.available, AdvancedCompactFixedHeight, AdvancedCompactKeyRows)
        assertEquals(advanced, picture, 0.001f)
        assertEquals(52f, picture, 0.001f)
        assertEquals(16f, optionKeyLabelSize(picture), 0.001f)
    }

    @Test
    fun `picture fits a large phone, a typical phone and the Fold's cover screen`() {
        assertTrue(optionTabFits(large, PictureCompactFixedHeight, PictureCompactKeyRows))
        assertTrue(optionTabFits(typical, PictureCompactFixedHeight, PictureCompactKeyRows))
        assertTrue(optionTabFits(foldCover, PictureCompactFixedHeight, PictureCompactKeyRows))
    }

    // 360x640 leaves 484dp: it scrolls, with the scroll fade as before. Accepted.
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

    @Test
    fun `with presets the rockers never shrink below the LEVEL rocker's height`() {
        listOf(large, typical, small).forEach { phone ->
            val scale = remoteCompactScale(phone.available, phone.width, withLevel = true)
            assertTrue(remoteRockerHeight(scale, withLevel = true) >= LevelRockerMinHeight.value)
        }
    }

    @Test
    fun `with presets the remote still fits large and typical phones`() {
        listOf(large, typical).forEach { phone ->
            val scale = remoteCompactScale(phone.available, phone.width, withLevel = true)
            val needed = remoteCompactMinHeight(scale, phone.width, withLevel = true)
            assertTrue("${phone.name}: needs $needed dp, has ${phone.available}", needed <= phone.available)
        }
    }

    @Test
    fun `unfolded, VOL and SOUND match the LEVEL rocker's height while presets are on`() {
        assertEquals(124f, wideRemoteRockerHeight(presets = false).value, 0.001f)
        assertEquals(LevelRockerMinHeight.value, wideRemoteRockerHeight(presets = true).value, 0.001f)
    }

    // --- Remote, with the projector-off banner up -----------------------------------------
    // BannerHeight (MainTabsScaffold.kt) is the banner's own measured worst-case height; it comes
    // out of `available` the same way SystemAndTabBarChrome already does, since the banner sits
    // above the tab content in the same Column (see MainTabsScaffold).

    private fun Phone.availableUnderBanner() = available - BannerHeight

    @Test
    fun `remote fits a large phone with the banner up`() {
        val available = large.availableUnderBanner()
        val scale = remoteCompactScale(available, large.width)
        val needed = remoteCompactMinHeight(scale, large.width)
        assertTrue("needs $needed dp, has $available", needed <= available)
    }

    @Test
    fun `remote fits a typical phone with the banner up`() {
        val available = typical.availableUnderBanner()
        val scale = remoteCompactScale(available, typical.width)
        val needed = remoteCompactMinHeight(scale, typical.width)
        assertTrue("needs $needed dp, has $available", needed <= available)
    }

    // Documents an accepted trade-off (controller ruling, projector-off part 2): on the smallest
    // reference phone, the banner alone can take enough height that the compact Remote no longer
    // fits even at its 0.75x floor and has to scroll — accepted because every key but Power is
    // inactive (dimmed, shows the "turn it on" snackbar) exactly when the banner is up.
    @Test
    fun `remote may scroll on a small phone while the banner is up, which is accepted`() {
        val available = small.availableUnderBanner()
        val scale = remoteCompactScale(available, small.width)
        val needed = remoteCompactMinHeight(scale, small.width)
        assertFalse("expected this phone to need scrolling under the banner", needed <= available)
    }

    private fun assertFalse(condition: Boolean) = org.junit.Assert.assertFalse(condition)
    private fun assertFalse(message: String, condition: Boolean) = org.junit.Assert.assertFalse(message, condition)

    private companion object {
        const val SystemAndTabBarChrome = 156f
    }
}
