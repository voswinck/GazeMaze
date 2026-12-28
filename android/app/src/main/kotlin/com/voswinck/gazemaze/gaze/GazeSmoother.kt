package com.voswinck.gazemaze.gaze

import kotlin.math.exp

/** Low-pass filter that takes the frame-to-frame jitter out of the iris landmarks. */
class GazeSmoother(private val timeConstantSeconds: Float = 0.12f) {
    private var smoothed: GazeSample? = null
    private var lastTimeNanos = 0L

    fun update(sample: GazeSample, timeNanos: Long): GazeSample {
        val previous = smoothed
        val result = if (previous == null) {
            sample
        } else {
            val elapsed = (timeNanos - lastTimeNanos).coerceAtLeast(0L) / 1e9f
            val weight = 1f - exp(-elapsed / timeConstantSeconds)
            GazeSample(
                x = previous.x + (sample.x - previous.x) * weight,
                y = previous.y + (sample.y - previous.y) * weight,
                eyeOpenness = sample.eyeOpenness
            )
        }
        smoothed = result
        lastTimeNanos = timeNanos
        return result
    }

    fun reset() {
        smoothed = null
    }
}
