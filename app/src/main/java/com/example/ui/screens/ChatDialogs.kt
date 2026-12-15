package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.Conversation
import com.example.data.model.Message
import com.example.data.model.UserProfile
import com.example.ui.components.Motion
import com.example.ui.components.UserAvatar
import com.example.ui.components.iosPressEffect
import com.example.ui.components.rememberIosHaptics
import kotlinx.coroutines.launch

@Composable
fun PhotoLightboxDialog(
    bitmap: Bitmap,
    senderName: String,
    caption: String,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val offsetY = remember { Animatable(0f) }
    val enterScale = remember { Animatable(0.85f) }
    val velocityTracker = remember { VelocityTracker() }
    val reduceMotion = com.example.ui.components.LocalReduceMotion.current

    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (reduceMotion) {
            enterScale.snapTo(1f)
        } else {
            enterScale.animateTo(1f, animationSpec = Motion.defaultSpring())
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val bgAlpha = (1f - (offsetY.value / 600f)).coerceIn(0.12f, 0.95f)
                    drawRect(Color.Black.copy(alpha = bgAlpha))
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { velocityTracker.resetTracking() },
                        onDragEnd = {
                            val vY = velocityTracker.calculateVelocity().y
                            val shouldDismiss = offsetY.value > 120.dp.toPx() || vY > 800f
                            scope.launch {
                                if (shouldDismiss) {
                                    offsetY.animateTo(
                                        targetValue = 1600f,
                                        initialVelocity = vY.coerceAtLeast(0f),
                                        animationSpec = Motion.DefaultFloat
                                    )
                                    onDismiss()
                                } else {
                                    offsetY.animateTo(
                                        targetValue = 0f,
                                        animationSpec = Motion.BouncyFloat
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                offsetY.animateTo(0f, animationSpec = Motion.BouncyFloat)
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val nextY = (offsetY.value + dragAmount.y).coerceAtLeast(0f)
                            scope.launch {
                                offsetY.snapTo(nextY)
                            }
                        }
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val y = offsetY.value
                        val dragScale = (1f - (y / 2400f)).coerceIn(0.82f, 1f)
                        val totalScale = dragScale * enterScale.value
                        translationY = y
                        scaleX = totalScale
                        scaleY = totalScale
                    },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = caption.ifBlank { "Shared photo preview" },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 72.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        alpha = (1f - (offsetY.value / 600f)).coerceIn(0.12f, 0.95f)
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = senderName,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.16f)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.iosPressEffect()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close photo preview",
                            tint = Color.White
                        )
                    }
                }
            }

            if (caption.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 24.dp, vertical = 32.dp)
                        .graphicsLayer {
                            alpha = (1f - (offsetY.value / 600f)).coerceIn(0.12f, 0.95f)
                        }
                ) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CreatePollDialog(
    onDismiss: () -> Unit,
    onCreatePoll: (question: String, options: List<String>) -> Unit
) {
    val haptics = rememberIosHaptics()
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }

    val validOptions = options.map { it.trim() }.filter { it.isNotEmpty() }
    val canSubmit = question.trim().isNotEmpty() && validOptions.size >= 2

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.extraLarge
                )
        ) {
            Column(modifier = Modifier.padding(22.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "New Poll",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close poll dialog")
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it.take(200) },
                    label = { Text("Ask a question") },
                    placeholder = { Text("Where should we meet?") },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("poll_question_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                options.forEachIndexed { idx, value ->
                    OutlinedTextField(
                        value = value,
                        onValueChange = { options[idx] = it.take(80) },
                        label = { Text("Option ${idx + 1}") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    )
                }

                if (options.size < 6) {
                    TextButton(onClick = {
                        haptics.lightTap()
                        options.add("")
                    }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Option")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = {
                        haptics.lightTap()
                        onDismiss()
                    }) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            haptics.success()
                            onCreatePoll(question.trim(), validOptions)
                        },
                        enabled = canSubmit,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("send_poll_button")
                    ) {
                        Text("Post Poll")
                    }
                }
            }
        }
    }
}

@Composable
fun GroupInfoDialog(
    conversation: Conversation,
    allPeople: List<UserProfile>,
    currentUserId: String,
    onDismiss: () -> Unit,
    onUpdateGroupInfo: (title: String, topic: String) -> Unit,
    onAddMembers: (List<UserProfile>) -> Unit,
    onLeaveGroup: () -> Unit,
    onDeleteChannel: (() -> Unit)? = null,
    photoMessages: List<Message> = emptyList(),
    onOpenPhoto: (Bitmap, String, String) -> Unit = { _, _, _ -> },
    onTogglePin: () -> Unit = {},
    onToggleMute: () -> Unit = {}
) {
    val haptics = rememberIosHaptics()
    var title by remember(conversation.id) { mutableStateOf(conversation.title.orEmpty()) }
    var topic by remember(conversation.id) { mutableStateOf(conversation.topic.orEmpty()) }
    var showAddMembers by remember { mutableStateOf(false) }
    var confirmDeleteChannel by remember { mutableStateOf(false) }
    val selectedToAdd = remember { mutableStateListOf<String>() }

    val memberIds = remember(conversation.members) {
        conversation.members.orEmpty().filter { it.isNotBlank() }.distinct()
    }
    val nonMembers = remember(allPeople, memberIds) {
        allPeople
            .filter { person ->
                val uid = person.userId.orEmpty()
                uid.isNotBlank() && uid !in memberIds
            }
            .distinctBy { it.userId.orEmpty() }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.extraLarge
                )
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (showAddMembers) "Add Members" else "Group Info",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close info")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (!showAddMembers) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(80) },
                        label = { Text("Group Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it.take(160) },
                        label = { Text("Description") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            haptics.success()
                            onUpdateGroupInfo(title, topic)
                        },
                        enabled = title.trim().isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.onBackground,
                            contentColor = MaterialTheme.colorScheme.background
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save")
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    val isPinned = conversation.isPinnedBy(currentUserId)
                    val isMuted = conversation.isMutedBy(currentUserId)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                haptics.selectionTick()
                                onTogglePin()
                            },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isPinned) "Unpin" else "Pin", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                haptics.selectionTick()
                                onToggleMute()
                            },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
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

                    if (photoMessages.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        SharedPhotosStrip(
                            photoMessages = photoMessages,
                            onOpenPhoto = onOpenPhoto
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Members (${memberIds.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (nonMembers.isNotEmpty()) {
                            TextButton(onClick = { showAddMembers = true }) {
                                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Invite")
                            }
                        }
                    }

                    LazyColumn(modifier = Modifier.heightIn(max = 170.dp)) {
                        items(memberIds, key = { it }, contentType = { "group_member" }) { uid ->
                            val name = conversation.participantNames?.get(uid) ?: "Member"
                            val photo = conversation.participantPhotos?.get(uid)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(name = name, photoUrl = photo, size = 34.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = if (uid == currentUserId) "$name (You)" else name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }

                    if (memberIds.size > 1) {
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = {
                                haptics.impactMedium()
                                onLeaveGroup()
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Leave Group")
                        }
                    }

                    if (conversation.createdBy == currentUserId && onDeleteChannel != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        if (!confirmDeleteChannel) {
                            OutlinedButton(
                                onClick = {
                                    haptics.lightTap()
                                    confirmDeleteChannel = true
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("delete_channel_button")
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Delete Group")
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(
                                    onClick = {
                                        haptics.lightTap()
                                        confirmDeleteChannel = false
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Keep")
                                }
                                OutlinedButton(
                                    onClick = {
                                        haptics.impactMedium()
                                        onDeleteChannel()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("confirm_delete_channel_button")
                                ) {
                                    Text("Delete", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
                        items(nonMembers, key = { it.userId.orEmpty() }, contentType = { "invite_member" }) { person ->
                            val uid = person.userId.orEmpty()
                            val displayName = person.displayName.orEmpty().ifBlank { "Member" }
                            val handle = person.handle.orEmpty()
                            val selected = uid in selectedToAdd
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        haptics.selectionTick()
                                        if (selected) selectedToAdd.remove(uid)
                                        else selectedToAdd.add(uid)
                                    }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(name = displayName, photoUrl = person.photoUrl, size = 38.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(displayName, style = MaterialTheme.typography.titleSmall)
                                    if (handle.isNotBlank()) {
                                        Text("@$handle", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Icon(
                                    imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = {
                            haptics.lightTap()
                            showAddMembers = false
                        }) {
                            Text("Back")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                haptics.success()
                                val chosen = nonMembers.filter { it.userId in selectedToAdd }
                                onAddMembers(chosen)
                                selectedToAdd.clear()
                                showAddMembers = false
                            },
                            enabled = selectedToAdd.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Add Selected")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GroupCallMemberPickerDialog(
    conversation: Conversation,
    currentUserId: String,
    isVideoCall: Boolean,
    onDismiss: () -> Unit,
    onSelectMember: (memberId: String, memberName: String, memberPhoto: String?) -> Unit
) {
    val haptics = rememberIosHaptics()
    val callableMemberIds = remember(conversation.members, currentUserId) {
        conversation.members.orEmpty().filter { it.isNotBlank() && it != currentUserId }.distinct()
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.extraLarge
                )
        ) {
            Column(modifier = Modifier.padding(22.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isVideoCall) "Video Call" else "Voice Call",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close call picker")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Select a group member to call",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))

                if (callableMemberIds.isEmpty()) {
                    Text(
                        text = "Add another member to this group first to place a call.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                        items(callableMemberIds, key = { it }, contentType = { "callable_member" }) { memberId ->
                            val memberName = conversation.participantNames?.get(memberId) ?: "Member"
                            val memberPhoto = conversation.participantPhotos?.get(memberId)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        haptics.lightTap()
                                        onSelectMember(memberId, memberName, memberPhoto)
                                    }
                                    .padding(vertical = 10.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(name = memberName, photoUrl = memberPhoto, size = 40.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = memberName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = if (isVideoCall) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                    contentDescription = "Call $memberName",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}
