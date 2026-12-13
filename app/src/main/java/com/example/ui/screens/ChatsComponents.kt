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

            val textColor by animateColorAsState(
                targetValue = if (isSelected) Color.White else tokens.textSecondary,
                animationSpec = Motion.fastTween(),
                label = "tab_text_color"
            )

            GlassSurface(
                shape = CircleShape,
                tintColor = if (isSelected) tokens.accentBlue else null,
                tintAlpha = if (isSelected) (if (tokens.isDark) 0.34f else 0.78f) else (if (tokens.isDark) 0.08f else 0.36f),
                highlighted = isSelected,
                highlightColor = if (isSelected) tokens.accentCyan else null,
                borderWidth = if (isSelected) 1.25.dp else 0.9.dp,
                shadowElevation = if (isSelected) 6.dp else 2.dp,
                enableBlur = false,
                pressScale = 0.95f,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
                onClick = {
                    haptics.selectionTick()
                    onSelectFilter(filter)
                },
                modifier = Modifier
                    .defaultMinSize(minHeight = 36.dp)
                    .testTag("filter_chip_${filter.name.lowercase()}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = textColor
                    )

                    if (count != null && count > 0) {
                        val badgeBg = when {
                            isSelected -> Color.White.copy(alpha = 0.26f)
                            filter == ChatFilter.UNREAD -> tokens.accentBlue
                            else -> Color.White.copy(alpha = if (tokens.isDark) 0.14f else 0.48f)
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

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        shape = RoundedCornerShape(26.dp),
        blurRadius = 16.dp,
        shadowElevation = 8.dp,
        contentPadding = PaddingValues(vertical = 6.dp)
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onNewChatClick != null) {
                item(key = "new_contact_shortcut") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .bouncyPressScale(0.94f)
                            .width(58.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                haptics.lightTap()
                                onNewChatClick()
                            }
                            .padding(vertical = 2.dp)
                    ) {
                        GlassSurface(
                            modifier = Modifier.size(52.dp),
                            shape = CircleShape,
                            highlighted = true,
                            highlightColor = tokens.accentCyan,
                            enableBlur = false,
                            shadowElevation = 4.dp,
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "New chat",
                                tint = tokens.accentCyan,
                                modifier = Modifier.size(24.dp)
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
                key = { idx, person -> person.userId?.takeIf(String::isNotBlank) ?: "story_$idx" }
            ) { _, person ->
                val isPersonOnline = person.isCurrentlyOnline()
                val personDisplayName = person.displayName.orEmpty().ifBlank { "User" }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .bouncyPressScale(0.94f)
                        .width(58.dp)
                        .clip(RoundedCornerShape(16.dp))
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
                                    .background(Color.Black)
                                    .padding(2.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF22C55E))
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
    @Suppress("UNUSED_PARAMETER") showBottomDivider: Boolean = true,
    typingText: String? = null,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {}
) {
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current
    val reduceMotion = LocalReduceMotion.current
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
        isGroup || isSelfChat || isOfficialBot -> null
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
            val lastReadTime = conversation.lastReadAt?.get(otherId)?.toDate()?.time ?: 0L
            val lastMsgTime = conversation.lastMessageAt?.toDate()?.time ?: 0L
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

    // Bounce pop animatable whenever unreadCount increases
    val badgeBounce = remember { Animatable(1f) }
    var previousUnread by remember(convId) { mutableLongStateOf(unreadCount) }
    LaunchedEffect(unreadCount) {
        if (unreadCount > previousUnread && unreadCount > 0L && !reduceMotion) {
            badgeBounce.snapTo(0.6f)
            badgeBounce.animateTo(1f, animationSpec = Motion.bouncySpring())
        }
        previousUnread = unreadCount
    }

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 5.dp)
            .testTag("conversation_card_$convId"),
        shape = RoundedCornerShape(26.dp),
        blurRadius = 16.dp,
        tintColor = when {
            isSelected -> tokens.accentBlue
            isPinned -> Color.White
            else -> null
        },
        tintAlpha = when {
            isSelected -> if (tokens.isDark) 0.20f else 0.62f
            isPinned -> if (tokens.isDark) 0.12f else 0.52f
            else -> null
        },
        highlighted = isSelected,
        highlightColor = if (isSelected) Color.White else null,
        borderWidth = if (isSelected) 1.3.dp else 1.dp,
        shadowElevation = if (isSelected) 12.dp else 8.dp,
        pressScale = 0.97f,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        onClick = {
            haptics.lightTap()
            onClick()
        },
        onLongClick = {
            haptics.impactMedium()
            onLongClick()
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Avatar with glass ring & presence dot
            Box(
                contentAlignment = Alignment.BottomEnd,
                modifier = Modifier.sharedChatAvatar(convId)
            ) {
                UserAvatar(
                    name = title,
                    photoUrl = avatarUrl,
                    size = 54.dp,
                    isGroup = isGroup,
                    isSavedMessages = isSelfChat,
                    showPresence = false,
                    showGlassRing = true
                )

                if (isOfficialBot) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(Color.Black)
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
                            .background(Color.Black)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF22C55E))
                    )
                }
            }

            Spacer(modifier = Modifier.width(13.dp))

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
                            Spacer(modifier = Modifier.width(5.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(tokens.accentCyan.copy(alpha = 0.22f))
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
                        if (isOutgoing && typingText == null) {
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
                            fontWeight = if (unreadCount > 0L && !isMuted) FontWeight.Bold else FontWeight.Normal,
                            color = if (unreadCount > 0L && !isMuted) {
                                accentPrimary
                            } else {
                                tokens.textSecondary
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Bottom row: Preview message / typing wave + Bouncy Unread badge / Pinned icon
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
                                isOutgoing && lastMsgText.isNotBlank() -> "You: "
                                isGroup && lastSenderName.isNotBlank() && lastMsgText.isNotBlank() ->
                                    "${lastSenderName.substringBefore(" ")}: "
                                else -> ""
                            }
                            val senderPrefixColor = tokens.textPrimary.copy(alpha = 0.90f)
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

                    // Bouncy Unread badge or Pinned icon
                    AnimatedVisibility(
                        visible = unreadCount > 0L,
                        enter = scaleIn(animationSpec = Motion.bouncySpring()) + fadeIn(Motion.fastTween()),
                        exit = scaleOut(animationSpec = Motion.fastTween()) + fadeOut(Motion.fastTween())
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .graphicsLayer {
                                    scaleX = badgeBounce.value
                                    scaleY = badgeBounce.value
                                }
                                .defaultMinSize(minWidth = 24.dp, minHeight = 22.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isMuted) {
                                        Color.White.copy(alpha = if (tokens.isDark) 0.16f else 0.35f)
                                    } else {
                                        tokens.accentBlue
                                    }
                                )
                                .border(
                                    width = 0.8.dp,
                                    color = Color.White.copy(alpha = 0.45f),
                                    shape = CircleShape
                                )
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            AnimatedContent(
                                targetState = unreadCount,
                                transitionSpec = {
                                    (slideInVertically { -it / 2 } + fadeIn(Motion.fastTween()))
                                        .togetherWith(slideOutVertically { it / 2 } + fadeOut(Motion.fastTween()))
                                },
                                label = "unread_count_roll"
                            ) { countValue ->
                                Text(
                                    text = if (countValue > 99L) "99+" else countValue.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    if (unreadCount == 0L && isPinned) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = if (tokens.isDark) 0.10f else 0.36f))
                                .border(0.75.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = "Pinned",
                                tint = tokens.textSecondary,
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
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                        .clip(RoundedCornerShape(26.dp))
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
                        shape = CircleShape,
                        tintColor = tokens.accentBlue,
                        tintAlpha = if (tokens.isDark) 0.34f else 0.78f,
                        highlighted = true,
                        highlightColor = tokens.accentCyan,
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
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    GlassSurface(
                        shape = CircleShape,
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

