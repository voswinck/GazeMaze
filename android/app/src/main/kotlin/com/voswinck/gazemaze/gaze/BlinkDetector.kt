package com.voswinck.gazemaze.gaze

/** Recognises one deliberate two-eye close/reopen gesture, not a wink or tracking loss. */
class BlinkDetector {
    private var lastSample = 0L
    private var openSince: Long? = null
    private var closedSince: Long? = null
    private var lastClosedSample = 0L
    private var lastBlink: Long? = null

    @Synchronized
    fun update(sample: GazeSample?, timeNanos: Long, closedThreshold: Float): Boolean {
        if (timeNanos <= lastSample || timeNanos - lastSample > MAX_SAMPLE_GAP_NANOS) {
            openSince = null
            closedSince = null
        }
        lastSample = timeNanos
        if (sample == null || !sample.minEyeOpenness.isFinite() ||
            !sample.maxEyeOpenness.isFinite()
        ) {
            openSince = null
            closedSince = null
            return false
        }
        if (sample.minEyeOpenness >= closedThreshold * 1.2f) {
            val closed = closedSince
            val deliberate = closed != null &&
                lastClosedSample - closed >= MIN_CLOSED_NANOS &&
                timeNanos - closed <= MAX_CLOSED_NANOS &&
                (lastBlink?.let { timeNanos - it >= COOLDOWN_NANOS } ?: true)
            closedSince = null
            if (openSince == null) openSince = timeNanos
            if (deliberate) lastBlink = timeNanos
            return deliberate
        }
        if (sample.maxEyeOpenness <= closedThreshold) {
            lastClosedSample = timeNanos
            if (closedSince == null &&
                openSince?.let { timeNanos - it >= ARM_OPEN_NANOS } == true
            ) {
                closedSince = timeNanos
            }
            openSince = null
        }
        return false
    }

    @Synchronized
    fun isCoolingDown(timeNanos: Long): Boolean =
        lastBlink?.let { timeNanos - it < COOLDOWN_NANOS } ?: false

    @Synchronized
    fun reset() {
        lastSample = 0L
        openSince = null
        closedSince = null
        lastClosedSample = 0L
        lastBlink = null
    }

    private companion object {
        const val ARM_OPEN_NANOS = 120_000_000L
        const val MIN_CLOSED_NANOS = 220_000_000L
        const val MAX_CLOSED_NANOS = 800_000_000L
        const val MAX_SAMPLE_GAP_NANOS = 250_000_000L
        const val COOLDOWN_NANOS = 900_000_000L
    }
}
