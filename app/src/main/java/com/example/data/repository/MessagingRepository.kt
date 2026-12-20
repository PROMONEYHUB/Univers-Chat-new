package com.example.data.repository

import android.util.Log
import com.example.crypto.EncryptedPayload
import com.example.data.local.LocalModelMappers.toDomainModel
import com.example.data.local.LocalModelMappers.toEntity
import com.example.data.local.UniversDatabase
import com.example.data.model.Conversation
import com.example.data.model.EditProfileDraft
import com.example.data.model.LinkPreview
import com.example.data.model.Message
import com.example.data.model.PrivateUser
import com.example.data.model.ProfileBirthday
import com.example.data.model.ProfileLink
import com.example.data.model.StatusDurationPreset
import com.example.data.model.UserAvatarDoc
import com.example.data.model.UserProfile
import com.example.data.model.UsernameAvailabilityState
import com.example.data.model.UsernameValidationResult
import com.example.data.model.UsernameValidator
import com.example.data.model.buildDirectConversationId
import com.example.data.model.toMillisSafe
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.notifications.PushNotificationDispatcher
import com.example.ui.auth.AuthProfilePrefill
import com.example.ui.components.LinkUtils
import com.example.ui.profile.ProfileColorPalette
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
import kotlinx.coroutines.withTimeoutOrNull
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

    private fun usernameDocRef(handle: String) =
        db.collection(USERNAMES_COLLECTION).document(handle)

    private fun privateSettingsRef(uid: String) =
        userDocRef(uid).collection(PRIVATE_SUBCOLLECTION).document(SETTINGS_DOC_ID)

    private fun avatarsCollectionRef(uid: String) =
        userDocRef(uid).collection(AVATARS_SUBCOLLECTION)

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
                    userSnap.getString("handle") != null &&
                    userSnap.getTimestamp("createdAt") != null

                if (!hasCanonicalSchema) {
                    val existingName = userSnap.getString("displayName")?.trim()?.takeIf { it.isNotBlank() }
                    val rawName = existingName
                        ?: resolvedPendingName
                        ?: firebaseUser.displayName?.trim()?.takeIf { it.isNotBlank() }
                        ?: ""
                    val displayName = rawName.take(60)
                    val existingHandle = userSnap.getString("handle")?.trim()?.lowercase()
                        ?.takeIf { UsernameValidator.HANDLE_REGEX.matches(it) }
                    val sanitizedHandle = existingHandle.orEmpty()
                    val existingPhoto = userSnap.getString("photoUrl").orEmpty()
                    val photoUrl = (existingPhoto.ifBlank { pendingPhoto ?: firebaseUser.photoUrl?.toString().orEmpty() })
                        .take(MAX_PROFILE_PHOTO_LENGTH)
                    val existingBio = userSnap.getString("bio")?.trim()?.takeIf { it.isNotBlank() }
                        ?: "Hey there! I'm on Bubble Chat."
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
                        "bio" to existingBio.take(MAX_BIO_LENGTH),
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

    fun observeUserAvatars(userId: String): Flow<List<UserAvatarDoc>> = callbackFlow {
        val sessionUid = auth.currentUser?.uid
        if (userId.isBlank() || sessionUid.isNullOrBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val query = avatarsCollectionRef(userId).orderBy("orderIndex", Query.Direction.ASCENDING)
        val registration = query.addSnapshotListener(MetadataChanges.EXCLUDE) { snapshot, error ->
            if (error != null) {
                val activeUid = auth.currentUser?.uid
                if (activeUid == null && error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    close()
                    return@addSnapshotListener
                }
                if (activeUid != null) {
                    handleFirestoreError(error, OperationType.LIST, avatarsCollectionRef(userId).path, auth)
                }
                close(error)
                return@addSnapshotListener
            }
            val list = snapshot?.documents.orEmpty().mapNotNull { doc ->
                runCatching {
                    doc.toObject(UserAvatarDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.getOrNull()
            }.sortedBy { it.orderIndex ?: Int.MAX_VALUE }
            trySend(list)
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

    suspend fun checkUsernameAvailability(rawHandle: String): Result<UsernameAvailabilityState> =
        withContext(Dispatchers.IO) {
            runCatching {
                val uid = requireUserId()
                when (val validation = UsernameValidator.validate(rawHandle)) {
                    is UsernameValidationResult.Invalid -> UsernameAvailabilityState.INVALID
                    is UsernameValidationResult.Valid -> {
                        val snap = usernameDocRef(validation.normalized).get().await()
                        if (!snap.exists()) {
                            UsernameAvailabilityState.AVAILABLE
                        } else if (snap.getString("uid") == uid) {
                            UsernameAvailabilityState.CURRENT_OWNED
                        } else {
                            UsernameAvailabilityState.TAKEN
                        }
                    }
                }
            }
        }

    suspend fun lookupUserByUsername(rawHandle: String): Result<UserProfile?> =
        withContext(Dispatchers.IO) {
            runCatching {
                requireUserId()
                val validation = UsernameValidator.validate(rawHandle)
                if (validation !is UsernameValidationResult.Valid) {
                    return@runCatching null
                }
                val cleanHandle = validation.normalized
                val usernameSnap = usernameDocRef(cleanHandle).get().await()
                if (!usernameSnap.exists()) {
                    return@runCatching null
                }
                if (usernameSnap.getBoolean("discoverable") == false) {
                    return@runCatching null
                }
                val targetUid = usernameSnap.getString("uid")?.trim().orEmpty()
                if (targetUid.isBlank()) {
                    return@runCatching null
                }
                val userSnap = userDocRef(targetUid).get().await()
                if (!userSnap.exists()) {
                    return@runCatching null
                }
                val profile = userSnap.toObject(UserProfile::class.java) ?: return@runCatching null
                if (profile.isDiscoverable == false) {
                    return@runCatching null
                }
                profile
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
            val cleanHandle = when (val validation = UsernameValidator.validate(handle)) {
                is UsernameValidationResult.Valid -> validation.normalized
                is UsernameValidationResult.Invalid -> throw IllegalArgumentException(validation.reason)
            }
            val cleanBio = bio.trim().take(MAX_BIO_LENGTH)
            val cleanVibe = statusVibe.trim().take(60).ifBlank { "Available" }
            val userRef = userDocRef(uid)
            val newUsernameRef = usernameDocRef(cleanHandle)
            try {
                db.runTransaction { tx ->
                    val userSnap = tx.get(userRef)
                    val newUsernameSnap = tx.get(newUsernameRef)
                    val existingHandle = userSnap.getString("handle")?.trim()?.lowercase().orEmpty()
                    val isHandleChanging = existingHandle.isNotBlank() && existingHandle != cleanHandle
                    val oldUsernameRef = if (isHandleChanging) usernameDocRef(existingHandle) else null
                    val oldUsernameSnap = oldUsernameRef?.let { tx.get(it) }

                    if (newUsernameSnap.exists()) {
                        val existingOwner = newUsernameSnap.getString("uid")
                        if (existingOwner != uid) {
                            throw IllegalStateException(
                                "@$cleanHandle is already taken. Please choose another username."
                            )
                        }
                    }

                    if (isHandleChanging && oldUsernameSnap != null && oldUsernameSnap.exists()) {
                        if (oldUsernameSnap.getString("uid") == uid) {
                            val claimedAtMs = oldUsernameSnap.getTimestamp("createdAt")?.toMillisSafe() ?: 0L
                            val elapsedMs = System.currentTimeMillis() - claimedAtMs
                            if (claimedAtMs > 0L && elapsedMs < HANDLE_CHANGE_COOLDOWN_MS) {
                                val remainingMs = HANDLE_CHANGE_COOLDOWN_MS - elapsedMs
                                val daysLeft = ((remainingMs + DAY_MILLIS - 1L) / DAY_MILLIS).coerceAtLeast(1L)
                                throw IllegalStateException(
                                    "You can change your username once every 30 days. Try again in $daysLeft day(s)."
                                )
                            }
                            tx.delete(oldUsernameRef!!)
                        }
                    }

                    if (!newUsernameSnap.exists()) {
                        tx.set(
                            newUsernameRef,
                            mapOf(
                                "uid" to uid,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "discoverable" to isDiscoverable
                            )
                        )
                    }

                    if (userSnap.exists()) {
                        tx.update(
                            userRef,
                            mapOf(
                                "displayName" to cleanName,
                                "handle" to cleanHandle,
                                "bio" to cleanBio,
                                "statusVibe" to cleanVibe,
                                "isOnline" to isOnline,
                                "isDiscoverable" to isDiscoverable,
                                "lastSeenAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        tx.set(
                            userRef,
                            mapOf(
                                "userId" to uid,
                                "displayName" to cleanName,
                                "handle" to cleanHandle,
                                "bio" to cleanBio,
                                "photoUrl" to "",
                                "statusVibe" to cleanVibe,
                                "isOnline" to isOnline,
                                "isDiscoverable" to isDiscoverable,
                                "lastSeenAt" to FieldValue.serverTimestamp(),
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    null
                }.await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseFirestoreException) {
                handleFirestoreError(e, OperationType.UPDATE, userRef.path, auth)
                val friendly = when (e.code) {
                    FirebaseFirestoreException.Code.ALREADY_EXISTS,
                    FirebaseFirestoreException.Code.ABORTED ->
                        IllegalStateException("@$cleanHandle was just taken by someone else. Please choose another.")
                    FirebaseFirestoreException.Code.PERMISSION_DENIED -> {
                        val currentOwner = runCatching { newUsernameRef.get().await().getString("uid") }.getOrNull()
                        if (currentOwner != null && currentOwner != uid) {
                            IllegalStateException("@$cleanHandle was just taken by someone else. Please choose another.")
                        } else {
                            IllegalStateException("Could not claim @$cleanHandle. Remember usernames can only be changed once every 30 days.")
                        }
                    }
                    else -> e
                }
                throw friendly
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, userRef.path, auth)
                throw e
            }
            Unit
        }
    }

    suspend fun fetchPublicUserSnapshot(userId: String): Result<Pair<UserProfile?, List<UserAvatarDoc>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                requireUserId()
                val cleanUid = userId.trim()
                require(cleanUid.isNotBlank()) { "Invalid user id." }
                val userSnap = userDocRef(cleanUid).get().await()
                val profile = if (userSnap.exists()) {
                    userSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
                val avatarsSnap = avatarsCollectionRef(cleanUid)
                    .orderBy("orderIndex", Query.Direction.ASCENDING)
                    .get()
                    .await()
                val avatars = avatarsSnap.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(UserAvatarDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }.getOrNull()
                }.sortedBy { it.orderIndex ?: Int.MAX_VALUE }
                profile to avatars
            }
        }

    suspend fun fetchUsernameCooldownDaysRemaining(currentHandle: String): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val uid = requireUserId()
                val clean = UsernameValidator.normalizeInput(currentHandle)
                if (clean.isEmpty()) return@runCatching 0
                val snap = usernameDocRef(clean).get().await()
                if (!snap.exists() || snap.getString("uid") != uid) return@runCatching 0
                val claimedAtMs = snap.getTimestamp("createdAt")?.toMillisSafe() ?: return@runCatching 0
                val elapsedMs = System.currentTimeMillis() - claimedAtMs
                if (elapsedMs >= HANDLE_CHANGE_COOLDOWN_MS) {
                    0
                } else {
                    val remainingMs = HANDLE_CHANGE_COOLDOWN_MS - elapsedMs
                    ((remainingMs + DAY_MILLIS - 1L) / DAY_MILLIS).toInt().coerceIn(1, 30)
                }
            }
        }

    suspend fun resolveHandleToUid(rawHandle: String): Result<String?> =
        withContext(Dispatchers.IO) {
            runCatching {
                requireUserId()
                val validation = UsernameValidator.validate(rawHandle)
                if (validation !is UsernameValidationResult.Valid) return@runCatching null
                val snap = usernameDocRef(validation.normalized).get().await()
                if (!snap.exists()) return@runCatching null
                snap.getString("uid")?.trim()?.takeIf { it.isNotBlank() }
            }
        }

    /**
     * Saves the Edit Profile draft cleanly.
     * - If the username handle changed, executes ONE Firestore transaction on `usernames/{handle}` + `users/{uid}.handle`.
     * - Applies all profile fields, visibility separation (deleting hidden fields from `users/{uid}` and
     *   storing them in `users/{uid}/private/settings`), and `users/{uid}/avatars/{slot_0..slot_2}` in ONE `WriteBatch`.
     * - Supports offline persistence: waits briefly for server ACK and returns `true` when queued offline so
     *   writes reflect immediately via local cache and sync automatically when online.
     */
    suspend fun saveEditedProfile(
        draft: EditProfileDraft,
        originalHandle: String,
        originalAvatarDocs: List<UserAvatarDoc>
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val cleanName = draft.displayName.trim()
            require(cleanName.length in 1..60) { "Name must be 1 to 60 characters." }

            val cleanBio = draft.bio.trim()
            require(cleanBio.length <= MAX_BIO_LENGTH) { "Bio cannot exceed 140 characters." }

            val cleanEmoji = draft.statusEmoji.trim().take(16)
            val cleanStatusText = draft.statusText.trim()
            require(cleanStatusText.length <= MAX_STATUS_LENGTH) { "Status text cannot exceed 60 characters." }

            draft.birthday?.let { bday ->
                require(bday.isValid()) { "Please enter a valid birthday." }
            }

            require(draft.links.size <= MAX_PROFILE_LINKS) { "You can add up to 3 links." }
            draft.links.forEach { link ->
                require(link.label?.trim().orEmpty().length in 1..24) {
                    "Link label must be 1 to 24 characters."
                }
                val cleanUrl = link.url?.trim().orEmpty()
                require(
                    cleanUrl.startsWith("https://") &&
                        cleanUrl.length in 9..512 &&
                        !cleanUrl.any { it.isWhitespace() }
                ) {
                    "Links must start with https://"
                }
            }

            val colorId = ProfileColorPalette.resolve(draft.profileColor).id
            val avatars = draft.avatars.take(AVATAR_SLOT_IDS.size)
            avatars.forEach { avatar ->
                require(
                    avatar.dataUri.startsWith("data:image/jpeg;base64,") &&
                        avatar.dataUri.length in 30..MAX_AVATAR_DOC_LENGTH
                ) {
                    "Each avatar must be a compressed JPEG up to 40KB."
                }
            }

            val normalizedOriginalHandle = UsernameValidator.normalizeInput(originalHandle)
            val normalizedDraftHandle = UsernameValidator.normalizeInput(draft.handle)
            val isHandleChanging = normalizedDraftHandle != normalizedOriginalHandle

            val userRef = userDocRef(uid)
            val privateRef = privateSettingsRef(uid)

            if (isHandleChanging) {
                val cleanNewHandle = when (val validation = UsernameValidator.validate(normalizedDraftHandle)) {
                    is UsernameValidationResult.Valid -> validation.normalized
                    is UsernameValidationResult.Invalid -> throw IllegalArgumentException(validation.reason)
                }
                val newUsernameRef = usernameDocRef(cleanNewHandle)
                try {
                    db.runTransaction { tx ->
                        val userSnap = tx.get(userRef)
                        val newUsernameSnap = tx.get(newUsernameRef)
                        val existingServerHandle = userSnap.getString("handle")?.trim()?.lowercase().orEmpty()
                        val oldHandleToCheck = existingServerHandle.ifBlank { normalizedOriginalHandle }
                        val isActuallyDifferent = oldHandleToCheck.isNotBlank() && oldHandleToCheck != cleanNewHandle
                        val oldUsernameRef = if (isActuallyDifferent) usernameDocRef(oldHandleToCheck) else null
                        val oldUsernameSnap = oldUsernameRef?.let { tx.get(it) }

                        if (newUsernameSnap.exists() && newUsernameSnap.getString("uid") != uid) {
                            throw IllegalStateException("@$cleanNewHandle is already taken.")
                        }

                        if (isActuallyDifferent && oldUsernameSnap != null && oldUsernameSnap.exists()) {
                            if (oldUsernameSnap.getString("uid") == uid) {
                                val claimedAtMs = oldUsernameSnap.getTimestamp("createdAt")?.toMillisSafe() ?: 0L
                                val elapsedMs = System.currentTimeMillis() - claimedAtMs
                                if (claimedAtMs > 0L && elapsedMs < HANDLE_CHANGE_COOLDOWN_MS) {
                                    val remainingMs = HANDLE_CHANGE_COOLDOWN_MS - elapsedMs
                                    val daysLeft = ((remainingMs + DAY_MILLIS - 1L) / DAY_MILLIS).toInt().coerceIn(1, 30)
                                    throw IllegalStateException(
                                        "Username can only be changed every 30 days. $daysLeft day(s) remaining."
                                    )
                                }
                                tx.delete(oldUsernameRef)
                            }
                        }

                        if (!newUsernameSnap.exists()) {
                            tx.set(
                                newUsernameRef,
                                mapOf(
                                    "uid" to uid,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "discoverable" to draft.isDiscoverable
                                )
                            )
                        }

                        if (userSnap.exists()) {
                            tx.update(
                                userRef,
                                mapOf(
                                    "handle" to cleanNewHandle,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        } else {
                            tx.set(
                                userRef,
                                mapOf(
                                    "userId" to uid,
                                    "displayName" to cleanName,
                                    "handle" to cleanNewHandle,
                                    "isDiscoverable" to draft.isDiscoverable,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        null
                    }.await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: FirebaseFirestoreException) {
                    handleFirestoreError(e, OperationType.UPDATE, userRef.path, auth)
                    val friendly = when (e.code) {
                        FirebaseFirestoreException.Code.UNAVAILABLE ->
                            IllegalStateException("Connect to the internet to change your username. Other edits can still be saved offline.")
                        FirebaseFirestoreException.Code.ALREADY_EXISTS,
                        FirebaseFirestoreException.Code.ABORTED ->
                            IllegalStateException("@$cleanNewHandle was just taken by someone else.")
                        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                            IllegalStateException("Cannot change username yet. Usernames can be changed once every 30 days.")
                        else -> e
                    }
                    throw friendly
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.UPDATE, userRef.path, auth)
                    throw e
                }
            }

            // Compute resolved status expiry
            val hasStatusContent = cleanEmoji.isNotEmpty() || cleanStatusText.isNotEmpty()
            val resolvedStatusExpiry: Timestamp? = when {
                !hasStatusContent -> null
                draft.statusExpiresChanged -> draft.statusDuration.computeExpiresAt()
                else -> draft.existingStatusExpiresAt
            }

            val publicUpdates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "profileColor" to colorId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (avatars.isNotEmpty()) {
                publicUpdates["photoUrl"] = avatars.first().dataUri
            } else if (draft.photosModified || originalAvatarDocs.isNotEmpty()) {
                publicUpdates["photoUrl"] = ""
            }
            val privateUpdates = mutableMapOf<String, Any>(
                "userId" to uid,
                "bioVisible" to draft.bioVisible,
                "statusVisible" to draft.statusVisible,
                "birthdayVisible" to draft.birthdayVisible,
                "linksVisible" to draft.linksVisible,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            // 1. Bio visibility separation
            if (draft.bioVisible) {
                publicUpdates["bio"] = cleanBio
                privateUpdates["hiddenBio"] = FieldValue.delete()
            } else {
                publicUpdates["bio"] = FieldValue.delete()
                if (cleanBio.isNotEmpty()) {
                    privateUpdates["hiddenBio"] = cleanBio
                } else {
                    privateUpdates["hiddenBio"] = FieldValue.delete()
                }
            }

            // 2. Status visibility separation
            if (draft.statusVisible && hasStatusContent) {
                publicUpdates["statusEmoji"] = cleanEmoji
                publicUpdates["statusText"] = cleanStatusText
                publicUpdates["statusExpiresAt"] = resolvedStatusExpiry ?: FieldValue.delete()
                publicUpdates["statusVibe"] = listOf(cleanEmoji, cleanStatusText)
                    .filter { it.isNotEmpty() }
                    .joinToString(" ")
                    .take(60)
                privateUpdates["hiddenStatus"] = FieldValue.delete()
            } else if (!draft.statusVisible && hasStatusContent) {
                publicUpdates["statusEmoji"] = FieldValue.delete()
                publicUpdates["statusText"] = FieldValue.delete()
                publicUpdates["statusExpiresAt"] = FieldValue.delete()
                publicUpdates["statusVibe"] = ""
                val hiddenStatusMap = mutableMapOf<String, Any>(
                    "emoji" to cleanEmoji,
                    "text" to cleanStatusText
                )
                if (resolvedStatusExpiry != null) {
                    hiddenStatusMap["expiresAt"] = resolvedStatusExpiry
                }
                privateUpdates["hiddenStatus"] = hiddenStatusMap
            } else {
                publicUpdates["statusEmoji"] = FieldValue.delete()
                publicUpdates["statusText"] = FieldValue.delete()
                publicUpdates["statusExpiresAt"] = FieldValue.delete()
                publicUpdates["statusVibe"] = ""
                privateUpdates["hiddenStatus"] = FieldValue.delete()
            }

            // 3. Birthday visibility separation
            val validBirthdayMap = draft.birthday?.let { b ->
                val map = mutableMapOf<String, Any>(
                    "day" to (b.day ?: 1),
                    "month" to (b.month ?: 1)
                )
                b.year?.let { map["year"] = it }
                map
            }
            if (draft.birthdayVisible && validBirthdayMap != null) {
                publicUpdates["birthday"] = validBirthdayMap
                privateUpdates["hiddenBirthday"] = FieldValue.delete()
            } else if (!draft.birthdayVisible && validBirthdayMap != null) {
                publicUpdates["birthday"] = FieldValue.delete()
                privateUpdates["hiddenBirthday"] = validBirthdayMap
            } else {
                publicUpdates["birthday"] = FieldValue.delete()
                privateUpdates["hiddenBirthday"] = FieldValue.delete()
            }

            // 4. Links visibility separation
            val linkMaps = draft.links.map {
                mapOf(
                    "label" to it.label?.trim().orEmpty(),
                    "url" to it.url?.trim().orEmpty()
                )
            }
            if (draft.linksVisible && linkMaps.isNotEmpty()) {
                publicUpdates["links"] = linkMaps
                privateUpdates["hiddenLinks"] = FieldValue.delete()
            } else if (!draft.linksVisible && linkMaps.isNotEmpty()) {
                publicUpdates["links"] = FieldValue.delete()
                privateUpdates["hiddenLinks"] = linkMaps
            } else {
                publicUpdates["links"] = FieldValue.delete()
                privateUpdates["hiddenLinks"] = FieldValue.delete()
            }

            val batch = db.batch()
            batch.update(userRef, publicUpdates)
            batch.set(privateRef, privateUpdates, SetOptions.merge())

            val existingSlotIds = originalAvatarDocs.mapNotNull { it.id }.toSet()
            val avatarsCol = avatarsCollectionRef(uid)
            avatars.forEachIndexed { index, item ->
                val slotId = AVATAR_SLOT_IDS[index]
                val slotRef = avatarsCol.document(slotId)
                if (slotId in existingSlotIds) {
                    batch.update(
                        slotRef,
                        mapOf(
                            "dataUri" to item.dataUri,
                            "orderIndex" to index,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(
                        slotRef,
                        mapOf(
                            "userId" to uid,
                            "dataUri" to item.dataUri,
                            "orderIndex" to index,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            val activeSlots = AVATAR_SLOT_IDS.take(avatars.size).toSet()
            existingSlotIds.filter { it !in activeSlots }.forEach { obsoleteSlotId ->
                batch.delete(avatarsCol.document(obsoleteSlotId))
            }

            val commitTask = batch.commit()
            commitTask.addOnFailureListener { err ->
                handleFirestoreError(err, OperationType.WRITE, userRef.path, auth)
            }
            val completed = withTimeoutOrNull(OFFLINE_COMMIT_WAIT_MS) {
                commitTask.await()
                true
            } ?: false

            !completed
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
            val otherId = otherProfile.userId?.trim().orEmpty()
            require(otherId.isNotBlank() && otherId != uid) {
                "Direct chats require two distinct members."
            }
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
            val names = mapOf(uid to myName, otherId to peerName)
            val photos = mutableMapOf<String, String>().apply {
                currentProfile.photoUrl?.takeIf { it.isNotBlank() && it.length <= MAX_PROFILE_PHOTO_LENGTH }?.let { put(uid, it) }
                otherProfile.photoUrl?.takeIf { it.isNotBlank() && it.length <= MAX_PROFILE_PHOTO_LENGTH }?.let { put(otherId, it) }
            }
            val unreadCounts = members.associateWith { 0L }

            val payload = mapOf(
                "type" to Conversation.TYPE_DIRECT,
                "name" to "",
                "photoUrl" to "",
                "title" to "",
                "topic" to "",
                "createdBy" to uid,
                "members" to members,
                "admins" to emptyList<String>(),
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
        selectedMembers: List<UserProfile>,
        photoUrl: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val cleanName = title.trim().take(80)
            require(cleanName.isNotEmpty()) { "Group name is required." }

            val cleanPhotoUrl = photoUrl.orEmpty().trim().take(MAX_PROFILE_PHOTO_LENGTH)
            require(cleanPhotoUrl.length <= MAX_PROFILE_PHOTO_LENGTH) { "Group photo is too large." }

            val distinctPeers = selectedMembers
                .filter { !it.userId.isNullOrBlank() && it.userId != uid }
                .distinctBy { it.userId }
                .take(MAX_GROUP_MEMBERS - 1)

            val members = (listOf(uid) + distinctPeers.mapNotNull { it.userId }).distinct()
            require(members.size in 2..MAX_GROUP_MEMBERS) {
                "A group requires 2 to $MAX_GROUP_MEMBERS members."
            }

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
                "name" to cleanName,
                "photoUrl" to cleanPhotoUrl,
                "title" to cleanName,
                "topic" to topic.trim().take(160),
                "createdBy" to uid,
                "members" to members,
                "admins" to listOf(uid),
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

    suspend fun getCachedLinkPreview(url: String): LinkPreview? {
        return LinkPreviewService.getCachedPreview(
            rawUrl = url,
            dao = localDb?.linkPreviewDao()
        )
    }

    suspend fun resolveLinkPreview(url: String): LinkPreview? {
        return LinkPreviewService.fetchOrGetPreview(
            rawUrl = url,
            dao = localDb?.linkPreviewDao(),
            auth = auth
        )
    }

    suspend fun sendTextMessage(
        conversation: Conversation,
        senderProfile: UserProfile,
        text: String,
        replyTo: Message? = null,
        encryptedPayload: EncryptedPayload? = null,
        linkPreview: LinkPreview? = null,
        clientMessageId: String? = null
    ): Result<Unit> = sendMessageInternal(
        conversation = conversation,
        senderProfile = senderProfile,
        type = Message.TYPE_TEXT,
        text = text.trim().take(4000),
        previewText = if (encryptedPayload != null) "🔒 Encrypted message" else text.trim().take(300),
        replyTo = replyTo,
        encryptedPayload = encryptedPayload,
        linkPreview = linkPreview,
        clientMessageId = clientMessageId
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
            isForwarded = true,
            linkPreview = original.linkPreview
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
        encryptedPayload: EncryptedPayload? = null,
        linkPreview: LinkPreview? = null,
        clientMessageId: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val convId = conversation.id.orEmpty().trim()
            require(convId.isNotBlank()) { "Invalid conversation." }

            val convRef = db.collection(CHATS_COLLECTION).document(convId)
            val members = conversation.members.orEmpty().ifEmpty { listOf(uid) }.distinct()
            val senderName = senderProfile.displayName.orEmpty().trim().take(60).ifBlank { "Member" }
            val validClientId = clientMessageId?.trim()?.takeIf { MessagingErrorFormatter.isValidClientMessageId(it) }
            val msgRef = if (validClientId != null) {
                convRef.collection(MESSAGES_SUBCOLLECTION).document(validClientId)
            } else {
                convRef.collection(MESSAGES_SUBCOLLECTION).document()
            }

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
            val disappearingMs = conversation.disappearingDurationMs ?: 0L
            if (disappearingMs > 0L) {
                val expiresAtMs = com.example.privacy.computeExpiresAtMillis(
                    nowMs = System.currentTimeMillis(),
                    durationMs = disappearingMs
                )
                if (expiresAtMs != null) {
                    msgPayload["expiresAt"] = com.google.firebase.Timestamp(java.util.Date(expiresAtMs))
                }
            }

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

            if (linkPreview != null && linkPreview.hasDisplayableContent()) {
                val safePreviewUrl = LinkUtils.sanitizeWebUrl(linkPreview.url)
                if (safePreviewUrl != null) {
                    val previewMap = mutableMapOf<String, Any>(
                        "url" to safePreviewUrl.take(2048)
                    )
                    linkPreview.title?.trim()?.take(240)?.takeIf { it.isNotBlank() }?.let {
                        previewMap["title"] = it
                    }
                    linkPreview.description?.trim()?.take(500)?.takeIf { it.isNotBlank() }?.let {
                        previewMap["description"] = it
                    }
                    linkPreview.siteName?.trim()?.take(120)?.takeIf { it.isNotBlank() }?.let {
                        previewMap["siteName"] = it
                    }
                    LinkUtils.sanitizeWebUrl(linkPreview.imageUrl)?.take(2048)?.let { safeImg ->
                        previewMap["imageUrl"] = safeImg
                    }
                    if (previewMap.size > 1) {
                        msgPayload["linkPreview"] = previewMap
                    }
                }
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
            } catch (e: FirebaseFirestoreException) {
                // Idempotent retry check: if a previous timed-out attempt already created this exact
                // clientMessageId from this sender, treat the retry as succeeded instead of erroring.
                val maybeAlreadyCommitted = validClientId != null && (
                    e.code == FirebaseFirestoreException.Code.ALREADY_EXISTS ||
                        e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                    )
                val alreadyExistsBySender = if (maybeAlreadyCommitted) {
                    runCatching {
                        val snap = msgRef.get().await()
                        snap.exists() && snap.getString("senderId") == uid
                    }.getOrDefault(false)
                } else {
                    false
                }
                if (!alreadyExistsBySender) {
                    handleFirestoreError(e, OperationType.WRITE, msgRef.path, auth)
                    throw e
                }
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

    suspend fun updateDisappearingDuration(
        conversation: Conversation,
        senderProfile: UserProfile,
        durationMs: Long
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val convId = conversation.id.orEmpty().trim()
            require(convId.isNotBlank()) { "Invalid conversation." }
            require(com.example.privacy.DisappearingOption.isValidDuration(durationMs)) {
                "Unsupported disappearing message timer."
            }
            val convRef = db.collection(CHATS_COLLECTION).document(convId)
            val value: Any = if (durationMs > 0L) durationMs else FieldValue.delete()
            try {
                convRef.update(
                    mapOf(
                        "disappearingDurationMs" to value,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, convRef.path, auth)
                throw e
            }

            val label = com.example.privacy.formatDisappearingLabel(durationMs)
            val actorName = senderProfile.displayName.orEmpty().trim().take(60).ifBlank { "Someone" }
            val systemText = if (durationMs > 0L) {
                "$actorName set disappearing messages to $label"
            } else {
                "$actorName turned off disappearing messages"
            }
            val members = conversation.members.orEmpty().ifEmpty { listOf(uid) }.distinct()
            val msgRef = convRef.collection(MESSAGES_SUBCOLLECTION).document()
            runCatching {
                msgRef.set(
                    mapOf(
                        "conversationId" to convId,
                        "senderId" to uid,
                        "senderName" to actorName,
                        "members" to members,
                        "type" to Message.TYPE_SYSTEM,
                        "text" to systemText.take(200),
                        "isEdited" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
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
        topic: String,
        photoUrl: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            require(conversation.type == Conversation.TYPE_GROUP) { "Not a group conversation." }
            require(conversation.isGroupAdmin(uid)) { "Only group admins can update group info." }
            val convId = conversation.id.orEmpty()
            val cleanName = title.trim().take(80)
            require(cleanName.isNotEmpty()) { "Group name cannot be empty." }
            val updates = mutableMapOf<String, Any>(
                "name" to cleanName,
                "title" to cleanName,
                "topic" to topic.trim().take(160),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (photoUrl != null) {
                val cleanPhoto = photoUrl.trim()
                require(cleanPhoto.length <= MAX_PROFILE_PHOTO_LENGTH) { "Group photo is too large." }
                updates["photoUrl"] = cleanPhoto
            }
            val convRef = db.collection(CHATS_COLLECTION).document(convId)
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

    suspend fun addGroupMembers(
        conversation: Conversation,
        newMembers: List<UserProfile>,
        actorProfile: UserProfile? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            require(conversation.type == Conversation.TYPE_GROUP) { "Not a group conversation." }
            require(conversation.isGroupAdmin(uid)) { "Only group admins can add members." }

            val convId = conversation.id.orEmpty()
            val existingMembers = conversation.members.orEmpty()
            val remainingCapacity = (MAX_GROUP_MEMBERS - existingMembers.size).coerceAtLeast(0)
            require(remainingCapacity > 0) { "Group has reached the $MAX_GROUP_MEMBERS member limit." }

            val toAdd = newMembers.filter {
                val id = it.userId.orEmpty()
                id.isNotBlank() && id !in existingMembers
            }.distinctBy { it.userId }.take(remainingCapacity)
            if (toAdd.isEmpty()) return@runCatching

            val nextMembers = (existingMembers + toAdd.mapNotNull { it.userId }).distinct().take(MAX_GROUP_MEMBERS)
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

            val actorName = actorProfile?.displayName?.trim()?.take(60)?.takeIf { it.isNotBlank() }
                ?: conversation.participantNames?.get(uid)?.trim()?.take(60)?.takeIf { it.isNotBlank() }
                ?: "Member"
            val addedNames = toAdd.joinToString(", ") {
                it.displayName.orEmpty().trim().take(60).ifBlank { "Member" }
            }
            val systemText = "$actorName added $addedNames".take(400)

            val convRef = db.collection(CHATS_COLLECTION).document(convId)
            val msgRef = convRef.collection(MESSAGES_SUBCOLLECTION).document()
            val msgPayload = mapOf(
                "conversationId" to convId,
                "senderId" to uid,
                "senderName" to actorName,
                "members" to nextMembers,
                "type" to Message.TYPE_SYSTEM,
                "text" to systemText,
                "isEdited" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                convRef.update(
                    mapOf(
                        "members" to nextMembers,
                        "participantNames" to nextNames,
                        "participantPhotos" to nextPhotos,
                        "unreadCounts" to nextUnreads,
                        "lastMessageText" to systemText.take(300),
                        "lastMessageSenderId" to uid,
                        "lastMessageSenderName" to actorName,
                        "lastMessageType" to Message.TYPE_SYSTEM,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                msgRef.set(msgPayload).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, convRef.path, auth)
                throw e
            }
            Unit
        }
    }

    suspend fun removeGroupMember(
        conversation: Conversation,
        targetUserId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            require(conversation.type == Conversation.TYPE_GROUP) { "Not a group conversation." }
            require(conversation.isGroupAdmin(uid)) { "Only group admins can remove members." }
            require(targetUserId.isNotBlank() && targetUserId != uid) { "Use Leave group to remove yourself." }

            val convId = conversation.id.orEmpty()
            val existingMembers = conversation.members.orEmpty()
            require(targetUserId in existingMembers) { "User is not a member of this group." }

            val nextMembers = existingMembers.filter { it != targetUserId }
            require(nextMembers.isNotEmpty()) { "Group must have at least one member." }

            val nextAdmins = conversation.admins.orEmpty().filter { it != targetUserId && it in nextMembers }.distinct()
            require(nextAdmins.isNotEmpty()) { "Group must keep at least one admin." }

            val nextNames = conversation.participantNames.orEmpty().toMutableMap().apply { remove(targetUserId) }
            val nextPhotos = conversation.participantPhotos.orEmpty().toMutableMap().apply { remove(targetUserId) }
            val nextUnreads = conversation.unreadCounts.orEmpty().toMutableMap().apply { remove(targetUserId) }

            val convRef = db.collection(CHATS_COLLECTION).document(convId)
            try {
                convRef.update(
                    mapOf(
                        "members" to nextMembers,
                        "admins" to nextAdmins,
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

    suspend fun setGroupAdmin(
        conversation: Conversation,
        targetUserId: String,
        makeAdmin: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            require(conversation.type == Conversation.TYPE_GROUP) { "Not a group conversation." }
            require(conversation.isGroupAdmin(uid)) { "Only group admins can update admin roles." }

            val existingMembers = conversation.members.orEmpty()
            require(targetUserId in existingMembers) { "User must be a member of this group." }

            val currentAdmins = conversation.admins.orEmpty().filter { it in existingMembers }.distinct()
            val nextAdmins = if (makeAdmin) {
                (currentAdmins + targetUserId).distinct()
            } else {
                currentAdmins.filter { it != targetUserId }
            }
            require(nextAdmins.isNotEmpty()) { "Group must have at least one admin." }

            val convRef = db.collection(CHATS_COLLECTION).document(conversation.id.orEmpty())
            try {
                convRef.update(
                    mapOf(
                        "admins" to nextAdmins,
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

    suspend fun leaveGroup(
        conversation: Conversation,
        actorProfile: UserProfile? = null,
        nextAdminUserId: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            require(conversation.type == Conversation.TYPE_GROUP) { "Not a group conversation." }
            val convId = conversation.id.orEmpty()
            val existingMembers = conversation.members.orEmpty()
            require(uid in existingMembers) { "You are not a member of this group." }

            val nextMembers = existingMembers.filter { it != uid }
            val existingAdmins = conversation.admins.orEmpty().filter { it in existingMembers }.distinct()
            val isCurrentAdmin = uid in existingAdmins
            val remainingAdmins = existingAdmins.filter { it != uid }
            val isLastAdminWithPeers = isCurrentAdmin && remainingAdmins.isEmpty() && nextMembers.isNotEmpty()

            if (isLastAdminWithPeers) {
                val chosenAdmin = nextAdminUserId?.trim().orEmpty()
                require(chosenAdmin.isNotEmpty() && chosenAdmin in nextMembers) {
                    "Select another admin before leaving the group."
                }
            }

            val nextAdmins = buildList {
                addAll(remainingAdmins)
                if (isLastAdminWithPeers && !nextAdminUserId.isNullOrBlank()) {
                    add(nextAdminUserId.trim())
                }
            }.distinct()

            val actorName = actorProfile?.displayName?.trim()?.take(60)?.takeIf { it.isNotBlank() }
                ?: conversation.participantNames?.get(uid)?.trim()?.take(60)?.takeIf { it.isNotBlank() }
                ?: "Member"
            val systemText = "$actorName left".take(400)

            val nextNames = conversation.participantNames.orEmpty().toMutableMap().apply { remove(uid) }
            val nextPhotos = conversation.participantPhotos.orEmpty().toMutableMap().apply { remove(uid) }
            val nextUnreads = conversation.unreadCounts.orEmpty().toMutableMap().apply { remove(uid) }

            val convRef = db.collection(CHATS_COLLECTION).document(convId)
            val msgRef = convRef.collection(MESSAGES_SUBCOLLECTION).document()
            val msgPayload = mapOf(
                "conversationId" to convId,
                "senderId" to uid,
                "senderName" to actorName,
                "members" to existingMembers,
                "type" to Message.TYPE_SYSTEM,
                "text" to systemText,
                "isEdited" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val convUpdates = mutableMapOf<String, Any>(
                "members" to nextMembers,
                "participantNames" to nextNames,
                "participantPhotos" to nextPhotos,
                "unreadCounts" to nextUnreads,
                "lastMessageText" to systemText.take(300),
                "lastMessageSenderId" to uid,
                "lastMessageSenderName" to actorName,
                "lastMessageType" to Message.TYPE_SYSTEM,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isCurrentAdmin && nextAdmins != existingAdmins) {
                convUpdates["admins"] = nextAdmins
            }

            try {
                // Write the "X left" system message while uid is still a member of the group
                msgRef.set(msgPayload).await()
                convRef.update(convUpdates).await()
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
        Result.failure(UnsupportedOperationException("Chats cannot be deleted from the client."))
    }

    suspend fun removeOrDeleteConversation(
        conversation: Conversation,
        actorProfile: UserProfile? = null,
        nextAdminUserId: String? = null
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            requireUserId()
            require(conversation.type == Conversation.TYPE_GROUP) {
                "Direct conversations cannot be deleted from the client."
            }
            leaveGroup(conversation, actorProfile, nextAdminUserId).getOrThrow()
            false
        }
    }

    companion object {
        private const val TAG = "MessagingRepository"
        const val USERS_COLLECTION = "users"
        const val USERNAMES_COLLECTION = "usernames"
        const val AVATARS_SUBCOLLECTION = "avatars"
        const val PRIVATE_SUBCOLLECTION = "private"
        const val SETTINGS_DOC_ID = "settings"
        const val CHATS_COLLECTION = "chats"
        const val MESSAGES_SUBCOLLECTION = "messages"
        const val MAX_GROUP_MEMBERS = 256
        const val MAX_PROFILE_PHOTO_LENGTH = 60_000
        const val MAX_AVATAR_DOC_LENGTH = 40_000
        const val MAX_BIO_LENGTH = 140
        const val MAX_STATUS_LENGTH = 60
        const val MAX_PROFILE_LINKS = 3
        val AVATAR_SLOT_IDS = listOf("slot_0", "slot_1", "slot_2")
        const val MAX_MESSAGE_IMAGE_LENGTH = 80_000
        const val MAX_VOICE_BASE64_LENGTH = 95_000
        const val MAX_VOICE_URL_LENGTH = 2_000
        private const val DAY_MILLIS = 24L * 60L * 60L * 1000L
        const val HANDLE_CHANGE_COOLDOWN_MS = 30L * DAY_MILLIS
        private const val OFFLINE_COMMIT_WAIT_MS = 3_500L
        private const val MAX_CACHED_CONVERSATIONS = 250
        private const val MAX_CACHED_MESSAGES_PER_CHAT = 200
        private const val MAX_CONCURRENT_USER_FETCHES = 8
    }
}