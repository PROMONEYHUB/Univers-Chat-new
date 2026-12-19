package com.example.notifications

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.example.FirebaseBootstrap
import com.example.contacts.DeviceContactsManager
import com.example.data.model.CallSession
import com.example.data.model.Conversation
import com.example.data.model.Message
import com.example.data.model.UserProfile
import com.example.data.model.buildDirectConversationId
import com.example.data.model.toMillisSafe
import com.example.data.repository.CallSignalingRepository
import com.example.data.repository.MessagingRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

data class InAppMessageBanner(
    val conversationId: String,
    val title: String,
    val senderName: String,
    val senderPhotoUrl: String?,
    val previewText: String,
    val isGroup: Boolean,
    val timestampMillis: Long
)

object MessageNotificationCoordinator {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var observerJob: Job? = null
    @Volatile
    private var observedUserId: String? = null
    @Volatile
    private var observedDirectly: Boolean = true
    private val snapshotLock = Any()

    @Volatile
    private var notificationsEnabled: Boolean = true

    @Volatile
    private var blockedUserIds: Set<String> = emptySet()

    @Volatile
    private var appInForeground: Boolean = false

    @Volatile
    private var activeConversationId: String? = null

    @Volatile
    private var contactHashes: Set<String> = emptySet()

    @Volatile
    private var localContactNamesByHash: Map<String, String> = emptyMap()

    // Tracks last processed message key per conversation so initial snapshot & updates never duplicate alerts
    private val lastSeenMessageTimestamps = ConcurrentHashMap<String, Long>()
    private val lastNotifiedEventKeys = ConcurrentHashMap<String, String>()
    private val activeNotifiedCallIds = ConcurrentHashMap.newKeySet<String>()
    private var hasSeededInitialConversations = false

    private val _inAppBanners = MutableSharedFlow<InAppMessageBanner>(extraBufferCapacity = 8)
    val inAppBanners: SharedFlow<InAppMessageBanner> = _inAppBanners.asSharedFlow()

    private val _pendingDeepLinkConversationId = MutableStateFlow<String?>(null)
    val pendingDeepLinkConversationId: StateFlow<String?> = _pendingDeepLinkConversationId.asStateFlow()

    private val _pendingDeepLinkUserId = MutableStateFlow<String?>(null)
    val pendingDeepLinkUserId: StateFlow<String?> = _pendingDeepLinkUserId.asStateFlow()

    private val _pendingDeepLinkHandle = MutableStateFlow<String?>(null)
    val pendingDeepLinkHandle: StateFlow<String?> = _pendingDeepLinkHandle.asStateFlow()

    private val _pendingCallAcceptId = MutableStateFlow<String?>(null)
    val pendingCallAcceptId: StateFlow<String?> = _pendingCallAcceptId.asStateFlow()

    fun emitPendingCallAccept(callId: String?) {
        if (!callId.isNullOrBlank()) {
            _pendingCallAcceptId.value = callId
        }
    }

    fun consumePendingCallAccept() {
        _pendingCallAcceptId.value = null
    }

    fun setAppForegroundState(inForeground: Boolean) {
        appInForeground = inForeground
    }

    fun isAppInForeground(): Boolean = appInForeground

    fun setActiveConversationId(conversationId: String?) {
        activeConversationId = conversationId
    }

    fun getActiveConversationId(): String? = activeConversationId

    fun emitDeepLinkConversation(conversationId: String?) {
        if (!conversationId.isNullOrBlank()) {
            _pendingDeepLinkConversationId.value = conversationId
        }
    }

    fun consumeDeepLinkConversation() {
        _pendingDeepLinkConversationId.value = null
    }

    fun emitDeepLinkUser(userId: String?) {
        if (!userId.isNullOrBlank()) {
            _pendingDeepLinkUserId.value = userId
        }
    }

    fun consumeDeepLinkUser() {
        _pendingDeepLinkUserId.value = null
    }

    fun emitDeepLinkHandle(handle: String?) {
        if (!handle.isNullOrBlank()) {
            _pendingDeepLinkHandle.value = handle
        }
    }

    fun consumeDeepLinkHandle() {
        _pendingDeepLinkHandle.value = null
    }

    fun updateLocalContactDirectory(hashToName: Map<String, String>) {
        localContactNamesByHash = hashToName
        if (hashToName.isNotEmpty()) {
            contactHashes = hashToName.keys
        }
    }

    fun startObservingForUser(
        context: Context,
        userId: String,
        observeConversationsDirectly: Boolean = true
    ) {
        val appContext = context.applicationContext
        if (observedUserId == userId &&
            observedDirectly == observeConversationsDirectly &&
            observerJob?.isActive == true
        ) return

        stopObserving()
        observedUserId = userId
        observedDirectly = observeConversationsDirectly
        hasSeededInitialConversations = false
        lastSeenMessageTimestamps.clear()
        lastNotifiedEventKeys.clear()

        val db = FirebaseBootstrap.firestore(appContext)
        val auth = FirebaseBootstrap.auth(appContext)
        val repository = MessagingRepository(db, auth)

        observerJob = scope.launch {
            launch {
                repository.observePrivateUser(userId)
                    .catch { err -> Log.w(TAG, "Private user preference listener error", err) }
                    .collect { privateUser ->
                        if (privateUser != null) {
                            notificationsEnabled = privateUser.notificationsEnabled ?: true
                            blockedUserIds = privateUser.blockedUserIds.orEmpty().toSet()
                            NotificationHelper.syncPrivacySnapshot(
                                context = appContext,
                                notificationsEnabled = notificationsEnabled,
                                blockedUserIds = blockedUserIds
                            )
                            val savedHashes = privateUser.contactHashes.orEmpty()
                            if (savedHashes.isNotEmpty()) {
                                contactHashes = savedHashes.toSet()
                            }
                        }
                    }
            }

            if (observeConversationsDirectly) {
                launch {
                    repository.observeConversations(userId)
                        .catch { err -> Log.w(TAG, "Realtime conversation notification error", err) }
                        .collect { conversations ->
                            handleConversationSnapshot(appContext, userId, conversations)
                        }
                }
            }

            val callRepo = CallSignalingRepository(appContext)
            launch {
                callRepo.observeIncomingRingingCalls(userId)
                    .catch { err -> Log.w(TAG, "Realtime incoming call listener error", err) }
                    .collect { ringingCalls ->
                        handleIncomingCallsSnapshot(appContext, userId, ringingCalls)
                    }
            }
        }
    }

    fun onConversationsSnapshot(
        context: Context,
        userId: String,
        conversations: List<Conversation>
    ) {
        if (observedUserId != userId || observedDirectly) return
        handleConversationSnapshot(context.applicationContext, userId, conversations)
    }

    fun stopObserving() {
        observerJob?.cancel()
        observerJob = null
        observedUserId = null
        observedDirectly = true
        hasSeededInitialConversations = false
        lastSeenMessageTimestamps.clear()
        lastNotifiedEventKeys.clear()
        activeNotifiedCallIds.clear()
    }

    private fun handleIncomingCallsSnapshot(
        context: Context,
        currentUserId: String,
        ringingCalls: List<CallSession>
    ) {
        val currentCallIds = ringingCalls.mapNotNull { it.id?.takeIf { id -> id.isNotBlank() } }.toSet()

        // Cancel notifications for any calls that stopped ringing (cancelled, answered, or timed out)
        val endedCallIds = activeNotifiedCallIds.filter { it !in currentCallIds }
        for (callId in endedCallIds) {
            activeNotifiedCallIds.remove(callId)
            NotificationHelper.cancelCallNotification(context, callId)
            val dismissIntent = Intent(NotificationHelper.ACTION_DISMISS_INCOMING_CALL).apply {
                putExtra(NotificationHelper.EXTRA_CALL_ID, callId)
            }
            context.sendBroadcast(dismissIntent)
            LocalBroadcastManager.getInstance(context).sendBroadcast(dismissIntent)
        }

        // Alert user for newly ringing calls
        for (call in ringingCalls) {
            val callId = call.id.orEmpty()
            val callerId = call.callerId.orEmpty()
            if (callId.isBlank()) continue
            if (callerId == currentUserId) continue
            if (callerId in blockedUserIds) continue
            if (!notificationsEnabled) continue

            if (activeNotifiedCallIds.add(callId)) {
                NotificationHelper.showIncomingCallNotification(
                    context = context,
                    callId = callId,
                    callerId = callerId,
                    callerName = call.callerName.orEmpty().ifBlank { "Incoming Call" },
                    callerPhotoUrl = call.callerPhotoUrl,
                    isVideoCall = call.isVideoCall,
                    conversationId = call.conversationId.orEmpty()
                )
            }
        }
    }

    private fun handleConversationSnapshot(
        context: Context,
        currentUserId: String,
        conversations: List<Conversation>
    ) = synchronized(snapshotLock) {
        if (!hasSeededInitialConversations) {
            conversations.forEach { conv ->
                val convId = conv.id.orEmpty()
                if (convId.isNotBlank()) {
                    val ts = conv.lastMessageAt?.toMillisSafe() ?: 0L
                    lastSeenMessageTimestamps[convId] = ts
                }
            }
            hasSeededInitialConversations = true
            return
        }

        for (conv in conversations) {
            val convId = conv.id.orEmpty()
            if (convId.isBlank()) continue
            val latestTs = conv.lastMessageAt?.toMillisSafe() ?: continue
            val previousTs = lastSeenMessageTimestamps[convId] ?: 0L
            if (latestTs <= previousTs) continue

            lastSeenMessageTimestamps[convId] = latestTs

            val senderId = conv.lastMessageSenderId.orEmpty()
            if (senderId.isBlank() || senderId == currentUserId) continue
            if (senderId in blockedUserIds) continue

            val isViewingThisChat = appInForeground && activeConversationId == convId
            if (!isViewingThisChat) {
                scope.launch {
                    val db = FirebaseBootstrap.firestore(context)
                    val auth = FirebaseBootstrap.auth(context)
                    MessagingRepository(db = db, auth = auth).acknowledgeRecentIncomingDeliveries(convId)
                }
            }

            if (conv.isMutedBy(currentUserId)) continue
            if (!notificationsEnabled) continue

            val lastMsgText = conv.lastMessageText.orEmpty()
            val eventKey = "$convId|$latestTs|$senderId|$lastMsgText"
            if (lastNotifiedEventKeys[convId] == eventKey) continue
            lastNotifiedEventKeys[convId] = eventKey

            if (isViewingThisChat) continue

            val convTitle = conv.displayTitleFor(currentUserId)
            val senderName = conv.lastMessageSenderName.orEmpty().ifBlank { convTitle }
            val preview = formatNotificationPreview(conv)
            val otherPhoto = if (conv.type == Conversation.TYPE_GROUP) {
                conv.resolvedGroupPhotoUrl() ?: conv.participantPhotos?.get(senderId)
            } else {
                conv.participantPhotos?.get(senderId)
            }
            val localPrefs = context.applicationContext.getSharedPreferences(
                "univers_chat_prefs",
                Context.MODE_PRIVATE
            )
            val vibrateEnabled = localPrefs.getBoolean("vibrate_enabled", true)
            val shouldPostBanner = appInForeground

            scope.launch {
                val resolvedMessageText = NotificationPreviewResolver.resolvePreviewForNotification(
                    context = context,
                    db = FirebaseBootstrap.firestore(context),
                    currentUserId = currentUserId,
                    conversationId = convId,
                    rawPreview = preview,
                    messageId = null
                )

                if (shouldPostBanner) {
                    _inAppBanners.tryEmit(
                        InAppMessageBanner(
                            conversationId = convId,
                            title = convTitle,
                            senderName = senderName,
                            senderPhotoUrl = otherPhoto,
                            previewText = resolvedMessageText,
                            isGroup = conv.type == Conversation.TYPE_GROUP,
                            timestampMillis = latestTs
                        )
                    )
                }

                // Always post an Android system notification when permission is granted so phone tray & wearables alert too
                NotificationHelper.showIncomingMessageNotification(
                    context = context,
                    conversation = conv,
                    conversationTitle = convTitle,
                    senderName = senderName,
                    messageText = resolvedMessageText,
                    timestampMillis = latestTs,
                    vibrateEnabled = vibrateEnabled
                )
            }
        }
    }

    private fun formatNotificationPreview(conversation: Conversation): String {
        val raw = conversation.lastMessageText.orEmpty().trim()
        if (raw.isNotEmpty()) return raw
        return when (conversation.lastMessageType) {
            Message.TYPE_IMAGE -> "📷 Shared a photo"
            Message.TYPE_POLL -> "📊 Started a live poll"
            Message.TYPE_AUDIO -> "🎤 Sent a voice message"
            Message.TYPE_SYSTEM -> "Group update"
            else -> "Sent a message"
        }
    }

    private const val TAG = "MsgNotifCoordinator"
}
