package com.example.ui.screens

import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CallSession
import com.example.data.model.CallTarget
import com.example.ui.components.GlassSurface
import com.example.ui.components.Motion
import com.example.ui.components.UniversMotion
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.rememberMotionHaptics
import com.example.ui.components.useReduceMotion
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.TelegramDarkBar

/**
 * Top-level Calls tab displaying recent voice and video call history.
 * Missed calls are highlighted in error color with direction arrows and quick callback buttons.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CallsScreen(
    calls: List<CallSession>,
    currentUserId: String,
    blockedUserIds: Set<String>,
    onCallBack: (target: CallTarget, isVideo: Boolean) -> Unit,
    hasFloatingBottomBar: Boolean = false,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val haptics = rememberMotionHaptics()
    val reduceMotion = useReduceMotion()

    val visibleCalls = remember(calls, currentUserId, blockedUserIds) {
        calls
            .filter { session ->
                val id = session.id.orEmpty()
                val peerId = (if (session.callerId == currentUserId) session.calleeId else session.callerId).orEmpty()
                id.isNotBlank() && peerId !in blockedUserIds
            }
            .distinctBy { it.id }
    }

    val topBarBg = if (tokens.isDark) TelegramDarkBar else Color(0xFFFFFFFF)
    val activeAccent = if (tokens.isDark) tokens.accentCyan else tokens.accentBlue
    val incomingColor = tokens.successGreen

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(topBarBg)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Calls",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = tokens.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (visibleCalls.isNotEmpty()) {
                        Text(
                            text = "${visibleCalls.size} recent",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.textSecondary
                        )
                    }
                }
                HorizontalDivider(
                    thickness = 0.6.dp,
                    color = tokens.borderMid
                )
            }
        }
    ) { innerPadding ->
        if (visibleCalls.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .padding(bottom = if (hasFloatingBottomBar) 96.dp else 24.dp, start = 24.dp, end = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 2.dp,
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(activeAccent.copy(alpha = 0.14f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = null,
                                tint = activeAccent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text(
                            text = "No recent calls",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "Start a voice or video call from any chat or contact.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            val cardShape = RoundedCornerShape(20.dp)
            val baseCardBg = if (tokens.isDark) Color(0xFF152540) else Color(0xFFFFFFFF)
            val missedCardBg = if (tokens.isDark) Color(0xFF281B31) else Color(0xFFFFF1F2)
            val baseBorder = if (tokens.isDark) Color(0xFFA9C8F5).copy(alpha = 0.12f) else Color(0xFF0F172A).copy(alpha = 0.055f)
            val missedBorder = tokens.errorRed.copy(alpha = if (tokens.isDark) 0.42f else 0.24f)
            val actionPillBg = if (tokens.isDark) activeAccent.copy(alpha = 0.16f) else activeAccent.copy(alpha = 0.10f)

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .testTag("calls_list"),
                contentPadding = PaddingValues(
                    top = 10.dp,
                    bottom = if (hasFloatingBottomBar) 114.dp else 28.dp
                )
            ) {
                items(
                    items = visibleCalls,
                    key = { it.id!! },
                    contentType = { "call_row" }
                ) { session ->
                    val isOutgoing = session.callerId == currentUserId
                    val peerId = (if (isOutgoing) session.calleeId else session.callerId).orEmpty()
                    val peerName = (if (isOutgoing) session.calleeName else session.callerName)
                        .orEmpty()
                        .ifBlank { "Member" }
                    val peerPhoto = if (isOutgoing) session.calleePhotoUrl else session.callerPhotoUrl
                    val isVideoCall = session.isVideoCall == true
                    val isMissed = session.status == CallSession.STATUS_MISSED ||
                        session.status == CallSession.STATUS_DECLINED

                    val directionIcon = when {
                        isMissed -> Icons.AutoMirrored.Rounded.CallMissed
                        isOutgoing -> Icons.AutoMirrored.Rounded.CallMade
                        else -> Icons.AutoMirrored.Rounded.CallReceived
                    }
                    val directionTint = when {
                        isMissed -> tokens.errorRed
                        isOutgoing -> activeAccent
                        else -> incomingColor
                    }
                    val statusLabel = when {
                        isMissed && !isOutgoing -> "Missed"
                        isMissed && isOutgoing -> "Unanswered"
                        isOutgoing -> "Outgoing"
                        else -> "Incoming"
                    }
                    val timeLabel = formatRelativeTime(session.createdAt)
                    val target = CallTarget(
                        userId = peerId,
                        displayName = peerName,
                        photoUrl = peerPhoto,
                        conversationId = session.conversationId.orEmpty()
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = Motion.fadeTween(),
                                placementSpec = if (reduceMotion) null else tween(
                                    durationMillis = 150,
                                    easing = UniversMotion.FluidOutEasing
                                ),
                                fadeOutSpec = Motion.fadeTween()
                            )
                            .padding(horizontal = 12.dp, vertical = 3.5.dp)
                            .clip(cardShape)
                            .background(if (isMissed) missedCardBg else baseCardBg)
                            .border(
                                width = 0.75.dp,
                                color = if (isMissed) missedBorder else baseBorder,
                                shape = cardShape
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(
                                name = peerName,
                                photoUrl = peerPhoto,
                                size = 48.dp,
                                showGlassRing = true
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = peerName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isMissed) tokens.errorRed else tokens.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = directionIcon,
                                        contentDescription = statusLabel,
                                        tint = directionTint,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "$statusLabel ${if (isVideoCall) "video" else "voice"} · $timeLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isMissed) tokens.errorRed.copy(alpha = 0.88f) else tokens.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    haptics.tick()
                                    onCallBack(target, false)
                                },
                                modifier = Modifier.testTag("call_row_voice_${session.id}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(actionPillBg)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Call,
                                        contentDescription = "Voice call $peerName",
                                        tint = activeAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    haptics.tick()
                                    onCallBack(target, true)
                                },
                                modifier = Modifier.testTag("call_row_video_${session.id}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(actionPillBg)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Videocam,
                                        contentDescription = "Video call $peerName",
                                        tint = activeAccent,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
