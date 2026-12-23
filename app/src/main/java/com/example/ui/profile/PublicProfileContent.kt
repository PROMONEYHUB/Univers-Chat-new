package com.example.ui.profile

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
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
import com.example.data.model.UserAvatarDoc
import com.example.data.model.UserProfile
import com.example.data.model.toMillisSafe
import com.example.ui.components.GlassSurface
import com.example.ui.components.LinkUtils
import com.example.ui.components.UserAvatar
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.LocalIsTelegramDark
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
            androidx.compose.animation.AnimatedVisibility(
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
                                    .padding(start = 6.dp, end = 12.dp, top = 8.dp, bottom = 10.dp),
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
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontSize = androidx.compose.ui.unit.TextUnit(28f, androidx.compose.ui.unit.TextUnitType.Sp)
                                    ),
                                    color = tokens.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                topActions()
                            }
                            androidx.compose.material3.HorizontalDivider(thickness = 0.5.dp, color = tokens.borderMid)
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
                                CircularProgressIndicator()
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
                                        TextButton(onClick = onRetry) {
                                            Text("Retry")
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
                                // Colored header hero
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(headerTint)
                                        .padding(horizontal = 20.dp, vertical = 18.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .widthIn(max = 600.dp),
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
                                                .clickable(enabled = photoList.isNotEmpty()) {
                                                    haptics.lightTap()
                                                    viewerStartIndex = 0
                                                }
                                                .testTag("public_profile_main_avatar")
                                        ) {
                                            UserAvatar(
                                                name = displayName,
                                                photoUrl = photoList.firstOrNull(),
                                                size = 96.dp,
                                                showPresence = showPresenceBadge && !isBlocked,
                                                isOnline = profile.isOnline == true,
                                                showGlassRing = true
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
                                                            .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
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

                                        Spacer(modifier = Modifier.height(12.dp))

                                        Text(
                                            text = displayName,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            textAlign = TextAlign.Center
                                        )

                                        if (!activeStatus.isNullOrBlank()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = Color.White.copy(alpha = 0.18f)
                                            ) {
                                                Text(
                                                    text = activeStatus,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = Color.White,
                                                    modifier = Modifier
                                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                                        .testTag("public_profile_active_status")
                                                )
                                            }
                                        }

                                        val subText = subtitleOverride ?: if (isBlocked) {
                                            "blocked"
                                        } else {
                                            profile.formatLastSeenText(nowMillis)
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = subText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.86f)
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 600.dp)
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    middleActions()

                                    // Info Card (public fields only)
                                    val hasAnyPublicInfo = publicBio.isNotEmpty() ||
                                        handleText.isNotEmpty() ||
                                        birthdayText != null
                                    if (hasAnyPublicInfo) {
                                        GlassSurface(
                                            shape = RoundedCornerShape(22.dp),
                                            contentPadding = PaddingValues(vertical = 4.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                var needsDivider = false
                                                if (publicBio.isNotEmpty()) {
                                                    PublicInfoRow(
                                                        icon = Icons.Outlined.Info,
                                                        value = publicBio,
                                                        label = "Bio",
                                                        modifier = Modifier.testTag("public_profile_bio")
                                                    )
                                                    needsDivider = true
                                                }
                                                if (handleText.isNotEmpty()) {
                                                    if (needsDivider) InfoDivider(tokens.borderMid)
                                                    PublicInfoRow(
                                                        icon = Icons.Outlined.AlternateEmail,
                                                        value = "@$handleText",
                                                        label = "Username · Tap to copy",
                                                        onClick = {
                                                            haptics.lightTap()
                                                            clipboardManager.setText(AnnotatedString("@$handleText"))
                                                            Toast.makeText(context, "Copied @$handleText", Toast.LENGTH_SHORT).show()
                                                        },
                                                        modifier = Modifier.testTag("public_profile_username")
                                                    )
                                                    needsDivider = true
                                                }
                                                if (birthdayText != null) {
                                                    if (needsDivider) InfoDivider(tokens.borderMid)
                                                    PublicInfoRow(
                                                        icon = Icons.Outlined.Cake,
                                                        value = birthdayText,
                                                        label = "Birthday",
                                                        modifier = Modifier.testTag("public_profile_birthday")
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Public HTTPS Links
                                    if (links.isNotEmpty()) {
                                        GlassSurface(
                                            shape = RoundedCornerShape(22.dp),
                                            contentPadding = PaddingValues(vertical = 4.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                links.forEachIndexed { idx, link ->
                                                    if (idx > 0) InfoDivider(tokens.borderMid)
                                                    val url = link.url.orEmpty().trim()
                                                    PublicInfoRow(
                                                        icon = Icons.Outlined.Link,
                                                        value = link.label.orEmpty().trim(),
                                                        label = url,
                                                        trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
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

            androidx.compose.animation.AnimatedVisibility(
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
        thickness = 0.6.dp,
        color = color.copy(alpha = 0.35f),
        modifier = Modifier.padding(start = 52.dp, end = 16.dp)
    )
}

@Composable
private fun PublicInfoRow(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector? = null,
    onClick: (() -> Unit)? = null
) {
    val tokens = LocalGlassTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tokens.textSecondary,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = tokens.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailingIcon != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = trailingIcon,
                contentDescription = "Open link",
                tint = tokens.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
