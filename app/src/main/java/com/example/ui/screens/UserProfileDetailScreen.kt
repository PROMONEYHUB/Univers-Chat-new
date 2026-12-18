package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.UserAvatarDoc
import com.example.data.model.UserProfile
import com.example.ui.components.GlassSurface
import com.example.ui.components.iosSwipeBack
import com.example.ui.components.rememberIosHaptics
import com.example.ui.profile.PublicProfileScaffold
import com.example.ui.theme.LocalGlassTokens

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
    val tokens = LocalGlassTokens.current

    val resolvedUserId = targetUserId?.trim()?.takeIf { it.isNotEmpty() } ?: profile?.userId.orEmpty()
    var fetchedProfile by remember(resolvedUserId) { mutableStateOf<UserProfile?>(null) }
    var fetchedAvatars by remember(resolvedUserId) { mutableStateOf(initialAvatars) }
    var isFetching by remember(resolvedUserId) {
        mutableStateOf(onFetchFreshSnapshot != null && profile == null && resolvedUserId.isNotEmpty())
    }
    var fetchError by remember(resolvedUserId) { mutableStateOf<String?>(null) }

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ProfileQuickActionTile(
                        icon = Icons.AutoMirrored.Rounded.Send,
                        label = "Message",
                        enabled = true,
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
                        onClick = {
                            haptics.lightTap()
                            onVideoCall(effectiveProfile)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("user_profile_video_call_button")
                    )
                }
            }
        },
        bottomActions = {
            if (effectiveProfile != null) {
                GlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    pressScale = 0.97f,
                    onClick = {
                        haptics.impactMedium()
                        onToggleBlock(effectiveProfile)
                    },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("user_profile_block_button")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Block,
                            contentDescription = null,
                            tint = if (isBlocked) tokens.accentCyan else tokens.errorRed,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = if (isBlocked) {
                                "Unblock ${effectiveProfile.displayName.orEmpty().ifBlank { "User" }}"
                            } else {
                                "Block ${effectiveProfile.displayName.orEmpty().ifBlank { "User" }}"
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = if (isBlocked) tokens.accentCyan else tokens.errorRed
                        )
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    GlassSurface(
        shape = RoundedCornerShape(22.dp),
        pressScale = if (enabled) 0.95f else null,
        enabled = enabled,
        onClick = onClick,
        contentAlignment = Alignment.Center,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
        modifier = modifier.defaultMinSize(minHeight = 64.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) tokens.accentCyan else tokens.textSecondary.copy(alpha = 0.45f),
                modifier = Modifier.size(21.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = if (enabled) tokens.textPrimary else tokens.textSecondary.copy(alpha = 0.45f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
