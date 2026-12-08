package com.example.calls

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.CallSession
import com.example.notifications.NotificationHelper
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * High-priority foreground service (phoneCall type) for incoming call ringing.
 * Loops the incoming ringtone and vibration until answered, declined, ended, or timed out.
 * Ensures the activity plays zero sound to eliminate audio conflicts.
 */
class IncomingCallRingtoneService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var mediaPlayer: MediaPlayer? = null
    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private var callSnapshotRegistration: ListenerRegistration? = null
    private var timeoutJob: Job? = null
    private var activeCallId: String = ""

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START_RINGING
        val callId = intent?.getStringExtra(NotificationHelper.EXTRA_CALL_ID).orEmpty()
        val callerId = intent?.getStringExtra(NotificationHelper.EXTRA_CALLER_ID).orEmpty()
        val callerName = intent?.getStringExtra(NotificationHelper.EXTRA_CALLER_NAME).orEmpty()
        val callerPhotoUrl = intent?.getStringExtra(NotificationHelper.EXTRA_CALLER_PHOTO)
        val isVideoCall = intent?.getBooleanExtra(NotificationHelper.EXTRA_IS_VIDEO_CALL, false) ?: false
        val conversationId = intent?.getStringExtra(NotificationHelper.EXTRA_CONVERSATION_ID)

        when (action) {
            ACTION_START_RINGING -> {
                if (callId.isNotBlank()) {
                    activeCallId = callId
                    startRingingForeground(
                        callId = callId,
                        callerId = callerId,
                        callerName = callerName,
                        callerPhotoUrl = callerPhotoUrl,
                        isVideoCall = isVideoCall,
                        conversationId = conversationId
                    )
                }
            }
            ACTION_STOP_RINGING -> {
                stopRingingAndFinish()
            }
        }
        return START_NOT_STICKY
    }

    private fun startRingingForeground(
        callId: String,
        callerId: String,
        callerName: String,
        callerPhotoUrl: String?,
        isVideoCall: Boolean,
        conversationId: String?
    ) {
        val notification = NotificationHelper.buildIncomingCallNotification(
            context = this,
            callId = callId,
            callerId = callerId,
            callerName = callerName,
            callerPhotoUrl = callerPhotoUrl,
            isVideoCall = isVideoCall,
            conversationId = conversationId
        )
        val notifId = NotificationHelper.callNotificationIdFor(callId)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(notifId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(notifId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL)
            } else {
                startForeground(notifId, notification)
            }
        } catch (e: Exception) {
            Log.w(TAG, "startForeground error: ${e.message}")
        }

        startAudioAndVibration()
        startTimeoutTimer(callId)
        observeCallSession(callId)
    }

    private fun startAudioAndVibration() {
        stopAudioAndVibration()
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val player = MediaPlayer()
            player.setDataSource(applicationContext, uri)
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            player.isLooping = true
            player.prepare()
            player.start()
            mediaPlayer = player
        } catch (err: Exception) {
            Log.w(TAG, "MediaPlayer initialization error, falling back to Ringtone: ${err.message}")
            try {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                val rt = RingtoneManager.getRingtone(applicationContext, uri)
                if (rt != null) {
                    rt.audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        rt.isLooping = true
                    }
                    rt.play()
                    ringtone = rt
                }
            } catch (fallbackErr: Exception) {
                Log.w(TAG, "Ringtone fallback error: ${fallbackErr.message}")
            }
        }

        try {
            vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val mgr = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                mgr?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            val pattern = longArrayOf(0, 1000, 800, 1000, 800)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(pattern, 0)
            }
        } catch (_: Exception) {}
    }

    private fun stopAudioAndVibration() {
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
            mediaPlayer = null
        } catch (_: Exception) {}

        try {
            ringtone?.stop()
            ringtone = null
        } catch (_: Exception) {}

        try {
            vibrator?.cancel()
            vibrator = null
        } catch (_: Exception) {}
    }

    private fun startTimeoutTimer(callId: String) {
        timeoutJob?.cancel()
        timeoutJob = serviceScope.launch {
            delay(30_000L)
            NotificationHelper.cancelCallNotification(applicationContext, callId)
            stopRingingAndFinish()
        }
    }

    private fun observeCallSession(callId: String) {
        callSnapshotRegistration?.remove()
        runCatching {
            val db = FirebaseFirestore.getInstance(getString(R.string.firestore_database_id))
            callSnapshotRegistration = db.collection("calls").document(callId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) return@addSnapshotListener
                    val status = snapshot?.getString("status")
                    if (status != null && status in CallSession.TERMINAL_STATUSES) {
                        NotificationHelper.cancelCallNotification(applicationContext, callId)
                        stopRingingAndFinish()
                    }
                }
        }
    }

    private fun stopRingingAndFinish() {
        stopAudioAndVibration()
        timeoutJob?.cancel()
        callSnapshotRegistration?.remove()
        callSnapshotRegistration = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        super.onDestroy()
        stopRingingAndFinish()
        serviceScope.cancel()
    }

    companion object {
        private const val TAG = "IncomingCallRingtoneSvc"
        const val ACTION_START_RINGING = "com.example.calls.ACTION_START_RINGING"
        const val ACTION_STOP_RINGING = "com.example.calls.ACTION_STOP_RINGING"

        fun start(
            context: Context,
            callId: String,
            callerId: String = "",
            callerName: String,
            callerPhotoUrl: String? = null,
            isVideoCall: Boolean,
            conversationId: String? = null
        ) {
            val intent = Intent(context, IncomingCallRingtoneService::class.java).apply {
                action = ACTION_START_RINGING
                putExtra(NotificationHelper.EXTRA_CALL_ID, callId)
                putExtra(NotificationHelper.EXTRA_CALLER_ID, callerId)
                putExtra(NotificationHelper.EXTRA_CALLER_NAME, callerName)
                putExtra(NotificationHelper.EXTRA_CALLER_PHOTO, callerPhotoUrl)
                putExtra(NotificationHelper.EXTRA_IS_VIDEO_CALL, isVideoCall)
                putExtra(NotificationHelper.EXTRA_CONVERSATION_ID, conversationId)
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (err: Exception) {
                Log.e(TAG, "Failed starting ringtone foreground service: ${err.message}", err)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, IncomingCallRingtoneService::class.java).apply {
                action = ACTION_STOP_RINGING
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {}
        }
    }
}
