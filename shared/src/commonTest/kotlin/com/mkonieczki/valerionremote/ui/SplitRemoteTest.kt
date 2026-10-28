package com.mkonieczki.valerionremote.ui

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Window sizes in points: Galaxy Z Fold 6 inner screen 674 x 785, iPhone Duo inner 669 x 951,
// Pixel 9 Pro Fold inner 852 x 883, a phone (or a foldable folded shut) about 400 x 870.
class SplitRemoteTest {
    @Test
    fun `split on foldables unfolded and held sideways`() {
        assertTrue(splitRemoteShown(null, windowWidth = 785.dp, windowHeight = 674.dp))
        assertTrue(splitRemoteShown(null, windowWidth = 951.dp, windowHeight = 669.dp))
        assertTrue(splitRemoteShown(null, windowWidth = 883.dp, windowHeight = 852.dp))
    }

    @Test
    fun `not split on foldables unfolded and upright`() {
        assertFalse(splitRemoteShown(null, windowWidth = 674.dp, windowHeight = 785.dp))
        assertFalse(splitRemoteShown(null, windowWidth = 852.dp, windowHeight = 883.dp))
    }

    @Test
    fun `not split on phones or folded foldables held sideways`() {
        assertFalse(splitRemoteShown(null, windowWidth = 870.dp, windowHeight = 400.dp))
        assertFalse(splitRemoteShown(null, windowWidth = 956.dp, windowHeight = 440.dp))
    }

    @Test
    fun `not split on tablets either way up`() {
        assertFalse(splitRemoteShown(744.dp, windowWidth = 1133.dp, windowHeight = 744.dp))
        assertFalse(splitRemoteShown(1032.dp, windowWidth = 1376.dp, windowHeight = 1032.dp))
    }
}
