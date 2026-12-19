package com.example.audio

import com.example.privacy.TiltApplyTo
import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceSpeedAndGalleryTest {

    @Test
    fun normalizeVoicePlaybackSpeed_clampsToSupportedSteps() {
        assertEquals(1.0f, normalizeVoicePlaybackSpeed(0.5f), 0.001f)
        assertEquals(1.0f, normalizeVoicePlaybackSpeed(1.0f), 0.001f)
        assertEquals(1.5f, normalizeVoicePlaybackSpeed(1.45f), 0.001f)
        assertEquals(1.5f, normalizeVoicePlaybackSpeed(1.5f), 0.001f)
        assertEquals(2.0f, normalizeVoicePlaybackSpeed(1.95f), 0.001f)
        assertEquals(2.0f, normalizeVoicePlaybackSpeed(3.0f), 0.001f)
    }

    @Test
    fun nextVoicePlaybackSpeed_cyclesThrough1x_1_5x_2x() {
        assertEquals(1.5f, nextVoicePlaybackSpeed(1.0f), 0.001f)
        assertEquals(2.0f, nextVoicePlaybackSpeed(1.5f), 0.001f)
        assertEquals(1.0f, nextVoicePlaybackSpeed(2.0f), 0.001f)
    }

    @Test
    fun formatPlaybackSpeedLabel_returnsExpectedLabels() {
        assertEquals("1×", formatPlaybackSpeedLabel(1.0f))
        assertEquals("1.5×", formatPlaybackSpeedLabel(1.5f))
        assertEquals("2×", formatPlaybackSpeedLabel(2.0f))
    }

    @Test
    fun tiltApplyTo_hiddenChatsRoundTripsFromKey() {
        assertEquals(TiltApplyTo.HIDDEN_CHATS, TiltApplyTo.fromKey("hidden_chats"))
        assertEquals("Hidden chats only", TiltApplyTo.HIDDEN_CHATS.label)
    }
}
