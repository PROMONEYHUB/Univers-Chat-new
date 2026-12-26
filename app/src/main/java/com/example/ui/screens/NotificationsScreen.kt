package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.outlined.MarkChatUnread
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CallSession
import com.example.data.model.CallTarget
import com.example.data.model.Conversation
import com.example.data.model.UserProfile
import com.example.ui.components.Motion
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.iosSwipeBack
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.PlusJakartaSansFontFamily

private enum class NotificationFeedFilter(val label: String) {
    ALL("All"),
    MESSAGES("Unread"),
    CALLS("Calls"),
    MUTED("Muted")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    currentUserId: String,
    conversations: List<Conversation>,
    people: List<UserProfile>,
    callHistory: List<CallSession>,
    blockedUserIds: Set<String>,
    notificationsEnabled: Boolean,
    hasPhoneNotificationPermission: Boolean,
    inAppBannersEnabled: Boolean,
    showMessagePreviews: Boolean,
    vibrateEnabled: Boolean,
    onBack: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onToggleMuteConversation: (Conversation) -> Unit,
    onMarkAllRead: () -> Unit,
    onCallBack: (target: CallTarget, isVideoCall: Boolean) -> Unit,
    onToggleNotificationsEnabled: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onToggleInAppBanners: (Boolean) -> Unit,
    onToggleShowMessagePreviews: (Boolean) -> Unit,
    onToggleVibrate: (Boolean) -> Unit,
    onOpenHealthCheck: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current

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

    var selectedFilterName by rememberSaveable { mutableStateOf(NotificationFeedFilter.ALL.name) }
    val selectedFilter = remember(selectedFilterName) { NotificationFeedFilter.valueOf(selectedFilterName) }

    val peopleMap = remember(people) {
        people.mapNotNull { p -> p.userId?.takeIf(String::isNotBlank)?.let { it to p } }.toMap()
    }

    val unreadConversations = remember(conversations, currentUserId, blockedUserIds) {
        conversations
            .filter { conv ->
                val convId = conv.id.orEmpty()
                val otherId = conv.otherParticipantId(currentUserId)
                convId.isNotBlank() &&
                    (otherId == null || otherId !in blockedUserIds) &&
                    conv.unreadCountFor(currentUserId) > 0L
            }
            .distinctBy { it.id }
            .sortedByDescending { (it.lastMessageAt ?: it.updatedAt)?.toDate()?.time ?: 0L }
    }

    val mutedConversations = remember(conversations, currentUserId) {
        conversations
            .filter { !it.id.isNullOrBlank() && it.isMutedBy(currentUserId) }
            .distinctBy { it.id }
    }

    val recentCalls = remember(callHistory, currentUserId, blockedUserIds) {
        callHistory
            .filter { session ->
                val callId = session.id.orEmpty()
                val peerId = session.peerIdFor(currentUserId)
                callId.isNotBlank() && peerId.isNotBlank() && peerId !in blockedUserIds
            }
            .distinctBy { it.id }
            .take(10)
    }

    val totalUnreadMessages = remember(unreadConversations, currentUserId) {
        unreadConversations.sumOf { it.unreadCountFor(currentUserId) }
    }

    val missedCallCount = remember(recentCalls, currentUserId) {
        recentCalls.count { call ->
            call.calleeId == currentUserId &&
                (call.status == CallSession.STATUS_MISSED ||
                    call.status == CallSession.STATUS_DECLINED ||
                    call.status == CallSession.STATUS_RINGING)
        }
    }

    val needsAttentionBanner = !hasPhoneNotificationPermission || !notificationsEnabled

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
                        .padding(start = 6.dp, end = 12.dp, top = 8.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            haptics.lightTap()
                            onBack()
                        },
                        modifier = Modifier.testTag("notifications_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = tokens.textPrimary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Notifications",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 26.sp,
                                lineHeight = 30.sp,
                                letterSpacing = (-0.5).sp
                            ),
                            color = tokens.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (totalUnreadMessages > 0L) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(tokens.accentBlue)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (totalUnreadMessages > 99L) "99+" else totalUnreadMessages.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.onAccent
                                )
                            }
                        }
                    }
                    if (onOpenHealthCheck != null) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptics.lightTap()
                                    onOpenHealthCheck()
                                }
                                .testTag("action_notification_health_check")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(iconWellColor)
                                    .border(1.dp, tokens.borderArchitectural, CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsActive,
                                    contentDescription = "Notification Health Check",
                                    tint = tokens.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    if (unreadConversations.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                haptics.success()
                                onMarkAllRead()
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("notifications_mark_all_read")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DoneAll,
                                contentDescription = null,
                                tint = tokens.textPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Read all",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = tokens.textPrimary
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = tokens.borderArchitectural)
            }
        }
    ) { innerPadding ->
        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (needsAttentionBanner) {
                item(key = "notification_permission_notice", contentType = "notice_card") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(cardSurface)
                            .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(18.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(iconWellColor)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsOff,
                                contentDescription = null,
                                tint = tokens.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (!hasPhoneNotificationPermission) "Notifications are off" else "Alerts are paused",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = tokens.textPrimary
                            )
                            Text(
                                text = if (!hasPhoneNotificationPermission) {
                                    "Allow permission to receive messages and calls."
                                } else {
                                    "Turn alerts back on to get notified."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    haptics.lightTap()
                                    if (!hasPhoneNotificationPermission) {
                                        onRequestNotificationPermission()
                                    } else {
                                        onToggleNotificationsEnabled(true)
                                    }
                                }
                                .testTag("notif_enable_cta_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(tokens.accentBlue)
                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = "Enable",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = PlusJakartaSansFontFamily
                                    ),
                                    color = tokens.onAccent
                                )
                            }
                        }
                    }
                }
            }

            // Monochrome Activity Filter Pills with 48.dp min touch targets
            item(key = "notification_filter_bar", contentType = "filter_bar") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(
                        items = NotificationFeedFilter.entries,
                        key = { it.name },
                        contentType = { "notif_filter_pill" }
                    ) { filter ->
                        val selected = selectedFilter == filter
                        val count = when (filter) {
                            NotificationFeedFilter.ALL -> unreadConversations.size + recentCalls.size
                            NotificationFeedFilter.MESSAGES -> unreadConversations.size
                            NotificationFeedFilter.CALLS -> recentCalls.size
                            NotificationFeedFilter.MUTED -> mutedConversations.size
                        }
                        val pillBg = if (selected) tokens.accentBlue else cardSurface
                        val pillBorder = if (selected) tokens.accentBlue else tokens.borderArchitectural
                        val contentColor = if (selected) tokens.onAccent else tokens.textSecondary

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    haptics.selectionTick()
                                    selectedFilterName = filter.name
                                }
                                .testTag("notif_filter_${filter.name.lowercase()}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(pillBg)
                                    .border(1.dp, pillBorder, RoundedCornerShape(999.dp))
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = contentColor
                                )
                                if (count > 0) {
                                    Text(
                                        text = count.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        color = contentColor.copy(alpha = if (selected) 0.86f else 0.72f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Unread Messages Feed
            if (selectedFilter == NotificationFeedFilter.ALL || selectedFilter == NotificationFeedFilter.MESSAGES) {
                if (unreadConversations.isNotEmpty()) {
                    item(key = "section_unread_header", contentType = "section_header") {
                        NotificationSectionHeader(
                            title = "Unread",
                            countText = unreadConversations.size.toString()
                        )
                    }
                    items(
                        items = unreadConversations,
                        key = { "unread_${it.id.orEmpty()}" },
                        contentType = { "unread_card" }
                    ) { conv ->
                        val convId = conv.id.orEmpty()
                        val otherId = conv.otherParticipantId(currentUserId)
                        val otherProfile = otherId?.let { peopleMap[it] }
                        val title = if (conv.type != Conversation.TYPE_GROUP) {
                            otherProfile?.displayName?.takeIf { it.isNotBlank() }
                                ?: conv.displayTitleFor(currentUserId)
                        } else {
                            conv.displayTitleFor(currentUserId)
                        }
                        val avatarUrl = if (conv.type == Conversation.TYPE_GROUP) {
                            conv.resolvedGroupPhotoUrl()
                        } else {
                            otherProfile?.photoUrl
                        }
                        val unreadCount = conv.unreadCountFor(currentUserId)
                        val preview = if (showMessagePreviews) {
                            conv.lastMessageText.orEmpty().ifBlank { "New message" }
                        } else {
                            "New message"
                        }
                        val timeText = remember(conv.lastMessageAt, conv.updatedAt) {
                            formatRelativeTime(conv.lastMessageAt ?: conv.updatedAt)
                        }

                        NotificationActivityCard(
                            title = title,
                            subtitle = preview,
                            timeLabel = timeText,
                            avatarName = title,
                            avatarUrl = avatarUrl,
                            isGroup = conv.type == Conversation.TYPE_GROUP,
                            isOnline = otherProfile?.isCurrentlyOnline() == true,
                            trailingBadgeText = if (unreadCount > 99L) "99+" else unreadCount.toString(),
                            cardSurface = cardSurface,
                            onClick = {
                                haptics.lightTap()
                                onOpenConversation(convId)
                            },
                            testTag = "notif_unread_card_$convId",
                            modifier = Modifier.animateItem(
                                fadeInSpec = Motion.fastTween(),
                                fadeOutSpec = Motion.fastTween(),
                                placementSpec = Motion.defaultSpring()
                            )
                        )
                    }
                }
            }

            // Missed & Recent Calls Feed
            if (selectedFilter == NotificationFeedFilter.ALL || selectedFilter == NotificationFeedFilter.CALLS) {
                if (recentCalls.isNotEmpty()) {
                    item(key = "section_calls_header", contentType = "section_header") {
                        NotificationSectionHeader(
                            title = if (missedCallCount > 0) "Missed & recent calls" else "Recent calls",
                            countText = recentCalls.size.toString()
                        )
                    }
                    items(
                        items = recentCalls,
                        key = { "call_${it.id.orEmpty()}" },
                        contentType = { "call_card" }
                    ) { call ->
                        val peerId = call.peerIdFor(currentUserId)
                        val peerName = call.peerNameFor(currentUserId)
                        val peerPhoto = call.peerPhotoUrlFor(currentUserId)
                        val isIncoming = call.calleeId == currentUserId
                        val isVideo = call.isVideoCall == true
                        val isMissed = isIncoming &&
                            (call.status == CallSession.STATUS_MISSED ||
                                call.status == CallSession.STATUS_DECLINED ||
                                call.status == CallSession.STATUS_RINGING)
                        val callStatusText = when {
                            isMissed -> if (isVideo) "Missed video call" else "Missed voice call"
                            isIncoming -> if (isVideo) "Incoming video call" else "Incoming voice call"
                            else -> if (isVideo) "Outgoing video call" else "Outgoing voice call"
                        }
                        val timeText = remember(call.createdAt) {
                            formatRelativeTime(call.createdAt)
                        }

                        CallNotificationCard(
                            peerName = peerName,
                            peerPhoto = peerPhoto,
                            statusText = callStatusText,
                            timeText = timeText,
                            isMissed = isMissed,
                            isVideo = isVideo,
                            cardSurface = cardSurface,
                            iconWellColor = iconWellColor,
                            onCallBack = {
                                haptics.lightTap()
                                onCallBack(
                                    CallTarget(
                                        userId = peerId,
                                        displayName = peerName,
                                        photoUrl = peerPhoto,
                                        conversationId = call.conversationId.orEmpty()
                                    ),
                                    isVideo
                                )
                            },
                            modifier = Modifier.animateItem(
                                fadeInSpec = Motion.fastTween(),
                                fadeOutSpec = Motion.fastTween(),
                                placementSpec = Motion.defaultSpring()
                            )
                        )
                    }
                }
            }

            // Muted Chats Section
            if (selectedFilter == NotificationFeedFilter.MUTED) {
                if (mutedConversations.isNotEmpty()) {
                    item(key = "section_muted_header", contentType = "section_header") {
                        NotificationSectionHeader(
                            title = "Muted",
                            countText = mutedConversations.size.toString()
                        )
                    }
                    items(
                        items = mutedConversations,
                        key = { "muted_${it.id.orEmpty()}" },
                        contentType = { "muted_card" }
                    ) { conv ->
                        val otherId = conv.otherParticipantId(currentUserId)
                        val otherProfile = otherId?.let { peopleMap[it] }
                        val title = conv.displayTitleFor(currentUserId)
                        Row(
                            modifier = Modifier
                                .animateItem(
                                    fadeInSpec = Motion.fastTween(),
                                    fadeOutSpec = Motion.fastTween(),
                                    placementSpec = Motion.defaultSpring()
                                )
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(cardSurface)
                                .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(18.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(
                                name = title,
                                photoUrl = if (conv.type == Conversation.TYPE_GROUP) conv.resolvedGroupPhotoUrl() else otherProfile?.photoUrl,
                                size = 44.dp,
                                isGroup = conv.type == Conversation.TYPE_GROUP,
                                showGlassRing = false
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = tokens.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Muted",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                            TextButton(
                                onClick = {
                                    haptics.selectionTick()
                                    onToggleMuteConversation(conv)
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(
                                    text = "Unmute",
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Clean Monochrome Empty State
            val isFeedEmpty = when (selectedFilter) {
                NotificationFeedFilter.ALL -> unreadConversations.isEmpty() && recentCalls.isEmpty()
                NotificationFeedFilter.MESSAGES -> unreadConversations.isEmpty()
                NotificationFeedFilter.CALLS -> recentCalls.isEmpty()
                NotificationFeedFilter.MUTED -> mutedConversations.isEmpty()
            }
            if (isFeedEmpty) {
                item(key = "notif_empty_state", contentType = "empty_state") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(cardSurface)
                            .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(20.dp))
                            .padding(horizontal = 24.dp, vertical = 28.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(iconWellColor)
                        ) {
                            Icon(
                                imageVector = if (selectedFilter == NotificationFeedFilter.MUTED) {
                                    Icons.Outlined.NotificationsOff
                                } else {
                                    Icons.Outlined.Notifications
                                },
                                contentDescription = null,
                                tint = tokens.textPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = when (selectedFilter) {
                                NotificationFeedFilter.MUTED -> "No muted chats"
                                NotificationFeedFilter.CALLS -> "No recent calls"
                                else -> "All caught up"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = tokens.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = when (selectedFilter) {
                                NotificationFeedFilter.MUTED -> "Long-press a chat to mute notifications."
                                NotificationFeedFilter.CALLS -> "Recent voice and video calls will appear here."
                                else -> "New messages and missed calls appear here."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Preferences Card
            item(key = "notif_preferences_header", contentType = "section_header") {
                Spacer(modifier = Modifier.height(6.dp))
                NotificationSectionHeader(title = "Preferences")
            }

            item(key = "notif_preferences_card", contentType = "preferences_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(cardSurface)
                        .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(18.dp))
                ) {
                    NotificationPrefToggleRow(
                        icon = Icons.Outlined.Notifications,
                        title = "Push alerts",
                        subtitle = "Notify for new messages and calls",
                        checked = notificationsEnabled,
                        iconWellColor = iconWellColor,
                        onCheckedChange = { enabled ->
                            if (enabled && !hasPhoneNotificationPermission) {
                                onRequestNotificationPermission()
                            }
                            onToggleNotificationsEnabled(enabled)
                        },
                        testTag = "notif_master_switch"
                    )
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = tokens.borderArchitectural,
                        modifier = Modifier.padding(start = 62.dp, end = 14.dp)
                    )
                    NotificationPrefToggleRow(
                        icon = Icons.Outlined.MarkChatUnread,
                        title = "In-app banners",
                        subtitle = "Show banner at the top while using the app",
                        checked = inAppBannersEnabled,
                        iconWellColor = iconWellColor,
                        onCheckedChange = onToggleInAppBanners,
                        testTag = "notif_banners_switch"
                    )
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = tokens.borderArchitectural,
                        modifier = Modifier.padding(start = 62.dp, end = 14.dp)
                    )
                    NotificationPrefToggleRow(
                        icon = Icons.Outlined.Visibility,
                        title = "Message previews",
                        subtitle = "Show message text inside notifications",
                        checked = showMessagePreviews,
                        iconWellColor = iconWellColor,
                        onCheckedChange = onToggleShowMessagePreviews,
                        testTag = "notif_previews_switch"
                    )
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = tokens.borderArchitectural,
                        modifier = Modifier.padding(start = 62.dp, end = 14.dp)
                    )
                    NotificationPrefToggleRow(
                        icon = Icons.Outlined.Vibration,
                        title = "Vibration",
                        subtitle = "Vibrate on alerts and actions",
                        checked = vibrateEnabled,
                        iconWellColor = iconWellColor,
                        onCheckedChange = onToggleVibrate,
                        testTag = "notif_vibrate_switch"
                    )
                }
            }

            item(key = "notif_bottom_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun NotificationSectionHeader(
    title: String,
    countText: String? = null
) {
    val tokens = LocalGlassTokens.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 2.dp)
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            ),
            color = tokens.textSecondary
        )
        if (!countText.isNullOrBlank()) {
            Text(
                text = countText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.SemiBold,
                color = tokens.textSecondary.copy(alpha = 0.72f)
            )
        }
    }
}

@Composable
private fun NotificationActivityCard(
    title: String,
    subtitle: String,
    timeLabel: String,
    avatarName: String,
    avatarUrl: String?,
    isGroup: Boolean,
    isOnline: Boolean,
    trailingBadgeText: String,
    cardSurface: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 68.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(cardSurface)
            .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UserAvatar(
            name = avatarName,
            photoUrl = avatarUrl,
            size = 46.dp,
            isGroup = isGroup,
            showPresence = !isGroup,
            isOnline = isOnline,
            showGlassRing = false
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = tokens.textSecondary
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)
                .clip(CircleShape)
                .background(tokens.accentBlue)
                .padding(horizontal = 7.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = trailingBadgeText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.Bold,
                color = tokens.onAccent
            )
        }
    }
}

@Composable
private fun CallNotificationCard(
    peerName: String,
    peerPhoto: String?,
    statusText: String,
    timeText: String,
    isMissed: Boolean,
    isVideo: Boolean,
    cardSurface: Color,
    iconWellColor: Color,
    onCallBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 68.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(cardSurface)
            .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UserAvatar(
            name = peerName,
            photoUrl = peerPhoto,
            size = 44.dp,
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
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isMissed) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = tokens.accentBlue
                    ) {
                        Text(
                            text = "MISSED",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                letterSpacing = 0.5.sp
                            ),
                            fontWeight = FontWeight.Bold,
                            color = tokens.onAccent,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (isMissed) {
                        Icons.AutoMirrored.Rounded.CallMissed
                    } else {
                        Icons.AutoMirrored.Rounded.CallReceived
                    },
                    contentDescription = null,
                    tint = if (isMissed) tokens.textPrimary else tokens.textSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "$statusText · $timeText",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (isMissed) tokens.textPrimary else tokens.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .clip(CircleShape)
                .clickable(onClick = onCallBack)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(iconWellColor)
                    .border(1.dp, tokens.borderArchitectural, CircleShape)
            ) {
                Icon(
                    imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                    contentDescription = "Call back $peerName",
                    tint = tokens.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun NotificationPrefToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    iconWellColor: Color,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 58.dp)
            .clickable {
                haptics.selectionTick()
                onCheckedChange(!checked)
            }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconWellColor)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tokens.textPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Medium
                ),
                color = tokens.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = {
                haptics.selectionTick()
                onCheckedChange(it)
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = tokens.onAccent,
                checkedTrackColor = tokens.accentBlue,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = tokens.textSecondary,
                uncheckedTrackColor = if (tokens.isOled) Color(0xFF000000) else tokens.surfaceElevated,
                uncheckedBorderColor = tokens.borderArchitectural
            )
        )
    }
}
