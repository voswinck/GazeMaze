package com.voswinck.gazemaze.gaze

import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Rect
import android.os.SystemClock
import android.util.Log
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.lifecycle.LifecycleOwner
import com.google.mediapipe.framework.image.BitmapImageBuilder
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/**
 * Watches the player's eyes through the front camera. Every analysed frame is reported to
 * [onGaze] from a background thread, with null when no face is in view.
 */
class EyeTracker(
    context: Context,
    private val onGaze: (GazeSample?) -> Unit,
    private val onFailure: (Throwable) -> Unit,
    private val onPreview: (Bitmap) -> Unit
) {
    private val appContext = context.applicationContext
    private val analysisExecutor = Executors.newSingleThreadExecutor()
    private var cameraProvider: ProcessCameraProvider? = null

    private val logsHealth =
        (appContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    // Only touched on analysisExecutor.
    private var detector: FaceGazeDetector? = null
    private var healthSinceMillis = 0L
    private var framesSeen = 0
    private var facesSeen = 0
    private var lidGapSum = 0f

    @Volatile
    private var stopped = false

    fun start(lifecycleOwner: LifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(appContext)
        providerFuture.addListener({
            if (stopped) {
                return@addListener
            }
            try {
                val provider = providerFuture.get()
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
                val sample = measure(frame)
                if (logsHealth) {
                    logHealth(sample)
                }
                onGaze(sample)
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
            // MPImage closes its bitmap, so keep it alive until the crop has been drawn.
            return BitmapImageBuilder(upright).build().use { image ->
                val detection = faceDetector.detect(image)
                val fallbackSide = minOf(upright.width, upright.height)
                val crop = detection?.eyeCrop ?: EyePreviewCrop(
                    (upright.width - fallbackSide) / 2,
                    (upright.height - fallbackSide) / 2,
                    fallbackSide
                )
                // Only the monitor is cropped and pixelated; detection uses the full frame.
                val thumbnail = createBitmap(96, 96)
                Canvas(thumbnail).drawBitmap(
                    upright,
                    Rect(crop.left, crop.top, crop.left + crop.side, crop.top + crop.side),
                    Rect(0, 0, thumbnail.width, thumbnail.height),
                    null
                )
                ContextCompat.getMainExecutor(appContext).execute {
                    if (!stopped) {
                        onPreview(thumbnail)
                    } else {
                        thumbnail.recycle()
                    }
                }
                detection?.gaze
            }
        } finally {
            upright.recycle()
            sensorBitmap.recycle()
        }
    }

    /** Tells a debug build's logcat how well this device and lighting follow the eyes. */
    private fun logHealth(sample: GazeSample?) {
        val now = SystemClock.elapsedRealtime()
        if (framesSeen == 0) {
            healthSinceMillis = now
        }
        framesSeen++
        if (sample != null) {
            facesSeen++
            lidGapSum += sample.eyeOpenness
        }
        val elapsed = now - healthSinceMillis
        if (elapsed >= HEALTH_LOG_MILLIS) {
            val framesPerSecond = (framesSeen - 1) * 1000 / elapsed
            val lidGap = if (facesSeen > 0) (lidGapSum / facesSeen * 100).roundToInt() else 0
            Log.d(
                TAG,
                "$framesPerSecond fps, face in $facesSeen of $framesSeen frames, " +
                    "lid gap $lidGap% of eye width"
            )
            framesSeen = 0
            facesSeen = 0
            lidGapSum = 0f
        }
    }

    private fun fail(failure: Throwable) {
        Log.e(TAG, "Eye tracking stopped", failure)
        stopped = true
        onFailure(failure)
    }

    private companion object {
        const val TAG = "EyeTracker"
        const val HEALTH_LOG_MILLIS = 2_000L
    }
}
