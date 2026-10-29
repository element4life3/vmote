package com.mkonieczki.valerionremote.ios

import platform.ImageIO.kCGImagePropertyOrientationDown
import platform.ImageIO.kCGImagePropertyOrientationLeft
import platform.ImageIO.kCGImagePropertyOrientationRight
import platform.ImageIO.kCGImagePropertyOrientationUp
import kotlin.test.Test
import kotlin.test.assertEquals

// Capture angles from AVCaptureDeviceRotationCoordinator for the back camera: 90 upright, 0 and
// 180 sideways, 270 upside down. The frames themselves always come in landscape.
class MacScanRotationTest {
    @Test
    fun `each capture angle tells Vision which way up the frame is`() {
        assertEquals(kCGImagePropertyOrientationRight, frameOrientation(90.0))
        assertEquals(kCGImagePropertyOrientationUp, frameOrientation(0.0))
        assertEquals(kCGImagePropertyOrientationDown, frameOrientation(180.0))
        assertEquals(kCGImagePropertyOrientationLeft, frameOrientation(270.0))
    }

    @Test
    fun `angles a hair off a quarter turn and a full turn round still snap to it`() {
        assertEquals(kCGImagePropertyOrientationRight, frameOrientation(89.99))
        assertEquals(kCGImagePropertyOrientationUp, frameOrientation(360.0))
        assertEquals(kCGImagePropertyOrientationLeft, frameOrientation(-90.0))
    }

    @Test
    fun `held upright or upside down the level picture is tall and sideways it stays wide`() {
        assertEquals(1080.0 to 1920.0, levelSize(1920.0, 1080.0, 90.0))
        assertEquals(1080.0 to 1920.0, levelSize(1920.0, 1080.0, 270.0))
        assertEquals(1920.0 to 1080.0, levelSize(1920.0, 1080.0, 0.0))
        assertEquals(1920.0 to 1080.0, levelSize(1920.0, 1080.0, 180.0))
    }

    @Test
    fun `the fallback before the helper is there is the old upright guess`() {
        assertEquals(kCGImagePropertyOrientationRight, frameOrientation(UPRIGHT_ANGLE))
    }
}
