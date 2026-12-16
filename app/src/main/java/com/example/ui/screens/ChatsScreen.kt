package com.example.ui.screens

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.CallSession
import com.example.data.model.CallTarget
import com.example.data.model.Conversation
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.toMillisSafe
import com.example.ui.components.GlassSurface
import com.example.ui.components.Motion
import com.example.ui.components.UniversChatsSkeletonLoading
import com.example.ui.components.UserAvatar
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.viewmodel.ChatFilter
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
    onLookupPhone: ((String, (UserProfile?, String?) -> Unit) -> Unit)? = null,
    onLookupUsername: ((String, (UserProfile?, String?) -> Unit) -> Unit)? = null,
    onRetry: () -> Unit = {},
    hasFloatingBottomBar: Boolean = false,
    modifier: Modifier = Modifier
) {
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current
    val accentPrimary = tokens.accentBlue

    var showNewChatDialog by remember { mutableStateOf(false) }
    var openDialogInGroupMode by remember { mutableStateOf(false) }
    var showCallHistoryDialog by remember { mutableStateOf(false) }
    var optionsTargetConversation by remember { mutableStateOf<Conversation?>(null) }
    var leaveGroupPickAdminTarget by remember { mutableStateOf<Conversation?>(null) }
    var isSearchExpanded by rememberSaveable { mutableStateOf(false) }
    val pendingDeleteIds = remember { mutableStateListOf<String>() }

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

    val (connectedUserIds, unreadConvCount, tabCounts) = remember(allConversations, currentUserId, blockedUserIds) {
        val partners = HashSet<String>(allConversations.size)
        var directCount = 0
        var groupCount = 0
        var unreadCount = 0
        for (conv in allConversations) {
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
            ChatFilter.ALL to allConversations.size,
            ChatFilter.DIRECT to directCount,
            ChatFilter.GROUPS to groupCount,
            ChatFilter.UNREAD to unreadCount
        )
        Triple(partners.toSet(), unreadCount, counts)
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
            val topBarBg = if (tokens.isDark) Color(0xFF0D1017) else Color(0xFFFFFFFF)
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
                    if (!isSearchExpanded) {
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
                                        showGlassRing = false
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

                                Text(
                                    text = when {
                                        conversationsState is UiState.Loading -> "Updating conversations…"
                                        onlineCount > 0 -> "$onlineCount online now"
                                        unreadConvCount > 0 -> "$unreadConvCount unread"
                                        else -> "Synced"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                    color = if (onlineCount > 0) tokens.successGreen else tokens.textSecondary,
                                    fontWeight = if (onlineCount > 0) FontWeight.Medium else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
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

                TelegramFolderTabsBar(
                    selectedFilter = selectedFilter,
                    unreadConvCount = unreadConvCount,
                    onSelectFilter = onSelectFilter,
                    tabCounts = tabCounts
                )

                HorizontalDivider(
                    thickness = 0.6.dp,
                    color = tokens.borderMid
                )
            }
        },
        floatingActionButton = {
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
                        conversationsState.data,
                        searchQuery,
                        selectedFilter,
                        currentUserId,
                        pendingDeleteIds.size
                    ) {
                        val seenIds = HashSet<String>(conversationsState.data.size)
                        val result = ArrayList<Conversation>(conversationsState.data.size)
                        val hasSearch = searchQuery.isNotBlank()
                        for (conv in conversationsState.data) {
                            val cid = conv.id.orEmpty()
                            if (cid.isBlank() || cid in pendingDeleteIds) continue
                            val matchesFilter = when (selectedFilter) {
                                ChatFilter.ALL -> true
                                ChatFilter.DIRECT -> conv.type == Conversation.TYPE_DIRECT
                                ChatFilter.GROUPS -> conv.type == Conversation.TYPE_GROUP
                                ChatFilter.UNREAD -> conv.unreadCountFor(currentUserId) > 0L
                            }
                            if (!matchesFilter) continue
                            if (hasSearch) {
                                val title = conv.displayTitleFor(currentUserId)
                                val matchesSearch = title.contains(searchQuery, ignoreCase = true) ||
                                    conv.lastMessageText.orEmpty().contains(searchQuery, ignoreCase = true) ||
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

                    val chatsListState = rememberLazyListState()

                    LazyColumn(
                        state = chatsListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = 4.dp,
                            bottom = if (hasFloatingBottomBar) 128.dp else 104.dp
                        )
                    ) {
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
                                        fadeInSpec = Motion.fastTween(),
                                        fadeOutSpec = Motion.fastTween(),
                                        placementSpec = Motion.defaultSpring()
                                    )
                                ) {
                                    SwipeToDeleteConversationItem(
                                        conversation = conversation,
                                        currentUserId = currentUserId,
                                        otherProfile = otherProfile,
                                        isSelected = convId == selectedConversationId,
                                        isPendingDelete = isPendingDelete,
                                        showBottomDivider = idx < filtered.lastIndex,
                                        blockedUserIds = blockedUserIds,
                                        peopleNames = peopleNameMap,
                                        onOpen = { if (convId.isNotBlank()) onOpenConversation(convId) },
                                        onLongPress = { optionsTargetConversation = conversation },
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
