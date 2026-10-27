package com.mkonieczki.valerionremote.ui

import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.ui.components.LevelRockerMinHeight
import com.mkonieczki.valerionremote.ui.components.RockerMinHeight
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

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

    // One mode card (at most 8 modes: 3 key rows, plus its source and game lines), the color
    // temperature card (one row, moved from Advanced 2026-10-10) and a locked aspect-ratio card (its
    // line, two rows of ratios, the anamorphic label and row): seven key rows sized like Advanced's
    // (optionKeyHeight, 48-52dp). RecessedPanel spaces its children 8dp apart.
    @Test
    fun `picture's compact layout is seven key rows over 342dp of chrome`() {
        assertEquals(7, PictureCompactKeyRows)
        // 32 padding + 20 hint + 3x12 gaps
        // + mode card 40 chrome + 18 source + 8 + 2x8 grid gaps + 8 + 18 game line = 108
        // + color temperature card 40 chrome
        // + aspect card 40 chrome + 18 locked line + 8 + 8 grid gap + 8 + 16 label + 8 = 106
        assertEquals(PictureCompactFixedHeight, 0.001f, 342f)
    }

    // The user asked for Motion enhancement's key and label size (2026-10-10): on the Fold's cover
    // screen Advanced reaches the 52dp / 16sp ceiling, and Picture now does too.
    @Test
    fun `picture's keys match Advanced's on the Fold's cover screen`() {
        val picture = optionKeyHeight(foldCover.available, PictureCompactFixedHeight, PictureCompactKeyRows)
        val advanced = optionKeyHeight(foldCover.available, AdvancedCompactFixedHeight, AdvancedCompactKeyRows)
        assertEquals(picture, 0.001f, advanced)
        assertEquals(picture, 0.001f, 52f)
        assertEquals(optionKeyLabelSize(picture), 0.001f, 16f)
    }

    @Test
    fun `picture fits a large phone and the Fold's cover screen`() {
        assertTrue(optionTabFits(large, PictureCompactFixedHeight, PictureCompactKeyRows))
        assertTrue(optionTabFits(foldCover, PictureCompactFixedHeight, PictureCompactKeyRows))
    }

    // With color temperature added, the tallest case (8 HDR modes, aspect ratio locked) needs
    // 342 + 7x48 = 678dp; a 360x780 phone has 624. Accepted (1.7 before this scrolled 72dp there).
    @Test
    fun `picture's tallest case scrolls a little on a typical phone - which is accepted`() {
        assertFalse(optionTabFits(typical, PictureCompactFixedHeight, PictureCompactKeyRows))
        val needed = optionContentHeight(PictureCompactFixedHeight, PictureCompactKeyRows, 48f)
        assertEquals(needed - typical.available, 0.001f, 54f)
    }

    // 360x640 leaves 484dp: it scrolls, with the scroll fade as before. Accepted.
    @Test
    fun `picture scrolls on a small phone`() {
        assertFalse(optionTabFits(small, PictureCompactFixedHeight, PictureCompactKeyRows))
    }

    // Scenes: the empty card (its title and one "+ New scene" key, user 2026-10-13) must add no
    // scroll on the Fold's cover screen; the keys give up 2dp for it. One row of scenes still fits;
    // a second row scrolls (accepted 2026-10-12).
    @Test
    fun `the empty scenes card adds no scroll on the cover screen`() {
        assertEquals(1, pictureScenesKeyRows(0))
        val keyHeight = optionKeyHeight(foldCover.available, pictureCompactFixedHeight(0), pictureCompactKeyRows(0))
        assertEquals(keyHeight, 0.001f, 50f)
        assertTrue(optionContentHeight(pictureCompactFixedHeight(0), pictureCompactKeyRows(0), keyHeight) <= foldCover.available)
    }

    @Test
    fun `one row of scenes fits the cover screen - two rows scroll`() {
        assertEquals(1, pictureScenesKeyRows(2))
        assertEquals(2, pictureScenesKeyRows(3))
        assertTrue(optionTabFits(foldCover, pictureCompactFixedHeight(2), pictureCompactKeyRows(2)))
        assertFalse(optionTabFits(foldCover, pictureCompactFixedHeight(5), pictureCompactKeyRows(5)))
    }

    @Test
    fun `scenes off changes nothing`() {
        assertEquals(pictureCompactFixedHeight(null), 0.001f, PictureCompactFixedHeight)
        assertEquals(PictureCompactKeyRows, pictureCompactKeyRows(null))
    }

    // --- Advanced ------------------------------------------------------------------------

    @Test
    fun `advanced's compact layout is five key rows over 288dp of chrome`() {
        assertEquals(5, AdvancedCompactKeyRows)
        // 16dp outer padding x2, the luminance panel (40dp chrome + 48dp stepper), four labelled
        // panels at 40dp each (color temperature moved to Picture), and Motion enhancement's one
        // extra 8dp grid row.
        assertEquals(AdvancedCompactFixedHeight, 0.001f, 288f)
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
        assertTrue(RemoteInputHeight.at(0.6f) >= MinTouchTarget)
        assertTrue(RemoteNavKeySize.at(0.6f) >= MinTouchTarget)
    }

    @Test
    fun `remote rockers stay wide enough for SOUND's label`() {
        assertEquals(remoteRockerWidth(1f), 0.001f, 76f)
        assertEquals(remoteRockerWidth(0.6f), 0.001f, 56f)
    }

    @Test
    fun `remote is full size on a large phone`() {
        assertEquals(remoteCompactScale(large.available, large.width), 0.001f, 1f)
    }

    @Test
    fun `remote shrinks on a small phone`() {
        val scale = remoteCompactScale(small.available, small.width)
        assertTrue(scale < 1f && scale >= 0.6f, "scale $scale")
    }

    @Test
    fun `remote never scrolls on any reference phone`() {
        listOf(large, typical, small).forEach { phone ->
            val scale = remoteCompactScale(phone.available, phone.width)
            val needed = remoteCompactMinHeight(scale, phone.width)
            assertTrue(needed <= phone.available, "${phone.name}: needs $needed dp, has ${phone.available}")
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
            assertTrue(needed <= phone.available, "${phone.name}: needs $needed dp, has ${phone.available}")
        }
    }

    @Test
    fun `unfolded - VOL matches the LEVEL rocker's height while presets are on`() {
        assertEquals(wideRemoteRockerHeight(presets = false).value, 0.001f, 124f)
        assertEquals(wideRemoteRockerHeight(presets = true).value, 0.001f, LevelRockerMinHeight.value)
    }

    // The wide Remote's display window, inputs and panels take about 336dp; its padding is 40.
    private val wideFixed = 336f

    @Test
    fun `unfolded with room to spare - the wide Remote stays at full size`() {
        // The Fold's inner screen: about 1,000dp inside the padding.
        assertEquals(wideRemoteScale(availableHeight = 1000f, fixedHeight = wideFixed), 0.001f, 1f)
    }

    @Test
    fun `a short wide window shrinks the pad and round keys to fit - gaps included`() {
        // A wide window about 660dp tall: 620 inside the padding.
        val scale = wideRemoteScale(availableHeight = 620f, fixedHeight = wideFixed)
        assertTrue(scale < 1f && scale >= 0.6f, "scale $scale")
        val needed = wideFixed + WideRemoteMinGap * 4 + maxOf(220f * scale, 0f) + maxOf(52f * scale, 48f)
        assertTrue(needed <= 620.5f, "needs $needed dp")
    }

    @Test
    fun `a phone on its side gets the smallest keys and scrolls`() {
        assertEquals(wideRemoteScale(availableHeight = 320f, fixedHeight = wideFixed), 0.001f, 0.6f)
    }

    @Test
    fun `shrunk rockers stop at their minimum and stay shorter than the pad`() {
        assertEquals(wideRemoteRockerHeight(presets = false, scale = 0.75f).value, 0.001f, RockerMinHeight.value)
        assertEquals(wideRemoteRockerHeight(presets = true, scale = 0.75f).value, 0.001f, LevelRockerMinHeight.value)
        assertTrue(LevelRockerMinHeight.value < 220f * 0.75f)
    }

    @Test
    fun `SOUND is a little shorter than the rockers beside it`() {
        assertEquals(soundToggleHeight(160.dp).value, 0.001f, 135f)
        for (rocker in listOf(124.dp, LevelRockerMinHeight, 160.dp)) {
            assertTrue(soundToggleHeight(rocker) < rocker)
        }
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
        assertTrue(needed <= available, "needs $needed dp, has $available")
    }

    @Test
    fun `remote fits a typical phone with the banner up`() {
        val available = typical.availableUnderBanner()
        val scale = remoteCompactScale(available, typical.width)
        val needed = remoteCompactMinHeight(scale, typical.width)
        assertTrue(needed <= available, "needs $needed dp, has $available")
    }

    // Documents an accepted trade-off (controller ruling, projector-off part 2): on the smallest
    // reference phone, the banner alone can take enough height that the compact Remote no longer
    // fits even at its 0.75x floor and has to scroll — accepted because every key but Power is
    // inactive (dimmed, shows the "turn it on" snackbar) exactly when the banner is up.
    @Test
    fun `remote may scroll on a small phone while the banner is up - which is accepted`() {
        val available = small.availableUnderBanner()
        val scale = remoteCompactScale(available, small.width)
        val needed = remoteCompactMinHeight(scale, small.width)
        assertFalse(needed <= available, "expected this phone to need scrolling under the banner")
    }

    private companion object {
        const val SystemAndTabBarChrome = 156f
    }
}
