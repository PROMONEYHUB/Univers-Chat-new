package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.Conversation
import com.example.notifications.NotificationHelper
import com.example.ui.components.iosSwipeBack
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.viewmodel.NotificationHealthViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationHealthCheckScreen(
    currentUserId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    healthViewModel: NotificationHealthViewModel = viewModel()
) {
    val context = LocalContext.current
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current
    val uiState by healthViewModel.uiState.collectAsStateWithLifecycle()

    val cardSurface = if (tokens.isOled) {
        Color(0xFF0A0A0A)
    } else if (tokens.isDark) {
        tokens.surfaceElevated
    } else {
        Color(0xFFFFFFFF)
    }
    val iconWellColor = if (tokens.isOled) {
        Color(0xFF161616)
    } else if (tokens.isDark) {
        Color(0xFF262626)
    } else {
        Color(0xFFF2F2F2)
    }

    val hasNotifPermission = uiState.hasNotifPermission
    val pushBackendHealth = uiState.pushBackendHealth
    val isCheckingPushServer = uiState.isCheckingPushServer
    val fcmToken = uiState.fcmToken
    val isRefreshingToken = uiState.isRefreshingToken
    val isMessagesChannelEnabled = uiState.isMessagesChannelEnabled
    val isCallsChannelEnabled = uiState.isCallsChannelEnabled
    val testFeedback = uiState.testFeedback

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        healthViewModel.onPermissionResult(granted)
    }

    val isPushBackendHealthy = pushBackendHealth?.let {
        it.reachable && it.isPushService && it.firebaseReady
    } ?: false

    val passedCount = listOf(
        hasNotifPermission,
        isPushBackendHealthy,
        isMessagesChannelEnabled,
        isCallsChannelEnabled,
        !fcmToken.isNullOrBlank()
    ).count { it }
    val allOptimal = passedCount == 5

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .iosSwipeBack(onBack = onBack),
        containerColor = tokens.canvasBase,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tokens.canvasBase)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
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
                        text = "Notification Health",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            letterSpacing = (-0.5).sp
                        ),
                        color = tokens.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (allOptimal) tokens.accentBlue else iconWellColor,
                        border = if (allOptimal) null else BorderStroke(1.dp, tokens.borderArchitectural)
                    ) {
                        Text(
                            text = "$passedCount/5",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = FontWeight.Bold,
                            color = if (allOptimal) tokens.onAccent else tokens.textPrimary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = tokens.borderArchitectural)
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "health_status_banner", contentType = "status_banner") {
                HealthStatusBanner(
                    allOptimal = allOptimal,
                    passedCount = passedCount,
                    cardSurface = cardSurface,
                    iconWellColor = iconWellColor
                )
            }

            item(key = "delivery_diagnostics_header", contentType = "section_header") {
                Text(
                    text = "DELIVERY DIAGNOSTICS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    ),
                    color = tokens.textSecondary,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )
            }

            item(key = "check_notif_permission", contentType = "health_card") {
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
                    cardSurface = cardSurface,
                    iconWellColor = iconWellColor,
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

            item(key = "check_push_server", contentType = "health_card") {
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
                        "Connected to ${health.resolvedUrl}, but push dispatch routes (/api/notify-message) are not deployed on this URL yet."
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
                    actionText = if (isCheckingPushServer) "Checking…" else "Re-check Server",
                    cardSurface = cardSurface,
                    iconWellColor = iconWellColor,
                    onAction = {
                        haptics.lightTap()
                        healthViewModel.recheckPushServer()
                    }
                )
            }

            item(key = "check_messages_channel", contentType = "health_card") {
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
                    cardSurface = cardSurface,
                    iconWellColor = iconWellColor,
                    onAction = {
                        haptics.lightTap()
                        openChannelSettings(context, NotificationHelper.CHANNEL_MESSAGES)
                    }
                )
            }

            item(key = "check_calls_channel", contentType = "health_card") {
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
                    cardSurface = cardSurface,
                    iconWellColor = iconWellColor,
                    onAction = {
                        haptics.lightTap()
                        openChannelSettings(context, NotificationHelper.CHANNEL_CALLS)
                    }
                )
            }

            item(key = "check_fcm_token", contentType = "health_card") {
                HealthCheckCard(
                    icon = Icons.Rounded.VpnKey,
                    title = "FCM Registration Token",
                    description = if (!fcmToken.isNullOrBlank()) {
                        "Active token registered (${fcmToken.take(18)}…)"
                    } else {
                        "No FCM push token found. Device cannot receive push messages."
                    },
                    status = if (!fcmToken.isNullOrBlank()) HealthStatus.PASS else HealthStatus.FAIL,
                    actionText = if (isRefreshingToken) "Syncing…" else "Refresh Token",
                    cardSurface = cardSurface,
                    iconWellColor = iconWellColor,
                    onAction = {
                        haptics.lightTap()
                        healthViewModel.refreshFcmToken(currentUserId)
                    }
                )
            }

            item(key = "live_push_suite_header", contentType = "section_header") {
                Text(
                    text = "LIVE PUSH TESTING SUITE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    ),
                    color = tokens.textSecondary,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                )
            }

            item(key = "test_message_push_card", contentType = "test_action_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(cardSurface)
                        .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(18.dp))
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Test Message Push",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = tokens.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Fires a real heads-up notification with high priority, sound, vibration, and Inline Reply action.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            haptics.lightTap()
                            val testConv = Conversation(
                                id = "test_diagnostics_conv",
                                type = Conversation.TYPE_DIRECT,
                                title = "Bubble Chat Diagnostic Bot"
                            )
                            NotificationHelper.showIncomingMessageNotification(
                                context = context,
                                conversation = testConv,
                                conversationTitle = "Bubble Chat Diagnostics",
                                senderName = "Diagnostics Bot",
                                messageText = "Push test confirmed! High-priority delivery is functioning properly.",
                                timestampMillis = System.currentTimeMillis()
                            )
                            healthViewModel.setTestFeedback("Test message notification dispatched.")
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.accentBlue,
                            contentColor = tokens.onAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("btn_test_message_notification")
                    ) {
                        Icon(
                            Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = tokens.onAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Send Test Message Notification",
                            color = tokens.onAccent,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            item(key = "test_call_push_card", contentType = "test_action_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(cardSurface)
                        .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(18.dp))
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Test Incoming Call Alert",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = tokens.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Triggers an incoming call heads-up notification with ringtone, vibration, and full-screen intent.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = {
                            haptics.lightTap()
                            NotificationHelper.showIncomingCallNotification(
                                context = context,
                                callId = "test_call_health_check",
                                callerId = "bot_diagnostics",
                                callerName = "Bubble Chat Test Caller",
                                callerPhotoUrl = null,
                                isVideoCall = false
                            )
                            healthViewModel.setTestFeedback("Test call alert triggered. Tap Decline or swipe away to dismiss.")
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, tokens.borderArchitectural),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = tokens.textPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("btn_test_call_notification")
                    ) {
                        Icon(
                            Icons.Rounded.PhoneInTalk,
                            contentDescription = null,
                            tint = tokens.textPrimary,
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

            if (testFeedback != null) {
                item(key = "test_feedback_message", contentType = "feedback_text") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(iconWellColor)
                            .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = tokens.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = testFeedback.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = tokens.textPrimary
                        )
                    }
                }
            }

            item(key = "health_bottom_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(24.dp))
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
private fun HealthStatusBanner(
    allOptimal: Boolean,
    passedCount: Int,
    cardSurface: Color,
    iconWellColor: Color
) {
    val tokens = LocalGlassTokens.current
    val icon = if (allOptimal) Icons.Rounded.CheckCircle else Icons.Rounded.Warning
    val title = if (allOptimal) "Delivery Status: Optimal" else "Delivery Status: Needs Attention"
    val subtitle = if (allOptimal) {
        "All 5 checks passed. Instant push and call alerts are ready."
    } else {
        "$passedCount of 5 checks passed. Review items below to avoid missed alerts."
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(cardSurface)
            .border(
                width = if (allOptimal) 1.5.dp else 1.dp,
                color = if (allOptimal) tokens.accentBlue else tokens.borderArchitectural,
                shape = RoundedCornerShape(20.dp)
            )
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (allOptimal) tokens.accentBlue else iconWellColor)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (allOptimal) tokens.onAccent else tokens.textPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = tokens.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = tokens.textSecondary
            )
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
    cardSurface: Color,
    iconWellColor: Color,
    onAction: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val badgeText = when (status) {
        HealthStatus.PASS -> "PASSED"
        HealthStatus.WARNING -> "CHECK"
        HealthStatus.FAIL -> "ACTION"
    }
    val isHighlighted = status == HealthStatus.FAIL

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cardSurface)
            .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(18.dp))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (isHighlighted) tokens.accentBlue else iconWellColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isHighlighted) tokens.onAccent else tokens.textPrimary,
                    modifier = Modifier.size(19.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = tokens.textPrimary,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(7.dp),
                color = if (isHighlighted) tokens.accentBlue else iconWellColor,
                border = if (isHighlighted) null else BorderStroke(1.dp, tokens.borderArchitectural)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        letterSpacing = 0.5.sp
                    ),
                    fontWeight = FontWeight.Bold,
                    color = if (isHighlighted) tokens.onAccent else tokens.textSecondary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textSecondary
        )

        if (actionText != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconWellColor)
                    .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(12.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = actionText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = tokens.textPrimary
                )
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
