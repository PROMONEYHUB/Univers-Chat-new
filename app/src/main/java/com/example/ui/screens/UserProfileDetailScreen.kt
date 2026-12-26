package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.UserAvatarDoc
import com.example.data.model.UserProfile
import com.example.ui.components.iosSwipeBack
import com.example.ui.components.rememberIosHaptics
import com.example.ui.profile.PublicProfileScaffold
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.PlusJakartaSansFontFamily
import kotlinx.coroutines.delay

@Composable
fun UserProfileDetailScreen(
    profile: UserProfile?,
    isBlocked: Boolean,
    onBack: () -> Unit,
    onStartChat: (UserProfile) -> Unit,
    onVoiceCall: (UserProfile) -> Unit,
    onVideoCall: (UserProfile) -> Unit,
    onToggleBlock: (UserProfile) -> Unit,
    targetUserId: String? = profile?.userId,
    initialAvatars: List<UserAvatarDoc> = emptyList(),
    onFetchFreshSnapshot: ((String, (UserProfile?, List<UserAvatarDoc>, String?) -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptics = rememberIosHaptics()
    val clipboardManager = LocalClipboardManager.current
    val tokens = LocalGlassTokens.current

    val cardSurface = if (tokens.isOled) Color(0xFF0A0A0A)
    else if (tokens.isDark) tokens.surfaceElevated
    else Color(0xFFFFFFFF)
    val iconWellColor = if (tokens.isOled) Color(0xFF161616)
    else if (tokens.isDark) Color(0xFF262626)
    else Color(0xFFF2F2F2)

    val resolvedUserId = targetUserId?.trim()?.takeIf { it.isNotEmpty() } ?: profile?.userId.orEmpty()
    var fetchedProfile by remember(resolvedUserId) { mutableStateOf<UserProfile?>(null) }
    var fetchedAvatars by remember(resolvedUserId) { mutableStateOf(initialAvatars) }
    var isFetching by remember(resolvedUserId) {
        mutableStateOf(onFetchFreshSnapshot != null && profile == null && resolvedUserId.isNotEmpty())
    }
    var fetchError by remember(resolvedUserId) { mutableStateOf<String?>(null) }
    var copiedBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(copiedBanner) {
        if (copiedBanner != null) {
            delay(2000L)
            copiedBanner = null
        }
    }

    val refreshSnapshot: () -> Unit = {
        val fetcher = onFetchFreshSnapshot
        if (fetcher != null && resolvedUserId.isNotEmpty()) {
            if (fetchedProfile == null && profile == null) {
                isFetching = true
            }
            fetchError = null
            fetcher(resolvedUserId) { latestProfile, latestAvatars, err ->
                isFetching = false
                if (latestProfile != null) {
                    fetchedProfile = latestProfile
                    fetchedAvatars = latestAvatars
                } else if (err != null) {
                    fetchError = err
                }
            }
        }
    }

    LaunchedEffect(resolvedUserId) {
        refreshSnapshot()
    }

    val effectiveProfile = fetchedProfile ?: profile

    PublicProfileScaffold(
        topBarTitle = "Profile",
        profile = effectiveProfile,
        avatars = fetchedAvatars,
        isLoading = isFetching,
        errorMessage = fetchError,
        onRetry = if (onFetchFreshSnapshot != null) refreshSnapshot else null,
        onBack = onBack,
        showPresenceBadge = true,
        isBlocked = isBlocked,
        middleActions = {
            if (effectiveProfile != null) {
                val handleText = effectiveProfile.handle?.trim().orEmpty()
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProfileQuickActionTile(
                            icon = Icons.AutoMirrored.Rounded.Send,
                            label = "Message",
                            enabled = true,
                            isPrimary = true,
                            cardSurface = cardSurface,
                            onClick = {
                                haptics.lightTap()
                                onStartChat(effectiveProfile)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("user_profile_message_button")
                        )
                        ProfileQuickActionTile(
                            icon = Icons.Rounded.Call,
                            label = "Voice",
                            enabled = !isBlocked,
                            isPrimary = false,
                            cardSurface = cardSurface,
                            onClick = {
                                haptics.lightTap()
                                onVoiceCall(effectiveProfile)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("user_profile_voice_call_button")
                        )
                        ProfileQuickActionTile(
                            icon = Icons.Rounded.Videocam,
                            label = "Video",
                            enabled = !isBlocked,
                            isPrimary = false,
                            cardSurface = cardSurface,
                            onClick = {
                                haptics.lightTap()
                                onVideoCall(effectiveProfile)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("user_profile_video_call_button")
                        )
                        if (handleText.isNotEmpty()) {
                            ProfileQuickActionTile(
                                icon = if (copiedBanner != null) Icons.Rounded.Check else Icons.Outlined.ContentCopy,
                                label = if (copiedBanner != null) "Copied" else "Copy",
                                enabled = true,
                                isPrimary = false,
                                cardSurface = cardSurface,
                                onClick = {
                                    haptics.lightTap()
                                    clipboardManager.setText(AnnotatedString("@$handleText"))
                                    copiedBanner = "Copied @$handleText"
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("user_profile_copy_handle_button")
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = copiedBanner != null,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(180)),
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = tokens.accentBlue
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = tokens.onAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = copiedBanner.orEmpty(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.onAccent
                                )
                            }
                        }
                    }
                }
            }
        },
        bottomActions = {
            if (effectiveProfile != null) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardSurface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isBlocked) tokens.borderArchitectural else tokens.textPrimary.copy(alpha = 0.28f)
                    ),
                    onClick = {
                        haptics.impactMedium()
                        onToggleBlock(effectiveProfile)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 60.dp)
                        .testTag("user_profile_block_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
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
                                imageVector = Icons.Outlined.Block,
                                contentDescription = null,
                                tint = tokens.textPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBlocked) {
                                    "Unblock ${effectiveProfile.displayName.orEmpty().ifBlank { "User" }}"
                                } else {
                                    "Block ${effectiveProfile.displayName.orEmpty().ifBlank { "User" }}"
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isBlocked) {
                                    "Restore messages and calls from this user"
                                } else {
                                    "Stop receiving messages and calls"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary
                            )
                        }
                    }
                }
            }
        },
        modifier = modifier.iosSwipeBack(onBack = onBack)
    )
}

@Composable
private fun ProfileQuickActionTile(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    isPrimary: Boolean,
    cardSurface: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val bgColor = when {
        !enabled -> cardSurface.copy(alpha = 0.55f)
        isPrimary -> tokens.accentBlue
        else -> cardSurface
    }
    val fgColor = when {
        !enabled -> tokens.textSecondary.copy(alpha = 0.45f)
        isPrimary -> tokens.onAccent
        else -> tokens.textPrimary
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = if (isPrimary && enabled) null else BorderStroke(1.dp, tokens.borderArchitectural),
        enabled = enabled,
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 68.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fgColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
