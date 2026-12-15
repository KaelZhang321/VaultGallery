package com.vaultgallery.app.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PanicGestureDetectorTest {

    @Test
    fun shakeDetector_requiresTwoStrongPeaksWithinWindow() {
        val detector = PanicGestureDetector()

        // Normal resting gravity (~9.81 m/s^2)
        assertFalse(detector.onSample(0f, 0f, 9.81f, nowMs = 1000L, shakeEnabled = true, flipEnabled = false))

        // Single peak ~3g -> should not trigger yet
        assertFalse(detector.onSample(28f, 0f, 9.81f, nowMs = 1200L, shakeEnabled = true, flipEnabled = false))

        // Too-close duplicate peak (< 160ms) -> debounced
        assertFalse(detector.onSample(-28f, 0f, 9.81f, nowMs = 1280L, shakeEnabled = true, flipEnabled = false))

        // Second strong peak 250ms later -> triggers panic lock!
        assertTrue(detector.onSample(30f, 0f, 9.81f, nowMs = 1450L, shakeEnabled = true, flipEnabled = false))
    }

    @Test
    fun flipFaceDownDetector_requiresUprightTransitionAndHold() {
        val detector = PanicGestureDetector()

        // Already face-down without seeing upright first -> does NOT false-trigger
        assertFalse(detector.onSample(0f, 0f, -9.8f, nowMs = 1000L, shakeEnabled = false, flipEnabled = true))
        assertFalse(detector.onSample(0f, 0f, -9.8f, nowMs = 1600L, shakeEnabled = false, flipEnabled = true))

        // User holds phone upright
        assertFalse(detector.onSample(0f, 2f, 9.5f, nowMs = 2000L, shakeEnabled = false, flipEnabled = true))

        // User flips face-down onto table
        assertFalse(detector.onSample(0.2f, -0.3f, -9.6f, nowMs = 2200L, shakeEnabled = false, flipEnabled = true))
        // Held only 200ms -> not yet
        assertFalse(detector.onSample(0.1f, -0.2f, -9.7f, nowMs = 2400L, shakeEnabled = false, flipEnabled = true))
        // Held 400ms (>= 350ms) -> triggers panic lock!
        assertTrue(detector.onSample(0.1f, -0.1f, -9.6f, nowMs = 2600L, shakeEnabled = false, flipEnabled = true))
    }

    @Test
    fun disabledFlags_neverTrigger() {
        val detector = PanicGestureDetector()
        assertFalse(detector.onSample(40f, 0f, 0f, nowMs = 1000L, shakeEnabled = false, flipEnabled = false))
        assertFalse(detector.onSample(40f, 0f, 0f, nowMs = 1300L, shakeEnabled = false, flipEnabled = false))
    }
}
