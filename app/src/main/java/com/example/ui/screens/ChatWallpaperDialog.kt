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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.ui.components.ChatWallpaperPreset
import com.example.ui.components.ChatWallpaperStorage
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.LocalGlassTokens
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Chat wallpaper",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Choose a theme for this conversation only.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )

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
                                            .height(64.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Brush.verticalGradient(colors))
                                            .border(
                                                width = if (isSelected) 2.2.dp else 1.dp,
                                                color = if (isSelected) tokens.accentBlue else tokens.borderMid,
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
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) tokens.accentBlue else tokens.textSecondary,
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
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wallpaper_pick_photo_button")
                ) {
                    if (isSavingPhoto) {
                        CircularProgressIndicator(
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
                    Text(if (isSavingPhoto) "Applying…" else "Choose photo")
                }

                if (!currentWallpaper.isNullOrBlank()) {
                    TextButton(
                        onClick = {
                            haptics.lightTap()
                            ChatWallpaperStorage.deleteCustomPhotoIfPresent(currentWallpaper)
                            onSelectWallpaper(null)
                            onDismiss()
                        },
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag("wallpaper_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset to default")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}
