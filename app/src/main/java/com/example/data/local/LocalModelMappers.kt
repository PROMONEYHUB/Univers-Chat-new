package com.example.data.local

import com.example.data.model.Conversation
import com.example.data.model.Message
import com.google.firebase.Timestamp
import java.util.Date

object LocalModelMappers {

    fun Conversation.toEntity(currentUserId: String): CachedConversationEntity {
        val lastMsgAt = lastMessageAt?.toDate()?.time ?: updatedAt?.toDate()?.time ?: createdAt?.toDate()?.time ?: 0L
        return CachedConversationEntity(
            id = id.orEmpty(),
            type = type ?: Conversation.TYPE_DIRECT,
            title = title.orEmpty(),
            topic = topic.orEmpty(),
            createdBy = createdBy.orEmpty(),
            participantIdsCsv = members.orEmpty().joinToString(","),
            lastMessageText = lastMessageText.orEmpty(),
            lastMessageSenderId = lastMessageSenderId.orEmpty(),
            lastMessageSenderName = lastMessageSenderName.orEmpty(),
            lastMessageType = lastMessageType.orEmpty(),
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
            id = id.orEmpty(),
            conversationId = conversationId.orEmpty(),
            senderId = senderId.orEmpty(),
            senderName = senderName.orEmpty(),
            senderPhotoUrl = senderPhotoUrl.orEmpty(),
            participantIdsCsv = members.orEmpty().joinToString(","),
            type = type ?: Message.TYPE_TEXT,
            text = text.orEmpty(),
            imageBase64 = imageBase64,
            audioUrl = audioUrl,
            audioBase64 = audioBase64,
            audioDurationSec = audioDurationSec ?: 0,
            isForwarded = isForwarded ?: false,
            replyToMessageId = replyToMessageId,
            replyToSenderName = replyToSenderName,
            replyToPreview = replyToPreview,
            pollQuestion = pollQuestion,
            isEdited = isEdited ?: false,
            isEncrypted = isEncrypted ?: false,
            e2eeVersion = e2eeVersion ?: 0,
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
            members = if (participantIdsCsv.isBlank()) emptyList() else participantIdsCsv.split(","),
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
