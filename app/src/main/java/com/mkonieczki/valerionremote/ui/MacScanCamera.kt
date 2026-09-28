package com.mkonieczki.valerionremote.ui

import androidx.annotation.OptIn
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.mkonieczki.valerionremote.net.ScannedLine
import kotlinx.coroutines.awaitCancellation
import java.util.concurrent.Executors

/**
 * The back camera's picture, with every frame's text handed to [onLines] (on the main thread) as
 * [ScannedLine]s. Frames are only analysed in memory. [onReaderUnavailable] when Play services'
 * text reader isn't there yet, or the phone has no back camera. Bound while in composition.
 */
@Composable
fun MacScanCamera(
    onLines: (List<ScannedLine>) -> Unit,
    onReaderUnavailable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnLines by rememberUpdatedState(onLines)
    val latestOnUnavailable by rememberUpdatedState(onReaderUnavailable)
    var surfaceRequest by remember { mutableStateOf<SurfaceRequest?>(null) }

    LaunchedEffect(lifecycleOwner) {
        val provider = ProcessCameraProvider.awaitInstance(context)
        val preview = Preview.Builder().build().apply { setSurfaceProvider { surfaceRequest = it } }
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val executor = Executors.newSingleThreadExecutor()
        analysis.setAnalyzer(executor) { proxy ->
            recognize(proxy, recognizer, onLines = { latestOnLines(it) }, onUnavailable = { latestOnUnavailable() })
        }
        try {
            provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            awaitCancellation()
        } catch (e: IllegalArgumentException) {
            // No back camera: nothing here can read the page.
            latestOnUnavailable()
        } finally {
            provider.unbind(preview, analysis)
            analysis.clearAnalyzer()
            recognizer.close()
            executor.shutdown()
        }
    }

    surfaceRequest?.let { CameraXViewfinder(surfaceRequest = it, modifier = modifier) }
}

// One frame through the text reader; the frame is released whatever happens. Task listeners run
// on the main thread.
@OptIn(ExperimentalGetImage::class)
private fun recognize(
    proxy: ImageProxy,
    recognizer: TextRecognizer,
    onLines: (List<ScannedLine>) -> Unit,
    onUnavailable: () -> Unit,
) {
    val image = proxy.image
    if (image == null) {
        proxy.close()
        return
    }
    recognizer.process(InputImage.fromMediaImage(image, proxy.imageInfo.rotationDegrees))
        .addOnSuccessListener { text ->
            onLines(
                text.textBlocks.flatMap { block ->
                    block.lines.mapNotNull { line ->
                        line.boundingBox?.let { box -> ScannedLine(line.text, box.left, box.top, box.right, box.bottom) }
                    }
                },
            )
        }
        .addOnFailureListener { e ->
            if ((e as? MlKitException)?.errorCode == MlKitException.UNAVAILABLE) onUnavailable()
        }
        .addOnCompleteListener { proxy.close() }
}
