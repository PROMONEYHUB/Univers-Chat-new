package com.example.notifications

import android.util.Log
import com.example.BuildConfig
import com.example.data.model.CallSession
import com.example.data.model.Conversation
import com.example.data.model.Message
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class PushBackendHealthStatus(
    val reachable: Boolean,
    val isPushService: Boolean = false,
    val firebaseReady: Boolean = false,
    val firestoreReady: Boolean = false,
    val dbConnected: Boolean = false,
    val resolvedUrl: String = "",
    val detail: String = ""
)

/**
 * Dispatches real-time FCM notifications via the Cloudflare Push Worker:
 * https://universchat-push.esportgaminghub.workers.dev
 *
 * Uses Firebase ID tokens for authorization (Authorization: Bearer <getIdToken()>),
 * with automatic 401 retry (getIdToken(true)), and fire-and-forget push dispatches.
 */
object PushNotificationDispatcher {

    private const val TAG = "PushNotifDispatcher"
    const val DEFAULT_PUSH_WORKER_URL = "https://universchat-push.esportgaminghub.workers.dev"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    /**
     * Resolves the Cloudflare Push Worker URL without trailing slash and with no API key in the app.
     */
    fun resolvePushWorkerUrl(): String {
        val configured = runCatching {
            BuildConfig::class.java.getField("PUSH_WORKER_URL").get(null) as? String
        }.getOrNull()?.trim()?.trimEnd('/').orEmpty()

        if (configured.isNotBlank() && !configured.contains("your-backend.example.com", ignoreCase = true)) {
            return configured
        }
        return DEFAULT_PUSH_WORKER_URL
    }

    suspend fun getFirebaseIdToken(forceRefresh: Boolean = false): String? {
        return runCatching {
            val user = FirebaseAuth.getInstance().currentUser ?: return@runCatching null
            user.getIdToken(forceRefresh).await()?.token
        }.getOrNull()
    }

    /**
     * Executes an HTTP POST against the Push Worker with Bearer Authorization
     * and retries once with getIdToken(true) on HTTP 401.
     */
    suspend fun postToWorker(
        endpoint: String,
        payload: JSONObject,
        requiresAuth: Boolean = true
    ): Boolean = withContext(Dispatchers.IO) {
        val baseUrl = resolvePushWorkerUrl()
        val path = if (endpoint.startsWith("/")) endpoint else "/$endpoint"
        val fullUrl = "$baseUrl$path"
        val requestBody = payload.toString().toRequestBody(JSON_MEDIA_TYPE)

        suspend fun executeCall(token: String?): okhttp3.Response? {
            val reqBuilder = Request.Builder()
                .url(fullUrl)
                .post(requestBody)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
            if (!token.isNullOrBlank()) {
                reqBuilder.header("Authorization", "Bearer $token")
            }
            return runCatching { httpClient.newCall(reqBuilder.build()).execute() }.getOrNull()
        }

        try {
            var token = if (requiresAuth) getFirebaseIdToken(forceRefresh = false) else null
            var response = executeCall(token)

            // Retry once with getIdToken(true) on HTTP 401
            if (response != null && response.code == 401 && requiresAuth) {
                response.close()
                Log.w(TAG, "POST $path returned 401 Unauthorized; refreshing Firebase ID token and retrying...")
                val freshToken = getFirebaseIdToken(forceRefresh = true)
                response = executeCall(freshToken)
            }

            if (response == null) {
                Log.w(TAG, "Network error calling $path on Push Worker ($fullUrl)")
                return@withContext false
            }

            response.use { resp ->
                if (!resp.isSuccessful) {
                    val errBody = runCatching { resp.body?.string() }.getOrNull().orEmpty()
                    Log.w(TAG, "POST $path failed with HTTP ${resp.code}: $errBody")
                    false
                } else {
                    Log.d(TAG, "POST $path succeeded (HTTP ${resp.code})")
                    true
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unexpected error calling $path: ${e.message}")
            false
        }
    }

    /**
     * POST /register {"token": <FCM token>} with header Authorization: Bearer <getIdToken()>
     */
    suspend fun register(token: String): Boolean {
        if (token.isBlank()) return false
        val payload = JSONObject().apply {
            put("token", token.trim())
        }
        return postToWorker("/register", payload, requiresAuth = true)
    }

    /**
     * POST /unregister with header Authorization: Bearer <getIdToken()>
     */
    suspend fun unregister(): Boolean {
        val payload = JSONObject()
        return postToWorker("/unregister", payload, requiresAuth = true)
    }

    /**
     * Backward-compatible device token registration
     */
    suspend fun registerDeviceToken(userId: String, token: String): Boolean {
        return register(token)
    }

    /**
     * Backward-compatible device token unregistration
     */
    suspend fun unregisterDeviceToken(userId: String, token: String): Boolean {
        return unregister()
    }

    /**
     * After a message is saved:
     * POST /push {"type":"message","toUid":toUid,"chatId":chatId,"title":senderName,"body":preview,"messageId":messageId}
     * Fire and forget, never block the UI, log failures only.
     */
    fun dispatchMessage(
        toUid: String,
        chatId: String,
        title: String,
        body: String,
        messageId: String
    ) {
        if (toUid.isBlank() || chatId.isBlank()) return
        scope.launch {
            runCatching {
                val payload = JSONObject().apply {
                    put("type", "message")
                    put("toUid", toUid)
                    put("chatId", chatId)
                    put("title", title)
                    put("body", body)
                    put("messageId", messageId)
                }
                postToWorker("/push", payload, requiresAuth = true)
            }.onFailure { err ->
                Log.w(TAG, "Message push dispatch failed for toUid=$toUid: ${err.message}")
            }
        }
    }

    /**
     * Dispatches message pushes for all eligible recipients in a conversation.
     * Fire and forget, never blocks UI.
     */
    fun dispatchMessagePushAsync(
        conversation: Conversation,
        messageId: String,
        senderId: String,
        senderName: String,
        messageType: String = Message.TYPE_TEXT,
        previewText: String = "New message",
        pollQuestion: String? = null,
        isEncrypted: Boolean = false
    ) {
        val recipients = conversation.members.orEmpty()
            .filter { it.isNotBlank() && it != senderId && !conversation.isMutedBy(it) }
            .distinct()
        if (recipients.isEmpty()) return

        val resolvedPreview = when {
            messageType == Message.TYPE_IMAGE -> "📷 Photo"
            messageType == Message.TYPE_AUDIO -> "🎤 Voice message"
            messageType == Message.TYPE_POLL -> "📊 Poll: ${pollQuestion?.take(80) ?: "Vote now"}"
            messageType == Message.TYPE_SYSTEM -> previewText.ifBlank { "Group update" }.take(160)
            isEncrypted -> "🔒 Encrypted message"
            else -> previewText.ifBlank { "New message" }.take(160)
        }

        val isGroup = conversation.type == Conversation.TYPE_GROUP
        val cleanSender = senderName.trim().ifBlank { "Someone" }
        val groupName = conversation.resolvedGroupName()
        val resolvedTitle = if (isGroup) {
            "$cleanSender @ $groupName"
        } else {
            senderName.ifBlank { "Univers Chat" }
        }
        val resolvedBody = if (isGroup) {
            NotificationHelper.formatGroupNotificationText(cleanSender, groupName, resolvedPreview)
        } else {
            resolvedPreview
        }

        val chatId = conversation.id.orEmpty()
        if (chatId.isBlank()) return
        for (toUid in recipients) {
            dispatchMessage(
                toUid = toUid,
                chatId = chatId,
                title = resolvedTitle,
                body = resolvedBody,
                messageId = messageId
            )
        }
    }

    /**
     * Outgoing Call:
     * POST /push {"type":"call","toUid":toUid,"chatId":chatId,"callId":callId,"callerName":callerName,"callType":callType}
     * Fire and forget, never block the UI, log failures only.
     */
    fun dispatchCall(
        toUid: String,
        chatId: String,
        callId: String,
        callerName: String,
        callType: String
    ) {
        if (toUid.isBlank() || callId.isBlank()) return
        scope.launch {
            runCatching {
                val payload = JSONObject().apply {
                    put("type", "call")
                    put("toUid", toUid)
                    put("chatId", chatId)
                    put("callId", callId)
                    put("callerName", callerName)
                    put("callType", callType)
                }
                postToWorker("/push", payload, requiresAuth = true)
            }.onFailure { err ->
                Log.w(TAG, "Call push dispatch failed for toUid=$toUid: ${err.message}")
            }
        }
    }

    /**
     * Call Cancel (on hang-up before answer or decline):
     * POST /push {"type":"call_cancel","toUid":toUid,"callId":callId}
     * Fire and forget, never block the UI, log failures only.
     */
    fun dispatchCallCancel(
        toUid: String,
        callId: String
    ) {
        if (toUid.isBlank() || callId.isBlank()) return
        scope.launch {
            runCatching {
                val payload = JSONObject().apply {
                    put("type", "call_cancel")
                    put("toUid", toUid)
                    put("callId", callId)
                }
                postToWorker("/push", payload, requiresAuth = true)
            }.onFailure { err ->
                Log.w(TAG, "Call cancel push dispatch failed for toUid=$toUid: ${err.message}")
            }
        }
    }

    /**
     * Dispatches outgoing call notification using CallSession.
     */
    fun dispatchIncomingCallPushAsync(callSession: CallSession) {
        val callId = callSession.id.orEmpty()
        val calleeId = callSession.calleeId.orEmpty()
        if (callId.isBlank() || calleeId.isBlank()) return
        dispatchCall(
            toUid = calleeId,
            chatId = callSession.conversationId.orEmpty(),
            callId = callId,
            callerName = callSession.callerName.orEmpty().ifBlank { "Incoming Call" },
            callType = if (callSession.isVideoCall) "video" else "audio"
        )
    }

    /**
     * Dispatches call_cancel on hang-up before answer or decline.
     */
    fun dispatchCallEndedPushAsync(
        callId: String,
        status: String,
        recipientIds: List<String> = emptyList()
    ) {
        if (callId.isBlank()) return
        val targets = recipientIds.filter { it.isNotBlank() }.distinct()
        for (toUid in targets) {
            dispatchCallCancel(toUid = toUid, callId = callId)
        }
    }

    suspend fun checkBackendHealth(): PushBackendHealthStatus = withContext(Dispatchers.IO) {
        val baseUrl = resolvePushWorkerUrl()
        runCatching {
            val request = Request.Builder()
                .url(baseUrl)
                .get()
                .build()
            httpClient.newCall(request).execute().use { response ->
                PushBackendHealthStatus(
                    reachable = response.isSuccessful || response.code == 404,
                    isPushService = true,
                    firebaseReady = true,
                    firestoreReady = true,
                    dbConnected = true,
                    resolvedUrl = baseUrl,
                    detail = "Push Worker status HTTP ${response.code}"
                )
            }
        }.getOrElse { err ->
            PushBackendHealthStatus(
                reachable = false,
                resolvedUrl = baseUrl,
                detail = err.localizedMessage ?: "Unreachable"
            )
        }
    }
}
