package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Message
import com.example.data.model.UserProfile
import com.example.data.model.toMillisSafe
import com.example.privacy.MessageReminderRecord
import com.example.privacy.ScheduledMessageRecord
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatMessageClock
import com.example.ui.components.rememberIosHaptics
import com.example.ui.theme.LocalGlassTokens
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class SchedulePresetOption(
    val label: String,
    val detail: String,
    val timeMs: Long
)

fun buildSchedulePresets(nowMs: Long = System.currentTimeMillis()): List<SchedulePresetOption> {
    val fmt = SimpleDateFormat("EEE, h:mm a", Locale.getDefault())
    val in15 = nowMs + 15L * 60_000L
    val in1h = nowMs + 60L * 60_000L
    val tonight = Calendar.getInstance().apply {
        timeInMillis = nowMs
        set(Calendar.HOUR_OF_DAY, 20)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        if (timeInMillis <= nowMs + 5L * 60_000L) add(Calendar.DAY_OF_YEAR, 1)
    }.timeInMillis
    val tomorrow9 = Calendar.getInstance().apply {
        timeInMillis = nowMs
        add(Calendar.DAY_OF_YEAR, 1)
        set(Calendar.HOUR_OF_DAY, 9)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    return listOf(
        SchedulePresetOption("In 15 minutes", fmt.format(Date(in15)), in15),
        SchedulePresetOption("In 1 hour", fmt.format(Date(in1h)), in1h),
        SchedulePresetOption("Tonight, 8:00 PM", fmt.format(Date(tonight)), tonight),
        SchedulePresetOption("Tomorrow, 9:00 AM", fmt.format(Date(tomorrow9)), tomorrow9)
    )
}

fun formatScheduleTimestamp(timeMs: Long): String {
    if (timeMs <= 0L) return "Soon"
    val now = System.currentTimeMillis()
    val diffMin = ((timeMs - now) / 60_000L)
    val clockFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
    val fullFmt = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
    val targetCal = Calendar.getInstance().apply { timeInMillis = timeMs }
    val nowCal = Calendar.getInstance().apply { timeInMillis = now }
    return when {
        diffMin <= 0 -> "Due now"
        diffMin < 60 -> "In ${diffMin}m (${clockFmt.format(Date(timeMs))})"
        targetCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
            targetCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR) ->
            "Today, ${clockFmt.format(Date(timeMs))}"
        else -> fullFmt.format(Date(timeMs))
    }
}

/**
 * Extracts active @mention query right at the end of draftText (null if not mentioning).
 */
fun extractActiveMentionQuery(text: String): String? {
    val idx = text.lastIndexOf('@')
    if (idx < 0) return null
    if (idx > 0 && !text[idx - 1].isWhitespace()) return null
    val tail = text.substring(idx + 1)
    if (tail.any { it.isWhitespace() || it == '\n' }) return null
    return tail
}

/**
 * Replaces the active trailing @query with "@handle ".
 */
fun applyMentionSelection(text: String, handle: String): String {
    val idx = text.lastIndexOf('@')
    if (idx < 0) return "$text@$handle "
    return text.substring(0, idx) + "@$handle "
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleTimePickerDialog(
    title: String,
    confirmHint: String,
    previewText: String?,
    onSelectTime: (Long) -> Unit,
    onDismiss: () -> Unit,
    onClear: (() -> Unit)? = null
) {
    val tokens = LocalGlassTokens.current
    val haptics = rememberIosHaptics()
    val presets = remember { buildSchedulePresets() }
    var showCustomClock by remember { mutableStateOf(false) }

    if (showCustomClock) {
        val defaultCal = remember {
            Calendar.getInstance().apply { add(Calendar.HOUR_OF_DAY, 1) }
        }
        val pickerState = rememberTimePickerState(
            initialHour = defaultCal.get(Calendar.HOUR_OF_DAY),
            initialMinute = defaultCal.get(Calendar.MINUTE),
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showCustomClock = false },
            containerColor = tokens.surfaceElevated,
            titleContentColor = tokens.textPrimary,
            textContentColor = tokens.textPrimary,
            title = { Text("Pick a time", fontWeight = FontWeight.SemiBold) },
            text = {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                    TimePicker(state = pickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        haptics.selectionTick()
                        val cal = Calendar.getInstance().apply {
                            set(Calendar.HOUR_OF_DAY, pickerState.hour)
                            set(Calendar.MINUTE, pickerState.minute)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                            if (timeInMillis <= System.currentTimeMillis() + 30_000L) {
                                add(Calendar.DAY_OF_YEAR, 1)
                            }
                        }
                        showCustomClock = false
                        onSelectTime(cal.timeInMillis)
                    },
                    modifier = Modifier.testTag("schedule_custom_confirm_button")
                ) {
                    Text(confirmHint, color = tokens.textPrimary, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomClock = false }) {
                    Text("Back", color = tokens.textSecondary)
                }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surfaceElevated,
        titleContentColor = tokens.textPrimary,
        textContentColor = tokens.textPrimary,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = tokens.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, fontWeight = FontWeight.SemiBold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!previewText.isNullOrBlank()) {
                    Text(
                        text = "\"${previewText.take(80)}\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                presets.forEach { preset ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                haptics.selectionTick()
                                onSelectTime(preset.timeMs)
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = preset.detail,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = tokens.textSecondary
                        )
                    }
                }
                HorizontalDivider(
                    thickness = 0.6.dp,
                    color = tokens.borderArchitectural,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            haptics.lightTap()
                            showCustomClock = true
                        }
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                        .testTag("schedule_pick_custom_time_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Choose custom time…",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.textPrimary
                    )
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        },
        confirmButton = {
            if (onClear != null) {
                TextButton(
                    onClick = {
                        haptics.lightTap()
                        onClear()
                    }
                ) {
                    Text("Clear", color = tokens.textPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.textSecondary)
            }
        }
    )
}

@Composable
fun ScheduledMessagesCompactBar(
    count: Int,
    nextTimeMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    AnimatedVisibility(
        visible = count > 0,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 3.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(tokens.surfaceElevated)
                .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(14.dp))
                .defaultMinSize(minHeight = 48.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("scheduled_messages_bar")
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = "Scheduled messages",
                tint = tokens.textPrimary,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (count == 1) "1 scheduled message" else "$count scheduled messages",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = tokens.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = formatScheduleTimestamp(nextTimeMs),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = tokens.textSecondary
            )
        }
    }
}

@Composable
fun ActiveRemindersBanner(
    reminders: List<MessageReminderRecord>,
    onJumpToMessage: (String) -> Unit,
    onDismissReminder: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val next = reminders.firstOrNull() ?: return
    val isDue = next.remindAtMs <= System.currentTimeMillis()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .background(if (isDue) tokens.accentBlue else tokens.surfaceElevated)
            .clickable { onJumpToMessage(next.messageId) }
            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
            .testTag("active_reminder_banner")
    ) {
        Icon(
            imageVector = Icons.Rounded.Alarm,
            contentDescription = "Message reminder",
            tint = if (isDue) tokens.onAccent else tokens.textPrimary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isDue) "Reminder due • ${next.senderName}" else "Reminder • ${formatScheduleTimestamp(next.remindAtMs)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = if (isDue) tokens.onAccent else tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (next.previewText.isNotBlank()) {
                Text(
                    text = next.previewText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isDue) tokens.onAccent.copy(alpha = 0.78f) else tokens.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(
            onClick = { onDismissReminder(next.id) },
            modifier = Modifier.testTag("dismiss_reminder_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss reminder",
                tint = if (isDue) tokens.onAccent else tokens.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduledMessagesSheet(
    items: List<ScheduledMessageRecord>,
    onSendNow: (ScheduledMessageRecord) -> Unit,
    onReschedule: (ScheduledMessageRecord) -> Unit,
    onCancel: (ScheduledMessageRecord) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val haptics = rememberIosHaptics()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = tokens.surfaceElevated,
        contentColor = tokens.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Scheduled messages",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = tokens.textPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Tap Send now or adjust the time anytime.",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary
            )
            Spacer(modifier = Modifier.height(14.dp))
            if (items.isEmpty()) {
                Text(
                    text = "No scheduled messages for this chat.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.heightIn(max = 360.dp)
                ) {
                    items(items = items, key = { it.id }) { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(tokens.canvasBase)
                                .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(16.dp))
                                .padding(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = formatScheduleTimestamp(item.scheduledForMs),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.textPrimary
                                )
                                IconButton(
                                    onClick = {
                                        haptics.lightTap()
                                        onCancel(item)
                                    },
                                    modifier = Modifier.testTag("scheduled_cancel_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Cancel scheduled message",
                                        tint = tokens.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = item.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textPrimary,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    shape = CircleShape,
                                    color = tokens.accentBlue,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            haptics.success()
                                            onSendNow(item)
                                        }
                                        .testTag("scheduled_send_now_${item.id}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = null,
                                            tint = tokens.onAccent,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Send now",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = tokens.onAccent
                                        )
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(CircleShape)
                                        .border(1.dp, tokens.borderArchitectural, CircleShape)
                                        .clickable {
                                            haptics.lightTap()
                                            onReschedule(item)
                                        }
                                        .testTag("scheduled_reschedule_${item.id}")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    ) {
                                        Text(
                                            text = "Reschedule",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = tokens.textPrimary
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

@Composable
fun MentionAutocompleteStrip(
    query: String,
    candidates: List<UserProfile>,
    onSelect: (UserProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val haptics = rememberIosHaptics()
    val filtered = remember(query, candidates) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) candidates.take(8)
        else candidates.filter {
            it.displayName.orEmpty().lowercase().contains(q) ||
                it.handle.orEmpty().lowercase().contains(q)
        }.take(8)
    }

    AnimatedVisibility(
        visible = filtered.isNotEmpty(),
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(tokens.canvasBase)
                .testTag("mention_autocomplete_strip")
        ) {
            items(
                items = filtered,
                key = { it.userId ?: it.id ?: it.hashCode().toString() }
            ) { person ->
                val personKey = person.userId ?: person.id ?: person.hashCode().toString()
                val displayName = person.displayName.orEmpty().ifBlank { "Member" }
                val handle = person.handle.orEmpty().removePrefix("@")
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(CircleShape)
                        .background(tokens.surfaceElevated)
                        .border(1.dp, tokens.borderArchitectural, CircleShape)
                        .clickable {
                            haptics.selectionTick()
                            onSelect(person)
                        }
                        .padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp)
                        .testTag("mention_chip_$personKey")
                ) {
                    UserAvatar(
                        name = displayName,
                        photoUrl = person.photoUrl,
                        size = 28.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.textPrimary,
                            maxLines = 1
                        )
                        if (handle.isNotBlank()) {
                            Text(
                                text = "@$handle",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = tokens.textSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MultiSelectTopBar(
    selectedCount: Int,
    canDeleteAll: Boolean,
    onCopy: () -> Unit,
    onStar: () -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .background(tokens.canvasBase)
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .testTag("multi_select_action_bar")
    ) {
        IconButton(
            onClick = onCancel,
            modifier = Modifier.testTag("multi_select_cancel_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Cancel selection",
                tint = tokens.textPrimary
            )
        }
        Text(
            text = "$selectedCount selected",
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = tokens.textPrimary,
            modifier = Modifier
                .weight(1f)
                .padding(start = 6.dp)
        )
        IconButton(
            onClick = onCopy,
            enabled = selectedCount > 0,
            modifier = Modifier.testTag("multi_select_copy_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = "Copy selected",
                tint = tokens.textPrimary
            )
        }
        IconButton(
            onClick = onStar,
            enabled = selectedCount > 0,
            modifier = Modifier.testTag("multi_select_star_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = "Star selected",
                tint = tokens.textPrimary
            )
        }
        if (canDeleteAll) {
            IconButton(
                onClick = onDelete,
                enabled = selectedCount > 0,
                modifier = Modifier.testTag("multi_select_delete_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Delete selected",
                    tint = tokens.textPrimary
                )
            }
        }
    }
}

@Composable
fun UnreadDividerBanner(
    unreadCount: Int,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("unread_messages_divider")
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), thickness = 0.8.dp, color = tokens.borderArchitectural)
        Surface(
            shape = CircleShape,
            color = tokens.accentBlue,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Text(
                text = if (unreadCount == 1) "1 unread message" else "$unreadCount unread messages",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = tokens.onAccent,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
        HorizontalDivider(modifier = Modifier.weight(1f), thickness = 0.8.dp, color = tokens.borderArchitectural)
    }
}

@Composable
fun ReplyThreadChip(
    replyCount: Int,
    isOwnMessage: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val fg = if (isOwnMessage) tokens.onOutgoingBubble else tokens.textPrimary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag("reply_thread_chip")
    ) {
        Icon(
            imageVector = Icons.Rounded.Forum,
            contentDescription = null,
            tint = fg.copy(alpha = 0.82f),
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = if (replyCount == 1) "1 reply" else "$replyCount replies",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = fg.copy(alpha = 0.90f)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReplyThreadPreviewSheet(
    rootMessage: Message,
    replies: List<Message>,
    onJumpToMessage: (String) -> Unit,
    onReplyToRoot: (Message) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val haptics = rememberIosHaptics()
    val orderedReplies = remember(replies) {
        replies.sortedBy { it.createdAt?.toMillisSafe() ?: 0L }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = tokens.surfaceElevated,
        contentColor = tokens.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Forum,
                    contentDescription = null,
                    tint = tokens.textPrimary,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Reply thread",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (orderedReplies.size == 1) "1 reply" else "${orderedReplies.size} replies",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = tokens.textSecondary
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            // Root message card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(tokens.canvasBase)
                    .border(1.dp, tokens.borderArchitectural, RoundedCornerShape(16.dp))
                    .clickable {
                        val id = rootMessage.id.orEmpty()
                        if (id.isNotBlank()) {
                            onDismiss()
                            onJumpToMessage(id)
                        }
                    }
                    .padding(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = rootMessage.senderName.orEmpty().ifBlank { "Member" },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.textPrimary
                    )
                    Icon(
                        imageVector = Icons.Rounded.NorthEast,
                        contentDescription = "Jump to original message",
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = RichMessageMedia.formatCompactPreviewText(rootMessage.text)
                        .ifBlank { "Media message" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textPrimary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = 0.6.dp, color = tokens.borderArchitectural)
            Spacer(modifier = Modifier.height(12.dp))

            if (orderedReplies.isEmpty()) {
                Text(
                    text = "No replies yet. Start the thread below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 300.dp)
                ) {
                    items(items = orderedReplies, key = { it.id ?: it.hashCode().toString() }) { reply ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(tokens.canvasBase)
                                .border(0.8.dp, tokens.borderArchitectural, RoundedCornerShape(14.dp))
                                .clickable {
                                    val id = reply.id.orEmpty()
                                    if (id.isNotBlank()) {
                                        haptics.lightTap()
                                        onDismiss()
                                        onJumpToMessage(id)
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = reply.senderName.orEmpty().ifBlank { "Member" },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tokens.textPrimary
                                    )
                                    Text(
                                        text = formatMessageClock(reply.createdAt),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = tokens.textSecondary
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = RichMessageMedia.formatCompactPreviewText(reply.text)
                                        .ifBlank { "Media message" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.NorthEast,
                                contentDescription = "Jump to reply",
                                tint = tokens.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                shape = CircleShape,
                color = tokens.accentBlue,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(CircleShape)
                    .clickable {
                        haptics.lightTap()
                        onDismiss()
                        onReplyToRoot(rootMessage)
                    }
                    .testTag("thread_reply_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Reply,
                        contentDescription = null,
                        tint = tokens.onAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Reply in thread",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.onAccent
                    )
                }
            }
        }
    }
}
