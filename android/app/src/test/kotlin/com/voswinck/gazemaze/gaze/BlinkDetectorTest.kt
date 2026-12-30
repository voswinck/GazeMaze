package com.voswinck.gazemaze.gaze

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class BlinkDetectorTest {
    private val detector = BlinkDetector()
    private var clock = 1_000_000_000L
    private val open = GazeSample(0f, 0f, 0.3f)
    private val closed = GazeSample(0f, 0f, 0.02f)

    private fun feed(sample: GazeSample?, milliseconds: Int): Int {
        var blinks = 0
        repeat(milliseconds / 50) {
            clock += 50_000_000L
            if (detector.update(sample, clock, 0.1f)) blinks++
        }
        return blinks
    }

    @Test
    fun deliberateClosureTriggersOnceOnReopeningAndMustRearm() {
        assertEquals(0, feed(open, 250))
        assertEquals(0, feed(closed, 300))
        assertEquals(1, feed(open, 250))
        assertEquals(0, feed(closed, 300))
        assertEquals(0, feed(open, 500))
        assertEquals(0, feed(closed, 300))
        assertEquals(1, feed(open, 100))
    }

    @Test
    fun quickBlinksAndLongClosuresDoNotJump() {
        feed(open, 250)
        feed(closed, 100)
        assertEquals(0, feed(open, 250))
        assertEquals(0, feed(closed, 1200))
        assertEquals(0, feed(open, 250))
    }

    @Test
    fun winksAndLookingDownDoNotCountAsBothEyesClosed() {
        feed(open, 250)
        feed(GazeSample(0f, 0f, 0.16f, 0.02f, 0.3f), 400)
        assertEquals(0, feed(open, 250))
        feed(GazeSample(0f, 0.2f, 0.16f), 400)
        assertEquals(0, feed(open, 250))
    }

    @Test
    fun trackingLossOrStalledFramesCancelTheGesture() {
        feed(open, 250)
        feed(closed, 250)
        feed(null, 50)
        assertEquals(0, feed(open, 250))
        feed(closed, 250)
        clock += 350_000_000L
        assertFalse(detector.update(open, clock, 0.1f))
    }

    @Test
    fun closedEyesAtStartupOrAfterResetCannotTrigger() {
        feed(closed, 300)
        assertEquals(0, feed(open, 250))
        feed(closed, 300)
        detector.reset()
        assertEquals(0, feed(open, 250))
    }

    @Test
    fun oneClosedCameraFrameCannotBecomeADeliberateBlinkAfterADelay() {
        feed(open, 250)
        feed(closed, 50)
        clock += 250_000_000L

        assertFalse(detector.update(open, clock, 0.1f))
    }
}
