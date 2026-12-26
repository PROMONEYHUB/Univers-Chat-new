package com.example.calls

import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.lifecycle.lifecycleScope
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.example.FirebaseBootstrap
import com.example.MainActivity
import com.example.data.model.CallSession
import com.example.data.repository.CallSignalingRepository
import com.example.notifications.NotificationHelper
import com.example.ui.screens.IncomingCallScreenContent
import com.example.ui.theme.AppTheme
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TAG = "IncomingCallActivity"

class IncomingCallActivity : ComponentActivity() {

    private var callId: String = ""
    private var callerId: String = ""
    private var callerName: String = ""
    private var callerPhotoUrl: String? = null
    private var isVideoCall: Boolean = false
    private var conversationId: String? = null

    private var timeoutJob: Job? = null
    private var callSnapshotRegistration: ListenerRegistration? = null

    private val dismissReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val targetCallId = intent?.getStringExtra(NotificationHelper.EXTRA_CALL_ID)
            if (targetCallId == null || targetCallId == callId) {
                cleanupAndFinish()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        turnScreenOnAndShowWhenLocked()

        callId = intent.getStringExtra(NotificationHelper.EXTRA_CALL_ID).orEmpty()
        callerId = intent.getStringExtra(NotificationHelper.EXTRA_CALLER_ID).orEmpty()
        callerName = intent.getStringExtra(NotificationHelper.EXTRA_CALLER_NAME).orEmpty()
        callerPhotoUrl = intent.getStringExtra(NotificationHelper.EXTRA_CALLER_PHOTO)
        isVideoCall = intent.getBooleanExtra(NotificationHelper.EXTRA_IS_VIDEO_CALL, false)
        conversationId = intent.getStringExtra(NotificationHelper.EXTRA_CONVERSATION_ID)

        val filter = IntentFilter(NotificationHelper.ACTION_DISMISS_INCOMING_CALL)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(dismissReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(dismissReceiver, filter)
        }
        LocalBroadcastManager.getInstance(this).registerReceiver(dismissReceiver, filter)

        startTimeoutTimer()
        observeCallSessionStatus()

        val isOledPref = getSharedPreferences("univers_chat_prefs", Context.MODE_PRIVATE)
            .getInt("night_mode_override", 1) == 2

        setContent {
            AppTheme(darkTheme = true, oledBlack = isOledPref) {
                IncomingCallContent(
                    callerName = callerName.ifBlank { "Incoming Call" },
                    callerPhotoUrl = callerPhotoUrl,
                    isVideoCall = isVideoCall,
                    onAccept = { acceptCall() },
                    onDecline = { declineCall() }
                )
            }
        }
    }

    private fun turnScreenOnAndShowWhenLocked() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (notificationManager?.canUseFullScreenIntent() == false) {
                Log.w(TAG, "canUseFullScreenIntent is false on Android 14+; user permission required.")
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            keyguard?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
    }

    private fun startTimeoutTimer() {
        timeoutJob = lifecycleScope.launch {
            // 30 seconds ringing timeout
            delay(30_000L)
            if (!isFinishing && !isDestroyed) {
                if (callId.isNotBlank()) {
                    val repo = CallSignalingRepository(applicationContext)
                    repo.endCall(callId, asMissed = true)
                }
                NotificationHelper.cancelCallNotification(applicationContext, callId)
                cleanupAndFinish()
            }
        }
    }

    private fun observeCallSessionStatus() {
        if (callId.isBlank()) return
        runCatching {
            val db = FirebaseBootstrap.firestore(applicationContext)
            callSnapshotRegistration = db.collection("calls").document(callId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(TAG, "Error observing call status: ${error.message}")
                        return@addSnapshotListener
                    }
                    val status = snapshot?.getString("status")
                    if (status != null && status in CallSession.TERMINAL_STATUSES) {
                        NotificationHelper.cancelCallNotification(applicationContext, callId)
                        cleanupAndFinish()
                    }
                }
        }
    }

    private fun acceptCall() {
        IncomingCallRingtoneService.stop(this)
        timeoutJob?.cancel()
        callSnapshotRegistration?.remove()
        callSnapshotRegistration = null
        NotificationHelper.cancelCallNotification(this, callId)

        val mainIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            action = NotificationHelper.ACTION_ACCEPT_CALL
            putExtra(NotificationHelper.EXTRA_CALL_ID, callId)
            putExtra(NotificationHelper.EXTRA_CALLER_ID, callerId)
            putExtra(NotificationHelper.EXTRA_CALLER_NAME, callerName)
            putExtra(NotificationHelper.EXTRA_IS_VIDEO_CALL, isVideoCall)
            putExtra(NotificationHelper.EXTRA_CONVERSATION_ID, conversationId)
        }
        startActivity(mainIntent)
        finish()
    }

    private fun declineCall() {
        IncomingCallRingtoneService.stop(this)
        timeoutJob?.cancel()
        callSnapshotRegistration?.remove()
        callSnapshotRegistration = null
        NotificationHelper.cancelCallNotification(this, callId)

        lifecycleScope.launch {
            if (callId.isNotBlank()) {
                val repo = CallSignalingRepository(applicationContext)
                repo.declineCall(callId)
            }
            cleanupAndFinish()
        }
    }

    private fun cleanupAndFinish() {
        IncomingCallRingtoneService.stop(this)
        timeoutJob?.cancel()
        callSnapshotRegistration?.remove()
        callSnapshotRegistration = null
        if (!isFinishing && !isDestroyed) {
            finish()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        IncomingCallRingtoneService.stop(this)
        timeoutJob?.cancel()
        callSnapshotRegistration?.remove()
        callSnapshotRegistration = null
        runCatching { unregisterReceiver(dismissReceiver) }
        runCatching { LocalBroadcastManager.getInstance(this).unregisterReceiver(dismissReceiver) }
    }
}

@Composable
fun IncomingCallContent(
    callerName: String,
    callerPhotoUrl: String?,
    isVideoCall: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    IncomingCallScreenContent(
        callerName = callerName,
        callerPhotoUrl = callerPhotoUrl,
        isVideoCall = isVideoCall,
        onAccept = onAccept,
        onDecline = onDecline,
        declineTestTag = "call_action_decline_incoming",
        acceptTestTag = "call_action_accept_incoming"
    )
}
