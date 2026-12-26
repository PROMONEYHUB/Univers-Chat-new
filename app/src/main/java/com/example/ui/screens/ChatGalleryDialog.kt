package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Scale
import com.example.audio.VoicePlaybackState
import com.example.audio.formatDurationSec
import com.example.audio.formatPlaybackSpeedLabel
import com.example.data.model.Message
import com.example.data.model.toMillisSafe
import com.example.ui.components.LinkUtils
import com.example.ui.components.Motion
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.PlusJakartaSansFontFamily
import kotlinx.coroutines.flow.StateFlow

enum class ChatGalleryTab(val label: String) {
    MEDIA("Media"),
    LINKS("Links"),
    DOCS("Docs"),
    VOICE("Voice")
}

private enum class MediaSubFilter(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    VIDEOS("Videos")
}

data class GalleryLinkItem(
    val key: String,
    val messageId: String,
    val url: String,
    val host: String,
    val title: String?,
    val senderName: String,
    val timeLabel: String
)

data class GalleryDocItem(
    val key: String,
    val messageId: String,
    val title: String,
    val subtitle: String,
    val url: String?,
    val senderName: String,
    val timeLabel: String
)

private val DOC_EXTENSIONS = listOf(".pdf", ".doc", ".docx", ".xls", ".xlsx", ".ppt", ".pptx", ".zip", ".rar", ".txt", ".csv", ".json")
private val VIDEO_EXTENSIONS = listOf(".mp4", ".mov", ".webm", ".mkv", ".avi")

private fun isVideoMessage(msg: Message): Boolean {
    if (msg.type.equals("video", ignoreCase = true)) return true
    val lower = msg.text.orEmpty().lowercase()
    return VIDEO_EXTENSIONS.any { lower.contains(it) }
}

fun extractGalleryDocs(messages: List<Message>): List<GalleryDocItem> {
    val result = ArrayList<GalleryDocItem>()
    val ordered = messages.sortedByDescending { it.createdAt?.toMillisSafe() ?: 0L }
    for (msg in ordered) {
        val msgId = msg.id.orEmpty()
        val text = msg.text.orEmpty()
        val lower = text.lowercase()
        val sender = msg.senderName.orEmpty().ifBlank { "Member" }
        val time = formatRelativeTime(msg.createdAt)
        val matchedExt = DOC_EXTENSIONS.firstOrNull { lower.contains(it) }
        val isDocMsg = msg.type.equals("file", ignoreCase = true) ||
            msg.type.equals("document", ignoreCase = true) ||
            matchedExt != null
        if (isDocMsg) {
            val firstLink = LinkUtils.extractDetectedLinks(text).firstOrNull()?.normalizedUrl
            val label = firstLink?.substringAfterLast("/")?.substringBefore("?")?.takeIf { it.isNotBlank() }
                ?: text.lineSequence().firstOrNull { it.isNotBlank() }?.take(60)
                ?: "Document"
            val extBadge = matchedExt?.removePrefix(".")?.uppercase() ?: "FILE"
            result.add(
                GalleryDocItem(
                    key = "doc_${msgId}_${result.size}",
                    messageId = msgId,
                    title = label,
                    subtitle = "$extBadge • $sender • $time",
                    url = firstLink,
                    senderName = sender,
                    timeLabel = time
                )
            )
        }
    }
    return result
}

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
                        messageId = msgId,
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
                            messageId = msgId,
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
    onDismiss: () -> Unit,
    onOpenRemotePhoto: ((String, String) -> Unit)? = null,
    onJumpToMessage: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val tokens = LocalGlassTokens.current
    val haptics = rememberIosHaptics()
    var selectedTab by remember { mutableStateOf(ChatGalleryTab.MEDIA) }
    var mediaFilter by remember { mutableStateOf(MediaSubFilter.ALL) }

    val cardSurface = if (tokens.isOled) Color(0xFF0A0A0A)
    else if (tokens.isDark) tokens.surfaceElevated
    else Color(0xFFFFFFFF)
    val iconWellColor = if (tokens.isOled) Color(0xFF161616)
    else if (tokens.isDark) Color(0xFF262626)
    else Color(0xFFF2F2F2)

    val photoMessages = remember(messages) {
        messages
            .filter { msg ->
                (msg.type == Message.TYPE_IMAGE && !msg.imageBase64.isNullOrBlank()) ||
                    (msg.imageBase64.isNullOrBlank() &&
                        msg.type != Message.TYPE_AUDIO &&
                        !isVideoMessage(msg) &&
                        extractRemoteImageUrl(msg.text.orEmpty()) != null)
            }
            .sortedByDescending { it.createdAt?.toMillisSafe() ?: 0L }
    }
    val videoMessages = remember(messages) {
        messages
            .filter { isVideoMessage(it) }
            .sortedByDescending { it.createdAt?.toMillisSafe() ?: 0L }
    }
    val allMediaMessages = remember(photoMessages, videoMessages) {
        (photoMessages + videoMessages)
            .distinctBy { it.id ?: it.hashCode().toString() }
            .sortedByDescending { it.createdAt?.toMillisSafe() ?: 0L }
    }
    val filteredMediaMessages = when (mediaFilter) {
        MediaSubFilter.ALL -> allMediaMessages
        MediaSubFilter.PHOTOS -> photoMessages
        MediaSubFilter.VIDEOS -> videoMessages
    }
    val linkItems = remember(messages) { extractGalleryLinks(messages) }
    val docItems = remember(messages) { extractGalleryDocs(messages) }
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
                        .height(60.dp)
                        .padding(horizontal = 8.dp)
                ) {
                    IconButton(
                        onClick = {
                            haptics.lightTap()
                            onDismiss()
                        },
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
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                letterSpacing = (-0.3).sp
                            ),
                            color = tokens.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Shared media, links, docs & voice",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary
                        )
                    }
                    if (selectedTab == ChatGalleryTab.VOICE) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = cardSurface,
                            border = BorderStroke(1.dp, tokens.borderArchitectural),
                            onClick = {
                                haptics.tick()
                                onCycleVoiceSpeed()
                            },
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("chat_gallery_speed_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            ) {
                                Text(
                                    text = formatPlaybackSpeedLabel(playbackState.playbackSpeed),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.textPrimary
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = tokens.borderArchitectural)

                Spacer(modifier = Modifier.height(10.dp))

                // Monochrome segmented pill tabs
                Surface(
                    shape = CircleShape,
                    color = iconWellColor,
                    border = BorderStroke(1.dp, tokens.borderArchitectural),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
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
                                .background(tokens.accentBlue)
                        )
                        Row(modifier = Modifier.fillMaxSize()) {
                            tabs.forEach { tab ->
                                val count = when (tab) {
                                    ChatGalleryTab.MEDIA -> allMediaMessages.size
                                    ChatGalleryTab.LINKS -> linkItems.size
                                    ChatGalleryTab.DOCS -> docItems.size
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
                                        text = if (count > 0) "${tab.label} $count" else tab.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) tokens.onAccent else tokens.textSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                when (selectedTab) {
                    ChatGalleryTab.MEDIA -> {
                        // Sub-filter pills for All / Photos / Videos
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MediaSubFilter.entries.forEach { filter ->
                                val count = when (filter) {
                                    MediaSubFilter.ALL -> allMediaMessages.size
                                    MediaSubFilter.PHOTOS -> photoMessages.size
                                    MediaSubFilter.VIDEOS -> videoMessages.size
                                }
                                val isSelected = mediaFilter == filter
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isSelected) tokens.accentBlue else cardSurface,
                                    border = if (isSelected) null else BorderStroke(1.dp, tokens.borderArchitectural),
                                    onClick = {
                                        if (mediaFilter != filter) {
                                            haptics.tick()
                                            mediaFilter = filter
                                        }
                                    },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("chat_gallery_media_filter_${filter.name.lowercase()}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = filter.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) tokens.onAccent else tokens.textPrimary
                                        )
                                        Text(
                                            text = count.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = if (isSelected) tokens.onAccent.copy(alpha = 0.8f) else tokens.textSecondary
                                        )
                                    }
                                }
                            }
                        }

                        if (filteredMediaMessages.isEmpty()) {
                            GalleryEmptyState(
                                icon = if (mediaFilter == MediaSubFilter.VIDEOS) Icons.Rounded.Videocam else Icons.Rounded.PhotoLibrary,
                                title = if (mediaFilter == MediaSubFilter.VIDEOS) "No shared videos yet" else "No shared media yet",
                                subtitle = if (mediaFilter == MediaSubFilter.VIDEOS) {
                                    "Video messages and clips shared in this chat will appear here."
                                } else {
                                    "Photos and videos sent in this chat will appear here."
                                },
                                iconWellColor = iconWellColor
                            )
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                contentPadding = PaddingValues(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(
                                    items = filteredMediaMessages,
                                    key = { it.id ?: it.imageBase64?.hashCode()?.toString() ?: it.text.hashCode().toString() }
                                ) { msg ->
                                    val isVideo = isVideoMessage(msg)
                                    val b64 = msg.imageBase64
                                    if (isVideo && b64.isNullOrBlank()) {
                                        val linkUrl = remember(msg.text) {
                                            LinkUtils.extractDetectedLinks(msg.text.orEmpty()).firstOrNull()?.normalizedUrl
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = cardSurface,
                                            border = BorderStroke(1.dp, tokens.borderArchitectural),
                                            onClick = {
                                                haptics.lightTap()
                                                if (linkUrl != null) {
                                                    LinkUtils.openUrlInCustomTab(context, linkUrl, tokens.canvasBase)
                                                } else if (onJumpToMessage != null && !msg.id.isNullOrBlank()) {
                                                    onDismiss()
                                                    onJumpToMessage(msg.id.orEmpty())
                                                }
                                            },
                                            modifier = Modifier.aspectRatio(1f)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                                    modifier = Modifier.padding(8.dp)
                                                ) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier
                                                            .size(40.dp)
                                                            .background(iconWellColor, CircleShape)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.PlayArrow,
                                                            contentDescription = "Video message",
                                                            tint = tokens.textPrimary,
                                                            modifier = Modifier.size(22.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = "VIDEO",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = tokens.textSecondary
                                                    )
                                                }
                                            }
                                        }
                                    } else if (!b64.isNullOrBlank()) {
                                        val bitmap = remember(b64) {
                                            runCatching {
                                                val bytes = Base64.decode(b64, Base64.DEFAULT)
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
                                                    .clip(RoundedCornerShape(12.dp))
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
                                    } else {
                                        val remoteUrl = remember(msg.text) {
                                            extractRemoteImageUrl(msg.text.orEmpty())
                                        }
                                        if (remoteUrl != null) {
                                            val request = remember(remoteUrl, context) {
                                                ImageRequest.Builder(context)
                                                    .data(remoteUrl)
                                                    .size(360)
                                                    .scale(Scale.FILL)
                                                    .memoryCachePolicy(CachePolicy.ENABLED)
                                                    .diskCachePolicy(CachePolicy.ENABLED)
                                                    .crossfade(120)
                                                    .build()
                                            }
                                            AsyncImage(
                                                model = request,
                                                contentDescription = "Shared photo from ${msg.senderName.orEmpty()}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .aspectRatio(1f)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable {
                                                        haptics.lightTap()
                                                        onOpenRemotePhoto?.invoke(
                                                            remoteUrl,
                                                            msg.senderName.orEmpty()
                                                        )
                                                    }
                                            )
                                        }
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
                                subtitle = "Web links shared in this chat will appear here.",
                                iconWellColor = iconWellColor
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(
                                    items = linkItems,
                                    key = { it.key },
                                    contentType = { "gallery_link_row" }
                                ) { item ->
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = cardSurface,
                                        border = BorderStroke(1.dp, tokens.borderArchitectural),
                                        onClick = {
                                            haptics.lightTap()
                                            LinkUtils.openUrlInCustomTab(
                                                context = context,
                                                rawUrl = item.url,
                                                toolbarColor = tokens.canvasBase
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(14.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(iconWellColor),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Link,
                                                    contentDescription = null,
                                                    tint = tokens.textPrimary,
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
                                                    color = tokens.textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${item.senderName} • ${item.timeLabel}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = tokens.textSecondary
                                                )
                                            }
                                            if (onJumpToMessage != null && item.messageId.isNotBlank()) {
                                                IconButton(
                                                    onClick = {
                                                        haptics.lightTap()
                                                        onDismiss()
                                                        onJumpToMessage(item.messageId)
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.NorthEast,
                                                        contentDescription = "Jump to message",
                                                        tint = tokens.textSecondary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ChatGalleryTab.DOCS -> {
                        if (docItems.isEmpty()) {
                            GalleryEmptyState(
                                icon = Icons.Rounded.Description,
                                title = "No shared documents yet",
                                subtitle = "Files and document links shared in this chat will appear here.",
                                iconWellColor = iconWellColor
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(
                                    items = docItems,
                                    key = { it.key },
                                    contentType = { "gallery_doc_row" }
                                ) { doc ->
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = cardSurface,
                                        border = BorderStroke(1.dp, tokens.borderArchitectural),
                                        onClick = {
                                            haptics.lightTap()
                                            if (doc.url != null) {
                                                LinkUtils.openUrlInCustomTab(
                                                    context = context,
                                                    rawUrl = doc.url,
                                                    toolbarColor = tokens.canvasBase
                                                )
                                            } else if (onJumpToMessage != null && doc.messageId.isNotBlank()) {
                                                onDismiss()
                                                onJumpToMessage(doc.messageId)
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(14.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(iconWellColor),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Description,
                                                    contentDescription = null,
                                                    tint = tokens.textPrimary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = doc.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = tokens.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = doc.subtitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = tokens.textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (onJumpToMessage != null && doc.messageId.isNotBlank()) {
                                                IconButton(
                                                    onClick = {
                                                        haptics.lightTap()
                                                        onDismiss()
                                                        onJumpToMessage(doc.messageId)
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.NorthEast,
                                                        contentDescription = "Jump to document message",
                                                        tint = tokens.textSecondary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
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
                                subtitle = "Voice messages from this chat will appear here.",
                                iconWellColor = iconWellColor
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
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
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = cardSurface,
                                        border = BorderStroke(
                                            width = if (isThis) 1.5.dp else 1.dp,
                                            color = if (isThis) tokens.accentBlue else tokens.borderArchitectural
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                        ) {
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
                                                        color = tokens.onAccent,
                                                        strokeWidth = 2.dp,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                        contentDescription = if (isPlaying) "Pause" else "Play",
                                                        tint = tokens.onAccent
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
                                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                                fontWeight = FontWeight.Bold,
                                                color = if (isThis) tokens.textPrimary else tokens.textSecondary
                                            )
                                            if (onJumpToMessage != null && msgId.isNotBlank()) {
                                                IconButton(
                                                    onClick = {
                                                        haptics.lightTap()
                                                        onDismiss()
                                                        onJumpToMessage(msgId)
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.NorthEast,
                                                        contentDescription = "Jump to voice message",
                                                        tint = tokens.textSecondary,
                                                        modifier = Modifier.size(18.dp)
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
    }
}

@Composable
private fun GalleryEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconWellColor: Color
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
                .background(iconWellColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tokens.textPrimary,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Bold
            ),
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
