package com.example.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import com.example.crypto.SignalProtocolEngine
import com.example.data.model.Conversation
import com.example.data.model.Message
import com.example.data.model.UserProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

data class OutboxQueueStatus(
    val pendingCount: Int = 0,
    val retryableCount: Int = 0,
    val isFlushing: Boolean = false,
    val isOnline: Boolean = true
)

/**
 * App-wide outbox watcher that automatically retries queued offline messages
 * across ALL conversations from anywhere in Bubble Chat whenever connectivity returns.
 */
class AppOutboxDispatcher(
    context: Context,
    private val currentUserId: String,
    private val repository: MessagingRepository
) {
    private val appContext = context.applicationContext
    private val outbox = PendingMessageOutbox(appContext, currentUserId)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectivityManager = appContext.getSystemService(ConnectivityManager::class.java)
    private val isFlushingFlag = AtomicBoolean(false)
    private var networkCallbackRegistered = false

    @Volatile private var conversationsById: Map<String, Conversation> = emptyMap()
    @Volatile private var peopleById: Map<String, UserProfile> = emptyMap()
    @Volatile private var currentSenderProfile: UserProfile? = null

    private val _status = MutableStateFlow(OutboxQueueStatus(isOnline = checkOnline()))
    val status: StateFlow<OutboxQueueStatus> = _status.asStateFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refreshAndFlush()
        }

        override fun onLost(network: Network) {
            refreshStatusOnly(onlineOverride = false)
        }
    }

    fun start() {
        connectivityManager?.let { cm ->
            runCatching {
                cm.registerDefaultNetworkCallback(networkCallback)
                networkCallbackRegistered = true
            }.onFailure { err ->
                Log.w(TAG, "Unable to register app-wide network callback", err)
            }
        }
        refreshAndFlush()
    }

    fun stop() {
        if (networkCallbackRegistered) {
            runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
            networkCallbackRegistered = false
        }
        scope.cancel()
    }

    fun updateContext(
        conversations: List<Conversation>,
        people: List<UserProfile>,
        senderProfile: UserProfile?
    ) {
        conversationsById = conversations.mapNotNull { c ->
            c.id?.takeIf(String::isNotBlank)?.let { it to c }
        }.toMap()
        peopleById = people.mapNotNull { p ->
            p.userId?.takeIf(String::isNotBlank)?.let { it to p }
        }.toMap()
        if (senderProfile != null) {
            currentSenderProfile = senderProfile
        }
        refreshAndFlush()
    }

    fun refreshStatusOnly(onlineOverride: Boolean? = null) {
        scope.launch {
            val all = outbox.getAll()
            _status.value = OutboxQueueStatus(
                pendingCount = all.size,
                retryableCount = all.count { it.retryable },
                isFlushing = isFlushingFlag.get(),
                isOnline = onlineOverride ?: checkOnline()
            )
        }
    }

    fun refreshAndFlush() {
        scope.launch {
            val online = checkOnline()
            val all = outbox.getAll()
            val retryableEntries = all.filter { it.retryable }.sortedBy { it.createdAtMillis }
            _status.value = OutboxQueueStatus(
                pendingCount = all.size,
                retryableCount = retryableEntries.size,
                isFlushing = isFlushingFlag.get(),
                isOnline = online
            )
            if (!online || retryableEntries.isEmpty()) return@launch
            val senderProfile = currentSenderProfile ?: return@launch
            if (!isFlushingFlag.compareAndSet(false, true)) return@launch

            _status.value = _status.value.copy(isFlushing = true)
            try {
                for (entry in retryableEntries) {
                    val conv = conversationsById[entry.conversationId] ?: continue
                    val isGroup = conv.type == Conversation.TYPE_GROUP
                    val peerId = if (!isGroup) conv.otherParticipantId(currentUserId) else null
                    val peerKey = peerId?.let { peopleById[it]?.e2eeIdentityKey }
                        ?.takeIf { it.isNotBlank() }
                        ?: if (!isGroup && conv.members.orEmpty().distinct().size <= 1) {
                            senderProfile.e2eeIdentityKey?.takeIf { it.isNotBlank() }
                        } else null

                    val encryptedPayload = if (!isGroup && !peerKey.isNullOrBlank()) {
                        SignalProtocolEngine.encryptMessage(
                            context = appContext,
                            conversationId = entry.conversationId,
                            senderId = currentUserId,
                            peerPublicKeyB64 = peerKey,
                            plaintext = entry.text
                        )
                    } else null

                    val replyTarget = if (!entry.replyToMessageId.isNullOrBlank()) {
                        Message(
                            id = entry.replyToMessageId,
                            senderName = entry.replyToSenderName,
                            text = entry.replyToPreview
                        )
                    } else null

                    val result = repository.sendTextMessage(
                        conversation = conv,
                        senderProfile = senderProfile,
                        text = entry.text,
                        replyTo = replyTarget,
                        encryptedPayload = encryptedPayload,
                        clientMessageId = entry.id
                    )
                    result.onSuccess {
                        outbox.remove(entry.id)
                    }.onFailure { err ->
                        val stillRetryable = PendingMessageOutbox.isRetryableSendError(err)
                        outbox.markAttemptFailed(entry.id, err.message, stillRetryable)
                        if (!checkOnline()) break
                    }
                }
            } finally {
                isFlushingFlag.set(false)
                val remaining = outbox.getAll()
                _status.value = OutboxQueueStatus(
                    pendingCount = remaining.size,
                    retryableCount = remaining.count { it.retryable },
                    isFlushing = false,
                    isOnline = checkOnline()
                )
            }
        }
    }

    private fun checkOnline(): Boolean {
        val cm = connectivityManager ?: return true
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private companion object {
        const val TAG = "AppOutboxDispatcher"
    }
}
