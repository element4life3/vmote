@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package com.mkonieczki.valerionremote.ios

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import com.mkonieczki.valerionremote.net.ScannedLine
import com.mkonieczki.valerionremote.ui.CameraAccess
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.readValue
import kotlinx.cinterop.useContents
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureOutput
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureVideoDataOutput
import platform.AVFoundation.AVCaptureVideoDataOutputSampleBufferDelegateProtocol
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.authorizationStatusForMediaType
import platform.AVFoundation.requestAccessForMediaType
import platform.CoreGraphics.CGRect
import platform.CoreGraphics.CGRectZero
import platform.CoreMedia.CMSampleBufferGetImageBuffer
import platform.CoreMedia.CMSampleBufferRef
import platform.CoreVideo.CVPixelBufferGetHeight
import platform.CoreVideo.CVPixelBufferGetWidth
import platform.Foundation.NSURL
import platform.ImageIO.kCGImagePropertyOrientationRight
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UIKit.UIColor
import platform.UIKit.UIView
import platform.Vision.VNImageRequestHandler
import platform.Vision.VNRecognizeTextRequest
import platform.Vision.VNRecognizeTextRequestRevision3
import platform.Vision.VNRequestTextRecognitionLevelAccurate
import platform.Vision.VNRecognizedText
import platform.Vision.VNRecognizedTextObservation
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_queue_create
import kotlin.concurrent.Volatile

// The MAC scanner on iPhone: Android's MacScanCamera (CameraX + ML Kit) with AVFoundation and
// Apple's Vision text reader. Each frame's lines go to the shared readMac / MacScanStabilizer
// exactly as on Android.

/** Camera permission for MAC scanning. iOS asks once; after a no, only Settings can grant it. */
@Composable
internal fun rememberIosCameraAccess(onRequestResult: (granted: Boolean, canAskAgain: Boolean) -> Unit): CameraAccess {
    val latest by rememberUpdatedState(onRequestResult)
    return remember {
        object : CameraAccess {
            override val available = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo) != null

            override fun granted() = AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo) == AVAuthorizationStatusAuthorized

            override fun request() {
                AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { granted ->
                    dispatch_async(dispatch_get_main_queue()) { latest(granted, false) }
                }
            }

            override fun openSettings() {
                val url = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return
                UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any>(), completionHandler = null)
            }
        }
    }
}

/** The back camera's picture; every read frame's lines go to [onLines] on the main thread. */
@Composable
internal fun IosMacScanCamera(onLines: (List<ScannedLine>) -> Unit, onReaderUnavailable: () -> Unit, modifier: Modifier) {
    val latestOnLines by rememberUpdatedState(onLines)
    val latestOnUnavailable by rememberUpdatedState(onReaderUnavailable)
    val scanner = remember { MacFrameScanner(onLines = { latestOnLines(it) }) }
    DisposableEffect(scanner) {
        if (!scanner.start()) latestOnUnavailable()
        onDispose { scanner.stop() }
    }
    UIKitView(factory = { PreviewView(scanner.session) }, modifier = modifier)
}

// The camera preview, kept filling the view as it's laid out.
private class PreviewView(session: AVCaptureSession) : UIView(frame = CGRectZero.readValue()) {
    private val preview = AVCaptureVideoPreviewLayer(session = session).apply {
        videoGravity = AVLayerVideoGravityResizeAspectFill
    }

    init {
        backgroundColor = UIColor.blackColor
        layer.addSublayer(preview)
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        preview.frame = bounds
    }
}

private class MacFrameScanner(private val onLines: (List<ScannedLine>) -> Unit) {
    val session = AVCaptureSession()
    private val queue = dispatch_queue_create("vmote.macscan", null)  // null: serial
    private val output = AVCaptureVideoDataOutput().apply { alwaysDiscardsLateVideoFrames = true }
    private val delegate = FrameDelegate()

    /** False when there's no camera to read with. */
    fun start(): Boolean {
        val device = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo) ?: return false
        val input = AVCaptureDeviceInput.deviceInputWithDevice(device, error = null) ?: return false
        session.beginConfiguration()
        if (session.canAddInput(input)) session.addInput(input) else return false.also { session.commitConfiguration() }
        if (session.canAddOutput(output)) session.addOutput(output) else return false.also { session.commitConfiguration() }
        output.setSampleBufferDelegate(delegate, queue)
        session.commitConfiguration()
        // startRunning blocks while the camera spins up, so not on the main thread.
        dispatch_async(queue) { session.startRunning() }
        return true
    }

    fun stop() {
        delegate.stopped = true
        output.setSampleBufferDelegate(null, null)
        dispatch_async(queue) { session.stopRunning() }
    }

    private inner class FrameDelegate : NSObject(), AVCaptureVideoDataOutputSampleBufferDelegateProtocol {
        @Volatile var stopped = false

        @ObjCSignatureOverride
        override fun captureOutput(
            output: AVCaptureOutput,
            didOutputSampleBuffer: CMSampleBufferRef?,
            fromConnection: AVCaptureConnection,
        ) {
            if (stopped || didOutputSampleBuffer == null) return
            val lines = readText(didOutputSampleBuffer)
            dispatch_async(dispatch_get_main_queue()) { if (!stopped) onLines(lines) }
        }
    }
}

// One frame through Vision, with each line's box in the upright picture's pixels (top-left
// origin), as ML Kit gives them on Android. The back camera's frames are landscape; a phone held
// upright sees them rotated a quarter turn (orientation "right").
private fun readText(buffer: CMSampleBufferRef): List<ScannedLine> {
    val pixels = CMSampleBufferGetImageBuffer(buffer) ?: return emptyList()
    val width = CVPixelBufferGetHeight(pixels).toDouble()   // upright: the frame's height
    val height = CVPixelBufferGetWidth(pixels).toDouble()
    val handler = VNImageRequestHandler(cMSampleBuffer = buffer, orientation = kCGImagePropertyOrientationRight, options = emptyMap<Any?, Any>())
    return recognizeLines(handler, width, height)
}

/** The text Vision reads through [handler], as [ScannedLine]s in a [width]×[height] upright picture. */
internal fun recognizeLines(handler: VNImageRequestHandler, width: Double, height: Double): List<ScannedLine> {
    val request = VNRecognizeTextRequest().apply {
        recognitionLevel = VNRequestTextRecognitionLevelAccurate
        usesLanguageCorrection = false  // MACs and labels, not sentences
        revision = VNRecognizeTextRequestRevision3
    }
    if (!handler.performRequests(listOf(request), error = null)) return emptyList()
    return request.results.orEmpty().mapNotNull { result ->
        val observation = result as? VNRecognizedTextObservation ?: return@mapNotNull null
        val text = (observation.topCandidates(1u).firstOrNull() as? VNRecognizedText)?.string ?: return@mapNotNull null
        observation.boundingBox.toLine(text, width, height)
    }
}

// Vision's box is 0..1 with the origin at the bottom left.
private fun CValue<CGRect>.toLine(text: String, width: Double, height: Double): ScannedLine = useContents {
    ScannedLine(
        text = text,
        left = (origin.x * width).toInt(),
        top = ((1 - origin.y - size.height) * height).toInt(),
        right = ((origin.x + size.width) * width).toInt(),
        bottom = ((1 - origin.y) * height).toInt(),
    )
}
