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
import androidx.compose.material.icons.rounded.MarkChatRead
import androidx.compose.material.icons.rounded.MarkChatUnread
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
    tabCounts: Map<ChatFilter, Int> = emptyMap(),
    showAllCounts: Boolean = false
) {
    val haptics = com.example.ui.components.rememberMotionHaptics()
    val tokens = LocalGlassTokens.current
    val reduceMotion = com.example.ui.components.useReduceMotion()
    val density = LocalDensity.current

    val filters = remember {
        listOf(
            ChatFilter.ALL,
            ChatFilter.UNREAD,
            ChatFilter.DIRECT,
            ChatFilter.GROUPS,
            ChatFilter.PINNED,
            ChatFilter.SCHEDULED
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(items = filters, key = { it.name }) { filter ->
                val isSelected = filter == selectedFilter
                val label = filter.label
                val count = when (filter) {
                    ChatFilter.UNREAD -> tabCounts[ChatFilter.UNREAD] ?: unreadConvCount
                    ChatFilter.SCHEDULED -> tabCounts[ChatFilter.SCHEDULED] ?: 0
                    ChatFilter.PINNED -> tabCounts[ChatFilter.PINNED] ?: 0
                    else -> if (showAllCounts) tabCounts[filter] ?: 0 else 0
                }
                val pillBg by animateColorAsState(
                    targetValue = if (isSelected) {
                        tokens.accentBlue
                    } else {
                        when {
                            tokens.isOled -> Color(0xFF0A0A0A)
                            tokens.isDark -> tokens.surfaceElevated
                            else -> Color.White
                        }
                    },
                    animationSpec = if (reduceMotion) Motion.fadeTween() else tween(160),
                    label = "filter_pill_bg_${filter.name}"
                )
                val pillBorder by animateColorAsState(
                    targetValue = if (isSelected) tokens.accentBlue else tokens.borderArchitectural,
                    animationSpec = if (reduceMotion) Motion.fadeTween() else tween(160),
                    label = "filter_pill_border_${filter.name}"
                )
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) tokens.onAccent else tokens.textSecondary,
                    animationSpec = Motion.fadeTween(),
                    label = "tab_text_color_${filter.name}"
                )

                val chipShape = CircleShape
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null
                        ) {
                            if (filter != selectedFilter) {
                                haptics.tick()
                            }
                            onSelectFilter(filter)
                        }
                        .testTag("filter_chip_${filter.name.lowercase()}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .height(34.dp)
                            .clip(chipShape)
                            .background(pillBg)
                            .border(
                                width = 1.dp,
                                color = pillBorder,
                                shape = chipShape
                            )
                            .padding(horizontal = 14.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (count > 0) {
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
                                    text = if (count > 99) "99+" else count.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.5.sp,
                                        lineHeight = 11.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) tokens.onAccent else tokens.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = tokens.borderArchitectural)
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
    val ringColor = tokens.accentBlue

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Pinned",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = tokens.textSecondary,
            modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 2.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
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
                                .size(60.dp)
                                .border(
                                    width = if (unreadCount > 0L) 2.dp else 1.dp,
                                    color = if (unreadCount > 0L) ringColor else tokens.borderMid,
                                    shape = CircleShape
                                )
                                .padding(3.dp)
                        ) {
                            UserAvatar(
                                name = title,
                                photoUrl = photoUrl,
                                size = 54.dp,
                                isGroup = isGroup,
                                isSavedMessages = isSelfChat,
                                showPresence = false,
                                showGlassRing = false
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
                                    .background(tokens.accentBlue)
                                    .border(1.5.dp, tokens.canvasBase, CircleShape)
                                    .padding(horizontal = 4.dp)
                            ) {
                                Text(
                                    text = if (unreadCount > 99L) "99+" else unreadCount.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.5.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.onAccent,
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
            thickness = 1.dp,
            color = tokens.borderArchitectural,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
    }
}

@Composable
fun TelegramFolderTabsBar(
    selectedFilter: ChatFilter,
    unreadConvCount: Int,
    onSelectFilter: (ChatFilter) -> Unit,
    modifier: Modifier = Modifier,
    tabCounts: Map<ChatFilter, Int> = emptyMap(),
    showAllCounts: Boolean = false
) = UniversFolderTabsBar(selectedFilter, unreadConvCount, onSelectFilter, modifier, tabCounts, showAllCounts)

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
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onNewChatClick != null) {
                item(key = "new_contact_shortcut", contentType = "new_shortcut") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(58.dp)
                            .clip(RoundedCornerShape(16.dp))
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
                                .background(tokens.fallbackGlassTop)
                                .border(1.dp, tokens.borderMid, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "New chat",
                                tint = tokens.accentBlue,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "New",
                            style = MaterialTheme.typography.labelSmall,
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
                                    .background(tokens.textPrimary)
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
    val accentPrimary = tokens.accentBlue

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
        isOfficialBot -> "Bubble Verification Bot"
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

    val isUnread = unreadCount > 0L
    val isOnline = !isGroup && !isSelfChat && otherProfile?.isCurrentlyOnline() == true
    val rowBg = if (isSelected) tokens.accentBlue.copy(alpha = if (tokens.isDark) 0.12f else 0.08f) else tokens.canvasBase
    val hasStoryUnreadRing = isUnread && !isMuted

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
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
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.BottomEnd,
                modifier = Modifier.sharedChatAvatar(convId)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = if (hasStoryUnreadRing) {
                        Modifier
                            .size(58.dp)
                            .border(2.dp, tokens.accentBlue, CircleShape)
                            .padding(3.dp)
                    } else {
                        Modifier.size(54.dp)
                    }
                ) {
                    UserAvatar(
                        name = title,
                        photoUrl = avatarUrl,
                        size = if (hasStoryUnreadRing) 52.dp else 54.dp,
                        isGroup = isGroup,
                        isSavedMessages = isSelfChat,
                        showPresence = false,
                        showGlassRing = false
                    )
                }

                if (isOfficialBot) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(rowBg)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(tokens.accentBlue),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Official bot",
                            tint = tokens.onAccent,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                } else if (isOnline) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(rowBg)
                            .padding(2.5.dp)
                            .clip(CircleShape)
                            .background(tokens.textPrimary)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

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
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                            fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
                            color = tokens.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.sharedChatTitle(convId)
                        )

                        if (isPinned) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = "Pinned",
                                tint = tokens.accentBlue,
                                modifier = Modifier.size(13.dp)
                            )
                        }

                        if (isMuted) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Icon(
                                imageVector = Icons.Rounded.NotificationsOff,
                                contentDescription = "Muted",
                                tint = tokens.textSecondary.copy(alpha = 0.7f),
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
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                fontWeight = if (hasStoryUnreadRing) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (hasStoryUnreadRing) accentPrimary else tokens.textSecondary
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
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                                fontWeight = FontWeight.Medium,
                                color = accentPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (draftText.isNotBlank()) {
                            val draftAnnotated = remember(draftText, accentPrimary, tokens.textSecondary) {
                                buildAnnotatedString {
                                    withStyle(
                                        SpanStyle(
                                            color = accentPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    ) {
                                        append("Draft: ")
                                    }
                                    withStyle(SpanStyle(color = tokens.textSecondary)) {
                                        append(draftText.trim())
                                    }
                                }
                            }
                            Text(
                                text = draftAnnotated,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            if (isImagePreview || isPollPreview || isVoicePreview || isEncryptedPlaceholderPreview) {
                                Icon(
                                    imageVector = when {
                                        isImagePreview -> Icons.Rounded.PhotoCamera
                                        isVoicePreview -> Icons.Rounded.Mic
                                        isPollPreview -> Icons.Rounded.Poll
                                        else -> Icons.Rounded.Lock
                                    },
                                    contentDescription = null,
                                    tint = if (isUnread) tokens.textPrimary else tokens.textSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                            }

                            val senderPrefix = when {
                                isOutgoing && cleanLastMsgText.isNotBlank() -> "You: "
                                isGroup && lastSenderName.isNotBlank() && cleanLastMsgText.isNotBlank() ->
                                    "${lastSenderName.substringBefore(" ")}: "
                                else -> ""
                            }
                            val senderPrefixColor = tokens.textPrimary
                            val formattedPreview = remember(senderPrefix, previewText, senderPrefixColor) {
                                buildAnnotatedString {
                                    if (senderPrefix.isNotEmpty()) {
                                        withStyle(
                                            SpanStyle(
                                                color = senderPrefixColor,
                                                fontWeight = FontWeight.Medium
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
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                                fontWeight = if (isUnread) FontWeight.Medium else FontWeight.Normal,
                                color = if (isUnread) tokens.textPrimary else tokens.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (unreadCount > 0L) {
                        Spacer(modifier = Modifier.width(10.dp))
                        val badgeShape = RoundedCornerShape(7.dp)
                        val isPriorityUnread = isPinned && !isMuted
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 24.dp, minHeight = 22.dp)
                                .clip(badgeShape)
                                .background(
                                    when {
                                        isMuted -> androidx.compose.ui.graphics.SolidColor(
                                            tokens.textSecondary.copy(alpha = 0.24f)
                                        )
                                        isPriorityUnread -> Brush.linearGradient(
                                            listOf(tokens.accentBlue, tokens.outgoingBubbleBottom)
                                        )
                                        else -> Brush.linearGradient(
                                            listOf(tokens.accentBlue, tokens.outgoingBubbleBottom)
                                        )
                                    }
                                )
                                .then(
                                    if (isPriorityUnread) {
                                        Modifier.border(1.dp, tokens.borderArchitectural, badgeShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(horizontal = 7.dp)
                        ) {
                            Text(
                                text = if (unreadCount > 99L) "99+" else unreadCount.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = FontWeight.Bold,
                                color = if (isMuted) tokens.textPrimary else tokens.onAccent,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        if (showBottomDivider) {
            HorizontalDivider(
                thickness = 1.dp,
                color = tokens.borderArchitectural.copy(alpha = 0.65f),
                modifier = Modifier.padding(start = 88.dp, end = 20.dp)
            )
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
    onToggleMarkUnread: () -> Unit = {},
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
    val isUnread = conversation.unreadCountFor(currentUserId) > 0L

    val actionPanelWidthPx = with(density) { 148.dp.toPx() }
    val revealThresholdPx = with(density) { 56.dp.toPx() }
    val fullTriggerPx = with(density) { 188.dp.toPx() }
    val slopPx = with(density) { 12.dp.toPx() }
    val offsetX = remember(conversation.id) { Animatable(0f) }
    var isDraggingRow by remember(conversation.id) { mutableStateOf(false) }
    var activeDragX by remember(conversation.id) { mutableFloatStateOf(0f) }
    val springSpec = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.80f, stiffness = 420f)

    val closeDrawer: () -> Unit = {
        scope.launch {
            if (reduceMotion) offsetX.snapTo(0f)
            else offsetX.animateTo(0f, animationSpec = springSpec)
        }
    }

    LaunchedEffect(isPendingDelete) {
        if (!isPendingDelete && offsetX.value != 0f) {
            offsetX.animateTo(0f, animationSpec = if (reduceMotion) Motion.fadeTween() else springSpec)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("swipe_conversation_${conversation.id}")
    ) {
        val currentX = if (isDraggingRow) activeDragX else offsetX.value
        val rightRevealed = currentX > 4f
        val leftRevealed = currentX < -4f

        // Swipe RIGHT drawer: Pin/Unpin + Mark Read/Unread
        if (rightRevealed) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .background(tokens.accentBlue),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(74.dp)
                        .fillMaxHeight()
                        .background(tokens.accentBlue)
                        .clickable {
                            haptics.tick()
                            onTogglePin()
                            closeDrawer()
                        }
                        .testTag("swipe_pin_button")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = if (isPinned) "Unpin chat" else "Pin chat",
                            tint = tokens.onAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isPinned) "Unpin" else "Pin",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.onAccent,
                            maxLines = 1
                        )
                    }
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(74.dp)
                        .fillMaxHeight()
                        .background(Color(0xFF2B2B2B))
                        .clickable {
                            haptics.tick()
                            onToggleMarkUnread()
                            closeDrawer()
                        }
                        .testTag("swipe_read_button")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = if (isUnread) Icons.Rounded.MarkChatRead else Icons.Rounded.MarkChatUnread,
                            contentDescription = if (isUnread) "Mark read" else "Mark unread",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isUnread) "Read" else "Unread",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Swipe LEFT drawer: Mute/Unmute + Delete/Leave
        if (leftRevealed) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .background(IosRed),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(74.dp)
                        .fillMaxHeight()
                        .background(Color(0xFF404040))
                        .clickable {
                            haptics.tick()
                            onToggleMute()
                            closeDrawer()
                        }
                        .testTag("swipe_mute_button")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = if (isMuted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                            contentDescription = if (isMuted) "Unmute chat" else "Mute chat",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isMuted) "Unmute" else "Mute",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(74.dp)
                        .fillMaxHeight()
                        .background(IosRed)
                        .clickable {
                            haptics.tick()
                            onDeleteOrLeave()
                            closeDrawer()
                        }
                        .testTag("swipe_delete_button")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = if (isLeaveGroup) Icons.AutoMirrored.Rounded.ExitToApp else Icons.Rounded.DeleteOutline,
                            contentDescription = if (isLeaveGroup) "Leave group" else "Delete chat",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isLeaveGroup) "Leave" else "Delete",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(tokens.canvasBase)
                .graphicsLayer { translationX = currentX }
                .pointerInput(conversation.id, fullTriggerPx, actionPanelWidthPx, reduceMotion) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startOffset = offsetX.value
                        activeDragX = startOffset
                        var totalDx = 0f
                        var totalDy = 0f
                        var dragging = false
                        var crossedFull = false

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
                                    dragging = true
                                    isDraggingRow = true
                                }
                            }
                            if (dragging) {
                                change.consume()
                                val raw = startOffset + totalDx
                                val damped = if (abs(raw) > fullTriggerPx) {
                                    val signDir = if (raw > 0f) 1f else -1f
                                    signDir * (fullTriggerPx + Motion.rubberband(abs(raw) - fullTriggerPx, 120f))
                                } else raw
                                activeDragX = damped
                                val nowCrossed = abs(damped) >= fullTriggerPx
                                if (nowCrossed && !crossedFull) {
                                    haptics.tick()
                                }
                                crossedFull = nowCrossed
                            }
                        }

                        if (dragging) {
                            val endX = activeDragX
                            scope.launch {
                                offsetX.snapTo(endX)
                                isDraggingRow = false
                                val targetX = when {
                                    endX >= fullTriggerPx -> {
                                        onTogglePin()
                                        0f
                                    }
                                    endX <= -fullTriggerPx -> {
                                        onDeleteOrLeave()
                                        0f
                                    }
                                    endX >= revealThresholdPx -> actionPanelWidthPx
                                    endX <= -revealThresholdPx -> -actionPanelWidthPx
                                    else -> 0f
                                }
                                if (reduceMotion) offsetX.snapTo(targetX)
                                else offsetX.animateTo(targetX, animationSpec = springSpec)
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
                    if (abs(offsetX.value) > 4f) {
                        closeDrawer()
                    } else {
                        onOpen()
                    }
                },
                onLongClick = {
                    if (abs(offsetX.value) > 4f) {
                        closeDrawer()
                    } else {
                        onLongPress()
                    }
                }
            )
        }
    }
}

/**
 * Boxless editorial empty state with custom animated floating bubbles illustration,
 * Instrument Serif headline, and ONE primary coral button.
 */
@Composable
fun EmptyChatsView(
    isFiltered: Boolean,
    onStartDirect: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onCreateGroup: () -> Unit
) {
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        com.example.ui.components.EmptyStateBubblesIllustration(
            size = 176.dp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = if (isFiltered) "Nothing here yet" else "Quiet for now",
            style = MaterialTheme.typography.displaySmall.copy(fontSize = 34.sp),
            color = tokens.textPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = if (isFiltered) {
                "Try a different search or switch tabs to see your other conversations."
            } else {
                "Send a note to someone you care about to get the conversation going."
            },
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
            color = tokens.textSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp
        )

        if (!isFiltered) {
            Spacer(modifier = Modifier.height(28.dp))

            androidx.compose.material3.Button(
                onClick = {
                    haptics.lightTap()
                    onStartDirect()
                },
                shape = CircleShape,
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = tokens.accentBlue,
                    contentColor = tokens.onAccent
                ),
                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("empty_state_start_chat_button")
            ) {
                Text(
                    text = "Start a chat",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

