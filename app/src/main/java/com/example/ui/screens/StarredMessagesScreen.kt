package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Message
import com.example.privacy.StarredMessageRecord
import com.example.privacy.StarredMessagesStore
import com.example.privacy.filterStarredMessages
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.PlusJakartaSansFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class StarredFilter(val label: String) {
    ALL("All"),
    TEXT("Text"),
    MEDIA("Media"),
    LINKS("Links"),
    VOICE("Voice")
}

private val URL_HINT_REGEX = Regex("https?://\\S+|www\\.\\S+", RegexOption.IGNORE_CASE)

private fun StarredMessageRecord.matchesFilter(filter: StarredFilter): Boolean = when (filter) {
    StarredFilter.ALL -> true
    StarredFilter.MEDIA -> messageType == Message.TYPE_IMAGE
    StarredFilter.VOICE -> messageType == Message.TYPE_AUDIO
    StarredFilter.LINKS -> URL_HINT_REGEX.containsMatchIn(text)
    StarredFilter.TEXT -> messageType != Message.TYPE_IMAGE &&
        messageType != Message.TYPE_AUDIO &&
        !URL_HINT_REGEX.containsMatchIn(text)
}

@Composable
fun StarredMessagesScreen(
    onOpenConversation: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val tokens = LocalGlassTokens.current
    val haptics = rememberIosHaptics()
    var query by remember { mutableStateOf("") }
    var selectedFilterName by rememberSaveable { mutableStateOf(StarredFilter.ALL.name) }
    val selectedFilter = remember(selectedFilterName) { StarredFilter.valueOf(selectedFilterName) }

    val cardSurface = if (tokens.isOled) {
        Color(0xFF0A0A0A)
    } else if (tokens.isDark) {
        tokens.surfaceElevated
    } else {
        Color(0xFFFFFFFF)
    }
    val iconWellColor = if (tokens.isOled) {
        Color(0xFF161616)
    } else if (tokens.isDark) {
        Color(0xFF262626)
    } else {
        Color(0xFFF2F2F2)
    }

    LaunchedEffect(Unit) {
        StarredMessagesStore.ensureLoaded(context)
    }

    val allStarred by StarredMessagesStore.items.collectAsStateWithLifecycle()
    val queryFiltered = remember(allStarred, query) {
        filterStarredMessages(allStarred, query)
    }
    val filtered = remember(queryFiltered, selectedFilter) {
        queryFiltered.filter { it.matchesFilter(selectedFilter) }
    }
    val filterCounts = remember(allStarred) {
        StarredFilter.entries.associateWith { filter ->
            allStarred.count { it.matchesFilter(filter) }
        }
    }
    val dateFormat = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.canvasBase)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    haptics.lightTap()
                    onBack()
                },
                modifier = Modifier.testTag("starred_messages_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = tokens.textPrimary
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Starred messages",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        letterSpacing = (-0.5).sp
                    ),
                    color = tokens.textPrimary
                )
                Text(
                    text = if (allStarred.isEmpty()) "No bookmarks yet"
                    else "${allStarred.size} saved",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = tokens.textSecondary
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = tokens.borderArchitectural)

        if (allStarred.isNotEmpty()) {
            val searchBg = when {
                tokens.isOled -> Color(0xFF000000)
                tokens.isDark -> Color(0xFF0D0D0D)
                else -> Color(0xFFEEEEEE)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(searchBg)
                    .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search starred messages…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
                        cursorBrush = SolidColor(tokens.accentBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("starred_messages_search_input")
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { query = "" },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = tokens.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Monochrome filter pills with tabular counts and 48.dp min touch targets
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
            ) {
                items(
                    items = StarredFilter.entries,
                    key = { it.name }
                ) { filter ->
                    val selected = selectedFilter == filter
                    val count = filterCounts[filter] ?: 0
                    val pillBg = if (selected) tokens.accentBlue else cardSurface
                    val pillBorder = if (selected) tokens.accentBlue else tokens.borderArchitectural
                    val contentColor = if (selected) tokens.onAccent else tokens.textSecondary

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                haptics.selectionTick()
                                selectedFilterName = filter.name
                            }
                            .testTag("starred_filter_${filter.name.lowercase()}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(pillBg)
                                .border(1.dp, pillBorder, RoundedCornerShape(999.dp))
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = contentColor
                            )
                            if (count > 0) {
                                Text(
                                    text = count.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = contentColor.copy(alpha = if (selected) 0.86f else 0.72f)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(cardSurface)
                        .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(20.dp))
                        .padding(horizontal = 24.dp, vertical = 32.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(iconWellColor)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.StarOutline,
                            contentDescription = null,
                            tint = tokens.textPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = if (query.isNotBlank() || selectedFilter != StarredFilter.ALL) {
                            "No matching bookmarks"
                        } else {
                            "No starred messages yet"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = tokens.textPrimary
                    )
                    Text(
                        text = if (query.isNotBlank() || selectedFilter != StarredFilter.ALL) {
                            "Try another search or switch back to All."
                        } else {
                            "Long-press any message in a chat and tap Star to keep it here."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = filtered,
                    key = { it.uniqueKey },
                    contentType = { "starred_message_card" }
                ) { record ->
                    val typeIcon = when {
                        record.messageType == Message.TYPE_IMAGE -> Icons.Outlined.Image
                        record.messageType == Message.TYPE_AUDIO -> Icons.Outlined.Mic
                        record.messageType == Message.TYPE_POLL -> Icons.Outlined.Poll
                        URL_HINT_REGEX.containsMatchIn(record.text) -> Icons.Outlined.Link
                        else -> Icons.Outlined.ChatBubbleOutline
                    }
                    val label = when {
                        record.text.isNotBlank() -> record.text
                        record.messageType == Message.TYPE_IMAGE -> "Photo"
                        record.messageType == Message.TYPE_AUDIO -> "Voice message"
                        record.messageType == Message.TYPE_POLL -> "Poll"
                        else -> "Message"
                    }
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(cardSurface)
                            .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(18.dp))
                            .clickable {
                                haptics.lightTap()
                                onOpenConversation(record.conversationId)
                            }
                            .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(iconWellColor)
                        ) {
                            Icon(
                                imageVector = typeIcon,
                                contentDescription = null,
                                tint = tokens.textPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = record.conversationTitle,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = tokens.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Text(
                                    text = "· ${record.senderName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textPrimary,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (record.starredAtMs > 0L) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Saved ${dateFormat.format(Date(record.starredAtMs))}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = tokens.textSecondary
                                )
                            }
                        }
                        if (record.text.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    haptics.selectionTick()
                                    clipboard.setText(AnnotatedString(record.text))
                                    Toast.makeText(context, "Message copied", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Copy message",
                                    tint = tokens.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                haptics.lightTap()
                                StarredMessagesStore.remove(
                                    context,
                                    record.conversationId,
                                    record.messageId
                                )
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("unstar_message_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "Remove star",
                                tint = tokens.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
