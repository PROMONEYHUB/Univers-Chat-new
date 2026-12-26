package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.automirrored.outlined.KeyboardReturn
import androidx.compose.material.icons.outlined.BlurOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.ScreenLockRotation
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Textsms
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.EditProfileDraft
import com.example.data.model.PrivateUser
import com.example.data.model.UserAvatarDoc
import com.example.data.model.UserProfile
import com.example.data.model.UsernameCheckUiState
import com.example.ui.components.LocalReduceMotion
import com.example.ui.components.UniversMotion
import com.example.ui.components.UniversPreferencesState
import com.example.ui.components.UserAvatar
import com.example.ui.components.rememberIosHaptics
import com.example.ui.profile.EditProfileScreen
import com.example.ui.profile.ProfilePreviewScreen
import com.example.ui.profile.ProfileQrScannerScreen
import com.example.ui.profile.ProfileQrScreen
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.LocalIsTelegramDark
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.privacy.GravityVector
import com.example.privacy.TiltApplyTo
import com.example.privacy.TiltSensitivity
import com.example.privacy.AppLockTimeout
import com.example.privacy.DeviceLockAuthResult
import com.example.privacy.DeviceLockAuthenticator
import com.example.privacy.TiltSensorMonitor
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class SettingsSubscreen(val depth: Int) {
    MAIN(0),
    EDIT_PROFILE(1),
    TILT_PROTECTION(1),
    STARRED_MESSAGES(1),
    PROFILE_PREVIEW(2),
    MY_QR(2),
    SCAN_QR(3)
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
    themeMode: String = if (isNightMode) "dark" else "light",
    onSelectThemeMode: (String) -> Unit = { mode ->
        val wantDark = mode == "dark" || mode == "oled"
        if (wantDark != isNightMode) onToggleNightMode()
    },
    selectedAccentKey: String = "CORAL",
    onSelectAccentTheme: (String) -> Unit = {},
    fontSizeMode: String = UniversPreferencesState.FONT_SIZE_DEFAULT,
    onSelectFontSizeMode: (String) -> Unit = {},
    hapticsEnabled: Boolean = true,
    onToggleHaptics: (Boolean) -> Unit = {},
    reduceMotionEnabled: Boolean = false,
    onToggleReduceMotion: (Boolean) -> Unit = {},
    reduceEffectsEnabled: Boolean = false,
    onToggleReduceEffects: (Boolean) -> Unit = {},
    enterKeySends: Boolean = false,
    onToggleEnterKeySends: (Boolean) -> Unit = {},
    typingIndicatorEnabled: Boolean = true,
    onToggleTypingIndicator: (Boolean) -> Unit = {},
    onOpenNotifications: (() -> Unit)? = null,
    unreadNotificationsCount: Long = 0L,
    onOpenSavedMessages: (() -> Unit)? = null,
    strictContactPrivacy: Boolean = true,
    onToggleStrictContactPrivacy: (Boolean) -> Unit = {},
    allowStrangerCalls: Boolean = false,
    onToggleAllowStrangerCalls: (Boolean) -> Unit = {},
    linkPreviewsEnabled: Boolean = true,
    onToggleLinkPreviews: (Boolean) -> Unit = {},
    tiltProtectionEnabled: Boolean = false,
    onToggleTiltProtection: (Boolean) -> Unit = {},
    tiltProtectionSensitivity: TiltSensitivity = TiltSensitivity.MEDIUM,
    onSelectTiltSensitivity: (TiltSensitivity) -> Unit = {},
    tiltProtectionApplyTo: TiltApplyTo = TiltApplyTo.ALL_CHATS,
    onSelectTiltApplyTo: (TiltApplyTo) -> Unit = {},
    tiltBaselineVector: GravityVector? = null,
    onSaveTiltBaseline: (GravityVector) -> Unit = {},
    onTiltSettingsVisibilityChanged: (Boolean) -> Unit = {},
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
    onOpenConversationById: (String) -> Unit = {},
    appLockEnabled: Boolean = false,
    onToggleAppLock: (Boolean) -> Unit = {},
    appLockTimeout: AppLockTimeout = AppLockTimeout.IMMEDIATE,
    onSelectAppLockTimeout: (AppLockTimeout) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var activeSubscreen by rememberSaveable { mutableStateOf(SettingsSubscreen.MAIN) }
    val reduceMotion = com.example.ui.components.useReduceMotion()
    val mainScrollState = rememberScrollState()

    val isTiltScreenOpen = activeSubscreen == SettingsSubscreen.TILT_PROTECTION
    LaunchedEffect(isTiltScreenOpen) {
        onTiltSettingsVisibilityChanged(isTiltScreenOpen)
    }
    DisposableEffect(Unit) {
        onDispose { onTiltSettingsVisibilityChanged(false) }
    }

    AnimatedContent(
        targetState = activeSubscreen,
        transitionSpec = {
            if (reduceMotion) {
                fadeIn(tween(110)) togetherWith fadeOut(tween(100))
            } else {
                val forward = targetState.depth >= initialState.depth
                if (forward) {
                    (slideInHorizontally(
                        initialOffsetX = { it },
                        animationSpec = tween(190, easing = UniversMotion.FluidOutEasing)
                    ) + fadeIn(tween(130, easing = UniversMotion.FluidOutEasing))) togetherWith
                        (slideOutHorizontally(
                            targetOffsetX = { -(it * 0.22f).toInt() },
                            animationSpec = tween(190, easing = UniversMotion.FluidOutEasing)
                        ) + fadeOut(tween(150, easing = UniversMotion.FluidOutEasing)))
                } else {
                    (slideInHorizontally(
                        initialOffsetX = { -(it * 0.22f).toInt() },
                        animationSpec = tween(180, easing = UniversMotion.FluidOutEasing)
                    ) + fadeIn(tween(130, easing = UniversMotion.FluidOutEasing))) togetherWith
                        (slideOutHorizontally(
                            targetOffsetX = { it },
                            animationSpec = tween(180, easing = UniversMotion.FluidOutEasing)
                        ) + fadeOut(tween(140, easing = UniversMotion.FluidOutEasing)))
                }
            }
        },
        label = "settings_subscreen_transition",
        modifier = modifier.fillMaxSize()
    ) { screen ->
        when (screen) {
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
                    onBack = { activeSubscreen = SettingsSubscreen.MAIN }
                )
            }

            SettingsSubscreen.TILT_PROTECTION -> {
                TiltProtectionScreen(
                    enabled = tiltProtectionEnabled,
                    onToggleEnabled = onToggleTiltProtection,
                    sensitivity = tiltProtectionSensitivity,
                    onSelectSensitivity = onSelectTiltSensitivity,
                    applyTo = tiltProtectionApplyTo,
                    onSelectApplyTo = onSelectTiltApplyTo,
                    baselineVector = tiltBaselineVector,
                    onSaveBaseline = onSaveTiltBaseline,
                    onBack = { activeSubscreen = SettingsSubscreen.MAIN }
                )
            }

            SettingsSubscreen.STARRED_MESSAGES -> {
                StarredMessagesScreen(
                    onOpenConversation = { convId ->
                        activeSubscreen = SettingsSubscreen.MAIN
                        onOpenConversationById(convId)
                    },
                    onBack = { activeSubscreen = SettingsSubscreen.MAIN }
                )
            }

            SettingsSubscreen.PROFILE_PREVIEW -> {
                ProfilePreviewScreen(
                    currentUserId = userProfile?.userId.orEmpty(),
                    fallbackPublicProfile = userProfile,
                    fallbackPublicAvatars = currentUserAvatars,
                    onFetchPublicSnapshot = onFetchPublicSnapshot,
                    onBack = { activeSubscreen = SettingsSubscreen.EDIT_PROFILE }
                )
            }

            SettingsSubscreen.MY_QR -> {
                ProfileQrScreen(
                    userProfile = userProfile,
                    onOpenScanner = { activeSubscreen = SettingsSubscreen.SCAN_QR },
                    onBack = { activeSubscreen = SettingsSubscreen.EDIT_PROFILE }
                )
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
                    onBack = { activeSubscreen = SettingsSubscreen.MY_QR }
                )
            }

            SettingsSubscreen.MAIN -> {
                SettingsMainContent(
                    userProfile = userProfile,
                    privateUser = privateUser,
                    currentUserAvatars = currentUserAvatars,
                    scrollState = mainScrollState,
                    showBackButton = showBackButton,
                    onBack = onBack,
                    onOpenEditProfile = { activeSubscreen = SettingsSubscreen.EDIT_PROFILE },
                    onOpenTiltProtection = { activeSubscreen = SettingsSubscreen.TILT_PROTECTION },
                    onOpenStarredMessages = { activeSubscreen = SettingsSubscreen.STARRED_MESSAGES },
                    onOpenMyQr = { activeSubscreen = SettingsSubscreen.MY_QR },
                    themeMode = themeMode,
                    onSelectThemeMode = onSelectThemeMode,
                    selectedAccentKey = selectedAccentKey,
                    onSelectAccentTheme = onSelectAccentTheme,
                    fontSizeMode = fontSizeMode,
                    onSelectFontSizeMode = onSelectFontSizeMode,
                    hapticsEnabled = hapticsEnabled,
                    onToggleHaptics = onToggleHaptics,
                    reduceMotionEnabled = reduceMotionEnabled,
                    onToggleReduceMotion = onToggleReduceMotion,
                    reduceEffectsEnabled = reduceEffectsEnabled,
                    onToggleReduceEffects = onToggleReduceEffects,
                    enterKeySends = enterKeySends,
                    onToggleEnterKeySends = onToggleEnterKeySends,
                    typingIndicatorEnabled = typingIndicatorEnabled,
                    onToggleTypingIndicator = onToggleTypingIndicator,
                    hasPhoneNotificationPermission = hasPhoneNotificationPermission,
                    onRequestNotificationPermission = onRequestNotificationPermission,
                    onOpenNotifications = onOpenNotifications,
                    unreadNotificationsCount = unreadNotificationsCount,
                    onOpenSavedMessages = onOpenSavedMessages,
                    onSaveProfile = onSaveProfile,
                    onUpdatePrivacy = onUpdatePrivacy,
                    strictContactPrivacy = strictContactPrivacy,
                    onToggleStrictContactPrivacy = onToggleStrictContactPrivacy,
                    allowStrangerCalls = allowStrangerCalls,
                    onToggleAllowStrangerCalls = onToggleAllowStrangerCalls,
                    linkPreviewsEnabled = linkPreviewsEnabled,
                    onToggleLinkPreviews = onToggleLinkPreviews,
                    tiltProtectionEnabled = tiltProtectionEnabled,
                    tiltProtectionSensitivity = tiltProtectionSensitivity,
                    tiltBaselineVector = tiltBaselineVector,
                    appLockEnabled = appLockEnabled,
                    onToggleAppLock = onToggleAppLock,
                    appLockTimeout = appLockTimeout,
                    onSelectAppLockTimeout = onSelectAppLockTimeout,
                    blockedUserIds = blockedUserIds,
                    allPeople = allPeople,
                    onUnblockUser = onUnblockUser,
                    onSignOut = onSignOut
                )
            }
        }
    }
}

@Composable
private fun SettingsMainContent(
    userProfile: UserProfile?,
    privateUser: PrivateUser?,
    currentUserAvatars: List<UserAvatarDoc>,
    scrollState: androidx.compose.foundation.ScrollState,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onOpenEditProfile: () -> Unit,
    onOpenTiltProtection: () -> Unit,
    onOpenStarredMessages: () -> Unit,
    onOpenMyQr: () -> Unit,
    themeMode: String,
    onSelectThemeMode: (String) -> Unit,
    selectedAccentKey: String,
    onSelectAccentTheme: (String) -> Unit,
    fontSizeMode: String,
    onSelectFontSizeMode: (String) -> Unit,
    hapticsEnabled: Boolean,
    onToggleHaptics: (Boolean) -> Unit,
    reduceMotionEnabled: Boolean,
    onToggleReduceMotion: (Boolean) -> Unit,
    reduceEffectsEnabled: Boolean,
    onToggleReduceEffects: (Boolean) -> Unit,
    enterKeySends: Boolean,
    onToggleEnterKeySends: (Boolean) -> Unit,
    typingIndicatorEnabled: Boolean,
    onToggleTypingIndicator: (Boolean) -> Unit,
    hasPhoneNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onOpenNotifications: (() -> Unit)?,
    unreadNotificationsCount: Long,
    onOpenSavedMessages: (() -> Unit)?,
    onSaveProfile: (String, String, String, String, Boolean, Boolean) -> Unit,
    onUpdatePrivacy: (Boolean, Boolean) -> Unit,
    strictContactPrivacy: Boolean,
    onToggleStrictContactPrivacy: (Boolean) -> Unit,
    allowStrangerCalls: Boolean,
    onToggleAllowStrangerCalls: (Boolean) -> Unit,
    linkPreviewsEnabled: Boolean,
    onToggleLinkPreviews: (Boolean) -> Unit,
    tiltProtectionEnabled: Boolean,
    tiltProtectionSensitivity: TiltSensitivity,
    tiltBaselineVector: GravityVector?,
    appLockEnabled: Boolean,
    onToggleAppLock: (Boolean) -> Unit,
    appLockTimeout: AppLockTimeout,
    onSelectAppLockTimeout: (AppLockTimeout) -> Unit,
    blockedUserIds: Set<String>,
    allPeople: List<UserProfile>,
    onUnblockUser: (String) -> Unit,
    onSignOut: () -> Unit
) {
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
    val scope = rememberCoroutineScope()
    val haptics = rememberIosHaptics()
    val clipboardManager = LocalClipboardManager.current
    val tokens = LocalGlassTokens.current

    var showBlockedDialog by remember { mutableStateOf(false) }
    var showClearCacheDialog by remember { mutableStateOf(false) }
    var showAppLockTimeoutDialog by remember { mutableStateOf(false) }
    var isClearingCache by remember { mutableStateOf(false) }
    var cacheBytes by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(context) {
        cacheBytes = AppCacheHelper.calculateCacheBytes(context)
    }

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

    val themeOptions = remember {
        listOf(
            SegmentedOption("system", "System", "settings_theme_system"),
            SegmentedOption("light", "Light", "settings_theme_light"),
            SegmentedOption("dark", "Dark", "settings_theme_dark"),
            SegmentedOption("oled", "OLED", "settings_theme_oled")
        )
    }
    val fontSizeOptions = remember {
        listOf(
            SegmentedOption(UniversPreferencesState.FONT_SIZE_SMALL, "Small", "settings_text_size_small"),
            SegmentedOption(UniversPreferencesState.FONT_SIZE_DEFAULT, "Default", "settings_text_size_default"),
            SegmentedOption(UniversPreferencesState.FONT_SIZE_LARGE, "Large", "settings_text_size_large")
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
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
                            end = 10.dp,
                            top = 12.dp,
                            bottom = 10.dp
                        ),
                    verticalAlignment = Alignment.Bottom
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
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 32.sp,
                            lineHeight = 36.sp,
                            letterSpacing = (-0.8).sp
                        ),
                        color = tokens.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    val topBarIconWell = if (tokens.isOled) {
                        Color(0xFF161616)
                    } else if (tokens.isDark) {
                        Color(0xFF262626)
                    } else {
                        Color(0xFFF2F2F2)
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptics.lightTap()
                                onOpenMyQr()
                            }
                            .testTag("settings_qr_button")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(topBarIconWell)
                                .border(1.dp, tokens.borderArchitectural, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.QrCode2,
                                contentDescription = "My QR code",
                                tint = tokens.textPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    TextButton(
                        onClick = {
                            haptics.lightTap()
                            onOpenEditProfile()
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("toggle_edit_profile_button")
                    ) {
                        Text(
                            text = "Edit",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = tokens.textPrimary
                        )
                    }
                }
                HorizontalDivider(
                    thickness = 1.dp,
                    color = tokens.borderArchitectural
                )
            }
        }
    ) { innerPadding ->
        val cardSurface = if (tokens.isOled) {
            Color(0xFF0A0A0A)
        } else if (tokens.isDark) {
            tokens.surfaceElevated
        } else {
            Color(0xFFFFFFFF)
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(scrollState)
                .padding(top = 16.dp, bottom = 114.dp)
        ) {
            // Architectural Monochrome Profile Hero Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(cardSurface)
                    .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(20.dp))
                    .clickable {
                        haptics.lightTap()
                        onOpenEditProfile()
                    }
                    .padding(horizontal = 16.dp, vertical = 16.dp)
                    .testTag("settings_profile_card"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    name = displayName.ifBlank { userProfile?.displayName ?: "You" },
                    photoUrl = mainAvatarUri,
                    size = 64.dp,
                    showPresence = false,
                    isOnline = isOnline,
                    showGlassRing = false
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName.ifBlank { "Member" },
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            lineHeight = 26.sp,
                            letterSpacing = (-0.4).sp
                        ),
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (handle.isNotBlank()) {
                        Text(
                            text = "@$handle",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!summaryStatus.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = summaryStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (summaryBio.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(3.dp))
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

            // Appearance & Feel
            SettingsSectionLabel("Appearance & Feel")

            SettingsCardGroup {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.DarkMode,
                                contentDescription = null,
                                tint = tokens.textSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(
                                text = "Appearance",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = tokens.textPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        IosSegmentedControl(
                            options = themeOptions,
                            selectedValue = themeMode,
                            onSelect = onSelectThemeMode
                        )
                        if (themeMode == "oled") {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Pure #000000 pitch-black backgrounds with crisp high-contrast white text.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Accent color",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = tokens.textPrimary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        AccentColorPickerRow(
                            selectedKey = selectedAccentKey,
                            isDark = tokens.isDark,
                            onSelect = { key ->
                                haptics.selectionTick()
                                onSelectAccentTheme(key)
                            }
                        )
                    }

                    SettingsRowDivider()

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.TextFields,
                                contentDescription = null,
                                tint = tokens.textSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(
                                text = "Text size",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = tokens.textPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        TextSizePreviewBubbles()
                        Spacer(modifier = Modifier.height(10.dp))
                        IosSegmentedControl(
                            options = fontSizeOptions,
                            selectedValue = fontSizeMode,
                            onSelect = onSelectFontSizeMode
                        )
                    }

                    SettingsRowDivider()

                    SettingsSwitchRow(
                        icon = Icons.Outlined.Vibration,
                        title = "Haptic feedback",
                        subtitle = "Subtle tactile taps across buttons, switches and tabs",
                        checked = hapticsEnabled,
                        onCheckedChange = onToggleHaptics,
                        modifier = Modifier.testTag("settings_haptics_switch")
                    )

                    SettingsRowDivider()

                    SettingsSwitchRow(
                        icon = Icons.Outlined.Animation,
                        title = "Reduce motion",
                        subtitle = "Use gentle fades instead of sliding transitions",
                        checked = reduceMotionEnabled,
                        onCheckedChange = onToggleReduceMotion,
                        modifier = Modifier.testTag("settings_reduce_motion_switch")
                    )

                    SettingsRowDivider()

                    SettingsSwitchRow(
                        icon = Icons.Outlined.BlurOff,
                        title = "Reduce effects",
                        subtitle = "Turn off translucency blur on floating bars",
                        checked = reduceEffectsEnabled,
                        onCheckedChange = onToggleReduceEffects,
                        modifier = Modifier.testTag("settings_reduce_effects_switch")
                    )
                }
            }

            // Chats
            SettingsSectionLabel("Chats")

            SettingsCardGroup {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (onOpenSavedMessages != null) {
                        SettingsNavigationRow(
                            icon = Icons.Outlined.BookmarkBorder,
                            title = "Saved messages",
                            subtitle = "Private cloud notes and quick drafts",
                            onClick = {
                                haptics.lightTap()
                                onOpenSavedMessages()
                            },
                            modifier = Modifier.testTag("settings_saved_messages_row")
                        )
                        SettingsRowDivider()
                    }

                    SettingsNavigationRow(
                        icon = Icons.Outlined.StarOutline,
                        title = "Starred messages",
                        subtitle = "Bookmarked messages across all chats",
                        onClick = {
                            haptics.lightTap()
                            onOpenStarredMessages()
                        },
                        modifier = Modifier.testTag("settings_starred_messages_row")
                    )
                    SettingsRowDivider()

                    SettingsSwitchRow(
                        icon = Icons.AutoMirrored.Outlined.KeyboardReturn,
                        title = "Enter key sends",
                        subtitle = "Press Enter on the keyboard to send immediately",
                        checked = enterKeySends,
                        onCheckedChange = onToggleEnterKeySends,
                        modifier = Modifier.testTag("settings_enter_key_sends_switch")
                    )

                    SettingsRowDivider()

                    SettingsSwitchRow(
                        icon = Icons.Outlined.Textsms,
                        title = "Typing indicator",
                        subtitle = "Show when you are typing in conversations",
                        checked = typingIndicatorEnabled,
                        onCheckedChange = onToggleTypingIndicator,
                        modifier = Modifier.testTag("settings_typing_indicator_switch")
                    )
                }
            }

            // Notifications
            SettingsSectionLabel("Notifications")

            SettingsCardGroup {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (onOpenNotifications != null) {
                        SettingsNavigationRow(
                            icon = Icons.Outlined.Notifications,
                            title = "Notifications & sounds",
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

            // Privacy & Contacts
            SettingsSectionLabel("Privacy & Contacts")

            SettingsCardGroup {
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
                        subtitle = "Show when you are active on Bubble Chat",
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

                    val tiltAvailable = remember(context) { TiltSensorMonitor(context).isAvailable }
                    val tiltTrailing = when {
                        !tiltAvailable -> "Unavailable"
                        tiltProtectionEnabled && tiltBaselineVector == null -> "Calibrate"
                        tiltProtectionEnabled -> "${tiltProtectionSensitivity.label} (${tiltProtectionSensitivity.thresholdDegrees.roundToInt()}°)"
                        else -> "Off"
                    }
                    SettingsNavigationRow(
                        icon = Icons.Outlined.ScreenLockRotation,
                        title = stringResource(R.string.tilt_protection_title),
                        subtitle = if (tiltAvailable) {
                            "Hide content when tilted away (does not block screenshots)"
                        } else {
                            "No gravity or accelerometer sensor on this device"
                        },
                        trailingValue = tiltTrailing,
                        onClick = {
                            haptics.lightTap()
                            onOpenTiltProtection()
                        },
                        modifier = Modifier.testTag("settings_tilt_protection_row")
                    )

                    SettingsRowDivider()

                    SettingsSwitchRow(
                        icon = Icons.Outlined.Lock,
                        title = "App lock",
                        subtitle = if (appLockEnabled) {
                            "Require fingerprint, face, or screen lock to open"
                        } else {
                            "Lock Bubble Chat when you leave the app"
                        },
                        checked = appLockEnabled,
                        onCheckedChange = { wantEnabled ->
                            if (!wantEnabled) {
                                onToggleAppLock(false)
                            } else {
                                DeviceLockAuthenticator.authenticate(
                                    context = context,
                                    title = "Enable App lock",
                                    subtitle = "Confirm your device screen lock"
                                ) { result ->
                                    when (result) {
                                        DeviceLockAuthResult.Success -> onToggleAppLock(true)
                                        DeviceLockAuthResult.UnavailableNoLockScreen -> {
                                            Toast.makeText(
                                                context,
                                                "Set up a screen lock in device Settings first.",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                        DeviceLockAuthResult.Cancelled -> Unit
                                        is DeviceLockAuthResult.Error -> {
                                            Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            }
                        },
                        modifier = Modifier.testTag("settings_app_lock_switch")
                    )

                    if (appLockEnabled) {
                        SettingsRowDivider()
                        SettingsNavigationRow(
                            icon = Icons.Outlined.Timer,
                            title = "Auto-lock timer",
                            subtitle = "Relock after leaving Bubble Chat",
                            trailingValue = appLockTimeout.label,
                            onClick = {
                                haptics.lightTap()
                                showAppLockTimeoutDialog = true
                            },
                            modifier = Modifier.testTag("settings_app_lock_timeout_row")
                        )
                    }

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

            if (showAppLockTimeoutDialog) {
                AlertDialog(
                    onDismissRequest = { showAppLockTimeoutDialog = false },
                    containerColor = cardSurface,
                    titleContentColor = tokens.textPrimary,
                    textContentColor = tokens.textSecondary,
                    shape = RoundedCornerShape(22.dp),
                    title = {
                        Text(
                            "Auto-lock timer",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppLockTimeout.entries.forEach { option ->
                                val selected = option == appLockTimeout
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (selected) tokens.accentBlue.copy(alpha = 0.12f)
                                            else Color.Transparent
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (selected) tokens.accentBlue else tokens.borderArchitectural,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            haptics.selectionTick()
                                            onSelectAppLockTimeout(option)
                                            showAppLockTimeoutDialog = false
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = tokens.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (selected) {
                                        Text(
                                            text = "Active",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.textPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = { showAppLockTimeoutDialog = false },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Close", color = tokens.textPrimary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                )
            }

            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Phone numbers are anonymized with SHA-256 hashes on-device. Bubble Chat never shares your phone number or lists your profile to strangers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
            }

            // Storage
            SettingsSectionLabel("Storage")

            SettingsCardGroup {
                val formattedCache = when {
                    isClearingCache -> "Clearing…"
                    cacheBytes == null -> "Calculating…"
                    else -> AppCacheHelper.formatBytes(cacheBytes ?: 0L)
                }
                SettingsNavigationRow(
                    icon = Icons.Outlined.DeleteSweep,
                    title = "Clear cache",
                    subtitle = "Images and temporary voice files on this device",
                    trailingValue = formattedCache,
                    showChevron = false,
                    onClick = {
                        if (!isClearingCache) {
                            haptics.lightTap()
                            val bytes = cacheBytes ?: 0L
                            if (bytes <= 0L) {
                                Toast.makeText(context, "Cache is already clean", Toast.LENGTH_SHORT).show()
                            } else {
                                showClearCacheDialog = true
                            }
                        }
                    },
                    modifier = Modifier.testTag("settings_clear_cache_row")
                )
            }

            // Account
            SettingsSectionLabel("Account")

            SettingsCardGroup {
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
                            onOpenMyQr()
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

                    val logoutWell = if (tokens.isOled) {
                        Color(0xFF161616)
                    } else if (tokens.isDark) {
                        Color(0xFF262626)
                    } else {
                        Color(0xFFF2F2F2)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 58.dp)
                            .clickable {
                                haptics.impactMedium()
                                onSignOut()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("sign_out_button"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(logoutWell)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                tint = tokens.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = "Log out",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = tokens.textPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Bubble Chat v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary.copy(alpha = 0.72f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
    }

    if (showClearCacheDialog) {
        val sizeLabel = AppCacheHelper.formatBytes(cacheBytes ?: 0L)
        val dialogSurface = if (tokens.isOled) {
            Color(0xFF0A0A0A)
        } else if (tokens.isDark) {
            tokens.surfaceElevated
        } else {
            Color(0xFFFFFFFF)
        }
        AlertDialog(
            onDismissRequest = { showClearCacheDialog = false },
            containerColor = dialogSurface,
            titleContentColor = tokens.textPrimary,
            textContentColor = tokens.textSecondary,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    "Clear local cache?",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                )
            },
            text = {
                Text("This will free $sizeLabel of cached photos and temporary voice files. Your chats and media stay safely stored.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearCacheDialog = false
                        isClearingCache = true
                        scope.launch {
                            val remaining = AppCacheHelper.clearCache(context)
                            cacheBytes = remaining
                            isClearingCache = false
                            haptics.success()
                            Toast.makeText(context, "Cleared $sizeLabel", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("confirm_clear_cache_button")
                ) {
                    Text("Clear", fontWeight = FontWeight.Bold, color = tokens.textPrimary)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearCacheDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Cancel", color = tokens.textSecondary)
                }
            }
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
