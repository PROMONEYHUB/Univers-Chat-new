package com.example.data.local

import com.example.data.model.Conversation
import com.example.data.model.Message
import com.google.firebase.Timestamp
import java.util.Date

object LocalModelMappers {

    fun Conversation.toEntity(currentUserId: String): CachedConversationEntity {
        val lastMsgAt = lastMessageAt?.toDate()?.time ?: updatedAt?.toDate()?.time ?: createdAt?.toDate()?.time ?: 0L
        return CachedConversationEntity(
            id = id,
            type = type,
            title = title,
            topic = topic,
            createdBy = createdBy,
            participantIdsCsv = participantIds.joinToString(","),
            lastMessageText = lastMessageText,
            lastMessageSenderId = lastMessageSenderId,
            lastMessageSenderName = lastMessageSenderName,
            lastMessageType = lastMessageType,
            lastMessageAtMillis = lastMsgAt,
            unreadCount = unreadCountFor(currentUserId),
            isPinned = isPinnedBy(currentUserId),
            isMuted = isMutedBy(currentUserId),
            updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }

    fun Message.toEntity(status: String = CachedMessageEntity.SYNC_SENT): CachedMessageEntity {
        val createdMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis()
        val updatedMillis = updatedAt?.toDate()?.time ?: createdMillis
        return CachedMessageEntity(
            id = id,
            conversationId = conversationId,
            senderId = senderId,
            senderName = senderName,
            senderPhotoUrl = senderPhotoUrl,
            participantIdsCsv = participantIds.joinToString(","),
            type = type,
            text = text,
            imageBase64 = imageBase64,
            audioUrl = audioUrl,
            audioBase64 = audioBase64,
            audioDurationSec = audioDurationSec,
            isForwarded = isForwarded,
            replyToMessageId = replyToMessageId,
            replyToSenderName = replyToSenderName,
            replyToPreview = replyToPreview,
            pollQuestion = pollQuestion,
            isEdited = isEdited,
            isEncrypted = isEncrypted,
            e2eeVersion = e2eeVersion,
            ephemeralPublicKey = ephemeralPublicKey,
            encryptionIv = encryptionIv,
            senderIdentityKey = senderIdentityKey,
            createdAtMillis = createdMillis,
            updatedAtMillis = updatedMillis,
            syncStatus = status
        )
    }

    fun CachedMessageEntity.toDomainModel(): Message {
        return Message(
            id = id,
            conversationId = conversationId,
            senderId = senderId,
            senderName = senderName,
            senderPhotoUrl = senderPhotoUrl.orEmpty(),
            participantIds = if (participantIdsCsv.isBlank()) emptyList() else participantIdsCsv.split(","),
            type = type,
            text = text,
            imageBase64 = imageBase64,
            audioUrl = audioUrl,
            audioBase64 = audioBase64,
            audioDurationSec = audioDurationSec ?: 0,
            isForwarded = isForwarded,
            replyToMessageId = replyToMessageId,
            replyToSenderName = replyToSenderName,
            replyToPreview = replyToPreview,
            pollQuestion = pollQuestion,
            isEdited = isEdited,
            isEncrypted = isEncrypted,
            e2eeVersion = e2eeVersion,
            ephemeralPublicKey = ephemeralPublicKey,
            encryptionIv = encryptionIv,
            senderIdentityKey = senderIdentityKey,
            createdAt = Timestamp(Date(createdAtMillis)),
            updatedAt = Timestamp(Date(updatedAtMillis))
        )
    }
}
