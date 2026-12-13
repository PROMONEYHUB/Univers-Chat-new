package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.UserProfile
import com.example.ui.components.IosSearchField
import com.example.ui.components.IosSegmentedControl
import com.example.ui.components.SegmentedTabItem
import com.example.ui.components.UserAvatar
import com.example.ui.components.rememberIosHaptics


import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType

@Composable
fun NewConversationDialog(
    people: List<UserProfile>,
    currentUserId: String,
    connectedUserIds: Set<String> = emptySet(),
    matchedContactUserIds: Set<String> = emptySet(),
    localContactNamesByHash: Map<String, String> = emptyMap(),
    strictContactPrivacy: Boolean = true,
    initialGroupMode: Boolean = false,
    onDismiss: () -> Unit,
    onStartDirect: (UserProfile) -> Unit,
    onCreateGroup: (title: String, topic: String, members: List<UserProfile>) -> Unit,
    onLookupPhone: ((String, (UserProfile?, String?) -> Unit) -> Unit)? = null
) {
    val haptics = rememberIosHaptics()
    var isGroupMode by remember { mutableStateOf(initialGroupMode) }
    var groupTitle by remember { mutableStateOf("") }
    var groupTopic by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var phoneInput by remember { mutableStateOf("") }
    var isLookingUpPhone by remember { mutableStateOf(false) }
    var phoneError by remember { mutableStateOf<String?>(null) }
    val selectedIds = remember { mutableStateListOf<String>() }
    val addedPhonePeople = remember { mutableStateListOf<UserProfile>() }

    val trimmedSearch = search.trim()
    val normalizedSearch = trimmedSearch.removePrefix("@")

    val knownContactIds = remember(connectedUserIds, matchedContactUserIds) {
        connectedUserIds + matchedContactUserIds
    }

    val contactPeople = remember(people, addedPhonePeople.size, currentUserId, knownContactIds) {
        (addedPhonePeople + people)
            .filter {
                val uid = it.userId.orEmpty()
                uid.isNotBlank() && uid != currentUserId && (uid in knownContactIds || addedPhonePeople.any { a -> a.userId == uid })
            }
            .distinctBy { it.userId }
            .sortedWith(
                compareByDescending<UserProfile> { it.isOnline == true }
                    .thenBy { it.displayName.orEmpty().lowercase() }
            )
    }

    val isSearchActive = normalizedSearch.isNotEmpty()

    val contactMatches = remember(contactPeople, normalizedSearch, isSearchActive, localContactNamesByHash) {
        if (!isSearchActive) {
            contactPeople
        } else {
            contactPeople.filter { person ->
                val savedName = person.phoneHash?.takeIf { it.isNotBlank() }?.let { localContactNamesByHash[it] }
                person.displayName.orEmpty().contains(normalizedSearch, ignoreCase = true) ||
                    person.handle.orEmpty().contains(normalizedSearch, ignoreCase = true) ||
                    (savedName?.contains(normalizedSearch, ignoreCase = true) == true)
            }
        }
    }

    val allOtherPeople = remember(people, addedPhonePeople.size, currentUserId) {
        (addedPhonePeople + people)
            .filter { !it.userId.isNullOrBlank() && it.userId != currentUserId }
            .distinctBy { it.userId }
    }
    val selectedPeople = remember(allOtherPeople, selectedIds.size, selectedIds.toList()) {
        allOtherPeople.filter { it.userId.orEmpty() in selectedIds }
    }

    val modeTabs = remember {
        listOf(
            SegmentedTabItem(value = false, label = "Direct", testTag = "mode_direct_chip"),
            SegmentedTabItem(value = true, label = "Group", testTag = "mode_group_chip")
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 40.dp)
                .imePadding(),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.background,
                tonalElevation = 4.dp,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .heightIn(max = 760.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Sheet Grabber
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(38.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                        )
                    }

                    // Sheet Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            onClick = {
                                haptics.lightTap()
                                onDismiss()
                            }
                        ) {
                            Text(
                                text = "Cancel",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Text(
                            text = if (isGroupMode) "New Group" else "New Message",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        if (isGroupMode) {
                            Button(
                                onClick = {
                                    haptics.success()
                                    onCreateGroup(groupTitle, groupTopic, selectedPeople)
                                },
                                enabled = groupTitle.trim().isNotEmpty(),
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.onBackground,
                                    contentColor = MaterialTheme.colorScheme.background
                                ),
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("create_group_confirm_button")
                            ) {
                                Text("Create", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            Spacer(modifier = Modifier.width(68.dp))
                        }
                    }

                    // Sliding Mode Switcher
                    IosSegmentedControl(
                        items = modeTabs,
                        selectedValue = isGroupMode,
                        onSelect = { isGroupMode = it },
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                    )

                    // Group Setup Inset Grouped Card
                    AnimatedVisibility(
                        visible = isGroupMode,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = 0.6.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(20.dp)
                                    )
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.surfaceVariant),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Groups,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Box(modifier = Modifier.fillMaxWidth()) {
                                                if (groupTitle.isEmpty()) {
                                                    Text(
                                                        text = "Group name",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                BasicTextField(
                                                    value = groupTitle,
                                                    onValueChange = { groupTitle = it.take(80) },
                                                    singleLine = true,
                                                    textStyle = MaterialTheme.typography.titleMedium.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    ),
                                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("group_title_input")
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            HorizontalDivider(
                                                thickness = 0.6.dp,
                                                color = MaterialTheme.colorScheme.outlineVariant
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Box(modifier = Modifier.fillMaxWidth()) {
                                                if (groupTopic.isEmpty()) {
                                                    Text(
                                                        text = "Description (optional)",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                BasicTextField(
                                                    value = groupTopic,
                                                    onValueChange = { groupTopic = it.take(160) },
                                                    singleLine = true,
                                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    ),
                                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Selected Members Token Strip
                            AnimatedVisibility(visible = selectedPeople.isNotEmpty()) {
                                Column {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(
                                            items = selectedPeople.distinctBy { it.userId.orEmpty() },
                                            key = { it.userId.orEmpty() }
                                        ) { member ->
                                            val memberId = member.userId.orEmpty()
                                            val memberName = member.displayName.orEmpty().ifBlank { "Member" }
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable { selectedIds.remove(memberId) }
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(start = 5.dp, end = 9.dp, top = 4.dp, bottom = 4.dp)
                                                ) {
                                                    UserAvatar(
                                                        name = memberName,
                                                        photoUrl = member.photoUrl,
                                                        size = 24.dp
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = memberName.substringBefore(" "),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Medium,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Remove $memberName",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }

                    if (onLookupPhone != null) {
                        val performLookup = {
                            if (!isLookingUpPhone && phoneInput.count { it.isDigit() } >= 7) {
                                isLookingUpPhone = true
                                phoneError = null
                                onLookupPhone(phoneInput) { found, errMsg ->
                                    isLookingUpPhone = false
                                    if (found != null && !found.userId.isNullOrBlank()) {
                                        phoneInput = ""
                                        phoneError = null
                                        if (!isGroupMode) {
                                            onStartDirect(found)
                                        } else {
                                            if (addedPhonePeople.none { it.userId == found.userId }) {
                                                addedPhonePeople.add(found)
                                            }
                                            val uid = found.userId.orEmpty()
                                            if (uid !in selectedIds) selectedIds.add(uid)
                                        }
                                    } else {
                                        phoneError = errMsg ?: "This number is not on Univers Chat yet"
                                    }
                                }
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = phoneInput,
                                    onValueChange = {
                                        phoneInput = it
                                        phoneError = null
                                    },
                                    placeholder = { Text("Add by phone number (+1…)") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.PersonAdd,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Phone,
                                        imeAction = ImeAction.Search
                                    ),
                                    keyboardActions = KeyboardActions(onSearch = { performLookup() }),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("dialog_lookup_phone_input")
                                )
                                Button(
                                    onClick = { performLookup() },
                                    enabled = phoneInput.count { it.isDigit() } >= 7 && !isLookingUpPhone,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("dialog_lookup_phone_button")
                                ) {
                                    if (isLookingUpPhone) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Text("Find")
                                    }
                                }
                            }
                            if (!phoneError.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = phoneError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                        }
                    }

                    // Search Inside Sheet
                    IosSearchField(
                        query = search,
                        onQueryChange = { search = it },
                        placeholder = "Search contacts",
                        showCancelWhenActive = false,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                    )

                    val hasAnyResults = contactMatches.isNotEmpty()

                    if (!hasAnyResults) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 20.dp)
                        ) {
                            Text(
                                text = when {
                                    isSearchActive -> "No contacts found matching \"$trimmedSearch\"."
                                    isGroupMode -> "No contacts yet. Add friends by phone number above."
                                    else -> "No contacts on Univers Chat yet."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Your contacts list only shows people in your phonebook or existing chats. Enter a phone number above to start a chat with someone new.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            if (contactMatches.isNotEmpty()) {
                                item(key = "contacts_header") {
                                    Text(
                                        text = if (isSearchActive) "Contacts (${contactMatches.size})" else "Contacts",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                                    )
                                }

                                items(
                                    items = contactMatches.distinctBy { it.userId.orEmpty() },
                                    key = { "contact_${it.userId.orEmpty()}" }
                                ) { person ->
                                    val personId = person.userId.orEmpty()
                                    val personName = person.displayName.orEmpty().ifBlank { "Member" }
                                    val personHandle = person.handle.orEmpty()
                                    val isSelected = personId in selectedIds
                                    val savedPhoneName = person.phoneHash?.takeIf { it.isNotBlank() }?.let { localContactNamesByHash[it] }

                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    if (isGroupMode) {
                                                        haptics.selectionTick()
                                                        if (isSelected) selectedIds.remove(personId)
                                                        else selectedIds.add(personId)
                                                    } else {
                                                        haptics.lightTap()
                                                        onStartDirect(person)
                                                    }
                                                }
                                                .padding(horizontal = 18.dp, vertical = 11.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            UserAvatar(
                                                name = personName,
                                                photoUrl = person.photoUrl,
                                                size = 44.dp,
                                                showPresence = true,
                                                isOnline = person.isOnline == true,
                                                showStoryRing = false
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = savedPhoneName ?: personName,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val subline = buildString {
                                                    if (savedPhoneName != null) {
                                                        append(personName)
                                                        append(" • ")
                                                    }
                                                    if (personHandle.isNotBlank()) {
                                                        append("@$personHandle")
                                                    }
                                                }
                                                if (subline.isNotBlank()) {
                                                    Text(
                                                        text = subline,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            if (isGroupMode) {
                                                Icon(
                                                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                                    contentDescription = if (isSelected) "Selected" else "Not selected",
                                                    tint = if (isSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.outline
                                                )
                                            }
                                        }
                                        HorizontalDivider(
                                            thickness = 0.55.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                            modifier = Modifier.padding(start = 74.dp, end = 18.dp)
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
