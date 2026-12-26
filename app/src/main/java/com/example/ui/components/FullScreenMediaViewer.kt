package com.example.ui.components

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Scale
import coil.size.Size
import com.example.R
import com.example.ui.theme.PlusJakartaSansFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

private const val MIN_ZOOM_SCALE = 1f
private const val DOUBLE_TAP_ZOOM_SCALE = 2.5f
private const val MAX_ZOOM_SCALE = 5f
private const val ZOOMED_THRESHOLD = 1.05f

private val ViewerBackdropColor = Color(0xFF000000)
private val ViewerControlFill = Color(0xCC0D0D0D)
private val ViewerSavedTint = Color(0xFFFFFFFF)

/**
 * Represents a single photo item rendered by [FullScreenMediaViewerDialog].
 */
@Immutable
sealed interface MediaViewerItem {
    val id: String
    val senderName: String
    val caption: String

    data class LocalBitmap(
        val bitmap: Bitmap,
        override val senderName: String,
        override val caption: String = "",
        override val id: String = "bmp_${bitmap.hashCode()}"
    ) : MediaViewerItem

    data class Base64Image(
        val base64: String,
        override val senderName: String,
        override val caption: String = "",
        override val id: String
    ) : MediaViewerItem

    data class RemoteUrl(
        val url: String,
        override val senderName: String,
        override val caption: String = "",
        override val id: String = url
    ) : MediaViewerItem
}

/**
 * Full-screen editorial media viewer supporting pinch-to-zoom, double-tap zoom, pan while zoomed,
 * horizontal paging between multiple shared images, swipe-down-to-dismiss when at 1× scale,
 * tap-to-toggle chrome, and scoped MediaStore saving to `Pictures/Bubble Chat`.
 */
@Composable
fun FullScreenMediaViewerDialog(
    items: List<MediaViewerItem>,
    initialIndex: Int = 0,
    onDismiss: () -> Unit
) {
    if (items.isEmpty()) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberIosHaptics()
    val reduceMotion = LocalReduceMotion.current

    val safeInitial = initialIndex.coerceIn(0, items.lastIndex)
    val pagerState = rememberPagerState(
        initialPage = safeInitial,
        pageCount = { items.size }
    )

    var chromeVisible by remember { mutableStateOf(true) }
    var currentScale by remember { mutableFloatStateOf(MIN_ZOOM_SCALE) }
    var resetZoomSignal by remember { mutableStateOf(0) }
    var isSaving by remember { mutableStateOf(false) }
    var isSharing by remember { mutableStateOf(false) }
    var savedItemId by remember { mutableStateOf<String?>(null) }
    var feedbackPill by remember { mutableStateOf<String?>(null) }
    val savedUris = remember { mutableStateMapOf<String, Uri>() }
    val loadedBitmaps = remember { mutableStateMapOf<String, Bitmap>() }
    var failedItemIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val dragOffsetY = remember { Animatable(0f) }
    val enterScale = remember { Animatable(if (reduceMotion) 1f else 0.90f) }

    val currentItem = items[pagerState.currentPage.coerceIn(0, items.lastIndex)]
    val isCurrentZoomed = currentScale > ZOOMED_THRESHOLD
    val savedToast = stringResource(R.string.media_viewer_saved_toast)
    val saveFailedToast = stringResource(R.string.media_viewer_save_failed_toast)
    val defaultSenderTitle = stringResource(R.string.chat_shared_photo_desc)

    LaunchedEffect(Unit) {
        if (reduceMotion) {
            enterScale.snapTo(1f)
        } else {
            enterScale.animateTo(1f, animationSpec = Motion.defaultSpring())
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        currentScale = MIN_ZOOM_SCALE
    }

    LaunchedEffect(savedItemId) {
        if (savedItemId != null) {
            delay(1_800L)
            savedItemId = null
        }
    }

    LaunchedEffect(feedbackPill) {
        if (feedbackPill != null) {
            delay(2_200L)
            feedbackPill = null
        }
    }

    suspend fun saveItemAndGetUri(itemToSave: MediaViewerItem): Result<Uri> {
        savedUris[itemToSave.id]?.let { return Result.success(it) }
        val result = when (itemToSave) {
            is MediaViewerItem.LocalBitmap -> saveBitmapToGallery(
                context = context,
                bitmap = itemToSave.bitmap
            )
            is MediaViewerItem.Base64Image -> {
                val bmp = loadedBitmaps[itemToSave.id] ?: withContext(Dispatchers.Default) {
                    ImageUtils.decodeBase64ToBitmap(itemToSave.base64)
                }
                if (bmp != null) {
                    saveBitmapToGallery(context = context, bitmap = bmp)
                } else {
                    Result.failure(IllegalStateException("Image could not be decoded"))
                }
            }
            is MediaViewerItem.RemoteUrl -> saveImageUrlToGallery(
                context = context,
                imageUrl = itemToSave.url
            )
        }
        result.onSuccess { uri -> savedUris[itemToSave.id] = uri }
        return result
    }

    fun triggerSaveCurrent() {
        if (isSaving) return
        val itemToSave = currentItem
        isSaving = true
        haptics.lightTap()
        scope.launch {
            val result = saveItemAndGetUri(itemToSave)
            isSaving = false
            result.onSuccess {
                haptics.success()
                savedItemId = itemToSave.id
                feedbackPill = savedToast
            }.onFailure {
                feedbackPill = saveFailedToast
            }
        }
    }

    fun triggerShareCurrent() {
        if (isSharing) return
        val itemToShare = currentItem
        haptics.lightTap()
        if (itemToShare is MediaViewerItem.RemoteUrl && !savedUris.containsKey(itemToShare.id)) {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, itemToShare.url)
            }
            runCatching {
                context.startActivity(Intent.createChooser(sendIntent, "Share photo"))
            }
            return
        }
        isSharing = true
        scope.launch {
            val result = saveItemAndGetUri(itemToShare)
            isSharing = false
            result.onSuccess { uri ->
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/jpeg"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runCatching {
                    context.startActivity(Intent.createChooser(sendIntent, "Share photo"))
                }
            }.onFailure {
                feedbackPill = "Could not prepare photo to share"
            }
        }
    }

    val isCurrentSaveEnabled = !isSaving && currentItem.id !in failedItemIds && when (currentItem) {
        is MediaViewerItem.LocalBitmap -> true
        is MediaViewerItem.Base64Image -> loadedBitmaps.containsKey(currentItem.id)
        is MediaViewerItem.RemoteUrl -> true
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(onBack = onDismiss)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val bgAlpha = (1f - (dragOffsetY.value / 720f)).coerceIn(0.08f, 0.98f)
                    drawRect(ViewerBackdropColor.copy(alpha = bgAlpha))
                }
                .testTag("media_viewer_root")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val y = dragOffsetY.value
                        val dragScale = (1f - (y / 2600f)).coerceIn(0.84f, 1f)
                        val totalScale = dragScale * enterScale.value
                        translationY = y
                        scaleX = totalScale
                        scaleY = totalScale
                    }
            ) {
                if (items.size == 1) {
                    ZoomableMediaPage(
                        item = items[0],
                        isCurrentPage = true,
                        reduceMotion = reduceMotion,
                        resetZoomSignal = resetZoomSignal,
                        dragOffsetY = dragOffsetY,
                        onScaleChanged = { currentScale = it },
                        onToggleChrome = { chromeVisible = !chromeVisible },
                        onDismiss = onDismiss,
                        onBitmapLoaded = { id, bmp -> loadedBitmaps[id] = bmp },
                        onLoadFailed = { id -> failedItemIds = failedItemIds + id }
                    )
                } else {
                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = !isCurrentZoomed,
                        key = { index -> items[index].id },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("media_viewer_pager")
                    ) { page ->
                        val item = items[page]
                        val isCurrent = pagerState.currentPage == page
                        ZoomableMediaPage(
                            item = item,
                            isCurrentPage = isCurrent,
                            reduceMotion = reduceMotion,
                            resetZoomSignal = if (isCurrent) resetZoomSignal else 0,
                            dragOffsetY = dragOffsetY,
                            onScaleChanged = { if (isCurrent) currentScale = it },
                            onToggleChrome = { chromeVisible = !chromeVisible },
                            onDismiss = onDismiss,
                            onBitmapLoaded = { id, bmp -> loadedBitmaps[id] = bmp },
                            onLoadFailed = { id -> failedItemIds = failedItemIds + id }
                        )
                    }
                }
            }

            // Top chrome bar with dark gradient scrim for readability over bright photos
            AnimatedVisibility(
                visible = chromeVisible,
                enter = fadeIn(animationSpec = Motion.fadeTween()),
                exit = fadeOut(animationSpec = Motion.fadeTween()),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = (1f - (dragOffsetY.value / 520f)).coerceIn(0f, 1f)
                    }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.72f),
                                    Color.Black.copy(alpha = 0.28f),
                                    Color.Transparent
                                )
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 4.dp, end = 8.dp)
                        ) {
                            Text(
                                text = currentItem.senderName.ifBlank { defaultSenderTitle },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color(0xFFFFFFFF),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("media_viewer_sender_name")
                            )
                            if (items.size > 1) {
                                Text(
                                    text = stringResource(
                                        R.string.media_viewer_counter,
                                        pagerState.currentPage + 1,
                                        items.size
                                    ),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = Color(0xC2FFFFFF),
                                    modifier = Modifier.testTag("media_viewer_counter")
                                )
                            }
                        }

                        val isSaved = savedItemId == currentItem.id
                        val downloadDescription = if (isSaving) {
                            stringResource(R.string.media_viewer_saving_desc)
                        } else {
                            stringResource(R.string.media_viewer_download_desc)
                        }

                        Surface(
                            shape = CircleShape,
                            color = ViewerControlFill,
                            border = BorderStroke(1.dp, Color(0xFF2E2E2E)),
                            modifier = Modifier.testTag("media_viewer_share_container")
                        ) {
                            IconButton(
                                onClick = ::triggerShareCurrent,
                                enabled = isCurrentSaveEnabled && !isSharing,
                                modifier = Modifier
                                    .iosPressEffect()
                                    .testTag("media_viewer_share_button")
                            ) {
                                if (isSharing) {
                                    CircularProgressIndicator(
                                        color = Color(0xFFFFFFFF),
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = "Share photo",
                                        tint = if (isCurrentSaveEnabled) Color(0xFFFFFFFF) else Color(0x66FFFFFF),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Surface(
                            shape = CircleShape,
                            color = if (isSaved) Color(0xFFFFFFFF) else ViewerControlFill,
                            border = BorderStroke(1.dp, if (isSaved) Color(0xFFFFFFFF) else Color(0xFF2E2E2E)),
                            modifier = Modifier.testTag("media_viewer_download_container")
                        ) {
                            IconButton(
                                onClick = ::triggerSaveCurrent,
                                enabled = isCurrentSaveEnabled,
                                modifier = Modifier
                                    .iosPressEffect()
                                    .testTag("media_viewer_download_button")
                                    .semantics { contentDescription = downloadDescription }
                            ) {
                                when {
                                    isSaving -> {
                                        CircularProgressIndicator(
                                            color = Color(0xFFFFFFFF),
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    isSaved -> {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = downloadDescription,
                                            tint = Color(0xFF000000),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    else -> {
                                        Icon(
                                            imageVector = Icons.Rounded.Download,
                                            contentDescription = downloadDescription,
                                            tint = if (isCurrentSaveEnabled) {
                                                Color(0xFFFFFFFF)
                                            } else {
                                                Color(0x66FFFFFF)
                                            },
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Surface(
                            shape = CircleShape,
                            color = ViewerControlFill,
                            border = BorderStroke(1.dp, Color(0xFF2E2E2E))
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .iosPressEffect()
                                    .testTag("media_viewer_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.media_viewer_close_desc),
                                    tint = Color(0xFFFFFFFF),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Inline confirmation pill for save/share feedback
            AnimatedVisibility(
                visible = feedbackPill != null,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(180)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 74.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFFFFFFFF),
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color(0xFF000000),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = feedbackPill.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF000000)
                        )
                    }
                }
            }

            // Bottom overlay: zoom reset pill + optional caption
            AnimatedVisibility(
                visible = chromeVisible && (isCurrentZoomed || currentItem.caption.isNotBlank()),
                enter = fadeIn(animationSpec = Motion.fadeTween()),
                exit = fadeOut(animationSpec = Motion.fadeTween()),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = (1f - (dragOffsetY.value / 520f)).coerceIn(0f, 1f)
                    }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.34f),
                                    Color.Black.copy(alpha = 0.78f)
                                )
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    if (isCurrentZoomed) {
                        val zoomLabel = String.format(Locale.US, "%.1f×", currentScale)
                        val resetDesc = stringResource(R.string.media_viewer_reset_zoom_desc)
                        Surface(
                            shape = CircleShape,
                            color = ViewerControlFill,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptics.tick()
                                    resetZoomSignal += 1
                                }
                                .testTag("media_viewer_reset_zoom_button")
                                .semantics { contentDescription = resetDesc }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ZoomOutMap,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.media_viewer_reset_zoom_label, zoomLabel),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    if (isCurrentZoomed && currentItem.caption.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    if (currentItem.caption.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = ViewerControlFill
                        ) {
                            Text(
                                text = currentItem.caption,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                                    .testTag("media_viewer_caption")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomableMediaPage(
    item: MediaViewerItem,
    isCurrentPage: Boolean,
    reduceMotion: Boolean,
    resetZoomSignal: Int,
    dragOffsetY: Animatable<Float, *>,
    onScaleChanged: (Float) -> Unit,
    onToggleChrome: () -> Unit,
    onDismiss: () -> Unit,
    onBitmapLoaded: (String, Bitmap) -> Unit,
    onLoadFailed: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissThresholdPx = remember(density) { with(density) { 120.dp.toPx() } }

    val scale = remember(item.id) { Animatable(MIN_ZOOM_SCALE) }
    val offsetX = remember(item.id) { Animatable(0f) }
    val offsetY = remember(item.id) { Animatable(0f) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    fun clampOffset(rawX: Float, rawY: Float, currentScaleValue: Float): Offset {
        if (currentScaleValue <= MIN_ZOOM_SCALE || containerSize == IntSize.Zero) {
            return Offset.Zero
        }
        val maxX = ((containerSize.width * (currentScaleValue - 1f)) / 2f).coerceAtLeast(0f)
        val maxY = ((containerSize.height * (currentScaleValue - 1f)) / 2f).coerceAtLeast(0f)
        return Offset(
            x = rawX.coerceIn(-maxX, maxX),
            y = rawY.coerceIn(-maxY, maxY)
        )
    }

    fun animateResetZoom() {
        scope.launch {
            if (reduceMotion) {
                scale.snapTo(MIN_ZOOM_SCALE)
                offsetX.snapTo(0f)
                offsetY.snapTo(0f)
            } else {
                launch { scale.animateTo(MIN_ZOOM_SCALE, animationSpec = Motion.defaultSpring()) }
                launch { offsetX.animateTo(0f, animationSpec = Motion.defaultSpring()) }
                launch { offsetY.animateTo(0f, animationSpec = Motion.defaultSpring()) }
            }
            onScaleChanged(MIN_ZOOM_SCALE)
        }
    }

    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage && scale.value != MIN_ZOOM_SCALE) {
            scale.snapTo(MIN_ZOOM_SCALE)
            offsetX.snapTo(0f)
            offsetY.snapTo(0f)
        }
    }

    LaunchedEffect(resetZoomSignal) {
        if (resetZoomSignal > 0 && isCurrentPage) {
            animateResetZoom()
        }
    }

    val mediaModifier = Modifier
        .fillMaxSize()
        .onSizeChanged { containerSize = it }
        .pointerInput(item.id, reduceMotion) {
            detectTapGestures(
                onTap = { onToggleChrome() },
                onDoubleTap = { tapOffset ->
                    scope.launch {
                        if (scale.value > ZOOMED_THRESHOLD) {
                            animateResetZoom()
                        } else {
                            val targetScale = DOUBLE_TAP_ZOOM_SCALE
                            val centerX = containerSize.width / 2f
                            val centerY = containerSize.height / 2f
                            val rawX = (centerX - tapOffset.x) * (targetScale - 1f)
                            val rawY = (centerY - tapOffset.y) * (targetScale - 1f)
                            val target = clampOffset(rawX, rawY, targetScale)
                            onScaleChanged(targetScale)
                            if (reduceMotion) {
                                scale.snapTo(targetScale)
                                offsetX.snapTo(target.x)
                                offsetY.snapTo(target.y)
                            } else {
                                launch { scale.animateTo(targetScale, animationSpec = Motion.defaultSpring()) }
                                launch { offsetX.animateTo(target.x, animationSpec = Motion.defaultSpring()) }
                                launch { offsetY.animateTo(target.y, animationSpec = Motion.defaultSpring()) }
                            }
                        }
                    }
                }
            )
        }
        .pointerInput(item.id) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                val velocityTracker = VelocityTracker()
                var verticalDismissActive = false
                var totalDragX = 0f
                var totalDragY = 0f

                do {
                    val event = awaitPointerEvent()
                    val pressedCount = event.changes.count { it.pressed }
                    if (pressedCount == 0) break

                    if (pressedCount >= 2) {
                        // Pinch-to-zoom and pan with two or more fingers
                        verticalDismissActive = false
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()
                        val nextScale = (scale.value * zoomChange).coerceIn(MIN_ZOOM_SCALE, MAX_ZOOM_SCALE)
                        val clamped = clampOffset(
                            rawX = offsetX.value + panChange.x,
                            rawY = offsetY.value + panChange.y,
                            currentScaleValue = nextScale
                        )
                        scope.launch {
                            scale.snapTo(nextScale)
                            offsetX.snapTo(clamped.x)
                            offsetY.snapTo(clamped.y)
                            if (dragOffsetY.value != 0f) {
                                dragOffsetY.snapTo(0f)
                            }
                        }
                        onScaleChanged(nextScale)
                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                    } else if (scale.value > ZOOMED_THRESHOLD) {
                        // Pan around the zoomed image; consume so pager does not flip
                        val panChange = event.calculatePan()
                        if (panChange != Offset.Zero) {
                            val clamped = clampOffset(
                                rawX = offsetX.value + panChange.x,
                                rawY = offsetY.value + panChange.y,
                                currentScaleValue = scale.value
                            )
                            scope.launch {
                                offsetX.snapTo(clamped.x)
                                offsetY.snapTo(clamped.y)
                            }
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } else {
                        // At 1× scale: only claim clearly vertical drags for swipe-to-dismiss;
                        // leave horizontal swipes unconsumed so HorizontalPager works smoothly.
                        val change = event.changes.first()
                        val delta = change.position - change.previousPosition
                        totalDragX += delta.x
                        totalDragY += delta.y

                        if (!verticalDismissActive &&
                            abs(totalDragY) > viewConfiguration.touchSlop &&
                            abs(totalDragY) > abs(totalDragX) * 1.25f &&
                            totalDragY > 0f
                        ) {
                            verticalDismissActive = true
                            velocityTracker.resetTracking()
                        }

                        if (verticalDismissActive) {
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val nextY = (dragOffsetY.value + delta.y).coerceAtLeast(0f)
                            scope.launch { dragOffsetY.snapTo(nextY) }
                            change.consume()
                        }
                    }
                } while (event.changes.any { it.pressed })

                if (verticalDismissActive) {
                    val vY = velocityTracker.calculateVelocity().y
                    val shouldDismiss = dragOffsetY.value > dismissThresholdPx || vY > 850f
                    scope.launch {
                        if (shouldDismiss) {
                            if (reduceMotion) {
                                onDismiss()
                            } else {
                                dragOffsetY.animateTo(
                                    targetValue = 1600f,
                                    initialVelocity = vY.coerceAtLeast(0f),
                                    animationSpec = Motion.DefaultFloat
                                )
                                onDismiss()
                            }
                        } else {
                            dragOffsetY.animateTo(0f, animationSpec = Motion.BouncyFloat)
                        }
                    }
                } else if (scale.value < ZOOMED_THRESHOLD && (offsetX.value != 0f || offsetY.value != 0f || scale.value != MIN_ZOOM_SCALE)) {
                    animateResetZoom()
                }
            }
        }

    Box(
        modifier = mediaModifier,
        contentAlignment = Alignment.Center
    ) {
        val imageTransformModifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                translationX = offsetX.value
                translationY = offsetY.value
            }

        val contentDesc = item.caption.ifBlank { stringResource(R.string.chat_shared_photo_desc) }

        when (item) {
            is MediaViewerItem.LocalBitmap -> {
                Image(
                    bitmap = item.bitmap.asImageBitmap(),
                    contentDescription = contentDesc,
                    contentScale = ContentScale.Fit,
                    modifier = imageTransformModifier
                )
            }

            is MediaViewerItem.Base64Image -> {
                var decodedBitmap by remember(item.id) { mutableStateOf<Bitmap?>(null) }
                var decodeFailed by remember(item.id) { mutableStateOf(false) }

                LaunchedEffect(item.id, item.base64) {
                    val bmp = withContext(Dispatchers.Default) {
                        ImageUtils.decodeBase64ToBitmap(item.base64)
                    }
                    if (bmp != null) {
                        decodedBitmap = bmp
                        onBitmapLoaded(item.id, bmp)
                    } else {
                        decodeFailed = true
                        onLoadFailed(item.id)
                    }
                }

                when {
                    decodedBitmap != null -> {
                        Image(
                            bitmap = decodedBitmap!!.asImageBitmap(),
                            contentDescription = contentDesc,
                            contentScale = ContentScale.Fit,
                            modifier = imageTransformModifier
                        )
                    }
                    decodeFailed -> MediaLoadErrorState()
                    else -> {
                        CircularProgressIndicator(
                            color = Color.White.copy(alpha = 0.85f),
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }

            is MediaViewerItem.RemoteUrl -> {
                val request = remember(item.url, context) {
                    ImageRequest.Builder(context)
                        .data(item.url)
                        .size(Size.ORIGINAL)
                        .scale(Scale.FIT)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .crossfade(160)
                        .build()
                }
                SubcomposeAsyncImage(
                    model = request,
                    contentDescription = contentDesc,
                    contentScale = ContentScale.Fit,
                    modifier = imageTransformModifier,
                    loading = {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = Color.White.copy(alpha = 0.85f),
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    },
                    error = {
                        LaunchedEffect(item.id) { onLoadFailed(item.id) }
                        MediaLoadErrorState()
                    }
                )
            }
        }
    }
}

@Composable
private fun MediaLoadErrorState() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.padding(32.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.BrokenImage,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.media_viewer_load_failed),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.72f)
        )
    }
}
