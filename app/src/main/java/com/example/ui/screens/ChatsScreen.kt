package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.FirebaseBootstrap
import com.example.data.model.CallSession
import com.example.data.model.CallTarget
import com.example.data.model.Conversation
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.toMillisSafe
import com.example.notifications.NotificationPreviewResolver
import com.example.privacy.DeviceLockAuthResult
import com.example.privacy.DeviceLockAuthenticator
import com.example.ui.components.GlassSurface
import com.example.ui.components.Motion
import com.example.ui.components.UniversChatsSkeletonLoading
import com.example.ui.components.UserAvatar
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.viewmodel.ChatFilter
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsScreen(
    currentUserId: String,
    currentUserProfile: UserProfile?,
    conversationsState: UiState<List<Conversation>>,
    peopleState: UiState<List<UserProfile>>,
    searchQuery: String,
    selectedFilter: ChatFilter,
    selectedConversationId: String?,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (ChatFilter) -> Unit,
    onOpenConversation: (String) -> Unit,
    onStartDirectChat: (UserProfile) -> Unit,
    onCreateGroupChat: (title: String, topic: String, photoUrl: String?, members: List<UserProfile>) -> Unit,
    onDeleteConversation: (Conversation, nextAdminUserId: String?, onResult: (Boolean) -> Unit) -> Unit = { _, _, onResult -> onResult(false) },
    onProfileClick: () -> Unit = {},
    onOpenDrawer: (() -> Unit)? = null,
    onOpenNotifications: (() -> Unit)? = null,
    blockedUserIds: Set<String> = emptySet(),
    matchedContactUserIds: Set<String> = emptySet(),
    localContactNamesByHash: Map<String, String> = emptyMap(),
    strictContactPrivacy: Boolean = true,
    callHistory: List<CallSession> = emptyList(),
    onTogglePinConversation: (Conversation) -> Unit = {},
    onToggleMuteConversation: (Conversation) -> Unit = {},
    onToggleMarkUnread: (Conversation) -> Unit = {},
    onStartCall: (target: CallTarget, isVideoCall: Boolean) -> Unit = { _, _ -> },
    externalNewChatTrigger: Int = 0,
    externalNewGroupTrigger: Int = 0,
    externalCallHistoryTrigger: Int = 0,
    chatDrafts: Map<String, String> = emptyMap(),
    onLookupPhone: ((String, (UserProfile?, String?) -> Unit) -> Unit)? = null,
    onLookupUsername: ((String, (UserProfile?, String?) -> Unit) -> Unit)? = null,
    onRetry: () -> Unit = {},
    hasFloatingBottomBar: Boolean = false,
    hiddenConversationIds: Set<String> = emptySet(),
    chatPreviewHiddenIds: Set<String> = emptySet(),
    globalShowMessagePreviews: Boolean = true,
    onToggleHideConversation: (Conversation, Boolean) -> Unit = { _, _ -> },
    onLockedFolderOpenChanged: (Boolean) -> Unit = {},
    pendingOutboxCount: Int = 0,
    isFlushingOutbox: Boolean = false,
    isOutboxOnline: Boolean = true,
    onFlushOutbox: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current
    val accentPrimary = tokens.accentBlue

    var showNewChatDialog by remember { mutableStateOf(false) }
    var openDialogInGroupMode by remember { mutableStateOf(false) }
    var showCallHistoryDialog by remember { mutableStateOf(false) }
    var optionsTargetConversation by remember { mutableStateOf<Conversation?>(null) }
    var leaveGroupPickAdminTarget by remember { mutableStateOf<Conversation?>(null) }
    var isSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var isLockedFolderOpen by remember { mutableStateOf(false) }
    var showNoLockScreenDialog by remember { mutableStateOf(false) }
    var decryptedPreviews by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var previewFetchTimestamps by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    val pendingDeleteIds = remember { mutableStateListOf<String>() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                isLockedFolderOpen = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            onLockedFolderOpenChanged(false)
        }
    }

    LaunchedEffect(isLockedFolderOpen) {
        onLockedFolderOpenChanged(isLockedFolderOpen)
    }

    BackHandler(enabled = isLockedFolderOpen) {
        isLockedFolderOpen = false
    }

    LaunchedEffect(externalNewChatTrigger) {
        if (externalNewChatTrigger > 0) {
            openDialogInGroupMode = false
            showNewChatDialog = true
        }
    }
    LaunchedEffect(externalNewGroupTrigger) {
        if (externalNewGroupTrigger > 0) {
            openDialogInGroupMode = true
            showNewChatDialog = true
        }
    }
    LaunchedEffect(externalCallHistoryTrigger) {
        if (externalCallHistoryTrigger > 0) {
            showCallHistoryDialog = true
        }
    }

    val peopleList = (peopleState as? UiState.Success)?.data.orEmpty()
    val peopleMap = remember(peopleList) {
        peopleList.mapNotNull { p -> p.userId?.takeIf(String::isNotBlank)?.let { it to p } }.toMap()
    }
    val peopleNameMap = remember(peopleList) {
        peopleList.mapNotNull { p -> p.userId?.takeIf(String::isNotBlank)?.let { it to p.displayName.orEmpty() } }.toMap()
    }
    val allConversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val (normalConversations, hiddenConversations) = remember(allConversations, hiddenConversationIds, pendingDeleteIds.size) {
        val normal = ArrayList<Conversation>(allConversations.size)
        val hidden = ArrayList<Conversation>()
        for (conv in allConversations) {
            val cid = conv.id.orEmpty()
            if (cid.isBlank() || cid in pendingDeleteIds) continue
            if (cid in hiddenConversationIds) {
                hidden.add(conv)
            } else {
                normal.add(conv)
            }
        }
        hidden.sortWith(
            compareByDescending<Conversation> { it.isPinnedBy(currentUserId) }
                .thenByDescending {
                    (it.lastMessageAt ?: it.updatedAt ?: it.createdAt)?.toMillisSafe() ?: 0L
                }
        )
        normal.toList() to hidden.toList()
    }

    LaunchedEffect(hiddenConversations.isEmpty()) {
        if (hiddenConversations.isEmpty() && isLockedFolderOpen) {
            isLockedFolderOpen = false
        }
    }

    // Decrypt latest message previews on-device when global + per-chat preview are enabled.
    LaunchedEffect(
        allConversations,
        currentUserId,
        globalShowMessagePreviews,
        chatPreviewHiddenIds,
        hiddenConversationIds,
        isLockedFolderOpen
    ) {
        if (!globalShowMessagePreviews || currentUserId.isBlank()) {
            if (decryptedPreviews.isNotEmpty()) decryptedPreviews = emptyMap()
            if (previewFetchTimestamps.isNotEmpty()) previewFetchTimestamps = emptyMap()
            return@LaunchedEffect
        }
        val activeIds = allConversations.mapNotNull { it.id?.takeIf(String::isNotBlank) }.toSet()
        val allowed = decryptedPreviews.filterKeys { cid ->
            cid in activeIds &&
                cid !in chatPreviewHiddenIds &&
                (cid !in hiddenConversationIds || isLockedFolderOpen)
        }
        if (allowed.size != decryptedPreviews.size) {
            decryptedPreviews = allowed
        }
        val validTimestamps = previewFetchTimestamps.filterKeys { cid ->
            cid in activeIds &&
                cid !in chatPreviewHiddenIds &&
                (cid !in hiddenConversationIds || isLockedFolderOpen)
        }
        if (validTimestamps.size != previewFetchTimestamps.size) {
            previewFetchTimestamps = validTimestamps
        }

        val candidates = allConversations.mapNotNull { conv ->
            val cid = conv.id.orEmpty()
            if (cid.isBlank()) return@mapNotNull null
            if (cid in chatPreviewHiddenIds) return@mapNotNull null
            if (cid in hiddenConversationIds && !isLockedFolderOpen) return@mapNotNull null
            if (!NotificationPreviewResolver.isEncryptedPlaceholder(conv.lastMessageText)) return@mapNotNull null
            val lastTs = (conv.lastMessageAt ?: conv.updatedAt ?: conv.createdAt)?.toMillisSafe() ?: 0L
            val otherId = conv.otherParticipantId(currentUserId)
            val peerKey = otherId?.let { peopleMap[it]?.e2eeIdentityKey }
            val cacheStamp = lastTs xor peerKey.orEmpty().hashCode().toLong()
            if (previewFetchTimestamps[cid] == cacheStamp) return@mapNotNull null
            Triple(cid, cacheStamp, peerKey)
        }
        if (candidates.isEmpty()) return@LaunchedEffect

        val db = runCatching { FirebaseBootstrap.firestore(context) }.getOrNull() ?: return@LaunchedEffect
        val results = kotlinx.coroutines.coroutineScope {
            candidates.map { (cid, cacheStamp, peerKey) ->
                this.async(kotlinx.coroutines.Dispatchers.IO) {
                    val plaintext = NotificationPreviewResolver.decryptLatestMessagePreview(
                        context = context,
                        db = db,
                        currentUserId = currentUserId,
                        conversationId = cid,
                        peerPublicKeyB64 = peerKey
                    )
                    Triple(cid, cacheStamp, plaintext)
                }
            }.awaitAll()
        }
        val updatedPreviews = decryptedPreviews.toMutableMap()
        val updatedTimestamps = previewFetchTimestamps.toMutableMap()
        for ((cid, cacheStamp, plaintext) in results) {
            if (!plaintext.isNullOrBlank()) {
                updatedPreviews[cid] = plaintext
                updatedTimestamps[cid] = cacheStamp
            } else if (peopleMap.isNotEmpty()) {
                // Only cache failed attempt once peer keys are loaded so transient startup skips still retry
                updatedTimestamps[cid] = cacheStamp
                updatedPreviews.remove(cid)
            }
        }
        previewFetchTimestamps = updatedTimestamps.toMap()
        decryptedPreviews = updatedPreviews.toMap()
    }

    val (connectedUserIds, unreadConvCount, tabCounts) = remember(normalConversations, currentUserId, blockedUserIds) {
        val partners = HashSet<String>(normalConversations.size)
        var directCount = 0
        var groupCount = 0
        var unreadCount = 0
        for (conv in normalConversations) {
            when (conv.type) {
                Conversation.TYPE_DIRECT -> directCount++
                Conversation.TYPE_GROUP -> groupCount++
            }
            if (conv.unreadCountFor(currentUserId) > 0L) unreadCount++
            for (uid in conv.members.orEmpty()) {
                if (uid.isNotBlank() && uid != currentUserId && uid !in blockedUserIds) {
                    partners.add(uid)
                }
            }
        }
        val counts = mapOf(
            ChatFilter.ALL to normalConversations.size,
            ChatFilter.DIRECT to directCount,
            ChatFilter.GROUPS to groupCount,
            ChatFilter.UNREAD to unreadCount
        )
        Triple(partners.toSet(), unreadCount, counts)
    }

    val lockedUnreadCount = remember(hiddenConversations, currentUserId) {
        hiddenConversations.count { it.unreadCountFor(currentUserId) > 0L }
    }

    val knownContactIds = remember(connectedUserIds, matchedContactUserIds) {
        connectedUserIds + matchedContactUserIds
    }

    // Isolate active contacts to only genuine contacts (phonebook matches + conversation partners)
    val (activeContacts, onlineCount) = remember(peopleList, blockedUserIds, knownContactIds, currentUserId) {
        val nowMillis = System.currentTimeMillis()
        val seenIds = HashSet<String>()
        val contacts = ArrayList<UserProfile>(minOf(peopleList.size, knownContactIds.size))
        var online = 0
        for (person in peopleList) {
            val uid = person.userId.orEmpty()
            if (uid.isNotBlank() &&
                uid in knownContactIds &&
                uid !in blockedUserIds &&
                uid != currentUserId &&
                seenIds.add(uid)
            ) {
                contacts.add(person)
                if (person.isCurrentlyOnline(nowMillis)) online++
            }
        }
        contacts.sortByDescending { it.isCurrentlyOnline(nowMillis) }
        contacts.toList() to online
    }

    val hasMissedCallAlert = remember(callHistory, currentUserId) {
        callHistory.take(5).any {
            it.callerId != currentUserId && (it.status == CallSession.STATUS_MISSED || it.status == CallSession.STATUS_DECLINED)
        }
    }

    val searchFocusRequester = remember { FocusRequester() }
    var searchFocused by remember { mutableStateOf(false) }

    LaunchedEffect(isSearchExpanded) {
        if (isSearchExpanded) {
            delay(120L)
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            val topBarBg = if (tokens.isDark) com.example.ui.theme.TelegramDarkBar else Color(0xFFFFFFFF)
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
                        .padding(start = 12.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isLockedFolderOpen) {
                        IconButton(
                            onClick = {
                                haptics.lightTap()
                                isLockedFolderOpen = false
                            },
                            modifier = Modifier.testTag("locked_chats_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to chats",
                                tint = tokens.textPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Locked chats",
                                style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                                fontWeight = FontWeight.Bold,
                                color = tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${hiddenConversations.size} hidden • Auto-locks when you leave",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                color = tokens.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        HeaderCircleIconButton(
                            icon = Icons.Rounded.Lock,
                            contentDescription = "Lock hidden chats now",
                            iconTint = tokens.accentBlue,
                            testTag = "locked_chats_lock_now_button",
                            onClick = {
                                haptics.lightTap()
                                isLockedFolderOpen = false
                            }
                        )
                    } else if (!isSearchExpanded) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (onOpenDrawer != null) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            haptics.lightTap()
                                            onOpenDrawer()
                                        }
                                        .testTag("drawer_menu_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    UserAvatar(
                                        name = currentUserProfile?.displayName?.ifBlank { "Me" } ?: "Me",
                                        photoUrl = currentUserProfile?.photoUrl,
                                        size = 36.dp,
                                        showPresence = true,
                                        isOnline = currentUserProfile?.isOnline != false,
                                        showStoryRing = false,
                                        showGlassRing = true
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                            }

                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (conversationsState is UiState.Loading) {
                                        CircularProgressIndicator(
                                            color = tokens.accentCyan,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = if (conversationsState is UiState.Loading) {
                                            "Connecting…"
                                        } else {
                                            "Chats"
                                        },
                                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                val chatsReduceMotion = com.example.ui.components.useReduceMotion()
                                val chatsSubtitleText = when {
                                    conversationsState is UiState.Loading -> "Updating conversations…"
                                    onlineCount > 0 -> "$onlineCount online now"
                                    unreadConvCount > 0 -> "$unreadConvCount unread"
                                    else -> "Synced"
                                }
                                AnimatedContent(
                                    targetState = chatsSubtitleText,
                                    transitionSpec = {
                                        if (chatsReduceMotion) {
                                            fadeIn(Motion.fadeTween()) togetherWith fadeOut(Motion.fadeTween())
                                        } else {
                                            (fadeIn(tween(150)) + androidx.compose.animation.slideInVertically(tween(180)) { it / 2 }) togetherWith
                                                (fadeOut(tween(120)) + androidx.compose.animation.slideOutVertically(tween(150)) { -it / 2 })
                                        }
                                    },
                                    label = "chats_header_subtitle_morph"
                                ) { liveText ->
                                    Text(
                                        text = liveText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                        color = if (onlineCount > 0) tokens.successGreen else tokens.textSecondary,
                                        fontWeight = if (onlineCount > 0) FontWeight.Medium else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (onOpenNotifications != null) {
                                HeaderCircleIconButton(
                                    icon = Icons.Rounded.NotificationsNone,
                                    contentDescription = "Notifications center",
                                    showBadgeDot = unreadConvCount > 0 || hasMissedCallAlert,
                                    badgeColor = tokens.errorRed,
                                    iconTint = tokens.textPrimary,
                                    testTag = "header_notifications_button",
                                    onClick = {
                                        haptics.lightTap()
                                        onOpenNotifications()
                                    }
                                )
                            } else {
                                currentUserProfile?.let { me ->
                                    HeaderCircleIconButton(
                                        icon = Icons.Rounded.BookmarkBorder,
                                        contentDescription = "Saved Messages",
                                        iconTint = tokens.textPrimary,
                                        testTag = "header_saved_messages_button",
                                        onClick = {
                                            haptics.lightTap()
                                            onStartDirectChat(me)
                                        }
                                    )
                                }
                            }

                            HeaderCircleIconButton(
                                icon = Icons.Rounded.History,
                                contentDescription = "Call history",
                                iconTint = tokens.textPrimary,
                                testTag = "header_call_history_button",
                                onClick = {
                                    haptics.lightTap()
                                    showCallHistoryDialog = true
                                }
                            )

                            HeaderCircleIconButton(
                                icon = Icons.Rounded.Search,
                                contentDescription = "Search chats",
                                iconTint = tokens.textPrimary,
                                testTag = "chats_search_toggle_button",
                                onClick = {
                                    haptics.lightTap()
                                    isSearchExpanded = true
                                }
                            )
                        }
                    } else {
                        val searchBg = if (tokens.isDark) Color(0xFF151A24) else Color(0xFFF1F5F9)
                        val searchShape = RoundedCornerShape(14.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .clip(searchShape)
                                .background(searchBg)
                                .border(
                                    width = if (searchFocused) 1.4.dp else 0.75.dp,
                                    color = if (searchFocused) tokens.accentBlue else tokens.borderMid,
                                    shape = searchShape
                                )
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    haptics.lightTap()
                                    searchFocused = false
                                    isSearchExpanded = false
                                    onSearchQueryChange("")
                                },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("chats_search_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Close search",
                                    tint = tokens.textPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search chats, people, messages…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = onSearchQueryChange,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = tokens.textPrimary
                                    ),
                                    cursorBrush = SolidColor(tokens.accentCyan),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(searchFocusRequester)
                                        .onFocusChanged { searchFocused = it.isFocused }
                                        .testTag("chats_search_input")
                                )
                            }

                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        haptics.lightTap()
                                        onSearchQueryChange("")
                                    },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = tokens.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (!isLockedFolderOpen) {
                    TelegramFolderTabsBar(
                        selectedFilter = selectedFilter,
                        unreadConvCount = unreadConvCount,
                        onSelectFilter = onSelectFilter,
                        tabCounts = tabCounts
                    )
                }

                HorizontalDivider(
                    thickness = 0.6.dp,
                    color = tokens.borderMid
                )
            }
        },
        floatingActionButton = {
            // Only show standalone FAB when FloatingTabBar isn't already displaying its circular compose button
            if (!isLockedFolderOpen && !hasFloatingBottomBar) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = tokens.accentBlue,
                    contentColor = Color.White,
                    shadowElevation = 6.dp,
                    onClick = {
                        haptics.lightTap()
                        openDialogInGroupMode = false
                        showNewChatDialog = true
                    },
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = if (hasFloatingBottomBar) 78.dp else 4.dp)
                        .size(56.dp)
                        .testTag("new_chat_fab")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.new_chat),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (conversationsState) {
                is UiState.Loading -> {
                    UniversChatsSkeletonLoading()
                }
                is UiState.Error -> {
                    GlassSurface(
                        shape = RoundedCornerShape(28.dp),
                        contentPadding = PaddingValues(24.dp),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth()
                            .padding(24.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = conversationsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.errorRed,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            TextButton(
                                onClick = {
                                    haptics.lightTap()
                                    onRetry()
                                },
                                modifier = Modifier.testTag("retry_conversations_button")
                            ) {
                                Text(
                                    text = "Retry",
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.accentCyan
                                )
                            }
                        }
                    }
                }
                is UiState.Success -> {
                    val filtered = remember(
                        normalConversations,
                        searchQuery,
                        selectedFilter,
                        currentUserId,
                        decryptedPreviews
                    ) {
                        val seenIds = HashSet<String>(normalConversations.size)
                        val result = ArrayList<Conversation>(normalConversations.size)
                        val hasSearch = searchQuery.isNotBlank()
                        for (conv in normalConversations) {
                            val cid = conv.id.orEmpty()
                            if (cid.isBlank()) continue
                            val matchesFilter = when (selectedFilter) {
                                ChatFilter.ALL -> true
                                ChatFilter.DIRECT -> conv.type == Conversation.TYPE_DIRECT
                                ChatFilter.GROUPS -> conv.type == Conversation.TYPE_GROUP
                                ChatFilter.UNREAD -> conv.unreadCountFor(currentUserId) > 0L
                            }
                            if (!matchesFilter) continue
                            if (hasSearch) {
                                val title = conv.displayTitleFor(currentUserId)
                                val previewText = decryptedPreviews[cid] ?: conv.lastMessageText.orEmpty()
                                val matchesSearch = title.contains(searchQuery, ignoreCase = true) ||
                                    previewText.contains(searchQuery, ignoreCase = true) ||
                                    conv.topic.orEmpty().contains(searchQuery, ignoreCase = true)
                                if (!matchesSearch) continue
                            }
                            if (seenIds.add(cid)) {
                                result.add(conv)
                            }
                        }
                        result.sortWith(
                            compareByDescending<Conversation> { it.isPinnedBy(currentUserId) }
                                .thenByDescending {
                                    (it.lastMessageAt ?: it.updatedAt ?: it.createdAt)?.toMillisSafe() ?: 0L
                                }
                        )
                        result.toList()
                    }

                    val pinnedConversations = remember(normalConversations, currentUserId) {
                        normalConversations.filter { conv ->
                            val cid = conv.id.orEmpty()
                            cid.isNotBlank() && conv.isPinnedBy(currentUserId)
                        }
                    }

                    val chatsListState = rememberLazyListState()
                    val lockedListState = rememberLazyListState()

                    if (isLockedFolderOpen) {
                        LazyColumn(
                            state = lockedListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                top = 4.dp,
                                bottom = if (hasFloatingBottomBar) 128.dp else 104.dp
                            )
                        ) {
                            if (hiddenConversations.isEmpty()) {
                                item(key = "empty_locked_chats", contentType = "empty_state") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 32.dp, vertical = 48.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LockOpen,
                                            contentDescription = null,
                                            tint = tokens.textSecondary,
                                            modifier = Modifier.size(40.dp)
                                        )
                                        Text(
                                            text = "No locked chats",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = tokens.textPrimary
                                        )
                                        Text(
                                            text = "Long-press a conversation or open chat info to move it here.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textSecondary,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            } else {
                                itemsIndexed(
                                    items = hiddenConversations,
                                    key = { idx, conv -> "locked_${conv.id?.takeIf(String::isNotBlank) ?: idx}" },
                                    contentType = { _, _ -> "locked_conversation_row" }
                                ) { idx, conversation ->
                                    val convId = conversation.id.orEmpty()
                                    val otherId = conversation.otherParticipantId(currentUserId)
                                    val otherProfile = otherId?.let { peopleMap[it] }
                                    SwipeToDeleteConversationItem(
                                        conversation = conversation,
                                        currentUserId = currentUserId,
                                        otherProfile = otherProfile,
                                        isSelected = convId == selectedConversationId,
                                        isPendingDelete = convId in pendingDeleteIds,
                                        showBottomDivider = idx < hiddenConversations.lastIndex,
                                        draftText = chatDrafts[convId].orEmpty(),
                                        blockedUserIds = blockedUserIds,
                                        peopleNames = peopleNameMap,
                                        previewOverride = decryptedPreviews[convId],
                                        onOpen = { if (convId.isNotBlank()) onOpenConversation(convId) },
                                        onLongPress = { optionsTargetConversation = conversation },
                                        onTogglePin = { onTogglePinConversation(conversation) },
                                        onToggleMute = { onToggleMuteConversation(conversation) },
                                        onDeleteOrLeave = {
                                            val isLastAdmin = conversation.isGroupAdmin(currentUserId) &&
                                                (conversation.admins.orEmpty().toSet() - currentUserId).isEmpty() &&
                                                conversation.members.orEmpty().any { it.isNotBlank() && it != currentUserId }
                                            if (isLastAdmin) {
                                                leaveGroupPickAdminTarget = conversation
                                            } else {
                                                if (convId.isNotBlank() && convId !in pendingDeleteIds) {
                                                    pendingDeleteIds.add(convId)
                                                }
                                                onDeleteConversation(conversation, null) { success ->
                                                    if (!success && convId.isNotBlank()) {
                                                        pendingDeleteIds.remove(convId)
                                                    }
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = chatsListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                top = 4.dp,
                                bottom = if (hasFloatingBottomBar) 128.dp else 104.dp
                            )
                        ) {
                            // App-wide offline outbox queue status card
                            if (pendingOutboxCount > 0) {
                                item(key = "pending_outbox_banner", contentType = "outbox_banner") {
                                    val bannerShape = RoundedCornerShape(18.dp)
                                    val bannerBg = if (tokens.isDark) Color(0xFF1B3054) else Color(0xFFEAF2FF)
                                    val bannerBorder = tokens.accentCyan.copy(alpha = if (tokens.isDark) 0.42f else 0.28f)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 4.dp)
                                            .clip(bannerShape)
                                            .background(bannerBg)
                                            .border(0.75.dp, bannerBorder, bannerShape)
                                            .padding(horizontal = 14.dp, vertical = 9.dp)
                                            .testTag("pending_outbox_banner")
                                    ) {
                                        if (isFlushingOutbox) {
                                            CircularProgressIndicator(
                                                color = tokens.accentCyan,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.History,
                                                contentDescription = null,
                                                tint = tokens.accentCyan,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = when {
                                                isFlushingOutbox -> "Sending $pendingOutboxCount queued ${if (pendingOutboxCount == 1) "message" else "messages"}…"
                                                isOutboxOnline -> "$pendingOutboxCount queued ${if (pendingOutboxCount == 1) "message" else "messages"} waiting to send"
                                                else -> "$pendingOutboxCount queued · Will auto-send when online"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = tokens.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isOutboxOnline && !isFlushingOutbox) {
                                            TextButton(
                                                onClick = {
                                                    haptics.lightTap()
                                                    onFlushOutbox()
                                                },
                                                modifier = Modifier.testTag("flush_outbox_button")
                                            ) {
                                                Text(
                                                    text = "Send",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = tokens.accentCyan
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Locked chats entry row when at least one chat is hidden
                            if (searchQuery.isBlank() && selectedFilter == ChatFilter.ALL && hiddenConversations.isNotEmpty()) {
                                item(key = "locked_chats_entry_row", contentType = "locked_chats_entry") {
                                    LockedChatsEntryRow(
                                        hiddenCount = hiddenConversations.size,
                                        unreadCount = lockedUnreadCount,
                                        onClick = {
                                            haptics.lightTap()
                                            DeviceLockAuthenticator.authenticate(
                                                context = context,
                                                title = "Unlock locked chats",
                                                subtitle = "Verify your identity to view hidden conversations"
                                            ) { result ->
                                                when (result) {
                                                    DeviceLockAuthResult.Success -> {
                                                        isLockedFolderOpen = true
                                                    }
                                                    DeviceLockAuthResult.UnavailableNoLockScreen -> {
                                                        showNoLockScreenDialog = true
                                                    }
                                                    DeviceLockAuthResult.Cancelled -> Unit
                                                    is DeviceLockAuthResult.Error -> {
                                                        Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }
                                        }
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                }
                            }

                            // Pinned conversations row of 56dp gradient-ring avatars
                            if (searchQuery.isBlank() && selectedFilter == ChatFilter.ALL && pinnedConversations.isNotEmpty()) {
                                item(key = "pinned_conversations_rail", contentType = "pinned_conversations") {
                                    PinnedConversationsRow(
                                        pinnedConversations = pinnedConversations,
                                        currentUserId = currentUserId,
                                        peopleMap = peopleMap,
                                        onOpenConversation = onOpenConversation
                                    )
                                }
                            }

                            // "Active Now" contacts horizontal carousel when on ALL filter and not searching
                            if (searchQuery.isBlank() && selectedFilter == ChatFilter.ALL && activeContacts.isNotEmpty()) {
                                item(key = "active_contacts_rail", contentType = "active_contacts") {
                                    TelegramStoriesRow(
                                        people = activeContacts,
                                        onPersonClick = onStartDirectChat,
                                        onNewChatClick = {
                                            openDialogInGroupMode = false
                                            showNewChatDialog = true
                                        }
                                    )
                                }
                            }

                            if (filtered.isEmpty()) {
                                item(key = "empty_chats_card", contentType = "empty_state") {
                                    EmptyChatsView(
                                        isFiltered = searchQuery.isNotBlank() || selectedFilter != ChatFilter.ALL,
                                        onStartDirect = {
                                            openDialogInGroupMode = false
                                            showNewChatDialog = true
                                        },
                                        onCreateGroup = {
                                            openDialogInGroupMode = true
                                            showNewChatDialog = true
                                        }
                                    )
                                }
                            } else {
                                itemsIndexed(
                                    items = filtered,
                                    key = { idx, conv -> conv.id?.takeIf(String::isNotBlank) ?: "conv_$idx" },
                                    contentType = { _, _ -> "conversation_row" }
                                ) { idx, conversation ->
                                    val convId = conversation.id.orEmpty()
                                    val otherId = conversation.otherParticipantId(currentUserId)
                                    val otherProfile = otherId?.let { peopleMap[it] }
                                    val isPendingDelete = convId in pendingDeleteIds

                                    Box(
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = Motion.fadeTween(),
                                            fadeOutSpec = Motion.fadeTween(),
                                            placementSpec = androidx.compose.animation.core.tween(
                                                durationMillis = 150,
                                                easing = com.example.ui.components.UniversMotion.FluidOutEasing
                                            )
                                        )
                                    ) {
                                        SwipeToDeleteConversationItem(
                                            conversation = conversation,
                                            currentUserId = currentUserId,
                                            otherProfile = otherProfile,
                                            isSelected = convId == selectedConversationId,
                                            isPendingDelete = isPendingDelete,
                                            showBottomDivider = idx < filtered.lastIndex,
                                            draftText = chatDrafts[convId].orEmpty(),
                                            blockedUserIds = blockedUserIds,
                                            peopleNames = peopleNameMap,
                                            previewOverride = decryptedPreviews[convId],
                                            onOpen = { if (convId.isNotBlank()) onOpenConversation(convId) },
                                            onLongPress = { optionsTargetConversation = conversation },
                                            onTogglePin = { onTogglePinConversation(conversation) },
                                            onToggleMute = { onToggleMuteConversation(conversation) },
                                            onDeleteOrLeave = {
                                                val isLastAdmin = conversation.isGroupAdmin(currentUserId) &&
                                                    (conversation.admins.orEmpty().toSet() - currentUserId).isEmpty() &&
                                                    conversation.members.orEmpty().any { it.isNotBlank() && it != currentUserId }
                                                if (isLastAdmin) {
                                                    leaveGroupPickAdminTarget = conversation
                                                } else {
                                                    if (convId.isNotBlank() && convId !in pendingDeleteIds) {
                                                        pendingDeleteIds.add(convId)
                                                    }
                                                    onDeleteConversation(conversation, null) { success ->
                                                        if (!success && convId.isNotBlank()) {
                                                            pendingDeleteIds.remove(convId)
                                                        }
                                                    }
                                                }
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

    if (showNewChatDialog) {
        NewConversationDialog(
            people = peopleList.filter { it.userId.orEmpty() !in blockedUserIds },
            currentUserId = currentUserId,
            connectedUserIds = connectedUserIds,
            matchedContactUserIds = matchedContactUserIds,
            localContactNamesByHash = localContactNamesByHash,
            strictContactPrivacy = strictContactPrivacy,
            initialGroupMode = openDialogInGroupMode,
            onDismiss = { showNewChatDialog = false },
            onStartDirect = { person ->
                showNewChatDialog = false
                onStartDirectChat(person)
            },
            onCreateGroup = { title, topic, photoUrl, members ->
                showNewChatDialog = false
                onCreateGroupChat(title, topic, photoUrl, members)
            },
            onLookupPhone = onLookupPhone,
            onLookupUsername = onLookupUsername
        )
    }

    if (showCallHistoryDialog) {
        CallHistoryDialog(
            calls = callHistory,
            currentUserId = currentUserId,
            blockedUserIds = blockedUserIds,
            onDismiss = { showCallHistoryDialog = false },
            onCallBack = onStartCall
        )
    }

    optionsTargetConversation?.let { targetConv ->
        val targetId = targetConv.id.orEmpty()
        ConversationOptionsDialog(
            conversation = targetConv,
            currentUserId = currentUserId,
            isHidden = targetId in hiddenConversationIds,
            onToggleHidden = {
                onToggleHideConversation(targetConv, targetId !in hiddenConversationIds)
            },
            onDismiss = { optionsTargetConversation = null },
            onTogglePin = { onTogglePinConversation(targetConv) },
            onToggleMute = { onToggleMuteConversation(targetConv) },
            onToggleMarkUnread = { onToggleMarkUnread(targetConv) },
            onDeleteOrLeave = {
                val isLastAdmin = targetConv.isGroupAdmin(currentUserId) &&
                    (targetConv.admins.orEmpty().toSet() - currentUserId).isEmpty() &&
                    targetConv.members.orEmpty().any { it.isNotBlank() && it != currentUserId }
                if (isLastAdmin) {
                    leaveGroupPickAdminTarget = targetConv
                } else {
                    if (targetId.isNotBlank() && targetId !in pendingDeleteIds) {
                        pendingDeleteIds.add(targetId)
                    }
                    onDeleteConversation(targetConv, null) { success ->
                        if (!success && targetId.isNotBlank()) {
                            pendingDeleteIds.remove(targetId)
                        }
                    }
                }
            }
        )
    }

    if (showNoLockScreenDialog) {
        AlertDialog(
            onDismissRequest = { showNoLockScreenDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = tokens.accentBlue
                )
            },
            title = { Text("Screen lock required", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Set up a fingerprint, face unlock, PIN, or pattern in your device Settings to open locked chats.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { showNoLockScreenDialog = false }) {
                    Text("OK")
                }
            }
        )
    }

    leaveGroupPickAdminTarget?.let { targetConv ->
        val targetId = targetConv.id.orEmpty()
        val otherMembers = remember(targetConv.members, currentUserId) {
            targetConv.members.orEmpty().filter { it.isNotBlank() && it != currentUserId }.distinct()
        }
        var selectedAdminId by remember(targetId) { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { leaveGroupPickAdminTarget = null },
            title = { Text("Choose New Admin", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "You are the last admin. Pick another member to become admin before leaving.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    otherMembers.forEach { uid ->
                        val memberName = peopleMap[uid]?.displayName?.takeIf { it.isNotBlank() }
                            ?: targetConv.participantNames?.get(uid)?.takeIf { it.isNotBlank() }
                            ?: "Member"
                        val memberPhoto = peopleMap[uid]?.photoUrl?.takeIf { it.isNotBlank() }
                            ?: targetConv.participantPhotos?.get(uid)
                        val selected = selectedAdminId == uid
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    haptics.selectionTick()
                                    selectedAdminId = uid
                                }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(name = memberName, photoUrl = memberPhoto, size = 32.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = memberName,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val chosenAdmin = selectedAdminId ?: return@Button
                        leaveGroupPickAdminTarget = null
                        if (targetId.isNotBlank() && targetId !in pendingDeleteIds) {
                            pendingDeleteIds.add(targetId)
                        }
                        onDeleteConversation(targetConv, chosenAdmin) { success ->
                            if (!success && targetId.isNotBlank()) {
                                pendingDeleteIds.remove(targetId)
                            }
                        }
                    },
                    enabled = !selectedAdminId.isNullOrBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Leave Group")
                }
            },
            dismissButton = {
                TextButton(onClick = { leaveGroupPickAdminTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun HeaderCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    testTag: String,
    showBadgeDot: Boolean = false,
    badgeColor: Color = MaterialTheme.colorScheme.error,
    iconTint: Color = MaterialTheme.colorScheme.onBackground,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        if (showBadgeDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 9.dp, end = 9.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(badgeColor)
            )
        }
    }
}

@Composable
private fun LockedChatsEntryRow(
    hiddenCount: Int,
    unreadCount: Int,
    onClick: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("locked_chats_row"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(tokens.accentBlue.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = tokens.accentBlue,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Locked chats",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (hiddenCount == 1) {
                    "1 hidden chat • Tap to unlock"
                } else {
                    "$hiddenCount hidden chats • Tap to unlock"
                },
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (unreadCount > 0) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(tokens.accentBlue)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}
