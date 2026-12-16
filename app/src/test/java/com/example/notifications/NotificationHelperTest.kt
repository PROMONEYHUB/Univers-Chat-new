package com.example.notifications

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [36])
class NotificationHelperTest {

    @Test
    fun notificationIds_arePositiveAndDeterministic() {
        val convId1 = "conv_12345"
        val convId2 = "conv_67890"

        val id1 = NotificationHelper.notificationIdFor(convId1)
        val id1Repeat = NotificationHelper.notificationIdFor(convId1)
        val id2 = NotificationHelper.notificationIdFor(convId2)

        assertTrue(id1 >= 1000)
        assertEquals(id1, id1Repeat)
        assertNotEquals(id1, id2)

        val callId = "call_abc_xyz"
        val callNotifId = NotificationHelper.callNotificationIdFor(callId)
        assertTrue(callNotifId >= 50_000)
        assertNotEquals(id1, callNotifId)
    }

    @Test
    fun ensureChannels_createsMessagesAndCallsChannels() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        NotificationHelper.ensureChannels(context)

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        assertNotNull(manager)

        val msgChannel = manager?.getNotificationChannel(NotificationHelper.CHANNEL_MESSAGES)
        assertNotNull(msgChannel)
        assertEquals("Messages", msgChannel?.name)

        val callsChannel = manager?.getNotificationChannel(NotificationHelper.CHANNEL_CALLS)
        assertNotNull(callsChannel)
        assertEquals("Voice & Video Calls", callsChannel?.name)
    }

    @Test
    fun notificationConstants_matchExpectedIntents() {
        assertEquals("com.example.notifications.ACTION_INLINE_REPLY", NotificationHelper.ACTION_INLINE_REPLY)
        assertEquals("com.example.notifications.ACTION_MARK_READ", NotificationHelper.ACTION_MARK_READ)
        assertEquals("com.example.notifications.ACTION_ACCEPT_CALL", NotificationHelper.ACTION_ACCEPT_CALL)
        assertEquals("com.example.notifications.ACTION_DECLINE_CALL", NotificationHelper.ACTION_DECLINE_CALL)
    }

    @Test
    fun incomingCallNotification_setsInsistentFlagWhenAudibleAndOmitsWhenSilent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val audible = NotificationHelper.buildIncomingCallNotification(
            context = context,
            callId = "call_1",
            callerId = "u_caller",
            callerName = "Alice",
            isVideoCall = false,
            silent = false
        )
        assertTrue(
            "Audible call notification should include FLAG_INSISTENT for fallback ringing",
            (audible.flags and android.app.Notification.FLAG_INSISTENT) != 0
        )

        val silent = NotificationHelper.buildIncomingCallNotification(
            context = context,
            callId = "call_1",
            callerId = "u_caller",
            callerName = "Alice",
            isVideoCall = false,
            silent = true
        )
        assertEquals(
            "Foreground-service call notification should not set FLAG_INSISTENT",
            0,
            silent.flags and android.app.Notification.FLAG_INSISTENT
        )
    }

    @Test
    fun privacySnapshot_persistsBlockedAndNotificationStateLocally() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        NotificationHelper.syncPrivacySnapshot(
            context = context,
            notificationsEnabled = false,
            blockedUserIds = setOf("blocked_u1", "blocked_u2")
        )
        assertEquals(false, NotificationHelper.areNotificationsEnabledLocally(context))
        assertTrue(NotificationHelper.isSenderBlockedLocally(context, "blocked_u1"))
        assertEquals(false, NotificationHelper.isSenderBlockedLocally(context, "allowed_u3"))

        // Reset back to default
        NotificationHelper.syncPrivacySnapshot(
            context = context,
            notificationsEnabled = true,
            blockedUserIds = emptySet()
        )
        assertTrue(NotificationHelper.areNotificationsEnabledLocally(context))
    }

    @Test
    fun formatGroupNotificationText_formatsSenderAtGroupColonMessage() {
        assertEquals(
            "Alice @ Design Team: Launching today!",
            NotificationHelper.formatGroupNotificationText(
                senderName = "Alice",
                groupName = "Design Team",
                messageText = "Launching today!"
            )
        )
    }
}
