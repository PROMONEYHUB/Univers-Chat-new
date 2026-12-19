package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.VoicePlaybackState
import com.example.audio.formatDurationSec
import com.example.audio.formatPlaybackSpeedLabel
import com.example.data.model.Message
import com.example.data.model.toMillisSafe
import com.example.ui.components.GlassSurface
import com.example.ui.components.LinkUtils
import com.example.ui.components.Motion
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.LocalGlassTokens
import kotlinx.coroutines.flow.StateFlow

enum class ChatGalleryTab(val label: String) {
    MEDIA("Media"),
    LINKS("Links"),
    VOICE("Voice")
}

data class GalleryLinkItem(
    val key: String,
    val url: String,
    val host: String,
    val title: String?,
    val senderName: String,
    val timeLabel: String
)

/**
 * Pure helper that extracts deduplicated web links from a list of decrypted messages,
 * newest first.
 */
fun extractGalleryLinks(messages: List<Message>): List<GalleryLinkItem> {
    val seenUrls = HashSet<String>()
    val result = ArrayList<GalleryLinkItem>()
    val ordered = messages.sortedByDescending { it.createdAt?.toMillisSafe() ?: 0L }
    for (msg in ordered) {
        val msgId = msg.id.orEmpty()
        val sender = msg.senderName.orEmpty().ifBlank { "Member" }
        val time = formatRelativeTime(msg.createdAt)
        val preview = msg.linkPreview
        if (preview != null) {
            val safe = LinkUtils.sanitizeWebUrl(preview.url)
            if (safe != null && seenUrls.add(safe)) {
                result.add(
                    GalleryLinkItem(
                        key = "${msgId}_preview_${safe.hashCode()}",
                        url = safe,
                        host = LinkUtils.extractHostLabel(safe) ?: safe,
                        title = preview.title?.takeIf { it.isNotBlank() },
                        senderName = sender,
                        timeLabel = time
                    )
                )
            }
        }
        val text = msg.text.orEmpty()
        if (text.isNotBlank()) {
            for (link in LinkUtils.extractDetectedLinks(text)) {
                if (seenUrls.add(link.normalizedUrl)) {
                    result.add(
                        GalleryLinkItem(
                            key = "${msgId}_${link.start}_${link.normalizedUrl.hashCode()}",
                            url = link.normalizedUrl,
                            host = LinkUtils.extractHostLabel(link.normalizedUrl) ?: link.normalizedUrl,
                            title = null,
                            senderName = sender,
                            timeLabel = time
                        )
                    )
                }
            }
        }
    }
    return result
}

@Composable
fun ChatGalleryDialog(
    chatTitle: String,
    messages: List<Message>,
    voicePlaybackStateFlow: StateFlow<VoicePlaybackState>,
    onToggleVoicePlayback: (Message) -> Unit,
    onCycleVoiceSpeed: () -> Unit,
    onOpenPhoto: (Bitmap, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalGlassTokens.current
    val haptics = rememberIosHaptics()
    var selectedTab by remember { mutableStateOf(ChatGalleryTab.MEDIA) }

    val mediaMessages = remember(messages) {
        messages
            .filter { it.type == Message.TYPE_IMAGE && !it.imageBase64.isNullOrBlank() }
            .sortedByDescending { it.createdAt?.toMillisSafe() ?: 0L }
    }
    val linkItems = remember(messages) {
        extractGalleryLinks(messages)
    }
    val voiceMessages = remember(messages) {
        messages
            .filter {
                it.type == Message.TYPE_AUDIO &&
                    (!it.audioUrl.isNullOrBlank() || !it.audioBase64.isNullOrBlank())
            }
            .sortedByDescending { it.createdAt?.toMillisSafe() ?: 0L }
    }
    val playbackState by voicePlaybackStateFlow.collectAsStateWithLifecycle()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = tokens.canvasBase,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("chat_gallery_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Close gallery",
                            tint = tokens.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = chatTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Media, links & voice",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary
                        )
                    }
                    if (selectedTab == ChatGalleryTab.VOICE) {
                        Surface(
                            shape = CircleShape,
                            color = tokens.accentBlue.copy(alpha = 0.16f),
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptics.tick()
                                    onCycleVoiceSpeed()
                                }
                                .testTag("chat_gallery_speed_button")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                Text(
                                    text = formatPlaybackSpeedLabel(playbackState.playbackSpeed),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.accentBlue
                                )
                            }
                        }
                    }
                }

                // Segmented pill tabs
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(tokens.textPrimary.copy(alpha = 0.08f))
                        .padding(3.dp)
                ) {
                    val tabs = ChatGalleryTab.entries
                    val segmentWidth = maxWidth / tabs.size
                    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
                    val indicatorOffset by animateDpAsState(
                        targetValue = segmentWidth * selectedIndex,
                        animationSpec = Motion.pillSpring(),
                        label = "gallery_tab_pill"
                    )
                    Box(
                        modifier = Modifier
                            .offset(x = indicatorOffset)
                            .width(segmentWidth)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(tokens.accentBlue.copy(alpha = 0.18f))
                    )
                    Row(modifier = Modifier.fillMaxSize()) {
                        tabs.forEach { tab ->
                            val count = when (tab) {
                                ChatGalleryTab.MEDIA -> mediaMessages.size
                                ChatGalleryTab.LINKS -> linkItems.size
                                ChatGalleryTab.VOICE -> voiceMessages.size
                            }
                            val selected = tab == selectedTab
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .clickable {
                                        if (tab != selectedTab) {
                                            haptics.tick()
                                            selectedTab = tab
                                        }
                                    }
                                    .testTag("chat_gallery_tab_${tab.name.lowercase()}")
                            ) {
                                Text(
                                    text = if (count > 0) "${tab.label} ($count)" else tab.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) tokens.accentBlue else tokens.textSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                when (selectedTab) {
                    ChatGalleryTab.MEDIA -> {
                        if (mediaMessages.isEmpty()) {
                            GalleryEmptyState(
                                icon = Icons.Rounded.PhotoLibrary,
                                title = "No shared photos yet",
                                subtitle = "Photos sent in this chat will appear here."
                            )
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                contentPadding = PaddingValues(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(
                                    items = mediaMessages,
                                    key = { it.id ?: it.imageBase64.hashCode().toString() }
                                ) { msg ->
                                    val bitmap = remember(msg.imageBase64) {
                                        runCatching {
                                            val bytes = Base64.decode(msg.imageBase64.orEmpty(), Base64.DEFAULT)
                                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                        }.getOrNull()
                                    }
                                    if (bitmap != null) {
                                        Image(
                                            bitmap = bitmap.asImageBitmap(),
                                            contentDescription = "Shared photo from ${msg.senderName.orEmpty()}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable {
                                                    haptics.lightTap()
                                                    onOpenPhoto(
                                                        bitmap,
                                                        msg.senderName.orEmpty(),
                                                        msg.text.orEmpty()
                                                    )
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    ChatGalleryTab.LINKS -> {
                        if (linkItems.isEmpty()) {
                            GalleryEmptyState(
                                icon = Icons.Rounded.Link,
                                title = "No shared links yet",
                                subtitle = "Web links shared in this chat will appear here."
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(
                                    items = linkItems,
                                    key = { it.key },
                                    contentType = { "gallery_link_row" }
                                ) { item ->
                                    GlassSurface(
                                        shape = RoundedCornerShape(16.dp),
                                        shadowElevation = 1.dp,
                                        onClick = {
                                            haptics.lightTap()
                                            LinkUtils.openUrlInCustomTab(
                                                context = context,
                                                rawUrl = item.url,
                                                toolbarColor = tokens.canvasBase
                                            )
                                        },
                                        contentPadding = PaddingValues(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(tokens.accentBlue.copy(alpha = 0.14f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Link,
                                                    contentDescription = null,
                                                    tint = tokens.accentBlue,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = item.title ?: item.host,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = tokens.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = item.url,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = tokens.accentBlue,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${item.senderName} • ${item.timeLabel}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = tokens.textSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ChatGalleryTab.VOICE -> {
                        if (voiceMessages.isEmpty()) {
                            GalleryEmptyState(
                                icon = Icons.Rounded.GraphicEq,
                                title = "No voice notes yet",
                                subtitle = "Voice messages from this chat will appear here."
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(
                                    items = voiceMessages,
                                    key = { it.id ?: it.hashCode().toString() },
                                    contentType = { "gallery_voice_row" }
                                ) { msg ->
                                    val msgId = msg.id.orEmpty()
                                    val isThis = msgId.isNotBlank() && playbackState.activeMessageId == msgId
                                    val isPlaying = isThis && playbackState.isPlaying
                                    val isBuffering = isThis && playbackState.isBuffering
                                    val durSec = if (isThis && playbackState.durationSec > 0) {
                                        playbackState.durationSec
                                    } else {
                                        msg.audioDurationSec ?: 0
                                    }
                                    GlassSurface(
                                        shape = RoundedCornerShape(16.dp),
                                        shadowElevation = 1.dp,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = {
                                                    haptics.lightTap()
                                                    onToggleVoicePlayback(msg)
                                                },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .background(tokens.accentBlue)
                                            ) {
                                                if (isBuffering) {
                                                    CircularProgressIndicator(
                                                        color = Color.White,
                                                        strokeWidth = 2.dp,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                        contentDescription = if (isPlaying) "Pause" else "Play",
                                                        tint = Color.White
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = msg.senderName.orEmpty().ifBlank { "Member" },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = tokens.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = formatRelativeTime(msg.createdAt),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = tokens.textSecondary
                                                )
                                            }
                                            Text(
                                                text = formatDurationSec(
                                                    if (isThis && playbackState.positionSec > 0) {
                                                        playbackState.positionSec
                                                    } else {
                                                        durSec
                                                    }
                                                ),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isThis) tokens.accentBlue else tokens.textSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryEmptyState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    val tokens = LocalGlassTokens.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(tokens.textPrimary.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tokens.textSecondary,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = tokens.textPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textSecondary,
            textAlign = TextAlign.Center
        )
    }
}
