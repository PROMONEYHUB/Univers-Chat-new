package com.example.notifications

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.example.FirebaseBootstrap
import com.example.data.model.Conversation
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Handles Firebase Cloud Messaging (FCM) background & killed-state push notifications for Univers Chat.
 *
 * All pushes from the backend use high-priority DATA-ONLY payloads so Android OS invokes
 * onMessageReceived() directly even when the app has been closed from Recents or is in Doze mode.
 */
open class MyFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Preserved until the Push Worker backend migrates from FCM registration tokens to FIDs.
    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.i(TAG, "New FCM registration token received")

        FirebaseBootstrap.ensureInitialized(applicationContext)

        if (FcmTokenManager.isSigningOut()) {
            Log.d(TAG, "Ignoring refreshed token because user is currently signing out.")
            return
        }

        FcmTokenManager.onTokenRefreshed(applicationContext, token)

        serviceScope.launch {
            PushNotificationDispatcher.register(token)
            val currentUid = FirebaseBootstrap.auth(applicationContext).currentUser?.uid
            if (!currentUid.isNullOrBlank()) {
                saveTokenToFirestore(applicationContext, currentUid, token)
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        FirebaseBootstrap.ensureInitialized(applicationContext)

        val data = remoteMessage.data
        if (data.isEmpty()) {
            Log.d(TAG, "RemoteMessage received without custom data payload.")
            return
        }

        val type = data["type"] ?: "message"
        val currentUserId = FirebaseBootstrap.auth(applicationContext).currentUser?.uid

        Log.d(TAG, "FCM data-only payload received: type=$type")

        if (currentUserId.isNullOrBlank()) {
            Log.d(TAG, "Ignoring FCM push type=$type because user is signed out.")
            return
        }

        when (type) {
            "call", "call_incoming" -> {
                val callId = data["callId"] ?: data["call_id"] ?: return
                val callerId = data["callerId"] ?: data["caller_id"] ?: data["fromUid"].orEmpty()

                if (callerId.isNotBlank() && callerId == currentUserId) {
                    Log.d(TAG, "Ignoring incoming call push originating from self: $callId")
                    return
                }
                if (NotificationHelper.isSenderBlockedLocally(applicationContext, callerId)) {
                    Log.d(TAG, "Ignoring incoming call from locally blocked user: $callerId")
                    return
                }
                if (!NotificationHelper.areNotificationsEnabledLocally(applicationContext)) {
                    Log.d(TAG, "Notifications disabled locally; suppressing incoming call alert.")
                    return
                }

                val callerName = data["callerName"] ?: data["caller_name"] ?: data["title"] ?: "Incoming Call"
                val callerPhoto = data["callerPhotoUrl"] ?: data["caller_photo"]
                val callType = data["callType"] ?: data["call_type"] ?: "audio"
                val isVideo = callType.equals("video", ignoreCase = true) ||
                    (data["isVideoCall"] ?: data["is_video_call"])?.toBooleanStrictOrNull() ?: false
                val conversationId = data["chatId"] ?: data["conversationId"] ?: data["conversation_id"]

                Log.i(TAG, "Displaying incoming call alert: callId=$callId, caller=$callerName, isVideo=$isVideo")
                NotificationHelper.showIncomingCallNotification(
                    context = applicationContext,
                    callId = callId,
                    callerId = callerId,
                    callerName = callerName,
                    callerPhotoUrl = callerPhoto,
                    isVideoCall = isVideo,
                    conversationId = conversationId
                )
            }

            "call_cancel", "call_ended", "call_cancelled", "call_declined", "call_missed" -> {
                val callId = data["callId"] ?: data["call_id"] ?: return
                Log.i(TAG, "Call cancellation received for callId=$callId (status=$type)")

                NotificationHelper.cancelCallNotification(applicationContext, callId)

                val dismissIntent = Intent(NotificationHelper.ACTION_DISMISS_INCOMING_CALL).apply {
                    putExtra(NotificationHelper.EXTRA_CALL_ID, callId)
                }
                applicationContext.sendBroadcast(dismissIntent)
                LocalBroadcastManager.getInstance(applicationContext).sendBroadcast(dismissIntent)
            }

            "message" -> {
                val convId = data["chatId"] ?: data["conversationId"] ?: data["conversation_id"] ?: return
                val senderId = data["senderId"] ?: data["sender_id"] ?: data["fromUid"].orEmpty()

                if (senderId.isNotBlank() && senderId == currentUserId) {
                    return
                }
                if (NotificationHelper.isSenderBlockedLocally(applicationContext, senderId)) {
                    Log.d(TAG, "Ignoring message push from blocked user: $senderId")
                    return
                }

                val isViewingThisChat = MessageNotificationCoordinator.isAppInForeground() &&
                    MessageNotificationCoordinator.getActiveConversationId() == convId

                if (!isViewingThisChat && NotificationHelper.areNotificationsEnabledLocally(applicationContext)) {
                    val messageIdForPreview = data["messageId"] ?: data["message_id"]
                    displayMessageNotification(
                        convId = convId,
                        currentUserId = currentUserId,
                        messageId = messageIdForPreview,
                        data = data
                    )
                } else if (isViewingThisChat) {
                    Log.d(TAG, "Message received while active conversation $convId is focused; skipping alert.")
                }

                // Acknowledge delivery before returning from onMessageReceived so Android does not freeze the process mid-write
                val messageId = data["messageId"] ?: data["message_id"]
                if (!messageId.isNullOrBlank()) {
                    runBlocking(Dispatchers.IO) {
                        withTimeoutOrNull(3500L) {
                            runCatching {
                                val db = FirebaseBootstrap.firestore(applicationContext)
                                db.collection("chats")
                                    .document(convId)
                                    .collection("messages")
                                    .document(messageId)
                                    .update(
                                        mapOf(
                                            "deliveredTo.$currentUserId" to FieldValue.serverTimestamp(),
                                            "updatedAt" to FieldValue.serverTimestamp()
                                        )
                                    )
                                    .await()
                                Log.d(TAG, "Acknowledged deliveredTo.$currentUserId for message $messageId in $convId")
                            }.onFailure { err ->
                                Log.w(TAG, "Failed acknowledging delivery for $messageId: ${err.message}")
                            }
                        }
                    }
                }
            }

            "contact_joined" -> {
                if (!NotificationHelper.areNotificationsEnabledLocally(applicationContext)) return
                val joinedUserId = data["joinedUserId"] ?: data["joined_user_id"] ?: return
                val displayName = data["joinedDisplayName"] ?: data["joined_display_name"] ?: "Your contact"
                NotificationHelper.showContactJoinedNotification(
                    context = applicationContext,
                    contactDisplayName = displayName,
                    joinedUserId = joinedUserId
                )
            }
        }
    }

    private fun displayMessageNotification(
        convId: String,
        currentUserId: String,
        messageId: String?,
        data: Map<String, String>
    ) {
        val convTitle = data["conversationTitle"] ?: data["conversation_title"] ?: data["title"] ?: "Bubble Chat"
        val senderName = data["senderName"] ?: data["sender_name"] ?: "Member"
        val rawText = data["text"] ?: data["message_text"] ?: data["body"] ?: "New message"
        val isGroup = (data["isGroup"] ?: data["is_group"])?.toBooleanStrictOrNull() ?: false
        val timestamp = data["timestamp"]?.toLongOrNull() ?: System.currentTimeMillis()

        val localPrefs = applicationContext.getSharedPreferences("univers_chat_prefs", Context.MODE_PRIVATE)
        val vibrateEnabled = localPrefs.getBoolean("vibrate_enabled", true)

        val resolvedText = runBlocking(Dispatchers.IO) {
            NotificationPreviewResolver.resolvePreviewForNotification(
                context = applicationContext,
                db = FirebaseBootstrap.firestore(applicationContext),
                currentUserId = currentUserId,
                conversationId = convId,
                rawPreview = rawText,
                messageId = messageId
            )
        }

        val conversation = Conversation(
            id = convId,
            type = if (isGroup) Conversation.TYPE_GROUP else Conversation.TYPE_DIRECT,
            name = convTitle,
            title = convTitle
        )

        NotificationHelper.showIncomingMessageNotification(
            context = applicationContext,
            conversation = conversation,
            conversationTitle = convTitle,
            senderName = senderName,
            messageText = resolvedText,
            timestampMillis = timestamp,
            vibrateEnabled = vibrateEnabled
        )
    }

    companion object {
        private const val TAG = "MyFirebaseMessagingService"

        suspend fun saveTokenToFirestore(context: Context, userId: String, token: String) {
            if (userId.isBlank() || token.isBlank()) return
            val db = FirebaseBootstrap.firestore(context)

            runCatching {
                db.collection("users")
                    .document(userId)
                    .collection("private")
                    .document("settings")
                    .set(
                        mapOf(
                            "userId" to userId,
                            "fcmTokens" to FieldValue.arrayUnion(token),
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    )
                    .await()
                Log.d(TAG, "Saved FCM token to users/$userId/private/settings")
            }.onFailure { err ->
                Log.e(TAG, "Failed saving FCM token to users/$userId/private/settings: ${err.message}", err)
            }
        }
    }
}
