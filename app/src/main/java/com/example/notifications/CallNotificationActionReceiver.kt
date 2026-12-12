package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.example.FirebaseBootstrap
import com.example.data.repository.CallSignalingRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles actions from Call Notifications (such as Decline or Dismiss).
 */
class CallNotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val callId = intent.getStringExtra(NotificationHelper.EXTRA_CALL_ID) ?: return
        val action = intent.action ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                FirebaseBootstrap.ensureInitialized(appContext)
                when (action) {
                    NotificationHelper.ACTION_DECLINE_CALL -> {
                        val repository = CallSignalingRepository(appContext)
                        repository.declineCall(callId)
                        NotificationHelper.cancelCallNotification(appContext, callId)

                        // Notify any active IncomingCallActivity to finish
                        val dismissIntent = Intent(NotificationHelper.ACTION_DISMISS_INCOMING_CALL).apply {
                            putExtra(NotificationHelper.EXTRA_CALL_ID, callId)
                        }
                        context.sendBroadcast(dismissIntent)
                        LocalBroadcastManager.getInstance(context).sendBroadcast(dismissIntent)
                    }
                }
            } catch (e: Exception) {
                Log.w("CallNotifActionReceiver", "Failed to handle call notification action: $action", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
