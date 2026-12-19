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
data class ProfileLink(
    val label: String? = null,
    val url: String? = null
) {
    fun isValid(): Boolean {
        val cleanLabel = label?.trim().orEmpty()
        val cleanUrl = url?.trim().orEmpty()
        return cleanLabel.length in 1..24 &&
            cleanUrl.startsWith("https://", ignoreCase = false) &&
            cleanUrl.length >= 9 &&
            cleanUrl.length <= 512 &&
            !cleanUrl.any { it.isWhitespace() }
    }
}

@Keep
@Immutable
@IgnoreExtraProperties
data class ProfileBirthday(
    val day: Int? = null,
    val month: Int? = null,
    val year: Int? = null
) {
    fun isValid(): Boolean {
        val d = day ?: return false
        val m = month ?: return false
        if (m !in 1..12 || d < 1) return false
        val maxDay = maxDayForMonth(m)
        if (d > maxDay) return false
        val y = year
        return y == null || y in 1900..2100
    }

    fun formatDisplay(): String? {
        val d = day ?: return null
        val m = month ?: return null
        if (!isValid()) return null
        val monthName = MONTH_SHORT_NAMES.getOrNull(m - 1) ?: return null
        return if (year != null) "$monthName $d, $year" else "$monthName $d"
    }

    companion object {
        val MONTH_SHORT_NAMES = listOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
        )
        val MONTH_FULL_NAMES = listOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )

        fun maxDayForMonth(month: Int): Int = when (month) {
            2 -> 29
            4, 6, 9, 11 -> 30
            else -> 31
        }
    }
}

@Keep
@Immutable
@IgnoreExtraProperties
data class HiddenStatus(
    val emoji: String? = null,
    val text: String? = null,
    val expiresAt: Timestamp? = null
)

@Keep
@Immutable
@IgnoreExtraProperties
data class UserAvatarDoc(
    @DocumentId val id: String? = null,
    val userId: String? = null,
    val dataUri: String? = null,
    val orderIndex: Int? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class StatusDurationPreset(val label: String) {
    ONE_HOUR("1 hour"),
    FOUR_HOURS("4 hours"),
    TODAY("Today"),
    NEVER("Never");

    fun computeExpiresAt(nowMillis: Long = System.currentTimeMillis()): Timestamp? {
        return when (this) {
            ONE_HOUR -> Timestamp(java.util.Date(nowMillis + 3_600_000L))
            FOUR_HOURS -> Timestamp(java.util.Date(nowMillis + 4L * 3_600_000L))
            TODAY -> {
                val cal = java.util.Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    set(java.util.Calendar.HOUR_OF_DAY, 23)
                    set(java.util.Calendar.MINUTE, 59)
                    set(java.util.Calendar.SECOND, 59)
                    set(java.util.Calendar.MILLISECOND, 999)
                }
                val targetMillis = maxOf(cal.timeInMillis, nowMillis + 60_000L)
                Timestamp(java.util.Date(targetMillis))
            }
            NEVER -> null
        }
    }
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
    val bioVisible: Boolean? = null,
    val statusVisible: Boolean? = null,
    val birthdayVisible: Boolean? = null,
    val linksVisible: Boolean? = null,
    val hiddenBio: String? = null,
    val hiddenStatus: HiddenStatus? = null,
    val hiddenBirthday: ProfileBirthday? = null,
    val hiddenLinks: List<ProfileLink>? = null,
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
    val statusEmoji: String? = null,
    val statusText: String? = null,
    val statusExpiresAt: Timestamp? = null,
    val birthday: ProfileBirthday? = null,
    val links: List<ProfileLink>? = null,
    val profileColor: String? = null,
    val e2eeIdentityKey: String? = null,
    @get:PropertyName("isOnline") @field:PropertyName("isOnline")
    val isOnline: Boolean? = null,
    @get:PropertyName("isDiscoverable") @field:PropertyName("isDiscoverable")
    val isDiscoverable: Boolean? = null,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isStatusActive(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val hasContent = !statusEmoji.isNullOrBlank() || !statusText.isNullOrBlank()
        if (!hasContent) return false
        val expiryMillis = statusExpiresAt?.toMillisSafe()
        return expiryMillis == null || expiryMillis > nowMillis
    }

    fun activeStatusDisplay(nowMillis: Long = System.currentTimeMillis()): String? {
        if (!isStatusActive(nowMillis)) return null
        val emoji = statusEmoji?.trim().orEmpty()
        val text = statusText?.trim().orEmpty()
        return listOf(emoji, text).filter { it.isNotEmpty() }.joinToString(" ").ifBlank { null }
    }

    fun validHttpsLinks(): List<ProfileLink> {
        return links.orEmpty().filter { it.isValid() }.take(3)
    }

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

@Immutable
data class AvatarDraftItem(
    val slotId: String? = null,
    val dataUri: String,
    val createdAt: Timestamp? = null
)

@Immutable
data class EditProfileDraft(
    val displayName: String = "",
    val handle: String = "",
    val bio: String = "",
    val bioVisible: Boolean = true,
    val statusEmoji: String = "",
    val statusText: String = "",
    val statusDuration: StatusDurationPreset = StatusDurationPreset.NEVER,
    val existingStatusExpiresAt: Timestamp? = null,
    val statusExpiresChanged: Boolean = false,
    val statusVisible: Boolean = true,
    val birthday: ProfileBirthday? = null,
    val birthdayVisible: Boolean = true,
    val links: List<ProfileLink> = emptyList(),
    val linksVisible: Boolean = true,
    val profileColor: String = "ocean",
    val avatars: List<AvatarDraftItem> = emptyList(),
    val photosModified: Boolean = false,
    val isDiscoverable: Boolean = true
)

@Keep
@Immutable
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String? = null,
    val type: String? = null,
    val name: String? = null,
    val photoUrl: String? = null,
    val title: String? = null,
    val topic: String? = null,
    val createdBy: String? = null,
    val members: List<String>? = null,
    val admins: List<String>? = null,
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
    val disappearingDurationMs: Long? = null,
    val typingBy: Map<String, Timestamp>? = null,
    val lastReadAt: Map<String, Timestamp>? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedGroupName(): String {
        return name?.takeIf { it.isNotBlank() }
            ?: title?.takeIf { it.isNotBlank() }
            ?: "Group"
    }

    fun resolvedGroupPhotoUrl(): String? {
        return photoUrl?.takeIf { it.isNotBlank() }
    }

    fun isGroupAdmin(userId: String): Boolean {
        return userId in admins.orEmpty()
    }

    fun displayTitleFor(currentUserId: String): String {
        if (type == TYPE_GROUP) return resolvedGroupName()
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
data class LinkPreview(
    val url: String? = null,
    val title: String? = null,
    val description: String? = null,
    val imageUrl: String? = null,
    val siteName: String? = null
) {
    fun hasDisplayableContent(): Boolean {
        return !url.isNullOrBlank() && (
            !title.isNullOrBlank() ||
                !description.isNullOrBlank() ||
                !siteName.isNullOrBlank() ||
                !imageUrl.isNullOrBlank()
            )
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
    val linkPreview: LinkPreview? = null,
    val deliveredTo: Map<String, Timestamp>? = null,
    val expiresAt: Timestamp? = null,
    @get:Exclude
    val syncStatus: String = SYNC_SENT,
    @get:Exclude
    val isLinkPreviewLoading: Boolean = false,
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
        const val TYPE_SYSTEM = "system"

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

enum class UsernameAvailabilityState {
    IDLE,
    CHECKING,
    AVAILABLE,
    TAKEN,
    CURRENT_OWNED,
    INVALID
}

@Immutable
data class UsernameCheckUiState(
    val normalizedHandle: String = "",
    val state: UsernameAvailabilityState = UsernameAvailabilityState.IDLE,
    val message: String? = null
)

sealed interface UsernameValidationResult {
    data class Valid(val normalized: String) : UsernameValidationResult
    data class Invalid(val reason: String) : UsernameValidationResult
}

object UsernameValidator {
    const val MIN_LENGTH = 3
    const val MAX_LENGTH = 20
    val HANDLE_REGEX = Regex("^[a-z][a-z0-9_]{2,19}$")

    val RESERVED_WORDS: Set<String> = setOf(
        "admin",
        "administrator",
        "support",
        "help",
        "univers",
        "universchat",
        "system",
        "system_auth_bot",
        "staff",
        "mod",
        "moderator",
        "official",
        "security",
        "root",
        "api",
        "bot",
        "team",
        "verified",
        "null",
        "undefined",
        "about",
        "settings",
        "profile",
        "info",
        "service",
        "owner",
        "operator"
    )

    fun normalizeInput(raw: String): String {
        return raw.trim().removePrefix("@").lowercase()
    }

    fun validate(raw: String): UsernameValidationResult {
        val clean = normalizeInput(raw)
        if (clean.isEmpty()) {
            return UsernameValidationResult.Invalid("Invalid: username is required (3–20 characters)")
        }
        if (clean.length < MIN_LENGTH || clean.length > MAX_LENGTH) {
            return UsernameValidationResult.Invalid("Invalid: must be 3–20 characters")
        }
        if (clean.first() !in 'a'..'z') {
            return UsernameValidationResult.Invalid("Invalid: must start with a letter (a–z)")
        }
        if (!HANDLE_REGEX.matches(clean)) {
            return UsernameValidationResult.Invalid("Invalid: use only a–z, 0–9, and _")
        }
        if (clean in RESERVED_WORDS) {
            return UsernameValidationResult.Invalid("Invalid: '$clean' is a reserved username")
        }
        return UsernameValidationResult.Valid(clean)
    }
}

