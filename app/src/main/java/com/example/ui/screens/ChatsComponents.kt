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
import androidx.compose.material.icons.rounded.Mic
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
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(
            items = ChatFilter.entries,
            key = { it.name },
            contentType = { "filter_tab" }
        ) { filter ->
            val isSelected = filter == selectedFilter
            val label = when (filter) {
                ChatFilter.ALL -> "All"
                ChatFilter.DIRECT -> "Direct"
                ChatFilter.GROUPS -> "Groups"
                ChatFilter.UNREAD -> "Unread"
            }
            val count = tabCounts[filter] ?: if (filter == ChatFilter.UNREAD) unreadConvCount else null

            val chipBg by animateColorAsState(
                targetValue = when {
                    isSelected -> tokens.accentBlue
                    tokens.isDark -> Color(0xFF171C26)
                    else -> Color(0xFFEDF1F8)
                },
                animationSpec = Motion.fastTween(),
                label = "tab_chip_bg"
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) Color.White else tokens.textSecondary,
                animationSpec = Motion.fastTween(),
                label = "tab_text_color"
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(chipBg)
                    .then(
                        if (!isSelected) {
                            Modifier.border(0.6.dp, tokens.borderMid, CircleShape)
                        } else {
                            Modifier
                        }
                    )
                    .clickable {
                        haptics.selectionTick()
                        onSelectFilter(filter)
                    }
                    .padding(horizontal = 14.dp)
                    .testTag("filter_chip_${filter.name.lowercase()}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = textColor
                    )

                    if (count != null && count > 0) {
                        val badgeBg = when {
                            isSelected -> Color.White.copy(alpha = 0.24f)
                            filter == ChatFilter.UNREAD -> tokens.accentBlue
                            tokens.isDark -> Color.White.copy(alpha = 0.10f)
                            else -> Color(0xFF0F172A).copy(alpha = 0.08f)
                        }
                        val badgeTextColor = when {
                            isSelected -> Color.White
                            filter == ChatFilter.UNREAD -> Color.White
                            else -> tokens.textPrimary
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                                .clip(CircleShape)
                                .background(badgeBg)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = if (count > 99) "99+" else count.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                fontWeight = FontWeight.Bold,
                                color = badgeTextColor
                            )
                        }
                    }
                }
            }
        }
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
                            size = 50.dp,
                            showPresence = false,
                            showGlassRing = false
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
        HorizontalDivider(
            thickness = 0.55.dp,
            color = tokens.borderMid
        )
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
    val lastMsgText = conversation.lastMessageText.orEmpty()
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

    val previewText = when {
        lastMsgText.isBlank() -> when {
            isOfficialBot -> "Official service notifications & OTP verification"
            isGroup -> "Group conversation created"
            isSelfChat -> "Personal cloud storage & media"
            else -> "Tap to send a message"
        }
        else -> lastMsgText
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

    val rowBg = when {
        isSelected -> tokens.accentBlue.copy(alpha = if (tokens.isDark) 0.14f else 0.08f)
        isPinned -> tokens.textPrimary.copy(alpha = 0.025f)
        else -> Color.Transparent
    }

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
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.BottomEnd,
                modifier = Modifier.sharedChatAvatar(convId)
            ) {
                UserAvatar(
                    name = title,
                    photoUrl = avatarUrl,
                    size = 52.dp,
                    isGroup = isGroup,
                    isSavedMessages = isSelfChat,
                    showPresence = false,
                    showGlassRing = false
                )

                if (isOfficialBot) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(tokens.canvasBase)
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
                } else if (!isGroup && !isSelfChat && otherProfile?.isCurrentlyOnline() == true) {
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

                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                            fontWeight = if (unreadCount > 0L && !isMuted) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (unreadCount > 0L && !isMuted) accentPrimary else tokens.textSecondary
                        )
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
                        } else {
                            if (isImagePreview || isPollPreview || isVoicePreview) {
                                Icon(
                                    imageVector = when {
                                        isImagePreview -> Icons.Rounded.PhotoCamera
                                        isVoicePreview -> Icons.Rounded.Mic
                                        else -> Icons.Rounded.Poll
                                    },
                                    contentDescription = null,
                                    tint = accentPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                            }

                            val senderPrefix = when {
                                isOutgoing && lastMsgText.isNotBlank() -> "You: "
                                isGroup && lastSenderName.isNotBlank() && lastMsgText.isNotBlank() ->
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
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 22.dp, minHeight = 20.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isMuted) {
                                        tokens.textSecondary.copy(alpha = 0.35f)
                                    } else {
                                        tokens.accentBlue
                                    }
                                )
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = if (unreadCount > 99L) "99+" else unreadCount.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else if (isPinned) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Pinned",
                            tint = tokens.textSecondary.copy(alpha = 0.72f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        if (showBottomDivider) {
            HorizontalDivider(
                thickness = 0.55.dp,
                color = tokens.borderMid.copy(alpha = 0.7f),
                modifier = Modifier.padding(start = 81.dp, end = 16.dp)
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
    blockedUserIds = blockedUserIds,
    peopleNames = peopleNames,
    onClick = onClick,
    onLongClick = onLongClick
)

/**
 * Swipe to delete item with matching 26dp liquid glass geometry and tactile haptics.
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
    blockedUserIds: Set<String> = emptySet(),
    peopleNames: Map<String, String> = emptyMap(),
    onOpen: () -> Unit,
    onLongPress: () -> Unit = {},
    onDeleteOrLeave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberIosHaptics()
    val isLeaveGroup = conversation.type == Conversation.TYPE_GROUP
    var deleteTriggered by remember(conversation.id) { mutableStateOf(false) }

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            isLeaveGroup && value == SwipeToDismissBoxValue.EndToStart
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.45f }
    )

    LaunchedEffect(dismissState.targetValue) {
        if (isLeaveGroup &&
            dismissState.targetValue == SwipeToDismissBoxValue.EndToStart &&
            dismissState.currentValue == SwipeToDismissBoxValue.Settled
        ) {
            haptics.selectionTick()
        }
    }

    LaunchedEffect(dismissState.currentValue) {
        if (isLeaveGroup && dismissState.currentValue == SwipeToDismissBoxValue.EndToStart && !deleteTriggered) {
            deleteTriggered = true
            haptics.impactMedium()
            onDeleteOrLeave()
        }
    }

    LaunchedEffect(isPendingDelete) {
        if (!isPendingDelete && deleteTriggered) {
            deleteTriggered = false
            dismissState.snapTo(SwipeToDismissBoxValue.Settled)
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = isLeaveGroup,
        modifier = modifier.testTag("swipe_conversation_${conversation.id}"),
        backgroundContent = {
            if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                val isTriggered = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
                val iconScaleState = animateFloatAsState(
                    targetValue = if (isTriggered) 1.12f else 0.92f,
                    animationSpec = UniversMotion.SnappyFloatSpring,
                    label = "swipe_delete_icon_scale"
                )
                val bgAlphaState = animateFloatAsState(
                    targetValue = if (isTriggered) 0.96f else 0.78f,
                    animationSpec = tween(160, easing = UniversMotion.FluidOutEasing),
                    label = "swipe_delete_bg_alpha"
                )
                val gradient = remember {
                    Brush.horizontalGradient(
                        colors = listOf(IosRed.copy(alpha = 0.85f), IosRed)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = bgAlphaState.value }
                        .background(IosRed)
                        .padding(horizontal = 22.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.graphicsLayer {
                            val s = iconScaleState.value
                            scaleX = s
                            scaleY = s
                        }
                    ) {
                        Text(
                            text = if (isLeaveGroup) "Leave" else "Delete",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Icon(
                            imageVector = if (isLeaveGroup) Icons.AutoMirrored.Rounded.ExitToApp else Icons.Rounded.DeleteOutline,
                            contentDescription = if (isLeaveGroup) "Leave group" else "Delete chat",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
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
            blockedUserIds = blockedUserIds,
            peopleNames = peopleNames,
            onClick = onOpen,
            onLongClick = onLongPress
        )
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

