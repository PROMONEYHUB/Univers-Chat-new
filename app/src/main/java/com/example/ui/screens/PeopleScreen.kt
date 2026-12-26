package com.example.ui.screens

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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.IosSearchField
import com.example.ui.components.Motion
import com.example.ui.components.UniversPeopleSkeletonLoading
import com.example.ui.components.UserAvatar
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.TelegramDarkBar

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
        cb(null, "This number is not on Bubble Chat yet")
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
                    phoneLookupError = errorMsg ?: "This number is not on Bubble Chat yet"
                }
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = tokens.canvasBase,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tokens.canvasBase)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = if (showBackButton) 6.dp else 20.dp,
                            end = 20.dp,
                            top = 12.dp,
                            bottom = 10.dp
                        ),
                    verticalAlignment = Alignment.Bottom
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
                    Text(
                        text = "Contacts",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = androidx.compose.ui.unit.TextUnit(44f, androidx.compose.ui.unit.TextUnitType.Sp),
                            lineHeight = androidx.compose.ui.unit.TextUnit(46f, androidx.compose.ui.unit.TextUnitType.Sp),
                            letterSpacing = androidx.compose.ui.unit.TextUnit(-0.8f, androidx.compose.ui.unit.TextUnitType.Sp)
                        ),
                        color = tokens.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (contactCount > 0) {
                        val badgeBg = when {
                            tokens.isOled -> Color(0xFF0A0A0A)
                            tokens.isDark -> tokens.surfaceElevated
                            else -> Color(0xFFFFFFFF)
                        }
                        Box(
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .clip(CircleShape)
                                .background(badgeBg)
                                .border(1.dp, tokens.borderArchitectural, CircleShape)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "$contactCount",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = FontWeight.Bold,
                                color = tokens.textPrimary
                            )
                        }
                    }
                }
                HorizontalDivider(
                    thickness = 1.dp,
                    color = tokens.borderArchitectural
                )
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
                    val groupedContacts = remember(matchedPhoneContacts, connectedContacts) {
                        val combined = (matchedPhoneContacts + connectedContacts)
                            .filter { !it.userId.isNullOrBlank() }
                            .distinctBy { it.userId }
                            .sortedBy { it.displayName.orEmpty().lowercase() }
                        combined.groupBy { person ->
                            val first = person.displayName.orEmpty().trim().firstOrNull()?.uppercaseChar()
                            if (first != null && first in 'A'..'Z') first.toString() else "#"
                        }
                    }
                    val groupedSearch = remember(connectedMatches) {
                        connectedMatches
                            .sortedBy { it.displayName.orEmpty().lowercase() }
                            .groupBy { person ->
                                val first = person.displayName.orEmpty().trim().firstOrNull()?.uppercaseChar()
                                if (first != null && first in 'A'..'Z') first.toString() else "#"
                            }
                    }
                    val listState = rememberLazyListState()
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(top = 4.dp, bottom = 122.dp),
                        modifier = Modifier.fillMaxSize()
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
                                groupedContacts.forEach { (letter, sectionPeople) ->
                                    item(key = "alpha_hdr_$letter", contentType = "section_header") {
                                        ContactsSectionLabel(letter)
                                    }
                                    itemsIndexed(
                                        items = sectionPeople,
                                        key = { idx, item -> "alpha_${letter}_${item.userId?.takeIf(String::isNotBlank) ?: idx}" },
                                        contentType = { _, _ -> "contact_row" }
                                    ) { idx, person ->
                                        ContactListRow(
                                            profile = person,
                                            showDivider = idx < sectionPeople.lastIndex,
                                            onRowClick = {
                                                if (onViewProfile != null) onViewProfile(person)
                                                else onMessagePerson(person)
                                            },
                                            onMessageClick = { onMessagePerson(person) },
                                            onVoiceCallClick = { onCallPerson(person, false) },
                                            onVideoCallClick = { onCallPerson(person, true) },
                                            modifier = Modifier.animateItem(
                                                fadeInSpec = Motion.fadeTween(),
                                                fadeOutSpec = Motion.fadeTween(),
                                                placementSpec = Motion.cardSpring()
                                            )
                                        )
                                    }
                                }
                            }
                        } else {
                            if (connectedMatches.isNotEmpty()) {
                                groupedSearch.forEach { (letter, sectionPeople) ->
                                    item(key = "search_hdr_$letter", contentType = "section_header") {
                                        ContactsSectionLabel(letter)
                                    }
                                    itemsIndexed(
                                        items = sectionPeople,
                                        key = { idx, item -> "search_${letter}_${item.userId?.takeIf(String::isNotBlank) ?: idx}" },
                                        contentType = { _, _ -> "contact_row" }
                                    ) { idx, person ->
                                        ContactListRow(
                                            profile = person,
                                            showDivider = idx < sectionPeople.lastIndex,
                                            onRowClick = {
                                                if (onViewProfile != null) onViewProfile(person)
                                                else onMessagePerson(person)
                                            },
                                            onMessageClick = { onMessagePerson(person) },
                                            onVoiceCallClick = { onCallPerson(person, false) },
                                            onVideoCallClick = { onCallPerson(person, true) },
                                            modifier = Modifier.animateItem(
                                                fadeInSpec = Motion.fadeTween(),
                                                fadeOutSpec = Motion.fadeTween(),
                                                placementSpec = Motion.cardSpring()
                                            )
                                        )
                                    }
                                }
                            }

                            if (connectedMatches.isEmpty()) {
                                item(key = "empty_search_people", contentType = "empty_state") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 32.dp, vertical = 48.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.PersonSearch,
                                            contentDescription = null,
                                            tint = tokens.textSecondary.copy(alpha = 0.7f),
                                            modifier = Modifier.size(34.dp)
                                        )
                                        Spacer(modifier = Modifier.height(14.dp))
                                        Text(
                                            text = "No results for \"$trimmedQuery\"",
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontSize = androidx.compose.ui.unit.TextUnit(26f, androidx.compose.ui.unit.TextUnitType.Sp)
                                            ),
                                            color = tokens.textPrimary,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Clear search and add a contact by phone number.",
                                            style = MaterialTheme.typography.bodyMedium,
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
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !isSyncing, onClick = onSyncClick)
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .testTag("sync_contacts_cta_button"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Contacts,
                contentDescription = null,
                tint = tokens.accentBlue,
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
                    text = "See who you know on Bubble Chat",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
            }
            if (isSyncing) {
                CircularProgressIndicator(
                    color = tokens.accentBlue,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                TextButton(onClick = onSyncClick) {
                    Text(
                        text = "Sync",
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.accentBlue
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = tokens.borderMid, modifier = Modifier.padding(horizontal = 20.dp))
    }
}

@Composable
private fun PrivateContactsEmptyState(
    hasContactsPermission: Boolean = false,
    isSyncing: Boolean = false,
    onRequestContactsSync: () -> Unit = {}
) {
    val tokens = LocalGlassTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Outlined.Contacts,
            contentDescription = null,
            tint = tokens.textPrimary,
            modifier = Modifier.size(34.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = if (hasContactsPermission) "No contacts yet" else "Find your contacts",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = com.example.ui.theme.PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = androidx.compose.ui.unit.TextUnit(24f, androidx.compose.ui.unit.TextUnitType.Sp)
            ),
            color = tokens.textPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (hasContactsPermission) {
                "Contacts are synced. Add friends by phone number above."
            } else {
                "Sync your phone contacts or add a number above to start chatting."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.textSecondary,
            textAlign = TextAlign.Center
        )
        if (!hasContactsPermission) {
            Spacer(modifier = Modifier.height(22.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(tokens.accentBlue)
                    .clickable(enabled = !isSyncing, onClick = onRequestContactsSync)
                    .padding(horizontal = 28.dp)
                    .testTag("sync_contacts_cta_button")
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(
                        color = tokens.onAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    } else {
                        Text(
                            text = "Sync contacts",
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.onAccent
                        )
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

    val cardSurface = when {
        tokens.isOled -> Color(0xFF0A0A0A)
        tokens.isDark -> tokens.surfaceElevated
        else -> Color(0xFFFFFFFF)
    }
    val secondaryCircleBg = when {
        tokens.isOled -> Color(0xFF161616)
        tokens.isDark -> Color(0xFF262626)
        else -> Color(0xFFF2F2F2)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(cardSurface)
                .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(18.dp))
                .clickable {
                    haptics.lightTap()
                    onRowClick()
                }
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
                .testTag("contact_profile_$profileUserId"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                name = profileDisplayName,
                photoUrl = profile.photoUrl,
                size = 46.dp,
                showPresence = true,
                isOnline = isOnline,
                showStoryRing = false,
                showGlassRing = false
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profileDisplayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitleLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isOnline) tokens.textPrimary else tokens.textSecondary,
                    fontWeight = if (isOnline) FontWeight.Medium else FontWeight.Normal,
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
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(secondaryCircleBg)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Call,
                            contentDescription = "Voice call $profileDisplayName",
                            tint = tokens.textPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        haptics.lightTap()
                        onVideoCallClick()
                    },
                    modifier = Modifier.testTag("video_call_person_$profileUserId")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(secondaryCircleBg)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Videocam,
                            contentDescription = "Video call $profileDisplayName",
                            tint = tokens.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        haptics.lightTap()
                        onMessageClick()
                    },
                    modifier = Modifier.testTag("message_person_$profileUserId")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(tokens.accentBlue)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Chat,
                            contentDescription = "Message $profileDisplayName",
                            tint = tokens.onAccent,
                            modifier = Modifier.size(17.dp)
                        )
                    }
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PersonAdd,
                    contentDescription = null,
                    tint = tokens.accentBlue,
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
                        focusedBorderColor = tokens.accentBlue,
                        unfocusedBorderColor = tokens.borderArchitectural,
                        focusedTextColor = tokens.textPrimary,
                        unfocusedTextColor = tokens.textPrimary,
                        cursorColor = tokens.accentBlue
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_contact_phone_input")
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (hasMinDigits) tokens.accentBlue else tokens.accentBlue.copy(alpha = 0.30f))
                        .clickable(enabled = hasMinDigits && !isSearching) {
                            haptics.lightTap()
                            onSubmit()
                        }
                        .padding(horizontal = 20.dp)
                        .testTag("add_contact_phone_button")
                ) {
                    if (isSearching) {
                        CircularProgressIndicator(
                            color = tokens.onAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = "Add",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.onAccent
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
            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(thickness = 0.5.dp, color = tokens.borderMid)
        }
    }
