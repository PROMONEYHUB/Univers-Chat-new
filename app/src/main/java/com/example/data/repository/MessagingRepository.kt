package com.example.data.repository

import android.content.Context
import com.example.FirebaseBootstrap
import com.example.contacts.DeviceContactsManager
import com.example.crypto.EncryptedPayload
import com.example.data.local.CachedMessageEntity
import com.example.data.local.LocalModelMappers.toDomainModel
import com.example.data.local.LocalModelMappers.toEntity
import com.example.data.local.UniversDatabase
import com.example.data.model.Conversation
import com.example.data.model.Message
import com.example.data.model.PrivateUser
import com.example.data.model.UserProfile
import com.example.data.model.buildDirectConversationId
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.notifications.PushNotificationDispatcher
import com.example.ui.auth.AuthProfilePrefill
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class MessagingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val localDb: UniversDatabase? = null
) {
    constructor(context: Context) : this(
        db = FirebaseBootstrap.firestore(context),
        auth = FirebaseBootstrap.auth(context),
        localDb = UniversDatabase.getInstance(context.applicationContext)
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")
    }

    private fun <T> Flow<T>.logFirestoreErrors(
        operationType: OperationType,
        path: String,
        expectedUid: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path, auth)
        }
        throw error
    }

    suspend fun syncCurrentUserProfile(
        firebaseUser: FirebaseUser,
        e2eePublicKey: String? = null,
        pendingName: String? = null,
        pendingPhone: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            require(uid == firebaseUser.uid) { "Authenticated UID mismatch" }

            val resolvedPendingName = pendingName?.takeIf { it.isNotBlank() }
                ?: AuthProfilePrefill.pendingDisplayName?.takeIf { it.isNotBlank() }
            val pendingPhoto = AuthProfilePrefill.pendingPhotoUrl?.takeIf { it.isNotBlank() }
            val resolvedPendingPhone = pendingPhone?.takeIf { it.isNotBlank() }
                ?: AuthProfilePrefill.pendingPhoneNumber?.takeIf { it.isNotBlank() }
            AuthProfilePrefill.pendingDisplayName = null
            AuthProfilePrefill.pendingPhotoUrl = null
            AuthProfilePrefill.pendingPhoneNumber = null

            val email = firebaseUser.email?.takeIf { it.isNotBlank() }
                ?: resolvedPendingPhone
                ?: firebaseUser.phoneNumber?.takeIf { it.isNotBlank() }
                ?: "${uid}@universchat.local"
            val computedPhoneHash = DeviceContactsManager.normalizePhoneToHash(
                resolvedPendingPhone ?: firebaseUser.phoneNumber ?: email.takeIf { it.startsWith("+") }
            )
            val cleanE2eeKey = e2eePublicKey?.trim()?.take(256)?.takeIf { it.isNotBlank() }

            val userRef = db.collection(USERS_COLLECTION).document(uid)

            try {
                val userSnap = userRef.get().await()

                val hasCanonicalSchema = userSnap.exists() &&
                    userSnap.getString("userId") == uid &&
                    !userSnap.getString("displayName").isNullOrBlank() &&
                    (userSnap.getString("handle")?.length ?: 0) >= 2 &&
                    userSnap.getTimestamp("createdAt") != null

                if (!hasCanonicalSchema) {
                    val existingName = userSnap.getString("displayName")?.trim()?.takeIf { it.isNotBlank() }
                    val rawName = existingName
                        ?: resolvedPendingName
                        ?: firebaseUser.displayName?.trim()?.takeIf { it.isNotBlank() }
                        ?: (resolvedPendingPhone ?: firebaseUser.phoneNumber)?.takeIf { it.isNotBlank() }?.let { "Member ${it.takeLast(4)}" }
                        ?: email.substringBefore("@").ifBlank { "Univers Member" }
                    val displayName = rawName.take(60)
                    val existingHandle = userSnap.getString("handle")?.trim()?.lowercase()
                        ?.replace(Regex("[^a-z0-9_]"), "")
                        ?.takeIf { it.length in 2..32 }
                    val sanitizedHandle = existingHandle ?: rawName.lowercase()
                        .replace(Regex("[^a-z0-9_]"), "")
                        .ifBlank { "user_${uid.take(6)}" }
                        .take(28)
                        .let { if (it.length < 2) "u_${uid.take(6)}" else it }
                    val existingPhoto = userSnap.getString("photoUrl").orEmpty()
                    val photoUrl = (existingPhoto.ifBlank { pendingPhoto ?: firebaseUser.photoUrl?.toString().orEmpty() })
                        .take(MAX_PROFILE_PHOTO_LENGTH)
                    val existingBio = userSnap.getString("bio")?.trim()?.takeIf { it.isNotBlank() }
                        ?: "Hey there! I'm on Univers Chat."
                    val existingVibe = userSnap.getString("statusVibe")?.trim()?.takeIf { it.isNotBlank() }
                        ?: "Available"
                    val existingDiscoverable = userSnap.getBoolean("isDiscoverable") ?: true
                    val existingReadReceipts = userSnap.getBoolean("readReceiptsEnabled") ?: true
                    val existingNotifications = userSnap.getBoolean("notificationsEnabled") ?: true
                    val existingBlocked = (userSnap.get("blockedUserIds") as? List<*>)
                        ?.filterIsInstance<String>()
                        ?.take(100)
                        ?: emptyList()
                    val existingContactHashes = (userSnap.get("contactHashes") as? List<*>)
                        ?.filterIsInstance<String>()
                        ?.take(500)
                        ?: emptyList()
                    val existingFcmTokens = (userSnap.get("fcmTokens") as? List<*>)
                        ?.filterIsInstance<String>()
                        ?.take(20)
                        ?: emptyList()
                    val existingCreatedAt = userSnap.getTimestamp("createdAt")
                    val resolvedPhoneHash = computedPhoneHash
                        ?: userSnap.getString("phoneHash")?.takeIf { it.isNotBlank() }
                    val resolvedE2eeKey = cleanE2eeKey
                        ?: userSnap.getString("e2eeIdentityKey")?.takeIf { it.isNotBlank() }

                    val payload = mutableMapOf<String, Any>(
                        "userId" to uid,
                        "email" to email.take(320),
                        "displayName" to displayName,
                        "handle" to sanitizedHandle,
                        "bio" to existingBio.take(160),
                        "photoUrl" to photoUrl,
                        "statusVibe" to existingVibe.take(60),
                        "isOnline" to true,
                        "isDiscoverable" to existingDiscoverable,
                        "readReceiptsEnabled" to existingReadReceipts,
                        "notificationsEnabled" to existingNotifications,
                        "blockedUserIds" to existingBlocked,
                        "contactHashes" to existingContactHashes,
                        "fcmTokens" to existingFcmTokens,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "createdAt" to (existingCreatedAt ?: FieldValue.serverTimestamp()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (!resolvedPhoneHash.isNullOrBlank()) {
                        payload["phoneHash"] = resolvedPhoneHash.take(64)
                    }
                    if (!resolvedE2eeKey.isNullOrBlank()) {
                        payload["e2eeIdentityKey"] = resolvedE2eeKey.take(256)
                    }
                    userRef.set(payload).await()
                } else {
                    val updates = mutableMapOf<String, Any>(
                        "email" to email.take(320),
                        "isOnline" to true,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    val existingPhoto = userSnap.getString("photoUrl").orEmpty()
                    val fallbackPhoto = (pendingPhoto ?: firebaseUser.photoUrl?.toString().orEmpty()).take(500)
                    if (existingPhoto.isBlank() && fallbackPhoto.isNotBlank()) {
                        updates["photoUrl"] = fallbackPhoto
                    }
                    if (!computedPhoneHash.isNullOrBlank() && userSnap.getString("phoneHash").isNullOrBlank()) {
                        updates["phoneHash"] = computedPhoneHash.take(64)
                    }
                    if (!cleanE2eeKey.isNullOrBlank() && userSnap.getString("e2eeIdentityKey") != cleanE2eeKey) {
                        updates["e2eeIdentityKey"] = cleanE2eeKey
                    }
                    userRef.update(updates).await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, userRef.path, auth)
                throw e
            }
            Unit
        }
    }

    /**
     * Exact single-document lookup by phone number UID ("p" + digits).
     * Never lists or queries the users collection.
     */
    suspend fun lookupUserByPhone(rawPhone: String): Result<UserProfile?> = withContext(Dispatchers.IO) {
        runCatching {
            requireUserId()
            val digits = rawPhone.filter { it.isDigit() }
            if (digits.length < 7) {
                return@runCatching null
            }
            val targetUid = "p$digits"
            val docRef = db.collection(USERS_COLLECTION).document(targetUid)
            try {
                val snap = docRef.get().await()
                if (!snap.exists()) null
                else snap.toObject(UserProfile::class.java)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.GET, docRef.path, auth)
                throw e
            }
        }
    }

    /**
     * Fetches individual user profile documents by known UIDs (e.g. members of existing chats).
     * Never performs a collection list query.
     */
    suspend fun fetchUsersByIds(userIds: Collection<String>): Map<String, UserProfile> = withContext(Dispatchers.IO) {
        if (auth.currentUser == null) return@withContext emptyMap()
        val distinctIds = userIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (distinctIds.isEmpty()) return@withContext emptyMap()
        coroutineScope {
            distinctIds.map { targetId ->
                async {
                    runCatching {
                        val snap = db.collection(USERS_COLLECTION).document(targetId).get().await()
                        if (snap.exists()) {
                            snap.toObject(UserProfile::class.java)?.let { profile ->
                                targetId to profile
                            }
                        } else {
                            null
                        }
                    }.getOrNull()
                }
            }.awaitAll().filterNotNull().toMap()
        }
    }

    suspend fun syncContactHashes(hashes: List<String>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val sanitized = hashes
                .map { it.trim().lowercase() }
                .filter { it.length == 64 }
                .distinct()
                .take(500)
            val docRef = db.collection(USERS_COLLECTION).document(uid)
            try {
                val snap = docRef.get().await()
                if (!snap.exists()) return@runCatching
                docRef.update(
                    mapOf(
                        "contactHashes" to sanitized,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
                throw e
            }
        }
    }

    fun observePrivateUser(userId: String): Flow<PrivateUser?> = flow {
        val uid = requireUserId()
        val path = "$USERS_COLLECTION/$userId"
        emitAll(
            db.collection(USERS_COLLECTION).document(userId)
                .snapshots()
                .map { it.toObject(PrivateUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }.flowOn(Dispatchers.IO)

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "$USERS_COLLECTION/$userId"
        emitAll(
            db.collection(USERS_COLLECTION).document(userId)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }.flowOn(Dispatchers.IO)

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val uid = requireUserId()
        emitAll(
            db.collection(CHATS_COLLECTION)
                .whereArrayContains("members", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<Conversation> { it.isPinnedBy(userId) }
                                .thenByDescending {
                                    (it.lastMessageAt ?: it.updatedAt ?: it.createdAt ?: Timestamp(0, 0)).toDate().time
                                }
                        )
                }
                .logFirestoreErrors(OperationType.LIST, CHATS_COLLECTION, uid)
        )
    }.flowOn(Dispatchers.IO)

    fun observeConversation(conversationId: String): Flow<Conversation?> = flow {
        if (conversationId.isBlank()) {
            emit(null)
            return@flow
        }
        val uid = requireUserId()
        val path = "$CHATS_COLLECTION/$conversationId"
        emitAll(
            db.collection(CHATS_COLLECTION).document(conversationId)
                .snapshots()
                .map { it.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }.flowOn(Dispatchers.IO)

    fun observeMessages(conversationId: String, userId: String): Flow<List<Message>> =
        observePagedMessages(conversationId, userId, limit = 30)

    fun observePagedMessages(conversationId: String, userId: String, limit: Int = 30): Flow<List<Message>> = channelFlow {
        if (conversationId.isBlank() || userId.isBlank()) {
            send(emptyList())
            return@channelFlow
        }
        val uid = requireUserId()
        val path = "$CHATS_COLLECTION/$conversationId/$MESSAGES_SUBCOLLECTION"
        val boundedLimit = limit.coerceAtLeast(30).toLong()

        val dao = localDb?.messageDao()
        var emittedCached = false
        if (dao != null) {
            val cached = runCatching {
                dao.observeAllMessages(conversationId).firstOrNull().orEmpty().takeLast(limit)
            }.getOrDefault(emptyList())
            if (cached.isNotEmpty()) {
                emittedCached = true
                send(cached.map { it.toDomainModel() })
            }
        }

        db.collection(CHATS_COLLECTION)
            .document(conversationId)
            .collection(MESSAGES_SUBCOLLECTION)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(boundedLimit)
            .snapshots()
            .map { snapshot ->
                val remoteMessages = snapshot.toObjects(Message::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                markMessagesDeliveredIfNeeded(conversationId, uid, remoteMessages)
                val sorted = remoteMessages.sortedBy {
                    (it.createdAt ?: Timestamp(Long.MAX_VALUE / 1000, 0)).toDate().time
                }
                if (dao != null && sorted.isNotEmpty()) {
                    deliveryAckScope.launch {
                        runCatching {
                            dao.insertAll(
                                sorted.filter { !it.id.isNullOrBlank() }
                                    .map { it.toEntity(CachedMessageEntity.SYNC_SENT) }
                            )
                        }
                    }
                }
                sorted
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path, auth)
                }
                if (!emittedCached) throw error
            }
            .collect { send(it) }
    }.flowOn(Dispatchers.IO)

    private fun markMessagesDeliveredIfNeeded(
        conversationId: String,
        currentUid: String,
        messages: List<Message>
    ) {
        if (conversationId.isBlank() || currentUid.isBlank()) return
        val pending = messages.filter { msg ->
            val msgId = msg.id.orEmpty()
            msgId.isNotBlank() &&
                msg.senderId != currentUid &&
                currentUid in msg.members.orEmpty() &&
                !msg.isDeliveredTo(currentUid) &&
                acknowledgedDeliveryKeys.add("$conversationId|$msgId|$currentUid")
        }
        if (pending.isEmpty()) return
        deliveryAckScope.launch {
            runCatching {
                val batch = db.batch()
                pending.take(20).forEach { msg ->
                    val msgId = msg.id.orEmpty()
                    val msgRef = db.collection(CHATS_COLLECTION)
                        .document(conversationId)
                        .collection(MESSAGES_SUBCOLLECTION)
                        .document(msgId)
                    batch.update(
                        msgRef,
                        mapOf(
                            "deliveredTo.$currentUid" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }.onFailure {
                pending.forEach { msg ->
                    acknowledgedDeliveryKeys.remove("$conversationId|${msg.id.orEmpty()}|$currentUid")
                }
            }
        }
    }

    suspend fun acknowledgeRecentIncomingDeliveries(conversationId: String) = withContext(Dispatchers.IO) {
        val uid = auth.currentUser?.uid ?: return@withContext
        if (conversationId.isBlank()) return@withContext
        runCatching {
            val snap = db.collection(CHATS_COLLECTION)
                .document(conversationId)
                .collection(MESSAGES_SUBCOLLECTION)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(10)
                .get()
                .await()
            val messages = snap.toObjects(Message::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            markMessagesDeliveredIfNeeded(conversationId, uid, messages)
        }
    }

    suspend fun updateProfile(
        displayName: String,
        handle: String,
        bio: String,
        statusVibe: String,
        isOnline: Boolean,
        isDiscoverable: Boolean,
        photoUrl: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val docRef = db.collection(USERS_COLLECTION).document(uid)
            val cleanName = displayName.trim().take(60)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty." }
            val cleanHandle = handle.trim().lowercase()
                .replace(Regex("[^a-z0-9_]"), "")
                .take(32)
            require(cleanHandle.length >= 2) { "Handle must be at least 2 characters." }
            if (photoUrl != null) {
                require(photoUrl.length <= MAX_PROFILE_PHOTO_LENGTH) { "Profile picture exceeds maximum allowed size." }
            }

            val updates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "handle" to cleanHandle,
                "bio" to bio.trim().take(160),
                "statusVibe" to statusVibe.trim().take(60),
                "isOnline" to isOnline,
                "isDiscoverable" to isDiscoverable,
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (photoUrl != null) {
                updates["photoUrl"] = photoUrl
            }
            try {
                docRef.update(updates).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
                throw e
            }
            Unit
        }
    }

    suspend fun updateProfilePhoto(photoUrl: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            require(photoUrl.length <= MAX_PROFILE_PHOTO_LENGTH) {
                "Profile picture is too large. Please pick a smaller image."
            }
            val docRef = db.collection(USERS_COLLECTION).document(uid)
            try {
                docRef.update(
                    mapOf(
                        "photoUrl" to photoUrl,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
                throw e
            }
            Unit
        }
    }

    suspend fun setOnlinePresence(isOnline: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val docRef = db.collection(USERS_COLLECTION).document(uid)
            try {
                val snap = docRef.get().await()
                if (!snap.exists()) {
                    val currentUser = auth.currentUser
                    if (currentUser != null && currentUser.uid == uid) {
                        syncCurrentUserProfile(currentUser).getOrNull()
                    }
                    return@runCatching
                }
                docRef.update(
                    mapOf(
                        "isOnline" to isOnline,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
                throw e
            }
            Unit
        }
    }

    suspend fun updatePrivacyPreferences(
        readReceiptsEnabled: Boolean,
        notificationsEnabled: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val docRef = db.collection(USERS_COLLECTION).document(uid)
            try {
                val snap = docRef.get().await()
                if (!snap.exists()) return@runCatching
                docRef.update(
                    mapOf(
                        "readReceiptsEnabled" to readReceiptsEnabled,
                        "notificationsEnabled" to notificationsEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
                throw e
            }
            Unit
        }
    }

    suspend fun setUserBlocked(
        targetUserId: String,
        blocked: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            require(targetUserId.isNotBlank() && targetUserId != uid) { "Invalid user to block." }
            val docRef = db.collection(USERS_COLLECTION).document(uid)
            try {
                val snap = docRef.get().await()
                if (!snap.exists()) {
                    throw IllegalStateException("Account setup is still finishing. Please try again.")
                }
                val currentBlocked = (snap.get("blockedUserIds") as? List<*>)
                    ?.filterIsInstance<String>()
                    ?.toMutableList()
                    ?: mutableListOf()
                if (blocked) {
                    if (targetUserId !in currentBlocked && currentBlocked.size < 100) {
                        currentBlocked.add(targetUserId)
                    }
                } else {
                    currentBlocked.removeAll { it == targetUserId }
                }
                docRef.update(
                    mapOf(
                        "blockedUserIds" to currentBlocked,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
                throw e
            }
            Unit
        }
    }

    suspend fun getOrCreateDirectConversation(
        currentProfile: UserProfile,
        otherProfile: UserProfile
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val currentPid = currentProfile.userId.orEmpty()
            val otherPid = otherProfile.userId.orEmpty()
            require(uid == currentPid && otherPid.isNotBlank()) { "Authenticated user mismatch" }

            val conversationId = buildDirectConversationId(currentPid, otherPid)
            val docRef = db.collection(CHATS_COLLECTION).document(conversationId)

            try {
                val existing = try {
                    docRef.get().await()
                } catch (e: FirebaseFirestoreException) {
                    if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw e
                    null
                }
                if (existing == null || !existing.exists()) {
                    val memberIds = listOf(currentPid, otherPid).distinct()
                    val participantNames = mapOf(
                        currentPid to currentProfile.displayName.orEmpty().ifBlank { "Member" },
                        otherPid to otherProfile.displayName.orEmpty().ifBlank { "Member" }
                    )
                    val participantPhotos = mapOf(
                        currentPid to compactSnapshotPhoto(currentProfile.photoUrl.orEmpty()),
                        otherPid to compactSnapshotPhoto(otherProfile.photoUrl.orEmpty())
                    )
                    val unreadCounts = memberIds.associateWith { 0L }

                    val payload = mapOf(
                        "type" to Conversation.TYPE_DIRECT,
                        "title" to "",
                        "topic" to "",
                        "createdBy" to uid,
                        "members" to memberIds,
                        "participantNames" to participantNames,
                        "participantPhotos" to participantPhotos,
                        "lastMessageText" to "",
                        "lastMessageSenderId" to "",
                        "lastMessageSenderName" to "",
                        "lastMessageType" to "",
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "unreadCounts" to unreadCounts,
                        "pinnedBy" to emptyMap<String, Boolean>(),
                        "mutedBy" to emptyMap<String, Boolean>(),
                        "typingBy" to emptyMap<String, Timestamp>(),
                        "lastReadAt" to emptyMap<String, Timestamp>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    docRef.set(payload).await()
                }
                conversationId
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, docRef.path, auth)
                throw e
            }
        }
    }

    suspend fun createGroupConversation(
        title: String,
        topic: String,
        currentProfile: UserProfile,
        selectedMembers: List<UserProfile>
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val currentPid = currentProfile.userId.orEmpty()
            require(uid == currentPid) { "Authenticated user mismatch" }
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Group name is required." }

            val allProfiles = (listOf(currentProfile) + selectedMembers)
                .filter { !it.userId.isNullOrBlank() }
                .distinctBy { it.userId }
                .take(50)
            val memberIds = allProfiles.mapNotNull { it.userId }
            val participantNames = allProfiles.associate {
                it.userId.orEmpty() to it.displayName.orEmpty().ifBlank { "Member" }
            }
            val participantPhotos = allProfiles.associate {
                it.userId.orEmpty() to compactSnapshotPhoto(it.photoUrl.orEmpty())
            }
            val unreadCounts = memberIds.associateWith { 0L }
            val creatorName = currentProfile.displayName.orEmpty().ifBlank { "Member" }

            val docRef = db.collection(CHATS_COLLECTION).document()
            val payload = mapOf(
                "type" to Conversation.TYPE_GROUP,
                "title" to cleanTitle,
                "topic" to topic.trim().take(160),
                "createdBy" to uid,
                "members" to memberIds,
                "participantNames" to participantNames,
                "participantPhotos" to participantPhotos,
                "lastMessageText" to "$creatorName created \"$cleanTitle\"",
                "lastMessageSenderId" to uid,
                "lastMessageSenderName" to creatorName,
                "lastMessageType" to Message.TYPE_TEXT,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCounts" to unreadCounts,
                "pinnedBy" to emptyMap<String, Boolean>(),
                "mutedBy" to emptyMap<String, Boolean>(),
                "typingBy" to emptyMap<String, Timestamp>(),
                "lastReadAt" to emptyMap<String, Timestamp>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                docRef.set(payload).await()
                docRef.id
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, docRef.path, auth)
                throw e
            }
        }
    }

    suspend fun sendTextMessage(
        conversation: Conversation,
        senderProfile: UserProfile,
        text: String,
        replyTo: Message? = null,
        encryptedPayload: EncryptedPayload? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = text.trim().take(2000)
            require(trimmed.isNotEmpty()) { "Message cannot be empty." }
            val wireText = encryptedPayload?.ciphertextBase64 ?: trimmed
            val preview = if (encryptedPayload != null) "🔒 Encrypted message" else trimmed.take(300)
            sendMessageInternal(
                conversation = conversation,
                senderProfile = senderProfile,
                type = Message.TYPE_TEXT,
                text = wireText,
                previewText = preview,
                imageBase64 = null,
                replyTo = replyTo,
                pollQuestion = null,
                pollOptions = null,
                encryptedPayload = encryptedPayload
            )
        }
    }

    suspend fun sendImageMessage(
        conversation: Conversation,
        senderProfile: UserProfile,
        caption: String,
        imageBase64: String,
        replyTo: Message? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(imageBase64.isNotBlank() && imageBase64.length <= 80000) {
                "Image size exceeds allowed limit."
            }
            val cleanCaption = caption.trim().take(2000)
            val preview = if (cleanCaption.isNotBlank()) "📷 $cleanCaption".take(300) else "📷 Shared a photo"
            sendMessageInternal(
                conversation = conversation,
                senderProfile = senderProfile,
                type = Message.TYPE_IMAGE,
                text = cleanCaption,
                previewText = preview,
                imageBase64 = imageBase64,
                replyTo = replyTo,
                pollQuestion = null,
                pollOptions = null
            )
        }
    }

    suspend fun sendPollMessage(
        conversation: Conversation,
        senderProfile: UserProfile,
        question: String,
        options: List<String>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanQuestion = question.trim().take(200)
            val cleanOptions = options.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(6)
            require(cleanQuestion.isNotEmpty()) { "Poll question cannot be empty." }
            require(cleanOptions.size >= 2) { "Provide at least 2 poll options." }

            sendMessageInternal(
                conversation = conversation,
                senderProfile = senderProfile,
                type = Message.TYPE_POLL,
                text = cleanQuestion,
                previewText = "📊 Poll: $cleanQuestion".take(300),
                imageBase64 = null,
                replyTo = null,
                pollQuestion = cleanQuestion,
                pollOptions = cleanOptions
            )
        }
    }

    suspend fun sendVoiceMessage(
        conversation: Conversation,
        senderProfile: UserProfile,
        audioPayload: String,
        durationSec: Int,
        replyTo: Message? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = audioPayload.trim()
            val isRemoteUrl = trimmed.startsWith("https://", ignoreCase = true)
            val cleanUrl = if (isRemoteUrl && trimmed.length in 12..2000) trimmed else null
            val cleanBase64 = if (!isRemoteUrl && trimmed.length in 16..95000) trimmed else null
            require(cleanUrl != null || cleanBase64 != null) {
                "Valid voice message audio data is required."
            }
            val safeSec = durationSec.coerceIn(1, 180)
            val formatted = "%d:%02d".format(safeSec / 60, safeSec % 60)
            val preview = "🎤 Voice message ($formatted)"
            sendMessageInternal(
                conversation = conversation,
                senderProfile = senderProfile,
                type = Message.TYPE_AUDIO,
                text = cleanUrl ?: "Voice message ($formatted)",
                previewText = preview,
                imageBase64 = null,
                audioUrl = cleanUrl,
                audioBase64 = cleanBase64,
                audioDurationSec = safeSec,
                replyTo = replyTo,
                pollQuestion = null,
                pollOptions = null
            )
        }
    }

    suspend fun forwardMessage(
        targetConversation: Conversation,
        senderProfile: UserProfile,
        original: Message
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val originalText = original.text.orEmpty()
            when (original.type) {
                Message.TYPE_IMAGE -> {
                    val img = original.imageBase64?.takeIf { it.isNotBlank() }
                        ?: error("Photo unavailable to forward.")
                    val preview = if (originalText.isNotBlank()) "↪ 📷 $originalText".take(300) else "↪ 📷 Forwarded photo"
                    sendMessageInternal(
                        conversation = targetConversation,
                        senderProfile = senderProfile,
                        type = Message.TYPE_IMAGE,
                        text = originalText.take(2000),
                        previewText = preview,
                        imageBase64 = img,
                        isForwarded = true
                    )
                }
                Message.TYPE_AUDIO -> {
                    val remoteUrl = original.audioUrl?.trim()?.takeIf { it.startsWith("https://") && it.length >= 12 }
                    val legacyAudio = original.audioBase64?.takeIf { it.length >= 16 }
                    if (remoteUrl == null && legacyAudio == null) {
                        error("Voice note unavailable to forward.")
                    }
                    val safeSec = (original.audioDurationSec ?: 0).coerceIn(1, 180)
                    val formatted = "%d:%02d".format(safeSec / 60, safeSec % 60)
                    val label = remoteUrl ?: originalText.ifBlank { "Voice message ($formatted)" }
                    sendMessageInternal(
                        conversation = targetConversation,
                        senderProfile = senderProfile,
                        type = Message.TYPE_AUDIO,
                        text = label,
                        previewText = "↪ 🎤 Voice message ($formatted)".take(300),
                        imageBase64 = null,
                        audioUrl = remoteUrl,
                        audioBase64 = if (remoteUrl == null) legacyAudio else null,
                        audioDurationSec = safeSec,
                        isForwarded = true
                    )
                }
                Message.TYPE_POLL -> {
                    val q = original.pollQuestion ?: originalText
                    val opts = original.pollOptions.orEmpty()
                    if (opts.size >= 2) {
                        sendMessageInternal(
                            conversation = targetConversation,
                            senderProfile = senderProfile,
                            type = Message.TYPE_POLL,
                            text = q.take(200),
                            previewText = "↪ 📊 $q".take(300),
                            imageBase64 = null,
                            pollQuestion = q.take(200),
                            pollOptions = opts,
                            isForwarded = true
                        )
                    } else {
                        sendMessageInternal(
                            conversation = targetConversation,
                            senderProfile = senderProfile,
                            type = Message.TYPE_TEXT,
                            text = q.take(2000),
                            previewText = "↪ $q".take(300),
                            imageBase64 = null,
                            isForwarded = true
                        )
                    }
                }
                else -> {
                    val clean = originalText.trim().take(2000)
                    require(clean.isNotEmpty()) { "Nothing to forward." }
                    sendMessageInternal(
                        conversation = targetConversation,
                        senderProfile = senderProfile,
                        type = Message.TYPE_TEXT,
                        text = clean,
                        previewText = "↪ $clean".take(300),
                        imageBase64 = null,
                        isForwarded = true
                    )
                }
            }
        }
    }

    private suspend fun sendMessageInternal(
        conversation: Conversation,
        senderProfile: UserProfile,
        type: String,
        text: String,
        previewText: String,
        imageBase64: String?,
        audioUrl: String? = null,
        audioBase64: String? = null,
        audioDurationSec: Int? = null,
        isForwarded: Boolean = false,
        replyTo: Message? = null,
        pollQuestion: String? = null,
        pollOptions: List<String>? = null,
        encryptedPayload: EncryptedPayload? = null
    ) {
        val uid = requireUserId()
        val convId = conversation.id.orEmpty()
        require(convId.isNotBlank()) { "Conversation ID is required." }

        val convRef = db.collection(CHATS_COLLECTION).document(convId)
        val msgRef = convRef.collection(MESSAGES_SUBCOLLECTION).document()
        val memberIds = conversation.members.orEmpty()
        val senderName = senderProfile.displayName.orEmpty().take(60).ifBlank { "Member" }
        val senderPhoto = compactSnapshotPhoto(senderProfile.photoUrl.orEmpty())

        val messagePayload = mutableMapOf<String, Any>(
            "conversationId" to convId,
            "senderId" to uid,
            "senderName" to senderName,
            "senderPhotoUrl" to senderPhoto,
            "members" to memberIds,
            "type" to type,
            "text" to text,
            "reactions" to emptyMap<String, String>(),
            "isEdited" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (encryptedPayload != null) {
            messagePayload["isEncrypted"] = true
            messagePayload["e2eeVersion"] = encryptedPayload.e2eeVersion
            messagePayload["ephemeralPublicKey"] = encryptedPayload.ephemeralPublicKeyBase64.take(256)
            messagePayload["encryptionIv"] = encryptedPayload.ivBase64.take(64)
            messagePayload["senderIdentityKey"] = encryptedPayload.senderIdentityKeyBase64.take(256)
        }
        if (isForwarded) {
            messagePayload["isForwarded"] = true
        }
        if (!imageBase64.isNullOrBlank()) {
            messagePayload["imageBase64"] = imageBase64
        }
        if (!audioUrl.isNullOrBlank()) {
            messagePayload["audioUrl"] = audioUrl.take(2000)
            messagePayload["audioDurationSec"] = (audioDurationSec ?: 1).coerceIn(0, 180)
        }
        if (!audioBase64.isNullOrBlank()) {
            messagePayload["audioBase64"] = audioBase64
            messagePayload["audioDurationSec"] = (audioDurationSec ?: 1).coerceIn(0, 180)
        }
        val replyToId = replyTo?.id.orEmpty()
        if (replyTo != null && replyToId.isNotBlank()) {
            messagePayload["replyToMessageId"] = replyToId.take(128)
            messagePayload["replyToSenderName"] = replyTo.senderName.orEmpty().take(60)
            val replyText = replyTo.text.orEmpty()
            val replyPreview = when (replyTo.type) {
                Message.TYPE_IMAGE -> if (replyText.isNotBlank()) "📷 $replyText" else "📷 Photo"
                Message.TYPE_POLL -> "📊 ${replyTo.pollQuestion ?: replyText}"
                Message.TYPE_AUDIO -> {
                    val sec = (replyTo.audioDurationSec ?: 0).coerceAtLeast(1)
                    "🎤 Voice message (%d:%02d)".format(sec / 60, sec % 60)
                }
                else -> if (replyTo.isEncrypted == true) "🔒 Encrypted message" else replyText
            }.take(160)
            messagePayload["replyToPreview"] = replyPreview
        }
        if (!pollQuestion.isNullOrBlank() && !pollOptions.isNullOrEmpty()) {
            messagePayload["pollQuestion"] = pollQuestion
            messagePayload["pollOptions"] = pollOptions
            messagePayload["pollVotes"] = emptyMap<String, String>()
        }

        val convUpdatePayload = mutableMapOf<String, Any>(
            "lastMessageText" to previewText.take(300),
            "lastMessageSenderId" to uid,
            "lastMessageSenderName" to senderName,
            "lastMessageType" to type,
            "lastMessageAt" to FieldValue.serverTimestamp(),
            "unreadCounts.$uid" to 0L,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        memberIds
            .asSequence()
            .filter { it != uid && it.isNotBlank() }
            .forEach { peerId ->
                convUpdatePayload["unreadCounts.$peerId"] = FieldValue.increment(1L)
            }

        val dbCache = localDb
        if (dbCache != null) {
            val optimisticMsg = Message(
                id = msgRef.id,
                conversationId = convId,
                senderId = uid,
                senderName = senderName,
                senderPhotoUrl = senderPhoto,
                members = memberIds,
                type = type,
                text = text,
                imageBase64 = imageBase64,
                audioUrl = audioUrl,
                audioBase64 = audioBase64,
                audioDurationSec = audioDurationSec ?: 0,
                isForwarded = isForwarded,
                replyToMessageId = replyTo?.id,
                replyToSenderName = replyTo?.senderName,
                replyToPreview = replyTo?.text?.take(160),
                pollQuestion = pollQuestion,
                pollOptions = pollOptions ?: emptyList(),
                isEdited = false,
                isEncrypted = encryptedPayload != null,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            runCatching {
                dbCache.messageDao().insert(optimisticMsg.toEntity(CachedMessageEntity.SYNC_SENDING))
            }
        }

        try {
            db.runBatch { batch ->
                batch.set(msgRef, messagePayload)
                batch.update(convRef, convUpdatePayload)
            }.await()
            localDb?.messageDao()?.updateSyncStatus(msgRef.id, CachedMessageEntity.SYNC_SENT)
            PushNotificationDispatcher.dispatchMessagePushAsync(
                conversation = conversation,
                messageId = msgRef.id,
                senderId = uid,
                senderName = senderName,
                messageType = type,
                previewText = previewText,
                pollQuestion = pollQuestion,
                isEncrypted = encryptedPayload != null
            )
            if (conversation.typingBy?.containsKey(uid) == true) {
                runCatching {
                    convRef.update(
                        mapOf(
                            "typingBy.$uid" to FieldValue.delete(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        } catch (e: CancellationException) {
            localDb?.messageDao()?.updateSyncStatus(msgRef.id, CachedMessageEntity.SYNC_FAILED)
            throw e
        } catch (e: Exception) {
            localDb?.messageDao()?.updateSyncStatus(msgRef.id, CachedMessageEntity.SYNC_FAILED)
            handleFirestoreError(e, OperationType.WRITE, msgRef.path, auth)
            throw e
        }
    }

    suspend fun editMessage(
        conversationId: String,
        messageId: String,
        newText: String,
        encryptedPayload: EncryptedPayload? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            requireUserId()
            val trimmed = newText.trim().take(2000)
            require(trimmed.isNotEmpty()) { "Edited message cannot be empty." }
            val msgRef = db.collection(CHATS_COLLECTION)
                .document(conversationId)
                .collection(MESSAGES_SUBCOLLECTION)
                .document(messageId)
            val updates = mutableMapOf<String, Any>(
                "text" to (encryptedPayload?.ciphertextBase64 ?: trimmed),
                "isEdited" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (encryptedPayload != null) {
                updates["isEncrypted"] = true
                updates["e2eeVersion"] = encryptedPayload.e2eeVersion
                updates["ephemeralPublicKey"] = encryptedPayload.ephemeralPublicKeyBase64.take(256)
                updates["encryptionIv"] = encryptedPayload.ivBase64.take(64)
                updates["senderIdentityKey"] = encryptedPayload.senderIdentityKeyBase64.take(256)
            }
            try {
                msgRef.update(updates).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, msgRef.path, auth)
                throw e
            }
            Unit
        }
    }

    suspend fun deleteMessage(conversationId: String, messageId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            requireUserId()
            val msgRef = db.collection(CHATS_COLLECTION)
                .document(conversationId)
                .collection(MESSAGES_SUBCOLLECTION)
                .document(messageId)
            try {
                msgRef.delete().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, msgRef.path, auth)
                throw e
            }
            Unit
        }
    }

    suspend fun toggleReaction(
        conversationId: String,
        message: Message,
        emoji: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val msgId = message.id.orEmpty()
            require(msgId.isNotBlank()) { "Message ID is required." }
            val cleanEmoji = emoji.trim().take(16)
            require(cleanEmoji.isNotEmpty()) { "Reaction emoji cannot be empty." }

            val fieldValue: Any = if (message.reactions?.get(uid) == cleanEmoji) {
                FieldValue.delete()
            } else {
                cleanEmoji
            }
            val msgRef = db.collection(CHATS_COLLECTION)
                .document(conversationId)
                .collection(MESSAGES_SUBCOLLECTION)
                .document(msgId)
            try {
                msgRef.update(
                    mapOf(
                        "reactions.$uid" to fieldValue,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, msgRef.path, auth)
                throw e
            }
            Unit
        }
    }

    suspend fun votePoll(
        conversationId: String,
        message: Message,
        optionIndex: Int
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val msgId = message.id.orEmpty()
            require(msgId.isNotBlank()) { "Message ID is required." }
            val msgRef = db.collection(CHATS_COLLECTION)
                .document(conversationId)
                .collection(MESSAGES_SUBCOLLECTION)
                .document(msgId)
            try {
                msgRef.update(
                    mapOf(
                        "pollVotes.$uid" to optionIndex.toString(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, msgRef.path, auth)
                throw e
            }
            Unit
        }
    }

    suspend fun markConversationRead(
        conversation: Conversation,
        sendReadReceipt: Boolean = true
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val convId = conversation.id.orEmpty()
            if (convId.isBlank()) return@runCatching
            val hasUnread = (conversation.unreadCounts?.get(uid) ?: 0L) > 0L
            val lastMsgMillis = conversation.lastMessageAt?.toDate()?.time ?: 0L
            val myLastReadMillis = conversation.lastReadAt?.get(uid)?.toDate()?.time ?: 0L
            val lastSenderId = conversation.lastMessageSenderId.orEmpty()
            val needsReadReceiptStamp = sendReadReceipt &&
                lastSenderId.isNotBlank() &&
                lastSenderId != uid &&
                lastMsgMillis > myLastReadMillis

            if (!hasUnread && !needsReadReceiptStamp) return@runCatching

            val convRef = db.collection(CHATS_COLLECTION).document(convId)
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (hasUnread) {
                updates["unreadCounts.$uid"] = 0L
            }
            if (sendReadReceipt) {
                updates["lastReadAt.$uid"] = FieldValue.serverTimestamp()
            }
            try {
                convRef.update(updates).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, convRef.path, auth)
                throw e
            }
        }
    }

    suspend fun toggleMarkUnread(conversation: Conversation): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val convId = conversation.id.orEmpty()
            require(convId.isNotBlank()) { "Conversation ID is required." }
            val currentlyUnread = (conversation.unreadCounts?.get(uid) ?: 0L) > 0L
            val targetCount = if (currentlyUnread) 0L else 1L
            val convRef = db.collection(CHATS_COLLECTION).document(convId)
            try {
                convRef.update(
                    mapOf(
                        "unreadCounts.$uid" to targetCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                !currentlyUnread
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, convRef.path, auth)
                throw e
            }
        }
    }

    suspend fun togglePinConversation(conversation: Conversation): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val convId = conversation.id.orEmpty()
            require(convId.isNotBlank()) { "Conversation ID is required." }
            val nowPinned = !conversation.isPinnedBy(uid)
            val convRef = db.collection(CHATS_COLLECTION).document(convId)
            try {
                convRef.update(
                    mapOf(
                        "pinnedBy.$uid" to if (nowPinned) true else FieldValue.delete(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                nowPinned
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, convRef.path, auth)
                throw e
            }
        }
    }

    suspend fun toggleMuteConversation(conversation: Conversation): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val convId = conversation.id.orEmpty()
            require(convId.isNotBlank()) { "Conversation ID is required." }
            val nowMuted = !conversation.isMutedBy(uid)
            val convRef = db.collection(CHATS_COLLECTION).document(convId)
            try {
                convRef.update(
                    mapOf(
                        "mutedBy.$uid" to if (nowMuted) true else FieldValue.delete(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                nowMuted
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, convRef.path, auth)
                throw e
            }
        }
    }

    suspend fun setTypingStatus(conversationId: String, isTyping: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            require(conversationId.isNotBlank()) { "Conversation ID is required." }
            val convRef = db.collection(CHATS_COLLECTION).document(conversationId)
            val payload = mapOf<String, Any>(
                "typingBy.$uid" to if (isTyping) FieldValue.serverTimestamp() else FieldValue.delete(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                convRef.update(payload).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, convRef.path, auth)
                throw e
            }
            Unit
        }
    }

    suspend fun pinMessage(conversationId: String, message: Message?): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            requireUserId()
            val convRef = db.collection(CHATS_COLLECTION).document(conversationId)
            val msgText = message?.text.orEmpty()
            val preview = when (message?.type) {
                Message.TYPE_IMAGE -> if (msgText.isNotBlank()) "📷 $msgText" else "📷 Photo"
                Message.TYPE_POLL -> "📊 ${message.pollQuestion ?: msgText}"
                Message.TYPE_AUDIO -> {
                    val sec = (message.audioDurationSec ?: 0).coerceAtLeast(1)
                    "🎤 Voice message (%d:%02d)".format(sec / 60, sec % 60)
                }
                else -> if (message?.isEncrypted == true) "🔒 Encrypted message" else msgText
            }.take(200)
            val updates = if (message == null) {
                mapOf<String, Any>(
                    "pinnedMessageId" to "",
                    "pinnedMessagePreview" to "",
                    "pinnedMessageSenderName" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf<String, Any>(
                    "pinnedMessageId" to message.id.orEmpty().take(128),
                    "pinnedMessagePreview" to preview,
                    "pinnedMessageSenderName" to message.senderName.orEmpty().take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            try {
                convRef.update(updates).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, convRef.path, auth)
                throw e
            }
            Unit
        }
    }

    suspend fun updateGroupInfo(
        conversation: Conversation,
        newTitle: String,
        newTopic: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            requireUserId()
            require(conversation.type == Conversation.TYPE_GROUP) { "Only groups can be updated." }
            val convId = conversation.id.orEmpty()
            require(convId.isNotBlank()) { "Conversation ID is required." }
            val cleanTitle = newTitle.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Group title cannot be empty." }
            val convRef = db.collection(CHATS_COLLECTION).document(convId)
            try {
                convRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "topic" to newTopic.trim().take(160),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, convRef.path, auth)
                throw e
            }
            Unit
        }
    }

    suspend fun addGroupMembers(
        conversation: Conversation,
        newMembers: List<UserProfile>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            requireUserId()
            require(conversation.type == Conversation.TYPE_GROUP) { "Cannot add members to a direct chat." }
            val convId = conversation.id.orEmpty()
            require(convId.isNotBlank()) { "Conversation ID is required." }
            val currentMembers = conversation.members.orEmpty()
            val toAdd = newMembers.filter {
                val id = it.userId.orEmpty()
                id.isNotBlank() && id !in currentMembers
            }
            if (toAdd.isEmpty()) return@runCatching

            val updatedIds = (currentMembers + toAdd.mapNotNull { it.userId }).distinct().take(50)
            val updatedNames = conversation.participantNames.orEmpty().toMutableMap().apply {
                toAdd.forEach { put(it.userId.orEmpty(), it.displayName.orEmpty().ifBlank { "Member" }) }
            }
            val updatedPhotos = conversation.participantPhotos.orEmpty().toMutableMap().apply {
                toAdd.forEach { put(it.userId.orEmpty(), compactSnapshotPhoto(it.photoUrl.orEmpty())) }
            }
            val updatedUnread = conversation.unreadCounts.orEmpty().toMutableMap().apply {
                toAdd.forEach { putIfAbsent(it.userId.orEmpty(), 0L) }
            }

            val convRef = db.collection(CHATS_COLLECTION).document(convId)
            try {
                convRef.update(
                    mapOf(
                        "members" to updatedIds,
                        "participantNames" to updatedNames,
                        "participantPhotos" to updatedPhotos,
                        "unreadCounts" to updatedUnread,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                val msgSnapshot = convRef.collection(MESSAGES_SUBCOLLECTION)
                    .get()
                    .await()
                if (!msgSnapshot.isEmpty) {
                    msgSnapshot.documents.chunked(450).forEach { chunk ->
                        db.runBatch { batch ->
                            chunk.forEach { msgDoc ->
                                batch.update(
                                    msgDoc.reference,
                                    mapOf(
                                        "members" to updatedIds,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            }
                        }.await()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, convRef.path, auth)
                throw e
            }
        }
    }

    suspend fun leaveGroup(conversation: Conversation): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            require(conversation.type == Conversation.TYPE_GROUP) { "Cannot leave a direct chat." }
            val convId = conversation.id.orEmpty()
            require(convId.isNotBlank()) { "Conversation ID is required." }
            val updatedIds = conversation.members.orEmpty().filter { it != uid }
            val convRef = db.collection(CHATS_COLLECTION).document(convId)
            if (updatedIds.isEmpty()) {
                if (conversation.createdBy == uid) {
                    try {
                        convRef.delete().await()
                        return@runCatching
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        handleFirestoreError(e, OperationType.DELETE, convRef.path, auth)
                        throw e
                    }
                } else {
                    throw IllegalStateException("You are the last member in this group.")
                }
            }
            val updatedNames = conversation.participantNames.orEmpty().toMutableMap().apply { remove(uid) }
            val updatedPhotos = conversation.participantPhotos.orEmpty().toMutableMap().apply { remove(uid) }
            val updatedUnread = conversation.unreadCounts.orEmpty().toMutableMap().apply { remove(uid) }

            try {
                convRef.update(
                    mapOf(
                        "members" to updatedIds,
                        "participantNames" to updatedNames,
                        "participantPhotos" to updatedPhotos,
                        "unreadCounts" to updatedUnread,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, convRef.path, auth)
                throw e
            }
        }
    }

    suspend fun deleteConversation(conversation: Conversation): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val convId = conversation.id.orEmpty()
            require(convId.isNotBlank()) { "Conversation ID is required." }
            val isCreator = conversation.createdBy == uid
            val isDirectParticipant = conversation.type != Conversation.TYPE_GROUP && uid in conversation.members.orEmpty()
            require(isCreator || isDirectParticipant) {
                "Only the conversation creator or direct chat participant can delete this thread."
            }
            val convRef = db.collection(CHATS_COLLECTION).document(convId)
            try {
                convRef.delete().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, convRef.path, auth)
                throw e
            }
            Unit
        }
    }

    /**
     * Deletes a direct chat or creator-owned channel, or leaves a group channel owned by someone else.
     * Returns true if the conversation was deleted, or false if the user left the group channel.
     */
    suspend fun removeOrDeleteConversation(conversation: Conversation): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            require(!conversation.id.isNullOrBlank()) { "Conversation ID is required." }
            if (conversation.type == Conversation.TYPE_GROUP && conversation.createdBy != uid) {
                leaveGroup(conversation).getOrThrow()
                false
            } else {
                deleteConversation(conversation).getOrThrow()
                true
            }
        }
    }

    private fun compactSnapshotPhoto(photoUrl: String): String =
        photoUrl.takeIf { it.length <= 500 }.orEmpty()

    companion object {
        const val USERS_COLLECTION = "users"
        const val CHATS_COLLECTION = "chats"
        const val MESSAGES_SUBCOLLECTION = "messages"
        private const val MAX_PROFILE_PHOTO_LENGTH = 60_000
        private val deliveryAckScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val acknowledgedDeliveryKeys = ConcurrentHashMap.newKeySet<String>()
    }
}
