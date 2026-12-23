package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AddIcCall
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.VoiceNotePlayer
import com.example.audio.VoiceNoteRecorder
import com.example.audio.VoicePlaybackState
import com.example.crypto.E2eeKeyManager
import com.example.crypto.SignalProtocolEngine
import com.example.data.model.CallTarget
import com.example.data.model.Conversation
import com.example.data.model.Message
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.toMillisSafe
import com.example.ui.components.GlassSurface
import com.example.ui.components.ImageUtils
import com.example.ui.components.Motion
import com.example.ui.components.UniversChatRoomSkeletonLoading
import com.example.ui.components.UniversMotion
import com.example.ui.components.UserAvatar
import com.example.ui.components.bouncyPressScale
import com.example.ui.components.formatDayHeader
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.iosSwipeBack
import com.example.ui.components.isSameCalendarDay
import com.example.ui.components.rememberIosHaptics
import com.example.ui.components.sharedChatAvatar
import com.example.ui.components.sharedChatTitle
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.LocalIsTelegramDark
import com.example.ui.theme.LocalUniversAccent
import com.example.ui.theme.TelegramGreen
import com.example.ui.viewmodel.ChatRoomViewModel
import com.example.ui.viewmodel.VoiceUploadState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

@Immutable
private data class PreparedChatRoomRow(
    val key: String,
    val contentType: String,
    val originalMessage: Message,
    val displayMessage: Message,
    val isOwnMessage: Boolean,
    val isRead: Boolean,
    val isDelivered: Boolean = false,
    val showDayHeader: Boolean,
    val dayHeaderLabel: String,
    val isFirstInCluster: Boolean,
    val isLastInCluster: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatRoomScreen(
    viewModel: ChatRoomViewModel,
    currentUserProfile: UserProfile?,
    allPeople: List<UserProfile>,
    readReceiptsEnabled: Boolean,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onStartCall: (target: CallTarget, isVideoCall: Boolean) -> Unit = { _, _ -> },
    allConversations: List<Conversation> = emptyList(),
    blockedUserIds: Set<String> = emptySet(),
    onTogglePinConversation: (Conversation) -> Unit = {},
    onToggleMuteConversation: (Conversation) -> Unit = {},
    showNotificationPreview: Boolean = true,
    onToggleNotificationPreview: (Boolean) -> Unit = {},
    isConversationHidden: Boolean = false,
    onToggleHideConversation: (Boolean) -> Unit = {},
    voicePlaybackSpeed: Float = 1.0f,
    onVoicePlaybackSpeedChanged: (Float) -> Unit = {},
    onToggleBlockUser: (targetUserId: String, blocked: Boolean) -> Unit = { _, _ -> },
    onOpenUserProfile: ((String) -> Unit)? = null,
    linkPreviewsEnabled: Boolean = true,
    enterKeySends: Boolean = false,
    typingIndicatorEnabled: Boolean = true,
    initialDraftText: String = "",
    onDraftTextChanged: (String) -> Unit = {},
    chatWallpaper: String? = null,
    onChatWallpaperChanged: (String?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val haptics = rememberIosHaptics()
    val scope = rememberCoroutineScope()
    val isDark = LocalIsTelegramDark.current
    val accent = LocalUniversAccent.current
    val accentPrimary = accent.primary(isDark)

    val conversationState by viewModel.conversationState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val hasMoreMessages by viewModel.hasMoreMessages.collectAsStateWithLifecycle()
    val replyingTo by viewModel.replyingTo.collectAsStateWithLifecycle()
    val editingMessage by viewModel.editingMessage.collectAsStateWithLifecycle()
    val isSending by viewModel.isSending.collectAsStateWithLifecycle()
    val errorBanner by viewModel.errorBanner.collectAsStateWithLifecycle()
    val failedMessageIds by viewModel.failedMessageIds.collectAsStateWithLifecycle()
    val voiceUploadState by viewModel.voiceUploadState.collectAsStateWithLifecycle()

    var draftText by rememberSaveable(viewModel.conversationId) { mutableStateOf(initialDraftText) }
    LaunchedEffect(viewModel.conversationId, initialDraftText) {
        if (draftText.isEmpty() && initialDraftText.isNotEmpty() && editingMessage == null) {
            draftText = initialDraftText
        }
    }
    var selectedMessageForActions by remember { mutableStateOf<Message?>(null) }
    var reactionDetailsMessageId by remember { mutableStateOf<String?>(null) }
    var messageToForward by remember { mutableStateOf<Message?>(null) }
    var lightboxState by remember { mutableStateOf<Triple<Bitmap, String, String>?>(null) }
    var showPollDialog by remember { mutableStateOf(false) }
    var showStickerGifPicker by remember { mutableStateOf(false) }
    var showGroupInfoDialog by remember { mutableStateOf(false) }
    var showDirectInfoDialog by remember { mutableStateOf(false) }
    var showGalleryDialog by remember { mutableStateOf(false) }
    var showDisappearingDialog by remember { mutableStateOf(false) }
    var showWallpaperDialog by remember { mutableStateOf(false) }
    var showE2eeSafetyDialog by remember { mutableStateOf(false) }
    var showSearchBar by rememberSaveable(viewModel.conversationId) { mutableStateOf(false) }
    var inChatSearchQuery by rememberSaveable(viewModel.conversationId) { mutableStateOf("") }
    var expiryTickMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        com.example.privacy.StarredMessagesStore.ensureLoaded(context)
    }
    val allStarredItems by com.example.privacy.StarredMessagesStore.items.collectAsStateWithLifecycle()
    val starredMessageIds = remember(allStarredItems, viewModel.conversationId) {
        allStarredItems.filter { it.conversationId == viewModel.conversationId }
            .map { it.messageId }
            .toSet()
    }

    LaunchedEffect(typingIndicatorEnabled) {
        if (!typingIndicatorEnabled) {
            viewModel.clearTypingStatus()
        }
    }
    var isTrayOpen by remember { mutableStateOf(false) }
    var firstMessageFlying by remember(viewModel.conversationId) { mutableStateOf(false) }
    var pendingGroupCallVideo by remember { mutableStateOf<Boolean?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    val voiceRecorder = remember(context) { VoiceNoteRecorder(context) }
    val voicePlayer = remember(context) { VoiceNotePlayer(context) }
    var isRecordingAudio by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var recordingAmplitude by remember { mutableFloatStateOf(0.18f) }

    val onToggleVoicePlaybackAction = remember(voicePlayer) {
        { voiceMsg: Message ->
            val remoteUrl = resolveVoiceAudioUrl(voiceMsg)
            val encoded = voiceMsg.audioBase64
            if (!remoteUrl.isNullOrBlank() || !encoded.isNullOrBlank()) {
                voicePlayer.togglePlayback(
                    messageId = voiceMsg.id.orEmpty(),
                    audioUrl = remoteUrl,
                    audioBase64 = encoded
                )
            }
        }
    }
    val onCycleVoiceSpeedAction = remember(voicePlayer, onVoicePlaybackSpeedChanged) {
        {
            val next = voicePlayer.cycleSpeed()
            onVoicePlaybackSpeedChanged(next)
        }
    }
    val onSeekVoiceAction = remember(voicePlayer) {
        { voiceMsg: Message, fraction: Float ->
            val msgId = voiceMsg.id.orEmpty()
            if (msgId.isNotBlank()) {
                voicePlayer.seekTo(msgId, fraction)
            }
        }
    }

    LaunchedEffect(voicePlaybackSpeed) {
        voicePlayer.setSpeed(voicePlaybackSpeed)
    }

    LaunchedEffect(voicePlayer) {
        voicePlayer.state
            .map { it.errorMessage }
            .distinctUntilChanged()
            .collect { err ->
                if (!err.isNullOrBlank()) {
                    Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                }
            }
    }

    DisposableEffect(viewModel.conversationId) {
        onDispose {
            viewModel.clearTypingStatus()
            voiceRecorder.cancel()
            voicePlayer.release()
        }
    }

    var isConnectingColdStart by remember { mutableStateOf(false) }
    LaunchedEffect(messagesState) {
        if (messagesState is UiState.Loading) {
            delay(3000)
            if (messagesState is UiState.Loading) {
                isConnectingColdStart = true
            }
        } else {
            isConnectingColdStart = false
        }
    }

    val conversation = (conversationState as? UiState.Success)?.data
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val peopleMap = remember(allPeople) {
        allPeople.mapNotNull { p -> p.userId?.takeIf(String::isNotBlank)?.let { it to p } }.toMap()
    }
    val otherId = conversation?.otherParticipantId(viewModel.currentUserId)
    val otherProfile = remember(otherId, allPeople) {
        otherId?.let { id -> allPeople.firstOrNull { it.userId == id } }
    }
    val isGroup = conversation?.type == Conversation.TYPE_GROUP
    val isSelfChat = !isGroup && (conversation?.members?.distinct()?.size ?: 0) <= 1
    val peerE2eeKey = if (!isGroup) {
        (if (isSelfChat) currentUserProfile?.e2eeIdentityKey else otherProfile?.e2eeIdentityKey)
            ?.takeIf { it.isNotBlank() }
    } else {
        null
    }
    val isE2eeActive = !isGroup && !peerE2eeKey.isNullOrBlank()

    LaunchedEffect(conversation, currentUserProfile, peerE2eeKey, linkPreviewsEnabled) {
        viewModel.updateOutboxContext(
            conversation = conversation,
            senderProfile = currentUserProfile,
            peerE2eeKey = peerE2eeKey,
            linkPreviewsEnabled = linkPreviewsEnabled
        )
    }

    val hasExpiringMessages = (conversation?.disappearingDurationMs ?: 0L) > 0L ||
        messages.any { it.expiresAt != null }
    LaunchedEffect(hasExpiringMessages, viewModel.conversationId) {
        if (!hasExpiringMessages) return@LaunchedEffect
        while (true) {
            expiryTickMs = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    val liveMessages = remember(messages, expiryTickMs) {
        messages.filterNot { msg ->
            com.example.privacy.isMessageExpired(msg.expiresAt?.toMillisSafe(), expiryTickMs)
        }
    }

    val photoMessages = remember(liveMessages) {
        liveMessages.filter { it.type == Message.TYPE_IMAGE && !it.imageBase64.isNullOrBlank() }
    }
    val filteredMessages = remember(liveMessages, showSearchBar, inChatSearchQuery) {
        if (!showSearchBar || inChatSearchQuery.isBlank()) liveMessages
        else liveMessages.filter { msg ->
            msg.text.orEmpty().contains(inChatSearchQuery, ignoreCase = true) ||
                msg.senderName.orEmpty().contains(inChatSearchQuery, ignoreCase = true) ||
                (msg.pollQuestion?.contains(inChatSearchQuery, ignoreCase = true) == true) ||
                msg.pollOptions.orEmpty().any { it.contains(inChatSearchQuery, ignoreCase = true) }
        }
    }

    // Stabilized sender identity snapshot: synchronous on frame 1 (no empty flash),
    // and only updates when displayName or photoUrl changes.
    // Presence heartbeats (lastSeenAt and isOnline) will NEVER trigger preparedRows recomputation.
    val stabilizedSenderIdentities = remember(
        currentUserProfile?.userId,
        currentUserProfile?.displayName,
        currentUserProfile?.photoUrl,
        allPeople
    ) {
        val nextMap = mutableMapOf<String, Pair<String, String>>()
        currentUserProfile?.userId?.takeIf { it.isNotBlank() }?.let { uid ->
            nextMap[uid] = Pair(currentUserProfile.displayName.orEmpty(), currentUserProfile.photoUrl.orEmpty())
        }
        allPeople.forEach { p ->
            val uid = p.userId?.takeIf { it.isNotBlank() } ?: return@forEach
            nextMap[uid] = Pair(p.displayName.orEmpty(), p.photoUrl.orEmpty())
        }
        nextMap
    }

    val preparedRows = remember(
        filteredMessages,
        stabilizedSenderIdentities,
        conversation?.lastReadAt,
        conversation?.members,
        viewModel.currentUserId
    ) {
        val seenKeys = HashSet<String>(filteredMessages.size)
        filteredMessages.mapIndexed { index, msg ->
            val prev = filteredMessages.getOrNull(index - 1)
            val next = filteredMessages.getOrNull(index + 1)
            val showDayHeader = prev == null || !isSameCalendarDay(prev.createdAt, msg.createdAt)
            val isFirstInCluster = showDayHeader || !areClusteredMessages(prev, msg)
            val isLastInCluster = next == null ||
                !isSameCalendarDay(msg.createdAt, next.createdAt) ||
                !areClusteredMessages(msg, next)
            val dayHeaderLabel = formatDayHeader(msg.createdAt)
            val msgSenderId = msg.senderId.orEmpty()
            val msgSenderName = msg.senderName.orEmpty()
            val msgSenderPhoto = msg.senderPhotoUrl.orEmpty()
            val isOwn = msgSenderId == viewModel.currentUserId
            val senderInfo = stabilizedSenderIdentities[msgSenderId]
            val displayMsg = if (senderInfo != null) {
                val resolvedName = senderInfo.first.ifBlank { msgSenderName }
                val resolvedPhoto = senderInfo.second.ifBlank { msgSenderPhoto }
                if (resolvedName != msgSenderName || resolvedPhoto != msgSenderPhoto) {
                    msg.copy(senderName = resolvedName, senderPhotoUrl = resolvedPhoto)
                } else {
                    msg
                }
            } else {
                msg
            }
            val isRead = conversation?.isMessageReadByOthers(
                message = msg,
                currentUserId = viewModel.currentUserId
            ) == true
            val isDelivered = isRead || msg.deliveredTo.orEmpty().any { it.key != viewModel.currentUserId }
            val baseType = when {
                msg.type == Message.TYPE_SYSTEM -> "system"
                msg.type == Message.TYPE_AUDIO || resolveVoiceAudioUrl(msg) != null -> "audio"
                msg.type == Message.TYPE_IMAGE || !msg.imageBase64.isNullOrBlank() -> "image"
                msg.type == Message.TYPE_POLL -> "poll"
                else -> "text"
            }
            val baseKey = msg.id?.takeIf { it.isNotBlank() } ?: "room_msg_$index"
            var uniqueKey = baseKey
            if (!seenKeys.add(uniqueKey)) {
                uniqueKey = "${baseKey}_$index"
                seenKeys.add(uniqueKey)
            }
            PreparedChatRoomRow(
                key = uniqueKey,
                contentType = if (showDayHeader) "${baseType}_hdr" else baseType,
                originalMessage = msg,
                displayMessage = displayMsg,
                isOwnMessage = isOwn,
                isRead = isRead,
                isDelivered = isDelivered,
                showDayHeader = showDayHeader,
                dayHeaderLabel = dayHeaderLabel,
                isFirstInCluster = isFirstInCluster,
                isLastInCluster = isLastInCluster
            )
        }
    }

    val listState = rememberLazyListState()
    val isNearBottom by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val total = layoutInfo.totalItemsCount
            if (total == 0) {
                true
            } else {
                val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisible >= total - 3 || !listState.canScrollForward
            }
        }
    }
    val showJumpToBottom by remember(preparedRows.size) {
        derivedStateOf {
            preparedRows.isNotEmpty() && listState.canScrollForward && !isNearBottom
        }
    }
    var hasCompletedInitialScroll by remember(viewModel.conversationId) { mutableStateOf(false) }
    val initialMessageKeys = remember(viewModel.conversationId) { mutableSetOf<String>() }
    var hasCapturedInitialKeys by remember(viewModel.conversationId) { mutableStateOf(false) }
    LaunchedEffect(messagesState is UiState.Success, preparedRows) {
        if (!hasCapturedInitialKeys && messagesState is UiState.Success) {
            preparedRows.forEach { initialMessageKeys.add(it.key) }
            hasCapturedInitialKeys = true
        }
    }
    val shouldLoadMore by remember(preparedRows.size, hasMoreMessages) {
        derivedStateOf {
            val firstVisible = listState.firstVisibleItemIndex
            hasCompletedInitialScroll &&
                hasMoreMessages &&
                firstVisible <= 3 &&
                !listState.isScrollInProgress
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            viewModel.loadMoreMessages()
        }
    }
    val floatingDateLabel by remember(preparedRows) {
        derivedStateOf {
            if (!listState.isScrollInProgress || preparedRows.size < 8) {
                null
            } else {
                val idx = listState.firstVisibleItemIndex.coerceIn(0, preparedRows.lastIndex)
                preparedRows[idx].dayHeaderLabel
            }
        }
    }

    val beginVoiceRecording: () -> Unit = {
        voicePlayer.stop()
        voiceRecorder.start()
            .onSuccess {
                isTrayOpen = false
                recordingSeconds = 0
                isRecordingAudio = true
            }
            .onFailure { err ->
                isRecordingAudio = false
                Toast.makeText(
                    context,
                    err.localizedMessage ?: "Microphone unavailable",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    val finishAndSendVoiceRecording: () -> Unit = {
        val conv = conversation
        val profile = currentUserProfile
        isRecordingAudio = false
        recordingAmplitude = 0.15f
        val recordedResult = voiceRecorder.stopRecording()
        if (conv != null && profile != null) {
            recordedResult.onSuccess { recorded ->
                viewModel.uploadAndSendVoiceNote(conv, profile, recorded)
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    err.localizedMessage ?: "Voice recording too short",
                    Toast.LENGTH_SHORT
                ).show()
            }
        } else {
            recordedResult.getOrNull()?.file?.delete()
        }
    }

    LaunchedEffect(isRecordingAudio) {
        if (isRecordingAudio) {
            var elapsedMs = 0L
            while (isRecordingAudio && recordingSeconds < VoiceNoteRecorder.MAX_DURATION_SEC) {
                delay(100L)
                elapsedMs += 100L
                recordingAmplitude = voiceRecorder.currentNormalizedAmplitude()
                recordingSeconds = (elapsedMs / 1000L).toInt()
            }
            if (isRecordingAudio && recordingSeconds >= VoiceNoteRecorder.MAX_DURATION_SEC) {
                finishAndSendVoiceRecording()
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            beginVoiceRecording()
        } else {
            Toast.makeText(context, "Microphone permission is needed for voice messages.", Toast.LENGTH_SHORT).show()
        }
    }

    val requestStartVoiceRecording: () -> Unit = {
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            beginVoiceRecording()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && conversation != null && currentUserProfile != null) {
            scope.launch {
                val base64 = withContext(Dispatchers.IO) {
                    ImageUtils.encodeUriToCompressedBase64(context, uri)
                }
                if (base64 == null) {
                    Toast.makeText(context, "Could not process selected photo.", Toast.LENGTH_SHORT).show()
                } else {
                    val caption = draftText
                    haptics.success()
                    viewModel.sendImage(conversation, currentUserProfile, caption, base64) {
                        draftText = ""
                        isTrayOpen = false
                    }
                }
            }
        }
    }

    LaunchedEffect(editingMessage?.id) {
        editingMessage?.let { draftText = it.text.orEmpty() }
    }

    var previousRoomMessageCount by remember(viewModel.conversationId) { mutableIntStateOf(0) }
    var previousLastRowKey by remember(viewModel.conversationId) { mutableStateOf<String?>(null) }
    LaunchedEffect(conversation?.id, preparedRows.size, conversation?.lastMessageAt, readReceiptsEnabled) {
        if (conversation != null) {
            viewModel.markRead(conversation, sendReadReceipt = readReceiptsEnabled)
        }
        val count = preparedRows.size
        if (count > 0 && !showSearchBar) {
            val lastRow = preparedRows.last()
            val isInitialLoad = previousRoomMessageCount == 0
            val hasNewTailMessage = lastRow.key != previousLastRowKey
            val shouldAutoScroll = isInitialLoad || (hasNewTailMessage && (isNearBottom || lastRow.isOwnMessage))
            if (shouldAutoScroll) {
                val targetIndex = count - 1
                if (isInitialLoad || abs(targetIndex - listState.firstVisibleItemIndex) > 40) {
                    listState.scrollToItem(targetIndex)
                } else {
                    listState.animateScrollToItem(targetIndex)
                }
            }
            if (isInitialLoad) {
                hasCompletedInitialScroll = true
            }
            previousLastRowKey = lastRow.key
        }
        previousRoomMessageCount = count
    }

    val isOtherBlocked = !isGroup && !isSelfChat && otherId != null && otherId in blockedUserIds
    val canCallInThread = conversation != null && !isSelfChat && !isOtherBlocked &&
        conversation.members.orEmpty().any { it != viewModel.currentUserId }
    val title = if (!isGroup && !isSelfChat) {
        otherProfile?.displayName?.takeIf { it.isNotBlank() }
            ?: conversation?.displayTitleFor(viewModel.currentUserId)
            ?: "Chat"
    } else {
        conversation?.displayTitleFor(viewModel.currentUserId) ?: "Chat"
    }
    LaunchedEffect(isOtherBlocked) {
        if (isOtherBlocked) viewModel.clearTypingStatus()
    }

    val triggerCall: (Boolean) -> Unit = { isVideo ->
        val conv = conversation
        if (conv != null) {
            if (isGroup) {
                pendingGroupCallVideo = isVideo
            } else if (otherId != null) {
                val peerName = otherProfile?.displayName?.takeIf { it.isNotBlank() }
                    ?: conv.participantNames?.get(otherId)?.takeIf { it.isNotBlank() }
                    ?: title
                val peerPhoto = otherProfile?.photoUrl?.takeIf { it.isNotBlank() }
                    ?: conv.participantPhotos?.get(otherId)
                onStartCall(
                    CallTarget(
                        userId = otherId,
                        displayName = peerName,
                        photoUrl = peerPhoto,
                        conversationId = conv.id.orEmpty()
                    ),
                    isVideo
                )
            }
        }
    }

    val tokens = LocalGlassTokens.current
    val headerTextColor = tokens.textPrimary
    val headerActionTint = tokens.textPrimary

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .iosSwipeBack(enabled = showBackButton, onBack = onBack),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            ) {
                val topBarBg = tokens.canvasBase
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
                            .padding(
                                start = if (showBackButton) 4.dp else 14.dp,
                                end = 4.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showBackButton) {
                            IconButton(
                                onClick = {
                                    haptics.lightTap()
                                    onBack()
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("chat_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back to chats",
                                    tint = headerTextColor
                                )
                            }
                        }

                        ChatRoomHeaderIdentityRow(
                            conversationId = viewModel.conversationId,
                            currentUserId = viewModel.currentUserId,
                            title = title,
                            headerTextColor = headerTextColor,
                            conversation = conversation,
                            otherId = otherId,
                            otherProfile = otherProfile,
                            peopleMap = peopleMap,
                            blockedUserIds = blockedUserIds,
                            isGroup = isGroup,
                            isSelfChat = isSelfChat,
                            isOtherBlocked = isOtherBlocked,
                            isConnectingColdStart = isConnectingColdStart,
                            onClick = {
                                haptics.lightTap()
                                when {
                                    isGroup -> showGroupInfoDialog = true
                                    !isSelfChat && otherId != null && onOpenUserProfile != null -> onOpenUserProfile(otherId)
                                    else -> showDirectInfoDialog = true
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )

                        val activeTimerOption = com.example.privacy.DisappearingOption
                            .fromDurationMs(conversation?.disappearingDurationMs)
                        if (activeTimerOption.shortBadge.isNotEmpty()) {
                            Surface(
                                shape = CircleShape,
                                color = tokens.accentBlue.copy(alpha = 0.14f),
                                onClick = {
                                    haptics.lightTap()
                                    showDisappearingDialog = true
                                },
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .testTag("chat_header_timer_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Timer,
                                        contentDescription = "Disappearing messages active",
                                        tint = tokens.accentBlue,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = activeTimerOption.shortBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tokens.accentBlue
                                    )
                                }
                            }
                        }

                        if (canCallInThread) {
                            IconButton(
                                onClick = {
                                    haptics.lightTap()
                                    triggerCall(true)
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("video_call_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Videocam,
                                    contentDescription = "Video call",
                                    tint = headerActionTint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    haptics.lightTap()
                                    triggerCall(false)
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("voice_call_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AddIcCall,
                                    contentDescription = "Voice call",
                                    tint = headerActionTint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Box {
                            IconButton(
                                onClick = {
                                    haptics.lightTap()
                                    showOverflowMenu = true
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("chat_overflow_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "More options",
                                    tint = headerActionTint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(if (showSearchBar) "Close Search" else "Search") },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        if (showSearchBar) {
                                            showSearchBar = false
                                            inChatSearchQuery = ""
                                        } else {
                                            showSearchBar = true
                                        }
                                    }
                                )
                                if (conversation != null) {
                                    val isMuted = conversation.isMutedBy(viewModel.currentUserId)
                                    DropdownMenuItem(
                                        text = { Text(if (isMuted) "Unmute" else "Mute notifications") },
                                        leadingIcon = {
                                            Icon(
                                                if (isMuted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            onToggleMuteConversation(conversation)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (showNotificationPreview) {
                                                    "Hide notification preview"
                                                } else {
                                                    "Show notification preview"
                                                }
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                if (showNotificationPreview) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            onToggleNotificationPreview(!showNotificationPreview)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (isConversationHidden) "Unhide chat" else "Hide & lock chat"
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                if (isConversationHidden) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            onToggleHideConversation(!isConversationHidden)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Media, links & voice") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            showGalleryDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            val label = com.example.privacy.DisappearingOption
                                                .fromDurationMs(conversation.disappearingDurationMs)
                                                .let { if (it.shortBadge.isNotEmpty()) "Disappearing (${it.shortBadge})" else "Disappearing messages" }
                                            Text(label)
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Timer, contentDescription = null)
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            showDisappearingDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Chat wallpaper") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Wallpaper, contentDescription = null)
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            showWallpaperDialog = true
                                        }
                                    )
                                    if (!isGroup && !isSelfChat && otherId != null && onOpenUserProfile != null) {
                                        DropdownMenuItem(
                                            text = { Text("View Profile") },
                                            leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                onOpenUserProfile(otherId)
                                            }
                                        )
                                    }
                                    if (isE2eeActive) {
                                        DropdownMenuItem(
                                            text = { Text("Encryption & Safety Number") },
                                            leadingIcon = { Icon(Icons.Rounded.VerifiedUser, contentDescription = null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                showE2eeSafetyDialog = true
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(if (isGroup) "Group Info" else "Chat Info & Media") },
                                        leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            if (isGroup) showGroupInfoDialog = true else showDirectInfoDialog = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(
                        thickness = 0.6.dp,
                        color = tokens.borderMid
                    )
                }
                AnimatedVisibility(visible = showSearchBar) {
                    ChatRoomSearchBar(
                        query = inChatSearchQuery,
                        matchCount = filteredMessages.size,
                        onQueryChange = { inChatSearchQuery = it },
                        onClose = {
                            showSearchBar = false
                            inChatSearchQuery = ""
                        }
                    )
                }

                AnimatedVisibility(
                    visible = conversation != null && !conversation.pinnedMessageId.isNullOrBlank(),
                    enter = fadeIn(tween(180, easing = UniversMotion.FluidOutEasing)) +
                        expandVertically(tween(220, easing = UniversMotion.FluidOutEasing)),
                    exit = fadeOut(tween(140)) +
                        shrinkVertically(tween(180, easing = UniversMotion.FluidOutEasing))
                ) {
                    if (conversation != null && !conversation.pinnedMessageId.isNullOrBlank()) {
                        PinnedMessageBanner(
                            senderName = conversation.pinnedMessageSenderName.orEmpty(),
                            preview = conversation.pinnedMessagePreview.orEmpty(),
                            onJumpToPinned = {
                                val idx = filteredMessages.indexOfFirst { it.id == conversation.pinnedMessageId }
                                if (idx >= 0) {
                                    scope.launch { listState.animateScrollToItem(idx) }
                                } else {
                                    Toast.makeText(context, "Pinned message is not in current view.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onUnpin = {
                                viewModel.pinOrUnpinMessage(conversation, null)
                            }
                        )
                    }
                }

                AnimatedVisibility(visible = errorBanner != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = errorBanner.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            val retryTargetId = failedMessageIds.lastOrNull()
                            val convForRetry = conversation
                            val profileForRetry = currentUserProfile
                            if (retryTargetId != null && convForRetry != null && profileForRetry != null) {
                                TextButton(
                                    onClick = {
                                        haptics.lightTap()
                                        viewModel.retryFailedMessage(
                                            failedMessageId = retryTargetId,
                                            conversation = convForRetry,
                                            senderProfile = profileForRetry,
                                            peerE2eeKey = peerE2eeKey,
                                            linkPreviewsEnabled = linkPreviewsEnabled
                                        )
                                    },
                                    modifier = Modifier.testTag("error_banner_retry_button")
                                ) {
                                    Text(
                                        text = "Retry",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                            IconButton(
                                onClick = viewModel::clearErrorBanner,
                                modifier = Modifier.testTag("error_banner_dismiss_button")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss error")
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    com.example.ui.components.CustomChatWallpaperBackground(
                        wallpaperValue = chatWallpaper,
                        modifier = Modifier.matchParentSize()
                    )
                    when (val state = messagesState) {
                        is UiState.Loading -> {
                            UniversChatRoomSkeletonLoading()
                        }

                        is UiState.Error -> {
                            Box(
                                modifier = Modifier.fillMaxSize().padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.errorContainer
                                ) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = state.message,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        TextButton(
                                            onClick = {
                                                haptics.lightTap()
                                                viewModel.retryLoadMessages()
                                            },
                                            modifier = Modifier.testTag("retry_messages_button")
                                        ) {
                                            Text(
                                                text = "Retry",
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        is UiState.Success -> {
                            if (preparedRows.isEmpty() || firstMessageFlying) {
                                ChatRoomEmptyState(
                                    isSearchFiltered = showSearchBar && inChatSearchQuery.isNotBlank(),
                                    searchQuery = inChatSearchQuery,
                                    flyToConversation = firstMessageFlying,
                                    onFlyFinished = { firstMessageFlying = false }
                                )
                            } else {
                                val onSelectMessageAction = remember { { msg: Message -> if (msg.type != Message.TYPE_SYSTEM) selectedMessageForActions = msg } }
                                val onToggleMessageReaction = remember(viewModel) { { msg: Message, emoji: String -> viewModel.toggleReaction(msg, emoji) } }
                                val onInspectMessageReactions = remember { { msgId: String -> reactionDetailsMessageId = msgId } }
                                val onVoteMessagePoll = remember(viewModel) { { msg: Message, idx: Int -> viewModel.votePoll(msg, idx) } }
                                val onOpenLightboxImage = remember { { bmp: Bitmap, name: String, text: String -> lightboxState = Triple(bmp, name, text) } }
                                val onSwipeReplyAction = remember(viewModel) {
                                    { msg: Message -> viewModel.setReplyTarget(msg) }
                                }
                                val onRetryFailedAction = remember(viewModel, conversation, currentUserProfile, peerE2eeKey, linkPreviewsEnabled) {
                                    { msgId: String ->
                                        val conv = conversation
                                        val profile = currentUserProfile
                                        if (conv != null && profile != null) {
                                            haptics.lightTap()
                                            viewModel.retryFailedMessage(
                                                failedMessageId = msgId,
                                                conversation = conv,
                                                senderProfile = profile,
                                                peerE2eeKey = peerE2eeKey,
                                                linkPreviewsEnabled = linkPreviewsEnabled
                                            )
                                        }
                                    }
                                }
                                val onDismissFailedAction = remember(viewModel) {
                                    { msgId: String ->
                                        haptics.lightTap()
                                        viewModel.dismissFailedMessage(msgId)
                                    }
                                }
                                ChatRoomMessageList(
                                    preparedRows = preparedRows,
                                    listState = listState,
                                    isGroup = isGroup,
                                    currentUserId = viewModel.currentUserId,
                                    peopleMap = peopleMap,
                                    currentUserProfile = currentUserProfile,
                                    showLinkPreviews = linkPreviewsEnabled,
                                    voicePlaybackStateFlow = voicePlayer.state,
                                    initialMessageKeys = initialMessageKeys,
                                    hasCapturedInitialKeys = hasCapturedInitialKeys,
                                    onSelectMessageForActions = onSelectMessageAction,
                                    onToggleReaction = onToggleMessageReaction,
                                    onInspectReactions = onInspectMessageReactions,
                                    onVotePoll = onVoteMessagePoll,
                                    onOpenImage = onOpenLightboxImage,
                                    onToggleVoicePlayback = onToggleVoicePlaybackAction,
                                    onCycleVoiceSpeed = onCycleVoiceSpeedAction,
                                    onSeekVoice = onSeekVoiceAction,
                                    onSwipeReply = onSwipeReplyAction,
                                    onRetryFailedMessage = onRetryFailedAction,
                                    onDismissFailedMessage = onDismissFailedAction,
                                    starredMessageIds = starredMessageIds
                                )
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = floatingDateLabel != null,
                        enter = fadeIn(tween(140, easing = UniversMotion.FluidOutEasing)) +
                            scaleIn(initialScale = 0.86f, animationSpec = Motion.Pop),
                        exit = fadeOut(tween(160, easing = UniversMotion.SoftInOutEasing)) +
                            scaleOut(targetScale = 0.90f, animationSpec = tween(140)),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 6.dp)
                    ) {
                        floatingDateLabel?.let { label ->
                            DayDividerPill(label = label)
                        }
                    }

                    JumpToLatestButton(
                        visible = showJumpToBottom,
                        onClick = {
                            scope.launch {
                                if (preparedRows.isNotEmpty()) {
                                    val targetIdx = preparedRows.lastIndex
                                    if (abs(targetIdx - listState.firstVisibleItemIndex) > 40) {
                                        listState.scrollToItem(targetIdx)
                                    } else {
                                        listState.animateScrollToItem(targetIdx)
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = 12.dp)
                    )
                }

                ChatRoomTypingIndicatorHost(
                    conversation = conversation,
                    currentUserId = viewModel.currentUserId,
                    blockedUserIds = blockedUserIds,
                    peopleMap = peopleMap,
                    isGroup = isGroup,
                    isOtherBlocked = isOtherBlocked
                )

                val bannerTarget = editingMessage ?: replyingTo
                AnimatedVisibility(
                    visible = bannerTarget != null,
                    enter = fadeIn(tween(160, easing = UniversMotion.FluidOutEasing)) +
                        expandVertically(tween(200, easing = UniversMotion.FluidOutEasing)),
                    exit = fadeOut(tween(120)) +
                        shrinkVertically(tween(160, easing = UniversMotion.FluidOutEasing))
                ) {
                    GlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        blurRadius = 18.dp,
                        contentPadding = PaddingValues(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.height(IntrinsicSize.Min),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(tokens.accentCyan)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (editingMessage != null) {
                                        "Edit message"
                                    } else {
                                        "Reply to ${replyingTo?.senderName ?: ""}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.accentCyan
                                )
                                val formattedBannerPreview = remember(bannerTarget?.text) {
                                    RichMessageMedia.formatCompactPreviewText(bannerTarget?.text)
                                }
                                Text(
                                    text = formattedBannerPreview.ifBlank { "Photo / Voice / Poll" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = {
                                    haptics.lightTap()
                                    if (editingMessage != null) draftText = ""
                                    viewModel.setEditingTarget(null)
                                    viewModel.setReplyTarget(null)
                                }
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Cancel reply or edit",
                                    tint = tokens.textSecondary
                                )
                            }
                        }
                    }
                }

                val blockedOtherId = otherId
                if (isOtherBlocked) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Block,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "You blocked this user",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                TextButton(
                                    onClick = { onToggleBlockUser(blockedOtherId, false) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("UNBLOCK", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                } else {
                    IosQuickInsertTray(
                        visible = isTrayOpen && !isRecordingAudio,
                        onPickPhoto = {
                            isTrayOpen = false
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onCreatePoll = {
                            isTrayOpen = false
                            showPollDialog = true
                        },
                        onRecordVoice = {
                            isTrayOpen = false
                            requestStartVoiceRecording()
                        },
                        onInsertQuickReply = { snippet ->
                            val next = if (draftText.isBlank()) snippet else "$draftText $snippet"
                            draftText = next
                            if (typingIndicatorEnabled) {
                                viewModel.onComposerTextChanged(next, conversation, isOtherBlocked)
                            }
                            isTrayOpen = false
                        }
                    )

                    AnimatedVisibility(visible = voiceUploadState !is VoiceUploadState.Idle) {
                        VoiceUploadStatusStrip(
                            state = voiceUploadState,
                            onCancel = {
                                haptics.lightTap()
                                viewModel.cancelVoiceUpload()
                            },
                            onRetry = {
                                val conv = conversation
                                val profile = currentUserProfile
                                if (conv != null && profile != null) {
                                    haptics.lightTap()
                                    viewModel.retryVoiceUpload(conv, profile)
                                }
                            }
                        )
                    }

                    IosMessageComposerBar(
                        draftText = draftText,
                        onDraftChange = { next ->
                            draftText = next
                            if (editingMessage == null) {
                                onDraftTextChanged(next)
                            }
                            if (typingIndicatorEnabled) {
                                viewModel.onComposerTextChanged(next, conversation, isOtherBlocked)
                            }
                        },
                        canInteract = conversation != null && currentUserProfile != null,
                        isSending = isSending,
                        isTrayOpen = isTrayOpen,
                        onToggleTray = { isTrayOpen = !isTrayOpen },
                        onPickPhoto = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onOpenPoll = { showPollDialog = true },
                        onSend = {
                            val conv = conversation ?: return@IosMessageComposerBar
                            val profile = currentUserProfile ?: return@IosMessageComposerBar
                            val trimmed = draftText.trim()
                            if (trimmed.isEmpty()) return@IosMessageComposerBar
                            haptics.success()
                            draftText = ""
                            onDraftTextChanged("")
                            isTrayOpen = false
                            if (preparedRows.isEmpty() && !showSearchBar) {
                                firstMessageFlying = true
                            }
                            viewModel.sendOrEditText(
                                conversation = conv,
                                senderProfile = profile,
                                text = trimmed,
                                peerE2eeKey = peerE2eeKey,
                                linkPreviewsEnabled = linkPreviewsEnabled
                            ) {}
                        },
                        isRecordingAudio = isRecordingAudio,
                        recordingSeconds = recordingSeconds,
                        recordingAmplitude = recordingAmplitude,
                        onStartVoiceRecord = requestStartVoiceRecording,
                        onCancelVoiceRecord = {
                            isRecordingAudio = false
                            recordingAmplitude = 0.15f
                            voiceRecorder.cancel()
                        },
                        onSendVoiceRecord = finishAndSendVoiceRecording,
                        onOpenStickers = { showStickerGifPicker = true },
                        enterKeySends = enterKeySends
                    )
                }
            }
        }
    }

    selectedMessageForActions?.let { msg ->
        val liveMsg = messages.firstOrNull { it.id == msg.id } ?: msg
        val isPinned = conversation?.pinnedMessageId == liveMsg.id
        val isStarred = liveMsg.id.orEmpty() in starredMessageIds
        MessageActionsDialog(
            message = liveMsg,
            currentUserId = viewModel.currentUserId,
            isOwnMessage = liveMsg.senderId == viewModel.currentUserId,
            isPinnedInChat = isPinned,
            isStarred = isStarred,
            onDismiss = { selectedMessageForActions = null },
            onReact = { emoji -> viewModel.toggleReaction(liveMsg, emoji) },
            onInspectReactions = { reactionDetailsMessageId = liveMsg.id },
            onReply = { viewModel.setReplyTarget(liveMsg) },
            onEdit = { viewModel.setEditingTarget(liveMsg) },
            onDelete = { viewModel.deleteMessage(liveMsg) },
            onCopy = {
                val copyValue = resolveVoiceAudioUrl(liveMsg) ?: liveMsg.text.orEmpty()
                clipboardManager.setText(AnnotatedString(copyValue))
                Toast.makeText(
                    context,
                    if (resolveVoiceAudioUrl(liveMsg) != null) "Audio link copied" else "Message copied",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onForward = if (allConversations.isNotEmpty()) {
                { messageToForward = liveMsg }
            } else null,
            onTogglePin = conversation?.let { conv ->
                {
                    viewModel.pinOrUnpinMessage(conv, if (isPinned) null else liveMsg) { pinned ->
                        Toast.makeText(
                            context,
                            if (pinned) "Message pinned to top" else "Message unpinned",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            },
            onToggleStar = {
                val msgId = liveMsg.id.orEmpty()
                if (msgId.isNotBlank()) {
                    val nowStarred = com.example.privacy.StarredMessagesStore.toggleStar(
                        context = context,
                        record = com.example.privacy.StarredMessageRecord(
                            conversationId = viewModel.conversationId,
                            conversationTitle = title,
                            messageId = msgId,
                            senderName = liveMsg.senderName.orEmpty().ifBlank { "Member" },
                            text = liveMsg.text.orEmpty(),
                            messageType = liveMsg.type ?: Message.TYPE_TEXT,
                            starredAtMs = System.currentTimeMillis()
                        )
                    )
                    Toast.makeText(
                        context,
                        if (nowStarred) "Saved to Starred messages" else "Removed from Starred",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    reactionDetailsMessageId?.let { targetMsgId ->
        val liveMsg = messages.firstOrNull { it.id == targetMsgId }
        if (liveMsg == null || liveMsg.reactions.orEmpty().isEmpty()) {
            reactionDetailsMessageId = null
        } else {
            MessageReactionsDetailDialog(
                message = liveMsg,
                currentUserId = viewModel.currentUserId,
                currentUserProfile = currentUserProfile,
                peopleMap = peopleMap,
                participantNames = conversation?.participantNames.orEmpty(),
                participantPhotos = conversation?.participantPhotos.orEmpty(),
                onToggleReaction = { emoji -> viewModel.toggleReaction(liveMsg, emoji) },
                onDismiss = { reactionDetailsMessageId = null }
            )
        }
    }

    messageToForward?.let { original ->
        val forwardTargets = remember(allConversations, conversation?.id) {
            allConversations.filter { it.id != conversation?.id }
        }
        ForwardMessageDialog(
            conversations = forwardTargets,
            currentUserId = viewModel.currentUserId,
            peopleMap = peopleMap,
            onDismiss = { messageToForward = null },
            onSelectConversation = { targetConv ->
                val profile = currentUserProfile
                messageToForward = null
                if (profile != null) {
                    viewModel.forwardMessage(targetConv, profile, original) {
                        Toast.makeText(
                            context,
                            "Forwarded to ${targetConv.displayTitleFor(viewModel.currentUserId)}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        )
    }

    lightboxState?.let { (bitmap, senderName, caption) ->
        PhotoLightboxDialog(
            bitmap = bitmap,
            senderName = senderName,
            caption = caption,
            onDismiss = { lightboxState = null }
        )
    }

    if (showPollDialog && conversation != null && currentUserProfile != null) {
        CreatePollDialog(
            onDismiss = { showPollDialog = false },
            onCreatePoll = { question, options ->
                showPollDialog = false
                viewModel.sendPoll(conversation, currentUserProfile, question, options) {}
            }
        )
    }

    if (showStickerGifPicker && conversation != null && currentUserProfile != null) {
        StickerGifPickerSheet(
            onDismiss = { showStickerGifPicker = false },
            onSendSticker = { emoji ->
                haptics.success()
                isTrayOpen = false
                viewModel.sendOrEditText(
                    conversation = conversation,
                    senderProfile = currentUserProfile,
                    text = emoji,
                    peerE2eeKey = peerE2eeKey,
                    linkPreviewsEnabled = false
                ) {}
            },
            onSendGifUrl = { gifUrl, _ ->
                haptics.success()
                isTrayOpen = false
                viewModel.sendOrEditText(
                    conversation = conversation,
                    senderProfile = currentUserProfile,
                    text = gifUrl,
                    peerE2eeKey = peerE2eeKey,
                    linkPreviewsEnabled = true
                ) {}
            }
        )
    }

    if (showGroupInfoDialog && conversation != null && isGroup) {
        GroupInfoDialog(
            conversation = conversation,
            allPeople = allPeople.filter { it.userId.orEmpty() !in blockedUserIds },
            currentUserId = viewModel.currentUserId,
            onDismiss = { showGroupInfoDialog = false },
            onUpdateGroupInfo = { newTitle, newTopic, newPhotoUrl ->
                viewModel.updateGroupInfo(conversation, newTitle, newTopic, newPhotoUrl)
                showGroupInfoDialog = false
            },
            onAddMembers = { members ->
                viewModel.addMembers(conversation, members, currentUserProfile)
            },
            onRemoveMember = { targetId ->
                viewModel.removeGroupMember(conversation, targetId)
            },
            onSetAdmin = { targetId, makeAdmin ->
                viewModel.setGroupAdmin(conversation, targetId, makeAdmin)
            },
            onLeaveGroup = { nextAdminUserId ->
                viewModel.leaveGroup(conversation, currentUserProfile, nextAdminUserId) {
                    showGroupInfoDialog = false
                    onBack()
                }
            },
            onLookupUsername = viewModel::lookupUserByUsername,
            photoMessages = photoMessages,
            onOpenPhoto = { bmp, sender, cap ->
                showGroupInfoDialog = false
                lightboxState = Triple(bmp, sender, cap)
            },
            onTogglePin = { onTogglePinConversation(conversation) },
            onToggleMute = { onToggleMuteConversation(conversation) },
            onOpenGallery = {
                showGroupInfoDialog = false
                showGalleryDialog = true
            },
            disappearingDurationMs = conversation.disappearingDurationMs,
            onOpenDisappearing = {
                showGroupInfoDialog = false
                showDisappearingDialog = true
            },
            onOpenWallpaper = {
                showGroupInfoDialog = false
                showWallpaperDialog = true
            }
        )
    }

    if (showDirectInfoDialog && conversation != null && !isGroup) {
        DirectChatInfoDialog(
            conversation = conversation,
            otherProfile = otherProfile,
            currentUserId = viewModel.currentUserId,
            messageCount = messages.size,
            onDismiss = { showDirectInfoDialog = false },
            onDeleteConversation = {
                viewModel.deleteConversation(conversation) {
                    showDirectInfoDialog = false
                    onBack()
                }
            },
            onStartVoiceCall = if (canCallInThread && otherId != null) {
                {
                    val peerName = otherProfile?.displayName?.takeIf { it.isNotBlank() }
                        ?: conversation.participantNames?.get(otherId)?.takeIf { it.isNotBlank() }
                        ?: title
                    val peerPhoto = otherProfile?.photoUrl?.takeIf { it.isNotBlank() }
                        ?: conversation.participantPhotos?.get(otherId)
                    onStartCall(
                        CallTarget(
                            userId = otherId,
                            displayName = peerName,
                            photoUrl = peerPhoto,
                            conversationId = conversation.id.orEmpty()
                        ),
                        false
                    )
                }
            } else null,
            onStartVideoCall = if (canCallInThread && otherId != null) {
                {
                    val peerName = otherProfile?.displayName?.takeIf { it.isNotBlank() }
                        ?: conversation.participantNames?.get(otherId)?.takeIf { it.isNotBlank() }
                        ?: title
                    val peerPhoto = otherProfile?.photoUrl?.takeIf { it.isNotBlank() }
                        ?: conversation.participantPhotos?.get(otherId)
                    onStartCall(
                        CallTarget(
                            userId = otherId,
                            displayName = peerName,
                            photoUrl = peerPhoto,
                            conversationId = conversation.id.orEmpty()
                        ),
                        true
                    )
                }
            } else null,
            photoMessages = photoMessages,
            onOpenPhoto = { bmp, sender, cap ->
                showDirectInfoDialog = false
                lightboxState = Triple(bmp, sender, cap)
            },
            onTogglePin = { onTogglePinConversation(conversation) },
            onToggleMute = { onToggleMuteConversation(conversation) },
            showNotificationPreview = showNotificationPreview,
            onToggleNotificationPreview = onToggleNotificationPreview,
            isHidden = isConversationHidden,
            onToggleHidden = onToggleHideConversation,
            onOpenGallery = {
                showDirectInfoDialog = false
                showGalleryDialog = true
            },
            disappearingDurationMs = conversation.disappearingDurationMs,
            onOpenDisappearing = {
                showDirectInfoDialog = false
                showDisappearingDialog = true
            },
            onOpenWallpaper = {
                showDirectInfoDialog = false
                showWallpaperDialog = true
            },
            isOtherBlocked = isOtherBlocked,
            onToggleBlock = if (!isSelfChat && otherId != null) {
                { onToggleBlockUser(otherId, !isOtherBlocked) }
            } else null
        )
    }

    if (showDisappearingDialog && conversation != null) {
        DisappearingMessagesDialog(
            currentDurationMs = conversation.disappearingDurationMs,
            onSelectDuration = { durationMs ->
                val me = currentUserProfile ?: return@DisappearingMessagesDialog
                viewModel.updateDisappearingDuration(conversation, me, durationMs) { ok ->
                    if (ok) {
                        val label = com.example.privacy.formatDisappearingLabel(durationMs)
                        Toast.makeText(
                            context,
                            if (durationMs > 0L) "Disappearing timer: $label" else "Disappearing messages off",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            },
            onDismiss = { showDisappearingDialog = false }
        )
    }

    if (showWallpaperDialog && conversation != null) {
        ChatWallpaperDialog(
            conversationId = viewModel.conversationId,
            currentWallpaper = chatWallpaper,
            onSelectWallpaper = onChatWallpaperChanged,
            onDismiss = { showWallpaperDialog = false }
        )
    }

    if (showGalleryDialog && conversation != null) {
        val galleryMessages = remember(preparedRows) {
            preparedRows.map { it.displayMessage }
        }
        ChatGalleryDialog(
            chatTitle = title,
            messages = galleryMessages,
            voicePlaybackStateFlow = voicePlayer.state,
            onToggleVoicePlayback = onToggleVoicePlaybackAction,
            onCycleVoiceSpeed = onCycleVoiceSpeedAction,
            onOpenPhoto = { bmp, sender, cap ->
                showGalleryDialog = false
                lightboxState = Triple(bmp, sender, cap)
            },
            onDismiss = { showGalleryDialog = false }
        )
    }

    pendingGroupCallVideo?.let { isVideo ->
        val conv = conversation
        if (conv != null) {
            GroupCallMemberPickerDialog(
                conversation = conv,
                currentUserId = viewModel.currentUserId,
                isVideoCall = isVideo,
                onDismiss = { pendingGroupCallVideo = null },
                onSelectMember = { memberId, memberName, memberPhoto ->
                    pendingGroupCallVideo = null
                    onStartCall(
                        CallTarget(
                            userId = memberId,
                            displayName = memberName,
                            photoUrl = memberPhoto,
                            conversationId = conv.id.orEmpty()
                        ),
                        isVideo
                    )
                }
            )
        }
    }

    val activePeerKey = peerE2eeKey
    if (showE2eeSafetyDialog && isE2eeActive) {
        val localPubKey by produceState<String?>(
            initialValue = null,
            key1 = viewModel.currentUserId
        ) {
            value = withContext(Dispatchers.IO) {
                E2eeKeyManager.getPublicIdentityKeyBase64(context, viewModel.currentUserId)
            }
        }
        val safetyNumber = remember(localPubKey, activePeerKey) {
            localPubKey?.let { E2eeKeyManager.computeSafetyNumber(it, activePeerKey) } ?: "Generating…"
        }
        AlertDialog(
            onDismissRequest = { showE2eeSafetyDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "End-to-End Encrypted",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Messages in this conversation are secured with Signal-style X3DH + ephemeral ECDH key exchange and AES-256-GCM. Private keys stay inside Android Keystore on your device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Safety Number",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = safetyNumber,
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                .testTag("e2ee_safety_number_text")
                        )
                    }
                    Text(
                        text = "Compare this 60-digit number with $title to verify your encryption keys.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(safetyNumber))
                        Toast.makeText(context, "Safety number copied", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Copy", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showE2eeSafetyDialog = false }) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

private fun areClusteredMessages(first: Message?, second: Message?): Boolean {
    if (first == null || second == null) return false
    if (first.type == Message.TYPE_SYSTEM || second.type == Message.TYPE_SYSTEM) return false
    if (first.senderId != second.senderId) return false
    val t1 = first.createdAt?.toDate()?.time ?: return false
    val t2 = second.createdAt?.toDate()?.time ?: return false
    return abs(t2 - t1) <= 180_000L
}

@Composable
private fun ChatRoomHeaderIdentityRow(
    conversationId: String,
    currentUserId: String,
    title: String,
    headerTextColor: Color,
    conversation: Conversation?,
    otherId: String?,
    otherProfile: UserProfile?,
    peopleMap: Map<String, UserProfile>,
    blockedUserIds: Set<String>,
    isGroup: Boolean,
    isSelfChat: Boolean,
    isOtherBlocked: Boolean,
    isConnectingColdStart: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    var typingClockMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(conversation?.typingBy, currentUserId) {
        typingClockMs = System.currentTimeMillis()
        while (true) {
            val now = System.currentTimeMillis()
            val hasFreshTyping = conversation?.typingBy?.any { (uid, ts) ->
                uid != currentUserId && (now - ts.toDate().time) in -5_000L..12_000L
            } == true
            if (!hasFreshTyping) break
            delay(1500L)
            typingClockMs = System.currentTimeMillis()
        }
    }

    var statusClockMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val statusExpiryMs = otherProfile?.statusExpiresAt?.toMillisSafe()
    LaunchedEffect(otherProfile?.userId, statusExpiryMs) {
        statusClockMs = System.currentTimeMillis()
        if (statusExpiryMs != null && statusExpiryMs > statusClockMs) {
            delay((statusExpiryMs - statusClockMs + 250L).coerceAtMost(86_400_000L))
            statusClockMs = System.currentTimeMillis()
        }
    }
    val activeDirectStatus = remember(
        isGroup,
        isSelfChat,
        isOtherBlocked,
        otherProfile?.statusEmoji,
        otherProfile?.statusText,
        statusExpiryMs,
        statusClockMs
    ) {
        if (!isGroup && !isSelfChat && !isOtherBlocked) {
            otherProfile?.activeStatusDisplay(statusClockMs)
        } else {
            null
        }
    }

    val isOtherOnline = !isGroup && !isSelfChat && !isOtherBlocked && otherProfile?.isCurrentlyOnline(typingClockMs) == true
    val activeTypingIds = remember(conversation?.typingBy, blockedUserIds, typingClockMs) {
        conversation?.activeTypingUserIds(
            currentUserId = currentUserId,
            blockedUserIds = blockedUserIds,
            nowMillis = typingClockMs
        ).orEmpty()
    }
    val activeTypingNames = remember(activeTypingIds, peopleMap, conversation?.participantNames) {
        activeTypingIds.map { uid ->
            (peopleMap[uid]?.displayName ?: conversation?.participantNames?.get(uid) ?: "Someone")
                .substringBefore(" ")
                .ifBlank { "Someone" }
        }
    }
    val typingHeaderSubtitle = remember(activeTypingNames, isGroup) {
        when {
            activeTypingNames.isEmpty() -> null
            !isGroup -> "typing..."
            activeTypingNames.size == 1 -> "${activeTypingNames[0]} is typing..."
            activeTypingNames.size == 2 -> "${activeTypingNames[0]} and ${activeTypingNames[1]} are typing..."
            else -> "${activeTypingNames[0]}, ${activeTypingNames[1]} +${activeTypingNames.size - 2} typing..."
        }
    }
    val subtitle = when {
        conversation == null -> "connecting..."
        isOtherBlocked -> "blocked"
        typingHeaderSubtitle != null -> typingHeaderSubtitle
        activeDirectStatus != null -> activeDirectStatus
        isSelfChat -> "personal notes"
        isGroup -> {
            val base = "${conversation.members.orEmpty().size} members"
            val topicText = conversation.topic.orEmpty()
            if (topicText.isNotBlank()) "$base, $topicText" else base
        }
        otherProfile != null -> otherProfile.formatLastSeenText(typingClockMs)
        else -> "last seen recently"
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = conversation != null, onClick = onClick)
            .padding(vertical = 2.dp, horizontal = 2.dp)
    ) {
        Box(modifier = Modifier.sharedChatAvatar(conversationId)) {
            UserAvatar(
                name = title,
                photoUrl = when {
                    isGroup -> conversation?.resolvedGroupPhotoUrl()
                    isSelfChat -> null
                    else -> otherProfile?.photoUrl ?: conversation?.participantPhotos?.get(otherId)
                },
                size = 40.dp,
                isGroup = isGroup,
                isSavedMessages = isSelfChat,
                showPresence = !isGroup && !isSelfChat && otherProfile != null,
                isOnline = isOtherOnline,
                showGlassRing = false
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = headerTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.sharedChatTitle(conversationId)
            )
            Spacer(modifier = Modifier.height(2.dp))
            val headerReduceMotion = com.example.ui.components.useReduceMotion()
            val headerSubtitleText = when {
                isConnectingColdStart -> "Connecting…"
                typingHeaderSubtitle != null -> typingHeaderSubtitle
                activeDirectStatus != null -> activeDirectStatus
                isOtherOnline -> "Online"
                else -> subtitle
            }
            val headerSubtitleColor = when {
                isConnectingColdStart -> Color(0xFFF59E0B)
                typingHeaderSubtitle != null -> tokens.accentCyan
                activeDirectStatus != null -> tokens.textPrimary.copy(alpha = 0.86f)
                isOtherOnline -> tokens.successGreen
                else -> tokens.textSecondary
            }
            val headerSubtitleWeight = if (isConnectingColdStart || typingHeaderSubtitle != null || isOtherOnline || activeDirectStatus != null) {
                FontWeight.Medium
            } else {
                FontWeight.Normal
            }
            androidx.compose.animation.AnimatedContent(
                targetState = headerSubtitleText,
                transitionSpec = {
                    if (headerReduceMotion) {
                        fadeIn(Motion.fadeTween()) togetherWith fadeOut(Motion.fadeTween())
                    } else {
                        (fadeIn(tween(150, easing = UniversMotion.FluidOutEasing)) +
                            slideInVertically(tween(180, easing = UniversMotion.FluidOutEasing)) { it / 2 }) togetherWith
                            (fadeOut(tween(120)) +
                                slideOutVertically(tween(150, easing = UniversMotion.FluidOutEasing)) { -it / 2 })
                    }
                },
                label = "chat_header_subtitle_morph"
            ) { liveSubtitle ->
                Text(
                    text = liveSubtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = headerSubtitleColor,
                    fontWeight = headerSubtitleWeight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ChatRoomTypingIndicatorHost(
    conversation: Conversation?,
    currentUserId: String,
    blockedUserIds: Set<String>,
    peopleMap: Map<String, UserProfile>,
    isGroup: Boolean,
    isOtherBlocked: Boolean
) {
    var typingClockMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(conversation?.typingBy, currentUserId) {
        typingClockMs = System.currentTimeMillis()
        while (true) {
            val now = System.currentTimeMillis()
            val hasFreshTyping = conversation?.typingBy?.any { (uid, ts) ->
                uid != currentUserId && (now - ts.toDate().time) in -5_000L..12_000L
            } == true
            if (!hasFreshTyping) break
            delay(1500L)
            typingClockMs = System.currentTimeMillis()
        }
    }

    val activeTypingIds = remember(conversation?.typingBy, blockedUserIds, typingClockMs) {
        conversation?.activeTypingUserIds(
            currentUserId = currentUserId,
            blockedUserIds = blockedUserIds,
            nowMillis = typingClockMs
        ).orEmpty()
    }
    val activeTypingNames = remember(activeTypingIds, peopleMap, conversation?.participantNames) {
        activeTypingIds.map { uid ->
            (peopleMap[uid]?.displayName ?: conversation?.participantNames?.get(uid) ?: "Someone")
                .substringBefore(" ")
                .ifBlank { "Someone" }
        }
    }
    val typingLeadPhoto = remember(activeTypingIds, peopleMap, conversation?.participantPhotos) {
        activeTypingIds.firstOrNull()?.let { uid ->
            peopleMap[uid]?.photoUrl ?: conversation?.participantPhotos?.get(uid)
        }
    }

    AnimatedVisibility(
        visible = activeTypingNames.isNotEmpty() && !isOtherBlocked,
        enter = fadeIn(tween(160, easing = UniversMotion.FluidOutEasing)) +
            expandVertically(tween(200, easing = UniversMotion.FluidOutEasing)),
        exit = fadeOut(tween(130)) +
            shrinkVertically(tween(170, easing = UniversMotion.FluidOutEasing))
    ) {
        TypingIndicatorBubble(
            typerNames = activeTypingNames,
            typerPhotoUrl = typingLeadPhoto,
            isGroup = isGroup
        )
    }
}

@Composable
private fun ChatRoomMessageList(
    preparedRows: List<PreparedChatRoomRow>,
    listState: LazyListState,
    isGroup: Boolean,
    currentUserId: String,
    peopleMap: Map<String, UserProfile>,
    currentUserProfile: UserProfile?,
    showLinkPreviews: Boolean,
    voicePlaybackStateFlow: StateFlow<VoicePlaybackState>,
    initialMessageKeys: Set<String>,
    hasCapturedInitialKeys: Boolean,
    onSelectMessageForActions: (Message) -> Unit,
    onToggleReaction: (Message, String) -> Unit,
    onInspectReactions: (String) -> Unit,
    onVotePoll: (Message, Int) -> Unit,
    onOpenImage: (Bitmap, String, String) -> Unit,
    onToggleVoicePlayback: (Message) -> Unit,
    onCycleVoiceSpeed: () -> Unit,
    onSeekVoice: (Message, Float) -> Unit,
    onSwipeReply: (Message) -> Unit,
    onRetryFailedMessage: (String) -> Unit = {},
    onDismissFailedMessage: (String) -> Unit = {},
    starredMessageIds: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    val listRenderTimeMs = remember(preparedRows) { System.currentTimeMillis() }
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(top = 12.dp, bottom = 14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        items(
            items = preparedRows,
            key = { row -> row.key },
            contentType = { row -> row.contentType }
        ) { row ->
            val msg = row.originalMessage
            val msgTimeMs = msg.createdAt?.toMillisSafe() ?: 0L
            val isFreshArrival = msg.syncStatus == Message.SYNC_SENDING ||
                (msgTimeMs > 0L && (listRenderTimeMs - msgTimeMs) in 0L..1_500L)
            val shouldAnimateEntrance = hasCapturedInitialKeys &&
                row.key !in initialMessageKeys &&
                isFreshArrival
            val senderProfileColorId = if (isGroup) {
                peopleMap[msg.senderId]?.profileColor
                    ?: if (row.isOwnMessage) currentUserProfile?.profileColor else null
            } else {
                null
            }
            Column(
                modifier = Modifier.animateItem(
                    fadeInSpec = Motion.fadeTween(),
                    fadeOutSpec = Motion.fadeTween(),
                    placementSpec = tween(durationMillis = 160, easing = UniversMotion.FluidOutEasing)
                )
            ) {
                if (row.showDayHeader) {
                    DayDividerPill(label = row.dayHeaderLabel)
                }

                SwipeToReplyContainer(
                    onReply = { onSwipeReply(msg) }
                ) {
                    MessageBubble(
                        message = row.displayMessage,
                        isOwnMessage = row.isOwnMessage,
                        isGroup = isGroup,
                        currentUserId = currentUserId,
                        isRead = row.isRead,
                        isDelivered = row.isDelivered,
                        isFirstInCluster = row.isFirstInCluster,
                        isLastInCluster = row.isLastInCluster,
                        onLongPressOrTapActions = { onSelectMessageForActions(msg) },
                        onToggleReaction = { emoji -> onToggleReaction(msg, emoji) },
                        onInspectReactions = { onInspectReactions(msg.id.orEmpty()) },
                        onVotePoll = { optionIdx -> onVotePoll(msg, optionIdx) },
                        onOpenImage = { bmp -> onOpenImage(bmp, msg.senderName.orEmpty(), msg.text.orEmpty()) },
                        voicePlaybackStateFlow = voicePlaybackStateFlow,
                        onToggleVoicePlayback = onToggleVoicePlayback,
                        onCycleVoiceSpeed = onCycleVoiceSpeed,
                        onSeekVoice = onSeekVoice,
                        showLinkPreviews = showLinkPreviews,
                        animateEntrance = shouldAnimateEntrance,
                        senderProfileColorId = senderProfileColorId,
                        isStarred = msg.id.orEmpty() in starredMessageIds
                    )
                }
                if (row.isOwnMessage && msg.syncStatus == Message.SYNC_FAILED) {
                    val failedId = msg.id.orEmpty()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 12.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Not sent",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        TextButton(
                            onClick = { onRetryFailedMessage(failedId) },
                            modifier = Modifier.testTag("retry_failed_message_button")
                        ) {
                            Text(
                                text = "Retry",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        TextButton(
                            onClick = { onDismissFailedMessage(failedId) },
                            modifier = Modifier.testTag("dismiss_failed_message_button")
                        ) {
                            Text(
                                text = "Discard",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
