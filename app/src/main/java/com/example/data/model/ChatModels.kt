package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

@Immutable
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@Immutable
@IgnoreExtraProperties
data class PrivateUser(
    @DocumentId val id: String? = null,
    val userId: String? = null,
    val email: String? = null,
    val readReceiptsEnabled: Boolean? = null,
    val notificationsEnabled: Boolean? = null,
    val blockedUserIds: List<String>? = null,
    val contactHashes: List<String>? = null,
    val fcmTokens: List<String>? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@Immutable
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String? = null,
    val userId: String? = null,
    val displayName: String? = null,
    val handle: String? = null,
    val bio: String? = null,
    val photoUrl: String? = null,
    val statusVibe: String? = null,
    val e2eeIdentityKey: String? = null,
    @get:PropertyName("isOnline") @field:PropertyName("isOnline")
    val isOnline: Boolean? = null,
    @get:PropertyName("isDiscoverable") @field:PropertyName("isDiscoverable")
    val isDiscoverable: Boolean? = null,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isCurrentlyOnline(
        nowMillis: Long = System.currentTimeMillis(),
        staleAfterMillis: Long = 65_000L
    ): Boolean {
        if (isOnline != true) return false
        val seen = lastSeenAt?.toMillisSafe() ?: return false
        return (nowMillis - seen) <= staleAfterMillis
    }

    fun formatLastSeenText(
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        if (isCurrentlyOnline(nowMillis)) return "online"
        val seenDate = lastSeenAt?.toDate() ?: return "offline"
        val diffMillis = nowMillis - seenDate.time
        if (diffMillis < 60_000L) return "last seen just now"
        val calNow = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
        val calSeen = java.util.Calendar.getInstance().apply { time = seenDate }
        val timeFmt = java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault()).format(seenDate)
        return when {
            calNow.get(java.util.Calendar.YEAR) == calSeen.get(java.util.Calendar.YEAR) &&
                calNow.get(java.util.Calendar.DAY_OF_YEAR) == calSeen.get(java.util.Calendar.DAY_OF_YEAR) ->
                "last seen today at $timeFmt"
            calNow.get(java.util.Calendar.YEAR) == calSeen.get(java.util.Calendar.YEAR) &&
                calNow.get(java.util.Calendar.DAY_OF_YEAR) - calSeen.get(java.util.Calendar.DAY_OF_YEAR) == 1 ->
                "last seen yesterday at $timeFmt"
            else -> {
                val dateFmt = java.text.SimpleDateFormat("MMM d", java.util.Locale.getDefault()).format(seenDate)
                "last seen $dateFmt at $timeFmt"
            }
        }
    }
}

@Keep
@Immutable
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String? = null,
    val type: String? = null,
    val title: String? = null,
    val topic: String? = null,
    val createdBy: String? = null,
    val members: List<String>? = null,
    val participantNames: Map<String, String>? = null,
    val participantPhotos: Map<String, String>? = null,
    val lastMessageText: String? = null,
    val lastMessageSenderId: String? = null,
    val lastMessageSenderName: String? = null,
    val lastMessageType: String? = null,
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val unreadCounts: Map<String, Long>? = null,
    val pinnedBy: Map<String, Boolean>? = null,
    val mutedBy: Map<String, Boolean>? = null,
    val pinnedMessageId: String? = null,
    val pinnedMessagePreview: String? = null,
    val pinnedMessageSenderName: String? = null,
    val typingBy: Map<String, Timestamp>? = null,
    val lastReadAt: Map<String, Timestamp>? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun displayTitleFor(currentUserId: String): String {
        if (type == TYPE_GROUP) return title.orEmpty().ifBlank { "Group" }
        val otherId = members.orEmpty().firstOrNull { it != currentUserId }
        return if (otherId != null) {
            participantNames?.get(otherId)?.takeIf { it.isNotBlank() } ?: "Direct Chat"
        } else {
            "Saved Messages"
        }
    }

    fun otherParticipantId(currentUserId: String): String? {
        return if (type != TYPE_GROUP) members.orEmpty().firstOrNull { it != currentUserId } else null
    }

    fun unreadCountFor(userId: String): Long {
        return unreadCounts?.get(userId) ?: 0L
    }

    fun isPinnedBy(userId: String): Boolean = pinnedBy?.get(userId) == true

    fun isMutedBy(userId: String): Boolean = mutedBy?.get(userId) == true

    fun isMessageReadByOthers(message: Message, currentUserId: String): Boolean {
        if (message.senderId != currentUserId) return false
        val msgMillis = message.createdAt?.toMillisSafe() ?: return false
        val otherIds = members.orEmpty().filter { it != currentUserId }
        if (otherIds.isEmpty()) return true
        return otherIds.any { peerId ->
            val peerReadMillis = lastReadAt?.get(peerId)?.toMillisSafe() ?: 0L
            peerReadMillis >= msgMillis
        }
    }

    fun activeTypingUserIds(
        currentUserId: String,
        blockedUserIds: Set<String> = emptySet(),
        nowMillis: Long = System.currentTimeMillis(),
        staleAfterMillis: Long = 10_000L
    ): List<String> {
        val currentMembers = members.orEmpty()
        return typingBy.orEmpty().entries
            .asSequence()
            .filter { (uid, ts) ->
                uid != currentUserId &&
                    uid !in blockedUserIds &&
                    uid in currentMembers &&
                    (nowMillis - ts.toMillisSafe()) <= staleAfterMillis
            }
            .sortedByDescending { it.value.toMillisSafe() }
            .map { it.key }
            .toList()
    }

    fun formatTypingSummary(
        currentUserId: String,
        blockedUserIds: Set<String> = emptySet(),
        peopleNames: Map<String, String> = emptyMap(),
        nowMillis: Long = System.currentTimeMillis()
    ): String? {
        val activeIds = activeTypingUserIds(currentUserId, blockedUserIds, nowMillis)
        if (activeIds.isEmpty()) return null
        if (type != TYPE_GROUP) return "typing…"
        val names = activeIds.map { uid ->
            (peopleNames[uid] ?: participantNames?.get(uid) ?: "Someone")
                .substringBefore(" ")
                .ifBlank { "Someone" }
        }
        return when (names.size) {
            1 -> "${names[0]} is typing…"
            2 -> "${names[0]} and ${names[1]} are typing…"
            else -> "${names[0]}, ${names[1]} +${names.size - 2} typing…"
        }
    }

    companion object {
        const val TYPE_DIRECT = "direct"
        const val TYPE_GROUP = "group"
    }
}

@Keep
@Immutable
@IgnoreExtraProperties
data class Message(
    @DocumentId val id: String? = null,
    val conversationId: String? = null,
    val senderId: String? = null,
    val senderName: String? = null,
    val senderPhotoUrl: String? = null,
    val members: List<String>? = null,
    val type: String? = null,
    val text: String? = null,
    val imageBase64: String? = null,
    val audioUrl: String? = null,
    val audioBase64: String? = null,
    val audioDurationSec: Int? = null,
    @get:PropertyName("isForwarded") @field:PropertyName("isForwarded")
    val isForwarded: Boolean? = null,
    val replyToMessageId: String? = null,
    val replyToSenderName: String? = null,
    val replyToPreview: String? = null,
    val reactions: Map<String, String>? = null,
    val pollQuestion: String? = null,
    val pollOptions: List<String>? = null,
    val pollVotes: Map<String, String>? = null,
    @get:PropertyName("isEdited") @field:PropertyName("isEdited")
    val isEdited: Boolean? = null,
    @get:PropertyName("isEncrypted") @field:PropertyName("isEncrypted")
    val isEncrypted: Boolean? = null,
    val e2eeVersion: Int? = null,
    val ephemeralPublicKey: String? = null,
    val encryptionIv: String? = null,
    val senderIdentityKey: String? = null,
    val deliveredTo: Map<String, Timestamp>? = null,
    @get:Exclude
    val syncStatus: String = SYNC_SENT,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isDeliveredTo(userId: String): Boolean = deliveredTo?.containsKey(userId) == true

    fun reactionSummaries(
        currentUserId: String,
        preferredOrder: List<String> = DEFAULT_TAPBACK_ORDER
    ): List<ReactionSummary> {
        val currentReactions = reactions.orEmpty()
        if (currentReactions.isEmpty()) return emptyList()
        val grouped = LinkedHashMap<String, MutableList<String>>()
        currentReactions.entries
            .sortedBy { it.key }
            .forEach { (uid, emoji) ->
                val clean = emoji.trim()
                if (clean.isNotEmpty()) {
                    grouped.getOrPut(clean) { mutableListOf() }.add(uid)
                }
            }
        return grouped.entries
            .map { (emoji, uids) ->
                ReactionSummary(
                    emoji = emoji,
                    count = uids.size,
                    userIds = uids,
                    reactedByCurrentUser = currentUserId in uids
                )
            }
            .sortedWith(
                compareByDescending<ReactionSummary> { it.count }
                    .thenBy {
                        val idx = preferredOrder.indexOf(it.emoji)
                        if (idx >= 0) idx else Int.MAX_VALUE
                    }
                    .thenBy { it.emoji }
            )
    }

    companion object {
        const val TYPE_TEXT = "text"
        const val TYPE_IMAGE = "image"
        const val TYPE_POLL = "poll"
        const val TYPE_AUDIO = "audio"

        const val SYNC_SENDING = "sending"
        const val SYNC_SENT = "sent"
        const val SYNC_FAILED = "failed"

        val DEFAULT_TAPBACK_ORDER = listOf("❤️", "👍", "👎", "😂", "😮", "😢", "🔥", "🎉")
    }
}

@Immutable
data class ReactionSummary(
    val emoji: String,
    val count: Int,
    val userIds: List<String>,
    val reactedByCurrentUser: Boolean
)

fun buildDirectConversationId(uidA: String, uidB: String): String {
    val sorted = listOf(uidA, uidB).sorted()
    return "dm_${sorted[0]}_${sorted[1]}"
}

fun Timestamp.toMillisSafe(): Long = seconds * 1000L + nanoseconds / 1_000_000L
