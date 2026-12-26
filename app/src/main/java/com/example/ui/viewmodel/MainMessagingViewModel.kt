package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.contacts.DeviceContactsManager
import com.example.data.model.CallSession
import com.example.data.model.Conversation
import com.example.data.model.EditProfileDraft
import com.example.data.model.Message
import com.example.data.model.PrivateUser
import com.example.data.model.UiState
import com.example.data.model.UserAvatarDoc
import com.example.data.model.UserProfile
import com.example.data.model.UsernameAvailabilityState
import com.example.data.model.UsernameCheckUiState
import com.example.data.model.UsernameValidationResult
import com.example.data.model.UsernameValidator
import com.example.data.repository.CallSignalingRepository
import com.example.data.repository.MessagingRepository
import com.example.notifications.MessageNotificationCoordinator
import com.example.ui.auth.WhatsAppOtpClient
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

enum class ChatFilter(val label: String) {
    ALL("All"),
    DIRECT("Direct"),
    GROUPS("Groups"),
    UNREAD("Unread"),
    PINNED("Pinned"),
    SCHEDULED("Scheduled")
}

class MainMessagingViewModel(
    private val repository: MessagingRepository,
    val currentUserId: String,
    private val callSignalingRepository: CallSignalingRepository? = null,
    private val localE2eePublicKey: String? = null,
    private val applicationContext: Context? = null
) : ViewModel() {

    private val _conversationsRetryTrigger = MutableStateFlow(0)
    private val _isSessionActive = MutableStateFlow(true)

    private val attemptedMemberFetchIds = ConcurrentHashMap.newKeySet<String>()
    private val _knownProfilesMap = MutableStateFlow<Map<String, UserProfile>>(emptyMap())
    private val _lookedUpUsers = MutableStateFlow<Map<String, UserProfile>>(emptyMap())

    fun retryConversations() {
        attemptedMemberFetchIds.clear()
        _conversationsRetryTrigger.value += 1
    }

    fun prepareForSignOut() {
        _isSessionActive.value = false
    }

    fun ensureSessionActive() {
        if (!_isSessionActive.value) {
            _isSessionActive.value = true
        }
    }

    private val _hasLoadedProfile = MutableStateFlow(false)
    val hasLoadedProfile: StateFlow<Boolean> = _hasLoadedProfile.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val currentUserProfile: StateFlow<UserProfile?> = _isSessionActive
        .flatMapLatest { active ->
            if (!active) {
                flowOf(null)
            } else {
                repository.observeUserProfile(currentUserId)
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
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val privateUser: StateFlow<PrivateUser?> = _isSessionActive
        .flatMapLatest { active ->
            if (!active) {
                flowOf(null)
            } else {
                repository.observePrivateUser(currentUserId)
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        Log.w(TAG, "Error observing private user", firestoreError ?: error)
                        emit(null)
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val currentUserAvatars: StateFlow<List<UserAvatarDoc>> = _isSessionActive
        .flatMapLatest { active ->
            if (!active) {
                flowOf(emptyList())
            } else {
                repository.observeUserAvatars(currentUserId)
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        Log.w(TAG, "Error observing current user avatars", firestoreError ?: error)
                        emit(emptyList())
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val blockedUserIds: StateFlow<Set<String>> = privateUser
        .map { it?.blockedUserIds?.toSet().orEmpty() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptySet()
        )

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val callHistory: StateFlow<List<CallSession>> = _isSessionActive
        .flatMapLatest { active ->
            if (!active) {
                flowOf(emptyList())
            } else {
                (callSignalingRepository?.observeCallHistory(currentUserId) ?: flowOf(emptyList()))
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        Log.w(TAG, "Error observing call history", firestoreError ?: error)
                        emit(emptyList())
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        combine(_isSessionActive, _conversationsRetryTrigger) { active, _ -> active }
            .flatMapLatest { active ->
                if (!active) {
                    flowOf(UiState.Success(emptyList()))
                } else {
                    repository.observeConversations(currentUserId)
                        .onEach { conversations ->
                            applicationContext?.let { appCtx ->
                                MessageNotificationCoordinator.onConversationsSnapshot(
                                    context = appCtx,
                                    userId = currentUserId,
                                    conversations = conversations
                                )
                            }
                        }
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
            }
            .flowOn(Dispatchers.IO)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val peopleState: StateFlow<UiState<List<UserProfile>>> =
        combine(
            conversationsState,
            _knownProfilesMap,
            _lookedUpUsers
        ) { convState, known, lookedUp ->
            val mergedMap = LinkedHashMap<String, UserProfile>(known.size + lookedUp.size)
            for ((k, v) in known) mergedMap[k] = v
            for ((k, v) in lookedUp) mergedMap[k] = v
            val merged = mergedMap.values
                .filter { !it.userId.isNullOrBlank() && it.userId != currentUserId }
                .sortedBy { it.displayName.orEmpty().lowercase() }
            when {
                convState is UiState.Loading && merged.isEmpty() -> UiState.Loading
                convState is UiState.Error && merged.isEmpty() -> UiState.Error(convState.message)
                else -> UiState.Success(merged)
            }
        }
            .flowOn(Dispatchers.Default)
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

    private val _usernameCheckQuery = MutableStateFlow("")
    private val _usernameCheckState = MutableStateFlow(UsernameCheckUiState())
    val usernameCheckState: StateFlow<UsernameCheckUiState> = _usernameCheckState.asStateFlow()

    private val _usernameCooldownDays = MutableStateFlow(0)
    val usernameCooldownDays: StateFlow<Int> = _usernameCooldownDays.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                val resolvedE2eeKey = localE2eePublicKey ?: withContext(Dispatchers.IO) {
                    applicationContext?.let {
                        runCatching { com.example.crypto.E2eeKeyManager.getPublicIdentityKeyBase64(it, currentUserId) }.getOrNull()
                    }
                }
                val firebaseAuth = applicationContext?.let { com.example.FirebaseBootstrap.auth(it) } ?: Firebase.auth
                val firebaseUser = firebaseAuth.currentUser
                if (firebaseUser != null && firebaseUser.uid == currentUserId) {
                    repository.syncCurrentUserProfile(
                        firebaseUser = firebaseUser,
                        e2eePublicKey = resolvedE2eeKey
                    ).onFailure { err ->
                        Log.w(TAG, "Failed to sync user profile", err)
                        _actionMessage.value = err.localizedMessage ?: "Failed to sync profile"
                    }
                }
            } finally {
                _hasLoadedProfile.value = true
            }
        }

        @OptIn(FlowPreview::class)
        viewModelScope.launch {
            _usernameCheckQuery
                .debounce(USERNAME_CHECK_DEBOUNCE_MS)
                .collectLatest { clean ->
                    if (clean.isEmpty()) return@collectLatest
                    val validation = UsernameValidator.validate(clean)
                    if (validation !is UsernameValidationResult.Valid) return@collectLatest
                    val owned = currentUserProfile.value?.handle?.trim()?.lowercase().orEmpty()
                    if (owned.isNotEmpty() && clean == owned) {
                        _usernameCheckState.value = UsernameCheckUiState(
                            normalizedHandle = clean,
                            state = UsernameAvailabilityState.CURRENT_OWNED,
                            message = "Current username"
                        )
                        return@collectLatest
                    }
                    _usernameCheckState.value = UsernameCheckUiState(
                        normalizedHandle = clean,
                        state = UsernameAvailabilityState.CHECKING,
                        message = "Checking availability…"
                    )
                    repository.checkUsernameAvailability(clean)
                        .onSuccess { status ->
                            if (_usernameCheckQuery.value != clean) return@onSuccess
                            val msg = when (status) {
                                UsernameAvailabilityState.AVAILABLE -> "@$clean is available"
                                UsernameAvailabilityState.TAKEN -> "@$clean is already taken"
                                UsernameAvailabilityState.CURRENT_OWNED -> "Current username"
                                UsernameAvailabilityState.INVALID -> "Invalid username"
                                UsernameAvailabilityState.CHECKING -> "Checking availability…"
                                UsernameAvailabilityState.IDLE -> null
                            }
                            _usernameCheckState.value = UsernameCheckUiState(
                                normalizedHandle = clean,
                                state = status,
                                message = msg
                            )
                        }
                        .onFailure { err ->
                            if (_usernameCheckQuery.value != clean) return@onFailure
                            _usernameCheckState.value = UsernameCheckUiState(
                                normalizedHandle = clean,
                                state = UsernameAvailabilityState.INVALID,
                                message = err.localizedMessage ?: "Could not verify username availability"
                            )
                        }
                }
        }

        // Progressively resolve missing conversation member profiles off the main UI Flow pipeline.
        viewModelScope.launch(Dispatchers.IO) {
            combine(conversationsState, _isSessionActive) { state, active ->
                if (active) state else null
            }.collectLatest { state ->
                val conversations = (state as? UiState.Success)?.data ?: return@collectLatest
                val known = _knownProfilesMap.value
                val orderedMissing = LinkedHashSet<String>()
                // Prioritize direct chat partners first (most recent/pinned conversations are already at the front)
                for (conv in conversations) {
                    if (conv.type != Conversation.TYPE_GROUP) {
                        for (uid in conv.members.orEmpty()) {
                            if (uid.isNotBlank() && uid != currentUserId && !known.containsKey(uid) && attemptedMemberFetchIds.add(uid)) {
                                orderedMissing.add(uid)
                            }
                        }
                    }
                }
                for (conv in conversations) {
                    if (conv.type == Conversation.TYPE_GROUP) {
                        for (uid in conv.members.orEmpty()) {
                            if (uid.isNotBlank() && uid != currentUserId && !known.containsKey(uid) && attemptedMemberFetchIds.add(uid)) {
                                orderedMissing.add(uid)
                            }
                        }
                    }
                }
                if (orderedMissing.isEmpty()) return@collectLatest

                val batches = orderedMissing.toList().chunked(PROFILE_FETCH_BATCH_SIZE)
                batches.forEachIndexed { batchIndex, batch ->
                    val fetched = repository.fetchUsersByIds(batch)
                    if (fetched.isNotEmpty()) {
                        _knownProfilesMap.update { current -> current + fetched }
                    }
                    if (batchIndex < batches.lastIndex) {
                        delay(if (batchIndex < 3) 20L else 60L)
                    }
                }
            }
        }
    }

    fun syncDeviceContacts(context: Context, showFeedback: Boolean = false) {
        viewModelScope.launch {
            if (!DeviceContactsManager.hasContactsPermission(context)) return@launch
            _isSyncingContacts.value = true
            val contactNumbers = withContext(Dispatchers.IO) {
                DeviceContactsManager.readDeviceContactNumbers(context)
            }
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
                    withContext(Dispatchers.IO) {
                        DeviceContactsManager.saveKnownJoinedContactIds(context, currentUserId, filteredIds)
                    }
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
                            "Contacts synced — none of your contacts are on Bubble Chat yet."
                        } else {
                            "Found ${filteredIds.size} contact(s) on Bubble Chat!"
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

    fun onUsernameCheckChanged(rawInput: String) {
        val trimmed = rawInput.trim().removePrefix("@")
        val clean = UsernameValidator.normalizeInput(rawInput)
        if (trimmed.isEmpty()) {
            _usernameCheckQuery.value = ""
            _usernameCheckState.value = UsernameCheckUiState(
                normalizedHandle = "",
                state = UsernameAvailabilityState.IDLE,
                message = null
            )
            return
        }
        when (val validation = UsernameValidator.validate(rawInput)) {
            is UsernameValidationResult.Invalid -> {
                _usernameCheckQuery.value = ""
                _usernameCheckState.value = UsernameCheckUiState(
                    normalizedHandle = clean,
                    state = UsernameAvailabilityState.INVALID,
                    message = validation.reason
                )
            }
            is UsernameValidationResult.Valid -> {
                val owned = currentUserProfile.value?.handle?.trim()?.lowercase().orEmpty()
                if (owned.isNotEmpty() && validation.normalized == owned) {
                    _usernameCheckQuery.value = validation.normalized
                    _usernameCheckState.value = UsernameCheckUiState(
                        normalizedHandle = validation.normalized,
                        state = UsernameAvailabilityState.CURRENT_OWNED,
                        message = "Current username"
                    )
                } else {
                    _usernameCheckState.value = UsernameCheckUiState(
                        normalizedHandle = validation.normalized,
                        state = UsernameAvailabilityState.CHECKING,
                        message = "Checking availability…"
                    )
                    _usernameCheckQuery.value = validation.normalized
                }
            }
        }
    }

    fun lookupUserByUsername(
        rawHandle: String,
        onResult: (UserProfile?, String?) -> Unit
    ) {
        val clean = UsernameValidator.normalizeInput(rawHandle)
        if (UsernameValidator.validate(clean) !is UsernameValidationResult.Valid) {
            onResult(null, "User not found")
            return
        }
        viewModelScope.launch {
            repository.lookupUserByUsername(clean)
                .onSuccess { profile ->
                    if (profile == null || profile.userId.isNullOrBlank()) {
                        onResult(null, "User not found")
                    } else if (profile.userId == currentUserId) {
                        onResult(null, "This is your own username")
                    } else {
                        val uid = profile.userId.orEmpty()
                        _lookedUpUsers.update { it + (uid to profile) }
                        onResult(profile, null)
                    }
                }
                .onFailure { err ->
                    Log.w(TAG, "Username lookup failed", err)
                    onResult(null, "User not found")
                }
        }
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
                        onResult(null, "This number is not on Bubble Chat yet")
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
                    onResult(null, err.localizedMessage ?: "This number is not on Bubble Chat yet")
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
        photoUrl: String? = null,
        onConversationReady: (String) -> Unit
    ) {
        val me = currentUserProfile.value
        if (me == null) {
            _actionMessage.value = "Syncing your profile, please try again in a moment."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.createGroupConversation(
                title = title,
                topic = topic,
                currentProfile = me,
                selectedMembers = members,
                photoUrl = photoUrl
            ).onSuccess { convId ->
                _isBusy.value = false
                onConversationReady(convId)
            }.onFailure { err ->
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
        isDiscoverable: Boolean,
        onComplete: ((Boolean, String?) -> Unit)? = null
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
                onComplete?.invoke(true, null)
            }.onFailure { err ->
                _isBusy.value = false
                val errMsg = err.localizedMessage ?: "Failed to update profile"
                _actionMessage.value = errMsg
                if (errMsg.contains("taken", ignoreCase = true)) {
                    val clean = UsernameValidator.normalizeInput(handle)
                    _usernameCheckState.value = UsernameCheckUiState(
                        normalizedHandle = clean,
                        state = UsernameAvailabilityState.TAKEN,
                        message = "@$clean is already taken"
                    )
                }
                onComplete?.invoke(false, errMsg)
            }
        }
    }

    fun refreshUsernameCooldown(handle: String? = currentUserProfile.value?.handle) {
        val clean = UsernameValidator.normalizeInput(handle.orEmpty())
        if (clean.isEmpty()) {
            _usernameCooldownDays.value = 0
            return
        }
        viewModelScope.launch {
            repository.fetchUsernameCooldownDaysRemaining(clean)
                .onSuccess { days ->
                    _usernameCooldownDays.value = days
                }
        }
    }

    fun saveEditedProfile(
        draft: EditProfileDraft,
        onComplete: (success: Boolean, errorMessage: String?, queuedOffline: Boolean) -> Unit
    ) {
        val originalHandle = currentUserProfile.value?.handle.orEmpty()
        val originalAvatars = currentUserAvatars.value
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveEditedProfile(
                draft = draft,
                originalHandle = originalHandle,
                originalAvatarDocs = originalAvatars
            ).onSuccess { queuedOffline ->
                _isBusy.value = false
                _actionMessage.value = if (queuedOffline) {
                    "Saved offline — will sync when connected"
                } else {
                    "Profile updated"
                }
                refreshUsernameCooldown(draft.handle)
                onComplete(true, null, queuedOffline)
            }.onFailure { err ->
                _isBusy.value = false
                val msg = err.localizedMessage ?: "Failed to update profile"
                if (msg.contains("taken", ignoreCase = true)) {
                    val clean = UsernameValidator.normalizeInput(draft.handle)
                    _usernameCheckState.value = UsernameCheckUiState(
                        normalizedHandle = clean,
                        state = UsernameAvailabilityState.TAKEN,
                        message = "@$clean is already taken"
                    )
                }
                if (msg.contains("30 days", ignoreCase = true)) {
                    refreshUsernameCooldown(originalHandle)
                }
                onComplete(false, msg, false)
            }
        }
    }

    fun loadPublicUserSnapshot(
        userId: String,
        onResult: (UserProfile?, List<UserAvatarDoc>, String?) -> Unit
    ) {
        viewModelScope.launch {
            repository.fetchPublicUserSnapshot(userId)
                .onSuccess { (profile, avatars) ->
                    if (profile != null && !profile.userId.isNullOrBlank() && profile.userId != currentUserId) {
                        _knownProfilesMap.update { it + (profile.userId to profile) }
                    }
                    onResult(profile, avatars, null)
                }
                .onFailure { err ->
                    onResult(null, emptyList(), err.localizedMessage ?: "Could not load profile")
                }
        }
    }

    fun resolveHandleToUid(
        rawHandle: String,
        onResult: (String?, String?) -> Unit
    ) {
        viewModelScope.launch {
            repository.resolveHandleToUid(rawHandle)
                .onSuccess { uid ->
                    if (uid.isNullOrBlank()) {
                        onResult(null, "User not found")
                    } else {
                        onResult(uid, null)
                    }
                }
                .onFailure { err ->
                    onResult(null, err.localizedMessage ?: "Could not look up user")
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
        nextAdminUserId: String? = null,
        onResult: (success: Boolean) -> Unit = {}
    ) {
        val me = currentUserProfile.value
        viewModelScope.launch {
            repository.removeOrDeleteConversation(conversation, me, nextAdminUserId)
                .onSuccess {
                    _actionMessage.value = "Left group"
                    onResult(true)
                }
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Failed to leave group"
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
            val semaphore = Semaphore(8)
            val results = withContext(Dispatchers.IO) {
                coroutineScope {
                    unread.map { conv ->
                        async {
                            semaphore.withPermit {
                                repository.markConversationRead(conv, sendReadReceipt = sendReceipts)
                            }
                        }
                    }.awaitAll()
                }
            }
            val failures = results.count { it.isFailure }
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
        val firebaseAuth = applicationContext?.let { com.example.FirebaseBootstrap.auth(it) } ?: Firebase.auth
        if (firebaseAuth.currentUser == null) return
        viewModelScope.launch {
            repository.setOnlinePresence(isOnline)
        }
    }

    suspend fun setOnlineStatusSuspend(isOnline: Boolean) {
        val firebaseAuth = applicationContext?.let { com.example.FirebaseBootstrap.auth(it) } ?: Firebase.auth
        if (firebaseAuth.currentUser == null) return
        runCatching { repository.setOnlinePresence(isOnline) }
    }

    private companion object {
        const val TAG = "MainMessagingVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val PROFILE_FETCH_BATCH_SIZE = 24
        const val USERNAME_CHECK_DEBOUNCE_MS = 400L
    }
}
