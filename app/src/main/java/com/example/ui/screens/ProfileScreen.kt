package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PrivateUser
import com.example.data.model.UserProfile
import com.example.data.model.UsernameAvailabilityState
import com.example.data.model.UsernameCheckUiState
import com.example.data.model.UsernameValidationResult
import com.example.data.model.UsernameValidator
import com.example.ui.components.GlassSurface
import com.example.ui.components.ImageUtils
import com.example.ui.components.Motion
import com.example.ui.components.UserAvatar
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.LocalIsTelegramDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ProfileScreen(
    userProfile: UserProfile?,
    privateUser: PrivateUser?,
    isBusy: Boolean,
    onSaveProfile: (
        displayName: String,
        handle: String,
        bio: String,
        statusVibe: String,
        isOnline: Boolean,
        isDiscoverable: Boolean
    ) -> Unit,
    onUpdatePrivacy: (readReceipts: Boolean, notifications: Boolean) -> Unit,
    onSignOut: () -> Unit,
    isUploadingPhoto: Boolean = false,
    onUploadProfilePhoto: (String) -> Unit = {},
    onRemoveProfilePhoto: () -> Unit = {},
    hasPhoneNotificationPermission: Boolean = true,
    onRequestNotificationPermission: () -> Unit = {},
    blockedUserIds: Set<String> = emptySet(),
    allPeople: List<UserProfile> = emptyList(),
    onUnblockUser: (String) -> Unit = {},
    showBackButton: Boolean = false,
    onBack: () -> Unit = {},
    isNightMode: Boolean = LocalIsTelegramDark.current,
    onToggleNightMode: () -> Unit = {},
    onOpenNotifications: (() -> Unit)? = null,
    unreadNotificationsCount: Long = 0L,
    onOpenSavedMessages: (() -> Unit)? = null,
    strictContactPrivacy: Boolean = true,
    onToggleStrictContactPrivacy: (Boolean) -> Unit = {},
    allowStrangerCalls: Boolean = false,
    onToggleAllowStrangerCalls: (Boolean) -> Unit = {},
    linkPreviewsEnabled: Boolean = true,
    onToggleLinkPreviews: (Boolean) -> Unit = {},
    usernameCheckState: UsernameCheckUiState = UsernameCheckUiState(),
    onUsernameChange: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var displayName by remember(userProfile?.userId) { mutableStateOf(userProfile?.displayName.orEmpty()) }
    var handle by remember(userProfile?.userId) { mutableStateOf(userProfile?.handle.orEmpty()) }
    var bio by remember(userProfile?.userId) { mutableStateOf(userProfile?.bio.orEmpty()) }
    var statusText by remember(userProfile?.userId) { mutableStateOf(userProfile?.statusVibe.orEmpty()) }
    var isOnline by remember(userProfile?.userId) { mutableStateOf(userProfile?.isOnline ?: true) }
    var isDiscoverable by remember(userProfile?.userId) { mutableStateOf(userProfile?.isDiscoverable ?: true) }
    var isEditProfileExpanded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(userProfile) {
        if (userProfile != null && !isEditProfileExpanded) {
            displayName = userProfile.displayName.orEmpty()
            handle = userProfile.handle.orEmpty()
            bio = userProfile.bio.orEmpty()
            statusText = userProfile.statusVibe.orEmpty()
            isOnline = userProfile.isOnline ?: true
            isDiscoverable = userProfile.isDiscoverable ?: true
        }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberIosHaptics()
    val clipboardManager = LocalClipboardManager.current

    var showBlockedDialog by remember { mutableStateOf(false) }
    var showPhotoPreview by remember { mutableStateOf(false) }
    var isEncodingPhoto by remember { mutableStateOf(false) }

    val photoBusy = isUploadingPhoto || isEncodingPhoto
    val currentPhotoUrl = userProfile?.photoUrl.orEmpty()
    val readReceipts = privateUser?.readReceiptsEnabled ?: true
    val notifications = privateUser?.notificationsEnabled ?: true

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isEncodingPhoto = true
                val dataUri = withContext(Dispatchers.IO) {
                    ImageUtils.encodeAvatarToDataUri(context, uri)
                }
                isEncodingPhoto = false
                if (dataUri == null) {
                    Toast.makeText(
                        context,
                        "Could not process the selected photo. Please try another image.",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    haptics.success()
                    onUploadProfilePhoto(dataUri)
                }
            }
        }
    }

    val launchAvatarPicker = {
        haptics.lightTap()
        avatarPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val tokens = LocalGlassTokens.current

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
                        .padding(
                            start = if (showBackButton) 4.dp else 16.dp,
                            end = 8.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showBackButton) {
                        IconButton(
                            onClick = {
                                haptics.lightTap()
                                onBack()
                            },
                            modifier = Modifier.testTag("settings_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = tokens.textPrimary
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.my_profile_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = tokens.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            haptics.lightTap()
                            isEditProfileExpanded = !isEditProfileExpanded
                        },
                        modifier = Modifier.testTag("toggle_edit_profile_button")
                    ) {
                        Text(
                            text = if (isEditProfileExpanded) "Done" else "Edit",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.accentCyan
                        )
                    }
                }
                HorizontalDivider(
                    thickness = 0.6.dp,
                    color = tokens.borderMid
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(top = 12.dp, bottom = 114.dp)
        ) {
            GlassSurface(
                shape = RoundedCornerShape(20.dp),
                blurRadius = 18.dp,
                shadowElevation = 2.dp,
                pressScale = 0.98f,
                onClick = {
                    haptics.lightTap()
                    isEditProfileExpanded = !isEditProfileExpanded
                },
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !photoBusy) {
                                if (currentPhotoUrl.isNotBlank()) {
                                    haptics.lightTap()
                                    showPhotoPreview = true
                                } else {
                                    launchAvatarPicker()
                                }
                            }
                            .testTag("profile_avatar_preview")
                    ) {
                        UserAvatar(
                            name = displayName.ifBlank { userProfile?.displayName ?: "You" },
                            photoUrl = currentPhotoUrl,
                            size = 66.dp,
                            showPresence = false,
                            isOnline = isOnline,
                            showGlassRing = true
                        )
                        if (photoBusy) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.48f)),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !photoBusy) { launchAvatarPicker() }
                            .testTag("upload_profile_photo_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(tokens.accentBlue)
                                .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = stringResource(R.string.upload_profile_photo),
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName.ifBlank { "Member" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (handle.isNotBlank()) {
                        Text(
                            text = "@$handle",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.accentCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (bio.trim().isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = bio.trim(),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            }

            // Collapsible Edit Profile Form inside a GlassSurface card
            AnimatedVisibility(
                visible = isEditProfileExpanded,
                enter = fadeIn(Motion.fastTween()) + expandVertically(animationSpec = Motion.defaultSpring()),
                exit = fadeOut(Motion.fastTween()) + shrinkVertically(animationSpec = Motion.fastTween())
            ) {
                val cleanHandle = UsernameValidator.normalizeInput(handle)
                val currentSavedHandle = userProfile?.handle?.trim()?.lowercase().orEmpty()
                val handleValidation = UsernameValidator.validate(cleanHandle)
                val isUnchangedHandle = cleanHandle.isNotBlank() && cleanHandle == currentSavedHandle
                val matchedAvailability = if (isUnchangedHandle) {
                    UsernameAvailabilityState.CURRENT_OWNED
                } else if (handleValidation is UsernameValidationResult.Invalid) {
                    UsernameAvailabilityState.INVALID
                } else if (usernameCheckState.normalizedHandle == cleanHandle) {
                    usernameCheckState.state
                } else {
                    UsernameAvailabilityState.CHECKING
                }
                val isHandleReady = handleValidation is UsernameValidationResult.Valid &&
                    (isUnchangedHandle ||
                        matchedAvailability == UsernameAvailabilityState.AVAILABLE ||
                        matchedAvailability == UsernameAvailabilityState.CURRENT_OWNED)
                val canSave = !isBusy && displayName.trim().length in 1..60 && isHandleReady
                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = tokens.accentBlue,
                    unfocusedBorderColor = tokens.borderMid.copy(alpha = 0.55f),
                    errorBorderColor = tokens.errorRed,
                    focusedLabelColor = tokens.accentCyan,
                    unfocusedLabelColor = tokens.textSecondary,
                    focusedTextColor = tokens.textPrimary,
                    unfocusedTextColor = tokens.textPrimary,
                    cursorColor = tokens.accentBlue
                )
                GlassSurface(
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { if (!photoBusy) launchAvatarPicker() },
                                modifier = Modifier.testTag("profile_set_photo_button")
                            ) {
                                Text(
                                    text = if (currentPhotoUrl.isBlank()) "Add photo" else "Change photo",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.accentCyan,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (currentPhotoUrl.isNotBlank()) {
                                TextButton(
                                    onClick = {
                                        if (!photoBusy) {
                                            haptics.impactMedium()
                                            onRemoveProfilePhoto()
                                        }
                                    },
                                    modifier = Modifier.testTag("remove_profile_photo_button")
                                ) {
                                    Text(
                                        text = "Remove photo",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = tokens.errorRed
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it.take(60) },
                            label = { Text("Name") },
                            placeholder = { Text("Your name") },
                            isError = displayName.trim().isEmpty(),
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_display_name_input")
                        )

                        OutlinedTextField(
                            value = handle,
                            onValueChange = { next ->
                                val lowered = next.lowercase().removePrefix("@").take(24)
                                handle = lowered
                                onUsernameChange(lowered)
                            },
                            label = { Text("Username") },
                            prefix = { Text("@", color = tokens.textSecondary) },
                            supportingText = {
                                val statusMsg = when {
                                    isUnchangedHandle -> "Can be changed once every 30 days"
                                    handleValidation is UsernameValidationResult.Invalid -> handleValidation.reason
                                    matchedAvailability == UsernameAvailabilityState.CHECKING -> "Checking availability…"
                                    matchedAvailability == UsernameAvailabilityState.AVAILABLE ->
                                        usernameCheckState.message ?: "@$cleanHandle is available"
                                    matchedAvailability == UsernameAvailabilityState.TAKEN ->
                                        usernameCheckState.message ?: "@$cleanHandle is already taken"
                                    else -> "3–20 chars: a–z, 0–9, _ (changeable once every 30 days)"
                                }
                                val statusColor = when {
                                    matchedAvailability == UsernameAvailabilityState.INVALID ||
                                        matchedAvailability == UsernameAvailabilityState.TAKEN -> tokens.errorRed
                                    matchedAvailability == UsernameAvailabilityState.AVAILABLE && !isUnchangedHandle ->
                                        MaterialTheme.colorScheme.tertiary
                                    else -> tokens.textSecondary
                                }
                                Text(text = statusMsg, color = statusColor)
                            },
                            isError = matchedAvailability == UsernameAvailabilityState.INVALID ||
                                matchedAvailability == UsernameAvailabilityState.TAKEN,
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_handle_input")
                        )

                        OutlinedTextField(
                            value = bio,
                            onValueChange = { bio = it.take(160) },
                            label = { Text("Bio") },
                            placeholder = { Text(stringResource(R.string.profile_bio_placeholder)) },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(16.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_bio_input")
                        )

                        GlassSurface(
                            shape = RoundedCornerShape(16.dp),
                            tintColor = tokens.accentBlue,
                            tintAlpha = if (canSave) 1f else 0.35f,
                            highlighted = false,
                            borderWidth = 0.dp,
                            enableBlur = false,
                            shadowElevation = 0.dp,
                            pressScale = if (canSave) 0.97f else null,
                            enabled = canSave,
                            onClick = {
                                haptics.success()
                                onSaveProfile(displayName, cleanHandle, bio, statusText, isOnline, isDiscoverable)
                                isEditProfileExpanded = false
                            },
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .alpha(if (canSave) 1f else 0.55f)
                                .testTag("save_profile_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Saving…",
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                } else {
                                    Text(
                                        text = "Save",
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // General
            SettingsSectionLabel("General")

            GlassSurface(
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {

            SettingsSwitchRow(
                icon = Icons.Outlined.DarkMode,
                title = "Dark mode",
                subtitle = if (isNightMode) "On" else "Off",
                checked = isNightMode,
                onCheckedChange = { onToggleNightMode() },
                modifier = Modifier.testTag("settings_night_mode_switch")
            )

            SettingsRowDivider()

            if (onOpenNotifications != null) {
                SettingsNavigationRow(
                    icon = Icons.Outlined.Notifications,
                    title = "Notifications",
                    subtitle = if (notifications && hasPhoneNotificationPermission) {
                        "Alerts, previews and muted chats"
                    } else {
                        "Paused"
                    },
                    trailingBadge = when {
                        unreadNotificationsCount > 0L -> if (unreadNotificationsCount > 99L) "99+" else "$unreadNotificationsCount"
                        !hasPhoneNotificationPermission -> "Off"
                        else -> null
                    },
                    onClick = {
                        haptics.lightTap()
                        onOpenNotifications()
                    },
                    modifier = Modifier.testTag("settings_open_notifications_row")
                )
            } else {
                SettingsSwitchRow(
                    icon = Icons.Outlined.Notifications,
                    title = "Notifications",
                    subtitle = "Receive message and call alerts",
                    checked = notifications,
                    onCheckedChange = { enabled ->
                        if (enabled && !hasPhoneNotificationPermission) {
                            onRequestNotificationPermission()
                        }
                        onUpdatePrivacy(readReceipts, enabled)
                    }
                )
            }

            if (notifications && !hasPhoneNotificationPermission) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onRequestNotificationPermission)
                        .testTag("enable_notifications_banner")
                ) {
                    Text(
                        text = "Notification permission is off. Tap to enable.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
                }
            }

            // Privacy
            SettingsSectionLabel("Privacy & Contacts")

            GlassSurface(
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {

            SettingsSwitchRow(
                icon = Icons.Outlined.DoneAll,
                title = "Read receipts",
                subtitle = "Let others see when you read messages",
                checked = readReceipts,
                onCheckedChange = { onUpdatePrivacy(it, notifications) }
            )

            SettingsRowDivider()

            SettingsSwitchRow(
                icon = Icons.Outlined.Visibility,
                title = "Online status",
                subtitle = "Show when you are active on Univers Chat",
                checked = isOnline,
                onCheckedChange = { newVal ->
                    isOnline = newVal
                    onSaveProfile(displayName, handle, bio, statusText, newVal, isDiscoverable)
                }
            )

            SettingsRowDivider()

            SettingsSwitchRow(
                icon = Icons.Outlined.Public,
                title = "Discoverable in search",
                subtitle = "Allow people to find your profile by username or phone number",
                checked = isDiscoverable,
                onCheckedChange = { newVal ->
                    isDiscoverable = newVal
                    onSaveProfile(displayName, handle, bio, statusText, isOnline, newVal)
                }
            )

            SettingsRowDivider()

            SettingsSwitchRow(
                icon = Icons.Outlined.Contacts,
                title = "Strict Contact Privacy",
                subtitle = "Only show and search saved contacts; hide strangers across the app",
                checked = strictContactPrivacy,
                onCheckedChange = onToggleStrictContactPrivacy
            )

            SettingsRowDivider()

            SettingsSwitchRow(
                icon = Icons.Outlined.Call,
                title = "Calls from strangers",
                subtitle = if (allowStrangerCalls) "Anyone can start a voice or video call with you" else "Only saved contacts can call you",
                checked = allowStrangerCalls,
                onCheckedChange = onToggleAllowStrangerCalls
            )

            SettingsRowDivider()

            SettingsSwitchRow(
                icon = Icons.Outlined.Link,
                title = "Link previews",
                subtitle = if (linkPreviewsEnabled) {
                    "Generate preview cards when you send links"
                } else {
                    "Off — never fetch or display link preview cards"
                },
                checked = linkPreviewsEnabled,
                onCheckedChange = onToggleLinkPreviews,
                modifier = Modifier.testTag("settings_link_previews_switch")
            )

            SettingsRowDivider()

            SettingsNavigationRow(
                icon = Icons.Outlined.Block,
                title = "Blocked users",
                subtitle = if (blockedUserIds.isEmpty()) "None" else "${blockedUserIds.size} blocked",
                onClick = {
                    haptics.lightTap()
                    showBlockedDialog = true
                },
                modifier = Modifier.testTag("manage_blocked_users_row")
            )
                }
            }

            GlassSurface(
                shape = RoundedCornerShape(18.dp),
                enableBlur = false,
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = tokens.accentCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Phone numbers are anonymized with SHA-256 hashes on-device. Univers Chat never shares your phone number or lists your profile to strangers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }
            }

            // Account
            SettingsSectionLabel("Account")

            GlassSurface(
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {

            SettingsNavigationRow(
                icon = Icons.Outlined.AlternateEmail,
                title = "@${handle.ifBlank { "member" }}",
                subtitle = "Tap to copy username",
                showChevron = false,
                onClick = {
                    haptics.lightTap()
                    val h = "@${handle.ifBlank { "member" }}"
                    clipboardManager.setText(AnnotatedString(h))
                    Toast.makeText(context, "Copied $h", Toast.LENGTH_SHORT).show()
                }
            )

            if (!privateUser?.email.isNullOrBlank()) {
                SettingsRowDivider()
                SettingsNavigationRow(
                    icon = Icons.Outlined.Info,
                    title = privateUser?.email.orEmpty(),
                    subtitle = "Account",
                    showChevron = false,
                    onClick = {}
                )
            }

            SettingsRowDivider()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .clickable {
                        haptics.impactMedium()
                        onSignOut()
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("sign_out_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    tint = tokens.errorRed,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = "Log out",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = tokens.errorRed
                )
            }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showPhotoPreview && currentPhotoUrl.isNotBlank()) {
        AvatarFullScreenDialog(
            displayName = displayName.ifBlank { userProfile?.displayName ?: "Profile Photo" },
            photoUrl = currentPhotoUrl,
            onDismiss = { showPhotoPreview = false },
            onChangePhoto = launchAvatarPicker,
            onRemovePhoto = onRemoveProfilePhoto
        )
    }

    if (showBlockedDialog) {
        BlockedUsersDialog(
            blockedUserIds = blockedUserIds,
            allPeople = allPeople,
            onDismiss = { showBlockedDialog = false },
            onUnblockUser = onUnblockUser
        )
    }
}

@Composable
private fun SettingsSectionLabel(title: String) {
    val tokens = LocalGlassTokens.current
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = tokens.textSecondary,
        modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 6.dp)
    )
}

@Composable
private fun SettingsRowDivider() {
    val tokens = LocalGlassTokens.current
    HorizontalDivider(
        thickness = 0.55.dp,
        color = tokens.borderMid,
        modifier = Modifier.padding(start = 54.dp, end = 16.dp)
    )
}

@Composable
private fun SettingsNavigationRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailingBadge: String? = null,
    showChevron: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tokens.textSecondary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!trailingBadge.isNullOrBlank()) {
            Surface(
                shape = CircleShape,
                color = tokens.accentBlue.copy(alpha = 0.28f)
            ) {
                Text(
                    text = trailingBadge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.textPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = tokens.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable {
                haptics.selectionTick()
                onCheckedChange(!checked)
            }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tokens.textSecondary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = tokens.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = {
                haptics.selectionTick()
                onCheckedChange(it)
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = tokens.accentBlue,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = tokens.textSecondary,
                uncheckedTrackColor = if (tokens.isDark) Color(0xFF1F2633) else Color(0xFFE2E8F0),
                uncheckedBorderColor = tokens.borderMid
            )
        )
    }
}
