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
@Config(manifest = Config.NONE, sdk = [Build.VERSION_CODES.UPSIDE_DOWN_CAKE])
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
}
