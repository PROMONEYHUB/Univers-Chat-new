package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.Conversation
import com.example.data.model.Message
import com.example.data.model.UserProfile
import com.example.ui.components.ImageUtils
import com.example.ui.components.Motion
import com.example.ui.components.UserAvatar
import com.example.ui.components.iosPressEffect
import com.example.ui.components.rememberIosHaptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    onUpdateGroupInfo: (title: String, topic: String, photoUrl: String?) -> Unit,
    onAddMembers: (List<UserProfile>) -> Unit,
    onRemoveMember: (targetUserId: String) -> Unit,
    onSetAdmin: (targetUserId: String, makeAdmin: Boolean) -> Unit,
    onLeaveGroup: (nextAdminUserId: String?) -> Unit,
    onLookupUsername: ((String, (UserProfile?, String?) -> Unit) -> Unit)? = null,
    photoMessages: List<Message> = emptyList(),
    onOpenPhoto: (Bitmap, String, String) -> Unit = { _, _, _ -> },
    onTogglePin: () -> Unit = {},
    onToggleMute: () -> Unit = {},
    onOpenGallery: (() -> Unit)? = null,
    disappearingDurationMs: Long? = null,
    onOpenDisappearing: (() -> Unit)? = null,
    onOpenWallpaper: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberIosHaptics()
    var title by remember(conversation.id, conversation.name, conversation.title) {
        mutableStateOf(conversation.resolvedGroupName())
    }
    var topic by remember(conversation.id, conversation.topic) {
        mutableStateOf(conversation.topic.orEmpty())
    }
    var photoUrl by remember(conversation.id, conversation.photoUrl) {
        mutableStateOf(conversation.resolvedGroupPhotoUrl())
    }
    var showAddMembers by remember { mutableStateOf(false) }
    var showSelectNextAdmin by remember { mutableStateOf(false) }
    var selectedNextAdminId by remember { mutableStateOf<String?>(null) }
    val selectedToAdd = remember { mutableStateListOf<String>() }
    val lookedUpMembers = remember { mutableStateListOf<UserProfile>() }
    var usernameQuery by remember { mutableStateOf("") }
    var isLookingUpUsername by remember { mutableStateOf(false) }
    var usernameError by remember { mutableStateOf<String?>(null) }
    var usernameFound by remember { mutableStateOf<UserProfile?>(null) }

    val photoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    ImageUtils.encodeAvatarToDataUri(context, uri)
                }
                if (!encoded.isNullOrBlank()) {
                    photoUrl = encoded
                }
            }
        }
    }

    val memberIds = remember(conversation.members) {
        conversation.members.orEmpty().filter { it.isNotBlank() }.distinct()
    }
    val adminIds = remember(conversation.admins) {
        conversation.admins.orEmpty().filter { it.isNotBlank() }.toSet()
    }
    val isCurrentUserAdmin = remember(conversation.admins, conversation.createdBy, currentUserId) {
        conversation.isGroupAdmin(currentUserId)
    }
    val otherMemberIds = remember(memberIds, currentUserId) {
        memberIds.filter { it != currentUserId }
    }
    val isLastAdmin = isCurrentUserAdmin && (adminIds - currentUserId).isEmpty()
    val peopleMap = remember(allPeople) {
        allPeople.mapNotNull { p -> p.userId?.takeIf { it.isNotBlank() }?.let { it to p } }.toMap()
    }
    val nonMembers = remember(allPeople, lookedUpMembers.size, memberIds) {
        (allPeople + lookedUpMembers)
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
                        text = when {
                            showSelectNextAdmin -> "Choose New Admin"
                            showAddMembers -> "Add Members"
                            else -> "Group Info"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close info")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                when {
                    showSelectNextAdmin -> {
                        Text(
                            text = "You are the last admin. Choose another member to promote before leaving this group.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                            items(otherMemberIds, key = { it }, contentType = { "next_admin_candidate" }) { uid ->
                                val name = peopleMap[uid]?.displayName?.takeIf { it.isNotBlank() }
                                    ?: conversation.participantNames?.get(uid)?.takeIf { it.isNotBlank() }
                                    ?: "Member"
                                val memberPhoto = peopleMap[uid]?.photoUrl?.takeIf { it.isNotBlank() }
                                    ?: conversation.participantPhotos?.get(uid)
                                val selected = selectedNextAdminId == uid
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            haptics.selectionTick()
                                            selectedNextAdminId = uid
                                        }
                                        .padding(vertical = 8.dp, horizontal = 4.dp)
                                        .testTag("select_next_admin_$uid"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    UserAvatar(name = name, photoUrl = memberPhoto, size = 36.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = if (selected) "Selected as next admin" else "Select as next admin",
                                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextButton(
                                onClick = {
                                    haptics.lightTap()
                                    selectedNextAdminId = null
                                    showSelectNextAdmin = false
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Back")
                            }
                            Button(
                                onClick = {
                                    val nextAdmin = selectedNextAdminId ?: return@Button
                                    haptics.impactMedium()
                                    onLeaveGroup(nextAdmin)
                                },
                                enabled = !selectedNextAdminId.isNullOrBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("confirm_leave_with_new_admin")
                            ) {
                                Text("Leave Group")
                            }
                        }
                    }

                    showAddMembers -> {
                        if (onLookupUsername != null) {
                            val cleanQuery = usernameQuery.trim().removePrefix("@").lowercase()
                            val performLookup = {
                                if (!isLookingUpUsername && cleanQuery.isNotEmpty()) {
                                    isLookingUpUsername = true
                                    usernameError = null
                                    usernameFound = null
                                    onLookupUsername(cleanQuery) { found, errMsg ->
                                        isLookingUpUsername = false
                                        if (found != null && !found.userId.isNullOrBlank()) {
                                            if (found.userId in memberIds) {
                                                usernameError = "Already in this group"
                                            } else {
                                                usernameFound = found
                                                if (lookedUpMembers.none { it.userId == found.userId }) {
                                                    lookedUpMembers.add(found)
                                                }
                                            }
                                        } else {
                                            usernameError = errMsg ?: "User not found"
                                        }
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = usernameQuery,
                                    onValueChange = { next ->
                                        usernameQuery = next.lowercase().removePrefix("@").take(24)
                                        usernameError = null
                                        usernameFound = null
                                    },
                                    label = { Text("Find by username") },
                                    placeholder = { Text("exact username") },
                                    prefix = { Text("@") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.AlternateEmail,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Ascii,
                                        imeAction = ImeAction.Search
                                    ),
                                    keyboardActions = KeyboardActions(onSearch = { performLookup() }),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("group_add_username_input")
                                )
                                Button(
                                    onClick = { performLookup() },
                                    enabled = cleanQuery.isNotEmpty() && !isLookingUpUsername,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("group_add_username_button")
                                ) {
                                    if (isLookingUpUsername) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Text("Find")
                                    }
                                }
                            }
                            if (!usernameError.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = usernameError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        if (nonMembers.isEmpty()) {
                            Text(
                                text = "Find someone by exact username above to add them.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        } else {
                            LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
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
                                            .padding(vertical = 10.dp, horizontal = 4.dp)
                                            .testTag("group_invite_candidate_$uid"),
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
                                            contentDescription = if (selected) "Selected" else "Select",
                                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                        )
                                    }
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
                                    usernameQuery = ""
                                    usernameFound = null
                                    showAddMembers = false
                                },
                                enabled = selectedToAdd.isNotEmpty() && (memberIds.size + selectedToAdd.size) <= 256,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("confirm_add_group_members_button")
                            ) {
                                Text("Add Selected")
                            }
                        }
                    }

                    else -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .then(
                                        if (isCurrentUserAdmin) {
                                            Modifier.clickable {
                                                haptics.lightTap()
                                                photoLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            }
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .testTag("group_info_photo_picker"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!photoUrl.isNullOrBlank()) {
                                    UserAvatar(
                                        name = title.ifBlank { "Group" },
                                        photoUrl = photoUrl,
                                        size = 56.dp,
                                        isGroup = true
                                    )
                                } else if (isCurrentUserAdmin) {
                                    Icon(
                                        imageVector = Icons.Rounded.AddAPhoto,
                                        contentDescription = "Choose group photo",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    UserAvatar(
                                        name = title.ifBlank { "Group" },
                                        photoUrl = null,
                                        size = 56.dp,
                                        isGroup = true
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title.ifBlank { "Group" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${memberIds.size} members",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (isCurrentUserAdmin && !photoUrl.isNullOrBlank()) {
                                    Text(
                                        text = "Remove photo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { photoUrl = null }
                                            .padding(vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (isCurrentUserAdmin) {
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it.take(80) },
                                label = { Text("Group Name") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("group_info_name_input")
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
                                    onUpdateGroupInfo(title, topic, photoUrl)
                                },
                                enabled = title.trim().isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.onBackground,
                                    contentColor = MaterialTheme.colorScheme.background
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("group_info_save_button")
                            ) {
                                Text("Save")
                            }
                        } else if (topic.isNotBlank()) {
                            Text(
                                text = topic,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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

                        if (onOpenGallery != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    haptics.lightTap()
                                    onDismiss()
                                    onOpenGallery()
                                },
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("group_info_open_gallery_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Media, links & voice", fontWeight = FontWeight.SemiBold)
                            }
                        }

                        if (onOpenDisappearing != null || onOpenWallpaper != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (onOpenDisappearing != null) {
                                    val timerLabel = com.example.privacy.DisappearingOption
                                        .fromDurationMs(disappearingDurationMs)
                                        .let { if (it.shortBadge.isNotEmpty()) "Timer: ${it.shortBadge}" else "Timer: Off" }
                                    OutlinedButton(
                                        onClick = {
                                            haptics.lightTap()
                                            onOpenDisappearing()
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("group_info_disappearing_button")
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
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("group_info_wallpaper_button")
                                    ) {
                                        Icon(Icons.Rounded.Wallpaper, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Wallpaper", maxLines = 1)
                                    }
                                }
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
                            if (isCurrentUserAdmin && memberIds.size < 256 && (nonMembers.isNotEmpty() || onLookupUsername != null)) {
                                TextButton(
                                    onClick = { showAddMembers = true },
                                    modifier = Modifier.testTag("group_add_members_button")
                                ) {
                                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add members")
                                }
                            }
                        }

                        LazyColumn(modifier = Modifier.heightIn(max = 210.dp)) {
                            items(memberIds, key = { it }, contentType = { "group_member" }) { uid ->
                                val profile = peopleMap[uid]
                                val name = profile?.displayName?.takeIf { it.isNotBlank() }
                                    ?: conversation.participantNames?.get(uid)?.takeIf { it.isNotBlank() }
                                    ?: "Member"
                                val memberPhoto = profile?.photoUrl?.takeIf { it.isNotBlank() }
                                    ?: conversation.participantPhotos?.get(uid)
                                val targetIsAdmin = uid in adminIds
                                var memberMenuExpanded by remember(uid) { mutableStateOf(false) }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp)
                                        .testTag("group_member_$uid"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    UserAvatar(name = name, photoUrl = memberPhoto, size = 34.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (uid == currentUserId) "$name (You)" else name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val handle = profile?.handle.orEmpty()
                                        if (handle.isNotBlank()) {
                                            Text(
                                                text = "@$handle",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (targetIsAdmin) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            modifier = Modifier
                                                .padding(horizontal = 4.dp)
                                                .testTag("group_admin_badge_$uid")
                                        ) {
                                            Text(
                                                text = "Admin",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    if (isCurrentUserAdmin && uid != currentUserId) {
                                        Box {
                                            IconButton(
                                                onClick = { memberMenuExpanded = true },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("group_member_menu_$uid")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.MoreVert,
                                                    contentDescription = "Manage $name"
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = memberMenuExpanded,
                                                onDismissRequest = { memberMenuExpanded = false }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text(if (targetIsAdmin) "Remove admin" else "Make admin") },
                                                    leadingIcon = {
                                                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null)
                                                    },
                                                    enabled = !targetIsAdmin || adminIds.size > 1,
                                                    onClick = {
                                                        memberMenuExpanded = false
                                                        onSetAdmin(uid, !targetIsAdmin)
                                                    },
                                                    modifier = Modifier.testTag("toggle_admin_$uid")
                                                )
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            "Remove member",
                                                            color = MaterialTheme.colorScheme.error
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            Icons.Rounded.PersonRemove,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.error
                                                        )
                                                    },
                                                    onClick = {
                                                        memberMenuExpanded = false
                                                        onRemoveMember(uid)
                                                    },
                                                    modifier = Modifier.testTag("remove_member_$uid")
                                                )
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }

                        if (currentUserId in memberIds) {
                            Spacer(modifier = Modifier.height(14.dp))
                            val canLeaveNow = !isLastAdmin || otherMemberIds.isNotEmpty()
                            OutlinedButton(
                                onClick = {
                                    haptics.impactMedium()
                                    if (isLastAdmin && otherMemberIds.isNotEmpty()) {
                                        selectedNextAdminId = null
                                        showSelectNextAdmin = true
                                    } else {
                                        onLeaveGroup(null)
                                    }
                                },
                                enabled = canLeaveNow,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("group_leave_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Leave Group")
                            }
                            if (!canLeaveNow) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Last admin cannot leave without another admin.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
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
