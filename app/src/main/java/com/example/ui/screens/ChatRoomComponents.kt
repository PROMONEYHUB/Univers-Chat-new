package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.abs
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.audio.VoiceNoteRecorder
import com.example.audio.formatDurationSec
import com.example.ui.components.GlassSurface
import com.example.ui.components.IosSearchField
import com.example.ui.components.LocalReduceMotion
import com.example.ui.components.Motion
import com.example.ui.components.UniversMotion
import com.example.ui.components.UserAvatar
import com.example.ui.components.bouncyPressScale
import com.example.ui.components.cinematicBreathing
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.IosIndigo
import com.example.ui.theme.IosRed
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.LocalIsTelegramDark
import com.example.ui.theme.LocalUniversAccent
import com.example.ui.theme.TelegramBlue
import com.example.ui.viewmodel.VoiceUploadState
import kotlinx.coroutines.launch



@Composable
fun ChatRoomSearchBar(
    query: String,
    matchCount: Int,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxWidth()) {
        IosSearchField(
            query = query,
            onQueryChange = onQueryChange,
            placeholder = "Search messages…",
            inputTestTag = "chat_room_search_input",
            matchCount = matchCount,
            showCancelWhenActive = true,
            onCancelClick = onClose,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
fun PinnedMessageBanner(
    senderName: String,
    preview: String,
    onJumpToPinned: () -> Unit,
    onUnpin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current
    val accentPrimary = tokens.accentCyan

    GlassSurface(
        shape = RoundedCornerShape(22.dp),
        blurRadius = 16.dp,
        pressScale = 0.98f,
        onClick = {
            haptics.lightTap()
            onJumpToPinned()
        },
        contentPadding = PaddingValues(start = 12.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("pinned_message_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(accentPrimary)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = null,
                tint = accentPrimary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (senderName.isNotBlank()) "Pinned · $senderName" else "Pinned Message",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accentPrimary
                )
                Text(
                    text = preview.ifBlank { "Media attachment" },
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = {
                    haptics.lightTap()
                    onUnpin()
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("unpin_message_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Unpin message",
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun IosQuickInsertTray(
    visible: Boolean,
    onPickPhoto: () -> Unit,
    onCreatePoll: () -> Unit,
    onRecordVoice: () -> Unit = {},
    onInsertQuickReply: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current
    val iconColor = tokens.textPrimary

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(170, easing = UniversMotion.FluidOutEasing)) +
            expandVertically(tween(220, easing = UniversMotion.FluidOutEasing)),
        exit = fadeOut(tween(130)) +
            shrinkVertically(tween(180, easing = UniversMotion.FluidOutEasing)),
        modifier = modifier
    ) {
        GlassSurface(
            shape = RoundedCornerShape(24.dp),
            blurRadius = 18.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassSurface(
                    shape = CircleShape,
                    enableBlur = false,
                    tintAlpha = if (tokens.isDark) 0.14f else 0.65f,
                    pressScale = 0.94f,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                    onClick = {
                        haptics.lightTap()
                        onPickPhoto()
                    },
                    modifier = Modifier.testTag("attach_photo_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "Attach photo",
                            tint = iconColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Photo",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.textPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                GlassSurface(
                    shape = CircleShape,
                    enableBlur = false,
                    tintAlpha = if (tokens.isDark) 0.14f else 0.65f,
                    pressScale = 0.94f,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                    onClick = {
                        haptics.lightTap()
                        onRecordVoice()
                    }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = iconColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Voice",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.textPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                GlassSurface(
                    shape = CircleShape,
                    enableBlur = false,
                    tintAlpha = if (tokens.isDark) 0.14f else 0.65f,
                    pressScale = 0.94f,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                    onClick = {
                        haptics.lightTap()
                        onCreatePoll()
                    },
                    modifier = Modifier.testTag("create_poll_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Poll,
                            contentDescription = "Create poll",
                            tint = iconColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Poll",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.textPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

/**
 * Floating Univers Glass Capsule Composer Dock:
 * [+ New]  ( Type Message.. )  (Mic)  (Send)
 * Morphs seamlessly into a live 120fps Canvas waveform bar during voice recording.
 */
@Composable
fun IosMessageComposerBar(
    draftText: String,
    onDraftChange: (String) -> Unit,
    canInteract: Boolean,
    isSending: Boolean,
    isTrayOpen: Boolean,
    onToggleTray: () -> Unit,
    onPickPhoto: () -> Unit,
    onOpenPoll: () -> Unit,
    onSend: () -> Unit,
    isRecordingAudio: Boolean = false,
    recordingSeconds: Int = 0,
    recordingAmplitude: Float = 0.2f,
    onStartVoiceRecord: () -> Unit = {},
    onCancelVoiceRecord: () -> Unit = {},
    onSendVoiceRecord: () -> Unit = {},
    onOpenStickers: (() -> Unit)? = null,
    enterKeySends: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsTelegramDark.current
    val haptics = rememberIosHaptics()
    val plusColor = if (isDark) Color.White else Color(0xFF2563EB)
    val sendActiveColor = if (isDark) Color(0xFF2563EB) else Color(0xFF2563EB)
    val hasDraftText = draftText.trim().isNotEmpty()
    val canSendText = canInteract && hasDraftText && !isSending

    val trayIconRotationState = animateFloatAsState(
        targetValue = if (isTrayOpen) 45f else 0f,
        animationSpec = UniversMotion.SnappyFloatSpring,
        label = "new_plus_rotation"
    )
    val sendScaleState = animateFloatAsState(
        targetValue = if (canSendText || isRecordingAudio) 1.02f else 0.98f,
        animationSpec = UniversMotion.SnappyFloatSpring,
        label = "univers_send_scale"
    )
    val smoothAmpState = animateFloatAsState(
        targetValue = recordingAmplitude.coerceIn(0.1f, 1f),
        animationSpec = tween(durationMillis = 90, easing = UniversMotion.FluidOutEasing),
        label = "voice_rec_amp"
    )
    val recFactors = remember {
        floatArrayOf(0.42f, 0.72f, 0.56f, 0.94f, 0.65f, 1.0f, 0.78f, 0.48f, 0.86f, 0.62f, 0.90f, 0.50f)
    }

    val tokens = LocalGlassTokens.current
    val reduceMotion = com.example.ui.components.useReduceMotion()
    val scope = rememberCoroutineScope()
    val circleButtonColor = Color.White.copy(alpha = if (tokens.isDark) 0.10f else 0.35f)
    val inputTextColor = tokens.textPrimary
    val placeholderColor = tokens.textSecondary
    var isInputFocused by remember { mutableStateOf(false) }
    val sendLaunchProgress = remember { androidx.compose.animation.core.Animatable(0f) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        GlassSurface(
            shape = RoundedCornerShape(24.dp),
            blurRadius = 20.dp,
            highlighted = isInputFocused || isRecordingAudio,
            highlightColor = if (isRecordingAudio) IosRed else tokens.accentBlue,
            shadowElevation = 2.dp,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            AnimatedContent(
                targetState = isRecordingAudio,
                transitionSpec = {
                    (fadeIn(tween(180, easing = UniversMotion.FluidOutEasing)) +
                        scaleIn(initialScale = 0.96f, animationSpec = UniversMotion.SnappyFloatSpring)) togetherWith
                        (fadeOut(tween(120)) + scaleOut(targetScale = 0.97f, animationSpec = tween(120)))
                },
                label = "composer_recording_morph"
            ) { recording ->
                if (recording) {
                    val pulseTransition = rememberInfiniteTransition(label = "voice_rec_dot")
                    val dotAlphaState = pulseTransition.animateFloat(
                        initialValue = 0.35f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(550, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "voice_dot_alpha"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                haptics.lightTap()
                                onCancelVoiceRecord()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("cancel_voice_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cancel voice recording",
                                tint = IosRed
                            )
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(22.dp))
                                .background(IosRed.copy(alpha = 0.14f))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FiberManualRecord,
                                contentDescription = null,
                                tint = IosRed,
                                modifier = Modifier
                                    .size(12.dp)
                                    .graphicsLayer { alpha = dotAlphaState.value }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${formatDurationSec(recordingSeconds)} / ${formatDurationSec(VoiceNoteRecorder.MAX_DURATION_SEC)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = IosRed
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Canvas(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(20.dp)
                            ) {
                                val amp = smoothAmpState.value
                                val count = recFactors.size
                                val step = size.width / count
                                val barWidth = (step * 0.52f).coerceIn(2.dp.toPx(), 4.dp.toPx())
                                val centerY = size.height / 2f
                                val barColor = IosRed.copy(alpha = 0.86f)
                                for (idx in 0 until count) {
                                    val wave = ((amp * recFactors[idx]) + if ((recordingSeconds + idx) % 2 == 0) 0.12f else 0.04f)
                                        .coerceIn(0.18f, 1f)
                                    val halfH = (size.height * wave * 0.5f).coerceAtLeast(barWidth * 0.5f)
                                    val x = idx * step + step * 0.5f
                                    drawLine(
                                        color = barColor,
                                        start = Offset(x, centerY - halfH),
                                        end = Offset(x, centerY + halfH),
                                        strokeWidth = barWidth,
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .bouncyPressScale(0.90f)
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptics.success()
                                    onSendVoiceRecord()
                                }
                                .testTag("send_voice_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(tokens.outgoingBubbleTop, tokens.outgoingBubbleBottom)
                                        )
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send voice message",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left attachment / quick panel trigger
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .bouncyPressScale(0.92f)
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(circleButtonColor)
                                .clickable(enabled = canInteract && !isSending) {
                                    haptics.lightTap()
                                    onToggleTray()
                                }
                                .testTag("toggle_quick_tray_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = if (isTrayOpen) "Close quick panel" else "New attachment",
                                tint = plusColor,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer { rotationZ = trayIconRotationState.value }
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        // Center tonal input field
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 40.dp, max = 120.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    if (tokens.isDark) Color(0xFF17253E) else Color(0xFFEDF2F8)
                                )
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (draftText.isEmpty()) {
                                Text(
                                    text = "Message...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = placeholderColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = draftText,
                                onValueChange = { onDraftChange(it.take(2000)) },
                                maxLines = 5,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = inputTextColor
                                ),
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                    imeAction = if (enterKeySends) ImeAction.Send else ImeAction.Default
                                ),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        if (enterKeySends && canSendText) {
                                            onSend()
                                        }
                                    }
                                ),
                                cursorBrush = SolidColor(plusColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { isInputFocused = it.isFocused }
                                    .onPreviewKeyEvent { keyEvent ->
                                        if (enterKeySends &&
                                            keyEvent.type == KeyEventType.KeyDown &&
                                            (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter) &&
                                            !keyEvent.isShiftPressed
                                        ) {
                                            if (canSendText) onSend()
                                            true
                                        } else {
                                            false
                                        }
                                    }
                                    .testTag("message_composer_input")
                            )
                        }

                        if (onOpenStickers != null) {
                            Spacer(modifier = Modifier.width(2.dp))
                            IconButton(
                                onClick = {
                                    haptics.lightTap()
                                    onOpenStickers()
                                },
                                enabled = canInteract && !isSending,
                                modifier = Modifier.testTag("open_sticker_gif_picker_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SentimentSatisfiedAlt,
                                    contentDescription = "Stickers and GIFs",
                                    tint = if (tokens.isDark) tokens.accentCyan else tokens.textSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(6.dp))
                        }

                        // Morphing Mic / Send Action Button with 150ms rotate-and-fade swap
                        AnimatedContent(
                            targetState = canSendText,
                            transitionSpec = {
                                if (reduceMotion) {
                                    fadeIn(Motion.fadeTween()) togetherWith fadeOut(Motion.fadeTween())
                                } else {
                                    (fadeIn(tween(150)) + scaleIn(initialScale = 0.72f, animationSpec = tween(150))) togetherWith
                                        (fadeOut(tween(150)) + scaleOut(targetScale = 0.72f, animationSpec = tween(150)))
                                }
                            },
                            label = "send_mic_morph"
                        ) { showSend ->
                            val swapAngle = if (showSend) 0f else -45f
                            val animatedAngle by animateFloatAsState(
                                targetValue = if (reduceMotion) 0f else swapAngle,
                                animationSpec = tween(150),
                                label = "send_mic_rotate"
                            )
                            if (showSend) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .bouncyPressScale(0.88f)
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(tokens.outgoingBubbleTop, tokens.outgoingBubbleBottom)
                                            )
                                        )
                                        .clickable(enabled = canSendText && !isSending) {
                                            if (!reduceMotion) {
                                                scope.launch {
                                                    sendLaunchProgress.snapTo(0f)
                                                    sendLaunchProgress.animateTo(1f, tween(160, easing = UniversMotion.FluidOutEasing))
                                                    sendLaunchProgress.animateTo(0f, Motion.defaultSpring())
                                                }
                                            }
                                            onSend()
                                        }
                                        .testTag("send_message_button")
                                ) {
                                    if (isSending) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        val kick = sendLaunchProgress.value
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = "Send message",
                                            tint = Color.White,
                                            modifier = Modifier
                                                .size(19.dp)
                                                .graphicsLayer {
                                                    translationX = kick * 6.dp.toPx()
                                                    translationY = -kick * 4.dp.toPx()
                                                    rotationZ = animatedAngle - kick * 18f
                                                    scaleX = 1f + kick * 0.14f
                                                    scaleY = 1f + kick * 0.14f
                                                }
                                        )
                                    }
                                }
                            } else {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .bouncyPressScale(0.90f)
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(circleButtonColor)
                                        .clickable(enabled = canInteract && !isSending) {
                                            haptics.impactMedium()
                                            onStartVoiceRecord()
                                        }
                                        .testTag("record_voice_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Mic,
                                        contentDescription = "Record voice message",
                                        tint = tokens.textPrimary.copy(alpha = 0.85f),
                                        modifier = Modifier
                                            .size(21.dp)
                                            .graphicsLayer {
                                                rotationZ = animatedAngle
                                            }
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

@Composable
fun JumpToLatestButton(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current
    val reduceMotion = com.example.ui.components.useReduceMotion()
    AnimatedVisibility(
        visible = visible,
        enter = if (reduceMotion) {
            fadeIn(Motion.fadeTween())
        } else {
            fadeIn(tween(150, easing = UniversMotion.FluidOutEasing)) +
                scaleIn(initialScale = 0.72f, animationSpec = Motion.Pop)
        },
        exit = if (reduceMotion) {
            fadeOut(Motion.fadeTween())
        } else {
            fadeOut(tween(130)) +
                scaleOut(targetScale = 0.76f, animationSpec = tween(130))
        },
        modifier = modifier
    ) {
        GlassSurface(
            shape = CircleShape,
            blurRadius = 18.dp,
            highlighted = true,
            highlightColor = tokens.accentCyan,
            shadowElevation = 10.dp,
            pressScale = 0.90f,
            contentAlignment = Alignment.Center,
            onClick = {
                haptics.lightTap()
                onClick()
            },
            modifier = Modifier
                .size(48.dp)
                .testTag("jump_to_latest_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Jump to latest messages",
                tint = tokens.textPrimary
            )
        }
    }
}

@Composable
fun ChatRoomEmptyState(
    isSearchFiltered: Boolean,
    searchQuery: String,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassSurface(
            shape = RoundedCornerShape(28.dp),
            blurRadius = 20.dp,
            shadowElevation = 12.dp,
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 26.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                GlassSurface(
                    shape = CircleShape,
                    enableBlur = false,
                    highlighted = true,
                    highlightColor = tokens.accentCyan,
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(62.dp)
                        .cinematicBreathing(minScale = 0.96f, maxScale = 1.04f)
                ) {
                    Icon(
                        imageVector = if (isSearchFiltered) Icons.Rounded.Search else Icons.Rounded.WavingHand,
                        contentDescription = null,
                        tint = tokens.textPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = if (isSearchFiltered) "No messages found" else "No messages yet",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isSearchFiltered) {
                        "Nothing matched \"$searchQuery\" in this chat."
                    } else {
                        "Send a message, photo, or voice note below."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun DayDividerPill(label: String) {
    val tokens = LocalGlassTokens.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = if (tokens.isDark) Color(0xCC111A27) else Color(0xD9FFFFFF),
            shadowElevation = if (tokens.isDark) 2.dp else 3.dp,
            modifier = Modifier.border(0.6.dp, tokens.borderMid, CircleShape)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (tokens.isDark) Color.White.copy(alpha = 0.86f) else Color(0xFF334155),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun TypingWaveDots(
    dotColor: Color,
    dotSize: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val reduceMotion = com.example.ui.components.useReduceMotion()
    val cycleMs = 900 // 260ms up + 260ms down + 380ms rest
    val transition = if (!reduceMotion) rememberInfiniteTransition(label = "typing_wave_dots") else null
    val dotPhases = if (transition != null) {
        listOf(0, 130, 260).map { delayMs ->
            transition.animateFloat(
                initialValue = 0f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = cycleMs
                        0f at 0 using Motion.SoftInOutEasing
                        1f at 260 using Motion.SoftInOutEasing
                        0f at 520 using LinearEasing
                        0f at cycleMs
                    },
                    initialStartOffset = androidx.compose.animation.core.StartOffset(delayMs),
                    repeatMode = RepeatMode.Restart
                ),
                label = "typing_dot_$delayMs"
            )
        }
    } else {
        null
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(3) { idx ->
            val phaseState = dotPhases?.get(idx)
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .graphicsLayer {
                        val factor = phaseState?.value ?: 0f
                        translationY = -factor * 5.dp.toPx()
                        alpha = if (phaseState != null) 0.45f + (factor * 0.55f) else 0.72f
                    }
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
    }
}

@Composable
fun TypingIndicatorBubble(
    typerNames: List<String>,
    typerPhotoUrl: String?,
    isGroup: Boolean,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val reduceMotion = com.example.ui.components.useReduceMotion()
    val enterScale = remember { Animatable(if (reduceMotion) 1f else 0.84f) }
    val enterAlpha = remember { Animatable(if (reduceMotion) 1f else 0f) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (!reduceMotion) {
            enterAlpha.animateTo(1f, Motion.fadeTween())
            enterScale.animateTo(1f, Motion.Press)
        } else {
            enterAlpha.animateTo(1f, Motion.fadeTween())
            enterScale.snapTo(1f)
        }
    }

    val label = when {
        typerNames.isEmpty() -> "typing..."
        !isGroup -> "typing..."
        typerNames.size == 1 -> "${typerNames[0]} is typing..."
        typerNames.size == 2 -> "${typerNames[0]} and ${typerNames[1]} are typing..."
        else -> "${typerNames[0]}, ${typerNames[1]} +${typerNames.size - 2} typing..."
    }
    val bubbleShape = com.example.ui.components.rememberTelegramBubbleShape(
        isOwnMessage = false,
        isFirstInCluster = true,
        isLastInCluster = true,
        outerCorner = 19.dp,
        innerCorner = 7.dp,
        tailWidth = 6.dp
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .graphicsLayer {
                alpha = enterAlpha.value
                val s = enterScale.value
                scaleX = s
                scaleY = s
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 1f)
            }
            .semantics(mergeDescendants = true) {
                contentDescription = label
            }
            .testTag("typing_indicator_bubble"),
        verticalAlignment = Alignment.Bottom
    ) {
        UserAvatar(
            name = typerNames.firstOrNull().orEmpty().ifBlank { "Member" },
            photoUrl = typerPhotoUrl,
            size = 32.dp
        )
        Spacer(modifier = Modifier.width(6.dp))
        Surface(
            shape = bubbleShape,
            color = if (tokens.isDark) Color(0xFF182232) else Color.White,
            shadowElevation = if (tokens.isDark) 1.dp else 2.dp,
            modifier = Modifier.border(0.6.dp, tokens.borderMid, bubbleShape)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(start = 19.dp, end = 14.dp, top = 11.dp, bottom = 11.dp)
            ) {
                TypingWaveDots(
                    dotColor = tokens.accentCyan,
                    dotSize = 7.5.dp
                )
                if (isGroup && typerNames.isNotEmpty()) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = tokens.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Horizontal left swipe-to-reply gesture wrapper:
 * - Activates after 14dp horizontal left drag; cancels if vertical movement exceeds 14dp.
 * - Threshold is 64dp; past threshold, drag rubber-bands with dimension = 220f.
 * - Reply icon scales 0.4 -> 1.0 and fades in proportionally to progress.
 * - Fires ONE haptics.tick() when crossing the threshold.
 * - Bubble snaps back with Motion.Press spring on release.
 */
@Composable
fun SwipeToReplyContainer(
    onReply: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val haptics = com.example.ui.components.rememberMotionHaptics()
    val reduceMotion = com.example.ui.components.useReduceMotion()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val activateSlopPx = with(density) { 14.dp.toPx() }
    val thresholdPx = with(density) { 64.dp.toPx() }
    val offsetX = remember { Animatable(0f) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(onReply, reduceMotion, activateSlopPx, thresholdPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var totalDx = 0f
                    var totalDy = 0f
                    var active = false
                    var crossedThreshold = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            break
                        }
                        val delta = change.positionChange()
                        totalDx += delta.x
                        totalDy += delta.y

                        if (!active) {
                            if (abs(totalDy) > activateSlopPx) {
                                // Cancel so vertical LazyColumn scroll stays crisp
                                break
                            }
                            if (totalDx < -activateSlopPx) {
                                active = true
                            }
                        }

                        if (active) {
                            change.consume()
                            val rawLeft = totalDx.coerceAtMost(0f)
                            val mag = -rawLeft
                            val visualOffset = if (mag <= thresholdPx) {
                                rawLeft
                            } else {
                                val overshoot = mag - thresholdPx
                                -(thresholdPx + Motion.rubberband(overshoot, dimension = 220f))
                            }
                            val nowCrossed = mag >= thresholdPx
                            if (nowCrossed && !crossedThreshold) {
                                haptics.tick()
                            }
                            crossedThreshold = nowCrossed
                            scope.launch { offsetX.snapTo(visualOffset) }
                        }
                    }

                    if (active) {
                        if (crossedThreshold) {
                            onReply()
                        }
                        scope.launch {
                            if (reduceMotion) {
                                offsetX.snapTo(0f)
                            } else {
                                offsetX.animateTo(0f, animationSpec = Motion.Press)
                            }
                        }
                    }
                }
            }
    ) {
        // Reply icon anchored at end, revealed as bubble drags left
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 18.dp)
                .size(34.dp)
                .graphicsLayer {
                    val progress = ((-offsetX.value) / thresholdPx).coerceIn(0f, 1f)
                    alpha = progress
                    val iconScale = 0.4f + (0.6f * progress)
                    scaleX = iconScale
                    scaleY = iconScale
                }
                .clip(CircleShape)
                .background(tokens.accentBlue.copy(alpha = 0.16f))
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Reply,
                contentDescription = "Reply",
                tint = if (tokens.isDark) tokens.accentCyan else tokens.accentBlue,
                modifier = Modifier.size(18.dp)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationX = offsetX.value
                }
        ) {
            content()
        }
    }
}

@Composable
fun VoiceUploadStatusStrip(
    state: VoiceUploadState,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = when (state) {
            is VoiceUploadState.Error -> MaterialTheme.colorScheme.errorContainer
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)
        },
        modifier = modifier
            .fillMaxWidth()
            .testTag("voice_upload_status_strip")
    ) {
        Column {
            HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outlineVariant)
            when (state) {
                is VoiceUploadState.Uploading -> {
                    val percent = (state.progress * 100f).toInt().coerceIn(0, 100)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = TelegramBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (percent > 0) {
                                    "Uploading voice (${formatDurationSec(state.durationSec)})… $percent%"
                                } else {
                                    "Uploading voice (${formatDurationSec(state.durationSec)})…"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            if (state.progress > 0f) {
                                LinearProgressIndicator(
                                    progress = { state.progress.coerceIn(0f, 1f) },
                                    color = TelegramBlue,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = TelegramBlue,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(CircleShape)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                            onClick = onCancel,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("cancel_voice_upload_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cancel voice upload",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                is VoiceUploadState.Error -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onRetry,
                            modifier = Modifier.testTag("retry_voice_upload_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Retry",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        IconButton(
                            onClick = onCancel,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("dismiss_voice_upload_error_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss upload error",
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
                VoiceUploadState.Idle -> Unit
            }
        }
    }
}

