package com.voswinck.gazemaze.gaze

import com.voswinck.gazemaze.Vec2
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign

/**
 * Maps raw gaze measurements to a steering vector whose axes run from -1 to 1, with +x towards
 * the right edge of the screen and +y towards the bottom edge.
 */
class GazeCalibration private constructor(
    private val x: Axis,
    private val y: Axis,
    /** Lid gap, in eye widths, below which this player's eyes count as closed. */
    val blinkOpenness: Float
) {

    fun normalize(sample: GazeSample): Vec2 = Vec2(x.normalize(sample.x), y.normalize(sample.y))

    private class Axis(
        val centre: Float,
        val direction: Float,
        val negativeRange: Float,
        val positiveRange: Float
    ) {
        fun normalize(raw: Float): Float {
            val offset = direction * (raw - centre)
            val range = if (offset >= 0f) positiveRange else negativeRange
            return (offset / range).coerceIn(-1f, 1f)
        }
    }

    companion object {
        /**
         * Smallest raw offset treated as a full deflection. A phone screen spans only a few
         * degrees of eye rotation, so a smaller measured range would mostly amplify jitter.
         */
        const val MIN_RANGE = 0.025f

        /** Blink threshold used until the player's own lid gap has been measured. */
        const val DEFAULT_BLINK_OPENNESS = 0.1f

        // Looking down lowers the upper lid the most, so a blink is anything clearly below it.
        private const val BLINK_FRACTION_OF_DOWN_GAZE = 0.6f

        // Leaves room to reopen while still looking down, which narrows the eyes.
        private const val MAX_BLINK_FRACTION_OF_DOWN_GAZE = 0.7f

        /**
         * Builds the mapping from what was measured while the player looked at the middle of
         * the screen and at each of its edges. [closedOpenness] is the lid gap seen while the
         * player blinked, or null if no blink was caught.
         */
        fun fromTargets(
            centre: GazeSample,
            left: GazeSample,
            right: GazeSample,
            up: GazeSample,
            down: GazeSample,
            closedOpenness: Float? = null
        ) = GazeCalibration(
            x = axis(centre.x, left.x, right.x),
            y = axis(centre.y, up.y, down.y),
            blinkOpenness = if (closedOpenness == null) {
                max(DEFAULT_BLINK_OPENNESS, down.eyeOpenness * BLINK_FRACTION_OF_DOWN_GAZE)
            } else {
                min(
                    (closedOpenness + down.eyeOpenness) / 2f,
                    down.eyeOpenness * MAX_BLINK_FRACTION_OF_DOWN_GAZE
                )
            }
        )

        private fun axis(centre: Float, negativeEnd: Float, positiveEnd: Float): Axis {
            val span = positiveEnd - negativeEnd
            // The camera image is mirrored like a selfie, so raw values normally grow towards
            // the right and bottom of the screen. Trust the measurement when it is clear.
            val direction = if (abs(span) < MIN_RANGE) 1f else sign(span)
            return Axis(
                centre = centre,
                direction = direction,
                negativeRange = max(direction * (centre - negativeEnd), MIN_RANGE),
                positiveRange = max(direction * (positiveEnd - centre), MIN_RANGE)
            )
        }
    }
}

// Centre and the blinks on it come last, so the eyes are at rest when steering resumes.
enum class CalibrationTarget { Left, Right, Up, Down, Centre, Blink }

/**
 * Walks the player through looking at each [CalibrationTarget] and records where their eyes
 * rest on it, then how far their lids close when they blink.
 */
class CalibrationSession {
    private val measured = mutableMapOf<CalibrationTarget, GazeSample>()
    private val collected = mutableListOf<GazeSample>()
    private var targetIndex = 0
    private var secondsOnTarget = 0f

    val target: CalibrationTarget get() = CalibrationTarget.entries[targetIndex]
    val targetNumber: Int get() = targetIndex + 1
    val targetCount: Int get() = CalibrationTarget.entries.size

    /** How far the current target has been measured, from 0 to 1. */
    val progress: Float
        get() = (secondsOnTarget / targetSeconds).coerceIn(0f, 1f)

    private val targetSeconds: Float
        get() = SETTLE_SECONDS +
            if (target == CalibrationTarget.Blink) BLINK_SECONDS else SAMPLE_SECONDS

    /**
     * Advances the session by [seconds]. Time only counts while [eyesVisible]; [newSample] is
     * the latest measurement if one arrived since the previous call, blinks included. Returns
     * the finished calibration after the last target, otherwise null.
     */
    fun advance(seconds: Float, eyesVisible: Boolean, newSample: GazeSample?): GazeCalibration? {
        if (!eyesVisible) {
            return null
        }
        secondsOnTarget += seconds
        // The eyes need a moment to jump to a new target before they rest on it.
        if (secondsOnTarget < SETTLE_SECONDS) {
            return null
        }
        if (newSample != null) {
            collected += newSample
        }
        if (secondsOnTarget < targetSeconds || collected.size < MIN_SAMPLES) {
            return null
        }

        if (targetIndex < CalibrationTarget.entries.lastIndex) {
            measured[target] = restingGaze(collected)
            collected.clear()
            secondsOnTarget = 0f
            targetIndex++
            return null
        }
        val centre = measured.getValue(CalibrationTarget.Centre)
        return GazeCalibration.fromTargets(
            centre = centre,
            left = measured.getValue(CalibrationTarget.Left),
            right = measured.getValue(CalibrationTarget.Right),
            up = measured.getValue(CalibrationTarget.Up),
            down = measured.getValue(CalibrationTarget.Down),
            closedOpenness = closedGap(collected, centre.eyeOpenness)
        )
    }

    /** The lid gap while both eyes were shut, or null if they never clearly were. */
    private fun closedGap(samples: List<GazeSample>, openness: Float): Float? {
        val closed = samples
            .map { it.maxEyeOpenness }
            .filter { it < openness * CLOSED_FRACTION_OF_OPEN }
        return if (closed.size < MIN_CLOSED_SAMPLES) null else median(closed)
    }

    /**
     * Where the eyes rested, leaving out blinks. They are told apart by this player's own lid
     * gap, because no fixed threshold fits every face before it has been calibrated.
     */
    private fun restingGaze(samples: List<GazeSample>): GazeSample {
        val usualOpenness = median(samples.map { it.eyeOpenness })
        val open = samples
            .filter { it.eyeOpenness >= usualOpenness * OPEN_FRACTION_OF_USUAL }
            .ifEmpty { samples }
        return GazeSample(
            x = median(open.map { it.x }),
            y = median(open.map { it.y }),
            eyeOpenness = median(open.map { it.eyeOpenness })
        )
    }

    private fun median(values: List<Float>): Float = values.sorted()[values.size / 2]

    private companion object {
        const val SETTLE_SECONDS = 0.8f
        const val SAMPLE_SECONDS = 1f
        const val MIN_SAMPLES = 5
        const val OPEN_FRACTION_OF_USUAL = 0.7f
        const val BLINK_SECONDS = 3f
        const val MIN_CLOSED_SAMPLES = 3
        const val CLOSED_FRACTION_OF_OPEN = 0.6f
    }
}
