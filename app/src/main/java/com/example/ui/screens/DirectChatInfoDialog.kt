package com.example.ui.screens

import android.graphics.Bitmap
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.Conversation
import com.example.data.model.Message
import com.example.data.model.UserProfile
import com.example.privacy.DisappearingOption
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.PlusJakartaSansFontFamily

@Composable
fun DirectChatInfoDialog(
    conversation: Conversation,
    otherProfile: UserProfile?,
    currentUserId: String,
    messageCount: Int,
    onDismiss: () -> Unit,
    onDeleteConversation: () -> Unit,
    onStartVoiceCall: (() -> Unit)? = null,
    onStartVideoCall: (() -> Unit)? = null,
    photoMessages: List<Message> = emptyList(),
    onOpenPhoto: (Bitmap, String, String) -> Unit = { _, _, _ -> },
    onTogglePin: () -> Unit = {},
    onToggleMute: () -> Unit = {},
    showNotificationPreview: Boolean = true,
    onToggleNotificationPreview: (Boolean) -> Unit = {},
    isHidden: Boolean = false,
    onToggleHidden: ((Boolean) -> Unit)? = null,
    onOpenGallery: (() -> Unit)? = null,
    disappearingDurationMs: Long? = null,
    onOpenDisappearing: (() -> Unit)? = null,
    onOpenWallpaper: (() -> Unit)? = null,
    isOtherBlocked: Boolean = false,
    onToggleBlock: (() -> Unit)? = null
) {
    val haptics = rememberIosHaptics()
    val tokens = LocalGlassTokens.current
    val cardSurface = if (tokens.isOled) Color(0xFF0A0A0A)
    else if (tokens.isDark) tokens.surfaceElevated
    else Color(0xFFFFFFFF)
    val iconWellColor = if (tokens.isOled) Color(0xFF161616)
    else if (tokens.isDark) Color(0xFF262626)
    else Color(0xFFF2F2F2)

    val memberIds = conversation.members.orEmpty()
    val isSelfChat = memberIds.distinct().size <= 1
    val title = conversation.displayTitleFor(currentUserId)
    val otherId = conversation.otherParticipantId(currentUserId)
    val photoUrl = otherProfile?.photoUrl ?: otherId?.let { conversation.participantPhotos?.get(it) }

    val switchColors = SwitchDefaults.colors(
        checkedThumbColor = tokens.onAccent,
        checkedTrackColor = tokens.accentBlue,
        uncheckedThumbColor = tokens.textSecondary,
        uncheckedTrackColor = iconWellColor,
        uncheckedBorderColor = tokens.borderArchitectural
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = cardSurface,
            border = BorderStroke(1.dp, tokens.borderArchitectural),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isSelfChat) "Saved Messages" else "User Info",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            letterSpacing = (-0.3).sp
                        ),
                        color = tokens.textPrimary
                    )
                    IconButton(onClick = {
                        haptics.lightTap()
                        onDismiss()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close info",
                            tint = tokens.textPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                UserAvatar(
                    name = title,
                    photoUrl = photoUrl,
                    size = 76.dp,
                    isSavedMessages = isSelfChat,
                    showPresence = !isSelfChat && otherProfile != null,
                    isOnline = otherProfile?.isCurrentlyOnline() == true,
                    showStoryRing = false
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = tokens.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (otherProfile != null) {
                    val otherHandle = otherProfile.handle.orEmpty()
                    if (otherHandle.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "@$otherHandle",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.textSecondary
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    if (otherProfile.isCurrentlyOnline()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = iconWellColor,
                            border = BorderStroke(1.dp, tokens.borderArchitectural)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(tokens.textPrimary)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Online",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.textPrimary
                                )
                            }
                        }
                    } else if (otherProfile.lastSeenAt != null) {
                        Text(
                            text = "Last seen ${formatRelativeTime(otherProfile.lastSeenAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary
                        )
                    }

                    val otherBio = otherProfile.bio.orEmpty()
                    if (otherBio.isNotBlank()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = iconWellColor,
                            border = BorderStroke(1.dp, tokens.borderArchitectural),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = otherBio,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                } else if (isSelfChat) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmark,
                            contentDescription = null,
                            tint = tokens.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Private space for notes, photos & links",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(thickness = 1.dp, color = tokens.borderArchitectural)
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Forum,
                        contentDescription = null,
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "$messageCount message${if (messageCount == 1) "" else "s"} in this thread",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = tokens.textSecondary
                    )
                }

                if (!isSelfChat && !isOtherBlocked && (onStartVoiceCall != null || onStartVideoCall != null)) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (onStartVoiceCall != null) {
                            Button(
                                onClick = {
                                    haptics.lightTap()
                                    onDismiss()
                                    onStartVoiceCall()
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tokens.accentBlue,
                                    contentColor = tokens.onAccent
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("dialog_voice_call_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Call,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Voice",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (onStartVideoCall != null) {
                            OutlinedButton(
                                onClick = {
                                    haptics.lightTap()
                                    onDismiss()
                                    onStartVideoCall()
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, tokens.borderArchitectural),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = tokens.textPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("dialog_video_call_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Videocam,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Video",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                val isPinned = conversation.isPinnedBy(currentUserId)
                val isMuted = conversation.isMutedBy(currentUserId)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            haptics.selectionTick()
                            onTogglePin()
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, tokens.borderArchitectural),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isPinned) tokens.accentBlue else Color.Transparent,
                            contentColor = if (isPinned) tokens.onAccent else tokens.textPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("direct_info_pin_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isPinned) "Unpin" else "Pin", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            haptics.selectionTick()
                            onToggleMute()
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, tokens.borderArchitectural),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isMuted) tokens.accentBlue else Color.Transparent,
                            contentColor = if (isMuted) tokens.onAccent else tokens.textPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("direct_info_mute_button")
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isMuted) "Unmute" else "Mute", maxLines = 1)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = iconWellColor,
                    border = BorderStroke(1.dp, tokens.borderArchitectural),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 60.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (showNotificationPreview) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = tokens.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Show message in notifications",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = if (showNotificationPreview) {
                                    "Shows normal message text"
                                } else {
                                    "Shows as \"Encrypted message\""
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = showNotificationPreview,
                            onCheckedChange = { enabled ->
                                haptics.selectionTick()
                                onToggleNotificationPreview(enabled)
                            },
                            colors = switchColors,
                            modifier = Modifier.testTag("direct_info_notif_preview_switch")
                        )
                    }
                }

                if (onToggleHidden != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = iconWellColor,
                        border = BorderStroke(1.dp, tokens.borderArchitectural),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 60.dp)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isHidden) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = null,
                                tint = tokens.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Lock & hide chat",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = if (isHidden) "Protected in Locked chats" else "Move behind biometric lock",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = isHidden,
                                onCheckedChange = { hidden ->
                                    haptics.selectionTick()
                                    onToggleHidden(hidden)
                                },
                                colors = switchColors,
                                modifier = Modifier.testTag("direct_info_hide_lock_switch")
                            )
                        }
                    }
                }

                if (onOpenGallery != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            haptics.lightTap()
                            onDismiss()
                            onOpenGallery()
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, tokens.borderArchitectural),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = tokens.textPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("direct_info_open_gallery_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Media, links & voice",
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (onOpenDisappearing != null || onOpenWallpaper != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onOpenDisappearing != null) {
                            val timerLabel = DisappearingOption
                                .fromDurationMs(disappearingDurationMs)
                                .let { if (it.shortBadge.isNotEmpty()) "Timer: ${it.shortBadge}" else "Timer: Off" }
                            OutlinedButton(
                                onClick = {
                                    haptics.lightTap()
                                    onOpenDisappearing()
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, tokens.borderArchitectural),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = tokens.textPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("direct_info_disappearing_button")
                            ) {
                                Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(timerLabel, maxLines = 1)
                            }
                        }
                        if (onOpenWallpaper != null) {
                            OutlinedButton(
                                onClick = {
                                    haptics.lightTap()
                                    onOpenWallpaper()
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, tokens.borderArchitectural),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = tokens.textPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("direct_info_wallpaper_button")
                            ) {
                                Icon(Icons.Rounded.Wallpaper, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Wallpaper", maxLines = 1)
                            }
                        }
                    }
                }

                if (photoMessages.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    SharedPhotosStrip(
                        photoMessages = photoMessages,
                        onOpenPhoto = onOpenPhoto
                    )
                }

                if (!isSelfChat && onToggleBlock != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = {
                            haptics.impactMedium()
                            onToggleBlock()
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isOtherBlocked) tokens.borderArchitectural else tokens.textPrimary
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = tokens.textPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("block_user_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Block,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isOtherBlocked) "Unblock Contact" else "Block Contact",
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
