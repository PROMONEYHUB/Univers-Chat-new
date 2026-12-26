package com.example.ui.screens

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.audio.VoicePlaybackState
import com.example.audio.formatDurationSec
import com.example.audio.formatPlaybackSpeedLabel
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.data.model.LinkPreview
import com.example.data.model.Message
import com.example.data.model.ReactionSummary
import com.example.data.model.UserProfile
import com.example.ui.components.ImageUtils
import com.example.ui.components.LinkUtils
import com.example.ui.components.LocalReduceMotion
import com.example.ui.components.Motion
import com.example.ui.components.PlaybackWaveformVisualizer
import com.example.ui.components.UniversMotion
import com.example.ui.components.UserAvatar
import com.example.ui.components.rememberWaveformHeights
import com.example.ui.components.bouncyPressScale
import com.example.ui.components.formatMessageClock
import com.example.ui.components.rememberIosHaptics
import com.example.ui.profile.ProfileColorPalette
import com.example.ui.theme.*

val QuickReactionEmojis = Message.DEFAULT_TAPBACK_ORDER
val IdleVoicePlaybackState = VoicePlaybackState()

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessageBubble(
    message: Message,
    isOwnMessage: Boolean,
    isGroup: Boolean,
    currentUserId: String,
    isRead: Boolean = false,
    isDelivered: Boolean = false,
    isFirstInCluster: Boolean = true,
    isLastInCluster: Boolean = true,
    onLongPressOrTapActions: () -> Unit,
    onToggleReaction: (String) -> Unit,
    onInspectReactions: (() -> Unit)? = null,
    onVotePoll: (Int) -> Unit,
    onOpenImage: ((Bitmap) -> Unit)? = null,
    onOpenImageUrl: ((String) -> Unit)? = null,
    voicePlaybackState: VoicePlaybackState = IdleVoicePlaybackState,
    voicePlaybackStateFlow: StateFlow<VoicePlaybackState>? = null,
    onToggleVoicePlayback: ((Message) -> Unit)? = null,
    onCycleVoiceSpeed: (() -> Unit)? = null,
    onSeekVoice: ((Message, Float) -> Unit)? = null,
    showLinkPreviews: Boolean = true,
    animateEntrance: Boolean = false,
    senderProfileColorId: String? = null,
    isStarred: Boolean = false,
    onClickReplyPreview: ((String) -> Unit)? = null,
    replyCount: Int = 0,
    onOpenThread: (() -> Unit)? = null,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelect: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsTelegramDark.current
    val tokens = LocalGlassTokens.current
    val reduceMotion = com.example.ui.components.useReduceMotion()

    if (message.type == Message.TYPE_SYSTEM) {
        val systemId = message.id.orEmpty()
        val systemText = message.text.orEmpty()
        if (systemText.isNotBlank()) {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 6.dp)
                    .testTag("system_message_$systemId"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = when {
                        tokens.isOled -> Color(0xFF000000)
                        tokens.isDark -> Color(0xFF121212)
                        else -> Color(0xFFEDEDED)
                    },
                    modifier = if (tokens.isDark && !tokens.isOled) Modifier else Modifier.border(
                        width = if (tokens.isOled) 1.dp else 0.5.dp,
                        color = tokens.borderArchitectural,
                        shape = CircleShape
                    )
                ) {
                    Text(
                        text = systemText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = tokens.textSecondary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }
        return
    }

    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val haptics = rememberIosHaptics()
    val bubbleScope = rememberCoroutineScope()
    var selectedLinkForActions by remember { mutableStateOf<String?>(null) }

    val messageId = message.id.orEmpty()
    val messageText = message.text.orEmpty()
    val messageSenderName = message.senderName.orEmpty().ifBlank { "Member" }
    val isEdited = message.isEdited == true
    val isForwarded = message.isForwarded == true

    var heartBurstTrigger by remember { mutableIntStateOf(0) }
    val enterModifier = if (animateEntrance) {
        val density = LocalDensity.current
        val initialRisePx = with(density) { 20.dp.toPx() }
        val enterScale = remember(messageId) { Animatable(if (!reduceMotion) 0.90f else 1f) }
        val enterAlpha = remember(messageId) { Animatable(0f) }
        val enterTranslationY = remember(messageId) { Animatable(if (!reduceMotion) initialRisePx else 0f) }
        LaunchedEffect(messageId) {
            launch { enterAlpha.animateTo(1f, Motion.fadeTween()) }
            if (!reduceMotion) {
                launch { enterScale.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 400f)) }
                launch { enterTranslationY.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 400f)) }
            }
        }
        Modifier.graphicsLayer {
            alpha = enterAlpha.value
            scaleX = enterScale.value
            scaleY = enterScale.value
            translationY = enterTranslationY.value
            transformOrigin = TransformOrigin(if (isOwnMessage) 1f else 0f, 1f)
        }
    } else {
        Modifier
    }

    val remoteAudioUrl = remember(message.audioUrl, messageText, message.type) {
        resolveVoiceAudioUrl(message)
    }
    val isVoiceMsg = message.type == Message.TYPE_AUDIO || remoteAudioUrl != null
    val hasLocalImage = message.type == Message.TYPE_IMAGE && !message.imageBase64.isNullOrBlank()
    val remoteImageUrl = remember(messageText, message.type, message.imageBase64, remoteAudioUrl) {
        if (message.imageBase64.isNullOrBlank() && remoteAudioUrl == null && message.type != Message.TYPE_AUDIO) {
            extractRemoteImageUrl(messageText)
        } else {
            null
        }
    }
    val isStandalonePhoto = (hasLocalImage || remoteImageUrl != null) &&
        messageText.isBlank().or(remoteImageUrl != null) &&
        message.replyToPreview.isNullOrBlank() &&
        !isForwarded &&
        !(isGroup && !isOwnMessage && isFirstInCluster)

    val tailInset = if (isLastInCluster && !isVoiceMsg) 6.dp else 0.dp
    val bubbleShape = com.example.ui.components.rememberTelegramBubbleShape(
        isOwnMessage = isOwnMessage,
        isFirstInCluster = isFirstInCluster,
        isLastInCluster = isLastInCluster,
        outerCorner = if (isVoiceMsg) 22.dp else 19.dp,
        innerCorner = if (isVoiceMsg) 22.dp else 7.dp,
        tailWidth = if (isVoiceMsg) 0.dp else 6.dp
    )

    val stickerCount = remember(messageText, message.type, hasLocalImage, remoteImageUrl, remoteAudioUrl) {
        if (message.type == Message.TYPE_TEXT && !hasLocalImage && remoteImageUrl == null && remoteAudioUrl == null) {
            RichMessageMedia.stickerEmojiCount(messageText)
        } else {
            0
        }
    }
    val isBigSticker = stickerCount in 1..2 &&
        message.replyToPreview.isNullOrBlank() &&
        !isForwarded &&
        !(isGroup && !isOwnMessage && isFirstInCluster)

    val inlineGifInfo = remember(messageText, message.type, hasLocalImage, remoteImageUrl, remoteAudioUrl) {
        if (message.type == Message.TYPE_TEXT && !hasLocalImage && remoteImageUrl == null && remoteAudioUrl == null) {
            RichMessageMedia.resolveInlineGifInfo(messageText)
        } else {
            null
        }
    }

    val bubbleBgBrush = remember(isOwnMessage, isDark, tokens) {
        when {
            isOwnMessage -> Brush.linearGradient(
                colors = listOf(tokens.outgoingBubbleTop, tokens.outgoingBubbleBottom)
            )
            else -> SolidColor(tokens.incomingBubble)
        }
    }
    val textColor = when {
        isOwnMessage -> tokens.onOutgoingBubble
        else -> tokens.textPrimary
    }
    val subtleColor = when {
        isOwnMessage -> tokens.onOutgoingBubble.copy(alpha = 0.68f)
        else -> tokens.textSecondary
    }
    val tickColor = when {
        isOwnMessage -> tokens.onOutgoingBubble
        else -> tokens.accentBlue
    }
    val accentBarColor = when {
        isOwnMessage -> tokens.onOutgoingBubble.copy(alpha = 0.78f)
        else -> tokens.accentBlue
    }

    val reactionSummaries = remember(message.reactions, currentUserId) {
        message.reactionSummaries(currentUserId = currentUserId)
    }
    val formattedClock = remember(message.createdAt) {
        formatMessageClock(message.createdAt)
    }

    val bubbleBorderModifier = remember(isOwnMessage, isDark, bubbleShape, tokens) {
        if (isOwnMessage) {
            Modifier.border(
                width = 1.dp,
                color = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f),
                shape = bubbleShape
            )
        } else {
            Modifier.border(
                width = 1.dp,
                color = tokens.borderArchitectural,
                shape = bubbleShape
            )
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isSelectionMode && onToggleSelect != null) {
                    Modifier
                        .background(
                            if (isSelected) tokens.accentBlue.copy(alpha = 0.12f) else Color.Transparent
                        )
                        .clickable {
                            haptics.selectionTick()
                            onToggleSelect()
                        }
                } else {
                    Modifier
                }
            )
            .then(enterModifier)
            .padding(
                start = 12.dp,
                end = 12.dp,
                top = if (isFirstInCluster) 8.dp else 2.dp,
                bottom = if (isLastInCluster) 4.dp else 2.dp
            ),
        horizontalArrangement = if (isOwnMessage) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (isSelectionMode) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(end = 8.dp, bottom = 6.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) tokens.accentBlue else Color.Transparent)
                    .border(
                        width = 1.5.dp,
                        color = if (isSelected) tokens.accentBlue else tokens.textSecondary.copy(alpha = 0.65f),
                        shape = CircleShape
                    )
                    .testTag("message_selection_indicator")
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected message",
                        tint = tokens.onAccent,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
        // Group incoming avatar (compact 32.dp, WhatsApp/Telegram style)
        if (!isOwnMessage && isGroup) {
            if (isLastInCluster) {
                UserAvatar(
                    name = messageSenderName,
                    photoUrl = message.senderPhotoUrl,
                    size = 32.dp
                )
                Spacer(modifier = Modifier.width(6.dp))
            } else {
                Spacer(modifier = Modifier.width(38.dp))
            }
        }

        Column(
            horizontalAlignment = if (isOwnMessage) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(min = 68.dp, max = 310.dp)
        ) {
            Box(
                contentAlignment = if (isOwnMessage) Alignment.BottomEnd else Alignment.BottomStart
            ) {

                if (isStandalonePhoto) {
                    ModernMediaPhotoCard(
                        imageBase64 = message.imageBase64,
                        remoteImageUrl = remoteImageUrl,
                        isOwnMessage = isOwnMessage,
                        formattedClock = formattedClock,
                        isRead = isRead,
                        isDelivered = isDelivered,
                        isEdited = isEdited,
                        syncStatus = message.syncStatus,
                        onClick = {
                            haptics.lightTap()
                            val b64Img = message.imageBase64
                            if (hasLocalImage && !b64Img.isNullOrBlank()) {
                                bubbleScope.launch {
                                    val bmp = withContext(Dispatchers.Default) {
                                        ImageUtils.decodeBase64ToBitmap(b64Img)
                                    }
                                    if (onOpenImage != null && bmp != null) onOpenImage(bmp)
                                    else onLongPressOrTapActions()
                                }
                            } else if (remoteImageUrl != null && onOpenImageUrl != null) {
                                onOpenImageUrl(remoteImageUrl)
                            } else {
                                onLongPressOrTapActions()
                            }
                        },
                        onDoubleClick = {
                            haptics.selectionTick()
                            heartBurstTrigger += 1
                            onToggleReaction("❤️")
                        },
                        onLongClick = {
                            haptics.impactMedium()
                            onLongPressOrTapActions()
                        }
                    )
                } else if (isBigSticker) {
                    val stickerScale = remember(messageId) {
                        Animatable(if (reduceMotion) 1f else 0.78f)
                    }
                    LaunchedEffect(messageId) {
                        if (!reduceMotion && stickerScale.value < 0.99f) {
                            stickerScale.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(dampingRatio = 0.56f, stiffness = 420f)
                            )
                        }
                    }
                    Column(
                        horizontalAlignment = if (isOwnMessage) Alignment.End else Alignment.Start,
                        modifier = Modifier
                            .graphicsLayer {
                                val s = stickerScale.value
                                scaleX = s
                                scaleY = s
                            }
                            .combinedClickable(
                                onClick = {
                                    haptics.lightTap()
                                    onLongPressOrTapActions()
                                },
                                onDoubleClick = {
                                    haptics.selectionTick()
                                    heartBurstTrigger += 1
                                    onToggleReaction("❤️")
                                },
                                onLongClick = {
                                    haptics.impactMedium()
                                    onLongPressOrTapActions()
                                }
                            )
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("big_sticker_bubble")
                    ) {
                        Text(
                            text = messageText.trim(),
                            fontSize = if (stickerCount == 1) 66.sp else 48.sp,
                            lineHeight = if (stickerCount == 1) 74.sp else 56.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isDark) Color(0xFF0D0D0D).copy(alpha = 0.90f)
                                    else Color(0xFF000000).copy(alpha = 0.65f)
                                )
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            if (isStarred) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = "Starred message",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .size(10.dp)
                                        .padding(end = 2.dp)
                                )
                            }
                            Text(
                                text = formattedClock,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = Color.White.copy(alpha = 0.90f)
                            )
                            if (isOwnMessage) {
                                Spacer(modifier = Modifier.width(3.dp))
                                val (tickIcon, tickTint, tickDesc) = when {
                                    message.syncStatus == com.example.data.model.Message.SYNC_SENDING ->
                                        Triple(Icons.Rounded.Schedule, Color.White.copy(alpha = 0.72f), "Sending…")
                                    message.syncStatus == com.example.data.model.Message.SYNC_FAILED ->
                                        Triple(Icons.Rounded.ErrorOutline, Color.White.copy(alpha = 0.78f), "Failed to send")
                                    isRead ->
                                        Triple(Icons.Rounded.DoneAll, Color.White, "Read")
                                    isDelivered ->
                                        Triple(Icons.Rounded.DoneAll, Color.White.copy(alpha = 0.85f), "Delivered")
                                    else ->
                                        Triple(Icons.Rounded.Done, Color.White.copy(alpha = 0.85f), "Sent")
                                }
                                Icon(
                                    imageVector = tickIcon,
                                    contentDescription = tickDesc,
                                    tint = tickTint,
                                    modifier = Modifier
                                        .size(12.dp)
                                        .testTag("message_read_status")
                                )
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .clip(bubbleShape)
                            .background(bubbleBgBrush)
                            .then(bubbleBorderModifier)
                            .combinedClickable(
                                onClick = {
                                    if (isSelectionMode && onToggleSelect != null) {
                                        haptics.selectionTick()
                                        onToggleSelect()
                                    } else {
                                        haptics.lightTap()
                                        onLongPressOrTapActions()
                                    }
                                },
                                onDoubleClick = {
                                    if (isSelectionMode && onToggleSelect != null) {
                                        haptics.selectionTick()
                                        onToggleSelect()
                                    } else {
                                        haptics.selectionTick()
                                        heartBurstTrigger += 1
                                        onToggleReaction("❤️")
                                    }
                                },
                                onLongClick = {
                                    if (isSelectionMode && onToggleSelect != null) {
                                        haptics.selectionTick()
                                        onToggleSelect()
                                    } else {
                                        haptics.impactMedium()
                                        onLongPressOrTapActions()
                                    }
                                }
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(
                                start = (if (isVoiceMsg) 12.dp else 13.dp) + if (!isOwnMessage) tailInset else 0.dp,
                                end = (if (isVoiceMsg) 12.dp else 13.dp) + if (isOwnMessage) tailInset else 0.dp,
                                top = if (isVoiceMsg) 8.dp else 9.dp,
                                bottom = 6.dp
                            )
                        ) {
                            if (!isOwnMessage && isGroup && isFirstInCluster) {
                                val senderHeaderColor = if (senderProfileColorId != null) {
                                    ProfileColorPalette.senderNameColor(senderProfileColorId, isDark)
                                } else {
                                    accentBarColor
                                }
                                Text(
                                    text = messageSenderName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = senderHeaderColor,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                            }

                            if (isForwarded) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Forward,
                                        contentDescription = null,
                                        tint = accentBarColor,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Forwarded message",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accentBarColor,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            if (!message.replyToPreview.isNullOrBlank()) {
                                val replyGif = remember(message.replyToPreview) {
                                    RichMessageMedia.resolveInlineGifInfo(message.replyToPreview)
                                }
                                val formattedReplyPreview = remember(message.replyToPreview) {
                                    RichMessageMedia.formatCompactPreviewText(message.replyToPreview)
                                }
                                val replyTargetId = message.replyToMessageId
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp)
                                        .height(IntrinsicSize.Min)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White.copy(alpha = 0.08f))
                                        .then(
                                            if (!replyTargetId.isNullOrBlank() && onClickReplyPreview != null) {
                                                Modifier.clickable {
                                                    haptics.lightTap()
                                                    onClickReplyPreview(replyTargetId)
                                                }
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .testTag("quoted_reply_preview")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .fillMaxHeight()
                                            .background(accentBarColor)
                                    )
                                    if (replyGif != null) {
                                        AsyncImage(
                                            model = replyGif.mediaUrl,
                                            contentDescription = "GIF reply thumbnail",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .padding(start = 7.dp, top = 4.dp, bottom = 4.dp)
                                                .size(30.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                        )
                                    }
                                    Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)) {
                                        Text(
                                            text = message.replyToSenderName ?: "Reply",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = accentBarColor
                                        )
                                        Text(
                                            text = formattedReplyPreview,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = textColor.copy(alpha = 0.84f),
                                            maxLines = 2
                                        )
                                    }
                                }
                            }

                            val b64 = message.imageBase64?.takeIf { hasLocalImage && it.isNotBlank() }
                            if (b64 != null) {
                                val cachedImg = remember(b64) { ImageUtils.getCachedBase64ImageBitmap(b64, maxTargetPx = 640) }
                                val imageBitmap: ImageBitmap? by produceState(initialValue = cachedImg, key1 = b64) {
                                    if (value == null) {
                                        value = withContext(Dispatchers.Default) {
                                            ImageUtils.decodeBase64ToImageBitmap(b64, maxTargetPx = 640)
                                        }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(184.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (tokens.isOled) Color(0xFF000000) else Color(0xFF101010))
                                        .combinedClickable(
                                            onClick = {
                                                bubbleScope.launch {
                                                    val bmp = withContext(Dispatchers.Default) {
                                                        ImageUtils.decodeBase64ToBitmap(b64)
                                                    }
                                                    if (onOpenImage != null && bmp != null) onOpenImage(bmp)
                                                    else onLongPressOrTapActions()
                                                }
                                            },
                                            onLongClick = onLongPressOrTapActions
                                        )
                                ) {
                                    val resolvedBitmap = imageBitmap
                                    if (resolvedBitmap != null) {
                                        Image(
                                            bitmap = resolvedBitmap,
                                            contentDescription = messageText.ifBlank { "Shared photo" },
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.matchParentSize()
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.45f),
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(8.dp)
                                            .size(28.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.ZoomIn,
                                                contentDescription = "Expand photo",
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                                if (messageText.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(7.dp))
                                }
                            }

                            if (remoteImageUrl != null) {
                                val imgContext = LocalContext.current
                                val density = LocalDensity.current
                                val imgWidthPx = remember(density) { with(density) { 280.dp.roundToPx().coerceAtLeast(1) } }
                                val imgHeightPx = remember(density) { with(density) { 184.dp.roundToPx().coerceAtLeast(1) } }
                                val remoteImgRequest = remember(remoteImageUrl, imgContext, imgWidthPx, imgHeightPx) {
                                    ImageRequest.Builder(imgContext)
                                        .data(remoteImageUrl)
                                        .size(imgWidthPx, imgHeightPx)
                                        .scale(Scale.FILL)
                                        .memoryCachePolicy(CachePolicy.ENABLED)
                                        .diskCachePolicy(CachePolicy.ENABLED)
                                        .crossfade(160)
                                        .build()
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(184.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (tokens.isOled) Color(0xFF000000) else Color(0xFF101010))
                                        .combinedClickable(
                                            onClick = {
                                                if (onOpenImageUrl != null) onOpenImageUrl(remoteImageUrl)
                                                else onLongPressOrTapActions()
                                            },
                                            onLongClick = onLongPressOrTapActions
                                        )
                                        .testTag("message_remote_image")
                                ) {
                                    AsyncImage(
                                        model = remoteImgRequest,
                                        contentDescription = "Shared photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.matchParentSize()
                                    )
                                }
                            }

                            when {
                                isVoiceMsg -> {
                                    VoiceMessageBubbleContent(
                                        message = message,
                                        resolvedAudioUrl = remoteAudioUrl,
                                        isOwnMessage = isOwnMessage,
                                        textColor = textColor,
                                        playbackState = voicePlaybackState,
                                        playbackStateFlow = voicePlaybackStateFlow,
                                        onTogglePlay = {
                                            haptics.lightTap()
                                            onToggleVoicePlayback?.invoke(message)
                                        },
                                        onCycleSpeed = onCycleVoiceSpeed?.let { cb ->
                                            {
                                                haptics.tick()
                                                cb()
                                            }
                                        },
                                        onSeek = onSeekVoice?.let { cb ->
                                            { fraction -> cb(message, fraction) }
                                        }
                                    )
                                }
                                message.type == Message.TYPE_POLL -> {
                                    PollBubbleContent(
                                        message = message,
                                        currentUserId = currentUserId,
                                        accentColor = accentBarColor,
                                        textColor = textColor,
                                        subtleColor = subtleColor,
                                        onVotePoll = onVotePoll
                                    )
                                }
                                inlineGifInfo != null && remoteImageUrl == null -> {
                                    val linkTintColor = if (isOwnMessage) tokens.onOutgoingBubble else tokens.textPrimary
                                    val customTabToolbarColor = if (tokens.isDark) com.example.ui.theme.TelegramDarkBar else tokens.accentBlue
                                    val gifContext = LocalContext.current
                                    val gifRequest = remember(inlineGifInfo.mediaUrl, gifContext) {
                                        ImageRequest.Builder(gifContext)
                                            .data(inlineGifInfo.mediaUrl)
                                            .memoryCachePolicy(CachePolicy.ENABLED)
                                            .diskCachePolicy(CachePolicy.ENABLED)
                                            .crossfade(140)
                                            .build()
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(182.dp)
                                                .clip(RoundedCornerShape(15.dp))
                                                .background(
                                                    when {
                                                        tokens.isOled -> Color(0xFF000000)
                                                        isDark -> Color(0xFF121212)
                                                        else -> Color(0xFFEDEDED)
                                                    }
                                                )
                                                .border(
                                                    width = 0.75.dp,
                                                    color = Color.White.copy(alpha = 0.14f),
                                                    shape = RoundedCornerShape(15.dp)
                                                )
                                                .combinedClickable(
                                                    onClick = {
                                                        haptics.lightTap()
                                                        LinkUtils.openUrlInCustomTab(
                                                            context = context,
                                                            rawUrl = inlineGifInfo.clickableUrl,
                                                            toolbarColor = customTabToolbarColor
                                                        )
                                                    },
                                                    onDoubleClick = {
                                                        haptics.selectionTick()
                                                        heartBurstTrigger += 1
                                                        onToggleReaction("❤️")
                                                    },
                                                    onLongClick = onLongPressOrTapActions
                                                )
                                                .testTag("inline_gif_preview")
                                        ) {
                                            AsyncImage(
                                                model = gifRequest,
                                                contentDescription = "Animated GIF",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.matchParentSize()
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(8.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color.Black.copy(alpha = 0.62f))
                                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "GIF",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                        // Keep GIF link clickable directly below the inline animation.
                                        LinkifiedMessageText(
                                            text = if (inlineGifInfo.isGifOnlyMessage) {
                                                inlineGifInfo.clickableUrl
                                            } else {
                                                messageText
                                            },
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontSize = 12.5.sp,
                                                lineHeight = 17.sp
                                            ),
                                            color = textColor,
                                            linkColor = linkTintColor,
                                            onOpenLink = { url ->
                                                haptics.lightTap()
                                                LinkUtils.openUrlInCustomTab(
                                                    context = context,
                                                    rawUrl = url,
                                                    toolbarColor = customTabToolbarColor
                                                )
                                            },
                                            onLongPressLink = { url ->
                                                haptics.impactMedium()
                                                selectedLinkForActions = url
                                            }
                                        )
                                    }
                                }
                                messageText.isNotBlank() && remoteImageUrl == null -> {
                                    val linkTintColor = if (isOwnMessage) tokens.onOutgoingBubble else tokens.textPrimary
                                    val customTabToolbarColor = if (tokens.isDark) com.example.ui.theme.TelegramDarkBar else tokens.accentBlue
                                    LinkifiedMessageText(
                                        text = messageText,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 14.5.sp,
                                            lineHeight = 20.sp,
                                            letterSpacing = 0.05.sp
                                        ),
                                        color = textColor,
                                        linkColor = linkTintColor,
                                        onOpenLink = { url ->
                                            haptics.lightTap()
                                            LinkUtils.openUrlInCustomTab(
                                                context = context,
                                                rawUrl = url,
                                                toolbarColor = customTabToolbarColor
                                            )
                                        },
                                        onLongPressLink = { url ->
                                            haptics.impactMedium()
                                            selectedLinkForActions = url
                                        }
                                    )
                                }
                            }

                            if (showLinkPreviews &&
                                remoteImageUrl == null &&
                                !isVoiceMsg &&
                                message.type != Message.TYPE_POLL &&
                                message.type != Message.TYPE_SYSTEM
                            ) {
                                val preview = message.linkPreview
                                val safePreviewUrl = remember(preview?.url) {
                                    LinkUtils.sanitizeWebUrl(preview?.url)
                                }
                                if (message.isLinkPreviewLoading) {
                                    LinkPreviewSkeletonCard(
                                        isOwnMessage = isOwnMessage,
                                        accentBarColor = accentBarColor,
                                        tokens = tokens,
                                        reduceMotion = reduceMotion
                                    )
                                } else if (
                                    preview != null &&
                                    preview.hasDisplayableContent() &&
                                    safePreviewUrl != null
                                ) {
                                    val customTabToolbarColor = if (tokens.isDark) com.example.ui.theme.TelegramDarkBar else tokens.accentBlue
                                    LinkPreviewCard(
                                        preview = preview,
                                        safeUrl = safePreviewUrl,
                                        isOwnMessage = isOwnMessage,
                                        accentBarColor = accentBarColor,
                                        textColor = textColor,
                                        subtleColor = subtleColor,
                                        tokens = tokens,
                                        onClick = {
                                            haptics.lightTap()
                                            LinkUtils.openUrlInCustomTab(
                                                context = context,
                                                rawUrl = safePreviewUrl,
                                                toolbarColor = customTabToolbarColor
                                            )
                                        },
                                        onLongClick = {
                                            haptics.impactMedium()
                                            selectedLinkForActions = safePreviewUrl
                                        }
                                    )
                                }
                            }

                            if (replyCount > 0 && onOpenThread != null) {
                                ReplyThreadChip(
                                    replyCount = replyCount,
                                    isOwnMessage = isOwnMessage,
                                    onClick = {
                                        haptics.lightTap()
                                        onOpenThread()
                                    }
                                )
                            }

                            // Tucked timestamp and ticks inside bubble at bottom right
                            Row(
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .padding(top = 2.dp)
                            ) {
                                if (isStarred) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = "Starred message",
                                        tint = subtleColor,
                                        modifier = Modifier
                                            .size(11.dp)
                                            .padding(end = 2.dp)
                                    )
                                }
                                if (isEdited) {
                                    Text(
                                        text = "edited ",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = subtleColor
                                    )
                                }
                                Text(
                                    text = formattedClock,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = subtleColor
                                )
                                if (isOwnMessage) {
                                    Spacer(modifier = Modifier.width(3.dp))
                                    val (tickIcon, tickTint, tickDesc) = when {
                                        message.syncStatus == com.example.data.model.Message.SYNC_SENDING ->
                                            Triple(Icons.Rounded.Schedule, subtleColor.copy(alpha = 0.75f), "Sending…")
                                        message.syncStatus == com.example.data.model.Message.SYNC_FAILED ->
                                            Triple(Icons.Rounded.ErrorOutline, subtleColor, "Failed to send")
                                        isRead ->
                                            Triple(Icons.Rounded.DoneAll, tokens.onOutgoingBubble, "Read")
                                        isDelivered ->
                                            Triple(Icons.Rounded.DoneAll, subtleColor, "Delivered")
                                        else ->
                                            Triple(Icons.Rounded.Done, subtleColor, "Sent")
                                    }
                                    Icon(
                                        imageVector = tickIcon,
                                        contentDescription = tickDesc,
                                        tint = tickTint,
                                        modifier = Modifier
                                            .size(13.dp)
                                            .testTag("message_read_status")
                                    )
                                }
                            }
                        }
                    }
                }

                if (heartBurstTrigger > 0) {
                    LazyHeartBurstOverlay(
                        trigger = heartBurstTrigger,
                        reduceMotion = reduceMotion,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }

            if (reactionSummaries.isNotEmpty()) {
                TapbackReactionBubblesRow(
                    messageId = messageId,
                    summaries = reactionSummaries,
                    isOwnMessage = isOwnMessage,
                    isDark = isDark,
                    onToggleReaction = { emoji ->
                        haptics.selectionTick()
                        onToggleReaction(emoji)
                    },
                    onLongPressInspect = {
                        haptics.impactMedium()
                        onInspectReactions?.invoke() ?: onLongPressOrTapActions()
                    },
                    modifier = Modifier
                        .padding(top = 3.dp, start = 4.dp, end = 4.dp)
                )
            }
        }
    }

    selectedLinkForActions?.let { rawLink ->
        val safeUrl = remember(rawLink) { LinkUtils.sanitizeWebUrl(rawLink) }
        if (safeUrl == null) {
            selectedLinkForActions = null
        } else {
            val customTabToolbarColor = if (tokens.isDark) com.example.ui.theme.TelegramDarkBar else tokens.accentBlue
            LinkOptionsDialog(
                url = safeUrl,
                onOpen = {
                    selectedLinkForActions = null
                    LinkUtils.openUrlInCustomTab(
                        context = context,
                        rawUrl = safeUrl,
                        toolbarColor = customTabToolbarColor
                    )
                },
                onCopy = {
                    selectedLinkForActions = null
                    clipboardManager.setText(AnnotatedString(safeUrl))
                    Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
                },
                onShare = {
                    selectedLinkForActions = null
                    LinkUtils.shareWebUrl(context, safeUrl)
                },
                onDismiss = { selectedLinkForActions = null }
            )
        }
    }
}

@Composable
private fun LinkifiedMessageText(
    text: String,
    style: TextStyle,
    color: Color,
    linkColor: Color,
    onOpenLink: (String) -> Unit,
    onLongPressLink: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val detectedLinks = remember(text) { LinkUtils.extractDetectedLinks(text) }
    val mentionRegex = remember { Regex("(?<=^|\\s)@[A-Za-z0-9_.-]{1,32}") }
    val hasMentions = remember(text) { mentionRegex.containsMatchIn(text) }
    if (detectedLinks.isEmpty()) {
        if (!hasMentions) {
            Text(
                text = text,
                style = style,
                color = color,
                modifier = modifier
            )
        } else {
            val mentionAnnotated = remember(text, color) {
                buildAnnotatedString {
                    append(text)
                    mentionRegex.findAll(text).forEach { match ->
                        addStyle(
                            style = SpanStyle(fontWeight = FontWeight.Bold, color = color),
                            start = match.range.first,
                            end = match.range.last + 1
                        )
                    }
                }
            }
            Text(
                text = mentionAnnotated,
                style = style,
                color = color,
                modifier = modifier
            )
        }
        return
    }

    val annotatedText = remember(text, linkColor, onOpenLink, hasMentions) {
        val base = LinkUtils.buildLinkifiedAnnotatedString(
            text = text,
            linkColor = linkColor,
            onLinkClick = onOpenLink
        )
        if (!hasMentions) {
            base
        } else {
            buildAnnotatedString {
                append(base)
                mentionRegex.findAll(text).forEach { match ->
                    addStyle(
                        style = SpanStyle(fontWeight = FontWeight.Bold),
                        start = match.range.first,
                        end = match.range.last + 1
                    )
                }
            }
        }
    }
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    Text(
        text = annotatedText,
        style = style,
        color = color,
        onTextLayout = { textLayoutResult = it },
        modifier = modifier.pointerInput(annotatedText, detectedLinks) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val layout = textLayoutResult ?: return@awaitEachGesture
                val charOffset = layout.getOffsetForPosition(down.position)
                val line = layout.getLineForOffset(charOffset)
                val isWithinLineBounds = down.position.x >= layout.getLineLeft(line) - 6f &&
                    down.position.x <= layout.getLineRight(line) + 6f
                val hitUrl = if (isWithinLineBounds) {
                    detectedLinks.firstOrNull { charOffset >= it.start && charOffset < it.end }?.normalizedUrl
                } else {
                    null
                }
                if (hitUrl == null) {
                    return@awaitEachGesture
                }

                down.consume()
                val touchSlop = viewConfiguration.touchSlop
                val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis
                val downPos = down.position
                var cancelledByDrag = false
                var longPressTriggered = false

                val releasedBeforeLongPress = withTimeoutOrNull(longPressTimeoutMs) {
                    while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        val activePointer = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!activePointer.pressed) {
                            activePointer.consume()
                            return@withTimeoutOrNull true
                        }
                        if ((activePointer.position - downPos).getDistance() > touchSlop) {
                            cancelledByDrag = true
                            return@withTimeoutOrNull true
                        }
                        activePointer.consume()
                    }
                    true
                }

                if (releasedBeforeLongPress == null && !cancelledByDrag) {
                    longPressTriggered = true
                    onLongPressLink(hitUrl)
                    while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        event.changes.forEach { it.consume() }
                        if (event.changes.none { it.pressed }) break
                    }
                } else if (!cancelledByDrag && !longPressTriggered) {
                    onOpenLink(hitUrl)
                }
            }
        }
    )
}

@Composable
private fun LinkPreviewSkeletonCard(
    isOwnMessage: Boolean,
    accentBarColor: Color,
    tokens: GlassTokens,
    reduceMotion: Boolean
) {
    val cardShape = RoundedCornerShape(12.dp)
    val bg = when {
        isOwnMessage -> tokens.onOutgoingBubble.copy(alpha = 0.10f)
        tokens.isOled -> Color(0xFF000000)
        tokens.isDark -> Color(0xFF1C1C1C)
        else -> Color(0xFFEDEDED)
    }
    val borderColor = if (isOwnMessage) Color.White.copy(alpha = 0.22f) else tokens.borderMid

    val shimmerAlpha = if (reduceMotion) {
        0.22f
    } else {
        val transition = rememberInfiniteTransition(label = "link_preview_skeleton")
        val value by transition.animateFloat(
            initialValue = 0.14f,
            targetValue = 0.34f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "link_preview_alpha"
        )
        value
    }
    val barTint = if (isOwnMessage) {
        Color.White.copy(alpha = shimmerAlpha)
    } else {
        tokens.textSecondary.copy(alpha = shimmerAlpha)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp)
            .height(IntrinsicSize.Min)
            .clip(cardShape)
            .background(bg)
            .border(0.6.dp, borderColor, cardShape)
            .testTag("link_preview_skeleton")
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(accentBarColor)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.42f)
                        .height(9.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(barTint)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.86f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(barTint)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(barTint)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(barTint)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LinkPreviewCard(
    preview: LinkPreview,
    safeUrl: String,
    isOwnMessage: Boolean,
    accentBarColor: Color,
    textColor: Color,
    subtleColor: Color,
    tokens: GlassTokens,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val cardShape = RoundedCornerShape(12.dp)
    val bg = when {
        isOwnMessage -> tokens.onOutgoingBubble.copy(alpha = 0.10f)
        tokens.isOled -> Color(0xFF000000)
        tokens.isDark -> Color(0xFF1C1C1C)
        else -> Color(0xFFEDEDED)
    }
    val borderColor = if (isOwnMessage) Color.White.copy(alpha = 0.22f) else tokens.borderMid

    val siteLabel = preview.siteName?.trim()?.takeIf { it.isNotBlank() }
        ?: LinkUtils.extractHostLabel(safeUrl)
        ?: "Link"
    val titleText = preview.title?.trim().orEmpty()
    val descriptionText = preview.description?.trim().orEmpty()
    val safeThumbUrl = remember(preview.imageUrl) {
        LinkUtils.sanitizeWebUrl(preview.imageUrl)
    }

    val context = LocalContext.current
    val density = LocalDensity.current
    val thumbPx = remember(density) { with(density) { 58.dp.roundToPx().coerceAtLeast(1) } }
    val thumbRequest = remember(safeThumbUrl, context, thumbPx) {
        safeThumbUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(thumbPx, thumbPx)
                .scale(Scale.FILL)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .crossfade(140)
                .build()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp)
            .height(IntrinsicSize.Min)
            .clip(cardShape)
            .background(bg)
            .border(0.6.dp, borderColor, cardShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("link_preview_card")
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(accentBarColor)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = siteLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accentBarColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (titleText.isNotBlank()) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (descriptionText.isNotBlank()) {
                    Text(
                        text = descriptionText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        ),
                        color = subtleColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (thumbRequest != null) {
                Spacer(modifier = Modifier.width(8.dp))
                AsyncImage(
                    model = thumbRequest,
                    contentDescription = titleText.ifBlank { siteLabel },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.08f))
                )
            }
        }
    }
}

@Composable
private fun LinkOptionsDialog(
    url: String,
    onOpen: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 0.8.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.extraLarge
                )
                .testTag("link_options_dialog")
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = url,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(6.dp))

                ActionRow(
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    label = "Open",
                    onClick = onOpen,
                    modifier = Modifier.testTag("link_action_open")
                )
                ActionRow(
                    icon = Icons.Rounded.ContentCopy,
                    label = "Copy",
                    onClick = onCopy,
                    modifier = Modifier.testTag("link_action_copy")
                )
                ActionRow(
                    icon = Icons.Rounded.Share,
                    label = "Share",
                    onClick = onShare,
                    modifier = Modifier.testTag("link_action_share")
                )
            }
        }
    }
}

/**
 * Modern clean photo card: crisp rounded corners (16.dp), subtle border, and integrated
 * frosted glass time/status pill at bottom-right.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ModernMediaPhotoCard(
    imageBase64: String?,
    remoteImageUrl: String?,
    isOwnMessage: Boolean,
    formattedClock: String,
    isRead: Boolean,
    isDelivered: Boolean = false,
    isEdited: Boolean,
    syncStatus: String = com.example.data.model.Message.SYNC_SENT,
    onClick: () -> Unit,
    onDoubleClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val cardShape = RoundedCornerShape(16.dp)
    val imgContext = LocalContext.current

    val localBitmap: ImageBitmap? = if (!imageBase64.isNullOrBlank()) {
        val cachedImg = remember(imageBase64) { ImageUtils.getCachedBase64ImageBitmap(imageBase64, maxTargetPx = 640) }
        val produced by produceState(initialValue = cachedImg, key1 = imageBase64) {
            if (value == null) {
                value = withContext(Dispatchers.Default) {
                    ImageUtils.decodeBase64ToImageBitmap(imageBase64, maxTargetPx = 640)
                }
            }
        }
        produced
    } else {
        null
    }

    val density = LocalDensity.current
    val cardWidthPx = remember(density) { with(density) { 240.dp.roundToPx().coerceAtLeast(1) } }
    val cardHeightPx = remember(density) { with(density) { 180.dp.roundToPx().coerceAtLeast(1) } }
    val remoteImgRequest = remember(remoteImageUrl, imgContext, cardWidthPx, cardHeightPx) {
        remoteImageUrl?.let { url ->
            ImageRequest.Builder(imgContext)
                .data(url)
                .size(cardWidthPx, cardHeightPx)
                .scale(Scale.FILL)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .crossfade(160)
                .build()
        }
    }

    Box(
        modifier = Modifier
            .padding(vertical = 2.dp)
            .size(width = 240.dp, height = 180.dp)
            .clip(cardShape)
            .background(if (LocalGlassTokens.current.isOled) Color(0xFF000000) else Color(0xFF101010))
            .border(0.75.dp, LocalGlassTokens.current.borderArchitectural, cardShape)
            .combinedClickable(
                onClick = onClick,
                onDoubleClick = onDoubleClick,
                onLongClick = onLongClick
            )
            .then(if (remoteImageUrl != null) Modifier.testTag("message_remote_image") else Modifier)
    ) {
        if (localBitmap != null) {
            Image(
                bitmap = localBitmap,
                contentDescription = "Shared photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        } else if (remoteImgRequest != null) {
            AsyncImage(
                model = remoteImgRequest,
                contentDescription = "Shared photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }

        // Sleek Telegram-style frosted scrim pill for time and read status
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black.copy(alpha = 0.52f))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (isEdited) {
                    Text(
                        text = "edited ",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = Color.White.copy(alpha = 0.85f))
                    )
                }
                Text(
                    text = formattedClock,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = Color.White.copy(alpha = 0.85f))
                )
                if (isOwnMessage) {
                    Spacer(modifier = Modifier.width(3.dp))
                    val (photoTickIcon, photoTickTint, photoTickDesc) = when {
                        syncStatus == com.example.data.model.Message.SYNC_SENDING -> Triple(Icons.Rounded.Schedule, Color.White.copy(alpha = 0.70f), "Sending…")
                        syncStatus == com.example.data.model.Message.SYNC_FAILED -> Triple(Icons.Rounded.ErrorOutline, Color.White.copy(alpha = 0.78f), "Failed")
                        isRead -> Triple(Icons.Rounded.DoneAll, Color.White, "Read")
                        isDelivered -> Triple(Icons.Rounded.DoneAll, Color.White.copy(alpha = 0.70f), "Delivered")
                        else -> Triple(Icons.Rounded.Done, Color.White.copy(alpha = 0.70f), "Sent")
                    }
                    Icon(
                        imageVector = photoTickIcon,
                        contentDescription = photoTickDesc,
                        tint = photoTickTint,
                        modifier = Modifier
                            .size(12.dp)
                            .testTag("message_read_status")
                    )
                }
            }
        }
    }
}

@Composable
private fun LazyHeartBurstOverlay(
    trigger: Int,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val heartScale = remember { Animatable(0f) }
    val heartAlpha = remember { Animatable(0f) }

    LaunchedEffect(trigger) {
        if (reduceMotion) {
            heartScale.snapTo(1.2f)
            heartAlpha.animateTo(1f, Motion.fadeTween())
            delay(260L)
            heartAlpha.animateTo(0f, Motion.fadeTween())
        } else {
            heartScale.snapTo(0.3f)
            heartAlpha.snapTo(1f)
            launch {
                heartScale.animateTo(
                    targetValue = 2.4f,
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 420f)
                )
            }
            delay(260L)
            heartAlpha.animateTo(0f, tween(220))
        }
    }

    if (heartAlpha.value > 0.01f) {
        Text(
            text = "❤️",
            fontSize = 32.sp,
            modifier = modifier.graphicsLayer {
                alpha = heartAlpha.value
                scaleX = heartScale.value
                scaleY = heartScale.value
            }
        )
    }
}

@Composable
internal fun UniversThoughtTrailDots(
    isOwnMessage: Boolean,
    primaryGlow: Color = Color.Transparent,
    secondaryGlow: Color = Color.Transparent,
    modifier: Modifier = Modifier
) {
    // Legacy stub: no-op to eliminate amateur thought bubbles
}

@Composable
private fun TapbackReactionBubblesRow(
    messageId: String,
    summaries: List<ReactionSummary>,
    isOwnMessage: Boolean,
    isDark: Boolean,
    onToggleReaction: (String) -> Unit,
    onLongPressInspect: () -> Unit,
    modifier: Modifier = Modifier
) {
    Layout(
        modifier = modifier.testTag("reaction_bubbles_row_$messageId"),
        content = {
            summaries.forEach { summary ->
                TapbackEmojiPill(
                    messageId = messageId,
                    summary = summary,
                    isDark = isDark,
                    onClick = { onToggleReaction(summary.emoji) },
                    onLongClick = onLongPressInspect
                )
            }
        }
    ) { measurables, constraints ->
        val hGap = 5.dp.roundToPx()
        val vGap = 4.dp.roundToPx()
        val maxWidth = constraints.maxWidth
        val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(childConstraints) }

        val rows = mutableListOf<List<Placeable>>()
        var currentRow = mutableListOf<Placeable>()
        var currentRowWidth = 0

        for (placeable in placeables) {
            val nextWidth = if (currentRow.isEmpty()) placeable.width else currentRowWidth + hGap + placeable.width
            if (currentRow.isNotEmpty() && maxWidth != androidx.compose.ui.unit.Constraints.Infinity && nextWidth > maxWidth) {
                rows.add(currentRow)
                currentRow = mutableListOf(placeable)
                currentRowWidth = placeable.width
            } else {
                currentRow.add(placeable)
                currentRowWidth = nextWidth
            }
        }
        if (currentRow.isNotEmpty()) {
            rows.add(currentRow)
        }

        val rowWidths = rows.map { row ->
            if (row.isEmpty()) 0 else row.sumOf { it.width } + hGap * (row.size - 1)
        }
        val rowHeights = rows.map { row -> row.maxOfOrNull { it.height } ?: 0 }

        val totalWidth = (rowWidths.maxOrNull() ?: 0)
            .coerceIn(constraints.minWidth, maxWidth)
        val totalHeight = (rowHeights.sum() + if (rows.size > 1) vGap * (rows.size - 1) else 0)
            .coerceIn(constraints.minHeight, constraints.maxHeight)

        layout(totalWidth, totalHeight) {
            var y = 0
            rows.forEachIndexed { index, row ->
                val rowWidth = rowWidths[index]
                var x = if (isOwnMessage) (totalWidth - rowWidth).coerceAtLeast(0) else 0
                val rowHeight = rowHeights[index]
                row.forEach { placeable ->
                    placeable.placeRelative(x = x, y = y + (rowHeight - placeable.height) / 2)
                    x += placeable.width + hGap
                }
                y += rowHeight + vGap
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TapbackEmojiPill(
    messageId: String,
    summary: ReactionSummary,
    isDark: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val popScale = remember(summary.emoji) { Animatable(0.76f) }
    LaunchedEffect(summary.count, summary.reactedByCurrentUser) {
        popScale.snapTo(0.84f)
        popScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        )
    }

    val isOled = com.example.ui.theme.LocalIsOledDark.current
    val containerColor = when {
        summary.reactedByCurrentUser -> MaterialTheme.colorScheme.primary
        isOled -> Color(0xFF000000)
        isDark -> Color(0xFF181818)
        else -> Color.White
    }
    val borderColor = when {
        summary.reactedByCurrentUser -> Color.White.copy(alpha = if (isDark) 0.35f else 0.9f)
        isDark -> Color.White.copy(alpha = 0.14f)
        else -> Color(0xFFD9D9D9)
    }
    val countColor = when {
        summary.reactedByCurrentUser -> MaterialTheme.colorScheme.onPrimary
        isDark -> Color(0xFFFFFFFF)
        else -> Color(0xFF141414)
    }

    Surface(
        shape = CircleShape,
        color = containerColor,
        shadowElevation = if (summary.reactedByCurrentUser) 3.dp else 2.dp,
        modifier = Modifier
            .graphicsLayer {
                scaleX = popScale.value
                scaleY = popScale.value
            }
            .clip(CircleShape)
            .border(width = 1.25.dp, color = borderColor, shape = CircleShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .semantics(mergeDescendants = true) {
                contentDescription = "${summary.emoji} tapback, ${summary.count} ${if (summary.count == 1) "reaction" else "reactions"}"
            }
            .testTag("reaction_bubble_${messageId}_${summary.emoji}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = summary.emoji, fontSize = 14.sp)
            Spacer(modifier = Modifier.width(4.dp))
            AnimatedContent(
                targetState = summary.count,
                transitionSpec = {
                    (slideInVertically { -it / 2 } + fadeIn(tween(150)))
                        .togetherWith(slideOutVertically { it / 2 } + fadeOut(tween(120)))
                },
                label = "reaction_count_${summary.emoji}"
            ) { count ->
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = countColor
                )
            }
        }
    }
}

@Composable
private fun PollBubbleContent(
    message: Message,
    currentUserId: String,
    accentColor: Color,
    textColor: Color,
    subtleColor: Color,
    onVotePoll: (Int) -> Unit
) {
    val haptics = rememberIosHaptics()
    val votes = message.pollVotes.orEmpty()
    val options = message.pollOptions.orEmpty()
    val totalVotes = votes.size
    val myVote = votes[currentUserId]?.toIntOrNull()

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Rounded.Poll,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "Poll",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = accentColor
        )
    }

    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = message.pollQuestion ?: message.text.orEmpty(),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = textColor
    )

    Spacer(modifier = Modifier.height(10.dp))

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { index, option ->
            val votesForOption = votes.values.count { it == index.toString() }
            val targetFraction = if (totalVotes > 0) votesForOption.toFloat() / totalVotes.toFloat() else 0f
            val animatedFraction by animateFloatAsState(targetValue = targetFraction, label = "poll_progress")
            val isSelected = myVote == index

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accentColor.copy(alpha = if (isSelected) 0.20f else 0.08f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        haptics.selectionTick()
                        onVotePoll(index)
                    }
            ) {
                Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Your vote",
                                    tint = accentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = textColor
                            )
                        }
                        Text(
                            text = if (totalVotes > 0) "${(targetFraction * 100).toInt()}%" else "0%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    LinearProgressIndicator(
                        progress = { animatedFraction },
                        color = accentColor,
                        trackColor = accentColor.copy(alpha = 0.18f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(7.dp))
    Text(
        text = "$totalVotes vote${if (totalVotes == 1) "" else "s"} · Tap an option to vote",
        style = MaterialTheme.typography.labelSmall,
        color = subtleColor
    )
}

@Composable
private fun VoiceMessageBubbleContent(
    message: Message,
    resolvedAudioUrl: String?,
    isOwnMessage: Boolean,
    textColor: Color,
    playbackState: VoicePlaybackState,
    playbackStateFlow: StateFlow<VoicePlaybackState>? = null,
    onTogglePlay: () -> Unit,
    onCycleSpeed: (() -> Unit)? = null,
    onSeek: ((Float) -> Unit)? = null
) {
    val msgId = message.id.orEmpty()
    val resolvedPlaybackState by if (playbackStateFlow != null && msgId.isNotBlank()) {
        remember(msgId, playbackStateFlow) {
            playbackStateFlow
                .map { state -> if (state.activeMessageId == msgId) state else IdleVoicePlaybackState }
                .distinctUntilChanged()
        }.collectAsStateWithLifecycle(initialValue = playbackState)
    } else {
        remember(playbackState) { mutableStateOf(playbackState) }
    }
    val msgDuration = message.audioDurationSec ?: 0
    val isThisMessage = msgId.isNotBlank() && resolvedPlaybackState.activeMessageId == msgId
    val isPlaying = isThisMessage && resolvedPlaybackState.isPlaying
    val isBuffering = isThisMessage && resolvedPlaybackState.isBuffering

    var scrubProgress by remember(msgId) { mutableStateOf<Float?>(null) }
    val hasPlayableAudio = !resolvedAudioUrl.isNullOrBlank() || !message.audioBase64.isNullOrBlank()
    val totalSec = when {
        isThisMessage && resolvedPlaybackState.durationSec > 0 -> resolvedPlaybackState.durationSec
        msgDuration > 0 -> msgDuration
        else -> 0
    }
    val displaySec = when {
        scrubProgress != null && totalSec > 0 -> (totalSec * (scrubProgress ?: 0f)).toInt().coerceIn(0, totalSec)
        isThisMessage && (resolvedPlaybackState.positionSec > 0 || isPlaying) -> resolvedPlaybackState.positionSec
        else -> totalSec
    }
    val isScrubbing = scrubProgress != null
    val timerText = when {
        isBuffering -> "…"
        isScrubbing && totalSec > 0 -> "${formatDurationSec(displaySec)} / ${formatDurationSec(totalSec)}"
        isThisMessage && isPlaying && totalSec > 0 -> "${formatDurationSec(displaySec)} / ${formatDurationSec(totalSec)}"
        else -> formatDurationSec(displaySec)
    }
    val barHeights = remember(msgId) { rememberWaveformHeights(msgId, 34) }
    val tokens = LocalGlassTokens.current
    val activeWaveColor = if (isOwnMessage) textColor else tokens.textPrimary
    val inactiveWaveColor = if (isOwnMessage) {
        textColor.copy(alpha = 0.30f)
    } else {
        tokens.textSecondary.copy(alpha = 0.32f)
    }
    val playButtonContainer = if (isOwnMessage) tokens.onOutgoingBubble else tokens.accentBlue
    val playButtonIconTint = if (isOwnMessage) tokens.outgoingBubbleBottom else tokens.onAccent
    val isSpeedBoosted = isThisMessage && resolvedPlaybackState.playbackSpeed > 1.05f
    val speedChipBg = when {
        isSpeedBoosted && isOwnMessage -> tokens.onOutgoingBubble
        isSpeedBoosted -> tokens.accentBlue
        isOwnMessage -> textColor.copy(alpha = 0.18f)
        else -> tokens.textPrimary.copy(alpha = 0.08f)
    }
    val speedChipTint = when {
        isSpeedBoosted && isOwnMessage -> tokens.outgoingBubbleBottom
        isSpeedBoosted -> tokens.onAccent
        isOwnMessage -> textColor
        else -> tokens.textPrimary
    }
    val speedChipBorder = when {
        isSpeedBoosted -> Color.Transparent
        isOwnMessage -> textColor.copy(alpha = 0.24f)
        else -> tokens.borderArchitectural
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .widthIn(min = 224.dp, max = 276.dp)
            .testTag("voice_bubble_$msgId")
    ) {
        // High-contrast animated waveform supporting tap-to-seek and drag scrubbing
        PlaybackWaveformVisualizer(
            barHeights = barHeights,
            progress = if (isThisMessage) resolvedPlaybackState.progress else 0f,
            isActive = isThisMessage,
            isPlaying = isPlaying,
            activeColor = activeWaveColor,
            inactiveColor = inactiveWaveColor,
            modifier = Modifier
                .weight(1f)
                .height(36.dp)
                .testTag("voice_waveform_$msgId"),
            onSeek = onSeek,
            onScrubFractionChange = { scrubProgress = it }
        )

        Spacer(modifier = Modifier.width(8.dp))

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = timerText,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = if (isScrubbing) FontWeight.Bold else FontWeight.Medium,
                color = textColor.copy(alpha = if (isScrubbing) 1f else 0.90f)
            )
            if (isThisMessage && onCycleSpeed != null) {
                val speedLabel = formatPlaybackSpeedLabel(resolvedPlaybackState.playbackSpeed)
                Box(
                    contentAlignment = Alignment.CenterEnd,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(onClick = onCycleSpeed)
                        .testTag("voice_speed_$msgId")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(speedChipBg)
                            .border(1.dp, speedChipBorder, CircleShape)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = speedLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = FontWeight.Bold,
                            color = speedChipTint
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(4.dp))

        // Crisp circular Play/Pause button with 48.dp touch target and bubble-aware contrast
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .bouncyPressScale(0.90f)
                .clip(CircleShape)
                .clickable(
                    enabled = hasPlayableAudio,
                    onClick = onTogglePlay
                )
                .testTag("play_voice_$msgId")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(playButtonContainer)
            ) {
                if (isBuffering) {
                    CircularProgressIndicator(
                        color = playButtonIconTint,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause voice message" else "Play voice message",
                        tint = playButtonIconTint,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun MessageActionsDialog(
    message: Message,
    currentUserId: String,
    isOwnMessage: Boolean,
    isPinnedInChat: Boolean = false,
    isStarred: Boolean = false,
    onDismiss: () -> Unit,
    onReact: (String) -> Unit,
    onInspectReactions: (() -> Unit)? = null,
    onReply: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCopy: (() -> Unit)? = null,
    onForward: (() -> Unit)? = null,
    onTogglePin: (() -> Unit)? = null,
    onToggleStar: (() -> Unit)? = null,
    onViewThread: (() -> Unit)? = null,
    onSetReminder: (() -> Unit)? = null,
    onSelectMultiple: (() -> Unit)? = null
) {
    val haptics = rememberIosHaptics()
    val reduceMotion = com.example.ui.components.useReduceMotion()
    val scope = rememberCoroutineScope()
    val audioLink = resolveVoiceAudioUrl(message)
    val hasCopyableText = (message.text.orEmpty().isNotBlank() && message.type != Message.TYPE_AUDIO) || audioLink != null
    val copyActionLabel = if (audioLink != null) "Copy audio link" else "Copy"
    val reactionsMap = message.reactions.orEmpty()
    val myCurrentReaction = reactionsMap[currentUserId]
    val totalReactions = reactionsMap.size

    val dialogAlpha = remember { Animatable(0f) }
    val barScale = remember { Animatable(if (reduceMotion) 1f else 0.78f) }

    LaunchedEffect(Unit) {
        launch { dialogAlpha.animateTo(1f, Motion.fadeTween()) }
        if (!reduceMotion) {
            launch { barScale.animateTo(1f, Motion.Pop) }
        }
    }

    val animateDismiss: (() -> Unit) -> Unit = { after ->
        scope.launch {
            dialogAlpha.animateTo(0f, Motion.fadeTween())
            after()
            onDismiss()
        }
    }

    Dialog(onDismissRequest = { animateDismiss {} }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = dialogAlpha.value },
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Floating Tapback Pill Bar scaling in with Pop spring
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val s = barScale.value
                        scaleX = s
                        scaleY = s
                    }
                    .border(
                        width = 0.9.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = CircleShape
                    )
                    .testTag("tapback_picker_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuickReactionEmojis.forEachIndexed { index, emoji ->
                        val isSelected = myCurrentReaction == emoji
                        val appearScale = remember(emoji) { Animatable(if (reduceMotion) 1f else 0.35f) }
                        val appearAlpha = remember(emoji) { Animatable(if (reduceMotion) 1f else 0f) }
                        LaunchedEffect(emoji, reduceMotion) {
                            if (!reduceMotion) {
                                delay(40L + (index * 28L))
                                launch { appearAlpha.animateTo(1f, Motion.fadeTween()) }
                                launch { appearScale.animateTo(1f, Motion.Pop) }
                            } else {
                                appearAlpha.animateTo(1f, Motion.fadeTween())
                            }
                        }
                        val selectScale = animateFloatAsState(
                            targetValue = if (isSelected) 1.12f else 1f,
                            animationSpec = Motion.Pop,
                            label = "tapback_option_scale_$emoji"
                        )
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .graphicsLayer {
                                    alpha = appearAlpha.value
                                    val s = appearScale.value * selectScale.value
                                    scaleX = s
                                    scaleY = s
                                }
                                .clip(CircleShape)
                                .clickable {
                                    haptics.tick()
                                    animateDismiss { onReact(emoji) }
                                }
                                .semantics {
                                    contentDescription = if (isSelected) {
                                        "Remove $emoji tapback"
                                    } else {
                                        "React with $emoji"
                                    }
                                }
                                .testTag("tapback_option_$emoji")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = emoji, fontSize = 22.sp)
                            }
                        }
                    }
                }
            }

            // Lifted preview of the tapped message bubble (Telegram context-menu feel)
            val previewTokens = LocalGlassTokens.current
            val previewText = when {
                message.type == Message.TYPE_AUDIO -> "Voice message"
                message.type == Message.TYPE_IMAGE && message.text.isNullOrBlank() -> "Photo"
                message.type == Message.TYPE_POLL -> message.pollQuestion?.takeIf(String::isNotBlank) ?: "Poll"
                else -> message.text.orEmpty().ifBlank { "Message" }
            }
            val previewBubbleShape = com.example.ui.components.rememberTelegramBubbleShape(
                isOwnMessage = isOwnMessage,
                isFirstInCluster = true,
                isLastInCluster = true,
                outerCorner = 18.dp,
                innerCorner = 7.dp,
                tailWidth = 6.dp
            )
            val previewBgBrush = if (isOwnMessage) {
                SolidColor(previewTokens.accentBlue)
            } else {
                SolidColor(
                    when {
                        previewTokens.isOled -> Color(0xFF000000)
                        previewTokens.isDark -> Color(0xFF121212)
                        else -> Color.White
                    }
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val s = 0.96f + (barScale.value - 0.78f).coerceAtLeast(0f) * 0.18f
                        scaleX = s
                        scaleY = s
                    },
                contentAlignment = if (isOwnMessage) Alignment.CenterEnd else Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 280.dp)
                        .shadow(10.dp, previewBubbleShape)
                        .clip(previewBubbleShape)
                        .background(previewBgBrush)
                        .padding(
                            start = if (isOwnMessage) 14.dp else 20.dp,
                            end = if (isOwnMessage) 20.dp else 14.dp,
                            top = 10.dp,
                            bottom = 10.dp
                        )
                ) {
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isOwnMessage) previewTokens.onAccent else previewTokens.textPrimary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Message Actions Card (Telegram-style translucent menu)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 0.8.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(20.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    if (totalReactions > 0 && onInspectReactions != null) {
                        ActionRow(
                            icon = Icons.Rounded.EmojiEmotions,
                            label = "Reactions ($totalReactions)",
                            tint = MaterialTheme.colorScheme.primary,
                            onClick = {
                                haptics.lightTap()
                                onDismiss()
                                onInspectReactions()
                            }
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }

                    ActionRow(
                        icon = Icons.AutoMirrored.Rounded.Reply,
                        label = "Reply",
                        onClick = {
                            haptics.lightTap()
                            onReply()
                            onDismiss()
                        }
                    )

                    if (hasCopyableText && onCopy != null) {
                        ActionRow(
                            icon = Icons.Rounded.ContentCopy,
                            label = copyActionLabel,
                            onClick = {
                                haptics.lightTap()
                                onCopy()
                                onDismiss()
                            }
                        )
                    }

                    if (onForward != null) {
                        ActionRow(
                            icon = Icons.AutoMirrored.Rounded.Forward,
                            label = "Forward",
                            onClick = {
                                haptics.lightTap()
                                onForward()
                                onDismiss()
                            }
                        )
                    }

                    if (onTogglePin != null) {
                        ActionRow(
                            icon = Icons.Rounded.PushPin,
                            label = if (isPinnedInChat) "Unpin" else "Pin",
                            onClick = {
                                haptics.selectionTick()
                                onTogglePin()
                                onDismiss()
                            }
                        )
                    }

                    if (onViewThread != null) {
                        ActionRow(
                            icon = Icons.Rounded.Forum,
                            label = "View thread",
                            onClick = {
                                haptics.lightTap()
                                onViewThread()
                                onDismiss()
                            }
                        )
                    }

                    if (onSetReminder != null) {
                        ActionRow(
                            icon = Icons.Rounded.Alarm,
                            label = "Remind me",
                            onClick = {
                                haptics.lightTap()
                                onSetReminder()
                                onDismiss()
                            }
                        )
                    }

                    if (onSelectMultiple != null) {
                        ActionRow(
                            icon = Icons.Rounded.Checklist,
                            label = "Select messages",
                            onClick = {
                                haptics.selectionTick()
                                onSelectMultiple()
                                onDismiss()
                            }
                        )
                    }

                    if (onToggleStar != null) {
                        ActionRow(
                            icon = if (isStarred) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            label = if (isStarred) "Unstar" else "Star",
                            tint = MaterialTheme.colorScheme.onSurface,
                            onClick = {
                                haptics.selectionTick()
                                onToggleStar()
                                onDismiss()
                            }
                        )
                    }

                    if (isOwnMessage && message.type == Message.TYPE_TEXT) {
                        ActionRow(
                            icon = Icons.Rounded.Edit,
                            label = "Edit",
                            onClick = {
                                haptics.lightTap()
                                onEdit()
                                onDismiss()
                            }
                        )
                    }

                    if (isOwnMessage) {
                        ActionRow(
                            icon = Icons.Rounded.Delete,
                            label = "Delete",
                            tint = MaterialTheme.colorScheme.error,
                            onClick = {
                                haptics.impactMedium()
                                onDelete()
                                onDismiss()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MessageReactionsDetailDialog(
    message: Message,
    currentUserId: String,
    currentUserProfile: UserProfile?,
    peopleMap: Map<String, UserProfile>,
    participantNames: Map<String, String>,
    participantPhotos: Map<String, String>,
    onToggleReaction: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberIosHaptics()
    val reactionsMap = message.reactions.orEmpty()
    val summaries = remember(reactionsMap, currentUserId) {
        message.reactionSummaries(currentUserId = currentUserId)
    }
    var selectedEmojiFilter by remember(message.id) { mutableStateOf<String?>(null) }

    val filteredEntries = remember(summaries, selectedEmojiFilter) {
        val activeSummaries = if (selectedEmojiFilter == null) {
            summaries
        } else {
            summaries.filter { it.emoji == selectedEmojiFilter }
        }
        activeSummaries.flatMap { summary ->
            summary.userIds.map { uid -> uid to summary.emoji }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 0.8.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.extraLarge
                )
                .testTag("reactions_detail_dialog")
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "Reactions (${reactionsMap.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Per-emoji count summary filter tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val allSelected = selectedEmojiFilter == null
                    Surface(
                        shape = CircleShape,
                        color = if (allSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable {
                                haptics.selectionTick()
                                selectedEmojiFilter = null
                            }
                    ) {
                        Text(
                            text = "All ${reactionsMap.size}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (allSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }

                    summaries.forEach { summary ->
                        val selected = selectedEmojiFilter == summary.emoji
                        Surface(
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable {
                                    haptics.selectionTick()
                                    selectedEmojiFilter = if (selected) null else summary.emoji
                                }
                        ) {
                            Text(
                                text = "${summary.emoji} ${summary.count}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(8.dp))

                if (filteredEntries.isEmpty()) {
                    Text(
                        text = "No reactions yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        filteredEntries.forEach { (uid, emoji) ->
                            val isMe = uid == currentUserId
                            val profile = if (isMe) currentUserProfile else peopleMap[uid]
                            val name = if (isMe) {
                                "You"
                            } else {
                                profile?.displayName?.takeIf { it.isNotBlank() }
                                    ?: participantNames[uid]?.takeIf { it.isNotBlank() }
                                    ?: "Member"
                            }
                            val photo = profile?.photoUrl?.takeIf { it.isNotBlank() }
                                ?: participantPhotos[uid]

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .then(
                                        if (isMe) {
                                            Modifier.clickable {
                                                haptics.selectionTick()
                                                onToggleReaction(emoji)
                                            }
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    name = name,
                                    photoUrl = photo,
                                    size = 36.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isMe) {
                                        Text(
                                            text = "Tap to remove",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Text(text = emoji, fontSize = 20.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Close", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = tint
        )
    }
}

internal fun resolveVoiceAudioUrl(message: Message): String? {
    val explicit = message.audioUrl?.trim()?.takeIf {
        it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
    }
    if (explicit != null) return explicit
    return extractRemoteAudioUrl(message.text.orEmpty())
}

internal fun extractRemoteAudioUrl(rawText: String): String? {
    val trimmed = rawText.trim()
    if (trimmed.isEmpty() || trimmed.contains(' ') || trimmed.contains('\n')) return null
    val lower = trimmed.lowercase()
    if (!lower.startsWith("https://") && !lower.startsWith("http://")) return null
    val pathWithoutQuery = lower.substringBefore('?')
    val hasAudioExtension = pathWithoutQuery.endsWith(".m4a") ||
        pathWithoutQuery.endsWith(".aac") ||
        pathWithoutQuery.endsWith(".mp3") ||
        pathWithoutQuery.endsWith(".ogg") ||
        pathWithoutQuery.endsWith(".opus") ||
        pathWithoutQuery.endsWith(".wav") ||
        pathWithoutQuery.endsWith(".3gp")
    val isVoiceStoragePath = (lower.contains("firebasestorage.googleapis.com") ||
        lower.contains(".firebasestorage.app")) &&
        (lower.contains("voice_messages") || hasAudioExtension)
    return if (hasAudioExtension || isVoiceStoragePath) trimmed else null
}

internal fun extractRemoteImageUrl(rawText: String): String? {
    if (extractRemoteAudioUrl(rawText) != null) return null
    val trimmed = rawText.trim()
    if (trimmed.isEmpty() || trimmed.contains(' ') || trimmed.contains('\n')) return null
    val lower = trimmed.lowercase()
    if (!lower.startsWith("https://") && !lower.startsWith("http://")) return null
    val isFirebaseStorage = lower.contains("firebasestorage.googleapis.com") ||
        lower.contains(".firebasestorage.app")
    val pathWithoutQuery = lower.substringBefore('?')
    val hasImageExtension = pathWithoutQuery.endsWith(".jpg") ||
        pathWithoutQuery.endsWith(".jpeg") ||
        pathWithoutQuery.endsWith(".png") ||
        pathWithoutQuery.endsWith(".webp") ||
        pathWithoutQuery.endsWith(".gif")
    return if (isFirebaseStorage || hasImageExtension) trimmed else null
}

