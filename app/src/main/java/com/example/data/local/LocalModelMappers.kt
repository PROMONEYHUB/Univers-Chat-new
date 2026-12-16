package com.example.data.local

import com.example.data.model.Conversation
import com.example.data.model.Message
import com.example.data.model.toMillisSafe
import com.google.firebase.Timestamp
import java.util.Date

object LocalModelMappers {

    fun Conversation.toEntity(currentUserId: String): CachedConversationEntity {
        val lastMsgAt = lastMessageAt?.toMillisSafe()
            ?: updatedAt?.toMillisSafe()
            ?: createdAt?.toMillisSafe()
            ?: 0L
        val resolvedName = name?.takeIf { it.isNotBlank() } ?: title.orEmpty()
        return CachedConversationEntity(
            id = id.orEmpty(),
            type = type ?: Conversation.TYPE_DIRECT,
            name = resolvedName.take(160),
            photoUrl = photoUrl.orEmpty().take(60_000),
            title = title.orEmpty().take(160),
            topic = topic.orEmpty().take(240),
            createdBy = createdBy.orEmpty(),
            participantIdsCsv = members.orEmpty().take(256).joinToString(","),
            adminsCsv = admins.orEmpty().take(256).joinToString(","),
            lastMessageText = lastMessageText.orEmpty().take(400),
            lastMessageSenderId = lastMessageSenderId.orEmpty(),
            lastMessageSenderName = lastMessageSenderName.orEmpty().take(80),
            lastMessageType = lastMessageType.orEmpty(),
            lastMessageAtMillis = lastMsgAt,
            unreadCount = unreadCountFor(currentUserId),
            isPinned = isPinnedBy(currentUserId),
            isMuted = isMutedBy(currentUserId),
            updatedAtMillis = updatedAt?.toMillisSafe() ?: System.currentTimeMillis()
        )
    }

    fun Message.toEntity(status: String = CachedMessageEntity.SYNC_SENT): CachedMessageEntity {
        val createdMillis = createdAt?.toMillisSafe() ?: System.currentTimeMillis()
        val updatedMillis = updatedAt?.toMillisSafe() ?: createdMillis
        return CachedMessageEntity(
            id = id.orEmpty(),
            conversationId = conversationId.orEmpty(),
            senderId = senderId.orEmpty(),
            senderName = senderName.orEmpty(),
            senderPhotoUrl = senderPhotoUrl.orEmpty().take(60_000),
            participantIdsCsv = members.orEmpty().take(256).joinToString(","),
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
            linkPreviewUrl = linkPreview?.url,
            linkPreviewTitle = linkPreview?.title,
            linkPreviewDescription = linkPreview?.description,
            linkPreviewImageUrl = linkPreview?.imageUrl,
            linkPreviewSiteName = linkPreview?.siteName,
            createdAtMillis = createdMillis,
            updatedAtMillis = updatedMillis,
            syncStatus = status
        )
    }

    fun CachedMessageEntity.toDomainModel(): Message {
        val restoredPreview = linkPreviewUrl?.takeIf { it.isNotBlank() }?.let { url ->
            com.example.data.model.LinkPreview(
                url = url,
                title = linkPreviewTitle,
                description = linkPreviewDescription,
                imageUrl = linkPreviewImageUrl,
                siteName = linkPreviewSiteName
            ).takeIf { it.hasDisplayableContent() }
        }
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
            linkPreview = restoredPreview,
            createdAt = Timestamp(Date(createdAtMillis)),
            updatedAt = Timestamp(Date(updatedAtMillis))
        )
    }

    fun CachedConversationEntity.toDomainModel(currentUserId: String): Conversation {
        val memberList = if (participantIdsCsv.isBlank()) {
            emptyList()
        } else {
            participantIdsCsv.split(",").filter { it.isNotBlank() }
        }
        val adminList = if (adminsCsv.isBlank()) {
            emptyList()
        } else {
            adminsCsv.split(",").filter { it.isNotBlank() }
        }
        return Conversation(
            id = id,
            type = type,
            name = name.ifBlank { title },
            photoUrl = photoUrl,
            title = title,
            topic = topic,
            createdBy = createdBy,
            members = memberList,
            admins = adminList,
            lastMessageText = lastMessageText,
            lastMessageSenderId = lastMessageSenderId,
            lastMessageSenderName = lastMessageSenderName,
            lastMessageType = lastMessageType,
            lastMessageAt = Timestamp(Date(lastMessageAtMillis)),
            unreadCounts = if (currentUserId.isNotBlank() && unreadCount > 0L) {
                mapOf(currentUserId to unreadCount)
            } else {
                emptyMap()
            },
            pinnedBy = if (isPinned && currentUserId.isNotBlank()) {
                mapOf(currentUserId to true)
            } else {
                emptyMap()
            },
            mutedBy = if (isMuted && currentUserId.isNotBlank()) {
                mapOf(currentUserId to true)
            } else {
                emptyMap()
            },
            updatedAt = Timestamp(Date(updatedAtMillis))
        )
    }
}
