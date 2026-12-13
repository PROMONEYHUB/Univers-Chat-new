package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.GlassSurface
import com.example.ui.components.IosSearchField
import com.example.ui.components.Motion
import com.example.ui.components.UniversPeopleSkeletonLoading
import com.example.ui.components.UserAvatar
import com.example.ui.components.rememberIosHaptics
import com.example.ui.components.staggeredEntrance
import com.example.ui.components.verticalFadingEdge
import com.example.ui.theme.LocalGlassTokens

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType

@Composable
fun PeopleScreen(
    currentUserId: String,
    currentUserProfile: UserProfile?,
    peopleState: UiState<List<UserProfile>>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onMessagePerson: (UserProfile) -> Unit,
    onCallPerson: (person: UserProfile, isVideoCall: Boolean) -> Unit = { _, _ -> },
    onViewProfile: ((UserProfile) -> Unit)? = null,
    blockedUserIds: Set<String> = emptySet(),
    connectedUserIds: Set<String> = emptySet(),
    hasContactsPermission: Boolean = false,
    isSyncingContacts: Boolean = false,
    matchedContactUserIds: Set<String> = emptySet(),
    localContactNamesByHash: Map<String, String> = emptyMap(),
    onRequestContactsSync: () -> Unit = {},
    onLookupPhone: (String, (UserProfile?, String?) -> Unit) -> Unit = { _, cb ->
        cb(null, "This number is not on Univers Chat yet")
    },
    showBackButton: Boolean = false,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val allPeople = (peopleState as? UiState.Success)?.data.orEmpty()
    val matchedPhoneContacts = remember(allPeople, currentUserId, blockedUserIds, matchedContactUserIds) {
        allPeople
            .filter {
                val uid = it.userId.orEmpty()
                uid.isNotBlank() && uid != currentUserId && uid !in blockedUserIds && uid in matchedContactUserIds
            }
            .distinctBy { it.userId }
            .sortedWith(compareByDescending<UserProfile> { it.isCurrentlyOnline() }.thenBy { it.displayName.orEmpty().lowercase() })
    }
    val connectedContacts = remember(allPeople, currentUserId, blockedUserIds, connectedUserIds, matchedContactUserIds) {
        allPeople
            .filter {
                val uid = it.userId.orEmpty()
                uid.isNotBlank() &&
                    uid != currentUserId &&
                    uid !in blockedUserIds &&
                    uid in connectedUserIds &&
                    uid !in matchedContactUserIds
            }
            .distinctBy { it.userId }
            .sortedWith(compareByDescending<UserProfile> { it.isCurrentlyOnline() }.thenBy { it.displayName.orEmpty().lowercase() })
    }
    val allVisibleContacts = remember(matchedPhoneContacts, connectedContacts) {
        (matchedPhoneContacts + connectedContacts).distinctBy { it.userId }
    }
    val contactCount = allVisibleContacts.size

    var phoneLookupInput by rememberSaveable { mutableStateOf("") }
    var isLookingUpPhone by remember { mutableStateOf(false) }
    var phoneLookupError by remember { mutableStateOf<String?>(null) }

    val triggerPhoneLookup: (String) -> Unit = { rawPhone ->
        if (!isLookingUpPhone) {
            isLookingUpPhone = true
            phoneLookupError = null
            onLookupPhone(rawPhone) { found, errorMsg ->
                isLookingUpPhone = false
                if (found != null) {
                    phoneLookupInput = ""
                    phoneLookupError = null
                    onMessagePerson(found)
                } else {
                    phoneLookupError = errorMsg ?: "This number is not on Univers Chat yet"
                }
            }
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
                GlassSurface(
                    shape = RoundedCornerShape(28.dp),
                    blurRadius = 20.dp,
                    shadowElevation = 12.dp,
                    contentPadding = PaddingValues(
                        start = if (showBackButton) 6.dp else 18.dp,
                        end = 16.dp,
                        top = 10.dp,
                        bottom = 10.dp
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showBackButton) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("contacts_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = tokens.textPrimary
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Contacts",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = tokens.textPrimary
                            )
                            if (contactCount > 0) {
                                Text(
                                    text = "$contactCount contact${if (contactCount == 1) "" else "s"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            IosSearchField(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                placeholder = "Search your contacts",
                inputTestTag = "people_search_input",
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )

            when (peopleState) {
                is UiState.Loading -> {
                    UniversPeopleSkeletonLoading()
                }

                is UiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = peopleState.message,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                is UiState.Success -> {
                    val trimmedQuery = searchQuery.trim()
                    val normalizedQuery = trimmedQuery.removePrefix("@")

                    val connectedMatches = remember(allVisibleContacts, normalizedQuery) {
                        if (normalizedQuery.isEmpty()) {
                            allVisibleContacts
                        } else {
                            allVisibleContacts.filter {
                                it.displayName.orEmpty().contains(normalizedQuery, ignoreCase = true) ||
                                    it.handle.orEmpty().contains(normalizedQuery, ignoreCase = true)
                            }
                        }
                    }

                    val hasAnyContacts = matchedPhoneContacts.isNotEmpty() || connectedContacts.isNotEmpty()
                    val listState = rememberLazyListState()
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(top = 4.dp, bottom = 122.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalFadingEdge(topFadeHeight = 10.dp, bottomFadeHeight = 28.dp)
                    ) {
                        if (trimmedQuery.isEmpty()) {
                            item(key = "add_contact_by_phone_card", contentType = "phone_lookup") {
                                AddByPhoneCard(
                                    phoneInput = phoneLookupInput,
                                    onPhoneInputChange = {
                                        phoneLookupInput = it
                                        phoneLookupError = null
                                    },
                                    isSearching = isLookingUpPhone,
                                    errorMessage = phoneLookupError,
                                    onSubmit = { triggerPhoneLookup(phoneLookupInput) }
                                )
                            }
                        }

                        // Show subtle inline sync strip ONLY when contacts exist (avoids duplicating with empty state)
                        if (!hasContactsPermission && trimmedQuery.isEmpty() && hasAnyContacts) {
                            item(key = "sync_contacts_banner", contentType = "sync_banner") {
                                SyncContactsInlineRow(
                                    isSyncing = isSyncingContacts,
                                    onSyncClick = onRequestContactsSync
                                )
                            }
                        }

                        if (trimmedQuery.isEmpty()) {
                            if (!hasAnyContacts) {
                                item(key = "empty_private_contacts", contentType = "empty_state") {
                                    PrivateContactsEmptyState(
                                        hasContactsPermission = hasContactsPermission,
                                        isSyncing = isSyncingContacts,
                                        onRequestContactsSync = onRequestContactsSync
                                    )
                                }
                            } else {
                                if (matchedPhoneContacts.isNotEmpty()) {
                                    item(key = "phone_contacts_header", contentType = "section_header") {
                                        ContactsSectionLabel("On Univers Chat")
                                    }
                                    itemsIndexed(
                                        items = matchedPhoneContacts,
                                        key = { idx, item -> "phone_${item.userId?.takeIf(String::isNotBlank) ?: idx}" },
                                        contentType = { _, _ -> "contact_row" }
                                    ) { idx, person ->
                                        val savedName = person.phoneHash?.takeIf { it.isNotBlank() }?.let { localContactNamesByHash[it] }
                                        ContactListRow(
                                            profile = person,
                                            phonebookLabel = savedName,
                                            showDivider = idx < matchedPhoneContacts.lastIndex,
                                            onRowClick = {
                                                if (onViewProfile != null) onViewProfile(person)
                                                else onMessagePerson(person)
                                            },
                                            onMessageClick = { onMessagePerson(person) },
                                            onVoiceCallClick = { onCallPerson(person, false) },
                                            onVideoCallClick = { onCallPerson(person, true) },
                                            modifier = Modifier
                                                .animateItem(
                                                    fadeInSpec = Motion.fastTween(),
                                                    fadeOutSpec = Motion.fastTween(),
                                                    placementSpec = Motion.defaultSpring()
                                                )
                                                .staggeredEntrance(idx)
                                        )
                                    }
                                }
                                if (connectedContacts.isNotEmpty()) {
                                    item(key = "your_contacts_header", contentType = "section_header") {
                                        ContactsSectionLabel("Contacts")
                                    }
                                    itemsIndexed(
                                        items = connectedContacts,
                                        key = { idx, item -> "conn_${item.userId?.takeIf(String::isNotBlank) ?: idx}" },
                                        contentType = { _, _ -> "contact_row" }
                                    ) { idx, person ->
                                        ContactListRow(
                                            profile = person,
                                            showDivider = idx < connectedContacts.lastIndex,
                                            onRowClick = {
                                                if (onViewProfile != null) onViewProfile(person)
                                                else onMessagePerson(person)
                                            },
                                            onMessageClick = { onMessagePerson(person) },
                                            onVoiceCallClick = { onCallPerson(person, false) },
                                            onVideoCallClick = { onCallPerson(person, true) },
                                            modifier = Modifier
                                                .animateItem(
                                                    fadeInSpec = Motion.fastTween(),
                                                    fadeOutSpec = Motion.fastTween(),
                                                    placementSpec = Motion.defaultSpring()
                                                )
                                                .staggeredEntrance(idx)
                                        )
                                    }
                                }
                            }
                        } else if (normalizedQuery.length < 2) {
                            if (connectedMatches.isNotEmpty()) {
                                item(key = "your_contacts_short_header", contentType = "section_header") {
                                    ContactsSectionLabel("Contacts")
                                }
                                itemsIndexed(
                                    items = connectedMatches,
                                    key = { idx, item -> "short_${item.userId?.takeIf(String::isNotBlank) ?: idx}" },
                                    contentType = { _, _ -> "contact_row" }
                                ) { idx, person ->
                                    ContactListRow(
                                        profile = person,
                                        showDivider = idx < connectedMatches.lastIndex,
                                        onRowClick = {
                                            if (onViewProfile != null) onViewProfile(person)
                                            else onMessagePerson(person)
                                        },
                                        onMessageClick = { onMessagePerson(person) },
                                        onVoiceCallClick = { onCallPerson(person, false) },
                                        onVideoCallClick = { onCallPerson(person, true) },
                                        modifier = Modifier
                                            .animateItem(
                                                fadeInSpec = Motion.fastTween(),
                                                fadeOutSpec = Motion.fastTween(),
                                                placementSpec = Motion.defaultSpring()
                                            )
                                            .staggeredEntrance(idx)
                                    )
                                }
                            }
                            item(key = "search_min_chars_hint", contentType = "hint") {
                                Text(
                                    text = "Enter at least 2 characters to filter contacts.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 18.dp)
                                )
                            }
                        } else {
                            if (connectedMatches.isNotEmpty()) {
                                item(key = "search_contacts_header", contentType = "section_header") {
                                    ContactsSectionLabel("Contacts")
                                }
                                itemsIndexed(
                                    items = connectedMatches,
                                    key = { idx, item -> "c_${item.userId?.takeIf(String::isNotBlank) ?: idx}" },
                                    contentType = { _, _ -> "contact_row" }
                                ) { idx, person ->
                                    ContactListRow(
                                        profile = person,
                                        showDivider = idx < connectedMatches.lastIndex,
                                        onRowClick = {
                                            if (onViewProfile != null) onViewProfile(person)
                                            else onMessagePerson(person)
                                        },
                                        onMessageClick = { onMessagePerson(person) },
                                        onVoiceCallClick = { onCallPerson(person, false) },
                                        onVideoCallClick = { onCallPerson(person, true) },
                                        modifier = Modifier
                                            .animateItem(
                                                fadeInSpec = Motion.fastTween(),
                                                fadeOutSpec = Motion.fastTween(),
                                                placementSpec = Motion.defaultSpring()
                                            )
                                            .staggeredEntrance(idx)
                                    )
                                }
                            }

                            if (connectedMatches.isEmpty()) {
                                item(key = "empty_search_people", contentType = "empty_state") {
                                    GlassSurface(
                                        shape = RoundedCornerShape(28.dp),
                                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 32.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 18.dp, vertical = 24.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            GlassSurface(
                                                shape = CircleShape,
                                                enableBlur = false,
                                                highlighted = true,
                                                highlightColor = tokens.accentCyan,
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.size(58.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.PersonSearch,
                                                    contentDescription = null,
                                                    tint = tokens.accentCyan,
                                                    modifier = Modifier.size(26.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(14.dp))
                                            Text(
                                                text = "No results for \"$trimmedQuery\"",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = tokens.textPrimary,
                                                textAlign = TextAlign.Center
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "Clear search and add a new contact using their phone number.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = tokens.textSecondary,
                                                textAlign = TextAlign.Center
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
    }
}

@Composable
private fun ContactsSectionLabel(text: String) {
    val tokens = LocalGlassTokens.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = tokens.textSecondary,
        modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 10.dp, bottom = 6.dp)
    )
}

@Composable
private fun SyncContactsInlineRow(
    isSyncing: Boolean,
    onSyncClick: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    GlassSurface(
        shape = RoundedCornerShape(24.dp),
        highlighted = true,
        highlightColor = tokens.accentCyan,
        pressScale = 0.97f,
        onClick = if (!isSyncing) onSyncClick else null,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag("sync_contacts_cta_button")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Contacts,
                contentDescription = null,
                tint = tokens.accentCyan,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Sync phone contacts",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = tokens.textPrimary
                )
                Text(
                    text = "See who you know on Univers Chat",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
            }
            if (isSyncing) {
                CircularProgressIndicator(
                    color = tokens.accentCyan,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                TextButton(onClick = onSyncClick) {
                    Text(
                        text = "Sync",
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.accentCyan
                    )
                }
            }
        }
    }
}

@Composable
private fun PrivateContactsEmptyState(
    hasContactsPermission: Boolean = false,
    isSyncing: Boolean = false,
    onRequestContactsSync: () -> Unit = {}
) {
    val tokens = LocalGlassTokens.current
    GlassSurface(
        shape = RoundedCornerShape(28.dp),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 32.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            GlassSurface(
                shape = CircleShape,
                enableBlur = false,
                highlighted = true,
                highlightColor = tokens.accentCyan,
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(62.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Contacts,
                    contentDescription = null,
                    tint = tokens.accentCyan,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = if (hasContactsPermission) "No contacts on Univers Chat yet" else "Find your contacts",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = tokens.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (hasContactsPermission) {
                    "Contacts are synced. Add friends using their phone number above."
                } else {
                    "Sync your phone contacts or enter a friend's phone number above to start chatting."
                },
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
                textAlign = TextAlign.Center
            )
            if (!hasContactsPermission) {
                Spacer(modifier = Modifier.height(20.dp))
                GlassSurface(
                    shape = CircleShape,
                    tintColor = tokens.accentBlue,
                    tintAlpha = if (tokens.isDark) 0.34f else 0.78f,
                    highlighted = true,
                    highlightColor = tokens.accentCyan,
                    enableBlur = false,
                    pressScale = 0.96f,
                    enabled = !isSyncing,
                    onClick = onRequestContactsSync,
                    contentAlignment = Alignment.Center,
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("sync_contacts_cta_button")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = "Sync contacts",
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactListRow(
    profile: UserProfile,
    phonebookLabel: String? = null,
    showDivider: Boolean = true,
    onRowClick: () -> Unit,
    onMessageClick: () -> Unit,
    onVoiceCallClick: () -> Unit,
    onVideoCallClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current
    val isOnline = profile.isCurrentlyOnline()
    val profileHandle = profile.handle.orEmpty()
    val profileDisplayName = profile.displayName.orEmpty().ifBlank { "Member" }
    val profileUserId = profile.userId.orEmpty()
    val subtitleLine = remember(isOnline, profile.lastSeenAt, profileHandle, phonebookLabel, profileDisplayName) {
        val statusText = profile.formatLastSeenText()
        buildString {
            append(statusText)
            if (profileHandle.isNotBlank()) {
                append(" · @$profileHandle")
            }
            if (!phonebookLabel.isNullOrBlank() &&
                !phonebookLabel.equals(profileDisplayName, ignoreCase = true)
            ) {
                append(" · $phonebookLabel")
            }
        }
    }

    GlassSurface(
        shape = RoundedCornerShape(24.dp),
        blurRadius = 14.dp,
        shadowElevation = 6.dp,
        pressScale = 0.97f,
        onClick = {
            haptics.lightTap()
            onRowClick()
        },
        contentPadding = PaddingValues(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .testTag("contact_profile_$profileUserId")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                name = profileDisplayName,
                photoUrl = profile.photoUrl,
                size = 46.dp,
                showPresence = true,
                isOnline = isOnline,
                showStoryRing = false,
                showGlassRing = true
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profileDisplayName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitleLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isOnline) tokens.successGreen else tokens.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                IconButton(
                    onClick = {
                        haptics.lightTap()
                        onVoiceCallClick()
                    },
                    modifier = Modifier.testTag("voice_call_person_$profileUserId")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Call,
                        contentDescription = "Voice call $profileDisplayName",
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = {
                        haptics.lightTap()
                        onVideoCallClick()
                    },
                    modifier = Modifier.testTag("video_call_person_$profileUserId")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Videocam,
                        contentDescription = "Video call $profileDisplayName",
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                IconButton(
                    onClick = {
                        haptics.lightTap()
                        onMessageClick()
                    },
                    modifier = Modifier.testTag("message_person_$profileUserId")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Chat,
                        contentDescription = "Message $profileDisplayName",
                        tint = tokens.accentCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AddByPhoneCard(
    phoneInput: String,
    onPhoneInputChange: (String) -> Unit,
    isSearching: Boolean,
    errorMessage: String?,
    onSubmit: () -> Unit
) {
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current
    val hasMinDigits = phoneInput.count { it.isDigit() } >= 7
    GlassSurface(
        shape = RoundedCornerShape(24.dp),
        blurRadius = 16.dp,
        shadowElevation = 8.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PersonAdd,
                    contentDescription = null,
                    tint = tokens.accentCyan,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Add contact by phone number",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.textPrimary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = onPhoneInputChange,
                    placeholder = { Text("+1 555 123 4567", color = tokens.textSecondary) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Search
                    ),
                    keyboardActions = KeyboardActions(
                        onSearch = { if (hasMinDigits && !isSearching) onSubmit() }
                    ),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = tokens.accentCyan,
                        unfocusedBorderColor = tokens.borderMid.copy(alpha = 0.5f),
                        focusedTextColor = tokens.textPrimary,
                        unfocusedTextColor = tokens.textPrimary,
                        cursorColor = tokens.accentCyan
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_contact_phone_input")
                )
                GlassSurface(
                    shape = CircleShape,
                    tintColor = tokens.accentBlue,
                    tintAlpha = if (hasMinDigits) (if (tokens.isDark) 0.42f else 0.85f) else 0.16f,
                    highlighted = hasMinDigits,
                    highlightColor = tokens.accentCyan,
                    enableBlur = false,
                    enabled = hasMinDigits && !isSearching,
                    pressScale = 0.95f,
                    onClick = {
                        haptics.lightTap()
                        onSubmit()
                    },
                    contentAlignment = Alignment.Center,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("add_contact_phone_button")
                ) {
                    if (isSearching) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = "Add",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }
            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.errorRed,
                    modifier = Modifier.testTag("add_contact_phone_error")
                )
            }
        }
    }
}
