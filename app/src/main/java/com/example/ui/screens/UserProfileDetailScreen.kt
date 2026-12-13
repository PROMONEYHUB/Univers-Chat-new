package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.data.model.UserProfile
import com.example.ui.components.GlassSurface
import com.example.ui.components.ImageUtils
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.iosSwipeBack
import com.example.ui.components.rememberIosHaptics
import com.example.ui.components.verticalFadingEdge
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.TelegramGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileDetailScreen(
    profile: UserProfile?,
    isBlocked: Boolean,
    onBack: () -> Unit,
    onStartChat: (UserProfile) -> Unit,
    onVoiceCall: (UserProfile) -> Unit,
    onVideoCall: (UserProfile) -> Unit,
    onToggleBlock: (UserProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current
    var showFullPhoto by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .iosSwipeBack(onBack = onBack),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                GlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    blurRadius = 20.dp,
                    shadowElevation = 12.dp,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                haptics.lightTap()
                                onBack()
                            },
                            modifier = Modifier.testTag("user_profile_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = tokens.textPrimary
                            )
                        }
                        Text(
                            text = "Contact Info",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.textPrimary
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        if (profile == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "This profile is unavailable.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalFadingEdge(topFadeHeight = 10.dp, bottomFadeHeight = 24.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val avatarUrl = profile.photoUrl.orEmpty()
            val displayNameText = profile.displayName.orEmpty().ifBlank { "Member" }
            val isProfileOnline = profile.isOnline == true

            // Clean Neutral Contact Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(enabled = avatarUrl.isNotBlank()) {
                            haptics.lightTap()
                            showFullPhoto = true
                        }
                        .testTag("user_profile_avatar")
                ) {
                    UserAvatar(
                        name = displayNameText,
                        photoUrl = avatarUrl,
                        size = 96.dp,
                        showPresence = !isBlocked,
                        isOnline = isProfileOnline,
                        showGlassRing = true
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = displayNameText,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = tokens.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                val isOnline = profile.isCurrentlyOnline()
                val presenceText = when {
                    isBlocked -> "blocked"
                    else -> profile.formatLastSeenText()
                }
                Text(
                    text = presenceText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isOnline && !isBlocked) tokens.successGreen else tokens.textSecondary,
                    fontWeight = if (isOnline && !isBlocked) FontWeight.Medium else FontWeight.Normal
                )
            }

            // Primary Action Tiles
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
                        onStartChat(profile)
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
                        onVoiceCall(profile)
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
                        onVideoCall(profile)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("user_profile_video_call_button")
                )
            }

            val bioText = profile.bio.orEmpty()
            val handleText = profile.handle.orEmpty()
            // Info Card
            GlassSurface(
                shape = RoundedCornerShape(26.dp),
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    UserProfileInfoRow(
                        icon = Icons.Outlined.Info,
                        value = bioText.ifBlank { "No bio yet" },
                        label = "Bio",
                        isPlaceholder = bioText.isBlank()
                    )

                    if (handleText.isNotBlank()) {
                        HorizontalDivider(
                            thickness = 0.6.dp,
                            color = tokens.borderMid.copy(alpha = 0.35f),
                            modifier = Modifier.padding(start = 54.dp, end = 16.dp)
                        )
                        UserProfileInfoRow(
                            icon = Icons.Outlined.AlternateEmail,
                            value = "@$handleText",
                            label = "Username · Tap to copy",
                            onClick = {
                                haptics.lightTap()
                                val text = "@$handleText"
                                clipboardManager.setText(AnnotatedString(text))
                                Toast.makeText(context, "Copied $text", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }

            // Block Action
            GlassSurface(
                shape = RoundedCornerShape(24.dp),
                pressScale = 0.97f,
                onClick = {
                    haptics.impactMedium()
                    onToggleBlock(profile)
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
                        text = if (isBlocked) "Unblock ${profile.displayName.orEmpty().ifBlank { "User" }}" else "Block ${profile.displayName.orEmpty().ifBlank { "User" }}",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = if (isBlocked) tokens.accentCyan else tokens.errorRed
                    )
                }
            }
        }
    }

    val fullPhotoUrl = profile?.photoUrl.orEmpty()
    if (showFullPhoto && profile != null && fullPhotoUrl.isNotBlank()) {
        AvatarFullScreenDialog(
            displayName = profile.displayName.orEmpty().ifBlank { "Member" },
            photoUrl = fullPhotoUrl,
            onDismiss = { showFullPhoto = false }
        )
    }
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

@Composable
private fun UserProfileInfoRow(
    icon: ImageVector,
    value: String,
    label: String,
    isPlaceholder: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val tokens = LocalGlassTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tokens.textSecondary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(21.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isPlaceholder) FontWeight.Normal else FontWeight.Medium,
                color = if (isPlaceholder) tokens.textSecondary else tokens.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary
            )
        }
    }
}

@Composable
fun AvatarFullScreenDialog(
    displayName: String,
    photoUrl: String,
    onDismiss: () -> Unit,
    onChangePhoto: (() -> Unit)? = null,
    onRemovePhoto: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val isDataUri = remember(photoUrl) { ImageUtils.isDataUri(photoUrl) }
    val cachedImg = remember(photoUrl, isDataUri) {
        if (isDataUri) ImageUtils.getCachedDataUriImageBitmap(photoUrl) else null
    }
    val decodedBitmap: ImageBitmap? by produceState(
        initialValue = cachedImg,
        key1 = photoUrl,
        key2 = isDataUri
    ) {
        if (!isDataUri) {
            value = null
            return@produceState
        }
        if (value == null) {
            value = withContext(Dispatchers.Default) {
                ImageUtils.decodeDataUriToImageBitmap(photoUrl)
            }
        }
    }
    val previewSizePx = remember(density) { with(density) { 400.dp.roundToPx().coerceAtLeast(1) } }
    val remoteRequest = remember(photoUrl, isDataUri, context, previewSizePx) {
        if (photoUrl.isNotBlank() && !isDataUri) {
            ImageRequest.Builder(context)
                .data(photoUrl)
                .size(previewSizePx, previewSizePx)
                .scale(Scale.FILL)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .crossfade(160)
                .build()
        } else null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
                .clickable(onClick = onDismiss)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 12.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = displayName.ifBlank { "Profile Photo" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_avatar_preview_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close photo preview",
                        tint = Color.White
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF16181D)),
                contentAlignment = Alignment.Center
            ) {
                when {
                    decodedBitmap != null -> {
                        val bmp = decodedBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = "$displayName profile picture",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    remoteRequest != null -> {
                        AsyncImage(
                            model = remoteRequest,
                            contentDescription = "$displayName profile picture",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            if (onChangePhoto != null || onRemovePhoto != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (onChangePhoto != null) {
                        Button(
                            onClick = {
                                onDismiss()
                                onChangePhoto()
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Change Photo", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (onRemovePhoto != null) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onRemovePhoto()
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF6961)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Remove", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
