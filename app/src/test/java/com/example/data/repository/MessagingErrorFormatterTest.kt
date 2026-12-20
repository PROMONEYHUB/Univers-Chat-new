package com.example.data.repository

import com.google.firebase.firestore.FirebaseFirestoreException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.SocketTimeoutException
import java.net.UnknownHostException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MessagingErrorFormatterTest {

    @Test
    fun `generated client message ids are unique and valid firestore ids`() {
        val id1 = MessagingErrorFormatter.generateClientMessageId()
        val id2 = MessagingErrorFormatter.generateClientMessageId()

        assertNotEquals(id1, id2)
        assertTrue(MessagingErrorFormatter.isValidClientMessageId(id1))
        assertTrue(MessagingErrorFormatter.isValidClientMessageId(id2))
        assertEquals(32, id1.length)
    }

    @Test
    fun `rejects invalid firestore message ids`() {
        assertFalse(MessagingErrorFormatter.isValidClientMessageId(null))
        assertFalse(MessagingErrorFormatter.isValidClientMessageId(""))
        assertFalse(MessagingErrorFormatter.isValidClientMessageId("bad/id"))
        assertFalse(MessagingErrorFormatter.isValidClientMessageId("has spaces"))
        assertFalse(MessagingErrorFormatter.isValidClientMessageId("a".repeat(129)))
    }

    @Test
    fun `formats firestore unavailable error for send action`() {
        val err = FirebaseFirestoreException(
            "UNAVAILABLE: Unable to resolve host",
            FirebaseFirestoreException.Code.UNAVAILABLE
        )
        assertEquals(
            "You're offline. Check your connection and tap Retry.",
            MessagingErrorFormatter.formatFriendlyError(err, isSendAction = true)
        )
    }

    @Test
    fun `formats firestore permission denied error cleanly`() {
        val err = FirebaseFirestoreException(
            "PERMISSION_DENIED: Missing or insufficient permissions.",
            FirebaseFirestoreException.Code.PERMISSION_DENIED
        )
        assertEquals(
            "You don't have permission to message this chat.",
            MessagingErrorFormatter.formatFriendlyError(err, isSendAction = true)
        )
    }

    @Test
    fun `formats network timeout and unknown host cleanly`() {
        assertEquals(
            "Connection timed out. Tap Retry to send.",
            MessagingErrorFormatter.formatFriendlyError(SocketTimeoutException("timeout"), isSendAction = true)
        )
        assertEquals(
            "No internet connection. Tap Retry once back online.",
            MessagingErrorFormatter.formatFriendlyError(UnknownHostException("offline"), isSendAction = true)
        )
    }

    @Test
    fun `formats validation error and hides multi-line stack dumps`() {
        assertEquals(
            "Message cannot be empty.",
            MessagingErrorFormatter.formatFriendlyError(IllegalArgumentException("Message cannot be empty."))
        )
        assertEquals(
            "Fallback",
            MessagingErrorFormatter.formatFriendlyError(
                RuntimeException("line1\nline2"),
                fallback = "Fallback"
            )
        )
    }
}
