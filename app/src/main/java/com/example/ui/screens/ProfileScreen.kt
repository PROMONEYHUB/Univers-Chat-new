package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.data.model.EditProfileDraft
import com.example.data.model.PrivateUser
import com.example.data.model.UserAvatarDoc
import com.example.data.model.UserProfile
import com.example.data.model.UsernameCheckUiState
import com.example.ui.components.GlassSurface
import com.example.ui.components.UserAvatar
import com.example.ui.components.rememberIosHaptics
import com.example.ui.profile.EditProfileScreen
import com.example.ui.profile.ProfilePreviewScreen
import com.example.ui.profile.ProfileQrScannerScreen
import com.example.ui.profile.ProfileQrScreen
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.LocalIsTelegramDark

private enum class SettingsSubscreen {
    MAIN,
    EDIT_PROFILE,
    PROFILE_PREVIEW,
    MY_QR,
    SCAN_QR
}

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
    currentUserAvatars: List<UserAvatarDoc> = emptyList(),
    usernameCooldownDays: Int = 0,
    onRefreshUsernameCooldown: () -> Unit = {},
    onSaveEditedProfile: (
        EditProfileDraft,
        (success: Boolean, errorMessage: String?, queuedOffline: Boolean) -> Unit
    ) -> Unit = { _, cb -> cb(true, null, false) },
    onFetchPublicSnapshot: (
        String,
        (UserProfile?, List<UserAvatarDoc>, String?) -> Unit
    ) -> Unit = { _, cb -> cb(userProfile, currentUserAvatars, null) },
    onResolveHandleToUid: (String, (String?, String?) -> Unit) -> Unit = { _, cb -> cb(null, null) },
    onOpenUserProfileById: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var activeSubscreen by rememberSaveable { mutableStateOf(SettingsSubscreen.MAIN) }

    when (activeSubscreen) {
        SettingsSubscreen.EDIT_PROFILE -> {
            EditProfileScreen(
                userProfile = userProfile,
                privateUser = privateUser,
                userAvatars = currentUserAvatars,
                isBusy = isBusy,
                usernameCheckState = usernameCheckState,
                usernameCooldownDays = usernameCooldownDays,
                onRefreshCooldown = onRefreshUsernameCooldown,
                onUsernameChange = onUsernameChange,
                onSaveProfile = onSaveEditedProfile,
                onOpenPreview = { activeSubscreen = SettingsSubscreen.PROFILE_PREVIEW },
                onOpenQr = { activeSubscreen = SettingsSubscreen.MY_QR },
                onBack = { activeSubscreen = SettingsSubscreen.MAIN },
                modifier = modifier
            )
            return
        }

        SettingsSubscreen.PROFILE_PREVIEW -> {
            ProfilePreviewScreen(
                currentUserId = userProfile?.userId.orEmpty(),
                fallbackPublicProfile = userProfile,
                fallbackPublicAvatars = currentUserAvatars,
                onFetchPublicSnapshot = onFetchPublicSnapshot,
                onBack = { activeSubscreen = SettingsSubscreen.EDIT_PROFILE },
                modifier = modifier
            )
            return
        }

        SettingsSubscreen.MY_QR -> {
            ProfileQrScreen(
                userProfile = userProfile,
                onOpenScanner = { activeSubscreen = SettingsSubscreen.SCAN_QR },
                onBack = { activeSubscreen = SettingsSubscreen.EDIT_PROFILE },
                modifier = modifier
            )
            return
        }

        SettingsSubscreen.SCAN_QR -> {
            ProfileQrScannerScreen(
                onResolveHandleToUid = onResolveHandleToUid,
                onUserResolved = { resolvedUid ->
                    if (resolvedUid == userProfile?.userId) {
                        activeSubscreen = SettingsSubscreen.PROFILE_PREVIEW
                    } else {
                        activeSubscreen = SettingsSubscreen.MAIN
                        onOpenUserProfileById(resolvedUid)
                    }
                },
                onBack = { activeSubscreen = SettingsSubscreen.MY_QR },
                modifier = modifier
            )
            return
        }

        SettingsSubscreen.MAIN -> Unit
    }

    var displayName by remember(userProfile?.userId) { mutableStateOf(userProfile?.displayName.orEmpty()) }
    var handle by remember(userProfile?.userId) { mutableStateOf(userProfile?.handle.orEmpty()) }
    var isOnline by remember(userProfile?.userId) { mutableStateOf(userProfile?.isOnline ?: true) }
    var isDiscoverable by remember(userProfile?.userId) { mutableStateOf(userProfile?.isDiscoverable ?: true) }

    LaunchedEffect(userProfile) {
        if (userProfile != null) {
            displayName = userProfile.displayName.orEmpty()
            handle = userProfile.handle.orEmpty()
            isOnline = userProfile.isOnline ?: true
            isDiscoverable = userProfile.isDiscoverable ?: true
        }
    }

    val context = LocalContext.current
    val haptics = rememberIosHaptics()
    val clipboardManager = LocalClipboardManager.current
    var showBlockedDialog by remember { mutableStateOf(false) }

    val mainAvatarUri = remember(currentUserAvatars, userProfile?.photoUrl) {
        currentUserAvatars.minByOrNull { it.orderIndex ?: Int.MAX_VALUE }?.dataUri
            ?.takeIf { it.isNotBlank() }
            ?: userProfile?.photoUrl.orEmpty()
    }
    val readReceipts = privateUser?.readReceiptsEnabled ?: true
    val notifications = privateUser?.notificationsEnabled ?: true

    val summaryBio = remember(userProfile?.bio, privateUser?.bioVisible, privateUser?.hiddenBio) {
        if (privateUser?.bioVisible == false) {
            privateUser.hiddenBio.orEmpty().trim()
        } else {
            userProfile?.bio.orEmpty().trim()
        }
    }
    val summaryStatus = remember(userProfile, privateUser) {
        if (privateUser?.statusVisible == false) {
            val hs = privateUser.hiddenStatus
            val emoji = hs?.emoji?.trim().orEmpty()
            val text = hs?.text?.trim().orEmpty()
            listOf(emoji, text).filter { it.isNotEmpty() }.joinToString(" ").ifBlank { null }
        } else {
            userProfile?.activeStatusDisplay()
        }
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
                    IconButton(
                        onClick = {
                            haptics.lightTap()
                            activeSubscreen = SettingsSubscreen.MY_QR
                        },
                        modifier = Modifier.testTag("settings_qr_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.QrCode2,
                            contentDescription = "My QR code",
                            tint = tokens.accentCyan
                        )
                    }
                    TextButton(
                        onClick = {
                            haptics.lightTap()
                            activeSubscreen = SettingsSubscreen.EDIT_PROFILE
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("toggle_edit_profile_button")
                    ) {
                        Text(
                            text = "Edit",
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
                    activeSubscreen = SettingsSubscreen.EDIT_PROFILE
                },
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .testTag("settings_profile_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                    ) {
                        UserAvatar(
                            name = displayName.ifBlank { userProfile?.displayName ?: "You" },
                            photoUrl = mainAvatarUri,
                            size = 66.dp,
                            showPresence = false,
                            isOnline = isOnline,
                            showGlassRing = true
                        )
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
                        if (!summaryStatus.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = summaryStatus,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textPrimary.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (summaryBio.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = summaryBio,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Edit profile",
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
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
                            onSaveProfile(
                                displayName,
                                handle,
                                userProfile?.bio.orEmpty(),
                                userProfile?.statusVibe.orEmpty(),
                                newVal,
                                isDiscoverable
                            )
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
                            onSaveProfile(
                                displayName,
                                handle,
                                userProfile?.bio.orEmpty(),
                                userProfile?.statusVibe.orEmpty(),
                                isOnline,
                                newVal
                            )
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

                    SettingsRowDivider()

                    SettingsNavigationRow(
                        icon = Icons.Outlined.QrCode2,
                        title = "My QR and link",
                        subtitle = "Share your profile link or scan someone else's code",
                        onClick = {
                            haptics.lightTap()
                            activeSubscreen = SettingsSubscreen.MY_QR
                        },
                        modifier = Modifier.testTag("settings_my_qr_row")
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
