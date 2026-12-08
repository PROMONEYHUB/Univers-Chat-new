package com.example.notifications

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.example.R
import com.example.calls.IncomingCallActivity
import com.example.data.model.Conversation
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Handles Firebase Cloud Messaging (FCM) background push notifications for Univers Chat.
 *
 * Responsibilities:
 * 1. onNewToken: Rotates and synchronizes device registration tokens to Firestore `private_users`
 *    collection and local SharedPreferences.
 * 2. onMessageReceived:
 *    - type="call_incoming": Launches full-screen intent to IncomingCallActivity with foreground service ringtone.
 *    - type="call_ended" / "call_cancelled" / "call_missed": Cancels notification and dismisses ringing UI.
 *    - type="message": Displays high-priority grouped message notification with inline Reply & Mark Read actions.
 */
open class MyFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.i(TAG, "New FCM registration token received: $token")

        if (FcmTokenManager.isSigningOut()) {
            Log.d(TAG, "Ignoring refreshed token because user is currently signing out.")
            return
        }

        // 1. Persist in SharedPreferences via FcmTokenManager
        FcmTokenManager.onTokenRefreshed(applicationContext, token)

        // 2. Synchronize to Firestore collections immediately if user is signed in
        val currentUid = Firebase.auth.currentUser?.uid
        if (!currentUid.isNullOrBlank()) {
            serviceScope.launch {
                saveTokenToFirestore(applicationContext, currentUid, token)
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val data = remoteMessage.data
        if (data.isEmpty()) {
            Log.d(TAG, "RemoteMessage received without custom data payload.")
            return
        }

        val type = data["type"] ?: "message"
        val currentUserId = Firebase.auth.currentUser?.uid

        Log.d(TAG, "FCM data-only payload received: type=$type, data=$data")

        when (type) {
            "call_incoming" -> {
                // Support both camelCase and snake_case keys from backend payloads
                val callId = data["callId"] ?: data["call_id"] ?: return
                val callerId = data["callerId"] ?: data["caller_id"].orEmpty()

                // Suppress ringing if the current device initiated the call
                if (currentUserId != null && callerId.isNotBlank() && callerId == currentUserId) {
                    Log.d(TAG, "Ignoring incoming call push originating from self: $callId")
                    return
                }

                val callerName = data["callerName"] ?: data["caller_name"] ?: "Incoming Call"
                val callerPhoto = data["callerPhotoUrl"] ?: data["caller_photo"]
                val isVideo = (data["isVideoCall"] ?: data["is_video_call"])?.toBooleanStrictOrNull() ?: false
                val conversationId = data["conversationId"] ?: data["conversation_id"]

                Log.i(TAG, "Displaying full-screen incoming call notification: callId=$callId, caller=$callerName, isVideo=$isVideo")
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

            "call_ended", "call_cancelled", "call_declined", "call_missed" -> {
                val callId = data["callId"] ?: data["call_id"] ?: return
                Log.i(TAG, "Call cancellation received for callId=$callId (status=$type)")

                // Cancel the notification immediately
                NotificationHelper.cancelCallNotification(applicationContext, callId)

                // Broadcast dismissal to active IncomingCallActivity or ringing services
                val dismissIntent = Intent(NotificationHelper.ACTION_DISMISS_INCOMING_CALL).apply {
                    putExtra(NotificationHelper.EXTRA_CALL_ID, callId)
                }
                applicationContext.sendBroadcast(dismissIntent)
                LocalBroadcastManager.getInstance(applicationContext).sendBroadcast(dismissIntent)
            }

            "message" -> {
                val convId = data["conversationId"] ?: data["conversation_id"] ?: return
                val senderId = data["senderId"] ?: data["sender_id"].orEmpty()

                // Never alert for own messages
                if (currentUserId != null && senderId.isNotBlank() && senderId == currentUserId) {
                    return
                }

                val messageId = data["messageId"] ?: data["message_id"]

                // Real client delivery tracking: update deliveredTo map in Firestore
                if (!messageId.isNullOrBlank() && currentUserId != null) {
                    serviceScope.launch {
                        runCatching {
                            val db = FirebaseFirestore.getInstance(getString(R.string.firestore_database_id))
                            db.collection("conversations")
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

                // If chat is actively open and focused in the foreground, suppress notification
                if (MessageNotificationCoordinator.isAppInForeground() &&
                    MessageNotificationCoordinator.getActiveConversationId() == convId
                ) {
                    Log.d(TAG, "Message received while active conversation $convId is focused; skipping alert.")
                    return
                }

                // Server already filtered muted users; show notification immediately without extra Firestore read
                displayMessageNotification(convId, data)
            }

            "contact_joined" -> {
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

    private fun displayMessageNotification(convId: String, data: Map<String, String>) {
        val convTitle = data["conversationTitle"] ?: data["conversation_title"] ?: data["title"] ?: "Univers Chat"
        val senderName = data["senderName"] ?: data["sender_name"] ?: "Member"
        val messageText = data["text"] ?: data["message_text"] ?: data["body"] ?: "New message"
        val isGroup = (data["isGroup"] ?: data["is_group"])?.toBooleanStrictOrNull() ?: false
        val timestamp = data["timestamp"]?.toLongOrNull() ?: System.currentTimeMillis()

        val conversation = Conversation(
            id = convId,
            type = if (isGroup) Conversation.TYPE_GROUP else Conversation.TYPE_DIRECT,
            title = convTitle
        )

        NotificationHelper.showIncomingMessageNotification(
            context = applicationContext,
            conversation = conversation,
            conversationTitle = convTitle,
            senderName = senderName,
            messageText = messageText,
            timestampMillis = timestamp
        )
    }

    companion object {
        private const val TAG = "MyFirebaseMessagingService"

        /**
         * Saves the FCM registration token to `private_users/{userId}` in Firestore.
         * Logs failures explicitly rather than swallowing errors.
         */
        suspend fun saveTokenToFirestore(context: Context, userId: String, token: String) {
            if (userId.isBlank() || token.isBlank()) return
            val dbId = context.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(dbId)

            runCatching {
                db.collection("private_users")
                    .document(userId)
                    .update(
                        mapOf(
                            "fcmTokens" to FieldValue.arrayUnion(token),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .await()
                Log.d(TAG, "Saved FCM token to private_users/$userId")
            }.onFailure { err ->
                Log.e(TAG, "Failed saving FCM token to private_users/$userId: ${err.message}", err)
            }
        }
    }
}
