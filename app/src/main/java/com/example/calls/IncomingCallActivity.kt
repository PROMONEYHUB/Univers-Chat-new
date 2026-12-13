package com.example.calls

import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.example.FirebaseBootstrap
import com.example.MainActivity
import com.example.data.model.CallSession
import com.example.data.repository.CallSignalingRepository
import com.example.notifications.NotificationHelper
import com.example.ui.components.GlassSurface
import com.example.ui.components.LiquidGlassMeshBackground
import com.example.ui.components.LocalReduceMotion
import com.example.ui.components.UserAvatar
import com.example.ui.components.bouncyPressScale
import com.example.ui.components.cinematicBreathing
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.AppTheme
import com.example.ui.theme.IosGreen
import com.example.ui.theme.IosRed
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

        setContent {
            AppTheme(darkTheme = true) {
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
    val haptics = rememberIosHaptics()
    val reduceMotion = LocalReduceMotion.current

    val waveProgress = if (reduceMotion) {
        0f
    } else {
        val rippleTransition = rememberInfiniteTransition(label = "incoming_ripple")
        rippleTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2700, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "waveProgress"
        ).value
    }

    val acceptHaloProgress = if (reduceMotion) {
        0f
    } else {
        val haloTransition = rememberInfiniteTransition(label = "incoming_accept_halo")
        haloTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "acceptHaloProgress"
        ).value
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("incoming_call_full_screen")
    ) {
        LiquidGlassMeshBackground(modifier = Modifier.fillMaxSize())
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x66000000),
                            Color(0xB3000000)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (isVideoCall) "Incoming Video Call" else "Incoming Voice Call",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.88f)
                )
                Spacer(modifier = Modifier.height(8.dp))
                GlassSurface(
                    shape = CircleShape,
                    tintColor = Color(0xFF141418),
                    tintAlpha = 0.56f,
                    enableBlur = false,
                    shadowElevation = 4.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "End-to-end encrypted",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(220.dp)
                ) {
                    if (!reduceMotion) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val baseRadius = 62.dp.toPx()
                            val strokeWidthPx = 1.1.dp.toPx()
                            for (i in 0..2) {
                                val progress = (waveProgress + i / 3f) % 1f
                                val ringRadius = baseRadius * (1f + progress * 0.72f)
                                val ringAlpha = (1f - progress) * (1f - progress) * 0.26f
                                drawCircle(
                                    color = Color.White.copy(alpha = ringAlpha),
                                    radius = ringRadius,
                                    center = center,
                                    style = Stroke(width = strokeWidthPx)
                                )
                            }
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.08f),
                                        Color.Transparent
                                    ),
                                    center = center,
                                    radius = baseRadius * 1.38f
                                ),
                                radius = baseRadius * 1.38f,
                                center = center
                            )
                        }
                    }

                    UserAvatar(
                        name = callerName,
                        photoUrl = callerPhotoUrl,
                        size = 120.dp,
                        showPresence = false,
                        showGlassRing = true,
                        modifier = Modifier.cinematicBreathing(
                            enabled = !reduceMotion,
                            minScale = 0.985f,
                            maxScale = 1.03f,
                            durationMs = 2400
                        )
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = callerName,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Ringing…",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.72f)
                )
            }

            // Action Buttons Row (Decline & Accept)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Decline Button
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier.size(84.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        FilledIconButton(
                            onClick = {
                                haptics.impactMedium()
                                onDecline()
                            },
                            modifier = Modifier
                                .bouncyPressScale(0.92f)
                                .size(68.dp)
                                .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                                .testTag("call_action_decline_incoming"),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = IosRed,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CallEnd,
                                contentDescription = "Decline Call",
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Decline",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }

                // Accept Button with pulsing halo
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier.size(84.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!reduceMotion) {
                            Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .graphicsLayer {
                                        val s = 1f + acceptHaloProgress * 0.36f
                                        scaleX = s
                                        scaleY = s
                                        alpha = (1f - acceptHaloProgress) * 0.55f
                                    }
                                    .border(2.dp, IosGreen, CircleShape)
                            )
                        }
                        FilledIconButton(
                            onClick = {
                                haptics.success()
                                onAccept()
                            },
                            modifier = Modifier
                                .bouncyPressScale(0.92f)
                                .size(68.dp)
                                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                                .testTag("call_action_accept_incoming"),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = IosGreen,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = if (isVideoCall) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                contentDescription = "Accept Call",
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Accept",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.94f),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
