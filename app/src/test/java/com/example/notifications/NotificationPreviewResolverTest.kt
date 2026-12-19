package com.example.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationPreviewResolverTest {

    @Test
    fun isEncryptedPlaceholder_detectsLockedPlaceholderOnly() {
        assertTrue(NotificationPreviewResolver.isEncryptedPlaceholder("🔒 Encrypted message"))
        assertTrue(NotificationPreviewResolver.isEncryptedPlaceholder("  🔒 Encrypted message  "))
        assertFalse(NotificationPreviewResolver.isEncryptedPlaceholder("Hey there!"))
        assertFalse(NotificationPreviewResolver.isEncryptedPlaceholder("Encrypted message without lock"))
        assertFalse(NotificationPreviewResolver.isEncryptedPlaceholder(""))
    }

    @Test
    fun selectPreviewText_globalDisabledAlwaysReturnsNewMessage() {
        val result = NotificationPreviewResolver.selectPreviewText(
            globalPreviewEnabled = false,
            chatPreviewEnabled = true,
            rawPreview = "🔒 Encrypted message",
            decryptedPlaintext = "Secret hello"
        )
        assertEquals("New message", result)
    }

    @Test
    fun selectPreviewText_chatDisabledShowsEncryptedMessage() {
        val result = NotificationPreviewResolver.selectPreviewText(
            globalPreviewEnabled = true,
            chatPreviewEnabled = false,
            rawPreview = "Hello friend",
            decryptedPlaintext = "Hello friend"
        )
        assertEquals("🔒 Encrypted message", result)
    }

    @Test
    fun selectPreviewText_defaultEnabledShowsDecryptedMessageText() {
        val result = NotificationPreviewResolver.selectPreviewText(
            globalPreviewEnabled = true,
            chatPreviewEnabled = true,
            rawPreview = "🔒 Encrypted message",
            decryptedPlaintext = "See you at 6pm!"
        )
        assertEquals("See you at 6pm!", result)
    }

    @Test
    fun selectPreviewText_fallsBackToRawWhenDecryptUnavailable() {
        val result = NotificationPreviewResolver.selectPreviewText(
            globalPreviewEnabled = true,
            chatPreviewEnabled = true,
            rawPreview = "🔒 Encrypted message",
            decryptedPlaintext = null
        )
        assertEquals("🔒 Encrypted message", result)
    }

    @Test
    fun selectPreviewText_preservesNormalUnencryptedPreview() {
        val result = NotificationPreviewResolver.selectPreviewText(
            globalPreviewEnabled = true,
            chatPreviewEnabled = true,
            rawPreview = "📷 Photo",
            decryptedPlaintext = null
        )
        assertEquals("📷 Photo", result)
    }
}
