package com.example.privacy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class TiltProtectionEngineTest {

    @Test
    fun gravityVector_computesExactTiltAngleInDegrees() {
        val baseline = GravityVector(0f, 9.81f, 0f)
        val same = GravityVector(0f, 9.81f, 0f)
        val tilted45Rad = Math.toRadians(45.0)
        val tilted45 = GravityVector(
            x = (9.81 * sin(tilted45Rad)).toFloat(),
            y = (9.81 * cos(tilted45Rad)).toFloat(),
            z = 0f
        )
        val perpendicular = GravityVector(9.81f, 0f, 0f)

        assertEquals(0f, same.tiltAngleDegrees(baseline), 0.01f)
        assertEquals(45f, tilted45.tiltAngleDegrees(baseline), 0.05f)
        assertEquals(90f, perpendicular.tiltAngleDegrees(baseline), 0.05f)
    }

    @Test
    fun gravityVector_returnsZeroForDegenerateVector() {
        val baseline = GravityVector(0f, 0f, 0f)
        assertEquals(0f, GravityVector(0f, 9.81f, 0f).tiltAngleDegrees(baseline), 0.001f)
        assertNull(baseline.normalized())
    }

    @Test
    fun hysteresisStateMachine_requires150msAboveAnd200msBelowMinus8() {
        val sm = TiltHysteresisStateMachine(
            hideDelayMs = 150L,
            showDelayMs = 200L,
            hysteresisDegrees = 8f
        )
        val threshold = 30f

        // Stay just above threshold for 100ms: must still be visible
        assertFalse(sm.update(35f, threshold, nowMs = 0L))
        assertFalse(sm.update(35f, threshold, nowMs = 100L))

        // At 150ms above threshold: triggers hide
        assertTrue(sm.update(35f, threshold, nowMs = 150L))

        // Drop to 25° (below 30° threshold, NOT below 30 - 8 = 22°): stays hidden
        assertTrue(sm.update(25f, threshold, nowMs = 200L))
        assertTrue(sm.update(25f, threshold, nowMs = 1000L))

        // Drop to 20° (below 22°) for 150ms: still hidden until 200ms
        assertTrue(sm.update(20f, threshold, nowMs = 1100L))
        assertTrue(sm.update(20f, threshold, nowMs = 1250L))

        // At 200ms below 22°: becomes visible again
        assertFalse(sm.update(20f, threshold, nowMs = 1300L))
    }

    @Test
    fun hysteresisStateMachine_resetsTimerWhenAngleBrevityDrops() {
        val sm = TiltHysteresisStateMachine()
        assertFalse(sm.update(32f, 30f, nowMs = 0L))
        assertFalse(sm.update(32f, 30f, nowMs = 100L))
        // Dips back under threshold
        assertFalse(sm.update(28f, 30f, nowMs = 120L))
        // Rises again: timer must start fresh from 200L
        assertFalse(sm.update(32f, 30f, nowMs = 200L))
        assertFalse(sm.update(32f, 30f, nowMs = 340L))
        assertTrue(sm.update(32f, 30f, nowMs = 350L))
    }

    @Test
    fun accelerometerGravityFilter_smoothsWithAlpha08() {
        val filter = AccelerometerGravityFilter(alpha = 0.8f)
        val first = filter.filter(0f, 10f, 0f)
        assertEquals(10f, first.y, 0.001f)

        val second = filter.filter(10f, 0f, 0f)
        // Expected: 0.8 * 0 + 0.2 * 10 = 2.0, 0.8 * 10 + 0.2 * 0 = 8.0
        assertEquals(2.0f, second.x, 0.001f)
        assertEquals(8.0f, second.y, 0.001f)
    }

    @Test
    fun calibrationAccumulator_averagesAndNormalizesSamples() {
        val acc = TiltCalibrationAccumulator()
        assertNull(acc.computeBaseline())

        acc.add(GravityVector(0f, 9f, 0f))
        acc.add(GravityVector(0f, 10f, 0f))
        val baseline = acc.computeBaseline()
        assertNotNull(baseline)
        assertEquals(1f, baseline!!.magnitude(), 0.001f)
        assertEquals(1f, baseline.y, 0.001f)
    }

    @Test
    fun sensitivityDefaultsAndThresholdsMatchSpec() {
        assertEquals(40f, TiltSensitivity.LOW.thresholdDegrees, 0.001f)
        assertEquals(30f, TiltSensitivity.MEDIUM.thresholdDegrees, 0.001f)
        assertEquals(20f, TiltSensitivity.HIGH.thresholdDegrees, 0.001f)
        assertEquals(TiltSensitivity.MEDIUM, TiltSensitivity.fromKey("unknown"))
        assertEquals(TiltApplyTo.ALL_CHATS, TiltApplyTo.fromKey("unknown"))
    }
}
