package com.example.ui.profile

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AvatarDraftItem
import com.example.data.model.EditProfileDraft
import com.example.data.model.PrivateUser
import com.example.data.model.StatusDurationPreset
import com.example.data.model.UserAvatarDoc
import com.example.ui.theme.InstrumentSerifFontFamily
import com.example.data.model.UserProfile
import com.example.data.model.UsernameAvailabilityState
import com.example.data.model.UsernameCheckUiState
import com.example.data.model.toMillisSafe
import com.example.ui.components.GlassSurface
import com.example.ui.components.Motion
import com.example.ui.components.UserAvatar
import com.example.ui.components.rememberIosHaptics
import com.example.ui.components.rememberMotionHaptics
import com.example.ui.components.useReduceMotion
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.LocalIsTelegramDark
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private enum class ActiveEditorSheet {
    NONE,
    NAME,
    USERNAME,
    BIO,
    STATUS,
    BIRTHDAY,
    LINKS,
    COLOR
}

private fun buildInitialDraft(
    userProfile: UserProfile?,
    privateUser: PrivateUser?,
    userAvatars: List<UserAvatarDoc>,
    nowMillis: Long = System.currentTimeMillis()
): EditProfileDraft {
    val bioVisible = privateUser?.bioVisible ?: true
    val statusVisible = privateUser?.statusVisible ?: true
    val birthdayVisible = privateUser?.birthdayVisible ?: true
    val linksVisible = privateUser?.linksVisible ?: true

    val effectiveBio = if (bioVisible) {
        userProfile?.bio.orEmpty()
    } else {
        privateUser?.hiddenBio.orEmpty()
    }

    val rawStatusEmoji: String
    val rawStatusText: String
    val rawStatusExpiry = if (statusVisible) userProfile?.statusExpiresAt else privateUser?.hiddenStatus?.expiresAt
    val isStatusStillActive = rawStatusExpiry == null || rawStatusExpiry.toMillisSafe() > nowMillis
    if (statusVisible) {
        rawStatusEmoji = if (isStatusStillActive) userProfile?.statusEmoji.orEmpty() else ""
        rawStatusText = if (isStatusStillActive) userProfile?.statusText.orEmpty() else ""
    } else {
        rawStatusEmoji = if (isStatusStillActive) privateUser?.hiddenStatus?.emoji.orEmpty() else ""
        rawStatusText = if (isStatusStillActive) privateUser?.hiddenStatus?.text.orEmpty() else ""
    }

    val effectiveBirthday = if (birthdayVisible) {
        userProfile?.birthday
    } else {
        privateUser?.hiddenBirthday
    }

    val effectiveLinks = if (linksVisible) {
        userProfile?.links.orEmpty()
    } else {
        privateUser?.hiddenLinks.orEmpty()
    }

    val avatarDrafts = userAvatars
        .sortedBy { it.orderIndex ?: Int.MAX_VALUE }
        .take(3)
        .mapNotNull { doc ->
            val data = doc.dataUri?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            AvatarDraftItem(slotId = doc.id, dataUri = data, createdAt = doc.createdAt)
        }

    return EditProfileDraft(
        displayName = userProfile?.displayName.orEmpty(),
        handle = userProfile?.handle.orEmpty(),
        bio = effectiveBio.take(140),
        bioVisible = bioVisible,
        statusEmoji = rawStatusEmoji.take(16),
        statusText = rawStatusText.take(60),
        statusDuration = if (rawStatusExpiry == null) StatusDurationPreset.NEVER else StatusDurationPreset.FOUR_HOURS,
        existingStatusExpiresAt = if (isStatusStillActive) rawStatusExpiry else null,
        statusExpiresChanged = false,
        statusVisible = statusVisible,
        birthday = effectiveBirthday,
        birthdayVisible = birthdayVisible,
        links = effectiveLinks.take(3),
        linksVisible = linksVisible,
        profileColor = ProfileColorPalette.resolve(userProfile?.profileColor).id,
        avatars = avatarDrafts,
        photosModified = false,
        isDiscoverable = userProfile?.isDiscoverable ?: true
    )
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun EditProfileScreen(
    userProfile: UserProfile?,
    privateUser: PrivateUser?,
    userAvatars: List<UserAvatarDoc>,
    isBusy: Boolean,
    usernameCheckState: UsernameCheckUiState,
    usernameCooldownDays: Int,
    onRefreshCooldown: () -> Unit,
    onUsernameChange: (String) -> Unit,
    onSaveProfile: (
        draft: EditProfileDraft,
        onComplete: (success: Boolean, errorMessage: String?, queuedOffline: Boolean) -> Unit
    ) -> Unit,
    onOpenPreview: () -> Unit,
    onOpenQr: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberIosHaptics()
    val motionHaptics = rememberMotionHaptics()
    val reduceMotion = useReduceMotion()
    val tokens = LocalGlassTokens.current
    val isDark = LocalIsTelegramDark.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val readOnlyPhone = remember {
        runCatching { Firebase.auth.currentUser?.phoneNumber.orEmpty() }.getOrDefault("")
    }

    LaunchedEffect(userProfile?.handle) {
        onRefreshCooldown()
    }

    val baselineKey = remember(userProfile, privateUser, userAvatars) {
        Triple(userProfile, privateUser, userAvatars)
    }
    var initialDraft by remember { mutableStateOf(buildInitialDraft(userProfile, privateUser, userAvatars)) }
    var draft by remember { mutableStateOf(initialDraft) }
    val isDirty by remember {
        derivedStateOf { draft != initialDraft }
    }

    // Re-sync cleanly only when user hasn't started editing
    LaunchedEffect(baselineKey) {
        val refreshed = buildInitialDraft(userProfile, privateUser, userAvatars)
        if (!isDirty) {
            initialDraft = refreshed
            draft = refreshed
        }
    }

    var activeSheet by remember { mutableStateOf(ActiveEditorSheet.NONE) }
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var viewerStartIndex by remember { mutableStateOf<Int?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }

    val handleBackNavigation = {
        if (viewerStartIndex != null) {
            viewerStartIndex = null
        } else if (isDirty) {
            showDiscardDialog = true
        } else {
            onBack()
        }
    }
    BackHandler(enabled = true, onBack = handleBackNavigation)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingCropUri = uri
        }
    }

    val scrollState = rememberScrollState()
    val pullExpandPx = remember { Animatable(0f) }
    val maxPullPx = with(density) { 56.dp.toPx() }
    val collapseThresholdPx = with(density) { 110.dp.toPx() }
    val collapseFraction by remember {
        derivedStateOf {
            (scrollState.value.toFloat() / collapseThresholdPx).coerceIn(0f, 1f)
        }
    }
    val pullFraction by remember {
        derivedStateOf { (pullExpandPx.value / maxPullPx).coerceIn(0f, 1f) }
    }

    val headerTint by animateColorAsState(
        targetValue = ProfileColorPalette.headerColor(draft.profileColor, isDark),
        animationSpec = tween(durationMillis = 200),
        label = "edit_profile_header_color"
    )

    val viewerPhotos = remember(draft.avatars, userProfile?.photoUrl, draft.photosModified) {
        if (draft.avatars.isNotEmpty()) {
            draft.avatars.map { it.dataUri }
        } else if (!draft.photosModified && !userProfile?.photoUrl.isNullOrBlank()) {
            listOf(userProfile?.photoUrl.orEmpty())
        } else {
            emptyList()
        }
    }

    if (userProfile == null) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { inner ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .statusBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Loading profile…", color = tokens.textSecondary)
                }
            }
        }
        return
    }

    SharedTransitionLayout {
        Box(modifier = modifier.fillMaxSize()) {
            androidx.compose.animation.AnimatedVisibility(
                visible = viewerStartIndex == null,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(160))
            ) {
                val mainAnimatedScope = this
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    topBar = {
                    val headerHeightDp = (176f - 114f * collapseFraction + 48f * pullFraction * (1f - collapseFraction)).dp
                    val avatarSizeDp = (88f - 54f * collapseFraction + 28f * pullFraction * (1f - collapseFraction)).dp

                    Surface(
                        color = tokens.canvasBase,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .height(headerHeightDp)
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        haptics.lightTap()
                                        handleBackNavigation()
                                    },
                                    modifier = Modifier.testTag("edit_profile_back")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = tokens.textPrimary
                                    )
                                }

                                if (collapseFraction > 0.45f) {
                                    Box(modifier = Modifier.padding(end = 10.dp)) {
                                        UserAvatar(
                                            name = draft.displayName.ifBlank { "You" },
                                            photoUrl = viewerPhotos.firstOrNull(),
                                            size = 34.dp,
                                            showPresence = false
                                        )
                                    }
                                }

                                Text(
                                    text = "Edit profile",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = InstrumentSerifFontFamily
                                    ),
                                    fontWeight = FontWeight.Normal,
                                    color = tokens.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )

                                IconButton(
                                    onClick = {
                                        haptics.lightTap()
                                        onOpenQr()
                                    },
                                    modifier = Modifier.testTag("edit_profile_top_qr")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.QrCode2,
                                        contentDescription = "My QR and link",
                                        tint = tokens.textPrimary
                                    )
                                }

                                androidx.compose.animation.AnimatedVisibility(
                                    visible = isDirty,
                                    enter = fadeIn(Motion.fadeTween()),
                                    exit = fadeOut(Motion.fadeTween())
                                ) {
                                    val canSave = !isBusy &&
                                        draft.displayName.trim().length in 1..60 &&
                                        (draft.handle == userProfile.handle.orEmpty() ||
                                            usernameCheckState.state == UsernameAvailabilityState.AVAILABLE ||
                                            usernameCheckState.state == UsernameAvailabilityState.CURRENT_OWNED ||
                                            usernameCheckState.state == UsernameAvailabilityState.IDLE)
                                    IconButton(
                                        enabled = canSave,
                                        onClick = {
                                            motionHaptics.tick()
                                            saveError = null
                                            onSaveProfile(draft) { success, errorMsg, _ ->
                                                if (success) {
                                                    initialDraft = draft
                                                } else {
                                                    saveError = errorMsg ?: "Failed to save profile"
                                                }
                                            }
                                        },
                                        modifier = Modifier.testTag("edit_profile_save_button")
                                    ) {
                                        if (isBusy) {
                                            CircularProgressIndicator(
                                                strokeWidth = 2.dp,
                                                color = tokens.accentBlue,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Save profile changes",
                                                tint = tokens.accentBlue
                                            )
                                        }
                                    }
                                }
                            }

                            if (collapseFraction < 0.72f) {
                                val expandedAlpha = (1f - collapseFraction / 0.72f).coerceIn(0f, 1f)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                        .alpha(expandedAlpha),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val avatarRingBrush = remember(tokens.accentBlue, tokens.borderMid) {
                                        Brush.sweepGradient(
                                            listOf(
                                                tokens.accentBlue.copy(alpha = 0.9f),
                                                tokens.borderMid,
                                                tokens.accentBlue.copy(alpha = 0.9f)
                                            )
                                        )
                                    }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(avatarSizeDp + 6.dp)
                                            .border(2.dp, avatarRingBrush, CircleShape)
                                            .padding(3.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                if (viewerPhotos.isNotEmpty()) {
                                                    viewerStartIndex = 0
                                                } else if (draft.avatars.size < 3) {
                                                    photoPickerLauncher.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                    )
                                                }
                                            }
                                            .testTag("edit_header_main_avatar")
                                    ) {
                                        UserAvatar(
                                            name = draft.displayName.ifBlank { "You" },
                                            photoUrl = viewerPhotos.firstOrNull(),
                                            size = avatarSizeDp,
                                            showPresence = false,
                                            showGlassRing = false
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = draft.displayName.ifBlank { "Your Name" },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = tokens.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (draft.handle.isNotBlank()) {
                                            Text(
                                                text = "@${draft.handle}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = tokens.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        val activeStatus = listOf(draft.statusEmoji, draft.statusText)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" ")
                                        if (activeStatus.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = if (draft.statusVisible) activeStatus else "$activeStatus (Hidden)",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = tokens.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.weight(1f, fill = false))
                            HorizontalDivider(thickness = 0.5.dp, color = tokens.borderMid)
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .pointerInput(scrollState.value) {
                            detectVerticalDragGestures(
                                onVerticalDrag = { _, dragAmount ->
                                    if (scrollState.value == 0 && dragAmount > 0f) {
                                        scope.launch {
                                            val next = (pullExpandPx.value + dragAmount * 0.55f).coerceIn(0f, maxPullPx)
                                            pullExpandPx.snapTo(next)
                                        }
                                    }
                                },
                                onDragEnd = {
                                    scope.launch {
                                        pullExpandPx.animateTo(0f, tween(durationMillis = 180))
                                    }
                                },
                                onDragCancel = {
                                    scope.launch {
                                        pullExpandPx.animateTo(0f, tween(durationMillis = 180))
                                    }
                                }
                            )
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .navigationBarsPadding()
                            .padding(
                                start = 14.dp,
                                end = 14.dp,
                                top = 12.dp,
                                bottom = if (isDirty) 96.dp else 28.dp
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 600.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            saveError?.let { err ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("edit_profile_error_banner")
                                ) {
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }

                            // 3-Photo Manager Card
                            GlassSurface(
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Profile photos (${draft.avatars.size}/3)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = tokens.textPrimary
                                        )
                                        Text(
                                            text = "First is main",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.textSecondary
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        draft.avatars.forEachIndexed { index, avatarItem ->
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Box(
                                                        modifier = Modifier
                                                            .sharedElement(
                                                                state = rememberSharedContentState(key = "edit_avatar_$index"),
                                                                animatedVisibilityScope = mainAnimatedScope,
                                                                boundsTransform = { _, _ -> tween(200) }
                                                            )
                                                            .size(72.dp)
                                                            .clip(CircleShape)
                                                            .border(
                                                                width = if (index == 0) 2.5.dp else 1.dp,
                                                                color = if (index == 0) headerTint else tokens.borderMid,
                                                                shape = CircleShape
                                                            )
                                                            .clickable { viewerStartIndex = index }
                                                            .testTag("edit_photo_slot_$index")
                                                    ) {
                                                        UserAvatar(
                                                            name = draft.displayName.ifBlank { "You" },
                                                            photoUrl = avatarItem.dataUri,
                                                            size = 72.dp
                                                        )
                                                    }
                                                }
                                                if (index == 0) {
                                                    Text(
                                                        text = "Main",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = headerTint
                                                    )
                                                } else {
                                                    Spacer(modifier = Modifier.height(16.dp))
                                                }

                                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    if (index > 0) {
                                                        IconButton(
                                                            onClick = {
                                                                val updated = draft.avatars.toMutableList()
                                                                val picked = updated.removeAt(index)
                                                                updated.add(index - 1, picked)
                                                                draft = draft.copy(avatars = updated, photosModified = true)
                                                            },
                                                            modifier = Modifier.testTag("photo_move_left_$index")
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                                                contentDescription = "Move photo left",
                                                                tint = tokens.textPrimary
                                                            )
                                                        }
                                                    }
                                                    if (index < draft.avatars.lastIndex) {
                                                        IconButton(
                                                            onClick = {
                                                                val updated = draft.avatars.toMutableList()
                                                                val picked = updated.removeAt(index)
                                                                updated.add(index + 1, picked)
                                                                draft = draft.copy(avatars = updated, photosModified = true)
                                                            },
                                                            modifier = Modifier.testTag("photo_move_right_$index")
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                                contentDescription = "Move photo right",
                                                                tint = tokens.textPrimary
                                                            )
                                                        }
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            val updated = draft.avatars.toMutableList().apply { removeAt(index) }
                                                            draft = draft.copy(avatars = updated, photosModified = true)
                                                        },
                                                        modifier = Modifier.testTag("photo_delete_$index")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Close,
                                                            contentDescription = "Remove photo ${index + 1}",
                                                            tint = tokens.errorRed
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        if (draft.avatars.size < 3) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(72.dp)
                                                        .clip(CircleShape)
                                                        .background(tokens.accentBlue.copy(alpha = 0.14f))
                                                        .border(1.dp, tokens.accentBlue.copy(alpha = 0.45f), CircleShape)
                                                        .clickable {
                                                            haptics.lightTap()
                                                            photoPickerLauncher.launch(
                                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                            )
                                                        }
                                                        .testTag("edit_add_photo_button"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.AddAPhoto,
                                                        contentDescription = "Add profile photo",
                                                        tint = tokens.accentBlue
                                                    )
                                                }
                                                Text(
                                                    text = "Add",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = tokens.accentBlue
                                                )
                                                Spacer(modifier = Modifier.height(48.dp))
                                            }
                                        }
                                    }
                                }
                            }

                            // Inline 8-Color Profile Accent Picker
                            GlassSurface(
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = "Profile color",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tokens.textPrimary
                                    )
                                    val paletteSlice = remember { ProfileColorPalette.options.take(8) }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        paletteSlice.forEach { spec ->
                                            val isSelected = draft.profileColor.equals(spec.id, ignoreCase = true)
                                            val swatchColor = if (isDark) spec.headerDark else spec.headerLight
                                            val checkScale = remember(spec.id) { Animatable(if (isSelected) 1f else 0f) }
                                            LaunchedEffect(isSelected, reduceMotion) {
                                                if (isSelected) {
                                                    if (reduceMotion) checkScale.snapTo(1f)
                                                    else {
                                                        checkScale.snapTo(0.3f)
                                                        checkScale.animateTo(1f, Motion.Pop)
                                                    }
                                                } else {
                                                    checkScale.snapTo(0f)
                                                }
                                            }
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(swatchColor)
                                                    .border(
                                                        width = if (isSelected) 2.dp else 1.dp,
                                                        color = if (isSelected) Color.White else Color.Black.copy(alpha = 0.12f),
                                                        shape = CircleShape
                                                    )
                                                    .clickable {
                                                        motionHaptics.tick()
                                                        draft = draft.copy(profileColor = spec.id)
                                                    }
                                                    .testTag("profile_color_swatch_${spec.id}")
                                            ) {
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = "${spec.label} selected",
                                                        tint = Color.White,
                                                        modifier = Modifier
                                                            .size(18.dp)
                                                            .graphicsLayer {
                                                                val s = checkScale.value
                                                                scaleX = s
                                                                scaleY = s
                                                            }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Inline Profile Fields (Name, Username, About, Phone)
                            GlassSurface(
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    OutlinedTextField(
                                        value = draft.displayName,
                                        onValueChange = { next ->
                                            if (next.length <= 60) {
                                                draft = draft.copy(displayName = next)
                                            }
                                        },
                                        label = { Text("Name") },
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = headerTint,
                                            focusedLabelColor = headerTint
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("edit_inline_name")
                                    )

                                    val isHandleUnchanged = draft.handle.equals(userProfile.handle.orEmpty(), ignoreCase = true)
                                    val canEditHandle = usernameCooldownDays <= 0
                                    val isCheckingHandle = !isHandleUnchanged && usernameCheckState.state == UsernameAvailabilityState.CHECKING
                                    val isHandleAvailable = !isHandleUnchanged &&
                                        (usernameCheckState.state == UsernameAvailabilityState.AVAILABLE ||
                                            usernameCheckState.state == UsernameAvailabilityState.CURRENT_OWNED)
                                    val isHandleTaken = !isHandleUnchanged &&
                                        (usernameCheckState.state == UsernameAvailabilityState.TAKEN ||
                                            usernameCheckState.state == UsernameAvailabilityState.INVALID)

                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        OutlinedTextField(
                                            value = draft.handle,
                                            onValueChange = { raw ->
                                                if (canEditHandle) {
                                                    val clean = raw.lowercase().replace("@", "").take(20)
                                                    draft = draft.copy(handle = clean)
                                                    onUsernameChange(clean)
                                                }
                                            },
                                            label = { Text("Username") },
                                            prefix = { Text("@") },
                                            singleLine = true,
                                            enabled = canEditHandle,
                                            isError = isHandleTaken,
                                            trailingIcon = {
                                                when {
                                                    isCheckingHandle -> CircularProgressIndicator(
                                                        strokeWidth = 2.dp,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    isHandleAvailable -> Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = "Available",
                                                        tint = Color(0xFF34C759)
                                                    )
                                                    isHandleTaken -> Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Unavailable",
                                                        tint = tokens.errorRed
                                                    )
                                                }
                                            },
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = headerTint,
                                                focusedLabelColor = headerTint
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("edit_inline_username")
                                        )
                                        when {
                                            !canEditHandle -> Text(
                                                text = "Username can be changed in $usernameCooldownDays day(s).",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tokens.textSecondary
                                            )
                                            isHandleAvailable && draft.handle.isNotBlank() -> Text(
                                                text = "@${draft.handle} is yours.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF34C759)
                                            )
                                            usernameCheckState.state == UsernameAvailabilityState.TAKEN && !isHandleUnchanged -> Text(
                                                text = "Already taken",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tokens.errorRed
                                            )
                                            usernameCheckState.state == UsernameAvailabilityState.INVALID && !isHandleUnchanged -> Text(
                                                text = usernameCheckState.message ?: "Invalid username",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tokens.errorRed
                                            )
                                        }
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        OutlinedTextField(
                                            value = draft.bio,
                                            onValueChange = { next ->
                                                if (next.length <= 140) {
                                                    draft = draft.copy(bio = next)
                                                }
                                            },
                                            label = { Text("About") },
                                            minLines = 2,
                                            maxLines = 4,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = headerTint,
                                                focusedLabelColor = headerTint
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("edit_inline_about")
                                        )
                                        Text(
                                            text = "${draft.bio.length}/140",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.textSecondary,
                                            modifier = Modifier.align(Alignment.End)
                                        )
                                    }

                                    if (readOnlyPhone.isNotBlank()) {
                                        OutlinedTextField(
                                            value = readOnlyPhone,
                                            onValueChange = {},
                                            label = { Text("Phone") },
                                            readOnly = true,
                                            enabled = false,
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("edit_inline_phone")
                                        )
                                    }
                                }
                            }

                            // Additional Fields & Visibility
                            GlassSurface(
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(vertical = 4.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    EditProfileFieldRow(
                                        icon = Icons.Outlined.Info,
                                        title = "Bio visibility",
                                        value = "Who can see your About",
                                        visibilityLabel = if (draft.bioVisible) "Everyone" else "Nobody",
                                        onClick = { activeSheet = ActiveEditorSheet.BIO },
                                        modifier = Modifier.testTag("edit_row_bio")
                                    )
                                    RowDivider(tokens.borderMid)

                                    val statusSummary = listOf(draft.statusEmoji, draft.statusText)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" ")
                                        .ifBlank { "Set a status" }
                                    EditProfileFieldRow(
                                        icon = Icons.Outlined.Mood,
                                        title = "Status",
                                        value = statusSummary,
                                        secondaryNote = if (draft.statusEmoji.isNotBlank() || draft.statusText.isNotBlank()) {
                                            "Clears: ${draft.statusDuration.label}"
                                        } else null,
                                        visibilityLabel = if (draft.statusVisible) "Everyone" else "Nobody",
                                        onClick = { activeSheet = ActiveEditorSheet.STATUS },
                                        modifier = Modifier.testTag("edit_row_status")
                                    )
                                    RowDivider(tokens.borderMid)

                                    EditProfileFieldRow(
                                        icon = Icons.Outlined.Cake,
                                        title = "Birthday",
                                        value = draft.birthday?.formatDisplay() ?: "Not set",
                                        visibilityLabel = if (draft.birthdayVisible) "Everyone" else "Nobody",
                                        onClick = { activeSheet = ActiveEditorSheet.BIRTHDAY },
                                        modifier = Modifier.testTag("edit_row_birthday")
                                    )
                                    RowDivider(tokens.borderMid)

                                    val linksSummary = when (draft.links.size) {
                                        0 -> "None"
                                        1 -> draft.links.first().label.orEmpty()
                                        else -> "${draft.links.size} links"
                                    }
                                    EditProfileFieldRow(
                                        icon = Icons.Outlined.Link,
                                        title = "Links",
                                        value = linksSummary,
                                        visibilityLabel = if (draft.linksVisible) "Everyone" else "Nobody",
                                        onClick = { activeSheet = ActiveEditorSheet.LINKS },
                                        modifier = Modifier.testTag("edit_row_links")
                                    )
                                    RowDivider(tokens.borderMid)

                                    val colorSpec = ProfileColorPalette.resolve(draft.profileColor)
                                    EditProfileFieldRow(
                                        icon = Icons.Outlined.Palette,
                                        title = "Profile color",
                                        value = colorSpec.label,
                                        leadingColorDot = headerTint,
                                        visibilityLabel = null,
                                        onClick = { activeSheet = ActiveEditorSheet.COLOR },
                                        modifier = Modifier.testTag("edit_row_color")
                                    )
                                }
                            }

                            // Sharing & Public Preview Entry Points
                            GlassSurface(
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(vertical = 4.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    EditProfileFieldRow(
                                        icon = Icons.Outlined.Visibility,
                                        title = "How others see my profile",
                                        value = "Preview public view only",
                                        visibilityLabel = null,
                                        onClick = {
                                            haptics.lightTap()
                                            onOpenPreview()
                                        },
                                        modifier = Modifier.testTag("edit_open_preview")
                                    )
                                    RowDivider(tokens.borderMid)
                                    EditProfileFieldRow(
                                        icon = Icons.Outlined.QrCode2,
                                        title = "My QR and link",
                                        value = if (draft.handle.isBlank()) {
                                            "Set a username to share link"
                                        } else {
                                            "universchat://user/${draft.handle}"
                                        },
                                        visibilityLabel = null,
                                        onClick = {
                                            haptics.lightTap()
                                            onOpenQr()
                                        },
                                        modifier = Modifier.testTag("edit_open_qr")
                                    )
                                }
                            }
                        }
                    }

                }
            }
            }

            // Shared-element Avatar Viewer Overlay (in-window for smooth transition)
            androidx.compose.animation.AnimatedVisibility(
                visible = viewerStartIndex != null && viewerPhotos.isNotEmpty(),
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(160))
            ) {
                SharedAvatarViewerOverlay(
                    photos = viewerPhotos,
                    initialIndex = viewerStartIndex ?: 0,
                    sharedKeyPrefix = "edit_avatar",
                    title = draft.displayName.ifBlank { "Profile Photos" },
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this,
                    onDismiss = { viewerStartIndex = null },
                    onMakeMain = if (draft.avatars.size > 1) {
                        { idx ->
                            val updated = draft.avatars.toMutableList()
                            if (idx in updated.indices) {
                                val chosen = updated.removeAt(idx)
                                updated.add(0, chosen)
                                draft = draft.copy(avatars = updated, photosModified = true)
                            }
                        }
                    } else null,
                    onDelete = if (draft.avatars.isNotEmpty()) {
                        { idx ->
                            val updated = draft.avatars.toMutableList()
                            if (idx in updated.indices) {
                                updated.removeAt(idx)
                                draft = draft.copy(avatars = updated, photosModified = true)
                            }
                        }
                    } else null
                )
            }
        }
    }

    // Active Pickers & Cropper
    pendingCropUri?.let { uri ->
        CircularAvatarCropDialog(
            imageUri = uri,
            onDismiss = { pendingCropUri = null },
            onConfirm = { dataUri ->
                pendingCropUri = null
                val next = (draft.avatars + AvatarDraftItem(slotId = null, dataUri = dataUri)).take(3)
                draft = draft.copy(avatars = next, photosModified = true)
            }
        )
    }

    when (activeSheet) {
        ActiveEditorSheet.NONE -> Unit
        ActiveEditorSheet.NAME -> NameEditorSheet(
            initialName = draft.displayName,
            onDismiss = { activeSheet = ActiveEditorSheet.NONE },
            onApply = { updatedName ->
                draft = draft.copy(displayName = updatedName)
                activeSheet = ActiveEditorSheet.NONE
            }
        )
        ActiveEditorSheet.USERNAME -> UsernameEditorSheet(
            currentSavedHandle = userProfile.handle.orEmpty(),
            initialHandle = draft.handle,
            cooldownDaysRemaining = usernameCooldownDays,
            usernameCheckState = usernameCheckState,
            onUsernameChange = onUsernameChange,
            onDismiss = { activeSheet = ActiveEditorSheet.NONE },
            onApply = { updatedHandle ->
                draft = draft.copy(handle = updatedHandle)
                activeSheet = ActiveEditorSheet.NONE
            }
        )
        ActiveEditorSheet.BIO -> BioEditorSheet(
            initialBio = draft.bio,
            initialVisible = draft.bioVisible,
            onDismiss = { activeSheet = ActiveEditorSheet.NONE },
            onApply = { updatedBio, visible ->
                draft = draft.copy(bio = updatedBio, bioVisible = visible)
                activeSheet = ActiveEditorSheet.NONE
            }
        )
        ActiveEditorSheet.STATUS -> StatusEditorSheet(
            initialEmoji = draft.statusEmoji,
            initialText = draft.statusText,
            initialPreset = draft.statusDuration,
            initialVisible = draft.statusVisible,
            onDismiss = { activeSheet = ActiveEditorSheet.NONE },
            onApply = { emoji, text, preset, visible ->
                draft = draft.copy(
                    statusEmoji = emoji,
                    statusText = text,
                    statusDuration = preset,
                    statusExpiresChanged = true,
                    statusVisible = visible
                )
                activeSheet = ActiveEditorSheet.NONE
            }
        )
        ActiveEditorSheet.BIRTHDAY -> BirthdayEditorSheet(
            initialBirthday = draft.birthday,
            initialVisible = draft.birthdayVisible,
            onDismiss = { activeSheet = ActiveEditorSheet.NONE },
            onApply = { bday, visible ->
                draft = draft.copy(birthday = bday, birthdayVisible = visible)
                activeSheet = ActiveEditorSheet.NONE
            }
        )
        ActiveEditorSheet.LINKS -> LinksEditorSheet(
            initialLinks = draft.links,
            initialVisible = draft.linksVisible,
            onDismiss = { activeSheet = ActiveEditorSheet.NONE },
            onApply = { links, visible ->
                draft = draft.copy(links = links, linksVisible = visible)
                activeSheet = ActiveEditorSheet.NONE
            }
        )
        ActiveEditorSheet.COLOR -> ProfileColorSheet(
            selectedColorId = draft.profileColor,
            onDismiss = { activeSheet = ActiveEditorSheet.NONE },
            onSelect = { colorId ->
                draft = draft.copy(profileColor = colorId)
                activeSheet = ActiveEditorSheet.NONE
            }
        )
    }

    if (showDiscardDialog) {
        DiscardProfileChangesDialog(
            onKeepEditing = { showDiscardDialog = false },
            onDiscard = {
                showDiscardDialog = false
                onBack()
            }
        )
    }
}

@Composable
private fun RowDivider(color: Color) {
    HorizontalDivider(
        thickness = 0.55.dp,
        color = color,
        modifier = Modifier.padding(start = 52.dp, end = 16.dp)
    )
}

@Composable
private fun EditProfileFieldRow(
    icon: ImageVector,
    title: String,
    value: String,
    visibilityLabel: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryNote: String? = null,
    leadingColorDot: Color? = null
) {
    val tokens = LocalGlassTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tokens.textSecondary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = tokens.textSecondary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (leadingColorDot != null) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(leadingColorDot)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = tokens.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!secondaryNote.isNullOrBlank()) {
                Text(
                    text = secondaryNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
            }
        }
        if (!visibilityLabel.isNullOrBlank()) {
            val isHidden = visibilityLabel == "Nobody"
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isHidden) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    tokens.accentBlue.copy(alpha = 0.16f)
                }
            ) {
                Text(
                    text = visibilityLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isHidden) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        tokens.accentBlue
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = tokens.textSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}
