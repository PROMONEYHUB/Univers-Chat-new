package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import com.example.ui.components.GlassSurface
import com.example.ui.components.Motion
import com.example.ui.components.UniversChatsSkeletonLoading
import com.example.ui.components.UniversMotion
import com.example.ui.components.UserAvatar
import com.example.ui.components.rememberIosHaptics
import com.example.ui.components.staggeredEntrance
import com.example.ui.components.verticalFadingEdge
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
    onCreateGroupChat: (title: String, topic: String, members: List<UserProfile>) -> Unit,
    onDeleteConversation: (Conversation, onResult: (Boolean) -> Unit) -> Unit = { _, onResult -> onResult(false) },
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

    val connectedUserIds = remember(allConversations, currentUserId, blockedUserIds) {
        allConversations
            .flatMap { it.members.orEmpty() }
            .filter { it.isNotBlank() && it != currentUserId && it !in blockedUserIds }
            .toSet()
    }

    val knownContactIds = remember(connectedUserIds, matchedContactUserIds) {
        connectedUserIds + matchedContactUserIds
    }

    val unreadConvCount = remember(allConversations, currentUserId) {
        allConversations.count { it.unreadCountFor(currentUserId) > 0L }
    }

    val tabCounts = remember(allConversations, currentUserId, unreadConvCount) {
        mapOf(
            ChatFilter.ALL to allConversations.size,
            ChatFilter.DIRECT to allConversations.count { it.type == Conversation.TYPE_DIRECT },
            ChatFilter.GROUPS to allConversations.count { it.type == Conversation.TYPE_GROUP },
            ChatFilter.UNREAD to unreadConvCount
        )
    }

    // Isolate active contacts to only genuine contacts (phonebook matches + conversation partners)
    val activeContacts = remember(peopleList, blockedUserIds, knownContactIds, currentUserId) {
        peopleList
            .filter {
                val uid = it.userId.orEmpty()
                uid.isNotBlank() &&
                    uid in knownContactIds &&
                    uid !in blockedUserIds &&
                    uid != currentUserId
            }
            .distinctBy { it.userId }
            .sortedByDescending { it.isCurrentlyOnline() }
    }

    val onlineCount = remember(activeContacts) {
        activeContacts.count { it.isCurrentlyOnline() }
    }

    val hasMissedCallAlert = remember(callHistory, currentUserId) {
        callHistory.take(5).any {
            it.callerId != currentUserId && (it.status == CallSession.STATUS_MISSED || it.status == CallSession.STATUS_DECLINED)
        }
    }

    var typingClockMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(allConversations, currentUserId) {
        val hasAnyTyping = allConversations.any { conv -> conv.typingBy.orEmpty().any { it.key != currentUserId } }
        typingClockMs = System.currentTimeMillis()
        while (hasAnyTyping) {
            delay(1500L)
            typingClockMs = System.currentTimeMillis()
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 6.dp)
            ) {
                // Floating Liquid Glass Top Header Card with smoothly expanding Search Pill
                GlassSurface(
                    shape = RoundedCornerShape(28.dp),
                    blurRadius = 20.dp,
                    shadowElevation = 12.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .animateContentSize(animationSpec = Motion.defaultSpring())
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AnimatedVisibility(
                            visible = !isSearchExpanded,
                            enter = fadeIn(tween(180)) + expandHorizontally(Motion.defaultSpring()),
                            exit = fadeOut(tween(120)) + shrinkHorizontally(Motion.fastTween())
                        ) {
                            Row(
                                modifier = Modifier.weight(1f, fill = false),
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
                                            size = 38.dp,
                                            showPresence = true,
                                            isOnline = currentUserProfile?.isOnline != false,
                                            showStoryRing = false,
                                            showGlassRing = true
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                }

                                Column(modifier = Modifier.padding(end = 8.dp)) {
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
                                            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 23.sp),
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
                                            unreadConvCount > 0 -> "$unreadConvCount unread messages"
                                            else -> "All conversations synced"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                        color = if (onlineCount > 0) tokens.successGreen else tokens.textSecondary,
                                        fontWeight = if (onlineCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (!isSearchExpanded) {
                            Spacer(modifier = Modifier.weight(1f))
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = if (isSearchExpanded) Modifier.fillMaxWidth() else Modifier
                        ) {
                            if (!isSearchExpanded) {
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
                            }

                            // Smoothly expanding glass search pill
                            GlassSurface(
                                shape = CircleShape,
                                tintColor = if (isSearchExpanded && searchFocused) tokens.accentCyan else null,
                                tintAlpha = if (isSearchExpanded) {
                                    if (tokens.isDark) 0.14f else 0.56f
                                } else {
                                    if (tokens.isDark) 0.10f else 0.42f
                                },
                                highlighted = isSearchExpanded && searchFocused,
                                highlightColor = tokens.accentCyan,
                                borderWidth = if (isSearchExpanded && searchFocused) 1.5.dp else 1.dp,
                                shadowElevation = if (isSearchExpanded) 6.dp else 2.dp,
                                enableBlur = false,
                                pressScale = if (isSearchExpanded) null else 0.94f,
                                onClick = if (!isSearchExpanded) {
                                    {
                                        haptics.lightTap()
                                        isSearchExpanded = true
                                    }
                                } else null,
                                modifier = Modifier
                                    .then(
                                        if (isSearchExpanded) {
                                            Modifier.fillMaxWidth()
                                        } else {
                                            Modifier.testTag("chats_search_toggle_button")
                                        }
                                    )
                                    .height(44.dp)
                                    .animateContentSize(animationSpec = Motion.defaultSpring())
                            ) {
                                AnimatedContent(
                                    targetState = isSearchExpanded,
                                    transitionSpec = {
                                        fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                                    },
                                    label = "search_pill_expand"
                                ) { expanded ->
                                    if (!expanded) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier.padding(horizontal = 12.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Search,
                                                contentDescription = "Search chats",
                                                tint = tokens.textPrimary,
                                                modifier = Modifier.size(19.dp)
                                            )
                                            Text(
                                                text = "Search",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = tokens.textSecondary
                                            )
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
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
                                                        color = tokens.textPrimary,
                                                        fontWeight = FontWeight.Medium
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
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Floating Glass Folder Filter Pills
                TelegramFolderTabsBar(
                    selectedFilter = selectedFilter,
                    unreadConvCount = unreadConvCount,
                    onSelectFilter = onSelectFilter,
                    tabCounts = tabCounts
                )
            }
        },
        floatingActionButton = {
            GlassSurface(
                shape = RoundedCornerShape(22.dp),
                tintColor = tokens.accentBlue,
                tintAlpha = if (tokens.isDark) 0.42f else 0.85f,
                highlighted = true,
                highlightColor = Color.White,
                borderWidth = 1.25.dp,
                shadowElevation = 14.dp,
                blurRadius = 18.dp,
                pressScale = 0.94f,
                contentAlignment = Alignment.Center,
                onClick = {
                    haptics.lightTap()
                    openDialogInGroupMode = false
                    showNewChatDialog = true
                },
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = if (hasFloatingBottomBar) 82.dp else 4.dp)
                    .size(58.dp)
                    .testTag("new_chat_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.new_chat),
                    tint = Color.White,
                    modifier = Modifier.size(23.dp)
                )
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
                        conversationsState.data
                            .filter { conv ->
                                val cid = conv.id.orEmpty()
                                if (cid.isBlank() || cid in pendingDeleteIds) return@filter false
                                val matchesFilter = when (selectedFilter) {
                                    ChatFilter.ALL -> true
                                    ChatFilter.DIRECT -> conv.type == Conversation.TYPE_DIRECT
                                    ChatFilter.GROUPS -> conv.type == Conversation.TYPE_GROUP
                                    ChatFilter.UNREAD -> conv.unreadCountFor(currentUserId) > 0L
                                }
                                val title = conv.displayTitleFor(currentUserId)
                                val matchesSearch = searchQuery.isBlank() ||
                                    title.contains(searchQuery, ignoreCase = true) ||
                                    conv.lastMessageText.orEmpty().contains(searchQuery, ignoreCase = true) ||
                                    conv.topic.orEmpty().contains(searchQuery, ignoreCase = true)
                                matchesFilter && matchesSearch
                            }
                            .distinctBy { it.id.orEmpty() }
                            .sortedWith(
                                compareByDescending<Conversation> { it.isPinnedBy(currentUserId) }
                                    .thenByDescending {
                                        it.lastMessageAt?.toDate()?.time
                                            ?: it.updatedAt?.toDate()?.time
                                            ?: it.createdAt?.toDate()?.time
                                            ?: 0L
                                     }
                            )
                    }

                    val chatsListState = rememberLazyListState()

                    LazyColumn(
                        state = chatsListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalFadingEdge(
                                topFadeHeight = 10.dp,
                                bottomFadeHeight = if (hasFloatingBottomBar) 28.dp else 16.dp
                            ),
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

                                val typingSummary = remember(
                                    conversation.typingBy,
                                    currentUserId,
                                    blockedUserIds,
                                    peopleNameMap,
                                    typingClockMs
                                ) {
                                    conversation.formatTypingSummary(
                                        currentUserId = currentUserId,
                                        blockedUserIds = blockedUserIds,
                                        peopleNames = peopleNameMap,
                                        nowMillis = typingClockMs
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .animateItem(
                                            fadeInSpec = Motion.fastTween(),
                                            fadeOutSpec = Motion.fastTween(),
                                            placementSpec = Motion.defaultSpring()
                                        )
                                        .staggeredEntrance(idx)
                                ) {
                                    SwipeToDeleteConversationItem(
                                        conversation = conversation,
                                        currentUserId = currentUserId,
                                        otherProfile = otherProfile,
                                        isSelected = convId == selectedConversationId,
                                        isPendingDelete = isPendingDelete,
                                        showBottomDivider = idx < filtered.lastIndex,
                                        typingText = typingSummary,
                                        onOpen = { if (convId.isNotBlank()) onOpenConversation(convId) },
                                        onLongPress = { optionsTargetConversation = conversation },
                                        onDeleteOrLeave = {
                                            if (convId.isNotBlank() && convId !in pendingDeleteIds) {
                                                pendingDeleteIds.add(convId)
                                            }
                                            onDeleteConversation(conversation) { success ->
                                                if (!success && convId.isNotBlank()) {
                                                    pendingDeleteIds.remove(convId)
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
            onCreateGroup = { title, topic, members ->
                showNewChatDialog = false
                onCreateGroupChat(title, topic, members)
            },
            onLookupPhone = onLookupPhone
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
                if (targetId.isNotBlank() && targetId !in pendingDeleteIds) {
                    pendingDeleteIds.add(targetId)
                }
                onDeleteConversation(targetConv) { success ->
                    if (!success && targetId.isNotBlank()) {
                        pendingDeleteIds.remove(targetId)
                    }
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
