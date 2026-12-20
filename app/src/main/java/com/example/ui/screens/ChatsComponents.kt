package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Conversation
import com.example.data.model.Message
import com.example.data.model.UserProfile
import com.example.data.model.toMillisSafe
import com.example.data.repository.MessagingRepository
import com.example.ui.components.GlassSurface
import com.example.ui.components.LocalReduceMotion
import com.example.ui.components.Motion
import com.example.ui.components.UniversMotion
import com.example.ui.components.UserAvatar
import com.example.ui.components.bouncyPressScale
import com.example.ui.components.cinematicBreathing
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.rememberIosHaptics
import com.example.ui.components.sharedChatAvatar
import com.example.ui.components.sharedChatTitle
import com.example.ui.theme.IosRed
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.viewmodel.ChatFilter
import kotlinx.coroutines.delay

/**
 * Liquid Glass Folder Tabs Bar with frosted capsule pills and bouncy badge counts.
 */
@Composable
fun UniversFolderTabsBar(
    selectedFilter: ChatFilter,
    unreadConvCount: Int,
    onSelectFilter: (ChatFilter) -> Unit,
    modifier: Modifier = Modifier,
    tabCounts: Map<ChatFilter, Int> = emptyMap()
) {
    val haptics = com.example.ui.components.rememberMotionHaptics()
    val tokens = LocalGlassTokens.current
    val reduceMotion = com.example.ui.components.useReduceMotion()
    val density = LocalDensity.current

    val filters = remember { listOf(ChatFilter.ALL, ChatFilter.UNREAD, ChatFilter.GROUPS) }
    val selectedIndex = remember(selectedFilter) {
        filters.indexOf(selectedFilter).coerceAtLeast(0)
    }

    val trackBg = if (tokens.isDark) Color(0xFF131B28) else Color(0xFFE9EEF6)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .height(40.dp)
            .clip(CircleShape)
            .background(trackBg)
            .border(0.6.dp, tokens.borderMid, CircleShape)
            .padding(3.dp)
    ) {
        val tabCount = filters.size
        val tabWidthDp = maxWidth / tabCount
        val tabWidthPx = with(density) { tabWidthDp.toPx() }
        val animatedIndex = animateFloatAsState(
            targetValue = selectedIndex.toFloat(),
            animationSpec = if (reduceMotion) Motion.fadeTween() else Motion.Pill,
            label = "chats_filter_pill_index"
        )

        // Sliding selection pill
        Box(
            modifier = Modifier
                .offset { IntOffset((animatedIndex.value * tabWidthPx).roundToInt(), 0) }
                .width(tabWidthDp)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(tokens.outgoingBubbleTop, tokens.outgoingBubbleBottom)
                    )
                )
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            filters.forEach { filter ->
                val isSelected = filter == selectedFilter
                val label = when (filter) {
                    ChatFilter.ALL -> "All"
                    ChatFilter.UNREAD -> "Unread"
                    ChatFilter.GROUPS -> "Groups"
                    ChatFilter.DIRECT -> "Direct"
                }
                val count = if (filter == ChatFilter.UNREAD) {
                    tabCounts[ChatFilter.UNREAD] ?: unreadConvCount
                } else {
                    0
                }
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) Color.White else tokens.textSecondary,
                    animationSpec = Motion.fadeTween(),
                    label = "tab_text_color_${filter.name}"
                )

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable {
                            if (filter != selectedFilter) {
                                haptics.tick()
                            }
                            onSelectFilter(filter)
                        }
                        .testTag("filter_chip_${filter.name.lowercase()}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = textColor,
                            maxLines = 1
                        )
                        if (count > 0) {
                            val badgeBg = if (isSelected) {
                                Color.White.copy(alpha = 0.24f)
                            } else {
                                tokens.accentBlue
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                                    .clip(CircleShape)
                                    .background(badgeBg)
                                    .padding(horizontal = 5.dp)
                            ) {
                                Text(
                                    text = if (count > 99) "99+" else count.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Horizontal row of pinned conversations with 56dp avatars, gradient accent ring, and unread badge.
 */
@Composable
fun PinnedConversationsRow(
    pinnedConversations: List<Conversation>,
    currentUserId: String,
    peopleMap: Map<String, UserProfile>,
    onOpenConversation: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (pinnedConversations.isEmpty()) return
    val tokens = LocalGlassTokens.current
    val haptics = com.example.ui.components.rememberMotionHaptics()
    val ringBrush = remember(tokens.accentBlue, tokens.accentCyan) {
        Brush.sweepGradient(listOf(tokens.accentBlue, tokens.accentCyan, tokens.accentBlue))
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Pinned",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = tokens.textSecondary,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 2.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(
                items = pinnedConversations,
                key = { "pin_${it.id.orEmpty()}" },
                contentType = { "pinned_avatar" }
            ) { conv ->
                val convId = conv.id.orEmpty()
                val isGroup = conv.type == Conversation.TYPE_GROUP
                val isSelfChat = !isGroup && conv.members.orEmpty().distinct().size <= 1
                val otherId = conv.otherParticipantId(currentUserId)
                val otherProfile = otherId?.let { peopleMap[it] }
                val title = when {
                    isGroup -> conv.displayTitleFor(currentUserId)
                    isSelfChat -> "Saved"
                    else -> otherProfile?.displayName?.takeIf { it.isNotBlank() }
                        ?: conv.displayTitleFor(currentUserId)
                }
                val photoUrl = when {
                    isGroup -> conv.resolvedGroupPhotoUrl()
                    isSelfChat -> null
                    otherProfile != null -> otherProfile.photoUrl
                    otherId != null -> conv.participantPhotos?.get(otherId)
                    else -> null
                }
                val unreadCount = conv.unreadCountFor(currentUserId)

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(64.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            if (convId.isNotBlank()) {
                                haptics.tick()
                                onOpenConversation(convId)
                            }
                        }
                        .padding(vertical = 2.dp)
                        .testTag("pinned_chat_avatar_$convId")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(62.dp)
                                .border(2.dp, ringBrush, CircleShape)
                                .padding(3.dp)
                        ) {
                            UserAvatar(
                                name = title,
                                photoUrl = photoUrl,
                                size = 56.dp,
                                isGroup = isGroup,
                                isSavedMessages = isSelfChat,
                                showPresence = false,
                                showGlassRing = true
                            )
                        }
                        if (unreadCount > 0L) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 2.dp, y = (-2).dp)
                                    .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                                    .clip(CircleShape)
                                    .background(tokens.errorRed)
                                    .border(1.5.dp, tokens.canvasBase, CircleShape)
                                    .padding(horizontal = 4.dp)
                            ) {
                                Text(
                                    text = if (unreadCount > 99L) "99+" else unreadCount.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = title.substringBefore(" "),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = tokens.borderMid.copy(alpha = 0.55f),
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

@Composable
fun TelegramFolderTabsBar(
    selectedFilter: ChatFilter,
    unreadConvCount: Int,
    onSelectFilter: (ChatFilter) -> Unit,
    modifier: Modifier = Modifier,
    tabCounts: Map<ChatFilter, Int> = emptyMap()
) = UniversFolderTabsBar(selectedFilter, unreadConvCount, onSelectFilter, modifier, tabCounts)

/**
 * Floating glass "Active Now" contacts strip with glass-ring avatars.
 */
@Composable
fun UniversStoriesRow(
    people: List<UserProfile>,
    onPersonClick: (UserProfile) -> Unit,
    modifier: Modifier = Modifier,
    onNewChatClick: (() -> Unit)? = null
) {
    if (people.isEmpty() && onNewChatClick == null) return
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current
    val uniquePeople = remember(people) {
        people.filter { !it.userId.isNullOrBlank() }.distinctBy { it.userId }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onNewChatClick != null) {
                item(key = "new_contact_shortcut", contentType = "new_shortcut") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                haptics.lightTap()
                                onNewChatClick()
                            }
                            .padding(vertical = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(tokens.accentBlue.copy(alpha = if (tokens.isDark) 0.18f else 0.12f))
                                .border(0.75.dp, tokens.accentBlue.copy(alpha = 0.35f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "New chat",
                                tint = tokens.accentCyan,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = "New",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            fontWeight = FontWeight.Medium,
                            color = tokens.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            itemsIndexed(
                items = uniquePeople,
                key = { idx, person -> person.userId?.takeIf(String::isNotBlank) ?: "story_$idx" },
                contentType = { _, _ -> "story_person" }
            ) { _, person ->
                val isPersonOnline = person.isCurrentlyOnline()
                val personDisplayName = person.displayName.orEmpty().ifBlank { "User" }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            haptics.lightTap()
                            onPersonClick(person)
                        }
                        .padding(vertical = 2.dp)
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        UserAvatar(
                            name = personDisplayName,
                            photoUrl = person.photoUrl,
                            size = 52.dp,
                            showPresence = false,
                            showGlassRing = true
                        )
                        if (isPersonOnline) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(tokens.canvasBase)
                                    .padding(2.dp)
                                    .clip(CircleShape)
                                    .background(tokens.successGreen)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = personDisplayName.substringBefore(" ").ifBlank { "User" },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        fontWeight = if (isPersonOnline) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isPersonOnline) tokens.textPrimary else tokens.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
    }
}

@Composable
fun TelegramStoriesRow(
    people: List<UserProfile>,
    onPersonClick: (UserProfile) -> Unit,
    modifier: Modifier = Modifier,
    onNewChatClick: (() -> Unit)? = null
) = UniversStoriesRow(people, onPersonClick, modifier, onNewChatClick)

/**
 * Pure Liquid Glass Conversation Card:
 * - Floating glass card with 26dp corners & margins (never touches edges)
 * - Avatar wrapped in a crisp glass ring
 * - Press scales cleanly to 0.97 and brightens edge highlight with spring release
 * - Unread badge pops in with a bounce
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UniversConversationRow(
    conversation: Conversation,
    currentUserId: String,
    otherProfile: UserProfile?,
    isSelected: Boolean,
    showBottomDivider: Boolean = true,
    typingText: String? = null,
    draftText: String = "",
    previewOverride: String? = null,
    blockedUserIds: Set<String> = emptySet(),
    peopleNames: Map<String, String> = emptyMap(),
    onClick: () -> Unit,
    onLongClick: () -> Unit = {}
) {
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current
    val accentPrimary = tokens.accentCyan

    val convId = conversation.id.orEmpty()
    val convTitle = conversation.title.orEmpty()
    val lastMsgText = previewOverride?.takeIf { it.isNotBlank() } ?: conversation.lastMessageText.orEmpty()
    val lastSenderName = conversation.lastMessageSenderName.orEmpty()
    val isGroup = conversation.type == Conversation.TYPE_GROUP
    val isSelfChat = !isGroup && conversation.members.orEmpty().distinct().size <= 1
    val otherId = conversation.otherParticipantId(currentUserId)
    val isOfficialBot = convId == "system_auth_bot" ||
        otherId == "system_auth_bot" ||
        convTitle.contains("Verification Bot", ignoreCase = true) ||
        convTitle.contains("System Bot", ignoreCase = true)

    val title = when {
        isOfficialBot -> "Univers Verification Bot"
        isGroup -> conversation.displayTitleFor(currentUserId)
        isSelfChat -> "Saved Messages"
        else -> otherProfile?.displayName?.takeIf { it.isNotBlank() }
            ?: conversation.displayTitleFor(currentUserId)
    }

    val avatarUrl = when {
        isGroup -> conversation.resolvedGroupPhotoUrl()
        isSelfChat || isOfficialBot -> null
        otherProfile != null -> otherProfile.photoUrl
        otherId != null -> conversation.participantPhotos?.get(otherId)
        else -> null
    }

    val unreadCount = conversation.unreadCountFor(currentUserId)
    val isPinned = conversation.isPinnedBy(currentUserId)
    val isMuted = conversation.isMutedBy(currentUserId)
    val isOutgoing = conversation.lastMessageSenderId == currentUserId && lastMsgText.isNotBlank()
    val timestamp = conversation.lastMessageAt ?: conversation.updatedAt ?: conversation.createdAt
    val timeText = remember(timestamp) { formatRelativeTime(timestamp) }

    val isReadByOther = remember(conversation.lastReadAt, conversation.lastMessageAt, otherId) {
        if (otherId == null) false
        else {
            val lastReadTime = conversation.lastReadAt?.get(otherId)?.toMillisSafe() ?: 0L
            val lastMsgTime = conversation.lastMessageAt?.toMillisSafe() ?: 0L
            lastReadTime >= lastMsgTime && lastMsgTime > 0L
        }
    }

    val isImagePreview = conversation.lastMessageType == Message.TYPE_IMAGE
    val isPollPreview = conversation.lastMessageType == Message.TYPE_POLL
    val isVoicePreview = conversation.lastMessageType == Message.TYPE_AUDIO
    val isEncryptedPlaceholderPreview = lastMsgText.contains("Encrypted message", ignoreCase = true) &&
        lastMsgText.contains("🔒")

    // Strip redundant leading emoji prefix when we already render a crisp vector icon beside it
    val cleanLastMsgText = remember(lastMsgText, isImagePreview, isPollPreview, isVoicePreview) {
        val raw = lastMsgText.trim()
        when {
            isImagePreview -> raw.removePrefix("📷").trim().ifBlank { "Photo" }
            isVoicePreview -> raw.removePrefix("🎤").trim().ifBlank { "Voice message" }
            isPollPreview -> raw.removePrefix("📊").trim().ifBlank { "Poll" }
            else -> raw
        }
    }

    val previewText = remember(cleanLastMsgText, isOfficialBot, isGroup, isSelfChat, isEncryptedPlaceholderPreview) {
        when {
            cleanLastMsgText.isBlank() -> when {
                isOfficialBot -> "Official alerts & OTP verification"
                isGroup -> "Group created · say hello"
                isSelfChat -> "Personal cloud notes & media"
                else -> "Tap to start chatting"
            }
            isEncryptedPlaceholderPreview -> "End-to-end encrypted"
            else -> RichMessageMedia.formatCompactPreviewText(cleanLastMsgText)
        }
    }

    val hasFreshTyping = remember(conversation.typingBy, currentUserId, blockedUserIds) {
        val now = System.currentTimeMillis()
        conversation.typingBy.orEmpty().any { (uid, ts) ->
            uid != currentUserId && uid !in blockedUserIds && (now - ts.toMillisSafe()) in -5_000L..12_000L
        }
    }
    var localTypingClockMs by remember(conversation.id, hasFreshTyping) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    LaunchedEffect(conversation.typingBy, hasFreshTyping, currentUserId, blockedUserIds) {
        localTypingClockMs = System.currentTimeMillis()
        while (hasFreshTyping) {
            delay(1500L)
            val now = System.currentTimeMillis()
            localTypingClockMs = now
            val stillFresh = conversation.typingBy.orEmpty().any { (uid, ts) ->
                uid != currentUserId && uid !in blockedUserIds && (now - ts.toMillisSafe()) in -5_000L..12_000L
            }
            if (!stillFresh) break
        }
    }
    val resolvedTypingText = typingText ?: remember(
        conversation.typingBy,
        currentUserId,
        blockedUserIds,
        peopleNames,
        localTypingClockMs,
        hasFreshTyping
    ) {
        if (!hasFreshTyping) null
        else conversation.formatTypingSummary(
            currentUserId = currentUserId,
            blockedUserIds = blockedUserIds,
            peopleNames = peopleNames,
            nowMillis = localTypingClockMs
        )
    }

    val cardShape = RoundedCornerShape(20.dp)
    val cardBg = when {
        isSelected -> tokens.accentBlue.copy(alpha = if (tokens.isDark) 0.25f else 0.11f)
        unreadCount > 0L && !isMuted -> if (tokens.isDark) Color(0xFF1B3054) else Color(0xFFEEF4FF)
        isPinned -> if (tokens.isDark) Color(0xFF172947) else Color(0xFFF4F7FC)
        else -> if (tokens.isDark) Color(0xFF152540) else Color(0xFFFFFFFF)
    }
    val cardBorderColor = when {
        isSelected -> tokens.accentCyan.copy(alpha = 0.65f)
        unreadCount > 0L && !isMuted -> tokens.accentCyan.copy(alpha = if (tokens.isDark) 0.42f else 0.24f)
        isPinned -> tokens.borderMid.copy(alpha = 1.0f)
        else -> if (tokens.isDark) Color(0xFFA9C8F5).copy(alpha = 0.12f) else Color(0xFF0F172A).copy(alpha = 0.055f)
    }
    val isOnline = !isGroup && !isSelfChat && otherProfile?.isCurrentlyOnline() == true
    val avatarOuterBorderColor = when {
        unreadCount > 0L && !isMuted -> tokens.accentCyan.copy(alpha = 0.72f)
        isOnline -> tokens.successGreen.copy(alpha = 0.55f)
        else -> Color.Transparent
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.5.dp)
            .clip(cardShape)
            .background(cardBg)
            .border(width = 0.75.dp, color = cardBorderColor, shape = cardShape)
            .combinedClickable(
                onClick = {
                    haptics.lightTap()
                    onClick()
                },
                onLongClick = {
                    haptics.impactMedium()
                    onLongClick()
                }
            )
            .testTag("conversation_card_$convId")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.BottomEnd,
                modifier = Modifier.sharedChatAvatar(convId)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = if (avatarOuterBorderColor != Color.Transparent) {
                        Modifier
                            .size(58.dp)
                            .border(1.75.dp, avatarOuterBorderColor, CircleShape)
                            .padding(2.5.dp)
                    } else {
                        Modifier.size(54.dp)
                    }
                ) {
                    UserAvatar(
                        name = title,
                        photoUrl = avatarUrl,
                        size = if (avatarOuterBorderColor != Color.Transparent) 52.dp else 54.dp,
                        isGroup = isGroup,
                        isSavedMessages = isSelfChat,
                        showPresence = false,
                        showGlassRing = true
                    )
                }

                if (isOfficialBot) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(cardBg)
                            .padding(1.5.dp)
                            .clip(CircleShape)
                            .background(tokens.accentBlue),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Official bot",
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                } else if (isOnline) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(cardBg)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(tokens.successGreen)
                    )
                }
            }

            Spacer(modifier = Modifier.width(13.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        if (isGroup) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = tokens.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                        }

                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                            fontWeight = if (unreadCount > 0L) FontWeight.Bold else FontWeight.SemiBold,
                            color = tokens.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.sharedChatTitle(convId)
                        )

                        if (isOfficialBot) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(tokens.accentBlue.copy(alpha = 0.16f))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "OFFICIAL",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.accentCyan
                                )
                            }
                        }

                        if (isMuted) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Icon(
                                imageVector = Icons.Rounded.NotificationsOff,
                                contentDescription = "Muted",
                                tint = tokens.textSecondary.copy(alpha = 0.72f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isOutgoing && resolvedTypingText == null) {
                            Icon(
                                imageVector = if (isReadByOther) Icons.Rounded.DoneAll else Icons.Rounded.Done,
                                contentDescription = if (isReadByOther) "Read" else "Sent",
                                tint = if (isReadByOther) accentPrimary else tokens.textSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        if (timeText.isNotBlank()) {
                            Text(
                                text = timeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                fontWeight = if (unreadCount > 0L && !isMuted) FontWeight.Bold else FontWeight.Medium,
                                color = if (unreadCount > 0L && !isMuted) accentPrimary else tokens.textSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (resolvedTypingText != null) {
                            TypingWaveDots(
                                dotColor = accentPrimary,
                                dotSize = 4.5.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = resolvedTypingText,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = accentPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (draftText.isNotBlank()) {
                            val draftAnnotated = remember(draftText, tokens.errorRed, tokens.textSecondary) {
                                buildAnnotatedString {
                                    withStyle(
                                        SpanStyle(
                                            color = tokens.errorRed,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    ) {
                                        append("Draft: ")
                                    }
                                    withStyle(
                                        SpanStyle(
                                            color = tokens.textSecondary,
                                            fontWeight = FontWeight.Normal
                                        )
                                    ) {
                                        append(draftText.trim())
                                    }
                                }
                            }
                            Text(
                                text = draftAnnotated,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            if (isImagePreview || isPollPreview || isVoicePreview || isEncryptedPlaceholderPreview) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(accentPrimary.copy(alpha = if (tokens.isDark) 0.16f else 0.12f))
                                ) {
                                    Icon(
                                        imageVector = when {
                                            isImagePreview -> Icons.Rounded.PhotoCamera
                                            isVoicePreview -> Icons.Rounded.Mic
                                            isPollPreview -> Icons.Rounded.Poll
                                            else -> Icons.Rounded.Lock
                                        },
                                        contentDescription = null,
                                        tint = accentPrimary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                            }

                            val senderPrefix = when {
                                isOutgoing && cleanLastMsgText.isNotBlank() -> "You: "
                                isGroup && lastSenderName.isNotBlank() && cleanLastMsgText.isNotBlank() ->
                                    "${lastSenderName.substringBefore(" ")}: "
                                else -> ""
                            }
                            val senderPrefixColor = tokens.textPrimary.copy(alpha = 0.88f)
                            val formattedPreview = remember(senderPrefix, previewText, senderPrefixColor) {
                                buildAnnotatedString {
                                    if (senderPrefix.isNotEmpty()) {
                                        withStyle(
                                            SpanStyle(
                                                color = senderPrefixColor,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        ) {
                                            append(senderPrefix)
                                        }
                                    }
                                    append(previewText)
                                }
                            }

                            Text(
                                text = formattedPreview,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                                fontWeight = if (unreadCount > 0L) FontWeight.Medium else FontWeight.Normal,
                                color = if (unreadCount > 0L) tokens.textPrimary else tokens.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    if (unreadCount > 0L) {
                        val badgeBrush = if (isMuted) {
                            Brush.horizontalGradient(
                                listOf(
                                    tokens.textSecondary.copy(alpha = 0.42f),
                                    tokens.textSecondary.copy(alpha = 0.32f)
                                )
                            )
                        } else {
                            Brush.horizontalGradient(
                                listOf(tokens.outgoingBubbleTop, tokens.accentCyan)
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 22.dp, minHeight = 20.dp)
                                .clip(CircleShape)
                                .background(badgeBrush)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (unreadCount > 99L) "99+" else unreadCount.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else if (isPinned) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(tokens.accentBlue.copy(alpha = if (tokens.isDark) 0.14f else 0.10f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = "Pinned",
                                tint = tokens.accentCyan,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TelegramConversationRow(
    conversation: Conversation,
    currentUserId: String,
    otherProfile: UserProfile?,
    isSelected: Boolean,
    showBottomDivider: Boolean = true,
    typingText: String? = null,
    draftText: String = "",
    previewOverride: String? = null,
    blockedUserIds: Set<String> = emptySet(),
    peopleNames: Map<String, String> = emptyMap(),
    onClick: () -> Unit,
    onLongClick: () -> Unit = {}
) = UniversConversationRow(
    conversation = conversation,
    currentUserId = currentUserId,
    otherProfile = otherProfile,
    isSelected = isSelected,
    showBottomDivider = showBottomDivider,
    typingText = typingText,
    draftText = draftText,
    previewOverride = previewOverride,
    blockedUserIds = blockedUserIds,
    peopleNames = peopleNames,
    onClick = onClick,
    onLongClick = onLongClick
)

/**
 * Conversation row with rubber-banded left swipe revealing Pin, Mute, and Delete/Leave actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeToDeleteConversationItem(
    conversation: Conversation,
    currentUserId: String,
    otherProfile: UserProfile?,
    isSelected: Boolean,
    isPendingDelete: Boolean,
    showBottomDivider: Boolean = true,
    typingText: String? = null,
    draftText: String = "",
    previewOverride: String? = null,
    blockedUserIds: Set<String> = emptySet(),
    peopleNames: Map<String, String> = emptyMap(),
    onOpen: () -> Unit,
    onLongPress: () -> Unit = {},
    onTogglePin: () -> Unit = {},
    onToggleMute: () -> Unit = {},
    onDeleteOrLeave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = com.example.ui.components.rememberMotionHaptics()
    val tokens = LocalGlassTokens.current
    val reduceMotion = com.example.ui.components.useReduceMotion()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val isLeaveGroup = conversation.type == Conversation.TYPE_GROUP
    val isPinned = conversation.isPinnedBy(currentUserId)
    val isMuted = conversation.isMutedBy(currentUserId)
    val actionWidthDp = 72.dp
    val maxOpenPx = with(density) { (actionWidthDp * 3).toPx() }
    val slopPx = with(density) { 12.dp.toPx() }
    val offsetX = remember(conversation.id) { Animatable(0f) }
    var isDraggingRow by remember(conversation.id) { mutableStateOf(false) }
    var activeDragX by remember(conversation.id) { mutableFloatStateOf(0f) }

    LaunchedEffect(isPendingDelete) {
        if (!isPendingDelete && offsetX.value < -1f) {
            offsetX.animateTo(0f, animationSpec = if (reduceMotion) Motion.fadeTween() else Motion.Card)
        }
    }

    val closeActions: () -> Unit = {
        scope.launch {
            isDraggingRow = false
            if (reduceMotion) offsetX.snapTo(0f)
            else offsetX.animateTo(0f, animationSpec = Motion.Card)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("swipe_conversation_${conversation.id}")
    ) {
        // Revealed rounded action buttons behind the floating card
        Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp, top = 3.5.dp, bottom = 3.5.dp)
                .fillMaxHeight()
                .width(actionWidthDp * 3)
                .clip(RoundedCornerShape(20.dp))
                .graphicsLayer {
                    val currentX = if (isDraggingRow) activeDragX else offsetX.value
                    val revealed = (-currentX).coerceAtLeast(0f)
                    alpha = (revealed / (maxOpenPx * 0.2f)).coerceIn(0f, 1f)
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Pin / Unpin
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(tokens.accentBlue)
                    .clickable {
                        haptics.tick()
                        onTogglePin()
                        closeActions()
                    }
                    .testTag("swipe_pin_${conversation.id}")
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = if (isPinned) "Unpin" else "Pin",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isPinned) "Unpin" else "Pin",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
            }
            // Mute / Unmute
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(Color(0xFFFF9500))
                    .clickable {
                        haptics.tick()
                        onToggleMute()
                        closeActions()
                    }
                    .testTag("swipe_mute_${conversation.id}")
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = if (isMuted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                        contentDescription = if (isMuted) "Unmute" else "Mute",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isMuted) "Unmute" else "Mute",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
            }
            // Delete / Leave
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(IosRed)
                    .clickable {
                        haptics.tick()
                        closeActions()
                        onDeleteOrLeave()
                    }
                    .testTag("swipe_delete_${conversation.id}")
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = if (isLeaveGroup) Icons.AutoMirrored.Rounded.ExitToApp else Icons.Rounded.DeleteOutline,
                        contentDescription = if (isLeaveGroup) "Leave group" else "Delete chat",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isLeaveGroup) "Leave" else "Delete",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
            }
        }

        // Foreground row tracking finger with rubber-band resistance past maxOpenPx
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(tokens.canvasBase)
                .graphicsLayer {
                    translationX = if (isDraggingRow) activeDragX else offsetX.value
                }
                .pointerInput(conversation.id, maxOpenPx, reduceMotion) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startOffset = offsetX.value
                        activeDragX = startOffset
                        var totalDx = 0f
                        var totalDy = 0f
                        var dragging = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val delta = change.positionChange()
                            totalDx += delta.x
                            totalDy += delta.y
                            if (!dragging) {
                                if (abs(totalDy) > slopPx) break
                                if (abs(totalDx) > slopPx) {
                                    // Only drag left from closed, or either way from open
                                    if (startOffset < -1f || totalDx < 0f) {
                                        dragging = true
                                        isDraggingRow = true
                                    } else {
                                        break
                                    }
                                }
                            }
                            if (dragging) {
                                change.consume()
                                val raw = startOffset + totalDx
                                val damped = when {
                                    raw > 0f -> Motion.rubberband(raw, dimension = 120f)
                                    raw < -maxOpenPx -> -maxOpenPx + Motion.rubberband(raw + maxOpenPx, dimension = 180f)
                                    else -> raw
                                }
                                activeDragX = damped
                            }
                        }

                        if (dragging) {
                            val endX = activeDragX
                            val shouldOpen = endX < -(maxOpenPx * 0.42f)
                            val target = if (shouldOpen) -maxOpenPx else 0f
                            scope.launch {
                                offsetX.snapTo(endX)
                                isDraggingRow = false
                                if (reduceMotion) offsetX.snapTo(target)
                                else offsetX.animateTo(target, animationSpec = Motion.Card)
                            }
                        }
                    }
                }
        ) {
            TelegramConversationRow(
                conversation = conversation,
                currentUserId = currentUserId,
                otherProfile = otherProfile,
                isSelected = isSelected,
                showBottomDivider = showBottomDivider,
                typingText = typingText,
                draftText = draftText,
                previewOverride = previewOverride,
                blockedUserIds = blockedUserIds,
                peopleNames = peopleNames,
                onClick = {
                    if (offsetX.value < -8f) closeActions() else onOpen()
                },
                onLongClick = {
                    if (offsetX.value < -8f) closeActions() else onLongPress()
                }
            )
        }
    }
}

/**
 * Floating Liquid Glass Empty State card.
 */
@Composable
fun EmptyChatsView(
    isFiltered: Boolean,
    onStartDirect: () -> Unit,
    onCreateGroup: () -> Unit
) {
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 24.dp),
        shape = RoundedCornerShape(28.dp),
        blurRadius = 18.dp,
        shadowElevation = 12.dp,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 32.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            GlassSurface(
                modifier = Modifier
                    .size(78.dp)
                    .cinematicBreathing(minScale = 0.96f, maxScale = 1.04f),
                shape = CircleShape,
                highlighted = true,
                highlightColor = tokens.accentCyan,
                enableBlur = false,
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isFiltered) Icons.Rounded.PhotoCamera else Icons.AutoMirrored.Rounded.Send,
                    contentDescription = null,
                    tint = tokens.accentCyan,
                    modifier = Modifier.size(32.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = if (isFiltered) "No matching chats" else "No Conversations Yet",
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                fontWeight = FontWeight.Bold,
                color = tokens.textPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = if (isFiltered) {
                    "Check your search term or switch folders to see other conversations."
                } else {
                    "Start messaging your contacts or create a group to chat, share photos, and place calls."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp
            )

            if (!isFiltered) {
                Spacer(modifier = Modifier.height(24.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    GlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        tintColor = tokens.accentBlue,
                        tintAlpha = 1f,
                        highlighted = false,
                        borderWidth = 0.dp,
                        enableBlur = false,
                        pressScale = 0.96f,
                        contentAlignment = Alignment.Center,
                        onClick = {
                            haptics.lightTap()
                            onStartDirect()
                        },
                        modifier = Modifier
                            .fillMaxWidth(0.84f)
                            .height(48.dp)
                    ) {
                        Text(
                            text = "Start Direct Chat",
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }

                    GlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        enableBlur = false,
                        pressScale = 0.96f,
                        contentAlignment = Alignment.Center,
                        onClick = {
                            haptics.lightTap()
                            onCreateGroup()
                        },
                        modifier = Modifier
                            .fillMaxWidth(0.84f)
                            .height(48.dp)
                    ) {
                        Text(
                            text = "Create Group",
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.textPrimary
                        )
                    }
                }
            }
        }
    }
}

