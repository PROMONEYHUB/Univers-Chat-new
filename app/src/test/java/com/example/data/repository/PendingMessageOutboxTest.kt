package com.example.data.repository

import com.google.firebase.firestore.FirebaseFirestoreException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PendingMessageOutboxTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun sampleEntry(
        id: String,
        conversationId: String = "conv_1",
        text: String = "Hey there!",
        createdAtMillis: Long = 1000L,
        retryable: Boolean = true
    ) = PendingOutboxEntry(
        id = id,
        conversationId = conversationId,
        senderId = "user_a",
        senderName = "Aarav",
        senderPhotoUrl = "https://example.com/a.jpg",
        members = listOf("user_a", "user_b"),
        text = text,
        replyToMessageId = "reply_1",
        replyToSenderName = "Shivam",
        replyToPreview = "Original",
        createdAtMillis = createdAtMillis,
        attemptCount = 1,
        lastError = "offline",
        retryable = retryable
    )

    @Test
    fun jsonRoundTrip_preservesAllFields() {
        val entries = listOf(
            sampleEntry("m1", "conv_1", "Hello 🫧", 1000L, retryable = true),
            sampleEntry("m2", "conv_2", "Check this out", 2000L, retryable = false)
        )
        val encoded = PendingMessageOutbox.encodeEntriesJson(entries)
        val decoded = PendingMessageOutbox.decodeEntriesJson(encoded)
        assertEquals(entries, decoded)
    }

    @Test
    fun enqueuePersistAcrossRestart_andFilterByConversation() {
        val file = File(tempFolder.root, "pending_outbox_user_a.json")
        val firstSession = PendingMessageOutbox(file)
        firstSession.enqueue(sampleEntry("m1", "conv_1", "First", 2000L))
        firstSession.enqueue(sampleEntry("m2", "conv_2", "Other chat", 1500L))
        firstSession.enqueue(sampleEntry("m3", "conv_1", "Second", 1000L))

        // Simulate app restart with fresh instance pointing at the same file
        val restartedSession = PendingMessageOutbox(file)
        val conv1 = restartedSession.getForConversation("conv_1")
        assertEquals(listOf("m3", "m1"), conv1.map { it.id })
        assertEquals(listOf("m2"), restartedSession.getForConversation("conv_2").map { it.id })
    }

    @Test
    fun markAttemptFailed_andRemove_updatePersistedState() {
        val file = File(tempFolder.root, "pending_outbox_user_a.json")
        val outbox = PendingMessageOutbox(file)
        outbox.enqueue(sampleEntry("m1", "conv_1", "Retry me", 1000L, retryable = true))
        outbox.markAttemptFailed("m1", "Permission denied", retryable = false)

        val updated = PendingMessageOutbox(file).getForConversation("conv_1").single()
        assertEquals(2, updated.attemptCount)
        assertEquals("Permission denied", updated.lastError)
        assertFalse(updated.retryable)

        outbox.remove("m1")
        assertTrue(PendingMessageOutbox(file).getAll().isEmpty())
    }

    @Test
    fun isRetryableSendError_distinguishesTransientFromPermanent() {
        assertTrue(PendingMessageOutbox.isRetryableSendError(IOException("No internet")))
        assertTrue(
            PendingMessageOutbox.isRetryableSendError(
                FirebaseFirestoreException("Offline", FirebaseFirestoreException.Code.UNAVAILABLE)
            )
        )
        assertTrue(
            PendingMessageOutbox.isRetryableSendError(
                FirebaseFirestoreException("Timeout", FirebaseFirestoreException.Code.DEADLINE_EXCEEDED)
            )
        )
        assertFalse(
            PendingMessageOutbox.isRetryableSendError(
                FirebaseFirestoreException("Denied", FirebaseFirestoreException.Code.PERMISSION_DENIED)
            )
        )
        assertFalse(
            PendingMessageOutbox.isRetryableSendError(
                FirebaseFirestoreException("Unauth", FirebaseFirestoreException.Code.UNAUTHENTICATED)
            )
        )
        assertFalse(
            PendingMessageOutbox.isRetryableSendError(
                FirebaseFirestoreException("Bad arg", FirebaseFirestoreException.Code.INVALID_ARGUMENT)
            )
        )
    }
}
