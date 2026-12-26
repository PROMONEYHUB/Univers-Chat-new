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
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.activity.compose.BackHandler
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
    var mediaViewerState by remember {
        mutableStateOf<Pair<List<com.example.ui.components.MediaViewerItem>, Int>?>(null)
    }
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
        com.example.privacy.ScheduledMessagesStore.ensureLoaded(context)
    }
    val allStarredItems by com.example.privacy.StarredMessagesStore.items.collectAsStateWithLifecycle()
    val starredMessageIds = remember(allStarredItems, viewModel.conversationId) {
        allStarredItems.filter { it.conversationId == viewModel.conversationId }
            .map { it.messageId }
            .toSet()
    }
    val allScheduledItems by com.example.privacy.ScheduledMessagesStore.scheduled.collectAsStateWithLifecycle()
    val scheduledForChat = remember(allScheduledItems, viewModel.conversationId) {
        allScheduledItems.filter { it.conversationId == viewModel.conversationId }
            .sortedBy { it.scheduledForMs }
    }
    val allReminderItems by com.example.privacy.ScheduledMessagesStore.reminders.collectAsStateWithLifecycle()
    val remindersForChat = remember(allReminderItems, viewModel.conversationId) {
        allReminderItems.filter { it.conversationId == viewModel.conversationId }
            .sortedBy { it.remindAtMs }
    }
    var showSchedulePickerForDraft by remember { mutableStateOf(false) }
    var reschedulingItem by remember { mutableStateOf<com.example.privacy.ScheduledMessageRecord?>(null) }
    var showScheduledSheet by remember { mutableStateOf(false) }
    var reminderTargetMessage by remember { mutableStateOf<Message?>(null) }
    var threadRootMessage by remember { mutableStateOf<Message?>(null) }
    var isSelectionMode by remember(viewModel.conversationId) { mutableStateOf(false) }
    var selectedMessageIds by remember(viewModel.conversationId) { mutableStateOf<Set<String>>(emptySet()) }
    var showMultiDeleteConfirm by remember { mutableStateOf(false) }
    var temporaryHighlightMessageId by remember { mutableStateOf<String?>(null) }
    BackHandler(enabled = isSelectionMode) {
        isSelectionMode = false
        selectedMessageIds = emptySet()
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
    val voicePlaybackState by voicePlayer.state.collectAsStateWithLifecycle()
    var isRecordingAudio by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var recordingAmplitude by remember { mutableFloatStateOf(0.18f) }
    var recordingWaveform by remember { mutableStateOf<List<Float>>(emptyList()) }
    var pendingVoiceReview by remember { mutableStateOf<com.example.audio.RecordedVoiceFile?>(null) }
    var pendingVoiceWaveform by remember { mutableStateOf<List<Float>>(emptyList()) }
    val voicePreviewId = "__voice_review_preview__"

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

    val lifecycleOwner = LocalLifecycleOwner.current
    val latestIsRecording by androidx.compose.runtime.rememberUpdatedState(isRecordingAudio)
    DisposableEffect(lifecycleOwner, voicePlayer, voiceRecorder) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                voicePlayer.pause()
                if (latestIsRecording) {
                    isRecordingAudio = false
                    recordingAmplitude = 0.15f
                    recordingWaveform = emptyList()
                    voiceRecorder.cancel()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    BackHandler(enabled = isRecordingAudio || pendingVoiceReview != null) {
        if (isRecordingAudio) {
            isRecordingAudio = false
            recordingAmplitude = 0.15f
            recordingWaveform = emptyList()
            voiceRecorder.cancel()
        } else {
            val fileToDelete = pendingVoiceReview?.file
            if (voicePlaybackState.activeMessageId == voicePreviewId) {
                voicePlayer.stop()
            }
            pendingVoiceReview = null
            pendingVoiceWaveform = emptyList()
            runCatching { fileToDelete?.delete() }
        }
    }

    DisposableEffect(viewModel.conversationId) {
        onDispose {
            viewModel.clearTypingStatus()
            voiceRecorder.cancel()
            voicePlayer.onNaturalCompletion = null
            voicePlayer.release()
            pendingVoiceReview?.file?.let { f -> runCatching { f.delete() } }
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

    LaunchedEffect(viewModel.conversationId, conversation, currentUserProfile, peerE2eeKey, linkPreviewsEnabled) {
        val conv = conversation ?: return@LaunchedEffect
        val profile = currentUserProfile ?: return@LaunchedEffect
        while (true) {
            val dueItems = com.example.privacy.ScheduledMessagesStore.popDueMessages(
                context = context,
                conversationId = viewModel.conversationId
            )
            dueItems.forEach { due ->
                val targetReply = due.replyToMessageId?.let { rid ->
                    messages.firstOrNull { it.id == rid }
                }
                if (targetReply != null) {
                    viewModel.setReplyTarget(targetReply)
                }
                viewModel.sendOrEditText(
                    conversation = conv,
                    senderProfile = profile,
                    text = due.text,
                    peerE2eeKey = peerE2eeKey,
                    linkPreviewsEnabled = linkPreviewsEnabled
                ) {}
            }
            if (dueItems.isNotEmpty()) {
                Toast.makeText(
                    context,
                    if (dueItems.size == 1) "Scheduled message sent" else "${dueItems.size} scheduled messages sent",
                    Toast.LENGTH_SHORT
                ).show()
            }
            delay(15_000L)
        }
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
    val sharedMediaItems = remember(liveMessages) {
        liveMessages.mapIndexedNotNull { idx, msg ->
            val msgId = msg.id?.takeIf { it.isNotBlank() } ?: "media_$idx"
            val sender = msg.senderName.orEmpty()
            val b64 = msg.imageBase64
            if (msg.type == Message.TYPE_IMAGE && !b64.isNullOrBlank()) {
                com.example.ui.components.MediaViewerItem.Base64Image(
                    base64 = b64,
                    senderName = sender,
                    caption = msg.text.orEmpty(),
                    id = msgId
                )
            } else if (b64.isNullOrBlank() && msg.type != Message.TYPE_AUDIO) {
                extractRemoteImageUrl(msg.text.orEmpty())?.let { remoteUrl ->
                    com.example.ui.components.MediaViewerItem.RemoteUrl(
                        url = remoteUrl,
                        senderName = sender,
                        caption = "",
                        id = msgId
                    )
                }
            } else {
                null
            }
        }
    }
    val openBitmapInViewer: (Bitmap, String, String) -> Unit = { bmp, sender, cap ->
        val idx = sharedMediaItems.indexOfFirst { item ->
            item is com.example.ui.components.MediaViewerItem.Base64Image &&
                item.senderName == sender &&
                item.caption == cap
        }
        if (idx >= 0) {
            mediaViewerState = sharedMediaItems to idx
        } else {
            mediaViewerState = listOf(
                com.example.ui.components.MediaViewerItem.LocalBitmap(
                    bitmap = bmp,
                    senderName = sender,
                    caption = cap
                )
            ) to 0
        }
    }
    val openRemoteInViewer: (String, String) -> Unit = { url, sender ->
        val idx = sharedMediaItems.indexOfFirst { item ->
            item is com.example.ui.components.MediaViewerItem.RemoteUrl && item.url == url
        }
        if (idx >= 0) {
            mediaViewerState = sharedMediaItems to idx
        } else {
            mediaViewerState = listOf(
                com.example.ui.components.MediaViewerItem.RemoteUrl(
                    url = url,
                    senderName = sender,
                    caption = ""
                )
            ) to 0
        }
    }
    // Keep full conversation context visible while searching, tracking match indices for Prev/Next jumping.
    val filteredMessages = liveMessages
    val searchMatchIndices = remember(liveMessages, showSearchBar, inChatSearchQuery) {
        if (!showSearchBar || inChatSearchQuery.isBlank()) {
            emptyList()
        } else {
            val q = inChatSearchQuery.trim()
            liveMessages.mapIndexedNotNull { index, msg ->
                val isMatch = msg.text.orEmpty().contains(q, ignoreCase = true) ||
                    msg.senderName.orEmpty().contains(q, ignoreCase = true) ||
                    (msg.pollQuestion?.contains(q, ignoreCase = true) == true) ||
                    msg.pollOptions.orEmpty().any { it.contains(q, ignoreCase = true) }
                if (isMatch) index else null
            }
        }
    }
    var activeSearchMatchPos by remember(inChatSearchQuery, showSearchBar) {
        mutableIntStateOf((searchMatchIndices.size - 1).coerceAtLeast(0))
    }
    val activeSearchMatchMessageId = remember(searchMatchIndices, activeSearchMatchPos, liveMessages, showSearchBar, inChatSearchQuery) {
        if (showSearchBar && inChatSearchQuery.isNotBlank() && searchMatchIndices.isNotEmpty()) {
            val safeIdx = searchMatchIndices[activeSearchMatchPos.coerceIn(0, searchMatchIndices.lastIndex)]
            liveMessages.getOrNull(safeIdx)?.id
        } else {
            null
        }
    }
    val latestLiveMessages by androidx.compose.runtime.rememberUpdatedState(liveMessages)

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

    val replyCountsByMessageId = remember(liveMessages) {
        val counts = HashMap<String, Int>()
        liveMessages.forEach { msg ->
            val parentId = msg.replyToMessageId
            if (!parentId.isNullOrBlank()) {
                counts[parentId] = (counts[parentId] ?: 0) + 1
            }
        }
        counts
    }
    val mentionCandidates = remember(conversation, peopleMap, viewModel.currentUserId) {
        val memberIds = conversation?.members.orEmpty().filter { it != viewModel.currentUserId }.toSet()
        if (memberIds.isNotEmpty()) {
            memberIds.mapNotNull { uid -> peopleMap[uid] }
                .sortedBy { it.displayName.orEmpty().lowercase() }
        } else {
            peopleMap.values.filter { it.userId != viewModel.currentUserId }
                .sortedBy { it.displayName.orEmpty().lowercase() }
        }
    }
    var initialUnreadCount by remember(viewModel.conversationId) { mutableIntStateOf(0) }
    var unreadDividerMessageId by remember(viewModel.conversationId) { mutableStateOf<String?>(null) }
    var hasCapturedUnreadDivider by remember(viewModel.conversationId) { mutableStateOf(false) }
    LaunchedEffect(conversation?.id, liveMessages.size) {
        if (!hasCapturedUnreadDivider && conversation != null && liveMessages.isNotEmpty()) {
            val unread = conversation.unreadCountFor(viewModel.currentUserId).toInt()
            if (unread > 0) {
                val incoming = liveMessages.filter { it.senderId != viewModel.currentUserId && it.type != Message.TYPE_SYSTEM }
                val target = incoming.getOrNull((incoming.size - unread).coerceAtLeast(0))
                if (target?.id != null) {
                    initialUnreadCount = unread
                    unreadDividerMessageId = target.id
                }
            }
            hasCapturedUnreadDivider = true
        }
    }

    val listState = rememberLazyListState()
    val jumpToMessage: (String) -> Unit = { targetId ->
        if (targetId.isNotBlank()) {
            val idx = preparedRows.indexOfFirst { it.originalMessage.id == targetId || it.displayMessage.id == targetId }
            if (idx >= 0) {
                scope.launch {
                    if (abs(idx - listState.firstVisibleItemIndex) > 40) {
                        listState.scrollToItem(idx)
                    } else {
                        listState.animateScrollToItem(idx)
                    }
                    temporaryHighlightMessageId = targetId
                    delay(1800L)
                    if (temporaryHighlightMessageId == targetId) {
                        temporaryHighlightMessageId = null
                    }
                }
            } else {
                Toast.makeText(context, "Message not in loaded history", Toast.LENGTH_SHORT).show()
            }
        }
    }
    LaunchedEffect(searchMatchIndices.size, inChatSearchQuery, showSearchBar) {
        if (showSearchBar && inChatSearchQuery.isNotBlank() && searchMatchIndices.isNotEmpty()) {
            val clamped = activeSearchMatchPos.coerceIn(0, searchMatchIndices.lastIndex)
            activeSearchMatchPos = clamped
            val targetRowIdx = searchMatchIndices[clamped]
            if (targetRowIdx in liveMessages.indices) {
                listState.animateScrollToItem(targetRowIdx)
            }
        }
    }
    DisposableEffect(voicePlayer, scope, listState) {
        voicePlayer.onNaturalCompletion = { completedId ->
            if (completedId != voicePreviewId) {
                val list = latestLiveMessages
                val finishedIdx = list.indexOfFirst { it.id == completedId }
                if (finishedIdx >= 0) {
                    val nextVoiceIdx = (finishedIdx + 1 until list.size).firstOrNull { idx ->
                        val candidate = list[idx]
                        val url = resolveVoiceAudioUrl(candidate)
                        (candidate.type == Message.TYPE_AUDIO || url != null) &&
                            (!url.isNullOrBlank() || !candidate.audioBase64.isNullOrBlank()) &&
                            !candidate.id.isNullOrBlank()
                    }
                    if (nextVoiceIdx != null) {
                        val nextVoice = list[nextVoiceIdx]
                        val nextUrl = resolveVoiceAudioUrl(nextVoice)
                        voicePlayer.togglePlayback(
                            messageId = nextVoice.id.orEmpty(),
                            audioUrl = nextUrl,
                            audioBase64 = nextVoice.audioBase64
                        )
                        scope.launch {
                            listState.animateScrollToItem(nextVoiceIdx)
                        }
                    }
                }
            }
        }
        onDispose {
            voicePlayer.onNaturalCompletion = null
        }
    }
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
                recordingWaveform = emptyList()
                isRecordingAudio = true
            }
            .onFailure { err ->
                isRecordingAudio = false
                recordingWaveform = emptyList()
                Toast.makeText(
                    context,
                    err.localizedMessage ?: "Microphone unavailable",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    val finishRecordingForReview: () -> Unit = {
        val capturedWave = recordingWaveform
        isRecordingAudio = false
        recordingAmplitude = 0.15f
        recordingWaveform = emptyList()
        voiceRecorder.stopRecording()
            .onSuccess { recorded ->
                pendingVoiceReview?.file?.let { oldFile -> runCatching { oldFile.delete() } }
                pendingVoiceReview = recorded
                pendingVoiceWaveform = capturedWave
            }
            .onFailure { err ->
                Toast.makeText(
                    context,
                    err.localizedMessage ?: "Voice recording too short",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    val discardVoiceReview: () -> Unit = {
        val fileToDelete = pendingVoiceReview?.file
        if (voicePlaybackState.activeMessageId == voicePreviewId) {
            voicePlayer.stop()
        }
        pendingVoiceReview = null
        pendingVoiceWaveform = emptyList()
        runCatching { fileToDelete?.delete() }
    }

    val sendVoiceReview: () -> Unit = {
        val conv = conversation
        val profile = currentUserProfile
        val recorded = pendingVoiceReview
        if (voicePlaybackState.activeMessageId == voicePreviewId) {
            voicePlayer.stop()
        }
        pendingVoiceReview = null
        pendingVoiceWaveform = emptyList()
        if (recorded != null && conv != null && profile != null) {
            viewModel.uploadAndSendVoiceNote(conv, profile, recorded)
        } else {
            recorded?.file?.let { runCatching { it.delete() } }
        }
    }

    LaunchedEffect(isRecordingAudio) {
        if (isRecordingAudio) {
            var elapsedMs = 0L
            while (isRecordingAudio && recordingSeconds < VoiceNoteRecorder.MAX_DURATION_SEC) {
                delay(100L)
                elapsedMs += 100L
                val nextAmp = voiceRecorder.currentNormalizedAmplitude()
                recordingAmplitude = nextAmp
                val nextList = (recordingWaveform + nextAmp)
                recordingWaveform = if (nextList.size > 18) nextList.takeLast(18) else nextList
                recordingSeconds = (elapsedMs / 1000L).toInt()
            }
            if (isRecordingAudio && recordingSeconds >= VoiceNoteRecorder.MAX_DURATION_SEC) {
                finishRecordingForReview()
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

    val cameraPreviewLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { capturedBitmap ->
        if (capturedBitmap != null && conversation != null && currentUserProfile != null) {
            scope.launch {
                val base64 = withContext(Dispatchers.IO) {
                    ImageUtils.encodeBitmapToCompressedBase64(capturedBitmap)
                }
                if (base64 == null) {
                    Toast.makeText(context, "Could not process captured photo.", Toast.LENGTH_SHORT).show()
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

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraPreviewLauncher.launch(null)
        } else {
            Toast.makeText(context, "Camera permission is needed to take photos.", Toast.LENGTH_SHORT).show()
        }
    }

    val requestCaptureCameraPhoto: () -> Unit = {
        val hasCamera = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCamera) {
            cameraPreviewLauncher.launch(null)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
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
                    if (isSelectionMode) {
                        val selectedMessages = liveMessages.filter { it.id.orEmpty() in selectedMessageIds }
                        val canDeleteAll = selectedMessages.isNotEmpty() && selectedMessages.all { it.senderId == viewModel.currentUserId }
                        MultiSelectTopBar(
                            selectedCount = selectedMessages.size,
                            canDeleteAll = canDeleteAll,
                            onCopy = {
                                val combined = selectedMessages
                                    .mapNotNull { it.text?.takeIf(String::isNotBlank) }
                                    .joinToString("\n")
                                if (combined.isNotBlank()) {
                                    clipboardManager.setText(AnnotatedString(combined))
                                    Toast.makeText(context, "Copied ${selectedMessages.size} message(s)", Toast.LENGTH_SHORT).show()
                                }
                                isSelectionMode = false
                                selectedMessageIds = emptySet()
                            },
                            onStar = {
                                selectedMessages.forEach { selected ->
                                    val msgId = selected.id.orEmpty()
                                    if (msgId.isNotBlank() && msgId !in starredMessageIds) {
                                        com.example.privacy.StarredMessagesStore.toggleStar(
                                            context = context,
                                            record = com.example.privacy.StarredMessageRecord(
                                                conversationId = viewModel.conversationId,
                                                conversationTitle = title,
                                                messageId = msgId,
                                                senderName = selected.senderName.orEmpty().ifBlank { "Member" },
                                                text = selected.text.orEmpty(),
                                                messageType = selected.type ?: Message.TYPE_TEXT,
                                                starredAtMs = System.currentTimeMillis()
                                            )
                                        )
                                    }
                                }
                                Toast.makeText(context, "Starred ${selectedMessages.size} message(s)", Toast.LENGTH_SHORT).show()
                                isSelectionMode = false
                                selectedMessageIds = emptySet()
                            },
                            onDelete = {
                                if (canDeleteAll) showMultiDeleteConfirm = true
                            },
                            onCancel = {
                                isSelectionMode = false
                                selectedMessageIds = emptySet()
                            },
                            modifier = Modifier.height(58.dp)
                        )
                    } else {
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
                                        text = { Text("Media, links, docs & voice") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            showGalleryDialog = true
                                        }
                                    )
                                    if (scheduledForChat.isNotEmpty()) {
                                        DropdownMenuItem(
                                            text = { Text("Scheduled messages (${scheduledForChat.size})") },
                                            leadingIcon = {
                                                Icon(Icons.Rounded.Schedule, contentDescription = null)
                                            },
                                            onClick = {
                                                showOverflowMenu = false
                                                showScheduledSheet = true
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Select messages") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Checklist, contentDescription = null)
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            isSelectionMode = true
                                            selectedMessageIds = emptySet()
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
                    }
                    HorizontalDivider(
                        thickness = 0.6.dp,
                        color = tokens.borderMid
                    )
                }
                AnimatedVisibility(visible = showSearchBar) {
                    ChatRoomSearchBar(
                        query = inChatSearchQuery,
                        matchCount = searchMatchIndices.size,
                        activeMatchPosition = if (searchMatchIndices.isEmpty()) 0 else activeSearchMatchPos.coerceIn(0, searchMatchIndices.lastIndex),
                        onQueryChange = { next ->
                            inChatSearchQuery = next
                        },
                        onPreviousMatch = {
                            if (searchMatchIndices.isNotEmpty()) {
                                val nextPos = if (activeSearchMatchPos <= 0) {
                                    searchMatchIndices.lastIndex
                                } else {
                                    activeSearchMatchPos - 1
                                }
                                activeSearchMatchPos = nextPos
                                scope.launch {
                                    listState.animateScrollToItem(searchMatchIndices[nextPos])
                                }
                            }
                        },
                        onNextMatch = {
                            if (searchMatchIndices.isNotEmpty()) {
                                val nextPos = if (activeSearchMatchPos >= searchMatchIndices.lastIndex) {
                                    0
                                } else {
                                    activeSearchMatchPos + 1
                                }
                                activeSearchMatchPos = nextPos
                                scope.launch {
                                    listState.animateScrollToItem(searchMatchIndices[nextPos])
                                }
                            }
                        },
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

                val activeVoiceId = voicePlaybackState.activeMessageId?.takeIf { it != voicePreviewId }
                val activeVoiceMessage = remember(activeVoiceId, liveMessages) {
                    activeVoiceId?.let { id -> liveMessages.firstOrNull { it.id == id } }
                }
                AnimatedVisibility(
                    visible = activeVoiceId != null,
                    enter = fadeIn(tween(160, easing = UniversMotion.FluidOutEasing)) +
                        expandVertically(tween(200, easing = UniversMotion.FluidOutEasing)),
                    exit = fadeOut(tween(120)) +
                        shrinkVertically(tween(160, easing = UniversMotion.FluidOutEasing))
                ) {
                    VoicePlaybackMiniBar(
                        playbackState = voicePlaybackState,
                        senderName = activeVoiceMessage?.senderName.orEmpty().ifBlank { title },
                        onTogglePlayPause = {
                            if (activeVoiceMessage != null) {
                                onToggleVoicePlaybackAction(activeVoiceMessage)
                            } else {
                                voicePlayer.stop()
                            }
                        },
                        onCycleSpeed = onCycleVoiceSpeedAction,
                        onClose = { voicePlayer.stop() }
                    )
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
                                val onOpenLightboxImage = remember(sharedMediaItems) {
                                    { msg: Message, bmp: Bitmap, name: String, text: String ->
                                        val msgId = msg.id
                                        val idx = if (!msgId.isNullOrBlank()) {
                                            sharedMediaItems.indexOfFirst { it.id == msgId }
                                        } else {
                                            -1
                                        }
                                        if (idx >= 0) {
                                            mediaViewerState = sharedMediaItems to idx
                                        } else {
                                            mediaViewerState = listOf(
                                                com.example.ui.components.MediaViewerItem.LocalBitmap(
                                                    bitmap = bmp,
                                                    senderName = name,
                                                    caption = text
                                                )
                                            ) to 0
                                        }
                                    }
                                }
                                val onOpenLightboxImageUrl = remember(sharedMediaItems) {
                                    { url: String, name: String ->
                                        val idx = sharedMediaItems.indexOfFirst { item ->
                                            item is com.example.ui.components.MediaViewerItem.RemoteUrl && item.url == url
                                        }
                                        if (idx >= 0) {
                                            mediaViewerState = sharedMediaItems to idx
                                        } else {
                                            mediaViewerState = listOf(
                                                com.example.ui.components.MediaViewerItem.RemoteUrl(
                                                    url = url,
                                                    senderName = name,
                                                    caption = ""
                                                )
                                            ) to 0
                                        }
                                    }
                                }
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
                                    onOpenImageUrl = onOpenLightboxImageUrl,
                                    onToggleVoicePlayback = onToggleVoicePlaybackAction,
                                    onCycleVoiceSpeed = onCycleVoiceSpeedAction,
                                    onSeekVoice = onSeekVoiceAction,
                                    onSwipeReply = onSwipeReplyAction,
                                    onRetryFailedMessage = onRetryFailedAction,
                                    onDismissFailedMessage = onDismissFailedAction,
                                    starredMessageIds = starredMessageIds,
                                    highlightedMessageId = temporaryHighlightMessageId ?: activeSearchMatchMessageId,
                                    onClickReplyPreview = jumpToMessage,
                                    replyCountsByMessageId = replyCountsByMessageId,
                                    onOpenThread = { msg -> threadRootMessage = msg },
                                    isSelectionMode = isSelectionMode,
                                    selectedMessageIds = selectedMessageIds,
                                    onToggleSelect = { msgId ->
                                        if (msgId.isNotBlank()) {
                                            selectedMessageIds = if (msgId in selectedMessageIds) {
                                                selectedMessageIds - msgId
                                            } else {
                                                selectedMessageIds + msgId
                                            }
                                        }
                                    },
                                    unreadDividerMessageId = unreadDividerMessageId,
                                    unreadDividerCount = initialUnreadCount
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

                if (remindersForChat.isNotEmpty()) {
                    ActiveRemindersBanner(
                        reminders = remindersForChat,
                        onJumpToMessage = { targetId -> jumpToMessage(targetId) },
                        onDismissReminder = { reminderId ->
                            com.example.privacy.ScheduledMessagesStore.removeReminderById(context, reminderId)
                        }
                    )
                }

                if (scheduledForChat.isNotEmpty()) {
                    ScheduledMessagesCompactBar(
                        count = scheduledForChat.size,
                        nextTimeMs = scheduledForChat.first().scheduledForMs,
                        onClick = { showScheduledSheet = true }
                    )
                }

                val activeMentionQuery = remember(draftText) { extractActiveMentionQuery(draftText) }
                if (activeMentionQuery != null && editingMessage == null && !isRecordingAudio && pendingVoiceReview == null && mentionCandidates.isNotEmpty()) {
                    MentionAutocompleteStrip(
                        query = activeMentionQuery,
                        candidates = mentionCandidates,
                        onSelect = { person ->
                            val chosenHandle = person.handle.orEmpty().removePrefix("@")
                                .ifBlank { person.displayName.orEmpty().substringBefore(" ").ifBlank { "member" } }
                            val updated = applyMentionSelection(draftText, chosenHandle)
                            draftText = updated
                            onDraftTextChanged(updated)
                        }
                    )
                }

                val bannerTarget = editingMessage ?: replyingTo
                AnimatedVisibility(
                    visible = bannerTarget != null,
                    enter = fadeIn(tween(160, easing = UniversMotion.FluidOutEasing)) +
                        expandVertically(tween(200, easing = UniversMotion.FluidOutEasing)),
                    exit = fadeOut(tween(120)) +
                        shrinkVertically(tween(160, easing = UniversMotion.FluidOutEasing))
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (tokens.isOled) Color(0xFF0A0A0A) else if (tokens.isDark) tokens.surfaceElevated else Color(0xFFFFFFFF),
                        border = androidx.compose.foundation.BorderStroke(1.dp, tokens.borderArchitectural),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .height(IntrinsicSize.Min)
                                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(tokens.accentBlue)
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
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.textPrimary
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
                        visible = isTrayOpen && !isRecordingAudio && pendingVoiceReview == null,
                        onPickPhoto = {
                            isTrayOpen = false
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onCaptureCamera = {
                            isTrayOpen = false
                            requestCaptureCameraPhoto()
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

                    val reviewDraft = pendingVoiceReview
                    if (reviewDraft != null && !isRecordingAudio) {
                        val isPreviewActive = voicePlaybackState.activeMessageId == voicePreviewId
                        VoiceReviewBar(
                            durationSec = reviewDraft.durationSec,
                            waveform = pendingVoiceWaveform,
                            isPlaying = isPreviewActive && voicePlaybackState.isPlaying,
                            isBuffering = isPreviewActive && voicePlaybackState.isBuffering,
                            progress = if (isPreviewActive) voicePlaybackState.progress else 0f,
                            positionSec = if (isPreviewActive) voicePlaybackState.positionSec else 0,
                            onTogglePlay = {
                                voicePlayer.toggleLocalFilePlayback(voicePreviewId, reviewDraft.file)
                            },
                            onDiscard = discardVoiceReview,
                            onSend = sendVoiceReview,
                            onSeek = if (isPreviewActive) {
                                { fraction -> voicePlayer.seekTo(voicePreviewId, fraction) }
                            } else {
                                null
                            }
                        )
                    } else {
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
                            recordingWaveform = recordingWaveform,
                            onStartVoiceRecord = requestStartVoiceRecording,
                            onCancelVoiceRecord = {
                                isRecordingAudio = false
                                recordingAmplitude = 0.15f
                                recordingWaveform = emptyList()
                                voiceRecorder.cancel()
                            },
                            onSendVoiceRecord = finishRecordingForReview,
                            onOpenStickers = { showStickerGifPicker = true },
                            onScheduleSend = if (editingMessage == null) {
                                { showSchedulePickerForDraft = true }
                            } else null,
                            enterKeySends = enterKeySends
                        )
                    }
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
            },
            onViewThread = if ((replyCountsByMessageId[liveMsg.id.orEmpty()] ?: 0) > 0) {
                { threadRootMessage = liveMsg }
            } else null,
            onSetReminder = {
                reminderTargetMessage = liveMsg
            },
            onSelectMultiple = {
                val msgId = liveMsg.id.orEmpty()
                isSelectionMode = true
                selectedMessageIds = if (msgId.isNotBlank()) setOf(msgId) else emptySet()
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

    mediaViewerState?.let { (items, initialIndex) ->
        com.example.ui.components.FullScreenMediaViewerDialog(
            items = items,
            initialIndex = initialIndex,
            onDismiss = { mediaViewerState = null }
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
                openBitmapInViewer(bmp, sender, cap)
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
                openBitmapInViewer(bmp, sender, cap)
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
                openBitmapInViewer(bmp, sender, cap)
            },
            onOpenRemotePhoto = { url, sender ->
                showGalleryDialog = false
                openRemoteInViewer(url, sender)
            },
            onJumpToMessage = { msgId ->
                showGalleryDialog = false
                jumpToMessage(msgId)
            },
            onDismiss = { showGalleryDialog = false }
        )
    }

    if (showSchedulePickerForDraft) {
        val draftSnapshot = draftText.trim()
        ScheduleTimePickerDialog(
            title = "Schedule message",
            confirmHint = "Send automatically while this chat is open or next time you visit.",
            previewText = draftSnapshot.ifBlank { null },
            onSelectTime = { scheduledTimeMs ->
                showSchedulePickerForDraft = false
                if (draftSnapshot.isNotBlank()) {
                    com.example.privacy.ScheduledMessagesStore.scheduleMessage(
                        context = context,
                        record = com.example.privacy.ScheduledMessageRecord(
                            conversationId = viewModel.conversationId,
                            conversationTitle = title,
                            text = draftSnapshot,
                            scheduledForMs = scheduledTimeMs,
                            replyToMessageId = replyingTo?.id,
                            replyToPreview = replyingTo?.text?.take(120)
                        )
                    )
                    draftText = ""
                    onDraftTextChanged("")
                    viewModel.setReplyTarget(null)
                    Toast.makeText(
                        context,
                        "Scheduled for ${formatScheduleTimestamp(scheduledTimeMs)}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onDismiss = { showSchedulePickerForDraft = false }
        )
    }

    reschedulingItem?.let { item ->
        ScheduleTimePickerDialog(
            title = "Reschedule message",
            confirmHint = "Pick a new send time for this message.",
            previewText = item.text,
            onSelectTime = { newTimeMs ->
                com.example.privacy.ScheduledMessagesStore.rescheduleMessage(context, item.id, newTimeMs)
                reschedulingItem = null
                Toast.makeText(context, "Rescheduled for ${formatScheduleTimestamp(newTimeMs)}", Toast.LENGTH_SHORT).show()
            },
            onClear = {
                com.example.privacy.ScheduledMessagesStore.removeScheduled(context, item.id)
                reschedulingItem = null
                Toast.makeText(context, "Scheduled message cancelled", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { reschedulingItem = null }
        )
    }

    if (showScheduledSheet) {
        ScheduledMessagesSheet(
            items = scheduledForChat,
            onSendNow = { item ->
                val conv = conversation
                val profile = currentUserProfile
                com.example.privacy.ScheduledMessagesStore.removeScheduled(context, item.id)
                if (conv != null && profile != null) {
                    viewModel.sendOrEditText(
                        conversation = conv,
                        senderProfile = profile,
                        text = item.text,
                        peerE2eeKey = peerE2eeKey,
                        linkPreviewsEnabled = linkPreviewsEnabled
                    ) {}
                    Toast.makeText(context, "Message sent", Toast.LENGTH_SHORT).show()
                }
                if (scheduledForChat.size <= 1) showScheduledSheet = false
            },
            onReschedule = { item ->
                showScheduledSheet = false
                reschedulingItem = item
            },
            onCancel = { item ->
                com.example.privacy.ScheduledMessagesStore.removeScheduled(context, item.id)
                Toast.makeText(context, "Scheduled message removed", Toast.LENGTH_SHORT).show()
                if (scheduledForChat.size <= 1) showScheduledSheet = false
            },
            onDismiss = { showScheduledSheet = false }
        )
    }

    reminderTargetMessage?.let { msg ->
        val msgId = msg.id.orEmpty()
        val hasExisting = remindersForChat.any { it.messageId == msgId }
        ScheduleTimePickerDialog(
            title = "Remind me about this",
            confirmHint = "Pinned at the top of this chat until you jump to it or dismiss.",
            previewText = RichMessageMedia.formatCompactPreviewText(msg.text).ifBlank { "Media message" },
            onSelectTime = { remindAtMs ->
                if (msgId.isNotBlank()) {
                    com.example.privacy.ScheduledMessagesStore.setReminder(
                        context = context,
                        record = com.example.privacy.MessageReminderRecord(
                            conversationId = viewModel.conversationId,
                            messageId = msgId,
                            senderName = msg.senderName.orEmpty().ifBlank { "Member" },
                            previewText = RichMessageMedia.formatCompactPreviewText(msg.text).ifBlank { "Media message" },
                            remindAtMs = remindAtMs
                        )
                    )
                    Toast.makeText(context, "Reminder set for ${formatScheduleTimestamp(remindAtMs)}", Toast.LENGTH_SHORT).show()
                }
                reminderTargetMessage = null
            },
            onClear = if (hasExisting) {
                {
                    com.example.privacy.ScheduledMessagesStore.removeReminder(context, viewModel.conversationId, msgId)
                    reminderTargetMessage = null
                    Toast.makeText(context, "Reminder cleared", Toast.LENGTH_SHORT).show()
                }
            } else null,
            onDismiss = { reminderTargetMessage = null }
        )
    }

    threadRootMessage?.let { root ->
        val rootId = root.id.orEmpty()
        val threadReplies = remember(liveMessages, rootId) {
            liveMessages.filter { it.replyToMessageId == rootId }
        }
        ReplyThreadPreviewSheet(
            rootMessage = root,
            replies = threadReplies,
            onJumpToMessage = jumpToMessage,
            onReplyToRoot = { target ->
                viewModel.setReplyTarget(target)
            },
            onDismiss = { threadRootMessage = null }
        )
    }

    if (showMultiDeleteConfirm) {
        val toDelete = liveMessages.filter { it.id.orEmpty() in selectedMessageIds && it.senderId == viewModel.currentUserId }
        AlertDialog(
            onDismissRequest = { showMultiDeleteConfirm = false },
            title = { Text("Delete ${toDelete.size} message(s)?", fontWeight = FontWeight.Bold) },
            text = { Text("These messages will be removed from the conversation.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        toDelete.forEach { viewModel.deleteMessage(it) }
                        showMultiDeleteConfirm = false
                        isSelectionMode = false
                        selectedMessageIds = emptySet()
                    }
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold, color = tokens.textPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMultiDeleteConfirm = false }) {
                    Text("Cancel", color = tokens.textSecondary)
                }
            }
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
                isConnectingColdStart -> tokens.textSecondary
                typingHeaderSubtitle != null -> tokens.textPrimary
                activeDirectStatus != null -> tokens.textPrimary.copy(alpha = 0.86f)
                isOtherOnline -> tokens.textPrimary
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
    onOpenImage: (Message, Bitmap, String, String) -> Unit,
    onOpenImageUrl: (String, String) -> Unit,
    onToggleVoicePlayback: (Message) -> Unit,
    onCycleVoiceSpeed: () -> Unit,
    onSeekVoice: (Message, Float) -> Unit,
    onSwipeReply: (Message) -> Unit,
    onRetryFailedMessage: (String) -> Unit = {},
    onDismissFailedMessage: (String) -> Unit = {},
    starredMessageIds: Set<String> = emptySet(),
    highlightedMessageId: String? = null,
    onClickReplyPreview: ((String) -> Unit)? = null,
    replyCountsByMessageId: Map<String, Int> = emptyMap(),
    onOpenThread: ((Message) -> Unit)? = null,
    isSelectionMode: Boolean = false,
    selectedMessageIds: Set<String> = emptySet(),
    onToggleSelect: ((String) -> Unit)? = null,
    unreadDividerMessageId: String? = null,
    unreadDividerCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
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
            val isHighlightedMatch = highlightedMessageId != null && msg.id == highlightedMessageId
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
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (isHighlightedMatch) tokens.accentBlue.copy(alpha = 0.14f) else Color.Transparent
                    )
                    .animateItem(
                        fadeInSpec = Motion.fadeTween(),
                        fadeOutSpec = Motion.fadeTween(),
                        placementSpec = tween(durationMillis = 160, easing = UniversMotion.FluidOutEasing)
                    )
            ) {
                if (row.showDayHeader) {
                    DayDividerPill(label = row.dayHeaderLabel)
                }
                if (unreadDividerMessageId != null && msg.id == unreadDividerMessageId && unreadDividerCount > 0) {
                    UnreadDividerBanner(unreadCount = unreadDividerCount)
                }

                val msgId = msg.id.orEmpty()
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
                        onInspectReactions = { onInspectReactions(msgId) },
                        onVotePoll = { optionIdx -> onVotePoll(msg, optionIdx) },
                        onOpenImage = { bmp -> onOpenImage(msg, bmp, msg.senderName.orEmpty(), msg.text.orEmpty()) },
                        onOpenImageUrl = { url -> onOpenImageUrl(url, msg.senderName.orEmpty()) },
                        voicePlaybackStateFlow = voicePlaybackStateFlow,
                        onToggleVoicePlayback = onToggleVoicePlayback,
                        onCycleVoiceSpeed = onCycleVoiceSpeed,
                        onSeekVoice = onSeekVoice,
                        showLinkPreviews = showLinkPreviews,
                        animateEntrance = shouldAnimateEntrance,
                        senderProfileColorId = senderProfileColorId,
                        isStarred = msgId in starredMessageIds,
                        onClickReplyPreview = onClickReplyPreview,
                        replyCount = replyCountsByMessageId[msgId] ?: 0,
                        onOpenThread = onOpenThread?.let { open -> { open(msg) } },
                        isSelectionMode = isSelectionMode,
                        isSelected = msgId in selectedMessageIds,
                        onToggleSelect = onToggleSelect?.let { toggle -> { toggle(msgId) } }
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
