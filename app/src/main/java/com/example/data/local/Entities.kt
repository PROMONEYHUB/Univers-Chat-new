package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Local Room cached entity for conversation summary list (local-first fast rendering).
 */
@Entity(
    tableName = "cached_conversations",
    indices = [
        Index(value = ["isPinned", "lastMessageAtMillis"]),
        Index(value = ["type"])
    ]
)
data class CachedConversationEntity(
    @PrimaryKey val id: String,
    val type: String,
    val name: String,
    val photoUrl: String,
    val title: String,
    val topic: String,
    val createdBy: String,
    val participantIdsCsv: String,
    val adminsCsv: String,
    val lastMessageText: String,
    val lastMessageSenderId: String,
    val lastMessageSenderName: String,
    val lastMessageType: String,
    val lastMessageAtMillis: Long,
    val unreadCount: Long,
    val isPinned: Boolean,
    val isMuted: Boolean,
    val updatedAtMillis: Long
)

/**
 * Local Room cached entity for messages with offline queue state and local-first fast pagination.
 */
@Entity(
    tableName = "cached_messages",
    indices = [
        Index(value = ["conversationId", "createdAtMillis"]),
        Index(value = ["syncStatus"])
    ]
)
data class CachedMessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val senderId: String,
    val senderName: String,
    val senderPhotoUrl: String?,
    val participantIdsCsv: String,
    val type: String,
    val text: String,
    val imageBase64: String?,
    val audioUrl: String?,
    val audioBase64: String?,
    val audioDurationSec: Int?,
    val isForwarded: Boolean,
    val replyToMessageId: String?,
    val replyToSenderName: String?,
    val replyToPreview: String?,
    val pollQuestion: String?,
    val isEdited: Boolean,
    val isEncrypted: Boolean,
    val e2eeVersion: Int = 0,
    val ephemeralPublicKey: String? = null,
    val encryptionIv: String? = null,
    val senderIdentityKey: String? = null,
    val linkPreviewUrl: String? = null,
    val linkPreviewTitle: String? = null,
    val linkPreviewDescription: String? = null,
    val linkPreviewImageUrl: String? = null,
    val linkPreviewSiteName: String? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val syncStatus: String = SYNC_SENT,
    val localRetryCount: Int = 0
) {
    companion object {
        const val SYNC_SENDING = "sending"
        const val SYNC_SENT = "sent"
        const val SYNC_FAILED = "failed"
    }
}

/**
 * Local Room cache for fetched URL link previews with 7-day retention.
 */
@Entity(
    tableName = "cached_link_previews",
    indices = [
        Index(value = ["cachedAtMillis"])
    ]
)
data class CachedLinkPreviewEntity(
    @PrimaryKey val normalizedUrl: String,
    val resolvedUrl: String,
    val title: String,
    val description: String,
    val imageUrl: String,
    val siteName: String,
    val cachedAtMillis: Long
)
