package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.RecordedVoiceFile
import com.example.crypto.EncryptedPayload
import com.example.crypto.SignalProtocolEngine
import com.example.data.model.Conversation
import com.example.data.model.LinkPreview
import com.example.data.model.Message
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.ChatVoiceUploader
import com.example.data.repository.MessagingRepository
import com.example.ui.components.LinkUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID

sealed interface VoiceUploadState {
    data object Idle : VoiceUploadState
    data class Uploading(val progress: Float, val durationSec: Int) : VoiceUploadState
    data class Error(
        val message: String,
        val file: File,
        val durationSec: Int
    ) : VoiceUploadState
}

class ChatRoomViewModel(
    private val repository: MessagingRepository,
    val conversationId: String,
    val currentUserId: String,
    private val applicationContext: Context? = null,
    initialConversation: Conversation? = null
) : ViewModel() {

    private val _retryTrigger = MutableStateFlow(0)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val conversationState: StateFlow<UiState<Conversation?>> =
        _retryTrigger
            .flatMapLatest {
                repository.observeConversation(conversationId)
                    .map<Conversation?, UiState<Conversation?>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing conversation $conversationId", rootError)
                        emit(UiState.Error(rootError.message ?: "Failed to load conversation"))
                    }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = if (initialConversation != null) UiState.Success(initialConversation) else UiState.Loading
            )

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val peerPublicKeyFlow: StateFlow<String?> =
        conversationState
            .map { state ->
                val conv = (state as? UiState.Success)?.data
                if (conv == null || conv.type == Conversation.TYPE_GROUP) null
                else conv.otherParticipantId(currentUserId)
            }
            .distinctUntilChanged()
            .flatMapLatest { peerId ->
                if (peerId.isNullOrBlank()) {
                    flowOf(null)
                } else {
                    repository.observeUserProfile(peerId)
                        .map { it?.e2eeIdentityKey?.takeIf { key -> key.isNotBlank() } }
                        .catch { emit(null) }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = null
            )

    private val _messageLimit = MutableStateFlow(DEFAULT_PAGE_SIZE)
    val messageLimit: StateFlow<Int> = _messageLimit.asStateFlow()

    private val _hasMoreMessages = MutableStateFlow(false)
    val hasMoreMessages: StateFlow<Boolean> = _hasMoreMessages.asStateFlow()

    private val _optimisticMessages = MutableStateFlow<Map<String, Message>>(emptyMap())

    fun loadMoreMessages(increment: Int = PAGE_INCREMENT) {
        if (_hasMoreMessages.value) {
            _messageLimit.value += increment
        }
    }

    fun retryLoadMessages() {
        _retryTrigger.value += 1
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val messagesState: StateFlow<UiState<List<Message>>> =
        combine(_retryTrigger, _messageLimit) { retry, limit -> retry to limit }
            .flatMapLatest { (_, limit) ->
                repository.observePagedMessages(conversationId, currentUserId, limit)
                    .combine(peerPublicKeyFlow) { rawMessages, peerKey ->
                        _hasMoreMessages.value = rawMessages.size >= limit
                        rawMessages to peerKey
                    }
                    .map { (rawMessages, peerKey) ->
                        val ctx = applicationContext
                        if (ctx != null) {
                            withContext(Dispatchers.Default) {
                                rawMessages.map { msg ->
                                    SignalProtocolEngine.decryptMessageFast(
                                        context = ctx,
                                        conversationId = conversationId,
                                        currentUserId = currentUserId,
                                        message = msg,
                                        peerPublicKeyB64 = peerKey
                                    )
                                }
                            }
                        } else {
                            rawMessages
                        }
                    }
                    .combine(_optimisticMessages) { remoteMessages, pendingMap ->
                        val remoteIds = remoteMessages.mapNotNull { it.id?.takeIf(String::isNotBlank) }.toSet()
                        val pendingRemaining = pendingMap.values.filterNot { pending ->
                            val pendingId = pending.id.orEmpty()
                            (pendingId.isNotBlank() && remoteIds.contains(pendingId)) || remoteMessages.any { r ->
                                r.senderId.orEmpty() == pending.senderId.orEmpty() &&
                                    r.text.orEmpty() == pending.text.orEmpty() &&
                                    kotlin.math.abs((r.createdAt?.toDate()?.time ?: 0L) - (pending.createdAt?.toDate()?.time ?: 0L)) < 15000L
                            }
                        }
                        val merged = (remoteMessages + pendingRemaining).sortedBy {
                            it.createdAt?.toDate()?.time ?: Long.MAX_VALUE
                        }
                        UiState.Success(merged) as UiState<List<Message>>
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing messages for $conversationId", rootError)
                        emit(UiState.Error(rootError.message ?: "Failed to load messages"))
                    }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _replyingTo = MutableStateFlow<Message?>(null)
    val replyingTo: StateFlow<Message?> = _replyingTo.asStateFlow()

    private val _editingMessage = MutableStateFlow<Message?>(null)
    val editingMessage: StateFlow<Message?> = _editingMessage.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private val _voiceUploadState = MutableStateFlow<VoiceUploadState>(VoiceUploadState.Idle)
    val voiceUploadState: StateFlow<VoiceUploadState> = _voiceUploadState.asStateFlow()

    private var voiceUploadJob: Job? = null
    private var pendingVoiceFile: File? = null

    private var isMarkedTyping = false
    private var lastTypingHeartbeatMs = 0L
    private var typingIdleJob: Job? = null
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun setReplyTarget(message: Message?) {
        _editingMessage.value = null
        _replyingTo.value = message
    }

    fun setEditingTarget(message: Message?) {
        _replyingTo.value = null
        _editingMessage.value = message
    }

    fun clearErrorBanner() {
        _errorBanner.value = null
    }

    fun onComposerTextChanged(
        text: String,
        conversation: Conversation?,
        isBlocked: Boolean = false
    ) {
        if (conversation == null || isBlocked || conversation.members.orEmpty().distinct().size <= 1) {
            clearTypingStatus()
            return
        }
        if (text.isBlank()) {
            clearTypingStatus()
            return
        }

        typingIdleJob?.cancel()
        typingIdleJob = viewModelScope.launch {
            delay(TYPING_IDLE_CLEAR_MS)
            if (isMarkedTyping) {
                isMarkedTyping = false
                lastTypingHeartbeatMs = 0L
                repository.setTypingStatus(conversationId, isTyping = false)
            }
        }

        val now = System.currentTimeMillis()
        if (!isMarkedTyping || (now - lastTypingHeartbeatMs) >= TYPING_HEARTBEAT_INTERVAL_MS) {
            isMarkedTyping = true
            lastTypingHeartbeatMs = now
            viewModelScope.launch {
                repository.setTypingStatus(conversationId, isTyping = true)
            }
        }
    }

    fun clearTypingStatus() {
        typingIdleJob?.cancel()
        typingIdleJob = null
        if (!isMarkedTyping) return
        isMarkedTyping = false
        lastTypingHeartbeatMs = 0L
        cleanupScope.launch {
            repository.setTypingStatus(conversationId, isTyping = false)
        }
    }

    override fun onCleared() {
        clearTypingStatus()
        cancelVoiceUpload()
        super.onCleared()
    }

    fun markRead(conversation: Conversation, sendReadReceipt: Boolean = true) {
        val hasUnread = conversation.unreadCountFor(currentUserId) > 0L
        val lastMsgMillis = conversation.lastMessageAt?.toDate()?.time ?: 0L
        val myLastReadMillis = conversation.lastReadAt?.get(currentUserId)?.toDate()?.time ?: 0L
        val lastSenderId = conversation.lastMessageSenderId.orEmpty()
        val needsReceipt = sendReadReceipt &&
            lastSenderId.isNotBlank() &&
            lastSenderId != currentUserId &&
            lastMsgMillis > myLastReadMillis

        if (!hasUnread && !needsReceipt) return
        viewModelScope.launch {
            repository.markConversationRead(conversation, sendReadReceipt)
        }
    }

    fun sendOrEditText(
        conversation: Conversation,
        senderProfile: UserProfile,
        text: String,
        encryptedPayload: EncryptedPayload? = null,
        peerE2eeKey: String? = null,
        linkPreviewsEnabled: Boolean = true,
        onSuccess: () -> Unit
    ) {
        val editing = _editingMessage.value
        val replying = _replyingTo.value
        typingIdleJob?.cancel()
        typingIdleJob = null
        isMarkedTyping = false
        lastTypingHeartbeatMs = 0L

        if (editing == null) {
            val firstWebUrl = if (linkPreviewsEnabled) LinkUtils.extractFirstWebUrl(text) else null
            // Optimistic sending: immediately display message with clock / sending status and preview skeleton
            val pendingId = "pending_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
            val optimistic = Message(
                id = pendingId,
                conversationId = conversation.id.orEmpty(),
                senderId = currentUserId,
                senderName = senderProfile.displayName.orEmpty(),
                senderPhotoUrl = senderProfile.photoUrl.orEmpty(),
                members = conversation.members.orEmpty(),
                type = Message.TYPE_TEXT,
                text = text,
                replyToMessageId = replying?.id,
                replyToSenderName = replying?.senderName,
                replyToPreview = replying?.text?.take(160),
                isLinkPreviewLoading = firstWebUrl != null,
                createdAt = Timestamp.now(),
                syncStatus = Message.SYNC_SENDING
            )
            _optimisticMessages.update { it + (pendingId to optimistic) }
            _replyingTo.value = null
            onSuccess() // Instantly clears input and triggers scroll

            viewModelScope.launch(Dispatchers.Default) {
                _isSending.value = true
                val resolvedPreview: LinkPreview? = if (firstWebUrl != null) {
                    val cached = repository.getCachedLinkPreview(firstWebUrl)
                    if (cached != null) {
                        _optimisticMessages.update { current ->
                            val existing = current[pendingId]
                            if (existing != null) {
                                current + (pendingId to existing.copy(linkPreview = cached, isLinkPreviewLoading = false))
                            } else current
                        }
                        cached
                    } else {
                        val fetched = withTimeoutOrNull(4500L) {
                            repository.resolveLinkPreview(firstWebUrl)
                        }
                        _optimisticMessages.update { current ->
                            val existing = current[pendingId]
                            if (existing != null) {
                                current + (pendingId to existing.copy(linkPreview = fetched, isLinkPreviewLoading = false))
                            } else current
                        }
                        fetched
                    }
                } else {
                    null
                }

                val isGroup = conversation.type == Conversation.TYPE_GROUP
                val resolvedPayload = encryptedPayload ?: if (!isGroup && !peerE2eeKey.isNullOrBlank() && applicationContext != null) {
                    SignalProtocolEngine.encryptMessage(
                        context = applicationContext,
                        conversationId = conversation.id.orEmpty(),
                        senderId = currentUserId,
                        peerPublicKeyB64 = peerE2eeKey,
                        plaintext = text
                    )
                } else {
                    null
                }

                val result = repository.sendTextMessage(
                    conversation = conversation,
                    senderProfile = senderProfile,
                    text = text,
                    replyTo = replying,
                    encryptedPayload = resolvedPayload,
                    linkPreview = resolvedPreview
                )
                withContext(Dispatchers.Main) {
                    _isSending.value = false
                    result.onSuccess {
                        _optimisticMessages.update { it - pendingId }
                    }.onFailure { err ->
                        Log.e(TAG, "Failed sending message $pendingId", err)
                        _optimisticMessages.update { current ->
                            val existing = current[pendingId]
                            if (existing != null) {
                                current + (pendingId to existing.copy(
                                    syncStatus = Message.SYNC_FAILED,
                                    isLinkPreviewLoading = false
                                ))
                            } else current
                        }
                        _errorBanner.value = err.localizedMessage ?: "Failed to send message. Tap retry."
                    }
                }
            }
        } else {
            // Editing existing message
            viewModelScope.launch(Dispatchers.Default) {
                _isSending.value = true
                val isGroup = conversation.type == Conversation.TYPE_GROUP
                val resolvedPayload = encryptedPayload ?: if (!isGroup && !peerE2eeKey.isNullOrBlank() && applicationContext != null) {
                    SignalProtocolEngine.encryptMessage(
                        context = applicationContext,
                        conversationId = conversation.id.orEmpty(),
                        senderId = currentUserId,
                        peerPublicKeyB64 = peerE2eeKey,
                        plaintext = text
                    )
                } else {
                    null
                }

                val result = repository.editMessage(conversationId, editing.id.orEmpty(), text, resolvedPayload)
                withContext(Dispatchers.Main) {
                    _isSending.value = false
                    result.onSuccess {
                        _editingMessage.value = null
                        _replyingTo.value = null
                        onSuccess()
                    }.onFailure { err ->
                        _isSending.value = false
                        _errorBanner.value = err.localizedMessage ?: "Failed to edit message"
                    }
                }
            }
        }
    }

    fun retryFailedMessage(
        failedMessageId: String,
        conversation: Conversation,
        senderProfile: UserProfile,
        peerE2eeKey: String? = null,
        linkPreviewsEnabled: Boolean = true
    ) {
        val failed = _optimisticMessages.value[failedMessageId] ?: return
        val failedText = failed.text.orEmpty()
        val firstWebUrl = if (linkPreviewsEnabled && failed.linkPreview == null) {
            LinkUtils.extractFirstWebUrl(failedText)
        } else {
            null
        }
        _optimisticMessages.update {
            it + (failedMessageId to failed.copy(
                syncStatus = Message.SYNC_SENDING,
                isLinkPreviewLoading = firstWebUrl != null
            ))
        }
        viewModelScope.launch(Dispatchers.Default) {
            val resolvedPreview = if (failed.linkPreview != null) {
                failed.linkPreview
            } else if (firstWebUrl != null) {
                withTimeoutOrNull(4500L) {
                    repository.resolveLinkPreview(firstWebUrl)
                }
            } else {
                null
            }
            _optimisticMessages.update { current ->
                val existing = current[failedMessageId]
                if (existing != null) {
                    current + (failedMessageId to existing.copy(
                        linkPreview = resolvedPreview ?: existing.linkPreview,
                        isLinkPreviewLoading = false
                    ))
                } else current
            }

            val isGroup = conversation.type == Conversation.TYPE_GROUP
            val resolvedPayload = if (!isGroup && !peerE2eeKey.isNullOrBlank() && applicationContext != null) {
                SignalProtocolEngine.encryptMessage(
                    context = applicationContext,
                    conversationId = conversation.id.orEmpty(),
                    senderId = currentUserId,
                    peerPublicKeyB64 = peerE2eeKey,
                    plaintext = failedText
                )
            } else {
                null
            }

            val result = repository.sendTextMessage(
                conversation = conversation,
                senderProfile = senderProfile,
                text = failedText,
                replyTo = null,
                encryptedPayload = resolvedPayload,
                linkPreview = resolvedPreview
            )
            withContext(Dispatchers.Main) {
                result.onSuccess {
                    _optimisticMessages.update { it - failedMessageId }
                }.onFailure { err ->
                    _optimisticMessages.update { current ->
                        val existing = current[failedMessageId]
                        if (existing != null) {
                            current + (failedMessageId to existing.copy(
                                syncStatus = Message.SYNC_FAILED,
                                isLinkPreviewLoading = false
                            ))
                        } else current
                    }
                }
            }
        }
    }

    fun sendImage(
        conversation: Conversation,
        senderProfile: UserProfile,
        caption: String,
        imageBase64: String,
        onSuccess: () -> Unit
    ) {
        val replying = _replyingTo.value
        viewModelScope.launch {
            _isSending.value = true
            repository.sendImageMessage(conversation, senderProfile, caption, imageBase64, replying)
                .onSuccess {
                    _isSending.value = false
                    _replyingTo.value = null
                    onSuccess()
                }
                .onFailure { err ->
                    _isSending.value = false
                    _errorBanner.value = err.localizedMessage ?: "Failed to send image"
                }
        }
    }

    fun sendPoll(
        conversation: Conversation,
        senderProfile: UserProfile,
        question: String,
        options: List<String>,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isSending.value = true
            repository.sendPollMessage(conversation, senderProfile, question, options)
                .onSuccess {
                    _isSending.value = false
                    onSuccess()
                }
                .onFailure { err ->
                    _isSending.value = false
                    _errorBanner.value = err.localizedMessage ?: "Failed to create poll"
                }
        }
    }

    fun uploadAndSendVoiceNote(
        conversation: Conversation,
        senderProfile: UserProfile,
        recorded: RecordedVoiceFile,
        onSuccess: () -> Unit = {}
    ) {
        val replying = _replyingTo.value
        voiceUploadJob?.cancel()
        if (pendingVoiceFile != null && pendingVoiceFile != recorded.file) {
            runCatching { pendingVoiceFile?.delete() }
        }
        pendingVoiceFile = recorded.file
        _voiceUploadState.value = VoiceUploadState.Uploading(
            progress = 0f,
            durationSec = recorded.durationSec
        )

        voiceUploadJob = viewModelScope.launch {
            _isSending.value = true
            try {
                val uploadResult = ChatVoiceUploader.uploadVoiceAudio(
                    audioFile = recorded.file,
                    senderId = currentUserId,
                    conversationId = conversation.id.orEmpty(),
                    onProgress = { fraction ->
                        _voiceUploadState.value = VoiceUploadState.Uploading(
                            progress = fraction.coerceIn(0f, 1f),
                            durationSec = recorded.durationSec
                        )
                    }
                )
                val audioPayload = uploadResult.getOrElse { err ->
                    if (err is CancellationException) throw err
                    _isSending.value = false
                    _voiceUploadState.value = VoiceUploadState.Error(
                        message = err.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: "Could not prepare voice message",
                        file = recorded.file,
                        durationSec = recorded.durationSec
                    )
                    return@launch
                }

                repository.sendVoiceMessage(
                    conversation = conversation,
                    senderProfile = senderProfile,
                    audioPayload = audioPayload,
                    durationSec = recorded.durationSec,
                    replyTo = replying
                ).onSuccess {
                    runCatching { recorded.file.delete() }
                    if (pendingVoiceFile == recorded.file) pendingVoiceFile = null
                    _isSending.value = false
                    _voiceUploadState.value = VoiceUploadState.Idle
                    _replyingTo.value = null
                    onSuccess()
                }.onFailure { err ->
                    _isSending.value = false
                    _voiceUploadState.value = VoiceUploadState.Error(
                        message = err.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: "Failed to send voice message",
                        file = recorded.file,
                        durationSec = recorded.durationSec
                    )
                }
            } catch (_: CancellationException) {
                _isSending.value = false
                _voiceUploadState.value = VoiceUploadState.Idle
            }
        }
    }

    fun retryVoiceUpload(
        conversation: Conversation,
        senderProfile: UserProfile,
        onSuccess: () -> Unit = {}
    ) {
        val errState = _voiceUploadState.value as? VoiceUploadState.Error ?: return
        uploadAndSendVoiceNote(
            conversation = conversation,
            senderProfile = senderProfile,
            recorded = RecordedVoiceFile(file = errState.file, durationSec = errState.durationSec),
            onSuccess = onSuccess
        )
    }

    fun cancelVoiceUpload() {
        voiceUploadJob?.cancel()
        voiceUploadJob = null
        val errFile = (_voiceUploadState.value as? VoiceUploadState.Error)?.file
        runCatching { errFile?.delete() }
        runCatching { pendingVoiceFile?.delete() }
        pendingVoiceFile = null
        _isSending.value = false
        _voiceUploadState.value = VoiceUploadState.Idle
    }

    fun pinOrUnpinMessage(
        conversation: Conversation,
        message: Message?,
        onComplete: (pinned: Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.pinMessage(conversation.id.orEmpty(), message)
                .onSuccess { onComplete(message != null) }
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Failed to update pinned message"
                }
        }
    }

    fun updateDisappearingDuration(
        conversation: Conversation,
        senderProfile: UserProfile,
        durationMs: Long,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updateDisappearingDuration(conversation, senderProfile, durationMs)
                .onSuccess { onComplete(true) }
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Failed to update disappearing messages timer"
                    onComplete(false)
                }
        }
    }

    fun forwardMessage(
        targetConversation: Conversation,
        senderProfile: UserProfile,
        original: Message,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isSending.value = true
            repository.forwardMessage(targetConversation, senderProfile, original)
                .onSuccess {
                    _isSending.value = false
                    onSuccess()
                }
                .onFailure { err ->
                    _isSending.value = false
                    _errorBanner.value = err.localizedMessage ?: "Failed to forward message"
                }
        }
    }

    fun deleteMessage(message: Message) {
        viewModelScope.launch {
            repository.deleteMessage(conversationId, message.id.orEmpty())
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Failed to delete message"
                }
        }
    }

    fun toggleReaction(message: Message, emoji: String) {
        viewModelScope.launch {
            repository.toggleReaction(conversationId, message, emoji)
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Failed to update reaction"
                }
        }
    }

    fun votePoll(message: Message, optionIndex: Int) {
        viewModelScope.launch {
            repository.votePoll(conversationId, message, optionIndex)
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Failed to submit vote"
                }
        }
    }

    fun lookupUserByUsername(
        rawHandle: String,
        onResult: (UserProfile?, String?) -> Unit
    ) {
        val clean = com.example.data.model.UsernameValidator.normalizeInput(rawHandle)
        if (com.example.data.model.UsernameValidator.validate(clean) !is com.example.data.model.UsernameValidationResult.Valid) {
            onResult(null, "User not found")
            return
        }
        viewModelScope.launch {
            repository.lookupUserByUsername(clean)
                .onSuccess { profile ->
                    if (profile == null || profile.userId.isNullOrBlank()) {
                        onResult(null, "User not found")
                    } else if (profile.userId == currentUserId) {
                        onResult(null, "You are already in this group")
                    } else {
                        onResult(profile, null)
                    }
                }
                .onFailure {
                    onResult(null, "User not found")
                }
        }
    }

    fun updateGroupInfo(
        conversation: Conversation,
        title: String,
        topic: String,
        photoUrl: String? = null
    ) {
        viewModelScope.launch {
            repository.updateGroupInfo(conversation, title, topic, photoUrl)
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Failed to update group info"
                }
        }
    }

    fun addMembers(
        conversation: Conversation,
        newMembers: List<UserProfile>,
        actorProfile: UserProfile? = null
    ) {
        viewModelScope.launch {
            repository.addGroupMembers(conversation, newMembers, actorProfile)
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Failed to add members"
                }
        }
    }

    fun removeGroupMember(conversation: Conversation, targetUserId: String) {
        viewModelScope.launch {
            repository.removeGroupMember(conversation, targetUserId)
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Failed to remove member"
                }
        }
    }

    fun setGroupAdmin(conversation: Conversation, targetUserId: String, makeAdmin: Boolean) {
        viewModelScope.launch {
            repository.setGroupAdmin(conversation, targetUserId, makeAdmin)
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Failed to update admin role"
                }
        }
    }

    fun leaveGroup(
        conversation: Conversation,
        actorProfile: UserProfile? = null,
        nextAdminUserId: String? = null,
        onLeft: () -> Unit
    ) {
        viewModelScope.launch {
            repository.leaveGroup(conversation, actorProfile, nextAdminUserId)
                .onSuccess { onLeft() }
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Failed to leave group"
                }
        }
    }

    fun deleteConversation(conversation: Conversation, onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteConversation(conversation)
                .onSuccess { onDeleted() }
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Conversations cannot be deleted"
                }
        }
    }

    private companion object {
        const val TAG = "ChatRoomVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val DEFAULT_PAGE_SIZE = 30
        const val PAGE_INCREMENT = 30
        const val TYPING_HEARTBEAT_INTERVAL_MS = 2500L
        const val TYPING_IDLE_CLEAR_MS = 3000L
    }
}
