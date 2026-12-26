package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.components.ChatWallpaperPreset
import com.example.ui.components.ChatWallpaperStorage
import com.example.ui.components.TelegramDoodlePattern
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.PlusJakartaSansFontFamily
import kotlinx.coroutines.launch

@Composable
fun ChatWallpaperDialog(
    conversationId: String,
    currentWallpaper: String?,
    onSelectWallpaper: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalGlassTokens.current
    val haptics = rememberIosHaptics()
    val scope = rememberCoroutineScope()
    var isSavingPhoto by remember { mutableStateOf(false) }

    val cardSurface = if (tokens.isOled) {
        Color(0xFF0A0A0A)
    } else if (tokens.isDark) {
        tokens.surfaceElevated
    } else {
        Color(0xFFFFFFFF)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && conversationId.isNotBlank()) {
            isSavingPhoto = true
            scope.launch {
                val res = ChatWallpaperStorage.saveCustomPhoto(context, conversationId, uri)
                isSavingPhoto = false
                res.onSuccess { savedValue ->
                    onSelectWallpaper(savedValue)
                    Toast.makeText(context, "Chat wallpaper updated", Toast.LENGTH_SHORT).show()
                    onDismiss()
                }.onFailure { err ->
                    Toast.makeText(
                        context,
                        err.localizedMessage ?: "Couldn't apply selected image",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    val activePreset = remember(currentWallpaper) {
        ChatWallpaperPreset.fromWallpaperValue(currentWallpaper)
    }
    val previewPreset = activePreset ?: ChatWallpaperPreset.DEFAULT
    val previewColors = (if (tokens.isDark) previewPreset.darkColors else previewPreset.lightColors)
        .map { Color(it) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(cardSurface)
                .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(24.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Chat wallpaper",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp
                    ),
                    color = tokens.textPrimary
                )
                Text(
                    text = "Choose a monochrome tone for this conversation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
            }

            // Live mini conversation preview strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.verticalGradient(previewColors))
                    .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(16.dp))
            ) {
                TelegramDoodlePattern(
                    color = if (tokens.isDark) Color.White.copy(alpha = 0.055f) else Color.Black.copy(alpha = 0.055f),
                    modifier = Modifier.matchParentSize()
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 4.dp))
                            .background(tokens.incomingBubble)
                            .border(
                                1.dp,
                                tokens.borderArchitectural,
                                RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 4.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Previewing ${previewPreset.label}",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.textPrimary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.End)
                            .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 14.dp, bottomEnd = 4.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(tokens.outgoingBubbleTop, tokens.outgoingBubbleBottom)
                                )
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Clean and distraction-free",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.onOutgoingBubble
                        )
                    }
                }
            }

            // Monochrome presets grid
            val presets = ChatWallpaperPreset.entries
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                presets.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { preset ->
                            val isSelected = activePreset == preset
                            val colors = (if (tokens.isDark) preset.darkColors else preset.lightColors)
                                .map { Color(it) }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        haptics.selectionTick()
                                        ChatWallpaperStorage.deleteCustomPhotoIfPresent(currentWallpaper)
                                        val value = if (preset == ChatWallpaperPreset.DEFAULT) null
                                        else "${ChatWallpaperPreset.PRESET_PREFIX}${preset.id}"
                                        onSelectWallpaper(value)
                                        onDismiss()
                                    }
                                    .testTag("wallpaper_preset_${preset.id}"),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(60.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Brush.verticalGradient(colors))
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) tokens.accentBlue else tokens.borderArchitectural,
                                            shape = RoundedCornerShape(14.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(tokens.accentBlue),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Selected",
                                                tint = tokens.onAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) tokens.textPrimary else tokens.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    haptics.lightTap()
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                enabled = !isSavingPhoto,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = tokens.textPrimary
                ),
                border = androidx.compose.foundation.BorderStroke(1.dp, tokens.borderArchitectural),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("wallpaper_pick_photo_button")
            ) {
                if (isSavingPhoto) {
                    CircularProgressIndicator(
                        color = tokens.textPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isSavingPhoto) "Applying…" else "Choose photo",
                    fontWeight = FontWeight.SemiBold
                )
            }

            HorizontalDivider(thickness = 1.dp, color = tokens.borderArchitectural)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!currentWallpaper.isNullOrBlank()) {
                    TextButton(
                        onClick = {
                            haptics.lightTap()
                            ChatWallpaperStorage.deleteCustomPhotoIfPresent(currentWallpaper)
                            onSelectWallpaper(null)
                            onDismiss()
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("wallpaper_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            tint = tokens.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset", color = tokens.textSecondary, fontWeight = FontWeight.Medium)
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(
                        text = "Done",
                        color = tokens.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
