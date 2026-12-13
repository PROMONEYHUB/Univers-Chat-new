package com.example.ui.screens

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Conversation
import com.example.notifications.FcmTokenManager
import com.example.notifications.NotificationHelper
import com.example.notifications.PushBackendHealthStatus
import com.example.notifications.PushNotificationDispatcher
import com.example.ui.components.GlassSurface
import com.example.ui.components.iosSwipeBack
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.LocalGlassTokens
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationHealthCheckScreen(
    currentUserId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current

    var hasNotifPermission by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }
    var pushBackendHealth by remember {
        mutableStateOf<PushBackendHealthStatus?>(null)
    }
    var isCheckingPushServer by remember { mutableStateOf(false) }
    var fcmToken by remember {
        mutableStateOf<String?>(FcmTokenManager.getLastSyncedToken(context))
    }
    var isRefreshingToken by remember { mutableStateOf(false) }
    var testFeedback by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted || NotificationHelper.hasNotificationPermission(context)
    }

    LaunchedEffect(Unit) {
        if (fcmToken == null) {
            fcmToken = FcmTokenManager.fetchCurrentToken()
        }
        isCheckingPushServer = true
        pushBackendHealth = PushNotificationDispatcher.checkBackendHealth()
        isCheckingPushServer = false
    }

    val notificationManager = remember(context) {
        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    }

    val isMessagesChannelEnabled = remember(notificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && notificationManager != null) {
            val channel = notificationManager.getNotificationChannel(NotificationHelper.CHANNEL_MESSAGES)
            channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE
        } else true
    }

    val isCallsChannelEnabled = remember(notificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && notificationManager != null) {
            val channel = notificationManager.getNotificationChannel(NotificationHelper.CHANNEL_CALLS)
            channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE
        } else true
    }

    val isPushBackendHealthy = pushBackendHealth?.let {
        it.reachable && it.isPushService && it.firebaseReady
    } ?: false

    val allOptimal = hasNotifPermission && !fcmToken.isNullOrBlank() && isMessagesChannelEnabled && isCallsChannelEnabled && isPushBackendHealthy

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .iosSwipeBack(onBack = onBack),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                GlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    blurRadius = 20.dp,
                    shadowElevation = 12.dp,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                haptics.lightTap()
                                onBack()
                            },
                            modifier = Modifier.testTag("health_check_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = tokens.textPrimary
                            )
                        }
                        Text(
                            text = "Notification Health Check",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = tokens.textPrimary
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                // Overall Status Banner
                HealthStatusBanner(allOptimal = allOptimal)
            }

            item {
                Text(
                    text = "Delivery Diagnostics",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.accentCyan,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // 1. Notification Permission
            item {
                HealthCheckCard(
                    icon = Icons.Rounded.Notifications,
                    title = "System Notification Permission",
                    description = if (hasNotifPermission) {
                        "Permission granted. Heads-up banners and incoming sound are permitted."
                    } else {
                        "Permission is missing or denied. You will not receive message alerts."
                    },
                    status = if (hasNotifPermission) HealthStatus.PASS else HealthStatus.FAIL,
                    actionText = if (!hasNotifPermission) "Grant Permission" else null,
                    onAction = {
                        haptics.lightTap()
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            openAppSettings(context)
                        }
                    }
                )
            }

            // 2. Push Notification Server (Killed-State Wakeup)
            item {
                val health = pushBackendHealth
                val serverStatus = when {
                    isCheckingPushServer || health == null -> HealthStatus.WARNING
                    health.reachable && health.isPushService && health.firebaseReady -> HealthStatus.PASS
                    health.reachable -> HealthStatus.WARNING
                    else -> HealthStatus.FAIL
                }
                val serverDesc = when {
                    isCheckingPushServer || health == null -> "Checking push delivery server…"
                    health.reachable && health.isPushService && health.firebaseReady ->
                        "Push backend online (${health.resolvedUrl}). Messages and calls wake this phone even when closed."
                    health.reachable && !health.isPushService ->
                        "Connected to ${health.resolvedUrl}, but push dispatch routes (/api/notify-message) are not deployed on this URL yet. Deploy backend/server.js to Render and set PUSH_BACKEND_URL."
                    health.reachable && !health.firebaseReady ->
                        "Push backend reachable, but FIREBASE_SERVICE_ACCOUNT is missing on the server."
                    else ->
                        "Cannot reach push backend (${health.resolvedUrl}): ${health.detail}"
                }
                HealthCheckCard(
                    icon = Icons.Rounded.CloudDone,
                    title = "Background Push Server (FCM)",
                    description = serverDesc,
                    status = serverStatus,
                    actionText = if (isCheckingPushServer) "Checking..." else "Re-check Server",
                    onAction = {
                        haptics.lightTap()
                        isCheckingPushServer = true
                        coroutineScope.launch {
                            pushBackendHealth = PushNotificationDispatcher.checkBackendHealth()
                            isCheckingPushServer = false
                        }
                    }
                )
            }

            // 3. Message Notification Channel
            item {
                HealthCheckCard(
                    icon = Icons.Rounded.NotificationsActive,
                    title = "Messages Channel",
                    description = if (isMessagesChannelEnabled) {
                        "High priority channel configured with sound and vibrations."
                    } else {
                        "Channel is disabled or muted in Android settings."
                    },
                    status = if (isMessagesChannelEnabled) HealthStatus.PASS else HealthStatus.FAIL,
                    actionText = if (!isMessagesChannelEnabled) "Channel Settings" else null,
                    onAction = {
                        haptics.lightTap()
                        openChannelSettings(context, NotificationHelper.CHANNEL_MESSAGES)
                    }
                )
            }

            // 4. Calls Notification Channel
            item {
                HealthCheckCard(
                    icon = Icons.Rounded.PhoneInTalk,
                    title = "Voice & Video Calls Channel",
                    description = if (isCallsChannelEnabled) {
                        "Full-screen lock screen intent and ringtone configured."
                    } else {
                        "Calls channel disabled. Incoming calls will not ring."
                    },
                    status = if (isCallsChannelEnabled) HealthStatus.PASS else HealthStatus.FAIL,
                    actionText = if (!isCallsChannelEnabled) "Channel Settings" else null,
                    onAction = {
                        haptics.lightTap()
                        openChannelSettings(context, NotificationHelper.CHANNEL_CALLS)
                    }
                )
            }

            // 5. FCM Push Token
            item {
                HealthCheckCard(
                    icon = Icons.Rounded.VpnKey,
                    title = "FCM Registration Token",
                    description = if (!fcmToken.isNullOrBlank()) {
                        "Active token registered (${fcmToken?.take(18)}...)"
                    } else {
                        "No FCM push token found. Device cannot receive push messages."
                    },
                    status = if (!fcmToken.isNullOrBlank()) HealthStatus.PASS else HealthStatus.FAIL,
                    actionText = if (isRefreshingToken) "Syncing..." else "Refresh Token",
                    onAction = {
                        haptics.lightTap()
                        isRefreshingToken = true
                        coroutineScope.launch {
                            FcmTokenManager.syncDeviceToken(context, currentUserId)
                            fcmToken = FcmTokenManager.fetchCurrentToken()
                            isRefreshingToken = false
                        }
                    }
                )
            }

            item {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Live Push Testing Suite",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.accentCyan,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Live Test Message
            item {
                GlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 8.dp,
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Test Message Push",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = tokens.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Fires a real heads-up notification with high priority, sound, vibration, and Inline Reply action.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        GlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            tintColor = tokens.accentBlue,
                            tintAlpha = if (tokens.isDark) 0.45f else 0.88f,
                            highlighted = true,
                            highlightColor = tokens.accentCyan,
                            enableBlur = false,
                            pressScale = 0.96f,
                            contentAlignment = Alignment.Center,
                            onClick = {
                                haptics.lightTap()
                                val testConv = Conversation(
                                    id = "test_diagnostics_conv",
                                    type = Conversation.TYPE_DIRECT,
                                    title = "Univers Diagnostic Bot"
                                )
                                NotificationHelper.showIncomingMessageNotification(
                                    context = context,
                                    conversation = testConv,
                                    conversationTitle = "Univers Diagnostics",
                                    senderName = "Univers Bot",
                                    messageText = "Push test confirmed! High-priority delivery is functioning properly.",
                                    timestampMillis = System.currentTimeMillis()
                                )
                                testFeedback = "Test message notification dispatched."
                            },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_test_message_notification")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "Send Test Message Notification",
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }

            // Live Test Call
            item {
                GlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 8.dp,
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Test Incoming Call Alert",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = tokens.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Triggers an incoming call heads-up notification with ringtone, vibration, and full-screen intent.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        GlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            tintAlpha = if (tokens.isDark) 0.14f else 0.55f,
                            enableBlur = false,
                            pressScale = 0.96f,
                            contentAlignment = Alignment.Center,
                            onClick = {
                                haptics.lightTap()
                                NotificationHelper.showIncomingCallNotification(
                                    context = context,
                                    callId = "test_call_health_check",
                                    callerId = "bot_diagnostics",
                                    callerName = "Univers Test Caller",
                                    callerPhotoUrl = null,
                                    isVideoCall = false
                                )
                                testFeedback = "Test call alert triggered. Tap Decline or swipe away to dismiss."
                            },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_test_call_notification")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Rounded.PhoneInTalk,
                                    contentDescription = null,
                                    tint = tokens.accentCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "Simulate Incoming Call",
                                    color = tokens.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }

            if (testFeedback != null) {
                item {
                    Text(
                        text = testFeedback.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.accentCyan,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }
}

enum class HealthStatus {
    PASS,
    WARNING,
    FAIL
}

@Composable
private fun HealthStatusBanner(allOptimal: Boolean) {
    val tokens = LocalGlassTokens.current
    val accent = if (allOptimal) tokens.successGreen else Color(0xFFF59E0B)
    val icon = if (allOptimal) Icons.Rounded.CheckCircle else Icons.Rounded.Warning
    val title = if (allOptimal) "Delivery Status: Optimal" else "Delivery Status: Needs Attention"
    val subtitle = if (allOptimal) {
        "Instant push delivery and incoming call alerts are ready for background and lockscreen states."
    } else {
        "One or more settings may delay or prevent incoming alerts when the app is in the background."
    }

    GlassSurface(
        shape = RoundedCornerShape(24.dp),
        tintColor = accent,
        tintAlpha = if (tokens.isDark) 0.16f else 0.22f,
        highlighted = true,
        highlightColor = accent,
        shadowElevation = 10.dp,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = tokens.textPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
            }
        }
    }
}

@Composable
private fun HealthCheckCard(
    icon: ImageVector,
    title: String,
    description: String,
    status: HealthStatus,
    actionText: String?,
    onAction: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val statusColor = when (status) {
        HealthStatus.PASS -> tokens.successGreen
        HealthStatus.WARNING -> Color(0xFFF59E0B)
        HealthStatus.FAIL -> tokens.errorRed
    }

    GlassSurface(
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 8.dp,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(statusColor.copy(alpha = 0.18f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = when (status) {
                            HealthStatus.PASS -> "Passed"
                            HealthStatus.WARNING -> "Warning"
                            HealthStatus.FAIL -> "Action Required"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary
            )

            if (actionText != null) {
                Spacer(modifier = Modifier.height(10.dp))
                GlassSurface(
                    shape = RoundedCornerShape(16.dp),
                    tintAlpha = if (tokens.isDark) 0.14f else 0.52f,
                    enableBlur = false,
                    pressScale = 0.96f,
                    contentAlignment = Alignment.Center,
                    onClick = onAction,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        actionText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.accentCyan
                    )
                }
            }
        }
    }
}


private fun openAppSettings(context: Context) {
    runCatching {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    }
}

private fun openChannelSettings(context: Context, channelId: String) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        runCatching {
            val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }
    } else {
        openAppSettings(context)
    }
}
