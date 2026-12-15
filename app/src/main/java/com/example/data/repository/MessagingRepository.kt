package com.example.data.repository

import android.util.Log
import com.example.crypto.EncryptedPayload
import com.example.data.local.LocalModelMappers.toDomainModel
import com.example.data.local.LocalModelMappers.toEntity
import com.example.data.local.UniversDatabase
import com.example.data.model.Conversation
import com.example.data.model.Message
import com.example.data.model.PrivateUser
import com.example.data.model.UserProfile
import com.example.data.model.buildDirectConversationId
import com.example.data.model.toMillisSafe
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.notifications.PushNotificationDispatcher
import com.example.ui.auth.AuthProfilePrefill
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

class MessagingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val localDb: UniversDatabase? = null
) {

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in.")
    }

    private fun userDocRef(uid: String) =
        db.collection(USERS_COLLECTION).document(uid)

    private fun privateSettingsRef(uid: String) =
        userDocRef(uid).collection(PRIVATE_SUBCOLLECTION).document(SETTINGS_DOC_ID)

    suspend fun syncCurrentUserProfile(
        firebaseUser: FirebaseUser,
        e2eePublicKey: String? = null,
        pendingName: String? = null,
        pendingPhone: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            require(uid == firebaseUser.uid) { "Authenticated UID mismatch" }

            val resolvedPendingName = pendingName?.trim()?.takeIf { it.isNotBlank() }
                ?: AuthProfilePrefill.pendingDisplayName?.trim()?.takeIf { it.isNotBlank() }
            val pendingPhoto = AuthProfilePrefill.pendingPhotoUrl?.trim()?.takeIf { it.isNotBlank() }
            val resolvedPendingPhone = pendingPhone?.trim()?.takeIf { it.isNotBlank() }
                ?: AuthProfilePrefill.pendingPhoneNumber?.trim()?.takeIf { it.isNotBlank() }
            AuthProfilePrefill.pendingDisplayName = null
            AuthProfilePrefill.pendingPhotoUrl = null
            AuthProfilePrefill.pendingPhoneNumber = null

            val email = firebaseUser.email?.takeIf { it.isNotBlank() }
                ?: resolvedPendingPhone
                ?: firebaseUser.phoneNumber?.takeIf { it.isNotBlank() }
                ?: "${uid}@universchat.local"
            val cleanE2eeKey = e2eePublicKey?.trim()?.take(256)?.takeIf { it.isNotBlank() }

            val userRef = userDocRef(uid)
            val privateRef = privateSettingsRef(uid)

            try {
                val userSnap = userRef.get().await()
                val privateSnap = privateRef.get().await()

                val hasCanonicalSchema = userSnap.exists() &&
                    userSnap.getString("userId") == uid &&
                    userSnap.getString("displayName") != null &&
                    (userSnap.getString("handle")?.length ?: 0) >= 2 &&
                    userSnap.getTimestamp("createdAt") != null

                if (!hasCanonicalSchema) {
                    val existingName = userSnap.getString("displayName")?.trim()?.takeIf { it.isNotBlank() }
                    val rawName = existingName
                        ?: resolvedPendingName
                        ?: firebaseUser.displayName?.trim()?.takeIf { it.isNotBlank() }
                        ?: ""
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

                    val existingReadReceipts = privateSnap.getBoolean("readReceiptsEnabled") ?: true
                    val existingNotifications = privateSnap.getBoolean("notificationsEnabled") ?: true
                    val existingBlocked = (privateSnap.get("blockedUserIds") as? List<*>)
                        ?.filterIsInstance<String>()?.take(100) ?: emptyList()
                    val existingContactHashes = (privateSnap.get("contactHashes") as? List<*>)
                        ?.filterIsInstance<String>()?.take(500) ?: emptyList()
                    val existingFcmTokens = (privateSnap.get("fcmTokens") as? List<*>)
                        ?.filterIsInstance<String>()?.take(20) ?: emptyList()

                    val existingCreatedAt = userSnap.getTimestamp("createdAt")
                    val resolvedE2eeKey = cleanE2eeKey
                        ?: userSnap.getString("e2eeIdentityKey")?.takeIf { it.isNotBlank() }

                    val publicPayload = mutableMapOf<String, Any>(
                        "userId" to uid,
                        "displayName" to displayName,
                        "handle" to sanitizedHandle,
                        "bio" to existingBio.take(160),
                        "photoUrl" to photoUrl,
                        "statusVibe" to existingVibe.take(60),
                        "isOnline" to true,
                        "isDiscoverable" to existingDiscoverable,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "createdAt" to (existingCreatedAt ?: FieldValue.serverTimestamp()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (!resolvedE2eeKey.isNullOrBlank()) {
                        publicPayload["e2eeIdentityKey"] = resolvedE2eeKey.take(256)
                    }

                    val privatePayload = mapOf<String, Any>(
                        "userId" to uid,
                        "email" to email.take(320),
                        "readReceiptsEnabled" to existingReadReceipts,
                        "notificationsEnabled" to existingNotifications,
                        "blockedUserIds" to existingBlocked,
                        "contactHashes" to existingContactHashes,
                        "fcmTokens" to existingFcmTokens,
                        "createdAt" to (existingCreatedAt ?: FieldValue.serverTimestamp()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )

                    userRef.set(publicPayload).await()
                    privateRef.set(privatePayload, SetOptions.merge()).await()
                } else {
                    val updates = mutableMapOf<String, Any>(
                        "isOnline" to true,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    val currentDisplayName = userSnap.getString("displayName").orEmpty()
                    if (currentDisplayName.isBlank() && !resolvedPendingName.isNullOrBlank()) {
                        updates["displayName"] = resolvedPendingName.take(60)
                    }
                    val existingPhoto = userSnap.getString("photoUrl").orEmpty()
                    val fallbackPhoto = (pendingPhoto ?: firebaseUser.photoUrl?.toString().orEmpty()).take(MAX_PROFILE_PHOTO_LENGTH)
                    if (existingPhoto.isBlank() && fallbackPhoto.isNotBlank()) {
                        updates["photoUrl"] = fallbackPhoto
                    }
                    if (!cleanE2eeKey.isNullOrBlank() && userSnap.getString("e2eeIdentityKey") != cleanE2eeKey) {
                        updates["e2eeIdentityKey"] = cleanE2eeKey
                    }
                    userRef.update(updates).await()

                    if (!privateSnap.exists()) {
                        privateRef.set(
                            mapOf(
                                "userId" to uid,
                                "email" to email.take(320),
                                "readReceiptsEnabled" to true,
                                "notificationsEnabled" to true,
                                "blockedUserIds" to emptyList<String>(),
                                "contactHashes" to emptyList<String>(),
                                "fcmTokens" to emptyList<String>(),
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    } else {
                        privateRef.update(
                            mapOf(
                                "email" to email.take(320),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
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

    fun observeUserProfile(userId: String): Flow<UserProfile?> = callbackFlow {
        val sessionUid = auth.currentUser?.uid
        if (userId.isBlank() || sessionUid.isNullOrBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val docRef = userDocRef(userId)
        val registration = docRef.addSnapshotListener(MetadataChanges.EXCLUDE) { snapshot, error ->
            if (error != null) {
                val activeUid = auth.currentUser?.uid
                if (activeUid == null && error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    Log.d(TAG, "Closing user profile listener after sign-out for $userId")
                    close()
                    return@addSnapshotListener
                }
                if (activeUid != null) {
                    handleFirestoreError(error, OperationType.GET, docRef.path, auth)
                }
                close(error)
                return@addSnapshotListener
            }
            val profile = if (snapshot != null && snapshot.exists()) {
                snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
            trySend(profile)
        }
        val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            if (firebaseAuth.currentUser?.uid != sessionUid) {
                registration.remove()
                close()
            }
        }
        auth.addAuthStateListener(authListener)
        awaitClose {
            auth.removeAuthStateListener(authListener)
            registration.remove()
        }
    }.flowOn(Dispatchers.IO)

    fun observePrivateUser(userId: String): Flow<PrivateUser?> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (userId.isBlank() || uid.isNullOrBlank() || uid != userId) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val docRef = privateSettingsRef(userId)
        val registration = docRef.addSnapshotListener(MetadataChanges.EXCLUDE) { snapshot, error ->
            if (error != null) {
                val activeUid = auth.currentUser?.uid
                if (activeUid != uid && error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    Log.d(TAG, "Closing private settings listener after sign-out for $uid")
                    close()
                    return@addSnapshotListener
                }
                if (activeUid == uid) {
                    handleFirestoreError(error, OperationType.GET, docRef.path, auth)
                }
                close(error)
                return@addSnapshotListener
            }
            val priv = if (snapshot != null && snapshot.exists()) {
                snapshot.toObject(PrivateUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
            trySend(priv)
        }
        val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            if (firebaseAuth.currentUser?.uid != uid) {
                registration.remove()
                close()
            }
        }
        auth.addAuthStateListener(authListener)
        awaitClose {
            auth.removeAuthStateListener(authListener)
            registration.remove()
        }
    }.flowOn(Dispatchers.IO)

    fun observeConversations(userId: String): Flow<List<Conversation>> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || (userId.isNotBlank() && uid != userId)) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val hasRemoteEmitted = AtomicBoolean(false)
        var cacheWriteJob: Job? = null
        if (localDb != null) {
            launch(Dispatchers.IO) {
                try {
                    val cached = localDb.conversationDao().observeConversations().first()
                    if (!hasRemoteEmitted.get() && cached.isNotEmpty()) {
                        trySend(cached.map { it.toDomainModel(uid) })
                    }
                } catch (_: Throwable) {
                }
            }
        }
        val query = db.collection(CHATS_COLLECTION)
            .whereArrayContains("members", uid)

        val registration = query.addSnapshotListener(MetadataChanges.EXCLUDE) { snapshot, error ->
            if (error != null) {
                val activeUid = auth.currentUser?.uid
                if (activeUid != uid) {
                    if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        Log.d(TAG, "Ignoring $CHATS_COLLECTION listener PERMISSION_DENIED after sign-out for $uid")
                    }
                    close()
                    return@addSnapshotListener
                }
                if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    Log.e(
                        TAG,
                        "PERMISSION_DENIED on collection path: $CHATS_COLLECTION for currentUid: $uid",
                        error
                    )
                }
                handleFirestoreError(error, OperationType.LIST, CHATS_COLLECTION, auth)
                close(error)
                return@addSnapshotListener
            }

            hasRemoteEmitted.set(true)
            val photoPool = HashMap<String, String>()
            val parsedConversations = snapshot?.documents.orEmpty().mapNotNull { doc ->
                val raw = runCatching {
                    doc.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.getOrNull() ?: return@mapNotNull null
                if (raw.id.isNullOrBlank()) return@mapNotNull null
                compactConversationForList(raw, uid, photoPool)
            }
            val conversations = parsedConversations.sortedWith(
                compareByDescending<Conversation> { it.isPinnedBy(uid) }
                    .thenByDescending {
                        (it.lastMessageAt ?: it.updatedAt ?: it.createdAt)?.toMillisSafe() ?: 0L
                    }
            )

            if (localDb != null) {
                cacheWriteJob?.cancel()
                val snapshotToCache = conversations.take(MAX_CACHED_CONVERSATIONS)
                cacheWriteJob = launch(Dispatchers.IO) {
                    try {
                        localDb.conversationDao().replaceTopConversations(
                            conversations = snapshotToCache.map { it.toEntity(uid) },
                            keepLimit = MAX_CACHED_CONVERSATIONS
                        )
                    } catch (_: Throwable) {
                    }
                }
            }
            trySend(conversations)
        }
        val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            if (firebaseAuth.currentUser?.uid != uid) {
                registration.remove()
                close()
            }
        }
        auth.addAuthStateListener(authListener)
        awaitClose {
            cacheWriteJob?.cancel()
            auth.removeAuthStateListener(authListener)
            registration.remove()
        }
    }.flowOn(Dispatchers.IO)

    private fun compactConversationForList(
        conv: Conversation,
        currentUserId: String,
        photoPool: MutableMap<String, String>
    ): Conversation {
        val photos = conv.participantPhotos
        if (photos.isNullOrEmpty()) return conv
        if (conv.type == Conversation.TYPE_GROUP) {
            return conv.copy(participantPhotos = emptyMap())
        }
        val compacted = LinkedHashMap<String, String>(photos.size)
        for ((memberId, rawPhoto) in photos) {
            if (memberId == currentUserId || rawPhoto.isBlank()) continue
            val pooled = photoPool.getOrPut(rawPhoto) { rawPhoto }
            compacted[memberId] = pooled
        }
        return if (compacted.size == photos.size && photos.keys.none { it == currentUserId }) {
            conv.copy(participantPhotos = compacted)
        } else {
            conv.copy(participantPhotos = compacted)
        }
    }

    suspend fun fetchUsersByIds(userIds: List<String>): Map<String, UserProfile> = withContext(Dispatchers.IO) {
        if (auth.currentUser == null) return@withContext emptyMap()
        val cleanIds = userIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return@withContext emptyMap()

        val semaphore = Semaphore(MAX_CONCURRENT_USER_FETCHES)
        coroutineScope {
            cleanIds.map { uid ->
                async {
                    semaphore.withPermit {
                        try {
                            val snap = userDocRef(uid).get().await()
                            if (snap.exists()) {
                                snap.toObject(UserProfile::class.java)?.let { profile ->
                                    (profile.userId ?: uid) to profile
                                }
                            } else null
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Throwable) {
                            null
                        }
                    }
                }
            }.awaitAll().filterNotNull().toMap()
        }
    }

    suspend fun lookupUserByPhone(rawPhone: String): Result<UserProfile?> = withContext(Dispatchers.IO) {
        runCatching {
            requireUserId()
            val digits = rawPhone.filter { it.isDigit() }
            if (digits.length < 7) return@runCatching null
            val targetUid = "p$digits"
            val snap = userDocRef(targetUid).get().await()
            if (!snap.exists()) {
                null
            } else {
                snap.toObject(UserProfile::class.java)
            }
        }
    }

    suspend fun syncContactHashes(hashes: List<String>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val cleanHashes = hashes.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(500)
            val privateRef = privateSettingsRef(uid)
            try {
                privateRef.set(
                    mapOf(
                        "userId" to uid,
                        "contactHashes" to cleanHashes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, privateRef.path, auth)
                throw e
            }
            Unit
        }
    }

    suspend fun updateProfile(
        displayName: String,
        handle: String,
        bio: String,
        statusVibe: String,
        isOnline: Boolean,
        isDiscoverable: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(60)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty." }
            val cleanHandle = handle.trim().lowercase()
                .replace(Regex("[^a-z0-9_]"), "")
                .ifBlank {
                    cleanName.lowercase()
                        .replace(Regex("[^a-z0-9_]"), "")
                        .ifBlank { "user_${uid.take(6)}" }
                }
                .let { if (it.length < 2) "u_${uid.take(6)}" else it }
                .take(32)
            val userRef = userDocRef(uid)
            try {
                userRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "handle" to cleanHandle,
                        "bio" to bio.trim().take(160),
                        "statusVibe" to statusVibe.trim().take(60).ifBlank { "Available" },
                        "isOnline" to isOnline,
                        "isDiscoverable" to isDiscoverable,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, userRef.path, auth)
                throw e
            }
            Unit
        }
    }

    suspend fun updateProfilePhoto(photoDataUri: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            require(photoDataUri.length <= MAX_PROFILE_PHOTO_LENGTH) { "Profile photo is too large." }
            val userRef = userDocRef(uid)
            try {
                userRef.update(
                    mapOf(
                        "photoUrl" to photoDataUri,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, userRef.path, auth)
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
            val privateRef = privateSettingsRef(uid)
            try {
                privateRef.set(
                    mapOf(
                        "userId" to uid,
                        "readReceiptsEnabled" to readReceiptsEnabled,
                        "notificationsEnabled" to notificationsEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, privateRef.path, auth)
                throw e
            }
            Unit
        }
    }

    suspend fun setUserBlocked(targetUserId: String, blocked: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val cleanTarget = targetUserId.trim()
            require(cleanTarget.isNotBlank() && cleanTarget != uid) { "Invalid user to block." }
            val privateRef = privateSettingsRef(uid)
            val op = if (blocked) FieldValue.arrayUnion(cleanTarget) else FieldValue.arrayRemove(cleanTarget)
            try {
                privateRef.set(
                    mapOf(
                        "userId" to uid,
                        "blockedUserIds" to op,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, privateRef.path, auth)
                throw e
            }
            Unit
        }
    }

    suspend fun setOnlinePresence(isOnline: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val userRef = userDocRef(uid)
            try {
                val snap = userRef.get().await()
                if (!snap.exists()) {
                    return@runCatching
                }
                userRef.update(
                    mapOf(
                        "isOnline" to isOnline,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseFirestoreException) {
                if (e.code != FirebaseFirestoreException.Code.NOT_FOUND) {
                    handleFirestoreError(e, OperationType.UPDATE, userRef.path, auth)
                    throw e
                }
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
            val otherId = otherProfile.userId?.trim().orEmpty().ifBlank { uid }
            val convId = buildDirectConversationId(uid, otherId)
            val docRef = db.collection(CHATS_COLLECTION).document(convId)

            val existing = try {
                docRef.get().await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) null else throw e
            }
            if (existing != null && existing.exists()) {
                return@runCatching convId
            }

            val members = listOf(uid, otherId).distinct()
            val myName = currentProfile.displayName.orEmpty().trim().take(60).ifBlank { "You" }
            val peerName = otherProfile.displayName.orEmpty().trim().take(60).ifBlank { "Member" }
            val names = mutableMapOf(uid to myName).apply {
                if (otherId != uid) put(otherId, peerName)
            }
            val photos = mutableMapOf<String, String>().apply {
                currentProfile.photoUrl?.takeIf { it.isNotBlank() && it.length <= MAX_PROFILE_PHOTO_LENGTH }?.let { put(uid, it) }
                if (otherId != uid) {
                    otherProfile.photoUrl?.takeIf { it.isNotBlank() && it.length <= MAX_PROFILE_PHOTO_LENGTH }?.let { put(otherId, it) }
                }
            }
            val unreadCounts = members.associateWith { 0L }

            val payload = mapOf(
                "type" to Conversation.TYPE_DIRECT,
                "title" to "",
                "topic" to "",
                "createdBy" to uid,
                "members" to members,
                "participantNames" to names,
                "participantPhotos" to photos,
                "lastMessageText" to "",
                "lastMessageSenderId" to "",
                "lastMessageSenderName" to "",
                "lastMessageType" to "",
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCounts" to unreadCounts,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                docRef.set(payload).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, docRef.path, auth)
                throw e
            }
            convId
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
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Group title is required." }

            val distinctPeers = selectedMembers
                .filter { !it.userId.isNullOrBlank() && it.userId != uid }
                .distinctBy { it.userId }
                .take(49)

            val members = (listOf(uid) + distinctPeers.mapNotNull { it.userId }).distinct()
            val names = mutableMapOf(uid to currentProfile.displayName.orEmpty().trim().take(60).ifBlank { "Member" })
            val photos = mutableMapOf<String, String>()
            currentProfile.photoUrl?.takeIf { it.isNotBlank() && it.length <= MAX_PROFILE_PHOTO_LENGTH }?.let { photos[uid] = it }

            distinctPeers.forEach { member ->
                val mid = member.userId.orEmpty()
                names[mid] = member.displayName.orEmpty().trim().take(60).ifBlank { "Member" }
                member.photoUrl?.takeIf { it.isNotBlank() && it.length <= MAX_PROFILE_PHOTO_LENGTH }?.let { photos[mid] = it }
            }

            val docRef = db.collection(CHATS_COLLECTION).document()
            val payload = mapOf(
                "type" to Conversation.TYPE_GROUP,
                "title" to cleanTitle,
                "topic" to topic.trim().take(160),
                "createdBy" to uid,
                "members" to members,
                "participantNames" to names,
                "participantPhotos" to photos,
                "lastMessageText" to "",
                "lastMessageSenderId" to "",
                "lastMessageSenderName" to "",
                "lastMessageType" to "",
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCounts" to members.associateWith { 0L },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                docRef.set(payload).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, docRef.path, auth)
                throw e
            }
            docRef.id
        }
    }

    fun observeConversation(conversationId: String): Flow<Conversation?> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || conversationId.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val docRef = db.collection(CHATS_COLLECTION).document(conversationId)
        var cacheWriteJob: Job? = null
        val registration = docRef.addSnapshotListener(MetadataChanges.EXCLUDE) { snapshot, error ->
            if (error != null) {
                val activeUid = auth.currentUser?.uid
                if (activeUid != uid && error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    Log.d(TAG, "Closing conversation listener after sign-out for $conversationId")
                    close()
                    return@addSnapshotListener
                }
                if (activeUid == uid) {
                    handleFirestoreError(error, OperationType.GET, docRef.path, auth)
                }
                close(error)
                return@addSnapshotListener
            }
            val conv = if (snapshot != null && snapshot.exists()) {
                runCatching {
                    snapshot.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.getOrNull()
            } else {
                null
            }
            if (conv != null && localDb != null) {
                cacheWriteJob?.cancel()
                cacheWriteJob = launch(Dispatchers.IO) {
                    try {
                        localDb.conversationDao().insert(conv.toEntity(uid))
                    } catch (_: Throwable) {
                    }
                }
            }
            trySend(conv)
        }
        val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            if (firebaseAuth.currentUser?.uid != uid) {
                registration.remove()
                close()
            }
        }
        auth.addAuthStateListener(authListener)
        awaitClose {
            cacheWriteJob?.cancel()
            auth.removeAuthStateListener(authListener)
            registration.remove()
        }
    }.flowOn(Dispatchers.IO)

    fun observePagedMessages(
        conversationId: String,
        currentUserId: String,
        limit: Int = 30
    ): Flow<List<Message>> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || conversationId.isBlank() || (currentUserId.isNotBlank() && uid != currentUserId)) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val safeLimit = limit.coerceIn(1, 300)
        val hasRemoteEmitted = AtomicBoolean(false)
        var cacheWriteJob: Job? = null
        if (localDb != null) {
            launch(Dispatchers.IO) {
                try {
                    val cached = localDb.messageDao().observePagedMessages(conversationId, safeLimit).first()
                    if (!hasRemoteEmitted.get() && cached.isNotEmpty()) {
                        trySend(cached.map { it.toDomainModel() }.sortedBy { it.createdAt?.toMillisSafe() ?: 0L })
                    }
                } catch (_: Throwable) {
                }
            }
        }
        val msgCol = db.collection(CHATS_COLLECTION)
            .document(conversationId)
            .collection(MESSAGES_SUBCOLLECTION)
        val query = msgCol
            .whereArrayContains("members", uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(safeLimit.toLong())

        val registration = query.addSnapshotListener(MetadataChanges.EXCLUDE) { snapshot, error ->
            if (error != null) {
                val activeUid = auth.currentUser?.uid
                if (activeUid != uid && error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    Log.d(TAG, "Closing messages listener after sign-out for $conversationId")
                    close()
                    return@addSnapshotListener
                }
                if (activeUid == uid) {
                    handleFirestoreError(error, OperationType.LIST, msgCol.path, auth)
                }
                close(error)
                return@addSnapshotListener
            }

            hasRemoteEmitted.set(true)
            val messages = snapshot
                ?.documents.orEmpty()
                .mapNotNull { doc ->
                    runCatching {
                        doc.toObject(Message::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }.getOrNull()
                }
                .filter { !it.id.isNullOrBlank() }
                .sortedBy { (it.createdAt ?: it.updatedAt)?.toMillisSafe() ?: 0L }

            if (localDb != null) {
                cacheWriteJob?.cancel()
                cacheWriteJob = launch(Dispatchers.IO) {
                    try {
                        localDb.messageDao().upsertAndPrune(
                            conversationId = conversationId,
                            messages = messages.map { it.toEntity() },
                            keepLimit = MAX_CACHED_MESSAGES_PER_CHAT
                        )
                    } catch (_: Throwable) {
                    }
                }
            }
            trySend(messages)
        }
        val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            if (firebaseAuth.currentUser?.uid != uid) {
                registration.remove()
                close()
            }
        }
        auth.addAuthStateListener(authListener)
        awaitClose {
            cacheWriteJob?.cancel()
            auth.removeAuthStateListener(authListener)
            registration.remove()
        }
    }.flowOn(Dispatchers.IO)

    fun observeMessages(conversationId: String, currentUserId: String): Flow<List<Message>> =
        observePagedMessages(conversationId, currentUserId, limit = 50)

    suspend fun setTypingStatus(conversationId: String, isTyping: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            if (conversationId.isBlank()) return@runCatching
            val docRef = db.collection(CHATS_COLLECTION).document(conversationId)
            try {
                docRef.update(
                    mapOf(
                        "typingBy.$uid" to if (isTyping) FieldValue.serverTimestamp() else FieldValue.delete(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseFirestoreException) {
                if (e.code != FirebaseFirestoreException.Code.NOT_FOUND) {
                    handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
                    throw e
                }
            }
            Unit
        }
    }

    suspend fun sendTextMessage(
        conversation: Conversation,
        senderProfile: UserProfile,
        text: String,
        replyTo: Message? = null,
        encryptedPayload: EncryptedPayload? = null
    ): Result<Unit> = sendMessageInternal(
        conversation = conversation,
        senderProfile = senderProfile,
        type = Message.TYPE_TEXT,
        text = text.trim().take(4000),
        previewText = if (encryptedPayload != null) "🔒 Encrypted message" else text.trim().take(300),
        replyTo = replyTo,
        encryptedPayload = encryptedPayload
    )

    suspend fun sendImageMessage(
        conversation: Conversation,
        senderProfile: UserProfile,
        caption: String,
        imageBase64: String,
        replyTo: Message? = null
    ): Result<Unit> {
        if (imageBase64.length > MAX_MESSAGE_IMAGE_LENGTH) {
            return Result.failure(IllegalArgumentException("Image attachment is too large."))
        }
        return sendMessageInternal(
            conversation = conversation,
            senderProfile = senderProfile,
            type = Message.TYPE_IMAGE,
            text = caption.trim().take(4000),
            previewText = caption.trim().ifBlank { "📷 Photo" }.take(300),
            imageBase64 = imageBase64,
            replyTo = replyTo
        )
    }

    suspend fun sendPollMessage(
        conversation: Conversation,
        senderProfile: UserProfile,
        question: String,
        options: List<String>
    ): Result<Unit> {
        val cleanQuestion = question.trim().take(200)
        val cleanOptions = options.map { it.trim() }.filter { it.isNotBlank() }.take(6)
        if (cleanQuestion.isEmpty() || cleanOptions.size < 2) {
            return Result.failure(IllegalArgumentException("Poll needs a question and at least 2 options."))
        }
        return sendMessageInternal(
            conversation = conversation,
            senderProfile = senderProfile,
            type = Message.TYPE_POLL,
            text = cleanQuestion,
            previewText = "📊 $cleanQuestion".take(300),
            pollQuestion = cleanQuestion,
            pollOptions = cleanOptions
        )
    }

    suspend fun sendVoiceMessage(
        conversation: Conversation,
        senderProfile: UserProfile,
        audioPayload: String,
        durationSec: Int,
        replyTo: Message? = null
    ): Result<Unit> {
        val trimmed = audioPayload.trim()
        val isUrl = trimmed.startsWith("https://")
        if (isUrl && trimmed.length !in 12..MAX_VOICE_URL_LENGTH) {
            return Result.failure(IllegalArgumentException("Invalid voice message URL."))
        }
        if (!isUrl && trimmed.length !in 16..MAX_VOICE_BASE64_LENGTH) {
            return Result.failure(IllegalArgumentException("Voice recording is invalid or too large."))
        }
        return sendMessageInternal(
            conversation = conversation,
            senderProfile = senderProfile,
            type = Message.TYPE_AUDIO,
            text = "",
            previewText = "🎤 Voice message (${durationSec.coerceIn(0, 180)}s)",
            audioUrl = if (isUrl) trimmed else null,
            audioBase64 = if (!isUrl) trimmed else null,
            audioDurationSec = durationSec.coerceIn(0, 180),
            replyTo = replyTo
        )
    }

    suspend fun forwardMessage(
        targetConversation: Conversation,
        senderProfile: UserProfile,
        original: Message
    ): Result<Unit> {
        val type = original.type ?: Message.TYPE_TEXT
        val text = original.text.orEmpty().take(4000)
        val preview = when (type) {
            Message.TYPE_IMAGE -> text.ifBlank { "📷 Photo" }
            Message.TYPE_AUDIO -> "🎤 Voice message"
            Message.TYPE_POLL -> "📊 ${original.pollQuestion.orEmpty()}"
            else -> text.ifBlank { "Forwarded message" }
        }.take(300)
        return sendMessageInternal(
            conversation = targetConversation,
            senderProfile = senderProfile,
            type = type,
            text = text,
            previewText = preview,
            imageBase64 = original.imageBase64?.take(MAX_MESSAGE_IMAGE_LENGTH),
            audioUrl = original.audioUrl?.take(MAX_VOICE_URL_LENGTH),
            audioBase64 = original.audioBase64?.take(MAX_VOICE_BASE64_LENGTH),
            audioDurationSec = original.audioDurationSec,
            pollQuestion = original.pollQuestion?.take(200),
            pollOptions = original.pollOptions?.take(6),
            isForwarded = true
        )
    }

    private suspend fun sendMessageInternal(
        conversation: Conversation,
        senderProfile: UserProfile,
        type: String,
        text: String,
        previewText: String,
        imageBase64: String? = null,
        audioUrl: String? = null,
        audioBase64: String? = null,
        audioDurationSec: Int? = null,
        pollQuestion: String? = null,
        pollOptions: List<String>? = null,
        isForwarded: Boolean = false,
        replyTo: Message? = null,
        encryptedPayload: EncryptedPayload? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val convId = conversation.id.orEmpty().trim()
            require(convId.isNotBlank()) { "Invalid conversation." }

            val convRef = db.collection(CHATS_COLLECTION).document(convId)
            val members = conversation.members.orEmpty().ifEmpty { listOf(uid) }.distinct()
            val senderName = senderProfile.displayName.orEmpty().trim().take(60).ifBlank { "Member" }
            val msgRef = convRef.collection(MESSAGES_SUBCOLLECTION).document()

            val msgPayload = mutableMapOf<String, Any>(
                "conversationId" to convId,
                "senderId" to uid,
                "senderName" to senderName,
                "members" to members,
                "type" to type,
                "text" to if (encryptedPayload != null) encryptedPayload.ciphertextBase64.take(4000) else text,
                "isEdited" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            senderProfile.photoUrl?.takeIf { it.isNotBlank() && it.length <= 500 }?.let {
                msgPayload["senderPhotoUrl"] = it
            }
            if (!imageBase64.isNullOrBlank()) msgPayload["imageBase64"] = imageBase64
            if (!audioUrl.isNullOrBlank()) msgPayload["audioUrl"] = audioUrl
            if (!audioBase64.isNullOrBlank()) msgPayload["audioBase64"] = audioBase64
            if (audioDurationSec != null) msgPayload["audioDurationSec"] = audioDurationSec
            if (isForwarded) msgPayload["isForwarded"] = true

            if (replyTo != null && !replyTo.id.isNullOrBlank()) {
                msgPayload["replyToMessageId"] = replyTo.id.take(128)
                msgPayload["replyToSenderName"] = replyTo.senderName.orEmpty().take(60)
                val rPreview = when (replyTo.type) {
                    Message.TYPE_IMAGE -> "📷 Photo"
                    Message.TYPE_AUDIO -> "🎤 Voice message"
                    else -> replyTo.text.orEmpty()
                }.take(160)
                msgPayload["replyToPreview"] = rPreview
            }

            if (type == Message.TYPE_POLL) {
                msgPayload["pollQuestion"] = pollQuestion.orEmpty().take(200)
                msgPayload["pollOptions"] = pollOptions.orEmpty().take(6)
                msgPayload["pollVotes"] = emptyMap<String, String>()
            }

            if (encryptedPayload != null) {
                msgPayload["isEncrypted"] = true
                msgPayload["e2eeVersion"] = encryptedPayload.e2eeVersion
                msgPayload["ephemeralPublicKey"] = encryptedPayload.ephemeralPublicKeyBase64.take(256)
                msgPayload["encryptionIv"] = encryptedPayload.ivBase64.take(64)
                msgPayload["senderIdentityKey"] = encryptedPayload.senderIdentityKeyBase64.take(256)
            }

            val updatedUnreads = conversation.unreadCounts.orEmpty().toMutableMap()
            members.forEach { memberId ->
                updatedUnreads[memberId] = if (memberId == uid) 0L else (updatedUnreads[memberId] ?: 0L) + 1L
            }

            val convUpdate = mutableMapOf<String, Any>(
                "lastMessageText" to previewText.take(300),
                "lastMessageSenderId" to uid,
                "lastMessageSenderName" to senderName,
                "lastMessageType" to type,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCounts" to updatedUnreads,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (uid in conversation.typingBy.orEmpty()) {
                convUpdate["typingBy.$uid"] = FieldValue.delete()
            }

            try {
                db.runBatch { batch ->
                    batch.set(msgRef, msgPayload)
                    batch.update(convRef, convUpdate)
                }.await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, msgRef.path, auth)
                throw e
            }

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
            Unit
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
            val cleanText = newText.trim().take(4000)
            require(cleanText.isNotEmpty()) { "Message cannot be empty." }
            val msgRef = db.collection(CHATS_COLLECTION)
                .document(conversationId)
                .collection(MESSAGES_SUBCOLLECTION)
                .document(messageId)
            val updates = mutableMapOf<String, Any>(
                "text" to if (encryptedPayload != null) encryptedPayload.ciphertextBase64.take(4000) else cleanText,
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

    suspend fun pinMessage(conversationId: String, message: Message?): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            requireUserId()
            val convRef = db.collection(CHATS_COLLECTION).document(conversationId)
            val updates = if (message != null && !message.id.isNullOrBlank()) {
                val preview = when (message.type) {
                    Message.TYPE_IMAGE -> "📷 Photo"
                    Message.TYPE_AUDIO -> "🎤 Voice message"
                    Message.TYPE_POLL -> "📊 ${message.pollQuestion.orEmpty()}"
                    else -> if (message.isEncrypted == true) "🔒 Encrypted message" else message.text.orEmpty()
                }.take(200)
                mapOf<String, Any>(
                    "pinnedMessageId" to message.id.take(128),
                    "pinnedMessagePreview" to preview,
                    "pinnedMessageSenderName" to message.senderName.orEmpty().take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf<String, Any>(
                    "pinnedMessageId" to FieldValue.delete(),
                    "pinnedMessagePreview" to FieldValue.delete(),
                    "pinnedMessageSenderName" to FieldValue.delete(),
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

    suspend fun deleteMessage(conversationId: String, messageId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            requireUserId()
            if (messageId.isBlank()) return@runCatching
            val msgRef = db.collection(CHATS_COLLECTION)
                .document(conversationId)
                .collection(MESSAGES_SUBCOLLECTION)
                .document(messageId)
            try {
                msgRef.delete().await()
                localDb?.messageDao()?.deleteById(messageId)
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
            val messageId = message.id.orEmpty().trim()
            require(messageId.isNotBlank()) { "Invalid message." }
            val cleanEmoji = emoji.trim().take(16)
            val currentReaction = message.reactions?.get(uid)
            val msgRef = db.collection(CHATS_COLLECTION)
                .document(conversationId)
                .collection(MESSAGES_SUBCOLLECTION)
                .document(messageId)
            val value: Any = if (currentReaction == cleanEmoji || cleanEmoji.isEmpty()) {
                FieldValue.delete()
            } else {
                cleanEmoji
            }
            try {
                msgRef.update(
                    mapOf(
                        "reactions.$uid" to value,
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
            val messageId = message.id.orEmpty().trim()
            require(messageId.isNotBlank()) { "Invalid poll." }
            val msgRef = db.collection(CHATS_COLLECTION)
                .document(conversationId)
                .collection(MESSAGES_SUBCOLLECTION)
                .document(messageId)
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

    suspend fun acknowledgeRecentIncomingDeliveries(conversationId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val msgCol = db.collection(CHATS_COLLECTION)
                .document(conversationId)
                .collection(MESSAGES_SUBCOLLECTION)
            val snap = msgCol
                .whereArrayContains("members", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(10)
                .get()
                .await()
            val pendingDocs = snap.documents.filter { doc ->
                val senderId = doc.getString("senderId").orEmpty()
                val delivered = doc.get("deliveredTo") as? Map<*, *>
                senderId.isNotBlank() && senderId != uid && delivered?.containsKey(uid) != true
            }
            if (pendingDocs.isNotEmpty()) {
                db.runBatch { batch ->
                    pendingDocs.forEach { doc ->
                        batch.update(
                            doc.reference,
                            mapOf(
                                "deliveredTo.$uid" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }.await()
            }
            Unit
        }
    }

    suspend fun togglePinConversation(conversation: Conversation): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val convId = conversation.id.orEmpty()
            val nextPinned = !conversation.isPinnedBy(uid)
            val convRef = db.collection(CHATS_COLLECTION).document(convId)
            try {
                convRef.update(
                    mapOf(
                        "pinnedBy.$uid" to nextPinned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, convRef.path, auth)
                throw e
            }
            nextPinned
        }
    }

    suspend fun toggleMuteConversation(conversation: Conversation): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val convId = conversation.id.orEmpty()
            val nextMuted = !conversation.isMutedBy(uid)
            val convRef = db.collection(CHATS_COLLECTION).document(convId)
            try {
                convRef.update(
                    mapOf(
                        "mutedBy.$uid" to nextMuted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, convRef.path, auth)
                throw e
            }
            nextMuted
        }
    }

    suspend fun toggleMarkUnread(conversation: Conversation): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val convId = conversation.id.orEmpty()
            val markUnread = conversation.unreadCountFor(uid) == 0L
            val nextCount = if (markUnread) 1L else 0L
            val convRef = db.collection(CHATS_COLLECTION).document(convId)
            try {
                convRef.update(
                    mapOf(
                        "unreadCounts.$uid" to nextCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, convRef.path, auth)
                throw e
            }
            markUnread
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
            val convRef = db.collection(CHATS_COLLECTION).document(convId)
            val updates = mutableMapOf<String, Any>(
                "unreadCounts.$uid" to 0L,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (sendReadReceipt) {
                updates["lastReadAt.$uid"] = FieldValue.serverTimestamp()
            }
            try {
                convRef.update(updates).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseFirestoreException) {
                if (e.code != FirebaseFirestoreException.Code.NOT_FOUND) {
                    handleFirestoreError(e, OperationType.UPDATE, convRef.path, auth)
                    throw e
                }
            }
            Unit
        }
    }

    suspend fun updateGroupInfo(
        conversation: Conversation,
        title: String,
        topic: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            requireUserId()
            val convId = conversation.id.orEmpty()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Group title cannot be empty." }
            val convRef = db.collection(CHATS_COLLECTION).document(convId)
            try {
                convRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "topic" to topic.trim().take(160),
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
            val convId = conversation.id.orEmpty()
            val existingMembers = conversation.members.orEmpty()
            val toAdd = newMembers.filter {
                val id = it.userId.orEmpty()
                id.isNotBlank() && id !in existingMembers
            }
            if (toAdd.isEmpty()) return@runCatching

            val nextMembers = (existingMembers + toAdd.mapNotNull { it.userId }).distinct().take(50)
            val nextNames = conversation.participantNames.orEmpty().toMutableMap()
            val nextPhotos = conversation.participantPhotos.orEmpty().toMutableMap()
            val nextUnreads = conversation.unreadCounts.orEmpty().toMutableMap()

            toAdd.forEach { member ->
                val mid = member.userId.orEmpty()
                nextNames[mid] = member.displayName.orEmpty().trim().take(60).ifBlank { "Member" }
                member.photoUrl?.takeIf { it.isNotBlank() && it.length <= MAX_PROFILE_PHOTO_LENGTH }?.let {
                    nextPhotos[mid] = it
                }
                nextUnreads.putIfAbsent(mid, 0L)
            }

            val convRef = db.collection(CHATS_COLLECTION).document(convId)
            try {
                convRef.update(
                    mapOf(
                        "members" to nextMembers,
                        "participantNames" to nextNames,
                        "participantPhotos" to nextPhotos,
                        "unreadCounts" to nextUnreads,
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

    suspend fun leaveGroup(conversation: Conversation): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val convId = conversation.id.orEmpty()
            val nextMembers = conversation.members.orEmpty().filter { it != uid }
            val nextNames = conversation.participantNames.orEmpty().toMutableMap().apply { remove(uid) }
            val nextPhotos = conversation.participantPhotos.orEmpty().toMutableMap().apply { remove(uid) }
            val nextUnreads = conversation.unreadCounts.orEmpty().toMutableMap().apply { remove(uid) }

            val convRef = db.collection(CHATS_COLLECTION).document(convId)
            try {
                convRef.update(
                    mapOf(
                        "members" to nextMembers,
                        "participantNames" to nextNames,
                        "participantPhotos" to nextPhotos,
                        "unreadCounts" to nextUnreads,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                localDb?.conversationDao()?.deleteById(convId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, convRef.path, auth)
                throw e
            }
            Unit
        }
    }

    suspend fun deleteConversation(conversation: Conversation): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            requireUserId()
            val convId = conversation.id.orEmpty()
            val convRef = db.collection(CHATS_COLLECTION).document(convId)
            try {
                convRef.delete().await()
                localDb?.conversationDao()?.deleteById(convId)
                localDb?.messageDao()?.deleteByConversation(convId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, convRef.path, auth)
                throw e
            }
            Unit
        }
    }

    suspend fun removeOrDeleteConversation(conversation: Conversation): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val shouldDelete = conversation.type == Conversation.TYPE_DIRECT || conversation.createdBy == uid
            if (shouldDelete) {
                deleteConversation(conversation).getOrThrow()
                true
            } else {
                leaveGroup(conversation).getOrThrow()
                false
            }
        }
    }

    companion object {
        private const val TAG = "MessagingRepository"
        const val USERS_COLLECTION = "users"
        const val PRIVATE_SUBCOLLECTION = "private"
        const val SETTINGS_DOC_ID = "settings"
        const val CHATS_COLLECTION = "chats"
        const val MESSAGES_SUBCOLLECTION = "messages"
        const val MAX_PROFILE_PHOTO_LENGTH = 60_000
        const val MAX_MESSAGE_IMAGE_LENGTH = 80_000
        const val MAX_VOICE_BASE64_LENGTH = 95_000
        const val MAX_VOICE_URL_LENGTH = 2_000
        private const val MAX_CACHED_CONVERSATIONS = 250
        private const val MAX_CACHED_MESSAGES_PER_CHAT = 200
        private const val MAX_CONCURRENT_USER_FETCHES = 8
    }
}