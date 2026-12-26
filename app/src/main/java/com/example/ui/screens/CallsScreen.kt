package com.example.ui.screens

import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CallSession
import com.example.data.model.CallTarget
import com.example.ui.components.Motion
import com.example.ui.components.UniversMotion
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.rememberMotionHaptics
import com.example.ui.components.useReduceMotion
import com.example.ui.theme.LocalGlassTokens

private enum class CallHistoryFilter(val label: String) {
    ALL("All"),
    MISSED("Missed"),
    VOICE("Voice"),
    VIDEO("Video")
}

/**
 * Top-level Calls tab displaying recent voice and video call history.
 * Strictly monochrome cards with missed-call filtering and quick one-tap call-back buttons.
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
    var selectedFilter by rememberSaveable { mutableStateOf(CallHistoryFilter.ALL) }

    val allVisibleCalls = remember(calls, currentUserId, blockedUserIds) {
        calls
            .filter { session ->
                val id = session.id.orEmpty()
                val peerId = (if (session.callerId == currentUserId) session.calleeId else session.callerId).orEmpty()
                id.isNotBlank() && peerId !in blockedUserIds
            }
            .distinctBy { it.id }
    }

    val missedCount = remember(allVisibleCalls) {
        allVisibleCalls.count {
            it.status == CallSession.STATUS_MISSED || it.status == CallSession.STATUS_DECLINED
        }
    }

    val filteredCalls = remember(allVisibleCalls, selectedFilter) {
        allVisibleCalls.filter { session ->
            when (selectedFilter) {
                CallHistoryFilter.ALL -> true
                CallHistoryFilter.MISSED ->
                    session.status == CallSession.STATUS_MISSED || session.status == CallSession.STATUS_DECLINED
                CallHistoryFilter.VOICE -> session.isVideoCall != true
                CallHistoryFilter.VIDEO -> session.isVideoCall == true
            }
        }
    }

    val cardSurface = when {
        tokens.isOled -> Color(0xFF0A0A0A)
        tokens.isDark -> tokens.surfaceElevated
        else -> Color(0xFFFFFFFF)
    }

    val actionWellBg = when {
        tokens.isOled -> Color(0xFF161616)
        tokens.isDark -> Color(0xFF262626)
        else -> Color(0xFFF2F2F2)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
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
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = "Calls",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 44.sp,
                            lineHeight = 46.sp,
                            letterSpacing = (-0.8).sp
                        ),
                        color = tokens.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (allVisibleCalls.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .clip(CircleShape)
                                .background(cardSurface)
                                .border(1.dp, tokens.borderArchitectural, CircleShape)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "${allVisibleCalls.size} recent",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = FontWeight.SemiBold,
                                color = tokens.textPrimary
                            )
                        }
                    }
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(items = CallHistoryFilter.entries, key = { it.name }) { filter ->
                        val isSelected = selectedFilter == filter
                        val badgeCount = if (filter == CallHistoryFilter.MISSED) missedCount else 0
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    if (selectedFilter != filter) {
                                        haptics.tick()
                                        selectedFilter = filter
                                    }
                                }
                                .testTag("calls_filter_${filter.name.lowercase()}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) tokens.accentBlue else cardSurface)
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) tokens.accentBlue else tokens.borderArchitectural,
                                        shape = CircleShape
                                    )
                                    .padding(horizontal = 14.dp)
                            ) {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (isSelected) tokens.onAccent else tokens.textSecondary,
                                    maxLines = 1
                                )
                                if (badgeCount > 0) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 18.dp, minHeight = 16.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSelected) tokens.onAccent.copy(alpha = 0.16f)
                                                else tokens.textPrimary.copy(alpha = if (tokens.isDark) 0.14f else 0.08f)
                                            )
                                            .padding(horizontal = 5.dp)
                                    ) {
                                        Text(
                                            text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.5.sp,
                                                lineHeight = 11.sp,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) tokens.onAccent else tokens.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = tokens.borderArchitectural
                )
            }
        }
    ) { innerPadding ->
        if (filteredCalls.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .padding(bottom = if (hasFloatingBottomBar) 96.dp else 40.dp, start = 36.dp, end = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(cardSurface)
                        .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(20.dp))
                ) {
                    Icon(
                        imageVector = if (selectedFilter == CallHistoryFilter.MISSED) {
                            Icons.AutoMirrored.Rounded.CallMissed
                        } else if (selectedFilter == CallHistoryFilter.VIDEO) {
                            Icons.Rounded.Videocam
                        } else {
                            Icons.Rounded.Call
                        },
                        contentDescription = null,
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = when (selectedFilter) {
                        CallHistoryFilter.ALL -> "No calls yet"
                        CallHistoryFilter.MISSED -> "No missed calls"
                        CallHistoryFilter.VOICE -> "No voice calls"
                        CallHistoryFilter.VIDEO -> "No video calls"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = tokens.textPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = when (selectedFilter) {
                        CallHistoryFilter.ALL -> "Voice and video calls will appear here."
                        else -> "Try switching filters to view other calls."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .testTag("calls_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = if (hasFloatingBottomBar) 118.dp else 32.dp
                )
            ) {
                items(
                    items = filteredCalls,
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

                    Row(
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
                            .clip(RoundedCornerShape(18.dp))
                            .background(cardSurface)
                            .border(
                                width = 1.dp,
                                color = if (isMissed) tokens.textPrimary.copy(alpha = 0.28f) else tokens.borderArchitectural,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable {
                                haptics.tick()
                                onCallBack(target, isVideoCall)
                            }
                            .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            name = peerName,
                            photoUrl = peerPhoto,
                            size = 46.dp,
                            showGlassRing = false
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = peerName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (isMissed) FontWeight.Bold else FontWeight.SemiBold,
                                    color = tokens.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isMissed && !isOutgoing) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(tokens.accentBlue)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "MISSED",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                letterSpacing = 0.5.sp
                                            ),
                                            fontWeight = FontWeight.Bold,
                                            color = tokens.onAccent
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = directionIcon,
                                    contentDescription = statusLabel,
                                    tint = if (isMissed) tokens.textPrimary else tokens.textSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "$statusLabel ${if (isVideoCall) "video" else "voice"} · $timeLabel",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontWeight = if (isMissed) FontWeight.Medium else FontWeight.Normal,
                                    color = if (isMissed) tokens.textPrimary else tokens.textSecondary,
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
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (!isVideoCall && isMissed) tokens.accentBlue else actionWellBg)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Call,
                                    contentDescription = "Voice call $peerName",
                                    tint = if (!isVideoCall && isMissed) tokens.onAccent else tokens.textPrimary,
                                    modifier = Modifier.size(17.dp)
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
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (isVideoCall && isMissed) tokens.accentBlue else actionWellBg)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Videocam,
                                    contentDescription = "Video call $peerName",
                                    tint = if (isVideoCall && isMissed) tokens.onAccent else tokens.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
