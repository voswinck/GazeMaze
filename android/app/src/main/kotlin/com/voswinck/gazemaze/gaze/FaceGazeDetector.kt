package com.voswinck.gazemaze.gaze

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.voswinck.gazemaze.Vec2
import java.io.Closeable
import kotlin.math.max

/**
 * Finds a face in consecutive video frames and measures where its eyes point. The landmark
 * model is bundled with the app and runs on the device. Not thread-safe.
 */
class FaceGazeDetector(context: Context) : Closeable {
    private val landmarker: FaceLandmarker = FaceLandmarker.createFromOptions(
        context,
        FaceLandmarker.FaceLandmarkerOptions.builder()
            .setBaseOptions(
                BaseOptions.builder()
                    .setModelAssetPath(MODEL_ASSET)
                    .setDelegate(Delegate.CPU)
                    .build()
            )
            .setRunningMode(RunningMode.VIDEO)
            .setNumFaces(1)
            .build()
    )
    private var lastTimestampMillis = 0L

    /** [frame] must show the face upright. Returns null when no face is found. */
    fun detect(frame: Bitmap): GazeSample? {
        // The landmarker rejects timestamps that do not increase.
        val timestamp = max(SystemClock.uptimeMillis(), lastTimestampMillis + 1)
        lastTimestampMillis = timestamp
        val face = BitmapImageBuilder(frame).build()
            .use { landmarker.detectForVideo(it, timestamp) }
            .faceLandmarks()
            .firstOrNull()
        if (face == null || face.size < GazeEstimator.LANDMARK_COUNT) {
            return null
        }
        val width = frame.width.toFloat()
        val height = frame.height.toFloat()
        return GazeEstimator.estimate { index ->
            Vec2(face[index].x() * width, face[index].y() * height)
        }
    }

    override fun close() = landmarker.close()

    private companion object {
        const val MODEL_ASSET = "face_landmarker.task"
    }
}
