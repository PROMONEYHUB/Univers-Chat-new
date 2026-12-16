package com.example.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.Conversation

object NotificationHelper {

    const val CHANNEL_MESSAGES = "messages"
    const val CHANNEL_MESSAGES_LEGACY = "univers_chat_messages"
    const val CHANNEL_SYNC_STATUS = "univers_chat_live_sync"
    const val CHANNEL_CALLS = "calls"
    const val CHANNEL_CALLS_LEGACY = "univers_chat_calls"
    const val CHANNEL_CONTACTS = "contacts"
    const val CHANNEL_CONTACTS_LEGACY = "univers_chat_contacts"
    const val SERVICE_NOTIFICATION_ID = 9001

    const val EXTRA_CONVERSATION_ID = "extra_conversation_id"
    const val EXTRA_JOINED_USER_ID = "extra_joined_user_id"
    const val EXTRA_CALL_ID = "extra_call_id"
    const val EXTRA_CALLER_ID = "extra_caller_id"
    const val EXTRA_CALLER_NAME = "extra_caller_name"
    const val EXTRA_CALLER_PHOTO = "extra_caller_photo"
    const val EXTRA_IS_VIDEO_CALL = "extra_is_video_call"
    const val KEY_INLINE_REPLY = "key_inline_reply"
    const val ACTION_INLINE_REPLY = "com.example.notifications.ACTION_INLINE_REPLY"
    const val ACTION_MARK_READ = "com.example.notifications.ACTION_MARK_READ"
    const val ACTION_ACCEPT_CALL = "com.example.notifications.ACTION_ACCEPT_CALL"
    const val ACTION_DECLINE_CALL = "com.example.notifications.ACTION_DECLINE_CALL"
    const val ACTION_DISMISS_INCOMING_CALL = "com.example.notifications.ACTION_DISMISS_INCOMING_CALL"

    private const val PRIVACY_PREFS = "univers_notif_privacy_cache"
    private const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
    private const val KEY_BLOCKED_USER_IDS = "blocked_user_ids"

    fun syncPrivacySnapshot(
        context: Context,
        notificationsEnabled: Boolean,
        blockedUserIds: Set<String>
    ) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PRIVACY_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_NOTIFICATIONS_ENABLED, notificationsEnabled)
                .putStringSet(KEY_BLOCKED_USER_IDS, blockedUserIds.toSet())
                .apply()
        }
    }

    fun areNotificationsEnabledLocally(context: Context): Boolean {
        return runCatching {
            context.applicationContext
                .getSharedPreferences(PRIVACY_PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_NOTIFICATIONS_ENABLED, true)
        }.getOrDefault(true)
    }

    fun isSenderBlockedLocally(context: Context, senderId: String?): Boolean {
        if (senderId.isNullOrBlank()) return false
        return runCatching {
            val blocked = context.applicationContext
                .getSharedPreferences(PRIVACY_PREFS, Context.MODE_PRIVATE)
                .getStringSet(KEY_BLOCKED_USER_IDS, emptySet())
                .orEmpty()
            senderId in blocked
        }.getOrDefault(false)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        try {
            val soundUri = runCatching { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) }.getOrNull()
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val messageChannel = NotificationChannel(
                CHANNEL_MESSAGES,
                "Messages",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Real-time direct and group message alerts"
                enableVibration(true)
                enableLights(true)
                lightColor = Color.rgb(0, 122, 255)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(true)
                if (soundUri != null) {
                    setSound(soundUri, audioAttributes)
                } else {
                    setSound(null, null)
                }
            }

            val messageLegacyChannel = NotificationChannel(
                CHANNEL_MESSAGES_LEGACY,
                "Messages (Legacy)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Real-time direct and group message alerts"
                enableVibration(true)
                enableLights(true)
                lightColor = Color.rgb(0, 122, 255)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(true)
                if (soundUri != null) {
                    setSound(soundUri, audioAttributes)
                } else {
                    setSound(null, null)
                }
            }
            manager.createNotificationChannel(messageChannel)
            manager.createNotificationChannel(messageLegacyChannel)

            val syncChannel = NotificationChannel(
                CHANNEL_SYNC_STATUS,
                "Real-time delivery status",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Keeps real-time Univers Chat message alerts active"
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }

            val callRingtoneUri = runCatching { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE) }.getOrNull()
            val callAudioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val callsChannel = NotificationChannel(
                CHANNEL_CALLS,
                "Voice & Video Calls",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Incoming voice and video call alerts"
                enableVibration(true)
                enableLights(true)
                lightColor = Color.rgb(52, 199, 89)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(true)
                if (callRingtoneUri != null) {
                    setSound(callRingtoneUri, callAudioAttributes)
                } else {
                    setSound(null, null)
                }
            }

            val callsLegacyChannel = NotificationChannel(
                CHANNEL_CALLS_LEGACY,
                "Voice & Video Calls (Legacy)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Incoming voice and video call alerts"
                enableVibration(true)
                enableLights(true)
                lightColor = Color.rgb(52, 199, 89)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(true)
                if (callRingtoneUri != null) {
                    setSound(callRingtoneUri, callAudioAttributes)
                } else {
                    setSound(null, null)
                }
            }

            val contactsChannel = NotificationChannel(
                CHANNEL_CONTACTS,
                "Contacts Joined",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a saved contact joins Univers Chat"
                enableVibration(true)
                enableLights(true)
                lightColor = Color.rgb(99, 102, 241)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(true)
                if (soundUri != null) {
                    setSound(soundUri, audioAttributes)
                } else {
                    setSound(null, null)
                }
            }

            val contactsLegacyChannel = NotificationChannel(
                CHANNEL_CONTACTS_LEGACY,
                "Contacts Joined (Legacy)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a saved contact joins Univers Chat"
                enableVibration(true)
                enableLights(true)
                lightColor = Color.rgb(99, 102, 241)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(true)
                if (soundUri != null) {
                    setSound(soundUri, audioAttributes)
                } else {
                    setSound(null, null)
                }
            }

            val aliasChannel = NotificationChannel(
                "messages",
                "Messages",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "High-priority direct and group message alerts"
                enableVibration(true)
                enableLights(true)
                lightColor = Color.rgb(0, 122, 255)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(true)
                if (soundUri != null) {
                    setSound(soundUri, audioAttributes)
                } else {
                    setSound(null, null)
                }
            }

            runCatching { manager.createNotificationChannel(messageChannel) }
            runCatching { manager.createNotificationChannel(aliasChannel) }
            runCatching { manager.createNotificationChannel(syncChannel) }
            runCatching { manager.createNotificationChannel(callsChannel) }
            runCatching { manager.createNotificationChannel(callsLegacyChannel) }
            runCatching { manager.createNotificationChannel(contactsChannel) }
            runCatching { manager.createNotificationChannel(contactsLegacyChannel) }
        } catch (e: Throwable) {
            android.util.Log.e("NotificationHelper", "Failed to ensure notification channels", e)
        }
    }

    fun buildLiveSyncNotification(context: Context): Notification {
        ensureChannels(context)
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_SYNC_STATUS)
            .setSmallIcon(R.drawable.ic_stat_univers_chat)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText("Connected for real-time messages")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPendingIntent)
            .build()
    }

    fun formatGroupNotificationText(
        senderName: String,
        groupName: String,
        messageText: String
    ): String {
        val cleanSender = senderName.trim().ifBlank { "Member" }
        val cleanGroup = groupName.trim().ifBlank { "Group" }
        val cleanMessage = messageText.trim().ifBlank { "New message" }
        return "$cleanSender @ $cleanGroup: $cleanMessage"
    }

    fun buildIncomingMessageNotification(
        context: Context,
        conversation: Conversation,
        conversationTitle: String,
        senderName: String,
        messageText: String,
        timestampMillis: Long,
        vibrateEnabled: Boolean = true
    ): Notification {
        ensureChannels(context)

        val convId = conversation.id.orEmpty().ifBlank { "message_preview" }
        val notifId = notificationIdFor(convId)
        val isGroup = conversation.type == Conversation.TYPE_GROUP
        val resolvedGroupTitle = conversationTitle.trim().ifBlank { conversation.resolvedGroupName() }
        val resolvedSender = senderName.trim().ifBlank { resolvedGroupTitle }
        val formattedText = if (isGroup) {
            formatGroupNotificationText(resolvedSender, resolvedGroupTitle, messageText)
        } else {
            messageText
        }

        val openChatIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CONVERSATION_ID, convId)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            openChatIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val replyIntent = Intent(context, MessageNotificationActionReceiver::class.java).apply {
            action = ACTION_INLINE_REPLY
            putExtra(EXTRA_CONVERSATION_ID, convId)
        }
        val replyPendingIntent = PendingIntent.getBroadcast(
            context,
            notifId + 10_000,
            replyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        val remoteInput = RemoteInput.Builder(KEY_INLINE_REPLY)
            .setLabel("Reply to $resolvedGroupTitle")
            .build()
        val replyAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_send,
            "Reply",
            replyPendingIntent
        )
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(true)
            .build()

        val markReadIntent = Intent(context, MessageNotificationActionReceiver::class.java).apply {
            action = ACTION_MARK_READ
            putExtra(EXTRA_CONVERSATION_ID, conversation.id)
        }
        val markReadPendingIntent = PendingIntent.getBroadcast(
            context,
            notifId + 20_000,
            markReadIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val markReadAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_view,
            "Mark Read",
            markReadPendingIntent
        ).build()

        val selfPerson = Person.Builder().setName("You").build()
        val senderPerson = Person.Builder()
            .setName(resolvedSender)
            .build()

        val messagingStyle = NotificationCompat.MessagingStyle(selfPerson)
            .setGroupConversation(isGroup)
            .also { style ->
                if (isGroup) {
                    style.setConversationTitle(resolvedGroupTitle)
                }
            }
            .addMessage(if (isGroup) formattedText else messageText, timestampMillis, senderPerson)

        val defaults = if (vibrateEnabled) {
            NotificationCompat.DEFAULT_ALL
        } else {
            NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_LIGHTS
        }
        return NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_stat_message)
            .setColor(Color.rgb(0, 122, 255))
            .setContentTitle(if (isGroup) resolvedGroupTitle else resolvedSender)
            .setContentText(formattedText)
            .setStyle(messagingStyle)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(defaults)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setWhen(timestampMillis)
            .setShowWhen(true)
            .setContentIntent(contentPendingIntent)
            .addAction(replyAction)
            .addAction(markReadAction)
            .build()
    }

    fun showIncomingMessageNotification(
        context: Context,
        conversation: Conversation,
        conversationTitle: String,
        senderName: String,
        messageText: String,
        timestampMillis: Long,
        vibrateEnabled: Boolean = true
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val convId = conversation.id.orEmpty()
        if (convId.isBlank()) return
        val notifId = notificationIdFor(convId)
        val notification = buildIncomingMessageNotification(
            context = context,
            conversation = conversation,
            conversationTitle = conversationTitle,
            senderName = senderName,
            messageText = messageText,
            timestampMillis = timestampMillis,
            vibrateEnabled = vibrateEnabled
        )

        try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    fun showContactJoinedNotification(
        context: Context,
        contactDisplayName: String,
        joinedUserId: String
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val notifId = (("contact_joined_$joinedUserId").hashCode() and 0x0FFFFFFF).coerceAtLeast(30_000)
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_JOINED_USER_ID, joinedUserId)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "$contactDisplayName joined Univers Chat"
        val body = "Your contact is now on Univers Chat."

        val notification = NotificationCompat.Builder(context, CHANNEL_CONTACTS)
            .setSmallIcon(R.drawable.ic_stat_univers_chat)
            .setColor(Color.rgb(99, 102, 241))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    fun cancelConversationNotification(context: Context, conversationId: String) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(notificationIdFor(conversationId))
        }
    }

    fun notificationIdFor(conversationId: String): Int {
        return (conversationId.hashCode() and 0x0FFFFFFF).coerceAtLeast(1000)
    }

    fun callNotificationIdFor(callId: String): Int {
        return ((callId.hashCode() and 0x0FFFFFFF) + 50_000).coerceAtLeast(50_000)
    }

    fun buildIncomingCallNotification(
        context: Context,
        callId: String,
        callerId: String = "",
        callerName: String = "",
        callerPhotoUrl: String? = null,
        isVideoCall: Boolean = false,
        conversationId: String? = null,
        silent: Boolean = false
    ): Notification {
        ensureChannels(context)
        val notifId = callNotificationIdFor(callId)

        // Full Screen Intent to IncomingCallActivity
        val fullScreenIntent = Intent(context, com.example.calls.IncomingCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_CALLER_ID, callerId)
            putExtra(EXTRA_CALLER_NAME, callerName)
            putExtra(EXTRA_CALLER_PHOTO, callerPhotoUrl)
            putExtra(EXTRA_IS_VIDEO_CALL, isVideoCall)
            putExtra(EXTRA_CONVERSATION_ID, conversationId)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Notification Action: Accept
        val acceptIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            action = ACTION_ACCEPT_CALL
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_CALLER_ID, callerId)
            putExtra(EXTRA_CALLER_NAME, callerName)
            putExtra(EXTRA_IS_VIDEO_CALL, isVideoCall)
        }
        val acceptPendingIntent = PendingIntent.getActivity(
            context,
            notifId + 1,
            acceptIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val acceptAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_call,
            "Accept",
            acceptPendingIntent
        ).build()

        // Notification Action: Decline
        val declineIntent = Intent(context, CallNotificationActionReceiver::class.java).apply {
            action = ACTION_DECLINE_CALL
            putExtra(EXTRA_CALL_ID, callId)
        }
        val declinePendingIntent = PendingIntent.getBroadcast(
            context,
            notifId + 2,
            declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val declineAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_close_clear_cancel,
            "Decline",
            declinePendingIntent
        ).build()

        val callTypeTitle = if (isVideoCall) "Incoming Video Call" else "Incoming Voice Call"

        val builder = NotificationCompat.Builder(context, CHANNEL_CALLS)
            .setSmallIcon(R.drawable.ic_stat_message)
            .setColor(Color.rgb(52, 199, 89))
            .setContentTitle(callerName.ifBlank { "Incoming Call" })
            .setContentText(callTypeTitle)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setAutoCancel(false)
            .setTimeoutAfter(30_000L)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(fullScreenPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .addAction(declineAction)
            .addAction(acceptAction)

        if (silent) {
            builder.setSilent(true)
        } else {
            val ringtoneUri = runCatching { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE) }.getOrNull()
            builder.setSilent(false)
                .setDefaults(NotificationCompat.DEFAULT_VIBRATE or NotificationCompat.DEFAULT_LIGHTS)
            if (ringtoneUri != null) {
                builder.setSound(ringtoneUri)
            }
        }

        val notification = builder.build()
        if (!silent) {
            // Loop the system channel ringtone continuously if background foreground service is restricted
            notification.flags = notification.flags or Notification.FLAG_INSISTENT
        }
        return notification
    }

    fun showIncomingCallNotification(
        context: Context,
        callId: String,
        callerId: String,
        callerName: String,
        callerPhotoUrl: String?,
        isVideoCall: Boolean,
        conversationId: String? = null
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (notificationManager?.canUseFullScreenIntent() == false) {
                showFullScreenPermissionPrompt(context)
            }
        }

        val notifId = callNotificationIdFor(callId)
        val notification = buildIncomingCallNotification(
            context = context,
            callId = callId,
            callerId = callerId,
            callerName = callerName,
            callerPhotoUrl = callerPhotoUrl,
            isVideoCall = isVideoCall,
            conversationId = conversationId,
            silent = false
        )

        try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }

        // Also attempt looping foreground ringtone service; if Android blocks background FGS, the FLAG_INSISTENT notification continues ringing
        com.example.calls.IncomingCallRingtoneService.start(
            context = context,
            callId = callId,
            callerId = callerId,
            callerName = callerName,
            callerPhotoUrl = callerPhotoUrl,
            isVideoCall = isVideoCall,
            conversationId = conversationId
        )
    }

    fun showFullScreenPermissionPrompt(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        val intent = Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
            data = android.net.Uri.parse("package:${context.packageName}")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            9002,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val promptNotif = NotificationCompat.Builder(context, CHANNEL_CALLS)
            .setSmallIcon(R.drawable.ic_stat_message)
            .setColor(Color.rgb(52, 199, 89))
            .setContentTitle("Allow Full-Screen Call Alerts")
            .setContentText("Tap to allow Univers Chat to ring on your lock screen")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(9002, promptNotif)
        }
    }

    fun cancelCallNotification(context: Context, callId: String) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(callNotificationIdFor(callId))
        }
        com.example.calls.IncomingCallRingtoneService.stop(context)
    }
}
