package com.example.ui.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.UserAvatarDoc
import com.example.data.model.UserProfile
import com.example.data.model.toMillisSafe
import com.example.ui.components.LinkUtils
import com.example.ui.components.UserAvatar
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.LocalIsTelegramDark
import com.example.ui.theme.PlusJakartaSansFontFamily
import kotlinx.coroutines.delay

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun PublicProfileScaffold(
    topBarTitle: String,
    profile: UserProfile?,
    avatars: List<UserAvatarDoc>,
    isLoading: Boolean,
    errorMessage: String?,
    onRetry: (() -> Unit)? = null,
    onBack: () -> Unit,
    subtitleOverride: String? = null,
    showPresenceBadge: Boolean = false,
    isBlocked: Boolean = false,
    topActions: @Composable () -> Unit = {},
    middleActions: @Composable ColumnScope.() -> Unit = {},
    bottomActions: @Composable ColumnScope.() -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current
    val isDark = LocalIsTelegramDark.current

    val cardSurface = if (tokens.isOled) Color(0xFF0A0A0A)
    else if (tokens.isDark) tokens.surfaceElevated
    else Color(0xFFFFFFFF)
    val iconWellColor = if (tokens.isOled) Color(0xFF161616)
    else if (tokens.isDark) Color(0xFF262626)
    else Color(0xFFF2F2F2)

    // Live tick when statusExpiresAt is set so status disappears automatically once expired
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val expiryMillis = profile?.statusExpiresAt?.toMillisSafe()
    LaunchedEffect(profile?.userId, expiryMillis) {
        nowMillis = System.currentTimeMillis()
        if (expiryMillis != null && expiryMillis > nowMillis) {
            val waitMs = (expiryMillis - nowMillis + 250L).coerceAtMost(86_400_000L)
            delay(waitMs)
            nowMillis = System.currentTimeMillis()
        }
    }

    var copiedMessage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(copiedMessage) {
        if (copiedMessage != null) {
            delay(2000L)
            copiedMessage = null
        }
    }

    val headerTint by animateColorAsState(
        targetValue = ProfileColorPalette.headerColor(profile?.profileColor, isDark),
        animationSpec = tween(durationMillis = 200),
        label = "public_profile_header_color"
    )

    val photoList = remember(avatars, profile?.photoUrl) {
        val fromSubcollection = avatars
            .sortedBy { it.orderIndex ?: Int.MAX_VALUE }
            .mapNotNull { it.dataUri?.takeIf { uri -> uri.isNotBlank() } }
            .take(3)
        if (fromSubcollection.isNotEmpty()) {
            fromSubcollection
        } else {
            val fallback = profile?.photoUrl?.trim().orEmpty()
            if (fallback.isNotEmpty()) listOf(fallback) else emptyList()
        }
    }

    var viewerStartIndex by remember { mutableStateOf<Int?>(null) }

    SharedTransitionLayout {
        Box(modifier = modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = viewerStartIndex == null,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(160))
            ) {
                val mainAnimatedScope = this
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
                                    .height(56.dp)
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        haptics.lightTap()
                                        onBack()
                                    },
                                    modifier = Modifier.testTag("public_profile_back")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = tokens.textPrimary
                                    )
                                }
                                Text(
                                    text = topBarTitle,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 22.sp,
                                        letterSpacing = (-0.4).sp
                                    ),
                                    color = tokens.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                topActions()
                            }
                            HorizontalDivider(thickness = 1.dp, color = tokens.borderArchitectural)
                        }
                    }
                ) { innerPadding ->
                    when {
                        isLoading && profile == null -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = tokens.accentBlue, strokeWidth = 2.dp)
                            }
                        }
                        profile == null -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = errorMessage ?: "This profile is unavailable.",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = tokens.textSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                    if (onRetry != null) {
                                        TextButton(
                                            onClick = onRetry,
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Text(
                                                text = "Retry",
                                                color = tokens.textPrimary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            val displayName = profile.displayName.orEmpty().ifBlank { "Member" }
                            val activeStatus = profile.activeStatusDisplay(nowMillis)
                            val publicBio = profile.bio?.trim().orEmpty()
                            val handleText = profile.handle?.trim().orEmpty()
                            val birthdayText = profile.birthday?.formatDisplay()
                            val links = profile.validHttpsLinks()

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                                    .navigationBarsPadding()
                                    .verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // Monochrome tone hero banner
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(headerTint)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .widthIn(max = 600.dp)
                                            .align(Alignment.CenterHorizontally)
                                            .padding(horizontal = 20.dp, vertical = 22.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .then(
                                                    if (photoList.isNotEmpty()) {
                                                        Modifier.sharedElement(
                                                            state = rememberSharedContentState(key = "public_avatar_0"),
                                                            animatedVisibilityScope = mainAnimatedScope,
                                                            boundsTransform = { _, _ -> tween(200) }
                                                        )
                                                    } else Modifier
                                                )
                                                .clip(CircleShape)
                                                .border(2.dp, Color(0x55FFFFFF), CircleShape)
                                                .padding(3.dp)
                                                .clickable(enabled = photoList.isNotEmpty()) {
                                                    haptics.lightTap()
                                                    viewerStartIndex = 0
                                                }
                                                .testTag("public_profile_main_avatar")
                                        ) {
                                            UserAvatar(
                                                name = displayName,
                                                photoUrl = photoList.firstOrNull(),
                                                size = 94.dp,
                                                showPresence = showPresenceBadge && !isBlocked,
                                                isOnline = profile.isOnline == true,
                                                showGlassRing = false
                                            )
                                        }

                                        if (photoList.size > 1) {
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                photoList.drop(1).forEachIndexed { idx, extraPhoto ->
                                                    val realIndex = idx + 1
                                                    Box(
                                                        modifier = Modifier
                                                            .sharedElement(
                                                                state = rememberSharedContentState(key = "public_avatar_$realIndex"),
                                                                animatedVisibilityScope = mainAnimatedScope,
                                                                boundsTransform = { _, _ -> tween(200) }
                                                            )
                                                            .size(48.dp)
                                                            .clip(CircleShape)
                                                            .border(1.5.dp, Color(0x99FFFFFF), CircleShape)
                                                            .clickable {
                                                                haptics.lightTap()
                                                                viewerStartIndex = realIndex
                                                            }
                                                            .testTag("public_profile_extra_avatar_$realIndex")
                                                    ) {
                                                        UserAvatar(
                                                            name = displayName,
                                                            photoUrl = extraPhoto,
                                                            size = 48.dp
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(14.dp))

                                        Text(
                                            text = displayName,
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontFamily = PlusJakartaSansFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = (-0.4).sp
                                            ),
                                            color = Color(0xFFFFFFFF),
                                            textAlign = TextAlign.Center
                                        )

                                        if (handleText.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "@$handleText",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color(0xCCFFFFFF),
                                                textAlign = TextAlign.Center
                                            )
                                        }

                                        if (!activeStatus.isNullOrBlank()) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = Color(0x28FFFFFF),
                                                border = BorderStroke(1.dp, Color(0x3DFFFFFF))
                                            ) {
                                                Text(
                                                    text = activeStatus,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color(0xFFFFFFFF),
                                                    modifier = Modifier
                                                        .padding(horizontal = 12.dp, vertical = 5.dp)
                                                        .testTag("public_profile_active_status")
                                                )
                                            }
                                        }

                                        val subText = subtitleOverride ?: if (isBlocked) {
                                            "Blocked"
                                        } else {
                                            profile.formatLastSeenText(nowMillis)
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = subText,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color(0xB8FFFFFF)
                                        )
                                    }
                                    HorizontalDivider(thickness = 1.dp, color = tokens.borderArchitectural)
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 600.dp)
                                        .padding(horizontal = 16.dp, vertical = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    middleActions()

                                    // Inline confirmation pill for copy actions
                                    AnimatedVisibility(
                                        visible = copiedMessage != null,
                                        enter = fadeIn(tween(150)),
                                        exit = fadeOut(tween(180))
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = tokens.accentBlue,
                                            modifier = Modifier.align(Alignment.CenterHorizontally)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = tokens.onAccent,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = copiedMessage.orEmpty(),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = tokens.onAccent
                                                )
                                            }
                                        }
                                    }

                                    // Info Card (public fields only)
                                    val hasAnyPublicInfo = publicBio.isNotEmpty() ||
                                        handleText.isNotEmpty() ||
                                        birthdayText != null
                                    if (hasAnyPublicInfo) {
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = cardSurface,
                                            border = BorderStroke(1.dp, tokens.borderArchitectural),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 4.dp)
                                            ) {
                                                var needsDivider = false
                                                if (publicBio.isNotEmpty()) {
                                                    PublicInfoRow(
                                                        icon = Icons.Outlined.Info,
                                                        value = publicBio,
                                                        label = "Bio",
                                                        iconWellColor = iconWellColor,
                                                        modifier = Modifier.testTag("public_profile_bio")
                                                    )
                                                    needsDivider = true
                                                }
                                                if (handleText.isNotEmpty()) {
                                                    if (needsDivider) InfoDivider(tokens.borderArchitectural)
                                                    PublicInfoRow(
                                                        icon = Icons.Outlined.AlternateEmail,
                                                        value = "@$handleText",
                                                        label = "Username · Tap to copy",
                                                        iconWellColor = iconWellColor,
                                                        trailingIcon = Icons.Outlined.ContentCopy,
                                                        trailingContentDescription = "Copy username",
                                                        onClick = {
                                                            haptics.lightTap()
                                                            clipboardManager.setText(AnnotatedString("@$handleText"))
                                                            copiedMessage = "Copied @$handleText"
                                                        },
                                                        modifier = Modifier.testTag("public_profile_username")
                                                    )
                                                    needsDivider = true
                                                }
                                                if (birthdayText != null) {
                                                    if (needsDivider) InfoDivider(tokens.borderArchitectural)
                                                    PublicInfoRow(
                                                        icon = Icons.Outlined.Cake,
                                                        value = birthdayText,
                                                        label = "Birthday",
                                                        iconWellColor = iconWellColor,
                                                        modifier = Modifier.testTag("public_profile_birthday")
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Public HTTPS Links Card
                                    if (links.isNotEmpty()) {
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = cardSurface,
                                            border = BorderStroke(1.dp, tokens.borderArchitectural),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 4.dp)
                                            ) {
                                                links.forEachIndexed { idx, link ->
                                                    if (idx > 0) InfoDivider(tokens.borderArchitectural)
                                                    val url = link.url.orEmpty().trim()
                                                    PublicInfoRow(
                                                        icon = Icons.Outlined.Link,
                                                        value = link.label.orEmpty().trim(),
                                                        label = url,
                                                        iconWellColor = iconWellColor,
                                                        trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                                                        trailingContentDescription = "Open link",
                                                        onClick = {
                                                            haptics.lightTap()
                                                            LinkUtils.openUrlInCustomTab(context, url, headerTint)
                                                        },
                                                        modifier = Modifier.testTag("public_profile_link_$idx")
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    bottomActions()
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = viewerStartIndex != null && photoList.isNotEmpty(),
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(160))
            ) {
                SharedAvatarViewerOverlay(
                    photos = photoList,
                    initialIndex = viewerStartIndex ?: 0,
                    sharedKeyPrefix = "public_avatar",
                    title = profile?.displayName.orEmpty().ifBlank { "Profile Photos" },
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this,
                    onDismiss = { viewerStartIndex = null }
                )
            }
        }
    }
}

@Composable
private fun InfoDivider(color: Color) {
    HorizontalDivider(
        thickness = 1.dp,
        color = color.copy(alpha = 0.65f),
        modifier = Modifier.padding(start = 66.dp, end = 16.dp)
    )
}

@Composable
private fun PublicInfoRow(
    icon: ImageVector,
    value: String,
    label: String,
    iconWellColor: Color,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector? = null,
    trailingContentDescription: String? = null,
    onClick: (() -> Unit)? = null
) {
    val tokens = LocalGlassTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconWellColor)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tokens.textPrimary,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = tokens.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailingIcon != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = trailingIcon,
                contentDescription = trailingContentDescription,
                tint = tokens.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
