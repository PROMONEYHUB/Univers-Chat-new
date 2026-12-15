package com.example.data.repository

import android.content.Context
import com.example.FirebaseBootstrap
import com.example.data.model.CallQualityPreset
import com.example.data.model.CallSession
import com.example.data.model.CallTarget
import com.example.data.model.IceCandidateSignal
import com.example.data.model.UserProfile
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.notifications.PushNotificationDispatcher
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class CallSignalingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseBootstrap.firestore(context),
        auth = FirebaseBootstrap.auth(context)
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing call signaling.")
    }

    private fun <T> Flow<T>.cancelOnSignOut(expectedUid: String): Flow<T> = channelFlow {
        val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            if (firebaseAuth.currentUser?.uid != expectedUid) {
                close()
            }
        }
        auth.addAuthStateListener(authListener)
        try {
            if (auth.currentUser?.uid != expectedUid) {
                close()
                return@channelFlow
            }
            collect { value -> send(value) }
        } finally {
            auth.removeAuthStateListener(authListener)
        }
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
        val activeUid = auth.currentUser?.uid
        if (activeUid != expectedUid && firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            return@catch
        }
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && activeUid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path, auth)
        }
        throw error
    }

    fun observeIncomingRingingCalls(userId: String): Flow<List<CallSession>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || (userId.isNotBlank() && uid != userId)) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection(CALLS_COLLECTION)
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.calleeId == uid && it.status == CallSession.STATUS_RINGING }
                        .sortedByDescending { (it.createdAt ?: Timestamp(0, 0)).toDate().time }
                }
                .logFirestoreErrors(OperationType.LIST, CALLS_COLLECTION, uid)
                .cancelOnSignOut(uid)
        )
    }.flowOn(Dispatchers.IO)

    fun observeCallHistory(userId: String): Flow<List<CallSession>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || (userId.isNotBlank() && uid != userId)) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection(CALLS_COLLECTION)
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { (it.createdAt ?: Timestamp(0, 0)).toDate().time }
                        .take(40)
                }
                .logFirestoreErrors(OperationType.LIST, CALLS_COLLECTION, uid)
                .cancelOnSignOut(uid)
        )
    }.flowOn(Dispatchers.IO)

    fun observeCallSession(callId: String): Flow<CallSession?> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || callId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "$CALLS_COLLECTION/$callId"
        emitAll(
            db.collection(CALLS_COLLECTION).document(callId)
                .snapshots()
                .map { it.toObject(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.GET, path, uid)
                .cancelOnSignOut(uid)
        )
    }.flowOn(Dispatchers.IO)

    suspend fun getCallSession(callId: String): CallSession? = withContext(Dispatchers.IO) {
        requireUserId()
        runCatching {
            db.collection(CALLS_COLLECTION).document(callId)
                .get()
                .await()
                .toObject(CallSession::class.java)
        }.getOrNull()
    }

    fun observeRemoteCandidates(callId: String, currentUserId: String): Flow<List<IceCandidateSignal>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || callId.isBlank() || (currentUserId.isNotBlank() && uid != currentUserId)) {
            emit(emptyList())
            return@flow
        }
        val path = "$CALLS_COLLECTION/$callId/$CANDIDATES_SUBCOLLECTION"
        emitAll(
            db.collection(CALLS_COLLECTION)
                .document(callId)
                .collection(CANDIDATES_SUBCOLLECTION)
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(IceCandidateSignal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.senderId != uid }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
                .cancelOnSignOut(uid)
        )
    }.flowOn(Dispatchers.IO)

    fun allocateCallId(): String = db.collection(CALLS_COLLECTION).document().id

    suspend fun createCallSession(
        callId: String,
        callerProfile: UserProfile,
        target: CallTarget,
        callType: String,
        qualityPreset: CallQualityPreset,
        offerSdp: String
    ): Result<CallSession> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            require(uid == callerProfile.userId) { "Authenticated user mismatch." }
            require(target.userId.isNotBlank() && target.userId != uid) { "Select another user to call." }
            require(offerSdp.length in 10..60_000) { "Invalid WebRTC offer SDP." }

            val participantIds = listOf(uid, target.userId)
            val declineToken = java.util.UUID.randomUUID().toString().replace("-", "")
            val callerName = callerProfile.displayName.orEmpty().take(60).ifBlank { "Member" }
            val calleeName = target.displayName.take(60).ifBlank { "Member" }
            val docRef = db.collection(CALLS_COLLECTION).document(callId)
            val payload = mutableMapOf<String, Any>(
                "callerId" to uid,
                "callerName" to callerName,
                "calleeId" to target.userId,
                "calleeName" to calleeName,
                "participantIds" to participantIds,
                "conversationId" to target.conversationId,
                "callType" to callType,
                "qualityPreset" to qualityPreset.wireValue,
                "status" to CallSession.STATUS_RINGING,
                "offerSdp" to offerSdp,
                "declineToken" to declineToken,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            callerProfile.photoUrl.orEmpty().takeIf { it.isNotBlank() && it.length <= 500 }?.let {
                payload["callerPhotoUrl"] = it
            }
            target.photoUrl?.takeIf { it.isNotBlank() && it.length <= 500 }?.let {
                payload["calleePhotoUrl"] = it
            }

            try {
                docRef.set(payload).await()
                CallSession(
                    id = callId,
                    callerId = uid,
                    callerName = callerName,
                    callerPhotoUrl = payload["callerPhotoUrl"] as String?,
                    calleeId = target.userId,
                    calleeName = calleeName,
                    calleePhotoUrl = payload["calleePhotoUrl"] as String?,
                    participantIds = participantIds,
                    conversationId = target.conversationId,
                    callType = callType,
                    qualityPreset = qualityPreset.wireValue,
                    status = CallSession.STATUS_RINGING,
                    offerSdp = offerSdp,
                    declineToken = declineToken
                ).also { createdSession ->
                    PushNotificationDispatcher.dispatchIncomingCallPushAsync(createdSession)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, docRef.path, auth)
                throw e
            }
        }
    }

    suspend fun acceptCall(callId: String, answerSdp: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            requireUserId()
            require(answerSdp.length in 10..60_000) { "Invalid WebRTC answer SDP." }
            val docRef = db.collection(CALLS_COLLECTION).document(callId)
            try {
                docRef.update(
                    mapOf(
                        "status" to CallSession.STATUS_ACCEPTED,
                        "answerSdp" to answerSdp,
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

    suspend fun declineCall(
        callId: String,
        recipientIds: List<String> = emptyList()
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val docRef = db.collection(CALLS_COLLECTION).document(callId)
            try {
                val resolvedParticipants = recipientIds.ifEmpty {
                    runCatching {
                        docRef.get().await().toObject(CallSession::class.java)?.participantIds.orEmpty()
                    }.getOrDefault(emptyList())
                }
                docRef.update(
                    mapOf(
                        "status" to CallSession.STATUS_DECLINED,
                        "endedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                PushNotificationDispatcher.dispatchCallEndedPushAsync(
                    callId = callId,
                    status = CallSession.STATUS_DECLINED,
                    recipientIds = resolvedParticipants
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED && isAlreadyTerminal(docRef)) {
                    return@runCatching
                }
                handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
                throw e
            }
        }
    }

    suspend fun endCall(
        callId: String,
        asMissed: Boolean = false,
        recipientIds: List<String> = emptyList()
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val docRef = db.collection(CALLS_COLLECTION).document(callId)
            val status = if (asMissed) CallSession.STATUS_MISSED else CallSession.STATUS_ENDED
            try {
                val resolvedParticipants = recipientIds.ifEmpty {
                    runCatching {
                        docRef.get().await().toObject(CallSession::class.java)?.participantIds.orEmpty()
                    }.getOrDefault(emptyList())
                }
                docRef.update(
                    mapOf(
                        "status" to status,
                        "endedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                PushNotificationDispatcher.dispatchCallEndedPushAsync(
                    callId = callId,
                    status = status,
                    recipientIds = resolvedParticipants
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED && isAlreadyTerminal(docRef)) {
                    return@runCatching
                }
                handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
                throw e
            }
        }
    }

    private suspend fun isAlreadyTerminal(docRef: com.google.firebase.firestore.DocumentReference): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val snap = docRef.get().await()
                val currentStatus = snap.getString("status")
                !snap.exists() || currentStatus in CallSession.TERMINAL_STATUSES
            }.getOrDefault(false)
        }

    suspend fun updateQualityPreset(callId: String, qualityPreset: CallQualityPreset): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                requireUserId()
                val docRef = db.collection(CALLS_COLLECTION).document(callId)
                try {
                    docRef.update(
                        mapOf(
                            "qualityPreset" to qualityPreset.wireValue,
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

    suspend fun sendIceCandidate(
        callId: String,
        participantIds: List<String>,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = requireUserId()
            val trimmedCandidate = candidate.trim()
            if (callId.isBlank() || trimmedCandidate.isEmpty()) {
                return@runCatching
            }
            val normalizedParticipants = participantIds.distinct()
            require(normalizedParticipants.size == 2 && uid in normalizedParticipants) {
                "Invalid call participants."
            }
            val candidateRef = db.collection(CALLS_COLLECTION)
                .document(callId)
                .collection(CANDIDATES_SUBCOLLECTION)
                .document()
            val payload = mapOf(
                "callId" to callId,
                "senderId" to uid,
                "participantIds" to normalizedParticipants,
                "sdpMid" to sdpMid.take(64),
                "sdpMLineIndex" to sdpMLineIndex.coerceIn(0, 32),
                "candidate" to trimmedCandidate.take(2000),
                "createdAt" to FieldValue.serverTimestamp()
            )
            try {
                candidateRef.set(payload).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, candidateRef.path, auth)
                throw e
            }
        }
    }

    companion object {
        const val CALLS_COLLECTION = "calls"
        const val CANDIDATES_SUBCOLLECTION = "candidates"
    }
}
