@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class, NativeRuntimeApi::class)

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
import platform.AVFoundation.AVCaptureDeviceRotationCoordinator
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
import platform.ImageIO.CGImagePropertyOrientation
import platform.ImageIO.kCGImagePropertyOrientationDown
import platform.ImageIO.kCGImagePropertyOrientationLeft
import platform.ImageIO.kCGImagePropertyOrientationRight
import platform.ImageIO.kCGImagePropertyOrientationUp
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
import kotlin.math.roundToInt
import kotlin.native.runtime.GC
import kotlin.native.runtime.NativeRuntimeApi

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
    UIKitView(factory = { PreviewView(scanner.preview) }, modifier = modifier)
}

// The camera preview, kept filling the view as it's laid out.
private class PreviewView(private val preview: AVCaptureVideoPreviewLayer) : UIView(frame = CGRectZero.readValue()) {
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
    val preview = AVCaptureVideoPreviewLayer(session = session).apply {
        videoGravity = AVLayerVideoGravityResizeAspectFill
    }
    private val queue = dispatch_queue_create("vmote.macscan", null)  // null: serial
    private val output = AVCaptureVideoDataOutput().apply { alwaysDiscardsLateVideoFrames = true }
    private val delegate = FrameDelegate()

    // Which way up the camera is (Apple's helper; it follows the phone as it turns). Held
    // sideways, a fixed upright guess left the preview turned and the reader seeing sideways text.
    private var rotation: AVCaptureDeviceRotationCoordinator? = null

    /** False when there's no camera to read with. */
    fun start(): Boolean {
        val device = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo) ?: return false
        val input = AVCaptureDeviceInput.deviceInputWithDevice(device, error = null) ?: return false
        session.beginConfiguration()
        if (session.canAddInput(input)) session.addInput(input) else return false.also { session.commitConfiguration() }
        if (session.canAddOutput(output)) session.addOutput(output) else return false.also { session.commitConfiguration() }
        output.setSampleBufferDelegate(delegate, queue)
        session.commitConfiguration()
        rotation = AVCaptureDeviceRotationCoordinator(device, preview).also { delegate.rotation = it }
        // startRunning blocks while the camera spins up, so not on the main thread.
        dispatch_async(queue) { session.startRunning() }
        return true
    }

    fun stop() {
        rotation = null
        delegate.stopped = true
        output.setSampleBufferDelegate(null, null)
        dispatch_async(queue) { session.stopRunning() }
    }

    // Turns the preview to the screen's way up, so the picture stays level. Checked with every
    // frame rather than observed: Kotlin can't take Apple's change notifications (KVO) here.
    private fun levelPreview(angle: Double) {
        val connection = preview.connection ?: return
        if (connection.videoRotationAngle != angle && connection.isVideoRotationAngleSupported(angle)) {
            connection.videoRotationAngle = angle
        }
    }

    private inner class FrameDelegate : NSObject(), AVCaptureVideoDataOutputSampleBufferDelegateProtocol {
        @Volatile var stopped = false
        @Volatile var rotation: AVCaptureDeviceRotationCoordinator? = null

        @ObjCSignatureOverride
        override fun captureOutput(
            output: AVCaptureOutput,
            didOutputSampleBuffer: CMSampleBufferRef?,
            fromConnection: AVCaptureConnection,
        ) {
            if (stopped || didOutputSampleBuffer == null) return
            // The old upright guess (90) only if the helper is missing.
            val coordinator = rotation
            val angle = coordinator?.videoRotationAngleForHorizonLevelCapture ?: UPRIGHT_ANGLE
            val previewAngle = coordinator?.videoRotationAngleForHorizonLevelPreview
            val lines = readText(didOutputSampleBuffer, angle)
            // Vision's handler keeps the frame until Kotlin frees the handler, and the camera only has
            // about 15 frames to lend. Left to Kotlin's own timing they ran out after a second and the
            // picture froze for seconds at a time (iPhone 13, 2026-11). Freeing now costs about 4 ms.
            GC.collect()
            dispatch_async(dispatch_get_main_queue()) {
                if (stopped) return@dispatch_async
                previewAngle?.let(::levelPreview)
                onLines(lines)
            }
        }
    }
}

/** The capture angle of a phone held upright: the back camera's frames come in a quarter turn round. */
internal const val UPRIGHT_ANGLE = 90.0

// The capture angle (degrees the frame turns to be level: 0, 90, 180 or 270) as quarter turns.
private fun quarterTurns(captureAngle: Double): Int = ((captureAngle / 90.0).roundToInt() % 4 + 4) % 4

/** Vision's orientation for a frame that turns [captureAngle] degrees to be level. */
internal fun frameOrientation(captureAngle: Double): CGImagePropertyOrientation = when (quarterTurns(captureAngle)) {
    0 -> kCGImagePropertyOrientationUp
    1 -> kCGImagePropertyOrientationRight
    2 -> kCGImagePropertyOrientationDown
    else -> kCGImagePropertyOrientationLeft
}

/** A [frameWidth]×[frameHeight] frame's size once level: a quarter turn swaps the sides. */
internal fun levelSize(frameWidth: Double, frameHeight: Double, captureAngle: Double): Pair<Double, Double> =
    if (quarterTurns(captureAngle) % 2 == 1) frameHeight to frameWidth else frameWidth to frameHeight

// One frame through Vision, with each line's box in the level picture's pixels (top-left
// origin), as ML Kit gives them on Android.
private fun readText(buffer: CMSampleBufferRef, captureAngle: Double): List<ScannedLine> {
    val pixels = CMSampleBufferGetImageBuffer(buffer) ?: return emptyList()
    val (width, height) = levelSize(CVPixelBufferGetWidth(pixels).toDouble(), CVPixelBufferGetHeight(pixels).toDouble(), captureAngle)
    val handler = VNImageRequestHandler(cMSampleBuffer = buffer, orientation = frameOrientation(captureAngle), options = emptyMap<Any?, Any>())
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
