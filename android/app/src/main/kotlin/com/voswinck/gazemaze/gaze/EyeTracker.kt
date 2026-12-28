package com.voswinck.gazemaze.gaze

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.Executors

/**
 * Watches the player's eyes through the front camera. Every analysed frame is reported to
 * [onGaze] from a background thread, with null when no face is in view.
 */
class EyeTracker(
    context: Context,
    private val onGaze: (GazeSample?) -> Unit,
    private val onFailure: (Throwable) -> Unit
) {
    private val appContext = context.applicationContext
    private val analysisExecutor = Executors.newSingleThreadExecutor()
    private var cameraProvider: ProcessCameraProvider? = null

    // Only touched on analysisExecutor.
    private var detector: FaceGazeDetector? = null

    @Volatile
    private var stopped = false

    fun start(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        val providerFuture = ProcessCameraProvider.getInstance(appContext)
        providerFuture.addListener({
            if (stopped) {
                return@addListener
            }
            try {
                val provider = providerFuture.get()
                val preview = Preview.Builder().build()
                preview.surfaceProvider = previewView.surfaceProvider
                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setResolutionStrategy(
                                ResolutionStrategy(
                                    Size(640, 480),
                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                )
                            )
                            .build()
                    )
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()
                analysis.setAnalyzer(analysisExecutor, ::analyze)
                provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_FRONT_CAMERA,
                    preview,
                    analysis
                )
                cameraProvider = provider
            } catch (failure: Exception) {
                fail(failure)
            }
        }, ContextCompat.getMainExecutor(appContext))
    }

    fun stop() {
        stopped = true
        cameraProvider?.unbindAll()
        analysisExecutor.execute {
            detector?.close()
            detector = null
        }
        analysisExecutor.shutdown()
    }

    private fun analyze(frame: ImageProxy) {
        frame.use {
            if (stopped) {
                return
            }
            try {
                onGaze(measure(frame))
            } catch (failure: Exception) {
                fail(failure)
            } catch (failure: LinkageError) {
                // Thrown when the native face-landmark library cannot run on this device.
                fail(failure)
            }
        }
    }

    private fun measure(frame: ImageProxy): GazeSample? {
        val sensorBitmap = frame.toBitmap()
        // Upright and mirrored like a selfie, so image directions match screen directions.
        val transform = Matrix().apply {
            postRotate(frame.imageInfo.rotationDegrees.toFloat())
            postScale(-1f, 1f)
        }
        val upright = Bitmap.createBitmap(
            sensorBitmap, 0, 0, sensorBitmap.width, sensorBitmap.height, transform, false
        )
        try {
            val faceDetector = detector ?: FaceGazeDetector(appContext).also { detector = it }
            return faceDetector.detect(upright)
        } finally {
            upright.recycle()
            sensorBitmap.recycle()
        }
    }

    private fun fail(failure: Throwable) {
        Log.e(TAG, "Eye tracking stopped", failure)
        stopped = true
        onFailure(failure)
    }

    private companion object {
        const val TAG = "EyeTracker"
    }
}
