package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.contacts.DeviceContactsManager
import com.example.data.model.CallSession
import com.example.data.model.Conversation
import com.example.data.model.Message
import com.example.data.model.PrivateUser
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.CallSignalingRepository
import com.example.data.repository.MessagingRepository
import com.example.notifications.MessageNotificationCoordinator
import com.example.ui.auth.WhatsAppOtpClient
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

enum class ChatFilter(val label: String) {
    ALL("All"),
    DIRECT("Direct"),
    GROUPS("Groups"),
    UNREAD("Unread")
}

class MainMessagingViewModel(
    private val repository: MessagingRepository,
    val currentUserId: String,
    private val callSignalingRepository: CallSignalingRepository? = null,
    private val localE2eePublicKey: String? = null
) : ViewModel() {

    private val _conversationsRetryTrigger = MutableStateFlow(0)

    private val attemptedMemberFetchIds = ConcurrentHashMap.newKeySet<String>()
    private val _knownProfilesMap = MutableStateFlow<Map<String, UserProfile>>(emptyMap())
    private val _lookedUpUsers = MutableStateFlow<Map<String, UserProfile>>(emptyMap())

    fun retryConversations() {
        attemptedMemberFetchIds.clear()
        _conversationsRetryTrigger.value += 1
    }

    private val _hasLoadedProfile = MutableStateFlow(false)
    val hasLoadedProfile: StateFlow<Boolean> = _hasLoadedProfile.asStateFlow()

    val currentUserProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .onEach { profile ->
            if (profile != null) {
                _hasLoadedProfile.value = true
            }
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing current user profile", firestoreError ?: error)
            _hasLoadedProfile.value = true
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val privateUser: StateFlow<PrivateUser?> = repository.observePrivateUser(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing private user", firestoreError ?: error)
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val blockedUserIds: StateFlow<Set<String>> = privateUser
        .map { it?.blockedUserIds?.toSet().orEmpty() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptySet()
        )

    val callHistory: StateFlow<List<CallSession>> =
        (callSignalingRepository?.observeCallHistory(currentUserId) ?: flowOf(emptyList()))
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing call history", firestoreError ?: error)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        _conversationsRetryTrigger
            .flatMapLatest {
                repository.observeConversations(currentUserId)
                    .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing conversations", rootError)
                        emit(UiState.Error(rootError.message ?: "Failed to load conversations"))
                    }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val peopleState: StateFlow<UiState<List<UserProfile>>> =
        combine(
            conversationsState,
            _knownProfilesMap,
            _lookedUpUsers
        ) { convState, known, lookedUp ->
            Triple(convState, known, lookedUp)
        }
            .onEach { (convState, known, _) ->
                if (convState is UiState.Success) {
                    val memberIds = convState.data
                        .flatMap { it.members.orEmpty() }
                        .filter { it.isNotBlank() && it != currentUserId }
                        .distinct()
                    val missingIds = memberIds.filter {
                        !known.containsKey(it) && attemptedMemberFetchIds.add(it)
                    }
                    if (missingIds.isNotEmpty()) {
                        val fetched = withContext(Dispatchers.IO) {
                            repository.fetchUsersByIds(missingIds)
                        }
                        if (fetched.isNotEmpty()) {
                            _knownProfilesMap.update { current ->
                                current + fetched
                            }
                        }
                    }
                }
            }
            .map { (convState, known, lookedUp) ->
                val merged = (known + lookedUp).values
                    .filter { !it.userId.isNullOrBlank() && it.userId != currentUserId }
                    .sortedBy { it.displayName.orEmpty().lowercase() }
                when {
                    convState is UiState.Loading && merged.isEmpty() -> UiState.Loading
                    convState is UiState.Error && merged.isEmpty() -> UiState.Error(convState.message)
                    else -> UiState.Success(merged)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _chatFilter = MutableStateFlow(ChatFilter.ALL)
    val chatFilter: StateFlow<ChatFilter> = _chatFilter.asStateFlow()

    private val _peopleSearchQuery = MutableStateFlow("")
    val peopleSearchQuery: StateFlow<String> = _peopleSearchQuery.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _isUploadingPhoto = MutableStateFlow(false)
    val isUploadingPhoto: StateFlow<Boolean> = _isUploadingPhoto.asStateFlow()

    private val _matchedContactUserIds = MutableStateFlow<Set<String>>(emptySet())
    val matchedContactUserIds: StateFlow<Set<String>> = _matchedContactUserIds.asStateFlow()

    private val _localContactNamesByHash = MutableStateFlow<Map<String, String>>(emptyMap())
    val localContactNamesByHash: StateFlow<Map<String, String>> = _localContactNamesByHash.asStateFlow()

    private val _isSyncingContacts = MutableStateFlow(false)
    val isSyncingContacts: StateFlow<Boolean> = _isSyncingContacts.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                val firebaseUser = Firebase.auth.currentUser
                if (firebaseUser != null && firebaseUser.uid == currentUserId) {
                    repository.syncCurrentUserProfile(
                        firebaseUser = firebaseUser,
                        e2eePublicKey = localE2eePublicKey
                    ).onFailure { err ->
                        Log.w(TAG, "Failed to sync user profile", err)
                        _actionMessage.value = err.localizedMessage ?: "Failed to sync profile"
                    }
                }
            } finally {
                _hasLoadedProfile.value = true
            }
        }
    }

    fun syncDeviceContacts(context: Context, showFeedback: Boolean = false) {
        viewModelScope.launch {
            if (!DeviceContactsManager.hasContactsPermission(context)) return@launch
            _isSyncingContacts.value = true
            val contactNumbers = DeviceContactsManager.readDeviceContactNumbers(context)
            if (contactNumbers.isEmpty()) {
                _matchedContactUserIds.value = emptySet()
                _isSyncingContacts.value = false
                if (showFeedback) {
                    _actionMessage.value = "No phone contacts found to sync"
                }
                return@launch
            }

            WhatsAppOtpClient.matchContacts(contactNumbers)
                .onSuccess { matchedIds ->
                    val filteredIds = matchedIds.filter { it.isNotBlank() && it != currentUserId }.toSet()
                    _matchedContactUserIds.value = filteredIds
                    DeviceContactsManager.saveKnownJoinedContactIds(context, currentUserId, filteredIds)
                    if (filteredIds.isNotEmpty()) {
                        val fetched = withContext(Dispatchers.IO) {
                            repository.fetchUsersByIds(filteredIds.toList())
                        }
                        if (fetched.isNotEmpty()) {
                            _knownProfilesMap.update { current -> current + fetched }
                        }
                    }
                    _isSyncingContacts.value = false
                    if (showFeedback) {
                        _actionMessage.value = if (filteredIds.isEmpty()) {
                            "Contacts synced — none of your contacts are on Univers Chat yet."
                        } else {
                            "Found ${filteredIds.size} contact(s) on Univers Chat!"
                        }
                    }
                }
                .onFailure { err ->
                    _isSyncingContacts.value = false
                    Log.w(TAG, "Failed to match contacts on server", err)
                    if (showFeedback) {
                        _actionMessage.value = err.localizedMessage ?: "Failed to sync contacts"
                    }
                }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectChatFilter(filter: ChatFilter) {
        _chatFilter.value = filter
    }

    fun updatePeopleSearchQuery(query: String) {
        _peopleSearchQuery.value = query
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun lookupUserByPhone(
        rawPhone: String,
        onResult: (UserProfile?, String?) -> Unit
    ) {
        val digits = rawPhone.filter { it.isDigit() }
        if (digits.length < 7) {
            onResult(null, "Enter a valid phone number with country code")
            return
        }
        viewModelScope.launch {
            repository.lookupUserByPhone(rawPhone)
                .onSuccess { profile ->
                    if (profile == null || profile.userId.isNullOrBlank()) {
                        onResult(null, "This number is not on Univers Chat yet")
                    } else if (profile.userId == currentUserId) {
                        onResult(null, "This is your own phone number")
                    } else {
                        val uid = profile.userId.orEmpty()
                        _lookedUpUsers.update { it + (uid to profile) }
                        onResult(profile, null)
                    }
                }
                .onFailure { err ->
                    Log.w(TAG, "Phone lookup failed", err)
                    onResult(null, err.localizedMessage ?: "This number is not on Univers Chat yet")
                }
        }
    }

    fun startDirectChat(
        otherProfile: UserProfile,
        onConversationReady: (String) -> Unit
    ) {
        val me = currentUserProfile.value
        if (me == null) {
            _actionMessage.value = "Syncing your profile, please try again in a moment."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.getOrCreateDirectConversation(me, otherProfile)
                .onSuccess { convId ->
                    _isBusy.value = false
                    onConversationReady(convId)
                }
                .onFailure { err ->
                    _isBusy.value = false
                    _actionMessage.value = err.localizedMessage ?: "Could not open conversation"
                }
        }
    }

    fun createGroupChat(
        title: String,
        topic: String,
        members: List<UserProfile>,
        onConversationReady: (String) -> Unit
    ) {
        val me = currentUserProfile.value
        if (me == null) {
            _actionMessage.value = "Syncing your profile, please try again in a moment."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.createGroupConversation(title, topic, me, members)
                .onSuccess { convId ->
                    _isBusy.value = false
                    onConversationReady(convId)
                }
                .onFailure { err ->
                    _isBusy.value = false
                    _actionMessage.value = err.localizedMessage ?: "Could not create group"
                }
        }
    }

    fun saveProfile(
        displayName: String,
        handle: String,
        bio: String,
        statusVibe: String,
        isOnline: Boolean,
        isDiscoverable: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateProfile(
                displayName = displayName,
                handle = handle,
                bio = bio,
                statusVibe = statusVibe,
                isOnline = isOnline,
                isDiscoverable = isDiscoverable
            ).onSuccess {
                _isBusy.value = false
                _actionMessage.value = "Profile updated"
            }.onFailure { err ->
                _isBusy.value = false
                _actionMessage.value = err.localizedMessage ?: "Failed to update profile"
            }
        }
    }

    fun uploadProfilePhoto(photoDataUri: String) {
        viewModelScope.launch {
            _isUploadingPhoto.value = true
            repository.updateProfilePhoto(photoDataUri)
                .onSuccess {
                    _isUploadingPhoto.value = false
                    _actionMessage.value = "Profile picture updated"
                }
                .onFailure { err ->
                    _isUploadingPhoto.value = false
                    _actionMessage.value = err.localizedMessage ?: "Failed to update profile picture"
                }
        }
    }

    fun removeProfilePhoto() {
        viewModelScope.launch {
            _isUploadingPhoto.value = true
            repository.updateProfilePhoto("")
                .onSuccess {
                    _isUploadingPhoto.value = false
                    _actionMessage.value = "Profile picture removed"
                }
                .onFailure { err ->
                    _isUploadingPhoto.value = false
                    _actionMessage.value = err.localizedMessage ?: "Failed to remove profile picture"
                }
        }
    }

    fun updatePrivacyPreferences(readReceipts: Boolean, notifications: Boolean) {
        viewModelScope.launch {
            repository.updatePrivacyPreferences(readReceipts, notifications)
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Failed to update preferences"
                }
        }
    }

    fun deleteOrLeaveConversation(
        conversation: Conversation,
        onResult: (success: Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.removeOrDeleteConversation(conversation)
                .onSuccess { wasDeleted ->
                    _actionMessage.value = if (wasDeleted) "Conversation deleted" else "Left channel"
                    onResult(true)
                }
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Failed to remove conversation"
                    onResult(false)
                }
        }
    }

    fun togglePinConversation(conversation: Conversation) {
        viewModelScope.launch {
            repository.togglePinConversation(conversation)
                .onSuccess { pinned ->
                    _actionMessage.value = if (pinned) "Conversation pinned" else "Conversation unpinned"
                }
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Failed to update pin"
                }
        }
    }

    fun toggleMuteConversation(conversation: Conversation) {
        viewModelScope.launch {
            repository.toggleMuteConversation(conversation)
                .onSuccess { muted ->
                    _actionMessage.value = if (muted) "Notifications muted" else "Notifications unmuted"
                }
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Failed to update mute"
                }
        }
    }

    fun toggleMarkUnread(conversation: Conversation) {
        viewModelScope.launch {
            repository.toggleMarkUnread(conversation)
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Failed to update read status"
                }
        }
    }

    fun markAllConversationsRead() {
        val allConvs = (conversationsState.value as? UiState.Success)?.data.orEmpty()
        val unread = allConvs.filter { it.unreadCountFor(currentUserId) > 0L }
        if (unread.isEmpty()) return
        val sendReceipts = privateUser.value?.readReceiptsEnabled ?: true
        viewModelScope.launch {
            var failures = 0
            unread.forEach { conv ->
                repository.markConversationRead(conv, sendReadReceipt = sendReceipts)
                    .onFailure { failures++ }
            }
            _actionMessage.value = if (failures == 0) {
                "All chats marked as read"
            } else {
                "Marked ${unread.size - failures} of ${unread.size} chats as read"
            }
        }
    }

    fun setUserBlocked(targetUserId: String, blocked: Boolean) {
        viewModelScope.launch {
            repository.setUserBlocked(targetUserId, blocked)
                .onSuccess {
                    _actionMessage.value = if (blocked) "Contact blocked" else "Contact unblocked"
                }
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Failed to update block setting"
                }
        }
    }

    fun forwardMessageToConversation(
        targetConversation: Conversation,
        original: Message,
        onComplete: () -> Unit = {}
    ) {
        val me = currentUserProfile.value
        if (me == null) {
            _actionMessage.value = "Syncing your profile, please try again in a moment."
            return
        }
        viewModelScope.launch {
            repository.forwardMessage(targetConversation, me, original)
                .onSuccess {
                    _actionMessage.value = "Forwarded to ${targetConversation.displayTitleFor(currentUserId)}"
                    onComplete()
                }
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Failed to forward message"
                }
        }
    }

    fun setOnlineStatus(isOnline: Boolean) {
        if (Firebase.auth.currentUser == null) return
        viewModelScope.launch {
            repository.setOnlinePresence(isOnline)
        }
    }

    suspend fun setOnlineStatusSuspend(isOnline: Boolean) {
        if (Firebase.auth.currentUser == null) return
        runCatching { repository.setOnlinePresence(isOnline) }
    }

    private companion object {
        const val TAG = "MainMessagingVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
