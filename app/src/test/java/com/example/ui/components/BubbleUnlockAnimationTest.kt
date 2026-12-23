package com.example.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BubbleUnlockAnimationTest {

    @Test
    fun phaseFlagsMatchModalAndBlockingLifecycle() {
        assertFalse(BubbleUnlockPhase.IDLE.isModalVisible)
        assertFalse(BubbleUnlockPhase.IDLE.isOverlayBlocking)

        assertTrue(BubbleUnlockPhase.SCANNING.isModalVisible)
        assertTrue(BubbleUnlockPhase.SCANNING.isOverlayBlocking)
        assertEquals("Scanning", BubbleUnlockPhase.SCANNING.statusLabel)

        assertTrue(BubbleUnlockPhase.PROCESSING.isModalVisible)
        assertTrue(BubbleUnlockPhase.PROCESSING.isOverlayBlocking)
        assertEquals("Processing", BubbleUnlockPhase.PROCESSING.statusLabel)

        assertTrue(BubbleUnlockPhase.UNLOCKED.isModalVisible)
        assertTrue(BubbleUnlockPhase.UNLOCKED.isOverlayBlocking)
        assertEquals("Unlocked", BubbleUnlockPhase.UNLOCKED.statusLabel)

        assertFalse(BubbleUnlockPhase.WAVE_REVEAL.isModalVisible)
        assertTrue(BubbleUnlockPhase.WAVE_REVEAL.isOverlayBlocking)
    }

    @Test
    fun waveTimingsKeepMidpointWithinRevealDuration() {
        assertTrue(BubbleUnlockTimings.PROCESSING_MS > 0L)
        assertTrue(BubbleUnlockTimings.UNLOCKED_MS > 0L)
        assertTrue(BubbleUnlockTimings.WAVE_REVEAL_MS > BubbleUnlockTimings.REDUCED_WAVE_REVEAL_MS)
        assertTrue(BubbleUnlockTimings.WAVE_MIDPOINT_FRACTION in 0.25f..0.75f)
    }

    @Test
    fun computeBubbleWaveYStaysWithinHarmonicBounds() {
        val heightPx = 2000f
        val baseFraction = 0.5f
        val amplitudePx = 40f
        // Primary sin is [-1, 1] and harmonic 0.35 * cos is [-0.35, 0.35] => total <= 1.35 * amplitude
        val maxOffset = amplitudePx * 1.36f
        val baseY = baseFraction * heightPx

        for (step in 0..40) {
            val xf = step / 40f
            val y = computeBubbleWaveY(
                baseFractionY = baseFraction,
                heightPx = heightPx,
                xFraction = xf,
                phaseRad = xf * 6.28f,
                amplitudePx = amplitudePx
            )
            assertTrue("Wave Y $y out of bounds around $baseY", y in (baseY - maxOffset)..(baseY + maxOffset))
        }
    }
}
