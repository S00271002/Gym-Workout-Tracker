package com.example.gymworkouttracker

import org.junit.Assert.*
import org.junit.Test

class SensorGesturesTest {
    @Test
    fun stationaryPhoneRequiresFullHold() {
        val detector = StillnessDetector()
        assertFalse(detector.update(0f, 0f, 9.80665f, 0))
        assertFalse(detector.update(0f, 0f, 9.80665f, 100))
        assertFalse(detector.update(0f, 0f, 9.80665f, 1599))
        assertTrue(detector.update(0f, 0f, 9.80665f, 1600))
    }

    @Test
    fun changingGravityDirectionIsMotionEvenWhenMagnitudeIsConstant() {
        val detector = StillnessDetector()
        for (index in 0..25) {
            val x = if (index % 2 == 0) 9.80665f else 0f
            val z = if (index % 2 == 0) 0f else 9.80665f
            assertFalse(detector.update(x, 0f, z, index * 100L))
        }
    }

    @Test
    fun movementAndLifecycleResetRestartTheHold() {
        val detector = StillnessDetector()
        detector.update(0f, 0f, 9.80665f, 0)
        detector.update(0f, 0f, 9.80665f, 100)
        assertFalse(detector.update(9.80665f, 0f, 0f, 1500))
        assertFalse(detector.update(9.80665f, 0f, 0f, 1600))
        assertTrue(detector.update(9.80665f, 0f, 0f, 3100))
        detector.reset()
        assertFalse(detector.update(9.80665f, 0f, 0f, 5000))
        assertFalse(detector.update(9.80665f, 0f, 0f, 5100))
    }

    @Test
    fun invalidOrFreeFallSamplesDoNotStartCountdown() {
        val detector = StillnessDetector()
        assertFalse(detector.update(Float.NaN, 0f, 0f, 0))
        assertFalse(detector.update(0f, 0f, 0f, 100))
        assertFalse(detector.update(0f, 0f, 0f, 2000))
    }

    @Test
    fun coverRequiresUncoveredStartAndOnlyTriggersOnce() {
        val detector = CoverGestureDetector()
        assertFalse(detector.update(true, 0))
        assertFalse(detector.update(false, 50))
        assertFalse(detector.update(true, 100))
        assertTrue(detector.update(false, 300))
        assertFalse(detector.update(false, 400))
    }

    @Test
    fun shortLongAndInterruptedCoversAreIgnored() {
        val detector = CoverGestureDetector()
        detector.update(false, 0)
        detector.update(true, 100)
        assertFalse(detector.update(false, 200))
        detector.update(true, 300)
        assertFalse(detector.update(false, 2500))
        detector.update(true, 2600)
        detector.reset()
        assertFalse(detector.update(false, 2800))
    }
}
