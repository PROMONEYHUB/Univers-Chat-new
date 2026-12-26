package com.example.ui.profile

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ProfileBirthday
import com.example.data.model.ProfileLink
import com.example.data.model.StatusDurationPreset
import com.example.data.model.UsernameAvailabilityState
import com.example.data.model.UsernameCheckUiState
import com.example.data.model.UsernameValidationResult
import com.example.data.model.UsernameValidator
import com.example.ui.components.ImageUtils
import com.example.ui.theme.LocalIsTelegramDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

@Composable
fun VisibilitySelectorRow(
    visibleToEveryone: Boolean,
    onChange: (Boolean) -> Unit,
    testTagPrefix: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Who can see this",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = visibleToEveryone,
                onClick = { onChange(true) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("${testTagPrefix}_everyone")
            ) {
                Text("Everyone")
            }
            SegmentedButton(
                selected = !visibleToEveryone,
                onClick = { onChange(false) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("${testTagPrefix}_nobody")
            ) {
                Text("Nobody")
            }
        }
    }
}

@Composable
fun CircularAvatarCropDialog(
    imageUri: Uri,
    onDismiss: () -> Unit,
    onConfirm: (dataUri: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val previewBitmap by produceState<Bitmap?>(initialValue = null, key1 = imageUri) {
        value = withContext(Dispatchers.IO) {
            ImageUtils.decodeAvatarCropPreview(context, imageUri)
        }
    }
    var zoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var isProcessing by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Crop profile photo",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Drag and zoom inside the circle. Saved as 256×256 JPEG.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF000000))
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val sensitivity = 2f / max(size.width, 1)
                                panX = (panX + dragAmount.x * sensitivity).coerceIn(-1f, 1f)
                                panY = (panY + dragAmount.y * sensitivity).coerceIn(-1f, 1f)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = previewBitmap
                    if (bmp == null) {
                        CircularProgressIndicator()
                    } else {
                        val imgBmp = remember(bmp) { bmp.asImageBitmap() }
                        val aspect = bmp.width.toFloat() / max(bmp.height, 1).toFloat()
                        val displayScale = if (aspect > 1f) aspect else 1f / aspect
                        Image(
                            bitmap = imgBmp,
                            contentDescription = "Selected photo crop preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val s = zoom * max(1f, displayScale * 0.9f)
                                    scaleX = s
                                    scaleY = s
                                    translationX = panX * size.width * 0.28f * zoom
                                    translationY = panY * size.height * 0.28f * zoom
                                }
                        )
                    }

                    // Circular crop mask overlay
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    ) {
                        drawRect(color = Color.Black.copy(alpha = 0.52f))
                        val radius = min(size.width, size.height) * 0.44f
                        drawCircle(
                            color = Color.Transparent,
                            radius = radius,
                            center = Offset(size.width / 2f, size.height / 2f),
                            blendMode = BlendMode.Clear
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.85f),
                            radius = radius,
                            center = Offset(size.width / 2f, size.height / 2f),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                        )
                    }
                }

                Column {
                    Text(
                        text = "Zoom",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = zoom,
                        onValueChange = { zoom = it },
                        valueRange = 1f..3f,
                        modifier = Modifier.testTag("crop_zoom_slider")
                    )
                }

                errorText?.let { err ->
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        enabled = !isProcessing,
                        onClick = onDismiss,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = !isProcessing && previewBitmap != null,
                        onClick = {
                            scope.launch {
                                isProcessing = true
                                errorText = null
                                val dataUri = withContext(Dispatchers.IO) {
                                    ImageUtils.encodeCircleAvatar256Jpeg75(
                                        context = context,
                                        uri = imageUri,
                                        zoom = zoom,
                                        normalizedPanX = panX,
                                        normalizedPanY = panY
                                    )
                                }
                                isProcessing = false
                                if (dataUri == null) {
                                    errorText = "Could not compress photo under 40KB. Try another image."
                                } else {
                                    onConfirm(dataUri)
                                }
                            }
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("crop_confirm_button")
                    ) {
                        if (isProcessing) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Text("Use photo")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NameEditorSheet(
    initialName: String,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    val clean = name.trim()
    val valid = clean.length in 1..60

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Edit name",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60) },
                label = { Text("Display name") },
                singleLine = true,
                isError = !valid,
                supportingText = {
                    val msg = if (!valid) "Name must be 1 to 60 characters" else "${clean.length}/60"
                    Text(msg)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sheet_name_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = valid,
                    onClick = { onApply(clean) },
                    modifier = Modifier.testTag("sheet_name_apply")
                ) {
                    Text("Done")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsernameEditorSheet(
    currentSavedHandle: String,
    initialHandle: String,
    cooldownDaysRemaining: Int,
    usernameCheckState: UsernameCheckUiState,
    onUsernameChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit
) {
    var rawHandle by remember(initialHandle) { mutableStateOf(initialHandle) }
    val clean = UsernameValidator.normalizeInput(rawHandle)
    val savedNormalized = UsernameValidator.normalizeInput(currentSavedHandle)
    val isSameAsSaved = clean.isNotEmpty() && clean == savedNormalized
    val validation = UsernameValidator.validate(clean)
    val blockedByCooldown = !isSameAsSaved && cooldownDaysRemaining > 0 && savedNormalized.isNotEmpty()

    val effectiveState = when {
        isSameAsSaved -> UsernameAvailabilityState.CURRENT_OWNED
        validation is UsernameValidationResult.Invalid -> UsernameAvailabilityState.INVALID
        usernameCheckState.normalizedHandle == clean -> usernameCheckState.state
        else -> UsernameAvailabilityState.CHECKING
    }
    val canApply = !blockedByCooldown &&
        validation is UsernameValidationResult.Valid &&
        (isSameAsSaved ||
            effectiveState == UsernameAvailabilityState.AVAILABLE ||
            effectiveState == UsernameAvailabilityState.CURRENT_OWNED)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Username",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            if (cooldownDaysRemaining > 0 && savedNormalized.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "You can change your username again in $cooldownDaysRemaining day(s) (30-day limit).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            OutlinedTextField(
                value = rawHandle,
                onValueChange = { next ->
                    val stripped = next.lowercase().removePrefix("@").take(20)
                    rawHandle = stripped
                    onUsernameChange(stripped)
                },
                label = { Text("Username") },
                prefix = { Text("@") },
                enabled = !blockedByCooldown,
                singleLine = true,
                isError = effectiveState == UsernameAvailabilityState.INVALID ||
                    effectiveState == UsernameAvailabilityState.TAKEN,
                supportingText = {
                    val msg = when {
                        blockedByCooldown -> "Locked for $cooldownDaysRemaining more day(s)"
                        isSameAsSaved -> "Current username"
                        validation is UsernameValidationResult.Invalid -> validation.reason
                        effectiveState == UsernameAvailabilityState.CHECKING -> "Checking availability…"
                        effectiveState == UsernameAvailabilityState.AVAILABLE -> "@$clean is available"
                        effectiveState == UsernameAvailabilityState.TAKEN -> "@$clean is already taken"
                        else -> "3–20 lowercase letters, digits, or _ (starts with a letter)"
                    }
                    Text(msg)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sheet_username_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = canApply,
                    onClick = { onApply(clean) },
                    modifier = Modifier.testTag("sheet_username_apply")
                ) {
                    Text("Done")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BioEditorSheet(
    initialBio: String,
    initialVisible: Boolean,
    onDismiss: () -> Unit,
    onApply: (String, Boolean) -> Unit
) {
    var bio by remember(initialBio) { mutableStateOf(initialBio) }
    var visible by remember(initialVisible) { mutableStateOf(initialVisible) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Bio",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(140) },
                label = { Text("About you") },
                placeholder = { Text("Add a short bio…") },
                minLines = 3,
                maxLines = 5,
                supportingText = { Text("${bio.length}/140") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sheet_bio_input")
            )
            VisibilitySelectorRow(
                visibleToEveryone = visible,
                onChange = { visible = it },
                testTagPrefix = "bio_visibility"
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onApply(bio.trim(), visible) },
                    modifier = Modifier.testTag("sheet_bio_apply")
                ) {
                    Text("Done")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StatusEditorSheet(
    initialEmoji: String,
    initialText: String,
    initialPreset: StatusDurationPreset,
    initialVisible: Boolean,
    onDismiss: () -> Unit,
    onApply: (emoji: String, text: String, preset: StatusDurationPreset, visible: Boolean) -> Unit
) {
    var emoji by remember(initialEmoji) { mutableStateOf(initialEmoji) }
    var text by remember(initialText) { mutableStateOf(initialText) }
    var preset by remember(initialPreset) { mutableStateOf(initialPreset) }
    var visible by remember(initialVisible) { mutableStateOf(initialVisible) }

    val quickEmojis = remember { listOf("💬", "🚀", "🎧", "☕", "🌙", "💼", "🏖️", "🎮", "📚", "✨") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Status",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                if (emoji.isNotEmpty() || text.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            emoji = ""
                            text = ""
                        },
                        modifier = Modifier.testTag("sheet_status_clear")
                    ) {
                        Text("Clear")
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickEmojis.forEach { candidate ->
                    FilterChip(
                        selected = emoji == candidate,
                        onClick = { emoji = if (emoji == candidate) "" else candidate },
                        label = { Text(candidate) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = emoji,
                    onValueChange = { emoji = it.take(8) },
                    label = { Text("Emoji") },
                    singleLine = true,
                    modifier = Modifier
                        .width(96.dp)
                        .testTag("sheet_status_emoji_input")
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(60) },
                    label = { Text("Status text") },
                    placeholder = { Text("What are you up to?") },
                    singleLine = true,
                    supportingText = { Text("${text.length}/60") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_status_text_input")
                )
            }

            Column {
                Text(
                    text = "Clear status after",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    StatusDurationPreset.entries.forEachIndexed { index, option ->
                        SegmentedButton(
                            selected = preset == option,
                            onClick = { preset = option },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = StatusDurationPreset.entries.size
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("status_duration_${option.name.lowercase()}")
                        ) {
                            Text(
                                text = option.label,
                                maxLines = 1,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            VisibilitySelectorRow(
                visibleToEveryone = visible,
                onChange = { visible = it },
                testTagPrefix = "status_visibility"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onApply(emoji.trim(), text.trim(), preset, visible) },
                    modifier = Modifier.testTag("sheet_status_apply")
                ) {
                    Text("Done")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BirthdayEditorSheet(
    initialBirthday: ProfileBirthday?,
    initialVisible: Boolean,
    onDismiss: () -> Unit,
    onApply: (ProfileBirthday?, Boolean) -> Unit
) {
    var hasBirthday by remember(initialBirthday) { mutableStateOf(initialBirthday != null) }
    var month by remember(initialBirthday) { mutableIntStateOf(initialBirthday?.month ?: 1) }
    var day by remember(initialBirthday) { mutableIntStateOf(initialBirthday?.day ?: 1) }
    var yearText by remember(initialBirthday) { mutableStateOf(initialBirthday?.year?.toString().orEmpty()) }
    var visible by remember(initialVisible) { mutableStateOf(initialVisible) }

    var showMonthMenu by remember { mutableStateOf(false) }
    var showDayMenu by remember { mutableStateOf(false) }

    val maxDays = ProfileBirthday.maxDayForMonth(month)
    if (day > maxDays) day = maxDays

    val parsedYear = yearText.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
    val yearValid = yearText.trim().isEmpty() || (parsedYear != null && parsedYear in 1900..2100)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Birthday",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                if (hasBirthday) {
                    TextButton(
                        onClick = {
                            hasBirthday = false
                            yearText = ""
                        },
                        modifier = Modifier.testTag("sheet_birthday_remove")
                    ) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            if (!hasBirthday) {
                OutlinedButton(
                    onClick = { hasBirthday = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("sheet_birthday_add")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Set birthday")
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { showMonthMenu = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("sheet_birthday_month")
                        ) {
                            Text(ProfileBirthday.MONTH_FULL_NAMES[month - 1])
                        }
                        DropdownMenu(
                            expanded = showMonthMenu,
                            onDismissRequest = { showMonthMenu = false }
                        ) {
                            ProfileBirthday.MONTH_FULL_NAMES.forEachIndexed { idx, name ->
                                DropdownMenuItem(
                                    text = { Text(name) },
                                    onClick = {
                                        month = idx + 1
                                        day = day.coerceAtMost(ProfileBirthday.maxDayForMonth(month))
                                        showMonthMenu = false
                                    }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.width(104.dp)) {
                        OutlinedButton(
                            onClick = { showDayMenu = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("sheet_birthday_day")
                        ) {
                            Text("Day $day")
                        }
                        DropdownMenu(
                            expanded = showDayMenu,
                            onDismissRequest = { showDayMenu = false }
                        ) {
                            for (d in 1..maxDays) {
                                DropdownMenuItem(
                                    text = { Text("$d") },
                                    onClick = {
                                        day = d
                                        showDayMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = yearText,
                    onValueChange = { next ->
                        yearText = next.filter { it.isDigit() }.take(4)
                    },
                    label = { Text("Year (optional)") },
                    placeholder = { Text("e.g. 1998") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = !yearValid,
                    supportingText = {
                        if (!yearValid) Text("Enter a year between 1900 and 2100, or leave blank")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sheet_birthday_year")
                )
            }

            VisibilitySelectorRow(
                visibleToEveryone = visible,
                onChange = { visible = it },
                testTagPrefix = "birthday_visibility"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = !hasBirthday || yearValid,
                    onClick = {
                        val bday = if (hasBirthday) {
                            ProfileBirthday(day = day, month = month, year = parsedYear)
                        } else {
                            null
                        }
                        onApply(bday, visible)
                    },
                    modifier = Modifier.testTag("sheet_birthday_apply")
                ) {
                    Text("Done")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinksEditorSheet(
    initialLinks: List<ProfileLink>,
    initialVisible: Boolean,
    onDismiss: () -> Unit,
    onApply: (List<ProfileLink>, Boolean) -> Unit
) {
    val draftLinks = remember(initialLinks) {
        mutableStateListOf<ProfileLink>().apply {
            addAll(initialLinks.take(3))
        }
    }
    var visible by remember(initialVisible) { mutableStateOf(initialVisible) }

    val allValid = draftLinks.all { link ->
        val label = link.label.orEmpty().trim()
        val url = link.url.orEmpty().trim()
        label.length in 1..24 &&
            url.startsWith("https://") &&
            url.length in 9..512 &&
            !url.any { it.isWhitespace() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Links (up to 3)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            draftLinks.forEachIndexed { index, item ->
                val cleanLabel = item.label.orEmpty().trim()
                val cleanUrl = item.url.orEmpty().trim()
                val labelInvalid = cleanLabel.isEmpty() || cleanLabel.length > 24
                val urlInvalid = !cleanUrl.startsWith("https://") ||
                    cleanUrl.length < 9 ||
                    cleanUrl.any { it.isWhitespace() }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Link ${index + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            IconButton(
                                onClick = { draftLinks.removeAt(index) },
                                modifier = Modifier.testTag("sheet_link_delete_$index")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete link ${index + 1}",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        OutlinedTextField(
                            value = item.label.orEmpty(),
                            onValueChange = { next ->
                                draftLinks[index] = item.copy(label = next.take(24))
                            },
                            label = { Text("Label (max 24)") },
                            placeholder = { Text("Website, Portfolio…") },
                            singleLine = true,
                            isError = labelInvalid,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sheet_link_label_$index")
                        )
                        OutlinedTextField(
                            value = item.url.orEmpty(),
                            onValueChange = { next ->
                                draftLinks[index] = item.copy(url = next.take(512))
                            },
                            label = { Text("HTTPS URL") },
                            placeholder = { Text("https://example.com") },
                            singleLine = true,
                            isError = urlInvalid,
                            supportingText = {
                                if (urlInvalid) {
                                    Text("Must start with https:// (no http or spaces)")
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sheet_link_url_$index")
                        )
                    }
                }
            }

            if (draftLinks.size < 3) {
                OutlinedButton(
                    onClick = { draftLinks.add(ProfileLink(label = "", url = "https://")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("sheet_link_add")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add link")
                }
            }

            VisibilitySelectorRow(
                visibleToEveryone = visible,
                onChange = { visible = it },
                testTagPrefix = "links_visibility"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = allValid,
                    onClick = {
                        val cleaned = draftLinks.map {
                            ProfileLink(
                                label = it.label.orEmpty().trim(),
                                url = it.url.orEmpty().trim()
                            )
                        }
                        onApply(cleaned, visible)
                    },
                    modifier = Modifier.testTag("sheet_links_apply")
                ) {
                    Text("Done")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileColorSheet(
    selectedColorId: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val isDark = LocalIsTelegramDark.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Profile color",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Applied to your profile header and your name in group chats.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ProfileColorPalette.options.forEach { spec ->
                    val isSelected = spec.id == selectedColorId
                    val swatchColor = if (isDark) spec.headerDark else spec.headerLight
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(72.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelect(spec.id) }
                            .padding(vertical = 6.dp)
                            .testTag("color_swatch_${spec.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "${spec.label} selected",
                                    tint = Color.White
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = spec.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
fun DiscardProfileChangesDialog(
    onKeepEditing: () -> Unit,
    onDiscard: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onKeepEditing,
        title = { Text("Discard changes?") },
        text = { Text("You have unsaved edits to your profile.") },
        confirmButton = {
            TextButton(
                onClick = onDiscard,
                modifier = Modifier.testTag("confirm_discard_profile")
            ) {
                Text("Discard", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onKeepEditing) {
                Text("Keep editing")
            }
        }
    )
}
