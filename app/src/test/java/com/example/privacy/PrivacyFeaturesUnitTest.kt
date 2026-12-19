package com.example.privacy

import com.example.notifications.NotificationPreviewResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyFeaturesUnitTest {

    @Test
    fun disappearingOption_validatesAndComputesExpiry() {
        assertEquals(DisappearingOption.OFF, DisappearingOption.fromDurationMs(null))
        assertEquals(DisappearingOption.OFF, DisappearingOption.fromDurationMs(0L))
        assertEquals(DisappearingOption.DAY_1, DisappearingOption.fromDurationMs(86_400_000L))
        assertEquals(DisappearingOption.DAY_7, DisappearingOption.fromDurationMs(604_800_000L))
        assertEquals(DisappearingOption.DAY_90, DisappearingOption.fromDurationMs(7_776_000_000L))

        assertTrue(DisappearingOption.isValidDuration(null))
        assertTrue(DisappearingOption.isValidDuration(86_400_000L))
        assertFalse(DisappearingOption.isValidDuration(12_345L))

        val now = 1_000_000L
        assertNull(computeExpiresAtMillis(now, 0L))
        assertEquals(now + 86_400_000L, computeExpiresAtMillis(now, 86_400_000L))
        assertFalse(isMessageExpired(now + 1000L, now))
        assertTrue(isMessageExpired(now, now))
        assertTrue(isMessageExpired(now - 1L, now))
        assertFalse(isMessageExpired(null, now))
    }

    @Test
    fun filterStarredMessages_matchesTextSenderAndChatTitle() {
        val items = listOf(
            StarredMessageRecord("c1", "Design Team", "m1", "Asha", "Launch date is Friday", "text", 20L),
            StarredMessageRecord("c2", "Weekend Trip", "m2", "Rohan", "Book train tickets", "text", 10L)
        )
        assertEquals(2, filterStarredMessages(items, "").size)
        assertEquals(listOf("m1"), filterStarredMessages(items, "friday").map { it.messageId })
        assertEquals(listOf("m2"), filterStarredMessages(items, "rohan").map { it.messageId })
        assertEquals(listOf("m1"), filterStarredMessages(items, "design").map { it.messageId })
        assertTrue(filterStarredMessages(items, "missing").isEmpty())
    }

    @Test
    fun shouldRelockApp_respectsEnabledSecureAndTimeout() {
        val base = 10_000L
        assertFalse(shouldRelockApp(false, true, base, base + 999_999L, AppLockTimeout.IMMEDIATE))
        assertFalse(shouldRelockApp(true, false, base, base + 999_999L, AppLockTimeout.IMMEDIATE))
        assertTrue(shouldRelockApp(true, true, base, base, AppLockTimeout.IMMEDIATE))
        assertFalse(shouldRelockApp(true, true, base, base + 30_000L, AppLockTimeout.ONE_MIN))
        assertTrue(shouldRelockApp(true, true, base, base + 60_000L, AppLockTimeout.ONE_MIN))
        assertFalse(shouldRelockApp(true, true, base, base + 120_000L, AppLockTimeout.FIVE_MIN))
        assertTrue(shouldRelockApp(true, true, base, base + 300_000L, AppLockTimeout.FIVE_MIN))
        assertEquals(AppLockTimeout.FIFTEEN_MIN, AppLockTimeout.fromKey("15m"))
    }

    @Test
    fun hiddenChat_alwaysMasksNotificationPreview() {
        val result = NotificationPreviewResolver.selectPreviewText(
            globalPreviewEnabled = true,
            chatPreviewEnabled = true,
            rawPreview = "Secret text",
            decryptedPlaintext = "Decrypted secret",
            isHiddenChat = true
        )
        assertEquals(NotificationPreviewResolver.HIDDEN_GLOBAL_PLACEHOLDER, result)
    }
}
