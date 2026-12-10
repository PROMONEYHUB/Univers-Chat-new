package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.Conversation
import com.example.data.model.Message
import com.example.data.model.UserProfile
import com.example.data.repository.MessagingRepository
import com.example.ui.components.UniversMotion
import com.example.ui.components.UserAvatar
import com.example.ui.components.bouncyPressScale
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.rememberIosHaptics
import com.example.ui.components.sharedChatAvatar
import com.example.ui.components.sharedChatTitle
import com.example.ui.theme.IosRed
import com.example.ui.theme.LocalIsTelegramDark
import com.example.ui.theme.LocalUniversAccent
import com.example.ui.viewmodel.ChatFilter

/**
 * Editorial, high-precision Folder Tabs Bar with animated capsule indicators and tab counts.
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
    val isDark = LocalIsTelegramDark.current

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(ChatFilter.entries, key = { it.name }) { filter ->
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
                    isSelected -> MaterialTheme.colorScheme.onBackground
                    isDark -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.70f)
                },
                animationSpec = tween(180, easing = UniversMotion.FluidOutEasing),
                label = "tab_bg_color"
            )
            val textColor by animateColorAsState(
                targetValue = when {
                    isSelected -> MaterialTheme.colorScheme.background
                    isDark -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = tween(180, easing = UniversMotion.FluidOutEasing),
                label = "tab_text_color"
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .bouncyPressScale(0.96f)
                    .defaultMinSize(minHeight = 36.dp)
                    .clip(CircleShape)
                    .background(chipBg)
                    .clickable {
                        haptics.selectionTick()
                        onSelectFilter(filter)
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .testTag("filter_chip_${filter.name.lowercase()}")
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = textColor
                )

                if (count != null && count > 0) {
                    val badgeBg = when {
                        isSelected -> MaterialTheme.colorScheme.primary
                        filter == ChatFilter.UNREAD -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    }
                    val badgeTextColor = when {
                        isSelected -> Color.White
                        filter == ChatFilter.UNREAD -> Color.White
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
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

@Composable
fun TelegramFolderTabsBar(
    selectedFilter: ChatFilter,
    unreadConvCount: Int,
    onSelectFilter: (ChatFilter) -> Unit,
    modifier: Modifier = Modifier,
    tabCounts: Map<ChatFilter, Int> = emptyMap()
) = UniversFolderTabsBar(selectedFilter, unreadConvCount, onSelectFilter, modifier, tabCounts)

/**
 * Lively "Active Now" contacts strip allowing instant one-tap messaging.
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
    val isDark = LocalIsTelegramDark.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Optional "+ New" contact trigger
            if (onNewChatClick != null) {
                item(key = "new_contact_shortcut") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .bouncyPressScale(0.93f)
                            .width(58.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                haptics.lightTap()
                                onNewChatClick()
                            }
                            .padding(vertical = 2.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.6f else 0.85f))
                                .border(
                                    width = 1.2.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                    shape = CircleShape
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "New chat",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = "New",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            items(people, key = { it.userId }) { person ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .bouncyPressScale(0.94f)
                        .width(58.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            haptics.lightTap()
                            onPersonClick(person)
                        }
                        .padding(vertical = 2.dp)
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        UserAvatar(
                            name = person.displayName,
                            photoUrl = person.photoUrl,
                            size = 50.dp,
                            showPresence = false,
                            showStoryRing = false
                        )
                        val isPersonOnline = person.isCurrentlyOnline()
                        if (isPersonOnline) {
                            Box(
                                modifier = Modifier
                                    .size(13.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.background)
                                    .padding(2.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF22C55E))
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    val isPersonOnline = person.isCurrentlyOnline()
                    Text(
                        text = person.displayName.substringBefore(" ").ifBlank { "User" },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        fontWeight = if (isPersonOnline) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isPersonOnline) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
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
 * Modern Inset Conversation Card with distinct pinned state, read receipts,
 * typing wave indicator, media pills, and official bot badges.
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
    onClick: () -> Unit,
    onLongClick: () -> Unit = {}
) {
    val haptics = rememberIosHaptics()
    val isDark = LocalIsTelegramDark.current
    val accent = LocalUniversAccent.current
    val accentPrimary = accent.primary(isDark)

    val isGroup = conversation.type == Conversation.TYPE_GROUP
    val isSelfChat = !isGroup && conversation.participantIds.distinct().size <= 1
    val otherId = conversation.otherParticipantId(currentUserId)
    val isOfficialBot = conversation.id == MessagingRepository.SYSTEM_AUTH_BOT_ID ||
        otherId == MessagingRepository.SYSTEM_AUTH_BOT_ID ||
        conversation.title.contains("Verification Bot", ignoreCase = true) ||
        conversation.title.contains("System Bot", ignoreCase = true)

    val title = when {
        isOfficialBot -> "Univers Verification Bot"
        isGroup -> conversation.displayTitleFor(currentUserId)
        isSelfChat -> "Saved Messages"
        else -> otherProfile?.displayName?.takeIf { it.isNotBlank() }
            ?: conversation.displayTitleFor(currentUserId)
    }

    val avatarUrl = when {
        isGroup || isSelfChat || isOfficialBot -> null
        otherProfile != null -> otherProfile.photoUrl
        otherId != null -> conversation.participantPhotos[otherId]
        else -> null
    }

    val unreadCount = conversation.unreadCountFor(currentUserId)
    val isPinned = conversation.isPinnedBy(currentUserId)
    val isMuted = conversation.isMutedBy(currentUserId)
    val isOutgoing = conversation.lastMessageSenderId == currentUserId && conversation.lastMessageText.isNotBlank()
    val timestamp = conversation.lastMessageAt ?: conversation.updatedAt ?: conversation.createdAt
    val timeText = remember(timestamp) { formatRelativeTime(timestamp) }

    // Read receipt logic: has the other participant read our outgoing message?
    val isReadByOther = remember(conversation.lastReadAt, conversation.lastMessageAt, otherId) {
        if (otherId == null) false
        else {
            val lastReadTime = conversation.lastReadAt[otherId]?.toDate()?.time ?: 0L
            val lastMsgTime = conversation.lastMessageAt?.toDate()?.time ?: 0L
            lastReadTime >= lastMsgTime && lastMsgTime > 0L
        }
    }

    val isImagePreview = conversation.lastMessageType == Message.TYPE_IMAGE
    val isPollPreview = conversation.lastMessageType == Message.TYPE_POLL
    val isVoicePreview = conversation.lastMessageType == Message.TYPE_AUDIO

    val cardBg by animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.45f else 0.65f)
            isPinned -> if (isDark) Color(0xFF1E2229) else Color(0xFFF1F4F9)
            else -> Color.Transparent
        },
        animationSpec = tween(150),
        label = "conv_card_bg"
    )

    val previewText = when {
        conversation.lastMessageText.isBlank() -> when {
            isOfficialBot -> "Official service notifications & OTP verification"
            isGroup -> "Group conversation created"
            isSelfChat -> "Personal cloud storage & media"
            else -> "Tap to send a message"
        }
        else -> conversation.lastMessageText
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(cardBg)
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
            .testTag("conversation_card_${conversation.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Avatar with presence cutout dot
            Box(
                contentAlignment = Alignment.BottomEnd,
                modifier = Modifier.sharedChatAvatar(conversation.id)
            ) {
                UserAvatar(
                    name = title,
                    photoUrl = avatarUrl,
                    size = 52.dp,
                    isGroup = isGroup,
                    isSavedMessages = isSelfChat,
                    showPresence = false,
                    showStoryRing = false
                )

                if (isOfficialBot) {
                    Box(
                        modifier = Modifier
                            .size(17.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.background)
                            .padding(1.5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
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
                            .background(if (isPinned) cardBg else MaterialTheme.colorScheme.background)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF22C55E))
                    )
                }
            }

            Spacer(modifier = Modifier.width(13.dp))

            // Text columns
            Column(modifier = Modifier.weight(1f)) {
                // Header row: Title + Badges + Time + Read receipts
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
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                        }

                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                            fontWeight = if (unreadCount > 0L) FontWeight.Bold else FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.sharedChatTitle(conversation.id)
                        )

                        if (isOfficialBot) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "OFFICIAL",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (isMuted) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Icon(
                                imageVector = Icons.Rounded.NotificationsOff,
                                contentDescription = "Muted",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Time and Read Status
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isOutgoing && typingText == null) {
                            Icon(
                                imageVector = if (isReadByOther) Icons.Rounded.DoneAll else Icons.Rounded.Done,
                                contentDescription = if (isReadByOther) "Read" else "Sent",
                                tint = if (isReadByOther) accentPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                            fontWeight = if (unreadCount > 0L && !isMuted) FontWeight.Bold else FontWeight.Normal,
                            color = if (unreadCount > 0L && !isMuted) {
                                accentPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Bottom row: Preview message / typing wave + Unread badge / Pinned icon
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (typingText != null) {
                            TypingWaveDots(
                                dotColor = accentPrimary,
                                dotSize = 4.5.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = typingText,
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
                                isOutgoing && conversation.lastMessageText.isNotBlank() -> "You: "
                                isGroup && conversation.lastMessageSenderName.isNotBlank() && conversation.lastMessageText.isNotBlank() ->
                                    "${conversation.lastMessageSenderName.substringBefore(" ")}: "
                                else -> ""
                            }
                            val senderPrefixColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f)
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
                                color = if (unreadCount > 0L) {
                                    MaterialTheme.colorScheme.onBackground
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.80f)
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Right items: Unread badge or Pinned icon
                    when {
                        unreadCount > 0L -> {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 22.dp, minHeight = 20.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isMuted) {
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (unreadCount > 99L) "99+" else unreadCount.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = if (isMuted) MaterialTheme.colorScheme.onSurfaceVariant else Color.White,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        isPinned -> {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = "Pinned",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TelegramConversationRow(
    conversation: Conversation,
    currentUserId: String,
    otherProfile: UserProfile?,
    isSelected: Boolean,
    showBottomDivider: Boolean = true,
    typingText: String? = null,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {}
) = UniversConversationRow(
    conversation = conversation,
    currentUserId = currentUserId,
    otherProfile = otherProfile,
    isSelected = isSelected,
    showBottomDivider = showBottomDivider,
    typingText = typingText,
    onClick = onClick,
    onLongClick = onLongClick
)

/**
 * Swipe to delete item with rounded inset geometry and tactile haptics.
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
    onOpen: () -> Unit,
    onLongPress: () -> Unit = {},
    onDeleteOrLeave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberIosHaptics()
    val isLeaveGroup = conversation.type == Conversation.TYPE_GROUP && conversation.createdBy != currentUserId
    var deleteTriggered by remember(conversation.id) { mutableStateOf(false) }

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            value == SwipeToDismissBoxValue.EndToStart
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.45f }
    )

    LaunchedEffect(dismissState.targetValue) {
        if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart &&
            dismissState.currentValue == SwipeToDismissBoxValue.Settled
        ) {
            haptics.selectionTick()
        }
    }

    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart && !deleteTriggered) {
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
        enableDismissFromEndToStart = true,
        modifier = modifier
            .padding(horizontal = 4.dp)
            .testTag("swipe_conversation_${conversation.id}"),
        backgroundContent = {
            if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                val isTriggered = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
                val iconScaleState = animateFloatAsState(
                    targetValue = if (isTriggered) 1.12f else 0.92f,
                    animationSpec = UniversMotion.SnappyFloatSpring,
                    label = "swipe_delete_icon_scale"
                )
                val bgAlphaState = animateFloatAsState(
                    targetValue = if (isTriggered) 0.98f else 0.82f,
                    animationSpec = tween(160, easing = UniversMotion.FluidOutEasing),
                    label = "swipe_delete_bg_alpha"
                )
                val gradient = remember {
                    Brush.horizontalGradient(
                        colors = listOf(IosRed.copy(alpha = 0.88f), IosRed)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .graphicsLayer { alpha = bgAlphaState.value }
                        .background(gradient)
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
            onClick = onOpen,
            onLongClick = onLongPress
        )
    }
}

/**
 * Editorial Empty State with layered depth, friendly messaging, and quick actions.
 */
@Composable
fun EmptyChatsView(
    isFiltered: Boolean,
    onStartDirect: () -> Unit,
    onCreateGroup: () -> Unit
) {
    val haptics = rememberIosHaptics()
    val isDark = LocalIsTelegramDark.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Multi-layered visual avatar
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.5f else 0.75f))
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    shape = CircleShape
                )
        ) {
            Icon(
                imageVector = if (isFiltered) Icons.Rounded.PhotoCamera else Icons.AutoMirrored.Rounded.Send,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = if (isFiltered) "No matching chats" else "No Conversations Yet",
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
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
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        if (!isFiltered) {
            Spacer(modifier = Modifier.height(28.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        haptics.lightTap()
                        onStartDirect()
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.onBackground,
                        contentColor = MaterialTheme.colorScheme.background
                    ),
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .height(48.dp)
                        .bouncyPressScale(0.96f)
                ) {
                    Text("Start Direct Chat", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        haptics.lightTap()
                        onCreateGroup()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .height(48.dp)
                        .bouncyPressScale(0.96f)
                ) {
                    Text("Create Group", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
